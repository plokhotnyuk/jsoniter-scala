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
import scala.scalajs.js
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

  private val pow10s: Array[Long] = Array.iterate(1L, 34)(_ * 10L) // modulo 2^64 starting from 10^20

  // Powers of 10 by numbers of digits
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
    def +(y: Decimal64): Decimal64 = fastAdd(x, y)

    def -(y: Decimal64): Decimal64 = fastAdd(x, y ^ 0x8000000000000000L)

    def *(y: Decimal64): Decimal64 = fastMultiply(x, y)

    def /(y: Decimal64): Decimal64 = fastDivide(x, y)

    // Comparison operations scale the significand of the argument with the greater exponent by the difference of exponents.
    // Results are exact because the other significand is less than 2^53, while rounded products are not less than 2^53.

    // Compares numeric values, so zeros and values that differ by trailing zeros only are equal, NaNs are equal to each other
    // and greater than any other value as for `java.lang.Double.compare`
    def compareTo(y: Decimal64): Int =
      if (isLarge(x, y)) compareAny(x, y)
      else {
        val de = biasedExponent(x) - biasedExponent(y)
        val a = signedSignificand(x) * dp(Math.min(Math.max(de, 0), 16))
        val b = signedSignificand(y) * dp(Math.min(Math.max(-de, 0), 16))
        (if (a > b) 1 else 0) - (if (a < b) 1 else 0)
      }

    // The following operators are always `false` if any of arguments is NaN, except `!==` that is always `true`

    def <(y: Decimal64): Boolean =
      if (isLarge(x, y)) isLess(x, y, 0)
      else {
        val de = biasedExponent(x) - biasedExponent(y)
        val a = signedSignificand(x) * dp(Math.min(Math.max(de, 0), 16))
        val b = signedSignificand(y) * dp(Math.min(Math.max(-de, 0), 16))
        a < b
      }

    def <=(y: Decimal64): Boolean =
      if (isLarge(x, y)) isLess(x, y, 1)
      else {
        val de = biasedExponent(x) - biasedExponent(y)
        val a = signedSignificand(x) * dp(Math.min(Math.max(de, 0), 16))
        val b = signedSignificand(y) * dp(Math.min(Math.max(-de, 0), 16))
        a <= b
      }

    def >(y: Decimal64): Boolean = Decimal64.<(y)(x)

    def >=(y: Decimal64): Boolean = Decimal64.<=(y)(x)

    // The `==` and `!=` operators cannot be redefined for opaque types, they compare bits, so give the same results for canonized
    // values only, except NaNs. Use `import scala.language.strictEquality` or the `-language:strictEquality` compiler option to
    // forbid them, because there is no instance of `CanEqual` for `Decimal64` intentionally.
    def ===(y: Decimal64): Boolean =
      if (isLarge(x, y)) equalAny(x, y)
      else {
        val de = biasedExponent(x) - biasedExponent(y)
        val a = signedSignificand(x) * dp(Math.min(Math.max(de, 0), 16))
        val b = signedSignificand(y) * dp(Math.min(Math.max(-de, 0), 16))
        a == b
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
      if (x < 0L) m = -m
      BigDecimal.valueOf(m, 398 - e)
    }

    // Removes trailing zeros, clears payloads of NaNs and infinities, zeros become positive with the zero scale
    def canonize(): Decimal64 = {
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

  // Checks if the significand is not less than 10^16
  private inline def isNonCanonical(hi: Int, lo: Int): Boolean =
    hi > 0x2386F2 || hi == 0x2386F2 && (lo ^ 0x80000000) >= (0x6FC10000 ^ 0x80000000)

  private inline def low32(x: Double): Int = (x.asInstanceOf[js.Dynamic] | 0.asInstanceOf[js.Dynamic]).asInstanceOf[Int]

  private inline def unsigned(x: Int): Double = (x.asInstanceOf[js.Dynamic] >>> 0.asInstanceOf[js.Dynamic]).asInstanceOf[Double]

  private inline def long(hi: Int, lo: Int): Long = hi.toLong << 32 | lo & 0xFFFFFFFFL

  // An exact conversion of integers from 0 to 2^63
  private inline def long(x: Double): Long = long(low32(x * 2.3283064365386963E-10), low32(x))

  // Powers of 10 and 2^32 at the end. The latter is used for conversion of high 32 bits instead of the constant, otherwise
  // JavaScriptCore speculates on 52-bit integers and falls back to the unoptimized code after their overflows
  private val dp: Array[Double] = Array.tabulate(40) { i =>
    var d = 4294967296.0
    if (i != 39) d = s"1e$i".toDouble
    d
  }
  private inline val DP32 = 39

  // High 26 bits of significands of powers of 10
  private val highPow10s: Array[Double] = Array.tabulate(23) { i =>
    val c = dp(i) * 134217729.0
    c - (c - dp(i))
  }

  // For numbers of digits: powers of 10, except the last one that is greater to skip 10^16 - 1 rounded to 10^16
  private val digitThresholds: Array[Double] = Array.tabulate(17) { i =>
    var d = 1.0E17
    if (i != 16) d = s"1e$i".toDouble
    d
  }

  // For numbers of bits: numbers of digits of the minimal value with that number of bits
  private val digitsByBits: Array[Int] = Array.tabulate(110) { i =>
    var n = 1
    if (i >= 2) n = BigInteger.ONE.shiftLeft(i - 1).toString.length
    n
  }

  private inline def bits(hi: Int, lo: Int): Int =
    if (hi != 0) 64 - Integer.numberOfLeadingZeros(hi)
    else 32 - Integer.numberOfLeadingZeros(lo)

  // Thresholds are a bit greater than powers of 10 to not round more digits than needed
  private val productThresholds: Array[Double] = Array.tabulate(40)(i => s"1e$i".toDouble * 1.000000000000001)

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

  @noinline
  private def equalAny(x: Long, y: Long): Boolean = {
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

  @noinline
  private def divideAny(x: Long, y: Long): Long = {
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

  @noinline
  private def canonizeAny(x: Long): Long = {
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
    q = java.lang.Long.rotateRight(m * -8116567392432202711L, 2)
    if (java.lang.Long.compareUnsigned(q, 184467440737095516L) <= 0) return removeTrailingZeros(x & signMask, q, e + 2)
    q = java.lang.Long.rotateRight(m * inverseOf5, 1)
    if (java.lang.Long.compareUnsigned(q, maxQuotient) <= 0) {
      m = q
      e += 1
    }
    e.toLong << 53 | x & signMask | m // `m` is less than 10^15 after removing of trailing zeros
  }

  // m <= 2^53, 0 <= e <= 750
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
    var e1 = xh >>> 21 & 0x3FF
    var h1 = xh & 0x1FFFFF
    var e2 = yh >>> 21 & 0x3FF
    var h2 = yh & 0x1FFFFF
    if ((xh & 0x78000000) == 0x78000000 || (yh & 0x78000000) == 0x78000000) return multiplyLarge(x, y)
    if ((xh & 0x60000000) == 0x60000000) {
      e1 = xh >>> 19 & 0x3FF
      h1 = xh & 0x7FFFF | 0x200000
    }
    if ((yh & 0x60000000) == 0x60000000) {
      e2 = yh >>> 19 & 0x3FF
      h2 = yh & 0x7FFFF | 0x200000
    }
    // non-canonical encodings
    if (isNonCanonical(h1, xl) || isNonCanonical(h2, yl)) return multiplyLarge(x, y)
    fastMultiplyDecoded(x, y, xh, xl, yh, yl, e1, h1, e2, h2)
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
      if (d <= 0) packLong(sign, long(h1, xl) * long(h2, yl), e)
      else {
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
      if (d <= 0) packLong(sign, long(h1, xl) * long(h2, yl), e)
      else {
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
    var e1 = xh >>> 21 & 0x3FF
    var h1 = xh & 0x1FFFFF
    var e2 = yh >>> 21 & 0x3FF
    var h2 = yh & 0x1FFFFF
    if ((xh & 0x78000000) == 0x78000000 || (yh & 0x78000000) == 0x78000000) return divideAny(x, y)
    if ((xh & 0x60000000) == 0x60000000) {
      e1 = xh >>> 19 & 0x3FF
      h1 = xh & 0x7FFFF | 0x200000
    }
    if ((yh & 0x60000000) == 0x60000000) {
      e2 = yh >>> 19 & 0x3FF
      h2 = yh & 0x7FFFF | 0x200000
    }
    // non-canonical encodings
    if (isNonCanonical(h1, xl) || isNonCanonical(h2, yl)) return divideAny(x, y)
    fastDivideDecoded(x, y, xh, xl, yh, yl, e1, h1, e2, h2)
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
    var e1 = xh >>> 21 & 0x3FF
    var h1 = xh & 0x1FFFFF
    var e2 = yh >>> 21 & 0x3FF
    var h2 = yh & 0x1FFFFF
    if ((xh & 0x78000000) == 0x78000000 || (yh & 0x78000000) == 0x78000000) return add(x, y)
    if ((xh & 0x60000000) == 0x60000000) {
      e1 = xh >>> 19 & 0x3FF
      h1 = xh & 0x7FFFF | 0x200000
    }
    if ((yh & 0x60000000) == 0x60000000) {
      e2 = yh >>> 19 & 0x3FF
      h2 = yh & 0x7FFFF | 0x200000
    }
    // non-canonical encodings
    if (isNonCanonical(h1, xl) || isNonCanonical(h2, yl)) return add(x, y)
    fastAddDecoded(x, y, xh, xl, yh, yl, e1, h1, e2, h2)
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

  // Checks if `x < y + bias` for numbers that have the same order as arguments, so 0 is for `<` and 1 is for `<=`
  @noinline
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
  private def nonFiniteNumberError(): Nothing = throw new IllegalArgumentException("non-finite number") with NoStackTrace
}
