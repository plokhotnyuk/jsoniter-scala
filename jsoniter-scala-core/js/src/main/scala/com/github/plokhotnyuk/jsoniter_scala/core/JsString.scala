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
import scala.scalajs.js
import scala.scalajs.js.annotation.JSGlobal

@js.native
@JSGlobal("String")
private[core] object JsString extends js.Object {
  def fromCharCode(codes: Int*): String = js.native
}

// In Scala.js `new String(...)` appends chars one by one, so here each `String.fromCharCode` call creates a chunk of
// up to 8 chars
private[core] object JsStrings {
  def fromChars(cs: Array[Char], from: Int, len: Int): String = {
    val limit = from + len
    var s = ""
    var i = from
    while (i + 8 <= limit) {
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

  // Runs of ASCII bytes are converted by chunks, and runs of non-ASCII bytes are decoded as UTF-8 (splitting by ASCII
  // bytes is safe because they are never parts of multi-byte sequences)
  def fromUtf8Bytes(bs: Array[Byte], from: Int, len: Int): String = {
    val limit = from + len
    var s = ""
    var i = from
    while (i < limit) {
      var j = i
      while (j < limit && bs(j) >= 0) j += 1
      if (j > i) {
        s += fromAsciiBytes(bs, i, j)
        i = j
      }
      while (j < limit && bs(j) < 0) j += 1
      if (j > i) {
        s += new String(bs, i, j - i, UTF_8)
        i = j
      }
    }
    s
  }

  private[this] def fromAsciiBytes(bs: Array[Byte], from: Int, limit: Int): String = {
    var s = ""
    var i = from
    while (i + 8 <= limit) {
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
}
