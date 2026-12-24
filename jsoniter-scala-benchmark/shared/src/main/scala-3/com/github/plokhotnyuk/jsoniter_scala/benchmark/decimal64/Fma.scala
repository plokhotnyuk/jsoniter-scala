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
import java.math.{BigDecimal => JavaBigDecimal, BigInteger, MathContext}

/**
 * Results of `bigInt` and `bigInteger` have the doubled number of fractional digits. Results of `primitiveDouble` are rounded
 * twice because Scala.js does not support `Math.fma`.
 */
class Fma extends Decimal64Benchmark {
  @Benchmark
  def bigDecimal(): Array[BigDecimal] = {
    val xs = this.bigDecimals
    val ys = this.bigDecimals2
    val ws = this.bigDecimals3
    val zs = this.bigDecimalResults
    var i = 0
    while (i < zs.length) {
      zs(i) = new BigDecimal(xs(i).bigDecimal.multiply(ys(i).bigDecimal).add(ws(i).bigDecimal, MathContext.DECIMAL64), MathContext.DECIMAL64)
      i += 1
    }
    zs
  }

  @Benchmark
  def bigInt(): Array[BigInt] = {
    val xs = this.bigInts
    val ys = this.bigInts2
    val ws = this.bigInts3
    val zs = this.bigIntResults
    var i = 0
    while (i < zs.length) {
      zs(i) = BigInts.round(xs(i) * ys(i) + ws(i) * BigInts.one)
      i += 1
    }
    zs
  }

  @Benchmark
  def bigInteger(): Array[BigInteger] = {
    val xs = this.bigIntegers
    val ys = this.bigIntegers2
    val ws = this.bigIntegers3
    val zs = this.bigIntegerResults
    var i = 0
    while (i < zs.length) {
      zs(i) = BigIntegers.round(xs(i).multiply(ys(i)).add(ws(i).multiply(BigIntegers.one)))
      i += 1
    }
    zs
  }

  @Benchmark
  def decimal64(): Array[Decimal64] = {
    val xs = this.decimal64s
    val ys = this.decimal64s2
    val ws = this.decimal64s3
    val zs = this.decimal64Results
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).fma(ys(i), ws(i))
      i += 1
    }
    zs
  }

  @Benchmark
  @Platforms(Array(Platform.JVM))
  def dfp(): Array[Decimal64] = {
    val xs = this.decimal64s
    val ys = this.decimal64s2
    val ws = this.decimal64s3
    val zs = this.decimal64Results
    var i = 0
    while (i < zs.length) {
      zs(i) = Decimal64.fromUnderlying(Decimal64Utils.multiplyAndAdd(Decimal64.toUnderlying(xs(i)), Decimal64.toUnderlying(ys(i)), Decimal64.toUnderlying(ws(i))))
      i += 1
    }
    zs
  }

  @Benchmark
  def javaBigDecimal(): Array[JavaBigDecimal] = {
    val xs = this.javaBigDecimals
    val ys = this.javaBigDecimals2
    val ws = this.javaBigDecimals3
    val zs = this.javaBigDecimalResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).multiply(ys(i)).add(ws(i), MathContext.DECIMAL64)
      i += 1
    }
    zs
  }

  @Benchmark
  def primitiveDouble(): Array[Double] = {
    val xs = this.doubles
    val ys = this.doubles2
    val ws = this.doubles3
    val zs = this.doubleResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i) * ys(i) + ws(i)
      i += 1
    }
    zs
  }
}
