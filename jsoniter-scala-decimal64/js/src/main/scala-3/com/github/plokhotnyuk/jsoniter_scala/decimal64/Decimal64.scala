/*
 * Copyright (c) 2017-2026 Andriy Plokhotnyuk, and respective contributors
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy of
 * this software and associated documentation files (the "Software"), to deal in
 * the Software without restriction, including without limitation the rights to
 * use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of
 * the Software, and to permit persons to whom the Software is furnished to do so,
 * subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS
 * FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR
 * COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER
 * IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN
 * CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */

package com.github.plokhotnyuk.jsoniter_scala.decimal64

import java.math.{BigDecimal, BigInteger, RoundingMode}
import scala.annotation.{switch, targetName}
import scala.compiletime.{error, summonFrom}
import scala.reflect.{ClassTag, TypeTest}
import scala.scalajs.js
import scala.util.control.NoStackTrace

/**
  * A 64-bit decimal floating-point number of the IEEE 754-2008 standard that is stored without boxing as `Long` bits in
  * the binary integer significand (BID) format.
  *
  * Has up to 16 significant digits, finite non-zero values have absolute values from `1E-398` to
  * `9.999999999999999E+384`. All constructors and operations return canonized values:
  * without trailing zeros, so `1.0` and `1.00` have the same bits, with the only zero and the only NaN. The only exception is
  * values that aren't less than `1E+370` by the absolute value and have less than 16 digits: their significands are padded by
  * zeros because of the maximal exponent, so these zeros are returned by `unscaledValue`, `toBigDecimal`, and conversions to
  * strings, like `1.0E+370`.
  *
  * There are no implicit conversions from or to other numeric types, because they can round silently.
  *
  * `==`, `!=`, and `hashCode` work with bits as for `Long`, so are numeric for canonized values, also in collections and
  * case classes. They differ from `===` and `=!=` only for NaN, that is equal to itself, and `0L` bits (see below).
  * Comparison with values of other types by `==` and `!=` isn't compiled. New arrays are filled by `0L` bits, that is zero
  * numerically, but isn't equal to `Decimal64.Zero` by `==`, so use `Array.fill(n)(Decimal64.Zero)` instead.
  *
  * `toString` cannot be redefined for opaque types, so it prints bits. Use the `d64` interpolator, `show`, `toPlainString`, or
  * `toScientificString` instead.
  *
  * Is a number without a unit of measurement, see [[Decimal64Of]] for numbers with them.
  */
type Decimal64 = Decimal64.Of[NoUnit]

/**
  * A [[Decimal64]] number with the unit of measurement `U`, that exists in compile time only. Any type can be used as a unit,
  * for example, a string literal: `type Price = Decimal64Of["USD/item"]`.
  *
  * Only numbers with the same unit can be added, subtracted, or compared. Multiplication and division by [[Decimal64]] keep the
  * unit, division by a number with the same unit returns [[Decimal64]]. Other combinations of units need [[UnitProduct]].
  *
  * Use `Decimal64.fromString("19.99").as["USD/item"]` to add the unit, and `toDecimal64` to remove it.
  *
  * Use `xs.total` for sums of collections and arrays, because `xs.sum` isn't compiled for numbers with units.
  *
  * Units don't exist in runtime, so matching by types, like `case x: Decimal64Of["USD/item"]`, isn't compiled. The exception is
  * `inline x match`, that silently skips such cases and selects `case _`, so use `inline erasedValue[U] match` instead.
  *
  * Pass `Decimal64.Of` instead of this alias as an argument for `F[_]`, because the alias crashes compilers of Scala 3.9+.
  */
// Based on the idea of string literals as currencies from the Soundness library of Jon Pretty:
// https://github.com/propensive/soundness/blob/aa8df2e8c8bb329f28376cccaf2989af760153c7/lib/plutocrat/src/core/plutocrat.Currency.scala#L62-L73
type Decimal64Of[U] = Decimal64.Of[U]

/**
  * Constructors, conversions, arithmetic, and comparison operations for [[Decimal64]] values.
  *
  * All operations accept `0L` bits, that fill new arrays, as zero. Exceptions are thrown without stack traces.
  *
  * Rounding half to even is the default and the fastest, no other rounding mode speeds up operations. Arithmetic operations with
  * other modes can be up to 3 times slower.
  */
object Decimal64 extends Decimal64Units {
  /**
    * Is available as [[Decimal64Of]]. Is defined here to find operations without imports.
    *
    * The upper bound allows match types to distinguish it from other types, but doesn't provide operations of `Long`.
    */
  opaque type Of[U] <: Long | Unit = Long

  private type Decimal64 = Of[NoUnit] // allows access to bits, that are hidden by the alias from outside

  /**
    * The canonized value of -1.
    */
  inline def MinusOne: Decimal64 = 0xB1C0000000000001L

  /**
    * The canonized value of 0: positive and with the zero scale.
    */
  inline def Zero: Decimal64 = 0x31C0000000000000L

  /**
    * The canonized value of 1.
    */
  inline def One: Decimal64 = 0x31C0000000000001L

  /**
    * The canonized value of 10: has no trailing zeros, so its scale is -1.
    */
  inline def Ten: Decimal64 = 0x31E0000000000001L

  /**
    * The canonized value of 100: has no trailing zeros, so its scale is -2.
    */
  inline def Hundred: Decimal64 = 0x3200000000000001L

  /**
    * The canonized positive infinity.
    */
  inline def PositiveInfinity: Decimal64 = 0x7800000000000000L

  /**
    * The canonized negative infinity.
    */
  inline def NegativeInfinity: Decimal64 = 0xF800000000000000L

  /**
    * The canonized NaN: isn't equal to any value by `===`, including itself.
    */
  inline def NaN: Decimal64 = 0x7C00000000000000L

  /**
    * Allows creation of `Array[Decimal64]` values that are arrays of primitives (`Array[Long]`) in runtime.
    */
  implicit def decimal64ClassTag[U]: ClassTag[Of[U]] = ClassTag.Long

  /**
    * Forbids matching by types of numbers, because `decimal64ClassTag` would accept any unit and any `Long` value.
    */
  inline given decimal64TypeTest[S, U]: TypeTest[S, Of[U]] =
    error("cannot match by the type of Decimal64 numbers, they are not distinguishable from Long values in runtime")

  /**
    * Allows `==` and `!=` for values of this type with the same unit only.
    */
  given decimal64CanEqual[U]: CanEqual[Of[U], Of[U]] = CanEqual.derived

  /**
    * Allows using of generic code and methods of collections, like `xs.sum`, `xs.sorted`, or `xs.max`. Orders values numerically by
    * `compareTo`, NaNs are greater than any other value.
    *
    * Generic methods box values and round half to even after each operation, so prefer operations of [[Decimal64]] in hot code.
    *
    * Use `xs.total` instead of `xs.sum`, because it doesn't box intermediate sums. Numbers with units have `Ordering` only,
    * because products of them have other units, so only `xs.total` is compiled for them.
    */
  implicit val decimal64Fractional: Fractional[Decimal64] = new Decimal64Fractional

  /**
    * Returns the canonized value for the provided bits.
    *
    * @param value the bits in the binary integer significand format
    * @return a numerically equal value
    */
  def fromUnderlying(value: Long): Decimal64 = {
    val h = (value >>> 32).toInt
    val e = h >>> 21 & 0x3FF
    if (e > 750) canonizeAny(value)
    else {
      removeZerosOfInput(h & 0x80000000, (h & 0x1FFFFF) * 4294967296.0 + unsigned(value.toInt), e, value)
    }
  }

  /**
    * Parses a decimal number with an optional sign, fraction, and exponent, like `-1.23E+4`, rounding half to even to 16
    * significant digits (or less for subnormal values). The result is canonized. Overflows to infinity and underflows to zero. Also, supports `NaN`, and `Infinity` with an optional sign.
    *
    * @param s the string to parse
    * @return the nearest value
    * @throws java.lang.NumberFormatException if the string has another format
    */
  def fromString(s: String): Decimal64 = parse(s, 6) // RoundingMode.HALF_EVEN

  /**
    * Parses in the same way as `fromString` without the rounding mode does, but using the provided one. Overflows to
    * infinity for all rounding modes, except `RoundingMode.UNNECESSARY`.
    *
    * @param s the string to parse
    * @param roundingMode the rounding mode
    * @return the rounded value
    * @throws java.lang.NumberFormatException if the string has another format
    * @throws java.lang.ArithmeticException if the rounding mode is `RoundingMode.UNNECESSARY`, but rounding is required or in
    * case of overflow or underflow
    */
  def fromString(s: String, roundingMode: RoundingMode): Decimal64 = {
    if (roundingMode eq null) nullRoundingModeError()
    parse(s, roundingMode.ordinal)
  }

  /**
    * Parses in the same way as `fromString` does, but exactly.
    *
    * @param s the string to parse
    * @return a numerically equal value
    * @throws java.lang.NumberFormatException if the string has another format
    * @throws java.lang.ArithmeticException if the number cannot be represented exactly
    */
  def fromStringExact(s: String): Decimal64 = parse(s, 7) // RoundingMode.UNNECESSARY

  /**
    * Converts from `Int`, always exactly. The result is canonized.
    *
    * @param x the number to convert
    * @return a numerically equal value
    */
  def fromInt(x: Int): Decimal64 = packDouble(x & 0x80000000, unsigned(Math.abs(x)), 398)

  /**
    * Converts from `Long`, rounding half to even to 16 significant digits. The result is canonized.
    *
    * @param x the number to convert
    * @return the nearest value
    */
  def fromLong(x: Long): Decimal64 = fromAnyLong(x, 6) // RoundingMode.HALF_EVEN

  /**
    * Converts from `Long`, rounding to 16 significant digits. The result is canonized.
    *
    * @param x the number to convert
    * @param roundingMode the rounding mode
    * @return the rounded value
    * @throws java.lang.ArithmeticException if the rounding mode is `RoundingMode.UNNECESSARY`, but rounding is required
    */
  def fromLong(x: Long, roundingMode: RoundingMode): Decimal64 = {
    if (roundingMode eq null) nullRoundingModeError()
    fromAnyLong(x, roundingMode.ordinal)
  }

  private def fromAnyLong(x: Long, rm: Int): Decimal64 = {
    val m = Math.abs(x) // is still negative for the minimal value
    if (m >>> 53 == 0L) packDouble((x >>> 32).toInt & 0x80000000, unsigned((m >>> 32).toInt) * 4294967296.0 + unsigned(m.toInt), 398)
    else fromLargeSignificand((x >>> 32).toInt & 0x80000000, m, 398, rm)
  }

  /**
    * Converts from `Long` exactly. The result is canonized.
    *
    * @param x the number to convert
    * @return a numerically equal value
    * @throws java.lang.ArithmeticException if the number has more than 16 significant digits, not counting trailing
    * zeros
    */
  def fromLongExact(x: Long): Decimal64 = fromAnyLong(x, 7) // RoundingMode.UNNECESSARY

  /**
    * Converts from an unscaled value and a scale, rounding `unscaledValue * 10^-scale` half to even to 16 significant
    * digits (or less for subnormal values). The result is canonized. Overflows to infinity and underflows to
    * zero.
    *
    * @param unscaledValue the signed significand, can have more than 16 digits
    * @param scale the scale, can be any number
    * @return the nearest value
    */
  def fromUnscaled(unscaledValue: Long, scale: Int): Decimal64 = fromAnyUnscaled(unscaledValue, scale, 6) // RoundingMode.HALF_EVEN

  /**
    * Converts from an unscaled value and a scale, rounding `unscaledValue * 10^-scale` to 16 significant digits (or less for
    * subnormal values). The result is canonized. Overflows to infinity for all rounding modes, except
    * `RoundingMode.UNNECESSARY`.
    *
    * @param unscaledValue the signed significand, can have more than 16 digits
    * @param scale the scale, can be any number
    * @param roundingMode the rounding mode
    * @return the rounded value
    * @throws java.lang.ArithmeticException if the rounding mode is `RoundingMode.UNNECESSARY`, but rounding is required or in
    * case of overflow or underflow
    */
  def fromUnscaled(unscaledValue: Long, scale: Int, roundingMode: RoundingMode): Decimal64 = {
    if (roundingMode eq null) nullRoundingModeError()
    fromAnyUnscaled(unscaledValue, scale, roundingMode.ordinal)
  }

  private def fromAnyUnscaled(unscaledValue: Long, scale: Int, rm: Int): Decimal64 =
    fromSignificand((unscaledValue >>> 32).toInt & 0x80000000, Math.abs(unscaledValue), scale, rm)

  // Requires the absolute value of the significand, which is used as an unsigned one
  private def fromSignificand(sign: Int, m: Long, scale: Int, rm: Int): Decimal64 = {
    val e = 398 - scale // is out of the supported range in case of overflow too
    if (m >>> 53 == 0L && !isAbove(e, 767)) packInput(sign, unsigned((m >>> 32).toInt) * 4294967296.0 + unsigned(m.toInt), e)
    else fromAnySignificand(sign, m, scale, rm)
  }

  /**
    * Converts from an unscaled value and a scale exactly. The result is canonized.
    *
    * @param unscaledValue the signed significand, can have more than 16 digits
    * @param scale the scale, can be any number
    * @return a value that is numerically equal to `unscaledValue * 10^-scale`
    * @throws java.lang.ArithmeticException if rounding is required or in case of overflow or underflow
    */
  def fromUnscaledExact(unscaledValue: Long, scale: Int): Decimal64 =
    fromAnyUnscaled(unscaledValue, scale, 7) // RoundingMode.UNNECESSARY

  /**
    * Converts from `Double`, rounding the exact binary value half to even to 16 significant digits. The result is canonized.
    *
    * '''Warning:''' decimal literals, even short ones, can be converted to different numbers: `0.1` is converted to `0.1`, but
    * `9.95` is converted to `9.949999999999999`, because the 16th digit can be affected by the error of the binary value. Use
    * `fromDoubleLiteral` to restore decimal numbers that have up to 15 significant digits.
    *
    * @param x the number to convert
    * @return the nearest value, infinity for infinities, or NaN for NaNs
    */
  def fromDouble(x: Double): Decimal64 = {
    val absX = Math.abs(x)
    if (absX >= 1E-47 && absX < 1E78) {
      val n = ((java.lang.Double.doubleToRawLongBits(absX) >>> 52).toInt - 1023) * 315653 >> 20
      var k = 15 - n // from -62 to 63
      var pow10 = dp(k & 127)
      var p = absX * pow10 // from 10^15 to 10^16, the exact product is a sum of it and the error term below
      if (p > 1.0000000000000002E16) { // the exact product is greater than 10^16
        k -= 1
        pow10 = dp(k & 127)
        p = absX * pow10
      }
      val q = Math.floor(p)
      val d = pow10ProductError(absX, pow10, dph(k & 127), p) + absX * dp((k & 127) + 128) + (p - q) + 0.5
      val r = Math.floor(d) // from -1 to 2
      if (Math.abs(d - r - 0.5) <= 0.499999999999) { // isn't too close to a tie
        var sign = 0
        if (x < 0.0) sign = 0x80000000
        val m = q + r
        if (m <= 9007199254740991.0) return packDouble(sign, m, 398 - k)
        val u = long(q) + r.toInt
        if (u <= 10000000000000000L) return packLong(sign, u, 398 - k) // otherwise slightly exceeds 10^16
      }
    }
    fromAnyDouble(x, 6) // RoundingMode.HALF_EVEN
  }

  /**
    * Converts from `Double`, rounding the exact binary value to 16 significant digits. The result is canonized. The exact value of
    * `0.1` is slightly greater, so it is converted to `0.1000000000000001` by `RoundingMode.UP`.
    *
    * @param x the number to convert
    * @param roundingMode the rounding mode
    * @return the rounded value, infinity for infinities, or NaN for NaNs
    * @throws java.lang.ArithmeticException if the rounding mode is `RoundingMode.UNNECESSARY`, but rounding is required
    */
  def fromDouble(x: Double, roundingMode: RoundingMode): Decimal64 = {
    if (roundingMode eq null) nullRoundingModeError()
    val rm = roundingMode.ordinal
    if (rm == 6) fromDouble(x) // RoundingMode.HALF_EVEN
    else {
      var z = fromNonZeroDouble(x, rm)
      if (z == 0L) z = fromAnyDouble(x, rm)
      z
    }
  }

  /**
    * Converts from `Double`, restoring decimal numbers that have up to 15 significant digits, like `9.95`. Other numbers are
    * converted in the same way as `fromDouble` does. The result is canonized.
    *
    * '''Warning:''' numbers that are stored as subnormal doubles (less than `2.2250738585072014E-308` by the absolute value) have
    * less precision, so usually aren't restored.
    *
    * @param x the number to convert
    * @return the decimal number that is converted to `x` by `toDouble`, or the nearest value if more than 15 digits are required,
    *         infinity for infinities, or NaN for NaNs
    */
  def fromDoubleLiteral(x: Double): Decimal64 = {
    val absX = Math.abs(x)
    if (absX >= 1E-7 && absX < 1E15) {
      val n = ((java.lang.Double.doubleToRawLongBits(absX) >>> 52).toInt - 1023) * 315653 >> 20
      var k = 14 - n // from 0 to 22, so powers of 10 are exact
      var pow10 = dp(k)
      var m = Math.floor(absX * pow10 + 0.5)
      if (m > 1E15) {
        k -= 1
        pow10 = dp(k)
        m = Math.floor(absX * pow10 + 0.5)
      }
      // Only one number of up to 15 digits can be rounded to `x`, and the quotient of exact operands is rounded once
      if (m / pow10 == absX) {
        var sign = 0
        if (x < 0.0) sign = 0x80000000
        return packDouble(sign, m, 398 - k)
      }
    }
    fromAnyDoubleLiteral(x)
  }

  /**
    * Converts from `Float`, rounding the exact binary value half to even to 16 significant digits. The result is canonized. The
    * exact value of `0.1f` is `0.100000001490116119384765625`, so it is converted to `0.1000000014901161`. Use
    * `fromFloatLiteral` to get `0.1`.
    *
    * @param x the number to convert
    * @return the nearest value, infinity for infinities, or NaN for NaNs
    */
  def fromFloat(x: Float): Decimal64 = {
    val absX = Math.abs(x.toDouble)
    if (absX > 0.0 && absX <= 3.4028234663852886E38) { // see comments in `fromDouble`
      val n = ((java.lang.Double.doubleToRawLongBits(absX) >>> 52).toInt - 1023) * 315653 >> 20
      var k = 15 - n // from -23 to 60
      var pow10 = dp(k & 127)
      var p = absX * pow10
      if (p > 1.0000000000000002E16) {
        k -= 1
        pow10 = dp(k & 127)
        p = absX * pow10
      }
      val q = Math.floor(p)
      val d = floatProductError(absX, pow10, dph(k & 127), p) + absX * dp((k & 127) + 128) + (p - q) + 0.5
      val r = Math.floor(d)
      // The minimal non-zero distance to a tie is 2^-29.7 for all floats
      val isTie = Math.abs(d - r - 0.5) > 0.499999999999
      var sign = 0
      if (x < 0.0f) sign = 0x80000000
      var m = q + r
      if (m <= 9007199254740991.0) {
        if (isTie && (low32(m) & 1) != 0) m -= 1.0
        return packDouble(sign, m, 398 - k)
      }
      var u = long(q) + r.toInt
      if (isTie) u &= -2L
      if (u <= 10000000000000000L) return packLong(sign, u, 398 - k) // otherwise slightly exceeds 10^16
    }
    fromAnyDouble(x.toDouble, 6) // RoundingMode.HALF_EVEN
  }

  /**
    * Converts from `Float`, rounding the exact binary value to 16 significant digits. The result is canonized.
    *
    * @param x the number to convert
    * @param roundingMode the rounding mode
    * @return the rounded value, infinity for infinities, or NaN for NaNs
    * @throws java.lang.ArithmeticException if the rounding mode is `RoundingMode.UNNECESSARY`, but rounding is required
    */
  def fromFloat(x: Float, roundingMode: RoundingMode): Decimal64 = {
    if (roundingMode eq null) nullRoundingModeError()
    val absX = Math.abs(x.toDouble)
    val rm = roundingMode.ordinal
    if (rm == 6 || absX == 0.0 || !(absX <= 3.4028234663852886E38)) fromFloat(x) // RoundingMode.HALF_EVEN
    else {
      var z = fromNonZeroFloat(x, rm)
      if (z == 0L) z = fromFiniteDouble(x.toDouble, rm)
      z
    }
  }

  /**
    * Converts from `Float` to the shortest decimal number that `toFloat` converts back to `x`, like `0.1` for `0.1f`. If there are
    * several ones, then the nearest to the exact binary value is returned. The result is canonized. Only for 3 powers of 2 it has
    * one digit more than the shortest one, that is farther, like `1.54742505E+26` instead of `1.5474251E+26`.
    *
    * @param x the number to convert
    * @return the number that has up to 9 significant digits, infinity for infinities, or NaN for NaNs
    */
  def fromFloatLiteral(x: Float): Decimal64 = {
    val bits = java.lang.Float.floatToRawIntBits(x)
    val absBits = bits & 0x7FFFFFFF
    if (absBits >= 0x00800000 && absBits < 0x7F800000) {
      val sign = bits & 0x80000000
      val absX = Math.abs(x.toDouble)
      // Scales to 9 digits, or less by 1. They are always enough, and the shortest number is in the interval of scaled numbers that
      // are rounded to `x`. All floats were checked to have the required precision here
      val k = 8 - (((absBits >> 12) - 0x3F746) * 1233 >> 23)
      val pow10 = dp(k & 127)
      val p = absX * pow10
      val q = low32(p)
      val r = floatProductError(absX, pow10, dph(k & 127), p) + absX * dp((k & 127) + 128) + (p - q.toDouble)
      // The scaled half of the distance to the previous float, is corrected by 2^-44 or -2^-45 of it to include bounds of the
      // interval for even significands only. Has no branches, because the lowest bit of significands is hard to predict
      val h = (absX - (absX * 0.9999999284744263).toFloat.toDouble) * pow10 * (0.5000000000000284 - (absBits & 1) * 4.263256414560601E-14)
      val above = low32(r + h)
      val max = q + above
      val width = low32(h - r) + above // has a multiple of 10^n if the remainder of `max / 10^n` isn't greater
      val q3 = max / 1000
      if (max - q3 * 1000 <= width) packInt(sign, q3, 401 - k)
      else if ((absBits & 0x7FFFFF) == 0) fromAnyFloatLiteral(x) // the distance to the next float is greater for powers of 2
      else toLongFloatLiteral(sign, q, r, max, width, k)
    } else fromAnyFloatLiteral(x)
  }

  /**
    * Converts from `java.math.BigDecimal`, rounding half to even to 16 significant digits (or less for subnormal
    * values). The result is canonized. Overflows to infinity and underflows to zero.
    *
    * @param x the number to convert
    * @return the nearest value
    */
  def fromBigDecimal(x: BigDecimal): Decimal64 = fromAnyBigDecimal(x, 6) // RoundingMode.HALF_EVEN

  /**
    * Converts from `java.math.BigDecimal`, rounding to 16 significant digits (or less for subnormal values). The result is
    * canonized. Overflows to infinity for all rounding modes, except `RoundingMode.UNNECESSARY`.
    *
    * @param x the number to convert
    * @param roundingMode the rounding mode
    * @return the rounded value
    * @throws java.lang.ArithmeticException if the rounding mode is `RoundingMode.UNNECESSARY`, but rounding is required or in
    * case of overflow or underflow
    */
  def fromBigDecimal(x: BigDecimal, roundingMode: RoundingMode): Decimal64 = {
    if (roundingMode eq null) nullRoundingModeError()
    fromAnyBigDecimal(x, roundingMode.ordinal)
  }

  /**
    * Converts from `java.math.BigDecimal` exactly. The result is canonized.
    *
    * @param x the number to convert
    * @return a numerically equal value
    * @throws java.lang.ArithmeticException if rounding is required or in case of overflow or underflow
    */
  def fromBigDecimalExact(x: BigDecimal): Decimal64 = fromAnyBigDecimal(x, 7) // RoundingMode.UNNECESSARY

  /**
    * Returns bits of the provided value without any changes.
    *
    * @param x the value to convert
    * @return the bits in the binary integer significand format
    */
  def toUnderlying[U](x: Of[U]): Long = x

  extension (x: Decimal64) {
    /**
      * Adds the unit of measurement. Isn't compiled when the unit is neither provided nor known from the expected type.
      *
      * @tparam U the unit
      * @return the same number
      */
    inline def as[U]: Of[U] = summonFrom { // `Any` or `Nothing` are inferred for omitted units
      case _: (Any =:= U) => error("the unit is unknown, provide it like `as[\"price\"]`")
      case _: (Nothing =:= U) => error("the unit is unknown, provide it like `as[\"price\"]`")
      case _ => x
    }

    /**
      * Returns the square root, rounding the exact one half to even to 16 significant digits. The result is
      * canonized, never overflows or underflows. Isn't supported for numbers with units.
      *
      * @return the square root, this value if it is a positive infinity, or NaN if it is NaN or less than zero
      */
    def sqrt: Decimal64 = squareRoot(x, 6)

    /**
      * Returns the square root, rounding the exact one by the provided mode to 16 significant digits. The result is
      * canonized, never overflows or underflows. Isn't supported for numbers with units.
      *
      * @param roundingMode the rounding mode
      * @return the square root, this value if it is a positive infinity, or NaN if it is NaN or less than zero
      * @throws java.lang.ArithmeticException if the rounding mode is `RoundingMode.UNNECESSARY`, but rounding is required
      */
    def sqrt(roundingMode: RoundingMode): Decimal64 = {
      if (roundingMode eq null) nullRoundingModeError()
      squareRoot(x, roundingMode.ordinal)
    }
  }

  // Arithmetic operations without the rounding mode round half to even to 16 significant digits (or less for subnormal
  // values). All of them round only once. All values are canonized, so zeros are positive with the zero scale and NaNs have no
  // payload. The only exception is `0L` bits that fill new arrays, they are supported as an additional zero in arguments.
  extension [U](x: Of[U]) {
    /**
      * Removes the unit of measurement.
      *
      * @return the same number
      */
    inline def toDecimal64: Decimal64 = x

    /**
      * Returns the absolute value. Clears the sign bit only, so is always exact.
      *
      * @return the value without the sign, including zeros, infinities, and NaNs
      */
    def abs: Of[U] = canonizeZero(x & 0x7FFFFFFFFFFFFFFFL)

    /**
      * Returns the negated value. Is always exact, zeros and NaNs are canonized instead.
      *
      * @return the value with the opposite sign, including infinities
      */
    def unary_- : Of[U] =
      if (x << 11 == 0L) negateSpecial(x) // can be zero or non-finite
      else x ^ 0x8000000000000000L

    /**
      * Adds values, rounding the exact sum half to even to 16 significant digits. The result is canonized.
      *
      * @param y the value to add
      * @return the sum, or NaN if any argument is NaN or arguments are infinities with different signs
      */
    def +(y: Of[U]): Of[U] = fastAdd(x, y)

    /**
      * Adds values, rounding the exact sum to 16 significant digits.
      * The result is canonized. Overflows to infinity for all rounding modes, except `RoundingMode.UNNECESSARY`.
      *
      * @param y the value to add
      * @param roundingMode the rounding mode
      * @return the sum, or NaN if any argument is NaN or arguments are infinities with different signs
      * @throws java.lang.ArithmeticException if the rounding mode is `RoundingMode.UNNECESSARY`, but rounding is required or in
      * case of overflow
      */
    def +(y: Of[U], roundingMode: RoundingMode): Of[U] = {
      if (roundingMode eq null) nullRoundingModeError()
      val rm = roundingMode.ordinal
      if (rm == 6) Decimal64.+(x)(y) // RoundingMode.HALF_EVEN
      else addByMode(x, y, rm)
    }

    /**
      * Subtracts values, rounding the exact difference half to even to 16 significant digits. The result is canonized.
      *
      * @param y the value to subtract
      * @return the difference, or NaN if any argument is NaN or arguments are infinities with the same sign
      */
    def -(y: Of[U]): Of[U] = fastAdd(x, y ^ 0x8000000000000000L) // NaNs with the inverted sign are supported by `addNonFinite`

    /**
      * Subtracts values, rounding the exact difference to 16 significant digits.
      * The result is canonized. Overflows to infinity for all rounding modes, except `RoundingMode.UNNECESSARY`.
      *
      * @param y the value to subtract
      * @param roundingMode the rounding mode
      * @return the difference, or NaN if any argument is NaN or arguments are infinities with the same sign
      * @throws java.lang.ArithmeticException if the rounding mode is `RoundingMode.UNNECESSARY`, but rounding is required or in
      * case of overflow
      */
    def -(y: Of[U], roundingMode: RoundingMode): Of[U] = Decimal64.+(x)(Decimal64.unary_-(y), roundingMode)

    /**
      * Multiplies values, rounding the exact product half to even to 16 significant digits (or less for subnormal
      * values). The result is canonized, overflows to infinity, and underflows to zero.
      *
      * @param y the value to multiply by
      * @return the product, or NaN if any argument is NaN or zero is multiplied by infinity
      */
    def *(y: Decimal64): Of[U] = fastMultiply(x, y)

    /**
      * Multiplies values, rounding the exact product to 16 significant digits (or less for subnormal values).
      * The result is canonized. Overflows to infinity for all rounding modes, except `RoundingMode.UNNECESSARY`.
      *
      * @param y the value to multiply by
      * @param roundingMode the rounding mode
      * @return the product, or NaN if any argument is NaN or zero is multiplied by infinity
      * @throws java.lang.ArithmeticException if the rounding mode is `RoundingMode.UNNECESSARY`, but rounding is required or in
      * case of overflow or underflow
      */
    def *(y: Decimal64, roundingMode: RoundingMode): Of[U] = {
      if (roundingMode eq null) nullRoundingModeError()
      val rm = roundingMode.ordinal
      if (rm == 6) Decimal64.*(x)(y = y) // RoundingMode.HALF_EVEN
      else multiplyByMode(x, y, rm)
    }

    /**
      * Divides values, rounding the exact quotient half to even to 16 significant digits (or less for subnormal
      * values). The result is canonized, overflows to infinity, and underflows to zero. Never throws exceptions.
      *
      * @param y the value to divide by
      * @return the quotient, infinity if a non-zero value is divided by zero, or NaN if any argument is NaN or both of
      *         them are zeros or infinities
      */
    def /(y: Decimal64): Of[U] = fastDivide(x, y)

    /**
      * Divides values, rounding the exact quotient to 16 significant digits (or less for subnormal values).
      * The result is canonized. Overflows to infinity for all rounding modes, except `RoundingMode.UNNECESSARY`.
      *
      * @param y the value to divide by
      * @param roundingMode the rounding mode
      * @return the quotient, infinity if a non-zero value is divided by zero, or NaN if any argument is NaN or both of
      *         them are zeros or infinities
      * @throws java.lang.ArithmeticException if the rounding mode is `RoundingMode.UNNECESSARY`, but rounding is required or in
      * case of overflow or underflow
      */
    def /(y: Decimal64, roundingMode: RoundingMode): Of[U] = {
      if (roundingMode eq null) nullRoundingModeError()
      val rm = roundingMode.ordinal
      if (rm == 6) Decimal64./(x)(y = y) // RoundingMode.HALF_EVEN
      else {
        var z = divideRounded(x, y, rm)
        if (z == 0L) z = divideSlowly(x, y, 0, rm)
        z
      }
    }

    /**
      * Multiplies values and rounds the exact product only once: to the provided number of digits after the decimal point, or to 16
      * significant digits if less of them can be kept, so there is no double rounding as for `x * y` followed by
      * `round(scale, roundingMode)`. The result is canonized. Overflows to infinity for all rounding modes, except
      * `RoundingMode.UNNECESSARY`.
      *
      * @param y the value to multiply by
      * @param scale the number of digits after the decimal point to keep: 0 to round to an integer, or negative to round to
      *              tens, hundreds, etc.
      * @param roundingMode the rounding mode
      * @return the product, or NaN if any argument is NaN or zero is multiplied by infinity
      * @throws java.lang.ArithmeticException if the rounding mode is `RoundingMode.UNNECESSARY`, but rounding is required or in
      * case of overflow
      */
    def multiply(y: Decimal64, scale: Int, roundingMode: RoundingMode): Of[U] = {
      if (roundingMode eq null) nullRoundingModeError()
      multiplyToExponent(x, y, 398 - Math.max(Math.min(scale, 398), -999), roundingMode.ordinal)
    }

    /**
      * Divides values and rounds the exact quotient only once: to the provided number of digits after the decimal point, or to 16
      * significant digits if less of them can be kept, so there is no double rounding as for `x / y` followed by
      * `round(scale, roundingMode)`. The result is canonized. Overflows to infinity for all rounding modes, except
      * `RoundingMode.UNNECESSARY`.
      *
      * @param y the value to divide by
      * @param scale the number of digits after the decimal point to keep: 0 to round to an integer, or negative to round to
      *              tens, hundreds, etc.
      * @param roundingMode the rounding mode
      * @return the quotient, infinity if a non-zero value is divided by zero, or NaN if any argument is NaN or both of
      *         them are zeros or infinities
      * @throws java.lang.ArithmeticException if the rounding mode is `RoundingMode.UNNECESSARY`, but rounding is required or in
      * case of overflow
      */
    def divide(y: Decimal64, scale: Int, roundingMode: RoundingMode): Of[U] = {
      if (roundingMode eq null) nullRoundingModeError()
      divideToExponent(x, y, 398 - Math.max(Math.min(scale, 398), -999), roundingMode.ordinal)
    }

    /**
      * Returns the remainder of the division truncated to an integer, as `%` for `Double` and `BigDecimal.remainder` do. Is
      * always exact, the result is canonized and has the sign of this value.
      *
      * @param y the value to divide by
      * @return the remainder, this value if `y` is infinite, or NaN if any argument is NaN, this value is infinite, or `y` is
      *         zero
      */
    def %(y: Of[U]): Of[U] = fastRemainder(x, y)

    /**
      * Multiplies by `y` and adds `z`, rounding the exact result only once: half to even to 16 significant digits (or less
      * for subnormal values). The result is canonized, overflows to infinity, and underflows to zero.
      *
      * @param y the value to multiply by
      * @param z the value to add to the product
      * @return `x * y + z`, or NaN if any argument is NaN, zero is multiplied by infinity, or an infinite product is added to
      *         the infinity with a different sign
      */
    def fma(y: Decimal64, z: Of[U]): Of[U] = fastFma(x, y, z)

    /**
      * Multiplies by `y` and adds `z`, rounding the exact result only once: to 16 significant digits (or less for subnormal
      * values). The result is canonized. Overflows to infinity for all rounding modes, except `RoundingMode.UNNECESSARY`.
      *
      * @param y the value to multiply by
      * @param z the value to add to the product
      * @param roundingMode the rounding mode
      * @return `x * y + z`, or NaN if any argument is NaN, zero is multiplied by infinity, or an infinite product is added to
      *         the infinity with a different sign
      * @throws java.lang.ArithmeticException if the rounding mode is `RoundingMode.UNNECESSARY`, but rounding is required or in
      * case of overflow or underflow
      */
    def fma(y: Decimal64, z: Of[U], roundingMode: RoundingMode): Of[U] = {
      if (roundingMode eq null) nullRoundingModeError()
      val rm = roundingMode.ordinal
      if (rm == 6) Decimal64.fma(x)(y = y, z = z) // RoundingMode.HALF_EVEN
      else fmaRounded(x, y, z, rm)
    }

    /**
      * Rounds to the provided number of digits after the decimal point. The result is canonized, so has no trailing zeros up
      * to that scale, unlike results of `BigDecimal.setScale`. Values that have no digits to round, infinities, and NaNs are
      * returned as is, except `0L` bits that become the canonized zero. Overflows to infinity.
      *
      * @param scale the number of digits after the decimal point to keep: 0 to round to an integer, or negative to round to
      *              tens, hundreds, etc.
      * @param roundingMode the rounding mode
      * @return the rounded value
      * @throws java.lang.ArithmeticException if the rounding mode is `RoundingMode.UNNECESSARY`, but rounding is required
      */
    def round(scale: Int, roundingMode: RoundingMode): Of[U] = {
      if (roundingMode eq null) nullRoundingModeError()
      val rm = roundingMode.ordinal
      val h = (x >>> 32).toInt
      val e = h >>> 21 & 0x3FF
      val minExponent = 398 - Math.max(Math.min(scale, 398), -999)
      if (e > 750 || minExponent > 750) roundLarge(x, minExponent, rm)
      else if (e >= minExponent) canonizeZero(x)
      else {
        val sign = h & 0x80000000
        val m = (h & 0x1FFFFF) * dp(DP32) + unsigned(x.toInt)
        val pow10 = dp(Math.min(minExponent - e, 17))
        var q = Math.floor(m / pow10)
        val r = m - q * pow10 // exact
        val half = pow10 * 0.5
        var threshold = half // the minimal remainder to round away from zero
        if (rm == 6) { // RoundingMode.HALF_EVEN
          if ((low32(q) & 1) == 0) threshold += 1.0
        } else if (rm != 4) threshold = roundingThreshold(sign, r, half, rm) // RoundingMode.HALF_UP
        if (r >= threshold) q += 1.0
        packDouble(sign, q, minExponent)
      }
    }

    /**
      * Rounds to a multiple of the provided tick, like prices to a multiple of 0.05. Is exact when the multiple has up to 16
      * significant digits, unlike `divide(tick, 0, roundingMode) * tick`, otherwise the multiple is rounded to them using the
      * same rounding mode. The result is canonized. Overflows to infinity.
      *
      * Use `round` for ticks that are powers of 10, it gives the same result with less work: `x.round(2, roundingMode)` instead
      * of rounding to a multiple of 0.01.
      *
      * @param tick the difference between adjacent multiples, its sign is ignored
      * @param roundingMode the rounding mode
      * @return the rounded value, this value if it is infinite, or NaN if any argument is NaN, or `tick` is zero or infinite
      * @throws java.lang.ArithmeticException if the rounding mode is `RoundingMode.UNNECESSARY`, but rounding is required
      */
    def roundTo(tick: Of[U], roundingMode: RoundingMode): Of[U] = {
      if (roundingMode eq null) nullRoundingModeError()
      val rm = roundingMode.ordinal
      val xh = (x >>> 32).toInt
      val yh = (tick >>> 32).toInt
      val e1 = xh >>> 21 & 0x3FF
      val e2 = yh >>> 21 & 0x3FF
      var m, m2, d = 0.0
      // large significands and non-finite values have exponents that are greater than 767 here
      if (e1 > 750 || e2 > 750 || {
        val de = e1 - e2
        m = ((xh & 0x1FFFFF) * dp(DP32) + unsigned(x.toInt)) * dp(Math.min(Math.max(de, 0), 16))
        m2 = (yh & 0x1FFFFF) * dp(DP32) + unsigned(tick.toInt)
        d = m2 * dp(Math.min(Math.max(-de, 0), 16))
        m == 0.0 || d == 0.0 || d + m > 9007199254740991.0
      }) roundToAny(x, tick, rm)
      else {
        val sign = xh & 0x80000000
        var q = Math.floor(m / d)
        val r = (m - q * d) * 2.0 // exact, as other operations here
        var threshold = d // the minimal doubled remainder to round away from zero
        if (rm == 6) { // RoundingMode.HALF_EVEN
          if ((low32(q) & 1) == 0) threshold += 1.0
        } else if (rm != 4) threshold = roundingThreshold(sign, r, d, rm) // RoundingMode.HALF_UP
        if (r >= threshold) q += 1.0
        packDouble(sign, q * m2, e2) // the significand of the tick isn't scaled to avoid removing of added trailing zeros
      }
    }

    // Comparison operations scale the significand of the argument with the greater exponent by the difference of exponents.
    // Results are exact because the other significand is less than 2^53, while rounded products are not less than 2^53.

    /**
      * Compares numeric values. NaNs are equal to
      * each other and greater than any other value, as for `java.lang.Double.compare`.
      *
      * @param y the value to compare with
      * @return a negative number, zero, or a positive number if this value is less than, equal to, or greater than `y`
      */
    def compareTo(y: Of[U]): Int =
      if (isLarge(x, y)) compareAny(x, y)
      else {
        val de = biasedExponent(x) - biasedExponent(y)
        val a = signedSignificand(x) * dp(Math.min(Math.max(de, 0), 16))
        val b = signedSignificand(y) * dp(Math.min(Math.max(-de, 0), 16))
        (if (a > b) 1 else 0) - (if (a < b) 1 else 0)
      }

    /**
      * Checks if this value is numerically less than `y`.
      *
      * @param y the value to compare with
      * @return the result of the check, always `false` if any argument is NaN
      */
    def <(y: Of[U]): Boolean =
      if (isLarge(x, y)) isLess(x, y, 0)
      else {
        val de = biasedExponent(x) - biasedExponent(y)
        val a = signedSignificand(x) * dp(Math.min(Math.max(de, 0), 16))
        val b = signedSignificand(y) * dp(Math.min(Math.max(-de, 0), 16))
        a < b
      }

    /**
      * Checks if this value is numerically less than or equal to `y`.
      *
      * @param y the value to compare with
      * @return the result of the check, always `false` if any argument is NaN
      */
    def <=(y: Of[U]): Boolean =
      if (isLarge(x, y)) isLess(x, y, 1)
      else {
        val de = biasedExponent(x) - biasedExponent(y)
        val a = signedSignificand(x) * dp(Math.min(Math.max(de, 0), 16))
        val b = signedSignificand(y) * dp(Math.min(Math.max(-de, 0), 16))
        a <= b
      }

    /**
      * Checks if this value is numerically greater than `y`.
      *
      * @param y the value to compare with
      * @return the result of the check, always `false` if any argument is NaN
      */
    def >(y: Of[U]): Boolean = Decimal64.<(y)(x)

    /**
      * Checks if this value is numerically greater than or equal to `y`.
      *
      * @param y the value to compare with
      * @return the result of the check, always `false` if any argument is NaN
      */
    def >=(y: Of[U]): Boolean = Decimal64.<=(y)(x)

    /**
      * Checks if values are numerically equal. Differs from `==` for NaNs and for `0L` bits that fill new arrays, which are
      * equal to zero.
      *
      * @param y the value to compare with
      * @return the result of the check, always `false` if any argument is NaN
      */
    def ===(y: Of[U]): Boolean = {
      val zero = 0x31C0000000000000L
      x == y && x != 0x7C00000000000000L || x + y == zero && (x == zero || y == zero) // the last check is for `0L` bits
    }

    /**
      * Checks if values are not numerically equal. Differs from `!=` for NaNs and for `0L` bits that fill new arrays, which
      * are equal to zero.
      *
      * @param y the value to compare with
      * @return the result of the check, always `true` if any argument is NaN
      */
    def =!=(y: Of[U]): Boolean = !Decimal64.===(x)(y)

    /**
      * Returns the numerically least of two values.
      *
      * @param y the value to compare with
      * @return the canonized least value, or NaN if any argument is NaN
      */
    def min(y: Of[U]): Of[U] = {
      var z = y
      if (isLarge(x, y)) {
        if (isLess(x, y, 0) || Decimal64.isNaN(x)) z = x
      } else if (isLessFinite(x, y)) z = x
      canonizeZero(z)
    }

    /**
      * Returns the numerically greatest of two values.
      *
      * @param y the value to compare with
      * @return the canonized greatest value, or NaN if any argument is NaN
      */
    def max(y: Of[U]): Of[U] = {
      var z = x
      if (isLarge(x, y)) {
        if (isLess(x, y, 0) || Decimal64.isNaN(y)) z = y
      } else if (isLessFinite(x, y)) z = y
      canonizeZero(z)
    }

    /**
      * Limits this value by the provided range.
      *
      * @param min the least value of the range
      * @param max the greatest value of the range
      * @return the canonized nearest value of the range, or NaN if any argument is NaN
      * @throws java.lang.IllegalArgumentException if `min` is greater than `max` and this value is not NaN
      */
    def clamp(min: Of[U], max: Of[U]): Of[U] =
      if (isLarge(x, min) || isLarge(max, max)) clampAny(x, min, max)
      else {
        val m = signedSignificand(x)
        val m1 = signedSignificand(min)
        val m2 = signedSignificand(max)
        val e = biasedExponent(x)
        val e1 = biasedExponent(min)
        val e2 = biasedExponent(max)
        if (isLessDecoded(m2, e2, m1, e1)) illegalRangeError()
        var z = x
        if (isLessDecoded(m, e, m1, e1)) z = min
        else if (isLessDecoded(m2, e2, m, e)) z = max
        canonizeZero(z)
      }

    /**
      * Checks if this value is NaN.
      *
      * @return the result of the check
      */
    def isNaN: Boolean = (x >>> 32).toInt == 0x7C000000

    /**
      * Checks if this value is zero.
      *
      * @return the result of the check
      */
    def isZero: Boolean = x == 0x31C0000000000000L || x == 0L

    /**
      * Returns the sign of this value.
      *
      * @return -1, 0, or 1 if this value is less than, equal to, or greater than zero, or 0 for NaN
      */
    def signum: Int = {
      var s = 0
      if (x != 0x31C0000000000000L && x != 0L && x != 0x7C00000000000000L) s = (x >>> 32).toInt >> 31 | 1
      s
    }

    /**
      * Checks if this value is neither infinite nor NaN.
      *
      * @return the result of the check
      */
    def isFinite: Boolean = ((x >>> 32).toInt & 0x78000000) != 0x78000000

    /**
      * Converts to `Int`, discarding the fractional part, as `Double.toInt` does.
      *
      * @return the integer part, `Int.MinValue` or `Int.MaxValue` in case of overflow or infinity, or 0 for NaN
      */
    def toInt: Int = {
      val h = (x >>> 32).toInt
      if ((h & 0x60000000) == 0x60000000) largeToInt(x)
      else truncate(h, x.toInt).toInt // returns the minimal or maximal value in case of overflow
    }

    /**
      * Converts to `Long`, discarding the fractional part, as `Double.toLong` does.
      *
      * @return the integer part, `Long.MinValue` or `Long.MaxValue` in case of overflow or infinity, or 0 for NaN
      */
    def toLong: Long = {
      val h = (x >>> 32).toInt
      if ((h & 0x60000000) == 0x60000000) largeToLong(x)
      else {
        val z = truncate(h, x.toInt)
        val a = Math.abs(z)
        if (a < 9007199254740992.0 || a >= 1.0E19) z.toLong // returns the minimal or maximal value in case of overflow
        else scaleUpToLong(x)
      }
    }

    /**
      * Converts to `Int` exactly.
      *
      * @return the same number
      * @throws java.lang.ArithmeticException if the value has a non-zero fractional part, overflows `Int`, is infinite or NaN
      */
    def toIntExact: Int = {
      val h = (x >>> 32).toInt
      val e = h >>> 21 & 0x3FF
      if (e >= 398 && e <= 420) {
        val z = scaleUp(h, x.toInt, e) // is exact when it is less than 2^53
        val r = low32(z)
        if (r.toDouble != z) overflowOrUnderflowError()
        r
      } else {
        val z = toAnyLongExact(x)
        val r = z.toInt
        if (r.toLong != z) overflowOrUnderflowError()
        r
      }
    }

    /**
      * Converts to `Long` exactly.
      *
      * @return the same number
      * @throws java.lang.ArithmeticException if the value has a non-zero fractional part, overflows `Long`, is infinite or NaN
      */
    def toLongExact: Long = {
      val h = (x >>> 32).toInt
      val e = h >>> 21 & 0x3FF
      var z = 9007199254740992.0
      if (e >= 398 && e <= 420) z = scaleUp(h, x.toInt, e)
      if (Math.abs(z) < 9007199254740992.0) long(low32(Math.floor(z * 2.3283064365386963E-10)), low32(z))
      else toAnyLongExact(x)
    }

    /**
      * Converts to `Double`, rounding half to even. Overflows to infinity and underflows to zero.
      *
      * @return the nearest number, infinity for infinities, or NaN for NaNs
      */
    def toDouble: Double = {
      val h = (x >>> 32).toInt
      val de = (h >>> 21 & 0x3FF) - 398
      if (de >= -22 && de <= 22) { // both operands are exact
        val d = (h & 0x1FFFFF) * dp(DP32) + unsigned(x.toInt)
        var z = d
        if (de < 0) z /= dp(-de)
        else z *= dp(de)
        if (h < 0) z = -z
        z
      } else toDoubleByProduct(x)
    }

    /**
      * Converts to `Float`, rounding half to even only once, unlike `toDouble.toFloat`.
      *
      * @return the nearest number, infinity in case of overflow, or NaN for NaN
      */
    def toFloat: Float = {
      val h = (x >>> 32).toInt
      var hi = h & 0x1FFFFF
      var e = h >>> 21 & 0x3FF
      if ((h & 0x60000000) == 0x60000000) {
        hi = h & 0x7FFFF | 0x200000
        e = h >>> 19 & 0x3FF
      }
      if (e < 334 || e > 461) toAnyFloat(x)
      else {
        var f = positiveToFloat(hi * dp(DP32) + unsigned(x.toInt), long(hi, x.toInt), e)
        if (h < 0) f = -f
        f
      }
    }

    /**
      * Converts to `java.math.BigDecimal` exactly, without trailing zeros, so scales of whole numbers can be
      * negative. Values that aren't less than `1E+370` by the absolute value can have trailing zeros, their scale is -369.
      *
      * @return a numerically equal number
      * @throws java.lang.IllegalArgumentException if the value is infinite or NaN
      */
    def toBigDecimal: BigDecimal = {
      if (x == 0L) return BigDecimal.ZERO
      val largeMask = 0x6000000000000000L
      var m = x & 0x1FFFFFFFFFFFFFL
      var offset = 53
      if ((x & largeMask) == largeMask) {
        val infinity = 0x7800000000000000L
        if ((x & infinity) == infinity) nonFiniteNumberError()
        m = largeSignificand(x)
        offset = 51
      }
      if (x < 0L) m = -m
      BigDecimal.valueOf(m, 398 - ((x >>> offset).toInt & 0x3FF))
    }

    /**
      * Converts to a string in the same way as `toScientificString` does. Is used by the `d64` interpolator by default.
      *
      * @return the exact decimal representation that has up to 23 characters, or `NaN`, `Infinity`, or `-Infinity`
      */
    def show: String = Decimal64.toScientificString(x)

    /**
      * Converts to a string without an exponent, as `BigDecimal.toPlainString` does.
      *
      * @return the exact decimal representation that has up to 401 characters, or `NaN`, `Infinity`, or `-Infinity`
      */
    def toPlainString: String = {
      if (x == 0L) return "0"
      val largeMask = 0x6000000000000000L
      var m = x & 0x1FFFFFFFFFFFFFL
      var offset = 53
      if ((x & largeMask) == largeMask) {
        val infinity = 0x7800000000000000L
        if ((x & infinity) == infinity) return nonFiniteToString(x)
        m = largeSignificand(x)
        offset = 51
      }
      toPlain(x, m.toString, 398 - ((x >>> offset).toInt & 0x3FF))
    }

    /**
      * Converts to a string in the same way as values are written to JSON: without an exponent for the same range as for
      * `Double`, from `0.001` (inclusive) to `10000000` (exclusive) by the absolute value, otherwise with it, like `1.23E+7`.
      *
      * @return the exact decimal representation that has up to 23 characters, or `NaN`, `Infinity`, or `-Infinity`
      */
    def toScientificString: String = {
      if (x == 0L) return "0"
      val largeMask = 0x6000000000000000L
      var m = x & 0x1FFFFFFFFFFFFFL
      var offset = 53
      if ((x & largeMask) == largeMask) {
        val infinity = 0x7800000000000000L
        if ((x & infinity) == infinity) return nonFiniteToString(x)
        m = largeSignificand(x)
        offset = 51
      }
      val scale = 398 - ((x >>> offset).toInt & 0x3FF)
      val digits = m.toString
      val e = digits.length + ~scale
      if (e >= -3 && e < 7) toPlain(x, digits, scale)
      else toScientific(x, digits, e)
    }

    /**
      * Returns the signed significand, so the value is `unscaledValue * 10^-scale`.
      *
      * @return a number from -9999999999999999 to 9999999999999999
      * @throws java.lang.IllegalArgumentException if the value is infinite or NaN
      */
    def unscaledValue: Long = {
      val largeMask = 0x6000000000000000L
      var m = x & 0x1FFFFFFFFFFFFFL
      if ((x & largeMask) == largeMask) {
        val infinity = 0x7800000000000000L
        if ((x & infinity) == infinity) nonFiniteNumberError()
        m = largeSignificand(x)
      }
      if (x < 0L) m = -m
      m
    }

    /**
      * Returns the scale, so the value is `unscaledValue * 10^-scale`.
      *
      * @return a number from -369 to 398
      * @throws java.lang.IllegalArgumentException if the value is infinite or NaN
      */
    def scale: Int = {
      if (x == 0L) return 0
      val largeMask = 0x6000000000000000L
      var offset = 53
      if ((x & largeMask) == largeMask) {
        val infinity = 0x7800000000000000L
        if ((x & infinity) == infinity) nonFiniteNumberError()
        offset = 51
      }
      398 - ((x >>> offset).toInt & 0x3FF)
    }

    // Operations that change the unit. The 1st parameter has other name to select operations above by `y = ...` where units are
    // indistinguishable. They are inlined to calls of operations above, so evidences aren't evaluated in runtime

    /**
      * Multiplies values with different units in the same way as for [[Decimal64]].
      */
    @targetName("multiplyUnits")
    inline def *[V, W](value: Of[V])(using inline evidence: CanMultiply[U, V, W]): Of[W] =
      Decimal64.*(x.asInstanceOf[Decimal64])(y = value.asInstanceOf[Decimal64]).asInstanceOf[Of[W]]

    /**
      * Multiplies values with different units in the same way as for [[Decimal64]].
      */
    @targetName("multiplyUnits")
    inline def *[V, W](value: Of[V], roundingMode: RoundingMode)(using inline evidence: CanMultiply[U, V, W]): Of[W] =
      Decimal64.*(x.asInstanceOf[Decimal64])(y = value.asInstanceOf[Decimal64], roundingMode = roundingMode).asInstanceOf[Of[W]]

    /**
      * Divides values with units in the same way as for [[Decimal64]].
      */
    @targetName("divideUnits")
    inline def /[V, W](value: Of[V])(using inline evidence: CanDivide[U, V, W]): Of[W] =
      Decimal64./(x.asInstanceOf[Decimal64])(y = value.asInstanceOf[Decimal64]).asInstanceOf[Of[W]]

    /**
      * Divides values with units in the same way as for [[Decimal64]].
      */
    @targetName("divideUnits")
    inline def /[V, W](value: Of[V], roundingMode: RoundingMode)(using inline evidence: CanDivide[U, V, W]): Of[W] =
      Decimal64./(x.asInstanceOf[Decimal64])(y = value.asInstanceOf[Decimal64], roundingMode = roundingMode).asInstanceOf[Of[W]]

    /**
      * Multiplies values with different units and rounds only once in the same way as for [[Decimal64]].
      */
    @targetName("multiplyUnits")
    inline def multiply[V, W](value: Of[V], scale: Int, roundingMode: RoundingMode)(using inline evidence: CanMultiply[U, V, W]): Of[W] =
      Decimal64.multiply(x.asInstanceOf[Decimal64])(y = value.asInstanceOf[Decimal64], scale = scale, roundingMode = roundingMode).asInstanceOf[Of[W]]

    /**
      * Divides values with units and rounds only once in the same way as for [[Decimal64]].
      */
    @targetName("divideUnits")
    inline def divide[V, W](value: Of[V], scale: Int, roundingMode: RoundingMode)(using inline evidence: CanDivide[U, V, W]): Of[W] =
      Decimal64.divide(x.asInstanceOf[Decimal64])(y = value.asInstanceOf[Decimal64], scale = scale, roundingMode = roundingMode).asInstanceOf[Of[W]]

    /**
      * Multiplies by a value with a different unit and adds `z` in the same way as for [[Decimal64]].
      */
    @targetName("fmaUnits")
    inline def fma[V, W](value: Of[V], z: Of[W])(using inline evidence: CanMultiply[U, V, W]): Of[W] =
      Decimal64.fma(x.asInstanceOf[Decimal64])(y = value.asInstanceOf[Decimal64], z = z.asInstanceOf[Decimal64]).asInstanceOf[Of[W]]

    /**
      * Multiplies by a value with a different unit and adds `z` in the same way as for [[Decimal64]].
      */
    @targetName("fmaUnits")
    inline def fma[V, W](value: Of[V], z: Of[W], roundingMode: RoundingMode)(using inline evidence: CanMultiply[U, V, W]): Of[W] =
      Decimal64.fma(x.asInstanceOf[Decimal64])(y = value.asInstanceOf[Decimal64], z = z.asInstanceOf[Decimal64], roundingMode = roundingMode).asInstanceOf[Of[W]]
  }

  // Supports any numbers and scales
  @noinline
  private def fromAnySignificand(sign: Int, m: Long, scale: Int, rm: Int): Decimal64 =
    if (m == 0L) 0x31C0000000000000L
    else if (scale > 398) roundToExponent(sign, m, scale - 398, 0, rm)
    else {
      val infinity = 0x7800000000000000L
      val z = fromLargeSignificand(sign, m, 398 - Math.max(scale, -1000), rm) // greater exponents overflow too
      if (rm == 7 && (z & infinity) == infinity) overflowOrUnderflowError() // RoundingMode.UNNECESSARY
      z
    }

  // Rounds off the provided number of digits at least to have the minimal exponent or greater, requires a non-zero number. Greater
  // exponents than supported give infinity
  @noinline
  private def roundToExponent(sign: Int, significand: Long, minDigits: Int, minExponent: Int, rm: Int): Decimal64 = {
    var m = significand // is used as an unsigned value
    var d = minDigits
    if (d < 3) { // up to 19 digits can be rounded to 16
      if (isAbove(m, 999999999999999999L)) d = 3
      else if (m > 99999999999999999L) d = 2
    }
    val e = minExponent + d - minDigits // is greater than the minimal one up to 3
    if (d > 18) {
      if (d > 19) m = 1L // is less than a half of the last digit
      else if (isAbove(m, 9223372036854775806L)) {
        m = 9223372036854775806L // is rounded in the same way, but is less than any threshold for rounding to zero
      }
      d = 19
    }
    val pow10 = pow10s(d)
    val q = divideByPow10(m, d)
    val r = m - q * pow10
    val half = pow10 >>> 1
    var threshold = (~q & 1L) + half
    if (rm != 6) threshold = roundingThreshold(signOfInt(sign), r, half, rm) // RoundingMode.HALF_EVEN
    m = (~r + threshold >>> 63) + q
    packHalvesOfInput(sign, (m >>> 32).toInt, m.toInt, e)
  }

  // Supports any significands and non-negative biased exponents, rounding increases them up to 3
  @noinline
  private def fromLargeSignificand(sign: Int, significand: Long, exponent: Int, rm: Int): Decimal64 = {
    val m = significand // is used as an unsigned value
    var hi = (m >>> 32).toInt
    var lo = m.toInt
    var e = exponent
    if (hi < 0 || isNonCanonical(hi, lo)) {
      // 1 for numbers that are less than 10^17, 2 for less than 10^18, or 3 for others
      val digits = ((99999999999999999L - m >>> 63) + (999999999999999999L - m >>> 63)).toInt + 1
      val pow10 = dp(digits)
      val p = low32(pow10)
      // The error of the estimated quotient is less than 3, so after subtraction of 4 it isn't greater than the exact one
      val q = (unsigned(hi) * dp(DP32) + unsigned(lo)) / pow10 - 4.0
      val ql = low32(q)
      val r0 = lo - ql * p // less than 9000, exact in spite of overflows
      var dq = low32(r0 / pow10)
      val r = r0 - dq * p
      val half = p >> 1
      var threshold = half // the minimal remainder to round away from zero
      if (rm == 6) threshold += ~(ql ^ dq) & 1 // RoundingMode.HALF_EVEN
      else if (rm != 4) threshold = Math.min(roundingThreshold(sign, r.toDouble, half.toDouble, rm), 2147483647.0).toInt // RoundingMode.HALF_UP
      if (r >= threshold) dq += 1
      hi = low32(q * 2.3283064365386963E-10)
      lo = ql + dq
      if (isAbove(ql, lo)) hi += 1
      e += digits
    }
    packHalvesOfInput(sign, hi, lo, e)
  }

  // Rounds down to an integer after dropping from 1 to 19 digits of numbers up to 2^63. Drops up to 6 digits at once by
  // the long division by 32-bit parts, all operations are exact
  @noinline
  private def divideByPow10(m: Long, digits: Int): Long = {
    var hi = unsigned((m >>> 32).toInt)
    var lo = unsigned(m.toInt)
    var n = digits
    while (n > 0) {
      val pow10 = dp(Math.min(n, 6))
      val q = Math.floor(hi / pow10)
      lo = Math.floor(((hi - q * pow10) * dp(DP32) + lo) / pow10)
      hi = q
      n -= 6
    }
    long(low32(hi), low32(lo))
  }

  // Supports any numbers. Decimal numbers of up to 15 digits differ from their doubles by less than 2 units of the 16th digit
  @noinline
  private def fromAnyDoubleLiteral(x: Double): Long = {
    val infinity = 0x7800000000000000L
    val largeMask = 0x6000000000000000L
    var z: Long = fromDouble(x)
    if ((z & infinity) != infinity) {
      var m = z & 0x1FFFFFFFFFFFFFL
      var offset = 53
      if ((z & largeMask) == largeMask) {
        m = largeSignificand(z)
        offset = 51
      }
      if (m >= 1000000000000000L) { // has 16 digits
        val q = (m + 5L) / 10L
        if (Math.abs(m - q * 10L) <= 2L) {
          val r = pack(z & 0x8000000000000000L, q, ((z >>> offset).toInt & 0x3FF) + 1)
          if (Decimal64.toDouble(r) == x) z = r
        }
      }
    }
    z
  }

  // Drops up to 2 digits of the number that is scaled to 9 digits. Is a separate method to let browsers inline `fromFloatLiteral`
  @noinline
  private def toLongFloatLiteral(sign: Int, q: Int, r: Double, max: Int, width: Int, k: Int): Long = {
    // All numbers that are divisible by 100 are divisible by 10 too, so the sum of masks gives the number of digits to drop
    val q1 = max / 10
    val q2 = max / 100
    val mask1 = width - (max - q1 * 10) >> 31
    val mask2 = width - (max - q2 * 100) >> 31
    val masks = mask1 + mask2
    // An even number that is close to the result, so the distance to it is rounded half to even as the result should be
    val m = (((max - q1 & mask1) + q1 - q2 & mask2) + q2) & -2
    val d = ((q - (100 - (mask2 & 90) - (mask1 & 9)) * m).toDouble + r) * dp(-2 - masks & 127)
    long(400 - k + masks << 21 | sign, low32(d + 6755399441055744.0 - 6755399441055744.0) + m) // 2^52 + 2^51 is used for rounding
  }

  // Supports any numbers, including zeros, non-finite and subnormal ones, and powers of 2
  @noinline
  private def fromAnyFloatLiteral(x: Float): Long = {
    val absX = Math.abs(x.toDouble)
    if (absX > 0.0 && absX <= 3.4028234663852886E38) {
      var sign = 0
      if (x < 0.0f) sign = 0x80000000
      // Scales to 5 or 6 digits. Only one number of up to 6 digits can be rounded to normal floats, and 9 digits are always
      // enough
      var k = 4 - (((java.lang.Double.doubleToRawLongBits(absX) >>> 52).toInt - 1023) * 315653 >> 20)
      if (absX < 1.1754943508222875E-38) k -= 5 // less digits can be enough for subnormal floats
      var m = 0.0
      while ({
        val pow10 = dp(k & 127)
        val p = absX * pow10
        m = Math.floor(p)
        val r = floatProductError(absX, pow10, dph(k & 127), p) + absX * dp((k & 127) + 128) + (p - m)
        if (r > 0.5 || r == 0.5 && (m.toInt & 1) != 0) m += 1.0
        val f = positiveToFloat(m, long(m), 398 - k)
        k += 1
        f.toDouble != absX
      }) ()
      packDouble(sign, m, 399 - k)
    } else fromAnyDouble(x.toDouble, 6) // RoundingMode.HALF_EVEN
  }

  // Supports any numbers, including zeros, non-finite ones, and those that are close to ties
  @noinline
  private def fromAnyDouble(x: Double, rm: Int): Long =
    if (x == 0.0) 0x31C0000000000000L
    else if (Math.abs(x) <= 1.7976931348623157E308) fromFiniteDouble(x, rm)
    else if (x != x) 0x7C00000000000000L
    else java.lang.Double.doubleToRawLongBits(x) & 0x8000000000000000L | 0x7800000000000000L

  // Supports any non-zero finite numbers. The exact value multiplied by 10^k is estimated using a 128-bit approximation of the power
  // of 10 with an error up to 2^-69. The minimal non-zero distance to the nearest integer or to a half between them is 2^-62.8 for
  // all doubles (was calculated by continued fractions), so 64 fractional bits are enough
  @noinline
  private def fromFiniteDouble(x: Double, rm: Int): Long = {
    val bits = java.lang.Double.doubleToRawLongBits(x)
    var m = bits & 0xFFFFFFFFFFFFFL
    var s = (bits >>> 52).toInt & 0x7FF
    if (s == 0) s = 1
    else m |= 0x10000000000000L
    s -= 1075
    var k = 15 - Math.floor(Math.log10(Math.abs(x))).toInt // from -293 to 339, or differs by 1
    var q, r = 0L
    while ({
      val j = (k + 304) / 19 - 16
      val pow10 = pow10s(k - j * 19)
      var lo = 0L
      val hi = unsignedMultiplyFull(m, pow10, v => lo = v)
      var n = java.lang.Long.numberOfLeadingZeros(hi)
      var h = hi << n | lo >>> 1 >>> ~n // the highest 64 bits of the exact product
      var l = lo << n
      if (hi == 0L) {
        n = java.lang.Long.numberOfLeadingZeros(lo)
        h = lo << n
        l = 0L
        n += 64
      }
      val i = (j << 1) + 36
      val ph = widePow10s(i)
      val pl = widePow10s(i + 1)
      val w = n - s - (j * 2068207 >> 15) - 65 // number of fractional bits in the highest 64 bits of the result, from 9
      // The lowest 2 bits are dropped to have only one carry, 4 is greater than the total error to get exact values rounded up
      var product = 0L // the lowest 64 bits
      val productHigh = unsignedMultiplyFull(h, ph, v => product = v)
      val low = (unsignedMultiplyHigh(h, pl) >>> 2) + (unsignedMultiplyHigh(ph, l) >>> 2) + (product >>> 2) + 4L
      val high = productHigh + (low >>> 62)
      val rest = high << -w | low << 2 >>> w // 64 fractional bits, is 0 for integers and 2^63 for ties only
      q = high >>> w
      r = 0L // the doubled remainder of division by 4 that has the same order with 0 and the half as the exact one
      if (rest > 0L) r = 1L
      else if (rest < 0L) {
        q += 1L
        r = -1L
        if (rest == 0x8000000000000000L) r = -4L
      }
      !hasSixteenDigits(q, r)
    }) {
      if (q > 5000000000000000L) k -= 1
      else k += 1
    }
    val sign = bits & 0x8000000000000000L
    pack(sign, roundQuotient(sign, q, r, 4L, rm), 398 - k)
  }

  // 64-bit unsigned multiplication was adopted from the great Hacker's Delight function
  // (Henry S. Warren, Hacker's Delight, Addison-Wesley, 2nd edition, Fig. 8.2)
  // https://doc.lagout.org/security/Hackers%20Delight.pdf
  private def unsignedMultiplyHigh(x: Long, y: Long): Long = {
    val xl = x & 0xFFFFFFFFL
    val xh = x >>> 32
    val yl = y & 0xFFFFFFFFL
    val yh = y >>> 32
    val t = xh * yl + (xl * yl >>> 32)
    xh * yh + (t >>> 32) + (xl * yh + (t & 0xFFFFFFFFL) >>> 32)
  }

  // Returns the highest 64 bits of the unsigned product and passes the lowest ones, that are composed from the same products
  // of 32-bit parts
  private inline def unsignedMultiplyFull(x: Long, y: Long, inline low: Long => Unit): Long = {
    val xl = x & 0xFFFFFFFFL
    val xh = x >>> 32
    val yl = y & 0xFFFFFFFFL
    val yh = y >>> 32
    val ll = xl * yl
    val t = xh * yl + (ll >>> 32)
    val w = xl * yh + (t & 0xFFFFFFFFL)
    low(w << 32 | ll & 0xFFFFFFFFL)
    xh * yh + (t >>> 32) + (w >>> 32)
  }

  private def fromAnyBigDecimal(x: BigDecimal, rm: Int): Decimal64 = {
    val e = 398 - x.scale
    if (x.precision <= 16 && !isAbove(e, 767)) { // can be stored as is
      val u = x.unscaledValue.longValue // much faster than `x.scaleByPowerOfTen(x.scale).longValue` in browsers
      var hi = (u >>> 32).toInt
      var lo = u.toInt
      val sign = hi & 0x80000000
      if (hi < 0) {
        lo = -lo
        hi = ~hi
        if (lo == 0) hi += 1
      }
      packHalvesOfInput(sign, hi, lo, e)
    } else round(x, rm)
  }

  // Rounds off up to 64 digits when exponents are far enough from their limits, so overflow and underflow are not possible
  @noinline
  private def round(x: BigDecimal, rm: Int): Decimal64 = {
    val digits = x.precision - 16
    val scale = x.scale
    var e = 398 - scale
    if (digits <= 0 || digits > 64 || isAbove(e, 700)) roundExtreme(x, rm)
    else if (digits < 3) fromLargeSignificand(x.signum & 0x80000000, Math.abs(x.unscaledValue.longValue), e, rm)
    else {
      val m =
        if (digits > 18) roundBig(x, digits, rm)
        else round(x.unscaledValue, digits, rm)
      e += digits
      packHalvesOfInput(x.signum & 0x80000000, (m >>> 32).toInt, m.toInt, e)
    }
  }

  // Supports any numbers of digits and exponents
  @noinline
  private def roundExtreme(x: BigDecimal, rm: Int): Decimal64 = {
    if (x.signum == 0) 0x31C0000000000000L
    else {
      val sign = x.signum & 0x8000000000000000L
      val precision = x.precision
      val scale = x.scale
      val exponent = 398L - scale // biased, can be out of the supported range
      val magnitude = precision + exponent
      if (magnitude < 0L || magnitude > 783L) {
        if (rm == 7) overflowOrUnderflowError() // RoundingMode.UNNECESSARY
        if (magnitude >= 0L) sign | 0x7800000000000000L
        else pack(sign, roundRemainder(sign, 0L, 1L, 10L, rm), 0) // is less than 0.1 of the least value
      } else {
        val e = Math.max(Math.min(Math.max(precision - 16, 0) + exponent, 767L), 0L)
        val digits = (e - exponent).toInt // number of digits to round (including for subnormal values) or of zeros to add if negative
        val m =
          if (digits > 18) roundBig(x, digits, rm)
          else if (precision > 18) round(x.unscaledValue, digits, rm)
          else {
            val m = Math.abs(x.unscaledValue.longValue)
            if (digits <= 0) pow10s(-digits) * m
            else roundDigits(sign, m, digits, rm)
          }
        packHalvesOfInput((sign >>> 32).toInt, (m >>> 32).toInt, m.toInt, e.toInt)
      }
    }
  }

  // Rounds off more than 18 digits, avoids slow division of `BigInteger` values if the estimated quotient isn't close to a tie
  @noinline
  private def roundBig(x: BigDecimal, digits: Int, rm: Int): Long = {
    if (rm == 7) { // RoundingMode.UNNECESSARY, multiples of 10^n are multiples of 2^n too
      if (x.unscaledValue.getLowestSetBit < digits) roundingError()
    } else if (digits < 1024) {
      val u = x.unscaledValue
      val bits = u.bitLength
      val s = (digits * 1741647 >>> 19) + 62 - bits // from 7 to 65
      if (s < 63) {
        var m = u.shiftRight(bits - 63).longValue // is rounded down
        m ^= m >> 63 // the absolute value rounded down, or less by 1 for exact negative ones, without allocation by `u.abs`
        // The quotient multiplied by 2^s, the error is less than 2
        val q = Math.multiplyHigh(m, BigReciprocals.values(digits - 19))
        val half = 1L << s - 1
        val rest = (half << 1) - 1L & q
        val distance = Math.abs(rest - half)
        if (rm > 3) { // RoundingMode.HALF_UP, RoundingMode.HALF_DOWN, or RoundingMode.HALF_EVEN
          if (distance > 2L) return q + half >>> s
        } else if (distance < half - 4L) { // isn't close to an integer
          return roundRemainder(x.signum & 0x8000000000000000L, q >>> s, 1L, 4L, rm)
        }
      }
    }
    val scale = x.scale - digits
    var mode = rm
    if (rm == 7) mode = 6 // RoundingMode.UNNECESSARY is replaced by RoundingMode.HALF_EVEN
    val rounded = x.setScale(scale, RoundingMode.valueOf(mode))
    if (rm == 7 && rounded.compareTo(x) != 0) roundingError() // RoundingMode.UNNECESSARY
    Math.abs(rounded.unscaledValue.longValue)
  }

  // Avoids slow division of `BigInteger` values
  @noinline
  private def round(x: BigInteger, digits: Int, rm: Int): Long = {
    val pow10 = pow10s(digits)
    val inv = dp(128 - digits)
    // The error of the estimated quotient is less than 5, so after subtraction of 4 it isn't greater than the exact one
    val q = (Math.abs(x.doubleValue) * inv).toLong - 4L
    var m = x.longValue
    if (x.signum < 0) m = -m
    val r0 = m - q * pow10 // less than 9 * 10^18, exact in spite of overflows
    // Gives either the right correction or the next one, then the exact remainder selects from them
    val dq = (r0.toDouble * inv + 0.0000001).toInt
    val r = r0 - dq * pow10
    val correction = r >> 63
    roundRemainder(x.signum & 0x8000000000000000L, q + dq + correction, (pow10 & correction) + r, pow10, rm)
  }

  // Rounds off from 1 to 18 digits
  @noinline
  private def roundDigits(sign: Long, m: Long, digits: Int, rm: Int): Long = {
    val pow10 = pow10s(digits)
    val q = divideByPow10(m, digits)
    roundRemainder(sign, q, m - q * pow10, pow10, rm)
  }

  // Requires a quotient that is rounded down and its remainder
  private def roundRemainder(sign: Long, q: Long, r: Long, pow10: Long, rm: Int): Long = {
    var m = q
    if (r != 0L) {
      val doubledR = r << 1
      if (rm == 6) { // RoundingMode.HALF_EVEN
        if (doubledR + (m & 1L) > pow10) m += 1L
      } else if (doubledR < pow10) m = roundQuotient(sign, m, doubledR, pow10, rm)
      else m = roundQuotient(sign, m + 1L, doubledR - (pow10 << 1), pow10, rm)
    }
    m
  }

  private inline def isNonCanonical(hi: Int, lo: Int): Boolean =
    hi > 0x2386F2 || hi == 0x2386F2 && (lo ^ 0x80000000) >= (0x6FC10000 ^ 0x80000000)

  private inline def low32(x: Double): Int = (x.asInstanceOf[js.Dynamic] | 0.asInstanceOf[js.Dynamic]).asInstanceOf[Int]

  private inline def unsigned(x: Int): Double = (x.asInstanceOf[js.Dynamic] >>> 0.asInstanceOf[js.Dynamic]).asInstanceOf[Double]

  private inline def long(hi: Int, lo: Int): Long = hi.toLong << 32 | lo & 0xFFFFFFFFL

  // An exact conversion of integers from 0 to 2^63
  private inline def long(x: Double): Long = long(low32(x * 2.3283064365386963E-10), low32(x))

  private inline val DP32 = 256

  // The exact difference between the product of doubles and the rounded one using the algorithm of Dekker
  private inline def productError(x: Double, y: Double, p: Double): Double = {
    val cx = x * 134217729.0
    val xh = cx - (cx - x)
    val xl = x - xh
    val cy = y * 134217729.0
    val yh = cy - (cy - y)
    val yl = y - yh
    xl * yl - (p - xh * yh - xl * yh - xh * yl)
  }

  // The same as `productError`, but for a power of 10 with its high part from `dph`
  private inline def pow10ProductError(x: Double, y: Double, yh: Double, p: Double): Double = {
    val cx = x * 134217729.0
    val xh = cx - (cx - x)
    val xl = x - xh
    val yl = y - yh
    xl * yl - (p - xh * yh - xl * yh - xh * yl)
  }

  private inline def bits(hi: Int, lo: Int): Int =
    if (hi != 0) 64 - Integer.numberOfLeadingZeros(hi)
    else 32 - Integer.numberOfLeadingZeros(lo)

  // Requires a non-negative number and up to 18 digits to add
  private def scaleUpExact(m: Long, digits: Int): Long = {
    val pow10 = pow10s(digits)
    val p = pow10 * m
    if ((Math.multiplyHigh(pow10, m) | p >>> 63) != 0L) overflowOrUnderflowError()
    p
  }

  // Supports any values. Those with negative exponents aren't integers, because canonized significands have no trailing zeros
  @noinline
  private def toAnyLongExact(x: Long): Long = {
    val largeMask = 0x6000000000000000L
    var m = x & 0x1FFFFFFFFFFFFFL
    var offset = 53
    if ((x & largeMask) == largeMask) {
      val infinity = 0x7800000000000000L
      if ((x & infinity) == infinity) overflowOrUnderflowError()
      m = largeSignificand(x)
      offset = 51
    }
    val digits = ((x >>> offset).toInt & 0x3FF) - 398
    if (m != 0L) { // can be `0L` bits
      if (digits < 0) roundingError()
      if (digits > 18) overflowOrUnderflowError()
      m = scaleUpExact(m, digits)
    }
    if (x < 0L) m = -m
    m
  }

  // Accumulates up to 9 first and up to 9 next digits in ints to avoid slow operations with longs
  private def parse(s: String, rm: Int): Decimal64 = {
    val len = s.length
    if (len == 0) numberFormatError()
    var ch: Int = s.charAt(0)
    var sign, pos = 0
    if (ch == '-') sign = 0x80000000
    if (ch == '-' || ch == '+') pos = 1
    val from = pos
    var dot = -1
    var m1 = 0
    while (m1 < 100000000 && pos < len && {
      ch = s.charAt(pos)
      ch >= '0' && ch <= '9' || ch == '.' && dot < 0
    }) {
      if (ch == '.') dot = pos
      else m1 = m1 * 10 + (ch - '0')
      pos += 1
    }
    var m2 = 0
    var pow10 = 1
    if (m1 >= 100000000) {
      while (pow10 < 1000000000 && pos < len && {
        ch = s.charAt(pos)
        ch >= '0' && ch <= '9' || ch == '.' && dot < 0
      }) {
        if (ch == '.') dot = pos
        else {
          m2 = m2 * 10 + (ch - '0')
          pow10 *= 10
        }
        pos += 1
      }
    }
    if (pos < len && s.charAt(pos) < ':') parseLong(s, pos, dot, m1, m2, sign, rm) // can have more digits
    else {
      var count = pos - from
      var scale = 0
      if (dot >= 0) {
        scale = ~dot + pos
        count -= 1
      }
      if (count == 0) parseNonFinite(s, from, signOfInt(sign))
      else {
        // fails if the rest doesn't start with 'e' or 'E', so on any illegal character or the second point too
        if (pos < len) scale = (scale - parseExponent(s, pos)).toInt // saturates on int overflow
        val m = m1.toDouble * pow10 + m2 // is exact when it is less than 2^53
        val e = 398 - scale // is out of the supported range in case of overflow too
        if (m < 9007199254740992.0 && !isAbove(e, 767)) packInput(sign, m, e)
        else if (pow10 >= 100000000) fromDigits(m1, m2, pow10, scale, sign, rm)
        else fromSignificand(sign, Math.multiplyFull(m1, pow10) + m2, scale, rm)
      }
    }
  }

  // Continues parsing after 18 significant digits. The last of them is made odd if any of the rest isn't 0, that doesn't affect
  // rounding because 2 digits are rounded off at least
  @noinline
  private def parseLong(s: String, from: Int, dotPos: Int, m1: Int, m2: Int, sign: Int, rm: Int): Decimal64 = {
    val len = s.length
    var pos = from
    var dot = dotPos
    var ch, dropped, sticky = 0
    while (pos < len && {
      ch = s.charAt(pos)
      ch >= '0' && ch <= '9' || ch == '.' && dot < 0
    }) {
      if (ch == '.') dot = pos
      else {
        dropped += 1
        if (ch != '0') sticky = 1
      }
      pos += 1
    }
    var scale = -dropped.toDouble
    if (dot >= 0) scale += ~dot + pos
    if (pos < len) scale -= parseExponent(s, pos)
    fromDigits(m1, m2 | sticky, 1000000000, scale.toInt, sign, rm) // the scale saturates on int overflow
  }

  // Converts from `m1 * pow10 + m2` that has 17 or 18 digits
  @noinline
  private def fromDigits(m1: Int, m2: Int, pow10: Int, scale: Int, sign: Int, rm: Int): Decimal64 = {
    var h = pow10
    var l = m2
    var e = 398 - scale // is out of the supported range in case of overflow too
    if (!isAbove(e, 764) && (rm == 6 || rm == 7)) { // RoundingMode.HALF_EVEN, RoundingMode.UNNECESSARY
      // Round to 16 digits without slow operations with longs
      var digits = 1
      var divisor = 10
      if (pow10 == 1000000000) {
        digits = 2
        divisor = 100
      }
      h = 10000000
      l = m2 / divisor
      val r = m2 - l * divisor
      if (r != 0 && rm == 7) roundingError() // RoundingMode.UNNECESSARY
      if ((r << 1) + (l & 1) > divisor) l += 1 // rounds half to even
      e += digits
    }
    val m = m1.toDouble * h + l // is exact when it is less than 2^53
    if (m < 9007199254740992.0 && !isAbove(e, 767)) packInput(sign, m, e)
    else fromSignificand(sign, Math.multiplyFull(m1, h) + l, 398 - e, rm)
  }

  private def parseExponent(s: String, from: Int): Double = {
    val len = s.length
    var pos = from
    var ch = s.charAt(pos)
    pos += 1
    if (ch != 'e' && ch != 'E' || pos == len) numberFormatError()
    ch = s.charAt(pos)
    val isNeg = ch == '-'
    if (isNeg || ch == '+') pos += 1
    if (pos == len) numberFormatError()
    var e = 0.0 // to avoid int overflow and slow operations with longs
    while (pos < len) {
      ch = s.charAt(pos)
      if (ch < '0' || ch > '9') numberFormatError()
      e = e * 10 + (ch - '0')
      pos += 1
    }
    if (isNeg) e = -e
    e
  }

  @noinline
  private def parseNonFinite(s: String, from: Int, sign: Long): Decimal64 =
    if (s.length == from + 8 && s.endsWith("Infinity")) sign | 0x7800000000000000L
    else {
      if (s != "NaN") numberFormatError()
      0x7C00000000000000L
    }

  // Requires infinity or NaN
  @noinline
  private def nonFiniteToString(x: Long): String =
    if (Decimal64.isNaN(x)) "NaN"
    else if (x < 0L) "-Infinity"
    else "Infinity"

  // Requires finite values
  private[decimal64] def finiteSignificand(x: Long): Long =
    if ((x & 0x6000000000000000L) == 0x6000000000000000L) largeSignificand(x)
    else x & 0x1FFFFFFFFFFFFFL

  // Requires finite values
  private def finiteUnscaledValue(x: Long): Long = {
    var m = finiteSignificand(x)
    if (x < 0L) m = -m
    m
  }

  // Requires finite values
  private[decimal64] def finiteScale(x: Long): Int = {
    var offset = 53
    if ((x & 0x6000000000000000L) == 0x6000000000000000L) offset = 51
    398 - ((x >>> offset).toInt & 0x3FF)
  }

  private def toPlain(x: Long, digits: String, scale: Int): String = {
    var s = digits
    if (scale <= 0) {
      if (scale < 0) s += zeros(-scale)
    } else {
      val n = digits.length - scale
      if (n > 0) s = digits.substring(0, n) + "." + digits.substring(n)
      else s = zerosWithDot(-n) + digits
    }
    if (x < 0L) s = "-" + s
    s
  }

  private def toScientific(x: Long, digits: String, e: Int): String = {
    var s = digits
    if (digits.length > 1) s = digits.substring(0, 1) + "." + digits.substring(1)
    if (e < 0) s = s + "E" + e
    else s = s + "E+" + e
    if (x < 0L) s = "-" + s
    s
  }

  // Requires a non-negative power, that isn't greater than 22 for exact results
  private[decimal64] def powerOf10(i: Int): Double = dp(i)

  private[decimal64] def spaces(n: Int): String =
    if (n <= 64) "                                                                ".substring(0, n)
    else " ".repeat(n)

  private[decimal64] inline def isLarge(x: Long): Boolean = ((x >>> 32).toInt & 0x60000000) == 0x60000000

  // Requires finite values with significands that are less than 2^53
  private[decimal64] def smallSignificand(x: Long): Double = ((x >>> 32).toInt & 0x1FFFFF) * 4294967296.0 + unsigned(x.toInt)

  // Requires finite non-zero values
  private[decimal64] def digitCount(x: Long): Int = {
    var n = 16
    if (!isLarge(x)) {
      val h = (x >>> 32).toInt & 0x1FFFFF
      var bits = 64 - Integer.numberOfLeadingZeros(h)
      if (h == 0) bits = 32 - Integer.numberOfLeadingZeros(x.toInt)
      n = bits * 1233 >>> 12
      if (smallSignificand(x) >= dp(n)) n += 1
    }
    n
  }

  // Returns "0." and the provided number of zeros after it
  private[decimal64] def zerosWithDot(n: Int): String =
    if (n <= 64) "0.0000000000000000000000000000000000000000000000000000000000000000".substring(0, n + 2)
    else "0." + zeros(n)

  // Substrings of the constant are faster than repeated strings
  private[decimal64] def zeros(n: Int): String =
    if (n <= 64) "0000000000000000000000000000000000000000000000000000000000000000".substring(0, n)
    else "0".asInstanceOf[js.Dynamic].repeat(n).asInstanceOf[String]

  // Replaces `0L` bits that fill new arrays
  private inline def canonizeZero(x: Long): Long = {
    var z = x
    if (z == 0L) z = 0x31C0000000000000L
    z
  }

  // Requires finite values with significands that are less than 2^53
  private inline def isLessFinite(x: Long, y: Long): Boolean =
    isLessDecoded(signedSignificand(x), biasedExponent(x), signedSignificand(y), biasedExponent(y))

  // Requires signed significands that are less than 2^53 by the absolute value and their biased exponents
  private inline def isLessDecoded(m1: Double, e1: Int, m2: Double, e2: Int): Boolean = {
    val de = e1 - e2
    m1 * dp(Math.min(Math.max(de, 0), 16)) < m2 * dp(Math.min(Math.max(-de, 0), 16))
  }

  @noinline
  private def clampAny(x: Long, min: Long, max: Long): Decimal64 =
    if (Decimal64.isNaN(x) || Decimal64.isNaN(min) || Decimal64.isNaN(max)) 0x7C00000000000000L
    else {
      if (isLess(max, min, 0)) illegalRangeError()
      var z = x
      if (isLess(x, min, 0)) z = min
      else if (isLess(max, x, 0)) z = max
      canonizeZero(z)
    }

  // Checks if any of arguments has a significand that is not less than 2^53 or is non-finite
  private inline def isLarge(x: Long, y: Long): Boolean = {
    val xh = (x >>> 32).toInt
    val yh = (y >>> 32).toInt
    ((xh << 1 & xh | yh << 1 & yh) & 0x40000000) != 0
  }

  private inline def biasedExponent(x: Long): Int = (x >>> 53).toInt & 0x3FF

  private inline def signedSignificand(x: Long): Double = {
    val h = (x >>> 32).toInt
    ((h & 0x1FFFFF) * dp(DP32) + unsigned(x.toInt)) * (1.0 - (h >>> 31 << 1))
  }

  // The following methods support any arguments, they are used when arguments or results are out of the range of fast paths

  @noinline
  private def compareAny(x: Long, y: Long): Int = {
    val significandMask = 0x1FFFFFFFFFFFFFL
    val largeMask = 0x6000000000000000L
    val exponentMask = 0x7FE0000000000000L
    var m1 = x & significandMask
    var m2 = y & significandMask
    var shift1, shift2 = 0
    if ((x & largeMask) == largeMask) {
      val infinity = 0x7800000000000000L
      if ((x & infinity) == infinity) return compareNonFinite(x, y)
      m1 = largeSignificand(x)
      shift1 = 2
    }
    if ((y & largeMask) == largeMask) {
      val infinity = 0x7800000000000000L
      if ((y & infinity) == infinity) return compareNonFinite(x, y)
      m2 = largeSignificand(y)
      shift2 = 2
    }
    var k1, k2 = 0L
    if (m1 != 0L) {
      val n1 = digitCounts(java.lang.Long.numberOfLeadingZeros(m1)) + m1 >>> 58
      k1 = pow10s(16 - n1.toInt) * m1 + (x << shift1 & exponentMask) + (n1 << 53) ^ x >> 63
    }
    if (m2 != 0L) {
      val n2 = digitCounts(java.lang.Long.numberOfLeadingZeros(m2)) + m2 >>> 58
      k2 = pow10s(16 - n2.toInt) * m2 + (y << shift2 & exponentMask) + (n2 << 53) ^ y >> 63
    }
    val d = k1 - k2
    // Branchless version of `java.lang.Long.compare`, the sign of the difference is inverted in case of overflow
    (((d ^ k1) & (k1 ^ k2) ^ d) >> 63).toInt | ((d | -d) >>> 63).toInt
  }

  @noinline
  private def divideAny(x: Long, y: Long): Long = {
    val significandMask = 0x1FFFFFFFFFFFFFL
    val largeMask = 0x6000000000000000L
    var m1 = x & significandMask
    var m2 = y & significandMask
    var offset1, offset2 = 53
    if ((x & largeMask) == largeMask) {
      val infinity = 0x7800000000000000L
      if ((x & infinity) == infinity) return divideNonFinite(x, y)
      m1 = largeSignificand(x)
      offset1 = 51
    }
    if ((y & largeMask) == largeMask) {
      val infinity = 0x7800000000000000L
      if ((y & infinity) == infinity) return divideNonFinite(x, y)
      m2 = largeSignificand(y)
      offset2 = 51
    }
    if (m1 == 0L || m2 == 0L) return divideZero(x, y, m1, m2)
    divideSignificands((x ^ y) & 0x8000000000000000L, m1, m2,
      ((x >>> offset1).toInt & 0x3FF) - ((y >>> offset2).toInt & 0x3FF) + 398)
  }

  @noinline
  private def canonizeAny(x: Long): Long = {
    val h = (x >>> 32).toInt
    val l = x.toInt
    val hi = h & 0x7FFFF | 0x200000
    val e = h >>> 19 & 0x3FF
    if ((h & 0x60000000) != 0x60000000 || e > 750 || isNonCanonical(hi, l)) canonizeExtreme(x)
    else if ((l & 1) != 0) x
    else {
      val q = (hi * dp(DP32) + unsigned(l)) / 10.0 // the dividend is exact for even values
      if (Math.floor(q) != q) x
      else stripZeros(h & 0x80000000, q, e + 1)
    }
  }

  // Supports zeros, non-finite numbers, non-canonical encodings, and any exponents
  @noinline
  private def canonizeExtreme(x: Long): Long = {
    val largeMask = 0x6000000000000000L
    val signMask = 0x8000000000000000L
    var m = x & 0x1FFFFFFFFFFFFFL
    var offset = 53
    if ((x & largeMask) == largeMask) {
      val infinity = 0x7800000000000000L
      if ((x & infinity) == infinity) return canonizeNonFinite(x)
      m = largeSignificand(x)
      if (m > 9999999999999999L) m = 0L // non-canonical encoding
      offset = 51
    }
    val e = (x >>> offset).toInt & 0x3FF
    if (e > 750) packExtreme(x & signMask, m, e)
    else 0x31C0000000000000L // non-canonical encoding
  }

  // Checks for 1 or 2 trailing zeros at first, unlike `packDouble` that is tuned for results of arithmetic operations. Returns
  // `bits` if there are no trailing zeros. m < 2^53, 0 <= e <= 750
  private inline def removeZerosOfInput(sign: Int, m: Double, e: Int, inline bits: Long): Long = {
    val q1 = m / 10.0
    if (Math.floor(q1) != q1) bits
    else {
      val q2 = q1 / 10.0
      if (Math.floor(q2) != q2) long(low32(q1 * 2.3283064365386963E-10) | (e + 1) << 21 | sign, low32(q1))
      else stripZeros(sign, q2, e + 2)
    }
  }

  // Canonizes arguments of constructors, 0 <= m < 2^53
  private def packInput(sign: Int, m: Double, e: Int): Long =
    if (isAbove(e, 750)) packExtreme(signOfInt(sign), long(m), e)
    else removeZerosOfInput(sign, m, e, long(low32(m * 2.3283064365386963E-10) | e << 21 | sign, low32(m)))

  // Canonizes arguments of constructors, 0 <= m <= 10^16
  private def packHalvesOfInput(sign: Int, hi: Int, lo: Int, e: Int): Long =
    if (isAbove(e, 750)) packExtreme(signOfInt(sign), long(hi, lo), e)
    else if (hi < 0x200000) removeZerosOfInput(sign, hi * 4294967296.0 + unsigned(lo), e, long(e << 21 | hi | sign, lo))
    else packHalves(sign, hi, lo, e)

  // m < 2^53, 0 <= e <= 750
  private def packDouble(sign: Int, m: Double, e: Int): Long = {
    val q = m / 10.0
    if (Math.floor(q) != q) long(low32(m * 2.3283064365386963E-10) | e << 21 | sign, low32(m))
    else stripZeros(sign, q, e + 1)
  }

  private def stripZeros(sign: Int, m0: Double, e0: Int): Long = {
    var m = m0
    var e = e0
    if (m == 0.0) return 0x31C0000000000000L
    var q = m / 100000000.0
    if (Math.floor(q) == q) { m = q; e += 8 }
    q = m / 10000.0
    if (Math.floor(q) == q) { m = q; e += 4 }
    q = m / 100.0
    if (Math.floor(q) == q) { m = q; e += 2 }
    q = m / 10.0
    if (Math.floor(q) == q) { m = q; e += 1 }
    long(low32(m * 2.3283064365386963E-10) | e << 21 | sign, low32(m))
  }

  // 0 < m <= 10^6, 0 <= e <= 750
  private def packInt(sign: Int, significand: Int, exponent: Int): Long = {
    var m = significand
    var e = exponent
    var q = m / 100
    if (q * 100 == m) {
      m = q
      e += 2
      q = m / 100
      if (q * 100 == m) {
        m = q
        e += 2
        q = m / 100
        if (q * 100 == m) {
          m = q
          e += 2
        }
      }
    }
    q = m / 10
    if (q * 10 == m) {
      m = q
      e += 1
    }
    long(e << 21 | sign, m)
  }

  // 0 <= m <= 10^16, 0 <= e <= 750
  private def packLong(sign: Int, m: Long, e: Int): Long = packHalves(sign, (m >>> 32).toInt, m.toInt, e)

  private def packHalves(sign: Int, hi: Int, lo: Int, e: Int): Long = {
    val q = (hi * dp(DP32) + unsigned(lo)) / 10.0 // the dividend is exact for even values
    if ((lo & 1) == 0 && Math.floor(q) == q) stripZeros(sign, q, e + 1)
    else if (hi < 0x200000) long(e << 21 | hi | sign, lo)
    else long(hi & 0x7FFFF | e << 19 | sign | 0x60000000, lo)
  }

  private def fastMultiply(x: Long, y: Long): Long = {
    val xh = (x >>> 32).toInt
    val yh = (y >>> 32).toInt
    if (((xh << 1 & xh | yh << 1 & yh) & 0x40000000) != 0) fastMultiplyLarge(x, y)
    else {
      val xl = x.toInt
      val yl = y.toInt
      fastMultiplyExact(x, y, xh, xl, yh, yl, xh >>> 21 & 0x3FF, xh & 0x1FFFFF,
        yh >>> 21 & 0x3FF, yh & 0x1FFFFF, true, 6) // RoundingMode.HALF_EVEN
    }
  }

  @noinline
  private def fastMultiplyLarge(x: Long, y: Long): Long = {
    val xh = (x >>> 32).toInt
    val xl = x.toInt
    val yh = (y >>> 32).toInt
    val yl = y.toInt
    var offset1 = 21
    var h1 = xh & 0x1FFFFF
    var offset2 = 21
    var h2 = yh & 0x1FFFFF
    if ((xh & 0x78000000) == 0x78000000 || (yh & 0x78000000) == 0x78000000) return multiplyLarge(x, y)
    if ((xh & 0x60000000) == 0x60000000) {
      offset1 = 19
      h1 = xh & 0x7FFFF | 0x200000
    }
    if ((yh & 0x60000000) == 0x60000000) {
      offset2 = 19
      h2 = yh & 0x7FFFF | 0x200000
    }
    fastMultiplyDecoded(x, y, xh, xl, yh, yl, xh >>> offset1 & 0x3FF, h1, yh >>> offset2 & 0x3FF, h2)
  }

  @noinline
  private def fastMultiplyDecoded(x: Long, y: Long, xh: Int, xl: Int, yh: Int, yl: Int, e1: Int, h1: Int, e2: Int, h2: Int): Long =
    fastMultiplyFinite(x, y, xh, xl, yh, yl, e1, h1, e2, h2, true, 6) // RoundingMode.HALF_EVEN

  // For significands that are less than 2^53, so remainders are calculated without `Long` operations
  private inline def fastMultiplyExact(x: Long, y: Long, xh: Int, xl: Int, yh: Int, yl: Int, e1: Int, h1: Int, e2: Int, h2: Int,
                                       inline isHalfEven: Boolean, rm: Int): Long = {
    val m1 = h1 * dp(DP32) + unsigned(xl)
    val m2 = h2 * dp(DP32) + unsigned(yl)
    val e = e1 + e2 - 398
    val sign = (xh ^ yh) & 0x80000000
    val p = m1 * m2
    if (isAbove(e, 730)) (inline if (isHalfEven) multiplyLarge(x, y) else 0L)
    else if (p <= 9007199254740991.0) packDouble(sign, p, e)
    else {
      var d = ((bits(h1, xl) + bits(h2, yl) - 2) * 315653 >> 20) - 15 // number of digits to round or less by 1, from 0 to 16
      var pow10 = dp(d)
      if (pow10 * 1.000000000000001E16 <= p) {
        d += 1
        pow10 *= 10.0 // exact
      }
      if (d <= 0) {
        val m = long(h1, xl) * long(h2, yl)
        if (m <= 10000000000000000L) packLong(sign, m, e)
        else (inline if (isHalfEven) multiplyLarge(x, y) else 0L) // slightly greater than 10^16, but less than the threshold
      } else {
        val inv = dp(128 - d)
        val q0 = Math.floor(p * inv) // with an error up to 8
        var dq, r2 = 0.0
        if (p < 9.0E24) { // errors of both products are less than 2^30, so the exact difference is restored by its lowest 32 bits
          val r = p - q0 * pow10
          val rest = r + (xl * yl - low32(q0) * low32(pow10) - low32(r)).toDouble
          dq = Math.floor(rest * inv + 0.5)
          r2 = rest - dq * pow10
        } else {
          // Exact products by Dekker's algorithm, all differences are exact
          val c1 = m1 * 134217729.0
          val a1 = c1 - (c1 - m1)
          val b1 = m1 - a1
          val c2 = m2 * 134217729.0
          val a2 = c2 - (c2 - m2)
          val b2 = m2 - a2
          val c3 = q0 * 134217729.0
          val a3 = c3 - (c3 - q0)
          val b3 = q0 - a3
          val a4 = dph(d)
          val b4 = pow10 - a4
          val p2 = q0 * pow10
          val rh = p - p2
          val rl = (((a1 * a2 - p) + a1 * b2 + b1 * a2) + b1 * b2) - (((a3 * a4 - p2) + a3 * b4 + b3 * a4) + b3 * b4)
          dq = Math.floor((rh + rl) * inv + 0.5)
          r2 = ((rh - dq * a4) + rl) - dq * b4
        }
        val half = pow10 * 0.5
        inline if (isHalfEven) {
          if (Math.abs(r2) >= half) {
            val odd = ((low32(q0) + low32(dq)) & 1) != 0
            if (r2 > half || r2 == half && odd) dq += 1.0
            else if (-half > r2 || -half == r2 && odd) dq -= 1.0
          }
          packQuotient(sign, q0, dq, e + d, x, y, 0)
        } else packRoundedQuotient(sign, q0, dq, r2, Math.abs(r2) - half, e + d, rm)
      }
    }
  }

  private inline def fastMultiplyFinite(x: Long, y: Long, xh: Int, xl: Int, yh: Int, yl: Int, e1: Int, h1: Int, e2: Int, h2: Int,
                                        inline isHalfEven: Boolean, rm: Int): Long = {
    // rounded for odd values that are greater than 2^53
    val m1 = h1 * dp(DP32) + unsigned(xl)
    val m2 = h2 * dp(DP32) + unsigned(yl)
    val e = e1 + e2 - 398
    val sign = (xh ^ yh) & 0x80000000
    val p = m1 * m2
    if (isAbove(e, 730)) (inline if (isHalfEven) multiplyLarge(x, y) else 0L)
    else if (p <= 9007199254740991.0) packDouble(sign, p, e)
    else {
      var d = ((bits(h1, xl) + bits(h2, yl) - 2) * 315653 >> 20) - 15 // number of digits to round or less by 1, from 0 to 16
      var pow10 = dp(d)
      if (pow10 * 1.000000000000001E16 <= p) {
        d += 1
        pow10 *= 10.0 // exact
      }
      if (d <= 0) {
        val m = long(h1, xl) * long(h2, yl)
        if (m <= 10000000000000000L) packLong(sign, m, e)
        else (inline if (isHalfEven) multiplyLarge(x, y) else 0L) // slightly greater than 10^16, but less than the threshold
      } else {
        val inv = dp(128 - d)
        val q0 = Math.floor(p * inv) // with an error up to 8
        val r = long(h1, xl) * long(h2, yl) - long(q0) * long(pow10) // exact in spite of overflows
        val rh = (r >> 32).toInt * dp(DP32)
        val rl = unsigned(r.toInt)
        var dq = Math.floor((rh + rl) * inv + 0.5)
        val r2 = (rh - dq * pow10) + rl // exact
        val half = pow10 * 0.5
        inline if (isHalfEven) {
          if (Math.abs(r2) >= half) {
            val odd = ((low32(q0) + low32(dq)) & 1) != 0
            if (r2 > half || r2 == half && odd) dq += 1.0
            else if (-half > r2 || -half == r2 && odd) dq -= 1.0
          }
          packQuotient(sign, q0, dq, e + d, x, y, 0)
        } else packRoundedQuotient(sign, q0, dq, r2, Math.abs(r2) - half, e + d, rm)
      }
    }
  }

  private def packQuotient(sign: Int, q0: Double, dq: Double, e: Int, x: Long, y: Long, op: Int): Long = {
    val q = q0 + dq
    if (q <= 9007199254740991.0) packDouble(sign, q, e)
    else {
      val m = long(q0) + low32(dq).toLong
      if (m <= 10000000000000000L) packLong(sign, m, e)
      else if (op == 0) multiplyLarge(x, y)
      else divideAny(x, y)
    }
  }

  private def fastDivide(x: Long, y: Long): Long = {
    val xh = (x >>> 32).toInt
    val yh = (y >>> 32).toInt
    if (((xh << 1 & xh | yh << 1 & yh) & 0x40000000) != 0) fastDivideLarge(x, y)
    else {
      val xl = x.toInt
      val yl = y.toInt
      fastDivideExact(x, y, xh, xl, yh, yl, xh >>> 21 & 0x3FF, xh & 0x1FFFFF,
        yh >>> 21 & 0x3FF, yh & 0x1FFFFF, true, 6) // RoundingMode.HALF_EVEN
    }
  }

  @noinline
  private def fastDivideLarge(x: Long, y: Long): Long = {
    val xh = (x >>> 32).toInt
    val xl = x.toInt
    val yh = (y >>> 32).toInt
    val yl = y.toInt
    var offset1 = 21
    var h1 = xh & 0x1FFFFF
    var offset2 = 21
    var h2 = yh & 0x1FFFFF
    if ((xh & 0x78000000) == 0x78000000 || (yh & 0x78000000) == 0x78000000) return divideAny(x, y)
    if ((xh & 0x60000000) == 0x60000000) {
      offset1 = 19
      h1 = xh & 0x7FFFF | 0x200000
    }
    if ((yh & 0x60000000) == 0x60000000) {
      offset2 = 19
      h2 = yh & 0x7FFFF | 0x200000
    }
    fastDivideDecoded(x, y, xh, xl, yh, yl, xh >>> offset1 & 0x3FF, h1, yh >>> offset2 & 0x3FF, h2)
  }

  @noinline
  private def fastDivideDecoded(x: Long, y: Long, xh: Int, xl: Int, yh: Int, yl: Int, e1: Int, h1: Int, e2: Int, h2: Int): Long =
    fastDivideFinite(x, y, xh, xl, yh, yl, e1, h1, e2, h2, true, 6) // RoundingMode.HALF_EVEN

  // For significands that are less than 2^53, so remainders are calculated without `Long` operations
  private inline def fastDivideExact(x: Long, y: Long, xh: Int, xl: Int, yh: Int, yl: Int, e1: Int, h1: Int, e2: Int, h2: Int,
                                       inline isHalfEven: Boolean, rm: Int): Long = {
    val m1 = h1 * dp(DP32) + unsigned(xl)
    val m2 = h2 * dp(DP32) + unsigned(yl)
    if (m1 == 0.0 || m2 <= 1.0) {
      val e = e1 - e2 + 398
      if (m1 == 0.0 || m2 == 0.0 || isAbove(e, 750)) (inline if (isHalfEven) divideAny(x, y) else 0L)
      else packDouble((xh ^ yh) & 0x80000000, m1, e) // is divided by a power of 10, the maximal exponent allows trailing zeros
    } else {
      val inv = 1.0 / m2 // the only division
      val ratio = m1 * inv
      // The ratio is in the range from 2^(n - 2) to 2^n, where `n` is the difference of bit lengths increased by 1, so after
      // scaling by the greatest power of 10 that keeps it less than 10^16 it can be less than 10^15, but not than 2.5 * 10^14
      var k = 16777216 - (bits(h1, xl) - bits(h2, yl) + 1) * 315653 >> 20 // from 0 to 31
      var pow10 = dp(k)
      var q0 = ratio * pow10
      if (q0 < 1.000000000000001E15) {
        k += 1
        pow10 *= 10.0
        q0 = ratio * pow10
      }
      val e = e1 - e2 + 398 - k
      if (isAbove(e, 750)) (inline if (isHalfEven) divideAny(x, y) else 0L)
      else {
        q0 = Math.floor(q0)
        var dq, r2 = 0.0
        val p = m1 * pow10
        if (p < 9.0E24) { // see comments in `fastMultiplyExact`
          val r = p - q0 * m2
          val rest = r + (xl * pow10s(k).toInt - low32(q0) * yl - low32(r)).toDouble
          dq = Math.floor(rest * inv + 0.5)
          r2 = rest - dq * m2
        } else {
          var n1 = m1
          if (k > 22) { // greater powers of 10 are not exact, but the scaled dividend is less than 2^53 / 10^6
            n1 *= dp(k - 22)
            pow10 = 1.0E22
          }
          val p1 = n1 * pow10
          val c1 = n1 * 134217729.0
          val a1 = c1 - (c1 - n1)
          val b1 = n1 - a1
          val a2 = dph(Math.min(k, 22))
          val b2 = pow10 - a2
          val c3 = q0 * 134217729.0
          val a3 = c3 - (c3 - q0)
          val b3 = q0 - a3
          val c4 = m2 * 134217729.0
          val a4 = c4 - (c4 - m2)
          val b4 = m2 - a4
          val p2 = q0 * m2
          val rh = p1 - p2
          val rl = (((a1 * a2 - p1) + a1 * b2 + b1 * a2) + b1 * b2) - (((a3 * a4 - p2) + a3 * b4 + b3 * a4) + b3 * b4)
          dq = Math.floor((rh + rl) * inv + 0.5)
          r2 = ((rh - dq * a4) + rl) - dq * b4
        }
        val c = Math.abs(r2) - m2 * 0.5 // exact
        val sign = (xh ^ yh) & 0x80000000
        inline if (isHalfEven) {
          if (c > 0.0 || c == 0.0 && ((low32(q0) + low32(dq)) & 1) != 0) {
            if (r2 > 0.0) dq += 1.0
            else dq -= 1.0
          }
          packQuotient(sign, q0, dq, e, x, y, 1)
        } else packRoundedQuotient(sign, q0, dq, r2, c, e, rm)
      }
    }
  }

  private inline def fastDivideFinite(x: Long, y: Long, xh: Int, xl: Int, yh: Int, yl: Int, e1: Int, h1: Int, e2: Int, h2: Int,
                                        inline isHalfEven: Boolean, rm: Int): Long = {
    // rounded for odd values that are greater than 2^53
    val m1 = h1 * dp(DP32) + unsigned(xl)
    val high2 = h2 * dp(DP32)
    val m2 = high2 + unsigned(yl)
    if (m1 == 0.0 || m2 <= 1.0) {
      val e = e1 - e2 + 398
      if (m1 == 0.0 || m2 == 0.0 || isAbove(e, 750)) (inline if (isHalfEven) divideAny(x, y) else 0L)
      else packHalves((xh ^ yh) & 0x80000000, h1, xl, e) // see comments in `fastDivideExact`
    } else {
      val inv = 1.0 / m2 // the only division
      val ratio = m1 * inv
      var k = 16777216 - (bits(h1, xl) - bits(h2, yl) + 1) * 315653 >> 20 // from -1 to 31, see comments in `fastDivideExact`
      var q0 = ratio * dp(k & 127) // is less than 10^15 when `k` is -1
      if (q0 < 1.000000000000001E15) {
        k += 1
        q0 = ratio * dp(k)
      }
      val e = e1 - e2 + 398 - k
      if (isAbove(e, 750)) (inline if (isHalfEven) divideAny(x, y) else 0L)
      else {
        q0 = Math.floor(q0)
        val r = long(h1, xl) * pow10s(k) - long(q0) * long(h2, yl) // exact in spite of overflows
        val rh = (r >> 32).toInt
        val rl = unsigned(r.toInt)
        val l2 = unsigned(yl)
        var dq = Math.floor((rh * dp(DP32) + rl) * inv + 0.5)
        val r2 = (rh - dq * h2) * dp(DP32) + (rl - dq * l2) // exact
        val c = (Math.abs(r2) - high2 * 0.5) - l2 * 0.5 // exact
        val sign = (xh ^ yh) & 0x80000000
        inline if (isHalfEven) {
          if (c > 0.0 || c == 0.0 && ((low32(q0) + low32(dq)) & 1) != 0) {
            if (r2 > 0.0) dq += 1.0
            else dq -= 1.0
          }
          packQuotient(sign, q0, dq, e, x, y, 1)
        } else packRoundedQuotient(sign, q0, dq, r2, c, e, rm)
      }
    }
  }

  // Significands are scaled to have 31 or 32 digits and an even exponent, so their roots are in the range from 10^15 to 10^16.
  // Roots are never ties and are rounded before removing of trailing zeros. Has no `Long` operations, except packing of results
  private def squareRoot(x: Long, rm: Int): Long = {
    val h = (x >>> 32).toInt
    val l = x.toInt
    var e = h >>> 21 & 0x3FF
    var hi = h & 0x1FFFFF
    var lo = l
    var rest = 0.0 // the lowest bit of significands that are greater than 2^53
    if ((h & 0x60000000) == 0x60000000) {
      if ((h & 0x78000000) == 0x78000000) return sqrtNonFinite(x)
      e = h >>> 19 & 0x3FF
      hi = h & 0x7FFFF | 0x200000
      lo = l & -2
      rest = l & 1
    }
    var m = hi * dp(DP32) + unsigned(lo)
    if (h < 0 || m == 0.0) return sqrtNonPositive(m)
    var digits = bits(hi, l) * 1233 >> 12
    if (m >= dp(digits)) digits += 1
    val k = (e + digits + 1 & 1) + 31 - digits // from 15 to 31
    var pow10 = dp(k)
    if (k > 22) { // greater powers of 10 are not exact, but the scaled significand is less than 10^10
      m *= dp(k - 22)
      pow10 = 1.0E22
    }
    val p1 = m * pow10
    val e1 = pow10ProductError(m, pow10, dph(Math.min(k, 22)), p1) + rest * pow10
    val q0 = Math.floor(Math.sqrt(p1)) // with an error up to 3.2
    val c = q0 * 134217729.0
    val a = c - (c - q0)
    val b = q0 - a
    val p2 = q0 * q0
    val e2 = ((a * a - p2) + a * b * 2.0) + b * b
    val d = p1 - p2 // exact, as other operations here, except the last ones for remainders that are greater than 2^53
    var dq = Math.floor(((d + e1) - e2) / (q0 * 2.0) + 0.5000001) // is either the right correction or the next one
    var r = (((d - dq * 2.0 * a) + e1) - e2) - (b * 2.0 + dq) * dq // with an error up to 1 if is greater than 2^53
    if (r == 0.0 && (e & 1) == 0) {
      // The significand has no trailing zeros (they are possible for the maximal exponent only, that is odd), so the exact root
      // has no other ones than are added by scaling
      long(e + 398 >> 1 << 21, low32(Math.floor((q0 + dq) / dp(k >> 1) + 0.5)))
    } else {
      // The exact sum is either not greater than 0 or not less than 8, because the scaled significand is divisible by 10^15
      if ((r + q0) + dq < 4.0) {
        dq -= 1.0
        r = 1.0 // only the sign is used below
      }
      if (rm < 4) {
        if ((rm & 1) == 0) { // RoundingMode.UP and CEILING
          if (r > 0.0) dq += 1.0
        } else if (r < 0.0) dq -= 1.0 // RoundingMode.DOWN and FLOOR
      } else if (rm == 7 && r != 0.0) roundingError() // RoundingMode.UNNECESSARY
      val exponent = e - k + 398 >> 1
      val q = q0 + dq
      if (q <= 9007199254740991.0) packDouble(0, q, exponent)
      else packLong(0, long(q0) + low32(dq).toLong, exponent)
    }
  }

  // Requires a negative value or zero
  private def sqrtNonPositive(m: Double): Long =
    if (m == 0.0) 0x31C0000000000000L
    else 0x7C00000000000000L

  @noinline
  private def sqrtNonFinite(x: Long): Long = {
    var z = x
    if (z != 0x7800000000000000L) z = 0x7C00000000000000L
    z
  }

  private[decimal64] def totalOfArray[U](xs: Array[Of[U]]): Of[U] = {
    val len = xs.length
    var i = 0
    total(i < len, {
      i += 1
      xs(i - 1)
    })
  }

  private[decimal64] def totalOfCollection[U](xs: IterableOnce[Of[U]]): Of[U] = {
    val it = xs.iterator
    total(it.hasNext, it.next())
  }

  // Rounds sums after each addition, but canonizes only the last one and results of `fastAdd`, which is called for rare sums. Others
  // are kept as signed integers that are less than 2^53 by the absolute value and can have trailing zeros
  private inline def total(inline hasNext: Boolean, inline next: Long): Long = {
    var sum = 0.0
    var e = 751 // is greater than exponents of sums
    var z = 0L
    var isUnpacked = true
    while (hasNext) {
      val x = next
      val xh = (x >>> 32).toInt
      val m = ((xh & 0x1FFFFF) * 4294967296.0 + unsigned(x.toInt)) * (1.0 - (xh >>> 31 << 1)) // signs are hard to predict
      val de = (xh >>> 21 & 0x3FF) - e // is greater than 16 for large significands and non-finite values
      var s = 0.0
      if (de == 0 && {
        s = m + sum
        Math.abs(s) <= 9007199254740991.0
      } || de > 0 && de <= 16 && {
        s = m * dp(de)
        Math.abs(s) <= 9007199254740991.0 && { // is exact then
          s += sum
          Math.abs(s) <= 9007199254740991.0
        }
      }) sum = s
      else if (de < 0 && Math.abs(sum) > 1.0E15 && { // rounds the number to the last digit of the sum
        val d = Math.min(-de, 18)
        val pow10 = dp(d)
        var t = Math.floor(m * dp(128 - d) + 0.5)
        val r = m - t * pow10 // exact
        val half = pow10 * 0.5
        if (Math.abs(r) >= half) {
          val odd = ((low32(t) + low32(sum)) & 1) != 0
          if (r > half || r == half && odd) t += 1.0
          else if (-half > r || -half == r && odd) t -= 1.0
        }
        s = sum + t
        val abs = Math.abs(s)
        abs > 1.0E15 && abs <= 9007199254740991.0 // other sums can have other number of digits to round
      }) sum = s
      else if (de < 0 && m != 0.0 && (sum == 0.0 || de >= -16 && {
        s = sum * dp(-de)
        Math.abs(s) <= 9007199254740991.0
      }) && {
        s += m
        Math.abs(s) <= 9007199254740991.0
      }) {
        sum = s
        e += de
      } else {
        z = fastAdd(packTotal(sum, e), x)
        while ({
          val zh = (z >>> 32).toInt
          isUnpacked = (zh & 0x60000000) != 0x60000000 && (zh >>> 21 & 0x3FF) <= 750
          !isUnpacked && hasNext
        }) z = fastAdd(z, next)
        if (isUnpacked) {
          val zh = (z >>> 32).toInt
          sum = ((zh & 0x1FFFFF) * 4294967296.0 + unsigned(z.toInt)) * (1.0 - (zh >>> 31 << 1))
          e = zh >>> 21 & 0x3FF
        }
      }
    }
    if (isUnpacked) z = packTotal(sum, e)
    z
  }

  private def packTotal(sum: Double, e: Int): Long = {
    var sign = 0
    if (sum < 0.0) sign = 0x80000000
    packDouble(sign, Math.abs(sum), e)
  }

  private def fastAdd(x: Long, y: Long): Long = {
    val xh = (x >>> 32).toInt
    val yh = (y >>> 32).toInt
    if (((xh << 1 & xh | yh << 1 & yh) & 0x40000000) != 0) fastAddLarge(x, y)
    else {
      val xl = x.toInt
      val yl = y.toInt
      fastAddFinite(x, y, xh, xl, yh, yl, xh >>> 21 & 0x3FF, xh & 0x1FFFFF,
        yh >>> 21 & 0x3FF, yh & 0x1FFFFF, true, 6) // RoundingMode.HALF_EVEN
    }
  }

  @noinline
  private def fastAddLarge(x: Long, y: Long): Long = {
    val xh = (x >>> 32).toInt
    val xl = x.toInt
    val yh = (y >>> 32).toInt
    val yl = y.toInt
    var offset1 = 21
    var h1 = xh & 0x1FFFFF
    var offset2 = 21
    var h2 = yh & 0x1FFFFF
    if ((xh & 0x78000000) == 0x78000000 || (yh & 0x78000000) == 0x78000000) return add(x, y)
    if ((xh & 0x60000000) == 0x60000000) {
      offset1 = 19
      h1 = xh & 0x7FFFF | 0x200000
    }
    if ((yh & 0x60000000) == 0x60000000) {
      offset2 = 19
      h2 = yh & 0x7FFFF | 0x200000
    }
    fastAddDecoded(x, y, xh, xl, yh, yl, xh >>> offset1 & 0x3FF, h1, yh >>> offset2 & 0x3FF, h2)
  }

  @noinline
  private def fastAddDecoded(x: Long, y: Long, xh: Int, xl: Int, yh: Int, yl: Int, e1: Int, xh1: Int, e2: Int, yh1: Int): Long =
    fastAddFinite(x, y, xh, xl, yh, yl, e1, xh1, e2, yh1, true, 6) // RoundingMode.HALF_EVEN

  private inline def fastAddFinite(inline x: Long, y: Long, xh: Int, xl: Int, yh: Int, yl: Int, e1: Int, xh1: Int, e2: Int, yh1: Int,
                                   inline isHalfEven: Boolean, rm: Int): Long = {
    var h1 = xh1
    var h2 = yh1
    var de = e1 - e2
    val swap = de >> 31
    val dh = (h1 ^ h2) & swap
    val dl = (xl ^ yl) & swap
    h1 ^= dh
    h2 ^= dh
    val l1 = xl ^ dl
    val l2 = yl ^ dl
    val e = (de & ~swap) + e2
    de = (de ^ swap) - swap
    val signs = xh ^ yh
    val sign = (signs & swap ^ xh) & 0x80000000
    val neg = 1.0 - (signs >>> 31 << 1)
    // rounded for odd values that are greater than 2^53
    val m1 = h1 * dp(DP32) + unsigned(l1)
    val high2 = h2 * dp(DP32)
    val m2 = high2 + unsigned(l2)
    val p = m1 * dp(Math.min(de, 22))
    if (p + m2 <= 9007199254740991.0 && e - de <= 750) { // the exact sum without scaling to 16 digits
      val m = p + m2 * neg
      packDouble((if (m < 0.0) 1 else 0) << 31 ^ sign, Math.abs(m), e - de)
    } else {
      var k = 15 - ((bits(h1, l1) - 1) * 315653 >> 20) // the power of 10 to scale to 16 digits or greater by 1
      var scaled = m1 * dp(k)
      if (k != 0 && scaled >= 1.0E16) {
        k -= 1
        scaled = m1 * dp(k)
      }
      if (e > 750 || e < k || m1 == 0.0) (inline if (isHalfEven) add(x, y) else 0L)
      else if (de <= k) {
        val m = m1 * dp(de) + m2 * neg
        val a = Math.abs(m)
        if (a > 9007199254740991.0 || Math.max(h1, h2) >= 0x200000) {
          inline if (isHalfEven) addExactly(sign, h1, l1, h2, l2, signs, e, de)
          else {
            var sum = pow10s(de) * long(h1, l1)
            if (neg < 0.0) sum -= long(h2, l2)
            else sum += long(h2, l2)
            val sumSign = (sum >>> 32).toInt & 0x80000000 ^ sign
            sum = Math.abs(sum)
            if (sum > 10000000000000000L) fromSignificand(sumSign, sum, de - e + 398, rm)
            else packLong(sumSign, sum, e - de)
          }
        }
        else packDouble((if (m < 0.0) 1 else 0) << 31 ^ sign, a, e - de)
      } else if (de - k > 16 && scaled > 1.0E15 && (inline if (isHalfEven) true else (rm & 6) == 4)) { // the second argument is less than 0.1 of the last digit
        if (h1 < 0x200000) packDouble(sign, m1, e) // products that are passed by `fma` can have trailing zeros
        else long(h1 & 0x7FFFF | e << 19 | sign | 0x60000000, l1)
      } else {
        val d = Math.min(de - k, 18)
        val pow10 = dp(d)
        var t = Math.floor(m2 * dp(128 - d) + 0.5)
        val r = (high2 - t * pow10) + unsigned(l2) // exact
        val half = pow10 * 0.5
        inline if (isHalfEven) {
          if (Math.abs(r) >= half) {
            var l = l1
            if (k != 0) l = low32(scaled)
            val odd = ((low32(t) + l) & 1) != 0
            if (r > half || r == half && odd) t += 1.0
            else if (-half > r || -half == r && odd) t -= 1.0
          }
        } else t += correction(sign, r * neg, Math.abs(r) - half, rm) * neg
        t *= neg
        val m = scaled + t
        val ek = e - k
        if (!(m > 1.0E15 && m <= 1.0E16)) (inline if (isHalfEven) add(x, y) else 0L)
        else if (t == 0.0) { // the first argument isn't changed
          if (h1 < 0x200000) packDouble(sign, m1, e) // products that are passed by `fma` can have trailing zeros
          else long(h1 & 0x7FFFF | e << 19 | sign | 0x60000000, l1)
        } else if (m <= 9007199254740988.0 && h1 < 0x200000) packDouble(sign, m, ek)
        else {
          var hi = h1
          var lo = l1
          if (k != 0) {
            hi = low32(scaled * 2.3283064365386963E-10)
            lo = low32(scaled)
          }
          val tl = low32(t)
          lo += tl
          hi += low32(Math.floor(t * 2.3283064365386963E-10))
          if ((lo ^ 0x80000000) < (tl ^ 0x80000000)) hi += 1 // carry
          if (hi > 0x2386F2 || hi == 0x2386F2 && (lo ^ 0x80000000) > (0x6FC10000 ^ 0x80000000)) (inline if (isHalfEven) add(x, y) else 0L) // greater than 10^16
          else packHalves(sign, hi, lo, ek)
        }
      }
    }
  }

  // For significands that are less than 2^53, so remainders are calculated without `Long` operations
  private def fastRemainder(x: Long, y: Long): Long = {
    val xh = (x >>> 32).toInt
    val yh = (y >>> 32).toInt
    val e1 = xh >>> 21 & 0x3FF
    val e2 = yh >>> 21 & 0x3FF
    val m1 = (xh & 0x1FFFFF) * dp(DP32) + unsigned(x.toInt)
    val m2 = (yh & 0x1FFFFF) * dp(DP32) + unsigned(y.toInt)
    val de = e1 - e2
    // large significands and non-finite values have exponents that are greater than 767 here
    if (e1 > 750 || e2 > 750 || de > 90 || m1 == 0.0 || m2 == 0.0) fastRemainderLarge(x, y)
    else {
      val sign = xh & 0x80000000
      if (e1 > e2) {
        val p = m1 * dp(Math.min(de, 22))
        if (p <= 9007199254740991.0) packDouble(sign, p - Math.floor(p / m2) * m2, e2) // exact
        else {
          val inv = 1.0 / m2
          reduce(sign, m1 - Math.floor(m1 * inv) * m2, m2, inv, de, e2)
        }
      } else {
        val d = m2 * dp(Math.min(e2 - e1, 16)) // is exact when is less than 2^53
        if (d > m1) x
        else packDouble(sign, m1 - Math.floor(m1 / d) * d, e1) // exact
      }
    }
  }

  // Supports large significands of the dividend
  @noinline
  private def fastRemainderLarge(x: Long, y: Long): Long = {
    val xh = (x >>> 32).toInt
    val xl = x.toInt
    val yh = (y >>> 32).toInt
    val yl = y.toInt
    var offset1 = 21
    var h1 = xh & 0x1FFFFF
    if ((xh & 0x60000000) == 0x60000000) {
      offset1 = 19
      h1 = xh & 0x7FFFF | 0x200000
    }
    var offset2 = 21
    var h2 = yh & 0x1FFFFF
    if ((yh & 0x60000000) == 0x60000000) {
      offset2 = 19
      h2 = yh & 0x7FFFF | 0x200000
    }
    val e1 = xh >>> offset1 & 0x3FF
    val e2 = yh >>> offset2 & 0x3FF
    val de = e1 - e2
    val d = h2 * dp(DP32) + unsigned(yl)
    if (e1 <= 750 && e2 <= 750 && de <= 90 && (h1 | xl) != 0 && d != 0.0) {
      if (e1 < e2 && d * dp(Math.min(e2 - e1, 16)) > 1.1E16 || e1 <= e2 && h1 < 0x200000 && h2 >= 0x200000) return x
      if (e1 >= e2 && h2 < 0x200000) {
        val half = h1 * 2147483648.0 + (xl >>> 1).toDouble
        var r = half - Math.floor(half / d) * d
        r -= d - r // doubles without overflow of 2^53
        if (r < 0.0) r += d
        if ((xl & 1) != 0) {
          r += 1.0
          if (r == d) r = 0.0
        }
        return reduce(xh & 0x80000000, r, d, 1.0 / d, de, e2)
      }
    }
    remainderAny(x, y)
  }

  // Returns the remainder of `m * 10^n / d`, where `m` is less than `d` that is less than 2^53. Remainders are rounded to nearest and
  // are not greater than 0.85 * d by the absolute value because errors of quotients are not accumulated, so are always exact
  private def reduce(sign: Int, m: Double, d: Double, inv: Double, n0: Int, e: Int): Long = {
    val c2 = d * 134217729.0
    val a2 = c2 - (c2 - d)
    val b2 = d - a2
    var r = m
    var n = n0
    while (n > 0) {
      val k = Math.min(n, 15)
      val pow10 = dp(k)
      val p1 = r * pow10
      val q = Math.floor(p1 * inv + 0.5)
      // Exact products by Dekker's algorithm
      val c1 = r * 134217729.0
      val a1 = c1 - (c1 - r)
      val b1 = r - a1
      val a3 = dph(k)
      val b3 = pow10 - a3
      val c4 = q * 134217729.0
      val a4 = c4 - (c4 - q)
      val b4 = q - a4
      val p2 = q * d
      r = (p1 - p2) + ((((a1 * a3 - p1) + a1 * b3 + b1 * a3) + b1 * b3) - (((a4 * a2 - p2) + a4 * b2 + b4 * a2) + b4 * b2))
      n -= k
    }
    if (r < 0.0) r += d
    packDouble(sign, r, e)
  }

  @noinline
  private def remainderAny(x: Long, y: Long): Long = {
    val significandMask = 0x1FFFFFFFFFFFFFL
    val largeMask = 0x6000000000000000L
    var m1 = x & significandMask
    var m2 = y & significandMask
    var offset1, offset2 = 53
    if ((x & largeMask) == largeMask) {
      val infinity = 0x7800000000000000L
      if ((x & infinity) == infinity) return remainderNonFinite(x, y)
      m1 = largeSignificand(x)
      offset1 = 51
    }
    if ((y & largeMask) == largeMask) {
      val infinity = 0x7800000000000000L
      if ((y & infinity) == infinity) return remainderNonFinite(x, y)
      m2 = largeSignificand(y)
      offset2 = 51
    }
    if (m1 == 0L || m2 == 0L) return remainderZero(m2)
    remainder(x, m1, m2, (x >>> offset1).toInt & 0x3FF, (y >>> offset2).toInt & 0x3FF)
  }

  // Requires the decoded first argument
  private def remainder(x: Long, m1: Long, m2: Long, e1: Int, e2: Int): Long = {
    val sign = x & 0x8000000000000000L
    var d = m2
    var e = e2
    var de = e1 - e2
    if (de < 0) { // scales the divisor if it is not greater than the dividend after that
      if (de < -16 || dp(-de) * m2.toDouble > 1.1E16) return x
      d *= pow10s(-de)
      e = e1
      de = 0
    }
    val inv = 1.0 / d.toDouble // the only division
    val k = Math.min(de, 18)
    val pow10 = dp(k)
    val q = pow10 * m1.toDouble * inv // the estimated quotient
    if (de > 18 || q > 9.0E18) remainderFar(sign, m1, d, de, e, inv)
    else {
      val r = reduceModulo(m1 * pow10s(k), q, d, inv)
      pack(sign, (r >> 63 & d) + r, e)
    }
  }

  // Supports any difference of exponents, reduces it by 18 per iteration, or uses exponentiation by squaring for great ones
  @noinline
  private def remainderFar(sign: Long, m: Long, d: Long, de: Int, e: Int, inv: Double): Long =
    pack(sign, remainderOf(m, d, de, inv), e)

  // Returns the remainder of `m * 10^de / d`, requires a difference of exponents that is not negative
  private def remainderOf(m: Long, d: Long, de: Int, inv: Double): Long = {
    var r = m
    var n = de
    if (dp(18) * m.toDouble * inv > 9.0E18) r = multiplyModulo(m, 1L, 1.0, d, inv)
    if (n > 144) {
      var p = multiplyModulo(1000000000000000000L, 1L, 1.0, d, inv)
      var i = n / 18
      n -= i * 18
      while (i != 0) {
        if ((i & 1) != 0) r = multiplyModulo(r, p, p.toDouble, d, inv)
        p = multiplyModulo(p, p, p.toDouble, d, inv)
        i >>= 1
      }
    } else {
      while (n > 18) {
        r = multiplyModulo(r, 1000000000000000000L, 1.0E18, d, inv)
        n -= 18
      }
    }
    r = multiplyModulo(r, pow10s(n), dp(n), d, inv)
    (r >> 63 & d) + r
  }

  // Returns the remainder of `x * y / d` that is rounded to nearest, so can be negative, but its absolute value is less than `d`.
  // Requires absolute values that are not greater than 1.1 * 10^16 for `d`, 10^34 for the product, and 9 * 10^18 for the quotient
  @inline
  private def multiplyModulo(x: Long, y: Long, doubleY: Double, d: Long, inv: Double): Long =
    reduceModulo(x * y, doubleY * x.toDouble * inv, d, inv)

  // Requires the product modulo 2^64 and its estimated quotient
  private inline def reduceModulo(product: Long, quotient: Double, d: Long, inv: Double): Long = {
    // The relative error of the estimated quotient is less than 2^-50.6, so the remainder is less than 2^63 and is exact in
    // spite of overflows, while its quotient is less than 2^13
    val r = product - quotient.toLong * d
    r - ((r.toDouble * inv + 8192.5).toLong - 8192L) * d
  }

  private def fastFma(x: Long, y: Long, z: Long): Long = {
    val xh = (x >>> 32).toInt
    val yh = (y >>> 32).toInt
    val p = ((xh & 0x1FFFFF) * dp(DP32) + unsigned(x.toInt)) * ((yh & 0x1FFFFF) * dp(DP32) + unsigned(y.toInt))
    val e = (xh >>> 21 & 0x3FF) + (yh >>> 21 & 0x3FF) - 398
    if (((xh << 1 & xh | yh << 1 & yh) & 0x40000000) != 0 || p > 9007199254740991.0 || isAbove(e, 767)) {
      fmaByDoubles(x, y, z, 6) // RoundingMode.HALF_EVEN
    } else { // the product is exact
      val hi = low32(p * 2.3283064365386963E-10)
      val lo = low32(p)
      val sign = (xh ^ yh) & 0x80000000
      val zh = (z >>> 32).toInt
      if ((zh << 1 & zh & 0x40000000) != 0) fastAddLarge(long(hi | e << 21 | sign, lo), z)
      else { // the packed product is created only for rare cases
        fastAddFinite(long(hi | e << 21 | sign, lo), z, sign, lo, zh, z.toInt, e, hi,
          zh >>> 21 & 0x3FF, zh & 0x1FFFFF, true, 6) // RoundingMode.HALF_EVEN
      }
    }
  }

  // The exact sum is represented by sums of doubles with an error of few units, that is enough to round it when the remainder isn't
  // close to a half of the last digit. Otherwise, the remainder up to 2^53 is corrected using its exact value modulo 2^32
  @noinline
  private def fmaByDoubles(x: Long, y: Long, z: Long, rm: Int): Long = {
    val xh = (x >>> 32).toInt
    val xl = x.toInt
    val yh = (y >>> 32).toInt
    val yl = y.toInt
    val zh = (z >>> 32).toInt
    val zl = z.toInt
    var offset1 = 21
    var h1 = xh & 0x1FFFFF
    if ((xh & 0x60000000) == 0x60000000) {
      offset1 = 19
      h1 = xh & 0x7FFFF | 0x200000
    }
    var offset2 = 21
    var h2 = yh & 0x1FFFFF
    if ((yh & 0x60000000) == 0x60000000) {
      offset2 = 19
      h2 = yh & 0x7FFFF | 0x200000
    }
    var offset3 = 21
    var h3 = zh & 0x1FFFFF
    if ((zh & 0x60000000) == 0x60000000) {
      offset3 = 19
      h3 = zh & 0x7FFFF | 0x200000
    }
    val e1 = xh >>> offset1 & 0x3FF
    val e2 = yh >>> offset2 & 0x3FF
    val e3 = zh >>> offset3 & 0x3FF
    val e = e1 + e2 - 398
    // finite values and results that are not close to limits of exponents
    if (Math.max(Math.max(e1, e2), e3) <= 767 && e >= 0 && e <= 700) {
      // rounded for odd values that are greater than 2^53
      val m1 = h1 * dp(DP32) + unsigned(xl)
      val m2 = h2 * dp(DP32) + unsigned(yl)
      val m3 = h3 * dp(DP32) + unsigned(zl)
      val c1 = (xl - low32(m1)).toDouble
      val c2 = (yl - low32(m2)).toDouble
      val c3 = (zl - low32(m3)).toDouble
      val p = m1 * m2
      val pe = productError(m1, m2, p) + (c1 * m2 + c2 * m1)
      var sign = (xh ^ yh) & 0x80000000
      val neg = (sign ^ zh) < 0
      var sticky = false // is set if the exact sum is greater than the calculated one by a part of the last digit
      var t, te = 0.0
      var tl = 0
      if (e > e3) { // rounds down the third argument
        val n = Math.min(e - e3, 17)
        val pow10 = dp(n)
        t = Math.floor(m3 * dp(128 - n))
        var r = (m3 - t * pow10) + c3
        if (r < 0.0) t -= 1.0 // the remainder is only checked for 0, so isn't corrected because its sum with 10^16 can be rounded
        else if (r >= pow10) {
          t += 1.0
          r -= pow10
        }
        sticky = r != 0.0
        if (neg) {
          t = -t
          if (sticky) t -= 1.0
        }
        tl = low32(t)
      } else {
        val j = e3 - e
        if (j > 63) {
          if (m3 == 0.0 || rm < 4 || rm == 7) return fmaRarely(x, y, z, rm)
          return z
        }
        val pow10 = dp(j)
        t = m3 * pow10
        if (t * 1.0E-18 > p && rm > 3 && rm != 7) return z // the product is too small to change the rounded sum
        val pow10e = dp(j + 128)
        te = pow10ProductError(m3, pow10, dph(j), t) + (m3 * pow10e + c3 * pow10)
        if (j < 32) tl = zl * (low32(pow10) + low32(pow10e)) // the sum is exact modulo 2^32
        if (neg) {
          t = -t
          te = -te
          tl = -tl
        }
      }
      val s = p + t
      val v = s - p
      val se = ((p - (s - v)) + (t - v)) + (pe + te)
      var sh = s + se
      var sl = (s - sh) + se
      var l = xl * yl + tl
      if (sh < 0.0) {
        sign ^= 0x80000000
        sh = -sh
        sl = -sl
        l = -l
      }
      if (sh >= 1.2E17) { // otherwise, can have no digits to round
        var b = 0
        if (sh < 7.555786372591432E22) b = 75 - Integer.numberOfLeadingZeros(low32(sh * 5.684341886080802E-14)) // 2^76 and 2^-44
        else if (sh < 3.2451855365842673E32) b = 107 - Integer.numberOfLeadingZeros(low32(sh * 1.3234889800848443E-23)) // 2^108 and 2^-76
        else if (sh < 1.3937965749081639E42) b = 139 - Integer.numberOfLeadingZeros(low32(sh * 3.0814879110195774E-33)) // 2^140 and 2^-108
        else b = 171 - Integer.numberOfLeadingZeros(low32(sh * 7.174648137343064E-43)) // 2^-140
        var d = (b * 315653 >> 20) - 15 // number of digits to round or less by 1
        var pow10 = dp(d)
        if (pow10 * 1.000000000000001E16 <= sh) {
          d += 1
          pow10 = dp(d)
        }
        val inv = dp(128 - d)
        val q0 = Math.floor(sh * inv)
        val p2 = q0 * pow10
        val rl = sl - (pow10ProductError(q0, pow10, dph(d), p2) + q0 * dp(d + 128))
        val rh = sh - p2
        var dq = Math.floor((rh + rl) * inv + 0.5)
        var r = (rh - dq * pow10) + rl
        val half = pow10 * 0.5
        if (rm != 6) { // RoundingMode.HALF_EVEN
          val rounded = roundFma(sign, q0, dq, r, half, l, sticky, d, e + d, rm)
          if (rounded != 0L) return rounded
        } else {
          if (d <= 16) {
            val ql = low32(q0) + low32(dq)
            r = Math.floor(r)
            r += (l - ql * low32(pow10) - low32(r)).toDouble // exact
            if (Math.abs(r) >= half) {
              val odd = (ql & 1) != 0
              if (r > half || r == half && (odd || sticky)) dq += 1.0
              else if (-half > r || -half == r && odd && !sticky) dq -= 1.0
            }
          } else {
            if (Math.abs(Math.abs(r) - half) < half * 1.0E-9) return fmaRarely(x, y, z, rm) // is too close to a tie
            if (r > half) dq += 1.0
            else if (-half > r) dq -= 1.0
          }
          val q = q0 + dq
          val ed = e + d
          if (q <= 9007199254740991.0) return packDouble(sign, q, ed)
          val m = long(q0) + low32(dq).toLong
          if (m <= 10000000000000000L) return packLong(sign, m, ed)
        }
      }
    }
    fmaRarely(x, y, z, rm)
  }

  // Requires an estimated remainder that is exact modulo 2^32 with `l` if up to 16 digits are rounded. Returns `0L` if the result is
  // too close to a tie or to an integer, or has other number of digits
  @noinline
  private def roundFma(sign: Int, q0: Double, dq: Double, remainder: Double, half: Double, l: Int, sticky: Boolean, d: Int, e: Int,
                       rm: Int): Long = {
    var r = remainder
    var tail = 0.0 // a part of the last digit
    if (d <= 16) {
      r = Math.floor(r)
      r += (l - (low32(q0) + low32(dq)) * low32(half * 2.0) - low32(r)).toDouble // exact
      if (sticky) tail = 0.5
    } else if (Math.abs(Math.abs(r) - half) < half * 1.0E-9 || Math.abs(r) < half * 1.0E-9) return 0L
    var c = (r - half) + tail
    if (r < 0.0) c = -((r + half) + tail)
    packRoundedQuotient(sign, q0, dq, r + tail, c, e, rm)
  }

  // Supports any values
  @noinline
  private def fmaRarely(x: Long, y: Long, z: Long, rm: Int): Long =
    if (rm == 6 || isZeroOrNonFinite(x) || isZeroOrNonFinite(y) || !Decimal64.isFinite(z)) fmaAny(x, y, z, 6) // RoundingMode.HALF_EVEN
    else if (Decimal64.isZero(z)) multiplyByMode(x, y, rm)
    else fmaAny(x, y, z, rm)

  @noinline
  private def fmaAny(x: Long, y: Long, z: Long, rm: Int): Long = {
    val significandMask = 0x1FFFFFFFFFFFFFL
    val largeMask = 0x6000000000000000L
    var m1 = x & significandMask
    var m2 = y & significandMask
    var m3 = z & significandMask
    var offset1, offset2, offset3 = 53
    if ((x & largeMask) == largeMask) {
      val infinity = 0x7800000000000000L
      if ((x & infinity) == infinity) return fmaNonFinite(x, y, z)
      m1 = largeSignificand(x)
      offset1 = 51
    }
    if ((y & largeMask) == largeMask) {
      val infinity = 0x7800000000000000L
      if ((y & infinity) == infinity) return fmaNonFinite(x, y, z)
      m2 = largeSignificand(y)
      offset2 = 51
    }
    val e = ((x >>> offset1).toInt & 0x3FF) + ((y >>> offset2).toInt & 0x3FF) - 398
    val sign = (x ^ y) & 0x8000000000000000L
    if ((z & largeMask) == largeMask) {
      val infinity = 0x7800000000000000L
      if ((z & infinity) == infinity) return fmaNonFinite(x, y, z)
      m3 = largeSignificand(z)
      offset3 = 51
    }
    if (m3 == 0L) multiplySignificands(sign, m1, m2, e)
    else if (m1 == 0L || m2 == 0L) z
    else {
      val e3 = (z >>> offset3).toInt & 0x3FF
      val neg = (z ^ sign) >> 63
      if (e >= e3) fmaLow(sign, m1, m2, m3, neg, e - e3, e3, rm)
      else fmaHigh(sign, m1, m2, m3, neg, e3 - e, e, rm)
    }
  }

  // Adds the third argument that has the exponent less by `de` than the product has, `neg` is -1 for different signs of them.
  // The product is scaled up to 32 digits, then the rest of digits of the third argument is rounded down
  private def fmaLow(sign: Long, m1: Long, m2: Long, m3: Long, neg: Long, de: Int, e: Int, rm: Int): Long = {
    val k1 = Math.min(16 - (digitCounts(java.lang.Long.numberOfLeadingZeros(m1)) + m1 >>> 58).toInt, de)
    val rest = de - k1
    val k2 = Math.min(16 - (digitCounts(java.lang.Long.numberOfLeadingZeros(m2)) + m2 >>> 58).toInt, rest)
    val n = rest - k2
    val x = pow10s(k1) * m1
    val y = pow10s(k2) * m2
    var t = m3
    var sticky = 0L // 1 if the exact sum is greater than the calculated one
    if (n > 0) {
      val d = Math.min(n, 17)
      t = dropDigits(m3, d)
      if (pow10s(d) * t != m3) sticky = 1L
    }
    t = (t ^ neg) - neg - (sticky & neg)
    roundWide(sign, x.toDouble * y.toDouble + t.toDouble, x * y + t, sticky != 0L, e + n, rm)
  }

  // Adds the third argument that has the exponent greater by `de` than the product has, `neg` is -1 for different signs of them
  private def fmaHigh(sign: Long, m1: Long, m2: Long, m3: Long, neg: Long, de: Int, e: Int, rm: Int): Long = {
    val k = Math.min(16 - (digitCounts(java.lang.Long.numberOfLeadingZeros(m3)) + m3 >>> 58).toInt, de)
    val z = pow10s(k) * m3
    val n = de - k
    if (n > 16) fmaFar(neg & 0x8000000000000000L ^ sign, m1, m2, z, neg, n, e, rm)
    else {
      val p = m1.toDouble * m2.toDouble
      val t = z.toDouble * dp(n)
      val lo = m1 * m2
      val tl = pow10s(n) * z
      if (neg == 0L) roundWide(sign, p + t, lo + tl, false, e, rm)
      else roundWide(sign, p - t, lo - tl, false, e, rm)
    }
  }

  // Adds the product to the third argument that has 16 digits and the exponent greater by `de`, which is greater than 16
  @noinline
  private def fmaFar(sign: Long, m1: Long, m2: Long, z: Long, neg: Long, de: Int, e: Int, rm: Int): Long = {
    val pow10 = 10000000000000000L
    var q = (m1.toDouble * m2.toDouble / 1.0E16).toLong // with an error up to 4
    var r = m1 * m2 - q * pow10 // exact in spite of overflows
    while (r < 0L) {
      q -= 1L
      r += pow10
    }
    while (r >= pow10) {
      q += 1L
      r -= pow10
    }
    var sticky = 0L // 1 if the exact sum is greater than the calculated one
    if (r != 0L) sticky = 1L
    val k = Math.min(de - 16, 2)
    val n = de - 16 - k
    var t = q
    if (n > 0) {
      val d = Math.min(n, 17)
      t = dropDigits(q, d)
      if (pow10s(d) * t != q) sticky = 1L
    }
    val borrow = sticky & neg
    val m = pow10s(k) * z + ((t ^ neg) - neg - borrow) // is positive and not greater than 1.01 * 10^18
    if (m >= pow10) roundWide(sign, m.toDouble, m, sticky != 0L, e + 16 + n, rm)
    else { // is possible only when `de` is 17, so all digits are needed because of cancellation
      if (borrow != 0L) r = pow10 - r
      roundWide(sign, m.toDouble * 1.0E16 + r.toDouble, m * pow10 + r, false, e, rm)
    }
  }

  // Rounds a sum that is less than 2^108 by the absolute value and is passed as the estimated value with an error that is less than
  // 2^62 and the exact one modulo 2^64, so high bits are restored without `Math.multiplyHigh`. The exact sum is greater by a part
  // of the last digit if `sticky` is set (for positive sums that are not less than 10^16 only)
  private def roundWide(signOfSum: Long, estimatedSum: Double, low: Long, sticky: Boolean, e: Int, rm: Int): Long = {
    var lo = low
    var sign = (signOfSum >>> 32).toInt
    var l = unsignedLong(lo)
    var hi = Math.floor((estimatedSum - l) * 5.421010862427522E-20 + 0.5) // is divided by 2^64
    if (hi < 0.0) {
      sign ^= 0x80000000
      lo = -lo
      hi = -hi
      if (lo != 0L) hi -= 1.0
      l = unsignedLong(lo)
    }
    val s = hi * 1.8446744073709552E19 + l
    if (hi == 0.0 && lo >= 0L && lo <= 10000000000000000L && !sticky) {
      if (rm != 6) fromSignificand(sign, lo, 398 - e, rm) // RoundingMode.HALF_EVEN
      else if (!isAbove(e, 750)) packLong(sign, lo, e)
      else pack(signOfInt(sign), lo, e)
    } else {
      var b = 0
      if (hi >= 4294967296.0) b = 128 - Integer.numberOfLeadingZeros(low32(hi * 2.3283064365386963E-10))
      else if (hi != 0.0) b = 96 - Integer.numberOfLeadingZeros(low32(hi))
      else b = bits((lo >>> 32).toInt, lo.toInt)
      var d = ((b - 1) * 315653 >> 20) + 1 // of the sum or less by 1
      if (dp(d) * 1.000000000000001 <= s) d += 1
      roundDigits(sign, s, lo, sticky, Math.max(d - 16, 1), e, rm)
    }
  }

  private def roundDigits(sign: Int, s: Double, lo: Long, sticky: Boolean, d: Int, e: Int, rm: Int): Long = {
    val pow10 = dp(d)
    val q0 = Math.floor(s / pow10) // with an error up to 2
    val r = lo - long(q0) * long(pow10) // exact in spite of overflows
    val rh = (r >> 32).toInt * dp(DP32)
    val rl = unsigned(r.toInt)
    var dq = Math.floor((rh + rl) / pow10 + 0.5)
    val r2 = (rh - dq * pow10) + rl // exact when is less than 2^53 by the absolute value
    val ed = e + d
    if (rm != 6) { // RoundingMode.HALF_EVEN
      var error = (lo.toInt - (low32(q0) + low32(dq)) * low32(pow10) - low32(r2)).toDouble // see below
      if (sticky) error += 0.5 // a part of the last digit
      val half = pow10 * 0.5
      var c = (r2 - half) + error
      if (r2 < 0.0) c = -((r2 + half) + error)
      val z = packRoundedQuotient(sign, q0, dq, r2 + error, c, ed, rm)
      if (z == 0L) roundAnyDigits(sign, long(q0) + low32(dq).toLong, lo, sticky, long(pow10), ed, rm)
      else z
    } else if (ed < 0) {
      if (r2 < 0.0) dq -= 1.0
      var remainder = 0L
      if (r2 != 0.0 || sticky) remainder = 1L
      underflow(signOfInt(sign), long(q0) + low32(dq).toLong, remainder, ed)
    } else {
      val half = pow10 * 0.5
      if (Math.abs(r2) >= half) {
        val ql = low32(q0) + low32(dq)
        val odd = (ql & 1) != 0
        val error = (lo.toInt - ql * low32(pow10) - low32(r2)).toDouble // of the remainder that is greater than 2^53
        val above = (r2 - half) + error
        val below = (r2 + half) + error
        if (above > 0.0 || above == 0.0 && (odd || sticky)) dq += 1.0
        else if (below < 0.0 || below == 0.0 && odd && !sticky) dq -= 1.0
      }
      val q = q0 + dq
      if (q <= 9007199254740991.0 && ed <= 750) packDouble(sign, q, ed)
      else {
        val m = long(q0) + low32(dq).toLong
        if (m > 10000000000000000L) roundDigits(sign, s, lo, sticky, d + 1, e, rm) // the sum slightly exceeds a power of 10
        else pack(signOfInt(sign), m, ed)
      }
    }
  }

  private inline def signOfInt(sign: Int): Long = sign.toLong << 32

  private inline def unsignedLong(x: Long): Double = unsigned((x >>> 32).toInt) * dp(DP32) + unsigned(x.toInt)

  // Supports large significands
  @noinline
  private def roundLarge(x: Long, minExponent: Int, rm: Int): Long = {
    val h = (x >>> 32).toInt
    val e = h >>> 19 & 0x3FF
    val n = minExponent - e
    if ((h & 0x60000000) != 0x60000000 || e > 750 || minExponent > 750 || n > 15) roundAny(x, minExponent, rm)
    else if (n <= 0) x
    else { // halves of the dividend and the divisor are exact and have the same quotient
      val l = x.toInt
      val m = (h & 0x7FFFF | 0x200000) * 2147483648.0 + (l >>> 1).toDouble
      val half = dp(n) * 0.5
      var q = Math.floor(m / half)
      val r = (m - q * half) * 2.0 + (l & 1).toDouble
      val sign = h & 0x80000000
      var threshold = half // the minimal remainder to round away from zero
      if (rm == 6) { // RoundingMode.HALF_EVEN
        if ((low32(q) & 1) == 0) threshold += 1.0
      } else if (rm != 4) threshold = roundingThreshold(sign, r, half, rm) // RoundingMode.HALF_UP
      if (r >= threshold) q += 1.0
      packDouble(sign, q, minExponent)
    }
  }

  @noinline
  private def roundAny(x: Long, minExponent: Int, rm: Int): Long = {
    val largeMask = 0x6000000000000000L
    var m = x & 0x1FFFFFFFFFFFFFL
    var offset = 53
    if ((x & largeMask) == largeMask) {
      val infinity = 0x7800000000000000L
      if ((x & infinity) == infinity) return x
      m = largeSignificand(x)
      offset = 51
    }
    val e = (x >>> offset).toInt & 0x3FF
    if (e >= minExponent) canonizeZero(x)
    else {
      val sign = x & 0x8000000000000000L
      val d = Math.min(minExponent - e, 17)
      val q = dropDigits(m, d)
      val pow10 = pow10s(d)
      val r = m - pow10 * q
      val half = pow10 >> 1
      var threshold = (~q & 1L) + half // the minimal remainder to round away from zero
      if (rm != 6) threshold = roundingThreshold(sign, r, half, rm) // RoundingMode.HALF_EVEN
      pack(sign, (~r + threshold >>> 63) + q, minExponent)
    }
  }

  // Returns the minimal remainder to round away from zero for all rounding modes, except `RoundingMode.HALF_EVEN` and
  // `RoundingMode.HALF_UP`
  private def roundingThreshold(sign: Int, r: Double, half: Double, rm: Int): Double =
    if (rm == 0 || rm == 2 && sign == 0 || rm == 3 && sign != 0) 1.0 // RoundingMode.UP, CEILING, and FLOOR
    else if (rm == 5) half + 1.0 // RoundingMode.HALF_DOWN
    else {
      if (rm == 7 && r != 0.0) roundingError() // RoundingMode.UNNECESSARY
      4.611686018427388E18 // is greater than any remainder
    }

  // Returns the minimal remainder to round away from zero for all rounding modes except `RoundingMode.HALF_EVEN`
  private def roundingThreshold(sign: Long, r: Long, half: Long, rm: Int): Long =
    if (rm == 4) half // RoundingMode.HALF_UP
    else if (rm == 5) half + 1L // RoundingMode.HALF_DOWN
    else if (rm == 0 || rm == 2 && sign == 0L || rm == 3 && sign != 0L) 1L // RoundingMode.UP, RoundingMode.CEILING, RoundingMode.FLOOR
    else {
      if (rm == 7 && r != 0L) roundingError() // RoundingMode.UNNECESSARY
      0x7FFFFFFFFFFFFFFFL // is greater than any remainder
    }

  // Rounds down to an integer after dropping from 1 to 17 digits. The reciprocal is rounded up, that adds less than 0.5 to the
  // product before the shift by 11 bits at least, so gives the exact quotient
  private def dropDigits(m: Long, digits: Int): Long =
    Math.multiplyHigh(m << 9, reciprocals(digits) + 1L) >>> ((digits * 217706 >>> 16) + 8)

  // Checks if `x < y + bias` for numbers that have the same order as arguments, so 0 is for `<` and 1 is for `<=`
  @noinline
  private def isLess(x: Long, y: Long, bias: Int): Boolean = {
    val significandMask = 0x1FFFFFFFFFFFFFL
    val largeMask = 0x6000000000000000L
    val exponentMask = 0x7FE0000000000000L
    var m1 = x & significandMask
    var m2 = y & significandMask
    var shift1, shift2 = 0
    if ((x & largeMask) == largeMask) {
      val infinity = 0x7800000000000000L
      if ((x & infinity) == infinity) return isLessNonFinite(x, y, bias)
      m1 = largeSignificand(x)
      shift1 = 2
    }
    if ((y & largeMask) == largeMask) {
      val infinity = 0x7800000000000000L
      if ((y & infinity) == infinity) return isLessNonFinite(x, y, bias)
      m2 = largeSignificand(y)
      shift2 = 2
    }
    var k1, k2 = 0L
    if (m1 != 0L) {
      val n1 = digitCounts(java.lang.Long.numberOfLeadingZeros(m1)) + m1 >>> 58
      k1 = pow10s(16 - n1.toInt) * m1 + (x << shift1 & exponentMask) + (n1 << 53) ^ x >> 63
    }
    if (m2 != 0L) {
      val n2 = digitCounts(java.lang.Long.numberOfLeadingZeros(m2)) + m2 >>> 58
      k2 = pow10s(16 - n2.toInt) * m2 + (y << shift2 & exponentMask) + (n2 << 53) ^ y >> 63
    }
    k2 + bias > k1
  }

  // Multiplies non-finite values or values with significands that are not less than 2^53
  private def multiplyLarge(x: Long, y: Long): Long = {
    val significandMask = 0x1FFFFFFFFFFFFFL
    val largeMask = 0x6000000000000000L
    var m1 = x & significandMask
    var m2 = y & significandMask
    var offset1, offset2 = 53
    if ((x & largeMask) == largeMask) {
      val infinity = 0x7800000000000000L
      if ((x & infinity) == infinity) return multiplyNonFinite(x, y)
      m1 = largeSignificand(x)
      offset1 = 51
    }
    if ((y & largeMask) == largeMask) {
      val infinity = 0x7800000000000000L
      if ((y & infinity) == infinity) return multiplyNonFinite(x, y)
      m2 = largeSignificand(y)
      offset2 = 51
    }
    multiplySignificands((x ^ y) & 0x8000000000000000L, m1, m2,
      ((x >>> offset1).toInt & 0x3FF) + ((y >>> offset2).toInt & 0x3FF) - 398)
  }

  private def multiplySignificands(sign: Long, m1: Long, m2: Long, e: Int): Long = {
    val s1 = java.lang.Long.numberOfLeadingZeros(m1) - 1
    val s2 = java.lang.Long.numberOfLeadingZeros(m2) - 1
    val s = s1 + s2 // the product is less than 2^(126 - s)
    val m = m1 * m2
    if (s >= 73 && !isAbove(e, 750)) { // the same as `pack`, but for products that are less than 2^53
      val q = java.lang.Long.rotateRight(m * -3689348814741910323L, 1)
      if (isAbove(q, 1844674407370955161L)) e.toLong << 53 | m | sign
      else if (m == 0L) 0x31C0000000000000L
      else {
        var m3 = q
        var e3 = e + 1
        if ((q & 0xFFL) == 0L) { // can be divisible by 10^8 only if is divisible by 2^8
          val q8 = java.lang.Long.rotateRight(q * -4078282918271054303L, 8)
          if (!isAbove(q8, 184467440737L)) {
            m3 = q8
            e3 += 8
          }
        }
        removeUpTo7TrailingZeros(sign, m3, e3)
      }
    } else if (s >= 62 && !isAbove(m, 9999999999999999L)) pack(sign, m, e)
    else roundProduct(sign, m1 << s1, m2 << s2, s, m, e)
  }

  // Rounds the product, where `x` and `y` are significands shifted left by `s` bits in total up to the 62-nd bit, and `lo`
  // is the low 64 bits of the product of the original significands
  private def roundProduct(sign: Long, x: Long, y: Long, s: Int, lo: Long, e: Int): Long = {
    val hi = Math.multiplyHigh(x, y)
    val d = (extraDigitCounts(s) + (hi >>> 4) >>> 58).toInt // number of digits to round, from 1 to 16
    // Rounding to nearest of the quotient, which is estimated by 2 units (more than its error) greater, gives either
    // the right result or the next one, then the exact remainder (in spite of overflows) selects from them
    val q = ((Math.multiplyHigh(hi, reciprocals(d)) + 2L) >>> ((d * 217706 >>> 16) + s - 66)) + 1L >>> 1
    val pow10 = pow10s(d)
    val r = lo - q * pow10
    val ed = e + d
    if (ed < 0) underflow(sign, (r >> 63) + q, r, ed)
    else pack(sign, ((pow10 >>> 1) - (q & 1L) + r >> 63) + q, ed)
  }

  private def divideSignificands(sign: Long, m1: Long, m2: Long, exponent: Int): Long = {
    val inv = 1.0 / m2.toDouble // the only division
    val ratio = m1.toDouble * inv
    // The power of 10 to scale the ratio is calculated from its binary exponent, then is decreased by 1 if the scaled ratio
    // exceeds 10^16 by more than 6 units in the last place
    var k = 1326894 - (java.lang.Double.doubleToRawLongBits(ratio) - 6L >>> 52).toInt * 1233 >> 12 // from 0 to 33
    var scaled = dp(k) * ratio
    if (scaled > 1.0000000000000012E16) {
      k -= 1
      scaled = dp(k) * ratio
    }
    // The error of the estimated quotient is less than 8, so after subtraction of 8 it isn't greater than the exact one
    val q0 = scaled.toLong - 8L
    val r0 = pow10s(k) * m1 - q0 * m2 // not greater than 17 * m2, exact in spite of overflows
    // Gives either the right correction or the next one, then the exact remainder selects from them
    val dq = (r0.toDouble * inv + 0.5000001).toInt
    val q = q0 + dq
    val r = r0 - dq * m2
    val e = exponent - k
    if (e < 0 || q > 10000000000000000L) divideSlow(sign, (r >> 63) + q, r, e)
    else pack(sign, ((r << 1) + m2 - (q & 1L) >> 63) + q, e) // `(r << 1) + m2` is a single instruction on ARM64
  }

  // Handles underflows and quotients that slightly exceed 10^16
  @noinline
  private def divideSlow(sign: Long, m: Long, remainder: Long, e: Int): Long =
    if (e < 0) underflow(sign, m, remainder, e)
    else pack(sign, roundDigits(m, remainder, 1), e + 1)

  private def add(x: Long, y: Long): Long = {
    val significandMask = 0x1FFFFFFFFFFFFFL
    val largeMask = 0x6000000000000000L
    var m1 = x & significandMask
    var m2 = y & significandMask
    var offset1, offset2 = 53
    if ((x & largeMask) == largeMask) {
      val infinity = 0x7800000000000000L
      if ((x & infinity) == infinity) return addNonFinite(x, y)
      m1 = largeSignificand(x)
      offset1 = 51
    }
    if ((y & largeMask) == largeMask) {
      val infinity = 0x7800000000000000L
      if ((y & infinity) == infinity) return addNonFinite(x, y)
      m2 = largeSignificand(y)
      offset2 = 51
    }
    if (m1 == 0L || m2 == 0L) return addZero(x, y, m1, m2)
    val e1 = (x >>> offset1).toInt & 0x3FF
    val e2 = (y >>> offset2).toInt & 0x3FF
    // Branchless swap to have the greater exponent in the first argument
    var de = e1 - e2
    val swap = de >> 31
    val dm = (m1 ^ m2) & swap
    m1 ^= dm
    m2 ^= dm
    de = (de ^ swap) - swap
    val signs = x ^ y
    val neg = signs >> 63 // -1 for different signs
    m2 = (m2 ^ neg) - neg
    val sign = signs & swap ^ x // only the highest bit is used
    val k = 16 - (digitCounts(java.lang.Long.numberOfLeadingZeros(m1)) + m1 >>> 58).toInt
    if (de <= k) packSum(sign, pow10s(de) * m1 + m2, Math.min(e1, e2)) // exact, the absolute value is less than 2 * 10^16
    else addRounded(sign & 0x8000000000000000L, m1, m2, Math.max(e1, e2), de, k)
  }

  // Requires halves of significands, where the first one has the exponent that is greater by `de` and can be scaled without overflow
  @noinline
  private def addExactly(sign: Int, h1: Int, l1: Int, h2: Int, l2: Int, signs: Int, e: Int, de: Int): Long = {
    val neg = signs >> 31 // -1 for different signs
    packSum(signOfInt(sign), pow10s(de) * long(h1, l1) + ((long(h2, l2) ^ neg) - neg), e - de)
  }

  // Requires at least one zero significand
  @noinline
  private def addZero(x: Long, y: Long, m1: Long, m2: Long): Long =
    if (m1 != 0L) fromUnderlying(x) // can be a product that is passed by `fma`
    else if (m2 != 0L) y
    else 0x31C0000000000000L

  private def packSum(signOfFirst: Long, sum: Long, exponent: Int): Long = {
    val s = sum >> 63
    var m = (sum ^ s) - s
    var e = exponent
    if (m > 9999999999999999L) { // rounds half up, then ties to even
      val t = m + 5L
      m = Math.multiplyHigh(t, 7378697629483820647L) >>> 2 // divide a positive long by 10
      if (m * 10L == t) m &= -2L
      e += 1
    }
    pack((signOfFirst ^ s) & 0x8000000000000000L, m, e)
  }

  // Scales the first argument to 16 digits, so usually only the second one (signed) should be rounded
  private def addRounded(sign: Long, m1: Long, m2: Long, e: Int, de: Int, k: Int): Long = {
    val scaled = pow10s(k) * m1
    val d = Math.min(de - k, 17)
    // Gives either the right result or the next one, then the exact remainder selects from them
    val q = ((Math.multiplyHigh(m2 << 9, reciprocals(d)) + 2L) >> ((d * 217706 >>> 16) + 7)) + 1L >> 1
    val sum = q + scaled
    val pow10 = pow10s(d)
    val r = m2 - pow10 * q
    val m = ((pow10 >> 1) - (sum & 1L) + r >> 63) + sum
    // Values that are not in the range from 10^15 (exclusive) to 10^16 (inclusive) have other number of digits to round
    if (isAbove(m - 1000000000000001L, 8999999999999999L)) addSlow(sign, m1, m2, e, de, k + 2)
    else {
      // Branchless selection of the first argument if it isn't changed to avoid removing of added trailing zeros
      val dm = m ^ scaled
      val changed = (dm | -dm) >> 63
      pack(sign, (m1 ^ m) & changed ^ m1, e - (changed.toInt & k))
    }
  }

  // Rounds a sum that has other number of digits than the first argument after scaling to 16 digits, `k` is the power of 10 to
  // scale the first argument to 18 digits
  @noinline
  private def addSlow(sign: Long, m1: Long, m2: Long, e: Int, de: Int, k: Int): Long = {
    val e2 = e - de
    if (de > k) addFar(sign, m1, m2, e - k, de - k, k)
    else { // exact, positive and less than 1.01 * 10^18
      val sum = pow10s(de) * m1 + m2
      if (sum <= 9999999999999999L) pack(sign, sum, e2)
      else roundSum(sign, sum, sum, 0, e2)
    }
  }

  // Adds the second argument (signed) that has `digits` below of 18 digits of the first one after scaling by 10^k
  @noinline
  private def addFar(sign: Long, m1: Long, signedM2: Long, e: Int, digits: Int, k: Int): Long = {
    var m2 = signedM2
    var d = digits
    if (d > 16) { // is less than 0.1 of the last digit, so only the sign matters
      d = 16
      m2 = java.lang.Long.signum(m2)
    }
    // The error of the estimated sum is less than 2 because of rounding down of the scaled second argument
    roundSum(sign, (Math.multiplyHigh(m2 << 9, reciprocals(d)) >> ((d * 217706 >>> 16) + 8)) + pow10s(k) * m1,
      pow10s(k + d) * m1 + m2, d, e)
  }

  // Rounds an exact sum, which is passed modulo 2^64, using its estimation after scaling by 10^-scale:
  // from 9.9 * 10^16 to 1.01 * 10^18, or from 10^16 when the scale is zero
  @noinline
  private def roundSum(sign: Long, estimatedSum: Long, sum: Long, scale: Int, e: Int): Long = {
    // 1 for sums that are less than 10^17, 2 for less than 10^18, or 3 for others
    val d = ((99999999999999999L - estimatedSum >>> 63) + (999999999999999999L - estimatedSum >>> 63)).toInt + 1
    // Gives either the right result or the next one, then the exact remainder (in spite of overflows) selects from them
    var q = ((Math.multiplyHigh(estimatedSum << 3, reciprocals(d)) + 8L) >>> ((d * 217706 >>> 16) + 1)) + 1L >>> 1
    val pow10 = pow10s(scale + d) // up to 10^19
    val r = sum - q * pow10
    if ((q & 1L) - (pow10 >>> 1) > r) q -= 1L
    pack(sign, q, e + d)
  }

  // The following methods for comparison require at least one non-finite argument

  @noinline
  private def compareNonFinite(x: Long, y: Long): Int = Integer.compare(nonFiniteRank(x), nonFiniteRank(y))

  @noinline
  private def isLessNonFinite(x: Long, y: Long, bias: Int): Boolean = {
    val rank = nonFiniteRank(y)
    nonFiniteRank(x) < rank + bias && rank != 2
  }

  // Returns the order in comparisons with at least one non-finite value: -1 for -Infinity, 0 for finite values, 1 for Infinity,
  // and 2 for NaN
  @noinline
  private def nonFiniteRank(x: Long): Int = {
    val nan = 0x7C00000000000000L
    val infinity = 0x7800000000000000L
    if ((x & infinity) != infinity) 0
    else if (x == nan) 2
    else (x >> 63).toInt | 1
  }

  @noinline
  private def canonizeNonFinite(x: Long): Long = {
    val nan = 0x7C00000000000000L
    var z = nan
    if ((x & nan) != nan) z = x & 0xF800000000000000L
    z
  }

  // Canonizes a finite value with the significand that isn't greater than 10^16
  private def pack(sign: Long, m: Long, e: Int): Long =
    if (isAbove(e, 750)) packExtreme(sign, m, e)
    else {
      val q = java.lang.Long.rotateRight(m * -3689348814741910323L, 1) // see comments in `canonizeExtreme`
      if (!isAbove(q, 1844674407370955161L)) {
        if (m == 0L) 0x31C0000000000000L
        else removeTrailingZeros(sign, q, e + 1)
      } else if (m < 0x20000000000000L) e.toLong << 53 | m | sign
      else e.toLong << 51 | m & 0x7FFFFFFFFFFFFL | sign | 0x6000000000000000L
    }

  // Canonizes a finite value with the exponent that isn't in the range from 0 to 750
  @noinline
  private def packExtreme(sign: Long, significand: Long, exponent: Int): Long = {
    val largeMask = 0x6000000000000000L
    if (significand == 0L) 0x31C0000000000000L
    else if (exponent < 0) underflow(sign, significand, 0L, exponent)
    else if (exponent > 782) sign | 0x7800000000000000L // there is no room for 16 additional trailing zeros
    else {
      var m = significand
      var e = exponent
      val x = pack(0L, m, 0) // the exponent is the number of removed trailing zeros
      if (x < largeMask) { // otherwise, there are no trailing zeros
        m = x & 0x1FFFFFFFFFFFFFL
        e += (x >>> 53).toInt
      }
      if (e > 767) { // can be stored only if there is a room for additional trailing zeros
        val zeros = e - 767
        if ((digitCounts(java.lang.Long.numberOfLeadingZeros(m)) + m >>> 58) + zeros > 16) return sign | 0x7800000000000000L
        m *= pow10s(zeros)
        e = 767
      }
      if (m < 0x20000000000000L) e.toLong << 53 | m | sign
      else e.toLong << 51 | m & 0x7FFFFFFFFFFFFL | sign | largeMask
    }
  }

  // Rounds to the minimal exponent, `m` is rounded down and `remainder` is non-zero if that was inexact
  @noinline
  private def underflow(sign: Long, m: Long, remainder: Long, e: Int): Long =
    if (e < -16) 0x31C0000000000000L
    else pack(sign, roundDigits(m, remainder, -e), 0)

  // Rounds off from 1 to 16 digits, `m` is rounded down and `remainder` is non-zero if that was inexact
  @noinline
  private def roundDigits(m: Long, remainder: Long, digits: Int): Long = {
    val pow10 = pow10s(digits)
    // Gives either the right result or the next one, then the exact remainder selects from them as in `roundProduct`
    val q = ((Math.multiplyHigh(m << 9, reciprocals(digits)) + 2L) >>> ((digits * 217706 >>> 16) + 7)) + 1L >>> 1
    var odd = 0L
    if (remainder == 0L) odd = q & 1L // inexact values are never ties
    val r = m - q * pow10
    ((pow10 >>> 1) - odd + r >> 63) + q
  }

  // Requires significands that are less than 2^53. Gives a number with the right integer part if the result is less than 2^53,
  // because the quotient cannot be rounded up to the next integer. Limited powers of 10 are exact and enough to get values that
  // are less than 1 or overflow `Long`
  private inline def truncate(h: Int, l: Int): Double = {
    val de = (h >>> 21 & 0x3FF) - 398
    var z = (h & 0x1FFFFF) * dp(DP32) + unsigned(l)
    if (de < 0) z /= dp(Math.min(-de, 22))
    else z *= dp(Math.min(de, 22))
    if (h < 0) z = -z
    z
  }

  // Is exact for products that are less than 2^53, requires biased exponents from 398 to 420
  private inline def scaleUp(h: Int, l: Int, e: Int): Double = {
    var z = ((h & 0x1FFFFF) * dp(DP32) + unsigned(l)) * dp(e - 398)
    if (h < 0) z = -z
    z
  }

  // Supports significands that aren't less than 2^53, infinities, and NaNs
  @noinline
  private def largeToInt(x: Long): Int = truncateLarge((x >>> 32).toInt, x.toInt).toInt

  // Supports significands that aren't less than 2^53, infinities, and NaNs
  @noinline
  private def largeToLong(x: Long): Long = {
    val h = (x >>> 32).toInt
    val e = h >>> 19 & 0x3FF
    if (e >= 398 && e <= 401) scaleUpToLong(x)
    else truncateLarge(h, x.toInt).toLong
  }

  // Returns an integer or a number that overflows `Long` for numbers without fractional digits
  private def truncateLarge(h: Int, l: Int): Double = {
    val n = 398 - (h >>> 19 & 0x3FF)
    var q = 1.0E22
    if (n > 0) { // halves of the dividend and the divisor are exact and have the same quotient
      q = Math.floor(((h & 0x7FFFF | 0x200000) * 2147483648.0 + (l >>> 1).toDouble) / (dp(Math.min(n, 22)) * 0.5))
    } else if (h == 0x7C000000) q = 0.0
    if (h < 0) q = -q
    q
  }

  // Requires numbers without fractional digits that are less than 2^64 by the absolute value
  @noinline
  private def scaleUpToLong(x: Long): Long = {
    val largeMask = 0x6000000000000000L
    val sign = x >> 63
    var m = x & 0x1FFFFFFFFFFFFFL
    var offset = 53
    if ((x & largeMask) == largeMask) {
      m = largeSignificand(x)
      offset = 51
    }
    m *= pow10s(((x >>> offset).toInt & 0x3FF) - 398)
    if (m < 0L) m = 0x7FFFFFFFFFFFFFFFL - sign // the absolute value of the minimal or maximal value
    (m ^ sign) - sign
  }

  @noinline
  private def toDoubleByProduct(x: Long): Double = {
    val largeMask = 0x6000000000000000L
    var m = x & 0x1FFFFFFFFFFFFFL
    var offset = 53
    if ((x & largeMask) == largeMask) {
      m = largeSignificand(x)
      offset = 51
    }
    val e = (x >>> offset).toInt & 0x3FF // is greater than 767 for non-finite values
    if (e >= 334 && e <= 461) {
      val d = m.toDouble
      val pow10 = dp(e - 398 & 127)
      val p = d * pow10
      // The exact product is a sum of `p` and `r` with the relative error that is less than 2^-100
      val r = pow10ProductError(d, pow10, dph(e - 398 & 127), p) + (d * dp((e - 398 & 127) + 128) + (m - d.toLong).toInt * pow10)
      var z = r * 1.0000000000009095 + p
      if (r * 0.9999999999990905 + p == z) { // isn't too close to a tie
        if (x < 0L) z = -z
        return z
      }
    }
    toAnyDouble(x)
  }

  // Supports any values, including non-finite ones, and those that are close to ties
  @noinline
  private def toAnyDouble(x: Long): Double = {
    val largeMask = 0x6000000000000000L
    var m = x & 0x1FFFFFFFFFFFFFL
    var offset = 53
    if ((x & largeMask) == largeMask) {
      val infinity = 0x7800000000000000L
      if ((x & infinity) == infinity) {
        if (x == 0x7C00000000000000L) return Double.NaN
        return java.lang.Double.longBitsToDouble(x & 0x8000000000000000L | 0x7FF0000000000000L)
      }
      m = largeSignificand(x)
      offset = 51
    }
    val e = (x >>> offset).toInt & 0x3FF
    var d = 0.0
    if (m != 0L) d = scaleToDouble(m, e - 398)
    if (x < 0L) d = -d
    d
  }

  // Rounds the exact value of `m * 10^e` half to even, requires `m` from 1 to 10^16. Uses the same estimation of products as
  // `fromFiniteDouble`. The minimal non-zero relative distance to a half between doubles is 2^-115 for all values (was calculated by
  // continued fractions), but the error is less than 2^-121
  private def scaleToDouble(m: Long, e: Int): Double =
    if (e < -342) 0.0
    else if (e > 308) Double.PositiveInfinity
    else {
      val j = (e + 342) / 19 - 18
      val pow10 = pow10s(e - j * 19)
      var lo = 0L
      val hi = unsignedMultiplyFull(m, pow10, v => lo = v)
      var n = java.lang.Long.numberOfLeadingZeros(hi)
      var h = hi << n | lo >>> 1 >>> ~n // the highest 64 bits of the exact product
      var l = lo << n
      if (hi == 0L) {
        n = java.lang.Long.numberOfLeadingZeros(lo)
        h = lo << n
        l = 0L
        n += 64
      }
      val i = (j << 1) + 36
      val ph = widePow10s(i)
      var product = 0L // the lowest 64 bits
      val productHigh = unsignedMultiplyFull(h, ph, v => product = v)
      val low = (unsignedMultiplyHigh(h, widePow10s(i + 1)) >>> 2) + (unsignedMultiplyHigh(ph, l) >>> 2) + (product >>> 2) + 4L
      val high = productHigh + (low >>> 62)
      var z = high >>> 1 // from 2^61 to 2^63
      if ((high & 1L) != 0L || (low & 0x3FFFFFFFFFFFFFFFL) > 4L) z |= 1L // the last bit is set for inexact values
      val s = (j * 2068207 >> 15) - n + 66 // the result is z * 2^s
      if (s - java.lang.Long.numberOfLeadingZeros(z) >= -1085) {
        val s1 = s >> 1 // 2 multiplications are exact and don't overflow before the last one
        z.toDouble * java.lang.Double.longBitsToDouble(s1 + 1023L << 52) * java.lang.Double.longBitsToDouble(s - s1 + 1023L << 52)
      } else { // is less than the minimal normal value
        val shift = -1074 - s
        if (shift > 63) 0.0
        else {
          z += (z >>> shift & 1L) + (1L << shift - 1) - 1L
          java.lang.Double.longBitsToDouble(z >>> shift)
        }
      }
    }

  // Requires a finite value with the significand that isn't less than 2^53
  private inline def largeSignificand(x: Long): Long = x & 0x7FFFFFFFFFFFFL | 0x20000000000000L

  // Supports values with zero in the lowest 53 bits, including zeros and non-finite ones
  @noinline
  private def negateSpecial(x: Long): Long = {
    var z = canonizeZero(x)
    if (z != 0x31C0000000000000L && z != 0x7C00000000000000L) z ^= 0x8000000000000000L
    z
  }

  // The following methods require at least one non-finite argument

  // Uses the mask to check the second argument, because subtraction inverts its sign without canonization, including NaNs
  @noinline
  private def addNonFinite(x: Long, y: Long): Long = {
    val nan = 0x7C00000000000000L
    val infinity = 0x7800000000000000L
    var z = y // the infinite argument if there are no NaNs
    if ((x & infinity) == infinity) z = x
    if (x == nan || (y & nan) == nan || (x ^ y) == 0x8000000000000000L) nan // the last check is for opposite infinities
    else z
  }

  @noinline
  private def multiplyNonFinite(x: Long, y: Long): Long = {
    val nan = 0x7C00000000000000L
    if (x == nan || y == nan || Decimal64.isZero(x) || Decimal64.isZero(y)) nan
    else (x ^ y) & 0x8000000000000000L | 0x7800000000000000L
  }

  // Requires at least one zero significand
  @noinline
  private def divideZero(x: Long, y: Long, m1: Long, m2: Long): Long =
    if (m2 != 0L) 0x31C0000000000000L
    else if (m1 == 0L) 0x7C00000000000000L
    else (x ^ y) & 0x8000000000000000L | 0x7800000000000000L

  @noinline
  private def divideNonFinite(x: Long, y: Long): Long = {
    val nan = 0x7C00000000000000L
    val infinity = 0x7800000000000000L
    if (x == nan || y == nan || (x & y & infinity) == infinity) nan
    else if ((x & infinity) == infinity) (x ^ y) & 0x8000000000000000L | infinity
    else 0x31C0000000000000L
  }

  @noinline
  private def remainderNonFinite(x: Long, y: Long): Long = {
    val nan = 0x7C00000000000000L
    val infinity = 0x7800000000000000L
    if ((x & infinity) == infinity || y == nan) nan
    else canonizeZero(x)
  }

  // Requires at least one zero significand
  @noinline
  private def remainderZero(m2: Long): Long = {
    var z = 0x31C0000000000000L
    if (m2 == 0L) z = 0x7C00000000000000L
    z
  }

  @noinline
  private def fmaNonFinite(x: Long, y: Long, z: Long): Long = {
    val infinity = 0x7800000000000000L
    var p = 0x31C0000000000000L // any finite value
    if ((x & infinity) == infinity || (y & infinity) == infinity) p = multiplyNonFinite(x, y)
    addNonFinite(p, z)
  }

  // Removes the rest of trailing zeros
  private def removeTrailingZeros(sign: Long, significand: Long, biasedExponent: Int): Decimal64 = {
    var m = significand
    var e = biasedExponent
    val q = java.lang.Long.rotateRight(m * -4078282918271054303L, 8)
    if (!isAbove(q, 184467440737L)) {
      m = q
      e += 8
    }
    removeUpTo7TrailingZeros(sign, m, e)
  }

  private def removeUpTo7TrailingZeros(sign: Long, significand: Long, biasedExponent: Int): Decimal64 = {
    var m = significand
    var e = biasedExponent
    var q = java.lang.Long.rotateRight(m * -3276141747490816367L, 4)
    if (!isAbove(q, 1844674407370955L)) {
      m = q
      e += 4
    }
    q = java.lang.Long.rotateRight(m * -8116567392432202711L, 2)
    if (!isAbove(q, 184467440737095516L)) {
      m = q
      e += 2
    }
    q = java.lang.Long.rotateRight(m * -3689348814741910323L, 1)
    if (!isAbove(q, 1844674407370955161L)) {
      m = q
      e += 1
    }
    e.toLong << 53 | m | sign // `m` is less than 2^53 because at least one trailing zero was removed before
  }

  // The following methods are for operations with the provided ordinal of the rounding mode, except `RoundingMode.HALF_EVEN`. They
  // use the same algorithms, but return `0L`, that isn't a canonized value, if the result is close to a power of 10 or to limits of exponents

  private def multiplyRounded(x: Long, y: Long, rm: Int): Long = {
    val xh = (x >>> 32).toInt
    val yh = (y >>> 32).toInt
    if (((xh << 1 & xh | yh << 1 & yh) & 0x40000000) != 0) multiplyRoundedLarge(x, y, rm)
    else {
      val xl = x.toInt
      val yl = y.toInt
      fastMultiplyExact(x, y, xh, xl, yh, yl, xh >>> 21 & 0x3FF, xh & 0x1FFFFF, yh >>> 21 & 0x3FF, yh & 0x1FFFFF, false, rm)
    }
  }

  @noinline
  private def multiplyRoundedLarge(x: Long, y: Long, rm: Int): Long = {
    val xh = (x >>> 32).toInt
    val xl = x.toInt
    val yh = (y >>> 32).toInt
    val yl = y.toInt
    var offset1 = 21
    var h1 = xh & 0x1FFFFF
    var offset2 = 21
    var h2 = yh & 0x1FFFFF
    if ((xh & 0x78000000) == 0x78000000 || (yh & 0x78000000) == 0x78000000) return 0L
    if ((xh & 0x60000000) == 0x60000000) {
      offset1 = 19
      h1 = xh & 0x7FFFF | 0x200000
    }
    if ((yh & 0x60000000) == 0x60000000) {
      offset2 = 19
      h2 = yh & 0x7FFFF | 0x200000
    }
    fastMultiplyFinite(x, y, xh, xl, yh, yl, xh >>> offset1 & 0x3FF, h1, yh >>> offset2 & 0x3FF, h2, false, rm)
  }

  private def divideRounded(x: Long, y: Long, rm: Int): Long = {
    val xh = (x >>> 32).toInt
    val yh = (y >>> 32).toInt
    if (((xh << 1 & xh | yh << 1 & yh) & 0x40000000) != 0) divideRoundedLarge(x, y, rm)
    else {
      val xl = x.toInt
      val yl = y.toInt
      fastDivideExact(x, y, xh, xl, yh, yl, xh >>> 21 & 0x3FF, xh & 0x1FFFFF, yh >>> 21 & 0x3FF, yh & 0x1FFFFF, false, rm)
    }
  }

  @noinline
  private def divideRoundedLarge(x: Long, y: Long, rm: Int): Long = {
    val xh = (x >>> 32).toInt
    val xl = x.toInt
    val yh = (y >>> 32).toInt
    val yl = y.toInt
    var offset1 = 21
    var h1 = xh & 0x1FFFFF
    var offset2 = 21
    var h2 = yh & 0x1FFFFF
    if ((xh & 0x78000000) == 0x78000000 || (yh & 0x78000000) == 0x78000000) return 0L
    if ((xh & 0x60000000) == 0x60000000) {
      offset1 = 19
      h1 = xh & 0x7FFFF | 0x200000
    }
    if ((yh & 0x60000000) == 0x60000000) {
      offset2 = 19
      h2 = yh & 0x7FFFF | 0x200000
    }
    fastDivideFinite(x, y, xh, xl, yh, yl, xh >>> offset1 & 0x3FF, h1, yh >>> offset2 & 0x3FF, h2, false, rm)
  }

  private def addRounded(x: Long, y: Long, rm: Int): Long = {
    val xh = (x >>> 32).toInt
    val yh = (y >>> 32).toInt
    if (((xh << 1 & xh | yh << 1 & yh) & 0x40000000) != 0) addRoundedLarge(x, y, rm)
    else {
      val xl = x.toInt
      val yl = y.toInt
      fastAddFinite(x, y, xh, xl, yh, yl, xh >>> 21 & 0x3FF, xh & 0x1FFFFF, yh >>> 21 & 0x3FF, yh & 0x1FFFFF, false, rm)
    }
  }

  @noinline
  private def addRoundedLarge(x: Long, y: Long, rm: Int): Long = {
    val xh = (x >>> 32).toInt
    val xl = x.toInt
    val yh = (y >>> 32).toInt
    val yl = y.toInt
    var offset1 = 21
    var h1 = xh & 0x1FFFFF
    var offset2 = 21
    var h2 = yh & 0x1FFFFF
    if ((xh & 0x78000000) == 0x78000000 || (yh & 0x78000000) == 0x78000000) return 0L
    if ((xh & 0x60000000) == 0x60000000) {
      offset1 = 19
      h1 = xh & 0x7FFFF | 0x200000
    }
    if ((yh & 0x60000000) == 0x60000000) {
      offset2 = 19
      h2 = yh & 0x7FFFF | 0x200000
    }
    fastAddFinite(x, y, xh, xl, yh, yl, xh >>> offset1 & 0x3FF, h1, yh >>> offset2 & 0x3FF, h2, false, rm)
  }

  // Special values are left for `fmaRarely`
  private def fmaRounded(x: Long, y: Long, z: Long, rm: Int): Long = {
    val xh = (x >>> 32).toInt
    val yh = (y >>> 32).toInt
    val p = ((xh & 0x1FFFFF) * dp(DP32) + unsigned(x.toInt)) * ((yh & 0x1FFFFF) * dp(DP32) + unsigned(y.toInt))
    val e = (xh >>> 21 & 0x3FF) + (yh >>> 21 & 0x3FF) - 398
    if (((xh << 1 & xh | yh << 1 & yh) & 0x40000000) != 0 || p > 9007199254740991.0 || isAbove(e, 767)) {
      fmaByDoubles(x, y, z, rm)
    } else { // the product is exact
      var r = addRounded(long(low32(p * 2.3283064365386963E-10) | e << 21 | (xh ^ yh) & 0x80000000, low32(p)), z, rm)
      if (r == 0L) r = fmaRarely(x, y, z, rm)
      r
    }
  }

  // Supports any values
  @noinline
  private def roundToAny(x: Long, tick: Long, rm: Int): Long = {
    val significandMask = 0x1FFFFFFFFFFFFFL
    val largeMask = 0x6000000000000000L
    var m1 = x & significandMask
    var m2 = tick & significandMask
    var offset1, offset2 = 53
    if ((x & largeMask) == largeMask) {
      val infinity = 0x7800000000000000L
      if ((x & infinity) == infinity) return roundToNonFinite(x, tick)
      m1 = largeSignificand(x)
      offset1 = 51
    }
    if ((tick & largeMask) == largeMask) {
      val infinity = 0x7800000000000000L
      if ((tick & infinity) == infinity) return roundToNonFinite(x, tick)
      m2 = largeSignificand(tick)
      offset2 = 51
    }
    if (m1 == 0L || m2 == 0L) return remainderZero(m2)
    roundToMultiple(x, m1, m2, (x >>> offset1).toInt & 0x3FF, (tick >>> offset2).toInt & 0x3FF, rm)
  }

  // Requires decoded arguments that are not zeros. Quotients are rounded half up at first, see comments in `roundQuotient`
  private def roundToMultiple(x: Long, m1: Long, m2: Long, e1: Int, e2: Int, rm: Int): Long = {
    val de = e1 - e2
    val k1 = Math.max(de, 0)
    val k2 = k1 - de
    // Only the significand with the greater exponent is scaled, another one is less than 10^16
    if (Math.abs(de) > 18 || dp(k1 + k2) * ((m1 ^ m2) & (de >> 31) ^ m1).toDouble > 4.0E18) {
      roundToMultipleFar(x, m1, m2, e1, e2, rm)
    } else {
      val sign = x & 0x8000000000000000L
      val m = pow10s(k1) * m1
      val d = pow10s(k2) * m2
      val q = ((d >>> 1) + m) / d
      // Is not greater than 8 * 10^18, the significand of the tick isn't scaled to avoid removing of added trailing zeros
      val z = roundQuotient(sign, q, m - q * d << 1, d, rm) * m2
      if (z <= 9999999999999999L) pack(sign, z, e2)
      else fromSignificand((sign >>> 32).toInt, z, 398 - e2, rm)
    }
  }

  // Supports any difference of exponents
  @noinline
  private def roundToMultipleFar(x: Long, m1: Long, m2: Long, e1: Int, e2: Int, rm: Int): Long = {
    val signMask = 0x8000000000000000L
    val sign = x & signMask
    if (e1 < e2) pack(sign, roundQuotient(sign, 0L, 1L, 4L, rm) * m2, e2) // is less than a half of the tick
    else {
      // The exact multiple is a sum of the value and a correction that has up to 16 digits, so it is rounded only once
      var r = remainderOf(m1, m2, e1 - e2, 1.0 / m2.toDouble)
      // Only parity of the quotient is needed and only for ties, when the doubled quotient is odd and is equal modulo 4 to the
      // product of odd parts of significands, because powers of 5 are equal to 1 and inverses of odd numbers are equal to them
      val odd1 = m1 >>> java.lang.Long.numberOfTrailingZeros(m1)
      val odd2 = m2 >>> java.lang.Long.numberOfTrailingZeros(m2)
      var q = odd1 * odd2 >>> 1 & 1L
      if (r << 1 >= m2) {
        q += 1L
        r -= m2
      }
      val c = (roundQuotient(sign, q, r << 1, m2, rm) - q) * m2 - r
      val correction = pack((c ^ sign) & signMask, Math.abs(c), e2)
      if (rm == 6) add(x, correction) // RoundingMode.HALF_EVEN
      else addByMode(x, correction, rm)
    }
  }

  // Requires at least one non-finite value
  @noinline
  private def roundToNonFinite(x: Long, tick: Long): Long = {
    val nan = 0x7C00000000000000L
    if (x == nan || Decimal64.isZero(tick) || !Decimal64.isFinite(tick)) nan
    else x
  }

  // Requires the remainder of a quotient that is rounded to nearest and the difference of its absolute value and a half of the
  // divisor, returns the number to add to the quotient
  private def correction(sign: Int, r: Double, c: Double, rm: Int): Double = {
    var dq = 0.0
    (rm: @switch) match {
      case 0 => if (r > 0.0) dq = 1.0 // RoundingMode.UP
      case 1 => if (r < 0.0) dq = -1.0 // RoundingMode.DOWN
      case 2 => // RoundingMode.CEILING
        if (sign == 0 && r > 0.0) dq = 1.0
        else if (sign != 0 && r < 0.0) dq = -1.0
      case 3 => // RoundingMode.FLOOR
        if (sign != 0 && r > 0.0) dq = 1.0
        else if (sign == 0 && r < 0.0) dq = -1.0
      case 4 => // RoundingMode.HALF_UP
        if (r > 0.0 && c >= 0.0) dq = 1.0
        else if (r < 0.0 && c > 0.0) dq = -1.0
      case 5 => // RoundingMode.HALF_DOWN
        if (r > 0.0 && c > 0.0) dq = 1.0
        else if (r < 0.0 && c >= 0.0) dq = -1.0
      case _ => if (r != 0.0) dq = Double.NaN // RoundingMode.UNNECESSARY, inexact results are left for slow versions
    }
    dq
  }

  // Requires the quotient that is rounded to nearest and the difference with the exact one, see comments in `correction`
  private def packRoundedQuotient(sign: Int, q0: Double, dq: Double, r: Double, c: Double, e: Int, rm: Int): Long = {
    var n = (q0 - 1.0E15) + dq // is exact
    if (r < 0.0) n -= 1.0
    if (n >= 0.0 && n < 9.0E15 && !isAbove(e, 750)) { // the quotient has 16 digits after rounding it down
      val dq2 = dq + correction(sign, r, c, rm)
      val q = q0 + dq2
      if (q <= 9007199254740991.0) packDouble(sign, q, e)
      else if (q > 0.0) packLong(sign, long(q0) + low32(dq2).toLong, e)
      else 0L // is NaN for inexact results if rounding is forbidden
    } else 0L
  }

  // Requires a quotient that is rounded to nearest or half up, but can be greater by 1: `r` is its doubled exact remainder, which
  // is increased by 1 if a part of the last digit is dropped, and `d` is the divisor
  private def roundQuotient(sign: Long, q: Long, r: Long, d: Long, rm: Int): Long =
    (rm: @switch) match {
      case 0 => (-r >>> 63) + q // RoundingMode.UP
      case 1 => (r >> 63) + q // RoundingMode.DOWN
      case 2 => // RoundingMode.CEILING, has no branches on signs because they are hard to predict
        val down = sign >> 63
        (r >> 63 & down) + (-r >>> 63 & ~down) + q
      case 3 => // RoundingMode.FLOOR
        val up = sign >> 63
        (r >> 63 & ~up) + (-r >>> 63 & up) + q
      case 4 => (r + d >> 63) + q // RoundingMode.HALF_UP
      case 5 => (r + d - 1L >> 63) + q // RoundingMode.HALF_DOWN
      case 6 => (r + d - (q & 1L) >> 63) + q // RoundingMode.HALF_EVEN
      case _ => // RoundingMode.UNNECESSARY
        if (r != 0L) roundingError()
        q
    }

  @noinline
  private def roundAnyDigits(sign: Int, q: Long, lo: Long, sticky: Boolean, pow10: Long, e: Int, rm: Int): Long = {
    var r = lo - q * pow10 << 1 // the doubled remainder
    if (sticky) r += 1L
    packAnyQuotient(sign, q, r, pow10, e, rm)
  }

  // Supports quotients with any number of digits and any exponents. Adds more digits to have 18 of them at least, then makes the last
  // one odd if the rest isn't 0. That doesn't affect the following rounding because 2 digits are rounded off at least
  @noinline
  private def packAnyQuotient(sign: Int, q: Long, r: Long, d: Long, e: Int, rm: Int): Long = {
    if ((q | r) == 0L) return 0x31C0000000000000L
    val s = r >> 63
    var m = q + s
    var rest = (r >> 1) + (d & s) // is not negative
    var scale = 398 - e
    while (m < 100000000000000000L) {
      rest *= 10L // up to 10^19
      val digit = java.lang.Long.divideUnsigned(rest, d)
      rest -= digit * d
      m = m * 10L + digit
      scale += 1
    }
    if (rest != 0L || (r & 1L) != 0L) m |= 1L
    fromSignificand(sign, m, scale, rm)
  }

  // Unsigned `x > y`. Scala.js doesn't fold comparisons of results of `compareUnsigned` with 0
  private inline def isAbove(x: Long, y: Long): Boolean = (x ^ 0x8000000000000000L) > (y ^ 0x8000000000000000L)

  private inline def isAbove(x: Int, y: Int): Boolean = (x ^ 0x80000000) > (y ^ 0x80000000)

  // Checks the quotient after rounding it down
  private inline def hasSixteenDigits(q: Long, r: Long): Boolean =
    isAbove(9000000000000000L, (r >> 63) + q - 1000000000000000L)

  // See comments in `fromDouble`
  private def fromNonZeroDouble(x: Double, rm: Int): Long = {
    val absX = Math.abs(x)
    if (absX >= 1E-47 && absX < 1E78) {
      val n = ((java.lang.Double.doubleToRawLongBits(absX) >>> 52).toInt - 1023) * 315653 >> 20
      var k = 15 - n
      var pow10 = dp(k & 127)
      var p = absX * pow10
      if (p > 1.0E16 || p == 1.0E16 && pow10ProductError(absX, pow10, dph(k & 127), p) + absX * dp((k & 127) + 128) >= 0.0) {
        k -= 1
        pow10 = dp(k & 127)
        p = absX * pow10
      }
      val q = Math.floor(p)
      val d = pow10ProductError(absX, pow10, dph(k & 127), p) + absX * dp((k & 127) + 128) + (p - q)
      val dq = Math.floor(d + 0.5)
      val r = d - dq
      val c = Math.abs(r) - 0.5
      if (c > -1.0E-12) 0L // is too close to a tie
      else {
        var sign = 0
        if (x < 0.0) sign = 0x80000000
        if (c >= -0.499999999999) packRoundedQuotient(sign, q, dq, r, c, 398 - k, rm)
        else packIfExact(sign, absX, q + dq, k) // is close to an integer
      }
    } else 0L
  }

  // Requires `m` that is close to `x * 10^k`, equal values are possible only for powers of 10 that are exact in doubles
  private def packIfExact(sign: Int, x: Double, m: Double, k: Int): Long = {
    var z = 0L
    val n = Math.abs(k)
    if (n <= 22 && m <= 1.0E16) {
      val pow10 = dp(n)
      var a = x
      var b = m
      if (k < 0) {
        a = m
        b = x
      }
      // The 1st check is required by `productError`, that is exact only for the rounded product
      if (a * pow10 == b && pow10ProductError(a, pow10, dph(n), b) == 0.0) z = packLong(sign, long(m), 398 - k)
    }
    z
  }

  // Requires a rounding mode other than `RoundingMode.HALF_EVEN`
  private inline def addByMode(x: Long, y: Long, rm: Int): Long = {
    var z = addRounded(x, y, rm)
    if (z == 0L) z = addSlowly(x, y, rm)
    z
  }

  // Requires a rounding mode other than `RoundingMode.HALF_EVEN`
  private inline def multiplyByMode(x: Long, y: Long, rm: Int): Long = {
    var z = multiplyRounded(x, y, rm)
    if (z == 0L) z = multiplySlowly(x, y, 0, rm)
    z
  }

  // The following methods support any values. Exact results that don't fit in `Long` are truncated to 18 digits at least, and the
  // last digit is made odd if the rest isn't 0. That doesn't affect the following rounding because 2 digits are rounded off at
  // least

  @noinline
  private def addSlowly(x: Long, y: Long, rm: Int): Long =
    if (isZeroOrNonFinite(x) || isZeroOrNonFinite(y)) add(x, y)
    else addNonZero(finiteUnscaledValue(x), finiteScale(x), finiteUnscaledValue(y), finiteScale(y), rm)

  @noinline
  private def multiplySlowly(x: Long, y: Long, minExponent: Int, rm: Int): Long = {
    if (isZeroOrNonFinite(x) || isZeroOrNonFinite(y)) return multiplyLarge(x, y)
    val m1 = finiteUnscaledValue(x)
    val m2 = finiteUnscaledValue(y)
    val scale = finiteScale(x) + finiteScale(y)
    val m = m1 * m2 // is exact when the product is less than 2^63
    val p = m1.toDouble * m2.toDouble
    val absP = Math.abs(p)
    if (absP < 9.2E18) fromUnscaledToExponent(m, scale, minExponent, rm)
    else {
      val digits = (Math.log10(absP) - 17.1).toInt // from 1 to 14, the quotient is from 1.2 * 10^17 to 1.3 * 10^18
      val pow10 = pow10s(digits)
      val q = (p / pow10.toDouble).toLong
      fromUnscaledToExponent(correctToOdd(q, m - q * pow10, pow10), scale - digits, minExponent, rm)
    }
  }

  @noinline
  private def divideSlowly(x: Long, y: Long, minExponent: Int, rm: Int): Long = {
    if (isZeroOrNonFinite(x) || isZeroOrNonFinite(y)) return divideAny(x, y)
    val m1 = finiteUnscaledValue(x)
    val m2 = finiteUnscaledValue(y)
    val ratio = m1.toDouble / m2.toDouble
    val k = (18.1 - Math.log10(Math.abs(ratio))).toInt // from 2 to 34, the quotient is from 1.2 * 10^17 to 1.3 * 10^18
    val k1 = Math.min(k, 17)
    val pow1 = pow10s(k1)
    val pow2 = pow10s(k - k1)
    // The error of the estimated quotient is less than 701, so the remainder is less than 2^63 and is exact in spite of
    // overflows
    val q = (ratio * pow1.toDouble * pow2.toDouble).toLong
    fromUnscaledToExponent(correctToOdd(q, m1 * pow1 * pow2 - q * m2, m2), finiteScale(x) - finiteScale(y) + k, minExponent, rm)
  }

  // Requires non-zero significands that are not greater than 10^16 by the absolute value
  private def addNonZero(m1: Long, scale1: Int, m2: Long, scale2: Int, rm: Int): Decimal64 =
    if (scale1 > scale2) addNonZero(m2, scale2, m1, scale1, rm)
    else {
      val de = scale2 - scale1
      val k = (18.1 - Math.log10(Math.abs(m1.toDouble))).toInt // from 2 to 18, scales to the range from 1.2 * 10^17 to 1.3 * 10^18
      if (de <= k) fromAnyUnscaled(pow10s(de) * m1 + m2, scale2, rm)
      else {
        val pow10 = pow10s(Math.min(de - k, 17)) // is greater than any significand if the difference is greater
        fromAnyUnscaled(correctToOdd(pow10s(k) * m1, m2, pow10), scale1 + k, rm)
      }
    }

  // Returns `q + r / d` that is rounded to odd
  private def correctToOdd(q: Long, r: Long, d: Long): Long = {
    val dq = r / d
    roundToOdd(q + dq, java.lang.Long.signum(r - dq * d) * java.lang.Long.signum(d))
  }

  // Requires the sign of the difference between the exact value and `m`, which is less than 1 by the absolute value
  private def roundToOdd(m: Long, sign: Int): Long = {
    var r = m
    if ((m & 1L) == 0L) r += sign
    r
  }

  // Such arguments give results that don't need rounding, except the last argument of `fma`
  private def isZeroOrNonFinite(x: Long): Boolean = Decimal64.isZero(x) || !Decimal64.isFinite(x)

  // Requires a non-zero value that is rounded to odd if has 18 digits or more
  private def fromUnscaledToExponent(unscaledValue: Long, scale: Int, minExponent: Int, rm: Int): Long = {
    val digits = minExponent - 398 + scale
    if (digits <= 0) fromAnyUnscaled(unscaledValue, scale, rm)
    else {
      val z = roundToExponent((unscaledValue >>> 32).toInt & 0x80000000, Math.abs(unscaledValue), digits, minExponent, rm)
      val infinity = 0x7800000000000000L
      if (rm == 7 && (z & infinity) == infinity) overflowOrUnderflowError() // RoundingMode.UNNECESSARY
      z
    }
  }

  private def multiplyToExponent(x: Long, y: Long, minExponent: Int, rm: Int): Long = {
    val xh = (x >>> 32).toInt
    val yh = (y >>> 32).toInt
    val p = ((xh & 0x1FFFFF) * dp(DP32) + unsigned(x.toInt)) * ((yh & 0x1FFFFF) * dp(DP32) + unsigned(y.toInt))
    val e = (xh >>> 21 & 0x3FF) + (yh >>> 21 & 0x3FF) - 398
    if (((xh << 1 & xh | yh << 1 & yh) & 0x40000000) != 0 || p == 0.0 || e < 0 || Math.max(e, minExponent) > 750) {
      multiplySlowly(x, y, minExponent, rm)
    } else if (p > 9007199254740991.0) {
      var r = roundProductToExponent(x, y, p, e, minExponent, rm)
      if (r == 0L) r = multiplySlowly(x, y, minExponent, rm)
      r
    } else {
      val sign = (xh ^ yh) & 0x80000000
      if (e >= minExponent) packDouble(sign, p, e)
      else roundRatio(sign, p, dp(Math.min(minExponent - e, 17)), minExponent, rm)
    }
  }

  private def divideToExponent(x: Long, y: Long, minExponent: Int, rm: Int): Long = {
    val xh = (x >>> 32).toInt
    val yh = (y >>> 32).toInt
    val digits = (xh >>> 21 & 0x3FF) - (yh >>> 21 & 0x3FF) + 398 - minExponent
    var n = (xh & 0x1FFFFF) * dp(DP32) + unsigned(x.toInt)
    var d = (yh & 0x1FFFFF) * dp(DP32) + unsigned(y.toInt)
    if (digits > 0) n *= dp(Math.min(digits, 17))
    else d *= dp(Math.min(-digits, 17))
    if (((xh << 1 & xh | yh << 1 & yh) & 0x40000000) != 0 || n == 0.0 || d == 0.0 || minExponent > 750) {
      divideSlowly(x, y, minExponent, rm)
    } else if (Math.max(n, d) > 9007199254740991.0) {
      var r = 0L
      if (digits >= 0) r = roundQuotientToExponent(x, y, digits, minExponent, rm)
      if (r == 0L) r = divideSlowly(x, y, minExponent, rm)
      r
    } else roundRatio((xh ^ yh) & 0x80000000, n, d, minExponent, rm)
  }

  // The following methods require non-zero significands that are less than 2^53 and return `0L`, that isn't a canonized value, if
  // the result is close to a power of 10 or to limits of exponents, or if rounding is forbidden

  @noinline
  private def roundProductToExponent(x: Long, y: Long, p: Double, e: Int, minExponent: Int, rm: Int): Long = {
    val xh = (x >>> 32).toInt
    val xl = x.toInt
    val yh = (y >>> 32).toInt
    val yl = y.toInt
    val h1 = xh & 0x1FFFFF
    val h2 = yh & 0x1FFFFF
    var d = ((bits(h1, xl) + bits(h2, yl) - 2) * 315653 >> 20) - 15 // see comments in `fastMultiplyExact`
    if (dp(d) * 1.000000000000001E16 <= p) d += 1
    d = Math.max(d, minExponent - e)
    if (d <= 0 || d > 16) 0L
    else {
      val m1 = h1 * dp(DP32) + unsigned(xl)
      val m2 = h2 * dp(DP32) + unsigned(yl)
      val pow10 = dp(d)
      val inv = dp(128 - d)
      val q0 = Math.floor(p * inv)
      val p2 = q0 * pow10
      val rh = p - p2
      val rl = productError(m1, m2, p) - pow10ProductError(q0, pow10, dph(d), p2)
      val dq = Math.floor((rh + rl) * inv + 0.5)
      packToExponent((xh ^ yh) & 0x80000000, q0, dq, ((rh - dq * dph(d)) + rl) - dq * (pow10 - dph(d)), pow10, e + d, rm)
    }
  }

  @noinline
  private def roundQuotientToExponent(x: Long, y: Long, digits: Int, minExponent: Int, rm: Int): Long = {
    val xh = (x >>> 32).toInt
    val xl = x.toInt
    val yh = (y >>> 32).toInt
    val yl = y.toInt
    val h1 = xh & 0x1FFFFF
    val h2 = yh & 0x1FFFFF
    var m1 = h1 * dp(DP32) + unsigned(xl)
    val m2 = h2 * dp(DP32) + unsigned(yl)
    val inv = 1.0 / m2
    val ratio = m1 * inv
    var k = 16777216 - (bits(h1, xl) - bits(h2, yl) + 1) * 315653 >> 20 // see comments in `fastDivideExact`
    if (ratio * dp(k) < 1.000000000000001E15) k += 1
    k = Math.min(k, digits)
    val q0 = Math.floor(ratio * dp(k))
    if (k > 22) m1 *= dp(k - 22)
    val i = Math.min(k, 22)
    val p1 = m1 * dp(i)
    val p2 = q0 * m2
    val rh = p1 - p2
    val rl = pow10ProductError(m1, dp(i), dph(i), p1) - productError(q0, m2, p2)
    val dq = Math.floor((rh + rl) * inv + 0.5)
    val c = m2 * 134217729.0
    val a = c - (c - m2)
    packToExponent((xh ^ yh) & 0x80000000, q0, dq, ((rh - dq * a) + rl) - dq * (m2 - a), m2, digits - k + minExponent, rm)
  }

  // Requires a quotient that is rounded to nearest and its exact remainder
  private def packToExponent(sign: Int, q0: Double, dq: Double, r: Double, d: Double, e: Int, rm: Int): Long = {
    var n = (q0 - 1.0E16) + dq // is exact
    if (r < 0.0) n -= 1.0
    if (n >= 0.0 || isAbove(e, 750)) 0L // the quotient has 17 digits after rounding it down
    else {
      val c = Math.abs(r) - d * 0.5
      var dq2 = dq
      if (rm != 6) dq2 += correction(sign, r, c, rm)
      else if (c > 0.0 || c == 0.0 && ((low32(q0) + low32(dq)) & 1) != 0) { // RoundingMode.HALF_EVEN
        if (r > 0.0) dq2 += 1.0
        else dq2 -= 1.0
      }
      val q = q0 + dq2
      if (q <= 9007199254740991.0) packDouble(sign, q, e)
      else if (q > 0.0) packLong(sign, long(q0) + low32(dq2).toLong, e)
      else 0L // is NaN for inexact results if rounding is forbidden
    }
  }

  // Rounds `n / d` to an integer, requires positive integers: `n` up to 2^53, and `d` up to 2^53 or a power of 10 up to 10^17
  private def roundRatio(sign: Int, n: Double, d: Double, e: Int, rm: Int): Long = {
    var q = Math.floor(n / d)
    var r = n - q * d // exact
    if (r < 0.0) { // the ratio was rounded up to an integer
      q -= 1.0
      r += d
    }
    r += r
    val isRoundedUp = // thresholds that are greater by 1 than the divisor are not used because can be inexact
      if (rm == 6) r > d || r == d && (low32(q) & 1) != 0 // RoundingMode.HALF_EVEN
      else if (rm == 5) r > d // RoundingMode.HALF_DOWN
      else if (rm == 4) r >= d // RoundingMode.HALF_UP
      else r >= roundingThreshold(sign, r, d, rm)
    if (isRoundedUp) q += 1.0
    packDouble(sign, q, e)
  }

  // Returns the exact difference between the product and the rounded one, requires `x` that has up to 24 significant bits and
  // a power of 10 with its high part from `dph`
  private inline def floatProductError(x: Double, y: Double, yh: Double, p: Double): Double = x * yh - p + (y - yh) * x

  // Returns `0L`, that isn't a canonized value, for inexact results if rounding is forbidden or for quotients that have not 16 digits
  private def fromNonZeroFloat(x: Float, rm: Int): Long = {
    val absX = Math.abs(x.toDouble)
    val n = ((java.lang.Double.doubleToRawLongBits(absX) >>> 52).toInt - 1023) * 315653 >> 20
    var k = 15 - n
    var pow10 = dp(k & 127)
    var p = absX * pow10
    if (p > 1.0E16 || p == 1.0E16 && floatProductError(absX, pow10, dph(k & 127), p) + absX * dp((k & 127) + 128) >= 0.0) {
      k -= 1
      pow10 = dp(k & 127)
      p = absX * pow10
    }
    val q = Math.floor(p)
    val d = floatProductError(absX, pow10, dph(k & 127), p) + absX * dp((k & 127) + 128) + (p - q)
    val dq = Math.floor(d + 0.5)
    // The minimal non-zero distance to an integer or to a tie is 2^-29.7 for all floats
    var r = d - dq
    if (Math.abs(r) < 1.0E-12) r = 0.0
    var c = Math.abs(r) - 0.5
    if (c > -1.0E-12) c = 0.0
    var sign = 0
    if (x < 0.0f) sign = 0x80000000
    packRoundedQuotient(sign, q, dq, r, c, 398 - k, rm)
  }

  // Zeros, infinities, or NaN
  @noinline
  private def toAnyFloat(x: Long): Float = toAnyDouble(x).toFloat

  // Requires a significand that can be rounded to double, the exact one, and the exponent
  private inline def positiveToFloat(m: Double, inline exact: Long, e: Int): Float = {
    val z = m * dp(e - 398 & 127) // has the relative error that is less than 2^-51
    var f = (z * 0.9999999999999991).toFloat
    if (f != (z * 1.0000000000000009).toFloat) f = roundToFloat(exact, e) // is too close to a tie
    f
  }

  @noinline
  private def roundToFloat(m: Long, e: Int): Float = {
    val d = m.toDouble
    val pow10 = dp(e - 398 & 127)
    val p = d * pow10
    // The exact product is a sum of `p` and `r` with the relative error that is less than 2^-100, while the minimal non-zero
    // relative distance to a half between floats is 2^-82.7 for all values
    val r = pow10ProductError(d, pow10, dph(e - 398 & 127), p) + (d * dp((e - 398 & 127) + 128) + (m - d.toLong).toInt * pow10)
    val z = p + r
    val rest = p - z + r // is exact
    var bits = java.lang.Double.doubleToRawLongBits(z)
    if (Math.abs(rest) > z * 2.5E-29) bits = bits + (java.lang.Double.doubleToRawLongBits(rest) >> 63) | 1L // is rounded to odd
    java.lang.Double.longBitsToDouble(bits).toFloat
  }

  // Exceptions are thrown without stack traces, use the `-Dscala.control.noTraceSuppression=true` JVM option to get them

  @noinline
  private def overflowOrUnderflowError(): Nothing = throw new ArithmeticException("overflow or underflow") with NoStackTrace

  // The ordinals of rounding modes are used instead of `RoundingMode` constants because access to them requires a check of the class
  // initialization. The explicit check of null is required because its dereferencing is an undefined behavior in Scala.js
  @noinline
  private def nullRoundingModeError(): Nothing = throw new NullPointerException("roundingMode") with NoStackTrace

  @noinline
  private def roundingError(): Nothing = throw new ArithmeticException("rounding necessary") with NoStackTrace

  @noinline
  private def illegalRangeError(): Nothing = throw new IllegalArgumentException("`min` is greater than `max`") with NoStackTrace

  @noinline
  private def numberFormatError(): Nothing = throw new NumberFormatException("illegal number") with NoStackTrace

  @noinline
  private def nonFiniteNumberError(): Nothing = throw new IllegalArgumentException("non-finite number") with NoStackTrace

  /**
    * Powers of 10 modulo 2^64 starting from 10^20. Is precalculated by:
    * {{{
    * val pow10s: Array[Long] = Array.iterate(1L, 34)(_ * 10L)
    * }}}
    */
  private val pow10s: Array[Long] = Array(
    1L, 10L, 100L, 1000L, 10000L, 100000L, 1000000L, 10000000L, 100000000L, 1000000000L, 10000000000L, 100000000000L,
    1000000000000L, 10000000000000L, 100000000000000L, 1000000000000000L, 10000000000000000L, 100000000000000000L,
    1000000000000000000L, -8446744073709551616L, 7766279631452241920L, 3875820019684212736L, 1864712049423024128L,
    200376420520689664L, 2003764205206896640L, 1590897978359414784L, -2537764290115403776L, -6930898827444486144L,
    4477988020393345024L, 7886392056514347008L, 5076944270305263616L, -4570789518076018688L, -8814407033341083648L,
    4089650035136921600L
  )

  /*
    * val widePow10s: Array[Long] = Array.tabulate(72) { i =>
    *   val n = 19 * ((i >> 1) - 18)
    *   val pow10 = BigInteger.TEN.pow(Math.abs(n))
    *   val e = (n * 108853 >> 15) - 127
    *   val x =
    *     if (n < 0) BigInteger.ONE.shiftLeft(-e).divide(pow10)
    *     else if (e < 0) pow10.shiftLeft(-e)
    *     else pow10.shiftRight(e)
    *   x.shiftRight((~i & 1) << 6).longValue
    * }
    */
  private val widePow10s: Array[Long] = Array(
    0xEEF453D6923BD65AL, 0x113FAA2906A13B3FL, 0x818995CE7AA0E1B2L, 0x7343EFEBD1940993L, 0x8C71DCD9BA0B4925L, 0x9FF0C08B7F1D0B14L,
    0x9845418C345644D6L, 0x830A13896B78AAA9L, 0xA5178FFF668AE0B6L, 0x626E974DBE39A872L, 0xB2FE3F0B8599EF07L, 0x861FA7E6DCB4AA15L,
    0xC21094364DFB5636L, 0x985915FC12F542E4L, 0xD267CAA862A12D66L, 0xD072DF63C324FD7BL, 0xE41F3D6A7377EECAL, 0x20CABA5F1D9E4A93L,
    0xF7549530E188C128L, 0xD12BEE59E68EF47CL, 0x8613FD0145877585L, 0xBD06742CE95F5F36L, 0x915E2486EF32CD60L, 0x0ACE1474DC1D122EL,
    0x9D9BA7832936EDC0L, 0xD54B944B84AA4C0DL, 0xAAE103B5FCD2A881L, 0xD652BDC29F26A119L, 0xB94470938FA89BCEL, 0xF808E40E8D5B3E69L,
    0xC8DE047564D20A8BL, 0xF245825A5A445275L, 0xD9C7DCED53C72255L, 0x96E7BD358C904A21L, 0xEC1E4A7DB69561A5L, 0x2B31E9E3D06C32E5L,
    0x8000000000000000L, 0x0000000000000000L, 0x8AC7230489E80000L, 0x0000000000000000L, 0x96769950B50D88F4L, 0x1314448000000000L,
    0xA321F2D7226895C7L, 0xAFF72D52192B6A0DL, 0xB0DE65388CC8ADA8L, 0x3B25A55F43294BCBL, 0xBFC2EF456AE276E8L, 0x9E3FEDD8C321A67EL,
    0xCFE87F7CEF46FF16L, 0xE612641865679A63L, 0xE16A1DC9D8545E94L, 0xF4296DD6FEF3D67AL, 0xF46518C2EF5B8CD1L, 0x7EB258665FC25D69L,
    0x847C9B5D7C2E09B7L, 0x69956135FEBADA11L, 0x8FA475791A569D10L, 0xF96E017D694487BCL, 0x9BBCC7A142B17CCBL, 0x88A66076400BB691L,
    0xA8D9D1535CE3B396L, 0x7F1839A741A14D0DL, 0xB7118682DBB66A77L, 0x3FBC8C33221DC2A1L, 0xC67BB4597CE2CE48L, 0xB143C6053EDCD0D5L,
    0xD732290FBACAF133L, 0xA97C177947AD4095L, 0xE950DF20247C83FDL, 0x47C6B82EF32A2069L, 0xFCF62C1DEE382C42L, 0x46729E03DD9ED7B5L
  )

  /**
    * floor(2^(62 + bitLength(10^i)) / 10^i), values are in the range from 2^62 to 2^63 except 0 for the last one that is
    * for rounding of any significand to zero. Is precalculated by:
    * {{{
    * val reciprocals: Array[Long] = Array.tabulate(18) { i =>
    *   val pow10 = BigInteger.TEN.pow(i)
    *   var reciprocal = 0L
    *   if (i != 0 && i != 17) reciprocal = BigInteger.ONE.shiftLeft(pow10.bitLength + 62).divide(pow10).longValue
    *   reciprocal // the first one isn't used
    * }
    * }}}
    */
  private val reciprocals: Array[Long] = Array(
    0L, 7378697629483820646L, 5902958103587056517L, 4722366482869645213L, 7555786372591432341L, 6044629098073145873L,
    4835703278458516698L, 7737125245533626718L, 6189700196426901374L, 4951760157141521099L, 7922816251426433759L,
    6338253001141147007L, 5070602400912917605L, 8112963841460668169L, 6490371073168534535L, 5192296858534827628L,
    8307674973655724205L, 0L
  )

  // The same as `reciprocals`, but for powers of 10 from 10^19 to 10^1023. Is initialized on the first use only
  private object BigReciprocals {
    /**
      * Values of the lazily initialized table. Is precalculated by:
      * {{{
      * val values: Array[Long] = {
      *   var pow10 = BigInteger.TEN.pow(18)
      *   Array.fill(1005) {
      *     pow10 = pow10.multiply(BigInteger.TEN)
      *     BigInteger.ONE.shiftLeft(pow10.bitLength + 62).divide(pow10).longValue
      *   }
      * }
      * }}}
      */
    val values: Array[Long] = Array(
      8507059173023461586L, 6805647338418769269L, 5444517870735015415L, 8711228593176024664L, 6968982874540819731L,
      5575186299632655785L, 8920298079412249256L, 7136238463529799405L, 5708990770823839524L, 9134385233318143238L,
      7307508186654514591L, 5846006549323611672L, 4676805239458889338L, 7482888383134222941L, 5986310706507378352L,
      4789048565205902682L, 7662477704329444291L, 6129982163463555433L, 4903985730770844346L, 7846377169233350954L,
      6277101735386680763L, 5021681388309344611L, 8034690221294951377L, 6427752177035961102L, 5142201741628768881L,
      8227522786606030210L, 6582018229284824168L, 5265614583427859334L, 8424983333484574935L, 6739986666787659948L,
      5391989333430127958L, 8627182933488204734L, 6901746346790563787L, 5521397077432451029L, 8834235323891921647L,
      7067388259113537318L, 5653910607290829854L, 9046256971665327767L, 7237005577332262213L, 5789604461865809771L,
      4631683569492647816L, 7410693711188236507L, 5928554968950589205L, 4742843975160471364L, 7588550360256754183L,
      6070840288205403346L, 4856672230564322677L, 7770675568902916283L, 6216540455122333026L, 4973232364097866421L,
      7957171782556586274L, 6365737426045269019L, 5092589940836215215L, 8148143905337944345L, 6518515124270355476L,
      5214812099416284380L, 8343699359066055009L, 6674959487252844007L, 5339967589802275205L, 8543948143683640329L,
      6835158514946912263L, 5468126811957529810L, 8749002899132047697L, 6999202319305638157L, 5599361855444510526L,
      8958978968711216842L, 7167183174968973473L, 5733746539975178779L, 9173994463960286046L, 7339195571168228837L,
      5871356456934583069L, 4697085165547666455L, 7515336264876266329L, 6012269011901013063L, 4809815209520810450L,
      7695704335233296721L, 6156563468186637376L, 4925250774549309901L, 7880401239278895842L, 6304320991423116673L,
      5043456793138493339L, 8069530869021589342L, 6455624695217271474L, 5164499756173817179L, 8263199609878107486L,
      6610559687902485989L, 5288447750321988791L, 8461516400515182066L, 6769213120412145653L, 5415370496329716522L,
      8664592794127546436L, 6931674235302037148L, 5545339388241629719L, 8872543021186607550L, 7098034416949286040L,
      5678427533559428832L, 9085484053695086131L, 7268387242956068905L, 5814709794364855124L, 4651767835491884099L,
      7442828536787014559L, 5954262829429611647L, 4763410263543689317L, 7621456421669902908L, 6097165137335922326L,
      4877732109868737861L, 7804371375789980578L, 6243497100631984462L, 4994797680505587570L, 7991676288808940112L,
      6393341031047152089L, 5114672824837721671L, 8183476519740354675L, 6546781215792283740L, 5237424972633826992L,
      8379879956214123187L, 6703903964971298549L, 5363123171977038839L, 8580997075163262143L, 6864797660130609714L,
      5491838128104487771L, 8786941004967180435L, 7029552803973744348L, 5623642243178995478L, 8997827589086392765L,
      7198262071269114212L, 5758609657015291369L, 9213775451224466191L, 7371020360979572953L, 5896816288783658362L,
      4717453031026926690L, 7547924849643082704L, 6038339879714466163L, 4830671903771572930L, 7729075046034516689L,
      6183260036827613351L, 4946608029462090681L, 7914572847139345089L, 6331658277711476071L, 5065326622169180857L,
      8104522595470689372L, 6483618076376551497L, 5186894461101241198L, 8299031137761985917L, 6639224910209588733L,
      5311379928167670986L, 8498207885068273579L, 6798566308054618863L, 5438853046443695090L, 8702164874309912144L,
      6961731899447929715L, 5569385519558343772L, 8911016831293350036L, 7128813465034680029L, 5703050772027744023L,
      9124881235244390437L, 7299904988195512349L, 5839923990556409879L, 4671939192445127903L, 7475102707912204646L,
      5980082166329763716L, 4784065733063810973L, 7654505172902097557L, 6123604138321678046L, 4898883310657342436L,
      7838213297051747899L, 6270570637641398319L, 5016456510113118655L, 8026330416180989848L, 6421064332944791878L,
      5136851466355833503L, 8218962346169333605L, 6575169876935466884L, 5260135901548373507L, 8416217442477397611L,
      6732973953981918089L, 5386379163185534471L, 8618206661096855154L, 6894565328877484123L, 5515652263101987298L,
      8825043620963179677L, 7060034896770543742L, 5648027917416434993L, 9036844667866295990L, 7229475734293036792L,
      5783580587434429433L, 4626864469947543547L, 7402983151916069675L, 5922386521532855740L, 4737909217226284592L,
      7580654747562055347L, 6064523798049644277L, 4851619038439715422L, 7762590461503544675L, 6210072369202835740L,
      4968057895362268592L, 7948892632579629747L, 6359114106063703798L, 5087291284850963038L, 8139666055761540861L,
      6511732844609232689L, 5209386275687386151L, 8335018041099817842L, 6668014432879854274L, 5334411546303883419L,
      8535058474086213470L, 6828046779268970776L, 5462437423415176621L, 8739899877464282594L, 6991919901971426075L,
      5593535921577140860L, 8949657474523425376L, 7159725979618740301L, 5727780783694992240L, 9164449253911987585L,
      7331559403129590068L, 5865247522503672054L, 4692198018002937643L, 7507516828804700229L, 6006013463043760183L,
      4804810770435008147L, 7687697232696013035L, 6150157786156810428L, 4920126228925448342L, 7872201966280717348L,
      6297761573024573878L, 5038209258419659102L, 8061134813471454564L, 6448907850777163651L, 5159126280621730921L,
      8254602048994769474L, 6603681639195815579L, 5282945311356652463L, 8452712498170643941L, 6762169998536515153L,
      5409735998829212122L, 8655577598126739396L, 6924462078501391516L, 5539569662801113213L, 8863311460481781141L,
      7090649168385424913L, 5672519334708339930L, 9076030935533343889L, 7260824748426675111L, 5808659798741340089L,
      4646927838993072071L, 7435084542388915313L, 5948067633911132251L, 4758454107128905800L, 7613526571406249281L,
      6090821257124999425L, 4872657005699999540L, 7796251209119999264L, 6237000967295999411L, 4989600773836799529L,
      7983361238138879246L, 6386688990511103397L, 5109351192408882717L, 8174961907854212348L, 6539969526283369878L,
      5231975621026695903L, 8371160993642713444L, 6696928794914170755L, 5357543035931336604L, 8572068857490138567L,
      6857655085992110854L, 5486124068793688683L, 8777798510069901893L, 7022238808055921514L, 5617791046444737211L,
      8988465674311579538L, 7190772539449263630L, 5752618031559410904L, 9204188850495057447L, 7363351080396045958L,
      5890680864316836766L, 4712544691453469413L, 7540071506325551061L, 6032057205060440848L, 4825645764048352679L,
      7721033222477364286L, 6176826577981891429L, 4941461262385513143L, 7906338019816821029L, 6325070415853456823L,
      5060056332682765458L, 8096090132292424734L, 6476872105833939787L, 5181497684667151829L, 8290396295467442927L,
      6632317036373954342L, 5305853629099163473L, 8489365806558661557L, 6791492645246929246L, 5433194116197543397L,
      8693110585916069435L, 6954488468732855548L, 5563590774986284438L, 8901745239978055101L, 7121396191982444081L,
      5697116953585955265L, 9115387125737528424L, 7292309700590022739L, 5833847760472018191L, 4667078208377614553L,
      7467325133404183285L, 5973860106723346628L, 4779088085378677302L, 7646540936605883684L, 6117232749284706947L,
      4893786199427765557L, 7830057919084424892L, 6264046335267539913L, 5011237068214031931L, 8017979309142451089L,
      6414383447313960871L, 5131506757851168697L, 8210410812561869915L, 6568328650049495932L, 5254662920039596746L,
      8407460672063354793L, 6725968537650683835L, 5380774830120547068L, 8609239728192875309L, 6887391782554300247L,
      5509913426043440197L, 8815861481669504316L, 7052689185335603453L, 5642151348268482762L, 9027442157229572420L,
      7221953725783657936L, 5777562980626926348L, 4622050384501541079L, 7395280615202465726L, 5916224492161972581L,
      4732979593729578064L, 7572767349967324903L, 6058213879973859923L, 4846571103979087938L, 7754513766366540701L,
      6203611013093232561L, 4962888810474586049L, 7940622096759337678L, 6352497677407470142L, 5081998141925976114L,
      8131197027081561782L, 6504957621665249426L, 5203966097332199540L, 8326345755731519265L, 6661076604585215412L,
      5328861283668172329L, 8526178053869075727L, 6820942443095260582L, 5456753954476208465L, 8730806327161933545L,
      6984645061729546836L, 5587716049383637469L, 8940345679013819950L, 7152276543211055960L, 5721821234568844768L,
      9154913975310151629L, 7323931180248121303L, 5859144944198497042L, 4687315955358797634L, 7499705528574076214L,
      5999764422859260971L, 4799811538287408777L, 7679698461259854043L, 6143758769007883235L, 4915007015206306588L,
      7864011224330090540L, 6291208979464072432L, 5032967183571257946L, 8052747493714012713L, 6442197994971210171L,
      5153758395976968136L, 8246013433563149019L, 6596810746850519215L, 5277448597480415372L, 8443917755968664595L,
      6755134204774931676L, 5404107363819945341L, 8646571782111912545L, 6917257425689530036L, 5533805940551624029L,
      8854089504882598446L, 7083271603906078757L, 5666617283124863006L, 9066587652999780809L, 7253270122399824647L,
      5802616097919859718L, 4642092878335887774L, 7427348605337420439L, 5941878884269936351L, 4753503107415949081L,
      7605604971865518529L, 6084483977492414823L, 4867587181993931859L, 7788139491190290974L, 6230511592952232779L,
      4984409274361786223L, 7975054838978857957L, 6380043871183086366L, 5104035096946469093L, 8166456155114350548L,
      6533164924091480439L, 5226531939273184351L, 8362451102837094962L, 6689960882269675969L, 5351968705815740775L,
      8563149929305185241L, 6850519943444148192L, 5480415954755318554L, 8768665527608509686L, 7014932422086807749L,
      5611945937669446199L, 8979113500271113919L, 7183290800216891135L, 5746632640173512908L, 9194612224277620653L,
      7355689779422096522L, 5884551823537677218L, 4707641458830141774L, 7532226334128226839L, 6025781067302581471L,
      4820624853842065177L, 7712999766147304283L, 6170399812917843426L, 4936319850334274741L, 7898111760534839586L,
      6318489408427871669L, 5054791526742297335L, 8087666442787675736L, 6470133154230140589L, 5176106523384112471L,
      8281770437414579954L, 6625416349931663963L, 5300333079945331170L, 8480532927912529872L, 6784426342330023898L,
      5427541073864019118L, 8684065718182430589L, 6947252574545944471L, 5557802059636755577L, 8892483295418808924L,
      7113986636335047139L, 5691189309068037711L, 9105902894508860338L, 7284722315607088270L, 5827777852485670616L,
      4662222281988536493L, 7459555651181658389L, 5967644520945326711L, 4774115616756261368L, 7638584986810018190L,
      6110867989448014552L, 4888694391558411641L, 7821911026493458626L, 6257528821194766901L, 5006023056955813521L,
      8009636891129301633L, 6407709512903441307L, 5126167610322753045L, 8201868176516404873L, 6561494541213123898L,
      5249195632970499118L, 8398713012752798590L, 6718970410202238872L, 5375176328161791097L, 8600282125058865756L,
      6880225700047092605L, 5504180560037674084L, 8806688896060278534L, 7045351116848222827L, 5636280893478578262L,
      9018049429565725219L, 7214439543652580175L, 5771551634922064140L, 4617241307937651312L, 7387586092700242099L,
      5910068874160193679L, 4728055099328154943L, 7564888158925047910L, 6051910527140038328L, 4841528421712030662L,
      7746445474739249059L, 6197156379791399247L, 4957725103833119398L, 7932360166132991037L, 6345888132906392829L,
      5076710506325114263L, 8122736810120182822L, 6498189448096146257L, 5198551558476917006L, 8317682493563067209L,
      6654145994850453767L, 5323316795880363014L, 8517306873408580822L, 6813845498726864658L, 5451076398981491726L,
      8721722238370386762L, 6977377790696309410L, 5581902232557047528L, 8931043572091276045L, 7144834857673020836L,
      5715867886138416668L, 9145388617821466670L, 7316310894257173336L, 5853048715405738668L, 4682438972324590935L,
      7491902355719345496L, 5993521884575476396L, 4794817507660381117L, 7671708012256609788L, 6137366409805287830L,
      4909893127844230264L, 7855829004550768422L, 6284663203640614738L, 5027730562912491790L, 8044368900659986865L,
      6435495120527989492L, 5148396096422391593L, 8237433754275826549L, 6589947003420661239L, 5271957602736528991L,
      8435132164378446387L, 6748105731502757109L, 5398484585202205687L, 8637575336323529100L, 6910060269058823280L,
      5528048215247058624L, 8844877144395293798L, 7075901715516235039L, 5660721372412988031L, 9057154195860780849L,
      7245723356688624679L, 5796578685350899743L, 4637262948280719795L, 7419620717249151672L, 5935696573799321337L,
      4748557259039457070L, 7597691614463131312L, 6078153291570505049L, 4862522633256404039L, 7780036213210246463L,
      6224028970568197171L, 4979223176454557736L, 7966757082327292379L, 6373405665861833903L, 5098724532689467122L,
      8157959252303147396L, 6526367401842517916L, 5221093921474014333L, 8353750274358422933L, 6683000219486738346L,
      5346400175589390677L, 8554240280943025084L, 6843392224754420067L, 5474713779803536053L, 8759542047685657686L,
      7007633638148526148L, 5606106910518820919L, 8969771056830113470L, 7175816845464090776L, 5740653476371272621L,
      9185045562194036193L, 7348036449755228955L, 5878429159804183164L, 4702743327843346531L, 7524389324549354450L,
      6019511459639483560L, 4815609167711586848L, 7704974668338538956L, 6163979734670831165L, 4931183787736664932L,
      7889894060378663891L, 6311915248302931113L, 5049532198642344890L, 8079251517827751825L, 6463401214262201460L,
      5170720971409761168L, 8273153554255617868L, 6618522843404494295L, 5294818274723595436L, 8471709239557752697L,
      6777367391646202158L, 5421893913316961726L, 8675030261307138762L, 6940024209045711010L, 5552019367236568808L,
      8883230987578510092L, 7106584790062808074L, 5685267832050246459L, 9096428531280394335L, 7277142825024315468L,
      5821714260019452374L, 4657371408015561899L, 7451794252824899039L, 5961435402259919231L, 4769148321807935385L,
      7630637314892696616L, 6104509851914157293L, 4883607881531325834L, 7813772610450121335L, 6251018088360097068L,
      5000814470688077654L, 8001303153100924247L, 6401042522480739397L, 5120834017984591518L, 8193334428775346429L,
      6554667543020277143L, 5243734034416221714L, 8389974455065954743L, 6711979564052763794L, 5369583651242211035L,
      8591333841987537657L, 6873067073590030125L, 5498453658872024100L, 8797525854195238560L, 7038020683356190848L,
      5630416546684952679L, 9008666474695924286L, 7206933179756739429L, 5765546543805391543L, 4612437235044313234L,
      7379899576070901175L, 5903919660856720940L, 4723135728685376752L, 7557017165896602803L, 6045613732717282242L,
      4836490986173825794L, 7738385577878121270L, 6190708462302497016L, 4952566769841997613L, 7924106831747196181L,
      6339285465397756945L, 5071428372318205556L, 8114285395709128889L, 6491428316567303111L, 5193142653253842489L,
      8309028245206147983L, 6647222596164918386L, 5317778076931934709L, 8508444923091095534L, 6806755938472876427L,
      5445404750778301142L, 8712647601245281827L, 6970118080996225462L, 5576094464796980369L, 8921751143675168591L,
      7137400914940134873L, 5709920731952107898L, 9135873171123372637L, 7308698536898698110L, 5846958829518958488L,
      4677567063615166790L, 7484107301784266864L, 5987285841427413491L, 4789828673141930793L, 7663725877027089269L,
      6130980701621671415L, 4904784561297337132L, 7847655298075739411L, 6278124238460591529L, 5022499390768473223L,
      8035999025229557157L, 6428799220183645726L, 5143039376146916581L, 8228863001835066529L, 6583090401468053223L,
      5266472321174442578L, 8426355713879108126L, 6741084571103286501L, 5392867656882629200L, 8628588251012206721L,
      6902870600809765377L, 5522296480647812301L, 8835674369036499682L, 7068539495229199746L, 5654831596183359796L,
      9047730553893375675L, 7238184443114700540L, 5790547554491760432L, 4632438043593408345L, 7411900869749453353L,
      5929520695799562682L, 4743616556639650145L, 7589786490623440233L, 6071829192498752186L, 4857463353999001749L,
      7771941366398402799L, 6217553093118722239L, 4974042474494977791L, 7958467959191964466L, 6366774367353571573L,
      5093419493882857258L, 8149471190212571613L, 6519576952170057290L, 5215661561736045832L, 8345058498777673332L,
      6676046799022138665L, 5340837439217710932L, 8545339902748337492L, 6836271922198669993L, 5469017537758935994L,
      8750428060414297591L, 7000342448331438073L, 5600273958665150458L, 8960438333864240734L, 7168350667091392587L,
      5734680533673114069L, 9175488853876982511L, 7340391083101586009L, 5872312866481268807L, 4697850293185015046L,
      7516560469096024073L, 6013248375276819258L, 4810598700221455407L, 7696957920354328651L, 6157566336283462921L,
      4926053069026770336L, 7881684910442832539L, 6305347928354266031L, 5044278342683412825L, 8070845348293460520L,
      6456676278634768416L, 5165341022907814732L, 8264545636652503572L, 6611636509322002857L, 5289309207457602286L,
      8462894731932163658L, 6770315785545730926L, 5416252628436584741L, 8666004205498535586L, 6932803364398828468L,
      5546242691519062775L, 8873988306430500440L, 7099190645144400352L, 5679352516115520281L, 9086964025784832450L,
      7269571220627865960L, 5815656976502292768L, 4652525581201834214L, 7444040929922934743L, 5955232743938347794L,
      4764186195150678235L, 7622697912241085177L, 6098158329792868141L, 4878526663834294513L, 7805642662134871221L,
      6244514129707896977L, 4995611303766317581L, 7992978086026108130L, 6394382468820886504L, 5115505975056709203L,
      8184809560090734726L, 6547847648072587780L, 5238278118458070224L, 8381244989532912359L, 6704995991626329887L,
      5363996793301063910L, 8582394869281702256L, 6865915895425361804L, 5492732716340289443L, 8788372346144463110L,
      7030697876915570488L, 5624558301532456390L, 8999293282451930224L, 7199434625961544179L, 5759547700769235343L,
      9215276321230776550L, 7372221056984621240L, 5897776845587696992L, 4718221476470157593L, 7549154362352252150L,
      6039323489881801720L, 4831458791905441376L, 7730334067048706201L, 6184267253638964961L, 4947413802911171969L,
      7915862084657875150L, 6332689667726300120L, 5066151734181040096L, 8105842774689664154L, 6484674219751731323L,
      5187739375801385058L, 8300383001282216093L, 6640306401025772875L, 5312245120820618300L, 8499592193312989280L,
      6799673754650391424L, 5439739003720313139L, 8703582405952501022L, 6962865924762000818L, 5570292739809600654L,
      8912468383695361047L, 7129974706956288837L, 5703979765565031070L, 9126367624904049712L, 7301094099923239769L,
      5840875279938591815L, 4672700223950873452L, 7476320358321397524L, 5981056286657118019L, 4784845029325694415L,
      7655752046921111065L, 6124601637536888852L, 4899681310029511081L, 7839490096047217730L, 6271592076837774184L,
      5017273661470219347L, 8027637858352350956L, 6422110286681880764L, 5137688229345504611L, 8220301166952807379L,
      6576240933562245903L, 5260992746849796722L, 8417588394959674756L, 6734070715967739804L, 5387256572774191843L,
      8619610516438706950L, 6895688413150965560L, 5516550730520772448L, 8826481168833235917L, 7061184935066588733L,
      5648947948053270986L, 9038316716885233579L, 7230653373508186863L, 5784522698806549490L, 4627618159045239592L,
      7404189054472383348L, 5923351243577906678L, 4738680994862325342L, 7581889591779720548L, 6065511673423776438L,
      4852409338739021150L, 7763854941982433841L, 6211083953585947073L, 4968867162868757658L, 7950187460590012253L,
      6360149968472009803L, 5088119974777607842L, 8140991959644172547L, 6512793567715338038L, 5210234854172270430L,
      8336375766675632689L, 6669100613340506151L, 5335280490672404920L, 8536448785075847873L, 6829159028060678298L,
      5463327222448542639L, 8741323555917668222L, 6993058844734134578L, 5594447075787307662L, 8951115321259692259L,
      7160892257007753807L, 5728713805606203046L, 9165942088969924874L, 7332753671175939899L, 5866202936940751919L,
      4692962349552601535L, 7508739759284162456L, 6006991807427329965L, 4805593445941863972L, 7688949513506982355L,
      6151159610805585884L, 4920927688644468707L, 7873484301831149932L, 6298787441464919945L, 5039029953171935956L,
      8062447925075097530L, 6449958340060078024L, 5159966672048062419L, 8255946675276899871L, 6604757340221519897L,
      5283805872177215917L, 8454089395483545468L, 6763271516386836374L, 5410617213109469099L, 8656987540975150559L,
      6925590032780120447L, 5540472026224096358L, 8864755241958554173L, 7091804193566843338L, 5673443354853474670L,
      9077509367765559473L, 7262007494212447578L, 5809605995369958062L, 4647684796295966450L, 7436295674073546320L,
      5949036539258837056L, 4759229231407069645L, 7614766770251311432L, 6091813416201049145L, 4873450732960839316L,
      7797521172737342906L, 6238016938189874325L, 4990413550551899460L, 7984661680883039136L, 6387729344706431309L,
      5110183475765145047L, 8176293561224232075L, 6541034848979385660L, 5232827879183508528L, 8372524606693613645L,
      6698019685354890916L, 5358415748283912733L, 8573465197254260372L, 6858772157803408298L, 5487017726242726638L,
      8779228361988362621L, 7023382689590690097L, 5618706151672552077L, 8989929842676083324L, 7191943874140866659L,
      5753555099312693327L, 9205688158900309324L, 7364550527120247459L, 5891640421696197967L, 4713312337356958374L,
      7541299739771133398L, 6033039791816906718L, 4826431833453525375L, 7722290933525640600L, 6177832746820512480L,
      4942266197456409984L, 7907625915930255974L, 6326100732744204779L, 5060880586195363823L, 8097408937912582118L,
      6477927150330065694L, 5182341720264052555L, 8291746752422484088L, 6633397401937987271L, 5306717921550389816L,
      8490748674480623706L, 6792598939584498965L, 5434079151667599172L, 8694526642668158675L, 6955621314134526940L,
      5564497051307621552L, 8903195282092194484L, 7122556225673755587L, 5698044980539004469L, 9116871968862407151L,
      7293497575089925721L, 5834798060071940577L, 4667838448057552461L, 7468541516892083938L, 5974833213513667150L,
      4779866570810933720L, 7647786513297493953L, 6118229210637995162L, 4894583368510396130L, 7831333389616633808L,
      6265066711693307046L, 5012053369354645637L, 8019285390967433019L, 6415428312773946415L, 5132342650219157132L,
      8211748240350651412L, 6569398592280521129L, 5255518873824416903L, 8408830198119067045L, 6727064158495253636L,
      5381651326796202909L, 8610642122873924655L, 6888513698299139724L, 5510810958639311779L, 8817297533822898846L,
      7053838027058319077L, 5643070421646655261L, 9028912674634648419L, 7223130139707718735L, 5778504111766174988L,
      4622803289412939990L, 7396485263060703984L, 5917188210448563187L, 4733750568358850550L, 7574000909374160880L,
      6059200727499328704L, 4847360581999462963L, 7755776931199140741L, 6204621544959312593L, 4963697235967450074L,
      7941915577547920119L, 6353532462038336095L, 5082825969630668876L, 8132521551409070202L, 6506017241127256161L,
      5204813792901804929L, 8327702068642887887L, 6662161654914310309L, 5329729323931448247L, 8527566918290317196L,
      6822053534632253757L, 5457642827705803005L, 8732228524329284809L, 6985782819463427847L, 5588626255570742277L,
      8941802008913187644L, 7153441607130550115L, 5722753285704440092L, 9156405257127104148L, 7325124205701683318L
    )
  }

  /**
    * For the number of leading zeros of `m` that is less than 2^54: (digitCounts(nlz) + m) >>> 58 is the number of
    * digits. Is precalculated by:
    * {{{
    * val digitCounts: Array[Long] = Array.tabulate(65) { nlz =>
    *   if (nlz < 10) 0L // isn't used
    *   else if (nlz == 64) 1L << 58 // zero has 1 digit
    *   else {
    *     val min = 1L << (63 - nlz)
    *     val n = pow10s.indexWhere(_ >= min)
    *     ((n + 1L) << 58) - pow10s(n)
    *   }
    * }
    * }}}
    */
  private val digitCounts: Array[Long] = Array(
    0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 4889916394579099648L, 4889916394579099648L, 4889916394579099648L,
    4889916394579099648L, 4610686018427387904L, 4610686018427387904L, 4610686018427387904L, 4323355642275676160L,
    4323355642275676160L, 4323355642275676160L, 4035215266123964416L, 4035215266123964416L, 4035215266123964416L,
    4035215266123964416L, 3746993889972252672L, 3746993889972252672L, 3746993889972252672L, 3458764413820540928L,
    3458764413820540928L, 3458764413820540928L, 3170534127668829184L, 3170534127668829184L, 3170534127668829184L,
    3170534127668829184L, 2882303760517117440L, 2882303760517117440L, 2882303760517117440L, 2594073385265405696L,
    2594073385265405696L, 2594073385265405696L, 2305843009203693952L, 2305843009203693952L, 2305843009203693952L,
    2305843009203693952L, 2017612633060982208L, 2017612633060982208L, 2017612633060982208L, 1729382256910170464L,
    1729382256910170464L, 1729382256910170464L, 1441151880758548720L, 1441151880758548720L, 1441151880758548720L,
    1441151880758548720L, 1152921504606845976L, 1152921504606845976L, 1152921504606845976L, 864691128455135132L,
    864691128455135132L, 864691128455135132L, 576460752303423478L, 576460752303423478L, 576460752303423478L,
    288230376151711743L, 288230376151711744L
  )

  /**
    * For products in the range from 2^(124 - s) to 2^(126 - s), that contains one power of 10 at most, and for `hi` that
    * is the high 64 bits of the product shifted left by `s`: (extraDigitCounts(s) + (hi >>> 4)) >>> 58 is the number of
    * digits over 16. Products that are less than a power of 10 by 2^-56 of it can get an extra digit, but are rounded to
    * it anyway. Is precalculated by:
    * {{{
    * val extraDigitCounts: Array[Long] = Array.tabulate(73) { s =>
    *   if (s < 18) 0L // isn't used
    *   else {
    *     val min = BigInteger.ONE.shiftLeft(124 - s)
    *     val n = Iterator.from(0).find(i => BigInteger.TEN.pow(i).compareTo(min) >= 0).get
    *     ((n - 15L) << 58) - BigInteger.TEN.pow(n).shiftLeft(s).shiftRight(68).min(BigInteger.ONE.shiftLeft(58)).longValue
    *   }
    * }
    * }}}
    */
  private val extraDigitCounts: Array[Long] = Array(
    0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 4811098552609087125L, 4722280710639074602L,
    4611686018427387904L, 4611686018427387904L, 4469577471275367867L, 4327468924123347830L, 4323455642275676160L,
    4209768804554060131L, 4096081966832444101L, 4035225266123964416L, 3944275795946671593L, 3853326325769378769L,
    3746994889972252672L, 3674235313830418413L, 3601475737688584154L, 3458764513820540928L, 3458764513820540928L,
    3342349191993606114L, 3225933870166671300L, 3170534137668829184L, 3077401880207281333L, 2984269622745733481L,
    2882303761517117440L, 2807797955547879159L, 2733292149578640878L, 2594073385365405696L, 2594073385365405696L,
    2474864095814624446L, 2355654806263843196L, 2305843009213693952L, 2210475577573068952L, 2115108145932443952L,
    2017612633061982208L, 1941318687749482208L, 1865024742436982208L, 1729382256910270464L, 1729382256910270464L,
    1607311944410270464L, 1485241631910270464L, 1441151880758558720L, 1343495630758558720L, 1245839380758558720L,
    1152921504606846976L, 1074796504606846976L, 996671504606846976L, 864691128455135232L, 864691128455135232L,
    739691128455135232L, 614691128455135232L, 576460752303423488L, 476460752303423488L, 376460752303423488L,
    288230376151711744L, 208230376151711744L, 128230376151711744L
  )

  /**
    * Powers of 10 from 10^0 to 10^63 and from 10^-64 to 10^-1, then differences between exact and stored values in the
    * same order, and 2^32 at the end. So 10^n for any `n` from that range is the sum of `dp(n & 127)` and
    * `dp((n & 127) + 128)`, the relative error is less than 2^-102. 2^32 is used for conversion of high 32 bits instead
    * of the constant, otherwise JavaScriptCore speculates on 52-bit integers and falls back to the unoptimized code after
    * their overflows. Is precalculated by:
    * {{{
    * def pow10Error(n: Int): Double = {
    *   val bits = java.lang.Double.doubleToRawLongBits(s"1e$n".toDouble)
    *   val m = BigInteger.valueOf(bits & 0xFFFFFFFFFFFFFL | 0x10000000000000L)
    *   val s = (bits >>> 52).toInt - 1075
    *   val pow10 = BigInteger.TEN.pow(Math.abs(n))
    *   if (n < 0) {
    *     BigInteger.ONE.shiftLeft(-s).subtract(m.multiply(pow10)).doubleValue / pow10.doubleValue *
    *       java.lang.Double.longBitsToDouble(s + 1023L << 52)
    *   } else if (s < 0) 0.0
    *   else pow10.subtract(m.shiftLeft(s)).doubleValue
    * }
    *
    * val dp: Array[Double] = Array.tabulate(257) { i =>
    *   val n = (i & 127) - ((i & 64) << 1)
    *   if (i == 256) 4294967296.0
    *   else if (i > 127) pow10Error(n)
    *   else s"1e$n".toDouble
    * }
    * }}}
    */
  private val dp: Array[Double] = Array(
    1.0, 10.0, 100.0, 1000.0, 10000.0, 100000.0, 1000000.0, 1.0E7, 1.0E8, 1.0E9, 1.0E10, 1.0E11, 1.0E12, 1.0E13, 1.0E14,
    1.0E15, 1.0E16, 1.0E17, 1.0E18, 1.0E19, 1.0E20, 1.0E21, 1.0E22, 1.0E23, 1.0E24, 1.0E25, 1.0E26, 1.0E27, 1.0E28,
    1.0E29, 1.0E30, 1.0E31, 1.0E32, 1.0E33, 1.0E34, 1.0E35, 1.0E36, 1.0E37, 1.0E38, 1.0E39, 1.0E40, 1.0E41, 1.0E42,
    1.0E43, 1.0E44, 1.0E45, 1.0E46, 1.0E47, 1.0E48, 1.0E49, 1.0E50, 1.0E51, 1.0E52, 1.0E53, 1.0E54, 1.0E55, 1.0E56,
    1.0E57, 1.0E58, 1.0E59, 1.0E60, 1.0E61, 1.0E62, 1.0E63, 1.0E-64, 1.0E-63, 1.0E-62, 1.0E-61, 1.0E-60, 1.0E-59,
    1.0E-58, 1.0E-57, 1.0E-56, 1.0E-55, 1.0E-54, 1.0E-53, 1.0E-52, 1.0E-51, 1.0E-50, 1.0E-49, 1.0E-48, 1.0E-47, 1.0E-46,
    1.0E-45, 1.0E-44, 1.0E-43, 1.0E-42, 1.0E-41, 1.0E-40, 1.0E-39, 1.0E-38, 1.0E-37, 1.0E-36, 1.0E-35, 1.0E-34, 1.0E-33,
    1.0E-32, 1.0E-31, 1.0E-30, 1.0E-29, 1.0E-28, 1.0E-27, 1.0E-26, 1.0E-25, 1.0E-24, 1.0E-23, 1.0E-22, 1.0E-21, 1.0E-20,
    1.0E-19, 1.0E-18, 1.0E-17, 1.0E-16, 1.0E-15, 1.0E-14, 1.0E-13, 1.0E-12, 1.0E-11, 1.0E-10, 1.0E-9, 1.0E-8, 1.0E-7,
    1.0E-6, 1.0E-5, 1.0E-4, 0.001, 0.01, 0.1, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0,
    0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 8388608.0, 1.6777216E7, -9.05969664E8, -4.764729344E9, -1.3287555072E10,
    4.16880263168E11, 8.566849142784E12, -1.9884624838656E13, 3.64103705034752E14, -5.366162204393472E15,
    5.442476901295718E16, 5.4424769012957184E17, 3.1366338920820244E18, -4.242063737401796E19, 4.6123734179787886E20,
    2.251190176543966E21, 6.029083362839682E22, -3.037860284270037E23, -6.200086450407783E23, -4.488571267807592E25,
    -1.393721169594141E26, -8.821361405306423E27, 7.024271097546445E28, 6.860180964052979E28, -4.38458430450762E30,
    -4.38458430450762E31, 5.3509723052451824E32, -7.629769841091887E33, 6.779051325638372E33, 6.779051325638372E34,
    6.779051325638373E35, -7.829154040459625E37, -1.0235067020408552E38, -9.190283508143379E39, -4.834669211555366E40,
    5.618805100255864E41, 2.831211950439536E42, 5.061286470292598E43, 5.061286470292598E44, -3.5021996859431613E45,
    -5.785795994272697E46, 3.469426116645307E-81, -6.6510839088559944E-80, -3.9522812353889814E-79,
    -3.9522812353889814E-78, 2.9566536086865747E-77, -2.5704942665738702E-76, -2.57049426657387E-75,
    4.504255013759499E-74, -3.9854441226405437E-73, 5.423954167728123E-73, -3.079876214757872E-71,
    -3.0798762147578723E-70, -7.616223705782344E-70, -7.616223705782343E-69, -7.616223705782342E-68,
    6.360053438741615E-66, 2.5618263404376953E-65, 2.5618263404376953E-64, -2.2999043453913218E-63,
    1.5894802032718922E-62, 4.700987842202462E-61, -7.74504271351982E-60, -3.7623129356886902E-59,
    -5.761291134237854E-59, 7.070712060011984E-57, 7.070712060011986E-56, 3.808059826012723E-55, -6.632427322784917E-54,
    5.896157255772251E-53, -7.857545194582381E-53, 7.23253961081835E-51, -5.596730997624191E-50, -5.59673099762419E-49,
    -8.333642060758599E-48, -8.333642060758599E-47, 5.679342582489572E-46, 2.876745653839938E-45,
    -3.849486974919184E-44, -3.849486974919184E-43, -3.849486974919184E-42, 7.629950044829718E-41,
    3.956530198510069E-40, -4.859677432657087E-39, 9.246254777210363E-38, 5.484672854579043E-37, 2.475407316473987E-36,
    -7.154242405462193E-35, -7.154242405462192E-34, 2.0902213275965398E-33, -7.770539987666108E-32,
    1.1806906454401013E-32, -3.037374556340037E-30, 2.0113352370744385E-29, 6.050303071806019E-28,
    -3.643219731549774E-27, -6.228159145777985E-26, -2.092256083012847E-25, 4.525188817411374E-24,
    4.525188817411374E-23, -8.180305391403131E-22, -4.79217360238593E-21, -2.0816681711721686E-20,
    -2.0816681711721684E-19, -5.551115123125783E-18, 4.294967296E9
  )

  /**
    * High parts of powers of 10 from 10^-64 to 10^63 with the same indexes as in `dp` for multiplication by the algorithm of
    * Dekker, their differences with powers of 10 and products with other high and low parts are exact. Is precalculated by:
    * {{{
    * val dph: Array[Double] = Array.tabulate(128) { i =>
    *   val x = s"1e${(i & 127) - ((i & 64) << 1)}".toDouble
    *   val c = x * 134217729.0
    *   c - (c - x)
    * }
    * }}}
    */
  private val dph: Array[Double] = Array(
    1.0, 10.0, 100.0, 1000.0, 10000.0, 100000.0, 1000000.0, 1.0E7, 1.0E8, 1.0E9, 1.0E10, 1.0E11, 9.99999995904E11,
    1.0000000090112E13, 1.00000000376832E14, 1.00000000376832E15, 1.0000000004128768E16, 1.000000005781586E17,
    1.0000000014866186E18, 9.999999980506448E18, 9.999999980506448E19, 1.0000000024486913E21, 1.0000000059671285E22,
    1.000000000337629E23, 9.999999958340293E23, 1.0000000138484279E25, 1.0000000023192128E26, 1.0000000069308988E27,
    1.00000000324155E28, 9.999999914356338E28, 9.999999961580003E29, 9.999999999358935E30, 1.0000000090028371E32,
    9.999999944957273E32, 9.999999944957273E33, 9.999999914008772E34, 1.0000000013043975E36, 9.999999933815813E36,
    9.999999933815813E37, 1.0000000085933885E39, 9.999999964239427E39, 1.0000000029143138E41, 1.0000000081066106E42,
    1.0000000039527731E43, 9.999999939835632E43, 9.999999993004752E44, 1.0000000078075343E46, 9.999999873905923E46,
    9.99999998279628E47, 9.99999998279628E48, 1.0000000087331024E50, 1.000000003157916E51, 1.0000000076180651E52,
    1.0000000111861843E53, 9.999999997682028E53, 9.999999952010102E54, 9.99999991547256E55, 9.99999991547256E56,
    9.999999962240613E57, 1.0000000037069497E59, 1.0000000096932604E60, 1.0000000049042118E61, 1.0000000049042118E62,
    1.0000000018392208E63, 1.0000000086151292E-64, 1.0000000040872896E-63, 1.0000000077095613E-62,
    1.0000000077095613E-61, 9.999999938000382E-61, 9.99999990090832E-60, 1.0000000078950216E-58, 1.0000000031472377E-57,
    9.999999955507835E-57, 1.0000000016279468E-55, 9.999999919044855E-55, 1.0000000035726391E-53, 9.999999973496238E-53,
    1.000000002328036E-51, 9.999999943625765E-51, 1.000000003921128E-49, 9.999999937253397E-49, 1.0000000059602856E-47,
    1.00000001248559E-46, 1.0000000072653465E-45, 9.999999989129568E-45, 1.0000000022539127E-43, 9.999999915628538E-43,
    9.999999915628538E-42, 1.0000000018262703E-40, 9.999999963524482E-40, 1.0000000051105636E-38, 9.99999991097579E-38,
    9.99999991097579E-37, 1.0000000000658891E-35, 9.99999989303917E-35, 1.000000000783354E-33, 1.0000000053751288E-32,
    1.0000000090485486E-31, 1.0000000031710769E-30, 1.0000000031710769E-29, 1.0000000031710769E-28,
    1.0000000031710769E-27, 1.0000000079859017E-26, 1.0000000041340418E-25, 9.99999994889578E-25, 9.999999998199587E-24,
    9.999999998199587E-23, 9.999999935090715E-22, 1.0000000086552009E-20, 1.0000000005772652E-19, 9.999999941149167E-19,
    1.0000000044546743E-17, 1.0000000003187713E-16, 1.0000000036274937E-15, 1.0000000036274937E-14,
    9.99999999392329E-14, 9.999999960041972E-13, 9.999999960041972E-12, 9.999999960041972E-11, 9.999999994736442E-10,
    9.99999993922529E-9, 9.99999993922529E-8, 9.999999974752427E-7, 9.999999974752427E-6, 9.999999929277692E-5,
    9.999999892897904E-4, 0.010000000009313226, 0.09999999962747097
  )
}
