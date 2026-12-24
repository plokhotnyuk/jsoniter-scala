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

package com.github.plokhotnyuk.jsoniter_scala.benchmark.json

import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.GoogleMapsAPI._
import org.openjdk.jmh.annotations.Benchmark

class GoogleMapsAPIReading extends GoogleMapsAPIBenchmark {
  @Benchmark
  def avSystemGenCodec(): DistanceMatrix = {
    import com.avsystem.commons.serialization.json._
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.AVSystemCodecs._
    import java.nio.charset.StandardCharsets.UTF_8

    JsonStringInput.read[DistanceMatrix](new String(jsonBytes, UTF_8))
  }

  @Benchmark
  def borer(): DistanceMatrix = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.BorerJsonEncodersDecoders._
    import io.bullet.borer.Json

    Json.decode(jsonBytes).to[DistanceMatrix].value
  }

  @Benchmark
  def circe(): DistanceMatrix = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.CirceEncodersDecoders._
    import io.circe.jawn._

    decodeByteArray[DistanceMatrix](jsonBytes) match {
      case Right(x) => x
      case Left(e) => throw e
    }
  }

  @Benchmark
  def circeJsoniter(): DistanceMatrix = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.CirceJsoniterCodecs._
    import com.github.plokhotnyuk.jsoniter_scala.core._
    import io.circe.Decoder

    Decoder[DistanceMatrix].decodeJson(readFromArray(jsonBytes)) match {
      case Right(x) => x
      case Left(e) => throw e
    }
  }

  @Benchmark
  def dslJsonScala(): DistanceMatrix = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.DslPlatformJson._

    dslJsonDecode[DistanceMatrix](jsonBytes)
  }

  @Benchmark
  def foryJsonScala(): DistanceMatrix = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Fory

    Fory.foryJson.fromJson(jsonBytes, classOf[DistanceMatrix])
  }

  @Benchmark
  def jacksonScala(): DistanceMatrix = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.JacksonSerDesers._

    jacksonMapper.readValue[DistanceMatrix](jsonBytes)
  }

  @Benchmark
  def json4sJackson(): DistanceMatrix = {
    import org.json4s._
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Json4sJacksonMappers._
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.CommonJson4sFormats._

    mapper.readValue[JValue](jsonBytes, jValueType).extract[DistanceMatrix]
  }

  @Benchmark
  def json4sNative(): DistanceMatrix = {
    import org.json4s._
    import org.json4s.native.JsonMethods._
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.CommonJson4sFormats._
    import java.nio.charset.StandardCharsets.UTF_8

    parse(new String(jsonBytes, UTF_8)).extract[DistanceMatrix]
  }

  @Benchmark
  def jsoniterScala(): DistanceMatrix = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.JsoniterScalaCodecs._
    import com.github.plokhotnyuk.jsoniter_scala.core._

    readFromArray[DistanceMatrix](jsonBytes)
  }

  @Benchmark
  def playJson(): DistanceMatrix = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.PlayJsonFormats._
    import play.api.libs.json.Json

    Json.parse(jsonBytes).as[DistanceMatrix]
  }

  @Benchmark
  def playJsonJsoniter(): DistanceMatrix = {
    import com.evolutiongaming.jsonitertool.PlayJsonJsoniter._
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.PlayJsonFormats._
    import com.github.plokhotnyuk.jsoniter_scala.core._

    readFromArray(jsonBytes).as[DistanceMatrix]
  }

  @Benchmark
  def smithy4sJson(): DistanceMatrix = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Smithy4sJCodecs._
    import com.github.plokhotnyuk.jsoniter_scala.core._

    readFromArray[DistanceMatrix](jsonBytes)
  }

  @Benchmark
  def sprayJson(): DistanceMatrix = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.SprayFormats._
    import spray.json._

    JsonParser(jsonBytes).convertTo[DistanceMatrix]
  }

  @Benchmark
  def uPickle(): DistanceMatrix = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.UPickleReaderWriters._

    read[DistanceMatrix](jsonBytes, trace = false)
  }

  @Benchmark
  def weePickle(): DistanceMatrix = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.WeePickleFromTos._
    import com.rallyhealth.weepickle.v1.WeePickle.ToScala

    FromJson(jsonBytes).transform(ToScala[DistanceMatrix])
  }

  @Benchmark
  def zioBlocks(): DistanceMatrix = ZioBlocksCodecs.googleMapsAPICodec.decode(jsonBytes) match {
    case Right(x) => x
    case Left(e) => throw e
  }

  @Benchmark
  def zioJson(): DistanceMatrix = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.ZioJsonCodecs._
    import zio.json.DecoderOps
    import java.nio.charset.StandardCharsets.UTF_8

    new String(jsonBytes, UTF_8).fromJson[DistanceMatrix] match {
      case Right(x) => x
      case Left(e) => sys.error(e)
    }
  }

  @Benchmark
  def zioSchemaJson(): DistanceMatrix = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.ZioSchemaJsonCodecs._
    import java.nio.charset.StandardCharsets.UTF_8

    googleMapsAPICodec.decodeJson(new String(jsonBytes, UTF_8)) match {
      case Right(x) => x
      case Left(e) => sys.error(e)
    }
  }
}