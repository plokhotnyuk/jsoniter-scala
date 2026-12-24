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

package com.github.plokhotnyuk.jsoniter_scala.benchmark

import com.github.plokhotnyuk.jsoniter_scala.benchmark.json._
import org.scalajs.dom._
import japgolly.scalajs.benchmark.{Benchmark => B, Suite => S}
import japgolly.scalajs.benchmark.engine.{EngineOptions => EO}
import japgolly.scalajs.benchmark.gui.SuiteResultsFormat._
import japgolly.scalajs.benchmark.gui.{Disabled => Off, Enabled => On, BenchmarkGUI => BG, BmResultFormat => BRF, GuiOptions => GO, GuiSuite => GS}
import scala.concurrent.duration._

object Main {
  private val packageName = "com.github.plokhotnyuk.jsoniter_scala.benchmark"

  def main(args: Array[String]): Unit = BG.renderMenu(document.getElementById("body"), engineOptions = EO.default.copy(
    warmupIterations = 7, iterations = 5, iterationTime = 1.seconds,
  ), guiOptions = GO.default.copy(
    batchModeFormats = Map(JmhJson -> On, JmhText -> Off, CSV(8) -> Off),
    bmResultFormats = ctx => Vector(BRF.OpsPerSec, BRF.chooseTimePerOp(ctx))
  ))({
    val benchmark = new ArrayOfBigDecimalsReading { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfBigDecimalsReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      // FIXME: play-json parses 42667970104045.735577865 as 42667970104045.734
      // B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson())
    ))
  }, {
    val benchmark = new ArrayOfBigDecimalsWriting { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfBigDecimalsWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson())
    ))
  }, {
    val benchmark = new ArrayOfBigIntsReading { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfBigIntsReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson())
    ))
  }, {
    val benchmark = new ArrayOfBigIntsWriting { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfBigIntsWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson())
    ))
  }, {
    val benchmark = new ArrayOfBooleansReading { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfBooleansReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfBooleansWriting { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfBooleansWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfBytesReading { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfBytesReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfBytesWriting { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfBytesWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfCharsReading { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfCharsReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfCharsWriting { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfCharsWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfDoublesReading { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfDoublesReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfDoublesWriting { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfDoublesWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfDurationsReading { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfDurationsReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfDurationsWriting { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfDurationsWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfEnumADTsReading { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfEnumADTsReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfEnumADTsWriting { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfEnumADTsWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfEnumsReading { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfEnumsReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("uPickle")(benchmark.uPickle()),
      B("zioJson")(benchmark.zioJson())
    ))
  }, {
    val benchmark = new ArrayOfEnumsWriting { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfEnumsWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("uPickle")(benchmark.uPickle()),
      B("zioJson")(benchmark.zioJson())
    ))
  }, {
    val benchmark = new ArrayOfFloatsReading { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfFloatsReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      // FIXME: play-json parses 1.1999999284744263 as 1.2000000476837158
      // B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfFloatsWriting { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfFloatsWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfInstantsReading { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfInstantsReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfInstantsWriting { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfInstantsWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfIntsReading { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfIntsReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfIntsWriting { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfIntsWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfJavaEnumsReading { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfJavaEnumsReading")(
      // FIXME: Cannot link with Scala.js
      // B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("uPickle")(benchmark.uPickle())
    ))
  }, {
    val benchmark = new ArrayOfJavaEnumsWriting { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfJavaEnumsWriting")(
      // FIXME: Cannot link with Scala.js
      // B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("uPickle")(benchmark.uPickle())
    ))
  }, {
    val benchmark = new ArrayOfLocalDatesReading { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfLocalDatesReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfLocalDatesWriting { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfLocalDatesWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfLocalDateTimesReading { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfLocalDateTimesReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("uPickle")(benchmark.uPickle()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfLocalDateTimesWriting { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfLocalDateTimesWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfLocalTimesReading { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfLocalTimesReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfLocalTimesWriting { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfLocalTimesWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfLongsReading { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfLongsReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      // FIXME: play-json parses 697125858266480539 as 697125858266480500
      // B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfLongsWriting { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfLongsWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfMonthDaysReading { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfMonthDaysReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfMonthDaysWriting { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfMonthDaysWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfOffsetDateTimesReading { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfOffsetDateTimesReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfOffsetDateTimesWriting { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfOffsetDateTimesWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfOffsetTimesReading { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfOffsetTimesReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfOffsetTimesWriting { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfOffsetTimesWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfPeriodsReading { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfPeriodsReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfPeriodsWriting { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfPeriodsWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfShortsReading { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfShortsReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfShortsWriting { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfShortsWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfUUIDsReading { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfUUIDsReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfUUIDsWriting { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfUUIDsWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfYearMonthsReading { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfYearMonthsReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfYearMonthsWriting { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfYearMonthsWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfYearsReading { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfYearsReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfYearsWriting { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfYearsWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfZonedDateTimesReading { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfZonedDateTimesReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfZonedDateTimesWriting { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfZonedDateTimesWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfZoneIdsReading { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfZoneIdsReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfZoneIdsWriting { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfZoneIdsWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfZoneOffsetsReading { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfZoneOffsetsReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArrayOfZoneOffsetsWriting { size = 512; setup() }
    GS(S(s"$packageName.json.ArrayOfZoneOffsetsWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArraySeqOfBooleansReading { size = 512; setup() }
    GS(S(s"$packageName.json.ArraySeqOfBooleansReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ArraySeqOfBooleansWriting { size = 512; setup() }
    GS(S(s"$packageName.json.ArraySeqOfBooleansWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new Base16Reading { size = 512; setup() }
    GS(S(s"$packageName.json.Base16Reading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("jsoniterScala")(benchmark.jsoniterScala())
    ))
  }, {
    val benchmark = new Base16Writing { size = 512; setup() }
    GS(S(s"$packageName.json.Base16Writing")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc())
    ))
  }, {
    val benchmark = new Base64Reading { size = 512; setup() }
    GS(S(s"$packageName.json.Base64Reading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioJson")(benchmark.zioJson())
    ))
  }, {
    val benchmark = new Base64Writing { size = 512; setup() }
    GS(S(s"$packageName.json.Base64Writing")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioJson")(benchmark.zioJson())
    ))
  }, {
    val benchmark = new BigDecimalReading { size = 512; setup() }
    GS(S(s"$packageName.json.BigDecimalReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      // FIXME: borer parses up to 200 digits only
      // B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson())
    ))
  }, {
    val benchmark = new BigDecimalWriting { size = 512; setup() }
    GS(S(s"$packageName.json.BigDecimalWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson())
    ))
  }, {
    val benchmark = new BigIntReading { size = 512; setup() }
    GS(S(s"$packageName.json.BigIntReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      // FIXME: borer parses up to 200 digits only
      // B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      // FIXME: smithy4sJson parses up to 308 digits only
      // B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson())
    ))
  }, {
    val benchmark = new BigIntWriting { size = 512; setup() }
    GS(S(s"$packageName.json.BigIntWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson())
    ))
  }, {
    val benchmark = new BitSetReading { size = 512; setup() }
    GS(S(s"$packageName.json.BitSetReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter())
    ))
  }, {
    val benchmark = new BitSetWriting { size = 512; setup() }
    GS(S(s"$packageName.json.BitSetWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter())
    ))
  }, {
    val benchmark = new ExtractFieldsReading { size = 512; setup() }
    GS(S(s"$packageName.json.ExtractFieldsReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new GeoJSONReading { setup() }
    GS(S(s"$packageName.json.GeoJSONReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new GeoJSONWriting { setup() }
    GS(S(s"$packageName.json.GeoJSONWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new GitHubActionsAPIReading { setup() }
    GS(S(s"$packageName.json.GitHubActionsAPIReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new GitHubActionsAPIWriting { setup() }
    GS(S(s"$packageName.json.GitHubActionsAPIWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new GoogleMapsAPIPrettyPrinting { setup() }
    GS(S(s"$packageName.json.GoogleMapsAPIPrettyPrinting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      // FIXME: play-json pretty prints array values in one line
      // B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new GoogleMapsAPIReading { setup() }
    GS(S(s"$packageName.json.GoogleMapsAPIReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new GoogleMapsAPIWriting { setup() }
    GS(S(s"$packageName.json.GoogleMapsAPIWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new IntMapOfBooleansReading { size = 512; setup() }
    GS(S(s"$packageName.json.IntMapOfBooleansReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("uPickle")(benchmark.uPickle())
    ))
  }, {
    val benchmark = new IntMapOfBooleansWriting { size = 512; setup() }
    GS(S(s"$packageName.json.IntMapOfBooleansWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("uPickle")(benchmark.uPickle())
    ))
  }, {
    val benchmark = new ListOfBooleansReading { size = 512; setup() }
    GS(S(s"$packageName.json.ListOfBooleansReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new ListOfBooleansWriting { size = 512; setup() }
    GS(S(s"$packageName.json.ListOfBooleansWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new LongMapOfBooleansReading { size = 512; setup() }
    GS(S(s"$packageName.json.LongMapOfBooleansReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("uPickle")(benchmark.uPickle())
    ))
  }, {
    val benchmark = new LongMapOfBooleansWriting { size = 512; setup() }
    GS(S(s"$packageName.json.LongMapOfBooleansWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("uPickle")(benchmark.uPickle())
    ))
  }, {
    val benchmark = new MapOfIntsToBooleansReading { size = 512; setup() }
    GS(S(s"$packageName.json.MapOfIntsToBooleansReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new MapOfIntsToBooleansWriting { size = 512; setup() }
    GS(S(s"$packageName.json.MapOfIntsToBooleansWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new MissingRequiredFieldsReading { setup() }
    GS(S(s"$packageName.json.MissingRequiredFieldsReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaWithoutDump")(benchmark.jsoniterScalaWithoutDump()),
      B("jsoniterScalaWithStacktrace")(benchmark.jsoniterScalaWithStacktrace()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new MutableBitSetReading { size = 512; setup() }
    GS(S(s"$packageName.json.MutableBitSetReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter())
    ))
  }, {
    val benchmark = new MutableBitSetWriting { size = 512; setup() }
    GS(S(s"$packageName.json.MutableBitSetWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter())
    ))
  }, {
    val benchmark = new MutableLongMapOfBooleansReading { size = 512; setup() }
    GS(S(s"$packageName.json.MutableLongMapOfBooleansReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("uPickle")(benchmark.uPickle())
    ))
  }, {
    val benchmark = new MutableLongMapOfBooleansWriting { size = 512; setup() }
    GS(S(s"$packageName.json.MutableLongMapOfBooleansWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("uPickle")(benchmark.uPickle())
    ))
  }, {
    val benchmark = new MutableMapOfIntsToBooleansReading { size = 512; setup() }
    GS(S(s"$packageName.json.MutableMapOfIntsToBooleansReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("uPickle")(benchmark.uPickle())
    ))
  }, {
    val benchmark = new MutableMapOfIntsToBooleansWriting { size = 512; setup() }
    GS(S(s"$packageName.json.MutableMapOfIntsToBooleansWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("uPickle")(benchmark.uPickle()),
      B("zioJson")(benchmark.zioJson())
    ))
  }, {
    val benchmark = new MutableSetOfIntsReading { size = 512; setup() }
    GS(S(s"$packageName.json.MutableSetOfIntsReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("uPickle")(benchmark.uPickle())
    ))
  }, {
    val benchmark = new MutableSetOfIntsWriting { size = 512; setup() }
    GS(S(s"$packageName.json.MutableSetOfIntsWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("uPickle")(benchmark.uPickle()),
      B("zioJson")(benchmark.zioJson())
    ))
  }, {
    val benchmark = new NestedStructsReading { size = 512; setup() }
    GS(S(s"$packageName.json.NestedStructsReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new NestedStructsWriting { size = 512; setup() }
    GS(S(s"$packageName.json.NestedStructsWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new OpenRTBReading { setup() }
    GS(S(s"$packageName.json.OpenRTBReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new OpenRTBWriting { setup() }
    GS(S(s"$packageName.json.OpenRTBWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks())
      // FIXME: zio-json serializes default values
      // B("zioJson")(benchmark.zioJson()),
      // FIXME: zio-schema-json serializes default values
      // B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new SetOfIntsReading { size = 512; setup() }
    GS(S(s"$packageName.json.SetOfIntsReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new SetOfIntsWriting { size = 512; setup() }
    GS(S(s"$packageName.json.SetOfIntsWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new StringOfAsciiCharsReading { size = 512; setup() }
    GS(S(s"$packageName.json.StringOfAsciiCharsReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new StringOfAsciiCharsWriting { size = 512; setup() }
    GS(S(s"$packageName.json.StringOfAsciiCharsWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new StringOfEscapedCharsReading { size = 512; setup() }
    GS(S(s"$packageName.json.StringOfEscapedCharsReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new StringOfEscapedCharsWriting { size = 512; setup() }
    GS(S(s"$packageName.json.StringOfEscapedCharsWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks())
    ))
  }, {
    val benchmark = new StringOfNonAsciiCharsReading { size = 512; setup() }
    GS(S(s"$packageName.json.StringOfNonAsciiCharsReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new StringOfNonAsciiCharsWriting { size = 512; setup() }
    GS(S(s"$packageName.json.StringOfNonAsciiCharsWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new TwitterAPIReading { setup() }
    GS(S(s"$packageName.json.TwitterAPIReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      // FIXME: play-json parses 850007368138018817 as 850007368138018800
      // B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new TwitterAPIWriting { setup() }
    GS(S(s"$packageName.json.TwitterAPIWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new VectorOfBooleansReading { size = 512; setup() }
    GS(S(s"$packageName.json.VectorOfBooleansReading")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  }, {
    val benchmark = new VectorOfBooleansWriting { size = 512; setup() }
    GS(S(s"$packageName.json.VectorOfBooleansWriting")(
      B("avSystemGenCodec")(benchmark.avSystemGenCodec()),
      B("borer")(benchmark.borer()),
      B("circe")(benchmark.circe()),
      B("circeJsoniter")(benchmark.circeJsoniter()),
      B("jsoniterScala")(benchmark.jsoniterScala()),
      B("jsoniterScalaPrealloc")(benchmark.jsoniterScalaPrealloc()),
      B("playJson")(benchmark.playJson()),
      B("playJsonJsoniter")(benchmark.playJsonJsoniter()),
      B("smithy4sJson")(benchmark.smithy4sJson()),
      B("uPickle")(benchmark.uPickle()),
      B("zioBlocks")(benchmark.zioBlocks()),
      B("zioJson")(benchmark.zioJson()),
      B("zioSchemaJson")(benchmark.zioSchemaJson())
    ))
  })
}