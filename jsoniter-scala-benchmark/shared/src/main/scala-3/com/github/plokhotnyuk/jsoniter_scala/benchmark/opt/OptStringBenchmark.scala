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
 * Values have from 1 to 16 characters. Equal values of the first and second operands are different instances.
 */
abstract class OptStringBenchmark extends OptBenchmark {
  var strings: Array[String] = _
  var strings2: Array[String] = _
  var kyoMaybes: Array[KyoMaybe[String]] = _
  var kyoMaybes2: Array[KyoMaybe[String]] = _
  var kyoMaybeResults: Array[KyoMaybe[String]] = _
  var opts: Array[Opt[String]] = _
  var opts2: Array[Opt[String]] = _
  var optResults: Array[Opt[String]] = _
  var options: Array[Option[String]] = _
  var options2: Array[Option[String]] = _
  var optionResults: Array[Option[String]] = _
  var stringResults: Array[String] = _
  lazy val zioBlocksMaybes: Array[ZioBlocksMaybe[String]] = toZioBlocksMaybes(isDefined, strings)
  lazy val zioBlocksMaybes2: Array[ZioBlocksMaybe[String]] = toZioBlocksMaybes(isDefined2, strings2)
  lazy val zioBlocksMaybeResults: Array[ZioBlocksMaybe[String]] = new Array[ZioBlocksMaybe[String]](size)

  override protected def setupValues(rnd: SplittableRandom): Unit = {
    strings = Array.fill(size)(randomString(rnd))
    strings2 = strings.zipWithIndex.map { case (x, i) =>
      if (rnd.nextBoolean()) {
        isDefined2(i) = isDefined(i)
        new String(x.toCharArray)
      } else {
        isDefined2(i) = nextIsDefined(rnd)
        randomString(rnd)
      }
    }
  }

  override protected def setupOperands(): Unit = {
    kyoMaybes = toKyoMaybes(isDefined, strings)
    kyoMaybes2 = toKyoMaybes(isDefined2, strings2)
    kyoMaybeResults = new Array[KyoMaybe[String]](size)
    opts = toOpts(isDefined, strings)
    opts2 = toOpts(isDefined2, strings2)
    optResults = new Array[Opt[String]](size)
    options = toOptions(isDefined, strings)
    options2 = toOptions(isDefined2, strings2)
    optionResults = new Array[Option[String]](size)
    stringResults = new Array[String](size)
  }

  private def randomString(rnd: SplittableRandom): String =
    new String(Array.fill(rnd.nextInt(1, 17))(('a' + rnd.nextInt(26)).toChar))

  private def toKyoMaybes(isDefined: Array[Boolean], xs: Array[String]): Array[KyoMaybe[String]] =
    Array.tabulate(size)(i => KyoMaybe.when(isDefined(i))(xs(i)))

  private def toOpts(isDefined: Array[Boolean], xs: Array[String]): Array[Opt[String]] =
    Array.tabulate(size)(i => Opt.when(isDefined(i))(xs(i)))

  private def toOptions(isDefined: Array[Boolean], xs: Array[String]): Array[Option[String]] =
    Array.tabulate(size)(i => Option.when(isDefined(i))(xs(i)))

  private def toZioBlocksMaybes(isDefined: Array[Boolean], xs: Array[String]): Array[ZioBlocksMaybe[String]] =
    Array.tabulate(size) { i =>
      var x = ZioBlocksMaybe.absent[String]
      if (isDefined(i)) x = ZioBlocksMaybe(xs(i))
      x
    }
}
