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

/**
 * Emulates rounding and scaling of decimal numbers that are stored as fixed-point ones in `BigInt`, see `BigIntegers` for details.
 */
object BigInts {
  private val pow10s = Array.tabulate(200)(i => BigInt(BigIntegers.pow10(i)))

  val one: BigInt = pow10s(BigIntegers.scale)

  def round(x: BigInt): BigInt = {
    val absX = x.abs
    var digits = (absX.bitLength * 1292913986L >>> 32).toInt // the number of digits or less by 1
    if (pow10s(digits) <= absX) digits += 1
    if (digits <= 16) x
    else dropDigits(x, digits - 16)
  }

  def dropDigits(x: BigInt, n: Int): BigInt =
    if (n <= 0) x
    else roundTo(x, pow10s(n))

  def roundTo(x: BigInt, tick: BigInt): BigInt = {
    var q = x / tick
    val diff = ((x - q * tick).abs << 1).compare(tick)
    if (diff > 0 || diff == 0 && q.testBit(0)) q += x.signum
    q * tick
  }

  def divide(x: BigInt, y: BigInt): BigInt = round(quotient(x, y))

  def quotient(x: BigInt, y: BigInt): BigInt = {
    val scaledX = x * pow10s(BigIntegers.quotientScale)
    var q = scaledX / y
    if (!q.testBit(0) && q * y != scaledX) q += x.signum * y.signum
    q
  }

  def toIntExact(x: BigInt): Int = {
    val q = toIntegerExact(x)
    if (!q.isValidInt) throw new ArithmeticException("overflow")
    q.toInt
  }

  def toLongExact(x: BigInt): Long = {
    val q = toIntegerExact(x)
    if (!q.isValidLong) throw new ArithmeticException("overflow")
    q.toLong
  }

  private def toIntegerExact(x: BigInt): BigInt = {
    val q = x / one
    if (q * one != x) throw new ArithmeticException("rounding necessary")
    q
  }
}
