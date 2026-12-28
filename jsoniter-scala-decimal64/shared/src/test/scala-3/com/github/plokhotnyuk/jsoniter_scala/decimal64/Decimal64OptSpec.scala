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

object Decimal64OptSpec {
  opaque type Price <: Decimal64 = Decimal64

  def price(x: Decimal64): Price = x

  opaque type Id <: Long | Unit = Long
}

class Decimal64OptSpec extends AnyWordSpec with Matchers {
  import Decimal64OptSpec._

  // Turns off the implicit conversion of ScalaTest to test `===` of `Opt`
  override def convertToEqualizer[T](left: T): Equalizer[T] = new Equalizer(left)

  private val xs = Seq(Decimal64.NaN, Decimal64.PositiveInfinity, Decimal64.NegativeInfinity, Decimal64.MinusOne, Decimal64.Zero,
    Decimal64.One, Decimal64.Ten, Decimal64.fromUnderlying(Long.MinValue), Decimal64.fromUnderlying(1L), new Array[Decimal64](1)(0))

  private def unexpected(): Nothing = throw new IllegalStateException("should not be evaluated")

  "Opt" should {
    "store all numbers" in {
      for (x <- xs) Opt(x).isDefined shouldBe true
      for (x <- xs) Opt(x).toOption shouldBe Some(x)
      for (x <- xs) Opt(x).fold("none")(_.show) shouldBe x.show // `toString` prints bits
      Opt(price(Decimal64.One)).isDefined shouldBe true
      Opt.empty[Price].isEmpty shouldBe true
    }
    "have the empty value for numbers" in {
      Opt.empty[Decimal64].isEmpty shouldBe true
      Opt.empty[Decimal64].isDefined shouldBe false
      Opt.empty[Decimal64].fold("none")(_.show) shouldBe "none"
      Opt.empty[Decimal64Of["price"]].toOption shouldBe None
      intercept[NoSuchElementException](Opt.empty[Decimal64].get)
    }
    "transform numbers" in {
      Opt(2).map(Decimal64.fromInt).map(_ + Decimal64.One).get.toInt shouldBe 3
      Opt(Decimal64.One.as["price"]).map(_ + Decimal64.One.as["price"]).get.toDecimal64.toInt shouldBe 2
      Opt.empty[Decimal64].map(_ => unexpected(): Decimal64).isEmpty shouldBe true
    }
    "compare numbers" in {
      for (x <- xs; y <- xs) (Opt(x) === Opt(y)) shouldBe (x === y)
      for (x <- xs) (Opt(x) === Opt.empty[Decimal64]) shouldBe false
      for (x <- xs) (Opt(x) =!= Opt.empty[Decimal64]) shouldBe true
      (Opt.empty[Decimal64] === Opt.empty[Decimal64]) shouldBe true
    }
    "not compile unsafe or unsupported usage" in {
      assertDoesNotCompile("val x: Opt[Decimal64] = Decimal64.One")
      assertDoesNotCompile("val x: Opt[Decimal64] = Opt(1L)")
      assertDoesNotCompile("Opt.empty[Id]")
      assertDoesNotCompile("Opt.empty[Unit]")
      assertDoesNotCompile("Opt.empty[Long | Unit]")
    }
  }
}
