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
 * Numbers that have up to 15 digits are restored exactly, except that `BigDecimal` and `java.math.BigDecimal` can have more digits in
 * results for JDKs before 19.
 */
class FromDoubleLiteral extends Decimal64Benchmark {
  @Benchmark
  def bigDecimal(): Array[BigDecimal] = {
    val xs = this.doubles
    val zs = this.bigDecimalResults
    var i = 0
    while (i < zs.length) {
      zs(i) = BigDecimal.decimal(xs(i), MathContext.DECIMAL64)
      i += 1
    }
    zs
  }

  @Benchmark
  def decimal64(): Array[Decimal64] = {
    val xs = this.doubles
    val zs = this.decimal64Results
    var i = 0
    while (i < zs.length) {
      zs(i) = Decimal64.fromDoubleLiteral(xs(i))
      i += 1
    }
    zs
  }

  @Benchmark
  @Platforms(Array(Platform.JVM))
  def dfp(): Array[Long] = {
    val xs = this.doubles
    val zs = this.longResults
    var i = 0
    while (i < zs.length) {
      zs(i) = Decimal64Utils.fromDecimalDouble(xs(i))
      i += 1
    }
    zs
  }

  @Benchmark
  def javaBigDecimal(): Array[JavaBigDecimal] = {
    val xs = this.doubles
    val zs = this.javaBigDecimalResults
    var i = 0
    while (i < zs.length) {
      zs(i) = new JavaBigDecimal(java.lang.Double.toString(xs(i)), MathContext.DECIMAL64)
      i += 1
    }
    zs
  }
}
