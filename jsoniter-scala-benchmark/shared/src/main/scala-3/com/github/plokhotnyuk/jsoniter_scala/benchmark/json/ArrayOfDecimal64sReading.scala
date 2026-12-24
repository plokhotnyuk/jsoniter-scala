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

import com.github.plokhotnyuk.jsoniter_scala.decimal64.Decimal64
import microbench.{Platform, Platforms}
import org.openjdk.jmh.annotations.Benchmark

class ArrayOfDecimal64sReading extends ArrayOfDecimal64sBenchmark {
  @Benchmark
  def borer(): Array[Decimal64] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Decimal64Codecs.BorerCodecs.given
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.BorerJsonEncodersDecoders._
    import io.bullet.borer.Json

    Json.decode(jsonBytes).withConfig(decodingConfig).to[Array[Decimal64]].value
  }

  @Benchmark
  def circe(): Array[Decimal64] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Decimal64Codecs.CirceCodecs.given
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.CirceEncodersDecoders._
    import io.circe.jawn._

    decodeByteArray[Array[Decimal64]](jsonBytes) match {
      case Right(x) => x
      case Left(e) => throw e
    }
  }

  @Benchmark
  def circeJsoniter(): Array[Decimal64] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Decimal64Codecs.CirceJsoniterCodecs.given
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.CirceJsoniterCodecs._
    import com.github.plokhotnyuk.jsoniter_scala.circe.CirceCodecs._
    import com.github.plokhotnyuk.jsoniter_scala.core._
    import io.circe.Decoder

    Decoder[Array[Decimal64]].decodeJson(readFromArray(jsonBytes)) match {
      case Right(x) => x
      case Left(e) => throw e
    }
  }

  @Benchmark
  @Platforms(Array(Platform.JVM))
  def foryJsonScala(): Array[Decimal64] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Decimal64Codecs.ForyCodecs._

    foryJson.fromJson(jsonBytes, classOf[Decimal64s]).xs
  }

  @Benchmark
  @Platforms(Array(Platform.JVM))
  def jacksonScala(): Array[Decimal64] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Decimal64Codecs.JacksonSerDesers._

    jacksonMapper.readValue(jsonBytes, classOf[Array[Decimal64]])
  }

  @Benchmark
  @Platforms(Array(Platform.JVM))
  @annotation.nowarn
  def json4sJackson(): Array[Decimal64] = {
    import org.json4s._
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Json4sJacksonMappers._
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Decimal64Codecs.Json4sFormats.given

    bigNumberMapper.readValue[JValue](jsonBytes, jValueType).extract[Array[Decimal64]]
  }

  @Benchmark
  @Platforms(Array(Platform.JVM))
  @annotation.nowarn
  def json4sNative(): Array[Decimal64] = {
    import org.json4s._
    import org.json4s.native.JsonMethods._
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Decimal64Codecs.Json4sFormats.given
    import java.nio.charset.StandardCharsets.UTF_8

    parse(new String(jsonBytes, UTF_8), useBigDecimalForDouble = true).extract[Array[Decimal64]]
  }

  @Benchmark
  def jsoniterScala(): Array[Decimal64] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Decimal64Codecs.JsoniterScalaCodecs.given
    import com.github.plokhotnyuk.jsoniter_scala.core._

    readFromArray[Array[Decimal64]](jsonBytes)
  }

  @Benchmark
  def playJson(): Array[Decimal64] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Decimal64Codecs.PlayJsonFormats.given
    import play.api.libs.json.Json

    Json.parse(jsonBytes).as[Array[Decimal64]]
  }

  @Benchmark
  @Platforms(Array(Platform.JVM, Platform.JS))
  def playJsonJsoniter(): Array[Decimal64] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Decimal64Codecs.PlayJsonFormats.given
    import com.evolutiongaming.jsonitertool.PlayJsonJsoniter._
    import com.github.plokhotnyuk.jsoniter_scala.core._

    readFromArray(jsonBytes).as[Array[Decimal64]]
  }

  @Benchmark
  def smithy4sJson(): Array[Decimal64] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Decimal64Codecs.Smithy4sJCodecs.given
    import com.github.plokhotnyuk.jsoniter_scala.core._

    readFromArray[Array[Decimal64]](jsonBytes)
  }

  @Benchmark
  @Platforms(Array(Platform.JVM))
  def sprayJson(): Array[Decimal64] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Decimal64Codecs.SprayFormats.given
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.SprayFormats._
    import spray.json._

    JsonParser(jsonBytes).convertTo[Array[Decimal64]]
  }

  @Benchmark
  def uPickle(): Array[Decimal64] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Decimal64Codecs.UPickleReaderWriters.given
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.UPickleReaderWriters._

    read[Array[Decimal64]](jsonBytes, trace = false)
  }

  @Benchmark
  @Platforms(Array(Platform.JVM))
  def weePickle(): Array[Decimal64] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Decimal64Codecs.WeePickleFromTos.given
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.WeePickleFromTos._
    import com.rallyhealth.weepickle.v1.WeePickle.ToScala

    FromJson(jsonBytes).transform(ToScala[Array[Decimal64]])
  }

  @Benchmark
  @Platforms(Array(Platform.JVM, Platform.JS))
  def zioBlocks(): Array[Decimal64] = Decimal64Codecs.ZioBlocksCodecs.arrayCodec.decode(jsonBytes) match {
    case Right(x) => x
    case Left(e) => throw e
  }

  @Benchmark
  def zioJson(): Array[Decimal64] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Decimal64Codecs.ZioJsonCodecs.given
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.ZioJsonCodecs._
    import zio.json.DecoderOps
    import java.nio.charset.StandardCharsets.UTF_8

    new String(jsonBytes, UTF_8).fromJson[Array[Decimal64]] match {
      case Right(x) => x
      case Left(e) => sys.error(e)
    }
  }

  @Benchmark
  def zioSchemaJson(): Array[Decimal64] = {
    import java.nio.charset.StandardCharsets.UTF_8

    Decimal64Codecs.ZioSchemaJsonCodecs.arrayCodec.decodeJson(new String(jsonBytes, UTF_8)) match {
      case Right(x) => x
      case Left(e) => sys.error(e)
    }
  }
}
