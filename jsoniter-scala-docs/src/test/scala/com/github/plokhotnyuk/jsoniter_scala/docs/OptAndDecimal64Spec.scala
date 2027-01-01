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

package com.github.plokhotnyuk.jsoniter_scala.docs

import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.decimal64._
import com.github.plokhotnyuk.jsoniter_scala.macros._
import com.github.plokhotnyuk.jsoniter_scala.opt._
import java.math.RoundingMode._

object OptAndDecimal64Spec {
  case class WithOpt(a: Opt[Int] = Opt.empty, b: Opt[String] = Opt.empty, c: Opt[Boolean] = Opt.empty)

  case class WithOption(a: Option[Int] = None, b: Option[String] = None, c: Option[Boolean] = None)

  class Meters(val value: Int) extends AnyVal

  trait Tag

  opaque type Id <: Int = Int
}

/** Checks claims of `reference/opt.md`, `reference/decimal64.md`, and tutorials and how-tos for these types. */
class OptAndDecimal64Spec extends DocsSpec {
  import OptAndDecimal64Spec._

  private def d(s: String): Decimal64 = Decimal64.fromString(s)

  "Docs of Opt" should {
    "tell the truth about reserved values" in {
      intercept[IllegalArgumentException](Opt(Byte.MinValue))
      intercept[IllegalArgumentException](Opt(Short.MinValue))
      intercept[IllegalArgumentException](Opt(Int.MinValue))
      intercept[IllegalArgumentException](Opt(Long.MinValue))
      intercept[IllegalArgumentException](Opt(Float.MinValue))
      intercept[IllegalArgumentException](Opt(Double.MinValue))
      intercept[IllegalArgumentException](Opt(Char.MaxValue))
      Opt(Double.NaN).isDefined shouldBe true
      Opt(null: String).isEmpty shouldBe true
      Opt(true).isDefined && Opt(false).isDefined shouldBe true
      Opt(Decimal64.NaN).isDefined && Opt(Decimal64.PositiveInfinity).isDefined shouldBe true
      intercept[IllegalArgumentException](Opt(1).map(_ => Int.MinValue))
      Opt("x").map(_ => null: String).isEmpty shouldBe true
      isParsed[Opt[Byte]]("-128")(using JsonCodecMaker.make) shouldBe false
      isParsed[Opt[Short]]("-32768")(using JsonCodecMaker.make) shouldBe false
      isParsed[Opt[Int]]("-2147483648")(using JsonCodecMaker.make) shouldBe false
      isParsed[Opt[Long]]("-9223372036854775808")(using JsonCodecMaker.make) shouldBe false
      isParsed[Opt[Float]]("-3.4028235E38")(using JsonCodecMaker.make) shouldBe false
      isParsed[Opt[Double]]("-1.7976931348623157E308")(using JsonCodecMaker.make) shouldBe false
      isParsed[Opt[Char]]("\"\uffff\"")(using JsonCodecMaker.make) shouldBe false
      isParsed[Opt[Int]]("-2147483647")(using JsonCodecMaker.make) shouldBe true
    }
    "tell the truth about differences from Option" in {
      Opt.empty[Int].toString shouldBe "-2147483648"
      new Array[Opt[Int]](1)(0).isDefined shouldBe true
      new Array[Opt[Boolean]](1)(0).contains(false) shouldBe true
      List(1) ++ Opt(2) shouldBe List(1, 2)
      intercept[NullPointerException](Opt.empty[String].toString)
    }
    "tell the truth about types that aren't supported" in {
      compilationError(assertCompiles("Opt[Unit](())")) should include("Opt supports only")
      compilationError(assertCompiles("Opt(new Meters(1))")) should include("Opt supports only")
      compilationError(assertCompiles("Opt(Opt(1))")) should include("Opt supports only")
      compilationError(assertCompiles("JsonCodecMaker.make[List[Opt[Int & Tag]]]")) should include("defined for 'scala.Int & ")
      Opt(1.asInstanceOf[Id]).isDefined shouldBe true
      compilationError(assertCompiles("JsonCodecMaker.make[List[Opt[Option[Int]]]]")) should include("Cannot distinguish")
      compilationError(assertCompiles("JsonCodecMaker.make[List[Option[Opt[Int]]]]")) should include("Cannot distinguish")
      compilationError(assertCompiles("JsonCodecMaker.make[Array[Opt[IArray[Int]]]]")) should include("aren't supported")
      assertCompiles("JsonCodecMaker.make[List[Opt[IArray[Int]]]]")
    }
    "tell the truth about JSON" in {
      val opts: JsonValueCodec[WithOpt] = JsonCodecMaker.make
      val options: JsonValueCodec[WithOption] = JsonCodecMaker.make
      val optsWithNulls: JsonValueCodec[WithOpt] = JsonCodecMaker.make(CodecMakerConfig.withTransientNone(false).withTransientDefault(false))
      val optionsWithNulls: JsonValueCodec[WithOption] = JsonCodecMaker.make(CodecMakerConfig.withTransientNone(false).withTransientDefault(false))
      for (json <- Seq("{}", """{"a":null}""", """{"a":1,"b":"x","c":false}""")) {
        val (x, y) = (readFromString(json)(using opts), readFromString(json)(using options))
        (x.a.toOption, x.b.toOption, x.c.toOption) shouldBe (y.a, y.b, y.c)
        writeToString(x)(using opts) shouldBe writeToString(y)(using options)
        writeToString(x)(using optsWithNulls) shouldBe writeToString(y)(using optionsWithNulls)
      }
      writeToString(List(Opt(1), Opt.empty[Int]))(using JsonCodecMaker.make[List[Opt[Int]]]) shouldBe "[1,null]"
      classOf[WithOpt].getDeclaredField("a").getType shouldBe classOf[Int]
      classOf[WithOpt].getDeclaredField("b").getType shouldBe classOf[String]
    }
  }
  "Docs of Decimal64" should {
    "tell the truth about the range and zeros" in {
      d("9.999999999999999E+384").isFinite shouldBe true
      d("1E+385") == Decimal64.PositiveInfinity shouldBe true
      d("9.999999999999999E+384") * Decimal64.Ten == Decimal64.PositiveInfinity shouldBe true
      d("1E-398") > Decimal64.Zero shouldBe true
      (d("1E-398") / Decimal64.Ten).isZero shouldBe true
      d("1.50") == d("1.5") && d("1.5") == d("15e-1") shouldBe true
      val zero = new Array[Decimal64](1)(0)
      zero == Decimal64.Zero shouldBe false
      zero.compareTo(Decimal64.Zero) shouldBe 0
      zero >= Decimal64.Zero shouldBe true
      (zero + Decimal64.One).show shouldBe "1"
      d("1.5").toString.toLong shouldBe Decimal64.toUnderlying(d("1.5"))
      d("1234567890.123456789").toPlainString shouldBe "1234567890.123457"
      compilationError(assertCompiles("val x: Decimal64 = 1")) should include("Required: com.github.plokhotnyuk.jsoniter_scala.decimal64.Decimal64")
    }
    "tell the truth about creation and conversions" in {
      for ((x, json) <- Seq((0.1, "0.1"), (123456.789012345, "123456.789012345"), (0.1 + 0.2, "0.3"))) Decimal64.fromDoubleLiteral(x).show shouldBe json
      Decimal64.fromFloatLiteral(0.1f).show shouldBe "0.1"
      Decimal64.fromFloat(0.1f).show shouldBe "0.1000000014901161"
      Decimal64.fromUnscaled(1999L, 2).show shouldBe "19.99"
      Decimal64.fromInt(Int.MinValue).toInt shouldBe Int.MinValue
      d("10000000").show shouldBe "1E+7"
      d("12300000").show shouldBe "1.23E+7"
      d("1230000").show shouldBe "1230000"
      d("0.00123").show should not include "E"
      d("0.000123").show should include("E")
      d("12300000").toPlainString shouldBe "12300000"
      d("-1.9").toInt shouldBe -1
      intercept[ArithmeticException](d("1.5").toIntExact)
      intercept[ArithmeticException](d("3000000000").toIntExact)
      d("3000000000").toLongExact shouldBe 3000000000L
      d("1.5").toBigDecimal.compareTo(new java.math.BigDecimal("1.5")) shouldBe 0
      intercept[ArithmeticException](Decimal64.fromStringExact("1234567890.123456789"))
      intercept[ArithmeticException](Decimal64.fromLongExact(Long.MaxValue))
      intercept[ArithmeticException](Decimal64.fromUnscaledExact(Long.MaxValue, 2))
      intercept[ArithmeticException](Decimal64.fromBigDecimalExact(new java.math.BigDecimal("1234567890.123456789")))
      d("NaN").isNaN && d("Infinity") == Decimal64.PositiveInfinity shouldBe true
    }
    "tell the truth about operations" in {
      (d("-7.5") % d("2")).show shouldBe "-1.5"
      -7.5 % 2 shouldBe -1.5
      (Decimal64.One / Decimal64.Zero) == Decimal64.PositiveInfinity shouldBe true
      (Decimal64.Zero / Decimal64.Zero).isNaN shouldBe true
      (d("1") / d("3")).show shouldBe "0.3333333333333333"
      (d("2") / d("3")).show shouldBe "0.6666666666666667"
      (d("1000000000000000") + d("0.5")).show shouldBe d("1000000000000000").show // half to even
      (d("1000000000000001") + d("0.5")).show shouldBe d("1000000000000002").show
      intercept[ArithmeticException](d("1")./(d("3"), UNNECESSARY))
      d("1")./(d("3"), UP).show shouldBe "0.3333333333333334"
      d("5").clamp(d("1"), d("3")).show shouldBe "3"
      List(d("3"), d("1"), d("2")).sorted.map(_.show) shouldBe List("1", "2", "3")
      List.empty[Decimal64].total.show shouldBe "0"
      d("1798720245.123456").toPlainString shouldBe "1798720245.123456" // exactly 16 digits
      d("0.1").fma(d("0.2"), d("0.3")).show shouldBe "0.32"
    }
    "tell the truth about JSON" in {
      given decimals: JsonValueCodec[Decimal64] = JsonCodecMaker.make
      for (x <- Seq("19.99", "12300000", "0.000123", "-1E-398")) writeToString(readFromString[Decimal64](x)) shouldBe d(x).show
      readFromString[Decimal64]("1234567890.123456789") == d("1234567890.123457") shouldBe true
      for (x <- Seq(Decimal64.NaN, Decimal64.PositiveInfinity)) intercept[JsonWriterException](writeToString(x))
      writeToString(Map(d("1.50") -> 1))(using JsonCodecMaker.make) shouldBe """{"1.5":1}"""
    }
    "tell the truth about formatting" in {
      val locale = java.util.Locale.getDefault
      try {
        java.util.Locale.setDefault(java.util.Locale.GERMANY)
        val x = d("2.345")
        d64"$x%.2f" shouldBe "2,35"
        d64"$x" shouldBe "2.345"
        java.util.Locale.setDefault(java.util.Locale.US)
        d64"$x%.2f" shouldBe "2.35"
        d64"${d("2.5")}%.0f" shouldBe "3" // half up
      } finally java.util.Locale.setDefault(locale)
      compilationError(assertCompiles("{ val x = Decimal64.One; d64\"$x%d\" }")) should include("%d")
    }
    "tell the truth about units" in {
      val price = d("2").as["USD/item"]
      val tripled: Decimal64Of["USD/item"] = price * d("3")
      tripled.show shouldBe "6"
      val same: Decimal64Of["USD/item"] = price / d("4")
      same.show shouldBe "0.5"
      val ratio: Decimal64 = price / price
      ratio.show shouldBe "1"
      price.toDecimal64.sqrt.show shouldBe d("2").sqrt.show
      compilationError(assertCompiles("price.sqrt")) should include("sqrt")
      compilationError(assertCompiles("price * price")) should include("cannot multiply numbers with units")
    }
    "tell the truth about the twist of the tutorial" in { // $1000 at 5% per year
      def years(balance: Decimal64, n: Int): Int = if (balance >= d("2000")) n else years(balance.multiply(d("1.05"), 2, HALF_EVEN), n + 1)

      years(d("1000"), 0) shouldBe 15
    }
  }
}
