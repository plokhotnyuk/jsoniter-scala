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

package com.github.plokhotnyuk.jsoniter_scala.benchmark

import com.epam.deltix.dfp.Decimal64
import com.fasterxml.jackson.core.json.JsonWriteFeature
import com.fasterxml.jackson.core.{JsonFactoryBuilder, JsonGenerator, StreamReadFeature, StreamWriteFeature}
import com.fasterxml.jackson.core.util.{DefaultIndenter, DefaultPrettyPrinter}
import com.github.plokhotnyuk.jsoniter_scala.benchmark.GoogleMapsAPI.DistanceMatrix
import com.github.plokhotnyuk.jsoniter_scala.benchmark.SuitEnum.SuitEnum
import com.rallyhealth.weejson.v1.jackson.CustomPrettyPrinter.FieldSepPrettyPrinter
import com.rallyhealth.weejson.v1.jackson.{JsonGeneratorOps, JsonParserOps}
import com.rallyhealth.weepickle.v1.WeePickle._
import com.rallyhealth.weepickle.v1.core.Visitor
import java.time._

object WeePickleFromTos extends WeePickleFromTos1 with WeePickleFromTos2 {
  private[this] def defaultJsonFactoryBuilder: JsonFactoryBuilder = new JsonFactoryBuilder()
    .configure(StreamReadFeature.USE_FAST_DOUBLE_PARSER, true)
    .configure(StreamWriteFeature.USE_FAST_DOUBLE_WRITER, true)
    .configure(StreamReadFeature.USE_FAST_BIG_NUMBER_PARSER, true)

  object FromJson extends JsonParserOps(defaultJsonFactoryBuilder.build())

  object ToJson extends JsonGeneratorOps(defaultJsonFactoryBuilder.build())

  object ToPrettyJson extends JsonGeneratorOps(defaultJsonFactoryBuilder.build()) {
    override protected def wrapGenerator(g: JsonGenerator): JsonGenerator =
      g.setPrettyPrinter(new FieldSepPrettyPrinter({
        val indenter = new DefaultIndenter("  ", "\n")
        new DefaultPrettyPrinter().withObjectIndenter(indenter).withArrayIndenter(indenter)
      }))
  }

  object ToEscapedNonAsciiJson extends JsonGeneratorOps(
    defaultJsonFactoryBuilder
      .enable(JsonWriteFeature.ESCAPE_NON_ASCII)
      .build()
  )

  // Overrides WeePickle defaults that serialize big numbers as JSON strings
  implicit val bigDecimalFrom: From[BigDecimal] = new From[BigDecimal] {
    def transform0[R](v: BigDecimal, out: Visitor[_, R]): R = out.visitFloat64String(v.toString)
  }
  implicit val bigIntFrom: From[BigInt] = new From[BigInt] {
    def transform0[R](v: BigInt, out: Visitor[_, R]): R = out.visitFloat64String(v.toString)
  }
  implicit val decimal64From: From[Decimal64] = new From[Decimal64] {
    def transform0[R](v: Decimal64, out: Visitor[_, R]): R = out.visitFloat64String(v.toBigDecimal.toString)
  }
  implicit val decimal64To: To[Decimal64] = ToBigDecimal.map(x => Decimal64.fromBigDecimal(x.bigDecimal))
  implicit val durationFromTo: FromTo[Duration] = fromTo[String].bimap(_.toString, Duration.parse)
  implicit val enumADTFromTo: FromTo[SuitADT] = fromTo[String].bimap(_.toString, {
    val suite = Map(
      "Hearts" -> Hearts,
      "Spades" -> Spades,
      "Diamonds" -> Diamonds,
      "Clubs" -> Clubs)
    s => suite.getOrElse(s, throw new IllegalArgumentException("SuitADT"))
  })
  implicit val enumFromTo: FromTo[SuitEnum] = fromToEnumerationName(SuitEnum)
  implicit val extractFieldsFromTos: FromTo[ExtractFields] = macroFromTo
  implicit val javaEnumFromTo: FromTo[Suit] = fromTo[String].bimap(_.toString, Suit.valueOf)
  implicit val geoJsonFromTos: FromTo[GeoJSON.GeoJSON] = {
    implicit val ft1: FromTo[GeoJSON.SimpleGeometry] = FromTo.merge(
      macroFromTo[GeoJSON.Point],
      macroFromTo[GeoJSON.MultiPoint],
      macroFromTo[GeoJSON.LineString],
      macroFromTo[GeoJSON.MultiLineString],
      macroFromTo[GeoJSON.Polygon],
      macroFromTo[GeoJSON.MultiPolygon]
    )
    implicit val ft2: FromTo[GeoJSON.Geometry] = FromTo.merge(
      macroFromTo[GeoJSON.Point],
      macroFromTo[GeoJSON.MultiPoint],
      macroFromTo[GeoJSON.LineString],
      macroFromTo[GeoJSON.MultiLineString],
      macroFromTo[GeoJSON.Polygon],
      macroFromTo[GeoJSON.MultiPolygon],
      macroFromTo[GeoJSON.GeometryCollection]
    )
    implicit val ft3: FromTo[GeoJSON.SimpleGeoJSON] = FromTo.merge(macroFromTo[GeoJSON.Feature])
    FromTo.merge(macroFromTo[GeoJSON.Feature], macroFromTo[GeoJSON.FeatureCollection])
  }
  implicit val gitHubActionsAPIFromTos: FromTo[GitHubActionsAPI.Response] = {
    implicit val ft1: FromTo[Boolean] = fromTo[String].bimap(_.toString, _.toBoolean)
    implicit val ft2: FromTo[GitHubActionsAPI.Artifact] = macroFromTo
    macroFromTo
  }
  implicit val googleMapsAPIDistanceMatrixFromTos: FromTo[DistanceMatrix] = {
    implicit val ft1: FromTo[GoogleMapsAPI.Value] = macroFromTo
    implicit val ft2: FromTo[GoogleMapsAPI.Elements] = macroFromTo
    implicit val ft3: FromTo[GoogleMapsAPI.Rows] = macroFromTo
    macroFromTo
  }
  implicit val missingRequiredFieldsFromTos: FromTo[MissingRequiredFields] = macroFromTo
  implicit val monthDayFromTo: FromTo[MonthDay] = fromTo[String].bimap(_.toString, MonthDay.parse)
  implicit val nestedStructsFromTos: FromTo[NestedStructs] = macroFromTo
  implicit val offsetTimeFromTo: FromTo[OffsetTime] = fromTo[String].bimap(_.toString, OffsetTime.parse)
}

trait WeePickleFromTos1 {
  implicit val openRTBBidRequestFromTos: FromTo[OpenRTB.BidRequest] = {
    implicit val ft1: FromTo[OpenRTB.Segment] = macroFromTo
    implicit val ft2: FromTo[OpenRTB.Format] = macroFromTo
    implicit val ft3: FromTo[OpenRTB.Deal] = macroFromTo
    implicit val ft4: FromTo[OpenRTB.Metric] = macroFromTo
    implicit val ft5: FromTo[OpenRTB.Banner] = macroFromTo
    implicit val ft6: FromTo[OpenRTB.Audio] = macroFromTo
    implicit val ft7: FromTo[OpenRTB.Video] = macroFromTo
    implicit val ft8: FromTo[OpenRTB.Native] = macroFromTo
    implicit val ft9: FromTo[OpenRTB.Pmp] = macroFromTo
    implicit val ft10: FromTo[OpenRTB.Producer] = macroFromTo
    implicit val ft11: FromTo[OpenRTB.Data] = macroFromTo
    implicit val ft12: FromTo[OpenRTB.Content] = macroFromTo
    implicit val ft13: FromTo[OpenRTB.Publisher] = macroFromTo
    implicit val ft14: FromTo[OpenRTB.Geo] = macroFromTo
    implicit val ft15: FromTo[OpenRTB.Imp] = macroFromTo
    implicit val ft16: FromTo[OpenRTB.Site] = macroFromTo
    implicit val ft17: FromTo[OpenRTB.App] = macroFromTo
    implicit val ft18: FromTo[OpenRTB.Device] = macroFromTo
    implicit val ft19: FromTo[OpenRTB.User] = macroFromTo
    implicit val ft20: FromTo[OpenRTB.Source] = macroFromTo
    implicit val ft21: FromTo[OpenRTB.Reqs] = macroFromTo
    macroFromTo
  }
}

trait WeePickleFromTos2 {
  implicit val periodFromTo: FromTo[Period] = fromTo[String].bimap(_.toString, Period.parse)
  implicit val twitterAPIFromTos: FromTo[TwitterAPI.Tweet] = {
    implicit val ft1: FromTo[TwitterAPI.Urls] = macroFromTo
    implicit val ft2: FromTo[TwitterAPI.Url] = macroFromTo
    implicit val ft3: FromTo[TwitterAPI.UserMentions] = macroFromTo
    implicit val ft4: FromTo[TwitterAPI.Entities] = macroFromTo
    implicit val ft5: FromTo[TwitterAPI.UserEntities] = macroFromTo
    implicit val ft6: FromTo[TwitterAPI.User] = macroFromTo
    implicit val ft7: FromTo[TwitterAPI.RetweetedStatus] = macroFromTo
    macroFromTo
  }
  implicit val yearMonthFromTo: FromTo[YearMonth] = fromTo[String].bimap(_.toString, YearMonth.parse)
  implicit val yearFromTo: FromTo[Year] = fromTo[String].bimap(_.toString, Year.parse)
  implicit val zoneOffsetFromTo: FromTo[ZoneOffset] = fromTo[String].bimap(_.toString, ZoneOffset.of)

  val fromNonBinaryByteArray: From[Array[Byte]] = ArrayFrom[Byte](new From[Byte] {
    // Force encoding as [0,1,255] rather than base64, e.g. Visitor.visitBinary().
    // Otherwise, WeePickle defaults to jackson.JsonGenerator.writeBinary()'s default.
    // Hack: Trick the `ArrayFrom` impl with a arg that does not eq `FromByte`.
    def transform0[R](v: Byte, out: Visitor[_, R]): R = out.visitInt32(v)
  })
}
