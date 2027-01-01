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
import scala.collection.immutable.BitSet

object CodecOptionsSpec {
  case class Order(id: Int, items: List[String] = Nil, note: Option[String] = None)

  case class Required(items: List[String], note: Option[String], ids: Array[Int])

  case class Defaults(size: Int = 1, items: List[Int] = List(1), note: Option[Int] = Some(1))

  case class Nullable(name: String | Null = "x")

  case class Transient(id: Int, @scala.transient hidden: Int = 0)

  case class Patch(value: Option[Option[Int]])

  case class Numbers(i: Int, d: Double, b: BigDecimal)

  case class Box(value: Int)

  case class Boxes(id: Int, x: Box)

  case class Scaled(@named("SIZE") itemSize: Int, itemName: Int)

  sealed trait Status

  object Status {
    case object Active extends Status

    case class Blocked(year: Int) extends Status
  }

  object Colors extends Enumeration {
    val Red: Value = Value(5)
  }

  val precision = 10
}

/** Checks claims of `reference/codec-options.md`. */
class CodecOptionsSpec extends DocsSpec {
  import CodecOptionsSpec._

  "Docs of codec options" should {
    "tell the truth about required combinations" in {
      compilationError(assertCompiles("JsonCodecMaker.make[Status](CodecMakerConfig.withAlwaysEmitDiscriminator(true).withDiscriminatorFieldName(None))")) should
        include("'discriminatorFieldName' should not be 'None' when 'alwaysEmitDiscriminator' is 'true'")
      compilationError(assertCompiles("JsonCodecMaker.make[Status](CodecMakerConfig.withCirceLikeObjectEncoding(true))")) should
        include("'discriminatorFieldName' should be 'None' when 'circeLikeObjectEncoding' is 'true'")
      compilationError(assertCompiles("JsonCodecMaker.make[Order](CodecMakerConfig.withRequireCollectionFields(true))")) should
        include("'requireCollectionFields' and 'transientEmpty' cannot be 'true' simultaneously")
      compilationError(assertCompiles("JsonCodecMaker.make[Order](CodecMakerConfig.withRequireDefaultFields(true))")) should
        include("'requireDefaultFields' and 'transientDefault' cannot be 'true' simultaneously")
      compilationError(assertCompiles("JsonCodecMaker.make[Order](CodecMakerConfig.withDecodingOnly(true).withEncodingOnly(true))")) should
        include("'decodingOnly' and 'encodingOnly' cannot be 'true' simultaneously")
      compilationError(assertCompiles("JsonCodecMaker.make[BigDecimal](CodecMakerConfig.withBigDecimalPrecision(CodecOptionsSpec.precision))")) should include("Expected a known value")
      assertCompiles("JsonCodecMaker.make[BigDecimal](CodecMakerConfig.withBigDecimalPrecision(10))")
    }
    "tell the truth about ADTs" in {
      val statuses = List[Status](Status.Active, Status.Blocked(1))
      writeToString(statuses)(using JsonCodecMaker.make(CodecMakerConfig.withDiscriminatorFieldName(None))) shouldBe """["Active",{"Blocked":{"year":1}}]"""
      writeToString(statuses)(using JsonCodecMaker.make(CodecMakerConfig.withDiscriminatorFieldName(None).withCirceLikeObjectEncoding(true))) shouldBe
        """[{"Active":{}},{"Blocked":{"year":1}}]"""
      writeToString(Status.Blocked(1))(using JsonCodecMaker.make) shouldBe """{"year":1}"""
      writeToString(Status.Blocked(1))(using JsonCodecMaker.make(CodecMakerConfig.withAlwaysEmitDiscriminator(true))) shouldBe """{"type":"Blocked","year":1}"""
      val json = """{"year":1,"type":"Blocked"}"""
      isParsed[Status](json)(using JsonCodecMaker.make) shouldBe false
      isParsed[Status](json)(using JsonCodecMaker.make(CodecMakerConfig.withRequireDiscriminatorFirst(false))) shouldBe true
    }
    "tell the truth about output of fields" in {
      val order = Order(1)
      writeToString(order)(using JsonCodecMaker.make) shouldBe """{"id":1}"""
      writeToString(order)(using JsonCodecMaker.make(CodecMakerConfig.withTransientDefault(false))) shouldBe """{"id":1}"""
      writeToString(order)(using JsonCodecMaker.make(CodecMakerConfig.withTransientEmpty(false))) shouldBe """{"id":1}"""
      writeToString(order)(using JsonCodecMaker.make(CodecMakerConfig.withTransientDefault(false).withTransientEmpty(false))) shouldBe """{"id":1,"items":[]}"""
      val required = Required(Nil, None, Array())
      writeToString(required)(using JsonCodecMaker.make) shouldBe "{}"
      writeToString(required)(using JsonCodecMaker.make(CodecMakerConfig.withTransientEmpty(false))) shouldBe """{"items":[],"ids":[]}"""
      writeToString(required)(using JsonCodecMaker.make(CodecMakerConfig.withTransientNone(false))) shouldBe """{"note":null}"""
      writeToString(Nullable(null))(using JsonCodecMaker.make) shouldBe """{"name":null}"""
      writeToString(Nullable(null))(using JsonCodecMaker.make(CodecMakerConfig.withTransientNull(true))) shouldBe "{}"
      writeToString(Transient(1, 2))(using JsonCodecMaker.make) shouldBe """{"id":1,"hidden":2}"""
      writeToString(Transient(1, 2))(using JsonCodecMaker.make(CodecMakerConfig.withScalaTransientSupport(true))) shouldBe """{"id":1}"""
    }
    "tell the truth about parsing of fields" in {
      isParsed[Order]("""{"id":1,"x":2}""")(using JsonCodecMaker.make) shouldBe true
      isParsed[Order]("""{"id":1,"x":2}""")(using JsonCodecMaker.make(CodecMakerConfig.withSkipUnexpectedFields(false))) shouldBe false
      isParsed[Order]("""{"id":1,"id":2}""")(using JsonCodecMaker.make) shouldBe false
      readFromString[Order]("""{"id":1,"id":2}""")(using JsonCodecMaker.make(CodecMakerConfig.withCheckFieldDuplication(false))).id shouldBe 2
      isParsed[Required]("{}")(using JsonCodecMaker.make) shouldBe true
      parseError(readFromString[Required]("{}")(using JsonCodecMaker.make(CodecMakerConfig.withRequireCollectionFields(true).withTransientEmpty(false)))) shouldBe
        "missing required field \"items\""
      val defaults: JsonValueCodec[Defaults] =
        JsonCodecMaker.make(CodecMakerConfig.withRequireDefaultFields(true).withTransientDefault(false))
      readFromString[Defaults]("""{"size":2}""")(using defaults).size shouldBe 2
      parseError(readFromString[Defaults]("""{}""")(using defaults)) shouldBe "missing required field \"size\""
      val values: JsonValueCodec[Defaults] = JsonCodecMaker.make
      val strict: JsonValueCodec[Defaults] = JsonCodecMaker.make(CodecMakerConfig.withUseDefaultForNullOrEmpty(false))
      readFromString("""{"items":null,"note":null}""")(using values) shouldBe Defaults()
      readFromString("""{"items":[]}""")(using values) shouldBe Defaults()
      readFromString("""{"items":null,"note":null}""")(using strict) shouldBe Defaults(1, Nil, None)
      readFromString("""{"items":[]}""")(using strict) shouldBe Defaults(1, Nil)
      readFromString("{}")(using strict) shouldBe Defaults()
      isParsed[List[Int]]("null")(using JsonCodecMaker.make) shouldBe true
      isParsed[List[Int]]("null")(using JsonCodecMaker.make(CodecMakerConfig.withAllowNullForCollections(false))) shouldBe false
    }
    "tell the truth about nested options" in {
      val adt: JsonValueCodec[Patch] = JsonCodecMaker.make
      val different: JsonValueCodec[Patch] = JsonCodecMaker.make(CodecMakerConfig.withSkipNestedOptionValues(true))
      val merged: JsonValueCodec[Patch] =
        JsonCodecMaker.make(CodecMakerConfig.withSkipNestedOptionValues(true).withDistinguishNullAndMissingNestedOptions(false))

      def parse(codec: JsonValueCodec[Patch]): List[Option[Option[Int]]] =
        List("{}", """{"value":null}""", """{"value":1}""").map(readFromString(_)(using codec).value)

      writeToString(Patch(Some(Some(1))))(using adt) shouldBe """{"value":{"type":"Some","value":1}}"""
      writeToString(Patch(Some(None)))(using different) shouldBe """{"value":null}"""
      parse(different) shouldBe List(None, Some(None), Some(Some(1)))
      parse(merged) shouldBe List(None, None, Some(Some(1)))
    }
    "tell the truth about numbers and booleans" in {
      writeToString(List(1, 2))(using JsonCodecMaker.make(CodecMakerConfig.withIsStringified(true))) shouldBe """["1","2"]"""
      writeToString(Option(true))(using JsonCodecMaker.make(CodecMakerConfig.withIsStringified(true))) shouldBe "\"true\""
      writeToString(Numbers(1, 2, 3))(using JsonCodecMaker.make(CodecMakerConfig.withIsStringified(true))) shouldBe """{"i":1,"d":2.0,"b":3}"""
      val strings: JsonValueCodec[Numbers] = JsonCodecMaker.make(CodecMakerConfig.withAllowStringifiedNumbers(true))
      val parsed = readFromString("""{"i":"1","d":"2","b":3}""")(using strings)
      parsed shouldBe Numbers(1, 2, 3)
      writeToString(parsed)(using strings) shouldBe """{"i":1,"d":2.0,"b":3}"""
      val whole: JsonValueCodec[Int] = JsonCodecMaker.make(CodecMakerConfig.withAllowDecimalNotationForIntegers(true))
      isParsed[Int]("1.0")(using JsonCodecMaker.make) shouldBe false
      for (x <- Seq("1", "1.0", "1e0")) readFromString(x)(using whole) shouldBe 1
      readFromString("1e3")(using whole) shouldBe 1000
      isParsed("1.5")(using whole) shouldBe false
    }
    "tell the truth about maps and enumerations" in {
      val map = Map(List(1) -> "a")
      val codec: JsonValueCodec[Map[List[Int], String]] = JsonCodecMaker.make(CodecMakerConfig.withMapAsArray(true))
      writeToString(map)(using codec) shouldBe """[[[1],"a"]]"""
      readFromString("""[[[1],"a"]]""")(using codec) shouldBe map
      compilationError(assertCompiles("JsonCodecMaker.make[Map[List[Int], String]]")) should include("No implicit 'com.github.plokhotnyuk.jsoniter_scala.core.JsonKeyCodec")
      writeToString(List(Colors.Red))(using JsonCodecMaker.make) shouldBe """["Red"]"""
      writeToString(List(Colors.Red))(using JsonCodecMaker.make(CodecMakerConfig.withUseScalaEnumValueId(true))) shouldBe "[5]"
    }
    "tell the truth about limits" in {
      isParsed[BitSet](s"[${(1 to 1100).map(_ => 1).mkString(",")}]")(using JsonCodecMaker.make) shouldBe true
      isParsed[List[Int]]("[" + "1," * 100000 + "1]")(using JsonCodecMaker.make) shouldBe true
    }
    "tell the truth about generated code" in {
      val writer: JsonValueCodec[Order] = JsonCodecMaker.make(CodecMakerConfig.withEncodingOnly(true))
      val reader: JsonValueCodec[Order] = JsonCodecMaker.make(CodecMakerConfig.withDecodingOnly(true))
      writeToString(Order(1))(using writer) shouldBe """{"id":1}"""
      intercept[NotImplementedError](readFromString("""{"id":1}""")(using writer))
      readFromString("""{"id":1}""")(using reader) shouldBe Order(1)
      intercept[NotImplementedError](writeToString(Order(1))(using reader))
      writeToString(Boxes(1, Box(2)))(using JsonCodecMaker.make) shouldBe """{"id":1,"x":{"value":2}}"""
      writeToString(Boxes(1, Box(2)))(using JsonCodecMaker.make(CodecMakerConfig.withInlineOneValueClasses(true))) shouldBe """{"id":1,"x":2}"""
      assertCompiles("JsonCodecMaker.make[Order](CodecMakerConfig.withDeriveNestedClasses(false))")
      for (error <- Seq(
        compilationError(assertCompiles("JsonCodecMaker.make[Boxes](CodecMakerConfig.withDeriveNestedClasses(false))")),
        compilationError(assertCompiles("JsonCodecMaker.make[List[Status]](CodecMakerConfig.withDeriveNestedClasses(false))"))
      )) error should include("or turn on the")
    }
    "tell the truth about names" in {
      writeToString(Scaled(1, 2))(using JsonCodecMaker.make(CodecMakerConfig.withFieldNameMapper(JsonCodecMaker.enforce_snake_case))) shouldBe
        """{"SIZE":1,"item_name":2}"""
      compilationError(assertCompiles("JsonCodecMaker.make[Order](CodecMakerConfig.withFieldNameMapper { case _ => \"x\" })")) should include("Duplicated JSON key(s) defined")
    }
  }
}
