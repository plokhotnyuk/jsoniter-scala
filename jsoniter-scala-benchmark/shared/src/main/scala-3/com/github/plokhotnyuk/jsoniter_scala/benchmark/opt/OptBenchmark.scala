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

import com.github.plokhotnyuk.jsoniter_scala.benchmark.CommonParams
import org.openjdk.jmh.annotations.{Param, Setup}
import java.util.SplittableRandom

/**
 * Operands and results for benchmarks that compare `Opt` with `scala.Option` and `Maybe` types of Kyo and ZIO Blocks.
 *
 * All types hold the same values, about `emptyPercent` percent of them are empty in the random order. Operands and results are
 * stored in arrays, so JIT compilers cannot remove allocations of returned values.
 *
 * Operands and results for ZIO Blocks are lazy, because its `Maybe` isn't available for Scala Native.
 *
 * Use `size` that is greater than 10000 for JVMs to avoid memorizing of values by branch predictors. Branches on emptiness are
 * the least predictable when `emptyPercent` is 50, and always predictable when it is 0 or 100.
 */
abstract class OptBenchmark extends CommonParams {
  var isDefined: Array[Boolean] = _
  var isDefined2: Array[Boolean] = _ // at least about a half of the second operands are equal to the first ones
  var booleanResults: Array[Boolean] = _
  var intResults: Array[Int] = _
  @Param(Array("1", "10", "100", "1000", "10000", "100000", "1000000"))
  var size: Int = 512
  // Percentage of empty values from 0 to 100
  @Param(Array("25"))
  var emptyPercent: Int = 25

  @Setup
  def setup(): Unit = {
    require(emptyPercent >= 0 && emptyPercent <= 100, "illegal `emptyPercent`")
    val rnd = new SplittableRandom(42)
    isDefined = Array.fill(size)(nextIsDefined(rnd))
    isDefined2 = new Array[Boolean](size)
    booleanResults = new Array[Boolean](size)
    intResults = new Array[Int](size)
    setupValues(rnd)
    setupOperands()
  }

  protected def nextIsDefined(rnd: SplittableRandom): Boolean = rnd.nextInt(100) >= emptyPercent

  protected def setupValues(rnd: SplittableRandom): Unit

  protected def setupOperands(): Unit
}
