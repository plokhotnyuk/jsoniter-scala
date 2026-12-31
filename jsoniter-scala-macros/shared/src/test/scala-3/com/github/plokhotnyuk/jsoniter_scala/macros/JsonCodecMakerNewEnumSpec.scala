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
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros.JsonCodecMaker._
import org.scalatest.exceptions.TestFailedException
import scala.annotation.switch
import scala.collection.immutable.ArraySeq
import scala.util.hashing.MurmurHash3

enum TrafficLight:
  case Red, Yellow, Green

enum Java extends Enum[Java]: // extends Java enum
  case `JDK-11`, `JDK-17`, `JDK-21`

enum Color(val rgb: Int):
  case Red   extends Color(0xFF0000)
  case Green extends Color(0x00FF00)
  case Blue  extends Color(0x0000FF)

enum MediaType(name: String):
  case `text/json` extends MediaType("text/json")
  case `text/html` extends MediaType("text/html")
  case `application/jpeg` extends MediaType("application/jpeg")

enum ColorADT(val rgb: Int):
  case Red   extends ColorADT(0xFF0000)
  case Green extends ColorADT(0x00FF00)
  case Blue  extends ColorADT(0x0000FF)
  case Mix(mix: Int) extends ColorADT(mix)

enum Planet(mass: Double, radius: Double) {
  private final val G = 6.67300E-11

  def surfaceGravity: Double = G * mass / (radius * radius)

  def surfaceWeight(otherMass: Double): Double = otherMass * surfaceGravity

  case Mercury extends Planet(3.303e+23, 2.4397e6)
  case Venus   extends Planet(4.869e+24, 6.0518e6)
  case Earth   extends Planet(5.976e+24, 6.37814e6)
  case Mars    extends Planet(6.421e+23, 3.3972e6)
  case Jupiter extends Planet(1.9e+27,   7.1492e7)
  case Saturn  extends Planet(5.688e+26, 6.0268e7)
  case Uranus  extends Planet(8.686e+25, 2.5559e7)
  case Neptune extends Planet(1.024e+26, 2.4746e7)
}

enum GEnum[A]:
  case IsDir(path: String) extends GEnum[Boolean]
  case Exists(path: String) extends GEnum[Boolean]
  case ReadBytes(path: String) extends GEnum[Seq[Byte]]
  case CopyOver(src: Seq[Byte], path: String) extends GEnum[Int]

enum FruitEnum[T <: FruitEnum[T]]:
  case Apple(family: String) extends FruitEnum[Apple]
  case Orange(color: Int) extends FruitEnum[Orange]

case class FruitEnumBasket[T <: FruitEnum[T]](fruits: List[T])

enum FooEnum[A[_]]:
  case Bar[A[_]](a: A[Int]) extends FooEnum[A]
  case Baz[A[_]](a: A[String]) extends FooEnum[A]

trait Mix

enum MyEnum(val value: String):
  case Mixed extends MyEnum("item1") with Mix
  case Simple extends MyEnum("item2")

enum LinkedList[+T]:
  case End
  case Node(value: T, next: LinkedList[T])

enum Side:
  @named("0") case Buy
  @named("1") case Sell

enum JavaColor(val rgb: Int) extends Enum[JavaColor]: // extends Java enum
  @named("r") case Red extends JavaColor(0xFF0000)
  @named("🟩") case Green extends JavaColor(0x00FF00)
  case Blue extends JavaColor(0x0000FF)

enum DuplicatedNamedJava extends Enum[DuplicatedNamedJava]:
  @named("x") @named("y") case A

enum CollidedNamedJava extends Enum[CollidedNamedJava]:
  @named("B") case A
  case B

object NamedConsts:
  final val X = "x"
  inline val Y = "y"

enum ConstNamedJava extends Enum[ConstNamedJava]:
  @named(NamedConsts.X) case A
  @named(NamedConsts.Y) case B
  @named(name = "z") case C
  @named(name = NamedConsts.X + "1") case D

enum ConstNamed:
  @named(NamedConsts.X) case A
  @named(name = "z") case B(@named(NamedConsts.Y) i: Int, @named(name = "s") j: Int)

enum ClientOut(@transient val tpe: String):
  @named("p") case Ping(@named("l") timestamp: Long) extends ClientOut("p")
  @named("m") case Move(@named("m") move: Long) extends ClientOut("m")

class NestedEnums:
  enum Shape:
    case Circle(radius: Int = 1)
    case Empty

  val codec: JsonValueCodec[List[Shape]] = make

class JsonCodecMakerNewEnumSpec extends VerifyingSpec {
  "JsonCodecMaker.make generate codecs which" should {
    "serialize and deserialize Scala3 enums" in {
      verifySerDeser(make[List[TrafficLight]],
        List(TrafficLight.Red, TrafficLight.Yellow, TrafficLight.Green),
        """[{"type":"Red"},{"type":"Yellow"},{"type":"Green"}]""")
      verifySerDeser(make[List[TrafficLight]](CodecMakerConfig.withDiscriminatorFieldName(None)),
        List(TrafficLight.Red, TrafficLight.Yellow, TrafficLight.Green), """["Red","Yellow","Green"]""")
      verifySerDeser(make[List[TrafficLight]](CodecMakerConfig
        .withAdtLeafClassNameMapper(x => JsonCodecMaker.simpleClassName(x) match {
          case "Red" => "🟥"
          case "Yellow" => "🟨"
          case "Green" => "🟩"
        }).withDiscriminatorFieldName(None)),
        List(TrafficLight.Red, TrafficLight.Yellow, TrafficLight.Green), """["🟥","🟨","🟩"]""")
      verifySerDeser(make[List[TrafficLight]](CodecMakerConfig
        .withAdtLeafClassNameMapper(x => x).withDiscriminatorFieldName(None)),
        List(TrafficLight.Red, TrafficLight.Yellow, TrafficLight.Green),
        """["com.github.plokhotnyuk.jsoniter_scala.macros.TrafficLight.Red","com.github.plokhotnyuk.jsoniter_scala.macros.TrafficLight.Yellow","com.github.plokhotnyuk.jsoniter_scala.macros.TrafficLight.Green"]""")
    }
    "serialize and deserialize Scala3 enums that extend java.lang.Enum" in {
      verifySerDeser(make[List[Java]],
        List(Java.`JDK-21`, Java.`JDK-17`, Java.`JDK-11`), """["JDK-21","JDK-17","JDK-11"]""")
      verifySerDeser(make[List[Java]](CodecMakerConfig.withJavaEnumValueNameMapper(JsonCodecMaker.`enforce-kebab-case`)),
        List(Java.`JDK-21`, Java.`JDK-17`, Java.`JDK-11`), """["jdk-21","jdk-17","jdk-11"]""")
    }
    "serialize and deserialize Scala3 enums with mixed types" in {
      verifySerDeser(make[List[MyEnum]],
        List(MyEnum.Mixed, MyEnum.Simple), """[{"type":"Mixed"},{"type":"Simple"}]""")
      verifySerDeser(make[List[MyEnum]](CodecMakerConfig.withDiscriminatorFieldName(None)),
        List(MyEnum.Mixed, MyEnum.Simple), """["Mixed","Simple"]""")
    }
    "serialize and deserialize Scala3 enums with parameters" in {
      verifySerDeser(make[List[Color]](CodecMakerConfig.withDiscriminatorFieldName(None)),
        List(Color.Red, Color.Green, Color.Blue), """["Red","Green","Blue"]""")
    }
    "serialize and deserialize Scala3 enums with multiple parameters" in {
      verifySerDeser(make[List[Planet]](CodecMakerConfig.withDiscriminatorFieldName(None)),
        List(Planet.Mercury, Planet.Mars), """["Mercury","Mars"]""")
    }
    "serialize and deserialize Scala3 enums nested in classes" in {
      val nested = new NestedEnums
      val obj = List(nested.Shape.Circle(), nested.Shape.Circle(2), nested.Shape.Empty)
      verifySerDeser(nested.codec, obj, """[{"type":"Circle"},{"type":"Circle","radius":2},{"type":"Empty"}]""")
      verifySerDeser(make[List[nested.Shape]](CodecMakerConfig.withDiscriminatorFieldName(None)), obj,
        """[{"Circle":{}},{"Circle":{"radius":2}},"Empty"]""")
    }
    "serialize and deserialize Scala3 enums using a custom codec" in {
      given codecOfMediaType: JsonValueCodec[MediaType] = new JsonValueCodec[MediaType] {
        override val nullValue: MediaType = null

        override def decodeValue(in: JsonReader, default: MediaType): MediaType = in.readByte() match {
          case 0 => MediaType.`text/json`
          case 1 => MediaType.`text/html`
          case 2 => MediaType.`application/jpeg`
          case x => in.decodeError(s"unexpected number value: $x")
        }

        override def encodeValue(x: MediaType, out: JsonWriter): Unit = out.writeVal(x.ordinal)
      }
      verifySerDeser[List[MediaType]](make[List[MediaType]],
        List(MediaType.`text/json`, MediaType.`text/html`, MediaType.`application/jpeg`), """[0,1,2]""")

      case class Media(m: MediaType, ms: Option[MediaType])

      verifySerDeser(make[Media](CodecMakerConfig.withDeriveNestedClasses(false)),
        Media(MediaType.`text/html`, Some(MediaType.`application/jpeg`)), """{"m":1,"ms":2}""")
    }
    "serialize and deserialize Scala3 enum ADTs" in {
      verifySerDeser(make[List[ColorADT]], List(ColorADT.Red, ColorADT.Green, ColorADT.Mix(0)),
        """[{"type":"Red"},{"type":"Green"},{"type":"Mix","mix":0}]""")
      verifySerDeser(make[List[ColorADT]](CodecMakerConfig.withDiscriminatorFieldName(None)),
        List(ColorADT.Red, ColorADT.Green, ColorADT.Mix(0)), """["Red","Green",{"Mix":{"mix":0}}]""")
      verifySerDeser(make[ColorADT](CodecMakerConfig.withDeriveNestedClasses(false)), ColorADT.Mix(0),
        """{"type":"Mix","mix":0}""")
      verifySerDeser(make[ColorADT](CodecMakerConfig.withDeriveNestedClasses(false).withDiscriminatorFieldName(None)),
        ColorADT.Red, """"Red"""")
    }
    "serialize and deserialize Scala3 generic enum ADTs" in {
      verifySerDeser(make[Array[GEnum[?]]],
        Array(GEnum.Exists("WWW"), GEnum.ReadBytes("QQQ"), GEnum.CopyOver(ArraySeq.unsafeWrapArray("AAA".getBytes(UTF_8)), "OOO")),
        """[{"type":"Exists","path":"WWW"},{"type":"ReadBytes","path":"QQQ"},{"type":"CopyOver","src":[65,65,65],"path":"OOO"}]""")

      sealed trait Wrapped[A]

      case class Items[A](x: A) extends Wrapped[List[A]] // the type argument is resolved from the nested one

      verifySerDeser(make[List[Wrapped[List[Int]]]], List[Wrapped[List[Int]]](Items(1)), """[{"type":"Items","x":1}]""")
    }
    "serialize and deserialize enum ADTs with self-recursive (aka F-bounded) types" in {
      val oneFruit: FruitEnumBasket[FruitEnum.Apple] = FruitEnumBasket(List(FruitEnum.Apple("golden")))
      val twoFruits: FruitEnumBasket[FruitEnum.Apple] = oneFruit.copy(fruits = oneFruit.fruits :+ FruitEnum.Apple("red"))
      assert(intercept[TestFailedException](assertCompiles {
        """oneFruit.copy(fruits = oneFruit.fruits :+ FruitEnum.Orange(0))"""
      }).getMessage.contains("Found:    com.github.plokhotnyuk.jsoniter_scala.macros.FruitEnum.Orange\nRequired: com.github.plokhotnyuk.jsoniter_scala.macros.FruitEnum.Apple"))
      verifySerDeser(make[FruitEnumBasket[FruitEnum.Apple]], twoFruits,
        """{"fruits":[{"family":"golden"},{"family":"red"}]}""")
      verifySerDeser(make[FruitEnumBasket[FruitEnum.Orange]], FruitEnumBasket(List(FruitEnum.Orange(1), FruitEnum.Orange(2))),
        """{"fruits":[{"color":1},{"color":2}]}""")
    }
    "serialize and deserialize higher-kinded enum ADTs" in {
      verifySerDeser(make[List[FooEnum[Option]]], List(FooEnum.Bar[Option](Some(1)), FooEnum.Baz[Option](Some("VVV"))),
        """[{"type":"Bar","a":1},{"type":"Baz","a":"VVV"}]""")
    }
    "serialize and deserialize Scala3 enums with cases that use named annotation" in {
      verifySerDeser(makeWithoutDiscriminator[List[Side]], List(Side.Buy, Side.Sell), """["0","1"]""")
    }
    "serialize and deserialize Scala3 enums that extend java.lang.Enum with cases that use named annotation" in {
      case class Colors(c: JavaColor, oc: Option[JavaColor])

      val codecOfColors = make[List[JavaColor]]
      verifySerDeser(codecOfColors, List(JavaColor.Red, JavaColor.Green, JavaColor.Blue), """["r","🟩","Blue"]""")
      verifyDeserError(codecOfColors, """["Red"]""", """illegal enum value "Red", offset: 0x00000005""")
      verifySerDeser(make[List[JavaColor]](CodecMakerConfig.withJavaEnumValueNameMapper(JsonCodecMaker.`enforce-kebab-case`)),
        List(JavaColor.Red, JavaColor.Green, JavaColor.Blue), """["r","🟩","blue"]""")
      verifySerDeser(make[Colors], Colors(JavaColor.Red, Some(JavaColor.Green)), """{"c":"r","oc":"🟩"}""")
      verifySerDeser(make[Map[JavaColor, Int]], Map(JavaColor.Red -> 1, JavaColor.Green -> 2, JavaColor.Blue -> 3),
        """{"r":1,"🟩":2,"Blue":3}""")
    }
    "serialize and deserialize Scala3 enums with constants and named arguments in named annotations" in {
      verifySerDeser(make[List[ConstNamedJava]],
        List(ConstNamedJava.A, ConstNamedJava.B, ConstNamedJava.C, ConstNamedJava.D), """["x","y","z","x1"]""")
      verifySerDeser(makeWithoutDiscriminator[List[ConstNamed]], List(ConstNamed.A, ConstNamed.B(1, 2)),
        """["x",{"z":{"y":1,"s":2}}]""")
    }
    "don't generate codecs for Scala3 enums that extend java.lang.Enum with duplicated named annotations or JSON values" in {
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[DuplicatedNamedJava]"""
      }).getMessage.contains {
        "Duplicated 'com.github.plokhotnyuk.jsoniter_scala.macros.named' defined for " +
          "'com.github.plokhotnyuk.jsoniter_scala.macros.DuplicatedNamedJava.A'."
      })
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[CollidedNamedJava]"""
      }).getMessage.contains {
        "Duplicated JSON value(s) defined for 'com.github.plokhotnyuk.jsoniter_scala.macros.CollidedNamedJava': 'B'."
      })
    }
    "serialize and deserialize Scala3 enums with a transient field" in {
      verifySerDeser(make[List[ClientOut]](CodecMakerConfig.withDiscriminatorFieldName(Some("t"))),
        List(ClientOut.Ping(1), ClientOut.Move(1)), """[{"t":"p","l":1},{"t":"m","m":1}]""")
    }
    "serialize and deserialize recursive Scala3 enums if it is allowed" in {
      verifySerDeser(make[LinkedList[Int]](CodecMakerConfig.withAllowRecursiveTypes(true)),
        LinkedList.Node(2, LinkedList.Node(1, LinkedList.End)),
        """{"type":"Node","value":2,"next":{"type":"Node","value":1,"next":{"type":"End"}}}""")
      verifySerDeser(make[LinkedList[Int]](CodecMakerConfig.withAllowRecursiveTypes(true).withDeriveNestedClasses(false)),
        LinkedList.Node(2, LinkedList.Node(1, LinkedList.End)),
        """{"type":"Node","value":2,"next":{"type":"Node","value":1,"next":{"type":"End"}}}""")
    }
    "don't generate codecs for recursive Scala3 enums by default" in {
      assert(intercept[TestFailedException](assertCompiles {
        """JsonCodecMaker.make[LinkedList[Int]]""".stripMargin
      }).getMessage.contains {
        """Recursive type(s) detected: 'com.github.plokhotnyuk.jsoniter_scala.macros.LinkedList[scala.Int]',
          |'com.github.plokhotnyuk.jsoniter_scala.macros.LinkedList.Node[scala.Int]'.
          |Please consider using a custom implicitly accessible codec for this
          |type to control the level of recursion or turn on the
          |'com.github.plokhotnyuk.jsoniter_scala.macros.CodecMakerConfig.allowRecursiveTypes' for the trusted input
          |that will not exceed the thread stack size.""".stripMargin.replace('\n', ' ')
      })
    }
    "don't generate codecs for nested Scala3 enums without implicit codecs when derivation of nested classes is turned off" in {
      def message(tpe: String): String =
        s"No implicit 'com.github.plokhotnyuk.jsoniter_scala.core.JsonValueCodec[_ >: scala.Nothing <: scala.Any]' defined for '$tpe'. " +
          "Please provide an implicitly accessible codec for it or turn on the " +
          "'com.github.plokhotnyuk.jsoniter_scala.macros.CodecMakerConfig.deriveNestedClasses' option."

      assert(intercept[TestFailedException](assertCompiles {
        """case class Outer(tl: TrafficLight)
          |
          |JsonCodecMaker.make[Outer](CodecMakerConfig.withDeriveNestedClasses(false))""".stripMargin
      }).getMessage.contains(message("com.github.plokhotnyuk.jsoniter_scala.macros.TrafficLight")))
      assert(intercept[TestFailedException](assertCompiles {
        """case class Outer(c: List[ColorADT])
          |
          |JsonCodecMaker.make[Outer](CodecMakerConfig.withDeriveNestedClasses(false))""".stripMargin
      }).getMessage.contains(message("com.github.plokhotnyuk.jsoniter_scala.macros.ColorADT")))
      assert(intercept[TestFailedException](assertCompiles {
        """case class Outer(j: Java)
          |
          |JsonCodecMaker.make[Outer](CodecMakerConfig.withDeriveNestedClasses(false))""".stripMargin
      }).getMessage.contains(message("com.github.plokhotnyuk.jsoniter_scala.macros.Java")))
      assert(intercept[TestFailedException](assertCompiles {
        """case class Outer(tl: TrafficLight)
          |
          |JsonCodecMaker.make[Outer](CodecMakerConfig.withDeriveNestedClasses(false).withEncodingOnly(true))""".stripMargin
      }).getMessage.contains(message("com.github.plokhotnyuk.jsoniter_scala.macros.TrafficLight")))
      assert(intercept[TestFailedException](assertCompiles {
        """case class Outer(m: ColorADT.Mix)
          |
          |JsonCodecMaker.make[Outer](CodecMakerConfig.withDeriveNestedClasses(false))""".stripMargin
      }).getMessage.contains(message("com.github.plokhotnyuk.jsoniter_scala.macros.ColorADT.Mix")))
    }
  }
}