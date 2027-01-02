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
import com.github.plokhotnyuk.jsoniter_scala.macros._

/** Checks what docs of the site and `README.md` tell about results of benchmarks that are published on the site. */
class SpeedSpec extends DocsSpec {
  private val scores: Map[String, Map[String, Double]] = // benchmark -> library -> operations per second
    load("json").groupMap(_.benchmark)(r => (r.library, r.score)).map { case (benchmark, results) => (benchmark, results.toMap) }
  private val samples = Seq("GeoJSON", "GitHubActionsAPI", "GoogleMapsAPI", "OpenRTB", "TwitterAPI")
  private val benchmarks = for (sample <- samples; kind <- Seq("Reading", "Writing")) yield scores(sample + kind)
  private val decimal64Results: Map[(String, String, Int), Result] =
    load("decimal64").map(r => (r.benchmark, r.library, r.digits.get) -> r).toMap
  private val arithmetic = Seq("Add", "Subtract", "Multiply", "Divide", "Remainder", "Fma", "Sqrt", "Total")
  private val text = Seq("FromString", "Format", "ToPlainString", "ToScientificString", "FormatFixed", "FormatGrouped", "FormatScientific")

  private def load(name: String): List[Result] = {
    val in = getClass.getResourceAsStream(s"/results/$name-graalvm-jdk-25.json")
    try readFromStream[List[Result]](in)(using JsonCodecMaker.make)
    finally in.close()
  }

  private def ratios(library: String, other: String): Seq[Double] =
    benchmarks.filter(_.contains(other)).map(x => x(library) / x(other))

  private def fasterThanJsoniterScala(benchmark: String): Set[String] = {
    val libraries = scores(benchmark)
    libraries.collect { case (library, score) if score > libraries("jsoniterScala") => library }.toSet - "jsoniterScalaPrealloc"
  }

  // How many times `Decimal64` is faster
  private def decimal64Ratios(other: String, digits: Int, isCompared: String => Boolean = _ => true): Seq[Double] =
    decimal64Results.values.toSeq.collect { case r if r.library == other && r.digits.contains(digits) && isCompared(r.benchmark) =>
      decimal64Results((r.benchmark, "decimal64", digits)).score / r.score
    }

  private def mean(xs: Seq[Double]): Double = math.exp(xs.map(math.log).sum / xs.size)

  "Docs" should {
    "tell the truth about results of JSON benchmarks" in {
      samples.foreach(sample => withClue(sample)(fasterThanJsoniterScala(sample + "Reading") shouldBe Set()))
      samples.filter(sample => fasterThanJsoniterScala(sample + "Writing").nonEmpty) shouldBe Seq("GoogleMapsAPI", "TwitterAPI")
      Seq("GoogleMapsAPI", "TwitterAPI").foreach { sample =>
        withClue(sample)(fasterThanJsoniterScala(sample + "Writing") shouldBe Set("foryJsonScala"))
      }
      val libraries = benchmarks.flatMap(_.keys).filterNot(_.startsWith("jsoniterScala")).distinct
      libraries.size shouldBe 16 // README.md
      libraries.foreach(library => withClue(library)(mean(ratios("jsoniterScala", library)) should be > 1.5))
      val booster = ratios("circeJsoniter", "circe") // reference/circe.md
      booster.min should (be >= 1.05 and be < 1.15)
      booster.max should (be >= 2.35 and be < 2.45)
      mean(booster) should (be >= 1.65 and be < 1.75) // how-tos/circe.md too
      mean(ratios("jsoniterScala", "circeJsoniter")) should be > 3.0 // how-tos/circe.md
    }
    "tell the truth about results of Decimal64 benchmarks" in { // benchmarks/decimal64.md
      Seq(4, 16).foreach { digits =>
        withClue(s"$digits digits: ") {
          mean(decimal64Ratios("bigDecimal", digits)) should (be >= 5.0 and be < 6.5)
          mean(decimal64Ratios("dfp", digits)) should (be >= 2.0 and be < 2.5)
          decimal64Ratios("bigDecimal", digits).min should be > 1.0
          1 / mean(decimal64Ratios("primitiveDouble", digits, arithmetic.contains)) should (be >= 7.5 and be < 13.5)
          mean(decimal64Ratios("primitiveDouble", digits, text.contains)) should (be >= 4.0 and be < 5.5)
        }
      }
      decimal64Results.values.collect { case r if r.library == "dfp" && r.score > decimal64Results((r.benchmark, "decimal64", r.digits.get)).score =>
        (r.benchmark, r.digits.get)
      }.toSet shouldBe Set(("FromInt", 4), ("FromInt", 16), ("FromLong", 16), ("Multiply", 4))
      mean(decimal64Results.values.toSeq.collect { case r if r.library == "javaBigDecimal" && decimal64Results.contains((r.benchmark, "bigDecimal", r.digits.get)) =>
        r.score / decimal64Results((r.benchmark, "bigDecimal", r.digits.get)).score
      }) should (be >= 1.05 and be < 1.15)
      decimal64Results.values.foreach { r =>
        if (r.library == "decimal64" && !r.benchmark.startsWith("Format") && !r.benchmark.endsWith("String") && r.benchmark != "ToBigDecimal" ||
          r.library == "decimal64" && r.benchmark == "FromString") withClue(r)(r.allocated.get / r.size.get should be < 0.01)
      }
      val memory = arithmetic.map(x => decimal64Results((x, "bigDecimal", 16))).map(r => r.allocated.get / r.size.get)
      memory.min should (be >= 55.0 and be < 57.0)
      memory.max should (be >= 635.0 and be < 645.0)
    }
  }
}
