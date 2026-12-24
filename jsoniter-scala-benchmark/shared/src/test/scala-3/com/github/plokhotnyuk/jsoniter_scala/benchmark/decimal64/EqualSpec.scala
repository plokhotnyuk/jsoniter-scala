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

class EqualSpec extends Decimal64SpecBase {
  "Equal" should {
    "return the same results for all types" in {
      checkAll(new Equal) { b =>
        val expected = b.javaBigDecimals.toSeq.zip(b.javaBigDecimals2).map { case (x, y) => x.compareTo(y) == 0 }
        b.bigDecimal().toSeq shouldBe expected
        b.bigInt().toSeq shouldBe expected
        b.bigInteger().toSeq shouldBe expected
        b.decimal64().toSeq shouldBe expected
        b.javaBigDecimal().toSeq shouldBe expected
        b.primitiveDouble().toSeq shouldBe expected
        b.decimal64s2 = b.decimal64s
        b.bigDecimals2 = b.bigDecimals
        b.bigInts2 = b.bigInts
        b.bigIntegers2 = b.bigIntegers
        b.doubles2 = b.doubles
        b.javaBigDecimals2 = b.javaBigDecimals
        b.bigDecimal().toSeq.distinct shouldBe Seq(true)
        b.bigInt().toSeq.distinct shouldBe Seq(true)
        b.bigInteger().toSeq.distinct shouldBe Seq(true)
        b.decimal64().toSeq.distinct shouldBe Seq(true)
        b.primitiveDouble().toSeq.distinct shouldBe Seq(true)
        b.javaBigDecimal().toSeq.distinct shouldBe Seq(true)
      }
    }
  }
}
