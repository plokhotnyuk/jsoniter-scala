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

import com.avsystem.commons.serialization.GenCodec
import com.avsystem.commons.serialization.GenCodec.{fromApplyUnapplyProvider, materialize, materializeRecursively, transformed}
import com.avsystem.commons.serialization.json.JsonBinaryFormat.{Base64, HexString}
import com.avsystem.commons.serialization.json.JsonOptions
import com.epam.deltix.dfp.Decimal64
import com.github.plokhotnyuk.jsoniter_scala.benchmark.BitMask.toBitMask
import com.github.plokhotnyuk.jsoniter_scala.benchmark.SuitEnum.SuitEnum
import java.math.MathContext
import java.time._
import java.util.UUID
import scala.collection.immutable.{BitSet, IntMap, LongMap, Map}
import scala.collection.mutable

object AVSystemCodecs {
  val jsonOptions: JsonOptions =
    JsonOptions.Default.copy(mathContext = MathContext.UNLIMITED /* WARNING: It is an unsafe option for open systems */)
  val jsonBase16Options: JsonOptions = JsonOptions.Default.copy(binaryFormat = HexString)
  val jsonBase64Options: JsonOptions = JsonOptions.Default.copy(binaryFormat = Base64())
  implicit lazy val decimal64GenCodec: GenCodec[Decimal64] = // lazy to avoid linking of JVM-only classes for JS and Native
    transformed[Decimal64, java.math.BigDecimal](_.toBigDecimal, x => Decimal64.fromBigDecimal(x))
  implicit val durationGenCodec: GenCodec[Duration] = transformed(_.toString, Duration.parse)
  implicit val suitEnumGenCodec: GenCodec[SuitEnum] = transformed(_.toString, SuitEnum.withName)
  implicit val instantGenCodec: GenCodec[Instant] = transformed(_.toString, Instant.parse)
  implicit val localDateGenCodec: GenCodec[LocalDate] = transformed(_.toString, LocalDate.parse)
  implicit val localDateTimeGenCodec: GenCodec[LocalDateTime] = transformed(_.toString, LocalDateTime.parse)
  implicit val localTimeGenCodec: GenCodec[LocalTime] = transformed(_.toString, LocalTime.parse)
  implicit val monthDayGenCodec: GenCodec[MonthDay] = transformed(_.toString, MonthDay.parse)
  implicit val offsetDateTimeGenCodec: GenCodec[OffsetDateTime] = transformed(_.toString, OffsetDateTime.parse)
  implicit val offsetTimeGenCodec: GenCodec[OffsetTime] = transformed(_.toString, OffsetTime.parse)
  implicit val periodGenCodec: GenCodec[Period] = transformed(_.toString, Period.parse)
  implicit val suitADTGenCodec: GenCodec[SuitADT] = transformed[SuitADT, String](_.toString, {
    val m = Map(
      "Hearts" -> Hearts,
      "Spades" -> Spades,
      "Diamonds" -> Diamonds,
      "Clubs" -> Clubs)
    s => m.getOrElse(s, throw new IllegalArgumentException("SuitADT"))
  })
  implicit val uuidGenCodec: GenCodec[UUID] = GenCodec.UuidCodec
  implicit val yearGenCodec: GenCodec[Year] = transformed(_.toString, Year.parse)
  implicit val yearMonthGenCodec: GenCodec[YearMonth] = transformed(_.toString, YearMonth.parse)
  implicit val zonedDateTimeGenCodec: GenCodec[ZonedDateTime] = transformed(_.toString, ZonedDateTime.parse)
  implicit val zoneIdGenCodec: GenCodec[ZoneId] = transformed(_.toString, ZoneId.of)
  implicit val zoneOffsetGenCodec: GenCodec[ZoneOffset] = transformed(_.toString, ZoneOffset.of)
  implicit val bitSetGenCodec: GenCodec[BitSet] =
    transformed(_.toArray, (arr: Array[Int]) => BitSet.fromBitMaskNoCopy(toBitMask(arr, Int.MaxValue /* WARNING: It is an unsafe option for open systems */)))
  implicit val extractFieldsGenCodec: GenCodec[ExtractFields] = materializeRecursively
  implicit val geoJSONGenCodec: GenCodec[GeoJSON.GeoJSON] = materializeRecursively
  implicit val gitHubActionAPIGenCodec: GenCodec[GitHubActionsAPI.Response] = {
    object ArtifactBuilder {
      def apply(id: Long, node_id: String, name: String, size_in_bytes: Long, url: String, archive_download_url: String,
                expired: String, created_at: Instant, expires_at: Instant): GitHubActionsAPI.Artifact =
        GitHubActionsAPI.Artifact(id, node_id, name, size_in_bytes, url, archive_download_url,
          expired.toBoolean, created_at, expires_at)

      def unapply(a: GitHubActionsAPI.Artifact): Option[(Long, String, String, Long, String, String, String, Instant, Instant)] =
        Some((a.id, a.node_id, a.name, a.size_in_bytes, a.url, a.archive_download_url,
          a.expired.toString, a.created_at, a.expires_at))
    }

    implicit val c1: GenCodec[GitHubActionsAPI.Artifact] = fromApplyUnapplyProvider(ArtifactBuilder)
    materialize
  }
  implicit val googleMapsAPIGenCodec: GenCodec[GoogleMapsAPI.DistanceMatrix] = materializeRecursively
  implicit val intMapOfBooleansGenCodec: GenCodec[IntMap[Boolean]] =
    transformed(m => (m: Map[Int, Boolean]),
      (m: Map[Int, Boolean]) => m.foldLeft(IntMap.empty[Boolean])((im, p) => im.updated(p._1, p._2)))
  implicit val longMapOfBooleansGenCodec: GenCodec[LongMap[Boolean]] =
    transformed(m => (m: Map[Long, Boolean]),
      (m: Map[Long, Boolean]) => m.foldLeft(LongMap.empty[Boolean])((lm, p) => lm.updated(p._1, p._2)))
  implicit val missingReqFieldGenCodec: GenCodec[MissingRequiredFields] = materializeRecursively
  implicit val mutableBitSetGenCodec: GenCodec[mutable.BitSet] =
    transformed(_.toArray, (a: Array[Int]) => mutable.BitSet.fromBitMaskNoCopy(toBitMask(a, Int.MaxValue /* WARNING: It is an unsafe option for open systems */)))
  implicit val mutableLongMapOfBooleansGenCodec: GenCodec[mutable.LongMap[Boolean]] =
    transformed(m => (m: mutable.Map[Long, Boolean]),
      (m: mutable.Map[Long, Boolean]) => m.foldLeft(new mutable.LongMap[Boolean]) { (lm, p) =>
        lm.update(p._1, p._2)
        lm
      })
  implicit val nestedStructsGenCodec: GenCodec[NestedStructs] = materializeRecursively
  implicit val openRTBGenCodec: GenCodec[OpenRTB.BidRequest] = materializeRecursively
  implicit val twitterAPIGenCodec: GenCodec[TwitterAPI.Tweet] = materializeRecursively
}
