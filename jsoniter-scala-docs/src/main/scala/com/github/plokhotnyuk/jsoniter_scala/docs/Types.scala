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

import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.docs.Highlighter.escape
import com.github.plokhotnyuk.jsoniter_scala.macros._

/**
  * Tables with JSON that is written by derived codecs, they are printed by `mdoc:passthrough` snippets.
  */
object Types {
  /**
    * Lists types separated by commas with an optional note after a semicolon, and checks that the value is parsed back,
    * except arrays that have no `equals`.
    */
  inline def row[A](types: String, value: A): String = row(types, value, JsonCodecMaker.make[A])

  def row[A](types: String, value: A, codec: JsonValueCodec[A]): String = {
    val json = writeToString(value)(codec)
    val parsed = readFromString[A](json)(codec)
    if (!value.isInstanceOf[Array[?]] && parsed != value) throw new IllegalStateException(s"$json is parsed to $parsed")
    val typesAndNote = types.split(";", 2)
    val names = typesAndNote(0).split(", (?![^(\\[]*[)\\]])").map { name =>
      s"<code>${escape(name)}</code>"
    }.mkString("", ", ", typesAndNote.drop(1).mkString)
    s"<tr><td>$names</td><td><code>${escape(json)}</code></td></tr>"
  }

  def table(rows: String*): String =
    rows.mkString("<table>\n<thead><tr><th>Type</th><th>JSON</th></tr></thead>\n<tbody>\n", "\n", "\n</tbody>\n</table>")

  def mappers(names: String*): String = {
    val rows = Seq(
      "enforceCamelCase" -> JsonCodecMaker.enforceCamelCase,
      "EnforcePascalCase" -> JsonCodecMaker.EnforcePascalCase,
      "enforce_snake_case" -> JsonCodecMaker.enforce_snake_case,
      "enforce_snake_case2" -> JsonCodecMaker.enforce_snake_case2,
      "`enforce-kebab-case`" -> JsonCodecMaker.`enforce-kebab-case`,
      "`enforce-kebab-case2`" -> JsonCodecMaker.`enforce-kebab-case2`
    ).map { case (mapper, f) =>
      s"<tr><td><code>$mapper</code></td>" + names.map(name => s"<td data-label=\"$name\"><code>${f(name)}</code></td>").mkString + "</tr>"
    }
    rows.mkString("<table>\n<thead><tr><th>Mapper</th>" + names.map(name => s"<th><code>$name</code></th>").mkString +
      "</tr></thead>\n<tbody>\n", "\n", "\n</tbody>\n</table>")
  }
}
