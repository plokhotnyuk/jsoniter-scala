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

import com.github.plokhotnyuk.jsoniter_scala.opt.Opt
import java.io.File
import java.lang.management.ManagementFactory
import java.math.RoundingMode
import java.nio.file.Paths
import java.util.function.LongSupplier
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec

class Decimal64FmaJVMSpec extends AnyWordSpec with Matchers {
  "Decimal64" should {
    "convert from and to floating point without allocations and with the same results when FMA instructions are missing" in {
      // The class path of sbt isn't available by system properties
      val classPath = Seq(Decimal64FmaChecks.getClass, Decimal64.getClass, classOf[Opt.LongBits[?]], classOf[Option[?]], classOf[scala.deriving.Mirror])
        .map(x => new File(x.getProtectionDomain.getCodeSource.getLocation.toURI).getPath).distinct.mkString(File.pathSeparator)
      val process = new ProcessBuilder(Paths.get(System.getProperty("java.home"), "bin", "java").toString, "-XX:-UseFMA", "-cp", classPath,
        "com.github.plokhotnyuk.jsoniter_scala.decimal64.Decimal64FmaChecks").redirectErrorStream(true).start()
      val output = new String(process.getInputStream.readAllBytes)
      process.waitFor()
      // Skips messages of the JVM, like about the picked up `JAVA_TOOL_OPTIONS` environment variable
      output.linesIterator.filter(_.contains(": checksum=")).toSeq shouldBe Decimal64FmaChecks.names.zip(Decimal64FmaChecks.checksums).map { case (name, checksum) =>
        s"$name: checksum=$checksum allocated=0"
      }
    }
  }
}

// Is also started in a separate JVM without support of FMA instructions
object Decimal64FmaChecks {
  private val size = 8192
  private val doubles: Array[Double] = {
    val rnd = new java.util.Random(1L)
    Array.tabulate(size) { i =>
      if ((i & 1) == 0) (rnd.nextInt(200000) - 100000) / 100.0 // short decimal numbers and ties
      else java.lang.Double.longBitsToDouble(rnd.nextLong() & 0x800FFFFFFFFFFFFFL | (rnd.nextInt(417) + 868).toLong << 52)
    }
  }
  private val floats: Array[Float] = doubles.map(x => Math.max(Math.min(x, 1e38), -1e38).toFloat)
  private val numbers: Array[Decimal64] = doubles.map(x => Decimal64.fromDouble(x))
  private val ties: Array[Decimal64] = floats.map { x => // are rounded to 16 digits, so most of them are only close to ties
    Decimal64.fromDouble((x.toDouble + Math.nextUp(x).toDouble) * 0.5)
  }
  private val conversions: Seq[(String, LongSupplier)] = Seq(
    ("fromDouble", () => sum(i => Decimal64.toUnderlying(Decimal64.fromDouble(doubles(i))))),
    ("fromDouble with RoundingMode.UP", () => sum(i => Decimal64.toUnderlying(Decimal64.fromDouble(doubles(i), RoundingMode.UP)))),
    ("fromDoubleLiteral", () => sum(i => Decimal64.toUnderlying(Decimal64.fromDoubleLiteral(doubles(i))))),
    ("fromFloat", () => sum(i => Decimal64.toUnderlying(Decimal64.fromFloat(floats(i))))),
    ("fromFloat with RoundingMode.UP", () => sum(i => Decimal64.toUnderlying(Decimal64.fromFloat(floats(i), RoundingMode.UP)))),
    ("fromFloatLiteral", () => sum(i => Decimal64.toUnderlying(Decimal64.fromFloatLiteral(floats(i))))),
    ("toDouble", () => sum(i => java.lang.Double.doubleToRawLongBits(numbers(i).toDouble))),
    ("toFloat", () => sum(i => java.lang.Float.floatToRawIntBits(numbers(i).toFloat).toLong)),
    ("toFloat for ties", () => sum(i => java.lang.Float.floatToRawIntBits(ties(i).toFloat).toLong)))

  def names: Seq[String] = conversions.map(_._1)

  def checksums: Seq[Long] = conversions.map(_._2.getAsLong)

  def main(args: Array[String]): Unit = {
    val threads = ManagementFactory.getThreadMXBean.asInstanceOf[com.sun.management.ThreadMXBean]
    val id = Thread.currentThread.getId
    conversions.foreach { case (name, f) =>
      val checksum = f.getAsLong
      var allocated = Long.MaxValue // the minimum, because linkage allocates once
      var i = 0
      while (i < 5) {
        val before = threads.getThreadAllocatedBytes(id)
        if (f.getAsLong != checksum) sys.error("unstable results")
        allocated = Math.min(allocated, threads.getThreadAllocatedBytes(id) - before)
        i += 1
      }
      println(s"$name: checksum=$checksum allocated=$allocated")
    }
  }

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
