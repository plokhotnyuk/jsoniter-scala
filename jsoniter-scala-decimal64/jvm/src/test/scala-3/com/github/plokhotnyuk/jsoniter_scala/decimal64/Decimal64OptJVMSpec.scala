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

import com.github.plokhotnyuk.jsoniter_scala.opt._
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import java.nio.charset.StandardCharsets.ISO_8859_1

class OptNumbers(val m: Opt[Decimal64], val u: Opt[Decimal64Of["price"]]) {
  def isSame(x: Opt[Decimal64]): Boolean = m === x

  def sum(x: Decimal64): Opt[Decimal64] = m.map(_ + x).filter(_ > x)
}

class Decimal64OptJVMSpec extends AnyWordSpec with Matchers {
  "Opt" should {
    "store numbers without boxing" in {
      classOf[OptNumbers].getDeclaredFields.map(x => (x.getName, x.getType.getName)).toSet shouldBe Set(("m", "long"), ("u", "long"))
      classOf[OptNumbers].getMethod("sum", classOf[Long]).getReturnType shouldBe classOf[Long]
      new Array[Opt[Decimal64]](1).getClass shouldBe classOf[Array[Long]]
    }
    "not use functions and instances of evidence" in {
      classOf[OptNumbers].getDeclaredMethods.filter(_.isSynthetic) shouldBe empty
      val in = classOf[OptNumbers].getResourceAsStream("OptNumbers.class")
      try {
        val constants = new String(in.readAllBytes, ISO_8859_1)
        constants should include("OptNumbers")
        constants should not include "Opt$LongBits"
      } finally in.close()
    }
  }
}
