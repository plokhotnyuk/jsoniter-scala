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

  private def round(x: BigDecimal, roundingMode: RoundingMode): Decimal64 = {
    val sign = x.signum & 0x8000000000000000L
    val precision = x.precision
    val scale = x.scale
    val exponent = 398L - scale // biased, can be out of the supported range
    val magnitude = precision + exponent
    if (x.signum == 0) Math.max(Math.min(exponent, 767L), 0L) << 53
    else if (magnitude < 0L || magnitude > 783L) {
      if (roundingMode eq RoundingMode.UNNECESSARY) throw new ArithmeticException("overflow or underflow")
      if (magnitude < 0L) sign
      else sign | 0x7800000000000000L
    } else {
      val e = Math.max(Math.min(exponent + Math.max(precision - 16, 0), 767L), 0L)
      val digits = (e - exponent).toInt // number of digits to round (including for subnormal values) or of zeros to add if negative
      val m =
        if (digits <= 0 || digits > 18) {
          Math.abs(x.setScale(scale - digits, roundingMode).scaleByPowerOfTen(scale - digits).longValue)
        } else if (precision <= 18) round(0L, Math.abs(x.scaleByPowerOfTen(scale).longValue), pow10s(digits), roundingMode)
        else round(x.unscaledValue, pow10s(digits), roundingMode)
      if (m < 0x20000000000000L) e << 53 | m | sign
      else if (m <= 9999999999999999L) e << 51 | m & 0x7FFFFFFFFFFFFL | sign | 0x6000000000000000L
      else if (e < 767L) (e + 1L) << 53 | 1000000000000000L | sign // rounded up to 10^16
      else sign | 0x7800000000000000L
    }
  }

  // Avoids slow division of `BigInteger` values
  private def round(x: BigInteger, pow10: Long, roundingMode: RoundingMode): Long = {
    // The error of the estimated quotient is less than 4, so after subtraction of 3 it isn't greater than the exact one
    val q = (Math.abs(x.doubleValue) / pow10.toDouble).toLong - 3L
    val r = (if (x.signum < 0) -x.longValue else x.longValue) - q * pow10 // less than 7 * 10^18, exact in spite of overflows
    round(q, r, pow10, roundingMode)
  }

  private def round(quotient: Long, remainder: Long, pow10: Long, roundingMode: RoundingMode): Long = {
    val q = remainder / pow10
    val r = remainder - q * pow10
    val m = quotient + q
    if (r == 0L) m
    else if (roundingMode eq RoundingMode.UNNECESSARY) throw new ArithmeticException("rounding necessary")
    else if ((r << 1) + (m & 1L) > pow10) m + 1L // rounds half to even
    else m
  }

  private val pow10s: Array[Long] = Array.iterate(1L, 19)(_ * 10L)

  extension (x: Decimal64) {
    def toBigDecimal: BigDecimal = {
      var m = 0L
      var e = 0
      if ((x & 0x6000000000000000L) != 0x6000000000000000L) {
        m = x & 0x1FFFFFFFFFFFFFL
        e = (x >>> 53).toInt & 0x3FF
      } else {
        if ((x & 0x7800000000000000L) == 0x7800000000000000L) throw new IllegalArgumentException("non-finite number")
        m = x & 0x7FFFFFFFFFFFFL | 0x20000000000000L
        if (m > 9999999999999999L) m = 0L // non-canonical encoding
        e = (x >>> 51).toInt & 0x3FF
      }
      BigDecimal.valueOf(if (x < 0L) -m else m, 398 - e)
    }

    def canonize(): Decimal64 = {
      var m = 0L
      var e = 0
      if ((x & 0x6000000000000000L) != 0x6000000000000000L) {
        m = x & 0x1FFFFFFFFFFFFFL
        e = (x >>> 53).toInt & 0x3FF
      } else {
        if ((x & 0x7800000000000000L) == 0x7800000000000000L) return x // infinity or NaN
        m = x & 0x7FFFFFFFFFFFFL | 0x20000000000000L
        if (m > 9999999999999999L) m = 0L // non-canonical encoding
        e = (x >>> 51).toInt & 0x3FF
      }
      if (m == 0L) return 0x31C0000000000000L // positive zero with the zero scale
      // If `m` is divisible by 10^n, then the product with the modular inverse of 5^n rotated right by n bits is the exact
      // quotient, otherwise it is greater than (2^64 - 1) / 10^n
      var q = java.lang.Long.rotateRight(m * -3689348814741910323L, 1)
      if (java.lang.Long.compareUnsigned(q, 1844674407370955161L) > 0 || e == 767) return x // no trailing zeros to remove
      m = q
      e += 1
      q = java.lang.Long.rotateRight(m * -8116567392432202711L, 2)
      if (java.lang.Long.compareUnsigned(q, 184467440737095516L) <= 0 && e < 766) {
        return removeTrailingZeros(x & 0x8000000000000000L, q, e + 2)
      }
      q = java.lang.Long.rotateRight(m * -3689348814741910323L, 1)
      if (java.lang.Long.compareUnsigned(q, 1844674407370955161L) <= 0 && e < 767) {
        m = q
        e += 1
      }
      e.toLong << 53 | m | x & 0x8000000000000000L // `m` is less than 10^15 after removing of trailing zeros
    }
  }

  // Removes the rest of trailing zeros, it is a separate method to not exceed the limit of the bytecode size for inlining on JVM
  private def removeTrailingZeros(sign: Long, significand: Long, biasedExponent: Int): Decimal64 = {
    var m = significand
    var e = biasedExponent
    var q = java.lang.Long.rotateRight(m * -4078282918271054303L, 8)
    if (java.lang.Long.compareUnsigned(q, 184467440737L) <= 0 && e < 760) {
      m = q
      e += 8
    }
    q = java.lang.Long.rotateRight(m * -3276141747490816367L, 4)
    if (java.lang.Long.compareUnsigned(q, 1844674407370955L) <= 0 && e < 764) {
      m = q
      e += 4
    }
    q = java.lang.Long.rotateRight(m * -8116567392432202711L, 2)
    if (java.lang.Long.compareUnsigned(q, 184467440737095516L) <= 0 && e < 766) {
      m = q
      e += 2
    }
    q = java.lang.Long.rotateRight(m * -3689348814741910323L, 1)
    if (java.lang.Long.compareUnsigned(q, 1844674407370955161L) <= 0 && e < 767) {
      m = q
      e += 1
    }
    e.toLong << 53 | m | sign // `m` is less than 10^13
  }
}
