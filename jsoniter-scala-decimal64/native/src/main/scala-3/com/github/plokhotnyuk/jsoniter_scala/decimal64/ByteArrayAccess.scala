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

import scala.scalanative.annotation.alwaysinline
import scala.scalanative.runtime.{ByteArray, Intrinsics}

private[decimal64] object ByteArrayAccess {
  @alwaysinline
  def getInt(buf: Array[Byte], pos: Int): Int =
    Intrinsics.loadInt(buf.asInstanceOf[ByteArray].atRawUnsafe(pos))

  @alwaysinline
  def setInt(buf: Array[Byte], pos: Int, value: Int): Unit =
    Intrinsics.storeInt(buf.asInstanceOf[ByteArray].atRawUnsafe(pos), value)

  @alwaysinline
  def setLong(buf: Array[Byte], pos: Int, value: Long): Unit =
    Intrinsics.storeLong(buf.asInstanceOf[ByteArray].atRawUnsafe(pos), value)

  @alwaysinline
  def unsignedMultiplyHigh1(x: Long, y: Long): Long = Intrinsics.unsignedMultiplyHigh(x, y)

  @alwaysinline
  def unsignedMultiplyHigh2(x: Long, y: Long): Long = Intrinsics.unsignedMultiplyHigh(x, y)
}
