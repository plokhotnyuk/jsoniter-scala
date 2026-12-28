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

import java.text.DecimalFormatSymbols
import java.util.Locale
import org.scalacheck.Gen
import org.scalatest.{Outcome, TestSuiteMixin}
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import org.scalatestplus.scalacheck.ScalaCheckPropertyChecks

// Is a part of `Decimal64Spec` because changes the default locale, so should not be run in parallel with other formatting tests
trait Decimal64LocaleChecks extends TestSuiteMixin { this: AnyWordSpec with Matchers with ScalaCheckPropertyChecks =>
  private val genDecimal64: Gen[Decimal64] = for {
    digits <- Gen.choose(1, 16)
    significand <- Gen.choose(0L, BigInt(10).pow(digits).toLong - 1L)
    sign <- Gen.oneOf(1L, -1L)
    scale <- Gen.choose(-20, 20)
  } yield Decimal64.fromUnscaled(significand * sign, scale)

  // Most expected values are formatted for the root locale as on other platforms
  abstract override protected def withFixture(test: NoArgTest): Outcome = {
    val default = Locale.getDefault(Locale.Category.FORMAT)
    Locale.setDefault(Locale.Category.FORMAT, Locale.ROOT)
    try super.withFixture(test)
    finally Locale.setDefault(Locale.Category.FORMAT, default)
  }

  def checkLocales(): Unit =
    "format by the interpolator in the same way as the standard formatter for different locales" in {
      val x = Decimal64.fromString("-1234567.891")

      def separator(tag: String): Char = DecimalFormatSymbols.getInstance(Locale.forLanguageTag(tag)).getGroupingSeparator

      val (fr, ch) = (separator("fr-FR"), separator("de-CH")) // depend on the JDK version
      val default = Locale.getDefault(Locale.Category.FORMAT)
      try { // the last ones have other digits, so are supported by the standard formatter only
        Seq(("en-US", "-1,234,567.89"), ("de-DE", "-1.234.567,89"), ("pl-PL", "-1\u00a0234\u00a0567,89"), ("fr-FR", s"-1${fr}234${fr}567,89"),
          ("de-CH", s"-1${ch}234${ch}567.89"), ("ar-EG-u-nu-arab", ""), ("hi-IN-u-nu-deva", "")).foreach { case (tag, expected) =>
          Locale.setDefault(Locale.Category.FORMAT, Locale.forLanguageTag(tag))
          if (!expected.isEmpty) d64"$x%,.2f" shouldBe expected
          forAll(genDecimal64, minSuccessful(10000)) { y =>
            val z = y.toBigDecimal
            d64"$y%.2f" shouldBe String.format("%.2f", z)
            d64"$y%,.2f" shouldBe String.format("%,.2f", z)
            d64"$y%,(.0f" shouldBe String.format("%,(.0f", z)
            d64"$y%,#.0f" shouldBe String.format("%,#.0f", z)
            d64"$y%,30.12f" shouldBe String.format("%,30.12f", z)
            d64"$y%-,30.3f" shouldBe String.format("%-,30.3f", z)
            d64"$y%+,030.1f" shouldBe String.format("%+,030.1f", z)
            d64"$y%,.9g" shouldBe String.format("%,.9g", z)
            d64"$y%.3e" shouldBe String.format("%.3e", z)
          }
        }
      } finally Locale.setDefault(Locale.Category.FORMAT, default)
      val all = Locale.getDefault
      val display = Locale.getDefault(Locale.Category.DISPLAY)
      try {
        val (en, tr) = (Locale.forLanguageTag("en-US"), Locale.forLanguageTag("tr-TR")) // letters `i` have other upper case for the last one
        Seq((en, en), (tr, en), (en, tr), (tr, tr)).foreach { case (all, format) =>
          Locale.setDefault(all)
          Locale.setDefault(Locale.Category.FORMAT, format)
          d64"${Decimal64.PositiveInfinity}%S" shouldBe String.format("%S", "Infinity")
          d64"${Decimal64.PositiveInfinity}%12.3S" shouldBe String.format("%12.3S", "Infinity")
        }
      } finally {
        Locale.setDefault(all)
        Locale.setDefault(Locale.Category.DISPLAY, display)
        Locale.setDefault(Locale.Category.FORMAT, default)
      }
    }
}
