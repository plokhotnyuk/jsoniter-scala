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
  * Sections of the documentation with paths of their pages in the reading order. A section can have a page
  * with the list of its pages, and headers of groups on it are shown in the menu too.
  */
object Menu {
  final case class Section(title: String, list: Option[String], pages: Seq[String]) {
    val paths: Seq[String] = list.toSeq ++ pages
  }

  val sections: Seq[Section] = Seq(
    Section("Tutorials", Some("docs/tutorials/index.md"), Seq(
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
    Section("How-tos", Some("docs/how-tos/index.md"), Seq(
      "docs/how-tos/rename-names.md",
      "docs/how-tos/adt-representations.md",
      "docs/how-tos/default-and-null-values.md",
      "docs/how-tos/missing-and-null-fields.md",
      "docs/how-tos/numbers-as-strings.md",
      "docs/how-tos/flat-objects.md",
      "docs/how-tos/raw-json.md",
      "docs/how-tos/schemaless-json.md",
      "docs/how-tos/validate-json.md",
      "docs/how-tos/binary-data.md",
      "docs/how-tos/unions-and-refined-types.md",
      "docs/how-tos/timestamps.md",
      "docs/how-tos/replace-double.md",
      "docs/how-tos/round-decimals.md",
      "docs/how-tos/units.md",
      "docs/how-tos/model-units.md",
      "docs/how-tos/select-by-units.md",
      "docs/how-tos/untrusted-input.md",
      "docs/how-tos/errors-for-clients.md",
      "docs/how-tos/huge-files.md",
      "docs/how-tos/compilation-time.md",
      "docs/how-tos/stable-json.md",
      "docs/how-tos/web-frameworks.md",
      "docs/how-tos/circe.md",
      "docs/how-tos/platforms.md",
      "docs/how-tos/run-benchmarks.md",
      "docs/how-tos/performance.md"
    )),
    Section("Reference", None, Seq(
      "docs/reference/features.md",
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
      "docs/reference/circe.md",
      "docs/reference/security.md",
      "docs/reference/compatibility.md"
    )),
    Section("API reference", None, Seq(
      "docs/api/core.md",
      "docs/api/macros.md",
      "docs/api/decimal64.md",
      "docs/api/opt.md",
      "docs/api/circe.md"
    )),
    Section("Project", None, Seq(
      "docs/project/about.md",
      "benchmarks/index.md",
      "benchmarks/decimal64.md",
      "docs/project/comparison.md",
      "docs/project/known-issues.md",
      "docs/project/reporting.md",
      "docs/project/contributing.md"
    ))
  )
}
