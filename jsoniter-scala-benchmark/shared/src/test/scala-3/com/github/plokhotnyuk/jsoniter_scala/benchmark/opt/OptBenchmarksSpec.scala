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

package com.github.plokhotnyuk.jsoniter_scala.benchmark.opt

import com.github.plokhotnyuk.jsoniter_scala.benchmark.BenchmarkSpecBase

class OptBenchmarksSpec extends BenchmarkSpecBase {
  private def setup[A <: OptBenchmark](b: A): A = {
    b.setup()
    b
  }

  "Opt benchmarks" should {
    "return the same results for CollectInt" in {
      val b = setup(new CollectInt)
      val expected = b.options.toSeq.map(_.map(_ >> 1).filter(_ % 2 == 0))
      b.kyoMaybe().toSeq.map(_.toOption) shouldBe expected
      b.opt().toSeq.map(_.toOption) shouldBe expected
      b.scalaOption().toSeq shouldBe expected
    }
    "return the same results for CollectString" in {
      val b = setup(new CollectString)
      val expected = b.options.toSeq.map(_.filter(_.length > 8))
      b.kyoMaybe().toSeq.map(_.toOption) shouldBe expected
      b.opt().toSeq.map(_.toOption) shouldBe expected
      b.scalaOption().toSeq shouldBe expected
    }
    "return the same results for CreateInt" in {
      val b = setup(new CreateInt)
      val expected = b.options.toSeq
      b.kyoMaybe().toSeq.map(_.toOption) shouldBe expected
      b.opt().toSeq.map(_.toOption) shouldBe expected
      b.scalaOption().toSeq shouldBe expected
      b.emptyPercent = 0
      setup(b).opt().toSeq.map(_.toOption) shouldBe b.ints.toSeq.map(Option(_))
      b.emptyPercent = 100
      setup(b).opt().toSeq.map(_.toOption) shouldBe Seq.fill(b.size)(None)
    }
    "return the same results for CreateString" in {
      val b = setup(new CreateString)
      val expected = b.options.toSeq
      b.kyoMaybe().toSeq.map(_.toOption) shouldBe expected
      b.opt().toSeq.map(_.toOption) shouldBe expected
      b.scalaOption().toSeq shouldBe expected
    }
    "return the same results for EqualInt" in {
      val b = setup(new EqualInt)
      val expected = b.options.toSeq.zip(b.options2).map { case (x, y) => x == y }
      b.kyoMaybe().toSeq shouldBe expected
      b.opt().toSeq shouldBe expected
      b.scalaOption().toSeq shouldBe expected
    }
    "return the same results for EqualString" in {
      val b = setup(new EqualString)
      val expected = b.options.toSeq.zip(b.options2).map { case (x, y) => x == y }
      b.kyoMaybe().toSeq shouldBe expected
      b.opt().toSeq shouldBe expected
      b.scalaOption().toSeq shouldBe expected
    }
    "return the same results for FilterMapInt" in {
      val b = setup(new FilterMapInt)
      val expected = b.options.toSeq.map(_.map(_ >> 1).filter(_ % 2 == 0))
      b.kyoMaybe().toSeq.map(_.toOption) shouldBe expected
      b.opt().toSeq.map(_.toOption) shouldBe expected
      b.scalaOption().toSeq shouldBe expected
    }
    "return the same results for FilterMapString" in {
      val b = setup(new FilterMapString)
      val expected = b.options.toSeq.map(_.filter(_.length > 8))
      b.kyoMaybe().toSeq.map(_.toOption) shouldBe expected
      b.opt().toSeq.map(_.toOption) shouldBe expected
      b.scalaOption().toSeq shouldBe expected
    }
    "return the same results for FoldInt" in {
      val b = setup(new FoldInt)
      val expected = b.options.toSeq.map(_.fold(0)(_ >> 1))
      b.kyoMaybe().toSeq shouldBe expected
      b.opt().toSeq shouldBe expected
      b.scalaOption().toSeq shouldBe expected
    }
    "return the same results for FoldString" in {
      val b = setup(new FoldString)
      val expected = b.options.toSeq.map(_.fold(0)(_.length))
      b.kyoMaybe().toSeq shouldBe expected
      b.opt().toSeq shouldBe expected
      b.scalaOption().toSeq shouldBe expected
    }
    "return the same results for GetOrElseInt" in {
      val b = setup(new GetOrElseInt)
      val expected = b.options.toSeq.map(_.getOrElse(0))
      b.kyoMaybe().toSeq shouldBe expected
      b.opt().toSeq shouldBe expected
      b.scalaOption().toSeq shouldBe expected
    }
    "return the same results for GetOrElseString" in {
      val b = setup(new GetOrElseString)
      val expected = b.options.toSeq.map(_.getOrElse(""))
      b.kyoMaybe().toSeq shouldBe expected
      b.opt().toSeq shouldBe expected
      b.scalaOption().toSeq shouldBe expected
    }
  }
}
