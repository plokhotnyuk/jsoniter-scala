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
import scala.scalanative.runtime.{Array => SNA, ByteArray, Intrinsics, RawPtr}

// Access to memory, internals of strings, and multiplication of 64-bit numbers
private[decimal64] object PlatformAccess {
  @alwaysinline
  def getInt(buf: Array[Byte], pos: Int): Int =
    Intrinsics.loadInt(buf.asInstanceOf[ByteArray].atRawUnsafe(pos))

  @alwaysinline
  def getLong(buf: Array[Byte], pos: Int): Long =
    Intrinsics.loadLong(buf.asInstanceOf[ByteArray].atRawUnsafe(pos))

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

  // Returns internal bytes of the string when they are 1 byte per char, or `null` if the string has other chars or is a part of
  // another one. Returned bytes are shared with the string: never modify them, store to fields, or pass to user code.
  //
  // `java.lang._String` has the `value: AnyRef`, `offset: Int`, `count: Int`, `cachedHashCode: Int`, and `coder: Byte` fields after
  // the header, that is the same for objects and arrays, but values of arrays go after 2 additional `Int` fields: length and stride
  @alwaysinline
  def latin1Bytes(s: String): Array[Byte] = {
    val len = s.length // throws `NullPointerException` before the access without checks
    Intrinsics.loadObject(SNA.unsafeElemRawPtr(s, -8, 0)) match {
      case bs: Array[Byte] if bs.length == len => bs
      case _ => null
    }
  }

  // Creates a string that owns the given array, so it should not be modified after that. Other fields of the string are zeros,
  // where 0 of `coder` is for strings with 1 byte per char
  @alwaysinline
  def newLatin1String(bs: Array[Byte]): String = {
    val s = new String
    Intrinsics.storeObject(SNA.unsafeElemRawPtr(s, -8, 0), bs)
    Intrinsics.storeInt(SNA.unsafeElemRawPtr(s, Intrinsics.castRawSizeToInt(Intrinsics.sizeOf[RawPtr]) - 4, 0), bs.length)
    s
  }
}
