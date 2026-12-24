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

class ArrayOfShortsReading extends ArrayOfShortsBenchmark {
  @Benchmark
  def avSystemGenCodec(): Array[Short] = {
    import com.avsystem.commons.serialization.json._
    import java.nio.charset.StandardCharsets.UTF_8

    JsonStringInput.read[Array[Short]](new String(jsonBytes, UTF_8))
  }

  @Benchmark
  def borer(): Array[Short] = {
    import io.bullet.borer.Json

    Json.decode(jsonBytes).to[Array[Short]].value
  }

  @Benchmark
  def circe(): Array[Short] = {
    import io.circe.jawn._

    decodeByteArray[Array[Short]](jsonBytes) match {
      case Right(x) => x
      case Left(e) => throw e
    }
  }

  @Benchmark
  def circeJsoniter(): Array[Short] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.CirceJsoniterCodecs._
    import com.github.plokhotnyuk.jsoniter_scala.circe.CirceCodecs._
    import com.github.plokhotnyuk.jsoniter_scala.core._
    import io.circe.Decoder

    Decoder[Array[Short]].decodeJson(readFromArray(jsonBytes)) match {
      case Right(x) => x
      case Left(e) => throw e
    }
  }

  @Benchmark
  def dslJsonScala(): Array[Short] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.DslPlatformJson._

    dslJsonDecode[Array[Short]](jsonBytes)
  }

  @Benchmark
  def foryJsonScala(): Array[Short] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Fory

    Fory.foryJson.fromJson(jsonBytes, classOf[Array[Short]])
  }

  @Benchmark
  def jacksonScala(): Array[Short] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.JacksonSerDesers._

    jacksonMapper.readValue[Array[Short]](jsonBytes)
  }

  @Benchmark
  def json4sJackson(): Array[Short] = {
    import org.json4s._
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Json4sJacksonMappers._
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.CommonJson4sFormats._

    mapper.readValue[JValue](jsonBytes, jValueType).extract[Array[Short]]
  }

  @Benchmark
  def json4sNative(): Array[Short] = {
    import org.json4s._
    import org.json4s.native.JsonMethods._
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.CommonJson4sFormats._
    import java.nio.charset.StandardCharsets.UTF_8

    parse(new String(jsonBytes, UTF_8)).extract[Array[Short]]
  }

  @Benchmark
  def jsoniterScala(): Array[Short] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.JsoniterScalaCodecs._
    import com.github.plokhotnyuk.jsoniter_scala.core._

    readFromArray[Array[Short]](jsonBytes)
  }

  @Benchmark
  def playJson(): Array[Short] = {
    import play.api.libs.json.Json

    Json.parse(jsonBytes).as[Array[Short]]
  }

  @Benchmark
  def playJsonJsoniter(): Array[Short] = {
    import com.evolutiongaming.jsonitertool.PlayJsonJsoniter._
    import com.github.plokhotnyuk.jsoniter_scala.core._

    readFromArray[play.api.libs.json.JsValue](jsonBytes).as[Array[Short]]
  }

  @Benchmark
  def smithy4sJson(): Array[Short] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Smithy4sJCodecs._
    import com.github.plokhotnyuk.jsoniter_scala.core._

    readFromArray[Array[Short]](jsonBytes)
  }

  @Benchmark
  def sprayJson(): Array[Short] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.SprayFormats._
    import spray.json._

    JsonParser(jsonBytes).convertTo[Array[Short]]
  }

  @Benchmark
  def uPickle(): Array[Short] = {
    import upickle.default._

    read[Array[Short]](jsonBytes, trace = false)
  }

  @Benchmark
  def weePickle(): Array[Short] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.WeePickleFromTos._
    import com.rallyhealth.weepickle.v1.WeePickle.ToScala

    FromJson(jsonBytes).transform(ToScala[Array[Short]])
  }

  @Benchmark
  def zioBlocks(): Array[Short] = ZioBlocksCodecs.arrayOfShortsCodec.decode(jsonBytes) match {
    case Right(x) => x
    case Left(e) => throw e
  }

  @Benchmark
  def zioJson(): Array[Short] = {
    import zio.json.DecoderOps
    import java.nio.charset.StandardCharsets.UTF_8

    new String(jsonBytes, UTF_8).fromJson[Array[Short]] match {
      case Right(x) => x
      case Left(e) => sys.error(e)
    }
  }

  @Benchmark
  def zioSchemaJson(): Array[Short] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.ZioSchemaJsonCodecs._
    import java.nio.charset.StandardCharsets.UTF_8

    arrayOfShortsCodec.decodeJson(new String(jsonBytes, UTF_8)) match {
      case Right(x) => x
      case Left(e) => sys.error(e)
    }
  }
}