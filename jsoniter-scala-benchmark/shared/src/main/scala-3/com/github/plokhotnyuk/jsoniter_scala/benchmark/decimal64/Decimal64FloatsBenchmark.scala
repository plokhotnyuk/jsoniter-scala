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

import java.math.{BigDecimal => JavaBigDecimal}
import java.util.SplittableRandom

/**
 * Replaces the first operands by values that don't overflow `Float`.
 */
abstract class Decimal64FloatsBenchmark extends Decimal64Benchmark {
  var floats: Array[Float] = _
  var floatResults: Array[Float] = _

  override protected def setupOperands(): Unit = {
    val rnd = new SplittableRandom(42)
    javaBigDecimals = javaBigDecimals.map(x => new JavaBigDecimal(x.unscaledValue, rnd.nextInt(digits - 38, 33)))
    bigDecimals = toBigDecimals(javaBigDecimals)
    bigIntegers = toBigIntegers(javaBigDecimals)
    bigInts = bigIntegers.map(x => BigInt(x))
    decimal64s = toDecimal64s(javaBigDecimals)
    floats = javaBigDecimals.map(_.floatValue)
    floatResults = new Array[Float](size)
  }
}
