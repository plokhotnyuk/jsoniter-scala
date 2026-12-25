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

class FormatScientificSpec extends Decimal64SpecBase {
  "FormatScientific" should {
    "return the same results for all types" in {
      checkAll(new FormatScientific) { b =>
        val expected = b.javaBigDecimal().toSeq.map(fixExponent)
        b.bigDecimal().toSeq.map(fixExponent) shouldBe expected
        b.decimal64().toSeq shouldBe expected
        b.primitiveDouble().length shouldBe expected.length // can be rounded in another way
      }
    }
  }

  // JDKs print one digit of the exponent instead of two ones for `BigDecimal` integers that have 10 digits
  private[this] def fixExponent(s: String): String =
    if (s.endsWith("e+9")) s.dropRight(1) + "09"
    else s
}
