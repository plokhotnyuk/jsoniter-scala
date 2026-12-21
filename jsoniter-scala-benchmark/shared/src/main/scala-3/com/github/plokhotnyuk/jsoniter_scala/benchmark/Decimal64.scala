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

import java.math.{BigDecimal, RoundingMode}
import scala.reflect.ClassTag

// Bits of IEEE 754-2008 `Decimal64` in the binary integer significand format
opaque type Decimal64 = Long

object Decimal64 {
  given ClassTag[Decimal64] = ClassTag.Long

  def fromUnderlying(value: Long): Decimal64 = value

  def toUnderlying(x: Decimal64): Long = x

  // Rounds half to even to 16 significant digits, overflows to infinity and underflows to zero
  def fromBigDecimal(x: BigDecimal): Decimal64 = fromBigDecimal(x, RoundingMode.HALF_EVEN)

  def fromBigDecimalExact(x: BigDecimal): Decimal64 = {
    val d = fromBigDecimal(x, RoundingMode.UNNECESSARY) // throws an exception if rounding is required
    if (isNonFinite(d) || (significand(d) == 0L && x.signum != 0)) throw new ArithmeticException("overflow or underflow")
    d
  }

  private def fromBigDecimal(x: BigDecimal, roundingMode: RoundingMode): Decimal64 = {
    val sign = x.signum & 0x8000000000000000L
    val precision = x.precision
    val magnitude = precision - x.scale.toLong // the value is less than 10^magnitude
    if (x.signum == 0) encode(0L, 0L, 398 - Math.max(Math.min(x.scale, 398), -369))
    else if (magnitude < -398L) sign
    else if (magnitude > 385L) sign | 0x7800000000000000L
    else {
      val scale = Math.max(Math.min(x.scale - Math.max(precision - 16, 0), 398), -369)
      val bd = x.setScale(scale, roundingMode) // a single rounding (including for subnormal values) or adding of zeros
      if (bd.precision <= 16) { // `unscaledValue` is not used to avoid allocation of `BigInteger` on JVM
        encode(sign, Math.abs(bd.scaleByPowerOfTen(scale).longValue), 398 - scale)
      } else if (scale > -369) encode(sign, 1000000000000000L, 399 - scale) // rounded up to 10^16
      else sign | 0x7800000000000000L
    }
  }

  extension (x: Decimal64) {
    def toBigDecimal: BigDecimal = {
      if (isNonFinite(x)) throw new IllegalArgumentException("non-finite number")
      val m = significand(x)
      BigDecimal.valueOf(if (x < 0L) -m else m, 398 - biasedExponent(x))
    }

    def canonize(): Decimal64 =
      if (isNonFinite(x)) x
      else {
        var m = significand(x)
        if (m == 0L) encode(0L, 0L, 398)
        else {
          var e = biasedExponent(x)
          // If `m` is divisible by 10^n, then the product with the modular inverse of 5^n rotated right by n bits is the exact
          // quotient, otherwise it is greater than (2^64 - 1) / 10^n
          var q = java.lang.Long.rotateRight(m * -3689348814741910323L, 1)
          if (java.lang.Long.compareUnsigned(q, 1844674407370955161L) <= 0 && e < 767) { // check if there are trailing zeros at all
            m = q
            e += 1
            q = java.lang.Long.rotateRight(m * -4078282918271054303L, 8)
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
          }
          encode(x & 0x8000000000000000L, m, e)
        }
      }
  }

  private def isNonFinite(x: Long): Boolean = (x & 0x7800000000000000L) == 0x7800000000000000L

  private def encode(sign: Long, significand: Long, biasedExponent: Int): Long =
    if (significand < 0x20000000000000L) sign | biasedExponent.toLong << 53 | significand
    else sign | 0x6000000000000000L | biasedExponent.toLong << 51 | significand & 0x7FFFFFFFFFFFFL

  private def significand(x: Long): Long =
    if ((x & 0x6000000000000000L) != 0x6000000000000000L) x & 0x1FFFFFFFFFFFFFL
    else {
      val m = x & 0x7FFFFFFFFFFFFL | 0x20000000000000L
      if (m > 9999999999999999L) 0L // non-canonical encoding
      else m
    }

  private def biasedExponent(x: Long): Int =
    (x >>> (if ((x & 0x6000000000000000L) != 0x6000000000000000L) 53 else 51)).toInt & 0x3FF
}
