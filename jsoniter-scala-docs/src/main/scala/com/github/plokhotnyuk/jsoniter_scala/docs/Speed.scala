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
import java.util.Locale

final case class Result(benchmark: String, library: String, score: Double, error: Option[Double], allocated: Option[Double])

/**
  * Tables with results of benchmarks for real-world messages, they are printed by `mdoc:passthrough` snippets.
  */
object Speed {
  private final case class Sample(name: String, title: String, readBytes: Int, writeBytes: Int)

  // Sizes of messages in benchmarks: parsed ones can have whitespaces, and serialized ones have no default values
  private val samples = Seq(
    Sample("GeoJSON", "GeoJSON", 11481, 11481),
    Sample("GitHubActionsAPI", "GitHub Actions API", 1327, 1069),
    Sample("GoogleMapsAPI", "Google Maps API", 26102, 11812),
    Sample("OpenRTB", "OpenRTB", 1504, 1504),
    Sample("TwitterAPI", "Twitter API", 15253, 10075)
  )
  private val titles = Map(
    "borer" -> "borer",
    "circe" -> "circe",
    "circeJsoniter" -> "circe with jsoniter-scala",
    "foryJsonScala" -> "fory-json-scala",
    "jacksonScala" -> "jackson-module-scala",
    "json4sJackson" -> "json4s-jackson",
    "json4sNative" -> "json4s-native",
    "jsoniterScala" -> "jsoniter-scala",
    "playJson" -> "play-json",
    "playJsonJsoniter" -> "play-json with jsoniter-scala",
    "smithy4sJson" -> "smithy4s-json",
    "sprayJson" -> "spray-json",
    "uPickle" -> "uPickle",
    "weePickle" -> "weePickle",
    "zioBlocks" -> "zio-blocks",
    "zioJson" -> "zio-json",
    "zioSchemaJson" -> "zio-schema-json"
  )
  private val results: Map[(String, String), Result] = {
    val in = getClass.getResourceAsStream("/results/json-graalvm-jdk-25.json")
    try readFromStream[List[Result]](in)(JsonCodecMaker.make).map(r => (r.benchmark, r.library) -> r).toMap
    finally in.close()
  }
  private val scores: Map[(String, String), Double] = results.map { case (key, result) => (key, result.score) }

  /** Gigabytes of JSON per second for jsoniter-scala. */
  def throughput: String = samples.map { sample =>
    def cell(benchmark: String, library: String, bytes: Int): String =
      "<td>" + "%.1f".formatLocal(Locale.ROOT, scores((sample.name + benchmark, library)) * bytes / 1e9) + "</td>"

    s"<tr><th scope=\"row\">${sample.title}</th>" + cell("Reading", "jsoniterScala", sample.readBytes) +
      cell("Writing", "jsoniterScala", sample.writeBytes) +
      cell("Writing", "jsoniterScalaPrealloc", sample.writeBytes) + "</tr>"
  }.mkString(
    "<table class=\"numbers\">\n<caption>GB of JSON per second, one thread</caption>\n<tr><th scope=\"col\">Message</th>" +
      "<th scope=\"col\">Parse</th><th scope=\"col\">Serialize</th><th scope=\"col\">Serialize to own buffer</th></tr>\n",
    "\n", "\n</table>")

  /** Speed and allocations of all libraries for each message. */
  def details: String = samples.map { sample =>
    def cells(benchmark: String, library: String): String = {
      val result = results.get((sample.name + benchmark, library))
      cell(result.map(_.score)) + cell(result.flatMap(_.allocated))
    }

    def cell(x: Option[Double]): String =
      "<td>" + x.fold("–")(v => "%,.1f".formatLocal(Locale.ROOT, v / 1000)) + "</td>"

    titles.toSeq.filter { case (library, _) =>
      results.contains((sample.name + "Reading", library)) || results.contains((sample.name + "Writing", library))
    }.sortBy { case (library, _) =>
      -scores.getOrElse((sample.name + "Reading", library), 0.0)
    }.map { case (library, title) =>
      val cssClass = if (library == "jsoniterScala") " class=\"own\"" else ""
      s"<tr$cssClass><th scope=\"row\">$title</th>${cells("Reading", library)}${cells("Writing", library)}</tr>"
    }.mkString(
      s"<table class=\"numbers expandable\">\n<caption>${sample.title}</caption>\n<tr><th scope=\"col\">Library</th>" +
        "<th scope=\"col\">Parse</th><th scope=\"col\">Memory</th><th scope=\"col\">Serialize</th>" +
        "<th scope=\"col\">Memory</th></tr>\n",
      "\n", "\n</table>")
  }.mkString("\n\n")

  /** Geometric means of speed relative to jsoniter-scala, only benchmarks that are available for the library are compared. */
  def comparison: String = {
    val benchmarks = samples.flatMap(sample => Seq(sample.name + "Reading", sample.name + "Writing"))
    titles.toSeq.map { case (library, title) =>
      val logs = benchmarks.flatMap { benchmark =>
        scores.get((benchmark, library)).map(score => math.log(score / scores((benchmark, "jsoniterScala"))))
      }
      (title, 100 * math.exp(logs.sum / logs.size), logs.size)
    }.sortBy(-_._2).map { case (title, percent, count) =>
      val value = "%.0f%%".formatLocal(Locale.ROOT, percent)
      val mark = if (count == benchmarks.size) "" else s" <small>($count of ${benchmarks.size})</small>"
      val cssClass = if (title == "jsoniter-scala") " class=\"own\"" else ""
      s"<tr$cssClass><th scope=\"row\">$title$mark</th>" +
        s"<td><span class=\"bar\" style=\"width:${"%.1f".formatLocal(Locale.ROOT, percent * 0.75)}%\"></span>$value</td></tr>"
    }.mkString(
      "<table class=\"bars\">\n<caption>Average speed relative to jsoniter-scala, more is better</caption>\n" +
        "<tr class=\"hidden\"><th scope=\"col\">Library</th><th scope=\"col\">Speed</th></tr>\n", "\n", "\n</table>")
  }
}
