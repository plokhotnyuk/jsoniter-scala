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
import java.nio.charset.StandardCharsets.UTF_8
import java.nio.file.{Files, Path, Paths}
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import scala.collection.immutable.BitSet

/** Checks defaults and limits that are written in tables of the reference. */
class DefaultsSpec extends AnyWordSpec with Matchers {
  private val reference: Path = // tests are started from the module or from the root of the project
    Seq("site/docs/reference", "jsoniter-scala-docs/site/docs/reference").map(Paths.get(_)).find(Files.exists(_)).get

  private def table(file: String, section: String => Boolean): Map[String, String] =
    new String(Files.readAllBytes(reference.resolve(file)), UTF_8).split("\n## ").filter(section).flatMap { text =>
      "(?m)^\\| `(\\w+)` \\| ([^|]+) \\|".r.findAllMatchIn(text).map(m => (m.group(1), m.group(2).replace("`", "")))
    }.toMap

  private def check(config: AnyRef, defaults: Map[String, String]): Unit = {
    val options = config.getClass.getSuperclass.getMethods.map(_.getName).filter(_.startsWith("with"))
      .map(x => x.charAt(4).toLower + x.substring(5)).toSet
    defaults.keySet shouldBe options
    for ((name, default) <- defaults if !name.endsWith("Mapper")) withClue(name) {
      val value = config.getClass.getMethod(name).invoke(config) match {
        case Some(x) => s"Some(\"$x\")"
        case x => x.toString
      }
      value shouldBe default
    }
  }

  private def isParsed[A](json: String)(using JsonValueCodec[A]): Boolean =
    try readFromString[A](json) != null
    catch {
      case _: JsonReaderException => false
    }

  "Docs" should {
    "have all options with their defaults" in {
      check(ReaderConfig, table("runtime-configuration.md", _.startsWith("ReaderConfig")))
      check(WriterConfig, table("runtime-configuration.md", _.startsWith("WriterConfig")))
      check(CodecMakerConfig, table("codec-options.md", _ => true))
    }
    "have exact limits" in {
      given ints: JsonValueCodec[BigInt] = JsonCodecMaker.make
      given decimals: JsonValueCodec[BigDecimal] = JsonCodecMaker.make
      given bits: JsonValueCodec[BitSet] = JsonCodecMaker.make
      given maps: JsonValueCodec[Map[Int, Int]] = JsonCodecMaker.make
      given sets: JsonValueCodec[Set[Int]] = JsonCodecMaker.make
      isParsed[BigInt]("9" * 307) shouldBe true
      isParsed[BigInt]("9" * 308) shouldBe false
      isParsed[BigDecimal]("9" * 307) shouldBe true
      isParsed[BigDecimal]("9" * 308) shouldBe false
      isParsed[BigDecimal]("1e-6177") shouldBe true
      isParsed[BigDecimal]("1e-6178") shouldBe false
      readFromString[BigDecimal]("1" * 100).precision shouldBe 34
      isParsed[BitSet]("[1023]") shouldBe true
      isParsed[BitSet]("[1024]") shouldBe false
      isParsed[Set[Int]]((1 to 1024).mkString("[", ",", "]")) shouldBe true
      isParsed[Set[Int]]((1 to 1025).mkString("[", ",", "]")) shouldBe false
      isParsed[Map[Int, Int]]((1 to 1024).map(x => s"\"$x\":1").mkString("{", ",", "}")) shouldBe true
      isParsed[Map[Int, Int]]((1 to 1025).map(x => s"\"$x\":1").mkString("{", ",", "}")) shouldBe false
    }
  }
}
