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

package com.github.plokhotnyuk.jsoniter_scala.benchmark.json

import com.github.plokhotnyuk.jsoniter_scala.core.JsonValueCodec
import com.github.plokhotnyuk.jsoniter_scala.macros.{CodecMakerConfig, JsonCodecMaker}
import org.apache.fory.json.ForyJson
import org.apache.fory.json.scala.{ForyJsonScala, ScalaJsonCodec, ScalaTypeRef}
import org.apache.fory.reflect.TypeRef

// Codecs that are derived for Scala 3 enums, are in separate objects to not initialize or link unused ones
object ScalaEnumCodecs {
  object Circe {
    import io.circe.Codec
    import io.circe.derivation.{Configuration, ConfiguredEnumCodec}

    private given Configuration = Configuration.default
    implicit val suitC3c: Codec[SuitScalaEnum] = ConfiguredEnumCodec.derived[SuitScalaEnum]
  }

  object Fory {
    val foryJson: ForyJson = ForyJsonScala.builder()
      .registerCodec(classOf[SuitScalaEnum], ScalaJsonCodec.stringEnum[SuitScalaEnum])
      .build()
    val arrayOfSuitsType: TypeRef[Array[SuitScalaEnum]] = ScalaTypeRef[Array[SuitScalaEnum]]
  }

  object JsoniterScala {
    implicit val suitArrayCodec: JsonValueCodec[Array[SuitScalaEnum]] =
      JsonCodecMaker.make(CodecMakerConfig.withDiscriminatorFieldName(None))
  }

  object UPickle { // FIXME: `ReadWriter.derived` of uPickle fails for enums when the `-Xcheck-macros` option is turned on
    import com.github.plokhotnyuk.jsoniter_scala.benchmark.json.UPickleReaderWriters._

    implicit val suitReadWriter: ReadWriter[SuitScalaEnum] = readwriter[String].bimap[SuitScalaEnum](_.toString, SuitScalaEnum.valueOf)
  }

  object ZioBlocks {
    import zio.blocks.schema.Schema
    import zio.blocks.schema.json._

    val suitArrayCodec: JsonCodec[Array[SuitScalaEnum]] = Schema.derived[Array[SuitScalaEnum]].jsonCodec
  }

  object ZioJson {
    import zio.json.{DeriveJsonCodec, JsonCodec}

    implicit val suitC3c: JsonCodec[SuitScalaEnum] = DeriveJsonCodec.gen
  }

  object ZioSchemaJson {
    import zio.json.JsonCodec
    import zio.schema.{DeriveSchema, Schema}
    import zio.schema.codec.JsonCodec.jsonCodec

    val suitArrayCodec: JsonCodec[Array[SuitScalaEnum]] = {
      implicit val s1: Schema[SuitScalaEnum] = DeriveSchema.gen
      jsonCodec(ZioSchemaJsonCodecs.array[SuitScalaEnum])
    }
  }
}
