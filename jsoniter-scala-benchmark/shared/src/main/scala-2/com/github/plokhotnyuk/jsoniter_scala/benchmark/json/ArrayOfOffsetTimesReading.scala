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

import org.openjdk.jmh.annotations.Benchmark
import java.time.OffsetTime

class ArrayOfOffsetTimesReading extends ArrayOfOffsetTimesBenchmark {
  @Benchmark
  def avSystemGenCodec(): Array[OffsetTime] = {
    import com.avsystem.commons.serialization.json._
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.AVSystemCodecs._
    import java.nio.charset.StandardCharsets.UTF_8

    JsonStringInput.read[Array[OffsetTime]](new String(jsonBytes, UTF_8))
  }

  @Benchmark
  def borer(): Array[OffsetTime] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.BorerJsonEncodersDecoders._
    import io.bullet.borer.Json

    Json.decode(jsonBytes).to[Array[OffsetTime]].value
  }

  @Benchmark
  def circe(): Array[OffsetTime] = {
    import io.circe.jawn._

    decodeByteArray[Array[OffsetTime]](jsonBytes) match {
      case Right(x) => x
      case Left(e) => throw e
    }
  }

  @Benchmark
  def circeJsoniter(): Array[OffsetTime] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.CirceJsoniterCodecs._
    import com.github.plokhotnyuk.jsoniter_scala.circe.CirceCodecs._
    import com.github.plokhotnyuk.jsoniter_scala.core._
    import io.circe.Decoder

    Decoder[Array[OffsetTime]].decodeJson(readFromArray(jsonBytes)) match {
      case Right(x) => x
      case Left(e) => throw e
    }
  }

  @Benchmark
  def dslJsonScala(): Array[OffsetTime] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.DslPlatformJson._

    dslJsonDecode[Array[OffsetTime]](jsonBytes)
  }

  @Benchmark
  def foryJsonScala(): Array[OffsetTime] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Fory

    Fory.foryJson.fromJson(jsonBytes, classOf[Array[OffsetTime]])
  }

  @Benchmark
  def jacksonScala(): Array[OffsetTime] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.JacksonSerDesers._

    jacksonMapper.readValue[Array[OffsetTime]](jsonBytes)
  }

  @Benchmark
  def json4sJackson(): Array[OffsetTime] = {
    import org.json4s._
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Json4sJacksonMappers._
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.JavaTimeJson4sFormats._

    mapper.readValue[JValue](jsonBytes, jValueType).extract[Array[OffsetTime]]
  }

  @Benchmark
  def json4sNative(): Array[OffsetTime] = {
    import org.json4s._
    import org.json4s.native.JsonMethods._
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.JavaTimeJson4sFormats._
    import java.nio.charset.StandardCharsets.UTF_8

    parse(new String(jsonBytes, UTF_8)).extract[Array[OffsetTime]]
  }

  @Benchmark
  def jsoniterScala(): Array[OffsetTime] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.JsoniterScalaCodecs._
    import com.github.plokhotnyuk.jsoniter_scala.core._

    readFromArray[Array[OffsetTime]](jsonBytes)
  }

  @Benchmark
  def playJson(): Array[OffsetTime] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.PlayJsonFormats._
    import play.api.libs.json.Json

    Json.parse(jsonBytes).as[Array[OffsetTime]]
  }

  @Benchmark
  def playJsonJsoniter(): Array[OffsetTime] = {
    import com.evolutiongaming.jsonitertool.PlayJsonJsoniter._
    import com.github.plokhotnyuk.jsoniter_scala.core._

    readFromArray(jsonBytes).as[Array[OffsetTime]]
  }

  @Benchmark
  def sprayJson(): Array[OffsetTime] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.SprayFormats._
    import spray.json._

    JsonParser(jsonBytes).convertTo[Array[OffsetTime]]
  }

  @Benchmark
  def uPickle(): Array[OffsetTime] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.UPickleReaderWriters._

    read[Array[OffsetTime]](jsonBytes, trace = false)
  }

  @Benchmark
  def weePickle(): Array[OffsetTime] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.WeePickleFromTos._
    import com.rallyhealth.weepickle.v1.WeePickle.ToScala

    FromJson(jsonBytes).transform(ToScala[Array[OffsetTime]])
  }

  @Benchmark
  def zioBlocks(): Array[OffsetTime] = ZioBlocksCodecs.arrayOfOffsetTimesCodec.decode(jsonBytes) match {
    case Right(x) => x
    case Left(e) => throw e
  }

  @Benchmark
  def zioJson(): Array[OffsetTime] = {
    import zio.json.DecoderOps
    import java.nio.charset.StandardCharsets.UTF_8

    new String(jsonBytes, UTF_8).fromJson[Array[OffsetTime]] match {
      case Right(x) => x
      case Left(e) => sys.error(e)
    }
  }

  @Benchmark
  def zioSchemaJson(): Array[OffsetTime] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.ZioSchemaJsonCodecs._
    import java.nio.charset.StandardCharsets.UTF_8

    arrayOfOffsetTimesCodec.decodeJson(new String(jsonBytes, UTF_8)) match {
      case Right(x) => x
      case Left(e) => sys.error(e)
    }
  }
}