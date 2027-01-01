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

import com.github.plokhotnyuk.jsoniter_scala.opt.Opt
import java.io.File
import java.nio.file.Paths

object OtherJVM {
  /** Calls `main` of the object in a separate JVM with the option, and returns printed lines, also those of the JVM. */
  def run(option: String, mainObject: Class[?]): Seq[String] = {
    // The class path of sbt isn't available by system properties
    val classPath = Seq(mainObject, Decimal64.getClass, classOf[Opt.LongBits[?]], classOf[Option[?]], classOf[scala.deriving.Mirror])
      .map(x => new File(x.getProtectionDomain.getCodeSource.getLocation.toURI).getPath).distinct.mkString(File.pathSeparator)
    val process = new ProcessBuilder(Paths.get(System.getProperty("java.home"), "bin", "java").toString, option, "-cp", classPath,
      mainObject.getName.stripSuffix("$")).redirectErrorStream(true).start()
    val output = new String(process.getInputStream.readAllBytes)
    process.waitFor()
    output.linesIterator.toSeq
  }
}
