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
import scala.annotation.tailrec
import scala.collection.immutable.{BitSet, IntMap, LongMap}

case class WideClass(
  field0: Int = 0, field1: String = "", field2: Option[Long] = _root_.scala.None, field3: Boolean = false,
  field4: Int = 0, field5: String = "", field6: Option[Long] = _root_.scala.None, field7: Boolean = false,
  field8: Int = 0, field9: String = "", field10: Option[Long] = _root_.scala.None, field11: Boolean = false,
  field12: Int = 0, field13: String = "", field14: Option[Long] = _root_.scala.None, field15: Boolean = false,
  field16: Int = 0, field17: String = "", field18: Option[Long] = _root_.scala.None, field19: Boolean = false,
  field20: Int = 0, field21: String = "", field22: Option[Long] = _root_.scala.None, field23: Boolean = false,
  field24: Int = 0, field25: String = "", field26: Option[Long] = _root_.scala.None, field27: Boolean = false,
  field28: Int = 0, field29: String = "", field30: Option[Long] = _root_.scala.None, field31: Boolean = false,
  field32: Int = 0, field33: String = "", field34: Option[Long] = _root_.scala.None, field35: Boolean = false,
  field36: Int = 0, field37: String = "", field38: Option[Long] = _root_.scala.None, field39: Boolean = false,
  field40: Int = 0, field41: String = "", field42: Option[Long] = _root_.scala.None, field43: Boolean = false,
  field44: Int = 0, field45: String = "", field46: Option[Long] = _root_.scala.None, field47: Boolean = false,
  field48: Int = 0, field49: String = "", field50: Option[Long] = _root_.scala.None, field51: Boolean = false,
  field52: Int = 0, field53: String = "", field54: Option[Long] = _root_.scala.None, field55: Boolean = false,
  field56: Int = 0, field57: String = "", field58: Option[Long] = _root_.scala.None, field59: Boolean = false,
  field60: Int = 0, field61: String = "", field62: Option[Long] = _root_.scala.None, field63: Boolean = false,
  field64: Int = 0, field65: String = "", field66: Option[Long] = _root_.scala.None, field67: Boolean = false,
  field68: Int = 0, field69: String = "", field70: Option[Long] = _root_.scala.None, field71: Boolean = false,
  field72: Int = 0, field73: String = "", field74: Option[Long] = _root_.scala.None, field75: Boolean = false,
  field76: Int = 0, field77: String = "", field78: Option[Long] = _root_.scala.None, field79: Boolean = false,
  field80: Int = 0, field81: String = "", field82: Option[Long] = _root_.scala.None, field83: Boolean = false,
  field84: Int = 0, field85: String = "", field86: Option[Long] = _root_.scala.None, field87: Boolean = false,
  field88: Int = 0, field89: String = "", field90: Option[Long] = _root_.scala.None, field91: Boolean = false,
  field92: Int = 0, field93: String = "", field94: Option[Long] = _root_.scala.None, field95: Boolean = false,
  field96: Int = 0, field97: String = "", field98: Option[Long] = _root_.scala.None, field99: Boolean = false,
  field100: Int = 0, field101: String = "", field102: Option[Long] = _root_.scala.None, field103: Boolean = false,
  field104: Int = 0, field105: String = "", field106: Option[Long] = _root_.scala.None, field107: Boolean = false,
  field108: Int = 0, field109: String = "", field110: Option[Long] = _root_.scala.None, field111: Boolean = false,
  field112: Int = 0, field113: String = "", field114: Option[Long] = _root_.scala.None, field115: Boolean = false,
  field116: Int = 0, field117: String = "", field118: Option[Long] = _root_.scala.None, field119: Boolean = false,
  field120: Int = 0, field121: String = "", field122: Option[Long] = _root_.scala.None, field123: Boolean = false,
  field124: Int = 0, field125: String = "", field126: Option[Long] = _root_.scala.None, field127: Boolean = false,
  field128: Int = 0, field129: String = "", field130: Option[Long] = _root_.scala.None, field131: Boolean = false,
  field132: Int = 0, field133: String = "", field134: Option[Long] = _root_.scala.None, field135: Boolean = false,
  field136: Int = 0, field137: String = "", field138: Option[Long] = _root_.scala.None, field139: Boolean = false,
  field140: Int = 0, field141: String = "", field142: Option[Long] = _root_.scala.None, field143: Boolean = false)

case class ArrayDefaults(xs: Array[Array[Int]] = _root_.scala.Array(_root_.scala.Array(1)))

object CodecsUsedOnInit {
  val jsons: List[String] = List("""{"x":1,"xs":[]}""", "[[1],[2]]", """{"1":"a","2":"b"}""", """{"1":"a","2":"b"}""",
    """{"a":[1]}""", "[1,2]", """["HIGH","LOW"]""", """["MAY","JUNE"]""", """{"xs":[[2]]}""")
  val codecOfClass: JsonValueCodec[ClassUsedOnInit] = make
  val codecOfLists: JsonValueCodec[List[Vector[Int]]] = make
  val codecOfIntMap: JsonValueCodec[IntMap[String]] = make
  val codecOfLongMap: JsonValueCodec[LongMap[String]] = make
  val codecOfMap: JsonValueCodec[Map[String, Array[Int]]] = make
  val codecOfBitSet: JsonValueCodec[BitSet] = make
  val codecOfScalaEnums: JsonValueCodec[List[LevelUsedOnInit.Value]] = make
  val codecOfJavaEnums: JsonValueCodec[List[java.time.Month]] = make
  val codecOfArrayDefaults: JsonValueCodec[ArrayDefaults] = make
  val serializedOnInit: List[Option[String]] = List[JsonValueCodec[_]](codecOfClass, codecOfLists, codecOfIntMap, codecOfLongMap,
    codecOfMap, codecOfBitSet, codecOfScalaEnums, codecOfJavaEnums, codecOfArrayDefaults).zip(jsons).map {
    case (codec, json) => TestUtils.readAndWriteInOtherThread(codec, json)
  }
}

case class ClassUsedOnInit(x: Int, xs: List[Int])

object LevelUsedOnInit extends Enumeration {
  val HIGH, LOW = Value
}

object WideClassCodec {
  val codec: JsonValueCodec[WideClass] = make
  val parsedOnInit: Option[WideClass] = TestUtils.readInOtherThread(codec, """{"field143":true,"field0":1}""")
}

class JsonCodecMakerJVMSpec extends VerifyingSpec {
  import com.github.plokhotnyuk.jsoniter_scala.macros.NamespacePollutions._

  "JsonCodecMaker.make generate codecs which" should {
    "serialize and deserialize JVM-only collection types" in {
      verifySerDeser(make[_root_.scala.collection.concurrent.TrieMap[String, Int]],
        _root_.scala.collection.concurrent.TrieMap[String, Int]("WWW" -> 1, "VVV" -> 2),
        """{"WWW":1,"VVV":2}""")
      verifySerDeser(make[_root_.scala.collection.mutable.WeakHashMap[String, Int]],
        _root_.scala.collection.mutable.WeakHashMap[String, Int]("WWW" -> 1, "VVV" -> 2),
        """{"WWW":1,"VVV":2}""")
    }
    "serialize and deserialize Java enumerations with more than 8 values" in {
      val months = _root_.java.time.Month.values.toList
      verifySerDeser(make[List[_root_.java.time.Month]], months, months.map(_.name).mkString("[\"", "\",\"", "\"]"))
      verifySerDeser(make[List[_root_.java.time.Month]](CodecMakerConfig.withJavaEnumValueNameMapper(JsonCodecMaker.enforce_snake_case)),
        months, months.map(_.name.toLowerCase).mkString("[\"", "\",\"", "\"]"))
      verifySerDeser(make[Map[_root_.java.time.Month, Int]], Map(_root_.java.time.Month.DECEMBER -> 12), """{"DECEMBER":12}""")
      verifySerDeser(make[Map[_root_.java.time.Month, Int]](CodecMakerConfig.withJavaEnumValueNameMapper(JsonCodecMaker.enforce_snake_case)),
        Map(_root_.java.time.Month.DECEMBER -> 12), """{"december":12}""")
    }
    "generate codecs which can be used by other threads during initialization of objects that define them" in {
      LevelUsedOnInit.HIGH // is initialized before using by other threads
      CodecsUsedOnInit.serializedOnInit shouldBe
        CodecsUsedOnInit.jsons.updated(0, """{"x":1}""").map(x => _root_.scala.Some(x))
    }
    "serialize and deserialize case classes with more than 64 fields by methods which are small enough for JIT compilers" in {
      val codec = make[WideClass]
      val obj = WideClass(field0 = 1, field1 = "VVV", field64 = 2, field142 = _root_.scala.Some(3L), field143 = true)
      verifySerDeser(codec, obj, """{"field0":1,"field1":"VVV","field64":2,"field142":3,"field143":true}""")
      verifyDeser(codec, obj,
        """{"field143":true,"x":[],"field142":3,""" + "\"\\u0066ield64\"" + """:2,"field1":"VVV","field144":0,"field0":1}""")
      verifyDeserError(codec, """{"field143":true,"field0":1,"field143":true}""", "duplicated field \"field143\"")
      WideClassCodec.parsedOnInit shouldBe _root_.scala.Some(WideClass(field0 = 1, field143 = true))
      val (methodName, size) = TestUtils.maxMethodSize(codec.getClass)
      assert(size <= 8000, s"size of '$methodName' exceeds the HotSpot's limit for JIT compilation") // see `-XX:-DontCompileHugeMethods`
    }
    "serialize and deserialize recursive structures with an implicit codec using a minimal thread stack" in {
      case class Nested(n: Option[Nested] = _root_.scala.None)

      @tailrec
      def construct(d: Int = 1000000, n: Nested = Nested()): Nested =
        if (d <= 0) n
        else construct(d - 1, Nested(_root_.scala.Some(n)))

      implicit val codecOfNestedStructs: JsonValueCodec[Nested] = make(CodecMakerConfig.withAllowRecursiveTypes(true))
      val json = "{" + "\"n\":{" * 1000000 + "}" * 1000000 + "}"
      val readStackTrace = TestUtils.assertStackOverflow(readFromString[Nested](json))
      assert(readStackTrace.contains("d0"))
      assert(!readStackTrace.contains("d2"))
      assert(!readStackTrace.contains("decodeValue"))
      val writeStackTrace = TestUtils.assertStackOverflow(writeToString[Nested](construct()))
      assert(writeStackTrace.contains("e1"))
      assert(!writeStackTrace.contains("e3"))
      assert(!writeStackTrace.contains("encodeValue"))
    }
  }
}
