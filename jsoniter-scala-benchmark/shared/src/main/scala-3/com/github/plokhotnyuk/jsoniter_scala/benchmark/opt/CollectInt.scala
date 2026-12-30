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

import com.github.plokhotnyuk.jsoniter_scala.opt.Opt
import kyo.{Maybe => KyoMaybe}
import microbench.{Platform, Platforms}
import org.openjdk.jmh.annotations.Benchmark
import zio.blocks.maybe.{Maybe => ZioBlocksMaybe}

/**
 * Does the same checks and calculations as `FilterMapInt`, but by 1 operation with a partial function.
 */
class CollectInt extends OptIntBenchmark {
  @Benchmark
  def kyoMaybe(): Array[KyoMaybe[Int]] = {
    val xs = this.kyoMaybes
    val zs = this.kyoMaybeResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).collect { case x if (x & 2) == 0 => x >> 1 }
      i += 1
    }
    zs
  }

  @Benchmark
  def opt(): Array[Opt[Int]] = {
    val xs = this.opts
    val zs = this.optResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).collect { case x if (x & 2) == 0 => x >> 1 }
      i += 1
    }
    zs
  }

  @Benchmark
  def scalaOption(): Array[Option[Int]] = {
    val xs = this.options
    val zs = this.optionResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).collect { case x if (x & 2) == 0 => x >> 1 }
      i += 1
    }
    zs
  }

  @Benchmark
  @Platforms(Array(Platform.JVM, Platform.JS))
  def zioBlocksMaybe(): Array[ZioBlocksMaybe[Int]] = {
    val xs = this.zioBlocksMaybes
    val zs = this.zioBlocksMaybeResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).collect { case x if (x & 2) == 0 => x >> 1 }
      i += 1
    }
    zs
  }
}
