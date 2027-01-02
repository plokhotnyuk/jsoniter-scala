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

// Tests of writing huge strings to output streams, and of parsing and writing strings near the maximum size of arrays,
// where indexes of chars and positions in buffers overflow `Int` when they are summed up
class HugeStringSpec extends AnyWordSpec with Matchers {
  private[this] val stringCodec: JsonValueCodec[String] = new JsonValueCodec[String] {
    def decodeValue(in: JsonReader, default: String): String = in.readString(default)

    def encodeValue(x: String, out: JsonWriter): Unit = out.writeVal(x)

    def nullValue: String = null
  }

  private[this] val hugeLen = (1 << 30) + 100
  private[this] val maxSize = 2147483645 // the maximum size of arrays for all JVMs

  // Writes the provided number of spaces and commas before the string, to don't allocate strings of the same size
  private[this] def prefixedStringCodec(prefixLen: Int): JsonValueCodec[String] = new JsonValueCodec[String] {
    def decodeValue(in: JsonReader, default: String): String = in.readString(default)

    def encodeValue(x: String, out: JsonWriter): Unit = {
      val chunk = Array.fill[Byte](1 << 24)(' ')
      var n = prefixLen
      while (n > 0) {
        val len = Math.min(n - 1, chunk.length)
        out.writeRawVal(java.util.Arrays.copyOf(chunk, len))
        n -= len + 1 // a comma is written before the next value
      }
      out.writeVal(x)
    }

    def nullValue: String = null
  }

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
    "write strings that end near the maximum size of the output" in {
      assumeAvailableMemory(5)

      def check(s: String, json: String, size: Int): Unit = withClue(s"${json.length} chars, $size bytes: ") {
        val suffix = json.getBytes(UTF_8)
        val bs = writeToArrayReentrant(s)(prefixedStringCodec(size - suffix.length))
        bs.length shouldBe size
        java.util.Arrays.equals(java.util.Arrays.copyOfRange(bs, size - suffix.length, size), suffix) shouldBe true
      }

      val s = "a" * 20
      check("\n" + s, "\"\\n" + s + "\"", maxSize)
      check("\u0436" * 20, "\"" + "\u0436" * 20 + "\"", maxSize - 7)
      check("\u0436" + s, "\"\u0436" + s + "\"", maxSize)
    }
  }
  "JsonReader.readString" should {
    "parse strings that end near the maximum size of the input" in {
      assumeAvailableMemory(3)
      val buf = new Array[Byte](maxSize)

      def read(json: String, to: Int): String = {
        val bs = json.getBytes(UTF_8)
        System.arraycopy(bs, 0, buf, to - bs.length, bs.length)
        readFromSubArrayReentrant(buf, to - bs.length, to)(stringCodec)
      }

      (maxSize - 8 to maxSize).foreach { to =>
        (0 to 17).foreach { n =>
          val s = "abcdefghijklmnopq".take(n)
          withClue(s"$n chars, up to $to: ") {
            read("\"" + s + "\"", to) shouldBe s
            read("\"" + s + "\\n\"", to) shouldBe s + "\n"
            read("\"" + s + "\\u0436\"", to) shouldBe s + "\u0436"
            read("\"" + s + "\u00e9\"", to) shouldBe s + "\u00e9"
            read("\"" + s + "\u0436\"", to) shouldBe s + "\u0436"
            Seq("", "\\", "\\u", "\\u0", "\\u043").foreach { end =>
              withClue(s"truncated after '$end': ")(intercept[JsonReaderException](read("\"" + s + end, to)))
            }
          }
        }
      }
    }
  }
}
