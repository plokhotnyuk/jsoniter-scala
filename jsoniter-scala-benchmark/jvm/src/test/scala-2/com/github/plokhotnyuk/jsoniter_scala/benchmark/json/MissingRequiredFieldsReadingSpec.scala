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

import com.github.plokhotnyuk.jsoniter_scala.benchmark.BenchmarkSpecBase
import java.nio.charset.StandardCharsets.UTF_8

class MissingRequiredFieldsReadingSpec extends BenchmarkSpecBase {
  def benchmark: MissingRequiredFieldsReading = new MissingRequiredFieldsReading {
    setup()
  }

  "MissingRequiredFieldsReading" should {
    "return some parsing error" in {
      val b = benchmark
      b.avSystemGenCodec() shouldBe
        "Cannot read com.github.plokhotnyuk.jsoniter_scala.benchmark.json.MissingRequiredFields, field s is missing in decoded data"
      b.borer() shouldBe
        "Cannot decode `MissingRequiredFields` instance due to missing map keys \"s\" and \"i\" (input position 1)"
      b.circe() shouldBe "DecodingFailure at .s: Missing required field"
      b.circeJsoniter() shouldBe "DecodingFailure at .s: Missing required field"
      b.foryJsonScala() shouldBe "Missing required JSON constructor property s for com.github.plokhotnyuk.jsoniter_scala.benchmark.json.MissingRequiredFields"
      b.dslJsonScala() shouldBe
        "Mandatory properties (s, i) not found at position: 1, following: `{`, before: `}`"
      b.jacksonScala() shouldBe
        """Null value for creator property 's' (index 0); `DeserializationFeature.FAIL_ON_NULL_CREATOR_PROPERTIES` enabled
          | at [Source: (byte[])"{}"; line: 1, column: 2] (through reference chain: com.github.plokhotnyuk.jsoniter_scala.benchmark.json.MissingRequiredFields["s"])""".stripMargin
      b.json4sJackson() shouldBe
        """No usable value for s
          |Did not find value which can be converted into java.lang.String""".stripMargin
      b.json4sNative() shouldBe
        """No usable value for s
          |Did not find value which can be converted into java.lang.String""".stripMargin
      b.jsoniterScala() shouldBe
        """missing required field "s", offset: 0x00000001, buf:
          |+----------+-------------------------------------------------+------------------+
          ||          |  0  1  2  3  4  5  6  7  8  9  a  b  c  d  e  f | 0123456789abcdef |
          |+----------+-------------------------------------------------+------------------+
          || 00000000 | 7b 7d                                           | {}               |
          |+----------+-------------------------------------------------+------------------+""".stripMargin
      b.jsoniterScalaWithoutDump() shouldBe """missing required field "s", offset: 0x00000001"""
      b.jsoniterScalaWithStacktrace() shouldBe
        """missing required field "s", offset: 0x00000001, buf:
          |+----------+-------------------------------------------------+------------------+
          ||          |  0  1  2  3  4  5  6  7  8  9  a  b  c  d  e  f | 0123456789abcdef |
          |+----------+-------------------------------------------------+------------------+
          || 00000000 | 7b 7d                                           | {}               |
          |+----------+-------------------------------------------------+------------------+""".stripMargin
      b.playJson() shouldBe "JsResultException(errors:List((/s,List(JsonValidationError(List(error.path.missing),List())))))"
      b.playJsonJsoniter() shouldBe "JsResultException(errors:List((/s,List(JsonValidationError(List(error.path.missing),List())))))"
      b.smithy4sJson() shouldBe "Missing required field (path: .s)"
      b.sprayJson() shouldBe "Object is missing required member 's'"
      b.uPickle() shouldBe "missing keys in dictionary: s, i at index 1"
      b.weePickle() shouldBe "Parser or Visitor failure jsonPointer= index=2 line=1 col=3 token=END_OBJECT"
      b.zioBlocks() shouldBe "missing required field \"s\" at: ."
      b.zioJson() shouldBe ".s(missing)"
      b.zioSchemaJson() shouldBe ".s(missing)"
    }
    "return toString value for valid input" in {
      val b = benchmark
      b.jsonBytes = """{"s":"VVV","i":1}""".getBytes(UTF_8)
      b.avSystemGenCodec() shouldBe "MissingRequiredFields(VVV,1)"
      b.borer() shouldBe "MissingRequiredFields(VVV,1)"
      b.circe() shouldBe "MissingRequiredFields(VVV,1)"
      b.circeJsoniter() shouldBe "MissingRequiredFields(VVV,1)"
      b.dslJsonScala() shouldBe "MissingRequiredFields(VVV,1)"
      b.foryJsonScala() shouldBe "MissingRequiredFields(VVV,1)"
      b.jacksonScala() shouldBe "MissingRequiredFields(VVV,1)"
      b.json4sJackson() shouldBe "MissingRequiredFields(VVV,1)"
      b.json4sNative() shouldBe "MissingRequiredFields(VVV,1)"
      b.jsoniterScala() shouldBe "MissingRequiredFields(VVV,1)"
      b.jsoniterScalaWithoutDump() shouldBe "MissingRequiredFields(VVV,1)"
      b.jsoniterScalaWithStacktrace() shouldBe "MissingRequiredFields(VVV,1)"
      b.playJson() shouldBe "MissingRequiredFields(VVV,1)"
      b.playJsonJsoniter() shouldBe "MissingRequiredFields(VVV,1)"
      b.smithy4sJson() shouldBe "MissingRequiredFields(VVV,1)"
      b.sprayJson() shouldBe "MissingRequiredFields(VVV,1)"
      b.uPickle() shouldBe "MissingRequiredFields(VVV,1)"
      b.weePickle() shouldBe "MissingRequiredFields(VVV,1)"
      b.zioBlocks() shouldBe "MissingRequiredFields(VVV,1)"
      b.zioJson() shouldBe "MissingRequiredFields(VVV,1)"
      b.zioSchemaJson() shouldBe "MissingRequiredFields(VVV,1)"
    }
  }
}