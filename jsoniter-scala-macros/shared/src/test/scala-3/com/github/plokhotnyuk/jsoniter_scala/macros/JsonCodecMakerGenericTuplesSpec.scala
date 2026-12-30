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
import com.github.plokhotnyuk.jsoniter_scala.decimal64.Decimal64
import com.github.plokhotnyuk.jsoniter_scala.macros.JsonCodecMaker._
import com.github.plokhotnyuk.jsoniter_scala.opt.Opt
import org.scalatest.exceptions.TestFailedException

class JsonCodecMakerGenericTuplesSpec extends VerifyingSpec {
  "JsonCodecMaker.make generate codecs which" should {
    "serialize and deserialize tuples with arities greater than 22" in {
      verifySerDeser(make[(Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, String)],
        (1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, "24"),
        """[1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,"24"]""")
    }
    "serialize and deserialize generic tuples" in {
      type B = Byte
      type I = Int
      type L = Long
      type S = Short

      verifySerDeser(make[EmptyTuple], EmptyTuple, "[]")
      verifySerDeser(make[Byte *: Short *: Int *: Long *: EmptyTuple], (1: Byte, 2: Short, 3, 4L), "[1,2,3,4]")
      verifySerDeser(make[B *: S *: I *: L *: EmptyTuple], (1: B) *: (2: S) *: 3 *: 4L *: EmptyTuple, "[1,2,3,4]")
      verifySerDeser(make[Byte *: Short *: Tuple2[Int, Long]], (1: Byte, 2: Short, 3, 4L), "[1,2,3,4]")
      verifySerDeser(make[Tuple.Concat[(Byte, Short), (Int, Long)]], (1: Byte, 2: Short, 3, 4L), "[1,2,3,4]")
      verifySerDeser(make[Tuple.Append[(Byte, Short), Int]], (1: Byte, 2: Short, 3), "[1,2,3]")
      verifySerDeser(make[Tuple.Drop[(Long, Int, String), 1]], (1, "VVV"), """[1,"VVV"]""")
      verifySerDeser(make[Tuple.Drop[(Long, Int, String), 3]], EmptyTuple, "[]")
      verifySerDeser(make[Tuple.Take[(Int, String, Long), 2]], 1 *: "VVV" *: EmptyTuple, """[1,"VVV"]""")
      verifySerDeser(make[Tuple.Zip[Tuple1[Int], Tuple1[String]]], (1, "VVV") *: EmptyTuple, """[[1,"VVV"]]""")
      verifySerDeser(make[Tuple.Map[(Int, String), Option]], (Some(1), Some("VVV")), """[1,"VVV"]""")
      verifySerDeser(make[Tuple.InverseMap[(Option[Int], Option[String]), Option]], (1, "VVV"), """[1,"VVV"]""")
    }
    "serialize and deserialize tuples with Opt values" in {
      val codec = make[(Int, Opt[Int])]
      verifySerDeser(codec, (1, Opt(2)), "[1,2]")
      verifySerDeser(codec, (1, Opt.empty[Int]), "[1,null]")
      verifyDeserError(codec, "[1,x]", "illegal number, offset: 0x00000003")
      verifyDeserError(make[(Int, Opt[Long])], "[1,-9223372036854775808]", "illegal value, offset: 0x00000016")
      verifySerDeser(make[(Opt[Int], Opt[Int])], (Opt(1), Opt(2)), "[1,2]")
      verifySerDeser(make[(Opt[Byte], Opt[Short], Opt[Long], Opt[Float], Opt[Double], Opt[Char], Opt[Boolean], Opt[String], Opt[Decimal64])],
        (Opt(1: Byte), Opt(2: Short), Opt(3L), Opt(4.5f), Opt(5.5), Opt('V'), Opt(true), Opt("WWW"), Opt(Decimal64.One)),
        """[1,2,3,4.5,5.5,"V",true,"WWW",1]""")
      verifySerDeser(make[(Int, Opt[Double])](CodecMakerConfig.withIsStringified(true)), (1, Opt(2.5)), """["1","2.5"]""")
      verifySerDeser(make[(Int, (Opt[Int], List[Opt[Int]]))], (1, (Opt(2), List(Opt(3), Opt.empty[Int]))), "[1,[2,[3,null]]]")
      verifySerDeser(make[Int *: Opt[Int] *: EmptyTuple], (1, Opt(2)), "[1,2]")
      verifySerDeser(make[(Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Opt[Int])],
        (1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, Opt(24)),
        """[1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24]""")
    }
    "serialize and deserialize tuples with more than 64 optional values" in {
      verifySerDeser(make[(Option[Int], Opt[Int], String | Null, Option[Int], Opt[Int], String | Null, Option[Int], Opt[Int], String | Null, Option[Int], Opt[Int], String | Null, Option[Int], Opt[Int], String | Null, Option[Int], Opt[Int], String | Null, Option[Int], Opt[Int], String | Null, Option[Int], Opt[Int], String | Null, Option[Int], Opt[Int], String | Null, Option[Int], Opt[Int], String | Null, Option[Int], Opt[Int], String | Null, Option[Int], Opt[Int], String | Null, Option[Int], Opt[Int], String | Null, Option[Int], Opt[Int], String | Null, Option[Int], Opt[Int], String | Null, Option[Int], Opt[Int], String | Null, Option[Int], Opt[Int], String | Null, Option[Int], Opt[Int], String | Null, Option[Int], Opt[Int], String | Null, Option[Int], Opt[Int], String | Null, Option[Int], Opt[Int], String | Null, Option[Int], Opt[Int], String | Null)],
        (Some(0), Opt(1), null, Some(3), Opt(4), null, Some(6), Opt(7), null, Some(9), Opt(10), null, Some(12), Opt(13), null, Some(15), Opt(16), null, Some(18), Opt(19), null, Some(21), Opt(22), null, Some(24), Opt(25), null, Some(27), Opt(28), null, Some(30), Opt(31), null, Some(33), Opt(34), null, Some(36), Opt(37), null, Some(39), Opt(40), null, Some(42), Opt(43), null, Some(45), Opt(46), null, Some(48), Opt(49), null, Some(51), Opt(52), null, Some(54), Opt(55), null, Some(57), Opt(58), null, Some(60), Opt(61), null, Some(63), Opt(64), null),
        """[0,1,null,3,4,null,6,7,null,9,10,null,12,13,null,15,16,null,18,19,null,21,22,null,24,25,null,27,28,null,30,31,null,33,34,null,36,37,null,39,40,null,42,43,null,45,46,null,48,49,null,51,52,null,54,55,null,57,58,null,60,61,null,63,64,null]""")
    }
    "serialize and deserialize generic tuples with implicit codecs of nested classes when derivation of nested classes is turned off" in {
      case class Inner(i: Int)

      given JsonValueCodec[Inner] = make[Inner](CodecMakerConfig.withDeriveNestedClasses(false))

      verifySerDeser(make[Int *: Inner *: EmptyTuple](CodecMakerConfig.withDeriveNestedClasses(false)), (1, Inner(2)),
        """[1,{"i":2}]""")
      verifySerDeser(make[(Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Inner)](CodecMakerConfig.withDeriveNestedClasses(false)),
        (1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, Inner(24)),
        """[1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,{"i":24}]""")
    }
    "don't generate codecs for generic tuples without implicit codecs of nested classes when derivation of nested classes is turned off" in {
      def message(tpe: String): String =
        s"No implicit 'com.github.plokhotnyuk.jsoniter_scala.core.JsonValueCodec[_ >: scala.Nothing <: scala.Any]' defined for '$tpe'. " +
          "Please provide an implicitly accessible codec for it or turn on the " +
          "'com.github.plokhotnyuk.jsoniter_scala.macros.CodecMakerConfig.deriveNestedClasses' option."

      assert(intercept[TestFailedException](assertCompiles {
        """case class Inner(i: Int)
          |
          |JsonCodecMaker.make[Int *: Inner *: EmptyTuple](CodecMakerConfig.withDeriveNestedClasses(false))""".stripMargin
      }).getMessage.contains(message("Inner")))
    }
  }
}
