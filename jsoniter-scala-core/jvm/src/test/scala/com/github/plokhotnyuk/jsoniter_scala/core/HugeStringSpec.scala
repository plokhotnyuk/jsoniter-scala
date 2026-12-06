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

package com.github.plokhotnyuk.jsoniter_scala.core

import java.nio.charset.StandardCharsets.UTF_8
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import scala.io.Source

// Tests of writing huge strings to output streams, where indexes of chars and positions in buffers overflow `Int` when
// they are summed up
class HugeStringSpec extends AnyWordSpec with Matchers {
  private[this] val stringCodec: JsonValueCodec[String] = new JsonValueCodec[String] {
    def decodeValue(in: JsonReader, default: String): String = in.readString(default)

    def encodeValue(x: String, out: JsonWriter): Unit = out.writeVal(x)

    def nullValue: String = null
  }

  private[this] val hugeLen = (1 << 30) + 100

  // Huge strings require a few GiB of heap, so tests are canceled when there is not enough of max memory for the JVM,
  // or when running on CI, where other test tasks are executed concurrently by sbt and can consume the available memory
  private[this] def assumeAvailableMemory(gibs: Int): Unit = {
    assume(!sys.env.contains("CI"), "huge strings are not tested on CI")
    assume(Runtime.getRuntime.maxMemory >= (gibs.toLong << 30), s"at least $gibs GiB of max heap is required")
    val availableKiBs =
      try {
        val src = Source.fromFile("/proc/meminfo")
        try src.getLines().collectFirst { case l if l.startsWith("MemAvailable:") => l.split("\\s+")(1).toLong }
        finally src.close()
      } catch {
        case _: Throwable => None
      }
    assume(availableKiBs.forall(_ >= (gibs.toLong << 20)), s"at least $gibs GiB of available memory is required")
  }

  // An output stream that counts written bytes and keeps the first and last of them, and fails on too many writes
  // instead of hanging when no bytes are written after flushing
  private[this] class CheckingOutputStream extends java.io.OutputStream {
    var count = 0L
    var first: Byte = 0
    val last = new Array[Byte](8)
    private[this] var writes = 0

    override def write(b: Int): Unit = write(Array(b.toByte), 0, 1)

    override def write(bs: Array[Byte], off: Int, len: Int): Unit = {
      writes += 1
      if (writes > 1000) throw new IllegalStateException("too many writes")
      if (count == 0 && len > 0) first = bs(off)
      val n = Math.min(len, 8)
      System.arraycopy(last, n, last, 0, 8 - n)
      System.arraycopy(bs, off + len - n, last, 8 - n, n)
      count += len
    }
  }

  "JsonWriter.writeVal for strings" should {
    "write strings to output streams after flushing of buffers at indexes of chars that are greater than 2^31 - buffer size" in {
      assumeAvailableMemory(5)
      val out = new CheckingOutputStream
      writeToStream("a".repeat(1 << 30) + "b".repeat(100), out, WriterConfig.withPreferredBufSize((1 << 30) + 100))(stringCodec)
      out.count shouldBe hugeLen + 2L
      out.first shouldBe '"'
      new String(out.last, UTF_8) shouldBe "bbbbbbb\""
    }
  }
}
