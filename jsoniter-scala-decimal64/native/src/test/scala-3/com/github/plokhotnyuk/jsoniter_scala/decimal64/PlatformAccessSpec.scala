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

class PlatformAccessSpec extends AnyWordSpec with Matchers {
  "PlatformAccess" should {
    "create strings without copying of their bytes" in {
      val bs = Array[Byte](49, 46, 53)
      val s = PlatformAccess.newLatin1String(bs)
      s shouldBe "1.5"
      s.hashCode shouldBe "1.5".hashCode
      PlatformAccess.latin1Bytes(s) should be theSameInstanceAs bs
      PlatformAccess.newLatin1String(new Array[Byte](0)) shouldBe ""
    }
    "never share bytes of created strings" in {
      val results = Seq("1.5", "-12345.67890123456", "1E-398").flatMap { s =>
        val x = Decimal64.fromString(s)
        Seq(x.toPlainString, x.toScientificString, d64"$x%.2f", d64"$x%.2e", d64"$x", x.toPlainString, d64"$x%.2f", d64"$x%.2e")
      }
      results.map(PlatformAccess.latin1Bytes).combinations(2)
        .foreach(as => as.head should not be theSameInstanceAs(as.last))
    }
  }
}
