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
import java.time._

/** Checks claims of `reference/reader-and-writer.md`. */
class ReaderAndWriterSpec extends DocsSpec {
  private def reading[A](f: JsonReader => A): JsonValueCodec[A] = new JsonValueCodec[A] {
    def decodeValue(in: JsonReader, default: A): A = f(in)

    def encodeValue(x: A, out: JsonWriter): Unit = out.encodeError("my error")

    def nullValue: A = null.asInstanceOf[A]
  }

  private def read[A](json: String)(f: JsonReader => A): A = readFromString(json, shortErrors)(using reading(f))

  private def write(f: JsonWriter => Unit): String = writeToString(())(using new JsonValueCodec[Unit] {
    def decodeValue(in: JsonReader, default: Unit): Unit = in.decodeError("my error")

    def encodeValue(x: Unit, out: JsonWriter): Unit = f(out)

    def nullValue: Unit = ()
  })

  private def isFailed(f: => Any): Boolean =
    try {
      f
      false
    } catch {
      case _: JsonReaderException => true
    }

  private val page = Seq("site/docs/reference", "jsoniter-scala-docs/site/docs/reference")
    .map(Paths.get(_, "reader-and-writer.md")).find(Files.exists(_)).get
  private val readerMethods = classOf[JsonReader].getMethods.map(_.getName).toSet
  private val writerMethods = classOf[JsonWriter].getMethods.map(_.getName).toSet

  "Docs of the reader and writer" should {
    "mention only existing methods" in {
      val names = "`(?:in\\.|out\\.)?((?:read|write|is|next|rollback|reset|set|skip|decode|encode|required|comma)\\w*)".r
        .findAllMatchIn(new String(Files.readAllBytes(page), UTF_8)).map(_.group(1)).toSet -- Set("readFrom", "writeTo", "readBytesAs")
      names.size should be > 30
      names -- readerMethods -- writerMethods -- Set("decodeValue", "encodeValue") shouldBe empty
    }
    "explain all methods" in {
      val text = new String(Files.readAllBytes(page), UTF_8)
      val types = "Byte|Char|Short|Int|Long|Float|Double|BigInt|BigDecimal|Boolean|String|UUID|Duration|Instant|LocalDate|" +
        "LocalDateTime|LocalTime|MonthDay|OffsetDateTime|OffsetTime|Period|Year|YearMonth|ZonedDateTime|ZoneId|ZoneOffset"
      // are `private[jsoniter_scala]`, but public in the bytecode
      val internal = Set("endOfInputOrError", "scanArray", "scanValueStream", "skipWhitespaces", "withoutBufReallocation",
        "writeToStringWithoutBufReallocation")
      // methods of these families are explained by the rule for their names
      val families = s"(read|readKeyAs|readStringAs|readBytesAs)($types)"
      val own = (c: Class[?]) => c.getDeclaredMethods.filter(m => java.lang.reflect.Modifier.isPublic(m.getModifiers))
        .map(_.getName).filter(!_.contains("$")).toSet
      (own(classOf[JsonReader]) ++ own(classOf[JsonWriter])).filter { name =>
        !internal(name) && !name.matches(families) && !s"\\b$name\\b".r.unanchored.matches(text)
      } shouldBe empty
    }
    "tell the truth about dates and times without quotes" in {
      read("2026-12-31")(_.readBytesAsLocalDate()) shouldBe LocalDate.of(2026, 12, 31)
      parseError(read(" 2026-12-31")(_.readBytesAsLocalDate())) should startWith("expected")
      isFailed(read("null")(_.readBytesAsLocalDate())) shouldBe true
      read("12:30,1") { in =>
        val x = in.readBytesAsLocalTime()
        (x, in.nextByte().toChar, in.readInt(), in.hasRemaining())
      } shouldBe (LocalTime.of(12, 30), ',', 1, false)
      read("PT1H30M")(_.readBytesAsDuration()) shouldBe Duration.ofMinutes(90)
      isFailed(read("PT1H30M,")(_.readBytesAsDuration())) shouldBe true
      read("Europe/Paris")(_.readBytesAsZoneId()) shouldBe ZoneId.of("Europe/Paris")
      isFailed(read("Europe/Paris,")(_.readBytesAsZoneId())) shouldBe true
      write { out =>
        out.writeArrayStart()
        out.writeVal(1)
        out.writeBytes(LocalDate.of(2026, 12, 31))
        out.writeArrayEnd()
      } shouldBe "[12026-12-31]" // without commas
    }
    "tell the truth about special values" in {
      read("1")(_.readNumber(null)) shouldBe (1L: java.lang.Long)
      read("12345678901234567890")(_.readNumber(null)) shouldBe new java.math.BigInteger("12345678901234567890")
      read("1.5")(_.readNumber(null)) shouldBe new java.math.BigDecimal("1.5")
      read("007")(_.readInt(isToken = false)) shouldBe 7
      parseError(read("007")(_.readInt())) should startWith("illegal number with leading zero")
      write { out =>
        out.writeObjectStart()
        out.writeTimestampKey(1, 500000000)
        out.writeTimestampVal(-1, 500000000)
        out.writeDecimal64Key(0x31A000000000000FL)
        out.writeTimestampValAsString(1, 5)
        out.writeDecimal64Key(0x31C0000000000005L)
        out.writeDecimal64ValAsString(0x31A000000000000FL)
        out.writeObjectEnd()
      } shouldBe """{"1.5":-0.5,"1.5":"1.000000005","5":"1.5"}"""
      read("\"1.5\"")(_.readStringAsDecimal64()) shouldBe 0x31A000000000000FL
      read("""{"1.5":1}""") { in => in.nextToken(); val x = in.readKeyAsDecimal64(); in.skip(); in.nextToken(); x } shouldBe
        0x31A000000000000FL
    }
    "tell the truth about the buffer of chars" in {
      read("\"abc\"") { in =>
        val len = in.readStringAsCharBuf()
        (len, in.charBufToHashCode(len) == "abc".hashCode, in.isCharBufEqualsTo(len, "abc"), in.isCharBufEqualsTo(len, "abd"))
      } shouldBe (3, true, true, false)
      JsonReader.toHashCode("abc".toCharArray, 3) shouldBe "abc".hashCode
      "a\"\\\n\u0410".map(JsonWriter.isNonEscapedAscii) shouldBe Seq(true, false, false, false, false)
      def matched(json: String): (Int, Boolean) = read(json) { in =>
        in.nextToken()
        val len = in.readKeyAsCharBufOrNonEscapedAsciiMatch("ab")
        val isEqual = len >= 0 && in.isCharBufEqualsTo(len, "ab")
        in.skip()
        in.nextToken()
        (len, isEqual)
      }
      matched("""{"ab":1}""") shouldBe (-1, false)
      matched("""{"cd":1}""") shouldBe (2, false)
      matched("""{"\u0061b":1}""") shouldBe (2, true)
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
      (JsonReader.bigIntDigitsLimit, JsonReader.bigDecimalDigitsLimit, JsonReader.bigDecimalScaleLimit) shouldBe (308, 308, 6178)
      JsonReader.bigDecimalMathContext shouldBe java.math.MathContext.DECIMAL128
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
      for ((f, message) <- Seq[(JsonReader => Nothing, String)](
        (_.commaError(), "expected ','"),
        (_.arrayStartOrNullError(), "expected '[' or null"),
        (_.arrayEndError(), "expected ']'"),
        (_.arrayEndOrCommaError(), "expected ']' or ','"),
        (_.objectStartOrNullError(), "expected '{' or null"),
        (_.objectEndOrCommaError(), "expected '}' or ','"),
        (_.requiredFieldError("x"), "missing required field \"x\""),
        (_.duplicatedKeyError("x"), "duplicated field \"x\""),
        (_.enumValueError("x"), "illegal enum value \"x\""),
        (_.discriminatorError(), "illegal discriminator"),
        (_.discriminatorValueError("x"), "illegal value of discriminator field \"x\""),
        (in => in.duplicatedKeyError(in.readStringAsCharBuf()), "duplicated field \"y\""),
        (in => in.unexpectedKeyError(in.readStringAsCharBuf()), "unexpected field \"y\""),
        (in => in.enumValueError(in.readStringAsCharBuf()), "illegal enum value \"y\"")
      )) parseError(read("\"y\"")(f)) shouldBe message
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
