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
 * DFP does not have this operation, while `Double` cannot hold all values exactly.
 */
class ToLongExact extends Decimal64NumbersBenchmark {
  @Benchmark
  def bigDecimal(): Array[Long] = {
    val xs = this.exactBigDecimalLongs
    val zs = this.longResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).toLongExact
      i += 1
    }
    zs
  }

  @Benchmark
  def bigInt(): Array[Long] = {
    val xs = this.exactBigIntLongs
    val zs = this.longResults
    var i = 0
    while (i < zs.length) {
      zs(i) = BigInts.toLongExact(xs(i))
      i += 1
    }
    zs
  }

  @Benchmark
  def bigInteger(): Array[Long] = {
    val xs = this.exactBigIntegerLongs
    val zs = this.longResults
    var i = 0
    while (i < zs.length) {
      zs(i) = BigIntegers.toLongExact(xs(i))
      i += 1
    }
    zs
  }

  @Benchmark
  def decimal64(): Array[Long] = {
    val xs = this.exactDecimal64Longs
    val zs = this.longResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).toLongExact
      i += 1
    }
    zs
  }

  @Benchmark
  def javaBigDecimal(): Array[Long] = {
    val xs = this.exactJavaBigDecimalLongs
    val zs = this.longResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).longValueExact
      i += 1
    }
    zs
  }
}
