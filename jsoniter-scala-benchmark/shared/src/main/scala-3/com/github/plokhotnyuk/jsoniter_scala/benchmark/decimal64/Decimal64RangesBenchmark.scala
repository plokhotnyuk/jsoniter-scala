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

abstract class Decimal64RangesBenchmark extends Decimal64Benchmark { // with ordered pairs of the second and third operands
  var minBigDecimals: Array[BigDecimal] = _
  var maxBigDecimals: Array[BigDecimal] = _
  var minBigInts: Array[BigInt] = _
  var maxBigInts: Array[BigInt] = _
  var minBigIntegers: Array[BigInteger] = _
  var maxBigIntegers: Array[BigInteger] = _
  var minDecimal64s: Array[Decimal64] = _
  var maxDecimal64s: Array[Decimal64] = _
  var minDoubles: Array[Double] = _
  var maxDoubles: Array[Double] = _
  var minJavaBigDecimals: Array[JavaBigDecimal] = _
  var maxJavaBigDecimals: Array[JavaBigDecimal] = _

  override protected def setupOperands(): Unit = {
    minJavaBigDecimals = Array.tabulate(size)(i => javaBigDecimals2(i).min(javaBigDecimals3(i)))
    maxJavaBigDecimals = Array.tabulate(size)(i => javaBigDecimals2(i).max(javaBigDecimals3(i)))
    minBigDecimals = toBigDecimals(minJavaBigDecimals)
    maxBigDecimals = toBigDecimals(maxJavaBigDecimals)
    minBigIntegers = toBigIntegers(minJavaBigDecimals)
    maxBigIntegers = toBigIntegers(maxJavaBigDecimals)
    minBigInts = minBigIntegers.map(x => BigInt(x))
    maxBigInts = maxBigIntegers.map(x => BigInt(x))
    minDecimal64s = toDecimal64s(minJavaBigDecimals)
    maxDecimal64s = toDecimal64s(maxJavaBigDecimals)
    minDoubles = minJavaBigDecimals.map(_.doubleValue)
    maxDoubles = maxJavaBigDecimals.map(_.doubleValue)
  }
}
