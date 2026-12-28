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

import com.github.plokhotnyuk.jsoniter_scala.decimal64.Decimal64
import org.openjdk.jmh.annotations.Benchmark

/**
 * Calculates square roots of absolute values. See `PlatformSpecificSqrt` for methods that are available on JVM only.
 */
class Sqrt extends PlatformSpecificSqrt {
  // Replaces the second operands by absolute values of the first ones
  override protected def setupOperands(): Unit = {
    decimal64s2 = decimal64s.map(_.abs)
    doubles2 = doubles.map(x => Math.abs(x))
    javaBigDecimals2 = javaBigDecimals.map(_.abs)
    bigDecimals2 = toBigDecimals(javaBigDecimals2)
    bigIntegers2 = toBigIntegers(javaBigDecimals2)
    bigInts2 = bigIntegers2.map(x => BigInt(x))
  }

  @Benchmark
  def decimal64(): Array[Decimal64] = {
    val xs = this.decimal64s2
    val zs = this.decimal64Results
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).sqrt
      i += 1
    }
    zs
  }

  @Benchmark
  def primitiveDouble(): Array[Double] = {
    val xs = this.doubles2
    val zs = this.doubleResults
    var i = 0
    while (i < zs.length) {
      zs(i) = Math.sqrt(xs(i))
      i += 1
    }
    zs
  }
}
