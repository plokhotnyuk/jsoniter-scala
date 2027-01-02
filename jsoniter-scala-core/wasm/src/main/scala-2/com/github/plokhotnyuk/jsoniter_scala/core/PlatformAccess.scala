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
import scala.scalajs.LinkingInfo

// `linkTimeIf` removes calls of `JsStrings` before linking of Wasm modules without JS, where JS interop is not allowed
private[core] object PlatformAccess {
  @inline
  def fromChars(cs: Array[Char], from: Int, len: Int): String =
    LinkingInfo.linkTimeIf(LinkingInfo.moduleKind == LinkingInfo.ModuleKind.WasmModule) {
      new String(cs, from, len)
    } {
      JsStrings.fromChars(cs, from, len)
    }

  @inline
  def hasSlowCharAt: Boolean =
    LinkingInfo.linkTimeIf(LinkingInfo.moduleKind == LinkingInfo.ModuleKind.WasmModule) {
      false
    } {
      JsStrings.hasSlowCharAt
    }

  @inline
  def encodeToWords(s: String): Int =
    LinkingInfo.linkTimeIf(LinkingInfo.moduleKind == LinkingInfo.ModuleKind.WasmModule) {
      0
    } {
      JsStrings.encodeToWords(s)
    }

  @inline
  def encodedWord(i: Int): Long =
    LinkingInfo.linkTimeIf(LinkingInfo.moduleKind == LinkingInfo.ModuleKind.WasmModule) {
      0L
    } {
      JsStrings.encodedWord(i)
    }

  @inline
  def fromUtf8Bytes(bs: Array[Byte], from: Int, len: Int): String =
    LinkingInfo.linkTimeIf(LinkingInfo.moduleKind == LinkingInfo.ModuleKind.WasmModule) {
      new String(bs, from, len, UTF_8)
    } {
      JsStrings.fromUtf8Bytes(bs, from, len)
    }

  // Arrays of Wasm GC have no access by words, so they are stored by bytes
  @inline
  def setLong(buf: Array[Byte], pos: Int, x: Long): Unit = {
    val lo = x.toInt
    val hi = (x >>> 32).toInt
    buf(pos) = lo.toByte
    buf(pos + 1) = (lo >> 8).toByte
    buf(pos + 2) = (lo >> 16).toByte
    buf(pos + 3) = (lo >> 24).toByte
    buf(pos + 4) = hi.toByte
    buf(pos + 5) = (hi >> 8).toByte
    buf(pos + 6) = (hi >> 16).toByte
    buf(pos + 7) = (hi >> 24).toByte
  }

  // Replacement characters can stand for unpaired surrogate chars after encoding of strings by JS
  @noinline
  def hasReplacementChar(buf: Array[Byte], from: Int, to: Int): Boolean = {
    var pos = from
    while (pos + 2 < to) {
      if (buf(pos) == -17 && buf(pos + 1) == -65 && buf(pos + 2) == -67) return true // 0xEF, 0xBF, 0xBD
      pos += 1
    }
    false
  }

  // 64-bit unsigned multiplication was adopted from the great Hacker's Delight function
  // (Henry S. Warren, Hacker's Delight, Addison-Wesley, 2nd edition, Fig. 8.2)
  // https://doc.lagout.org/security/Hackers%20Delight.pdf
  @inline
  def unsignedMultiplyHigh(x: Long, y: Long): Long = {
    val xl = x & 0xFFFFFFFFL
    val xh = x >>> 32
    val yl = y & 0xFFFFFFFFL
    val yh = y >>> 32
    val t = xh * yl + (xl * yl >>> 32)
    xh * yh + (t >>> 32) + (xl * yh + (t & 0xFFFFFFFFL) >>> 32)
  }
}
