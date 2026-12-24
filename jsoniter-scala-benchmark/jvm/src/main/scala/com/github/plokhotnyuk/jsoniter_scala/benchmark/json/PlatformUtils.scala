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

import com.fasterxml.jackson.core.{JsonFactoryBuilder, StreamReadConstraints}
import com.fasterxml.jackson.core.util.{DefaultIndenter, DefaultPrettyPrinter}
import com.fasterxml.jackson.databind.{ObjectMapper, SerializationFeature}
import java.math.MathContext
import java.time.Instant
import play.api.libs.json._
import play.api.libs.json.jackson.PlayJsonMapperModule
import smithy4s.time.Timestamp

object PlatformUtils {
  def toTimestamp(x: Instant): Timestamp = Timestamp.fromInstant(x)

  def toInstant(x: Timestamp): Instant = x.toInstant

  private[this] val prettyPrintMapper = new ObjectMapper {
    registerModule(new PlayJsonMapperModule(JsonParserSettings.settings))
    configure(SerializationFeature.INDENT_OUTPUT, true)
    setDefaultPrettyPrinter {
      val indenter = new DefaultIndenter("  ", "\n")
      new DefaultPrettyPrinter().withObjectIndenter(indenter).withArrayIndenter(indenter)
    }
  }

  def prettyPrintBytes(jsValue: JsValue): Array[Byte] = prettyPrintMapper.writeValueAsBytes(jsValue)

  private[this] val bigNumberMapper =
    new ObjectMapper(new JsonFactoryBuilder().streamReadConstraints(StreamReadConstraints.builder()
      .maxNumberLength(Int.MaxValue).build()).build()) {
      registerModule(new PlayJsonMapperModule(JsonConfig(
        BigDecimalParseConfig(MathContext.UNLIMITED, Int.MaxValue, Int.MaxValue),
        BigDecimalSerializerConfig(maxPlain = BigDecimal(BigInt(1), -Int.MaxValue)))))
    }

  def parseBigNumbers(bytes: Array[Byte]): JsValue = bigNumberMapper.readValue(bytes, classOf[JsValue])

  def bigNumbersToBytes(jsValue: JsValue): Array[Byte] = bigNumberMapper.writeValueAsBytes(jsValue)
}
