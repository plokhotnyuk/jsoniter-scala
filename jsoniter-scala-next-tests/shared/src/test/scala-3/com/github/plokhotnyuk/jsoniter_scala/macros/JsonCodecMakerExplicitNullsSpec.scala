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
import org.scalatest.exceptions.TestFailedException
import scala.collection.{immutable, mutable}
import scala.deriving.Mirror
import scala.reflect.ClassTag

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
      verifySerDeser(make[NullableBoxedPrimitives], NullableBoxedPrimitives(null, null), """{"i":null,"z":null}""")
      verifySerDeser(make[NullableBoxedPrimitives], NullableBoxedPrimitives(1), """{"i":1}""")
      verifyDeser(make[NullableBoxedPrimitives], NullableBoxedPrimitives(null), "{}")
      verifySerDeser(make[NullableBoxedPrimitives](CodecMakerConfig.withTransientNull(true)),
        NullableBoxedPrimitives(null, java.lang.Boolean.FALSE), """{"z":false}""")
      verifySerDeser(make[NullableCollections], NullableCollections(Map.empty, Set.empty, Vector.empty), """{"m":{},"s":[],"v":[]}""")
      verifySerDeser(make[NullableCollections], NullableCollections(), "{}")
      verifySerDeser({
        given JsonValueCodec[NullableItem] = NullableCodecs.namesCodec(ItemNames)
        make[List[NullableItemDefault]]
      }, List(NullableItemDefault(null), NullableItemDefault(NullableItem("WWW")), NullableItemDefault()), """[{"x":null},{"x":"WWW"},{}]""")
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
      verifySerDeser(make[List[NullableLiteralOrString]],
        List(NullableLiteralOrString(null), NullableLiteralOrString("a"), NullableLiteralOrString("b")),
        """[{"x":null},{"x":"a"},{"x":"b"}]""")
      verifySerDeser({
        given JsonValueCodec[Int | String] = NullableCodecs.unionCodec
        make[List[NullableUnion]]
      }, List(NullableUnion(null), NullableUnion(1), NullableUnion("VVV")), """[{"x":null},{"x":1},{"x":"VVV"}]""")
      verifySerDeser({
        given JsonValueCodec[NullableNode] = NullableCodecs.nodeCodec
        make[NullableTree](CodecMakerConfig.withDeriveNestedClasses(false))
      }, NullableNode(NullableNode(null)), """{"type":"NullableNode","x":1}""")
      verifySerDeser({
        given JsonValueCodec[String] = make[String]
        given listCodec[A](using codec: JsonValueCodec[A]): JsonValueCodec[List[A | Null]] =
          NullableCodecs.listCodec(NullableCodecs.nullableCodec(codec))
        make[List[NullableItems]]
      }, List(NullableItems(List(null)), NullableItems(List("VVV"))), """[{"xs":[null]},{"xs":["VVV"]}]""")
      verifySerDeser({
        given JsonValueCodec[OptCountTypes.OptCount] = OptCountTypes.optCountCodec
        make[List[NullableOpaqueOption]]
      }, List(NullableOpaqueOption(OptCountTypes.optCount(None)), NullableOpaqueOption(null)), """[{"x":-1},{"x":null}]""")
      verifySerDeser({
        given JsonValueCodec[OptCountTypes.OptCount] = OptCountTypes.optCountCodec
        make[List[NullableOpaqueOptionValue]](CodecMakerConfig.withInlineOneValueClasses(true))
      }, List(NullableOpaqueOptionValue(new OpaqueOptionValue(OptCountTypes.optCount(None))), NullableOpaqueOptionValue(null)),
        "[-1,null]")
      verifySerDeser({
        given JsonValueCodec[PrivateItem] = PrivateItem.codec
        make[List[PrivateItem | Null]](CodecMakerConfig.withInlineOneValueClasses(true))
      }, List(new PrivateItem(1), null), "[1,null]")
      verifySer({
        given JsonValueCodec[Array[Int] | Array[String] | Null] = NullableCodecs.arrayUnionCodec
        make[List[NullableArrayUnionDefault]]
      }, List(NullableArrayUnionDefault(), NullableArrayUnionDefault(Array(1, 2))), """[{},{"x":2}]""")
      verifySerDeser({
        given JsonValueCodec[String] = make[String]
        given nullableCodec[A](using codec: JsonValueCodec[A]): JsonValueCodec[A | Null] = NullableCodecs.nullableCodec(codec)
        given listCodec[A](using codec: JsonValueCodec[A]): JsonValueCodec[List[A]] = NullableCodecs.listCodec(codec)
        make[NullableItems]
      }, NullableItems(List(null)), """{"xs":[null]}""")
      verifySerDeser({
        given JsonValueCodec[String] = make[String]
        given JsonValueCodec[String | Null] = make[String | Null]
        given pairCodec[A, B](using codec1: JsonValueCodec[A], codec2: JsonValueCodec[B]): JsonValueCodec[(A, B)] =
          NullableCodecs.pairCodec(codec1, codec2)
        make[NullablePair]
      }, NullablePair(("VVV", null)), """{"x":["VVV",null]}""")
      verifySerDeser({
        given Names[NullableItem] = ItemNames
        given namesCodec[A](using names: Names[A]): JsonValueCodec[A] = NullableCodecs.namesCodec(names)
        make[List[NullableItem | Null]]
      }, List(NullableItem("VVV"), null), """["VVV",null]""")
      verifySerDeser({
        given itemCodec: JsonValueCodec[CustomItem | Null] = make[CustomItem | Null]
        itemCodec
      }, CustomItem("VVV"), "\"custom:VVV\"")
      verifySerDeser({
        given noneCodec[A](using codec: JsonValueCodec[A]): JsonValueCodec[A | Null] = NullableCodecs.noneCodec(codec)
        make[CustomItem | Null]
      }, CustomItem("VVV"), "\"custom:VVV\"")
      verifySerDeser({
        given meta: NullableStringMeta.type = NullableStringMeta
        given metaCodec(using m: NullableMeta): JsonValueCodec[m.T] =
          NullableCodecs.noneCodec(make[String]).asInstanceOf[JsonValueCodec[m.T]]
        make[List[NullableItem]]
      }, List(NullableItem("VVV"), NullableItem(null)), """[{"x":"VVV"},{"x":"none"}]""")
      verifySerDeser({
        given meta: NullableStringMeta.type = NullableStringMeta
        given metaCodec(using m: NullableMeta): JsonValueCodec[List[m.T]] =
          NullableCodecs.listCodec(NullableCodecs.noneCodec(make[String])).asInstanceOf[JsonValueCodec[List[m.T]]]
        make[NullableItems]
      }, NullableItems(List(null)), """{"xs":["none"]}""")
      verifySerDeser({
        given JsonValueCodec[Option[Int]] = NullableCodecs.optionCodec
        make[List[NullableOptionValue]](CodecMakerConfig.withInlineOneValueClasses(true))
      }, List(NullableOptionValue(new OptionValue(None)), NullableOptionValue(null)), "[-1,null]")
      verifySerDeser({
        given itemCodec: JsonValueCodec[CustomItem | Null] = NullableCodecs.noneCodec(NullableCodecs.itemCodec("nullable:"))
        make[List[CustomAndNullableItems]]
      }, List(CustomAndNullableItems(CustomItem("VVV"), CustomItem("WWW")), CustomAndNullableItems(CustomItem("VVV"), null)),
        """[{"x":"custom:VVV","y":"nullable:WWW"},{"x":"custom:VVV","y":"none"}]""")
      verifySerDeser({
        given Names[NullableItem | Null] = new Names[NullableItem | Null]:
          def name(x: NullableItem | Null): String = if (x == null) "none" else ItemNames.name(x.asInstanceOf[NullableItem])
          def valueOf(s: String): NullableItem | Null = if (s == "none") null else NullableItem(s)
        given namesCodec[A](using names: Names[A]): JsonValueCodec[A] = NullableCodecs.namesCodec(names)
        make[List[NullableItem | Null]]
      }, List(NullableItem("VVV"), null), """["VVV","none"]""")
      verifySerDeser({
        given JsonValueCodec[CustomItem | Null] = NullableCodecs.nullableCodec(NullableCodecs.itemCodec("nullable:"))
        given listCodec[A](using codec: JsonValueCodec[A]): JsonValueCodec[List[A]] = NullableCodecs.listCodec(codec)
        make[CustomItems]
      }, CustomItems(List(CustomItem("VVV"))), """{"xs":["custom:VVV"]}""")
      verifySerDeser({
        given (using Ordering[Int]): JsonValueCodec[CustomItem | Null] =
          NullableCodecs.noneCodec(NullableCodecs.itemCodec("nullable:"))
        given JsonValueCodec[CustomItem] = NullableCodecs.itemCodec("outer:")
        make[List[CustomAndNullableItems]]
      }, List(CustomAndNullableItems(CustomItem("VVV"), CustomItem("WWW")), CustomAndNullableItems(CustomItem("VVV"), null)),
        """[{"x":"outer:VVV","y":"nullable:WWW"},{"x":"outer:VVV","y":"none"}]""")
      verifySerDeser({
        given ops: RightOps[EitherOfString] = EitherOfStringOps
        given itemCodec: JsonValueCodec[CustomItem | Null] = NullableCodecs.nullableCodec(NullableCodecs.itemCodec("nullable:"))
        given rightCodec[F[_], A](using ops: RightOps[F], codec: JsonValueCodec[A]): JsonValueCodec[F[A]] =
          NullableCodecs.mappedCodec(codec, ops.pure, ops.get)
        make[List[EitherWithNullableItem]]
      }, List(EitherWithNullableItem(Right(CustomItem("VVV"))), EitherWithNullableItem(Right(null))),
        """[{"x":"nullable:VVV"},{"x":null}]""")
      verifySerDeser({
        given ops: RightOps[EitherOfNullable] = EitherOfNullableOps
        given rightCodec[F[_], A](using ops: RightOps[F], codec: JsonValueCodec[A]): JsonValueCodec[F[A]] =
          NullableCodecs.mappedCodec(codec, ops.pure, ops.get)
        make[NullableEither]
      }, NullableEither(Right(CustomItem("VVV"))), """{"x":"custom:VVV"}""")
      verifySerDeser({
        given meta: NullableStringMeta.type = NullableStringMeta
        given stringCodec: JsonValueCodec[String | Null] = NullableCodecs.noneCodec(make[String])
        given listCodec(using m: NullableMeta, codec: JsonValueCodec[m.T]): JsonValueCodec[List[m.T]] =
          NullableCodecs.listCodec(codec)
        make[NullableItems]
      }, NullableItems(List(null)), """{"xs":["none"]}""")
      verifySerDeser({
        given repr: (Repr[NullableItem] { type T = String | Null }) = nullableItemRepr
        given stringCodec(using Ordering[Int]): JsonValueCodec[String | Null] = NullableCodecs.noneCodec(make[String])
        given reprCodec[A, B](using r: Repr[A] { type T = B }, codec: JsonValueCodec[B]): JsonValueCodec[A] =
          NullableCodecs.mappedCodec(codec, r.pure, r.get)
        make[List[NullableItem]]
      }, List(NullableItem("VVV"), NullableItem(null)), """["VVV","none"]""")
      verifySerDeser({
        given itemCodec: JsonValueCodec[CustomItem | Null] = NullableCodecs.nullableCodec(NullableCodecs.itemCodec("nullable:"))
        given noneCodec[A](using codec: JsonValueCodec[A]): JsonValueCodec[A | Null] = NullableCodecs.noneCodec(codec)
        make[List[CustomAndNullableItems]]
      }, List(CustomAndNullableItems(CustomItem("VVV"), CustomItem("WWW")), CustomAndNullableItems(CustomItem("VVV"), null)),
        """[{"x":"custom:VVV","y":"nullable:WWW"},{"x":"custom:VVV","y":null}]""")
      verifySerDeser({
        object Codecs1:
          given codec1: JsonValueCodec[CustomItem] = NullableCodecs.itemCodec("1:")
        object Codecs2:
          given codec2: JsonValueCodec[CustomItem] = NullableCodecs.itemCodec("2:")
        import Codecs1.codec1
        import Codecs2.codec2
        def codec: JsonValueCodec[List[CustomAndNullableItems]] =
          given itemCodec: JsonValueCodec[CustomItem] = NullableCodecs.itemCodec("local:")
          make
        codec
      }, List(CustomAndNullableItems(CustomItem("VVV"), CustomItem("WWW")), CustomAndNullableItems(CustomItem("VVV"), null)),
        """[{"x":"local:VVV","y":"local:WWW"},{"x":"local:VVV","y":null}]""")
      verifySerDeser({
        object Codecs:
          given itemCodec: JsonValueCodec[CustomItem] = NullableCodecs.itemCodec("local:")
          given intCodec: JsonValueCodec[Int] = make[Int]
          given listCodec[A](using codec: JsonValueCodec[A]): JsonValueCodec[List[A]] = NullableCodecs.listCodec(codec)
          given pairCodec[A, B](using codec1: JsonValueCodec[A], codec2: JsonValueCodec[B]): JsonValueCodec[(A, B)] =
            NullableCodecs.pairCodec(codec1, codec2)
          val codec: JsonValueCodec[Vector[CustomAndNullableItems]] = make
        Codecs.codec
      }, Vector(CustomAndNullableItems(CustomItem("VVV"), null)), """[{"x":"local:VVV","y":null}]""")
      verifySerDeser({
        object Codecs:
          given enumCodec[E <: java.lang.Enum[E]](using ClassTag[E]): JsonValueCodec[E] = NullableCodecs.anyCodec
          given itemCodec: JsonValueCodec[NullableItem | Null] = make[NullableItem | Null]
        Codecs.itemCodec
      }, NullableItem("VVV"), """{"x":"VVV"}""")
      verifySerDeser({
        given itemCodec: JsonValueCodec[ItemWithPrivateCodec | Null] = make[ItemWithPrivateCodec | Null]
        itemCodec
      }, ItemWithPrivateCodec("VVV"), """{"x":"VVV"}""")
      verifySerDeser({
        given itemCodec: JsonValueCodec[ItemWithProtectedCodec | Null] = make[ItemWithProtectedCodec | Null]
        itemCodec
      }, ItemWithProtectedCodec("VVV"), """"VVV"""")
      verifySerDeser({
        given productCodec[A](using mirror: Mirror.ProductOf[A]): JsonValueCodec[A] = NullableCodecs.productCodec(mirror)
        make[List[NullableItem | Null]]
      }, List(NullableItem("VVV"), null), """["VVV",null]""")
      verifySerDeser({
        given itemCodec: JsonValueCodec[CustomItem | Null] = NullableCodecs.nullableCodec(NullableCodecs.itemCodec("nullable:"))
        make[List[(CustomItem | Null) *: Int *: EmptyTuple]]
      }, List((CustomItem("VVV"), 1), (null, 2)), """[["nullable:VVV",1],[null,2]]""")
      verifySerDeser({
        object Codecs:
          given itemCodec: JsonValueCodec[CustomItem | Null] = NullableCodecs.nullableCodec(NullableCodecs.itemCodec("nullable:"))
          inline given listCodec[A](using codec: JsonValueCodec[A]): JsonValueCodec[List[A]] = NullableCodecs.listCodec(codec)
          val codec: JsonValueCodec[NullableCustomItems] = make
        Codecs.codec
      }, NullableCustomItems(List(null)), """{"xs":[null]}""")
      verifySerDeser({
        given itemCodec(using Ordering[Int]): JsonValueCodec[CustomItem | Null] =
          NullableCodecs.noneCodec(NullableCodecs.itemCodec("nullable:"))
        given iterableCodec[A, F <: Iterable[A]](using codec: JsonValueCodec[A]): JsonValueCodec[F] =
          NullableCodecs.listCodec(codec).asInstanceOf[JsonValueCodec[F]]
        make[NullableCustomItems]
      }, NullableCustomItems(List(null)), """{"xs":["none"]}""")
      verifySerDeser({
        given eitherCodec: JsonValueCodec[Either[Nothing, Int]] = NullableCodecs.mappedCodec(make[Int], Right(_), _.toOption.get)
        make[List[Either[Nothing, Int]]]
      }, List(Right(1)), """[1]""")
      verifySerDeser({
        given mapCodec: JsonValueCodec[Map[String, Null]] =
          NullableCodecs.mappedCodec(make[String], x => Map((x, null)), _.head._1)
        make[List[Map[String, Null]]]
      }, List(Map("VVV" -> null)), """["VVV"]""")
      verifySerDeser({
        inline given autoCodec[A]: JsonValueCodec[A] = make[A]
        make[List[NullableItem | Null]]
      }, List(NullableItem("VVV"), null), """[{"x":"VVV"},null]""")
      verifySer({
        inline given autoCodec[A]: JsonValueCodec[A] = NullableCodecs.noneCodec(make[A]).asInstanceOf[JsonValueCodec[A]]
        make[List[NullableItem | Null]]
      }, List(NullableItem("VVV"), null), """[{"x":"VVV"},"none"]""")
      verifySerDeser({
        inline given listCodec[A]: JsonValueCodec[List[A]] = make[List[A]]
        make[NullableItems]
      }, NullableItems(List("VVV", null)), """{"xs":["VVV",null]}""")
      verifySerDeser({
        inline given autoCodec[A]: JsonValueCodec[A] = make[A]
        given listCodec[A](using codec: JsonValueCodec[A]): JsonValueCodec[List[A]] = NullableCodecs.listCodec(codec)
        make[List[List[NullableItem | Null]]]
      }, List(List(null)), """[[null]]""")
      verifySerDeser({
        object Codecs:
          given stringCodec: JsonValueCodec[String] = make
          given iterableCodec[A, F <: Iterable[A]](using codec: JsonValueCodec[A]): JsonValueCodec[F] =
            NullableCodecs.listCodec(codec).asInstanceOf[JsonValueCodec[F]]
          given itemCodec: JsonValueCodec[NullableItem | Null] = make[NullableItem | Null]
        Codecs.itemCodec
      }, NullableItem("VVV"), """{"x":"VVV"}""")
      verifySerDeser({
        given unionCodec: JsonValueCodec[String | Int] = NullableCodecs.mappedCodec(make[String], _.stripPrefix("custom:"), "custom:" + _)
        make[List[RedundantUnion]]
      }, List(RedundantUnion("VVV")), """[{"x":"custom:VVV"}]""")
      verifySer(make[List[OptionValue | Null]](CodecMakerConfig.withEncodingOnly(true)),
        List(new OptionValue(Some(1)), new OptionValue(None), null), """[1,null,null]""")
      verifySer(make[List[Option[Int] | Null]](CodecMakerConfig.withEncodingOnly(true)), List(Some(1), None, null),
        """[1,null,null]""")
      verifySerDeser({
        given itemCodec: JsonValueCodec[ItemTypes.outer.Item | Null] = make[ItemTypes.outer.Item | Null]
        itemCodec
      }, ItemTypes.outer.Item("VVV"), """"VVV"""")
      verifySerDeser({
        given itemCodec: JsonValueCodec[ItemWithCodecInParent | Null] = make[ItemWithCodecInParent | Null]
        itemCodec
      }, ItemWithCodecInParent("VVV"), """"VVV"""")
      verifySerDeser({
        given itemsCodec: JsonValueCodec[List[ItemWithListCodec] | Null] = make[List[ItemWithListCodec] | Null]
        itemsCodec
      }, List(ItemWithListCodec("VVV")), """"VVV"""")
      verifySerDeser({
        given nullableItemCodec: JsonValueCodec[ItemTypes.Item | Null] = make[ItemTypes.Item | Null]
        nullableItemCodec
      }, ItemTypes.Item("VVV"), """"VVV"""")
      verifySerDeser({
        import NullableInheritedCodec.given
        make[List[ItemWithInheritedCodec]]
      }, List(ItemWithInheritedCodec("VVV")), """["VVV"]""")
      verifySerDeser({
        object Codecs:
          given codec: JsonValueCodec[CustomItem] = NullableCodecs.itemCodec("outer:")
          object Nested:
            given codec: JsonValueCodec[CustomItem | Null] = make[CustomItem | Null]
        Codecs.Nested.codec
      }, CustomItem("VVV"), """"custom:VVV"""")
      verifySerDeser({
        given itemNames: Names[NullableItem] = ItemNames
        inline given namesCodec[A]: JsonValueCodec[A] = NullableCodecs.namesCodec(scala.compiletime.summonInline[Names[A]])
        make[List[NullableItem | Null]]
      }, List(NullableItem("VVV"), null), """["VVV",null]""")
      verifySerDeser({
        inline given productCodec[A]: JsonValueCodec[A] =
          NullableCodecs.productCodec(scala.compiletime.summonInline[Mirror.ProductOf[A]])
        make[List[NullableItem | Null]]
      }, List(NullableItem("VVV"), null), """["VVV",null]""")
      verifySerDeser({
        import OpaqueTypeClasses.*
        given itemNames: OpaqueNames[NullableItem] = opaqueNames(ItemNames)
        given namesCodec[A](using names: OpaqueNames[A]): JsonValueCodec[A] = names.toCodec
        make[List[NullableItem | Null]]
      }, List(NullableItem("VVV"), null), """["VVV",null]""")
      verifySerDeser({
        given keyCodec: JsonKeyCodec[String] = NullableCodecs.stringKeyCodec
        given stringCodec: JsonValueCodec[String | Null] = NullableCodecs.noneCodec(make[String])
        inline given mapCodec[A, B]: JsonValueCodec[Map[A, B]] =
          NullableCodecs.entryCodec(scala.compiletime.summonInline[JsonKeyCodec[A]], scala.compiletime.summonInline[JsonValueCodec[B]])
        make[List[Map[String, String | Null]]]
      }, List(Map("VVV" -> null)), """[{"VVV":"none"}]""")
      verifySerDeser({
        given itemCodec: JsonValueCodec[CustomItem | Null] = NullableCodecs.nullableCodec(NullableCodecs.itemCodec("nullable:"))
        inline given listCodec[A](using codec: JsonValueCodec[A | Null]): JsonValueCodec[List[A]] =
          NullableCodecs.listCodec(codec).asInstanceOf[JsonValueCodec[List[A]]]
        make[CustomItems]
      }, CustomItems(List(CustomItem("VVV"))), """{"xs":["nullable:VVV"]}""")
      verifySer({
        inline given listCodec[A]: JsonValueCodec[List[A]] =
          given codec: JsonValueCodec[A] = NullableCodecs.anyCodec
          NullableCodecs.listCodec(summon[JsonValueCodec[A]])
        make[List[List[NullableItem | Null]]]
      }, List(List(null)), """[["none"]]""")
      verifySer({
        given itemWriter: Writer[NullableItem | Null] = NullableItemWriter
        given writerCodec[A](using writer: Writer[A]): JsonValueCodec[A] = NullableCodecs.writerCodec(writer)
        make[List[NullableItem]]
      }, List(NullableItem("VVV")), """["NullableItem(VVV)"]""")
      verifySerDeser({
        given itemCodec: JsonValueCodec[ItemWithCodecMethod | Null] = make[ItemWithCodecMethod | Null]
        itemCodec
      }, ItemWithCodecMethod("VVV"), """"VVV"""")
      verifySerDeser({
        given itemCodec: JsonValueCodec[ItemWithInlineCodec | Null] = make[ItemWithInlineCodec | Null]
        itemCodec
      }, ItemWithInlineCodec("VVV"), """"VVV"""")
      verifySerDeser({
        given settings: NullableProperty = NullableProperty(1)
        given itemCodec: JsonValueCodec[ItemWithCodecConversion | Null] = make[ItemWithCodecConversion | Null]
        itemCodec
      }, ItemWithCodecConversion("VVV"), """{"x":"VVV"}""")
      verifySerDeser(make[List[List[NullableItem] | List[NullableItem | Null] | Null]], List(List(null), null), """[[null],null]""")
      verifySerDeser(make[List[RedundantUnions]], List(RedundantUnions(List(1), Some(2)), RedundantUnions(Nil)),
        """[{"x":[1],"y":2},{}]""")
      verifySerDeser({
        given stringCodec: JsonValueCodec["A" | String] = make["A" | String]
        stringCodec
      }, "VVV", "\"VVV\"")
      verifySerDeser({
        given stringCodec: JsonValueCodec[String] = make["A" | String]
        stringCodec
      }, "VVV", "\"VVV\"")
      verifySerDeser({
        given nameCodec: JsonValueCodec[RedundantUnionTypes.NameOrA] = make[RedundantUnionTypes.NameOrA]
        nameCodec
      }, "VVV", "\"VVV\"")
      verifySerDeser({
        implicit def listCodec(using ord: Ordering[Int]): JsonValueCodec[List[Int] | Seq[Int]] = make[List[Int] | Seq[Int]]
        listCodec
      }, List(1, 2), "[1,2]")
      verifySerDeser({
        given itemCodec: JsonValueCodec[CustomItem] = NullableCodecs.itemCodec("outer:")
        object Codecs:
          given nullableCodec[A](using codec: JsonValueCodec[A]): JsonValueCodec[A | Null] = NullableCodecs.noneCodec(codec)
          val codec: JsonValueCodec[List[CustomAndNullableItems]] = make[List[CustomAndNullableItems]]
        Codecs.codec
      }, List(CustomAndNullableItems(CustomItem("VVV"), null)), """[{"x":"outer:VVV","y":"none"}]""")
      verifySerDeser({
        given itemCodec: JsonValueCodec[CustomItem] = NullableCodecs.itemCodec("outer:")
        given listCodec[A](using codec: JsonValueCodec[A]): JsonValueCodec[List[A]] = NullableCodecs.listCodec(codec)
        object Codecs:
          inline given nullableCodec[A](using codec: JsonValueCodec[A]): JsonValueCodec[A | Null] =
            NullableCodecs.nullableCodec(codec)
          val codec: JsonValueCodec[CustomItems] = make[CustomItems]
        Codecs.codec
      }, CustomItems(List(CustomItem("VVV"))), """{"xs":["outer:VVV"]}""")
      verifySer({
        given JsonValueCodec[Any | Null] = NullableCodecs.anyCodec
        make[List[DynamicItem]]
      }, List(DynamicItem("VVV", "WWW"), DynamicItem("VVV", null)), """[{"x":"VVV","y":"WWW"},{"x":"VVV","y":"none"}]""")
      verifySer({
        given JsonValueCodec[Any] = NullableCodecs.anyCodec
        make[List[DynamicItem]]
      }, List(DynamicItem("VVV", null)), """[{"x":"VVV","y":"none"}]""")
      verifySer({
        given JsonValueCodec[(NullableTag1 & NullableTag2) | Null] = NullableCodecs.anyCodec
        make[List[NullableIntersection]]
      }, List(NullableIntersection(NullableTags), NullableIntersection(null)), """[{"x":"tags"},{"x":"none"}]""")
      verifySer({
        given listCodec[A](using ev: A <:< AnyRef): JsonValueCodec[List[A]] = NullableCodecs.anyCodec
        make[List[List[List[String | Null]]]]
      }, List(List(List("VVV", null))), """["List(List(VVV, null))"]""")
      verifySer({
        inline given listCodec[A](using eq: CanEqual[A, A]): JsonValueCodec[List[A]] = NullableCodecs.anyCodec
        make[List[List[String | Null]]]
      }, List(List("VVV", null)), """["List(VVV, null)"]""")
      verifySer({
        given listCodec[A](using ev: A <:< List[?]): JsonValueCodec[List[A]] = NullableCodecs.anyCodec
        make[List[List[List[String | Null]]]]
      }, List(List(List("VVV", null))), """["List(List(VVV, null))"]""")
      verifySer({
        given vectorCodec[A, B](using ev: A <:< Iterable[B], codec: JsonValueCodec[B]): JsonValueCodec[Vector[A]] =
          NullableCodecs.mappedCodec(NullableCodecs.listCodec(codec), xs => ???, _.head.toList)
        given JsonValueCodec[CustomItem | Null] = NullableCodecs.noneCodec(CustomItem.codec)
        make[List[Vector[List[CustomItem | Null]]]]
      }, List(Vector(List(null))), """[["none"]]""")
      verifySerDeser({
        given JsonValueCodec[Seq[CustomItem]] =
          NullableCodecs.mappedCodec(NullableCodecs.listCodec(CustomItem.codec), xs => xs, _.toList)
        make[List[RedundantNullableUnion]]
      }, List(RedundantNullableUnion(List(CustomItem("VVV"), null))), """[{"x":["custom:VVV",null]}]""")
      verifySerDeser({
        given JsonValueCodec[CustomItem | Null] = NullableCodecs.noneCodec(CustomItem.codec)
        given listCodec[A](using codec: JsonValueCodec[A]): JsonValueCodec[List[A] | Seq[A]] =
          NullableCodecs.mappedCodec(NullableCodecs.listCodec(codec), xs => xs, _.toList)
        make[List[Seq[CustomItem | Null]]]
      }, List(List(null)), """[["none"]]""")
      verifySerDeser({
        given itemCodec: NullableProxyCodec[NullableItem] with
          val codec: JsonValueCodec[NullableItem | Null] = make[NullableItem | Null]
        make[List[NullableItem]]
      }, List(NullableItem("VVV")), """[{"x":"VVV"}]""")
      verifySerDeser({
        given itemCodec[A](using ev: A =:= A): NullableProxyCodec[NullableItem] with
          val codec: JsonValueCodec[NullableItem | Null] = make[NullableItem | Null]
        make[List[NullableItem]]
      }, List(NullableItem("VVV")), """[{"x":"VVV"}]""")
      verifySerDeser({
        implicit object ItemCodec extends NullableProxyCodec[NullableItem]:
          val codec: JsonValueCodec[NullableItem | Null] = make[NullableItem | Null]
        make[List[NullableItem]]
      }, List(NullableItem("VVV")), """[{"x":"VVV"}]""")
      verifySerDeser({
        class ItemCodec extends NullableProxyCodec[NullableItem]:
          val codec: JsonValueCodec[NullableItem | Null] = make[NullableItem | Null]
        given itemCodec: JsonValueCodec[NullableItem] = new ItemCodec
        make[List[NullableItem]]
      }, List(NullableItem("VVV")), """[{"x":"VVV"}]""")
      verifySer({
        implicit object ItemCodec extends JsonValueCodec[NestedItem]:
          private val codec = make[List[NestedItem | Null] | Null]
          def decodeValue(in: JsonReader, default: NestedItem): NestedItem = in.decodeError("not supported")
          def encodeValue(x: NestedItem, out: JsonWriter): Unit = codec.encodeValue(x.xs, out)
          def nullValue: NestedItem = null.asInstanceOf[NestedItem]
        make[List[NestedItem]]
      }, List(NestedItem(List(NestedItem(Nil)))), "[[[]]]")
      verifySerDeser({
        inline given anyCodec[A]: JsonValueCodec[A] =
          make[A](CodecMakerConfig.withFieldNameMapper(JsonCodecMaker.enforce_snake_case))
        make[List[NullableGenericItem]]
      }, List(NullableGenericItem(NullableGeneric(NullableItem("VVV")))), """[{"x":{"item_value":{"x":"VVV"}}}]""")
    }
    "don't generate codecs when values or implicit codecs cannot be distinguished" in {
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[ClassUnion](CodecMakerConfig.withEncodingOnly(true))"""
      }).getMessage.contains("No implicit"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[NullableClassUnion](CodecMakerConfig.withEncodingOnly(true))"""
      }).getMessage.contains("No implicit"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[NullableChildOrParent]"""
      }).getMessage.contains("No implicit"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[SealedLeafChildOrParent]"""
      }).getMessage.contains("No implicit"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[ChildrenOrParents]"""
      }).getMessage.contains("No implicit"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[EmptyTuple | (Int, Int)]"""
      }).getMessage.contains("No implicit"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[java.util.concurrent.TimeUnit | java.math.RoundingMode]"""
      }).getMessage.contains("No implicit"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[Map[java.util.concurrent.TimeUnit | java.math.RoundingMode, Int]]"""
      }).getMessage.contains("No implicit"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[UnionEnum1.Value | UnionEnum2.Value]"""
      }).getMessage.contains("No implicit"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[List[Int] | List[String]]"""
      }).getMessage.contains("No implicit"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[NullableOpaqueOption]"""
      }).getMessage.contains("Cannot distinguish different empty values of"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[NullableOptionValue](CodecMakerConfig.withInlineOneValueClasses(true))"""
      }).getMessage.contains("Cannot distinguish different empty values of"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[OptionOfNullableItem](CodecMakerConfig.withInlineOneValueClasses(true))"""
      }).getMessage.contains("Cannot distinguish different empty values of"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[NullableAndNonNullableItems](CodecMakerConfig.withInlineOneValueClasses(true))"""
      }).getMessage.contains("Cannot distinguish different empty values of"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[NullableSomeValue](CodecMakerConfig.withInlineOneValueClasses(true))"""
      }).getMessage.contains("Cannot distinguish different empty values of"))
      assert(intercept[TestFailedException](assertCompiles {
        """given codec1: JsonValueCodec[NullableItem] = JsonCodecMaker.make
          |given codec2: JsonValueCodec[NullableItem] = JsonCodecMaker.make
          |val codec: JsonValueCodec[NullableItem | Null] = JsonCodecMaker.make[NullableItem | Null]""".stripMargin
      }).getMessage.contains("Cannot use an implicit"))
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
