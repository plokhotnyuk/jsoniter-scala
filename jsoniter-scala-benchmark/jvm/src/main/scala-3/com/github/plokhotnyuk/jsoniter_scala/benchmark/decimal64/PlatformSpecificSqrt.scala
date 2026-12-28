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

import org.openjdk.jmh.annotations.Benchmark
import java.math.{BigDecimal => JavaBigDecimal, BigInteger, MathContext}

abstract class PlatformSpecificSqrt extends Decimal64Benchmark {
  @Benchmark
  def bigDecimal(): Array[BigDecimal] = {
    val xs = this.bigDecimals2
    val zs = this.bigDecimalResults
    var i = 0
    while (i < zs.length) {
      zs(i) = new BigDecimal(xs(i).bigDecimal.sqrt(MathContext.DECIMAL64), MathContext.DECIMAL64)
      i += 1
    }
    zs
  }

  @Benchmark
  def bigInt(): Array[BigInt] = {
    val xs = this.bigInts2
    val zs = this.bigIntResults
    var i = 0
    while (i < zs.length) {
      zs(i) = BigInt(PlatformSpecificSqrt.sqrt(xs(i).bigInteger))
      i += 1
    }
    zs
  }

  @Benchmark
  def bigInteger(): Array[BigInteger] = {
    val xs = this.bigIntegers2
    val zs = this.bigIntegerResults
    var i = 0
    while (i < zs.length) {
      zs(i) = PlatformSpecificSqrt.sqrt(xs(i))
      i += 1
    }
    zs
  }

  @Benchmark
  def javaBigDecimal(): Array[JavaBigDecimal] = {
    val xs = this.javaBigDecimals2
    val zs = this.javaBigDecimalResults
    var i = 0
    while (i < zs.length) {
      zs(i) = xs(i).sqrt(MathContext.DECIMAL64)
      i += 1
    }
    zs
  }
}

object PlatformSpecificSqrt {
  final val rootScale = 34 // is enough to have at least 18 digits in square roots of operands
  private val pow10 = BigIntegers.pow10(rootScale * 2 - BigIntegers.scale)

  /** Returns the square root that is rounded to 16 digits and has `rootScale` fractional digits. */
  def sqrt(x: BigInteger): BigInteger = {
    val rootAndRemainder = x.multiply(pow10).sqrtAndRemainder
    var root = rootAndRemainder(0)
    // The lowest bit is set to distinguish inexact roots from middles
    if (rootAndRemainder(1).signum != 0) root = root.setBit(0)
    BigIntegers.round(root)
  }
}
