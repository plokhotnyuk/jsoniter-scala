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

class JsonCodecMakerNamedTupleSpec extends VerifyingSpec {
  "JsonCodecMaker.make generate codecs which" should {
    "serialize and deserialize named tuples" in {
      verifySerDeser(make[NamedTuple.Empty], EmptyTuple, """{}""")
      verifySerDeser(make[(i: Int)], (i = 1), """{"i":1}""")
      verifySerDeser(make[(i: Int, s: String)], (i = 1, s = "VVV"), """{"i":1,"s":"VVV"}""")
    }
    "deserialize named tuples with fields in any order and skip unexpected fields" in {
      val codec = make[(i: Int, s: String)]
      verifyDeser(codec, (i = 1, s = "VVV"), """{"x":[1,{"y":null}],"s":"VVV","i":1}""")
      verifyDeser(make[(i1: Int, i2: Int, i3: Int, i4: Int, i5: Int, i6: Int, i7: Int, i8: Int, i9: Int, i10: Int, i11: Int, i12: Int, i13: Int, i14: Int, i15: Int, i16: Int, i17: Int, i18: Int, i19: Int, i20: Int, i21: Int, i22: Int, i23: String)],
        (i1 = 1, i2 = 2, i3 = 3, i4 = 4, i5 = 5, i6 = 6, i7 = 7, i8 = 8, i9 = 9, i10 = 10, i11 = 11, i12 = 12, i13 = 13, i14 = 14, i15 = 15, i16 = 16, i17 = 17, i18 = 18, i19 = 19, i20 = 20, i21 = 21, i22 = 22, i23 = "VVV"),
        """{"i23":"VVV","i22":22,"i21":21,"i20":20,"i19":19,"i18":18,"i17":17,"i16":16,"i15":15,"i14":14,"i13":13,"i12":12,"i11":11,"i10":10,"i9":9,"i8":8,"i7":7,"i6":6,"i5":5,"i4":4,"i3":3,"i2":2,"i1":1}""")
    }
    "throw parse exception for missing, duplicated, or unexpected fields of named tuples" in {
      val codec = make[(i: Int, s: String)]
      verifyDeserError(codec, """{"i":1}""", """missing required field "s", offset: 0x00000006""")
      verifyDeserError(codec, """{"s":"VVV"}""", """missing required field "i", offset: 0x0000000a""")
      verifyDeserError(codec, """{"i":1,"i":2,"s":"VVV"}""", """duplicated field "i", offset: 0x0000000a""")
      verifyDeser(make[(i: Int, s: String)](CodecMakerConfig.withCheckFieldDuplication(false)), (i = 2, s = "VVV"), """{"i":1,"i":2,"s":"VVV"}""")
      verifyDeserError(codec, """[1,"VVV"]""", """expected '{', offset: 0x00000000""")
      verifyDeserError(make[(i: Int, s: String)](CodecMakerConfig.withSkipUnexpectedFields(false)), """{"i":1,"s":"VVV","x":0}""",
        """unexpected field "x", offset: 0x00000014""")
      verifyDeserError(make[(i1: Int, i2: Int, i3: Int, i4: Int, i5: Int, i6: Int, i7: Int, i8: Int, i9: Int, i10: Int, i11: Int, i12: Int, i13: Int, i14: Int, i15: Int, i16: Int, i17: Int, i18: Int, i19: Int, i20: Int, i21: Int, i22: Int, i23: Int)],
        """{"i1":1,"i2":2,"i3":3,"i4":4,"i5":5,"i6":6,"i7":7,"i8":8,"i9":9,"i10":10,"i11":11,"i12":12,"i13":13,"i14":14,"i15":15,"i16":16,"i17":17,"i18":18,"i19":19,"i20":20,"i21":21,"i22":22}""",
        """missing required field "i23", offset: 0x000000b4""")
    }
    "serialize and deserialize named tuples with optional and collection fields" in {
      verifySerDeser(make[(o: Option[Int], l: List[Int], s: String)], (o = None, l = Nil, s = "VVV"), """{"s":"VVV"}""")
      verifySerDeser(make[(o: Option[Int], l: List[Int], s: String)], (o = Some(1), l = List(2), s = "VVV"), """{"o":1,"l":[2],"s":"VVV"}""")
      verifySerDeser(make[(o: Option[Int], l: List[Int], s: String)](CodecMakerConfig.withTransientNone(false).withTransientEmpty(false)),
        (o = None, l = Nil, s = "VVV"), """{"o":null,"l":[],"s":"VVV"}""")
      verifyDeserError(make[(o: Option[Int], l: List[Int], s: String)](CodecMakerConfig.withRequireCollectionFields(true).withTransientEmpty(false)),
        """{"s":"VVV"}""", """missing required field "l", offset: 0x0000000a""")
      verifySer(make[(a: IArray[Int] | IArray[Int], s: String)], (a = IArray[Int](), s = "VVV"), """{"s":"VVV"}""")
    }
    "serialize and deserialize named tuples with array and iterator fields" in {
      val codec = make[(a: Array[Int], ia: IArray[Int], s: String)]
      verifySer(codec, (a = Array[Int](), ia = IArray[Int](), s = "VVV"), """{"s":"VVV"}""")
      verifySer(codec, (a = Array(1), ia = IArray(2), s = "VVV"), """{"a":[1],"ia":[2],"s":"VVV"}""")
      verifySer(make[(a: Array[Int], ia: IArray[Int], s: String)](CodecMakerConfig.withTransientEmpty(false)),
        (a = Array[Int](), ia = IArray[Int](), s = "VVV"), """{"a":[],"ia":[],"s":"VVV"}""")
      verifyDeserByCheck(codec, """{"a":[1],"ia":[2],"s":"VVV"}""", check = (x: (a: Array[Int], ia: IArray[Int], s: String)) => {
        x.a.toList shouldBe List(1)
        x.ia.toList shouldBe List(2)
        x.s shouldBe "VVV"
      })
      writeToString((i = Iterator.empty[Int], s = "VVV"))(make[(i: Iterator[Int], s: String)]) shouldBe """{"s":"VVV"}"""
      writeToString((i = Iterator(1, 2), s = "VVV"))(make[(i: Iterator[Int], s: String)]) shouldBe """{"i":[1,2],"s":"VVV"}"""
      writeToString((i = Iterator.empty[Int], s = "VVV"))(make[(i: Iterator[Int], s: String)](CodecMakerConfig.withTransientEmpty(false))) shouldBe
        """{"i":[],"s":"VVV"}"""
    }
    "deserialize named tuples with null collections only when it is allowed" in {
      verifyDeser(make[(l: List[Int], s: String)], (l = Nil, s = "VVV"), """{"l":null,"s":"VVV"}""")
      verifyDeserError(make[(l: List[Int], s: String)](CodecMakerConfig.withAllowNullForCollections(false)), """{"l":null,"s":"VVV"}""",
        """expected '[', offset: 0x00000005""")
    }
    "serialize and deserialize named tuples with nested options" in {
      val codec = make[(o: Option[Option[Int]], s: String)](CodecMakerConfig.withSkipNestedOptionValues(true).withDistinguishNullAndMissingNestedOptions(true))
      verifySerDeser(codec, (o = None, s = "VVV"), """{"s":"VVV"}""")
      verifySerDeser(codec, (o = Some(None), s = "VVV"), """{"o":null,"s":"VVV"}""")
      verifySerDeser(codec, (o = Some(Some(1)), s = "VVV"), """{"o":1,"s":"VVV"}""")
    }
    "serialize and deserialize named tuples with field names that require encoding" in {
      verifySerDeser(make[(`ключ`: Int, `a"b`: String)], (`ключ` = 1, `a"b` = "VVV"), """{"ключ":1,"a\"b":"VVV"}""")
    }
    "serialize and deserialize named tuples with arity 22" in {
      verifySerDeser(make[(i1: Int, i2: Int, i3: Int, i4: Int, i5: Int, i6: Int, i7: Int, i8: Int, i9: Int, i10: Int, i11: Int, i12: Int, i13: Int, i14: Int, i15: Int, i16: Int, i17: Int, i18: Int, i19: Int, i20: Int, i21: Int, i22: String)],
        (i1 = 1, i2 = 2, i3 = 3, i4 = 4, i5 = 5, i6 = 6, i7 = 7, i8 = 8, i9 = 9, i10 = 10, i11 = 11, i12 = 12, i13 = 13, i14 = 14, i15 = 15, i16 = 16, i17 = 17, i18 = 18, i19 = 19, i20 = 20, i21 = 21, i22 = "VVV"),
        """{"i1":1,"i2":2,"i3":3,"i4":4,"i5":5,"i6":6,"i7":7,"i8":8,"i9":9,"i10":10,"i11":11,"i12":12,"i13":13,"i14":14,"i15":15,"i16":16,"i17":17,"i18":18,"i19":19,"i20":20,"i21":21,"i22":"VVV"}""")
      verifySerDeser(make[NamedTuple.Concat[(i1: Int, i2: Int, i3: Int, i4: Int, i5: Int, i6: Int, i7: Int, i8: Int, i9: Int, i10: Int, i11: Int), (i12: Int, i13: Int, i14: Int, i15: Int, i16: Int, i17: Int, i18: Int, i19: Int, i20: Int, i21: Int, i22: String)]],
        (i1 = 1, i2 = 2, i3 = 3, i4 = 4, i5 = 5, i6 = 6, i7 = 7, i8 = 8, i9 = 9, i10 = 10, i11 = 11, i12 = 12, i13 = 13, i14 = 14, i15 = 15, i16 = 16, i17 = 17, i18 = 18, i19 = 19, i20 = 20, i21 = 21, i22 = "VVV"),
        """{"i1":1,"i2":2,"i3":3,"i4":4,"i5":5,"i6":6,"i7":7,"i8":8,"i9":9,"i10":10,"i11":11,"i12":12,"i13":13,"i14":14,"i15":15,"i16":16,"i17":17,"i18":18,"i19":19,"i20":20,"i21":21,"i22":"VVV"}""")
    }
    "serialize and deserialize generic named tuples" in {
      type GenericNamedTuple[A, B] = (a: A, b: B)

      verifySerDeser(make[GenericNamedTuple[Option[Int], List[String]]], (a = Some(1), b = List("VVV")), """{"a":1,"b":["VVV"]}""")
    }
    "serialize and deserialize higher-kind named tuples" in {
      type HKNamedTuple[F[_], G[_]] = (i: F[Int], s: G[String])

      verifySerDeser(make[HKNamedTuple[Option, List]], (i = Some(1), s = List("VVV")), """{"i":1,"s":["VVV"]}""")
    }
    "serialize and deserialize complex named tuples" in {
      case class Record(i: Int, s: String)

      type *:: = *:
      type Names = "i" *:: "s" *:: EmptyTuple
      type I = Int
      type S = String
      type Values = I *:: S *:: EmptyTuple

      verifySerDeser(make[NamedTuple.NamedTuple[Names, Values]], (i = 1, s = "VVV"), """{"i":1,"s":"VVV"}""")
      type NT[N <: Tuple, V <: Tuple] = NamedTuple.NamedTuple[N, V]
      verifySerDeser(make[NT[Names, Values]], (i = 1, s = "VVV"), """{"i":1,"s":"VVV"}""")
      verifySerDeser(make[NamedTuple.From[Record]], (i = 1, s = "VVV"), """{"i":1,"s":"VVV"}""")
      verifySerDeser(make[NamedTuple.From[Record]](CodecMakerConfig.withDeriveNestedClasses(false)), (i = 1, s = "VVV"),
        """{"i":1,"s":"VVV"}""")
      verifySerDeser(make[NamedTuple.Reverse[(i: Int, s: String)]], (s = "VVV", i = 1), """{"s":"VVV","i":1}""")
      verifySerDeser(make[NamedTuple.Concat[(i: Int), (s: String)]], (i = 1, s = "VVV"), """{"i":1,"s":"VVV"}""")
      verifySerDeser(make[NamedTuple.Tail[(l: Long, i: Int, s: String)]], (i = 1, s = "VVV"), """{"i":1,"s":"VVV"}""")
      verifySerDeser(make[NamedTuple.Init[(i: Int, s: String, l: Long)]], (i = 1, s = "VVV"), """{"i":1,"s":"VVV"}""")
      verifySerDeser(make[NamedTuple.Drop[(l: Long, i: Int, s: String), 1]], (i = 1, s = "VVV"), """{"i":1,"s":"VVV"}""")
      verifySerDeser(make[NamedTuple.Drop[(l: Long, i: Int, s: String), 3]], EmptyTuple, """{}""")
      verifySerDeser(make[NamedTuple.Take[(i: Int, s: String, l: Long), 2]], (i = 1, s = "VVV"), """{"i":1,"s":"VVV"}""")
      verifySerDeser(make[NamedTuple.NamedTuple["i" *: "s" *: EmptyTuple, (Int, String)]],
        (i = 1, s = "VVV"), """{"i":1,"s":"VVV"}""")
      verifySerDeser(make[NamedTuple.NamedTuple["i" *: ("s", "l"), (Int, String, Long)]],
        (i = 1, s = "VVV", l = 2L), """{"i":1,"s":"VVV","l":2}""")
      verifySerDeser(make[NamedTuple.NamedTuple[("i", "s"), Int *: String *: EmptyTuple]],
        (i = 1, s = "VVV"), """{"i":1,"s":"VVV"}""")
      verifySerDeser(make[NamedTuple.NamedTuple[("i", "s", "l"), Int *: Tuple2[String, Long]]],
        (i = 1, s = "VVV", l = 2L), """{"i":1,"s":"VVV","l":2}""")
      verifySerDeser(make[NamedTuple.Split[(i: Int, s: String, l: Long), 2]],
        ((i = 1, s = "VVV"), (l = 2L)), """[{"i":1,"s":"VVV"},{"l":2}]""")
      verifySerDeser(make[NamedTuple.Zip[(i: Int, s: String), (i: Long, s: String)]],
        (i = (1, 2L), s = ("VVV", "WWW")), """{"i":[1,2],"s":["VVV","WWW"]}""")
      verifySerDeser(make[NamedTuple.Map[(i: Int, s: String), Option]],
        (i = Some(1), s = Some("VVV")), """{"i":1,"s":"VVV"}""")
    }
    "serialize and deserialize nested named tuples" in {
      verifySerDeser(make[(i: Int, t: (d: Double, s: String))], (i = 1, t = (d = 2.0, s = "VVV")),
        """{"i":1,"t":{"d":2.0,"s":"VVV"}}""")
      verifySerDeser(make[(i: Int, t: (d: Double, s: String))](CodecMakerConfig.withDeriveNestedClasses(false)),
        (i = 1, t = (d = 2.0, s = "VVV")), """{"i":1,"t":{"d":2.0,"s":"VVV"}}""")
    }
    "serialize and deserialize named tuples using field name mapping" in {
      verifySerDeser(make[(intField: Int, strField: String)](CodecMakerConfig.withFieldNameMapper(JsonCodecMaker.enforce_snake_case)),
        (intField = 1, strField = "VVV"), """{"int_field":1,"str_field":"VVV"}""")
    }
    "serialize and deserialize named tuples with more than 22 arity" in {
      verifySerDeser(make[(i1: Int, i2: Int, i3: Int, i4: Int, i5: Int, i6: Int, i7: Int, i8: Int, i9: Int, i10: Int, i11: Int, i12: Int, i13: Int, i14: Int, i15: Int, i16: Int, i17: Int, i18: Int, i19: Int, i20: Int, i21: Int, i22: Int, i23: Int)],
        (i1 = 1, i2 = 2, i3 = 3, i4 = 4, i5 = 5, i6 = 6, i7 = 7, i8 = 8, i9 = 9, i10 = 10, i11 = 11, i12 = 12, i13 = 13, i14 = 14, i15 = 15, i16 = 16, i17 = 17, i18 = 18, i19 = 19, i20 = 20, i21 = 21, i22 = 22, i23 = 23),
        """{"i1":1,"i2":2,"i3":3,"i4":4,"i5":5,"i6":6,"i7":7,"i8":8,"i9":9,"i10":10,"i11":11,"i12":12,"i13":13,"i14":14,"i15":15,"i16":16,"i17":17,"i18":18,"i19":19,"i20":20,"i21":21,"i22":22,"i23":23}""")
    }
    "serialize and deserialize a case class with fields that are named tuples" in {
      case class NamedTupleFields(f1: (i: Int, s: String), f2: (d: Double, s: String))

      verifySerDeser(make[NamedTupleFields], NamedTupleFields((i = 1, s = "VVV"), (d = 2.0, s = "WWW")),
        """{"f1":{"i":1,"s":"VVV"},"f2":{"d":2.0,"s":"WWW"}}""")
      verifySerDeser(make[NamedTupleFields](CodecMakerConfig.withDeriveNestedClasses(false)),
        NamedTupleFields((i = 1, s = "VVV"), (d = 2.0, s = "WWW")), """{"f1":{"i":1,"s":"VVV"},"f2":{"d":2.0,"s":"WWW"}}""")

      given JsonValueCodec[NamedTupleFields] = make[NamedTupleFields](CodecMakerConfig.withDeriveNestedClasses(false))

      verifySerDeser(make[(i: Int, fs: List[NamedTupleFields])](CodecMakerConfig.withDeriveNestedClasses(false)),
        (i = 1, fs = List(NamedTupleFields((i = 2, s = "VVV"), (d = 3.0, s = "WWW")))),
        """{"i":1,"fs":[{"f1":{"i":2,"s":"VVV"},"f2":{"d":3.0,"s":"WWW"}}]}""")
    }
    "serialize and deserialize a collection with fields that are named tuples" in {
      verifySerDeser(make[List[(i: Int, s: String)]], List((i = 1, s = "VVV"), (i = 2, s = "WWW")),
        """[{"i":1,"s":"VVV"},{"i":2,"s":"WWW"}]""")
    }
    "serialize and deserialize complex generic and named tuples" in {
      verifySerDeser(make[Tuple.++[(Byte, Short), (Int, Long)]], (1: Byte, 2: Short, 3, 4L), "[1,2,3,4]")
      verifySerDeser(make[Tuple.Reverse[(String, Int)]], (1, "VVV"), """[1,"VVV"]""")
      verifySerDeser(make[NamedTuple.DropNames[(i: Int, s: String)]], (1, "VVV"), """[1,"VVV"]""")
      verifySerDeser(make[NamedTuple.DropNames[(i1: Int, i2: Int, i3: Int, i4: Int, i5: Int, i6: Int, i7: Int, i8: Int, i9: Int, i10: Int, i11: Int, i12: Int, i13: Int, i14: Int, i15: Int, i16: Int, i17: Int, i18: Int, i19: Int, i20: Int, i21: Int, i22: Int, i23: String)]],
        (1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, "VVV"),
        """[1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,"VVV"]""")
    }
    "serialize and deserialize recursive regular and named tuples" in {
      type RecursiveTuple = (Int, Option[RecursiveTuple])
      type RecursiveNamedTuple = (value: Int, next: Option[RecursiveNamedTuple])
      verifySerDeser(make[RecursiveTuple](CodecMakerConfig.withAllowRecursiveTypes(true)),
        (1, Some((2, None))), "[1,[2,null]]")
      verifySerDeser(make[RecursiveNamedTuple](CodecMakerConfig.withAllowRecursiveTypes(true)),
        (value = 1, next = Some((2, None))), """{"value":1,"next":{"value":2}}""")
      verifySerDeser(make[RecursiveNamedTuple](CodecMakerConfig.withAllowRecursiveTypes(true).withDeriveNestedClasses(false)),
        (value = 1, next = Some((2, None))), """{"value":1,"next":{"value":2}}""")
    }
    "don't generate codecs for named tuples without implicit codecs of nested classes when derivation of nested classes is turned off" in {
      def message(tpe: String): String =
        s"No implicit 'com.github.plokhotnyuk.jsoniter_scala.core.JsonValueCodec[_ >: scala.Nothing <: scala.Any]' defined for '$tpe'. " +
          "Please provide an implicitly accessible codec for it or turn on the " +
          "'com.github.plokhotnyuk.jsoniter_scala.macros.CodecMakerConfig.deriveNestedClasses' option."

      assert(intercept[TestFailedException](assertCompiles {
        """case class Inner(i: Int)
          |
          |JsonCodecMaker.make[(i: Int, inner: Inner)](CodecMakerConfig.withDeriveNestedClasses(false))""".stripMargin
      }).getMessage.contains(message("Inner")))
      assert(intercept[TestFailedException](assertCompiles {
        """case class Inner(i: Int)
          |
          |JsonCodecMaker.make[(i: Int, inner: Inner)](CodecMakerConfig.withDeriveNestedClasses(false).withEncodingOnly(true))""".stripMargin
      }).getMessage.contains(message("Inner")))
      assert(intercept[TestFailedException](assertCompiles {
        """case class Inner(i: Int)
          |
          |case class Outer(t: (i: Int, inners: Option[List[Inner]]))
          |
          |JsonCodecMaker.make[Outer](CodecMakerConfig.withDeriveNestedClasses(false))""".stripMargin
      }).getMessage.contains(message("Inner")))
    }
    "serialize and deserialize named tuples with Opt values" in {
      val codec = make[(i: Int, o: Opt[Int])]
      verifySerDeser(codec, (i = 1, o = Opt(2)), """{"i":1,"o":2}""")
      verifySerDeser(codec, (i = 1, o = Opt.empty[Int]), """{"i":1}""")
      verifyDeser(codec, (i = 1, o = Opt.empty[Int]), """{"i":1,"o":null}""")
      verifySerDeser(make[(i: Int, o: Opt[Int])](CodecMakerConfig.withTransientNone(false)), (i = 1, o = Opt.empty[Int]), """{"i":1,"o":null}""")
      verifyDeserError(codec, """{"i":1,"o":x}""", "illegal number, offset: 0x0000000b")
      verifyDeserError(make[(i: Int, o: Opt[Long])], """{"i":1,"o":-9223372036854775808}""", "illegal value, offset: 0x0000001e")
      verifySerDeser(make[(o1: Opt[Int], o2: Opt[Int])], (o1 = Opt(1), o2 = Opt(2)), """{"o1":1,"o2":2}""")
      verifySerDeser(make[(b: Opt[Byte], sh: Opt[Short], l: Opt[Long], f: Opt[Float], d: Opt[Double], c: Opt[Char], z: Opt[Boolean], s: Opt[String], m: Opt[Decimal64])],
        (b = Opt(1: Byte), sh = Opt(2: Short), l = Opt(3L), f = Opt(4.5f), d = Opt(5.5), c = Opt('V'), z = Opt(true), s = Opt("WWW"), m = Opt(Decimal64.One)),
        """{"b":1,"sh":2,"l":3,"f":4.5,"d":5.5,"c":"V","z":true,"s":"WWW","m":1}""")
      verifySerDeser(make[(i: Int, o: Opt[Double])](CodecMakerConfig.withIsStringified(true)), (i = 1, o = Opt(2.5)), """{"i":1,"o":2.5}""")
      verifySerDeser(make[(i: Int, t: (o: Opt[Int], l: List[Opt[Int]]))], (i = 1, t = (o = Opt(2), l = List(Opt(3), Opt.empty[Int]))),
        """{"i":1,"t":{"o":2,"l":[3,null]}}""")
      verifySerDeser(make[NamedTuple.NamedTuple["i" *: "o" *: EmptyTuple, Int *: Opt[Int] *: EmptyTuple]], (i = 1, o = Opt(2)), """{"i":1,"o":2}""")
      verifySerDeser(make[(i1: Int, i2: Int, i3: Int, i4: Int, i5: Int, i6: Int, i7: Int, i8: Int, i9: Int, i10: Int, i11: Int, i12: Int, i13: Int, i14: Int, i15: Int, i16: Int, i17: Int, i18: Int, i19: Int, i20: Int, i21: Int, i22: Int, i23: Int, o: Opt[Int])],
        (i1 = 1, i2 = 2, i3 = 3, i4 = 4, i5 = 5, i6 = 6, i7 = 7, i8 = 8, i9 = 9, i10 = 10, i11 = 11, i12 = 12, i13 = 13, i14 = 14, i15 = 15, i16 = 16, i17 = 17, i18 = 18, i19 = 19, i20 = 20, i21 = 21, i22 = 22, i23 = 23, o = Opt(24)),
        """{"i1":1,"i2":2,"i3":3,"i4":4,"i5":5,"i6":6,"i7":7,"i8":8,"i9":9,"i10":10,"i11":11,"i12":12,"i13":13,"i14":14,"i15":15,"i16":16,"i17":17,"i18":18,"i19":19,"i20":20,"i21":21,"i22":22,"i23":23,"o":24}""")
      verifySerDeser(make[NamedTuple.DropNames[(i: Int, o: Opt[Int])]], (1, Opt(2)), "[1,2]")
    }
    "serialize and deserialize top-level numeric named tuples without stringification of fields like for case classes" in {
      verifySerDeser(make[(l: Long, f: Float, bd: BigDecimal)](CodecMakerConfig.withIsStringified(true)),
        (l = 1L, f = 2.2f, bd = BigDecimal(3.3)), """{"l":1,"f":2.2,"bd":3.3}""")
    }
    "serialize and deserialize named tuples with more than 64 optional values" in {
      verifySerDeser(make[(f0: Option[Int], f1: Opt[Int], f2: String | Null, f3: Option[Int], f4: Opt[Int], f5: String | Null, f6: Option[Int], f7: Opt[Int], f8: String | Null, f9: Option[Int], f10: Opt[Int], f11: String | Null, f12: Option[Int], f13: Opt[Int], f14: String | Null, f15: Option[Int], f16: Opt[Int], f17: String | Null, f18: Option[Int], f19: Opt[Int], f20: String | Null, f21: Option[Int], f22: Opt[Int], f23: String | Null, f24: Option[Int], f25: Opt[Int], f26: String | Null, f27: Option[Int], f28: Opt[Int], f29: String | Null, f30: Option[Int], f31: Opt[Int], f32: String | Null, f33: Option[Int], f34: Opt[Int], f35: String | Null, f36: Option[Int], f37: Opt[Int], f38: String | Null, f39: Option[Int], f40: Opt[Int], f41: String | Null, f42: Option[Int], f43: Opt[Int], f44: String | Null, f45: Option[Int], f46: Opt[Int], f47: String | Null, f48: Option[Int], f49: Opt[Int], f50: String | Null, f51: Option[Int], f52: Opt[Int], f53: String | Null, f54: Option[Int], f55: Opt[Int], f56: String | Null, f57: Option[Int], f58: Opt[Int], f59: String | Null, f60: Option[Int], f61: Opt[Int], f62: String | Null, f63: Option[Int], f64: Opt[Int], f65: String | Null)](CodecMakerConfig.withTransientNone(false)),
        (f0 = Some(0), f1 = Opt(1), f2 = null, f3 = Some(3), f4 = Opt(4), f5 = null, f6 = Some(6), f7 = Opt(7), f8 = null, f9 = Some(9), f10 = Opt(10), f11 = null, f12 = Some(12), f13 = Opt(13), f14 = null, f15 = Some(15), f16 = Opt(16), f17 = null, f18 = Some(18), f19 = Opt(19), f20 = null, f21 = Some(21), f22 = Opt(22), f23 = null, f24 = Some(24), f25 = Opt(25), f26 = null, f27 = Some(27), f28 = Opt(28), f29 = null, f30 = Some(30), f31 = Opt(31), f32 = null, f33 = Some(33), f34 = Opt(34), f35 = null, f36 = Some(36), f37 = Opt(37), f38 = null, f39 = Some(39), f40 = Opt(40), f41 = null, f42 = Some(42), f43 = Opt(43), f44 = null, f45 = Some(45), f46 = Opt(46), f47 = null, f48 = Some(48), f49 = Opt(49), f50 = null, f51 = Some(51), f52 = Opt(52), f53 = null, f54 = Some(54), f55 = Opt(55), f56 = null, f57 = Some(57), f58 = Opt(58), f59 = null, f60 = Some(60), f61 = Opt(61), f62 = null, f63 = Some(63), f64 = Opt(64), f65 = null),
        """{"f0":0,"f1":1,"f2":null,"f3":3,"f4":4,"f5":null,"f6":6,"f7":7,"f8":null,"f9":9,"f10":10,"f11":null,"f12":12,"f13":13,"f14":null,"f15":15,"f16":16,"f17":null,"f18":18,"f19":19,"f20":null,"f21":21,"f22":22,"f23":null,"f24":24,"f25":25,"f26":null,"f27":27,"f28":28,"f29":null,"f30":30,"f31":31,"f32":null,"f33":33,"f34":34,"f35":null,"f36":36,"f37":37,"f38":null,"f39":39,"f40":40,"f41":null,"f42":42,"f43":43,"f44":null,"f45":45,"f46":46,"f47":null,"f48":48,"f49":49,"f50":null,"f51":51,"f52":52,"f53":null,"f54":54,"f55":55,"f56":null,"f57":57,"f58":58,"f59":null,"f60":60,"f61":61,"f62":null,"f63":63,"f64":64,"f65":null}""")
    }
    "serialize and deserialize named tuples with type aliases" in {
      type I = Int
      type S = String

      case class NamedTuples(t1: (s: S, i: I), t2: (i: I, s: S))

      verifySerDeser(make[NamedTuples], NamedTuples((s = "VVV", i = 1), (i = 2, s = "WWW")),
        """{"t1":{"s":"VVV","i":1},"t2":{"i":2,"s":"WWW"}}""")
      verifySerDeser(make[(s: S, i: I)], (s = "VVV", i = 1), """{"s":"VVV","i":1}""")
    }
    "serialize and deserialize opaque types with upper bounds of named tuples" in {
      verifySerDeser(make[NamedTupleTypes.Position], NamedTupleTypes.position(1, 2), """{"x":1,"y":2}""")
    }
    "serialize and deserialize named tuples with implicit codecs of nested classes when derivation of nested classes is turned off" in {
      case class Inner(i: Int)

      given JsonValueCodec[Inner] = make[Inner](CodecMakerConfig.withDeriveNestedClasses(false))

      verifySerDeser(make[(i: Int, inner: Inner)](CodecMakerConfig.withDeriveNestedClasses(false)), (i = 1, inner = Inner(2)),
        """{"i":1,"inner":{"i":2}}""")
      verifySerDeser(make[(i1: Int, i2: Int, i3: Int, i4: Int, i5: Int, i6: Int, i7: Int, i8: Int, i9: Int, i10: Int, i11: Int, i12: Int, i13: Int, i14: Int, i15: Int, i16: Int, i17: Int, i18: Int, i19: Int, i20: Int, i21: Int, i22: Int, i23: Int, inner: Inner)](CodecMakerConfig.withDeriveNestedClasses(false)),
        (i1 = 1, i2 = 2, i3 = 3, i4 = 4, i5 = 5, i6 = 6, i7 = 7, i8 = 8, i9 = 9, i10 = 10, i11 = 11, i12 = 12, i13 = 13, i14 = 14, i15 = 15, i16 = 16, i17 = 17, i18 = 18, i19 = 19, i20 = 20, i21 = 21, i22 = 22, i23 = 23, inner = Inner(24)),
        """{"i1":1,"i2":2,"i3":3,"i4":4,"i5":5,"i6":6,"i7":7,"i8":8,"i9":9,"i10":10,"i11":11,"i12":12,"i13":13,"i14":14,"i15":15,"i16":16,"i17":17,"i18":18,"i19":19,"i20":20,"i21":21,"i22":22,"i23":23,"inner":{"i":24}}""")
    }
    "serialize and deserialize Opt with named tuples" in {
      type Point = (x: Int, y: Int)

      val opt = Opt[Point]((x = 1, y = 2))
      val empty = Opt.empty[Point]
      opt.isDefined shouldBe true
      opt.isEmpty shouldBe false
      opt.get.y shouldBe 2
      opt.unsafeGet.x shouldBe 1
      opt.map(_.y).get shouldBe 2
      opt.flatMap(p => Opt((s = p.x.toString))).get.s shouldBe "1"
      opt.filter(_.x > 1).isEmpty shouldBe true
      opt.fold(0)(p => p.x + p.y) shouldBe 3
      opt.toOption shouldBe Some((x = 1, y = 2))
      (opt =!= Opt((x = 1, y = 2))) shouldBe false
      (opt =!= empty) shouldBe true
      (empty =!= Opt.empty[Point]) shouldBe false
      empty.isEmpty shouldBe true
      empty.getOrElse((x = 3, y = 4)).x shouldBe 3
      empty.orElse(opt).get.x shouldBe 1
      intercept[NoSuchElementException](empty.get)
      Opt.unchecked[Point]((x = 1, y = 2)).get.x shouldBe 1
      Opt.fromOption(Option.empty[Point]).isEmpty shouldBe true
      Opt.fromOption(Option[Point]((x = 1, y = 2))).get.y shouldBe 2
      Opt[NamedTuple.Empty](NamedTuple.Empty).isDefined shouldBe true
      Opt[NamedTuple.Concat[Point, (z: Int)]]((x = 1, y = 2, z = 3)).get.z shouldBe 3
      Opt(NamedTupleTypes.position(1, 2)).get.x shouldBe 1
      verifySerDeser(make[Opt[Point]], opt, """{"x":1,"y":2}""")
      verifyDeser(make[Opt[Point]], empty, "null")
      verifySerDeser(make[List[Opt[Point]]], List(opt, empty), """[{"x":1,"y":2},null]""")
      verifySerDeser(make[(p: Opt[Point], s: Opt[String])], (p = opt, s = Opt.empty[String]), """{"p":{"x":1,"y":2}}""")
      verifySerDeser(make[Opt[NamedTupleTypes.Position]], Opt(NamedTupleTypes.position(1, 2)), """{"x":1,"y":2}""")

      val codec = make[OptNamedTupleFields]
      verifySerDeser(codec, OptNamedTupleFields(), "{}")
      verifySerDeser(codec, OptNamedTupleFields(opt, Opt((x = 3, y = 4))), """{"p1":{"x":1,"y":2},"p2":{"x":3,"y":4}}""")
      verifyDeser(codec, OptNamedTupleFields(), """{"p1":null,"p2":{"x":0,"y":0}}""")
      verifyDeserError(codec, """{"p1":{"x":1}}""", """missing required field "y", offset: 0x0000000c""")
      verifySerDeser(make[OptNamedTupleFields](CodecMakerConfig.withTransientNone(false).withTransientDefault(false)),
        OptNamedTupleFields(), """{"p1":null,"p2":{"x":0,"y":0}}""")
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[Array[Opt[(x: Int, y: Int)]]]"""
      }).getMessage.contains("Arrays of 'com.github.plokhotnyuk.jsoniter_scala.opt.Opt"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[IArray[Opt[(x: Int, y: Int)]]]"""
      }).getMessage.contains("Arrays of 'com.github.plokhotnyuk.jsoniter_scala.opt.Opt"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[Array[NamedTupleTypes.OptPosition]]"""
      }).getMessage.contains("Arrays of 'com.github.plokhotnyuk.jsoniter_scala.macros.NamedTupleTypes.OptPosition"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[IArray[NamedTupleTypes.OptPosition]]"""
      }).getMessage.contains("Arrays of 'com.github.plokhotnyuk.jsoniter_scala.macros.NamedTupleTypes.OptPosition"))
      assertDoesNotCompile("Opt(Opt((x = 1, y = 2)))")
      assertDoesNotCompile("Opt[(x: Int) | Int](1)")
    }
  }
}

object NamedTupleTypes {
  opaque type Position <: (x: Int, y: Int) = (x: Int, y: Int)

  def position(x: Int, y: Int): Position = (x = x, y = y)

  opaque type OptPosition = Opt[(x: Int, y: Int)]
}

case class OptNamedTupleFields(p1: Opt[(x: Int, y: Int)] = Opt.empty, p2: Opt[(x: Int, y: Int)] = Opt((x = 0, y = 0)))
