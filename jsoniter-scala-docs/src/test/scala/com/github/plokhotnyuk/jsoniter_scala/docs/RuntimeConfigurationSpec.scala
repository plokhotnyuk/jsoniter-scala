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
import com.github.plokhotnyuk.jsoniter_scala.macros._
import java.io.{ByteArrayInputStream, ByteArrayOutputStream}
import java.nio.ByteBuffer

/** Checks claims of `reference/runtime-configuration.md` and of sections about buffers in `how-tos/performance.md`. */
class RuntimeConfigurationSpec extends DocsSpec {
  private case class Raw(bytes: Array[Byte])

  private given ints: JsonValueCodec[List[Int]] = JsonCodecMaker.make
  private given strings: JsonValueCodec[String] = JsonCodecMaker.make
  private given raw: JsonValueCodec[Raw] = new JsonValueCodec[Raw] {
    def decodeValue(in: JsonReader, default: Raw): Raw = Raw(in.readRawValAsBytes())

    def encodeValue(x: Raw, out: JsonWriter): Unit = out.writeRawVal(x.bytes)

    def nullValue: Raw = null
  }

  private def isAccepted(f: => Any): Boolean =
    try f != null
    catch {
      case _: IllegalArgumentException => false
    }

  private def direct(bytes: Array[Byte]): ByteBuffer = ByteBuffer.allocateDirect(bytes.length).put(bytes).flip()

  "Docs of the runtime configuration" should {
    "have exact ranges of options" in {
      isAccepted(ReaderConfig.withHexDumpSize(1)) shouldBe true
      isAccepted(ReaderConfig.withHexDumpSize(0)) shouldBe false
      isAccepted(ReaderConfig.withPreferredBufSize(12)) shouldBe true
      isAccepted(ReaderConfig.withPreferredBufSize(11)) shouldBe false
      isAccepted(ReaderConfig.withMaxBufSize(2147483645)) shouldBe true
      isAccepted(ReaderConfig.withMaxBufSize(2147483646)) shouldBe false
      isAccepted(ReaderConfig.withPreferredCharBufSize(0)) shouldBe true
      isAccepted(ReaderConfig.withPreferredCharBufSize(-1)) shouldBe false
      isAccepted(ReaderConfig.withMaxCharBufSize(2147483645)) shouldBe true
      isAccepted(ReaderConfig.withMaxCharBufSize(2147483646)) shouldBe false
      isAccepted(WriterConfig.withIndentionStep(0)) shouldBe true
      isAccepted(WriterConfig.withIndentionStep(-1)) shouldBe false
      isAccepted(WriterConfig.withPreferredBufSize(1)) shouldBe true
      isAccepted(WriterConfig.withPreferredBufSize(0)) shouldBe false
      // maximum sizes can't be less than preferred ones
      isAccepted(ReaderConfig.withMaxBufSize(32767)) shouldBe false
      isAccepted(ReaderConfig.withPreferredBufSize(100).withMaxBufSize(100)) shouldBe true
      isAccepted(ReaderConfig.withMaxCharBufSize(4095)) shouldBe false
      isAccepted(ReaderConfig.withPreferredCharBufSize(100).withMaxCharBufSize(100)) shouldBe true
    }
    "tell the truth about errors" in {
      val json = "[" + "1," * 200 + "x]"

      def error(config: ReaderConfig): JsonReaderException = intercept[JsonReaderException](readFromString[List[Int]](json, config))

      def dumpedLines(config: ReaderConfig): Int = error(config).getMessage.split('\n').count(_.matches("\\| [0-9a-f]{8} \\|.*"))

      dumpedLines(shortErrors) shouldBe 0
      dumpedLines(ReaderConfig) shouldBe 3 // the line with the error is the last but one of the input
      val middle = "[" + "1," * 200 + "x" + ",1" * 200 + "]"
      intercept[JsonReaderException](readFromString[List[Int]](middle)).getMessage
        .split('\n').count(_.matches("\\| [0-9a-f]{8} \\|.*")) shouldBe 5
      intercept[JsonReaderException](readFromString[List[Int]](middle, ReaderConfig.withHexDumpSize(1))).getMessage
        .split('\n').count(_.matches("\\| [0-9a-f]{8} \\|.*")) shouldBe 3
      error(ReaderConfig).getStackTrace shouldBe empty
      error(ReaderConfig.withThrowReaderExceptionWithStackTrace(true)).getStackTrace should not be empty
      intercept[JsonWriterException](writeToString("\ud800")).getStackTrace shouldBe empty
      intercept[JsonWriterException](writeToString("\ud800", WriterConfig.withThrowWriterExceptionWithStackTrace(true)))
        .getStackTrace should not be empty
    }
    "tell the truth about the end of input" in {
      isParsed[List[Int]](" [1] \n\t\r ") shouldBe true
      isParsed[List[Int]]("[1] [2]") shouldBe false
      isParsed[List[Int]]("[1],") shouldBe false
      readFromString[List[Int]]("[1] [2]", ReaderConfig.withCheckForEndOfInput(false)) shouldBe List(1)
    }
    "tell the truth about maximum sizes of buffers" in {
      val small = ReaderConfig.withPreferredBufSize(64).withMaxBufSize(64).withPreferredCharBufSize(64).withMaxCharBufSize(64)
      val value = ("[" + "1," * 100 + "1]").getBytes
      parseError(readFromStream[Raw](new ByteArrayInputStream(value), small)) shouldBe "too long part of input exceeded 'maxBufSize'"
      parseError(readFromByteBuffer[Raw](direct(value), small)) shouldBe "too long part of input exceeded 'maxBufSize'"
      readFromArray[Raw](value, small).bytes.length shouldBe value.length
      readFromByteBuffer[Raw](ByteBuffer.wrap(value), small).bytes.length shouldBe value.length
      readFromStream[List[Int]](new ByteArrayInputStream(value), small).size shouldBe 101 // is read by parts
      for (c <- Seq("x", "é", "\\n")) withClue(c) {
        readFromString[String]("\"" + c * 62 + "\"", small).length shouldBe 62
        parseError(readFromString[String]("\"" + c * 64 + "\"", small)) shouldBe "too long string exceeded 'maxCharBufSize'"
      }
    }
    "tell the truth about sizes of buffers for writing" in {
      val xs = List.fill(50000)(1) // 100 KB
      val large = WriterConfig.withPreferredBufSize(128 * 1024)
      // passed arrays and heap byte buffers are used directly
      val buf = new Array[Byte](128 * 1024)
      allocated(writeToSubArrayReentrant(xs, buf, 0, buf.length, large)) should be < 4000L
      allocated(writeToByteBufferReentrant(xs, ByteBuffer.wrap(buf), large)) should be < 4000L
      allocated(writeToByteBufferReentrant(xs, ByteBuffer.allocateDirect(buf.length), large)) should be > 128 * 1024L
      // streams are written by parts
      val out = new ByteArrayOutputStream(128 * 1024)
      allocated(writeToStreamReentrant(xs, { out.reset(); out })) should be < 40000L
    }
    "tell the truth about sizes of buffers for reading" in {
      val json = ("[" + "1," * 100000 + "1]").getBytes // 200 KB
      val config = ReaderConfig.withPreferredBufSize(256 * 1024)
      val ints = 100001 * 24L
      allocated(readFromArrayReentrant[List[Int]](json)) should be < ints + 16000
      allocated(readFromStreamReentrant[List[Int]](new ByteArrayInputStream(json))) should be < ints + 48000 // isn't grown
      allocated(readFromStreamReentrant[List[Int]](new ByteArrayInputStream(json), config)) should be > ints + 256 * 1024
      // long non-ASCII strings that are not fully loaded grow the buffer for chars, and ASCII ones don't use it
      val bytes = ("\"" + "é" * 20000 + "\"").getBytes("UTF-8") // 40 KB, larger than the default buffer of 32 KB
      val ascii = ("\"" + "x" * 20000 + "\"").getBytes("UTF-8")
      allocated(readFromArrayReentrant[String](ascii)) should be < 40000L
      allocated(readFromStreamReentrant[String](new ByteArrayInputStream(bytes),
        ReaderConfig.withPreferredCharBufSize(32768))) should
        be < allocated(readFromStreamReentrant[String](new ByteArrayInputStream(bytes)))
      // on JVMs fully loaded non-ASCII strings are decoded without the buffer for chars
      allocated(readFromArrayReentrant[String](bytes)) should
        be < allocated(readFromArrayReentrant[String](bytes, ReaderConfig.withPreferredCharBufSize(32768)))
    }
    "tell the truth about buffers after large messages" in {
      val xs = List.fill(50000)(1)
      writeToArray(List(1))
      // without changing of the preferred size the grown buffer is replaced after each call
      allocated(writeToArray(xs)) should be > 300 * 1024L
      allocated(writeToArray(xs, WriterConfig.withPreferredBufSize(128 * 1024))) should be < 104 * 1024L // the result only
      // threads hold larger buffers after writing of large messages only
      allocatedInNewThread(writeToArray(List(1), WriterConfig.withPreferredBufSize(128 * 1024))) should be < 40 * 1024L
    }
  }
}
