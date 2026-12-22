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

package com.github.plokhotnyuk.jsoniter_scala.benchmark

import java.math.{BigDecimal, BigInteger, RoundingMode}
import scala.reflect.ClassTag
import scala.util.control.NoStackTrace

// Bits of IEEE 754-2008 `Decimal64` in the binary integer significand format
opaque type Decimal64 = Long

object Decimal64 {
  given ClassTag[Decimal64] = ClassTag.Long

  def fromUnderlying(value: Long): Decimal64 = value

  def toUnderlying(x: Decimal64): Long = x

  // Rounds half to even to 16 significant digits, overflows to infinity and underflows to zero
  def fromBigDecimal(x: BigDecimal): Decimal64 = fromBigDecimal(x, RoundingMode.HALF_EVEN)

  // Throws an exception if rounding is required or in case of overflow or underflow
  def fromBigDecimalExact(x: BigDecimal): Decimal64 = fromBigDecimal(x, RoundingMode.UNNECESSARY)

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
    else {
      var m =
        if (digits > 18) roundBig(x, digits, roundingMode)
        else if (digits > 2) round(x.unscaledValue, pow10s(digits), roundingMode)
        else round(0L, Math.abs(x.scaleByPowerOfTen(scale).longValue), pow10s(digits), roundingMode)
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
        else if (precision > 18) round(x.unscaledValue, pow10s(digits), roundingMode)
        else {
          val m = Math.abs(x.scaleByPowerOfTen(scale).longValue)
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
      val u = x.unscaledValue.abs
      val bits = u.bitLength
      // The quotient multiplied by 2^s, the error is less than 2
      val q = Math.multiplyHigh(u.shiftRight(bits - 63).longValue, BigReciprocals.values(digits - 19))
      val s = (digits * 1741647 >>> 19) + 62 - bits // from 7 to 65
      if (s < 63) {
        val half = 1L << s - 1
        if (Math.abs(((half << 1) - 1L & q) - half) > 2L) return q + half >>> s
      }
    }
    val scale = x.scale - digits
    val rounded = x.setScale(scale, RoundingMode.HALF_EVEN)
    if ((roundingMode eq RoundingMode.UNNECESSARY) && rounded.compareTo(x) != 0) roundingError()
    Math.abs(rounded.scaleByPowerOfTen(scale).longValue)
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

  private val pow10s: Array[Long] = Array.iterate(1L, 34)(_ * 10L) // modulo 2^64 starting from 10^20

  // Powers of 10 by numbers of digits, it is faster for comparisons than `pow10s(16 - n)`, except `===` with HotSpot JVMs
  private val scalesTo16Digits: Array[Long] = Array.tabulate(17)(i => pow10s(16 - i))

  private val doublePow10s: Array[Double] = Array.tabulate(33)(i => BigInteger.TEN.pow(i).doubleValue)

  // For the high bits `i` of positive doubles from 2^-63 to 2^64: (powersFor16Digits(i) - bits) >> 53 is the power of 10 to
  // scale the double to the range from 10^15 to 10^16. Thresholds are greater than powers of 10 by 6 units in the last place,
  // so doubles with the relative error up to 2^-51 are scaled to 10^15 at least, but can slightly exceed 10^16.
  private val powersFor16Digits: Array[Long] = Array.tabulate(127) { i =>
    val min = i + 960L << 52
    val n = Iterator.from(-20).find(n => java.lang.Double.doubleToRawLongBits(s"1e$n".toDouble) + 6L > min).get
    Math.min(java.lang.Double.doubleToRawLongBits(s"1e$n".toDouble) + 6L, (1L << 52) + min) + (16L - n << 53) - 1L
  }

  // floor(2^(62 + bitLength(10^i)) / 10^i), values are in the range from 2^62 to 2^63
  // except 0 for the last one that is for rounding of any significand to zero
  private val reciprocals: Array[Long] = Array.tabulate(18) { i =>
    val pow10 = BigInteger.TEN.pow(i)
    var reciprocal = 0L
    if (i != 0 && i != 17) reciprocal = BigInteger.ONE.shiftLeft(pow10.bitLength + 62).divide(pow10).longValue
    reciprocal // the first one isn't used
  }

  // The same as `reciprocals`, but for powers of 10 from 10^19 to 10^1023. Is initialized on the first use only
  private object BigReciprocals {
    val values: Array[Long] = {
      var pow10 = BigInteger.TEN.pow(18)
      Array.fill(1005) {
        pow10 = pow10.multiply(BigInteger.TEN)
        BigInteger.ONE.shiftLeft(pow10.bitLength + 62).divide(pow10).longValue
      }
    }
  }

  // 10^i / 2, except 2^62 for the last one that is for rounding of any significand to zero
  private val halfPow10s: Array[Long] = Array.tabulate(18) { i =>
    var half = 1L << 62
    if (i != 17) half = pow10s(i) >> 1
    half
  }

  // For the number of leading zeros of `m` that is less than 2^54: (digitCounts(nlz) + m) >>> 58 is the number of digits
  private val digitCounts: Array[Long] = Array.tabulate(65) { nlz =>
    if (nlz < 10) 0L // isn't used
    else if (nlz == 64) 1L << 58 // zero has 1 digit
    else {
      val min = 1L << (63 - nlz)
      val n = pow10s.indexWhere(_ >= min)
      ((n + 1L) << 58) - pow10s(n)
    }
  }

  // For products in the range from 2^(124 - s) to 2^(126 - s), that contains one power of 10 at most, and for `hi` that is
  // the high 64 bits of the product shifted left by `s`: (extraDigitCounts(s) + (hi >>> 4)) >>> 58 is the number of digits
  // over 16. Products that are less than a power of 10 by 2^-56 of it can get an extra digit, but are rounded to it anyway.
  private val extraDigitCounts: Array[Long] = Array.tabulate(73) { s =>
    if (s < 18) 0L // isn't used
    else {
      val min = BigInteger.ONE.shiftLeft(124 - s)
      val n = Iterator.from(0).find(i => BigInteger.TEN.pow(i).compareTo(min) >= 0).get
      ((n - 15L) << 58) - BigInteger.TEN.pow(n).shiftLeft(s).shiftRight(68).min(BigInteger.ONE.shiftLeft(58)).longValue
    }
  }

  // Arithmetic operations round half to even to 16 significant digits (or less for subnormal values) without double rounding.
  // Any arguments are supported, but results are always canonized, so zeros are positive with the zero scale and NaNs have
  // no payload.
  extension (x: Decimal64) {
    def +(y: Decimal64): Decimal64 = add(x, y)

    def -(y: Decimal64): Decimal64 = add(x, y ^ 0x8000000000000000L)

    def *(y: Decimal64): Decimal64 =
      if (((x << 1 & x | y << 1 & y) & 0x4000000000000000L) != 0L) multiplyLarge(x, y) // any has 2 highest bits of the exponent set
      else {
        val significandMask = 0x1FFFFFFFFFFFFFL
        multiply((x ^ y) & 0x8000000000000000L, x & significandMask, y & significandMask,
          ((x >>> 53).toInt & 0x3FF) + ((y >>> 53).toInt & 0x3FF) - 398)
      }

    def /(y: Decimal64): Decimal64 = {
      val significandMask = 0x1FFFFFFFFFFFFFL
      val largeMask = 0x6000000000000000L
      val infinity = 0x7800000000000000L
      var m1 = x & significandMask
      var e1 = (x >>> 53).toInt & 0x3FF
      if ((x & largeMask) == largeMask) {
        if ((x & infinity) == infinity) return divideNonFinite(x, y)
        m1 = largeSignificand(x)
        e1 = (x >>> 51).toInt & 0x3FF
      }
      var m2 = y & significandMask
      var e2 = (y >>> 53).toInt & 0x3FF
      if ((y & largeMask) == largeMask) {
        if ((y & infinity) == infinity) return divideNonFinite(x, y)
        m2 = largeSignificand(y)
        e2 = (y >>> 51).toInt & 0x3FF
      }
      if (m1 == 0L || m2 == 0L) return divideZero(x, y, m1, m2)
      divide((x ^ y) & 0x8000000000000000L, m1, m2, e1 - e2 + 398)
    }

    // Comparison operations use numbers that have the same order as absolute numeric values have: the sum of the biased exponent
    // and the number of digits is in high bits (starting from the 53-rd one), and the significand scaled to 16 digits is added.
    // It can be greater than 2^53, but the order is kept because 2^53 + 10^15 is greater than 10^16.
    // The order of operands is selected by measurements: it allows fusing of the product with the addition and of the shift with
    // the addition on ARM64, other orders are up to 11% slower.

    // Compares numeric values, so zeros and values that differ by trailing zeros only are equal, NaNs are equal to each other
    // and greater than any other value as for `java.lang.Double.compare`
    def compareTo(y: Decimal64): Int = {
      val significandMask = 0x1FFFFFFFFFFFFFL
      val largeMask = 0x6000000000000000L
      val infinity = 0x7800000000000000L
      val exponentMask = 0x7FE0000000000000L
      var m1 = x & significandMask
      var e1 = x & exponentMask
      if ((x & largeMask) == largeMask) {
        if ((x & infinity) == infinity) return compareNonFinite(x, y)
        m1 = largeSignificand(x)
        e1 = x << 2 & exponentMask
      }
      var m2 = y & significandMask
      var e2 = y & exponentMask
      if ((y & largeMask) == largeMask) {
        if ((y & infinity) == infinity) return compareNonFinite(x, y)
        m2 = largeSignificand(y)
        e2 = y << 2 & exponentMask
      }
      var k1 = 0L
      if (m1 != 0L) {
        val n1 = digitCounts(java.lang.Long.numberOfLeadingZeros(m1)) + m1 >>> 58
        k1 = scalesTo16Digits(n1.toInt) * m1 + e1 + (n1 << 53) ^ x >> 63
      }
      var k2 = 0L
      if (m2 != 0L) {
        val n2 = digitCounts(java.lang.Long.numberOfLeadingZeros(m2)) + m2 >>> 58
        k2 = scalesTo16Digits(n2.toInt) * m2 + e2 + (n2 << 53) ^ y >> 63
      }
      val d = k1 - k2
      // Branchless version of `java.lang.Long.compare`, the sign of the difference is inverted in case of overflow
      (((d ^ k1) & (k1 ^ k2) ^ d) >> 63).toInt | ((d | -d) >>> 63).toInt
    }

    // The following operators are always `false` if any of arguments is NaN, except `!==` that is always `true`

    def <(y: Decimal64): Boolean = isLess(x, y, 0)

    def <=(y: Decimal64): Boolean = isLess(x, y, 1)

    def >(y: Decimal64): Boolean = isLess(y, x, 0)

    def >=(y: Decimal64): Boolean = isLess(y, x, 1)

    // The `==` and `!=` operators cannot be redefined for opaque types, they compare bits, so give the same results for canonized
    // values only, except NaNs. Use `import scala.language.strictEquality` or the `-language:strictEquality` compiler option to
    // forbid them, because there is no instance of `CanEqual` for `Decimal64` intentionally.
    def ===(y: Decimal64): Boolean = {
      val significandMask = 0x1FFFFFFFFFFFFFL
      val largeMask = 0x6000000000000000L
      val infinity = 0x7800000000000000L
      val exponentMask = 0x7FE0000000000000L
      var m1 = x & significandMask
      var e1 = x & exponentMask
      if ((x & largeMask) == largeMask) {
        if ((x & infinity) == infinity) return equalNonFinite(x, y)
        m1 = largeSignificand(x)
        e1 = x << 2 & exponentMask
      }
      var m2 = y & significandMask
      var e2 = y & exponentMask
      if ((y & largeMask) == largeMask) {
        if ((y & infinity) == infinity) return equalNonFinite(x, y)
        m2 = largeSignificand(y)
        e2 = y << 2 & exponentMask
      }
      var k1 = 0L
      if (m1 != 0L) {
        val n1 = digitCounts(java.lang.Long.numberOfLeadingZeros(m1)) + m1 >>> 58
        k1 = pow10s(16 - n1.toInt) * m1 + e1 + (n1 << 53)
      }
      var k2 = 0L
      if (m2 != 0L) {
        val n2 = digitCounts(java.lang.Long.numberOfLeadingZeros(m2)) + m2 >>> 58
        k2 = pow10s(16 - n2.toInt) * m2 + e2 + (n2 << 53)
      }
      k1 == k2 && ((x ^ y) >= 0L || k1 == 0L)
    }

    def !==(y: Decimal64): Boolean = !Decimal64.===(x)(y)

    def toBigDecimal: BigDecimal = {
      val largeMask = 0x6000000000000000L
      val infinity = 0x7800000000000000L
      var m = x & 0x1FFFFFFFFFFFFFL
      var e = (x >>> 53).toInt & 0x3FF
      if ((x & largeMask) == largeMask) {
        if ((x & infinity) == infinity) nonFiniteNumberError()
        m = largeSignificand(x)
        e = (x >>> 51).toInt & 0x3FF
      }
      BigDecimal.valueOf((x >> 63 ^ m) + (x >>> 63), 398 - e)
    }

    // Removes trailing zeros, clears payloads of NaNs and infinities, zeros become positive with the zero scale
    def canonize(): Decimal64 = {
      val largeMask = 0x6000000000000000L
      val infinity = 0x7800000000000000L
      val signMask = 0x8000000000000000L
      val inverseOf5 = -3689348814741910323L
      val maxQuotient = 1844674407370955161L
      var m = x & 0x1FFFFFFFFFFFFFL
      var e = (x >>> 53).toInt & 0x3FF
      if ((x & largeMask) == largeMask) {
        if ((x & infinity) == infinity) return canonizeNonFinite(x)
        m = largeSignificand(x)
        e = (x >>> 51).toInt & 0x3FF
      }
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

  // Operations are split to methods that don't exceed the limit of the bytecode size for inlining on JVM

  // Checks if `x < y + bias` for numbers that have the same order as arguments, so 0 is for `<` and 1 is for `<=`
  @inline
  private def isLess(x: Long, y: Long, bias: Int): Boolean = {
    val significandMask = 0x1FFFFFFFFFFFFFL
    val largeMask = 0x6000000000000000L
    val infinity = 0x7800000000000000L
    val exponentMask = 0x7FE0000000000000L
    var m1 = x & significandMask
    var e1 = x & exponentMask
    if ((x & largeMask) == largeMask) {
      if ((x & infinity) == infinity) return isLessNonFinite(x, y, bias)
      m1 = largeSignificand(x)
      e1 = x << 2 & exponentMask
    }
    var m2 = y & significandMask
    var e2 = y & exponentMask
    if ((y & largeMask) == largeMask) {
      if ((y & infinity) == infinity) return isLessNonFinite(x, y, bias)
      m2 = largeSignificand(y)
      e2 = y << 2 & exponentMask
    }
    var k1 = 0L
    if (m1 != 0L) {
      val n1 = digitCounts(java.lang.Long.numberOfLeadingZeros(m1)) + m1 >>> 58
      k1 = scalesTo16Digits(n1.toInt) * m1 + e1 + (n1 << 53) ^ x >> 63
    }
    var k2 = 0L
    if (m2 != 0L) {
      val n2 = digitCounts(java.lang.Long.numberOfLeadingZeros(m2)) + m2 >>> 58
      k2 = scalesTo16Digits(n2.toInt) * m2 + e2 + (n2 << 53) ^ y >> 63
    }
    k2 + bias > k1
  }

  // Multiplies non-finite values or values with significands that are not less than 2^53
  private def multiplyLarge(x: Long, y: Long): Long = {
    val significandMask = 0x1FFFFFFFFFFFFFL
    val largeMask = 0x6000000000000000L
    val infinity = 0x7800000000000000L
    var m1 = x & significandMask
    var e1 = (x >>> 53).toInt & 0x3FF
    if ((x & largeMask) == largeMask) {
      if ((x & infinity) == infinity) return multiplyNonFinite(x, y)
      m1 = largeSignificand(x)
      e1 = (x >>> 51).toInt & 0x3FF
    }
    var m2 = y & significandMask
    var e2 = (y >>> 53).toInt & 0x3FF
    if ((y & largeMask) == largeMask) {
      if ((y & infinity) == infinity) return multiplyNonFinite(x, y)
      m2 = largeSignificand(y)
      e2 = (y >>> 51).toInt & 0x3FF
    }
    multiply((x ^ y) & 0x8000000000000000L, m1, m2, e1 + e2 - 398)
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
    var e1 = (x >>> 53).toInt & 0x3FF
    if ((x & largeMask) == largeMask) {
      if ((x & infinity) == infinity) return addNonFinite(x, y)
      m1 = largeSignificand(x)
      e1 = (x >>> 51).toInt & 0x3FF
    }
    var m2 = y & significandMask
    var e2 = (y >>> 53).toInt & 0x3FF
    if ((y & largeMask) == largeMask) {
      if ((y & infinity) == infinity) return addNonFinite(x, y)
      m2 = largeSignificand(y)
      e2 = (y >>> 51).toInt & 0x3FF
    }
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
      val q = java.lang.Long.rotateRight(m * -3689348814741910323L, 1) // see comments in `canonize`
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

  // Removes the rest of trailing zeros, it is a separate method to not exceed the limit of the bytecode size for inlining on JVM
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

  // The same as `removeTrailingZeros`, but is faster for less than 8 trailing zeros and is used after removing 3 of them
  private def removeMoreTrailingZeros(sign: Long, significand: Long, biasedExponent: Int): Decimal64 = {
    var m = significand
    var e = biasedExponent
    val inverseOf625 = -3276141747490816367L
    val maxQuotient = 1844674407370955L
    var q = java.lang.Long.rotateRight(m * inverseOf625, 4)
    if (java.lang.Long.compareUnsigned(q, maxQuotient) <= 0) {
      m = q
      e += 4
      q = java.lang.Long.rotateRight(m * inverseOf625, 4)
      if (java.lang.Long.compareUnsigned(q, maxQuotient) <= 0) return removeUpTo7TrailingZeros(sign, q, e + 4)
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
  private def nonFiniteNumberError(): Nothing = throw new IllegalArgumentException("non-finite number") with NoStackTrace
}
