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
import com.github.plokhotnyuk.jsoniter_scala.macros._

/** Makes a script with texts of all pages, which is loaded when the search is opened. */
object SearchIndex {
  /** A part of the page from the header to the next one. */
  private final case class Entry(url: String, page: String, header: String, text: String)

  private given JsonValueCodec[Seq[Entry]] = JsonCodecMaker.make

  /** A script instead of JSON, because browsers don't load JSON files for pages that are opened without a server. */
  def render(pages: Seq[Page]): String = s"window.searchIndex = ${writeToString(pages.flatMap(entries))};\n"

  private def entries(page: Page): Seq[Entry] = {
    // Tables with the comparison are almost the same for all libraries, so only their titles are searchable
    val content = page.content.replaceAll("(?s)<table class=\"versus\".*?<caption>(.*?)</caption>.*?</table>", "$1 ")
    val headers = "(?s)<h([1-3])[^>]* id=\"([^\"]+)\"[^>]*>(.*?)</h\\1>".r.findAllMatchIn(content).toSeq
    headers.zip(headers.drop(1).map(_.start) :+ content.length).map { case (m, end) =>
      val anchor = if (m.group(1) == "1") "" else s"#${m.group(2)}"
      val header = if (anchor.isEmpty) "" else text(m.group(3))
      Entry(page.url + anchor, page.title, header, text(content.substring(m.end, end)))
    }
  }

  private def text(html: String): String =
    html.replaceAll("</?(?:p|li|ul|ol|t[dhr]|table|h[1-6]|pre|br|div|small)\\b[^>]*>", " ").replaceAll("<[^>]+>", "")
      .replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&amp;", "&")
      .replaceAll("\\s+", " ").trim
}
