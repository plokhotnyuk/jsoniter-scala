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
import java.net.URLDecoder
import java.nio.charset.StandardCharsets.UTF_8
import java.nio.file.{Files, Path}
import scala.jdk.CollectionConverters._

/** Checks that all relative links of generated pages and results of the search point to existing files and anchors. */
object SiteChecker {
  private final case class ApiEntry(l: String)

  private given JsonValueCodec[Seq[ApiEntry]] = JsonCodecMaker.make

  def main(args: Array[String]): Unit = {
    val site = Path.of(args(0)).toAbsolutePath.normalize
    val files = Files.walk(site)
    val pages =
      try files.iterator.asScala.filter(x => x.toString.endsWith(".html") && !x.startsWith(site.resolve("api"))).toList
      finally files.close()
    val htmls = pages.map(page => page -> Files.readString(page)).toMap
    val ids = htmls.map { case (page, html) => page -> " id=\"([^\"]+)\"".r.findAllMatchIn(html).map(_.group(1)).toList }
    val repeated = ids.toSeq.flatMap { case (page, xs) => xs.diff(xs.distinct).map(id => s"$page: repeated id `$id`") }
    val broken = htmls.toSeq.flatMap { case (page, html) =>
      "(?:href|src)=\"([^\"]+)\"".r.findAllMatchIn(html).map(_.group(1)).filterNot(_.matches("[a-z]+:.*")).filterNot { link =>
        val (path, anchor) = link.span(_ != '#')
        val target = if (path.isEmpty) page else page.getParent.resolve(URLDecoder.decode(path, UTF_8)).normalize
        Files.isRegularFile(target) &&
          (anchor.length < 2 || ids.get(target).forall(_.contains(URLDecoder.decode(anchor.substring(1), UTF_8))))
      }.map(link => s"$page: broken link `$link`")
    }
    val missing = Files.readAllLines(site.resolve("assets/search.js")).asScala.mkString("\n")
      .split("\\(window\\.apiIndex \\|\\|= \\{}\\)\\.").toSeq.drop(1).flatMap { index =>
        val (module, data) = index.span(_ != ' ')
        val dir = site.resolve("api").resolve(module)
        readFromString[Seq[ApiEntry]](data.stripPrefix(" = ").stripTrailing.stripSuffix(";")).map(_.l.takeWhile(_ != '#')).distinct
          .filterNot(path => Files.isRegularFile(dir.resolve(path))).map(path => s"$dir: no page `$path` for the search")
      }
    val problems = repeated ++ broken ++ missing
    if (problems.nonEmpty) throw new IllegalStateException(problems.mkString("Problems of the site:\n", "\n", ""))
    println(s"Checked links of ${pages.size} pages")
  }
}
