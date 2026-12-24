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

class BigIntReading extends BigIntBenchmark {
  @Benchmark
  def avSystemGenCodec(): BigInt = {
    import com.avsystem.commons.serialization.json._
    import java.nio.charset.StandardCharsets.UTF_8

    JsonStringInput.read[BigInt](new String(jsonBytes, UTF_8))
  }

  /* FIXME: borer parses up to 200 digits only
    @Benchmark
    def borer(): BigInt = {
      import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.BorerJsonEncodersDecoders._
      import io.bullet.borer.Json

      Json.decode(jsonBytes).withConfig(decodingConfig).to[BigInt].value
    }
  */
  @Benchmark
  def circe(): BigInt = {
    import io.circe.jawn._

    decodeByteArray[BigInt](jsonBytes) match {
      case Right(x) => x
      case Left(e) => throw e
    }
  }

  @Benchmark
  def circeJsoniter(): BigInt = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.CirceJsoniterCodecs._
    import com.github.plokhotnyuk.jsoniter_scala.core._

    unlimitedBigIntC3c.decodeJson(readFromArray(jsonBytes)(unlimitedJsonCodec)) match {
      case Right(x) => x
      case Left(e) => throw e
    }
  }

  @Benchmark
  def dslJsonScala(): BigInt = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.DslPlatformJson._

    dslJsonDecode[BigInt](jsonBytes)
  }

  @Benchmark
  def foryJsonScala(): BigInt = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Fory

    Fory.foryJson.fromJson(jsonBytes, classOf[BigInt])
  }

  @Benchmark
  def jacksonScala(): BigInt = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.JacksonSerDesers._

    jacksonMapper.readValue[BigInt](jsonBytes)
  }

  @Benchmark
  def json4sJackson(): BigInt = {
    import org.json4s._
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Json4sJacksonMappers._
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.CommonJson4sFormats._

    bigNumberMapper.readValue[JValue](jsonBytes, jValueType).extract[BigInt]
  }

  /* FIXME: json4s.native throws org.json4s.ParserUtil$ParseException: expected field or array
    @Benchmark
    def json4sNative(): BigInt = {
      import org.json4s._
      import org.json4s.native.JsonMethods._
      import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.CommonJson4sFormats._
      import java.nio.charset.StandardCharsets.UTF_8

      parse(new String(jsonBytes, UTF_8)).extract[BigInt]
    }
  */
  @Benchmark
  def jsoniterScala(): BigInt = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.JsoniterScalaCodecs._
    import com.github.plokhotnyuk.jsoniter_scala.core._

    readFromArray[BigInt](jsonBytes)(bigIntCodec)
  }

  @Benchmark
  def playJson(): BigInt = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.PlatformUtils.parseBigNumbers

    parseBigNumbers(jsonBytes).as[BigInt]
  }

  /* FIXME: smithy4sJson parses up to 308 digits only
    @Benchmark
    def smithy4sJson(): BigInt = {
      import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Smithy4sJCodecs._
      import com.github.plokhotnyuk.jsoniter_scala.core._

      readFromArray[BigInt](jsonBytes)(bigIntJCodec)
    }
  */
  @Benchmark
  def sprayJson(): BigInt = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.SprayFormats._
    import spray.json._

    JsonParser(jsonBytes, jsonParserSettings).convertTo[BigInt]
  }

  @Benchmark
  def uPickle(): BigInt = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.UPickleReaderWriters._

    read[BigInt](jsonBytes, trace = false)
  }

  @Benchmark
  def weePickle(): BigInt = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.WeePickleFromTos._
    import com.rallyhealth.weepickle.v1.WeePickle.ToScala

    FromJson(jsonBytes).transform(ToScala[BigInt])
  }

  @Benchmark
  def zioBlocks(): BigInt = ZioBlocksCodecs.bigIntCodec.decode(jsonBytes) match {
    case Right(x) => x
    case Left(e) => throw e
  }

  @Benchmark
  def zioJson(): BigInt = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.ZioJsonCodecs._
    import zio.json.DecoderOps
    import java.nio.charset.StandardCharsets.UTF_8

    new String(jsonBytes, UTF_8).fromJson[BigInt](bigIntC3c.decoder) match {
      case Right(x) => x
      case Left(e) => sys.error(e)
    }
  }
}