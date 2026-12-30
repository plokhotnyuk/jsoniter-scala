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

package com.github.plokhotnyuk.jsoniter_scala.benchmark.opt

import microbench.{Platform, Platforms}
import org.openjdk.jmh.annotations.Benchmark

/**
 * Compares pairs of values, about a half of them are equal.
 */
class EqualString extends OptStringBenchmark {
  @Benchmark
  def kyoMaybe(): Array[Boolean] = {
    val xs = this.kyoMaybes
    val ys = this.kyoMaybes2
    val zs = this.booleanResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i) == ys(i)
      i += 1
    }
    zs
  }

  @Benchmark
  def opt(): Array[Boolean] = {
    val xs = this.opts
    val ys = this.opts2
    val zs = this.booleanResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i) === ys(i)
      i += 1
    }
    zs
  }

  @Benchmark
  def scalaOption(): Array[Boolean] = {
    val xs = this.options
    val ys = this.options2
    val zs = this.booleanResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i) == ys(i)
      i += 1
    }
    zs
  }

  @Benchmark
  @Platforms(Array(Platform.JVM, Platform.JS))
  def zioBlocksMaybe(): Array[Boolean] = {
    val xs = this.zioBlocksMaybes
    val ys = this.zioBlocksMaybes2
    val zs = this.booleanResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i) == ys(i)
      i += 1
    }
    zs
  }
}
