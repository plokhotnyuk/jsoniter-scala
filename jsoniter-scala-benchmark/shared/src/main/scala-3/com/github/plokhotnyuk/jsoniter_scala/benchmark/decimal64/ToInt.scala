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
 * Discards the fractional part and limits by the range of `Int`, except DFP that does not handle overflows.
 */
class ToInt extends Decimal64Benchmark {
  private val bigDecimalMinInt = BigDecimal(Int.MinValue)
  private val bigDecimalMaxInt = BigDecimal(Int.MaxValue)
  private val bigIntMinInt = BigInt(Int.MinValue)
  private val bigIntMaxInt = BigInt(Int.MaxValue)
  private val bigIntegerMinInt = BigInteger.valueOf(Int.MinValue.toLong)
  private val bigIntegerMaxInt = BigInteger.valueOf(Int.MaxValue.toLong)
  private val javaBigDecimalMinInt = JavaBigDecimal.valueOf(Int.MinValue.toLong)
  private val javaBigDecimalMaxInt = JavaBigDecimal.valueOf(Int.MaxValue.toLong)

  @Benchmark
  def bigDecimal(): Array[Int] = {
    val xs = this.bigDecimals
    val zs = this.intResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).max(bigDecimalMinInt).min(bigDecimalMaxInt).toInt
      i += 1
    }
    zs
  }

  @Benchmark
  def bigInt(): Array[Int] = {
    val xs = this.bigInts
    val zs = this.intResults
    var i = 0
    while (i < zs.length) {
      zs(i) = (xs(i) / BigInts.one).max(bigIntMinInt).min(bigIntMaxInt).toInt
      i += 1
    }
    zs
  }

  @Benchmark
  def bigInteger(): Array[Int] = {
    val xs = this.bigIntegers
    val zs = this.intResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).divide(BigIntegers.one).max(bigIntegerMinInt).min(bigIntegerMaxInt).intValue
      i += 1
    }
    zs
  }

  @Benchmark
  def decimal64(): Array[Int] = {
    val xs = this.decimal64s
    val zs = this.intResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).toInt
      i += 1
    }
    zs
  }

  @Benchmark
  @Platforms(Array(Platform.JVM))
  def dfp(): Array[Int] = {
    val xs = this.decimal64s
    val zs = this.intResults
    var i = 0
    while (i < zs.length) {
      zs(i) = Decimal64Utils.toInt(Decimal64.toUnderlying(xs(i)))
      i += 1
    }
    zs
  }

  @Benchmark
  def javaBigDecimal(): Array[Int] = {
    val xs = this.javaBigDecimals
    val zs = this.intResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).max(javaBigDecimalMinInt).min(javaBigDecimalMaxInt).intValue
      i += 1
    }
    zs
  }

  @Benchmark
  def primitiveDouble(): Array[Int] = {
    val xs = this.doubles
    val zs = this.intResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).toInt
      i += 1
    }
    zs
  }
}
