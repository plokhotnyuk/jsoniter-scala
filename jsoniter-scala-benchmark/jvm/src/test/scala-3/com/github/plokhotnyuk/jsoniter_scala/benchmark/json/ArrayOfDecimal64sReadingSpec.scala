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
import com.github.plokhotnyuk.jsoniter_scala.decimal64.Decimal64
import java.nio.charset.StandardCharsets.UTF_8

class ArrayOfDecimal64sReadingSpec extends BenchmarkSpecBase {
  def benchmark: ArrayOfDecimal64sReading = new ArrayOfDecimal64sReading {
    setup()
  }

  "ArrayOfDecimal64sReading" should {
    "read properly" in {
      val b = benchmark
      val expected = bits(b.obj)
      bits(b.borer()) shouldBe expected
      bits(b.circe()) shouldBe expected
      bits(b.circeJsoniter()) shouldBe expected
      bits(b.foryJsonScala()) shouldBe expected
      bits(b.jacksonScala()) shouldBe expected
      bits(b.json4sJackson()) shouldBe expected
      bits(b.json4sNative()) shouldBe expected
      bits(b.jsoniterScala()) shouldBe expected
      bits(b.playJson()) shouldBe expected
      bits(b.playJsonJsoniter()) shouldBe expected
      bits(b.smithy4sJson()) shouldBe expected
      bits(b.sprayJson()) shouldBe expected
      bits(b.uPickle()) shouldBe expected
      bits(b.weePickle()) shouldBe expected
      bits(b.zioBlocks()) shouldBe expected
      bits(b.zioJson()) shouldBe expected
      bits(b.zioSchemaJson()) shouldBe expected
      Seq("1.0000000000000005", "1000000000000000500000000000000000000").foreach { tie => // `playJson` rounds to 34 digits before
        b.jsonBytes = s"[${tie}000000000000000000000001]".getBytes(UTF_8)
        val rounded = bits(b.jsoniterScala())
        rounded(0) & 1L shouldBe 1L // up instead of half to even
        bits(b.borer()) shouldBe rounded
        bits(b.circe()) shouldBe rounded
        bits(b.circeJsoniter()) shouldBe rounded
        bits(b.foryJsonScala()) shouldBe rounded
        bits(b.jacksonScala()) shouldBe rounded
        bits(b.json4sJackson()) shouldBe rounded
        bits(b.json4sNative()) shouldBe rounded
        bits(b.smithy4sJson()) shouldBe rounded
        bits(b.sprayJson()) shouldBe rounded
        bits(b.uPickle()) shouldBe rounded
        bits(b.weePickle()) shouldBe rounded
        bits(b.zioBlocks()) shouldBe rounded
        bits(b.zioJson()) shouldBe rounded
        bits(b.zioSchemaJson()) shouldBe rounded
      }
    }
    "fail on invalid input" in {
      val b = benchmark
      b.jsonBytes = "[true]".getBytes(UTF_8)
      intercept[Throwable](b.borer())
      intercept[Throwable](b.circe())
      intercept[Throwable](b.circeJsoniter())
      intercept[Throwable](b.foryJsonScala())
      intercept[Throwable](b.jacksonScala())
      intercept[Throwable](b.json4sJackson())
      intercept[Throwable](b.json4sNative())
      intercept[Throwable](b.jsoniterScala())
      intercept[Throwable](b.playJson())
      intercept[Throwable](b.playJsonJsoniter())
      intercept[Throwable](b.smithy4sJson())
      intercept[Throwable](b.sprayJson())
      intercept[Throwable](b.uPickle())
      intercept[Throwable](b.weePickle())
      intercept[Throwable](b.zioBlocks())
      intercept[Throwable](b.zioJson())
      intercept[Throwable](b.zioSchemaJson())
    }
  }

  private[this] def bits(xs: Array[Decimal64]): Array[Long] = // to be stricter than numeric equality of `Decimal64.equals`
    xs.map(x => Decimal64.toUnderlying(x))
}
