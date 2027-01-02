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

package com.github.plokhotnyuk.jsoniter_scala.core

import java.nio.charset.StandardCharsets.UTF_8
import scala.annotation.switch
import scala.scalajs.{LinkingInfo, js}
import scala.scalajs.js.annotation.JSGlobal
import scala.scalajs.js.typedarray._

@js.native
@JSGlobal("String")
private[core] object JsString extends js.Object {
  def fromCharCode(codes: Int*): String = js.native
}

@js.native
@JSGlobal
private[core] class TextDecoder(label: String, options: js.Object) extends js.Object {
  def decode(input: ArrayBufferView): String = js.native
}

// In Scala.js `new String(...)` appends chars one by one, so here each `String.fromCharCode` call creates a chunk of
// up to 32 chars. Strings from 1024 chars or bytes, or from 768 bytes when all of them are ASCII ones, are decoded by
// `TextDecoder` when it is available
private[core] object JsStrings {
  // A buffer for decoded chars that is shared between calls of `fromUtf8Bytes` because JS runtimes are single-threaded
  // and the method is not reentrant. It has space for 9 chars, so a surrogate pair can be added when it holds 7 chars
  private[this] val charBuf = new Array[Char](9)

  // Decoders are `null` if they are not supported by the JS runtime or, for UTF-16, have a different byte order, and for
  // WebAssembly, where copying of arrays to JS typed arrays is slower than creation of strings by chunks
  private[this] val utf16Decoder =
    if (LinkingInfo.isWebAssembly) null
    else try {
      val decoder = new TextDecoder("utf-16le", js.Dynamic.literal(ignoreBOM = true))
      if (decoder.decode(Array('A').toTypedArray) == "A") decoder
      else null
    } catch {
      case _: js.JavaScriptException => null
    }
  private[this] val utf8Decoder =
    if (LinkingInfo.isWebAssembly) null
    else try new TextDecoder("utf-8", js.Dynamic.literal(fatal = true, ignoreBOM = true))
    catch {
      case _: js.JavaScriptException => null
    }

  /**
    * Creates a string from chars of the provided array.
    *
    * Surrogate chars are not validated here: the parser of JSON strings and keys accepts only valid surrogate pairs.
    * Unpaired surrogate chars are possible only in error messages with strings supplied by callers, and when
    * `TextDecoder` is used (from 1024 chars) they are replaced by the replacement character (U+FFFD).
    *
    * @param cs the array with chars
    * @param from the start position
    * @param len the number of chars
    * @return a string with the specified chars
    */
  def fromChars(cs: Array[Char], from: Int, len: Int): String = {
    val limit = from + len
    var s = ""
    var i = from
    if (len >= 1024 && (utf16Decoder ne null)) {
      s = utf16Decoder.decode(java.util.Arrays.copyOfRange(cs, from, limit).toTypedArray) // `toTypedArray` copies whole arrays
      i = limit
    }
    if (len >= 16) {
      while (i + 32 <= limit) {
        s += JsString.fromCharCode(cs(i).toInt, cs(i + 1).toInt, cs(i + 2).toInt, cs(i + 3).toInt, cs(i + 4).toInt, cs(i + 5).toInt,
          cs(i + 6).toInt, cs(i + 7).toInt, cs(i + 8).toInt, cs(i + 9).toInt, cs(i + 10).toInt, cs(i + 11).toInt,
          cs(i + 12).toInt, cs(i + 13).toInt, cs(i + 14).toInt, cs(i + 15).toInt, cs(i + 16).toInt,
          cs(i + 17).toInt, cs(i + 18).toInt, cs(i + 19).toInt, cs(i + 20).toInt, cs(i + 21).toInt,
          cs(i + 22).toInt, cs(i + 23).toInt, cs(i + 24).toInt, cs(i + 25).toInt, cs(i + 26).toInt,
          cs(i + 27).toInt, cs(i + 28).toInt, cs(i + 29).toInt, cs(i + 30).toInt, cs(i + 31).toInt)
        i += 32
      }
      if (i + 16 <= limit) {
        s += JsString.fromCharCode(cs(i).toInt, cs(i + 1).toInt, cs(i + 2).toInt, cs(i + 3).toInt, cs(i + 4).toInt, cs(i + 5).toInt,
          cs(i + 6).toInt, cs(i + 7).toInt, cs(i + 8).toInt, cs(i + 9).toInt, cs(i + 10).toInt, cs(i + 11).toInt,
          cs(i + 12).toInt, cs(i + 13).toInt, cs(i + 14).toInt, cs(i + 15).toInt)
        i += 16
      }
    }
    if (i + 8 <= limit) {
      s += JsString.fromCharCode(cs(i).toInt, cs(i + 1).toInt, cs(i + 2).toInt, cs(i + 3).toInt, cs(i + 4).toInt,
        cs(i + 5).toInt, cs(i + 6).toInt, cs(i + 7).toInt)
      i += 8
    }
    (limit - i: @switch) match {
      case 0 => s
      case 1 => s + JsString.fromCharCode(cs(i).toInt)
      case 2 => s + JsString.fromCharCode(cs(i).toInt, cs(i + 1).toInt)
      case 3 => s + JsString.fromCharCode(cs(i).toInt, cs(i + 1).toInt, cs(i + 2).toInt)
      case 4 => s + JsString.fromCharCode(cs(i).toInt, cs(i + 1).toInt, cs(i + 2).toInt, cs(i + 3).toInt)
      case 5 => s + JsString.fromCharCode(cs(i).toInt, cs(i + 1).toInt, cs(i + 2).toInt, cs(i + 3).toInt,
        cs(i + 4).toInt)
      case 6 => s + JsString.fromCharCode(cs(i).toInt, cs(i + 1).toInt, cs(i + 2).toInt, cs(i + 3).toInt,
        cs(i + 4).toInt, cs(i + 5).toInt)
      case _ => s + JsString.fromCharCode(cs(i).toInt, cs(i + 1).toInt, cs(i + 2).toInt, cs(i + 3).toInt,
        cs(i + 4).toInt, cs(i + 5).toInt, cs(i + 6).toInt)
    }
  }

  // Creates a string from ASCII bytes without expanding them to chars, other bytes are not expected and not checked
  def fromAsciiBytes(bs: Array[Byte], from: Int, len: Int): String = {
    val limit = from + len
    var s = ""
    var i = from
    if (len >= 768 && (utf8Decoder ne null)) {
      s = utf8Decoder.decode(java.util.Arrays.copyOfRange(bs, from, limit).toTypedArray) // `toTypedArray` copies whole arrays
      i = limit
    }
    if (len >= 16) {
      while (i + 32 <= limit) {
        s += JsString.fromCharCode(bs(i).toInt, bs(i + 1).toInt, bs(i + 2).toInt, bs(i + 3).toInt, bs(i + 4).toInt, bs(i + 5).toInt,
          bs(i + 6).toInt, bs(i + 7).toInt, bs(i + 8).toInt, bs(i + 9).toInt, bs(i + 10).toInt, bs(i + 11).toInt,
          bs(i + 12).toInt, bs(i + 13).toInt, bs(i + 14).toInt, bs(i + 15).toInt, bs(i + 16).toInt,
          bs(i + 17).toInt, bs(i + 18).toInt, bs(i + 19).toInt, bs(i + 20).toInt, bs(i + 21).toInt,
          bs(i + 22).toInt, bs(i + 23).toInt, bs(i + 24).toInt, bs(i + 25).toInt, bs(i + 26).toInt,
          bs(i + 27).toInt, bs(i + 28).toInt, bs(i + 29).toInt, bs(i + 30).toInt, bs(i + 31).toInt)
        i += 32
      }
      if (i + 16 <= limit) {
        s += JsString.fromCharCode(bs(i).toInt, bs(i + 1).toInt, bs(i + 2).toInt, bs(i + 3).toInt, bs(i + 4).toInt, bs(i + 5).toInt,
          bs(i + 6).toInt, bs(i + 7).toInt, bs(i + 8).toInt, bs(i + 9).toInt, bs(i + 10).toInt, bs(i + 11).toInt,
          bs(i + 12).toInt, bs(i + 13).toInt, bs(i + 14).toInt, bs(i + 15).toInt)
        i += 16
      }
    }
    if (i + 8 <= limit) {
      s += JsString.fromCharCode(bs(i).toInt, bs(i + 1).toInt, bs(i + 2).toInt, bs(i + 3).toInt, bs(i + 4).toInt,
        bs(i + 5).toInt, bs(i + 6).toInt, bs(i + 7).toInt)
      i += 8
    }
    (limit - i: @switch) match {
      case 0 => s
      case 1 => s + JsString.fromCharCode(bs(i).toInt)
      case 2 => s + JsString.fromCharCode(bs(i).toInt, bs(i + 1).toInt)
      case 3 => s + JsString.fromCharCode(bs(i).toInt, bs(i + 1).toInt, bs(i + 2).toInt)
      case 4 => s + JsString.fromCharCode(bs(i).toInt, bs(i + 1).toInt, bs(i + 2).toInt, bs(i + 3).toInt)
      case 5 => s + JsString.fromCharCode(bs(i).toInt, bs(i + 1).toInt, bs(i + 2).toInt, bs(i + 3).toInt,
        bs(i + 4).toInt)
      case 6 => s + JsString.fromCharCode(bs(i).toInt, bs(i + 1).toInt, bs(i + 2).toInt, bs(i + 3).toInt,
        bs(i + 4).toInt, bs(i + 5).toInt)
      case _ => s + JsString.fromCharCode(bs(i).toInt, bs(i + 1).toInt, bs(i + 2).toInt, bs(i + 3).toInt,
        bs(i + 4).toInt, bs(i + 5).toInt, bs(i + 6).toInt)
    }
  }

  // Leading chunks of 8 ASCII bytes are converted directly, and the rest is decoded from UTF-8 inline to a buffer
  // that is converted to a string chunk when it has 8 or more chars. Malformed input (possible only for raw values) is
  // decoded starting from the first malformed sequence by `new String(...)` to get the same replacements as on JVM
  def fromUtf8Bytes(bs: Array[Byte], from: Int, len: Int): String = {
    val limit = from + len
    var s = ""
    var pos = from
    if (len >= 1024 && (utf8Decoder ne null)) {
      try {
        s = utf8Decoder.decode(java.util.Arrays.copyOfRange(bs, from, limit).toTypedArray)
        pos = limit
      } catch {
        case _: js.JavaScriptException => () // malformed input
      }
    }
    while (pos + 32 <= limit && (bs(pos) | bs(pos + 1) | bs(pos + 2) | bs(pos + 3) | bs(pos + 4) | bs(pos + 5) | bs(pos + 6) | bs(pos + 7)) >= 0 &&
      (bs(pos + 8) | bs(pos + 9) | bs(pos + 10) | bs(pos + 11) | bs(pos + 12) | bs(pos + 13) | bs(pos + 14) | bs(pos + 15) |
        bs(pos + 16) | bs(pos + 17) | bs(pos + 18) | bs(pos + 19) | bs(pos + 20) | bs(pos + 21) | bs(pos + 22) | bs(pos + 23) |
        bs(pos + 24) | bs(pos + 25) | bs(pos + 26) | bs(pos + 27) | bs(pos + 28) | bs(pos + 29) | bs(pos + 30) | bs(pos + 31)) >= 0) {
      s += JsString.fromCharCode(bs(pos).toInt, bs(pos + 1).toInt, bs(pos + 2).toInt, bs(pos + 3).toInt, bs(pos + 4).toInt,
        bs(pos + 5).toInt, bs(pos + 6).toInt, bs(pos + 7).toInt, bs(pos + 8).toInt, bs(pos + 9).toInt,
        bs(pos + 10).toInt, bs(pos + 11).toInt, bs(pos + 12).toInt, bs(pos + 13).toInt, bs(pos + 14).toInt,
        bs(pos + 15).toInt, bs(pos + 16).toInt, bs(pos + 17).toInt, bs(pos + 18).toInt, bs(pos + 19).toInt,
        bs(pos + 20).toInt, bs(pos + 21).toInt, bs(pos + 22).toInt, bs(pos + 23).toInt, bs(pos + 24).toInt,
        bs(pos + 25).toInt, bs(pos + 26).toInt, bs(pos + 27).toInt, bs(pos + 28).toInt, bs(pos + 29).toInt,
        bs(pos + 30).toInt, bs(pos + 31).toInt)
      pos += 32
    }
    while (pos + 8 <= limit && (bs(pos) | bs(pos + 1) | bs(pos + 2) | bs(pos + 3) | bs(pos + 4) | bs(pos + 5) |
      bs(pos + 6) | bs(pos + 7)) >= 0) {
      s += JsString.fromCharCode(bs(pos).toInt, bs(pos + 1).toInt, bs(pos + 2).toInt, bs(pos + 3).toInt,
        bs(pos + 4).toInt, bs(pos + 5).toInt, bs(pos + 6).toInt, bs(pos + 7).toInt)
      pos += 8
    }
    if (pos == limit) s
    else {
      val cs = charBuf
      var i = 0
      while (pos < limit && {
        if (i >= 8) {
          s += JsString.fromCharCode(cs(0).toInt, cs(1).toInt, cs(2).toInt, cs(3).toInt, cs(4).toInt, cs(5).toInt,
            cs(6).toInt, cs(7).toInt)
          cs(0) = cs(8) // moves the low surrogate when the buffer has 9 chars
          i -= 8
        }
        val b1 = bs(pos)
        if (b1 >= 0) {
          cs(i) = b1.toChar
          i += 1
          pos += 1
          true
        } else if (b1 < -32) { // 110xxxxx 10xxxxxx
          b1 >= -62 && pos + 1 < limit && {
            val b2 = bs(pos + 1)
            b2 < -64 && {
              // sign bits of both bytes cancel each other, and 0xF80 clears the rest of their marker bits
              cs(i) = ((b1 << 6) ^ b2 ^ 0xF80).toChar
              i += 1
              pos += 2
              true
            }
          }
        } else if (b1 < -16) { // 1110xxxx 10xxxxxx 10xxxxxx
          pos + 2 < limit && {
            val b2 = bs(pos + 1)
            val b3 = bs(pos + 2)
            b2 < -64 && b3 < -64 && {
              val ch = ((b1 & 0xF) << 12) | ((b2 & 0x3F) << 6) | (b3 & 0x3F)
              ch >= 0x800 && (ch < 0xD800 || ch > 0xDFFF) && { // not overlong and not a surrogate
                cs(i) = ch.toChar
                i += 1
                pos += 3
                true
              }
            }
          }
        } else { // 11110xxx 10xxxxxx 10xxxxxx 10xxxxxx
          b1 < -11 && pos + 3 < limit && {
            val b2 = bs(pos + 1)
            val b3 = bs(pos + 2)
            val b4 = bs(pos + 3)
            b2 < -64 && b3 < -64 && b4 < -64 && {
              val cp = ((b1 & 0x7) << 18) | ((b2 & 0x3F) << 12) | ((b3 & 0x3F) << 6) | (b4 & 0x3F)
              cp >= 0x10000 && cp <= 0x10FFFF && { // not overlong and not above the max code point
                cs(i) = (0xD7C0 + (cp >> 10)).toChar // 0xD7C0 == 0xD800 - (0x10000 >> 10)
                cs(i + 1) = (0xDC00 | (cp & 0x3FF)).toChar
                i += 2
                pos += 4
                true
              }
            }
          }
        }
      }) ()
      s = (i: @switch) match {
        case 0 => s
        case 1 => s + JsString.fromCharCode(cs(0).toInt)
        case 2 => s + JsString.fromCharCode(cs(0).toInt, cs(1).toInt)
        case 3 => s + JsString.fromCharCode(cs(0).toInt, cs(1).toInt, cs(2).toInt)
        case 4 => s + JsString.fromCharCode(cs(0).toInt, cs(1).toInt, cs(2).toInt, cs(3).toInt)
        case 5 => s + JsString.fromCharCode(cs(0).toInt, cs(1).toInt, cs(2).toInt, cs(3).toInt, cs(4).toInt)
        case 6 => s + JsString.fromCharCode(cs(0).toInt, cs(1).toInt, cs(2).toInt, cs(3).toInt, cs(4).toInt,
          cs(5).toInt)
        case 7 => s + JsString.fromCharCode(cs(0).toInt, cs(1).toInt, cs(2).toInt, cs(3).toInt, cs(4).toInt,
          cs(5).toInt, cs(6).toInt)
        case 8 => s + JsString.fromCharCode(cs(0).toInt, cs(1).toInt, cs(2).toInt, cs(3).toInt, cs(4).toInt,
          cs(5).toInt, cs(6).toInt, cs(7).toInt)
        case _ => s + JsString.fromCharCode(cs(0).toInt, cs(1).toInt, cs(2).toInt, cs(3).toInt, cs(4).toInt,
          cs(5).toInt, cs(6).toInt, cs(7).toInt, cs(8).toInt)
      }
      if (pos < limit) s += new String(bs, pos, limit - pos, UTF_8)
      s
    }
  }
}
