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
import java.math.{BigDecimal => JavaBigDecimal, BigInteger, RoundingMode}

/**
 * Drops from 1 to `digits - 1` digits of each value. Results of `primitiveDouble` can be rounded to another side when values are close
 * to the middle between adjacent decimal numbers.
 */
class Round extends Decimal64Benchmark {
  private val pow10s = Array.tabulate(48)(i => s"1e$i".toDouble)

  @Benchmark
  def bigDecimal(): Array[BigDecimal] = {
    val xs = this.bigDecimals
    val scales = this.scales
    val zs = this.bigDecimalResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).setScale(scales(i), BigDecimal.RoundingMode.HALF_EVEN)
      i += 1
    }
    zs
  }

  @Benchmark
  def bigInt(): Array[BigInt] = {
    val xs = this.bigInts
    val scales = this.scales
    val zs = this.bigIntResults
    var i = 0
    while (i < zs.length) {
      zs(i) = BigInts.dropDigits(xs(i), BigIntegers.scale - scales(i))
      i += 1
    }
    zs
  }

  @Benchmark
  def bigInteger(): Array[BigInteger] = {
    val xs = this.bigIntegers
    val scales = this.scales
    val zs = this.bigIntegerResults
    var i = 0
    while (i < zs.length) {
      zs(i) = BigIntegers.dropDigits(xs(i), BigIntegers.scale - scales(i))
      i += 1
    }
    zs
  }

  @Benchmark
  def decimal64(): Array[Decimal64] = {
    val xs = this.decimal64s
    val scales = this.scales
    val zs = this.decimal64Results
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).round(scales(i), RoundingMode.HALF_EVEN)
      i += 1
    }
    zs
  }

  @Benchmark
  @Platforms(Array(Platform.JVM))
  def dfp(): Array[Decimal64] = {
    val xs = this.decimal64s
    val scales = this.scales
    val zs = this.decimal64Results
    var i = 0
    while (i < zs.length) {
      zs(i) = Decimal64.fromUnderlying(Decimal64Utils.round(Decimal64.toUnderlying(xs(i)), scales(i), RoundingMode.HALF_EVEN))
      i += 1
    }
    zs
  }

  @Benchmark
  def javaBigDecimal(): Array[JavaBigDecimal] = {
    val xs = this.javaBigDecimals
    val scales = this.scales
    val zs = this.javaBigDecimalResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).setScale(scales(i), RoundingMode.HALF_EVEN)
      i += 1
    }
    zs
  }

  @Benchmark
  def primitiveDouble(): Array[Double] = {
    val xs = this.doubles
    val scales = this.scales
    val zs = this.doubleResults
    var i = 0
    while (i < zs.length) {
      zs(i) = {
        val scale = scales(i)
        if (scale >= 0) {
          val pow10 = pow10s(scale)
          Math.rint(xs(i) * pow10) / pow10
        } else {
          val pow10 = pow10s(-scale)
          Math.rint(xs(i) / pow10) * pow10
        }
      }
      i += 1
    }
    zs
  }
}
