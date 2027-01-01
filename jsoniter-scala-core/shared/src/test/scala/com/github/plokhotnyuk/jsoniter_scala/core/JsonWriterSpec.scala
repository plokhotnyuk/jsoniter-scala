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

package com.github.plokhotnyuk.jsoniter_scala.core

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets.UTF_8
import java.time._
import java.util.{Base64, UUID}
import com.github.plokhotnyuk.jsoniter_scala.core.GenUtils._
import org.scalacheck.Arbitrary.arbitrary
import org.scalacheck.Gen
import org.scalatest.wordspec.AnyWordSpec
import org.scalatest.matchers.should.Matchers
import org.scalatestplus.scalacheck.ScalaCheckPropertyChecks
import scala.util.Random

class JsonWriterSpec extends AnyWordSpec with Matchers with ScalaCheckPropertyChecks {
  "WriterConfig.<init>" should {
    "have handy defaults" in {
      WriterConfig.throwWriterExceptionWithStackTrace shouldBe false
      WriterConfig.indentionStep shouldBe 0
      WriterConfig.escapeUnicode shouldBe false
      WriterConfig.preferredBufSize shouldBe 32768
    }
    "throw exception in case for unsupported values of params" in {
      WriterConfig.withIndentionStep(0).indentionStep shouldBe 0
      assert(intercept[IllegalArgumentException](WriterConfig.withIndentionStep(-1))
        .getMessage.startsWith("'indentionStep' should be not less than 0"))
      WriterConfig.withPreferredBufSize(1).preferredBufSize shouldBe 1
      assert(intercept[IllegalArgumentException](WriterConfig.withPreferredBufSize(0))
        .getMessage.startsWith("'preferredBufSize' should be not less than 1"))
    }
  }
  "JsonWriter.isNonEscapedAscii" should {
    "return false for all escaped ASCII or non-ASCII chars" in {
      forAll(genChar, minSuccessful(10000)) { ch =>
        JsonWriter.isNonEscapedAscii(ch) shouldBe !isEscapedAscii(ch) && ch < 128
      }
    }
  }
  "JsonWriter.writeVal and JsonWriter.writeValAsString and and JsonWriter.writeKey for boolean" should {
    "write valid true and false values" in {
      def check(value: Boolean): Unit = {
        val s = value.toString
        withWriter(_.writeVal(value)) shouldBe s
        withWriter(_.writeValAsString(value)) shouldBe s""""$s""""
        withWriter(_.writeKey(value)) shouldBe s""""$s":"""
      }

      check(value = true)
      check(value = false)
    }
  }
  "JsonWriter.writeNonEscapedAsciiVal and JsonWriter.writeNonEscapedAsciiKey" should {
    "don't write null value" in {
      checkNullValue(_.writeNonEscapedAsciiVal(null.asInstanceOf[String]))
      checkNullKey(_.writeNonEscapedAsciiKey(null.asInstanceOf[String]))
    }
    "write string of Ascii chars which should not be escaped" in {
      def check(s: String): Unit = {
        withWriter(_.writeNonEscapedAsciiVal(s)) shouldBe s""""$s""""
        withWriter(_.writeNonEscapedAsciiKey(s)) shouldBe s""""$s":"""
      }

      forAll(Gen.listOf(genAsciiChar).map(_.mkString.filter(JsonWriter.isNonEscapedAscii)), minSuccessful(10000))(check)
    }
    "write substrings of Ascii chars which should not be escaped" in {
      def check(s: String): Unit = substrings(s).foreach { x =>
        withWriter(_.writeNonEscapedAsciiVal(x)) shouldBe s""""$s""""
        withWriter(_.writeNonEscapedAsciiKey(x)) shouldBe s""""$s":"""
        // small preferred buffers to write by chunks of longer strings
        withWriter(writerConfig.withPreferredBufSize(7))(_.writeNonEscapedAsciiVal(x)) shouldBe s""""$s""""
        withWriter(writerConfig.withPreferredBufSize(7))(_.writeNonEscapedAsciiKey(x)) shouldBe s""""$s":"""
      }

      (0 to 40).foreach(i => check(("0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ" * 2).substring(0, i)))
    }
  }
  "JsonWriter.writeVal and JsonWriter.writeKey for UUID" should {
    "don't write null value" in {
      checkNullValue(_.writeVal(null.asInstanceOf[UUID]))
      checkNullKey(_.writeKey(null.asInstanceOf[UUID]))
    }
    "write UUID as a string representation according to format that defined in IETF RFC4122 (section 3)" in {
      def check(x: UUID): Unit = {
        val s = x.toString
        withWriter(_.writeVal(x)) shouldBe s""""$s""""
        withWriter(_.writeKey(x)) shouldBe s""""$s":"""
      }

      forAll(genUUID, minSuccessful(10000))(check)
    }
  }
  "JsonWriter.writeVal and JsonWriter.writeKey for Duration" should {
    "don't write null value" in {
      checkNullValue(_.writeBytes(null.asInstanceOf[Duration]))
      checkNullValue(_.writeVal(null.asInstanceOf[Duration]))
      checkNullKey(_.writeKey(null.asInstanceOf[Duration]))
    }
    "write Duration as a string representation according to ISO-8601 format" in {
      def check(x: Duration, s: String): Unit = {
        withWriter(_.writeBytes(x)) shouldBe s
        withWriter { w => w.writeBytes(x); w.writeBytes(x) } shouldBe s + s
        withWriter(_.writeVal(x)) shouldBe s""""$s""""
        withWriter(_.writeKey(x)) shouldBe s""""$s":"""
      }

      check(Duration.ZERO, "PT0S")
      check(Duration.ofSeconds(-60, -1), "PT-1M-0.000000001S")
      check(Duration.ofSeconds(-60, 1), "PT-59.999999999S")
      check(Duration.ofSeconds(-60, 20000000000L), "PT-40S")
      check(Duration.ofSeconds(Long.MinValue), "PT-2562047788015215H-30M-8S")
      check(Duration.ofSeconds(Long.MinValue, 1), "PT-2562047788015215H-30M-7.999999999S")
      check(Duration.ofSeconds(Long.MaxValue, 999999999), "PT2562047788015215H30M7.999999999S")
      check(Duration.ofHours(1677721699999999L), "PT1677721699999999H")
      check(Duration.ofHours(-1677721699999999L), "PT-1677721699999999H")
      forAll(genDuration, minSuccessful(10000))(x => check(x, x.toString))
    }
  }
  "JsonWriter.writeVal and JsonWriter.writeKey for Instant" should {
    "don't write null value" in {
      checkNullValue(_.writeBytes(null.asInstanceOf[Instant]))
      checkNullValue(_.writeVal(null.asInstanceOf[Instant]))
      checkNullKey(_.writeKey(null.asInstanceOf[Instant]))
    }
    "write Instant as a string representation according to ISO-8601 format" in {
      def check(x: Instant): Unit = {
        val s = x.toString
        withWriter(_.writeBytes(x)) shouldBe s
        withWriter { w => w.writeBytes(x); w.writeBytes(x) } shouldBe s + s
        withWriter(_.writeVal(x)) shouldBe s""""$s""""
        withWriter(_.writeKey(x)) shouldBe s""""$s":"""
      }

      check(Instant.MAX)
      check(Instant.MIN)
      check(Instant.EPOCH)
      check(Instant.parse("1969-01-01T00:00:00Z"))
      check(Instant.parse("1969-12-31T00:00:00Z"))
      check(Instant.parse("1969-12-31T23:59:59Z"))
      forAll(genInstant, minSuccessful(10000))(check)
    }
  }
  "JsonWriter.writeVal and JsonWriter.writeKey for LocalDate" should {
    "don't write null value" in {
      checkNullValue(_.writeBytes(null.asInstanceOf[LocalDate]))
      checkNullValue(_.writeVal(null.asInstanceOf[LocalDate]))
      checkNullKey(_.writeKey(null.asInstanceOf[LocalDate]))
    }
    "write LocalDate as a string representation according to ISO-8601 format" in {
      def check(x: LocalDate): Unit = {
        val s = x.toString
        withWriter(_.writeBytes(x)) shouldBe s
        withWriter { w => w.writeBytes(x); w.writeBytes(x) } shouldBe s + s
        withWriter(_.writeVal(x)) shouldBe s""""$s""""
        withWriter(_.writeKey(x)) shouldBe s""""$s":"""
      }

      check(LocalDate.MAX)
      check(LocalDate.MIN)
      forAll(genLocalDate, minSuccessful(10000))(check)
    }
  }
  "JsonWriter.writeVal and JsonWriter.writeKey for LocalDateTime" should {
    "don't write null value" in {
      checkNullValue(_.writeBytes(null.asInstanceOf[LocalDateTime]))
      checkNullValue(_.writeVal(null.asInstanceOf[LocalDateTime]))
      checkNullKey(_.writeKey(null.asInstanceOf[LocalDateTime]))
    }
    "write LocalDateTime as a string representation according to ISO-8601 format" in {
      def check(x: LocalDateTime): Unit = {
        val s = x.toString
        withWriter(_.writeBytes(x)) shouldBe s
        withWriter { w => w.writeBytes(x); w.writeBytes(x) } shouldBe s + s
        withWriter(_.writeVal(x)) shouldBe s""""$s""""
        withWriter(_.writeKey(x)) shouldBe s""""$s":"""
      }

      check(LocalDateTime.MAX)
      check(LocalDateTime.MIN)
      forAll(genLocalDateTime, minSuccessful(10000))(check)
    }
  }
  "JsonWriter.writeVal and JsonWriter.writeKey for LocalTime" should {
    "don't write null value" in {
      checkNullValue(_.writeBytes(null.asInstanceOf[LocalTime]))
      checkNullValue(_.writeVal(null.asInstanceOf[LocalTime]))
      checkNullKey(_.writeKey(null.asInstanceOf[LocalTime]))
    }
    "write LocalTime as a string representation according to ISO-8601 format" in {
      def check(x: LocalTime): Unit = {
        val s = x.toString
        withWriter(_.writeBytes(x)) shouldBe s
        withWriter { w => w.writeBytes(x); w.writeBytes(x) } shouldBe s + s
        withWriter(_.writeVal(x)) shouldBe s""""$s""""
        withWriter(_.writeKey(x)) shouldBe s""""$s":"""
      }

      check(LocalTime.MAX)
      check(LocalTime.MIN)
      forAll(genLocalTime, minSuccessful(10000))(check)
    }
  }
  "JsonWriter.writeVal and JsonWriter.writeKey for MonthDay" should {
    "don't write null value" in {
      checkNullValue(_.writeBytes(null.asInstanceOf[MonthDay]))
      checkNullValue(_.writeVal(null.asInstanceOf[MonthDay]))
      checkNullKey(_.writeKey(null.asInstanceOf[MonthDay]))
    }
    "write MonthDay as a string representation according to ISO-8601 format" in {
      def check(x: MonthDay): Unit = {
        val s = x.toString
        withWriter(_.writeBytes(x)) shouldBe s
        withWriter { w => w.writeBytes(x); w.writeBytes(x) } shouldBe s + s
        withWriter(_.writeVal(x)) shouldBe s""""$s""""
        withWriter(_.writeKey(x)) shouldBe s""""$s":"""
      }

      check(MonthDay.of(12, 31))
      check(MonthDay.of(1, 1))
      forAll(genMonthDay, minSuccessful(10000))(check)
    }
  }
  "JsonWriter.writeVal and JsonWriter.writeKey for OffsetDateTime" should {
    "don't write null value" in {
      checkNullValue(_.writeBytes(null.asInstanceOf[OffsetDateTime]))
      checkNullValue(_.writeVal(null.asInstanceOf[OffsetDateTime]))
      checkNullKey(_.writeKey(null.asInstanceOf[OffsetDateTime]))
    }
    "write OffsetDateTime as a string representation according to ISO-8601 format" in {
      def check(x: OffsetDateTime): Unit = {
        val s = x.toString
        withWriter(_.writeBytes(x)) shouldBe s
        withWriter { w => w.writeBytes(x); w.writeBytes(x) } shouldBe s + s
        withWriter(_.writeVal(x)) shouldBe s""""$s""""
        withWriter(_.writeKey(x)) shouldBe s""""$s":"""
      }

      check(OffsetDateTime.MAX)
      check(OffsetDateTime.MIN)
      forAll(genOffsetDateTime, minSuccessful(10000))(check)
    }
  }
  "JsonWriter.writeVal and JsonWriter.writeKey for OffsetTime" should {
    "don't write null value" in {
      checkNullValue(_.writeBytes(null.asInstanceOf[OffsetTime]))
      checkNullValue(_.writeVal(null.asInstanceOf[OffsetTime]))
      checkNullKey(_.writeKey(null.asInstanceOf[OffsetTime]))
    }
    "write OffsetTime as a string representation according to ISO-8601 format" in {
      def check(x: OffsetTime): Unit = {
        val s = x.toString
        withWriter(_.writeBytes(x)) shouldBe s
        withWriter { w => w.writeBytes(x); w.writeBytes(x) } shouldBe s + s
        withWriter(_.writeVal(x)) shouldBe s""""$s""""
        withWriter(_.writeKey(x)) shouldBe s""""$s":"""
      }

      check(OffsetTime.MAX)
      check(OffsetTime.MIN)
      forAll(genOffsetTime, minSuccessful(10000))(check)
    }
  }
  "JsonWriter.writeVal and JsonWriter.writeKey for Period" should {
    "don't write null value" in {
      checkNullValue(_.writeBytes(null.asInstanceOf[Period]))
      checkNullValue(_.writeVal(null.asInstanceOf[Period]))
      checkNullKey(_.writeKey(null.asInstanceOf[Period]))
    }
    "write Period as a string representation according to ISO-8601 format" in {
      def check(x: Period): Unit = {
        val s = x.toString
        withWriter(_.writeBytes(x)) shouldBe s
        withWriter { w => w.writeBytes(x); w.writeBytes(x) } shouldBe s + s
        withWriter(_.writeVal(x)) shouldBe s""""$s""""
        withWriter(_.writeKey(x)) shouldBe s""""$s":"""
      }

      check(Period.ZERO)
      check(Period.of(Int.MinValue, Int.MinValue, Int.MinValue))
      check(Period.of(Int.MaxValue, Int.MaxValue, Int.MaxValue))
      forAll(genPeriod, minSuccessful(10000))(check)
    }
  }
  "JsonWriter.writeVal and JsonWriter.writeKey for Year" should {
    "don't write null value" in {
      checkNullValue(_.writeBytes(null.asInstanceOf[Year]))
      checkNullValue(_.writeVal(null.asInstanceOf[Year]))
      checkNullKey(_.writeKey(null.asInstanceOf[Year]))
    }
    "write Year as a string representation according to ISO-8601 format" in {
      def check(x: Year): Unit = {
        val s = toISO8601(x)
        withWriter(_.writeBytes(x)) shouldBe s
        withWriter { w => w.writeBytes(x); w.writeBytes(x) } shouldBe s + s
        withWriter(_.writeVal(x)) shouldBe s""""$s""""
        withWriter(_.writeKey(x)) shouldBe s""""$s":"""
      }

      check(Year.of(Year.MAX_VALUE))
      check(Year.of(Year.MIN_VALUE))
      forAll(genYear, minSuccessful(10000))(check)
    }
  }
  "JsonWriter.writeVal and JsonWriter.writeKey for YearMonth" should {
    "don't write null value" in {
      checkNullValue(_.writeBytes(null.asInstanceOf[YearMonth]))
      checkNullValue(_.writeVal(null.asInstanceOf[YearMonth]))
      checkNullKey(_.writeKey(null.asInstanceOf[YearMonth]))
    }
    "write YearMonth as a string representation according to ISO-8601 format" in {
      def check(x: YearMonth): Unit = {
        val s = toISO8601(x)
        withWriter(_.writeBytes(x)) shouldBe s
        withWriter { w => w.writeBytes(x); w.writeBytes(x) } shouldBe s + s
        withWriter(_.writeVal(x)) shouldBe s""""$s""""
        withWriter(_.writeKey(x)) shouldBe s""""$s":"""
      }

      check(YearMonth.of(Year.MAX_VALUE, 12))
      check(YearMonth.of(Year.MIN_VALUE, 1))
      forAll(genYearMonth, minSuccessful(10000))(check)
    }
  }
  "JsonWriter.writeVal and JsonWriter.writeKey for ZonedDateTime" should {
    "don't write null value" in {
      checkNullValue(_.writeBytes(null.asInstanceOf[ZonedDateTime]))
      checkNullValue(_.writeVal(null.asInstanceOf[ZonedDateTime]))
      checkNullKey(_.writeKey(null.asInstanceOf[ZonedDateTime]))
    }
    "write ZonedDateTime as a string representation according to ISO-8601 format with optional IANA timezone identifier in JDK format" in {
      def check(x: ZonedDateTime): Unit = {
        val s = x.toString
        withWriter(_.writeBytes(x)) shouldBe s
        withWriter { w => w.writeBytes(x); w.writeBytes(x) } shouldBe s + s
        withWriter(_.writeVal(x)) shouldBe s""""$s""""
        withWriter(_.writeKey(x)) shouldBe s""""$s":"""
      }

      check(ZonedDateTime.of(LocalDateTime.MAX, ZoneOffset.MAX))
      check(ZonedDateTime.of(LocalDateTime.MIN, ZoneOffset.MIN))
      forAll(genZonedDateTime, minSuccessful(10000))(check)
    }
  }
  "JsonWriter.writeVal and JsonWriter.writeKey for ZoneOffset" should {
    "don't write null value" in {
      checkNullValue(_.writeBytes(null.asInstanceOf[ZoneOffset]))
      checkNullValue(_.writeVal(null.asInstanceOf[ZoneOffset]))
      checkNullKey(_.writeKey(null.asInstanceOf[ZoneOffset]))
    }
    "write ZoneOffset as a string representation according to ISO-8601 format" in {
      def check(x: ZoneOffset): Unit = {
        val s = x.toString
        withWriter(_.writeBytes(x)) shouldBe s
        withWriter { w => w.writeBytes(x); w.writeBytes(x) } shouldBe s + s
        withWriter(_.writeVal(x)) shouldBe s""""$s""""
        withWriter(_.writeKey(x)) shouldBe s""""$s":"""
      }

      check(ZoneOffset.MAX)
      check(ZoneOffset.MIN)
      forAll(genZoneOffset, minSuccessful(10000))(check)
    }
  }
  "JsonWriter.writeVal and JsonWriter.writeKey for ZoneId" should {
    "don't write null value" in {
      checkNullValue(_.writeBytes(null.asInstanceOf[ZoneId]))
      checkNullValue(_.writeVal(null.asInstanceOf[ZoneId]))
      checkNullKey(_.writeKey(null.asInstanceOf[ZoneId]))
    }
    "write ZoneId as a string representation according to ISO-8601 format for timezone offset or JDK format for IANA timezone identifier" in {
      def check(x: ZoneId): Unit = {
        val s = x.toString
        withWriter(_.writeBytes(x)) shouldBe s
        withWriter { w => w.writeBytes(x); w.writeBytes(x) } shouldBe s + s
        withWriter(_.writeVal(x)) shouldBe s""""$s""""
        withWriter(_.writeKey(x)) shouldBe s""""$s":"""
      }

      check(ZoneOffset.MAX)
      check(ZoneOffset.MIN)
      forAll(genZoneId, minSuccessful(10000))(check)
    }
  }
  "JsonWriter.writeVal and JsonWriter.writeKey for string" should {
    "don't write null value" in {
      checkNullValue(_.writeVal(null.asInstanceOf[String]))
      checkNullKey(_.writeKey(null.asInstanceOf[String]))
    }
    "write substrings with chars that should be escaped or encoded" in {
      def check(s: String, escapeUnicode: Boolean): Unit = {
        val expected = s.flatMap(ch => if (isEscapedAscii(ch) || (escapeUnicode && ch >= 0x80)) toEscaped(ch) else ch.toString)
        substrings(s).foreach { x =>
          withWriter(writerConfig.withEscapeUnicode(escapeUnicode))(_.writeVal(x)) shouldBe s""""$expected""""
          withWriter(writerConfig.withEscapeUnicode(escapeUnicode))(_.writeKey(x)) shouldBe s""""$expected":"""
        }
      }

      (0 to 40).foreach { i =>
        Seq("", "\"", "\\", "\b", "\u0000", "\u001f", "\u007f", "\u0080", "ó", "\u00ff", "Є", "Ł", "\ud83d\ude00", "中", "\uffff",
          "\"cc\"", "óccccccc\n", "óЄ中\ud83d\ude00", "中c\nccccó").foreach { cs =>
          check("a" * i + cs + "b" * (40 - i), escapeUnicode = false)
          check("a" * i + cs + "b" * (40 - i), escapeUnicode = true)
        }
      }
    }
    "write string of Unicode chars which are non-surrogate and should not be escaped" in {
      def check(s: String): Unit = {
        withWriter(_.writeVal(s)) shouldBe s""""$s""""
        withWriter(_.writeKey(s)) shouldBe s""""$s":"""
      }

      check("Oó!")
      (0 to 16).foreach(i => "óЄŁ".foreach(ch => check("a" * i + ch + "b" * (16 - i))))
      forAll(arbitrary[String], minSuccessful(10000)) { s =>
        whenever(s.forall(ch => !Character.isSurrogate(ch) && !isEscapedAscii(ch))) {
          check(s)
        }
      }
    }
    "write strings with chars that should be escaped" in {
      def check(s: String, escapeUnicode: Boolean, f: String => String = _.flatMap(toEscaped)): Unit = {
        withWriter(writerConfig.withEscapeUnicode(escapeUnicode))(_.writeVal(s)) shouldBe s""""${f(s)}""""
        withWriter(writerConfig.withEscapeUnicode(escapeUnicode))(_.writeKey(s)) shouldBe s""""${f(s)}":"""
      }

      check("Oó!", escapeUnicode = true, _ => "O\\u00f3!")
      check("Є!", escapeUnicode = true, _ => "\\u0404!")
      (0 to 16).foreach { i =>
        "\"\\\b\u0000\u001f\u007fóЄŁ".foreach { ch =>
          check("a" * i + ch + "b" * (16 - i), escapeUnicode = true, _ => "a" * i + toEscaped(ch) + "b" * (16 - i))
        }
        "\"\\\b\u0000\u001f\u007f".foreach { ch =>
          check("a" * i + ch + "b" * (16 - i), escapeUnicode = false, _ => "a" * i + toEscaped(ch) + "b" * (16 - i))
        }
      }
      forAll(Gen.listOf(genEscapedAsciiChar).map(_.mkString), Gen.oneOf(true, false), minSuccessful(10000)) {
        (s, escapeUnicode) => check(s, escapeUnicode)
      }
    }
    "write strings with escaped Unicode chars when it is specified by provided writer config" in {
      def check(s: String, f: String => String = _.flatMap(toEscaped(_))): Unit = {
        withWriter(writerConfig.withEscapeUnicode(true))(_.writeVal(s)) shouldBe s""""${f(s)}""""
        withWriter(writerConfig.withEscapeUnicode(true))(_.writeKey(s)) shouldBe s""""${f(s)}":"""
      }

      forAll(minSuccessful(10000)) { (s: String) =>
        whenever(s.forall(ch => isEscapedAscii(ch) || ch >= 128)) {
          check(s)
        }
      }
    }
    "write strings with valid character surrogate pair" in {
      def check(s: String): Unit = {
        withWriter(_.writeVal(s)) shouldBe s""""$s""""
        withWriter(_.writeKey(s)) shouldBe s""""$s":"""
        withWriter(writerConfig.withEscapeUnicode(true))(_.writeVal(s)) shouldBe s""""${s.flatMap(toEscaped)}""""
        withWriter(writerConfig.withEscapeUnicode(true))(_.writeKey(s)) shouldBe s""""${s.flatMap(toEscaped)}":"""
      }

      forAll(genHighSurrogateChar, genLowSurrogateChar, minSuccessful(10000)) { (ch1, ch2) =>
        check(ch1.toString + ch2.toString)
      }
    }
    "write string with mixed Latin-1 characters when escaping of Unicode chars is turned on" in {
      withWriter(writerConfig.withEscapeUnicode(true))(_.writeVal("ї\bc\u0000")) shouldBe "\"\\u0457\\bc\\u0000\""
      withWriter(writerConfig.withEscapeUnicode(true))(_.writeKey("ї\bc\u0000")) shouldBe "\"\\u0457\\bc\\u0000\":"
    }
    "write string with mixed UTF-8 characters when escaping of Unicode chars is turned off" in {
      withWriter(_.writeVal("ї\bc\u0000")) shouldBe "\"ї\\bc\\u0000\""
      withWriter(_.writeKey("ї\bc\u0000")) shouldBe "\"ї\\bc\\u0000\":"
    }
    "throw i/o exception in case of illegal character surrogate pair" in {
      def checkError(s: String, escapeUnicode: Boolean): Unit = {
        assert(intercept[JsonWriterException](withWriter(writerConfig.withEscapeUnicode(escapeUnicode))(_.writeVal(s)))
          .getMessage.startsWith("illegal char sequence of surrogate pair"))
        assert(intercept[JsonWriterException](withWriter(writerConfig.withEscapeUnicode(escapeUnicode))(_.writeKey(s)))
          .getMessage.startsWith("illegal char sequence of surrogate pair"))
      }

      forAll(genSurrogateChar, Gen.oneOf(true, false), minSuccessful(100)) { (ch, escapeUnicode) =>
        checkError(ch.toString, escapeUnicode)
        checkError(ch.toString + ch.toString, escapeUnicode)
      }
      forAll(genLowSurrogateChar, genHighSurrogateChar, Gen.oneOf(true, false), minSuccessful(100)) {
        (ch1, ch2, escapeUnicode) => checkError(ch1.toString + ch2.toString, escapeUnicode)
      }
    }
  }
  "JsonWriter.writeVal and JsonWriter.writeKey for char" should {
    "write string with Unicode chars which are non-surrogate or should not be escaped" in {
      forAll(genChar, minSuccessful(10000)) { ch =>
        whenever(!Character.isSurrogate(ch) && !isEscapedAscii(ch)) {
          withWriter(_.writeVal(ch)) shouldBe s""""$ch""""
          withWriter(_.writeKey(ch)) shouldBe s""""$ch":"""
        }
      }
    }
    "write string with chars that should be escaped" in {
      forAll(genEscapedAsciiChar, minSuccessful(10000)) { ch =>
        withWriter(_.writeVal(ch)) shouldBe s""""${toEscaped(ch)}""""
        withWriter(_.writeKey(ch)) shouldBe s""""${toEscaped(ch)}":"""
      }
      forAll(genNonAsciiChar, minSuccessful(10000)) { ch =>
        whenever(!Character.isSurrogate(ch)) {
          withWriter(writerConfig.withEscapeUnicode(true))(_.writeVal(ch)) shouldBe s""""${toEscaped(ch)}""""
          withWriter(writerConfig.withEscapeUnicode(true))(_.writeKey(ch)) shouldBe s""""${toEscaped(ch)}":"""
        }
      }
    }
    "write string with escaped Unicode chars when it is specified by provided writer config" in {
      forAll(genChar, minSuccessful(10000)) { ch =>
        whenever(isEscapedAscii(ch) || ch >= 128 && !Character.isSurrogate(ch)) {
          withWriter(writerConfig.withEscapeUnicode(true))(_.writeVal(ch)) shouldBe s""""${toEscaped(ch)}""""
          withWriter(writerConfig.withEscapeUnicode(true))(_.writeKey(ch)) shouldBe s""""${toEscaped(ch)}":"""
        }
      }
    }
    "throw i/o exception in case of surrogate pair character" in {
      forAll(genSurrogateChar, Gen.oneOf(true, false)) { (ch, escapeUnicode) =>
        assert(intercept[JsonWriterException](withWriter(writerConfig.withEscapeUnicode(escapeUnicode))(_.writeVal(ch)))
          .getMessage.startsWith("illegal char sequence of surrogate pair"))
        assert(intercept[JsonWriterException](withWriter(writerConfig.withEscapeUnicode(escapeUnicode))(_.writeKey(ch)))
          .getMessage.startsWith("illegal char sequence of surrogate pair"))
      }
    }
  }
  "JsonWriter.writeVal and JsonWriter.writeValAsString and JsonWriter.writeKey for byte" should {
    "write any short values" in {
      def check(n: Byte): Unit = {
        val s = n.toString
        withWriter(_.writeVal(n)) shouldBe s
        withWriter(_.writeValAsString(n)) shouldBe s""""$s""""
        withWriter(_.writeKey(n)) shouldBe s""""$s":"""
      }

      forAll(arbitrary[Byte], minSuccessful(1000))(check)
    }
  }
  "JsonWriter.writeVal and JsonWriter.writeValAsString and JsonWriter.writeKey for short" should {
    "write any short values" in {
      def check(n: Short): Unit = {
        val s = n.toString
        withWriter(_.writeVal(n)) shouldBe s
        withWriter(_.writeValAsString(n)) shouldBe s""""$s""""
        withWriter(_.writeKey(n)) shouldBe s""""$s":"""
      }

      forAll(arbitrary[Short], minSuccessful(10000))(check)
    }
  }
  "JsonWriter.writeVal and JsonWriter.writeValAsString and JsonWriter.writeKey for int" should {
    "write any int values" in {
      def check(n: Int): Unit = {
        val s = n.toString
        withWriter(_.writeVal(n)) shouldBe s
        withWriter(_.writeValAsString(n)) shouldBe s""""$s""""
        withWriter(_.writeKey(n)) shouldBe s""""$s":"""
      }

      forAll(arbitrary[Int], minSuccessful(10000))(check)
    }
  }
  "JsonWriter.writeVal and JsonWriter.writeValAsString and JsonWriter.writeKey for long" should {
    "write any long values" in {
      def check(n: Long): Unit = {
        val s = n.toString
        withWriter(_.writeVal(n)) shouldBe s
        withWriter(_.writeValAsString(n)) shouldBe s""""$s""""
        withWriter(_.writeKey(n)) shouldBe s""""$s":"""
      }

      Array(
        1405345091900L, // See: https://github.com/plokhotnyuk/jsoniter-scala/issues/1247
        6950401124099999999L,
        7379897853799999999L,
        7809394583499999999L,
        8238891313199999999L,
        8317344762099999998L,
        8668388042899999999L,
        8746841491799999998L,
        9097884772599999999L,
        9176338221499999998L
      ).foreach(check) // See: https://github.com/plokhotnyuk/jsoniter-scala/issues/915
      forAll(arbitrary[Int], minSuccessful(10000))(n => check(n.toLong))
      forAll(arbitrary[Long], minSuccessful(10000))(check)
    }
  }
  "JsonWriter.writeVal and JsonWriter.writeValAsString and JsonWriter.writeKey for float" should {
    "write finite float values" in {
      def check(n: Float): Unit = {
        val es = n.toString
        val s = withWriter(_.writeVal(n))
        val l = s.length
        val i = s.indexOf('.')
        java.lang.Float.floatToRawIntBits(s.toFloat) shouldBe java.lang.Float.floatToRawIntBits(n)
        l should be <= es.length + {
          if (TestUtils.isJS) {
            if (es.indexOf('.') < 0) 3 // formatting differs from JS for floats represented as whole numbers
            else 0 // rounding and formatting isn't worse than in JS for floats represented in decimal or scientific notation
          } else 0 // rounding and formatting isn't worse than in JVM or Native
        }
        i should be > 0 // has the '.' character inside
        Character.isDigit(s.charAt(i - 1)) shouldBe true // has a digit before the '.' character
        Character.isDigit(s.charAt(i + 1)) shouldBe true // has a digit after the '.' character
        withWriter(_.writeValAsString(n)) shouldBe s""""$s""""
        withWriter(_.writeKey(n)) shouldBe s""""$s":"""
      }

      check(0.0f)
      check(-0.0f)
      check(1.0f)
      check(-1.0f)
      check(1.0E7f)
      check(java.lang.Float.intBitsToFloat(0x800000)) // subnormal
      check(9999999.0f)
      check(0.001f)
      check(0.0009999999f)
      check(Float.MinValue)
      check(Float.MinPositiveValue)
      check(Float.MaxValue)
      check(3.3554448E7f)
      check(8.999999E9f)
      check(3.4366717E10f)
      check(4.7223665E21f)
      check(8388608.0f)
      check(1.6777216E7f)
      check(3.3554436E7f)
      check(6.7131496E7f)
      check(1.9310392E-38f)
      check(-2.47E-43f)
      check(1.993244E-38f)
      check(4103.9003f)
      check(5.3399997E9f)
      check(6.0898E-39f)
      check(0.0010310042f)
      check(2.8823261E17f)
      check(7.038531E-26f)
      check(9.2234038E17f)
      check(6.7108872E7f)
      check(1.0E-44f)
      check(2.816025E14f)
      check(9.223372E18f)
      check(1.5846085E29f)
      check(1.1811161E19f)
      check(5.368709E18f)
      check(4.6143165E18f)
      check(0.007812537f)
      check(1.4E-45f)
      check(1.18697724E20f)
      check(1.00014165E-36f)
      check(200f)
      check(3.3554432E7f)
      check(1.26217745E-29f)
      check(1.5474251E26f)
      check(1.2379401E27f)
      (1 to 8).foreach { n => // whole numbers with different number of digits
        check("12345678".take(n).toFloat)
        check(-"98765432".take(n).toFloat)
      }
      forAll(arbitrary[Int], minSuccessful(10000))(n => check(n.toFloat))
      forAll(arbitrary[Int], minSuccessful(10000)) { n =>
        val x = java.lang.Float.intBitsToFloat(n)
        whenever(java.lang.Float.isFinite(x)) {
          check(x)
        }
      }
//      (0 to Int.MaxValue).foreach { n =>
//        val x = java.lang.Float.intBitsToFloat(n)
//        if (java.lang.Float.isFinite(x)) {
//          try check(x) catch { case _: Throwable => println(x) }
//        }
//      }
      forAll(genFiniteFloat, minSuccessful(10000))(check)
    }
    "write float values exactly as expected" in {
      def check(n: Float, s: String): Unit = {
        n shouldBe s.toFloat
        withWriter(_.writeVal(n)) shouldBe s
        withWriter(_.writeValAsString(n)) shouldBe s""""$s""""
        withWriter(_.writeKey(n)) shouldBe s""""$s":"""
      }

      check(1.0E-43f, "1.0E-43")
      check(1.0E-45f, "1.0E-45")
      check(7.1E10f, "7.1E10") // Java serializes it to "7.0999998E10" (string of redundant 9s)
      check(1.1E15f, "1.1E15") // Java serializes it to "1.09999998E15" (string of redundant 9s)
      check(1.0E17f, "1.0E17") // Java serializes it to "9.9999998E16" (string of redundant 9s)
      check(6.3E9f, "6.3E9") // Java serializes it to "6.3000003E9" (string of redundant 0s)
      check(3.0E10f, "3.0E10") // Java serializes it to "3.0000001E10" (string of redundant 0s)
      check(1.1E10f, "1.1E10") // Java serializes it to "1.10000005E10" (string of redundant 0s)
      check(0.0014648438f, "0.0014648438") // exact tie, should be rounded to even
      (1 to 7).foreach { n => // decimal notation with a single fractional digit
        val s = "1234567".take(n) + ".5"
        check(s.toFloat, s)
        check(-s.toFloat, "-" + s)
      }
    }
    "write round-even float values" in {
      def check(n: Float, s: String): Unit = {
        withWriter(_.writeVal(n)) shouldBe s
        withWriter(_.writeValAsString(n)) shouldBe s""""$s""""
        withWriter(_.writeKey(n)) shouldBe s""""$s":"""
      }

      check(0.33007812f, "0.33007812")
      check(0.036132812f, "0.036132812")
      check(0.0063476562f, "0.0063476562")
    }
    "throw i/o exception on non-finite numbers" in {
      forAll(genNonFiniteFloat) { n =>
        assert(intercept[JsonWriterException](withWriter(_.writeVal(n))).getMessage.startsWith("illegal number"))
        assert(intercept[JsonWriterException](withWriter(_.writeValAsString(n))).getMessage.startsWith("illegal number"))
        assert(intercept[JsonWriterException](withWriter(_.writeKey(n))).getMessage.startsWith("illegal number"))
      }
    }
  }
  "JsonWriter.writeVal and JsonWriter.writeValAsString and JsonWriter.writeKey for double" should {
    "write finite double values" in {
      def check(n: Double): Unit = {
        val es = n.toString
        val s = withWriter(_.writeVal(n))
        val l = s.length
        val i = s.indexOf('.')
        java.lang.Double.doubleToRawLongBits(s.toDouble) shouldBe java.lang.Double.doubleToRawLongBits(n)
        l should be <= es.length + {
          if (TestUtils.isJS) {
            if (es.indexOf('.') < 0) 4 // formatting differs from JS for doubles represented as whole numbers
            else if (es.indexOf('e') < 0 && Math.abs(n) > 1) 3 // formatting differs from JS for doubles with positive exponents that are represented in decimal notation
            else 0 // rounding and formatting isn't worse than in JS for doubles represented in scientific notation
          } else 0 // rounding and formatting isn't worse than in JVM or Native
        }
        i should be > 0 // has the '.' character inside
        Character.isDigit(s.charAt(i - 1)) shouldBe true // has a digit before the '.' character
        Character.isDigit(s.charAt(i + 1)) shouldBe true // has a digit after the '.' character
        withWriter(_.writeValAsString(n)) shouldBe s""""$s""""
        withWriter(_.writeKey(n)) shouldBe s""""$s":"""
      }

      check(0.0)
      check(-0.0)
      check(1.0)
      check(-1.0)
      check(java.lang.Double.longBitsToDouble(0x10000000000000L)) // subnormal
      check(1.0E7)
      check(9999999.999999998)
      check(0.001)
      check(0.0009999999999999998)
      check(Double.MinValue)
      check(Double.MinPositiveValue)
      check(Double.MaxValue)
      check(-2.109808898695963E16)
      check(4.940656E-318)
      check(1.18575755E-316)
      check(2.989102097996E-312)
      check(9.0608011534336E15)
      check(4.708356024711512E18)
      check(9.409340012568248E18)
      check(1.8531501765868567E21)
      check(-3.347727380279489E33)
      check(1.9430376160308388E16)
      check(-6.9741824662760956E19)
      check(4.3816050601147837E18)
      check(7.1202363472230444E-307)
      check(3.67301024534615E16)
      check(5.9604644775390625E-8)
      (1 to 16).foreach { n => // whole numbers with different number of digits
        check("1234567890123456".take(n).toDouble)
        check(-"9876543210987654".take(n).toDouble)
      }
      forAll(Gen.choose(1, 17), Gen.choose(1L, 99999999999999999L), Gen.choose(-340, 290), minSuccessful(10000)) { (n, m, e) =>
        check(s"${m.toString.take(n)}e$e".toDouble) // decimal fractions with different number of digits
        check(s"${m.toString.take(n)}e-${n - 1}".toDouble)
      }
      forAll(arbitrary[Long], minSuccessful(10000))(n => check(n.toDouble))
      forAll(arbitrary[Long], minSuccessful(10000)) { n =>
        val x = java.lang.Double.longBitsToDouble(n)
        whenever(java.lang.Double.isFinite(x)) {
          check(x)
        }
      }
      forAll(genFiniteDouble, minSuccessful(10000))(check)
    }
    "write double values exactly as expected" in {
      def check(n: Double, s: String): Unit = {
        n shouldBe s.toDouble
        withWriter(_.writeVal(n)) shouldBe s
        withWriter(_.writeValAsString(n)) shouldBe s""""$s""""
        withWriter(_.writeKey(n)) shouldBe s""""$s":"""
      }

      check(1.0E-322, "1.0E-322")
      check(5.0E-324, "5.0E-324")
      check(1.0E23, "1.0E23") // Java serializes it to "9.999999999999999E22" (string of redundant 9s)
      check(8.41E21, "8.41E21") // Java serializes it to "8.409999999999999E21" (string of redundant 9s)
      check(8.962E21, "8.962E21") // Java serializes it to "8.961999999999999E21" (string of redundant 9s)
      check(7.3879E20, "7.3879E20") // Java serializes it to "7.387900000000001E20" (string of redundant 0s)
      check(3.1E22, "3.1E22") // Java serializes it to "3.1000000000000002E22" (string of redundant 0s)
      check(5.63E21, "5.63E21") // Java serializes it to "5.630000000000001E21" (string of redundant 0s)
      check(2.82879384806159E17, "2.82879384806159E17") // Java serializes it to "2.82879384806159008E17" (18 digits, even though 17 digits are *always* enough)
      check(1.387364135037754E18, "1.387364135037754E18") // Java serializes it to "1.38736413503775411E18" (18 digits, even though 17 digits are *always* enough)
      check(1.45800632428665E17, "1.45800632428665E17") // Java serializes it to "1.45800632428664992E17" (18 digits, even though 17 digits are *always* enough)
      check(1.790086667993E18, "1.790086667993E18") // Java serializes it to "1.79008666799299994E18" (5 digits too much)
      check(2.273317134858E18, "2.273317134858E18") // Java serializes it to "2.27331713485799987E18" (5 digits too much)
      check(7.68905065813E17, "7.68905065813E17") // Java serializes it to "7.6890506581299994E17" (5 digits too much)
      check(1.9400994884341945E25, "1.9400994884341945E25") // Java serializes it to "1.9400994884341944E25" (not the closest to the intermediate double)
      check(3.6131332396758635E25, "3.6131332396758635E25") // Java serializes it to "3.6131332396758634E25" (not the closest to the intermediate double)
      check(2.5138990223946153E25, "2.5138990223946153E25") // Java serializes it to "2.5138990223946152E25" (not the closest to the intermediate double)
      check(3.9799999999999997e-13, "3.9799999999999997E-13")
      (1 to 7).foreach { n => // decimal notation with a single fractional digit
        val s = "1234567".take(n) + ".5"
        check(s.toDouble, s)
        check(-s.toDouble, "-" + s)
      }
    }
    "write round-even double values" in {
      def check(n: Double, s: String): Unit = {
        withWriter(_.writeVal(n)) shouldBe s
        withWriter(_.writeValAsString(n)) shouldBe s""""$s""""
        withWriter(_.writeKey(n)) shouldBe s""""$s":"""
      }

      check(1.8557466319180092E15, "1.8557466319180092E15")
      check(2.1454965803968662E14, "2.1454965803968662E14")
      check(5.724294694832342E14, "5.724294694832342E14")
    }
    "throw i/o exception on non-finite numbers" in {
      forAll(genNonFiniteDouble) { n =>
        assert(intercept[JsonWriterException](withWriter(_.writeVal(n))).getMessage.startsWith("illegal number"))
        assert(intercept[JsonWriterException](withWriter(_.writeValAsString(n))).getMessage.startsWith("illegal number"))
        assert(intercept[JsonWriterException](withWriter(_.writeKey(n))).getMessage.startsWith("illegal number"))
      }
    }
  }
  "JsonWriter.writeDecimal64Val and JsonWriter.writeDecimal64ValAsString and JsonWriter.writeDecimal64Key" should {
    def check(bits: Long, s: String): Unit = {
      withWriter(_.writeDecimal64Val(bits)) shouldBe s
      withWriter(_.writeDecimal64ValAsString(bits)) shouldBe s""""$s""""
      withWriter(_.writeDecimal64Key(bits)) shouldBe s""""$s":"""
    }

    "write finite values" in {
      check(0x31C0000000000000L, "0")
      check(0xB1A0000000000000L, "-0.0")
      check(0x31C0000000000001L, "1")
      check(0x318000000000006EL, "1.10")
      check(0x6C70000000000000L, "9.007199254740992E+15")
      check(0x3200000000000001L, "100")
      check(0x3280000000000001L, "1000000")
      check(0x32A0000000000001L, "1E+7")
      check(0x31C000000098967FL, "9999999")
      check(0x31C0000000989680L, "1.0000000E+7")
      check(0x3160000000000001L, "0.001")
      check(0x3140000000000001L, "1E-4")
      check(0x3200000000000000L, "0E+2")
      check(0xF7FB86F26FC0FFFFL, "-9.999999999999999E+384")
      check(1L, "1E-398")
      check(0x6C7386F26FC10000L, "0") // a non-canonical value
      val ms = (0 to 16).flatMap(n => Seq("1234567890123456", "9999999999999999", "1000000000000000").map(x => ("0" + x.take(n)).toLong))
      def checkAll(m: Long, e: Int): Unit = {
        val bits =
          if (m < (1L << 53)) e + 398L << 53 | m
          else 0x6000000000000000L | e + 398L << 51 | m - (1L << 53)
        val x = java.math.BigDecimal.valueOf(m, -e)
        val digits = m.toString
        val exp = digits.length - 1 + e
        val s =
          if (exp >= -3 && exp < 7 && (e <= 0 || m != 0L)) x.toPlainString
          else digits.take(1) + (if (digits.length > 1) "." + digits.drop(1) else "") + "E" + (if (exp < 0) "" else "+") + exp
        check(bits, s)
        check(bits | Long.MinValue, "-" + s)
        readFromString(s)(new JsonValueCodec[Long] {
          override def decodeValue(in: JsonReader, default: Long): Long = in.readDecimal64()

          override def encodeValue(x: Long, out: JsonWriter): Unit = out.writeDecimal64Val(x)

          override def nullValue: Long = 0L
        }) shouldBe {
          if (e > 0 && !s.contains("E")) 398L << 53 | x.longValue // zeros are added
          else bits
        }
      }

      for (m <- ms; e <- Seq(-398, -397, -100, -99) ++ (-30 to 12) ++ Seq(99, 100, 369)) checkAll(m, e)
      forAll(Gen.choose(0L, 9999999999999999L), Gen.choose(0, 15), Gen.choose(-398, 369), Gen.choose(-25, 3), minSuccessful(10000)) {
        (x, n, e1, e2) =>
          val m = x / BigInt(10).pow(n).toLong
          checkAll(m, e1)
          checkAll(m, e2)
      }
    }
    "throw i/o exception on non-finite numbers" in {
      for ((x, s) <- Seq(0x7800000000000000L -> "Infinity", 0xF800000000000000L -> "-Infinity", 0x7C00000000000000L -> "NaN", -1L -> "NaN")) {
        assert(intercept[JsonWriterException](withWriter(_.writeDecimal64Val(x))).getMessage.startsWith("illegal number: " + s))
        assert(intercept[JsonWriterException](withWriter(_.writeDecimal64ValAsString(x))).getMessage.startsWith("illegal number: " + s))
        assert(intercept[JsonWriterException](withWriter(_.writeDecimal64Key(x))).getMessage.startsWith("illegal number: " + s))
      }
    }
  }
  "JsonWriter.writeVal and JsonWriter.writeValAsString and JsonWriter.writeKey for BigInt" should {
    "don't write null value" in {
      checkNullValue(_.writeVal(null.asInstanceOf[BigInt]))
      checkNullValue(_.writeValAsString(null.asInstanceOf[BigInt]))
      checkNullKey(_.writeKey(null.asInstanceOf[BigInt]))
    }
    "write number values" in {
      def check(n: BigInt): Unit = {
        val s = new java.math.BigDecimal(n.bigInteger).toPlainString
        withWriter(_.writeVal(n)) shouldBe s
        withWriter(_.writeValAsString(n)) shouldBe s""""$s""""
        withWriter(_.writeKey(n)) shouldBe s""""$s":"""
      }

      forAll(arbitrary[Long], minSuccessful(10000))(n => check(BigInt(n)))
      forAll(genBigInt, minSuccessful(10000))(check)
    }
  }
  "JsonWriter.writeVal for a timestamp" should {
    "write timestamp values" in {
      def check(epochSecond: Long, nano: Int): Unit = {
        val s =
          if (nano == 0) epochSecond.toString
          else BigDecimal({
            java.math.BigDecimal.valueOf(epochSecond)
              .add(java.math.BigDecimal.valueOf(nano.toLong, 9).stripTrailingZeros)
          }).toString
        if (!s.contains("E")) {
          withWriter(_.writeTimestampVal(epochSecond, nano)) shouldBe s
          withWriter(_.writeTimestampValAsString(epochSecond, nano)) shouldBe s""""$s""""
          withWriter(_.writeTimestampKey(epochSecond, nano)) shouldBe s""""$s":"""
        }
      }

      check(-1L, 123456789)
      check(-1L, 0)
      check(1L, 0)
      check(1L, 900000000)
      check(1L, 990000000)
      check(1L, 999000000)
      check(1L, 999900000)
      check(1L, 999990000)
      check(1L, 999999000)
      check(1L, 999999900)
      check(1L, 999999990)
      check(1L, 999999999)
      forAll(arbitrary[Long], Gen.choose(0, 999999999), minSuccessful(10000))((es, n) => check(es, n))
    }
    "throw i/o exception for illegal nanos" in {
      forAll(arbitrary[Long], Gen.oneOf(Gen.choose(Int.MinValue, -1), Gen.choose(1000000000, Int.MaxValue))) { (es, n) =>
        assert(intercept[JsonWriterException](withWriter(_.writeTimestampVal(es, n))).getMessage.startsWith("illegal nanoseconds"))
        assert(intercept[JsonWriterException](withWriter(_.writeTimestampValAsString(es, n))).getMessage.startsWith("illegal nanoseconds"))
        assert(intercept[JsonWriterException](withWriter(_.writeTimestampKey(es, n))).getMessage.startsWith("illegal nanoseconds"))
      }
    }
  }
  "JsonWriter.writeVal and JsonWriter.writeValAsString and JsonWriter.writeKey for BigDecimal" should {
    "don't write null value" in {
      checkNullValue(_.writeVal(null.asInstanceOf[BigDecimal]))
      checkNullValue(_.writeValAsString(null.asInstanceOf[BigDecimal]))
      checkNullKey(_.writeKey(null.asInstanceOf[BigDecimal]))
    }
    "write number values" in {
      def check(n: BigDecimal): Unit = {
        val s = n.toString
        withWriter(_.writeVal(n)) shouldBe s
        withWriter(_.writeValAsString(n)) shouldBe s""""$s""""
        withWriter(_.writeKey(n)) shouldBe s""""$s":"""
      }

      check(BigDecimal("3.9799999999999997E-13"))
      check(BigDecimal("1E-2147483647"))
      check(BigDecimal("1E+2147483647"))
      check(BigDecimal("126.09999999999999001")) // see https://github.com/plokhotnyuk/jsoniter-scala/issues/879
      check(BigDecimal("0.0287500000000000000000")) // see https://github.com/plokhotnyuk/jsoniter-scala/issues/998
      forAll(genBigInt, minSuccessful(100))(n => check(BigDecimal(n, -2147483648)))
      forAll(arbitrary[Double], minSuccessful(10000))(n => check(BigDecimal(n)))
      forAll(genBigDecimal, minSuccessful(10000))(check)
    }
  }
  "JsonWriter.writeBase16Val" should {
    "don't write null value" in {
      checkNullValue(_.writeBase16Val(null.asInstanceOf[Array[Byte]], lowerCase = true))
      checkNullValue(_.writeBase16Val(null.asInstanceOf[Array[Byte]], lowerCase = false))
    }
    "write bytes as Base16 string according to format that defined in RFC4648" in {
      val toHex: Array[Char] = "0123456789abcdef".toCharArray

      def toBase16(bs: Array[Byte]): String = {
        val sb = (new StringBuilder).append('"')
        var i = 0
        while (i < bs.length) {
          val b = bs(i)
          sb.append(toHex(b >> 4 & 0xF)).append(toHex(b & 0xF))
          i += 1
        }
        sb.append('"').toString
      }

      def check(s: String): Unit = {
        val bs = s.getBytes
        val base16LowerCase = toBase16(bs)
        val base16UpperCase = base16LowerCase.toUpperCase
        withWriter(_.writeBase16Val(bs, lowerCase = true)) shouldBe base16LowerCase
        withWriter(_.writeBase16Val(bs, lowerCase = false)) shouldBe base16UpperCase
      }

      forAll(arbitrary[String], minSuccessful(10000))(check)
    }
  }
  "JsonWriter.writeBase64Val and JsonWriter.writeBase64UrlVal" should {
    "don't write null value" in {
      checkNullValue(_.writeBase64Val(null.asInstanceOf[Array[Byte]], doPadding = true))
      checkNullValue(_.writeBase64UrlVal(null.asInstanceOf[Array[Byte]], doPadding = true))
      checkNullValue(_.writeBase64Val(null.asInstanceOf[Array[Byte]], doPadding = false))
      checkNullValue(_.writeBase64UrlVal(null.asInstanceOf[Array[Byte]], doPadding = false))
    }
    "write bytes as Base64 string according to format that defined in RFC4648" in {
      def check(s: String): Unit = {
        val bs = s.getBytes(UTF_8)
        withWriter(_.writeBase64Val(bs, doPadding = true)) shouldBe s""""${Base64.getEncoder.encodeToString(bs)}""""
        withWriter(_.writeBase64UrlVal(bs, doPadding = true)) shouldBe s""""${Base64.getUrlEncoder.encodeToString(bs)}""""
        withWriter(_.writeBase64Val(bs, doPadding = false)) shouldBe s""""${Base64.getEncoder.withoutPadding.encodeToString(bs)}""""
        withWriter(_.writeBase64UrlVal(bs, doPadding = false)) shouldBe s""""${Base64.getUrlEncoder.withoutPadding.encodeToString(bs)}""""
      }

      forAll(arbitrary[String], minSuccessful(10000))(check)
    }
  }
  "JsonWriter.writeRawVal" should {
    "don't write null value" in {
      checkNullValue(_.writeRawVal(null.asInstanceOf[Array[Byte]]))
    }
    "write raw bytes as is" in {
      def check(s: String): Unit = withWriter(_.writeRawVal(s.getBytes(UTF_8))) shouldBe s

      forAll(arbitrary[String], minSuccessful(10000))(check)
    }
    "write raw bytes with mixed ASCII and non-ASCII chars to a string as is" in {
      def check(s: String): Unit = withWriter(_.writeRawVal(s.getBytes(UTF_8))) shouldBe s

      check("Café crème brûlée, s'il vous plaît")
      check("{\"名前\":\"山田\",\"年齢\":\"三十\"}")
      check("a\u0080b\u07FFc\u0800d\uFFFFe\uD800\uDC00f\uDBFF\uDFFFg")
      check("\uD83D\uDE00\uD83D\uDE00x\u00E9")
      check("12345678é") // Boundaries of chunks
      check("1234567é")
      check("1234567\uD83D\uDE00")
      check("é234567\uD83D\uDE00")
      check("é2345678\uD83D\uDE00")
      check("12345678é234567\uD83D\uDE00")
      check("12345678é2345678")
      Seq(1020, 1023, 1024, 1025, 5000).foreach { n => // Boundaries of switching to `TextDecoder` in Scala.js
        check("a" * n)
        check("\uFEFF" + "a" * n + "\uFEFF") // The byte order mark should not be dropped
        check("é€\uD83D\uDE00" + "a" * n + "é€\uD83D\uDE00")
      }
      forAll(Gen.listOf(Gen.oneOf(Gen.alphaChar.map(_.toString), Gen.oneOf("é", "ü", "Я", "名", "€", "\uD83D\uDE00"))),
        minSuccessful(10000))(xs => check(xs.mkString))
    }
    "write raw bytes of malformed UTF-8 to a string with the same replacements as decoding of these bytes" in {
      def check(bs: Array[Byte]): Unit = withWriter(_.writeRawVal(bs)) shouldBe new String(bs, UTF_8)

      def bytes(xs: Int*): Array[Byte] = xs.map(_.toByte).toArray

      check(bytes(0x41, 0x80, 0x42)) // a continuation byte without a leading byte
      check(bytes(0x41, 0xBF))
      check(bytes(0xC0, 0x80)) // overlong 2-byte sequences
      check(bytes(0xC1, 0xBF))
      check(bytes(0xC3)) // truncated sequences
      check(bytes(0xC3, 0x41))
      check(bytes(0xE2, 0x82))
      check(bytes(0xE2, 0x82, 0x41))
      check(bytes(0xF0, 0x9F, 0x98))
      check(bytes(0xF0, 0x9F, 0x98, 0x41))
      check(bytes(0xE0, 0x80, 0x80)) // overlong 3-byte sequences
      check(bytes(0xE0, 0x9F, 0xBF))
      check(bytes(0xED, 0xA0, 0x80)) // encoded surrogates
      check(bytes(0xED, 0xBF, 0xBF))
      check(bytes(0xF0, 0x80, 0x80, 0x80)) // overlong 4-byte sequences
      check(bytes(0xF0, 0x8F, 0xBF, 0xBF))
      check(bytes(0xF4, 0x90, 0x80, 0x80)) // above the max code point
      check(bytes(0xF5, 0x80, 0x80, 0x80)) // invalid leading bytes
      check(bytes(0xF8, 0x80, 0x80, 0x80, 0x80))
      check(bytes(0xFF))
      check(bytes(0xC3, 0xA9, 0xE2, 0x82, 0xAC, 0xF0, 0x9F, 0x98, 0x80, 0xFF)) // valid sequences before a malformed one
      check(bytes(0x31, 0x32, 0x33, 0x34, 0x35, 0x36, 0x37, 0x38, 0xFF, 0x41))
      check(bytes(0x31, 0x32, 0x33, 0x34, 0x35, 0x36, 0x37, 0x38, 0xC3, 0xA9, 0x31, 0x32, 0x33, 0x34, 0x35, 0x36, 0x37,
        0x38, 0xE2, 0x82, 0x41, 0xC3, 0xA9))
      val ascii = Array.fill[Byte](1024)(0x41) // Enough for switching to `TextDecoder` in Scala.js
      Seq(bytes(0xBB, 0xDF, 0xA0, 0xF3, 0xF1, 0xED, 0xA0), bytes(0xE2, 0x82), bytes(0xF0, 0x9F, 0x98), bytes(0xFF)).foreach { bs =>
        check(ascii ++ bs)
        check(bs ++ ascii)
      }
      forAll(Gen.listOf(Gen.oneOf(Gen.choose(0, 255), Gen.oneOf(0x41, 0x80, 0xBF, 0xC2, 0xDF, 0xE0, 0xED, 0xEF, 0xF0,
        0xF4))), minSuccessful(10000))(xs => check(xs.map(_.toByte).toArray))
    }
  }
  "JsonWriter.writeNull" should {
    "write null value" in {
      withWriter(_.writeNull()) shouldBe "null"
    }
  }
  "JsonWriter.writeArrayStart and JsonWriter.writeArrayEnd" should {
    "allow to write an empty JSON array" in {
      withWriter { w =>
        w.writeArrayStart()
        w.writeArrayEnd()
      } shouldBe "[]"
    }
    "allow to write a compact JSON array with values separated by comma" in {
      withWriter { w =>
        w.writeArrayStart()
        w.writeVal(1)
        w.writeVal("VVV")
        w.writeValAsString(2L)
        w.writeNonEscapedAsciiVal("WWW")
        w.writeValAsString(true)
        w.writeRawVal(Array[Byte](51))
        w.writeArrayEnd()
      } shouldBe """[1,"VVV","2","WWW","true",3]"""
    }
    "allow to write a prettified JSON array with values separated by comma" in {
      withWriter(WriterConfig.withIndentionStep(2)) { w =>
        w.writeArrayStart()
        w.writeVal(1)
        w.writeVal("VVV")
        w.writeNonEscapedAsciiVal("WWW")
        w.writeValAsString(2L)
        w.writeValAsString(true)
        w.writeRawVal(Array[Byte](51))
        w.writeArrayEnd()
      } shouldBe
        """[
           |  1,
           |  "VVV",
           |  "WWW",
           |  "2",
           |  "true",
           |  3
           |]""".stripMargin
    }
  }
  "JsonWriter.writeObjectStart and JsonWriter.writeObjectEnd" should {
    "allow to write an empty JSON object" in {
      withWriter { w =>
        w.writeObjectStart()
        w.writeObjectEnd()
      } shouldBe "{}"
    }
    "allow to write a compact JSON array with key/value pairs separated by comma" in {
      withWriter { w =>
        w.writeObjectStart()
        w.writeKey(1)
        w.writeVal("VVV")
        w.writeKey("true")
        w.writeNonEscapedAsciiVal("WWW")
        w.writeNonEscapedAsciiKey("2")
        w.writeRawVal(Array[Byte](51))
        w.writeKey('c')
        w.writeVal(4)
        w.writeKey(LocalDate.of(2008, 1, 2))
        w.writeVal(5)
        w.writeObjectEnd()
      } shouldBe """{"1":"VVV","true":"WWW","2":3,"c":4,"2008-01-02":5}"""
    }
    "allow to write a prettified JSON array with key/value pairs separated by comma" in {
      withWriter(writerConfig.withIndentionStep(2)) { w =>
        w.writeObjectStart()
        w.writeKey(1)
        w.writeVal("VVV")
        w.writeKey("true")
        w.writeNonEscapedAsciiVal("WWW")
        w.writeNonEscapedAsciiKey("2")
        w.writeRawVal(Array[Byte](51))
        w.writeKey('c')
        w.writeVal(4)
        w.writeKey(LocalDate.of(2008, 1, 2))
        w.writeVal(5)
        w.writeObjectEnd()
      } shouldBe
        """{
          |  "1": "VVV",
          |  "true": "WWW",
          |  "2": 3,
          |  "c": 4,
          |  "2008-01-02": 5
          |}""".stripMargin
    }
  }

  "JsonWriter.write and JsonWriter.writeToString" should {
    val stringCodec: JsonValueCodec[String] = new JsonValueCodec[String] {
      override def decodeValue(in: JsonReader, default: String): String = in.readString(default)

      override def encodeValue(x: String, out: JsonWriter): Unit = out.writeVal(x)

      override def nullValue: String = null
    }

    def writeToDirectByteBuffer(w: JsonWriter, x: String, config: WriterConfig): String = {
      val bbuf = ByteBuffer.allocateDirect(1000)
      w.write(stringCodec, x, bbuf, config)
      bbuf.flip()
      val bs = new Array[Byte](bbuf.remaining)
      bbuf.get(bs)
      new String(bs, UTF_8)
    }

    def writeToStream(w: JsonWriter, x: String, config: WriterConfig): String = {
      val out = new ByteArrayOutputStream
      w.write(stringCodec, x, out, config)
      new String(out.toByteArray, UTF_8)
    }

    val writes: Seq[(String, (JsonWriter, String, WriterConfig) => String)] = Seq(
      ("writing to an output stream", writeToStream _),
      ("writing to a byte array", (w: JsonWriter, x: String, config: WriterConfig) =>
        new String(w.write(stringCodec, x, config), UTF_8)),
      ("writing to a string", (w: JsonWriter, x: String, config: WriterConfig) => w.writeToString(stringCodec, x, config))) ++ {
      // Direct byte buffers have backing arrays on Scala Native, so they are written like heap byte buffers there
      if (ByteBuffer.allocateDirect(1).hasArray) Nil
      else Seq(("writing to a direct byte buffer", writeToDirectByteBuffer _))
    }

    def json(s: String): String = "\"" + s + "\""

    def contains(buf: Array[Byte], s: String): Boolean = new String(buf, UTF_8).contains(s)

    writes.foreach { case (name, write) =>
      s"keep the buffer after writing with a config that has a bigger preferred size when $name" in {
        val buf = new Array[Byte](65536)
        val w = new JsonWriter(buf = buf, limit = buf.length)
        write(w, "a" * 100, WriterConfig.withPreferredBufSize(65536))
        write(w, "b" * 100, WriterConfig)
        write(w, "c" * 100, WriterConfig) shouldBe json("c" * 100)
        contains(buf, json("c" * 100)) shouldBe true
        val buf2 = new Array[Byte](65536)
        val w2 = new JsonWriter(buf = buf2, limit = buf2.length).withoutBufReallocation()
        write(w2, "d" * 100, WriterConfig)
        write(w2, "e" * 100, WriterConfig) shouldBe json("e" * 100)
        contains(buf2, json("e" * 100)) shouldBe true
      }
      s"reduce the buffer to the preferred size after writing with the same config when $name" in {
        val buf = new Array[Byte](65536)
        val w = new JsonWriter(buf = buf, limit = buf.length)
        write(w, "b" * 100, WriterConfig)
        write(w, "c" * 100, WriterConfig) shouldBe json("c" * 100)
        contains(buf, json("b" * 100)) shouldBe true
        contains(buf, json("c" * 100)) shouldBe false
      }
    }
    "keep the internal buffer after writing to a heap byte buffer or a byte array slice" in {
      val buf = new Array[Byte](65536)
      val w = new JsonWriter(buf = buf, limit = buf.length)
      val bbuf = ByteBuffer.wrap(new Array[Byte](1000))
      w.write(stringCodec, "a" * 100, bbuf, WriterConfig)
      new String(bbuf.array, 0, bbuf.position(), UTF_8) shouldBe json("a" * 100)
      val slice = new Array[Byte](1000)
      val len = w.write(stringCodec, "b" * 100, slice, 10, 1000, WriterConfig)
      new String(slice, 10, len - 10, UTF_8) shouldBe json("b" * 100)
      contains(buf, "a") shouldBe false
      contains(buf, "b") shouldBe false
      w.writeToString(stringCodec, "c" * 100, WriterConfig) shouldBe json("c" * 100)
      contains(buf, json("c" * 100)) shouldBe true
      val indention = Int.MaxValue - (if (TestUtils.isJS) 4 else 10) // to require `Int.MaxValue` bytes for `writeVal(x: String)`
      val w2 = new JsonWriter(new Array[Byte](16), 0, 16, indention, false, false, null, null, WriterConfig)
      assert(intercept[JsonWriterException](w2.writeVal("d" * 100)).getMessage.startsWith("too long output"))
    }
  }

  def checkNullValue(f: JsonWriter => Unit): Unit = {
    intercept[NullPointerException](withWriter(f))
    (0 to 40).foreach { n => // different lengths of the previous value to test cases when the internal buffer grows
      val s = "x" * n
      withWriterToArray { w =>
        w.writeArrayStart()
        intercept[NullPointerException](f(w))
        w.writeVal(s)
        w.writeArrayEnd()
      } shouldBe s"""["$s"]"""
      withWriterToArray { w =>
        w.writeArrayStart()
        w.writeVal(s)
        intercept[NullPointerException](f(w))
        w.writeArrayEnd()
      } shouldBe s"""["$s"]"""
    }
  }

  def checkNullKey(f: JsonWriter => Unit): Unit = {
    intercept[NullPointerException](withWriter(f))
    (0 to 40).foreach { n => // different lengths of the previous key to test cases when the internal buffer grows
      val s = "x" * n
      withWriterToArray { w =>
        w.writeObjectStart()
        intercept[NullPointerException](f(w))
        w.writeKey(s)
        w.writeVal(1)
        w.writeObjectEnd()
      } shouldBe s"""{"$s":1}"""
      withWriterToArray { w =>
        w.writeObjectStart()
        w.writeKey(s)
        w.writeVal(1)
        intercept[NullPointerException](f(w))
        w.writeObjectEnd()
      } shouldBe s"""{"$s":1}"""
      withWriterToArray { w =>
        w.writeObjectStart()
        w.writeKey(s)
        w.writeVal(1)
        intercept[NullPointerException](f(w))
        w.writeKey(s)
        w.writeVal(2)
        w.writeObjectEnd()
      } shouldBe s"""{"$s":1,"$s":2}"""
    }
  }

  // Writing to a byte array only, because flushing of the internal buffer before throwing of an exception is allowed
  def withWriterToArray(f: JsonWriter => Unit): String = {
    val cfg = writerConfig
    val len = cfg.preferredBufSize
    val writer = new JsonWriter(new Array[Byte](len), 0, len, 0, false, false, null, null, cfg)
    new String(writer.write(new JsonValueCodec[String] {
      override def decodeValue(in: JsonReader, default: String): String = ""

      override def encodeValue(x: String, out: JsonWriter): Unit = f(out)

      override val nullValue: String = ""
    }, "", cfg), UTF_8)
  }

  def withWriter(f: JsonWriter => Unit): String = withWriter(writerConfig)(f)

  def withWriter(cfg: WriterConfig)(f: JsonWriter => Unit): String = {
    val len = cfg.preferredBufSize
    val writer = new JsonWriter(new Array[Byte](len), 0, len, 0, false, false, null, null, cfg)
    val codec = new JsonValueCodec[String] {
      override def decodeValue(in: JsonReader, default: String): String = ""

      override def encodeValue(x: String, out: JsonWriter): Unit = f(out)

      override val nullValue: String = ""
    }
    val s = new String(writer.write(codec, "", cfg), UTF_8)
    val out = new ByteArrayOutputStream
    writer.write(codec, "", out, cfg) // flushes the internal buffer to the output stream when it is full
    new String(out.toByteArray, UTF_8) shouldBe s
    writer.writeToString(codec, "", cfg) shouldBe s
    s
  }

  def writerConfig: WriterConfig =
    WriterConfig.withPreferredBufSize(Random.nextInt(63) + 1)
      .withThrowWriterExceptionWithStackTrace(!TestUtils.isNative) // capturing of stack traces with libunwind of Scala Native 0.5.13 is too slow on macOS
}