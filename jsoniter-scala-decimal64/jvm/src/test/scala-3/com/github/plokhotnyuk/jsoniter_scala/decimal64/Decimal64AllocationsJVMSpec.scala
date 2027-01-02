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

package com.github.plokhotnyuk.jsoniter_scala.decimal64

import java.lang.management.ManagementFactory
import java.math.RoundingMode
import java.nio.charset.StandardCharsets.ISO_8859_1
import java.util.function.LongSupplier
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec

class Decimal64AllocationsJVMSpec extends AnyWordSpec with Matchers {
  "Decimal64" should {
    "not allocate in operations with primitive arguments and results" in {
      // The interpreter never removes allocations, while JIT compilers can hide them
      val output = OtherJVM.run("-Xint", Decimal64AllocationsChecks.getClass).filter(_.contains(": allocated="))
      output.filterNot(_.endsWith(": allocated=0")).map(_.takeWhile(_ != ':')) shouldBe Seq("toBigDecimal")
      output.size shouldBe Decimal64AllocationsChecks.names.size
      // Unsigned division and remainder of `java.lang.Long` allocate `BigInteger` values only on JDK 15 and older
      val in = Decimal64.getClass.getResourceAsStream("Decimal64$package$Decimal64$.class")
      val classFile =
        try new String(in.readAllBytes, ISO_8859_1)
        finally in.close()
      Seq("multiplyHigh", "divideUnsigned", "remainderUnsigned").filter(classFile.contains(_)) shouldBe Seq("multiplyHigh")
    }
  }
}

// Is started in a separate JVM
object Decimal64AllocationsChecks {
  private val size = 1024
  private val rnd = new java.util.Random(1L)
  private val xs: Array[Decimal64] = numbers()
  private val ys: Array[Decimal64] = numbers()
  private val zs: Array[Decimal64] = numbers()
  private val ints: Array[Int] = Array.fill(size)(rnd.nextInt())
  private val longs: Array[Long] = Array.fill(size)(rnd.nextLong() >> rnd.nextInt(64))
  private val doubles: Array[Double] = Array.fill(size)(java.lang.Double.longBitsToDouble(rnd.nextLong()))
  private val floats: Array[Float] = Array.fill(size)(java.lang.Float.intBitsToFloat(rnd.nextInt()))
  private val strings: Array[String] = xs.map(x => if (x.isFinite) x.toScientificString else "1.5")
  private val modes: Array[RoundingMode] = RoundingMode.values.filter(_ != RoundingMode.UNNECESSARY)
  private val operations: Seq[(String, LongSupplier)] = Seq(
    ("toBigDecimal", () => sum(i => xs(i & 7).toBigDecimal.hashCode.toLong)), // checks that allocations are found
    ("fromUnderlying", () => sum(i => bits(Decimal64.fromUnderlying(longs(i))))),
    ("fromInt", () => sum(i => bits(Decimal64.fromInt(ints(i))))),
    ("fromLong", () => sum(i => bits(Decimal64.fromLong(longs(i))))),
    ("fromLong with rounding", () => sum(i => bits(Decimal64.fromLong(longs(i), mode(i))))),
    ("fromLongExact", () => sum(i => bits(Decimal64.fromLongExact(ints(i).toLong)))),
    ("fromUnscaled", () => sum(i => bits(Decimal64.fromUnscaled(longs(i), ints(i) >> 23)))),
    ("fromUnscaled with rounding", () => sum(i => bits(Decimal64.fromUnscaled(longs(i), ints(i) >> 23, mode(i))))),
    ("fromUnscaledExact", () => sum(i => bits(Decimal64.fromUnscaledExact(ints(i).toLong, i & 15)))),
    ("fromDouble", () => sum(i => bits(Decimal64.fromDouble(doubles(i))))),
    ("fromDouble with rounding", () => sum(i => bits(Decimal64.fromDouble(doubles(i), mode(i))))),
    ("fromDoubleLiteral", () => sum(i => bits(Decimal64.fromDoubleLiteral(doubles(i))))),
    ("fromFloat", () => sum(i => bits(Decimal64.fromFloat(floats(i))))),
    ("fromFloat with rounding", () => sum(i => bits(Decimal64.fromFloat(floats(i), mode(i))))),
    ("fromFloatLiteral", () => sum(i => bits(Decimal64.fromFloatLiteral(floats(i))))),
    ("fromString", () => sum(i => bits(Decimal64.fromString(strings(i))))),
    ("sqrt", () => sum(i => bits(xs(i).sqrt))),
    ("sqrt with rounding", () => sum(i => bits(xs(i).sqrt(mode(i))))),
    ("abs", () => sum(i => bits(xs(i).abs))),
    ("unary_-", () => sum(i => bits(-xs(i)))),
    ("+", () => sum(i => bits(xs(i) + ys(i)))),
    ("+ with rounding", () => sum(i => bits(xs(i).+(ys(i), mode(i))))),
    ("-", () => sum(i => bits(xs(i) - ys(i)))),
    ("- with rounding", () => sum(i => bits(xs(i).-(ys(i), mode(i))))),
    ("*", () => sum(i => bits(xs(i) * ys(i)))),
    ("* with rounding", () => sum(i => bits(xs(i).*(ys(i), mode(i))))),
    ("* with units", () => sum(i => bits(xs(i).as["USD"] * ys(i)))),
    ("/", () => sum(i => bits(xs(i) / ys(i)))),
    ("/ with rounding", () => sum(i => bits(xs(i)./(ys(i), mode(i))))),
    ("/ with units", () => sum(i => bits(xs(i).as["USD"] / ys(i).as["USD"]))),
    ("multiply", () => sum(i => bits(xs(i).multiply(ys(i), i & 7, mode(i))))),
    ("multiply with products from 2^63 to 2^64", () =>
      sum(i => bits(Decimal64.fromLong(4000000001L + i).multiply(Decimal64.fromLong(3999999999L - i), i & 7, mode(i))))),
    ("divide", () => sum(i => bits(xs(i).divide(ys(i), i & 7, mode(i))))),
    ("%", () => sum(i => bits(xs(i) % ys(i)))),
    ("fma", () => sum(i => bits(xs(i).fma(ys(i), zs(i))))),
    ("fma with rounding", () => sum(i => bits(xs(i).fma(ys(i), zs(i), mode(i))))),
    ("round", () => sum(i => bits(xs(i).round(i & 7, mode(i))))),
    ("roundTo", () => sum(i => bits(xs(i).roundTo(ys(i).abs, mode(i))))),
    ("compareTo", () => sum(i => xs(i).compareTo(ys(i)).toLong)),
    ("<, <=, >, >=, ===, =!=", () => sum { i =>
      val x = xs(i)
      val y = ys(i)
      if (x < y | x <= y | x > y | x >= y | x === y | x =!= y) 1L
      else 0L
    }),
    ("min", () => sum(i => bits(xs(i).min(ys(i))))),
    ("max", () => sum(i => bits(xs(i).max(ys(i))))),
    ("clamp", () => sum(i => bits(xs(i).clamp(ys(i).min(zs(i)), ys(i).max(zs(i)))))),
    ("isNaN, isZero, isFinite", () => sum(i => if (xs(i).isNaN | xs(i).isZero | xs(i).isFinite) 1L else 0L)),
    ("signum", () => sum(i => xs(i).signum.toLong)),
    ("toInt", () => sum(i => xs(i).toInt.toLong)),
    ("toLong", () => sum(i => xs(i).toLong)),
    ("toIntExact", () => sum(i => Decimal64.fromInt(ints(i)).toIntExact.toLong)),
    ("toLongExact", () => sum(i => Decimal64.fromInt(ints(i)).toLongExact)),
    ("toDouble", () => sum(i => java.lang.Double.doubleToRawLongBits(xs(i).toDouble))),
    ("toFloat", () => sum(i => java.lang.Float.floatToRawIntBits(xs(i).toFloat).toLong)),
    ("unscaledValue", () => sum(i => finite(i).unscaledValue)),
    ("scale", () => sum(i => finite(i).scale.toLong)),
    ("total of arrays", () => bits(xs.total)))

  def names: Seq[String] = operations.map(_._1)

  def main(args: Array[String]): Unit = {
    val threads = ManagementFactory.getThreadMXBean.asInstanceOf[com.sun.management.ThreadMXBean]
    val id = Thread.currentThread.getId
    operations.foreach { case (name, f) =>
      var allocated = Long.MaxValue // the minimum, because linkage allocates once
      var i = 0
      while (i < 5) {
        val before = threads.getThreadAllocatedBytes(id)
        f.getAsLong
        allocated = Math.min(allocated, threads.getThreadAllocatedBytes(id) - before)
        i += 1
      }
      println(s"$name: allocated=$allocated")
    }
  }

  // Short numbers, any other numbers, and special values
  private def numbers(): Array[Decimal64] = Array.tabulate(size) { i =>
    if (i == 8) Decimal64.NaN
    else if (i == 9) Decimal64.PositiveInfinity
    else if (i == 10) Decimal64.NegativeInfinity
    else if (i == 11) Decimal64.Zero
    else if ((i & 1) == 0) Decimal64.fromUnscaled((rnd.nextInt(200000) - 100000).toLong, 2)
    else Decimal64.fromUnscaled(rnd.nextLong(), rnd.nextInt(760) - 380)
  }

  private def finite(i: Int): Decimal64 =
    if (xs(i).isFinite) xs(i)
    else Decimal64.One

  private def mode(i: Int): RoundingMode = modes(i % modes.length)

  private def bits[U](x: Decimal64Of[U]): Long = Decimal64.toUnderlying(x)

  private inline def sum(inline f: Int => Long): Long = {
    var s = 0L
    var i = 0
    while (i < size) {
      s = s * 31L + f(i)
      i += 1
    }
    s
  }
}
