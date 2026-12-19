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

package smithy4s.json.internals

import com.github.plokhotnyuk.jsoniter_scala.core._
import smithy4s.{Bijection, Schema}
import smithy4s.json.JsoniterCodecCompiler
import smithy4s.schema.{CompilationCache, FieldFilter}

object Util {
  // Derives a codec for the schema using the provided codec for values that are defined by the provided bijection
  def deriveJsonCodec[A, B](schema: Schema[A], bijection: Bijection[?, B], codec: JsonCodec[B]): JsonCodec[A] = {
    val jCodec = new JCodec[B] {
      override def expecting: String = "custom value"

      override def decodeValue(cursor: Cursor, in: JsonReader): B = codec.decodeValue(in, codec.nullValue)

      override def encodeValue(x: B, out: JsonWriter): Unit = codec.encodeValue(x, out)

      override def decodeKey(in: JsonReader): B = codec.decodeKey(in)

      override def encodeKey(x: B, out: JsonWriter): Unit = codec.encodeKey(x, out)
    }
    schema.compile(new SchemaVisitorJCodec(
      maxArity = JsoniterCodecCompiler.defaultMaxArity,
      infinitySupport = false,
      flexibleCollectionsSupport = false,
      lenientTaggedUnionDecoding = false,
      lenientNumericDecoding = false,
      cache = CompilationCache.make[JCodec],
      fieldFilter = FieldFilter.Default
    ) {
      override def biject[C, D](s: Schema[C], b: Bijection[C, D]): JCodec[D] =
        if (b eq bijection) jCodec.asInstanceOf[JCodec[D]]
        else super.biject(s, b)
    })
  }
}
