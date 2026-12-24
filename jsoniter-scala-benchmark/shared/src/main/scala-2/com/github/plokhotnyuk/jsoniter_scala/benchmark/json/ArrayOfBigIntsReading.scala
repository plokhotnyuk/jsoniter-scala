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

class ArrayOfBigIntsReading extends ArrayOfBigIntsBenchmark {
  @Benchmark
  def avSystemGenCodec(): Array[BigInt] = {
    import com.avsystem.commons.serialization.json._
    import java.nio.charset.StandardCharsets.UTF_8

    JsonStringInput.read[Array[BigInt]](new String(jsonBytes, UTF_8))
  }

  @Benchmark
  def borer(): Array[BigInt] = {
    import io.bullet.borer.Json
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.BorerJsonEncodersDecoders._

    Json.decode(jsonBytes).withConfig(decodingConfig).to[Array[BigInt]].value
  }

  @Benchmark
  def circe(): Array[BigInt] = {
    import io.circe.jawn._

    decodeByteArray[Array[BigInt]](jsonBytes) match {
      case Right(x) => x
      case Left(e) => throw e
    }
  }

  @Benchmark
  def circeJsoniter(): Array[BigInt] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.CirceJsoniterCodecs._
    import com.github.plokhotnyuk.jsoniter_scala.circe.CirceCodecs._
    import com.github.plokhotnyuk.jsoniter_scala.core._
    import io.circe.Decoder

    Decoder[Array[BigInt]].decodeJson(readFromArray(jsonBytes)) match {
      case Right(x) => x
      case Left(e) => throw e
    }
  }

  @Benchmark
  def dslJsonScala(): Array[BigInt] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.DslPlatformJson._

    dslJsonDecode[Array[BigInt]](jsonBytes)
  }

  @Benchmark
  def foryJsonScala(): Array[BigInt] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Fory

    Fory.foryJson.fromJson(jsonBytes, classOf[Array[BigInt]])
  }

  @Benchmark
  def jacksonScala(): Array[BigInt] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.JacksonSerDesers._

    jacksonMapper.readValue[Array[BigInt]](jsonBytes)
  }

  @Benchmark
  def json4sJackson(): Array[BigInt] = {
    import org.json4s._
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Json4sJacksonMappers._
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.CommonJson4sFormats._

    bigNumberMapper.readValue[JValue](jsonBytes, jValueType).extract[Array[BigInt]]
  }

  @Benchmark
  def json4sNative(): Array[BigInt] = {
    import org.json4s._
    import org.json4s.native.JsonMethods._
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.CommonJson4sFormats._
    import java.nio.charset.StandardCharsets.UTF_8

    parse(new String(jsonBytes, UTF_8)).extract[Array[BigInt]]
  }

  @Benchmark
  def jsoniterScala(): Array[BigInt] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.JsoniterScalaCodecs._
    import com.github.plokhotnyuk.jsoniter_scala.core._

    readFromArray[Array[BigInt]](jsonBytes)
  }

  @Benchmark
  def playJson(): Array[BigInt] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.PlatformUtils.parseBigNumbers
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.PlayJsonFormats._

    parseBigNumbers(jsonBytes).as[Array[BigInt]]
  }

  /* FIXME: Play-JSON looses significant digits in BigInt values
    @Benchmark
    def playJsonJsoniter(): Array[BigInt] = {
      import com.evolutiongaming.jsonitertool.PlayJsonJsoniter._
      import com.github.plokhotnyuk.jsoniter_scala.core._

      readFromArray(jsonBytes).as[Array[BigInt]]
    }
  */
  @Benchmark
  def smithy4sJson(): Array[BigInt] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Smithy4sJCodecs._
    import com.github.plokhotnyuk.jsoniter_scala.core._

    readFromArray[Array[BigInt]](jsonBytes)
  }

  @Benchmark
  def sprayJson(): Array[BigInt] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.SprayFormats._
    import spray.json._

    JsonParser(jsonBytes).convertTo[Array[BigInt]]
  }

  @Benchmark
  def uPickle(): Array[BigInt] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.UPickleReaderWriters._

    read[Array[BigInt]](jsonBytes, trace = false)
  }

  @Benchmark
  def weePickle(): Array[BigInt] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.WeePickleFromTos._
    import com.rallyhealth.weepickle.v1.WeePickle.ToScala

    FromJson(jsonBytes).transform(ToScala[Array[BigInt]])
  }

  @Benchmark
  def zioBlocks(): Array[BigInt] = ZioBlocksCodecs.arrayOfBigIntsCodec.decode(jsonBytes) match {
    case Right(x) => x
    case Left(e) => throw e
  }

  @Benchmark
  def zioJson(): Array[BigInt] = {
    import zio.json.DecoderOps
    import java.nio.charset.StandardCharsets.UTF_8

    new String(jsonBytes, UTF_8).fromJson[Array[BigInt]] match {
      case Right(x) => x
      case Left(e) => sys.error(e)
    }
  }
}