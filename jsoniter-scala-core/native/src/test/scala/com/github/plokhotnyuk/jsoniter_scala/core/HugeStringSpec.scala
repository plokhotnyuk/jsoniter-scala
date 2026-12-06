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

// Tests of raw memory access to chars of strings at indexes that are greater than 2^30, where offsets of chars in bytes
// overflow `Int`. Parsing of such strings is not tested, because indexing of char arrays, `System.arraycopy`, and
// `String.equals` of Scala Native 0.5.13 have the same overflow
class HugeStringSpec extends AnyWordSpec with Matchers {
  private[this] val stringCodec: JsonValueCodec[String] = new JsonValueCodec[String] {
    def decodeValue(in: JsonReader, default: String): String = in.readString(default)

    def encodeValue(x: String, out: JsonWriter): Unit = out.writeVal(x)

    def nullValue: String = null
  }

  private[this] val hugeLen = (1 << 30) + 100

  // Huge strings require a few GiB of memory, so tests are canceled when there is not enough of available memory, or
  // when running on CI, where other test tasks are executed concurrently by sbt and can consume the available memory
  // after the check, that ends up with swapping and hanging of builds
  private[this] def assumeAvailableMemory(gibs: Int): Unit = {
    assume(!sys.env.contains("CI"), "huge strings are not tested on CI")
    val availableKiBs =
      try {
        val src = Source.fromFile("/proc/meminfo")
        try src.getLines().collectFirst { case l if l.startsWith("MemAvailable:") => l.split("\\s+")(1).toLong }
        finally src.close()
      } catch {
        case _: Throwable => None
      }
    assume(availableKiBs.exists(_ >= (gibs.toLong << 20)), s"at least $gibs GiB of available memory is required")
  }

  // A string of `hugeLen` chars without copying of the char array by `StringBuilder.toString`: 'a' chars before the
  // index 2^30 and 'b' chars starting from it, shared by all tests to don't allocate it more than once
  private[this] lazy val hugeString: String = {
    val sb = new java.lang.StringBuilder(hugeLen)
    val chunk = "a" * 65536
    var i = 0
    while (i < (1 << 30)) {
      sb.append(chunk)
      i += 65536
    }
    while (i < hugeLen) {
      sb.append('b')
      i += 1
    }
    sb.toString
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
    "write chars of strings at indexes that are greater than 2^30" in {
      assumeAvailableMemory(6)
      val s = hugeString
      val buf = new Array[Byte](hugeLen + 2)
      writeToSubArray(s, buf, 0, buf.length)(stringCodec) shouldBe buf.length
      buf(0) shouldBe '"'
      buf(1) shouldBe 'a'
      buf((1 << 30) + 1) shouldBe 'b'
      buf(hugeLen) shouldBe 'b'
      buf(hugeLen + 1) shouldBe '"'
      new String(buf, (1 << 30) - 3, 8, UTF_8) shouldBe "aaaabbbb"
    }
    "write substrings with offsets that are greater than 2^30" in {
      assumeAvailableMemory(4)
      val s = hugeString
      writeToString(s.substring(1 << 30))(stringCodec) shouldBe "\"" + "b" * 100 + "\""
      writeToString(s.substring((1 << 30) - 4, (1 << 30) + 4))(stringCodec) shouldBe "\"aaaabbbb\""
      writeToString(s.substring((1 << 30) + 5, (1 << 30) + 6))(stringCodec) shouldBe "\"b\""
    }
    "write strings to output streams after flushing of buffers at indexes of chars that are greater than 2^31 - buffer size" in {
      assumeAvailableMemory(6)
      val out = new CheckingOutputStream
      writeToStream(hugeString, out, WriterConfig.withPreferredBufSize((1 << 30) + 100))(stringCodec)
      out.count shouldBe hugeLen + 2L
      out.first shouldBe '"'
      new String(out.last, UTF_8) shouldBe "bbbbbbb\""
    }
  }
}
