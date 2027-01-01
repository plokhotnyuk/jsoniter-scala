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
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets.UTF_8

object SecuritySpec {
  case class User(id: Int)

  case class Folder(files: List[File])

  case class File(name: String, folder: Option[Folder])

  sealed trait Node

  object Node {
    case class Parent(child: Node) extends Node

    case object Leaf extends Node
  }
}

/** Checks claims of `reference/security.md`, `how-tos/untrusted-input.md`, and `project/known-issues.md` about parsing. */
class SecuritySpec extends DocsSpec {
  import SecuritySpec._

  private given strings: JsonValueCodec[String] = JsonCodecMaker.make
  private given users: JsonValueCodec[User] = JsonCodecMaker.make

  private val raw: JsonValueCodec[Array[Byte]] = new JsonValueCodec[Array[Byte]] {
    def decodeValue(in: JsonReader, default: Array[Byte]): Array[Byte] = in.readRawValAsBytes()

    def encodeValue(x: Array[Byte], out: JsonWriter): Unit = out.writeRawVal(x)

    def nullValue: Array[Byte] = null
  }

  "Docs of security" should {
    "tell the truth about limits of strings and raw values" in {
      for (c <- Seq("x", "é")) {
        readFromString[String]("\"" + c * 4194302 + "\"").length shouldBe 4194302
        parseError(readFromString[String]("\"" + c * 4194304 + "\"", shortErrors)) shouldBe "too long string exceeded 'maxCharBufSize'"
      }
      def readRaw(size: Int): Int =
        readFromStream(new ByteArrayInputStream(Array.fill(size)('1'.toByte)), shortErrors)(using raw).length

      readRaw(32000000) shouldBe 32000000
      parseError(readRaw(32 * 1024 * 1024 + 1)) shouldBe "too long part of input exceeded 'maxBufSize'"
    }
    "tell the truth about malformed UTF-8" in {
      val malformed = Array[Byte]('"', 0xC0.toByte, 0x80.toByte, '"')
      parseError(readFromArray[String](malformed)) should startWith("malformed byte(s)")
      parseError(readFromArray[User]("{\"".getBytes ++ malformed.slice(1, 3) ++ "\":1}".getBytes)) should startWith("malformed byte(s)")
      readFromArray[User]("{\"x\":".getBytes ++ malformed ++ ",\"id\":1}".getBytes) shouldBe User(1)
      readFromArray(malformed)(using raw) shouldBe malformed
    }
    "tell the truth about nested values" in {
      compilationError(assertCompiles("JsonCodecMaker.make[Node]")) should include("Recursive type(s) detected")
      compilationError(assertCompiles("JsonCodecMaker.make[Folder]")) should include("Recursive type(s) detected")
      val depth = 1000000
      readFromString[User]("{\"x\":" + "[" * depth + "]" * depth + ",\"id\":1}") shouldBe User(1)
      readFromString[User]("{\"x\":" + "{\"x\":" * depth + "1" + "}" * depth + ",\"id\":1}") shouldBe User(1)
      // separate codecs that refer to each other
      object UnsafeCodecs {
        given folders: JsonValueCodec[Folder] = JsonCodecMaker.make
        given files: JsonValueCodec[File] = JsonCodecMaker.make
      }
      val json = "{\"files\":[{\"name\":\"x\",\"folder\":" * 3000 + "null" + "}]}" * 3000
      json.length should be <= 120000
      var error: Throwable = null
      val thread = new Thread(null, () =>
        try readFromString(json)(using UnsafeCodecs.folders)
        catch { case ex: StackOverflowError => error = ex }, "default stack", 2048 * 1024) // the largest default size, it is 1 MB for x86
      thread.start()
      thread.join()
      error shouldBe a[StackOverflowError]
    }
    "tell the truth about scans for the discriminator" in {
      val first: JsonValueCodec[Node] = JsonCodecMaker.make(CodecMakerConfig.withAllowRecursiveTypes(true))
      val any: JsonValueCodec[Node] =
        JsonCodecMaker.make(CodecMakerConfig.withAllowRecursiveTypes(true).withRequireDiscriminatorFirst(false))

      def time(depth: Int, codec: JsonValueCodec[Node], isLast: Boolean): Long = {
        val json = (if (isLast) "{\"child\":" * depth + "{\"type\":\"Leaf\"}" + ",\"type\":\"Parent\"}" * depth
        else "{\"type\":\"Parent\",\"child\":" * depth + "{\"type\":\"Leaf\"}" + "}" * depth).getBytes(UTF_8)
        (1 to 200).foldLeft(Long.MaxValue) { (min, _) =>
          val start = System.nanoTime
          readFromArray(json)(using codec)
          Math.min(min, System.nanoTime - start)
        }
      }

      time(1000, any, isLast = true) / time(100, any, isLast = true) should be > 30L // quadratic: 100 times more for 10 times longer input
      time(1000, first, isLast = false) / time(100, first, isLast = false) should be < 20L
    }
    "tell the truth about skipped and ended input" in {
      given ints: JsonValueCodec[Int] = JsonCodecMaker.make
      readFromStream[Int](new ByteArrayInputStream("12345".getBytes, 0, 3)) shouldBe 123 // ended input silently cuts numbers
      readFromString[User]("""{"id":1,"unknown":[1.2.3,}]}""") shouldBe User(1)
      isParsed[User]("""{"id":1,"unknown":[1.2.3,}]}""")(using JsonCodecMaker.make(CodecMakerConfig.withSkipUnexpectedFields(false))) shouldBe false
      new String(readFromString("[1.2.3,}]")(using raw)) shouldBe "[1.2.3,}]"
    }
    "tell the truth about limits of ready configurations" in { // the same as limits of `make`
      given circeLike: JsonValueCodec[Map[Int, BigInt]] = JsonCodecMaker.makeCirceLike
      isParsed[Map[Int, BigInt]]("{\"1\":" + "1" * 307 + "}") shouldBe true
      isParsed[Map[Int, BigInt]]("{\"1\":" + "1" * 308 + "}") shouldBe false
      isParsed[Map[Int, BigInt]]((1 to 1025).map(x => s"\"$x\":1").mkString("{", ",", "}")) shouldBe false
      compilationError(assertCompiles("JsonCodecMaker.makeCirceLike[Node]")) should include("Recursive type(s) detected")
      assertCompiles("JsonCodecMaker.makeOpenapiLike[Node]")
    }
  }
}
