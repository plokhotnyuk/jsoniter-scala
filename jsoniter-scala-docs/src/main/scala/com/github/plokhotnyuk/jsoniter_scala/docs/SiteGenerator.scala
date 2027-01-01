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

import com.vladsch.flexmark.ast.{FencedCodeBlock, Heading, Link, Paragraph}
import com.vladsch.flexmark.ext.tables.TablesExtension
import com.vladsch.flexmark.html.HtmlRenderer
import com.vladsch.flexmark.html.renderer.{NodeRenderer, NodeRendererFactory, NodeRenderingHandler}
import com.vladsch.flexmark.parser.Parser
import com.vladsch.flexmark.util.ast.{Document, Node, TextCollectingVisitor}
import com.vladsch.flexmark.util.data.{DataHolder, MutableDataSet}
import com.vladsch.flexmark.util.sequence.BasedSequence
import java.nio.charset.StandardCharsets.UTF_8
import java.nio.file.{Files, Path, StandardCopyOption}
import java.util.regex.Matcher
import scala.jdk.CollectionConverters._

final case class Header(level: Int, id: String, text: String)

final case class Page(path: String, title: String, description: String, headers: Seq[Header], content: String) {
  val url: String = path.stripSuffix(".md") + ".html"
  val root: String = "../" * path.count(_ == '/')
}

/**
  * Generates HTML pages from the Markdown output of mdoc, and copies all other files as is.
  */
object SiteGenerator {
  private val options = new MutableDataSet()
    .set(Parser.EXTENSIONS, java.util.List.of(TablesExtension.create()))
    .set(HtmlRenderer.GENERATE_HEADER_ID, java.lang.Boolean.TRUE)
    .set(HtmlRenderer.RENDER_HEADER_ID, java.lang.Boolean.TRUE)
    .toImmutable
  private val parser = Parser.builder(options).build
  private val renderer = HtmlRenderer.builder(options).nodeRendererFactory(new CodeRendererFactory).build

  def main(args: Array[String]): Unit = {
    val in = Path.of(args(0))
    val out = Path.of(args(1))
    val sources = Path.of(args(2))
    relativePaths(sources).filter(_.endsWith(".md")).foreach(path => checkSnippets(sources.resolve(path)))
    val (markdown, other) = relativePaths(in)
      .filter(path => Files.exists(sources.resolve(path))) // mdoc doesn't delete outputs of removed files
      .partition(_.endsWith(".md"))
    val pages = markdown.map(path => path -> parse(path, Files.readString(in.resolve(path)))).toMap
    Menu.sections.foreach(_.paths.foreach { path =>
      if (!pages.contains(path)) throw new IllegalArgumentException(s"Missing page of the menu: $path")
    })
    val hidden = pages.keySet -- Menu.sections.flatMap(_.paths) - "index.md"
    if (hidden.nonEmpty) throw new IllegalArgumentException(s"Pages are missing in the menu: ${hidden.mkString(", ")}")
    Menu.sections.foreach(section => section.list.foreach(path => checkList(pages(path), section.pages.map(pages))))
    checkReadme(Files.readString(Path.of(args(3))), markdown.map(path => Files.readString(in.resolve(path))), pages)
    Files.createDirectories(out)
    relativePaths(out).foreach(path => Files.delete(out.resolve(path)))
    pages.values.foreach(page => write(out.resolve(page.url), Layout.render(page, pages)))
    write(out.resolve("assets/search.js"), SearchIndex.render(markdown.map(pages)))
    other.foreach { path =>
      val target = out.resolve(path)
      Files.createDirectories(target.getParent)
      Files.copy(in.resolve(path), target, StandardCopyOption.REPLACE_EXISTING)
    }
    println(s"Generated ${pages.size} pages in $out")
  }

  /** Checks that all snippets are handled by mdoc, except shell commands. */
  private def checkSnippets(source: Path): Unit =
    Files.readAllLines(source).asScala.zipWithIndex.filter(_._1.stripLeading.startsWith("```")).grouped(2).foreach { fences =>
      val (line, index) = fences.head
      val info = line.trim.substring(3)
      if (info != "sh" && !info.startsWith("scala mdoc")) {
        throw new IllegalArgumentException(s"$source:${index + 1}: the snippet isn't checked by mdoc: ```$info")
      }
    }

  /**
    * Checks that Scala snippets of `README.md` are parts of snippets that were checked and printed by mdoc, regardless of
    * line breaks and versions, and that its links to the site point to existing pages and headers.
    */
  private def checkReadme(readme: String, markdown: Seq[String], pages: Map[String, Page]): Unit = {
    def normalized(code: String): String =
      code.replaceAll("\\s+", "").replaceAll("\"\\d+\\.\\d+\\.\\d+(-SNAPSHOT)?\"", "version")

    val checked = markdown.map(normalized)
    "(?s)```(?:scala|sbt)\n(.*?)```".r.findAllMatchIn(readme).map(_.group(1)).foreach { snippet =>
      if (!checked.exists(_.contains(normalized(snippet)))) {
        throw new IllegalArgumentException(s"The snippet of README.md isn't used on the site:\n$snippet")
      }
    }
    val ids = pages.values.map(page => page.url -> page.headers.map(_.id).toSet).toMap
    "https://plokhotnyuk\\.github\\.io/jsoniter-scala/([^)#\\s]*)#?([^)\\s]*)".r.findAllMatchIn(readme).foreach { m =>
      val url = if (m.group(1).isEmpty) "index.html" else m.group(1)
      if (!ids.get(url).exists(headers => m.group(2).isEmpty || headers.contains(m.group(2)))) {
        throw new IllegalArgumentException(s"The link of README.md points to nowhere: ${m.matched}")
      }
    }
  }

  /** Checks that the page with the list of a section links to all pages of the section in the same order. */
  private def checkList(list: Page, expected: Seq[Page]): Unit = {
    val links = "<a href=\"([^\"/]+)\"".r.findAllMatchIn(list.content).map(_.group(1)).toList
    val urls = expected.map(page => page.url.substring(page.url.lastIndexOf('/') + 1))
    if (links != urls) {
      throw new IllegalArgumentException(
        s"${list.path} should link to: ${urls.mkString(", ")}, but links to: ${links.mkString(", ")}")
    }
  }

  private def parse(path: String, markdown: String): Page = {
    val document = parser.parse(markdown)
    val nodes = document.getDescendants.asScala.toSeq
    nodes.foreach {
      case link: Link => link.setUrl(BasedSequence.of(toHtmlLink(link.getUrl.toString)))
      case _ =>
    }
    val content = withAdaptedTables(renderer.render(document)) // rendering sets ids of headers
    val headers = nodes.collect { case h: Heading => Header(h.getLevel, h.getAnchorRefId, textOf(h)) }
    val title = headers.find(_.level == 1).fold(throw new IllegalArgumentException(s"Missing title of $path"))(_.text)
    Page(path, title, nodes.collectFirst { case p: Paragraph => textOf(p).replace('\n', ' ') }.getOrElse(title),
      headers, content)
  }

  /**
    * Adds labels to cells of wide tables, because column headers are hidden on smartphones. Also removes escaping of
    * `|` that is kept by the parser in code, and allows to break the longest names.
    */
  private def withAdaptedTables(html: String): String = "(?s)<table>.*?</table>".r.replaceAllIn(html, m => {
    var table = m.matched.replace("\\|", "|").replaceAll("(?<=[a-z])(?=And[A-Z]\\w*</code>)", "<wbr>")
    val headers = "(?s)<th>(.*?)</th>".r.findAllMatchIn(table).map(_.group(1).replaceAll("<[^>]+>", "")).toList
    if (headers.size > 2) {
      table = "(?s)<tr>(?=<td>).*?</tr>".r.replaceAllIn(table, row => {
        val columns = headers.iterator
        Matcher.quoteReplacement("<td>".r.replaceAllIn(row.matched, _ => {
          val header = columns.next()
          if ((header eq headers.head) || selfExplanatory(header)) "<td>"
          else Matcher.quoteReplacement(s"""<td data-label="$header">""")
        }))
      })
    }
    Matcher.quoteReplacement(table)
  })

  private val selfExplanatory = Set("Effect", "What it provides")

  private def textOf(node: Node): String = new TextCollectingVisitor().collectAndGetText(node).trim

  private def toHtmlLink(url: String): String =
    if (url.contains("://")) url
    else url.replaceFirst("\\.md(?=#|$)", ".html")

  private def relativePaths(dir: Path): Seq[String] = {
    val files = Files.walk(dir)
    try files.iterator.asScala.filter(Files.isRegularFile(_)).map(dir.relativize(_).toString.replace('\\', '/')).toList
    finally files.close()
  }

  private def write(path: Path, content: String): Unit = {
    Files.createDirectories(path.getParent)
    Files.write(path, content.getBytes(UTF_8))
  }
}

private final class CodeRendererFactory extends NodeRendererFactory {
  def apply(options: DataHolder): NodeRenderer = () => java.util.Set.of(
    new NodeRenderingHandler[FencedCodeBlock](classOf[FencedCodeBlock], (node, _, html) => {
      val language = node.getInfo.toString.takeWhile(_ != ' ')
      val source = cleaned(node.getContentChars.toString)
      val code = Highlighter.highlight(source, language)
      val cssClass = if (source.contains("// +---")) "code dump" else "code" // long lines of hex dumps aren't wrapped
      html.line().rawPre(s"""<pre class="$cssClass"><code class="language-$language">$code</code></pre>""").line()
    })
  )

  /** Removes names of objects that mdoc wraps snippets by, and the package name of exceptions to fit pages. */
  private def cleaned(code: String): String =
    code.stripTrailing.replaceAll("repl\\.MdocSession\\.MdocApp\\d*\\.", "")
      .replace("// com.github.plokhotnyuk.jsoniter_scala.core.JsonReaderException", "// JsonReaderException")
}
