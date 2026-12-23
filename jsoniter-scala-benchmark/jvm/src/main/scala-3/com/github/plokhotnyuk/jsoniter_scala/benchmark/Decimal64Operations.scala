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

import com.github.plokhotnyuk.jsoniter_scala.decimal64.Decimal64
import com.epam.deltix.dfp.Decimal64Utils
import org.openjdk.jmh.annotations._
import java.math.{BigDecimal, BigInteger, MathContext, RoundingMode}
import java.util.SplittableRandom

/**
 * Compares operations of `Decimal64` with the DFP library and `java.math.BigDecimal`. Scores are in operations per second (not
 * in arrays of them).
 *
 * Results of arithmetic operations of `Decimal64` are always canonized, while DFP can keep trailing zeros in them and requires
 * a separate call of `Decimal64Utils.canonize` to remove them. Results of `BigDecimal` can have trailing zeros too, and are
 * rounded using `MathContext.DECIMAL64` to have the same precision and rounding mode. DFP doesn't have an operation for
 * remainders, limiting by a range, and exact conversions to integers. Benchmarks for `round` drop from 1 to `digits - 1` digits of each value.
 *
 * How to run from the root directory of the project (Scala 3 is required, because `Decimal64` is an opaque type):
 *
 * 1. Check that all implementations give the same results:
 * {{{
 * sbt '++3.9.0!' 'jsoniter-scala-benchmarkJVM/testOnly *Decimal64*'
 * }}}
 *
 * 2. Build the executable `.jar` file with benchmarks:
 * {{{
 * sbt '++3.9.0!' jsoniter-scala-benchmarkJVM/assembly
 * }}}
 *
 * 3. Close other applications, then run benchmarks using `java` of the JDK to test (takes 15-20 minutes):
 * {{{
 * java -jar jsoniter-scala-benchmark/jvm/target/scala-3.9.0/benchmarks.jar -f 3 -wi 0 -i 24 -r 100ms \
 *   -p digits=4,8,16 -p trailingZeros=0,2 -rf json -rff decimal64.json Decimal64Operations
 * }}}
 * There are no warmup iterations (`-wi 0`), so ignore scores that are printed by JMH: they include iterations that were run
 * before the JIT compilation is completed. Most scores of `Decimal64` are stable after 1-3 iterations, except `toBigDecimal`
 * that needs 10 of them, while scores of DFP can slowly grow during 20 iterations and more.
 *
 * 4. Print stabilized scores in millions of operations per second, after the name of the benchmark, `digits`, and
 * `trailingZeros`. They are medians of 3 forks, where the last 11 iterations are used for each fork:
 * {{{
 * jq -r '.[] | [(.benchmark | split(".") | last), .params.digits, .params.trailingZeros,
 *   ([.primaryMetric.rawData[][-11:] | sort | .[5]] | sort | .[1] / 1e6 | round)] | @tsv' decimal64.json
 * }}}
 *
 * To run some of benchmarks only replace `Decimal64Operations` by a regular expression, like `(add|multiply)(Decimal64|DFP)`.
 * Omit `-p` options to test all combinations of parameters, those of them where `trailingZeros` isn't less than `digits` are
 * reported as failed and skipped.
 */
class Decimal64Operations extends CommonParams {
  private final val size = 65536 // is big enough to not be memorized by branch predictors

  // Number of digits in mantissas, including trailing zeros
  @Param(Array("4", "8", "16"))
  var digits: Int = 16
  // Number of trailing zeros in mantissas, values are normalized when it is 0
  // Combinations where it isn't less than `digits` fail in the setup and are skipped by JMH
  @Param(Array("0", "1", "2", "4", "8"))
  var trailingZeros: Int = 0
  var xs: Array[Long] = _
  var ys: Array[Long] = _
  var ws: Array[Long] = _
  var zs: Array[Long] = _
  var bigDecimals: Array[BigDecimal] = _ // the same values as in `xs`
  var bigDecimals2: Array[BigDecimal] = _ // the same values as in `ys`
  var bigDecimals3: Array[BigDecimal] = _ // the same values as in `ws`
  var scales: Array[Int] = _ // to round values of `xs`
  var minimums: Array[Long] = _ // ordered pairs of values from `ys` and `ws`
  var maximums: Array[Long] = _
  var bigDecimalMinimums: Array[BigDecimal] = _
  var bigDecimalMaximums: Array[BigDecimal] = _
  var bigDecimalResults: Array[BigDecimal] = _
  var intResults: Array[Int] = _

  @Setup
  def setup(): Unit = {
    require(trailingZeros >= 0 && trailingZeros < digits && digits <= 16, "illegal `digits` or `trailingZeros`")
    val rnd = new SplittableRandom(42)
    val min = BigInteger.TEN.pow(digits - trailingZeros - 1).longValue
    val pow10 = BigInteger.TEN.pow(trailingZeros).longValue

    def value(): BigDecimal = {
      var m = rnd.nextLong(min, min * 10)
      if (m % 10 == 0) m += 1
      m *= pow10
      BigDecimal.valueOf(if (rnd.nextBoolean()) -m else m, rnd.nextInt(-32, 33)) // regular exponents
    }

    bigDecimals = Array.fill(size)(value())
    bigDecimalResults = new Array[BigDecimal](size)
    intResults = new Array[Int](size)
    xs = bigDecimals.map(x => Decimal64.toUnderlying(Decimal64.fromBigDecimalExact(x)))
    bigDecimals2 = Array.fill(size)(value())
    ys = bigDecimals2.map(x => Decimal64.toUnderlying(Decimal64.fromBigDecimalExact(x)))
    bigDecimals3 = Array.fill(size)(value())
    ws = bigDecimals3.map(x => Decimal64.toUnderlying(Decimal64.fromBigDecimalExact(x)))
    scales = bigDecimals.map(x => x.scale - rnd.nextInt(1, digits))
    bigDecimalMinimums = bigDecimals2.zip(bigDecimals3).map { case (y, w) => y.min(w) }
    bigDecimalMaximums = bigDecimals2.zip(bigDecimals3).map { case (y, w) => y.max(w) }
    minimums = bigDecimalMinimums.map(x => Decimal64.toUnderlying(Decimal64.fromBigDecimalExact(x)))
    maximums = bigDecimalMaximums.map(x => Decimal64.toUnderlying(Decimal64.fromBigDecimalExact(x)))
    zs = new Array[Long](size)
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def addDecimal64(): Array[Long] = {
    val (xs, ys, zs) = (this.xs, this.ys, this.zs)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64.toUnderlying(Decimal64.fromUnderlying(xs(i)) + Decimal64.fromUnderlying(ys(i)))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def addDFP(): Array[Long] = {
    val (xs, ys, zs) = (this.xs, this.ys, this.zs)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64Utils.add(xs(i), ys(i))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def addBigDecimal(): Array[BigDecimal] = {
    val (xs, ys, zs) = (this.bigDecimals, this.bigDecimals2, this.bigDecimalResults)
    var i = 0
    while (i < size) {
      zs(i) = xs(i).add(ys(i), MathContext.DECIMAL64)
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def multiplyDecimal64(): Array[Long] = {
    val (xs, ys, zs) = (this.xs, this.ys, this.zs)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64.toUnderlying(Decimal64.fromUnderlying(xs(i)) * Decimal64.fromUnderlying(ys(i)))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def multiplyDFP(): Array[Long] = {
    val (xs, ys, zs) = (this.xs, this.ys, this.zs)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64Utils.multiply(xs(i), ys(i))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def multiplyBigDecimal(): Array[BigDecimal] = {
    val (xs, ys, zs) = (this.bigDecimals, this.bigDecimals2, this.bigDecimalResults)
    var i = 0
    while (i < size) {
      zs(i) = xs(i).multiply(ys(i), MathContext.DECIMAL64)
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def divideDecimal64(): Array[Long] = {
    val (xs, ys, zs) = (this.xs, this.ys, this.zs)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64.toUnderlying(Decimal64.fromUnderlying(xs(i)) / Decimal64.fromUnderlying(ys(i)))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def divideDFP(): Array[Long] = {
    val (xs, ys, zs) = (this.xs, this.ys, this.zs)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64Utils.divide(xs(i), ys(i))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def divideBigDecimal(): Array[BigDecimal] = {
    val (xs, ys, zs) = (this.bigDecimals, this.bigDecimals2, this.bigDecimalResults)
    var i = 0
    while (i < size) {
      zs(i) = xs(i).divide(ys(i), MathContext.DECIMAL64)
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def remainderDecimal64(): Array[Long] = {
    val (xs, ys, zs) = (this.xs, this.ys, this.zs)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64.toUnderlying(Decimal64.fromUnderlying(xs(i)) % Decimal64.fromUnderlying(ys(i)))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def remainderBigDecimal(): Array[BigDecimal] = {
    val (xs, ys, zs) = (this.bigDecimals, this.bigDecimals2, this.bigDecimalResults)
    var i = 0
    while (i < size) {
      zs(i) = xs(i).remainder(ys(i))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def fmaDecimal64(): Array[Long] = {
    val (xs, ys, ws, zs) = (this.xs, this.ys, this.ws, this.zs)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64.toUnderlying(Decimal64.fromUnderlying(xs(i)).fma(Decimal64.fromUnderlying(ys(i)), Decimal64.fromUnderlying(ws(i))))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def fmaDFP(): Array[Long] = {
    val (xs, ys, ws, zs) = (this.xs, this.ys, this.ws, this.zs)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64Utils.multiplyAndAdd(xs(i), ys(i), ws(i))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def fmaBigDecimal(): Array[BigDecimal] = {
    val (xs, ys, ws, zs) = (this.bigDecimals, this.bigDecimals2, this.bigDecimals3, this.bigDecimalResults)
    var i = 0
    while (i < size) {
      zs(i) = xs(i).multiply(ys(i)).add(ws(i), MathContext.DECIMAL64)
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def roundDecimal64(): Array[Long] = {
    val (xs, scales, zs) = (this.xs, this.scales, this.zs)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64.toUnderlying(Decimal64.fromUnderlying(xs(i)).round(scales(i), RoundingMode.HALF_EVEN))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def roundDFP(): Array[Long] = {
    val (xs, scales, zs) = (this.xs, this.scales, this.zs)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64Utils.round(xs(i), scales(i), RoundingMode.HALF_EVEN)
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def roundBigDecimal(): Array[BigDecimal] = {
    val (xs, scales, zs) = (this.bigDecimals, this.scales, this.bigDecimalResults)
    var i = 0
    while (i < size) {
      zs(i) = xs(i).setScale(scales(i), RoundingMode.HALF_EVEN)
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def minDecimal64(): Array[Long] = {
    val (xs, ys, zs) = (this.xs, this.ys, this.zs)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64.toUnderlying(Decimal64.fromUnderlying(xs(i)).min(Decimal64.fromUnderlying(ys(i))))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def minDFP(): Array[Long] = {
    val (xs, ys, zs) = (this.xs, this.ys, this.zs)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64Utils.min(xs(i), ys(i))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def minBigDecimal(): Array[BigDecimal] = {
    val (xs, ys, zs) = (this.bigDecimals, this.bigDecimals2, this.bigDecimalResults)
    var i = 0
    while (i < size) {
      zs(i) = xs(i).min(ys(i))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def maxDecimal64(): Array[Long] = {
    val (xs, ys, zs) = (this.xs, this.ys, this.zs)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64.toUnderlying(Decimal64.fromUnderlying(xs(i)).max(Decimal64.fromUnderlying(ys(i))))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def maxDFP(): Array[Long] = {
    val (xs, ys, zs) = (this.xs, this.ys, this.zs)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64Utils.max(xs(i), ys(i))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def maxBigDecimal(): Array[BigDecimal] = {
    val (xs, ys, zs) = (this.bigDecimals, this.bigDecimals2, this.bigDecimalResults)
    var i = 0
    while (i < size) {
      zs(i) = xs(i).max(ys(i))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def clampDecimal64(): Array[Long] = {
    val (xs, minimums, maximums, zs) = (this.xs, this.minimums, this.maximums, this.zs)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64.toUnderlying(Decimal64.fromUnderlying(xs(i)).clamp(Decimal64.fromUnderlying(minimums(i)), Decimal64.fromUnderlying(maximums(i))))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def clampBigDecimal(): Array[BigDecimal] = {
    val (xs, minimums, maximums, zs) = (this.bigDecimals, this.bigDecimalMinimums, this.bigDecimalMaximums, this.bigDecimalResults)
    var i = 0
    while (i < size) {
      zs(i) = xs(i).max(minimums(i)).min(maximums(i))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def canonizeDecimal64(): Array[Long] = {
    val (xs, zs) = (this.xs, this.zs)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64.toUnderlying(Decimal64.fromUnderlying(xs(i)).canonize)
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def canonizeDFP(): Array[Long] = {
    val (xs, zs) = (this.xs, this.zs)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64Utils.canonize(xs(i))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def toBigDecimalDecimal64(): Array[BigDecimal] = {
    val (xs, zs) = (this.xs, this.bigDecimalResults)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64.fromUnderlying(xs(i)).toBigDecimal
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def toBigDecimalDFP(): Array[BigDecimal] = {
    val (xs, zs) = (this.xs, this.bigDecimalResults)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64Utils.toBigDecimal(xs(i))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def fromBigDecimalDecimal64(): Array[Long] = {
    val (xs, zs) = (this.bigDecimals, this.zs)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64.toUnderlying(Decimal64.fromBigDecimal(xs(i)))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def fromBigDecimalDFP(): Array[Long] = {
    val (xs, zs) = (this.bigDecimals, this.zs)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64Utils.fromBigDecimal(xs(i))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def compareToDecimal64(): Array[Int] = {
    val (xs, ys, zs) = (this.xs, this.ys, this.intResults)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64.fromUnderlying(xs(i)).compareTo(Decimal64.fromUnderlying(ys(i)))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def compareToDFP(): Array[Int] = {
    val (xs, ys, zs) = (this.xs, this.ys, this.intResults)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64Utils.compareTo(xs(i), ys(i))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def compareToBigDecimal(): Array[Int] = {
    val (xs, ys, zs) = (this.bigDecimals, this.bigDecimals2, this.intResults)
    var i = 0
    while (i < size) {
      zs(i) = xs(i).compareTo(ys(i))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def lessDecimal64(): Array[Int] = {
    val (xs, ys, zs) = (this.xs, this.ys, this.intResults)
    var i = 0
    while (i < size) {
      zs(i) = {
        if (Decimal64.fromUnderlying(xs(i)) < Decimal64.fromUnderlying(ys(i))) 1
        else 0
      }
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def lessDFP(): Array[Int] = {
    val (xs, ys, zs) = (this.xs, this.ys, this.intResults)
    var i = 0
    while (i < size) {
      zs(i) = {
        if (Decimal64Utils.isLess(xs(i), ys(i))) 1
        else 0
      }
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def lessBigDecimal(): Array[Int] = {
    val (xs, ys, zs) = (this.bigDecimals, this.bigDecimals2, this.intResults)
    var i = 0
    while (i < size) {
      zs(i) = {
        if (xs(i).compareTo(ys(i)) < 0) 1
        else 0
      }
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def equalDecimal64(): Array[Int] = {
    val (xs, ys, zs) = (this.xs, this.ys, this.intResults)
    var i = 0
    while (i < size) {
      zs(i) = {
        if (Decimal64.fromUnderlying(xs(i)) === Decimal64.fromUnderlying(ys(i))) 1
        else 0
      }
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def equalDFP(): Array[Int] = {
    val (xs, ys, zs) = (this.xs, this.ys, this.intResults)
    var i = 0
    while (i < size) {
      zs(i) = {
        if (Decimal64Utils.isEqual(xs(i), ys(i))) 1
        else 0
      }
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def equalBigDecimal(): Array[Int] = {
    val (xs, ys, zs) = (this.bigDecimals, this.bigDecimals2, this.intResults)
    var i = 0
    while (i < size) {
      zs(i) = {
        if (xs(i).compareTo(ys(i)) == 0) 1
        else 0
      }
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def toPlainStringDecimal64(strings: Decimal64Strings): Array[String] = {
    val (xs, zs) = (this.xs, strings.stringResults)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64.fromUnderlying(xs(i)).toPlainString
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def toPlainStringDFP(strings: Decimal64Strings): Array[String] = {
    val (xs, zs) = (this.xs, strings.stringResults)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64Utils.toFloatString(xs(i))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def toPlainStringBigDecimal(strings: Decimal64Strings): Array[String] = {
    val (xs, zs) = (this.bigDecimals, strings.stringResults)
    var i = 0
    while (i < size) {
      zs(i) = xs(i).toPlainString
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def toScientificStringDecimal64(strings: Decimal64Strings): Array[String] = {
    val (xs, zs) = (this.xs, strings.stringResults)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64.fromUnderlying(xs(i)).toScientificString
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def toScientificStringDFP(strings: Decimal64Strings): Array[String] = {
    val (xs, zs) = (this.xs, strings.stringResults)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64Utils.toScientificString(xs(i))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def fromStringDecimal64(strings: Decimal64Strings): Array[Long] = {
    val (xs, zs) = (strings.strings, this.zs)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64.toUnderlying(Decimal64.fromString(xs(i)))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def fromStringDFP(strings: Decimal64Strings): Array[Long] = {
    val (xs, zs) = (strings.strings, this.zs)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64Utils.parse(xs(i))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def fromStringBigDecimal(strings: Decimal64Strings): Array[BigDecimal] = {
    val (xs, zs) = (strings.strings, this.bigDecimalResults)
    var i = 0
    while (i < size) {
      zs(i) = new BigDecimal(xs(i), MathContext.DECIMAL64)
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def fromIntDecimal64(numbers: Decimal64Numbers): Array[Long] = {
    val (xs, zs) = (numbers.ints, this.zs)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64.toUnderlying(Decimal64.fromInt(xs(i)))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def fromIntDFP(numbers: Decimal64Numbers): Array[Long] = {
    val (xs, zs) = (numbers.ints, this.zs)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64Utils.fromInt(xs(i))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def fromLongDecimal64(numbers: Decimal64Numbers): Array[Long] = {
    val (xs, zs) = (numbers.longs, this.zs)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64.toUnderlying(Decimal64.fromLong(xs(i)))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def fromLongDFP(numbers: Decimal64Numbers): Array[Long] = {
    val (xs, zs) = (numbers.longs, this.zs)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64Utils.fromLong(xs(i))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def fromDoubleDecimal64(numbers: Decimal64Numbers): Array[Long] = {
    val (xs, zs) = (numbers.doubles, this.zs)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64.toUnderlying(Decimal64.fromDouble(xs(i)))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def fromDoubleDFP(numbers: Decimal64Numbers): Array[Long] = {
    val (xs, zs) = (numbers.doubles, this.zs)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64Utils.fromDouble(xs(i))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def toIntDecimal64(): Array[Int] = {
    val (xs, zs) = (this.xs, this.intResults)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64.fromUnderlying(xs(i)).toInt
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def toIntDFP(): Array[Int] = {
    val (xs, zs) = (this.xs, this.intResults)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64Utils.toInt(xs(i))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def toLongDecimal64(): Array[Long] = {
    val (xs, zs) = (this.xs, this.zs)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64.fromUnderlying(xs(i)).toLong
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def toLongDFP(): Array[Long] = {
    val (xs, zs) = (this.xs, this.zs)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64Utils.toLong(xs(i))
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def toIntExactDecimal64(numbers: Decimal64Numbers): Array[Int] = {
    val (xs, zs) = (numbers.exactInts, this.intResults)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64.fromUnderlying(xs(i)).toIntExact
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def toIntExactBigDecimal(numbers: Decimal64Numbers): Array[Int] = {
    val (xs, zs) = (numbers.exactBigDecimalInts, this.intResults)
    var i = 0
    while (i < size) {
      zs(i) = xs(i).intValueExact
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def toLongExactDecimal64(numbers: Decimal64Numbers): Array[Long] = {
    val (xs, zs) = (numbers.exactLongs, this.zs)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64.fromUnderlying(xs(i)).toLongExact
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def toLongExactBigDecimal(numbers: Decimal64Numbers): Array[Long] = {
    val (xs, zs) = (numbers.exactBigDecimalLongs, this.zs)
    var i = 0
    while (i < size) {
      zs(i) = xs(i).longValueExact
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def toDoubleDecimal64(numbers: Decimal64Numbers): Array[Double] = {
    val (xs, zs) = (this.xs, numbers.doubleResults)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64.fromUnderlying(xs(i)).toDouble
      i += 1
    }
    zs
  }

  @Benchmark
  @OperationsPerInvocation(65536)
  def toDoubleDFP(numbers: Decimal64Numbers): Array[Double] = {
    val (xs, zs) = (this.xs, numbers.doubleResults)
    var i = 0
    while (i < size) {
      zs(i) = Decimal64Utils.toDouble(xs(i))
      i += 1
    }
    zs
  }
}

// Is separated from `Decimal64Operations` to not affect JIT profiles of `BigDecimal` methods in other benchmarks
@State(Scope.Thread)
class Decimal64Numbers {
  var ints: Array[Int] = _ // up to 9 digits
  var longs: Array[Long] = _
  var doubles: Array[Double] = _ // the nearest values to `xs`
  var doubleResults: Array[Double] = _
  var exactInts: Array[Long] = _ // the same values as in `ints` with up to 4 fractional zeros
  var exactLongs: Array[Long] = _ // the same values as in `longs` with up to 4 fractional zeros
  var exactBigDecimalInts: Array[BigDecimal] = _
  var exactBigDecimalLongs: Array[BigDecimal] = _

  @Setup
  def setup(operations: Decimal64Operations): Unit = {
    longs = operations.bigDecimals.map(_.unscaledValue.longValue)
    ints = longs.map(x => (x % 1000000000L).toInt)
    doubles = operations.bigDecimals.map(_.doubleValue)
    doubleResults = new Array[Double](operations.bigDecimals.length)
    val rnd = new SplittableRandom(42)

    def withZeros(x: Long): BigDecimal = {
      val y = BigDecimal.valueOf(x)
      y.setScale(Math.min(rnd.nextInt(0, 5), 16 - y.precision))
    }

    exactBigDecimalInts = ints.map(x => withZeros(x.toLong))
    exactBigDecimalLongs = longs.map(withZeros)
    exactInts = exactBigDecimalInts.map(x => Decimal64.toUnderlying(Decimal64.fromBigDecimalExact(x)))
    exactLongs = exactBigDecimalLongs.map(x => Decimal64.toUnderlying(Decimal64.fromBigDecimalExact(x)))
  }
}

// Is separated from `Decimal64Operations` to not affect JIT profiles of `BigDecimal` methods in other benchmarks
@State(Scope.Thread)
class Decimal64Strings {
  var strings: Array[String] = _ // the same values as in `xs`, about a half of them have exponents
  var stringResults: Array[String] = _

  @Setup
  def setup(operations: Decimal64Operations): Unit = {
    strings = operations.bigDecimals.map(_.toString)
    stringResults = new Array[String](operations.bigDecimals.length)
  }
}
