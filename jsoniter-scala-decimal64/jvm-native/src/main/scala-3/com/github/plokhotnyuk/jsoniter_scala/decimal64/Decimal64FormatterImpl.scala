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

import com.github.plokhotnyuk.jsoniter_scala.decimal64.Decimal64Formatter._

private[decimal64] object Decimal64FormatterImpl {
  def toUpperCase(s: String): String = FormatSymbols.toUpperCase(s)

  def formatFixed(x: Decimal64, precision: Int, specifier: String): String = {
    val bits = Decimal64.toUnderlying(x)
    val infinity = 0x7800000000000000L
    val symbols = FormatSymbols.get
    if ((bits & infinity) == infinity || !symbols.isSupported) formatByStandardFormatter(x, specifier)
    else {
      var m = Decimal64.finiteSignificand(bits)
      var scale = Decimal64.finiteScale(bits)
      val digits = scale - precision
      if (digits > 0) {
        m = dropHalfUp(m, digits)
        scale = precision
      }
      var from = 24
      val buf = buffer(Math.max(-scale, 0) + precision + 64)
      val to = write(m, scale, precision, symbols.decimal, from, buf)
      if (bits < 0L) { // the sign is kept for numbers that are rounded to zero
        from -= 1
        buf(from) = '-'
      }
      new String(buf, 0, from, to - from) // the fastest way for ASCII characters
    }
  }

  def formatScientific(x: Decimal64, flags: Int, width: Int, precision: Int, specifier: String): String = {
    val bits = Decimal64.toUnderlying(x)
    val infinity = 0x7800000000000000L
    val symbols = FormatSymbols.get
    if ((bits & infinity) == infinity || !symbols.isSupported) formatByStandardFormatter(x, specifier)
    else {
      val m = Decimal64.finiteSignificand(bits)
      formatScientific(bits < 0L, m, Decimal64.digitCount(m), Decimal64.finiteScale(bits), flags, width, precision, symbols)
    }
  }

  // Requires the number of digits of the significand
  private def formatScientific(isNeg: Boolean, significand: Long, digits: Int, scale: Int, flags: Int, width: Int, precision: Int,
                               symbols: FormatSymbols): String = {
    var m = significand
    var exp = 0
    if (m != 0L) { // scale up to 16 digits, then round half up by adding, not printed digits are ignored
      exp = ~scale + digits
      m *= Decimal64.powerOf10(16 - digits)
      if (precision < 15) {
        m += Decimal64.powerOf10(15 - precision) >>> 1
        if (m >= 10000000000000000L) { // is rounded up to the next power of 10
          m = 1000000000000000L
          exp += 1
        }
      }
    }
    val from = width + 24
    val buf = buffer(from + width + precision + 48)
    val q = Math.multiplyHigh(m, 6189700196426901375L) >>> 25 // divide a positive long by 100000000
    val hi = Decimal64.to8Digits(q)
    ByteArrayAccess.setLong(buf, from + 1, hi)
    if (precision > 7) ByteArrayAccess.setLong(buf, from + 9, Decimal64.to8Digits(m - q * 100000000L))
    buf(from) = hi.toByte
    buf(from + 1) = symbols.decimal
    var to = from + precision + 2
    if (precision > 15) writeZeros(from + 17, precision - 15, buf)
    else if (precision == 0 && (flags & Alternate) == 0) to -= 1
    layout(isNeg, flags, width, from, writeExponent(exp, flags, to, buf), symbols, buf)
  }

  def format(x: Decimal64, conversion: Char, flags: Int, width: Int, precision: Int, specifier: String): String = {
    val bits = Decimal64.toUnderlying(x)
    val infinity = 0x7800000000000000L
    val symbols = FormatSymbols.get
    if ((bits & infinity) == infinity || !symbols.isSupported) formatByStandardFormatter(x, specifier)
    else {
      var m = Decimal64.finiteSignificand(bits)
      var scale = Decimal64.finiteScale(bits)
      var p = precision
      var rounded = m
      var dropped = 0 // the number of digits that are dropped from the rounded significand
      if (conversion == 'g') { // the precision is a number of significant digits, the notation is selected after rounding
        if (m == 0L) scale = 0 // can be `0L` bits
        val last = Math.max(p, 1) - 1
        val count = Decimal64.digitCount(m)
        var exp = ~scale + count // of the first digit after rounding to `last` digits after it
        dropped = count - 1 - last
        if (dropped > 0) {
          rounded = dropHalfUp(m, dropped)
          if (rounded == Decimal64.powerOf10(last + 1)) exp += 1
        }
        if (exp < -4 || exp > last) return formatScientific(bits < 0L, m, count, scale, flags, width, last, symbols)
        p = last - exp
      }
      val digits = scale - p
      if (digits > 0) {
        if (digits != dropped) rounded = dropHalfUp(m, digits) // otherwise, is already rounded
        m = rounded
        scale = p
      }
      val isGrouped = (flags & Grouped) != 0
      var from = width + 24
      if (isGrouped) from += 128 // up to 385 digits before the decimal point
      val buf = buffer(Math.max(-scale, 0) + p + from + width + 48)
      var to = write(m, scale, p, symbols.decimal, from, buf)
      if (isGrouped) from = group(from, to - (if (p > 0) p + 1 else 0), symbols.grouping, buf)
      if (p == 0 && (flags & Alternate) != 0) {
        buf(to) = symbols.decimal
        to += 1
      }
      layout(bits < 0L, flags, width, from, to, symbols, buf)
    }
  }

  // Adds the sign and padding
  private def layout(isNeg: Boolean, flags: Int, width: Int, start: Int, end: Int, symbols: FormatSymbols, buf: Array[Byte]): String = {
    val spaces = 0x2020202020202020L
    var from = start
    var to = end
    var sign = 0
    if (isNeg) {
      sign = '-'
      if ((flags & Parenthesized) != 0) {
        sign = '('
        buf(to) = ')'
        to += 1
      }
    } else if ((flags & Plus) != 0) sign = '+'
    else if ((flags & LeadingSpace) != 0) sign = ' '
    if ((flags & ZeroPadded) != 0) {
      var minFrom = to - width
      if (sign != 0) minFrom += 1
      while (from > minFrom) { // can write up to 7 extra bytes that are overwritten later or skipped
        from -= 8
        ByteArrayAccess.setLong(buf, from, 0x3030303030303030L)
      }
      from = Math.min(start, minFrom)
    }
    if (sign != 0) {
      from -= 1
      buf(from) = sign.toByte
    }
    if ((flags & LeftJustified) != 0) {
      val last = to
      val maxTo = from + width
      while (to < maxTo) {
        ByteArrayAccess.setLong(buf, to, spaces)
        to += 8
      }
      to = Math.max(last, maxTo)
    } else {
      val minFrom = to - width
      if (from > minFrom) {
        while (from > minFrom) {
          from -= 8
          ByteArrayAccess.setLong(buf, from, spaces)
        }
        from = minFrom
      }
    }
    var s = new String(buf, 0, from, to - from)
    if ((flags & Grouped) != 0 && symbols.grouping > 0xFF) s = s.replace('\u0001', symbols.grouping)
    s
  }

  // Shifts digits before the decimal point to the left, inserting separators between groups of 3 digits. Returns the new start
  private def group(from: Int, dotPos: Int, separator: Char, buf: Array[Byte]): Int = {
    val separators = (~from + dotPos) / 3
    var sep = separator.toInt
    if (separator > 0xFF) sep = 1 // is replaced in the resulting string
    sep <<= 24
    var n = separators
    var pos = dotPos - n * 3 - 3 // the first group can include up to 2 bytes before the start position
    while (n > 0) {
      ByteArrayAccess.setInt(buf, pos - n, ByteArrayAccess.getInt(buf, pos) & 0xFFFFFF | sep)
      pos += 3
      n -= 1
    }
    from - separators
  }

  // Can write up to 4 extra bytes after the returned end position
  private def writeExponent(exp: Int, flags: Int, from: Int, buf: Array[Byte]): Int = {
    val signMask = exp >> 31
    val absExp = (exp ^ signMask) - signMask
    var w = 0x2B65L - (signMask << 9) // "e+" or "e-"
    if ((flags & UpperCase) != 0) w -= 0x20L
    var to = from + 4
    if (absExp < 100) w |= Decimal64.twoDigits(absExp).toLong << 16
    else {
      val q = absExp * 41 >>> 12 // divide a small positive int by 100
      w |= Decimal64.twoDigits(absExp - q * 100).toLong << 24 | q + '0' << 16
      to += 1
    }
    ByteArrayAccess.setLong(buf, from, w)
    to
  }

  // Writes m * 10^-scale with the provided precision that isn't less than the scale. Up to 15 bytes before the start position and
  // up to 16 bytes after the returned end position are used as temporary space
  private def write(m: Long, scale: Int, precision: Int, decimal: Byte, start: Int, buf: Array[Byte]): Int = {
    // No branches for short significands, because they are hard to predict
    val q = Math.multiplyHigh(m, 6189700196426901375L) >>> 25 // divide a positive long by 100000000
    val hi = Decimal64.to8Digits(q)
    val lo = Decimal64.to8Digits(m - q * 100000000L)
    val leadingZeros = 16 - Decimal64.digitCount(m)
    var to = 0
    if (scale > 0 && scale < 16) {
      val dot = 16 - scale
      val from = start - Math.min(leadingZeros, dot - 1)
      val s = dot << 3 // only the lowest 6 bits are used for shifts
      val mask = -1L << s
      val d = (decimal & 0xFFL) << s
      if (dot < 8) {
        ByteArrayAccess.setLong(buf, from, (hi & mask) << 8 | hi & ~mask | d)
        buf(from + 8) = (hi >>> 56).toByte
        ByteArrayAccess.setLong(buf, from + 9, lo)
      } else {
        ByteArrayAccess.setLong(buf, from, hi)
        ByteArrayAccess.setLong(buf, from + 8, (lo & mask) << 8 | lo & ~mask | d)
        buf(from + 16) = (lo >>> 56).toByte
      }
      to = from + 17
      if (precision > scale) to = writeZeros(to, precision - scale, buf)
    } else if (scale <= 0) {
      val from = start - leadingZeros
      ByteArrayAccess.setLong(buf, from, hi)
      ByteArrayAccess.setLong(buf, from + 8, lo)
      to = from + 16
      if (scale < 0) to = writeZeros(to, -scale, buf)
      if (precision > 0) {
        buf(to) = decimal
        to = writeZeros(to + 1, precision, buf)
      }
    } else {
      buf(start) = '0'
      buf(start + 1) = decimal
      to = writeZeros(start + 2, scale - 16, buf)
      ByteArrayAccess.setLong(buf, to, hi)
      ByteArrayAccess.setLong(buf, to + 8, lo)
      to = writeZeros(to + 16, precision - scale, buf)
    }
    to
  }

  // Can write up to 16 extra bytes after the returned end position, they are overwritten later or skipped
  private def writeZeros(from: Int, n: Int, buf: Array[Byte]): Int = {
    val zeros = 0x3030303030303030L
    val to = from + n
    var pos = from + 16
    ByteArrayAccess.setLong(buf, from, zeros)
    ByteArrayAccess.setLong(buf, from + 8, zeros)
    while (pos < to) {
      ByteArrayAccess.setLong(buf, pos, zeros)
      pos += 8
    }
    to
  }

  private def dropHalfUp(m: Long, digits: Int): Long = {
    var q = 0L
    if (digits <= 16) q = Decimal64.dropUpTo16Digits((Decimal64.powerOf10(digits) >>> 1) + m, digits)
    q
  }

  private def buffer(size: Int): Array[Byte] = {
    var buf = Decimal64.buffers.get
    if (size > buf.length) buf = new Array[Byte](size)
    buf
  }
}
