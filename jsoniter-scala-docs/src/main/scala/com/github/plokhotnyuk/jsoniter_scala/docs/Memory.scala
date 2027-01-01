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
import java.util.UUID
import scala.collection.immutable.BitSet
import scala.collection.mutable

/**
  * A table with bytes that are allocated when the same JSON is parsed to different types. They are measured during the
  * build, which fails if the recommended type doesn't allocate less.
  */
object Memory {
  enum Side extends java.lang.Enum[Side]:
    case Buy, Sell

  private val count = 1000
  private val threads = ManagementFactory.getThreadMXBean.asInstanceOf[com.sun.management.ThreadMXBean]

  def table: String = {
    val ints = array(i => (i + 1000).toString)
    val intMap = (1 to count).map(i => s"\"${i + 1000}\":$i").mkString("{", ",", "}").getBytes
    val decimals = array(i => s"${i + 100}.25")
    val sides = array(i => if ((i & 1) == 0) "\"Buy\"" else "\"Sell\"")
    val uuids = array(i => s"\"${new UUID(i, i)}\"")
    Seq(
      row("List[Int]", allocated[List[Int]](ints)(using JsonCodecMaker.make),
        "Array[Int]`, `IArray[Int]`, or `ArraySeq[Int]", allocated[IArray[Int]](ints)(using JsonCodecMaker.make)),
      row("Set[Int]", allocated[Set[Int]](array(_.toString))(using JsonCodecMaker.make),
        "BitSet", allocated[BitSet](array(_.toString))(using JsonCodecMaker.make)),
      row("Map[Long, Int]", allocated[Map[Long, Int]](intMap)(using JsonCodecMaker.make),
        "mutable.LongMap[Int]", allocated[mutable.LongMap[Int]](intMap)(using JsonCodecMaker.make)),
      row("Array[BigDecimal]", allocated[Array[BigDecimal]](decimals)(using JsonCodecMaker.make),
        "Array[Decimal64]", allocated[Array[Decimal64]](decimals)(using JsonCodecMaker.make)),
      row("Array[Option[Int]]", allocated[Array[Option[Int]]](ints)(using JsonCodecMaker.make),
        "Array[Opt[Int]]", allocated[Array[Opt[Int]]](ints)(using JsonCodecMaker.make)),
      row("Array[String]` for names", allocated[Array[String]](sides)(using JsonCodecMaker.make),
        "Array[Side]` with an enum", allocated[Array[Side]](sides)(using JsonCodecMaker.make)),
      row("Array[String]` for UUIDs", allocated[Array[String]](uuids)(using JsonCodecMaker.make),
        "Array[UUID]", allocated[Array[UUID]](uuids)(using JsonCodecMaker.make))
    ).mkString("| Instead of | Allocates | Use | Allocates |\n|---|---|---|---|\n", "\n", "")
  }

  private def array(f: Int => String): Array[Byte] = (1 to count).map(f).mkString("[", ",", "]").getBytes

  // The minimum of many rounds skips allocations of class loading and of the first calls
  private def allocated[A](json: Array[Byte])(using codec: JsonValueCodec[A]): Long =
    (1 to 100).foldLeft(Long.MaxValue) { (min, _) =>
      val before = threads.getCurrentThreadAllocatedBytes
      readFromArray[A](json)
      Math.min(min, threads.getCurrentThreadAllocatedBytes - before)
    }

  private def row(slow: String, slowBytes: Long, fast: String, fastBytes: Long): String = {
    if (fastBytes >= slowBytes) throw new IllegalStateException(s"$fast allocates $fastBytes bytes, and $slow $slowBytes")
    s"| ${code(slow)} | ${size(slowBytes)} | ${code(fast)} | ${size(fastBytes)} |"
  }

  // A note can follow the type after the closing backtick
  private def code(s: String): String = if (s.count(_ == '`') % 2 == 0) s"`$s`" else s"`$s"

  private def size(bytes: Long): String = if (bytes < 1000) "less than 1 KB" else s"${(bytes + 500) / 1000} KB"
}
