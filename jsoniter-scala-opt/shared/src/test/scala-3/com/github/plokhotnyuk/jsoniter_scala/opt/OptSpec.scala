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

package com.github.plokhotnyuk.jsoniter_scala.opt

import com.github.plokhotnyuk.jsoniter_scala.decimal64.{Decimal64, Decimal64Of}
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec

case class Address(city: Opt[String] = Opt.empty, zip: Opt[Int] = Opt.empty)

case class Person(name: String, address: Opt[Address] = Opt.empty)

class OptSpec extends AnyWordSpec with Matchers {
  private def unexpected(): Nothing = throw new IllegalStateException("should not be evaluated")

  private val noString: String = null.asInstanceOf[String]

  private def zip(x: Person): Int = x.address.flatMap(_.zip).getOrElse(0)

  "Opt" should {
    "store all values of primitives except reserved ones" in {
      for (x <- Seq(Int.MinValue + 1, -1, 0, 1, Int.MaxValue)) Opt(x).toOption shouldBe Some(x)
      for (x <- Seq(Long.MinValue + 1, -1L, 0L, 1L, Long.MaxValue)) Opt(x).toOption shouldBe Some(x)
      for (x <- Seq(Double.NegativeInfinity, -0.0, 0.0, Double.MinPositiveValue, Double.MaxValue)) Opt(x).toOption shouldBe Some(x)
      for (x <- Seq(Float.NegativeInfinity, -0.0f, 0.0f, Float.MinPositiveValue, Float.MaxValue)) Opt(x).toOption shouldBe Some(x)
      for (x <- Byte.MinValue + 1 to Byte.MaxValue) Opt(x.toByte).toOption shouldBe Some(x.toByte)
      for (x <- Short.MinValue + 1 to Short.MaxValue) if (Opt(x.toShort).get != x) fail()
      for (x <- 0 until Char.MaxValue) if (Opt(x.toChar).get != x) fail()
      for (x <- Seq(Decimal64.NaN, Decimal64.NegativeInfinity, Decimal64.MinusOne, Decimal64.Zero, Decimal64.fromUnderlying(Long.MinValue),
        new Array[Decimal64](1)(0))) Opt(x).toOption shouldBe Some(x)
      Opt(true).toOption shouldBe Some(true)
      Opt(false).toOption shouldBe Some(false)
      assert(Opt(Double.NaN).get.isNaN)
      assert(Opt(Float.NaN).get.isNaN)
    }
    "not allow to store reserved values" in {
      intercept[IllegalArgumentException](Opt(Int.MinValue)).getMessage shouldBe "value is reserved for Opt.empty"
      intercept[IllegalArgumentException](Opt(Long.MinValue))
      intercept[IllegalArgumentException](Opt(Double.MinValue))
      intercept[IllegalArgumentException](Opt(Float.MinValue))
      intercept[IllegalArgumentException](Opt(Byte.MinValue))
      intercept[IllegalArgumentException](Opt(Short.MinValue))
      intercept[IllegalArgumentException](Opt(Char.MaxValue))
      intercept[IllegalArgumentException](Opt(1).map(_ + Int.MaxValue))
    }
    "store values of reference types" in {
      Opt("VVV").toOption shouldBe Some("VVV")
      Opt(noString).toOption shouldBe None
      Opt(List(1)).get shouldBe List(1)
    }
    "have the empty value for all supported types" in {
      Opt.empty[Int].isEmpty shouldBe true
      Opt.empty[Long].isEmpty shouldBe true
      Opt.empty[Double].isEmpty shouldBe true
      Opt.empty[Float].isEmpty shouldBe true
      Opt.empty[Byte].isEmpty shouldBe true
      Opt.empty[Short].isEmpty shouldBe true
      Opt.empty[Char].isEmpty shouldBe true
      Opt.empty[Boolean].isEmpty shouldBe true
      Opt.empty[Boolean].getOrElse(true) shouldBe true
      Opt.empty[String].isEmpty shouldBe true
      Opt.empty[Decimal64].isEmpty shouldBe true
      Opt.empty[Decimal64Of["price"]].toOption shouldBe None
      intercept[NoSuchElementException](Opt.empty[Decimal64].get)
      intercept[NoSuchElementException](Opt.empty[Int].get)
      intercept[NoSuchElementException](Opt.empty[String].get)
    }
    "transform values" in {
      Opt(2).map(_ * 1.5).get shouldBe 3.0
      Opt("VVV").map(_.length).get shouldBe 3
      Opt(2).map(Decimal64.fromInt).map(_ + Decimal64.One).get.toInt shouldBe 3
      Opt(Decimal64.One.as["price"]).map(_ + Decimal64.One.as["price"]).get.toDecimal64.toInt shouldBe 2
      Opt.empty[Decimal64].map(_ => unexpected(): Decimal64).isEmpty shouldBe true
      Opt(1).map(_ => noString).isEmpty shouldBe true
      Opt.empty[Int].map(_ => unexpected(): Int).isEmpty shouldBe true
      Opt(2).flatMap(x => Opt(x + 1L)).get shouldBe 3L
      Opt.empty[Int].flatMap(_ => unexpected(): Opt[Int]).isEmpty shouldBe true
      Opt(2).filter(_ > 1).get shouldBe 2
      Opt(2).filter(_ > 2).isEmpty shouldBe true
      Opt.empty[Int].filter(_ => unexpected()).isEmpty shouldBe true
    }
    "return values or alternatives" in {
      Opt(1).getOrElse(unexpected()) shouldBe 1
      Opt.empty[Int].getOrElse(2) shouldBe 2
      Opt(1).orElse(unexpected()).get shouldBe 1
      Opt.empty[Int].orElse(Opt(2)).get shouldBe 2
      Opt(1).fold(unexpected(): Int)(_ + 1) shouldBe 2
      Opt.empty[Int].fold(0)(_ => unexpected()) shouldBe 0
      Opt(1).exists(_ == 1) shouldBe true
      Opt.empty[Int].exists(_ => unexpected()) shouldBe false
      var sum = 0
      Opt(1).foreach(sum += _)
      Opt.empty[Int].foreach(_ => unexpected())
      sum shouldBe 1
    }
    "convert options" in {
      Opt.fromOption(Some(1)).get shouldBe 1
      Opt.fromOption(None: Option[Int]).isEmpty shouldBe true
      Opt.fromOption(Some("VVV"): Option[String]).get shouldBe "VVV"
    }
    "compare values" in {
      (Opt(1) === Opt(1)) shouldBe true
      (Opt(1) !== Opt.empty[Int]) shouldBe true
      (Opt.empty[Double] === Opt.empty[Double]) shouldBe true
      (Opt.empty[Double] === Opt(1.0)) shouldBe false
      (Opt(false) === Opt.empty[Boolean]) shouldBe false
      (Opt(new String("VVV")) === Opt("VVV")) shouldBe true
      (Opt(Decimal64.One) === Opt(Decimal64.One)) shouldBe true
      (Opt(Decimal64.One) === Opt(Decimal64.Ten)) shouldBe false
      (Opt(Decimal64.NaN) === Opt(Decimal64.NaN)) shouldBe false // the same as for `Double`
      (Opt(new Array[Decimal64](1)(0)) === Opt(Decimal64.Zero)) shouldBe true // new arrays are filled by `0L` bits
      (Opt(Decimal64.Zero) === Opt.empty[Decimal64]) shouldBe false
      (Opt.empty[Decimal64] === Opt.empty[Decimal64]) shouldBe true
      (Opt.empty[String] === Opt.empty[String]) shouldBe true
      Person("A", Opt(Address(Opt("B"), Opt(1)))) shouldBe Person("A", Opt(Address(Opt("B"), Opt(1))))
      Person("A") should not be Person("A", Opt(Address()))
    }
    "be used in fields of case classes" in {
      zip(Person("A", Opt(Address(zip = Opt(1))))) shouldBe 1
      zip(Person("A", Opt(Address()))) shouldBe 0
      zip(Person("A")) shouldBe 0
    }
    "evaluate the receiver once" in {
      var n = 0
      def next(): Opt[Int] = {
        n += 1
        Opt(n)
      }
      next().map(_ + 1).filter(_ > 0).getOrElse(0) shouldBe 2
      n shouldBe 1
    }
    "not compile unsafe or unsupported usage" in {
      assertDoesNotCompile("val x: Opt[Int] = null")
      assertDoesNotCompile("val x: Opt[String] = null")
      assertDoesNotCompile("val x: Opt[Int] = 5")
      assertDoesNotCompile("val x: Opt[Decimal64] = Decimal64.One")
      assertDoesNotCompile("val x: Opt[Decimal64] = Opt(1L)")
      assertDoesNotCompile("Opt(1) + 1")
      assertDoesNotCompile("""Opt("VVV").length""")
      assertDoesNotCompile("def f[A](x: Opt[A], y: A): A = x.getOrElse(y)")
      assertDoesNotCompile("def f[A](x: A): Opt[A] = Opt(x)")
      assertDoesNotCompile("Opt(Opt(1))")
      assertDoesNotCompile("def f[A](x: A): Opt[A] = Opt.unchecked(x)")
      assertDoesNotCompile("def f[A](x: Opt[A]): A = x.unsafeGet")
      assertDoesNotCompile("val x = Opt.empty")
    }
  }
}
