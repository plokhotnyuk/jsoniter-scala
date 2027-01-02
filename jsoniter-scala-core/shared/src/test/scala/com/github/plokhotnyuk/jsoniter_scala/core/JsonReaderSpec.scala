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

import java.io.{ByteArrayInputStream, InputStream}
import java.math.MathContext
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets.UTF_8
import java.time._
import java.util.{Base64, UUID}
import com.github.plokhotnyuk.jsoniter_scala.core.GenUtils._
import com.github.plokhotnyuk.jsoniter_scala.core.JsonReader._
import org.scalacheck.Arbitrary.arbitrary
import org.scalacheck.{Gen, Shrink}
import org.scalacheck.Gen.choose
import org.scalatest.wordspec.AnyWordSpec
import org.scalatest.matchers.should.Matchers
import org.scalatestplus.scalacheck.ScalaCheckPropertyChecks

import java.time.format.DateTimeParseException
import scala.collection.AbstractIterator
import scala.util.Random

class JsonReaderSpec extends AnyWordSpec with Matchers with ScalaCheckPropertyChecks {
  "ReaderConfig.<init>" should {
    "have safe and handy defaults" in {
      ReaderConfig.throwReaderExceptionWithStackTrace shouldBe false
      ReaderConfig.appendHexDumpToParseException shouldBe true
      ReaderConfig.maxBufSize shouldBe 33554432
      ReaderConfig.maxCharBufSize shouldBe 4194304
      ReaderConfig.preferredBufSize shouldBe 32768
      ReaderConfig.preferredCharBufSize shouldBe 4096
      ReaderConfig.hexDumpSize shouldBe 2
    }
    "throw exception in case for unsupported values of params" in {
      ReaderConfig.withMaxBufSize(32768).maxBufSize shouldBe 32768
      assert(intercept[IllegalArgumentException](ReaderConfig.withMaxBufSize(32767))
        .getMessage.startsWith("'maxBufSize' should be not less than 'preferredBufSize'"))
      assert(intercept[IllegalArgumentException](ReaderConfig.withMaxBufSize(2147483646))
        .getMessage.startsWith("'maxBufSize' should be not greater than 2147483645"))
      ReaderConfig.withMaxCharBufSize(4096).maxCharBufSize shouldBe 4096
      assert(intercept[IllegalArgumentException](ReaderConfig.withMaxCharBufSize(4095))
        .getMessage.startsWith("'maxCharBufSize' should be not less than 'preferredCharBufSize'"))
      assert(intercept[IllegalArgumentException](ReaderConfig.withMaxCharBufSize(2147483646))
        .getMessage.startsWith("'maxCharBufSize' should be not greater than 2147483645"))
      ReaderConfig.withPreferredBufSize(12).preferredBufSize shouldBe 12
      assert(intercept[IllegalArgumentException](ReaderConfig.withPreferredBufSize(11))
        .getMessage.startsWith("'preferredBufSize' should be not less than 12"))
      assert(intercept[IllegalArgumentException](ReaderConfig.withPreferredBufSize(33554433))
        .getMessage.startsWith("'preferredBufSize' should be not greater than 'maxBufSize'"))
      ReaderConfig.withPreferredCharBufSize(0).preferredCharBufSize shouldBe 0
      assert(intercept[IllegalArgumentException](ReaderConfig.withPreferredCharBufSize(-1))
        .getMessage.startsWith("'preferredCharBufSize' should be not less than 0"))
      assert(intercept[IllegalArgumentException](ReaderConfig.withPreferredCharBufSize(4194305))
        .getMessage.startsWith("'preferredCharBufSize' should be not greater than 'maxCharBufSize'"))
      ReaderConfig.withHexDumpSize(5).hexDumpSize shouldBe 5
      assert(intercept[IllegalArgumentException](ReaderConfig.withHexDumpSize(0))
        .getMessage.startsWith("'hexDumpSize' should be not less than 1"))
    }
  }
  "JsonReader.toHashCode" should {
    "produce the same hash value for strings as JDK by default" in {
      forAll(arbitrary[String], minSuccessful(10000)) { x =>
        assert(JsonReader.toHashCode(x.toCharArray, x.length) == x.hashCode)
      }
    }
    "produce 0 hash value when the provided 'len' isn't greater than 0" in {
      forAll(arbitrary[Int], minSuccessful(10000)) { x =>
        whenever(x <= 0) {
          assert(JsonReader.toHashCode("VVV".toCharArray, x) == 0)
        }
      }
    }
    "throw exception in case null value for the char array is provided" in {
      intercept[NullPointerException](JsonReader.toHashCode(null, 1))
    }
    "throw exception in case the char array length is less than the provided 'len'" in {
      intercept[ArrayIndexOutOfBoundsException](JsonReader.toHashCode("XXX".toCharArray, 4))
    }
  }
  "JsonReader.charBufToHashCode" should {
    "produce the same hash value for strings parsed to the internal char buffer as JDK by default" in {
      val codec = new JsonValueCodec[String] {
        override def decodeValue(in: JsonReader, default: String): String = in.readString(default)

        override def encodeValue(x: String, out: JsonWriter): Unit = out.writeVal(x)

        override def nullValue: String = null
      }
      forAll(arbitrary[String], minSuccessful(10000)) { x =>
        val r = reader(writeToString(x)(codec))
        val len = r.readStringAsCharBuf()
        r.charBufToHashCode(len) shouldBe x.hashCode
        r.charBufToHashCode(0) shouldBe 0
      }
    }
  }
  "JsonReader.skip" should {
    def validateSkip(s: String, ws: String): Unit = {
      def checkWithSuffix(s: String, suffix: Char): Unit = {
        val r = reader(ws + s + suffix)
        r.skip()
        r.nextToken().toChar shouldBe suffix
      }

      def check(s: String): Unit = {
        val r = reader(ws + s)
        r.skip()
        assert(intercept[JsonReaderException](r.nextToken()).getMessage.startsWith("unexpected end of input"))
      }

      checkWithSuffix(s, ',')
      checkWithSuffix(s, '}')
      checkWithSuffix(s, ']')
      check(s)
    }

    "skip string values" in {
      forAll(genWhitespaces) { ws =>
        validateSkip("""""""", ws)
        validateSkip("""" """", ws)
        validateSkip(""""["""", ws)
        validateSkip(""""{"""", ws)
        validateSkip(""""0"""", ws)
        validateSkip(""""9"""", ws)
        validateSkip(""""-"""", ws)
      }
    }
    "throw parsing exception when skipping string that is not closed by parentheses" in {
      assert(intercept[JsonReaderException](validateSkip(""""""", ""))
        .getMessage.startsWith("unexpected end of input, offset: 0x00000002"))
      assert(intercept[JsonReaderException](validateSkip(""""abc""", ""))
        .getMessage.startsWith("unexpected end of input, offset: 0x00000005"))
    }
    "skip string values with escaped characters" in {
      forAll(genWhitespaces) { ws =>
        validateSkip(""""\\"""", ws)
        validateSkip(""""\\\"\\"""", ws)
      }
      forAll(Gen.listOf(Gen.oneOf("a", "Ї", "\\\\", "\\\"", "\\u0022", "{", "}", "[", "]")).map(_.mkString), genWhitespaces) {
        (s, ws) =>
          validateSkip(s""""$s"""", ws)
          validateSkip(s"""{"$s":{"$s":"$s"}}""", ws)
          validateSkip(s"""["$s",["$s"]]""", ws)
      }
    }
    "skip number values" in {
      forAll(genWhitespaces) { ws =>
        validateSkip("0", ws)
        validateSkip("-0.0", ws)
        validateSkip("7.1e+123456789", ws)
        validateSkip("8.1E-123456789", ws)
        validateSkip("987654321.0E+10", ws)
      }
    }
    "skip boolean values" in {
      forAll(genWhitespaces) { ws =>
        validateSkip("true", ws)
        validateSkip("false", ws)
      }
    }
    "throw parsing exception when skipping truncated boolean value" in {
      assert(intercept[JsonReaderException](validateSkip("t", ""))
        .getMessage.startsWith("unexpected end of input, offset: 0x00000002"))
      assert(intercept[JsonReaderException](validateSkip("f", ""))
        .getMessage.startsWith("unexpected end of input, offset: 0x00000002"))
    }
    "skip null values" in {
      forAll(genWhitespaces) { ws =>
        validateSkip("null", ws)
      }
    }
    "skip object values" in {
      forAll(genWhitespaces) { ws =>
        validateSkip("{}", ws)
        validateSkip("{{{{{}}}}{{{}}}}", ws)
        validateSkip("""{"{"}""", ws)
      }
    }
    "throw parsing exception when skipping not closed object" in {
      assert(intercept[JsonReaderException](validateSkip("{{}", ""))
        .getMessage.startsWith("unexpected end of input, offset: 0x00000004"))
    }
    "skip array values" in {
      forAll(genWhitespaces) { ws =>
        validateSkip("[]", ws)
        validateSkip("[[[[[]]]][[[]]]]", ws)
        validateSkip("""["["]""", ws)
      }
    }
    "throw parsing exception when skipping not closed array" in {
      assert(intercept[JsonReaderException](validateSkip("[[]", ""))
        .getMessage.startsWith("unexpected end of input, offset: 0x00000004"))
    }
    "skip mixed values" in {
      forAll(genWhitespaces) { ws =>
        validateSkip(
          """
            |{
            |  "x": {
            |    "xx": [
            |      -1.0,
            |      1,
            |      4.0E20
            |    ],
            |    "yy": {
            |      "xxx": true,
            |      "yyy": false,
            |      "zzz": null
            |    }
            |  },
            |  "y": [
            |    [1, 2, 3],
            |    [4, 5, 6],
            |    [7, 8, 9]
            |  ]
            |}""".stripMargin, ws)
      }
    }
    "throw parsing exception when skipping not from start of JSON value" in {
      def checkError(invalidInput: String): Unit =
        assert(intercept[JsonReaderException](validateSkip(invalidInput, ""))
          .getMessage.startsWith("expected value, offset: 0x00000000"))

      checkError("]")
      checkError("}")
      checkError(",")
      checkError(":")
    }
  }
  "JsonReader.skipWhitespaces" should {
    "be visible in the jsoniter_scala package" in {
      def toJsonValuesIteratorFromStream[A](in: InputStream, config: ReaderConfig = ReaderConfig)
                                           (implicit codec: JsonValueCodec[A]): Iterator[A] =
        new AbstractIterator[A] {
          private[this] val reader = new JsonReader(
            buf = new Array[Byte](config.preferredBufSize),
            charBuf = new Array[Char](config.preferredCharBufSize),
            in = in,
            config = config)
          private[this] var continue: Boolean = reader.skipWhitespaces()

          override def hasNext: Boolean = continue

          override def next(): A = {
            val x = codec.decodeValue(reader, codec.nullValue)
            continue = reader.skipWhitespaces()
            x
          }
        }

      def toInputStream(s: String): InputStream = new ByteArrayInputStream(s.getBytes(UTF_8))

      implicit val intCodec: JsonValueCodec[Int] = new JsonValueCodec[Int] {
        override def decodeValue(in: JsonReader, default: Int): Int = in.readInt()

        override def encodeValue(x: Int, out: JsonWriter): Unit = out.writeVal(x)

        override def nullValue: Int = 0
      }
      assert(toJsonValuesIteratorFromStream(toInputStream("")).toList == List())
      assert(toJsonValuesIteratorFromStream(toInputStream("\n\n")).toList == List())
      assert(toJsonValuesIteratorFromStream(toInputStream("1")).toList == List(1))
      assert(toJsonValuesIteratorFromStream(toInputStream("1\n2\n3")).toList == List(1, 2, 3))
      assert(toJsonValuesIteratorFromStream(toInputStream("\n1\n2\n\n3\n")).toList == List(1, 2, 3))
      assert(intercept[JsonReaderException](toJsonValuesIteratorFromStream(toInputStream("01\n")).toList)
        .getMessage.startsWith("illegal number with leading zero, offset: 0x00000000"))
    }
  }
  "JsonReader.endOfInputOrError" should {
    "be visible in the jsoniter_scala package" in {
      def toJsonArrayIteratorFromStream[A](in: InputStream, config: ReaderConfig = ReaderConfig)
                                           (implicit codec: JsonValueCodec[A]): Iterator[A] =
        new AbstractIterator[A] {
          private[this] val reader = new JsonReader(
            buf = new Array[Byte](config.preferredBufSize),
            charBuf = new Array[Char](config.preferredCharBufSize),
            in = in,
            config = config)
          private[this] var continue: Boolean =
            if (reader.isNextToken('[')) !reader.isNextToken(']') && {
              reader.rollbackToken()
              true
            } else reader.readNullOrTokenError(false, '[')

          override def hasNext: Boolean = continue

          override def next(): A = {
            val x = codec.decodeValue(reader, codec.nullValue)
            if (!reader.isNextToken(',')) {
              if (!reader.isCurrentToken(']')) reader.decodeError("expected ']' or ','")
              if (config.checkForEndOfInput) reader.endOfInputOrError()
              continue = false
            }
            x
          }
        }

      def toInputStream(s: String): InputStream = new ByteArrayInputStream(s.getBytes(UTF_8))

      implicit val intCodec: JsonValueCodec[Int] = new JsonValueCodec[Int] {
        override def decodeValue(in: JsonReader, default: Int): Int = in.readInt()

        override def encodeValue(x: Int, out: JsonWriter): Unit = out.writeVal(x)

        override def nullValue: Int = 0
      }
      assert(toJsonArrayIteratorFromStream(toInputStream("null")).toList == List())
      assert(toJsonArrayIteratorFromStream(toInputStream("[]")).toList == List())
      assert(toJsonArrayIteratorFromStream(toInputStream("[1]")).toList == List(1))
      assert(toJsonArrayIteratorFromStream(toInputStream("[1,2,3]")).toList == List(1, 2, 3))
      assert(toJsonArrayIteratorFromStream(toInputStream("\n[1, \n2,\n 3\n]")).toList == List(1, 2, 3))
      assert(intercept[JsonReaderException](toJsonArrayIteratorFromStream(toInputStream("")).toList)
        .getMessage.startsWith("unexpected end of input, offset: 0x00000000"))
      assert(intercept[JsonReaderException](toJsonArrayIteratorFromStream(toInputStream("1")).toList)
        .getMessage.startsWith("expected '[' or null, offset: 0x00000000"))
      assert(intercept[JsonReaderException](toJsonArrayIteratorFromStream(toInputStream("[01]")).toList)
        .getMessage.startsWith("illegal number with leading zero, offset: 0x00000001"))
      assert(intercept[JsonReaderException](toJsonArrayIteratorFromStream(toInputStream("[1")).toList)
        .getMessage.startsWith("unexpected end of input, offset: 0x00000002"))
      assert(intercept[JsonReaderException](toJsonArrayIteratorFromStream(toInputStream("[1]1")).toList)
        .getMessage.startsWith("expected end of input, offset: 0x00000003"))
    }
  }
  "JsonReader.readRawValueAsBytes" should {
    def check(s: String, ws: String): Unit =
      new String(reader(ws + s).readRawValAsBytes(), UTF_8) shouldBe ws + s

    "read raw values" in {
      check("""""""", " ")
      forAll(genWhitespaces) { ws =>
        check("""""""", ws)
        check("""" """", ws)
        check(""""["""", ws)
        check(""""{"""", ws)
        check(""""0"""", ws)
        check(""""9"""", ws)
        check(""""-"""", ws)
      }
    }
    "throw parsing exception when reading string that is not closed by parentheses" in {
      assert(intercept[JsonReaderException](check(""""""", ""))
        .getMessage.startsWith("unexpected end of input, offset: 0x00000001"))
      assert(intercept[JsonReaderException](check(""""abc""", ""))
        .getMessage.startsWith("unexpected end of input, offset: 0x00000004"))
    }
    "read raw string values with escaped characters" in {
      forAll(genWhitespaces) { ws =>
        check(""""\\"""", ws)
        check(""""\\\"\\"""", ws)
      }
    }
    "read raw number values" in {
      forAll(genWhitespaces) { ws =>
        check("0", ws)
        check("-0.0", ws)
        check("7.1e+123456789", ws)
        check("8.1E-123456789", ws)
        check("987654321.0E+10", ws)
      }
    }
    "read raw boolean values" in {
      forAll(genWhitespaces) { ws =>
        check("true", ws)
        check("false", ws)
      }
    }
    "throw parsing exception when reading truncated boolean value" in {
      assert(intercept[JsonReaderException](check("t", ""))
        .getMessage.startsWith("unexpected end of input, offset: 0x00000001"))
      assert(intercept[JsonReaderException](check("f", ""))
        .getMessage.startsWith("unexpected end of input, offset: 0x00000001"))
    }
    "read raw null values" in {
      forAll(genWhitespaces) { ws =>
        check("null", ws)
      }
    }
    "read raw object values" in {
      forAll(genWhitespaces) { ws =>
        check("{}", ws)
        check("{{{{{}}}}{{{}}}}", ws)
        check("""{"{"}""", ws)
      }
    }
    "throw parsing exception when reading not closed object" in {
      assert(intercept[JsonReaderException](check("{{}", ""))
        .getMessage.startsWith("unexpected end of input, offset: 0x00000003"))
    }
    "read raw array values" in {
      forAll(genWhitespaces) { ws =>
        check("[]", ws)
        check("[[[[[]]]][[[]]]]", ws)
        check("""["["]""", ws)
      }
    }
    "throw parsing exception when reading not closed array" in {
      assert(intercept[JsonReaderException](check("[[]", ""))
        .getMessage.startsWith("unexpected end of input, offset: 0x00000003"))
    }
    "read raw mixed values" in {
      forAll(genWhitespaces) { ws =>
        check(
          """
            |{
            |  "x": {
            |    "xx": [
            |      -1.0,
            |      1,
            |      4.0E20
            |    ],
            |    "yy": {
            |      "xxx": true,
            |      "yyy": false,
            |      "zzz": null
            |    }
            |  },
            |  "y": [
            |    [1, 2, 3],
            |    [4, 5, 6],
            |    [7, 8, 9]
            |  ]
            |}""".stripMargin, ws)
      }
    }
    "throw parsing exception when reading not from start of JSON value" in {
      def checkError(invalidInput: String): Unit =
        assert(intercept[JsonReaderException](check(invalidInput, ""))
          .getMessage.startsWith("expected value, offset: 0x00000000"))

      checkError("]")
      checkError("}")
      checkError(",")
      checkError(":")
    }
  }
  "JsonReader.nextByte" should {
    "return next byte of input" in {
      val r = reader("{\n}")
      assert(r.nextByte() == '{')
      assert(r.nextByte() == '\n')
      assert(r.nextByte() == '}')
    }
    "throw parse exception in case of end of input" in {
      val r = reader("{}")
      r.skip()
      assert(intercept[JsonReaderException](r.nextByte() == '{')
        .getMessage.startsWith("unexpected end of input, offset: 0x00000002"))
    }
  }
  "JsonReader.nextToken" should {
    "find next non-whitespace byte of input" in {
      val r = reader("{\n}")
      assert(r.nextToken() == '{')
      assert(r.nextToken() == '}')
    }
    "throw parse exception in case of end of input" in {
      val r = reader("{}")
      r.skip()
      assert(intercept[JsonReaderException](r.nextToken() == '{')
        .getMessage.startsWith("unexpected end of input, offset: 0x00000002"))
    }
  }
  "JsonReader.isNextToken" should {
    "return true in case of the next parsed token matches with provided one" in {
      val jsonReader = reader("{\n}")
      jsonReader.isNextToken('{') shouldBe true
      jsonReader.isNextToken('}') shouldBe true
    }
    "throw parse exception in case of end of input" in {
      val r = reader("{}")
      r.skip()
      assert(intercept[JsonReaderException](r.isNextToken('{'))
        .getMessage.startsWith("unexpected end of input, offset: 0x00000002"))
    }
  }
  "JsonReader.isCurrentToken" should {
    "return true in case of the recently parsed token matches with provided one" in {
      val jsonReader = reader("{\n}")
      jsonReader.nextToken()
      jsonReader.isCurrentToken('{') shouldBe true
      jsonReader.isNextToken('}')
      jsonReader.isCurrentToken('}') shouldBe true
    }
    "throw exception in case of isCurrentToken was called before nextToken or isNextToken" in {
      val jsonReader = reader("{\n}")
      assert(intercept[IllegalStateException](jsonReader.isCurrentToken('{'))
        .getMessage.startsWith("expected preceding call of 'nextToken()' or 'isNextToken()'"))
    }
  }
  "JsonReader.hasRemaining" should {
    "return true in case of at least one byte can be read from the input" in {
      val jsonReader = reader("{\n}")
      jsonReader.nextToken()
      jsonReader.hasRemaining() shouldBe true
      jsonReader.isNextToken('}')
      jsonReader.hasRemaining() shouldBe false
    }
  }
  "JsonReader.readANullOrError" should {
    "parse null value" in {
      (0 to 64).foreach { n => // null values that can be split by the boundary of the internal buffer
        val r = reader(fill(' ', n) + "null")
        r.isNextToken('n') shouldBe true
        r.readNullOrError("default", "error") shouldBe "default"
        r.hasRemaining() shouldBe false
      }
    }
    "throw parse exception in case of the null default value or other preceding token" in {
      (0 to 64).foreach { n =>
        assert(intercept[JsonReaderException] {
          val r = reader(fill(' ', n) + "null")
          r.isNextToken('n') shouldBe true
          r.readNullOrError(null, "expected null")
        }.getMessage.startsWith(f"expected null, offset: 0x$n%08x"))
        assert(intercept[JsonReaderException] {
          val r = reader(fill(' ', n) + "true")
          r.isNextToken('t') shouldBe true
          r.readNullOrError("default", "expected null")
        }.getMessage.startsWith(f"expected null, offset: 0x$n%08x"))
      }
    }
    "throw parse exception in case of invalid null value" in {
      def checkError(s: String, error: String): Unit = {
        assert(intercept[JsonReaderException] {
          val r = reader(s)
          r.isNextToken('n') shouldBe true
          r.readNullOrError("default", "expected null")
        }.getMessage.startsWith(error))
      }

      checkError("", "unexpected end of input, offset: 0x00000000")
      checkError("n", "unexpected end of input, offset: 0x00000001")
      checkError("nu", "unexpected end of input, offset: 0x00000002")
      checkError("nul", "unexpected end of input, offset: 0x00000003")
      forAll(genISO8859Char, minSuccessful(100)) { ch =>
        val nonU = if (ch == 'u') 'X' else ch
        val nonL = if (ch == 'l') 'X' else ch
        checkError(s"n${nonU}ll", """expected null, offset: 0x00000001""")
        checkError(s"nu${nonL}l", """expected null, offset: 0x00000002""")
        checkError(s"nul${nonL}", """expected null, offset: 0x00000003""")
      }
    }
    "throw array index out-of-bounds exception in case of call without preceding call of 'nextToken()' or 'isNextToken()'" in {
      assert(intercept[IllegalStateException](reader("null").readNullOrError("default", "error"))
        .getMessage.startsWith("expected preceding call of 'nextToken()' or 'isNextToken()'"))
    }
  }
  "JsonReader.readNullOrTokenError" should {
    "parse null value" in {
      (0 to 64).foreach { n => // null values that can be split by the boundary of the internal buffer
        val r = reader(fill(' ', n) + "null")
        r.isNextToken('n') shouldBe true
        r.readNullOrTokenError("default", 'x') shouldBe "default"
        r.hasRemaining() shouldBe false
      }
    }
    "throw parse exception in case of invalid null value" in {
      def checkError(s: String, error: String): Unit = {
        assert(intercept[JsonReaderException] {
          val r = reader(s)
          val _ = r.isNextToken('n')
          r.readNullOrTokenError("default", '\"')
        }.getMessage.startsWith(error))
      }

      checkError("", "unexpected end of input, offset: 0x00000000")
      checkError("n", "unexpected end of input, offset: 0x00000001")
      checkError("nu", "unexpected end of input, offset: 0x00000002")
      checkError("nul", "unexpected end of input, offset: 0x00000003")
      forAll(genISO8859Char, minSuccessful(100)) { ch =>
        val nonU = if (ch == 'u') 'X' else ch
        val nonL = if (ch == 'l') 'X' else ch
        checkError(s"n${nonU}ll", """expected '"' or null, offset: 0x00000001""")
        checkError(s"nu${nonL}l", """expected '"' or null, offset: 0x00000002""")
        checkError(s"nul${nonL}", """expected '"' or null, offset: 0x00000003""")
      }
    }
    "throw array index out-of-bounds exception in case of call without preceding call of 'nextToken()' or 'isNextToken()'" in {
      assert(intercept[IllegalStateException](reader("null").readNullOrError("default", "error"))
        .getMessage.startsWith("expected preceding call of 'nextToken()' or 'isNextToken()'"))
      assert(intercept[IllegalStateException](reader("null").readNullOrTokenError("default", 'e'))
        .getMessage.startsWith("expected preceding call of 'nextToken()' or 'isNextToken()'"))
    }
  }
  "JsonReader.rollbackToken" should {
    "rollback of reading last byte of input" in {
      val r = reader("""{"x":1}""")
      assert(r.nextToken() == '{')
      r.rollbackToken()
      assert(r.nextToken() == '{')
      assert(r.nextToken() == '"')
      r.rollbackToken()
      assert(r.nextToken() == '"')
    }
    "throw array index out-of-bounds exception in case of missing preceding call of 'nextToken()' or 'isNextToken()'" in {
      assert(intercept[IllegalStateException](reader("{}").rollbackToken())
        .getMessage.startsWith("expected preceding call of 'nextToken()' or 'isNextToken()'"))
    }
  }
  "JsonReader.readBoolean, JsonReader.readStringAsBoolean and JsonReader.readKeyAsBoolean" should {
    def check(s: String, value: Boolean, ws: String): Unit = {
      reader(ws + s).readBoolean() shouldBe value
      reader(s"""$ws"$s"""").readStringAsBoolean() shouldBe value
      reader(s"""$ws"$s":""").readKeyAsBoolean() shouldBe value
    }

    def checkError(s: String, error1: String, error2: String): Unit = {
      assert(intercept[JsonReaderException](reader(s).readBoolean()).getMessage.startsWith(error1))
      assert(intercept[JsonReaderException](reader(s""""$s"""").readStringAsBoolean()).getMessage.startsWith(error2))
      assert(intercept[JsonReaderException](reader(s""""$s":""").readKeyAsBoolean()).getMessage.startsWith(error2))
    }

    "parse valid true and false values" in {
      forAll(genWhitespaces) { ws =>
        check("true", value = true, ws)
        check("false", value = false, ws)
      }
    }
    "throw parsing exception for empty input and illegal or broken value" in {
      checkError("tru", "unexpected end of input, offset: 0x00000003", "illegal boolean, offset: 0x00000004")
      checkError("fals", "unexpected end of input, offset: 0x00000004", "illegal boolean, offset: 0x00000005")
      forAll(genISO8859Char, minSuccessful(100)) { ch =>
        val nonTorForWhitespace = if (ch == 't' || ch == 'f' || ch == ' ' || ch == '\n' || ch == '\r' || ch == '\t') 'X' else ch
        val nonR = if (ch == 'r') 'X' else ch
        val nonU = if (ch == 'u') 'X' else ch
        val nonE = if (ch == 'e') 'X' else ch
        val nonA = if (ch == 'a') 'X' else ch
        val nonL = if (ch == 'l') 'X' else ch
        val nonS = if (ch == 's') 'X' else ch
        checkError(s"${nonTorForWhitespace}rue", "illegal boolean, offset: 0x00000000", "illegal boolean, offset: 0x00000001")
        checkError(s"t${nonR}ue", "illegal boolean, offset: 0x00000001", "illegal boolean, offset: 0x00000002")
        checkError(s"tr${nonU}e", "illegal boolean, offset: 0x00000002", "illegal boolean, offset: 0x00000003")
        checkError(s"tru${nonE}", "illegal boolean, offset: 0x00000003", "illegal boolean, offset: 0x00000004")
        checkError(s"${nonTorForWhitespace}alse", "illegal boolean, offset: 0x00000000", "illegal boolean, offset: 0x00000001")
        checkError(s"f${nonA}lse", "illegal boolean, offset: 0x00000001", "illegal boolean, offset: 0x00000002")
        checkError(s"fa${nonL}se", "illegal boolean, offset: 0x00000002", "illegal boolean, offset: 0x00000003")
        checkError(s"fal${nonS}e", "illegal boolean, offset: 0x00000003", "illegal boolean, offset: 0x00000004")
        checkError(s"fals${nonE}", "illegal boolean, offset: 0x00000004", "illegal boolean, offset: 0x00000005")
      }
    }
  }
  "JsonReader.readKeyAsUUID" should {
    "throw parsing exception for missing ':' in the end" in {
      assert(intercept[JsonReaderException](reader(""""00000000-0000-0000-0000-000000000000"""").readKeyAsUUID())
        .getMessage.startsWith("unexpected end of input, offset: 0x00000026"))
      assert(intercept[JsonReaderException](reader(""""00000000-0000-0000-0000-000000000000"x""").readKeyAsUUID())
        .getMessage.startsWith("expected ':', offset: 0x00000026"))
    }
  }
  "JsonReader.readUUID and JsonReader.readKeyAsUUID" should {
    "don't parse null value" in {
      assert(intercept[JsonReaderException](reader("null").readUUID(null))
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
      assert(intercept[JsonReaderException](reader("null").readKeyAsUUID())
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
    }
    "return supplied default value instead of null value" in {
      val default = new UUID(0, 0)
      reader("null").readUUID(default) shouldBe default
    }
    "parse UUID from a string representation according to format that defined in IETF RFC4122 (section 3)" in {
      def check(x: UUID, ws: String): Unit = {
        val s = x.toString
        reader(s"""$ws"${s.toLowerCase}"""").readUUID(null) shouldBe x
        reader(s"""$ws"${s.toUpperCase}"""").readUUID(null) shouldBe x
        reader(s"""$ws"${s.toLowerCase}":""").readKeyAsUUID() shouldBe x
        reader(s"""$ws"${s.toUpperCase}":""").readKeyAsUUID() shouldBe x
      }

      forAll(genUUID, genWhitespaces, minSuccessful(10000))(check)
    }
    "throw parsing exception for empty input and illegal or broken UUID string" in {
      def checkError(json: String, error: String): Unit = {
        assertReaderError(json, error)(_.readUUID(null))
        assertReaderError(json, error)(_.readKeyAsUUID())
      }

      checkError(""""""", "unexpected end of input, offset: 0x00000001")
      checkError("""""""", "unexpected end of input, offset: 0x00000002")
      checkError(""""00000000-0000-0000-0000-000000000000""", "unexpected end of input, offset: 0x00000025")
      forAll(genISO8859Char, minSuccessful(100)) { ch =>
        val nonHexDigit = if (ch >= '0' && ch <= '9' || ch >= 'A' && ch <= 'F' || ch >= 'a' && ch <= 'f') 'X' else ch
        val nonDash = if (ch == '-') 'X' else ch
        val nonDoubleQuotes = if (ch == '"') 'X' else ch
        checkError(s""""${nonHexDigit}0000000-0000-0000-0000-000000000000"""", "expected hex digit, offset: 0x00000001")
        checkError(s""""0${nonHexDigit}000000-0000-0000-0000-000000000000"""", "expected hex digit, offset: 0x00000002")
        checkError(s""""00${nonHexDigit}00000-0000-0000-0000-000000000000"""", "expected hex digit, offset: 0x00000003")
        checkError(s""""000${nonHexDigit}0000-0000-0000-0000-000000000000"""", "expected hex digit, offset: 0x00000004")
        checkError(s""""0000${nonHexDigit}000-0000-0000-0000-000000000000"""", "expected hex digit, offset: 0x00000005")
        checkError(s""""00000${nonHexDigit}00-0000-0000-0000-000000000000"""", "expected hex digit, offset: 0x00000006")
        checkError(s""""000000${nonHexDigit}0-0000-0000-0000-000000000000"""", "expected hex digit, offset: 0x00000007")
        checkError(s""""0000000${nonHexDigit}-0000-0000-0000-000000000000"""", "expected hex digit, offset: 0x00000008")
        checkError(s""""00000000${nonDash}0000-0000-0000-000000000000"""", "expected '-', offset: 0x00000009")
        checkError(s""""00000000-${nonHexDigit}000-0000-0000-000000000000"""", "expected hex digit, offset: 0x0000000a")
        checkError(s""""00000000-0${nonHexDigit}00-0000-0000-000000000000"""", "expected hex digit, offset: 0x0000000b")
        checkError(s""""00000000-00${nonHexDigit}0-0000-0000-000000000000"""", "expected hex digit, offset: 0x0000000c")
        checkError(s""""00000000-000${nonHexDigit}-0000-0000-000000000000"""", "expected hex digit, offset: 0x0000000d")
        checkError(s""""00000000-0000${nonDash}0000-0000-000000000000"""", "expected '-', offset: 0x0000000e")
        checkError(s""""00000000-0000-${nonHexDigit}000-0000-000000000000"""", "expected hex digit, offset: 0x0000000f")
        checkError(s""""00000000-0000-0${nonHexDigit}00-0000-000000000000"""", "expected hex digit, offset: 0x00000010")
        checkError(s""""00000000-0000-00${nonHexDigit}0-0000-000000000000"""", "expected hex digit, offset: 0x00000011")
        checkError(s""""00000000-0000-000${nonHexDigit}-0000-000000000000"""", "expected hex digit, offset: 0x00000012")
        checkError(s""""00000000-0000-0000${nonDash}0000-000000000000"""", "expected '-', offset: 0x00000013")
        checkError(s""""00000000-0000-0000-${nonHexDigit}000-000000000000"""", "expected hex digit, offset: 0x00000014")
        checkError(s""""00000000-0000-0000-0${nonHexDigit}00-000000000000"""", "expected hex digit, offset: 0x00000015")
        checkError(s""""00000000-0000-0000-00${nonHexDigit}0-000000000000"""", "expected hex digit, offset: 0x00000016")
        checkError(s""""00000000-0000-0000-000${nonHexDigit}-000000000000"""", "expected hex digit, offset: 0x00000017")
        checkError(s""""00000000-0000-0000-0000${nonDash}000000000000"""", "expected '-', offset: 0x00000018")
        checkError(s""""00000000-0000-0000-0000-${nonHexDigit}00000000000"""", "expected hex digit, offset: 0x00000019")
        checkError(s""""00000000-0000-0000-0000-0${nonHexDigit}0000000000"""", "expected hex digit, offset: 0x0000001a")
        checkError(s""""00000000-0000-0000-0000-00${nonHexDigit}000000000"""", "expected hex digit, offset: 0x0000001b")
        checkError(s""""00000000-0000-0000-0000-000${nonHexDigit}00000000"""", "expected hex digit, offset: 0x0000001c")
        checkError(s""""00000000-0000-0000-0000-0000${nonHexDigit}0000000"""", "expected hex digit, offset: 0x0000001d")
        checkError(s""""00000000-0000-0000-0000-00000${nonHexDigit}000000"""", "expected hex digit, offset: 0x0000001e")
        checkError(s""""00000000-0000-0000-0000-000000${nonHexDigit}00000"""", "expected hex digit, offset: 0x0000001f")
        checkError(s""""00000000-0000-0000-0000-0000000${nonHexDigit}0000"""", "expected hex digit, offset: 0x00000020")
        checkError(s""""00000000-0000-0000-0000-00000000${nonHexDigit}000"""", "expected hex digit, offset: 0x00000021")
        checkError(s""""00000000-0000-0000-0000-000000000${nonHexDigit}00"""", "expected hex digit, offset: 0x00000022")
        checkError(s""""00000000-0000-0000-0000-0000000000${nonHexDigit}0"""", "expected hex digit, offset: 0x00000023")
        checkError(s""""00000000-0000-0000-0000-00000000000${nonHexDigit}"""", "expected hex digit, offset: 0x00000024")
        checkError(s""""00000000-0000-0000-0000-000000000000${nonDoubleQuotes}""", """expected '"', offset: 0x00000025""")
      }
    }
  }
  "JsonReader.readBase16AsBytes" should {
    "don't parse null value" in {
      assert(intercept[JsonReaderException](reader("null").readBase16AsBytes(null))
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
    }
    "return supplied default value instead of null value" in {
      val default = new Array[Byte](0)
      reader("null").readBase16AsBytes(default) shouldBe default
    }
    "parse Base16 representation according to format that defined in RFC4648" in {
      val toHex: Array[Char] = "0123456789abcdef".toCharArray

      def toBase16(bs: Array[Byte]): String = {
        val sb = (new StringBuilder).append('"')
        var i = 0
        while (i < bs.length) {
          val b = bs(i)
          sb.append(toHex(b >> 4 & 0xF)).append(toHex(b & 0xF))
          i += 1
        }
        sb.append('"').toString
      }

      def check(s: String, ws: String): Unit = {
        val bs = s.getBytes(UTF_8)
        val base16LowerCase = toBase16(bs)
        val base16UpperCase = base16LowerCase.toUpperCase
        toBase16(reader(ws + base16LowerCase).readBase16AsBytes(null)) shouldBe base16LowerCase
        toBase16(reader(ws + base16UpperCase).readBase16AsBytes(null)) shouldBe base16LowerCase
      }

      forAll(arbitrary[String], genWhitespaces, minSuccessful(10000))(check)
    }
    "parse long Base16 strings and throw parsing exception for illegal digits in them" in {
      val digits = "0123456789abcdefABCDEF"
      forAll(Gen.choose(0, 2000), Gen.choose(0, 255), Gen.choose(0, Int.MaxValue), minSuccessful(10000)) {
        (len, b, seed) =>
          val bs = new Array[Byte](len)
          val rnd = new Random(seed)
          rnd.nextBytes(bs)
          val base16 = new Array[Byte](len * 2)
          var i = 0
          while (i < len) {
            base16(i * 2) = digits.charAt(bs(i) >> 4 & 0xF).toByte
            base16(i * 2 + 1) = digits.charAt(bs(i) & 0xF).toByte
            i += 1
          }
          val upperCase = new String(base16, UTF_8).toUpperCase.getBytes(UTF_8)
          reader2(('"'.toByte +: base16) :+ '"'.toByte).readBase16AsBytes(null) shouldBe bs
          reader2(('"'.toByte +: upperCase) :+ '"'.toByte).readBase16AsBytes(null) shouldBe bs
          if (len > 0 && b != '"' && digits.indexOf(b) < 0) {
            val invalid = base16.clone
            invalid(seed % base16.length) = b.toByte
            assert(intercept[JsonReaderException](reader2(('"'.toByte +: invalid) :+ '"'.toByte).readBase16AsBytes(null))
              .getMessage.startsWith("expected "))
          }
      }
    }
    "throw parsing exception for too long input" in {
      checkTooLongNumberError(1)(_.readBase16AsBytes(null))
    }
    "throw parsing exception for empty input and illegal Base16 string" in {
      def checkError(json: String, error: String): Unit =
        assertReaderError(json, error)(_.readBase16AsBytes(null))

      checkError(""""""", "unexpected end of input, offset: 0x00000001")
      checkError(""""0""", "unexpected end of input, offset: 0x00000002")
      checkError(""""00""", "unexpected end of input, offset: 0x00000003")
      checkError(""""000""", "unexpected end of input, offset: 0x00000004")
      checkError(""""0000""", "unexpected end of input, offset: 0x00000005")
      forAll(genISO8859Char, minSuccessful(100)) { ch =>
        val nonHexDigit = if (ch >= '0' && ch <= '9' || ch >= 'A' && ch <= 'F' || ch >= 'a' && ch <= 'f') 'X' else ch
        val nonHexDigitOrDoubleQuotes = if (nonHexDigit == '"') 'X' else nonHexDigit
        checkError(s""""${nonHexDigitOrDoubleQuotes}000"""", """expected '"' or hex digit, offset: 0x00000001""")
        checkError(s""""0${nonHexDigit}00"""", "expected hex digit, offset: 0x00000002")
        checkError(s""""00${nonHexDigitOrDoubleQuotes}0"""", """expected '"' or hex digit, offset: 0x00000003""")
        checkError(s""""000${nonHexDigit}"""", "expected hex digit, offset: 0x00000004")
      }
    }
  }
  "JsonReader.readBase64AsBytes and JsonReader.readBase64UrlAsBytes" should {
    "don't parse null value" in {
      assert(intercept[JsonReaderException](reader("null").readBase64AsBytes(null))
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
      assert(intercept[JsonReaderException](reader("null").readBase64UrlAsBytes(null))
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
    }
    "return supplied default value instead of null value" in {
      val default = new Array[Byte](0)
      reader("null").readBase64AsBytes(default) shouldBe default
      reader("null").readBase64UrlAsBytes(default) shouldBe default
    }
    "parse Base64 representation according to format that defined in RFC4648" in {
      def check(s: String, ws: String): Unit = {
        val bs = s.getBytes(UTF_8)
        val base64 = s""""${Base64.getEncoder.encodeToString(bs)}""""
        val base64Url = s""""${Base64.getUrlEncoder.encodeToString(bs)}""""
        val base64WithoutPadding = s""""${Base64.getEncoder.withoutPadding.encodeToString(bs)}""""
        val base64UrlWithoutPadding = s""""${Base64.getUrlEncoder.withoutPadding.encodeToString(bs)}""""
        s""""${Base64.getEncoder.encodeToString(reader(ws + base64).readBase64AsBytes(null))}"""" shouldBe base64
        s""""${Base64.getUrlEncoder.encodeToString(reader(ws + base64Url).readBase64UrlAsBytes(null))}"""" shouldBe base64Url
        s""""${Base64.getEncoder.withoutPadding.encodeToString(reader(ws + base64WithoutPadding).readBase64AsBytes(null))}"""" shouldBe base64WithoutPadding
        s""""${Base64.getUrlEncoder.withoutPadding.encodeToString(reader(ws + base64UrlWithoutPadding).readBase64UrlAsBytes(null))}"""" shouldBe base64UrlWithoutPadding
      }

      forAll(arbitrary[String], genWhitespaces, minSuccessful(10000))(check)
    }
    "parse long Base64 strings and throw parsing exception for illegal digits in them" in {
      val digits = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
      forAll(Gen.choose(0, 2000), Gen.choose(0, 255), Gen.choose(0, Int.MaxValue), minSuccessful(10000)) {
        (len, b, seed) =>
          val bs = new Array[Byte](len)
          new Random(seed).nextBytes(bs)
          val base64 = Base64.getEncoder.encode(bs)
          val base64Url = Base64.getUrlEncoder.withoutPadding.encode(bs)
          reader2(('"'.toByte +: base64) :+ '"'.toByte).readBase64AsBytes(null) shouldBe bs
          reader2(('"'.toByte +: base64Url) :+ '"'.toByte).readBase64UrlAsBytes(null) shouldBe bs
          if (len > 0 && b != '"' && b != '=' && digits.indexOf(b) < 0) {
            val i = seed % base64Url.length
            if (b != '+' && b != '/') {
              val invalid = base64.clone
              invalid(i) = b.toByte
              assert(intercept[JsonReaderException](reader2(('"'.toByte +: invalid) :+ '"'.toByte).readBase64AsBytes(null))
                .getMessage.startsWith("expected "))
            }
            if (b != '-' && b != '_') {
              val invalid = base64Url.clone
              invalid(i) = b.toByte
              assert(intercept[JsonReaderException](reader2(('"'.toByte +: invalid) :+ '"'.toByte).readBase64UrlAsBytes(null))
                .getMessage.startsWith("expected "))
            }
          }
      }
    }
    "throw parsing exception for too long input" in {
      checkTooLongNumberError(1)(_.readBase64AsBytes(null))
    }
    "throw parsing exception for empty input and illegal base64 string" in {
      def checkError(json: String, error: String): Unit = {
        assertReaderError(json, error)(_.readBase64AsBytes(null))
        assertReaderError(json, error)(_.readBase64UrlAsBytes(null))
      }

      checkError(""""""", "unexpected end of input, offset: 0x00000001")
      checkError(""""0""", "unexpected end of input, offset: 0x00000002")
      checkError(""""00""", "unexpected end of input, offset: 0x00000003")
      checkError(""""000""", "unexpected end of input, offset: 0x00000004")
      checkError(""""0000""", "unexpected end of input, offset: 0x00000005")
      checkError(""""!000"""", """expected '"' or base64 digit, offset: 0x00000001""")
      checkError(""""0!00"""", "expected base64 digit, offset: 0x00000002")
      checkError(""""00!0"""", """expected '"' or '=' or base64 digit, offset: 0x00000003""")
      checkError(""""000!"""", """expected '"' or '=', offset: 0x00000004""")
      checkError(""""00=!"""", "expected '=', offset: 0x00000004")
      checkError(""""00==!""", """expected '"', offset: 0x00000005""")
      checkError(""""000=!""", """expected '"', offset: 0x00000005""")
      checkError(""""0"""", "expected base64 digit, offset: 0x00000002")
      checkError(""""00000"""", "expected base64 digit, offset: 0x00000006")
      checkError(""""00="""", "expected '=', offset: 0x00000004")
      checkError(""""0000="""", """expected '"' or base64 digit, offset: 0x00000005""")
      checkError(""""0000=="""", """expected '"' or base64 digit, offset: 0x00000005""")
    }
  }
  "JsonReader.readDuration and JsonReader.readKeyAsDuration" should {
    "don't parse null value" in {
      assert(intercept[JsonReaderException](reader("null").readBytesAsDuration())
        .getMessage.startsWith("""expected 'P' or '-', offset: 0x00000000"""))
      assert(intercept[JsonReaderException](reader("null").readDuration(null))
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
      assert(intercept[JsonReaderException](reader("null").readKeyAsDuration())
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
    }
    "return supplied default value instead of null value" in {
      val default = Duration.parse("P2DT3H4M")
      reader("null").readDuration(default) shouldBe default
    }
    "parse Duration from a string representation according to JDK format that is based on ISO-8601 format" in {
      def check(s: String, ws: String): Unit = {
        val x = Duration.parse(s)
        readBytesFully(s)(_.readBytesAsDuration()) shouldBe x
        reader(s"""$ws"$s"""").readDuration(null) shouldBe x
        reader(s"""$ws"$s":""").readKeyAsDuration() shouldBe x
        reader(s"""$ws"-$s"""").readDuration(null) shouldBe x.negated()
        reader(s"""$ws"-$s":""").readKeyAsDuration() shouldBe x.negated()
      }

      forAll(genWhitespaces) { ws =>
        check("P0D", ws)
        check("PT0S", ws)
        check("P1D", ws)
        check("PT1S", ws)
        check("P-1D", ws)
        check("PT-1S", ws)
        check("P214748363DT214748363H214748363M214748363.999999999S", ws)
        check("P214748364DT214748364H214748364M214748364.999999999S", ws)
        check("P-214748364DT-214748364H-214748364M-214748364.999999999S", ws)
        check("PT2562047788015215H-214748363M-214748363S", ws)
      }
      val minDuration = Duration.ofSeconds(Long.MinValue)
      readBytesFully("PT-2562047788015215H-30M-8S")(_.readBytesAsDuration()) shouldBe minDuration
      reader(""""PT-2562047788015215H-30M-8S"""").readDuration(null) shouldBe minDuration
      reader(""""PT-2562047788015215H-30M-8S":""").readKeyAsDuration() shouldBe minDuration
      val r = reader("PT1.5S2S") // reading of bytes stops after the seconds part
      r.readBytesAsDuration() shouldBe Duration.ofMillis(1500)
      r.nextByte() shouldBe '2'
      forAll(genDuration, genWhitespaces, minSuccessful(10000)) { (x, ws) =>
        val s = x.toString
        reader(s"""$ws"$s"""").readDuration(null) shouldBe x
        reader(s"""$ws"$s":""").readKeyAsDuration() shouldBe x
      }
    }
    "throw parsing exception for empty input and illegal or broken Duration bytes" in {
      def checkError(json: String, error: String): Unit =
        assertReaderError(json, error)(_.readBytesAsDuration())

      checkError("", "unexpected end of input, offset: 0x00000000")
      checkError(" ", "expected 'P' or '-', offset: 0x00000000")
      checkError("-X", "expected 'P', offset: 0x00000001")
      checkError("PXD", "expected '-' or digit, offset: 0x00000001")
      checkError("P-XD", "expected digit, offset: 0x00000002")
      checkError("P1XD", "expected 'D' or digit, offset: 0x00000002")
      checkError("P1M", "expected 'D' or digit, offset: 0x00000002")
      checkError("-P2M", "expected 'D' or digit, offset: 0x00000003")
      checkError("P1H", "expected 'D' or digit, offset: 0x00000002")
      checkError("P1S", "expected 'D' or digit, offset: 0x00000002")
      checkError("P1.5S", "expected 'D' or digit, offset: 0x00000002")
      checkError("P106751991167301D", "illegal duration, offset: 0x00000010")
      checkError("P1067519911673000D", "illegal duration, offset: 0x00000011")
      checkError("P-106751991167301D", "illegal duration, offset: 0x00000011")
      checkError("P1DX1H", "expected 'T', offset: 0x00000003")
      checkError("P1DTXH", "expected '-' or digit, offset: 0x00000004")
      checkError("P1DT-XH", "expected digit, offset: 0x00000005")
      checkError("P1DT1XH", "expected 'H' or 'M' or 'S' or '.' or digit, offset: 0x00000005")
      checkError("P0DT2562047788015216H", "illegal duration, offset: 0x00000014")
      checkError("P0DT-2562047788015216H", "illegal duration, offset: 0x00000015")
      checkError("P0DT153722867280912931M", "illegal duration, offset: 0x00000016")
      checkError("P0DT-153722867280912931M", "illegal duration, offset: 0x00000017")
      checkError("P0DT9223372036854775808S", "illegal duration, offset: 0x00000017")
      checkError("P0DT92233720368547758000S", "illegal duration, offset: 0x00000017")
      checkError("P0DT-9223372036854775809S", "illegal duration, offset: 0x00000017")
      checkError("P1DT1HXM", "expected '-' or digit, offset: 0x00000006")
      checkError("P1DT1H-XM", "expected digit, offset: 0x00000007")
      checkError("P1DT1H1XM", "expected 'M' or 'S' or '.' or digit, offset: 0x00000007")
      checkError("P0DT0H153722867280912931M", "illegal duration, offset: 0x00000018")
      checkError("P0DT0H-153722867280912931M", "illegal duration, offset: 0x00000019")
      checkError("P0DT0H9223372036854775808S", "illegal duration, offset: 0x00000019")
      checkError("P0DT0H92233720368547758000S", "illegal duration, offset: 0x00000019")
      checkError("P0DT0H-9223372036854775809S", "illegal duration, offset: 0x00000019")
      checkError("P1DT1H1MXS", "expected '-' or digit, offset: 0x00000008")
      checkError("P1DT1H1M-XS", "expected digit, offset: 0x00000009")
      checkError("P1DT1H1M0XS", "expected 'S' or '.' or digit, offset: 0x00000009")
      checkError("P1DT1H1M0.XS", "expected 'S' or digit, offset: 0x0000000a")
      checkError("P1DT1H1M0.012345678XS", "expected 'S', offset: 0x00000013")
      checkError("P1DT1H1M0.0123456789S", "expected 'S', offset: 0x00000013")
      checkError("P0DT0H0M9223372036854775808S", "illegal duration, offset: 0x0000001b")
      checkError("P0DT0H0M92233720368547758080S", "illegal duration, offset: 0x0000001b")
      checkError("P0DT0H0M-9223372036854775809S", "illegal duration, offset: 0x0000001b")
      checkError("P106751991167300DT24H", "illegal duration, offset: 0x00000014")
      checkError("P0DT2562047788015215H60M", "illegal duration, offset: 0x00000017")
      checkError("P0DT0H153722867280912930M60S", "illegal duration, offset: 0x0000001b")
      checkError("PT-9223372036854775808.5S", "illegal duration, offset: 0x00000018")
      checkError("PT-2562047788015215H-30M-8.000000001S", "illegal duration, offset: 0x00000024")
    }
    "throw parsing exception for empty input and illegal or broken Duration string" in {
      def checkError(json: String, error: String): Unit = {
        assertReaderError(json, error)(_.readDuration(null))
        assertReaderError(json, error)(_.readKeyAsDuration())
      }

      checkError(""""""", "unexpected end of input, offset: 0x00000001")
      checkError("""""""", "expected 'P' or '-', offset: 0x00000001")
      checkError(""""-"""", "expected 'P', offset: 0x00000002")
      checkError(""""PXD"""", "expected '-' or digit, offset: 0x00000002")
      checkError(""""PT0SX""", """expected '"', offset: 0x00000005""")
      checkError(""""P-XD"""", "expected digit, offset: 0x00000003")
      checkError(""""P1XD"""", "expected 'D' or digit, offset: 0x00000003")
      checkError(""""P1M"""", "expected 'D' or digit, offset: 0x00000003")
      checkError(""""-P2M"""", "expected 'D' or digit, offset: 0x00000004")
      checkError(""""P1H"""", "expected 'D' or digit, offset: 0x00000003")
      checkError(""""P1S"""", "expected 'D' or digit, offset: 0x00000003")
      checkError(""""P1.5S"""", "expected 'D' or digit, offset: 0x00000003")
      checkError(""""P106751991167301D"""", "illegal duration, offset: 0x00000011")
      checkError(""""P1067519911673000D"""", "illegal duration, offset: 0x00000012")
      checkError(""""P-106751991167301D"""", "illegal duration, offset: 0x00000012")
      checkError(""""P1DX1H"""", """expected 'T' or '"', offset: 0x00000004""")
      checkError(""""P1DTXH"""", "expected '-' or digit, offset: 0x00000005")
      checkError(""""P1DT-XH"""", "expected digit, offset: 0x00000006")
      checkError(""""P1DT1XH"""", "expected 'H' or 'M' or 'S' or '.' or digit, offset: 0x00000006")
      checkError(""""P0DT2562047788015216H"""", "illegal duration, offset: 0x00000015")
      checkError(""""P0DT-2562047788015216H"""", "illegal duration, offset: 0x00000016")
      checkError(""""P0DT153722867280912931M"""", "illegal duration, offset: 0x00000017")
      checkError(""""P0DT-153722867280912931M"""", "illegal duration, offset: 0x00000018")
      checkError(""""P0DT9223372036854775808S"""", "illegal duration, offset: 0x00000018")
      checkError(""""P0DT92233720368547758000S"""", "illegal duration, offset: 0x00000018")
      checkError(""""P0DT-9223372036854775809S"""", "illegal duration, offset: 0x00000018")
      checkError(""""P1DT1HXM"""", """expected '"' or '-' or digit, offset: 0x00000007""")
      checkError(""""P1DT1H-XM"""", "expected digit, offset: 0x00000008")
      checkError(""""P1DT1H1XM"""", "expected 'M' or 'S' or '.' or digit, offset: 0x00000008")
      checkError(""""P0DT0H153722867280912931M"""", "illegal duration, offset: 0x00000019")
      checkError(""""P0DT0H-153722867280912931M"""", "illegal duration, offset: 0x0000001a")
      checkError(""""P0DT0H9223372036854775808S"""", "illegal duration, offset: 0x0000001a")
      checkError(""""P0DT0H92233720368547758000S"""", "illegal duration, offset: 0x0000001a")
      checkError(""""P0DT0H-9223372036854775809S"""", "illegal duration, offset: 0x0000001a")
      checkError(""""P1DT1H1MXS"""", """expected '"' or '-' or digit, offset: 0x00000009""")
      checkError(""""P1DT1H1M-XS"""", "expected digit, offset: 0x0000000a")
      checkError(""""P1DT1H1M0XS"""", "expected 'S' or '.' or digit, offset: 0x0000000a")
      checkError(""""P1DT1H1M0.XS"""", "expected 'S' or digit, offset: 0x0000000b")
      checkError(""""P1DT1H1M0.012345678XS"""", "expected 'S', offset: 0x00000014")
      checkError(""""P1DT1H1M0.0123456789S"""", "expected 'S', offset: 0x00000014")
      checkError(""""P0DT0H0M9223372036854775808S"""", "illegal duration, offset: 0x0000001c")
      checkError(""""P0DT0H0M92233720368547758080S"""", "illegal duration, offset: 0x0000001c")
      checkError(""""P0DT0H0M-9223372036854775809S"""", "illegal duration, offset: 0x0000001c")
      checkError(""""P106751991167300DT24H"""", "illegal duration, offset: 0x00000015")
      checkError(""""P0DT2562047788015215H60M"""", "illegal duration, offset: 0x00000018")
      checkError(""""P0DT0H153722867280912930M60S"""", "illegal duration, offset: 0x0000001c")
      checkError(""""PT-9223372036854775808.5S"""", "illegal duration, offset: 0x00000019")
      checkError(""""PT-2562047788015215H-30M-8.000000001S"""", "illegal duration, offset: 0x00000025")
    }
  }
  "JsonReader.readInstant and JsonReader.readKeyAsInstant" should {
    "don't parse null value" in {
      assert(intercept[JsonReaderException](reader("null ").readBytesAsInstant())
        .getMessage.startsWith("""expected '-' or '+' or digit, offset: 0x00000000"""))
      assert(intercept[JsonReaderException](reader("null").readInstant(null))
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
      assert(intercept[JsonReaderException](reader("null").readKeyAsInstant())
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
    }
    "return supplied default value instead of null value" in {
      val default = Instant.parse("2008-01-20T07:24:33Z")
      reader("null").readInstant(default) shouldBe default
    }
    "parse Instant from a string representation according to ISO-8601 format" in {
      def check(s: String, ws: String): Unit = {
        val x = try {
          Instant.parse(s)
        } catch {
          case _: DateTimeParseException => OffsetDateTime.parse(s).toInstant
        }
        readBytesFully(s)(_.readBytesAsInstant()) shouldBe x
        reader(s"""$ws"$s"""").readInstant(null) shouldBe x
        reader(s"""$ws"$s": """).readKeyAsInstant() shouldBe x
      }

      forAll(genWhitespaces) { ws =>
        check("+999999999-12-31T23:59:59.999999999Z", ws)
        check("-999999999-01-01T00:00:00Z", ws)
        check("0000-01-01T00:00:00Z", ws)
        check("9999-12-31T23:59:59Z", ws)
        check("1900-02-28T23:59:59Z", ws)
        check("1900-03-01T00:00:00-18:00", ws)
        check("2000-02-29T23:59:59+18:00", ws)
        check("2024-02-29T12:00:00.5Z", ws)
        check("2008-01-01T07:24:33Z", ws)
        check("2008-01-01T07:24:33.Z", ws)
        check("2008-01-01T07:24:33.123Z", ws)
        check("2008-01-01T07:24:33.123456Z", ws)
        check("2008-01-01T07:24:33.123456789Z", ws)
        check("2008-01-01T07:24:33.123456789+11:22:33", ws)
        check("2008-01-01T07:24:33.123456789-11:22:33", ws)
      }
      forAll(genInstant, genWhitespaces, minSuccessful(10000)) { (x, ws) =>
        val s = x.toString
        readBytesFully(s)(_.readBytesAsInstant()) shouldBe x
        reader(s"""$ws"$s"""").readInstant(null) shouldBe x
        reader(s"""$ws"$s": """).readKeyAsInstant() shouldBe x
      }
      forAll(genOffsetDateTime, genWhitespaces, minSuccessful(10000)) { (x, ws) =>
        val xx = if (x.getSecond == 0) x.plusSeconds(1) else x
        val s = xx.toString
        val y = xx.toInstant
        readBytesFully(s)(_.readBytesAsInstant()) shouldBe y
        reader(s"""$ws"$s"""").readInstant(null) shouldBe y
        reader(s"""$ws"$s": """).readKeyAsInstant() shouldBe y
      }
    }
    "throw parsing exception for empty input and illegal or broken Instant bytes" in {
      def checkError(json: String, error: String): Unit = {
        assertReaderError(json, error)(_.readBytesAsInstant())
      }

      checkError("", "unexpected end of input, offset: 0x00000000")
      checkError("2008-01-20T07:24:33", "unexpected end of input, offset: 0x00000013")
      checkError("+1000000000=01-20T07:24:33Z", "expected '-', offset: 0x0000000b")
      checkError("-0000-01-20T07:24:33Z", "illegal year, offset: 0x00000004")
      checkError("+1000000001-01-20T07:24:33Z", "illegal year, offset: 0x0000000a")
      checkError("+1000000000-12-31T23:59:59-00:01", "illegal timezone offset, offset: 0x0000001f")
      checkError("-1000000000-01-01T00:00:00+00:01", "illegal timezone offset, offset: 0x0000001f")
      checkError("+4000000000-01-20T07:24:33Z", "illegal year, offset: 0x0000000a")
      checkError("+9999999999-01-20T07:24:33Z", "illegal year, offset: 0x0000000a")
      checkError("-1000000001-01-20T07:24:33Z", "illegal year, offset: 0x0000000a")
      checkError("-4000000000-01-20T07:24:33Z", "illegal year, offset: 0x0000000a")
      checkError("-9999999999-01-20T07:24:33Z", "illegal year, offset: 0x0000000a")
      checkError("2008-00-20T07:24:33Z", "illegal month, offset: 0x00000006")
      checkError("2008-13-20T07:24:33Z", "illegal month, offset: 0x00000006")
      checkError("2008-01-00T07:24:33Z", "illegal day, offset: 0x00000009")
      checkError("2008-01-32T07:24:33Z", "illegal day, offset: 0x00000009")
      checkError("2007-02-29T07:24:33Z", "illegal day, offset: 0x00000009")
      checkError("2008-02-30T07:24:33Z", "illegal day, offset: 0x00000009")
      checkError("2008-03-32T07:24:33Z", "illegal day, offset: 0x00000009")
      checkError("2008-04-31T07:24:33Z", "illegal day, offset: 0x00000009")
      checkError("2008-05-32T07:24:33Z", "illegal day, offset: 0x00000009")
      checkError("2008-06-31T07:24:33Z", "illegal day, offset: 0x00000009")
      checkError("2008-07-32T07:24:33Z", "illegal day, offset: 0x00000009")
      checkError("2008-08-32T07:24:33Z", "illegal day, offset: 0x00000009")
      checkError("2008-09-31T07:24:33Z", "illegal day, offset: 0x00000009")
      checkError("2008-10-32T07:24:33Z", "illegal day, offset: 0x00000009")
      checkError("2008-11-31T07:24:33Z", "illegal day, offset: 0x00000009")
      checkError("2008-12-32T07:24:33Z", "illegal day, offset: 0x00000009")
      checkError("2008-01-20T24:24:33Z", "illegal hour, offset: 0x0000000c")
      checkError("2008-01-20T24:24Z", "illegal hour, offset: 0x0000000c")
      checkError("2008-01-20T07:24+18:01", "expected ':', offset: 0x00000010")
      checkError("2008-01-20T07:24:33-18:01", "illegal timezone offset, offset: 0x00000018")
      checkError("2008-01-20T07:60:33Z", "illegal minute, offset: 0x0000000f")
      checkError("2008-01-20T07:24:60Z", "illegal second, offset: 0x00000012")
      checkError("2008-01-20T07:24:33.+20:10", "illegal timezone offset hour, offset: 0x00000016")
      checkError("2008-01-20T07:24:33.+10:60", "illegal timezone offset minute, offset: 0x00000019")
      checkError("2008-01-20T07:24:33.+10:10:60", "illegal timezone offset second, offset: 0x0000001c")
      checkError("2008-01-20T07:24:33.+18:00:01", "illegal timezone offset, offset: 0x0000001c")
      checkError("2008-01-20T07:24:33.-18:00:01", "illegal timezone offset, offset: 0x0000001c")
      forAll(genISO8859Char, minSuccessful(100)) { ch =>
        val nonNumber = if (ch >= '0' && ch <= '9' || ch == '-' || ch == '+') 'X' else ch
        val nonDigit = if (ch >= '0' && ch <= '9') 'X' else ch
        val nonDigitOrSignOrZ= if (ch >= '0' && ch <= '9' || ch == '+' || ch == '-' || ch == 'Z') 'X' else ch
        val nonDigitOrDash= if (ch >= '0' && ch <= '9' || ch == '-') 'X' else ch
        val nonDash = if (ch == '-') 'X' else ch
        val nonT = if (ch == 'T') 'X' else ch
        val nonColon = if (ch == ':') 'X' else ch
        val nonDotOrSignOrZ = if (ch == '.' || ch == '+' || ch == '-' || ch == 'Z') 'X' else ch
        val nonSignOrZ = if (ch == '+' || ch == '-' || ch == 'Z') 'X' else ch
        checkError(s"${nonNumber}008-01-20T07:24:33Z", "expected '-' or '+' or digit, offset: 0x00000000")
        checkError(s"2${nonDigit}08-01-20T07:24:33Z", "expected digit, offset: 0x00000001")
        checkError(s"20${nonDigit}8-01-20T07:24:33Z", "expected digit, offset: 0x00000002")
        checkError(s"200${nonDigit}-01-20T07:24:33Z", "expected digit, offset: 0x00000003")
        checkError(s"2008${nonDash}01-20T07:24:33Z", "expected '-', offset: 0x00000004")
        checkError(s"2008-${nonDigit}0-20T07:24:33Z", "expected digit, offset: 0x00000005")
        checkError(s"2008-0${nonDigit}-20T07:24:33Z", "expected digit, offset: 0x00000006")
        checkError(s"2008-01${nonDash}20T07:24:33Z", "expected '-', offset: 0x00000007")
        checkError(s"2008-01-${nonDigit}0T07:24:33Z", "expected digit, offset: 0x00000008")
        checkError(s"2008-01-2${nonDigit}T07:24:33Z", "expected digit, offset: 0x00000009")
        checkError(s"2008-01-20${nonT}07:24:33Z", "expected 'T', offset: 0x0000000a")
        checkError(s"2008-01-20T${nonDigit}7:24:33Z", "expected digit, offset: 0x0000000b")
        checkError(s"2008-01-20T0${nonDigit}:24:33Z", "expected digit, offset: 0x0000000c")
        checkError(s"2008-01-20T07${nonColon}24:33Z", "expected ':', offset: 0x0000000d")
        checkError(s"2008-01-20T07:${nonDigit}4:33Z", "expected digit, offset: 0x0000000e")
        checkError(s"2008-01-20T07:2${nonDigit}:33Z", "expected digit, offset: 0x0000000f")
        checkError(s"2008-01-20T07:24${nonColon}33Z", "expected ':', offset: 0x00000010")
        checkError(s"2008-01-20T07:24:${nonDigit}3Z", "expected digit, offset: 0x00000011")
        checkError(s"2008-01-20T07:24:3${nonDigit}Z", "expected digit, offset: 0x00000012")
        checkError(s"2008-01-20T07:24:33${nonDotOrSignOrZ}", "expected '.' or '+' or '-' or 'Z', offset: 0x00000013")
        checkError(s"2008-01-20T07:24:33.${nonDigitOrSignOrZ}", "expected '+' or '-' or 'Z' or digit, offset: 0x00000014")
        checkError(s"2008-01-20T07:24:33.000${nonDigitOrSignOrZ}", "expected '+' or '-' or 'Z' or digit, offset: 0x00000017")
        checkError(s"2008-01-20T07:24:33.123456789${nonSignOrZ}", "expected '+' or '-' or 'Z', offset: 0x0000001d")
        checkError(s"2008-01-20T07:24:33+${nonDigit}0", "expected digit, offset: 0x00000014")
        checkError(s"2008-01-20T07:24:33-${nonDigit}0", "expected digit, offset: 0x00000014")
        checkError(s"2008-01-20T07:24:33.+${nonDigit}0", "expected digit, offset: 0x00000015")
        checkError(s"2008-01-20T07:24:33.+1${nonDigit}", "expected digit, offset: 0x00000016")
        checkError(s"2008-01-20T07:24:33.+10:${nonDigit}0", "expected digit, offset: 0x00000018")
        checkError(s"2008-01-20T07:24:33.+10:1${nonDigit}", "expected digit, offset: 0x00000019")
        checkError(s"2008-01-20T07:24:33.+10:10:${nonDigit}0", "expected digit, offset: 0x0000001b")
        checkError(s"2008-01-20T07:24:33.+10:10:1${nonDigit}", "expected digit, offset: 0x0000001c")
        checkError(s"+${nonDigit}0000-01-20T07:24:33Z", "expected digit, offset: 0x00000001")
        checkError(s"+1${nonDigit}000-01-20T07:24:33Z", "expected digit, offset: 0x00000002")
        checkError(s"+10${nonDigit}00-01-20T07:24:33Z", "expected digit, offset: 0x00000003")
        checkError(s"+100${nonDigit}0-01-20T07:24:33Z", "expected digit, offset: 0x00000004")
        checkError(s"+1000${nonDigit}-01-20T07:24:33Z", "expected digit, offset: 0x00000005")
        checkError(s"-1000${nonDigitOrDash}-01-20T07:24:33Z", "expected '-' or digit, offset: 0x00000005")
        checkError(s"+10000${nonDigitOrDash}-01-20T07:24:33Z", "expected '-' or digit, offset: 0x00000006")
        checkError(s"+100000${nonDigitOrDash}-01-20T07:24:33Z", "expected '-' or digit, offset: 0x00000007")
        checkError(s"+1000000${nonDigitOrDash}-01-20T07:24:33Z", "expected '-' or digit, offset: 0x00000008")
        checkError(s"+10000000${nonDigitOrDash}-01-20T07:24:33Z", "expected '-' or digit, offset: 0x00000009")
        checkError(s"+100000000${nonDigitOrDash}-01-20T07:24:33Z", "expected '-' or digit, offset: 0x0000000a")
      }
    }
    "throw parsing exception for empty input and illegal or broken Instant string" in {
      def checkError(json: String, error: String): Unit = {
        assertReaderError(json, error)(_.readInstant(null))
        assertReaderError(json, error)(_.readKeyAsInstant())
      }

      checkError(""""""", "unexpected end of input, offset: 0x00000001")
      checkError(""""2008-01-20T07:24:33Z""", "unexpected end of input, offset: 0x00000015")
      checkError(""""+1000000000=01-20T07:24:33Z"""", "expected '-', offset: 0x0000000c")
      checkError(""""-0000-01-20T07:24:33Z"""", "illegal year, offset: 0x00000005")
      checkError(""""+1000000001-01-20T07:24:33Z"""", "illegal year, offset: 0x0000000b")
      checkError(""""+1000000000-12-31T23:59:59-00:01"""", "illegal timezone offset, offset: 0x00000020")
      checkError(""""-1000000000-01-01T00:00:00+00:01"""", "illegal timezone offset, offset: 0x00000020")
      checkError(""""+4000000000-01-20T07:24:33Z"""", "illegal year, offset: 0x0000000b")
      checkError(""""+9999999999-01-20T07:24:33Z"""", "illegal year, offset: 0x0000000b")
      checkError(""""-1000000001-01-20T07:24:33Z"""", "illegal year, offset: 0x0000000b")
      checkError(""""-4000000000-01-20T07:24:33Z"""", "illegal year, offset: 0x0000000b")
      checkError(""""-9999999999-01-20T07:24:33Z"""", "illegal year, offset: 0x0000000b")
      checkError(""""2008-00-20T07:24:33Z"""", "illegal month, offset: 0x00000007")
      checkError(""""2008-13-20T07:24:33Z"""", "illegal month, offset: 0x00000007")
      checkError(""""2008-01-00T07:24:33Z"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-01-32T07:24:33Z"""", "illegal day, offset: 0x0000000a")
      checkError(""""2007-02-29T07:24:33Z"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-02-30T07:24:33Z"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-03-32T07:24:33Z"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-04-31T07:24:33Z"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-05-32T07:24:33Z"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-06-31T07:24:33Z"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-07-32T07:24:33Z"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-08-32T07:24:33Z"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-09-31T07:24:33Z"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-10-32T07:24:33Z"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-11-31T07:24:33Z"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-12-32T07:24:33Z"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-01-20T24:24:33Z"""", "illegal hour, offset: 0x0000000d")
      checkError(""""2008-01-20T24:24Z"""", "illegal hour, offset: 0x0000000d")
      checkError(""""2008-01-20T07:24+18:01"""", "expected ':', offset: 0x00000011")
      checkError(""""2008-01-20T07:24:33-18:01"""", "illegal timezone offset, offset: 0x00000019")
      checkError(""""2008-01-20T07:60:33Z"""", "illegal minute, offset: 0x00000010")
      checkError(""""2008-01-20T07:24:60Z"""", "illegal second, offset: 0x00000013")
      checkError(""""2008-01-20T07:24:33.+20:10"""", "illegal timezone offset hour, offset: 0x00000017")
      checkError(""""2008-01-20T07:24:33.+10:60"""", "illegal timezone offset minute, offset: 0x0000001a")
      checkError(""""2008-01-20T07:24:33.+10:10:60"""", "illegal timezone offset second, offset: 0x0000001d")
      checkError(""""2008-01-20T07:24:33.+18:00:01"""", "illegal timezone offset, offset: 0x0000001d")
      checkError(""""2008-01-20T07:24:33.-18:00:01"""", "illegal timezone offset, offset: 0x0000001d")
      forAll(genISO8859Char, minSuccessful(100)) { ch =>
        val nonNumber = if (ch >= '0' && ch <= '9' || ch == '-' || ch == '+') 'X' else ch
        val nonDigit = if (ch >= '0' && ch <= '9') 'X' else ch
        val nonDigitOrSignOrZ= if (ch >= '0' && ch <= '9' || ch == '+' || ch == '-' || ch == 'Z') 'X' else ch
        val nonDigitOrDash= if (ch >= '0' && ch <= '9' || ch == '-') 'X' else ch
        val nonDash = if (ch == '-') 'X' else ch
        val nonDoubleQuotes = if (ch == '"') 'X' else ch
        val nonT = if (ch == 'T') 'X' else ch
        val nonColon = if (ch == ':') 'X' else ch
        val nonDotOrSignOrZ = if (ch == '.' || ch == '+' || ch == '-' || ch == 'Z') 'X' else ch
        val nonSignOrZ = if (ch == '+' || ch == '-' || ch == 'Z') 'X' else ch
        val nonColonOrDoubleQuotes = if (ch == ':' || ch == '"') 'X' else ch
        checkError(s""""${nonNumber}008-01-20T07:24:33Z"""", "expected '-' or '+' or digit, offset: 0x00000001")
        checkError(s""""2${nonDigit}08-01-20T07:24:33Z"""", "expected digit, offset: 0x00000002")
        checkError(s""""20${nonDigit}8-01-20T07:24:33Z"""", "expected digit, offset: 0x00000003")
        checkError(s""""200${nonDigit}-01-20T07:24:33Z"""", "expected digit, offset: 0x00000004")
        checkError(s""""2008${nonDash}01-20T07:24:33Z"""", "expected '-', offset: 0x00000005")
        checkError(s""""2008-${nonDigit}0-20T07:24:33Z"""", "expected digit, offset: 0x00000006")
        checkError(s""""2008-0${nonDigit}-20T07:24:33Z"""", "expected digit, offset: 0x00000007")
        checkError(s""""2008-01${nonDash}20T07:24:33Z"""", "expected '-', offset: 0x00000008")
        checkError(s""""2008-01-${nonDigit}0T07:24:33Z"""", "expected digit, offset: 0x00000009")
        checkError(s""""2008-01-2${nonDigit}T07:24:33Z"""", "expected digit, offset: 0x0000000a")
        checkError(s""""2008-01-20${nonT}07:24:33Z"""", "expected 'T', offset: 0x0000000b")
        checkError(s""""2008-01-20T${nonDigit}7:24:33Z"""", "expected digit, offset: 0x0000000c")
        checkError(s""""2008-01-20T0${nonDigit}:24:33Z"""", "expected digit, offset: 0x0000000d")
        checkError(s""""2008-01-20T07${nonColon}24:33Z"""", "expected ':', offset: 0x0000000e")
        checkError(s""""2008-01-20T07:${nonDigit}4:33Z"""", "expected digit, offset: 0x0000000f")
        checkError(s""""2008-01-20T07:2${nonDigit}:33Z"""", "expected digit, offset: 0x00000010")
        checkError(s""""2008-01-20T07:24${nonColon}33Z"""", "expected ':', offset: 0x00000011")
        checkError(s""""2008-01-20T07:24:${nonDigit}3Z"""", "expected digit, offset: 0x00000012")
        checkError(s""""2008-01-20T07:24:3${nonDigit}Z"""", "expected digit, offset: 0x00000013")
        checkError(s""""2008-01-20T07:24:33${nonDotOrSignOrZ}"""", "expected '.' or '+' or '-' or 'Z', offset: 0x00000014")
        checkError(s""""2008-01-20T07:24:33Z${nonDoubleQuotes}"""", """expected '"', offset: 0x00000015""")
        checkError(s""""2008-01-20T07:24:33.${nonDigitOrSignOrZ}"""", "expected '+' or '-' or 'Z' or digit, offset: 0x00000015")
        checkError(s""""2008-01-20T07:24:33.000${nonDigitOrSignOrZ}"""", "expected '+' or '-' or 'Z' or digit, offset: 0x00000018")
        checkError(s""""2008-01-20T07:24:33.123456789${nonSignOrZ}"""", "expected '+' or '-' or 'Z', offset: 0x0000001e")
        checkError(s""""2008-01-20T07:24:33+${nonDigit}0"""", "expected digit, offset: 0x00000015")
        checkError(s""""2008-01-20T07:24:33-${nonDigit}0"""", "expected digit, offset: 0x00000015")
        checkError(s""""2008-01-20T07:24:33.+${nonDigit}0"""", "expected digit, offset: 0x00000016")
        checkError(s""""2008-01-20T07:24:33.+1${nonDigit}"""", "expected digit, offset: 0x00000017")
        checkError(s""""2008-01-20T07:24:33.+10${nonColonOrDoubleQuotes}"""", """expected ':' or '"', offset: 0x00000018""")
        checkError(s""""2008-01-20T07:24:33.+10:${nonDigit}0"""", "expected digit, offset: 0x00000019")
        checkError(s""""2008-01-20T07:24:33.+10:1${nonDigit}"""", "expected digit, offset: 0x0000001a")
        checkError(s""""2008-01-20T07:24:33.+10:10${nonColonOrDoubleQuotes}10"""", """expected ':' or '"', offset: 0x0000001b""")
        checkError(s""""2008-01-20T07:24:33.+10:10:${nonDigit}0"""", "expected digit, offset: 0x0000001c")
        checkError(s""""2008-01-20T07:24:33.+10:10:1${nonDigit}"""", "expected digit, offset: 0x0000001d")
        checkError(s""""+${nonDigit}0000-01-20T07:24:33Z"""", "expected digit, offset: 0x00000002")
        checkError(s""""+1${nonDigit}000-01-20T07:24:33Z"""", "expected digit, offset: 0x00000003")
        checkError(s""""+10${nonDigit}00-01-20T07:24:33Z"""", "expected digit, offset: 0x00000004")
        checkError(s""""+100${nonDigit}0-01-20T07:24:33Z"""", "expected digit, offset: 0x00000005")
        checkError(s""""+1000${nonDigit}-01-20T07:24:33Z"""", "expected digit, offset: 0x00000006")
        checkError(s""""-1000${nonDigitOrDash}-01-20T07:24:33Z"""", "expected '-' or digit, offset: 0x00000006")
        checkError(s""""+10000${nonDigitOrDash}-01-20T07:24:33Z"""", "expected '-' or digit, offset: 0x00000007")
        checkError(s""""+100000${nonDigitOrDash}-01-20T07:24:33Z"""", "expected '-' or digit, offset: 0x00000008")
        checkError(s""""+1000000${nonDigitOrDash}-01-20T07:24:33Z"""", "expected '-' or digit, offset: 0x00000009")
        checkError(s""""+10000000${nonDigitOrDash}-01-20T07:24:33Z"""", "expected '-' or digit, offset: 0x0000000a")
        checkError(s""""+100000000${nonDigitOrDash}-01-20T07:24:33Z"""", "expected '-' or digit, offset: 0x0000000b")
      }
    }
  }
  "JsonReader.readLocalDate and JsonReader.readKeyAsLocalDate" should {
    "don't parse null value" in {
      assert(intercept[JsonReaderException](reader("null ").readBytesAsLocalDate())
        .getMessage.startsWith("""expected '-' or '+' or digit, offset: 0x00000000"""))
      assert(intercept[JsonReaderException](reader("null").readLocalDate(null))
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
      assert(intercept[JsonReaderException](reader("null").readKeyAsLocalDate())
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
    }
    "return supplied default value instead of null value" in {
      val default = LocalDate.parse("2008-01-20")
      reader("null").readLocalDate(default) shouldBe default
    }
    "parse LocalDate from a string representation according to ISO-8601 format" in {
      def check(x: LocalDate, ws: String): Unit = {
        val s = x.toString
        readBytesFully(s)(_.readBytesAsLocalDate()) shouldBe x
        reader(s"""$ws"$s"""").readLocalDate(null) shouldBe x
        reader(s"""$ws"$s"}]""").readLocalDate(null) shouldBe x // enough bytes after the value to enable the fast path
        reader(s"""$ws"$s":""").readKeyAsLocalDate() shouldBe x
      }

      forAll(genWhitespaces) { ws =>
        check(LocalDate.of(999999999, 12, 31), ws)
        check(LocalDate.of(-999999999, 1, 1), ws)
        check(LocalDate.of(2008, 1, 2), ws)
      }
      val r = reader("2008-01-02\"xx") // a double quote after bytes is not consumed
      r.readBytesAsLocalDate() shouldBe LocalDate.of(2008, 1, 2)
      r.nextByte() shouldBe '"'
      forAll(genLocalDate, genWhitespaces, minSuccessful(10000))(check)
    }
    "throw parsing exception for empty input and illegal or broken LocalDate bytes" in {
      def checkError(json: String, error: String): Unit =
        assertReaderError(json, error)(_.readBytesAsLocalDate())

      checkError("", "unexpected end of input, offset: 0x00000000")
      checkError("2008-01-2", "unexpected end of input, offset: 0x00000009")
      checkError("+1000000000-01-20", "expected '-', offset: 0x0000000a")
      checkError("-1000000000-01-20", "expected '-', offset: 0x0000000a")
      checkError("-0000-01-20", "illegal year, offset: 0x00000004")
      checkError("2008-00-20", "illegal month, offset: 0x00000006")
      checkError("2008-13-20", "illegal month, offset: 0x00000006")
      checkError("2008-01-00", "illegal day, offset: 0x00000009")
      checkError("2008-01-32", "illegal day, offset: 0x00000009")
      checkError("2007-02-29", "illegal day, offset: 0x00000009")
      checkError("2008-02-30", "illegal day, offset: 0x00000009")
      checkError("2008-03-32", "illegal day, offset: 0x00000009")
      checkError("2008-04-31", "illegal day, offset: 0x00000009")
      checkError("2008-05-32", "illegal day, offset: 0x00000009")
      checkError("2008-06-31", "illegal day, offset: 0x00000009")
      checkError("2008-07-32", "illegal day, offset: 0x00000009")
      checkError("2008-08-32", "illegal day, offset: 0x00000009")
      checkError("2008-09-31", "illegal day, offset: 0x00000009")
      checkError("2008-10-32", "illegal day, offset: 0x00000009")
      checkError("2008-11-31", "illegal day, offset: 0x00000009")
      checkError("2008-12-32", "illegal day, offset: 0x00000009")
      forAll(genISO8859Char, minSuccessful(100)) { ch =>
        val nonNumber = if (ch >= '0' && ch <= '9' || ch == '-' || ch == '+') 'X' else ch
        val nonDigit = if (ch >= '0' && ch <= '9') 'X' else ch
        val nonDigitOrDash = if (ch >= '0' && ch <= '9' || ch == '-') 'X' else ch
        val nonDash = if (ch == '-') 'X' else ch
        checkError(s"${nonNumber}008-01-20", "expected '-' or '+' or digit, offset: 0x00000000")
        checkError(s"2${nonDigit}08-01-20", "expected digit, offset: 0x00000001")
        checkError(s"20${nonDigit}8-01-20", "expected digit, offset: 0x00000002")
        checkError(s"200${nonDigit}-01-20", "expected digit, offset: 0x00000003")
        checkError(s"2008${nonDash}01-20", "expected '-', offset: 0x00000004")
        checkError(s"+${nonDigit}0000-01-20", "expected digit, offset: 0x00000001")
        checkError(s"+1${nonDigit}000-01-20", "expected digit, offset: 0x00000002")
        checkError(s"+10${nonDigit}00-01-20", "expected digit, offset: 0x00000003")
        checkError(s"+100${nonDigit}0-01-20", "expected digit, offset: 0x00000004")
        checkError(s"+1000${nonDigit}-01-20", "expected digit, offset: 0x00000005")
        checkError(s"-1000${nonDigitOrDash}-01-20", "expected '-' or digit, offset: 0x00000005")
        checkError(s"+10000${nonDigitOrDash}-01-20", "expected '-' or digit, offset: 0x00000006")
        checkError(s"+100000${nonDigitOrDash}-01-20", "expected '-' or digit, offset: 0x00000007")
        checkError(s"+1000000${nonDigitOrDash}-01-20", "expected '-' or digit, offset: 0x00000008")
        checkError(s"+10000000${nonDigitOrDash}-01-20", "expected '-' or digit, offset: 0x00000009")
        checkError(s"+999999999${nonDash}01-20", "expected '-', offset: 0x0000000a")
        checkError(s"2008-${nonDigit}1-20", "expected digit, offset: 0x00000005")
        checkError(s"2008-0${nonDigit}-20", "expected digit, offset: 0x00000006")
        checkError(s"2008-01${nonDash}20", "expected '-', offset: 0x00000007")
        checkError(s"2008-01-${nonDigit}0", "expected digit, offset: 0x00000008")
        checkError(s"2008-01-2${nonDigit}", "expected digit, offset: 0x00000009")
      }
    }
    "throw parsing exception for empty input and illegal or broken LocalDate string" in {
      def checkError(json: String, error: String): Unit = {
        assertReaderError(json, error)(_.readLocalDate(null))
        assertReaderError(json, error)(_.readKeyAsLocalDate())
      }

      checkError(""""""", "unexpected end of input, offset: 0x00000001")
      checkError(""""2008-01-20""", "unexpected end of input, offset: 0x0000000b")
      checkError(""""+1000000000-01-20"""", "expected '-', offset: 0x0000000b")
      checkError(""""-1000000000-01-20"""", "expected '-', offset: 0x0000000b")
      checkError(""""-0000-01-20"""", "illegal year, offset: 0x00000005")
      checkError(""""2008-00-20"""", "illegal month, offset: 0x00000007")
      checkError(""""2008-13-20"""", "illegal month, offset: 0x00000007")
      checkError(""""2008-01-00"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-01-32"""", "illegal day, offset: 0x0000000a")
      checkError(""""2007-02-29"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-02-30"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-03-32"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-04-31"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-05-32"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-06-31"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-07-32"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-08-32"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-09-31"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-10-32"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-11-31"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-12-32"""", "illegal day, offset: 0x0000000a")
      forAll(genISO8859Char, minSuccessful(100)) { ch =>
        val nonNumber = if (ch >= '0' && ch <= '9' || ch == '-' || ch == '+') 'X' else ch
        val nonDigit = if (ch >= '0' && ch <= '9') 'X' else ch
        val nonDigitOrDash = if (ch >= '0' && ch <= '9' || ch == '-') 'X' else ch
        val nonDash = if (ch == '-') 'X' else ch
        val nonDoubleQuotes = if (ch == '"') 'X' else ch
        checkError(s""""${nonNumber}008-01-20"""", "expected '-' or '+' or digit, offset: 0x00000001")
        checkError(s""""2${nonDigit}08-01-20"""", "expected digit, offset: 0x00000002")
        checkError(s""""20${nonDigit}8-01-20"""", "expected digit, offset: 0x00000003")
        checkError(s""""200${nonDigit}-01-20"""", "expected digit, offset: 0x00000004")
        checkError(s""""2008${nonDash}01-20"""", "expected '-', offset: 0x00000005")
        checkError(s""""+${nonDigit}0000-01-20"""", "expected digit, offset: 0x00000002")
        checkError(s""""+1${nonDigit}000-01-20"""", "expected digit, offset: 0x00000003")
        checkError(s""""+10${nonDigit}00-01-20"""", "expected digit, offset: 0x00000004")
        checkError(s""""+100${nonDigit}0-01-20"""", "expected digit, offset: 0x00000005")
        checkError(s""""+1000${nonDigit}-01-20"""", "expected digit, offset: 0x00000006")
        checkError(s""""-1000${nonDigitOrDash}-01-20"""", "expected '-' or digit, offset: 0x00000006")
        checkError(s""""+10000${nonDigitOrDash}-01-20"""", "expected '-' or digit, offset: 0x00000007")
        checkError(s""""+100000${nonDigitOrDash}-01-20"""", "expected '-' or digit, offset: 0x00000008")
        checkError(s""""+1000000${nonDigitOrDash}-01-20"""", "expected '-' or digit, offset: 0x00000009")
        checkError(s""""+10000000${nonDigitOrDash}-01-20"""", "expected '-' or digit, offset: 0x0000000a")
        checkError(s""""+999999999${nonDash}01-20"""", "expected '-', offset: 0x0000000b")
        checkError(s""""2008-${nonDigit}1-20"""", "expected digit, offset: 0x00000006")
        checkError(s""""2008-0${nonDigit}-20"""", "expected digit, offset: 0x00000007")
        checkError(s""""2008-01${nonDash}20"""", "expected '-', offset: 0x00000008")
        checkError(s""""2008-01-${nonDigit}0"""", "expected digit, offset: 0x00000009")
        checkError(s""""2008-01-2${nonDigit}"""", "expected digit, offset: 0x0000000a")
        checkError(s""""2008-01-20${nonDoubleQuotes}"""", """expected '"', offset: 0x0000000b""")
      }
    }
  }
  "JsonReader.readLocalDateTime and JsonReader.readKeyAsLocalDateTime" should {
    "don't parse null value" in {
      assert(intercept[JsonReaderException](reader("null ").readBytesAsLocalDateTime())
        .getMessage.startsWith("""expected '-' or '+' or digit, offset: 0x00000000"""))
      assert(intercept[JsonReaderException](reader("null").readLocalDateTime(null))
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
      assert(intercept[JsonReaderException](reader("null").readKeyAsLocalDateTime())
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
    }
    "return supplied default value instead of null value" in {
      val default = LocalDateTime.parse("2008-01-20T07:24:33")
      reader("null").readLocalDateTime(default) shouldBe default
    }
    "parse LocalDateTime from a string representation according to ISO-8601 format" in {
      def check(s: String, ws: String): Unit = {
        val x = LocalDateTime.parse(s)
        readBytesFully(s)(_.readBytesAsLocalDateTime()) shouldBe x
        reader(s"""$ws"$s"""").readLocalDateTime(null) shouldBe x
        reader(s"""$ws"$s":$ws""").readKeyAsLocalDateTime() shouldBe x
      }

      forAll(genWhitespaces) { ws =>
        check("+999999999-12-31T23:59:59.999999999", ws)
        check("-999999999-01-01T00:00:00", ws)
        check("2008-01-01T07:24", ws)
        check("2008-01-01T07:24:33.", ws)
        check("2008-01-01T07:24:33.000", ws)
        check("2008-01-01T07:24:33.000000", ws)
        check("2008-01-01T07:24:33.000000000", ws)
      }
      val r = reader("2008-01-01T07:24:33Z") // a byte after seconds is not consumed
      r.readBytesAsLocalDateTime() shouldBe LocalDateTime.of(2008, 1, 1, 7, 24, 33)
      r.nextByte() shouldBe 'Z'
      val r2 = reader("2008-01-01T07:24\"xxxxx") // a double quote after minutes is not consumed
      r2.readBytesAsLocalDateTime() shouldBe LocalDateTime.of(2008, 1, 1, 7, 24)
      r2.nextByte() shouldBe '"'
      forAll(genLocalDateTime, genWhitespaces, minSuccessful(10000)) { (x, ws) =>
        val s = x.toString
        readBytesFully(s)(_.readBytesAsLocalDateTime()) shouldBe x
        reader(s"""$ws"$s"""").readLocalDateTime(null) shouldBe x
        reader(s"""$ws"$s":$ws""").readKeyAsLocalDateTime() shouldBe x
      }
    }
    "throw parsing exception for empty input and illegal or broken LocalDateTime bytes" in {
      def checkError(json: String, error: String): Unit =
        assertReaderError(json, error)(_.readBytesAsLocalDateTime())

      checkError("2008-01-20T24:24", "illegal hour, offset: 0x0000000c")
      checkError("2008-01-20T24:24\"", "illegal hour, offset: 0x0000000c")
      checkError("", "unexpected end of input, offset: 0x00000000")
      checkError("2008-01-20T07:24:3", "unexpected end of input, offset: 0x00000012")
      checkError("+1000000000-01-20T07:24:33", "expected '-', offset: 0x0000000a")
      checkError("-1000000000-01-20T07:24:33", "expected '-', offset: 0x0000000a")
      checkError("-0000-01-20T07:24:33", "illegal year, offset: 0x00000004")
      checkError("2008-00-20T07:24:33", "illegal month, offset: 0x00000006")
      checkError("2008-13-20T07:24:33", "illegal month, offset: 0x00000006")
      checkError("2008-01-00T07:24:33", "illegal day, offset: 0x00000009")
      checkError("2008-01-32T07:24:33", "illegal day, offset: 0x00000009")
      checkError("2007-02-29T07:24:33", "illegal day, offset: 0x00000009")
      checkError("2008-02-30T07:24:33", "illegal day, offset: 0x00000009")
      checkError("2008-03-32T07:24:33", "illegal day, offset: 0x00000009")
      checkError("2008-04-31T07:24:33", "illegal day, offset: 0x00000009")
      checkError("2008-05-32T07:24:33", "illegal day, offset: 0x00000009")
      checkError("2008-06-31T07:24:33", "illegal day, offset: 0x00000009")
      checkError("2008-07-32T07:24:33", "illegal day, offset: 0x00000009")
      checkError("2008-08-32T07:24:33", "illegal day, offset: 0x00000009")
      checkError("2008-09-31T07:24:33", "illegal day, offset: 0x00000009")
      checkError("2008-10-32T07:24:33", "illegal day, offset: 0x00000009")
      checkError("2008-11-31T07:24:33", "illegal day, offset: 0x00000009")
      checkError("2008-12-32T07:24:33", "illegal day, offset: 0x00000009")
      checkError("2008-01-20T24:24:33", "illegal hour, offset: 0x0000000c")
      checkError("2008-01-20T07:60:33", "illegal minute, offset: 0x0000000f")
      checkError("2008-01-20T07:24:60", "illegal second, offset: 0x00000012")
      forAll(genISO8859Char, minSuccessful(100)) { ch =>
        val nonNumber = if (ch >= '0' && ch <= '9' || ch == '-' || ch == '+') 'X' else ch
        val nonDigit = if (ch >= '0' && ch <= '9') 'X' else ch
        val nonDigitOrDash = if (ch >= '0' && ch <= '9' || ch == '-') 'X' else ch
        val nonDash = if (ch == '-') 'X' else ch
        val nonT = if (ch == 'T') 'X' else ch
        val nonColon = if (ch == ':') 'X' else ch
        checkError(s"${nonNumber}008-01-20T07:24:33", "expected '-' or '+' or digit, offset: 0x00000000")
        checkError(s"2${nonDigit}08-01-20T07:24:33", "expected digit, offset: 0x00000001")
        checkError(s"20${nonDigit}8-01-20T07:24:33", "expected digit, offset: 0x00000002")
        checkError(s"200${nonDigit}-01-20T07:24:33", "expected digit, offset: 0x00000003")
        checkError(s"2008${nonDash}01-20T07:24:33", "expected '-', offset: 0x00000004")
        checkError(s"+${nonDigit}0000-01-20T07:24:33", "expected digit, offset: 0x00000001")
        checkError(s"+1${nonDigit}000-01-20T07:24:33", "expected digit, offset: 0x00000002")
        checkError(s"+10${nonDigit}00-01-20T07:24:33", "expected digit, offset: 0x00000003")
        checkError(s"+100${nonDigit}0-01-20T07:24:33", "expected digit, offset: 0x00000004")
        checkError(s"+1000${nonDigit}-01-20T07:24:33", "expected digit, offset: 0x00000005")
        checkError(s"-1000${nonDigitOrDash}-01-20T07:24:33", "expected '-' or digit, offset: 0x00000005")
        checkError(s"+10000${nonDigitOrDash}-01-20T07:24:33", "expected '-' or digit, offset: 0x00000006")
        checkError(s"+100000${nonDigitOrDash}-01-20T07:24:33", "expected '-' or digit, offset: 0x00000007")
        checkError(s"+1000000${nonDigitOrDash}-01-20T07:24:33", "expected '-' or digit, offset: 0x00000008")
        checkError(s"+10000000${nonDigitOrDash}-01-20T07:24:33", "expected '-' or digit, offset: 0x00000009")
        checkError(s"+999999999${nonDash}01-20T07:24:33", "expected '-', offset: 0x0000000a")
        checkError(s"2008-${nonDigit}1-20T07:24:33", "expected digit, offset: 0x00000005")
        checkError(s"2008-0${nonDigit}-20T07:24:33", "expected digit, offset: 0x00000006")
        checkError(s"2008-01${nonDash}20T07:24:33", "expected '-', offset: 0x00000007")
        checkError(s"2008-01-${nonDigit}0T07:24:33", "expected digit, offset: 0x00000008")
        checkError(s"2008-01-2${nonDigit}T07:24:33", "expected digit, offset: 0x00000009")
        checkError(s"2008-01-20${nonT}07:24:33", "expected 'T', offset: 0x0000000a")
        checkError(s"2008-01-20T${nonDigit}7:24:33", "expected digit, offset: 0x0000000b")
        checkError(s"2008-01-20T0${nonDigit}:24:33", "expected digit, offset: 0x0000000c")
        checkError(s"2008-01-20T07${nonColon}24:33", "expected ':', offset: 0x0000000d")
        checkError(s"2008-01-20T07:${nonDigit}4:33", "expected digit, offset: 0x0000000e")
        checkError(s"2008-01-20T07:2${nonDigit}:33", "expected digit, offset: 0x0000000f")
        checkError(s"2008-01-20T07:24:${nonDigit}3", "expected digit, offset: 0x00000011")
        checkError(s"2008-01-20T07:24:3${nonDigit}", "expected digit, offset: 0x00000012")
      }
    }
    "throw parsing exception for empty input and illegal or broken LocalDateTime string" in {
      def checkError(json: String, error: String): Unit = {
        assertReaderError(json, error)(_.readLocalDateTime(null))
        assertReaderError(json, error)(_.readKeyAsLocalDateTime())
      }

      checkError(""""2008-01-20T24:24"   """, "illegal hour, offset: 0x0000000d")
      checkError(""""""", "unexpected end of input, offset: 0x00000001")
      checkError(""""2008-01-20T07:24:33""", "unexpected end of input, offset: 0x00000014")
      checkError(""""+1000000000-01-20T07:24:33"""", "expected '-', offset: 0x0000000b")
      checkError(""""-1000000000-01-20T07:24:33"""", "expected '-', offset: 0x0000000b")
      checkError(""""-0000-01-20T07:24:33"""", "illegal year, offset: 0x00000005")
      checkError(""""2008-00-20T07:24:33"""", "illegal month, offset: 0x00000007")
      checkError(""""2008-13-20T07:24:33"""", "illegal month, offset: 0x00000007")
      checkError(""""2008-01-00T07:24:33"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-01-32T07:24:33"""", "illegal day, offset: 0x0000000a")
      checkError(""""2007-02-29T07:24:33"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-02-30T07:24:33"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-03-32T07:24:33"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-04-31T07:24:33"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-05-32T07:24:33"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-06-31T07:24:33"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-07-32T07:24:33"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-08-32T07:24:33"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-09-31T07:24:33"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-10-32T07:24:33"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-11-31T07:24:33"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-12-32T07:24:33"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-01-20T24:24:33"""", "illegal hour, offset: 0x0000000d")
      checkError(""""2008-01-20T07:60:33"""", "illegal minute, offset: 0x00000010")
      checkError(""""2008-01-20T07:24:60"""", "illegal second, offset: 0x00000013")
      forAll(genISO8859Char, minSuccessful(100)) { ch =>
        val nonNumber = if (ch >= '0' && ch <= '9' || ch == '-' || ch == '+') 'X' else ch
        val nonDigit = if (ch >= '0' && ch <= '9') 'X' else ch
        val nonDigitOrDash = if (ch >= '0' && ch <= '9' || ch == '-') 'X' else ch
        val nonDigitOrDoubleQuotes = if (ch >= '0' && ch <= '9' || ch == '"') 'X' else ch
        val nonDash = if (ch == '-') 'X' else ch
        val nonDoubleQuotes = if (ch == '"') 'X' else ch
        val nonT = if (ch == 'T') 'X' else ch
        val nonColon = if (ch == ':') 'X' else ch
        val nonColonOrDoubleQuotes = if (ch == ':' || ch == '"') 'X' else ch
        val nonDotOrDoubleQuotes = if (ch == '.' || ch == '"') 'X' else ch
        checkError(s""""${nonNumber}008-01-20T07:24:33"""", "expected '-' or '+' or digit, offset: 0x00000001")
        checkError(s""""2${nonDigit}08-01-20T07:24:33"""", "expected digit, offset: 0x00000002")
        checkError(s""""20${nonDigit}8-01-20T07:24:33"""", "expected digit, offset: 0x00000003")
        checkError(s""""200${nonDigit}-01-20T07:24:33"""", "expected digit, offset: 0x00000004")
        checkError(s""""2008${nonDash}01-20T07:24:33"""", "expected '-', offset: 0x00000005")
        checkError(s""""+${nonDigit}0000-01-20T07:24:33"""", "expected digit, offset: 0x00000002")
        checkError(s""""+1${nonDigit}000-01-20T07:24:33"""", "expected digit, offset: 0x00000003")
        checkError(s""""+10${nonDigit}00-01-20T07:24:33"""", "expected digit, offset: 0x00000004")
        checkError(s""""+100${nonDigit}0-01-20T07:24:33"""", "expected digit, offset: 0x00000005")
        checkError(s""""+1000${nonDigit}-01-20T07:24:33"""", "expected digit, offset: 0x00000006")
        checkError(s""""-1000${nonDigitOrDash}-01-20T07:24:33"""", "expected '-' or digit, offset: 0x00000006")
        checkError(s""""+10000${nonDigitOrDash}-01-20T07:24:33"""", "expected '-' or digit, offset: 0x00000007")
        checkError(s""""+100000${nonDigitOrDash}-01-20T07:24:33"""", "expected '-' or digit, offset: 0x00000008")
        checkError(s""""+1000000${nonDigitOrDash}-01-20T07:24:33"""", "expected '-' or digit, offset: 0x00000009")
        checkError(s""""+10000000${nonDigitOrDash}-01-20T07:24:33"""", "expected '-' or digit, offset: 0x0000000a")
        checkError(s""""+999999999${nonDash}01-20T07:24:33"""", "expected '-', offset: 0x0000000b")
        checkError(s""""2008-${nonDigit}1-20T07:24:33"""", "expected digit, offset: 0x00000006")
        checkError(s""""2008-0${nonDigit}-20T07:24:33"""", "expected digit, offset: 0x00000007")
        checkError(s""""2008-01${nonDash}20T07:24:33"""", "expected '-', offset: 0x00000008")
        checkError(s""""2008-01-${nonDigit}0T07:24:33"""", "expected digit, offset: 0x00000009")
        checkError(s""""2008-01-2${nonDigit}T07:24:33"""", "expected digit, offset: 0x0000000a")
        checkError(s""""2008-01-20${nonT}07:24:33"""", "expected 'T', offset: 0x0000000b")
        checkError(s""""2008-01-20T${nonDigit}7:24:33"""", "expected digit, offset: 0x0000000c")
        checkError(s""""2008-01-20T0${nonDigit}:24:33"""", "expected digit, offset: 0x0000000d")
        checkError(s""""2008-01-20T07${nonColon}24:33"""", "expected ':', offset: 0x0000000e")
        checkError(s""""2008-01-20T07:${nonDigit}4:33"""", "expected digit, offset: 0x0000000f")
        checkError(s""""2008-01-20T07:2${nonDigit}:33"""", "expected digit, offset: 0x00000010")
        checkError(s""""2008-01-20T07:24${nonColonOrDoubleQuotes}33"""", """expected ':' or '"', offset: 0x00000011""")
        checkError(s""""2008-01-20T07:24:${nonDigit}3"""", "expected digit, offset: 0x00000012")
        checkError(s""""2008-01-20T07:24:3${nonDigit}"""", "expected digit, offset: 0x00000013")
        checkError(s""""2008-01-20T07:24:33${nonDotOrDoubleQuotes}"""", """expected '.' or '"', offset: 0x00000014""")
        checkError(s""""2008-01-20T07:24:33.${nonDigitOrDoubleQuotes}"""", """expected '"' or digit, offset: 0x00000015""")
        checkError(s""""2008-01-20T07:24:33.123456789${nonDoubleQuotes}"""", """expected '"', offset: 0x0000001e""")
      }
    }
  }
  "JsonReader.readLocalTime and JsonReader.readKeyAsLocalTime" should {
    "don't parse null value" in {
      assert(intercept[JsonReaderException](reader("null").readBytesAsLocalTime())
        .getMessage.startsWith("""expected digit, offset: 0x00000000"""))
      assert(intercept[JsonReaderException](reader("null").readLocalTime(null))
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
      assert(intercept[JsonReaderException](reader("null").readKeyAsLocalTime())
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
    }
    "return supplied default value instead of null value" in {
      val default = LocalTime.parse("07:24:33")
      reader("null").readLocalTime(default) shouldBe default
    }
    "parse LocalTime from a string representation according to ISO-8601 format" in {
      def check(s: String, ws: String): Unit = {
        val x = LocalTime.parse(s)
        readBytesFully(s)(_.readBytesAsLocalTime()) shouldBe x
        reader(s"""$ws"$s"""").readLocalTime(null) shouldBe x
        reader(s"""$ws"$s":$ws""").readKeyAsLocalTime() shouldBe x
      }

      forAll(genWhitespaces) { ws =>
        check("23:59:59.999999999", ws)
        check("00:00", ws)
        check("07:24:33", ws)
        check("07:24:33.", ws)
        check("07:24:33.000", ws)
        check("07:24:33.000000", ws)
        check("07:24:33.000000000", ws)
      }
      val r = reader("07:24:33Z") // a byte after seconds is not consumed
      r.readBytesAsLocalTime() shouldBe LocalTime.of(7, 24, 33)
      r.nextByte() shouldBe 'Z'
      val r2 = reader("07:24\"xxxxx") // a double quote after minutes is not consumed
      r2.readBytesAsLocalTime() shouldBe LocalTime.of(7, 24)
      r2.nextByte() shouldBe '"'
      forAll(genLocalTime, genWhitespaces, minSuccessful(10000)) { (x, ws) =>
        val s = x.toString
        readBytesFully(s)(_.readBytesAsLocalTime()) shouldBe x
        reader(s"""$ws"$s"""").readLocalTime(null) shouldBe x
        reader(s"""$ws"$s":$ws""").readKeyAsLocalTime() shouldBe x
      }
    }
    "throw parsing exception for empty input and illegal or broken LocalTime bytes" in {
      def checkError(json: String, error: String): Unit =
        assertReaderError(json, error)(_.readBytesAsLocalTime())

      checkError("24:24", "illegal hour, offset: 0x00000001")
      checkError("24:24\"", "illegal hour, offset: 0x00000001")
      checkError("", "unexpected end of input, offset: 0x00000000")
      checkError("07:24:3", "unexpected end of input, offset: 0x00000007")
      checkError("24:24:33", "illegal hour, offset: 0x00000001")
      checkError("07:60:33", "illegal minute, offset: 0x00000004")
      checkError("07:24:60", "illegal second, offset: 0x00000007")
      forAll(genISO8859Char, minSuccessful(100)) { ch =>
        val nonDigit = if (ch >= '0' && ch <= '9') 'X' else ch
        val nonColon = if (ch == ':') 'X' else ch
        checkError(s"${nonDigit}7:24:33", "expected digit, offset: 0x00000000")
        checkError(s"0${nonDigit}:24:33", "expected digit, offset: 0x00000001")
        checkError(s"07${nonColon}24:33", "expected ':', offset: 0x00000002")
        checkError(s"07:${nonDigit}4:33", "expected digit, offset: 0x00000003")
        checkError(s"07:2${nonDigit}:33", "expected digit, offset: 0x00000004")
        checkError(s"07:24:${nonDigit}3", "expected digit, offset: 0x00000006")
        checkError(s"07:24:3${nonDigit}", "expected digit, offset: 0x00000007")
      }
    }
    "throw parsing exception for empty input and illegal or broken LocalTime string" in {
      def checkError(json: String, error: String): Unit = {
        assertReaderError(json, error)(_.readLocalTime(null))
        assertReaderError(json, error)(_.readKeyAsLocalTime())
      }

      checkError(""""24:24"   """, "illegal hour, offset: 0x00000002")
      checkError(""""""", "unexpected end of input, offset: 0x00000001")
      checkError(""""07:24:33""", "unexpected end of input, offset: 0x00000009")
      checkError(""""24:24:33"""", "illegal hour, offset: 0x00000002")
      checkError(""""07:60:33"""", "illegal minute, offset: 0x00000005")
      checkError(""""07:24:60"""", "illegal second, offset: 0x00000008")
      forAll(genISO8859Char, minSuccessful(100)) { ch =>
        val nonDigit = if (ch >= '0' && ch <= '9') 'X' else ch
        val nonDigitOrDoubleQuotes = if (ch >= '0' && ch <= '9' || ch == '"') 'X' else ch
        val nonColon = if (ch == ':') 'X' else ch
        val nonColonOrDoubleQuotes = if (ch == ':' || ch == '"') 'X' else ch
        val nonDoubleQuotes = if (ch == '"') 'X' else ch
        val nonDotOrDoubleQuotes = if (ch == '.' || ch == '"') 'X' else ch
        checkError(s""""${nonDigit}7:24:33"""", "expected digit, offset: 0x00000001")
        checkError(s""""0${nonDigit}:24:33"""", "expected digit, offset: 0x00000002")
        checkError(s""""07${nonColon}24:33"""", "expected ':', offset: 0x00000003")
        checkError(s""""07:${nonDigit}4:33"""", "expected digit, offset: 0x00000004")
        checkError(s""""07:2${nonDigit}:33"""", "expected digit, offset: 0x00000005")
        checkError(s""""07:24${nonColonOrDoubleQuotes}33"""", """expected ':' or '"', offset: 0x00000006""")
        checkError(s""""07:24:${nonDigit}3"""", "expected digit, offset: 0x00000007")
        checkError(s""""07:24:3${nonDigit}"""", "expected digit, offset: 0x00000008")
        checkError(s""""07:24:33${nonDotOrDoubleQuotes}"""", """expected '.' or '"', offset: 0x00000009""")
        checkError(s""""07:24:33.${nonDigitOrDoubleQuotes}"""", """expected '"' or digit, offset: 0x0000000a""")
        checkError(s""""07:24:33.123456789${nonDoubleQuotes}"""", """expected '"', offset: 0x00000013""")
      }
    }
  }
  "JsonReader.readMonthDay and JsonReader.readKeyAsMonthDay" should {
    "don't parse null value" in {
      assert(intercept[JsonReaderException](reader("null   ").readBytesAsMonthDay())
        .getMessage.startsWith("""expected '-', offset: 0x00000000"""))
      assert(intercept[JsonReaderException](reader("null").readMonthDay(null))
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
      assert(intercept[JsonReaderException](reader("null").readKeyAsMonthDay())
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
    }
    "return supplied default value instead of null value" in {
      val default = MonthDay.parse("--01-20")
      reader("null").readMonthDay(default) shouldBe default
    }
    "parse MonthDay from a string representation according to ISO-8601 format" in {
      def check(x: MonthDay, ws: String): Unit = {
        val s = x.toString
        readBytesFully(s)(_.readBytesAsMonthDay()) shouldBe x
        reader(s"""$ws"$s"""").readMonthDay(null) shouldBe x
        reader(s"""$ws"$s":""").readKeyAsMonthDay() shouldBe x
      }

      forAll(genWhitespaces) { ws =>
        check(MonthDay.of(12, 31), ws)
        check(MonthDay.of(1, 1), ws)
      }
      forAll(genMonthDay, genWhitespaces, minSuccessful(10000))(check)
    }
    "throw parsing exception for empty input and illegal or broken MonthDay bytes" in {
      def checkError(json: String, error: String): Unit =
        assertReaderError(json, error)(_.readBytesAsMonthDay())

      checkError("", "unexpected end of input, offset: 0x00000000")
      checkError("=-01-20", "expected '-', offset: 0x00000000")
      checkError("-=01-20", "expected '-', offset: 0x00000001")
      checkError("--00-20", "illegal month, offset: 0x00000003")
      checkError("--13-20", "illegal month, offset: 0x00000003")
      checkError("--01-00", "illegal day, offset: 0x00000006")
      checkError("--01-32", "illegal day, offset: 0x00000006")
      checkError("--02-30", "illegal day, offset: 0x00000006")
      checkError("--03-32", "illegal day, offset: 0x00000006")
      checkError("--04-31", "illegal day, offset: 0x00000006")
      checkError("--05-32", "illegal day, offset: 0x00000006")
      checkError("--06-31", "illegal day, offset: 0x00000006")
      checkError("--07-32", "illegal day, offset: 0x00000006")
      checkError("--08-32", "illegal day, offset: 0x00000006")
      checkError("--09-31", "illegal day, offset: 0x00000006")
      checkError("--10-32", "illegal day, offset: 0x00000006")
      checkError("--11-31", "illegal day, offset: 0x00000006")
      checkError("--12-32", "illegal day, offset: 0x00000006")
      forAll(genISO8859Char, minSuccessful(100)) { ch =>
        val nonDigit = if (ch >= '0' && ch <= '9') 'X' else ch
        val nonDash = if (ch == '-') 'X' else ch
        checkError(s"--${nonDigit}1-20", "expected digit, offset: 0x00000002")
        checkError(s"--0${nonDigit}-20", "expected digit, offset: 0x00000003")
        checkError(s"--01${nonDash}20", "expected '-', offset: 0x00000004")
        checkError(s"--01-${nonDigit}0", "expected digit, offset: 0x00000005")
        checkError(s"--01-2${nonDigit}", "expected digit, offset: 0x00000006")
      }
    }
    "throw parsing exception for empty input and illegal or broken MonthDay string" in {
      def checkError(json: String, error: String): Unit = {
        assertReaderError(json, error)(_.readMonthDay(null))
        assertReaderError(json, error)(_.readKeyAsMonthDay())
      }

      checkError(""""""", "unexpected end of input, offset: 0x00000001")
      checkError(""""=-01-20"""", "expected '-', offset: 0x00000001")
      checkError(""""-=01-20"""", "expected '-', offset: 0x00000002")
      checkError(""""--00-20"""", "illegal month, offset: 0x00000004")
      checkError(""""--13-20"""", "illegal month, offset: 0x00000004")
      checkError(""""--20-01"""", "illegal month, offset: 0x00000004")
      checkError(""""--01-00"""", "illegal day, offset: 0x00000007")
      checkError(""""--01-32"""", "illegal day, offset: 0x00000007")
      checkError(""""--02-30"""", "illegal day, offset: 0x00000007")
      checkError(""""--03-32"""", "illegal day, offset: 0x00000007")
      checkError(""""--04-31"""", "illegal day, offset: 0x00000007")
      checkError(""""--05-32"""", "illegal day, offset: 0x00000007")
      checkError(""""--06-31"""", "illegal day, offset: 0x00000007")
      checkError(""""--07-32"""", "illegal day, offset: 0x00000007")
      checkError(""""--08-32"""", "illegal day, offset: 0x00000007")
      checkError(""""--09-31"""", "illegal day, offset: 0x00000007")
      checkError(""""--10-32"""", "illegal day, offset: 0x00000007")
      checkError(""""--11-31"""", "illegal day, offset: 0x00000007")
      checkError(""""--12-32"""", "illegal day, offset: 0x00000007")
      checkError(""""--12-40"""", "illegal day, offset: 0x00000007")
      forAll(genISO8859Char, minSuccessful(100)) { ch =>
        val nonDigit = if (ch >= '0' && ch <= '9') 'X' else ch
        val nonDash = if (ch == '-') 'X' else ch
        val nonDoubleQuotes = if (ch == '"') 'X' else ch
        checkError(s""""--${nonDigit}1-20"""", "expected digit, offset: 0x00000003")
        checkError(s""""--0${nonDigit}-20"""", "expected digit, offset: 0x00000004")
        checkError(s""""--01${nonDash}20"""", "expected '-', offset: 0x00000005")
        checkError(s""""--01-${nonDigit}0"""", "expected digit, offset: 0x00000006")
        checkError(s""""--01-2${nonDigit}"""", "expected digit, offset: 0x00000007")
        checkError(s""""--01-20${nonDoubleQuotes}"""", """expected '"', offset: 0x00000008""")
      }
    }
  }
  "JsonReader.readOffsetDateTime and JsonReader.readKeyAsOffsetDateTime" should {
    "don't parse null value" in {
      assert(intercept[JsonReaderException](reader("null ").readBytesAsOffsetDateTime())
        .getMessage.startsWith("""expected '-' or '+' or digit, offset: 0x00000000"""))
      assert(intercept[JsonReaderException](reader("null").readOffsetDateTime(null))
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
      assert(intercept[JsonReaderException](reader("null").readKeyAsOffsetDateTime())
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
    }
    "return supplied default value instead of null value" in {
      val default = OffsetDateTime.parse("2008-01-20T07:24Z")
      reader("null").readOffsetDateTime(default) shouldBe default
    }
    "parse OffsetDateTime from a string representation according to ISO-8601 format" in {
      def check(s: String, ws: String): Unit = {
        val x = OffsetDateTime.parse(s)
        readBytesFully(s)(_.readBytesAsOffsetDateTime()) shouldBe x
        reader(s"""$ws"$s"""").readOffsetDateTime(null) shouldBe x
        reader(s"""$ws"$s":$ws""").readKeyAsOffsetDateTime() shouldBe x
      }

      forAll(genWhitespaces) { ws =>
        check("+999999999-12-31T23:59:59.999999999-18:00", ws)
        check("-999999999-01-01T00:00:00+18:00", ws)
        check("2008-01-20T07:24Z", ws)
        check("2008-01-20T07:24:33.Z", ws)
        check("2008-01-20T07:24:33.000Z", ws)
        check("2008-01-20T07:24:33.000000000Z", ws)
        check("2008-01-20T07:24:33.000000000+00:00", ws)
      }
      forAll(genOffsetDateTime, genWhitespaces, minSuccessful(10000)) { (x, ws) =>
        val s = x.toString
        readBytesFully(s)(_.readBytesAsOffsetDateTime()) shouldBe x
        reader(s"""$ws"$s"""").readOffsetDateTime(null) shouldBe x
        reader(s"""$ws"$s":$ws""").readKeyAsOffsetDateTime() shouldBe x
      }
    }
    "throw parsing exception for empty input and illegal or broken OffsetDateTime bytes" in {
      def checkError(json: String, error: String): Unit =
        assertReaderError(json, error)(_.readBytesAsOffsetDateTime())

      checkError("", "unexpected end of input, offset: 0x00000000")
      checkError("2008-01-20T07:24:3", "unexpected end of input, offset: 0x00000012")
      checkError("2008-01-20T07:24", "expected ':' or '+' or '-' or 'Z', offset: 0x0000000f")
      checkError("2008-01-20T07:24:33", "expected '.' or '+' or '-' or 'Z', offset: 0x00000012")
      checkError("2008-01-20T07:24:33.123", "expected '+' or '-' or 'Z' or digit, offset: 0x00000016")
      checkError("2008-01-20T07:24:33.123456789", "expected '+' or '-' or 'Z', offset: 0x0000001c")
      checkError("+1000000000-01-20T07:24:33Z", "expected '-', offset: 0x0000000a")
      checkError("-1000000000-01-20T07:24:33Z", "expected '-', offset: 0x0000000a")
      checkError("-0000-01-20T07:24:33Z", "illegal year, offset: 0x00000004")
      checkError("2008-00-20T07:24:33Z", "illegal month, offset: 0x00000006")
      checkError("2008-13-20T07:24:33Z", "illegal month, offset: 0x00000006")
      checkError("2008-01-00T07:24:33Z", "illegal day, offset: 0x00000009")
      checkError("2008-01-32T07:24:33Z", "illegal day, offset: 0x00000009")
      checkError("2007-02-29T07:24:33Z", "illegal day, offset: 0x00000009")
      checkError("2008-02-30T07:24:33Z", "illegal day, offset: 0x00000009")
      checkError("2008-03-32T07:24:33Z", "illegal day, offset: 0x00000009")
      checkError("2008-04-31T07:24:33Z", "illegal day, offset: 0x00000009")
      checkError("2008-05-32T07:24:33Z", "illegal day, offset: 0x00000009")
      checkError("2008-06-31T07:24:33Z", "illegal day, offset: 0x00000009")
      checkError("2008-07-32T07:24:33Z", "illegal day, offset: 0x00000009")
      checkError("2008-08-32T07:24:33Z", "illegal day, offset: 0x00000009")
      checkError("2008-09-31T07:24:33Z", "illegal day, offset: 0x00000009")
      checkError("2008-10-32T07:24:33Z", "illegal day, offset: 0x00000009")
      checkError("2008-11-31T07:24:33Z", "illegal day, offset: 0x00000009")
      checkError("2008-12-32T07:24:33Z", "illegal day, offset: 0x00000009")
      checkError("2008-01-20T24:24:33Z", "illegal hour, offset: 0x0000000c")
      checkError("2008-01-20T24:24Z", "illegal hour, offset: 0x0000000c")
      checkError("2008-01-20T07:24+18:01", "illegal timezone offset, offset: 0x00000015")
      checkError("2008-01-20T07:24:33-18:01", "illegal timezone offset, offset: 0x00000018")
      checkError("2008-01-20T07:60:33Z", "illegal minute, offset: 0x0000000f")
      checkError("2008-01-20T07:24:60Z", "illegal second, offset: 0x00000012")
      checkError("2008-01-20T07:24:33.+20:10", "illegal timezone offset hour, offset: 0x00000016")
      checkError("2008-01-20T07:24:33.+10:60", "illegal timezone offset minute, offset: 0x00000019")
      checkError("2008-01-20T07:24:33.+10:10:60", "illegal timezone offset second, offset: 0x0000001c")
      checkError("2008-01-20T07:24:33.+18:00:01", "illegal timezone offset, offset: 0x0000001c")
      checkError("2008-01-20T07:24:33.-18:00:01", "illegal timezone offset, offset: 0x0000001c")
      forAll(genISO8859Char, minSuccessful(100)) { ch =>
        val nonNumber = if (ch >= '0' && ch <= '9' || ch == '-' || ch == '+') 'X' else ch
        val nonNumberOrZ = if (ch >= '0' && ch <= '9' || ch == '-' || ch == '+' || ch == 'Z') 'X' else ch
        val nonDigit = if (ch >= '0' && ch <= '9') 'X' else ch
        val nonDigitOrDash = if (ch >= '0' && ch <= '9' || ch == '-') 'X' else ch
        val nonDash = if (ch == '-') 'X' else ch
        val nonT = if (ch == 'T') 'X' else ch
        val nonColon = if (ch == ':') 'X' else ch
        val nonColonOrSignOrZ = if (ch == ':' || ch == '-' || ch == '+' || ch == 'Z') 'X' else ch
        val nonDotOrSignOrZ = if (ch == '.' || ch == '-' || ch == '+' || ch == 'Z') 'X' else ch
        val nonSignOrZ = if (ch == '.' || ch == '-' || ch == '+' || ch == 'Z') 'X' else ch
        checkError(s"${nonNumber}008-01-20T07:24:33Z", "expected '-' or '+' or digit, offset: 0x00000000")
        checkError(s"2${nonDigit}08-01-20T07:24:33Z", "expected digit, offset: 0x00000001")
        checkError(s"20${nonDigit}8-01-20T07:24:33Z", "expected digit, offset: 0x00000002")
        checkError(s"200${nonDigit}-01-20T07:24:33Z", "expected digit, offset: 0x00000003")
        checkError(s"2008${nonDash}01-20T07:24:33Z", "expected '-', offset: 0x00000004")
        checkError(s"+${nonDigit}0000-01-20T07:24:33Z", "expected digit, offset: 0x00000001")
        checkError(s"+1${nonDigit}000-01-20T07:24:33Z", "expected digit, offset: 0x00000002")
        checkError(s"+10${nonDigit}00-01-20T07:24:33Z", "expected digit, offset: 0x00000003")
        checkError(s"+100${nonDigit}0-01-20T07:24:33Z", "expected digit, offset: 0x00000004")
        checkError(s"+1000${nonDigit}-01-20T07:24:33Z", "expected digit, offset: 0x00000005")
        checkError(s"-1000${nonDigitOrDash}-01-20T07:24:33Z", "expected '-' or digit, offset: 0x00000005")
        checkError(s"+10000${nonDigitOrDash}-01-20T07:24:33Z", "expected '-' or digit, offset: 0x00000006")
        checkError(s"+100000${nonDigitOrDash}-01-20T07:24:33Z", "expected '-' or digit, offset: 0x00000007")
        checkError(s"+1000000${nonDigitOrDash}-01-20T07:24:33Z", "expected '-' or digit, offset: 0x00000008")
        checkError(s"+10000000${nonDigitOrDash}-01-20T07:24:33Z", "expected '-' or digit, offset: 0x00000009")
        checkError(s"+999999999${nonDash}01-20T07:24:33Z", "expected '-', offset: 0x0000000a")
        checkError(s"2008-${nonDigit}1-20T07:24:33Z", "expected digit, offset: 0x00000005")
        checkError(s"2008-0${nonDigit}-20T07:24:33Z", "expected digit, offset: 0x00000006")
        checkError(s"2008-01${nonDash}20T07:24:33Z", "expected '-', offset: 0x00000007")
        checkError(s"2008-01-${nonDigit}0T07:24:33Z", "expected digit, offset: 0x00000008")
        checkError(s"2008-01-2${nonDigit}T07:24:33Z", "expected digit, offset: 0x00000009")
        checkError(s"2008-01-20${nonT}07:24:33Z", "expected 'T', offset: 0x0000000a")
        checkError(s"2008-01-20T${nonDigit}7:24:33Z", "expected digit, offset: 0x0000000b")
        checkError(s"2008-01-20T0${nonDigit}:24:33Z", "expected digit, offset: 0x0000000c")
        checkError(s"2008-01-20T07${nonColon}24:33Z", "expected ':', offset: 0x0000000d")
        checkError(s"2008-01-20T07:${nonDigit}4:33Z", "expected digit, offset: 0x0000000e")
        checkError(s"2008-01-20T07:2${nonDigit}:33Z", "expected digit, offset: 0x0000000f")
        checkError(s"2008-01-20T07:24${nonColonOrSignOrZ}33Z", "expected ':' or '+' or '-' or 'Z', offset: 0x00000010")
        checkError(s"2008-01-20T07:24:${nonDigit}3Z", "expected digit, offset: 0x00000011")
        checkError(s"2008-01-20T07:24:3${nonDigit}Z", "expected digit, offset: 0x00000012")
        checkError(s"2008-01-20T07:24:33${nonDotOrSignOrZ}", "expected '.' or '+' or '-' or 'Z', offset: 0x00000013")
        checkError(s"2008-01-20T07:24:33.${nonNumberOrZ}", "expected '+' or '-' or 'Z' or digit, offset: 0x00000014")
        checkError(s"2008-01-20T07:24:33.000${nonNumberOrZ}", "expected '+' or '-' or 'Z' or digit, offset: 0x00000017")
        checkError(s"2008-01-20T07:24:33.123456789${nonSignOrZ}", "expected '+' or '-' or 'Z', offset: 0x0000001d")
        checkError(s"2008-01-20T07:24+${nonDigit}0", "expected digit, offset: 0x00000011")
        checkError(s"2008-01-20T07:24+1${nonDigit}", "expected digit, offset: 0x00000012")
        checkError(s"2008-01-20T07:24:33+${nonDigit}0", "expected digit, offset: 0x00000014")
        checkError(s"2008-01-20T07:24:33-${nonDigit}0", "expected digit, offset: 0x00000014")
        checkError(s"2008-01-20T07:24:33.+${nonDigit}0", "expected digit, offset: 0x00000015")
        checkError(s"2008-01-20T07:24:33.+1${nonDigit}", "expected digit, offset: 0x00000016")
        checkError(s"2008-01-20T07:24:33.+10:${nonDigit}0", "expected digit, offset: 0x00000018")
        checkError(s"2008-01-20T07:24:33.+10:1${nonDigit}", "expected digit, offset: 0x00000019")
        checkError(s"2008-01-20T07:24:33.+10:10:${nonDigit}0", "expected digit, offset: 0x0000001b")
        checkError(s"2008-01-20T07:24:33.+10:10:1${nonDigit}", "expected digit, offset: 0x0000001c")
      }
    }
    "throw parsing exception for empty input and illegal or broken OffsetDateTime string" in {
      def checkError(json: String, error: String): Unit = {
        assertReaderError(json, error)(_.readOffsetDateTime(null))
        assertReaderError(json, error)(_.readKeyAsOffsetDateTime())
      }

      checkError(""""""", "unexpected end of input, offset: 0x00000001")
      checkError(""""2008-01-20T07:24:33Z""", "unexpected end of input, offset: 0x00000015")
      checkError(""""+1000000000-01-20T07:24:33Z"""", "expected '-', offset: 0x0000000b")
      checkError(""""-1000000000-01-20T07:24:33Z"""", "expected '-', offset: 0x0000000b")
      checkError(""""-0000-01-20T07:24:33Z"""", "illegal year, offset: 0x00000005")
      checkError(""""2008-00-20T07:24:33Z"""", "illegal month, offset: 0x00000007")
      checkError(""""2008-13-20T07:24:33Z"""", "illegal month, offset: 0x00000007")
      checkError(""""2008-01-00T07:24:33Z"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-01-32T07:24:33Z"""", "illegal day, offset: 0x0000000a")
      checkError(""""2007-02-29T07:24:33Z"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-02-30T07:24:33Z"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-03-32T07:24:33Z"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-04-31T07:24:33Z"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-05-32T07:24:33Z"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-06-31T07:24:33Z"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-07-32T07:24:33Z"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-08-32T07:24:33Z"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-09-31T07:24:33Z"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-10-32T07:24:33Z"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-11-31T07:24:33Z"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-12-32T07:24:33Z"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-01-20T24:24:33Z"""", "illegal hour, offset: 0x0000000d")
      checkError(""""2008-01-20T24:24Z"""", "illegal hour, offset: 0x0000000d")
      checkError(""""2008-01-20T07:24+18:01"""", "illegal timezone offset, offset: 0x00000016")
      checkError(""""2008-01-20T07:24:33-18:01"""", "illegal timezone offset, offset: 0x00000019")
      checkError(""""2008-01-20T07:60:33Z"""", "illegal minute, offset: 0x00000010")
      checkError(""""2008-01-20T07:24:60Z"""", "illegal second, offset: 0x00000013")
      checkError(""""2008-01-20T07:24:33.+20:10"""", "illegal timezone offset hour, offset: 0x00000017")
      checkError(""""2008-01-20T07:24:33.+10:60"""", "illegal timezone offset minute, offset: 0x0000001a")
      checkError(""""2008-01-20T07:24:33.+10:10:60"""", "illegal timezone offset second, offset: 0x0000001d")
      checkError(""""2008-01-20T07:24:33.+18:00:01"""", "illegal timezone offset, offset: 0x0000001d")
      checkError(""""2008-01-20T07:24:33.-18:00:01"""", "illegal timezone offset, offset: 0x0000001d")
      forAll(genISO8859Char, minSuccessful(100)) { ch =>
        val nonNumber = if (ch >= '0' && ch <= '9' || ch == '-' || ch == '+') 'X' else ch
        val nonNumberOrZ = if (ch >= '0' && ch <= '9' || ch == '-' || ch == '+' || ch == 'Z') 'X' else ch
        val nonDigit = if (ch >= '0' && ch <= '9') 'X' else ch
        val nonDigitOrDash = if (ch >= '0' && ch <= '9' || ch == '-') 'X' else ch
        val nonDash = if (ch == '-') 'X' else ch
        val nonDoubleQuotes = if (ch == '"') 'X' else ch
        val nonT = if (ch == 'T') 'X' else ch
        val nonColon = if (ch == ':') 'X' else ch
        val nonColonOrDoubleQuotes = if (ch == ':' || ch == '"') 'X' else ch
        val nonColonOrSignOrZ = if (ch == ':' || ch == '-' || ch == '+' || ch == 'Z') 'X' else ch
        val nonDotOrSignOrZ = if (ch == '.' || ch == '-' || ch == '+' || ch == 'Z') 'X' else ch
        val nonSignOrZ = if (ch == '.' || ch == '-' || ch == '+' || ch == 'Z') 'X' else ch
        checkError(s""""${nonNumber}008-01-20T07:24:33Z"""", "expected '-' or '+' or digit, offset: 0x00000001")
        checkError(s""""2${nonDigit}08-01-20T07:24:33Z"""", "expected digit, offset: 0x00000002")
        checkError(s""""20${nonDigit}8-01-20T07:24:33Z"""", "expected digit, offset: 0x00000003")
        checkError(s""""200${nonDigit}-01-20T07:24:33Z"""", "expected digit, offset: 0x00000004")
        checkError(s""""2008${nonDash}01-20T07:24:33Z"""", "expected '-', offset: 0x00000005")
        checkError(s""""+${nonDigit}0000-01-20T07:24:33Z"""", "expected digit, offset: 0x00000002")
        checkError(s""""+1${nonDigit}000-01-20T07:24:33Z"""", "expected digit, offset: 0x00000003")
        checkError(s""""+10${nonDigit}00-01-20T07:24:33Z"""", "expected digit, offset: 0x00000004")
        checkError(s""""+100${nonDigit}0-01-20T07:24:33Z"""", "expected digit, offset: 0x00000005")
        checkError(s""""+1000${nonDigit}-01-20T07:24:33Z"""", "expected digit, offset: 0x00000006")
        checkError(s""""-1000${nonDigitOrDash}-01-20T07:24:33Z"""", "expected '-' or digit, offset: 0x00000006")
        checkError(s""""+10000${nonDigitOrDash}-01-20T07:24:33Z"""", "expected '-' or digit, offset: 0x00000007")
        checkError(s""""+100000${nonDigitOrDash}-01-20T07:24:33Z"""", "expected '-' or digit, offset: 0x00000008")
        checkError(s""""+1000000${nonDigitOrDash}-01-20T07:24:33Z"""", "expected '-' or digit, offset: 0x00000009")
        checkError(s""""+10000000${nonDigitOrDash}-01-20T07:24:33Z"""", "expected '-' or digit, offset: 0x0000000a")
        checkError(s""""+999999999${nonDash}01-20T07:24:33Z"""", "expected '-', offset: 0x0000000b")
        checkError(s""""2008-${nonDigit}1-20T07:24:33Z"""", "expected digit, offset: 0x00000006")
        checkError(s""""2008-0${nonDigit}-20T07:24:33Z"""", "expected digit, offset: 0x00000007")
        checkError(s""""2008-01${nonDash}20T07:24:33Z"""", "expected '-', offset: 0x00000008")
        checkError(s""""2008-01-${nonDigit}0T07:24:33Z"""", "expected digit, offset: 0x00000009")
        checkError(s""""2008-01-2${nonDigit}T07:24:33Z"""", "expected digit, offset: 0x0000000a")
        checkError(s""""2008-01-20${nonT}07:24:33Z"""", "expected 'T', offset: 0x0000000b")
        checkError(s""""2008-01-20T${nonDigit}7:24:33Z"""", "expected digit, offset: 0x0000000c")
        checkError(s""""2008-01-20T0${nonDigit}:24:33Z"""", "expected digit, offset: 0x0000000d")
        checkError(s""""2008-01-20T07${nonColon}24:33Z"""", "expected ':', offset: 0x0000000e")
        checkError(s""""2008-01-20T07:${nonDigit}4:33Z"""", "expected digit, offset: 0x0000000f")
        checkError(s""""2008-01-20T07:2${nonDigit}:33Z"""", "expected digit, offset: 0x00000010")
        checkError(s""""2008-01-20T07:24${nonColonOrSignOrZ}33Z"""", "expected ':' or '+' or '-' or 'Z', offset: 0x00000011")
        checkError(s""""2008-01-20T07:24:${nonDigit}3Z"""", "expected digit, offset: 0x00000012")
        checkError(s""""2008-01-20T07:24:3${nonDigit}Z"""", "expected digit, offset: 0x00000013")
        checkError(s""""2008-01-20T07:24:33${nonDotOrSignOrZ}"""", "expected '.' or '+' or '-' or 'Z', offset: 0x00000014")
        checkError(s""""2008-01-20T07:24:33Z${nonDoubleQuotes}"""", """expected '"', offset: 0x00000015""")
        checkError(s""""2008-01-20T07:24:33.${nonNumberOrZ}"""", "expected '+' or '-' or 'Z' or digit, offset: 0x00000015")
        checkError(s""""2008-01-20T07:24:33.000${nonNumberOrZ}"""", "expected '+' or '-' or 'Z' or digit, offset: 0x00000018")
        checkError(s""""2008-01-20T07:24:33.123456789${nonSignOrZ}"""", "expected '+' or '-' or 'Z', offset: 0x0000001e")
        checkError(s""""2008-01-20T07:24+${nonDigit}0"""", "expected digit, offset: 0x00000012")
        checkError(s""""2008-01-20T07:24+1${nonDigit}"""", "expected digit, offset: 0x00000013")
        checkError(s""""2008-01-20T07:24:33+${nonDigit}0"""", "expected digit, offset: 0x00000015")
        checkError(s""""2008-01-20T07:24:33-${nonDigit}0"""", "expected digit, offset: 0x00000015")
        checkError(s""""2008-01-20T07:24:33.+${nonDigit}0"""", "expected digit, offset: 0x00000016")
        checkError(s""""2008-01-20T07:24:33.+1${nonDigit}"""", "expected digit, offset: 0x00000017")
        checkError(s""""2008-01-20T07:24:33.+10${nonColonOrDoubleQuotes}"""", """expected ':' or '"', offset: 0x00000018""")
        checkError(s""""2008-01-20T07:24:33.+10:${nonDigit}0"""", "expected digit, offset: 0x00000019")
        checkError(s""""2008-01-20T07:24:33.+10:1${nonDigit}"""", "expected digit, offset: 0x0000001a")
        checkError(s""""2008-01-20T07:24:33.+10:10${nonColonOrDoubleQuotes}10"""", """expected ':' or '"', offset: 0x0000001b""")
        checkError(s""""2008-01-20T07:24:33.+10:10:${nonDigit}0"""", "expected digit, offset: 0x0000001c")
        checkError(s""""2008-01-20T07:24:33.+10:10:1${nonDigit}"""", "expected digit, offset: 0x0000001d")
      }
    }
  }
  "JsonReader.readOffsetTime and JsonReader.readKeyAsOffsetTime" should {
    "don't parse null value" in {
      assert(intercept[JsonReaderException](reader("null").readBytesAsOffsetTime())
        .getMessage.startsWith("""expected digit, offset: 0x00000000"""))
      assert(intercept[JsonReaderException](reader("null").readOffsetTime(null))
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
      assert(intercept[JsonReaderException](reader("null").readKeyAsOffsetTime())
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
    }
    "return supplied default value instead of null value" in {
      val default = OffsetTime.parse("07:24:33+01:00")
      reader("null").readOffsetTime(default) shouldBe default
    }
    "parse OffsetTime from a string representation according to ISO-8601 format" in {
      def check(s: String, ws: String): Unit = {
        val x = OffsetTime.parse(s)
        readBytesFully(s)(_.readBytesAsOffsetTime()) shouldBe x
        reader(s"""$ws"$s"""").readOffsetTime(null) shouldBe x
        reader(s"""$ws"$s":$ws""").readKeyAsOffsetTime() shouldBe x
      }

      forAll(genWhitespaces) { ws =>
        check("23:59:59.999999999-18:00", ws)
        check("00:00:00+18:00", ws)
        check("07:24Z", ws)
        check("07:24:33.Z", ws)
        check("07:24:33.000Z", ws)
        check("07:24:33.000000000Z", ws)
        check("07:24:33.000000000+00:00", ws)
      }
      forAll(genOffsetTime, genWhitespaces, minSuccessful(10000)) { (x, ws) =>
        val s = x.toString
        readBytesFully(s)(_.readBytesAsOffsetTime()) shouldBe x
        reader(s"""$ws"$s"""").readOffsetTime(null) shouldBe x
        reader(s"""$ws"$s":$ws""").readKeyAsOffsetTime() shouldBe x
      }
    }
    "throw parsing exception for empty input and illegal or broken OffsetTime bytes" in {
      def checkError(json: String, error: String): Unit =
        assertReaderError(json, error)(_.readBytesAsOffsetTime())

      checkError("", "unexpected end of input, offset: 0x00000000")
      checkError("07:24:3", "unexpected end of input, offset: 0x00000007")
      checkError("07:24", "expected ':' or '+' or '-' or 'Z', offset: 0x00000004")
      checkError("07:24:33", "expected '.' or '+' or '-' or 'Z', offset: 0x00000007")
      checkError("07:24:33.123", "expected '+' or '-' or 'Z' or digit, offset: 0x0000000b")
      checkError("07:24:33.123456789", "expected '+' or '-' or 'Z', offset: 0x00000011")
      checkError("24:24:33Z", "illegal hour, offset: 0x00000001")
      checkError("24:24Z", "illegal hour, offset: 0x00000001")
      checkError("07:24+18:01", "illegal timezone offset, offset: 0x0000000a")
      checkError("07:24:33-18:01", "illegal timezone offset, offset: 0x0000000d")
      checkError("07:60:33Z", "illegal minute, offset: 0x00000004")
      checkError("07:24:60Z", "illegal second, offset: 0x00000007")
      checkError("07:24:33.+19:10", "illegal timezone offset hour, offset: 0x0000000b")
      checkError("07:24:33.+10:60", "illegal timezone offset minute, offset: 0x0000000e")
      checkError("07:24:33.+10:10:60", "illegal timezone offset second, offset: 0x00000011")
      checkError("07:24:33.+18:00:01", "illegal timezone offset, offset: 0x00000011")
      checkError("07:24:33.-18:00:01", "illegal timezone offset, offset: 0x00000011")
      forAll(genISO8859Char, minSuccessful(100)) { ch =>
        val nonNumberOrZ = if (ch >= '0' && ch <= '9' || ch == '-' || ch == '+' || ch == 'Z') 'X' else ch
        val nonSignOrZ = if (ch == '-' || ch == '+' || ch == 'Z') 'X' else ch
        val nonDigit = if (ch >= '0' && ch <= '9') 'X' else ch
        val nonColon = if (ch == ':') 'X' else ch
        val nonColonOrDoubleQuotes = if (ch == ':' || ch == '"') 'X' else ch
        val nonDotOrSignOrZ = if (ch == '.' || ch == '-' || ch == '+' || ch == 'Z') 'X' else ch
        val nonColonOrSignOrZ = if (ch == ':' || ch == '-' || ch == '+' || ch == 'Z') 'X' else ch
        checkError(s"${nonDigit}7:24:33Z", "expected digit, offset: 0x00000000")
        checkError(s"0${nonDigit}:24:33Z", "expected digit, offset: 0x00000001")
        checkError(s"07${nonColon}24:33Z", "expected ':', offset: 0x00000002")
        checkError(s"07:${nonDigit}4:33Z", "expected digit, offset: 0x00000003")
        checkError(s"07:2${nonDigit}:33Z", "expected digit, offset: 0x00000004")
        checkError(s"07:24${nonColonOrSignOrZ}33Z", "expected ':' or '+' or '-' or 'Z', offset: 0x00000005")
        checkError(s"07:24:${nonDigit}3Z", "expected digit, offset: 0x00000006")
        checkError(s"07:24:3${nonDigit}Z", "expected digit, offset: 0x00000007")
        checkError(s"07:24:33${nonDotOrSignOrZ}", "expected '.' or '+' or '-' or 'Z', offset: 0x00000008")
        checkError(s"07:24:33.${nonNumberOrZ}", "expected '+' or '-' or 'Z' or digit, offset: 0x00000009")
        checkError(s"07:24:33.123456789${nonSignOrZ}", "expected '+' or '-' or 'Z', offset: 0x00000012")
        checkError(s"07:24:33.+10:${nonDigit}0", "expected digit, offset: 0x0000000d")
        checkError(s"07:24:33.+10:1${nonDigit}", "expected digit, offset: 0x0000000e")
        checkError(s"07:24:33.+10:10:${nonDigit}0", "expected digit, offset: 0x00000010")
        checkError(s"07:24:33.+10:10:1${nonDigit}", "expected digit, offset: 0x00000011")
      }
    }
    "throw parsing exception for empty input and illegal or broken OffsetTime string" in {
      def checkError(json: String, error: String): Unit = {
        assertReaderError(json, error)(_.readOffsetTime(null))
        assertReaderError(json, error)(_.readKeyAsOffsetTime())
      }

      checkError(""""""", "unexpected end of input, offset: 0x00000001")
      checkError(""""07:24:33Z""", "unexpected end of input, offset: 0x0000000a")
      checkError(""""24:24:33Z"""", "illegal hour, offset: 0x00000002")
      checkError(""""24:24Z"""", "illegal hour, offset: 0x00000002")
      checkError(""""07:24+18:01"""", "illegal timezone offset, offset: 0x0000000b")
      checkError(""""07:24:33-18:01"""", "illegal timezone offset, offset: 0x0000000e")
      checkError(""""07:60:33Z"""", "illegal minute, offset: 0x00000005")
      checkError(""""07:24:60Z"""", "illegal second, offset: 0x00000008")
      checkError(""""07:24:33.+19:10"""", "illegal timezone offset hour, offset: 0x0000000c")
      checkError(""""07:24:33.+10:60"""", "illegal timezone offset minute, offset: 0x0000000f")
      checkError(""""07:24:33.+10:10:60"""", "illegal timezone offset second, offset: 0x00000012")
      checkError(""""07:24:33.+18:00:01"""", "illegal timezone offset, offset: 0x00000012")
      checkError(""""07:24:33.-18:00:01"""", "illegal timezone offset, offset: 0x00000012")
      forAll(genISO8859Char, minSuccessful(100)) { ch =>
        val nonNumberOrZ = if (ch >= '0' && ch <= '9' || ch == '-' || ch == '+' || ch == 'Z') 'X' else ch
        val nonSignOrZ = if (ch == '-' || ch == '+' || ch == 'Z') 'X' else ch
        val nonDigit = if (ch >= '0' && ch <= '9') 'X' else ch
        val nonColon = if (ch == ':') 'X' else ch
        val nonColonOrDoubleQuotes = if (ch == ':' || ch == '"') 'X' else ch
        val nonDoubleQuotes = if (ch == '"') 'X' else ch
        val nonDotOrSignOrZ = if (ch == '.' || ch == '-' || ch == '+' || ch == 'Z') 'X' else ch
        val nonColonOrSignOrZ = if (ch == ':' || ch == '-' || ch == '+' || ch == 'Z') 'X' else ch
        checkError(s""""${nonDigit}7:24:33Z"""", "expected digit, offset: 0x00000001")
        checkError(s""""0${nonDigit}:24:33Z"""", "expected digit, offset: 0x00000002")
        checkError(s""""07${nonColon}24:33Z"""", "expected ':', offset: 0x00000003")
        checkError(s""""07:${nonDigit}4:33Z"""", "expected digit, offset: 0x00000004")
        checkError(s""""07:2${nonDigit}:33Z"""", "expected digit, offset: 0x00000005")
        checkError(s""""07:24${nonColonOrSignOrZ}33Z"""", "expected ':' or '+' or '-' or 'Z', offset: 0x00000006")
        checkError(s""""07:24:${nonDigit}3Z"""", "expected digit, offset: 0x00000007")
        checkError(s""""07:24:3${nonDigit}Z"""", "expected digit, offset: 0x00000008")
        checkError(s""""07:24:33${nonDotOrSignOrZ}"""", "expected '.' or '+' or '-' or 'Z', offset: 0x00000009")
        checkError(s""""07:24:33.${nonNumberOrZ}"""", "expected '+' or '-' or 'Z' or digit, offset: 0x0000000a")
        checkError(s""""07:24:33.123456789${nonSignOrZ}"""", "expected '+' or '-' or 'Z', offset: 0x00000013")
        checkError(s""""07:24:33.+10${nonColonOrDoubleQuotes}"""", """expected ':' or '"', offset: 0x0000000d""")
        checkError(s""""07:24:33.+10:${nonDigit}"""", "expected digit, offset: 0x0000000e")
        checkError(s""""07:24:33.+10:1${nonDigit}"""", "expected digit, offset: 0x0000000f")
        checkError(s""""07:24:33.+10:10${nonColonOrDoubleQuotes}10"""", """expected ':' or '"', offset: 0x00000010""")
        checkError(s""""07:24:33.+10:10:${nonDigit}0"""", "expected digit, offset: 0x00000011")
        checkError(s""""07:24:33.+10:10:1${nonDigit}"""", "expected digit, offset: 0x00000012")
        checkError(s""""07:24:33.+10:10:10${nonDoubleQuotes}"""", """expected '"', offset: 0x00000013""")
      }
    }
  }
  "JsonReader.readPeriod and JsonReader.readKeyAsPeriod" should {
    "don't parse null value" in {
      assert(intercept[JsonReaderException](reader("null").readBytesAsPeriod())
        .getMessage.startsWith("""expected 'P' or '-', offset: 0x00000000"""))
      assert(intercept[JsonReaderException](reader("null").readPeriod(null))
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
      assert(intercept[JsonReaderException](reader("null").readKeyAsPeriod())
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
    }
    "return supplied default value instead of null value" in {
      val default = Period.parse("P1Y2M3D")
      reader("null").readPeriod(default) shouldBe default
    }
    "parse Period from a string representation according to JDK format that is based on ISO-8601 format" in {
      def check(s: String, ws: String): Unit = {
        val x = Period.parse(s)
        readBytesFully(s)(_.readBytesAsPeriod()) shouldBe x
        reader(s"""$ws"$s"""").readPeriod(null) shouldBe x
        reader(s"""$ws"$s":""").readKeyAsPeriod() shouldBe x
        if (x.getYears != Int.MinValue && x.getMonths != Int.MinValue && x.getDays != Int.MinValue) {
          readBytesFully(s"-$s")(_.readBytesAsPeriod()) shouldBe x.negated()
          reader(s"""$ws"-$s"""").readPeriod(null) shouldBe x.negated()
          reader(s"""$ws"-$s":""").readKeyAsPeriod() shouldBe x.negated()
        }
      }

      forAll(arbitrary[Int], arbitrary[Int], genWhitespaces, minSuccessful(10000)) { (x, y, ws) =>
        check(s"P${x}Y", ws)
        check(s"P${x}M", ws)
        check(s"P${x}D", ws)
        check(s"P${x}Y${y}M", ws)
        check(s"P${x}M${y}D", ws)
        check(s"P${x}Y${y}D", ws)
      }
      forAll(Gen.choose(-1000000, 1000000), genWhitespaces, minSuccessful(10000)) { (w, ws) =>
        check(s"P${w}W", ws)
        check(s"P1Y${w}W", ws)
        check(s"P1Y1M${w}W", ws)
      }
      forAll(Gen.choose(-1000000, 1000000), Gen.choose(-1000000, 1000000), genWhitespaces, minSuccessful(10000)) { (w, d, ws) =>
        check(s"P${w}W${d}D", ws)
        check(s"P1Y${w}W${d}D", ws)
        check(s"P1Y1M${w}W${d}D", ws)
      }
      forAll(genPeriod, genWhitespaces, minSuccessful(10000)) { (x, ws) =>
        val s = x.toString
        readBytesFully(s)(_.readBytesAsPeriod()) shouldBe x
        reader(s"""$ws"$s"""").readPeriod(null) shouldBe x
        reader(s"""$ws"$s":""").readKeyAsPeriod() shouldBe x
      }
      val r = reader("P1D2D") // reading of bytes stops after the days part
      r.readBytesAsPeriod() shouldBe Period.ofDays(1)
      r.nextByte() shouldBe '2'
    }
    "throw parsing exception for empty input and illegal or broken Period bytes" in {
      def checkError(json: String, error: String): Unit =
        assertReaderError(json, error)(_.readBytesAsPeriod())

      checkError("", "unexpected end of input, offset: 0x00000000")
      checkError("X", "expected 'P' or '-', offset: 0x00000000")
      checkError("-", "unexpected end of input, offset: 0x00000001")
      checkError("PXY", "expected '-' or digit, offset: 0x00000001")
      checkError("P-XY", "expected digit, offset: 0x00000002")
      checkError("P1XY", "expected 'Y' or 'M' or 'W' or 'D' or digit, offset: 0x00000002")
      checkError("P2147483648Y", "illegal period, offset: 0x0000000b")
      checkError("P21474836470Y", "illegal period, offset: 0x0000000b")
      checkError("P-2147483649Y", "illegal period, offset: 0x0000000b")
      checkError("P2147483648M", "illegal period, offset: 0x0000000b")
      checkError("P21474836470M", "illegal period, offset: 0x0000000b")
      checkError("P-2147483649M", "illegal period, offset: 0x0000000b")
      checkError("P2147483648W", "illegal period, offset: 0x0000000b")
      checkError("P21474836470W", "illegal period, offset: 0x0000000b")
      checkError("P-2147483649W", "illegal period, offset: 0x0000000b")
      checkError("P2147483648D", "illegal period, offset: 0x0000000b")
      checkError("P21474836470D", "illegal period, offset: 0x0000000b")
      checkError("P-2147483649D", "illegal period, offset: 0x0000000b")
      checkError("P1YXM", """expected '-' or digit, offset: 0x00000003""")
      checkError("P1Y-XM", "expected digit, offset: 0x00000004")
      checkError("P1Y1XM", "expected 'M' or 'W' or 'D' or digit, offset: 0x00000004")
      checkError("P1Y2147483648M", "illegal period, offset: 0x0000000d")
      checkError("P1Y21474836470M", "illegal period, offset: 0x0000000d")
      checkError("P1Y-2147483649M", "illegal period, offset: 0x0000000d")
      checkError("P1Y2147483648W", "illegal period, offset: 0x0000000d")
      checkError("P1Y21474836470W", "illegal period, offset: 0x0000000d")
      checkError("P1Y-2147483649W", "illegal period, offset: 0x0000000d")
      checkError("P1Y2147483648D", "illegal period, offset: 0x0000000d")
      checkError("P1Y21474836470D", "illegal period, offset: 0x0000000d")
      checkError("P1Y-2147483649D", "illegal period, offset: 0x0000000d")
      checkError("P1Y1MXW", """expected '-' or digit, offset: 0x00000005""")
      checkError("P1Y1M-XW", "expected digit, offset: 0x00000006")
      checkError("P1Y1M1XW", "expected 'W' or 'D' or digit, offset: 0x00000006")
      checkError("P1Y1M306783379W", "illegal period, offset: 0x0000000e")
      checkError("P1Y1M3067833790W", "illegal period, offset: 0x0000000e")
      checkError("P1Y1M-306783379W", "illegal period, offset: 0x0000000f")
      checkError("P1Y1M2147483648D", "illegal period, offset: 0x0000000f")
      checkError("P1Y1M21474836470D", "illegal period, offset: 0x0000000f")
      checkError("P1Y1M-2147483649D", "illegal period, offset: 0x0000000f")
      checkError("P1Y1M1WXD", """expected '-' or digit, offset: 0x00000007""")
      checkError("P1Y1M1W-XD", "expected digit, offset: 0x00000008")
      checkError("P1Y1M1W1XD", "expected 'D' or digit, offset: 0x00000008")
      checkError("P1Y1M306783378W8D", "illegal period, offset: 0x00000010")
      checkError("P1Y1M-306783378W-8D", "illegal period, offset: 0x00000012")
      checkError("P1Y1M1W2147483647D", "illegal period, offset: 0x00000011")
      checkError("P1Y1M-1W-2147483648D", "illegal period, offset: 0x00000013")
      checkError("P1Y1M0W2147483648D", "illegal period, offset: 0x00000011")
      checkError("P1Y1M0W21474836470D", "illegal period, offset: 0x00000011")
      checkError("P1Y1M0W-2147483649D", "illegal period, offset: 0x00000011")
    }
    "throw parsing exception for empty input and illegal or broken Period string" in {
      def checkError(json: String, error: String): Unit = {
        assertReaderError(json, error)(_.readPeriod(null))
        assertReaderError(json, error)(_.readKeyAsPeriod())
      }

      checkError(""""""", "unexpected end of input, offset: 0x00000001")
      checkError("""""""", "expected 'P' or '-', offset: 0x00000001")
      checkError(""""-"""", "expected 'P', offset: 0x00000002")
      checkError(""""PXY"""", "expected '-' or digit, offset: 0x00000002")
      checkError(""""P-XY"""", "expected digit, offset: 0x00000003")
      checkError(""""P1XY"""", "expected 'Y' or 'M' or 'W' or 'D' or digit, offset: 0x00000003")
      checkError(""""P2147483648Y"""", "illegal period, offset: 0x0000000c")
      checkError(""""P21474836470Y"""", "illegal period, offset: 0x0000000c")
      checkError(""""P-2147483649Y"""", "illegal period, offset: 0x0000000c")
      checkError(""""P2147483648M"""", "illegal period, offset: 0x0000000c")
      checkError(""""P21474836470M"""", "illegal period, offset: 0x0000000c")
      checkError(""""P-2147483649M"""", "illegal period, offset: 0x0000000c")
      checkError(""""P2147483648W"""", "illegal period, offset: 0x0000000c")
      checkError(""""P21474836470W"""", "illegal period, offset: 0x0000000c")
      checkError(""""P-2147483649W"""", "illegal period, offset: 0x0000000c")
      checkError(""""P2147483648D"""", "illegal period, offset: 0x0000000c")
      checkError(""""P21474836470D"""", "illegal period, offset: 0x0000000c")
      checkError(""""P-2147483649D"""", "illegal period, offset: 0x0000000c")
      checkError(""""P1YXM"""", """expected '"' or '-' or digit, offset: 0x00000004""")
      checkError(""""P1Y-XM"""", "expected digit, offset: 0x00000005")
      checkError(""""P1Y1XM"""", "expected 'M' or 'W' or 'D' or digit, offset: 0x00000005")
      checkError(""""P1Y2147483648M"""", "illegal period, offset: 0x0000000e")
      checkError(""""P1Y21474836470M"""", "illegal period, offset: 0x0000000e")
      checkError(""""P1Y-2147483649M"""", "illegal period, offset: 0x0000000e")
      checkError(""""P1Y2147483648W"""", "illegal period, offset: 0x0000000e")
      checkError(""""P1Y21474836470W"""", "illegal period, offset: 0x0000000e")
      checkError(""""P1Y-2147483649W"""", "illegal period, offset: 0x0000000e")
      checkError(""""P1Y2147483648D"""", "illegal period, offset: 0x0000000e")
      checkError(""""P1Y21474836470D"""", "illegal period, offset: 0x0000000e")
      checkError(""""P1Y-2147483649D"""", "illegal period, offset: 0x0000000e")
      checkError(""""P1Y1MXW"""", """expected '"' or '-' or digit, offset: 0x00000006""")
      checkError(""""P1Y1M-XW"""", "expected digit, offset: 0x00000007")
      checkError(""""P1Y1M1XW"""", "expected 'W' or 'D' or digit, offset: 0x00000007")
      checkError(""""P1Y1M306783379W"""", "illegal period, offset: 0x0000000f")
      checkError(""""P1Y1M3067833790W"""", "illegal period, offset: 0x0000000f")
      checkError(""""P1Y1M-306783379W"""", "illegal period, offset: 0x00000010")
      checkError(""""P1Y1M2147483648D"""", "illegal period, offset: 0x00000010")
      checkError(""""P1Y1M21474836470D"""", "illegal period, offset: 0x00000010")
      checkError(""""P1Y1M-2147483649D"""", "illegal period, offset: 0x00000010")
      checkError(""""P1Y1M1WXD"""", """expected '"' or '-' or digit, offset: 0x00000008""")
      checkError(""""P1Y1M1W-XD"""", "expected digit, offset: 0x00000009")
      checkError(""""P1Y1M1W1XD"""", "expected 'D' or digit, offset: 0x00000009")
      checkError(""""P1Y1M306783378W8D"""", "illegal period, offset: 0x00000011")
      checkError(""""P1Y1M-306783378W-8D"""", "illegal period, offset: 0x00000013")
      checkError(""""P1Y1M1W2147483647D"""", "illegal period, offset: 0x00000012")
      checkError(""""P1Y1M-1W-2147483648D"""", "illegal period, offset: 0x00000014")
      checkError(""""P1Y1M0W2147483648D"""", "illegal period, offset: 0x00000012")
      checkError(""""P1Y1M0W21474836470D"""", "illegal period, offset: 0x00000012")
      checkError(""""P1Y1M0W-2147483649D"""", "illegal period, offset: 0x00000012")
      checkError(""""P1Y1M1W1DX""", """expected '"', offset: 0x0000000a""")
    }
  }
  "JsonReader.readYear and JsonReader.readKeyAsYear" should {
    "don't parse null value" in {
      assert(intercept[JsonReaderException](reader("null").readBytesAsYear())
        .getMessage.startsWith("""expected '-' or '+' or digit, offset: 0x00000000"""))
      assert(intercept[JsonReaderException](reader("null").readYear(null))
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
      assert(intercept[JsonReaderException](reader("null").readKeyAsYear())
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
    }
    "return supplied default value instead of null value" in {
      val default = Year.parse("2008")
      reader("null").readYear(default) shouldBe default
    }
    "parse Year from a string representation according to ISO-8601 format" in {
      def check(x: Year, ws: String): Unit = {
        val s = toISO8601(x)
        readBytesFully(s)(_.readBytesAsYear()) shouldBe x
        reader(s"""$ws"$s"""").readYear(null) shouldBe x
        reader(s"""$ws"$s":""").readKeyAsYear() shouldBe x
      }

      forAll(genWhitespaces) { ws =>
        check(Year.of(-999999999), ws)
        check(Year.of(+999999999), ws)
        check(Year.of(2008), ws)
      }
      forAll(genYear, genWhitespaces, minSuccessful(10000))(check)
    }
    "throw parsing exception for empty input and illegal or broken Year bytes" in {
      def checkError(json: String, error: String): Unit =
        assertReaderError(json, error)(_.readBytesAsYear())

      checkError("", "unexpected end of input, offset: 0x00000000")
      checkError("200", "unexpected end of input, offset: 0x00000003")
      checkError("+200", "unexpected end of input, offset: 0x00000004")
      checkError("+2008", "expected digit, offset: 0x00000005")
      checkError("-0000", "illegal year, offset: 0x00000004")
      forAll(genISO8859Char, minSuccessful(100)) { ch =>
        val nonNumber = if (ch >= '0' && ch <= '9' || ch == '-' || ch == '+') 'X' else ch
        val nonDigit = if (ch >= '0' && ch <= '9') 'X' else ch
        checkError(s"${nonNumber}008", "expected '-' or '+' or digit, offset: 0x00000000")
        checkError(s"2${nonDigit}08", "expected digit, offset: 0x00000001")
        checkError(s"20${nonDigit}8", "expected digit, offset: 0x00000002")
        checkError(s"200${nonDigit}", "expected digit, offset: 0x00000003")
        checkError(s"+${nonDigit}0000", "expected digit, offset: 0x00000001")
        checkError(s"+1${nonDigit}000", "expected digit, offset: 0x00000002")
        checkError(s"+10${nonDigit}00", "expected digit, offset: 0x00000003")
        checkError(s"+100${nonDigit}0", "expected digit, offset: 0x00000004")
        checkError(s"+1000${nonDigit}", "expected digit, offset: 0x00000005")
      }
    }
    "throw parsing exception for empty input and illegal or broken Year string" in {
      def checkError(json: String, error: String): Unit = {
        assertReaderError(json, error)(_.readYear(null))
        assertReaderError(json, error)(_.readKeyAsYear())
      }

      checkError(""""""", "unexpected end of input, offset: 0x00000001")
      checkError(""""2008""", "unexpected end of input, offset: 0x00000005")
      checkError(""""+2008"""", "expected digit, offset: 0x00000006")
      checkError(""""+1000000000"""", """expected '"', offset: 0x0000000b""")
      checkError(""""-1000000000"""", """expected '"', offset: 0x0000000b""")
      checkError(""""-0000"""", "illegal year, offset: 0x00000005")
      forAll(genISO8859Char, minSuccessful(100)) { ch =>
        val nonNumber = if (ch >= '0' && ch <= '9' || ch == '-' || ch == '+') 'X' else ch
        val nonDigit = if (ch >= '0' && ch <= '9') 'X' else ch
        val nonDigitOrDoubleQuotes = if (ch >= '0' && ch <= '9' || ch == '"') 'X' else ch
        checkError(s""""${nonNumber}008"""", "expected '-' or '+' or digit, offset: 0x00000001")
        checkError(s""""2${nonDigit}08"""", "expected digit, offset: 0x00000002")
        checkError(s""""20${nonDigit}8"""", "expected digit, offset: 0x00000003")
        checkError(s""""200${nonDigit}"""", "expected digit, offset: 0x00000004")
        checkError(s""""+${nonDigit}0000"""", "expected digit, offset: 0x00000002")
        checkError(s""""+1${nonDigit}000"""", "expected digit, offset: 0x00000003")
        checkError(s""""+10${nonDigit}00"""", "expected digit, offset: 0x00000004")
        checkError(s""""+100${nonDigit}0"""", "expected digit, offset: 0x00000005")
        checkError(s""""+1000${nonDigit}"""", "expected digit, offset: 0x00000006")
        checkError(s""""-1000${nonDigitOrDoubleQuotes}"""", """expected '"' or digit, offset: 0x00000006""")
        checkError(s""""+10000${nonDigitOrDoubleQuotes}"""", """expected '"' or digit, offset: 0x00000007""")
        checkError(s""""+100000${nonDigitOrDoubleQuotes}"""", """expected '"' or digit, offset: 0x00000008""")
        checkError(s""""+1000000${nonDigitOrDoubleQuotes}"""", """expected '"' or digit, offset: 0x00000009""")
        checkError(s""""+10000000${nonDigitOrDoubleQuotes}"""", """expected '"' or digit, offset: 0x0000000a""")
      }
    }
  }
  "JsonReader.readYearMonth and JsonReader.readKeyAsYearMonth" should {
    "don't parse null value" in {
      assert(intercept[JsonReaderException](reader("null ").readBytesAsYearMonth())
        .getMessage.startsWith("""expected '-' or '+' or digit, offset: 0x00000000"""))
      assert(intercept[JsonReaderException](reader("null").readYearMonth(null))
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
      assert(intercept[JsonReaderException](reader("null").readKeyAsYearMonth())
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
    }
    "return supplied default value instead of null value" in {
      val default = YearMonth.parse("2008-01")
      reader("null").readYearMonth(default) shouldBe default
    }
    "parse YearMonth from a string representation according to ISO-8601 format" in {
      def check(x: YearMonth, ws: String): Unit = {
        val s = toISO8601(x)
        readBytesFully(s)(_.readBytesAsYearMonth()) shouldBe x
        reader(s"""$ws"$s"""").readYearMonth(null) shouldBe x
        reader(s"""$ws"$s":""").readKeyAsYearMonth() shouldBe x
      }

      forAll(genWhitespaces) { ws =>
        check(YearMonth.of(999999999, 12), ws)
        check(YearMonth.of(-999999999, 1), ws)
        check(YearMonth.of(2008, 1), ws)
      }
      forAll(genYearMonth, genWhitespaces, minSuccessful(10000))(check)
    }
    "throw parsing exception for empty input and illegal or broken YearMonth bytes" in {
      def checkError(json: String, error: String): Unit =
        assertReaderError(json, error)(_.readBytesAsYearMonth())

      checkError("", "unexpected end of input, offset: 0x00000000")
      checkError("2008-0", "unexpected end of input, offset: 0x00000006")
      checkError("+1000000000-01", "expected '-', offset: 0x0000000a")
      checkError("-1000000000-01", "expected '-', offset: 0x0000000a")
      checkError("-0000-01", "illegal year, offset: 0x00000004")
      checkError("2008-00", "illegal month, offset: 0x00000006")
      checkError("2008-13", "illegal month, offset: 0x00000006")
      forAll(genISO8859Char, minSuccessful(100)) { ch =>
        val nonNumber = if (ch >= '0' && ch <= '9' || ch == '-' || ch == '+') 'X' else ch
        val nonDigit = if (ch >= '0' && ch <= '9') 'X' else ch
        val nonDigitOrDash = if (ch >= '0' && ch <= '9' || ch == '-') 'X' else ch
        val nonDash = if (ch == '-') 'X' else ch
        checkError(s"${nonNumber}008-01", "expected '-' or '+' or digit, offset: 0x00000000")
        checkError(s"2${nonDigit}08-01", "expected digit, offset: 0x00000001")
        checkError(s"20${nonDigit}8-01", "expected digit, offset: 0x00000002")
        checkError(s"200${nonDigit}-01", "expected digit, offset: 0x00000003")
        checkError(s"2008${nonDash}01", "expected '-', offset: 0x00000004")
        checkError(s"+${nonDigit}0000-01", "expected digit, offset: 0x00000001")
        checkError(s"+1${nonDigit}000-01", "expected digit, offset: 0x00000002")
        checkError(s"+10${nonDigit}00-01", "expected digit, offset: 0x00000003")
        checkError(s"+100${nonDigit}0-01", "expected digit, offset: 0x00000004")
        checkError(s"+1000${nonDigitOrDash}-01", "expected digit, offset: 0x00000005")
        checkError(s"-1000${nonDigitOrDash}-01", "expected '-' or digit, offset: 0x00000005")
        checkError(s"+10000${nonDigitOrDash}-01", "expected '-' or digit, offset: 0x00000006")
        checkError(s"+100000${nonDigitOrDash}-01", "expected '-' or digit, offset: 0x00000007")
        checkError(s"+1000000${nonDigitOrDash}-01", "expected '-' or digit, offset: 0x00000008")
        checkError(s"+10000000${nonDigitOrDash}-01", "expected '-' or digit, offset: 0x00000009")
        checkError(s"+999999999${nonDash}01", "expected '-', offset: 0x0000000a")
        checkError(s"2008-${nonDigit}1", "expected digit, offset: 0x00000005")
        checkError(s"2008-0${nonDigit}", "expected digit, offset: 0x00000006")
      }
    }
    "throw parsing exception for empty input and illegal or broken YearMonth string" in {
      def checkError(json: String, error: String): Unit = {
        assertReaderError(json, error)(_.readYearMonth(null))
        assertReaderError(json, error)(_.readKeyAsYearMonth())
      }

      checkError(""""""", "unexpected end of input, offset: 0x00000001")
      checkError(""""2008-01""", "unexpected end of input, offset: 0x00000008")
      checkError(""""+1000000000-01"""", "expected '-', offset: 0x0000000b")
      checkError(""""-1000000000-01"""", "expected '-', offset: 0x0000000b")
      checkError(""""-0000-01"""", "illegal year, offset: 0x00000005")
      checkError(""""2008-00"""", "illegal month, offset: 0x00000007")
      checkError(""""2008-13"""", "illegal month, offset: 0x00000007")
      forAll(genISO8859Char, minSuccessful(100)) { ch =>
        val nonNumber = if (ch >= '0' && ch <= '9' || ch == '-' || ch == '+') 'X' else ch
        val nonDigit = if (ch >= '0' && ch <= '9') 'X' else ch
        val nonDigitOrDash = if (ch >= '0' && ch <= '9' || ch == '-') 'X' else ch
        val nonDash = if (ch == '-') 'X' else ch
        val nonDoubleQuotes = if (ch == '"') 'X' else ch
        checkError(s""""${nonNumber}008-01"""", "expected '-' or '+' or digit, offset: 0x00000001")
        checkError(s""""2${nonDigit}08-01"""", "expected digit, offset: 0x00000002")
        checkError(s""""20${nonDigit}8-01"""", "expected digit, offset: 0x00000003")
        checkError(s""""200${nonDigit}-01"""", "expected digit, offset: 0x00000004")
        checkError(s""""2008${nonDash}01"""", "expected '-', offset: 0x00000005")
        checkError(s""""+${nonDigit}0000-01"""", "expected digit, offset: 0x00000002")
        checkError(s""""+1${nonDigit}000-01"""", "expected digit, offset: 0x00000003")
        checkError(s""""+10${nonDigit}00-01"""", "expected digit, offset: 0x00000004")
        checkError(s""""+100${nonDigit}0-01"""", "expected digit, offset: 0x00000005")
        checkError(s""""+1000${nonDigitOrDash}-01"""", "expected digit, offset: 0x00000006")
        checkError(s""""-1000${nonDigitOrDash}-01"""", "expected '-' or digit, offset: 0x00000006")
        checkError(s""""+10000${nonDigitOrDash}-01"""", "expected '-' or digit, offset: 0x00000007")
        checkError(s""""+100000${nonDigitOrDash}-01"""", "expected '-' or digit, offset: 0x00000008")
        checkError(s""""+1000000${nonDigitOrDash}-01"""", "expected '-' or digit, offset: 0x00000009")
        checkError(s""""+10000000${nonDigitOrDash}-01"""", "expected '-' or digit, offset: 0x0000000a")
        checkError(s""""+999999999${nonDash}01"""", "expected '-', offset: 0x0000000b")
        checkError(s""""2008-${nonDigit}1"""", "expected digit, offset: 0x00000006")
        checkError(s""""2008-0${nonDigit}"""", "expected digit, offset: 0x00000007")
        checkError(s""""2008-01${nonDoubleQuotes}"""", """expected '"', offset: 0x00000008""")
      }
    }
  }
  "JsonReader.readZonedDateTime and JsonReader.readKeyAsZonedDateTime" should {
    "don't parse null value" in {
      assert(intercept[JsonReaderException](reader("null ").readBytesAsZonedDateTime())
        .getMessage.startsWith("""expected '-' or '+' or digit, offset: 0x00000000"""))
      assert(intercept[JsonReaderException](reader("null").readZonedDateTime(null))
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
      assert(intercept[JsonReaderException](reader("null").readKeyAsZonedDateTime())
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
    }
    "return supplied default value instead of null value" in {
      val default = ZonedDateTime.parse("2008-01-20T07:24Z[UTC]")
      reader("null").readZonedDateTime(default) shouldBe default
    }
    "parse ZonedDateTime from a string representation according to ISO-8601 format with optional IANA timezone identifier in JDK format" in {
      def check(s: String, ws: String): Unit = {
        val x = ZonedDateTime.parse(s)
        readBytesFully(s)(_.readBytesAsZonedDateTime()) shouldBe x
        reader(s"""$ws"$s"""").readZonedDateTime(null) shouldBe x
        reader(s"""$ws"$s":""").readKeyAsZonedDateTime() shouldBe x
      }

      forAll(genWhitespaces) { ws =>
        check("2008-01-20T07:24Z", ws)
        check("2008-01-20T07:24:33Z", ws)
        check("2008-01-20T07:24:33.Z", ws)
        check("2008-01-20T07:24:33.000Z", ws)
        check("2008-01-20T07:24+18:00", ws)
        check("2008-01-20T07:24:33+18:00", ws)
        check("2008-01-20T07:24:33+18:00[UTC+18:00]", ws)
        check("2008-01-20T07:24-18:00", ws)
        check("2008-01-20T07:24:33-18:00", ws)
        check("2008-01-20T07:24:33-18:00[UTC-18:00]", ws)
        check("+999999999-12-31T23:59:59.999999999+18:00", ws)
        check("+999999999-12-31T23:59:59.999999999-18:00", ws)
        check("-999999999-01-01T00:00:00+18:00", ws)
        check("-999999999-01-01T00:00:00-18:00", ws)
        check("+999999999-12-31T23:59:59.999999999Z[America/New_York]", ws)
        check("+999999999-12-31T23:59:59+01:00[Europe/Berlin]", ws)
        check("+999999999-12-31T23:59:59+11:00[Australia/Sydney]", ws)
        check("+999999999-12-31T23:59:59+18:00[UTC]", ws)
        check("-999999999-01-01T00:00:00Z[Asia/Tokyo]", ws)
        check("-999999999-01-01T00:00:00-18:00[UTC]", ws)
        check("2018-03-25T02:30+01:00[Europe/Warsaw]", ws)
        check("2018-03-25T02:30+00:00[Europe/Warsaw]", ws)
        check("2018-03-25T02:30+02:00[Europe/Warsaw]", ws)
        check("2018-03-25T02:30+03:00[Europe/Warsaw]", ws)
        check("2018-10-28T02:30+00:00[Europe/Warsaw]", ws)
        check("2018-10-28T02:30+01:00[Europe/Warsaw]", ws)
        check("2018-10-28T02:30+02:00[Europe/Warsaw]", ws)
        check("2018-10-28T02:30+03:00[Europe/Warsaw]", ws)
      }
      forAll(genZonedDateTime, genWhitespaces, minSuccessful(100))((x, ws) => {
        val s = x.toString
        readBytesFully(s)(_.readBytesAsZonedDateTime()) shouldBe x
        reader(s"""$ws"$s"""").readZonedDateTime(null) shouldBe x
        reader(s"""$ws"$s":$ws""").readKeyAsZonedDateTime() shouldBe x
      })
    }
    "throw parsing exception for empty input and illegal or broken ZonedDateTime bytes" in {
      def checkError(json: String, error: String): Unit = {
        assertReaderError(json, error)(_.readBytesAsZonedDateTime())
      }

      checkError("", "unexpected end of input, offset: 0x00000000")
      checkError("2008-01-20T07:24", "expected ':' or '+' or '-' or 'Z', offset: 0x0000000f")
      checkError("2008-01-20T07:24:33", "expected '.' or '+' or '-' or 'Z', offset: 0x00000012")
      checkError("2008-01-20T07:24:33Z[UTC", "unexpected end of input, offset: 0x00000018")
      checkError("+1000000000-01-20T07:24:33Z[UTC]", "expected '-', offset: 0x0000000a")
      checkError("-1000000000-01-20T07:24:33Z[UTC]", "expected '-', offset: 0x0000000a")
      checkError("2008-01-20T07:24:33X[UTC]", "expected '.' or '+' or '-' or 'Z', offset: 0x00000013")
      checkError("2008-01-20T07:24:33.[UTC]", "expected '+' or '-' or 'Z' or digit, offset: 0x00000014")
      checkError("2008-01-20T07:24:33.000[UTC]", "expected '+' or '-' or 'Z' or digit, offset: 0x00000017")
      checkError("2008-01-20T07:24:33.123456789X[UTC]", "expected '+' or '-' or 'Z', offset: 0x0000001d")
      checkError("2008-01-20T07:24:33.1234567890[UTC]", "expected '+' or '-' or 'Z', offset: 0x0000001d")
      checkError("-0000-01-20T07:24:33Z[UTC]", "illegal year, offset: 0x00000004")
      checkError("2008-00-20T07:24:33Z[UTC]", "illegal month, offset: 0x00000006")
      checkError("2008-13-20T07:24:33Z[UTC]", "illegal month, offset: 0x00000006")
      checkError("2008-01-00T07:24:33Z[UTC]", "illegal day, offset: 0x00000009")
      checkError("2008-01-32T07:24:33Z[UTC]", "illegal day, offset: 0x00000009")
      checkError("2007-02-29T07:24:33Z[UTC]", "illegal day, offset: 0x00000009")
      checkError("2008-02-30T07:24:33Z[UTC]", "illegal day, offset: 0x00000009")
      checkError("2008-03-32T07:24:33Z[UTC]", "illegal day, offset: 0x00000009")
      checkError("2008-04-31T07:24:33Z[UTC]", "illegal day, offset: 0x00000009")
      checkError("2008-05-32T07:24:33Z[UTC]", "illegal day, offset: 0x00000009")
      checkError("2008-06-31T07:24:33Z[UTC]", "illegal day, offset: 0x00000009")
      checkError("2008-07-32T07:24:33Z[UTC]", "illegal day, offset: 0x00000009")
      checkError("2008-08-32T07:24:33Z[UTC]", "illegal day, offset: 0x00000009")
      checkError("2008-09-31T07:24:33Z[UTC]", "illegal day, offset: 0x00000009")
      checkError("2008-10-32T07:24:33Z[UTC]", "illegal day, offset: 0x00000009")
      checkError("2008-11-31T07:24:33Z[UTC]", "illegal day, offset: 0x00000009")
      checkError("2008-12-32T07:24:33Z[UTC]", "illegal day, offset: 0x00000009")
      checkError("2008-01-20T24:24:33Z[UTC]", "illegal hour, offset: 0x0000000c")
      checkError("2008-01-20T24:24Z[UTC]", "illegal hour, offset: 0x0000000c")
      checkError("2008-01-20T07:60:33Z[UTC]", "illegal minute, offset: 0x0000000f")
      checkError("2008-01-20T07:24:60Z[UTC]", "illegal second, offset: 0x00000012")
      checkError("2008-01-20T07:24:33+[UTC]", "expected digit, offset: 0x00000014")
      checkError("2008-01-20T07:24:33-[UTC]", "expected digit, offset: 0x00000014")
      checkError("2008-01-20T07:24:33.+[UTC]", "expected digit, offset: 0x00000015")
      checkError("2008-01-20T07:24:33.+1[UTC]", "expected digit, offset: 0x00000016")
      checkError("2008-01-20T07:24:33.+10:[UTC]", "expected digit, offset: 0x00000018")
      checkError("2008-01-20T07:24:33.+10:1[UTC]", "expected digit, offset: 0x00000019")
      checkError("2008-01-20T07:24:33.+10:10[]", "illegal timezone, offset: 0x0000001b")
      checkError("2008-01-20T07:24:33.+10:10:X0[UTC]", "expected digit, offset: 0x0000001b")
      checkError("2008-01-20T07:24:33.+10:10:1,[UTC]", "expected digit, offset: 0x0000001c")
      checkError("2008-01-20T07:24:33.+18:01[UTC]", "illegal timezone offset, offset: 0x00000019")
      checkError("2008-01-20T07:24:33.-18:01[UTC]", "illegal timezone offset, offset: 0x00000019")
      checkError("2008-01-20T07:24:33.+20:10[UTC]", "illegal timezone offset hour, offset: 0x00000016")
      checkError("2008-01-20T07:24:33.+10:60[UTC]", "illegal timezone offset minute, offset: 0x00000019")
      checkError("2008-01-20T07:24:33.+10:10:60[UTC]", "illegal timezone offset second, offset: 0x0000001c")
      checkError("+999999999-12-31T23:59:59Z[Asia/Tokyo]", "illegal date-time, offset: 0x00000025")
      checkError("+999999999-12-31T23:30:00Z[Europe/Berlin]", "illegal date-time, offset: 0x00000028")
      checkError("+999999999-12-31T23:59:59+10:00[Australia/Sydney]", "illegal date-time, offset: 0x00000030")
      checkError("+999999999-12-31T23:59:59-18:00[UTC]", "illegal date-time, offset: 0x00000023")
      checkError("-999999999-01-01T00:00:00+18:00[UTC]", "illegal date-time, offset: 0x00000023")
      forAll(genISO8859Char, minSuccessful(100)) { ch =>
        val nonNumber = if (ch >= '0' && ch <= '9' || ch == '-' || ch == '+') 'X' else ch
        val nonDigit = if (ch >= '0' && ch <= '9') 'X' else ch
        val nonDigitOrDash = if (ch >= '0' && ch <= '9' || ch == '-') 'X' else ch
        val nonDash = if (ch == '-') 'X' else ch
        val nonT = if (ch == 'T') 'X' else ch
        val nonColon = if (ch == ':') 'X' else ch
        val nonColonOrSignOrZ = if (ch == ':' || ch == '-' || ch == '+' || ch == 'Z') 'X' else ch
        checkError(s"${nonNumber}008-01-20T07:24:33Z[UTC]", "expected '-' or '+' or digit, offset: 0x00000000")
        checkError(s"2${nonDigit}08-01-20T07:24:33Z[UTC]", "expected digit, offset: 0x00000001")
        checkError(s"20${nonDigit}8-01-20T07:24:33Z[UTC]", "expected digit, offset: 0x00000002")
        checkError(s"200${nonDigit}-01-20T07:24:33Z[UTC]", "expected digit, offset: 0x00000003")
        checkError(s"2008${nonDash}01-20T07:24:33Z[UTC]", "expected '-', offset: 0x00000004")
        checkError(s"+${nonDigit}0000-01-20T07:24:33Z[UTC]", "expected digit, offset: 0x00000001")
        checkError(s"+1${nonDigit}000-01-20T07:24:33Z[UTC]", "expected digit, offset: 0x00000002")
        checkError(s"+10${nonDigit}00-01-20T07:24:33Z[UTC]", "expected digit, offset: 0x00000003")
        checkError(s"+100${nonDigit}0-01-20T07:24:33Z[UTC]", "expected digit, offset: 0x00000004")
        checkError(s"+1000${nonDigit}-01-20T07:24:33Z[UTC]", "expected digit, offset: 0x00000005")
        checkError(s"-1000${nonDigitOrDash}-01-20T07:24:33Z[UTC]", "expected '-' or digit, offset: 0x00000005")
        checkError(s"+10000${nonDigitOrDash}-01-20T07:24:33Z[UTC]", "expected '-' or digit, offset: 0x00000006")
        checkError(s"+100000${nonDigitOrDash}-01-20T07:24:33Z[UTC]", "expected '-' or digit, offset: 0x00000007")
        checkError(s"+1000000${nonDigitOrDash}-01-20T07:24:33Z[UTC]", "expected '-' or digit, offset: 0x00000008")
        checkError(s"+10000000${nonDigitOrDash}-01-20T07:24:33Z[UTC]", "expected '-' or digit, offset: 0x00000009")
        checkError(s"+999999999${nonDash}01-20T07:24:33Z[UTC]", "expected '-', offset: 0x0000000a")
        checkError(s"2008-${nonDigit}1-20T07:24:33Z[UTC]", "expected digit, offset: 0x00000005")
        checkError(s"2008-0${nonDigit}-20T07:24:33Z[UTC]", "expected digit, offset: 0x00000006")
        checkError(s"2008-01${nonDash}20T07:24:33Z[UTC]", "expected '-', offset: 0x00000007")
        checkError(s"2008-01-${nonDigit}0T07:24:33Z[UTC]", "expected digit, offset: 0x00000008")
        checkError(s"2008-01-2${nonDigit}T07:24:33Z[UTC]", "expected digit, offset: 0x00000009")
        checkError(s"2008-01-20${nonT}07:24:33Z[UTC]", "expected 'T', offset: 0x0000000a")
        checkError(s"2008-01-20T${nonDigit}7:24:33Z[UTC]", "expected digit, offset: 0x0000000b")
        checkError(s"2008-01-20T0${nonDigit}:24:33Z[UTC]", "expected digit, offset: 0x0000000c")
        checkError(s"2008-01-20T07${nonColon}24:33Z[UTC]", "expected ':', offset: 0x0000000d")
        checkError(s"2008-01-20T07:${nonDigit}4:33Z[UTC]", "expected digit, offset: 0x0000000e")
        checkError(s"2008-01-20T07:2${nonDigit}:33Z[UTC]", "expected digit, offset: 0x0000000f")
        checkError(s"2008-01-20T07:24${nonColonOrSignOrZ}33Z[UTC]", "expected ':' or '+' or '-' or 'Z', offset: 0x00000010")
        checkError(s"2008-01-20T07:24:${nonDigit}3Z[UTC]", "expected digit, offset: 0x00000011")
        checkError(s"2008-01-20T07:24:3${nonDigit}Z[UTC]", "expected digit, offset: 0x00000012")
        checkError(s"2008-01-20T07:24:33.+${nonDigit}0:10[UTC]", "expected digit, offset: 0x00000015")
        checkError(s"2008-01-20T07:24:33.+1${nonDigit}:10[UTC]", "expected digit, offset: 0x00000016")
        checkError(s"2008-01-20T07:24:33.+10:${nonDigit}0[UTC]", "expected digit, offset: 0x00000018")
        checkError(s"2008-01-20T07:24:33.+10:1${nonDigit}[UTC]", "expected digit, offset: 0x00000019")
      }
    }
    "throw parsing exception for empty input and illegal or broken ZonedDateTime string" in {
      def checkError(json: String, error: String): Unit = {
        assertReaderError(json, error)(_.readZonedDateTime(null))
        assertReaderError(json, error)(_.readKeyAsZonedDateTime())
      }

      checkError(""""""", "unexpected end of input, offset: 0x00000001")
      checkError(""""2008-01-20T07:24:33Z[UTC]""", "unexpected end of input, offset: 0x0000001a")
      checkError(""""+1000000000-01-20T07:24:33Z[UTC]"""", "expected '-', offset: 0x0000000b")
      checkError(""""-1000000000-01-20T07:24:33Z[UTC]"""", "expected '-', offset: 0x0000000b")
      checkError(""""2008-01-20T07:24:33X[UTC]"""", "expected '.' or '+' or '-' or 'Z', offset: 0x00000014")
      checkError(""""2008-01-20T07:24:33ZZ""", """expected '[' or '"', offset: 0x00000015""")
      checkError(""""2008-01-20T07:24:33.[UTC]"""", "expected '+' or '-' or 'Z' or digit, offset: 0x00000015")
      checkError(""""2008-01-20T07:24:33.000[UTC]"""", "expected '+' or '-' or 'Z' or digit, offset: 0x00000018")
      checkError(""""2008-01-20T07:24:33.123456789X[UTC]"""", "expected '+' or '-' or 'Z', offset: 0x0000001e")
      checkError(""""2008-01-20T07:24:33.1234567890[UTC]"""", "expected '+' or '-' or 'Z', offset: 0x0000001e")
      checkError(""""-0000-01-20T07:24:33Z[UTC]"""", "illegal year, offset: 0x00000005")
      checkError(""""2008-00-20T07:24:33Z[UTC]"""", "illegal month, offset: 0x00000007")
      checkError(""""2008-13-20T07:24:33Z[UTC]"""", "illegal month, offset: 0x00000007")
      checkError(""""2008-01-00T07:24:33Z[UTC]"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-01-32T07:24:33Z[UTC]"""", "illegal day, offset: 0x0000000a")
      checkError(""""2007-02-29T07:24:33Z[UTC]"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-02-30T07:24:33Z[UTC]"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-03-32T07:24:33Z[UTC]"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-04-31T07:24:33Z[UTC]"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-05-32T07:24:33Z[UTC]"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-06-31T07:24:33Z[UTC]"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-07-32T07:24:33Z[UTC]"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-08-32T07:24:33Z[UTC]"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-09-31T07:24:33Z[UTC]"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-10-32T07:24:33Z[UTC]"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-11-31T07:24:33Z[UTC]"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-12-32T07:24:33Z[UTC]"""", "illegal day, offset: 0x0000000a")
      checkError(""""2008-01-20T24:24:33Z[UTC]"""", "illegal hour, offset: 0x0000000d")
      checkError(""""2008-01-20T24:24Z[UTC]"""", "illegal hour, offset: 0x0000000d")
      checkError(""""2008-01-20T07:60:33Z[UTC]"""", "illegal minute, offset: 0x00000010")
      checkError(""""2008-01-20T07:24:60Z[UTC]"""", "illegal second, offset: 0x00000013")
      checkError(""""2008-01-20T07:24:33+[UTC]"""", "expected digit, offset: 0x00000015")
      checkError(""""2008-01-20T07:24:33-[UTC]"""", "expected digit, offset: 0x00000015")
      checkError(""""2008-01-20T07:24:33.+[UTC]"""", "expected digit, offset: 0x00000016")
      checkError(""""2008-01-20T07:24:33.+1[UTC]"""", "expected digit, offset: 0x00000017")
      checkError(""""2008-01-20T07:24:33.+10=[UTC]"""", """expected ':' or '[' or '"', offset: 0x00000018""")
      checkError(""""2008-01-20T07:24:33.+10:[UTC]"""", "expected digit, offset: 0x00000019")
      checkError(""""2008-01-20T07:24:33.+10:1[UTC]"""", "expected digit, offset: 0x0000001a")
      checkError(""""2008-01-20T07:24:33.+10:10[]"""", "illegal timezone, offset: 0x0000001c")
      checkError(""""2008-01-20T07:24:33.+10:10=10[UTC]"""", """expected ':' or '[' or '"', offset: 0x0000001b""")
      checkError(""""2008-01-20T07:24:33.+10:10:X0[UTC]"""", "expected digit, offset: 0x0000001c")
      checkError(""""2008-01-20T07:24:33.+10:10:1,[UTC]"""", "expected digit, offset: 0x0000001d")
      checkError(""""2008-01-20T07:24:33.+10:10:10[UTC]X"""", """expected '"', offset: 0x00000023""")
      checkError(""""2008-01-20T07:24:33.+18:01[UTC]"""", "illegal timezone offset, offset: 0x0000001a")
      checkError(""""2008-01-20T07:24:33.-18:01[UTC]"""", "illegal timezone offset, offset: 0x0000001a")
      checkError(""""2008-01-20T07:24:33.+20:10[UTC]"""", "illegal timezone offset hour, offset: 0x00000017")
      checkError(""""2008-01-20T07:24:33.+10:60[UTC]"""", "illegal timezone offset minute, offset: 0x0000001a")
      checkError(""""2008-01-20T07:24:33.+10:10:60[UTC]"""", "illegal timezone offset second, offset: 0x0000001d")
      checkError(""""+999999999-12-31T23:59:59Z[Asia/Tokyo]"""", "illegal date-time, offset: 0x00000026")
      checkError(""""+999999999-12-31T23:30:00Z[Europe/Berlin]"""", "illegal date-time, offset: 0x00000029")
      checkError(""""+999999999-12-31T23:59:59+10:00[Australia/Sydney]"""", "illegal date-time, offset: 0x00000031")
      checkError(""""+999999999-12-31T23:59:59-18:00[UTC]"""", "illegal date-time, offset: 0x00000024")
      checkError(""""-999999999-01-01T00:00:00+18:00[UTC]"""", "illegal date-time, offset: 0x00000024")
      forAll(genISO8859Char, minSuccessful(100)) { ch =>
        val nonNumber = if (ch >= '0' && ch <= '9' || ch == '-' || ch == '+') 'X' else ch
        val nonDigit = if (ch >= '0' && ch <= '9') 'X' else ch
        val nonDigitOrDash = if (ch >= '0' && ch <= '9' || ch == '-') 'X' else ch
        val nonDash = if (ch == '-') 'X' else ch
        val nonT = if (ch == 'T') 'X' else ch
        val nonColon = if (ch == ':') 'X' else ch
        val nonColonOrSignOrZ = if (ch == ':' || ch == '-' || ch == '+' || ch == 'Z') 'X' else ch
        checkError(s""""${nonNumber}008-01-20T07:24:33Z[UTC]"""", "expected '-' or '+' or digit, offset: 0x00000001")
        checkError(s""""2${nonDigit}08-01-20T07:24:33Z[UTC]"""", "expected digit, offset: 0x00000002")
        checkError(s""""20${nonDigit}8-01-20T07:24:33Z[UTC]"""", "expected digit, offset: 0x00000003")
        checkError(s""""200${nonDigit}-01-20T07:24:33Z[UTC]"""", "expected digit, offset: 0x00000004")
        checkError(s""""2008${nonDash}01-20T07:24:33Z[UTC]"""", "expected '-', offset: 0x00000005")
        checkError(s""""+${nonDigit}0000-01-20T07:24:33Z[UTC]"""", "expected digit, offset: 0x00000002")
        checkError(s""""+1${nonDigit}000-01-20T07:24:33Z[UTC]"""", "expected digit, offset: 0x00000003")
        checkError(s""""+10${nonDigit}00-01-20T07:24:33Z[UTC]"""", "expected digit, offset: 0x00000004")
        checkError(s""""+100${nonDigit}0-01-20T07:24:33Z[UTC]"""", "expected digit, offset: 0x00000005")
        checkError(s""""+1000${nonDigit}-01-20T07:24:33Z[UTC]"""", "expected digit, offset: 0x00000006")
        checkError(s""""-1000${nonDigitOrDash}-01-20T07:24:33Z[UTC]"""", "expected '-' or digit, offset: 0x00000006")
        checkError(s""""+10000${nonDigitOrDash}-01-20T07:24:33Z[UTC]"""", "expected '-' or digit, offset: 0x00000007")
        checkError(s""""+100000${nonDigitOrDash}-01-20T07:24:33Z[UTC]"""", "expected '-' or digit, offset: 0x00000008")
        checkError(s""""+1000000${nonDigitOrDash}-01-20T07:24:33Z[UTC]"""", "expected '-' or digit, offset: 0x00000009")
        checkError(s""""+10000000${nonDigitOrDash}-01-20T07:24:33Z[UTC]"""", "expected '-' or digit, offset: 0x0000000a")
        checkError(s""""+999999999${nonDash}01-20T07:24:33Z[UTC]"""", "expected '-', offset: 0x0000000b")
        checkError(s""""2008-${nonDigit}1-20T07:24:33Z[UTC]"""", "expected digit, offset: 0x00000006")
        checkError(s""""2008-0${nonDigit}-20T07:24:33Z[UTC]"""", "expected digit, offset: 0x00000007")
        checkError(s""""2008-01${nonDash}20T07:24:33Z[UTC]"""", "expected '-', offset: 0x00000008")
        checkError(s""""2008-01-${nonDigit}0T07:24:33Z[UTC]"""", "expected digit, offset: 0x00000009")
        checkError(s""""2008-01-2${nonDigit}T07:24:33Z[UTC]"""", "expected digit, offset: 0x0000000a")
        checkError(s""""2008-01-20${nonT}07:24:33Z[UTC]"""", "expected 'T', offset: 0x0000000b")
        checkError(s""""2008-01-20T${nonDigit}7:24:33Z[UTC]"""", "expected digit, offset: 0x0000000c")
        checkError(s""""2008-01-20T0${nonDigit}:24:33Z[UTC]"""", "expected digit, offset: 0x0000000d")
        checkError(s""""2008-01-20T07${nonColon}24:33Z[UTC]"""", "expected ':', offset: 0x0000000e")
        checkError(s""""2008-01-20T07:${nonDigit}4:33Z[UTC]"""", "expected digit, offset: 0x0000000f")
        checkError(s""""2008-01-20T07:2${nonDigit}:33Z[UTC]"""", "expected digit, offset: 0x00000010")
        checkError(s""""2008-01-20T07:24${nonColonOrSignOrZ}33Z[UTC]"""", "expected ':' or '+' or '-' or 'Z', offset: 0x00000011")
        checkError(s""""2008-01-20T07:24:${nonDigit}3Z[UTC]"""", "expected digit, offset: 0x00000012")
        checkError(s""""2008-01-20T07:24:3${nonDigit}Z[UTC]"""", "expected digit, offset: 0x00000013")
        checkError(s""""2008-01-20T07:24:33.+${nonDigit}0:10[UTC]"""", "expected digit, offset: 0x00000016")
        checkError(s""""2008-01-20T07:24:33.+1${nonDigit}:10[UTC]"""", "expected digit, offset: 0x00000017")
        checkError(s""""2008-01-20T07:24:33.+10:${nonDigit}0[UTC]"""", "expected digit, offset: 0x00000019")
        checkError(s""""2008-01-20T07:24:33.+10:1${nonDigit}[UTC]"""", "expected digit, offset: 0x0000001a")
      }
    }
  }
  "JsonReader.readZoneId and JsonReader.readKeyAsZoneId" should {
    "don't parse null value" in {
      assert(intercept[JsonReaderException](reader("null").readBytesAsZoneId())
        .getMessage.startsWith("""illegal timezone, offset: 0x00000004"""))
      assert(intercept[JsonReaderException](reader("null").readZoneId(null))
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
      assert(intercept[JsonReaderException](reader("null").readKeyAsZoneId())
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
    }
    "return supplied default value instead of null value" in {
      val default = ZoneId.of("Europe/Warsaw")
      reader("null").readZoneId(default) shouldBe default
    }
    "parse ZoneId from a string representation according to ISO-8601 format for timezone offset or JDK format for IANA timezone identifier" in {
      forAll(genZoneId, genWhitespaces, minSuccessful(1000)) { (x, ws) =>
        val s = x.toString
        readBytesFully(s)(_.readBytesAsZoneId()) shouldBe x
        reader(s"""$ws"$s"""").readZoneId(null) shouldBe x
        reader(s"""$ws"$s":""").readKeyAsZoneId() shouldBe x
      }
    }
    "throw parsing exception for empty input and illegal or broken ZoneId bytes" in {
      def checkError(json: String, error: String): Unit =
        assertReaderError(json, error)(_.readBytesAsZoneId())

      checkError("", "illegal timezone, offset: 0x00000000")
      checkError("X", "illegal timezone, offset: 0x00000001")
      checkError("+", "illegal timezone, offset: 0x00000001")
      checkError("+1X", "illegal timezone, offset: 0x00000003")
      checkError("XXX", "illegal timezone, offset: 0x00000003")
      checkError("+10=", "illegal timezone, offset: 0x00000004")
      checkError("+10:", "illegal timezone, offset: 0x00000004")
      checkError("+10:1", "illegal timezone, offset: 0x00000005")
      checkError("+19:10", "illegal timezone, offset: 0x00000006")
      checkError("+10:60", "illegal timezone, offset: 0x00000006")
      checkError("+10:10:60", "illegal timezone, offset: 0x00000009")
      checkError("+18:00:01", "illegal timezone, offset: 0x00000009")
      checkError("-18:00:01", "illegal timezone, offset: 0x00000009")
      checkError("UT+", "illegal timezone, offset: 0x00000003")
      checkError("UT+10=", "illegal timezone, offset: 0x00000006")
      checkError("UT+10:", "illegal timezone, offset: 0x00000006")
      checkError("UT+10:1", "illegal timezone, offset: 0x00000007")
      checkError("UT+19:10", "illegal timezone, offset: 0x00000008")
      checkError("UT+10:60", "illegal timezone, offset: 0x00000008")
      checkError("UT+10:10:60", "illegal timezone, offset: 0x0000000b")
      checkError("UT+18:00:01", "illegal timezone, offset: 0x0000000b")
      checkError("UT-18:00:01", "illegal timezone, offset: 0x0000000b")
      checkError("UTC+", "illegal timezone, offset: 0x00000004")
      checkError("UTC+10=", "illegal timezone, offset: 0x00000007")
      checkError("UTC+10:", "illegal timezone, offset: 0x00000007")
      checkError("UTC+10:1", "illegal timezone, offset: 0x00000008")
      checkError("UTC+19:10", "illegal timezone, offset: 0x00000009")
      checkError("UTC+10:60", "illegal timezone, offset: 0x00000009")
      checkError("UTC+10:10:60", "illegal timezone, offset: 0x0000000c")
      checkError("UTC+18:00:01", "illegal timezone, offset: 0x0000000c")
      checkError("UTC-18:00:01", "illegal timezone, offset: 0x0000000c")
      checkError("GMT+", "illegal timezone, offset: 0x00000004")
      checkError("GMT+10=", "illegal timezone, offset: 0x00000007")
      checkError("GMT+10:", "illegal timezone, offset: 0x00000007")
      checkError("GMT+10:1", "illegal timezone, offset: 0x00000008")
      checkError("GMT+19:10", "illegal timezone, offset: 0x00000009")
      checkError("GMT+10:60", "illegal timezone, offset: 0x00000009")
      checkError("GMT+10:10:60", "illegal timezone, offset: 0x0000000c")
      checkError("GMT+18:00:01", "illegal timezone, offset: 0x0000000c")
      checkError("GMT-18:00:01", "illegal timezone, offset: 0x0000000c")
    }
    "throw parsing exception for empty input and illegal or broken ZoneId string" in {
      def checkError(json: String, error: String): Unit = {
        assertReaderError(json, error)(_.readZoneId(null))
        assertReaderError(json, error)(_.readKeyAsZoneId())
      }

      checkError(""""""", "unexpected end of input, offset: 0x00000001")
      checkError("""""""", "illegal timezone, offset: 0x00000001")
      checkError(""""+"""", "illegal timezone, offset: 0x00000002")
      checkError(""""+1X"""", "illegal timezone, offset: 0x00000004")
      checkError(""""XXX"""", "illegal timezone, offset: 0x00000004")
      checkError(""""+10="""", "illegal timezone, offset: 0x00000005")
      checkError(""""+10:"""", "illegal timezone, offset: 0x00000005")
      checkError(""""+10:1"""", "illegal timezone, offset: 0x00000006")
      checkError(""""+19:10"""", "illegal timezone, offset: 0x00000007")
      checkError(""""+10:60"""", "illegal timezone, offset: 0x00000007")
      checkError(""""+10:10:60"""", "illegal timezone, offset: 0x0000000a")
      checkError(""""+18:00:01"""", "illegal timezone, offset: 0x0000000a")
      checkError(""""-18:00:01"""", "illegal timezone, offset: 0x0000000a")
      checkError(""""UT+"""", "illegal timezone, offset: 0x00000004")
      checkError(""""UT+10="""", "illegal timezone, offset: 0x00000007")
      checkError(""""UT+10:"""", "illegal timezone, offset: 0x00000007")
      checkError(""""UT+10:1"""", "illegal timezone, offset: 0x00000008")
      checkError(""""UT+19:10"""", "illegal timezone, offset: 0x00000009")
      checkError(""""UT+10:60"""", "illegal timezone, offset: 0x00000009")
      checkError(""""UT+10:10:60"""", "illegal timezone, offset: 0x0000000c")
      checkError(""""UT+18:00:01"""", "illegal timezone, offset: 0x0000000c")
      checkError(""""UT-18:00:01"""", "illegal timezone, offset: 0x0000000c")
      checkError(""""UTC+"""", "illegal timezone, offset: 0x00000005")
      checkError(""""UTC+10="""", "illegal timezone, offset: 0x00000008")
      checkError(""""UTC+10:"""", "illegal timezone, offset: 0x00000008")
      checkError(""""UTC+10:1"""", "illegal timezone, offset: 0x00000009")
      checkError(""""UTC+19:10"""", "illegal timezone, offset: 0x0000000a")
      checkError(""""UTC+10:60"""", "illegal timezone, offset: 0x0000000a")
      checkError(""""UTC+10:10:60"""", "illegal timezone, offset: 0x0000000d")
      checkError(""""UTC+18:00:01"""", "illegal timezone, offset: 0x0000000d")
      checkError(""""UTC-18:00:01"""", "illegal timezone, offset: 0x0000000d")
      checkError(""""GMT+"""", "illegal timezone, offset: 0x00000005")
      checkError(""""GMT+10="""", "illegal timezone, offset: 0x00000008")
      checkError(""""GMT+10:"""", "illegal timezone, offset: 0x00000008")
      checkError(""""GMT+10:1"""", "illegal timezone, offset: 0x00000009")
      checkError(""""GMT+19:10"""", "illegal timezone, offset: 0x0000000a")
      checkError(""""GMT+10:60"""", "illegal timezone, offset: 0x0000000a")
      checkError(""""GMT+10:10:60"""", "illegal timezone, offset: 0x0000000d")
      checkError(""""GMT+18:00:01"""", "illegal timezone, offset: 0x0000000d")
      checkError(""""GMT-18:00:01"""", "illegal timezone, offset: 0x0000000d")
    }
  }
  "JsonReader.readZoneOffset and JsonReader.readKeyAsZoneOffset" should {
    "don't parse null value" in {
      assert(intercept[JsonReaderException](reader("null").readBytesAsZoneOffset())
        .getMessage.startsWith("""expected '+' or '-' or 'Z', offset: 0x00000000"""))
      assert(intercept[JsonReaderException](reader("null").readZoneOffset(null))
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
      assert(intercept[JsonReaderException](reader("null").readKeyAsZoneOffset())
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
    }
    "return supplied default value instead of null value" in {
      val default = ZoneOffset.of("+01:00")
      reader("null").readZoneOffset(default) shouldBe default
    }
    "parse ZoneOffset from a string representation according to ISO-8601 format" in {
      def check(s: String, ws: String): Unit = {
        val x = ZoneOffset.of(s)
        readBytesFully(s)(_.readBytesAsZoneOffset()) shouldBe x
        reader(s"""$ws"$s"""").readZoneOffset(null) shouldBe x
        reader(s"""$ws"$s"}]""").readZoneOffset(null) shouldBe x // enough bytes after the value to enable the fast path
        reader(s"""$ws"$s":""").readKeyAsZoneOffset() shouldBe x
      }

      forAll(genWhitespaces) { ws =>
        check("Z", ws)
        check("+00", ws)
        check("+00:00", ws)
        check("-00", ws)
        check("-00:00", ws)
        check("+18", ws)
        check("+18:00", ws)
        check("-18", ws)
        check("-18:00", ws)
      }
      forAll(genZoneOffset, genWhitespaces, minSuccessful(10000)) { (x, ws) =>
        val s = x.toString
        readBytesFully(s)(_.readBytesAsZoneOffset()) shouldBe x
        reader(s"""$ws"$s"""").readZoneOffset(null) shouldBe x
        reader(s"""$ws"$s"}]""").readZoneOffset(null) shouldBe x // enough bytes after the value to enable the fast path
        reader(s"""$ws"$s":""").readKeyAsZoneOffset() shouldBe x
      }
    }
    "throw parsing exception for empty input and illegal or broken ZoneOffset bytes" in {
      def checkError(json: String, error: String): Unit = {
        assertReaderError(json, error)(_.readBytesAsZoneOffset())
      }

      checkError("", "unexpected end of input, offset: 0x00000000")
      checkError("X", "expected '+' or '-' or 'Z', offset: 0x00000000")
      checkError("+19:10", "illegal timezone offset hour, offset: 0x00000002")
      checkError("+10:60", "illegal timezone offset minute, offset: 0x00000005")
      checkError("+10:10:60", "illegal timezone offset second, offset: 0x00000008")
      checkError("+18:00:01", "illegal timezone offset, offset: 0x00000008")
      checkError("+18:01", "illegal timezone offset, offset: 0x00000005")
      checkError("-18:01", "illegal timezone offset, offset: 0x00000005")
      checkError("-18:00:01", "illegal timezone offset, offset: 0x00000008")
      forAll(genISO8859Char, minSuccessful(100)) { ch =>
        val nonDigit = if (ch >= '0' && ch <= '9') 'X' else ch
        val nonColonOrDoubleQuotes = if (ch == ':' || ch == '"') 'X' else ch
        checkError(s"+${nonDigit}0:10:10", "expected digit, offset: 0x00000001")
        checkError(s"+1${nonDigit}:10:10", "expected digit, offset: 0x00000002")
        checkError(s"+10:${nonDigit}0:10", "expected digit, offset: 0x00000004")
        checkError(s"+10:1${nonDigit}:10", "expected digit, offset: 0x00000005")
        checkError(s"+10:10:${nonDigit}0", "expected digit, offset: 0x00000007")
        checkError(s"+10:10:1${nonDigit}", "expected digit, offset: 0x00000008")
      }
    }
    "throw parsing exception for empty input and illegal or broken ZoneOffset string" in {
      def checkError(json: String, error: String): Unit = {
        assertReaderError(json, error)(_.readZoneOffset(null))
        assertReaderError(json, error)(_.readKeyAsZoneOffset())
      }

      checkError(""""""", "unexpected end of input, offset: 0x00000001")
      checkError("""""""", "expected '+' or '-' or 'Z', offset: 0x00000001")
      checkError(""""+19:10"""", "illegal timezone offset hour, offset: 0x00000003")
      checkError(""""+10:60"""", "illegal timezone offset minute, offset: 0x00000006")
      checkError(""""+10:10:60"""", "illegal timezone offset second, offset: 0x00000009")
      checkError(""""+18:00:01"""", "illegal timezone offset, offset: 0x00000009")
      checkError(""""+18:01"""", "illegal timezone offset, offset: 0x00000006")
      checkError(""""-18:01"""", "illegal timezone offset, offset: 0x00000006")
      checkError(""""-18:00:01"""", "illegal timezone offset, offset: 0x00000009")
      forAll(genISO8859Char, minSuccessful(100)) { ch =>
        val nonDigit = if (ch >= '0' && ch <= '9') 'X' else ch
        val nonColonOrDoubleQuotes = if (ch == ':' || ch == '"') 'X' else ch
        val nonDoubleQuotes = if (ch == '"') 'X' else ch
        checkError(s""""+${nonDigit}0:10:10"""", "expected digit, offset: 0x00000002")
        checkError(s""""+1${nonDigit}:10:10"""", "expected digit, offset: 0x00000003")
        checkError(s""""+10${nonColonOrDoubleQuotes}10:10"""", """expected ':' or '"', offset: 0x00000004""")
        checkError(s""""+10:${nonDigit}0:10"""", "expected digit, offset: 0x00000005")
        checkError(s""""+10:1${nonDigit}:10"""", "expected digit, offset: 0x00000006")
        checkError(s""""+10:10${nonColonOrDoubleQuotes}10"""", """expected ':' or '"', offset: 0x00000007""")
        checkError(s""""+10:10:${nonDigit}0"""", "expected digit, offset: 0x00000008")
        checkError(s""""+10:10:1${nonDigit}"""", "expected digit, offset: 0x00000009")
        checkError(s""""+10:10:10${nonDoubleQuotes}"""", """expected '"', offset: 0x0000000a""")
      }
    }
  }
  "JsonReader.isCharBufEqualsTo" should {
    "return true when content of internal char buffer for the specified length is equal to the provided string" in {
      def check(s1: String, s2: String): Unit = {
        val r = reader(s""""$s1"""")
        r.isCharBufEqualsTo(r.readStringAsCharBuf(), s2) shouldBe s1 == s2
      }

      check("", "")
      check("x", "")
      check("", "x")
      check("x", "x")
      forAll(arbitrary[String], arbitrary[String], minSuccessful(10000)) { (s1, s2) =>
        whenever(s1.forall(ch => ch >= 32 && ch != '"' && ch != '\\' && !Character.isSurrogate(ch))) {
          check(s1, s2)
        }
      }
    }
    "return true when content of internal char buffer is equal to the provided substring" in {
      def check(s: String): Unit = substrings(s).foreach { x =>
        val r = reader(s""""$s"""")
        r.isCharBufEqualsTo(r.readStringAsCharBuf(), x) shouldBe true
        val r2 = reader(s""""$s"""")
        r2.isCharBufEqualsTo(r2.readStringAsCharBuf(), x + "x") shouldBe false
      }

      (0 to 40).foreach(i => check("a" * i + "óЄŁ"))
    }
    "throw exception for null value of string to compare" in {
      val r = reader("""""""")
      intercept[NullPointerException](r.isCharBufEqualsTo(r.readStringAsCharBuf(), null))
    }
  }
  "JsonReader.readKeyAsString and JsonReader.readKeyAsCharBufOrNonEscapedAsciiMatch" should {
    "throw parsing exception for missing ':' in the end" in {
      assert(intercept[JsonReaderException](reader("""""""").readKeyAsString())
        .getMessage.startsWith("unexpected end of input, offset: 0x00000002"))
      assert(intercept[JsonReaderException](reader("""""x""").readKeyAsString())
        .getMessage.startsWith("expected ':', offset: 0x00000002"))
      assert(intercept[JsonReaderException](reader("""""""").readKeyAsCharBufOrNonEscapedAsciiMatch(""))
        .getMessage.startsWith("unexpected end of input, offset: 0x00000002"))
      assert(intercept[JsonReaderException](reader("""""x""").readKeyAsCharBufOrNonEscapedAsciiMatch(""))
        .getMessage.startsWith("expected ':', offset: 0x00000002"))
      assert(intercept[JsonReaderException](reader(""""x"x""").readKeyAsCharBufOrNonEscapedAsciiMatch(""))
        .getMessage.startsWith("expected ':', offset: 0x00000003"))
    }
    "match keys split between chunks of input or followed by whitespaces without reading ahead" in {
      val r = reader("""{"key1" : 1, "key2":2, "k3":3, "k":4}""")

      // Keys that are not fully loaded yet are parsed to the internal char buffer instead of matching
      def isMatched(l: Int, s: String): Boolean = l < 0 || r.isCharBufEqualsTo(l, s)

      r.isNextToken('{') shouldBe true
      isMatched(r.readKeyAsCharBufOrNonEscapedAsciiMatch("key1"), "key1") shouldBe true
      r.readInt() shouldBe 1
      r.isNextToken(',') shouldBe true
      r.isCharBufEqualsTo(r.readKeyAsCharBufOrNonEscapedAsciiMatch("key3"), "key2") shouldBe true
      r.readInt() shouldBe 2
      r.isNextToken(',') shouldBe true
      r.isCharBufEqualsTo(r.readKeyAsCharBufOrNonEscapedAsciiMatch("k"), "k3") shouldBe true
      r.readInt() shouldBe 3
      r.isNextToken(',') shouldBe true
      isMatched(r.readKeyAsCharBufOrNonEscapedAsciiMatch("k"), "k") shouldBe true
      r.readInt() shouldBe 4

      // Not more input is read than required for the key and the buffer is not grown to match the expected key.
      // The stream fails on reading after the end of the message, like a socket that blocks waiting for the next one
      def stream(json: String): java.io.InputStream = new java.io.InputStream {
        private[this] val bs = json.getBytes(UTF_8)
        private[this] var pos = 0

        override def read(): Int = throw new IllegalStateException("unexpected read")

        override def read(b: Array[Byte], off: Int, len: Int): Int = {
          if (pos >= bs.length) throw new IllegalStateException("unexpected read")
          val n = Math.min(len, bs.length - pos)
          System.arraycopy(bs, pos, b, off, n)
          pos += n
          n
        }
      }

      val cfg = ReaderConfig.withPreferredBufSize(12).withMaxBufSize(12)
      val r1 = new JsonReader(new Array[Byte](12), 0, 0, -1, new Array[Char](0), null,
        stream("""{"id":1,"ok":true}"""), 0, cfg)
      r1.isNextToken('{') shouldBe true
      r1.readKeyAsCharBufOrNonEscapedAsciiMatch("id") shouldBe -1
      r1.readInt() shouldBe 1
      r1.isNextToken(',') shouldBe true
      r1.isCharBufEqualsTo(r1.readKeyAsCharBufOrNonEscapedAsciiMatch("description"), "ok") shouldBe true
      r1.readBoolean() shouldBe true
      r1.isNextToken('}') shouldBe true
      val r2 = new JsonReader(new Array[Byte](12), 0, 0, -1, new Array[Char](0), null,
        new java.io.ByteArrayInputStream("""{"description1":1}""".getBytes(UTF_8)), 0, cfg)
      r2.isNextToken('{') shouldBe true
      r2.isCharBufEqualsTo(r2.readKeyAsCharBufOrNonEscapedAsciiMatch("description1"), "description1") shouldBe true
      r2.readInt() shouldBe 1
      r2.isNextToken('}') shouldBe true
    }
  }
  "JsonReader.readString, JsonReader.readStringAsCharBuf, JsonReader.readKeyAsString and " +
    "JsonReader.readKeyAsCharBufOrNonEscapedAsciiMatch" should {
    def check(s: String, ws: String): Unit = {
      reader(s"""$ws"$s"""").readString(null) shouldBe s
      arrayReader(s"""$ws"$s"""").readString(null) shouldBe s
      val r = reader(s"""$ws"$s"""")
      r.isCharBufEqualsTo(r.readStringAsCharBuf(), s) shouldBe true
      reader(s"""$ws"$s":""").readKeyAsString() shouldBe s
      val r2 = reader(s"""$ws"$s":""")
      val l = r2.readKeyAsCharBufOrNonEscapedAsciiMatch(s)
      if (l >= 0) r2.isCharBufEqualsTo(l, s) shouldBe true
      val r4 = arrayReader(s"""$ws"$s":""") // only fully loaded ASCII keys are matched by bytes
      val l4 = r4.readKeyAsCharBufOrNonEscapedAsciiMatch(s)
      if (s.forall(_ < 0x80)) l4 shouldBe -1
      else r4.isCharBufEqualsTo(l4, s) shouldBe true
      val r3 = reader(s"""$ws"$s":""")
      r3.isCharBufEqualsTo(r3.readKeyAsCharBufOrNonEscapedAsciiMatch(s + "x"), s) shouldBe true
    }

    def checkEscaped(s1: String, s2: String, ws: String): Unit = {
      reader(s"""$ws"$s1"""").readString(null) shouldBe s2
      arrayReader(s"""$ws"$s1"""").readString(null) shouldBe s2
      val r = reader(s"""$ws"$s1"""")
      r.isCharBufEqualsTo(r.readStringAsCharBuf(), s2) shouldBe true
      reader(s"""$ws"$s1":""").readKeyAsString() shouldBe s2
      if (s1 != s2) { // escaped keys are never matched by bytes
        val r2 = reader(s"""$ws"$s1":""")
        r2.isCharBufEqualsTo(r2.readKeyAsCharBufOrNonEscapedAsciiMatch(s2), s2) shouldBe true
      }
    }

    def checkError(json: String, error: String): Unit = {
      assertReaderError(json, error)(_.readString(null))
      assertReaderError(json, error)(_.readStringAsCharBuf())
      assertReaderError(json, error)(_.readKeyAsString())
      assertReaderError(json, error)(_.readKeyAsCharBufOrNonEscapedAsciiMatch(""))
    }

    def checkError2(jsonBytes: Array[Byte], error: String): Unit = {
      assert(intercept[JsonReaderException](reader2(jsonBytes).readString(null)).getMessage.startsWith(error))
      assert(intercept[JsonReaderException](reader2(jsonBytes).readStringAsCharBuf()).getMessage.startsWith(error))
      assert(intercept[JsonReaderException](reader2(jsonBytes).readKeyAsString()).getMessage.startsWith(error))
      assert(intercept[JsonReaderException](reader2(jsonBytes).readKeyAsCharBufOrNonEscapedAsciiMatch(""))
        .getMessage.startsWith(error))
    }

    "don't parse null value" in {
      assert(intercept[JsonReaderException](reader("null").readString(null))
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
      assert(intercept[JsonReaderException](reader("null").readStringAsCharBuf())
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
      assert(intercept[JsonReaderException](reader("null").readKeyAsString())
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
    }
    "return supplied default value instead of null value" in {
      reader("null").readString("VVV") shouldBe "VVV"
    }
    "parse string with Unicode chars which are not escaped and are non-surrogate" in {
      Seq(1020, 1023, 1024, 1025, 5000).foreach { n => // Boundaries of switching to `TextDecoder` in Scala.js
        check("a" * n, "")
        check("\uFEFF" + "a" * n + "\uFEFF", "") // The byte order mark should not be dropped
        check("é€\uD83D\uDE00" + "a" * n + "é€\uD83D\uDE00", "")
      }
      forAll(arbitrary[String], genWhitespaces, minSuccessful(10000)) { (s, ws) =>
        whenever(s.forall(ch => ch >= 32 && ch != '"' && ch != '\\' && !Character.isSurrogate(ch))) {
          check(s, ws)
        }
      }
    }
    "parse string with valid surrogate pairs" in {
      forAll(genHighSurrogateChar, genLowSurrogateChar, genWhitespaces, minSuccessful(10000)) { (hi, lo, ws) =>
        whenever(Character.isSurrogatePair(hi, lo)) {
          check(new String(Array(hi, lo)), ws)
        }
      }
    }
    "throw parsing exception with long custom messages that have unpaired surrogate chars" in {
      val error = "a" * 1024
      assert(intercept[JsonReaderException](reader("null").decodeError(error + "\uD83D")).getMessage.startsWith(error))
    }
    "parse escaped chars of string value" in {
      forAll(genWhitespaces) { ws =>
        checkEscaped("""\b\f\n\r\t\/\\""", "\b\f\n\r\t/\\", ws)
        checkEscaped(""" \b\f\n\r\t\/\\""", " \b\f\n\r\t/\\", ws)
        checkEscaped("""  \b\f\n\r\t\/\\""", "  \b\f\n\r\t/\\", ws)
        checkEscaped("""   \b\f\n\r\t\/\\""", "   \b\f\n\r\t/\\", ws)
      }
      (0 to 20).foreach { i =>
        (0 to 20).foreach { j =>
          Seq(("\\n", "\n"), ("\\u00f3", "\u00f3"), ("\u00f3", "\u00f3"), ("\u0404", "\u0404"), ("\\u4e2d", "\u4e2d"), ("\u4e2d", "\u4e2d"),
            ("\\ud83d\\ude00", "\ud83d\ude00"), ("\ud83d\ude00", "\ud83d\ude00")).foreach { case (s1, s2) =>
            val a = "a" * i
            val b = "b" * j
            checkEscaped(s"$a$s1$b", s"$a$s2$b", "")
            checkEscaped(s"$a$s1$b$s1", s"$a$s2$b$s2", "")
            checkEscaped(s"$a\\t$b${s1}\u00e9", s"$a\t$b${s2}\u00e9", "")
          }
        }
      }
    }
    "parse string with hexadecimal escaped chars which are non-surrogate" in {
      forAll(arbitrary[String], genWhitespaces, minSuccessful(10000)) { (s, ws) =>
        whenever(s.forall(ch => !Character.isSurrogate(ch))) {
          checkEscaped(s.map((ch: Char) => toHexEscaped(ch)).mkString, s, ws)
        }
      }
    }
    "parse string with hexadecimal escaped chars which are valid surrogate pairs" in {
      forAll(genHighSurrogateChar, genLowSurrogateChar, genWhitespaces, minSuccessful(10000)) { (hi, lo, ws) =>
        whenever(Character.isSurrogatePair(hi, lo)) {
          val s = new String(Array(hi, lo))
          checkEscaped(s.map((ch: Char) => toHexEscaped(ch)).mkString, s, ws)
        }
      }
    }
    "throw parsing exception for control chars that must be escaped" in {
      forAll(genControlChar, minSuccessful(100)) { ch =>
        checkError(s""""${ch.toString}"""", "unescaped control character, offset: 0x00000001")
      }
    }
    "throw parsing exception for empty input and illegal or broken string" in {
      checkError(""""""", "unexpected end of input, offset: 0x00000001")
      checkError(""""\""", "unexpected end of input, offset: 0x00000002")
      checkError2(Array[Byte](0x22.toByte, 0xF0.toByte, 0x80.toByte, 0x80.toByte), "unexpected end of input, offset: 0x00000004")
    }
    "throw parsing exception for boolean values & numbers" in {
      checkError("true", """expected '"', offset: 0x00000000""")
      checkError("false", """expected '"', offset: 0x00000000""")
      checkError("12345", """expected '"', offset: 0x00000000""")
    }
    "throw parsing exception in case of illegal escape sequence" in {
      def checkError(s: String, error1: String, error2: String): Unit = {
        assert(intercept[JsonReaderException](reader(s""""$s"""").readString(null)).getMessage.startsWith(error1))
        assert(intercept[JsonReaderException](reader(s""""$s"""").readStringAsCharBuf()).getMessage.startsWith(error1))
        assert(intercept[JsonReaderException](reader(s""""$s":""").readKeyAsString()).getMessage.startsWith(error2))
      }

      checkError("\\x0008", "illegal escape sequence, offset: 0x00000002",
        "illegal escape sequence, offset: 0x00000002")
      checkError("\\uZ000", "expected hex digit, offset: 0x00000003", "expected hex digit, offset: 0x00000003")
      checkError("\\u0Z00", "expected hex digit, offset: 0x00000004", "expected hex digit, offset: 0x00000004")
      checkError("\\u00Z0", "expected hex digit, offset: 0x00000005", "expected hex digit, offset: 0x00000005")
      checkError("\\u000Z", "expected hex digit, offset: 0x00000006", "expected hex digit, offset: 0x00000006")
      checkError("\\u×000", "expected hex digit, offset: 0x00000003", "expected hex digit, offset: 0x00000003")
      checkError("\\u0×00", "expected hex digit, offset: 0x00000004", "expected hex digit, offset: 0x00000004")
      checkError("\\u00×0", "expected hex digit, offset: 0x00000005", "expected hex digit, offset: 0x00000005")
      checkError("\\u000×", "expected hex digit, offset: 0x00000006", "expected hex digit, offset: 0x00000006")
      checkError("\\u000", "expected hex digit, offset: 0x00000006", "expected hex digit, offset: 0x00000006")
      checkError("\\u00", "unexpected end of input, offset: 0x00000006", "expected hex digit, offset: 0x00000005")
      checkError("\\u0", "unexpected end of input, offset: 0x00000005", "unexpected end of input, offset: 0x00000006")
      checkError("\\", "unexpected end of input, offset: 0x00000003", "unexpected end of input, offset: 0x00000004")
      checkError("\\udd1e", "unexpected end of input, offset: 0x00000008",
        "unexpected end of input, offset: 0x00000009")
      checkError("\\ud834", "unexpected end of input, offset: 0x00000008",
        "unexpected end of input, offset: 0x00000009")
      checkError("\\ud834\\", "unexpected end of input, offset: 0x00000009",
        "unexpected end of input, offset: 0x0000000a")
      checkError("\\ud834\\x", "unexpected end of input, offset: 0x0000000a",
        "unexpected end of input, offset: 0x0000000b")
      checkError("\\ud834\\d834", "illegal escape sequence, offset: 0x00000008",
        "illegal escape sequence, offset: 0x00000008")
      checkError("\\ud834\\ud834", "illegal surrogate character pair, offset: 0x0000000c",
        "illegal surrogate character pair, offset: 0x0000000c")
      checkError("\\ud834x\\udd1e", "illegal escape sequence, offset: 0x00000007",
        "illegal escape sequence, offset: 0x00000007")
      checkError("\\ud834\\x0008", "illegal escape sequence, offset: 0x00000008",
        "illegal escape sequence, offset: 0x00000008")
    }
    "throw parsing exception in case of illegal byte sequence" in {
      def checkError(bytes: Array[Byte], error: String): Unit = {
        assert(intercept[JsonReaderException](reader2('"'.toByte +: bytes :+ '"'.toByte).readString(null))
          .getMessage.startsWith(error))
        assert(intercept[JsonReaderException](reader2('"'.toByte +: bytes :+ '"'.toByte).readStringAsCharBuf())
          .getMessage.startsWith(error))
        assert(intercept[JsonReaderException](reader2('"'.toByte +: bytes :+ '"'.toByte :+ ':'.toByte).readString(null))
          .getMessage.startsWith(error))
      }

      checkError(Array[Byte](0x80.toByte), "malformed byte(s): 0x80, offset: 0x00000001")
      checkError(Array[Byte](0xC0.toByte, 0x80.toByte), "malformed byte(s): 0xc0, 0x80, offset: 0x00000002")
      checkError(Array[Byte](0xC8.toByte, 0x08.toByte), "malformed byte(s): 0xc8, 0x08, offset: 0x00000002")
      checkError(Array[Byte](0xC8.toByte, 0xFF.toByte), "malformed byte(s): 0xc8, 0xff, offset: 0x00000002")
      checkError(Array[Byte](0xE0.toByte, 0x80.toByte, 0x80.toByte),
        "malformed byte(s): 0xe0, 0x80, 0x80, offset: 0x00000003")
      checkError(Array[Byte](0xE0.toByte, 0xFF.toByte, 0x80.toByte),
        "malformed byte(s): 0xe0, 0xff, 0x80, offset: 0x00000003")
      checkError(Array[Byte](0xE8.toByte, 0x88.toByte, 0x08.toByte),
        "malformed byte(s): 0xe8, 0x88, 0x08, offset: 0x00000003")
      checkError(Array[Byte](0xF0.toByte, 0x80.toByte, 0x80.toByte, 0x80.toByte),
        "malformed byte(s): 0xf0, 0x80, 0x80, 0x80, offset: 0x00000004")
      checkError(Array[Byte](0xF0.toByte, 0x9D.toByte, 0x04.toByte, 0x9E.toByte),
        "malformed byte(s): 0xf0, 0x9d, 0x04, 0x9e, offset: 0x00000004")
      checkError(Array[Byte](0xF0.toByte, 0x9D.toByte, 0x84.toByte, 0xFF.toByte),
        "malformed byte(s): 0xf0, 0x9d, 0x84, 0xff, offset: 0x00000004")
      checkError(Array[Byte](0xF0.toByte, 0x9D.toByte, 0xFF.toByte, 0x9E.toByte),
        "malformed byte(s): 0xf0, 0x9d, 0xff, 0x9e, offset: 0x00000004")
      checkError(Array[Byte](0xF0.toByte, 0xFF.toByte, 0x84.toByte, 0x9E.toByte),
        "malformed byte(s): 0xf0, 0xff, 0x84, 0x9e, offset: 0x00000004")
      checkError(Array[Byte](0xF0.toByte, 0x9D.toByte, 0x84.toByte, 0x0E.toByte),
        "malformed byte(s): 0xf0, 0x9d, 0x84, 0x0e, offset: 0x00000004")
      checkError(Array[Byte](0xF4.toByte, 0x90.toByte, 0x80.toByte, 0x80.toByte),
        "malformed byte(s): 0xf4, 0x90, 0x80, 0x80, offset: 0x00000004")
      checkError(Array[Byte](0xF7.toByte, 0xBF.toByte, 0xBF.toByte, 0xBF.toByte),
        "malformed byte(s): 0xf7, 0xbf, 0xbf, 0xbf, offset: 0x00000004")
    }
    "throw parsing exception for too long strings" in {
      val sb = new StringBuilder
      sb.append('"')
      val l = ReaderConfig.maxCharBufSize
      var i = 0
      while (i < l) {
        sb.append(' ')
        i += 1
      }
      sb.append('"')
      checkError(sb.toString, """too long string exceeded 'maxCharBufSize'""")
    }
    "parse fully and partially loaded strings equally, including malformed ones" in {
      val codec = new JsonValueCodec[String] {
        def decodeValue(in: JsonReader, default: String): String = in.readString(default)

        def encodeValue(x: String, out: JsonWriter): Unit = out.writeVal(x)

        def nullValue: String = null
      }
      val config = ReaderConfig.withAppendHexDumpToParseException(false)

      def result(f: => String): Either[String, String] =
        try new Right(f) catch { case ex: JsonReaderException => new Left(ex.getMessage) }

      val legalParts = Array("a", "bc", "0123456789abcdef", "\\n", "\\\"", "\\\\", "\\/", "\\u0041", "\\u00e9", "\\u0404",
        "\\ud83d\\ude00", "\u007f", "\u0080", "\u00ff", "\u0100", "\u07ff", "\u0800", "\u4e2d", "\uffff", "\ud800\udc00",
        "\udbff\udfff").map(_.getBytes(UTF_8))
      val illegalParts = Array("\n", "\\x", "\\u00", "\\u00\"", "\\ud83d", "\\ude00", "\\ud83d\\n", "\\ud83d\\u0041", "\\\u00e9")
        .map(_.getBytes(UTF_8)) ++ Array(Array(0x80), Array(0xBF), Array(0xC0, 0x80), Array(0xC1, 0xBF), Array(0xC2), Array(0xC3, 0xC3),
        Array(0xE0, 0x80, 0x80), Array(0xE4, 0xB8), Array(0xED, 0xA0, 0x80), Array(0xF0, 0x80, 0x80, 0x80), Array(0xF0, 0x9F, 0x98),
        Array(0xF4, 0x90, 0x80, 0x80), Array(0xF8, 0x88, 0x80, 0x80, 0x80), Array(0xFF)).map(_.map(_.toByte))
      (1 to 20000).foreach { _ =>
        val parts = Seq.fill(Random.nextInt(20)) {
          val ps = if (Random.nextInt(32) == 0) illegalParts else legalParts
          ps(Random.nextInt(ps.length))
        }
        val closingQuote = if (Random.nextInt(32) == 0) "" else "\""
        val json = ("\"".getBytes(UTF_8) +: parts :+ (closingQuote + " " * Random.nextInt(9)).getBytes(UTF_8)).toArray.flatten
        withClue(json.map(_ & 0xFF).mkString(", ") + ": ") {
          result(readFromArray(json, config)(codec)) shouldBe
            result(readFromStream(new ByteArrayInputStream(json), config.withPreferredBufSize(12))(codec))
        }
      }
    }
  }
  "JsonReader.readKeyAsChar" should {
    "throw parsing exception for missing ':' in the end" in {
      assert(intercept[JsonReaderException](reader(""""x"""").readKeyAsChar())
        .getMessage.startsWith("unexpected end of input, offset: 0x00000003"))
      assert(intercept[JsonReaderException](reader(""""x"x""").readKeyAsChar())
        .getMessage.startsWith("expected ':', offset: 0x00000003"))
    }
  }
  "JsonReader.readChar and JsonReader.readKeyAsChar" should {
    def check(ch: Char, ws: String): Unit = {
      reader(s"""$ws"${ch.toString}"""").readChar() shouldBe ch
      reader(s"""$ws"${ch.toString}":""").readKeyAsChar() shouldBe ch
    }

    def checkEscaped(escaped: String, nonEscaped: Char, ws: String): Unit = {
      reader(s"""$ws"$escaped"""").readChar() shouldBe nonEscaped
      reader(s"""$ws"$escaped":""").readKeyAsChar() shouldBe nonEscaped
    }

    def checkError(json: String, error: String): Unit = {
      assertReaderError(json, error)(_.readChar())
      assertReaderError(json, error)(_.readKeyAsChar())
    }

    def checkError2(jsonBytes: Array[Byte], error: String): Unit = {
      assert(intercept[JsonReaderException](reader2(jsonBytes).readChar()).getMessage.startsWith(error))
      assert(intercept[JsonReaderException](reader2(jsonBytes).readKeyAsChar()).getMessage.startsWith(error))
    }

    "parse Unicode char that is not escaped and is non-surrogate from string with length == 1" in {
      forAll(genChar, genWhitespaces, minSuccessful(10000)) { (ch, ws) =>
        whenever(ch >= 32 && ch != '"' && ch != '\\' && !Character.isSurrogate(ch)) {
          check(ch, ws)
        }
      }
    }
    "parse escaped chars of string value" in {
      forAll(genWhitespaces) { ws =>
        checkEscaped("""\b""", '\b', ws)
        checkEscaped("""\f""", '\f', ws)
        checkEscaped("""\n""", '\n', ws)
        checkEscaped("""\r""", '\r', ws)
        checkEscaped("""\t""", '\t', ws)
        checkEscaped("""\/""", '/', ws)
        checkEscaped("""\\""", '\\', ws)
      }
    }
    "parse hexadecimal escaped chars which are non-surrogate" in {
      forAll(genChar, genWhitespaces, minSuccessful(10000)) { (ch, ws) =>
        whenever(!Character.isSurrogate(ch)) {
          checkEscaped(toHexEscaped(ch), ch, ws)
        }
      }
    }
    "throw parsing exception for string with length > 1" in {
      forAll(genChar, minSuccessful(100)) { ch =>
        whenever(ch >= 32 && ch != '"' && ch != '\\' && !Character.isSurrogate(ch)) {
          checkError(s""""$ch$ch"""", """expected '"'""") // offset can differs for non-ASCII characters
        }
      }
    }
    "throw parsing exception for control chars that must be escaped" in {
      def checkError(bytes: Array[Byte], error: String): Unit = {
        assert(intercept[JsonReaderException](reader2(bytes).readChar()).getMessage.startsWith(error))
        assert(intercept[JsonReaderException](reader2(bytes).readKeyAsChar()).getMessage.startsWith(error))
      }

      forAll(genControlChar, minSuccessful(100)) { (ch: Char) =>
        checkError(Array('"', ch.toByte, '"'), "unescaped control character, offset: 0x00000001")
      }
    }
    "throw parsing exception for empty input and illegal or broken string" in {
      checkError("", "unexpected end of input, offset: 0x00000000")
      checkError(""""""", "unexpected end of input, offset: 0x00000001")
      checkError(""""\""", "unexpected end of input, offset: 0x00000002")
      checkError("""""""", "illegal character, offset: 0x00000001")
      checkError2(Array[Byte](0x22.toByte, 0xC0.toByte), "unexpected end of input, offset: 0x00000002")
      checkError2(Array[Byte](0x22.toByte, 0xE0.toByte, 0x80.toByte), "unexpected end of input, offset: 0x00000003")
    }
    "throw parsing exception for null, boolean values & numbers" in {
      checkError("null", """expected '"', offset: 0x00000000""")
      checkError("true", """expected '"', offset: 0x00000000""")
      checkError("false", """expected '"', offset: 0x00000000""")
      checkError("12345", """expected '"', offset: 0x00000000""")
    }
    "throw parsing exception in case of illegal escape sequence" in {
      def checkError(s: String, error1: String, error2: String): Unit = {
        assert(intercept[JsonReaderException](reader(s""""$s"""").readChar()).getMessage.startsWith(error1))
        assert(intercept[JsonReaderException](reader(s""""$s":""").readKeyAsChar()).getMessage.startsWith(error2))
      }

      checkError("\\x0008", "illegal escape sequence, offset: 0x00000002",
        "illegal escape sequence, offset: 0x00000002")
      checkError("\\uZ000", "expected hex digit, offset: 0x00000003", "expected hex digit, offset: 0x00000003")
      checkError("\\u0Z00", "expected hex digit, offset: 0x00000004", "expected hex digit, offset: 0x00000004")
      checkError("\\u00Z0", "expected hex digit, offset: 0x00000005", "expected hex digit, offset: 0x00000005")
      checkError("\\u000Z", "expected hex digit, offset: 0x00000006", "expected hex digit, offset: 0x00000006")
      checkError("\\u×000", "expected hex digit, offset: 0x00000003", "expected hex digit, offset: 0x00000003")
      checkError("\\u0×00", "expected hex digit, offset: 0x00000004", "expected hex digit, offset: 0x00000004")
      checkError("\\u00×0", "expected hex digit, offset: 0x00000005", "expected hex digit, offset: 0x00000005")
      checkError("\\u000×", "expected hex digit, offset: 0x00000006", "expected hex digit, offset: 0x00000006")
      checkError("\\u000", "expected hex digit, offset: 0x00000006", "expected hex digit, offset: 0x00000006")
      checkError("\\u00", "unexpected end of input, offset: 0x00000006", "expected hex digit, offset: 0x00000005")
      checkError("\\u0", "unexpected end of input, offset: 0x00000005", "unexpected end of input, offset: 0x00000006")
      checkError("\\", "unexpected end of input, offset: 0x00000003", """expected '"', offset: 0x00000003""")
      checkError("\\udd1e", "illegal surrogate character, offset: 0x00000006",
        "illegal surrogate character, offset: 0x00000006")
      checkError("\\ud834", "illegal surrogate character, offset: 0x00000006",
        "illegal surrogate character, offset: 0x00000006")
    }
    "throw parsing exception in case of illegal byte sequence" in {
      def checkError(bytes: Array[Byte], error: String): Unit = {
        assert(intercept[JsonReaderException](reader2('"'.toByte +: bytes :+ '"'.toByte).readChar())
          .getMessage.startsWith(error))
        assert(intercept[JsonReaderException](reader2('"'.toByte +: bytes :+ '"'.toByte :+ ':'.toByte).readKeyAsChar())
          .getMessage.startsWith(error))
      }

      checkError(Array[Byte](0x80.toByte), "malformed byte(s): 0x80, offset: 0x00000001")
      checkError(Array[Byte](0xC0.toByte, 0x80.toByte), "malformed byte(s): 0xc0, 0x80, offset: 0x00000002")
      checkError(Array[Byte](0xC8.toByte, 0x08.toByte), "malformed byte(s): 0xc8, 0x08, offset: 0x00000002")
      checkError(Array[Byte](0xC8.toByte, 0xFF.toByte), "malformed byte(s): 0xc8, 0xff, offset: 0x00000002")
      checkError(Array[Byte](0xE0.toByte, 0x80.toByte, 0x80.toByte),
        "malformed byte(s): 0xe0, 0x80, 0x80, offset: 0x00000003")
      checkError(Array[Byte](0xE0.toByte, 0xFF.toByte, 0x80.toByte),
        "malformed byte(s): 0xe0, 0xff, 0x80, offset: 0x00000003")
      checkError(Array[Byte](0xE8.toByte, 0x88.toByte, 0x08.toByte),
        "malformed byte(s): 0xe8, 0x88, 0x08, offset: 0x00000003")
      checkError(Array[Byte](0xF0.toByte, 0x80.toByte, 0x80.toByte, 0x80.toByte),
        "illegal surrogate character, offset: 0x00000004")
    }
  }
  "JsonReader.readByte, JsonReader.readKeyAsByte and JsonReader.readStringAsByte" should {
    def check(n: Byte, ws: String): Unit = {
      val s = n.toString
      reader(ws + s).readByte() shouldBe n
      reader(s"""$ws"$s":""").readKeyAsByte() shouldBe n
      reader(s"""$ws"$s"""").readStringAsByte() shouldBe n
    }

    def check2(s: String, ws: String): Unit = {
      val n = s.toByte
      reader(s"""$ws"$s":""").readKeyAsByte() shouldBe n
      reader(s"""$ws"$s"""").readStringAsByte() shouldBe n
    }

    def checkError(s: String, error1: String, error2: String): Unit = {
      assert(intercept[JsonReaderException](reader(s).readByte()).getMessage.startsWith(error1))
      assert(intercept[JsonReaderException](reader(s""""$s":""").readKeyAsByte()).getMessage.startsWith(error2))
      assert(intercept[JsonReaderException](reader(s""""$s"""").readStringAsByte()).getMessage.startsWith(error2))
    }

    "parse valid byte values" in {
      forAll(arbitrary[Byte], genWhitespaces, minSuccessful(10000))(check)
    }
    "parse keys and strigified values with leading zeros" in {
      forAll(arbitrary[Byte].map(x => f"$x%05d"), genWhitespaces, minSuccessful(1000))(check2)
    }
    "throw parsing exception on valid number values with '.', 'e', 'E' chars" in {
      checkError("123.0", "illegal number, offset: 0x00000003", "illegal number, offset: 0x00000004")
      checkError("123e10", "illegal number, offset: 0x00000003", "illegal number, offset: 0x00000004")
      checkError("123E10", "illegal number, offset: 0x00000003", "illegal number, offset: 0x00000004")
    }
    "throw parsing exception on illegal or empty input" in {
      checkError("", "unexpected end of input, offset: 0x00000000", "illegal number, offset: 0x00000001")
      checkError("-", "unexpected end of input, offset: 0x00000001", "illegal number, offset: 0x00000002")
      checkError("x", "illegal number, offset: 0x00000000", "illegal number, offset: 0x00000001")
    }
    "throw parsing exception on byte overflow" in {
      checkError("128", "value is too large for byte, offset: 0x00000002",
        "value is too large for byte, offset: 0x00000003")
      checkError("128.", "value is too large for byte, offset: 0x00000002",
        "value is too large for byte, offset: 0x00000003")
      checkError("128e", "value is too large for byte, offset: 0x00000002",
        "value is too large for byte, offset: 0x00000003")
      checkError("128E", "value is too large for byte, offset: 0x00000002",
        "value is too large for byte, offset: 0x00000003")
      checkError("-129", "value is too large for byte, offset: 0x00000003",
        "value is too large for byte, offset: 0x00000004")
      checkError("12345", "value is too large for byte, offset: 0x00000003",
        "value is too large for byte, offset: 0x00000004")
      checkError("-12345", "value is too large for byte, offset: 0x00000004",
        "value is too large for byte, offset: 0x00000005")
    }
    "throw parsing exception on leading zero" in {
      def checkError(s: String, error: String): Unit =
        assert(intercept[JsonReaderException](reader(s).readByte()).getMessage.startsWith(error))

      checkError("00", "illegal number with leading zero, offset: 0x00000000")
      checkError("-00", "illegal number with leading zero, offset: 0x00000001")
      checkError("0123", "illegal number with leading zero, offset: 0x00000000")
      checkError("-0123", "illegal number with leading zero, offset: 0x00000001")
      checkError("0128", "illegal number with leading zero, offset: 0x00000000")
      checkError("-0128", "illegal number with leading zero, offset: 0x00000001")
    }
  }
  "JsonReader.readShort, JsonReader.readKeyAsShort and JsonReader.readStringAsShort" should {
    def check(n: Short, ws: String): Unit = {
      val s = n.toString
      reader(ws + s).readShort() shouldBe n
      reader(s"""$ws"$s":""").readKeyAsShort() shouldBe n
      reader(s"""$ws"$s"""").readStringAsShort() shouldBe n
    }

    def check2(s: String, ws: String): Unit = {
      val n = s.toShort
      reader(s"""$ws"$s":""").readKeyAsShort() shouldBe n
      reader(s"""$ws"$s"""").readStringAsShort() shouldBe n
    }

    def checkError(s: String, error1: String, error2: String): Unit = {
      assert(intercept[JsonReaderException](reader(s).readShort()).getMessage.startsWith(error1))
      assert(intercept[JsonReaderException](reader(s""""$s":""").readKeyAsShort()).getMessage.startsWith(error2))
      assert(intercept[JsonReaderException](reader(s""""$s"""").readStringAsShort()).getMessage.startsWith(error2))
    }

    "parse valid short values" in {
      forAll(arbitrary[Short], genWhitespaces, minSuccessful(10000))(check)
    }
    "parse keys and strigified values with leading zeros" in {
      forAll(arbitrary[Short].map(x => f"$x%07d"), genWhitespaces, minSuccessful(1000))(check2)
    }
    "throw parsing exception on valid number values with '.', 'e', 'E' chars" in {
      checkError("12345.0", "illegal number, offset: 0x00000005", "illegal number, offset: 0x00000006")
      checkError("12345e10", "illegal number, offset: 0x00000005", "illegal number, offset: 0x00000006")
      checkError("12345E10", "illegal number, offset: 0x00000005", "illegal number, offset: 0x00000006")
    }
    "throw parsing exception on illegal or empty input" in {
      checkError("", "unexpected end of input, offset: 0x00000000", "illegal number, offset: 0x00000001")
      checkError("-", "unexpected end of input, offset: 0x00000001", "illegal number, offset: 0x00000002")
      checkError("x", "illegal number, offset: 0x00000000", "illegal number, offset: 0x00000001")
    }
    "throw parsing exception on short overflow" in {
      checkError("32768", "value is too large for short, offset: 0x00000004",
        "value is too large for short, offset: 0x00000005")
      checkError("32768.", "value is too large for short, offset: 0x00000004",
        "value is too large for short, offset: 0x00000005")
      checkError("32768e", "value is too large for short, offset: 0x00000004",
        "value is too large for short, offset: 0x00000005")
      checkError("32768E", "value is too large for short, offset: 0x00000004",
        "value is too large for short, offset: 0x00000005")
      checkError("-32769", "value is too large for short, offset: 0x00000005",
        "value is too large for short, offset: 0x00000006")
      checkError("12345678901", "value is too large for short, offset: 0x00000005",
        "value is too large for short, offset: 0x00000006")
      checkError("-12345678901", "value is too large for short, offset: 0x00000006",
        "value is too large for short, offset: 0x00000007")
    }
    "throw parsing exception on leading zero" in {
      def checkError(s: String, error: String): Unit =
        assert(intercept[JsonReaderException](reader(s).readShort()).getMessage.startsWith(error))

      checkError("00", "illegal number with leading zero, offset: 0x00000000")
      checkError("-00", "illegal number with leading zero, offset: 0x00000001")
      checkError("012345", "illegal number with leading zero, offset: 0x00000000")
      checkError("-012345", "illegal number with leading zero, offset: 0x00000001")
      checkError("032767", "illegal number with leading zero, offset: 0x00000000")
      checkError("-032768", "illegal number with leading zero, offset: 0x00000001")
    }
  }
  "JsonReader.readInt, JsonReader.readKeyAsInt and JsonReader.readStringAsInt" should {
    def check(n: Int, ws: String): Unit = {
      val s = n.toString
      reader(ws + s).readInt() shouldBe n
      reader(s"""$ws"$s":""").readKeyAsInt() shouldBe n
      reader(s"""$ws"$s"""").readStringAsInt() shouldBe n
    }

    def check2(s: String, ws: String): Unit = {
      val n = s.toInt
      reader(s"""$ws"$s":""").readKeyAsInt() shouldBe n
      reader(s"""$ws"$s"""").readStringAsInt() shouldBe n
    }

    def checkError(s: String, error1: String, error2: String): Unit = {
      assert(intercept[JsonReaderException](reader(s).readInt()).getMessage.startsWith(error1))
      assert(intercept[JsonReaderException](reader(s""""$s":""").readKeyAsInt()).getMessage.startsWith(error2))
      assert(intercept[JsonReaderException](reader(s""""$s"""").readStringAsInt()).getMessage.startsWith(error2))
    }

    "parse valid int values" in {
      forAll(arbitrary[Int], genWhitespaces, minSuccessful(10000))(check)
    }
    "parse keys and strigified values with leading zeros" in {
      forAll(arbitrary[Int].map(x => f"$x%011d"), genWhitespaces, minSuccessful(1000))(check2)
    }
    "throw parsing exception on valid number values with '.', 'e', 'E' chars" in {
      checkError("123456789.0", "illegal number, offset: 0x00000009", "illegal number, offset: 0x0000000a")
      checkError("123456789e10", "illegal number, offset: 0x00000009", "illegal number, offset: 0x0000000a")
      checkError("123456789E10", "illegal number, offset: 0x00000009", "illegal number, offset: 0x0000000a")
    }
    "throw parsing exception on illegal or empty input" in {
      checkError("", "unexpected end of input, offset: 0x00000000", "illegal number, offset: 0x00000001")
      checkError("-", "unexpected end of input, offset: 0x00000001", "illegal number, offset: 0x00000002")
      checkError("x", "illegal number, offset: 0x00000000", "illegal number, offset: 0x00000001")
    }
    "throw parsing exception on int overflow" in {
      checkError("2147483648", "value is too large for int, offset: 0x00000009",
        "value is too large for int, offset: 0x0000000a")
      checkError("2147483648.", "value is too large for int, offset: 0x00000009",
        "value is too large for int, offset: 0x0000000a")
      checkError("2147483648e", "value is too large for int, offset: 0x00000009",
        "value is too large for int, offset: 0x0000000a")
      checkError("2147483648E", "value is too large for int, offset: 0x00000009",
        "value is too large for int, offset: 0x0000000a")
      checkError("-2147483649", "value is too large for int, offset: 0x0000000a",
        "value is too large for int, offset: 0x0000000b")
      checkError("12345678901", "value is too large for int, offset: 0x0000000a",
        "value is too large for int, offset: 0x0000000b")
      checkError("-12345678901", "value is too large for int, offset: 0x0000000b",
        "value is too large for int, offset: 0x0000000c")
      checkError("12345678901234567890", "value is too large for int, offset: 0x0000000a",
        "value is too large for int, offset: 0x0000000b")
      checkError("-12345678901234567890", "value is too large for int, offset: 0x0000000b",
        "value is too large for int, offset: 0x0000000c")
    }
    "throw parsing exception on leading zero" in {
      def checkError(s: String, error: String): Unit =
        assert(intercept[JsonReaderException](reader(s).readInt()).getMessage.startsWith(error))

      checkError("00", "illegal number with leading zero, offset: 0x00000000")
      checkError("-00", "illegal number with leading zero, offset: 0x00000001")
      checkError("0123456789", "illegal number with leading zero, offset: 0x00000000")
      checkError("-0123456789", "illegal number with leading zero, offset: 0x00000001")
      checkError("02147483647", "illegal number with leading zero, offset: 0x00000000")
      checkError("-02147483648", "illegal number with leading zero, offset: 0x00000001")
    }
  }
  "JsonReader.readLong, JsonReader.readKeyAsLong and JsonReader.readStringAsLong" should {
    def check(n: Long, ws: String): Unit = {
      val s = n.toString
      reader(ws + s).readLong() shouldBe n
      reader(s"""$ws"$s":""").readKeyAsLong() shouldBe n
      reader(s"""$ws"$s"""").readStringAsLong() shouldBe n
    }

    def check2(s: String, ws: String): Unit = {
      val n = s.toLong
      reader(s"""$ws"$s":""").readKeyAsLong() shouldBe n
      reader(s"""$ws"$s"""").readStringAsLong() shouldBe n
    }

    def checkError(s: String, error1: String, error2: String): Unit = {
      assert(intercept[JsonReaderException](reader(s).readLong()).getMessage.startsWith(error1))
      assert(intercept[JsonReaderException](reader(s""""$s":""").readKeyAsLong()).getMessage.startsWith(error2))
      assert(intercept[JsonReaderException](reader(s""""$s"""").readStringAsLong()).getMessage.startsWith(error2))
    }

    "parse valid long values" in {
      forAll(genWhitespaces) { ws =>
        check(214748363L, ws) // Boundaries of digit chunks
        check(214748364L, ws)
        check(-2147483639L, ws)
        check(2147483640L, ws)
        check(-214748364999999999L, ws)
        check(2147483639999999999L, ws)
        check(-999999999999999999L, ws)
        check(1000000000000000000L, ws)
      }
      forAll(arbitrary[Long], genWhitespaces, minSuccessful(10000))(check)
    }
    "parse keys and strigified values with leading zeros" in {
      forAll(arbitrary[Long].map(x => f"$x%021d"), genWhitespaces, minSuccessful(1000))(check2)
    }
    "throw parsing exception on valid number values with '.', 'e', 'E' chars" in {
      checkError("1234567890123456789.0", "illegal number, offset: 0x00000013", "illegal number, offset: 0x00000014")
      checkError("1234567890123456789e10", "illegal number, offset: 0x00000013", "illegal number, offset: 0x00000014")
      checkError("1234567890123456789E10", "illegal number, offset: 0x00000013", "illegal number, offset: 0x00000014")
    }
    "throw parsing exception on illegal or empty input" in {
      checkError("", "unexpected end of input, offset: 0x00000000", "illegal number, offset: 0x00000001")
      checkError("-", "unexpected end of input, offset: 0x00000001", "illegal number, offset: 0x00000002")
      checkError("x", "illegal number, offset: 0x00000000", "illegal number, offset: 0x00000001")
    }
    "throw parsing exception on long overflow" in {
      checkError("0000009223372036854775809", "illegal number with leading zero, offset: 0x00000000",
        "value is too large for long")
      checkError("9223372036854775808", "value is too large for long, offset: 0x00000012",
        "value is too large for long, offset: 0x00000013")
      checkError("9223372036854775808.", "value is too large for long, offset: 0x00000012",
        "value is too large for long, offset: 0x00000013")
      checkError("9223372036854775808e", "value is too large for long, offset: 0x00000012",
        "value is too large for long, offset: 0x00000013")
      checkError("9223372036854775808E", "value is too large for long, offset: 0x00000012",
        "value is too large for long, offset: 0x00000013")
      checkError("-9223372036854775809", "value is too large for long, offset: 0x00000013",
        "value is too large for long, offset: 0x00000014")
      checkError("12345678901234567890", "value is too large for long, offset: 0x00000013",
        "value is too large for long, offset: 0x00000014")
      checkError("-12345678901234567890", "value is too large for long, offset: 0x00000014",
        "value is too large for long, offset: 0x00000015")
      checkError("123456789012345678901234567890", "value is too large for long, offset: 0x00000013",
        "value is too large for long, offset: 0x00000014")
      checkError("-123456789012345678901234567890", "value is too large for long, offset: 0x00000014",
        "value is too large for long, offset: 0x00000015")
    }
    "throw parsing exception on leading zero" in {
      def checkError(s: String, error: String): Unit =
        assert(intercept[JsonReaderException](reader(s).readLong()).getMessage.startsWith(error))

      checkError("00", "illegal number with leading zero, offset: 0x00000000")
      checkError("-00", "illegal number with leading zero, offset: 0x00000001")
      checkError("01234567890123456789", "illegal number with leading zero, offset: 0x00000000")
      checkError("-01234567890123456789", "illegal number with leading zero, offset: 0x00000001")
      checkError("09223372036854775807", "illegal number with leading zero, offset: 0x00000000")
      checkError("-09223372036854775808", "illegal number with leading zero, offset: 0x00000001")
    }
  }
  "JsonReader.readFloat, JsonReader.readKeyAsFloat and JsonReader.readStringAsFloat" should {
    def check(s: String, n: Float, ws: String): Unit = {
      reader(ws + s).readFloat() shouldBe n
      reader(s"""$ws"$s":""").readKeyAsFloat() shouldBe n
      reader(s"""$ws"$s"""").readStringAsFloat() shouldBe n
    }

    def check2(s: String, ws: String): Unit = {
      val n = s.toFloat
      reader(s"""$ws"$s":""").readKeyAsFloat() shouldBe n
      reader(s"""$ws"$s"""").readStringAsFloat() shouldBe n
    }

    def check3(s: String, n: Float, ws: String): Unit = {
      assert(reader(ws + s).readFloat().equals(n)) // compare boxed values here to avoid false positives when 0.0f == -0.0f returns true
      assert(reader(s"""$ws"$s":""").readKeyAsFloat().equals(n))
      assert(reader(s"""$ws"$s"""").readStringAsFloat().equals(n))
    }

    def checkFloat(s: String, ws: String): Unit = check(s, java.lang.Float.parseFloat(s), ws)

    def checkError(s: String, error1: String, error2: String): Unit = {
      assert(intercept[JsonReaderException](reader(s).readFloat()).getMessage.startsWith(error1))
      assert(intercept[JsonReaderException](reader(s""""$s":""").readKeyAsFloat()).getMessage.startsWith(error2))
      assert(intercept[JsonReaderException](reader(s""""$s"""").readStringAsFloat()).getMessage.startsWith(error2))
    }
    "parse valid float values" in {
      forAll(genWhitespaces) { ws =>
        checkFloat("16777217.0", ws) // Round-down, halfway
        checkFloat("33554434.0", ws)
        checkFloat("17179870208.0", ws)
        checkFloat("16777219.0", ws) // Round-up, halfway
        checkFloat("33554438.0", ws)
        checkFloat("17179872256.0", ws)
        checkFloat("33554435.0", ws) // Round-up, above halfway
        checkFloat("17179870209.0", ws)
        checkFloat("37930954282500097", ws) // Fast path with `toFloat`
        checkFloat("48696272630054913", ws)
        checkFloat("1.00000017881393432617187499", ws) // Check exactly halfway, round-up at halfway
        checkFloat("1.000000178813934326171875", ws)
        checkFloat("1.00000017881393432617187501", ws)
        checkFloat("36028797018963967.0", ws) // 2^n - 1 integer regression
        checkFloat("1.17549435E-38", ws)
        checkFloat("1.17549434E-38", ws)
        checkFloat("1.17549433E-38", ws)
        checkFloat("1.17549432E-38", ws)
        checkFloat("1.17549431E-38", ws)
        checkFloat("1.17549430E-38", ws)
        checkFloat("1.17549429E-38", ws)
        checkFloat("1.17549428E-38", ws)
        checkFloat("3162410519e-22", ws) // Double rounding to the midpoint
        checkFloat("2712892001e-14", ws)
        checkFloat("2167005367e10", ws)
        checkFloat("2182707467e-13", ws) // Double rounding after multiplication by an inexact negative power of 10
        checkFloat("800508985e-22", ws)
        checkFloat("585052973e13", ws)
        checkFloat("1591091017e10", ws)
        checkFloat("83886085e-1", ws) // Exact midpoint
        checkFloat("9007199254740992e-22", ws)
        checkFloat("9007199254740993e-22", ws)
        checkFloat("1e38", ws)
        checkFloat("12345678901234e24", ws)
        checkFloat("7.0064923216240853547E-46", ws) // Just above the half of Float.MinValue with a truncated mantissa
        checkFloat("7.006492321624085354618648E-46", ws)
        checkFloat("680564733208670559090013829652547894782", ws) // Carry to 2^129 after rounding with an overflown exponent
        checkFloat("0.12345678", ws) // Boundaries of digit chunks
        checkFloat("0.123456789", ws)
        checkFloat("0.1234567891", ws)
        checkFloat("0.00000000000123456789012345678", ws)
        checkFloat("0.1234567890123456789", ws)
        checkFloat("12345678.9", ws)
        checkFloat("123456789.1", ws)
        checkFloat("1234567891.5", ws)
        checkFloat("123456789.12345678901234567", ws)
        checkFloat("9.22337203685477580", ws)
        checkFloat("9.223372036854775807", ws)
        checkFloat("9.2233720368547758079", ws)
      }
      chunkBoundaryNumbers.foreach(s => checkFloat(s, ""))
      forAll(arbitrary[Float], genWhitespaces, minSuccessful(10000))((n, ws) => check(n.toString, n, ws))
      forAll(arbitrary[Double], genWhitespaces, minSuccessful(10000))((n, ws) => check(n.toString, n.toFloat, ws))
      forAll(arbitrary[Int], genWhitespaces, minSuccessful(10000)) { (n, ws) =>
        val x = java.lang.Float.intBitsToFloat(n)
        whenever(java.lang.Float.isFinite(x)) {
          check(x.toString, x, ws)
        }
      }
      forAll(Gen.choose(0L, 1L << 53), Gen.choose(-22, 22), genWhitespaces, minSuccessful(10000)) { (m, e, ws) =>
        checkFloat(s"${m}e$e", ws)
      }
      forAll(genBigInt, genWhitespaces, minSuccessful(10000))((n, ws) => checkFloat(n.toString, ws))
      forAll(genBigDecimal, genWhitespaces, minSuccessful(10000))((n, ws) => checkFloat(n.toString, ws))
    }
    "parse float values at halfway points and in their closest vicinity" in {
      def checkHalfway(bits: Int): Unit = {
        val x = java.lang.Float.intBitsToFloat(bits)
        val next = java.lang.Float.intBitsToFloat(bits + 1)
        val e = bits >> 23
        val m =
          if (e == 0) bits
          else bits & 0x7FFFFF | 0x800000
        foreachHalfwayNumber((m << 1) + 1, Math.max(e, 1) - 151) { (s, cmp) =>
          check(s, if (cmp < 0 || cmp == 0 && (bits & 1) == 0) x else next, "")
        }
      }

      Seq(0, 1, 0x7FFFFF, 0x800000, 0x7F7FFFFE, 0x7F7FFFFF).foreach(checkHalfway)
      check("1.00000005960464477539062499", 1.0f, "") // Rounded to the halfway point when parsed to double
      check("1.00000005960464477539062501", 1.0000001f, "")
      check("340282356779733661637539395458142568447.9", Float.MaxValue, "")
      check("340282356779733661637539395458142568448.1", Float.PositiveInfinity, "")
      foreachHalfwayNumber((1L << 24) + 1, 104)((s, _) => check(s, Float.PositiveInfinity, "")) // Above 2^128
      forAll(arbitrary[Int], minSuccessful(1000))(n => checkHalfway((n & 0x7FFFFFFF) % 0x7F800000))
    }
    "parse infinities on float overflow" in {
      forAll(genWhitespaces) { ws =>
        check("12345e6789", Float.PositiveInfinity, ws)
        check("-12345e6789", Float.NegativeInfinity, ws)
        check("123456789012345678901234567890e9223372036854775799", Float.PositiveInfinity, ws)
        check("-123456789012345678901234567890e9223372036854775799", Float.NegativeInfinity, ws)
        check("12345678901234567890e12345678901234567890", Float.PositiveInfinity, ws)
        check("-12345678901234567890e12345678901234567890", Float.NegativeInfinity, ws)
        check("10000000000000000000000000000e2147483639", Float.PositiveInfinity, ws)
      }
      reader("12345678901234567890e12345678901234567890$").readFloat() shouldBe Float.PositiveInfinity
      reader("-12345678901234567890e12345678901234567890$").readFloat() shouldBe Float.NegativeInfinity
      hugeNumberReader("0.", "1e1000000000").readFloat() shouldBe Float.PositiveInfinity
    }
    "parse zeroes on float underflow" in {
      forAll(genWhitespaces) { ws =>
        check("12345e-6789", 0.0f, ws)
        check("-12345e-6789", -0.0f, ws)
        check("0.12345678901234567890e-9223372036854775799", 0.0f, ws)
        check("-0.12345678901234567890e-9223372036854775799", -0.0f, ws)
        check("12345678901234567890e-12345678901234567890", 0.0f, ws)
        check("-12345678901234567890e-12345678901234567890", -0.0f, ws)
        check("1.2345678901e-2147483639", 0.0f, ws)
      }
      hugeNumberReader("1", "e-1000000000").readFloat() shouldBe 0.0f
    }
    "parse keys and strigified values with leading zeros in mantissas and exponents" in {
      forAll(arbitrary[Float], choose(1, 7), genWhitespaces, minSuccessful(1000)) { (x, z, ws) =>
        check2({
          val s = x.toString
          if (x < 0) s.replace("-", "-" + zeros(z))
          else zeros(z) + {
            if (s.contains('-')) s.replace("-", "-" + zeros(z))
            else s.replace("E", "E" + zeros(z))
          }
        }, ws)
      }
    }
    "parse positive and negative zeroes" in {
      forAll(genWhitespaces) { ws =>
        check3("0.0", 0.0f, ws)
        check3("-0.0", -0.0f, ws)
      }
    }
    "parse denormalized numbers with long mantissa and compensating exponent" in {
      forAll(genWhitespaces) { ws =>
        check("1" + millionZeros + "e-1000000", 1.0f, ws)
        check("0." + millionZeros + "1e1000000", 0.1f, ws)
      }
    }
    "throw parsing exception on illegal or empty input" in {
      checkError("", "unexpected end of input, offset: 0x00000000", "illegal number, offset: 0x00000001")
      checkError(" ", "unexpected end of input, offset: 0x00000001", "illegal number, offset: 0x00000001")
      checkError("-", "unexpected end of input, offset: 0x00000001", "illegal number, offset: 0x00000002")
      checkError("$", "illegal number, offset: 0x00000000", "illegal number, offset: 0x00000001")
      checkError(".1", "illegal number, offset: 0x00000000", "illegal number, offset: 0x00000001")
      checkError(" $", "illegal number, offset: 0x00000001", "illegal number, offset: 0x00000001")
      checkError("-$", "illegal number, offset: 0x00000001", "illegal number, offset: 0x00000002")
      checkError("0e$", "illegal number, offset: 0x00000002", "illegal number, offset: 0x00000003")
      checkError("0e-$", "illegal number, offset: 0x00000003", "illegal number, offset: 0x00000004")
      checkError("0e", "unexpected end of input, offset: 0x00000002", "illegal number, offset: 0x00000003")
      checkError("0e-", "unexpected end of input, offset: 0x00000003", "illegal number, offset: 0x00000004")
      checkError("1.0E+", "unexpected end of input, offset: 0x00000005", "illegal number, offset: 0x00000006")
      checkError("0.E", "illegal number, offset: 0x00000002", "illegal number, offset: 0x00000003")
      checkError("0.+", "illegal number, offset: 0x00000002", "illegal number, offset: 0x00000003")
      checkError("0.-", "illegal number, offset: 0x00000002", "illegal number, offset: 0x00000003")
      checkError("NaN", "illegal number, offset: 0x00000000", "illegal number, offset: 0x00000001")
      checkError("Inf", "illegal number, offset: 0x00000000", "illegal number, offset: 0x00000001")
      checkError("Infinity", "illegal number, offset: 0x00000000", "illegal number, offset: 0x00000001")
    }
    "throw parsing exception on leading zero" in {
      def checkError(s: String, error: String): Unit =
        assert(intercept[JsonReaderException](reader(s).readFloat()).getMessage.startsWith(error))

      checkError("00", "illegal number with leading zero, offset: 0x00000000")
      checkError("-00", "illegal number with leading zero, offset: 0x00000001")
      checkError("012345.6789", "illegal number with leading zero, offset: 0x00000000")
      checkError("-012345.6789", "illegal number with leading zero, offset: 0x00000001")
    }
    "throw parsing exception on too long input" in {
      checkTooLongNumberError(0)(_.readFloat())
      checkTooLongNumberError(1)(_.readKeyAsFloat())
      checkTooLongNumberError(1)(_.readStringAsFloat())
    }
  }
  "JsonReader.readDecimal64, JsonReader.readKeyAsDecimal64 and JsonReader.readStringAsDecimal64" should {
    def check(s: String, bits: Long): Unit = {
      reader(s).readDecimal64() shouldBe bits
      reader(s""""$s":""").readKeyAsDecimal64() shouldBe bits
      reader(s""""$s"""").readStringAsDecimal64() shouldBe bits
    }

    // an independent encoding that is based on `java.math.BigDecimal`
    def toBits(s: String): Long = {
      var x = new java.math.BigDecimal(s).abs
      val n = Math.max(x.precision - 16, x.scale - 398)
      if (n > 0) x = x.setScale(x.scale - n, java.math.RoundingMode.HALF_EVEN)
      if (x.precision > 16) x = x.setScale(x.scale - 1)
      if (x.signum == 0) x = x.setScale(Math.max(-369, Math.min(398, x.scale)))
      else if (x.scale < -369 && x.precision - x.scale <= 385) x = x.setScale(-369)
      val m = BigInt(x.unscaledValue)
      val e = BigInt(398 - x.scale)
      val sign = if (s.charAt(0) == '-') BigInt(1) << 63 else BigInt(0)
      (sign + (
        if (x.scale < -369) BigInt(30) << 58
        else if (m.bitLength <= 53) (e << 53) + m
        else (BigInt(3) << 61) + (e << 51) + m - (BigInt(1) << 53))).toLong
    }

    def checkError(s: String, error1: String, error2: String): Unit = {
      assert(intercept[JsonReaderException](reader(s).readDecimal64()).getMessage.startsWith(error1))
      assert(intercept[JsonReaderException](reader(s""""$s":""").readKeyAsDecimal64()).getMessage.startsWith(error2))
      assert(intercept[JsonReaderException](reader(s""""$s"""").readStringAsDecimal64()).getMessage.startsWith(error2))
    }

    "parse valid values" in {
      check("0", 0x31C0000000000000L)
      check("-0.0", 0xB1A0000000000000L)
      check("1", 0x31C0000000000001L)
      check("0.1", 0x31A0000000000001L)
      check("1.10", 0x318000000000006EL)
      check("9007199254740991", 0x31DFFFFFFFFFFFFFL)
      check("9007199254740992", 0x6C70000000000000L)
      check("9.999999999999999e384", 0x77FB86F26FC0FFFFL)
      check("1e384", 0x5FE38D7EA4C68000L)
      check("1e-398", 1L)
      check("0e999999999", 0x5FE0000000000000L)
      check("0e-999999999", 0L)
      Seq("1e370", "12345678901234565", "12345678901234575", "123456789012345650", "1234567890123456500000000000000001", "99999999999999995",
        "9223372036854775807", "9223372036854775808", "9.2233720368547758070001", "15e-399", "25e-399", "5e-399", "51e-400", "9999999999999999e-414",
        "9999999999999999999e-417", "9999999999999999e-415", "5000000000000000000e-417", "5000000000000000000000001e-423", "1e-399", "1234567890123456789e-400",
        "9999999999999999.5e369", "9999999999999999.4e369", "1e385", "0." + "0" * 500 + "1e500", "1" + "0" * 400 + "e-400").foreach { s =>
        check(s, toBits(s))
        check("-" + s, toBits("-" + s))
      }
      chunkBoundaryNumbers.foreach { s =>
        if (!new java.math.BigDecimal(s).toString.isEmpty) check(s, toBits(s))
      }
      implicit val noShrink: Shrink[String] = Shrink.shrinkAny // to report failed numbers as is
      forAll(genDecimal64RoundingBoundary, minSuccessful(10000))(s => check(s, toBits(s)))
      forAll(genDecimal64OverflowBoundary, minSuccessful(10000))(s => check(s, toBits(s)))
      forAll(arbitrary[Long], Gen.choose(0, 1000), Gen.choose(-420, 400), minSuccessful(10000)) { (m, frac, e) =>
        check(s"$m.${frac}e$e", toBits(s"$m.${frac}e$e"))
        check(s"${m >> 10}e$e", toBits(s"${m >> 10}e$e"))
      }
    }
    "parse values that are not representable as finite numbers" in {
      check("1e999999999999", 0x7800000000000000L)
      check("-1e999999999999", 0xF800000000000000L)
      check("1e-999999999999", 0L)
      hugeNumberReader("0.", "1e1000000000").readDecimal64() shouldBe 0x7800000000000000L
      hugeNumberReader("1", "e-1000000000").readDecimal64() shouldBe 0L
    }
    "throw parsing exception on illegal or empty input" in {
      checkError("", "unexpected end of input, offset: 0x00000000", "illegal number, offset: 0x00000001")
      checkError("-", "unexpected end of input, offset: 0x00000001", "illegal number, offset: 0x00000002")
      checkError("$", "illegal number, offset: 0x00000000", "illegal number, offset: 0x00000001")
      checkError("NaN", "illegal number, offset: 0x00000000", "illegal number, offset: 0x00000001")
      checkError("1. ", "illegal number, offset: 0x00000002", "illegal number, offset: 0x00000003")
      checkError("1e", "unexpected end of input, offset: 0x00000002", "illegal number, offset: 0x00000003")
      checkError("1e+", "unexpected end of input, offset: 0x00000003", "illegal number, offset: 0x00000004")
      checkError("1e+ ", "illegal number, offset: 0x00000003", "illegal number, offset: 0x00000004")
      assert(intercept[JsonReaderException](reader("01").readDecimal64()).getMessage.startsWith("illegal number with leading zero, offset: 0x00000000"))
    }
  }
  "JsonReader.readDouble, JsonReader.readKeyAsDouble and JsonReader.readStringAsDouble" should {
    def check(s: String, n: Double, ws: String): Unit = {
      reader(ws + s).readDouble() shouldBe n
      reader(s"""$ws"$s":""").readKeyAsDouble() shouldBe n
      reader(s"""$ws"$s"""").readStringAsDouble() shouldBe n
    }

    def check2(s: String, ws: String): Unit = {
      val n = s.toDouble
      reader(s"""$ws"$s":""").readKeyAsDouble() shouldBe n
      reader(s"""$ws"$s"""").readStringAsDouble() shouldBe n
    }

    def check3(s: String, n: Double, ws: String): Unit = {
      assert(reader(ws + s).readDouble().equals(n)) // compare boxed values here to avoid false positives when 0.0 == -0.0 returns true
      assert(reader(s"""$ws"$s":""").readKeyAsDouble().equals(n))
      assert(reader(s"""$ws"$s"""").readStringAsDouble().equals(n))
    }

    def checkDouble(s: String, ws: String): Unit = check(s, java.lang.Double.parseDouble(s), ws)

    def checkError(s: String, error1: String, error2: String): Unit = {
      assert(intercept[JsonReaderException](reader(s).readDouble()).getMessage.startsWith(error1))
      assert(intercept[JsonReaderException](reader(s""""$s":""").readKeyAsDouble()).getMessage.startsWith(error2))
      assert(intercept[JsonReaderException](reader(s""""$s"""").readStringAsDouble()).getMessage.startsWith(error2))
    }

    "parse valid double values" in {
      forAll(genWhitespaces) { ws =>
        checkDouble("9007199254740993.0", ws) // Round-down, halfway
        checkDouble("18014398509481986.0", ws)
        checkDouble("9223372036854776832.0", ws)
        checkDouble("11417981541647680316116887983825362587765178368.0", ws)
        checkDouble("9007199254740995.0", ws) // Round-up, halfway
        checkDouble("18014398509481990.0", ws)
        checkDouble("9223372036854778880.0", ws)
        checkDouble("11417981541647682851418088440284165581171589120.0", ws)
        checkDouble("9223372036854776833.0", ws) // Round-up, above halfway
        checkDouble("11417981541647680316116887983825362587765178369.0", ws)
        checkDouble("36028797018963967.0", ws) // 2^n - 1 integer regression
        checkDouble("11224326888185522059941158352151320185835795563643008", ws) // Regression after reducing an error range
        checkDouble("2.2250738585072014E-308", ws)
        checkDouble("2.2250738585072013E-308", ws)
        checkDouble("2.2250738585072012E-308", ws)
        checkDouble("2.2250738585072011E-308", ws)
        checkDouble("4503599627370497e-22", ws) // Fast path boundaries
        checkDouble("9007199254740991e-22", ws)
        checkDouble("9007199254740992e-22", ws)
        checkDouble("9007199254740992e22", ws)
        checkDouble("9007199254740993e-22", ws)
        checkDouble("9007199254740993e22", ws)
        checkDouble("2.4703282292062327209E-324", ws) // Just above the half of Double.MinValue with a truncated mantissa
        checkDouble("2.470328229206232720882844E-324", ws)
        checkDouble("7.190772539449262566324201788235034e308", ws) // Carry to 2^1026 after rounding with an overflown exponent
        check("89344639806309259349145968692507459373236224.09003534035409", 8.934463980630927E43, ws) // Abort `strtod` of macOS
        check("91917871641773021032583960801519434712743936.82244564638708", 9.191787164177303E43, ws)
        check("90860250836211194589528357733147886967848960.00000000000009", 9.08602508362112E43, ws)
        check("95186771663768961659693930135365858197766144.00000000000001", 9.518677166376897E43, ws)
        checkDouble("0.12345678", ws) // Boundaries of digit chunks
        checkDouble("0.123456789", ws)
        checkDouble("0.1234567891", ws)
        checkDouble("0.00000000000123456789012345678", ws)
        checkDouble("0.1234567890123456789", ws)
        checkDouble("12345678.9", ws)
        checkDouble("123456789.12345678901234567", ws)
        checkDouble("1234567891.2345678901234567", ws)
        checkDouble("9.22337203685477580", ws)
        checkDouble("9.223372036854775807", ws)
        checkDouble("9.2233720368547758079", ws)
      }
      forAll(arbitrary[Double], genWhitespaces, minSuccessful(10000))((n, ws) => check(n.toString, n, ws))
      forAll(arbitrary[Float], genWhitespaces, minSuccessful(10000))((n, ws) => checkDouble(n.toString, ws))
      forAll(arbitrary[Long], genWhitespaces, minSuccessful(10000)) { (n, ws) =>
        val x = java.lang.Double.longBitsToDouble(n)
        whenever(java.lang.Double.isFinite(x)) {
          check(x.toString, x, ws)
        }
      }
      forAll(arbitrary[Long], genWhitespaces, minSuccessful(10000))((n, ws) => check(n.toString, n.toDouble, ws))
      forAll(Gen.choose(0L, 1L << 53), Gen.choose(-22, 37), genWhitespaces, minSuccessful(10000)) { (m, e, ws) =>
        checkDouble(s"${m}e$e", ws)
      }
      forAll(genBigInt, genWhitespaces, minSuccessful(10000))((n, ws) => checkDouble(n.toString, ws))
      forAll(genBigDecimal, genWhitespaces, minSuccessful(10000))((n, ws) => checkDouble(n.toString, ws))
    }
    "parse double values at halfway points and in their closest vicinity" in {
      def checkHalfway(bits: Long): Unit = {
        val x = java.lang.Double.longBitsToDouble(bits)
        val next = java.lang.Double.longBitsToDouble(bits + 1)
        val e = (bits >> 52).toInt
        val m =
          if (e == 0) bits
          else bits & 0xFFFFFFFFFFFFFL | 0x10000000000000L
        foreachHalfwayNumber((m << 1) + 1, Math.max(e, 1) - 1076) { (s, cmp) =>
          check(s, if (cmp < 0 || cmp == 0 && (bits & 1) == 0) x else next, "")
        }
      }

      Seq(0L, 1L, 0xFFFFFFFFFFFFFL, 0x10000000000000L, 0x7FEFFFFFFFFFFFFEL, 0x7FEFFFFFFFFFFFFFL).foreach(checkHalfway)
      foreachHalfwayNumber((1L << 53) + 1, 971)((s, _) => check(s, Double.PositiveInfinity, "")) // Above 2^1024
      Seq("1e126", "10e125", "0.1e127", "0.01e128").foreach(s => check(s, 1e126, "")) // Short numbers near the halfway point
      check("0.99999999999999999999999e-163", 1e-163, "") // The halfway point is slightly greater than 1e-163
      forAll(arbitrary[Long], minSuccessful(1000))(n => checkHalfway((n & 0x7FFFFFFFFFFFFFFFL) % 0x7FF0000000000000L))
    }
    "parse infinities on double overflow" in {
      forAll(genWhitespaces) { ws =>
        check("12345e6789", Double.PositiveInfinity, ws)
        check("-12345e6789", Double.NegativeInfinity, ws)
        check("123456789012345678901234567890e9223372036854775799", Double.PositiveInfinity, ws)
        check("-123456789012345678901234567890e9223372036854775799", Double.NegativeInfinity, ws)
        check("12345678901234567890e12345678901234567890", Double.PositiveInfinity, ws)
        check("-12345678901234567890e12345678901234567890", Double.NegativeInfinity, ws)
        check("10000000000000000000000000000e2147483639", Double.PositiveInfinity, ws)
      }
      reader("12345678901234567890e12345678901234567890$").readDouble() shouldBe Double.PositiveInfinity
      reader("-12345678901234567890e12345678901234567890$").readDouble() shouldBe Double.NegativeInfinity
      hugeNumberReader("0.", "1e1000000000").readDouble() shouldBe Double.PositiveInfinity
    }
    "parse zeroes on double underflow" in {
      forAll(genWhitespaces) { ws =>
        check("12345e-6789", 0.0, ws)
        check("-12345e-6789", -0.0, ws)
        check("0.12345678901234567890e-9223372036854775799", 0.0, ws)
        check("-0.12345678901234567890e-9223372036854775799", -0.0, ws)
        check("12345678901234567890e-12345678901234567890", 0.0, ws)
        check("-1234567890123456789e-12345678901234567890", -0.0, ws)
        check("1.2345678901e-2147483639", 0.0, ws)
      }
      hugeNumberReader("1", "e-1000000000").readDouble() shouldBe 0.0
    }
    "parse keys and strigified values with leading zeros in mantissas and exponents" in {
      forAll(arbitrary[Double], choose(1, 7), genWhitespaces, minSuccessful(1000)) { (x, z, ws) =>
        check2({
          val s = x.toString
          if (x < 0) s.replace("-", "-" + zeros(z))
          else zeros(z) + {
            if (s.contains('-')) s.replace("-", "-" + zeros(z))
            else s.replace("E", "E" + zeros(z))
          }
        }, ws)
      }
    }
    "parse positive and negative zeroes" in {
      forAll(genWhitespaces) { ws =>
        check3("0.0", 0.0, ws)
        check3("-0.0", -0.0, ws)
      }
    }
    "parse denormalized numbers with long mantissa and compensating exponent" in {
      forAll(genWhitespaces) { ws =>
        check("1" + millionZeros + "e-1000000", 1.0, ws)
        check("0." + millionZeros + "1e1000000", 0.1, ws)
      }
    }
    "throw parsing exception on illegal or empty input" in {
      checkError("", "unexpected end of input, offset: 0x00000000", "illegal number, offset: 0x00000001")
      checkError(" ", "unexpected end of input, offset: 0x00000001", "illegal number, offset: 0x00000001")
      checkError("-", "unexpected end of input, offset: 0x00000001", "illegal number, offset: 0x00000002")
      checkError("$", "illegal number, offset: 0x00000000", "illegal number, offset: 0x00000001")
      checkError(".1", "illegal number, offset: 0x00000000", "illegal number, offset: 0x00000001")
      checkError(" $", "illegal number, offset: 0x00000001", "illegal number, offset: 0x00000001")
      checkError("-$", "illegal number, offset: 0x00000001", "illegal number, offset: 0x00000002")
      checkError("0e$", "illegal number, offset: 0x00000002", "illegal number, offset: 0x00000003")
      checkError("0e-$", "illegal number, offset: 0x00000003", "illegal number, offset: 0x00000004")
      checkError("0e", "unexpected end of input, offset: 0x00000002", "illegal number, offset: 0x00000003")
      checkError("0e-", "unexpected end of input, offset: 0x00000003", "illegal number, offset: 0x00000004")
      checkError("1.0E+", "unexpected end of input, offset: 0x00000005", "illegal number, offset: 0x00000006")
      checkError("0.E", "illegal number, offset: 0x00000002", "illegal number, offset: 0x00000003")
      checkError("0.-", "illegal number, offset: 0x00000002", "illegal number, offset: 0x00000003")
      checkError("0.+", "illegal number, offset: 0x00000002", "illegal number, offset: 0x00000003")
      checkError("NaN", "illegal number, offset: 0x00000000", "illegal number, offset: 0x00000001")
      checkError("Inf", "illegal number, offset: 0x00000000", "illegal number, offset: 0x00000001")
      checkError("Infinity", "illegal number, offset: 0x00000000", "illegal number, offset: 0x00000001")
    }
    "throw parsing exception on leading zero" in {
      def checkError(s: String, error: String): Unit =
        assert(intercept[JsonReaderException](reader(s).readDouble()).getMessage.startsWith(error))

      checkError("00", "illegal number with leading zero, offset: 0x00000000")
      checkError("-00", "illegal number with leading zero, offset: 0x00000001")
      checkError("012345.6789", "illegal number with leading zero, offset: 0x00000000")
      checkError("-012345.6789", "illegal number with leading zero, offset: 0x00000001")
    }
    "throw parsing exception on too long input" in {
      checkTooLongNumberError(0)(_.readDouble())
      checkTooLongNumberError(1)(_.readKeyAsDouble())
      checkTooLongNumberError(1)(_.readStringAsDouble())
    }
  }
  "JsonReader.readBigInt and JsonReader.readStringAsBigInt" should {
    "don't parse null value" in {
      assert(intercept[JsonReaderException](reader("null").readBigInt(null))
        .getMessage.startsWith("illegal number, offset: 0x00000000"))
      assert(intercept[JsonReaderException](reader("null").readStringAsBigInt(null))
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
    }
    "return supplied default value instead of null value" in {
      reader("null").readBigInt(BigInt("12345")) shouldBe BigInt("12345")
      reader("null").readStringAsBigInt(BigInt("12345")) shouldBe BigInt("12345")
    }
  }
  "JsonReader.readBigInt, JsonReader.readStringAsBigInt and JsonReader.readKeyAsBigInt" should {
    def check(n: BigInt, ws: String): Unit = {
      val s = n.toString
      reader(ws + s).readBigInt(null, Int.MaxValue) shouldBe n
      reader(s"""$ws"$s":""").readKeyAsBigInt(Int.MaxValue) shouldBe n
      reader(s"""$ws"$s"""").readStringAsBigInt(null, Int.MaxValue) shouldBe n
    }

    def check2(s: String, ws: String): Unit = {
      val n = BigInt(s)
      reader(s"""$ws"$s":""").readKeyAsBigInt(Int.MaxValue) shouldBe n
      reader(s"""$ws"$s"""").readStringAsBigInt(null, Int.MaxValue) shouldBe n
    }

    def checkError(s: String, error1: String, error2: String): Unit = {
      assert(intercept[JsonReaderException](reader(s).readBigInt(null)).getMessage.startsWith(error1))
      assert(intercept[JsonReaderException](reader(s""""$s":""").readKeyAsBigInt()).getMessage.startsWith(error2))
      assert(intercept[JsonReaderException](reader(s""""$s"""").readStringAsBigInt(null)).getMessage.startsWith(error2))
    }

    def checkError2(s: String, error: String): Unit =
      assert(intercept[JsonReaderException](reader(s).readBigInt(BigInt(0))).getMessage.startsWith(error))

    "parse valid number values" in {
      forAll(genWhitespaces) { ws =>
        check(BigInt("123456789"), ws) // Boundaries of digit chunks
        check(BigInt("1234567890"), ws)
        check(BigInt("-999999999"), ws)
        check(BigInt("-9999999999"), ws)
        check(BigInt("123456789012345678"), ws)
        check(BigInt("1234567890123456789"), ws)
        check(BigInt("-999999999999999999"), ws)
        check(BigInt("-9999999999999999999"), ws)
        check(BigInt("123456789012345678901234567890123456"), ws)
        check(BigInt("-1234567890123456789012345678901234567"), ws)
      }
      chunkBoundaryNumbers.filter(_.indexOf('.') < 0).foreach(s => check(BigInt(s), ""))
      forAll(genBigInt, genWhitespaces, minSuccessful(10000))(check)
    }
    "parse keys and strigified values with leading zeros" in {
      forAll(genBigInt, choose(1, 7), genWhitespaces, minSuccessful(1000))((x, z, ws) => check2({
        val s = x.toString
        if (x < 0) s.replace("-", "-" + zeros(z))
        else zeros(z) + s
      }, ws))
      forAll(genWhitespaces)(ws => check2("000000000100000000000000000000000000", ws))
    }
    "parse big number values without overflow up to limits" in {
      forAll(genWhitespaces) { ws =>
        check(BigInt("20016609818878733144904388672456953615"), ws)
        check(BigInt(bigNumber), ws)
        check(BigInt(s"-$bigNumber"), ws)
      }
    }
    "throw parsing exception for values with more than max allowed digits" in {
      checkError(fill('9', 308),
        "value exceeds limit for number of digits, offset: 0x00000133",
        "value exceeds limit for number of digits, offset: 0x00000134")
      checkError(fill('9', 308) + ".",
        "value exceeds limit for number of digits, offset: 0x00000133",
        "value exceeds limit for number of digits, offset: 0x00000134")
      checkError(fill('9', 308) + "e",
        "value exceeds limit for number of digits, offset: 0x00000133",
        "value exceeds limit for number of digits, offset: 0x00000134")
      checkError(fill('9', 308) + "E",
        "value exceeds limit for number of digits, offset: 0x00000133",
        "value exceeds limit for number of digits, offset: 0x00000134")
      checkError(s"-${fill('9', 308)}",
        "value exceeds limit for number of digits, offset: 0x00000134",
        "value exceeds limit for number of digits, offset: 0x00000135")
    }
    "throw parsing exception on valid number values with '.', 'e', 'E' chars" in {
      checkError("1234567890123456789.0", "illegal number, offset: 0x00000013", "illegal number, offset: 0x00000014")
      checkError("1234567890123456789e10", "illegal number, offset: 0x00000013", "illegal number, offset: 0x00000014")
      checkError("1234567890123456789E10", "illegal number, offset: 0x00000013", "illegal number, offset: 0x00000014")
    }
    "throw parsing exception on illegal or empty input" in {
      checkError("", "unexpected end of input, offset: 0x00000000", "illegal number, offset: 0x00000001")
      checkError(" ", "unexpected end of input, offset: 0x00000001", "illegal number, offset: 0x00000001")
      checkError("-", "unexpected end of input, offset: 0x00000001", "illegal number, offset: 0x00000002")
      checkError("$", "illegal number, offset: 0x00000000", "illegal number, offset: 0x00000001")
      checkError(" $", "illegal number, offset: 0x00000001", "illegal number, offset: 0x00000001")
      checkError("-$", "illegal number, offset: 0x00000001", "illegal number, offset: 0x00000002")
      checkError("NaN", "illegal number, offset: 0x00000000", "illegal number, offset: 0x00000001")
      checkError("Inf", "illegal number, offset: 0x00000000", "illegal number, offset: 0x00000001")
      checkError("Infinity", "illegal number, offset: 0x00000000", "illegal number, offset: 0x00000001")
      checkError2("nxxx", "expected number or null, offset: 0x00000001")
    }
    "throw parsing exception on leading zero" in {
      def checkError(s: String, error: String): Unit =
        assert(intercept[JsonReaderException](reader(s).readBigInt(null)).getMessage.startsWith(error))

      checkError("00", "illegal number with leading zero, offset: 0x00000000")
      checkError("-00", "illegal number with leading zero, offset: 0x00000001")
      checkError("012345", "illegal number with leading zero, offset: 0x00000000")
      checkError("-012345", "illegal number with leading zero, offset: 0x00000001")
    }
    "throw parsing exception on too long input" in {
      checkTooLongNumberError(0)(_.readBigInt(null))
      checkTooLongNumberError(1)(_.readKeyAsBigInt())
      checkTooLongNumberError(1)(_.readStringAsBigInt(null))
    }
  }
  "JsonReader.readBigDecimal and JsonReader.readStringAsBigDecimal" should {
    "don't parse null value" in {
      assert(intercept[JsonReaderException](reader("null").readBigDecimal(null))
        .getMessage.startsWith("illegal number, offset: 0x00000000"))
      assert(intercept[JsonReaderException](reader("null").readStringAsBigDecimal(null))
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
    }
    "return supplied default value instead of null value" in {
      reader("null").readBigDecimal(BigDecimal("12345")) shouldBe BigDecimal("12345")
      reader("null").readStringAsBigDecimal(BigDecimal("12345")) shouldBe BigDecimal("12345")
    }
  }
  "JsonReader.readBigDecimal, JsonReader.readKeyAsBigDecimal and JsonReader.readStringAsBigDecimal" should {
    def check(s: String, mc: MathContext, scaleLimit: Int, digitsLimit: Int, ws: String): Unit = {
      def compare(a: BigDecimal, b: BigDecimal): Unit = {
        a.bigDecimal shouldBe b.bigDecimal
        a.mc shouldBe b.mc
      }

      val n = BigDecimal(s, mc)
      compare(reader(ws + s).readBigDecimal(null, mc, scaleLimit, digitsLimit), n)
      compare(reader(s"""$ws"$s":""").readKeyAsBigDecimal(mc, scaleLimit, digitsLimit), n)
      compare(reader(s"""$ws"$s"""").readStringAsBigDecimal(null, mc, scaleLimit, digitsLimit), n)
    }

    def check2(s: String, mc: MathContext, scaleLimit: Int, digitsLimit: Int, ws: String): Unit = {
      def compare(a: BigDecimal, b: BigDecimal): Unit = {
        a.bigDecimal shouldBe b.bigDecimal
        a.mc shouldBe b.mc
      }

      val n = BigDecimal(s, mc)
      compare(reader(s"""$ws"$s":""").readKeyAsBigDecimal(mc, scaleLimit, digitsLimit), n)
      compare(reader(s"""$ws"$s"""").readStringAsBigDecimal(null, mc, scaleLimit, digitsLimit), n)
    }

    def checkError(s: String, error1: String, error2: String): Unit = {
      assert(intercept[JsonReaderException](reader(s).readBigDecimal(null)).getMessage.startsWith(error1))
      assert(intercept[JsonReaderException](reader(s""""$s":""").readKeyAsBigDecimal()).getMessage.startsWith(error2))
      assert(intercept[JsonReaderException](reader(s""""$s"""").readStringAsBigDecimal(null))
        .getMessage.startsWith(error2))
    }

    def checkError2(s: String, error: String): Unit =
      assert(intercept[JsonReaderException](reader(s).readBigDecimal(BigDecimal(0))).getMessage.startsWith(error))

    "parse valid number values with scale less than specified maximum" in {
      forAll(genWhitespaces) { ws =>
        Seq("123456789.123456789", "1234567890.12345678", "12345678.9012345678", "123456789012345678",
          "1234567890123456789", "1234567890123456789.5", "-999999999.999999999", "-9999999999.99999999",
          "12345678901234567890.1234567890123456", "1234567890123456789.01234567890123456",
          "123456789012345678.901234567890123456", "1234567890123456789012345678901234567.8")
          .foreach(s => check(s, MathContext.UNLIMITED, Int.MaxValue, Int.MaxValue, ws)) // Boundaries of digit chunks
      }
      chunkBoundaryNumbers.foreach(s => check(s, MathContext.UNLIMITED, Int.MaxValue, Int.MaxValue, ""))
      forAll(genBigDecimal, genWhitespaces, minSuccessful(10000)) { (n, ws) =>
        check(n.toString, MathContext.UNLIMITED, Int.MaxValue, Int.MaxValue, ws)
      }
    }
    "parse big number values without overflow up to limits" in {
      forAll(genWhitespaces) { ws =>
        check(fill('9', 300), bigDecimalMathContext, bigDecimalScaleLimit, bigDecimalDigitsLimit, ws)
        check("12345e67", bigDecimalMathContext, bigDecimalScaleLimit, bigDecimalDigitsLimit, ws)
        check("-12345e67", bigDecimalMathContext, bigDecimalScaleLimit, bigDecimalDigitsLimit, ws)
        check("12345678901234567890123456789012345678901234567890123456789012345678901234567890e-123456789",
          MathContext.UNLIMITED, Int.MaxValue, Int.MaxValue, ws)
        check("-12345678901234567890123456789012345678901234567890123456789012345678901234567890e-123456789",
          MathContext.UNLIMITED, Int.MaxValue, Int.MaxValue, ws)
        check("1E+2147483646", MathContext.UNLIMITED, Int.MaxValue, Int.MaxValue, ws) // max positive scale that can be parsed
        check(s"${fill('1', 36)}E+2147483640", MathContext.UNLIMITED, Int.MaxValue, Int.MaxValue, ws)
        check(s"${fill('1', 400)}E+2147483640", MathContext.UNLIMITED, Int.MaxValue, Int.MaxValue, ws)
        check(s"${fill('1', 36)}E+2147483644", MathContext.DECIMAL128, Int.MaxValue, Int.MaxValue, ws)
      }
    }
    "parse small number values without underflow up to limits" in {
      forAll(genWhitespaces) { ws =>
        check(s"0.${zeros(100)}1234567890123456789012345678901234",
          bigDecimalMathContext, bigDecimalScaleLimit, bigDecimalDigitsLimit, ws)
        check("12345e-67", bigDecimalMathContext, bigDecimalScaleLimit, bigDecimalDigitsLimit, ws)
        check("-12345e-67", bigDecimalMathContext, bigDecimalScaleLimit, bigDecimalDigitsLimit, ws)
        check("12345678901234567890123456789012345678901234567890123456789012345678901234567890e-123456789",
          MathContext.UNLIMITED, Int.MaxValue, Int.MaxValue, ws)
        check("-12345678901234567890123456789012345678901234567890123456789012345678901234567890e-123456789",
          MathContext.UNLIMITED, Int.MaxValue, Int.MaxValue, ws)
        check("1E-2147483646", MathContext.UNLIMITED, Int.MaxValue, Int.MaxValue, ws) // max negative scale that can be parsed
        check("1.000000001000000000000000000000000000", bigDecimalMathContext, bigDecimalScaleLimit, bigDecimalDigitsLimit, ws)
      }
    }
    "parse keys and strigified values with leading zeros in mantissas and exponents" in {
      forAll(genBigDecimal, choose(1, 7), genWhitespaces, minSuccessful(1000)) { (x, z, ws) =>
        check2({
          val s = x.toString
          if (x < 0) s.replace("-", "-" + zeros(z))
          else zeros(z) + {
            if (s.contains('-')) s.replace("-", "-" + zeros(z))
            else s
          }
        }, MathContext.UNLIMITED, Int.MaxValue, Int.MaxValue, ws)
      }
    }
    "throw number format exception for too big mantissa" in {
      checkError(fill('9', 308),
        "value exceeds limit for number of digits, offset: 0x00000133",
        "value exceeds limit for number of digits, offset: 0x00000134")
      checkError(s"-${fill('9', 308)}",
        "value exceeds limit for number of digits, offset: 0x00000134",
        "value exceeds limit for number of digits, offset: 0x00000135")
      checkError(s"${fill('9', 154)}.${fill('9', 154)}",
        "value exceeds limit for number of digits, offset: 0x00000134",
        "value exceeds limit for number of digits, offset: 0x00000135")
      checkError(s"0.${zeros(307)}",
        "value exceeds limit for number of digits, offset: 0x00000134",
        "value exceeds limit for number of digits, offset: 0x00000135")
      checkError(s"${fill('9', 308)}.${zeros(307)}",
        "value exceeds limit for number of digits, offset: 0x00000133",
        "value exceeds limit for number of digits, offset: 0x00000134")
    }
    "throw number format exception for too big scale" in {
      forAll(genWhitespaces) { ws =>
        check(s"1e${bigDecimalScaleLimit - 1}", bigDecimalMathContext, bigDecimalScaleLimit, bigDecimalDigitsLimit, ws)
        check(s"1e-${bigDecimalScaleLimit - 1}", bigDecimalMathContext, bigDecimalScaleLimit, bigDecimalDigitsLimit, ws)
        check(s"${fill('1', 50)}e${bigDecimalScaleLimit - 17}",
          MathContext.DECIMAL128, bigDecimalScaleLimit, bigDecimalDigitsLimit, ws)
        check(s"${fill('1', 50)}e-${bigDecimalScaleLimit + 15}",
          MathContext.DECIMAL128, bigDecimalScaleLimit, bigDecimalDigitsLimit, ws)
      }
      checkError(s"1e$bigDecimalScaleLimit",
        "value exceeds limit for scale, offset: 0x00000005",
        "value exceeds limit for scale, offset: 0x00000006")
      checkError(s"1e-$bigDecimalScaleLimit",
        "value exceeds limit for scale, offset: 0x00000006",
        "value exceeds limit for scale, offset: 0x00000007")
      checkError(s"1.1e${bigDecimalScaleLimit + 1}",
        "value exceeds limit for scale, offset: 0x00000007",
        "value exceeds limit for scale, offset: 0x00000008")
      checkError(s"1.1e-${bigDecimalScaleLimit + 1}",
        "value exceeds limit for scale, offset: 0x00000008",
        "value exceeds limit for scale, offset: 0x00000009")
      checkError("1e2147483648",
        "illegal number, offset: 0x0000000b",
        "illegal number, offset: 0x0000000c")
      checkError("1e-2147483649",
        "illegal number, offset: 0x0000000c",
        "illegal number, offset: 0x0000000d")
      checkError("1e9999999999",
        "illegal number, offset: 0x0000000b",
        "illegal number, offset: 0x0000000c")
      checkError("1e-9999999999",
        "illegal number, offset: 0x0000000c",
        "illegal number, offset: 0x0000000d")
      checkError("1.5e-2147483647",
        "value exceeds limit for scale, offset: 0x0000000e",
        "value exceeds limit for scale, offset: 0x0000000f")
      checkError(s"${fill('7', 36)}e2147483647",
        "value exceeds limit for scale, offset: 0x0000002e",
        "value exceeds limit for scale, offset: 0x0000002f")
      checkError(s"-${fill('7', 36)}e2147483647",
        "value exceeds limit for scale, offset: 0x0000002f",
        "value exceeds limit for scale, offset: 0x00000030")
      checkError(s"${fill('7', 300)}e2147483647",
        "value exceeds limit for scale, offset: 0x00000136",
        "value exceeds limit for scale, offset: 0x00000137")
      checkError(s"${fill('9', 35)}e2147483646", // rounding with a carry to DECIMAL128
        "value exceeds limit for scale, offset: 0x0000002d",
        "value exceeds limit for scale, offset: 0x0000002e")
    }
    "throw parsing exception on illegal or empty input" in {
      checkError("", "unexpected end of input, offset: 0x00000000", "illegal number, offset: 0x00000001")
      checkError(" ", "unexpected end of input, offset: 0x00000001", "illegal number, offset: 0x00000001")
      checkError("-", "unexpected end of input, offset: 0x00000001", "illegal number, offset: 0x00000002")
      checkError("$", "illegal number, offset: 0x00000000", "illegal number, offset: 0x00000001")
      checkError(".1", "illegal number, offset: 0x00000000", "illegal number, offset: 0x00000001")
      checkError(" $", "illegal number, offset: 0x00000001", "illegal number, offset: 0x00000001")
      checkError("-$", "illegal number, offset: 0x00000001", "illegal number, offset: 0x00000002")
      checkError("0e$", "illegal number, offset: 0x00000002", "illegal number, offset: 0x00000003")
      checkError("0e-$", "illegal number, offset: 0x00000003", "illegal number, offset: 0x00000004")
      checkError("0e", "unexpected end of input, offset: 0x00000002", "illegal number, offset: 0x00000003")
      checkError("0e-", "unexpected end of input, offset: 0x00000003", "illegal number, offset: 0x00000004")
      checkError("1.0E+", "unexpected end of input, offset: 0x00000005", "illegal number, offset: 0x00000006")
      checkError("0.E", "illegal number, offset: 0x00000002", "illegal number, offset: 0x00000003")
      checkError("0.-", "illegal number, offset: 0x00000002", "illegal number, offset: 0x00000003")
      checkError("0.+", "illegal number, offset: 0x00000002", "illegal number, offset: 0x00000003")
      checkError("NaN", "illegal number, offset: 0x00000000", "illegal number, offset: 0x00000001")
      checkError("Inf", "illegal number, offset: 0x00000000", "illegal number, offset: 0x00000001")
      checkError("Infinity", "illegal number, offset: 0x00000000", "illegal number, offset: 0x00000001")
      checkError2("nxxx", "expected number or null, offset: 0x00000001")
    }
    "throw parsing exception on leading zero" in {
      def checkError(s: String, error: String): Unit =
        assert(intercept[JsonReaderException](reader(s).readBigDecimal(null)).getMessage.startsWith(error))

      checkError("00", "illegal number with leading zero, offset: 0x00000000")
      checkError("-00", "illegal number with leading zero, offset: 0x00000001")
      checkError("012345.6789", "illegal number with leading zero, offset: 0x00000000")
      checkError("-012345.6789", "illegal number with leading zero, offset: 0x00000001")
    }
    "throw parsing exception on too long input" in {
      checkTooLongNumberError(0)(_.readBigDecimal(null))
      checkTooLongNumberError(1)(_.readKeyAsBigDecimal())
      checkTooLongNumberError(1)(_.readStringAsBigDecimal(null))
    }
  }
  "JsonReader.readNumber and JsonReader.readStringAsNumber" should {
    "don't parse null value" in {
      assert(intercept[JsonReaderException](reader("null").readNumber(null))
        .getMessage.startsWith("illegal number, offset: 0x00000000"))
      assert(intercept[JsonReaderException](reader("null").readStringAsNumber(null))
        .getMessage.startsWith("""expected '"', offset: 0x00000000"""))
      assert(intercept[JsonReaderException](reader("nul").readNumber(java.lang.Long.valueOf(1)))
        .getMessage.startsWith("unexpected end of input, offset: 0x00000003"))
      assert(intercept[JsonReaderException](reader("nuLL").readStringAsNumber(java.lang.Long.valueOf(1)))
        .getMessage.startsWith("""expected '"' or null, offset: 0x00000002"""))
    }
    "return supplied default value instead of null value" in {
      val default = java.lang.Long.valueOf(12345)
      (0 to 64).foreach { n => // null values that can be split by the boundary of the internal buffer
        reader(fill(' ', n) + "null").readNumber(default) shouldBe default
        reader(fill(' ', n) + "null").readStringAsNumber(default) shouldBe default
        reader(fill(' ', n) + "null").readNumber(BigDecimal(1), MathContext.UNLIMITED, 10, 10) shouldBe BigDecimal(1)
        reader(fill(' ', n) + "null").readNumber(default, MathContext.UNLIMITED, 10, 10) shouldBe default
        reader(fill(' ', n) + "null").readStringAsNumber(default, MathContext.UNLIMITED, 10, 10) shouldBe default
      }
    }
  }
  "JsonReader.readNumber, JsonReader.readKeyAsNumber and JsonReader.readStringAsNumber" should {
    def check(s: String, mc: MathContext, scaleLimit: Int, digitsLimit: Int, ws: String): Unit = {
      def compare(n: java.lang.Number, s: String): Unit = {
        val a = BigDecimal(n.toString, mc)
        val b = BigDecimal(s, mc)
        a.bigDecimal shouldBe b.bigDecimal
        a.mc shouldBe b.mc
      }

      compare(reader(ws + s).readNumber(null, mc, scaleLimit, digitsLimit), s)
      compare(reader(s"""$ws"$s":""").readKeyAsNumber(mc, scaleLimit, digitsLimit), s)
      compare(reader(s"""$ws"$s"""").readStringAsNumber(null, mc, scaleLimit, digitsLimit), s)
    }

    def check2(s: String, mc: MathContext, scaleLimit: Int, digitsLimit: Int, ws: String): Unit = {
      def compare(n: java.lang.Number, s: String): Unit = {
        val a = BigDecimal(n.toString, mc)
        val b = BigDecimal(s, mc)
        a.bigDecimal shouldBe b.bigDecimal
        a.mc shouldBe b.mc
      }

      compare(reader(s"""$ws"$s":""").readKeyAsNumber(mc, scaleLimit, digitsLimit), s)
      compare(reader(s"""$ws"$s"""").readStringAsNumber(null, mc, scaleLimit, digitsLimit), s)
    }

    def checkError(s: String, error1: String, error2: String): Unit = {
      assert(intercept[JsonReaderException](reader(s).readNumber(null)).getMessage.startsWith(error1))
      assert(intercept[JsonReaderException](reader(s""""$s":""").readKeyAsNumber()).getMessage.startsWith(error2))
      assert(intercept[JsonReaderException](reader(s""""$s"""").readStringAsNumber(null))
        .getMessage.startsWith(error2))
    }

    def checkError2(s: String, error: String): Unit =
      assert(intercept[JsonReaderException](reader(s).readNumber(java.lang.Long.valueOf(0))).getMessage.startsWith(error))

    "parse valid number values with scale less than specified maximum" in {
      forAll(genWhitespaces) { ws =>
        Seq("123456789.123456789", "1234567890.12345678", "12345678.9012345678", "123456789012345678",
          "1234567890123456789", "1234567890123456789.5", "-999999999.999999999", "-9999999999.99999999",
          "12345678901234567890.1234567890123456", "1234567890123456789.01234567890123456",
          "123456789012345678.901234567890123456", "1234567890123456789012345678901234567.8")
          .foreach(s => check(s, MathContext.UNLIMITED, Int.MaxValue, Int.MaxValue, ws)) // Boundaries of digit chunks
      }
      chunkBoundaryNumbers.foreach(s => check(s, MathContext.UNLIMITED, Int.MaxValue, Int.MaxValue, ""))
      forAll(genBigDecimal, genWhitespaces, minSuccessful(10000)) { (n, ws) =>
        check(n.toString, MathContext.UNLIMITED, Int.MaxValue, Int.MaxValue, ws)
      }
    }
    "parse big number values without overflow up to limits" in {
      forAll(genWhitespaces) { ws =>
        check(fill('9', 300), bigDecimalMathContext, bigDecimalScaleLimit, bigDecimalDigitsLimit, ws)
        check("12345e67", bigDecimalMathContext, bigDecimalScaleLimit, bigDecimalDigitsLimit, ws)
        check("-12345e67", bigDecimalMathContext, bigDecimalScaleLimit, bigDecimalDigitsLimit, ws)
        check("12345678901234567890123456789012345678901234567890123456789012345678901234567890e-123456789",
          MathContext.UNLIMITED, Int.MaxValue, Int.MaxValue, ws)
        check("-12345678901234567890123456789012345678901234567890123456789012345678901234567890e-123456789",
          MathContext.UNLIMITED, Int.MaxValue, Int.MaxValue, ws)
        check("1E+2147483646", MathContext.UNLIMITED, Int.MaxValue, Int.MaxValue, ws) // max positive scale that can be parsed
        check("1234567890123456789012345678901234567890e0", MathContext.UNLIMITED, Int.MaxValue, Int.MaxValue, ws)
        check(s"${fill('1', 400)}E+0", MathContext.UNLIMITED, Int.MaxValue, Int.MaxValue, ws)
      }
      reader("9223372036854775808").readNumber(null) shouldBe new java.math.BigInteger("9223372036854775808")
      reader("-9223372036854775809").readNumber(null) shouldBe new java.math.BigInteger("-9223372036854775809")
      reader("-9223372036854775808").readNumber(null) shouldBe java.lang.Long.valueOf(-9223372036854775808L)
      reader(""""-9223372036854775808":""").readKeyAsNumber() shouldBe java.lang.Long.valueOf(-9223372036854775808L)
      reader(""""-9223372036854775808"""").readStringAsNumber(null) shouldBe java.lang.Long.valueOf(-9223372036854775808L)
      reader("-9223372036854775807").readNumber(null) shouldBe java.lang.Long.valueOf(-9223372036854775807L)
      reader(""""-0000000000000000000":""").readKeyAsNumber() shouldBe java.lang.Long.valueOf(0L)
      reader(""""-0000000000000000000"""").readStringAsNumber(null) shouldBe java.lang.Long.valueOf(0L)
      reader(""""9223372036854775807":""").readKeyAsNumber() shouldBe a[java.lang.Long]
      reader(""""9223372036854775807":""").readKeyAsNumber() shouldBe java.lang.Long.valueOf(9223372036854775807L)
      reader(""""9223372036854775808":""").readKeyAsNumber() shouldBe new java.math.BigInteger("9223372036854775808")
      reader(""""12345e67":""").readKeyAsNumber() shouldBe a[java.math.BigDecimal]
      reader(s"${fill('1', 36)}E+2147483640").readNumber(null, MathContext.UNLIMITED, Int.MaxValue, Int.MaxValue) shouldBe
        new java.math.BigDecimal(new java.math.BigInteger(fill('1', 36)), -2147483640)
      reader(s"${fill('1', 400)}E+2147483640").readNumber(null, MathContext.UNLIMITED, Int.MaxValue, Int.MaxValue) shouldBe
        new java.math.BigDecimal(new java.math.BigInteger(fill('1', 400)), -2147483640)
      reader(s"${fill('1', 36)}E+2147483644").readNumber(null, MathContext.DECIMAL128, Int.MaxValue, Int.MaxValue) shouldBe
        new java.math.BigDecimal(new java.math.BigInteger(fill('1', 34)), -2147483646)
    }
    "parse small number values without underflow up to limits" in {
      forAll(genWhitespaces) { ws =>
        check(s"0.${zeros(100)}1234567890123456789012345678901234",
          bigDecimalMathContext, bigDecimalScaleLimit, bigDecimalDigitsLimit, ws)
        check("12345e-67", bigDecimalMathContext, bigDecimalScaleLimit, bigDecimalDigitsLimit, ws)
        check("-12345e-67", bigDecimalMathContext, bigDecimalScaleLimit, bigDecimalDigitsLimit, ws)
        check("12345678901234567890123456789012345678901234567890123456789012345678901234567890e-123456789",
          MathContext.UNLIMITED, Int.MaxValue, Int.MaxValue, ws)
        check("-12345678901234567890123456789012345678901234567890123456789012345678901234567890e-123456789",
          MathContext.UNLIMITED, Int.MaxValue, Int.MaxValue, ws)
        check("1E-2147483646", MathContext.UNLIMITED, Int.MaxValue, Int.MaxValue, ws) // max negative scale that can be parsed
        check("1.000000001000000000000000000000000000", bigDecimalMathContext, bigDecimalScaleLimit, bigDecimalDigitsLimit, ws)
      }
    }
    "parse keys and strigified values with leading zeros in mantissas and exponents" in {
      forAll(genBigDecimal, choose(1, 7), genWhitespaces, minSuccessful(1000)) { (x, z, ws) =>
        check2({
          val s = x.toString
          if (x < 0) s.replace("-", "-" + zeros(z))
          else zeros(z) + {
            if (s.contains('-')) s.replace("-", "-" + zeros(z))
            else s
          }
        }, MathContext.UNLIMITED, Int.MaxValue, Int.MaxValue, ws)
      }
      reader(""""000000000100000000000000000000000000"""").readStringAsNumber(null) shouldBe
        new java.math.BigInteger("100000000000000000000000000")
    }
    "throw number format exception for too big mantissa" in {
      checkError(fill('9', 308),
        "value exceeds limit for number of digits, offset: 0x00000133",
        "value exceeds limit for number of digits, offset: 0x00000134")
      checkError(s"-${fill('9', 308)}",
        "value exceeds limit for number of digits, offset: 0x00000134",
        "value exceeds limit for number of digits, offset: 0x00000135")
      checkError(s"${fill('9', 154)}.${fill('9', 154)}",
        "value exceeds limit for number of digits, offset: 0x00000134",
        "value exceeds limit for number of digits, offset: 0x00000135")
      checkError(s"0.${zeros(307)}",
        "value exceeds limit for number of digits, offset: 0x00000134",
        "value exceeds limit for number of digits, offset: 0x00000135")
      checkError(s"${fill('9', 308)}.${zeros(307)}",
        "value exceeds limit for number of digits, offset: 0x00000133",
        "value exceeds limit for number of digits, offset: 0x00000134")
    }
    "throw number format exception for too big scale" in {
      forAll(genWhitespaces) { ws =>
        check(s"1e${bigDecimalScaleLimit - 1}", bigDecimalMathContext, bigDecimalScaleLimit, bigDecimalDigitsLimit, ws)
        check(s"1e-${bigDecimalScaleLimit - 1}", bigDecimalMathContext, bigDecimalScaleLimit, bigDecimalDigitsLimit, ws)
        check(s"${fill('1', 50)}e${bigDecimalScaleLimit - 17}",
          MathContext.DECIMAL128, bigDecimalScaleLimit, bigDecimalDigitsLimit, ws)
        check(s"${fill('1', 50)}e-${bigDecimalScaleLimit + 15}",
          MathContext.DECIMAL128, bigDecimalScaleLimit, bigDecimalDigitsLimit, ws)
      }
      checkError(s"1e$bigDecimalScaleLimit",
        "value exceeds limit for scale, offset: 0x00000005",
        "value exceeds limit for scale, offset: 0x00000006")
      checkError(s"1e-$bigDecimalScaleLimit",
        "value exceeds limit for scale, offset: 0x00000006",
        "value exceeds limit for scale, offset: 0x00000007")
      checkError(s"1.1e${bigDecimalScaleLimit + 1}",
        "value exceeds limit for scale, offset: 0x00000007",
        "value exceeds limit for scale, offset: 0x00000008")
      checkError(s"1.1e-${bigDecimalScaleLimit + 1}",
        "value exceeds limit for scale, offset: 0x00000008",
        "value exceeds limit for scale, offset: 0x00000009")
      checkError("1e2147483648",
        "illegal number, offset: 0x0000000b",
        "illegal number, offset: 0x0000000c")
      checkError("1e-2147483649",
        "illegal number, offset: 0x0000000c",
        "illegal number, offset: 0x0000000d")
      checkError("1e9999999999",
        "illegal number, offset: 0x0000000b",
        "illegal number, offset: 0x0000000c")
      checkError("1e-9999999999",
        "illegal number, offset: 0x0000000c",
        "illegal number, offset: 0x0000000d")
      checkError("1.5e-2147483647",
        "value exceeds limit for scale, offset: 0x0000000e",
        "value exceeds limit for scale, offset: 0x0000000f")
      checkError(s"${fill('7', 36)}e2147483647",
        "value exceeds limit for scale, offset: 0x0000002e",
        "value exceeds limit for scale, offset: 0x0000002f")
      checkError(s"-${fill('7', 36)}e2147483647",
        "value exceeds limit for scale, offset: 0x0000002f",
        "value exceeds limit for scale, offset: 0x00000030")
      checkError(s"${fill('7', 300)}e2147483647",
        "value exceeds limit for scale, offset: 0x00000136",
        "value exceeds limit for scale, offset: 0x00000137")
      checkError(s"${fill('9', 35)}e2147483646", // rounding with a carry to DECIMAL128
        "value exceeds limit for scale, offset: 0x0000002d",
        "value exceeds limit for scale, offset: 0x0000002e")
    }
    "throw parsing exception on illegal or empty input" in {
      checkError("", "unexpected end of input, offset: 0x00000000", "illegal number, offset: 0x00000001")
      checkError(" ", "unexpected end of input, offset: 0x00000001", "illegal number, offset: 0x00000001")
      checkError("-", "unexpected end of input, offset: 0x00000001", "illegal number, offset: 0x00000002")
      checkError("$", "illegal number, offset: 0x00000000", "illegal number, offset: 0x00000001")
      checkError(".1", "illegal number, offset: 0x00000000", "illegal number, offset: 0x00000001")
      checkError(" $", "illegal number, offset: 0x00000001", "illegal number, offset: 0x00000001")
      checkError("-$", "illegal number, offset: 0x00000001", "illegal number, offset: 0x00000002")
      checkError("0e$", "illegal number, offset: 0x00000002", "illegal number, offset: 0x00000003")
      checkError("0e-$", "illegal number, offset: 0x00000003", "illegal number, offset: 0x00000004")
      checkError("0e", "unexpected end of input, offset: 0x00000002", "illegal number, offset: 0x00000003")
      checkError("0e-", "unexpected end of input, offset: 0x00000003", "illegal number, offset: 0x00000004")
      checkError("1.0E+", "unexpected end of input, offset: 0x00000005", "illegal number, offset: 0x00000006")
      checkError("0.E", "illegal number, offset: 0x00000002", "illegal number, offset: 0x00000003")
      checkError("0.-", "illegal number, offset: 0x00000002", "illegal number, offset: 0x00000003")
      checkError("0.+", "illegal number, offset: 0x00000002", "illegal number, offset: 0x00000003")
      checkError("NaN", "illegal number, offset: 0x00000000", "illegal number, offset: 0x00000001")
      checkError("Inf", "illegal number, offset: 0x00000000", "illegal number, offset: 0x00000001")
      checkError("Infinity", "illegal number, offset: 0x00000000", "illegal number, offset: 0x00000001")
      checkError2("nxxx", "expected number or null, offset: 0x00000001")
    }
    "throw parsing exception on leading zero" in {
      def checkError(s: String, error: String): Unit =
        assert(intercept[JsonReaderException](reader(s).readNumber(null)).getMessage.startsWith(error))

      checkError("00", "illegal number with leading zero, offset: 0x00000000")
      checkError("-00", "illegal number with leading zero, offset: 0x00000001")
      checkError("012345.6789", "illegal number with leading zero, offset: 0x00000000")
      checkError("-012345.6789", "illegal number with leading zero, offset: 0x00000001")
    }
    "throw parsing exception on too long input" in {
      checkTooLongNumberError(0)(_.readNumber(null))
      checkTooLongNumberError(1)(_.readKeyAsNumber())
      checkTooLongNumberError(1)(_.readStringAsNumber(null))
    }
  }
  "JsonReader.setMark, JsonReader.rollbackToMark and JsonReader.resetMark" should {
    "store current position of parsing and return back to it" in {
      def check[A](n: Int, s2: String)(f: JsonReader => A): Unit = {
        val jsonReader = reader("{}" + fill(' ', n) + s2)
        jsonReader.setMark()
        jsonReader.skip()
        jsonReader.setMark()
        jsonReader.nextToken()
        jsonReader.rollbackToken()
        val x = f(jsonReader)
        if ((n & 1) == 0) {
          jsonReader.rollbackToMark()
          jsonReader.hasRemaining() shouldBe true
          jsonReader.nextToken().toChar shouldBe s2.charAt(0)
          jsonReader.rollbackToken()
          f(jsonReader) shouldBe x
        } else {
          jsonReader.resetMark()
          jsonReader.hasRemaining() shouldBe false
        }
      }

      forAll(Gen.size, minSuccessful(1000)) { n =>
        check(n, "123456")(_.readBigInt(null))
        check(n, """"UTC"""")(_.readZoneId(null))
        check(n, "[true]")(_.readRawValAsBytes())
        check(n, "[123456789012345678901234567890]")(_.readRawValAsBytes())
        check(n, "123.456")(_.readBigDecimal(null))
        check(n, "9223372036854776832")(_.readDouble())
        check(n, "1.00000017881393432617187499")(_.readFloat())
        check(n, "123456789012345678901234567890")(_.readNumber(null))
        check(n, "1.00000017881393432617187499")(_.readNumber(null))
        check(n, """"America/Argentina/Buenos_Aires"""")(_.readZoneId(null))
        check(n, """"2008-01-20T07:24:33Z[America/Argentina/Buenos_Aires]"""")(_.readZonedDateTime(null))
        check(n, """"000102030405060708090a0b0c0d0e0f101112131415161718191a1b1c1d1e1f"""")(_.readBase16AsBytes(null))
        check(n, """"AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8gISIjJCUmJygpKissLS4v"""")(_.readBase64AsBytes(null))
      }
      forAll(Gen.size, minSuccessful(1000)) { n => // parsers of unquoted bytes which read up to the end of input
        val jsonReader1 = reader("{}" + fill(' ', n) + "America/Argentina/Buenos_Aires")
        jsonReader1.skip()
        jsonReader1.nextToken()
        jsonReader1.rollbackToken()
        jsonReader1.setMark()
        jsonReader1.readBytesAsZoneId() shouldBe ZoneId.of("America/Argentina/Buenos_Aires")
        jsonReader1.rollbackToMark()
        jsonReader1.readBytesAsZoneId() shouldBe ZoneId.of("America/Argentina/Buenos_Aires")
        val jsonReader2 = reader("{}" + fill(' ', n) + "2008-01-20T07:24:33Z[America/Argentina/Buenos_Aires]")
        jsonReader2.skip()
        jsonReader2.nextToken()
        jsonReader2.rollbackToken()
        jsonReader2.setMark()
        val zdt = ZonedDateTime.parse("2008-01-20T07:24:33Z[America/Argentina/Buenos_Aires]")
        jsonReader2.readBytesAsZonedDateTime() shouldBe zdt
        jsonReader2.rollbackToMark()
        jsonReader2.readBytesAsZonedDateTime() shouldBe zdt
      }
    }
    "store the initial position of parsing and return back to it" in {
      def check[A](s: String)(f: JsonReader => A): Unit = (0 to 40).foreach { n =>
        val jsonReader = reader("[" + fill(' ', n) + s)
        jsonReader.setMark()
        jsonReader.nextToken() shouldBe '['
        jsonReader.nextToken()
        jsonReader.rollbackToken()
        val x = f(jsonReader)
        jsonReader.rollbackToMark()
        jsonReader.nextToken() shouldBe '['
        jsonReader.nextToken()
        jsonReader.rollbackToken()
        f(jsonReader) shouldBe x
        jsonReader.hasRemaining() shouldBe false
      }

      check("[123456789012345678901234567890]")(r => new String(r.readRawValAsBytes(), UTF_8))
      check("123456789012345678901234567890")(_.readBigInt(null))
      check(""""America/Argentina/Buenos_Aires"""")(_.readZoneId(null))
      check("America/Argentina/Buenos_Aires")(_.readBytesAsZoneId())
      check(""""2008-01-20T07:24:33Z[America/Argentina/Buenos_Aires]"""")(_.readZonedDateTime(null))
      check("2008-01-20T07:24:33Z[America/Argentina/Buenos_Aires]")(_.readBytesAsZonedDateTime())
      check(""""000102030405060708090a0b0c0d0e0f101112131415161718191a1b1c1d1e1f"""")(_.readBase16AsBytes(null).toSeq)
      check(""""AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8gISIjJCUmJygpKissLS4v"""")(_.readBase64AsBytes(null).toSeq)
    }
    "don't keep a mark after parsing if it wasn't set before" in {
      def check[A](s: String)(f: JsonReader => A): Unit = {
        val jsonReader = reader(s)
        f(jsonReader)
        assert(intercept[IllegalStateException](jsonReader.rollbackToMark())
          .getMessage.startsWith("expected preceding call of 'setMark()'"))
      }

      check("[123456789012345678901234567890]")(_.readRawValAsBytes())
      check("123456789012345678901234567890")(_.readBigInt(null))
      check(""""America/Argentina/Buenos_Aires"""")(_.readZoneId(null))
      check("America/Argentina/Buenos_Aires")(_.readBytesAsZoneId())
      check(""""2008-01-20T07:24:33Z[America/Argentina/Buenos_Aires]"""")(_.readZonedDateTime(null))
      check("2008-01-20T07:24:33Z[America/Argentina/Buenos_Aires]")(_.readBytesAsZonedDateTime())
      check(""""000102030405060708090a0b0c0d0e0f101112131415161718191a1b1c1d1e1f"""")(_.readBase16AsBytes(null))
      check(""""AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8gISIjJCUmJygpKissLS4v"""")(_.readBase64AsBytes(null))
    }
    "throw exception in case of rollbackToMark was called before setMark" in {
      val jsonReader = reader("{}")
      jsonReader.skip()
      assert(intercept[IllegalStateException](jsonReader.rollbackToMark())
        .getMessage.startsWith("expected preceding call of 'setMark()'"))
    }
    "throw exception in case of resetMark was called before setMark" in {
      val jsonReader = reader("{}")
      jsonReader.skip()
      assert(intercept[IllegalStateException](jsonReader.resetMark())
        .getMessage.startsWith("expected preceding call of 'setMark()'"))
    }
  }
  "JsonReader" should {
    "reuse internal buffers and keys for subsequent parsing of values" in {
      val r = reader(""""Europe/Paris" "2008-01-20T07:24:33Z[Europe/Kiev]" "UTC" """ +
        "123456789012345678901234567890 -123456789012345678901234567890 Europe/Paris")
      r.readZoneId(null) shouldBe ZoneId.of("Europe/Paris")
      r.readZonedDateTime(null) shouldBe ZonedDateTime.parse("2008-01-20T07:24:33Z[Europe/Kiev]")
      r.readZoneId(null) shouldBe ZoneId.of("UTC")
      r.readNumber(null) shouldBe new java.math.BigInteger("123456789012345678901234567890")
      r.readBigInt(null) shouldBe BigInt("-123456789012345678901234567890")
      r.nextToken()
      r.rollbackToken()
      r.readBytesAsZoneId() shouldBe ZoneId.of("Europe/Paris")
    }
  }
  "JsonReader.readKeyAsCharBufOrNonEscapedAsciiMatch and JsonReader.skipToKey" should {
    "match keys with provided substrings" in {
      def check(s: String): Unit = substrings(s).foreach { x =>
        val r = arrayReader(s""""$s":""") // only fully loaded ASCII keys are matched by bytes
        r.readKeyAsCharBufOrNonEscapedAsciiMatch(x) shouldBe -1
        val r2 = arrayReader(s""""$s":""")
        r2.readKeyAsCharBufOrNonEscapedAsciiMatch(x + "x") shouldBe s.length
        val r3 = reader(s"""{"x":1,"$s":2}""")
        r3.isNextToken('{')
        r3.skipToKey(x) shouldBe true
        r3.readInt() shouldBe 2
      }

      (0 to 40).foreach(i => check(("0123456789abcdefghijklmnopqrstuvwxyz" * 2).substring(0, i)))
    }
  }
  "JsonReader.skipToKey" should {
    "return true in case of key is found and set current position of parsing to its value" in {
      val jsonReader = reader("""{"key1":1,"key2":2}""")
      jsonReader.isNextToken('{')
      jsonReader.skipToKey("key2") shouldBe true
      jsonReader.readInt() shouldBe 2
    }
    "return false in case of key cannot be found and set current positing to the closing of object" in {
      val jsonReader = reader("""{"key1":1}""")
      jsonReader.isNextToken('{')
      jsonReader.skipToKey("key2")
      jsonReader.isCurrentToken('}') shouldBe true
    }
  }
  "JsonReader.requiredFieldError" should {
    "throw parsing exception with missing required field" in {
      val jsonReader = reader("{}")
      jsonReader.nextToken()
      assert(intercept[JsonReaderException](jsonReader.requiredFieldError("name"))
        .getMessage.startsWith("""missing required field "name", offset: 0x00000000"""))
    }
  }
  "JsonReader.duplicatedKeyError" should {
    "throw parsing exception with name of duplicated key" in {
      val jsonReader = reader(""""xxx"""")
      val len = jsonReader.readStringAsCharBuf()
      assert(intercept[JsonReaderException](jsonReader.duplicatedKeyError(len))
        .getMessage.startsWith("""duplicated field "xxx", offset: 0x00000004"""))
      assert(intercept[JsonReaderException](jsonReader.duplicatedKeyError("yyy"))
        .getMessage.startsWith("""duplicated field "yyy", offset: 0x00000004"""))
    }
  }
  "JsonReader.unexpectedKeyError" should {
    "throw parsing exception with name of unexpected key" in {
      val jsonReader = reader(""""xxx"""")
      val len = jsonReader.readStringAsCharBuf()
      assert(intercept[JsonReaderException](jsonReader.unexpectedKeyError(len))
        .getMessage.startsWith("""unexpected field "xxx", offset: 0x00000004"""))
    }
  }
  "JsonReader.discriminatorError" should {
    "throw parsing exception with unexpected discriminator" in {
      val jsonReader = reader(""""xxx"""")
      jsonReader.readString(null)
      assert(intercept[JsonReaderException](jsonReader.discriminatorError())
        .getMessage.startsWith("illegal discriminator, offset: 0x00000004"))
    }
  }
  "JsonReader.discriminatorValueError" should {
    "throw parsing exception with unexpected discriminator value" in {
      val jsonReader = reader(""""xxx"""")
      val value = jsonReader.readString(null)
      assert(intercept[JsonReaderException](jsonReader.discriminatorValueError(value))
        .getMessage.startsWith("""illegal value of discriminator field "xxx", offset: 0x00000004"""))
    }
  }
  "JsonReader.enumValueError" should {
    "throw parsing exception with unexpected enum value as string" in {
      val jsonReader = reader(""""xxx"""")
      val value = jsonReader.readString(null)
      assert(intercept[JsonReaderException](jsonReader.enumValueError(value))
        .getMessage.startsWith("""illegal enum value "xxx", offset: 0x00000004"""))
    }
    "throw parsing exception with unexpected enum value as length of character buffer" in {
      val jsonReader = reader(""""xxx"""")
      val len = jsonReader.readStringAsCharBuf()
      assert(intercept[JsonReaderException](jsonReader.enumValueError(len))
        .getMessage.startsWith("""illegal enum value "xxx", offset: 0x00000004"""))
    }
  }
  "JsonReader.commaError" should {
    "throw parsing exception with expected token(s)" in {
      val jsonReader = reader("{}")
      jsonReader.isNextToken(',')
      assert(intercept[JsonReaderException](jsonReader.commaError())
        .getMessage.startsWith("expected ',', offset: 0x00000000"))
    }
  }
  "JsonReader.arrayStartOrNullError" should {
    "throw parsing exception with expected token(s)" in {
      val jsonReader = reader("{}")
      jsonReader.isNextToken('[')
      assert(intercept[JsonReaderException](jsonReader.arrayStartOrNullError())
        .getMessage.startsWith("expected '[' or null, offset: 0x00000000"))
    }
  }
  "JsonReader.arrayEndError" should {
    "throw parsing exception with expected token(s)" in {
      val jsonReader = reader("}")
      jsonReader.isNextToken(']')
      assert(intercept[JsonReaderException](jsonReader.arrayEndError())
        .getMessage.startsWith("expected ']', offset: 0x00000000"))
    }
  }
  "JsonReader.arrayEndOrCommaError" should {
    val jsonReader = reader("}")
    jsonReader.isNextToken(']')
    "throw parsing exception with expected token(s)" in {
      assert(intercept[JsonReaderException](jsonReader.arrayEndOrCommaError())
        .getMessage.startsWith("expected ']' or ',', offset: 0x00000000"))
    }
  }
  "JsonReader.objectStartOrNullError" should {
    "throw parsing exception with expected token(s)" in {
      val jsonReader = reader("[]")
      jsonReader.isNextToken('{')
      assert(intercept[JsonReaderException](jsonReader.objectStartOrNullError())
        .getMessage.startsWith("expected '{' or null, offset: 0x00000000"))
    }
  }
  "JsonReader.objectEndOrCommaError" should {
    "throw parsing exception with expected token(s)" in {
      val jsonReader = reader("]")
      jsonReader.isNextToken('}')
      assert(intercept[JsonReaderException](jsonReader.objectEndOrCommaError())
        .getMessage.startsWith("expected '}' or ',', offset: 0x00000000"))
    }
  }
  "JsonReader" should {
    "support hex dumps with offsets that greater than 4Gb" in {
      assert(intercept[JsonReaderException](reader("null", 1L << 41).readInt())
        .getMessage.startsWith(
        """illegal number, offset: 0x20000000000, buf:
          |+----------+-------------------------------------------------+------------------+
          ||          |  0  1  2  3  4  5  6  7  8  9  a  b  c  d  e  f | 0123456789abcdef |
          |+----------+-------------------------------------------------+------------------+
          || 00000000 | 6e 75 6c 6c                                     | null             |
          |+----------+-------------------------------------------------+------------------+""".stripMargin))
    }
  }

  "JsonReader.read, JsonReader.scanValueStream and JsonReader.scanArray" should {
    val stringCodec: JsonValueCodec[String] = new JsonValueCodec[String] {
      override def decodeValue(in: JsonReader, default: String): String = in.readString(default)

      override def encodeValue(x: String, out: JsonWriter): Unit = out.writeVal(x)

      override def nullValue: String = null
    }
    // Strings can be parsed without the char buffer, so read them to it explicitly and return their length
    val charBufCodec: JsonValueCodec[String] = new JsonValueCodec[String] {
      override def decodeValue(in: JsonReader, default: String): String = in.readStringAsCharBuf().toString

      override def encodeValue(x: String, out: JsonWriter): Unit = out.writeVal(x)

      override def nullValue: String = null
    }
    val bigDecimalCodec: JsonValueCodec[BigDecimal] = new JsonValueCodec[BigDecimal] {
      override def decodeValue(in: JsonReader, default: BigDecimal): BigDecimal =
        in.readBigDecimal(default, MathContext.UNLIMITED, 10000, 10000)

      override def encodeValue(x: BigDecimal, out: JsonWriter): Unit = out.writeVal(x)

      override def nullValue: BigDecimal = null
    }

    def directByteBuffer(bs: Array[Byte]): ByteBuffer = {
      val bbuf = ByteBuffer.allocateDirect(bs.length)
      bbuf.put(bs)
      bbuf.position(0)
      bbuf
    }

    def scanValues[A](r: JsonReader, codec: JsonValueCodec[A], bs: Array[Byte], config: ReaderConfig): A = {
      var x = codec.nullValue
      r.scanValueStream(codec, new ByteArrayInputStream(bs), config) { y =>
        x = y
        true
      }
      x
    }

    def scanArray[A](r: JsonReader, codec: JsonValueCodec[A], bs: Array[Byte], config: ReaderConfig): A = {
      var x = codec.nullValue
      r.scanArray(codec, new ByteArrayInputStream(("[" + new String(bs, UTF_8) + "]").getBytes(UTF_8)), config) { y =>
        x = y
        true
      }
      x
    }

    type Read[A] = (JsonReader, JsonValueCodec[A], Array[Byte], ReaderConfig) => A

    def streamReads[A]: Seq[(String, Read[A])] = Seq(
      ("reading from an input stream", (r: JsonReader, c: JsonValueCodec[A], bs: Array[Byte], cfg: ReaderConfig) =>
        r.read(c, new ByteArrayInputStream(bs), cfg)),
      ("scanning values from an input stream", (r: JsonReader, c: JsonValueCodec[A], bs: Array[Byte], cfg: ReaderConfig) =>
        scanValues(r, c, bs, cfg)),
      ("scanning an array from an input stream", (r: JsonReader, c: JsonValueCodec[A], bs: Array[Byte], cfg: ReaderConfig) =>
        scanArray(r, c, bs, cfg))) ++ {
      // Direct byte buffers have backing arrays on Scala Native, so they are read like heap byte buffers there
      if (ByteBuffer.allocateDirect(1).hasArray) Nil
      else Seq(("reading from a direct byte buffer", (r: JsonReader, c: JsonValueCodec[A], bs: Array[Byte], cfg: ReaderConfig) =>
        r.read(c, directByteBuffer(bs), cfg)))
    }

    def allReads[A]: Seq[(String, Read[A])] = Seq(
      ("reading from a byte array", (r: JsonReader, c: JsonValueCodec[A], bs: Array[Byte], cfg: ReaderConfig) =>
        r.read(c, bs, 0, bs.length, cfg)),
      ("reading from a heap byte buffer", (r: JsonReader, c: JsonValueCodec[A], bs: Array[Byte], cfg: ReaderConfig) =>
        r.read(c, ByteBuffer.wrap(bs), cfg)),
      ("reading from a string", (r: JsonReader, c: JsonValueCodec[A], bs: Array[Byte], cfg: ReaderConfig) =>
        r.read(c, new String(bs, UTF_8), cfg))) ++ streamReads[A]

    def json(s: String): Array[Byte] = ("\"" + s + "\"").getBytes(UTF_8)

    def contains(buf: Array[Byte], s: String): Boolean = new String(buf, UTF_8).contains(s)

    allReads[String].foreach { case (name, read) =>
      s"keep the char buffer after reading with a config that has a bigger preferred size when $name" in {
        val charBuf = new Array[Char](65536)
        val r = new JsonReader(charBuf = charBuf)
        read(r, stringCodec, json("a" * 100), ReaderConfig.withPreferredCharBufSize(65536))
        read(r, charBufCodec, json("β" * 5000), ReaderConfig)
        read(r, charBufCodec, json("γ" * 5000), ReaderConfig) shouldBe "5000"
        new String(charBuf, 0, 5000) shouldBe "γ" * 5000
        val charBuf2 = new Array[Char](65536)
        val r2 = new JsonReader(charBuf = charBuf2).withoutBufReallocation()
        read(r2, charBufCodec, json("δ" * 5000), ReaderConfig)
        read(r2, charBufCodec, json("ε" * 5000), ReaderConfig) shouldBe "5000"
        new String(charBuf2, 0, 5000) shouldBe "ε" * 5000
      }
      s"reduce the char buffer to the preferred size after reading with the same config when $name" in {
        val charBuf = new Array[Char](65536)
        val r = new JsonReader(charBuf = charBuf)
        read(r, charBufCodec, json("β" * 5000), ReaderConfig)
        read(r, charBufCodec, json("γ" * 5000), ReaderConfig) shouldBe "5000"
        new String(charBuf, 0, 5000) shouldBe "β" * 5000
      }
      s"don't use the char buffer that is greater than the max size of the current config when $name" in {
        val charBuf = new Array[Char](65536)
        val r = new JsonReader(charBuf = charBuf)
        val config = ReaderConfig.withPreferredCharBufSize(1024).withMaxCharBufSize(1024)
        assert(intercept[JsonReaderException](read(r, stringCodec, json("d" * 2000), config))
          .getMessage.startsWith("too long string exceeded 'maxCharBufSize'"))
        charBuf.forall(_ == 0) shouldBe true
        val tinyConfig = ReaderConfig.withPreferredCharBufSize(0).withMaxCharBufSize(16).withHexDumpSize(10)
        assert(intercept[JsonReaderException](read(r, stringCodec, json("d" * 20), tinyConfig))
          .getMessage.startsWith("too long string exceeded 'maxCharBufSize', offset: 0x"))
        assert(intercept[JsonReaderException](read(r, stringCodec, "x".getBytes(UTF_8), tinyConfig))
          .getMessage.startsWith("expected '\"', offset: 0x"))
        // the 1st line of the hex dump starts at 313 and ends at 394 (inclusive) of the char buffer limited by 394
        val boundaryConfig = ReaderConfig.withPreferredCharBufSize(0).withMaxCharBufSize(394)
        assert(intercept[JsonReaderException](read(r, stringCodec, json("d" * 400), boundaryConfig))
          .getMessage.startsWith("too long string exceeded 'maxCharBufSize', offset: 0x"))
      }
    }
    streamReads[String].foreach { case (name, read) =>
      s"keep the byte buffer after reading with a config that has a bigger preferred size when $name" in {
        val buf = new Array[Byte](1 << 20)
        val r = new JsonReader(buf = buf)
        read(r, stringCodec, json("a" * 100), ReaderConfig.withPreferredBufSize(1 << 20))
        read(r, stringCodec, json("b" * 100), ReaderConfig)
        read(r, stringCodec, json("c" * 100), ReaderConfig) shouldBe "c" * 100
        contains(buf, "c" * 100) shouldBe true
        val buf2 = new Array[Byte](1 << 20)
        val r2 = new JsonReader(buf = buf2).withoutBufReallocation()
        read(r2, stringCodec, json("d" * 100), ReaderConfig)
        read(r2, stringCodec, json("e" * 100), ReaderConfig) shouldBe "e" * 100
        contains(buf2, "e" * 100) shouldBe true
      }
      s"reduce the byte buffer to the preferred size after reading with the same config when $name" in {
        val buf = new Array[Byte](1 << 20)
        val r = new JsonReader(buf = buf)
        read(r, stringCodec, json("b" * 100), ReaderConfig)
        read(r, stringCodec, json("c" * 100), ReaderConfig) shouldBe "c" * 100
        contains(buf, "b" * 100) shouldBe true
        contains(buf, "c" * 100) shouldBe false
      }
    }
    streamReads[BigDecimal].foreach { case (name, read) =>
      s"don't use the byte buffer that is greater than the max size of the current config when $name" in {
        val buf = new Array[Byte](65536)
        val r = new JsonReader(buf = buf)
        val config = ReaderConfig.withPreferredBufSize(12).withMaxBufSize(1024)
        assert(intercept[JsonReaderException](read(r, bigDecimalCodec, fill('1', 5000).getBytes(UTF_8), config))
          .getMessage.startsWith("too long part of input exceeded 'maxBufSize'"))
        buf.forall(_ == 0) shouldBe true
      }
    }
  }

  def assertReaderError[A](json: String, error: String)(f: JsonReader => A): Unit = {
    assert(intercept[JsonReaderException](f(reader(json))).getMessage.startsWith(error))
    assert(intercept[JsonReaderException](f(arrayReader(json))).getMessage.startsWith(error))
    val offset = "offset: 0x([0-9a-f]+)".r.findFirstMatchIn(error).fold(Long.MaxValue)(m => java.lang.Long.parseLong(m.group(1), 16))
    val len = json.getBytes(UTF_8).length
    if (offset < len - 1 || offset == len - 1 && error.startsWith("illegal")) {
      // bytes after the input shouldn't affect errors that occur before its end, also they enable fast paths for parsing
      val s = json + "|||||||||"
      assert(intercept[JsonReaderException](f(reader(s))).getMessage.startsWith(error))
      assert(intercept[JsonReaderException](f(arrayReader(s))).getMessage.startsWith(error))
    }
  }

  def readBytesFully[A](s: String)(f: JsonReader => A): A = {
    val r1 = reader(s)
    val x = f(r1)
    r1.hasRemaining() shouldBe false
    val r2 = reader(s.concat("|"))
    if ({
      try {
        f(r2) shouldBe x
        true
      } catch {
        case _: JsonReaderException => false // some values, like durations or zone ids, cannot be followed by other bytes
      }
    }) r2.nextToken() shouldBe '|'
    val r3 = arrayReader(s.concat("|||||||||")) // enough bytes after the value to enable fast paths which read 8-byte words
    if ({
      try {
        f(r3) shouldBe x
        true
      } catch {
        case _: JsonReaderException => false // some values, like durations or zone ids, cannot be followed by other bytes
      }
    }) r3.nextToken() shouldBe '|'
    x
  }

  def reader(json: String, totalRead: Long = 0): JsonReader = reader2(json.getBytes(UTF_8), totalRead)

  def reader2(jsonBytes: Array[Byte], totalRead: Long = 0): JsonReader =
    if (totalRead == 0 && jsonBytes.length < ReaderConfig.maxBufSize && Random.nextBoolean()) {
      // reading from a byte array that has junk bytes after the end of input, `maxBufSize` limits only reading from streams
      val len = jsonBytes.length
      val buf = java.util.Arrays.copyOf(jsonBytes, len + Random.nextInt(32))
      val junk = "0123456789:.-+TZ\"}]"
      var i = len
      while (i < buf.length) {
        buf(i) = junk.charAt(Random.nextInt(junk.length)).toByte
        i += 1
      }
      new JsonReader(buf, 0, len, -1, new Array[Char](Random.nextInt(32)), null, null, 0, readerConfig)
    } else new JsonReader(new Array[Byte](Random.nextInt(20) + 12), // 12 is a minimal allowed length to test resizing of the buffer
      0, 0, -1, new Array[Char](Random.nextInt(32)), null, new ByteArrayInputStream(jsonBytes), totalRead, readerConfig)

  def arrayReader(json: String): JsonReader = {
    val bs = json.getBytes(UTF_8)
    new JsonReader(bs, 0, bs.length, -1, new Array[Char](Random.nextInt(32)), null, null, 0, readerConfig)
  }

  // Checks reading of a number after `n` double quotes with the limit that is reduced to avoid allocation of huge buffers
  def checkTooLongNumberError(n: Int)(f: JsonReader => Any): Unit = {
    val in = new ByteArrayInputStream((fill('"', n) + fill('1', 65536)).getBytes(UTF_8))
    val r = new JsonReader(new Array[Byte](12), 0, 0, -1, new Array[Char](0), null, in, 0, readerConfig.withMaxBufSize(65536))
    assert(intercept[JsonReaderException](f(r)).getMessage
      .startsWith(s"too long part of input exceeded 'maxBufSize', offset: 0x0001000$n"))
  }

  // Reads a number with more than 10^8 zeros between the prefix and the suffix, avoiding huge strings for Scala.js
  def hugeNumberReader(prefix: String, suffix: String): JsonReader = {
    val bs = new Array[Byte](prefix.length + 100001000 + suffix.length)
    java.util.Arrays.fill(bs, '0'.toByte)
    System.arraycopy(prefix.getBytes(UTF_8), 0, bs, 0, prefix.length)
    System.arraycopy(suffix.getBytes(UTF_8), 0, bs, bs.length - suffix.length, suffix.length)
    new JsonReader(bs, 0, bs.length, -1, new Array[Char](Random.nextInt(32)), null, null, 0, readerConfig)
  }

  // Calls the function for `m * 2^e` numbers and for numbers that are slightly less or greater, with the comparison result
  def foreachHalfwayNumber(m: Long, e: Int)(f: (String, Int) => Unit): Unit = {
    def withDot(digits: String, e10: Int): String = { // inserts the dot and zeros at random positions
      val dot = Random.nextInt(digits.length)
      if (dot == 0) {
        val n = Random.nextInt(20)
        s"0.${zeros(n)}${digits}e${e10 + n + digits.length}"
      } else s"${digits.substring(0, dot)}.${digits.substring(dot)}e${e10 + digits.length - dot}"
    }

    val e10 = Math.min(e, 0)
    val x = java.math.BigInteger.valueOf(m).multiply(java.math.BigInteger.valueOf(if (e < 0) 5 else 2).pow(Math.abs(e)))
    val digits = x.toString
    val n = Random.nextInt(40)
    f(s"${digits}e$e10", 0)
    f(withDot(digits + zeros(n), e10 - n), 0)
    f(withDot(s"$digits${zeros(n)}1", e10 - n - 1), 1)
    f(withDot(s"${x.subtract(java.math.BigInteger.ONE)}9", e10 - 1), -1)
  }

  def readerConfig: ReaderConfig = ReaderConfig
    .withPreferredBufSize(Random.nextInt(20) + 12) // 12 is a minimal allowed length to test resizing of the buffer
    .withPreferredCharBufSize(Random.nextInt(32))
    .withThrowReaderExceptionWithStackTrace(!TestUtils.isNative) // capturing of stack traces with libunwind of Scala Native 0.5.13 is too slow on macOS

  val millionZeros: String = zeros(1000000)

  val bigNumber: String = fill('9', 1000)

  // Numbers with 1..40 digits of `9...` and `1234567890...` patterns: without a dot, with the dot at every position
  // between digits, and with the `0.` prefix, with and without the minus sign, to check boundaries of digit chunks
  // that are parsed by fast paths
  lazy val chunkBoundaryNumbers: Seq[String] =
    for {
      pattern <- Seq("9", "1234567890")
      n <- 1 to 40
      digits = (pattern * 40).substring(0, n)
      dot <- 0 to n
      sign <- Seq("", "-")
    } yield {
      if (dot == 0) sign + digits
      else if (dot == n) sign + "0." + digits
      else sign + digits.substring(0, dot) + "." + digits.substring(dot)
    }

  def zeros(n: Int): String = fill('0', n)

  def fill(ch: Char, n: Int): String = {
    val cs = new Array[Char](n)
    _root_.java.util.Arrays.fill(cs, ch)
    new String(cs)
  }
}
