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

import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets.UTF_8
import java.time.Instant

final case class User(name: String, age: Int)

final case class Settings(name: String, theme: String = "dark")

final case class Amount(n: BigInt)

final case class Ratio(x: Double)

final case class Order(id: Int, note: Option[String], tags: List[String])

final case class Event(at: Instant)

type Contact = (name: String, age: Int)

sealed trait Payment

final case class Card(number: String) extends Payment

final case class Cash(amount: Int) extends Payment

/** Calls a library in the simplest way from its docs, with default settings. `None` means that extra code is needed. */
trait ComparedLibrary {
  def user(json: Array[Byte]): User
  def settings(json: Array[Byte]): Settings
  def amount(json: Array[Byte]): Amount
  def ratio(x: Ratio): String
  def order(x: Order): String
  def event: Option[Event => String]
  def payment: Option[Payment => String]
  def contact: Option[Contact => String]

  protected def right[A](result: Either[Any, A]): A = result match {
    case Right(x) => x
    case Left(ex: Throwable) => throw ex
    case Left(x) => sys.error(x.toString)
  }

  protected def text(json: Array[Byte]): String = new String(json, UTF_8)
}

object JsoniterScalaLibrary extends ComparedLibrary {
  import com.github.plokhotnyuk.jsoniter_scala.core._
  import com.github.plokhotnyuk.jsoniter_scala.macros._

  private given JsonValueCodec[User] = JsonCodecMaker.make
  private given JsonValueCodec[Settings] = JsonCodecMaker.make
  private given JsonValueCodec[Amount] = JsonCodecMaker.make
  private given JsonValueCodec[Ratio] = JsonCodecMaker.make
  private given JsonValueCodec[Order] = JsonCodecMaker.make
  private given JsonValueCodec[Event] = JsonCodecMaker.make
  private given JsonValueCodec[Payment] = JsonCodecMaker.make
  private given JsonValueCodec[Contact] = JsonCodecMaker.make

  def user(json: Array[Byte]): User = readFromArray(json)
  def settings(json: Array[Byte]): Settings = readFromArray(json)
  def amount(json: Array[Byte]): Amount = readFromArray(json)
  def ratio(x: Ratio): String = writeToString(x)
  def order(x: Order): String = writeToString(x)
  def event: Option[Event => String] = Some(writeToString(_))
  def payment: Option[Payment => String] = Some(writeToString(_))
  def contact: Option[Contact => String] = Some(writeToString(_))
}

object BorerLibrary extends ComparedLibrary {
  import io.bullet.borer._
  import io.bullet.borer.derivation.MapBasedCodecs._

  private given Codec[User] = deriveCodec
  private given Codec[Settings] = deriveCodec
  private given Codec[Amount] = deriveCodec
  private given Codec[Ratio] = deriveCodec
  private given Codec[Order] = deriveCodec
  private given Codec[Payment] = deriveAllCodecs

  def user(json: Array[Byte]): User = Json.decode(json).to[User].value
  def settings(json: Array[Byte]): Settings = Json.decode(json).to[Settings].value
  def amount(json: Array[Byte]): Amount = Json.decode(json).to[Amount].value
  def ratio(x: Ratio): String = Json.encode(x).toUtf8String
  def order(x: Order): String = Json.encode(x).toUtf8String
  def event: Option[Event => String] = None
  def payment: Option[Payment => String] = Some(Json.encode(_).toUtf8String)
  def contact: Option[Contact => String] = None
}

class CirceLibrary extends ComparedLibrary {
  import io.circe._
  import io.circe.generic.semiauto._

  private given Codec[User] = deriveCodec
  private given Codec[Settings] = deriveCodec
  private given Codec[Amount] = deriveCodec
  private given Codec[Ratio] = deriveCodec
  private given Codec[Order] = deriveCodec
  private given Codec[Event] = deriveCodec
  private given Codec[Payment] = deriveCodec
  private given Codec[Contact] = deriveCodec

  protected def parse(json: Array[Byte]): Json = right(io.circe.jawn.parseByteArray(json))
  protected def print(json: Json): String = json.noSpaces

  def user(json: Array[Byte]): User = right(parse(json).as[User])
  def settings(json: Array[Byte]): Settings = right(parse(json).as[Settings])
  def amount(json: Array[Byte]): Amount = right(parse(json).as[Amount])
  def ratio(x: Ratio): String = print(Encoder[Ratio].apply(x))
  def order(x: Order): String = print(Encoder[Order].apply(x))
  def event: Option[Event => String] = Some(x => print(Encoder[Event].apply(x)))
  def payment: Option[Payment => String] = Some(x => print(Encoder[Payment].apply(x)))
  def contact: Option[Contact => String] = Some(x => print(Encoder[Contact].apply(x)))
}

object CirceLibrary extends CirceLibrary

object CirceJsoniterLibrary extends CirceLibrary {
  import com.github.plokhotnyuk.jsoniter_scala.circe.JsoniterScalaCodec._
  import com.github.plokhotnyuk.jsoniter_scala.core._
  import io.circe.Json

  override protected def parse(json: Array[Byte]): Json = readFromArray[Json](json)
  override protected def print(json: Json): String = writeToString(json)
}

object ForyLibrary extends ComparedLibrary {
  import org.apache.fory.json.scala.{ForyJsonScala, register}

  private val json = ForyJsonScala.builder().register[Payment].build()

  def user(bytes: Array[Byte]): User = json.fromJson(bytes, classOf[User])
  def settings(bytes: Array[Byte]): Settings = json.fromJson(bytes, classOf[Settings])
  def amount(bytes: Array[Byte]): Amount = json.fromJson(bytes, classOf[Amount])
  def ratio(x: Ratio): String = json.toJson(x)
  def order(x: Order): String = json.toJson(x)
  def event: Option[Event => String] = Some(json.toJson(_))
  def payment: Option[Payment => String] = Some(json.toJson(_, classOf[Payment]))
  def contact: Option[Contact => String] = Some(json.toJson(_))
}

object JacksonLibrary extends ComparedLibrary {
  import tools.jackson.databind.json.JsonMapper
  import tools.jackson.module.scala.DefaultScalaModule

  private val mapper = JsonMapper.builder().addModule(DefaultScalaModule).build()

  def user(json: Array[Byte]): User = mapper.readValue(json, classOf[User])
  def settings(json: Array[Byte]): Settings = mapper.readValue(json, classOf[Settings])
  def amount(json: Array[Byte]): Amount = mapper.readValue(json, classOf[Amount])
  def ratio(x: Ratio): String = mapper.writeValueAsString(x)
  def order(x: Order): String = mapper.writeValueAsString(x)
  def event: Option[Event => String] = Some(mapper.writeValueAsString(_))
  def payment: Option[Payment => String] = None
  def contact: Option[Contact => String] = Some(mapper.writeValueAsString(_))
}

@annotation.nowarn
object Json4sJacksonLibrary extends ComparedLibrary {
  import org.json4s._
  import org.json4s.jackson.JsonMethods.parse
  import org.json4s.jackson.Serialization.write

  private given Formats = DefaultFormats

  def user(json: Array[Byte]): User = parse(new ByteArrayInputStream(json)).extract[User]
  def settings(json: Array[Byte]): Settings = parse(new ByteArrayInputStream(json)).extract[Settings]
  def amount(json: Array[Byte]): Amount = parse(new ByteArrayInputStream(json)).extract[Amount]
  def ratio(x: Ratio): String = write(x)
  def order(x: Order): String = write(x)
  def event: Option[Event => String] = None
  def payment: Option[Payment => String] = None
  def contact: Option[Contact => String] = None
}

@annotation.nowarn
object Json4sNativeLibrary extends ComparedLibrary {
  import org.json4s._
  import org.json4s.native.JsonMethods.parse
  import org.json4s.native.Serialization.write

  private given Formats = DefaultFormats

  def user(json: Array[Byte]): User = parse(new ByteArrayInputStream(json)).extract[User]
  def settings(json: Array[Byte]): Settings = parse(new ByteArrayInputStream(json)).extract[Settings]
  def amount(json: Array[Byte]): Amount = parse(new ByteArrayInputStream(json)).extract[Amount]
  def ratio(x: Ratio): String = write(x)
  def order(x: Order): String = write(x)
  def event: Option[Event => String] = None
  def payment: Option[Payment => String] = None
  def contact: Option[Contact => String] = Some(write(_))
}

class PlayJsonLibrary extends ComparedLibrary {
  import play.api.libs.json._

  private given Format[User] = Json.format
  private given Format[Settings] = Json.format
  private given Format[Amount] = Json.format
  private given Format[Ratio] = Json.format
  private given Format[Order] = Json.format
  private given Format[Event] = Json.format
  private given Format[Card] = Json.format
  private given Format[Cash] = Json.format
  private given Format[Payment] = Json.format

  protected def parse(json: Array[Byte]): JsValue = Json.parse(json)
  protected def print(json: JsValue): String = json.toString

  def user(json: Array[Byte]): User = parse(json).as[User]
  def settings(json: Array[Byte]): Settings = parse(json).as[Settings]
  def amount(json: Array[Byte]): Amount = parse(json).as[Amount]
  def ratio(x: Ratio): String = print(Json.toJson(x))
  def order(x: Order): String = print(Json.toJson(x))
  def event: Option[Event => String] = Some(x => print(Json.toJson(x)))
  def payment: Option[Payment => String] = Some(x => print(Json.toJson(x)))
  def contact: Option[Contact => String] = None
}

object PlayJsonLibrary extends PlayJsonLibrary

object PlayJsonJsoniterLibrary extends PlayJsonLibrary {
  import com.evolutiongaming.jsonitertool.PlayJsonJsoniter._
  import com.github.plokhotnyuk.jsoniter_scala.core._
  import play.api.libs.json.JsValue

  override protected def parse(json: Array[Byte]): JsValue = readFromArray[JsValue](json)
  override protected def print(json: JsValue): String = writeToString(json)
}

object Smithy4sLibrary extends ComparedLibrary {
  import smithy4s.{Blob, Schema}
  import smithy4s.json.Json
  import smithy4s.schema.Schema._
  import smithy4s.time.Timestamp

  // The same schemas are generated from Smithy models
  private given Schema[User] =
    struct(string.required[User]("name", _.name), int.required[User]("age", _.age))(User.apply)
  private given Schema[Settings] =
    struct(string.required[Settings]("name", _.name), string.field[Settings]("theme", _.theme).addHints(
      smithy.api.Default(smithy4s.Document.fromString("dark"))))(Settings.apply)
  private given Schema[Amount] = struct(bigint.required[Amount]("n", _.n))(Amount.apply)
  private given Schema[Ratio] = struct(double.required[Ratio]("x", _.x))(Ratio.apply)
  private given Schema[Order] = struct(int.required[Order]("id", _.id), string.optional[Order]("note", _.note),
    list(string).required[Order]("tags", _.tags))(Order.apply)
  private given Schema[Event] = struct(timestamp.required[Event]("at", x => Timestamp.fromInstant(x.at)))(x =>
    Event(x.toInstant))
  private given Schema[Payment] = {
    val card = struct(string.required[Card]("number", _.number))(Card.apply).oneOf[Payment]("Card")
    val cash = struct(int.required[Cash]("amount", _.amount))(Cash.apply).oneOf[Payment]("Cash")
    union(card, cash) {
      case _: Card => 0
      case _: Cash => 1
    }
  }

  def user(json: Array[Byte]): User = right(Json.read[User](Blob(json)))
  def settings(json: Array[Byte]): Settings = right(Json.read[Settings](Blob(json)))
  def amount(json: Array[Byte]): Amount = right(Json.read[Amount](Blob(json)))
  def ratio(x: Ratio): String = Json.writeBlob(x).toUTF8String
  def order(x: Order): String = Json.writeBlob(x).toUTF8String
  def event: Option[Event => String] = Some(Json.writeBlob(_).toUTF8String)
  def payment: Option[Payment => String] = Some(Json.writeBlob(_).toUTF8String)
  def contact: Option[Contact => String] = None
}

object SprayJsonLibrary extends ComparedLibrary {
  import _root_.spray.json._
  import _root_.spray.json.DefaultJsonProtocol._

  private given RootJsonFormat[User] = jsonFormat2(User.apply)
  private given RootJsonFormat[Settings] = jsonFormat2(Settings.apply)
  private given RootJsonFormat[Amount] = jsonFormat1(Amount.apply)
  private given RootJsonFormat[Ratio] = jsonFormat1(Ratio.apply)
  private given RootJsonFormat[Order] = jsonFormat3(Order.apply)

  def user(json: Array[Byte]): User = JsonParser(json).convertTo[User]
  def settings(json: Array[Byte]): Settings = JsonParser(json).convertTo[Settings]
  def amount(json: Array[Byte]): Amount = JsonParser(json).convertTo[Amount]
  def ratio(x: Ratio): String = x.toJson.compactPrint
  def order(x: Order): String = x.toJson.compactPrint
  def event: Option[Event => String] = None
  def payment: Option[Payment => String] = None
  def contact: Option[Contact => String] = None
}

object UPickleLibrary extends ComparedLibrary {
  import upickle.default._
  import upickle.implicits.namedTuples.default.given // from a separate module

  private given ReadWriter[User] = macroRW
  private given ReadWriter[Settings] = macroRW
  private given ReadWriter[Amount] = macroRW
  private given ReadWriter[Ratio] = macroRW
  private given ReadWriter[Order] = macroRW
  private given ReadWriter[Card] = macroRW
  private given ReadWriter[Cash] = macroRW
  private given ReadWriter[Payment] = macroRW

  def user(json: Array[Byte]): User = read[User](json)
  def settings(json: Array[Byte]): Settings = read[Settings](json)
  def amount(json: Array[Byte]): Amount = read[Amount](json)
  def ratio(x: Ratio): String = write(x)
  def order(x: Order): String = write(x)
  def event: Option[Event => String] = None
  def payment: Option[Payment => String] = Some(write(_))
  def contact: Option[Contact => String] = Some(write(_))
}

object WeePickleLibrary extends ComparedLibrary {
  import com.rallyhealth.weejson.v1.jackson.{FromJson, ToJson}
  import com.rallyhealth.weepickle.v1.WeePickle._

  private given FromTo[User] = macroFromTo
  private given FromTo[Settings] = macroFromTo
  private given FromTo[Amount] = macroFromTo
  private given FromTo[Ratio] = macroFromTo
  private given FromTo[Order] = macroFromTo
  private given FromTo[Event] = macroFromTo
  private given FromTo[Card] = macroFromTo
  private given FromTo[Cash] = macroFromTo
  private given FromTo[Payment] = macroFromTo
  private given FromTo[Contact] = macroFromTo

  def user(json: Array[Byte]): User = FromJson(json).transform(ToScala[User])
  def settings(json: Array[Byte]): Settings = FromJson(json).transform(ToScala[Settings])
  def amount(json: Array[Byte]): Amount = FromJson(json).transform(ToScala[Amount])
  def ratio(x: Ratio): String = FromScala(x).transform(ToJson.string)
  def order(x: Order): String = FromScala(x).transform(ToJson.string)
  def event: Option[Event => String] = Some(FromScala(_).transform(ToJson.string))
  def payment: Option[Payment => String] = Some(FromScala(_).transform(ToJson.string))
  def contact: Option[Contact => String] = Some(FromScala(_).transform(ToJson.string))
}

object ZioBlocksLibrary extends ComparedLibrary {
  import zio.blocks.schema.Schema

  private val userCodec = Schema.derived[User].jsonCodec
  private val settingsCodec = Schema.derived[Settings].jsonCodec
  private val amountCodec = Schema.derived[Amount].jsonCodec
  private val ratioCodec = Schema.derived[Ratio].jsonCodec
  private val orderCodec = Schema.derived[Order].jsonCodec
  private val eventCodec = Schema.derived[Event].jsonCodec
  private val paymentCodec = Schema.derived[Payment].jsonCodec
  private val contactCodec = Schema.derived[Contact].jsonCodec

  def user(json: Array[Byte]): User = right(userCodec.decode(json))
  def settings(json: Array[Byte]): Settings = right(settingsCodec.decode(json))
  def amount(json: Array[Byte]): Amount = right(amountCodec.decode(json))
  def ratio(x: Ratio): String = text(ratioCodec.encode(x))
  def order(x: Order): String = text(orderCodec.encode(x))
  def event: Option[Event => String] = Some(x => text(eventCodec.encode(x)))
  def payment: Option[Payment => String] = Some(x => text(paymentCodec.encode(x)))
  def contact: Option[Contact => String] = Some(x => text(contactCodec.encode(x)))
}

object ZioJsonLibrary extends ComparedLibrary {
  import zio.json._

  private given JsonCodec[User] = DeriveJsonCodec.gen
  private given JsonCodec[Settings] = DeriveJsonCodec.gen
  private given JsonCodec[Amount] = DeriveJsonCodec.gen
  private given JsonCodec[Ratio] = DeriveJsonCodec.gen
  private given JsonCodec[Order] = DeriveJsonCodec.gen
  private given JsonCodec[Event] = DeriveJsonCodec.gen
  private given JsonCodec[Payment] = DeriveJsonCodec.gen
  private given JsonCodec[Contact] = DeriveJsonCodec.gen

  def user(json: Array[Byte]): User = right(text(json).fromJson[User])
  def settings(json: Array[Byte]): Settings = right(text(json).fromJson[Settings])
  def amount(json: Array[Byte]): Amount = right(text(json).fromJson[Amount])
  def ratio(x: Ratio): String = x.toJson
  def order(x: Order): String = x.toJson
  def event: Option[Event => String] = Some(_.toJson)
  def payment: Option[Payment => String] = Some(_.toJson)
  def contact: Option[Contact => String] = Some(_.toJson)
}

object ZioSchemaJsonLibrary extends ComparedLibrary {
  import zio.schema.DeriveSchema
  import zio.schema.codec.JsonCodec.jsonCodec

  private val userCodec = jsonCodec(DeriveSchema.gen[User])
  private val settingsCodec = jsonCodec(DeriveSchema.gen[Settings])
  private val amountCodec = jsonCodec(DeriveSchema.gen[Amount])
  private val ratioCodec = jsonCodec(DeriveSchema.gen[Ratio])
  private val orderCodec = jsonCodec(DeriveSchema.gen[Order])
  private val eventCodec = jsonCodec(DeriveSchema.gen[Event])
  private val paymentCodec = jsonCodec(DeriveSchema.gen[Payment])

  def user(json: Array[Byte]): User = right(userCodec.decodeJson(text(json)))
  def settings(json: Array[Byte]): Settings = right(settingsCodec.decodeJson(text(json)))
  def amount(json: Array[Byte]): Amount = right(amountCodec.decodeJson(text(json)))
  def ratio(x: Ratio): String = ratioCodec.encodeJson(x, None).toString
  def order(x: Order): String = orderCodec.encodeJson(x, None).toString
  def event: Option[Event => String] = Some(eventCodec.encodeJson(_, None).toString)
  def payment: Option[Payment => String] = Some(paymentCodec.encodeJson(_, None).toString)
  def contact: Option[Contact => String] = None
}
