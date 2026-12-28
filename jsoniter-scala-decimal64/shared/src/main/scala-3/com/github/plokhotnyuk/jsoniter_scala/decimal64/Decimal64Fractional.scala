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

// Is shared by all platforms, see `Decimal64.decimal64Fractional`
private[decimal64] final class Decimal64Fractional extends Fractional[Decimal64] {
  // Operations are called explicitly because operators are resolved to methods of `Fractional` here
  override def plus(x: Decimal64, y: Decimal64): Decimal64 = Decimal64.+(x)(y)

  override def minus(x: Decimal64, y: Decimal64): Decimal64 = Decimal64.-(x)(y)

  override def times(x: Decimal64, y: Decimal64): Decimal64 = Decimal64.*(x)(y)

  override def div(x: Decimal64, y: Decimal64): Decimal64 = Decimal64./(x)(y)

  override def negate(x: Decimal64): Decimal64 = Decimal64.unary_-(x)

  override def abs(x: Decimal64): Decimal64 = Decimal64.abs(x)

  override def sign(x: Decimal64): Decimal64 = // is NaN for NaN as for `Double`
    if (Decimal64.isNaN(x)) x
    else Decimal64.fromInt(Decimal64.signum(x))

  override def signum(x: Decimal64): Int = Decimal64.signum(x) // is 0 for NaN as for `Double`

  override def fromInt(x: Int): Decimal64 = Decimal64.fromInt(x)

  override def parseString(s: String): Option[Decimal64] =
    try Some(Decimal64.fromString(s))
    catch {
      case _: NumberFormatException => None
    }

  override def toInt(x: Decimal64): Int = Decimal64.toInt(x)

  override def toLong(x: Decimal64): Long = Decimal64.toLong(x)

  override def toFloat(x: Decimal64): Float = Decimal64.toFloat(x)

  override def toDouble(x: Decimal64): Double = Decimal64.toDouble(x)

  override def compare(x: Decimal64, y: Decimal64): Int = Decimal64.compareTo(x)(y)
}
