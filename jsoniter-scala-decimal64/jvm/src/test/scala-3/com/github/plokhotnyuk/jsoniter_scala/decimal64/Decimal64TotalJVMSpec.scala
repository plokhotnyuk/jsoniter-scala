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

package com.github.plokhotnyuk.jsoniter_scala.decimal64

import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec

class Decimal64TotalJVMSpec extends AnyWordSpec with Matchers {
  "Decimal64" should {
    "calculate totals of iterators that have more than 2^31 numbers" in { // is too slow for other platforms
      val first = Iterator(Decimal64.fromLong(9999999999999999L), Decimal64.fromString("0.5"), Decimal64.fromLong(-9999999999999999L))
      val ones: Iterator[Decimal64] = new Iterator[Decimal64] {
        private var i = 0L

        def hasNext: Boolean = i < 2147483700L

        def next(): Decimal64 = {
          i += 1L
          Decimal64.One
        }
      }
      (first ++ ones).total shouldBe Decimal64.fromLong(2147483701L) // the 2nd sum is rounded to 10^16
    }
  }
}
