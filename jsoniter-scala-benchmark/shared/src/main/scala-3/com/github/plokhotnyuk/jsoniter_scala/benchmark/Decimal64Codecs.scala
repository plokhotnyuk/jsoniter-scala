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

package com.github.plokhotnyuk.jsoniter_scala.benchmark

import com.github.plokhotnyuk.jsoniter_scala.core.{JsonReader, JsonValueCodec, JsonWriter}
import scala.collection.mutable.ArrayBuilder

// Separate objects are used to link codecs only for libraries that are supported by the target platform.
// Fory, Jackson, and json4s select codecs by runtime classes, so their codecs are for whole arrays (`long[]` in runtime)
// and are registered in separate instances to not affect other benchmarks.
object Decimal64Codecs {
  object BorerCodecs {
    import io.bullet.borer.{Decoder, Encoder}

    given Encoder[Decimal64] = Encoder.forJBigDecimal.contramap((x: Decimal64) => x.toBigDecimal)
    given Decoder[Decimal64] = // canonized because borer parses `1.2E+3` as an integer with trailing zeros
      Decoder.forJBigDecimal().map(x => Decimal64.fromBigDecimal(x).canonize())
  }

  object CirceCodecs {
    import io.circe.{Codec, Decoder, Encoder}

    given Codec[Decimal64] = Codec.from(Decoder.decodeJavaBigDecimal.map(x => Decimal64.fromBigDecimal(x)),
      Encoder.encodeJavaBigDecimal.contramap((x: Decimal64) => x.toBigDecimal))
  }

  object CirceJsoniterCodecs {
    import com.github.plokhotnyuk.jsoniter_scala.circe.CirceCodecs.bigDecimalC3C
    import io.circe.{Codec, Decoder, DecodingFailure}

    given Codec[Decimal64] = Codec.from( // `bigDecimalC3C` isn't used for decoding because it rounds to 34 digits before
      Decoder.instance(c => c.value.asNumber.flatMap(_.toBigDecimal) match {
        case Some(x) => new Right(Decimal64.fromBigDecimal(x.bigDecimal))
        case _ => new Left(DecodingFailure("expected number", c.history))
      }),
      bigDecimalC3C.contramap((x: Decimal64) => BigDecimal(x.toBigDecimal)))
  }

  object ForyCodecs {
    import org.apache.fory.json.ForyJson
    import org.apache.fory.json.codec.AbstractJsonValueCodec
    import org.apache.fory.json.reader.{JsonReader => ForyJsonReader}
    import org.apache.fory.json.scala.ForyJsonScala
    import org.apache.fory.json.writer.{JsonWriter => ForyJsonWriter}

    // A wrapper is used because registration of codecs for `long[]` is not allowed
    final class Decimal64s(val xs: Array[Decimal64])

    val foryJson: ForyJson = ForyJsonScala.builder()
      .registerCodec(classOf[Decimal64s], new AbstractJsonValueCodec[Decimal64s] {
        override def write(writer: ForyJsonWriter, x: Decimal64s): Unit = {
          val xs = x.xs
          writer.writeArrayStart()
          var i = 0
          while (i < xs.length) {
            writer.writeComma(i)
            writer.writeBigDecimal(xs(i).toBigDecimal)
            i += 1
          }
          writer.writeArrayEnd()
        }

        override def read(reader: ForyJsonReader): Decimal64s = {
          val xs = new ArrayBuilder.ofLong
          reader.expectNextToken('[')
          if (!reader.consumeNextToken(']')) {
            while ({
              xs.addOne(Decimal64.toUnderlying(Decimal64.fromBigDecimal(reader.readBigDecimal())))
              reader.consumeNextCommaOrEndArray()
            }) ()
          }
          new Decimal64s(xs.result().asInstanceOf[Array[Decimal64]])
        }
      })
      .build()
  }

  object JacksonSerDesers {
    import tools.jackson.core.{JsonGenerator, JsonParser, JsonToken}
    import tools.jackson.databind.{DeserializationContext, ObjectMapper, SerializationContext, ValueDeserializer, ValueSerializer}
    import tools.jackson.databind.json.JsonMapper
    import tools.jackson.databind.module.SimpleModule

    val jacksonMapper: ObjectMapper =
      com.github.plokhotnyuk.jsoniter_scala.benchmark.JacksonSerDesers.jacksonMapper.rebuild[JsonMapper, JsonMapper.Builder]()
        .addModule(new SimpleModule()
          .addSerializer(classOf[Array[Decimal64]], new ValueSerializer[Array[Decimal64]] {
            override def serialize(xs: Array[Decimal64], gen: JsonGenerator, ctxt: SerializationContext): Unit = {
              gen.writeStartArray()
              var i = 0
              while (i < xs.length) {
                gen.writeNumber(xs(i).toBigDecimal)
                i += 1
              }
              gen.writeEndArray()
            }
          })
          .addDeserializer(classOf[Array[Decimal64]], new ValueDeserializer[Array[Decimal64]] {
            override def deserialize(p: JsonParser, ctxt: DeserializationContext): Array[Decimal64] = {
              if (!p.isExpectedStartArrayToken) ctxt.reportInputMismatch(this, "expected array")
              val xs = new ArrayBuilder.ofLong
              while (p.nextToken() ne JsonToken.END_ARRAY) {
                xs.addOne(Decimal64.toUnderlying(Decimal64.fromBigDecimal(p.getDecimalValue)))
              }
              xs.result().asInstanceOf[Array[Decimal64]]
            }
          }))
        .build()
  }

  object Json4sFormats {
    import org.json4s._

    given Manifest[Array[Decimal64]] = Manifest.Long.arrayManifest.asInstanceOf[Manifest[Array[Decimal64]]]
    given Formats = DefaultFormats.withBigDecimal.withBigInt + new CustomSerializer[Array[Decimal64]](_ => ({
      case JArray(vs) =>
        val xs = new Array[Decimal64](vs.size)
        var i = 0
        vs.foreach { v =>
          xs(i) = Decimal64.fromBigDecimal(v match {
            case jd: JDecimal => jd.num.bigDecimal
            case ji: JInt => new java.math.BigDecimal(ji.num.bigInteger)
            case _ => throw new MappingException("expected number")
          })
          i += 1
        }
        xs
    }, {
      case xs: Array[Decimal64] => new JArray(xs.foldRight(List.empty[JValue]) { (x, acc) =>
        new JDecimal(BigDecimal(x.toBigDecimal)) :: acc
      })
    }))
  }

  object JsoniterScalaCodecs {
    import com.github.plokhotnyuk.jsoniter_scala.macros.JsonCodecMaker

    private given JsonValueCodec[Decimal64] = new JsonValueCodec[Decimal64] {
      override def decodeValue(in: JsonReader, default: Decimal64): Decimal64 = Decimal64.fromUnderlying(in.readDecimal64())

      override def encodeValue(x: Decimal64, out: JsonWriter): Unit = out.writeDecimal64Val(Decimal64.toUnderlying(x))

      override val nullValue: Decimal64 = Decimal64.fromUnderlying(0L)
    }
    given arrayCodec: JsonValueCodec[Array[Decimal64]] = JsonCodecMaker.make
  }

  object PlayJsonFormats {
    import play.api.libs.json._

    // FIXME: Play-JSON parsers round to 34 digits before, that can be changed by global settings only, so numbers that have
    // more digits and are close to the middle between adjacent `Decimal64` values can be rounded to the wrong one
    given Format[Decimal64] = Format(Reads.javaBigDecReads.map(x => Decimal64.fromBigDecimal(x)),
      Writes((x: Decimal64) => new JsNumber(BigDecimal(x.toBigDecimal))))
  }

  object Smithy4sJCodecs {
    import com.github.plokhotnyuk.jsoniter_scala.core.JsonCodec
    import smithy4s.Bijection
    import smithy4s.json.internals.Util
    import smithy4s.schema.Schema._
    import scala.collection.immutable.ArraySeq

    given JsonCodec[Array[Decimal64]] = {
      val decimal64Bijection = Bijection[Long, Decimal64](x => Decimal64.fromUnderlying(x), x => Decimal64.toUnderlying(x))
      val decimal64JCodec = new JsonCodec[Decimal64] {
        override def decodeValue(in: JsonReader, default: Decimal64): Decimal64 = Decimal64.fromUnderlying(in.readDecimal64())

        override def encodeValue(x: Decimal64, out: JsonWriter): Unit = out.writeDecimal64Val(Decimal64.toUnderlying(x))

        override def nullValue: Decimal64 = Decimal64.fromUnderlying(0L)

        override def decodeKey(in: JsonReader): Decimal64 = Decimal64.fromUnderlying(in.readKeyAsDecimal64())

        override def encodeKey(x: Decimal64, out: JsonWriter): Unit = out.writeDecimal64Key(Decimal64.toUnderlying(x))
      }
      Util.deriveJsonCodec(bijection(indexedSeq(long.biject(decimal64Bijection)), (x: IndexedSeq[Decimal64]) => x.toArray,
        (x: Array[Decimal64]) => ArraySeq.unsafeWrapArray(x)), decimal64Bijection, decimal64JCodec)
    }
  }

  object SprayFormats {
    import spray.json._

    given JsonFormat[Decimal64] = new JsonFormat[Decimal64] {
      def read(json: JsValue): Decimal64 = json match {
        case jn: JsNumber => Decimal64.fromBigDecimal(jn.value.bigDecimal)
        case _ => deserializationError("expected number")
      }

      def write(obj: Decimal64): JsValue = new JsNumber(BigDecimal(obj.toBigDecimal))
    }
  }

  object UPickleReaderWriters {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.UPickleReaderWriters._
    import upickle.core.Visitor

    given Reader[Decimal64] = new SimpleReader[Decimal64] {
      override val expectedMsg = "expected number"

      override def visitFloat64StringParts(s: CharSequence, decIndex: Int, expIndex: Int, index: Int): Decimal64 =
        Decimal64.fromBigDecimal(new java.math.BigDecimal(s.toString))
    }
    given Writer[Decimal64] = new Writer[Decimal64] {
      def write0[R](out: Visitor[_, R], v: Decimal64): R = out.visitFloat64String(v.toBigDecimal.toString, -1)
    }
  }

  object WeePickleFromTos {
    import com.rallyhealth.weepickle.v1.WeePickle.{From, To, ToBigDecimal}
    import com.rallyhealth.weepickle.v1.core.Visitor

    given From[Decimal64] = new From[Decimal64] {
      def transform0[R](v: Decimal64, out: Visitor[_, R]): R = out.visitFloat64String(v.toBigDecimal.toString)
    }
    given To[Decimal64] = ToBigDecimal.map(x => Decimal64.fromBigDecimal(x.bigDecimal))
  }

  object ZioBlocksCodecs {
    import zio.blocks.schema.Schema
    import zio.blocks.schema.json.{JsonCodec, JsonCodecDeriver, JsonReader, JsonWriter}
    import zio.blocks.typeid.TypeId
    import java.math.MathContext

    // FIXME: zio-blocks fails with an out of bounds error when parsing arrays of opaque types, so the codec is derived for
    // `Array[Long]` (the same `long[]` in runtime) with a custom codec that treats `Long` values as bits of `Decimal64`
    val arrayCodec: JsonCodec[Array[Decimal64]] = Schema.derived[Array[Long]]
      .deriving(JsonCodecDeriver)
      .instance(
        TypeId.long,
        new JsonCodec[Long] {
          override def decodeValue(in: JsonReader): Long =
            Decimal64.toUnderlying(Decimal64.fromBigDecimal(in.readBigDecimal(MathContext.UNLIMITED, // to not round twice
              JsonReader.bigDecimalScaleLimit, JsonReader.bigDecimalDigitsLimit).bigDecimal))

          override def encodeValue(x: Long, out: JsonWriter): Unit =
            JsonCodec.bigDecimalCodec.encodeValue(BigDecimal(Decimal64.fromUnderlying(x).toBigDecimal), out)
        }
      )
      .derive
      .asInstanceOf[JsonCodec[Array[Decimal64]]]
  }

  object ZioJsonCodecs {
    import zio.json.{JsonCodec, JsonDecoder, JsonEncoder}

    given JsonCodec[Decimal64] = new JsonCodec[Decimal64](
      JsonEncoder.bigDecimal.contramap((x: Decimal64) => x.toBigDecimal),
      JsonDecoder.bigDecimal.map(x => Decimal64.fromBigDecimal(x)))
  }

  object ZioSchemaJsonCodecs {
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.ZioSchemaJsonCodecs.array
    import zio.json.JsonCodec
    import zio.schema.Schema
    import zio.schema.codec.JsonCodec.jsonCodec

    private given Schema[Decimal64] =
      Schema.primitive[java.math.BigDecimal].transform(x => Decimal64.fromBigDecimal(x), _.toBigDecimal)
    val arrayCodec: JsonCodec[Array[Decimal64]] = jsonCodec(array[Decimal64])
  }
}
