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
import java.util.{Objects, UUID}
import com.github.plokhotnyuk.jsoniter_scala.core.{JsonValueCodec, _}
import com.github.plokhotnyuk.jsoniter_scala.macros.JsonCodecMaker._
import org.scalatest.exceptions.TestFailedException

import java.util.concurrent.ThreadLocalRandom
import scala.annotation.switch
import scala.util.control.NonFatal
import scala.util.hashing.MurmurHash3

case class UserId(id: String) extends AnyVal

case class OrderId(value: Int) extends AnyVal

case class UserIds(l: List[String]) extends AnyVal

object Alias {
  type I = Int

  type S = String

  case class UserId(id: S) extends AnyVal

  case class OrderId(value: I) extends AnyVal
}

object Generic {
  case class UserId[S](id: S) extends AnyVal

  case class OrderId[I](value: I) extends AnyVal
}

object UserId2 {
  type Opaque = Base with Tag

  type Base = Any {
    type Hack
  }

  trait Tag

  object Opaque {
    def apply(value: String): Opaque = value.asInstanceOf[Opaque]

    def unapply(userId: Opaque): Option[String] = Option(userId).map(_.value)
  }

  final implicit class Ops(private val userId: Opaque) extends AnyVal {
    def value: String = userId.asInstanceOf[String]
  }
}

object OrderId2 {
  type Opaque = Base with Tag

  type Base = Any {
    type Hack
  }

  trait Tag

  object Opaque {
    def apply(value: Int): Opaque = value.asInstanceOf[Opaque]

    def unapply(orderId: Opaque): Option[Int] = Option(orderId).map(_.value)
  }

  final implicit class Ops(private val orderId: Opaque) extends AnyVal {
    def value: Int = orderId.asInstanceOf[Int]
  }
}

case class Id[A](id: A) extends AnyVal

sealed trait Weapon extends Product with Serializable

object Weapon {
  case object Axe extends Weapon

  case object Sword extends Weapon
}

case class Primitives(b: Byte, s: Short, i: Int, l: Long, bl: Boolean, ch: Char, dbl: Double, f: Float)

case class StandardTypes(s: String, bi: BigInt, bd: BigDecimal)

case class JavaEnums(l: Level, il: Levels.InnerLevel)

case class JavaTypes(uuid: UUID)

object LocationType extends Enumeration {
  type LocationType = Value

  val IP, GPS: LocationType = Value

  def extra(name: String): LocationType = Value(nextId, name)
}

object CelestialBody extends Enumeration {
  type CelestialBody = Value

  val Sun, Moon, Mercury, Venus, Earth, Mars, Jupiter, Saturn, Uranus, Neptune: CelestialBody = Value
  private val Vesta: CelestialBody = Value("Vesta")
  protected val Pallas: CelestialBody = Value("Pallas")
  private[this] val Hygiea: CelestialBody = Value("Hygiea")
  private[macros] val Juno: CelestialBody = Value("Juno")
  lazy val Halley: CelestialBody = Value("Halley")
  var Encke: CelestialBody = Value

  def extra(name: String): CelestialBody = Value(nextId, name)
}

object CardRank extends Enumeration {
  type CardRank = Value

  val Two: CardRank = Value("2")
  val Ace: CardRank = Value("A")
  val King: CardRank = Value("King")
  val K: CardRank = King
  val Queen: CardRank = Value("Jack")
  val Jack: CardRank = Value("Queen")
}

object Bird extends Enumeration {
  type Bird = Value

  val `Ñandú`, Emu: Bird = Value
}

object SpectralClass extends Enumeration {
  type SpectralClass = Value

  val O: SpectralClass = Value(0, "O")
  val G: SpectralClass = Value(5, "G")

  def extra(id: Int, name: String): SpectralClass = Value(id, name)
}

object Temperature extends Enumeration {
  type Temperature = Value

  val Cold: Temperature = Value(-1)
  val Hot: Temperature = Value(1)
}

case class Enums(lt: LocationType.LocationType)

case class Enums2(@stringified lt: LocationType.LocationType)

case class Options(
  os: Option[String],
  obi: Option[BigInt],
  osi: Option[Set[Int]],
  ol: Option[Long],
  ojl: Option[java.lang.Long],
  ost: Option[StandardTypes])

case class Tuples(t1: (Int, Double, List[Char]), t2: (String, BigInt, Option[LocationType.LocationType]))

case class Arrays(aa: Array[Array[Int]], a: Array[BigInt])

case class Iterators(s: Iterator[Iterator[String]], i: Iterator[Int])

case class MutableMaps(
  hm: collection.mutable.HashMap[Boolean, collection.mutable.AnyRefMap[BigDecimal, Int]],
  m: collection.mutable.Map[Float, collection.mutable.ListMap[BigInt, String]],
  ohm: collection.mutable.OpenHashMap[Double, collection.mutable.LinkedHashMap[Short, Double]])

case class ImmutableMaps(
  m: Map[Int, Double],
  hm: collection.immutable.HashMap[String, collection.immutable.ListMap[Char, BigInt]],
  sm: collection.immutable.SortedMap[Long, collection.immutable.TreeMap[Byte, Float]])

case class EmptyMaps(im: collection.immutable.Map[String, Int], mm: collection.mutable.Map[Long, Int])

case class MutableIterables(
  ml: collection.mutable.Seq[collection.mutable.SortedSet[String]],
  ab: collection.mutable.ArrayBuffer[collection.mutable.Set[BigInt]],
  as: collection.mutable.ArraySeq[collection.mutable.LinkedHashSet[Int]],
  b: collection.mutable.Buffer[collection.mutable.HashSet[Double]],
  lb: collection.mutable.ListBuffer[collection.mutable.TreeSet[Long]],
  is: collection.mutable.IndexedSeq[collection.mutable.ArrayStack[Float]],
  ub: collection.mutable.UnrolledBuffer[collection.mutable.Iterable[Short]])

case class EmptyIterables(l: List[String], a: collection.mutable.ArrayBuffer[Int])

case class CamelPascalSnakeKebabCases(
  camelCase: Int,
  PascalCase: Int,
  snake_case: Int,
  `kebab-case`: Int,
  camel1: Int,
  Pascal1: Int,
  snake_1: Int,
  `kebab-1`: Int)

case class Recursive(s: String, bd: BigDecimal, l: List[Int], m: Map[Char, Recursive])

case class Stringified(
  @stringified i: Int,
  @stringified bi: BigInt,
  @stringified o: Option[Int],
  @stringified l: List[Int])

trait TopProperty extends Any

trait Property extends Any with TopProperty

case class DoubleProperty(value: Double) extends AnyVal with Property

case class StringProperty(value: String) extends AnyVal with Property

case class Defaults(
  st: String = "VVV",
  i: Int = 1,
  bi: BigInt = -1,
  oc: Option[Char] = Some('X'),
  l: List[Int] = collection.immutable.List(0),
  a: Array[Array[Long]] = Array(Array(1L, 2L), Array(3L, 4L)),
  ab: collection.mutable.ArrayBuffer[Int] = collection.mutable.ArrayBuffer(1, 2),
  m: Map[Int, Boolean] = Map(1 -> true),
  mm: collection.mutable.Map[String, Int] = collection.mutable.Map("VVV" -> 1),
  im: collection.immutable.IntMap[String] = collection.immutable.IntMap(1 -> "VVV"),
  lm: collection.mutable.LongMap[Int] = collection.mutable.LongMap(1L -> 2),
  s: Set[String] = Set("VVV"),
  ms: collection.mutable.Set[Int] = collection.mutable.Set(1),
  bs: collection.immutable.BitSet = collection.immutable.BitSet(1),
  mbs: collection.mutable.BitSet = scala.collection.mutable.BitSet(1))

case class Defaults2(
  st: String = "VVV",
  i: Int = 1,
  bi: BigInt = -1,
  oc: Option[Char] = Some('X'),
  l: List[Int] = collection.immutable.List(0),
  ab: collection.mutable.ArrayBuffer[Int] = collection.mutable.ArrayBuffer(1, 2),
  m: Map[Int, Boolean] = Map(1 -> true),
  mm: collection.mutable.Map[String, Int] = collection.mutable.Map("VVV" -> 1),
  im: collection.immutable.IntMap[String] = collection.immutable.IntMap(1 -> "VVV"),
  lm: collection.mutable.LongMap[Int] = collection.mutable.LongMap(1L -> 2),
  s: Set[String] = Set("VVV"),
  ms: collection.mutable.Set[Int] = collection.mutable.Set(1),
  bs: collection.immutable.BitSet = collection.immutable.BitSet(1),
  mbs: collection.mutable.BitSet = collection.mutable.BitSet(1))

object SharedEmptyMutables {
  val ab: collection.mutable.ArrayBuffer[Int] = collection.mutable.ArrayBuffer.empty
  val lb: collection.mutable.ListBuffer[Int] = collection.mutable.ListBuffer.empty
  val mm: collection.mutable.Map[String, Int] = collection.mutable.Map.empty
  val lm: collection.mutable.LongMap[Int] = collection.mutable.LongMap.empty
  val ms: collection.mutable.Set[Int] = collection.mutable.Set.empty
}

case class ReferenceArrayDefaults(s: Array[String] = Array("VVV"), bi: Array[BigInt] = Array(BigInt(1)))

case class ValueClassArrayDefaults(u: Array[UserId] = Array(UserId("VVV")), o: Array[Array[OrderId]] = Array(Array(OrderId(1), OrderId(2))))

case class SharedEmptyMutableDefaults(
  ab: collection.mutable.ArrayBuffer[Int] = SharedEmptyMutables.ab,
  lb: collection.mutable.ListBuffer[Int] = SharedEmptyMutables.lb,
  mm: collection.mutable.Map[String, Int] = SharedEmptyMutables.mm,
  lm: collection.mutable.LongMap[Int] = SharedEmptyMutables.lm,
  ms: collection.mutable.Set[Int] = SharedEmptyMutables.ms)

case class PolymorphicDefaults[A, B](i: A = 1, cs: List[B] = Nil)

case class IterablesWithDefaults(l: List[Int] = _root_.scala.collection.immutable.Nil, s: Set[Option[String]] = Set())

sealed trait AdtBase extends Product with Serializable

sealed abstract class Inner extends AdtBase {
  def a: Int
}

case class AAA(a: Int) extends Inner

case class BBB(a: BigInt) extends AdtBase

case class CCC(a: Int, b: String) extends Inner

case object DDD extends AdtBase

sealed trait BigAdt

case class BigLeaf(f00: Int, f01: Int, f02: Int, f03: Int, f04: Int, f05: Int, f06: Int, f07: Int, f08: Int, f09: Int,
  f10: Int, f11: Int, f12: Int, f13: Int, f14: Int, f15: Int, f16: Int, f17: Int, f18: Int, f19: Int, f20: Int,
  f21: Int, f22: Int, f23: Int, f24: Int, f25: Int, f26: Int, f27: Int, f28: Int, f29: Int, f30: Int, f31: Int,
  f32: Int) extends BigAdt

object NestedAdts {
  sealed trait Base extends Product with Serializable

  object Leafs {
    case class Leaf(a: Int) extends Base

    case object LeafObj extends Base
  }
}

sealed trait GADT2[A] extends Product with Serializable

object GADT2 {
  case class IsDir(path: String) extends GADT2[_root_.scala.Boolean]

  case class Exists(path: String) extends GADT2[_root_.scala.Boolean]

  case class ReadBytes(path: String) extends GADT2[_root_.scala.Array[_root_.scala.Byte]]

  case class CopyOver(src: Seq[_root_.scala.Byte], path: String) extends GADT2[Int]
}

sealed trait Fruit[T <: Fruit[T]] extends Product with Serializable

final case class Apple(family: String) extends Fruit[Apple]

final case class Orange(color: Int) extends Fruit[Orange]

object KingDom {
  sealed trait Human

  object Human {
    final case class Subject(name: String) extends Human

    final case class King(name: String, reignOver: Iterable[Human]) extends Human
  }
}

case class Kind(name: String) extends AnyVal {
  type ValueType
}

object Kind {
  type Aux[V] = Kind { type ValueType = V }

  private[this] val codecOfKind: JsonValueCodec[Kind] = make[Kind]

  def of[V](name: String): Kind.Aux[V] = new Kind(name).asInstanceOf[Kind.Aux[V]]

  implicit def codecOfKindAux[V]: JsonValueCodec[Kind.Aux[V]] = codecOfKind.asInstanceOf[JsonValueCodec[Kind.Aux[V]]]
}

object Demo { // See https://github.com/plokhotnyuk/jsoniter-scala/issues/1004
  sealed trait Status[+E, +A]

  final case class Error[E](error: E) extends Status[E, Nothing]

  final case class Fatal(reason: String) extends Status[Nothing, Nothing]

  final case class Success[A](a: A) extends Status[Nothing, A]

  final case class Timeout() extends Status[Nothing, Nothing]

  implicit def statusCodec[A, E](implicit ec: JsonValueCodec[E], ac: JsonValueCodec[A]): JsonValueCodec[Status[E, A]] =
    make
}

sealed abstract class Version(val value: String)

object Version {
  case object Current extends Version("8.10")

  case object `8.09` extends Version("8.9")
}

trait Aggregate {
  type Props

  implicit def propsCodec: JsonValueCodec[Props]
}

trait Events { self: Aggregate =>
  case class MyEvent(props: Props)

  case class MyEvents(props: Option[Props], propsList: List[Props])

  class MyEvent3(val props: Props) {
    override def hashCode: Int = props.hashCode

    override def equals(obj: Any): Boolean = obj match {
      case that: MyEvent3 => props == that.props
      case _ => false
    }
  }

  implicit val myEventCodec: JsonValueCodec[MyEvent] = make
}

object Person extends Aggregate with Events {
  case class Props(name: String, age: Int)

  implicit val propsCodec: JsonValueCodec[Props] = make

  val myEventCodec2: JsonValueCodec[MyEvent] = make
  val myEventsCodec: JsonValueCodec[MyEvents] = make
  val myEvent3Codec: JsonValueCodec[MyEvent3] = make
}

trait AliasedAggregate {
  type Props
}

trait AliasedEvents { self: AliasedAggregate =>
  case class MyEvent(props: Props)
}

object Team extends AliasedAggregate with AliasedEvents {
  type Props = List[String]

  val myEventCodec: JsonValueCodec[MyEvent] = make
}

trait NestedDefaults { // See https://github.com/plokhotnyuk/jsoniter-scala/issues/1245
  case class User(name: String, age: Int = 42)

  case class Box[A](a: A, tags: List[String] = List("x"))
}

object NestedDefaults extends NestedDefaults {
  implicit val userCodec: JsonValueCodec[User] = make
  implicit val boxCodec: JsonValueCodec[Box[Int]] = make
}

class NestedGADTs { // See https://github.com/plokhotnyuk/jsoniter-scala/issues/551
  sealed trait GADT[A] extends Product with Serializable

  object GADT {
    case class Path(value: String = "/")

    case class ReadBytes(path: Path) extends GADT[Array[Byte]]

    case class CopyOver(src: Seq[Byte], path: Path = Path()) extends GADT[Int]

    case object Exit extends GADT[Unit]
  }

  val codec: JsonValueCodec[Array[GADT[?]]] = make
}

trait InheritedAdts {
  sealed trait Base extends Product with Serializable

  object Base {
    sealed trait Nested extends Base

    object Nested {
      case class A(i: Int = 1) extends Nested

      case object B extends Nested
    }
  }

  case class C(s: String) extends Base

  case object D extends Base
}

object InheritedAdts extends InheritedAdts {
  val codec: JsonValueCodec[List[Base]] = make
}

class JsonCodecMakerSpec extends VerifyingSpec {
  import com.github.plokhotnyuk.jsoniter_scala.macros.NamespacePollutions._

  //given CodecMakerConfig.PrintCodec with {}
  //implicit val printCodec: CodecMakerConfig.PrintCodec = new CodecMakerConfig.PrintCodec {}
  val codecOfPrimitives: JsonValueCodec[Primitives] = make
  val codecOfStandardTypes: JsonValueCodec[StandardTypes] = make
  val codecOfJavaEnums: JsonValueCodec[JavaEnums] = make
  val codecOfJavaTypes: JsonValueCodec[JavaTypes] = make
  val codecOfEnums1: JsonValueCodec[Enums] = make
  val codecOfEnums2: JsonValueCodec[Enums] = make(CodecMakerConfig.withUseScalaEnumValueId(true))
  val codecOfEnums3: JsonValueCodec[Enums2] = make(CodecMakerConfig.withUseScalaEnumValueId(true))
  val codecOfOptions: JsonValueCodec[Options] = make
  val codecOfTuples: JsonValueCodec[Tuples] = make
  val codecOfArrays: JsonValueCodec[Arrays] = make
  val codecOfIterators: JsonValueCodec[Iterators] = make
  val codecOfMutableMaps: JsonValueCodec[MutableMaps] = make
  val codecOfImmutableMaps: JsonValueCodec[ImmutableMaps] = make
  val codecOfNameOverridden: JsonValueCodec[NameOverridden] = make
  val codecOfRecursive: JsonValueCodec[Recursive] = make(CodecMakerConfig.withAllowRecursiveTypes(true))
  val codecOfStringified: JsonValueCodec[Stringified] = make
  val codecOfADTList1: JsonValueCodec[List[AdtBase]] = make
  val codecOfADTList2: JsonValueCodec[List[AdtBase]] = make(CodecMakerConfig.withDiscriminatorFieldName(_root_.scala.None))
  val codecOfADTList3: JsonValueCodec[List[AdtBase]] = make(CodecMakerConfig.withRequireDiscriminatorFirst(false).withBigIntDigitsLimit(20001))

  "JsonCodecMaker.make generate codecs which" should {
    "serialize and deserialize case classes with primitives" in {
      verifySerDeser(codecOfPrimitives, Primitives(1.toByte, 2.toShort, 3, 4L, bl = true, 'V', 1.1, 2.2f),
        """{"b":1,"s":2,"i":3,"l":4,"bl":true,"ch":"V","dbl":1.1,"f":2.2}""")
    }
    "serialize and deserialize top-level primitives" in {
      verifySerDeser(make[_root_.scala.Byte], 1.toByte, "1")
      verifySerDeser(make[_root_.scala.Short], 2.toShort, "2")
      verifySerDeser(make[Int], 3, "3")
      verifySerDeser(make[Long], 4L, "4")
      verifySerDeser(make[_root_.scala.Boolean], true, "true")
      verifySerDeser(make[Char], 'V', """"V"""")
      verifySerDeser(make[Double], 1.1, "1.1")
      verifySerDeser(make[Float], 2.2f, "2.2")
    }
    "serialize and deserialize stringified top-level primitives" in {
      verifySerDeser(make[_root_.scala.Byte](CodecMakerConfig.withIsStringified(true)), 1.toByte, """"1"""")
      verifySerDeser(make[_root_.scala.Short](CodecMakerConfig.withIsStringified(true)), 2.toShort, """"2"""")
      verifySerDeser(make[Int](CodecMakerConfig.withIsStringified(true)), 3, """"3"""")
      verifySerDeser(make[Long](CodecMakerConfig.withIsStringified(true)), 4L, """"4"""")
      verifySerDeser(make[_root_.scala.Boolean](CodecMakerConfig.withIsStringified(true)), true, """"true"""")
      verifySerDeser(make[Double](CodecMakerConfig.withIsStringified(true)), 1.1, """"1.1"""")
      verifySerDeser(make[Float](CodecMakerConfig.withIsStringified(true)), 2.2f, """"2.2"""")
    }
    "throw parse exception with hex dump in case of illegal input" in {
      verifyDeserError(codecOfPrimitives,
        """{"b":-128,"s":-32768,"i":-2147483648,"l":-9223372036854775808,'bl':true,"ch":"V","dbl":-123456789.0,"f":-12345.0}""",
        """expected '"', offset: 0x0000003e, buf:
          |+----------+-------------------------------------------------+------------------+
          ||          |  0  1  2  3  4  5  6  7  8  9  a  b  c  d  e  f | 0123456789abcdef |
          |+----------+-------------------------------------------------+------------------+
          || 00000010 | 32 37 36 38 2c 22 69 22 3a 2d 32 31 34 37 34 38 | 2768,"i":-214748 |
          || 00000020 | 33 36 34 38 2c 22 6c 22 3a 2d 39 32 32 33 33 37 | 3648,"l":-922337 |
          || 00000030 | 32 30 33 36 38 35 34 37 37 35 38 30 38 2c 27 62 | 2036854775808,'b |
          || 00000040 | 6c 27 3a 74 72 75 65 2c 22 63 68 22 3a 22 56 22 | l':true,"ch":"V" |
          || 00000050 | 2c 22 64 62 6c 22 3a 2d 31 32 33 34 35 36 37 38 | ,"dbl":-12345678 |
          |+----------+-------------------------------------------------+------------------+""".stripMargin)
    }
    "throw parse exception in case of unexpected end of input is detected" in {
      verifyDeserError(codecOfPrimitives,
        """{"b":-128,"s":-32768,"i":-2147483648,"l":-9223372036854775808,"bl":true,"ch":"V","dbl":-123456789.0,"f":""",
        """unexpected end of input, offset: 0x00000068""".stripMargin)
    }
    "serialize and deserialize case classes with Java primitives" in {
      case class BoxedPrimitives(
        b: _root_.java.lang.Byte,
        s: _root_.java.lang.Short,
        i: _root_.java.lang.Integer,
        l: _root_.java.lang.Long,
        bl: _root_.java.lang.Boolean,
        ch: _root_.java.lang.Character,
        dbl: _root_.java.lang.Double,
        f: _root_.java.lang.Float)

      verifySerDeser(make[BoxedPrimitives],
        BoxedPrimitives(1.toByte, 2.toShort, 3, 4L, bl = true, 'V', 1.1, 2.2f),
        """{"b":1,"s":2,"i":3,"l":4,"bl":true,"ch":"V","dbl":1.1,"f":2.2}""")
    }
    "serialize and deserialize top-level Java primitives" in {
      verifySerDeser(make[_root_.java.lang.Byte], _root_.java.lang.Byte.valueOf(1.toByte), "1")
      verifySerDeser(make[_root_.java.lang.Short], _root_.java.lang.Short.valueOf(2.toShort), "2")
      verifySerDeser(make[_root_.java.lang.Integer], _root_.java.lang.Integer.valueOf(3), "3")
      verifySerDeser(make[_root_.java.lang.Long], _root_.java.lang.Long.valueOf(4L), "4")
      verifySerDeser(make[_root_.java.lang.Boolean], _root_.java.lang.Boolean.valueOf(true), "true")
      verifySerDeser(make[_root_.java.lang.Character], _root_.java.lang.Character.valueOf('V'), """"V"""")
      verifySerDeser(make[_root_.java.lang.Double], _root_.java.lang.Double.valueOf(1.1), "1.1")
      verifySerDeser(make[_root_.java.lang.Float], _root_.java.lang.Float.valueOf(2.2f), "2.2")
    }
    "serialize and deserialize stringifeid top-level Java primitives" in {
      verifySerDeser(make[_root_.java.lang.Byte](CodecMakerConfig.withIsStringified(true)),
        _root_.java.lang.Byte.valueOf(1.toByte), """"1"""")
      verifySerDeser(make[_root_.java.lang.Short](CodecMakerConfig.withIsStringified(true)),
        _root_.java.lang.Short.valueOf(2.toShort), """"2"""")
      verifySerDeser(make[_root_.java.lang.Integer](CodecMakerConfig.withIsStringified(true)),
        _root_.java.lang.Integer.valueOf(3), """"3"""")
      verifySerDeser(make[_root_.java.lang.Long](CodecMakerConfig.withIsStringified(true)),
        _root_.java.lang.Long.valueOf(4L), """"4"""")
      verifySerDeser(make[_root_.java.lang.Boolean](CodecMakerConfig.withIsStringified(true)),
        _root_.java.lang.Boolean.valueOf(true), """"true"""")
      verifySerDeser(make[_root_.java.lang.Double](CodecMakerConfig.withIsStringified(true)),
        _root_.java.lang.Double.valueOf(1.1), """"1.1"""")
      verifySerDeser(make[_root_.java.lang.Float](CodecMakerConfig.withIsStringified(true)),
        _root_.java.lang.Float.valueOf(2.2f), """"2.2"""")
    }
    "serialize and deserialize Java primitives as map keys and values" in {
      verifySerDeser(make[Map[_root_.java.lang.Byte, _root_.java.lang.Byte]],
        Map(_root_.java.lang.Byte.valueOf(1.toByte) -> _root_.java.lang.Byte.valueOf(11.toByte),
          _root_.java.lang.Byte.valueOf(2.toByte) -> _root_.java.lang.Byte.valueOf(12.toByte)),
        """{"1":11,"2":12}""")
      verifySerDeser(make[Map[_root_.java.lang.Short, _root_.java.lang.Short]],
        Map(_root_.java.lang.Short.valueOf(1.toShort) -> _root_.java.lang.Short.valueOf(11.toShort),
          _root_.java.lang.Short.valueOf(2.toShort) -> _root_.java.lang.Short.valueOf(12.toShort)),
        """{"1":11,"2":12}""")
      verifySerDeser(make[Map[_root_.java.lang.Integer, _root_.java.lang.Integer]],
        Map(_root_.java.lang.Integer.valueOf(1) -> _root_.java.lang.Integer.valueOf(11),
          _root_.java.lang.Integer.valueOf(2) -> _root_.java.lang.Integer.valueOf(12)),
        """{"1":11,"2":12}""")
      verifySerDeser(make[Map[_root_.java.lang.Long, _root_.java.lang.Long]],
        Map(_root_.java.lang.Long.valueOf(1) -> _root_.java.lang.Long.valueOf(11),
          _root_.java.lang.Long.valueOf(2) -> _root_.java.lang.Long.valueOf(12)),
        """{"1":11,"2":12}""")
      verifySerDeser(make[Map[_root_.java.lang.Boolean, _root_.java.lang.Boolean]],
        Map(_root_.java.lang.Boolean.valueOf(false) -> _root_.java.lang.Boolean.valueOf(false),
          _root_.java.lang.Boolean.valueOf(true) -> _root_.java.lang.Boolean.valueOf(true)),
        """{"false":false,"true":true}""")
      verifySerDeser(make[Map[_root_.java.lang.Double, _root_.java.lang.Double]],
        Map(_root_.java.lang.Double.valueOf(1.0) -> _root_.java.lang.Double.valueOf(11.0),
          _root_.java.lang.Double.valueOf(2.0) -> _root_.java.lang.Double.valueOf(12.0)),
        """{"1.0":11.0,"2.0":12.0}""")
      verifySerDeser(make[Map[_root_.java.lang.Float, _root_.java.lang.Float]],
        Map(_root_.java.lang.Float.valueOf(1.0f) -> _root_.java.lang.Float.valueOf(11.0f),
          _root_.java.lang.Float.valueOf(2.0f) -> _root_.java.lang.Float.valueOf(12.0f)),
        """{"1.0":11.0,"2.0":12.0}""")
      verifySerDeser(make[Map[_root_.java.lang.Character, _root_.java.lang.Character]],
        Map(_root_.java.lang.Character.valueOf('a') -> _root_.java.lang.Character.valueOf('1'),
          _root_.java.lang.Character.valueOf('2') -> _root_.java.lang.Character.valueOf('b')),
        """{"a":"1","2":"b"}""")
    }
    "serialize and deserialize case classes with standard types" in {
      val text = "text" * 100000
      val number = "1234567890"
      verifySerDeser(codecOfStandardTypes,
        StandardTypes(text, BigInt(number), BigDecimal(s"$number.$number")),
        s"""{"s":"$text","bi":$number,"bd":$number.$number}""")
      val obj = StandardTypes("VVV", BigInt(1), BigDecimal(2.0))
      verifyDeser(codecOfStandardTypes, obj, """{"bd":2.0,"bi":1,"s":"VVV"}""")
      verifyDeser(codecOfStandardTypes, obj, """{"bi":1,"s":"VVV","bd":2.0}""")
      verifyDeser(codecOfStandardTypes, obj, "{\"\\u0073\":\"VVV\",\"b\\u0069\":1,\"bd\":2.0}")
      verifyDeser(codecOfStandardTypes, obj, """{ "s" : "VVV" , "bi" : 1 , "bd" : 2.0 }""")
      verifyDeser(codecOfStandardTypes, obj, """{"s":"VVV","x":1,"bi":1,"bd":2.0,"y":2}""")
      verifyDeser(codecOfStandardTypes, obj, """{"x":0,"y":{},"s":"VVV","bi":1,"z":[],"bd":2.0,"w":null}""")
      verifyDeserError(codecOfStandardTypes, """{"s":"VVV","x":1,"s":"XXX"}""", "duplicated field \"s\", offset: 0x00000014")
    }
    "throw parse exception in case of illegal value for case classes" in {
      verifyDeserError(codecOfStandardTypes, "null", "expected '{', offset: 0x00000000")
    }
    "serialize and deserialize top-level standard types" in {
      val text =
        "JavaScript Object Notation (JSON) is a lightweight, text-based, language-independent data interchange format."
      verifySerDeser(make[String], text, s""""$text"""")
      verifySerDeser(make[BigInt], BigInt("123456789012345678901234567890"),
        "123456789012345678901234567890")
      verifySerDeser(make[BigDecimal], BigDecimal("1234567890.12345678901234567890"),
        "1234567890.12345678901234567890")
    }
    "serialize and deserialize stringified top-level standard types" in {
      verifySerDeser(make[BigInt](CodecMakerConfig.withIsStringified(true)),
        BigInt("123456789012345678901234567890"), """"123456789012345678901234567890"""")
      verifySerDeser(make[BigDecimal](CodecMakerConfig.withIsStringified(true)),
        BigDecimal("1234567890.12345678901234567890"), """"1234567890.12345678901234567890"""")
    }
    "serialize and deserialize BigDecimal values using the configured precision" in {
      def check(codec: JsonValueCodec[BigDecimal], json: String, expected: String, precision: Int): _root_.scala.Unit =
        verifyDeserByCheck(codec, json, check = (x: BigDecimal) => {
          x.bigDecimal shouldBe new _root_.java.math.BigDecimal(expected)
          x.mc.getPrecision shouldBe precision
        })

      val s = "1.2345678901234567890123456789012345678901234567890"
      check(make[BigDecimal], s, "1.234567890123456789012345678901235", 34)
      check(make[BigDecimal](CodecMakerConfig.withBigDecimalPrecision(16)), s, "1.234567890123457", 16)
      check(make[BigDecimal](CodecMakerConfig.withBigDecimalPrecision(7)), s, "1.234568", 7)
      check(make[BigDecimal](CodecMakerConfig.withBigDecimalPrecision(5)), s, "1.2346", 5)
      check(make[BigDecimal](CodecMakerConfig.withBigDecimalPrecision(0)), s, s, 0)
      check(make[BigDecimal](CodecMakerConfig.withBigDecimalPrecision(5).withIsStringified(true)), s""""$s"""", "1.2346", 5)
      verifyDeserByCheck(make[Map[BigDecimal, BigDecimal]](CodecMakerConfig.withBigDecimalPrecision(5)),
        """{"1.234567":1.234567}""", check = (x: Map[BigDecimal, BigDecimal]) => {
          x.keys.head.bigDecimal shouldBe new _root_.java.math.BigDecimal("1.2346")
          x.values.head.bigDecimal shouldBe new _root_.java.math.BigDecimal("1.2346")
        })
    }
    "throw parse exception for BigDecimal values that exceed the configured limits" in {
      verifySerDeser(make[BigDecimal](CodecMakerConfig.withBigDecimalScaleLimit(10).withBigDecimalDigitsLimit(10)),
        BigDecimal("123456.789"), "123456.789")
      verifyDeserError(make[BigDecimal](CodecMakerConfig.withBigDecimalScaleLimit(10)), "1e10", "value exceeds limit for scale, offset: 0x00000003")
      verifyDeserError(make[BigDecimal](CodecMakerConfig.withBigDecimalDigitsLimit(10)), "12345678901",
        "value exceeds limit for number of digits, offset: 0x00000009")
      verifyDeserError(make[BigDecimal](CodecMakerConfig.withBigDecimalScaleLimit(10).withIsStringified(true)),
        """"1e10"""", "value exceeds limit for scale, offset: 0x00000004")
      verifyDeserError(make[BigDecimal](CodecMakerConfig.withBigDecimalDigitsLimit(10).withIsStringified(true)),
        """"12345678901"""", "value exceeds limit for number of digits, offset: 0x0000000a")
      verifyDeserError(make[Map[BigDecimal, Int]](CodecMakerConfig.withBigDecimalScaleLimit(10)), """{"1e10":1}""",
        "value exceeds limit for scale, offset: 0x00000005")
      verifyDeserError(make[Map[BigDecimal, Int]](CodecMakerConfig.withBigDecimalDigitsLimit(10)), """{"12345678901":1}""",
        "value exceeds limit for number of digits, offset: 0x0000000b")
    }
    "throw parse exception for BigInt values that exceed the configured limit of digits" in {
      verifySerDeser(make[BigInt](CodecMakerConfig.withBigIntDigitsLimit(10)), BigInt("123456789"), "123456789")
      verifyDeserError(make[BigInt](CodecMakerConfig.withBigIntDigitsLimit(10)), "12345678901",
        "value exceeds limit for number of digits, offset: 0x00000009")
      verifyDeserError(make[BigInt](CodecMakerConfig.withBigIntDigitsLimit(10).withIsStringified(true)), """"12345678901"""",
        "value exceeds limit for number of digits, offset: 0x0000000a")
      verifyDeserError(make[Map[BigInt, Int]](CodecMakerConfig.withBigIntDigitsLimit(10)), """{"12345678901":1}""",
        "value exceeds limit for number of digits, offset: 0x0000000b")
      verifyDeserError(make[BigInt](CodecMakerConfig.withBigIntDigitsLimit(10).withAllowDecimalNotationForIntegers(true)),
        "12345678901", "value exceeds limit for number of digits, offset: 0x00000009")
    }
    "throw parse exception for integers in decimal notation that exceed the configured limits for BigDecimal" in {
      verifyDeser(make[Long](CodecMakerConfig.withAllowDecimalNotationForIntegers(true).withBigDecimalDigitsLimit(10)),
        123456789L, "1.23456789e8")
      verifyDeserError(make[Long](CodecMakerConfig.withAllowDecimalNotationForIntegers(true).withBigDecimalScaleLimit(10)),
        "1e10", "value exceeds limit for scale, offset: 0x00000003")
      verifyDeserError(make[Long](CodecMakerConfig.withAllowDecimalNotationForIntegers(true).withBigDecimalDigitsLimit(10)),
        "1234567890", "value exceeds limit for number of digits, offset: 0x00000009")
      verifyDeserError(make[Int](CodecMakerConfig.withAllowDecimalNotationForIntegers(true).withBigDecimalDigitsLimit(10)),
        "0.000000001", "value exceeds limit for number of digits, offset: 0x0000000a")
      verifyDeserError(make[Long](CodecMakerConfig.withAllowDecimalNotationForIntegers(true).withBigDecimalScaleLimit(10)
        .withIsStringified(true)), """"1e10"""", "value exceeds limit for scale, offset: 0x00000004")
      verifyDeserError(make[BigInt](CodecMakerConfig.withAllowDecimalNotationForIntegers(true).withBigDecimalScaleLimit(10)),
        "1e10", "value exceeds limit for scale, offset: 0x00000003")
    }
    "deserialize duplicated key for case classes when checking of field duplication is disabled" in {
      verifyDeser(make[StandardTypes](CodecMakerConfig.withCheckFieldDuplication(false)),
        StandardTypes("VVV", BigInt(1), BigDecimal(2.0)),
        s"""{"s":"XXX","s":"VVV","bi":10,"bi":1,"bd":20.0,"bd":2.0}""")
      verifyDeserError(make[StandardTypes](CodecMakerConfig.withCheckFieldDuplication(false)),
        s"""{"s":"XXX","s":null,"bi":1,"bd":2.0}""", """expected '"', offset: 0x0000000f""")
      verifyDeserByCheck(make[Defaults](CodecMakerConfig.withCheckFieldDuplication(false)),
        s"""{"st":"XXX","st":null,"oc":"Y","oc":null,"l":[1],"l":[],"m":{"2":false},"m":null}""", (x: Defaults) => {
          x.st shouldBe "VVV"
          x.oc shouldBe Option('X')
          x.l shouldBe List(0)
          x.m shouldBe Map(1 -> true)
        })
      verifyDeserByCheck(make[Defaults](CodecMakerConfig.withCheckFieldDuplication(false).withUseDefaultForNullOrEmpty(false)),
        s"""{"st":"XXX","st":null,"oc":"Y","oc":null,"l":[1],"l":[]}""", (x: Defaults) => {
          x.st shouldBe "VVV"
          x.oc shouldBe Option.empty[Char]
          x.l shouldBe List()
        })

      case class Ints(n: Int)

      locally {
        implicit val lenientIntCodec: JsonValueCodec[Int] = new JsonValueCodec[Int] {
          override def decodeValue(in: JsonReader, default: Int): Int =
            if (in.isNextToken('n')) in.readNullOrError(default, "expected int or null")
            else {
              in.rollbackToken()
              in.readInt()
            }

          override def encodeValue(x: Int, out: JsonWriter): _root_.scala.Unit = out.writeVal(x)

          override val nullValue: Int = -1
        }
        val codecOfInts = make[Ints](CodecMakerConfig.withCheckFieldDuplication(false))
        verifyDeser(codecOfInts, Ints(1), """{"n":1,"n":null}""")
        verifyDeser(codecOfInts, Ints(-1), """{"n":null}""")
      }
    }
    "throw parse exception in case of duplicated key for case classes was detected" in {
      verifyDeserError(codecOfStandardTypes, s"""{"s":"XXX","s":"VVV","bi":10,"bi":1,"bd":20.0,"bd":2.0}""",
        """duplicated field "s", offset: 0x0000000e""")
      verifyDeserError(codecOfStandardTypes, s"""{"bi":1,"s":"VVV","bi":2,"bd":2.0}""",
        """duplicated field "bi", offset: 0x00000016""")
      verifyDeserError(codecOfStandardTypes, s"""{"s":"VVV","bi":1,"bd":2.0,"s":"XXX"}""",
        """duplicated field "s", offset: 0x0000001e""")
    }
    "throw parse exception in case of illegal UTF-8 encoded field names" in {
      val jsonBytes = """{"s":"VVV","bi":1,"bd":1.1}""".getBytes(UTF_8)
      jsonBytes(2) = 0xF0.toByte
      verifyDeserError(codecOfStandardTypes, jsonBytes, "malformed byte(s): 0xf0, 0x22, 0x3a, 0x22, offset: 0x00000005")
    }
    "throw parse exception in case of illegal JSON escaped field names" in {
      verifyDeserError(codecOfStandardTypes, "{\"\\udd1e\":\"VVV\",\"bi\":1,\"bd\":1.1}",
        "illegal escape sequence, offset: 0x00000008")
    }
    "throw parse exception in case of missing or illegal tokens" in {
      verifyDeserError(codecOfStandardTypes, """"s":"VVV","bi":1,"bd":1.1}""", "expected '{', offset: 0x00000000")
      verifyDeserError(codecOfStandardTypes, """{"s""VVV","bi":1,"bd":1.1}""", "expected ':', offset: 0x00000004")
      verifyDeserError(codecOfStandardTypes, """{"s":"VVV""bi":1"bd":1.1}""", "expected '}' or ',', offset: 0x0000000a")
      verifyDeserError(codecOfStandardTypes, """["s":"VVV","bi":1,"bd":2}""", "expected '{', offset: 0x00000000")
      verifyDeserError(codecOfStandardTypes, """{,"s":"VVV","bi":1,"bd":2}""", """expected '"', offset: 0x00000001""")
      verifyDeserError(codecOfStandardTypes, """{"s":"VVV","bi":1,"bd":2]""", "expected '}' or ',', offset: 0x00000018")
      verifyDeserError(codecOfStandardTypes, """{"s":"VVV","bi":1,"bd":2,}""", """expected '"', offset: 0x00000019""")
    }
    "throw exception in attempt to serialize null values" in {
      verifySerError[StandardTypes](codecOfStandardTypes, null, "", null, WriterConfig)
    }
    "serialize and deserialize Scala classes which has a primary constructor with 'var' or 'var' parameters only" in {
      class NonCaseClass(val id: Int, var name: String) {
        override def hashCode(): Int = id * 31 + Objects.hashCode(name)

        override def equals(obj: Any): _root_.scala.Boolean = obj match {
          case c: NonCaseClass => id == c.id && Objects.equals(name, c.name)
          case _ => false
        }

        override def toString: String = s"NonCaseClass(id=$id,name=$name)"
      }

      verifySerDeser(make[NonCaseClass], new NonCaseClass(1, "VVV"), """{"id":1,"name":"VVV"}""")
    }
    "serialize and deserialize Java types" in {
      verifySerDeser(codecOfJavaTypes, JavaTypes(new UUID(0, 0)), """{"uuid":"00000000-0000-0000-0000-000000000000"}""")
    }
    "throw parse exception in case of illegal value of java types" in {
      verifyDeserError(codecOfJavaTypes,  """{"uuid":"00000000-XXXX-0000-0000-000000000000"}""",
        "expected hex digit, offset: 0x00000012")
    }
    "serialize and deserialize top-level java types" in {
      verifySerDeser(make[UUID], new UUID(0, 0), """"00000000-0000-0000-0000-000000000000"""")
    }
    "serialize and deserialize Java types as key in maps" in {
      verifySerDeser(make[Map[UUID, Int]], Map(new UUID(0, 0) -> 0),
        """{"00000000-0000-0000-0000-000000000000":0}""")
    }
    "serialize and deserialize Java enumerations" in {
      verifySerDeser(codecOfJavaEnums, JavaEnums(Level.LOW, Levels.InnerLevel.HIGH), """{"l":"LOW","il":"HIGH"}""")
    }
    "serialize and deserialize Java enumerations with renamed value" in {
      verifySerDeser(make[JavaEnums](CodecMakerConfig.withJavaEnumValueNameMapper(JsonCodecMaker.enforce_snake_case)),
        JavaEnums(Level.LOW, Levels.InnerLevel.HIGH), """{"l":"low","il":"high"}""")
      verifySerDeser(make[JavaEnums](CodecMakerConfig.withJavaEnumValueNameMapper(JsonCodecMaker.enforce_snake_case
        .andThen(JsonCodecMaker.EnforcePascalCase))),
        JavaEnums(Level.LOW, Levels.InnerLevel.HIGH), """{"l":"Low","il":"High"}""")
      verifySerDeser(make[JavaEnums](CodecMakerConfig.withJavaEnumValueNameMapper {
        case "LOW" => "lo"
        case "HIGH" => "hi"
      }), JavaEnums(Level.LOW, Levels.InnerLevel.HIGH), """{"l":"lo","il":"hi"}""")
      verifySerDeser(make[List[JavaSide]], List(JavaSide.Buy, JavaSide.Sell, JavaSide.Short), """["0","1","Short"]""")
      verifySerDeser(make[List[JavaSide]](CodecMakerConfig.withJavaEnumValueNameMapper(JsonCodecMaker.enforce_snake_case)),
        List(JavaSide.Buy, JavaSide.Sell, JavaSide.Short), """["0","1","short"]""")
    }
    "don't generate codecs for Java enumerations when duplicated transformed names detected" in {
      assert(intercept[TestFailedException](assertCompiles {
        """make[JavaEnums](CodecMakerConfig.withJavaEnumValueNameMapper { case _ => "dup" })"""
      }).getMessage.contains {
        """Duplicated JSON value(s) defined for 'com.github.plokhotnyuk.jsoniter_scala.macros.Levels.InnerLevel': 'dup'.
          |Values are derived from value names of the enum that are mapped by the
          |'com.github.plokhotnyuk.jsoniter_scala.macros.CodecMakerConfig.javaEnumValueNameMapper' function.
          |Result values should be unique per enum class.""".stripMargin.replace('\n', ' ')
      })
    }
    "throw parse exception in case of illegal value of Java enumeration" in {
      verifyDeserError(codecOfJavaEnums, """{"l":null,"il":"HIGH"}""", """expected '"', offset: 0x00000005""")
      verifyDeserError(codecOfJavaEnums, """{"l":"LO","il":"HIGH"}""", """illegal enum value "LO", offset: 0x00000008""")
    }
    "serialize and deserialize top-level Java enumerations" in {
      verifySerDeser(make[Level], Level.HIGH, """"HIGH"""")
    }
    "serialize and deserialize Java enumerations as key in maps" in {
      verifySerDeser(make[Map[Level, Int]], Map(Level.HIGH -> 0), """{"HIGH":0}""")
      verifySerDeser(make[Map[JavaSide, Int]], Map(JavaSide.Buy -> 1, JavaSide.Short -> 2), """{"0":1,"Short":2}""")
    }
    "serialize and deserialize option types using a custom codec to handle missing fields and 'null' values differently" in {
      case class Ex(opt: Option[String] = _root_.scala.Some("hiya"), level: Option[Int] = _root_.scala.Some(10))

      object CustomOptionCodecs {
        implicit val intCodec: JsonValueCodec[Int] = make[Int]
        implicit val stringCodec: JsonValueCodec[String] = make[String]

        implicit def optionCodec[A](implicit aCodec: JsonValueCodec[A]): JsonValueCodec[Option[A]] =
          new JsonValueCodec[Option[A]] {
            override def decodeValue(in: JsonReader, default: Option[A]): Option[A] =
              if (in.isNextToken('n')) in.readNullOrError(_root_.scala.None, "expected 'null' or JSON value")
              else {
                in.rollbackToken()
                _root_.scala.Some(aCodec.decodeValue(in, aCodec.nullValue))
              }

            override def encodeValue(x: Option[A], out: JsonWriter): _root_.scala.Unit =
              if (x eq _root_.scala.None) out.writeNull()
              else aCodec.encodeValue(x.get, out)

            override def nullValue: Option[A] = _root_.scala.None
          }
      }

      import CustomOptionCodecs._

      val codecOfEx = make[Ex](CodecMakerConfig.withTransientNone(false))
      verifySerDeser(codecOfEx, Ex(_root_.scala.None, _root_.scala.None), """{"opt":null,"level":null}""")
      verifySerDeser(codecOfEx, Ex(_root_.scala.Some("hiya"), _root_.scala.Some(10)), """{}""")
      verifySerDeser(codecOfEx, Ex(_root_.scala.Some("pakikisama"), _root_.scala.Some(5)), """{"opt":"pakikisama","level":5}""")
    }
    "serialize and deserialize types using a custom key codec and a custom ordering for map keys" in {
      implicit val codecOfLevel: JsonKeyCodec[Level] = new JsonKeyCodec[Level] {
        override def decodeKey(in: JsonReader): Level = in.readKeyAsInt() match {
          case 0 => Level.LOW
          case 1 => Level.HIGH
          case x => in.enumValueError(x.toString)
        }

        override def encodeKey(x: Level, out: JsonWriter): _root_.scala.Unit = x match {
          case Level.LOW => out.writeKey(0)
          case Level.HIGH => out.writeKey(1)
          case _ => out.encodeError("illegal enum value: null")
        }
      }
      verifySerDeser(make[Map[Level, Int]], Map(Level.HIGH -> 100), """{"1":100}""")
      implicit val levelOrdering: Ordering[Level] = new Ordering[Level] {
        override def compare(x: Level, y: Level): Int = y.ordinal - x.ordinal
      }
      verifySerDeser(make[_root_.scala.collection.immutable.TreeMap[Level, Int]],
        _root_.scala.collection.immutable.TreeMap[Level, Int](Level.HIGH -> 100, Level.LOW -> 10), """{"0":10,"1":100}""")
      verifyDeserByCheck(make[_root_.scala.collection.immutable.TreeMap[Level, Int]], """{"0":10,"1":100}""",
        check = (actual: _root_.scala.collection.immutable.TreeMap[Level, Int]) => actual.ordering shouldBe levelOrdering)
      verifySerDeser(make[_root_.scala.collection.immutable.SortedMap[Level, Int]],
        _root_.scala.collection.immutable.SortedMap[Level, Int](Level.HIGH -> 100, Level.LOW -> 10), """{"0":10,"1":100}""")
      verifyDeserByCheck(make[_root_.scala.collection.immutable.SortedMap[Level, Int]], """{"0":10,"1":100}""",
        check = (actual: _root_.scala.collection.immutable.SortedMap[Level, Int]) => actual.ordering shouldBe levelOrdering)
      verifySerDeser(make[_root_.scala.collection.mutable.TreeMap[Level, Int]],
        _root_.scala.collection.mutable.TreeMap[Level, Int](Level.HIGH -> 100, Level.LOW -> 10), """{"0":10,"1":100}""")
      verifyDeserByCheck(make[_root_.scala.collection.mutable.TreeMap[Level, Int]], """{"0":10,"1":100}""",
        check = (actual: _root_.scala.collection.mutable.TreeMap[Level, Int]) => actual.ordering shouldBe levelOrdering)
      verifySerDeser(make[_root_.scala.collection.mutable.SortedMap[Level, Int]],
        _root_.scala.collection.mutable.SortedMap[Level, Int](Level.HIGH -> 100, Level.LOW -> 10), """{"0":10,"1":100}""")
      verifyDeserByCheck(make[_root_.scala.collection.mutable.SortedMap[Level, Int]], """{"0":10,"1":100}""",
        check = (actual: _root_.scala.collection.mutable.SortedMap[Level, Int]) => actual.ordering shouldBe levelOrdering)
      verifySerDeser(make[_root_.scala.collection.SortedMap[Level, Int]],
        _root_.scala.collection.SortedMap[Level, Int](Level.HIGH -> 100, Level.LOW -> 10), """{"0":10,"1":100}""")
      verifyDeserByCheck(make[_root_.scala.collection.SortedMap[Level, Int]], """{"0":10,"1":100}""",
        check = (actual: _root_.scala.collection.SortedMap[Level, Int]) => actual.ordering shouldBe levelOrdering)

      case class SortedLevelMaps(m: _root_.scala.collection.immutable.SortedMap[Level, Int],
                                 tm: _root_.scala.collection.immutable.TreeMap[Level, Int])

      object OrderingDefinedAfterCodec {
        implicit val codec: JsonValueCodec[SortedLevelMaps] = make

        implicit val levelOrdering: Ordering[Level] = new Ordering[Level] {
          override def compare(x: Level, y: Level): Int = y.ordinal - x.ordinal
        }
      }

      verifyDeserByCheck(OrderingDefinedAfterCodec.codec, "{}", check = (actual: SortedLevelMaps) => {
        actual.m.ordering shouldBe OrderingDefinedAfterCodec.levelOrdering
        actual.tm.ordering shouldBe OrderingDefinedAfterCodec.levelOrdering
      })
    }
    "serialize and deserialize types using a custom value codec and a custom ordering for set values" in {
      implicit val codecOfLevel: JsonValueCodec[Level] = new JsonValueCodec[Level] {
        override def decodeValue(in: JsonReader, default: Level): Level = in.readInt() match {
          case 0 => Level.LOW
          case 1 => Level.HIGH
          case x => in.enumValueError(x.toString)
        }

        override def encodeValue(x: Level, out: JsonWriter): _root_.scala.Unit = x match {
          case Level.LOW => out.writeVal(0)
          case Level.HIGH => out.writeVal(1)
          case _ => out.encodeError("illegal enum value: null")
        }

        override def nullValue: Level = null.asInstanceOf[Level]
      }
      implicit val levelOrdering: Ordering[Level] = new Ordering[Level] {
        override def compare(x: Level, y: Level): Int = y.ordinal - x.ordinal
      }
      verifySerDeser(make[_root_.scala.collection.immutable.TreeSet[Level]],
        _root_.scala.collection.immutable.TreeSet[Level](Level.HIGH, Level.LOW), """[0,1]""")
      verifyDeserByCheck(make[_root_.scala.collection.immutable.TreeSet[Level]], """[0,1]""",
        check = (actual: _root_.scala.collection.immutable.TreeSet[Level]) => actual.ordering shouldBe levelOrdering)
      verifySerDeser(make[_root_.scala.collection.immutable.SortedSet[Level]],
        _root_.scala.collection.immutable.SortedSet[Level](Level.HIGH, Level.LOW), """[0,1]""")
      verifyDeserByCheck(make[_root_.scala.collection.immutable.SortedSet[Level]], """[0,1]""",
        check = (actual: _root_.scala.collection.immutable.SortedSet[Level]) => actual.ordering shouldBe levelOrdering)
      verifySerDeser(make[_root_.scala.collection.mutable.TreeSet[Level]],
        _root_.scala.collection.mutable.TreeSet[Level](Level.HIGH, Level.LOW), """[0,1]""")
      verifyDeserByCheck(make[_root_.scala.collection.mutable.TreeSet[Level]], """[0,1]""",
        check = (actual: _root_.scala.collection.mutable.TreeSet[Level]) => actual.ordering shouldBe levelOrdering)
      verifySerDeser(make[_root_.scala.collection.mutable.SortedSet[Level]],
        _root_.scala.collection.mutable.SortedSet[Level](Level.HIGH, Level.LOW), """[0,1]""")
      verifyDeserByCheck(make[_root_.scala.collection.mutable.SortedSet[Level]], """[0,1]""",
        check = (actual: _root_.scala.collection.mutable.SortedSet[Level]) => actual.ordering shouldBe levelOrdering)
      verifySerDeser(make[_root_.scala.collection.SortedSet[Level]],
        _root_.scala.collection.SortedSet[Level](Level.HIGH, Level.LOW), """[0,1]""")
      verifyDeserByCheck(make[_root_.scala.collection.SortedSet[Level]], """[0,1]""",
        check = (actual: _root_.scala.collection.SortedSet[Level]) => actual.ordering shouldBe levelOrdering)

      case class SortedLevelSets(s: _root_.scala.collection.immutable.SortedSet[Level],
                                 ts: _root_.scala.collection.immutable.TreeSet[Level])

      object OrderingDefinedAfterCodec {
        implicit val codec: JsonValueCodec[SortedLevelSets] = make

        implicit val levelOrdering: Ordering[Level] = new Ordering[Level] {
          override def compare(x: Level, y: Level): Int = y.ordinal - x.ordinal
        }
      }

      verifyDeserByCheck(OrderingDefinedAfterCodec.codec, "{}", check = (actual: SortedLevelSets) => {
        actual.s.ordering shouldBe OrderingDefinedAfterCodec.levelOrdering
        actual.ts.ordering shouldBe OrderingDefinedAfterCodec.levelOrdering
      })
    }
    "serialize and deserialize enumerations" in {
      verifySerDeser(codecOfEnums1, Enums(LocationType.GPS), """{"lt":"GPS"}""")
      verifySerDeser(codecOfEnums2, Enums(LocationType.GPS), """{"lt":1}""")
      verifySerDeser(codecOfEnums3, Enums2(LocationType.GPS), """{"lt":"1"}""")
      verifySerDeser(codecOfEnums1, Enums(LocationType.extra("Galileo1")), """{"lt":"Galileo1"}""")
      verifySerDeser(codecOfEnums2, Enums(LocationType.extra("Galileo2")), """{"lt":3}""")
      verifySerDeser(codecOfEnums3, Enums2(LocationType.extra("Galileo3")), """{"lt":"4"}""")
    }
    "throw parse exception in case of illegal value of enumeration" in {
      verifyDeserError(codecOfEnums1, """{"lt":null}""", """expected '"', offset: 0x00000006""")
      verifyDeserError(codecOfEnums1, """{"lt":"GLONASS"}""", """illegal enum value "GLONASS", offset: 0x0000000e""")
      verifyDeserError(codecOfEnums2, """{"lt":null}""", "expected digit, offset: 0x00000006")
      verifyDeserError(codecOfEnums2, """{"lt":5}""", "illegal enum value 5, offset: 0x00000006")
    }
    "serialize and deserialize enumerations with values that are added after parsing of the stable ones" in {
      val codecOfNames = make[List[CelestialBody.CelestialBody]]
      val codecOfIds = make[List[CelestialBody.CelestialBody]](CodecMakerConfig.withUseScalaEnumValueId(true))
      val codecOfNameKeys = make[Map[CelestialBody.CelestialBody, Int]]
      val codecOfIdKeys = make[Map[CelestialBody.CelestialBody, Int]](CodecMakerConfig.withUseScalaEnumValueId(true))
      val stable = CelestialBody.values.toList
      verifySerDeser(codecOfNames, stable, stable.map(_.toString).mkString("[\"", "\",\"", "\"]"))
      verifySerDeser(codecOfIds, stable, stable.map(_.id).mkString("[", ",", "]"))
      verifySerDeser(codecOfNameKeys, Map(CelestialBody.Earth -> 3), """{"Earth":3}""")
      verifySerDeser(codecOfIdKeys, Map(CelestialBody.Earth -> 3), s"""{"${CelestialBody.Earth.id}":3}""")
      val ceres = CelestialBody.extra("Ceres")
      val pluto = CelestialBody.extra("Pluto")
      val all = stable ++ List(ceres, pluto)
      verifySerDeser(codecOfNames, all, all.map(_.toString).mkString("[\"", "\",\"", "\"]"))
      verifySerDeser(codecOfIds, all, all.map(_.id).mkString("[", ",", "]"))
      verifySerDeser(codecOfNameKeys, Map(CelestialBody.Earth -> 3, pluto -> 9), """{"Earth":3,"Pluto":9}""")
      verifySerDeser(codecOfIdKeys, Map(CelestialBody.Earth -> 3, pluto -> 9), s"""{"${CelestialBody.Earth.id}":3,"${pluto.id}":9}""")
      verifyDeserError(codecOfNames, """["Earth","Eris"]""", """illegal enum value "Eris", offset: 0x0000000e""")
      verifyDeserError(codecOfIds, """[2,100]""", "illegal enum value 100, offset: 0x00000005")
      verifyDeserError(codecOfNameKeys, """{"Eris":1}""", """illegal enum value "Eris", offset: 0x00000007""")
      verifyDeserError(codecOfIdKeys, """{"100":1}""", """illegal enum value "100", offset: 0x00000006""")
    }
    "serialize and deserialize enumerations with values that are added with ids between ids of the stable ones" in {
      val codecOfNames = make[List[SpectralClass.SpectralClass]]
      val codecOfIds = make[List[SpectralClass.SpectralClass]](CodecMakerConfig.withUseScalaEnumValueId(true))
      val codecOfNameKeys = make[Map[SpectralClass.SpectralClass, Int]]
      val codecOfIdKeys = make[Map[SpectralClass.SpectralClass, Int]](CodecMakerConfig.withUseScalaEnumValueId(true))
      verifySerDeser(codecOfNames, List(SpectralClass.O, SpectralClass.G), """["O","G"]""")
      verifySerDeser(codecOfIds, List(SpectralClass.O, SpectralClass.G), "[0,5]")
      verifySerDeser(codecOfNameKeys, Map(SpectralClass.G -> 1), """{"G":1}""")
      verifySerDeser(codecOfIdKeys, Map(SpectralClass.G -> 1), """{"5":1}""")
      val b = SpectralClass.extra(2, "B")
      verifySerDeser(codecOfNames, List(SpectralClass.O, b, SpectralClass.G), """["O","B","G"]""")
      verifySerDeser(codecOfIds, List(SpectralClass.O, b, SpectralClass.G), "[0,2,5]")
      verifySerDeser(codecOfNameKeys, Map(b -> 2, SpectralClass.G -> 1), """{"B":2,"G":1}""")
      verifySerDeser(codecOfIdKeys, Map(b -> 2, SpectralClass.G -> 1), """{"2":2,"5":1}""")
      verifyDeserError(codecOfNames, """["A"]""", """illegal enum value "A", offset: 0x00000003""")
      verifyDeserError(codecOfIds, """[3]""", "illegal enum value 3, offset: 0x00000001")
    }
    "serialize and deserialize enumerations with negative ids" in {
      verifySerDeser(make[List[Temperature.Temperature]](CodecMakerConfig.withUseScalaEnumValueId(true)),
        List(Temperature.Cold, Temperature.Hot), "[-1,1]")
      verifySerDeser(make[Map[Temperature.Temperature, Int]](CodecMakerConfig.withUseScalaEnumValueId(true)),
        Map(Temperature.Cold -> 1), """{"-1":1}""")
    }
    "serialize and deserialize enumerations with names that differ from names of vals" in {
      verifySerDeser(make[List[CardRank.CardRank]], List(CardRank.Two, CardRank.Ace), """["2","A"]""")
      verifySerDeser(make[Map[CardRank.CardRank, Int]], Map(CardRank.Ace -> 1), """{"A":1}""")
      verifyDeserError(make[List[CardRank.CardRank]], """["Ace"]""", """illegal enum value "Ace", offset: 0x00000005""")
      verifySerDeser(make[List[CardRank.CardRank]], List(CardRank.King, CardRank.Queen, CardRank.Jack, CardRank.Ace),
        """["King","Jack","Queen","A"]""")
      verifySerDeser(make[Map[CardRank.CardRank, Int]], Map(CardRank.K -> 1, CardRank.Jack -> 2), """{"King":1,"Queen":2}""")
      verifyDeserError(make[List[CardRank.CardRank]], """["King","K"]""", """illegal enum value "K", offset: 0x0000000a""")
    }
    "serialize and deserialize enumerations with names that require encoding" in {
      verifySerDeser(make[List[Bird.Bird]], List(Bird.`Ñandú`, Bird.Emu), """["Ñandú","Emu"]""")
      verifySerDeser(make[Map[Bird.Bird, Int]], Map(Bird.`Ñandú` -> 1, Bird.Emu -> 2), """{"Ñandú":1,"Emu":2}""")
      verifySer(make[List[Bird.Bird]], List(Bird.`Ñandú`), "[\"\\u00d1and\\u00fa\"]", WriterConfig.withEscapeUnicode(true))
    }
    "serialize and deserialize top-level enumerations" in {
      verifySerDeser(make[LocationType.LocationType], LocationType.GPS, """"GPS"""")
      verifySerDeser(make[LocationType.LocationType](CodecMakerConfig.withUseScalaEnumValueId(true)),
        LocationType.GPS, "1")
      verifySerDeser(make[LocationType.LocationType](CodecMakerConfig.withUseScalaEnumValueId(true).withIsStringified(true)),
        LocationType.GPS, """"1"""")
    }
    "serialize and deserialize enumerations as key in maps" in {
      verifySerDeser(make[Map[LocationType.LocationType, Int]], Map(LocationType.GPS -> 0), """{"GPS":0}""")
      verifySerDeser(make[Map[LocationType.LocationType, Int]](CodecMakerConfig.withUseScalaEnumValueId(true)),
        Map(LocationType.GPS -> 0), """{"1":0}""")
    }
    "deserialize int from floating point numbers using custom codecs" in {
      implicit val customCodecOfInt: JsonValueCodec[Int] = new JsonValueCodec[Int] {
        def nullValue: Int = 0

        def decodeValue(in: JsonReader, default: Int): Int = {
          val d = in.readDouble()
          val i = d.toInt
          if (d == i) i
          else in.decodeError("illegal number")
        }

        def encodeValue(x: Int, out: JsonWriter): _root_.scala.Unit = out.writeVal(x)
      }
      val codecOfIntList = make[List[Int]]
      verifyDeser(codecOfIntList, List(1, 123, 1234567), """[1.0,123000e-3,1.234567E+6]""")
      verifyDeserError(codecOfIntList, """[1.23456789E+6]""", "illegal number, offset: 0x0000000d")
      verifySer(codecOfIntList, List(1, 123, 1234567), """[1,123,1234567]""")
    }
    "serialize and deserialize outer types using custom value codecs for long type" in {
      implicit val customCodecOfLong: JsonValueCodec[Long] = new JsonValueCodec[Long] {
        def nullValue: Long = 0

        def decodeValue(in: JsonReader, default: Long): Long =
          if (in.isNextToken('"')) {
            in.rollbackToken()
            in.readStringAsLong()
          } else {
            in.rollbackToken()
            in.readLong()
          }

        def encodeValue(x: Long, out: JsonWriter): _root_.scala.Unit =
          if (x > 4503599627370496L || x < -4503599627370496L) out.writeValAsString(x)
          else out.writeVal(x)
      }
      val codecOfLongList = make[List[Long]]
      verifyDeser(codecOfLongList, List(1L, 4503599627370496L, 4503599627370497L),
        """["001",4503599627370496,"4503599627370497"]""")
      verifySer(codecOfLongList, List(1L, 4503599627370496L, 4503599627370497L),
        """[1,4503599627370496,"4503599627370497"]""")
    }
    "serialize and deserialize outer types using custom value codecs for boolean type" in {
      implicit val customCodecOfBoolean: JsonValueCodec[_root_.scala.Boolean] = new JsonValueCodec[_root_.scala.Boolean] {
        def nullValue: _root_.scala.Boolean = false

        def decodeValue(in: JsonReader, default: _root_.scala.Boolean): _root_.scala.Boolean =
          if (in.isNextToken('"')) {
            in.rollbackToken()
            val v = in.readString(null)
            if ("true".equalsIgnoreCase(v)) true
            else if ("false".equalsIgnoreCase(v)) false
            else in.decodeError("illegal boolean")
          } else {
            in.rollbackToken()
            in.readBoolean()
          }

        def encodeValue(x: _root_.scala.Boolean, out: JsonWriter): _root_.scala.Unit =
          out.writeNonEscapedAsciiVal(if (x) "TRUE" else "FALSE")
      }

      case class Flags(f1: _root_.scala.Boolean, f2: _root_.scala.Boolean)

      val codecOfFlags = make[Flags]
      verifyDeser(codecOfFlags, Flags(f1 = true, f2 = false), """{"f1":true,"f2":"False"}""")
      verifySer(codecOfFlags, Flags(f1 = true, f2 = false), """{"f1":"TRUE","f2":"FALSE"}""")
      verifyDeserError(codecOfFlags, """{"f1":"XALSE","f2":true}""", "illegal boolean, offset: 0x0000000c")
      verifyDeserError(codecOfFlags, """{"f1":xalse,"f2":true}""", "illegal boolean, offset: 0x00000006")
    }
    "serialize and deserialize outer types using custom value codecs for double type" in {
      implicit val customCodecOfDouble: JsonValueCodec[Double] = new JsonValueCodec[Double] {
        def nullValue: Double = 0.0f

        def decodeValue(in: JsonReader, default: Double): Double =
          if (in.isNextToken('"')) {
            in.rollbackToken()
            val len = in.readStringAsCharBuf()
            if (in.isCharBufEqualsTo(len, "NaN")) Double.NaN
            else if (in.isCharBufEqualsTo(len, "Infinity")) Double.PositiveInfinity
            else if (in.isCharBufEqualsTo(len, "-Infinity")) Double.NegativeInfinity
            else in.decodeError("illegal double")
          } else {
            in.rollbackToken()
            in.readDouble()
          }

        def encodeValue(x: Double, out: JsonWriter): _root_.scala.Unit =
          if (_root_.java.lang.Double.isFinite(x)) out.writeVal(x)
          else out.writeNonEscapedAsciiVal {
            if (x != x) "NaN"
            else if (x >= 0) "Infinity"
            else "-Infinity"
          }
      }
      val codecOfDoubleArray = make[Array[Double]]
      verifySerDeser(codecOfDoubleArray, _root_.scala.Array(-1e300 / 1e-300, 1e300 / 1e-300, 0.0, 1.0e10),
        """["-Infinity","Infinity",0.0,1.0E10]""")
      verifyDeserError(codecOfDoubleArray, """["Inf","-Inf"]""", "illegal double, offset: 0x00000005")
    }
    "serialize and deserialize collection from JSON array or a single value using custom value codec" in {
      def customCodecOfList[A](aCodec: JsonValueCodec[A]): JsonValueCodec[List[A]] =
        new JsonValueCodec[List[A]] {
          def nullValue: List[A] = _root_.scala.Nil

          def decodeValue(in: JsonReader, default: List[A]): List[A] =
            if (in.isNextToken('[')) {
              if (in.isNextToken(']')) default
              else {
                in.rollbackToken()
                val x = List.newBuilder[A]
                while ({
                  x += aCodec.decodeValue(in, aCodec.nullValue)
                  in.isNextToken(',')
                }) ()
                if (in.isCurrentToken(']')) x.result()
                else in.arrayEndOrCommaError()
              }
            } else {
              in.rollbackToken()
              List(aCodec.decodeValue(in, aCodec.nullValue))
            }

          def encodeValue(x: List[A], out: JsonWriter): _root_.scala.Unit =
            if (x.lengthCompare(1) == 0) aCodec.encodeValue(x.head, out)
            else {
              out.writeArrayStart()
              var y = x
              while (y ne _root_.scala.Nil) {
                aCodec.encodeValue(y.head, out)
                y = y.tail
              }
              out.writeArrayEnd()
            }
        }

      val codecOfDoubleList = customCodecOfList(make[Double])
      verifySerDeser(codecOfDoubleList, List(0.0, 1.0e10), """[0.0,1.0E10]""")
      verifySerDeser(codecOfDoubleList, List(3.0), """3.0""")
      verifySerDeser(codecOfDoubleList, List(), """[]""")
    }
    "serialize zoned date time values into a custom format" in {
      implicit val customCodecOfZonedDateTime: JsonValueCodec[ZonedDateTime] = new JsonValueCodec[ZonedDateTime] {
        private[this] val standardCodec: JsonValueCodec[ZonedDateTime] = make[ZonedDateTime]

        def nullValue: ZonedDateTime = null

        def decodeValue(in: JsonReader, default: ZonedDateTime): ZonedDateTime = in.readZonedDateTime(default)

        def encodeValue(x: ZonedDateTime, out: JsonWriter): _root_.scala.Unit =
          if (x.getSecond != 0 || x.getNano != 0) out.writeVal(x)
          else {
            val buf = writeToArrayReentrant(x)(standardCodec)
            val len = buf.length
            val newBuf = new Array[_root_.scala.Byte](len + 3)
            var pos = 0
            while ({ // copy up to `:` separator between hours and minutes
              val b = buf(pos)
              newBuf(pos) = b
              pos += 1
              b != ':'
            }) ()
            newBuf(pos) = buf(pos) // copy minutes
            newBuf(pos + 1) = buf(pos + 1)
            pos += 2
            newBuf(pos) = ':'  // set zero seconds
            newBuf(pos + 1) = '0'
            newBuf(pos + 2) = '0'
            while (pos < len) { // copy rest of the value
              newBuf(pos + 3) = buf(pos)
              pos += 1
            }
            out.writeRawVal(newBuf)
          }
      }
      verifySerDeser(make[Array[ZonedDateTime]],
        _root_.scala.Array(ZonedDateTime.parse("2020-04-10T10:07:00Z"), ZonedDateTime.parse("2020-04-10T10:07:10Z")),
        """["2020-04-10T10:07:00Z","2020-04-10T10:07:10Z"]""")
    }
    "throw parse exception for numbers, booleans, UUIDs, and java.time.* values in JSON strings with escaped characters" in {
      verifyDeserError(make[Int](CodecMakerConfig.withIsStringified(true)), "\"\\u0031\"", "illegal number, offset: 0x00000001")
      verifyDeserError(make[_root_.scala.Boolean](CodecMakerConfig.withIsStringified(true)),
        "\"tru\\u0065\"", "illegal boolean, offset: 0x00000004")
      verifyDeserError(make[Map[Int, Int]], "{\"\\u0031\":1}", "illegal number, offset: 0x00000002")
      verifyDeserError(make[UUID], "\"0000000\\u0031-0000-0000-0000-000000000000\"", "expected hex digit, offset: 0x00000008")
      verifyDeserError(make[Year], "\"202\\u0031\"", "expected digit, offset: 0x00000004")
    }
    "parse offset date time values with escaped characters using a custom codec" in {
      implicit val customCodecOfOffsetDateTime: JsonValueCodec[OffsetDateTime] = new JsonValueCodec[OffsetDateTime] {
        private[this] val defaultCodec: JsonValueCodec[OffsetDateTime] = make[OffsetDateTime]

        def nullValue: OffsetDateTime = null

        def decodeValue(in: JsonReader, default: OffsetDateTime): OffsetDateTime = {
          in.setMark()
          try {
            val x = in.readOffsetDateTime(default)
            in.resetMark()
            x
          } catch {
            case _: JsonReaderException =>
              in.rollbackToMark()
              val s = in.readString(null)
              try readFromStringReentrant("\"" + s + "\"")(defaultCodec) catch {
                case NonFatal(_) => in.decodeError("illegal offset date time")
              }
          }
        }

        def encodeValue(x: OffsetDateTime, out: JsonWriter): _root_.scala.Unit = out.writeVal(x)
      }
      val codecOfArrayOfOffsetDateTimes = make[Array[OffsetDateTime]]
      verifyDeser(codecOfArrayOfOffsetDateTimes,
        _root_.scala.Array(OffsetDateTime.parse("2020-01-01T12:34:56.789+08:00")),
        """["2020-01-01T12:34:56.789\u002B08:00"]""")
      verifyDeserError(codecOfArrayOfOffsetDateTimes,
        """["x020-01-01T12:34:56.789-08:00"]""", "illegal offset date time, offset: 0x0000001f")
      verifyDeserError(codecOfArrayOfOffsetDateTimes,
        """["2020-01-01ї12:34:56.789-08:00"]""", "illegal offset date time, offset: 0x00000020")
    }
    "serialize and deserialize ADTs with case object values using a custom codec" in {
      implicit val codecOfVersion: JsonValueCodec[Version] = new JsonValueCodec[Version] {
        def nullValue: Version = null.asInstanceOf[Version]

        def encodeValue(x: Version, out: JsonWriter): _root_.scala.Unit = out.writeVal(x.value)

        def decodeValue(in: JsonReader, default: Version): Version =
          in.readString(null) match {
            case "8.10" => Version.Current
            case "8.9" => Version.`8.09`
            case _ => in.decodeError("illegal version")
          }
      }

      case class App(name: String, version: Version)

      val codecOfApp = make[App]
      verifySerDeser(codecOfApp, App("Skype", Version.`Current`), """{"name":"Skype","version":"8.10"}""")
      verifyDeserError(codecOfApp, """{"name":"Skype","version":"9.0"}""", "illegal version, offset: 0x0000001e")
    }
    "serialize and deserialize outer types using custom value codecs for newtypes" in {
      abstract class Foo {
        type Bar
      }

      val foo: Foo = new Foo {
        type Bar = Int
      }

      type Bar = foo.Bar

      case class Baz(bar: Bar)

      implicit val customCodecOfBar: JsonValueCodec[Bar] = new JsonValueCodec[Bar] {
        def nullValue: Bar = null.asInstanceOf[Bar]

        def encodeValue(x: Bar, out: JsonWriter): _root_.scala.Unit = out.writeVal(x.asInstanceOf[Int])

        def decodeValue(in: JsonReader, default: Bar): Bar = in.readInt().asInstanceOf[Bar]
      }
      verifySerDeser(make[Baz], Baz(42.asInstanceOf[Bar]), """{"bar":42}""")

      case class OpaqueTypes(uid: UserId2.Opaque, oid: OrderId2.Opaque)

      implicit val customCodecOfUserId2: JsonValueCodec[UserId2.Opaque] = new JsonValueCodec[UserId2.Opaque] {
        def nullValue: UserId2.Opaque = null.asInstanceOf[UserId2.Opaque]

        def encodeValue(x: UserId2.Opaque, out: JsonWriter): _root_.scala.Unit = out.writeVal(x.value)

        def decodeValue(in: JsonReader, default: UserId2.Opaque): UserId2.Opaque = UserId2.Opaque(in.readString(default.value))
      }
      implicit val customCodecOfOrderId2: JsonValueCodec[OrderId2.Opaque] = new JsonValueCodec[OrderId2.Opaque] {
        def nullValue: OrderId2.Opaque = null.asInstanceOf[OrderId2.Opaque]

        def encodeValue(x: OrderId2.Opaque, out: JsonWriter): _root_.scala.Unit = out.writeVal(x.value)

        def decodeValue(in: JsonReader, default: OrderId2.Opaque): OrderId2.Opaque = OrderId2.Opaque(in.readInt())
      }
      verifySerDeser(make[OpaqueTypes],
        OpaqueTypes(UserId2.Opaque("123abc"), OrderId2.Opaque(123123)), """{"uid":"123abc","oid":123123}""")
    }
    "serialize and deserialize non-sealed trait using a custom value codec" in {
      implicit val customCodecOfProperty: JsonValueCodec[Property] =
        new JsonValueCodec[Property] {
          def nullValue: Property = null

          def decodeValue(in: JsonReader, default: Property): Property = {
            val t = in.nextToken()
            in.rollbackToken()
            if (t == '"') StringProperty(in.readString(null))
            else DoubleProperty(in.readDouble())
          }

          def encodeValue(x: Property, out: JsonWriter): _root_.scala.Unit = x match {
            case DoubleProperty(d) => out.writeVal(d)
            case StringProperty(s) => out.writeVal(s)
          }
        }
      verifySerDeser(make[Map[String, Property]],
        Map("a" -> DoubleProperty(4.0), "b" -> StringProperty("bar")), """{"a":4.0,"b":"bar"}""")
    }
    "compile codecs for case classes with generic type fields" in {
      assertCompiles {
        """case class Foo(value: Either[Int, String])
          |
          |object Foo {
          |  implicit val codec: JsonValueCodec[Foo] = JsonCodecMaker.make
          |}
          |""".stripMargin
      }
    }
    "serialize and deserialize case class fields with either" in {
      case class Foo(value: Either[Int, Int])

      verifySerDeser(make[Foo], Foo(Left(1)), """{"value":{"type":"Left","value":1}}""")
      verifySerDeser(make[Foo](CodecMakerConfig.withDiscriminatorFieldName(_root_.scala.None)),
        Foo(Right(1)), """{"value":{"Right":{"value":1}}}""")
    }
    "serialize and deserialize using custom value codecs for `Either` type" in {
      implicit val customCodecOfEither1: JsonValueCodec[Either[String, Int]] =
        new JsonValueCodec[Either[String, Int]] {
          def nullValue: Either[String, Int] = null

          def decodeValue(in: JsonReader, default: Either[String, Int]): Either[String, Int] = {
            val t = in.nextToken()
            in.rollbackToken()
            if (t == '"') Left(in.readString(null))
            else Right(in.readInt())
          }

          def encodeValue(x: Either[String, Int], out: JsonWriter): _root_.scala.Unit = x match {
            case Right(i) => out.writeVal(i)
            case Left(s) => out.writeVal(s)
          }
        }
      verifySerDeser(make[List[Either[String, Int]]], List(Right(1), Left("VVV")), """[1,"VVV"]""")
      implicit val customCodecOfEither2: JsonValueCodec[Either[String, StandardTypes]] =
        new JsonValueCodec[Either[String, StandardTypes]] {
          def nullValue: Either[String, StandardTypes] = null

          def decodeValue(in: JsonReader, default: Either[String, StandardTypes]): Either[String, StandardTypes] =
            (in.nextToken(): @switch) match {
              case '{' =>
                in.rollbackToken()
                Right(codecOfStandardTypes.decodeValue(in, codecOfStandardTypes.nullValue))
              case '"' =>
                in.rollbackToken()
                Left(in.readString(null))
              case _ =>
                in.decodeError("""expected '{' or '"'""")
            }

          def encodeValue(x: Either[String, StandardTypes], out: JsonWriter): _root_.scala.Unit =
            x match {
              case Left(s) => out.writeVal(s)
              case Right(st) => codecOfStandardTypes.encodeValue(st, out)
            }
        }

      case class OuterTypes(s: String, st: Either[String, StandardTypes] = Left("error"))

      val codecOfOuterTypes = make[OuterTypes]
      verifySerDeser(codecOfOuterTypes, OuterTypes("X", Right(StandardTypes("VVV", 1, 1.1))),
        """{"s":"X","st":{"s":"VVV","bi":1,"bd":1.1}}""")
      verifySerDeser(codecOfOuterTypes, OuterTypes("X", Left("fatal error")), """{"s":"X","st":"fatal error"}""")
      verifySerDeser(codecOfOuterTypes, OuterTypes("X", Left("error")), """{"s":"X"}""") // st matches with default value
      verifySerDeser(codecOfOuterTypes, OuterTypes("X"), """{"s":"X"}""")
    }
    "serialize and deserialize using custom value codecs for enums" in {
      implicit object codecOfLocationType extends JsonValueCodec[LocationType.LocationType] {
        def nullValue: LocationType.LocationType = null

        def decodeValue(in: JsonReader, default: LocationType.LocationType): LocationType.LocationType = {
          val v = in.readInt()
          try LocationType.apply(v) catch {
            case _: NoSuchElementException => in.decodeError("invalid enum value: " + v)
          }
        }

        def encodeValue(x: LocationType.LocationType, out: JsonWriter): _root_.scala.Unit = out.writeVal(x.id)
      }
      val codecOfEnums = make[Enums]
      verifySerDeser(codecOfEnums, Enums(LocationType.GPS), """{"lt":1}""")
      verifyDeserError(codecOfEnums, """{"lt":"GPS"}""", "illegal number, offset: 0x00000006")
    }
    "serialize and deserialize types as a JSON object or a JSON string using custom value codecs" in {
      val customCodecOfStandardTypes: JsonValueCodec[StandardTypes] =
        new JsonValueCodec[StandardTypes] {
          def nullValue: StandardTypes = null

          def decodeValue(in: JsonReader, default: StandardTypes): StandardTypes = (in.nextToken(): @switch) match {
            case '{' =>
              in.rollbackToken()
              codecOfStandardTypes.decodeValue(in, codecOfStandardTypes.nullValue)
            case '"' =>
              in.rollbackToken()
              readFromStringReentrant(in.readString(null))(codecOfStandardTypes)
            case _ =>
              in.decodeError("""expected '{' or '"'""")
          }

          def encodeValue(x: StandardTypes, out: JsonWriter): _root_.scala.Unit = x.s match {
            case "VVV" => codecOfStandardTypes.encodeValue(x, out)
            case "XXX" => out.writeVal(writeToStringReentrant(x)(codecOfStandardTypes))
          }
        }
      verifySerDeser(customCodecOfStandardTypes, StandardTypes("VVV", 1, 1.1), """{"s":"VVV","bi":1,"bd":1.1}""")
      verifySerDeser(customCodecOfStandardTypes, StandardTypes("XXX", 1, 1.1), """"{\"s\":\"XXX\",\"bi\":1,\"bd\":1.1}"""")
    }
    "serialize and deserialize sequences of tuples as JSON object with duplicated keys using a custom value codec" in {
      val codecOfSeqOfTuples: JsonValueCodec[Seq[(String, Int)]] = new JsonValueCodec[Seq[(String, Int)]] {
        override def decodeValue(in: JsonReader, default: Seq[(String, Int)]): Seq[(String, Int)] =
          if (in.isNextToken('{')) {
            val kvs = _root_.scala.collection.immutable.List.newBuilder[(String, Int)]
            if (!in.isNextToken('}')) {
              in.rollbackToken()
              while ({
                kvs.+=((in.readKeyAsString(), in.readInt()))
                in.isNextToken(',')
              }) ()
              if (!in.isCurrentToken('}')) in.objectEndOrCommaError()
            }
            kvs.result()
          } else in.readNullOrTokenError(default, '{')

        override def encodeValue(kvs: Seq[(String, Int)], out: JsonWriter): _root_.scala.Unit = {
          out.writeObjectStart()
          kvs.foreach { case (k, v) =>
            out.writeKey(k)
            out.writeVal(v)
          }
          out.writeObjectEnd()
        }

        override val nullValue: Seq[(String, Int)] = Seq.empty
      }
      verifySerDeser(codecOfSeqOfTuples, Seq("foo" -> 1, "bar" -> 2, "foo" -> 3),"""{"foo":1,"bar":2,"foo":3}""")
    }
    "serialize and deserialize raw untouched bytes using a custom value codec" in {
      object RawVal {
        def apply(s: String) = new RawVal(s)

        implicit val codec: JsonValueCodec[RawVal] = new JsonValueCodec[RawVal] {
          override def decodeValue(in: JsonReader, default: RawVal): RawVal = new RawVal(in.readRawValAsBytes())

          override def encodeValue(x: RawVal, out: JsonWriter): _root_.scala.Unit = out.writeRawVal(x.bs)

          override val nullValue: RawVal = new RawVal(new _root_.scala.Array[_root_.scala.Byte](0))
        }

        private case class Nested(xx: _root_.java.lang.Boolean, yy: _root_.java.lang.Boolean)

        private case class TopLevel(y: Nested)

        private case object TopLevel {
          implicit val codec: JsonValueCodec[TopLevel] = make
        }
      }

      case class RawVal private(bs: _root_.scala.Array[_root_.scala.Byte]) {
        def this(s: String) = this(s.getBytes(UTF_8))

        override lazy val hashCode: Int = MurmurHash3.arrayHash(bs)

        override def equals(obj: Any): _root_.scala.Boolean = obj match {
          case that: RawVal => _root_.java.util.Arrays.equals(bs, that.bs)
          case _ => false
        }

        lazy val isValid: _root_.java.lang.Boolean = try {
          val topLevel = readFromArray[RawVal.TopLevel](bs)
          topLevel.y.xx & !topLevel.y.yy
        } catch {
          case NonFatal(_) => false
        }
      }

      case class Message(param1: String, param2: String, payload: RawVal, param3: String)

      val rawVal = RawVal("""{"x":[-1.0,1,4.0E20],"y":{"xx":true,"yy":false,"zz":null},"z":"Z"}""")
      rawVal.isValid shouldBe true
      verifySerDeser(make[Message],
        Message("A", "B", rawVal, "C"),
        """{"param1":"A","param2":"B","payload":{"x":[-1.0,1,4.0E20],"y":{"xx":true,"yy":false,"zz":null},"z":"Z"},"param3":"C"}""")
    }
    "serialize and deserialize nested options without loss of information" in {
      case class NestedOptions(y: Option[String], x: Option[Option[Option[String]]] = _root_.scala.None)

      val codecOfNestedOptions = make[NestedOptions]
      verifyDeser(codecOfNestedOptions,
        NestedOptions(_root_.scala.None, _root_.scala.None), """{"y":null,"x":null}""")
      verifySerDeser(codecOfNestedOptions,
        NestedOptions(_root_.scala.Some("VVV"), _root_.scala.None), """{"y":"VVV"}""")
      verifySerDeser(codecOfNestedOptions,
        NestedOptions(_root_.scala.None, _root_.scala.Some(_root_.scala.Some(_root_.scala.Some("VVV")))),
        """{"x":{"type":"Some","value":{"type":"Some","value":"VVV"}}}""")
      verifySerDeser(codecOfNestedOptions,
        NestedOptions(_root_.scala.None, _root_.scala.Some(_root_.scala.None)), """{"x":{"type":"None"}}""")
      verifySerDeser(codecOfNestedOptions,
        NestedOptions(_root_.scala.None, _root_.scala.Some(_root_.scala.Some(_root_.scala.None))),
        """{"x":{"type":"Some","value":{"type":"None"}}}""")
    }
    "serialize and deserialize Option[Option[_]] to distinguish `null` field values and missing fields" in {
      case class Model(field1: Option[String], field2: Option[Option[String]] = _root_.scala.None)

      verifySerDeser(make[List[Model]](CodecMakerConfig.withSkipNestedOptionValues(true)),
        List(
          Model(_root_.scala.Some("VVV"), _root_.scala.Some(_root_.scala.Some("WWW"))),
          Model(_root_.scala.None),
          Model(_root_.scala.None, _root_.scala.Some(_root_.scala.None))),
        """[{"field1":"VVV","field2":"WWW"},{},{"field2":null}]""")
      verifySerDeser(makeWithSkipNestedOptionValues[List[Model]],
        List(
          Model(_root_.scala.Some("VVV"), _root_.scala.Some(_root_.scala.Some("WWW"))),
          Model(_root_.scala.None),
          Model(_root_.scala.None, _root_.scala.Some(_root_.scala.None))),
        """[{"field1":"VVV","field2":"WWW"},{},{"field2":null}]""")
    }
    "deserialize both `null` field values and missing fields as None for Option[Option[_]] when the distinguishNullAndMissingNestedOptions flag is off" in {
      case class Model(field1: Option[String], field2: Option[Option[String]] = _root_.scala.None)

      val codecOfModels = make[List[Model]](CodecMakerConfig.withSkipNestedOptionValues(true)
        .withDistinguishNullAndMissingNestedOptions(false))
      verifySerDeser(codecOfModels,
        List(Model(_root_.scala.Some("VVV"), _root_.scala.Some(_root_.scala.Some("WWW"))), Model(_root_.scala.None)),
        """[{"field1":"VVV","field2":"WWW"},{}]""")
      verifySer(codecOfModels, List(Model(_root_.scala.None, _root_.scala.Some(_root_.scala.None))), """[{"field2":null}]""")
      verifyDeser(codecOfModels, List(Model(_root_.scala.None)), """[{"field1":null,"field2":null}]""")
      val codecOfNestedOptions = make[List[Option[Option[Int]]]](CodecMakerConfig.withSkipNestedOptionValues(true)
        .withDistinguishNullAndMissingNestedOptions(false))
      verifySer(codecOfNestedOptions,
        List(_root_.scala.None, _root_.scala.Some(_root_.scala.None), _root_.scala.Some(_root_.scala.Some(1))),
        """[null,null,1]""")
      verifyDeser(codecOfNestedOptions, List(_root_.scala.None, _root_.scala.Some(_root_.scala.Some(1))), """[null,1]""")
      verifyDeser(make[List[Option[Option[Int]]]](CodecMakerConfig.withSkipNestedOptionValues(true)),
        List(_root_.scala.Some(_root_.scala.None), _root_.scala.Some(_root_.scala.Some(1))), """[null,1]""")
    }
    "serialize and deserialize Nullable[_] to distinguish `null` field values and missing fields using a custom value codec" in {
      sealed trait Nullable[+A]

      case class Value[A](a: A) extends Nullable[A]

      case object Missing extends Nullable[Nothing]

      case object NullValue extends Nullable[Nothing]

      object Nullable {
        def codec[A](valueCodec: JsonValueCodec[A]): JsonValueCodec[Nullable[A]] = new JsonValueCodec[Nullable[A]] {
          override def decodeValue(in: JsonReader, default: Nullable[A]): Nullable[A] =
            if (in.isNextToken('n')) in.readNullOrError(NullValue, "expected `null` value")
            else {
              in.rollbackToken()
              new Value(valueCodec.decodeValue(in, null.asInstanceOf[A]))
            }

          override def encodeValue(x: Nullable[A], out: JsonWriter): _root_.scala.Unit =
            x match {
              case v: Value[A] => valueCodec.encodeValue(v.a, out)
              case NullValue => out.writeNull()
              case Missing => out.encodeError("cannot serialize `Missing` out of a class instance")
            }

          override def nullValue: Nullable[A] = Missing
        }

        implicit val stringCodec: JsonValueCodec[Nullable[String]] = codec(make[String])
      }

      case class Model(field1: String, field2: Nullable[String] = Missing)

      verifySerDeser(make[List[Model]], List(Model("VVV", Value("WWW")), Model("VVV", Missing), Model("VVV", NullValue)),
        """[{"field1":"VVV","field2":"WWW"},{"field1":"VVV"},{"field1":"VVV","field2":null}]""")
    }
    "serialize and deserialize case classes as JSON arrays using a custom value codec" in {
      case class Obj(keyValues: Seq[KeyValue])

      case class KeyValue(key: String, value: String)

      implicit val codecOfKeyValue: JsonValueCodec[KeyValue] = new JsonValueCodec[KeyValue] {
        override def decodeValue(in: JsonReader, default: KeyValue): KeyValue =
          if (in.isNextToken('[')) {
            val k = in.readString(null)
            if (!in.isNextToken(',')) in.commaError()
            val v = in.readString(null)
            if (!in.isNextToken(']')) in.arrayEndError()
            new KeyValue(k, v)
          } else in.readNullOrTokenError(default, '[')

        override def encodeValue(x: KeyValue, out: JsonWriter): _root_.scala.Unit = {
          out.writeArrayStart()
          out.writeVal(x.key)
          out.writeVal(x.value)
          out.writeArrayEnd()
        }

        override def nullValue: KeyValue = null
      }
      verifySerDeser(make[Obj], Obj(Seq(KeyValue("a", "1"), KeyValue("b", "2"), KeyValue("c", "3"))),
        """{"keyValues":[["a","1"],["b","2"],["c","3"]]}""")
    }
    "serialize and deserialize JSON objects to case classes with maps using a custom value codec" in {
      case class Lang(id: String, content: String)

      case class Doc(id: String, tags: List[String], langs: Map[String, Lang])

      def customDocCodec(supportedLangs: Set[String]): JsonValueCodec[Doc] = new JsonValueCodec[Doc] {
        private[this] val langCodec: JsonValueCodec[Lang] = make
        private[this] val listOfStringCodec: JsonValueCodec[List[String]] = make

        override def decodeValue(in: JsonReader, default: Doc): Doc =  if (in.isNextToken('{')) {
          var _id: String = null
          var _tags: List[String] = _root_.scala.Nil
          var _langs: Map[String, Lang] = Map.empty
          var p0 = 0x3
          if (!in.isNextToken('}')) {
            in.rollbackToken()
            var s: String = null
            while ((s eq null) || in.isNextToken(',')) {
              s = in.readKeyAsString()
              if (s == "id") {
                if ((p0 & 0x1) != 0) p0 ^= 0x1
                else in.duplicatedKeyError(s)
                _id = in.readString(_id)
              } else if (s == "tags") {
                if ((p0 & 0x2) != 0) p0 ^= 0x2
                else in.duplicatedKeyError(s)
                _tags = listOfStringCodec.decodeValue(in, _tags)
              } else if (supportedLangs.contains(s)) {
                if (_langs.contains(s)) in.duplicatedKeyError(s)
                _langs = _langs.updated(s, langCodec.decodeValue(in, langCodec.nullValue))
              } else in.skip()
            }
            if (!in.isCurrentToken('}')) in.objectEndOrCommaError()
          }
          if ((p0 & 0x1) != 0) in.requiredFieldError("id")
          new Doc(id = _id, tags = _tags, langs = _langs)
        } else in.readNullOrTokenError(default, '{')

        override def encodeValue(x: Doc, out: JsonWriter): _root_.scala.Unit = {
          out.writeObjectStart()
          out.writeNonEscapedAsciiKey("id")
          out.writeVal(x.id)
          out.writeNonEscapedAsciiKey("tags")
          listOfStringCodec.encodeValue(x.tags, out)
          x.langs.foreach { kv =>
            out.writeNonEscapedAsciiKey(kv._1)
            langCodec.encodeValue(kv._2, out)
          }
          out.writeObjectEnd()
        }

        override def nullValue: Doc = null
      }

      val json = """{"id":"1","tags":["a","b"],"en":{"id":"en-1","content":"English text"},"de":{"id":"de-1","content":"German text"}}"""
      verifySerDeser(customDocCodec(Set("en", "de")),
        Doc("1", List("a", "b"), Map("en" -> Lang("en-1", "English text"), "de" -> Lang("de-1", "German text"))),
        json)
    }
    "serialize and deserialize case classes with refined type fields" in {
      case class Preference[V](key: String, kind: Kind.Aux[V], value: V)

      verifySerDeser(make[Preference[LocalDate]],
        Preference[LocalDate]("VVV", Kind.of[LocalDate]("LocalDate"), LocalDate.of(2022, 7, 18)),
        """{"key":"VVV","kind":"LocalDate","value":"2022-07-18"}""")
      verifySerDeser(make[Preference[Double]],
        Preference[Double]("WWW", Kind.of[Double]("Double"), 1.2),
        """{"key":"WWW","kind":"Double","value":1.2}""")
    }
    "serialize and deserialize generic options using an implicit function" in {
      implicit def make[A : JsonValueCodec]: JsonValueCodec[Option[A]] = JsonCodecMaker.make

      implicit val aCodec: JsonValueCodec[String] = JsonCodecMaker.make
      verifySerDeser(implicitly[JsonValueCodec[Option[String]]], Option("VVV"), """"VVV"""")
      verifySerDeser(implicitly[JsonValueCodec[Option[String]]], _root_.scala.None, """null""")
    }
    "serialize and deserialize generic lists using an implicit function" in {
      implicit def make[A : JsonValueCodec]: JsonValueCodec[List[A]] = JsonCodecMaker.make

      implicit val aCodec: JsonValueCodec[String] = JsonCodecMaker.make
      verifySerDeser(implicitly[JsonValueCodec[List[String]]], List("VVV", "WWW"), """["VVV","WWW"]""")
    }
    "serialize and deserialize generic classes using an implicit function" in {
      case class GenDoc[A, B, C](a: A, opt: Option[B], list: List[C])

      object GenDoc {
        implicit def make[A : JsonValueCodec, B : JsonValueCodec, C : JsonValueCodec]: JsonValueCodec[GenDoc[A, B, C]] =
          JsonCodecMaker.make
      }

      implicit val aCodec: JsonValueCodec[_root_.scala.Boolean] = make
      implicit val bCodec: JsonValueCodec[String] = make
      implicit val cCodec: JsonValueCodec[Int] = make
      verifySerDeser(implicitly[JsonValueCodec[GenDoc[_root_.scala.Boolean, String, Int]]],
        GenDoc(true, _root_.scala.Some("VVV"), List(1, 2, 3)), """{"a":true,"opt":"VVV","list":[1,2,3]}""")

      case class NoFields()

      case class Sizes(a: NoFields, b: List[Int], c: Option[List[Int]])

      // has the same name as the method generated by the Scala 2 macro for `NoFields`
      implicit def e3(implicit x: Ordering[String], y: Ordering[Int]): JsonValueCodec[List[Int]] = new JsonValueCodec[List[Int]] {
        override def decodeValue(in: JsonReader, default: List[Int]): List[Int] = List.fill(in.readInt())(0)

        override def encodeValue(x: List[Int], out: JsonWriter): _root_.scala.Unit = out.writeVal(x.size)

        override def nullValue: List[Int] = _root_.scala.Nil
      }

      verifySerDeser(make[Sizes], Sizes(NoFields(), List(0, 0), Option(List(0))), """{"a":{},"b":2,"c":1}""")
    }
    "don't generate codecs for generic classes and an implicit function with a missing codec" in {
      assert(intercept[TestFailedException](assertCompiles {
        """case class GenDoc[A, B, C](a: A, opt: Option[B], list: List[C])
          |
          |object GenDoc {
          |  implicit def make[A, B : JsonValueCodec, C : JsonValueCodec]: JsonValueCodec[GenDoc[A, B, C]] =
          |    JsonCodecMaker.make
          |}
          |""".stripMargin
      }).getMessage.contains(if (ScalaVersionCheck.isScala2) {
        "Only sealed traits or abstract classes are supported as an ADT base. Please consider sealing the 'A' or provide a custom implicitly accessible codec for it."
      } else {
        "No implicit 'com.github.plokhotnyuk.jsoniter_scala.core.JsonValueCodec[_ >: scala.Nothing <: scala.Any]' defined for 'A'."
      }))
    }
    "serialize and deserialize classes using implicit codecs of nested classes when derivation of nested classes is turned off" in {
      implicit val userIdCodec: JsonValueCodec[UserId] = make[UserId](CodecMakerConfig.withDeriveNestedClasses(false))
      implicit val orderIdCodec: JsonValueCodec[OrderId] = make[OrderId](CodecMakerConfig.withDeriveNestedClasses(false))
      implicit val adtCodec: JsonValueCodec[AdtBase] = make[AdtBase](CodecMakerConfig.withDeriveNestedClasses(false))
      implicit val userIdKeyCodec: JsonKeyCodec[UserId] = new JsonKeyCodec[UserId] {
        override def decodeKey(in: JsonReader): UserId = UserId(in.readKeyAsString())

        override def encodeKey(x: UserId, out: JsonWriter): _root_.scala.Unit = out.writeKey(x.id)
      }

      case class Nested(id: UserId, ids: List[OrderId], adt: Option[AdtBase], t: (OrderId, Int), m: Map[UserId, Int],
                        oo: Option[Option[String]])

      verifySerDeser(make[Nested](CodecMakerConfig.withDeriveNestedClasses(false)),
        Nested(UserId("VVV"), List(OrderId(1)), _root_.scala.Some(CCC(2, "WWW")), (OrderId(3), 4), Map(UserId("XXX") -> 5),
          _root_.scala.Some(_root_.scala.Some("YYY"))),
        """{"id":"VVV","ids":[1],"adt":{"type":"CCC","a":2,"b":"WWW"},"t":[3,4],"m":{"XXX":5},"oo":{"type":"Some","value":"YYY"}}""")
      verifySerDeser(make[Nested](CodecMakerConfig.withDeriveNestedClasses(false).withSkipNestedOptionValues(true)),
        Nested(UserId("VVV"), List(), _root_.scala.None, (OrderId(3), 4), Map(), _root_.scala.Some(_root_.scala.Some("YYY"))),
        """{"id":"VVV","t":[3,4],"oo":"YYY"}""")

      implicit val levelCodec: JsonValueCodec[Level] = make[Level](CodecMakerConfig.withDeriveNestedClasses(false))
      implicit val locationTypeCodec: JsonValueCodec[LocationType.LocationType] =
        make[LocationType.LocationType](CodecMakerConfig.withDeriveNestedClasses(false))

      case class EnumFields(l: Level, lt: LocationType.LocationType)

      verifySerDeser(make[EnumFields](CodecMakerConfig.withDeriveNestedClasses(false)),
        EnumFields(Level.HIGH, LocationType.GPS), """{"l":"HIGH","lt":"GPS"}""")

      implicit val dddCodec: JsonValueCodec[DDD.type] = make[DDD.type](CodecMakerConfig.withDeriveNestedClasses(false))

      case class ObjectField(d: DDD.type)

      verifySerDeser(make[ObjectField](CodecMakerConfig.withDeriveNestedClasses(false)), ObjectField(DDD), """{"d":{}}""")

      case class Wrapper(s: String)

      implicit val wrapperCodec: JsonValueCodec[Wrapper] =
        make[Wrapper](CodecMakerConfig.withDeriveNestedClasses(false).withInlineOneValueClasses(true))
      implicit val wrapperKeyCodec: JsonKeyCodec[Wrapper] = new JsonKeyCodec[Wrapper] {
        override def decodeKey(in: JsonReader): Wrapper = Wrapper(in.readKeyAsString())

        override def encodeKey(x: Wrapper, out: JsonWriter): _root_.scala.Unit = out.writeKey(x.s)
      }

      case class Wrappers(w: Wrapper, m: Map[Wrapper, Int])

      verifySerDeser(make[Wrappers](CodecMakerConfig.withDeriveNestedClasses(false).withInlineOneValueClasses(true)),
        Wrappers(Wrapper("VVV"), Map(Wrapper("WWW") -> 1)), """{"w":"VVV","m":{"WWW":1}}""")

      implicit val eitherCodec: JsonValueCodec[Either[String, Int]] =
        make[Either[String, Int]](CodecMakerConfig.withDeriveNestedClasses(false))

      case class EitherField(e: Either[String, Int])

      verifySerDeser(make[EitherField](CodecMakerConfig.withDeriveNestedClasses(false)),
        EitherField(_root_.scala.util.Right(1)), """{"e":{"type":"Right","value":1}}""")
      verifySerDeser(make[Recursive](CodecMakerConfig.withDeriveNestedClasses(false).withAllowRecursiveTypes(true)),
        Recursive("VVV", 1.1, List(1, 2, 3), Map('S' -> Recursive("WWW", 2.2, List(4, 5, 6), Map()))),
        """{"s":"VVV","bd":1.1,"l":[1,2,3],"m":{"S":{"s":"WWW","bd":2.2,"l":[4,5,6]}}}""")

      sealed trait Tree

      case class Node(children: List[Tree]) extends Tree

      case object Leaf extends Tree

      verifySerDeser(make[Tree](CodecMakerConfig.withDeriveNestedClasses(false).withAllowRecursiveTypes(true)),
        Node(List(Leaf, Node(List()))), """{"type":"Node","children":[{"type":"Leaf"},{"type":"Node"}]}""")

      sealed trait Shape

      case class Circle(r: Double) extends Shape

      case object Dot extends Shape

      implicit val circleCodec: JsonValueCodec[Circle] =
        make[Circle](CodecMakerConfig.withDeriveNestedClasses(false).withFieldNameMapper(JsonCodecMaker.EnforcePascalCase))

      verifySerDeser(make[Shape](CodecMakerConfig.withDeriveNestedClasses(false)), Circle(1.5),
        """{"type":"Circle","r":1.5}""")
      verifySerDeser(make[Shape](CodecMakerConfig.withDeriveNestedClasses(false).withDiscriminatorFieldName(_root_.scala.None)),
        Circle(1.5), """{"Circle":{"R":1.5}}""")
      verifySerDeser(make[Shape](CodecMakerConfig.withDeriveNestedClasses(false).withDiscriminatorFieldName(_root_.scala.None)),
        Dot, """"Dot"""")
      verifySerDeser(make[Circle](CodecMakerConfig.withDeriveNestedClasses(false).withAlwaysEmitDiscriminator(true)),
        Circle(1.5), """{"type":"Circle","r":1.5}""")
      verifySerDeser(make[Shape](CodecMakerConfig.withDeriveNestedClasses(false).withAlwaysEmitDiscriminator(true)),
        Dot, """{"type":"Dot"}""")
    }
    "don't generate codecs for classes without implicit codecs of nested classes when derivation of nested classes is turned off" in {
      def message(tpe: String, codec: String = "JsonValueCodec"): String = {
        if (ScalaVersionCheck.isScala2) s"No implicit 'com.github.plokhotnyuk.jsoniter_scala.core.$codec[_]' defined for '$tpe'."
        else s"No implicit 'com.github.plokhotnyuk.jsoniter_scala.core.$codec[_ >: scala.Nothing <: scala.Any]' defined for '$tpe'."
      } + " Please provide an implicitly accessible codec for it or turn on the " +
        "'com.github.plokhotnyuk.jsoniter_scala.macros.CodecMakerConfig.deriveNestedClasses' option."

      assert(intercept[TestFailedException](assertCompiles {
        """case class Inner(i: Int)
          |
          |case class Outer(inners: List[Option[Inner]])
          |
          |JsonCodecMaker.make[Outer](CodecMakerConfig.withDeriveNestedClasses(false))""".stripMargin
      }).getMessage.contains(message("Inner")))
      assert(intercept[TestFailedException](assertCompiles {
        """case class Outer(id: UserId)
          |
          |JsonCodecMaker.make[Outer](CodecMakerConfig.withDeriveNestedClasses(false))""".stripMargin
      }).getMessage.contains(message("com.github.plokhotnyuk.jsoniter_scala.macros.UserId")))
      assert(intercept[TestFailedException](assertCompiles {
        """case class Outer(m: Map[UserId, Int])
          |
          |JsonCodecMaker.make[Outer](CodecMakerConfig.withDeriveNestedClasses(false))""".stripMargin
      }).getMessage.contains(message("com.github.plokhotnyuk.jsoniter_scala.macros.UserId", "JsonKeyCodec")))
      assert(intercept[TestFailedException](assertCompiles {
        """case class Outer(m: Map[UserId, Int])
          |
          |JsonCodecMaker.make[Outer](CodecMakerConfig.withDeriveNestedClasses(false).withMapAsArray(true))""".stripMargin
      }).getMessage.contains(message("com.github.plokhotnyuk.jsoniter_scala.macros.UserId")))
      assert(intercept[TestFailedException](assertCompiles {
        """case class Outer(l: Level)
          |
          |JsonCodecMaker.make[Outer](CodecMakerConfig.withDeriveNestedClasses(false))""".stripMargin
      }).getMessage.contains(message("com.github.plokhotnyuk.jsoniter_scala.macros.Level")))
      assert(intercept[TestFailedException](assertCompiles {
        """case class Outer(m: Map[Level, Int])
          |
          |JsonCodecMaker.make[Outer](CodecMakerConfig.withDeriveNestedClasses(false))""".stripMargin
      }).getMessage.contains(message("com.github.plokhotnyuk.jsoniter_scala.macros.Level", "JsonKeyCodec")))
      val locationType = "com.github.plokhotnyuk.jsoniter_scala.macros.LocationType.Value"
      assert(intercept[TestFailedException](assertCompiles {
        """case class Outer(lt: LocationType.LocationType)
          |
          |JsonCodecMaker.make[Outer](CodecMakerConfig.withDeriveNestedClasses(false))""".stripMargin
      }).getMessage.contains(message(locationType)))
      assert(intercept[TestFailedException](assertCompiles {
        """case class Outer(m: Map[LocationType.LocationType, Int])
          |
          |JsonCodecMaker.make[Outer](CodecMakerConfig.withDeriveNestedClasses(false))""".stripMargin
      }).getMessage.contains(message(locationType, "JsonKeyCodec")))
      assert(intercept[TestFailedException](assertCompiles {
        """sealed trait Base
          |
          |case object Leaf extends Base
          |
          |case class Outer(bases: Map[String, Base])
          |
          |JsonCodecMaker.make[Outer](CodecMakerConfig.withDeriveNestedClasses(false))""".stripMargin
      }).getMessage.contains(message("Base")))
      assert(intercept[TestFailedException](assertCompiles {
        """trait NotSealed
          |
          |case class Outer(ns: Option[NotSealed])
          |
          |JsonCodecMaker.make[Outer](CodecMakerConfig.withDeriveNestedClasses(false))""".stripMargin
      }).getMessage.contains {
        "Only sealed traits or abstract classes are supported as an ADT base. Please consider sealing the 'NotSealed' or " +
          "provide a custom implicitly accessible codec for it."
      })
      assert(intercept[TestFailedException](assertCompiles {
        """case object Obj
          |
          |case class Outer(o: Obj.type)
          |
          |JsonCodecMaker.make[Outer](CodecMakerConfig.withDeriveNestedClasses(false))""".stripMargin
      }).getMessage.contains(message {
        if (ScalaVersionCheck.isScala2) "Obj.type"
        else "Obj"
      }))
      assert(intercept[TestFailedException](assertCompiles {
        """case class Inner(i: Int)
          |
          |case class Outer(inners: List[Option[Inner]])
          |
          |JsonCodecMaker.make[Outer](CodecMakerConfig.withDeriveNestedClasses(false).withEncodingOnly(true))""".stripMargin
      }).getMessage.contains(message("Inner")))
      assert(intercept[TestFailedException](assertCompiles {
        """case class Outer(id: UserId)
          |
          |JsonCodecMaker.make[Outer](CodecMakerConfig.withDeriveNestedClasses(false).withEncodingOnly(true))""".stripMargin
      }).getMessage.contains(message("com.github.plokhotnyuk.jsoniter_scala.macros.UserId")))
      assert(intercept[TestFailedException](assertCompiles {
        """sealed trait Base
          |
          |case object Leaf extends Base
          |
          |case class Outer(bases: Map[String, Base])
          |
          |JsonCodecMaker.make[Outer](CodecMakerConfig.withDeriveNestedClasses(false).withEncodingOnly(true))""".stripMargin
      }).getMessage.contains(message("Base")))
      assert(intercept[TestFailedException](assertCompiles {
        """case object Obj
          |
          |case class Outer(o: Obj.type)
          |
          |JsonCodecMaker.make[Outer](CodecMakerConfig.withDeriveNestedClasses(false).withEncodingOnly(true))""".stripMargin
      }).getMessage.contains(message {
        if (ScalaVersionCheck.isScala2) "Obj.type"
        else "Obj"
      }))
      assert(intercept[TestFailedException](assertCompiles {
        """case class Outer(l: Level)
          |
          |JsonCodecMaker.make[Outer](CodecMakerConfig.withDeriveNestedClasses(false).withEncodingOnly(true))""".stripMargin
      }).getMessage.contains(message("com.github.plokhotnyuk.jsoniter_scala.macros.Level")))
      assert(intercept[TestFailedException](assertCompiles {
        """case class Outer(lt: LocationType.LocationType)
          |
          |JsonCodecMaker.make[Outer](CodecMakerConfig.withDeriveNestedClasses(false).withEncodingOnly(true))""".stripMargin
      }).getMessage.contains(message(locationType)))
      assert(intercept[TestFailedException](assertCompiles {
        """case class Outer(m: Map[UserId, Int])
          |
          |JsonCodecMaker.make[Outer](CodecMakerConfig.withDeriveNestedClasses(false).withEncodingOnly(true))""".stripMargin
      }).getMessage.contains(message("com.github.plokhotnyuk.jsoniter_scala.macros.UserId", "JsonKeyCodec")))
      assert(intercept[TestFailedException](assertCompiles {
        """case class Outer(m: Map[Level, Int])
          |
          |JsonCodecMaker.make[Outer](CodecMakerConfig.withDeriveNestedClasses(false).withEncodingOnly(true))""".stripMargin
      }).getMessage.contains(message("com.github.plokhotnyuk.jsoniter_scala.macros.Level", "JsonKeyCodec")))
      assert(intercept[TestFailedException](assertCompiles {
        """case class Outer(m: Map[LocationType.LocationType, Int])
          |
          |JsonCodecMaker.make[Outer](CodecMakerConfig.withDeriveNestedClasses(false).withEncodingOnly(true))""".stripMargin
      }).getMessage.contains(message(locationType, "JsonKeyCodec")))
      assert(intercept[TestFailedException](assertCompiles {
        """case class Wrapper(s: String)
          |
          |case class Outer(w: Wrapper)
          |
          |JsonCodecMaker.make[Outer](CodecMakerConfig.withDeriveNestedClasses(false).withInlineOneValueClasses(true))""".stripMargin
      }).getMessage.contains(message("Wrapper")))
      assert(intercept[TestFailedException](assertCompiles {
        """case class Wrapper(s: String)
          |
          |implicit val wrapperCodec: JsonValueCodec[Wrapper] = null
          |
          |case class Outer(m: Map[Wrapper, Int])
          |
          |JsonCodecMaker.make[Outer](CodecMakerConfig.withDeriveNestedClasses(false).withInlineOneValueClasses(true))""".stripMargin
      }).getMessage.contains(message("Wrapper", "JsonKeyCodec")))
      assert(intercept[TestFailedException](assertCompiles {
        """case class Outer(e: Either[String, Int])
          |
          |JsonCodecMaker.make[Outer](CodecMakerConfig.withDeriveNestedClasses(false))""".stripMargin
      }).getMessage.contains(message {
        if (ScalaVersionCheck.isScala2) "scala.util.Either[String,Int]"
        else "scala.util.Either[scala.Predef.String, scala.Int]"
      }))
      assert(intercept[TestFailedException](assertCompiles {
        """sealed class Shape(val inner: List[Circle])
          |
          |final class Circle extends Shape(List())
          |
          |JsonCodecMaker.make[Shape](CodecMakerConfig.withDeriveNestedClasses(false))""".stripMargin
      }).getMessage.contains(message("Circle")))
    }
    "serialize and deserialize case classes with self-type" in {
      import Person._

      verifySerDeser(myEventCodec, MyEvent(Props("John", 42)), """{"props":{"name":"John","age":42}}""")
      verifySerDeser(myEventCodec2, MyEvent(Props("John", 42)), """{"props":{"name":"John","age":42}}""")
      verifySerDeser(myEventsCodec, MyEvents(_root_.scala.Some(Props("John", 42)), List(Props("Jane", 24))),
        """{"props":{"name":"John","age":42},"propsList":[{"name":"Jane","age":24}]}""")
      verifySerDeser(myEvent3Codec, new MyEvent3(Props("John", 42)), """{"props":{"name":"John","age":42}}""")
      verifySerDeser(Team.myEventCodec, Team.MyEvent(List("John", "Jane")), """{"props":["John","Jane"]}""")
    }
    "serialize and deserialize a custom collection that implements a scala collection" in {
      verifySerDeser(make[zio.Chunk[String]], zio.Chunk("VVV", "WWW"), """["VVV","WWW"]""")
    }
    "serialize and deserialize case classes with value classes" in {
      case class ValueClassTypes(uid: UserId, oid: OrderId)

      verifySerDeser(make[ValueClassTypes],
        ValueClassTypes(UserId("123abc"), OrderId(123123)), """{"uid":"123abc","oid":123123}""")
    }
    "serialize and deserialize collection fields of value classes" in {
      verifySerDeser(make[UserIds], UserIds(List("VVV", "WWW")), """["VVV","WWW"]""")
    }
    "serialize and deserialize top-level value classes" in {
      verifySerDeser(make[UserId], UserId("123abc"), """"123abc"""")
      verifySerDeser(make[OrderId], OrderId(123123), "123123")
    }
    "serialize and deserialize arrays of value classes" in {
      verifySerDeser(make[Array[UserId]], _root_.scala.Array(UserId("123abc"), UserId("123def")), """["123abc","123def"]""")
      verifySerDeser(make[Array[OrderId]], _root_.scala.Array(OrderId(123123), OrderId(123456)), "[123123,123456]")
    }
    "serialize and deserialize maps with value class keys" in {
      verifySerDeser(make[Map[OrderId, UserId]], Map(OrderId(123123) -> UserId("123abc")), """{"123123":"123abc"}""")
      verifySerDeser(make[Map[UserId, OrderId]], Map(UserId("123abc") -> OrderId(123123)), """{"123abc":123123}""")
    }
    "serialize and deserialize stringified top-level value classes" in {
      verifySerDeser(make[OrderId](CodecMakerConfig.withIsStringified(true)), OrderId(123123), """"123123"""")
    }
    "serialize and deserialize value classes with type aliases" in {
      verifySerDeser(make[Alias.UserId], Alias.UserId("123abc"), """"123abc"""")
      verifySerDeser(make[Alias.OrderId], Alias.OrderId(123123), "123123")
    }
    "serialize and deserialize value classes with generic type values" in {
      verifySerDeser(make[Generic.UserId[String]], Generic.UserId[String]("123abc"), """"123abc"""")
      verifySerDeser(make[Generic.OrderId[Int]], Generic.OrderId[Int](123123), "123123")
    }    
    "serialize and deserialize case classes with one value classes when turned on inlining of one value classes" in {
      case class UserId(value: String)

      case class OrderId(value: Int)

      case class OneValueClassTypes(uid: UserId, oid: OrderId)

      verifySerDeser(make[OneValueClassTypes](CodecMakerConfig.withInlineOneValueClasses(true)),
        OneValueClassTypes(UserId("123abc"), OrderId(123123)), """{"uid":"123abc","oid":123123}""")

      case class TransientUserId(@transient source: String = "unknown", value: String)

      case class TransientOrderId(@transient source: Int = -1, value: Int)

      case class TransientOneValueClassTypes(uid: TransientUserId, oid: TransientOrderId)

      verifySerDeser(make[TransientOneValueClassTypes](CodecMakerConfig.withInlineOneValueClasses(true)),
        TransientOneValueClassTypes(TransientUserId(value = "123abc"), TransientOrderId(value = 123123)),
        """{"uid":"123abc","oid":123123}""")
      verifySerDeser(make[Map[TransientUserId, TransientOrderId]](CodecMakerConfig.withInlineOneValueClasses(true)),
        Map(TransientUserId(value = "123abc") -> TransientOrderId(value = 123123)), """{"123abc":123123}""")

      case class DependentTransientUserId(value: String)(@transient val length: Int = value.length)

      verifyDeserByCheck(make[Map[DependentTransientUserId, List[DependentTransientUserId]]](CodecMakerConfig.withInlineOneValueClasses(true)),
        """{"123abc":["1234"]}""", (x: Map[DependentTransientUserId, List[DependentTransientUserId]]) => {
          x.head._1.length shouldBe 6
          x.head._2.head.length shouldBe 4
        })
    }
    "serialize and deserialize top-level value one value classes when turned on inlining of one value classes" in {
      case class UserId(value: String)

      case class OrderId(value: Int)

      verifySerDeser(make[UserId](CodecMakerConfig.withInlineOneValueClasses(true)), UserId("123abc"), """"123abc"""")
      verifySerDeser(make[OrderId](CodecMakerConfig.withInlineOneValueClasses(true)), OrderId(123123), "123123")
    }
    "serialize and deserialize arrays of one value classes when turned on inlining of one value classes" in {
      case class UserId(value: String)

      case class OrderId(value: Int)

      verifySerDeser(make[Array[UserId]](CodecMakerConfig.withInlineOneValueClasses(true)),
        _root_.scala.Array(UserId("123abc"), UserId("123def")), """["123abc","123def"]""")
      verifySerDeser(make[Array[OrderId]](CodecMakerConfig.withInlineOneValueClasses(true)),
        _root_.scala.Array(OrderId(123123), OrderId(123456)), "[123123,123456]")
    }
    "serialize and deserialize a collection field of one value classes" in {
      case class UserIds(l: List[String])

      verifySerDeser(make[UserIds](CodecMakerConfig.withInlineOneValueClasses(true)),
        UserIds(List("VVV", "WWW")), """["VVV","WWW"]""")
    }
    "serialize and deserialize a generic type field of one value classes" in {
      case class UserIds[T](l: T)

      verifySerDeser(make[UserIds[List[String]]](CodecMakerConfig.withInlineOneValueClasses(true)),
        UserIds(List("VVV", "WWW")), """["VVV","WWW"]""")
    }
    "serialize and deserialize a higher kind type field of one value classes" in {
      case class UserIds[F[_], A](l: F[A])

      verifySerDeser(make[UserIds[List, String]](CodecMakerConfig.withInlineOneValueClasses(true)),
        UserIds(List("VVV", "WWW")), """["VVV","WWW"]""")
    }
    "serialize and deserialize case classes with options" in {
      verifySerDeser(codecOfOptions,
        Options(Option("VVV"), Option(BigInt(4)), Option(Set()), Option(1L), Option(_root_.java.lang.Long.valueOf(2L)),
          Option(StandardTypes("WWW", BigInt(2), BigDecimal(3.3)))),
        """{"os":"VVV","obi":4,"osi":[],"ol":1,"ojl":2,"ost":{"s":"WWW","bi":2,"bd":3.3}}""")
      verifySerDeser(codecOfOptions,
        Options(_root_.scala.None, _root_.scala.None, _root_.scala.None, _root_.scala.None, _root_.scala.None,
          _root_.scala.None),
        """{}""")
    }
    "serialize and deserialize top-level options using null for None values" in {
      val codecOfOptionOfInt = make[Option[Int]]
      verifySerDeser(codecOfOptionOfInt, _root_.scala.None, "null")
      verifySerDeser(codecOfOptionOfInt, _root_.scala.Some(1), "1")

      case class Inner(a: Int, b: _root_.scala.Boolean, c: String)

      val codecOfOptionOfInner = make[Option[Inner]]
      verifySerDeser(codecOfOptionOfInner, _root_.scala.None, "null")
      verifySerDeser(codecOfOptionOfInner, _root_.scala.Some(Inner(1, b = true, "VVV")), """{"a":1,"b":true,"c":"VVV"}""")
    }
    "serialize and deserialize options in collections using null for None values" in {
      verifySerDeser(make[Array[Option[Int]]], _root_.scala.Array(_root_.scala.None, _root_.scala.Some(1)), "[null,1]")
      verifySerDeser(make[List[Option[Int]]], List(_root_.scala.Some(1), _root_.scala.None), "[1,null]")
      verifySerDeser(make[Set[Option[Int]]], Set(_root_.scala.Some(1), _root_.scala.None), "[1,null]")
      verifySerDeser(make[Map[String, Option[Int]]], Map("VVV" -> _root_.scala.None, "WWW" -> _root_.scala.Some(1)),
        """{"VVV":null,"WWW":1}""")
    }
    "don't generate codecs when options are used as keys in maps" in {
      assert(intercept[TestFailedException](assertCompiles {
        "JsonCodecMaker.make[Map[Option[Int], Option[String]]]"
      }).getMessage.contains {
        if (ScalaVersionCheck.isScala2) "No implicit 'com.github.plokhotnyuk.jsoniter_scala.core.JsonKeyCodec[_]' defined for 'Option[Int]'."
        else "No implicit 'com.github.plokhotnyuk.jsoniter_scala.core.JsonKeyCodec[_ >: scala.Nothing <: scala.Any]' defined for 'scala.Option[scala.Int]'."
      })
    }
    "serialize case classes with empty options as null when the transientNone flag is off" in {
      verifySerDeser(make[Options](CodecMakerConfig.withTransientNone(false)),
        Options(Option("VVV"), Option(BigInt(4)), Option(Set()), Option(1L), Option(_root_.java.lang.Long.valueOf(2L)),
          Option(StandardTypes("WWW", BigInt(2), BigDecimal(3.3)))),
        """{"os":"VVV","obi":4,"osi":[],"ol":1,"ojl":2,"ost":{"s":"WWW","bi":2,"bd":3.3}}""")
      verifySerDeser(make[Options](CodecMakerConfig.withTransientNone(false)),
        Options(_root_.scala.None, _root_.scala.None, _root_.scala.None, _root_.scala.None, _root_.scala.None,
          _root_.scala.None),
        """{"os":null,"obi":null,"osi":null,"ol":null,"ojl":null,"ost":null}""")
    }
    "serialize and deserialize top-level options" in {
      val codecOfStringOption = make[Option[String]]
      verifySerDeser(codecOfStringOption, _root_.scala.Some("VVV"), """"VVV"""")
      verifySerDeser(codecOfStringOption, _root_.scala.None, "null")
    }
    "serialize and deserialize stringified top-level numeric options" in {
      val codecOfStringifiedOption = make[Option[BigInt]](CodecMakerConfig.withIsStringified(true))
      verifySerDeser(codecOfStringifiedOption, _root_.scala.Some(BigInt(123)), """"123"""")
      verifySerDeser(codecOfStringifiedOption, _root_.scala.None, "null")
    }
    "throw parse exception in case of unexpected value for option" in {
      verifyDeserError(make[Option[String]], """no!!!""", "expected value or null, offset: 0x00000001")
    }
    "serialize and deserialize case classes with tuples" in {
      verifySerDeser(codecOfTuples, Tuples((1, 2.2, List('V')), ("VVV", 3, _root_.scala.Some(LocationType.GPS))),
        """{"t1":[1,2.2,["V"]],"t2":["VVV",3,"GPS"]}""")
    }
    "throw parse exception in case of unexpected number of JSON array values" in {
      verifyDeserError(codecOfTuples, """{"t1":[1,2.2],"t2":["VVV",3,"GPS"]}""", "expected ',', offset: 0x0000000c")
      verifyDeserError(codecOfTuples, """{"t1":[1,2.2,["V"]],"t2":["VVV",3,"GPS","XXX"]}""",
        "expected ']', offset: 0x00000027")
    }
    "serialize and deserialize top-level tuples" in {
      verifySerDeser(make[(String, Int)], ("VVV", 1), """["VVV",1]""")
    }
    "serialize and deserialize stringified top-level numeric tuples" in {
      verifySerDeser(make[(Long, Float, BigDecimal)](CodecMakerConfig.withIsStringified(true)),
        (1L, 2.2f, BigDecimal(3.3)), """["1","2.2","3.3"]""")
    }
    "serialize and deserialize tuples with type aliases" in {
      type I = Int
      type S = String

      case class Tuples(t1: (S, I), t2: (I, S))

      verifySerDeser(make[Tuples], Tuples(("VVV", 1), (2, "WWW")),
        """{"t1":["VVV",1],"t2":[2,"WWW"]}""")
      verifySerDeser(make[(S, I)], ("VVV", 1), """["VVV",1]""")
    }
    "serialize and deserialize case classes with arrays" in {
      val arrays = Arrays(_root_.scala.Array(_root_.scala.Array(1, 2), _root_.scala.Array(3, 4)),
        _root_.scala.Array[BigInt](1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17))
      val json = """{"aa":[[1,2],[3,4]],"a":[1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17]}"""
      verifySer(codecOfArrays, arrays, json)
      verifySer(make[Arrays](CodecMakerConfig.withTransientEmpty(false)), arrays, json)
      val parsedObj = readFromArray(json.getBytes(UTF_8))(codecOfArrays)
      parsedObj.aa shouldBe arrays.aa
      parsedObj.a shouldBe arrays.a
    }
    "serialize and deserialize top-level arrays" in {
      val json = """[[1,2,3],[4,5,6]]"""
      val arrayOfArray = _root_.scala.Array(_root_.scala.Array(1, 2, 3), _root_.scala.Array(4, 5, 6))
      val codecOfArrayOfArray = make[Array[Array[Int]]]
      verifySer(codecOfArrayOfArray, arrayOfArray, json)
      val parsedObj = readFromArray(json.getBytes(UTF_8))(codecOfArrayOfArray)
      parsedObj shouldBe arrayOfArray
      List(16, 18).foreach { n => // arrays of primitives grow and are trimmed
        verifySerDeser(make[Array[_root_.scala.Boolean]], _root_.scala.Array.fill(n)(true), List.fill(n)("true").mkString("[", ",", "]"))
        verifySerDeser(make[Array[_root_.scala.Byte]], _root_.scala.Array.fill(n)(1.toByte), List.fill(n)("1").mkString("[", ",", "]"))
        verifySerDeser(make[Array[_root_.scala.Short]], _root_.scala.Array.fill(n)(1.toShort), List.fill(n)("1").mkString("[", ",", "]"))
        verifySerDeser(make[Array[_root_.scala.Long]], _root_.scala.Array.fill(n)(1L), List.fill(n)("1").mkString("[", ",", "]"))
        verifySerDeser(make[Array[_root_.scala.Float]], _root_.scala.Array.fill(n)(1.5f), List.fill(n)("1.5").mkString("[", ",", "]"))
        verifySerDeser(make[Array[_root_.scala.Double]], _root_.scala.Array.fill(n)(1.5), List.fill(n)("1.5").mkString("[", ",", "]"))
        verifySerDeser(make[Array[_root_.scala.Char]], _root_.scala.Array.fill(n)('1'), List.fill(n)(""""1"""").mkString("[", ",", "]"))
      }
    }
    "serialize and deserialize stringified top-level arrays" in {
      val json = """[["1","2","3"],["4","5","6"]]"""
      val arrayOfArray = _root_.scala.Array(_root_.scala.Array(1, 2, 3), _root_.scala.Array(4, 5, 6))
      val codecOfStringifiedArrayOfArray = make[Array[Array[Int]]](CodecMakerConfig.withIsStringified(true))
      verifySer(codecOfStringifiedArrayOfArray, arrayOfArray, json)
      val parsedObj = readFromArray(json.getBytes(UTF_8))(codecOfStringifiedArrayOfArray)
      parsedObj shouldBe arrayOfArray
    }
    "don't serialize fields of case classes with empty arrays" in {
      val json = """{"aa":[[],[]]}"""
      val arrays = Arrays(_root_.scala.Array(_root_.scala.Array[Int](), _root_.scala.Array[Int]()), _root_.scala.Array[BigInt]())
      verifySer(codecOfArrays, arrays, json)
      val parsedObj = readFromArray(json.getBytes(UTF_8))(codecOfArrays)
      parsedObj.aa shouldBe arrays.aa
      parsedObj.a shouldBe arrays.a
    }
    "serialize fields of case classes with empty arrays when transientEmpty is off" in {
      val json = """{"aa":[[],[]],"a":[]}"""
      val arrays = Arrays(_root_.scala.Array(_root_.scala.Array[Int](), _root_.scala.Array[Int]()), _root_.scala.Array[BigInt]())
      verifySer(make[Arrays](CodecMakerConfig.withTransientEmpty(false)), arrays, json)
      val parsedObj = readFromArray(json.getBytes(UTF_8))(codecOfArrays)
      parsedObj.aa shouldBe arrays.aa
      parsedObj.a shouldBe arrays.a
    }
    "throw parse exception for missing array field when the requireCollectionFields flag is on" in {
      val codecOfArrays1 = makeWithRequiredCollectionFields[Arrays]
      verifyDeserError(codecOfArrays1, "{}", """missing required field "aa", offset: 0x00000001""")
      verifyDeserError(codecOfArrays1, """{"aa":[[],[]]}""", """missing required field "a", offset: 0x0000000d""")
      val codecOfArrays2 = makeWithRequiredCollectionFieldsAndNameAsDiscriminatorFieldName[Arrays]
      verifyDeserError(codecOfArrays2, "{}", """missing required field "aa", offset: 0x00000001""")
      verifyDeserError(codecOfArrays2, """{"aa":[[],[]]}""", """missing required field "a", offset: 0x0000000d""")
    }
    "throw parse exception in case of JSON array is not properly started/closed or with leading/trailing comma" in {
      verifyDeserError(codecOfArrays, """{"aa":[{1,2,3]],"a":[]}""", "expected '[' or null, offset: 0x00000007")
      verifyDeserError(codecOfArrays, """{"aa":[[,1,2,3]],"a":[]}""", "illegal number, offset: 0x00000008")
      verifyDeserError(codecOfArrays, """{"aa":[[1,2,3}],"a":[]}""", "expected ']' or ',', offset: 0x0000000d")
      verifyDeserError(codecOfArrays, """{"aa":[[1,2,3,]],"a":[]}""", "illegal number, offset: 0x0000000e")
    }
    "serialize and deserialize case classes with Iterators" in {
      val obj = readFromString("""{"s":[["1","2","3"]],"i":[4,5,6]}""")(codecOfIterators)
      writeToString(obj)(codecOfIterators) shouldBe """{"s":[["1","2","3"]],"i":[4,5,6]}"""
    }
    "serialize and deserialize top-level Iterators" in {
      val codecOfIteratorOfIteratorOfInt = make[Iterator[Iterator[Int]]]
      val obj = readFromString("""[[1,2,3],[4,5,6]]""")(codecOfIteratorOfIteratorOfInt)
      writeToString(obj)(codecOfIteratorOfIteratorOfInt) shouldBe """[[1,2,3],[4,5,6]]"""

      case class NoFields()

      writeToString[Iterator[Option[Int]]](Iterator(_root_.scala.Some(1), _root_.scala.None, _root_.scala.Some(3)))(make) shouldBe "[1,null,3]"
      writeToString[Iterator[NoFields]](Iterator(NoFields(), NoFields()))(make) shouldBe "[{},{}]"
    }
    "don't serialize fields of case classes with empty Iterators" in {
      val obj = readFromString("""{"s":[[]],"i":[]}""")(codecOfIterators)
      writeToString(obj)(codecOfIterators) shouldBe """{"s":[[]]}"""
    }
    "serialize fields of case classes with empty Iterators when transientEmpty is off" in {
      val obj = readFromString("""{"s":[[]],"i":[]}""")(codecOfIterators)
      writeToString(obj)(make[Iterators](CodecMakerConfig.withTransientEmpty(false))) shouldBe """{"s":[[]],"i":[]}"""
    }
    "don't serialize fields of case classes with empty Iterators that have default values" in {
      case class IteratorWithDefault(i: Iterator[Int] = Iterator.single(1))

      writeToString(IteratorWithDefault(Iterator.empty))(make[IteratorWithDefault]) shouldBe "{}"
      writeToString(IteratorWithDefault(Iterator(2, 3)))(make[IteratorWithDefault]) shouldBe """{"i":[2,3]}"""
      writeToString(IteratorWithDefault(Iterator.empty))(make[IteratorWithDefault](CodecMakerConfig.withTransientEmpty(false))) shouldBe
        """{"i":[]}"""
    }
    "serialize and deserialize case classes with Iterables" in {
      case class Iterables(
        s: _root_.scala.collection.Set[_root_.scala.collection.SortedSet[String]],
        is: _root_.scala.collection.IndexedSeq[_root_.scala.collection.Seq[Float]],
        i: _root_.scala.collection.Iterable[Int])

      val codecOfIterables = make[Iterables]
      verifySerDeser(codecOfIterables,
        Iterables(_root_.scala.collection.Set(_root_.scala.collection.SortedSet("1", "2", "3")),
          _root_.scala.collection.IndexedSeq(_root_.scala.collection.Seq(1.1f, 2.2f, 3.3f)),
          _root_.scala.collection.Iterable(4, 5, 6)),
        """{"s":[["1","2","3"]],"is":[[1.1,2.2,3.3]],"i":[4,5,6]}""")
      verifySer(codecOfIterables,
        Iterables(_root_.scala.collection.immutable.Set(_root_.scala.collection.immutable.SortedSet("1", "2", "3")),
          _root_.scala.  collection.immutable.IndexedSeq(_root_.scala.collection.immutable.Seq(1.1f, 2.2f, 3.3f)),
          _root_.scala.collection.immutable.Iterable(4, 5, 6)),
        """{"s":[["1","2","3"]],"is":[[1.1,2.2,3.3]],"i":[4,5,6]}""")
      verifySer(codecOfIterables,
        Iterables(_root_.scala.collection.mutable.Set(_root_.scala.collection.mutable.SortedSet("1", "2", "3")),
          _root_.scala.collection.mutable.IndexedSeq(_root_.scala.collection.mutable.Seq(1.1f, 2.2f, 3.3f)),
          _root_.scala.collection.mutable.Iterable(4, 5, 6)),
        """{"s":[["1","2","3"]],"is":[[1.1,2.2,3.3]],"i":[4,5,6]}""")
    }
    "serialize and deserialize case classes with mutable Iterables" in {
      verifySerDeser(make[MutableIterables],
        MutableIterables(
          _root_.scala.collection.mutable.Seq(_root_.scala.collection.mutable.SortedSet("1", "2", "3")),
          _root_.scala.collection.mutable.ArrayBuffer(_root_.scala.collection.mutable.Set[BigInt](4),
            _root_.scala.collection.mutable.Set.empty[BigInt]),
          _root_.scala.collection.mutable.ArraySeq(_root_.scala.collection.mutable.LinkedHashSet(5, 6),
            _root_.scala.collection.mutable.LinkedHashSet.empty[Int]),
          _root_.scala.collection.mutable.Buffer(_root_.scala.collection.mutable.HashSet(7.7)),
          _root_.scala.collection.mutable.ListBuffer(_root_.scala.collection.mutable.TreeSet(9L, 10L)),
          _root_.scala.collection.mutable.IndexedSeq(_root_.scala.collection.mutable.ArrayStack(11.11f, 12.12f)),
          _root_.scala.collection.mutable.UnrolledBuffer(_root_.scala.collection.mutable.Iterable(13.toShort, 14.toShort))),
        """{"ml":[["1","2","3"]],"ab":[[4],[]],"as":[[5,6],[]],"b":[[7.7]],"lb":[[9,10]],"is":[[11.11,12.12]],"ub":[[13,14]]}""")
    }
    "serialize and deserialize case classes with immutable Iterables" in {
      case class ImmutableIterables(
        l: List[_root_.scala.collection.immutable.ListSet[String]],
        nl: ::[::[Int]],
        q: _root_.scala.collection.immutable.Queue[Set[BigInt]],
        is: IndexedSeq[_root_.scala.collection.immutable.SortedSet[Int]],
        s: Stream[_root_.scala.collection.immutable.TreeSet[Double]],
        v: Vector[Iterable[Long]])

      val codecOfImmutableIterables = make[ImmutableIterables]
      verifySerDeser(codecOfImmutableIterables,
        ImmutableIterables(List(_root_.scala.collection.immutable.ListSet("1")),
          ::(::(2, ::(3, _root_.scala.Nil)), _root_.scala.Nil), _root_.scala.collection.immutable.Queue(Set[BigInt](4)),
          IndexedSeq(_root_.scala.collection.immutable.SortedSet(5, 6, 7), _root_.scala.collection.immutable.SortedSet()),
          Stream(_root_.scala.collection.immutable.TreeSet(8.9)), Vector(Iterable(10L, 11L))),
        """{"l":[["1"]],"nl":[[2,3]],"q":[[4]],"is":[[5,6,7],[]],"s":[[8.9]],"v":[[10,11]]}""")
      verifyDeserError(codecOfImmutableIterables,
        """{"l":[["1"]],"nl":[[]],"q":[[4]],"is":[[5,6,7],[]],"s":[[8.9]],"v":[[10,11]]}""",
        "expected non-empty JSON array")
      verifyDeserError(codecOfImmutableIterables,
        """{"l":[["1"]],"nl":[],"q":[[4]],"is":[[5,6,7],[]],"s":[[8.9]],"v":[[10,11]]}""",
        "expected non-empty JSON array")
      verifyDeserError(codecOfImmutableIterables,
        """{"l":[["1"]],"nl":null,"q":[[4]],"is":[[5,6,7],[]],"s":[[8.9]],"v":[[10,11]]}""",
        "expected non-empty JSON array")
      verifyDeserError(codecOfImmutableIterables,
        """{"l":[["1"]],"q":[[4]],"is":[[5,6,7],[]],"s":[[8.9]],"v":[[10,11]]}""",
        """missing required field "nl", offset: 0x00000042""")
    }
    "serialize and deserialize top-level ::" in {
      val codecOfNonEmptyListOfInts = make[::[Int]]
      verifySerDeser(codecOfNonEmptyListOfInts, ::(1, ::(2, ::(3, _root_.scala.Nil))), "[1,2,3]")
      verifyDeserError(codecOfNonEmptyListOfInts, "[]", "expected non-empty JSON array")
      verifyDeserError(codecOfNonEmptyListOfInts, "null", "expected non-empty JSON array")
    }
    "serialize and deserialize case class fields with empty iterables when transientEmpty is off" in {
      verifySerDeser(make[EmptyIterables](CodecMakerConfig.withTransientEmpty(false)),
        EmptyIterables(List(), _root_.scala.collection.mutable.ArrayBuffer()), """{"l":[],"a":[]}""")
      verifySerDeser(make[EmptyIterables](CodecMakerConfig.withTransientEmpty(false)),
        EmptyIterables(List("VVV"), _root_.scala.collection.mutable.ArrayBuffer(1)), """{"l":["VVV"],"a":[1]}""")
    }
    "throw parse exception for missing collection field when the requireCollectionFields flag is on" in {
      verifyDeserError(makeWithRequiredCollectionFields[EmptyIterables],
        "{}", """missing required field "l", offset: 0x00000001""")

      case class NestedIterables(lessi: List[Either[String, Set[Int]]])

      val codecOfNestedIterables = make[NestedIterables](CodecMakerConfig.withFieldNameMapper {
        case "b" => "value"
        case "a" => "value"
      }.withRequireCollectionFields(true).withTransientEmpty(false))
      verifyDeserError(codecOfNestedIterables, """{"lessi":[{"type":"Left"}]}""",
        """missing required field "value", offset: 0x00000018""")
      verifyDeserError(codecOfNestedIterables, """{"lessi":[{"type":"Right"}]}""",
        """missing required field "value", offset: 0x00000019""")
    }
    "serialize and deserialize case classes with collection fields that has default values when the requireCollectionFields flag is on" in {
      verifySerDeser(makeWithRequiredCollectionFields[IterablesWithDefaults], IterablesWithDefaults(), "{}")
      verifySerDeser(make[IterablesWithDefaults](CodecMakerConfig.withRequireCollectionFields(true).withTransientEmpty(false)),
        IterablesWithDefaults(), "{}")
    }
    "serialize and deserialize case classes with collection fields that has default values when the requireDefaultFields flag is on" in {
      verifySerDeser(makeWithRequiredDefaultFields[IterablesWithDefaults], IterablesWithDefaults(), "{}")
      verifySerDeser(make[IterablesWithDefaults](CodecMakerConfig.withRequireDefaultFields(true).withTransientDefault(false)),
        IterablesWithDefaults(), "{}")
    }
    "throw parse exception for missing collection with default value when both the requireCollectionFields and the requireDefaultFields flags are on" in {
      val codecOfDefaults2 = make[IterablesWithDefaults](CodecMakerConfig
        .withRequireDefaultFields(true).withTransientDefault(false).withRequireCollectionFields(true).withTransientEmpty(false))
      verifyDeserError(codecOfDefaults2, "{}", """missing required field "l", offset: 0x00000001""")
      verifyDeserError(codecOfDefaults2, """{"l":[1,2,3]}""", """missing required field "s", offset: 0x0000000c""")
    }
    "serialize and deserialize case classes with empty Iterables when the requireCollectionFields flag is on and transientEmpty is off" in {
      verifySerDeser(makeWithRequiredCollectionFields[EmptyIterables],
        EmptyIterables(List(), _root_.scala.collection.mutable.ArrayBuffer()), """{"l":[],"a":[]}""")
    }
    "deserialize null values as empty Iterables for fields with collection types" in {
      verifyDeser(make[EmptyIterables],
        EmptyIterables(List(), _root_.scala.collection.mutable.ArrayBuffer()), """{"l":null,"a":null}""")
      verifyDeser(makeWithRequiredCollectionFields[EmptyIterables],
        EmptyIterables(List(), _root_.scala.collection.mutable.ArrayBuffer()), """{"l":null,"a":null}""")
    }
    "serialize and deserialize top-level Iterables" in {
      verifySerDeser(make[_root_.scala.collection.mutable.Set[List[BigDecimal]]],
        _root_.scala.collection.mutable.Set(List[BigDecimal](1.1, 2.2)), """[[1.1,2.2]]""")
      verifySerDeser(make[_root_.scala.collection.immutable.Set[Int]](CodecMakerConfig.withSetMaxInsertNumber(Int.MaxValue)),
        _root_.scala.collection.immutable.Set(1, 2), "[1,2]")
    }
    "serialize and deserialize stringified top-level Iterables" in {
      verifySerDeser(make[_root_.scala.collection.mutable.Set[List[BigDecimal]]](CodecMakerConfig.withIsStringified(true)),
        _root_.scala.collection.mutable.Set(List[BigDecimal](1.1, 2.2)), """[["1.1","2.2"]]""")
    }
    "throw parse exception when too many inserts into set was completed" in {
      verifyDeserError(make[_root_.scala.collection.immutable.Set[Int]](CodecMakerConfig.withSetMaxInsertNumber(10)),
        """[1,2,3,4,5,6,7,8,9,10,11]""", "too many set inserts, offset: 0x00000017")
      verifyDeserError(make[_root_.scala.collection.mutable.Set[Int]](CodecMakerConfig.withSetMaxInsertNumber(10)),
        """[1,2,3,4,5,6,7,8,9,10,11]""", "too many set inserts, offset: 0x00000017")
    }
    "serialize and deserialize case classes with generic maps" in {
      case class GenericMaps(m: _root_.scala.collection.Map[Int, _root_.scala.Boolean])

      val codecOfGenericMaps = make[GenericMaps]
      verifySerDeser(codecOfGenericMaps, GenericMaps(_root_.scala.collection.Map(1 -> true)),
        """{"m":{"1":true}}""")
      verifySer(codecOfGenericMaps, GenericMaps(_root_.scala.collection.mutable.Map(1 -> true)),
        """{"m":{"1":true}}""")
      verifySer(codecOfGenericMaps, GenericMaps(_root_.scala.collection.immutable.Map(1 -> true)),
        """{"m":{"1":true}}""")
    }
    "serialize and deserialize case classes with mutable maps" in {
      verifySerDeser(codecOfMutableMaps,
        MutableMaps(_root_.scala.collection.mutable.HashMap(true -> _root_.scala.collection.mutable.AnyRefMap(BigDecimal(1.1) -> 1)),
          _root_.scala.collection.mutable.Map(1.1f -> _root_.scala.collection.mutable.ListMap(BigInt(2) -> "2")),
          _root_.scala.collection.mutable.OpenHashMap(1.1 -> _root_.scala.collection.mutable.LinkedHashMap(3.toShort -> 3.3),
            2.2 -> _root_.scala.collection.mutable.LinkedHashMap())),
        """{"hm":{"true":{"1.1":1}},"m":{"1.1":{"2":"2"}},"ohm":{"1.1":{"3":3.3},"2.2":{}}}""")
    }
    "serialize and deserialize case classes with immutable maps" in {
      verifySerDeser(codecOfImmutableMaps,
        ImmutableMaps(Map(1 -> 1.1),
          _root_.scala.collection.immutable.HashMap("2" -> _root_.scala.collection.immutable.ListMap('V' -> 2),
          "3" -> _root_.scala.collection.immutable.ListMap('X' -> 3)),
          _root_.scala.collection.immutable.SortedMap(4L -> _root_.scala.collection.immutable.TreeMap(4.toByte -> 4.4f),
            5L -> _root_.scala.collection.immutable.TreeMap.empty[_root_.scala.Byte, Float])),
        """{"m":{"1":1.1},"hm":{"2":{"V":2},"3":{"X":3}},"sm":{"4":{"4":4.4},"5":{}}}""")
    }
    "serialize case class fields with empty maps if transientEmpty is off" in {
      verifySerDeser(make[EmptyMaps](CodecMakerConfig.withTransientEmpty(false)),
        EmptyMaps(Map(), _root_.scala.collection.mutable.Map()), """{"im":{},"mm":{}}""")
      verifySerDeser(make[EmptyMaps](CodecMakerConfig.withTransientEmpty(false)),
        EmptyMaps(Map("VVV" -> 1), _root_.scala.collection.mutable.Map(2L -> 3)),
        """{"im":{"VVV":1},"mm":{"2":3}}""")
    }
    "throw parse exception for missing map field when the requireCollectionFields flag is on" in {
      verifyDeserError(makeWithRequiredCollectionFields[EmptyMaps],
        "{}", """missing required field "im", offset: 0x00000001""")
    }
    "serialize and deserialize case classes with empty maps when the requireCollectionFields flag is on and transientEmpty is off" in {
      verifySerDeser(makeWithRequiredCollectionFields[EmptyMaps],
        EmptyMaps(Map(), _root_.scala.collection.mutable.Map()), """{"im":{},"mm":{}}""")
    }
    "deserialize null values as empty maps for fields with map types" in {
      verifyDeser(make[EmptyMaps],
        EmptyMaps(Map(), _root_.scala.collection.mutable.Map()), """{"im":null,"mm":null}""")
      verifyDeser(makeWithRequiredCollectionFields[EmptyMaps],
        EmptyMaps(Map(), _root_.scala.collection.mutable.Map()), """{"im":null,"mm":null}""")
    }
    "serialize and deserialize top-level maps" in {
      verifySerDeser(make[_root_.scala.collection.mutable.LinkedHashMap[Int, Map[Char, _root_.scala.Boolean]]],
        _root_.scala.collection.mutable.LinkedHashMap(1 -> Map('V' -> true), 2 -> Map.empty[Char, _root_.scala.Boolean]),
        """{"1":{"V":true},"2":{}}""")
      verifySerDeser(make[_root_.scala.collection.immutable.Map[Int, Int]](CodecMakerConfig.withMapMaxInsertNumber(Int.MaxValue)),
        _root_.scala.collection.immutable.Map(1 -> 2, 3 -> 4), """{"1":2,"3":4}""")
    }
    "serialize and deserialize stringified top-level maps" in {
      verifySerDeser(make[_root_.scala.collection.mutable.LinkedHashMap[Int, Map[Char, _root_.scala.Boolean]]](CodecMakerConfig.withIsStringified(true)),
        _root_.scala.collection.mutable.LinkedHashMap(1 -> Map('V' -> true), 2 -> Map.empty[Char, _root_.scala.Boolean]),
        """{"1":{"V":"true"},"2":{}}""")
    }
    "serialize and deserialize top-level maps as arrays" in {
      verifySerDeser(make[_root_.scala.collection.Map[Int, _root_.scala.Boolean]](CodecMakerConfig.withMapAsArray(true)),
        _root_.scala.collection.Map(1 -> true), """[[1,true]]""")
      verifySerDeser(make[_root_.scala.collection.mutable.LinkedHashMap[Int, _root_.scala.Boolean]](CodecMakerConfig.withMapAsArray(true)),
        _root_.scala.collection.mutable.LinkedHashMap(1 -> true), """[[1,true]]""")
      verifySerDeser(make[_root_.scala.collection.mutable.LongMap[_root_.scala.Boolean]](CodecMakerConfig.withMapAsArray(true)),
        _root_.scala.collection.mutable.LongMap(1L -> true), """[[1,true]]""")
      verifySerDeser(make[_root_.scala.collection.immutable.LongMap[_root_.scala.Boolean]](CodecMakerConfig.withMapAsArray(true)),
        _root_.scala.collection.immutable.LongMap(1L -> true), """[[1,true]]""")
      verifySerDeser(make[_root_.scala.collection.immutable.IntMap[_root_.scala.Boolean]](CodecMakerConfig.withMapAsArray(true)),
        _root_.scala.collection.immutable.IntMap(1 -> true), """[[1,true]]""")
    }
    "serialize and deserialize stringified top-level maps as arrays" in {
      verifySerDeser(make[_root_.scala.collection.Map[Int, _root_.scala.Boolean]](CodecMakerConfig.withMapAsArray(true).withIsStringified(true)),
        _root_.scala.collection.Map(1 -> true), """[["1","true"]]""")
      verifySerDeser(make[_root_.scala.collection.mutable.LinkedHashMap[Int, _root_.scala.Boolean]](CodecMakerConfig.withMapAsArray(true).withIsStringified(true)),
        _root_.scala.collection.mutable.LinkedHashMap(1 -> true), """[["1","true"]]""")
      verifySerDeser(make[_root_.scala.collection.mutable.LongMap[_root_.scala.Boolean]](CodecMakerConfig.withMapAsArray(true).withIsStringified(true)),
        _root_.scala.collection.mutable.LongMap(1L -> true), """[["1","true"]]""")
      verifySerDeser(make[_root_.scala.collection.immutable.LongMap[_root_.scala.Boolean]](CodecMakerConfig.withMapAsArray(true).withIsStringified(true)),
        _root_.scala.collection.immutable.LongMap(1L -> true), """[["1","true"]]""")
      verifySerDeser(make[_root_.scala.collection.immutable.IntMap[_root_.scala.Boolean]](CodecMakerConfig.withMapAsArray(true).withIsStringified(true)),
        _root_.scala.collection.immutable.IntMap(1 -> true), """[["1","true"]]""")
    }
    "throw parse exception when too many inserts into map was completed" in {
      verifyDeserError(make[_root_.scala.collection.immutable.Map[Int, Int]](CodecMakerConfig.withMapMaxInsertNumber(10)),
        """{"1":1,"2":2,"3":3,"4":4,"5":5,"6":6,"7":7,"8":8,"9":9,"10":10,"11":11}""",
        "too many map inserts, offset: 0x00000045")
      verifyDeserError(make[_root_.scala.collection.immutable.Map[Int, Int]](CodecMakerConfig.withMapMaxInsertNumber(10).withSetMaxInsertNumber(Int.MaxValue)),
        """{"1":1,"2":2,"3":3,"4":4,"5":5,"6":6,"7":7,"8":8,"9":9,"10":10,"11":11}""",
        "too many map inserts, offset: 0x00000045")
      verifyDeserError(make[_root_.scala.collection.immutable.Map[Int, Int]](CodecMakerConfig.withMapAsArray(true).withMapMaxInsertNumber(10).withSetMaxInsertNumber(Int.MaxValue)),
        """[[1,1],[2,2],[3,3],[4,4],[5,5],[6,6],[7,7],[8,8],[9,9],[10,10],[11,11]]""",
        "too many map inserts, offset: 0x00000044")
      verifyDeserError(make[_root_.scala.collection.immutable.LongMap[Int]](CodecMakerConfig.withMapMaxInsertNumber(10)),
        """{"1":1,"2":2,"3":3,"4":4,"5":5,"6":6,"7":7,"8":8,"9":9,"10":10,"11":11}""",
        "too many map inserts, offset: 0x00000045")
      verifyDeserError(make[_root_.scala.collection.immutable.LongMap[Int]](CodecMakerConfig.withMapAsArray(true).withMapMaxInsertNumber(10)),
        """[[1,1],[2,2],[3,3],[4,4],[5,5],[6,6],[7,7],[8,8],[9,9],[10,10],[11,11]]""",
        "too many map inserts, offset: 0x00000044")
      verifyDeserError(make[_root_.scala.collection.immutable.IntMap[Int]](CodecMakerConfig.withMapMaxInsertNumber(10)),
        """{"1":1,"2":2,"3":3,"4":4,"5":5,"6":6,"7":7,"8":8,"9":9,"10":10,"11":11}""",
        "too many map inserts, offset: 0x00000045")
      verifyDeserError(make[_root_.scala.collection.immutable.IntMap[Int]](CodecMakerConfig.withMapAsArray(true).withMapMaxInsertNumber(10)),
        """[[1,1],[2,2],[3,3],[4,4],[5,5],[6,6],[7,7],[8,8],[9,9],[10,10],[11,11]]""",
        "too many map inserts, offset: 0x00000044")
    }
    "deserialize long maps with unordered, negative and duplicated keys" in {
      val codec = make[_root_.scala.collection.immutable.LongMap[Int]](CodecMakerConfig.withMapMaxInsertNumber(Int.MaxValue))
      val codecOfMapAsArray = make[_root_.scala.collection.immutable.LongMap[Int]](CodecMakerConfig.withMapAsArray(true).withMapMaxInsertNumber(Int.MaxValue))
      val rnd = new _root_.scala.util.Random(42)
      Seq(1, 2, 3, 15, 16, 17, 18, 33, 79, 80, 81, 100, 1000, 3000).foreach { n =>
        (0 to 4).foreach { _ =>
          val kvs = (0 until n).map { i =>
            val k = (rnd.nextInt(5): @switch) match {
              case 0 => rnd.nextLong()
              case 1 => (rnd.nextInt(n * 2) - n).toLong
              case 2 => if (rnd.nextBoolean()) Long.MinValue else Long.MaxValue
              case 3 => rnd.nextInt().toLong << 32
              case _ => i.toLong
            }
            (k, rnd.nextInt())
          }
          val expected = kvs.foldLeft(_root_.scala.collection.immutable.LongMap.empty[Int])((m, kv) => m.updated(kv._1, kv._2))
          val actual = readFromString(kvs.map(kv => s""""${kv._1}":${kv._2}""").mkString("{", ",", "}"))(codec)
          actual shouldBe expected
          actual.toList shouldBe expected.toList
          val actualFromArray = readFromString(kvs.map(kv => s"[${kv._1},${kv._2}]").mkString("[", ",", "]"))(codecOfMapAsArray)
          actualFromArray shouldBe expected
          actualFromArray.toList shouldBe expected.toList
          val sorted = readFromString(writeToString(expected)(codec))(codec)
          sorted shouldBe expected
          sorted.toList shouldBe expected.toList
        }
      }
    }
    "deserialize int maps with unordered, negative and duplicated keys" in {
      val codec = make[_root_.scala.collection.immutable.IntMap[Int]](CodecMakerConfig.withMapMaxInsertNumber(Int.MaxValue))
      val codecOfMapAsArray = make[_root_.scala.collection.immutable.IntMap[Int]](CodecMakerConfig.withMapAsArray(true).withMapMaxInsertNumber(Int.MaxValue))
      val rnd = new _root_.scala.util.Random(42)
      Seq(1, 2, 3, 15, 16, 17, 18, 33, 100, 1000, 3000).foreach { n =>
        Seq(rnd.nextInt(): Int, rnd.nextInt(n * 2) - n: Int, Int.MinValue, Int.MaxValue).foreach { _ =>
          val kvs = (0 until n).map { i =>
            val k = (rnd.nextInt(4): @switch) match {
              case 0 => rnd.nextInt()
              case 1 => rnd.nextInt(n * 2) - n
              case 2 => if (rnd.nextBoolean()) Int.MinValue else Int.MaxValue
              case _ => i
            }
            (k, rnd.nextInt())
          }
          val expected = kvs.foldLeft(_root_.scala.collection.immutable.IntMap.empty[Int])((m, kv) => m.updated(kv._1, kv._2))
          val actual = readFromString(kvs.map(kv => s""""${kv._1}":${kv._2}""").mkString("{", ",", "}"))(codec)
          actual shouldBe expected
          actual.toList shouldBe expected.toList
          val actualFromArray = readFromString(kvs.map(kv => s"[${kv._1},${kv._2}]").mkString("[", ",", "]"))(codecOfMapAsArray)
          actualFromArray shouldBe expected
          actualFromArray.toList shouldBe expected.toList
          val sorted = readFromString(writeToString(expected)(codec))(codec)
          sorted shouldBe expected
          sorted.toList shouldBe expected.toList
        }
      }
    }
    "throw parse exception in case of JSON object is not properly started/closed or with leading/trailing comma" in {
      verifyDeserError(codecOfImmutableMaps, """{"m":["1":1.1},"hm":{},"sm":{}}""",
        "expected '{' or null, offset: 0x00000005")
      verifyDeserError(codecOfImmutableMaps, """{"m":{,"1":1.1},"hm":{},"sm":{}}""",
        """expected '"', offset: 0x00000006""")
      verifyDeserError(codecOfImmutableMaps, """{"m":{"1":1.1],"hm":{},"sm":{}""",
        "expected '}' or ',', offset: 0x0000000d")
      verifyDeserError(codecOfImmutableMaps, """{"m":{"1":1.1,},"hm":{},"sm":{}""",
        """expected '"', offset: 0x0000000e""")
    }
    "throw parse exception in case of JSON array of JSON arrays is not properly started/closed or with leading/trailing comma" in {
      val codecOfMapAsArray = make[_root_.scala.collection.Map[Int, _root_.scala.Boolean]](CodecMakerConfig.withMapAsArray(true))
      verifyDeserError(codecOfMapAsArray, """{[1,true]]""", """expected '[' or null, offset: 0x00000000""")
      verifyDeserError(codecOfMapAsArray, """[,[1,true]]""", """expected '[', offset: 0x00000001""")
      verifyDeserError(codecOfMapAsArray, """[[1,true,]]""", """expected ']', offset: 0x00000008""")
      verifyDeserError(codecOfMapAsArray, """[[1,true]}""", """expected ']' or ',', offset: 0x00000009""")
      verifyDeserError(codecOfMapAsArray, """[[1,true],]""", """expected '[', offset: 0x0000000a""")
      val codecOfMapAsArray2 = make[_root_.scala.collection.Map[Int, _root_.scala.Boolean]](CodecMakerConfig.withMapAsArray(true).withMapMaxInsertNumber(Int.MaxValue))
      verifyDeserError(codecOfMapAsArray2, """{[1,true]]""", """expected '[' or null, offset: 0x00000000""")
      verifyDeserError(codecOfMapAsArray2, """[,[1,true]]""", """expected '[', offset: 0x00000001""")
      verifyDeserError(codecOfMapAsArray2, """[[1,true,]]""", """expected ']', offset: 0x00000008""")
      verifyDeserError(codecOfMapAsArray2, """[[1,true]}""", """expected ']' or ',', offset: 0x00000009""")
      verifyDeserError(codecOfMapAsArray2, """[[1,true],]""", """expected '[', offset: 0x0000000a""")
    }
    "throw parse exception in case of illegal keys found during deserialization of maps" in {
      verifyDeserError(codecOfMutableMaps, """{"m":{"1.1":{"null":"2"}}""", "illegal number, offset: 0x0000000e")
    }
    "serialize and deserialize case classes with mutable long maps" in {
      case class MutableLongMaps(
        lm1: _root_.scala.collection.mutable.LongMap[Double],
        lm2: _root_.scala.collection.mutable.LongMap[String])

      verifySerDeser(make[MutableLongMaps],
        MutableLongMaps(_root_.scala.collection.mutable.LongMap(1L -> 1.1),
          _root_.scala.collection.mutable.LongMap(3L -> "33")), """{"lm1":{"1":1.1},"lm2":{"3":"33"}}""")
      verifySerDeser(make[List[MutableLongMaps]](CodecMakerConfig.withMapAsArray(true).withIsStringified(true)),
        List(MutableLongMaps(_root_.scala.collection.mutable.LongMap(1L -> 1.1),
          _root_.scala.collection.mutable.LongMap(3L -> "33"))), """[{"lm1":[[1,1.1]],"lm2":[[3,"33"]]}]""")

      case class StringifiedMutableLongMaps(@stringified lm: _root_.scala.collection.mutable.LongMap[Double])

      verifySerDeser(make[StringifiedMutableLongMaps](CodecMakerConfig.withMapAsArray(true)),
        StringifiedMutableLongMaps(_root_.scala.collection.mutable.LongMap(1L -> 1.1)), """{"lm":[["1","1.1"]]}""")
    }
    "serialize and deserialize case classes with immutable int and long maps" in {
      case class ImmutableIntLongMaps(
        im: _root_.scala.collection.immutable.IntMap[Double],
        lm: _root_.scala.collection.immutable.LongMap[String])

      verifySerDeser(make[ImmutableIntLongMaps],
        ImmutableIntLongMaps(_root_.scala.collection.immutable.IntMap(1 -> 1.1, 2 -> 2.2),
          _root_.scala.collection.immutable.LongMap(3L -> "33")), """{"im":{"1":1.1,"2":2.2},"lm":{"3":"33"}}""")
      verifySerDeser(make[List[ImmutableIntLongMaps]](CodecMakerConfig.withMapAsArray(true).withIsStringified(true)),
        List(ImmutableIntLongMaps(_root_.scala.collection.immutable.IntMap(1 -> 1.1, 2 -> 2.2),
          _root_.scala.collection.immutable.LongMap(3L -> "33"))), """[{"im":[[1,1.1],[2,2.2]],"lm":[[3,"33"]]}]""")

      case class StringifiedImmutableIntLongMaps(
        @stringified im: _root_.scala.collection.immutable.IntMap[Double],
        @stringified lm: _root_.scala.collection.immutable.LongMap[Double])

      verifySerDeser(make[StringifiedImmutableIntLongMaps](CodecMakerConfig.withMapAsArray(true)),
        StringifiedImmutableIntLongMaps(_root_.scala.collection.immutable.IntMap(1 -> 1.1, 2 -> 2.2),
          _root_.scala.collection.immutable.LongMap(3L -> 3.3)), """{"im":[["1","1.1"],["2","2.2"]],"lm":[["3","3.3"]]}""")
    }
    "serialize and deserialize case classes with mutable & immutable bitsets" in {
      case class BitSets(
        bs: _root_.scala.collection.BitSet,
        ibs: _root_.scala.collection.immutable.BitSet,
        mbs: _root_.scala.collection.mutable.BitSet)

      verifySerDeser(make[BitSets],
        BitSets(_root_.scala.collection.BitSet(0), _root_.scala.collection.immutable.BitSet(1, 2, 3),
          _root_.scala.collection.mutable.BitSet(4, 5, 6)), """{"bs":[0],"ibs":[1,2,3],"mbs":[4,5,6]}""")
    }
    "serialize and deserialize top-level int/long maps & bitsets" in {
      val codecOfIntLongMapsAndBitSets =
        make[_root_.scala.collection.mutable.LongMap[_root_.scala.collection.immutable.IntMap[_root_.scala.collection.mutable.BitSet]]]
      verifySerDeser(codecOfIntLongMapsAndBitSets,
        _root_.scala.collection.mutable.LongMap(1L -> _root_.scala.collection.immutable.IntMap(2 -> _root_.scala.collection.mutable.BitSet(4, 5, 6),
          3 -> _root_.scala.collection.mutable.BitSet.empty)), """{"1":{"2":[4,5,6],"3":[]}}""")
    }
    "serialize and deserialize stringified top-level int/long maps & bitsets" in {
      val codecOfIntLongMapsAndBitSets =
        make[_root_.scala.collection.mutable.LongMap[_root_.scala.collection.immutable.IntMap[_root_.scala.collection.mutable.BitSet]]](CodecMakerConfig.withIsStringified(true))
      verifySerDeser(codecOfIntLongMapsAndBitSets,
        _root_.scala.collection.mutable.LongMap(1L -> _root_.scala.collection.immutable.IntMap(2 -> _root_.scala.collection.mutable.BitSet(4, 5, 6),
          3 -> _root_.scala.collection.mutable.BitSet.empty)), """{"1":{"2":["4","5","6"],"3":[]}}""")
    }
    "throw parse exception when too big numbers are parsed for mutable & immutable bitsets" in {
      verifyDeserError(make[_root_.scala.collection.immutable.BitSet](CodecMakerConfig.withBitSetValueLimit(1000)),
        """[1,2,1000]""", "illegal value for bit set, offset: 0x00000008")
      verifyDeserError(make[_root_.scala.collection.mutable.BitSet],
        """[1,2,10000]""", "illegal value for bit set, offset: 0x00000009")
    }
    "throw parse exception when negative numbers are parsed for mutable & immutable bitsets" in {
      verifyDeserError(make[_root_.scala.collection.immutable.BitSet],
        """[1,2,-1]""", "illegal value for bit set, offset: 0x00000006")
      verifyDeserError(make[_root_.scala.collection.mutable.BitSet],
        """[1,2,-1]""", "illegal value for bit set, offset: 0x00000006")
    }
    "don't generate codecs for maps with not supported types of keys" in {
      assert(intercept[TestFailedException](assertCompiles {
        "JsonCodecMaker.make[Map[_root_.java.util.Date, String]]"
      }).getMessage.contains {
        if (ScalaVersionCheck.isScala2) {
          "No implicit 'com.github.plokhotnyuk.jsoniter_scala.core.JsonKeyCodec[_]' defined for 'java.util.Date'."
        } else {
          "No implicit 'com.github.plokhotnyuk.jsoniter_scala.core.JsonKeyCodec[_ >: scala.Nothing <: scala.Any]' defined for '_root_.java.util.Date'."
        }
      })
    }
    "serialize and deserialize with keys defined as is by fields" in {
      verifySerDeser(make[CamelPascalSnakeKebabCases], CamelPascalSnakeKebabCases(1, 2, 3, 4, 5, 6, 7, 8),
        """{"camelCase":1,"PascalCase":2,"snake_case":3,"kebab-case":4,"camel1":5,"Pascal1":6,"snake_1":7,"kebab-1":8}""")
    }
    "serialize and deserialize with keys renamed" in {
      verifySerDeser(make[CamelPascalSnakeKebabCases](CodecMakerConfig.withFieldNameMapper {
        case "camelCase" => "CMLCS"
        case "kebab-1" => "KBB1"
      }), CamelPascalSnakeKebabCases(1, 2, 3, 4, 5, 6, 7, 8),
        """{"CMLCS":1,"PascalCase":2,"snake_case":3,"kebab-case":4,"camel1":5,"Pascal1":6,"snake_1":7,"KBB1":8}""")
    }
    "serialize and deserialize with keys renamed using alternatives in patterns" in {
      verifySerDeser(make[CamelPascalSnakeKebabCases](CodecMakerConfig.withFieldNameMapper {
        case s @ ("camelCase" | "kebab-1") => s.toUpperCase
        case s @ ("camel1" | "snake_1") => s + "_"
      }), CamelPascalSnakeKebabCases(1, 2, 3, 4, 5, 6, 7, 8),
        """{"CAMELCASE":1,"PascalCase":2,"snake_case":3,"kebab-case":4,"camel1_":5,"Pascal1":6,"snake_1_":7,"KEBAB-1":8}""")
    }
    "serialize and deserialize with keys renamed using guards and calls of methods that return non-string values" in {
      verifySerDeser(make[CamelPascalSnakeKebabCases](CodecMakerConfig.withFieldNameMapper {
        case s if s.startsWith("snake") => s + s.length
      }), CamelPascalSnakeKebabCases(1, 2, 3, 4, 5, 6, 7, 8),
        """{"camelCase":1,"PascalCase":2,"snake_case10":3,"kebab-case":4,"camel1":5,"Pascal1":6,"snake_17":7,"kebab-1":8}""")
      verifySerDeser(make[CamelPascalSnakeKebabCases](CodecMakerConfig.withFieldNameMapper {
        case s if s == "camelCase" || s != "PascalCase" && s.length > 8 && !s.contains("-") => s.substring(0, s.length - 4)
        case s if s.indexOf("-") >= 0 => s.replace('-', '.')
      }), CamelPascalSnakeKebabCases(1, 2, 3, 4, 5, 6, 7, 8),
        """{"camel":1,"PascalCase":2,"snake_":3,"kebab.case":4,"camel1":5,"Pascal1":6,"snake_1":7,"kebab.1":8}""")
      verifySerDeser(make[CamelPascalSnakeKebabCases](CodecMakerConfig.withFieldNameMapper {
        case s if s.length < 7 => (s.charAt(0).toInt + 1).toChar.toString + s.length * 3 / 2 % 7
        case s if s.length <= 7 && -s.length < -6 => s.substring(0, 1) + s.length.toLong * 2L
      }), CamelPascalSnakeKebabCases(1, 2, 3, 4, 5, 6, 7, 8),
        """{"camelCase":1,"PascalCase":2,"snake_case":3,"kebab-case":4,"d2":5,"P14":6,"s14":7,"k14":8}""")
      verifySerDeser(make[CamelPascalSnakeKebabCases](CodecMakerConfig.withFieldNameMapper {
        case s: String if s.length > 9 => _root_.java.lang.Character.toUpperCase(s.charAt(0)).toString + s.length
        case s if s.length == 7 => _root_.java.lang.String.join("_", s.substring(0, 1), "x")
      }), CamelPascalSnakeKebabCases(1, 2, 3, 4, 5, 6, 7, 8),
        """{"camelCase":1,"P10":2,"S10":3,"K10":4,"camel1":5,"P_x":6,"s_x":7,"k_x":8}""")
    }
    "serialize and deserialize with keys renamed using methods of Scala strings, interpolators, lambdas, and maps" in {
      val obj = CamelPascalSnakeKebabCases(1, 2, 3, 4, 5, 6, 7, 8)
      verifySerDeser(make[CamelPascalSnakeKebabCases](CodecMakerConfig.withFieldNameMapper {
        case s => s.stripPrefix("camel").stripSuffix("Case").capitalize
      }), obj, """{"":1,"Pascal":2,"Snake_case":3,"Kebab-case":4,"1":5,"Pascal1":6,"Snake_1":7,"Kebab-1":8}""")
      verifySerDeser(make[CamelPascalSnakeKebabCases](CodecMakerConfig.withFieldNameMapper {
        case s =>
          val i = s.length
          s"x${s.take(1)}_${i + 1}${s.drop(i - 1)}"
      }), obj, """{"xc_10e":1,"xP_11e":2,"xs_11e":3,"xk_11e":4,"xc_71":5,"xP_81":6,"xs_81":7,"xk_81":8}""")
      verifySerDeser(make[CamelPascalSnakeKebabCases](CodecMakerConfig.withFieldNameMapper {
        case s => s.map(c => if (c.isUpper || c == '-') '_' else c).split('_').mkString(".")
      }), obj, """{"camel.ase":1,".ascal.ase":2,"snake.case":3,"kebab.case":4,"camel1":5,".ascal1":6,"snake.1":7,"kebab.1":8}""")
      verifySerDeser(make[CamelPascalSnakeKebabCases](CodecMakerConfig.withFieldNameMapper {
        case s => s.foldLeft(raw"_")((acc, c) => s"$c$acc")
      }), obj, """{"esaClemac_":1,"esaClacsaP_":2,"esac_ekans_":3,"esac-babek_":4,"1lemac_":5,"1lacsaP_":6,"1_ekans_":7,"1-babek_":8}""")
      verifySerDeser(make[CamelPascalSnakeKebabCases](CodecMakerConfig.withFieldNameMapper(
        Map("camelCase" -> "a", ("PascalCase", "b")))),
        obj, """{"a":1,"b":2,"snake_case":3,"kebab-case":4,"camel1":5,"Pascal1":6,"snake_1":7,"kebab-1":8}""")
      verifySerDeser(make[CamelPascalSnakeKebabCases](CodecMakerConfig.withFieldNameMapper(
        JsonCodecMaker.enforceCamelCase.andThen(s => s + "_"))),
        obj, """{"camelCase_":1,"pascalCase_":2,"snakeCase_":3,"kebabCase_":4,"camel1_":5,"pascal1_":6,"snake1_":7,"kebab1_":8}""")
      verifySerDeser(make[CamelPascalSnakeKebabCases](CodecMakerConfig.withFieldNameMapper(
        ({ case "camelCase" => "a" }: PartialFunction[String, String]).orElse(EnforcePascalCase))),
        obj, """{"a":1,"PascalCase":2,"SnakeCase":3,"KebabCase":4,"Camel1":5,"Pascal1":6,"Snake1":7,"Kebab1":8}""")
    }
    "serialize and deserialize with keys renamed using methods of objects that are already compiled" in {
      import _root_.scala.reflect.NameTransformer
      import _root_.scala.reflect.NameTransformer.encode

      val obj = CamelPascalSnakeKebabCases(1, 2, 3, 4, 5, 6, 7, 8)
      val json =
        """{"camelCase":1,"PascalCase":2,"snake_case":3,"kebab$minuscase":4,"camel1":5,"Pascal1":6,"snake_1":7,"kebab$minus1":8}"""
      verifySerDeser(make[CamelPascalSnakeKebabCases](CodecMakerConfig.withFieldNameMapper {
        case s => NameTransformer.encode(s)
      }), obj, json)
      verifySerDeser(make[CamelPascalSnakeKebabCases](CodecMakerConfig.withFieldNameMapper {
        case s => encode(s)
      }), obj, json)
    }
    "serialize and deserialize with keys enforced to camelCase and throw parse exception when they are missing" in {
      val codecOfEnforcedCamelCase =
        make[CamelPascalSnakeKebabCases](CodecMakerConfig.withFieldNameMapper(JsonCodecMaker.enforceCamelCase))
      verifySerDeser(codecOfEnforcedCamelCase, CamelPascalSnakeKebabCases(1, 2, 3, 4, 5, 6, 7, 8),
        """{"camelCase":1,"pascalCase":2,"snakeCase":3,"kebabCase":4,"camel1":5,"pascal1":6,"snake1":7,"kebab1":8}""")
      verifyDeserError(codecOfEnforcedCamelCase,
        """{"camel_case":1,"pascal_case":2,"snake_case":3,"kebab_case":4,"camel_1":5,"pascal_1":6,"snake_1":7,"kebab_1":8}""",
        """missing required field "camelCase", offset: 0x0000006e""")
      verifyDeserError(codecOfEnforcedCamelCase,
        """{"camel-case":1,"pascal-case":2,"snake-case":3,"kebab-case":4,"camel-1":5,"pascal-1":6,"snake-1":7,"kebab-1":8}""",
        """missing required field "camelCase", offset: 0x0000006e""")
      verifyDeserError(codecOfEnforcedCamelCase,
        """{"CamelCase":1,"PascalCase":2,"SnakeCase":3,"KebabCase":4,"Camel1":5,"Pascal1":6,"Snake1":7,"Kebab1":8}""",
        """missing required field "camelCase", offset: 0x00000066""")
    }
    "serialize and deserialize with keys enforced to snake_case and throw parse exception when they are missing" in {
      val codec_of_enforced_snake_case =
        make[CamelPascalSnakeKebabCases](CodecMakerConfig.withFieldNameMapper(JsonCodecMaker.enforce_snake_case))
      verifySerDeser(codec_of_enforced_snake_case, CamelPascalSnakeKebabCases(1, 2, 3, 4, 5, 6, 7, 8),
        """{"camel_case":1,"pascal_case":2,"snake_case":3,"kebab_case":4,"camel_1":5,"pascal_1":6,"snake_1":7,"kebab_1":8}""")
      verifyDeserError(codec_of_enforced_snake_case,
        """{"camelCase":1,"pascalCase":2,"snakeCase":3,"kebabCase":4,"camel1":5,"pascal1":6,"snake1":7,"kebab1":8}""",
        """missing required field "camel_case", offset: 0x00000066""")
      verifyDeserError(codec_of_enforced_snake_case,
        """{"camel-case":1,"pascal-case":2,"snake-case":3,"kebab-case":4,"camel-1":5,"pascal-1":6,"snake-1":7,"kebab-1":8}""",
        """missing required field "camel_case", offset: 0x0000006e""")
      verifyDeserError(codec_of_enforced_snake_case,
        """{"CamelCase":1,"PascalCase":2,"SnakeCase":3,"KebabCase":4,"Camel1":5,"Pascal1":6,"Snake1":7,"Kebab1":8}""",
        """missing required field "camel_case", offset: 0x00000066""")
    }
    "serialize and deserialize with keys enforced to snake_case2 and throw parse exception when they are missing" in {
      val codec_of_enforced_snake_case2 =
        make[CamelPascalSnakeKebabCases](CodecMakerConfig.withFieldNameMapper(JsonCodecMaker.enforce_snake_case2))
      verifySerDeser(codec_of_enforced_snake_case2, CamelPascalSnakeKebabCases(1, 2, 3, 4, 5, 6, 7, 8),
        """{"camel_case":1,"pascal_case":2,"snake_case":3,"kebab_case":4,"camel1":5,"pascal1":6,"snake1":7,"kebab1":8}""")
      verifyDeserError(codec_of_enforced_snake_case2,
        """{"camelCase":1,"pascalCase":2,"snakeCase":3,"kebabCase":4,"camel1":5,"pascal1":6,"snake1":7,"kebab1":8}""",
        """missing required field "camel_case", offset: 0x00000066""")
      verifyDeserError(codec_of_enforced_snake_case2,
        """{"camel-case":1,"pascal-case":2,"snake-case":3,"kebab-case":4,"camel-1":5,"pascal-1":6,"snake-1":7,"kebab-1":8}""",
        """missing required field "camel_case", offset: 0x0000006e""")
      verifyDeserError(codec_of_enforced_snake_case2,
        """{"CamelCase":1,"PascalCase":2,"SnakeCase":3,"KebabCase":4,"Camel1":5,"Pascal1":6,"Snake1":7,"Kebab1":8}""",
        """missing required field "camel_case", offset: 0x00000066""")
    }
    "serialize and deserialize with keys enforced to kebab-case and throw parse exception when they are missing" in {
      val `codec-of-enforced-kebab-case` =
        make[CamelPascalSnakeKebabCases](CodecMakerConfig.withFieldNameMapper(JsonCodecMaker.`enforce-kebab-case`))
      verifySerDeser(`codec-of-enforced-kebab-case`, CamelPascalSnakeKebabCases(1, 2, 3, 4, 5, 6, 7, 8),
        """{"camel-case":1,"pascal-case":2,"snake-case":3,"kebab-case":4,"camel-1":5,"pascal-1":6,"snake-1":7,"kebab-1":8}""")
      verifyDeserError(`codec-of-enforced-kebab-case`,
        """{"camelCase":1,"pascalCase":2,"snakeCase":3,"kebabCase":4,"camel1":5,"pascal1":6,"snake1":7,"kebab1":8}""",
        """missing required field "camel-case", offset: 0x00000066""")
      verifyDeserError(`codec-of-enforced-kebab-case`,
        """{"camel_case":1,"pascal_case":2,"snake_case":3,"kebab_case":4,"camel_1":5,"pascal_1":6,"snake_1":7,"kebab_1":8}""",
        """missing required field "camel-case", offset: 0x0000006e""")
      verifyDeserError(`codec-of-enforced-kebab-case`,
        """{"CamelCase":1,"PascalCase":2,"SnakeCase":3,"KebabCase":4,"Camel1":5,"Pascal1":6,"Snake1":7,"Kebab1":8}""",
        """missing required field "camel-case", offset: 0x00000066""")
    }
    "serialize and deserialize with keys enforced to kebab-case2 and throw parse exception when they are missing" in {
      val `codec-of-enforced-kebab-case2` =
        make[CamelPascalSnakeKebabCases](CodecMakerConfig.withFieldNameMapper(JsonCodecMaker.`enforce-kebab-case2`))
      verifySerDeser(`codec-of-enforced-kebab-case2`, CamelPascalSnakeKebabCases(1, 2, 3, 4, 5, 6, 7, 8),
        """{"camel-case":1,"pascal-case":2,"snake-case":3,"kebab-case":4,"camel1":5,"pascal1":6,"snake1":7,"kebab1":8}""")
      verifyDeserError(`codec-of-enforced-kebab-case2`,
        """{"camelCase":1,"pascalCase":2,"snakeCase":3,"kebabCase":4,"camel1":5,"pascal1":6,"snake1":7,"kebab1":8}""",
        """missing required field "camel-case", offset: 0x00000066""")
      verifyDeserError(`codec-of-enforced-kebab-case2`,
        """{"camel_case":1,"pascal_case":2,"snake_case":3,"kebab_case":4,"camel_1":5,"pascal_1":6,"snake_1":7,"kebab_1":8}""",
        """missing required field "camel-case", offset: 0x0000006e""")
      verifyDeserError(`codec-of-enforced-kebab-case2`,
        """{"CamelCase":1,"PascalCase":2,"SnakeCase":3,"KebabCase":4,"Camel1":5,"Pascal1":6,"Snake1":7,"Kebab1":8}""",
        """missing required field "camel-case", offset: 0x00000066""")
    }
    "serialize and deserialize with keys enforced to PascalCase and throw parse exception when they are missing" in {
      val CodecOfEnforcedPascalCase =
        make[CamelPascalSnakeKebabCases](CodecMakerConfig.withFieldNameMapper(JsonCodecMaker.EnforcePascalCase))
      verifySerDeser(CodecOfEnforcedPascalCase, CamelPascalSnakeKebabCases(1, 2, 3, 4, 5, 6, 7, 8),
        """{"CamelCase":1,"PascalCase":2,"SnakeCase":3,"KebabCase":4,"Camel1":5,"Pascal1":6,"Snake1":7,"Kebab1":8}""")
      verifyDeserError(CodecOfEnforcedPascalCase,
        """{"camelCase":1,"pascalCase":2,"snakeCase":3,"kebabCase":4,"camel1":5,"pascal1":6,"snake1":7,"kebab1":8}""",
        """missing required field "CamelCase", offset: 0x00000066""")
      verifyDeserError(CodecOfEnforcedPascalCase,
        """{"camel_case":1,"pascal_case":2,"snake_case":3,"kebab_case":4,"camel_1":5,"pascal_1":6,"snake_1":7,"kebab_1":8}""",
        """missing required field "CamelCase", offset: 0x0000006e""")
      verifyDeserError(CodecOfEnforcedPascalCase,
        """{"camel-case":1,"pascal-case":2,"snake-case":3,"kebab-case":4,"camel-1":5,"pascal-1":6,"snake-1":7,"kebab-1":8}""",
        """missing required field "CamelCase", offset: 0x0000006e""")
    }
    "serialize and deserialize with keys overridden by annotation and throw parse exception when they are missing" in {
      verifySerDeser(codecOfNameOverridden, NameOverridden(oldName = "VVV"), """{"new_name":"VVV"}""")
      verifyDeserError(codecOfNameOverridden, """{"oldName":"VVV"}""",
        """missing required field "new_name", offset: 0x00000010""")
    }
    "don't generate codecs for case classes with field that have duplicated @named annotation" in {
      assert(intercept[TestFailedException](assertCompiles {
        """case class DuplicatedNamed(@named("x") @named("y") z: Int)
          |
          |JsonCodecMaker.make[DuplicatedNamed]""".stripMargin
      }).getMessage.contains {
        "Duplicated 'com.github.plokhotnyuk.jsoniter_scala.macros.named' defined for 'z' of 'DuplicatedNamed'."
      })
    }
    "don't generate codecs for ADT leaf case classes that have duplicated @named annotation" in {
      assert(intercept[TestFailedException](assertCompiles {
        """sealed trait Z
          |
          |@named("x") @named("y") case class DuplicatedNamed(z: Int) extends Z
          |
          |JsonCodecMaker.make[Z]""".stripMargin
      }).getMessage.contains {
        "Duplicated 'com.github.plokhotnyuk.jsoniter_scala.macros.named' defined for 'DuplicatedNamed'."
      })
    }
    "don't generate codecs for case classes with fields that have duplicated JSON names" in {
      val expectedError =
        """Duplicated JSON key(s) defined for 'DuplicatedJsonName': 'x'. Keys are derived from field names of the class
          |that are mapped by the 'com.github.plokhotnyuk.jsoniter_scala.macros.CodecMakerConfig.fieldNameMapper'
          |function or can be overridden by 'com.github.plokhotnyuk.jsoniter_scala.macros.named' annotation(s). Result
          |keys should be unique and should not match with a key for the discriminator field that is specified by the
          |'com.github.plokhotnyuk.jsoniter_scala.macros.CodecMakerConfig.discriminatorFieldName' option.""".stripMargin.replace('\n', ' ')
      assert(intercept[TestFailedException](assertCompiles {
        """case class DuplicatedJsonName(x: Int, @named("x") z: Int)
          |
          |JsonCodecMaker.make[DuplicatedJsonName]""".stripMargin
      }).getMessage.contains(expectedError))
      assert(intercept[TestFailedException](assertCompiles {
        """case class DuplicatedJsonName(y: Int, z: Int)
          |
          |JsonCodecMaker.make[DuplicatedJsonName](CodecMakerConfig.withFieldNameMapper { case _ => "x" })""".stripMargin
      }).getMessage.contains(expectedError))
    }
    "serialize and deserialize fields that stringified by annotation" in {
      verifySerDeser(codecOfStringified, Stringified(1, 2, Option(1), List(2)),
        """{"i":"1","bi":"2","o":"1","l":["2"]}""")

      case class StringifiedFirst(@stringified t1: (Int, Long), t2: (Int, Long),
                                  @stringified e1: LocationType.LocationType, e2: LocationType.LocationType)

      case class StringifiedLast(t1: (Int, Long), @stringified t2: (Int, Long),
                                 e1: LocationType.LocationType, @stringified e2: LocationType.LocationType)

      verifySerDeser(make[StringifiedFirst](CodecMakerConfig.withUseScalaEnumValueId(true)),
        StringifiedFirst((1, 2L), (3, 4L), LocationType.GPS, LocationType.IP),
        """{"t1":["1","2"],"t2":[3,4],"e1":"1","e2":0}""")
      verifySerDeser(make[StringifiedLast](CodecMakerConfig.withUseScalaEnumValueId(true)),
        StringifiedLast((1, 2L), (3, 4L), LocationType.GPS, LocationType.IP),
        """{"t1":[1,2],"t2":["3","4"],"e1":1,"e2":"0"}""")
    }
    "serialize and deserialize fields that have field name mapper and stringified by annotation" in {
      verifySerDeser(make(CodecMakerConfig.withFieldNameMapper { case x => x + "_" }), Stringified(1, 2, Option(1), List(2)),
        """{"i_":"1","bi_":"2","o_":"1","l_":["2"]}""")
    }
    "throw parse exception when stringified fields have non-string values" in {
      verifyDeserError(codecOfStringified, """{"i":1,"bi":"2","o":"1","l":["2"]}""",
        """expected '"', offset: 0x00000005""")
      verifyDeserError(codecOfStringified, """{"i":"1","bi":2,"o":"1","l":["2"]}""",
        """expected '"', offset: 0x0000000e""")
      verifyDeserError(codecOfStringified, """{"i":"1","bi":"2","o":1,"l":["2"]}""",
        """expected '"', offset: 0x00000016""")
      verifyDeserError(codecOfStringified, """{"i":"1","bi":"2","o":"1","l":[2]}""",
        """expected '"', offset: 0x0000001f""")
    }
    "serialize and deserialize recursive types if it was allowed" in {
      verifySerDeser(make[Recursive](CodecMakerConfig.withAllowRecursiveTypes(true)),
        Recursive("VVV", 1.1, List(1, 2, 3), Map('S' -> Recursive("WWW", 2.2, List(4, 5, 6), Map()))),
        """{"s":"VVV","bd":1.1,"l":[1,2,3],"m":{"S":{"s":"WWW","bd":2.2,"l":[4,5,6]}}}""")
      verifySerDeser(make[KingDom.Human](CodecMakerConfig.withAllowRecursiveTypes(true)),
        KingDom.Human.King(name = "John", reignOver = Seq(KingDom.Human.Subject("Joanna"))),
        """{"type":"King","name":"John","reignOver":[{"type":"Subject","name":"Joanna"}]}""")
    }
    "serialize and deserialize recursive types with map keys of the root type using a custom key codec" in {
      case class Node(id: Int, weights: Map[Node, Int] = Map.empty[Node, Int])

      type NodeAlias = Node

      implicit val nodeKeyCodec: JsonKeyCodec[Node] = new JsonKeyCodec[Node] {
        override def decodeKey(in: JsonReader): Node = Node(in.readKeyAsInt())

        override def encodeKey(x: Node, out: JsonWriter): _root_.scala.Unit = out.writeKey(x.id)
      }

      val obj = Node(1, Map(Node(2) -> 3))
      val json = """{"id":1,"weights":{"2":3}}"""
      verifySerDeser(make[Node](CodecMakerConfig.withAllowRecursiveTypes(true)), obj, json)
      verifySerDeser(make[NodeAlias](CodecMakerConfig.withAllowRecursiveTypes(true)), obj, json)
      verifySerDeser(make[Node](CodecMakerConfig.withAllowRecursiveTypes(true).withDeriveNestedClasses(false)), obj, json)
    }
    "don't generate codecs for recursive types by default" in {
      assert(intercept[TestFailedException](assertCompiles {
        """case class Recursive(r: Recursive)
          |
          |JsonCodecMaker.make[Recursive]""".stripMargin
      }).getMessage.contains {
        """Recursive type(s) detected: 'Recursive'. Please consider using a custom implicitly accessible codec for this
          |type to control the level of recursion or turn on the
          |'com.github.plokhotnyuk.jsoniter_scala.macros.CodecMakerConfig.allowRecursiveTypes' for the trusted input
          |that will not exceed the thread stack size.""".stripMargin.replace('\n', ' ')
      })
      assert(intercept[TestFailedException](assertCompiles {
        """case class NonRecursive(r1: Recursive1)
          |
          |case class Recursive1(r2: Recursive2)
          |
          |case class Recursive2(r3: Recursive3)
          |
          |case class Recursive3(r1: Recursive1)
          |
          |JsonCodecMaker.make[NonRecursive]""".stripMargin
      }).getMessage.contains {
        """Recursive type(s) detected: 'Recursive1', 'Recursive2', 'Recursive3'. Please consider using a custom
          |implicitly accessible codec for this type to control the level of recursion or turn on the
          |'com.github.plokhotnyuk.jsoniter_scala.macros.CodecMakerConfig.allowRecursiveTypes' for the trusted input
          |that will not exceed the thread stack size.""".stripMargin.replace('\n', ' ')
      })
      assert(intercept[TestFailedException](assertCompiles {
        """case class HigherKindedType[F[_]](f: F[Int], fs: F[HigherKindedType[F]])
          |
          |JsonCodecMaker.make[HigherKindedType[Option]]""".stripMargin
      }).getMessage.contains("Recursive type(s) detected: 'HigherKindedType["))
    }
    "serialize and deserialize indented by spaces and new lines if it was configured for writer" in {
      verifySerDeser(codecOfRecursive,
        Recursive("VVV", 1.1, List(1, 2, 3), Map('S' -> Recursive("WWW", 2.2, List(4, 5, 6), Map()))),
        """{
          |  "s": "VVV",
          |  "bd": 1.1,
          |  "l": [
          |    1,
          |    2,
          |    3
          |  ],
          |  "m": {
          |    "S": {
          |      "s": "WWW",
          |      "bd": 2.2,
          |      "l": [
          |        4,
          |        5,
          |        6
          |      ]
          |    }
          |  }
          |}""".stripMargin,
        WriterConfig.withIndentionStep(2))
    }
    "deserialize JSON with whitespaces, tabs, new lines, and line returns" in {
      verifyDeser(codecOfRecursive,
        Recursive("VVV", 1.1, List(1, 2, 3), Map('S' -> Recursive("WWW", 2.2, List(4, 5, 6), Map()))),
        "{\r \"s\":\t\"VVV\",\n\t\"bd\":\t1.1,\r  \"l\":\t[\r\t\t1,\r\t\t2,\r\t\t3\r\t],\r\t\"m\":\t{\n\t\t\"S\":\t{\r  \t\t\"s\":\t\t \t\"WWW\",\n\t\"bd\":\t2.2,\"l\":\t[\r\t\t4,\n\n\n5,\r\t\t6\r\t]\n}\r}\r}")
    }
    "throw the stack overflow error in case of serialization of a cyclic graph" in {
      case class Cyclic(var opt: Option[Cyclic])

      val cyclic = Cyclic(_root_.scala.None)
      cyclic.opt = _root_.scala.Some(cyclic)
      val codecOfCyclic = make[Cyclic](CodecMakerConfig.withAllowRecursiveTypes(true))
      val len = 10000000
      val cfg = WriterConfig.withPreferredBufSize(1)
      TestUtils.assertStackOverflow(verifyDirectByteBufferSer(codecOfCyclic, cyclic, len, cfg, ""))
      TestUtils.assertStackOverflow(verifyHeapByteBufferSer(codecOfCyclic, cyclic, len, cfg, ""))
      TestUtils.assertStackOverflow(verifyOutputStreamSer(codecOfCyclic, cyclic, cfg, ""))
      TestUtils.assertStackOverflow(verifyArraySer(codecOfCyclic, cyclic, cfg, ""))
    }
    "serialize and deserialize UTF-8 keys and values of case classes with and without hex encoding" in {
      case class UTF8KeysAndValues(გასაღები: String)

      val codecOfUTF8KeysAndValues: JsonValueCodec[UTF8KeysAndValues] = make
      verifySerDeser(codecOfUTF8KeysAndValues, UTF8KeysAndValues("ვვვ"), """{"გასაღები":"ვვვ"}""")
      verifyDeser(codecOfUTF8KeysAndValues, UTF8KeysAndValues("ვვვ\b\f\n\r\t/"),
        "{\"\\u10d2\\u10d0\\u10e1\\u10d0\\u10e6\\u10d4\\u10d1\\u10d8\":\"\\u10d5\\u10d5\\u10d5\\b\\f\\n\\r\\t\\/\"}")
      verifySer(codecOfUTF8KeysAndValues, UTF8KeysAndValues("ვვვ\b\f\n\r\t/"),
        "{\"\\u10d2\\u10d0\\u10e1\\u10d0\\u10e6\\u10d4\\u10d1\\u10d8\":\"\\u10d5\\u10d5\\u10d5\\b\\f\\n\\r\\t/\"}",
        WriterConfig.withEscapeUnicode(true))

      case class MixedKeys(გასაღები: String, k: Int, ключ: Int)

      val codecOfMixedKeys: JsonValueCodec[MixedKeys] = make
      verifySerDeser(codecOfMixedKeys, MixedKeys("ვვვ", 1, 2), """{"გასაღები":"ვვვ","k":1,"ключ":2}""")
      verifyDeser(codecOfMixedKeys, MixedKeys("ვვვ", 1, 2), """{"ключ":2,"x":0,"k":1,"გასაღები":"ვვვ"}""")
      verifyDeserError(codecOfMixedKeys, """{"k":1,"ключ":2,"k":3}""", "duplicated field \"k\", offset: 0x00000017")
    }
    "serialize and deserialize case classes with Scala operators in field names" in {
      case class Operators(` =<>!#%^&|*/\\~+-:$ `: Int)

      verifySerDeser(make[Operators], Operators(7), """{" =<>!#%^&|*/\\~+-:$ ":7}""")
    }
    "don't serialize default values of case classes that defined for fields when the transientDefault flag is on (by default)" in {
      val codecOfDefaults: JsonValueCodec[Defaults] = make
      verifySer(codecOfDefaults, Defaults(), "{}")
      val codecOfReferenceArrayDefaults = make[ReferenceArrayDefaults]
      verifySer(codecOfReferenceArrayDefaults, ReferenceArrayDefaults(), "{}")
      verifySer(codecOfReferenceArrayDefaults, ReferenceArrayDefaults(_root_.scala.Array("WWW"), _root_.scala.Array(BigInt(1))), """{"s":["WWW"]}""")
      val codecOfValueClassArrayDefaults = make[ValueClassArrayDefaults]
      verifySer(codecOfValueClassArrayDefaults, ValueClassArrayDefaults(), "{}")
      verifySer(codecOfValueClassArrayDefaults, ValueClassArrayDefaults(_root_.scala.Array(UserId("WWW")),
        _root_.scala.Array(_root_.scala.Array(OrderId(1)))), """{"u":["WWW"],"o":[[1]]}""")
      verifySer(codecOfDefaults, Defaults(oc = _root_.scala.None, l = _root_.scala.collection.immutable.Nil), """{}""")
    }
    "throw parse exception for missing field with default value when the requireDefaultFields flag is on" in {
      val codecOfDefaults1 = makeWithRequiredDefaultFields[Defaults]
      verifyDeserError(codecOfDefaults1, "{}", """missing required field "st", offset: 0x00000001""")
      verifyDeserError(codecOfDefaults1, """{"st":"VVV"}""", """missing required field "i", offset: 0x0000000b""")
      val codecOfDefaults2 = make[Defaults](CodecMakerConfig.withRequireDefaultFields(true).withTransientDefault(false))
      verifyDeserError(codecOfDefaults2, "{}", """missing required field "st", offset: 0x00000001""")
      verifyDeserError(codecOfDefaults2, """{"st":"VVV"}""", """missing required field "i", offset: 0x0000000b""")
    }
    "serialize default values of case classes that defined for fields when the transientDefault flag is off" in {
      verifySer(make[Defaults](CodecMakerConfig.withTransientDefault(false)), Defaults(),
        """{"st":"VVV","i":1,"bi":-1,"oc":"X","l":[0],"a":[[1,2],[3,4]],"ab":[1,2],"m":{"1":true},"mm":{"VVV":1},"im":{"1":"VVV"},"lm":{"1":2},"s":["VVV"],"ms":[1],"bs":[1],"mbs":[1]}""")
      verifySer(makeWithRequiredDefaultFields[Defaults], Defaults(),
        """{"st":"VVV","i":1,"bi":-1,"oc":"X","l":[0],"a":[[1,2],[3,4]],"ab":[1,2],"m":{"1":true},"mm":{"VVV":1},"im":{"1":"VVV"},"lm":{"1":2},"s":["VVV"],"ms":[1],"bs":[1],"mbs":[1]}""")
    }
    "serialize empty of case classes that defined for fields when the transientEmpty and transientNone flags are off" in {
      verifySer(make[Defaults](CodecMakerConfig.withTransientEmpty(false).withTransientNone(false)),
        Defaults(oc = _root_.scala.None, l = _root_.scala.collection.immutable.List(), a = _root_.scala.Array(), ab = _root_.scala.collection.mutable.ArrayBuffer(), m = Map(),
          mm = _root_.scala.collection.mutable.Map(), im = _root_.scala.collection.immutable.IntMap(),
          lm = _root_.scala.collection.mutable.LongMap(), s = _root_.scala.collection.immutable.Set(),
          ms = _root_.scala.collection.mutable.Set(), bs = _root_.scala.collection.immutable.BitSet(),
          mbs = _root_.scala.collection.mutable.BitSet()),
        """{"oc":null,"l":[],"a":[],"ab":[],"m":{},"mm":{},"im":{},"lm":{},"s":[],"ms":[],"bs":[],"mbs":[]}""")
      verifySer(make[Defaults](CodecMakerConfig.withTransientEmpty(false).withTransientNone(false)), Defaults(), """{}""")
    }
    "deserialize default values of case classes that defined for fields" in {
      val codecOfDefaults2: JsonValueCodec[Defaults2] = make
      verifyDeser(codecOfDefaults2, Defaults2(), """{}""")
      verifyDeser(codecOfDefaults2, Defaults2(),
        """{"st":null,"bi":null,"l":null,"oc":null,"e":null,"ab":null,"m":null,"mm":null,"im":null,"lm":null,"s":null,"ms":null,"bs":null,"mbs":null}""".stripMargin)
      verifyDeser(codecOfDefaults2, Defaults2(),
        """{"l":[],"ab":[],"m":{},"mm":{},"im":{},"lm":{},"s":[],"ms":[],"bs":[],"mbs":[]}""")
      verifySerDeser(NestedDefaults.userCodec, NestedDefaults.User("John"), """{"name":"John"}""")
      verifySerDeser(NestedDefaults.boxCodec, NestedDefaults.Box(1), """{"a":1}""")
      verifyDeser(make[SharedEmptyMutableDefaults],
        SharedEmptyMutableDefaults(_root_.scala.collection.mutable.ArrayBuffer(1),
          _root_.scala.collection.mutable.ListBuffer(2), _root_.scala.collection.mutable.Map("VVV" -> 3),
          _root_.scala.collection.mutable.LongMap(4L -> 5), _root_.scala.collection.mutable.Set(6)),
        """{"ab":[1],"lb":[2],"mm":{"VVV":3},"lm":{"4":5},"ms":[6]}""")
      SharedEmptyMutables.ab shouldBe empty
      SharedEmptyMutables.lb shouldBe empty
      SharedEmptyMutables.mm shouldBe empty
      SharedEmptyMutables.lm shouldBe empty
      SharedEmptyMutables.ms shouldBe empty
    }
    "deserialize default values of option and collection fields for missing fields only when the useDefaultForNullOrEmpty flag is off" in {
      val codecOfDefaults2 = make[Defaults2](CodecMakerConfig.withUseDefaultForNullOrEmpty(false))
      val emptyDefaults2 = Defaults2(oc = _root_.scala.None, l = _root_.scala.collection.immutable.Nil,
        ab = _root_.scala.collection.mutable.ArrayBuffer(), m = Map(), mm = _root_.scala.collection.mutable.Map(),
        im = _root_.scala.collection.immutable.IntMap(), lm = _root_.scala.collection.mutable.LongMap(), s = Set(),
        ms = _root_.scala.collection.mutable.Set(), bs = _root_.scala.collection.immutable.BitSet(),
        mbs = _root_.scala.collection.mutable.BitSet())
      verifyDeser(codecOfDefaults2, Defaults2(), """{}""")
      verifyDeser(codecOfDefaults2, emptyDefaults2,
        """{"st":null,"bi":null,"l":null,"oc":null,"ab":null,"m":null,"mm":null,"im":null,"lm":null,"s":null,"ms":null,"bs":null,"mbs":null}""")
      verifyDeser(codecOfDefaults2, emptyDefaults2,
        """{"oc":null,"l":[],"ab":[],"m":{},"mm":{},"im":{},"lm":{},"s":[],"ms":[],"bs":[],"mbs":[]}""")
      verifyDeser(codecOfDefaults2, Defaults2(oc = _root_.scala.Some('V'), l = _root_.scala.collection.immutable.List(1), s = Set("X")), """{"oc":"V","l":[1],"s":["X"]}""")

      case class NonEmptyListWithDefault(l: ::[Int] = ::(1, _root_.scala.collection.immutable.Nil))

      val codecOfNonEmptyListWithDefault = make[NonEmptyListWithDefault](CodecMakerConfig.withUseDefaultForNullOrEmpty(false))
      verifyDeser(codecOfNonEmptyListWithDefault, NonEmptyListWithDefault(), """{}""")
      verifyDeserError(codecOfNonEmptyListWithDefault, """{"l":[]}""", "expected non-empty JSON array, offset: 0x00000006")
      verifyDeserError(codecOfNonEmptyListWithDefault, """{"l":null}""", "expected non-empty JSON array, offset: 0x00000005")
    }
    "throw parse exception for JSON null values of collections when the allowNullForCollections flag is off" in {
      val codecOfDefaults2 = make[Defaults2](CodecMakerConfig.withAllowNullForCollections(false))
      verifyDeser(codecOfDefaults2, Defaults2(), """{}""")
      verifyDeser(codecOfDefaults2, Defaults2(), """{"st":null,"bi":null,"oc":null}""")
      verifyDeserError(codecOfDefaults2, """{"l":null}""", "expected '[', offset: 0x00000005")
      verifyDeserError(codecOfDefaults2, """{"ab":null}""", "expected '[', offset: 0x00000006")
      verifyDeserError(codecOfDefaults2, """{"m":null}""", "expected '{', offset: 0x00000005")
      verifyDeserError(codecOfDefaults2, """{"mm":null}""", "expected '{', offset: 0x00000006")
      verifyDeserError(codecOfDefaults2, """{"im":null}""", "expected '{', offset: 0x00000006")
      verifyDeserError(codecOfDefaults2, """{"lm":null}""", "expected '{', offset: 0x00000006")
      verifyDeserError(codecOfDefaults2, """{"s":null}""", "expected '[', offset: 0x00000005")
      verifyDeserError(codecOfDefaults2, """{"ms":null}""", "expected '[', offset: 0x00000006")
      verifyDeserError(codecOfDefaults2, """{"bs":null}""", "expected '[', offset: 0x00000006")
      verifyDeserError(codecOfDefaults2, """{"mbs":null}""", "expected '[', offset: 0x00000007")
      verifyDeserError(make[EmptyIterables](CodecMakerConfig.withAllowNullForCollections(false)),
        """{"l":null}""", "expected '[', offset: 0x00000005")
      verifyDeserError(make[EmptyMaps](CodecMakerConfig.withAllowNullForCollections(false)),
        """{"im":null}""", "expected '{', offset: 0x00000006")
      verifyDeserError(make[Arrays](CodecMakerConfig.withAllowNullForCollections(false)),
        """{"aa":null}""", "expected '[', offset: 0x00000006")
      verifyDeserError(make[List[Int]](CodecMakerConfig.withAllowNullForCollections(false)),
        "null", "expected '[', offset: 0x00000000")
      verifyDeserError(make[List[List[Int]]](CodecMakerConfig.withAllowNullForCollections(false)),
        "[null]", "expected '[', offset: 0x00000001")
      verifyDeserError(make[Map[String, List[Int]]](CodecMakerConfig.withAllowNullForCollections(false)),
        """{"VVV":null}""", "expected '[', offset: 0x00000007")
      verifyDeserError(make[Map[String, List[Int]]](CodecMakerConfig.withAllowNullForCollections(false).withMapAsArray(true)),
        "null", "expected '[', offset: 0x00000000")
      verifySerDeser(make[Option[List[Int]]](CodecMakerConfig.withAllowNullForCollections(false)), _root_.scala.None, "null")
      verifyDeser(make[Defaults2](CodecMakerConfig.withAllowNullForCollections(false).withUseDefaultForNullOrEmpty(false)),
        Defaults2(l = _root_.scala.collection.immutable.Nil, m = Map()), """{"l":[],"m":{}}""")
    }
    "deserialize numbers from both JSON numbers and JSON strings when the allowStringifiedNumbers flag is on" in {
      case class Numbers(b: _root_.scala.Byte, s: _root_.scala.Short, i: Int, l: Long, f: Float, d: Double, bi: BigInt,
                         bd: BigDecimal, ji: _root_.java.lang.Integer, oi: Option[Int], ll: List[Long], md: Map[String, Double],
                         bs: _root_.scala.collection.immutable.BitSet, @stringified si: Int)

      val codecOfNumbers = make[Numbers](CodecMakerConfig.withAllowStringifiedNumbers(true))
      val numbers = Numbers(1, 2, 3, 4L, 5.5f, 6.6, BigInt(7), BigDecimal("8.8"), 9, _root_.scala.Some(10), List(11L),
        Map("VVV" -> 12.12), _root_.scala.collection.immutable.BitSet(13), 14)
      verifySerDeser(codecOfNumbers, numbers,
        """{"b":1,"s":2,"i":3,"l":4,"f":5.5,"d":6.6,"bi":7,"bd":8.8,"ji":9,"oi":10,"ll":[11],"md":{"VVV":12.12},"bs":[13],"si":"14"}""")
      verifyDeser(codecOfNumbers, numbers,
        """{"b":"1","s":"2","i":"3","l":"4","f":"5.5","d":"6.6","bi":"7","bd":"8.8","ji":"9","oi":"10","ll":["11"],"md":{"VVV":"12.12"},"bs":["13"],"si":14}""")
      verifyDeser(codecOfNumbers, numbers.copy(oi = _root_.scala.None),
        """{"b":1,"s":2,"i":3,"l":4,"f":5.5,"d":6.6,"bi":7,"bd":8.8,"ji":9,"oi":null,"ll":[11],"md":{"VVV":12.12},"bs":[13],"si":"14"}""")
      verifyDeserError(codecOfNumbers, """{"b":"1000"}""", "value is too large for byte, offset: 0x00000009")
      verifyDeserError(codecOfNumbers, """{"i":"3.0"}""", "illegal number, offset: 0x00000007")
      verifyDeserError(codecOfNumbers, """{"i":" 3"}""", "illegal number, offset: 0x00000006")
      verifyDeserError(codecOfNumbers, """{"i":""}""", "illegal number, offset: 0x00000006")
      verifyDeserError(codecOfNumbers, """{"i":true}""", "illegal number, offset: 0x00000005")
      verifyDeserError(make[Numbers], """{"i":"3"}""", "illegal number, offset: 0x00000005")
      verifySerDeser(make[List[Int]](CodecMakerConfig.withAllowStringifiedNumbers(true).withIsStringified(true)),
        List(1, 2), """["1","2"]""")
      verifyDeser(make[List[Int]](CodecMakerConfig.withAllowStringifiedNumbers(true).withIsStringified(true)),
        List(1, 2), """[1,"2"]""")
      verifyDeser(make[_root_.scala.collection.immutable.IntMap[Int]](CodecMakerConfig.withAllowStringifiedNumbers(true)
        .withMapAsArray(true)), _root_.scala.collection.immutable.IntMap(1 -> 2), """[["1","2"]]""")
    }
    "deserialize integers from JSON numbers with fractions or exponents when the allowDecimalNotationForIntegers flag is on" in {
      case class Integers(b: _root_.scala.Byte, s: _root_.scala.Short, i: Int, l: Long, bi: BigInt,
                          ji: _root_.java.lang.Integer, oi: Option[Int], ll: List[Long], dbi: BigInt = 10)

      val codecOfIntegers = make[Integers](CodecMakerConfig.withAllowDecimalNotationForIntegers(true))
      val integers = Integers(1, 2, 3, 4L, BigInt(5), 6, _root_.scala.Some(7), List(8L, 9L))
      verifySerDeser(codecOfIntegers, integers, """{"b":1,"s":2,"i":3,"l":4,"bi":5,"ji":6,"oi":7,"ll":[8,9]}""")
      verifyDeser(codecOfIntegers, integers,
        """{"b":1.0,"s":2e0,"i":30e-1,"l":4.000,"bi":5E+0,"ji":6.0,"oi":7.0,"ll":[8e0,9],"dbi":null}""")
      verifyDeser(codecOfIntegers, integers.copy(i = 0, l = Long.MaxValue, bi = BigInt("1" + "0" * 300)),
        """{"b":1,"s":2,"i":-0.0,"l":9223372036854775807.0,"bi":1e300,"ji":6,"oi":7,"ll":[8,9]}""")
      verifyDeserError(codecOfIntegers, """{"i":1.5}""", "illegal number, offset: 0x00000007")
      verifyDeserError(codecOfIntegers, """{"i":1e-1}""", "illegal number, offset: 0x00000008")
      verifyDeserError(codecOfIntegers, """{"b":128.0}""", "value is too large for byte, offset: 0x00000009")
      verifyDeserError(codecOfIntegers, """{"s":32768.0}""", "value is too large for short, offset: 0x0000000b")
      verifyDeserError(codecOfIntegers, """{"i":3e9}""", "value is too large for int, offset: 0x00000007")
      verifyDeserError(codecOfIntegers, """{"l":1e19}""", "value is too large for long, offset: 0x00000008")
      verifyDeserError(codecOfIntegers, """{"l":9223372036854775808.0}""", "value is too large for long, offset: 0x00000019")
      verifyDeserError(codecOfIntegers, """{"i":1e20}""", "value is too large for int, offset: 0x00000008")
      verifyDeserError(codecOfIntegers, """{"s":-1e19}""", "value is too large for short, offset: 0x00000009")
      verifyDeserError(codecOfIntegers, s"""{"b":-1${"0" * 400}}""", "value exceeds limit for number of digits, offset: 0x00000139")
      verifyDeserError(codecOfIntegers, s"""{"l":1${"0" * 400}.0}""", "value exceeds limit for number of digits, offset: 0x00000138")
      verifyDeserError(codecOfIntegers, s"""{"i":1.${"0" * 400}}""", "value exceeds limit for number of digits, offset: 0x00000139")
      verifyDeserError(codecOfIntegers, """{"l":"1"}""", "illegal number, offset: 0x00000005")
      verifyDeserError(codecOfIntegers, """{"bi":1e400}""", "value exceeds limit for number of digits, offset: 0x0000000a")
      verifyDeserError(codecOfIntegers, """{"bi":null}""", "illegal number, offset: 0x00000006")
      verifyDeser(make[List[Int]](CodecMakerConfig.withAllowDecimalNotationForIntegers(true).withIsStringified(true)),
        List(1, 2), """["1.0","2e0"]""")
      verifyDeser(make[List[Int]](CodecMakerConfig.withAllowDecimalNotationForIntegers(true).withAllowStringifiedNumbers(true)),
        List(1, 2), """["1.0",2e0]""")
      verifyDeser(codecOfIntegers, integers.copy(i = 0, l = 0L, bi = BigInt(0)),
        """{"b":1,"s":2,"i":0e100,"l":0.0e1000,"bi":-0e5000,"ji":6,"oi":7,"ll":[8,9]}""")
      verifyDeserError(codecOfIntegers, """{"bi":1e307}""", "value exceeds limit for number of digits, offset: 0x0000000a")
      verifyDeser(make[_root_.scala.collection.immutable.BitSet](CodecMakerConfig.withAllowDecimalNotationForIntegers(true)),
        _root_.scala.collection.immutable.BitSet(1, 2), """[1.0,2e0]""")
      verifyDeser(make[_root_.scala.collection.immutable.IntMap[Int]](CodecMakerConfig.withAllowDecimalNotationForIntegers(true)
        .withMapAsArray(true)), _root_.scala.collection.immutable.IntMap(1 -> 2), """[[1.0,2e0]]""")
      verifyDeser(make[_root_.scala.collection.immutable.LongMap[Int]](CodecMakerConfig.withAllowDecimalNotationForIntegers(true)
        .withMapAsArray(true)), _root_.scala.collection.immutable.LongMap(1L -> 2), """[[1.0,2e0]]""")
      verifyDeser(make[_root_.scala.collection.mutable.LongMap[Int]](CodecMakerConfig.withAllowDecimalNotationForIntegers(true)
        .withMapAsArray(true)), _root_.scala.collection.mutable.LongMap(1L -> 2), """[[1.0,2e0]]""")
    }
    "deserialize min and max values of integers when the allowDecimalNotationForIntegers flag is on" in {
      val codecOfLongs = makeCirceLike[List[Long]]
      val longs = List(Long.MinValue, Long.MaxValue, Long.MinValue, Long.MaxValue, Long.MinValue, Long.MaxValue)
      verifySerDeser(codecOfLongs, longs.take(2), "[-9223372036854775808,9223372036854775807]")
      verifyDeser(codecOfLongs, longs,
        """[-9223372036854775808,9223372036854775807,-9223372036854775808.0,9.223372036854775807e18,"-9223372036854775808","9223372036854775807"]""")
      verifyDeserError(codecOfLongs, "[-9223372036854775809]", "value is too large for long")
      verifyDeserError(codecOfLongs, "[9223372036854775808]", "value is too large for long")
      verifyDeserError(codecOfLongs, "[-9223372036854775809.0]", "value is too large for long")
      verifyDeserError(codecOfLongs, "[9223372036854775808.0]", "value is too large for long")
      verifyDeserError(codecOfLongs, "[9223372036854775806.5]", "illegal number")
      verifyDeserError(codecOfLongs, "[-922337203685477580.75e1]", "illegal number")
      verifyDeserError(codecOfLongs, "[0.5]", "illegal number")
      val codecOfInts = makeCirceLike[List[Int]]
      verifyDeser(codecOfInts, List(Int.MinValue, Int.MaxValue, Int.MinValue, Int.MaxValue),
        """[-2147483648,2147483647,-2147483648.0,"2147483647"]""")
      verifyDeserError(codecOfInts, "[-2147483649]", "value is too large for int")
      verifyDeserError(codecOfInts, "[2147483648]", "value is too large for int")
    }
    "serialize and deserialize case classes with default values nested in classes with codecs in their companions" in {
      class Outer {
        case class Inner(a: Int = 1)

        object Inner {
          implicit val codec: JsonValueCodec[Inner] = make
        }
      }

      trait OuterTrait {
        case class Inner(a: Int = 1)

        object Inner {
          implicit val codec: JsonValueCodec[Inner] = make
        }
      }

      object OuterObject extends OuterTrait

      val outer = new Outer
      verifySerDeser(outer.Inner.codec, outer.Inner(), """{}""")
      verifySerDeser(outer.Inner.codec, outer.Inner(2), """{"a":2}""")
      verifySerDeser(OuterObject.Inner.codec, OuterObject.Inner(), """{}""")
      verifySerDeser(OuterObject.Inner.codec, OuterObject.Inner(2), """{"a":2}""")
    }
    "deserialize new default values of case classes without memorization" in {
      case class Defaults3(u: UUID = new UUID(ThreadLocalRandom.current().nextLong(), ThreadLocalRandom.current().nextLong()),
                           i: Int = ThreadLocalRandom.current().nextInt())

      val codecOfDefaults3: JsonValueCodec[Defaults3] = make
      val acc = Set.newBuilder[Defaults3]
      verifyDeserByCheck(codecOfDefaults3, """{}""", (x: Defaults3) => acc += x)
      acc.result().size shouldBe 4

      object Counter {
        val n = new _root_.java.util.concurrent.atomic.AtomicInteger
      }

      case class Defaults4(i: Int = Counter.n.incrementAndGet(), s: String = Counter.n.incrementAndGet().toString)

      verifyDeserByCheck(make[Defaults4](CodecMakerConfig.withCheckFieldDuplication(false)), """{}""",
        (x: Defaults4) => x.s.toInt shouldBe x.i + 1)
    }
    "deserialize default values of polymorphic case classes that defined for fields" in {
      val polymorphicDefaults: JsonValueCodec[PolymorphicDefaults[Int, String]] = make
      verifyDeser(polymorphicDefaults, PolymorphicDefaults[Int, String](), """{}""")
      verifyDeser(polymorphicDefaults, PolymorphicDefaults[Int, String](), """{"i":1,"s":[]}""")
    }
    "don't generate codecs for case classes that have ill-typed default values defined for fields" in {
      assert(intercept[TestFailedException](assertCompiles {
        "JsonCodecMaker.make[PolymorphicDefaults[String, Int]]"
      }).getMessage.contains {
        if (ScalaVersionCheck.isScala2) "polymorphic expression cannot be instantiated to expected type"
        else "Found:    Int\nRequired: String"
      })
    }
    "don't serialize and deserialize transient and non constructor defined fields of case classes" in {
      case class Transient(@_root_.com.github.plokhotnyuk.jsoniter_scala.macros.transient transient: String = "default",
                           required: String) {
        val ignored: String = s"$required-$transient" // always transient
      }

      val codecOfTransient = make[Transient]
      verifySer(codecOfTransient, Transient(required = "VVV"), """{"required":"VVV"}""")
      verifyDeser(codecOfTransient, Transient(required = "VVV"), """{"transient":"XXX","required":"VVV"}""")
      verifySer(codecOfTransient, Transient(required = "VVV", transient = "non-default"), """{"required":"VVV"}""")
      val codecOfTransient2 = make[Transient](CodecMakerConfig.withTransientDefault(false))
      verifySer(codecOfTransient2, Transient(required = "VVV"), """{"required":"VVV"}""")
      verifyDeser(codecOfTransient2, Transient(required = "VVV"), """{"transient":"XXX","required":"VVV"}""")
      verifySer(codecOfTransient2, Transient(required = "VVV", transient = "non-default"), """{"required":"VVV"}""")
      val codecOfTransient3 = make[Transient](CodecMakerConfig.withTransientDefault(false).withRequireDefaultFields(true))
      verifySer(codecOfTransient3, Transient(required = "VVV"), """{"required":"VVV"}""")
      verifyDeser(codecOfTransient3, Transient(required = "VVV"), """{"transient":"XXX","required":"VVV"}""")
      verifySer(codecOfTransient3, Transient(required = "VVV", transient = "non-default"), """{"required":"VVV"}""")
    }
    "don't serialize and deserialize scala.transient defined fields of case classes when scala transient support is on" in {
      case class ScalaTransient(@_root_.scala.transient transient: String = "default", required: String) {
        val ignored: String = s"$required-$transient" // always transient
      }

      val codecOfScalaTransient = make[ScalaTransient](CodecMakerConfig.withScalaTransientSupport(true))
      verifySer(codecOfScalaTransient, ScalaTransient(required = "VVV"), """{"required":"VVV"}""")
      verifyDeser(codecOfScalaTransient, ScalaTransient(required = "VVV"), """{"transient":"XXX","required":"VVV"}""")
      verifySer(codecOfScalaTransient, ScalaTransient(required = "VVV", transient = "non-default"), """{"required":"VVV"}""")
      val codecOfScalaTransient2 = make[ScalaTransient](CodecMakerConfig.withScalaTransientSupport(true).withTransientDefault(false))
      verifySer(codecOfScalaTransient2, ScalaTransient(required = "VVV"), """{"required":"VVV"}""")
      verifyDeser(codecOfScalaTransient2, ScalaTransient(required = "VVV"), """{"transient":"XXX","required":"VVV"}""")
      verifySer(codecOfScalaTransient2, ScalaTransient(required = "VVV", transient = "non-default"), """{"required":"VVV"}""")
      val codecOfScalaTransient3 = make[ScalaTransient](CodecMakerConfig.withScalaTransientSupport(true)
        .withTransientDefault(false).withRequireDefaultFields(true))
      verifySer(codecOfScalaTransient3, ScalaTransient(required = "VVV"), """{"required":"VVV"}""")
      verifyDeser(codecOfScalaTransient3, ScalaTransient(required = "VVV"), """{"transient":"XXX","required":"VVV"}""")
      verifySer(codecOfScalaTransient3, ScalaTransient(required = "VVV", transient = "non-default"), """{"required":"VVV"}""")
    }
    "don't serialize case class fields with 'None' values" in {
      case class NoneValues(opt: Option[String])

      verifySer(make[NoneValues], NoneValues(_root_.scala.None), """{}""")
      verifySer(make[List[NoneValues]], List(NoneValues(_root_.scala.None)), """[{}]""")
    }
    "don't serialize case class fields with empty collections" in {
      case class EmptyIterables(l: List[String], s: Set[Int], ls: List[Set[Int]])

      verifySer(make[EmptyIterables], EmptyIterables(List(), Set(), List()), """{}""")
    }
    "parse with skipping of unknown case class fields" in {
      case class SkipUnknown()

      verifyDeser(make[SkipUnknown], SkipUnknown(), """{"x":1,"y":[1,2],"z":{"a",3}}""")
    }
    "throw parse exception for unknown case class fields if skipping of them wasn't allowed in materialize call" in {
      case class DetectUnknown()

      verifyDeserError(make[DetectUnknown](CodecMakerConfig.withSkipUnexpectedFields(false)),
        """{"x":1,"y":[1,2],"z":{"a",3}}""", """unexpected field "x", offset: 0x00000004""")
      verifyDeserError(make[StandardTypes](CodecMakerConfig.withSkipUnexpectedFields(false)),
        """{"s":"VVV","x":1,"bi":1,"bd":2.0}""", """unexpected field "x", offset: 0x0000000e""")
    }
    "throw parse exception in case of null values for required fields of case classes are provided" in {
      verifyDeserError(codecOfStandardTypes, """{"s":null,"bi":0,"bd":1}""", """expected '"', offset: 0x00000005""")
      verifyDeserError(codecOfStandardTypes, """{"s":"VVV","bi":null,"bd":1}""", "illegal number, offset: 0x00000010")
    }
    "throw parse exception in case of missing required case class fields detected during deserialization" in {
      case class Required32(
        r00: Int = 0, r01: Int, r02: Int, r03: Int, r04: Int, r05: Int, r06: Int, r07: Int, r08: Int, r09: Int,
        r10: Int = 10, r11: Int, r12: Int, r13: Int, r14: Int, r15: Int, r16: Int, r17: Int, r18: Int, r19: Int,
        r20: Int = 20, r21: Int, r22: Int, r23: Int, r24: Int, r25: Int, r26: Int, r27: Int, r28: Int, r29: Int,
        r30: Int = 30, r31: Int)

      case class Required100(
        r00: Int = 0, r01: Int, r02: Int, r03: Int, r04: Int, r05: Int, r06: Int, r07: Int, r08: Int, r09: Int,
        r10: Int = 10, r11: Int, r12: Int, r13: Int, r14: Int, r15: Int, r16: Int, r17: Int, r18: Int, r19: Int,
        r20: Int = 20, r21: Int, r22: Int, r23: Int, r24: Int, r25: Int, r26: Int, r27: Int, r28: Int, r29: Int,
        r30: Int = 30, r31: Int, r32: Int, r33: Int, r34: Int, r35: Int, r36: Int, r37: Int, r38: Int, r39: Int,
        r40: Int = 40, r41: Int, r42: Int, r43: Int, r44: Int, r45: Int, r46: Int, r47: Int, r48: Int, r49: Int,
        r50: Int = 50, r51: Int, r52: Int, r53: Int, r54: Int, r55: Int, r56: Int, r57: Int, r58: Int, r59: Int,
        r60: Int = 60, r61: Int, r62: Int, r63: Int, r64: Int, r65: Int, r66: Int, r67: Int, r68: Int, r69: Int,
        r70: Int = 70, r71: Int, r72: Int, r73: Int, r74: Int, r75: Int, r76: Int, r77: Int, r78: Int, r79: Int,
        r80: Int = 80, r81: Int, r82: Int, r83: Int, r84: Int, r85: Int, r86: Int, r87: Int, r88: Int, r89: Int,
        r90: Int = 90, r91: Int, r92: Int, r93: Int, r94: Int, r95: Int, r96: Int, r97: Int, r98: Int, r99: Int)

      verifyDeserError(make[Required32],
        """{
          |"r00":0,"r01":1,"r02":2,"r03":3,"r04":4,"r05":5,"r06":6,"r07":7,"r08":8,"r09":9,
          |"r10":10,"r11":11,"r12":12,"r13":13,"r14":14,"r15":15,"r16":16,"r17":17,"r18":18,"r19":19,
          |"r20":20,"r21":21,"r22":22,"r23":23,"r24":24,"r25":25,"r26":26,"r27":27,"r28":28,"r29":29,
          |"r30":30
          |}""".stripMargin, """missing required field "r31", offset: 0x00000112""")
      verifyDeserError(make[Required100],
        """{
          |"r00":0,"r01":1,"r02":2,"r03":3,"r04":4,"r05":5,"r06":6,"r07":7,"r08":8,"r09":9,
          |"r10":10,"r11":11,"r12":12,"r13":13,"r14":14,"r15":15,"r16":16,"r17":17,"r18":18,"r19":19,
          |"r20":20,"r21":21,"r22":22,"r23":23,"r24":24,"r25":25,"r26":26,"r27":27,"r28":28,"r29":29,
          |"r30":30,"r31":31,"r32":32,"r33":33,"r34":34,"r35":35,"r36":36,"r37":37,"r38":38,"r39":39,
          |"r40":40,"r41":41,"r42":42,"r43":43,"r44":44,"r45":45,"r46":46,"r47":47,"r48":48,"r49":49,
          |"r50":50,"r51":51,"r52":52,"r53":53,"r54":54,"r55":55,"r56":56,"r57":57,"r58":58,"r59":59,
          |"r60":60,"r61":61,"r62":62,"r63":63,"r64":64,"r65":65,"r66":66,"r67":67,"r68":68,"r69":69,
          |"r70":70,"r71":71,"r72":72,"r73":73,"r74":74,"r75":75,"r76":76,"r77":77,"r78":78,"r79":79,
          |"r80":80,"r81":81,"r82":82,"r83":83,"r84":84,"r85":85,"r86":86,"r87":87,"r88":88,"r89":89,
          |"r90":90,"r91":91,"r92":92,"r93":93,"r94":94,"r95":95,"r96":96,"r97":97,"r98":98
          |}""".stripMargin, """missing required field "r99", offset: 0x0000037c""")
      val required100 = Required100(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22,
        23, 24, 25, 26, 27, 28, 29, 30, 31, 32, 33, 34, 35, 36, 37, 38, 39, 40, 41, 42, 43, 44, 45, 46, 47, 48, 49, 50,
        51, 52, 53, 54, 55, 56, 57, 58, 59, 60, 61, 62, 63, 64, 65, 66, 67, 68, 69, 70, 71, 72, 73, 74, 75, 76, 77, 78,
        79, 80, 81, 82, 83, 84, 85, 86, 87, 88, 89, 90, 91, 92, 93, 94, 95, 96, 97, 98, 99)
      val required100Fields = (0 to 99).map(i => f""""r$i%02d":$i""")
      verifyDeser(make[Required100], required100, required100Fields.reverse.mkString("{", ",", "}"))
      verifyDeser(make[Required100], required100,
        (("\"x\":0" +: required100Fields.updated(5, "\"r\\u00305\":5")) :+ "\"y\":[]").mkString("{", ",", "}"))
      verifyDeser(make[Required100](CodecMakerConfig.withCheckFieldDuplication(false)), required100,
        (required100Fields.take(1) ++ ("\"r01\":-1" +: required100Fields.drop(1))).mkString("{", ",", "}"))
      verifyDeserError(make[Required100],
        (required100Fields.take(2) ++ required100Fields.drop(1)).mkString("{", ",", "}"),
        """duplicated field "r01", offset: 0x00000016""")
      verifyDeserError(make[Required100], (required100Fields.take(1) ++ required100Fields).mkString("{", ",", "}"),
        """duplicated field "r00", offset: 0x0000000e""")
      verifyDeserError(make[Required100](CodecMakerConfig.withSkipUnexpectedFields(false)),
        (required100Fields.take(2) ++ ("\"x\":0" +: required100Fields.drop(2))).mkString("{", ",", "}"),
        """unexpected field "x", offset: 0x00000014""")
    }
    "throw parse exception in case of missing required fields that are defined after optional was detected" in {
      case class RequiredAfterOptionalFields(f1: Option[Long], f2: Long, f3: Option[Long], f4: Long)

      val codecOfRequiredAfterOptionalFields = make[RequiredAfterOptionalFields]
      verifyDeserError(codecOfRequiredAfterOptionalFields, """{}""",
        """missing required field "f2", offset: 0x00000001""")
      verifyDeserError(codecOfRequiredAfterOptionalFields, """{"f2":2}""",
        """missing required field "f4", offset: 0x00000007""")
      verifyDeserError(codecOfRequiredAfterOptionalFields, """{"f1":1,"f2":2}""",
        """missing required field "f4", offset: 0x0000000e""")
    }
    "serialize and deserialize case class ADTs using discriminator" in {
      verifySerDeser(codecOfADTList1, List(AAA(1), BBB(BigInt(1)), CCC(1, "VVV"), DDD),
        """[{"type":"AAA","a":1},{"type":"BBB","a":1},{"type":"CCC","a":1,"b":"VVV"},{"type":"DDD"}]""")
      verifySerDeser(codecOfADTList2, List(AAA(1), BBB(BigInt(1)), CCC(1, "VVV"), DDD),
        """[{"AAA":{"a":1}},{"BBB":{"a":1}},{"CCC":{"a":1,"b":"VVV"}},"DDD"]""")
      verifySerDeser(make[List[AdtBase]](CodecMakerConfig.withDiscriminatorFieldName(_root_.scala.Some("t"))),
        List(CCC(2, "WWW"), CCC(1, "VVV")), """[{"t":"CCC","a":2,"b":"WWW"},{"t":"CCC","a":1,"b":"VVV"}]""")
    }
    "deserialize case class ADTs using discriminator in different positions" in {
      verifyDeser(make[List[AdtBase]](CodecMakerConfig.withRequireDiscriminatorFirst(false)),
        List(AAA(1), BBB(BigInt(1)), CCC(1, "VVV"), DDD),
        """[{"type":"AAA","a":1},{"a":1,"type":"BBB"},{"a":1,"type":"CCC","b":"VVV"},{"type":"DDD"}]""")
      verifyDeser(make[List[AdtBase]](CodecMakerConfig
        .withRequireDiscriminatorFirst(false)
        .withDiscriminatorFieldName(_root_.scala.Some("t"))),
        List(CCC(2, "WWW"), CCC(1, "VVV")), """[{"a":2,"b":"WWW","t":"CCC"},{"a":1,"t":"CCC","b":"VVV"}]""")
      val bigLeaf = BigLeaf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24,
        25, 26, 27, 28, 29, 30, 31, 32)
      val bigLeafFields = (0 to 32).map(i => f""""f$i%02d":$i""")
      val bigLeafDiscriminator = "\"type\":\"BigLeaf\""
      verifyDeser(make[BigAdt], bigLeaf, (bigLeafDiscriminator +: bigLeafFields).mkString("{", ",", "}"))
      verifyDeser(make[BigAdt], bigLeaf, (bigLeafDiscriminator +: "\"x\":0" +: bigLeafFields).mkString("{", ",", "}"))
      verifyDeser(make[BigAdt](CodecMakerConfig.withRequireDiscriminatorFirst(false)), bigLeaf,
        (bigLeafFields :+ bigLeafDiscriminator).mkString("{", ",", "}"))
      verifyDeser(make[BigAdt](CodecMakerConfig.withRequireDiscriminatorFirst(false)), bigLeaf,
        (("\"x\":0" +: bigLeafFields.take(32)) ++ (bigLeafDiscriminator +: bigLeafFields.drop(32))).mkString("{", ",", "}"))
      verifyDeserError(make[BigAdt], (bigLeafDiscriminator +: "\"f00\":0" +: bigLeafFields).mkString("{", ",", "}"),
        """duplicated field "f00", offset: 0x0000001f""")
      verifyDeserError(make[BigAdt], ((bigLeafDiscriminator +: bigLeafFields) :+ bigLeafDiscriminator).mkString("{", ",", "}"),
        """duplicated field "type", offset: 0x00000137""")
      verifyDeserError(make[BigAdt], ((bigLeafDiscriminator +: bigLeafFields) :+ "\"f32\":0").mkString("{", ",", "}"),
        """duplicated field "f32", offset: 0x00000136""")
      verifyDeser(codecOfADTList1, List(AAA(1)), "[{\"\\u0074ype\":\"AAA\",\"a\":1}]")
      verifyDeser(codecOfADTList3, List(AAA(1), BBB(BigInt(1))),
        "[{\"a\":1,\"typ\\u0065\":\"AAA\"},{\"typ\":0,\"types\":0,\"type\":\"BBB\",\"a\":1}]")
    }
    "serialize and deserialize case object ADTs without discriminator" in {
      verifySerDeser(makeWithoutDiscriminator[List[Weapon]], List(Weapon.Axe, Weapon.Sword), """["Axe","Sword"]""")
      verifySerDeser(make[List[Weapon]](CodecMakerConfig.withDiscriminatorFieldName(_root_.scala.None)),
        List(Weapon.Axe, Weapon.Sword), """["Axe","Sword"]""")
    }
    "serialize and deserialize product types without discriminators if their codecs are derived not from the base ADT type" in {
      verifySerDeser(make[AAA], AAA(1), """{"a":1}""")
      verifySerDeser(make[BBB], BBB(BigInt(1)), """{"a":1}""")
      verifySerDeser(make[CCC], CCC(1, "VVV"), """{"a":1,"b":"VVV"}""")
      verifySerDeser(make[DDD.type], DDD, """{}""")

      implicit val codecOfAAA: JsonValueCodec[AAA] =
        make[AAA](CodecMakerConfig.withFieldNameMapper(JsonCodecMaker.EnforcePascalCase))
      implicit val codecOfDDD: JsonValueCodec[DDD.type] = make[DDD.type]

      verifySerDeser(make[List[AdtBase]](CodecMakerConfig.withDiscriminatorFieldName(_root_.scala.None)), List(AAA(1), DDD),
        """[{"AAA":{"A":1}},"DDD"]""")
      verifySerDeser(make[List[AdtBase]](CodecMakerConfig.withDiscriminatorFieldName(_root_.scala.None)
        .withCirceLikeObjectEncoding(true)), List(AAA(1), DDD), """[{"AAA":{"A":1}},{"DDD":{}}]""")
    }
    "serialize and deserialize product types with enforced discriminators even if their codecs are derived not from the base ADT type" in {
      verifySerDeser(make[AAA](CodecMakerConfig.withAlwaysEmitDiscriminator(true)), AAA(1), """{"type":"AAA","a":1}""")
      verifySerDeser(make[BBB](CodecMakerConfig.withAlwaysEmitDiscriminator(true)), BBB(BigInt(1)),
        """{"type":"BBB","a":1}""")
      verifySerDeser(make[CCC](CodecMakerConfig.withAlwaysEmitDiscriminator(true)), CCC(1, "VVV"),
        """{"type":"CCC","a":1,"b":"VVV"}""")
      verifySerDeser(make[DDD.type](CodecMakerConfig.withAlwaysEmitDiscriminator(true)), DDD, """{"type":"DDD"}""")
      val codecOfAAA = make[AAA](CodecMakerConfig.withAlwaysEmitDiscriminator(true).withSkipUnexpectedFields(false))
      verifySerDeser(codecOfAAA, AAA(1), """{"type":"AAA","a":1}""")
      verifyDeser(codecOfAAA, AAA(1), """{"a":1}""")
      verifyDeserError(codecOfAAA, """{"type":"AAA","type":"AAA","a":1}""", """duplicated field "type", offset: 0x00000014""")
      verifySerDeser(make[CCC](CodecMakerConfig.withAlwaysEmitDiscriminator(true).withSkipUnexpectedFields(false)),
        CCC(1, "VVV"), """{"type":"CCC","a":1,"b":"VVV"}""")
      verifySerDeser(make[DDD.type](CodecMakerConfig.withAlwaysEmitDiscriminator(true).withSkipUnexpectedFields(false)),
        DDD, """{"type":"DDD"}""")
    }
    "don't generate codecs for CodecMakerConfig.withDiscriminatorFieldName(_root_.scala.None).withAlwaysEmitDiscriminator(true) compile-time configuration" in {
      assert(intercept[TestFailedException](assertCompiles {
        """sealed trait A
          |
          |case class B(y: Int) extends A
          |
          |JsonCodecMaker.make[B](CodecMakerConfig.withDiscriminatorFieldName(_root_.scala.None).withAlwaysEmitDiscriminator(true))""".stripMargin
      }).getMessage.contains {
        "'discriminatorFieldName' should not be 'None' when 'alwaysEmitDiscriminator' is 'true'"
      })
    }
    "deserialize ADTs with extra fields" in {
      sealed trait Base

      case class A(x: Int) extends Base

      case class B() extends Base

      case object C extends Base

      val baseCodec1: JsonValueCodec[Base] = make
      verifyDeser(baseCodec1, A(1), """{"type":"A","x":1,"extra":"should be ignored"}""")
      verifyDeser(baseCodec1, B(), """{"type":"B","extra":"should be ignored"}""")
      verifyDeser(baseCodec1, C, """{"type":"C","extra":"should be ignored"}""")
      val baseCodec2: JsonValueCodec[Base] = makeWithoutDiscriminator
      verifyDeser(baseCodec2, A(1), """{"A":{"x":1,"extra":"should be ignored"}}""")
      verifyDeser(baseCodec2, B(), """{"B":{"extra":"should be ignored"}}""")
      verifyDeser(baseCodec2, C, """"C"""")
    }
    "serialize and deserialize ADTs with openapi-like formatting" in {
      sealed trait Enum

      object EnumValue1 extends Enum

      object EnumValue2 extends Enum

      verifySerDeser(makeOpenapiLike[Enum], EnumValue1, """{"type":"EnumValue1"}""")
      verifySerDeser(makeOpenapiLike[Enum]("hint"), EnumValue2, """{"hint":"EnumValue2"}""")
      verifyDeser(makeOpenapiLike[Enum]("hint"), EnumValue2, """{"x":1,"hint":"EnumValue2"}""")
      val codec: JsonValueCodec[Enum] = makeOpenapiLike("hint", {
        case "EnumValue1" => "enum_value_1"
        case "EnumValue2" => "enum_value_2"
      })
      verifySerDeser(codec, EnumValue1, """{"hint":"enum_value_1"}""")
      verifyDeser(codec, EnumValue1, """{"x":1,"hint":"enum_value_1"}""")
      verifySerDeser(makeOpenapiLikeWithoutDiscriminator[Enum], EnumValue2, """"EnumValue2"""")
    }
    "serialize and deserialize ADTs with circe-like default formatting" in {
      sealed trait Enum

      object EnumValue extends Enum

      sealed trait Base

      case class AbbA(x: Int = 1, xs: List[Int], oX: Option[Enum]) extends Base

      val baseCodec1: JsonValueCodec[Base] = makeCirceLike
      verifySerDeser(baseCodec1, AbbA(2, List(1, 2, 3), _root_.scala.Some(EnumValue)), """{"AbbA":{"x":2,"xs":[1,2,3],"oX":{"EnumValue":{}}}}""")
      verifySerDeser(baseCodec1, AbbA(1, List(), _root_.scala.None), """{"AbbA":{"x":1,"xs":[],"oX":null}}""")
      val baseCodec2: JsonValueCodec[Base] = makeCirceLikeSnakeCased
      verifySerDeser(baseCodec2, AbbA(2, List(1, 2, 3), _root_.scala.Some(EnumValue)), """{"abb_a":{"x":2,"xs":[1,2,3],"o_x":{"enum_value":{}}}}""")
      verifySerDeser(baseCodec2, AbbA(1, List(), _root_.scala.None), """{"abb_a":{"x":1,"xs":[],"o_x":null}}""")
      verifyDeser(baseCodec1, AbbA(2, List(1, 2), _root_.scala.None), """{"AbbA":{"x":"2.0","xs":[1e0,"2"],"oX":null}}""")
      verifyDeser(baseCodec1, AbbA(2, List(), _root_.scala.None), """{"AbbA":{"x":1,"x":2,"xs":[],"oX":null}}""")
      verifyDeserError(baseCodec1, """{"AbbA":{"xs":[],"oX":null}}""", """missing required field "x", offset: 0x0000001a""")
      verifyDeserError(baseCodec1, """{"AbbA":{"x":1,"oX":null}}""", """missing required field "xs", offset: 0x00000018""")
      verifyDeserError(baseCodec1, """{"AbbA":{"x":1,"xs":null,"oX":null}}""", "expected '[', offset: 0x00000014")
      verifyDeserError(baseCodec2, """{"abb_a":{"x":1,"xs":null,"o_x":null}}""", "expected '[', offset: 0x00000015")

      case class NestedOptions(o: Option[Option[Int]])

      val codecOfNestedOptions: JsonValueCodec[NestedOptions] = makeCirceLike
      verifySerDeser(codecOfNestedOptions, NestedOptions(_root_.scala.Some(_root_.scala.Some(1))), """{"o":1}""")
      verifySer(codecOfNestedOptions, NestedOptions(_root_.scala.Some(_root_.scala.None)), """{"o":null}""")
      verifySer(codecOfNestedOptions, NestedOptions(_root_.scala.None), """{"o":null}""")
      verifyDeser(codecOfNestedOptions, NestedOptions(_root_.scala.None), """{}""")
      verifyDeser(codecOfNestedOptions, NestedOptions(_root_.scala.None), """{"o":null}""")
    }
    "serialize and deserialize ADTs with circe-like encoding for Scala objects" in {
      sealed trait Enum

      object EnumValue1 extends Enum

      object EnumValue2 extends Enum

      val enumCodec: JsonValueCodec[List[Enum]] =
        make(CodecMakerConfig.withDiscriminatorFieldName(_root_.scala.None).withCirceLikeObjectEncoding(true))
      verifySerDeser(enumCodec, List(EnumValue1, EnumValue2), """[{"EnumValue1":{}},{"EnumValue2":{}}]""")
    }
    "don't generate codecs for ADT when circeLikeObjectEncoding is true and discriminatorFieldName is non empty" in {
      assert(intercept[TestFailedException](assertCompiles {
        """sealed trait Enum
          |
          |object EnumValue extends Enum
          |
          |JsonCodecMaker.make[List[Enum]](CodecMakerConfig.withCirceLikeObjectEncoding(true))""".stripMargin
      }).getMessage.contains {
        """'discriminatorFieldName' should be 'None' when 'circeLikeObjectEncoding' is 'true'"""
      })
    }
    "deserialize and throw non-implemented error for serialization with decodingOnly" in {
      val decodingOnlyCodec = make[Int](CodecMakerConfig.withDecodingOnly(true))
      verifyDeser(decodingOnlyCodec, 1, "1")
      verifySerError(decodingOnlyCodec, 1, "1", "an implementation is missing")
    }
    "serialize and throw non-implemented error for deserialization with encodingOnly" in {
      val encodingOnlyCodec = make[Int](CodecMakerConfig.withEncodingOnly(true))
      verifyDeserError(encodingOnlyCodec, "1", "an implementation is missing")
      verifySer(encodingOnlyCodec, 1, "1")
    }
    "don't generate codecs when decodingOnly and encodingOnly are true simultaneously" in {
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[Int](CodecMakerConfig.withDecodingOnly(true).withEncodingOnly(true))""".stripMargin
      }).getMessage.contains {
        """'decodingOnly' and 'encodingOnly' cannot be 'true' simultaneously"""
      })
    }
    "deserialize ADTs when discriminator field was serialized in far away last position and configuration allows to parse it" in {
      val longStr = "W" * 100000
      verifyDeser(codecOfADTList3, List(CCC(2, longStr), CCC(1, "VVV")),
        s"""[{"a":2,"b":"$longStr","type":"CCC"},{"a":1,"type":"CCC","b":"VVV"}]""")
      val longBigInt = BigInt("9" * 20000)
      verifyDeser(codecOfADTList3, List(BBB(longBigInt), BBB(BigInt(1))),
        s"""[{"a":$longBigInt,"type":"BBB"},{"a":1,"type":"BBB"}]""")
    }
    "serialize and deserialize ADTs with leaf types that are not case classes or case objects" in {
      sealed trait X

      class A() extends X {
        override def hashCode(): Int = 1

        override def equals(obj: Any): _root_.scala.Boolean = obj.isInstanceOf[A]

        override def toString: String = "A()"
      }

      object B extends X {
        override def toString: String = "B"
      }

      verifySerDeser(make[List[X]], List(new A(), B), """[{"type":"A"},{"type":"B"}]""")
    }
    "serialize and deserialize ADTs with non abstract sealed base" in {
      sealed class A {
        override def hashCode(): Int = 1

        override def equals(obj: Any): _root_.scala.Boolean = obj.isInstanceOf[A]

        override def toString: String = "A()"
      }

      case class B(n: Int) extends A

      case class C(s: String) extends A

      verifySerDeser(make[List[A]], List(new A(), B(1), C("VVV")),
        """[{"type":"A"},{"type":"B","n":1},{"type":"C","s":"VVV"}]""")
    }
    "serialize and deserialize ADTs using a custom name of the discriminator field" in {
      sealed abstract class Base extends Product with Serializable

      final case class A(b: B) extends Base

      final case class B(c: String) extends Base

      verifySerDeser(make[List[Base]](CodecMakerConfig.withDiscriminatorFieldName(_root_.scala.Some("t")).withSkipUnexpectedFields(false)),
        List(A(B("x")), B("x")), """[{"t":"A","b":{"c":"x"}},{"t":"B","c":"x"}]""")
      verifySerDeser(makeWithRequiredCollectionFieldsAndNameAsDiscriminatorFieldName[List[Base]],
        List(A(B("x")), B("x")), """[{"name":"A","b":{"c":"x"}},{"name":"B","c":"x"}]""")
    }
    "serialize and deserialize ADTs using custom values of the discriminator field" in {
      sealed abstract class Base extends Product with Serializable

      final case class A(b: B) extends Base

      final case class B(c: String) extends Base

      verifySerDeser(make[List[Base]](CodecMakerConfig.withAdtLeafClassNameMapper(x => JsonCodecMaker.simpleClassName(x) match {
        case "A" => "X"
        case "B" => "Y"
      }).withSkipUnexpectedFields(false)),
      List(A(B("x")), B("x")), """[{"type":"X","b":{"c":"x"}},{"type":"Y","c":"x"}]""")
      verifySerDeser(make[List[NestedAdts.Base]](CodecMakerConfig.withAdtLeafClassNameMapper(x => x)),
        List(NestedAdts.Leafs.Leaf(1), NestedAdts.Leafs.LeafObj),
        """[{"type":"com.github.plokhotnyuk.jsoniter_scala.macros.NestedAdts.Leafs.Leaf","a":1},{"type":"com.github.plokhotnyuk.jsoniter_scala.macros.NestedAdts.Leafs.LeafObj"}]""")
      verifySerDeser(make[List[NestedAdts.Base]](CodecMakerConfig.withAdtLeafClassNameMapper { x =>
        x.substring(x.lastIndexOf('.') + 1).toLowerCase
      }), List(NestedAdts.Leafs.Leaf(1), NestedAdts.Leafs.LeafObj), """[{"type":"leaf","a":1},{"type":"leafobj"}]""")
      verifySerDeser(make[List[NestedAdts.Base]](CodecMakerConfig.withAdtLeafClassNameMapper(_.split('.').last)),
        List(NestedAdts.Leafs.Leaf(1), NestedAdts.Leafs.LeafObj), """[{"type":"Leaf","a":1},{"type":"LeafObj"}]""")
    }
    "serialize and deserialize ADTs using custom values of the discriminator field set by the named annotation" in {
      sealed abstract class Base extends Product with Serializable

      @named("X") final case class A(b: B) extends Base

      @named("Y") final case class B(c: String) extends Base

      verifySerDeser(make[List[Base]](CodecMakerConfig.withSkipUnexpectedFields(false)),
        List(A(B("x")), B("x")), """[{"type":"X","b":{"c":"x"}},{"type":"Y","c":"x"}]""")
    }
    "serialize and deserialize ADTs with dots in simple names of leaf classes/objects using a workaround with named annotations" in {
      sealed abstract class Version(val value: String)

      @named("8.10") case object `8.10` extends Version("8.10")

      @named("8.09") case object `8.09` extends Version("8.9")

      verifySerDeser(makeWithoutDiscriminator[List[Version]], List(`8.09`, `8.10`), """["8.09","8.10"]""")
    }
    "serialize and deserialize ADTs using non-ASCII characters for the discriminator field name and it's values" in {
      sealed abstract class База extends Product with Serializable

      case class А(б: Б) extends База

      case class Б(с: String) extends База

      verifySerDeser(make[List[База]](CodecMakerConfig.withDiscriminatorFieldName(_root_.scala.Some("тип")).withSkipUnexpectedFields(false)),
        List(А(Б("x")), Б("x")), """[{"тип":"А","б":{"с":"x"}},{"тип":"Б","с":"x"}]""")
    }
    "serialize and deserialize ADTs with Scala operators in names" in {
      sealed trait TimeZone extends Product with Serializable

      case object `US/Alaska` extends TimeZone

      case object `Europe/Paris` extends TimeZone

      verifySerDeser(make[List[TimeZone]](CodecMakerConfig.withDiscriminatorFieldName(_root_.scala.Some("zoneId"))),
        List(`US/Alaska`, `Europe/Paris`),
        """[{"zoneId":"US/Alaska"},{"zoneId":"Europe/Paris"}]""")
    }
    "serialize and deserialize ADTs with deeply nested hierarchies" in {
      sealed trait Base extends Product with Serializable

      sealed trait Base2 extends Base

      sealed trait Base3 extends Base2

      sealed abstract class Base4 extends Base3

      sealed abstract class Base5 extends Base4

      final case class A(a: Int) extends Base3

      final case class B(b: String) extends Base5

      verifySerDeser(make[List[Base]], List(A(1), B("VVV")), """[{"type":"A","a":1},{"type":"B","b":"VVV"}]""")
    }
    "serialize and deserialize ADTs with leaves that have mixed traits that extends the same base" in {
      sealed trait Base extends Product with Serializable

      sealed trait Base2 extends Base

      final case class A(a: Int) extends Base with Base2

      final case class B(b: String) extends Base with Base2

      verifySerDeser(make[List[Base]], List(A(1), B("VVV")), """[{"type":"A","a":1},{"type":"B","b":"VVV"}]""")
    }
    "serialize and deserialize ADTs with leaves that have a mixed trait hierarchy that makes a diamond" in {
      sealed trait Base extends Product with Serializable

      sealed trait Base1 extends Base

      sealed trait Base2 extends Base

      final case class A(a: Int) extends Base1 with Base2

      final case class B(b: String) extends Base1 with Base2

      verifySerDeser(make[List[Base]], List(A(1), B("VVV")), """[{"type":"A","a":1},{"type":"B","b":"VVV"}]""")
    }
    "serialize and deserialize ADT hierarchy with a custom codec that handles different dicriminator field names" in {
      sealed trait T

      sealed trait T1 extends T

      object T1 {
        case object T11 extends T1

        implicit val codec: JsonValueCodec[T1] =
          make(CodecMakerConfig.withDiscriminatorFieldName(_root_.scala.Some("discriminator1")))
      }

      sealed trait T2 extends T

      object T2 {
        case object T22 extends T2

        implicit val codec: JsonValueCodec[T2] =
          make(CodecMakerConfig.withDiscriminatorFieldName(_root_.scala.Some("discriminator2")))
      }

      implicit val codecOfT: JsonValueCodec[T] = new JsonValueCodec[T] {
        override def decodeValue(in: JsonReader, default: T): T = {
          in.setMark()
          if (in.isNextToken('{')) {
            if (in.skipToKey("discriminator1")) {
              in.rollbackToMark()
              T1.codec.decodeValue(in, T1.codec.nullValue)
            } else {
              in.rollbackToMark()
              T2.codec.decodeValue(in, T2.codec.nullValue)
            }
          } else {
            in.resetMark()
            in.readNullOrTokenError(default, '{')
          }
        }

        override def encodeValue(x: T, out: JsonWriter): _root_.scala.Unit = x match {
          case t1: T1 => T1.codec.encodeValue(t1, out)
          case t2: T2 => T2.codec.encodeValue(t2, out)
        }

        override def nullValue: T = null.asInstanceOf[T]
      }

      verifySerDeser(make[List[T]], List(T1.T11, T2.T22), """[{"discriminator1":"T11"},{"discriminator2":"T22"}]""")
    }
    "deserialize ADTs with a custom handler of unknown type" in {
      def adtCodecWithUnknownKindHandler[A](knownKinds: Set[String], codec: JsonValueCodec[A],
                                            handler: String => A): JsonValueCodec[A] =
        new JsonValueCodec[A] {
          override def decodeValue(in: JsonReader, default: A): A = {
            in.setMark()
            if (in.isNextToken('{')) {
              in.skipToKey("kind")
              val kind = in.readString(null)
              in.rollbackToMark()
              if (knownKinds(kind)) codec.decodeValue(in, default)
              else {
                in.skip()
                handler(kind)
              }
            } else {
              in.resetMark()
              in.readNullOrTokenError(default, '{')
            }
          }

          override def encodeValue(x: A, out: JsonWriter): _root_.scala.Unit = codec.encodeValue(x, out)

          override def nullValue: A = null.asInstanceOf[A]
        }

      object Schema {
        sealed trait Event {
          def kind: String
        }

        case class CreateEvent() extends Event {
          override def kind: String = "CreateEvent"
        }

        case class DeleteEvent() extends Event {
          override def kind: String = "DeleteEvent"
        }

        case class UnknownEvent(unknownKind: String) extends Event {
          override def kind: String = unknownKind
        }

        implicit val codec: JsonValueCodec[Event] = adtCodecWithUnknownKindHandler(
          Set("CreateEvent", "DeleteEvent"),
          make[Event](CodecMakerConfig.withDiscriminatorFieldName(_root_.scala.Some("kind"))),
          UnknownEvent.apply)
      }

      verifyDeser(make[List[Schema.Event]],
        List(Schema.CreateEvent(), Schema.DeleteEvent(), Schema.UnknownEvent("UpdateEvent")),
        """[{"kind":"CreateEvent"},{"kind":"DeleteEvent"},{"kind":"UpdateEvent"}]""")
    }
    "serialize and deserialize case class that have a field named as discriminator" in {
      case class Foo(hint: String)

      verifySerDeser(make[Foo](CodecMakerConfig.withDiscriminatorFieldName(_root_.scala.Some("hint"))),
        Foo("a"), """{"hint":"a"}""")
    }
    "deserialize in case of duplicated discriminator field when checking for field duplication is disabled" in {
      verifyDeser(make[List[AdtBase]](CodecMakerConfig.withCheckFieldDuplication(false)),
        List(AAA(1)), """[{"type":"AAA","a":1,"type":"XXX"}]""")
    }
    "throw parse exception in case of duplicated discriminator field" in {
      verifyDeserError(codecOfADTList1, """[{"type":"AAA","a":1,"type":"AAA"}]""",
        """duplicated field "type", offset: 0x0000001b""")
    }
    "throw parse exception in case of missing discriminator field" in {
      verifyDeserError(codecOfADTList1, """[{"a":1}]""", """expected key: "type", offset: 0x00000005""")
      verifyDeserError(codecOfADTList1, """[{"typ":"AAA","a":1}]""", """expected key: "type", offset: 0x00000007""")
      verifyDeserError(codecOfADTList1, """[{"typex":"AAA","a":1}]""", """expected key: "type", offset: 0x00000009""")
      verifyDeserError(codecOfADTList1, """[{"tYpe":"AAA","a":1}]""", """expected key: "type", offset: 0x00000008""")
      verifyDeserError(codecOfADTList3, """[{"a":1}]""", """missing required field "type", offset: 0x00000007""")
      verifyDeserError(codecOfADTList3, """[{"a":1,"typex":2}]""", """missing required field "type", offset: 0x00000011""")
    }
    "throw parse exception in case of illegal value or position of discriminator field" in {
      verifyDeserError(codecOfADTList1, """[{"a":1,"type":"aaa"}]""", """expected key: "type", offset: 0x00000005""")
      verifyDeserError(codecOfADTList3, """[{"a":1,"type":"aaa"}]""",
        """illegal value of discriminator field "type", offset: 0x00000013""")
      verifyDeserError(codecOfADTList3, """[{"a":1,"type":123}]""", """expected '"', offset: 0x0000000f""")
    }
    "throw parse exception in case of illegal or missing discriminator" in {
      verifyDeserError(codecOfADTList2, """[null]""", """expected '"' or '{', offset: 0x00000001""")
      verifyDeserError(codecOfADTList2, """[true]""", """expected '"' or '{', offset: 0x00000001""")
      verifyDeserError(codecOfADTList2, """[{{"a":1}}]""", """expected '"', offset: 0x00000002""")
      verifyDeserError(codecOfADTList2, """[{"aaa":{"a":1}}]""", """illegal discriminator, offset: 0x00000007""")
    }
    "serialize and deserialize ADTs with many leaf classes using hash code switch for discriminator values" in {
      sealed trait Many extends Product with Serializable

      case object Aa extends Many // "Aa", "BB", and "C#" have the same hash code

      case object BB extends Many

      case object M3 extends Many

      case object M4 extends Many

      case object M5 extends Many

      case object M6 extends Many

      case object M7 extends Many

      case object M8 extends Many

      case object M9 extends Many

      case class C1(x: Int) extends Many

      case class C2(x: Int) extends Many

      val codecOfManyList1 = make[List[Many]]
      val codecOfManyList2 = make[List[Many]](CodecMakerConfig.withRequireDiscriminatorFirst(false))
      val codecOfManyList3 = make[List[Many]](CodecMakerConfig.withDiscriminatorFieldName(_root_.scala.None))
      val codecOfManyList4 = make[List[Many]](CodecMakerConfig.withDiscriminatorFieldName(_root_.scala.None)
        .withCirceLikeObjectEncoding(true))
      val manyList = List(Aa, BB, M3, M4, M5, M6, M7, M8, M9, C1(1), C2(2))
      verifySerDeser(codecOfManyList1, manyList,
        """[{"type":"Aa"},{"type":"BB"},{"type":"M3"},{"type":"M4"},{"type":"M5"},{"type":"M6"},{"type":"M7"},{"type":"M8"},{"type":"M9"},{"type":"C1","x":1},{"type":"C2","x":2}]""")
      verifyDeser(codecOfManyList2, manyList,
        """[{"type":"Aa"},{"type":"BB"},{"type":"M3"},{"type":"M4"},{"type":"M5"},{"type":"M6"},{"type":"M7"},{"type":"M8"},{"type":"M9"},{"x":1,"type":"C1"},{"x":2,"type":"C2"}]""")
      verifySerDeser(codecOfManyList3, manyList,
        """["Aa","BB","M3","M4","M5","M6","M7","M8","M9",{"C1":{"x":1}},{"C2":{"x":2}}]""")
      verifySerDeser(codecOfManyList4, manyList,
        """[{"Aa":{}},{"BB":{}},{"M3":{}},{"M4":{}},{"M5":{}},{"M6":{}},{"M7":{}},{"M8":{}},{"M9":{}},{"C1":{"x":1}},{"C2":{"x":2}}]""")
      verifyDeserError(codecOfManyList1, """[{"type":"C#"}]""",
        """illegal value of discriminator field "type", offset: 0x0000000c""")
      verifyDeserError(codecOfManyList1, """[{"type":"XX"}]""",
        """illegal value of discriminator field "type", offset: 0x0000000c""")
      verifyDeserError(codecOfManyList2, """[{"x":1,"type":"C#"}]""",
        """illegal value of discriminator field "type", offset: 0x00000012""")
      verifyDeserError(codecOfManyList2, """[{"x":1,"type":"XX"}]""",
        """illegal value of discriminator field "type", offset: 0x00000012""")
      verifyDeserError(codecOfManyList3, """["C#"]""", """illegal discriminator, offset: 0x00000004""")
      verifyDeserError(codecOfManyList3, """["XX"]""", """illegal discriminator, offset: 0x00000004""")
      verifyDeserError(codecOfManyList4, """[{"C#":{}}]""", """illegal discriminator, offset: 0x00000006""")
      verifyDeserError(codecOfManyList4, """[{"XX":{}}]""", """illegal discriminator, offset: 0x00000006""")
      verifyDeserError(codecOfManyList4, """[{"Aa":{},"x":1}]""", """expected '}' or ',', offset: 0x00000009""")
    }
    "throw exception in attempt to serialize null values for ADTs" in {
      verifySerError[List[AdtBase]](codecOfADTList1, List[AdtBase](null), "", null, WriterConfig)
      verifySerError[List[AdtBase]](codecOfADTList2, List[AdtBase](null), "", null, WriterConfig)
      verifySerError[List[AdtBase]](codecOfADTList3, List[AdtBase](null), "", null, WriterConfig)
    }
    "don't generate codecs for non sealed traits or abstract classes as an ADT base" in {
      assert(intercept[TestFailedException](assertCompiles {
        """trait X1799
          |
          |case class A1799(i: Int) extends X1799
          |
          |case object B1799 extends X1799
          |
          |JsonCodecMaker.make[X1799]""".stripMargin
      }).getMessage.contains {
        """Only sealed traits or abstract classes are supported as an ADT base. Please consider sealing the 'X1799' or
          |provide a custom implicitly accessible codec for it.""".stripMargin.replace('\n', ' ')
      })
      assert(intercept[TestFailedException](assertCompiles {
        """abstract class X
          |
          |case class A(i: Int) extends X
          |
          |case object B extends X
          |
          |JsonCodecMaker.make[X]""".stripMargin
      }).getMessage.contains {
        """Only sealed traits or abstract classes are supported as an ADT base. Please consider sealing the 'X' or
          |provide a custom implicitly accessible codec for it.""".stripMargin.replace('\n', ' ')
      })
    }
    "don't generate codecs for ADTs that have intermediate non-sealed traits or abstract classes" in {
      assert(intercept[TestFailedException](assertCompiles {
        """sealed trait X
          |
          |sealed abstract class AX extends X
          |
          |abstract class BX extends X
          |
          |case class A(i: Int) extends AX
          |
          |case object B extends BX
          |
          |JsonCodecMaker.make[X]""".stripMargin
      }).getMessage.contains {
        """Only sealed intermediate traits or abstract classes are supported. Please consider using of them for ADT
          |with base 'X' or provide a custom implicitly accessible codec for the ADT base.""".stripMargin.replace('\n', ' ')
      })
      assert(intercept[TestFailedException](assertCompiles {
        """sealed trait X
          |
          |sealed trait AX extends X
          |
          |trait BX extends X
          |
          |case class A(i: Int) extends AX
          |
          |case object B extends BX
          |
          |JsonCodecMaker.make[X]""".stripMargin
      }).getMessage.contains {
        """Only sealed intermediate traits or abstract classes are supported. Please consider using of them for ADT
          |with base 'X' or provide a custom implicitly accessible codec for the ADT base.""".stripMargin.replace('\n', ' ')
      })
    }
    "don't generate codecs for ADT bases without leaf classes" in {
      assert(intercept[TestFailedException](assertCompiles {
        """sealed trait X1859 extends Product with Serializable
          |
          |JsonCodecMaker.make[X1859]""".stripMargin
      }).getMessage.contains {
        """Cannot find leaf classes for ADT base 'X1859'. Please add them or provide a custom implicitly
          |accessible codec for the ADT base.""".stripMargin.replace('\n', ' ')
      })
      assert(intercept[TestFailedException](assertCompiles {
        """sealed abstract class X extends Product with Serializable
          |
          |JsonCodecMaker.make[X]""".stripMargin
      }).getMessage.contains {
        """Cannot find leaf classes for ADT base 'X'. Please add them or provide a custom implicitly
          |accessible codec for the ADT base.""".stripMargin.replace('\n', ' ')
      })
    }
    "don't generate codecs for case objects which are mapped to the same discriminator value" in {
      assert(intercept[TestFailedException](assertCompiles {
        """sealed trait X extends Product with Serializable
          |
          |case object A extends X
          |
          |case object B extends X
          |
          |JsonCodecMaker.make[X](CodecMakerConfig.withAdtLeafClassNameMapper(_ => "Z"))""".stripMargin
      }).getMessage.contains {
        """Duplicated discriminator defined for ADT base 'X': 'Z'. Values for leaf classes of ADT that are returned by
          |the 'com.github.plokhotnyuk.jsoniter_scala.macros.CodecMakerConfig.adtLeafClassNameMapper' function
          |should be unique.""".stripMargin.replace('\n', ' ')
      })
      assert(intercept[TestFailedException](assertCompiles {
        """sealed trait Data extends Product with Serializable
          |
          |case class Data1(i: Int, s: String) extends Data
          |
          |case object Data1 extends Data
          |
          |val c = make[Data]""".stripMargin
      }).getMessage.contains {
        """Duplicated discriminator defined for ADT base 'Data': 'Data1'. Values for leaf classes of ADT that are
          |returned by the 'com.github.plokhotnyuk.jsoniter_scala.macros.CodecMakerConfig.adtLeafClassNameMapper'
          |function should be unique.""".stripMargin.replace('\n', ' ')
      })
    }
    "don't generate codecs for case classes with fields that the same name as discriminator name" in {
      val expectedError =
        """Duplicated JSON key(s) defined for 'A': 'x'. Keys are derived from field names of the class that are mapped
          |by the 'com.github.plokhotnyuk.jsoniter_scala.macros.CodecMakerConfig.fieldNameMapper' function or can be
          |overridden by 'com.github.plokhotnyuk.jsoniter_scala.macros.named' annotation(s). Result keys should be
          |unique and should not match with a key for the discriminator field that is specified by the
          |'com.github.plokhotnyuk.jsoniter_scala.macros.CodecMakerConfig.discriminatorFieldName' option.""".stripMargin.replace('\n', ' ')
      assert(intercept[TestFailedException](assertCompiles {
        """sealed trait DuplicatedJsonName extends Product with Serializable
          |
          |case class A(x: Int) extends DuplicatedJsonName
          |
          |JsonCodecMaker.make[DuplicatedJsonName](CodecMakerConfig.withDiscriminatorFieldName(_root_.scala.Some("x")))""".stripMargin
      }).getMessage.contains(expectedError))
      assert(intercept[TestFailedException](assertCompiles {
        """sealed trait DuplicatedJsonName extends Product with Serializable
          |
          |case class A(x: Int) extends DuplicatedJsonName
          |
          |JsonCodecMaker.make[DuplicatedJsonName](CodecMakerConfig.withDiscriminatorFieldName(_root_.scala.Some("x")).withEncodingOnly(true))""".stripMargin
      }).getMessage.contains(expectedError))
      assert(intercept[TestFailedException](assertCompiles {
        """sealed trait DuplicatedJsonName extends Product with Serializable
          |
          |case class A(x: Int) extends DuplicatedJsonName
          |
          |JsonCodecMaker.make[A](CodecMakerConfig.withDiscriminatorFieldName(_root_.scala.Some("x")).withAlwaysEmitDiscriminator(true))""".stripMargin
      }).getMessage.contains(expectedError))
      assert(intercept[TestFailedException](assertCompiles {
        """sealed trait DuplicatedJsonName extends Product with Serializable
          |
          |case class A(x: Int) extends DuplicatedJsonName
          |
          |JsonCodecMaker.make[A](CodecMakerConfig.withDiscriminatorFieldName(_root_.scala.Some("x")).withAlwaysEmitDiscriminator(true).withEncodingOnly(true))""".stripMargin
      }).getMessage.contains(expectedError))
    }
    "serialize and deserialize ADTs with self-recursive (aka F-bounded) types without discriminators" in {
      case class Basket[T <: Fruit[T]](fruits: List[T])

      val oneFruit: Basket[Apple] = Basket(List(Apple("golden")))
      val twoFruits: Basket[Apple] = oneFruit.copy(fruits = oneFruit.fruits :+ Apple("red"))
      val message = intercept[TestFailedException](assertCompiles {
        """oneFruit.copy(fruits = oneFruit.fruits :+ Orange(0))"""
      }).getMessage
      if (ScalaVersionCheck.isScala2) {
        assert(message.contains("inferred type arguments [com.github.plokhotnyuk.jsoniter_scala.macros.Fruit[_ >: com.github.plokhotnyuk.jsoniter_scala.macros.Apple with com.github.plokhotnyuk.jsoniter_scala.macros.Orange <: com.github.plokhotnyuk.jsoniter_scala.macros.Fruit[_ >: com.github.plokhotnyuk.jsoniter_scala.macros.Apple with com.github.plokhotnyuk.jsoniter_scala.macros.Orange <: Product with Serializable]]] do not conform to method copy's type parameter bounds [T <: com.github.plokhotnyuk.jsoniter_scala.macros.Fruit[T]]") ||
          message.contains("inferred type arguments [com.github.plokhotnyuk.jsoniter_scala.macros.Fruit[_ >: com.github.plokhotnyuk.jsoniter_scala.macros.Apple with com.github.plokhotnyuk.jsoniter_scala.macros.Orange <: com.github.plokhotnyuk.jsoniter_scala.macros.Fruit[_ >: com.github.plokhotnyuk.jsoniter_scala.macros.Apple with com.github.plokhotnyuk.jsoniter_scala.macros.Orange <: Product with java.io.Serializable]]] do not conform to method copy's type parameter bounds [T <: com.github.plokhotnyuk.jsoniter_scala.macros.Fruit[T]]"))
      } else {
        assert(message.contains("Found:    com.github.plokhotnyuk.jsoniter_scala.macros.Orange\nRequired: com.github.plokhotnyuk.jsoniter_scala.macros.Apple"))
      }
      verifySerDeser(make[Basket[Apple]], twoFruits, """{"fruits":[{"family":"golden"},{"family":"red"}]}""")
      verifySerDeser(make[Basket[Orange]], Basket(List(Orange(1), Orange(2))),
        """{"fruits":[{"color":1},{"color":2}]}""")
    }
    "serialize and deserialize dependent codecs which use implicit val" in {
      implicit val intCodec: JsonValueCodec[Int] = make(CodecMakerConfig.withIsStringified(true))
      verifySerDeser(make[List[Int]], List(1, 2), """["1","2"]""")
    }
    "serialize and deserialize dependent codecs which use implicit lazy val to don't depend on order of definition" in {
      verifySerDeser(make[List[Int]], List(1, 2), """["1","2"]""")
      implicit lazy val intCodec: JsonValueCodec[Int] = make(CodecMakerConfig.withIsStringified(true))
    }
    "serialize and deserialize case classes with Java time types" in {
      case class JavaTimeTypes(
        dow: DayOfWeek,
        d: Duration,
        i: Instant,
        ld: LocalDate,
        ldt: LocalDateTime,
        lt: LocalTime,
        m: Month,
        md: MonthDay,
        odt: OffsetDateTime,
        ot: OffsetTime,
        p: Period,
        y: Year,
        ym: YearMonth,
        zdt: ZonedDateTime,
        zi: ZoneId,
        zo: ZoneOffset)

      verifySerDeser(make[JavaTimeTypes],
        obj = JavaTimeTypes(
          dow = DayOfWeek.FRIDAY,
          d = Duration.parse("PT10H30M"),
          i = Instant.parse("2007-12-03T10:15:30.001Z"),
          ld = LocalDate.parse("2007-12-03"),
          ldt = LocalDateTime.parse("2007-12-03T10:15:30"),
          lt = LocalTime.parse("10:15:30"),
          m = Month.APRIL,
          md = MonthDay.parse("--12-03"),
          odt = OffsetDateTime.parse("2007-12-03T10:15:30+01:00"),
          ot = OffsetTime.parse("10:15:30+01:00"),
          p = Period.parse("P1Y2M25D"),
          y = Year.parse("2007"),
          ym = YearMonth.parse("2007-12"),
          zdt = ZonedDateTime.parse("2007-12-03T10:15:30+01:00[Europe/Paris]"),
          zi = ZoneId.of("Europe/Paris"),
          zo = ZoneOffset.of("+01:00")),
        json =
          """{"dow":"FRIDAY","d":"PT10H30M","i":"2007-12-03T10:15:30.001Z","ld":"2007-12-03","ldt":"2007-12-03T10:15:30",""" +
          """"lt":"10:15:30","m":"APRIL","md":"--12-03","odt":"2007-12-03T10:15:30+01:00","ot":"10:15:30+01:00",""" +
          """"p":"P1Y2M25D","y":"2007","ym":"2007-12","zdt":"2007-12-03T10:15:30+01:00[Europe/Paris]",""" +
          """"zi":"Europe/Paris","zo":"+01:00"}""")
    }
    "serialize and deserialize top-level Java time types" in {
      verifySerDeser(make[DayOfWeek], DayOfWeek.FRIDAY, """"FRIDAY"""")
      verifySerDeser(make[Duration], Duration.parse("PT10H30M"), """"PT10H30M"""")
      verifySerDeser(make[Instant],
        Instant.parse("2007-12-03T10:15:30.001Z"), """"2007-12-03T10:15:30.001Z"""")
      verifySerDeser(make[LocalDate], LocalDate.parse("2007-12-03"), """"2007-12-03"""")
      verifySerDeser(make[LocalDateTime],
        LocalDateTime.parse("2007-12-03T10:15:30"), """"2007-12-03T10:15:30"""")
      verifySerDeser(make[LocalTime], LocalTime.parse("10:15:30"), """"10:15:30"""")
      verifySerDeser(make[Month], Month.APRIL, """"APRIL"""")
      verifySerDeser(make[MonthDay], MonthDay.parse("--12-03"), """"--12-03"""")
      verifySerDeser(make[OffsetDateTime],
        OffsetDateTime.parse("2007-12-03T10:15:30+01:00"), """"2007-12-03T10:15:30+01:00"""")
      verifySerDeser(make[OffsetTime], OffsetTime.parse("10:15:30+01:00"), """"10:15:30+01:00"""")
      verifySerDeser(make[Period], Period.parse("P1Y2M25D"), """"P1Y2M25D"""")
      verifySerDeser(make[Year], Year.parse("2007"), """"2007"""")
      verifySerDeser(make[YearMonth], YearMonth.parse("2007-12"), """"2007-12"""")
      verifySerDeser(make[ZonedDateTime],
        ZonedDateTime.parse("2007-12-03T10:15:30+01:00[Europe/Paris]"), """"2007-12-03T10:15:30+01:00[Europe/Paris]"""")
      verifySerDeser(make[ZoneId], ZoneId.of("Europe/Paris"), """"Europe/Paris"""")
      verifySerDeser(make[ZoneOffset], ZoneOffset.of("+01:00"), """"+01:00"""")
    }
    "serialize and deserialize Java time types as key in maps" in {
      verifySerDeser(make[Map[DayOfWeek, Int]],
        Map(DayOfWeek.FRIDAY -> 0), """{"FRIDAY":0}""")
      verifySerDeser(make[Map[Duration, Int]],
        Map(Duration.parse("PT10H30M") -> 0), """{"PT10H30M":0}""")
      verifySerDeser(make[Map[Instant, Int]],
        Map(Instant.parse("2007-12-03T10:15:30.001Z") -> 0), """{"2007-12-03T10:15:30.001Z":0}""")
      verifySerDeser(make[Map[LocalDate, Int]],
        Map(LocalDate.parse("2007-12-03") -> 0), """{"2007-12-03":0}""")
      verifySerDeser(make[Map[LocalDateTime, Int]],
        Map(LocalDateTime.parse("2007-12-03T10:15:30") -> 0), """{"2007-12-03T10:15:30":0}""")
      verifySerDeser(make[Map[LocalTime, Int]],
        Map(LocalTime.parse("10:15:30") -> 0), """{"10:15:30":0}""")
      verifySerDeser(make[Map[Month, Int]],
        Map(Month.APRIL -> 0), """{"APRIL":0}""")
      verifySerDeser(make[Map[MonthDay, Int]],
        Map(MonthDay.parse("--12-03") -> 0), """{"--12-03":0}""")
      verifySerDeser(make[Map[OffsetDateTime, Int]],
        Map(OffsetDateTime.parse("2007-12-03T10:15:30+01:00") -> 0), """{"2007-12-03T10:15:30+01:00":0}""")
      verifySerDeser(make[Map[OffsetTime, Int]],
        Map(OffsetTime.parse("10:15:30+01:00") -> 0), """{"10:15:30+01:00":0}""")
      verifySerDeser(make[Map[Period, Int]], Map(Period.parse("P1Y2M25D") -> 0), """{"P1Y2M25D":0}""")
      verifySerDeser(make[Map[Year, Int]], Map(Year.parse("2007") -> 0), """{"2007":0}""")
      verifySerDeser(make[Map[YearMonth, Int]],
        Map(YearMonth.parse("2007-12") -> 0), """{"2007-12":0}""")
      verifySerDeser(make[Map[ZonedDateTime, Int]],
        Map(ZonedDateTime.parse("2007-12-03T10:15:30+01:00[Europe/Paris]") -> 0),
        """{"2007-12-03T10:15:30+01:00[Europe/Paris]":0}""")
      verifySerDeser(make[Map[ZoneId, Int]],
        Map(ZoneId.of("Europe/Paris") -> 0), """{"Europe/Paris":0}""")
      verifySerDeser(make[Map[ZoneOffset, Int]],
        Map(ZoneOffset.of("+01:00") -> 0), """{"+01:00":0}""")
    }
    "serialize and deserialize case class with aliased typed methods" in {
      type I = Int
      type S = String
      type L = List[I]
      type M = Map[I, S]

      case class TypeAliases(i: I, s: S, l: L, m: M)

      verifySerDeser(make[TypeAliases], TypeAliases(1, "VVV", List(1, 2, 3), Map(1 -> "VVV")),
        """{"i":1,"s":"VVV","l":[1,2,3],"m":{"1":"VVV"}}""")
    }
    "serialize and deserialize collection with aliased type arguments" in {
      type I = Int
      type S = String

      verifySerDeser(make[Map[I, S]], Map(1 -> "VVV"), """{"1":"VVV"}""")
    }
    "serialize and deserialize top-level aliased types" in {
      type I = Int
      type L = List[I]

      verifySerDeser(make[L], List(1, 2, 3), "[1,2,3]")
    }
    "serialize and deserialize first-order types" in {
      verifySerDeser(make[Array[Id[String]]], _root_.scala.Array[Id[String]](Id("1"), Id("2")),
        """["1","2"]""")
      verifySerDeser(make[Either[Int, String]](CodecMakerConfig.withFieldNameMapper {
        case "b" => "value"
        case "a" => "value"
      }), Right("VVV"), """{"type":"Right","value":"VVV"}""")

      case class FirstOrderType[A, B](a: A, b: B, oa: Option[A], bs: List[B])

      verifySerDeser(make[FirstOrderType[Int, String]],
        FirstOrderType[Int, String](1, "VVV", _root_.scala.Some(1), List("WWW")),
        """{"a":1,"b":"VVV","oa":1,"bs":["WWW"]}""")
      verifySerDeser(make[FirstOrderType[Id[Int], Id[String]]],
        FirstOrderType[Id[Int], Id[String]](Id[Int](1), Id[String]("VVV"), _root_.scala.Some(Id[Int](2)), List(Id[String]("WWW"))),
        """{"a":1,"b":"VVV","oa":2,"bs":["WWW"]}""")
    }
    "don't generate codecs for first-order types that are specified using 'Any' type parameter" in {
      assert(intercept[TestFailedException](assertCompiles {
        """case class FirstOrder[A](a: A)
          |
          |JsonCodecMaker.make[FirstOrder[_]]""".stripMargin
      }).getMessage.contains {
        if (ScalaVersionCheck.isScala2) {
          """Only sealed traits or abstract classes are supported as an ADT base. Please consider sealing the 'Any' or
            |provide a custom implicitly accessible codec for it.""".stripMargin.replace('\n', ' ')
        } else {
          """Type bounds are not supported for type 'FirstOrder[_ >: scala.Nothing <: scala.Any]' with field type
            |for a '_ >: scala.Nothing <: scala.Any'""".stripMargin.replace('\n', ' ')
        }
      })
    }
    "serialize and deserialize arrays of generic types" in {
      sealed trait GADT[A] extends Product with Serializable

      case object Foo extends GADT[_root_.scala.Boolean]

      case object Bar extends GADT[_root_.scala.Unit]

      case object Baz extends GADT[Int]

      case object Qux extends GADT[String]

      verifySerDeser(makeWithoutDiscriminator[Array[GADT[?]]],
        _root_.scala.Array[GADT[_]](Foo, Bar, Baz, Qux), """["Foo","Bar","Baz","Qux"]""")
      verifySerDeser(make[Array[GADT[?]]](CodecMakerConfig.withDiscriminatorFieldName(_root_.scala.None)),
        _root_.scala.Array[GADT[_]](Foo, Bar, Baz, Qux), """["Foo","Bar","Baz","Qux"]""")
      verifySerDeser(make[Array[GADT2[?]]],
        _root_.scala.Array[GADT2[_]](GADT2.Exists("WWW"), GADT2.ReadBytes("QQQ"), GADT2.CopyOver("AAA".getBytes.toSeq, "OOO")),
        """[{"type":"Exists","path":"WWW"},{"type":"ReadBytes","path":"QQQ"},{"type":"CopyOver","src":[65,65,65],"path":"OOO"}]""")

      sealed trait Pair[A, B]

      case class Same[A](a: A) extends Pair[A, A]

      verifySerDeser(make[Array[Pair[Int, Int]]], _root_.scala.Array[Pair[Int, Int]](Same(1)), """[{"type":"Same","a":1}]""")
    }
    "serialize and deserialize ADTs with leaf classes and objects defined in companions nested in classes" in {
      val nested = new NestedGADTs
      val obj = _root_.scala.Array[nested.GADT[_]](nested.GADT.ReadBytes(nested.GADT.Path("QQQ")),
        nested.GADT.CopyOver("AAA".getBytes.toSeq), nested.GADT.Exit)
      val json = """[{"type":"ReadBytes","path":{"value":"QQQ"}},{"type":"CopyOver","src":[65,65,65]},{"type":"Exit"}]"""
      verifySerDeser(nested.codec, obj, json)
      verifySerDeser(make[Array[nested.GADT[?]]], obj, json)
    }
    "serialize and deserialize ADTs with leaf classes and objects defined in companions inherited from traits" in {
      val obj = List[InheritedAdts.Base](InheritedAdts.Base.Nested.A(), InheritedAdts.Base.Nested.B,
        InheritedAdts.C("VVV"), InheritedAdts.D)
      verifySerDeser(InheritedAdts.codec, obj, """[{"type":"A"},{"type":"B"},{"type":"C","s":"VVV"},{"type":"D"}]""")
      verifySerDeser(makeWithoutDiscriminator[List[InheritedAdts.Base]], obj, """[{"A":{}},"B",{"C":{"s":"VVV"}},"D"]""")
    }
    "serialize and deserialize ADTs with leaf classes and objects defined in companions nested in methods" in {
      sealed trait Base extends Product with Serializable

      object Base {
        case class A(i: Int = 1) extends Base

        case object B extends Base
      }

      verifySerDeser(make[List[Base]], List(Base.A(), Base.B), """[{"type":"A"},{"type":"B"}]""")
    }
    "serialize and deserialize higher-kinded types" in {
      sealed trait Foo[A[_]] extends Product with Serializable

      case class Bar[A[_]](a: A[Int]) extends Foo[A]

      case class Baz[A[_]](a: A[String]) extends Foo[A]

      val codecOfFooForOption = make[Foo[Option]]
      verifySerDeser(codecOfFooForOption, Bar[Option](_root_.scala.Some(1)), """{"type":"Bar","a":1}""")
      verifySerDeser(codecOfFooForOption, Baz[Option](_root_.scala.Some("VVV")), """{"type":"Baz","a":"VVV"}""")
    }
    "serialize and deserialize generic ADT with free type parameters for cases" in {
      sealed trait GADT[A] extends Product with Serializable

      case class FixedType(value: Int) extends GADT[Int]

      case class VarType[B](value: B)  extends GADT[B]

      verifySerDeser(make[List[GADT[Int]]], List(FixedType(100), VarType(200)),
        """[{"type":"FixedType","value":100},{"type":"VarType","value":200}]""")
    }
    "serialize and deserialize recursive higher-kinded types" in {
      case class HigherKindedType[F[_]](f: F[Int], fs: F[HigherKindedType[F]])

      verifySerDeser(JsonCodecMaker.make[HigherKindedType[Option]](CodecMakerConfig.withAllowRecursiveTypes(true)),
        HigherKindedType[Option](_root_.scala.Some(1), _root_.scala.Some(HigherKindedType[Option](_root_.scala.Some(2), _root_.scala.None))),
        """{"f":1,"fs":{"f":2}}""")
      verifySerDeser(JsonCodecMaker.make[HigherKindedType[Seq]](CodecMakerConfig.withAllowRecursiveTypes(true)),
        HigherKindedType[Seq](Seq(1, 2, 3), Seq(HigherKindedType[Seq](Seq(4, 5, 6), Seq()))),
        """{"f":[1,2,3],"fs":[{"f":[4,5,6]}]}""")
    }
    "serialize and deserialize case classes with an auxiliary constructor using primary one" in {
      case class AuxiliaryConstructor(i: Int, s: String = "") {
        def this(s: String) = this(0, s)
      }

      val codecOfAuxiliaryConstructor = make[AuxiliaryConstructor]
      verifySerDeser(codecOfAuxiliaryConstructor, new AuxiliaryConstructor("VVV"),"""{"i":0,"s":"VVV"}""")
      verifySerDeser(codecOfAuxiliaryConstructor, AuxiliaryConstructor(1),"""{"i":1}""")
    }
    "serialize and deserialize case classes with private primary constructor if it can be accessed" in {
      object PrivatePrimaryConstructor {
        implicit val codec: JsonValueCodec[PrivatePrimaryConstructor] = make

        def apply(s: String) = new PrivatePrimaryConstructor(s)
      }

      case class PrivatePrimaryConstructor private(i: Int) {
        def this(s: String) = this(s.toInt)
      }

      verifySerDeser(PrivatePrimaryConstructor.codec, PrivatePrimaryConstructor("1"), """{"i":1}""")
    }
    "don't generate codecs for classes without a primary constructor" in {
      assert(intercept[TestFailedException](assertCompiles {
        "JsonCodecMaker.make[_root_.scala.concurrent.duration.Duration]"
      }).getMessage.contains {
        if (ScalaVersionCheck.isScala2) "Cannot find a primary constructor for 'Infinite.this.<local child>'"
        else "Local child symbols are not supported"
      })
    }
    "generate codecs for case classes with multiple parameter lists in a primary constructor without default values" in {
      case class MultiListOfArgs(i: Int)(val l: Long)(var s: String)

      verifySerDeser(make[MultiListOfArgs], new MultiListOfArgs(1)(2)("VVV"), """{"i":1,"l":2,"s":"VVV"}""")
    }
    "generate codecs for case classes with multiple parameter lists in a primary constructor that has default values in the first parameter list" in {
      case class MultiListOfArgs(i: Int = 1)(val l: Long)(var s: String)

      verifySerDeser(make[MultiListOfArgs], new MultiListOfArgs()(2)("VVV"), """{"l":2,"s":"VVV"}""")
      verifySerDeser(makeWithRequiredDefaultFields[MultiListOfArgs],
        new MultiListOfArgs()(2)("VVV"), """{"i":1,"l":2,"s":"VVV"}""")
    }
    "generate codecs for case classes with default values in non-first parameter lists of a primary constructor that depend on values of preceding parameters" in {
      case class MultiListOfArgs(i: Int = 1)(val l: Long = i - 1L)(var s: String = s"$i-$l")

      def check(i: Int, l: Long, s: String): MultiListOfArgs => _root_.scala.Unit = x => {
        x.i shouldBe i
        x.l shouldBe l
        x.s shouldBe s
      }

      val codec1 = make[MultiListOfArgs]
      verifyDeserByCheck(codec1, "{}", check(1, 0L, "1-0"))
      verifyDeserByCheck(codec1, """{"i":3}""", check(3, 2L, "3-2"))
      verifyDeserByCheck(codec1, """{"l":5}""", check(1, 5L, "1-5"))
      verifyDeserByCheck(codec1, """{"s":"VVV","l":5,"i":3}""", check(3, 5L, "VVV"))
      verifyDeserByCheck(codec1, """{"i":3,"s":null}""", check(3, 2L, "3-2"))
      verifyDeserError(codec1, """{"i":3,"i":3}""", """duplicated field "i", offset: 0x0000000a""")
      verifySer(codec1, new MultiListOfArgs(3)(2L)("3-2"), """{"i":3}""")
      verifySer(codec1, new MultiListOfArgs(3)(5L)("3-5"), """{"i":3,"l":5}""")
      verifySer(codec1, new MultiListOfArgs(1)(0L)("VVV"), """{"s":"VVV"}""")
      val codec2 = make[MultiListOfArgs](CodecMakerConfig.withTransientDefault(false).withCheckFieldDuplication(false))
      verifyDeserByCheck(codec2, """{"i":3}""", check(3, 2L, "3-2"))
      verifyDeserByCheck(codec2, """{"l":5}""", check(1, 5L, "1-5"))
      verifyDeserByCheck(codec2, """{"i":3,"s":"VVV","s":null}""", check(3, 2L, "3-2"))
      verifySer(codec2, new MultiListOfArgs(3)(2L)("3-2"), """{"i":3,"l":2,"s":"3-2"}""")

      case class GenericMultiListOfArgs[A](a: A)(@transient val n: Int = 2)(val as: List[A] = List.fill(n)(a))(val m: Int = as.size * n)

      val codec3 = make[GenericMultiListOfArgs[String]]
      verifyDeserByCheck(codec3, """{"a":"A"}""", (x: GenericMultiListOfArgs[String]) => {
        x.n shouldBe 2
        x.as shouldBe List("A", "A")
        x.m shouldBe 4
      })
      verifyDeserByCheck(codec3, """{"a":"A","as":["B"]}""", (x: GenericMultiListOfArgs[String]) => {
        x.as shouldBe List("B")
        x.m shouldBe 2
      })
      verifyDeserByCheck(codec3, """{"a":"A","as":[]}""", (x: GenericMultiListOfArgs[String]) => {
        x.as shouldBe List("A", "A")
        x.m shouldBe 4
      })
      verifyDeserByCheck(codec3, """{"a":"A","as":null}""", (x: GenericMultiListOfArgs[String]) => {
        x.as shouldBe List("A", "A")
        x.m shouldBe 4
      })
      val codec5 = make[GenericMultiListOfArgs[String]](CodecMakerConfig.withUseDefaultForNullOrEmpty(false))
      verifyDeserByCheck(codec5, """{"a":"A"}""", (x: GenericMultiListOfArgs[String]) => {
        x.as shouldBe List("A", "A")
        x.m shouldBe 4
      })
      verifyDeserByCheck(codec5, """{"a":"A","as":[]}""", (x: GenericMultiListOfArgs[String]) => {
        x.as shouldBe List()
        x.m shouldBe 0
      })
      verifySer(codec3, new GenericMultiListOfArgs("A")()()(), """{"a":"A"}""")
      verifySer(codec3, new GenericMultiListOfArgs("A")()(List("B"))(), """{"a":"A","as":["B"]}""")
      verifySer(codec3, new GenericMultiListOfArgs("A")()(List("B"))(3), """{"a":"A","as":["B"],"m":3}""")

      object Counter {
        val n = new _root_.java.util.concurrent.atomic.AtomicInteger
      }

      case class MultiListOfArgsWithTransientCounter(@transient id: Int = Counter.n.incrementAndGet(), x: Int = 0)(val tag: String = s"t$id")

      val codec4 = make[MultiListOfArgsWithTransientCounter]
      verifyDeserByCheck(codec4, "{}", (x: MultiListOfArgsWithTransientCounter) => x.tag shouldBe s"t${x.id}")
      verifyDeserByCheck(codec4, """{"x":1}""", (x: MultiListOfArgsWithTransientCounter) => x.tag shouldBe s"t${x.id}")
      verifySer(codec4, new MultiListOfArgsWithTransientCounter(5, 0)("t5"), """{"tag":"t5"}""")
      verifySer(codec4, new MultiListOfArgsWithTransientCounter(5, 1)("t6"), """{"x":1,"tag":"t6"}""")

      case class MultiListOfTransientArgsWithCounter(x: Int, @transient id: Int = Counter.n.incrementAndGet())(@transient val tag: String = s"t$id")

      verifyDeserByCheck(make[MultiListOfTransientArgsWithCounter], """{"x":1}""",
        (x: MultiListOfTransientArgsWithCounter) => x.tag shouldBe s"t${x.id}")
      verifyDeserByCheck(make[List[MultiListOfTransientArgsWithCounter]](CodecMakerConfig.withInlineOneValueClasses(true)),
        "[1]", (x: List[MultiListOfTransientArgsWithCounter]) => x.head.tag shouldBe s"t${x.head.id}")

      class Name(val s: String)

      implicit val nameCodec: JsonValueCodec[Name] = new JsonValueCodec[Name] {
        override def decodeValue(in: JsonReader, default: Name): Name = {
          val s = in.readString(null)
          if (s.isEmpty) nullValue
          else new Name(s)
        }

        override def encodeValue(x: Name, out: JsonWriter): _root_.scala.Unit = out.writeVal(x.s)

        override val nullValue: Name = new Name("")
      }

      case class MultiListOfArgsWithImplicitCodec(id: Int)(val name: Name = new Name(s"n$id"))

      val codec6 = make[MultiListOfArgsWithImplicitCodec]
      verifyDeserByCheck(codec6, """{"id":1}""", (x: MultiListOfArgsWithImplicitCodec) => x.name.s shouldBe "n1")
      verifyDeserByCheck(codec6, """{"id":1,"name":""}""", (x: MultiListOfArgsWithImplicitCodec) => x.name.s shouldBe "")
      verifySer(codec6, new MultiListOfArgsWithImplicitCodec(1)(new Name("n2")), """{"id":1,"name":"n2"}""")

      case class Text(value: String)

      case class Count(value: Int)

      case class Opt(value: Option[Int])

      case class MultiListOfArgsWithInlinedValues(id: Int)(val text: Text = Text(s"t$id"), val count: Count = Count(id),
                                                           val opt: Opt = Opt(_root_.scala.Some(id)))

      def check7(text: Text, count: Count, opt: Opt): MultiListOfArgsWithInlinedValues => _root_.scala.Unit = x => {
        x.text shouldBe text
        x.count shouldBe count
        x.opt shouldBe opt
      }

      val codec7 = make[MultiListOfArgsWithInlinedValues](CodecMakerConfig.withInlineOneValueClasses(true))
      verifyDeserByCheck(codec7, """{"id":1}""", check7(Text("t1"), Count(1), Opt(_root_.scala.Some(1))))
      verifyDeserByCheck(codec7, """{"id":1,"opt":null}""", check7(Text("t1"), Count(1), Opt(_root_.scala.None)))
      verifyDeserError(codec7, """{"id":1,"text":null}""", "expected '\"', offset: 0x0000000f")
      verifyDeserError(codec7, """{"id":1,"count":null}""", "illegal number, offset: 0x00000010")
      verifySer(codec7, new MultiListOfArgsWithInlinedValues(1)(), """{"id":1}""")
      verifySer(codec7, new MultiListOfArgsWithInlinedValues(1)(Text("t2"), Count(2), Opt(_root_.scala.Some(2))),
        """{"id":1,"text":"t2","count":2,"opt":2}""")

      case class MultiListOfArgsWithNonEmptyList(n: Int)(val xs: ::[Int] = ::(n, _root_.scala.Nil))

      val codec8 = make[MultiListOfArgsWithNonEmptyList]
      verifyDeserByCheck(codec8, """{"n":1}""", (x: MultiListOfArgsWithNonEmptyList) => x.xs shouldBe List(1))
      verifyDeserByCheck(codec8, """{"n":1,"xs":[]}""", (x: MultiListOfArgsWithNonEmptyList) => x.xs shouldBe List(1))
      verifyDeserByCheck(codec8, """{"n":1,"xs":[2,3]}""", (x: MultiListOfArgsWithNonEmptyList) => x.xs shouldBe List(2, 3))
      verifyDeserByCheck(codec8, """{"n":1,"xs":null}""", (x: MultiListOfArgsWithNonEmptyList) => x.xs shouldBe List(1))
      verifySer(codec8, new MultiListOfArgsWithNonEmptyList(1)(), """{"n":1}""")
      verifySer(codec8, new MultiListOfArgsWithNonEmptyList(1)(::(2, _root_.scala.Nil)), """{"n":1,"xs":[2]}""")
      val codec9 = make[MultiListOfArgsWithNonEmptyList](CodecMakerConfig.withAllowNullForCollections(false))
      verifyDeserByCheck(codec9, """{"n":1,"xs":[]}""", (x: MultiListOfArgsWithNonEmptyList) => x.xs shouldBe List(1))
      verifyDeserError(codec9, """{"n":1,"xs":null}""", "expected '[', offset: 0x0000000c")
      val codec10 = make[MultiListOfArgsWithNonEmptyList](CodecMakerConfig.withUseDefaultForNullOrEmpty(false))
      verifyDeserByCheck(codec10, """{"n":1}""", (x: MultiListOfArgsWithNonEmptyList) => x.xs shouldBe List(1))
      verifyDeserError(codec10, """{"n":1,"xs":[]}""", "expected non-empty JSON array, offset: 0x0000000d")
      verifyDeserError(codec10, """{"n":1,"xs":null}""", "expected non-empty JSON array, offset: 0x0000000c")
      verifySer(codec10, new MultiListOfArgsWithNonEmptyList(1)(), """{"n":1}""")
    }
    "generate codecs for case classes with multiple parameter lists in a primary constructor with depended default values when the requireDefaultFields is on" in {
      case class MultiListOfArgs(i: Int = 1)(val l: Long = i - 1)(var s: String = l.toString)

      verifySerDeser(makeWithRequiredDefaultFields[MultiListOfArgs],
        new MultiListOfArgs(1)(2)("VVV"), """{"i":1,"l":2,"s":"VVV"}""")
      verifySerDeser(make[MultiListOfArgs](CodecMakerConfig.withRequireDefaultFields(true).withTransientDefault(false)),
        new MultiListOfArgs(1)(2)("VVV"), """{"i":1,"l":2,"s":"VVV"}""")
    }
    "generate codecs for ADTs that has case classes with multiple parameter lists in a primary constructor" in {
      sealed trait ADT

      case class Data1(i: Int)(val pos: Int) extends ADT

      case class Data2(i: Int)(val pos: Int) extends ADT

      verifySerDeser(make[List[ADT]], List(Data1(1)(11), Data2(2)(22)),
        """[{"type":"Data1","i":1,"pos":11},{"type":"Data2","i":2,"pos":22}]""")
    }
    "don't generate codecs for case classes with non public parameters of the primary constructor" in {
      assert(intercept[TestFailedException](assertCompiles {
        """case class MultiListOfArgsWithNonPublicParam(i: Int)(l: Long)
          |
          |JsonCodecMaker.make[MultiListOfArgsWithNonPublicParam]""".stripMargin
      }).getMessage.contains {
        if (ScalaVersionCheck.isScala2) "'l' parameter of 'MultiListOfArgsWithNonPublicParam' should be defined as 'val' or 'var' in the primary constructor."
        else "'l' of 'MultiListOfArgsWithNonPublicParam' is private. It should be defined as 'val' or 'var' in the primary constructor."
      })
    }
    "don't generate codecs for classes with parameters in a primary constructor that have no accessor for read" in {
      assert(intercept[TestFailedException](assertCompiles {
        """class ParamHasNoAccessor(val i: Int, a: String)
          |
          |JsonCodecMaker.make[ParamHasNoAccessor]""".stripMargin
      }).getMessage.contains {
        if (ScalaVersionCheck.isScala2) "'a' parameter of 'ParamHasNoAccessor' should be defined as 'val' or 'var' in the primary constructor."
        else "'a' of 'ParamHasNoAccessor' is private. It should be defined as 'val' or 'var' in the primary constructor."
      })
    }
    "don't generate codecs when all generic type parameters cannot be resolved" in {
      assert(intercept[TestFailedException](assertCompiles {
        """sealed trait Foo[F[_]] extends Product with Serializable
          |
          |case class FooImpl[F[_], A](fa: F[A], as: Vector[A]) extends Foo[F]
          |
          |sealed trait Bar[A] extends Product with Serializable
          |
          |case object Baz extends Bar[Int]
          |
          |case object Qux extends Bar[String]
          |
          |val v = FooImpl[Bar, String](Qux, Vector.empty[String])
          |val c = JsonCodecMaker.make[Foo[Bar]]""".stripMargin
      }).getMessage.contains {
        if (ScalaVersionCheck.isScala2) "Cannot resolve generic type(s) for 'FooImpl[F,A]'. Please provide a custom implicitly accessible codec for it."
        else "Type parameter 'A' of 'class FooImpl' can't be deduced from type arguments of 'Foo[[A >: scala.Nothing <: scala.Any]"
      })
    }
    "don't generate codecs when 'AnyVal' or one value classes with 'CodecMakerConfig.withInlineOneValueClasses(true)' are leaf types of the ADT base" in {
      assert(intercept[TestFailedException](assertCompiles {
        """sealed trait X extends Any
          |
          |case class D(value: Double) extends X
          |
          |JsonCodecMaker.make[X](CodecMakerConfig.withInlineOneValueClasses(true))""".stripMargin
      }).getMessage.contains {
        "'AnyVal' and one value classes with 'CodecMakerConfig.withInlineOneValueClasses(true)' are not supported as leaf classes for ADT with base 'X'."
      })
    }
    "don't generate codecs that cannot parse own output" in {
      assert(intercept[TestFailedException](assertCompiles {
        "JsonCodecMaker.make[Arrays](CodecMakerConfig.withRequireCollectionFields(true))"
      }).getMessage.contains {
        "'requireCollectionFields' and 'transientEmpty' cannot be 'true' simultaneously"
      })
      assert(intercept[TestFailedException](assertCompiles {
        "JsonCodecMaker.make[Arrays](CodecMakerConfig.withRequireDefaultFields(true))"
      }).getMessage.contains {
        "'requireDefaultFields' and 'transientDefault' cannot be 'true' simultaneously"
      })
    }
    "don't generate codecs for unsupported classes like java.util.Date" in {
      assert(intercept[TestFailedException](assertCompiles {
        "JsonCodecMaker.make[_root_.java.util.Date]"
      }).getMessage.contains {
        if (ScalaVersionCheck.isScala2) "No implicit 'com.github.plokhotnyuk.jsoniter_scala.core.JsonValueCodec[_]' defined for 'java.util.Date'."
        else "No implicit 'com.github.plokhotnyuk.jsoniter_scala.core.JsonValueCodec[_ >: scala.Nothing <: scala.Any]' defined for '_root_.java.util.Date'."
      })
      assert(intercept[TestFailedException](assertCompiles {
        "JsonCodecMaker.make[_root_.scala.Unit]"
      }).getMessage.contains {
        if (ScalaVersionCheck.isScala2) "No implicit 'com.github.plokhotnyuk.jsoniter_scala.core.JsonValueCodec[_]' defined for 'Unit'."
        else "No implicit 'com.github.plokhotnyuk.jsoniter_scala.core.JsonValueCodec[_ >: scala.Nothing <: scala.Any]' defined for '_root_.scala.Unit'."
      })
    }
    "don't generate codecs for classes with transient field without default value" in {
      assert(intercept[TestFailedException](assertCompiles {
        """case class TransientFieldWithoutDefaultValue(@transient x: Int)
          |
          |JsonCodecMaker.make[TransientFieldWithoutDefaultValue]""".stripMargin
      }).getMessage.contains {
        "Transient field 'x' in class 'TransientFieldWithoutDefaultValue' should have default value."
      })
    }
  }
  "deserialize using the nullValue of codecs that are injected by implicits" in {
    import test._

    verifyDeser(C3.codec, C3(List((C1("A"), C2("0")))),"""{"member":[["A","0"]]}""")
  }
  "JsonCodecMaker.enforceCamelCase" should {
    "transform snake_case names to camelCase" in {
      enforceCamelCase("o_o") shouldBe "oO"
      enforceCamelCase("o_ooo_") shouldBe "oOoo"
      enforceCamelCase("OO_OOO_111") shouldBe "ooOoo111"
      enforceCamelCase("ooo_111") shouldBe "ooo111"
    }
    "transform kebab-case names to camelCase" in {
      enforceCamelCase("o-o") shouldBe "oO"
      enforceCamelCase("o-ooo-") shouldBe "oOoo"
      enforceCamelCase("O-OOO-111") shouldBe "oOoo111"
    }
    "transform PascalCase names to camelCase" in {
      enforceCamelCase("OoOo111") shouldBe "ooOo111"
      enforceCamelCase("OOoo111") shouldBe "oOoo111"
      enforceCamelCase("OOOOooo") shouldBe "oooOooo"
      enforceCamelCase("OOOO") shouldBe "oooo"
    }
    "leave camelCase names as is" in {
      enforceCamelCase("") shouldBe ""
      enforceCamelCase("o") shouldBe "o"
      enforceCamelCase("oO") shouldBe "oO"
      enforceCamelCase("oOoo") shouldBe "oOoo"
      enforceCamelCase("oooOooo") shouldBe "oooOooo"
      enforceCamelCase("oooo") shouldBe "oooo"
    }
  }
  "JsonCodecMaker.EnforcePascalCase" should {
    "transform snake_case names to PascalCase" in {
      EnforcePascalCase("o_o") shouldBe "OO"
      EnforcePascalCase("o_ooo_") shouldBe "OOoo"
      EnforcePascalCase("OO_OOO_111") shouldBe "OoOoo111"
      EnforcePascalCase("ooo_111") shouldBe "Ooo111"
    }
    "transform kebab-case names to PascalCase" in {
      EnforcePascalCase("o-o") shouldBe "OO"
      EnforcePascalCase("o-ooo-") shouldBe "OOoo"
      EnforcePascalCase("O-OOO-111") shouldBe "OOoo111"
    }
    "transform camelCase names to PascalCase" in {
      EnforcePascalCase("ooOo111") shouldBe "OoOo111"
      EnforcePascalCase("oOoo111") shouldBe "OOoo111"
    }
    "leave PascalCase names as is" in {
      EnforcePascalCase("") shouldBe ""
      EnforcePascalCase("O") shouldBe "O"
      EnforcePascalCase("Oo") shouldBe "Oo"
      EnforcePascalCase("OOoo") shouldBe "OOoo"
      EnforcePascalCase("OOOOooo") shouldBe "OooOooo"
      EnforcePascalCase("OOOO") shouldBe "Oooo"
    }
  }
  "JsonCodecMaker.enforce_snake_case" should {
    "transform camelCase names to snake_case with separated non-alphabetic" in {
      enforce_snake_case("oO") shouldBe "o_o"
      enforce_snake_case("oOoo") shouldBe "o_ooo"
      enforce_snake_case("oOoo111") shouldBe "o_ooo_111"
      enforce_snake_case("oOoo$") shouldBe "o_ooo_$"
    }
    "transform PascalCase names to snake_case with separated non-alphabetic" in {
      enforce_snake_case("Oo") shouldBe "oo"
      enforce_snake_case("Ooo111") shouldBe "ooo_111"
      enforce_snake_case("OOOoo111") shouldBe "oo_ooo_111"
      enforce_snake_case("OOOoo$") shouldBe "oo_ooo_$"
    }
    "transform kebab-case names to snake_case with separated non-alphabetic" in {
      enforce_snake_case("o-o") shouldBe "o_o"
      enforce_snake_case("o-ooo-") shouldBe "o_ooo_"
      enforce_snake_case("o-ooo111") shouldBe "o_ooo_111"
      enforce_snake_case("o-ooo-111") shouldBe "o_ooo_111"
      enforce_snake_case("o-ooo-$") shouldBe "o_ooo_$"
    }
    "transform snake_case names to snake_case with separated non-alphabetic" in {
      enforce_snake_case("o_o") shouldBe "o_o"
      enforce_snake_case("o_ooo_") shouldBe "o_ooo_"
      enforce_snake_case("o_ooo111") shouldBe "o_ooo_111"
      enforce_snake_case("o_ooo_111") shouldBe "o_ooo_111"
      enforce_snake_case("o_ooo$") shouldBe "o_ooo_$"
      enforce_snake_case("OOO_OOO") shouldBe "ooo_ooo"
    }
  }
  "JsonCodecMaker.enforce_snake_case2" should {
    "transform camelCase names to snake_case2 with joined non-alphabetic" in {
      enforce_snake_case2("oO") shouldBe "o_o"
      enforce_snake_case2("oOoo") shouldBe "o_ooo"
      enforce_snake_case2("oOoo111") shouldBe "o_ooo111"
      enforce_snake_case2("oOoo$") shouldBe "o_ooo$"
    }
    "transform PascalCase names to snake_case2 with joined non-alphabetic" in {
      enforce_snake_case2("Oo") shouldBe "oo"
      enforce_snake_case2("Ooo111") shouldBe "ooo111"
      enforce_snake_case2("OOOoo111") shouldBe "oo_ooo111"
      enforce_snake_case2("OOOoo$") shouldBe "oo_ooo$"
    }
    "transform kebab-case names to snake_case2 with joined non-alphabetic" in {
      enforce_snake_case2("o-o") shouldBe "o_o"
      enforce_snake_case2("o-ooo-") shouldBe "o_ooo_"
      enforce_snake_case2("o-ooo111") shouldBe "o_ooo111"
      enforce_snake_case2("o-ooo-111") shouldBe "o_ooo111"
      enforce_snake_case2("o-ooo-$") shouldBe "o_ooo$"
    }
    "transform snake_case names to snake_case2 with joined non-alphabetic" in {
      enforce_snake_case2("o_o") shouldBe "o_o"
      enforce_snake_case2("o_ooo_") shouldBe "o_ooo_"
      enforce_snake_case2("o_ooo111") shouldBe "o_ooo111"
      enforce_snake_case2("o_ooo_111") shouldBe "o_ooo111"
      enforce_snake_case2("o_ooo_$") shouldBe "o_ooo$"
      enforce_snake_case2("OOO_OOO") shouldBe "ooo_ooo"
    }
  }
  "JsonCodecMaker.enforce-kebab-case" should {
    "transform camelCase names to kebab-case with separated non-alphabetic" in {
      `enforce-kebab-case`("oO") shouldBe "o-o"
      `enforce-kebab-case`("oOoo") shouldBe "o-ooo"
      `enforce-kebab-case`("oOoo111") shouldBe "o-ooo-111"
      `enforce-kebab-case`("oOoo$") shouldBe "o-ooo-$"
    }
    "transform PascalCase names to kebab-case with separated non-alphabetic" in {
      `enforce-kebab-case`("Oo") shouldBe "oo"
      `enforce-kebab-case`("Ooo111") shouldBe "ooo-111"
      `enforce-kebab-case`("OOOoo111") shouldBe "oo-ooo-111"
      `enforce-kebab-case`("OOOoo$") shouldBe "oo-ooo-$"
    }
    "transform snake_case names to kebab-case with separated non-alphabetic" in {
      `enforce-kebab-case`("o_o") shouldBe "o-o"
      `enforce-kebab-case`("o_ooo_") shouldBe "o-ooo-"
      `enforce-kebab-case`("o_ooo111") shouldBe "o-ooo-111"
      `enforce-kebab-case`("o_ooo_111") shouldBe "o-ooo-111"
      `enforce-kebab-case`("o_ooo_$") shouldBe "o-ooo-$"
    }
    "transform kebab-case names to kebab-case with separated non-alphabetic" in {
      `enforce-kebab-case`("o-o") shouldBe "o-o"
      `enforce-kebab-case`("o-ooo-") shouldBe "o-ooo-"
      `enforce-kebab-case`("o-ooo111") shouldBe "o-ooo-111"
      `enforce-kebab-case`("o-ooo-111") shouldBe "o-ooo-111"
      `enforce-kebab-case`("o-ooo$") shouldBe "o-ooo-$"
    }
  }
  "JsonCodecMaker.enforce-kebab-case2" should {
    "transform camelCase names to kebab-case2 with joined non-alphabetic" in {
      `enforce-kebab-case2`("oO") shouldBe "o-o"
      `enforce-kebab-case2`("oOoo") shouldBe "o-ooo"
      `enforce-kebab-case2`("oOoo111") shouldBe "o-ooo111"
      `enforce-kebab-case2`("oOoo$") shouldBe "o-ooo$"
    }
    "transform PascalCase names to kebab-case2 with joined non-alphabetic" in {
      `enforce-kebab-case2`("Oo") shouldBe "oo"
      `enforce-kebab-case2`("Ooo111") shouldBe "ooo111"
      `enforce-kebab-case2`("OOOoo111") shouldBe "oo-ooo111"
      `enforce-kebab-case2`("OOOoo$") shouldBe "oo-ooo$"
    }
    "transform snake_case names to kebab-case2 with joined non-alphabetic" in {
      `enforce-kebab-case2`("o_o") shouldBe "o-o"
      `enforce-kebab-case2`("o_ooo_") shouldBe "o-ooo-"
      `enforce-kebab-case2`("o_ooo111") shouldBe "o-ooo111"
      `enforce-kebab-case2`("o_ooo_111") shouldBe "o-ooo111"
      `enforce-kebab-case2`("o_ooo_$") shouldBe "o-ooo$"
    }
    "transform kebab-case names to kebab-case2 with joined non-alphabetic" in {
      `enforce-kebab-case2`("o-o") shouldBe "o-o"
      `enforce-kebab-case2`("o-ooo-") shouldBe "o-ooo-"
      `enforce-kebab-case2`("o-ooo111") shouldBe "o-ooo111"
      `enforce-kebab-case2`("o-ooo-111") shouldBe "o-ooo111"
      `enforce-kebab-case2`("o-ooo-$") shouldBe "o-ooo$"
    }
  }
  "JsonCodecMaker.simpleClassName" should {
    "shorten full class name to simple class name" in {
      simpleClassName("com.github.plohkotnyuk.jsoniter_scala.Test") shouldBe "Test"
      simpleClassName("JsonCodecMakerSpec.this.Test") shouldBe "Test"
      simpleClassName(".Test") shouldBe "Test"
      simpleClassName("Test") shouldBe "Test"
    }
  }
}

case class NameOverridden(@named("new" + '_' + "Name".toLowerCase) oldName: String) // intentionally declared after the `make` call

package object test {
  case class C1(s: String) extends AnyVal

  object C1 {
    implicit val codec: JsonValueCodec[C1] = make
  }

  case class C2(s: String) extends AnyVal

  object C2 {
    implicit val codec: JsonValueCodec[C2] = make
  }

  case class C3(member: Seq[(C1, C2)])

  object C3 {
    implicit val codec: JsonValueCodec[C3] = make
  }
}
