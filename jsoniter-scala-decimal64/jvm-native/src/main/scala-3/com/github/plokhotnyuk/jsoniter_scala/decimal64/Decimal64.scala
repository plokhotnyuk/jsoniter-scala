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
  * Rounding half to even is the default and the fastest, no other rounding mode speeds up operations. With other modes `+`, `-`,
  * `fma`, and `fromDouble` can be up to 2 times slower, while the rest of operations have almost the same speed.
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
    val largeMask = 0x6000000000000000L
    var m = value & 0x1FFFFFFFFFFFFFL
    var offset = 53
    if ((value & largeMask) == largeMask) {
      val infinity = 0x7800000000000000L
      if ((value & infinity) == infinity) return canonizeNonFinite(value)
      m = largeSignificand(value)
      if (m > 9999999999999999L) m = 0L // non-canonical encoding
      offset = 51
    }
    removeZerosOfInput(value & 0x8000000000000000L, m, (value >>> offset).toInt & 0x3FF, value)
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
  def fromString(s: String, roundingMode: RoundingMode): Decimal64 = parse(s, roundingMode.ordinal)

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
  def fromInt(x: Int): Decimal64 = {
    val m = x.toLong
    pack(m & 0x8000000000000000L, Math.abs(m), 398)
  }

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
  def fromLong(x: Long, roundingMode: RoundingMode): Decimal64 = fromAnyLong(x, roundingMode.ordinal)

  private def fromAnyLong(x: Long, rm: Int): Decimal64 = {
    val m = Math.abs(x) // is still negative for the minimal value
    if (m >>> 53 == 0L) pack(x & 0x8000000000000000L, m, 398)
    else fromLargeSignificand(x & 0x8000000000000000L, m, 398, rm)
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
  def fromUnscaled(unscaledValue: Long, scale: Int): Decimal64 =
    fromSignificand(unscaledValue & 0x8000000000000000L, Math.abs(unscaledValue), scale, 6) // RoundingMode.HALF_EVEN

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
  def fromUnscaled(unscaledValue: Long, scale: Int, roundingMode: RoundingMode): Decimal64 =
    fromSignificand(unscaledValue & 0x8000000000000000L, Math.abs(unscaledValue), scale, roundingMode.ordinal)

  // Requires the absolute value of the significand, which is used as an unsigned one
  private def fromSignificand(sign: Long, m: Long, scale: Int, rm: Int): Decimal64 = {
    val e = 398 - scale // is out of the supported range in case of overflow too
    if (m >>> 53 == 0L && Integer.compareUnsigned(e, 767) <= 0) packInput(sign, m, e)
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
    fromSignificand(unscaledValue & 0x8000000000000000L, Math.abs(unscaledValue), scale, 7) // RoundingMode.UNNECESSARY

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
    val bits = java.lang.Double.doubleToRawLongBits(absX)
    if (Integer.compareUnsigned((bits >>> 52).toInt - 868, 417) < 0) { // from 2^-155 to 2^262
      // The power of 10 to scale to the range from 10^15 to 10^16, or less by 1. Bits of doubles are used as an approximation of
      // the logarithm, 0x3FEE8DB800000000L is for 1 with a correction for its maximal error
      var k = 15 - Math.multiplyHigh(bits - 0x3FEE8DB800000000L, 1233L).toInt // from -64 to 62
      var j = (k << 1) + 128
      var pow10 = preciseDoublePow10s(j & 254) // masks remove checking of bounds in the machine code
      var p = absX * pow10 // the exact product is a sum of it and the error term below
      var error = productError(absX, pow10, p) + preciseDoublePow10s(j & 254 | 1) * absX
      if (p - 1e15 + error < 0.0) {
        k += 1
        j += 2
        pow10 = preciseDoublePow10s(j & 254)
        p = absX * pow10
        error = productError(absX, pow10, p) + preciseDoublePow10s(j & 254 | 1) * absX
      }
      val q = p.toLong
      // Is rounded half up after dropping of the lowest 40 bits, the fraction with the error is greater than -1.5
      val r = ((p - q.toDouble + error + 2.5) * 1099511627776.0).toLong
      if ((r + 1L & 0xFFFFFFFFFFL) > 1L) { // isn't too close to a tie
        return pack(java.lang.Double.doubleToRawLongBits(x) & 0x8000000000000000L, (r >> 40) + q - 2L, 398 - k)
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
    val bits = java.lang.Double.doubleToRawLongBits(absX)
    // Scales to 15 digits, or less by 1, see comments in `fromDouble`
    val k = 14 - Math.multiplyHigh(bits - 0x3FEE8DB800000000L, 1233L).toInt
    if (Integer.compareUnsigned(k, 22) <= 0) { // the power of 10 is exact
      val pow10 = preciseDoublePow10s((k << 1) + 128)
      val m = (absX * pow10 + 0.5).toLong
      // Only one number of up to 15 digits can be rounded to `x`, and the quotient of exact operands is rounded once
      if (m.toDouble / pow10 == absX) return pack(java.lang.Double.doubleToRawLongBits(x) & 0x8000000000000000L, m, 398 - k)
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
    if (absX == 0.0 || !(absX <= 3.4028234663852886E38)) fromAnyDouble(x.toDouble, 6) // RoundingMode.HALF_EVEN
    else { // see comments in `fromDouble`
      val bits = java.lang.Double.doubleToRawLongBits(absX)
      val n = Math.multiplyHigh(bits - 0x3FEE8DB800000000L, 1233L).toInt // from -45 to 38, the decimal exponent or greater by 1
      var k = 15 - n
      if (absX < preciseDoublePow10s((n << 1) + 128 & 254)) k += 1
      // Numbers with `d` fractional bits have `d` digits after the decimal point, so greater scales give only trailing zeros
      val d = 1075 - (bits >>> 52).toInt - java.lang.Long.numberOfTrailingZeros(bits | 0x10000000000000L)
      k = Math.min(k, Math.max(d, 0))
      val j = (k << 1) + 128
      val pow10 = preciseDoublePow10s(j & 254)
      val p = absX * pow10
      val error = productError(absX, pow10, p) + preciseDoublePow10s(j & 254 | 1) * absX
      val q = p.toLong
      val r = ((p - q.toDouble + error + 2.5) * 1099511627776.0).toLong
      // The minimal non-zero distance to a tie is 2^-29.7 for all floats, so the lowest 40 bits are 0 for ties only, that are frequent
      // for values from 512 to 2048
      val m = (r >> 40) + q - 2L & ~((r & 0xFFFFFFFFFFL) - 1L >>> 63)
      packUnpredictable((java.lang.Float.floatToRawIntBits(x) & 0x80000000).toLong << 32, m, 398 - k)
    }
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
    val rm = roundingMode.ordinal
    val absX = Math.abs(x.toDouble)
    if (rm == 6 || absX == 0.0 || !(absX <= 3.4028234663852886E38)) fromFloat(x) // RoundingMode.HALF_EVEN
    else { // see comments in `fromDouble`
      var k = 15 - Math.multiplyHigh(java.lang.Double.doubleToRawLongBits(absX) - 0x3FEE8DB800000000L, 1233L).toInt
      var j = (k << 1) + 128
      var pow10 = preciseDoublePow10s(j & 254)
      var p = absX * pow10
      var error = productError(absX, pow10, p) + preciseDoublePow10s(j & 254 | 1) * absX
      if (p - 1e15 + error < 0.0) {
        k += 1
        j += 2
        pow10 = preciseDoublePow10s(j & 254)
        p = absX * pow10
        error = productError(absX, pow10, p) + preciseDoublePow10s(j & 254 | 1) * absX
      }
      val q = p.toLong
      val r = ((p - q.toDouble + error + 2.5) * 1099511627776.0).toLong // the quotient is rounded half up
      // The minimal non-zero distance to an integer or to a tie is 2^-29.7 for all floats, so the error is removed by rounding
      val rest = (r & 0xFFFFFFFFFFL) - 549755813884L & 0xFFFFFFFFFFFFFFF8L
      packQuotient((java.lang.Float.floatToRawIntBits(x) & 0x80000000).toLong << 32, (r >> 40) + q - 2L, rest << 1, 1099511627776L,
        398 - k, rm)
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
    val absX = Math.abs(x.toDouble)
    val bits = java.lang.Double.doubleToRawLongBits(absX)
    if (!(absX >= 1.1754943508222875E-38 && absX <= 3.4028234663852886E38)) fromAnyFloatLiteral(x)
    else {
      val sign = (java.lang.Float.floatToRawIntBits(x) & 0x80000000).toLong << 32
      // Scales to 9 digits, or less by 1, see comments in `fromDouble`. They are always enough, and the shortest number is in the
      // interval of scaled numbers that are rounded to `x`. All floats were checked to have the required precision here
      val k = 8 - Math.multiplyHigh(bits - 0x3FEE8DB800000000L, 1233L).toInt
      val j = (k << 1) + 128
      val pow10 = preciseDoublePow10s(j & 254)
      val p = absX * pow10
      val q = p.toLong
      val r = productError(absX, pow10, p) + preciseDoublePow10s(j & 254 | 1) * absX + (p - q.toDouble)
      // The scaled half of the distance to the previous float, is corrected by 2^-44 or -2^-45 of it to include bounds of the
      // interval for even significands only
      val h = java.lang.Double.longBitsToDouble((bits - 1L & 0x7FF0000000000000L) - 0x17FFFFFFFFFFF00L - (bits >>> 20 & 512L)) * pow10
      val above = (r + h).toLong
      val max = q + above
      val width = (h - r).toLong + above // has a multiple of 10^n if the remainder of `max / 10^n` isn't greater
      val q3 = max * 274877907L >>> 38
      if (max - q3 * 1000L <= width) packInput(sign, q3, 401 - k)
      else if ((bits & 0xFFFFFFFFFFFFFL) == 0L) fromAnyFloatLiteral(x) // the distance to the next float is greater for powers of 2
      else toLongFloatLiteral(sign, q, r, max, width, k)
    }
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
  def fromBigDecimal(x: BigDecimal, roundingMode: RoundingMode): Decimal64 = fromAnyBigDecimal(x, roundingMode.ordinal)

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
    def sqrt: Decimal64 = {
      val largeMask = 0x6000000000000000L
      var m = x & 0x1FFFFFFFFFFFFFL
      var offset = 53
      if ((x & largeMask) == largeMask) {
        val infinity = 0x7800000000000000L
        if ((x & infinity) == infinity) return sqrtNonFinite(x)
        m = largeSignificand(x)
        offset = 51
      }
      if (x < 0L || m == 0L) sqrtNonPositive(m)
      else sqrtFinite(m, (x >>> offset).toInt & 0x3FF)
    }

    /**
      * Returns the square root, rounding the exact one by the provided mode to 16 significant digits. The result is
      * canonized, never overflows or underflows. Isn't supported for numbers with units.
      *
      * @param roundingMode the rounding mode
      * @return the square root, this value if it is a positive infinity, or NaN if it is NaN or less than zero
      * @throws java.lang.ArithmeticException if the rounding mode is `RoundingMode.UNNECESSARY`, but rounding is required
      */
    def sqrt(roundingMode: RoundingMode): Decimal64 = {
      val rm = roundingMode.ordinal
      val largeMask = 0x6000000000000000L
      var m = x & 0x1FFFFFFFFFFFFFL
      var offset = 53
      if ((x & largeMask) == largeMask) {
        val infinity = 0x7800000000000000L
        if ((x & infinity) == infinity) return sqrtNonFinite(x)
        m = largeSignificand(x)
        offset = 51
      }
      if (x < 0L || m == 0L) sqrtNonPositive(m)
      else {
        val e = (x >>> offset).toInt & 0x3FF
        if (rm > 3 && rm != 7) sqrtFinite(m, e) // modes that round to nearest give the same root
        else sqrtFinite(m, e, rm)
      }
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
    def +(y: Of[U]): Of[U] = add(x, y)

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
      val rm = roundingMode.ordinal
      if (rm != 6) { // RoundingMode.HALF_EVEN
        val significandMask = 0x1FFFFFFFFFFFFFL
        val largeMask = 0x6000000000000000L
        var m1 = x & significandMask
        var m2 = y & significandMask
        var offset1, offset2 = 53
        if ((x & largeMask) == largeMask) {
          m1 = largeSignificand(x)
          offset1 = 51
        }
        if ((y & largeMask) == largeMask) {
          m2 = largeSignificand(y)
          offset2 = 51
        }
        val e1 = (x >>> offset1).toInt & 0x3FF
        val e2 = (y >>> offset2).toInt & 0x3FF
        if (Math.max(e1, e2) <= 767) {
          if ((rm & 6) == 4 && Math.abs(e1 - e2) > 18) { // RoundingMode.HALF_UP or RoundingMode.HALF_DOWN, see comments in `add`
            var z = x
            var m = m1
            if (e1 < e2) {
              z = y
              m = m2
            }
            if (m > 999999999999999L) return z
          }
          return addFinite(x, y, m1, m2, e1, e2, rm)
        }
      }
      Decimal64.+(x)(y)
    }

    /**
      * Subtracts values, rounding the exact difference half to even to 16 significant digits. The result is canonized.
      *
      * @param y the value to subtract
      * @return the difference, or NaN if any argument is NaN or arguments are infinities with the same sign
      */
    def -(y: Of[U]): Of[U] = add(x, y ^ 0x8000000000000000L) // NaNs with the inverted sign are supported by `addNonFinite`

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
    def -(y: Of[U], roundingMode: RoundingMode): Of[U] = Decimal64.+(x)(y ^ 0x8000000000000000L, roundingMode)

    /**
      * Multiplies values, rounding the exact product half to even to 16 significant digits (or less for subnormal
      * values). The result is canonized, overflows to infinity, and underflows to zero.
      *
      * @param y the value to multiply by
      * @return the product, or NaN if any argument is NaN or zero is multiplied by infinity
      */
    def *(y: Decimal64): Of[U] = {
      if (((x | y) & 0x401FFFFFFC000000L) == 0L) { // significands are less than 2^26 and exponents are less than 512
        val s = x + y // has the sign of the product and the sum of exponents, that don't overlap
        if (java.lang.Long.compareUnsigned(s << 1, 0x6380000000000000L) >= 0) { // the exponent of the product is from 0 to 624
          return packProduct((s & 0xFFE0000000000000L) - 0x31C0000000000000L, (x & 0x3FFFFFFL) * (y & 0x3FFFFFFL))
        }
      }
      if (((x << 1 & x | y << 1 & y) & 0x4000000000000000L) != 0L) multiplyLarge(x, y) // any has 2 highest bits of the exponent set
      else {
        val significandMask = 0x1FFFFFFFFFFFFFL
        multiplySignificands((x ^ y) & 0x8000000000000000L, x & significandMask, y & significandMask,
          ((x >>> 53).toInt & 0x3FF) + ((y >>> 53).toInt & 0x3FF) - 398)
      }
    }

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
      val rm = roundingMode.ordinal
      if (rm != 6) { // RoundingMode.HALF_EVEN
        val significandMask = 0x1FFFFFFFFFFFFFL
        val largeMask = 0x6000000000000000L
        var m1 = x & significandMask
        var m2 = y & significandMask
        var offset1, offset2 = 53
        if ((x & largeMask) == largeMask) {
          m1 = largeSignificand(x)
          offset1 = 51
        }
        if ((y & largeMask) == largeMask) {
          m2 = largeSignificand(y)
          offset2 = 51
        }
        val e1 = (x >>> offset1).toInt & 0x3FF
        val e2 = (y >>> offset2).toInt & 0x3FF
        if (Math.max(e1, e2) <= 767) {
          return multiplySignificands((x ^ y) & 0x8000000000000000L, m1, m2, e1 + e2 - 398, rm)
        }
      }
      Decimal64.*(x)(y = y)
    }

    /**
      * Divides values, rounding the exact quotient half to even to 16 significant digits (or less for subnormal
      * values). The result is canonized, overflows to infinity, and underflows to zero. Never throws exceptions.
      *
      * @param y the value to divide by
      * @return the quotient, infinity if a non-zero value is divided by zero, or NaN if any argument is NaN or both of
      *         them are zeros or infinities
      */
    def /(y: Decimal64): Of[U] = {
      val significandMask = 0x1FFFFFFFFFFFFFL
      val largeMask = 0x6000000000000000L
      val infinity = 0x7800000000000000L
      var m1 = x & significandMask
      var m2 = y & significandMask
      var offset1, offset2 = 53
      if (((x & largeMask) != largeMask || {
        m1 = largeSignificand(x)
        offset1 = 51
        (x & infinity) != infinity
      }) && ((y & largeMask) != largeMask || {
        m2 = largeSignificand(y)
        offset2 = 51
        (y & infinity) != infinity
      })) {
        if (m1 == 0L || m2 == 0L) divideZero(x, y, m1, m2)
        else {
          divideSignificands((x ^ y) & 0x8000000000000000L, m1, m2,
            ((x >>> offset1).toInt & 0x3FF) - ((y >>> offset2).toInt & 0x3FF) + 398)
        }
      } else divideNonFinite(x, y)
    }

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
      val rm = roundingMode.ordinal
      if (rm != 6) { // RoundingMode.HALF_EVEN
        val significandMask = 0x1FFFFFFFFFFFFFL
        val largeMask = 0x6000000000000000L
        var m1 = x & significandMask
        var m2 = y & significandMask
        var offset1, offset2 = 53
        if ((x & largeMask) == largeMask) {
          m1 = largeSignificand(x)
          offset1 = 51
        }
        if ((y & largeMask) == largeMask) {
          m2 = largeSignificand(y)
          offset2 = 51
        }
        val e1 = (x >>> offset1).toInt & 0x3FF
        val e2 = (y >>> offset2).toInt & 0x3FF
        if (Math.max(e1, e2) <= 767 && m1 != 0L && m2 != 0L) {
          return divideSignificands((x ^ y) & 0x8000000000000000L, m1, m2, e1 - e2 + 398, rm)
        }
      }
      Decimal64./(x)(y = y)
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
      val rm = roundingMode.ordinal
      if (((x | y) & 0x401FFFFFFC000000L) == 0L && scale <= 398) { // see comments in `*`
        val s = x + y
        val n = 796 - scale - ((s >>> 53).toInt & 0x3FF) // cannot be from 1 to 16 in case of overflow
        if (Integer.compareUnsigned(n - 1, 16) < 0) {
          return packProduct((n - 398L << 53) + (s & 0xFFE0000000000000L), roundOff(s & 0x8000000000000000L, (x & 0x3FFFFFFL) * (y & 0x3FFFFFFL), n, rm, 0L))
        }
      }
      val significandMask = 0x1FFFFFFFFFFFFFL
      val largeMask = 0x6000000000000000L
      var m1 = x & significandMask
      var m2 = y & significandMask
      var offset1, offset2 = 53
      if ((x & largeMask) == largeMask) {
        m1 = largeSignificand(x)
        offset1 = 51
      }
      if ((y & largeMask) == largeMask) {
        m2 = largeSignificand(y)
        offset2 = 51
      }
      val e1 = (x >>> offset1).toInt & 0x3FF
      val e2 = (y >>> offset2).toInt & 0x3FF
      if (Math.max(e1, e2) > 767 || m1 == 0L || m2 == 0L) Decimal64.*(x)(y = y)
      else multiplyToExponent((x ^ y) & 0x8000000000000000L, m1, m2, e1 + e2 - 398, 398 - Math.max(Math.min(scale, 398), -999), rm)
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
      val rm = roundingMode.ordinal
      val significandMask = 0x1FFFFFFFFFFFFFL
      val largeMask = 0x6000000000000000L
      var m1 = x & significandMask
      var m2 = y & significandMask
      var offset1, offset2 = 53
      if ((x & largeMask) == largeMask) {
        m1 = largeSignificand(x)
        offset1 = 51
      }
      if ((y & largeMask) == largeMask) {
        m2 = largeSignificand(y)
        offset2 = 51
      }
      val e1 = (x >>> offset1).toInt & 0x3FF
      val e2 = (y >>> offset2).toInt & 0x3FF
      if (Math.max(e1, e2) > 767 || m1 == 0L || m2 == 0L) Decimal64./(x)(y = y)
      else divideToExponent((x ^ y) & 0x8000000000000000L, m1, m2, e1 - e2 + 398, 398 - Math.max(Math.min(scale, 398), -999), rm)
    }

    /**
      * Returns the remainder of the division truncated to an integer, as `%` for `Double` and `BigDecimal.remainder` do. Is
      * always exact, the result is canonized and has the sign of this value.
      *
      * @param y the value to divide by
      * @return the remainder, this value if `y` is infinite, or NaN if any argument is NaN, this value is infinite, or `y` is
      *         zero
      */
    def %(y: Of[U]): Of[U] = {
      val significandMask = 0x1FFFFFFFFFFFFFL
      val largeMask = 0x6000000000000000L
      val infinity = 0x7800000000000000L
      var m1 = x & significandMask
      var m2 = y & significandMask
      var offset1, offset2 = 53
      if (((x & largeMask) != largeMask || {
        m1 = largeSignificand(x)
        offset1 = 51
        (x & infinity) != infinity
      }) && ((y & largeMask) != largeMask || {
        m2 = largeSignificand(y)
        offset2 = 51
        (y & infinity) != infinity
      })) {
        if (m1 == 0L || m2 == 0L) remainderZero(m2)
        else remainder(x & 0x8000000000000000L, m1, m2, (x >>> offset1).toInt & 0x3FF, (y >>> offset2).toInt & 0x3FF)
      } else remainderNonFinite(x, y)
    }

    /**
      * Multiplies by `y` and adds `z`, rounding the exact result only once: half to even to 16 significant digits (or less
      * for subnormal values). The result is canonized, overflows to infinity, and underflows to zero.
      *
      * @param y the value to multiply by
      * @param z the value to add to the product
      * @return `x * y + z`, or NaN if any argument is NaN, zero is multiplied by infinity, or an infinite product is added to
      *         the infinity with a different sign
      */
    def fma(y: Decimal64, z: Of[U]): Of[U] =
      if (((x << 1 & x | y << 1 & y | z << 1 & z) & 0x4000000000000000L) != 0L) fmaLarge(x, y, z) // see comments in `*`
      else {
        val significandMask = 0x1FFFFFFFFFFFFFL
        fmaFinite((x ^ y) & 0x8000000000000000L, x & significandMask, y & significandMask, z & significandMask, z,
          ((x >>> 53).toInt & 0x3FF) + ((y >>> 53).toInt & 0x3FF) - 398, (z >>> 53).toInt & 0x3FF)
      }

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
      val rm = roundingMode.ordinal
      if (rm != 6) { // RoundingMode.HALF_EVEN
        if (((x << 1 & x | y << 1 & y | z << 1 & z) & 0x4000000000000000L) != 0L) return fmaLarge(x, y, z, rm)
        val significandMask = 0x1FFFFFFFFFFFFFL
        val m1 = x & significandMask
        val m2 = y & significandMask
        if (m1 != 0L && m2 != 0L) {
          val sign = (x ^ y) & 0x8000000000000000L
          val e = ((x >>> 53).toInt & 0x3FF) + ((y >>> 53).toInt & 0x3FF) - 398
          val m3 = z & significandMask
          if (m3 == 0L) return multiplySignificands(sign, m1, m2, e, rm)
          return fmaFinite(sign, m1, m2, m3, z, e, (z >>> 53).toInt & 0x3FF, rm)
        }
      }
      Decimal64.fma(x)(y = y, z = z)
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
      val rm = roundingMode.ordinal
      if ((x & 0x4000000000000000L) == 0L) { // the significand is less than 2^53 and the exponent is less than 512
        val n = 398 - scale - ((x >>> 53).toInt & 0x3FF) // cannot be from 1 to 16 in case of overflow
        if (Integer.compareUnsigned(n - 1, 16) < 0) {
          return packProduct((n.toLong << 53) + (x & 0xFFE0000000000000L), roundOff(x & 0x8000000000000000L, x & 0x1FFFFFFFFFFFFFL, n, rm, 0L))
        }
      }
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
      val minExponent = 398 - Math.max(Math.min(scale, 398), -999)
      if (e >= minExponent) canonizeZero(x)
      else roundSignificand(x & 0x8000000000000000L, m, minExponent - e, minExponent, rm, 0L)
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
      val rm = roundingMode.ordinal
      val significandMask = 0x1FFFFFFFFFFFFFL
      val largeMask = 0x6000000000000000L
      val infinity = 0x7800000000000000L
      var m1 = x & significandMask
      var m2 = tick & significandMask
      var offset1, offset2 = 53
      if (((x & largeMask) != largeMask || {
        m1 = largeSignificand(x)
        offset1 = 51
        (x & infinity) != infinity
      }) && ((tick & largeMask) != largeMask || {
        m2 = largeSignificand(tick)
        offset2 = 51
        (tick & infinity) != infinity
      })) {
        if (m1 == 0L || m2 == 0L) remainderZero(m2)
        else roundToMultiple(x, m1, m2, (x >>> offset1).toInt & 0x3FF, (tick >>> offset2).toInt & 0x3FF, rm)
      } else roundToNonFinite(x, tick)
    }

    // Comparison operations use the sign of the difference of values that are aligned and converted to doubles, so they need
    // only one load from a small lookup table

    /**
      * Compares numeric values. NaNs are equal to
      * each other and greater than any other value, as for `java.lang.Double.compare`.
      *
      * @param y the value to compare with
      * @return a negative number, zero, or a positive number if this value is less than, equal to, or greater than `y`
      */
    def compareTo(y: Of[U]): Int = {
      val d = difference(x, y)
      if (d != d) compareNonFinite(x, y)
      else {
        val bits = java.lang.Double.doubleToRawLongBits(d) // is 0 for equal values
        (bits >> 63 | -bits >>> 63).toInt
      }
    }

    /**
      * Checks if this value is numerically less than `y`.
      *
      * @param y the value to compare with
      * @return the result of the check, always `false` if any argument is NaN
      */
    def <(y: Of[U]): Boolean = difference(x, y) < 0.0

    /**
      * Checks if this value is numerically less than or equal to `y`.
      *
      * @param y the value to compare with
      * @return the result of the check, always `false` if any argument is NaN
      */
    def <=(y: Of[U]): Boolean = difference(x, y) <= 0.0

    /**
      * Checks if this value is numerically greater than `y`.
      *
      * @param y the value to compare with
      * @return the result of the check, always `false` if any argument is NaN
      */
    def >(y: Of[U]): Boolean = difference(x, y) > 0.0

    /**
      * Checks if this value is numerically greater than or equal to `y`.
      *
      * @param y the value to compare with
      * @return the result of the check, always `false` if any argument is NaN
      */
    def >=(y: Of[U]): Boolean = difference(x, y) >= 0.0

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
    def min(y: Of[U]): Of[U] = select(x, y, 0L)

    /**
      * Returns the numerically greatest of two values.
      *
      * @param y the value to compare with
      * @return the canonized greatest value, or NaN if any argument is NaN
      */
    def max(y: Of[U]): Of[U] = select(x, y, -1L)

    /**
      * Limits this value by the provided range.
      *
      * @param min the least value of the range
      * @param max the greatest value of the range
      * @return the canonized nearest value of the range, or NaN if any argument is NaN
      * @throws java.lang.IllegalArgumentException if `min` is greater than `max` and this value is not NaN
      */
    def clamp(min: Of[U], max: Of[U]): Of[U] = {
      val significandMask = 0x1FFFFFFFFFFFFFL
      val largeMask = 0x6000000000000000L
      var m = x & significandMask
      var m1 = min & significandMask
      var m2 = max & significandMask
      var offset, offset1, offset2 = 53
      if ((x & largeMask) == largeMask) {
        m = largeSignificand(x)
        offset = 51
      }
      if ((min & largeMask) == largeMask) {
        m1 = largeSignificand(min)
        offset1 = 51
      }
      if ((max & largeMask) == largeMask) {
        m2 = largeSignificand(max)
        offset2 = 51
      }
      val exponentMask = 0x3FFL
      val e = x >>> offset & exponentMask
      val e1 = min >>> offset1 & exponentMask
      val e2 = max >>> offset2 & exponentMask
      if (Math.max(Math.max(e1.toInt, e2.toInt), e.toInt) > 767) clampNonFinite(x, min, max)
      else clampFinite(x, min, max, m, m1, m2, e, e1, e2)
    }

    /**
      * Checks if this value is NaN.
      *
      * @return the result of the check
      */
    def isNaN: Boolean = x == 0x7C00000000000000L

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
      if (x != 0x31C0000000000000L && x != 0L && x != 0x7C00000000000000L) s = (x >> 63).toInt | 1
      s
    }

    /**
      * Checks if this value is neither infinite nor NaN.
      *
      * @return the result of the check
      */
    def isFinite: Boolean = {
      val infinity = 0x7800000000000000L
      (x & infinity) != infinity
    }

    /**
      * Converts to `Int`, discarding the fractional part, as `Double.toInt` does.
      *
      * @return the integer part, `Int.MinValue` or `Int.MaxValue` in case of overflow or infinity, or 0 for NaN
      */
    def toInt: Int = {
      val largeMask = 0x6000000000000000L
      if ((x & largeMask) == largeMask) largeToInt(x)
      else {
        val sign = x >> 63
        var m = x & 0x1FFFFFFFFFFFFFL
        val digits = 398 - ((x >>> 53).toInt & 0x3FF)
        if (digits > 0) m = dropDigits(m, Math.min(digits, 17)) // dropping of 17 digits always gives 0
        // Limited arguments give a product that fits `Long`, but still overflows `Int` if the exact one does
        else if (digits < 0) m = powerOf10(Math.min(-digits, 10)) * Math.min(m, 268435456L)
        Math.max(Math.min((m ^ sign) - sign, 2147483647L), -2147483648L).toInt
      }
    }

    /**
      * Converts to `Long`, discarding the fractional part, as `Double.toLong` does.
      *
      * @return the integer part, `Long.MinValue` or `Long.MaxValue` in case of overflow or infinity, or 0 for NaN
      */
    def toLong: Long = {
      val largeMask = 0x6000000000000000L
      if ((x & largeMask) == largeMask) largeToLong(x)
      else {
        val sign = x >> 63
        var m = x & 0x1FFFFFFFFFFFFFL
        val digits = 398 - ((x >>> 53).toInt & 0x3FF)
        if (digits > 0) m = dropDigits(m, Math.min(digits, 17)) // dropping of 17 digits always gives 0
        else if (digits < 0) m = scaleUpToLong(sign, m, -digits)
        (m ^ sign) - sign
      }
    }

    /**
      * Converts to `Int` exactly.
      *
      * @return the same number
      * @throws java.lang.ArithmeticException if the value has a non-zero fractional part, overflows `Int`, is infinite or NaN
      */
    def toIntExact: Int = {
      val z = Decimal64.toLongExact(x)
      val r = z.toInt
      if (r != z) overflowOrUnderflowError()
      r
    }

    /**
      * Converts to `Long` exactly.
      *
      * @return the same number
      * @throws java.lang.ArithmeticException if the value has a non-zero fractional part, overflows `Long`, is infinite or NaN
      */
    def toLongExact: Long = {
      val digits = ((x >>> 53).toInt & 0x3FF) - 398
      if (Integer.compareUnsigned(digits, 18) > 0) toAnyLongExact(x)
      else {
        val sign = x >> 63
        var m = x & 0x1FFFFFFFFFFFFFL
        if (digits != 0) m = scaleUpExact(m, digits)
        (m ^ sign) - sign
      }
    }

    /**
      * Converts to `Double`, rounding half to even. Overflows to infinity and underflows to zero.
      *
      * @return the nearest number, infinity for infinities, or NaN for NaNs
      */
    def toDouble: Double = {
      val largeMask = 0x6000000000000000L
      var m = x & 0x1FFFFFFFFFFFFFL
      var offset = 53
      var rest = 0.0 // the difference with the significand that is rounded to double
      if ((x & largeMask) == largeMask) {
        m = largeSignificand(x)
        offset = 51
        rest = (m - m.toDouble.toLong).toDouble
      }
      val e = (x >>> offset).toInt & 0x3FF // is greater than 767 for non-finite values
      if (Integer.compareUnsigned(e - 334, 128) < 0) {
        val i = (e - 334) << 1
        val d = m.toDouble
        val pow10 = preciseDoublePow10s(i)
        val p = d * pow10
        // The exact product is a sum of `p` and `r` with the relative error that is less than 2^-100
        val r = productError(d, pow10, p) + (preciseDoublePow10s(i + 1) * d + rest * pow10)
        val z = r * 1.0000000000009095 + p
        if (r * 0.9999999999990905 + p == z) { // isn't too close to a tie
          return java.lang.Double.longBitsToDouble(java.lang.Double.doubleToRawLongBits(z) | x & 0x8000000000000000L)
        }
      }
      toAnyDouble(x)
    }

    /**
      * Converts to `Float`, rounding half to even only once, unlike `toDouble.toFloat`.
      *
      * @return the nearest number, infinity in case of overflow, or NaN for NaN
      */
    def toFloat: Float = {
      val largeMask = 0x6000000000000000L
      var m = x & 0x1FFFFFFFFFFFFFL
      var offset = 53
      if ((x & largeMask) == largeMask) {
        m = largeSignificand(x)
        offset = 51
      }
      val e = (x >>> offset).toInt & 0x3FF // is greater than 767 for non-finite values
      if (Integer.compareUnsigned(e - 334, 128) >= 0) toAnyDouble(x).toFloat // zeros, infinities, or NaN
      else {
        val f = positiveToFloat(m, (e - 334) << 1)
        java.lang.Float.intBitsToFloat(java.lang.Float.floatToRawIntBits(f) | (x >>> 32).toInt & 0x80000000)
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
      BigDecimal.valueOf((x >> 63 ^ m) + (x >>> 63), 398 - ((x >>> offset).toInt & 0x3FF))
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
      toPlain((x >>> 63).toInt, m, 398 - ((x >>> offset).toInt & 0x3FF), digitCount(m))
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
      val pos = (x >>> 63).toInt
      val len = digitCount(m)
      val e = len + ~scale
      if (e >= -3 && e < 7) toPlain(pos, m, scale, len)
      else toScientific(pos, m, scale, len)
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
      (x >> 63 ^ m) + (x >>> 63)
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
  private def fromAnySignificand(sign: Long, m: Long, scale: Int, rm: Int): Decimal64 =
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
  private def roundToExponent(sign: Long, significand: Long, minDigits: Int, minExponent: Int, rm: Int): Decimal64 = {
    var m = significand // is used as an unsigned value
    var d = minDigits
    if (d < 3) { // up to 19 digits can be rounded to 16
      if (java.lang.Long.compareUnsigned(m, 999999999999999999L) > 0) d = 3
      else if (m > 99999999999999999L) d = 2
    }
    val e = minExponent + d - minDigits // is greater than the minimal one up to 3
    if (d > 18) {
      if (d > 19) m = 1L // is less than a half of the last digit
      else if (java.lang.Long.compareUnsigned(m, 9223372036854775806L) > 0) {
        m = 9223372036854775806L // is rounded in the same way, but is less than any threshold for rounding to zero
      }
      d = 19
    }
    val pow10 = powerOf10(d)
    val q = divideByPow10(m, d)
    val r = m - q * pow10
    val half = pow10 >>> 1
    var threshold = (~q & 1L) + half
    if (rm != 6) threshold = roundingThreshold(sign, r, half, rm) // RoundingMode.HALF_EVEN
    packInput(sign, (~r + threshold >>> 63) + q, e)
  }

  // Supports any significands and non-negative biased exponents, rounding increases them up to 3
  @noinline
  private def fromLargeSignificand(sign: Long, significand: Long, exponent: Int, rm: Int): Decimal64 = {
    var m = significand // is used as an unsigned value
    var e = exponent
    if (java.lang.Long.compareUnsigned(m, 9999999999999999L) > 0) {
      // 1 for numbers that are less than 10^17, 2 for less than 10^18, or 3 for others
      val digits = ((99999999999999999L - m >>> 63) + (999999999999999999L - m >>> 63)).toInt + 1
      if (digits > 2) m = dropThreeDigits(sign, m, rm)
      else { // the product has the quotient in high bits and its fraction in 8 low ones, see comments in `roundSignificand`
        val p = Math.multiplyHigh(m << 9 - digits * 3, reciprocalOf10(digits) + 1L)
        var increment = 128L
        if (rm == 6) increment += ((p >>> 8 & 1L) << 1) - 2L // RoundingMode.HALF_EVEN
        else if (rm != 4) increment = roundingIncrement(sign, p, 128L, rm) // RoundingMode.HALF_UP
        m = p + increment >>> 8
      }
      e += digits
    }
    packInput(sign, m, e)
  }

  // Rounds off 3 digits of numbers up to 2^63
  private def dropThreeDigits(sign: Long, m: Long, rm: Int): Long = {
    val q = Math.multiplyHigh(m >>> 3, 4722366482869645214L) >>> 5 // divide an unsigned long by 1000
    val r = m - q * 1000L
    var threshold = (~q & 1L) + 500L // the minimal remainder to round away from zero
    if (rm != 6) threshold = roundingThreshold(sign, r, 500L, rm) // RoundingMode.HALF_EVEN
    (~r + threshold >>> 63) + q
  }

  // Rounds down to an integer after dropping from 1 to 19 digits of numbers up to 2^63
  private def divideByPow10(m: Long, digits: Int): Long = {
    var q = m
    var d = digits
    if (d > 16) {
      q = dropUpTo16Digits(q, 16)
      d -= 16
    }
    dropUpTo16Digits(q, d)
  }

  // Rounds down to an integer after dropping from 1 to 16 digits of numbers up to 2^63. Halves of the dividend and the
  // divisor have the same quotient. The reciprocal is rounded up, that adds less than the reciprocal of the halved divisor
  // to the product, so gives the exact quotient
  private[decimal64] inline def dropUpTo16Digits(m: Long, digits: Int): Long =
    Math.multiplyHigh(m >>> 1, reciprocalOf10(digits) + 1L) >>> ((digits * 217706 >>> 16) - 2)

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

  // Drops up to 2 digits of the number that is scaled to 9 digits
  private def toLongFloatLiteral(sign: Long, q: Long, r: Double, max: Long, width: Long, k: Int): Long = {
    // All numbers that are divisible by 100 are divisible by 10 too, so the sum of masks gives the number of digits to drop
    val q1 = max * 1717986919L >>> 34
    val q2 = max * 171798692L >>> 34
    val mask1 = width - (max - q1 * 10L) >> 63
    val mask2 = width - (max - q2 * 100L) >> 63
    val masks = (mask1 + mask2).toInt
    // An even number that is close to the result, so the distance to it is rounded half to even as the result should be
    val m = (((max - q1 & mask1) + q1 - q2 & mask2) + q2) & -2L
    val d = Math.rint(((q - powerOf10(masks + 2) * m).toDouble + r) * preciseDoublePow10s(124 - (masks << 1)))
    ((400L - k + masks) << 53) + (d.toLong + m) + sign
  }

  // Supports any numbers, including zeros, non-finite and subnormal ones, and powers of 2
  @noinline
  private def fromAnyFloatLiteral(x: Float): Long = {
    val absX = Math.abs(x.toDouble)
    if (absX == 0.0 || !(absX <= 3.4028234663852886E38)) fromAnyDouble(x.toDouble, 6) // RoundingMode.HALF_EVEN
    else {
      val sign = (java.lang.Float.floatToRawIntBits(x) & 0x80000000).toLong << 32
      // Scales to 6 digits, or less by 1, see comments in `fromDouble`. Only one number of up to 6 digits can be rounded to normal
      // floats, and 9 digits are always enough
      var k = 5 - Math.multiplyHigh(java.lang.Double.doubleToRawLongBits(absX) - 0x3FEE8DB800000000L, 1233L).toInt
      if (absX < 1.1754943508222875E-38) k -= 5 // less digits can be enough for subnormal floats
      var m = 0
      while ({
        val j = (k << 1) + 128
        val pow10 = preciseDoublePow10s(j & 254)
        val p = absX * pow10
        m = p.toInt
        val r = productError(absX, pow10, p) + preciseDoublePow10s(j & 254 | 1) * absX + (p - m.toDouble)
        if (r > 0.5 || r == 0.5 && (m & 1) != 0) m += 1
        val f = positiveToFloat(m.toLong, 64 - k << 1)
        k += 1
        f.toDouble != absX
      }) ()
      pack(sign, m.toLong, 399 - k)
    }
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
    val logBits = java.lang.Double.doubleToRawLongBits(m.toDouble) + (s.toLong << 52) // are bits of normal numbers or their extrapolation
    var k = 15 - Math.multiplyHigh(logBits - 0x3FEE8DB800000000L, 1233L).toInt // from -293 to 339, or differs by 1
    var q, r = 0L
    while ({
      val j = (k + 304) / 19 - 16
      val pow10 = pow10s(k - j * 19)
      val hi = Math.multiplyHigh(m, pow10)
      val lo = m * pow10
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
      val low = (PlatformAccess.unsignedMultiplyHigh2(h, pl) >>> 2) + (PlatformAccess.unsignedMultiplyHigh2(ph, l) >>> 2) + (h * ph >>> 2) + 4L
      val high = PlatformAccess.unsignedMultiplyHigh1(h, ph) + (low >>> 62)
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
    packRounded(sign, roundQuotient(sign, q, r, 4L, rm), 398 - k)
  }

  private def fromAnyBigDecimal(x: BigDecimal, rm: Int): Decimal64 = {
    val e = 398 - x.scale // using of a value for `x.scale` here is slower with HotSpot JVMs
    if (x.precision <= 16 && Integer.compareUnsigned(e, 767) <= 0) { // can be stored as is
      val u = x.scaleByPowerOfTen(x.scale).longValue // avoids allocation of `BigInteger` on JVM by `x.unscaledValue`
      packInput(u & 0x8000000000000000L, Math.abs(u), e)
    } else round(x, rm)
  }

  // Rounds off up to 64 digits when exponents are far enough from their limits, so overflow and underflow are not possible
  @noinline
  private def round(x: BigDecimal, rm: Int): Decimal64 = {
    val digits = x.precision - 16
    val scale = x.scale
    var e = 398 - scale
    if (digits <= 0 || digits > 64 || Integer.compareUnsigned(e, 700) > 0) roundExtreme(x, rm)
    else if (digits < 3) {
      val u = x.scaleByPowerOfTen(scale).longValue
      fromLargeSignificand(u & 0x8000000000000000L, Math.abs(u), e, rm)
    } else {
      val m =
        if (digits > 18) roundBig(x, digits, rm)
        else round(x.unscaledValue, digits, rm)
      e += digits
      packInput(x.signum & 0x8000000000000000L, m, e)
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
            val m = Math.abs(x.scaleByPowerOfTen(scale).longValue)
            if (digits <= 0) powerOf10(-digits) * m
            else roundDigits(sign, m, digits, rm)
          }
        packInput(sign, m, e.toInt)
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
        // The reciprocal is a product of reciprocals for up to 31 digits and for the rest of them that is a multiple of 32
        val r1 = reciprocalOf10(digits)
        val r2 = bigReciprocals(digits >> 5)
        val r = Math.multiplyHigh(r1, r2)
        val n = java.lang.Long.numberOfLeadingZeros(r) - 1
        // The quotient multiplied by 2^s and rounded down, the error is less than 3.5
        val q = Math.multiplyHigh(m, r << n | r1 * r2 >>> -n)
        val half = 1L << s - 1
        val rest = (half << 1) - 1L & q
        if (rm > 3) { // RoundingMode.HALF_UP, RoundingMode.HALF_DOWN, or RoundingMode.HALF_EVEN
          if (java.lang.Long.compareUnsigned(half - rest, 3L) > 0) return q + half >>> s
        } else if (Math.abs(rest - half) < half - 4L) { // isn't close to an integer
          return roundRemainder(x.signum & 0x8000000000000000L, q >>> s, 1L, 4L, rm)
        }
      }
    }
    val scale = x.scale - digits
    var mode = rm
    if (rm == 7) mode = 6 // RoundingMode.UNNECESSARY is replaced by RoundingMode.HALF_EVEN
    val rounded = x.setScale(scale, RoundingMode.valueOf(mode))
    if (rm == 7 && rounded.compareTo(x) != 0) roundingError() // RoundingMode.UNNECESSARY
    Math.abs(rounded.scaleByPowerOfTen(scale).longValue)
  }

  // Avoids slow division of `BigInteger` values
  @noinline
  private def round(x: BigInteger, digits: Int, rm: Int): Long = {
    val pow10 = powerOf10(digits)
    // The error of the estimated quotient is less than 4, so after subtraction of 3 it isn't greater than the exact one
    val q = (Math.abs(x.doubleValue) / pow10.toDouble).toLong - 3L
    var m = x.longValue
    if (x.signum < 0) m = -m
    val r = m - q * pow10 // less than 7 * 10^18, exact in spite of overflows
    val dq = r / pow10 // up to 6, CPUs divide faster when quotients are small
    roundRemainder(x.signum & 0x8000000000000000L, q + dq, r - dq * pow10, pow10, rm)
  }

  // Rounds off from 1 to 18 digits
  @noinline
  private def roundDigits(sign: Long, m: Long, digits: Int, rm: Int): Long = {
    val pow10 = powerOf10(digits)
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

  private[decimal64] inline def powerOf10(inline i: Int): Long = pow10s(i & 31)

  private inline def reciprocalOf10(inline i: Int): Long = reciprocals(i & 31)

  // Operations, except conversions to strings, are split to methods that don't exceed the limit of the bytecode size for
  // inlining on JVM

  // Returns a number that has the same sign as the exact difference of numeric values, or NaN if any argument is NaN
  private def difference(x: Long, y: Long): Double = {
    val significandMask = 0x1FFFFFFFFFFFFFL
    val largeMask = 0x6000000000000000L
    val infinity = 0x7800000000000000L
    var maxError = -1.0 // no errors when both significands are less than 2^53
    var m1 = x & significandMask
    var m2 = y & significandMask
    var offset1, offset2 = 53
    if (((x & largeMask) != largeMask || {
      m1 = largeSignificand(x)
      offset1 = 51
      maxError = 8.0
      (x & infinity) != infinity
    }) && ((y & largeMask) != largeMask || {
      m2 = largeSignificand(y)
      offset2 = 51
      maxError = 8.0
      (y & infinity) != infinity
    })) {
      val s1 = x >> 63
      val s2 = y >> 63
      val exponentMask = 0x3FFL
      val de = (x >>> offset1 & exponentMask) - (y >>> offset2 & exponentMask)
      alignedSum((m1 ^ s1) - s1, s2 - (m2 ^ s2), de, maxError)
    } else nonFiniteDifference(x, y)
  }

  // Returns a number that has the same sign as the exact sum of signed significands, where the first one has the exponent greater
  // by `de` (can be negative). The significand with the greater exponent is scaled by up to 10^16, that is enough to exceed any
  // other one. Significands that are less than 2^53 are exact as doubles, so rounding of products that exceed 2^53 cannot change
  // the sign, otherwise values that aren't greater than `maxError` are recalculated
  private def alignedSum(significand1: Long, significand2: Long, de: Long, maxError: Double): Double = {
    var m1 = significand1
    var m2 = significand2
    val dm = (m1 ^ m2) & (de >> 63) // branchless swap to have the greater exponent in the first argument
    m1 ^= dm
    m2 ^= dm
    val pow10 = powerOf10(Math.min(Math.abs(de.toInt), 16))
    var d = pow10.toDouble * m1.toDouble + m2.toDouble
    if (Math.abs(d) <= maxError) d = (pow10 * m1 + m2).toDouble // the product is less than 2^54 here
    d
  }

  // Canonizes the product that is less than 2^52, where `se` is its sign and exponent in their places. See comments in `packRounded`
  private def packProduct(se: Long, m: Long): Long = {
    val q2 = java.lang.Long.rotateRight(m * -8116567392432202711L, 2)
    if ((q2 & 0xFFFC000000000000L) == 0L) removeZerosOfProduct(se, m, q2)
    else {
      val q1 = java.lang.Long.rotateRight(m * -3689348814741910323L, 1)
      // The difference is added only for numbers that are divisible by 10, including the increment of the exponent
      (q1 - m + 0x20000000000000L & (q1 >>> 50) - 1L >> 63) + (m + se)
    }
  }

  private def removeZerosOfProduct(se: Long, m: Long, q: Long): Long =
    if (m == 0L) 0x31C0000000000000L
    else removeTrailingZeros(se & 0x8000000000000000L, q, ((se >>> 53).toInt & 0x3FF) + 2)

  // Multiplies non-finite values or values with significands that are not less than 2^53
  private def multiplyLarge(x: Long, y: Long): Long = {
    val significandMask = 0x1FFFFFFFFFFFFFL
    val largeMask = 0x6000000000000000L
    val infinity = 0x7800000000000000L
    var m1 = x & significandMask
    var m2 = y & significandMask
    var offset1, offset2 = 53
    if (((x & largeMask) != largeMask || {
      m1 = largeSignificand(x)
      offset1 = 51
      (x & infinity) != infinity
    }) && ((y & largeMask) != largeMask || {
      m2 = largeSignificand(y)
      offset2 = 51
      (y & infinity) != infinity
    })) {
      multiplySignificands((x ^ y) & 0x8000000000000000L, m1, m2,
        ((x >>> offset1).toInt & 0x3FF) + ((y >>> offset2).toInt & 0x3FF) - 398)
    } else multiplyNonFinite(x, y)
  }

  private def multiplySignificands(sign: Long, m1: Long, m2: Long, e: Int): Long = {
    val s1 = java.lang.Long.numberOfLeadingZeros(m1) - 1
    val s2 = java.lang.Long.numberOfLeadingZeros(m2) - 1
    val s = s1 + s2 // the product is less than 2^(126 - s)
    val m = m1 * m2
    if (s >= 73 && Integer.compareUnsigned(e, 750) <= 0) { // the same as `pack`, but for products that are less than 2^53
      val q = java.lang.Long.rotateRight(m * -3689348814741910323L, 1)
      if ((q & 0xFFFC000000000000L) != 0L) e.toLong << 53 | m | sign
      else if (m == 0L) 0x31C0000000000000L
      else {
        var m3 = q
        var e3 = e + 1
        if ((q & 0xFFL) == 0L) { // can be divisible by 10^8 only if is divisible by 2^8
          val q8 = java.lang.Long.rotateRight(q * -4078282918271054303L, 8)
          if ((q8 & 0xFFFFFFE000000000L) == 0L) {
            m3 = q8
            e3 += 8
          }
        }
        removeUpTo7TrailingZeros(sign, m3, e3)
      }
    } else if (s >= 62 && java.lang.Long.compareUnsigned(m, 9999999999999999L) <= 0) pack(sign, m, e)
    else roundProduct(sign, m1 << s1, m2 << s2, s, m, e)
  }

  // Rounds the product, where `x` and `y` are significands shifted left by `s` bits in total up to the 62-nd bit, and `lo`
  // is the low 64 bits of the product of the original significands
  private def roundProduct(sign: Long, x: Long, y: Long, s: Int, lo: Long, e: Int): Long = {
    val hi = Math.multiplyHigh(x, y)
    val d = (extraDigitCounts(s & 63) + (hi >>> 4) >>> 58).toInt // number of digits to round, from 1 to 16
    // Rounding to nearest of the quotient, which is estimated by 2 units (more than its error) greater, gives either
    // the right result or the next one, then the exact remainder (in spite of overflows) selects from them
    val q = ((Math.multiplyHigh(hi, reciprocalOf10(d)) + 2L) >>> ((d * 217706 >>> 16) + s - 66)) + 1L >>> 1
    val pow10 = powerOf10(d)
    val r = lo - q * pow10
    val ed = e + d
    if (ed < 0) underflow(sign, (r >> 63) + q, r, ed)
    else packRounded(sign, ((r << 1) + pow10 - (q & 1L) >> 63) + q, ed)
  }

  private def divideSignificands(sign: Long, m1: Long, m2: Long, exponent: Int): Long = {
    val inv = 1.0 / m2.toDouble // the only division
    val ratio = m1.toDouble * inv
    // Is decreased by 6 units in the last place, so in spite of the error of the ratio it is scaled to 10^15 at least, but
    // can slightly exceed 10^16
    val bits = java.lang.Double.doubleToRawLongBits(ratio) - 6L
    val k = (powersForDoubles((bits >>> 52).toInt - 959) - bits >> 53).toInt // from 0 to 32
    // The error of the estimated quotient is less than 8, so after subtraction of 8 it isn't greater than the exact one
    val q0 = (preciseDoublePow10s((k << 1) + 128) * ratio).toLong - 8L
    val r0 = pow10s(k) * m1 - q0 * m2 // not greater than 17 * m2, exact in spite of overflows
    // Gives either the right correction or the next one, then the exact remainder selects from them
    val dq = (r0.toDouble * inv + 0.5000001).toInt
    val q = q0 + dq
    val r = r0 - dq * m2
    val e = exponent - k
    if (e < 0 || q > 10000000000000000L) divideSlow(sign, (r >> 63) + q, r, e)
    else packRounded(sign, ((r << 1) + m2 - (q & 1L) >> 63) + q, e) // `(r << 1) + m2` is a single instruction on ARM64
  }

  // Handles underflows and quotients that slightly exceed 10^16
  @noinline
  private def divideSlow(sign: Long, m: Long, remainder: Long, e: Int): Long =
    if (e < 0) underflow(sign, m, remainder, e)
    else pack(sign, roundDigits(m, remainder, 1), e + 1)

  // Significands are scaled to have 31 or 32 digits and an even exponent, so their roots are in the range from 10^15 to 10^16.
  // Roots are never ties and are rounded before removing of trailing zeros
  private def sqrtFinite(m: Long, e: Int): Long = {
    val digits = (digitCounts(java.lang.Long.numberOfLeadingZeros(m)) + m >>> 58).toInt
    val k = (e + digits + 1 & 1) + 31 - digits // from 15 to 31
    val x = preciseDoublePow10s((k << 1) + 128) * m.toDouble
    val n = powerOf10(k) * m // the lowest 64 bits of the scaled significand
    // The error of the estimated root is less than 2.2, so after dropping of its fraction and subtraction of 3 it is always less
    // than the exact one, but not more than by 6.2
    val q0 = Math.sqrt(x).toLong - 3L
    val r0 = n - q0 * q0 // is less than 1.3 * 10^17, exact in spite of overflows
    // The approximation of `0.5 / Math.sqrt(x)` with the relative error up to 3.5% doesn't wait for the square root and replaces
    // the division. Gives either the right correction or the next one, then the exact remainder selects from them
    val inv = java.lang.Double.longBitsToDouble(0x5FD6EB50C7B537A9L - (java.lang.Double.doubleToRawLongBits(x) >>> 1))
    val q = (r0.toDouble * inv + 0.72).toInt + q0
    val r = n - q * q
    if ((e & 1 | r) == 0L) packExactRoot(q, k, e)
    else packRounded(0L, (r + q - 1L >> 63) + q, e - k + 398 >> 1)
  }

  // Requires an even exponent, so the significand has no trailing zeros (they are possible for the maximal exponent only, that is
  // odd), and the exact root has no other ones than `k / 2` that are added by scaling
  private def packExactRoot(q: Long, k: Int, e: Int): Long =
    (e + 398 >> 1).toLong << 53 | (preciseDoublePow10s(128 - k) * q.toDouble + 0.5).toLong

  // Requires a negative value or zero
  private def sqrtNonPositive(m: Long): Long =
    if (m == 0L) 0x31C0000000000000L
    else 0x7C00000000000000L

  @noinline
  private def sqrtNonFinite(x: Long): Long = {
    var z = x
    if (z != 0x7800000000000000L) z = 0x7C00000000000000L
    z
  }

  // Remainders are exact because they are less than the divisor and not greater than the dividend by the absolute value
  private def remainder(sign: Long, m1: Long, m2: Long, e1: Int, e2: Int): Long = {
    val de = e1 - e2
    if (de > 18) remainderFar(sign, m1, m2, de, e2, 1.0 / m2.toDouble)
    else {
      // Branchless scaling of the divisor when it has the greater exponent, any divisor that is greater than the dividend can be
      // used for a greater scaled one
      val k = de & ~(de >> 31)
      val j = Math.min(k - de, 17)
      val scale = powerOf10(j)
      val large = java.lang.Double.doubleToRawLongBits(1.1E16 - scale.toDouble * m2.toDouble) >> 63
      val d = scale * m2 & ~large | 20000000000000000L & large
      val inv = 1.0 / d.toDouble // the only division
      val pow10 = powerOf10(k)
      val e = Math.min(e1, e2)
      val q = pow10.toDouble * m1.toDouble * inv // the estimated quotient
      if (q > 9.0E18) remainderFar(sign, m1, d, k, e, inv)
      else {
        val r = reduceModulo(m1 * pow10, q, d, inv)
        pack(sign, (r >> 63 & d) + r, e)
      }
    }
  }

  // Supports any difference of exponents, reduces it by 15 per iteration, or uses exponentiation by squaring for great ones
  @noinline
  private def remainderFar(sign: Long, m: Long, d: Long, de: Int, e: Int, inv: Double): Long = pack(sign, remainderOf(m, d, de, inv), e)

  // Returns the remainder of `m * 10^de / d`, requires a difference of exponents that is not negative and the reciprocal of `d`
  private def remainderOf(m: Long, d: Long, de: Int, inv: Double): Long = {
    var r = m
    var n = de
    if (m.toDouble * inv > 9.0) r = multiplyModulo(m, 1L, d, inv)
    if (n > 144) {
      var p = multiplyModulo(1000000000000000000L, 1L, d, inv)
      var i = n / 18
      n -= i * 18
      while (i != 0) {
        if ((i & 1) != 0) r = multiplyModulo(r, p, d, inv)
        p = multiplyModulo(p, p, d, inv)
        i >>= 1
      }
    } else {
      while (n > 17) {
        // Isn't corrected as in `multiplyModulo` because errors of estimated quotients are not accumulated: the absolute value is
        // less than 2.3 * 10^16 and 6 * d
        r = r * 1000000000000000L - (r.toDouble * 1.0E15 * inv).toLong * d
        n -= 15
      }
    }
    r = multiplyModulo(r, powerOf10(n), d, inv)
    (r >> 63 & d) + r
  }

  // Returns the remainder of `x * y / d` that is rounded to nearest, so can be negative, but its absolute value is less than `d`.
  // Requires absolute values that are not greater than 2 * 10^16 for `d`, 10^34 for the product, and 9 * 10^18 for the quotient
  @inline
  private def multiplyModulo(x: Long, y: Long, d: Long, inv: Double): Long = reduceModulo(x * y, y.toDouble * x.toDouble * inv, d, inv)

  // Requires the product modulo 2^64 and its estimated quotient
  private inline def reduceModulo(product: Long, quotient: Double, d: Long, inv: Double): Long = {
    // The relative error of the estimated quotient is less than 2^-50.6, so the remainder is less than 2^63 and is exact in
    // spite of overflows, while its quotient is less than 2^13
    val r = product - quotient.toLong * d
    r - ((r.toDouble * inv + 8192.5).toLong - 8192L) * d
  }

  // Returns the least value, or the greatest one if `inversion` is -1. Has no branches because results of comparison are hard to
  // predict
  private def select(x: Long, y: Long, inversion: Long): Long = {
    val d = difference(x, y)
    if (d != d) 0x7C00000000000000L
    else canonizeZero((x ^ y) & (lessMask(d) ^ inversion) ^ y)
  }

  // Replaces `0L` bits that fill new arrays
  private inline def canonizeZero(x: Long): Long = {
    var z = x
    if (z == 0L) z = 0x31C0000000000000L
    z
  }

  // Returns -1 if the provided difference is negative, or 0 otherwise. Doesn't support NaNs
  private inline def lessMask(d: Double): Long = java.lang.Double.doubleToRawLongBits(d) >> 63

  // Requires decoded arguments. Has no branches for selection of the result because they are hard to predict
  private def clampFinite(x: Long, min: Long, max: Long, m: Long, m1: Long, m2: Long, e: Long, e1: Long, e2: Long): Long = {
    val s = x >> 63
    val s1 = min >> 63
    val s2 = max >> 63
    val signedM = (m ^ s) - s
    val negatedM1 = s1 - (m1 ^ s1)
    val signedM2 = (m2 ^ s2) - s2
    val maxError = 8.0
    if (alignedSum(signedM2, negatedM1, e2 - e1, maxError) < 0.0) illegalRangeError()
    val z = (x ^ min) & lessMask(alignedSum(signedM, negatedM1, e - e1, maxError)) ^ x
    canonizeZero((z ^ max) & lessMask(alignedSum(signedM2, -signedM, e2 - e, maxError)) ^ z)
  }

  // Requires at least one non-finite argument
  @noinline
  private def clampNonFinite(x: Long, min: Long, max: Long): Decimal64 = {
    val nan = 0x7C00000000000000L
    var z = nan
    if (x != nan && min != nan && max != nan) {
      if (difference(min, max) > 0.0) illegalRangeError()
      z = Decimal64.min(Decimal64.max(x)(min))(max)
    }
    z
  }

  // Requires a non-negative number and up to 18 digits to add
  private def scaleUpExact(m: Long, digits: Int): Long = {
    val pow10 = powerOf10(digits)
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

  private def parse(s: String, rm: Int): Decimal64 = {
    val bs = PlatformAccess.latin1Bytes(s)
    if (bs eq null) parseChars(s, rm)
    else if (bs.length > 12) parseLongBytes(s, bs, rm)
    else parseShortBytes(s, bs, rm)
  }

  // Requires up to 12 characters. Parses digits one by one, that is faster for short numbers
  private def parseShortBytes(s: String, bs: Array[Byte], rm: Int): Decimal64 = {
    val len = bs.length
    if (len == 0) numberFormatError()
    var ch: Int = bs(0)
    var sign = 0L
    var pos = 0
    if (ch == '-' && {
      sign = 0x8000000000000000L
      true
    } || ch == '+') pos = 1
    val from = pos
    var m = 0L
    while (pos < len && {
      ch = bs(pos) - '0'
      Integer.compareUnsigned(ch, 10) < 0
    }) {
      m = m * 10L + ch
      pos += 1
    }
    var count = pos - from
    var scale = 0
    if (pos < len && ch == -2) { // '.' - '0'
      pos += 1
      val dot = pos
      while (pos < len && {
        ch = bs(pos) - '0'
        Integer.compareUnsigned(ch, 10) < 0
      }) {
        m = m * 10L + ch
        pos += 1
      }
      scale = pos - dot
      count += scale
    }
    if (count == 0) parseNonFinite(s, from, sign)
    else {
      // fails if the rest doesn't start with 'e' or 'E', so on any illegal character or the second point too
      if (pos < len) scale = Math.max(Math.min(scale - parseExponent(s, pos), 2147483647L), -2147483648L).toInt
      fromSignificand(sign, m, scale, rm)
    }
  }

  // Requires more than 12 characters. A fast path for up to 18 digits of the significand, so they cannot overflow. Parses up to 8
  // digits at once
  private def parseLongBytes(s: String, bs: Array[Byte], rm: Int): Decimal64 = {
    val pow10 = 100000000L
    val len = bs.length
    val ch = bs(0)
    var sign = 0L
    var pos = 0
    if (ch == '-' && {
      sign = 0x8000000000000000L
      true
    } || ch == '+') pos = 1
    val from = pos
    var w = digitsFrom(bs, pos)
    var mask = nonDigits(w)
    var m = 0L
    while (mask == 0L && pos < 16) {
      m = to8DigitNumber(w) + m * pow10
      pos += 8
      w = digitsFrom(bs, pos)
      mask = nonDigits(w)
    }
    var tz = java.lang.Long.numberOfTrailingZeros(mask)
    var n = tz >> 3 // is 8 only if there are too many digits
    m = to8DigitNumber(w << 8 << ~tz) + m * powerOf10(n) // only the lowest 6 bits of `~tz` are used: 56 - n * 8
    pos += n
    var count = pos - from
    var scale = 0
    if (pos < len && bs(pos) == '.') {
      pos += 1
      val dot = pos
      w = digitsFrom(bs, pos)
      mask = nonDigits(w)
      while (mask == 0L && pos < 24) {
        m = to8DigitNumber(w) + m * pow10
        pos += 8
        w = digitsFrom(bs, pos)
        mask = nonDigits(w)
      }
      tz = java.lang.Long.numberOfTrailingZeros(mask)
      n = tz >> 3
      m = to8DigitNumber(w << 8 << ~tz) + m * powerOf10(n)
      pos += n
      scale = pos - dot
      count += scale
    }
    if (count > 18) parseChars(s, rm)
    else if (count == 0) parseNonFinite(s, from, sign)
    else {
      // fails if the rest doesn't start with 'e' or 'E', so on any illegal character or the second point too
      if (pos < len) scale = Math.max(Math.min(scale - parseExponent(s, bs, pos), 2147483647L), -2147483648L).toInt
      fromSignificand(sign, m, scale, rm)
    }
  }

  // Requires at least 8 bytes. Returns up to 8 bytes from the position that isn't greater than the length, where '0'..'9' are
  // replaced by 0..9, and bytes after the end are replaced by 0x30
  private def digitsFrom(bs: Array[Byte], pos: Int): Long = {
    val last = bs.length - 8
    var w = 0L
    if (last >= pos) w = PlatformAccess.getLong(bs, pos)
    else w = PlatformAccess.getLong(bs, last) >>> 8 >>> (pos - last - 1 << 3)
    w ^ 0x3030303030303030L
  }

  // The lowest set bit is the highest bit of the first byte that isn't 0..9
  private inline def nonDigits(w: Long): Long = (w + 0x7676767676767676L | w) & 0x8080808080808080L

  // Requires bytes from 0 to 9, the first digit is in the lowest byte. Based on the fast parsing of numbers by 8-byte words:
  // https://github.com/wrandelshofer/FastDoubleParser
  private inline def to8DigitNumber(w: Long): Long =
    ((w * 2561 >>> 8 & 0xFF00FF00FF00FFL) * 6553601 >>> 16 & 0xFFFF0000FFFFL) * 42949672960001L >>> 32

  // Supports any strings, including illegal ones and ones with more than 18 digits
  @noinline
  private def parseChars(s: String, rm: Int): Decimal64 = {
    val len = s.length
    if (len == 0) numberFormatError()
    var ch: Int = s.charAt(0)
    var sign = 0L
    var pos = 0
    if (ch == '-' && {
      sign = 0x8000000000000000L
      true
    } || ch == '+') pos = 1
    val from = pos
    val to = Math.min(from + 18, len)
    var m = 0L
    while (pos < to && {
      ch = s.charAt(pos) - '0'
      Integer.compareUnsigned(ch, 10) < 0
    }) {
      m = m * 10L + ch
      pos += 1
    }
    var count = pos - from
    var scale = 0
    if (pos < to && ch == -2) { // '.' - '0'
      pos += 1
      val dot = pos
      while (pos < to && {
        ch = s.charAt(pos) - '0'
        Integer.compareUnsigned(ch, 10) < 0
      }) {
        m = m * 10L + ch
        pos += 1
      }
      scale = pos - dot
      count += scale
    }
    if (pos == to && len > to && s.charAt(pos) < ':') parseLong(s, pos, scale, m, sign, rm) // can have more digits or the point
    else if (count == 0) parseNonFinite(s, from, sign)
    else {
      // fails if the rest doesn't start with 'e' or 'E', so on any illegal character or the second point too
      if (pos < len) scale = Math.max(Math.min(scale - parseExponent(s, pos), 2147483647L), -2147483648L).toInt
      fromSignificand(sign, m, scale, rm)
    }
  }

  // Continues parsing of the significand, keeps up to 18 significant digits. The last of them is made odd if any of dropped
  // digits isn't 0, that doesn't affect rounding because 2 digits are rounded off at least
  @noinline
  private def parseLong(s: String, from: Int, fractionalDigits: Int, significand: Long, sign: Long, rm: Int): Decimal64 = {
    val len = s.length
    var pos = from
    var dot = -1 // the position after the point
    if (fractionalDigits > 0 || s.charAt(pos - 1) == '.') dot = pos - fractionalDigits
    var m = significand
    var ch, dropped = 0
    var sticky = 0L
    while (pos < len && {
      ch = s.charAt(pos)
      ch >= '0' && ch <= '9' || ch == '.' && dot < 0
    }) {
      pos += 1
      if (ch == '.') dot = pos
      else if (m < 100000000000000000L) m = m * 10L + (ch - '0')
      else {
        dropped += 1
        if (ch != '0') sticky = 1L
      }
    }
    var scale = -dropped.toLong
    if (dot >= 0) scale += pos - dot
    if (pos < len) scale -= parseExponent(s, pos)
    fromSignificand(sign, m | sticky, Math.max(Math.min(scale, 2147483647L), -2147483648L).toInt, rm)
  }

  // A fast path for legal exponents with up to 7 digits
  private def parseExponent(s: String, bs: Array[Byte], pos: Int): Long = {
    val zeros = 0x3030303030303030L
    val w = digitsFrom(bs, pos) ^ zeros
    val sign = (w >>> 8).toInt & 0xFF
    var from = 1
    if (sign == '-' || sign == '+') from = 2
    val x = w >>> (from << 3) ^ zeros
    val tz = java.lang.Long.numberOfTrailingZeros(nonDigits(x))
    val n = tz >> 3
    if ((w & 0xDF) != 'E' || n == 0 || pos + from + n != bs.length) return parseExponent(s, pos)
    var e = to8DigitNumber(x << 8 << ~tz)
    if (sign == '-') e = -e
    e
  }

  private def parseExponent(s: String, from: Int): Long = {
    val len = s.length
    var pos = from
    var ch = s.charAt(pos)
    pos += 1
    if (ch != 'e' && ch != 'E' || pos == len) numberFormatError()
    ch = s.charAt(pos)
    val isNeg = ch == '-'
    if (isNeg || ch == '+') pos += 1
    if (pos == len) numberFormatError()
    var e = 0L
    while (pos < len) {
      ch = s.charAt(pos)
      if (ch < '0' || ch > '9') numberFormatError()
      if (e < 100000000000L) e = e * 10L + (ch - '0') // greater exponents give the same results for strings of any length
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
    if (x == 0x7C00000000000000L) "NaN"
    else if (x < 0L) "-Infinity"
    else "Infinity"

  // Requires finite values
  private[decimal64] def finiteSignificand(x: Long): Long =
    if ((x & 0x6000000000000000L) == 0x6000000000000000L) largeSignificand(x)
    else x & 0x1FFFFFFFFFFFFFL

  // Requires finite values
  private[decimal64] def finiteScale(x: Long): Int = {
    var offset = 53
    if ((x & 0x6000000000000000L) == 0x6000000000000000L) offset = 51
    398 - ((x >>> offset).toInt & 0x3FF)
  }

  // Requires non-negative values that are less than 2^54, returns 1 for zero. Is an adoption of a trick from Daniel Lemire's blog:
  // https://lemire.me/blog/2021/06/03/computing-the-number-of-digits-of-an-integer-even-faster/
  private[decimal64] def digitCount(m: Long): Int = (digitCounts(java.lang.Long.numberOfLeadingZeros(m)) + m >> 58).toInt

  // Returns a pair of ASCII digits, the first one is in the lowest byte
  private[decimal64] inline def twoDigits(x: Int): Int = digitPairs(x)

  // Requires the position of the first digit: 1 for negative numbers, or 0 for others, and the number of digits
  private def toPlain(pos: Int, m: Long, scale: Int, len: Int): String = {
    var q0 = m.toInt
    var d2 = 0L // the last 8 digits if there are more than 8 digits
    if (m >= 100000000L) { // split to the high part (up to 8 digits) and the last 8 digits
      val q = Math.multiplyHigh(m, 6189700196426901375L) >>> 25 // divide a positive long by 100000000
      q0 = q.toInt
      d2 = to8Digits(m - q * 100000000L)
    }
    // move digits to the first word, only the lowest 6 bits of shift distances are used
    val d1 = d2 << (len - 1 << 3) << 8 | toDigits(q0)
    d2 >>>= -(len << 3)
    if (scale == 0) newString(pos, len, d1, d2, 0L)
    else {
      val exp = ~scale + len
      if (scale < 0 || exp < -6) toPaddedPlain(pos, d1, d2, len, scale)
      else if (exp < 0) { // from 1 to 6 zeros before digits
        val s = 1 - exp << 3
        newString(pos, 1 - exp + len, d1 << s | 0x3030303030302E30L & ~(-1L << s), d2 << s | d1 >>> -s, d2 >>> -s)
      } else {
        val bs = new Array[Byte](pos + len + 1)
        bs(0) = '-' // is overwritten by the first digit for non-negative numbers
        setCharsWithPoint(bs, pos, len, exp + 1, '.', d1, d2)
        PlatformAccess.newLatin1String(bs)
      }
    }
  }

  // Supports numbers with zeros after the significand or with more than 5 zeros between it and the decimal point
  @noinline
  private def toPaddedPlain(pos: Int, d1: Long, d2: Long, len: Int, scale: Int): String = {
    var from = pos
    var to = pos + len - scale
    if (scale > 0) {
      to = scale + 2 + pos
      from = to - len
    }
    val bs = new Array[Byte](to)
    java.util.Arrays.fill(bs, '0'.toByte)
    bs(0) = '-' // is overwritten by the first digit for non-negative numbers
    if (scale > 0) {
      bs(pos) = '0'
      bs(pos + 1) = '.'
    }
    setChars(bs, from, len, d1, d2, 0L)
    PlatformAccess.newLatin1String(bs)
  }

  // Requires the position of the first digit: 1 for negative numbers, or 0 for others, and the number of digits
  private def toScientific(pos: Int, m: Long, scale: Int, len: Int): String = {
    var q0 = m.toInt
    var d2 = 0L // the last 8 digits if there are more than 8 digits
    if (m >= 100000000L) { // split to the high part (up to 8 digits) and the last 8 digits
      val q = Math.multiplyHigh(m, 6189700196426901375L) >>> 25 // divide a positive long by 100000000
      q0 = q.toInt
      d2 = to8Digits(m - q * 100000000L)
    }
    val exp = ~scale + len
    val signMask = exp >> 31
    val absExp = (exp ^ signMask) - signMask
    var w = 0x2B45L - (signMask << 9) // "E+" or "E-"
    var n = 3
    if (absExp < 10) w |= absExp + '0' << 16
    else if (absExp < 100) {
      w |= digitPairs(absExp) << 16
      n = 4
    } else {
      val q = absExp * 41 >>> 12 // divide a small positive int by 100
      w |= digitPairs(absExp - q * 100).toLong << 24 | q + '0' << 16
      n = 5
    }
    // move digits to the first word, only the lowest 6 bits of shift distances are used
    newScientificString(pos, len, '.', d2 << (len - 1 << 3) << 8 | toDigits(q0), d2 >>> -(len << 3), n, w)
  }

  // Requires 1 for negative numbers or 0 for others, from 1 to 16 digits in lowest bytes of `d1` and `d2`, zeros in other bytes, and
  // the exponent with `n` characters. The point is added after the first digit if there are others
  private[decimal64] def newScientificString(pos: Int, len: Int, point: Int, d1: Long, d2: Long, n: Int, exponent: Long): String =
    if (len == 1) newString(pos, n + 1, exponent << 8 | d1, 0L, 0L)
    else {
      var w1 = (d1 & 0xFFFFFFFFFFFFFF00L) << 8 | point << 8 | d1 & 0xFF
      var w2 = d2 << 8 | d1 >>> 56
      var w3 = d2 >>> 56
      val s = len + 1 << 3 // only the lowest 6 bits are used for shifts
      if (len < 7) {
        w1 |= exponent << s
        w2 = exponent >>> -s
      } else if (len < 15) {
        w2 |= exponent << s
        w3 = exponent >>> 1 >>> ~s
      } else w3 |= exponent << s
      newString(pos, len + 1 + n, w1, w2, w3)
    }

  // Requires from 2 to 16 digits in lowest bytes of `d1` and `d2`, and from 1 to 15 digits before the point
  private[decimal64] def setCharsWithPoint(bs: Array[Byte], pos: Int, len: Int, dot: Int, point: Int, d1: Long, d2: Long): Unit = {
    val s = dot << 3 // only the lowest 6 bits are used for shifts
    val mask = -1L << s
    val p = point.toLong << s
    var w1 = d1
    var w2 = (d2 & mask) << 8 | d2 & ~mask | p
    if (dot < 8) {
      w1 = (d1 & mask) << 8 | d1 & ~mask | p
      w2 = d2 << 8 | d1 >>> 56
    }
    setChars(bs, pos, len + 1, w1, w2, d2 >>> 56)
  }

  // Requires 1 for negative numbers or 0 for others, and from 1 to 24 ASCII characters in lowest bytes of words
  private def newString(pos: Int, len: Int, w1: Long, w2: Long, w3: Long): String = {
    val bs = new Array[Byte](pos + len)
    bs(0) = '-' // is overwritten by the first character for non-negative numbers
    setChars(bs, pos, len, w1, w2, w3)
    PlatformAccess.newLatin1String(bs)
  }

  // Requires from 1 to 24 characters in lowest bytes of words. Writes the last word at first, its extra lowest bytes are overwritten by the next writes
  private[decimal64] def setChars(bs: Array[Byte], pos: Int, len: Int, w1: Long, w2: Long, w3: Long): Unit = {
    val end = pos + len
    val s = len << 3 // only the lowest 6 bits are used for shifts of `Long` values
    if (len > 16) {
      PlatformAccess.setLong(bs, end - 8, w3 << -s)
      PlatformAccess.setLong(bs, pos + 8, w2)
      PlatformAccess.setLong(bs, pos, w1)
    } else if (len > 7) {
      PlatformAccess.setLong(bs, end - 8, w2 << -s)
      PlatformAccess.setLong(bs, pos, w1)
    } else if (len > 3) {
      PlatformAccess.setInt(bs, end - 4, (w1 >>> (s - 32)).toInt)
      PlatformAccess.setInt(bs, pos, w1.toInt)
    } else {
      bs(end - 1) = (w1 >>> (s - 8)).toByte
      bs((len >> 1) + pos) = (w1 >>> (len >> 1 << 3)).toByte
      bs(pos) = w1.toByte
    }
  }

  // Returns up to 8 digits without leading zeros, the first one is in the lowest byte
  private def toDigits(x: Int): Long = {
    val ds = digitPairs
    if (x < 100) {
      if (x < 10) x | '0'
      else ds(x)
    } else if (x < 10000) {
      val q = x * 5243 >> 19 // divide a small positive int by 100
      val d = ds(x - q * 100) << 8
      if (x < 1000) q | d | '0'
      else d << 8 | ds(q)
    } else if (x < 1000000) {
      val m = 0xFFFFFFFFL
      val y1 = x * 429497L
      val y2 = (y1 & m) * 100L
      val y3 = (y2 & m) * 100L
      val q = (y1 >>> 32).toInt
      val d = ds((y3 >>> 32).toInt).toLong << 24 | ds((y2 >>> 32).toInt) << 8
      if (x < 100000) q | d | '0'
      else d << 8 | ds(q)
    } else {
      val w = to8Digits(x)
      if (x < 10000000) w >>> 8
      else w
    }
  }

  // Returns 8 digits, the first one is in the lowest byte. Based on James Anhalt's algorithm for 8 digits:
  // https://jk-jeon.github.io/posts/2022/02/jeaiii-algorithm/
  private[decimal64] def to8Digits(x: Long): Long = {
    val ds = digitPairs
    val m = 0x7FFFFFFFFFFFL
    val y1 = x * 140737489L
    val y2 = (y1 & m) * 100L
    val y3 = (y2 & m) * 100L
    val y4 = (y3 & m) * 100L
    ds((y4 >>> 47).toInt).toLong << 48 | ds((y3 >>> 47).toInt).toLong << 32 | ds((y2 >>> 47).toInt) << 16 | ds((y1 >>> 47).toInt)
  }

  // Supports non-finite values or values with significands that are not less than 2^53
  private def fmaLarge(x: Long, y: Long, z: Long): Long = {
    // -1 for significands that are not less than 2^53 and for non-finite values
    val large1 = (x << 1 & x) << 1 >> 63
    val large2 = (y << 1 & y) << 1 >> 63
    val large3 = (z << 1 & z) << 1 >> 63
    val e1 = (x >>> (large1.toInt << 1) + 53).toInt & 0x3FF
    val e2 = (y >>> (large2.toInt << 1) + 53).toInt & 0x3FF
    val e3 = (z >>> (large3.toInt << 1) + 53).toInt & 0x3FF
    if (Math.max(Math.max(e1, e2), e3) > 767) fmaNonFinite(x, y, z)
    else {
      fmaFinite((x ^ y) & 0x8000000000000000L, decodeSignificand(x, large1), decodeSignificand(y, large2),
        decodeSignificand(z, large3), z, e1 + e2 - 398, e3)
    }
  }

  // Branchless decoding of significands
  private inline def decodeSignificand(x: Long, large: Long): Long =
    (large & 0x18000000000000L ^ 0x1FFFFFFFFFFFFFL) & x | large & 0x20000000000000L

  // Requires decoded arguments: `m3` and `e3` are the significand and the exponent of `z`. Repeated expressions aren't extracted
  // because that was 4-5% slower for 8-digit values
  private def fmaFinite(sign: Long, m1: Long, m2: Long, m3: Long, z: Long, e: Int, e3: Int): Long = {
    val s1 = java.lang.Long.numberOfLeadingZeros(m1) - 1
    val s2 = java.lang.Long.numberOfLeadingZeros(m2) - 1
    val s = s1 + s2 // the product is less than 2^(126 - s) and is not less than 2^(124 - s) if isn't zero
    val de = e - e3
    if (s >= 73 && e >= 0) addFinite(sign, z, m1 * m2, m3, e, e3) // the product is exact and less than 2^53
    else if (m3 == 0L) multiplySignificands(sign, m1, m2, e)
    else if (de > 16 && s <= 70 && e >= 0) { // the third argument is less than 0.1 of the last digit of the product
      roundProductWithTail(sign, m1 << s1, m2 << s2, s, m1 * m2, (z ^ sign) >>> 63, e)
    } else if (m1 == 0L || m2 == 0L) z
    else if (de >= 0) fmaLow(sign, m1, m2, m3, (z ^ sign) >> 63, de, e3)
    else fmaHigh(sign, m1, m2, m3, (z ^ sign) >> 63, -de, e)
  }

  // The same as `roundProduct`, but for products that are not less than 2^54 with the added tail that is less than 0.1 by the
  // absolute value, so it only breaks ties: `neg` is 1 for negative tails and 0 for positive ones. Requires `e` that is not
  // negative
  private def roundProductWithTail(sign: Long, x: Long, y: Long, s: Int, lo: Long, neg: Long, e: Int): Long = {
    val hi = Math.multiplyHigh(x, y)
    val d = (extraDigitCounts(s & 63) + (hi >>> 4) >>> 58).toInt
    val q = ((Math.multiplyHigh(hi, reciprocalOf10(d)) + 2L) >>> ((d * 217706 >>> 16) + s - 66)) + 1L >>> 1
    val pow10 = powerOf10(d)
    val r = lo - q * pow10
    packRounded(sign, ((pow10 >>> 1) - neg + r >> 63) + q, e + d)
  }

  // Adds the third argument that has the exponent less by `de` than the product has, `neg` is -1 for different signs of them.
  // Arguments of the product are scaled to be less than 2^54, then the rest of digits of the third argument is rounded down
  private def fmaLow(sign: Long, m1: Long, m2: Long, m3: Long, neg: Long, de: Int, e: Int): Long =
    scaleForFmaLow(m1, m2, m3, neg, de, e)((hi, lo, sticky, e) => roundWide(sign, hi, lo, sticky, e))

  private inline def scaleForFmaLow(m1: Long, m2: Long, m3: Long, neg: Long, de: Int, e: Int)(inline round: (Long, Long, Long, Int) => Long): Long = {
    val k1 = Math.min((java.lang.Long.numberOfLeadingZeros(m1) - 10) * 1233 >>> 12, de)
    val rest = de - k1
    val k2 = Math.min((java.lang.Long.numberOfLeadingZeros(m2) - 10) * 1233 >>> 12, rest)
    val n = rest - k2
    val x = powerOf10(k1) * m1
    val y = powerOf10(k2) * m2
    var t = m3
    var sticky = 0L // 1 if the exact sum is greater than the calculated one
    if (n > 0) {
      val d = Math.min(n, 17)
      t = dropDigits(m3, d)
      if (powerOf10(d) * t != m3) sticky = 1L
    }
    t = (t ^ neg) - neg - (sticky & neg)
    val p = x * y
    val lo = p + t
    val carry = (p & t | (p | t) & ~lo) >>> 63
    round(Math.multiplyHigh(x, y) + (t >> 63) + carry, lo, sticky, e + n)
  }

  // Adds the third argument that has the exponent greater by `de` than the product has, `neg` is -1 for different signs of them
  private def fmaHigh(sign: Long, m1: Long, m2: Long, m3: Long, neg: Long, de: Int, e: Int): Long =
    scaleForFmaHigh(m1, m2, m3, neg, de, e)((m, e) => pack(neg & 0x8000000000000000L ^ sign, m, e), 33,
      (scaled, n) => fmaFar(neg & 0x8000000000000000L ^ sign, m1, m2, scaled, neg, n, e), (hi, lo) => roundWide(sign, hi, lo, 0L, e))

  private inline def scaleForFmaHigh(m1: Long, m2: Long, m3: Long, neg: Long, de: Int, e: Int)(
    inline tiny: (Long, Int) => Long, inline maxDifference: Int, inline far: (Long, Int) => Long, inline round: (Long, Long) => Long): Long = {
    // Scales the third argument to be less than 2^56, that is 3.6 * 10^15 at least if exponents are still different
    val k = Math.min((java.lang.Long.numberOfLeadingZeros(m3) - 8) * 1233 >>> 12, de)
    val n = de - k
    if (n > maxDifference) tiny(m3, e + de) // the product is less than 0.01 of the last of 16 digits
    else {
      val scaled = powerOf10(k) * m3
      if (n > 16) far(scaled, n)
      else {
        // Subtraction is replaced by `~(~p + t)`
        val pow10 = powerOf10(n)
        val p = m1 * m2 ^ neg
        val t = pow10 * scaled
        val lo = p + t
        val carry = (p & t | (p | t) & ~lo) >>> 63
        round((Math.multiplyHigh(m1, m2) ^ neg) + Math.multiplyHigh(pow10, scaled) + carry ^ neg, lo ^ neg)
      }
    }
  }

  // Adds the product to the third argument that is 3.6 * 10^15 at least and has the exponent greater by `de`, which is greater
  // than 16
  @noinline
  private def fmaFar(sign: Long, m1: Long, m2: Long, z: Long, neg: Long, de: Int, e: Int): Long =
    addToFar(m1, m2, z, neg, de, e)((sum, sticky, e) => roundWide(sign, 0L, sum, sticky, e))

  private inline def addToFar(m1: Long, m2: Long, z: Long, neg: Long, de: Int, e: Int)(inline round: (Long, Long, Int) => Long): Long = {
    val pow10 = 10000000000000000L
    val lo = m1 * m2
    // The error of the estimated quotient is less than 1
    var q = Math.multiplyHigh(Math.multiplyHigh(m1, m2) << 20 | lo >>> 44, 8307674973655724205L) >>> 8
    var sticky = 0L // 1 if the exact sum is greater than the calculated one
    val r = lo - q * pow10
    if (r >= pow10) q += 1L
    if (r != 0L && r != pow10) sticky = 1L
    val k = Math.min(de - 16, 2)
    val n = de - 16 - k
    var t = q
    if (n > 0) {
      val d = Math.min(n, 17)
      t = dropDigits(q, d)
      if (powerOf10(d) * t != q) sticky = 1L
    }
    // The sum is from 2.6 * 10^16 to 7.3 * 10^18
    round(powerOf10(k) * z + ((t ^ neg) - neg - (sticky & neg)), sticky, e + 16 + n)
  }

  // Rounds a sum that is less than 2^110 by the absolute value, `sticky` is 1 if the exact one is greater by a part of the last
  // digit (for positive sums that are not less than 10^16 only). See comments in `roundProduct`
  private def roundWide(signOfSum: Long, high: Long, low: Long, sticky: Long, e: Int): Long =
    estimateWide(signOfSum, high, low)((sign, lo) => pack(sign, lo, e), (sign, q, r, pow10, d) => {
      val ed = e + d
      if (ed < 0) underflow(sign, (r >> 63) + q, r | sticky, ed)
      else packRounded(sign, ((pow10 >>> 1) - (q & ~sticky & 1L) + r >> 63) + q, ed)
    })

  private inline def estimateWide(signOfSum: Long, high: Long, low: Long)(
    inline exact: (Long, Long) => Long, inline round: (Long, Long, Long, Long, Int) => Long): Long = {
    val neg = high >> 63
    val lo = (low ^ neg) - neg
    val hi = ((neg & ~(lo | -lo)) >>> 63) + (high ^ neg)
    val sign = neg & 0x8000000000000000L ^ signOfSum
    if (hi == 0L && java.lang.Long.compareUnsigned(lo, 9999999999999999L) <= 0) exact(sign, lo)
    else {
      var n = java.lang.Long.numberOfLeadingZeros(hi)
      var m = hi << n | lo >>> -n // the highest 64 bits
      if (hi == 0L) {
        n = java.lang.Long.numberOfLeadingZeros(lo)
        m = lo << n
        n += 64
      }
      m >>>= 2
      val d = (extraDigitCounts(n - 2 & 63) + (m >>> 4) >>> 58).toInt // number of digits to round, from 1 to 17
      val q = ((Math.multiplyHigh(m, reciprocalOf10(d)) + 2L) >>> ((d * 217706 >>> 16) + n - 68)) + 1L >>> 1
      val pow10 = powerOf10(d)
      round(sign, q, lo - q * pow10, pow10, d)
    }
  }

  // Drops `n` digits of the significand, where `n` is positive. The product has the quotient in high bits and its fraction in `s`
  // low ones: the fraction is 0 or 1 for exact quotients and is greater than 127 for others, so remainders aren't needed to detect
  // ties. Quotients are rounded by adding the increment before the shift. Requires `m` that is less than 2^54, and `sticky` that is 2
  // if it was rounded down, or 0 if it is exact
  private def roundSignificand(sign: Long, m: Long, n: Int, e: Int, rm: Int, sticky: Long): Long =
    if (n > 16) roundToZeroOrOne(sign, m, e, rm)
    else packShort(sign, roundOff(sign, m, n, rm, sticky), e)

  // Requires `n` from 1 to 16, see comments in `roundSignificand`
  private def roundOff(sign: Long, m: Long, n: Int, rm: Int, sticky: Long): Long = {
    val s = (n * 217706 >>> 16) + 7
    val p = Math.multiplyHigh(m << 9, reciprocalOf10(n) + 1L) + sticky
    val half = 1L << s
    var q = p + half
    if (rm == 6) q = (p >>> s & 2L) + (q - 2L) // RoundingMode.HALF_EVEN
    else if (rm != 4) q = roundingIncrement(sign, p, half, rm) + p // RoundingMode.HALF_UP
    q >>> s + 1
  }

  // Rounds significands that are less than 0.1 of the last digit of the result
  @noinline
  private def roundToZeroOrOne(sign: Long, m: Long, e: Int, rm: Int): Long = {
    var q = 0L
    if (m != 0L) q = roundingIncrement(sign, 2L, 0x4000000000000000L, rm) >>> 62
    pack(sign, q, e)
  }

  // Returns the increment for all rounding modes, except `RoundingMode.HALF_EVEN` and `RoundingMode.HALF_UP`
  private def roundingIncrement(sign: Long, p: Long, half: Long, rm: Int): Long =
    if (rm == 5) half - 2L // RoundingMode.HALF_DOWN
    else if (rm == 0 || rm == 2 && sign == 0L || rm == 3 && sign != 0L) { // RoundingMode.UP, RoundingMode.CEILING, RoundingMode.FLOOR
      (half << 1) - 2L
    } else {
      if (rm == 7 && ((half << 1) - 1L & p) > 1L) roundingError() // RoundingMode.UNNECESSARY
      0L
    }

  // The same as `pack`, but for significands that are less than 2^53 and non-negative exponents
  private def packShort(sign: Long, m: Long, e: Int): Long =
    if (e > 750) packExtreme(sign, m, e)
    else {
      val q2 = java.lang.Long.rotateRight(m * -8116567392432202711L, 2) // see comments in `packRounded`
      if ((q2 & 0xFFFC000000000000L) == 0L) {
        if (m == 0L) 0x31C0000000000000L
        else removeTrailingZeros(sign, q2, e + 2)
      } else {
        val q1 = java.lang.Long.rotateRight(m * -3689348814741910323L, 1)
        (q1 - m + 0x20000000000000L & (q1 >>> 50) - 1L >> 63) + ((e.toLong << 53) + m + sign) // see comments in `packProduct`
      }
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

  // Rounds down to an integer after dropping from 1 to 17 digits. The reciprocal is rounded up, that adds less than 0.25 to the
  // product before the shift by 10 bits at least, so gives the exact quotient
  private inline def dropDigits(m: Long, digits: Int): Long =
    Math.multiplyHigh(m << 8, reciprocalOf10(digits) + 1L) >>> ((digits * 217706 >>> 16) + 7)

  // Rounds sums after each addition, but canonizes only the last one. Others are kept as signed significands, which aren't greater
  // than 10^16 by the absolute value and can have trailing zeros, with exponents that aren't greater than 750
  private[decimal64] def totalOfArray[U](xs: Array[Of[U]]): Of[U] = {
    val significandMask = 0x1FFFFFFFFFFFFFL
    val largeMask = 0x6000000000000000L
    val limit = 10000000000000000L
    val len = xs.length
    var i, fails = 0
    var to = Math.min(len, 4) // first numbers give the minimal exponent for blocks
    var z, sum = 0L
    var e = 751 // is greater than exponents of sums, or is negative when the last sum is in `z`
    while ({
      while (i < to) {
        val x = xs(i)
        i += 1
        var m = x & significandMask
        val neg = x >> 63
        var de = ((x >>> 53).toInt & 0x3FF) - e // is greater than 16 for large significands and non-finite values
        var s = 0L
        if (Integer.compareUnsigned(de, 16) <= 0 && m <= powerOf10(16 - de) && {
          s = ((powerOf10(de) * m ^ neg) - neg) + sum
          Math.abs(s) <= limit
        }) sum = s
        else {
          if ((x & largeMask) == largeMask) {
            m = largeSignificand(x)
            de = ((x >>> 51).toInt & 0x3FF) - e // is greater than 0 for non-finite values
          }
          if (de < 0) { // rounds the number, then corrects the sum by the exact remainder, see comments in `addRounded`
            m = (m ^ neg) - neg
            val d = Math.min(-de, 17)
            val pow10 = powerOf10(d)
            val q = ((Math.multiplyHigh(m << 9, reciprocalOf10(d)) + 2L) >> ((d * 217706 >>> 16) + 7)) + 1L >> 1
            val r = m - pow10 * q
            s = q + sum
            s += (r << 1) + pow10 - (s & 1L) >> 63
          }
          // Sums that are not in the range from 10^15 (exclusive) to 10^16 (inclusive) have other number of digits to round
          if (de < 0 && java.lang.Long.compareUnsigned(Math.abs(s) - 1000000000000001L, 8999999999999999L) <= 0) sum = s
          else {
            z = addToTotal(unpackedBits(sum, e), x)
            // Sums with infinity, NaN, or extreme exponents
            while (exponentOf(z) > 750 && i < len) {
              z = add(z, xs(i))
              i += 1
            }
            sum = significandOf(z)
            e = exponentOf(z)
            if (e > 750) e = -1
          }
        }
      }
      i < len
    }) {
      to = len
      if (len - i > 7) { // adds up to 128 numbers, then checks that all intermediate sums are exact
        to = Math.min(len - i, 128) + i
        var j = i
        var ms, blockSum, absSum = 0L
        var des = 0
        while (j < to) {
          val x = xs(j)
          val m = x & significandMask
          val neg = x >> 63
          val de = ((x >>> 53).toInt & 0x3FF) - e
          val pow10 = powerOf10(de)
          blockSum += ((m ^ neg) - neg) * pow10
          absSum += pow10 * m
          ms |= m
          des |= de
          j += 1
        }
        // Differences of exponents are from 0 to 15, and scaled numbers are less than 2^56, so sums of them don't overflow,
        // but can be too close to 2^63 for adding of the previous sum
        if ((des & -16) == 0 && Math.multiplyHigh(ms << 8, powerOf10(des)) == 0L && limit - Math.abs(sum) >= absSum) {
          sum += blockSum
          i = to
          fails = 0
        } else { // increases the distance to the next block up to 8192 numbers
          to = Math.min(len - i, 128 << fails) + i
          fails = Math.min(fails + 1, 6)
        }
      }
    }
    if (e >= 0) z = packTotal(sum, e)
    z
  }

  // Adds exactly until a sum needs rounding. This loop has no rounding to be compiled by HotSpot without allocation of the iterator
  private[decimal64] def totalOfCollection[U](xs: IterableOnce[Of[U]]): Of[U] = {
    val significandMask = 0x1FFFFFFFFFFFFFL
    val limit = 10000000000000000L
    val it = xs.iterator
    var sum, x = 0L
    var e = 751 // is greater than exponents of sums
    var isExact = true
    while (isExact && it.hasNext) {
      x = it.next()
      val m = x & significandMask
      val neg = x >> 63
      val de = ((x >>> 53).toInt & 0x3FF) - e // is greater than 16 for large significands and non-finite values
      if (Integer.compareUnsigned(de, 16) <= 0 && m <= powerOf10(16 - de)) {
        val s = ((powerOf10(de) * m ^ neg) - neg) + sum
        isExact = Math.abs(s) <= limit
        if (isExact) sum = s
      } else if (m != 0L || (x & 0x6000000000000000L) == 0x6000000000000000L) { // zeros have any exponents
        var s = 0L
        isExact = de < 0 && (sum == 0L || de >= -16 && {
          s = powerOf10(-de) * sum
          Math.abs(sum) <= powerOf10(16 + de)
        })
        if (isExact) {
          s += (m ^ neg) - neg
          isExact = Math.abs(s) <= limit
          if (isExact) {
            sum = s
            e += de
          }
        }
      }
    }
    if (isExact) packTotal(sum, e)
    else totalOfRest(addToTotal(unpackedBits(sum, e), x), it)
  }

  // The same as `totalOfArray`, but adds to the provided sum, has no blocks, and doesn't count numbers, because iterators can have
  // more than 2^31 of them
  @noinline
  private def totalOfRest(bits: Long, it: Iterator[Long]): Long = {
    val significandMask = 0x1FFFFFFFFFFFFFL
    val largeMask = 0x6000000000000000L
    val limit = 10000000000000000L
    var z = bits
    while (exponentOf(z) > 750 && it.hasNext) z = add(z, it.next())
    var sum = significandOf(z)
    var e = exponentOf(z)
    if (e > 750) e = -1 // the last sum is in `z`
    while (it.hasNext) {
      val x = it.next()
      var m = x & significandMask
      val neg = x >> 63
      var de = ((x >>> 53).toInt & 0x3FF) - e // is greater than 16 for large significands and non-finite values
      var s = 0L
      if (Integer.compareUnsigned(de, 16) <= 0 && m <= powerOf10(16 - de) && {
        s = ((powerOf10(de) * m ^ neg) - neg) + sum
        Math.abs(s) <= limit
      }) sum = s
      else {
        if ((x & largeMask) == largeMask) {
          m = largeSignificand(x)
          de = ((x >>> 51).toInt & 0x3FF) - e // is greater than 0 for non-finite values
        }
        if (de < 0) { // rounds the number, then corrects the sum by the exact remainder, see comments in `addRounded`
          m = (m ^ neg) - neg
          val d = Math.min(-de, 17)
          val pow10 = powerOf10(d)
          val q = ((Math.multiplyHigh(m << 9, reciprocalOf10(d)) + 2L) >> ((d * 217706 >>> 16) + 7)) + 1L >> 1
          val r = m - pow10 * q
          s = q + sum
          s += (r << 1) + pow10 - (s & 1L) >> 63
        }
        // Sums that are not in the range from 10^15 (exclusive) to 10^16 (inclusive) have other number of digits to round
        if (de < 0 && java.lang.Long.compareUnsigned(Math.abs(s) - 1000000000000001L, 8999999999999999L) <= 0) sum = s
        else {
          z = addToTotal(unpackedBits(sum, e), x)
          // Sums with infinity, NaN, or extreme exponents
          while (exponentOf(z) > 750 && it.hasNext) z = add(z, it.next())
          sum = significandOf(z)
          e = exponentOf(z)
          if (e > 750) e = -1
        }
      }
    }
    if (e >= 0) z = packTotal(sum, e)
    z
  }

  private def packTotal(sum: Long, e: Int): Long = pack(sum & 0x8000000000000000L, Math.abs(sum), e)

  // Packs without removing of trailing zeros
  private inline def unpackedBits(sum: Long, e: Int): Long = {
    val m = Math.abs(sum)
    val sign = sum & 0x8000000000000000L
    if (m < 0x20000000000000L) e.toLong << 53 | m | sign
    else e.toLong << 51 | m & 0x7FFFFFFFFFFFFL | sign | 0x6000000000000000L
  }

  // Returns a signed significand, requires a finite number
  private inline def significandOf(x: Long): Long = {
    var m = x & 0x1FFFFFFFFFFFFFL
    if ((x & 0x6000000000000000L) == 0x6000000000000000L) m = largeSignificand(x)
    val neg = x >> 63
    (m ^ neg) - neg
  }

  // Returns values that are greater than 767 for non-finite numbers
  private inline def exponentOf(x: Long): Int = {
    var offset = 53
    if ((x & 0x6000000000000000L) == 0x6000000000000000L) offset = 51
    (x >>> offset).toInt & 0x3FF
  }

  // Adds a number to the sum from `unpackedBits` without removing of trailing zeros. Changes the exponent of the sum or swaps
  // arguments until they can be added exactly or the number can be rounded to the last digit of the sum
  @noinline
  private def addToTotal(bits: Long, x: Long): Long = {
    val limit = 10000000000000000L
    val smallestLong = 1000000000000000L
    val inverseOf10 = 7378697629483820647L // to divide positive longs by 10
    var sum = significandOf(bits)
    var m = significandOf(x)
    var e = exponentOf(bits)
    var e1 = exponentOf(x)
    if (e1 > 750) return add(packTotal(sum, e), x)
    while ({
      var de = e - e1
      if (de > 0) {
        val d = Math.min(de, 17)
        val pow10 = powerOf10(d)
        val q = ((Math.multiplyHigh(m << 9, reciprocalOf10(d)) + 2L) >> ((d * 217706 >>> 16) + 7)) + 1L >> 1
        var r = m - pow10 * q
        var s = q + sum
        val correction = (r << 1) + pow10 - (s & 1L) >> 63
        s += correction
        val abs = Math.abs(s)
        val sign = s >> 63
        r = ((pow10 & correction) + r ^ sign) - sign // the exact remainder, is positive if the exact sum is greater than `abs`
        if (m == 0L) false
        else if (sum == 0L) {
          sum = m
          e = e1
          false
        } else if (abs > limit) { // rounds to 16 digits using the remainder to avoid double rounding
          var q10 = Math.multiplyHigh(abs, inverseOf10) >>> 2
          val digit = abs - q10 * 10L
          if (digit > 5L || digit == 5L && (r > 0L || r == 0L && (q10 & 1L) != 0L)) q10 += 1L
          sum = (q10 ^ sign) - sign
          e += 1
          false
        } else if (abs > smallestLong || abs == smallestLong && r >= 0L) {
          sum = s
          false
        } else if (de > 16 && Math.abs(m) <= powerOf10(Math.min(de - 17, 16))) false // is less than 0.1 of the last possible digit
        else { // adds trailing zeros to the sum
          val absSum = Math.abs(sum)
          var k = 1 // leading digits are cancelled
          if (absSum <= smallestLong) {
            // See comments in `addFinite`
            k = Math.min(Math.multiplyHigh(0x4342000000000000L - java.lang.Double.doubleToRawLongBits(absSum.toDouble), 1233L).toInt, de)
            if (powerOf10(k) * absSum > limit) k -= 1
          }
          sum *= powerOf10(k)
          e -= k
          true
        }
      } else {
        de = -de
        if (de <= 16 && Math.abs(m) <= powerOf10(16 - de)) { // the sum is exact, see comments in `packSum`
          sum += powerOf10(de) * m
          val t = Math.abs(sum) + 5L
          if (t > 10000000000000005L) {
            var q = Math.multiplyHigh(t, inverseOf10) >>> 2
            if (q * 10L == t) q &= -2L
            val sign = sum >> 63
            sum = (q ^ sign) - sign
            e += 1
          }
          false
        } else if (m == 0L) false
        else {
          val number = m
          m = sum
          sum = number
          de = e
          e = e1
          e1 = de
          true
        }
      }
    }) ()
    if (e > 750) packTotal(sum, e)
    else unpackedBits(sum, e)
  }

  private def add(x: Long, y: Long): Long = {
    val significandMask = 0x1FFFFFFFFFFFFFL
    val largeMask = 0x6000000000000000L
    val infinity = 0x7800000000000000L
    var m1 = x & significandMask
    var m2 = y & significandMask
    var offset1, offset2 = 53
    if (((x & largeMask) != largeMask || {
      m1 = largeSignificand(x)
      offset1 = 51
      (x & infinity) != infinity
    }) && ((y & largeMask) != largeMask || {
      m2 = largeSignificand(y)
      offset2 = 51
      (y & infinity) != infinity
    })) {
      val e1 = (x >>> offset1).toInt & 0x3FF
      val e2 = (y >>> offset2).toInt & 0x3FF
      // Returns the argument that has 16 digits if another one is less than 0.001 of its last digit
      if (e1 - e2 > 18 && m1 > 999999999999999L) x
      else if (e2 - e1 > 18 && m2 > 999999999999999L) y
      else addFinite(x, y, m1, m2, e1, e2)
    } else addNonFinite(x, y)
  }

  // Requires decoded arguments, only the highest bits of `x` and `y` are used
  private def addFinite(x: Long, y: Long, significand1: Long, significand2: Long, e1: Int, e2: Int): Long = {
    var m1 = significand1
    var m2 = significand2
    // Branchless swap to have the greater exponent in the first argument
    var de = e1 - e2
    val swap = de >> 31
    val dm = (m1 ^ m2) & swap
    m1 ^= dm
    m2 ^= dm
    de = (de ^ swap) - swap
    val signs = x ^ y
    val sign = signs & swap ^ x // only the highest bit is used
    val neg = signs >> 63 // -1 for different signs
    m2 = (m2 ^ neg) - neg
    // Usually is the power of 10 to scale the first argument to 16 digits, but can differ by 1 for significands near to powers of
    // 10. Bits of doubles are used as an approximation of the logarithm, 0x4342000000000000L is for 1.01 * 10^16
    val k = Math.multiplyHigh(0x4342000000000000L - java.lang.Double.doubleToRawLongBits(m1.toDouble), 1233L).toInt
    // The sum is exact and less than 2.05 * 10^16 by the absolute value, any power of 10 can be used for zeros
    if (de <= k) packSum(sign, powerOf10(de) * m1 + m2, Math.min(e1, e2))
    else addRounded(sign & 0x8000000000000000L, m1, m2, Math.max(e1, e2), de, k)
  }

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

  // Usually the first argument is scaled to 16 digits, so only the second one (signed) should be rounded
  private def addRounded(sign: Long, m1: Long, m2: Long, e: Int, de: Int, k: Int): Long = {
    val scaled = powerOf10(k) * m1 // is less than 1.05 * 10^16, or 0 for any power of 10
    val d = Math.min(de - k, 17)
    // Gives either the right result or the next one, then the exact remainder selects from them
    val q = ((Math.multiplyHigh(m2 << 9, reciprocalOf10(d)) + 2L) >> ((d * 217706 >>> 16) + 7)) + 1L >> 1
    val pow10 = powerOf10(d)
    val sum = q + scaled
    val r = m2 - pow10 * q
    val m = ((r << 1) + pow10 - (sum & 1L) >> 63) + sum
    // Values that are not in the range from 10^15 (exclusive) to 10^16 (inclusive) have other number of digits to round
    if (java.lang.Long.compareUnsigned(m - 1000000000000001L, 8999999999999999L) > 0) addSlow(sign, m1, m2, e, de, k + 2)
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
    val signMask = 0x8000000000000000L
    val e2 = e - de
    if (m1 == 0L) pack(m2 & signMask ^ sign, Math.abs(m2), e2)
    else if (de > k) addFar(sign, m1, m2, e - k, de - k, k)
    else { // exact and less than 1.05 * 10^18, can be negative or zero only if is greater than -10^16
      val sum = powerOf10(de) * m1 + m2
      if (sum <= 9999999999999999L) pack(sum & signMask ^ sign, Math.abs(sum), e2)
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
    val scaled = powerOf10(k) * m1
    roundSum(sign, (Math.multiplyHigh(m2 << 9, reciprocalOf10(d)) >> ((d * 217706 >>> 16) + 8)) + scaled,
      powerOf10(d) * scaled + m2, d, e)
  }

  // Rounds an exact sum, which is passed modulo 2^64, using its estimation after scaling by 10^-scale:
  // from 9.9 * 10^16 to 1.05 * 10^18, or from 10^16 when the scale is zero
  @noinline
  private def roundSum(sign: Long, estimatedSum: Long, sum: Long, scale: Int, e: Int): Long = {
    // 1 for sums that are less than 10^17, 2 for less than 10^18, or 3 for others
    val d = ((99999999999999999L - estimatedSum >>> 63) + (999999999999999999L - estimatedSum >>> 63)).toInt + 1
    // Gives either the right result or the next one, then the exact remainder (in spite of overflows) selects from them
    var q = ((Math.multiplyHigh(estimatedSum << 3, reciprocalOf10(d)) + 8L) >>> ((d * 217706 >>> 16) + 1)) + 1L >>> 1
    val pow10 = powerOf10(scale + d) // up to 10^19
    val r = sum - q * pow10
    if ((q & 1L) - (pow10 >>> 1) > r) q -= 1L
    pack(sign, q, e + d)
  }

  // The following methods for comparison require at least one non-finite argument

  @noinline
  private def compareNonFinite(x: Long, y: Long): Int = Integer.compare(nonFiniteRank(x), nonFiniteRank(y))

  @noinline
  private def nonFiniteDifference(x: Long, y: Long): Double = {
    val rank1 = nonFiniteRank(x)
    val rank2 = nonFiniteRank(y)
    var d = (rank1 - rank2).toDouble
    if (Math.max(rank1, rank2) == 2) d = Double.NaN
    d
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

  // Canonizes a finite value with the significand that isn't greater than 10^16. Checks for 1, 2, or 3 trailing zeros at first,
  // unlike `pack` that is tuned for results of arithmetic operations. Returns `bits` if there are no trailing zeros
  private inline def removeZerosOfInput(sign: Long, m: Long, e: Int, inline bits: Long): Long =
    if (Integer.compareUnsigned(e, 750) > 0) packExtreme(sign, m, e)
    else {
      // If a number is divisible by 10^n, then the product with the modular inverse of 5^n rotated right by n bits is the exact
      // quotient, otherwise it is greater than (2^64 - 1) / 10^n
      val inverseOf5 = -3689348814741910323L
      val maxQuotient = 1844674407370955161L
      val q1 = java.lang.Long.rotateRight(m * inverseOf5, 1)
      if (java.lang.Long.compareUnsigned(q1, maxQuotient) > 0) bits
      else if (m == 0L) 0x31C0000000000000L
      else {
        val q2 = java.lang.Long.rotateRight(q1 * inverseOf5, 1)
        if (java.lang.Long.compareUnsigned(q2, maxQuotient) > 0) (e + 1L) << 53 | q1 | sign // quotients are not greater than 10^15
        else {
          val q3 = java.lang.Long.rotateRight(q2 * inverseOf5, 1)
          if (java.lang.Long.compareUnsigned(q3, maxQuotient) > 0) (e + 2L) << 53 | q2 | sign
          else removeMoreTrailingZeros(sign, q3, e + 3)
        }
      }
    }

  // Canonizes arguments of constructors that have significands not greater than 10^16
  private def packInput(sign: Long, m: Long, e: Int): Long = removeZerosOfInput(sign, m, e, {
    if (m < 0x20000000000000L) e.toLong << 53 | m | sign
    else e.toLong << 51 | m & 0x7FFFFFFFFFFFFL | sign | 0x6000000000000000L
  })

  // Canonizes a finite value with the significand that isn't greater than 10^16
  private def pack(sign: Long, m: Long, e: Int): Long =
    if (Integer.compareUnsigned(e, 750) > 0) packExtreme(sign, m, e)
    else {
      val q = java.lang.Long.rotateRight(m * -3689348814741910323L, 1) // see comments in `removeZerosOfInput`
      if ((q & 0xFFFC000000000000L) == 0L) {
        if (m == 0L) 0x31C0000000000000L
        else removeTrailingZeros(sign, q, e + 1)
      } else if (m < 0x20000000000000L) e.toLong << 53 | m | sign
      else e.toLong << 51 | m & 0x7FFFFFFFFFFFFL | sign | 0x6000000000000000L
    }

  // The same as `pack`, but for significands that are rounded to 16 digits: a single trailing zero is removed without branches,
  // because it is hard to predict
  private def packRounded(sign: Long, m: Long, e: Int): Long =
    if (Integer.compareUnsigned(e, 750) > 0) packExtreme(sign, m, e)
    else {
      val highBits = 0xFFFC000000000000L
      val q2 = java.lang.Long.rotateRight(m * -8116567392432202711L, 2) // see comments in `removeZerosOfInput`
      if ((q2 & highBits) == 0L) {
        if (m == 0L) 0x31C0000000000000L
        else removeTrailingZeros(sign, q2, e + 2)
      } else {
        val q1 = java.lang.Long.rotateRight(m * -3689348814741910323L, 1)
        val rest = q1 & highBits
        val mask = (rest | -rest) >> 63 // 0 for numbers that are divisible by 10, or -1 for others
        val m1 = (m ^ q1) & mask ^ q1
        val e1 = mask - ~e
        if (m1 < 0x20000000000000L) e1 << 53 | m1 | sign
        else e1 << 51 | m1 & 0x7FFFFFFFFFFFFL | sign | 0x6000000000000000L
      }
    }

  // The same as `packRounded`, but has no branches on large significands and up to 3 trailing zeros, requires exponents from 0 to 750
  private def packUnpredictable(sign: Long, significand: Long, exponent: Int): Long = {
    var m = significand
    var e = exponent.toLong
    val q4 = java.lang.Long.rotateRight(significand * -8116567392432202711L, 2)
    if ((q4 & 0xFFFC000000000000L) == 0L) removeTrailingZeros(sign, q4, exponent + 2)
    else {
      val q1 = java.lang.Long.rotateRight(m * -3689348814741910323L, 1)
      val mask = (q1 >>> 50) - 1L >> 63
      m ^= (m ^ q1) & mask
      val large = m >>> 53 // 1 for significands that aren't less than 2^53, or 0 for others
      (e - mask << 53 - (large << 1).toInt) + (-large & 0x6020000000000000L ^ m) + sign
    }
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
        if (zeros > 15 || powerOf10(16 - zeros) <= m) return sign | 0x7800000000000000L
        m *= powerOf10(zeros)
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
    val pow10 = powerOf10(digits)
    // Gives either the right result or the next one, then the exact remainder selects from them as in `roundProduct`
    val q = ((Math.multiplyHigh(m << 9, reciprocalOf10(digits)) + 2L) >>> ((digits * 217706 >>> 16) + 7)) + 1L >>> 1
    var odd = 0L
    if (remainder == 0L) odd = q & 1L // inexact values are never ties
    val r = m - q * pow10
    ((pow10 >>> 1) - odd + r >> 63) + q
  }

  // Supports significands that aren't less than 2^53, infinities, and NaNs
  @noinline
  private def largeToInt(x: Long): Int = Math.max(Math.min(largeToLong(x), 2147483647L), -2147483648L).toInt

  // Supports significands that aren't less than 2^53, infinities, and NaNs
  @noinline
  private def largeToLong(x: Long): Long = {
    val sign = x >> 63
    var m = largeSignificand(x)
    var digits = 398 - ((x >>> 51).toInt & 0x3FF)
    val infinity = 0x7800000000000000L
    if ((x & infinity) == infinity) { // is converted as 0 or as an overflowed number
      m = 1L
      digits = -19
      if (x == 0x7C00000000000000L) m = 0L
    }
    if (digits > 0) m = dropDigits(m, Math.min(digits, 17))
    else if (digits < 0) m = scaleUpToLong(sign, m, -digits)
    (m ^ sign) - sign
  }

  // Returns the absolute value of the minimal or maximal `Long` in case of overflow. The lowest 64 bits of 10^19 are negative, so
  // give a non-zero high part of the product for any non-zero significand
  private inline def scaleUpToLong(sign: Long, m: Long, digits: Int): Long = {
    val pow10 = powerOf10(Math.min(digits, 19))
    var p = pow10 * m
    if ((Math.multiplyHigh(pow10, m) | p >>> 63) != 0L) p = 0x7FFFFFFFFFFFFFFFL - sign
    p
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
      val hi = Math.multiplyHigh(m, pow10)
      val lo = m * pow10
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
      val low = (PlatformAccess.unsignedMultiplyHigh2(h, widePow10s(i + 1)) >>> 2) + (PlatformAccess.unsignedMultiplyHigh2(ph, l) >>> 2) + (h * ph >>> 2) + 4L
      val high = PlatformAccess.unsignedMultiplyHigh1(h, ph) + (low >>> 62)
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

  // Removes the rest of trailing zeros, it is a separate method to not exceed the limit of the bytecode size for inlining on JVM
  private def removeTrailingZeros(sign: Long, significand: Long, biasedExponent: Int): Decimal64 = {
    var m = significand
    var e = biasedExponent
    val q = java.lang.Long.rotateRight(m * -4078282918271054303L, 8)
    if ((q & 0xFFFFFFE000000000L) == 0L) {
      m = q
      e += 8
    }
    removeUpTo7TrailingZeros(sign, m, e)
  }

  // The same as `removeTrailingZeros`, but is faster for less than 8 trailing zeros and is used after removing 3 of them
  private def removeMoreTrailingZeros(sign: Long, significand: Long, biasedExponent: Int): Decimal64 = {
    var m = significand
    var e = biasedExponent
    // Exact quotients are less than 2^50, others are greater than (2^64 - 1) / 10^4
    val highBits = 0xFFFC000000000000L
    val inverseOf625 = -3276141747490816367L
    var q = java.lang.Long.rotateRight(m * inverseOf625, 4)
    if ((q & highBits) == 0L) {
      m = q
      e += 4
      q = java.lang.Long.rotateRight(m * inverseOf625, 4)
      if ((q & highBits) == 0L) return removeUpTo7TrailingZeros(sign, q, e + 4)
    }
    q = java.lang.Long.rotateRight(m * -8116567392432202711L, 2)
    if ((q & highBits) == 0L) {
      m = q
      e += 2
    }
    q = java.lang.Long.rotateRight(m * -3689348814741910323L, 1)
    if ((q & highBits) == 0L) {
      m = q
      e += 1
    }
    e.toLong << 53 | m | sign // `m` is less than 2^53 because at least one trailing zero was removed before
  }

  private def removeUpTo7TrailingZeros(sign: Long, significand: Long, biasedExponent: Int): Decimal64 = {
    // Exact quotients are less than 2^50, others are greater than (2^64 - 1) / 10^4
    val highBits = 0xFFFC000000000000L
    var m = significand
    var e = biasedExponent
    var q = java.lang.Long.rotateRight(m * -3276141747490816367L, 4)
    if ((q & highBits) == 0L) {
      m = q
      e += 4
    }
    q = java.lang.Long.rotateRight(m * -8116567392432202711L, 2)
    if ((q & highBits) == 0L) {
      m = q
      e += 2
    }
    q = java.lang.Long.rotateRight(m * -3689348814741910323L, 1)
    if ((q & highBits) == 0L) {
      m = q
      e += 1
    }
    e.toLong << 53 | m | sign // `m` is less than 2^53 because at least one trailing zero was removed before
  }

  // The following methods are for operations with the provided ordinal of the rounding mode, except `RoundingMode.HALF_EVEN`. They
  // use the same algorithms, see comments there

  private inline def largeSignificandMask(x: Long): Long = (x << 1 & x) << 1 >> 63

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

  // Requires a rounding mode other than `RoundingMode.HALF_EVEN`, supports non-finite values
  private def fmaLarge(x: Long, y: Long, z: Long, rm: Int): Long = {
    val large1 = largeSignificandMask(x)
    val large2 = largeSignificandMask(y)
    val large3 = largeSignificandMask(z)
    val m1 = decodeSignificand(x, large1)
    val m2 = decodeSignificand(y, large2)
    val e1 = (x >>> (large1.toInt << 1) + 53).toInt & 0x3FF
    val e2 = (y >>> (large2.toInt << 1) + 53).toInt & 0x3FF
    val e3 = (z >>> (large3.toInt << 1) + 53).toInt & 0x3FF
    if (Math.max(Math.max(e1, e2), e3) <= 767 && m1 != 0L && m2 != 0L) {
      val sign = (x ^ y) & 0x8000000000000000L
      val e = e1 + e2 - 398
      val m3 = decodeSignificand(z, large3)
      if (m3 == 0L) return multiplySignificands(sign, m1, m2, e, rm)
      return fmaFinite(sign, m1, m2, m3, z, e, e3, rm)
    }
    Decimal64.fma(x)(y = y, z = z)
  }

  // Requires decoded arguments that are not zeros. Quotients are rounded half up at first, see comments in `roundQuotient`
  private def roundToMultiple(x: Long, m1: Long, m2: Long, e1: Int, e2: Int, rm: Int): Long = {
    val de = e1 - e2
    val k1 = Math.max(de, 0)
    val k2 = k1 - de
    // Only the significand with the greater exponent is scaled, another one is less than 10^16
    if (Math.abs(de) > 18 || powerOf10(k1 + k2).toDouble * ((m1 ^ m2) & (de >> 31) ^ m1).toDouble > 4.0E18) {
      roundToMultipleFar(x, m1, m2, e1, e2, rm)
    } else {
      val sign = x & 0x8000000000000000L
      val m = powerOf10(k1) * m1
      val d = powerOf10(k2) * m2
      val q = ((d >>> 1) + m) / d
      // Is not greater than 8 * 10^18, the significand of the tick isn't scaled to avoid removing of added trailing zeros
      val z = roundQuotient(sign, q, m - q * d << 1, d, rm) * m2
      if (z <= 9999999999999999L) pack(sign, z, e2)
      else fromSignificand(sign, z, 398 - e2, rm)
    }
  }

  // Supports any difference of exponents
  @noinline
  private def roundToMultipleFar(x: Long, m1: Long, m2: Long, e1: Int, e2: Int, rm: Int): Long = {
    val sign = x & 0x8000000000000000L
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
      addFinite(x, c ^ sign, m1, Math.abs(c), e1, e2, rm)
    }
  }

  // Requires at least one non-finite value
  @noinline
  private def roundToNonFinite(x: Long, tick: Long): Long = {
    val nan = 0x7C00000000000000L
    if (x == nan || Decimal64.isZero(tick) || !Decimal64.isFinite(tick)) nan
    else x
  }

  private def packExact(sign: Long, m: Long, e: Int, rm: Int): Long =
    if (Integer.compareUnsigned(e, 750) <= 0) pack(sign, m, e)
    else fromSignificand(sign, m, 398 - e, rm)

  // Checks the quotient after rounding it down
  private inline def hasSixteenDigits(q: Long, r: Long): Boolean =
    java.lang.Long.compareUnsigned((r >> 63) + q - 1000000000000000L, 9000000000000000L) < 0

  private def packQuotient(sign: Long, q: Long, r: Long, d: Long, e: Int, rm: Int): Long =
    if (Integer.compareUnsigned(e, 750) > 0 || !hasSixteenDigits(q, r)) packAnyQuotient(sign, q, r, d, e, rm)
    else packRounded(sign, roundQuotient(sign, q, r, d, rm), e)

  // Returns `0L`, that isn't a canonized value, for numbers that need more precision, see comments in `fromDouble`
  private def fromNonZeroDouble(x: Double, rm: Int): Long = {
    val absX = Math.abs(x)
    val bits = java.lang.Double.doubleToRawLongBits(absX)
    if (Integer.compareUnsigned((bits >>> 52).toInt - 868, 417) >= 0) 0L
    else {
      var k = 15 - Math.multiplyHigh(bits - 0x3FEE8DB800000000L, 1233L).toInt
      var j = (k << 1) + 128
      var pow10 = preciseDoublePow10s(j & 254)
      var p = absX * pow10
      var error = productError(absX, pow10, p) + preciseDoublePow10s(j & 254 | 1) * absX
      if (p - 1e15 + error < 0.0) {
        k += 1
        j += 2
        pow10 = preciseDoublePow10s(j & 254)
        p = absX * pow10
        error = productError(absX, pow10, p) + preciseDoublePow10s(j & 254 | 1) * absX
      }
      val q = p.toLong
      val r = ((p - q.toDouble + error + 2.5) * 1099511627776.0).toLong // the quotient is rounded half up
      val rest = (r & 0xFFFFFFFFFFL) - 549755813888L // the fraction of the remainder with an error up to 1
      val distance = Math.abs(rest)
      if (distance >= 549755813886L) 0L // is too close to a tie
      else {
        val sign = java.lang.Double.doubleToRawLongBits(x) & 0x8000000000000000L
        val m = (r >> 40) + q - 2L
        if (distance <= 2L) packIfExact(sign, absX, m, k)
        else packQuotient(sign, m, rest << 1, 1099511627776L, 398 - k, rm)
      }
    }
  }

  // Returns the exact difference between the product of `x` and `y`, and its rounded value `p`. `Math.fma` is a single instruction
  // when it's supported by the CPU, otherwise it's emulated using `BigDecimal`. Isn't inlined here to keep callers under the limit of
  // HotSpot JVMs for inlining of hot methods (325 bytes), while methods up to 35 bytes, like this one, are always inlined by them
  private def productError(x: Double, y: Double, p: Double): Double =
    if (FmaSupport.isAvailable) Math.fma(x, y, -p)
    else productErrorBySplitting(x, y, p)

  // Uses Dekker's multiplication, that is exact here, because arguments are far from the limits of `Double`: absolute values are from
  // 2^-155 to 2^262 for one of them, and powers of 10 from 10^-64 to 10^63 for another
  @noinline
  private def productErrorBySplitting(x: Double, y: Double, p: Double): Double = {
    val cx = x * 134217729.0
    val xh = cx - (cx - x)
    val xl = x - xh
    val cy = y * 134217729.0
    val yh = cy - (cy - y)
    val yl = y - yh
    xl * yl - (p - xh * yh - xl * yh - xh * yl)
  }

  // Requires `m` that is close to `x * 10^k`, equal values are possible only for powers of 10 that are exact in doubles
  private def packIfExact(sign: Long, x: Double, m: Long, k: Int): Long = {
    var z = 0L
    val n = Math.abs(k)
    if (n <= 22) {
      val pow10 = preciseDoublePow10s((n << 1) + 128)
      val d = m.toDouble
      var a = x
      var b = d
      if (k < 0) {
        a = b
        b = x
      }
      // The 1st check is required by `productError`, that is exact only for the rounded product
      if (a * pow10 == b && productError(a, pow10, b) == 0.0 && d.toLong == m) z = pack(sign, m, 398 - k)
    }
    z
  }

  // See comments in `multiplySignificands` and `roundProduct`
  private def multiplySignificands(sign: Long, m1: Long, m2: Long, e: Int, rm: Int): Long = {
    val s1 = java.lang.Long.numberOfLeadingZeros(m1) - 1
    val s2 = java.lang.Long.numberOfLeadingZeros(m2) - 1
    val s = s1 + s2
    val m = m1 * m2
    if (s >= 62 && java.lang.Long.compareUnsigned(m, 9999999999999999L) <= 0) packExact(sign, m, e, rm)
    else {
      val hi = Math.multiplyHigh(m1 << s1, m2 << s2)
      val d = (extraDigitCounts(s & 63) + (hi >>> 4) >>> 58).toInt
      val q = ((Math.multiplyHigh(hi, reciprocalOf10(d)) + 2L) >>> ((d * 217706 >>> 16) + s - 66)) + 1L >>> 1
      val pow10 = powerOf10(d)
      packQuotient(sign, q, m - q * pow10 << 1, pow10, e + d, rm)
    }
  }

  // See comments in `divideSignificands`
  private def divideSignificands(sign: Long, m1: Long, m2: Long, exponent: Int, rm: Int): Long = {
    val inv = 1.0 / m2.toDouble
    val ratio = m1.toDouble * inv
    val bits = java.lang.Double.doubleToRawLongBits(ratio) - 6L
    val k = (powersForDoubles((bits >>> 52).toInt - 959) - bits >> 53).toInt
    val q0 = (preciseDoublePow10s((k << 1) + 128) * ratio).toLong - 8L
    val r0 = pow10s(k) * m1 - q0 * m2
    val dq = (r0.toDouble * inv + 0.5000001).toInt
    packQuotient(sign, q0 + dq, r0 - dq * m2 << 1, m2, exponent - k, rm)
  }

  // See comments in `sqrtFinite`
  private def sqrtFinite(m: Long, e: Int, rm: Int): Long = {
    val digits = (digitCounts(java.lang.Long.numberOfLeadingZeros(m)) + m >>> 58).toInt
    val k = (e + digits + 1 & 1) + 31 - digits
    val x = preciseDoublePow10s((k << 1) + 128) * m.toDouble
    val n = powerOf10(k) * m
    val q0 = Math.sqrt(x).toLong - 3L
    val r0 = n - q0 * q0
    val inv = java.lang.Double.longBitsToDouble(0x5FD6EB50C7B537A9L - (java.lang.Double.doubleToRawLongBits(x) >>> 1))
    val q1 = (r0.toDouble * inv + 0.72).toInt + q0
    val r1 = n - q1 * q1
    if ((e & 1 | r1) == 0L) packExactRoot(q1, k, e)
    else {
      val correction = r1 + q1 - 1L >> 63
      val q = q1 + correction
      val r = ((q1 << 1) - 1L & correction) + r1 // from `1 - q` to `q`, so modes that round to nearest don't change the root
      packRounded(0L, roundQuotient(0L, q, r, q, rm), e - k + 398 >> 1)
    }
  }

  // Requires non-zero significands, see comments in `multiplySignificands` and `roundProduct`
  private def multiplyToExponent(sign: Long, m1: Long, m2: Long, exponent: Int, minExponent: Int, rm: Int): Long = {
    var e = exponent
    val s1 = java.lang.Long.numberOfLeadingZeros(m1) - 1
    val s2 = java.lang.Long.numberOfLeadingZeros(m2) - 1
    val s = s1 + s2
    var m = m1 * m2
    if (s >= 62) { // the product is less than 2^64
      if (e < minExponent && m >>> 54 == 0L) return checkOverflow(roundSignificand(sign, m, minExponent - e, minExponent, rm, 0L), rm)
      if (m < 0L) { // is rounded to odd to be less than 2^63, that doesn't affect rounding because 2 more digits are dropped at least
        val q = (m >>> 1) / 5L // `Long.divideUnsigned` allocates on JDK 11
        m = -(q * 10L ^ m) >>> 63 | q
        e += 1
      }
      if (e >= minExponent) fromSignificand(sign, m, 398 - e, rm)
      else checkOverflow(roundToExponent(sign, m, minExponent - e, minExponent, rm), rm)
    } else {
      val hi = Math.multiplyHigh(m1 << s1, m2 << s2)
      val d = (extraDigitCounts(s & 63) + (hi >>> 4) >>> 58).toInt
      val q = ((Math.multiplyHigh(hi, reciprocalOf10(d)) + 2L) >>> ((d * 217706 >>> 16) + s - 66)) + 1L >>> 1
      val pow10 = powerOf10(d)
      packToExponent(sign, q, m - q * pow10 << 1, pow10, e + d, minExponent, rm)
    }
  }

  // Requires non-zero significands, see comments in `divideSignificands`
  private def divideToExponent(sign: Long, m1: Long, m2: Long, exponent: Int, minExponent: Int, rm: Int): Long = {
    val inv = 1.0 / m2.toDouble
    val ratio = m1.toDouble * inv
    val bits = java.lang.Double.doubleToRawLongBits(ratio) - 6L
    val k = (powersForDoubles((bits >>> 52).toInt - 959) - bits >> 53).toInt
    val q0 = (preciseDoublePow10s((k << 1) + 128) * ratio).toLong - 8L
    val r0 = pow10s(k) * m1 - q0 * m2
    val dq = (r0.toDouble * inv + 0.5000001).toInt
    packToExponent(sign, q0 + dq, r0 - dq * m2 << 1, m2, exponent - k, minExponent, rm)
  }

  // Requires a quotient of about 16 digits and its doubled remainder, see comments in `roundQuotient`
  private def packToExponent(sign: Long, q: Long, r: Long, d: Long, e: Int, minExponent: Int, rm: Int): Long =
    if (e > minExponent) packQuotient(sign, q, r, d, e, rm)
    else if (e == minExponent) packToSameExponent(sign, q, r, d, e, rm)
    else {
      val s = r >> 63
      val rest = ((d & s) << 1) + r // the doubled remainder after rounding down
      checkOverflow(roundSignificand(sign, q + s, minExponent - e, minExponent, rm, -rest >>> 62 & 2L), rm)
    }

  private def packToSameExponent(sign: Long, q: Long, r: Long, d: Long, e: Int, rm: Int): Long =
    if (hasSixteenDigits(q, r)) {
      if (Integer.compareUnsigned(e, 750) > 0) packAnyQuotient(sign, q, r, d, e, rm)
      else packRounded(sign, roundQuotient(sign, q, r, d, rm), e)
    } else { // two more digits keep the order of the rest with 0 and a half of the last digit
      val s = r >> 63
      val rest = ((d & s) << 1) + r
      var m = (q + s) * 100L
      if (rest > d) m += 51L
      else if (rest == d) m += 50L
      else if (rest > 0L) m += 1L
      checkOverflow(roundToExponent(sign, m, 2, e, rm), rm)
    }

  private def checkOverflow(x: Long, rm: Int): Long = {
    val infinity = 0x7800000000000000L
    if (rm == 7 && (x & infinity) == infinity) overflowOrUnderflowError() // RoundingMode.UNNECESSARY
    x
  }

  // See comments in `addFinite`, `packSum`, and `addRounded`
  private def addFinite(x: Long, y: Long, significand1: Long, significand2: Long, e1: Int, e2: Int, rm: Int): Long = {
    var m1 = significand1
    var m2 = significand2
    var de = e1 - e2
    val swap = de >> 31
    val dm = (m1 ^ m2) & swap
    m1 ^= dm
    m2 ^= dm
    de = (de ^ swap) - swap
    val signs = x ^ y
    val sign = signs & swap ^ x
    val neg = signs >> 63
    m2 = (m2 ^ neg) - neg
    val k = Math.multiplyHigh(0x4342000000000000L - java.lang.Double.doubleToRawLongBits(m1.toDouble), 1233L).toInt
    if (de <= k) packSum(sign, powerOf10(de) * m1 + m2, Math.min(e1, e2), rm)
    else if (m1 == 0L) packSum(sign, m2, Math.min(e1, e2), rm)
    else addRounded(sign & 0x8000000000000000L, m1, m2, Math.max(e1, e2), de, k, rm)
  }

  private def packSum(signOfFirst: Long, sum: Long, exponent: Int, rm: Int): Long = {
    val s = sum >> 63
    val m = (sum ^ s) - s
    val sign = (signOfFirst ^ s) & 0x8000000000000000L
    if (m <= 9999999999999999L) packExact(sign, m, exponent, rm)
    else {
      val q = Math.multiplyHigh(m + 5L, 7378697629483820647L) >>> 2
      packQuotient(sign, q, m - q * 10L << 1, 10L, exponent + 1, rm)
    }
  }

  private def addRounded(sign: Long, m1: Long, m2: Long, e: Int, de: Int, k: Int, rm: Int): Long = {
    val scaled = powerOf10(k) * m1
    val digits = de - k
    val d = Math.min(digits, 17)
    val q = ((Math.multiplyHigh(m2 << 9, reciprocalOf10(d)) + 2L) >> ((d * 217706 >>> 16) + 7)) + 1L >> 1
    val pow10 = powerOf10(d)
    val sum = q + scaled
    var r = m2 - pow10 * q << 1
    val ek = e - k
    if (Integer.compareUnsigned(ek, 750) > 0 || !hasSixteenDigits(sum, r)) {
      if (digits > 17) r = java.lang.Long.signum(m2) // the exact remainder is less, so only its sign matters
      val s = (r >> 63) + sum >> 63 // -1 when the second argument is greater by the absolute value
      packAnyQuotient(s & 0x8000000000000000L ^ sign, (sum ^ s) - s, (r ^ s) - s, pow10, ek, rm)
    } else {
      val m = roundQuotient(sign, sum, r, pow10, rm)
      val dm = m ^ scaled
      val changed = (dm | -dm) >> 63
      pack(sign, (m1 ^ m) & changed ^ m1, e - (changed.toInt & k))
    }
  }

  // Requires non-zero significands, see comments in `fmaFinite`
  private def fmaFinite(sign: Long, m1: Long, m2: Long, m3: Long, z: Long, e: Int, e3: Int, rm: Int): Long = {
    val s = java.lang.Long.numberOfLeadingZeros(m1) + java.lang.Long.numberOfLeadingZeros(m2) - 2
    val de = e - e3
    if (s >= 73 && e >= 0) addFinite(sign, z, m1 * m2, m3, e, e3, rm)
    else if (de >= 0) fmaLow(sign, m1, m2, m3, (z ^ sign) >> 63, de, e3, rm)
    else fmaHigh(sign, m1, m2, m3, (z ^ sign) >> 63, -de, e, rm)
  }

  private def fmaLow(sign: Long, m1: Long, m2: Long, m3: Long, neg: Long, de: Int, e: Int, rm: Int): Long =
    scaleForFmaLow(m1, m2, m3, neg, de, e)((hi, lo, sticky, e) => roundWide(sign, hi, lo, sticky, e, rm))

  // Tiny products can affect the result for all modes, except those that round to nearest
  private def fmaHigh(sign: Long, m1: Long, m2: Long, m3: Long, neg: Long, de: Int, e: Int, rm: Int): Long =
    scaleForFmaHigh(m1, m2, m3, neg, de, e)((_, _) => 0L, 2147483647,
      (scaled, n) => {
        val signOfSum = neg & 0x8000000000000000L ^ sign
        if (n > 33 && (rm & 6) == 4) pack(signOfSum, m3, e + de) // RoundingMode.HALF_UP or RoundingMode.HALF_DOWN
        else fmaFar(signOfSum, m1, m2, scaled, neg, n, e, rm)
      },
      (hi, lo) => roundWide(sign, hi, lo, 0L, e, rm))

  @noinline
  private def fmaFar(sign: Long, m1: Long, m2: Long, z: Long, neg: Long, de: Int, e: Int, rm: Int): Long =
    addToFar(m1, m2, z, neg, de, e)((sum, sticky, e) => roundWide(sign, 0L, sum, sticky, e, rm))

  private def roundWide(signOfSum: Long, high: Long, low: Long, sticky: Long, e: Int, rm: Int): Long =
    estimateWide(signOfSum, high, low)((sign, lo) => packExact(sign, lo, e, rm),
      (sign, q, r, pow10, d) => packQuotient(sign, q, (r << 1) + sticky, pow10, e + d, rm))

  // Supports quotients with any number of digits and any exponents. Adds more digits to have 18 of them at least, then makes the last
  // one odd if the rest isn't 0. That doesn't affect the following rounding because 2 digits are rounded off at least
  @noinline
  private def packAnyQuotient(sign: Long, q: Long, r: Long, d: Long, e: Int, rm: Int): Long = {
    if ((q | r) == 0L) return 0x31C0000000000000L
    val s = r >> 63
    var m = q + s
    var rest = (r >> 1) + (d & s) // is not negative
    var scale = 398 - e
    while (m < 100000000000000000L) { // `Long.divideUnsigned` isn't used for values up to 10^19, because it allocates on JDK 11
      val digit = rest * 5L / d << 1 // an even digit that can be less by 1
      rest = rest * 10L - digit * d // is less than 2 * d
      val correction = d - rest - 1L >> 63
      rest -= correction & d
      m = m * 10L + digit - correction
      scale += 1
    }
    if (rest != 0L || (r & 1L) != 0L) m |= 1L
    fromSignificand(sign, m, scale, rm)
  }

  // Requires a significand and an index of the power of 10
  private inline def positiveToFloat(m: Long, i: Int): Float = {
    val z = m.toDouble * preciseDoublePow10s(i) // has the relative error that is less than 2^-51
    var f = (z * 0.9999999999999991).toFloat
    if (f != (z * 1.0000000000000009).toFloat) f = roundToFloat(m, i) // is too close to a tie
    f
  }

  // Requires a significand and an index of the power of 10
  @noinline
  private def roundToFloat(m: Long, i: Int): Float = {
    val d = m.toDouble
    val pow10 = preciseDoublePow10s(i)
    val p = d * pow10
    // The exact product is a sum of `p` and `r` with the relative error that is less than 2^-100, while the minimal non-zero
    // relative distance to a half between floats is 2^-82.7 for all values
    val r = productError(d, pow10, p) + (preciseDoublePow10s(i + 1) * d + (m - d.toLong).toDouble * pow10)
    val z = p + r
    val rest = p - z + r // is exact
    var bits = java.lang.Double.doubleToRawLongBits(z)
    if (Math.abs(rest) > z * 2.5E-29) bits = bits + (java.lang.Double.doubleToRawLongBits(rest) >> 63) | 1L // is rounded to odd
    java.lang.Double.longBitsToDouble(bits).toFloat
  }

  // Exceptions are thrown without stack traces, use the `-Dscala.control.noTraceSuppression=true` JVM option to get them

  @noinline
  private def overflowOrUnderflowError(): Nothing = throw new ArithmeticException("overflow or underflow") with NoStackTrace

  @noinline
  private def roundingError(): Nothing = throw new ArithmeticException("rounding necessary") with NoStackTrace

  @noinline
  private def illegalRangeError(): Nothing = throw new IllegalArgumentException("`min` is greater than `max`") with NoStackTrace

  @noinline
  private def numberFormatError(): Nothing = throw new NumberFormatException("illegal number") with NoStackTrace

  @noinline
  private def nonFiniteNumberError(): Nothing = throw new IllegalArgumentException("non-finite number") with NoStackTrace

  /**
    * For the high bits `i` of positive doubles from 2^-64 to 2^64: (powersForDoubles(i) - bits) >> 53 is the power of
    * 10 to scale the double to the range from 10^15 to 10^16. Thresholds are minimal doubles that aren't less than powers
    * of 10. Is precalculated by:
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
    * val powersForDoubles: Array[Long] = Array.tabulate(128) { i =>
    *   val min = i + 959L << 52
    *   val (n, threshold) = Iterator.from(-20).map { n =>
    *     var bits = java.lang.Double.doubleToRawLongBits(s"1e$n".toDouble)
    *     if (pow10Error(n) > 0.0) bits += 1L
    *     (n, bits)
    *   }.find(_._2 > min).get
    *   Math.min(threshold, (1L << 52) + min) + (16L - n << 53) - 1L
    * }
    * }}}
    */
  private val powersForDoubles: Array[Long] = Array(
    4638008091910525612L, 4634204016564240383L, 4638707616191610879L, 4643211215818981375L, 4643899913050145707L,
    4643211215818981375L, 4647714815446351871L, 4649701586892149910L, 4647714815446351871L, 4652218415073722367L,
    4655827779287812540L, 4652218415073722367L, 4656722014701092863L, 4661225614328463359L, 4661792617102005781L,
    4661225614328463359L, 4665729213955833855L, 4667563867329604507L, 4665729213955833855L, 4670232813583204351L,
    4673652030207260289L, 4670232813583204351L, 4674736413210574847L, 4679240012837945343L, 4679688173367716369L,
    4679240012837945343L, 4683743612465315839L, 4685429713034372245L, 4683743612465315839L, 4688247212092686335L,
    4691480737710849466L, 4688247212092686335L, 4692750811720056831L, 4697254411347427327L, 4697586514998515348L,
    4697254411347427327L, 4701758010974797823L, 4703299040445500473L, 4701758010974797823L, 4706261610602168319L,
    4709313797347389256L, 4706261610602168319L, 4710765210229538815L, 4715268809856909311L, 4715487576712408461L,
    4715268809856909311L, 4719772409484279807L, 4721171767960496368L, 4719772409484279807L, 4724276009111650303L,
    4727151107113763628L, 4724276009111650303L, 4728779608739020799L, 4733283208366391295L, 4733391294757448187L,
    4733283208366391295L, 4737786807993761791L, 4739047815889425530L, 4737786807993761791L, 4742290407621132287L,
    4744992567397554585L, 4742290407621132287L, 4746794007248502783L, 4751297606875873279L, 4746794007248502783L,
    4751297606875873279L, 4755801206503243775L, 4756927106410086399L, 4755801206503243775L, 4760304806130614271L,
    4762838080921010175L, 4760304806130614271L, 4764808405757984767L, 4769100899152822271L, 4764808405757984767L,
    4769312005385355263L, 4773815605012725759L, 4774809563524235263L, 4773815605012725759L, 4778319204640096255L,
    4780687552686325759L, 4778319204640096255L, 4782822804267466751L, 4786909139232096255L, 4782822804267466751L,
    4787326403894837247L, 4791830003522207743L, 4792695113014837247L, 4791830003522207743L, 4796333603149578239L,
    4798540889922207743L, 4796333603149578239L, 4800837202776948735L, 4804722211149578239L, 4800837202776948735L,
    4805340802404319231L, 4809844402031689727L, 4810583682404319231L, 4809844402031689727L, 4814348001659060223L,
    4816398002031689727L, 4814348001659060223L, 4818851601286430719L, 4822540001659060223L, 4818851601286430719L,
    4823355200913801215L, 4827858800541171711L, 4828475200913801215L, 4827858800541171711L, 4832362400168542207L,
    4834258800541171711L, 4832362400168542207L, 4836865999795912703L, 4840362400168542207L, 4836865999795912703L,
    4841369599423283199L, 4845873199050653695L, 4846369599423283199L, 4845873199050653695L, 4850376798678024191L,
    4852123199050653695L, 4850376798678024191L, 4854880398305394687L, 4858189298678024191L, 4854880398305394687L,
    4859383997932765183L, 4863887597560135679L, 4864266810432765183L
  )

  /**
    * Powers of 10 from 10^-64 to 10^63 as unevaluated sums of 2 doubles, the relative error is less than 2^-102. Is
    * precalculated by:
    * {{{
    * val preciseDoublePow10s: Array[Double] = Array.tabulate(256) { i =>
    *   val n = (i >> 1) - 64
    *   if ((i & 1) != 0) pow10Error(n)
    *   else s"1e$n".toDouble
    * }
    * }}}
    */
  private val preciseDoublePow10s: Array[Double] = Array(
    1.0E-64, 3.469426116645307E-81, 1.0E-63, -6.6510839088559944E-80, 1.0E-62, -3.9522812353889814E-79, 1.0E-61,
    -3.9522812353889814E-78, 1.0E-60, 2.9566536086865747E-77, 1.0E-59, -2.5704942665738702E-76, 1.0E-58,
    -2.57049426657387E-75, 1.0E-57, 4.504255013759499E-74, 1.0E-56, -3.9854441226405437E-73, 1.0E-55,
    5.423954167728123E-73, 1.0E-54, -3.079876214757872E-71, 1.0E-53, -3.0798762147578723E-70, 1.0E-52,
    -7.616223705782344E-70, 1.0E-51, -7.616223705782343E-69, 1.0E-50, -7.616223705782342E-68, 1.0E-49,
    6.360053438741615E-66, 1.0E-48, 2.5618263404376953E-65, 1.0E-47, 2.5618263404376953E-64, 1.0E-46,
    -2.2999043453913218E-63, 1.0E-45, 1.5894802032718922E-62, 1.0E-44, 4.700987842202462E-61, 1.0E-43,
    -7.74504271351982E-60, 1.0E-42, -3.7623129356886902E-59, 1.0E-41, -5.761291134237854E-59, 1.0E-40,
    7.070712060011984E-57, 1.0E-39, 7.070712060011986E-56, 1.0E-38, 3.808059826012723E-55, 1.0E-37,
    -6.632427322784917E-54, 1.0E-36, 5.896157255772251E-53, 1.0E-35, -7.857545194582381E-53, 1.0E-34,
    7.23253961081835E-51, 1.0E-33, -5.596730997624191E-50, 1.0E-32, -5.59673099762419E-49, 1.0E-31,
    -8.333642060758599E-48, 1.0E-30, -8.333642060758599E-47, 1.0E-29, 5.679342582489572E-46, 1.0E-28,
    2.876745653839938E-45, 1.0E-27, -3.849486974919184E-44, 1.0E-26, -3.849486974919184E-43, 1.0E-25,
    -3.849486974919184E-42, 1.0E-24, 7.629950044829718E-41, 1.0E-23, 3.956530198510069E-40, 1.0E-22,
    -4.859677432657087E-39, 1.0E-21, 9.246254777210363E-38, 1.0E-20, 5.484672854579043E-37, 1.0E-19,
    2.475407316473987E-36, 1.0E-18, -7.154242405462193E-35, 1.0E-17, -7.154242405462192E-34, 1.0E-16,
    2.0902213275965398E-33, 1.0E-15, -7.770539987666108E-32, 1.0E-14, 1.1806906454401013E-32, 1.0E-13,
    -3.037374556340037E-30, 1.0E-12, 2.0113352370744385E-29, 1.0E-11, 6.050303071806019E-28, 1.0E-10,
    -3.643219731549774E-27, 1.0E-9, -6.228159145777985E-26, 1.0E-8, -2.092256083012847E-25, 1.0E-7,
    4.525188817411374E-24, 1.0E-6, 4.525188817411374E-23, 1.0E-5, -8.180305391403131E-22, 1.0E-4, -4.79217360238593E-21,
    0.001, -2.0816681711721686E-20, 0.01, -2.0816681711721684E-19, 0.1, -5.551115123125783E-18, 1.0, 0.0, 10.0, 0.0,
    100.0, 0.0, 1000.0, 0.0, 10000.0, 0.0, 100000.0, 0.0, 1000000.0, 0.0, 1.0E7, 0.0, 1.0E8, 0.0, 1.0E9, 0.0, 1.0E10,
    0.0, 1.0E11, 0.0, 1.0E12, 0.0, 1.0E13, 0.0, 1.0E14, 0.0, 1.0E15, 0.0, 1.0E16, 0.0, 1.0E17, 0.0, 1.0E18, 0.0, 1.0E19,
    0.0, 1.0E20, 0.0, 1.0E21, 0.0, 1.0E22, 0.0, 1.0E23, 8388608.0, 1.0E24, 1.6777216E7, 1.0E25, -9.05969664E8, 1.0E26,
    -4.764729344E9, 1.0E27, -1.3287555072E10, 1.0E28, 4.16880263168E11, 1.0E29, 8.566849142784E12, 1.0E30,
    -1.9884624838656E13, 1.0E31, 3.64103705034752E14, 1.0E32, -5.366162204393472E15, 1.0E33, 5.442476901295718E16,
    1.0E34, 5.4424769012957184E17, 1.0E35, 3.1366338920820244E18, 1.0E36, -4.242063737401796E19, 1.0E37,
    4.6123734179787886E20, 1.0E38, 2.251190176543966E21, 1.0E39, 6.029083362839682E22, 1.0E40, -3.037860284270037E23,
    1.0E41, -6.200086450407783E23, 1.0E42, -4.488571267807592E25, 1.0E43, -1.393721169594141E26, 1.0E44,
    -8.821361405306423E27, 1.0E45, 7.024271097546445E28, 1.0E46, 6.860180964052979E28, 1.0E47, -4.38458430450762E30,
    1.0E48, -4.38458430450762E31, 1.0E49, 5.3509723052451824E32, 1.0E50, -7.629769841091887E33, 1.0E51,
    6.779051325638372E33, 1.0E52, 6.779051325638372E34, 1.0E53, 6.779051325638373E35, 1.0E54, -7.829154040459625E37,
    1.0E55, -1.0235067020408552E38, 1.0E56, -9.190283508143379E39, 1.0E57, -4.834669211555366E40, 1.0E58,
    5.618805100255864E41, 1.0E59, 2.831211950439536E42, 1.0E60, 5.061286470292598E43, 1.0E61, 5.061286470292598E44,
    1.0E62, -3.5021996859431613E45, 1.0E63, -5.785795994272697E46
  )

  /**
    * 10^i modulo 2^64. Is precalculated by:
    * {{{
    * val pow10s: Array[Long] = Array.tabulate(33)(i => BigInteger.TEN.pow(i).longValue)
    * }}}
    */
  private val pow10s: Array[Long] = Array(
    1L, 10L, 100L, 1000L, 10000L, 100000L, 1000000L, 10000000L, 100000000L, 1000000000L, 10000000000L, 100000000000L,
    1000000000000L, 10000000000000L, 100000000000000L, 1000000000000000L, 10000000000000000L, 100000000000000000L,
    1000000000000000000L, -8446744073709551616L, 7766279631452241920L, 3875820019684212736L, 1864712049423024128L,
    200376420520689664L, 2003764205206896640L, 1590897978359414784L, -2537764290115403776L, -6930898827444486144L,
    4477988020393345024L, 7886392056514347008L, 5076944270305263616L, -4570789518076018688L, -8814407033341083648L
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
    * For the number of leading zeros of `m` that is less than 2^54: (digitCounts(nlz) + m) >> 58 is the number of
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
    * floor(2^(62 + bitLength(10^i)) / 10^i), values are in the range from 2^62 to 2^63. Is precalculated by:
    * {{{
    * val reciprocals: Array[Long] = Array.tabulate(32) { i =>
    *   val pow10 = BigInteger.TEN.pow(i)
    *   BigInteger.ONE.shiftLeft(pow10.bitLength + 62).divide(pow10).min(BigInteger.valueOf(Long.MaxValue)).longValue
    * }
    * }}}
    */
  private val reciprocals: Array[Long] = Array(
    9223372036854775807L, 7378697629483820646L, 5902958103587056517L, 4722366482869645213L, 7555786372591432341L,
    6044629098073145873L, 4835703278458516698L, 7737125245533626718L, 6189700196426901374L, 4951760157141521099L,
    7922816251426433759L, 6338253001141147007L, 5070602400912917605L, 8112963841460668169L, 6490371073168534535L,
    5192296858534827628L, 8307674973655724205L, 6646139978924579364L, 5316911983139663491L, 8507059173023461586L,
    6805647338418769269L, 5444517870735015415L, 8711228593176024664L, 6968982874540819731L, 5575186299632655785L,
    8920298079412249256L, 7136238463529799405L, 5708990770823839524L, 9134385233318143238L, 7307508186654514591L,
    5846006549323611672L, 4676805239458889338L
  )

  /**
    * The same as `reciprocals`, but for 10^(32 * i). Is precalculated by:
    * {{{
    * val bigReciprocals: Array[Long] = Array.tabulate(32) { i =>
    *   val pow10 = BigInteger.TEN.pow(i << 5)
    *   BigInteger.ONE.shiftLeft(pow10.bitLength + 62).divide(pow10).min(BigInteger.valueOf(Long.MaxValue)).longValue
    * }
    * }}}
    */
  private val bigReciprocals: Array[Long] = Array(
    9223372036854775807L, 7482888383134222941L, 6070840288205403346L, 4925250774549309901L, 7991676288808940112L,
    6483618076376551497L, 5260135901548373507L, 8535058474086213470L, 6924462078501391516L, 5617791046444737211L,
    9115387125737528424L, 7395280615202465726L, 5999764422859260971L, 4867587181993931859L, 7898111760534839586L,
    6407709512903441307L, 5198551558476917006L, 8435132164378446387L, 6843392224754420067L, 5552019367236568808L,
    9008666474695924286L, 7308698536898698110L, 5929520695799562682L, 4810598700221455407L, 7805642662134871221L,
    6332689667726300120L, 5137688229345504611L, 8336375766675632689L, 6763271516386836374L, 5487017726242726638L,
    8903195282092194484L, 7223130139707718735L
  )

  /**
    * ASCII codes of pairs of digits, the first digit is in the low byte. Is precalculated by:
    * {{{
    * val digitPairs: Array[Short] = Array.tabulate(100)(i => ((i % 10 + '0') << 8 | i / 10 + '0').toShort)
    * }}}
    */
  private val digitPairs: Array[Short] = Array(
    12336, 12592, 12848, 13104, 13360, 13616, 13872, 14128, 14384, 14640, 12337, 12593, 12849, 13105, 13361, 13617, 13873,
    14129, 14385, 14641, 12338, 12594, 12850, 13106, 13362, 13618, 13874, 14130, 14386, 14642, 12339, 12595, 12851, 13107,
    13363, 13619, 13875, 14131, 14387, 14643, 12340, 12596, 12852, 13108, 13364, 13620, 13876, 14132, 14388, 14644, 12341,
    12597, 12853, 13109, 13365, 13621, 13877, 14133, 14389, 14645, 12342, 12598, 12854, 13110, 13366, 13622, 13878, 14134,
    14390, 14646, 12343, 12599, 12855, 13111, 13367, 13623, 13879, 14135, 14391, 14647, 12344, 12600, 12856, 13112, 13368,
    13624, 13880, 14136, 14392, 14648, 12345, 12601, 12857, 13113, 13369, 13625, 13881, 14137, 14393, 14649
  )

  /**
    * For products in the range from 2^(124 - s) to 2^(126 - s), that contains one power of 10 at most, and for `hi` that
    * is the high 64 bits of the product shifted left by `s`: (extraDigitCounts(s & 63) + (hi >>> 4)) >>> 58 is the number of
    * digits over 16. Products that are less than a power of 10 by 2^-56 of it can get an extra digit, but are rounded to
    * it anyway. Values of `s` are from 16 to 72, so only their 6 lowest bits are used as indexes. Is precalculated by:
    * {{{
    * val extraDigitCounts: Array[Long] = Array.tabulate(64) { i =>
    *   var s = i
    *   if (i < 16) s += 64
    *   if (s > 72) 0L // isn't used
    *   else {
    *     val min = BigInteger.ONE.shiftLeft(124 - s)
    *     val n = Iterator.from(0).find(i => BigInteger.TEN.pow(i).compareTo(min) >= 0).get
    *     ((n - 15L) << 58) - BigInteger.TEN.pow(n).shiftLeft(s).shiftRight(68).min(BigInteger.ONE.shiftLeft(58)).longValue
    *   }
    * }
    * }}}
    */
  private val extraDigitCounts: Array[Long] = Array(
    864691128455135232L, 739691128455135232L, 614691128455135232L, 576460752303423488L, 476460752303423488L,
    376460752303423488L, 288230376151711744L, 208230376151711744L, 128230376151711744L, 0L, 0L, 0L, 0L, 0L, 0L, 0L,
    4966102165805780084L, 4899916394579099648L, 4811098552609087125L, 4722280710639074602L, 4611686018427387904L,
    4611686018427387904L, 4469577471275367867L, 4327468924123347830L, 4323455642275676160L, 4209768804554060131L,
    4096081966832444101L, 4035225266123964416L, 3944275795946671593L, 3853326325769378769L, 3746994889972252672L,
    3674235313830418413L, 3601475737688584154L, 3458764513820540928L, 3458764513820540928L, 3342349191993606114L,
    3225933870166671300L, 3170534137668829184L, 3077401880207281333L, 2984269622745733481L, 2882303761517117440L,
    2807797955547879159L, 2733292149578640878L, 2594073385365405696L, 2594073385365405696L, 2474864095814624446L,
    2355654806263843196L, 2305843009213693952L, 2210475577573068952L, 2115108145932443952L, 2017612633061982208L,
    1941318687749482208L, 1865024742436982208L, 1729382256910270464L, 1729382256910270464L, 1607311944410270464L,
    1485241631910270464L, 1441151880758558720L, 1343495630758558720L, 1245839380758558720L, 1152921504606846976L,
    1074796504606846976L, 996671504606846976L, 864691128455135232L
  )
}
