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
  def fromInt(x: Int): Decimal64 = {
    val m = x.toLong
    m & 0x8000000000000000L | 0x31C0000000000000L | Math.abs(m)
  }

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
    * Decimal numbers that have up to 15 significant digits are restored, so `0.1` is converted to `0.1`, except those that
    * are stored as subnormal doubles (less than `2.2250738585072014E-308` by the absolute value).
    *
    * @param x the number to convert
    * @return the nearest value, infinity for infinities, or NaN for NaNs
    */
  def fromDouble(x: Double): Decimal64 = {
    val absX = Math.abs(x)
    val bits = java.lang.Double.doubleToRawLongBits(absX)
    val i = (bits >>> 52).toInt - 895
    if (Integer.compareUnsigned(i, 256) >= 0) fromAnyDouble(x)
    else {
      val k = (powersForDoubles(i) - bits >> 53).toInt // from -23 to 54
      val j = (k << 1) + 128
      val pow10 = preciseDoublePow10s(j)
      val p = absX * pow10 // from 10^15 to 10^16, the exact product is a sum of it and the error term below
      val q = p.toLong
      val d = Math.fma(absX, pow10, -p) + preciseDoublePow10s(j + 1) * absX + (p - q.toDouble) // is greater than -1.5
      val r = ((d + 2.5) * 1099511627776.0).toLong // is rounded half up after dropping of the lowest 40 bits
      if ((r + 1L & 0xFFFFFFFFFFL) <= 1L) fromAnyDouble(x) // is too close to a tie
      else pack(java.lang.Double.doubleToRawLongBits(x) & 0x8000000000000000L, (r >> 40) + q - 2L, 398 - k)
    }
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
    def +(y: Decimal64): Decimal64 = add(x, y)

    /**
      * Subtracts values, rounding the exact difference half to even to 16 significant digits. The result is canonized.
      *
      * @param y the value to subtract
      * @return the difference, or NaN if any argument is NaN or arguments are infinities with the same sign
      */
    def -(y: Decimal64): Decimal64 = add(x, y ^ 0x8000000000000000L)

    /**
      * Multiplies values, rounding the exact product half to even to 16 significant digits (or less for subnormal
      * values). The result is canonized, overflows to infinity, and underflows to zero.
      *
      * @param y the value to multiply by
      * @return the product, or NaN if any argument is NaN or zero is multiplied by infinity
      */
    def *(y: Decimal64): Decimal64 =
      if (((x << 1 & x | y << 1 & y) & 0x4000000000000000L) != 0L) multiplyLarge(x, y) // any has 2 highest bits of the exponent set
      else {
        val significandMask = 0x1FFFFFFFFFFFFFL
        multiply((x ^ y) & 0x8000000000000000L, x & significandMask, y & significandMask,
          ((x >>> 53).toInt & 0x3FF) + ((y >>> 53).toInt & 0x3FF) - 398)
      }

    /**
      * Divides values, rounding the exact quotient half to even to 16 significant digits (or less for subnormal
      * values). The result is canonized, overflows to infinity, and underflows to zero. Never throws exceptions.
      *
      * @param y the value to divide by
      * @return the quotient, infinity if a non-zero value is divided by zero, or NaN if any argument is NaN or both of
      *         them are zeros or infinities
      */
    def /(y: Decimal64): Decimal64 = {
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

    /**
      * Returns the remainder of the division truncated to an integer, as `%` for `Double` and `BigDecimal.remainder` do. Is
      * always exact, the result is canonized and has the sign of this value.
      *
      * @param y the value to divide by
      * @return the remainder, this value if `y` is infinite, or NaN if any argument is NaN, this value is infinite, or `y` is
      *         zero
      */
    def %(y: Decimal64): Decimal64 = {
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

    /**
      * Multiplies by `y` and adds `z`, rounding the exact result only once: half to even to 16 significant digits (or less
      * for subnormal values). The result is canonized, overflows to infinity, and underflows to zero.
      *
      * @param y the value to multiply by
      * @param z the value to add to the product
      * @return `x * y + z`, or NaN if any argument is NaN, zero is multiplied by infinity, or an infinite product is added to
      *         the infinity with a different sign
      */
    def fma(y: Decimal64, z: Decimal64): Decimal64 =
      if (((x << 1 & x | y << 1 & y | z << 1 & z) & 0x4000000000000000L) != 0L) fmaLarge(x, y, z) // see comments in `*`
      else {
        val significandMask = 0x1FFFFFFFFFFFFFL
        fmaFinite((x ^ y) & 0x8000000000000000L, x & significandMask, y & significandMask, z & significandMask, z,
          ((x >>> 53).toInt & 0x3FF) + ((y >>> 53).toInt & 0x3FF) - 398, (z >>> 53).toInt & 0x3FF)
      }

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
      val sign = x & 0x8000000000000000L
      val minExponent = 398 - Math.max(Math.min(scale, 398), -999)
      if (e >= minExponent) pack(sign, m, e)
      else roundSignificand(sign, m, minExponent - e, minExponent, roundingMode)
    }

    // Comparison operations use the sign of the difference of values that are aligned and converted to doubles, so they need
    // only one load from a small lookup table

    /**
      * Compares numeric values, so zeros and values that differ by trailing zeros only are equal. NaNs are equal to
      * each other and greater than any other value, as for `java.lang.Double.compare`.
      *
      * @param y the value to compare with
      * @return a negative number, zero, or a positive number if this value is less than, equal to, or greater than `y`
      */
    def compareTo(y: Decimal64): Int = {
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
    def <(y: Decimal64): Boolean = difference(x, y) < 0.0

    /**
      * Checks if this value is numerically less than or equal to `y`.
      *
      * @param y the value to compare with
      * @return the result of the check, always `false` if any argument is NaN
      */
    def <=(y: Decimal64): Boolean = difference(x, y) <= 0.0

    /**
      * Checks if this value is numerically greater than `y`.
      *
      * @param y the value to compare with
      * @return the result of the check, always `false` if any argument is NaN
      */
    def >(y: Decimal64): Boolean = difference(x, y) > 0.0

    /**
      * Checks if this value is numerically greater than or equal to `y`.
      *
      * @param y the value to compare with
      * @return the result of the check, always `false` if any argument is NaN
      */
    def >=(y: Decimal64): Boolean = difference(x, y) >= 0.0

    /**
      * Checks if values are numerically equal, unlike `==` that compares bits. Zeros and values that differ by trailing
      * zeros only are equal.
      *
      * @param y the value to compare with
      * @return the result of the check, always `false` if any argument is NaN
      */
    def ===(y: Decimal64): Boolean = difference(x, y) == 0.0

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
    def min(y: Decimal64): Decimal64 = select(x, y, 0L)

    /**
      * Returns the numerically greatest of two values.
      *
      * @param y the value to compare with
      * @return the canonized greatest value, or NaN if any argument is NaN
      */
    def max(y: Decimal64): Decimal64 = select(x, y, -1L)

    /**
      * Limits this value by the provided range.
      *
      * @param min the least value of the range
      * @param max the greatest value of the range
      * @return the canonized nearest value of the range, or NaN if any argument is NaN
      * @throws java.lang.IllegalArgumentException if `min` is greater than `max` and this value is not NaN
      */
    def clamp(min: Decimal64, max: Decimal64): Decimal64 = {
      val significandMask = 0x1FFFFFFFFFFFFFL
      val largeMask = 0x6000000000000000L
      var m = x & significandMask
      var offset = 53
      if ((x & largeMask) == largeMask) {
        m = largeSignificand(x)
        offset = 51
      }
      var m1 = min & significandMask
      var offset1 = 53
      if ((min & largeMask) == largeMask) {
        m1 = largeSignificand(min)
        offset1 = 51
      }
      var m2 = max & significandMask
      var offset2 = 53
      if ((max & largeMask) == largeMask) {
        m2 = largeSignificand(max)
        offset2 = 51
      }
      val exponentMask = 0x3FFL
      val e = x >>> offset & exponentMask
      val e1 = min >>> offset1 & exponentMask
      val e2 = max >>> offset2 & exponentMask
      if (Math.max(Math.max(e1.toInt, e2.toInt), e.toInt) > 767) clampNonFinite(x, min, max)
      else { // has no branches for selection of the result because they are hard to predict
        val s = x >> 63
        val s1 = min >> 63
        val s2 = max >> 63
        m = (m ^ s) - s
        m1 = s1 - (m1 ^ s1) // is negated
        m2 = (m2 ^ s2) - s2
        val maxError = 8.0
        if (alignedSum(m2, m1, e2 - e1, maxError) < 0.0) illegalRangeError()
        val z = (x ^ min) & lessMask(alignedSum(m, m1, e - e1, maxError)) ^ x
        Decimal64.canonize((z ^ max) & lessMask(alignedSum(m2, -m, e2 - e, maxError)) ^ z)
      }
    }

    /**
      * Checks if this value is NaN.
      *
      * @return the result of the check
      */
    def isNaN: Boolean = {
      val nan = 0x7C00000000000000L
      (x & nan) == nan
    }

    /**
      * Checks if this value is zero with any sign and scale.
      *
      * @return the result of the check
      */
    def isZero: Boolean = {
      val largeMask = 0x6000000000000000L
      if ((x & largeMask) == largeMask) {
        val infinity = 0x7800000000000000L
        (x & infinity) != infinity && largeSignificand(x) == 0L
      } else (x & 0x1FFFFFFFFFFFFFL) == 0L
    }

    /**
      * Returns the sign of this value.
      *
      * @return -1, 0, or 1 if this value is less than, equal to, or greater than zero, or 0 for NaN
      */
    def signum: Int = {
      val largeMask = 0x6000000000000000L
      if ((x & largeMask) == largeMask) largeSignum(x)
      else {
        var s = 0
        if ((x & 0x1FFFFFFFFFFFFFL) != 0L) s = (x >> 63).toInt | 1
        s
      }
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
    def toInt: Int = Math.max(Math.min(Decimal64.toLong(x), 2147483647L), -2147483648L).toInt

    /**
      * Converts to `Long`, discarding the fractional part, as `Double.toLong` does.
      *
      * @return the integer part, `Long.MinValue` or `Long.MaxValue` in case of overflow or infinity, or 0 for NaN
      */
    def toLong: Long = {
      val digits = 398 - ((x >>> 53).toInt & 0x3FF)
      if (Integer.compareUnsigned(digits, 17) > 0) truncateToLong(x)
      else {
        val sign = x >> 63
        var m = x & 0x1FFFFFFFFFFFFFL
        // The reciprocal is rounded up, that adds less than 0.25 to the product before the shift by 10 bits at least, so gives
        // the exact quotient
        if (digits != 0) m = Math.multiplyHigh(m << 8, reciprocalOf10(digits) + 1L) >>> ((digits * 217706 >>> 16) + 7)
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
      val digits = 398 - ((x >>> 53).toInt & 0x3FF)
      val sign = x >> 63
      var m = x & 0x1FFFFFFFFFFFFFL
      if (Integer.compareUnsigned(digits, 16) > 0) {
        if (digits < -18 || digits > 0) return toAnyLongExact(x)
        m = scaleUpExact(m, -digits)
      } else if (digits != 0) { // see comments in `roundSignificand`
        val s = (digits * 217706 >>> 16) + 8
        val p = Math.multiplyHigh(m << 9, reciprocalOf10(digits) + 1L)
        if (((1L << s) - 1L & p) > 1L) roundingError()
        m = p >>> s
      }
      (m ^ sign) - sign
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
      if ((x & largeMask) == largeMask) {
        m = largeSignificand(x)
        offset = 51
      }
      val e = (x >>> offset).toInt & 0x3FF // is greater than 767 for non-finite values
      if (Integer.compareUnsigned(e - 334, 128) >= 0) toAnyDouble(x)
      else {
        val i = (e - 334) << 1
        val d = m.toDouble
        val pow10 = preciseDoublePow10s(i)
        val p = d * pow10
        // The exact product is a sum of `p` and `r` with the relative error that is less than 2^-100
        val r = Math.fma(d, pow10, -p) + (preciseDoublePow10s(i + 1) * d + (m - d.toLong).toDouble * pow10)
        val z = r * 1.0000000000009095 + p
        if (r * 0.9999999999990905 + p == z) {
          java.lang.Double.longBitsToDouble(java.lang.Double.doubleToRawLongBits(z) | x & 0x8000000000000000L)
        } else toAnyDouble(x) // is too close to a tie
      }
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
      BigDecimal.valueOf((x >> 63 ^ m) + (x >>> 63), 398 - ((x >>> offset).toInt & 0x3FF))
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
      toPlain((x >>> 63).toInt, m, scale)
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
      toScientific((x >>> 63).toInt, m, scale)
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
      (x >> 63 ^ m) + (x >>> 63)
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
      q = java.lang.Long.rotateRight(m * inverseOf5, 1)
      if (java.lang.Long.compareUnsigned(q, maxQuotient) <= 0) {
        m = q
        e += 1
        q = java.lang.Long.rotateRight(m * inverseOf5, 1)
        if (java.lang.Long.compareUnsigned(q, maxQuotient) <= 0) return removeMoreTrailingZeros(x & signMask, q, e + 1)
      }
      e.toLong << 53 | x & signMask | m // `m` is less than 10^15 after removing of trailing zeros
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
      if (zeros > 0L && (zeros > 15L || powerOf10(16 - zeros.toInt) <= m)) { // has more than 16 digits after adding of zeros
        if (roundingMode eq RoundingMode.UNNECESSARY) overflowOrUnderflowError()
        x & 0x8000000000000000L | 0x7800000000000000L
      } else fromLargeLong(powerOf10(Math.max(zeros, 0L).toInt) * Decimal64.unscaledValue(z), 767L + Math.min(zeros, 0L), roundingMode)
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
    val pow10 = powerOf10(d)
    val q = divideByPow10(m, d)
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
      if (digits > 2) m = dropThreeDigits(sign, m, roundingMode)
      else { // the product has the quotient in high bits and its fraction in 8 low ones, see comments in `roundSignificand`
        val p = Math.multiplyHigh(m << 9 - digits * 3, reciprocalOf10(digits) + 1L)
        var increment = 128L
        if (roundingMode eq RoundingMode.HALF_EVEN) increment += ((p >>> 8 & 1L) << 1) - 2L
        else if (roundingMode ne RoundingMode.HALF_UP) increment = roundingIncrement(sign, p, 128L, roundingMode)
        m = p + increment >>> 8
      }
      e += digits
      if (m > maxSignificand) { // rounded up to 10^16
        m = 1000000000000000L
        e += 1L
      }
    }
    if (m < 0x20000000000000L) e << 53 | m | sign
    else e << 51 | m & 0x7FFFFFFFFFFFFL | sign | 0x6000000000000000L
  }

  // Rounds off 3 digits of numbers up to 2^63
  private def dropThreeDigits(sign: Long, m: Long, roundingMode: RoundingMode): Long = {
    val q = Math.multiplyHigh(m >>> 3, 4722366482869645214L) >>> 5 // divide an unsigned long by 1000
    val r = m - q * 1000L
    var threshold = 500L + (~q & 1L) // the minimal remainder to round away from zero
    if (roundingMode ne RoundingMode.HALF_EVEN) threshold = roundingThreshold(sign, r, 500L, roundingMode)
    (threshold - r - 1L >>> 63) + q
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
  private def dropUpTo16Digits(m: Long, digits: Int): Long =
    Math.multiplyHigh(m >>> 1, reciprocalOf10(digits) + 1L) >>> ((digits * 217706 >>> 16) - 2)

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
    val e = 398 - x.scale // using of a value for `x.scale` here is slower with HotSpot JVMs
    if (x.precision <= 16 && Integer.compareUnsigned(e, 767) <= 0) { // can be stored as is
      val u = x.scaleByPowerOfTen(x.scale).longValue // avoids allocation of `BigInteger` on JVM by `x.unscaledValue`
      val m = Math.abs(u)
      val sign = u & 0x8000000000000000L
      if (m < 0x20000000000000L) e.toLong << 53 | m | sign
      else e.toLong << 51 | m & 0x7FFFFFFFFFFFFL | sign | 0x6000000000000000L
    } else round(x, roundingMode)
  }

  // Rounds off up to 64 digits when exponents are far enough from their limits, so overflow and underflow are not possible
  @noinline
  private def round(x: BigDecimal, roundingMode: RoundingMode): Decimal64 = {
    val digits = x.precision - 16
    val scale = x.scale
    var e = 398 - scale
    if (digits <= 0 || digits > 64 || Integer.compareUnsigned(e, 700) > 0) roundExtreme(x, roundingMode)
    else if (digits < 3) fromLargeLong(x.scaleByPowerOfTen(scale).longValue, e, roundingMode)
    else {
      var m =
        if (digits > 18) roundBig(x, digits, roundingMode)
        else round(x.unscaledValue, digits, roundingMode)
      e += digits
      if (m > 9999999999999999L) { // rounded up to 10^16
        m = 1000000000000000L
        e += 1
      }
      val sign = x.signum & 0x8000000000000000L
      if (m < 0x20000000000000L) e.toLong << 53 | m | sign
      else e.toLong << 51 | m & 0x7FFFFFFFFFFFFL | sign | 0x6000000000000000L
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
        else if (precision > 18) round(x.unscaledValue, digits, roundingMode)
        else {
          val m = Math.abs(x.scaleByPowerOfTen(scale).longValue)
          if (digits <= 0) powerOf10(-digits) * m
          else roundDigits(m, digits, roundingMode)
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
    if (roundingMode eq RoundingMode.UNNECESSARY) { // multiples of 10^n are multiples of 2^n too
      if (x.unscaledValue.getLowestSetBit < digits) roundingError()
    } else if (digits < 1024) {
      val u = x.unscaledValue
      val bits = u.bitLength
      var m = u.shiftRight(bits - 63).longValue // is rounded down
      m ^= m >> 63 // the absolute value rounded down, or less by 1 for exact negative ones, without allocation by `u.abs`
      // The reciprocal is a product of reciprocals for up to 31 digits and for the rest of them that is a multiple of 32
      val r1 = reciprocalOf10(digits)
      val r2 = bigReciprocals(digits >> 5)
      val r = Math.multiplyHigh(r1, r2)
      val n = java.lang.Long.numberOfLeadingZeros(r) - 1
      // The quotient multiplied by 2^s and rounded down, the error is less than 3.5
      val q = Math.multiplyHigh(m, r << n | r1 * r2 >>> -n)
      val s = (digits * 1741647 >>> 19) + 62 - bits // from 7 to 65
      if (s < 63) {
        val half = 1L << s - 1
        if (java.lang.Long.compareUnsigned(half - ((half << 1) - 1L & q), 3L) > 0) return q + half >>> s
      }
    }
    val scale = x.scale - digits
    val rounded = x.setScale(scale, RoundingMode.HALF_EVEN)
    if ((roundingMode eq RoundingMode.UNNECESSARY) && rounded.compareTo(x) != 0) roundingError()
    Math.abs(rounded.scaleByPowerOfTen(scale).longValue)
  }

  // Avoids slow division of `BigInteger` values
  @noinline
  private def round(x: BigInteger, digits: Int, roundingMode: RoundingMode): Long = {
    val pow10 = powerOf10(digits)
    // The error of the estimated quotient is less than 4, so after subtraction of 3 it isn't greater than the exact one
    val q = (Math.abs(x.doubleValue) / pow10.toDouble).toLong - 3L
    var m = x.longValue
    if (x.signum < 0) m = -m
    val r = m - q * pow10 // less than 7 * 10^18, exact in spite of overflows
    val dq = r / pow10 // up to 6, CPUs divide faster when quotients are small
    roundHalfEven(q + dq, r - dq * pow10, pow10, roundingMode)
  }

  // Rounds off from 1 to 18 digits
  @noinline
  private def roundDigits(m: Long, digits: Int, roundingMode: RoundingMode): Long = {
    val pow10 = powerOf10(digits)
    val q = divideByPow10(m, digits)
    roundHalfEven(q, m - q * pow10, pow10, roundingMode)
  }

  private def roundHalfEven(q: Long, r: Long, pow10: Long, roundingMode: RoundingMode): Long = {
    var m = q
    if (r != 0L) {
      if (roundingMode eq RoundingMode.UNNECESSARY) roundingError()
      if ((r << 1) + (m & 1L) > pow10) m += 1L
    }
    m
  }

  // The following methods require numbers from 0 to 31, masks remove checking of bounds in the machine code
  private inline def powerOf10(inline i: Int): Long = pow10s(i & 31)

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
    var offset1 = 53
    if ((x & largeMask) == largeMask) {
      if ((x & infinity) == infinity) return nonFiniteDifference(x, y)
      m1 = largeSignificand(x)
      offset1 = 51
      maxError = 8.0
    }
    var m2 = y & significandMask
    var offset2 = 53
    if ((y & largeMask) == largeMask) {
      if ((y & infinity) == infinity) return nonFiniteDifference(x, y)
      m2 = largeSignificand(y)
      offset2 = 51
      maxError = 8.0
    }
    val s1 = x >> 63
    val s2 = y >> 63
    val exponentMask = 0x3FFL
    val de = (x >>> offset1 & exponentMask) - (y >>> offset2 & exponentMask)
    alignedSum((m1 ^ s1) - s1, s2 - (m2 ^ s2), de, maxError)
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
    else pack(sign, ((r << 1) + pow10 - (q & 1L) >> 63) + q, ed)
  }

  private def divide(sign: Long, m1: Long, m2: Long, exponent: Int): Long = {
    val inv = 1.0 / m2.toDouble // the only division
    val ratio = m1.toDouble * inv
    // Is decreased by 6 units in the last place, so in spite of the error of the ratio it is scaled to 10^15 at least, but
    // can slightly exceed 10^16
    val bits = java.lang.Double.doubleToRawLongBits(ratio) - 6L
    val k = (powersForDoubles((bits >>> 52).toInt - 895) - bits >> 53).toInt // from 0 to 32
    // The error of the estimated quotient is less than 8, so after subtraction of 8 it isn't greater than the exact one
    val q0 = (preciseDoublePow10s((k << 1) + 128) * ratio).toLong - 8L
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

  // Remainders are exact because they are less than the divisor and not greater than the dividend by the absolute value
  private def remainder(sign: Long, m1: Long, m2: Long, e1: Int, e2: Int): Long = {
    val de = e1 - e2
    if (de > 18) remainderFar(sign, m1, m2, de, e2)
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
      if (pow10.toDouble * m1.toDouble * inv > 9.0E18) remainderFar(sign, m1, d, k, e)
      else {
        val r = multiplyModulo(m1, pow10, d, inv)
        pack(sign, (r >> 63 & d) + r, e)
      }
    }
  }

  // Supports any difference of exponents, reduces it by 15 per iteration, or uses exponentiation by squaring for great ones
  @noinline
  private def remainderFar(sign: Long, m: Long, d: Long, de: Int, e: Int): Long = {
    val inv = 1.0 / d.toDouble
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
    pack(sign, (r >> 63 & d) + r, e)
  }

  // Returns the remainder of `x * y / d` that is rounded to nearest, so can be negative, but its absolute value is less than `d`.
  // Requires absolute values that are not greater than 2 * 10^16 for `d`, 10^34 for the product, and 9 * 10^18 for the quotient
  @inline
  private def multiplyModulo(x: Long, y: Long, d: Long, inv: Double): Long = {
    // The relative error of the estimated quotient is less than 2^-50.6, so the remainder is less than 2^63 and is exact in
    // spite of overflows, while its quotient is less than 2^13
    val r = x * y - (y.toDouble * x.toDouble * inv).toLong * d
    r - ((r.toDouble * inv + 8192.5).toLong - 8192L) * d
  }

  // Returns the least value, or the greatest one if `inversion` is -1. Has no branches because results of comparison are hard to
  // predict
  private def select(x: Long, y: Long, inversion: Long): Long = {
    val d = difference(x, y)
    if (d != d) 0x7C00000000000000L
    else Decimal64.canonize((x ^ y) & (lessMask(d) ^ inversion) ^ y)
  }

  // Returns -1 if the provided difference is negative, or 0 otherwise. Doesn't support NaNs
  private def lessMask(d: Double): Long = java.lang.Double.doubleToRawLongBits(d) >> 63

  // Requires at least one non-finite argument
  @noinline
  private def clampNonFinite(x: Long, min: Long, max: Long): Decimal64 = {
    val nan = 0x7C00000000000000L
    var z = nan
    if ((x & nan) != nan && (min & nan) != nan && (max & nan) != nan) {
      if (difference(min, max) > 0.0) illegalRangeError()
      z = Decimal64.min(Decimal64.max(x)(min))(max)
    }
    z
  }

  // Supports non-canonical encodings and non-finite values
  @noinline
  private def largeSignum(x: Long): Int = {
    val nan = 0x7C00000000000000L
    val bits = x & nan
    var s = 0
    if (bits == 0x7800000000000000L || bits != nan && largeSignificand(x) != 0L) s = (x >> 63).toInt | 1
    s
  }

  // Requires a non-negative number and up to 18 digits to add
  private def scaleUpExact(m: Long, digits: Int): Long = {
    val pow10 = powerOf10(digits)
    val p = pow10 * m
    if ((Math.multiplyHigh(pow10, m) | p >>> 63) != 0L) overflowOrUnderflowError()
    p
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
        if (powerOf10(digits) * q != m) roundingError()
        m = q
      } else {
        if (digits < -18) overflowOrUnderflowError()
        m = scaleUpExact(m, -digits)
      }
    }
    if (x < 0L) m = -m
    m
  }

  // A fast path for up to 18 characters of the significand after the sign, so its digits cannot overflow
  private def parse(s: String, roundingMode: RoundingMode): Decimal64 = {
    val len = s.length
    if (len == 0) numberFormatError()
    var ch: Int = s.charAt(0)
    var sign = 0L
    var pos = 0
    if (ch == '-') sign = 0x8000000000000000L
    if (ch == '-' || ch == '+') pos = 1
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
    if (pos == to && len > to && s.charAt(pos) < ':') parseLong(s, pos, scale, m, sign, roundingMode) // can have more digits or the point
    else if (count == 0) parseNonFinite(s, from, sign)
    else {
      if (pos < len) scale = Math.max(Math.min(scale - parseExponent(s, pos), 2147483647L), -2147483648L).toInt
      val z: Long = Decimal64.fromUnscaled(m, scale, roundingMode)
      z | sign
    }
  }

  // Continues parsing of the significand, keeps up to 18 significant digits. The last of them is made odd if any of dropped
  // digits isn't 0, that doesn't affect rounding because 2 digits are rounded off at least
  @noinline
  private def parseLong(s: String, from: Int, fractionalDigits: Int, significand: Long, sign: Long, roundingMode: RoundingMode): Decimal64 = {
    val len = s.length
    var pos = from
    var dot = -1 // the position after the point
    if (fractionalDigits > 0 || s.charAt(pos - 1) == '.') dot = pos - fractionalDigits
    var m = significand
    var ch = 0
    var dropped = 0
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
    val z: Long = Decimal64.fromUnscaled(m | sticky, Math.max(Math.min(scale, 2147483647L), -2147483648L).toInt, roundingMode)
    z | sign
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

  // Requires infinity or NaN, that differ by one bit
  @noinline
  private def nonFiniteToString(x: Long): String =
    if ((x & 0x400000000000000L) != 0L) "NaN"
    else if (x < 0L) "-Infinity"
    else "Infinity"

  private val buffers: ThreadLocal[Array[Byte]] = new ThreadLocal[Array[Byte]] {
    // up to 401 characters of `toPlainString` results, and the rest for writing by 8-byte words
    override def initialValue: Array[Byte] = new Array[Byte](424)
  }

  private def toPlain(isNeg: Int, m: Long, scale: Int): String = {
    val pos = (-m >>> 63).toInt & isNeg // zeros have no sign
    val buf = buffers.get
    buf(0) = '-' // is overwritten by the first digit for non-negative numbers
    var q0 = m.toInt
    var w2 = 0L // the last 8 digits if there are more than 8 digits
    var len = 8
    if (m >= 100000000L) { // split to the high part (up to 8 digits) and the last 8 digits
      val q = Math.multiplyHigh(m, 6189700196426901375L) >>> 25 // divide a positive long by 100000000
      q0 = q.toInt
      w2 = to8Digits(m - q * 100000000L)
      len = 16
    }
    val w = toDigits(q0)
    len -= java.lang.Long.numberOfLeadingZeros(w) >> 3
    // d1 is the first digit, w1 and w2 hold the rest digits (up to 15), only the lowest 6 bits of shift distances are used
    val d1 = w.toInt & 0xFF
    val w1 = w >>> 8 | w2 << (len - 1 << 3)
    w2 = w2 >>> 8 >>> -(len << 3)
    val exp = len - 1 - scale
    if (scale < 0 || exp < -6) toPaddedPlain(pos, d1, w1, w2, len, scale, buf)
    else {
      var to = pos + len
      if (scale == 0) {
        buf(pos) = d1.toByte
        ByteArrayAccess.setLong(buf, pos + 1, w1)
        ByteArrayAccess.setLong(buf, pos + 9, w2)
      } else if (exp < 0) {
        ByteArrayAccess.setLong(buf, pos, 0x3030303030302E30L)
        val from = pos + 1 - exp
        buf(from) = d1.toByte
        ByteArrayAccess.setLong(buf, from + 1, w1)
        ByteArrayAccess.setLong(buf, from + 9, w2)
        to = from + len
      } else {
        val s = exp << 3
        val mask = -1L << s
        buf(pos) = d1.toByte
        if (exp < 8) {
          ByteArrayAccess.setLong(buf, pos + 1, (w1 & mask) << 8 | w1 & ~mask | 0x2EL << s)
          buf(pos + 9) = (w1 >>> 56).toByte
          ByteArrayAccess.setLong(buf, pos + 10, w2)
        } else { // only the lowest 6 bits of `s` are used for shifts
          ByteArrayAccess.setLong(buf, pos + 1, w1)
          ByteArrayAccess.setLong(buf, pos + 9, (w2 & mask) << 8 | w2 & ~mask | 0x2EL << s)
        }
        to += 1
      }
      new String(buf, 0, 0, to) // the fastest way for ASCII characters
    }
  }

  // Supports numbers with zeros after the significand or with more than 5 zeros between it and the decimal point
  @noinline
  private def toPaddedPlain(pos: Int, d1: Int, w1: Long, w2: Long, len: Int, scale: Int, buf: Array[Byte]): String = {
    val zeros = 0x3030303030303030L
    var from = pos
    if (scale > 0) from += scale + 2 - len
    var to = pos
    while (to < from) { // can write up to 7 extra bytes that are overwritten later or skipped
      ByteArrayAccess.setLong(buf, to, zeros)
      to += 8
    }
    if (scale > 0) buf(pos + 1) = '.'
    buf(from) = d1.toByte
    ByteArrayAccess.setLong(buf, from + 1, w1)
    ByteArrayAccess.setLong(buf, from + 9, w2)
    to = from + len
    if (scale < 0 && d1 != '0') { // only zeros start from '0'
      val end = to - scale
      while (to < end) {
        ByteArrayAccess.setLong(buf, to, zeros)
        to += 8
      }
      to = end
    }
    new String(buf, 0, 0, to)
  }

  private def toScientific(isNeg: Int, m: Long, scale: Int): String = {
    val pos = (-m >>> 63).toInt & isNeg // zeros have no sign
    val buf = buffers.get
    buf(0) = '-' // is overwritten by the first digit for non-negative numbers
    var q0 = m.toInt
    var w2 = 0L // the last 8 digits if there are more than 8 digits
    var len = 8
    if (m >= 100000000L) { // split to the high part (up to 8 digits) and the last 8 digits
      val q = Math.multiplyHigh(m, 6189700196426901375L) >>> 25 // divide a positive long by 100000000
      q0 = q.toInt
      w2 = to8Digits(m - q * 100000000L)
      len = 16
    }
    val hi = toDigits(q0)
    len -= java.lang.Long.numberOfLeadingZeros(hi) >> 3
    // d1 is the first digit, w1 and w2 hold the rest digits (up to 15), only the lowest 6 bits of shift distances are used
    val d1 = hi.toInt & 0xFF
    val w1 = hi >>> 8 | w2 << (len - 1 << 3)
    w2 = w2 >>> 8 >>> -(len << 3)
    val exp = len - 1 - scale
    val signMask = exp >> 31
    val absExp = (exp ^ signMask) - signMask
    var w = 0x2B45L - (signMask << 9) // "E+" or "E-"
    val end = pos + len
    var to = end + 5
    if (absExp < 10) {
      w |= absExp + '0' << 16
      to = end + 4
    } else if (absExp < 100) w |= digitPairs(absExp) << 16
    else {
      val q = absExp * 41 >>> 12 // divide a small positive int by 100
      w |= digitPairs(absExp - q * 100).toLong << 24 | q + '0' << 16
      to = end + 6
    }
    // combine digits with the exponent to have non-overlapping writes for faster subsequent copying of the result
    val lo = w1 << 16 | d1 | 0x2E00L
    val s = len + 1 << 3 // only the lowest 6 bits are used for shifts
    if (len == 1) {
      ByteArrayAccess.setLong(buf, pos, w << 8 | d1)
      to -= 1
    } else if (len < 7) {
      ByteArrayAccess.setLong(buf, pos, w << s | lo)
      ByteArrayAccess.setLong(buf, pos + 8, w >>> -s)
    } else {
      ByteArrayAccess.setLong(buf, pos, lo)
      ByteArrayAccess.setLong(buf, pos + 8, w2 << 16 | w1 >>> 48)
      if (len > 14) ByteArrayAccess.setLong(buf, pos + 16, w << s | w2 >>> 48)
      else ByteArrayAccess.setLong(buf, end + 1, w)
    }
    new String(buf, 0, 0, to) // the fastest way for ASCII characters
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
  private def to8Digits(x: Long): Long = {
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

  // Branchless decoding of significands, returns 0 for non-canonical encodings of them
  private def decodeSignificand(x: Long, large: Long): Long = {
    val m = (large & 0x18000000000000L ^ 0x1FFFFFFFFFFFFFL) & x | large & 0x20000000000000L
    m - 10000000000000000L >> 63 & m
  }

  // Requires decoded arguments: `m3` and `e3` are the significand and the exponent of `z`. Repeated expressions aren't extracted
  // because that was 4-5% slower for 8-digit values
  private def fmaFinite(sign: Long, m1: Long, m2: Long, m3: Long, z: Long, e: Int, e3: Int): Long = {
    val s1 = java.lang.Long.numberOfLeadingZeros(m1) - 1
    val s2 = java.lang.Long.numberOfLeadingZeros(m2) - 1
    val s = s1 + s2 // the product is less than 2^(126 - s) and is not less than 2^(124 - s) if isn't zero
    val de = e - e3
    if (s >= 73 && e >= 0) addFinite(sign, z, m1 * m2, m3, e, e3) // the product is exact and less than 2^53
    else if (m3 == 0L) multiply(sign, m1, m2, e)
    else if (de > 16 && s <= 70 && e >= 0) { // the third argument is less than 0.1 of the last digit of the product
      roundProductWithTail(sign, m1 << s1, m2 << s2, s, m1 * m2, (z ^ sign) >>> 63, e)
    } else if (m1 == 0L || m2 == 0L) pack(z & 0x8000000000000000L, m3, e3)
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
    pack(sign, ((pow10 >>> 1) - neg + r >> 63) + q, e + d)
  }

  // Adds the third argument that has the exponent less by `de` than the product has, `neg` is -1 for different signs of them.
  // Arguments of the product are scaled to be less than 2^54, then the rest of digits of the third argument is rounded down
  private def fmaLow(sign: Long, m1: Long, m2: Long, m3: Long, neg: Long, de: Int, e: Int): Long = {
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
    roundWide(sign, Math.multiplyHigh(x, y) + (t >> 63) + carry, lo, sticky, e + n)
  }

  // Adds the third argument that has the exponent greater by `de` than the product has, `neg` is -1 for different signs of them
  private def fmaHigh(sign: Long, m1: Long, m2: Long, m3: Long, neg: Long, de: Int, e: Int): Long = {
    // Scales the third argument to be less than 2^56, that is 3.6 * 10^15 at least if exponents are still different
    val k = Math.min((java.lang.Long.numberOfLeadingZeros(m3) - 8) * 1233 >>> 12, de)
    val z = powerOf10(k) * m3
    val n = de - k
    if (n > 33) pack(neg & 0x8000000000000000L ^ sign, m3, e + de) // the product is less than 0.01 of the last of 16 digits
    else if (n > 16) fmaFar(neg & 0x8000000000000000L ^ sign, m1, m2, z, neg, n, e)
    else {
      // Subtraction is replaced by `~(~p + t)`
      val pow10 = powerOf10(n)
      val p = m1 * m2 ^ neg
      val t = pow10 * z
      val lo = p + t
      val carry = (p & t | (p | t) & ~lo) >>> 63
      roundWide(sign, (Math.multiplyHigh(m1, m2) ^ neg) + Math.multiplyHigh(pow10, z) + carry ^ neg, lo ^ neg, 0L, e)
    }
  }

  // Adds the product to the third argument that is 3.6 * 10^15 at least and has the exponent greater by `de`, which is greater
  // than 16
  @noinline
  private def fmaFar(sign: Long, m1: Long, m2: Long, z: Long, neg: Long, de: Int, e: Int): Long = {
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
    roundWide(sign, 0L, powerOf10(k) * z + ((t ^ neg) - neg - (sticky & neg)), sticky, e + 16 + n)
  }

  // Rounds a sum that is less than 2^110 by the absolute value, `sticky` is 1 if the exact one is greater by a part of the last
  // digit (for positive sums that are not less than 10^16 only). See comments in `roundProduct`
  private def roundWide(signOfSum: Long, high: Long, low: Long, sticky: Long, e: Int): Long = {
    val neg = high >> 63
    val lo = (low ^ neg) - neg
    val hi = (high ^ neg) + ((neg & ~(lo | -lo)) >>> 63)
    val sign = neg & 0x8000000000000000L ^ signOfSum
    if (hi == 0L && java.lang.Long.compareUnsigned(lo, 9999999999999999L) <= 0) pack(sign, lo, e)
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
      val r = lo - q * pow10
      val ed = e + d
      if (ed < 0) underflow(sign, (r >> 63) + q, r | sticky, ed)
      else pack(sign, ((pow10 >>> 1) - (q & ~sticky & 1L) + r >> 63) + q, ed)
    }
  }

  // Drops `n` digits of the significand, where `n` is positive. The product has the quotient in high bits and its fraction in `s`
  // low ones: the fraction is 0 or 1 for exact quotients and is greater than 127 for others, so remainders aren't needed to detect
  // ties. Quotients are rounded by adding the increment before the shift
  private def roundSignificand(sign: Long, m: Long, n: Int, e: Int, roundingMode: RoundingMode): Long =
    if (n > 16) roundToZeroOrOne(sign, m, e, roundingMode)
    else {
      val s = (n * 217706 >>> 16) + 8
      val p = Math.multiplyHigh(m << 9, reciprocalOf10(n) + 1L)
      val half = 1L << s - 1
      var increment = half
      if (roundingMode eq RoundingMode.HALF_EVEN) increment += ((p >>> s & 1L) << 1) - 2L
      else if (roundingMode ne RoundingMode.HALF_UP) increment = roundingIncrement(sign, p, half, roundingMode)
      packShort(sign, p + increment >>> s, e)
    }

  // Rounds significands that are less than 0.1 of the last digit of the result
  @noinline
  private def roundToZeroOrOne(sign: Long, m: Long, e: Int, roundingMode: RoundingMode): Long = {
    var q = 0L
    if (m != 0L) q = roundingIncrement(sign, 2L, 0x4000000000000000L, roundingMode) >>> 62
    pack(sign, q, e)
  }

  // Returns the increment for all rounding modes, except `RoundingMode.HALF_EVEN` and `RoundingMode.HALF_UP`
  private def roundingIncrement(sign: Long, p: Long, half: Long, roundingMode: RoundingMode): Long =
    if (roundingMode eq RoundingMode.HALF_DOWN) half - 2L
    else if ((roundingMode eq RoundingMode.UP) || (roundingMode eq RoundingMode.CEILING) && sign == 0L ||
      (roundingMode eq RoundingMode.FLOOR) && sign != 0L) (half << 1) - 2L
    else {
      if (roundingMode eq null) throw new NullPointerException("roundingMode")
      if ((roundingMode eq RoundingMode.UNNECESSARY) && ((half << 1) - 1L & p) > 1L) roundingError()
      0L
    }

  // The same as `pack`, but for significands that are not greater than 10^15
  private def packShort(sign: Long, m: Long, e: Int): Long =
    if (e > 750) packExtreme(sign, m, e)
    else {
      val q = java.lang.Long.rotateRight(m * -3689348814741910323L, 1) // see comments in `canonize`
      if ((q & 0xFFFC000000000000L) != 0L) e.toLong << 53 | m | sign
      else if (m == 0L) 0x31C0000000000000L
      else removeTrailingZeros(sign, q, e + 1)
    }

  // Returns the minimal remainder to round away from zero for all rounding modes except `RoundingMode.HALF_EVEN`
  private def roundingThreshold(sign: Long, r: Long, half: Long, roundingMode: RoundingMode): Long =
    if (roundingMode eq RoundingMode.HALF_UP) half
    else if (roundingMode eq RoundingMode.HALF_DOWN) half + 1L
    else if ((roundingMode eq RoundingMode.UP) || (roundingMode eq RoundingMode.CEILING) && sign == 0L ||
      (roundingMode eq RoundingMode.FLOOR) && sign != 0L) 1L
    else {
      if (roundingMode eq null) throw new NullPointerException("roundingMode")
      if ((roundingMode eq RoundingMode.UNNECESSARY) && r != 0L) roundingError()
      0x7FFFFFFFFFFFFFFFL // is greater than any remainder
    }

  // Rounds down to an integer after dropping from 1 to 17 digits, see comments in `toLong`
  private def dropDigits(m: Long, digits: Int): Long =
    Math.multiplyHigh(m << 8, reciprocalOf10(digits) + 1L) >>> ((digits * 217706 >>> 16) + 7)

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
    addFinite(x, y, m1, m2, (x >>> offset1).toInt & 0x3FF, (y >>> offset2).toInt & 0x3FF)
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
    val neg = signs >> 63 // -1 for different signs
    m2 = (m2 ^ neg) - neg
    val sign = signs & swap ^ x // only the highest bit is used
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
    val m = (Math.multiplyHigh(m2 << 9, reciprocalOf10(d)) >> ((d * 217706 >>> 16) + 8)) + powerOf10(k) * m1
    roundSum(sign, m, powerOf10(k) * powerOf10(d) * m1 + m2, d, e)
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
      val q = java.lang.Long.rotateRight(m * -3689348814741910323L, 1) // see comments in `canonize`
      if ((q & 0xFFFC000000000000L) == 0L) {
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
        if (zeros > 15 || powerOf10(16 - zeros) <= m) return sign | infinity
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
      m = Math.multiplyHigh(m << 8, reciprocalOf10(digits) + 1L) >>> ((digits * 217706 >>> 16) + 7) // see comments in `toLong`
    } else if (m != 0L && e != 398) {
      val limit = 0x7FFFFFFFFFFFFFFFL - sign // the absolute value of the minimal or maximal value
      val pow10 = powerOf10(Math.min(e - 398, 18))
      val p = m * pow10
      if (e > 416 || p < 0L || Math.multiplyHigh(m, pow10) != 0L) m = limit
      else m = p
    }
    (m ^ sign) - sign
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
    * For the high bits `i` of positive doubles from 2^-128 to 2^128: (powersForDoubles(i) - bits) >> 53 is the power of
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
    * val powersForDoubles: Array[Long] = Array.tabulate(256) { i =>
    *   val min = i + 895L << 52
    *   val (n, threshold) = Iterator.from(-39).map { n =>
    *     var bits = java.lang.Double.doubleToRawLongBits(s"1e$n".toDouble)
    *     if (pow10Error(n) > 0.0) bits += 1L
    *     (n, bits)
    *   }.find(_._2 > min).get
    *   Math.min(threshold, (1L << 52) + min) + (16L - n << 53) - 1L
    * }
    * }}}
    */
  private val powersForDoubles: Array[Long] = Array(
    4521614025879977983L, 4524772903956936932L, 4521614025879977983L, 4526117625507348479L, 4530621225134718975L,
    4530906674072554382L, 4530621225134718975L, 4535124824762089471L, 4536607535841226354L, 4535124824762089471L,
    4539628424389459967L, 4542607713145223694L, 4539628424389459967L, 4544132024016830463L, 4548635623644200959L,
    4548808829256289353L, 4548635623644200959L, 4553139223271571455L, 4554481630193524571L, 4553139223271571455L,
    4557642822898941951L, 4560446731458225970L, 4557642822898941951L, 4562146422526312447L, 4566650022153682943L,
    4566713615142971519L, 4566650022153682943L, 4571153621781053439L, 4572359012924506783L, 4571153621781053439L,
    4575657221408423935L, 4578289860244583239L, 4575657221408423935L, 4580160821035794431L, 4584577519487836185L,
    4580160821035794431L, 4584664420663164927L, 4589168020290535423L, 4590239606962797583L, 4589168020290535423L,
    4593671619917905919L, 4596137003165076243L, 4593671619917905919L, 4598175219545276415L, 4602382848511081944L,
    4598175219545276415L, 4602678819172646911L, 4607182418800017407L, 4608123337043381927L, 4607182418800017407L,
    4611686018427387903L, 4613988066138436177L, 4611686018427387903L, 4616189618054758399L, 4620193077600411365L,
    4616189618054758399L, 4620693217682128895L, 4625196817309499391L, 4626010129665268559L, 4625196817309499391L,
    4629700416936869887L, 4631842957288423971L, 4629700416936869887L, 4634204016564240383L, 4638008091910525612L,
    4634204016564240383L, 4638707616191610879L, 4643211215818981375L, 4643899913050145707L, 4643211215818981375L,
    4647714815446351871L, 4649701586892149910L, 4647714815446351871L, 4652218415073722367L, 4655827779287812540L,
    4652218415073722367L, 4656722014701092863L, 4661225614328463359L, 4661792617102005781L, 4661225614328463359L,
    4665729213955833855L, 4667563867329604507L, 4665729213955833855L, 4670232813583204351L, 4673652030207260289L,
    4670232813583204351L, 4674736413210574847L, 4679240012837945343L, 4679688173367716369L, 4679240012837945343L,
    4683743612465315839L, 4685429713034372245L, 4683743612465315839L, 4688247212092686335L, 4691480737710849466L,
    4688247212092686335L, 4692750811720056831L, 4697254411347427327L, 4697586514998515348L, 4697254411347427327L,
    4701758010974797823L, 4703299040445500473L, 4701758010974797823L, 4706261610602168319L, 4709313797347389256L,
    4706261610602168319L, 4710765210229538815L, 4715268809856909311L, 4715487576712408461L, 4715268809856909311L,
    4719772409484279807L, 4721171767960496368L, 4719772409484279807L, 4724276009111650303L, 4727151107113763628L,
    4724276009111650303L, 4728779608739020799L, 4733283208366391295L, 4733391294757448187L, 4733283208366391295L,
    4737786807993761791L, 4739047815889425530L, 4737786807993761791L, 4742290407621132287L, 4744992567397554585L,
    4742290407621132287L, 4746794007248502783L, 4751297606875873279L, 4746794007248502783L, 4751297606875873279L,
    4755801206503243775L, 4756927106410086399L, 4755801206503243775L, 4760304806130614271L, 4762838080921010175L,
    4760304806130614271L, 4764808405757984767L, 4769100899152822271L, 4764808405757984767L, 4769312005385355263L,
    4773815605012725759L, 4774809563524235263L, 4773815605012725759L, 4778319204640096255L, 4780687552686325759L,
    4778319204640096255L, 4782822804267466751L, 4786909139232096255L, 4782822804267466751L, 4787326403894837247L,
    4791830003522207743L, 4792695113014837247L, 4791830003522207743L, 4796333603149578239L, 4798540889922207743L,
    4796333603149578239L, 4800837202776948735L, 4804722211149578239L, 4800837202776948735L, 4805340802404319231L,
    4809844402031689727L, 4810583682404319231L, 4809844402031689727L, 4814348001659060223L, 4816398002031689727L,
    4814348001659060223L, 4818851601286430719L, 4822540001659060223L, 4818851601286430719L, 4823355200913801215L,
    4827858800541171711L, 4828475200913801215L, 4827858800541171711L, 4832362400168542207L, 4834258800541171711L,
    4832362400168542207L, 4836865999795912703L, 4840362400168542207L, 4836865999795912703L, 4841369599423283199L,
    4845873199050653695L, 4846369599423283199L, 4845873199050653695L, 4850376798678024191L, 4852123199050653695L,
    4850376798678024191L, 4854880398305394687L, 4858189298678024191L, 4854880398305394687L, 4859383997932765183L,
    4863887597560135679L, 4864266810432765183L, 4863887597560135679L, 4868391197187506175L, 4869991113185135679L,
    4868391197187506175L, 4872894796814876671L, 4876020591718756175L, 4872894796814876671L, 4877398396442247167L,
    4881901996069617663L, 4882166768024278417L, 4881901996069617663L, 4886405595696988159L, 4887862460547156726L,
    4886405595696988159L, 4890909195324358655L, 4893856176293911988L, 4890909195324358655L, 4895412794951729151L,
    4899916394579099647L, 4900069407824806544L, 4899916394579099647L, 4904419994206470143L, 4905737160670446388L,
    4904419994206470143L, 4908923593833840639L, 4911695951820653569L, 4908923593833840639L, 4913427193461211135L,
    4917930793088581631L, 4917974666970075777L, 4917930793088581631L, 4922434392715952127L, 4923615134974662433L,
    4922434392715952127L, 4926937992343322623L, 4929539820073553129L, 4926937992343322623L, 4931441591970693119L,
    4935819776540323876L, 4931441591970693119L, 4935945191598063615L, 4940448791225434111L, 4941496306721189398L,
    4940448791225434111L, 4944952390852804607L, 4947387685129341340L, 4944952390852804607L, 4949455990480175103L,
    4953626008232688643L, 4949455990480175103L, 4953959590107545599L, 4958463189734916095L, 4959380600969973122L,
    4958463189734916095L, 4962966789362286591L, 4965239453312950498L, 4962966789362286591L, 4967470388989657087L,
    4971437118834829595L, 4967470388989657087L, 4971973988617027583L, 4976477588244398079L, 4977267944537366961L,
    4976477588244398079L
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
