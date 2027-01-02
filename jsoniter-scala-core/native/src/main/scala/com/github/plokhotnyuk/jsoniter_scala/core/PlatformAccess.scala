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

import scala.scalanative.annotation.alwaysinline
import scala.scalanative.runtime.{Array => SNA, Intrinsics => SNI, LLVMIntrinsics => LLVMI, RawPtr}

// Access to memory, internals of strings, and multiplication of 64-bit numbers
private[core] object PlatformAccess {
  // Layouts of objects and arrays are resolved by Scala Native at linking, because they depend on its version and build
  // settings, like multithreading and compact object headers
  @alwaysinline
  def bytePtr(buf: Array[Byte], pos: Int): RawPtr = SNA.unsafeElemRawPtr(buf, pos, 0)

  // A raw pointer to the char at the given index, with a 64-bit offset in bytes to avoid overflow of `i << 1` for
  // indexes that are greater than 2^30
  @alwaysinline
  def charPtr(p: RawPtr, i: Int): RawPtr = SNI.elemRawPtr(p, SNI.castLongToRawSize(i.toLong << 1))

  // Access to fields of `java.lang._String`, to avoid non-inlined calls of `String.charAt` with bounds checks:
  // `value: AnyRef`, `offset: Int`, `count: Int`, `cachedHashCode: Int`, and `coder: Byte`, where `value` is
  // `Array[Byte]` when `coder` is 0 (all chars are Latin-1 ones) or `Array[Char]` when `coder` is 1 (UTF-16)
  @alwaysinline
  def PtrSize: Int = SNI.castRawSizeToInt(SNI.sizeOf[RawPtr])

  // Objects and arrays have the same header, but values of arrays go after 2 additional `Int` fields: length and stride
  @alwaysinline
  def stringFieldPtr(s: String, offset: Int): RawPtr = SNA.unsafeElemRawPtr(s, offset - 8, 0)

  @alwaysinline
  def stringCoder(s: String): Int = SNI.loadByte(stringFieldPtr(s, PtrSize + 12)).toInt

  // A raw pointer to the first char of a string, that has a size of `1 << coder` bytes
  @alwaysinline
  def stringChars(s: String, coder: Int): RawPtr =
    SNA.unsafeElemRawPtr(SNI.loadObject(stringFieldPtr(s, 0)), SNI.loadInt(stringFieldPtr(s, PtrSize)), coder)

  @alwaysinline
  def charAt(s: String, i: Int): Char = {
    val coder = stringCoder(s)
    val src = stringChars(s, coder)
    if (coder == 0) (SNI.loadByte(SNI.elemRawPtr(src, i)) & 0xFF).toChar
    else SNI.loadChar(charPtr(src, i))
  }

  // The same as the deprecated `String.getBytes(Int, Int, Array[Byte], Int)` without range checks: copies lower bytes
  def getBytes(s: String, from: Int, to: Int, buf: Array[Byte], pos: Int): Unit = {
    val coder = stringCoder(s)
    if (coder == 0) {
      val offset = SNI.loadInt(stringFieldPtr(s, PtrSize))
      System.arraycopy(SNI.loadObject(stringFieldPtr(s, 0)), offset + from, buf, pos, to - from)
    } else {
      val src = stringChars(s, coder)
      val dst = bytePtr(buf, pos - from)
      var i = from
      while (i < to - 15) {
        copyLowBytes16(charPtr(src, i), SNI.elemRawPtr(dst, i))
        i += 16
      }
      if (i < to - 7) {
        copyLowBytes8(charPtr(src, i), SNI.elemRawPtr(dst, i))
        i += 8
      }
      while (i < to) {
        SNI.storeByte(SNI.elemRawPtr(dst, i), SNI.loadChar(charPtr(src, i)).toByte)
        i += 1
      }
    }
  }

  // Raw loads and stores of Scala Native are atomic (`unordered`) when multithreading is enabled, so LLVM cannot
  // vectorize them and SWAR with 64-bit words of 4 chars is used instead. The highest bit of 16-bit lanes is set for
  // control, '"' and '\\' chars by borrowing, and bits of 0xFF80 masks are set for non-ASCII chars and 0x7F, so
  // the result is zero only if all 4 chars don't require escaping or encoding.
  @alwaysinline
  def isPlainChars(x: Long): Boolean =
    ((x + 0x1000100010001L & 0xFF80FF80FF80FF80L) | ((x - 0x20002000200020L | (x ^ 0x22002200220022L) - 0x1000100010001L |
      (x ^ 0x5C005C005C005CL) - 0x1000100010001L) & 0x8000800080008000L)) == 0

  @alwaysinline
  def narrow(x: Long): Long = { // 4 chars with zero higher bytes -> 4 bytes
    val y = (x | x >>> 8) & 0x0000FFFF0000FFFFL
    (y | y >>> 16) & 0xFFFFFFFFL
  }

  // The same check for 8 Latin-1 chars: the 1st term is for control chars and '\\', the 2nd one is for '"', and the last
  // one is for 0x7F and non-ASCII chars. False borrows and carries come only from lanes that are detected already
  @alwaysinline
  def isPlainBytes(x: Long): Boolean =
    (((x - 0x2020202020202020L ^ 0x3C3C3C3C3C3C3C3CL) - 0x101010101010101L | (x ^ 0x5D5D5D5D5D5D5D5DL) + 0x101010101010101L |
      x + 0x101010101010101L) & 0x8080808080808080L) == 0

  // Copies 8 Latin-1 chars, returns `true` if all of them are ASCII chars that don't require escaping
  @alwaysinline
  def copy8(src: RawPtr, dst: RawPtr): Boolean = {
    val x = SNI.loadLong(src)
    SNI.storeLong(dst, x)
    isPlainBytes(x)
  }

  // Copies 16 Latin-1 chars, returns `true` if all of them are ASCII chars that don't require escaping
  @alwaysinline
  def copy16(src: RawPtr, dst: RawPtr): Boolean =
    copy8(src, dst) & copy8(SNI.elemRawPtr(src, 8), SNI.elemRawPtr(dst, 8))

  // Copies lower bytes of 8 chars, returns `true` if all of them are ASCII chars that don't require escaping
  @alwaysinline
  def narrow8(src: RawPtr, dst: RawPtr): Boolean = {
    val x1 = SNI.loadLong(src)
    val x2 = SNI.loadLong(SNI.elemRawPtr(src, 8))
    SNI.storeLong(dst, narrow(x1) | narrow(x2) << 32)
    isPlainChars(x1) & isPlainChars(x2)
  }

  // Copies lower bytes of 16 chars, returns `true` if all of them are ASCII chars that don't require escaping
  @alwaysinline
  def narrow16(src: RawPtr, dst: RawPtr): Boolean = {
    val x1 = SNI.loadLong(src)
    val x2 = SNI.loadLong(SNI.elemRawPtr(src, 8))
    val x3 = SNI.loadLong(SNI.elemRawPtr(src, 16))
    val x4 = SNI.loadLong(SNI.elemRawPtr(src, 24))
    SNI.storeLong(dst, narrow(x1) | narrow(x2) << 32)
    SNI.storeLong(SNI.elemRawPtr(dst, 8), narrow(x3) | narrow(x4) << 32)
    isPlainChars(x1) & isPlainChars(x2) & isPlainChars(x3) & isPlainChars(x4)
  }

  // Copies lower bytes of 8 chars
  @alwaysinline
  def copyLowBytes8(src: RawPtr, dst: RawPtr): Unit = {
    val m = 0xFF00FF00FF00FFL
    SNI.storeLong(dst, narrow(SNI.loadLong(src) & m) | narrow(SNI.loadLong(SNI.elemRawPtr(src, 8)) & m) << 32)
  }

  // Copies lower bytes of 16 chars
  @alwaysinline
  def copyLowBytes16(src: RawPtr, dst: RawPtr): Unit = {
    copyLowBytes8(src, dst)
    copyLowBytes8(SNI.elemRawPtr(src, 16), SNI.elemRawPtr(dst, 8))
  }

  @alwaysinline
  def getLong(buf: Array[Byte], pos: Int): Long = SNI.loadLong(bytePtr(buf, pos))

  @alwaysinline
  def setLong(buf: Array[Byte], pos: Int, value: Long): Unit = SNI.storeLong(bytePtr(buf, pos), value)

  @alwaysinline
  def getInt(buf: Array[Byte], pos: Int): Int = SNI.loadInt(bytePtr(buf, pos))

  @alwaysinline
  def setInt(buf: Array[Byte], pos: Int, value: Int): Unit = SNI.storeInt(bytePtr(buf, pos), value)

  @alwaysinline
  def setShort(buf: Array[Byte], pos: Int, value: Short): Unit = SNI.storeShort(bytePtr(buf, pos), value)

  @alwaysinline
  def getIntReversed(buf: Array[Byte], pos: Int): Int = LLVMI.`llvm.bswap.i32`(getInt(buf, pos))

  @alwaysinline
  def unsignedMultiplyHigh(x: Long, y: Long): Long = SNI.unsignedMultiplyHigh(x, y)

  @alwaysinline
  def charsPtr(charBuf: Array[Char], i: Int): RawPtr = SNA.unsafeElemRawPtr(charBuf, i, 1)

  // Raw loads and stores of Scala Native are atomic (`unordered`) when multithreading is enabled, so LLVM cannot
  // vectorize them and SWAR with 64-bit words is used instead. Each word of 8 bytes is copied to chars unconditionally
  // and the mask of `specialBytes` is returned
  @alwaysinline
  def widen8(src: RawPtr, dst: RawPtr): Long = {
    val bs = SNI.loadLong(src)
    storeWiden8(bs, dst)
    specialBytes(bs)
  }

  @alwaysinline
  def storeWiden8(bs: Long, dst: RawPtr): Unit = {
    SNI.storeLong(dst, widen(bs & 0xFFFFFFFFL))
    SNI.storeLong(SNI.elemRawPtr(dst, 8), widen(bs >>> 32))
  }

  // Returns the mask with the highest bit set in lanes of bytes that are '"', '\\', control or non-ASCII ones, the
  // lowest set bit points to the first of them
  @alwaysinline
  def specialBytes(bs: Long): Long =
    ((bs - 0x2020202020202020L ^ 0x3C3C3C3C3C3C3C3CL) - 0x101010101010101L |
      (bs ^ 0x5D5D5D5D5D5D5D5DL) + 0x101010101010101L) & 0x8080808080808080L

  @alwaysinline
  def widen(x: Long): Long = { // 4 bytes -> 4 chars
    val y = (x | x << 16) & 0x0000FFFF0000FFFFL
    (y | y << 8) & 0x00FF00FF00FF00FFL
  }

  @alwaysinline
  def setLongReversed(buf: Array[Byte], pos: Int, value: Long): Unit =
    SNI.storeLong(bytePtr(buf, pos), LLVMI.`llvm.bswap.i64`(value))

  @alwaysinline
  def setIntReversed(buf: Array[Byte], pos: Int, value: Int): Unit =
    SNI.storeInt(bytePtr(buf, pos), LLVMI.`llvm.bswap.i32`(value))
}
