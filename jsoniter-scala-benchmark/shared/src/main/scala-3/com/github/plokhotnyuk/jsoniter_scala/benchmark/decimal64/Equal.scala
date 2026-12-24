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

class Equal extends Decimal64Benchmark {
  @Benchmark
  def bigDecimal(): Array[Boolean] = {
    val xs = this.bigDecimals
    val ys = this.bigDecimals2
    val zs = this.booleanResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i) == ys(i)
      i += 1
    }
    zs
  }

  @Benchmark
  def bigInt(): Array[Boolean] = {
    val xs = this.bigInts
    val ys = this.bigInts2
    val zs = this.booleanResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i) == ys(i)
      i += 1
    }
    zs
  }

  @Benchmark
  def bigInteger(): Array[Boolean] = {
    val xs = this.bigIntegers
    val ys = this.bigIntegers2
    val zs = this.booleanResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).equals(ys(i))
      i += 1
    }
    zs
  }

  @Benchmark
  def decimal64(): Array[Boolean] = {
    val xs = this.decimal64s
    val ys = this.decimal64s2
    val zs = this.booleanResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i) === ys(i)
      i += 1
    }
    zs
  }

  @Benchmark
  @Platforms(Array(Platform.JVM))
  def dfp(): Array[Boolean] = {
    val xs = this.decimal64s
    val ys = this.decimal64s2
    val zs = this.booleanResults
    var i = 0
    while (i < zs.length) {
      zs(i) = Decimal64Utils.isEqual(Decimal64.toUnderlying(xs(i)), Decimal64.toUnderlying(ys(i)))
      i += 1
    }
    zs
  }

  @Benchmark
  def javaBigDecimal(): Array[Boolean] = {
    val xs = this.javaBigDecimals
    val ys = this.javaBigDecimals2
    val zs = this.booleanResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).compareTo(ys(i)) == 0
      i += 1
    }
    zs
  }

  @Benchmark
  def primitiveDouble(): Array[Boolean] = {
    val xs = this.doubles
    val ys = this.doubles2
    val zs = this.booleanResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i) == ys(i)
      i += 1
    }
    zs
  }
}
