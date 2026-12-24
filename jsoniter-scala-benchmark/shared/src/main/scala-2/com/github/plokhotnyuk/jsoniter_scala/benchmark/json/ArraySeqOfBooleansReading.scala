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
import scala.collection.immutable.ArraySeq

class ArraySeqOfBooleansReading extends ArraySeqOfBooleansBenchmark {
  @Benchmark
  def avSystemGenCodec(): ArraySeq[Boolean] = {
    import com.avsystem.commons.serialization.json._
    import java.nio.charset.StandardCharsets.UTF_8

    JsonStringInput.read[ArraySeq[Boolean]](new String(jsonBytes, UTF_8))
  }

  @Benchmark
  def borer(): ArraySeq[Boolean] = {
    import io.bullet.borer.Json

    Json.decode(jsonBytes).to[ArraySeq[Boolean]].value
  }

  @Benchmark
  def circe(): ArraySeq[Boolean] = {
    import io.circe.jawn._

    decodeByteArray[ArraySeq[Boolean]](jsonBytes) match {
      case Right(x) => x
      case Left(e) => throw e
    }
  }

  @Benchmark
  def circeJsoniter(): ArraySeq[Boolean] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.CirceJsoniterCodecs._
    import com.github.plokhotnyuk.jsoniter_scala.core._
    import io.circe.Decoder

    Decoder[ArraySeq[Boolean]].decodeJson(readFromArray(jsonBytes)) match {
      case Right(x) => x
      case Left(e) => throw e
    }
  }

  /* FIXME: DSL-JSON doesn't support parsing of ArraySeq
    @Benchmark
    def dslJsonScala(): ArraySeq[Boolean] = {
      import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.DslPlatformJson._

      dslJsonDecode[ArraySeq[Boolean]](jsonBytes)
    }
  */
  @Benchmark
  def foryJsonScala(): ArraySeq[Boolean] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Fory

    Fory.foryJson.fromJson(jsonBytes, Fory.arraySeqOfBooleansType)
  }

  @Benchmark
  def jacksonScala(): ArraySeq[Boolean] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.JacksonSerDesers._

    jacksonMapper.readValue[ArraySeq[Boolean]](jsonBytes)
  }

  /* FIXME: json4s.jackson throws org.json4s.MappingException: unknown error
    @Benchmark
    def json4sJackson(): ArraySeq[Boolean] = {
      import org.json4s._
      import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Json4sJacksonMappers._
      import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.CommonJson4sFormats._

      mapper.readValue[JValue](jsonBytes, jValueType).extract[ArraySeq[Boolean]]
    }
  */
  /* FIXME: json4s.native throws org.json4s.MappingException: unknown error
    @Benchmark
    def json4sNative(): ArraySeq[Boolean] = {
      import org.json4s._
      import org.json4s.native.JsonMethods._
      import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.CommonJson4sFormats._
      import java.nio.charset.StandardCharsets.UTF_8

      parse(new String(jsonBytes, UTF_8)).extract[ArraySeq[Boolean]]
    }
  */
  @Benchmark
  def jsoniterScala(): ArraySeq[Boolean] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.JsoniterScalaCodecs._
    import com.github.plokhotnyuk.jsoniter_scala.core._

    readFromArray[ArraySeq[Boolean]](jsonBytes)
  }

  @Benchmark
  def playJson(): ArraySeq[Boolean] = {
    import play.api.libs.json.Json

    Json.parse(jsonBytes).as[ArraySeq[Boolean]]
  }

  @Benchmark
  def playJsonJsoniter(): ArraySeq[Boolean] = {
    import com.evolutiongaming.jsonitertool.PlayJsonJsoniter._
    import com.github.plokhotnyuk.jsoniter_scala.core._

    readFromArray(jsonBytes).as[ArraySeq[Boolean]]
  }

  @Benchmark
  def smithy4sJson(): ArraySeq[Boolean] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Smithy4sJCodecs._
    import com.github.plokhotnyuk.jsoniter_scala.core._

    readFromArray[ArraySeq[Boolean]](jsonBytes)
  }

  @Benchmark
  def sprayJson(): ArraySeq[Boolean] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.SprayFormats._
    import spray.json._

    JsonParser(jsonBytes).convertTo[ArraySeq[Boolean]]
  }

  @Benchmark
  def uPickle(): ArraySeq[Boolean] = {
    import upickle.default._

    read[ArraySeq[Boolean]](jsonBytes, trace = false)
  }

  @Benchmark
  def weePickle(): ArraySeq[Boolean] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.WeePickleFromTos._
    import com.rallyhealth.weepickle.v1.WeePickle.ToScala

    FromJson(jsonBytes).transform(ToScala[ArraySeq[Boolean]])
  }

  @Benchmark
  def zioBlocks(): ArraySeq[Boolean] = ZioBlocksCodecs.arraySeqOfBooleansCodec.decode(jsonBytes) match {
    case Right(x) => x
    case Left(e) => throw e
  }

  @Benchmark
  def zioJson(): ArraySeq[Boolean] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.ZioJsonCodecs._
    import zio.json.DecoderOps
    import java.nio.charset.StandardCharsets.UTF_8

    new String(jsonBytes, UTF_8).fromJson[ArraySeq[Boolean]] match {
      case Right(x) => x
      case Left(e) => sys.error(e)
    }
  }

  @Benchmark
  def zioSchemaJson(): ArraySeq[Boolean] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.ZioSchemaJsonCodecs._
    import java.nio.charset.StandardCharsets.UTF_8

    arraySeqOfBooleansCodec.decodeJson(new String(jsonBytes, UTF_8)) match {
      case Right(x) => x
      case Left(e) => sys.error(e)
    }
  }
}