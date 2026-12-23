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

package com.github.plokhotnyuk.jsoniter_scala.benchmark

import com.github.plokhotnyuk.jsoniter_scala.decimal64.Decimal64

class Decimal64OperationsSpec extends BenchmarkSpecBase {
  "Decimal64Operations" should {
    "calculate the same numbers by all implementations" in {
      for {
        digits <- Seq(4, 8, 16)
        trailingZeros <- Seq(0, 1, 2, 4, 8) if trailingZeros < digits
      } {
        val b = new Decimal64Operations
        b.digits = digits
        b.trailingZeros = trailingZeros
        b.setup()
        val n = new Decimal64Numbers
        n.setup(b)
        val s = new Decimal64Strings
        s.setup(b)
        (b.xs ++ b.ys).forall(x => canonize(x) == x) shouldBe (trailingZeros == 0)
        b.bigDecimals.forall(x => x.precision == digits && x.precision - x.stripTrailingZeros.precision == trailingZeros) shouldBe true
        b.addDecimal64().clone() shouldBe b.addDFP().map(canonize)
        b.multiplyDecimal64().clone() shouldBe b.multiplyDFP().map(canonize)
        b.divideDecimal64().clone() shouldBe b.divideDFP().map(canonize)
        b.fmaDecimal64().clone() shouldBe b.fmaDFP().map(canonize)
        b.roundDecimal64().clone() shouldBe b.roundDFP().map(canonize)
        b.addBigDecimal().map(fromBigDecimal) shouldBe b.addDecimal64()
        b.multiplyBigDecimal().map(fromBigDecimal) shouldBe b.multiplyDecimal64()
        b.divideBigDecimal().map(fromBigDecimal) shouldBe b.divideDecimal64()
        b.remainderBigDecimal().map(fromBigDecimal) shouldBe b.remainderDecimal64()
        b.fmaBigDecimal().map(fromBigDecimal) shouldBe b.fmaDecimal64()
        b.roundBigDecimal().map(fromBigDecimal) shouldBe b.roundDecimal64()
        b.minDecimal64().clone() shouldBe b.minDFP().map(canonize)
        b.maxDecimal64().clone() shouldBe b.maxDFP().map(canonize)
        b.minBigDecimal().map(fromBigDecimal) shouldBe b.minDecimal64()
        b.maxBigDecimal().map(fromBigDecimal) shouldBe b.maxDecimal64()
        b.clampBigDecimal().map(fromBigDecimal) shouldBe b.clampDecimal64()
        b.toIntExactDecimal64(n).clone() shouldBe n.ints
        b.toIntExactBigDecimal(n).clone() shouldBe n.ints
        b.toLongExactDecimal64(n).clone() shouldBe n.longs
        b.toLongExactBigDecimal(n).clone() shouldBe n.longs
        b.fromStringDecimal64(s).clone() shouldBe b.xs
        b.fromStringDFP(s).map(canonize) shouldBe b.xs.map(canonize)
        b.fromStringBigDecimal(s).toSeq shouldBe b.bigDecimals.toSeq
        b.toPlainStringDecimal64(s).toSeq shouldBe b.toPlainStringBigDecimal(s).toSeq
        b.toPlainStringDFP(s).map(_.contains('E')).toSet shouldBe Set(false)
        b.toPlainStringDFP(s).map(new java.math.BigDecimal(_).stripTrailingZeros).toSeq shouldBe b.bigDecimals.map(_.stripTrailingZeros).toSeq
        b.toScientificStringDecimal64(s).map(new java.math.BigDecimal(_)).toSeq shouldBe b.bigDecimals.toSeq
        b.toScientificStringDFP(s).map(new java.math.BigDecimal(_).stripTrailingZeros).toSeq shouldBe b.bigDecimals.map(_.stripTrailingZeros).toSeq
        b.compareToBigDecimal().clone() shouldBe b.compareToDecimal64()
        b.lessBigDecimal().clone() shouldBe b.lessDecimal64()
        b.equalBigDecimal().clone() shouldBe b.equalDecimal64()
        b.compareToDecimal64().map(x => Integer.signum(x)) shouldBe b.compareToDFP().map(x => Integer.signum(x))
        b.lessDecimal64().clone() shouldBe b.lessDFP()
        b.equalDecimal64().clone() shouldBe b.equalDFP()
        b.canonizeDecimal64().clone() shouldBe b.bigDecimals.map(x => Decimal64.toUnderlying(Decimal64.fromBigDecimal(x.stripTrailingZeros)))
        b.canonizeDFP().clone() shouldBe b.canonizeDecimal64()
        b.toBigDecimalDecimal64().toSeq shouldBe b.bigDecimals.toSeq
        b.toBigDecimalDFP().map(_.stripTrailingZeros).toSeq shouldBe b.bigDecimals.map(_.stripTrailingZeros).toSeq
        b.fromBigDecimalDecimal64().clone() shouldBe b.xs
        b.fromBigDecimalDFP().map(canonize) shouldBe b.xs.map(canonize)
        b.fromIntDecimal64(n).map(canonize) shouldBe b.fromIntDFP(n).map(canonize)
        b.fromLongDecimal64(n).map(canonize) shouldBe b.fromLongDFP(n).map(canonize)
        b.fromDoubleDecimal64(n).clone() shouldBe n.doubles.map(x => fromBigDecimal(new java.math.BigDecimal(x)))
        b.toIntDecimal64().clone() shouldBe b.bigDecimals.map(x => BigDecimal(x).toBigInt.max(Int.MinValue).min(Int.MaxValue).toInt)
        b.toLongDecimal64().clone() shouldBe b.bigDecimals.map(x => BigDecimal(x).toBigInt.max(Long.MinValue).min(Long.MaxValue).toLong)
        b.toDoubleDecimal64(n).clone() shouldBe b.bigDecimals.map(_.toString.toDouble)
      }
    }
  }

  private def fromBigDecimal(x: java.math.BigDecimal): Long = canonize(Decimal64.toUnderlying(Decimal64.fromBigDecimal(x)))

  private def canonize(x: Long): Long = Decimal64.toUnderlying(Decimal64.fromUnderlying(x).canonize)
}
