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
    "serialize and deserialize unions of supported types with null" in {
      verifySerDeser(make[NullableProperties], NullableProperties(null, null, null, null, null, null),
        """{"s":null,"i":null,"d":null,"l":null,"c":null,"u":null}""")
      verifySerDeser(make[NullableProperties], NullableProperties("VVV", 1, BigDecimal(2), Nil, NullableItem(null), "a"),
        """{"s":"VVV","i":1,"d":2,"l":[],"c":{"x":null},"u":"a"}""")
      verifySerDeser(make[NullableProperties](CodecMakerConfig.withTransientNull(true)),
        NullableProperties(null, null, null, List(1), NullableItem(null), null), """{"l":[1],"c":{}}""")
      verifyDeser(make[NullableProperties], NullableProperties(null, null, null, null, null, null), "{}")
      verifySerDeser(make[NullableDefaults], NullableDefaults(null, null, null), """{"s":null,"i":null,"l":null}""")
      verifySerDeser(make[NullableDefaults], NullableDefaults("VVV", 1, List(1)), "{}")
      verifySerDeser(make[NullableDependentDefaults], new NullableDependentDefaults("a")(null, null), """{"a":"a","b":null,"c":null}""")
      verifySerDeser(make[NullableDependentDefaults], new NullableDependentDefaults("a")(), """{"a":"a"}""")
      verifySerDeser(make[List[String | Null]], List("VVV", null), """["VVV",null]""")
      verifySerDeser(make[Map[String, Int | Null]], Map("a" -> 1, "b" -> null), """{"a":1,"b":null}""")
      verifyDeser(make[Int | Null], null, "null")
      verifyDeserError(make[Int | Null], "nul", "unexpected end of input")
      verifyDeserError(make[Int | Null], "nuts", "expected value or null")
      verifyDeserError(make[Int | Null], "\"1\"", "illegal number")
      verifySerDeser({
        given JsonValueCodec[String] = new JsonValueCodec[String]:
          def decodeValue(in: JsonReader, default: String): String = in.readString(default).toLowerCase
          def encodeValue(x: String, out: JsonWriter): Unit = out.writeVal(x.toUpperCase)
          def nullValue: String = null.asInstanceOf[String]
        make[List[String | Null]]
      }, List("vvv", null), """["VVV",null]""")
      verifySerDeser(make[NullableAliases], NullableAliases(null, "b"), """{"s":null,"l":"b"}""")
      verifySerDeser(make[NullableAliases], NullableAliases("VVV", null), """{"s":"VVV","l":null}""")
      verifyDeser(make[NullableOpaque], NullableOpaque(NullableTypes.opaqueStringOrNull(null)), "{}")
      verifySerDeser(make[NullableOpaque](CodecMakerConfig.withTransientNull(true)),
        NullableOpaque(NullableTypes.opaqueStringOrNull(null)), "{}")
      verifySer(make[NullableArrayDefaults], NullableArrayDefaults(), "{}")
      verifySer(make[NullableArrayDefaults], NullableArrayDefaults(Array(3), null, Array[Int | Null](null), Array[Array[Int] | Null](null)),
        """{"a":[3],"ia":null,"as":[null],"aa":[null]}""")
      verifySerDeser({
        given JsonValueCodec[Option[Int] | Null] = new JsonValueCodec[Option[Int] | Null]:
          def decodeValue(in: JsonReader, default: Option[Int] | Null): Option[Int] | Null =
            if (in.isNextToken('n')) {
              in.readNullOrError((), "expected value or null")
              null
            } else {
              in.rollbackToken()
              Some(in.readInt()).filter(_ >= 0)
            }
          def encodeValue(x: Option[Int] | Null, out: JsonWriter): Unit =
            if (x == null) out.writeNull()
            else out.writeVal(x.asInstanceOf[Option[Int]].getOrElse(-1))
          def nullValue: Option[Int] | Null = null
        make[List[Option[Int] | Null]]
      }, List(None, null, Some(1)), "[-1,null,1]")
      readFromString("[1,null,2]")(using make[Array[Int | Null]]) shouldBe Array[Int | Null](1, null, 2)
      readFromString("""["VVV",null]""")(using make[Array[String | Null]]) shouldBe Array[String | Null]("VVV", null)
      readFromString("""[1,null]""")(using make[Array[DefaultItem | Null]](CodecMakerConfig.withInlineOneValueClasses(true))) shouldBe
        Array[DefaultItem | Null](DefaultItem(1), null)
      verifySerDeser({
        given JsonValueCodec[Int] = new JsonValueCodec[Int]:
          def decodeValue(in: JsonReader, default: Int): Int = in.readStringAsInt()
          def encodeValue(x: Int, out: JsonWriter): Unit = out.writeValAsString(x)
          def nullValue: Int = 0
        make[Int | Null]
      }, 1, "\"1\"")
      verifySerDeser({
        given JsonValueCodec[List[String]] = make[List[String]]
        make[NullableItems]
      }, NullableItems(List("VVV", null)), """{"xs":["VVV",null]}""")
      verifyDeserError({
        given JsonValueCodec[NullableItem | Null] = make[NullableItem | Null]
        make[NonNullableItem]
      }, """{"x":null}""", "expected '{'")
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
