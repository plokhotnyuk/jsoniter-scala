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

import com.github.plokhotnyuk.jsoniter_scala.benchmark.CommonParams
import com.github.plokhotnyuk.jsoniter_scala.decimal64.Decimal64
import org.openjdk.jmh.annotations.{Param, Setup}
import java.math.{BigDecimal => JavaBigDecimal, BigInteger, MathContext}
import java.util.SplittableRandom

/**
 * Operands and results for benchmarks that compare `Decimal64` with other numeric types and the DFP library.
 *
 * All types hold the same values (the nearest ones for `Double`). `BigInt` and `BigInteger` emulate decimal numbers as
 * fixed-point ones with `BigIntegers.scale` fractional digits. Results are rounded to 16 digits using the half-even mode, except
 * for `Double` that uses its own precision.
 *
 * All `Decimal64` values are canonized, so have no trailing zeros, while DFP, `BigDecimal`, and `java.math.BigDecimal` can
 * keep trailing zeros in results.
 *
 * Use `size` that is greater than 10000 for JVMs to avoid memorizing of values by branch predictors.
 */
abstract class Decimal64Benchmark extends CommonParams {
  var bigDecimals: Array[BigDecimal] = _
  var bigDecimals2: Array[BigDecimal] = _
  var bigDecimals3: Array[BigDecimal] = _
  var bigDecimalResults: Array[BigDecimal] = _
  var bigInts: Array[BigInt] = _
  var bigInts2: Array[BigInt] = _
  var bigInts3: Array[BigInt] = _
  var bigIntResults: Array[BigInt] = _
  var bigIntegers: Array[BigInteger] = _
  var bigIntegers2: Array[BigInteger] = _
  var bigIntegers3: Array[BigInteger] = _
  var bigIntegerResults: Array[BigInteger] = _
  var decimal64s: Array[Decimal64] = _
  var decimal64s2: Array[Decimal64] = _
  var decimal64s3: Array[Decimal64] = _
  var decimal64Results: Array[Decimal64] = _
  // The same arrays as `decimal64s*`, but typed as packed bits that are accepted by DFP, which returns them in `longResults`
  var dfps: Array[Long] = _
  var dfps2: Array[Long] = _
  var dfps3: Array[Long] = _
  var doubles: Array[Double] = _
  var doubles2: Array[Double] = _
  var doubles3: Array[Double] = _
  var doubleResults: Array[Double] = _
  var javaBigDecimals: Array[JavaBigDecimal] = _
  var javaBigDecimals2: Array[JavaBigDecimal] = _
  var javaBigDecimals3: Array[JavaBigDecimal] = _
  var javaBigDecimalResults: Array[JavaBigDecimal] = _
  var scales: Array[Int] = _ // to round the first operands
  var booleanResults: Array[Boolean] = _
  var intResults: Array[Int] = _
  var longResults: Array[Long] = _
  @Param(Array("1", "10", "100", "1000", "10000", "100000", "1000000"))
  var size: Int = 512
  // Number of digits in mantissas from 1 to 16, the last one is not zero
  @Param(Array("16"))
  var digits: Int = 16

  @Setup
  def setup(): Unit = {
    require(digits > 0 && digits <= 16, "illegal `digits`")
    val rnd = new SplittableRandom(42)
    val min = BigInteger.TEN.pow(digits - 1).longValue

    def values(): Array[JavaBigDecimal] = Array.fill(size) {
      var m = rnd.nextLong(min, min * 10)
      if (m % 10 == 0) m += 1
      JavaBigDecimal.valueOf(if (rnd.nextBoolean()) -m else m, rnd.nextInt(-32, 33)) // regular exponents
    }

    javaBigDecimals = values()
    javaBigDecimals2 = values()
    javaBigDecimals3 = values()
    scales = javaBigDecimals.map(x => x.scale - (if (digits > 1) rnd.nextInt(1, digits) else 0))
    bigDecimals = toBigDecimals(javaBigDecimals)
    bigDecimals2 = toBigDecimals(javaBigDecimals2)
    bigDecimals3 = toBigDecimals(javaBigDecimals3)
    bigIntegers = toBigIntegers(javaBigDecimals)
    bigIntegers2 = toBigIntegers(javaBigDecimals2)
    bigIntegers3 = toBigIntegers(javaBigDecimals3)
    bigInts = bigIntegers.map(x => BigInt(x))
    bigInts2 = bigIntegers2.map(x => BigInt(x))
    bigInts3 = bigIntegers3.map(x => BigInt(x))
    decimal64s = toDecimal64s(javaBigDecimals)
    decimal64s2 = toDecimal64s(javaBigDecimals2)
    decimal64s3 = toDecimal64s(javaBigDecimals3)
    doubles = javaBigDecimals.map(_.doubleValue)
    doubles2 = javaBigDecimals2.map(_.doubleValue)
    doubles3 = javaBigDecimals3.map(_.doubleValue)
    bigDecimalResults = new Array[BigDecimal](size)
    bigIntResults = new Array[BigInt](size)
    bigIntegerResults = new Array[BigInteger](size)
    decimal64Results = new Array[Decimal64](size)
    doubleResults = new Array[Double](size)
    javaBigDecimalResults = new Array[JavaBigDecimal](size)
    booleanResults = new Array[Boolean](size)
    intResults = new Array[Int](size)
    longResults = new Array[Long](size)
    setupOperands()
    dfps = decimal64s.asInstanceOf[Array[Long]]
    dfps2 = decimal64s2.asInstanceOf[Array[Long]]
    dfps3 = decimal64s3.asInstanceOf[Array[Long]]
  }

  // Is overridden to prepare other operands only for benchmarks that use them, so JIT profiles of others are not affected
  protected def setupOperands(): Unit = ()

  protected def toBigDecimals(xs: Array[JavaBigDecimal]): Array[BigDecimal] =
    xs.map(x => new BigDecimal(x, MathContext.DECIMAL64))

  protected def toBigIntegers(xs: Array[JavaBigDecimal]): Array[BigInteger] =
    xs.map(_.setScale(BigIntegers.scale).unscaledValue)

  protected def toDecimal64s(xs: Array[JavaBigDecimal]): Array[Decimal64] = xs.map(x => Decimal64.fromBigDecimalExact(x))
}
