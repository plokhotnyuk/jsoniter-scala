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

import java.math.MathContext
import java.math.MathContext._
import java.math.RoundingMode._
import java.nio.charset.StandardCharsets.UTF_8
import java.time._
import java.util.UUID
import org.scalacheck.Arbitrary._
import org.scalacheck.Gen
import scala.jdk.CollectionConverters._
import scala.util.{Random, Try}

object GenUtils {
  val whitespaces: Seq[String] = (0 to 99).map {
    val ws = Array(' '.toByte, '\n'.toByte, '\t'.toByte, '\r'.toByte)
    size =>
      val bs = new Array[Byte](size)
      java.util.Arrays.fill(bs, ws(Random.nextInt(ws.length)))
      new String(bs, 0, bs.length, UTF_8)
  }
  val genChar: Gen[Char] = Gen.choose('\u0000', '\uffff')
  val genHighSurrogateChar: Gen[Char] = Gen.choose('\ud800', '\udbff')
  val genLowSurrogateChar: Gen[Char] = Gen.choose('\udc00', '\udfff')
  val genSurrogateChar: Gen[Char] = Gen.oneOf(genHighSurrogateChar, genLowSurrogateChar)
  val genAsciiChar: Gen[Char] = Gen.choose('\u0000', '\u007f')
  val genISO8859Char: Gen[Char] = Gen.choose('\u0000', '\u00ff')
  val genControlChar: Gen[Char] = Gen.choose('\u0000', '\u001f')
  val genMustBeEscapedAsciiChar: Gen[Char] = Gen.oneOf(genControlChar, Gen.oneOf('\\', '"'))
  val genEscapedAsciiChar: Gen[Char] = Gen.oneOf(genMustBeEscapedAsciiChar, Gen.const('\u007f'))
  val genNonAsciiChar: Gen[Char] = Gen.choose('\u0100', '\uffff')
  val genWhitespaces: Gen[String] = Gen.oneOf(whitespaces)
  val genSize: Gen[Int] = Gen.frequency((9, Gen.choose(1, 10)), (3, Gen.choose(1, 100)),
    (1, Gen.choose(1, 1000)))
  val genMathContext: Gen[MathContext] = for {
    precision <- genSize
    rounding <- Gen.oneOf(CEILING, DOWN, FLOOR, HALF_DOWN, HALF_EVEN, HALF_UP, UNNECESSARY, UP)
  } yield new MathContext(precision, rounding)
  val genBigInt: Gen[BigInt] = for {
    size <- genSize
    digits <- Gen.containerOfN[Array, Byte](size, arbitrary[Byte])
  } yield BigInt(digits)
  val genBigDecimal: Gen[BigDecimal] = for {
    unscaled <- genBigInt
    posScale <- genSize
    isPositive <- arbitrary[Boolean]
    scale = if (isPositive) posScale else -posScale
    mc <- genMathContext
  } yield Try(BigDecimal(unscaled, scale, mc)).getOrElse(BigDecimal(unscaled, scale, UNLIMITED))
  val genZoneOffset: Gen[ZoneOffset] = Gen.oneOf(
    Gen.choose(-18, 18).map(ZoneOffset.ofHours),
    Gen.choose(-18 * 60, 18 * 60).map(x => ZoneOffset.ofHoursMinutes(x / 60, x % 60)),
    Gen.choose(-18 * 60 * 60, 18 * 60 * 60).map(ZoneOffset.ofTotalSeconds))
  val genDuration: Gen[Duration] = Gen.oneOf(
    Gen.choose(Long.MinValue / 86400, Long.MaxValue / 86400).map(Duration.ofDays),
    Gen.choose(Long.MinValue / 3600, Long.MaxValue / 3600).map(Duration.ofHours),
    Gen.choose(Long.MinValue / 60, Long.MaxValue / 60).map(Duration.ofMinutes),
    // FIXME: Scala.js library for java.time._ has a bug in parsing and serialization of Duration with negative nanos
    // and seconds/minutes/hours, see: https://github.com/cquiroz/scala-java-time/issues/360
    Gen.choose(Long.MinValue, Long.MaxValue).map(Duration.ofSeconds),
    Gen.choose(if (TestUtils.isNative || TestUtils.isJS) 0L else Long.MinValue, Long.MaxValue).map(Duration.ofMillis),
    Gen.choose(if (TestUtils.isNative || TestUtils.isJS) 0L else Long.MinValue, Long.MaxValue).map(Duration.ofNanos))
  val genInstant: Gen[Instant] = for {
    epochSecond <- Gen.choose(Instant.MIN.getEpochSecond, Instant.MAX.getEpochSecond)
    nanoAdjustment <- Gen.choose(Long.MinValue, Long.MaxValue)
    fallbackInstant <- Gen.oneOf(Instant.MIN, Instant.EPOCH, Instant.MAX)
  } yield Try(Instant.ofEpochSecond(epochSecond, nanoAdjustment)).getOrElse(fallbackInstant)
  val genYear: Gen[Year] =
    Gen.frequency((3, Gen.choose(-9999, 9999)), (1, Gen.choose(-999999999, 999999999))).map(Year.of)
  val genLocalDate: Gen[LocalDate] = for {
    year <- genYear
    month <- Gen.choose(1, 12)
    day <- Gen.choose(1, Month.of(month).length(year.isLeap))
  } yield LocalDate.of(year.getValue, month, day)
  val genLocalTime: Gen[LocalTime] = for {
    hour <- Gen.choose(0, 23)
    minute <- Gen.choose(0, 59)
    second <- Gen.choose(0, 59)
    nano <- Gen.oneOf(Gen.choose(0, 999999999), Gen.choose(0, 999999).map(_ * 1000),
      Gen.choose(0, 999).map(_ * 1000000))
  } yield LocalTime.of(hour, minute, second, nano)
  val genLocalDateTime: Gen[LocalDateTime] = for {
    localDate <- genLocalDate
    localTime <- genLocalTime
  } yield LocalDateTime.of(localDate, localTime)
  val genMonthDay: Gen[MonthDay] = for {
    month <- Gen.choose(1, 12)
    day <- Gen.choose(1, 29)
  } yield MonthDay.of(month, day)
  val genOffsetDateTime: Gen[OffsetDateTime] = for {
    localDateTime <- genLocalDateTime
    zoneOffset <- genZoneOffset
  } yield OffsetDateTime.of(localDateTime, zoneOffset)
  val genOffsetTime: Gen[OffsetTime] = for {
    localTime <- genLocalTime
    zoneOffset <- genZoneOffset
  } yield OffsetTime.of(localTime, zoneOffset)
  val genPeriod: Gen[Period] = for {
    year <- arbitrary[Int]
    month <- arbitrary[Int]
    day <- arbitrary[Int]
  } yield Period.of(year, month, day)
  val genYearMonth: Gen[YearMonth] = for {
    year <- genYear
    month <- Gen.choose(1, 12)
  } yield YearMonth.of(year.getValue, month)
  val genZoneId: Gen[ZoneId] = Gen.oneOf(
    genZoneOffset,
    genZoneOffset.map(zo => ZoneId.of(zo.toString.replace(":", ""))),
    genZoneOffset.map(zo => ZoneId.ofOffset("UT", zo)),
    genZoneOffset.map(zo => ZoneId.ofOffset("UTC", zo)),
    genZoneOffset.map(zo => ZoneId.ofOffset("GMT", zo)),
    Gen.oneOf(ZoneId.getAvailableZoneIds.asScala.toSeq).map(ZoneId.of),
    Gen.oneOf(ZoneId.SHORT_IDS.values().asScala.toSeq).map(ZoneId.of))
  val genZonedDateTime: Gen[ZonedDateTime] = for {
    localDateTime <- genLocalDateTime
    zoneId <- genZoneId
  } yield ZonedDateTime.of(localDateTime, zoneId)
  val genUUID: Gen[UUID] = for {
    msb <- arbitrary[Long]
    lsb <- arbitrary[Long]
  } yield new UUID(msb, lsb)
  // Numbers at the middle and bounds of rounding intervals of `Decimal64` values or next to them, for all possible numbers
  // of dropped digits including those that are caused by exponents which are less than the minimal one
  val genDecimal64RoundingBoundary: Gen[String] = for {
    n <- Gen.choose(1, 20)
    q <- Gen.oneOf(Gen.choose(0L, 9L), Gen.choose(0L, 9999999999999999L), Gen.choose(9999999999999990L, 9999999999999999L),
      Gen.choose(9007199254740982L, 9007199254741001L)) // the significand encoding is changed at 2^53
    r <- Gen.oneOf(0, 5, 10)
    d <- Gen.choose(-1, 1)
    sign <- Gen.oneOf("", "-")
    suffix <- Gen.oneOf(s"e${-398 - n}", s".0000000000000000000000001e${-398 - n}", "e0")
  } yield s"$sign${(BigInt(10).pow(n - 1) * (BigInt(q) * 10 + r) + d).abs}$suffix"
  // Numbers with exponents near the maximal one that are either scaled up by adding of trailing zeros or overflowed
  val genDecimal64OverflowBoundary: Gen[String] = for {
    n <- Gen.choose(1, 16)
    max = BigInt(10).pow(n).toLong - 1
    min = BigInt(10).pow(n - 1).toLong
    m <- Gen.oneOf(Gen.const(min), Gen.const(max), Gen.choose(min, max), Gen.const(0L))
    e <- Gen.choose(365, 390)
    sign <- Gen.oneOf("", "-")
  } yield s"$sign${m}e$e"
  val genFiniteDouble: Gen[Double] = arbitrary[Double].filter(java.lang.Double.isFinite)
  val genFiniteFloat: Gen[Float] = arbitrary[Float].filter(java.lang.Float.isFinite)
  val genNonFiniteDouble: Gen[Double] = Gen.oneOf(
    Gen.oneOf(java.lang.Double.NaN, java.lang.Double.NEGATIVE_INFINITY, java.lang.Double.POSITIVE_INFINITY),
    Gen.choose(0L, 0x7FFFFFFFFFFFFL).map(x => java.lang.Double.longBitsToDouble(x | 0x7FF8000000000000L))) // Double.NaN with error code
  val genNonFiniteFloat: Gen[Float] = Gen.oneOf(
    Gen.oneOf(java.lang.Float.NaN, java.lang.Float.NEGATIVE_INFINITY, java.lang.Float.POSITIVE_INFINITY),
    Gen.choose(0, 0x3FFFFF).map(x => java.lang.Float.intBitsToFloat(x | 0x7FC00000))) // Float.NaN with error code

  def isEscapedAscii(ch: Char): Boolean = ch < ' ' || ch == '\\' || ch == '"' || ch == '\u007f'

  def toEscaped(ch: Char): String = ch match {
    case '"' => """\""""
    case '\\' => """\\"""
    case '\b' => """\b"""
    case '\f' => """\f"""
    case '\n' => """\n"""
    case '\r' => """\r"""
    case '\t' => """\t"""
    case _ => toHexEscaped(ch)
  }

  def toHexEscaped(ch: Char): String = s"\\u${(ch.toInt | 0x10000).toHexString.substring(1)}"

  def toISO8601(year: Year): String = {
    val x = year.getValue
    if (x > 9999) s"+$x"
    else if (x > 99 && x <= 999) s"0$x"
    else if (x > 9 && x <= 99) s"00$x"
    else if (x >= 0 && x <= 9) s"000$x"
    else if (x >= -9 && x < 0) s"-000${-x}"
    else if (x >= -99 && x < 9) s"-00${-x}"
    else if (x >= -999 && x < 99) s"-0${-x}"
    else x.toString
  }

  def toISO8601(x: YearMonth): String = {
    val s = x.toString
    if (x.getYear < 0 && !s.startsWith("-")) s"-$s"
    else if (x.getYear > 9999 && !s.startsWith("+")) s"+$s" // '+' is required for years that extends 4 digits, see ISO 8601:2004 sections 3.4.2, 4.1.2.4
    else s
  }

  // Substrings that are equal to the given string, but taken from longer strings at different offsets with special
  // chars around: substrings of Scala Native share chars of the original string and have non-zero offsets
  def substrings(s: String): Seq[String] = Seq(1, 2, 3, 7, 8, 15, 17).flatMap { offset =>
    Seq("\"ЄŁ\u0000ó\\", "\"\u0000ó\\").map { suffix => // UTF-16 and Latin-1 (if `s` allows) representations of strings
      (("\"\\\u0000ó" * 5).substring(0, offset) + s + suffix).substring(offset, offset + s.length)
    }
  }
}
