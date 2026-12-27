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
 * Rounds each value to a multiple of its tick, that is 1, 2, 5, or 25 units of the last digit after dropping from 1 to
 * `digits - 1` digits. Results of `primitiveDouble` can be rounded to another side when values are close to the middle between
 * adjacent multiples.
 */
class RoundTo extends Decimal64Benchmark {
  // Replaces the second operands by ticks
  override protected def setupOperands(): Unit = {
    val rnd = new SplittableRandom(42)
    val units = Array(1L, 2L, 5L, 25L)
    javaBigDecimals2 = scales.map(scale => JavaBigDecimal.valueOf(units(rnd.nextInt(units.length)), scale))
    bigDecimals2 = toBigDecimals(javaBigDecimals2)
    bigIntegers2 = toBigIntegers(javaBigDecimals2)
    bigInts2 = bigIntegers2.map(x => BigInt(x))
    decimal64s2 = toDecimal64s(javaBigDecimals2)
    doubles2 = javaBigDecimals2.map(_.doubleValue)
  }

  @Benchmark
  def bigDecimal(): Array[BigDecimal] = {
    val xs = this.bigDecimals
    val ticks = this.bigDecimals2
    val zs = this.bigDecimalResults
    var i = 0
    while (i < zs.length) {
      zs(i) = {
        val tick = ticks(i).bigDecimal
        new BigDecimal(xs(i).bigDecimal.divide(tick, 0, RoundingMode.HALF_EVEN).multiply(tick), MathContext.DECIMAL64)
      }
      i += 1
    }
    zs
  }

  @Benchmark
  def bigInt(): Array[BigInt] = {
    val xs = this.bigInts
    val ticks = this.bigInts2
    val zs = this.bigIntResults
    var i = 0
    while (i < zs.length) {
      zs(i) = BigInts.roundTo(xs(i), ticks(i))
      i += 1
    }
    zs
  }

  @Benchmark
  def bigInteger(): Array[BigInteger] = {
    val xs = this.bigIntegers
    val ticks = this.bigIntegers2
    val zs = this.bigIntegerResults
    var i = 0
    while (i < zs.length) {
      zs(i) = BigIntegers.roundTo(xs(i), ticks(i))
      i += 1
    }
    zs
  }

  @Benchmark
  def decimal64(): Array[Decimal64] = {
    val xs = this.decimal64s
    val ticks = this.decimal64s2
    val zs = this.decimal64Results
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).roundTo(ticks(i), RoundingMode.HALF_EVEN)
      i += 1
    }
    zs
  }

  @Benchmark
  @Platforms(Array(Platform.JVM))
  def dfp(): Array[Decimal64] = {
    val xs = this.decimal64s
    val ticks = this.decimal64s2
    val zs = this.decimal64Results
    var i = 0
    while (i < zs.length) {
      zs(i) = {
        val x = Decimal64.toUnderlying(xs(i))
        val tick = Decimal64.toUnderlying(ticks(i))
        // A single call is more efficient, but isn't exact: it rounds the quotient to 16 digits and then to an integer, so gives
        // 93765914604457 instead of 93765914604457.5 for 93765914604457.27 and 0.5. The difference is exact, so rounding it to
        // the same tick gives the correction: 0 or one tick
        val z = Decimal64Utils.roundToNearestTiesToEven(x, tick)
        val correction = Decimal64Utils.roundToNearestTiesToEven(Decimal64Utils.subtract(x, z), tick)
        Decimal64.fromUnderlying(Decimal64Utils.add(z, correction))
      }
      i += 1
    }
    zs
  }

  @Benchmark
  def javaBigDecimal(): Array[JavaBigDecimal] = {
    val xs = this.javaBigDecimals
    val ticks = this.javaBigDecimals2
    val zs = this.javaBigDecimalResults
    var i = 0
    while (i < zs.length) {
      zs(i) = {
        val tick = ticks(i)
        xs(i).divide(tick, 0, RoundingMode.HALF_EVEN).multiply(tick)
      }
      i += 1
    }
    zs
  }

  @Benchmark
  def primitiveDouble(): Array[Double] = {
    val xs = this.doubles
    val ticks = this.doubles2
    val zs = this.doubleResults
    var i = 0
    while (i < zs.length) {
      zs(i) = {
        val tick = ticks(i)
        Math.rint(xs(i) / tick) * tick
      }
      i += 1
    }
    zs
  }
}
