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

// ASCII bytes of names of fields and values, that are used repeatedly, for engines where access to chars of strings is slow.
// The size is limited, a new string replaces the previous one with the same hash code
private[core] object AsciiCache {
  private[this] val strings = new Array[String](2048)
  private[this] val bytes = new Array[Array[Byte]](2048)

  // Returns `null` on the first usage of the string, to not create arrays for strings that aren't repeated, and for
  // strings with non-ASCII chars. Requires lengths from 1 to 128
  def get(s: String, len: Int): Array[Byte] = {
    val i = ((s.charAt(len - 1) * 31 + s.charAt(len >> 1)) * 31 + len & 1023) << 1
    val s1 = strings(i)
    if ((s1 ne null) && s1 == s) getOrEncode(s, len, i)
    else {
      val s2 = strings(i + 1)
      if ((s2 ne null) && s2 == s) getOrEncode(s, len, i + 1)
      else {
        strings(i + 1) = s1
        bytes(i + 1) = bytes(i)
        strings(i) = s
        bytes(i) = null
        null
      }
    }
  }

  @inline
  private[this] def getOrEncode(s: String, len: Int, i: Int): Array[Byte] = {
    val bs = bytes(i)
    if (bs ne null) bs
    else encode(s, len, i)
  }

  @noinline
  private[this] def encode(s: String, len: Int, i: Int): Array[Byte] = {
    val bs = new Array[Byte](len)
    var j = 0
    while (j < len) {
      val ch = s.charAt(j)
      if (ch >= 0x80) return null
      bs(j) = ch.toByte
      j += 1
    }
    bytes(i) = bs
    bs
  }
}
