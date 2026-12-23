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
import scala.reflect.ClassTag
import scala.scalajs.js
import scala.util.control.NoStackTrace

/**
  * A 64-bit decimal floating-point number of the IEEE 754-2008 standard that is stored without boxing as `Long` bits in
  * the binary integer significand (BID) format.
  *
  * Has up to 16 significant digits, finite non-zero values have absolute values from `1E-398` to
  * `9.999999999999999E+384`. Values that differ by trailing zeros only, like `1.0` and `1.00`, have different bits but
  * are numerically equal.
  *
  * There are no implicit conversions from or to other numeric types, because they can round silently.
  *
  * `==`, `!=`, `hashCode`, and `toString` cannot be redefined for opaque types, so they work with bits as for `Long`.
  * Use `===` and `!==` to compare numeric values, and `toPlainString` or `toScientificString` to print them. To forbid
  * `==` and `!=` at compile time, use `import scala.language.strictEquality` or the `-language:strictEquality` compiler
  * option: an instance of `CanEqual` isn't provided intentionally.
  */
opaque type Decimal64 = Long

/**
  * Constructors, conversions, arithmetic, and comparison operations for [[Decimal64]] values.
  *
  * All operations accept any bits, including non-canonical encodings. Exceptions are thrown without stack traces.
  */
object Decimal64 {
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
    * Allows creation of `Array[Decimal64]` values that are arrays of primitives (`long[]`) in runtime.
    */
  implicit val decimal64ClassTag: ClassTag[Decimal64] = ClassTag.Long

  /**
    * Orders values numerically by `compareTo` for sorting and sorted collections: values that differ by trailing zeros
    * only are equal, and NaNs are greater than any other value.
    */
  implicit val decimal64Ordering: Ordering[Decimal64] = new Ordering[Decimal64] {
    override def compare(x: Decimal64, y: Decimal64): Int = Decimal64.compareTo(x)(y)
  }

  /**
    * Returns a value with the provided bits without any checks or changes.
    *
    * @param value the bits in the binary integer significand format
    * @return a value with the same bits
    */
  def fromUnderlying(value: Long): Decimal64 = value

  /**
    * Parses a decimal number with an optional sign, fraction, and exponent, like `-1.23E+4`, rounding half to even to 16
    * significant digits (or less for subnormal values). Keeps trailing zeros of numbers that have up to 16 digits, and signs
    * of zeros. Overflows to infinity and underflows to zero. Also, supports `NaN`, and `Infinity` with an optional sign.
    *
    * @param s the string to parse
    * @return the nearest value
    * @throws java.lang.NumberFormatException if the string has another format
    */
  def fromString(s: String): Decimal64 = parse(s, RoundingMode.HALF_EVEN)

  /**
    * Parses in the same way as `fromString` does, but exactly.
    *
    * @param s the string to parse
    * @return a numerically equal value
    * @throws java.lang.NumberFormatException if the string has another format
    * @throws java.lang.ArithmeticException if the number cannot be represented exactly
    */
  def fromStringExact(s: String): Decimal64 = parse(s, RoundingMode.UNNECESSARY)

  /**
    * Converts from `Int`, always exactly. Keeps trailing zeros.
    *
    * @param x the number to convert
    * @return a value with the zero scale
    */
  def fromInt(x: Int): Decimal64 = long(x & 0x80000000 | 0x31C00000, Math.abs(x))

  /**
    * Converts from `Long`, rounding half to even to 16 significant digits. Keeps trailing zeros of numbers that have up
    * to 16 digits.
    *
    * @param x the number to convert
    * @return the nearest value
    */
  def fromLong(x: Long): Decimal64 = fromLong(x, RoundingMode.HALF_EVEN)

  /**
    * Converts from `Long`, rounding to 16 significant digits. Keeps trailing zeros of numbers that have up to 16 digits.
    *
    * @param x the number to convert
    * @param roundingMode the rounding mode
    * @return the rounded value
    * @throws java.lang.ArithmeticException if the rounding mode is `RoundingMode.UNNECESSARY`, but rounding is required
    */
  def fromLong(x: Long, roundingMode: RoundingMode): Decimal64 = {
    val m = Math.abs(x) // is still negative for the minimal value
    if (m >>> 53 == 0L) x & 0x8000000000000000L | 0x31C0000000000000L | m
    else fromLargeLong(x, 398L, roundingMode)
  }

  /**
    * Converts from `Long` exactly. Keeps trailing zeros of numbers that have up to 16 digits.
    *
    * @param x the number to convert
    * @return a numerically equal value
    * @throws java.lang.ArithmeticException if the number has more than 16 significant digits, not counting trailing
    * zeros
    */
  def fromLongExact(x: Long): Decimal64 = fromLong(x, RoundingMode.UNNECESSARY)

  /**
    * Converts from an unscaled value and a scale, rounding `unscaledValue * 10^-scale` half to even to 16 significant
    * digits (or less for subnormal values). Keeps trailing zeros when they fit. Overflows to infinity and underflows to
    * zero.
    *
    * @param unscaledValue the signed significand, can have more than 16 digits
    * @param scale the scale, can be any number
    * @return the nearest value
    */
  def fromUnscaled(unscaledValue: Long, scale: Int): Decimal64 = fromUnscaled(unscaledValue, scale, RoundingMode.HALF_EVEN)

  /**
    * Converts from an unscaled value and a scale, rounding `unscaledValue * 10^-scale` to 16 significant digits (or less for
    * subnormal values). Keeps trailing zeros when they fit. Overflows to infinity for all rounding modes, except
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
    val m = Math.abs(unscaledValue) // is still negative for the minimal value
    val e = 398 - scale // is out of the supported range in case of overflow too
    if (m >>> 53 == 0L && Integer.compareUnsigned(e, 767) <= 0) e.toLong << 53 | unscaledValue & 0x8000000000000000L | m
    else fromAnyUnscaled(unscaledValue, scale, roundingMode)
  }

  /**
    * Converts from an unscaled value and a scale exactly. Keeps trailing zeros when they fit.
    *
    * @param unscaledValue the signed significand, can have more than 16 digits
    * @param scale the scale, can be any number
    * @return a value that is numerically equal to `unscaledValue * 10^-scale`
    * @throws java.lang.ArithmeticException if rounding is required or in case of overflow or underflow
    */
  def fromUnscaledExact(unscaledValue: Long, scale: Int): Decimal64 =
    fromUnscaled(unscaledValue, scale, RoundingMode.UNNECESSARY)

  /**
    * Converts from `Double`, rounding the exact binary value half to even to 16 significant digits. The result is canonized.
    * Decimal numbers that have up to 15 significant digits are restored, so `0.1` is converted to `0.1`.
    *
    * @param x the number to convert
    * @return the nearest value, infinity for infinities, or NaN for NaNs
    */
  def fromDouble(x: Double): Decimal64 = {
    val absX = Math.abs(x)
    if (absX >= 1E-32 && absX < 1E32) {
      val n = decimalExponents((java.lang.Double.doubleToRawLongBits(absX) >>> 52).toInt - 916)
      var k = 15 - n
      if (absX >= doubleThresholds(n + 33)) k -= 1 // from -16 to 47
      val pow10 = preciseDoublePow10s(k + 64)
      val p = absX * pow10 // from 10^15 to 10^16, the exact product is a sum of it and the error term below
      val q = Math.floor(p)
      val d = productError(absX, pow10, p) + absX * preciseDoublePow10s(k + 192) + (p - q) + 0.5
      val r = Math.floor(d) // from -1 to 2
      if (Math.abs(d - r - 0.5) > 0.499999999999) fromAnyDouble(x) // is too close to a tie
      else {
        var sign = 0
        if (x < 0.0) sign = 0x80000000
        val m = q + r
        if (m <= 9007199254740991.0) packDouble(sign, m, 398 - k)
        else packLong(sign, long(q) + r.toInt, 398 - k)
      }
    } else fromAnyDouble(x)
  }

  /**
    * Converts from `java.math.BigDecimal`, rounding half to even to 16 significant digits (or less for subnormal
    * values). Keeps trailing zeros when they fit. Overflows to infinity and underflows to zero.
    *
    * @param x the number to convert
    * @return the nearest value
    */
  def fromBigDecimal(x: BigDecimal): Decimal64 = fromBigDecimal(x, RoundingMode.HALF_EVEN)

  /**
    * Converts from `java.math.BigDecimal` exactly. Keeps trailing zeros when they fit.
    *
    * @param x the number to convert
    * @return a numerically equal value
    * @throws java.lang.ArithmeticException if rounding is required or in case of overflow or underflow
    */
  def fromBigDecimalExact(x: BigDecimal): Decimal64 = fromBigDecimal(x, RoundingMode.UNNECESSARY)

  /**
    * Returns bits of the provided value without any changes.
    *
    * @param x the value to convert
    * @return the bits in the binary integer significand format
    */
  def toUnderlying(x: Decimal64): Long = x

  // Arithmetic operations round half to even to 16 significant digits (or less for subnormal values) without double rounding.
  // Any arguments are supported, but results are always canonized, so zeros are positive with the zero scale and NaNs have
  // no payload.
  extension (x: Decimal64) {
    /**
      * Returns the absolute value. Clears the sign bit only, so is always exact and keeps trailing zeros.
      *
      * @return the value without the sign, including zeros, infinities, and NaNs
      */
    def abs: Decimal64 = x & 0x7FFFFFFFFFFFFFFFL

    /**
      * Returns the negated value. Inverts the sign bit only, so is always exact and keeps trailing zeros.
      *
      * @return the value with the opposite sign, including zeros, infinities, and NaNs
      */
    def unary_- : Decimal64 = x ^ 0x8000000000000000L

    /**
      * Adds values, rounding the exact sum half to even to 16 significant digits. The result is canonized.
      *
      * @param y the value to add
      * @return the sum, or NaN if any argument is NaN or arguments are infinities with different signs
      */
    def +(y: Decimal64): Decimal64 = fastAdd(x, y)

    /**
      * Subtracts values, rounding the exact difference half to even to 16 significant digits. The result is canonized.
      *
      * @param y the value to subtract
      * @return the difference, or NaN if any argument is NaN or arguments are infinities with the same sign
      */
    def -(y: Decimal64): Decimal64 = fastAdd(x, y ^ 0x8000000000000000L)

    /**
      * Multiplies values, rounding the exact product half to even to 16 significant digits (or less for subnormal
      * values). The result is canonized, overflows to infinity, and underflows to zero.
      *
      * @param y the value to multiply by
      * @return the product, or NaN if any argument is NaN or zero is multiplied by infinity
      */
    def *(y: Decimal64): Decimal64 = fastMultiply(x, y)

    /**
      * Divides values, rounding the exact quotient half to even to 16 significant digits (or less for subnormal
      * values). The result is canonized, overflows to infinity, and underflows to zero. Never throws exceptions.
      *
      * @param y the value to divide by
      * @return the quotient, infinity if a non-zero value is divided by zero, or NaN if any argument is NaN or both of
      *         them are zeros or infinities
      */
    def /(y: Decimal64): Decimal64 = fastDivide(x, y)

    /**
      * Returns the remainder of the division truncated to an integer, as `%` for `Double` and `BigDecimal.remainder` do. Is
      * always exact, the result is canonized and has the sign of this value.
      *
      * @param y the value to divide by
      * @return the remainder, this value if `y` is infinite, or NaN if any argument is NaN, this value is infinite, or `y` is
      *         zero
      */
    def %(y: Decimal64): Decimal64 = fastRemainder(x, y)

    /**
      * Multiplies by `y` and adds `z`, rounding the exact result only once: half to even to 16 significant digits (or less
      * for subnormal values). The result is canonized, overflows to infinity, and underflows to zero.
      *
      * @param y the value to multiply by
      * @param z the value to add to the product
      * @return `x * y + z`, or NaN if any argument is NaN, zero is multiplied by infinity, or an infinite product is added to
      *         the infinity with a different sign
      */
    def fma(y: Decimal64, z: Decimal64): Decimal64 = fastFma(x, y, z)

    /**
      * Rounds to the provided number of digits after the decimal point. The result is canonized, so has no trailing zeros up
      * to that scale, unlike results of `BigDecimal.setScale`. Values that have no digits to round, infinities, and NaNs are
      * just canonized. Overflows to infinity.
      *
      * @param scale the number of digits after the decimal point to keep: 0 to round to an integer, or negative to round to
      *              tens, hundreds, etc.
      * @param roundingMode the rounding mode
      * @return the rounded value
      * @throws java.lang.ArithmeticException if the rounding mode is `RoundingMode.UNNECESSARY`, but rounding is required
      */
    def round(scale: Int, roundingMode: RoundingMode): Decimal64 = {
      val h = (x >>> 32).toInt
      val e = h >>> 21 & 0x3FF
      val minExponent = 398 - Math.max(Math.min(scale, 398), -999)
      if (e > 750 || minExponent > 750) roundLarge(x, minExponent, roundingMode)
      else {
        val sign = h & 0x80000000
        val m = (h & 0x1FFFFF) * dp(DP32) + unsigned(x.toInt)
        if (e >= minExponent) packDouble(sign, m, e)
        else {
          val pow10 = dp(Math.min(minExponent - e, 17))
          var q = Math.floor(m / pow10)
          val r = m - q * pow10 // exact
          val half = pow10 * 0.5
          var threshold = half // the minimal remainder to round away from zero
          val mode = roundingMode.ordinal
          if (mode == 6) { // RoundingMode.HALF_EVEN
            if ((low32(q) & 1) == 0) threshold += 1.0
          } else if (mode != 4) threshold = roundingThreshold(sign, r, half, mode) // RoundingMode.HALF_UP
          if (r >= threshold) q += 1.0
          packDouble(sign, q, minExponent)
        }
      }
    }

    // Comparison operations scale the significand of the argument with the greater exponent by the difference of exponents.
    // Results are exact because the other significand is less than 2^53, while rounded products are not less than 2^53.

    /**
      * Compares numeric values, so zeros and values that differ by trailing zeros only are equal. NaNs are equal to
      * each other and greater than any other value, as for `java.lang.Double.compare`.
      *
      * @param y the value to compare with
      * @return a negative number, zero, or a positive number if this value is less than, equal to, or greater than `y`
      */
    def compareTo(y: Decimal64): Int =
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
    def <(y: Decimal64): Boolean =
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
    def <=(y: Decimal64): Boolean =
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
    def >(y: Decimal64): Boolean = Decimal64.<(y)(x)

    /**
      * Checks if this value is numerically greater than or equal to `y`.
      *
      * @param y the value to compare with
      * @return the result of the check, always `false` if any argument is NaN
      */
    def >=(y: Decimal64): Boolean = Decimal64.<=(y)(x)

    /**
      * Checks if values are numerically equal, unlike `==` that compares bits. Zeros and values that differ by trailing
      * zeros only are equal.
      *
      * @param y the value to compare with
      * @return the result of the check, always `false` if any argument is NaN
      */
    def ===(y: Decimal64): Boolean =
      if (isLarge(x, y)) equalAny(x, y)
      else {
        val de = biasedExponent(x) - biasedExponent(y)
        val a = signedSignificand(x) * dp(Math.min(Math.max(de, 0), 16))
        val b = signedSignificand(y) * dp(Math.min(Math.max(-de, 0), 16))
        a == b
      }

    /**
      * Checks if values are not numerically equal, unlike `!=` that compares bits.
      *
      * @param y the value to compare with
      * @return the result of the check, always `true` if any argument is NaN
      */
    def !==(y: Decimal64): Boolean = !Decimal64.===(x)(y)

    /**
      * Returns the numerically least of two values.
      *
      * @param y the value to compare with
      * @return the canonized least value, or NaN if any argument is NaN
      */
    def min(y: Decimal64): Decimal64 = {
      var z = y
      if (isLarge(x, y)) {
        if (isLess(x, y, 0) || ((x >>> 32).toInt & 0x7C000000) == 0x7C000000) z = x
      } else if (isLessFinite(x, y)) z = x
      Decimal64.canonize(z)
    }

    /**
      * Returns the numerically greatest of two values.
      *
      * @param y the value to compare with
      * @return the canonized greatest value, or NaN if any argument is NaN
      */
    def max(y: Decimal64): Decimal64 = {
      var z = x
      if (isLarge(x, y)) {
        if (isLess(x, y, 0) || ((y >>> 32).toInt & 0x7C000000) == 0x7C000000) z = y
      } else if (isLessFinite(x, y)) z = y
      Decimal64.canonize(z)
    }

    /**
      * Limits this value by the provided range.
      *
      * @param min the least value of the range
      * @param max the greatest value of the range
      * @return the canonized nearest value of the range, or NaN if any argument is NaN
      * @throws java.lang.IllegalArgumentException if `min` is greater than `max` and this value is not NaN
      */
    def clamp(min: Decimal64, max: Decimal64): Decimal64 =
      if (isLarge(x, min) || isLarge(max, max)) clampAny(x, min, max)
      else {
        if (isLessFinite(max, min)) illegalRangeError()
        var z = x
        if (isLessFinite(x, min)) z = min
        else if (isLessFinite(max, x)) z = max
        Decimal64.canonize(z)
      }

    /**
      * Checks if this value is NaN.
      *
      * @return the result of the check
      */
    def isNaN: Boolean = ((x >>> 32).toInt & 0x7C000000) == 0x7C000000

    /**
      * Checks if this value is zero with any sign and scale.
      *
      * @return the result of the check
      */
    def isZero: Boolean = {
      val h = (x >>> 32).toInt
      if ((h & 0x60000000) == 0x60000000) (h & 0x78000000) != 0x78000000 && isNonCanonical(h & 0x7FFFF | 0x200000, x.toInt)
      else (h & 0x1FFFFF | x.toInt) == 0
    }

    /**
      * Returns the sign of this value.
      *
      * @return -1, 0, or 1 if this value is less than, equal to, or greater than zero, or 0 for NaN
      */
    def signum: Int = {
      val h = (x >>> 32).toInt
      if ((h & 0x60000000) == 0x60000000) largeSignum(x)
      else {
        var s = 0
        if ((h & 0x1FFFFF | x.toInt) != 0) s = h >> 31 | 1
        s
      }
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
      val e = h >>> 21 & 0x3FF
      if (e <= 398 && e > 375) truncate(h, x.toInt, e).toInt
      else if (e > 398 && e <= 420) scaleUp(h, x.toInt, e).toInt // is limited by the minimal and maximal values
      else truncateToLong(x).toDouble.toInt // the last conversion returns the minimal or maximal value in case of overflow
    }

    /**
      * Converts to `Long`, discarding the fractional part, as `Double.toLong` does.
      *
      * @return the integer part, `Long.MinValue` or `Long.MaxValue` in case of overflow or infinity, or 0 for NaN
      */
    def toLong: Long = {
      val h = (x >>> 32).toInt
      val e = h >>> 21 & 0x3FF
      if (e <= 398 && e > 375) truncate(h, x.toInt, e).toLong
      else {
        var z = 9007199254740992.0
        if (e > 398 && e <= 420) z = scaleUp(h, x.toInt, e)
        if (Math.abs(z) < 9007199254740992.0) z.toLong
        else truncateToLong(x)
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
      if (e <= 398 && e > 375) {
        val z = truncateExact(h, x.toInt, e)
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
      if (e <= 398 && e > 375) {
        val z = truncateExact(h, x.toInt, e)
        long(low32(Math.floor(z * 2.3283064365386963E-10)), low32(z))
      } else toAnyLongExact(x)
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
      * Converts to `java.math.BigDecimal` exactly, keeping the scale with trailing zeros. The sign of negative zeros is
      * lost.
      *
      * @return a numerically equal number
      * @throws java.lang.IllegalArgumentException if the value is infinite or NaN
      */
    def toBigDecimal: BigDecimal = {
      val largeMask = 0x6000000000000000L
      val infinity = 0x7800000000000000L
      var m = x & 0x1FFFFFFFFFFFFFL
      var offset = 53
      if ((x & largeMask) == largeMask) {
        if ((x & infinity) == infinity) nonFiniteNumberError()
        m = largeSignificand(x)
        offset = 51
      }
      if (x < 0L) m = -m
      BigDecimal.valueOf(m, 398 - ((x >>> offset).toInt & 0x3FF))
    }

    /**
      * Converts to a string without an exponent, keeping trailing zeros, as `BigDecimal.toPlainString` does. The sign of
      * negative zeros is lost.
      *
      * @return the exact decimal representation that has up to 401 characters, or `NaN`, `Infinity`, or `-Infinity`
      */
    def toPlainString: String = {
      val largeMask = 0x6000000000000000L
      val infinity = 0x7800000000000000L
      var m = x & 0x1FFFFFFFFFFFFFL
      var offset = 53
      if ((x & largeMask) == largeMask) {
        if ((x & infinity) == infinity) return nonFiniteToString(x)
        m = largeSignificand(x)
        offset = 51
      }
      val scale = 398 - ((x >>> offset).toInt & 0x3FF)
      val digits = m.toString
      var s = digits
      if (scale <= 0) {
        if (m != 0L) s += zeros(-scale)
      } else {
        val n = digits.length - scale
        if (n > 0) s = digits.substring(0, n) + "." + digits.substring(n)
        else s = zerosWithDot(-n) + digits
      }
      if (x < 0L && m != 0L) s = "-" + s
      s
    }

    /**
      * Converts to a string that has one digit before the decimal point and always has an exponent, like `1.230E+4`, keeping
      * trailing zeros. The sign of negative zeros is lost.
      *
      * @return the exact decimal representation that has up to 23 characters, or `NaN`, `Infinity`, or `-Infinity`
      */
    def toScientificString: String = {
      val largeMask = 0x6000000000000000L
      val infinity = 0x7800000000000000L
      var m = x & 0x1FFFFFFFFFFFFFL
      var offset = 53
      if ((x & largeMask) == largeMask) {
        if ((x & infinity) == infinity) return nonFiniteToString(x)
        m = largeSignificand(x)
        offset = 51
      }
      val scale = 398 - ((x >>> offset).toInt & 0x3FF)
      val digits = m.toString
      val n = digits.length - 1
      val e = n - scale
      var s = digits
      if (n > 0) s = digits.substring(0, 1) + "." + digits.substring(1)
      if (e < 0) s = s + "E" + e
      else s = s + "E+" + e
      if (x < 0L && m != 0L) s = "-" + s
      s
    }

    /**
      * Returns the signed significand without removing of trailing zeros, so the value is `unscaledValue * 10^-scale`. The
      * sign of negative zeros is lost.
      *
      * @return a number from -9999999999999999 to 9999999999999999
      * @throws java.lang.IllegalArgumentException if the value is infinite or NaN
      */
    def unscaledValue: Long = {
      val largeMask = 0x6000000000000000L
      val infinity = 0x7800000000000000L
      var m = x & 0x1FFFFFFFFFFFFFL
      if ((x & largeMask) == largeMask) {
        if ((x & infinity) == infinity) nonFiniteNumberError()
        m = largeSignificand(x)
      }
      if (x < 0L) m = -m
      m
    }

    /**
      * Returns the scale without removing of trailing zeros, so the value is `unscaledValue * 10^-scale`.
      *
      * @return a number from -369 to 398
      * @throws java.lang.IllegalArgumentException if the value is infinite or NaN
      */
    def scale: Int = {
      val largeMask = 0x6000000000000000L
      val infinity = 0x7800000000000000L
      var offset = 53
      if ((x & largeMask) == largeMask) {
        if ((x & infinity) == infinity) nonFiniteNumberError()
        offset = 51
      }
      398 - ((x >>> offset).toInt & 0x3FF)
    }

    /**
      * Returns the only representation for all numerically equal values, so canonized values, except NaNs, can be
      * compared by their bits: trailing zeros are removed (while the exponent is less than the maximal one), zeros
      * become positive with the zero scale, infinities and NaNs lose their payloads, and NaNs become positive.
      *
      * @return the canonized value
      */
    def canonize: Decimal64 = {
      val h = (x >>> 32).toInt
      val e = h >>> 21 & 0x3FF
      if (e > 750) canonizeAny(x)
      else {
        // Checks for 1 or 2 trailing zeros at first, unlike `packDouble` that is tuned for results of arithmetic operations
        val m = (h & 0x1FFFFF) * 4294967296.0 + unsigned(x.toInt)
        var q = m / 10.0
        if (Math.floor(q) != q) x
        else {
          val m1 = q
          q = m1 / 10.0
          if (Math.floor(q) != q) long(low32(m1 * 2.3283064365386963E-10) | (e + 1) << 21 | h & 0x80000000, low32(m1))
          else stripZeros(h & 0x80000000, q, e + 2)
        }
      }
    }
  }

  // Supports any numbers and scales
  @noinline
  private def fromAnyUnscaled(x: Long, scale: Int, roundingMode: RoundingMode): Decimal64 = {
    val e = 398 - scale
    if (Integer.compareUnsigned(e, 764) <= 0) fromLargeLong(x, e, roundingMode)
    else if (x == 0L) Math.max(Math.min(398L - scale, 767L), 0L) << 53
    else if (scale > 398) fromSubnormal(x, scale - 398, roundingMode)
    else {
      val z = fromLargeLong(x, 0L, roundingMode) // the exponent is the number of rounded digits
      val m = Math.abs(Decimal64.unscaledValue(z))
      val zeros = 29L - scale - Decimal64.scale(z) // to add for having the maximal exponent
      if (zeros > 0L && (digitCounts(java.lang.Long.numberOfLeadingZeros(m)) + m >>> 58) + zeros > 16L) {
        if (roundingMode eq RoundingMode.UNNECESSARY) overflowOrUnderflowError()
        x & 0x8000000000000000L | 0x7800000000000000L
      } else fromLargeLong(pow10s(Math.max(zeros, 0L).toInt) * Decimal64.unscaledValue(z), 767L + Math.min(zeros, 0L), roundingMode)
    }
  }

  // Rounds off the provided number of digits at least to have the minimal exponent or greater, requires a non-zero number
  @noinline
  private def fromSubnormal(x: Long, minDigits: Int, roundingMode: RoundingMode): Decimal64 = {
    val sign = x & 0x8000000000000000L
    var m = Math.abs(x) // is used as an unsigned value
    var d = minDigits
    if (d < 3) { // up to 19 digits can be rounded to 16
      if (java.lang.Long.compareUnsigned(m, 999999999999999999L) > 0) d = 3
      else if (m > 99999999999999999L) d = 2
    }
    val e = d - minDigits // from 0 to 3
    if (d > 18) {
      if (d > 19) m = 1L // is less than a half of the last digit
      else if (java.lang.Long.compareUnsigned(m, 9223372036854775806L) > 0) {
        m = 9223372036854775806L // is rounded in the same way, but is less than any threshold for rounding to zero
      }
      d = 19
    }
    val pow10 = pow10s(d)
    val q = java.lang.Long.divideUnsigned(m, pow10)
    val r = m - q * pow10
    val half = pow10 >>> 1
    var threshold = half + (~q & 1L)
    if (roundingMode ne RoundingMode.HALF_EVEN) threshold = roundingThreshold(sign, r, half, roundingMode)
    m = (threshold - r - 1L >>> 63) + q
    fromLargeLong((m ^ sign >> 63) - (sign >> 63), e, roundingMode) | sign // keeps the sign of zero
  }

  // Supports any numbers and biased exponents from 0 to 764, rounding increases them up to 3
  @noinline
  private def fromLargeLong(x: Long, exponent: Long, roundingMode: RoundingMode): Decimal64 = {
    val maxSignificand = 9999999999999999L
    val sign = x & 0x8000000000000000L
    var m = Math.abs(x) // is used as an unsigned value
    var e = exponent
    if (java.lang.Long.compareUnsigned(m, maxSignificand) > 0) {
      // 1 for numbers that are less than 10^17, 2 for less than 10^18, or 3 for others
      val digits = ((99999999999999999L - m >>> 63) + (999999999999999999L - m >>> 63)).toInt + 1
      val pow10 = pow10s(digits)
      val q = java.lang.Long.divideUnsigned(m, pow10)
      val r = m - q * pow10
      val half = pow10 >>> 1
      var threshold = half + (~q & 1L) // the minimal remainder to round away from zero
      if (roundingMode ne RoundingMode.HALF_EVEN) threshold = roundingThreshold(sign, r, half, roundingMode)
      m = (threshold - r - 1L >>> 63) + q
      e += digits
      if (m > maxSignificand) { // rounded up to 10^16
        m = 1000000000000000L
        e += 1L
      }
    }
    if (m < 0x20000000000000L) e << 53 | m | sign
    else e << 51 | m & 0x7FFFFFFFFFFFFL | sign | 0x6000000000000000L
  }

  // Supports any numbers, including zeros, non-finite ones, and those that are close to ties
  @noinline
  private def fromAnyDouble(x: Double): Long =
    if (x == 0.0) 0x31C0000000000000L
    else if (Math.abs(x) <= 1.7976931348623157E308) fromFiniteDouble(x)
    else if (x != x) 0x7C00000000000000L
    else java.lang.Double.doubleToRawLongBits(x) & 0x8000000000000000L | 0x7800000000000000L

  // Supports any finite numbers, but is slow because of using arbitrary-precision arithmetic
  @noinline
  private def fromFiniteDouble(x: Double): Long = fromBigDecimal(new BigDecimal(x)).canonize

  private def fromBigDecimal(x: BigDecimal, roundingMode: RoundingMode): Decimal64 = {
    val e = 398 - x.scale
    if (x.precision <= 16 && Integer.compareUnsigned(e, 767) <= 0) { // can be stored as is
      val u = x.unscaledValue.longValue // much faster than `x.scaleByPowerOfTen(x.scale).longValue` in browsers
      var hi = (u >>> 32).toInt
      var lo = u.toInt
      val sign = hi & 0x80000000
      if (hi < 0) {
        lo = -lo
        hi = ~hi
        if (lo == 0) hi += 1
      }
      if (hi < 0x200000) long(e << 21 | hi | sign, lo)
      else long(hi & 0x7FFFF | e << 19 | sign | 0x60000000, lo)
    } else round(x, roundingMode)
  }

  // Rounds off up to 64 digits when exponents are far enough from their limits, so overflow and underflow are not possible
  @noinline
  private def round(x: BigDecimal, roundingMode: RoundingMode): Decimal64 = {
    val digits = x.precision - 16
    val scale = x.scale
    var e = 398 - scale
    if (digits <= 0 || digits > 64 || Integer.compareUnsigned(e, 700) > 0) roundExtreme(x, roundingMode)
    else {
      val m =
        if (digits > 18) roundBig(x, digits, roundingMode)
        else if (digits > 2) round(x.unscaledValue, pow10s(digits), roundingMode)
        else round(0L, Math.abs(x.unscaledValue.longValue), pow10s(digits), roundingMode)
      e += digits
      var hi = (m >>> 32).toInt
      var lo = m.toInt
      if (isNonCanonical(hi, lo)) { // rounded up to 10^16
        hi = 0x38D7E
        lo = 0xA4C68000
        e += 1
      }
      val sign = x.signum & 0x80000000
      if (hi < 0x200000) long(e << 21 | hi | sign, lo)
      else long(hi & 0x7FFFF | e << 19 | sign | 0x60000000, lo)
    }
  }

  // Supports any numbers of digits and exponents
  @noinline
  private def roundExtreme(x: BigDecimal, roundingMode: RoundingMode): Decimal64 = {
    val infinity = 0x7800000000000000L
    val sign = x.signum & 0x8000000000000000L
    val precision = x.precision
    val scale = x.scale
    val exponent = 398L - scale // biased, can be out of the supported range
    val magnitude = precision + exponent
    if (x.signum == 0) Math.max(Math.min(exponent, 767L), 0L) << 53
    else if (magnitude < 0L || magnitude > 783L) {
      if (roundingMode eq RoundingMode.UNNECESSARY) overflowOrUnderflowError()
      var z = sign
      if (magnitude >= 0L) z |= infinity
      z
    } else {
      val e = Math.max(Math.min(Math.max(precision - 16, 0) + exponent, 767L), 0L)
      val digits = (e - exponent).toInt // number of digits to round (including for subnormal values) or of zeros to add if negative
      val m =
        if (digits > 18) roundBig(x, digits, roundingMode)
        else if (precision > 18) round(x.unscaledValue, pow10s(digits), roundingMode)
        else {
          val m = Math.abs(x.unscaledValue.longValue)
          if (digits < 0) pow10s(-digits) * m
          else round(0L, m, pow10s(digits), roundingMode)
        }
      if (m < 0x20000000000000L) e << 53 | m | sign
      else if (m <= 9999999999999999L) e << 51 | m & 0x7FFFFFFFFFFFFL | sign | 0x6000000000000000L
      else if (e < 767L) (e + 1L) << 53 | 1000000000000000L | sign // rounded up to 10^16
      else sign | infinity
    }
  }

  // Rounds off more than 18 digits, avoids slow division of `BigInteger` values if the estimated quotient isn't close to a tie
  @noinline
  private def roundBig(x: BigDecimal, digits: Int, roundingMode: RoundingMode): Long = {
    if (digits < 1024 && (roundingMode ne RoundingMode.UNNECESSARY)) {
      val u = x.unscaledValue
      val bits = u.bitLength
      var m = u.shiftRight(bits - 63).longValue // is rounded down
      m ^= m >> 63 // the absolute value rounded down, or less by 1 for exact negative ones, without allocation by `u.abs`
      // The quotient multiplied by 2^s, the error is less than 2
      val q = Math.multiplyHigh(m, BigReciprocals.values(digits - 19))
      val s = (digits * 1741647 >>> 19) + 62 - bits // from 7 to 65
      if (s < 63) {
        val half = 1L << s - 1
        if (Math.abs(((half << 1) - 1L & q) - half) > 2L) return q + half >>> s
      }
    }
    val scale = x.scale - digits
    val rounded = x.setScale(scale, RoundingMode.HALF_EVEN)
    if ((roundingMode eq RoundingMode.UNNECESSARY) && rounded.compareTo(x) != 0) roundingError()
    Math.abs(rounded.unscaledValue.longValue)
  }

  // Avoids slow division of `BigInteger` values
  @noinline
  private def round(x: BigInteger, pow10: Long, roundingMode: RoundingMode): Long = {
    // The error of the estimated quotient is less than 4, so after subtraction of 3 it isn't greater than the exact one
    val q = (Math.abs(x.doubleValue) / pow10.toDouble).toLong - 3L
    var m = x.longValue
    if (x.signum < 0) m = -m
    val r = m - q * pow10 // less than 7 * 10^18, exact in spite of overflows
    round(q, r, pow10, roundingMode)
  }

  @noinline
  private def round(quotient: Long, remainder: Long, pow10: Long, roundingMode: RoundingMode): Long = {
    val q = remainder / pow10
    val r = remainder - q * pow10
    var m = quotient + q
    if (r != 0L) {
      if (roundingMode eq RoundingMode.UNNECESSARY) roundingError()
      if ((r << 1) + (m & 1L) > pow10) m += 1L // rounds half to even
    }
    m
  }

  // Checks if the significand is not less than 10^16
  private inline def isNonCanonical(hi: Int, lo: Int): Boolean =
    hi > 0x2386F2 || hi == 0x2386F2 && (lo ^ 0x80000000) >= (0x6FC10000 ^ 0x80000000)

  private inline def low32(x: Double): Int = (x.asInstanceOf[js.Dynamic] | 0.asInstanceOf[js.Dynamic]).asInstanceOf[Int]

  private inline def unsigned(x: Int): Double = (x.asInstanceOf[js.Dynamic] >>> 0.asInstanceOf[js.Dynamic]).asInstanceOf[Double]

  private inline def long(hi: Int, lo: Int): Long = hi.toLong << 32 | lo & 0xFFFFFFFFL

  // An exact conversion of integers from 0 to 2^63
  private inline def long(x: Double): Long = long(low32(x * 2.3283064365386963E-10), low32(x))

  private inline val DP32 = 39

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

  private inline def bits(hi: Int, lo: Int): Int =
    if (hi != 0) 64 - Integer.numberOfLeadingZeros(hi)
    else 32 - Integer.numberOfLeadingZeros(lo)

  // Returns an exact quotient for significands that are less than 2^53 and up to 22 dropped digits
  private def truncateExact(h: Int, l: Int, e: Int): Double = {
    var z = ((h & 0x1FFFFF) * dp(DP32) + unsigned(l)) / dp(398 - e)
    if (Math.floor(z) != z) roundingError()
    if (h < 0) z = -z
    z
  }

  // Supports large significands, positive exponents, and any numbers of fractional digits
  @noinline
  private def toAnyLongExact(x: Long): Long = {
    val largeMask = 0x6000000000000000L
    val infinity = 0x7800000000000000L
    var m = x & 0x1FFFFFFFFFFFFFL
    var offset = 53
    if ((x & largeMask) == largeMask) {
      if ((x & infinity) == infinity) overflowOrUnderflowError()
      m = largeSignificand(x)
      offset = 51
    }
    val digits = 398 - ((x >>> offset).toInt & 0x3FF)
    if (m != 0L) {
      if (digits > 0) {
        if (digits > 16) roundingError()
        val q = dropDigits(m, digits)
        if (pow10s(digits) * q != m) roundingError()
        m = q
      } else {
        if (digits < -18 || 9223372036854775807L / pow10s(-digits) < m) overflowOrUnderflowError()
        m *= pow10s(-digits)
      }
    }
    if (x < 0L) m = -m
    m
  }

  @noinline
  private def largeSignum(x: Long): Int = {
    var s = 0
    if (((x >>> 32).toInt & 0x7C000000) != 0x7C000000 && !Decimal64.isZero(x)) s = (x >> 63).toInt | 1
    s
  }

  // Accumulates up to 9 first and up to 9 next digits in ints to avoid slow operations with longs
  private def parse(s: String, roundingMode: RoundingMode): Decimal64 = {
    val len = s.length
    if (len == 0) numberFormatError()
    var ch: Int = s.charAt(0)
    var sign = 0
    var pos = 0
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
    if (pos < len && s.charAt(pos) < ':') parseLong(s, roundingMode) // can have more digits
    else {
      var count = pos - from
      var scale = 0
      if (dot >= 0) {
        scale = pos - dot - 1
        count -= 1
      }
      if (count == 0) parseNonFinite(s, from, signOfInt(sign))
      else {
        if (pos < len) scale = (scale - parseExponent(s, pos)).toInt // saturates on int overflow
        val m = m1.toDouble * pow10 + m2 // is exact when it is less than 2^53
        val e = 398 - scale // is out of the supported range in case of overflow too
        if (m < 9007199254740992.0 && Integer.compareUnsigned(e, 767) <= 0) long(e << 21 | (m * 2.3283064365386963E-10).toInt | sign, low32(m))
        else {
          val z: Long = Decimal64.fromUnscaled(Math.multiplyFull(m1, pow10) + m2, scale, roundingMode)
          z | signOfInt(sign)
        }
      }
    }
  }

  // Keeps up to 17 significant digits, the rest of them are replaced by one digit that is 1 if any of them isn't 0
  @noinline
  private def parseLong(s: String, roundingMode: RoundingMode): Decimal64 = {
    val len = s.length
    var pos = 0
    var ch = 0
    if (len > 0) ch = s.charAt(0)
    var sign = 0L
    if (ch == '-') sign = 0x8000000000000000L
    if (ch == '-' || ch == '+') pos = 1
    val from = pos
    var dot = -1
    var m = 0L
    var digits = 0
    var dropped = 0
    var sticky = 0L
    while (pos < len && {
      ch = s.charAt(pos)
      ch >= '0' && ch <= '9' || ch == '.' && dot < 0
    }) {
      if (ch == '.') dot = pos
      else if (digits < 17) {
        m = m * 10L + (ch - '0')
        if (m != 0L) digits += 1
      } else {
        dropped += 1
        if (ch != '0') sticky = 1L
      }
      pos += 1
    }
    var scale = 0.0
    var count = pos - from
    if (dot >= 0) {
      scale = pos - dot - 1
      count -= 1
    }
    if (count == 0) parseNonFinite(s, from, sign)
    else {
      if (pos < len) scale -= parseExponent(s, pos)
      if (dropped > 0) {
        m = m * 10L + sticky
        scale -= dropped - 1
      }
      val z: Long = Decimal64.fromUnscaled(m, scale.toInt, roundingMode) // saturates on int overflow
      z | sign
    }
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

  // Requires infinity or NaN, that differ by one bit
  @noinline
  private def nonFiniteToString(x: Long): String =
    if ((x & 0x400000000000000L) != 0L) "NaN"
    else if (x < 0L) "-Infinity"
    else "Infinity"

  // Returns "0." and the provided number of zeros after it
  private def zerosWithDot(n: Int): String =
    if (n <= 64) "0.0000000000000000000000000000000000000000000000000000000000000000".substring(0, n + 2)
    else "0." + zeros(n)

  // Substrings of the constant are faster than repeated strings
  private def zeros(n: Int): String =
    if (n <= 64) "0000000000000000000000000000000000000000000000000000000000000000".substring(0, n)
    else "0".asInstanceOf[js.Dynamic].repeat(n).asInstanceOf[String]

  // Requires finite values with significands that are less than 2^53
  private inline def isLessFinite(x: Long, y: Long): Boolean = {
    val de = biasedExponent(x) - biasedExponent(y)
    signedSignificand(x) * dp(Math.min(Math.max(de, 0), 16)) < signedSignificand(y) * dp(Math.min(Math.max(-de, 0), 16))
  }

  @noinline
  private def clampAny(x: Long, min: Long, max: Long): Decimal64 = {
    val nan = 0x7C000000
    if (((x >>> 32).toInt & nan) == nan || ((min >>> 32).toInt & nan) == nan || ((max >>> 32).toInt & nan) == nan) 0x7C00000000000000L
    else {
      if (isLess(max, min, 0)) illegalRangeError()
      var z = x
      if (isLess(x, min, 0)) z = min
      else if (isLess(max, x, 0)) z = max
      Decimal64.canonize(z)
    }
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
    val infinity = 0x7800000000000000L
    val exponentMask = 0x7FE0000000000000L
    var m1 = x & significandMask
    var shift1 = 0
    if ((x & largeMask) == largeMask) {
      if ((x & infinity) == infinity) return compareNonFinite(x, y)
      m1 = largeSignificand(x)
      shift1 = 2
    }
    var m2 = y & significandMask
    var shift2 = 0
    if ((y & largeMask) == largeMask) {
      if ((y & infinity) == infinity) return compareNonFinite(x, y)
      m2 = largeSignificand(y)
      shift2 = 2
    }
    var k1 = 0L
    if (m1 != 0L) {
      val n1 = digitCounts(java.lang.Long.numberOfLeadingZeros(m1)) + m1 >>> 58
      k1 = scalesTo16Digits(n1.toInt) * m1 + (x << shift1 & exponentMask) + (n1 << 53) ^ x >> 63
    }
    var k2 = 0L
    if (m2 != 0L) {
      val n2 = digitCounts(java.lang.Long.numberOfLeadingZeros(m2)) + m2 >>> 58
      k2 = scalesTo16Digits(n2.toInt) * m2 + (y << shift2 & exponentMask) + (n2 << 53) ^ y >> 63
    }
    val d = k1 - k2
    // Branchless version of `java.lang.Long.compare`, the sign of the difference is inverted in case of overflow
    (((d ^ k1) & (k1 ^ k2) ^ d) >> 63).toInt | ((d | -d) >>> 63).toInt
  }

  @noinline
  private def equalAny(x: Long, y: Long): Boolean = {
    val significandMask = 0x1FFFFFFFFFFFFFL
    val largeMask = 0x6000000000000000L
    val infinity = 0x7800000000000000L
    val exponentMask = 0x7FE0000000000000L
    var m1 = x & significandMask
    var shift1 = 0
    if ((x & largeMask) == largeMask) {
      if ((x & infinity) == infinity) return equalNonFinite(x, y)
      m1 = largeSignificand(x)
      shift1 = 2
    }
    var m2 = y & significandMask
    var shift2 = 0
    if ((y & largeMask) == largeMask) {
      if ((y & infinity) == infinity) return equalNonFinite(x, y)
      m2 = largeSignificand(y)
      shift2 = 2
    }
    var k1 = 0L
    if (m1 != 0L) {
      val n1 = digitCounts(java.lang.Long.numberOfLeadingZeros(m1)) + m1 >>> 58
      k1 = pow10s(16 - n1.toInt) * m1 + (x << shift1 & exponentMask) + (n1 << 53)
    }
    var k2 = 0L
    if (m2 != 0L) {
      val n2 = digitCounts(java.lang.Long.numberOfLeadingZeros(m2)) + m2 >>> 58
      k2 = pow10s(16 - n2.toInt) * m2 + (y << shift2 & exponentMask) + (n2 << 53)
    }
    k1 == k2 && ((x ^ y) >= 0L || k1 == 0L)
  }

  @noinline
  private def divideAny(x: Long, y: Long): Long = {
    val significandMask = 0x1FFFFFFFFFFFFFL
    val largeMask = 0x6000000000000000L
    val infinity = 0x7800000000000000L
    var m1 = x & significandMask
    var offset1 = 53
    if ((x & largeMask) == largeMask) {
      if ((x & infinity) == infinity) return divideNonFinite(x, y)
      m1 = largeSignificand(x)
      offset1 = 51
    }
    var m2 = y & significandMask
    var offset2 = 53
    if ((y & largeMask) == largeMask) {
      if ((y & infinity) == infinity) return divideNonFinite(x, y)
      m2 = largeSignificand(y)
      offset2 = 51
    }
    if (m1 == 0L || m2 == 0L) return divideZero(x, y, m1, m2)
    divide((x ^ y) & 0x8000000000000000L, m1, m2,
      ((x >>> offset1).toInt & 0x3FF) - ((y >>> offset2).toInt & 0x3FF) + 398)
  }

  @noinline
  private def canonizeAny(x: Long): Long = {
    val largeMask = 0x6000000000000000L
    val infinity = 0x7800000000000000L
    val signMask = 0x8000000000000000L
    val inverseOf5 = -3689348814741910323L
    val maxQuotient = 1844674407370955161L
    var m = x & 0x1FFFFFFFFFFFFFL
    var offset = 53
    if ((x & largeMask) == largeMask) {
      if ((x & infinity) == infinity) return canonizeNonFinite(x)
      m = largeSignificand(x)
      offset = 51
    }
    var e = (x >>> offset).toInt & 0x3FF
    if (e > 750) return packExtreme(x & signMask, m, e)
    // If a number is divisible by 10^n, then the product with the modular inverse of 5^n rotated right by n bits is the exact
    // quotient, otherwise it is greater than (2^64 - 1) / 10^n
    var q = java.lang.Long.rotateRight(m * inverseOf5, 1)
    if (java.lang.Long.compareUnsigned(q, maxQuotient) > 0) return x // no trailing zeros to remove
    if (m == 0L) return 0x31C0000000000000L
    m = q
    e += 1
    q = java.lang.Long.rotateRight(m * -8116567392432202711L, 2)
    if (java.lang.Long.compareUnsigned(q, 184467440737095516L) <= 0) return removeTrailingZeros(x & signMask, q, e + 2)
    q = java.lang.Long.rotateRight(m * inverseOf5, 1)
    if (java.lang.Long.compareUnsigned(q, maxQuotient) <= 0) {
      m = q
      e += 1
    }
    e.toLong << 53 | x & signMask | m // `m` is less than 10^15 after removing of trailing zeros
  }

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
    val xl = x.toInt
    val yh = (y >>> 32).toInt
    val yl = y.toInt
    if (((xh << 1 & xh | yh << 1 & yh) & 0x40000000) != 0) fastMultiplyLarge(x, y)
    else fastMultiplyExact(x, y, xh, xl, yh, yl, xh >>> 21 & 0x3FF, xh & 0x1FFFFF, yh >>> 21 & 0x3FF, yh & 0x1FFFFF)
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
    // non-canonical encodings
    if (isNonCanonical(h1, xl) || isNonCanonical(h2, yl)) return multiplyLarge(x, y)
    fastMultiplyDecoded(x, y, xh, xl, yh, yl, xh >>> offset1 & 0x3FF, h1, yh >>> offset2 & 0x3FF, h2)
  }

  @noinline
  private def fastMultiplyDecoded(x: Long, y: Long, xh: Int, xl: Int, yh: Int, yl: Int, e1: Int, h1: Int, e2: Int, h2: Int): Long =
    fastMultiplyFinite(x, y, xh, xl, yh, yl, e1, h1, e2, h2)

  // For significands that are less than 2^53, so remainders are calculated without `Long` operations
  private inline def fastMultiplyExact(x: Long, y: Long, xh: Int, xl: Int, yh: Int, yl: Int, e1: Int, h1: Int, e2: Int, h2: Int): Long = {
    val m1 = h1 * dp(DP32) + unsigned(xl)
    val m2 = h2 * dp(DP32) + unsigned(yl)
    val e = e1 + e2 - 398
    val sign = (xh ^ yh) & 0x80000000
    val p = m1 * m2
    if (Integer.compareUnsigned(e, 730) > 0) multiplyLarge(x, y)
    else if (p <= 9007199254740991.0) packDouble(sign, p, e)
    else {
      var d = digitsByBits(bits(h1, xl) + bits(h2, yl) - 1) // of the product or less by 1
      if (productThresholds(d) <= p) d += 1
      d -= 16
      if (d <= 0) {
        val m = long(h1, xl) * long(h2, yl)
        if (m <= 10000000000000000L) packLong(sign, m, e)
        else multiplyLarge(x, y) // slightly greater than 10^16, but less than the threshold
      } else {
        val pow10 = dp(d)
        val q0 = Math.floor(p / pow10) // with an error up to 6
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
        val a4 = highPow10s(d)
        val b4 = pow10 - a4
        val p2 = q0 * pow10
        val rh = p - p2
        val rl = (((a1 * a2 - p) + a1 * b2 + b1 * a2) + b1 * b2) - (((a3 * a4 - p2) + a3 * b4 + b3 * a4) + b3 * b4)
        var dq = Math.floor((rh + rl) / pow10 + 0.5)
        val r2 = ((rh - dq * a4) + rl) - dq * b4
        val half = pow10 * 0.5
        if (Math.abs(r2) >= half) {
          val odd = ((low32(q0) + low32(dq)) & 1) != 0
          if (r2 > half || r2 == half && odd) dq += 1.0
          else if (-half > r2 || -half == r2 && odd) dq -= 1.0
        }
        packQuotient(sign, q0, dq, e + d, x, y, 0)
      }
    }
  }

  private inline def fastMultiplyFinite(x: Long, y: Long, xh: Int, xl: Int, yh: Int, yl: Int, e1: Int, h1: Int, e2: Int, h2: Int): Long = {
    // rounded for odd values that are greater than 2^53
    val m1 = h1 * dp(DP32) + unsigned(xl)
    val m2 = h2 * dp(DP32) + unsigned(yl)
    val e = e1 + e2 - 398
    val sign = (xh ^ yh) & 0x80000000
    val p = m1 * m2
    if (Integer.compareUnsigned(e, 730) > 0) multiplyLarge(x, y)
    else if (p <= 9007199254740991.0) packDouble(sign, p, e)
    else {
      var d = digitsByBits(bits(h1, xl) + bits(h2, yl) - 1) // of the product or less by 1
      if (productThresholds(d) <= p) d += 1
      d -= 16
      if (d <= 0) {
        val m = long(h1, xl) * long(h2, yl)
        if (m <= 10000000000000000L) packLong(sign, m, e)
        else multiplyLarge(x, y) // slightly greater than 10^16, but less than the threshold
      } else {
        val pow10 = dp(d)
        val q0 = Math.floor(p / pow10) // with an error up to 6
        val r = long(h1, xl) * long(h2, yl) - long(q0) * pow10s(d) // exact in spite of overflows
        val rh = (r >> 32).toInt * dp(DP32)
        val rl = unsigned(r.toInt)
        var dq = Math.floor((rh + rl) / pow10 + 0.5)
        val r2 = (rh - dq * pow10) + rl // exact
        val half = pow10 * 0.5
        if (Math.abs(r2) >= half) {
          val odd = ((low32(q0) + low32(dq)) & 1) != 0
          if (r2 > half || r2 == half && odd) dq += 1.0
          else if (-half > r2 || -half == r2 && odd) dq -= 1.0
        }
        packQuotient(sign, q0, dq, e + d, x, y, 0)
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
    val xl = x.toInt
    val yh = (y >>> 32).toInt
    val yl = y.toInt
    if (((xh << 1 & xh | yh << 1 & yh) & 0x40000000) != 0) fastDivideLarge(x, y)
    else fastDivideExact(x, y, xh, xl, yh, yl, xh >>> 21 & 0x3FF, xh & 0x1FFFFF, yh >>> 21 & 0x3FF, yh & 0x1FFFFF)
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
    // non-canonical encodings
    if (isNonCanonical(h1, xl) || isNonCanonical(h2, yl)) return divideAny(x, y)
    fastDivideDecoded(x, y, xh, xl, yh, yl, xh >>> offset1 & 0x3FF, h1, yh >>> offset2 & 0x3FF, h2)
  }

  @noinline
  private def fastDivideDecoded(x: Long, y: Long, xh: Int, xl: Int, yh: Int, yl: Int, e1: Int, h1: Int, e2: Int, h2: Int): Long =
    fastDivideFinite(x, y, xh, xl, yh, yl, e1, h1, e2, h2)

  // For significands that are less than 2^53, so remainders are calculated without `Long` operations
  private inline def fastDivideExact(x: Long, y: Long, xh: Int, xl: Int, yh: Int, yl: Int, e1: Int, h1: Int, e2: Int, h2: Int): Long = {
    val m1 = h1 * dp(DP32) + unsigned(xl)
    val m2 = h2 * dp(DP32) + unsigned(yl)
    if (m1 == 0.0 || m2 == 0.0) divideAny(x, y)
    else {
      val ratio = m1 / m2
      val n1 = digitsByBits(bits(h1, xl))
      val n2 = digitsByBits(bits(h2, yl))
      var k = n2 - n1 + 15
      if (digitThresholds(n2) <= m2) k += 1
      if (digitThresholds(n1) <= m1) k -= 1
      if (ratio * dp(k) < 1.000000000000001E15) k += 1
      var q0 = ratio * dp(k)
      val e = e1 - e2 + 398 - k
      if (k > 22) fastDivideDecoded(x, y, xh, xl, yh, yl, e1, h1, e2, h2) // greater powers of 10 are not exact
      else if (q0 >= 1.000000000000001E16 || q0 < 1.0E15 || Integer.compareUnsigned(e, 750) > 0) divideAny(x, y)
      else {
        q0 = Math.floor(q0)
        val pow10 = dp(k)
        val p1 = m1 * pow10
        val c1 = m1 * 134217729.0
        val a1 = c1 - (c1 - m1)
        val b1 = m1 - a1
        val a2 = highPow10s(k)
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
        var dq = Math.floor((rh + rl) / m2 + 0.5)
        val r2 = ((rh - dq * a4) + rl) - dq * b4
        val c = Math.abs(r2) - m2 * 0.5 // exact
        if (c > 0.0 || c == 0.0 && ((low32(q0) + low32(dq)) & 1) != 0) {
          if (r2 > 0.0) dq += 1.0
          else dq -= 1.0
        }
        packQuotient((xh ^ yh) & 0x80000000, q0, dq, e, x, y, 1)
      }
    }
  }

  private inline def fastDivideFinite(x: Long, y: Long, xh: Int, xl: Int, yh: Int, yl: Int, e1: Int, h1: Int, e2: Int, h2: Int): Long = {
    // rounded for odd values that are greater than 2^53
    val m1 = h1 * dp(DP32) + unsigned(xl)
    val high2 = h2 * dp(DP32)
    val m2 = high2 + unsigned(yl)
    if (m1 == 0.0 || m2 == 0.0) divideAny(x, y)
    else {
      val ratio = m1 / m2
      val n1 = digitsByBits(bits(h1, xl))
      val n2 = digitsByBits(bits(h2, yl))
      var k = n2 - n1 + 15
      if (digitThresholds(n2) <= m2) k += 1
      if (digitThresholds(n1) <= m1) k -= 1
      if (ratio * dp(k) < 1.000000000000001E15) k += 1
      var q0 = ratio * dp(k)
      val e = e1 - e2 + 398 - k
      if (q0 >= 1.000000000000001E16 || q0 < 1.0E15 || Integer.compareUnsigned(e, 750) > 0) divideAny(x, y)
      else {
        q0 = Math.floor(q0)
        val r = long(h1, xl) * pow10s(k) - long(q0) * long(h2, yl) // exact in spite of overflows
        val rh = (r >> 32).toInt
        val rl = unsigned(r.toInt)
        val l2 = unsigned(yl)
        var dq = Math.floor((rh * dp(DP32) + rl) / m2 + 0.5)
        val r2 = (rh - dq * h2) * dp(DP32) + (rl - dq * l2) // exact
        val c = (Math.abs(r2) - high2 * 0.5) - l2 * 0.5 // exact
        if (c > 0.0 || c == 0.0 && ((low32(q0) + low32(dq)) & 1) != 0) {
          if (r2 > 0.0) dq += 1.0
          else dq -= 1.0
        }
        packQuotient((xh ^ yh) & 0x80000000, q0, dq, e, x, y, 1)
      }
    }
  }

  private def fastAdd(x: Long, y: Long): Long = {
    val xh = (x >>> 32).toInt
    val xl = x.toInt
    val yh = (y >>> 32).toInt
    val yl = y.toInt
    if (((xh << 1 & xh | yh << 1 & yh) & 0x40000000) != 0) fastAddLarge(x, y)
    else fastAddFinite(x, y, xh, xl, yh, yl, xh >>> 21 & 0x3FF, xh & 0x1FFFFF, yh >>> 21 & 0x3FF, yh & 0x1FFFFF)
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
    // non-canonical encodings
    if (isNonCanonical(h1, xl) || isNonCanonical(h2, yl)) return add(x, y)
    fastAddDecoded(x, y, xh, xl, yh, yl, xh >>> offset1 & 0x3FF, h1, yh >>> offset2 & 0x3FF, h2)
  }

  @noinline
  private def fastAddDecoded(x: Long, y: Long, xh: Int, xl: Int, yh: Int, yl: Int, e1: Int, xh1: Int, e2: Int, yh1: Int): Long =
    fastAddFinite(x, y, xh, xl, yh, yl, e1, xh1, e2, yh1)

  private inline def fastAddFinite(x: Long, y: Long, xh: Int, xl: Int, yh: Int, yl: Int, e1: Int, xh1: Int, e2: Int, yh1: Int): Long = {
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
    val n = digitsByBits(bits(h1, l1))
    var k = 16 - n
    if (digitThresholds(n) <= m1) k -= 1
    if (e > 750 || e < k || m1 == 0.0) add(x, y)
    else if (de <= k) {
      val m = m1 * dp(de) + m2 * neg
      val a = Math.abs(m)
      if (a > 9007199254740991.0 || Math.max(h1, h2) >= 0x200000) add(x, y)
      else packDouble((if (m < 0.0) 1 else 0) << 31 ^ sign, a, e - de)
    } else {
      val scaled = m1 * dp(k)
      val d = Math.min(de - k, 18)
      val pow10 = dp(d)
      var t = Math.floor(m2 / pow10 + 0.5)
      val r = (high2 - t * pow10) + unsigned(l2) // exact
      val half = pow10 * 0.5
      if (Math.abs(r) >= half) {
        var l = l1
        if (k != 0) l = low32(scaled)
        val odd = ((low32(t) + l) & 1) != 0
        if (r > half || r == half && odd) t += 1.0
        else if (-half > r || -half == r && odd) t -= 1.0
      }
      var z = 0
      if (t == 0.0) z = k // the first argument is used if it isn't changed to avoid removing of added trailing zeros
      t *= neg
      val m = scaled + t
      val ek = e - k
      if (m <= 1.0E15 || m > 1.0E16) add(x, y)
      else if (m <= 9007199254740988.0 && h1 < 0x200000) packDouble(sign, m / dp(z), ek + z)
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
        if (hi > 0x2386F2 || hi == 0x2386F2 && (lo ^ 0x80000000) > (0x6FC10000 ^ 0x80000000)) add(x, y) // greater than 10^16
        else packHalves(sign, hi, lo, ek)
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
      if (e1 > e2) reduce(sign, m1 - Math.floor(m1 / m2) * m2, m2, de, e2)
      else {
        val d = m2 * dp(Math.min(e2 - e1, 16)) // is exact when is less than 2^53
        var r = m1
        if (d <= m1) r = m1 - Math.floor(m1 / d) * d // exact
        packDouble(sign, r, e1)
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
    if (e1 > 750 || e2 > 750 || de > 90 || isNonCanonical(h1, xl) || isNonCanonical(h2, yl) || (h1 | xl) == 0 || d == 0.0) remainderAny(x, y)
    else if (e1 < e2 && d * dp(Math.min(e2 - e1, 16)) > 1.1E16 || e1 <= e2 && h1 < 0x200000 && h2 >= 0x200000) Decimal64.canonize(x)
    else if (e1 < e2 || h2 >= 0x200000) remainderAny(x, y)
    else {
      val half = h1 * 2147483648.0 + (xl >>> 1).toDouble
      var r = half - Math.floor(half / d) * d
      r -= d - r // doubles without overflow of 2^53
      if (r < 0.0) r += d
      if ((xl & 1) != 0) {
        r += 1.0
        if (r == d) r = 0.0
      }
      reduce(xh & 0x80000000, r, d, de, e2)
    }
  }

  // Returns the remainder of `m * 10^n / d`, where `m` is less than `d` that is less than 2^53. Remainders are rounded to nearest and
  // are not greater than 0.85 * d by the absolute value because errors of quotients are not accumulated, so are always exact
  private def reduce(sign: Int, m: Double, d: Double, n0: Int, e: Int): Long = {
    val inv = 1.0 / d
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
      val a3 = highPow10s(k)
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
    val infinity = 0x7800000000000000L
    var m1 = x & significandMask
    var offset1 = 53
    if ((x & largeMask) == largeMask) {
      if ((x & infinity) == infinity) return remainderNonFinite(x, y)
      m1 = largeSignificand(x)
      offset1 = 51
    }
    var m2 = y & significandMask
    var offset2 = 53
    if ((y & largeMask) == largeMask) {
      if ((y & infinity) == infinity) return remainderNonFinite(x, y)
      m2 = largeSignificand(y)
      offset2 = 51
    }
    if (m1 == 0L || m2 == 0L) return remainderZero(m2)
    remainder(x & 0x8000000000000000L, m1, m2, (x >>> offset1).toInt & 0x3FF, (y >>> offset2).toInt & 0x3FF)
  }

  private def remainder(sign: Long, m1: Long, m2: Long, e1: Int, e2: Int): Long = {
    var d = m2
    var e = e2
    var de = e1 - e2
    if (de < 0) { // scales the divisor if it is not greater than the dividend after that
      if (de < -16 || dp(-de) * m2.toDouble > 1.1E16) return pack(sign, m1, e1)
      d *= pow10s(-de)
      e = e1
      de = 0
    }
    val inv = 1.0 / d.toDouble // the only division
    val k = Math.min(de, 18)
    val pow10 = dp(k)
    if (de > 18 || pow10 * m1.toDouble * inv > 9.0E18) remainderFar(sign, m1, d, de, e, inv)
    else {
      val r = multiplyModulo(m1, pow10s(k), pow10, d, inv)
      pack(sign, (r >> 63 & d) + r, e)
    }
  }

  // Supports any difference of exponents, reduces it by 18 per iteration, or uses exponentiation by squaring for great ones
  @noinline
  private def remainderFar(sign: Long, m: Long, d: Long, de: Int, e: Int, inv: Double): Long = {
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
    pack(sign, (r >> 63 & d) + r, e)
  }

  // Returns the remainder of `x * y / d` that is rounded to nearest, so can be negative, but its absolute value is less than `d`.
  // Requires absolute values that are not greater than 1.1 * 10^16 for `d`, 10^34 for the product, and 9 * 10^18 for the quotient
  @inline
  private def multiplyModulo(x: Long, y: Long, doubleY: Double, d: Long, inv: Double): Long = {
    // The relative error of the estimated quotient is less than 2^-50.6, so the remainder is less than 2^63 and is exact in
    // spite of overflows, while its quotient is less than 2^13
    val r = x * y - (doubleY * x.toDouble * inv).toLong * d
    r - ((r.toDouble * inv + 8192.5).toLong - 8192L) * d
  }

  private def fastFma(x: Long, y: Long, z: Long): Long = {
    val xh = (x >>> 32).toInt
    val yh = (y >>> 32).toInt
    val p = ((xh & 0x1FFFFF) * dp(DP32) + unsigned(x.toInt)) * ((yh & 0x1FFFFF) * dp(DP32) + unsigned(y.toInt))
    val e = (xh >>> 21 & 0x3FF) + (yh >>> 21 & 0x3FF) - 398
    if (((xh << 1 & xh | yh << 1 & yh) & 0x40000000) != 0 || p > 9007199254740991.0 || Integer.compareUnsigned(e, 767) > 0) fmaByDoubles(x, y, z)
    else fastAdd(long(low32(p * 2.3283064365386963E-10) | e << 21 | (xh ^ yh) & 0x80000000, low32(p)), z) // the product is exact
  }

  // The exact sum is represented by sums of doubles with an error of few units, that is enough to round it when the remainder isn't
  // close to a half of the last digit. Otherwise, the remainder up to 2^53 is corrected using its exact value modulo 2^32
  @noinline
  private def fmaByDoubles(x: Long, y: Long, z: Long): Long = {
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
    // non-finite values, non-canonical encodings, or results that are close to limits of exponents
    if (Math.max(Math.max(e1, e2), e3) > 767 || e < 0 || e > 700 || isNonCanonical(h1, xl) || isNonCanonical(h2, yl) || isNonCanonical(h3, zl)) {
      return fmaAny(x, y, z)
    }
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
    var t = 0.0
    var te = 0.0
    var tl = 0
    if (e > e3) { // rounds down the third argument
      val pow10 = dp(Math.min(e - e3, 17))
      t = Math.floor(m3 / pow10)
      var r = (m3 - t * pow10) + c3
      if (r < 0.0) {
        t -= 1.0
        r += pow10
      }
      if (r >= pow10) {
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
        if (m3 == 0.0) return fmaAny(x, y, z)
        return Decimal64.canonize(z)
      }
      val pow10 = preciseDoublePow10s(j + 64)
      t = m3 * pow10
      if (t * 1.0E-18 > p) return Decimal64.canonize(z) // the product is too small to change the rounded sum
      te = productError(m3, pow10, t) + (m3 * preciseDoublePow10s(j + 192) + c3 * pow10)
      if (j < 32) tl = zl * pow10s(j).toInt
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
    if (sh < 1.2E17) return fmaAny(x, y, z) // can have no digits to round
    var b = 0
    if (sh < 7.555786372591432E22) b = 75 - Integer.numberOfLeadingZeros(low32(sh * 5.684341886080802E-14)) // 2^76 and 2^-44
    else if (sh < 3.2451855365842673E32) b = 107 - Integer.numberOfLeadingZeros(low32(sh * 1.3234889800848443E-23)) // 2^108 and 2^-76
    else if (sh < 1.3937965749081639E42) b = 139 - Integer.numberOfLeadingZeros(low32(sh * 3.0814879110195774E-33)) // 2^140 and 2^-108
    else b = 171 - Integer.numberOfLeadingZeros(low32(sh * 7.174648137343064E-43)) // 2^-140
    var d = (b * 315653 >> 20) - 15 // number of digits to round or less by 1
    if (preciseDoublePow10s(d + 80) * 1.000000000000001 <= sh) d += 1
    val pow10 = preciseDoublePow10s(d + 64)
    val q0 = Math.floor(sh / pow10)
    val p2 = q0 * pow10
    val rl = sl - (productError(q0, pow10, p2) + q0 * preciseDoublePow10s(d + 192))
    val rh = sh - p2
    var dq = Math.floor((rh + rl) / pow10 + 0.5)
    var r = (rh - dq * pow10) + rl
    val half = pow10 * 0.5
    if (d <= 16) {
      val ql = low32(q0) + low32(dq)
      r = Math.floor(r)
      r += (l - ql * pow10s(d).toInt - low32(r)).toDouble // exact
      if (Math.abs(r) >= half) {
        val odd = (ql & 1) != 0
        if (r > half || r == half && (odd || sticky)) dq += 1.0
        else if (-half > r || -half == r && odd && !sticky) dq -= 1.0
      }
    } else {
      if (Math.abs(Math.abs(r) - half) < half * 1.0E-9) return fmaAny(x, y, z) // is too close to a tie
      if (r > half) dq += 1.0
      else if (-half > r) dq -= 1.0
    }
    val q = q0 + dq
    val ed = e + d
    if (q <= 9007199254740991.0) packDouble(sign, q, ed)
    else {
      val m = long(q0) + low32(dq).toLong
      if (m <= 10000000000000000L) packLong(sign, m, ed)
      else fmaAny(x, y, z)
    }
  }

  @noinline
  private def fmaAny(x: Long, y: Long, z: Long): Long = {
    val significandMask = 0x1FFFFFFFFFFFFFL
    val largeMask = 0x6000000000000000L
    val infinity = 0x7800000000000000L
    var m1 = x & significandMask
    var offset1 = 53
    if ((x & largeMask) == largeMask) {
      if ((x & infinity) == infinity) return fmaNonFinite(x, y, z)
      m1 = largeSignificand(x)
      offset1 = 51
    }
    var m2 = y & significandMask
    var offset2 = 53
    if ((y & largeMask) == largeMask) {
      if ((y & infinity) == infinity) return fmaNonFinite(x, y, z)
      m2 = largeSignificand(y)
      offset2 = 51
    }
    val e = ((x >>> offset1).toInt & 0x3FF) + ((y >>> offset2).toInt & 0x3FF) - 398
    val signMask = 0x8000000000000000L
    val sign = (x ^ y) & signMask
    var m3 = z & significandMask
    var offset3 = 53
    if ((z & largeMask) == largeMask) {
      if ((z & infinity) == infinity) return fmaNonFinite(x, y, z)
      m3 = largeSignificand(z)
      offset3 = 51
    }
    val e3 = (z >>> offset3).toInt & 0x3FF
    val neg = (z ^ sign) >> 63
    if (m3 == 0L) multiply(sign, m1, m2, e)
    else if (m1 == 0L || m2 == 0L) pack(z & signMask, m3, e3)
    else if (e >= e3) fmaLow(sign, m1, m2, m3, neg, e - e3, e3)
    else fmaHigh(sign, m1, m2, m3, neg, e3 - e, e)
  }

  // Adds the third argument that has the exponent less by `de` than the product has, `neg` is -1 for different signs of them.
  // The product is scaled up to 32 digits, then the rest of digits of the third argument is rounded down
  private def fmaLow(sign: Long, m1: Long, m2: Long, m3: Long, neg: Long, de: Int, e: Int): Long = {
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
    roundWide(sign, x.toDouble * y.toDouble + t.toDouble, x * y + t, sticky != 0L, e + n)
  }

  // Adds the third argument that has the exponent greater by `de` than the product has, `neg` is -1 for different signs of them
  private def fmaHigh(sign: Long, m1: Long, m2: Long, m3: Long, neg: Long, de: Int, e: Int): Long = {
    val k = Math.min(16 - (digitCounts(java.lang.Long.numberOfLeadingZeros(m3)) + m3 >>> 58).toInt, de)
    val z = pow10s(k) * m3
    val n = de - k
    if (n > 16) fmaFar(neg & 0x8000000000000000L ^ sign, m1, m2, z, neg, n, e)
    else {
      val p = m1.toDouble * m2.toDouble
      val t = z.toDouble * dp(n)
      val lo = m1 * m2
      val tl = pow10s(n) * z
      if (neg == 0L) roundWide(sign, p + t, lo + tl, false, e)
      else roundWide(sign, p - t, lo - tl, false, e)
    }
  }

  // Adds the product to the third argument that has 16 digits and the exponent greater by `de`, which is greater than 16
  @noinline
  private def fmaFar(sign: Long, m1: Long, m2: Long, z: Long, neg: Long, de: Int, e: Int): Long = {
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
    if (m >= pow10) roundWide(sign, m.toDouble, m, sticky != 0L, e + 16 + n)
    else { // is possible only when `de` is 17, so all digits are needed because of cancellation
      if (borrow != 0L) r = pow10 - r
      roundWide(sign, m.toDouble * 1.0E16 + r.toDouble, m * pow10 + r, false, e)
    }
  }

  // Rounds a sum that is less than 2^108 by the absolute value and is passed as the estimated value with an error that is less than
  // 2^62 and the exact one modulo 2^64, so high bits are restored without `Math.multiplyHigh`. The exact sum is greater by a part
  // of the last digit if `sticky` is set (for positive sums that are not less than 10^16 only)
  private def roundWide(signOfSum: Long, estimatedSum: Double, low: Long, sticky: Boolean, e: Int): Long = {
    var lo = low
    var sign = (signOfSum >>> 32).toInt
    var hi = Math.floor((estimatedSum - unsignedLong(lo)) * 5.421010862427522E-20 + 0.5) // is divided by 2^64
    if (hi < 0.0) {
      sign ^= 0x80000000
      lo = -lo
      hi = -hi
      if (lo != 0L) hi -= 1.0
    }
    val s = hi * 1.8446744073709552E19 + unsignedLong(lo)
    if (hi == 0.0 && lo >= 0L && lo <= 10000000000000000L) {
      if (Integer.compareUnsigned(e, 750) <= 0) packLong(sign, lo, e)
      else pack(signOfInt(sign), lo, e)
    } else {
      var b = 0
      if (hi >= 4294967296.0) b = 128 - Integer.numberOfLeadingZeros(low32(hi * 2.3283064365386963E-10))
      else if (hi != 0.0) b = 96 - Integer.numberOfLeadingZeros(low32(hi))
      else b = bits((lo >>> 32).toInt, lo.toInt)
      var d = digitsByBits(b) // of the sum or less by 1
      if (productThresholds(d) <= s) d += 1
      roundDigits(sign, s, lo, sticky, Math.max(d - 16, 1), e)
    }
  }

  private def roundDigits(sign: Int, s: Double, lo: Long, sticky: Boolean, d: Int, e: Int): Long = {
    val pow10 = dp(d)
    val q0 = Math.floor(s / pow10) // with an error up to 2
    val r = lo - long(q0) * pow10s(d) // exact in spite of overflows
    val rh = (r >> 32).toInt * dp(DP32)
    val rl = unsigned(r.toInt)
    var dq = Math.floor((rh + rl) / pow10 + 0.5)
    val r2 = (rh - dq * pow10) + rl // exact when is less than 2^53 by the absolute value
    val ed = e + d
    if (ed < 0) {
      if (r2 < 0.0) dq -= 1.0
      var remainder = 0L
      if (r2 != 0.0 || sticky) remainder = 1L
      underflow(signOfInt(sign), long(q0) + low32(dq).toLong, remainder, ed)
    } else {
      val half = pow10 * 0.5
      if (Math.abs(r2) >= half) {
        val ql = low32(q0) + low32(dq)
        val odd = (ql & 1) != 0
        val error = (lo.toInt - ql * pow10s(d).toInt - low32(r2)).toDouble // of the remainder that is greater than 2^53
        val above = (r2 - half) + error
        val below = (r2 + half) + error
        if (above > 0.0 || above == 0.0 && (odd || sticky)) dq += 1.0
        else if (below < 0.0 || below == 0.0 && odd && !sticky) dq -= 1.0
      }
      val q = q0 + dq
      if (q <= 9007199254740991.0 && ed <= 750) packDouble(sign, q, ed)
      else {
        val m = long(q0) + low32(dq).toLong
        if (m > 10000000000000000L) roundDigits(sign, s, lo, sticky, d + 1, e) // the sum slightly exceeds a power of 10
        else pack(signOfInt(sign), m, ed)
      }
    }
  }

  private inline def signOfInt(sign: Int): Long = sign.toLong << 32

  private inline def unsignedLong(x: Long): Double = unsigned((x >>> 32).toInt) * dp(DP32) + unsigned(x.toInt)

  // Supports large significands for the most used rounding modes
  @noinline
  private def roundLarge(x: Long, minExponent: Int, roundingMode: RoundingMode): Long = {
    val h = (x >>> 32).toInt
    val l = x.toInt
    val hi = h & 0x7FFFF | 0x200000
    val e = h >>> 19 & 0x3FF
    val n = minExponent - e
    val isHalfEven = roundingMode eq RoundingMode.HALF_EVEN
    if ((h & 0x60000000) != 0x60000000 || e > 750 || minExponent > 750 || n <= 0 || n > 15 || isNonCanonical(hi, l) ||
      !isHalfEven && (roundingMode ne RoundingMode.HALF_UP)) roundAny(x, minExponent, roundingMode)
    else { // halves of the dividend and the divisor are exact and have the same quotient
      val m = hi * 2147483648.0 + (l >>> 1).toDouble
      val half = dp(n) * 0.5
      var q = Math.floor(m / half)
      val r = (m - q * half) * 2.0 + (l & 1).toDouble
      if (r > half || r == half && !(isHalfEven && (low32(q) & 1) == 0)) q += 1.0
      packDouble(h & 0x80000000, q, minExponent)
    }
  }

  @noinline
  private def roundAny(x: Long, minExponent: Int, roundingMode: RoundingMode): Long = {
    val largeMask = 0x6000000000000000L
    val infinity = 0x7800000000000000L
    var m = x & 0x1FFFFFFFFFFFFFL
    var offset = 53
    if ((x & largeMask) == largeMask) {
      if ((x & infinity) == infinity) return canonizeNonFinite(x)
      m = largeSignificand(x)
      offset = 51
    }
    val e = (x >>> offset).toInt & 0x3FF
    roundToExponent(x & 0x8000000000000000L, m, e, minExponent, roundingMode)
  }

  private def roundToExponent(sign: Long, m: Long, e: Int, minExponent: Int, roundingMode: RoundingMode): Long =
    if (e >= minExponent) pack(sign, m, e)
    else {
      val d = Math.min(minExponent - e, 17)
      val q = dropDigits(m, d)
      val r = m - pow10s(d) * q
      val half = halfPow10s(d)
      var threshold = half + (~q & 1L) // the minimal remainder to round away from zero
      if (roundingMode ne RoundingMode.HALF_EVEN) threshold = roundingThreshold(sign, r, half, roundingMode)
      pack(sign, (threshold - r - 1L >>> 63) + q, minExponent)
    }

  // Returns the minimal remainder to round away from zero for all rounding modes except `RoundingMode.HALF_EVEN`
  private def roundingThreshold(sign: Int, r: Double, half: Double, mode: Int): Double =
    if (mode == 0 || mode == 2 && sign == 0 || mode == 3 && sign != 0) 1.0 // RoundingMode.UP, CEILING, and FLOOR
    else if (mode == 5) half + 1.0 // RoundingMode.HALF_DOWN
    else {
      if (mode == 7 && r != 0.0) roundingError() // RoundingMode.UNNECESSARY
      4.611686018427388E18 // is greater than any remainder
    }

  // Returns the minimal remainder to round away from zero for all rounding modes except `RoundingMode.HALF_EVEN`
  private def roundingThreshold(sign: Long, r: Long, half: Long, roundingMode: RoundingMode): Long =
    if (roundingMode eq RoundingMode.HALF_UP) half
    else if (roundingMode eq RoundingMode.HALF_DOWN) half + 1L
    else if ((roundingMode eq RoundingMode.UP) || (roundingMode eq RoundingMode.CEILING) && sign == 0L ||
      (roundingMode eq RoundingMode.FLOOR) && sign != 0L) 1L
    else {
      if ((roundingMode eq RoundingMode.UNNECESSARY) && r != 0L) roundingError()
      0x7FFFFFFFFFFFFFFFL // is greater than any remainder
    }

  // Rounds down to an integer after dropping from 1 to 17 digits, see comments in `toLong`
  private def dropDigits(m: Long, digits: Int): Long =
    Math.multiplyHigh(m << 9, reciprocals(digits) + 1L) >>> ((digits * 217706 >>> 16) + 8)

  // Checks if `x < y + bias` for numbers that have the same order as arguments, so 0 is for `<` and 1 is for `<=`
  @noinline
  private def isLess(x: Long, y: Long, bias: Int): Boolean = {
    val significandMask = 0x1FFFFFFFFFFFFFL
    val largeMask = 0x6000000000000000L
    val infinity = 0x7800000000000000L
    val exponentMask = 0x7FE0000000000000L
    var m1 = x & significandMask
    var shift1 = 0
    if ((x & largeMask) == largeMask) {
      if ((x & infinity) == infinity) return isLessNonFinite(x, y, bias)
      m1 = largeSignificand(x)
      shift1 = 2
    }
    var m2 = y & significandMask
    var shift2 = 0
    if ((y & largeMask) == largeMask) {
      if ((y & infinity) == infinity) return isLessNonFinite(x, y, bias)
      m2 = largeSignificand(y)
      shift2 = 2
    }
    var k1 = 0L
    if (m1 != 0L) {
      val n1 = digitCounts(java.lang.Long.numberOfLeadingZeros(m1)) + m1 >>> 58
      k1 = scalesTo16Digits(n1.toInt) * m1 + (x << shift1 & exponentMask) + (n1 << 53) ^ x >> 63
    }
    var k2 = 0L
    if (m2 != 0L) {
      val n2 = digitCounts(java.lang.Long.numberOfLeadingZeros(m2)) + m2 >>> 58
      k2 = scalesTo16Digits(n2.toInt) * m2 + (y << shift2 & exponentMask) + (n2 << 53) ^ y >> 63
    }
    k2 + bias > k1
  }

  // Multiplies non-finite values or values with significands that are not less than 2^53
  private def multiplyLarge(x: Long, y: Long): Long = {
    val significandMask = 0x1FFFFFFFFFFFFFL
    val largeMask = 0x6000000000000000L
    val infinity = 0x7800000000000000L
    var m1 = x & significandMask
    var offset1 = 53
    if ((x & largeMask) == largeMask) {
      if ((x & infinity) == infinity) return multiplyNonFinite(x, y)
      m1 = largeSignificand(x)
      offset1 = 51
    }
    var m2 = y & significandMask
    var offset2 = 53
    if ((y & largeMask) == largeMask) {
      if ((y & infinity) == infinity) return multiplyNonFinite(x, y)
      m2 = largeSignificand(y)
      offset2 = 51
    }
    multiply((x ^ y) & 0x8000000000000000L, m1, m2,
      ((x >>> offset1).toInt & 0x3FF) + ((y >>> offset2).toInt & 0x3FF) - 398)
  }

  private def multiply(sign: Long, m1: Long, m2: Long, e: Int): Long = {
    val s1 = java.lang.Long.numberOfLeadingZeros(m1) - 1
    val s2 = java.lang.Long.numberOfLeadingZeros(m2) - 1
    val s = s1 + s2 // the product is less than 2^(126 - s)
    val m = m1 * m2
    if (s >= 73 && Integer.compareUnsigned(e, 750) <= 0) { // the same as `pack`, but for products that are less than 2^53
      val q = java.lang.Long.rotateRight(m * -3689348814741910323L, 1)
      if (java.lang.Long.compareUnsigned(q, 1844674407370955161L) > 0) e.toLong << 53 | m | sign
      else if (m == 0L) 0x31C0000000000000L
      else {
        var m3 = q
        var e3 = e + 1
        if ((q & 0xFFL) == 0L) { // can be divisible by 10^8 only if is divisible by 2^8
          val q8 = java.lang.Long.rotateRight(q * -4078282918271054303L, 8)
          if (java.lang.Long.compareUnsigned(q8, 184467440737L) <= 0) {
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

  private def divide(sign: Long, m1: Long, m2: Long, exponent: Int): Long = {
    val inv = 1.0 / m2.toDouble // the only division
    val ratio = m1.toDouble * inv
    val bits = java.lang.Double.doubleToRawLongBits(ratio)
    val k = (powersFor16Digits((bits >>> 52).toInt - 960) - bits >> 53).toInt // from 0 to 32
    // The error of the estimated quotient is less than 8, so after subtraction of 8 it isn't greater than the exact one
    val q0 = (doublePow10s(k) * ratio).toLong - 8L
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
    val infinity = 0x7800000000000000L
    var m1 = x & significandMask
    var offset1 = 53
    if ((x & largeMask) == largeMask) {
      if ((x & infinity) == infinity) return addNonFinite(x, y)
      m1 = largeSignificand(x)
      offset1 = 51
    }
    var m2 = y & significandMask
    var offset2 = 53
    if ((y & largeMask) == largeMask) {
      if ((y & infinity) == infinity) return addNonFinite(x, y)
      m2 = largeSignificand(y)
      offset2 = 51
    }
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
    val r = m2 - pow10s(d) * q
    val m = (halfPow10s(d) - (sum & 1L) + r >> 63) + sum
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
    val e2 = e - de
    if (m1 == 0L) pack(m2 & 0x8000000000000000L ^ sign, Math.abs(m2), e2)
    else if (de > k) addFar(sign, m1, m2, e - k, de - k, k)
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
    val m = (Math.multiplyHigh(m2 << 9, reciprocals(d)) >> ((d * 217706 >>> 16) + 8)) + pow10s(k) * m1
    roundSum(sign, m, pow10s(k + d) * m1 + m2, d, e)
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

  @noinline
  private def equalNonFinite(x: Long, y: Long): Boolean = {
    val rank = nonFiniteRank(y)
    nonFiniteRank(x) == rank && rank != 2
  }

  // Returns the order in comparisons with at least one non-finite value: -1 for -Infinity, 0 for finite values, 1 for Infinity,
  // and 2 for NaN
  @noinline
  private def nonFiniteRank(x: Long): Int = {
    val nan = 0x7C00000000000000L
    val infinity = 0x7800000000000000L
    if ((x & infinity) != infinity) 0
    else if ((x & nan) == nan) 2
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
    if (Integer.compareUnsigned(e, 750) > 0) packExtreme(sign, m, e)
    else {
      val q = java.lang.Long.rotateRight(m * -3689348814741910323L, 1) // see comments in `canonizeAny`
      if (java.lang.Long.compareUnsigned(q, 1844674407370955161L) <= 0) {
        if (m == 0L) 0x31C0000000000000L
        else removeTrailingZeros(sign, q, e + 1)
      } else if (m < 0x20000000000000L) e.toLong << 53 | m | sign
      else e.toLong << 51 | m & 0x7FFFFFFFFFFFFL | sign | 0x6000000000000000L
    }

  // Canonizes a finite value with the exponent that isn't in the range from 0 to 750
  @noinline
  private def packExtreme(sign: Long, significand: Long, exponent: Int): Long = {
    val largeMask = 0x6000000000000000L
    val infinity = 0x7800000000000000L
    if (significand == 0L) 0x31C0000000000000L
    else if (exponent < 0) underflow(sign, significand, 0L, exponent)
    else if (exponent > 782) sign | infinity // there is no room for 16 additional trailing zeros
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
        if ((digitCounts(java.lang.Long.numberOfLeadingZeros(m)) + m >>> 58) + zeros > 16) return sign | infinity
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

  // Truncates to a double for significands that are less than 2^53 and not greater numbers of fractional digits than 22,
  // the quotient of them cannot be rounded up to the next integer
  private inline def truncate(h: Int, l: Int, e: Int): Double = {
    var q = Math.floor(((h & 0x1FFFFF) * dp(DP32) + unsigned(l)) / dp(398 - e))
    if (h < 0) q = -q
    q
  }

  // Is exact for products that are less than 2^53, requires biased exponents from 398 to 420
  private inline def scaleUp(h: Int, l: Int, e: Int): Double = {
    var z = ((h & 0x1FFFFF) * dp(DP32) + unsigned(l)) * dp(e - 398)
    if (h < 0) z = -z
    z
  }

  @noinline
  private def truncateToLong(x: Long): Long = {
    val largeMask = 0x6000000000000000L
    val infinity = 0x7800000000000000L
    val nan = 0x7C00000000000000L
    val sign = x >> 63
    var m = x & 0x1FFFFFFFFFFFFFL
    var offset = 53
    if ((x & largeMask) == largeMask) {
      m = largeSignificand(x)
      offset = 51
    }
    var e = (x >>> offset).toInt & 0x3FF
    if ((x & infinity) == infinity) { // is converted as 0 or as an overflowed number
      m = 1L
      e = 767
      if ((x & nan) == nan) m = 0L
    }
    if (e < 398) {
      val digits = Math.min(398 - e, 17)
      m = Math.multiplyHigh(m << 9, reciprocals(digits) + 1L) >>> ((digits * 217706 >>> 16) + 8) // see comments in `toLong`
    } else if (m != 0L && e != 398) {
      val limit = 0x7FFFFFFFFFFFFFFFL - sign // the absolute value of the minimal or maximal value
      val pow10 = pow10s(Math.min(e - 398, 18))
      val p = m * pow10
      if (e > 416 || p < 0L || Math.multiplyHigh(m, pow10) != 0L) m = limit
      else m = p
    }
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
    if (e < 334 || e > 461) toAnyDouble(x)
    else {
      val d = m.toDouble
      val pow10 = preciseDoublePow10s(e - 334)
      val p = d * pow10
      // The exact product is a sum of `p` and `r` with the relative error that is less than 2^-100
      val r = productError(d, pow10, p) + (d * preciseDoublePow10s(e - 206) + (m - d.toLong).toInt * pow10)
      var z = r * 1.0000000000009095 + p
      if (r * 0.9999999999990905 + p == z) {
        if (x < 0L) z = -z
        z
      } else toAnyDouble(x) // is too close to a tie
    }
  }

  // Supports any values, including non-finite ones, and those that are close to ties
  @noinline
  private def toAnyDouble(x: Long): Double = {
    val largeMask = 0x6000000000000000L
    val infinity = 0x7800000000000000L
    val nan = 0x7C00000000000000L
    var m = x & 0x1FFFFFFFFFFFFFL
    var offset = 53
    if ((x & largeMask) == largeMask) {
      if ((x & infinity) == infinity) {
        if ((x & nan) == nan) return Double.NaN
        return java.lang.Double.longBitsToDouble(x & 0x8000000000000000L | 0x7FF0000000000000L)
      }
      m = largeSignificand(x)
      offset = 51
    }
    val e = (x >>> offset).toInt & 0x3FF
    var d = m.toDouble
    if (e != 398) d = java.lang.Double.parseDouble(s"${m}e${e - 398}")
    if (x < 0L) d = -d
    d
  }

  // Returns 0 for non-canonical encodings of significands that are greater than 10^16 - 1
  private def largeSignificand(x: Long): Long = {
    var m = x & 0x7FFFFFFFFFFFFL | 0x20000000000000L
    if (m > 9999999999999999L) m = 0L // non-canonical encoding
    m
  }

  // The following methods require at least one non-finite argument, all 5 bits below the sign are set for NaNs only,
  // and all except the lowest of them are set for infinities

  @noinline
  private def addNonFinite(x: Long, y: Long): Long = {
    val nan = 0x7C00000000000000L
    val infinity = 0x7800000000000000L
    var z = y // the infinite argument if there are no NaNs
    if ((x & infinity) == infinity) z = x
    if ((x & nan) == nan || (y & nan) == nan ||
      (x ^ y) >>> 58 == 32L) nan // the only difference in 6 high bits is the sign, so infinities are opposite
    else z & 0xF800000000000000L
  }

  @noinline
  private def multiplyNonFinite(x: Long, y: Long): Long = {
    val largeMask = 0x6000000000000000L
    val nan = 0x7C00000000000000L
    val infinity = 0x7800000000000000L
    var z = x // the finite argument, if any
    if ((x & infinity) == infinity) z = y
    if ((x & nan) == nan || (y & nan) == nan || {
      if ((z & largeMask) != largeMask) z << 11 == 0L
      else (z & infinity) != infinity && largeSignificand(z) == 0L
    }) nan
    else (x ^ y) & 0x8000000000000000L | infinity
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
    if ((x & nan) == nan || (y & nan) == nan ||
      (x & y & infinity) == infinity) nan
    else if ((x & infinity) == infinity) (x ^ y) & 0x8000000000000000L | infinity
    else 0x31C0000000000000L
  }

  @noinline
  private def remainderNonFinite(x: Long, y: Long): Long = {
    val nan = 0x7C00000000000000L
    val infinity = 0x7800000000000000L
    if ((x & infinity) == infinity || (y & nan) == nan) nan
    else Decimal64.canonize(x)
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
    if (java.lang.Long.compareUnsigned(q, 184467440737L) <= 0) {
      m = q
      e += 8
    }
    removeUpTo7TrailingZeros(sign, m, e)
  }

  private def removeUpTo7TrailingZeros(sign: Long, significand: Long, biasedExponent: Int): Decimal64 = {
    var m = significand
    var e = biasedExponent
    var q = java.lang.Long.rotateRight(m * -3276141747490816367L, 4)
    if (java.lang.Long.compareUnsigned(q, 1844674407370955L) <= 0) {
      m = q
      e += 4
    }
    q = java.lang.Long.rotateRight(m * -8116567392432202711L, 2)
    if (java.lang.Long.compareUnsigned(q, 184467440737095516L) <= 0) {
      m = q
      e += 2
    }
    q = java.lang.Long.rotateRight(m * -3689348814741910323L, 1)
    if (java.lang.Long.compareUnsigned(q, 1844674407370955161L) <= 0) {
      m = q
      e += 1
    }
    e.toLong << 53 | m | sign // `m` is less than 2^53 because at least one trailing zero was removed before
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

  /**
    * Powers of 10 by numbers of digits. Is precalculated by:
    * {{{
    * val scalesTo16Digits: Array[Long] = Array.tabulate(17)(i => pow10s(16 - i))
    * }}}
    */
  private val scalesTo16Digits: Array[Long] = Array(
    10000000000000000L, 1000000000000000L, 100000000000000L, 10000000000000L, 1000000000000L, 100000000000L,
    10000000000L, 1000000000L, 100000000L, 10000000L, 1000000L, 100000L, 10000L, 1000L, 100L, 10L, 1L
  )

  /**
    * Exact powers of 10 up to 10^22 and the nearest doubles for others. Is precalculated by:
    * {{{
    * val doublePow10s: Array[Double] = Array.tabulate(33)(i => BigInteger.TEN.pow(i).doubleValue)
    * }}}
    */
  private val doublePow10s: Array[Double] = Array(
    1.0, 10.0, 100.0, 1000.0, 10000.0, 100000.0, 1000000.0, 1.0E7, 1.0E8, 1.0E9, 1.0E10, 1.0E11, 1.0E12, 1.0E13, 1.0E14,
    1.0E15, 1.0E16, 1.0E17, 1.0E18, 1.0E19, 1.0E20, 1.0E21, 1.0E22, 1.0E23, 1.0E24, 1.0E25, 1.0E26, 1.0E27, 1.0E28,
    1.0E29, 1.0E30, 1.0E31, 1.0E32
  )

  /**
    * For the high bits `i` of positive doubles from 2^-63 to 2^64: (powersFor16Digits(i) - bits) >> 53 is the power of 10
    * to scale the double to the range from 10^15 to 10^16. Thresholds are greater than powers of 10 by 6 units in the
    * last place, so doubles with the relative error up to 2^-51 are scaled to 10^15 at least, but can slightly exceed
    * 10^16. Is precalculated by:
    * {{{
    * val powersFor16Digits: Array[Long] = Array.tabulate(127) { i =>
    *   val min = i + 960L << 52
    *   val n = Iterator.from(-20).find(n => java.lang.Double.doubleToRawLongBits(s"1e$n".toDouble) + 6L > min).get
    *   Math.min(java.lang.Double.doubleToRawLongBits(s"1e$n".toDouble) + 6L, (1L << 52) + min) + (16L - n << 53) - 1L
    * }
    * }}}
    */
  private val powersFor16Digits: Array[Long] = Array(
    4634204016564240383L, 4638707616191610879L, 4643211215818981375L, 4643899913050145713L, 4643211215818981375L,
    4647714815446351871L, 4649701586892149916L, 4647714815446351871L, 4652218415073722367L, 4655827779287812545L,
    4652218415073722367L, 4656722014701092863L, 4661225614328463359L, 4661792617102005787L, 4661225614328463359L,
    4665729213955833855L, 4667563867329604512L, 4665729213955833855L, 4670232813583204351L, 4673652030207260295L,
    4670232813583204351L, 4674736413210574847L, 4679240012837945343L, 4679688173367716374L, 4679240012837945343L,
    4683743612465315839L, 4685429713034372250L, 4683743612465315839L, 4688247212092686335L, 4691480737710849472L,
    4688247212092686335L, 4692750811720056831L, 4697254411347427327L, 4697586514998515354L, 4697254411347427327L,
    4701758010974797823L, 4703299040445500479L, 4701758010974797823L, 4706261610602168319L, 4709313797347389261L,
    4706261610602168319L, 4710765210229538815L, 4715268809856909311L, 4715487576712408466L, 4715268809856909311L,
    4719772409484279807L, 4721171767960496374L, 4719772409484279807L, 4724276009111650303L, 4727151107113763634L,
    4724276009111650303L, 4728779608739020799L, 4733283208366391295L, 4733391294757448193L, 4733283208366391295L,
    4737786807993761791L, 4739047815889425536L, 4737786807993761791L, 4742290407621132287L, 4744992567397554591L,
    4742290407621132287L, 4746794007248502783L, 4751297606875873279L, 4751297606875873285L, 4751297606875873279L,
    4755801206503243775L, 4756927106410086405L, 4755801206503243775L, 4760304806130614271L, 4762838080921010181L,
    4760304806130614271L, 4764808405757984767L, 4769100899152822277L, 4764808405757984767L, 4769312005385355263L,
    4773815605012725759L, 4774809563524235269L, 4773815605012725759L, 4778319204640096255L, 4780687552686325765L,
    4778319204640096255L, 4782822804267466751L, 4786909139232096261L, 4782822804267466751L, 4787326403894837247L,
    4791830003522207743L, 4792695113014837253L, 4791830003522207743L, 4796333603149578239L, 4798540889922207749L,
    4796333603149578239L, 4800837202776948735L, 4804722211149578245L, 4800837202776948735L, 4805340802404319231L,
    4809844402031689727L, 4810583682404319237L, 4809844402031689727L, 4814348001659060223L, 4816398002031689733L,
    4814348001659060223L, 4818851601286430719L, 4822540001659060229L, 4818851601286430719L, 4823355200913801215L,
    4827858800541171711L, 4828475200913801221L, 4827858800541171711L, 4832362400168542207L, 4834258800541171717L,
    4832362400168542207L, 4836865999795912703L, 4840362400168542213L, 4836865999795912703L, 4841369599423283199L,
    4845873199050653695L, 4846369599423283205L, 4845873199050653695L, 4850376798678024191L, 4852123199050653701L,
    4850376798678024191L, 4854880398305394687L, 4858189298678024197L, 4854880398305394687L, 4859383997932765183L,
    4863887597560135679L, 4864266810432765189L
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
    * 10^i / 2, except 2^62 for the last one that is for rounding of any significand to zero. Is precalculated by:
    * {{{
    * val halfPow10s: Array[Long] = Array.tabulate(18) { i =>
    *   var half = 1L << 62
    *   if (i != 17) half = pow10s(i) >> 1
    *   half
    * }
    * }}}
    */
  private val halfPow10s: Array[Long] = Array(
    0L, 5L, 50L, 500L, 5000L, 50000L, 500000L, 5000000L, 50000000L, 500000000L, 5000000000L, 50000000000L,
    500000000000L, 5000000000000L, 50000000000000L, 500000000000000L, 5000000000000000L, 4611686018427387904L
  )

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
    * Powers of 10 and 2^32 at the end. The latter is used for conversion of high 32 bits instead of the constant,
    * otherwise JavaScriptCore speculates on 52-bit integers and falls back to the unoptimized code after their overflows.
    * Is precalculated by:
    * {{{
    * val dp: Array[Double] = Array.tabulate(40) { i =>
    *   var d = 4294967296.0
    *   if (i != 39) d = s"1e$i".toDouble
    *   d
    * }
    * }}}
    */
  private val dp: Array[Double] = Array(
    1.0, 10.0, 100.0, 1000.0, 10000.0, 100000.0, 1000000.0, 1.0E7, 1.0E8, 1.0E9, 1.0E10, 1.0E11, 1.0E12, 1.0E13, 1.0E14,
    1.0E15, 1.0E16, 1.0E17, 1.0E18, 1.0E19, 1.0E20, 1.0E21, 1.0E22, 1.0E23, 1.0E24, 1.0E25, 1.0E26, 1.0E27, 1.0E28,
    1.0E29, 1.0E30, 1.0E31, 1.0E32, 1.0E33, 1.0E34, 1.0E35, 1.0E36, 1.0E37, 1.0E38, 4.294967296E9
  )

  /**
    * Powers of 10 from 10^-64 to 10^63 and then differences between exact and stored values, their sums have the relative
    * error that is less than 2^-102. Is precalculated by:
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
    * val preciseDoublePow10s: Array[Double] = Array.tabulate(256) { i =>
    *   val n = (i & 127) - 64
    *   if (i > 127) pow10Error(n)
    *   else s"1e$n".toDouble
    * }
    * }}}
    */
  private val preciseDoublePow10s: Array[Double] = Array(
    1.0E-64, 1.0E-63, 1.0E-62, 1.0E-61, 1.0E-60, 1.0E-59, 1.0E-58, 1.0E-57, 1.0E-56, 1.0E-55, 1.0E-54, 1.0E-53, 1.0E-52,
    1.0E-51, 1.0E-50, 1.0E-49, 1.0E-48, 1.0E-47, 1.0E-46, 1.0E-45, 1.0E-44, 1.0E-43, 1.0E-42, 1.0E-41, 1.0E-40, 1.0E-39,
    1.0E-38, 1.0E-37, 1.0E-36, 1.0E-35, 1.0E-34, 1.0E-33, 1.0E-32, 1.0E-31, 1.0E-30, 1.0E-29, 1.0E-28, 1.0E-27, 1.0E-26,
    1.0E-25, 1.0E-24, 1.0E-23, 1.0E-22, 1.0E-21, 1.0E-20, 1.0E-19, 1.0E-18, 1.0E-17, 1.0E-16, 1.0E-15, 1.0E-14, 1.0E-13,
    1.0E-12, 1.0E-11, 1.0E-10, 1.0E-9, 1.0E-8, 1.0E-7, 1.0E-6, 1.0E-5, 1.0E-4, 0.001, 0.01, 0.1, 1.0, 10.0, 100.0,
    1000.0, 10000.0, 100000.0, 1000000.0, 1.0E7, 1.0E8, 1.0E9, 1.0E10, 1.0E11, 1.0E12, 1.0E13, 1.0E14, 1.0E15, 1.0E16,
    1.0E17, 1.0E18, 1.0E19, 1.0E20, 1.0E21, 1.0E22, 1.0E23, 1.0E24, 1.0E25, 1.0E26, 1.0E27, 1.0E28, 1.0E29, 1.0E30,
    1.0E31, 1.0E32, 1.0E33, 1.0E34, 1.0E35, 1.0E36, 1.0E37, 1.0E38, 1.0E39, 1.0E40, 1.0E41, 1.0E42, 1.0E43, 1.0E44,
    1.0E45, 1.0E46, 1.0E47, 1.0E48, 1.0E49, 1.0E50, 1.0E51, 1.0E52, 1.0E53, 1.0E54, 1.0E55, 1.0E56, 1.0E57, 1.0E58,
    1.0E59, 1.0E60, 1.0E61, 1.0E62, 1.0E63, 3.469426116645307E-81, -6.6510839088559944E-80, -3.9522812353889814E-79,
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
    -2.0816681711721684E-19, -5.551115123125783E-18, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0,
    0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 8388608.0, 1.6777216E7, -9.05969664E8, -4.764729344E9,
    -1.3287555072E10, 4.16880263168E11, 8.566849142784E12, -1.9884624838656E13, 3.64103705034752E14,
    -5.366162204393472E15, 5.442476901295718E16, 5.4424769012957184E17, 3.1366338920820244E18, -4.242063737401796E19,
    4.6123734179787886E20, 2.251190176543966E21, 6.029083362839682E22, -3.037860284270037E23, -6.200086450407783E23,
    -4.488571267807592E25, -1.393721169594141E26, -8.821361405306423E27, 7.024271097546445E28, 6.860180964052979E28,
    -4.38458430450762E30, -4.38458430450762E31, 5.3509723052451824E32, -7.629769841091887E33, 6.779051325638372E33,
    6.779051325638372E34, 6.779051325638373E35, -7.829154040459625E37, -1.0235067020408552E38, -9.190283508143379E39,
    -4.834669211555366E40, 5.618805100255864E41, 2.831211950439536E42, 5.061286470292598E43, 5.061286470292598E44,
    -3.5021996859431613E45, -5.785795994272697E46
  )

  /**
    * For numbers of the binary exponent starting from 2^-107: floor(log10(2^(i - 107))). Is precalculated by:
    * {{{
    * val decimalExponents: Array[Int] = Array.tabulate(214)(i => (i - 107) * 315653 >> 20)
    * }}}
    */
  private val decimalExponents: Array[Int] = Array(
    -33, -32, -32, -32, -32, -31, -31, -31, -30, -30, -30, -29, -29, -29, -28, -28, -28, -28, -27, -27, -27, -26, -26,
    -26, -25, -25, -25, -25, -24, -24, -24, -23, -23, -23, -22, -22, -22, -22, -21, -21, -21, -20, -20, -20, -19, -19,
    -19, -19, -18, -18, -18, -17, -17, -17, -16, -16, -16, -16, -15, -15, -15, -14, -14, -14, -13, -13, -13, -13, -12,
    -12, -12, -11, -11, -11, -10, -10, -10, -10, -9, -9, -9, -8, -8, -8, -7, -7, -7, -7, -6, -6, -6, -5, -5, -5, -4, -4,
    -4, -4, -3, -3, -3, -2, -2, -2, -1, -1, -1, 0, 0, 0, 0, 1, 1, 1, 2, 2, 2, 3, 3, 3, 3, 4, 4, 4, 5, 5, 5, 6, 6, 6, 6,
    7, 7, 7, 8, 8, 8, 9, 9, 9, 9, 10, 10, 10, 11, 11, 11, 12, 12, 12, 12, 13, 13, 13, 14, 14, 14, 15, 15, 15, 15, 16,
    16, 16, 17, 17, 17, 18, 18, 18, 18, 19, 19, 19, 20, 20, 20, 21, 21, 21, 21, 22, 22, 22, 23, 23, 23, 24, 24, 24, 24,
    25, 25, 25, 26, 26, 26, 27, 27, 27, 27, 28, 28, 28, 29, 29, 29, 30, 30, 30, 31, 31, 31, 31
  )

  /**
    * Minimal doubles that aren't less than powers of 10 from 10^-32 to 10^33. Is precalculated by:
    * {{{
    * val doubleThresholds: Array[Double] = Array.tabulate(66) { i =>
    *   var bits = java.lang.Double.doubleToRawLongBits(s"1e${i - 32}".toDouble)
    *   if (pow10Error(i - 32) > 0.0) bits += 1L
    *   java.lang.Double.longBitsToDouble(bits)
    * }
    * }}}
    */
  private val doubleThresholds: Array[Double] = Array(
    1.0E-32, 1.0E-31, 1.0E-30, 1.0000000000000001E-29, 1.0000000000000001E-28, 1.0E-27, 1.0E-26, 1.0E-25,
    1.0000000000000001E-24, 1.0000000000000001E-23, 1.0E-22, 1.0000000000000001E-21, 1.0000000000000001E-20,
    1.0000000000000001E-19, 1.0E-18, 1.0E-17, 1.0000000000000001E-16, 1.0E-15, 1.0000000000000002E-14, 1.0E-13,
    1.0000000000000002E-12, 1.0000000000000001E-11, 1.0E-10, 1.0E-9, 1.0E-8, 1.0000000000000001E-7,
    1.0000000000000002E-6, 1.0E-5, 1.0E-4, 0.001, 0.01, 0.1, 1.0, 10.0, 100.0, 1000.0, 10000.0, 100000.0, 1000000.0,
    1.0E7, 1.0E8, 1.0E9, 1.0E10, 1.0E11, 1.0E12, 1.0E13, 1.0E14, 1.0E15, 1.0E16, 1.0E17, 1.0E18, 1.0E19, 1.0E20, 1.0E21,
    1.0E22, 1.0000000000000001E23, 1.0000000000000001E24, 1.0E25, 1.0E26, 1.0E27, 1.0000000000000002E28,
    1.0000000000000001E29, 1.0E30, 1.0000000000000001E31, 1.0E32, 1.0000000000000001E33
  )

  /**
    * High 26 bits of significands of powers of 10. Is precalculated by:
    * {{{
    * val highPow10s: Array[Double] = Array.tabulate(23) { i =>
    *   val c = dp(i) * 134217729.0
    *   c - (c - dp(i))
    * }
    * }}}
    */
  private val highPow10s: Array[Double] = Array(
    1.0, 10.0, 100.0, 1000.0, 10000.0, 100000.0, 1000000.0, 1.0E7, 1.0E8, 1.0E9, 1.0E10, 1.0E11, 9.99999995904E11,
    1.0000000090112E13, 1.00000000376832E14, 1.00000000376832E15, 1.0000000004128768E16, 1.000000005781586E17,
    1.0000000014866186E18, 9.999999980506448E18, 9.999999980506448E19, 1.0000000024486913E21, 1.0000000059671285E22
  )

  /**
    * For numbers of digits: powers of 10, except the last one that is greater to skip 10^16 - 1 rounded to 10^16. Is
    * precalculated by:
    * {{{
    * val digitThresholds: Array[Double] = Array.tabulate(17) { i =>
    *   var d = 1.0E17
    *   if (i != 16) d = s"1e$i".toDouble
    *   d
    * }
    * }}}
    */
  private val digitThresholds: Array[Double] = Array(
    1.0, 10.0, 100.0, 1000.0, 10000.0, 100000.0, 1000000.0, 1.0E7, 1.0E8, 1.0E9, 1.0E10, 1.0E11, 1.0E12, 1.0E13, 1.0E14,
    1.0E15, 1.0E17
  )

  /**
    * For numbers of bits: numbers of digits of the minimal value with that number of bits. Is precalculated by:
    * {{{
    * val digitsByBits: Array[Int] = Array.tabulate(110) { i =>
    *   var n = 1
    *   if (i >= 2) n = BigInteger.ONE.shiftLeft(i - 1).toString.length
    *   n
    * }
    * }}}
    */
  private val digitsByBits: Array[Int] = Array(
    1, 1, 1, 1, 1, 2, 2, 2, 3, 3, 3, 4, 4, 4, 4, 5, 5, 5, 6, 6, 6, 7, 7, 7, 7, 8, 8, 8, 9, 9, 9, 10, 10, 10, 10, 11, 11,
    11, 12, 12, 12, 13, 13, 13, 13, 14, 14, 14, 15, 15, 15, 16, 16, 16, 16, 17, 17, 17, 18, 18, 18, 19, 19, 19, 19, 20,
    20, 20, 21, 21, 21, 22, 22, 22, 22, 23, 23, 23, 24, 24, 24, 25, 25, 25, 25, 26, 26, 26, 27, 27, 27, 28, 28, 28, 28,
    29, 29, 29, 30, 30, 30, 31, 31, 31, 32, 32, 32, 32, 33, 33
  )

  /**
    * Thresholds are a bit greater than powers of 10 to not round more digits than needed. Is precalculated by:
    * {{{
    * val productThresholds: Array[Double] = Array.tabulate(40)(i => s"1e$i".toDouble * 1.000000000000001)
    * }}}
    */
  private val productThresholds: Array[Double] = Array(
    1.000000000000001, 10.00000000000001, 100.00000000000011, 1000.0000000000011, 10000.000000000011,
    100000.00000000012, 1000000.0000000012, 1.0000000000000011E7, 1.000000000000001E8, 1.0000000000000011E9,
    1.0000000000000011E10, 1.000000000000001E11, 1.0000000000000011E12, 1.0000000000000012E13, 1.0000000000000011E14,
    1.0000000000000011E15, 1.0000000000000012E16, 1.0000000000000011E17, 1.0000000000000012E18, 1.000000000000001E19,
    1.0000000000000011E20, 1.000000000000001E21, 1.000000000000001E22, 1.0000000000000011E23, 1.000000000000001E24,
    1.0000000000000012E25, 1.000000000000001E26, 1.0000000000000011E27, 1.000000000000001E28, 1.000000000000001E29,
    1.0000000000000011E30, 1.0000000000000011E31, 1.0000000000000011E32, 1.0000000000000011E33, 1.0000000000000011E34,
    1.000000000000001E35, 1.0000000000000012E36, 1.000000000000001E37, 1.0000000000000011E38, 1.000000000000001E39
  )
}
