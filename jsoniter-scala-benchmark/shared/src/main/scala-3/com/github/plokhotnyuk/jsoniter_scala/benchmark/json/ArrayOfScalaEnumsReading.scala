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

class ArrayOfScalaEnumsReading extends ArrayOfScalaEnumsBenchmark {
  @Benchmark
  def circe(): Array[SuitScalaEnum] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.ScalaEnumCodecs.Circe._
    import io.circe.jawn._

    decodeByteArray[Array[SuitScalaEnum]](jsonBytes) match {
      case Right(x) => x
      case Left(e) => throw e
    }
  }

  @Benchmark
  def circeJsoniter(): Array[SuitScalaEnum] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.ScalaEnumCodecs.Circe._
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.CirceJsoniterCodecs.jsonCodec
    import com.github.plokhotnyuk.jsoniter_scala.core._
    import io.circe.Decoder

    Decoder[Array[SuitScalaEnum]].decodeJson(readFromArray(jsonBytes)) match {
      case Right(x) => x
      case Left(e) => throw e
    }
  }

  @Benchmark
  @Platforms(Array(Platform.JVM))
  def foryJsonScala(): Array[SuitScalaEnum] = ScalaEnumCodecs.Fory.foryJson.fromJson(jsonBytes, ScalaEnumCodecs.Fory.arrayOfSuitsType)

  @Benchmark
  def jsoniterScala(): Array[SuitScalaEnum] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.ScalaEnumCodecs.JsoniterScala._
    import com.github.plokhotnyuk.jsoniter_scala.core._

    readFromArray[Array[SuitScalaEnum]](jsonBytes)
  }

  @Benchmark
  def uPickle(): Array[SuitScalaEnum] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.ScalaEnumCodecs.UPickle._
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.UPickleReaderWriters._

    read[Array[SuitScalaEnum]](jsonBytes, trace = false)
  }

  @Benchmark
  @Platforms(Array(Platform.JVM, Platform.JS))
  def zioBlocks(): Array[SuitScalaEnum] = ScalaEnumCodecs.ZioBlocks.suitArrayCodec.decode(jsonBytes) match {
    case Right(x) => x
    case Left(e) => throw e
  }

  @Benchmark
  def zioJson(): Array[SuitScalaEnum] = {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.ScalaEnumCodecs.ZioJson._
    import zio.json.DecoderOps
    import java.nio.charset.StandardCharsets.UTF_8

    new String(jsonBytes, UTF_8).fromJson[Array[SuitScalaEnum]] match {
      case Right(x) => x
      case Left(e) => sys.error(e)
    }
  }

  @Benchmark
  def zioSchemaJson(): Array[SuitScalaEnum] = {
    import java.nio.charset.StandardCharsets.UTF_8

    ScalaEnumCodecs.ZioSchemaJson.suitArrayCodec.decodeJson(new String(jsonBytes, UTF_8)) match {
      case Right(x) => x
      case Left(e) => sys.error(e)
    }
  }
}
