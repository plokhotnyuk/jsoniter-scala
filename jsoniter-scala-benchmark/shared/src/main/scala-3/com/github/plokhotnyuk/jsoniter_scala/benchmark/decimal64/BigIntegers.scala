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

package com.github.plokhotnyuk.jsoniter_scala.benchmark.decimal64

import java.math.BigInteger

/**
 * Emulates rounding and scaling of decimal numbers that are stored as fixed-point ones in `java.math.BigInteger`.
 */
object BigIntegers {
  private val pow10s = Array.tabulate(200)(i => BigInteger.TEN.pow(i))

  final val scale = 32 // number of fractional digits in operands
  final val quotientScale = 98 // is enough to have at least 18 digits in quotients of operands
  val one: BigInteger = pow10(scale)

  def pow10(n: Int): BigInteger = pow10s(n)

  /** Rounds to 16 digits using the half-even mode, keeping the number of fractional digits. */
  def round(x: BigInteger): BigInteger = {
    val absX = x.abs
    var digits = (absX.bitLength * 1292913986L >>> 32).toInt // the number of digits or less by 1
    if (absX.compareTo(pow10(digits)) >= 0) digits += 1
    if (digits <= 16) x
    else dropDigits(x, digits - 16)
  }

  /** Replaces the provided number of lower digits by zeros using the half-even rounding mode. */
  def dropDigits(x: BigInteger, n: Int): BigInteger =
    if (n <= 0) x
    else roundTo(x, pow10(n))

  /** Rounds to a multiple of the provided positive tick using the half-even mode. */
  def roundTo(x: BigInteger, tick: BigInteger): BigInteger = {
    val qr = x.divideAndRemainder(tick)
    var q = qr(0)
    val diff = qr(1).abs.shiftLeft(1).compareTo(tick)
    if (diff > 0 || diff == 0 && q.testBit(0)) q = q.add(BigInteger.valueOf(x.signum.toLong))
    q.multiply(tick)
  }

  /** Returns the quotient that is rounded to 16 digits and has `quotientScale` fractional digits. */
  def divide(x: BigInteger, y: BigInteger): BigInteger = round(quotient(x, y))

  /** Returns the quotient that has `quotientScale` fractional digits, the last one is only for rounding off 2 digits at least. */
  def quotient(x: BigInteger, y: BigInteger): BigInteger = {
    val qr = x.multiply(pow10(quotientScale)).divideAndRemainder(y)
    var q = qr(0)
    // The lowest bit is set to distinguish inexact quotients from middles
    if (qr(1).signum != 0 && !q.testBit(0)) q = q.add(BigInteger.valueOf((x.signum * y.signum).toLong))
    q
  }

  def toIntExact(x: BigInteger): Int = toIntegerExact(x).intValueExact

  def toLongExact(x: BigInteger): Long = toIntegerExact(x).longValueExact

  private def toIntegerExact(x: BigInteger): BigInteger = {
    val qr = x.divideAndRemainder(one)
    if (qr(1).signum != 0) throw new ArithmeticException("rounding necessary")
    qr(0)
  }
}
