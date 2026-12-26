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

import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros.JsonCodecMaker._
import scala.collection.{immutable, mutable}

object ExplicitNullsLevel extends Enumeration {
  type ExplicitNullsLevel = Value
  val HIGH, LOW = Value
  val MEDIUM: Value = Value(5, "medium")
  var VAR: Value = Value(9, "VAR")
}

enum ExplicitNullsJavaEnum extends java.lang.Enum[ExplicitNullsJavaEnum]:
  case V0, V1, V2, V3, V4, V5, V6, V7, V8, V9

class JsonCodecMakerExplicitNullsSpec extends VerifyingSpec {
  import ExplicitNullsLevel._

  "JsonCodecMaker.make generate codecs which compile with explicit nulls and" should {
    "serialize and deserialize Scala enumerations by names and ids" in {
      verifySerDeser(make[List[ExplicitNullsLevel]], List(HIGH, LOW, MEDIUM, VAR), """["HIGH","LOW","medium","VAR"]""")
      verifySerDeser(make[List[ExplicitNullsLevel]](CodecMakerConfig.withUseScalaEnumValueId(true)),
        List(HIGH, LOW, MEDIUM, VAR), """[0,1,5,9]""")
      verifySerDeser(make[Map[ExplicitNullsLevel, Int]], Map(HIGH -> 0, MEDIUM -> 5, VAR -> 9),
        """{"HIGH":0,"medium":5,"VAR":9}""")
      verifySerDeser(make[Map[ExplicitNullsLevel, Int]](CodecMakerConfig.withUseScalaEnumValueId(true)),
        Map(HIGH -> 0, MEDIUM -> 5, VAR -> 9), """{"0":0,"5":5,"9":9}""")
    }
    "serialize and deserialize Java enums with more than 8 values" in {
      verifySerDeser(make[List[ExplicitNullsJavaEnum]], ExplicitNullsJavaEnum.values.toList,
        ExplicitNullsJavaEnum.values.map(x => s"\"$x\"").mkString("[", ",", "]"))
      val codecOfMap = make[Map[ExplicitNullsJavaEnum, Int]]
      verifySerDeser(codecOfMap, Map(ExplicitNullsJavaEnum.V9 -> 9), """{"V9":9}""")
      verifyDeser(codecOfMap, ExplicitNullsJavaEnum.values.map(x => (x, x.ordinal)).toMap,
        ExplicitNullsJavaEnum.values.map(x => s"\"$x\":${x.ordinal}").mkString("{", ",", "}"))
    }
    "deserialize arrays" in {
      readFromString("[true,false]")(using make[Array[Boolean]]) shouldBe Array(true, false)
      readFromString("[1,2]")(using make[Array[Byte]]) shouldBe Array[Byte](1, 2)
      readFromString("[1,2]")(using make[Array[Short]]) shouldBe Array[Short](1, 2)
      readFromString("[1,2]")(using make[Array[Int]]) shouldBe Array(1, 2)
      readFromString("[1,2]")(using make[Array[Long]]) shouldBe Array(1L, 2L)
      readFromString("[1.5,2.5]")(using make[Array[Float]]) shouldBe Array(1.5f, 2.5f)
      readFromString("[1.5,2.5]")(using make[Array[Double]]) shouldBe Array(1.5, 2.5)
      readFromString("""["V","W"]""")(using make[Array[Char]]) shouldBe Array('V', 'W')
      readFromString("""["VVV","WWW"]""")(using make[Array[String]]) shouldBe Array("VVV", "WWW")
    }
    "deserialize integers with decimal notation" in {
      verifyDeser(make[List[Int]](CodecMakerConfig.withAllowDecimalNotationForIntegers(true)), List(1, 20), "[1.0,2e1]")
      verifyDeser(make[List[BigInt]](CodecMakerConfig.withAllowDecimalNotationForIntegers(true)), List(BigInt(1), BigInt(20)),
        "[1.0,2e1]")
      verifySerDeser(makeCirceLike[List[Long]], List(1L, 2L), "[1,2]")
    }
    "serialize and deserialize int and long maps with more than 16 entries" in {
      val intMap = immutable.IntMap((0 until 20).map(i => (i, i.toString))*)
      val longMap = immutable.LongMap((0 until 20).map(i => (i.toLong, i.toString))*)
      val mutableLongMap = mutable.LongMap((0 until 20).map(i => (i.toLong, i.toString))*)
      val json = (0 until 20).map(i => s""""$i":"$i"""").mkString("{", ",", "}")
      val jsonArray = (0 until 20).map(i => s"""[$i,"$i"]""").mkString("[", ",", "]")
      verifyDeser(make[immutable.IntMap[String]], intMap, json)
      verifyDeser(make[immutable.LongMap[String]], longMap, json)
      verifyDeser(make[mutable.LongMap[String]], mutableLongMap, json)
      verifyDeser(make[immutable.IntMap[String]](CodecMakerConfig.withMapAsArray(true)), intMap, jsonArray)
      verifyDeser(make[immutable.LongMap[String]](CodecMakerConfig.withMapAsArray(true)), longMap, jsonArray)
      verifyDeser(make[mutable.LongMap[String]](CodecMakerConfig.withMapAsArray(true)), mutableLongMap, jsonArray)
      verifySerDeser(make[immutable.IntMap[String]], immutable.IntMap(1 -> "1"), """{"1":"1"}""")
      verifySerDeser(make[immutable.LongMap[String]](CodecMakerConfig.withMapAsArray(true)), immutable.LongMap(1L -> "1"),
        """[[1,"1"]]""")
    }
  }
}
