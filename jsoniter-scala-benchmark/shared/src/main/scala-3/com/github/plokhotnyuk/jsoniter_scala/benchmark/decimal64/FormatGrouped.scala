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

import com.github.plokhotnyuk.jsoniter_scala.decimal64._
import org.openjdk.jmh.annotations.Benchmark

/**
 * Compares `d64"$x%,20.2f"` for `Decimal64` with `f"$x%,20.2f"` for other types.
 */
class FormatGrouped extends Decimal64StringsBenchmark {
  @Benchmark
  def bigDecimal(): Array[String] = {
    val xs = this.bigDecimals
    val zs = this.stringResults
    var i = 0
    while (i < zs.length) {
      zs(i) = f"${xs(i)}%,20.2f"
      i += 1
    }
    zs
  }

  @Benchmark
  def decimal64(): Array[String] = {
    val xs = this.decimal64s
    val zs = this.stringResults
    var i = 0
    while (i < zs.length) {
      zs(i) = d64"${xs(i)}%,20.2f"
      i += 1
    }
    zs
  }

  @Benchmark
  def javaBigDecimal(): Array[String] = {
    val xs = this.javaBigDecimals
    val zs = this.stringResults
    var i = 0
    while (i < zs.length) {
      zs(i) = f"${xs(i)}%,20.2f"
      i += 1
    }
    zs
  }

  @Benchmark
  def primitiveDouble(): Array[String] = {
    val xs = this.doubles
    val zs = this.stringResults
    var i = 0
    while (i < zs.length) {
      zs(i) = f"${xs(i)}%,20.2f"
      i += 1
    }
    zs
  }
}
