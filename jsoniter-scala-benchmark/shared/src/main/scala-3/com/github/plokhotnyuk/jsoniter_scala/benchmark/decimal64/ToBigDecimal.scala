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

class ToBigDecimal extends Decimal64Benchmark {
  @Benchmark
  def bigInt(): Array[JavaBigDecimal] = {
    val xs = this.bigInts
    val zs = this.javaBigDecimalResults
    var i = 0
    while (i < zs.length) {
      zs(i) = new JavaBigDecimal(xs(i).bigInteger, BigIntegers.scale)
      i += 1
    }
    zs
  }

  @Benchmark
  def bigInteger(): Array[JavaBigDecimal] = {
    val xs = this.bigIntegers
    val zs = this.javaBigDecimalResults
    var i = 0
    while (i < zs.length) {
      zs(i) = new JavaBigDecimal(xs(i), BigIntegers.scale)
      i += 1
    }
    zs
  }

  @Benchmark
  def decimal64(): Array[JavaBigDecimal] = {
    val xs = this.decimal64s
    val zs = this.javaBigDecimalResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).toBigDecimal
      i += 1
    }
    zs
  }

  @Benchmark
  @Platforms(Array(Platform.JVM))
  def dfp(): Array[JavaBigDecimal] = {
    val xs = this.decimal64s
    val zs = this.javaBigDecimalResults
    var i = 0
    while (i < zs.length) {
      zs(i) = Decimal64Utils.toBigDecimal(Decimal64.toUnderlying(xs(i)))
      i += 1
    }
    zs
  }

  @Benchmark
  def primitiveDouble(): Array[JavaBigDecimal] = {
    val xs = this.doubles
    val zs = this.javaBigDecimalResults
    var i = 0
    while (i < zs.length) {
      zs(i) = new JavaBigDecimal(xs(i), MathContext.DECIMAL64)
      i += 1
    }
    zs
  }
}
