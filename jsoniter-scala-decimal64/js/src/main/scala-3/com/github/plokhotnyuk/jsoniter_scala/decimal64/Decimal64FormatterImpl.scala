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
import scala.scalajs.js

// The standard formatter of Scala.js uses the root locale by default. Concatenation of strings is faster than writing of bytes here
private[decimal64] object Decimal64FormatterImpl {
  def toUpperCase(s: String): String = s.toUpperCase // doesn't depend on the locale

  def formatFixed(x: Decimal64, precision: Int, specifier: String): String = {
    val bits = Decimal64.toUnderlying(x)
    if (isNonFinite(bits)) formatByStandardFormatter(x, specifier)
    else {
      var s = toFixed(bits, precision, isGrouped = false, null)
      if (bits < 0L) s = "-" + s
      s
    }
  }

  def formatScientific(x: Decimal64, flags: Int, width: Int, precision: Int, specifier: String): String = {
    val bits = Decimal64.toUnderlying(x)
    if (isNonFinite(bits)) formatByStandardFormatter(x, specifier)
    else {
      var s = "0"
      var exp = 0
      if (!Decimal64.isZero(x)) {
        var digits = 0
        if ((bits & 0x1FFFFF00000000L) == 0L) { // the conversion of 32-bit numbers is fast
          s = Decimal64.finiteSignificand(bits).toString
          digits = s.length
        } else digits = Decimal64.digitCount(bits)
        val maxLength = Math.min(digits, precision + 1)
        exp = ~Decimal64.finiteScale(bits) + digits
        if (digits > maxLength || s == "0") s = dropHalfUp(bits, digits - maxLength)
        if (s.length > maxLength) { // is rounded up to the next power of 10
          s = s.substring(0, maxLength)
          exp += 1
        }
      }
      formatScientific(s, exp, bits < 0L, flags, width, precision)
    }
  }

  // Requires digits that are rounded to the provided precision
  private def formatScientific(digits: String, exp: Int, isNeg: Boolean, flags: Int, width: Int, precision: Int): String = {
    var s = digits
    if (precision > 0) {
      val n = precision + 1 - s.length
      s = s.substring(0, 1) + "." + s.substring(1)
      if (n > 0) s += Decimal64.zeros(n)
    } else if ((flags & Alternate) != 0) s += "."
    layout(s + exponentToString(exp, flags), isNeg, flags, width)
  }

  def format(x: Decimal64, conversion: Char, flags: Int, width: Int, precision: Int, specifier: String): String = {
    val bits = Decimal64.toUnderlying(x)
    if (isNonFinite(bits)) formatByStandardFormatter(x, specifier)
    else {
      var p = precision
      var digitsOfFixed: String = null // digits that are already rounded to the precision of the fixed notation
      if (conversion == 'g') { // the precision is a number of significant digits, the notation is selected after rounding
        p = Math.max(p, 1) - 1
        var rounded = "0"
        var exp = 0
        if (!Decimal64.isZero(x)) {
          val digits = Decimal64.digitCount(bits)
          val maxLength = Math.min(digits, p + 1)
          exp = ~Decimal64.finiteScale(bits) + digits
          rounded = dropHalfUp(bits, digits - maxLength)
          if (rounded.length > maxLength) { // is rounded up to the next power of 10
            rounded = rounded.substring(0, maxLength)
            exp += 1
          } else digitsOfFixed = rounded // otherwise, one more digit is dropped for the fixed notation
        } else digitsOfFixed = rounded
        if (exp < -4 || exp > p) return formatScientific(rounded, exp, bits < 0L, flags, width, p)
        p -= exp
      }
      var s = toFixed(bits, p, (flags & Grouped) != 0, digitsOfFixed)
      if (p == 0 && (flags & Alternate) != 0) s += "."
      layout(s, bits < 0L, flags, width)
    }
  }

  private inline def isNonFinite(bits: Long): Boolean = ((bits >>> 32).toInt & 0x78000000) == 0x78000000

  // Adds the sign and padding
  private def layout(digits: String, isNeg: Boolean, flags: Int, width: Int): String = {
    var s = digits
    var sign = ""
    if (isNeg) {
      sign = "-"
      if ((flags & Parenthesized) != 0) {
        sign = "("
        s += ")"
      }
    } else if ((flags & Plus) != 0) sign = "+"
    else if ((flags & LeadingSpace) != 0) sign = " "
    val n = width - s.length - sign.length
    if (n > 0 && (flags & ZeroPadded) != 0) sign += Decimal64.zeros(n)
    s = sign + s
    if (n > 0 && (flags & ZeroPadded) == 0) {
      if ((flags & LeftJustified) != 0) s += Decimal64.spaces(n)
      else s = Decimal64.spaces(n) + s
    }
    s
  }

  // Inserts separators between groups of 3 digits
  private def group(digits: String): String = {
    var pos = digits.length
    var s = digits
    if (pos > 3) {
      pos -= 3
      s = digits.substring(pos)
      while (pos > 3) {
        s = digits.substring(pos - 3, pos) + "," + s
        pos -= 3
      }
      s = digits.substring(0, pos) + "," + s
    }
    s
  }

  private def exponentToString(exp: Int, flags: Int): String = {
    var s = "e+"
    if (exp < 0) s = "e-"
    if ((flags & UpperCase) != 0) s = s.toUpperCase
    val absExp = Math.abs(exp)
    if (absExp < 10) s += "0"
    s + absExp
  }

  // Accepts digits that are already rounded to the provided precision, or `null` to round them here
  private def toFixed(bits: Long, precision: Int, isGrouped: Boolean, rounded: String): String = {
    var scale = Decimal64.finiteScale(bits)
    var s = rounded
    if (s eq null) s = dropHalfUp(bits, scale - precision)
    if (scale > precision) scale = precision
    if (scale <= 0) {
      if (scale < 0) s += Decimal64.zeros(-scale)
      if (isGrouped) s = group(s)
      if (precision > 0) s = s + "." + Decimal64.zeros(precision)
    } else {
      val n = s.length - scale
      if (n > 0) {
        val fraction = s.substring(n)
        s = s.substring(0, n)
        if (isGrouped) s = group(s) // before concatenation to avoid copying of the whole string by its flattening
        s = s + "." + fraction
      } else s = Decimal64.zerosWithDot(-n) + s
      if (precision > scale) s += Decimal64.zeros(precision - scale)
    }
    s
  }

  // Returns digits of the significand, rounding half up after dropping the provided number of them if it is positive
  private def dropHalfUp(bits: Long, digits: Int): String =
    if (digits <= 0) Decimal64.finiteSignificand(bits).toString
    else if (digits > 16) "0"
    else if (Decimal64.isLarge(bits)) dropHalfUpLarge(bits, digits)
    else { // all numbers here are exact, because they are integers that are less than 2^53
      val m = Decimal64.smallSignificand(bits)
      val pow10 = Decimal64.powerOf10(digits)
      var q = Math.floor(m / pow10)
      val r = m - q * pow10
      if (r + r >= pow10) q += 1.0
      q.toString
    }

  @noinline
  private def dropHalfUpLarge(bits: Long, digits: Int): String = {
    val significand = Decimal64.finiteSignificand(bits).toString
    val len = significand.length - digits
    var s = "0"
    if (len >= 0) {
      if (len > 0) s = significand.substring(0, len) // up to 15 digits, so is incremented exactly
      if (significand.charAt(len) >= '5') s = (js.Dynamic.global.parseFloat(s).asInstanceOf[Double] + 1.0).toString
    }
    s
  }
}
