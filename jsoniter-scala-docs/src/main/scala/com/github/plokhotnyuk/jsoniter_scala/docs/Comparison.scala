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

import com.github.plokhotnyuk.jsoniter_scala.docs.Highlighter.escape
import java.nio.charset.StandardCharsets.UTF_8
import java.time.Instant
import scala.util.control.NonFatal

/**
  * Tables that compare jsoniter-scala with each of other libraries. Behavior is found by calling of libraries during
  * the build, so the page can't be outdated after updates of them. Options and facts about
  * huge arrays are checked by tests of this module. Other facts are from docs of libraries and Maven repositories.
  */
object Comparison {
  /** Facts that can't be found by calling of the library. Texts are in HTML. */
  private final case class Facts(id: String, title: String, url: String, library: ComparedLibrary, platforms: String,
                                 scala: String, codecs: String, tree: String, reading: String, writing: String,
                                 asyncReading: String, asyncWriting: String, formats: String, chooseFor: String,
                                 options: ComparedOptions)

  private val all = "JVM, Scala.js, Scala Native"
  private val allScala = "2.12, 2.13, 3"
  private val direct = "No, JSON is converted directly"
  private val byMacros = "Derived at compile time"
  private val bySchemas = "Built at runtime when they are initialized, from schemas that are derived at compile time"
  private val scans = "with <a href=\"../tutorials/streams.html\">scan routines</a>"
  private val readingOfTrees = s"Yes, $scans of jsoniter-scala. Each element is parsed to a tree first"
  private val writingOfTrees = "Yes, from <code>Iterator</code> of trees"
  private val jsonWriter = "Yes, by <code>JsonWriter.streaming</code>. Each element is converted to a tree first"
  private val lazyIterable = "Yes, from <code>Iterable</code> that calculates elements when they are needed"
  private val visitor = "Only with your own <code>Visitor</code>"
  private val notFound = "Not found"
  private val blocking = "No, routines of jsoniter-scala block threads. See " +
    "<a href=\"../how-tos/huge-files.html#work-with-asynchronous-streams\">how to use them with asynchronous streams</a>"
  private val byZioStreams = "Only by ZIO streams, for example, made by <code>ZStream.fromInputStream</code>"
  private val own = Facts("jsoniter-scala", "jsoniter-scala", "", JsoniterScalaLibrary, all, allScala, byMacros,
    direct + ". Use trees of circe or play-json if you need them",
    s"Yes, $scans", "Yes, from <code>Iterator</code>", blocking, blocking, "No",
    "Speed, strict parsing, and safe defaults",
    ComparedOptions.jsoniterScala)
  private val others = Seq(
    Facts("borer", "borer", "https://github.com/sirthias/borer", BorerLibrary, all,
      "3. Older versions for 2.12 and 2.13", byMacros, "Optional",
      "Yes, by <code>Json.reader</code>", "Yes, by <code>writeIterator</code>", notFound, notFound, "CBOR",
      "The same codecs for CBOR and JSON",
      ComparedOptions.borer),
    Facts("circe", "circe", "https://github.com/circe/circe", CirceLibrary, all, allScala, byMacros,
      "Always",
      notFound, notFound,
      "Yes, with <a href=\"https://github.com/circe/circe-fs2\">circe-fs2</a>. Each element is parsed to a tree first", notFound,
      "YAML, with <a href=\"https://github.com/circe/circe-yaml\">circe-yaml</a>",
      "Editing of JSON trees, and a lot of integrations in the Typelevel ecosystem",
      ComparedOptions.circe),
    Facts("circe-jsoniter", "circe with jsoniter-scala", "../how-tos/circe.html", CirceJsoniterLibrary, all, allScala,
      "Derived at compile time by circe", "Always", readingOfTrees, writingOfTrees, blocking, blocking,
      "The same as for circe",
      "Existing code with circe, which should be faster and safer after a small change",
      ComparedOptions.circeJsoniter),
    Facts("fory-json-scala", "fory-json-scala", "https://fory.apache.org/docs/next/json/scala", ForyLibrary, "JVM",
      "2.13, 3", "Generated at runtime. Macros only list cases of sealed traits and enums", "Optional",
      "Yes, by <code>newArrayStreamDecoder</code>. But <code>fromJson</code> reads the whole stream to memory",
      "No, the whole JSON is kept in memory before writing to a stream", notFound, notFound,
      "Binary formats, with other modules of Apache Fory",
      "Projects that share data types with Java",
      ComparedOptions.foryJson),
    Facts("jackson-module-scala", "jackson-module-scala", "https://github.com/FasterXML/jackson-module-scala",
      JacksonLibrary, "JVM", allScala, "Reflection at runtime", "Optional", "Yes, by <code>readValues</code>",
      "Yes, from <code>Iterator</code>",
      "Only by the non-blocking parser of jackson-core, without codecs", notFound,
      "YAML, XML, CBOR, CSV, Avro, Protobuf, and more",
      "Java projects, a lot of formats, and types that are known only at runtime",
      ComparedOptions.jackson),
    Facts("json4s-jackson", "json4s-jackson", "https://github.com/json4s/json4s", Json4sJacksonLibrary, "JVM", allScala,
      "Reflection at runtime", "Always", notFound, jsonWriter, notFound, notFound, "XML",
      "Older projects, and types that are known only at runtime",
      ComparedOptions.json4sJackson),
    Facts("json4s-native", "json4s-native", "https://github.com/json4s/json4s", Json4sNativeLibrary, "JVM", allScala,
      "Reflection at runtime", "Always",
      "Not found. The pull parser keeps the whole text in memory", jsonWriter, notFound, notFound, "XML",
      "Older projects, and types that are known only at runtime",
      ComparedOptions.json4sNative),
    Facts("play-json", "play-json", "https://github.com/playframework/play-json", PlayJsonLibrary,
      "JVM, Scala.js. Scala Native in milestones", allScala, byMacros, "Always", notFound, notFound, notFound, notFound,
      "No",
      "Play applications, and editing of JSON trees",
      ComparedOptions.playJson),
    Facts("play-json-jsoniter", "play-json with jsoniter-scala", "https://github.com/evolution-gaming/play-json-tools",
      PlayJsonJsoniterLibrary,
      "JVM, Scala.js. It is published to <a href=\"https://evolution.jfrog.io/artifactory/public\">its own repository</a> only", allScala, "Derived at compile time by play-json", "Always",
      readingOfTrees, writingOfTrees, blocking, blocking, "No", "Existing code with play-json, which should be faster after a small change",
      ComparedOptions.playJsonJsoniter),
    Facts("smithy4s-json", "smithy4s-json", "https://github.com/disneystreaming/smithy4s", Smithy4sLibrary,
      "JVM, Scala.js. Scala Native for Scala 3", allScala,
      "Built at runtime when they are initialized, from schemas that are generated from Smithy models", "Optional",
      s"Yes, $scans of jsoniter-scala", "Yes, from <code>Iterator</code> by jsoniter-scala", blocking, blocking, "XML, Protobuf, and URL-encoded forms",
      "APIs that are described by Smithy. It uses jsoniter-scala inside",
      ComparedOptions.smithy4s),
    Facts("spray-json", "spray-json", "https://github.com/spray/spray-json", SprayJsonLibrary, "JVM", allScala,
      "A line of code for each class, like <code>jsonFormat2(User.apply)</code>", "Always", notFound, notFound, notFound,
      notFound, "No",
      "Existing Akka HTTP applications",
      ComparedOptions.sprayJson),
    Facts("upickle", "uPickle", "https://github.com/com-lihaoyi/upickle", UPickleLibrary, all, allScala, byMacros,
      "Optional", visitor, lazyIterable, notFound, notFound, "MessagePack", "Scripts, and other libraries of its author",
      ComparedOptions.uPickle),
    Facts("weepickle", "weePickle", "https://github.com/rallyhealth/weePickle", WeePickleLibrary, "JVM", allScala,
      byMacros, "Optional", visitor, lazyIterable, notFound, notFound, "YAML, XML, CBOR, MessagePack, and more",
      "Conversion between formats without trees",
      ComparedOptions.weePickle),
    Facts("zio-blocks", "zio-blocks", "https://github.com/zio/zio-blocks", ZioBlocksLibrary, "JVM, Scala.js", "2.13, 3",
      bySchemas, "Optional", "Only with your own <code>JsonCodec</code>", "Only with your own <code>JsonCodec</code>",
      notFound, notFound,
      "Avro, BSON, CSV, MessagePack, Thrift, XML, YAML, and more",
      "One schema for many formats",
      ComparedOptions.zioBlocks),
    Facts("zio-json", "zio-json", "https://github.com/zio/zio-json", ZioJsonLibrary, all, allScala, byMacros,
      "Optional", byZioStreams + " on JVM", "Only by ZIO streams on JVM", "Yes, with ZIO streams on JVM",
      "Yes, with ZIO streams on JVM", "YAML", "ZIO applications",
      ComparedOptions.zioJson),
    Facts("zio-schema-json", "zio-schema-json", "https://github.com/zio/zio-schema", ZioSchemaJsonLibrary, all,
      allScala, bySchemas, "Optional", byZioStreams, "Only by ZIO streams", "Yes, with ZIO streams",
      "Yes, with ZIO streams", "Avro, BSON, MessagePack, Protobuf, Thrift, XML",
      "One schema for many formats in ZIO applications",
      ComparedOptions.zioSchemaJson)
  )

  private final case class Row(title: String, sample: String, cell: Facts => String)

  private val digits = "9" * 200000
  private val nestedArrays = s"""{"name":"Ann","x":${"[" * 100000}${"]" * 100000},"age":1}""".getBytes(UTF_8)
  private val longString = s"""{"name":"${"x" * 25000000}","age":1}""".getBytes(UTF_8)
  private val sections: Seq[(String, Seq[Row])] = Seq(
    "Basics" -> Seq(
      Row("Choose it for", "", _.chooseFor),
      Row("Platforms", "", _.platforms),
      Row("Scala versions", "", _.scala),
      Row("Codecs", "", _.codecs),
      Row("Trees of JSON values", "Are they created when JSON is converted to your types?", _.tree),
      Row("Reading of huge arrays", "From a synchronous <code>java.io.InputStream</code>, without keeping of all JSON " +
        "or all elements in memory", _.reading),
      Row("Writing of huge arrays", "To a synchronous <code>java.io.OutputStream</code>, without keeping of all JSON " +
        "or all elements in memory", _.writing),
      Row("Reading of huge arrays from asynchronous streams", "From fs2, ZIO, or Pekko streams, without blocking of " +
        "threads", _.asyncReading),
      Row("Writing of huge arrays to asynchronous streams", "To fs2, ZIO, or Pekko streams, without blocking of " +
        "threads", _.asyncWriting),
      Row("Other formats", "", _.formats)
    ),
    "Wrong messages" -> Seq(
      user("Duplicated field", """{"name":"Ann","age":1,"age":2}"""),
      user("Missing field", """{"name":"Ann"}"""),
      user("<code>null</code> for a string", """{"name":null,"age":1}"""),
      user("Too big for <code>Int</code>", """{"name":"Ann","age":3000000000}"""),
      user("Fraction for <code>Int</code>", """{"name":"Ann","age":1.9}"""),
      user("String for <code>Int</code>", """{"name":"Ann","age":"1"}"""),
      user("Text after JSON", """{"name":"Ann","age":1} oops"""),
      Row("Line break in a string", "", f => accepts(f.library.user("{\"name\":\"A\nnn\",\"age\":1}".getBytes(UTF_8)))),
      Row("Broken UTF-8", "Byte <code>0xFF</code> in a string", f => accepts {
        f.library.user("""{"name":"A?n","age":1}""".getBytes(UTF_8).map(b => if (b == '?') 0xFF.toByte else b))
      }),
      Row("Half of a surrogate pair", code("""{"name":"\ud800","age":1}"""), f => accepts {
        f.library.user("{\"name\":\"\\ud800\",\"age\":1}".getBytes(UTF_8))
      }),
      Row("What errors show", "For " + code("""{"name":"Ann","age":[]}"""), f => errorDetails {
        f.library.user("""{"name":"Ann","age":[]}""".getBytes(UTF_8))
      })
    ),
    "Attacks" -> Seq(
      Row("200,000 digits for <code>BigInt</code>", "", f => accepts(amount(f.library, digits))),
      Row("Huge exponent for <code>BigInt</code>", code("""{"n":1e1000000}"""), f => accepts {
        amount(f.library, "1e1000000")
      }),
      Row("100,000 nested arrays in an unknown field", "", f => outcome {
        f.library.user(nestedArrays)
        "Skipped safely"
      })
    ),
    "JSON by default" -> Seq(
      Row("Missing field with a default value", code("""{"name":"Ann"}""") + " for " +
        code("""Settings(name: String, theme: String = "dark")"""), f => shown {
        f.library.settings("""{"name":"Ann"}""".getBytes(UTF_8))
      }),
      Row("Number with 40 digits", code("""{"n":1234567890123456789012345678901234567890}""") +
        " for <code>BigInt</code>. Are the last digits the same?", f => shown {
        amount(f.library, "1234567890123456789012345678901234567890")
      }),
      Row("Empty values", code("Order(1, None, Nil)"), f => written(f.library.order(Order(1, None, Nil)))),
      Row("Sealed trait", code("""Card("42"): Payment"""), f => derived(f.library.payment)(Card("42"))),
      Row("Named tuple", code("""(name = "Ann", age = 1)"""), f => derived(f.library.contact)((name = "Ann", age = 1))),
      Row("Date and time", code("Event(Instant)"), f => derived(f.library.event) {
        Event(Instant.parse("2026-12-31T12:30:45Z"))
      }),
      Row("Not a number", code("Ratio(Double.NaN)"), f => written(f.library.ratio(Ratio(Double.NaN))))
    ),
    "Compile-time configuration" -> Seq(
      option("Where codecs are configured", _.codecs),
      option("Names of all fields", _.names),
      option("Name of one field", _.name),
      option("Discriminator of sealed traits", _.discriminator, "How the name of the class is written"),
      Row("Default values for missing fields", "", f => {
        val isSupported = accepts(f.library.settings("""{"name":"Ann"}""".getBytes(UTF_8))) != error
        (isSupported, ComparedOptions.html(f.options.defaults)) match {
          case (true, _) => "Used by default"
          case (false, "") => notFound
          case (false, x) => s"Not used by default. Option: $x"
        }
      }),
      strictness("Errors for missing fields", """{"name":"Ann"}""", _.missing),
      strictness("Errors for <code>null</code> instead of a string", """{"name":null,"age":1}""", _.nulls),
      strictness("Errors for unknown fields", """{"name":"Ann","age":1,"x":2}""", _.unknown),
      strictness("Errors for duplicated fields", """{"name":"Ann","age":1,"age":2}""", _.duplicated),
      option("Writing of default and empty values", _.output),
      limit("Limits for big numbers", _.digits, library => amount(library, "9" * 20000),
        "Parsing of long numbers can take a lot of CPU time"),
      option("Limits for collections", _.collections, "Protect from messages that take a lot of memory or CPU time")
    ),
    "Runtime configuration" -> Seq(
      option("Indentation", _.indentation),
      option("Escaping of non-ASCII characters", _.ascii),
      strictness("Errors for text after JSON", """{"name":"Ann","age":1} oops""", _.tail),
      limit("Depth of nested values", _.depth, _.user(nestedArrays), "Protects from overflow of the stack"),
      limit("Length of strings", _.strings, _.user(longString), "The biggest string that is accepted"),
      option("Sizes of buffers", _.buffers, "Bigger buffers can be faster for big messages, smaller ones take less memory"),
      option("Details of errors", _.errors, "What is added to messages of errors, or removed from them")
    )
  )

  /** Tables for each library. Scripts show one of them, which is selected by a list in its header. */
  def tables: String = {
    warmUp()
    val ownCells = cells(own)
    others.map { other =>
      val rows = sections.zip(ownCells).zip(cells(other)).map { case (((title, rows), left), right) =>
        rows.indices.map { i =>
          val same = if (left(i) == right(i)) " class=\"same\"" else ""
          val sample = if (rows(i).sample.isEmpty) "" else s"<small>${rows(i).sample}</small>"
          s"""<tr$same><th scope="row">${rows(i).title}$sample</th><td>${left(i)}</td><td>${right(i)}</td></tr>"""
        }.mkString(
          s"<tbody>\n<tr class=\"section\"><th colspan=\"3\" scope=\"rowgroup\">$title</th></tr>\n",
          "\n", "\n</tbody>")
      }
      s"""<table class="versus" id="${other.id}" data-title="${other.title}">
         |<caption>jsoniter-scala and <a href="${other.url}">${other.title}</a></caption>
         |<thead><tr><th scope="col">Feature</th><th scope="col">jsoniter-scala</th>
         |<th scope="col">${other.title}</th></tr></thead>
         |${rows.mkString("\n")}
         |</table>""".stripMargin
    }.mkString("\n\n")
  }

  private def cells(facts: Facts): Seq[Seq[String]] = sections.map(_._2.map(_.cell(facts)))

  // Libraries should parse valid messages, otherwise errors for wrong ones prove nothing
  private def warmUp(): Unit = (own +: others).foreach { facts =>
    val library = facts.library
    val problems = Seq(
      library.user("""{"name":"Ann","age":1}""".getBytes(UTF_8)) == User("Ann", 1),
      library.user("""{"name":"Ann","x":[[1]],"age":1}""".getBytes(UTF_8)) == User("Ann", 1),
      library.settings("""{"name":"Ann","theme":"light"}""".getBytes(UTF_8)) == Settings("Ann", "light"),
      amount(library, "12") == Amount(12)
    ).zipWithIndex.collect { case (false, i) => i }
    if (problems.nonEmpty) sys.error(s"${facts.title} can't parse valid messages: ${problems.mkString(", ")}")
  }

  private def option(title: String, text: ComparedOptions => String, note: String = ""): Row = Row(title, note, f => text(f.options) match {
    case "" => notFound
    case x => ComparedOptions.html(x)
  })

  /** Finds limits that can't be changed, because there are no options for them. */
  private def limit(title: String, text: ComparedOptions => String, call: ComparedLibrary => Any,
                    note: String): Row = {
    val row = option(title, text, note)
    row.copy(cell = f =>
      if (text(f.options).isEmpty && accepts(call(f.library)) == error) "Fixed limit"
      else row.cell(f))
  }

  /** Shows what happens by default, and the option to change it. */
  private def strictness(title: String, json: String, text: ComparedOptions => String): Row = Row(title, "", f => {
    val isStrict = accepts(f.library.user(json.getBytes(UTF_8))) == error
    (isStrict, ComparedOptions.html(text(f.options))) match {
      case (true, "") => "Always"
      case (true, x) => s"Yes by default. Option: $x"
      case (false, "") => notFound
      case (false, x) => s"No by default. Option: $x"
    }
  })

  private def user(title: String, json: String): Row =
    Row(title, code(json), f => shown(f.library.user(json.getBytes(UTF_8))))

  /** By default, uPickle keeps big numbers in strings. */
  private def amount(library: ComparedLibrary, number: String): Amount = {
    val value = if (library == UPickleLibrary) "\"" + number + "\"" else number
    library.amount(s"""{"n":$value}""".getBytes(UTF_8))
  }

  private def shown(f: => Any): String = outcome(code(f.toString))

  private def written(f: => String): String = outcome(code(f))

  private def accepts(f: => Any): String = outcome {
    f
    "Accepted"
  }

  private def derived[A](write: Option[A => String])(x: A): String = write.fold("Needs extra code")(f => written(f(x)))

  private val error = "Error"

  /** Distinguishes refused messages from overflows of the stack, also when libraries wrap them by own exceptions. */
  private def outcome(f: => String): String =
    try f
    catch {
      case ex: Throwable if isStackOverflow(ex) => "<strong class=\"overflow\">StackOverflowError</strong>"
      case NonFatal(_) => error
    }

  private def isStackOverflow(ex: Throwable): Boolean =
    Iterator.iterate(ex)(_.getCause).takeWhile(_ ne null).exists(_.isInstanceOf[StackOverflowError])

  private def errorDetails(f: => Any): String =
    try {
      f
      "No error"
    } catch {
      case NonFatal(e) =>
        val message = String.valueOf(e.getMessage)
        val path = "\\bage\\b".r.findFirstIn(message).map(_ => "path to the field")
        val place = "(?i)(offset: |position |index=|column: )".r.findFirstIn(message).map(_ => "position in JSON")
        (path ++ place).mkString(" and ") match {
          case "" => "Expected type"
          case x => x.capitalize
        }
    }

  private def code(s: String): String = s"<code>${escape(s)}</code>"
}
