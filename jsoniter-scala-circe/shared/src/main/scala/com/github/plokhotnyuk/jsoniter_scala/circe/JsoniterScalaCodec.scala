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

package com.github.plokhotnyuk.jsoniter_scala.circe

import com.github.plokhotnyuk.jsoniter_scala.core.{JsonReader, JsonValueCodec, JsonWriter}
import io.circe._

/** Codecs of jsoniter-scala for circe's `Json`, that replace the parser and printer of circe. */
object JsoniterScalaCodec {
  /**
   * The implicit instance of jsoniter-scala's value codec for circe's Json.
   *
   * Uses default parameters for `JsoniterScalaCodec.jsonCodec`.
   */
  implicit val jsonC3c: JsonValueCodec[Json] = jsonCodec()

  /**
   * Creates a JSON value codec that parses and serializes JSON values to/from circe's JSON AST.
   *
   * @param maxDepth the max depth of nested JSON arrays and objects for decoding and encoding
   * @param initialSize the initial size hint for maps of JSON object fields
   * @param doSerialize returns `true` for values of JSON object fields to serialize
   * @param numberParser parses JSON numbers
   * @return the JSON codec
   */
  def jsonCodec(
      maxDepth: Int,
      initialSize: Int,
      doSerialize: Json => Boolean,
      numberParser: JsonReader => Json): JsonValueCodec[Json] =
    jsonCodec(maxDepth, initialSize, doSerialize, numberParser, io.circe.JsoniterScalaCodec.defaultNumberSerializer)

  /**
   * Creates a JSON value codec that parses and serializes JSON values to/from circe's JSON AST.
   *
   * @param maxDepth the max depth of nested JSON arrays and objects for decoding and encoding
   * @param initialSize the initial size hint for maps of JSON object fields
   * @param doSerialize returns `true` for values of JSON object fields to serialize
   * @param numberParser parses JSON numbers
   * @param numberSerializer serializes JSON numbers
   * @return the JSON codec
   */
  def jsonCodec(
      maxDepth: Int,
      initialSize: Int,
      doSerialize: Json => Boolean,
      numberParser: JsonReader => Json,
      numberSerializer: (JsonWriter, JsonNumber) => Unit): JsonValueCodec[Json] =
    new io.circe.JsoniterScalaCodec(maxDepth, initialSize, doSerialize, numberParser, numberSerializer)

  /**
   * Creates a JSON value codec that parses and serializes JSON values to/from circe's JSON AST.
   *
   * @param maxDepth the max depth of nested JSON arrays and objects for decoding and encoding (128 by default)
   * @param initialSize the initial size hint for maps of JSON object fields (8 by default)
   * @param doSerialize returns `true` for values of JSON object fields to serialize (always `true` by default)
   * @param numberParser parses JSON numbers (`io.circe.JsoniterScalaCodec.defaultNumberParser` by default)
   * @param numberSerializer serializes JSON numbers (`io.circe.JsoniterScalaCodec.defaultNumberSerializer` by default)
   * @param sortKeys turns on sorting of JSON object keys by `String.compareTo` (`false` by default)
   * @return the JSON codec
   */
  def jsonCodec(
      maxDepth: Int = 128,
      initialSize: Int = 8,
      doSerialize: Json => Boolean = _ => true,
      numberParser: JsonReader => Json = io.circe.JsoniterScalaCodec.defaultNumberParser,
      numberSerializer: (JsonWriter, JsonNumber) => Unit = io.circe.JsoniterScalaCodec.defaultNumberSerializer,
      sortKeys: Boolean = false): JsonValueCodec[Json] =
    new io.circe.JsoniterScalaCodec(maxDepth, initialSize, doSerialize, numberParser, numberSerializer, sortKeys)
}
