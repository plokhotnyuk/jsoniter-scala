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

package com.github.plokhotnyuk.jsoniter_scala.docs

import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.decimal64._
import com.github.plokhotnyuk.jsoniter_scala.macros._
import java.io.InputStream
import java.nio.charset.StandardCharsets.UTF_8
import java.nio.file.Paths
import scala.collection.immutable.ArraySeq

object PerformanceSpec {
  case class Arrays(xs: Array[Int])

  case class Sequences(xs: ArraySeq[Int])

  case class Point(x: Double, y: Double)

  enum Glucose {
    case Reading(value: Decimal64)
  }
}

/** Prints if internal bytes of strings are read directly, and if strings are created without copying. */
object StringAccess {
  def main(args: Array[String]): Unit = {
    val access = Class.forName("com.github.plokhotnyuk.jsoniter_scala.core.PlatformAccess")
    println(Seq("STRING_BYTES_ENABLED", "NEW_STRING_ENABLED").map { name =>
      val field = access.getDeclaredField(name)
      field.setAccessible(true)
      field.getBoolean(null)
    }.mkString(" "))
  }
}

/** Checks claims of `how-tos/performance.md`, `how-tos/select-by-units.md`, and `tutorials/streams.md`. */
class PerformanceSpec extends DocsSpec {
  import PerformanceSpec._

  // The beginning of endless input, that counts taken bytes
  private class Endless(prefix: String, value: String) extends InputStream {
    private val bytes = value.getBytes
    private val start = prefix.getBytes
    var count = 0L

    def read(): Int = {
      val b = if (count < start.length) start(count.toInt) else bytes(((count - start.length) % bytes.length).toInt)
      count += 1
      b
    }

    override def read(bs: Array[Byte], from: Int, len: Int): Int = {
      var i = 0
      while (i < len) {
        bs(from + i) = read().toByte
        i += 1
      }
      len
    }
  }

  "Docs of performance" should {
    "tell the truth about comparing of arrays" in {
      Arrays(Array(1)) == Arrays(Array(1)) shouldBe false
      Sequences(ArraySeq(1)) == Sequences(ArraySeq(1)) shouldBe true
      IArray(1) == IArray(1) shouldBe false
    }
    "tell the truth about sizes of numbers in Base64" in {
      def perNumber(bytes: Int): Double = (bytes * 1000 + 2) / 3 * 4 / 1000.0

      perNumber(4) shouldBe 5.3 +- 0.05
      perNumber(8) shouldBe 10.7 +- 0.05
    }
    "tell the truth about stopping early" in {
      given points: JsonValueCodec[Point] = JsonCodecMaker.make
      for ((prefix, scan) <- Seq[(String, (InputStream, Point => Boolean) => Unit)](
        ("", (in, f) => scanJsonValuesFromStream[Point](in)(f)),
        ("[", (in, f) => scanJsonArrayFromStream[Point](in)(f))
      )) {
        val in = new Endless(prefix, """{"x":1,"y":2}""" + (if (prefix.isEmpty) " " else ","))
        var count = 0
        scan(in, { _ => count += 1; count < 10 })
        count shouldBe 10
        in.count should be <= 32768L // the rest isn't read
      }
      // values of endless input are handled with the same memory
      var count = 0
      allocated {
        val in = new Endless("", """{"x":1,"y":2} """)
        count = 0
        scanJsonValuesFromStreamReentrant[Point](in) { _ => count += 1; count < 10000 }
      } should be < 10000 * 32 + 50000L // parsed values and the buffers
    }
    "tell the truth about wrappers of numbers" in {
      val numbers = Array.tabulate(1000)(i => Decimal64.fromInt(i).as["mg/dL"])
      var sum = Decimal64.Zero.as["mg/dL"]
      allocated {
        sum = Decimal64.Zero.as["mg/dL"]
        var i = 0
        while (i < numbers.length) {
          sum += numbers(i)
          i += 1
        }
      } should be < 100L
      numbers.asInstanceOf[Any].getClass shouldBe classOf[Array[Long]]
      allocated(numbers.map(x => Glucose.Reading(x.toDecimal64))) should be > 16000L
    }
    "tell the truth about direct access to strings" in {
      def run(options: String*): (String, String) = { // results and warnings
        val command = Paths.get(System.getProperty("java.home"), "bin", "java").toString +: options :+ "-cp" :+
          System.getProperty("java.class.path") :+ StringAccess.getClass.getName.stripSuffix("$")
        val process = new ProcessBuilder(command*).start()
        val output = new String(process.getInputStream.readAllBytes, UTF_8).trim
        (output, new String(process.getErrorStream.readAllBytes, UTF_8).trim)
      }

      val opens = "--add-opens=java.base/java.lang=ALL-UNNAMED"
      run()._1 shouldBe "true true"
      run("-XX:-CompactStrings")._1 shouldBe "true false"
      run(opens) shouldBe ("true true", "")
      if (Runtime.version.feature >= 24) { // the option was added in JDK 23, and warnings are printed by default since JDK 24
        run()._2 should include("sun.misc.Unsafe")
        run("--sun-misc-unsafe-memory-access=allow") shouldBe ("true true", "")
        run("--sun-misc-unsafe-memory-access=deny")._1 shouldBe "false false"
        run("--sun-misc-unsafe-memory-access=deny", opens) shouldBe ("true true", "")
      }
    }
  }
}
