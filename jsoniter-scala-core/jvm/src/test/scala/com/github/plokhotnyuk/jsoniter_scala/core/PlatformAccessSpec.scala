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

import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import java.io.{ByteArrayInputStream, ByteArrayOutputStream, File}
import java.nio.ByteBuffer
import java.nio.file.Paths
import java.util.Arrays
import scala.io.Source

class PlatformAccessSpec extends AnyWordSpec with Matchers {
  "PlatformAccess" should {
    "have access to internal bytes of strings" in {
      PlatformAccess.STRING_BYTES_ENABLED shouldBe true
      PlatformAccess.stringBytes("abc").toList shouldBe List[Byte](97, 98, 99)
      PlatformAccess.NEW_STRING_ENABLED shouldBe true
      PlatformAccess.newString(Array[Byte](97, 98, 99), 0) shouldBe "abc"
      PlatformAccess.newString(Array[Byte](4, 4, 97, 0), 1) shouldBe "\u0404a"
    }
    "never mutate or expose internal bytes of strings" in {
      import PlatformAccessApp.stringCodec

      val smallReaderConfig = ReaderConfig.withPreferredBufSize(20)
      val configs = Seq(WriterConfig, WriterConfig.withEscapeUnicode(true), WriterConfig.withPreferredBufSize(20))
      for {
        config <- configs
        n <- 0 to 40
        s <- Seq("", "\"", "\n", "ó", "Є", "中", "\ud83d\ude00")
      } {
        val chars = ("a" * n + s + "b" * (40 - n) + s).toCharArray
        val x = new String(chars)
        val internalBytes = PlatformAccess.stringBytes(x)
        val expectedBytes = internalBytes.clone()
        val out = new ByteArrayOutputStream
        writeToStream(x, out, config)(PlatformAccessApp.codec)
        val json = writeToArray(x, config)(stringCodec)
        val buf = new Array[Byte](json.length + 100)
        writeToSubArray(x, buf, 0, buf.length, config)(stringCodec)
        writeToByteBuffer(x, ByteBuffer.wrap(buf), config)(stringCodec)
        val parsed = Seq(readFromArray(json)(stringCodec), readFromStream(new ByteArrayInputStream(json), smallReaderConfig)(stringCodec))
        val arrays = Seq(json, buf, out.toByteArray)
        arrays.foreach(Arrays.fill(_, 63: Byte)) // results and input are owned by the user, so they can be overwritten
        for (ch <- Seq("?", "\\n", "\\u0404"); readerConfig <- Seq(ReaderConfig, smallReaderConfig)) { // reuse the pooled reader and writer
          val y = readFromStream(new ByteArrayInputStream(("\"" + ch * x.length + "\"").getBytes("UTF-8")), readerConfig)(stringCodec)
          writeToArray(y)(stringCodec)
        }
        PlatformAccess.stringBytes(x) should be theSameInstanceAs internalBytes
        internalBytes.toList shouldBe expectedBytes.toList
        parsed.foreach(_.toCharArray.toList shouldBe chars.toList)
        (arrays ++ (x +: parsed).map(PlatformAccess.stringBytes)).combinations(2).foreach(as => as.head should not be theSameInstanceAs(as.last))
      }
    }
    "not change serialization and parsing when the access is denied or compact strings are turned off" in {
      val expected = PlatformAccessApp.hash()
      runInNewJVM("--limit-modules=java.base") shouldBe s"false $expected"
      runInNewJVM("-XX:-CompactStrings") shouldBe s"true $expected"
    }
  }

  private[this] def runInNewJVM(option: String): String = {
    val classPath = (Seq(classOf[JsonWriter], PlatformAccessApp.getClass, classOf[List[_]]) ++
      (try Seq(Class.forName("scala.runtime.Scala3RunTime")) catch { case _: ClassNotFoundException => Nil }))
      .map(c => Paths.get(c.getProtectionDomain.getCodeSource.getLocation.toURI).toString).distinct.mkString(File.pathSeparator)
    val java = Paths.get(System.getProperty("java.home"), "bin", "java").toString
    val process = new ProcessBuilder(java, option, "-cp", classPath, "com.github.plokhotnyuk.jsoniter_scala.core.PlatformAccessApp")
      .redirectError(ProcessBuilder.Redirect.DISCARD).start()
    val output = Source.fromInputStream(process.getInputStream).mkString.trim
    process.waitFor()
    output
  }
}

// Is a separate object to be started without ScalaTest in the class path
object PlatformAccessApp {
  def main(args: Array[String]): Unit = println(s"${PlatformAccess.STRING_BYTES_ENABLED} ${hash()}")

  val codec: JsonValueCodec[String] = new JsonValueCodec[String] {
    def decodeValue(in: JsonReader, default: String): String = {
      in.nextToken()
      val key = in.readKeyAsString()
      val value = in.readString(null)
      in.nextToken()
      val isMatched = in.readKeyAsCharBufOrNonEscapedAsciiMatch("x" * key.length) < 0
      val value2 = in.readString(null)
      in.nextToken()
      s"$key $value $isMatched $value2"
    }

    def encodeValue(x: String, out: JsonWriter): Unit = {
      out.writeObjectStart()
      out.writeKey(x)
      out.writeVal(x)
      out.writeNonEscapedAsciiKey("x" * x.length)
      out.writeNonEscapedAsciiVal("x" * x.length)
      out.writeObjectEnd()
    }

    def nullValue: String = null
  }

  val stringCodec: JsonValueCodec[String] = new JsonValueCodec[String] {
    def decodeValue(in: JsonReader, default: String): String = in.readString(default)

    def encodeValue(x: String, out: JsonWriter): Unit = out.writeVal(x)

    def nullValue: String = null
  }

  def hash(): Int = {
    val configs = Seq(WriterConfig, WriterConfig.withEscapeUnicode(true), WriterConfig.withIndentionStep(2).withPreferredBufSize(20))
    val hashes = for {
      config <- configs
      n <- 0 to 40
      s <- Seq("", "\"", "\n", "\u007f", "ó", "Є", "中", "\ud83d\ude00")
    } yield {
      val x = "a" * n + s + "b" * (40 - n) + s
      val out = new ByteArrayOutputStream
      writeToStream(x, out, config)(codec)
      val bytes = writeToArray(x, config)(codec)
      (Arrays.hashCode(bytes) * 31 + Arrays.hashCode(out.toByteArray)) * 31 + readFromArray(bytes)(codec).hashCode
    }
    Arrays.hashCode(hashes.toArray)
  }
}
