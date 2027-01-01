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
import com.github.plokhotnyuk.jsoniter_scala.decimal64._
import com.github.plokhotnyuk.jsoniter_scala.macros._
import com.github.plokhotnyuk.jsoniter_scala.opt._
import java.time._
import java.util.UUID

object KnownIssuesSpec {
  sealed abstract class Version

  object Version {
    case object `8.10` extends Version

    case object `9.10` extends Version
  }

  object Types {
    opaque type Cents = Long

    object Cents {
      def apply(x: Long): Cents = x

      given codec: JsonValueCodec[Cents] = new JsonValueCodec[Cents] {
        def decodeValue(in: JsonReader, default: Cents): Cents = in.readStringAsLong()

        def encodeValue(x: Cents, out: JsonWriter): Unit = out.writeValAsString(x)

        def nullValue: Cents = 0
      }
    }

    val inner: JsonValueCodec[List[Cents]] = JsonCodecMaker.make

    val innerWithImport: JsonValueCodec[List[Cents]] = {
      import Cents.codec
      JsonCodecMaker.make
    }
  }

  val step = 2

  case class Message(name: String | Null, date: LocalDate | Null = null)

  case class Ids(value: Int)
}

/** Checks claims of `project/known-issues.md`. */
class KnownIssuesSpec extends DocsSpec {
  import KnownIssuesSpec._

  "Known issues" should {
    "tell the truth about escaped characters" in {
      // the first character is escaped
      def isEscapeParsed[A](x: A)(using JsonValueCodec[A]): Boolean = {
        val json = writeToString(x)
        isParsed[A](json) shouldBe true
        isParsed[A](s"\"\\u00${json.charAt(1).toInt.toHexString}${json.substring(2)}")
      }

      isEscapeParsed("x")(using JsonCodecMaker.make) shouldBe true
      isEscapeParsed('x')(using JsonCodecMaker.make) shouldBe true
      isEscapeParsed(new UUID(0, 0))(using JsonCodecMaker.make) shouldBe false
      isEscapeParsed(List(1))(using new JsonValueCodec[List[Int]] {
        def decodeValue(in: JsonReader, default: List[Int]): List[Int] = in.readStringAsInt() :: Nil
        def encodeValue(x: List[Int], out: JsonWriter): Unit = out.writeValAsString(x.head)
        def nullValue: List[Int] = Nil
      }) shouldBe false
      isEscapeParsed(List(true))(using new JsonValueCodec[List[Boolean]] {
        def decodeValue(in: JsonReader, default: List[Boolean]): List[Boolean] = in.readStringAsBoolean() :: Nil
        def encodeValue(x: List[Boolean], out: JsonWriter): Unit = out.writeValAsString(x.head)
        def nullValue: List[Boolean] = Nil
      }) shouldBe false
      for ((read, write) <- Seq[(JsonReader => Array[Byte], (JsonWriter, Array[Byte]) => Unit)](
        (_.readBase16AsBytes(null), (out, x) => out.writeBase16Val(x, true)),
        (_.readBase64AsBytes(null), (out, x) => out.writeBase64Val(x, true))
      )) isEscapeParsed(Array[Byte](1, 2, 3))(using new JsonValueCodec[Array[Byte]] {
        def decodeValue(in: JsonReader, default: Array[Byte]): Array[Byte] = read(in)
        def encodeValue(x: Array[Byte], out: JsonWriter): Unit = write(out, x)
        def nullValue: Array[Byte] = null
      }) shouldBe false
      isEscapeParsed(Duration.ZERO)(using JsonCodecMaker.make) shouldBe false
      isEscapeParsed(Instant.EPOCH)(using JsonCodecMaker.make) shouldBe false
      isEscapeParsed(LocalDate.EPOCH)(using JsonCodecMaker.make) shouldBe false
      isEscapeParsed(LocalDateTime.MIN)(using JsonCodecMaker.make) shouldBe false
      isEscapeParsed(LocalTime.MIN)(using JsonCodecMaker.make) shouldBe false
      isEscapeParsed(MonthDay.of(1, 1))(using JsonCodecMaker.make) shouldBe false
      isEscapeParsed(OffsetDateTime.MIN)(using JsonCodecMaker.make) shouldBe false
      isEscapeParsed(OffsetTime.MIN)(using JsonCodecMaker.make) shouldBe false
      isEscapeParsed(Period.ZERO)(using JsonCodecMaker.make) shouldBe false
      isEscapeParsed(Year.of(2026))(using JsonCodecMaker.make) shouldBe false
      isEscapeParsed(YearMonth.of(2026, 1))(using JsonCodecMaker.make) shouldBe false
      isEscapeParsed(ZonedDateTime.parse("2026-12-31T12:30Z[UTC]"))(using JsonCodecMaker.make) shouldBe false
      isEscapeParsed(ZoneId.of("Europe/Warsaw"))(using JsonCodecMaker.make) shouldBe false
      isEscapeParsed(ZoneOffset.UTC)(using JsonCodecMaker.make) shouldBe false
    }
    "tell the truth about configurations" in {
      compilationError(assertCompiles("JsonCodecMaker.make[Int](CodecMakerConfig.withMapMaxInsertNumber(KnownIssuesSpec.step))")) should
        include("Expected a known value")
      // the same names after cutting before the last dot
      compilationError(assertCompiles("JsonCodecMaker.makeWithoutDiscriminator[Version]")) should include("Duplicated discriminator")
    }
    "tell the truth about union types" in {
      type Numbers = List[Int] | Seq[Int]
      writeToString[Numbers](List(1))(using JsonCodecMaker.make[Numbers]) shouldBe "[1]"
      compilationError(assertCompiles("JsonCodecMaker.make[Int | String]")) should include("JsonValueCodec[_ >: scala.Nothing <: scala.Any]' defined for")
      compilationError(assertCompiles("JsonCodecMaker.make[List[Int] | Set[Int]]")) should include("JsonValueCodec[_ >: scala.Nothing <: scala.Any]' defined for")
      for (error <- Seq(
        compilationError(assertCompiles("JsonCodecMaker.make[List[Option[Int] | Null]]")),
        compilationError(assertCompiles("JsonCodecMaker.make[List[Option[Int | Null]]]")),
        compilationError(assertCompiles("JsonCodecMaker.make[List[Opt[Option[Int]]]]"))
      )) error should include("Cannot distinguish different empty values of")
      assertCompiles("JsonCodecMaker.make[List[Option[Int] | Null]](CodecMakerConfig.withEncodingOnly(true))")
      assertCompiles("JsonCodecMaker.make[List[Opt[Option[Int]]]](CodecMakerConfig.withEncodingOnly(true))")
      // `null` is handled without the custom codec
      given strings: JsonValueCodec[String] = new JsonValueCodec[String] {
        def decodeValue(in: JsonReader, default: String): String = {
          val x = in.readString("custom")
          s"<$x>"
        }

        def encodeValue(x: String, out: JsonWriter): Unit = out.writeVal(s"<$x>")

        def nullValue: String = "custom"
      }
      val codec: JsonValueCodec[Message] = JsonCodecMaker.make
      readFromString("""{"name":"x"}""")(using codec) shouldBe Message("<x>")
      readFromString("""{"name":null}""")(using codec) shouldBe Message(null)
      readFromString("""{}""")(using codec) shouldBe Message(null)
      writeToString(Message(null))(using codec) shouldBe """{"name":null}"""
      writeToString(Message("x"))(using codec) shouldBe """{"name":"<x>"}"""
    }
    "tell the truth about codecs for values that can be null" in {
      def codec[A](name: String): JsonValueCodec[A] = new JsonValueCodec[A] {
        def decodeValue(in: JsonReader, default: A): A = default

        def encodeValue(x: A, out: JsonWriter): Unit = out.writeVal(name)

        def nullValue: A = null.asInstanceOf[A]
      }

      locally {
        given dates: JsonValueCodec[LocalDate] = codec("date")
        writeToString(List[LocalDate | Null](LocalDate.EPOCH))(using JsonCodecMaker.make[List[LocalDate | Null]]) shouldBe "[\"date\"]"
      }
      locally {
        given datesOrNulls: JsonValueCodec[LocalDate | Null] = codec("date or null")
        compilationError(assertCompiles("JsonCodecMaker.make[List[LocalDate]]")) should include("No implicit 'com.github.plokhotnyuk.jsoniter_scala.core.JsonValueCodec")
      }
      locally {
        given dates: JsonValueCodec[LocalDate] = codec("date")
        given datesOrNulls: JsonValueCodec[LocalDate | Null] = codec("date or null")
        compilationError(assertCompiles("JsonCodecMaker.make[List[LocalDate]]")) should include("both given instance")
      }
      locally {
        given lists: JsonValueCodec[List[LocalDate]] = codec("list")
        writeToString(Seq(List[LocalDate | Null](LocalDate.EPOCH)))(using JsonCodecMaker.make[Seq[List[LocalDate | Null]]]) shouldBe "[[\"1970-01-01\"]]"
        writeToString(Seq(List(LocalDate.EPOCH)))(using JsonCodecMaker.make[Seq[List[LocalDate]]]) shouldBe "[\"list\"]"
      }
    }
    "tell the truth about opaque types" in {
      val cents = List(Types.Cents(1))
      writeToString(cents)(using Types.inner) shouldBe "[1]" // the codec isn't used
      writeToString(cents)(using Types.innerWithImport) shouldBe "[\"1\"]"
      writeToString(cents)(using JsonCodecMaker.make) shouldBe "[\"1\"]"
    }
    "tell the truth about iron" in {
      import io.github.iltotore.iron._
      import io.github.iltotore.iron.constraint.numeric.Positive
      val unsafe: JsonValueCodec[Int :| Positive] = JsonCodecMaker.make
      readFromString("-1")(using unsafe).asInstanceOf[Int] shouldBe -1
      locally {
        import io.github.iltotore.iron.jsoniter.given
        isParsed[List[Int :| Positive]]("[-1]")(using JsonCodecMaker.make) shouldBe false
        isParsed[List[Int :| Positive]]("[1]")(using JsonCodecMaker.make) shouldBe true
      }
    }
    "tell the truth about units" in {
      type Price = Decimal64Of["USD/item"]
      type Quantity = Decimal64Of["item"]
      val price = Decimal64.fromInt(2).as["USD/item"]
      compilationError(assertCompiles("(price: Any) match { case x: Price => 1; case _ => 2 }")) should include("cannot match by the type of Decimal64 numbers")
      compilationError(assertCompiles("List(price).sum")) should include("No given instance of type Numeric")
      compilationError(assertCompiles("List(price).product")) should include("No given instance of type Numeric")
      inline def unit[U](inline x: Decimal64Of[U]): String = inline x match {
        case _: Price => "price"
        case _ => "other"
      }
      unit(price) shouldBe "other"
      // generic code accepts any unit, and even `Long` values
      def isA[A](x: Any)(using c: scala.reflect.ClassTag[A]): Boolean = c.unapply(x).isDefined

      isA[Price](Decimal64.fromInt(2).as["item"]) shouldBe true
      isA[Price](1L) shouldBe true
      object Outer {
        given outer: UnitProduct["USD/item", "item", "USD"] = UnitProduct.of
      }
      import Outer.given
      locally {
        given inner: UnitProduct["USD/item", "item", "EUR"] = UnitProduct.of
        val x = price * Decimal64.fromInt(3).as["item"]
        val amount: Decimal64Of["EUR"] = x // the innermost is selected silently
        amount.show shouldBe "6"
      }
      locally {
        object Conflict {
          given first: UnitProduct["USD/item", "item", "USD"] = UnitProduct.of
          given second: UnitProduct["USD/item", "item", "EUR"] = UnitProduct.of
        }
        compilationError(assertCompiles("{ import Conflict.given; price * Decimal64.fromInt(3).as[\"item\"] }")) should include("ambiguous")
        locally {
          import Conflict.given
          val amount: Decimal64Of["EUR"] = price * Decimal64.fromInt(3).as["item"] // the expected type selects one
          amount.show shouldBe "6"
        }
      }
    }
  }
}
