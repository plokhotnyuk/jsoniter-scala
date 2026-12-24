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
import scala.collection.immutable.IntMap

class IntMapOfBooleansReading extends IntMapOfBooleansBenchmark {
  @Benchmark
  def avSystemGenCodec(): IntMap[Boolean] = {
    import com.avsystem.commons.serialization.json._
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.AVSystemCodecs._
    import java.nio.charset.StandardCharsets.UTF_8

    JsonStringInput.read[IntMap[Boolean]](new String(jsonBytes, UTF_8))
  }

  @Benchmark
  def circe(): IntMap[Boolean] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.CirceEncodersDecoders._
    import io.circe.jawn._

    decodeByteArray[IntMap[Boolean]](jsonBytes) match {
      case Right(x) => x
      case Left(e) => throw e
    }
  }

  @Benchmark
  def circeJsoniter(): IntMap[Boolean] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.CirceJsoniterCodecs._
    import com.github.plokhotnyuk.jsoniter_scala.core._
    import io.circe.Decoder

    Decoder[IntMap[Boolean]].decodeJson(readFromArray(jsonBytes)) match {
      case Right(x) => x
      case Left(e) => throw e
    }
  }

  /* FIXME: DSL-JSON throws java.lang.IllegalArgumentException: requirement failed: Unable to create decoder for scala.collection.immutable.IntMap[Boolean]
    @Benchmark
    def dslJsonScala(): IntMap[Boolean] = {
      import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.DslPlatformJson._

      dslJsonDecode[IntMap[Boolean]](jsonBytes)
    }
  */
  @Benchmark
  def foryJsonScala(): IntMap[Boolean] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Fory

    Fory.foryJson.fromJson(jsonBytes, Fory.intMapOfBooleansType)
  }

  @Benchmark
  def jacksonScala(): IntMap[Boolean] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.JacksonSerDesers._

    jacksonMapper.readValue[IntMap[Boolean]](jsonBytes)
  }

  /* FIXME: json4s.jackson throws org.json4s.MappingException: unknown error
    @Benchmark
    def json4sJackson(): IntMap[Boolean] = {
      import org.json4s._
      import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.Json4sJacksonMappers._
      import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.CommonJson4sFormats._

      mapper.readValue[JValue](jsonBytes, jValueType).extract[IntMap[Boolean]]
    }
  */
  /* FIXME: json4s.jackson throws org.json4s.MappingException: unknown error
    @Benchmark
    def json4sNative(): IntMap[Boolean] = {
      import org.json4s._
      import org.json4s.native.JsonMethods._
      import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.CommonJson4sFormats._
      import java.nio.charset.StandardCharsets.UTF_8

      parse(new String(jsonBytes, UTF_8)).extract[IntMap[Boolean]]
    }
  */
  @Benchmark
  def jsoniterScala(): IntMap[Boolean] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.JsoniterScalaCodecs._
    import com.github.plokhotnyuk.jsoniter_scala.core._

    readFromArray[IntMap[Boolean]](jsonBytes)
  }

  @Benchmark
  def playJson(): IntMap[Boolean] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.PlayJsonFormats._
    import play.api.libs.json.Json

    Json.parse(jsonBytes).as[IntMap[Boolean]]
  }

  @Benchmark
  def playJsonJsoniter(): IntMap[Boolean] = {
    import com.evolutiongaming.jsonitertool.PlayJsonJsoniter._
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.PlayJsonFormats._
    import com.github.plokhotnyuk.jsoniter_scala.core._

    readFromArray(jsonBytes).as[IntMap[Boolean]]
  }

  @Benchmark
  def uPickle(): IntMap[Boolean] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.UPickleReaderWriters._

    read[IntMap[Boolean]](jsonBytes, trace = false)
  }
}