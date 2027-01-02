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
import com.github.plokhotnyuk.jsoniter_scala.docs.Highlighter.escape
import com.github.plokhotnyuk.jsoniter_scala.macros._
import java.util.Locale

/** Results of `Decimal64` benchmarks have parameters: a number of digits in operands, and a size of arrays with them. */
final case class Result(benchmark: String, library: String, digits: Option[Int], size: Option[Int], score: Double,
                        error: Option[Double], allocated: Option[Double])

/**
  * Tables with results of benchmarks for real-world messages and `Decimal64`, they are printed by `mdoc:passthrough` snippets.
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
  private val results: Map[(String, String), Result] = load("json").map(r => (r.benchmark, r.library) -> r).toMap
  private val scores: Map[(String, String), Double] = results.map { case (key, result) => (key, result.score) }

  private val numberTypes =
    Seq("decimal64" -> "Decimal64", "dfp" -> "DFP", "bigDecimal" -> "BigDecimal", "primitiveDouble" -> "Double")
  private val operations = Seq(
    "Arithmetic" -> Seq("Add" -> "x + y", "Subtract" -> "x - y", "Multiply" -> "x * y", "Divide" -> "x / y",
      "Remainder" -> "x % y", "Fma" -> "fma", "Sqrt" -> "sqrt", "Total" -> "total"),
    "Rounding" -> Seq("Round" -> "round", "RoundTo" -> "roundTo", "MultiplyAndRound" -> "multiply", "DivideAndRound" -> "divide"),
    "Comparison" -> Seq("Equal" -> "x === y", "Less" -> "x < y", "CompareTo" -> "compareTo", "Min" -> "min", "Max" -> "max",
      "Clamp" -> "clamp"),
    "Conversion" -> Seq("FromInt" -> "fromInt", "FromLong" -> "fromLong", "FromBigDecimal" -> "fromBigDecimal",
      "FromDouble" -> "fromDouble", "FromFloat" -> "fromFloat", "FromDoubleLiteral" -> "fromDoubleLiteral",
      "FromFloatLiteral" -> "fromFloatLiteral", "ToInt" -> "toInt", "ToLong" -> "toLong", "ToIntExact" -> "toIntExact",
      "ToLongExact" -> "toLongExact", "ToBigDecimal" -> "toBigDecimal", "ToDouble" -> "toDouble", "ToFloat" -> "toFloat"),
    "Parsing and formatting" -> Seq("FromString" -> "fromString", "Format" -> "d64\"$x\"", "ToPlainString" -> "toPlainString",
      "ToScientificString" -> "toScientificString", "FormatFixed" -> "%.2f", "FormatGrouped" -> "%,20.2f",
      "FormatScientific" -> "%.5e")
  )
  private val decimal64Results: Map[(String, String, Int), Result] =
    load("decimal64").map(r => (r.benchmark, r.library, r.digits.get) -> r).toMap

  private def load(name: String): List[Result] = {
    val in = getClass.getResourceAsStream(s"/results/$name-graalvm-jdk-25.json")
    try readFromStream[List[Result]](in)(JsonCodecMaker.make)
    finally in.close()
  }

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

  /** Millions of operations per second for all types of numbers, by groups of operations. Cells have results for 4 and 16 digits. */
  def decimal64: String = operations.map { case (group, benchmarks) =>
    numbersTable(group, "Operation", numberTypes.map(_._2), benchmarks.map { case (benchmark, code) =>
      (s"<code>${escape(code)}</code>", numberTypes.map { case (library, _) =>
        pair(Seq(4, 16).flatMap(digits => decimal64Results.get((benchmark, library, digits))).map { r =>
          val speed = r.score * r.size.get / 1e6
          (if (speed < 100) "%.1f" else "%,.0f").formatLocal(Locale.ROOT, speed)
        })
      })
    })
  }.mkString("\n\n")

  /**
    * Geometric means of ratios between speeds of `Decimal64` and others, only operations that both types have are compared.
    * Cells have ratios for 4 and 16 digits.
    */
  def decimal64Comparison: String = {
    val others = numberTypes.tail

    def row(title: String, benchmarks: Seq[String]): (String, Seq[Option[String]]) = (title, others.map { case (library, _) =>
      pair(Seq(4, 16).map { digits =>
        val logs = benchmarks.flatMap(benchmark => decimal64Results.get((benchmark, library, digits)).map { r =>
          math.log(decimal64Results((benchmark, "decimal64", digits)).score / r.score)
        })
        val ratio = math.exp(logs.sum / logs.size)
        (if (ratio < 0.95) "%.2fx" else "%.1fx").formatLocal(Locale.ROOT, ratio)
      })
    })

    numbersTable("How many times Decimal64 is faster on average, 4 / 16 digits", "Operations", others.map(_._2),
      operations.map { case (group, benchmarks) => row(group, benchmarks.map(_._1)) } :+
        row("All", operations.flatMap(_._2.map(_._1))), ownColumn = false)
  }

  /** Bytes that are allocated by the most used operations. */
  def decimal64Memory(digits: Int): String = {
    val benchmarks = Set("Add", "Multiply", "Divide", "Remainder", "Round", "FromString", "Format", "FormatFixed")
    numbersTable(s"Bytes per operation, $digits digits", "Operation", numberTypes.map(_._2),
      operations.flatMap(_._2).filter(x => benchmarks(x._1)).map { case (benchmark, code) =>
        (s"<code>${escape(code)}</code>", numberTypes.map { case (library, _) =>
          decimal64Results.get((benchmark, library, digits)).map { r =>
            "%.0f".formatLocal(Locale.ROOT, r.allocated.get / r.size.get)
          }
        })
      })
  }

  // Results for 4 and 16 digits, the second one is moved to the next line on small screens
  private def pair(values: Seq[String]): Option[String] =
    if (values.isEmpty) None
    else Some(values.mkString("", "&nbsp;/ <span>", "</span>"))

  private def numbersTable(caption: String, header: String, columns: Seq[String], rows: Seq[(String, Seq[Option[String]])],
                           ownColumn: Boolean = true): String =
    rows.map { case (title, cells) =>
      cells.zipWithIndex.map { case (cell, i) =>
        s"<td${if (ownColumn && i == 0) " class=\"own\"" else ""}>${cell.getOrElse("–")}</td>"
      }.mkString(s"<tr><th scope=\"row\">$title</th>", "", "</tr>")
    }.mkString(
      columns.map(column => s"<th scope=\"col\">$column</th>")
        .mkString(s"<table class=\"numbers\">\n<caption>$caption</caption>\n<tr><th scope=\"col\">$header</th>", "", "</tr>\n"),
      "\n", "\n</table>")
}
