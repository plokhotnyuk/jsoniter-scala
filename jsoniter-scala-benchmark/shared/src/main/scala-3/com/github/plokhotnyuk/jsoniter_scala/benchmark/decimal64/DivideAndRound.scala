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
import java.math.{BigDecimal => JavaBigDecimal, BigInteger, MathContext, RoundingMode}
import java.util.SplittableRandom

/**
 * Keeps from 1 to `digits` digits of each quotient. Results of `dfp` are rounded twice.
 */
class DivideAndRound extends Decimal64Benchmark {
  var resultScales: Array[Int] = _

  override protected def setupOperands(): Unit = {
    val rnd = new SplittableRandom(42)
    resultScales = Array.tabulate(size) { i =>
      val z = javaBigDecimals(i).divide(javaBigDecimals2(i), MathContext.DECIMAL64)
      z.scale - z.precision + rnd.nextInt(1, digits + 1)
    }
  }

  @Benchmark
  def bigDecimal(): Array[BigDecimal] = {
    val xs = this.bigDecimals
    val ys = this.bigDecimals2
    val scales = this.resultScales
    val zs = this.bigDecimalResults
    var i = 0
    while (i < zs.length) {
      zs(i) = new BigDecimal(xs(i).bigDecimal.divide(ys(i).bigDecimal, scales(i), RoundingMode.HALF_EVEN), MathContext.DECIMAL64)
      i += 1
    }
    zs
  }

  @Benchmark
  def bigInt(): Array[BigInt] = {
    val xs = this.bigInts
    val ys = this.bigInts2
    val scales = this.resultScales
    val zs = this.bigIntResults
    var i = 0
    while (i < zs.length) {
      zs(i) = BigInts.dropDigits(BigInts.quotient(xs(i), ys(i)), BigIntegers.quotientScale - scales(i))
      i += 1
    }
    zs
  }

  @Benchmark
  def bigInteger(): Array[BigInteger] = {
    val xs = this.bigIntegers
    val ys = this.bigIntegers2
    val scales = this.resultScales
    val zs = this.bigIntegerResults
    var i = 0
    while (i < zs.length) {
      zs(i) = BigIntegers.dropDigits(BigIntegers.quotient(xs(i), ys(i)), BigIntegers.quotientScale - scales(i))
      i += 1
    }
    zs
  }

  @Benchmark
  def decimal64(): Array[Decimal64] = {
    val xs = this.decimal64s
    val ys = this.decimal64s2
    val scales = this.resultScales
    val zs = this.decimal64Results
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).divide(ys(i), scales(i), RoundingMode.HALF_EVEN)
      i += 1
    }
    zs
  }

  @Benchmark
  @Platforms(Array(Platform.JVM))
  def dfp(): Array[Decimal64] = {
    val xs = this.decimal64s
    val ys = this.decimal64s2
    val scales = this.resultScales
    val zs = this.decimal64Results
    var i = 0
    while (i < zs.length) {
      zs(i) = {
        val z = Decimal64Utils.divide(Decimal64.toUnderlying(xs(i)), Decimal64.toUnderlying(ys(i)))
        Decimal64.fromUnderlying(Decimal64Utils.round(z, scales(i), RoundingMode.HALF_EVEN))
      }
      i += 1
    }
    zs
  }

  @Benchmark
  def javaBigDecimal(): Array[JavaBigDecimal] = {
    val xs = this.javaBigDecimals
    val ys = this.javaBigDecimals2
    val scales = this.resultScales
    val zs = this.javaBigDecimalResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).divide(ys(i), scales(i), RoundingMode.HALF_EVEN)
      i += 1
    }
    zs
  }
}
