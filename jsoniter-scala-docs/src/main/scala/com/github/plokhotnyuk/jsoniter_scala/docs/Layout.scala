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

import com.github.plokhotnyuk.jsoniter_scala.docs.Highlighter.escape

object Layout {
  private val repo = "https://github.com/plokhotnyuk/jsoniter-scala"
  private val menuPaths = Menu.sections.flatMap(_.paths)

  /** All links are relative, so pages can be opened from any directory and without a server. */
  def render(page: Page, pages: Map[String, Page]): String = {
    val inMenu = menuPaths.contains(page.path)
    val title =
      if (page.path == "index.md") page.title
      else s"${page.title} - jsoniter-scala"
    s"""<!DOCTYPE html>
       |<html lang="en">
       |<head>
       |<meta charset="UTF-8">
       |<meta name="viewport" content="width=device-width, initial-scale=1">
       |<title>${escape(title)}</title>
       |<meta name="description" content="${escape(page.description)}">
       |<meta name="color-scheme" content="light dark">
       |<link rel="stylesheet" href="${page.root}assets/style.css">
       |<script src="${page.root}assets/site.js" defer></script>
       |</head>
       |<body>
       |<a class="skip" href="#content">Skip to content</a>
       |<header>
       |<a class="logo" href="${page.root}index.html"><span>{</span>jsoniter-scala<span>}</span></a>
       |<nav aria-label="Site">
       |<a href="${page.root}${pages(menuPaths.head).url}"${current(inMenu)}>Docs</a>
       |<a href="$repo">GitHub</a>
       |${if (inMenu) "<a class=\"menu-link\" href=\"#menu\">Menu</a>" else ""}
       |</nav>
       |</header>
       |<div class="${if (inMenu) "columns" else "single"}">
       |${if (inMenu) menu(page, pages) else ""}
       |<main id="content">
       |${page.content}
       |${if (inMenu) footer(page, pages) else ""}
       |</main>
       |${if (inMenu) contents(page) else ""}
       |</div>
       |</body>
       |</html>
       |""".stripMargin
  }

  private def current(isCurrent: Boolean): String = if (isCurrent) " aria-current=\"page\"" else ""

  private def menu(page: Page, pages: Map[String, Page]): String = Menu.sections.map { section =>
    section.list.fold {
      section.pages.map { path =>
        val linked = pages(path)
        s"""<li><a href="${page.root}${linked.url}"${current(path == page.path)}>${escape(linked.title)}</a></li>"""
      }.mkString(s"<h2>${escape(section.title)}</h2>\n<ul>\n", "\n", "\n</ul>")
    } { path =>
      val isParent = if (section.pages.contains(page.path)) " aria-current=\"true\"" else current(path == page.path)
      s"""<a class="section" href="${page.root}${pages(path).url}"$isParent>${escape(section.title)}</a>"""
    }
  }.mkString("<nav class=\"menu\" id=\"menu\" aria-label=\"Documentation\">\n", "\n", "\n</nav>")

  private def contents(page: Page): String = {
    val links = page.headers.collect { case h if h.level == 2 =>
      s"""<li><a href="#${h.id}">${escape(h.text)}</a></li>"""
    }
    if (links.isEmpty) ""
    else {
      links.mkString("<nav class=\"contents\" aria-label=\"On this page\">\n<h2>On this page</h2>\n<ul>\n", "\n",
        "\n</ul>\n</nav>")
    }
  }

  private def footer(page: Page, pages: Map[String, Page]): String = {
    val index = menuPaths.indexOf(page.path)

    def link(i: Int, label: String): String = menuPaths.lift(i).fold("") { path =>
      s"""<a href="${page.root}${pages(path).url}"><small>$label</small>${escape(pages(path).title)}</a>"""
    }

    s"""<footer>
       |<div class="siblings">${link(index - 1, "Previous")}${link(index + 1, "Next")}</div>
       |<a href="$repo/edit/master/jsoniter-scala-docs/site/${page.path}">Improve this page</a>
       |</footer>""".stripMargin
  }
}
