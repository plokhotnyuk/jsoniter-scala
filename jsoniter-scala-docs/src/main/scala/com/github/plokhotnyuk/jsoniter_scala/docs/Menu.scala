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

/**
  * Sections of the documentation menu with paths of their pages in the reading order.
  */
object Menu {
  final case class Section(title: String, paths: Seq[String])

  val sections: Seq[Section] = Seq(
    Section("Tutorials", Seq(
      "docs/tutorials/getting-started.md",
      "docs/tutorials/compile-time-configuration.md",
      "docs/tutorials/runtime-configuration.md",
      "docs/tutorials/algebraic-data-types.md",
      "docs/tutorials/derives-keyword.md",
      "docs/tutorials/streams.md",
      "docs/tutorials/custom-codecs.md",
      "docs/tutorials/decimal64.md",
      "docs/tutorials/opt.md"
    )),
    Section("Reference", Seq(
      "docs/reference/modules.md",
      "docs/reference/supported-types.md",
      "docs/reference/routines.md",
      "docs/reference/make-methods.md",
      "docs/reference/codec-options.md",
      "docs/reference/annotations.md",
      "docs/reference/runtime-configuration.md",
      "docs/reference/reader-and-writer.md",
      "docs/reference/decimal64.md",
      "docs/reference/opt.md",
      "docs/reference/circe-parser.md",
      "docs/reference/circe-codecs.md",
      "docs/reference/security.md",
      "docs/reference/known-issues.md",
      "docs/reference/compatibility.md"
    ))
  )
}
