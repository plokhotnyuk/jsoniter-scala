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
import com.github.plokhotnyuk.jsoniter_scala.opt._
import java.lang.management.ManagementFactory
import java.time.Instant
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec

/** Checks what docs of the site tell about allocated memory. */
class AllocationsSpec extends AnyWordSpec with Matchers {
  private type Side = "buy" | "sell"

  private val count = 1000
  private val threads = ManagementFactory.getThreadMXBean.asInstanceOf[com.sun.management.ThreadMXBean]

  // The minimum of many rounds skips allocations of class loading and of the first calls. Results aren't used to not box them
  private def allocated(f: => Unit): Long = (1 to 100).foldLeft(Long.MaxValue) { (min, _) =>
    val before = threads.getCurrentThreadAllocatedBytes
    f
    Math.min(min, threads.getCurrentThreadAllocatedBytes - before)
  }

  private def allocatedInNewThread(newThread: Runnable => Thread)(f: => Any): Long = {
    f // skips allocations of class loading
    var bytes = 0L
    val thread = newThread { () =>
      val before = threads.getCurrentThreadAllocatedBytes
      f
      bytes = threads.getCurrentThreadAllocatedBytes - before
    }
    thread.start()
    thread.join()
    bytes
  }

  private def array(f: Int => String): Array[Byte] = (1 to count).map(f).mkString("[", ",", "]").getBytes

  "Docs" should {
    "tell the truth about buffers of new threads" in { // how-tos/performance.md
      final case class ShortTrade(i: Int, t: Long)

      given JsonValueCodec[ShortTrade] = JsonCodecMaker.make
      val json = """{"i":42,"t":1798720245123}""".getBytes
      val trade = readFromArray[ShortTrade](json)
      val newThread = (f: Runnable) => new Thread(f)
      allocatedInNewThread(newThread)(readFromArray[ShortTrade](json)) should (be >= 36000L and be <= 44000L)
      allocatedInNewThread(newThread)(writeToArray(trade)) should (be >= 32000L and be <= 36000L)
      allocatedInNewThread(newThread)(readFromArrayReentrant[ShortTrade](json)) should be < 4000L
      allocatedInNewThread(newThread)(writeToArrayReentrant(trade)) should be < 4000L
    }
    "tell the truth about types that allocate less" in { // how-tos/performance.md, reference/opt.md
      val ints = array(i => (i + 1000).toString)
      val unions = allocated(readFromArray[Array[Int | Null]](ints)(using JsonCodecMaker.make))
      unions should be < allocated(readFromArray[Array[Option[Int]]](ints)(using JsonCodecMaker.make))
      unions should be > allocated(readFromArray[Array[Opt[Int]]](ints)(using JsonCodecMaker.make))
      val sides = array(i => if ((i & 1) == 0) "\"buy\"" else "\"sell\"")
      allocated(readFromArray[Array[Side]](sides)(using JsonCodecMaker.make)) should be < 16000L // growing arrays of references only
      allocated(readFromArray[Array[String]](sides)(using JsonCodecMaker.make)) should be > 40000L
    }
    "tell the truth about writing of timestamps" in { // how-tos/timestamps.md
      given JsonValueCodec[Instant] = new JsonValueCodec[Instant] {
        def decodeValue(in: JsonReader, default: Instant): Instant = default

        def encodeValue(x: Instant, out: JsonWriter): Unit = out.writeTimestampVal(x.getEpochSecond, x.getNano)

        def nullValue: Instant = null
      }
      val time = Instant.ofEpochSecond(1798720245L, 123456000)
      val buf = new Array[Byte](64)
      new String(buf, 0, writeToSubArray(time, buf, 0, 64)) shouldBe "1798720245.123456"
      allocated(writeToSubArray(time, buf, 0, 64)) shouldBe 0L
    }
    "tell the truth about optional decimal numbers in derived codecs" in { // reference/decimal64.md, reference/opt.md
      given JsonValueCodec[Array[Opt[Decimal64]]] = JsonCodecMaker.make
      val json = array(i => if ((i & 1) == 0) "null" else s"$i.25")
      val numbers = readFromArray[Array[Opt[Decimal64]]](json)
      val buf = new Array[Byte](32768)
      numbers.asInstanceOf[Any].getClass shouldBe classOf[Array[Long]]
      new String(buf, 0, writeToSubArray(numbers, buf, 0, buf.length)) shouldBe new String(json)
      allocated(writeToSubArray(numbers, buf, 0, buf.length)) shouldBe 0L
      allocated(readFromArray[Array[Opt[Decimal64]]](json)) should be < 32768L // growing arrays of `Long` values only
    }
    "tell the truth about totals of collections" in { // project/known-issues.md
      val amounts = List.tabulate(count)(i => Decimal64.fromInt(i).as["USD"])
      val total = allocated(amounts.total)
      total should be < 100L // the iterator, boxed sums would take 16 KB or more
      allocated(amounts.toArray.total) should be > total
      val array = amounts.toArray
      allocated(array.total) shouldBe 0L
    }
  }
}
