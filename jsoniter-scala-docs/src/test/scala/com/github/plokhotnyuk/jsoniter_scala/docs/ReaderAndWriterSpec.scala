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
import java.nio.charset.StandardCharsets.UTF_8
import java.nio.file.{Files, Paths}

/** Checks claims of `reference/reader-and-writer.md`. */
class ReaderAndWriterSpec extends DocsSpec {
  private def reading[A](f: JsonReader => A): JsonValueCodec[A] = new JsonValueCodec[A] {
    def decodeValue(in: JsonReader, default: A): A = f(in)

    def encodeValue(x: A, out: JsonWriter): Unit = out.encodeError("my error")

    def nullValue: A = null.asInstanceOf[A]
  }

  private def read[A](json: String)(f: JsonReader => A): A = readFromString(json, shortErrors)(using reading(f))

  private val readerMethods = classOf[JsonReader].getMethods.map(_.getName).toSet
  private val writerMethods = classOf[JsonWriter].getMethods.map(_.getName).toSet

  "Docs of the reader and writer" should {
    "mention only existing methods" in {
      val page = Seq("site/docs/reference", "jsoniter-scala-docs/site/docs/reference")
        .map(Paths.get(_, "reader-and-writer.md")).find(Files.exists(_)).get
      val names = "`(?:in\\.|out\\.)?((?:read|write|is|next|rollback|reset|set|skip|decode|encode|required|comma)\\w*)".r
        .findAllMatchIn(new String(Files.readAllBytes(page), UTF_8)).map(_.group(1)).toSet -- Set("readFrom", "writeTo")
      names.size should be > 30
      names -- readerMethods -- writerMethods -- Set("decodeValue", "encodeValue") shouldBe empty
    }
    "tell the truth about types that are supported in all forms" in {
      val types = Seq("Byte", "Short", "Int", "Long", "Float", "Double", "BigInt", "BigDecimal", "Boolean", "UUID", "Duration",
        "Instant", "LocalDate", "LocalDateTime", "LocalTime", "MonthDay", "OffsetDateTime", "OffsetTime", "Period", "Year",
        "YearMonth", "ZonedDateTime", "ZoneId", "ZoneOffset")
      for (t <- types) {
        readerMethods should contain("read" + t)
        readerMethods should contain("readKeyAs" + t)
      }
      for (t <- types.take(9)) readerMethods should contain("readStringAs" + t)
    }
    "tell the truth about default values" in {
      read("null")(_.readString("x")) shouldBe "x"
      parseError(read("null")(_.readString(null))) should startWith("expected '\"'")
      read("null")(_.readBigDecimal(BigDecimal(1))) shouldBe BigDecimal(1)
      read("null")(_.readLocalDate(java.time.LocalDate.EPOCH)) shouldBe java.time.LocalDate.EPOCH
      read("null") { in => in.nextToken(); in.readNullOrTokenError("x", '[') } shouldBe "x"
      parseError(read("null") { in => in.nextToken(); in.readNullOrTokenError(null: String, '[') }) shouldBe "expected '['"
      read("1" * 400)(_.readBigInt(null, 401)).bitLength should be > 1000
      parseError(read("1" * 400)(_.readBigInt(null))) should startWith("value exceeds limit for number of digits")
      read("1.55")(_.readBigDecimal(null, new java.math.MathContext(2), 10, 10)) shouldBe BigDecimal("1.6")
    }
    "tell the truth about the structure" in {
      read(" 1")(in => { val x = in.isNextToken('1'); (x, in.isCurrentToken('1')) }) shouldBe (true, true)
      read(" 12")(in => { in.nextToken(); in.rollbackToken(); in.readInt() }) shouldBe 12
      read("[1.2.3]")(_.skip()) shouldBe ()
      read("""{"a":[1],"b":2}""") { in =>
        in.nextToken()
        val r = (in.skipToKey("b"), in.readInt())
        in.nextToken()
        r
      } shouldBe (true, 2)
      read("""{"a":1}""") { in => in.nextToken(); in.skipToKey("b") } shouldBe false
      read("12") { in =>
        in.setMark()
        val x = in.readInt()
        in.rollbackToMark()
        x + in.readInt()
      } shouldBe 24
      // the second mark replaces the first one
      read("[1,2]") { in =>
        in.setMark()
        in.nextToken()
        in.readInt()
        in.setMark()
        in.rollbackToMark()
        try { in.rollbackToMark(); false }
        catch { case _: IllegalStateException => true }
        finally while (in.nextToken() != ']') ()
      } shouldBe true
    }
    "tell the truth about errors" in {
      val error = intercept[JsonReaderException](readFromString("1")(using reading(_.decodeError("my error"))))
      error.getMessage should startWith("my error, offset: 0x")
      error.getMessage should include("| 00000000 |")
      parseError(read("1")(_.decodeError("my error"))) shouldBe "my error"
      intercept[JsonWriterException](writeToString(1)(using reading(_.readInt()))).getMessage shouldBe "my error"
      parseError(read("1")(_.requiredFieldError("x"))) shouldBe "missing required field \"x\""
    }
    "tell the truth about raw values" in {
      given JsonValueCodec[String] = new JsonValueCodec[String] {
        def decodeValue(in: JsonReader, default: String): String = default

        def encodeValue(x: String, out: JsonWriter): Unit =
          if (x.isEmpty) out.writeRawVal("[1.2.3,}".getBytes) else out.writeNonEscapedAsciiVal(x)

        def nullValue: String = null
      }
      writeToString("") shouldBe "[1.2.3,}" // isn't checked
      writeToString("a\"b") shouldBe "\"a\"b\""
      isParsed[List[Int]]("[1]")(using JsonCodecMaker.make) shouldBe true
    }
  }
}
