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
import java.math.{BigDecimal => JavaBigDecimal, BigInteger}

/**
 * DFP does not have this operation.
 */
class Clamp extends Decimal64RangesBenchmark {
  @Benchmark
  def bigDecimal(): Array[BigDecimal] = {
    val xs = this.bigDecimals
    val ys = this.minBigDecimals
    val ws = this.maxBigDecimals
    val zs = this.bigDecimalResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).max(ys(i)).min(ws(i))
      i += 1
    }
    zs
  }

  @Benchmark
  def bigInt(): Array[BigInt] = {
    val xs = this.bigInts
    val ys = this.minBigInts
    val ws = this.maxBigInts
    val zs = this.bigIntResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).max(ys(i)).min(ws(i))
      i += 1
    }
    zs
  }

  @Benchmark
  def bigInteger(): Array[BigInteger] = {
    val xs = this.bigIntegers
    val ys = this.minBigIntegers
    val ws = this.maxBigIntegers
    val zs = this.bigIntegerResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).max(ys(i)).min(ws(i))
      i += 1
    }
    zs
  }

  @Benchmark
  def decimal64(): Array[Decimal64] = {
    val xs = this.decimal64s
    val ys = this.minDecimal64s
    val ws = this.maxDecimal64s
    val zs = this.decimal64Results
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).clamp(ys(i), ws(i))
      i += 1
    }
    zs
  }

  @Benchmark
  def javaBigDecimal(): Array[JavaBigDecimal] = {
    val xs = this.javaBigDecimals
    val ys = this.minJavaBigDecimals
    val ws = this.maxJavaBigDecimals
    val zs = this.javaBigDecimalResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).max(ys(i)).min(ws(i))
      i += 1
    }
    zs
  }

  @Benchmark
  def primitiveDouble(): Array[Double] = {
    val xs = this.doubles
    val ys = this.minDoubles
    val ws = this.maxDoubles
    val zs = this.doubleResults
    var i = 0
    while (i < zs.length) {
      zs(i) = Math.min(Math.max(xs(i), ys(i)), ws(i))
      i += 1
    }
    zs
  }
}
