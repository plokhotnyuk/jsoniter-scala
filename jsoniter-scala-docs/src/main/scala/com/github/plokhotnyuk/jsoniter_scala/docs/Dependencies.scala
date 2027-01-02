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

import java.nio.file.{Files, Path}
import mdoc.{Reporter, StringModifier}
import scala.meta.inputs.Input

object Dependencies {
  /**
    * Directories of modules in the root of the repo have the same names as their artifacts, and sources or builds of artifacts
    * with the `-wasm` suffix are in `wasm` directories of them.
    */
  def check(organization: String, name: String): Unit =
    if (organization == "com.github.plokhotnyuk.jsoniter-scala" && !Files.isDirectory(Path.of(name.stripSuffix("-wasm")))) {
      throw new IllegalArgumentException(s"Unknown module: $name")
    }
}

/**
  * Minimal replacement of the sbt syntax, to compile samples of build definitions by mdoc.
  */
object SbtSyntax {
  final case class Module(organization: String, name: String, version: String, configuration: String = "compile") {
    Dependencies.check(organization, name)

    def %(configuration: String): Module = copy(configuration = configuration)
  }

  final class ModuleName(organization: String, name: String) {
    def %(version: String): Module = Module(organization, name, version)
  }

  final class Setting

  object libraryDependencies {
    def +=(module: Module): Setting = new Setting

    def ++=(modules: Seq[Module]): Setting = new Setting
  }

  final case class ExclusionRule(organization: String, name: String) {
    Dependencies.check(organization, name.replaceFirst("_sjs1_.*", ""))
  }

  object excludeDependencies {
    def ++=(rules: Seq[ExclusionRule]): Setting = new Setting
  }

  object scalaBinaryVersion {
    val value: String = "3"
  }

  final class Repository

  object Resolver {
    val sonatypeCentralSnapshots: Repository = new Repository
  }

  object resolvers {
    def +=(repository: Repository): Setting = new Setting
  }

  // Keys of `sbt-assembly` for the manifest of an uber JAR
  object assembly {
    def /(key: packageOptions.type): packageOptions.type = key
  }

  object packageOptions {
    def +=(option: Package.ManifestAttributes): Setting = new Setting
  }

  object Package {
    final case class ManifestAttributes(attributes: (String, String)*)
  }

  enum Platform {
    case JVMPlatform, JSPlatform, NativePlatform
  }

  export Platform._

  final class Project {
    def settings(settings: Setting*): Project = this
  }

  def crossProject(platforms: Platform*): Project = new Project

  extension (organization: String) {
    def %%(name: String): ModuleName = new ModuleName(organization, name)

    def %%%(name: String): ModuleName = new ModuleName(organization, name)
  }
}

/**
  * Checks directives of Scala CLI in `scala mdoc:directives` snippets, because they are only comments for the compiler.
  */
final class DirectivesModifier extends StringModifier {
  private val dependency = "//> using (?:dep|compileOnly\\.dep) ([^: ]+)::([^: ]+)::([^: ]+)".r
  private val repository = "//> using repository https://central.sonatype.com/repository/maven-snapshots".r
  private val version = "//> using scala 3".r

  val name: String = "directives"

  def process(info: String, code: Input, reporter: Reporter): String = {
    code.text.linesIterator.foreach {
      case dependency(organization, name, _) =>
        try Dependencies.check(organization, name)
        catch {
          case ex: IllegalArgumentException => reporter.error(ex.getMessage)
        }
      case repository() | version() =>
      case line => reporter.error(s"Unknown directive: $line")
    }
    s"```scala\n${code.text.stripTrailing}\n```"
  }
}
