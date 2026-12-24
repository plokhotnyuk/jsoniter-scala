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
import java.math.{BigDecimal => JavaBigDecimal, BigInteger}

/**
 * Discards the fractional part and limits by the range of `Long`, except DFP that does not handle overflows.
 */
class ToLong extends Decimal64Benchmark {
  private val bigDecimalMinLong = BigDecimal(Long.MinValue)
  private val bigDecimalMaxLong = BigDecimal(Long.MaxValue)
  private val bigIntMinLong = BigInt(Long.MinValue)
  private val bigIntMaxLong = BigInt(Long.MaxValue)
  private val bigIntegerMinLong = BigInteger.valueOf(Long.MinValue)
  private val bigIntegerMaxLong = BigInteger.valueOf(Long.MaxValue)
  private val javaBigDecimalMinLong = JavaBigDecimal.valueOf(Long.MinValue)
  private val javaBigDecimalMaxLong = JavaBigDecimal.valueOf(Long.MaxValue)

  @Benchmark
  def bigDecimal(): Array[Long] = {
    val xs = this.bigDecimals
    val zs = this.longResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).max(bigDecimalMinLong).min(bigDecimalMaxLong).toLong
      i += 1
    }
    zs
  }

  @Benchmark
  def bigInt(): Array[Long] = {
    val xs = this.bigInts
    val zs = this.longResults
    var i = 0
    while (i < zs.length) {
      zs(i) = (xs(i) / BigInts.one).max(bigIntMinLong).min(bigIntMaxLong).toLong
      i += 1
    }
    zs
  }

  @Benchmark
  def bigInteger(): Array[Long] = {
    val xs = this.bigIntegers
    val zs = this.longResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).divide(BigIntegers.one).max(bigIntegerMinLong).min(bigIntegerMaxLong).longValue
      i += 1
    }
    zs
  }

  @Benchmark
  def decimal64(): Array[Long] = {
    val xs = this.decimal64s
    val zs = this.longResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).toLong
      i += 1
    }
    zs
  }

  @Benchmark
  @Platforms(Array(Platform.JVM))
  def dfp(): Array[Long] = {
    val xs = this.decimal64s
    val zs = this.longResults
    var i = 0
    while (i < zs.length) {
      zs(i) = Decimal64Utils.toLong(Decimal64.toUnderlying(xs(i)))
      i += 1
    }
    zs
  }

  @Benchmark
  def javaBigDecimal(): Array[Long] = {
    val xs = this.javaBigDecimals
    val zs = this.longResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).max(javaBigDecimalMinLong).min(javaBigDecimalMaxLong).longValue
      i += 1
    }
    zs
  }

  @Benchmark
  def primitiveDouble(): Array[Long] = {
    val xs = this.doubles
    val zs = this.longResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).toLong
      i += 1
    }
    zs
  }
}
