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

package com.github.plokhotnyuk.jsoniter_scala.macros

import com.github.plokhotnyuk.jsoniter_scala.core._
import dotty.tools.dotc.Driver
import dotty.tools.dotc.reporting.StoreReporter
import java.io.File
import java.nio.charset.StandardCharsets.UTF_8
import java.nio.file.{Files, Paths}

object CompilerUtils {
  // Returns messages of warnings and errors that are reported for the code
  def compile(code: String): List[String] = {
    val classpath = List(classOf[JsonReader], classOf[named], classOf[Option[?]], classOf[scala.deriving.Mirror])
      .map(c => Paths.get(c.getProtectionDomain.getCodeSource.getLocation.toURI).toString)
    val file = Files.createTempFile("Main", ".scala")
    try {
      Files.write(file, code.getBytes(UTF_8))
      val reporter = new StoreReporter(null)
      new Driver().process(Array("-classpath", classpath.mkString(File.pathSeparator), "-Ystop-after:inlining", file.toString), reporter)
      (reporter.allErrors ++ reporter.allWarnings).map(_.message)
    } finally Files.delete(file)
  }
}
