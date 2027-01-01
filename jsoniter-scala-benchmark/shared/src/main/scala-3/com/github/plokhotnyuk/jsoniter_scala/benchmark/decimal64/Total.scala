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

import com.epam.deltix.dfp.Decimal64Utils
import com.github.plokhotnyuk.jsoniter_scala.decimal64.Decimal64
import microbench.{Platform, Platforms}
import org.openjdk.jmh.annotations.Benchmark
import java.math.{BigDecimal => JavaBigDecimal, MathContext}

/**
 * Sums of amounts that have the same scale, like prices with cents. All sums are rounded after each addition.
 */
class Total extends Decimal64Benchmark {
  override protected def setupOperands(): Unit = {
    javaBigDecimals = javaBigDecimals.map(x => new JavaBigDecimal(x.unscaledValue, 2))
    bigDecimals = toBigDecimals(javaBigDecimals)
    decimal64s = toDecimal64s(javaBigDecimals)
    doubles = javaBigDecimals.map(_.doubleValue)
  }

  @Benchmark
  def bigDecimal(): BigDecimal = {
    val xs = this.bigDecimals
    var sum = new BigDecimal(JavaBigDecimal.ZERO, MathContext.DECIMAL64)
    var i = 0
    while (i < xs.length) {
      sum = sum + xs(i)
      i += 1
    }
    sum
  }

  @Benchmark // Returns packed bits because the harness for Scala Native doesn't support results of opaque types
  def decimal64(): Long = Decimal64.toUnderlying(decimal64s.total)

  @Benchmark
  @Platforms(Array(Platform.JVM))
  def dfp(): Long = {
    val xs = this.dfps
    var sum = Decimal64Utils.ZERO
    var i = 0
    while (i < xs.length) {
      sum = Decimal64Utils.add(sum, xs(i))
      i += 1
    }
    sum
  }

  @Benchmark
  def javaBigDecimal(): JavaBigDecimal = {
    val xs = this.javaBigDecimals
    var sum = JavaBigDecimal.ZERO
    var i = 0
    while (i < xs.length) {
      sum = sum.add(xs(i), MathContext.DECIMAL64)
      i += 1
    }
    sum
  }

  @Benchmark
  def primitiveDouble(): Double = {
    val xs = this.doubles
    var sum = 0.0
    var i = 0
    while (i < xs.length) {
      sum += xs(i)
      i += 1
    }
    sum
  }
}
