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

import java.nio.charset.StandardCharsets.UTF_8
import java.time._
import java.util.{LinkedHashMap, Objects, UUID}
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.opt._
import com.github.plokhotnyuk.jsoniter_scala.decimal64.{Decimal64, Decimal64Of}
import com.github.plokhotnyuk.jsoniter_scala.macros.JsonCodecMaker._
import org.scalatest.exceptions.TestFailedException
import scala.annotation.switch
import scala.collection.mutable
import scala.compiletime.{error, requireConst}
import scala.jdk.CollectionConverters._
import scala.language.implicitConversions
import scala.util.hashing.MurmurHash3

opaque type Gram = Double

object Gram {
  inline def apply(x: Double): Gram = x

  extension (x: Gram)
    inline def toDouble: Double = x
}

opaque type Meter <: Double = Double

object Meter {
  inline def apply(x: Double): Meter = x
}

opaque type Year = Int

object Year {
  def apply(x: Int): Option[Year] = if (x > 1900) Some(x) else None

  inline def of(inline x: Int): Year =
    requireConst(x)
    inline if x > 1900 then x else error("expected year > 1900")

  given Conversion[Year, Int] with
    inline def apply(year: Year): Int = year
}

opaque type Price = Decimal64

object Price {
  inline def apply(x: Decimal64): Price = x
}

type Amount = Decimal64

case class Point(x: Int, y: Int)

opaque type Location = Point

type PointAlias = Point

object Location {
  inline def apply(x: Point): Location = x
}

opaque type ReqId <: Option[String] = Option[String]

object ReqId {
  inline def apply(x: Option[String]): ReqId = x

  given JsonValueCodec[ReqId] = JsonCodecMaker.make[Option[String]]
}

opaque type TypedId[T] = Long

object TypedId {
  inline def apply[T](x: Long): TypedId[T] = x
}

opaque type Chain[A] <: List[A] = List[A]

object Chain {
  inline def apply[A](x: A*): Chain[A] = x.toList
}

opaque type Coordinates <: (Int, Int) = (Int, Int)

object Coordinates {
  inline def apply(x: (Int, Int)): Coordinates = x
}

opaque type Scores <: Map[String, Int] = Map[String, Int]

object Scores {
  inline def apply(x: Map[String, Int]): Scores = x
}

opaque type Place <: Point = Point

object Place {
  inline def apply(x: Point): Place = x
}

opaque type OptCount <: Option[Int] = Option[Int]

object OptCount {
  inline def apply(x: Option[Int]): OptCount = x
}

case class IArrays(aa: IArray[IArray[Int]], a: IArray[BigInt])

case class IArrayDefaults(aa: IArray[IArray[Int]] = IArray(IArray[Int](1)), a: IArray[BigInt] = IArray[BigInt](2))

case class NullableProperty(a: Int | Null | String)

case class NullableItem(x: String | Null)

case class NullableProperties(s: String | Null, i: Int | Null, d: Null | BigDecimal, l: List[Int] | Null,
                              c: NullableItem | Null, u: "a" | "b" | Null)

case class NullableDefaults(s: String | Null = "VVV", i: Int | Null = 1, l: List[Int] | Null = List(1))

class NullableDependentDefaults(val a: String)(val b: String | Null = a, val c: List[String] | Null = List(a)):
  override def equals(that: Any): Boolean = that match
    case x: NullableDependentDefaults => a == x.a && b == x.b && c == x.c
    case _ => false

  override def hashCode(): Int = a.hashCode

object NullableTypes:
  type StringOrNull = String | Null
  type LiteralOrNull = "b" | Null
  opaque type OpaqueStringOrNull = String | Null

  def opaqueStringOrNull(x: String | Null): OpaqueStringOrNull = x

case class NullableAliases(s: NullableTypes.StringOrNull | String, l: "a" | NullableTypes.LiteralOrNull)

case class NullableOpaque(x: NullableTypes.OpaqueStringOrNull)

case class NullableArrayDefaults(a: Array[Int] | Null = Array(1, 2), ia: IArray[Int] | Null = IArray(1),
                                 as: Array[Int | Null] = Array[Int | Null](1, null),
                                 aa: Array[Array[Int] | Null] = Array[Array[Int] | Null](Array(1), null))

case class NullableOption(x: Option[Int] | Null)

case class OptionOfNullable(x: Option[Int | Null])

case class NullableRecursive(x: NullableRecursive | Null)

case class NullableRecursiveRoot(x: NullableRecursive | Null)

case class NullableItems(xs: List[String | Null])

case class NonNullableItem(x: NullableItem)

case class DefaultItem(x: Int = 1)

given nullableValueCodec: JsonValueCodec[Int | Null | String] = new JsonValueCodec[Int | Null | String] {
  def decodeValue(in: JsonReader, default: Int | Null | String): Int | Null | String = {
    val t = in.nextToken()
    if (t != 'n') {
      in.rollbackToken()
      if (t == '"') in.readString(null)
      else in.readInt()
    } else {
      in.readNullOrError("", "expected 'Int | Null | String'")
      null
    }
  }

  def encodeValue(x: Int | Null | String, out: JsonWriter): Unit =
    if (x == null) out.writeNull()
    else if (x.isInstanceOf[String]) out.writeVal(x.asInstanceOf[String])
    else out.writeVal(x.asInstanceOf[Int])

  def nullValue: Int | Null | String = null
}

// Borrowed from an amazing work of Matthias Berndt: https://scastie.scala-lang.org/rCmIrOrnRdydyDvWfJRAzw
object FixTypes:
  opaque type Fix[F[_]] = F[Any]

  object Fix:
    def EqPoly[F[_]]: F[Fix[F]] =:= Fix[F] = <:<.refl.asInstanceOf

    extension[F[_]] (fix: Fix[F]) def unfix: F[Fix[F]] = EqPoly[F].flip(fix)

  trait FixCompanion[F[_]]:
    val Eq: F[Fix[F]] =:= Fix[F] = Fix.EqPoly[F]

    def apply(unfix: F[Fix[F]]): Fix[F] = Eq(unfix)

import FixTypes.*

type JsonF[A] = mutable.Buffer[A] | mutable.Map[String, A] | String | Double | Boolean | None.type

type Json = Fix[JsonF]

object Json extends FixCompanion[JsonF]

def obj(values: (String, JsonF[Json] | Json)*): Json =
  val len = values.length
  val map = new LinkedHashMap[String, JsonF[Json] | Json](len << 1, 0.5f)
  var i = 0
  while (i < len) {
    val kv = values(i)
    map.put(kv._1, kv._2)
    i += 1
  }
  Json(Json.Eq.substituteCo[[A] =>> mutable.Map[String, A | Json]](map.asScala))

def arr(values: JsonF[Json] | Json*): Json =
  Json(Json.Eq.substituteCo[[A] =>> mutable.Buffer[A | Json]](mutable.ArrayBuffer[JsonF[Json] | Json](values*)))

case class OptPrimitives(i: Opt[Int], l: Opt[Long], d: Opt[Double], f: Opt[Float], b: Opt[Byte], s: Opt[Short], c: Opt[Char], z: Opt[Boolean], n: Opt[String],
                         m: Opt[Decimal64])

case class OptDefaults(i: Opt[Int] = Opt(1), n: Opt[String] = Opt("VVV"), e: Opt[Int] = Opt.empty)

case class OptNested(o: Opt[OptDefaults] = Opt.empty, xs: List[Opt[Int]] = Nil, as: Opt[List[Int]] = Opt.empty)

case class OptStringified(@stringified i: Opt[Int], @stringified d: Opt[Double], @stringified m: Opt[Decimal64Of["price"]])

case class OptRecursive(x: Opt[OptRecursive])

object OptTypes:
  opaque type Score <: Opt[Int] = Opt[Int]

  def score(x: Opt[Int]): Score = x

case class OptOpaque(s: OptTypes.Score)

case class OptOpaqueDefaults(s: OptTypes.Score = OptTypes.score(Opt(1)))

case class OptArrayDefaults(i: Array[Opt[Int]] = Array(Opt(1)), z: Array[Opt[Boolean]] = Array(Opt(true), Opt.empty),
                            s: Array[Opt[String]] = Array(Opt("VVV")), m: Array[Opt[Decimal64]] = Array(Opt(Decimal64.One)))

case class OptSingle(x: Opt[Int])

class OptDependentDefaults(val x: Int)(val y: Opt[Int] = Opt(x), val z: Opt[Boolean] = Opt(true)):
  override def equals(that: Any): Boolean = that match
    case o: OptDependentDefaults => x == o.x && y === o.y && z === o.z
    case _ => false

  override def hashCode(): Int = x

class JsonCodecMakerNewTypeSpec extends VerifyingSpec {
  val codecOfIArrays = make[IArrays]

  "JsonCodecMaker.make generate codecs which" should {
    "serialize and deserialize immutable arrays" in {
      val json = """{"aa":[[1,2],[3,4]],"a":[1,2,3,4]}"""
      val iArrays = IArrays(IArray(IArray[Int](1, 2), IArray[Int](3, 4)), IArray[BigInt](1, 2, 3, 4))
      verifySer(codecOfIArrays, iArrays, json)
      val parsedObj = readFromString(json)(codecOfIArrays)
      parsedObj.aa shouldBe iArrays.aa
      parsedObj.a shouldBe iArrays.a
    }
    "don't serialize fields of case classes with empty immutable arrays" in {
      val json = """{"aa":[[],[]]}"""
      val iArrays = IArrays(IArray(IArray[Int](), IArray[Int]()), IArray[BigInt]())
      verifySer(codecOfIArrays, iArrays, json)
      val parsedObj = readFromString(json)(codecOfIArrays)
      parsedObj.aa shouldBe iArrays.aa
      parsedObj.a shouldBe iArrays.a
    }
    "serialize fields of case classes with empty immutable arrays when transientEmpty is off" in {
      val json = """{"aa":[[],[]],"a":[]}"""
      val iArrays = IArrays(IArray(IArray[Int](), IArray[Int]()), IArray[BigInt]())
      verifySer(make[IArrays](CodecMakerConfig.withTransientEmpty(false)), iArrays, json)
      val parsedObj = readFromString(json)(codecOfIArrays)
      parsedObj.aa shouldBe iArrays.aa
      parsedObj.a shouldBe iArrays.a
    }
    "don't serialize default values of case classes that defined for fields when the transientDefault flag is on (by default)" in {
      val codecOfDefaults: JsonValueCodec[IArrayDefaults] = make
      verifySer(codecOfDefaults, IArrayDefaults(), "{}")
      verifySer(codecOfDefaults, IArrayDefaults(aa = IArray[IArray[Int]](), a = IArray[BigInt]()), """{}""")
    }
    "don't serialize default values of case classes that defined for fields with null arrays" in {
      case class IArrayNullDefaults(aa: IArray[IArray[Int]] = IArray(null.asInstanceOf[IArray[Int]]),
                                    a: IArray[BigInt] = null.asInstanceOf[IArray[BigInt]])

      verifySer(make[IArrayNullDefaults](CodecMakerConfig.withTransientEmpty(false)), IArrayNullDefaults(), "{}")
    }
    "serialize default values of case classes that defined for fields when the transientDefault flag is off" in {
      verifySer(make[IArrayDefaults](CodecMakerConfig.withTransientDefault(false)),
        IArrayDefaults(), """{"aa":[[1]],"a":[2]}""")
    }
    "serialize empty of case classes that defined for fields when the transientEmpty flag is off" in {
      verifySer(make[IArrayDefaults](CodecMakerConfig.withTransientEmpty(false)),
        IArrayDefaults(aa = IArray[IArray[Int]](), a = IArray[BigInt]()), """{"aa":[],"a":[]}""")
    }
    "serialize and deserialize new collection types" in {
      verifySerDeser(make[collection.mutable.CollisionProofHashMap[String, Int]],
        collection.mutable.CollisionProofHashMap[String, Int]("WWW" -> 1, "VVV" -> 2),
        """{"WWW":1,"VVV":2}""")
      verifySerDeser(make[collection.immutable.TreeSeqMap[String, Int]],
        collection.immutable.TreeSeqMap[String, Int]("WWW" -> 1, "VVV" -> 2),
        """{"WWW":1,"VVV":2}""")
      verifySerDeser(make[collection.immutable.VectorMap[String, Int]],
        collection.immutable.VectorMap[String, Int]("WWW" -> 1, "VVV" -> 2),
        """{"WWW":1,"VVV":2}""")
      verifySerDeser(make[collection.immutable.LazyList[Int]],
        collection.immutable.LazyList[Int](1, 2), """[1,2]""")
      verifySerDeser(make[collection.mutable.Stack[Int]],
        collection.mutable.Stack[Int](1, 2), """[1,2]""")
      verifySerDeser(make[collection.mutable.ArrayDeque[Int]],
        collection.mutable.ArrayDeque[Int](1, 2), """[1,2]""")
      verifySer(make[collection.mutable.PriorityQueue[Int]],
        collection.mutable.PriorityQueue[Int](2,1), """[2,1]""")
      verifyDeserByCheck(make[collection.mutable.PriorityQueue[Int]],
        """[2,1]""", (x: collection.mutable.PriorityQueue[Int]) => x.toList shouldBe List(2, 1))
      verifySerDeser(make[collection.immutable.ArraySeq[Int]],
        collection.immutable.ArraySeq[Int](1, 2), """[1,2]""")
      verifySerDeser(make[collection.immutable.ArraySeq[Int]],
        collection.immutable.ArraySeq.untagged[Int](1, 2), """[1,2]""")
      verifySerDeser(make[collection.immutable.ArraySeq[String]],
        collection.immutable.ArraySeq.untagged[String]("VVV", "WWW"), """["VVV","WWW"]""")
      verifySerDeser(make[collection.mutable.ArraySeq[Int]],
        collection.mutable.ArraySeq[Int](1, 2), """[1,2]""")
      verifySerDeser(make[collection.mutable.ArraySeq[Int]],
        collection.mutable.ArraySeq.untagged[Int](1, 2), """[1,2]""")
      verifySerDeser(make[collection.mutable.ArraySeq[String]],
        collection.mutable.ArraySeq.untagged[String]("VVV", "WWW"), """["VVV","WWW"]""")
    }
    "don't generate codecs for union types, except unions of literals of the same type, with proper compilation error" in {
      assert(intercept[TestFailedException](assertCompiles {
        """type AB1 = "A" | "B" | 1
          |JsonCodecMaker.make[AB1]""".stripMargin
      }).getMessage.contains {
        """No implicit 'com.github.plokhotnyuk.jsoniter_scala.core.JsonValueCodec[_ >: scala.Nothing <: scala.Any]' defined for '"A" | "B" | 1'."""
      })
    }
    "serialize and deserialize Scala3 opaque types" in {
      case class Planet(@stringified radius: Meter, mass: Gram)

      verifySerDeser(make[Meter], Meter(6.37814e6), "6378140.0")
      verifySerDeser(make[Gram](CodecMakerConfig.withIsStringified(true)), Gram(5.976e+27), """"5.976E27"""")
      verifySerDeser(make[Array[Meter]], Array(Meter(6.37814e6)), "[6378140.0]")
      verifySerDeser(make[Array[Gram]], Array(Gram(5.976e+27)), "[5.976E27]")
      verifySerDeser(make[Map[Meter, Gram]], Map(Meter(6.37814e6) -> Gram(5.976e+27)), """{"6378140.0":5.976E27}""")
      verifySerDeser(make[Planet], Planet(Meter(6.37814e6), Gram(5.976e+27)), """{"radius":"6378140.0","mass":5.976E27}""")
      verifySerDeser(make[Planet](CodecMakerConfig.withDeriveNestedClasses(false)), Planet(Meter(6.37814e6), Gram(5.976e+27)),
        """{"radius":"6378140.0","mass":5.976E27}""")
      verifySerDeser(make[Map[Meter, Gram]](CodecMakerConfig.withDeriveNestedClasses(false)),
        Map(Meter(6.37814e6) -> Gram(5.976e+27)), """{"6378140.0":5.976E27}""")
    }
    "serialize and deserialize generic Scala3 opaque types" in {
      case class User(id: TypedId[User], friends: Chain[TypedId[User]], names: Map[TypedId[User], String], @stringified ref: TypedId[User])

      verifySerDeser(make[TypedId[String]], TypedId[String](1L), "1")
      verifySerDeser(make[Array[TypedId[String]]], Array(TypedId[String](1L), TypedId[String](2L)), "[1,2]")
      verifySerDeser(make[Chain[Int]], Chain(1, 2), "[1,2]")
      verifySerDeser(make[User], User(TypedId(1L), Chain(TypedId(2L)), Map(TypedId[User](2L) -> "VVV"), TypedId(3L)),
        """{"id":1,"friends":[2],"names":{"2":"VVV"},"ref":"3"}""")
    }
    "serialize and deserialize Scala3 opaque types with upper bounds of tuples, collections, classes, and options" in {
      case class Game(at: Coordinates, scores: Scores, place: Place, count: OptCount, max: OptCount = OptCount(Some(3)))

      verifySerDeser(make[Coordinates], Coordinates((1, 2)), "[1,2]")
      verifySerDeser(make[Scores], Scores(Map("VVV" -> 1)), """{"VVV":1}""")
      verifySerDeser(make[Place], Place(Point(1, 2)), """{"x":1,"y":2}""")
      verifySerDeser(make[OptCount], OptCount(Some(1)), "1")
      verifySerDeser(make[Game], Game(Coordinates((1, 2)), Scores(Map("VVV" -> 1)), Place(Point(3, 4)), OptCount(Some(5))),
        """{"at":[1,2],"scores":{"VVV":1},"place":{"x":3,"y":4},"count":5}""")
      verifySerDeser(make[Game], Game(Coordinates((1, 2)), Scores(Map.empty), Place(Point(3, 4)), OptCount(None), OptCount(Some(6))),
        """{"at":[1,2],"place":{"x":3,"y":4},"max":6}""")
    }
    "serialize and deserialize intersections with Scala3 opaque types that are used for tagging" in {
      import Tags._

      trait Tag

      case class Node(id: Int @@ Tag, name: String @@ Tag, point: Point @@ Tag, weights: Map[String @@ Tag, Long @@ Tag],
                      parentId: Option[Int @@ Tag] = None)

      verifySerDeser(make[Int @@ Tag], tag[Tag](1), "1")
      verifySerDeser(make[List[Int @@ Tag]], List(tag[Tag](1), tag[Tag](2)), "[1,2]")
      verifySerDeser(make[Node], Node(tag[Tag](1), tag[Tag]("VVV"), tag[Tag](Point(1, 2)), Map(tag[Tag]("WWW") -> tag[Tag](3L)),
        Some(tag[Tag](4))), """{"id":1,"name":"VVV","point":{"x":1,"y":2},"weights":{"WWW":3},"parentId":4}""")
    }
    "serialize and deserialize Decimal64 values and opaque types or type aliases of them" in {
      def d(x: String): Decimal64 = Decimal64.fromBigDecimal(new java.math.BigDecimal(x))

      case class Order(price: Price, @stringified amount: Amount = d("1"), discount: Option[Decimal64] = None)

      case class Arrays(a: Array[Decimal64] = Array(d("1.0")), aa: Array[Array[Decimal64]] = Array(Array(d("2"))))

      verifySerDeser(make[Decimal64], d("-1.10"), "-1.1")
      verifyDeser(make[Decimal64], d("-1.1"), "-1.10") // parsed values are canonized
      verifyDeser(make[Decimal64], d("0"), "-0.00")
      verifySerDeser(make[Decimal64], d("100"), "100")
      verifySerDeser(make[Decimal64], d("10000000"), "1E+7")
      verifySerDeser(make[Decimal64](CodecMakerConfig.withIsStringified(true)), d("1.10"), """"1.1"""")
      verifyDeser(make[Decimal64](CodecMakerConfig.withAllowStringifiedNumbers(true)), d("1.10"), """"1.10"""")
      verifyDeser(make[Decimal64], d("1.234567890123456"), "1.2345678901234565")
      verifySerDeser(make[Price], Price(d("9999999999999999")), "9.999999999999999E+15")
      verifySerDeser(make[Array[Decimal64]], Array(d("0.1"), d("0")), "[0.1,0]")
      val default = new Array[Decimal64](1) // new arrays are filled by `0L` bits
      verifySer(make[Array[Decimal64]], default, "[0]")
      verifySer(make[Decimal64](CodecMakerConfig.withIsStringified(true)), default(0), """"0"""")
      verifySer(make[Map[Decimal64, Decimal64]], Map(default(0) -> default(0)), """{"0":0}""")
      verifySerDeser(make[List[Price]], List(Price(d("0.1"))), "[0.1]")
      verifySerDeser(make[Map[Decimal64, Price]], Map(d("1.5") -> Price(d("2.50"))), """{"1.5":2.5}""")
      verifySerDeser(make[Map[Price, Amount]], Map(Price(d("1.5")) -> d("2.50")), """{"1.5":2.5}""")
      verifyDeser(make[Map[Decimal64, Price]], Map(d("1.5") -> Price(d("2.5"))), """{"1.50":2.50}""")
      verifySerDeser(make[scala.collection.immutable.SortedMap[Decimal64, Int]],
        scala.collection.immutable.SortedMap(d("10") -> 2, d("9.5") -> 1), """{"9.5":1,"10":2}""")
      verifySerDeser(make[Order], Order(Price(d("9.99")), d("3"), Some(d("0.05"))),
        """{"price":9.99,"amount":"3","discount":0.05}""")
      verifySerDeser(make[Order], Order(Price(d("9.99"))), """{"price":9.99}""")

      type Length = Decimal64Of["m"]

      case class Room(length: Length, @stringified width: Length = d("1").as["m"], area: Option[Decimal64Of["m2"]] = None)

      def m(x: String): Length = d(x).as["m"]

      verifySerDeser(make[Length], m("-1.10"), "-1.1")
      verifySerDeser(make[Array[Length]], Array(m("0.1"), m("0")), "[0.1,0]")
      verifySerDeser(make[Array[Decimal64Of["m"]]], Array(m("0.1"), m("0")), "[0.1,0]")
      verifySerDeser(make[Map[Length, List[Length]]], Map(m("1.5") -> List(m("2.50"))), """{"1.5":[2.5]}""")
      verifySerDeser(make[Room], Room(m("5.0"), m("3"), Some(d("15").as["m2"])), """{"length":5,"width":"3","area":15}""")
      verifySerDeser(make[Room], Room(m("5")), """{"length":5}""")
      verifySerDeser(make[Order](CodecMakerConfig.withDeriveNestedClasses(false)), Order(Price(d("9.99"))), """{"price":9.99}""")
      val codecOfArrays: JsonValueCodec[Arrays] = make
      verifySer(codecOfArrays, Arrays(), "{}")
      verifySer(codecOfArrays, Arrays(Array(d("1.00")), Array(Array(d("2"), d("3")))), """{"aa":[[2,3]]}""") // `1.00` is equal to the default value
      Decimal64.toUnderlying(make[Decimal64].nullValue) shouldBe Decimal64.toUnderlying(Decimal64.fromInt(0))
      verifyDeserError(make[Decimal64], """"1.10"""", "illegal number, offset: 0x00000000")
    }
    "serialize and deserialize Scala3 opaque types using custom value codecs" in {
      case class Period(start: Year, end: Year)

      given yearCodec: JsonValueCodec[Year] = new JsonValueCodec[Year] {
        def decodeValue(in: JsonReader, default: Year): Year = Year(in.readInt()) match {
          case x: Some[Year] => x.value
          case _ => in.decodeError("expected year > 1900")
        }

        def encodeValue(x: Year, out: JsonWriter): Unit = out.writeVal(x)

        val nullValue: Year = null.asInstanceOf[Year]
      }
      verifySerDeser(make[Period], Period(Year.of(1976), Year.of(2022)), """{"start":1976,"end":2022}""")
      verifySerDeser(make[Array[Year]], Array(Year.of(1976)), "[1976]")

      case class Request(id: ReqId, optId: ReqId = ReqId(Some("VVV")))

      verifySerDeser(make[Request], Request(ReqId(Some("WWW"))), """{"id":"WWW"}""")
      verifySerDeser(make[Request], Request(ReqId(None)), """{}""")
      verifySerDeser(make[Request], Request(ReqId(None), ReqId(Some("XXX"))), """{"optId":"XXX"}""")
      verifySerDeser(make[Request](CodecMakerConfig.withTransientNone(false)), Request(ReqId(None)), """{"id":null}""")

      given pointCodec: JsonValueCodec[Point] = make[Point](CodecMakerConfig.withDeriveNestedClasses(false))

      case class Trip(from: Location, to: Option[Location])

      verifySerDeser(make[Trip](CodecMakerConfig.withDeriveNestedClasses(false)),
        Trip(Location(Point(1, 2)), Some(Location(Point(3, 4)))), """{"from":{"x":1,"y":2},"to":{"x":3,"y":4}}""")

      case class Route(points: List[PointAlias])

      verifySerDeser(make[Route](CodecMakerConfig.withDeriveNestedClasses(false)), Route(List(Point(1, 2))),
        """{"points":[{"x":1,"y":2}]}""")

      given JsonValueCodec[Decimal64] = new JsonValueCodec[Decimal64] {
        def decodeValue(in: JsonReader, default: Decimal64): Decimal64 = Decimal64.fromInt(in.readInt())

        def encodeValue(x: Decimal64, out: JsonWriter): Unit = out.writeVal(x.toInt)

        val nullValue: Decimal64 = Decimal64.fromInt(0)
      }
      verifySer(make[List[Price]], List(Price(Decimal64.fromLong(1L))), "[1]")
    }
    "don't generate codecs for opaque types of nested classes without implicit codecs when derivation of nested classes is turned off" in {
      def message(tpe: String): String =
        s"No implicit 'com.github.plokhotnyuk.jsoniter_scala.core.JsonValueCodec[_ >: scala.Nothing <: scala.Any]' defined for '$tpe'. " +
          "Please provide an implicitly accessible codec for it or turn on the " +
          "'com.github.plokhotnyuk.jsoniter_scala.macros.CodecMakerConfig.deriveNestedClasses' option."

      assert(intercept[TestFailedException](assertCompiles {
        """case class Trip(from: Location)
          |
          |JsonCodecMaker.make[Trip](CodecMakerConfig.withDeriveNestedClasses(false))""".stripMargin
      }).getMessage.contains(message("com.github.plokhotnyuk.jsoniter_scala.macros.Point")))
      assert(intercept[TestFailedException](assertCompiles {
        """case class Trip(from: Location)
          |
          |JsonCodecMaker.make[Trip](CodecMakerConfig.withDeriveNestedClasses(false).withEncodingOnly(true))""".stripMargin
      }).getMessage.contains(message("com.github.plokhotnyuk.jsoniter_scala.macros.Point")))
      assert(intercept[TestFailedException](assertCompiles {
        """case class Route(p: PointAlias)
          |
          |JsonCodecMaker.make[Route](CodecMakerConfig.withDeriveNestedClasses(false))""".stripMargin
      }).getMessage.contains(message("com.github.plokhotnyuk.jsoniter_scala.macros.Point")))
      assert(intercept[TestFailedException](assertCompiles {
        """case class Route(p: PointAlias)
          |
          |JsonCodecMaker.make[Route](CodecMakerConfig.withDeriveNestedClasses(false).withEncodingOnly(true))""".stripMargin
      }).getMessage.contains(message("com.github.plokhotnyuk.jsoniter_scala.macros.Point")))
    }
    "serialize and deserialize a Scala3 union type using a custom codec" in {
      type Value = String | Boolean | Double

      given JsonValueCodec[Value] = new JsonValueCodec[Value] {
        override val nullValue: Value = null.asInstanceOf[Value]

        override def decodeValue(in: JsonReader, default: Value): Value =
          val x = in.nextToken()
          in.rollbackToken()
          if (x == '"') in.readString(null)
          else if (x == 't' || x == 'f') in.readBoolean()
          else in.readDouble()

        override def encodeValue(x: Value, out: JsonWriter): Unit = x match
          case s: String => out.writeVal(s)
          case b: Boolean => out.writeVal(b)
          case d: Double => out.writeVal(d)
      }

      sealed trait Base[T]:
        val t: T

      case class A[T](a: T) extends Base[T]:
        override val t: T = a

      case class B[T](b: T) extends Base[T]:
        override val t: T = b

      case class Group(lst: List[Base[Value]])

      object Group:
        given JsonValueCodec[Base[Value]] = make
        given JsonValueCodec[Group] = make(CodecMakerConfig.withInlineOneValueClasses(true))

      val group = Group(List(A("Hi"), B("Bye"), A(3.4), B(4.5), A(true), B(false)))
      verifySerDeser(summon[JsonValueCodec[Group]], group,
        """[{"type":"A","a":"Hi"},{"type":"B","b":"Bye"},{"type":"A","a":3.4},{"type":"B","b":4.5},{"type":"A","a":true},{"type":"B","b":false}]""")
    }
    "serialize and deserialize a Scala3 union type using a custom codec with setMark, resetMark, and rollbackToMark calls" in {
      implicit val intOrBigDecimalCodec: JsonValueCodec[Int | BigDecimal] =
        new JsonValueCodec[Int | BigDecimal]:
          def decodeValue(in: JsonReader, default: Int | BigDecimal): Int | BigDecimal =
            in.setMark()
            try {
              val a = in.readInt()
              in.resetMark()
              a
            } catch { // use this approach wisely taking in account cost of failed parsing with exception throwing and catching
              case _: JsonReaderException =>
                in.rollbackToMark()
                in.readBigDecimal(null)
            }

          def encodeValue(x: Int | BigDecimal, out: JsonWriter): Unit =
            if (x.isInstanceOf[BigDecimal]) out.writeVal(x.asInstanceOf[BigDecimal])
            else out.writeVal(x.asInstanceOf[Int])

          def nullValue: Int | BigDecimal = null.asInstanceOf[Int | BigDecimal]

      verifySerDeser(summon[JsonValueCodec[Int | BigDecimal]], 1, "1")
      verifySerDeser(summon[JsonValueCodec[Int | BigDecimal]], BigDecimal("1" * 33), "1" * 33)
    }
    "serialize and deserialize recursive Scala3 union types using a custom value codec" in {
      val jsonCodec: JsonValueCodec[Json] = new JsonValueCodec[Json] {
        def decodeValue(in: JsonReader, default: Json): Json = decode(in, 128)

        def encodeValue(x: Json, out: JsonWriter): Unit = encode(x, out, 128)

        val nullValue: Json = Json(None)

        private def decode(in: JsonReader, depth: Int): Json = Json {
          val b = in.nextToken()
          if (b == '"') {
            in.rollbackToken()
            in.readString(null)
          } else if (b == 't' || b == 'f') {
            in.rollbackToken()
            in.readBoolean()
          } else if ((b >= '0' && b <= '9') || b == '-') {
            in.rollbackToken()
            in.readDouble()
          } else if (b == '[') {
            if (depth <= 0) in.decodeError("depth limit exceeded")
            val arr = new mutable.ArrayBuffer[Json](4)
            if (!in.isNextToken(']')) {
              in.rollbackToken()
              val dp = depth - 1
              while ({
                arr += decode(in, dp)
                in.isNextToken(',')
              }) ()
              if (!in.isCurrentToken(']')) in.arrayEndOrCommaError()
            }
            arr
          } else if (b == '{') {
            if (depth <= 0) in.decodeError("depth limit exceeded")
            val obj = new LinkedHashMap[String, Json](8, 0.5f)
            if (!in.isNextToken('}')) {
              in.rollbackToken()
              val dp = depth - 1
              while ({
                obj.put(in.readKeyAsString(), decode(in, dp))
                in.isNextToken(',')
              }) ()
              if (!in.isCurrentToken('}')) in.objectEndOrCommaError()
            }
            obj.asScala
          } else in.readNullOrError(None, "expected JSON value")
        }

        private def encode(x: Json, out: JsonWriter, depth: Int): Unit = x match
          case str: String => out.writeVal(str)
          case b: Boolean => out.writeVal(b)
          case d: Double => out.writeVal(d)
          case arr: mutable.Buffer[Json] =>
            if (depth <= 0) out.encodeError("depth limit exceeded")
            out.writeArrayStart()
            val dp = depth - 1
            val l = arr.size
            var i = 0
            while (i < l) {
              encode(arr(i), out, dp)
              i += 1
            }
            out.writeArrayEnd()
          case obj: mutable.Map[String, Json] =>
            if (depth <= 0) out.encodeError("depth limit exceeded")
            out.writeObjectStart()
            val dp = depth - 1
            val it = obj.iterator
            while (it.hasNext) {
              val kv = it.next()
              out.writeKey(kv._1)
              encode(kv._2, out, dp)
            }
            out.writeObjectEnd()
          case _ => out.writeNull()
      }

      verifySerDeser(jsonCodec, arr("VVV", 1.2, true, obj("WWW" -> None, "XXX" -> 777)),
        """["VVV",1.2,true,{"WWW":null,"XXX":777.0}]""")
    }
    "serialize and deserialize case class with union types having null value (default behavior)" in {
      verifySerDeser(make[List[NullableProperty]],
        List(NullableProperty(null), NullableProperty(1), NullableProperty("VVV")),
        """[{"a":null},{"a":1},{"a":"VVV"}]""")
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
    "don't generate codecs for types with different empty values that cannot be distinguished in JSON" in {
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[List[Option[Int] | Null]]"""
      }).getMessage.contains("Cannot distinguish different empty values of"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[Option[String | Null]]"""
      }).getMessage.contains("Cannot distinguish different empty values of"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[NullableOption]"""
      }).getMessage.contains("Cannot distinguish different empty values of"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[OptionOfNullable]"""
      }).getMessage.contains("Cannot distinguish different empty values of"))
    }
    "don't generate codecs for recursive types that are unions with null by default" in {
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[NullableRecursive | Null]"""
      }).getMessage.contains("Recursive type(s) detected"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[List[NullableRecursive | Null]]"""
      }).getMessage.contains("Recursive type(s) detected"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[NullableRecursiveRoot]"""
      }).getMessage.contains("Recursive type(s) detected"))
      verifySerDeser(make[NullableRecursiveRoot](CodecMakerConfig.withAllowRecursiveTypes(true)),
        NullableRecursiveRoot(NullableRecursive(null)), """{"x":{"x":null}}""")
    }
    "serialize and deserialize case class with union types having null value (transient null behavior)" in {
      verifySerDeser(make[List[NullableProperty]](CodecMakerConfig.withTransientNull(true)),
        List(NullableProperty(null), NullableProperty(1), NullableProperty("VVV")),
        """[{},{"a":1},{"a":"VVV"}]""")
    }
    "serialize and deserialize case class with union types having null and default values (transient null behavior)" in {
      case class NullablePropertyWithDefault(a: Int | Null | String = 1)

      verifySer(make[List[NullablePropertyWithDefault]](CodecMakerConfig.withTransientNull(true)),
        List(NullablePropertyWithDefault(null), NullablePropertyWithDefault(1), NullablePropertyWithDefault("VVV")),
        """[{},{},{"a":"VVV"}]""")
    }
    "serialize and deserialize case class with union types having null value (circe-like behavior)" in {
      verifySerDeser(makeCirceLike[List[NullableProperty]],
        List(NullableProperty(null), NullableProperty(1), NullableProperty("VVV")),
        """[{"a":null},{"a":1},{"a":"VVV"}]""")
      verifySerDeser(makeCirceLikeSnakeCased[List[NullableProperty]],
        List(NullableProperty(null), NullableProperty(1), NullableProperty("VVV")),
        """[{"a":null},{"a":1},{"a":"VVV"}]""")
    }
    "don't generate codecs for non-concrete ADTs with at least one free type parameter" in {
      assert(intercept[TestFailedException](assertCompiles {
        """sealed trait TypeBase[T]
          |
          |object TypeBase:
          |  given TypeBase[Int] = new TypeBase[Int] {}
          |  given TypeBase[String] = new TypeBase[String] {}
          |
          |sealed trait Base[T: TypeBase]:
          |  val t: T
          |
          |case class A[T: TypeBase](a: T) extends Base[T]:
          |  override val t: T = a
          |
          |case class B[T: TypeBase](b: T) extends Base[T]:
          |  override val t: T = b
          |
          |JsonCodecMaker.make[Base[_]]
          |""".stripMargin
      }).getMessage.contains {
        "Only concrete (no free type parameters) Scala classes & objects are supported for ADT leaf classes."
      })
    }
    "serialize and deserialize case classes with Opt values" in {
      val empty: Opt[Int] = Opt.empty
      val codecOfPrimitives = make[OptPrimitives]
      verifySerDeser(codecOfPrimitives,
        OptPrimitives(Opt(Int.MaxValue), Opt(Long.MaxValue), Opt(1.5), Opt(-0.0f), Opt(Byte.MaxValue), Opt(1: Short), Opt('V'), Opt(false), Opt(""),
          Opt(Decimal64.fromString("-1.1"))),
        """{"i":2147483647,"l":9223372036854775807,"d":1.5,"f":-0.0,"b":127,"s":1,"c":"V","z":false,"n":"","m":-1.1}""")
      val emptyPrimitives = OptPrimitives(Opt.empty, Opt.empty, Opt.empty, Opt.empty, Opt.empty, Opt.empty, Opt.empty, Opt.empty, Opt.empty,
        Opt.empty)
      verifySerDeser(codecOfPrimitives, emptyPrimitives, "{}")
      verifyDeser(codecOfPrimitives, emptyPrimitives,
        """{"i":null,"l":null,"d":null,"f":null,"b":null,"s":null,"c":null,"z":null,"n":null,"m":null}""")
      verifySer(make[OptPrimitives](CodecMakerConfig.withTransientNone(false)), emptyPrimitives,
        """{"i":null,"l":null,"d":null,"f":null,"b":null,"s":null,"c":null,"z":null,"n":null,"m":null}""")
      verifyDeserError(codecOfPrimitives, """{"i":-2147483648}""", "illegal value, offset: 0x0000000f")
      verifyDeserError(codecOfPrimitives, """{"l":-9223372036854775808}""", "illegal value, offset: 0x00000018")
      verifyDeserError(codecOfPrimitives, """{"m":1.x}""", "illegal number, offset: 0x00000007")
      verifyDeserError(codecOfPrimitives, """{"i":nulx}""", "expected value or null, offset: 0x00000008")
      verifyDeserError(codecOfPrimitives, """{"i":2147483648}""", "value is too large for int, offset: 0x0000000e")
      val codecOfDefaults = make[OptDefaults]
      verifySerDeser(codecOfDefaults, OptDefaults(), "{}")
      verifySerDeser(codecOfDefaults, OptDefaults(Opt(2), Opt("WWW"), Opt(3)), """{"i":2,"n":"WWW","e":3}""")
      verifyDeser(make[OptDefaults](CodecMakerConfig.withUseDefaultForNullOrEmpty(false)), OptDefaults(Opt.empty, Opt.empty), """{"i":null,"n":null}""")
      verifySer(codecOfDefaults, OptDefaults(Opt.empty, Opt.empty), "{}")
      verifySer(make[OptDefaults](CodecMakerConfig.withTransientNone(false)), OptDefaults(Opt.empty, Opt.empty), """{"i":null,"n":null}""")
      verifySer(make[OptDefaults](CodecMakerConfig.withTransientDefault(false)), OptDefaults(), """{"i":1,"n":"VVV"}""")
      verifyDeser(codecOfDefaults, OptDefaults(), """{"i":null,"n":null}""")
      verifyDeser(make[OptSingle](CodecMakerConfig.withCheckFieldDuplication(false)), OptSingle(Opt.empty), """{"x":1,"x":null}""")
      verifyDeser(make[OptDefaults](CodecMakerConfig.withCheckFieldDuplication(false)), OptDefaults(), """{"i":2,"i":null}""")
      verifyDeser(make[OptDependentDefaults], new OptDependentDefaults(1)(), """{"x":1,"y":null,"z":null}""")
      verifyDeser(make[OptDependentDefaults], new OptDependentDefaults(1)(), """{"x":1}""")
      verifyDeser(make[OptDependentDefaults](CodecMakerConfig.withUseDefaultForNullOrEmpty(false)),
        new OptDependentDefaults(1)(Opt.empty, Opt(false)), """{"x":1,"y":null,"z":false}""")
      verifySerDeser({
        given JsonValueCodec[Opt[Int]] = make[Opt[Int]]
        make[List[OptSingle]]
      }, List(OptSingle(empty), OptSingle(Opt(1))), """[{},{"x":1}]""")
      verifySerDeser(make[List[OptOpaque]], List(OptOpaque(OptTypes.score(empty)), OptOpaque(OptTypes.score(Opt(1)))), """[{},{"s":1}]""")
      verifySer(make[List[OptOpaqueDefaults]], List(OptOpaqueDefaults(), OptOpaqueDefaults(OptTypes.score(Opt(2)))), """[{},{"s":2}]""")
      verifySer(make[OptArrayDefaults], OptArrayDefaults(), "{}")
      verifySer(make[OptArrayDefaults], OptArrayDefaults(Array(empty), Array(Opt(false), Opt.empty), Array(Opt.empty),
        Array(Opt(Decimal64.Zero), Opt.empty)), """{"i":[null],"z":[false,null],"s":[null],"m":[0,null]}""")
      verifySer(make[Array[Opt[Decimal64]]], new Array[Opt[Decimal64]](1), "[0]") // new arrays are filled by `0L` bits
      verifySerDeser(make[OptNested], OptNested(Opt(OptDefaults(e = Opt(1))), List(Opt(1), empty), Opt(List(1, 2))),
        """{"o":{"e":1},"xs":[1,null],"as":[1,2]}""")
      verifySerDeser(make[OptStringified], OptStringified(Opt(1), Opt(1.5), Opt(Decimal64.fromString("2.5").as["price"])),
        """{"i":"1","d":"1.5","m":"2.5"}""")
      verifySerDeser(make[OptRecursive](CodecMakerConfig.withAllowRecursiveTypes(true)), OptRecursive(Opt(OptRecursive(Opt.empty))), """{"x":{}}""")
      verifySerDeser(make[Opt[Int]], Opt(1), "1")
      verifySerDeser(make[Opt[Int]], empty, "null")
      verifySerDeser(make[Map[String, Opt[Double]]], Map("a" -> Opt(1.5), "b" -> Opt.empty[Double]), """{"a":1.5,"b":null}""")
    }
    "don't generate codecs for Opt with unsupported or recursive types" in {
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[Opt[Opt[Int]]]"""
      }).getMessage.contains("No implicit 'com.github.plokhotnyuk.jsoniter_scala.core.JsonValueCodec[_ >: scala.Nothing <: scala.Any]' defined for"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[OptRecursive]"""
      }).getMessage.contains("Recursive type(s) detected"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[List[Opt[Int] | Null]]"""
      }).getMessage.contains("Cannot distinguish different empty values of"))
    }
  }
}
