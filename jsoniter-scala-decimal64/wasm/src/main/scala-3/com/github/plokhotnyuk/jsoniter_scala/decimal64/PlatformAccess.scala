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

package com.github.plokhotnyuk.jsoniter_scala.decimal64

import scala.annotation.switch
import scala.scalajs.js
import scala.scalajs.js.annotation.JSGlobal

@js.native
@JSGlobal("String")
private[decimal64] object JsString extends js.Object {
  def fromCharCode(codes: Int*): String = js.native
}

// Replacements of JVM intrinsics for 128-bit products, strings with 1 byte per character, and access to arrays by words
private[decimal64] object PlatformAccess {
  @inline
  def getInt(buf: Array[Byte], pos: Int): Int =
    buf(pos) & 0xFF | (buf(pos + 1) & 0xFF) << 8 | (buf(pos + 2) & 0xFF) << 16 | buf(pos + 3) << 24

  @inline
  def setInt(buf: Array[Byte], pos: Int, x: Int): Unit = {
    buf(pos) = x.toByte
    buf(pos + 1) = (x >> 8).toByte
    buf(pos + 2) = (x >> 16).toByte
    buf(pos + 3) = (x >> 24).toByte
  }

  @inline
  def setLong(buf: Array[Byte], pos: Int, x: Long): Unit = {
    setInt(buf, pos, x.toInt)
    setInt(buf, pos + 4, (x >>> 32).toInt)
  }

  // Requires non-negative arguments, so the sum of 2 products that are less than 2^63 - 2^32 and the carry doesn't overflow
  @inline
  def multiplyHigh(x: Long, y: Long): Long = {
    val m = 0xFFFFFFFFL
    val xl = x & m
    val xh = x >>> 32
    val yl = y & m
    val yh = y >>> 32
    ((xl * yl >>> 32) + xh * yl + xl * yh >>> 32) + xh * yh
  }

  // The same as `Math.multiplyHigh(x, 1233L)`, supports negative arguments too
  @inline
  def multiplyHighBy1233(x: Long): Long = ((x & 0xFFFFFFFFL) * 1233L >>> 32) + (x >> 32) * 1233L >> 32

  // 64-bit unsigned multiplication was adopted from the great Hacker's Delight function
  // (Henry S. Warren, Hacker's Delight, Addison-Wesley, 2nd edition, Fig. 8.2)
  // https://doc.lagout.org/security/Hackers%20Delight.pdf
  @inline
  def unsignedMultiplyHigh(x: Long, y: Long): Long = {
    val m = 0xFFFFFFFFL
    val xl = x & m
    val xh = x >>> 32
    val yl = y & m
    val yh = y >>> 32
    val t = xh * yl + (xl * yl >>> 32)
    (xl * yh + (t & m) >>> 32) + (t >>> 32) + xh * yh
  }

  // Creates a string from ASCII characters of the array, that should have 24 bytes more after them at least
  def newString(buf: Array[Byte], from: Int, len: Int): String = {
    var s = newString(Math.min(len, 24), buf, from)
    var i = 24
    while (i < len) {
      s += newString(Math.min(len - i, 24), buf, from + i)
      i += 24
    }
    s
  }

  private def newString(len: Int, buf: Array[Byte], from: Int): String =
    newString(len, getInt(buf, from), getInt(buf, from + 4), getInt(buf, from + 8), getInt(buf, from + 12), getInt(buf, from + 16),
      getInt(buf, from + 20))

  // Requires from 1 to 24 ASCII characters in lowest bytes of words
  @inline
  def newString(len: Int, w1: Long, w2: Long, w3: Long): String =
    newString(len, w1.toInt, (w1 >>> 32).toInt, w2.toInt, (w2 >>> 32).toInt, w3.toInt, (w3 >>> 32).toInt)

  // A single call of JS is faster than concatenation of chunks or a call for each character
  @noinline
  private def newString(len: Int, a: Int, b: Int, c: Int, d: Int, e: Int, f: Int): String =
    (len: @switch) match {
      case 1 => JsString.fromCharCode(a & 0xFF)
      case 2 => JsString.fromCharCode(a & 0xFF, a >> 8 & 0xFF)
      case 3 => JsString.fromCharCode(a & 0xFF, a >> 8 & 0xFF, a >> 16 & 0xFF)
      case 4 => JsString.fromCharCode(a & 0xFF, a >> 8 & 0xFF, a >> 16 & 0xFF, a >> 24)
      case 5 => JsString.fromCharCode(a & 0xFF, a >> 8 & 0xFF, a >> 16 & 0xFF, a >> 24, b & 0xFF)
      case 6 => JsString.fromCharCode(a & 0xFF, a >> 8 & 0xFF, a >> 16 & 0xFF, a >> 24, b & 0xFF, b >> 8 & 0xFF)
      case 7 => JsString.fromCharCode(a & 0xFF, a >> 8 & 0xFF, a >> 16 & 0xFF, a >> 24, b & 0xFF, b >> 8 & 0xFF, b >> 16 & 0xFF)
      case 8 => JsString.fromCharCode(a & 0xFF, a >> 8 & 0xFF, a >> 16 & 0xFF, a >> 24, b & 0xFF, b >> 8 & 0xFF, b >> 16 & 0xFF,
        b >> 24)
      case 9 => JsString.fromCharCode(a & 0xFF, a >> 8 & 0xFF, a >> 16 & 0xFF, a >> 24, b & 0xFF, b >> 8 & 0xFF, b >> 16 & 0xFF,
        b >> 24, c & 0xFF)
      case 10 => JsString.fromCharCode(a & 0xFF, a >> 8 & 0xFF, a >> 16 & 0xFF, a >> 24, b & 0xFF, b >> 8 & 0xFF, b >> 16 & 0xFF,
        b >> 24, c & 0xFF, c >> 8 & 0xFF)
      case 11 => JsString.fromCharCode(a & 0xFF, a >> 8 & 0xFF, a >> 16 & 0xFF, a >> 24, b & 0xFF, b >> 8 & 0xFF, b >> 16 & 0xFF,
        b >> 24, c & 0xFF, c >> 8 & 0xFF, c >> 16 & 0xFF)
      case 12 => JsString.fromCharCode(a & 0xFF, a >> 8 & 0xFF, a >> 16 & 0xFF, a >> 24, b & 0xFF, b >> 8 & 0xFF, b >> 16 & 0xFF,
        b >> 24, c & 0xFF, c >> 8 & 0xFF, c >> 16 & 0xFF, c >> 24)
      case 13 => JsString.fromCharCode(a & 0xFF, a >> 8 & 0xFF, a >> 16 & 0xFF, a >> 24, b & 0xFF, b >> 8 & 0xFF, b >> 16 & 0xFF,
        b >> 24, c & 0xFF, c >> 8 & 0xFF, c >> 16 & 0xFF, c >> 24, d & 0xFF)
      case 14 => JsString.fromCharCode(a & 0xFF, a >> 8 & 0xFF, a >> 16 & 0xFF, a >> 24, b & 0xFF, b >> 8 & 0xFF, b >> 16 & 0xFF,
        b >> 24, c & 0xFF, c >> 8 & 0xFF, c >> 16 & 0xFF, c >> 24, d & 0xFF, d >> 8 & 0xFF)
      case 15 => JsString.fromCharCode(a & 0xFF, a >> 8 & 0xFF, a >> 16 & 0xFF, a >> 24, b & 0xFF, b >> 8 & 0xFF, b >> 16 & 0xFF,
        b >> 24, c & 0xFF, c >> 8 & 0xFF, c >> 16 & 0xFF, c >> 24, d & 0xFF, d >> 8 & 0xFF, d >> 16 & 0xFF)
      case 16 => JsString.fromCharCode(a & 0xFF, a >> 8 & 0xFF, a >> 16 & 0xFF, a >> 24, b & 0xFF, b >> 8 & 0xFF, b >> 16 & 0xFF,
        b >> 24, c & 0xFF, c >> 8 & 0xFF, c >> 16 & 0xFF, c >> 24, d & 0xFF, d >> 8 & 0xFF, d >> 16 & 0xFF, d >> 24)
      case 17 => JsString.fromCharCode(a & 0xFF, a >> 8 & 0xFF, a >> 16 & 0xFF, a >> 24, b & 0xFF, b >> 8 & 0xFF, b >> 16 & 0xFF,
        b >> 24, c & 0xFF, c >> 8 & 0xFF, c >> 16 & 0xFF, c >> 24, d & 0xFF, d >> 8 & 0xFF, d >> 16 & 0xFF, d >> 24, e & 0xFF)
      case 18 => JsString.fromCharCode(a & 0xFF, a >> 8 & 0xFF, a >> 16 & 0xFF, a >> 24, b & 0xFF, b >> 8 & 0xFF, b >> 16 & 0xFF,
        b >> 24, c & 0xFF, c >> 8 & 0xFF, c >> 16 & 0xFF, c >> 24, d & 0xFF, d >> 8 & 0xFF, d >> 16 & 0xFF, d >> 24, e & 0xFF,
        e >> 8 & 0xFF)
      case 19 => JsString.fromCharCode(a & 0xFF, a >> 8 & 0xFF, a >> 16 & 0xFF, a >> 24, b & 0xFF, b >> 8 & 0xFF, b >> 16 & 0xFF,
        b >> 24, c & 0xFF, c >> 8 & 0xFF, c >> 16 & 0xFF, c >> 24, d & 0xFF, d >> 8 & 0xFF, d >> 16 & 0xFF, d >> 24, e & 0xFF,
        e >> 8 & 0xFF, e >> 16 & 0xFF)
      case 20 => JsString.fromCharCode(a & 0xFF, a >> 8 & 0xFF, a >> 16 & 0xFF, a >> 24, b & 0xFF, b >> 8 & 0xFF, b >> 16 & 0xFF,
        b >> 24, c & 0xFF, c >> 8 & 0xFF, c >> 16 & 0xFF, c >> 24, d & 0xFF, d >> 8 & 0xFF, d >> 16 & 0xFF, d >> 24, e & 0xFF,
        e >> 8 & 0xFF, e >> 16 & 0xFF, e >> 24)
      case 21 => JsString.fromCharCode(a & 0xFF, a >> 8 & 0xFF, a >> 16 & 0xFF, a >> 24, b & 0xFF, b >> 8 & 0xFF, b >> 16 & 0xFF,
        b >> 24, c & 0xFF, c >> 8 & 0xFF, c >> 16 & 0xFF, c >> 24, d & 0xFF, d >> 8 & 0xFF, d >> 16 & 0xFF, d >> 24, e & 0xFF,
        e >> 8 & 0xFF, e >> 16 & 0xFF, e >> 24, f & 0xFF)
      case 22 => JsString.fromCharCode(a & 0xFF, a >> 8 & 0xFF, a >> 16 & 0xFF, a >> 24, b & 0xFF, b >> 8 & 0xFF, b >> 16 & 0xFF,
        b >> 24, c & 0xFF, c >> 8 & 0xFF, c >> 16 & 0xFF, c >> 24, d & 0xFF, d >> 8 & 0xFF, d >> 16 & 0xFF, d >> 24, e & 0xFF,
        e >> 8 & 0xFF, e >> 16 & 0xFF, e >> 24, f & 0xFF, f >> 8 & 0xFF)
      case 23 => JsString.fromCharCode(a & 0xFF, a >> 8 & 0xFF, a >> 16 & 0xFF, a >> 24, b & 0xFF, b >> 8 & 0xFF, b >> 16 & 0xFF,
        b >> 24, c & 0xFF, c >> 8 & 0xFF, c >> 16 & 0xFF, c >> 24, d & 0xFF, d >> 8 & 0xFF, d >> 16 & 0xFF, d >> 24, e & 0xFF,
        e >> 8 & 0xFF, e >> 16 & 0xFF, e >> 24, f & 0xFF, f >> 8 & 0xFF, f >> 16 & 0xFF)
      case _ => JsString.fromCharCode(a & 0xFF, a >> 8 & 0xFF, a >> 16 & 0xFF, a >> 24, b & 0xFF, b >> 8 & 0xFF, b >> 16 & 0xFF,
        b >> 24, c & 0xFF, c >> 8 & 0xFF, c >> 16 & 0xFF, c >> 24, d & 0xFF, d >> 8 & 0xFF, d >> 16 & 0xFF, d >> 24, e & 0xFF,
        e >> 8 & 0xFF, e >> 16 & 0xFF, e >> 24, f & 0xFF, f >> 8 & 0xFF, f >> 16 & 0xFF, f >> 24)
    }
}
