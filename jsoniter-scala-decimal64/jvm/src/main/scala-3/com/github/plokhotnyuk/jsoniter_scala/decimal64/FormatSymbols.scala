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

import java.util.Locale

// Only locales with ASCII digits, groups of 3 digits, and single-byte decimal separators are supported
private[decimal64] final class FormatSymbols(val locale: Locale, val decimal: Byte, val grouping: Char, val isSupported: Boolean)

private[decimal64] object FormatSymbols {
  private var cached: FormatSymbols = forLocale(Locale.getDefault(Locale.Category.FORMAT)) // is immutable, so safe for data races

  def get: FormatSymbols = {
    val locale = Locale.getDefault(Locale.Category.FORMAT)
    var symbols = cached
    if (symbols.locale ne locale) {
      symbols = forLocale(locale)
      cached = symbols
    }
    symbols
  }

  def toUpperCase(s: String): String = s.toUpperCase(Locale.getDefault(Locale.Category.FORMAT))

  private def forLocale(locale: Locale): FormatSymbols = {
    val s = String.format(locale, "%,.1f", 1234567.5)
    var decimal = '.'
    var grouping = ','
    if (s.length == 11) {
      grouping = s.charAt(1)
      decimal = s.charAt(9)
    }
    val isSupported = decimal <= 0xFF && s == s"1${grouping}234${grouping}567${decimal}5"
    new FormatSymbols(locale, decimal.toByte, grouping, isSupported)
  }
}
