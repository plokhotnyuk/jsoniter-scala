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

import com.github.plokhotnyuk.jsoniter_scala.core._

/**
 * Parser of `java.math.BigDecimal` values for codecs from the `io.circe` package. For internal use only.
 */
object BigDecimalParser {
  // Parsing of numbers doesn't call user code, so pooled parsers are safe for nested calls of circe decoders
  private[this] val pool = new ThreadLocal[BigDecimalParser] {
    override def initialValue(): BigDecimalParser = new BigDecimalParser
  }
  private val readerConfig = ReaderConfig.withAppendHexDumpToParseException(false)
    .withPreferredBufSize(512).withMaxBufSize(512).withPreferredCharBufSize(0).withMaxCharBufSize(0)

  /**
   * Parses a JSON number, allowing leading zeros.
   *
   * @param s the string to parse
   * @param mc the math context for rounding
   * @param digitsLimit the exclusive limit of decimal digits in the mantissa
   * @return the parsed value, or `null` for malformed input or when `digitsLimit` or `JsonReader.bigDecimalScaleLimit`
   *         is exceeded
   */
  def parse(s: String, mc: java.math.MathContext, digitsLimit: Int): java.math.BigDecimal =
    pool.get.parse(s, mc, digitsLimit)
}

private final class BigDecimalParser extends JsonValueCodec[java.math.BigDecimal] {
  private[this] val buf = new Array[Byte](512) // longer strings are parsed using a temporary buffer
  private[this] val reader = new JsonReader(buf, charBuf = new Array[Char](0))
  private[this] var mc: java.math.MathContext = _
  private[this] var digitsLimit: Int = _

  def parse(s: String, mc: java.math.MathContext, digitsLimit: Int): java.math.BigDecimal = {
    this.mc = mc
    this.digitsLimit = digitsLimit
    val len = s.length
    try {
      if (len > buf.length) reader.read(this, s, BigDecimalParser.readerConfig)
      else {
        var bits, i = 0
        while (i < len) { // it is faster than `s.getBytes(UTF_8)` for non-JVM platforms
          val ch = s.charAt(i)
          buf(i) = ch.toByte
          bits |= ch
          i += 1
        }
        if (bits < 0x80) reader.read(this, buf, 0, len, BigDecimalParser.readerConfig)
        else null
      }
    } catch {
      case _: JsonReaderException => null
    }
  }

  override def decodeValue(in: JsonReader, default: java.math.BigDecimal): java.math.BigDecimal = {
    val x = in.readBigDecimal(isToken = false, null, mc, JsonReader.bigDecimalScaleLimit, digitsLimit)
    if (in.hasRemaining()) in.decodeError("expected end of input")
    x.bigDecimal
  }

  override def encodeValue(x: java.math.BigDecimal, out: JsonWriter): Unit = out.writeVal(x)

  override def nullValue: java.math.BigDecimal = null
}
