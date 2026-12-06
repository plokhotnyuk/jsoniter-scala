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

import scala.language.experimental.separationChecking
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros.JsonCodecMaker._
import scala.collection.immutable

enum SeparationCheckingColor:
  case Red, Green, Blue

sealed trait SeparationCheckingAdt

case class SeparationCheckingLeaf1(i: Int) extends SeparationCheckingAdt

case class SeparationCheckingLeaf2(s: String) extends SeparationCheckingAdt

case object SeparationCheckingLeaf3 extends SeparationCheckingAdt

object SeparationCheckingLevel extends Enumeration {
  type SeparationCheckingLevel = Value
  val HIGH, LOW = Value
  val MEDIUM: Value = Value(5, "medium")
}

enum SeparationCheckingJavaEnum extends java.lang.Enum[SeparationCheckingJavaEnum]:
  case V0, V1, V2, V3, V4, V5, V6, V7, V8, V9

case class SeparationCheckingIArrays(is: IArray[Int], ss: IArray[String] = IArray("VVV"))

case class SeparationCheckingState(count: Int, name: String, color: SeparationCheckingColor, adt: SeparationCheckingAdt,
                                   bd: BigDecimal = BigDecimal(2))

object SeparationCheckingCodecs {
  val stateCodec: JsonValueCodec[SeparationCheckingState] = make
  val bdCodec: JsonValueCodec[BigDecimal] = make(CodecMakerConfig.withBigDecimalPrecision(20))
  val adtCodec: JsonValueCodec[SeparationCheckingAdt] = make(CodecMakerConfig.withDiscriminatorFieldName(None))
  val levelsCodec: JsonValueCodec[List[SeparationCheckingLevel.SeparationCheckingLevel]] = make
  val levelsByIdCodec: JsonValueCodec[List[SeparationCheckingLevel.SeparationCheckingLevel]] =
    make(CodecMakerConfig.withUseScalaEnumValueId(true))
  val levelMapCodec: JsonValueCodec[Map[SeparationCheckingLevel.SeparationCheckingLevel, Int]] = make
  val levelByIdMapCodec: JsonValueCodec[Map[SeparationCheckingLevel.SeparationCheckingLevel, Int]] =
    make(CodecMakerConfig.withUseScalaEnumValueId(true))
  val javaEnumsCodec: JsonValueCodec[List[SeparationCheckingJavaEnum]] = make
  val javaEnumMapCodec: JsonValueCodec[Map[SeparationCheckingJavaEnum, Int]] = make
  val iArraysCodec: JsonValueCodec[SeparationCheckingIArrays] = make
  val iArrayCodec: JsonValueCodec[IArray[IArray[String]]] = make
  val arraySeqCodec: JsonValueCodec[immutable.ArraySeq[String]] = make
  val vectorCodec: JsonValueCodec[Vector[Int]] = make
  val bitSetCodec: JsonValueCodec[immutable.BitSet] = make
  val intMapCodec: JsonValueCodec[immutable.IntMap[String]] = make
  val intMapAsArrayCodec: JsonValueCodec[immutable.IntMap[String]] = make(CodecMakerConfig.withMapAsArray(true))
  val longMapCodec: JsonValueCodec[immutable.LongMap[String]] = make
  val longMapAsArrayCodec: JsonValueCodec[immutable.LongMap[String]] = make(CodecMakerConfig.withMapAsArray(true))
}

class JsonCodecMakerSeparationCheckingSpec extends VerifyingSpec {
  import SeparationCheckingCodecs._

  "JsonCodecMaker.make generate codecs which" should {
    "pass separation checking of Scala 3" in {
      verifySerDeser(bdCodec, BigDecimal("1.5"), "1.5")
      verifySerDeser(adtCodec, SeparationCheckingLeaf2("VVV"), """{"SeparationCheckingLeaf2":{"s":"VVV"}}""")
      val x = readFromString("""{"count":1,"name":"VVV","color":{"type":"Green"},"adt":{"type":"SeparationCheckingLeaf1","i":2},"bd":3}""")(stateCodec)
      assert(x.count == 1 && x.name == "VVV" &&
        x.color == SeparationCheckingColor.Green && x.adt == SeparationCheckingLeaf1(2) && x.bd == BigDecimal(3))
      assert(writeToString(x)(stateCodec) ==
        """{"count":1,"name":"VVV","color":{"type":"Green"},"adt":{"type":"SeparationCheckingLeaf1","i":2},"bd":3}""")
    }
    "pass separation checking of Scala 3 for Scala enumerations and Java enums with more than 8 values" in {
      import SeparationCheckingLevel._
      verifySerDeser(levelsCodec, List(HIGH, LOW, MEDIUM), """["HIGH","LOW","medium"]""")
      verifySerDeser(levelsByIdCodec, List(HIGH, LOW, MEDIUM), """[0,1,5]""")
      verifySerDeser(levelMapCodec, Map(HIGH -> 0, MEDIUM -> 5), """{"HIGH":0,"medium":5}""")
      verifySerDeser(levelByIdMapCodec, Map(HIGH -> 0, MEDIUM -> 5), """{"0":0,"5":5}""")
      verifySerDeser(javaEnumsCodec, SeparationCheckingJavaEnum.values.toList,
        SeparationCheckingJavaEnum.values.map(x => s"\"$x\"").mkString("[", ",", "]"))
      verifySerDeser(javaEnumMapCodec, Map(SeparationCheckingJavaEnum.V9 -> 9), """{"V9":9}""")
    }
    "pass separation checking of Scala 3 for immutable arrays, vectors, bit sets, int and long maps" in {
      val x = readFromString("""{"is":[1,2,3]}""")(iArraysCodec)
      assert(x.is.toList == List(1, 2, 3) && x.ss.toList == List("VVV"))
      assert(writeToString(x)(iArraysCodec) == """{"is":[1,2,3]}""")
      val y = readFromString("""[["1","2","3","4","5","6","7","8","9"],[]]""")(iArrayCodec)
      assert(y.toList.map(_.toList) == List((1 to 9).map(_.toString).toList, Nil))
      assert(writeToString(y)(iArrayCodec) == """[["1","2","3","4","5","6","7","8","9"],[]]""")
      verifySerDeser(arraySeqCodec, immutable.ArraySeq.from((1 to 9).map(_.toString)),
        """["1","2","3","4","5","6","7","8","9"]""")
      verifySerDeser(vectorCodec, Vector(1, 2, 3), "[1,2,3]")
      verifySerDeser(bitSetCodec, immutable.BitSet(1, 100, 1000), "[1,100,1000]")
      val intMap = immutable.IntMap((0 until 20).map(i => (i, i.toString))*)
      val longMap = immutable.LongMap((0 until 20).map(i => (i.toLong, i.toString))*)
      val json = (0 until 20).map(i => s""""$i":"$i"""").mkString("{", ",", "}")
      val jsonArray = (0 until 20).map(i => s"""[$i,"$i"]""").mkString("[", ",", "]")
      verifySerDeser(intMapCodec, intMap, json)
      verifySerDeser(intMapAsArrayCodec, intMap, jsonArray)
      verifySerDeser(longMapCodec, longMap, json)
      verifySerDeser(longMapAsArrayCodec, longMap, jsonArray)
    }
  }
}
