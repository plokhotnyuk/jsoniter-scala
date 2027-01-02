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
    "have access to internal bytes of strings" in {
      PlatformAccess.latin1Bytes("1.5").toList shouldBe List[Byte](49, 46, 53)
      PlatformAccess.latin1Bytes("1.5") should be theSameInstanceAs PlatformAccess.latin1Bytes("1.5")
      PlatformAccess.latin1Bytes("\u0404") shouldBe null
      PlatformAccess.newLatin1String(Array[Byte](49, 46, 53)) shouldBe "1.5"
      intercept[NullPointerException](PlatformAccess.latin1Bytes(null))
      intercept[NullPointerException](Decimal64.fromString(null))
    }
    "never mutate internal bytes of parsed strings or share them between results" in {
      PlatformAccessChecks.strings.foreach { s =>
        val bytes = PlatformAccess.latin1Bytes(s)
        val copy = bytes.clone()
        val x = Decimal64.fromString(s)
        val results = Seq(x.toPlainString, x.toPlainString, x.toScientificString, x.toScientificString, d64"$x%.2f", d64"$x%.2f",
          d64"$x%.5e", d64"$x%,20.2f")
        bytes.toList shouldBe copy.toList
        (s +: results).filter(_ != "0").map(PlatformAccess.latin1Bytes).combinations(2)
          .foreach(bs => bs.head should not be theSameInstanceAs(bs.last))
      }
    }
    "give the same results when the access is denied or compact strings are turned off" in {
      val expected = Seq(s"hash=${PlatformAccessChecks.hash()}")
      Seq("--limit-modules=java.base", "-XX:-CompactStrings").foreach { option =>
        OtherJVM.run(option, PlatformAccessChecks.getClass).filter(_.startsWith("hash=")) shouldBe expected
      }
    }
  }
}

// Is also started in separate JVMs
object PlatformAccessChecks {
  val strings: Seq[String] = for {
    sign <- Seq("", "-", "+")
    len <- 1 to 20
    dot <- 0 to len
    exp <- Seq("", "e7", "E-12", "e+123")
  } yield {
    val digits = "12345678901234567890".substring(0, len)
    sign + digits.substring(0, dot) + "." + digits.substring(dot) + exp
  }

  def main(args: Array[String]): Unit = println(s"hash=${hash()}")

  def hash(): Int = strings.map { s =>
    val x = Decimal64.fromString(s)
    (Decimal64.toUnderlying(x), x.toPlainString, x.toScientificString, d64"$x%.2f", d64"$x%.5e", d64"$x%,20.2f")
  }.hashCode
}
