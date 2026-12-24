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

import com.github.plokhotnyuk.jsoniter_scala.decimal64.Decimal64
import java.math.{BigDecimal => JavaBigDecimal, BigInteger}
import java.util.SplittableRandom

abstract class Decimal64NumbersBenchmark extends Decimal64Benchmark {
  var ints: Array[Int] = _ // up to 9 digits
  var longs: Array[Long] = _ // up to 16 digits
  // The same values as in `ints` and `longs` with up to 4 fractional zeros
  var exactBigDecimalInts: Array[BigDecimal] = _
  var exactBigDecimalLongs: Array[BigDecimal] = _
  var exactBigIntInts: Array[BigInt] = _
  var exactBigIntLongs: Array[BigInt] = _
  var exactBigIntegerInts: Array[BigInteger] = _
  var exactBigIntegerLongs: Array[BigInteger] = _
  var exactDecimal64Ints: Array[Decimal64] = _
  var exactDecimal64Longs: Array[Decimal64] = _
  var exactDoubleInts: Array[Double] = _
  var exactJavaBigDecimalInts: Array[JavaBigDecimal] = _
  var exactJavaBigDecimalLongs: Array[JavaBigDecimal] = _

  override protected def setupOperands(): Unit = {
    longs = javaBigDecimals.map(_.unscaledValue.longValue)
    ints = longs.map(x => (x % 1000000000L).toInt)
    val rnd = new SplittableRandom(42)

    def withZeros(x: Long): JavaBigDecimal = {
      val y = JavaBigDecimal.valueOf(x)
      y.setScale(Math.min(rnd.nextInt(0, 5), 16 - y.precision))
    }

    exactJavaBigDecimalInts = ints.map(x => withZeros(x.toLong))
    exactJavaBigDecimalLongs = longs.map(withZeros)
    exactBigDecimalInts = toBigDecimals(exactJavaBigDecimalInts)
    exactBigDecimalLongs = toBigDecimals(exactJavaBigDecimalLongs)
    exactBigIntegerInts = toBigIntegers(exactJavaBigDecimalInts)
    exactBigIntegerLongs = toBigIntegers(exactJavaBigDecimalLongs)
    exactBigIntInts = exactBigIntegerInts.map(x => BigInt(x))
    exactBigIntLongs = exactBigIntegerLongs.map(x => BigInt(x))
    exactDecimal64Ints = toDecimal64s(exactJavaBigDecimalInts)
    exactDecimal64Longs = toDecimal64s(exactJavaBigDecimalLongs)
    exactDoubleInts = ints.map(_.toDouble)
  }
}
