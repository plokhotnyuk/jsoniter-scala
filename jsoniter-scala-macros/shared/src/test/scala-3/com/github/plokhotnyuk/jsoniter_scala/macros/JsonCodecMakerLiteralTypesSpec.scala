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

package com.github.plokhotnyuk.jsoniter_scala.macros

import com.github.plokhotnyuk.jsoniter_scala.macros.JsonCodecMaker.make

case class LiteralTypes(s: "VVV", b: true, c: '1', i: 2, l: 3L, f: 4.0f, d: 5.0)

type Hue = "red" | "green" | "blue"

type Digit = 0 | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9

type Weekday = "Monday" | "Tuesday" | "Wednesday" | "Thursday" | "Friday"

type Day = Weekday | "Saturday" | "Sunday" | "\u041d\u0435\u0434\u0456\u043b\u044f" | "AaAa" | "BBBB"

opaque type Grade = "low" | "high"

object Grade {
  def apply(x: "low" | "high"): Grade = x
}

case class LiteralUnions(c: Hue, d: Digit, day: Day, l: Grade, o: Option[Hue], @stringified s: Digit, w: Hue = "red")

case class LiteralAnyVal(v: 7) extends AnyVal

case class LiteralArrayDefaults(i: Array[1] = Array[1](1), s: Array["VVV"] = Array["VVV"]("VVV"))

case class LiteralUnionArrayDefaults(i: Array[Digit] = Array[Digit](1, 2), s: Array[Hue] = Array[Hue]("red"), b: Array[true | false] = Array[true | false](true),
                                     d: Array[5.5 | 6.5] = Array[5.5 | 6.5](5.5), a: Array[Array[1L | 2L]] = Array(Array[1L | 2L](1L)))

class JsonCodecMakerLiteralTypesSpec extends VerifyingSpec {
  "JsonCodecMaker.make generate codecs which" should {
    "serialize and deserialize case class with literal types" in {
      verifySerDeser(make[LiteralTypes], LiteralTypes("VVV", true, '1', 2, 3L, 4.0f, 5.0),
        """{"s":"VVV","b":true,"c":"1","i":2,"l":3,"f":4.0,"d":5.0}""")
    }
    "serialize and deserialize any val with a literal type" in {
      verifySerDeser(make[LiteralAnyVal], LiteralAnyVal(7), "7")
    }
    "serialize and deserialize top-level literal types" in {
      verifySerDeser(make["VVV"], "VVV", "\"VVV\"")
      verifySerDeser(make[true], true, "true")
      verifySerDeser(make['1'], '1', "\"1\"")
      verifySerDeser(make[2], 2, "2")
      verifySerDeser(make[3L], 3L, "3")
      verifySerDeser(make[4.0f], 4.0f, "4.0")
      verifySerDeser(make[5.0], 5.0, "5.0")
    }
    "serialize and deserialize unions of literal types" in {
      verifySerDeser(make[Hue], "green", "\"green\"")
      verifySerDeser(make[Digit], 7, "7")
      verifySerDeser(make[true | false], false, "false")
      verifySerDeser(make['1' | '2'], '2', "\"2\"")
      verifySerDeser(make[3L | 4L], 4L, "4")
      verifySerDeser(make[4.5f | 5.5f], 5.5f, "5.5")
      verifySerDeser(make[5.5 | 6.5], 6.5, "6.5")
      verifySerDeser(make[List[Day]], List[Day]("Monday", "Sunday", "AaAa", "BBBB", "\u041d\u0435\u0434\u0456\u043b\u044f"),
        "[\"Monday\",\"Sunday\",\"AaAa\",\"BBBB\",\"\u041d\u0435\u0434\u0456\u043b\u044f\"]")
      verifySerDeser(make[Array[Hue]], Array[Hue]("red", "blue"), "[\"red\",\"blue\"]")
      verifySerDeser(make[Array[Digit]], Array[Digit](1, 2), "[1,2]")
      verifySerDeser(make[LiteralUnions], LiteralUnions("red", 1, "Friday", Grade("high"), Some("blue"), 2, "green"),
        """{"c":"red","d":1,"day":"Friday","l":"high","o":"blue","s":"2","w":"green"}""")
      verifySerDeser(make[LiteralUnions], LiteralUnions("red", 1, "Friday", Grade("low"), None, 2),
        """{"c":"red","d":1,"day":"Friday","l":"low","s":"2"}""")
      verifySer(make[LiteralUnionArrayDefaults], LiteralUnionArrayDefaults(), "{}")
      verifySer(make[LiteralUnionArrayDefaults], LiteralUnionArrayDefaults(Array[Digit](1, 3), Array[Hue]("blue"), Array[true | false](false),
        Array[5.5 | 6.5](6.5), Array(Array[1L | 2L](2L))), """{"i":[1,3],"s":["blue"],"b":[false],"d":[6.5],"a":[[2]]}""")
      verifyDeser(make[LiteralUnions], LiteralUnions("red", 1, "Friday", Grade("low"), None, 2),
        """{"c":"\u0072ed","d":1,"day":"Friday","l":"low","o":null,"s":"2","w":null}""")
    }
    "serialize and deserialize arrays of literal types" in {
      verifySerDeser(make[Array[1]], Array.fill[1](18)(1), List.fill(18)("1").mkString("[", ",", "]"))
      verifySerDeser(make[Array[2L]], Array.fill[2L](18)(2L), List.fill(18)("2").mkString("[", ",", "]"))
      verifySerDeser(make[Array[true]], Array.fill[true](18)(true), List.fill(18)("true").mkString("[", ",", "]"))
      verifySerDeser(make[Array[4.0f]], Array.fill[4.0f](18)(4.0f), List.fill(18)("4.0").mkString("[", ",", "]"))
      verifySerDeser(make[Array[5.0]], Array.fill[5.0](18)(5.0), List.fill(18)("5.0").mkString("[", ",", "]"))
      verifySerDeser(make[Array['1']], Array.fill['1'](18)('1'), List.fill(18)(""""1"""").mkString("[", ",", "]"))
      verifySerDeser(make[Array["VVV"]], Array.fill["VVV"](18)("VVV"), List.fill(18)(""""VVV"""").mkString("[", ",", "]"))
      verifySerDeser(make[_root_.scala.collection.mutable.ArraySeq[1]], _root_.scala.collection.mutable.ArraySeq.fill[1](18)(1), List.fill(18)("1").mkString("[", ",", "]"))
      verifySerDeser(make[_root_.scala.collection.immutable.ArraySeq[1]], _root_.scala.collection.immutable.ArraySeq.fill[1](18)(1), List.fill(18)("1").mkString("[", ",", "]"))
      verifySer(make[LiteralArrayDefaults], LiteralArrayDefaults(), "{}")
      verifySer(make[LiteralArrayDefaults], LiteralArrayDefaults(Array[1](1, 1), Array["VVV"]()), """{"i":[1,1]}""")
    }
    "serialize and deserialize stringifeid top-level literal types" in {
      verifySerDeser(make["VVV"](CodecMakerConfig.withIsStringified(true)), "VVV", "\"VVV\"")
      verifySerDeser(make[true](CodecMakerConfig.withIsStringified(true)), true, "\"true\"")
      verifySerDeser(make['1'](CodecMakerConfig.withIsStringified(true)), '1', "\"1\"")
      verifySerDeser(make[2](CodecMakerConfig.withIsStringified(true)), 2, "\"2\"")
      verifySerDeser(make[3L](CodecMakerConfig.withIsStringified(true)), 3L, "\"3\"")
      verifySerDeser(make[4.0f](CodecMakerConfig.withIsStringified(true)), 4.0f, "\"4.0\"")
      verifySerDeser(make[5.0](CodecMakerConfig.withIsStringified(true)), 5.0, "\"5.0\"")
      verifySerDeser(make[Digit](CodecMakerConfig.withIsStringified(true)), 7, "\"7\"")
      verifySerDeser(make[true | false](CodecMakerConfig.withIsStringified(true)), true, "\"true\"")
    }
    "deserialize integer literal types from JSON numbers with fractions or exponents when the allowDecimalNotationForIntegers flag is on" in {
      verifyDeser(make[2](CodecMakerConfig.withAllowDecimalNotationForIntegers(true)), 2, "2.0")
      verifyDeser(make[3L](CodecMakerConfig.withAllowDecimalNotationForIntegers(true)), 3L, "3e0")
      verifyDeser(make[2](CodecMakerConfig.withAllowDecimalNotationForIntegers(true).withAllowStringifiedNumbers(true)), 2, "\"20e-1\"")
    }
    "throw parse exception with expected value in case of illegal input" in {
      verifyDeserError(make["VVV"], "\"XXX\"", "expected value: \"VVV\", offset: 0x00000004")
      verifyDeserError(make["VVV"], "\"VV\"", "expected value: \"VVV\", offset: 0x00000003")
      verifyDeserError(make["VVV"], "\"VVVV\"", "expected value: \"VVV\", offset: 0x00000005")
      verifyDeserError(make["VVV"], "null", "expected '\"', offset: 0x00000000")
      verifyDeser(make["VVV"], "VVV", "\"\\u0056VV\"")
      verifyDeser(make["ВВВ"], "ВВВ", "\"ВВВ\"")
      verifyDeserError(make[true], "false", "expected value: true, offset: 0x00000004")
      verifyDeserError(make['1'], "\"0\"", "expected value: \"1\", offset: 0x00000002")
      verifyDeserError(make[2], "0", "expected value: 2, offset: 0x00000000")
      verifyDeserError(make[3L], "0", "expected value: 3, offset: 0x00000000")
      verifyDeserError(make[4.0f], "0.0", "expected value: 4.0, offset: 0x00000002")
      verifyDeserError(make[5.0], "0.0", "expected value: 5.0, offset: 0x00000002")
      verifyDeserError(make[Hue], "\"pink\"", "illegal enum value \"pink\", offset: 0x00000005")
      verifyDeserError(make[Hue], "null", "expected '\"', offset: 0x00000000")
      verifyDeserError(make[Day], "\"C#Aa\"", "illegal enum value \"C#Aa\", offset: 0x00000005")
      verifyDeserError(make[1 | 2], "[3]", "illegal number, offset: 0x00000000")
      verifyDeserError(make[List[1 | 2]], "[3]", "illegal enum value \"3\", offset: 0x00000001")
    }
    "serialize and deserialize literal types as keys" in {
      verifySerDeser(make[Map["VVV", Int]], Map["VVV", Int](("VVV", 0)), "{\"VVV\":0}")
      verifySerDeser(make[Map[true, Int]], Map[true, Int]((true, 0)), "{\"true\":0}")
      verifySerDeser(make[Map['1', Int]], Map['1', Int](('1', 0)), "{\"1\":0}")
      verifySerDeser(make[Map[2, Int]], Map[2, Int]((2, 0)), "{\"2\":0}")
      verifySerDeser(make[Map[3L, Int]], Map[3L, Int]((3L, 0)), "{\"3\":0}")
      verifySerDeser(make[Map[4.0f, Int]], Map[4.0f, Int]((4.0f, 0)), "{\"4.0\":0}")
      verifySerDeser(make[Map[5.0, Int]], Map[5.0, Int]((5.0, 0)), "{\"5.0\":0}")
      verifySerDeser(make[Map[Hue, Int]], Map[Hue, Int]("red" -> 1, "blue" -> 2), "{\"red\":1,\"blue\":2}")
      verifySerDeser(make[Map[Digit, Int]], Map[Digit, Int](1 -> 1, 9 -> 2), "{\"1\":1,\"9\":2}")
      verifySerDeser(make[Map[true | false, Int]], Map[true | false, Int](true -> 1, false -> 2), "{\"true\":1,\"false\":2}")
      verifySerDeser(make[Map['1' | '2', Int]], Map['1' | '2', Int]('2' -> 1), "{\"2\":1}")
      verifySerDeser(make[Map[3L | 4L, Int]], Map[3L | 4L, Int](4L -> 1), "{\"4\":1}")
      verifySerDeser(make[Map[4.5f | 5.5f, Int]], Map[4.5f | 5.5f, Int](5.5f -> 1), "{\"5.5\":1}")
      verifySerDeser(make[Map[5.5 | 6.5, Int]], Map[5.5 | 6.5, Int](6.5 -> 1), "{\"6.5\":1}")
    }
    "throw parse exception with expected key in case of illegal input" in {
      verifyDeserError(make[Map["VVV", Int]], "{\"XXX\":0}", "expected key: \"VVV\", offset: 0x00000006")
      verifyDeserError(make[Map["VVV", Int]], "{\"VV\":0}", "expected key: \"VVV\", offset: 0x00000005")
      verifyDeserError(make[Map["VVV", Int]], "{\"VVVV\":0}", "expected key: \"VVV\", offset: 0x00000007")
      verifyDeserError(make[Map["ВВВ", Int]], "{\"XXX\":0}", "expected key: \"ВВВ\", offset: 0x00000006")
      verifyDeser(make[Map["VVV", Int]], Map["VVV", Int](("VVV", 0)), "{\"\\u0056VV\":0}")
      verifyDeser(make[Map["ВВВ", Int]], Map["ВВВ", Int](("ВВВ", 0)), "{\"ВВВ\":0}")
      verifyDeserError(make[Map[true, Int]], "{\"false\":0}", "expected key: \"true\", offset: 0x00000008")
      verifyDeserError(make[Map['1', Int]], "{\"0\":0}", "expected key: \"1\", offset: 0x00000004")
      verifyDeserError(make[Map[2, Int]], "{\"0\":0}", "expected key: \"2\", offset: 0x00000004")
      verifyDeserError(make[Map[3L, Int]], "{\"0\":0}", "expected key: \"3\", offset: 0x00000004")
      verifyDeserError(make[Map[4.0f, Int]], "{\"0.0\":0}", "expected key: \"4.0\", offset: 0x00000006")
      verifyDeserError(make[Map[5.0, Int]], "{\"0.0\":0}", "expected key: \"5.0\", offset: 0x00000006")
      verifyDeserError(make[Map[Hue, Int]], "{\"pink\":0}", "illegal enum value \"pink\", offset: 0x00000007")
      verifyDeserError(make[Map[1 | 2, Int]], "{\"3\":0}", "illegal enum value \"3\", offset: 0x00000004")
      verifyDeserError(make[Map['1' | '2', Int]], "{\"3\":0}", "illegal enum value \"3\", offset: 0x00000004")
      verifyDeserError(make[Map[5.5 | 6.5, Int]], "{\"7.5\":0}", "illegal enum value \"7.5\", offset: 0x00000006")
    }
  }
}