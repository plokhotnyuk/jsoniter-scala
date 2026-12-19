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
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import java.io.File
import java.net.URLClassLoader
import java.nio.charset.StandardCharsets.UTF_8
import java.nio.file.{Files, Path, Paths}
import javax.tools.ToolProvider

/** Runs compilers for cases that cannot be reproduced by sources of this module: class files for newer Java versions and
  * class files that refer to classes missing in the classpath. */
class JsonCodecMakerCompiledJavaEnumSpec extends AnyWordSpec with Matchers {
  "JsonCodecMaker.make generate codecs which" should {
    "serialize and deserialize Java enums with bodies of values that are compiled for Java 17+" in {
      roundTrip(
        """package test;
          |public enum JavaEnum {
          |  A { @Override public int f() { return 1; } }, B, C { @Override public int f() { return 2; } };
          |  public int f() { return 0; }
          |}""".stripMargin) shouldBe """["A","B","C"]"""
    }
    "serialize and deserialize Java enums with annotations that refer to classes missing in the classpath" in {
      roundTrip(
        """package test;
          |enum Mode { X }
          |@interface Conv { Mode mode(); }
          |public enum JavaEnum { @Conv(mode = Mode.X) A, B, C }""".stripMargin, "Mode") shouldBe """["A","B","C"]"""
    }
  }

  private def roundTrip(javaSource: String, missingClasses: String*): String = {
    val dir = Files.createTempDirectory("jsoniter-scala-macros")
    try {
      val javaFile = write(dir, "JavaEnum.java", javaSource)
      ToolProvider.getSystemJavaCompiler.run(null, null, null, "--release", "17", "-d", dir.toString, javaFile) shouldBe 0
      missingClasses.foreach(name => Files.delete(dir.resolve("test").resolve(s"$name.class")))
      val scalaFile = write(dir, "Main.scala",
        """package test
          |import com.github.plokhotnyuk.jsoniter_scala.core._
          |import com.github.plokhotnyuk.jsoniter_scala.macros._
          |class Main extends java.util.function.Supplier[String] {
          |  private val codec: JsonValueCodec[List[JavaEnum]] = JsonCodecMaker.make
          |  def get: String = writeToString(readFromString("[\"A\",\"B\",\"C\"]")(using codec))(using codec)
          |}""".stripMargin)
      val classpath = dir.toString :: List(classOf[JsonReader], classOf[named], classOf[Option[?]], classOf[scala.deriving.Mirror])
        .map(c => Paths.get(c.getProtectionDomain.getCodeSource.getLocation.toURI).toString)
      val reporter = new StoreReporter(null)
      new Driver().process(Array("-classpath", classpath.mkString(File.pathSeparator), "-d", dir.toString, scalaFile), reporter)
      reporter.allErrors.map(_.message) shouldBe Nil
      val loader = new URLClassLoader(Array(dir.toUri.toURL), getClass.getClassLoader)
      try loader.loadClass("test.Main").getDeclaredConstructor().newInstance()
        .asInstanceOf[java.util.function.Supplier[String]].get
      finally loader.close()
    } finally delete(dir.toFile)
  }

  private def write(dir: Path, name: String, source: String): String =
    Files.write(dir.resolve(name), source.getBytes(UTF_8)).toString

  private def delete(file: File): Unit = {
    val files = file.listFiles
    if (files ne null) files.foreach(delete)
    file.delete()
  }
}
