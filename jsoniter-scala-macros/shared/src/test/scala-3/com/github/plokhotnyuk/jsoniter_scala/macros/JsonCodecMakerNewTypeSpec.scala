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
import scala.compiletime.testing.{typeCheckErrors, typeChecks}
import scala.deriving.Mirror
import scala.jdk.CollectionConverters._
import scala.language.implicitConversions
import scala.reflect.ClassTag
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

case class IArrayUnions(x: IArray[Int] | IArray[Int], y: IArray[Int] | IArray[Int] = IArray(1))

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

case class NullableBoxedPrimitives(i: java.lang.Integer | Null, z: java.lang.Boolean | Null = java.lang.Boolean.TRUE)

case class NullableCollections(m: Map[String, Int] | Null = null, s: Set[Int] | Null = null, v: Vector[Int] | Null = null)

case class NullableItemDefault(x: NullableItem | Null = NullableItem("VVV"))

case class NullableOption(x: Option[Int] | Null)

case class OptionOfNullable(x: Option[Int | Null])

case class NullableRecursive(x: NullableRecursive | Null)

case class NullableRecursiveRoot(x: NullableRecursive | Null)

case class NullableItems(xs: List[String | Null])

case class NonNullableItem(x: NullableItem)

case class NullableAndNonNullableItems(x: NullableItem, y: NullableItem | Null)

case class NullableUnion(x: Int | String | Null)

case class NullableLiteralOrString(x: "a" | String | Null)

case class NullableOpaqueOption(x: OptCountTypes.OptCount | Null)

object OptCountTypes:
  opaque type OptCount = Option[Int]

  def optCount(x: Option[Int]): OptCount = x

  val optCountCodec: JsonValueCodec[OptCount] = new JsonValueCodec[OptCount]:
    def decodeValue(in: JsonReader, default: OptCount): OptCount = Some(in.readInt()).filter(_ >= 0)
    def encodeValue(x: OptCount, out: JsonWriter): Unit = out.writeVal(x.getOrElse(-1))
    def nullValue: OptCount = None

class OpaqueOptionValue(val x: OptCountTypes.OptCount) extends AnyVal

case class NullableOpaqueOptionValue(x: OpaqueOptionValue | Null)

class PrivateItem(x: Int):
  def toInt: Int = x

  override def equals(that: Any): Boolean = that match
    case item: PrivateItem => item.toInt == x
    case _ => false

  override def hashCode: Int = x

object PrivateItem:
  val codec: JsonValueCodec[PrivateItem] = new JsonValueCodec[PrivateItem]:
    def decodeValue(in: JsonReader, default: PrivateItem): PrivateItem = new PrivateItem(in.readInt())
    def encodeValue(x: PrivateItem, out: JsonWriter): Unit = out.writeVal(x.toInt)
    def nullValue: PrivateItem = new PrivateItem(0)

case class NullableArrayUnionDefault(x: Array[Int] | Array[String] | Null = null)

case class NullableBigInts(xs: List[BigInt | Null])

case class NullableNestedItems(xs: List[List[String | Null]])

case class NullableUnionWithItems(x: Int | List[String | Null] | Null)

case class NullablePair(x: (String, String | Null))

class OptionValue(val x: Option[Int]) extends AnyVal

case class NullableOptionValue(x: OptionValue | Null)

case class OptionOfNullableItem(x: Option[NullableItem])

sealed trait NullableTree

case class NullableNode(x: NullableNode | Null) extends NullableTree

case class CustomItem(x: String)

object CustomItem:
  given codec: JsonValueCodec[CustomItem] = NullableCodecs.itemCodec("custom:")

case class CustomItems(xs: List[CustomItem])

case class NullableCustomItem(x: CustomItem | Null)

case class NullableCustomItems(xs: List[CustomItem | Null])

case class CustomAndNullableItems(x: CustomItem, y: CustomItem | Null)

trait Names[A]:
  def name(x: A): String
  def valueOf(s: String): A

object ItemNames extends Names[NullableItem]:
  def name(x: NullableItem): String = x.x.asInstanceOf[String]
  def valueOf(s: String): NullableItem = NullableItem(s)

trait NullableMeta:
  type T

object NullableStringMeta extends NullableMeta:
  type T = String | Null

class UnionParent(val a: String)

class UnionChild1(a: String, val b: Int) extends UnionParent(a)

class UnionChild2(a: String, val c: Int) extends UnionParent(a)

case class ClassUnion(x: UnionChild1 | UnionChild2)

case class NullableClassUnion(x: UnionChild1 | UnionChild2 | Null)

case class EitherWithNullableItem(x: Either[String, CustomItem | Null])

case class NullableEither(x: Either[String | Null, CustomItem])

trait RightOps[F[_]]:
  def get[A](x: F[A]): A
  def pure[A](x: A): F[A]

type EitherOfString[A] = Either[String, A]

object EitherOfStringOps extends RightOps[EitherOfString]:
  def get[A](x: EitherOfString[A]): A = x.toOption.get
  def pure[A](x: A): EitherOfString[A] = Right(x)

type EitherOfNullable[A] = Either[String | Null, A]

object EitherOfNullableOps extends RightOps[EitherOfNullable]:
  def get[A](x: EitherOfNullable[A]): A = x.toOption.get
  def pure[A](x: A): EitherOfNullable[A] = Right(x)

trait Repr[A]:
  type T
  def get(x: A): T
  def pure(x: T): A

val nullableItemRepr: Repr[NullableItem] { type T = String | Null } = new Repr[NullableItem]:
  type T = String | Null
  def get(x: NullableItem): String | Null = x.x
  def pure(x: String | Null): NullableItem = NullableItem(x)

case class ItemWithPrivateCodec(x: String)

object ItemWithPrivateCodec:
  private given codec: JsonValueCodec[ItemWithPrivateCodec] = NullableCodecs.anyCodec

case class ItemWithProtectedCodec(x: String)

object ItemWithProtectedCodec:
  protected[macros] given codec: JsonValueCodec[ItemWithProtectedCodec] =
    NullableCodecs.mappedCodec(make[String], new ItemWithProtectedCodec(_), _.x)

case class NullableChildOrParent(x: UnionChild1 | UnionParent | Null)

case class RedundantUnion(x: "a" | String | Int)

sealed trait ItemsWithCodecs

case class ItemWithCodecInParent(x: String) extends ItemsWithCodecs

object ItemsWithCodecs:
  given codec: JsonValueCodec[ItemWithCodecInParent] =
    NullableCodecs.mappedCodec(make[String], new ItemWithCodecInParent(_), _.x)

case class ItemWithListCodec(x: String)

object ItemWithListCodec:
  given listCodec: JsonValueCodec[List[ItemWithListCodec]] =
    NullableCodecs.mappedCodec(make[String], x => new ItemWithListCodec(x) :: Nil, _.head.x)

class OuterOfItems:
  case class Item(x: String)

  object Item:
    given codec: JsonValueCodec[Item] = NullableCodecs.mappedCodec(make[String], new Item(_), _.x)

  case class OtherItem(x: String)

object ItemTypes:
  val outer: OuterOfItems = new OuterOfItems

  case class Item(x: String)

  given itemCodec: JsonValueCodec[Item] = NullableCodecs.mappedCodec(make[String], new Item(_), _.x)

trait InheritedCodec[A]:
  given codec: JsonValueCodec[A] = NullableCodecs.mappedCodec(make[String], fromString, _.toString)

  def fromString(x: String): A

case class ItemWithInheritedCodec(x: String):
  override def toString: String = x

object ItemWithInheritedCodec extends InheritedCodec[ItemWithInheritedCodec]:
  def fromString(x: String): ItemWithInheritedCodec = new ItemWithInheritedCodec(x)

object NullableInheritedCodec extends InheritedCodec[ItemWithInheritedCodec | Null]:
  def fromString(x: String): ItemWithInheritedCodec | Null = null

class SealedLeaf(val a: Int) extends SealedParent

class SealedLeafChild(val b: String) extends SealedLeaf(1)

sealed trait SealedParent

case class SealedLeafChildOrParent(x: SealedLeafChild | SealedParent | Null)

case class ChildrenOrParents(x: List[UnionChild1] | List[UnionParent] | Null)

case class RedundantUnions(x: List[Int] | Seq[Int], y: None.type | Option[Int] = None)

object UnionEnum1 extends Enumeration:
  val A: Value = Value

object UnionEnum2 extends Enumeration:
  val B: Value = Value

object OpaqueTypeClasses:
  opaque type OpaqueNames[A] = Names[A]

  def opaqueNames[A](names: Names[A]): OpaqueNames[A] = names

  extension [A](x: OpaqueNames[A]) def toCodec: JsonValueCodec[A] = NullableCodecs.namesCodec(x)

trait Writer[-A]:
  def write(x: A): String

object NullableItemWriter extends Writer[NullableItem | Null]:
  def write(x: NullableItem | Null): String =
    if (x == null) "none"
    else x.toString

case class ItemWithCodecMethod(x: String)

object ItemWithCodecMethod:
  implicit def codec: JsonValueCodec[ItemWithCodecMethod] =
    NullableCodecs.mappedCodec(make[String], new ItemWithCodecMethod(_), _.x)

case class ItemWithInlineCodec(x: String)

object ItemWithInlineCodec:
  inline given codec: JsonValueCodec[ItemWithInlineCodec] =
    NullableCodecs.mappedCodec(make[String], new ItemWithInlineCodec(_), _.x)

case class ItemWithCodecConversion(x: String)

object ItemWithCodecConversion:
  implicit def toCodec(settings: NullableProperty): JsonValueCodec[ItemWithCodecConversion] = NullableCodecs.anyCodec

case class ItemWithDefaultParamOfCodec(x: String)

object ItemWithDefaultParamOfCodec:
  given codec(using settings: NullableProperty = NullableProperty(1)): JsonValueCodec[ItemWithDefaultParamOfCodec] =
    NullableCodecs.anyCodec

trait InheritedCodecWithParam[A]:
  given codec(using Ordering[Int]): JsonValueCodec[A] = NullableCodecs.anyCodec

case class ItemWithInheritedCodecWithParam(x: String)

object ItemWithInheritedCodecWithParam extends InheritedCodecWithParam[ItemWithInheritedCodecWithParam]

object NullableInheritedCodecWithParam extends InheritedCodecWithParam[ItemWithInheritedCodecWithParam | Null]

trait NullableTag1

trait NullableTag2

object NullableTags extends NullableTag1 with NullableTag2:
  override def toString: String = "tags"

case class NullableIntersection(x: (NullableTag1 | Null) & (NullableTag2 | Null))

trait ParentTag

class ChildTag extends ParentTag

object ChildTags extends ChildTag with NullableTag1 with NullableTag2:
  override def toString: String = "tags"

case class EqualIntersections(x: ChildTag & NullableTag1, y: (ChildTag & NullableTag1) | Null)

case class EqualUnion(x: (ChildTag & NullableTag1) | (ChildTag & NullableTag2) | Int)

// Serializes values by the codec for the same type with `Null`
trait NullableProxyCodec[A] extends JsonValueCodec[A]:
  val codec: JsonValueCodec[A | Null]
  def decodeValue(in: JsonReader, default: A): A = codec.decodeValue(in, null).asInstanceOf[A]
  def encodeValue(x: A, out: JsonWriter): Unit = codec.encodeValue(x, out)
  def nullValue: A = null.asInstanceOf[A]

case class NestedItem(xs: List[NestedItem])

case class NullableGeneric[A](itemValue: A)

case class NullableGenericItem(x: NullableGeneric[NullableItem | Null])

case class DynamicItem(x: Any, y: Any | Null)

case class RedundantNullableUnion(x: List[CustomItem | Null] | Seq[CustomItem | Null])

object RedundantUnionTypes:
  type Name = String

  type NameOrA = "A" | Name

object SomeTypes:
  opaque type NullableSome = Some[String | Null]

case class NullableSomeValue(x: SomeTypes.NullableSome, y: Int)

object NullableCodecs:
  def mappedCodec[A, B](codec: JsonValueCodec[A], f: A => B, g: B => A): JsonValueCodec[B] = new JsonValueCodec[B]:
    def decodeValue(in: JsonReader, default: B): B = f(codec.decodeValue(in, codec.nullValue))
    def encodeValue(x: B, out: JsonWriter): Unit = codec.encodeValue(g(x), out)
    def nullValue: B = null.asInstanceOf[B]

  // Doesn't support `null` values
  def productCodec[A](mirror: Mirror.ProductOf[A]): JsonValueCodec[A] = new JsonValueCodec[A]:
    def decodeValue(in: JsonReader, default: A): A = mirror.fromProduct(Tuple1(in.readString("")))
    def encodeValue(x: A, out: JsonWriter): Unit = out.writeVal(x.asInstanceOf[Product].productElement(0).toString)
    def nullValue: A = null.asInstanceOf[A]

  // Serializes `null` values as `"none"`
  def anyCodec[A]: JsonValueCodec[A] = new JsonValueCodec[A]:
    def decodeValue(in: JsonReader, default: A): A = in.decodeError("not supported")
    def encodeValue(x: A, out: JsonWriter): Unit = out.writeVal(if (x == null) "none" else x.toString)
    def nullValue: A = null.asInstanceOf[A]

  // Doesn't support `null` values
  def itemCodec(prefix: String): JsonValueCodec[CustomItem] = new JsonValueCodec[CustomItem]:
    def decodeValue(in: JsonReader, default: CustomItem): CustomItem = CustomItem(in.readString("").stripPrefix(prefix))
    def encodeValue(x: CustomItem, out: JsonWriter): Unit = out.writeVal(prefix + x.x)
    def nullValue: CustomItem = null.asInstanceOf[CustomItem]

  // Serializes `null` values as `"none"`
  def noneCodec[A](codec: JsonValueCodec[A]): JsonValueCodec[A | Null] = new JsonValueCodec[A | Null]:
    def decodeValue(in: JsonReader, default: A | Null): A | Null =
      in.setMark()
      if (in.readString("") == "none") {
        in.resetMark()
        null
      } else {
        in.rollbackToMark()
        codec.decodeValue(in, codec.nullValue)
      }
    def encodeValue(x: A | Null, out: JsonWriter): Unit =
      if (x == null) out.writeVal("none")
      else codec.encodeValue(x.asInstanceOf[A], out)
    def nullValue: A | Null = null

  // Doesn't support `null` values
  def namesCodec[A](names: Names[A]): JsonValueCodec[A] = new JsonValueCodec[A]:
    def decodeValue(in: JsonReader, default: A): A = names.valueOf(in.readString(""))
    def encodeValue(x: A, out: JsonWriter): Unit = out.writeVal(names.name(x))
    def nullValue: A = null.asInstanceOf[A]

  // Serializes `None` as `-1`
  val optionCodec: JsonValueCodec[Option[Int]] = new JsonValueCodec[Option[Int]]:
    def decodeValue(in: JsonReader, default: Option[Int]): Option[Int] = Some(in.readInt()).filter(_ >= 0)
    def encodeValue(x: Option[Int], out: JsonWriter): Unit = out.writeVal(x.getOrElse(-1))
    def nullValue: Option[Int] = None

  val nodeCodec: JsonValueCodec[NullableNode] = new JsonValueCodec[NullableNode]:
    def decodeValue(in: JsonReader, default: NullableNode): NullableNode =
      in.readInt()
      NullableNode(null)
    def encodeValue(x: NullableNode, out: JsonWriter): Unit = out.writeVal(1)
    def nullValue: NullableNode = null.asInstanceOf[NullableNode]

  val unionCodec: JsonValueCodec[Int | String] = new JsonValueCodec[Int | String]:
    def decodeValue(in: JsonReader, default: Int | String): Int | String =
      val isString = in.isNextToken('"')
      in.rollbackToken()
      if (isString) in.readString("")
      else in.readInt()
    def encodeValue(x: Int | String, out: JsonWriter): Unit = x match
      case i: Int => out.writeVal(i)
      case s: String => out.writeVal(s)
    def nullValue: Int | String = 0

  // Supports only lists with one element
  def listCodec[A](codec: JsonValueCodec[A]): JsonValueCodec[List[A]] = new JsonValueCodec[List[A]]:
    def decodeValue(in: JsonReader, default: List[A]): List[A] =
      in.isNextToken('[')
      val x = codec.decodeValue(in, codec.nullValue)
      in.isNextToken(']')
      x :: Nil
    def encodeValue(x: List[A], out: JsonWriter): Unit =
      out.writeArrayStart()
      codec.encodeValue(x.head, out)
      out.writeArrayEnd()
    def nullValue: List[A] = Nil

  def nullableCodec[A](codec: JsonValueCodec[A]): JsonValueCodec[A | Null] = new JsonValueCodec[A | Null]:
    def decodeValue(in: JsonReader, default: A | Null): A | Null =
      if (in.isNextToken('n')) {
        in.readNullOrError((), "expected value or null")
        null
      } else {
        in.rollbackToken()
        codec.decodeValue(in, codec.nullValue)
      }
    def encodeValue(x: A | Null, out: JsonWriter): Unit =
      if (x == null) out.writeNull()
      else codec.encodeValue(x.asInstanceOf[A], out)
    def nullValue: A | Null = null

  def pairCodec[A, B](codec1: JsonValueCodec[A], codec2: JsonValueCodec[B]): JsonValueCodec[(A, B)] = new JsonValueCodec[(A, B)]:
    def decodeValue(in: JsonReader, default: (A, B)): (A, B) =
      in.isNextToken('[')
      val x1 = codec1.decodeValue(in, codec1.nullValue)
      in.isNextToken(',')
      val x2 = codec2.decodeValue(in, codec2.nullValue)
      in.isNextToken(']')
      (x1, x2)
    def encodeValue(x: (A, B), out: JsonWriter): Unit =
      out.writeArrayStart()
      codec1.encodeValue(x._1, out)
      codec2.encodeValue(x._2, out)
      out.writeArrayEnd()
    def nullValue: (A, B) = (codec1.nullValue, codec2.nullValue)

  // Supports only maps with one entry
  def entryCodec[A, B](keyCodec: JsonKeyCodec[A], valueCodec: JsonValueCodec[B]): JsonValueCodec[Map[A, B]] =
    new JsonValueCodec[Map[A, B]]:
      def decodeValue(in: JsonReader, default: Map[A, B]): Map[A, B] =
        in.isNextToken('{')
        val key = keyCodec.decodeKey(in)
        val value = valueCodec.decodeValue(in, valueCodec.nullValue)
        in.isNextToken('}')
        Map((key, value))
      def encodeValue(x: Map[A, B], out: JsonWriter): Unit =
        out.writeObjectStart()
        keyCodec.encodeKey(x.head._1, out)
        valueCodec.encodeValue(x.head._2, out)
        out.writeObjectEnd()
      def nullValue: Map[A, B] = Map.empty

  val stringKeyCodec: JsonKeyCodec[String] = new JsonKeyCodec[String]:
    def decodeKey(in: JsonReader): String = in.readKeyAsString()
    def encodeKey(x: String, out: JsonWriter): Unit = out.writeKey(x)

  def writerCodec[A](writer: Writer[A]): JsonValueCodec[A] = new JsonValueCodec[A]:
    def decodeValue(in: JsonReader, default: A): A = in.decodeError("not supported")
    def encodeValue(x: A, out: JsonWriter): Unit = out.writeVal(writer.write(x))
    def nullValue: A = null.asInstanceOf[A]

  def keyAndValueCodec[A](codec: JsonValueCodec[A]): JsonCodec[A] = new JsonCodec[A]:
    def decodeValue(in: JsonReader, default: A): A = codec.decodeValue(in, default)
    def encodeValue(x: A, out: JsonWriter): Unit = codec.encodeValue(x, out)
    def nullValue: A = codec.nullValue
    def decodeKey(in: JsonReader): A = in.decodeError("not supported")
    def encodeKey(x: A, out: JsonWriter): Unit = out.encodeError("not supported")

  // Serializes sizes of arrays
  val arrayUnionCodec: JsonValueCodec[Array[Int] | Array[String] | Null] = new JsonValueCodec[Array[Int] | Array[String] | Null]:
    def decodeValue(in: JsonReader, default: Array[Int] | Array[String] | Null): Array[Int] | Array[String] | Null =
      in.decodeError("not supported")
    def encodeValue(x: Array[Int] | Array[String] | Null, out: JsonWriter): Unit = x match
      case is: Array[Int] => out.writeVal(is.length)
      case ss: Array[String] => out.writeVal(ss.length)
      case _ => out.writeNull()
    def nullValue: Array[Int] | Array[String] | Null = null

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

case class OptLiteralDefaults(s: Opt["VVV"] = Opt("VVV"))

case class OptNested(o: Opt[OptDefaults] = Opt.empty, xs: List[Opt[Int]] = Nil, as: Opt[List[Int]] = Opt.empty)

case class OptStringified(@stringified i: Opt[Int], @stringified d: Opt[Double], @stringified m: Opt[Decimal64Of["price"]])

case class OptRecursive(x: Opt[OptRecursive])

object OptTypes:
  opaque type Score <: Opt[Int] = Opt[Int]

  def score(x: Opt[Int]): Score = x

  opaque type Count <: Int = Int

  def count(x: Int): Count = x

  opaque type Flag <: Boolean = Boolean

  def flag(x: Boolean): Flag = x

  opaque type Cost <: Decimal64 = Decimal64

  def cost(x: Decimal64): Cost = x

  opaque type LongValue <: Long = Long

  def longValue(x: Long): LongValue = x

  opaque type DoubleValue <: Double = Double

  def doubleValue(x: Double): DoubleValue = x

  opaque type FloatValue <: Float = Float

  def floatValue(x: Float): FloatValue = x

  opaque type ByteValue <: Byte = Byte

  def byteValue(x: Byte): ByteValue = x

  opaque type ShortValue <: Short = Short

  def shortValue(x: Short): ShortValue = x

  opaque type CharValue <: Char = Char

  def charValue(x: Char): CharValue = x

  opaque type Name = String

  def name(x: String): Name = x

  opaque type Number = Int

  def number(x: Int): Number = x

  opaque type Numbers = Array[Int]

  def numbers(xs: Int*): Numbers = xs.toArray

case class OpaqueArrayDefaults(i: Array[OptTypes.Count] = Array(OptTypes.count(1)), l: Array[OptTypes.LongValue] = Array(OptTypes.longValue(1L)),
                               d: Array[OptTypes.DoubleValue] = Array(OptTypes.doubleValue(1.5)), f: Array[OptTypes.FloatValue] = Array(OptTypes.floatValue(1.5f)),
                               b: Array[OptTypes.ByteValue] = Array(OptTypes.byteValue(1: Byte)), s: Array[OptTypes.ShortValue] = Array(OptTypes.shortValue(1: Short)),
                               c: Array[OptTypes.CharValue] = Array(OptTypes.charValue('V')), z: Array[OptTypes.Flag] = Array(OptTypes.flag(true)),
                               m: Array[OptTypes.Cost] = Array(OptTypes.cost(Decimal64.One)), n: Array[OptTypes.Name] = Array(OptTypes.name("VVV")),
                               u: Array[OptTypes.Number] = Array(OptTypes.number(1)), a: Array[Array[OptTypes.Number]] = Array(Array(OptTypes.number(1))),
                               x: Array[OptTypes.Numbers] = Array(OptTypes.numbers(1, 2)))

case class OptOpaqueValues(c: Opt[OptTypes.Count] = Opt.empty, f: Opt[OptTypes.Flag] = Opt.empty, m: Opt[OptTypes.Cost] = Opt.empty,
                           l: Opt[1 | 2] = Opt.empty)

case class OptOpaquePrimitives(l: Opt[OptTypes.LongValue] = Opt.empty, d: Opt[OptTypes.DoubleValue] = Opt.empty, f: Opt[OptTypes.FloatValue] = Opt.empty,
                               b: Opt[OptTypes.ByteValue] = Opt.empty, s: Opt[OptTypes.ShortValue] = Opt.empty, c: Opt[OptTypes.CharValue] = Opt.empty)

case class OptOrIArray(x: IArray[Int] | Null = null):
  override def equals(that: Any): Boolean = that match
    case o: OptOrIArray => java.util.Arrays.equals(x.asInstanceOf[Array[Int]], o.x.asInstanceOf[Array[Int]])
    case _ => false

  override def hashCode(): Int = java.util.Arrays.hashCode(x.asInstanceOf[Array[Int]])

object OptIArrayTypes:
  opaque type Ids <: IArray[Int] = IArray[Int]

  def ids(xs: Int*): Ids = IArray(xs*)

  opaque type OptIds = Opt[IArray[Int]]

case class OptIArrays(i: Opt[IArray[Int]] = Opt.empty, s: Opt[IArray[String]] = Opt(OptIArrays.default),
                      a: Opt[IArray[IArray[Int]]] = Opt.empty, o: Opt[OptIArrayTypes.Ids] = Opt.empty)

object OptIArrays:
  val default: IArray[String] = IArray("VVV")

case class OptOfOption(x: Opt[Option[Int]])

case class OptionOfOpt(x: Option[Opt[Int]])

case class OptOfOptionItem(x: Opt[OptionItem])

case class OptionItem(x: Option[Int])

case class OptOpaque(s: OptTypes.Score)

case class OptOpaqueDefaults(s: OptTypes.Score = OptTypes.score(Opt(1)))

case class OptNaNDefaults(o: Opt[Decimal64] = Opt(Decimal64.NaN), a: Array[Opt[Decimal64]] = Array(Opt(Decimal64.NaN)),
                          c: Opt[OptTypes.Cost] = Opt(OptTypes.cost(Decimal64.NaN)))

case class OptArrayDefaults(i: Array[Opt[Int]] = Array(Opt(1)), z: Array[Opt[Boolean]] = Array(Opt(true), Opt.empty),
                            s: Array[Opt[String]] = Array(Opt("VVV")), m: Array[Opt[Decimal64]] = Array(Opt(Decimal64.One)))

case class OptSingle(x: Opt[Int])

case class OptUnions(x: Opt[Int] | Opt[Int], y: Opt[Int] | Opt[Int] = Opt(1))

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
      verifySer(make[IArray[Int | Null]], IArray[Int](1, 2), "[1,2]") // immutable arrays are covariant
      verifySer(make[IArray[1 | 2]], IArray[1 | 2](1, 2), "[1,2]")
      verifySer(make[IArray[Opt[Int]]], IArray(Opt(1), Opt.empty[Int]), "[1,null]")
      verifySer(make[IArray[Opt[Boolean]]], IArray(Opt(true), Opt.empty[Boolean]), "[true,null]")
      verifySer(make[IArray[Decimal64]], IArray(Decimal64.fromInt(1), Decimal64.Zero), "[1,0]")
      case class Primitives(i: IArray[Int] = IArray(1, 2), d: IArray[Double] = IArray(1.5), c: IArray[Opt[Int]] = IArray(Opt(1)))

      val codecOfPrimitives = make[Primitives](CodecMakerConfig.withTransientEmpty(false))
      verifySer(codecOfPrimitives, Primitives(IArray(1, 2), IArray(1.5), IArray(Opt(1))), "{}")
      verifySer(codecOfPrimitives, Primitives(IArray(1, 3), IArray(1.0), IArray(Opt(2))), """{"i":[1,3],"d":[1.0],"c":[2]}""")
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
      val codecOfUnions = make[IArrayUnions]
      verifySer(codecOfUnions, IArrayUnions(IArray[Int]()), "{}")
      readFromString("{}")(codecOfUnions).x.length shouldBe 0
      val codecOfOpaqueArrays = make[OpaqueArrayDefaults]
      verifySer(codecOfOpaqueArrays, OpaqueArrayDefaults(), "{}")
      verifySer(codecOfOpaqueArrays, OpaqueArrayDefaults(Array(OptTypes.count(2)), Array(OptTypes.longValue(2L)), Array(OptTypes.doubleValue(2.5)),
        Array(OptTypes.floatValue(2.5f)), Array(OptTypes.byteValue(2: Byte)), Array(OptTypes.shortValue(2: Short)), Array(OptTypes.charValue('W')),
        Array(OptTypes.flag(false)), Array(OptTypes.cost(Decimal64.Zero)), Array(OptTypes.name("WWW")), Array(OptTypes.number(2)),
        Array(Array(OptTypes.number(2))), Array(OptTypes.numbers(1, 3))),
        """{"i":[2],"l":[2],"d":[2.5],"f":[2.5],"b":[2],"s":[2],"c":["W"],"z":[false],"m":[0],"n":["WWW"],"u":[2],"a":[[2]],"x":[[1,3]]}""")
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
    "serialize and deserialize values of more than 254 different classes" in {
      case class Cell[R, C](n: Int)

      type Row[R] = (Cell[R, 0], Cell[R, 1], Cell[R, 2], Cell[R, 3], Cell[R, 4], Cell[R, 5], Cell[R, 6], Cell[R, 7],
        Cell[R, 8], Cell[R, 9], Cell[R, 10], Cell[R, 11], Cell[R, 12], Cell[R, 13], Cell[R, 14], Cell[R, 15])
      type Rows = (Row[0], Row[1], Row[2], Row[3], Row[4], Row[5], Row[6], Row[7], Row[8], Row[9], Row[10], Row[11], Row[12],
        Row[13], Row[14], Row[15])

      case class Table(rows: Rows, a: collection.immutable.ArraySeq[Cell[16, 0]], v: Vector[Cell[16, 1]], m: Map[String, Cell[16, 2]],
                       i: IArray[String], e: UnionEnum1.Value, l: Level, d: BigDecimal)

      val codecOfTable = make[Table](CodecMakerConfig.withBigDecimalPrecision(3))
      val rows = Tuple.fromArray(Array.tabulate(16)(r => Tuple.fromArray(Array.tabulate(16)(c => Cell(r * 16 + c)))))
      val jsonOfRows = (0 to 15).map(r => (0 to 15).map(c => s"""{"n":${r * 16 + c}}""").mkString("[", ",", "]")).mkString("[", ",", "]")
      verifySer(codecOfTable, Table(rows.asInstanceOf[Rows], collection.immutable.ArraySeq(Cell(1)), Vector(Cell(2)), Map("k" -> Cell(3)),
        IArray("VVV"), UnionEnum1.A, Level.LOW, BigDecimal("1.23")),
        s"""{"rows":$jsonOfRows,"a":[{"n":1}],"v":[{"n":2}],"m":{"k":{"n":3}},"i":["VVV"],"e":"A","l":"LOW","d":1.23}""")
      verifyDeserByCheck(codecOfTable, s"""{"rows":$jsonOfRows,"a":[{"n":1}],"i":["VVV"],"e":"A","l":"LOW","d":1.234}""",
        (x: Table) => {
          x.rows shouldBe rows
          x.a shouldBe collection.immutable.ArraySeq(Cell(1))
          x.v shouldBe Vector.empty
          x.m shouldBe Map.empty
          x.i.toList shouldBe List("VVV")
          x.e shouldBe UnionEnum1.A
          x.l shouldBe Level.LOW
          x.d shouldBe BigDecimal("1.23")
        })
      verifyDeserError(codecOfTable, s"""{"rows":$jsonOfRows,"a":[{}]}""", "missing required field \"n\", offset: 0x")
      verifyDeserError(codecOfTable, s"""{"rows":$jsonOfRows,"e":"B"}""", "illegal enum value \"B\", offset: 0x")
    }
    "don't generate codecs for union types, except unions of literals of the same type, with proper compilation error" in {
      assert(intercept[TestFailedException](assertCompiles {
        """type AB1 = "A" | "B" | 1
          |JsonCodecMaker.make[AB1]""".stripMargin
      }).getMessage.contains {
        """No implicit 'com.github.plokhotnyuk.jsoniter_scala.core.JsonValueCodec[_ >: scala.Nothing <: scala.Any]' defined for '"A" | "B" | 1'."""
      })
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
        given listCodec(using ord: Ordering[Int]): JsonValueCodec[List[String]] = make[List[String]]
        make[NullableItems]
      }, NullableItems(List("VVV", null)), """{"xs":["VVV",null]}""")
      verifySerDeser({
        given JsonValueCodec[String | Null] = make[String | Null]
        given listCodec[A](using codec: JsonValueCodec[A]): JsonValueCodec[List[A]] = NullableCodecs.listCodec(codec)
        make[NullableItems]
      }, NullableItems(List(null)), """{"xs":[null]}""")
      verifySerDeser({
        given listCodec(using ord: Ordering[Int]): JsonValueCodec[List[BigInt | Null]] =
          make[List[BigInt | Null]](CodecMakerConfig.withIsStringified(true))
        make[NullableBigInts]
      }, NullableBigInts(List(BigInt(1), null)), """{"xs":["1",null]}""")
      verifySerDeser({
        given itemCodec(using ord: Ordering[Int]): JsonValueCodec[NullableItem | Null] = make[NullableItem | Null]
        itemCodec
      }, NullableItem(null), """{"x":null}""")
      verifySerDeser({
        given stringCodec(using ord: Ordering[Int]): JsonValueCodec[String | Null] = make[String | Null]
        given listCodec[A](using codec: JsonValueCodec[A]): JsonValueCodec[List[A]] = NullableCodecs.listCodec(codec)
        make[NullableItems]
      }, NullableItems(List(null)), """{"xs":[null]}""")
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
      verifySer({
        given nullableCodec[A >: Null <: AnyRef]: JsonValueCodec[A] = NullableCodecs.anyCodec
        make[List[NullableItem | Null]]
      }, List(NullableItem("VVV"), null), """["NullableItem(VVV)","none"]""")
      verifySerDeser({
        object Codecs:
          given itemCodec: JsonValueCodec[CustomItem] = NullableCodecs.itemCodec("local:")
          given anyCodec[A]: JsonValueCodec[A] = NullableCodecs.anyCodec
          val codec: JsonValueCodec[CustomAndNullableItems] = make
        Codecs.codec
      }, CustomAndNullableItems(CustomItem("VVV"), CustomItem("WWW")), """{"x":"local:VVV","y":"local:WWW"}""")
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
      verifySer(make[List[Option[Int | Null]]](CodecMakerConfig.withEncodingOnly(true)), List(Some(1), Some(null), None), "[1,null,null]")
      verifySer(make[List[Option[Int] | Null]](CodecMakerConfig.withEncodingOnly(true)), List(Some(1), None, null), "[1,null,null]")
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
      verifySerDeser(make[Map[String | Null, Int]], Map("VVV" -> 1), """{"VVV":1}""")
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
        type RecursiveTuple = (Int, List[RecursiveTuple])
        given tupleCodec: JsonValueCodec[RecursiveTuple] = make[RecursiveTuple](CodecMakerConfig.withAllowRecursiveTypes(true))
        make[List[RecursiveTuple]](CodecMakerConfig.withAllowRecursiveTypes(true))
      }, List((1, List((2, Nil)))), "[[1,[[2,[]]]]]")
      verifySerDeser({
        given itemCodec: JsonValueCodec[NullableItem] = make[NullableItem | Null]
        itemCodec
      }, NullableItem("VVV"), """{"x":"VVV"}""")
      verifySerDeser({
        given stringCodec: JsonValueCodec[String] = make["A" | String | Null]
        stringCodec
      }, "VVV", "\"VVV\"")
      verifySer({
        given listCodec[A](using ev: Null <:< A): JsonValueCodec[List[A]] = NullableCodecs.anyCodec
        make[List[List[String]]]
      }, List(List("VVV")), """["List(VVV)"]""")
      verifySerDeser({
        given itemCodec: JsonCodec[CustomItem | Null] = NullableCodecs.keyAndValueCodec(NullableCodecs.noneCodec(CustomItem.codec))
        given listCodec[A](using codec: JsonCodec[A]): JsonValueCodec[List[A]] = NullableCodecs.listCodec(codec)
        make[CustomItems]
      }, CustomItems(List(CustomItem("VVV"))), """{"xs":["custom:VVV"]}""")
      verifySer({
        given JsonValueCodec[ChildTag & ParentTag & NullableTag1] = NullableCodecs.anyCodec
        make[List[ChildTag & NullableTag1]]
      }, List(ChildTags), """["tags"]""")
      verifySer({
        given JsonValueCodec[ChildTag & ParentTag & NullableTag1] = NullableCodecs.anyCodec
        make[EqualIntersections]
      }, EqualIntersections(ChildTags, null), """{"x":"tags","y":null}""")
      verifySer({
        given JsonValueCodec[List[(ChildTag & ParentTag & NullableTag1) | Null]] = NullableCodecs.anyCodec
        make[List[List[(ChildTag & NullableTag1) | Null]]]
      }, List(List(ChildTags, null)), """["List(tags, null)"]""")
      verifySer({
        given JsonValueCodec[(ChildTag & (NullableTag1 | NullableTag2)) | Int] = NullableCodecs.anyCodec
        make[List[EqualUnion]]
      }, List(EqualUnion(ChildTags), EqualUnion(1)), """[{"x":"tags"},{"x":"1"}]""")
      verifySer({
        given JsonValueCodec[((NullableTag1 | Null) & (NullableTag2 | Null)) | Int] = NullableCodecs.anyCodec
        make[List[(NullableTag1 & NullableTag2) | Null | Int]]
      }, List(NullableTags, null, 1), """["tags","none","1"]""")
      verifySer({
        given Writer[List[String | Null] & NullableTag1] = String.valueOf(_)
        given vectorCodec[A](using writer: Writer[A]): JsonValueCodec[Vector[A]] =
          NullableCodecs.mappedCodec(make[String], x => ???, xs => writer.write(xs.head))
        make[List[Vector[List[String] & NullableTag1]]]
      }, List(Vector(null)), """["null"]""")
      verifySerDeser({
        given itemsCodec: JsonValueCodec[List[NestedItem | Null]] with
          private val codec = make[List[NestedItem | Null]](CodecMakerConfig.withAllowRecursiveTypes(true))
          def decodeValue(in: JsonReader, default: List[NestedItem | Null]): List[NestedItem | Null] =
            codec.decodeValue(in, default)
          def encodeValue(x: List[NestedItem | Null], out: JsonWriter): Unit = codec.encodeValue(x, out)
          def nullValue: List[NestedItem | Null] = Nil
        itemsCodec
      }, List(NestedItem(List(NestedItem(Nil))), null), """[{"xs":[{}]},null]""")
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
    }
    "don't generate codecs when found implicit codecs are ambiguous or have different nullability" in {
      assert(intercept[TestFailedException](assertCompiles {
        """given codec1: JsonValueCodec[NullableItem] = JsonCodecMaker.make
          |given codec2: JsonValueCodec[NullableItem] = JsonCodecMaker.make
          |val codec: JsonValueCodec[NullableItem | Null] = JsonCodecMaker.make[NullableItem | Null]""".stripMargin
      }).getMessage.contains("Cannot use an implicit"))
      assert(intercept[TestFailedException](assertCompiles {
        """given JsonValueCodec[NullableItem | Null] = JsonCodecMaker.make[NullableItem | Null]
          |JsonCodecMaker.make[NullableAndNonNullableItems]""".stripMargin
      }).getMessage.contains("Please provide an implicitly accessible codec for it."))
      assert(intercept[TestFailedException](assertCompiles {
        """given JsonValueCodec[String] = JsonCodecMaker.make
          |given listCodec[A](using codec: JsonValueCodec[A]): JsonValueCodec[List[A]] = NullableCodecs.listCodec(codec)
          |JsonCodecMaker.make[NullableItems]""".stripMargin
      }).getMessage.contains("Please provide an implicitly accessible codec for it."))
      assert(intercept[TestFailedException](assertCompiles {
        """given JsonValueCodec[List[String]] = JsonCodecMaker.make
          |given listCodec[A](using codec: JsonValueCodec[A]): JsonValueCodec[List[A]] = NullableCodecs.listCodec(codec)
          |JsonCodecMaker.make[NullableNestedItems]""".stripMargin
      }).getMessage.contains("Please provide an implicitly accessible codec for it."))
      assert(intercept[TestFailedException](assertCompiles {
        """given itemCodec(using ord: Ordering[Int]): JsonValueCodec[NullableItem | Null] = JsonCodecMaker.make[NullableItem | Null]
          |JsonCodecMaker.make[NonNullableItem]""".stripMargin
      }).getMessage.contains("Please provide an implicitly accessible codec for it."))
      assert(intercept[TestFailedException](assertCompiles {
        """given JsonValueCodec[Int | List[String]] = ???
          |JsonCodecMaker.make[NullableUnionWithItems]""".stripMargin
      }).getMessage.contains("No implicit"))
      assert(intercept[TestFailedException](assertCompiles {
        """given JsonValueCodec[CustomItem | Null] = NullableCodecs.nullableCodec(CustomItem.codec)
          |given listCodec[A](using codec: JsonValueCodec[A]): JsonValueCodec[List[A]] = NullableCodecs.listCodec(codec)
          |JsonCodecMaker.make[CustomItems]""".stripMargin
      }).getMessage.contains("Please provide an implicitly accessible codec for it."))
      assert(intercept[TestFailedException](assertCompiles {
        """given listCodec[A](using codec: JsonValueCodec[A]): JsonValueCodec[List[A | Null]] =
          |  NullableCodecs.listCodec(NullableCodecs.nullableCodec(codec))
          |JsonCodecMaker.make[CustomItems]""".stripMargin
      }).getMessage.contains("Please provide an implicitly accessible codec for it."))
      assert(intercept[TestFailedException](assertCompiles {
        """given Names[NullableItem] = ItemNames
          |given listCodec[A](using names: Names[A]): JsonValueCodec[List[A]] =
          |  NullableCodecs.listCodec(NullableCodecs.namesCodec(names))
          |JsonCodecMaker.make[List[List[NullableItem | Null]]]""".stripMargin
      }).getMessage.contains("Please provide an implicitly accessible codec for it."))
      assert(intercept[TestFailedException](assertCompiles {
        """given listCodec[F[X] <: Iterable[X], A](using codec: JsonValueCodec[A]): JsonValueCodec[F[A]] =
          |  NullableCodecs.listCodec(codec).asInstanceOf[JsonValueCodec[F[A]]]
          |JsonCodecMaker.make[NullableCustomItems]""".stripMargin
      }).getMessage.contains("Please provide an implicitly accessible codec for it."))
      assert(intercept[TestFailedException](assertCompiles {
        """given itemCodec: JsonValueCodec[NullableItem | Null] = JsonCodecMaker.make[NullableItem | Null]
          |JsonCodecMaker.make[NonNullableItem]""".stripMargin
      }).getMessage.contains("No implicit 'com.github.plokhotnyuk.jsoniter_scala.core.JsonValueCodec[_ >: scala.Nothing <: scala.Any]' " +
        "defined for 'com.github.plokhotnyuk.jsoniter_scala.macros.NullableItem'. Please provide an implicitly accessible codec for it."))
      assert(intercept[TestFailedException](assertCompiles {
        """given meta: NullableStringMeta.type = NullableStringMeta
          |given stringCodec: JsonValueCodec[String] = JsonCodecMaker.make
          |given listCodec(using m: NullableMeta, codec: JsonValueCodec[m.T]): JsonValueCodec[List[m.T]] = NullableCodecs.listCodec(codec)
          |JsonCodecMaker.make[NullableItems]""".stripMargin
      }).getMessage.contains("Please provide an implicitly accessible codec for it."))
      assert(intercept[TestFailedException](assertCompiles {
        """given repr: (Repr[NullableItem] { type T = String | Null }) = nullableItemRepr
          |given stringCodec: JsonValueCodec[String] = JsonCodecMaker.make
          |given reprCodec[A, B](using r: Repr[A] { type T = B }, codec: JsonValueCodec[B]): JsonValueCodec[A] =
          |  NullableCodecs.mappedCodec(codec, r.pure, r.get)
          |JsonCodecMaker.make[List[NullableItem]]""".stripMargin
      }).getMessage.contains("Please provide an implicitly accessible codec for it."))
      assert(intercept[TestFailedException](assertCompiles {
        """given iterableCodec[A, F <: Iterable[A]](using codec: JsonValueCodec[A]): JsonValueCodec[F] =
          |  NullableCodecs.listCodec(codec).asInstanceOf[JsonValueCodec[F]]
          |JsonCodecMaker.make[NullableCustomItems]""".stripMargin
      }).getMessage.contains("Please provide an implicitly accessible codec for it."))
      assert(intercept[TestFailedException](assertCompiles {
        """given pairCodec[H, T <: Tuple](using codec: JsonValueCodec[H]): JsonValueCodec[H *: T] = ???
          |JsonCodecMaker.make[List[(CustomItem | Null, Int)]]""".stripMargin
      }).getMessage.contains("Please provide an implicitly accessible codec for it."))
      assert(intercept[TestFailedException](assertCompiles {
        """given itemCodec[A](using codec: JsonValueCodec[List[A]]): JsonValueCodec[A] = ???
          |JsonCodecMaker.make[List[NullableItem]](CodecMakerConfig.withDeriveNestedClasses(false))""".stripMargin
      }).getMessage.contains("diverging"))
      assert(intercept[TestFailedException](assertCompiles {
        """given JsonValueCodec[NullableItem] = JsonCodecMaker.make
          |inline given listCodec[A]: JsonValueCodec[List[A]] =
          |  NullableCodecs.listCodec(scala.compiletime.summonInline[JsonValueCodec[A]])
          |JsonCodecMaker.make[List[List[NullableItem | Null]]]""".stripMargin
      }).getMessage.contains("Please provide an implicitly accessible codec for it."))
      assert(intercept[TestFailedException](assertCompiles {
        """given JsonValueCodec[NullableItem] = JsonCodecMaker.make
          |inline given pairCodec[A, B]: JsonValueCodec[(A, B)] =
          |  NullableCodecs.pairCodec(scala.compiletime.summonInline[JsonValueCodec[A]], scala.compiletime.summonInline[JsonValueCodec[B]])
          |JsonCodecMaker.make[List[(NullableItem, NullableItem | Null)]]""".stripMargin
      }).getMessage.contains("Please provide an implicitly accessible codec for it."))
      assert(intercept[TestFailedException](assertCompiles {
        """given JsonValueCodec[NullableItem] = JsonCodecMaker.make
          |given listCodec[A](using codec: JsonValueCodec[A]): JsonValueCodec[List[A]] = NullableCodecs.listCodec(codec)
          |inline given listsCodec[A]: JsonValueCodec[List[List[A]]] =
          |  NullableCodecs.listCodec(scala.compiletime.summonInline[JsonValueCodec[List[A]]])
          |JsonCodecMaker.make[List[List[List[NullableItem | Null]]]]""".stripMargin
      }).getMessage.contains("Please provide an implicitly accessible codec for it."))
      assert(intercept[TestFailedException](assertCompiles {
        """inline given autoCodec[A]: JsonValueCodec[A] = JsonCodecMaker.make[A]
          |inline given listCodec[A]: JsonValueCodec[List[A]] =
          |  NullableCodecs.listCodec(scala.compiletime.summonInline[JsonValueCodec[A]])
          |JsonCodecMaker.make[List[List[NullableItem | Null]]]""".stripMargin
      }).getMessage.contains("Please provide an implicitly accessible codec for it."))
      assert(intercept[TestFailedException](assertCompiles {
        """given JsonValueCodec[NullableItem] = JsonCodecMaker.make
          |implicit class CodecOps[A](codec: JsonValueCodec[A]):
          |  def toListCodec: JsonValueCodec[List[A]] = NullableCodecs.listCodec(codec)
          |inline given listCodec[A]: JsonValueCodec[List[A]] = scala.compiletime.summonInline[JsonValueCodec[A]].toListCodec
          |JsonCodecMaker.make[List[List[NullableItem | Null]]]""".stripMargin
      }).getMessage.contains("Please provide an implicitly accessible codec for it."))
      assert(intercept[TestFailedException](assertCompiles {
        """inline given listCodec[A]: JsonValueCodec[List[A]] =
          |  NullableCodecs.listCodec(NullableCodecs.productCodec(scala.compiletime.summonInline[Mirror.ProductOf[A]]))
          |JsonCodecMaker.make[List[List[NullableItem | Null]]]""".stripMargin
      }).getMessage.contains("it requires an instance of `Mirror`"))
      assert(intercept[TestFailedException](assertCompiles {
        """import NullableInheritedCodecWithParam.given
          |JsonCodecMaker.make[List[ItemWithInheritedCodecWithParam]]""".stripMargin
      }).getMessage.contains("Cannot use an implicit"))
      assert(intercept[TestFailedException](assertCompiles {
        """given itemsCodec: JsonValueCodec[List[CustomItem | Null]] =
          |  NullableCodecs.listCodec(NullableCodecs.nullableCodec(CustomItem.codec))
          |JsonCodecMaker.make[CustomItems]""".stripMargin
      }).getMessage.contains("No implicit 'com.github.plokhotnyuk.jsoniter_scala.core.JsonValueCodec[_ >: scala.Nothing <: scala.Any]' " +
        "defined for 'scala.collection.immutable.List[com.github.plokhotnyuk.jsoniter_scala.macros.CustomItem]'. Please provide an implicitly accessible codec for it."))
      assert(intercept[TestFailedException](assertCompiles {
        """given JsonCodec[CustomItem] = NullableCodecs.keyAndValueCodec(CustomItem.codec)
          |given listCodec[A](using codec: JsonCodec[A]): JsonValueCodec[List[A]] =
          |  NullableCodecs.listCodec(codec)
          |JsonCodecMaker.make[NullableCustomItems]""".stripMargin
      }).getMessage.contains("Please provide an implicitly accessible codec for it."))
      assert(intercept[TestFailedException](assertCompiles {
        """given JsonCodec[CustomItem] = NullableCodecs.keyAndValueCodec(CustomItem.codec)
          |given listCodec[A](using codec: JsonValueCodec[A] & JsonKeyCodec[A]): JsonValueCodec[List[A]] =
          |  NullableCodecs.listCodec(codec)
          |JsonCodecMaker.make[NullableCustomItems]""".stripMargin
      }).getMessage.contains("Please provide an implicitly accessible codec for it."))
      // Before Scala 3.7 a hidden codec can be detected but cannot be used
      val canUseHiddenCodecs = typeChecks("(q: scala.quoted.Quotes) => (tpe: q.reflect.TypeRepr) => q.reflect.Implicits.searchIgnoring(tpe)()")
      typeCheckErrors {
        """object Codecs:
          |  given (using Ordering[Int]): JsonValueCodec[CustomItem | Null] = NullableCodecs.noneCodec(CustomItem.codec)
          |  given JsonValueCodec[CustomItem] = NullableCodecs.itemCodec("outer:")
          |  val codec: JsonValueCodec[NullableCustomItem] = JsonCodecMaker.make""".stripMargin
      }.exists(_.message.contains("Cannot use an implicit")) shouldBe !canUseHiddenCodecs
      typeCheckErrors {
        """object Codecs:
          |  given JsonValueCodec[NullableItem] = JsonCodecMaker.make[NullableItem](CodecMakerConfig.withTransientNull(true))
          |  object Nested:
          |    given JsonValueCodec[NullableItem | Null] = JsonCodecMaker.make[NullableItem | Null]""".stripMargin
      }.exists(_.message.contains("Cannot use an implicit")) shouldBe !canUseHiddenCodecs
      typeCheckErrors {
        """class Codecs:
          |  case class Item(x: String)
          |  given JsonValueCodec[Item] = NullableCodecs.anyCodec
          |  object Nested:
          |    given nullableCodec: JsonValueCodec[Item | Null] = JsonCodecMaker.make[Item | Null]""".stripMargin
      }.exists(_.message.contains("Cannot use an implicit")) shouldBe !canUseHiddenCodecs
      typeCheckErrors {
        """given itemCodec: JsonValueCodec[ItemWithDefaultParamOfCodec | Null] =
          |  JsonCodecMaker.make[ItemWithDefaultParamOfCodec | Null]""".stripMargin
      }.exists(_.message.contains("Cannot use an implicit")) shouldBe !canUseHiddenCodecs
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
      verifySer(make[OptLiteralDefaults](CodecMakerConfig.withTransientNone(false)), OptLiteralDefaults(Opt.empty), """{"s":null}""")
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
      verifySerDeser(make[List[OptUnions]], List(OptUnions(empty), OptUnions(Opt(2), Opt(3))), """[{},{"x":2,"y":3}]""")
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
      val codecOfOpaques = make[OptOpaqueValues]
      verifySerDeser(codecOfOpaques, OptOpaqueValues(Opt(OptTypes.count(1)), Opt(OptTypes.flag(true)), Opt(OptTypes.cost(Decimal64.One)), Opt(2)),
        """{"c":1,"f":true,"m":1,"l":2}""")
      verifySerDeser(codecOfOpaques, OptOpaqueValues(), "{}")
      verifyDeser(codecOfOpaques, OptOpaqueValues(), """{"c":null,"f":null,"m":null,"l":null}""")
      verifyDeserError(codecOfOpaques, """{"c":-2147483648}""", "illegal value, offset: 0x0000000f")
      val codecOfOpaquePrimitives = make[OptOpaquePrimitives]
      verifySerDeser(codecOfOpaquePrimitives, OptOpaquePrimitives(Opt(OptTypes.longValue(1L)), Opt(OptTypes.doubleValue(1.5)), Opt(OptTypes.floatValue(1.5f)),
        Opt(OptTypes.byteValue(1: Byte)), Opt(OptTypes.shortValue(1: Short)), Opt(OptTypes.charValue('a'))),
        """{"l":1,"d":1.5,"f":1.5,"b":1,"s":1,"c":"a"}""")
      verifySerDeser(codecOfOpaquePrimitives, OptOpaquePrimitives(), "{}")
      verifyDeserError(codecOfOpaquePrimitives, """{"l":-9223372036854775808}""", "illegal value")
      verifyDeserError(codecOfOpaquePrimitives, """{"d":-1.7976931348623157E308}""", "illegal value")
      verifyDeserError(codecOfOpaquePrimitives, """{"f":-3.4028235E38}""", "illegal value")
      verifyDeserError(codecOfOpaquePrimitives, """{"b":-128}""", "illegal value")
      verifyDeserError(codecOfOpaquePrimitives, """{"s":-32768}""", "illegal value")
      verifyDeserError(codecOfOpaquePrimitives, """{"c":"\uffff"}""", "illegal value")
      verifySerDeser({
        given JsonValueCodec[Opt[Option[Int]]] = new JsonValueCodec[Opt[Option[Int]]] {
          def decodeValue(in: JsonReader, default: Opt[Option[Int]]): Opt[Option[Int]] =
            val x = in.readInt()
            Opt(if (x == -1) None else Some(x))

          def encodeValue(x: Opt[Option[Int]], out: JsonWriter): Unit = out.writeVal(x.get.getOrElse(-1))

          def nullValue: Opt[Option[Int]] = Opt.empty
        }
        make[List[OptOfOption]]
      }, List(OptOfOption(Opt.empty), OptOfOption(Opt(None)), OptOfOption(Opt(Some(1)))), """[{},{"x":-1},{"x":1}]""")
      verifySerDeser(make[List[OptOrIArray]], List(OptOrIArray(), OptOrIArray(IArray(1, 2))), """[{},{"x":[1,2]}]""")
      val codecOfIArrays = make[OptIArrays]
      verifySerDeser(codecOfIArrays, OptIArrays(), "{}")
      verifyDeser(codecOfIArrays, OptIArrays(), """{"i":null,"s":null,"a":null,"o":null}""")
      verifySer(make[OptIArrays](CodecMakerConfig.withTransientNone(false).withTransientDefault(false)), OptIArrays(),
        """{"i":null,"s":["VVV"],"a":null,"o":null}""")
      verifySer(codecOfIArrays, OptIArrays(Opt(IArray[Int]()), Opt.empty), """{"i":[]}""")
      val jsonOfIArrays = """{"i":[1,2],"s":["WWW"],"a":[[1],[]],"o":[3]}"""
      val iArrays = readFromString(jsonOfIArrays)(using codecOfIArrays)
      iArrays.i.get.toList shouldBe List(1, 2)
      iArrays.o.get.toList shouldBe List(3)
      verifySer(codecOfIArrays, iArrays, jsonOfIArrays)
      verifyDeserError(codecOfIArrays, """{"i":[1,x]}""", "illegal number, offset: 0x00000008")
      verifySer(make[List[Opt[IArray[Int]]]], List(Opt(IArray(1)), Opt.empty), "[[1],null]")
      verifySer(make[OptNaNDefaults], OptNaNDefaults(), "{}")
      verifySer(make[OptNaNDefaults](CodecMakerConfig.withTransientNone(false)), OptNaNDefaults(), "{}")
      verifySer(make[OptNaNDefaults], OptNaNDefaults(Opt(Decimal64.One), Array(Opt(Decimal64.One)), Opt(OptTypes.cost(Decimal64.One))),
        """{"o":1,"a":[1],"c":1}""")
    }
    "don't generate codecs for Opt with unsupported or recursive types" in {
      List(
        typeCheckErrors("object Types { opaque type Price = Decimal64 }; JsonCodecMaker.make[Opt[Types.Price]]"),
        typeCheckErrors("object Types { opaque type Price = Decimal64 }; case class Item(p: Opt[Types.Price]); JsonCodecMaker.make[Item]"),
        typeCheckErrors("object Types { opaque type Price = Decimal64 }; JsonCodecMaker.make[Opt[Types.Price]](CodecMakerConfig.withEncodingOnly(true))")
      ).foreach { errors =>
        errors.map(_.message).mkString should include("Opt[Types.Price]'. 'Opt' supports only reference types, 'IArray', named tuples, " +
          "'Decimal64', primitive types except 'Unit', and opaque types that have any of them as an upper bound, like " +
          "'opaque type Id <: Int = Int'.")
      }
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[Opt[Opt[Int]]]"""
      }).getMessage.contains("No implicit 'com.github.plokhotnyuk.jsoniter_scala.core.JsonValueCodec[_ >: scala.Nothing <: scala.Any]' defined for"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[OptRecursive]"""
      }).getMessage.contains("Recursive type(s) detected"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[Array[Opt[IArray[Int]]]]"""
      }).getMessage.contains("Arrays of 'com.github.plokhotnyuk.jsoniter_scala.opt.Opt"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[IArray[Opt[IArray[Int]]]]"""
      }).getMessage.contains("Arrays of 'com.github.plokhotnyuk.jsoniter_scala.opt.Opt"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[Array[OptIArrayTypes.OptIds]]"""
      }).getMessage.contains("Arrays of 'com.github.plokhotnyuk.jsoniter_scala.macros.OptIArrayTypes.OptIds"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[IArray[OptIArrayTypes.OptIds]]"""
      }).getMessage.contains("Arrays of 'com.github.plokhotnyuk.jsoniter_scala.macros.OptIArrayTypes.OptIds"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[List[Opt[Int] | Null]]"""
      }).getMessage.contains("Cannot distinguish different empty values of"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[List[Opt[Option[Int]]]]"""
      }).getMessage.contains("Cannot distinguish different empty values of"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[List[Option[Opt[Int]]]]"""
      }).getMessage.contains("Cannot distinguish different empty values of"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[OptOfOption]"""
      }).getMessage.contains("Cannot distinguish different empty values of"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[OptionOfOpt]"""
      }).getMessage.contains("Cannot distinguish different empty values of"))
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[OptOfOptionItem](CodecMakerConfig.withInlineOneValueClasses(true))"""
      }).getMessage.contains("Cannot distinguish different empty values of"))
      verifySerDeser(make[OptOfOptionItem], OptOfOptionItem(Opt(OptionItem(None))), """{"x":{}}""")
      verifySer(make[OptOfOption](CodecMakerConfig.withEncodingOnly(true)), OptOfOption(Opt(None)), """{"x":null}""")
    }
  }
}
