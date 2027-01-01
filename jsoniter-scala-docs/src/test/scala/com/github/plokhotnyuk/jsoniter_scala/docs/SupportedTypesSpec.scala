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
import java.time._
import java.util.UUID
import scala.collection.{immutable, mutable}

object SupportedTypesSpec {
  class Getters(val id: Int, val name: String)

  class NoGetters(id: Int)

  case class Lists(id: Int)(val next: Int = id + 1)

  case class Meters(value: Double) extends AnyVal

  case class Box[F[_], A](value: F[A])

  sealed abstract class Base

  object Base {
    case class Leaf(x: Int) extends Base
  }

  enum Mixed {
    case A
    case B(x: Int)
  }

  object Types {
    opaque type Key[T] = Long

    object Key {
      def apply[T](x: Long): Key[T] = x
    }

    opaque type Id = Long

    object Id {
      def apply(x: Long): Id = x
    }
  }

  case class Page[A](items: List[A], next: Option[String] = None)

  case class Strings(name: String, other: String = "")
}

/** Checks claims of `reference/supported-types.md`, `reference/annotations.md`, and `reference/make-methods.md`. */
class SupportedTypesSpec extends DocsSpec {
  import SupportedTypesSpec._

  private def check[A](x: A, json: String)(using codec: JsonValueCodec[A]): Unit = {
    writeToString(x) shouldBe json
    readFromString[A](json) shouldBe x
  }

  "Docs of supported types" should {
    "tell the truth about numbers" in {
      check[java.lang.Integer](1, "1")(using JsonCodecMaker.make)
      check[java.lang.Long](1L, "1")(using JsonCodecMaker.make)
      check[java.lang.Double](1.5, "1.5")(using JsonCodecMaker.make)
      check[java.lang.Boolean](true, "true")(using JsonCodecMaker.make)
      check[java.lang.Character]('a', "\"a\"")(using JsonCodecMaker.make)
      check[java.lang.Byte](1.toByte, "1")(using JsonCodecMaker.make)
      check[java.lang.Short](1.toShort, "1")(using JsonCodecMaker.make)
      check[java.lang.Float](1.5f, "1.5")(using JsonCodecMaker.make)
      intercept[JsonWriterException](writeToString(Float.NaN)(using JsonCodecMaker.make))
      intercept[JsonWriterException](writeToString(Double.NegativeInfinity)(using JsonCodecMaker.make))
    }
    "tell the truth about collections" in {
      // immutable and mutable, sorted and not
      check[immutable.Seq[Int]](immutable.Seq(1, 2), "[1,2]")(using JsonCodecMaker.make)
      check[immutable.Queue[Int]](immutable.Queue(1, 2), "[1,2]")(using JsonCodecMaker.make)
      check[immutable.ArraySeq[Int]](immutable.ArraySeq(1, 2), "[1,2]")(using JsonCodecMaker.make)
      check[immutable.ListSet[Int]](immutable.ListSet(1, 2), "[1,2]")(using JsonCodecMaker.make)
      check[immutable.HashSet[Int]](immutable.HashSet(1, 2), "[1,2]")(using JsonCodecMaker.make)
      check[immutable.TreeSet[Int]](immutable.TreeSet(2, 1), "[1,2]")(using JsonCodecMaker.make)
      check[immutable.SortedSet[Int]](immutable.SortedSet(2, 1), "[1,2]")(using JsonCodecMaker.make)
      check[immutable.LazyList[Int]](immutable.LazyList(1, 2), "[1,2]")(using JsonCodecMaker.make)
      check[mutable.ArrayBuffer[Int]](mutable.ArrayBuffer(1, 2), "[1,2]")(using JsonCodecMaker.make)
      check[mutable.ListBuffer[Int]](mutable.ListBuffer(1, 2), "[1,2]")(using JsonCodecMaker.make)
      check[mutable.Queue[Int]](mutable.Queue(1, 2), "[1,2]")(using JsonCodecMaker.make)
      check[mutable.Stack[Int]](mutable.Stack(1, 2), "[1,2]")(using JsonCodecMaker.make)
      check[mutable.ArrayDeque[Int]](mutable.ArrayDeque(1, 2), "[1,2]")(using JsonCodecMaker.make)
      check[mutable.Set[Int]](mutable.Set(1, 2), "[1,2]")(using JsonCodecMaker.make)
      check[mutable.LinkedHashSet[Int]](mutable.LinkedHashSet(2, 1), "[2,1]")(using JsonCodecMaker.make)
      check[mutable.TreeSet[Int]](mutable.TreeSet(2, 1), "[1,2]")(using JsonCodecMaker.make)
      check[mutable.BitSet](mutable.BitSet(2, 1), "[1,2]")(using JsonCodecMaker.make)
      check[immutable.VectorMap[String, Int]](immutable.VectorMap("b" -> 1, "a" -> 2), """{"b":1,"a":2}""")(using JsonCodecMaker.make)
      check[immutable.ListMap[String, Int]](immutable.ListMap("b" -> 1, "a" -> 2), """{"b":1,"a":2}""")(using JsonCodecMaker.make)
      check[immutable.TreeMap[String, Int]](immutable.TreeMap("b" -> 1, "a" -> 2), """{"a":2,"b":1}""")(using JsonCodecMaker.make)
      check[immutable.TreeSeqMap[String, Int]](immutable.TreeSeqMap("b" -> 1, "a" -> 2), """{"b":1,"a":2}""")(using JsonCodecMaker.make)
      check[mutable.LinkedHashMap[String, Int]](mutable.LinkedHashMap("b" -> 1, "a" -> 2), """{"b":1,"a":2}""")(using JsonCodecMaker.make)
      check[mutable.TreeMap[String, Int]](mutable.TreeMap("b" -> 1, "a" -> 2), """{"a":2,"b":1}""")(using JsonCodecMaker.make)
      check[mutable.LongMap[Int]](mutable.LongMap(1L -> 2), """{"1":2}""")(using JsonCodecMaker.make)
      check[mutable.AnyRefMap[String, Int]](mutable.AnyRefMap("a" -> 2), """{"a":2}""")(using JsonCodecMaker.make)
      check[mutable.OpenHashMap[String, Int]](mutable.OpenHashMap("a" -> 2), """{"a":2}""")(using JsonCodecMaker.make)
      check[mutable.CollisionProofHashMap[String, Int]](mutable.CollisionProofHashMap("a" -> 2), """{"a":2}""")(using JsonCodecMaker.make)
      locally {
        given Ordering[Int] = Ordering.Int.reverse
        val codec: JsonValueCodec[immutable.SortedSet[Int]] = JsonCodecMaker.make
        writeToString(readFromString("[1,2]")(using codec))(using codec) shouldBe "[2,1]"
      }
      type Wide = (Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int)
      check[Wide]((1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24), (1 to 24).mkString("[", ",", "]"))(using JsonCodecMaker.make)
    }
    "tell the truth about named and generic tuples" in {
      type User = (id: Int, name: String, tags: List[String], note: Option[String])
      check[User]((id = 1, name = "x", tags = Nil, note = None), """{"id":1,"name":"x"}""")(using JsonCodecMaker.make)
      parseError(readFromString[User]("""{"id":1}""")(using JsonCodecMaker.make)) shouldBe "missing required field \"name\""
      check[(userId: Int)]((userId = 1), """{"user_id":1}""")(using
        JsonCodecMaker.make(CodecMakerConfig.withFieldNameMapper(JsonCodecMaker.enforce_snake_case)))
      check[NamedTuple.Concat[(id: Int), (name: String)]]((id = 1, name = "x"), """{"id":1,"name":"x"}""")(using JsonCodecMaker.make)
      check[NamedTuple.Take[User, 2]]((id = 1, name = "x"), """{"id":1,"name":"x"}""")(using JsonCodecMaker.make)
      check[NamedTuple.Drop[(x: Long, id: Int), 1]]((id = 1), """{"id":1}""")(using JsonCodecMaker.make)
      check[NamedTuple.Zip[(a: Int), (a: String)]]((a = (1, "x")), """{"a":[1,"x"]}""")(using JsonCodecMaker.make)
      check[NamedTuple.DropNames[(id: Int, name: String)]]((1, "x"), """[1,"x"]""")(using JsonCodecMaker.make)
      check[Tuple.Concat[(Int, Int), (String, Int)]]((1, 2, "x", 3), """[1,2,"x",3]""")(using JsonCodecMaker.make)
      check[Tuple.Map[(Int, String), Option]]((Some(1), None), "[1,null]")(using JsonCodecMaker.make)
    }
    "tell the truth about generic classes" in {
      def pageCodec[A](implicit codec: JsonValueCodec[A]): JsonValueCodec[Page[A]] = JsonCodecMaker.make

      given strings: JsonValueCodec[String] = JsonCodecMaker.make
      given ints: JsonValueCodec[Int] = JsonCodecMaker.make
      check(Page(List("x"), Some("y")), """{"items":["x"],"next":"y"}""")(using pageCodec)
      pageCodec[String].getClass shouldBe pageCodec[Int].getClass // the code is generated once
      pageCodec[String] should not be theSameInstanceAs(pageCodec[String])
      compilationError(assertCompiles("def codec[A]: JsonValueCodec[Page[A]] = JsonCodecMaker.make")) should include("JsonValueCodec[_ >: scala.Nothing <: scala.Any]' defined for 'A'")
      check(List(Types.Key[String](1)), "[1]")(using JsonCodecMaker.make)
    }
    "tell the truth about keys of maps" in {
      check(Map(1.5 -> 1), """{"1.5":1}""")(using JsonCodecMaker.make)
      check(Map(BigInt(1) -> 1), """{"1":1}""")(using JsonCodecMaker.make)
      check(Map(true -> 1), """{"true":1}""")(using JsonCodecMaker.make)
      check(Map(new UUID(0, 0) -> 1), """{"00000000-0000-0000-0000-000000000000":1}""")(using JsonCodecMaker.make)
      check(Map(LocalDate.EPOCH -> 1), """{"1970-01-01":1}""")(using JsonCodecMaker.make)
      check(Map(Duration.ZERO -> 1), """{"PT0S":1}""")(using JsonCodecMaker.make)
      check[Map["a", Int]](Map("a" -> 1), """{"a":1}""")(using JsonCodecMaker.make)
      check(Map(Meters(1) -> 1), """{"1.0":1}""")(using JsonCodecMaker.make)
      check(Map(CodecOptionsSpec.Colors.Red -> 1), """{"Red":1}""")(using JsonCodecMaker.make)
      compilationError(assertCompiles("JsonCodecMaker.make[Map[(Int, Int), Int]]")) should include("No implicit 'com.github.plokhotnyuk.jsoniter_scala.core.JsonKeyCodec")
    }
    "tell the truth about classes" in {
      writeToString(new Getters(1, "x"))(using JsonCodecMaker.make) shouldBe """{"id":1,"name":"x"}"""
      compilationError(assertCompiles("JsonCodecMaker.make[NoGetters]")) should include("is private")
      compilationError(assertCompiles("JsonCodecMaker.make[java.io.File]")) should include("JsonValueCodec[_ >: scala.Nothing <: scala.Any]' defined for")
      given lists: JsonValueCodec[Lists] = JsonCodecMaker.make
      readFromString[Lists]("""{"id":5}""").next shouldBe 6
      writeToString(Lists(5)()) shouldBe """{"id":5}"""
      writeToString(Lists(5)(7)) shouldBe """{"id":5,"next":7}"""
      check(List(Meters(1.5)), "[1.5]")(using JsonCodecMaker.make)
      check(List(Types.Id(1)), "[1]")(using JsonCodecMaker.make)
      check[Box[List, Int]](Box(List(1)), """{"value":[1]}""")(using JsonCodecMaker.make)
      check[Base](Base.Leaf(1), """{"type":"Leaf","x":1}""")(using JsonCodecMaker.make)
      check[List[Mixed]](List(Mixed.A, Mixed.B(1)), """[{"type":"A"},{"type":"B","x":1}]""")(using JsonCodecMaker.make)
      check[List[1 | 2]](List(1, 2), "[1,2]")(using JsonCodecMaker.make)
      check[List[true]](List(true), "[true]")(using JsonCodecMaker.make)
      compilationError(assertCompiles("JsonCodecMaker.make[List[Int | String]]")) should include("JsonValueCodec[_ >: scala.Nothing <: scala.Any]' defined for")
      compilationError(assertCompiles("JsonCodecMaker.make[List[Option[Int] | Null]]")) should include("Cannot distinguish different empty values")
    }
    "tell the truth about ready configurations" in {
      import CodecOptionsSpec._
      type Patches = List[Patch]
      val required = Required(Nil, None, Array())
      writeToString(required)(using JsonCodecMaker.makeWithRequiredCollectionFields) shouldBe """{"items":[],"ids":[]}"""
      parseError(readFromString("{}")(using JsonCodecMaker.makeWithRequiredCollectionFields[Required])) shouldBe "missing required field \"items\""
      val statuses = List[Status](Status.Active, Status.Blocked(1))
      writeToString(statuses)(using JsonCodecMaker.makeWithRequiredCollectionFieldsAndNameAsDiscriminatorFieldName) shouldBe
        """[{"name":"Active"},{"name":"Blocked","year":1}]"""
      writeToString(Order(1))(using JsonCodecMaker.makeWithRequiredDefaultFields) shouldBe """{"id":1}"""
      writeToString(Defaults())(using JsonCodecMaker.makeWithRequiredDefaultFields) shouldBe """{"size":1,"items":[1],"note":1}"""
      readFromString("""[{},{"value":null}]""")(using JsonCodecMaker.makeWithSkipNestedOptionValues[Patches]).map(_.value) shouldBe List(None, Some(None))
      // OpenAPI: empty and default values are written, and the discriminator can be in any position
      writeToString(Defaults(1, Nil, None))(using JsonCodecMaker.makeOpenapiLike) should include(""""size":1,"items":[]""")
      writeToString(statuses)(using JsonCodecMaker.makeOpenapiLike("kind")) shouldBe """[{"kind":"Active"},{"kind":"Blocked","year":1}]"""
      readFromString("""{"year":1,"kind":"Blocked"}""")(using JsonCodecMaker.makeOpenapiLike[Status]("kind")) shouldBe Status.Blocked(1)
      writeToString(statuses)(using JsonCodecMaker.makeOpenapiLike("kind", { case x => JsonCodecMaker.simpleClassName(x).toUpperCase })) shouldBe
        """[{"kind":"ACTIVE"},{"kind":"BLOCKED","year":1}]"""
      writeToString(statuses)(using JsonCodecMaker.makeOpenapiLikeWithoutDiscriminator) shouldBe """["Active",{"Blocked":{"year":1}}]"""
      assertCompiles("JsonCodecMaker.makeOpenapiLike[RoutinesSpec.Tree](\"kind\")")
      assertCompiles("JsonCodecMaker.makeOpenapiLikeWithoutDiscriminator[RoutinesSpec.Tree]")
      compilationError(assertCompiles("JsonCodecMaker.makeCirceLike[RoutinesSpec.Tree]")) should include("Recursive type(s) detected")
    }
  }
}
