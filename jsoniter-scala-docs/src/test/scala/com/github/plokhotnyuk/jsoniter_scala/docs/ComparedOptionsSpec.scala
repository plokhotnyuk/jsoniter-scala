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

import com.fasterxml.jackson.annotation.{JsonInclude, JsonProperty, JsonSubTypes, JsonTypeInfo}
import java.nio.charset.StandardCharsets.UTF_8
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import scala.util.control.NonFatal

final case class Login(userName: String)

final case class JacksonName(@JsonProperty("n") name: String)

@JsonInclude(JsonInclude.Include.NON_EMPTY)
final case class JacksonOrder(id: Int, note: Option[String], tags: List[String])

@JsonInclude(JsonInclude.Include.NON_DEFAULT)
final case class JacksonSettings(name: String, theme: String = "dark")

@JsonTypeInfo(use = JsonTypeInfo.Id.SIMPLE_NAME, property = "kind")
sealed trait JacksonPaymentWithoutSubTypes

final case class JacksonCash(amount: Int) extends JacksonPaymentWithoutSubTypes

@JsonTypeInfo(use = JsonTypeInfo.Id.SIMPLE_NAME, property = "kind")
@JsonSubTypes(Array(new JsonSubTypes.Type(classOf[JacksonCard])))
sealed trait JacksonPayment

final case class JacksonCard(number: String) extends JacksonPayment

final case class ForyName(@org.apache.fory.json.annotation.JsonProperty("n") name: String)

@org.apache.fory.json.annotation.JsonInclude(org.apache.fory.json.annotation.JsonProperty.Include.NON_DEFAULT)
final case class ForySettings(name: String, theme: String = "dark")

final case class UPickleName(@upickle.implicits.key("n") name: String)

final case class WeePickleName(@com.rallyhealth.weepickle.v1.implicits.key("n") name: String)

final case class WeePickleSettings(name: String, @com.rallyhealth.weepickle.v1.implicits.dropDefault theme: String = "dark")

@com.rallyhealth.weepickle.v1.implicits.discriminator("kind")
sealed trait WeePicklePayment

final case class WeePickleCard(number: String) extends WeePicklePayment

/** Checks that options which are shown in the feature comparison really change the behavior of libraries. */
class ComparedOptionsSpec extends AnyWordSpec with Matchers {
  private val ann = User("Ann", 1)
  private val cyrillic = User("\u0410", 1)
  private val order = Order(1, None, Nil)
  private val valid = """{"name":"Ann","age":1}"""
  private val unknown = """{"name":"Ann","age":1,"x":2}"""
  private val duplicated = """{"name":"Ann","age":1,"age":2}"""
  private val withTail = valid + " oops"
  private val withNull = """{"name":null,"age":1}"""
  private val withoutAge = """{"name":"Ann"}"""
  private val withError = """{"name":"Ann","age":oops}"""

  private def nested(depth: Int): String = s"""{"name":"Ann","x":${"[" * depth}${"]" * depth},"age":1}"""

  private def withName(length: Int): String = s"""{"name":"${"x" * length}","age":1}"""

  private def number(digits: Int): String = s"""{"n":${"9" * digits}}"""

  private def bytes(s: String): Array[Byte] = s.getBytes(UTF_8)

  private def right[A](x: Either[Any, A]): A = x match {
    case Right(x) => x
    case Left(ex: Throwable) => throw ex
    case Left(x) => sys.error(x.toString)
  }

  private def message(f: => Any): String = {
    val ex = intercept[Throwable](f)
    Iterator.iterate(ex)(_.getCause).takeWhile(_ ne null).mkString(" ")
  }

  private def result(f: => Any): String =
    try String.valueOf(f)
    catch {
      case NonFatal(_) => "Error"
    }

  /** Checks results by default, and with the option. */
  private def check(byDefault: => Any, withOption: => Any)(expected: String, expectedWithOption: String): Unit = {
    result(byDefault) shouldBe expected
    result(withOption) shouldBe expectedWithOption
  }

  "Options" should {
    "show which libraries don't derive codecs for named tuples" in {
      assertCompiles("com.github.plokhotnyuk.jsoniter_scala.macros.JsonCodecMaker.make[Contact]")
      assertDoesNotCompile("io.bullet.borer.derivation.MapBasedCodecs.deriveCodec[Contact]")
      assertDoesNotCompile("play.api.libs.json.Json.format[Contact]")
      assertDoesNotCompile("import _root_.spray.json.DefaultJsonProtocol._; summon[_root_.spray.json.JsonFormat[Contact]]")
      assertDoesNotCompile("zio.schema.DeriveSchema.gen[Contact]")
      assertDoesNotCompile("org.json4s.jackson.Serialization.write((name = \"Ann\", age = 1))(org.json4s.DefaultFormats)")
    }
    "change the behavior of jsoniter-scala" in {
      import com.github.plokhotnyuk.jsoniter_scala.core._
      import com.github.plokhotnyuk.jsoniter_scala.macros._

      final case class Renamed(@named("n") name: String)

      final case class Limited(map: Map[Int, Int] = Map.empty, set: Set[Int] = Set.empty,
                               bits: scala.collection.immutable.BitSet = scala.collection.immutable.BitSet.empty)

      final case class Tree(x: List[Tree])

      val user: JsonValueCodec[User] = JsonCodecMaker.make
      check(writeToString(Login("a"))(using JsonCodecMaker.make),
        writeToString(Login("a"))(using JsonCodecMaker.make(CodecMakerConfig.withFieldNameMapper(JsonCodecMaker.enforce_snake_case))))(
        """{"userName":"a"}""", """{"user_name":"a"}""")
      result(writeToString(Renamed("a"))(using JsonCodecMaker.make)) shouldBe """{"n":"a"}"""
      check(writeToString[Payment](Card("1"))(using JsonCodecMaker.make),
        writeToString[Payment](Card("1"))(using JsonCodecMaker.make(CodecMakerConfig.withDiscriminatorFieldName(Some("kind"))
          .withAdtLeafClassNameMapper(x => JsonCodecMaker.simpleClassName(x).toLowerCase))))(
        """{"type":"Card","number":"1"}""", """{"kind":"card","number":"1"}""")
      check(readFromString(unknown)(using user),
        readFromString[User](unknown)(using JsonCodecMaker.make(CodecMakerConfig.withSkipUnexpectedFields(false))))("User(Ann,1)", "Error")
      check(readFromString(duplicated)(using user),
        readFromString[User](duplicated)(using JsonCodecMaker.make(CodecMakerConfig.withCheckFieldDuplication(false))))("Error", "User(Ann,2)")
      check(writeToString(order)(using JsonCodecMaker.make),
        writeToString(order)(using JsonCodecMaker.make(CodecMakerConfig.withTransientNone(false).withTransientEmpty(false))))(
        """{"id":1}""", """{"id":1,"note":null,"tags":[]}""")
      check(writeToString(Settings("a"))(using JsonCodecMaker.make),
        writeToString(Settings("a"))(using JsonCodecMaker.make(CodecMakerConfig.withTransientDefault(false))))(
        """{"name":"a"}""", """{"name":"a","theme":"dark"}""")
      check(readFromString[Amount](number(400))(using JsonCodecMaker.make),
        readFromString[Amount](number(400))(using JsonCodecMaker.make(CodecMakerConfig.withBigIntDigitsLimit(401))))(
        "Error", s"Amount(${"9" * 400})")
      def limited(n: Int): Seq[String] = Seq(
        (0 until n).map(i => s"\"$i\":$i").mkString("""{"map":{""", ",", "}}"),
        (0 until n).mkString("""{"set":[""", ",", "]}"),
        s"""{"bits":[${n - 1}]}""")
      limited(1024).foreach(x => readFromString[Limited](x)(using JsonCodecMaker.make))
      limited(1025).foreach { x =>
        check(readFromString[Limited](x)(using JsonCodecMaker.make),
          readFromString[Limited](x)(using JsonCodecMaker.make(CodecMakerConfig.withMapMaxInsertNumber(2000).withSetMaxInsertNumber(2000)
            .withBitSetValueLimit(2000))) ne null)("Error", "true")
      }
      readFromString[List[Int]](Seq.fill(100000)(1).mkString("[", ",", "]"))(using JsonCodecMaker.make).size shouldBe 100000
      assertDoesNotCompile("JsonCodecMaker.make[Tree]")
      result(readFromString[Tree]("""{"x":[""" * 100 + "]}" * 100)(using
        JsonCodecMaker.make(CodecMakerConfig.withAllowRecursiveTypes(true))) ne null) shouldBe "true"
      intercept[StackOverflowError](readFromString[Tree]("""{"x":[""" * 1000000)(using
        JsonCodecMaker.make(CodecMakerConfig.withAllowRecursiveTypes(true))))
      check(writeToString(ann)(using user), writeToString(ann, WriterConfig.withIndentionStep(2))(using user))(
        valid, "{\n  \"name\": \"Ann\",\n  \"age\": 1\n}")
      check(writeToString(cyrillic)(using user), writeToString(cyrillic, WriterConfig.withEscapeUnicode(true))(using user))(
        "{\"name\":\"\u0410\",\"age\":1}", """{"name":"\u0410","age":1}""")
      check(readFromString(withTail)(using user), readFromString(withTail, ReaderConfig.withCheckForEndOfInput(false))(using user))(
        "Error", "User(Ann,1)")
      check(readFromString(withName(5000000))(using user).name.length,
        readFromString(withName(5000000), ReaderConfig.withMaxCharBufSize(8 * 1024 * 1024))(using user).name.length)("Error", "5000000")
      message(readFromString(withError)(using user)) should include("buf:")
      message(readFromString(withError, ReaderConfig.withAppendHexDumpToParseException(false))(using user)) should not include "buf:"
      intercept[JsonReaderException](readFromString(withError)(using user)).getStackTrace shouldBe empty
      intercept[JsonReaderException](readFromString(withError, ReaderConfig.withThrowReaderExceptionWithStackTrace(true))(using user))
        .getStackTrace should not be empty
    }
    "change the behavior of borer" in {
      import io.bullet.borer._
      import io.bullet.borer.derivation.DerivationConfig
      import io.bullet.borer.derivation.MapBasedCodecs._

      final case class Renamed(@derivation.key("n") name: String)

      given Codec[User] = deriveCodec
      given Codec[Amount] = deriveCodec
      val config = Json.DecodingConfig.default
      def user(s: String, config: Json.DecodingConfig = config): User = Json.decode(bytes(s)).withConfig(config).to[User].value
      result(Json.encode(Renamed("a"))(using deriveEncoder).toUtf8String) shouldBe """{"n":"a"}"""
      check(Json.encode[Payment](Card("1"))(using deriveAllEncoders).toUtf8String, {
        given AdtEncodingStrategy = AdtEncodingStrategy.flat(typeMemberName = "kind")
        Json.encode[Payment](Card("1"))(using deriveAllEncoders).toUtf8String
      })("""{"Card":{"number":"1"}}""", """{"kind":"Card","number":"1"}""")
      check(Json.encode(Settings("a"))(using deriveEncoder).toUtf8String, {
        given DerivationConfig = DerivationConfig(encodeCaseClassMemberDefaultValues = true)
        Json.encode(Settings("a"))(using deriveEncoder).toUtf8String
      })("""{"name":"a"}""", """{"name":"a","theme":"dark"}""")
      check(Json.decode(bytes(number(40))).to[Amount].value,
        Json.decode(bytes(number(40))).withConfig(config.copy(maxNumberMantissaDigits = 100)).to[Amount].value)(
        "Error", s"Amount(${"9" * 40})")
      check(Json.encode(ann).toUtf8String, Json.encode(ann).withPrettyRendering(2).toUtf8String)(
        valid, "{\n  \"name\": \"Ann\",\n  \"age\": 1\n}")
      check(user(withTail), Json.decode(bytes(withTail)).withPrefixOnly.to[User].value)("Error", "User(Ann,1)")
      check(user(withName(5000)).name.length, user(withName(5000), config.copy(maxStringLength = 10)).name.length)("5000", "Error")
      check(user(withName(50)).name.length, user(withName(50), config.copy(maxStringLength = 10)).name.length)("50", "50") // fits in the buffer
      check(user(withName(2000000)).name.length, user(withName(2000000), config.copy(maxStringLength = 3000000)).name.length)("Error", "2000000")
    }
    "change the behavior of circe" in {
      import io.circe._
      import io.circe.derivation._
      import io.circe.jawn.{JawnParser, decode}

      def user(config: Configuration): Decoder[User] = ConfiguredDecoder.derived[User](using config)
      def settings(config: Configuration): Decoder[Settings] = ConfiguredDecoder.derived[Settings](using config)
      val config = Configuration.default
      val amount: Decoder[Amount] = io.circe.generic.semiauto.deriveDecoder
      val orderJson = io.circe.generic.semiauto.deriveEncoder[Order].apply(order)
      val cyrillicJson = Json.obj("name" -> Json.fromString("\u0410"))
      check(ConfiguredEncoder.derived[Login](using config).apply(Login("a")).noSpaces,
        ConfiguredEncoder.derived[Login](using config.withTransformMemberNames(renaming.snakeCase)).apply(Login("a")).noSpaces)(
        """{"userName":"a"}""", """{"user_name":"a"}""")
      result(Codec.forProduct2("n", "a")(User.apply)(x => (x.name, x.age)).apply(ann).noSpaces) shouldBe """{"n":"Ann","a":1}"""
      check(ConfiguredEncoder.derived[Payment](using config).apply(Card("1")).noSpaces,
        ConfiguredEncoder.derived[Payment](using config.withDiscriminator("kind")).apply(Card("1")).noSpaces)(
        """{"Card":{"number":"1"}}""", """{"number":"1","kind":"Card"}""")
      check(right(decode(withoutAge)(using settings(config))), right(decode(withoutAge)(using settings(config.withDefaults))))(
        "Error", "Settings(Ann,dark)")
      check(right(decode(unknown)(using user(config))), right(decode(unknown)(using user(config.withStrictDecoding))))("User(Ann,1)", "Error")
      check(right(decode(duplicated)(using user(config))),
        right(JawnParser(allowDuplicateKeys = false).decode(duplicated)(using user(config))))("User(Ann,2)", "Error")
      check(orderJson.noSpaces, Printer.noSpaces.copy(dropNullValues = true).print(orderJson))(
        """{"id":1,"note":null,"tags":[]}""", """{"id":1,"tags":[]}""")
      check(right(decode(number(200))(using amount)), right(JawnParser(maxValueSize = 100).decode(number(200))(using amount)))(
        s"Amount(${"9" * 200})", "Error")
      check(right(decode(withName(200))(using user(config))).name.length,
        right(JawnParser(maxValueSize = 100).decode(withName(200))(using user(config))).name.length)("200", "Error")
      check(cyrillicJson.noSpaces, Printer.indented("  ").print(cyrillicJson))("{\"name\":\"\u0410\"}", "{\n  \"name\" : \"\u0410\"\n}")
      check(cyrillicJson.noSpaces, Printer.noSpaces.copy(escapeNonAscii = true).print(cyrillicJson))(
        "{\"name\":\"\u0410\"}", """{"name":"\u0410"}""")
    }
    "change the behavior of circe with jsoniter-scala" in {
      import com.github.plokhotnyuk.jsoniter_scala.circe.JsoniterScalaCodec._
      import com.github.plokhotnyuk.jsoniter_scala.core._
      import io.circe.Json

      val codec = jsonC3c
      val withNulls = Json.obj("a" -> Json.Null, "b" -> Json.fromInt(1))
      check(writeToString(withNulls)(using codec), writeToString(withNulls)(using jsonCodec(doSerialize = (x: Json) => !x.isNull)))(
        """{"a":null,"b":1}""", """{"b":1}""")
      check(readFromString(number(400))(using codec).noSpaces, readFromString(number(400))(using
        jsonCodec(numberParser = (in: JsonReader) => Json.fromBigInt(in.readBigInt(null, 401)))).noSpaces)("Error", number(400))
      check(readFromString(nested(200))(using codec).noSpaces, readFromString(nested(200))(using jsonCodec(maxDepth = 300)).noSpaces)(
        "Error", nested(200))
      check(readFromString(withTail)(using codec).noSpaces,
        readFromString(withTail, ReaderConfig.withCheckForEndOfInput(false))(using codec).noSpaces)("Error", valid)
      check(writeToString(Json.fromString("\u0410"))(using codec),
        writeToString(Json.fromString("\u0410"), WriterConfig.withEscapeUnicode(true))(using codec))("\"\u0410\"", "\"\\u0410\"")
      check(readFromString(withName(5000000))(using codec).noSpaces.length,
        readFromString(withName(5000000), ReaderConfig.withMaxCharBufSize(8 * 1024 * 1024))(using codec).noSpaces.length)("Error", "5000019")
    }
    "change the behavior of fory-json-scala" in {
      import org.apache.fory.json.{PropertyNamingStrategy, _}
      import org.apache.fory.json.ForyJson
      import org.apache.fory.json.annotation.JsonProperty.{Include, NullHandling}
      import org.apache.fory.json.scala.ForyJsonScala

      def builder: ForyJsonBuilder = ForyJsonScala.builder()
      def user(json: ForyJson, s: String): User = json.fromJson(bytes(s), classOf[User])
      val byDefault = builder.build()
      check(byDefault.toJson(Login("a")), builder.withPropertyNamingStrategy(PropertyNamingStrategy.SNAKE_CASE).build().toJson(Login("a")))(
        """{"userName":"a"}""", """{"user_name":"a"}""")
      result(byDefault.toJson(ForyName("a"))) shouldBe """{"n":"a"}"""
      check(user(byDefault, withoutAge), user(builder.failOnMissingRequiredProperties(true).build(), withoutAge))("User(Ann,0)", "Error")
      check(user(byDefault, withNull), user(builder.onNullRead(NullHandling.FAIL).build(), withNull))("User(null,1)", "Error")
      check(byDefault.fromJson(bytes("""{"id":1,"note":null,"tags":[]}"""), classOf[Order]), builder.onNullRead(NullHandling.FAIL).build()
        .fromJson(bytes("""{"id":1,"note":null,"tags":[]}"""), classOf[Order]))("Order(1,None,List())", "Error") // also for options
      check(user(byDefault, duplicated), user(builder.failOnDuplicateProperties(true).build(), duplicated))("User(Ann,2)", "Error")
      check(byDefault.toJson(order), builder.defaultPropertyInclusion(Include.NON_EMPTY).build().toJson(order))(
        """{"id":1,"note":null,"tags":[]}""", """{"id":1}""")
      check(byDefault.toJson(Settings("a")), byDefault.toJson(ForySettings("a")))("""{"name":"a","theme":"dark"}""", """{"name":"a"}""")
      check(byDefault.toJson(cyrillic), builder.escapeNonAscii(true).build().toJson(cyrillic))(
        "{\"name\":\"\u0410\",\"age\":1}", """{"name":"\u0410","age":1}""")
      check(user(byDefault, nested(30)), user(builder.maxDepth(40).build(), nested(30)))("Error", "User(Ann,1)")
      result(byDefault.toPrettyJson(ann)) should include("\n")
      val tags = Seq.fill(1000)("\"\"").mkString("""{"id":1,"tags":[""", ",", "]}")
      check(byDefault.fromJson(bytes(tags), classOf[Order]).tags.size,
        builder.withMaxGraphMemoryBytes(1024).build().fromJson(bytes(tags), classOf[Order]).tags.size)("1000", "Error")
    }
    "change the behavior of jackson-module-scala" in {
      import tools.jackson.core.{StreamReadConstraints, StreamReadFeature}
      import tools.jackson.core.json.{JsonFactory, JsonWriteFeature}
      import tools.jackson.databind.{DeserializationFeature, PropertyNamingStrategies, SerializationFeature}
      import tools.jackson.databind.json.JsonMapper
      import tools.jackson.module.scala.DefaultScalaModule

      def builder: JsonMapper.Builder = JsonMapper.builder().addModule(DefaultScalaModule)
      def limited(f: StreamReadConstraints.Builder => StreamReadConstraints.Builder): JsonMapper =
        JsonMapper.builder(JsonFactory.builder().streamReadConstraints(f(StreamReadConstraints.builder()).build()).build())
          .addModule(DefaultScalaModule).build()
      def user(mapper: JsonMapper, s: String): User = mapper.readValue(s, classOf[User])
      val byDefault = builder.build()
      check(byDefault.writeValueAsString(Login("a")),
        builder.propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE).build().writeValueAsString(Login("a")))(
        """{"userName":"a"}""", """{"user_name":"a"}""")
      result(byDefault.writeValueAsString(JacksonName("a"))) shouldBe """{"n":"a"}"""
      check(byDefault.writeValueAsString(Card("1")), byDefault.writeValueAsString(JacksonCard("1")))(
        """{"number":"1"}""", """{"kind":"JacksonCard","number":"1"}""")
      check(byDefault.readValue("""{"kind":"JacksonCash","amount":1}""", classOf[JacksonPaymentWithoutSubTypes]),
        byDefault.readValue("""{"kind":"JacksonCard","number":"1"}""", classOf[JacksonPayment]))("Error", "JacksonCard(1)")
      check(user(byDefault, withoutAge), user(builder.enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES).build(), withoutAge))(
        "User(Ann,0)", "Error")
      check(byDefault.readValue(withoutAge, classOf[Settings]), builder.enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES)
        .build().readValue(withoutAge, classOf[Settings]))("Settings(Ann,dark)", "Error")
      check(user(byDefault, withNull), user(builder.enable(DeserializationFeature.FAIL_ON_NULL_CREATOR_PROPERTIES).build(), withNull))(
        "User(null,1)", "Error")
      check(user(byDefault, unknown), user(builder.enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build(), unknown))(
        "User(Ann,1)", "Error")
      check(user(byDefault, duplicated), user(builder.enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build(), duplicated))(
        "User(Ann,2)", "Error")
      check(byDefault.writeValueAsString(order), byDefault.writeValueAsString(JacksonOrder(1, None, Nil)))(
        """{"id":1,"note":null,"tags":[]}""", """{"id":1}""")
      result(byDefault.writeValueAsString(JacksonSettings("a"))) shouldBe """{"name":"a","theme":"dark"}""" // isn't for Scala defaults
      check(byDefault.readValue(number(1500), classOf[Amount]), limited(_.maxNumberLength(2000)).readValue(number(1500), classOf[Amount]))(
        "Error", s"Amount(${"9" * 1500})")
      check(user(byDefault, valid), user(limited(_.maxTokenCount(4)), valid))("User(Ann,1)", "Error")
      check(user(byDefault, nested(600)), user(limited(_.maxNestingDepth(700)), nested(600)))("Error", "User(Ann,1)")
      check(user(byDefault, withName(1000)).name.length, user(limited(_.maxStringLength(100)), withName(1000)).name.length)("1000", "Error")
      check(byDefault.writeValueAsString(ann), builder.enable(SerializationFeature.INDENT_OUTPUT).build().writeValueAsString(ann))(
        valid, "{\n  \"name\" : \"Ann\",\n  \"age\" : 1\n}")
      check(byDefault.writeValueAsString(cyrillic), builder.enable(JsonWriteFeature.ESCAPE_NON_ASCII).build().writeValueAsString(cyrillic))(
        "{\"name\":\"\u0410\",\"age\":1}", """{"name":"\u0410","age":1}""")
      check(user(byDefault, withTail), user(builder.disable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build(), withTail))(
        "Error", "User(Ann,1)")
      message(user(byDefault, withError)) should not include "\"Ann\""
      message(user(builder.enable(StreamReadFeature.INCLUDE_SOURCE_IN_LOCATION).build(), withError)) should include("\"Ann\"")
    }
    "change the behavior of json4s" in json4s()
    "change the behavior of play-json" in {
      import play.api.libs.functional.syntax._
      import play.api.libs.json._

      val cyrillicJson = Json.obj("name" -> "\u0410")
      given OFormat[Card] = Json.format
      given OFormat[Cash] = Json.format
      check(Json.toJson(Login("a"))(using Json.writes[Login]), {
        given JsonConfiguration = JsonConfiguration(naming = JsonNaming.SnakeCase)
        Json.toJson(Login("a"))(using Json.writes[Login])
      })("""{"userName":"a"}""", """{"user_name":"a"}""")
      result(((JsPath \ "n").format[String] and (JsPath \ "age").format[Int])(User.apply, x => (x.name, x.age)).writes(ann)) shouldBe
        """{"n":"Ann","age":1}"""
      check(Json.toJson[Payment](Card("1"))(using Json.writes[Payment]), {
        given JsonConfiguration = JsonConfiguration(discriminator = "kind", typeNaming = JsonNaming(_.split('.').last))
        Json.toJson[Payment](Card("1"))(using Json.writes[Payment])
      })("""{"number":"1","_type":"com.github.plokhotnyuk.jsoniter_scala.docs.Card"}""", """{"number":"1","kind":"Card"}""")
      check(Json.toJson(order)(using Json.writes[Order]), {
        given JsonConfiguration = JsonConfiguration(optionHandlers = OptionHandlers.WritesNull)
        Json.toJson(order)(using Json.writes[Order])
      })("""{"id":1,"tags":[]}""", """{"id":1,"note":null,"tags":[]}""")
      check(cyrillicJson, Json.prettyPrint(cyrillicJson))("{\"name\":\"\u0410\"}", "{\n  \"name\" : \"\u0410\"\n}")
      check(cyrillicJson, Json.asciiStringify(cyrillicJson))("{\"name\":\"\u0410\"}", """{"name":"\u0410"}""")
      JsonConfig.digitsLimitProperty shouldBe "play.json.parser.digitsLimit"
      JsonConfig.defaultDigitsLimit shouldBe 310
      def digits(options: String*): String = { // the property is read once, so other JVMs are needed
        val command = java.nio.file.Paths.get(System.getProperty("java.home"), "bin", "java").toString +: options :+ "-cp" :+
          System.getProperty("java.class.path") :+ PlayJsonDigits.getClass.getName.stripSuffix("$")
        new String(new ProcessBuilder(command*).start().getInputStream.readAllBytes, UTF_8).trim
      }
      check(digits(), digits(s"-D${JsonConfig.digitsLimitProperty}=500"))("Error", "400")
    }
    "change the behavior of smithy4s-json" in {
      import com.github.plokhotnyuk.jsoniter_scala.core.{ReaderConfig, WriterConfig}
      import smithy4s.{Blob, Document, Schema}
      import smithy4s.json.{Json, JsonPayloadCodecCompiler}
      import smithy4s.schema.FieldFilter
      import smithy4s.schema.Schema.{int, list, string, struct, union}

      val codecs = Json.payloadCodecs
      def read[A](schema: Schema[A], s: String, codecs: JsonPayloadCodecCompiler = codecs): A =
        right(codecs.decoders.fromSchema(schema).decode(Blob(s)))
      def write[A](schema: Schema[A], x: A, codecs: JsonPayloadCodecCompiler = codecs): String =
        codecs.encoders.fromSchema(schema).encode(x).toUTF8String
      val name = string.required[User]("name", _.name)
      val age = int.required[User]("age", _.age)
      val user = struct(name, age)(User.apply)
      val payment = union(
        struct(string.required[Card]("number", _.number))(Card.apply).oneOf[Payment]("Card"),
        struct(int.required[Cash]("amount", _.amount))(Cash.apply).oneOf[Payment]("Cash")
      ) {
        case _: Card => 0
        case _: Cash => 1
      }
      val orders = struct(int.required[Order]("id", _.id), string.optional[Order]("note", _.note),
        list(string).field[Order]("tags", _.tags).addHints(smithy.api.Default(Document.array())))(Order.apply)
      result(write(struct(name.addHints(smithy.api.JsonName("n")), age)(User.apply), ann)) shouldBe """{"n":"Ann","age":1}"""
      check(write(payment, Card("1")), write(payment.addHints(alloy.Discriminated("kind")), Card("1")))(
        """{"Card":{"number":"1"}}""", """{"kind":"Card","number":"1"}""")
      result(write(payment.addHints(alloy.Untagged()), Card("1"))) shouldBe """{"number":"1"}"""
      check(write(orders, order), write(orders, order, codecs.configureJsoniterCodecCompiler(_.withFieldFilter(FieldFilter.EncodeAll))))(
        """{"id":1}""", """{"id":1,"note":null,"tags":[]}""")
      val numbers = Seq.fill(1025)(1).mkString("[", ",", "]")
      read(list(int), Seq.fill(1024)(1).mkString("[", ",", "]")).size shouldBe 1024
      check(read(list(int), numbers).size, read(list(int), numbers, codecs.configureJsoniterCodecCompiler(_.withMaxArity(2000))).size)(
        "Error", "1025")
      check(write(user, cyrillic), write(user, cyrillic, codecs.withJsoniterWriterConfig(WriterConfig.withIndentionStep(2).withEscapeUnicode(true))))(
        "{\"name\":\"\u0410\",\"age\":1}", "{\n  \"name\": \"\\u0410\",\n  \"age\": 1\n}")
      check(read(user, withTail), read(user, withTail, codecs.withJsoniterReaderConfig(ReaderConfig.withCheckForEndOfInput(true))))(
        "User(Ann,1)", "Error")
      check(read(user, withName(5000000)).name.length,
        read(user, withName(5000000), codecs.withJsoniterReaderConfig(ReaderConfig.withMaxCharBufSize(8 * 1024 * 1024))).name.length)(
        "Error", "5000000")
    }
    "change the behavior of spray-json" in {
      import spray.json._
      import spray.json.DefaultJsonProtocol._

      object Snake extends DefaultJsonProtocol {
        override protected def extractFieldNames(classTag: scala.reflect.ClassTag[?]): Array[String] =
          super.extractFieldNames(classTag).map(_.replaceAll("([A-Z])", "_$1").toLowerCase)

        val format: RootJsonFormat[Login] = jsonFormat1(Login.apply)
      }

      object Nulls extends DefaultJsonProtocol with NullOptions {
        val format: RootJsonFormat[Order] = jsonFormat3(Order.apply)
      }

      val settings = JsonParserSettings.default
      check(jsonFormat1(Login.apply).write(Login("a")), Snake.format.write(Login("a")))("""{"userName":"a"}""", """{"user_name":"a"}""")
      result(jsonFormat(Login.apply, "n").write(Login("a"))) shouldBe """{"n":"a"}"""
      check(jsonFormat3(Order.apply).write(order), Nulls.format.write(order))("""{"id":1,"tags":[]}""", """{"id":1,"note":null,"tags":[]}""")
      check(JsonParser(number(200)), JsonParser(number(200), settings.withMaxNumberCharacters(201)))("Error", number(200))
      check(JsonParser(nested(1001)).asJsObject.fields.size, JsonParser(nested(1001), settings.withMaxDepth(2000)).asJsObject.fields.size)(
        "Error", "3") // isn't printed, because recursion of the printer can overflow the stack
      result(JsObject("a" -> JsNumber(1)).prettyPrint) shouldBe "{\n  \"a\": 1\n}"
    }
    "change the behavior of uPickle" in {
      object ByDefault extends upickle.AttributeTagged {
        given ReadWriter[User] = macroRW
        given ReadWriter[Login] = macroRW
        given ReadWriter[Settings] = macroRW
        given ReadWriter[UPickleName] = macroRW
        given ReadWriter[Card] = macroRW
        given ReadWriter[Cash] = macroRW
        given ReadWriter[Payment] = macroRW
      }

      object Configured extends upickle.AttributeTagged {
        override def tagName: String = "kind"

        override def serializeDefaults: Boolean = true

        override def allowUnknownKeys: Boolean = false

        override def objectAttributeKeyReadMap(s: CharSequence): CharSequence = s.toString.replace("_n", "N")

        override def objectAttributeKeyWriteMap(s: CharSequence): CharSequence = s.toString.replaceAll("([A-Z])", "_$1").toLowerCase

        given ReadWriter[User] = macroRW
        given ReadWriter[Login] = macroRW
        given ReadWriter[Settings] = macroRW
        given ReadWriter[Card] = macroRW
        given ReadWriter[Cash] = macroRW
        given ReadWriter[Payment] = macroRW
      }

      check(ByDefault.write(Login("a")), Configured.write(Login("a")))("""{"userName":"a"}""", """{"user_name":"a"}""")
      result(Configured.read[Login]("""{"user_name":"a"}""")) shouldBe "Login(a)"
      result(ByDefault.write(UPickleName("a"))) shouldBe """{"n":"a"}"""
      check(ByDefault.write[Payment](Card("1")), Configured.write[Payment](Card("1")))(
        """{"$type":"Card","number":"1"}""", """{"kind":"Card","number":"1"}""")
      check(ByDefault.read[User](unknown), Configured.read[User](unknown))("User(Ann,1)", "Error")
      check(ByDefault.write(Settings("a")), Configured.write(Settings("a")))("""{"name":"a"}""", """{"name":"a","theme":"dark"}""")
      check(ByDefault.write(ann), ByDefault.write(ann, indent = 2))(valid, "{\n  \"name\": \"Ann\",\n  \"age\": 1\n}")
      check(ByDefault.write(cyrillic), ByDefault.write(cyrillic, escapeUnicode = true))(
        "{\"name\":\"\u0410\",\"age\":1}", """{"name":"\u0410","age":1}""")
      val wrong = """{"name":"Ann","age":[]}"""
      message(ByDefault.read[User](wrong, trace = true)) should include("$['age']")
      message(ByDefault.read[User](wrong, trace = false)) should not include "$['age']"
      message(ByDefault.read[User](wrong)) should include("$['age']") // is traced by default
    }
    "change the behavior of weePickle" in {
      import com.fasterxml.jackson.core.{JsonFactory, StreamReadConstraints, StreamReadFeature}
      import com.fasterxml.jackson.core.json.JsonWriteFeature
      import com.rallyhealth.weejson.v1.jackson._
      import com.rallyhealth.weepickle.v1.WeePickle._

      given FromTo[User] = macroFromTo
      given FromTo[Amount] = macroFromTo
      given FromTo[WeePickleCard] = macroFromTo
      def limited(f: StreamReadConstraints.Builder => StreamReadConstraints.Builder): JsonParserOps =
        new JsonParserOps(new JsonFactory().setStreamReadConstraints(f(StreamReadConstraints.builder()).build())) {}
      def user(parser: JsonParserOps, s: String): User = parser(s).transform(ToScala[User])
      def enabled(feature: StreamReadFeature): JsonParserOps =
        new JsonParserOps(new JsonFactory().enable(feature.mappedFeature)) {}
      val ascii = new JsonGeneratorOps(new JsonFactory().enable(JsonWriteFeature.ESCAPE_NON_ASCII.mappedFeature)) {}
      result(FromScala(WeePickleName("a"))(using macroFrom).transform(ToJson.string)) shouldBe """{"n":"a"}"""
      result(FromScala(WeePickleSettings("a"))(using macroFrom).transform(ToJson.string)) shouldBe """{"name":"a"}"""
      result(FromScala[WeePicklePayment](WeePickleCard("1"))(using macroFrom).transform(ToJson.string)) shouldBe
        """{"kind":"com.github.plokhotnyuk.jsoniter_scala.docs.WeePickleCard","number":"1"}"""
      check(user(FromJson, duplicated), user(enabled(StreamReadFeature.STRICT_DUPLICATE_DETECTION), duplicated))("User(Ann,2)", "Error")
      check(FromJson(number(60)).transform(ToScala[Amount]), limited(_.maxNumberLength(50))(number(60)).transform(ToScala[Amount]))(
        s"Amount(${"9" * 60})", "Error")
      check(user(FromJson, valid), user(limited(_.maxTokenCount(4)), valid))("User(Ann,1)", "Error")
      check(user(FromJson, nested(20)), user(limited(_.maxNestingDepth(10)), nested(20)))("User(Ann,1)", "Error")
      check(user(FromJson, withName(100000)).name.length, user(limited(_.maxStringLength(10)), withName(100000)).name.length)("100000", "Error")
      check(FromScala(ann).transform(ToJson.string), FromScala(ann).transform(ToPrettyJson.string))(
        valid, "{\n  \"name\": \"Ann\",\n  \"age\": 1\n}")
      check(FromScala(cyrillic).transform(ToJson.string), FromScala(cyrillic).transform(ascii.string))(
        "{\"name\":\"\u0410\",\"age\":1}", """{"name":"\u0410","age":1}""")
      message(user(FromJson, withError)) should not include "\"Ann\""
      message(user(enabled(StreamReadFeature.INCLUDE_SOURCE_IN_LOCATION), withError)) should include("\"Ann\"")
    }
    "change the behavior of zio-blocks" in {
      import zio.blocks.schema.{Modifier, NameMapper, Schema}
      import zio.blocks.schema.json._

      final case class Renamed(@Modifier.rename("n") name: String)

      val deriver = JsonCodecDeriver
      def write[A](x: A, codec: JsonCodec[A], config: WriterConfig = WriterConfig): String = new String(codec.encode(x, config), UTF_8)
      val login = Schema.derived[Login]
      val user = Schema.derived[User]
      val payment = Schema.derived[Payment]
      val orders = Schema.derived[Order]
      val settings = Schema.derived[Settings]
      val codec = user.derive(deriver)
      check(write(Login("a"), login.derive(deriver)), write(Login("a"), login.derive(deriver.withFieldNameMapper(NameMapper.SnakeCase))))(
        """{"userName":"a"}""", """{"user_name":"a"}""")
      result(write(Renamed("a"), Schema.derived[Renamed].derive(deriver))) shouldBe """{"n":"a"}"""
      check(write(Card("1"), payment.derive(deriver)),
        write(Card("1"), payment.derive(deriver.withDiscriminatorKind(DiscriminatorKind.Field("kind")))))(
        """{"Card":{"number":"1"}}""", """{"kind":"Card","number":"1"}""")
      check(right(codec.decode(bytes(unknown))), right(user.derive(deriver.withRejectExtraFields(true)).decode(bytes(unknown))))(
        "User(Ann,1)", "Error")
      check(write(order, orders.derive(deriver)),
        write(order, orders.derive(deriver.withTransientNone(false).withTransientEmptyCollection(false))))(
        """{"id":1}""", """{"id":1,"note":null,"tags":[]}""")
      check(write(Settings("a"), settings.derive(deriver)), write(Settings("a"), settings.derive(deriver.withTransientDefaultValue(false))))(
        """{"name":"a"}""", """{"name":"a","theme":"dark"}""")
      check(write(cyrillic, codec), write(cyrillic, codec, WriterConfig.withIndentionStep(2).withEscapeUnicode(true)))(
        "{\"name\":\"\u0410\",\"age\":1}", "{\n  \"name\": \"\\u0410\",\n  \"age\": 1\n}")
      check(right(codec.decode(bytes(withTail))), right(codec.decode(bytes(withTail), ReaderConfig.withCheckForEndOfInput(false))))(
        "Error", "User(Ann,1)")
      check(right(codec.decode(bytes(withName(5000000)))).name.length,
        right(codec.decode(bytes(withName(5000000)), ReaderConfig.withMaxCharBufSize(8 * 1024 * 1024))).name.length)("Error", "5000000")
    }
    "change the behavior of zio-json" in {
      import zio.json._

      final case class Renamed(@jsonField("n") name: String)

      @jsonMemberNames(SnakeCase)
      final case class SnakeLogin(userName: String)

      @jsonNoExtraFields
      final case class Strict(name: String)

      @jsonExplicitNull
      @jsonExplicitEmptyCollections(encoding = false)
      final case class Explicit(id: Int, note: Option[String], tags: List[String])

      check(Login("a").toJson(using DeriveJsonEncoder.gen), {
        given JsonCodecConfiguration = JsonCodecConfiguration(fieldNameMapping = SnakeCase)
        Login("a").toJson(using DeriveJsonEncoder.gen)
      })("""{"userName":"a"}""", """{"user_name":"a"}""")
      result(SnakeLogin("a").toJson(using DeriveJsonEncoder.gen)) shouldBe """{"user_name":"a"}"""
      result(Renamed("a").toJson(using DeriveJsonEncoder.gen)) shouldBe """{"n":"a"}"""
      check(ZioJsonPayments.write(Card("1")), ZioJsonPayments.writeFlat(ZioJsonPayments.BankCard("1")))(
        """{"Card":{"number":"1"}}""", """{"kind":"bank_card","number":"1"}""")
      check(right(unknown.fromJson[User](using DeriveJsonDecoder.gen)), {
        given JsonCodecConfiguration = JsonCodecConfiguration(allowExtraFields = false)
        right(unknown.fromJson[User](using DeriveJsonDecoder.gen))
      })("User(Ann,1)", "Error")
      result(right(unknown.fromJson[Strict](using DeriveJsonDecoder.gen))) shouldBe "Error"
      check(order.toJson(using DeriveJsonEncoder.gen), Explicit(1, None, Nil).toJson(using DeriveJsonEncoder.gen))(
        """{"id":1,"tags":[]}""", """{"id":1,"note":null}""")
      result(ann.toJsonPretty(using DeriveJsonEncoder.gen)) shouldBe "{\n  \"name\" : \"Ann\",\n  \"age\" : 1\n}"
    }
    "change the behavior of zio-schema-json" in {
      import zio.schema._
      import zio.schema.annotation.{fieldName, rejectExtraFields}
      import zio.schema.codec.JsonCodec
      import zio.schema.codec.JsonCodec.{Configuration, DiscriminatorSetting, ExplicitConfig}

      final case class Renamed(@fieldName("n") name: String)

      @rejectExtraFields
      final case class Strict(name: String)

      val config = Configuration()
      def read[A](s: String, schema: Schema[A], config: Configuration = config): A =
        right(JsonCodec.jsonDecoder(config)(schema).decodeJson(s))
      def write[A](x: A, schema: Schema[A], config: Configuration = config, indent: Option[Int] = None): String =
        JsonCodec.jsonEncoder(config)(schema).encodeJson(x, indent).toString
      val login = DeriveSchema.gen[Login]
      val user = DeriveSchema.gen[User]
      val payment = DeriveSchema.gen[Payment]
      val orders = DeriveSchema.gen[Order]
      check(write(Login("a"), login), write(Login("a"), login, config.copy(fieldNameFormat = NameFormat.SnakeCase)))(
        """{"userName":"a"}""", """{"user_name":"a"}""")
      result(write(Renamed("a"), DeriveSchema.gen[Renamed])) shouldBe """{"n":"a"}"""
      check(write(Card("1"), payment), write(Card("1"), payment, config.copy(discriminatorSettings = DiscriminatorSetting.Name("kind"))))(
        """{"Card":{"number":"1"}}""", """{"kind":"Card","number":"1"}""")
      check(read(unknown, user), read(unknown, user, config.copy(rejectExtraFields = true)))("User(Ann,1)", "Error")
      result(read(unknown, DeriveSchema.gen[Strict])) shouldBe "Error"
      check(write(order, orders), write(order, orders, config.copy(explicitNulls = ExplicitConfig(encoding = false),
        explicitEmptyCollections = ExplicitConfig(encoding = false))))("""{"id":1,"note":null,"tags":[]}""", """{"id":1}""")
      check(write(ann, user), write(ann, user, indent = Some(0)))(valid, "{\n  \"name\" : \"Ann\",\n  \"age\" : 1\n}")
    }
  }

  @scala.annotation.nowarn
  private def json4s(): Unit = {
    import com.fasterxml.jackson.core.{JsonFactory, StreamReadConstraints, StreamReadFeature}
    import com.fasterxml.jackson.core.json.JsonWriteFeature
    import com.fasterxml.jackson.databind.{DeserializationFeature, ObjectMapper}
    import org.json4s._
    import org.json4s.prefs.EmptyValueStrategy

    def jackson(constraints: StreamReadConstraints.Builder => StreamReadConstraints.Builder = identity)
               (configure: ObjectMapper => Any = identity): org.json4s.jackson.JsonMethods = new org.json4s.jackson.JsonMethods {
      override lazy val mapper: ObjectMapper = {
        val mapper = new ObjectMapper(new JsonFactory().setStreamReadConstraints(constraints(StreamReadConstraints.builder()).build()))
        mapper.registerModule(new org.json4s.jackson.Json4sScalaModule {})
        configure(mapper)
        mapper
      }
    }
    val formats: Formats = DefaultFormats
    val renamed = FieldSerializer[User](FieldSerializer.renameTo("name", "n"), FieldSerializer.renameFrom("n", "name"))
    val parsers = Seq[String => JValue](org.json4s.jackson.JsonMethods.parse(_), org.json4s.native.JsonMethods.parse(_))
    val writers = Seq[(AnyRef, Formats) => String](
      (x, formats) => org.json4s.jackson.Serialization.write(x)(using formats),
      (x, formats) => org.json4s.native.Serialization.write(x)(using formats))
    result(org.json4s.jackson.JsonMethods.compact(Extraction.decompose(Login("a"))(using formats).snakizeKeys)) shouldBe
      """{"user_name":"a"}"""
    for (parse <- parsers) {
      def user(s: String, formats: Formats): User = parse(s).extract[User](using formats)
      result(user("""{"n":"Ann","age":1}""", formats + renamed)) shouldBe "User(Ann,1)"
      check(user(withNull, formats), user(withNull, DefaultFormats.disallowNull))("User(null,1)", "Error")
      check(user(unknown, formats), user(unknown, (formats + FieldSerializer[User]()).withStrictFieldDeserialization))("User(Ann,1)", "Error")
    }
    for (write <- writers) {
      result(write(ann, formats + renamed)) shouldBe """{"n":"Ann","age":1}"""
      check(write(Card("1"), formats), write(Card("1"), formats + ShortTypeHints(List(classOf[Card]), "kind")))(
        """{"number":"1"}""", """{"kind":"Card","number":"1"}""")
      result(write(Card("1"), formats + FullTypeHints(List(classOf[Payment]), "kind"))) shouldBe
        """{"kind":"com.github.plokhotnyuk.jsoniter_scala.docs.Card","number":"1"}"""
      check(write(order, formats), write(order, formats.withEmptyValueStrategy(EmptyValueStrategy.preserve)))(
        """{"id":1,"tags":[]}""", """{"id":1,"note":null,"tags":[]}""")
    }
    check(writers(1)(cyrillic, formats), writers(1)(cyrillic, formats.withEscapeUnicode))(
      "{\"name\":\"\u0410\",\"age\":1}", """{"name":"\u0410","age":1}""")
    val one = JObject("a" -> JInt(1))
    result(org.json4s.jackson.JsonMethods.pretty(one)) shouldBe "{\n  \"a\" : 1\n}"
    result(org.json4s.native.JsonMethods.pretty(org.json4s.native.JsonMethods.render(one))) shouldBe "{\n  \"a\":1\n}"
    val byDefault = org.json4s.jackson.JsonMethods
    def isParsed(methods: org.json4s.jackson.JsonMethods, s: String): Boolean = methods.parse(s) ne null
    check(isParsed(byDefault, number(60)), isParsed(jackson(_.maxNumberLength(50))(), number(60)))("true", "Error")
    check(isParsed(byDefault, valid), isParsed(jackson(_.maxTokenCount(4))(), valid))("true", "Error")
    check(isParsed(byDefault, nested(20)), isParsed(jackson(_.maxNestingDepth(10))(), nested(20)))("true", "Error")
    check(isParsed(byDefault, withName(20)), isParsed(jackson(_.maxStringLength(10))(), withName(20)))("true", "Error")
    check(isParsed(byDefault, withTail), isParsed(jackson()(_.enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)), withTail))(
      "true", "Error")
    check(byDefault.compact(JString("\u0410")),
      jackson()(_.getFactory.enable(JsonWriteFeature.ESCAPE_NON_ASCII.mappedFeature)).compact(JString("\u0410")))("\"\u0410\"", "\"\\u0410\"")
    message(byDefault.parse(withError)) should not include "\"Ann\""
    message(jackson()(_.getFactory.enable(StreamReadFeature.INCLUDE_SOURCE_IN_LOCATION.mappedFeature)).parse(withError)) should include("\"Ann\"")
  }
}

// Is started in a separate JVM
object PlayJsonDigits {
  def main(args: Array[String]): Unit = println {
    try play.api.libs.json.Json.parse("1" * 400).as[BigInt].toString.length
    catch {
      case _: Exception => "Error"
    }
  }
}

object ZioJsonPayments {
  import zio.json._

  @jsonDiscriminator("kind")
  @jsonHintNames(SnakeCase)
  sealed trait Flat

  final case class BankCard(number: String) extends Flat

  def write(x: Payment): String = x.toJson(using DeriveJsonEncoder.gen)

  def writeFlat(x: Flat): String = x.toJson(using DeriveJsonEncoder.gen)
}
