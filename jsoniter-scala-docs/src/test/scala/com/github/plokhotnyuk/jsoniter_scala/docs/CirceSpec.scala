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

import com.github.plokhotnyuk.jsoniter_scala.circe.CirceCodecs
import com.github.plokhotnyuk.jsoniter_scala.circe.JsoniterScalaCodec._
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
import io.circe._
import io.circe.generic.semiauto._
import io.circe.syntax._
import java.time._

object CirceSpec {
  enum Event {
    case Created(id: Int, note: Option[String], tags: List[String])
    case Closed
  }

  case class Message(userId: Long, events: List[Event], price: BigDecimal = 1, labels: Map[String, Int] = Map.empty)
}

/** Checks claims of `reference/circe.md`, `how-tos/circe.md`, `how-tos/schemaless-json.md`, and `how-tos/validate-json.md`. */
class CirceSpec extends DocsSpec {
  import CirceSpec._

  // returns results of codecs of circe and of the booster
  private def decoded[A](json: String)(using standard: Decoder[A], fast: Codec[A]): (Option[A], Option[A]) = {
    val x = jawn.parse(json).toOption.get
    (standard.decodeJson(x).toOption, fast.decodeJson(x).toOption)
  }

  private def nested(depth: Int): String = "[" * depth + "]" * depth

  "Docs of the booster for circe" should {
    "tell the truth about replacements" in {
      val json = Json.obj("b" -> 1.asJson, "a" -> Json.obj("x" -> Json.Null, "c" -> 2.asJson), "d" -> Json.arr(1.asJson))
      writeToString(json) shouldBe json.noSpaces
      writeToString(json)(using jsonCodec(doSerialize = _ ne Json.Null)) shouldBe json.deepDropNullValues.noSpaces
      writeToString(json)(using jsonCodec(sortKeys = true)) shouldBe json.noSpacesSortKeys
      readFromString[Json](json.noSpaces) shouldBe json
      val array = Json.arr(Json.Null)
      array.deepDropNullValues.noSpaces shouldBe "[]"
      writeToString(array)(using jsonCodec(doSerialize = _ ne Json.Null)) shouldBe "[null]"
    }
    "tell the truth about differences of parsers" in {
      for ((accepted, rejected) <- Seq(
        ("1" * 307, "1" * 308),
        ("1e-6177", "1e-6178"),
        ("1e6177", "1e7000"),
        (nested(128), nested(129)),
        ("\"\\ud83d\\ude00\"", "\"\\ud800\"")
      )) withClue(rejected.take(20)) {
        isParsed[Json](accepted) shouldBe true
        isParsed[Json](rejected) shouldBe false
        jawn.parse(accepted).isRight shouldBe true
        jawn.parse(rejected).isRight shouldBe true
      }
      intercept[JsonWriterException](writeToString(jawn.parse(nested(129)).toOption.get))
      writeToString(readFromString[Json](nested(128))) shouldBe nested(128)
      isParsed[Json](nested(200))(using jsonCodec(maxDepth = 200)) shouldBe true
      readFromString[Json]((1 to 100000).map(x => s"\"$x\":1").mkString("{", ",", "}")).asObject.get.size shouldBe 100000
      isParsed[Json]("1" * 400)(using jsonCodec(numberParser = io.circe.JsoniterScalaCodec.numberParser(java.math.MathContext.UNLIMITED, 7000, 401))) shouldBe true
      for (x <- Seq("1.10", "-0", "12345678901234567890123456789012345678901234567890")) writeToString(readFromString[Json](x)) shouldBe x
      for ((x, printed) <- Seq(("1e100", "1E+100"), ("0.0000001", "1E-7"))) {
        writeToString(readFromString[Json](x)) shouldBe printed
        jawn.parse(x).toOption.get.noSpaces shouldBe x
        readFromString[Json](x).asNumber.get.toBigDecimal shouldBe jawn.parse(x).toOption.get.asNumber.get.toBigDecimal
      }
      readFromString[Json]("""{"a":1,"a":2}""").noSpaces shouldBe """{"a":2}"""
    }
    "tell the truth about differences of codecs" in {
      import CirceCodecs._
      val digits = "1." + "1" * 40
      val (exact, rounded) = decoded[BigDecimal](digits)(using Decoder.decodeBigDecimal, bigDecimalC3C)
      exact.get.precision shouldBe 41
      rounded.get.precision shouldBe 34
      for (json <- Seq("1e400", "1" * 308)) decoded[BigInt](json)(using Decoder.decodeBigInt, bigIntC3C) should matchPattern { case (Some(_), None) => }
      for (json <- Seq("\"1\"", "\"12026\"")) decoded[Year](json)(using Decoder.decodeYear, yearC3C) should matchPattern { case (Some(_), None) => }
      for (json <- Seq("\"2026\"", "\"+12026\"")) decoded[Year](json)(using Decoder.decodeYear, yearC3C) should matchPattern { case (Some(_), Some(_)) => }
      decoded[Duration]("\"pt1h\"")(using Decoder.decodeDuration, durationC3C) should matchPattern { case (Some(_), None) => }
      decoded[Period]("\"p1d\"")(using Decoder.decodePeriod, periodC3C) should matchPattern { case (Some(_), None) => }
      decoded[Instant]("\"2026-12-31T24:00:00Z\"")(using Decoder.decodeInstant, instantC3C) shouldBe (Some(Instant.parse("2027-01-01T00:00:00Z")), None)
    }
    "tell the truth about JSON of codecs" in {
      import CirceCodecs._
      for (json <- Seq("1", "1.0", "1e0", "\"1\"", "\"1.0\"")) withClue(json) {
        val x = jawn.parse(json).toOption.get
        x.as[Int](using intC3C) shouldBe Right(1)
        x.as[Long](using longC3C) shouldBe Right(1L)
        x.as[Short](using shortC3C) shouldBe Right(1: Short)
        x.as[Byte](using byteC3C) shouldBe Right(1: Byte)
        x.as[BigInt](using bigIntC3C) shouldBe Right(BigInt(1))
        x.as[BigDecimal](using bigDecimalC3C) shouldBe Right(BigDecimal(1))
      }
      for (x <- Seq(Double.NaN, Double.PositiveInfinity)) doubleC3C(x) shouldBe Json.Null
      Json.Null.as[Double](using doubleC3C).toOption.get.isNaN shouldBe true
      Json.Null.as[Float](using floatC3C).toOption.get.isNaN shouldBe true
      for (x <- Seq(0.1, 1e10, 1.5e300, 100.0)) doubleC3C(x).noSpaces shouldBe Encoder.encodeDouble(x).noSpaces
      for (time <- Seq("12:30", "12:30:45", "12:30:45.120", "12:30:45.123").map(x => ZonedDateTime.parse(s"2026-12-31T$x+01:00[Europe/Warsaw]"))) {
        def check[A](x: A, fast: Encoder[A], standard: Codec[A]): Unit = {
          fast(x).as[A](using standard) shouldBe Right(x)
          if (time.toString.contains(":45+") || time.getNano == 123000000) fast(x) shouldBe standard(x)
          else {
            fast(x) should not be standard(x)
            fast(x) shouldBe x.toString.asJson
          }
        }

        def codec[A](using d: Decoder[A], e: Encoder[A]): Codec[A] = Codec.from(d, e)

        check(time, zonedDateTimeC3C, codec(using Decoder.decodeZonedDateTime, Encoder.encodeZonedDateTime))
        check(time.toOffsetDateTime, offsetDateTimeC3C, codec(using Decoder.decodeOffsetDateTime, Encoder.encodeOffsetDateTime))
        check(time.toOffsetDateTime.toOffsetTime, offsetTimeC3C, codec(using Decoder.decodeOffsetTime, Encoder.encodeOffsetTime))
        check(time.toLocalDateTime, localDateTimeC3C, codec(using Decoder.decodeLocalDateTime, Encoder.encodeLocalDateTime))
        check(time.toLocalTime, localTimeC3C, codec(using Decoder.decodeLocalTime, Encoder.encodeLocalTime))
        instantC3C(time.toInstant) shouldBe Encoder.encodeInstant(time.toInstant)
        localDateC3C(time.toLocalDate) shouldBe Encoder.encodeLocalDate(time.toLocalDate)
      }
      for (x <- Seq(Duration.ofMillis(1500), Duration.ofMillis(-1500), Duration.ZERO)) durationC3C(x) shouldBe Encoder.encodeDuration(x)
      for (x <- Seq(Period.ZERO, Period.of(1, -2, 3))) periodC3C(x) shouldBe Encoder.encodePeriod(x)
      for (x <- Seq(Year.of(2026), Year.of(12026))) yearC3C(x) shouldBe Encoder.encodeYear(x)
      val names = CirceCodecs.getClass.getMethods.map(_.getName).filter(_.endsWith("C3C")).toSet
      names should not contain "zoneIdC3C"
      names should not contain "zoneOffsetC3C"
      // messages of errors have only the name of the type
      "x".asJson.as[LocalDate](using localDateC3C).swap.toOption.get.message shouldBe "LocalDate"
    }
    "tell the truth about the JSON of `makeCirceLike`" in {
      given Codec[Event] = deriveCodec
      given Codec[Message] = deriveCodec
      val codec: JsonValueCodec[Message] = JsonCodecMaker.makeCirceLike
      for (x <- Seq(
        Message(1, List(Event.Created(1, None, Nil), Event.Created(2, Some("x"), List("y")), Event.Closed), 2.50, Map("a" -> 1)),
        Message(Long.MaxValue, Nil)
      )) {
        val json = writeToString(x)(using codec)
        json shouldBe x.asJson.noSpaces
        readFromString(json)(using codec) shouldBe x
        jawn.decode[Message](json) shouldBe Right(x)
      }
      for (json <- Seq("1.0", "1e0", "\"1\"")) readFromString[Int](json)(using JsonCodecMaker.makeCirceLike) shouldBe 1
    }
  }
}
