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

class ArrayOfDecimal64sWritingSpec extends BenchmarkSpecBase {
  def benchmark: ArrayOfDecimal64sWriting = new ArrayOfDecimal64sWriting {
    setup()
  }

  "ArrayOfDecimal64sWriting" should {
    "write properly" in {
      val b = benchmark
      check(toString(b.avSystemGenCodec()), b.jsonString)
      check(toString(b.borer()), b.jsonString)
      check(toString(b.circe()), b.jsonString)
      check(toString(b.circeJsoniter()), b.jsonString)
      check(toString(b.dslJsonScala()), b.jsonString)
      check(toString(b.foryJsonScala()), b.jsonString)
      check(toString(b.jacksonScala()), b.jsonString)
      check(toString(b.json4sJackson()), b.jsonString)
      check(toString(b.json4sNative()), b.jsonString)
      check(toString(b.jsoniterScala()), b.jsonString)
      check(toString(b.preallocatedBuf, 64, b.jsoniterScalaPrealloc()), b.jsonString)
      // FIXME: Play-JSON serializes numbers less than 1e20 in the plain notation with redundant trailing zeros
      // check(toString(b.playJson()), b.jsonString)
      check(toString(b.playJsonJsoniter()), b.jsonString)
      check(toString(b.smithy4sJson()), b.jsonString)
      check(toString(b.sprayJson()), b.jsonString)
      check(toString(b.uPickle()), b.jsonString)
      check(toString(b.weePickle()), b.jsonString)
      check(toString(b.zioBlocks()), b.jsonString)
      check(toString(b.zioJson()), b.jsonString)
      check(toString(b.zioSchemaJson()), b.jsonString)
    }
  }

  private[this] def check(actual: String, expected: String): Unit = normalizeExponents(actual) shouldBe expected

  private[this] def normalizeExponents(json: String): String = // `1e16` and `1E16` to `1E+16`, but keeping trailing zeros
    json.substring(1, json.length - 1).split(',').map(x => new java.math.BigDecimal(x)).mkString("[", ",", "]")
}
