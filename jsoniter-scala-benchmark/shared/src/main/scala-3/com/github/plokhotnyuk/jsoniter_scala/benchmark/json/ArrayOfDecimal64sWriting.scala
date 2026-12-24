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

import microbench.{Platform, Platforms}
import org.openjdk.jmh.annotations.Benchmark

class ArrayOfDecimal64sWriting extends ArrayOfDecimal64sBenchmark {
  @Benchmark
  def borer(): Array[Byte] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Decimal64Codecs.BorerCodecs.given
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.BorerJsonEncodersDecoders._
    import io.bullet.borer.Json

    Json.encode(obj).toByteArray
  }

  @Benchmark
  def circe(): Array[Byte] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Decimal64Codecs.CirceCodecs.given
    import java.nio.charset.StandardCharsets.UTF_8
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.CirceEncodersDecoders._
    import io.circe.syntax._

    printer.print(obj.asJson).getBytes(UTF_8)
  }

  @Benchmark
  def circeJsoniter(): Array[Byte] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Decimal64Codecs.CirceJsoniterCodecs.given
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.CirceJsoniterCodecs._
    import com.github.plokhotnyuk.jsoniter_scala.circe.CirceCodecs._
    import com.github.plokhotnyuk.jsoniter_scala.core._
    import io.circe.syntax._

    writeToArray(obj.asJson)
  }

  @Benchmark
  @Platforms(Array(Platform.JVM))
  def foryJsonScala(): Array[Byte] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Decimal64Codecs.ForyCodecs._

    foryJson.toJsonBytes(new Decimal64s(obj))
  }

  @Benchmark
  @Platforms(Array(Platform.JVM))
  def jacksonScala(): Array[Byte] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Decimal64Codecs.JacksonSerDesers._

    jacksonMapper.writeValueAsBytes(obj)
  }

  @Benchmark
  @Platforms(Array(Platform.JVM))
  def json4sJackson(): Array[Byte] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Decimal64Codecs.Json4sFormats.given
    import org.json4s._
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Json4sJacksonMappers._

    bigNumberMapper.writeValueAsBytes(Extraction.decompose(obj))
  }

  @Benchmark
  @Platforms(Array(Platform.JVM))
  def json4sNative(): Array[Byte] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Decimal64Codecs.Json4sFormats.given
    import org.json4s.native.Serialization._
    import java.nio.charset.StandardCharsets.UTF_8

    write(obj).getBytes(UTF_8)
  }

  @Benchmark
  def jsoniterScala(): Array[Byte] = {
    import com.github.plokhotnyuk.jsoniter_scala.core._
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Decimal64Codecs.JsoniterScalaCodecs.given

    writeToArray(obj)
  }

  @Benchmark
  def jsoniterScalaPrealloc(): Int = {
    import com.github.plokhotnyuk.jsoniter_scala.core._
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Decimal64Codecs.JsoniterScalaCodecs.given

    writeToSubArray(obj, preallocatedBuf, 64, preallocatedBuf.length)
  }

  /* FIXME: Play-JSON serializes numbers less than 1e20 in the plain notation with redundant trailing zeros
    @Benchmark
    def playJson(): Array[Byte] = {
        import play.api.libs.json.Json

      Json.toBytes(Json.toJson(obj))
    }
  */
  @Benchmark
  @Platforms(Array(Platform.JVM, Platform.JS))
  def playJsonJsoniter(): Array[Byte] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Decimal64Codecs.PlayJsonFormats.given
    import com.evolutiongaming.jsonitertool.PlayJsonJsoniter._
    import play.api.libs.json.Json
    import com.github.plokhotnyuk.jsoniter_scala.core._

    writeToArray(Json.toJson(obj))
  }

  @Benchmark
  def smithy4sJson(): Array[Byte] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Decimal64Codecs.Smithy4sJCodecs.given
    import com.github.plokhotnyuk.jsoniter_scala.core._

    writeToArray(obj)
  }

  @Benchmark
  @Platforms(Array(Platform.JVM))
  def sprayJson(): Array[Byte] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Decimal64Codecs.SprayFormats.given
    import spray.json._
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.SprayFormats._
    import java.nio.charset.StandardCharsets.UTF_8

    obj.toJson.compactPrint.getBytes(UTF_8)
  }

  @Benchmark
  def uPickle(): Array[Byte] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Decimal64Codecs.UPickleReaderWriters.given
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.UPickleReaderWriters._

    writeToByteArray(obj)
  }

  @Benchmark
  @Platforms(Array(Platform.JVM))
  def weePickle(): Array[Byte] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Decimal64Codecs.WeePickleFromTos.given
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.WeePickleFromTos._
    import com.rallyhealth.weepickle.v1.WeePickle.FromScala

    FromScala(obj).transform(ToJson.bytes)
  }

  @Benchmark
  @Platforms(Array(Platform.JVM, Platform.JS))
  def zioBlocks(): Array[Byte] = Decimal64Codecs.ZioBlocksCodecs.arrayCodec.encode(obj)

  @Benchmark
  def zioJson(): Array[Byte] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Decimal64Codecs.ZioJsonCodecs.given
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.ZioJsonCodecs._
    import zio.json.EncoderOps
    import java.nio.charset.StandardCharsets.UTF_8

    obj.toJson.getBytes(UTF_8)
  }

  @Benchmark
  def zioSchemaJson(): Array[Byte] = {
    import java.nio.charset.StandardCharsets.UTF_8

    Decimal64Codecs.ZioSchemaJsonCodecs.arrayCodec.encodeJson(obj, None).toString.getBytes(UTF_8)
  }
}
