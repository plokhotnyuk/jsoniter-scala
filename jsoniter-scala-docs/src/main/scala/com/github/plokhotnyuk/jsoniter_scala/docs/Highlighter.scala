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

package com.github.plokhotnyuk.jsoniter_scala.docs

import scala.util.matching.Regex

/**
  * Highlights code in build time, so pages don't need any scripts for that.
  */
object Highlighter {
  private val scalaKeywords =
    "abstract|case|catch|class|def|derives|do|else|end|enum|extends|extension|false|final|finally|for|given|if|implicit|" +
      "import|inline|lazy|match|new|null|object|opaque|override|package|private|protected|return|sealed|super|then|this|" +
      "throw|trait|true|try|type|using|val|var|while|with|yield"
  private val string = "\"(?:\\\\.|[^\"\\\\\n])*\""
  private val number = "\\b\\d[\\w.]*"
  private val scala = new Regex(
    s"(//[^\n]*|/\\*(?s:.*?)\\*/)|(\"\"\"(?s:.*?)\"\"\"|$string|'(?:\\\\.|[^'\\\\\n])')|($number)|\\b($scalaKeywords)\\b|\\b([A-Z]\\w*)|\\w+"
  )
  private val json = new Regex(s"(//[^\n]*)|($string)|(-?$number)|\\b(true|false|null)\\b")
  private val shell = new Regex(s"(#[^\n]*)|($string)")
  private val cssClasses = Array("c", "s", "n", "k", "t")

  def highlight(code: String, language: String): String = language match {
    case "scala" | "sbt" => highlight(code, scala)
    case "json" => highlight(code, json)
    case "sh" => highlight(code, shell)
    case _ => escape(code)
  }

  def escape(s: String): String =
    s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

  private def highlight(code: String, regex: Regex): String = {
    val sb = new StringBuilder(code.length << 1)
    var from = 0
    regex.findAllMatchIn(code).foreach { m =>
      sb.append(escape(code.substring(from, m.start)))
      val token = escape(m.matched)
      val group = (1 to m.groupCount).indexWhere(m.group(_) ne null)
      if (group < 0) sb.append(token)
      else sb.append(s"""<span class="${cssClasses(group)}">$token</span>""")
      from = m.end
    }
    sb.append(escape(code.substring(from))).toString
  }
}
