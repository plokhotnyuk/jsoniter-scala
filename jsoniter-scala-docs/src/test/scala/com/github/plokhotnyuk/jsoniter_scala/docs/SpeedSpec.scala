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
  private val scores: Map[String, Map[String, Double]] = { // benchmark -> library -> operations per second
    val in = getClass.getResourceAsStream("/results/json-graalvm-jdk-25.json")
    try readFromStream[List[Result]](in)(using JsonCodecMaker.make).groupMap(_.benchmark)(r => (r.library, r.score)).map {
      case (benchmark, results) => (benchmark, results.toMap)
    }
    finally in.close()
  }
  private val benchmarks =
    for (sample <- Seq("GeoJSON", "GitHubActionsAPI", "GoogleMapsAPI", "OpenRTB", "TwitterAPI"); kind <- Seq("Reading", "Writing"))
      yield scores(sample + kind)

  private def ratios(library: String, other: String): Seq[Double] = benchmarks.map(x => x(library) / x(other))

  private def mean(xs: Seq[Double]): Double = math.exp(xs.map(math.log).sum / xs.size)

  "Docs" should {
    "tell the truth about results of benchmarks" in {
      for (benchmark <- benchmarks; (library, score) <- benchmark if !library.startsWith("jsoniterScala")) withClue(library) {
        benchmark("jsoniterScala") should be > score
      }
      benchmarks.flatMap(_.keys).filterNot(_.startsWith("jsoniterScala")).distinct.size shouldBe 16 // README.md
      val booster = ratios("circeJsoniter", "circe") // reference/circe.md
      booster.min should be >= 1.05
      booster.max should be < 2.25
      mean(booster) should (be >= 1.55 and be < 1.65)
      mean(ratios("jsoniterScala", "circeJsoniter")) should be > 3.0 // how-tos/circe.md
    }
  }
}
