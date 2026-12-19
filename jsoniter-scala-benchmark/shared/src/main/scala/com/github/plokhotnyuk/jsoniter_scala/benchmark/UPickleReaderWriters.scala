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
import com.github.plokhotnyuk.jsoniter_scala.benchmark.SuitEnum.SuitEnum
import ujson.Obj
import upickle.AttributeTagged
import upickle.core.Visitor
import java.time._
import java.util.Base64
import scala.collection.immutable.{IntMap, LongMap}
import scala.collection.mutable

object UPickleReaderWriters extends AttributeTagged {
  override val tagName: String = "type"
  implicit val bigDecimalReader: Reader[BigDecimal] = numReader(s => BigDecimal(s.toString))
  implicit val bigDecimalWriter: Writer[BigDecimal] = numWriter[BigDecimal]
  implicit val bigIntReader: Reader[BigInt] = numReader(s => BigInt(s.toString))
  implicit val bigIntWriter: Writer[BigInt] = numWriter[BigInt]
  implicit lazy val decimal64Reader: Reader[Decimal64] = // lazy to avoid linking of JVM-only classes for JS and Native
    numReader(s => Decimal64.fromBigDecimal(new java.math.BigDecimal(s.toString)))
  implicit lazy val decimal64Writer: Writer[Decimal64] = new Writer[Decimal64] {
    def write0[R](out: Visitor[_, R], v: Decimal64): R = out.visitFloat64String(v.toBigDecimal.toString, -1)
  }
  implicit val longWriter: Writer[Long] = new Writer[Long] {
    def write0[R](out: Visitor[_, R], v: Long): R =
      if (v > -4503599627370496L && v < 4503599627370496L) out.visitInt64(v, -1)
      else out.visitFloat64String(String.valueOf(v), -1)
  }
  val base64ReadWriter: ReadWriter[Array[Byte]] =
    readwriter[String].bimap(Base64.getEncoder.encodeToString, Base64.getDecoder.decode)
  implicit val extractFieldsReadWriter: ReadWriter[ExtractFields] = macroRW
  implicit val geoJsonReadWriter: ReadWriter[GeoJSON.GeoJSON] = {
    implicit val v1: ReadWriter[GeoJSON.SimpleGeometry] =
      ReadWriter.merge(macroRW[GeoJSON.Point], macroRW[GeoJSON.MultiPoint], macroRW[GeoJSON.LineString],
        macroRW[GeoJSON.MultiLineString], macroRW[GeoJSON.Polygon], macroRW[GeoJSON.MultiPolygon])
    implicit val v2: ReadWriter[GeoJSON.Geometry] =
      ReadWriter.merge(macroRW[GeoJSON.Point], macroRW[GeoJSON.MultiPoint], macroRW[GeoJSON.LineString],
        macroRW[GeoJSON.MultiLineString], macroRW[GeoJSON.Polygon], macroRW[GeoJSON.MultiPolygon],
        macroRW[GeoJSON.GeometryCollection])
    implicit val v3: ReadWriter[GeoJSON.SimpleGeoJSON] =
      ReadWriter.merge(macroRW[GeoJSON.Feature])
    ReadWriter.merge(macroRW[GeoJSON.Feature], macroRW[GeoJSON.FeatureCollection])
  }
  implicit val gitHubActionsAPIFromTos: ReadWriter[GitHubActionsAPI.Response] = {
    implicit val v1: ReadWriter[Boolean] =
      ReadWriter.join(strReader(x => java.lang.Boolean.parseBoolean(x.toString)), strWriter[Boolean])
    implicit val v2: ReadWriter[GitHubActionsAPI.Artifact] = macroRW
    macroRW
  }
  implicit val googleMapsAPIReadWriter: ReadWriter[GoogleMapsAPI.DistanceMatrix] = {
    implicit val v1: ReadWriter[GoogleMapsAPI.Value] = macroRW
    implicit val v2: ReadWriter[GoogleMapsAPI.Elements] = macroRW
    implicit val v3: ReadWriter[GoogleMapsAPI.Rows] = macroRW
    macroRW
  }
  @annotation.nowarn implicit lazy val nestedStructsReadWriter: ReadWriter[NestedStructs] = macroRW
  implicit val missingRequiredFieldsReadWriter: ReadWriter[MissingRequiredFields] = macroRW
  implicit val durationReader: Reader[Duration] = strReader(Duration.parse)
  implicit val durationWriter: Writer[Duration] = strWriter[Duration]
  implicit val instantReader: Reader[Instant] = strReader(Instant.parse)
  implicit val instantWriter: Writer[Instant] = strWriter[Instant]
  implicit val localDateReader: Reader[LocalDate] = strReader(LocalDate.parse)
  implicit val localDateWriter: Writer[LocalDate] = strWriter[LocalDate]
  implicit val localDateTimeReader: Reader[LocalDateTime] = strReader(LocalDateTime.parse)
  implicit val localDateTimeWriter: Writer[LocalDateTime] = strWriter[LocalDateTime]
  implicit val localTimeReader: Reader[LocalTime] = strReader(LocalTime.parse)
  implicit val localTimeWriter: Writer[LocalTime] = strWriter[LocalTime]
  implicit val monthDayReader: Reader[MonthDay] = strReader(MonthDay.parse)
  implicit val monthDayWriter: Writer[MonthDay] = strWriter[MonthDay]
  implicit val offsetDateTimeReader: Reader[OffsetDateTime] = strReader(OffsetDateTime.parse)
  implicit val offsetDateTimeWriter: Writer[OffsetDateTime] = strWriter[OffsetDateTime]
  implicit val offsetTimeReader: Reader[OffsetTime] = strReader(OffsetTime.parse)
  implicit val offsetTimeWriter: Writer[OffsetTime] = strWriter[OffsetTime]
  implicit val openRTBReadWriter: ReadWriter[OpenRTB.BidRequest] = {
    implicit val v1: ReadWriter[OpenRTB.Segment] = macroRW
    implicit val v2: ReadWriter[OpenRTB.Format] = macroRW
    implicit val v3: ReadWriter[OpenRTB.Deal] = macroRW
    implicit val v4: ReadWriter[OpenRTB.Metric] = macroRW
    implicit val v5: ReadWriter[OpenRTB.Banner] = macroRW
    implicit val v6: ReadWriter[OpenRTB.Audio] = macroRW
    implicit val v7: ReadWriter[OpenRTB.Video] = macroRW
    implicit val v8: ReadWriter[OpenRTB.Native] = macroRW
    implicit val v9: ReadWriter[OpenRTB.Pmp] = macroRW
    implicit val v10: ReadWriter[OpenRTB.Producer] = macroRW
    implicit val v11: ReadWriter[OpenRTB.Data] = macroRW
    implicit val v12: ReadWriter[OpenRTB.Content] = macroRW
    implicit val v13: ReadWriter[OpenRTB.Publisher] = macroRW
    implicit val v14: ReadWriter[OpenRTB.Geo] = macroRW
    implicit val v15: ReadWriter[OpenRTB.Imp] = macroRW
    implicit val v16: ReadWriter[OpenRTB.Site] = macroRW
    implicit val v17: ReadWriter[OpenRTB.App] = macroRW
    implicit val v18: ReadWriter[OpenRTB.Device] = macroRW
    implicit val v19: ReadWriter[OpenRTB.User] = macroRW
    implicit val v20: ReadWriter[OpenRTB.Source] = macroRW
    implicit val v21: ReadWriter[OpenRTB.Reqs] = macroRW
    macroRW
  }
  implicit val periodReader: Reader[Period] = strReader(Period.parse)
  implicit val periodWriter: Writer[Period] = strWriter[Period]
  implicit val suiteADTReader: Reader[SuitADT] = strReader {
    val m = Map(
      "Hearts" -> Hearts,
      "Spades" -> Spades,
      "Diamonds" -> Diamonds,
      "Clubs" -> Clubs)
    s => m.getOrElse(s.toString, throw new IllegalArgumentException("SuitADT"))
  }
  implicit val suiteADTWriter: Writer[SuitADT] = strWriter[SuitADT]
  implicit val suitEnumReader: Reader[SuitEnum] = strReader[SuitEnum](x => SuitEnum.withName(x.toString))
  implicit val suitEnumWriter: Writer[SuitEnum] = strWriter[SuitEnum]
  implicit val suitReader: Reader[Suit] = strReader(s => Suit.valueOf(s.toString))
  implicit val suitWriter: Writer[Suit] = strWriter[Suit]
  implicit val yearReader: Reader[Year] = strReader(Year.parse)
  implicit val yearWriter: Writer[Year] = strWriter[Year]
  implicit val yearMonthReader: Reader[YearMonth] = strReader(YearMonth.parse)
  implicit val yearMonthWriter: Writer[YearMonth] = strWriter[YearMonth]
  implicit val zonedDateTimeReader: Reader[ZonedDateTime] = strReader(ZonedDateTime.parse)
  implicit val zonedDateTimeWriter: Writer[ZonedDateTime] = strWriter[ZonedDateTime]
  implicit val zonedIdReader: Reader[ZoneId] = strReader(s => ZoneId.of(s.toString))
  implicit val zonedIdWriter: Writer[ZoneId] = strWriter[ZoneId]
  implicit val zonedOffsetReader: Reader[ZoneOffset] = strReader(s => ZoneOffset.of(s.toString))
  implicit val zonedOffsetWriter: Writer[ZoneOffset] = strWriter[ZoneOffset]
  implicit val twitterAPIReadWriter: ReadWriter[TwitterAPI.Tweet] = {
    implicit val v1: ReadWriter[TwitterAPI.Urls] = macroRW
    implicit val v2: ReadWriter[TwitterAPI.Url] = macroRW
    implicit val v3: ReadWriter[TwitterAPI.UserMentions] = macroRW
    implicit val v4: ReadWriter[TwitterAPI.Entities] = macroRW
    implicit val v5: ReadWriter[TwitterAPI.UserEntities] = macroRW
    implicit val v6: ReadWriter[TwitterAPI.User] = macroRW
    implicit val v7: ReadWriter[TwitterAPI.RetweetedStatus] = macroRW
    macroRW
  }
  implicit val intMapOfBooleansReader: Reader[IntMap[Boolean]] =
    reader[Obj].map[IntMap[Boolean]] {
      _.value.foldLeft(IntMap.empty[Boolean]) { (m, kv) => m.updated(kv._1.toInt, kv._2.bool) }
    }
  implicit val mapOfIntsToBooleansWriter: Writer[Map[Int, Boolean]] =
    MapWriter2(stringKeyW(IntWriter), BooleanWriter)
  implicit val intMapOfBooleansWriter: Writer[IntMap[Boolean]] =
    mapOfIntsToBooleansWriter.asInstanceOf[Writer[IntMap[Boolean]]]
  implicit val longMapOfBooleansReader: Reader[LongMap[Boolean]] =
    reader[Obj].map[LongMap[Boolean]] {
      _.value.foldLeft(LongMap.empty[Boolean]) { (m, kv) => m.updated(kv._1.toLong, kv._2.bool) }
    }
  implicit val longMapOfBooleansWriter: Writer[LongMap[Boolean]] =
    MapWriter2(stringKeyW(longWriter), BooleanWriter).asInstanceOf[Writer[LongMap[Boolean]]]
  implicit val mutableLongMapOfBooleansReader: Reader[mutable.LongMap[Boolean]] =
    reader[Obj].map[mutable.LongMap[Boolean]] {
      _.value.foldLeft(new mutable.LongMap[Boolean]) { (m, kv) => m.update(kv._1.toLong, kv._2.bool); m }
    }
  implicit val mutableLongMapOfBooleansWriter: Writer[mutable.LongMap[Boolean]] =
    MapWriter3(stringKeyW(longWriter), BooleanWriter).asInstanceOf[Writer[mutable.LongMap[Boolean]]]
  implicit val mutableMapOfIntsToBooleansWriter: Writer[mutable.Map[Int, Boolean]] =
    MapWriter3(stringKeyW(IntWriter), BooleanWriter)

  private[this] def strReader[T](f: CharSequence => T): SimpleReader[T] = new SimpleReader[T] {
    override val expectedMsg = "expected string"

    override def visitString(s: CharSequence, index: Int): T = f(s)
  }

  private[this] def strWriter[V]: Writer[V] = new Writer[V] {
    def write0[R](out: Visitor[_, R], v: V): R = out.visitString(v.toString, -1)
  }

  private[this] def numReader[T](f: CharSequence => T): SimpleReader[T] = new SimpleReader[T] {
    override val expectedMsg = "expected number"

    override def visitFloat64StringParts(s: CharSequence, decIndex: Int, expIndex: Int, index: Int): T = f(s)
  }

  private[this] def numWriter[V]: Writer[V] = new Writer[V] {
    def write0[R](out: Visitor[_, R], v: V): R = out.visitFloat64String(v.toString, -1)
  }
}
