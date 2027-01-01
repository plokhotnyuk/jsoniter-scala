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
import java.math.RoundingMode

class DFPSpec extends Decimal64SpecBase {
  /** Canonizes packed bits because DFP can keep trailing zeros in results. */
  def canonizedBits(xs: Array[Long]): Seq[Long] = bits(xs.map(x => Decimal64.fromUnderlying(x)))

  "DFP" should {
    "return the same numbers as Decimal64" in {
      checkAll(new Add)(b => canonizedBits(b.dfp()) shouldBe bits(b.decimal64()))
      checkAll(new Subtract)(b => canonizedBits(b.dfp()) shouldBe bits(b.decimal64()))
      checkAll(new Multiply)(b => canonizedBits(b.dfp()) shouldBe bits(b.decimal64()))
      checkAll(new Divide)(b => canonizedBits(b.dfp()) shouldBe bits(b.decimal64()))
      checkAll(new Fma)(b => canonizedBits(b.dfp()) shouldBe bits(b.decimal64()))
      checkAll(new Total)(b => canonizedBits(Array(b.dfp())) shouldBe Seq(b.decimal64()))
      checkAll(new Round)(b => canonizedBits(b.dfp()) shouldBe bits(b.decimal64()))
      checkAll(new RoundTo)(b => canonizedBits(b.dfp()) shouldBe bits(b.decimal64()))
      checkAll(new Min)(b => canonizedBits(b.dfp()) shouldBe bits(b.decimal64()))
      checkAll(new Max)(b => canonizedBits(b.dfp()) shouldBe bits(b.decimal64()))
      checkAll(new FromBigDecimal)(b => canonizedBits(b.dfp()) shouldBe bits(b.decimal64()))
      checkAll(new FromDouble)(b => canonizedBits(b.dfp()) shouldBe bits(b.decimal64()))
      checkAll(new FromDoubleLiteral)(b => canonizedBits(b.dfp()) shouldBe bits(b.decimal64()))
      checkAll(new FromFloat)(b => canonizedBits(b.dfp()) shouldBe bits(b.decimal64()))
      checkAll(new FromInt)(b => canonizedBits(b.dfp()) shouldBe bits(b.decimal64()))
      checkAll(new FromLong)(b => canonizedBits(b.dfp()) shouldBe bits(b.decimal64()))
      checkAll(new FromString)(b => canonizedBits(b.dfp()) shouldBe bits(b.decimal64()))
      checkAll(new ToBigDecimal)(b => bits(b.dfp()) shouldBe bits(b.javaBigDecimals))
      checkAll(new ToFloat)(b => b.dfp().toSeq shouldBe b.decimal64().toSeq)
    }
    "return the same numbers as Decimal64 when results are rounded twice" in {
      checkAll(new MultiplyAndRound) { b =>
        canonizedBits(b.dfp()) shouldBe bits(Array.tabulate(b.size)(i => (b.decimal64s(i) * b.decimal64s2(i)).round(b.resultScales(i), RoundingMode.HALF_EVEN)))
      }
      checkAll(new DivideAndRound) { b =>
        canonizedBits(b.dfp()) shouldBe bits(Array.tabulate(b.size)(i => (b.decimal64s(i) / b.decimal64s2(i)).round(b.resultScales(i), RoundingMode.HALF_EVEN)))
      }
    }
    "return the same results of comparison as Decimal64" in {
      checkAll(new CompareTo)(b => b.dfp().toSeq.map(x => Integer.signum(x)) shouldBe b.decimal64().toSeq.map(x => Integer.signum(x)))
      checkAll(new Less)(b => b.dfp().toSeq shouldBe b.decimal64().toSeq)
      checkAll(new Equal)(b => b.dfp().toSeq shouldBe b.decimal64().toSeq)
    }
    "serialize to strings with the same numbers as Decimal64" in {
      checkAll(new ToPlainString) { b =>
        b.dfp().exists(_.contains('E')) shouldBe false
        bits(b.dfp().map(x => new java.math.BigDecimal(x))) shouldBe bits(b.javaBigDecimals)
      }
      checkAll(new ToScientificString)(b => bits(b.dfp().map(x => new java.math.BigDecimal(x))) shouldBe bits(b.javaBigDecimals))
    }
  }
}
