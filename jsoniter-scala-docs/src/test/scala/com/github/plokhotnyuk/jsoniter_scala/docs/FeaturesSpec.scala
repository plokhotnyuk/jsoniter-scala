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
import java.io._
import java.util.Random

object FeaturesSpec {
  case class Device(id: Int, model: String, tags: List[String], note: Option[String])

  case class WithDefault(
    id: Int = 1,
    flag: Boolean = true,
    char: Char = 'a',
    boxed: java.lang.Integer = 1,
    meters: SupportedTypesSpec.Meters = SupportedTypesSpec.Meters(1),
    literal: "a" = "a",
    name: String = "x",
    money: BigDecimal = 1,
    device: Device = Device(1, "x", Nil, None),
    color: Color = Color.Red
  )

  class Plain(val x: Int)

  class Comparable(val x: Int) {
    override def equals(that: Any): Boolean = that.isInstanceOf[Comparable] && that.asInstanceOf[Comparable].x == x

    override def hashCode: Int = x
  }

  case class Values(a: Plain = new Plain(1), b: Comparable = new Comparable(1))

  case class PatchOld(id: Int)

  case class PatchNew(id: Int, added: Int = 1, option: Option[Int], list: List[Int])

  enum Color extends java.lang.Enum[Color] {
    case Red, Green
  }
}

/** Checks claims of `reference/features.md`, `index.md`, and how-tos about messages. */
class FeaturesSpec extends DocsSpec {
  import FeaturesSpec._

  private given devices: JsonValueCodec[Device] = JsonCodecMaker.make

  "Docs of features" should {
    "tell the truth about null" in {
      for (json <- Seq("""{"id":null,"model":"x"}""", """{"id":1,"model":null}""", "null")) isParsed[Device](json) shouldBe false
      readFromString[Device]("""{"id":1,"model":"x","tags":null,"note":null}""") shouldBe Device(1, "x", Nil, None)
      val defaults: JsonValueCodec[WithDefault] = JsonCodecMaker.make
      readFromString("""{"name":null,"money":null,"device":null,"color":null}""")(using defaults) shouldBe WithDefault()
      for (x <- Seq("id", "flag", "char", "boxed", "meters", "literal")) withClue(x)(isParsed(s"{\"$x\":null}")(using defaults) shouldBe false)
      intercept[NullPointerException](writeToString(Device(1, null, Nil, None)))
    }
    "tell the truth about the JSON standard" in {
      given strings: JsonValueCodec[String] = JsonCodecMaker.make
      given doubles: JsonValueCodec[Double] = JsonCodecMaker.make
      given ints: JsonValueCodec[Int] = JsonCodecMaker.make
      for (x <- Seq("\"\u0001\"", "\"\n\"", "\"\\x\"", "'x'", "\"\\ud800\"")) isParsed[String](x) shouldBe false
      for (x <- Seq("01", "1.", ".5", "+1", "1e", "NaN", "0x1", "-")) isParsed[Double](x) shouldBe false
      for (x <- Seq("0", "-0", "1.5e10", "1E-2", "1e+2")) isParsed[Double](x) shouldBe true
      isParsed[Int]("2147483648") shouldBe false
      isParsed[List[Int]]("[1,]")(using JsonCodecMaker.make) shouldBe false
      isParsed[Device]("""{"id":1,"model":"x",}""") shouldBe false
      isParsed[Device]("""{"id":1,"model":"x"} // comment""") shouldBe false
    }
    "tell the truth about binary numbers" in {
      given doubles: JsonValueCodec[Double] = JsonCodecMaker.make
      given floats: JsonValueCodec[Float] = JsonCodecMaker.make
      val r = new Random(1)
      (1 to 100000).foreach { _ =>
        val x = java.lang.Double.longBitsToDouble(r.nextLong())
        if (java.lang.Double.isFinite(x)) {
          val json = writeToString(x)
          readFromString[Double](json) shouldBe x
          digits(json) should be <= digits(new java.math.BigDecimal(x.toString).toString)
        }
        val y = java.lang.Float.intBitsToFloat(r.nextInt())
        if (java.lang.Float.isFinite(y)) readFromString[Float](writeToString(y)) shouldBe y
      }

      def digits(s: String): Int = new java.math.BigDecimal(s).stripTrailingZeros.precision

      // halves between two neighbours are rounded to the even one
      readFromString[Double]("9007199254740993") shouldBe 9007199254740992.0
      readFromString[Double]("9007199254740995") shouldBe 9007199254740996.0
      readFromString[Double]("9007199254740993.00000000000000000000000000000000000000001") shouldBe 9007199254740994.0
      readFromString[Float]("16777217") shouldBe 16777216.0f
      readFromString[Float]("16777217.00000000000000000000000000001") shouldBe 16777218.0f
    }
    "tell the truth about serialization of codecs and configurations" in {
      def copy[A](x: A): A = {
        val out = new ByteArrayOutputStream
        new ObjectOutputStream(out).writeObject(x)
        new ObjectInputStream(new ByteArrayInputStream(out.toByteArray)) {
          override def resolveClass(c: ObjectStreamClass): Class[?] = Class.forName(c.getName, false, getClass.getClassLoader)
        }.readObject.asInstanceOf[A]
      }

      val device = Device(1, "x", List("y"), Some("z"))
      readFromString[Device](writeToString(device)(using copy(devices)))(using copy(devices)) shouldBe device
      copy(ReaderConfig.withHexDumpSize(5)).hexDumpSize shouldBe 5
      copy(WriterConfig.withIndentionStep(2)).indentionStep shouldBe 2
    }
    "tell the truth about comparing with default values" in {
      writeToString(Values())(using JsonCodecMaker.make) shouldBe """{"a":{"x":1}}"""
    }
    "tell the truth about changes of classes" in { // how-tos/stable-json.md
      given old: JsonValueCodec[PatchOld] = JsonCodecMaker.make
      given changed: JsonValueCodec[PatchNew] = JsonCodecMaker.make
      readFromString[PatchNew]("""{"id":1}""") shouldBe PatchNew(1, 1, None, Nil)
      isParsed[PatchNew]("{}") shouldBe false
      readFromString[PatchOld]("""{"id":1,"removed":2}""") shouldBe PatchOld(1)
    }
    "tell the truth about empty bodies" in { // how-tos/web-frameworks.md, how-tos/errors-for-clients.md
      intercept[JsonReaderException](readFromArray[Device](Array(), shortErrors)).getMessage shouldBe "unexpected end of input, offset: 0x00000000"
      given options: JsonValueCodec[Option[Int]] = JsonCodecMaker.make
      readFromString[Option[Int]]("null") shouldBe None
      isParsed[Option[Int]]("") shouldBe false
    }
    "tell the truth about values in messages of errors" in { // how-tos/errors-for-clients.md
      given colors: JsonValueCodec[Color] = JsonCodecMaker.make
      intercept[JsonReaderException](readFromString[Color]("\"Secret\"", shortErrors)).getMessage should startWith("illegal enum value \"Secret\"")
      for (json <- Seq("""{"id":"secret"}""", """{"id":1}""", """{"id":1,"id":2}""", """{"id":1,"model":secret}""", "[]")) {
        val message = intercept[JsonReaderException](readFromString[Device](json, shortErrors)).getMessage
        message should not include "secret"
        message should not include "Device"
        message should not include "Int"
        message should not include "String"
      }
    }
    "tell the truth about the length of encoded bytes" in { // how-tos/binary-data.md
      val bytes = new Array[Byte](100000)
      new Random(1).nextBytes(bytes)
      val numbers = writeToArray(bytes)(using JsonCodecMaker.make).length
      numbers / (java.util.Base64.getEncoder.encode(bytes).length + 2.0) should (be > 2.65 and be < 2.8)
      numbers / (bytes.length * 2 + 2.0) should (be > 1.75 and be < 1.9) // Base16
    }
  }
}
