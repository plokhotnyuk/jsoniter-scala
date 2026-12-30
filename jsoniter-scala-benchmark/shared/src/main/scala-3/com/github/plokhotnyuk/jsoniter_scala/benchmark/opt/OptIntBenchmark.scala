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

import com.github.plokhotnyuk.jsoniter_scala.opt.Opt
import java.util.SplittableRandom
import kyo.{Maybe => KyoMaybe}
import zio.blocks.maybe.{Maybe => ZioBlocksMaybe}

/**
 * Values are greater than 999 to avoid using of cached boxed values.
 */
abstract class OptIntBenchmark extends OptBenchmark {
  var ints: Array[Int] = _
  var ints2: Array[Int] = _
  var kyoMaybes: Array[KyoMaybe[Int]] = _
  var kyoMaybes2: Array[KyoMaybe[Int]] = _
  var kyoMaybeResults: Array[KyoMaybe[Int]] = _
  var opts: Array[Opt[Int]] = _
  var opts2: Array[Opt[Int]] = _
  var optResults: Array[Opt[Int]] = _
  var options: Array[Option[Int]] = _
  var options2: Array[Option[Int]] = _
  var optionResults: Array[Option[Int]] = _
  lazy val zioBlocksMaybes: Array[ZioBlocksMaybe[Int]] = toZioBlocksMaybes(isDefined, ints)
  lazy val zioBlocksMaybes2: Array[ZioBlocksMaybe[Int]] = toZioBlocksMaybes(isDefined2, ints2)
  lazy val zioBlocksMaybeResults: Array[ZioBlocksMaybe[Int]] = new Array[ZioBlocksMaybe[Int]](size)

  override protected def setupValues(rnd: SplittableRandom): Unit = {
    ints = Array.fill(size)(rnd.nextInt(1000, Int.MaxValue))
    ints2 = ints.zipWithIndex.map { case (x, i) =>
      if (rnd.nextBoolean()) {
        isDefined2(i) = isDefined(i)
        x
      } else {
        isDefined2(i) = nextIsDefined(rnd)
        rnd.nextInt(1000, Int.MaxValue)
      }
    }
  }

  override protected def setupOperands(): Unit = {
    kyoMaybes = toKyoMaybes(isDefined, ints)
    kyoMaybes2 = toKyoMaybes(isDefined2, ints2)
    kyoMaybeResults = new Array[KyoMaybe[Int]](size)
    opts = toOpts(isDefined, ints)
    opts2 = toOpts(isDefined2, ints2)
    optResults = new Array[Opt[Int]](size)
    options = toOptions(isDefined, ints)
    options2 = toOptions(isDefined2, ints2)
    optionResults = new Array[Option[Int]](size)
  }

  private def toKyoMaybes(isDefined: Array[Boolean], xs: Array[Int]): Array[KyoMaybe[Int]] =
    Array.tabulate(size)(i => KyoMaybe.when(isDefined(i))(xs(i)))

  private def toOpts(isDefined: Array[Boolean], xs: Array[Int]): Array[Opt[Int]] =
    Array.tabulate(size)(i => Opt.when(isDefined(i))(xs(i)))

  private def toOptions(isDefined: Array[Boolean], xs: Array[Int]): Array[Option[Int]] =
    Array.tabulate(size)(i => Option.when(isDefined(i))(xs(i)))

  private def toZioBlocksMaybes(isDefined: Array[Boolean], xs: Array[Int]): Array[ZioBlocksMaybe[Int]] =
    Array.tabulate(size) { i =>
      var x = ZioBlocksMaybe.absent[Int]
      if (isDefined(i)) x = ZioBlocksMaybe(xs(i))
      x
    }
}
