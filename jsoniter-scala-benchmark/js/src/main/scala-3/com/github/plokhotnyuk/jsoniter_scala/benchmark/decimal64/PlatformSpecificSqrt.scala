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

import org.openjdk.jmh.annotations.Benchmark
import java.math.{BigDecimal => JavaBigDecimal, BigInteger, MathContext}

abstract class PlatformSpecificSqrt extends Decimal64Benchmark {
  @Benchmark
  def bigDecimal(): Array[BigDecimal] = {
    val xs = this.bigDecimals2
    val zs = this.bigDecimalResults
    var i = 0
    while (i < zs.length) {
      zs(i) = new BigDecimal(PlatformSpecificSqrt.sqrt(xs(i).bigDecimal), MathContext.DECIMAL64)
      i += 1
    }
    zs
  }

  @Benchmark
  def javaBigDecimal(): Array[JavaBigDecimal] = {
    val xs = this.javaBigDecimals2
    val zs = this.javaBigDecimalResults
    var i = 0
    while (i < zs.length) {
      zs(i) = PlatformSpecificSqrt.sqrt(xs(i))
      i += 1
    }
    zs
  }
}

object PlatformSpecificSqrt {
  /**
   * Emulates `java.math.BigDecimal.sqrt(MathContext.DECIMAL64)` that is missing in Scala.js, but can keep trailing zeros in results.
   * Accepts only positive values with up to 16 digits.
   */
  def sqrt(x: JavaBigDecimal): JavaBigDecimal = {
    var shift = 35 - x.precision
    if (((x.scale + shift) & 1) != 0) shift -= 1
    val scale = x.scale + shift // is even
    val n = x.unscaledValue.multiply(BigInteger.TEN.pow(shift)) // has 34 or 35 digits, so its root has 17 or 18 digits
    // A single Newton's iteration after the approximation by `Double` gives the rounded down root or greater by 1
    val approx = BigInteger.valueOf(Math.sqrt(n.doubleValue).toLong)
    var root = approx.add(n.divide(approx)).shiftRight(1)
    var remainder = n.subtract(root.multiply(root))
    if (remainder.signum < 0) {
      root = root.subtract(BigInteger.ONE)
      remainder = n.subtract(root.multiply(root))
    }
    // An additional non-zero digit distinguishes inexact roots from middles
    root = root.multiply(BigInteger.TEN)
    if (remainder.signum != 0) root = root.add(BigInteger.ONE)
    new JavaBigDecimal(root, (scale >> 1) + 1, MathContext.DECIMAL64)
  }
}
