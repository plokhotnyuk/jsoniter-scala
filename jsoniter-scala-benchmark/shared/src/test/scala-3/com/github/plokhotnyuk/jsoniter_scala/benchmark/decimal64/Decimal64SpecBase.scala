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

import com.github.plokhotnyuk.jsoniter_scala.benchmark.BenchmarkSpecBase
import com.github.plokhotnyuk.jsoniter_scala.decimal64.Decimal64
import org.scalatest.Assertion
import java.math.{BigDecimal => JavaBigDecimal, BigInteger}

abstract class Decimal64SpecBase extends BenchmarkSpecBase {
  /** Runs checks for different numbers of digits and trailing zeros in operands. */
  def checkAll[A <: Decimal64Benchmark](newBenchmark: => A)(check: A => Unit): Unit =
    for {
      digits <- Seq(4, 8, 16)
      trailingZeros <- Seq(0, 1, 2, 4, 8) if trailingZeros < digits
    } {
      val b = newBenchmark
      b.digits = digits
      b.trailingZeros = trailingZeros
      b.setup()
      b.javaBigDecimals.forall { x =>
        x.precision == digits && digits - x.stripTrailingZeros.precision == trailingZeros
      } shouldBe true
      check(b)
    }

  /** Returns bits of canonized values to be stricter than the numeric equality of `Decimal64.equals`. */
  def bits(xs: Array[Decimal64]): Seq[Long] = xs.toSeq.map(x => Decimal64.toUnderlying(x.canonize))

  def bits(xs: Array[BigDecimal]): Seq[Long] = bits(xs.map(_.bigDecimal))

  def bits(xs: Array[JavaBigDecimal]): Seq[Long] = bits(xs.map(x => Decimal64.fromBigDecimalExact(x)))

  def bits(xs: Array[BigInt], scale: Int): Seq[Long] = bits(xs.map(_.bigInteger), scale)

  def bits(xs: Array[BigInteger], scale: Int): Seq[Long] = bits(xs.map(x => new JavaBigDecimal(x, scale)))

  /** Checks that results are near to expected values with the provided absolute errors for each of them. */
  def checkDoubles(actual: Array[Double], expected: Array[JavaBigDecimal])(maxError: Int => Double): Assertion = {
    actual.length shouldBe expected.length
    actual.indices.filterNot { i =>
      new JavaBigDecimal(actual(i)).subtract(expected(i)).abs.doubleValue <= maxError(i)
    } shouldBe empty
  }

  def checkDoubles(actual: Array[Double], expected: Array[Decimal64]): Assertion = {
    val xs = expected.map(_.toBigDecimal)
    checkDoubles(actual, xs)(i => Math.abs(xs(i).doubleValue) * 1e-15)
  }
}
