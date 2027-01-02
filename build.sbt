import com.jsuereth.sbtpgp.PgpKeys
import com.typesafe.tools.mima.core.*
import org.scalajs.jsenv.{Input, JSComRun, JSEnv, JSRun, RunConfig}
import org.scalajs.jsenv.nodejs.NodeJSEnv
import org.scalajs.linker.interface.{CheckedBehavior, ESVersion}
import sbt.*
import scala.scalanative.build.*
import scala.sys.process.*
import scalajsbundler.JSDOMNodeJSEnv

lazy val oldVersion = "git describe --abbrev=0".!!.trim.replaceAll("^v", "")

lazy val commonSettings = Seq(
  organization := "com.github.plokhotnyuk.jsoniter-scala",
  organizationHomepage := Some(url("https://github.com/plokhotnyuk")),
  homepage := Some(url("https://github.com/plokhotnyuk/jsoniter-scala")),
  licenses := Seq(("MIT License", url("https://opensource.org/licenses/mit-license.html"))),
  startYear := Some(2017),
  headerLicense := Some(HeaderLicense.MIT("2017-2026", "Andriy Plokhotnyuk, and respective contributors")),
  developers := List(
    Developer(
      id = "plokhotnyuk",
      name = "Andriy Plokhotnyuk",
      email = "plokhotnyuk@gmail.com",
      url = url("https://twitter.com/aplokhotnyuk")
    )
  ),
  scalaVersion := "2.13.18",
  scalacOptions ++= Seq(
    "-deprecation",
    "-encoding", "UTF-8",
    "-feature",
    "-unchecked",
    "-Xmacro-settings:" + sys.props.getOrElse("macro.settings", "none")
  ) ++ (CrossVersion.partialVersion(scalaVersion.value) match {
    case Some((2, 12)) => Seq(
      "-language:higherKinds",
      "-opt:l:method",
      "-release:11"
    )
    case Some((2, 13)) => Seq(
      "-opt:l:method",
      "-release:11"
    )
    case _ => Seq(
      "-explain",
      "-Xcheck-macros",
      "-Wconf:msg=Ignoring [this] qualifier.:s",
      "-Wconf:msg=Implicit parameters should be provided with a `using` clause:s",
    ) ++ {
      if (scalaVersion.value == "3.3.9") Seq(
        "-java-output-version", "11",
        "-Yfuture-lazy-vals",
      ) else Seq()
    }
  }),
  javacOptions ++= Seq("--release", "11"),
  compileOrder := CompileOrder.JavaThenScala,
  libraryDependencies ++= Seq(
    "org.scalatest" %%% "scalatest" % "3.2.20" % Test
  ),
  Test / testOptions += Tests.Argument("-oDF"),
  sonatypeProfileName := "com.github.plokhotnyuk",
  versionScheme := Some("early-semver"),
  Compile / doc / scalacOptions ++= (CrossVersion.partialVersion(scalaVersion.value) match {
    case Some((2, 13)) => Seq("-jdk-api-doc-base", "https://docs.oracle.com/en/java/javase/11/docs/api")
    case _ => Seq()
  }),
  publishTo := {
    if (isSnapshot.value) Some(Resolver.sonatypeCentralSnapshots)
    else localStaging.value
  },
  publishMavenStyle := true,
  pomIncludeRepository := { _ => false },
  scmInfo := Some(
    ScmInfo(
      url("https://github.com/plokhotnyuk/jsoniter-scala"),
      "scm:git@github.com:plokhotnyuk/jsoniter-scala.git"
    )
  ),
  resolvers += "Apache Snapshots" at "https://repository.apache.org/snapshots/"
)

lazy val jsSettings = Seq(
  scalacOptions ++= {
    val localSourcesPath = (LocalRootProject / baseDirectory).value.toURI
    val remoteSourcesPath = s"https://raw.githubusercontent.com/plokhotnyuk/jsoniter-scala/${git.gitHeadCommit.value.get}/"
    CrossVersion.partialVersion(scalaVersion.value) match {
      case Some((2, _)) => Seq(
        s"-P:scalajs:mapSourceURI:$localSourcesPath->$remoteSourcesPath",
        "-P:scalajs:genStaticForwardersForNonTopLevelObjects"
      )
      case _ => Seq(
        s"-scalajs-mapSourceURI:$localSourcesPath->$remoteSourcesPath",
        "-scalajs-genStaticForwardersForNonTopLevelObjects"
      )
    }
  },
  libraryDependencies ++= Seq(
    "io.github.cquiroz" %%% "scala-java-time-tzdb" % "2.7.0" % Test
  ),
  scalaJSLinkerConfig ~= {
    _.withSemantics({
      _.optimized
        .withProductionMode(true)
        .withAsInstanceOfs(CheckedBehavior.Unchecked)
        .withStringIndexOutOfBounds(CheckedBehavior.Unchecked)
        .withArrayIndexOutOfBounds(CheckedBehavior.Unchecked)
        .withArrayStores(CheckedBehavior.Unchecked)
        .withNegativeArraySizes(CheckedBehavior.Unchecked)
        .withNullPointers(CheckedBehavior.Unchecked)
    }).withClosureCompiler(true)
      .withESFeatures(_.withESVersion(ESVersion.ES2021))
      .withModuleKind(ModuleKind.CommonJSModule)
  },
  coverageEnabled := false // FIXME: Unexpected crash of scalac
)

// Modules with own sources for Wasm have the same names of classes as ones for JS, so only one of them can be used at once
lazy val wasmSettings = jsSettings ++ Seq(
  scalaJSLinkerConfig ~= {
    _.withClosureCompiler(false)
      .withModuleKind(ModuleKind.ESModule)
      .withESFeatures(_.withESVersion(ESVersion.ES2022).withUseWebAssembly(true))
  },
  jsEnv := new NodeJSEnv(NodeJSEnv.Config() // requires Node.js 22 or later, use the `NODE_WASM` environment variable to set its path
    .withExecutable(sys.env.getOrElse("NODE_WASM", "node"))
    .withArgs(List("--experimental-wasm-exnref", "--experimental-wasm-imported-strings"))),
  excludeDependencies ++= { // other libraries can depend on modules for JS
    val suffix = s"_sjs1_${scalaBinaryVersion.value}"
    Seq("core", "decimal64", "macros", "circe").map(x => ExclusionRule(organization.value, s"jsoniter-scala-$x$suffix"))
  },
  mimaPreviousArtifacts := Set() // FIXME: Remove after the first release of modules for Wasm
)

// Adds shared sources and tests for JS, as `crossProject` does for other platforms
def wasmSources(module: String, hasOwnSources: Boolean): Seq[Setting[_]] = {
  def sourceDirs(config: String, platforms: String*) = Def.setting {
    val suffixes = Seq("scala", s"scala-${scalaBinaryVersion.value}") ++ (CrossVersion.partialVersion(scalaVersion.value) match {
      case Some((2, _)) => Seq("scala-2")
      case _ => Seq()
    })
    platforms.flatMap { platform =>
      suffixes.map(x => (LocalRootProject / baseDirectory).value / module / platform / "src" / config / x)
    }
  }

  Seq(
    Compile / unmanagedSourceDirectories ++= {
      if (hasOwnSources) sourceDirs("main", "shared").value
      else sourceDirs("main", "shared", "js", "js-jvm", "js-native").value
    },
    Test / unmanagedSourceDirectories ++= sourceDirs("test", "shared", "js", "js-jvm", "js-native").value
  )
}

lazy val nativeSettings = Seq(
  scalacOptions ++= Seq("-P:scalanative:genStaticForwardersForNonTopLevelObjects"),
  scalacOptions -= "-Yfuture-lazy-vals",
  libraryDependencies ++= Seq(
    "io.github.cquiroz" %%% "scala-java-time-tzdb" % "2.7.0" % Test
  ),
  libraryDependencySchemes ++= Seq(
    "org.scala-native" %% "test-interface_native0.5" % VersionScheme.Always
  ),
  nativeConfig ~= {
    _.withMode(Mode.debug) // Release modes slow down compilation more than they speed up tests, except modules that override it
      .withLTO(LTO.none)
  },
  coverageEnabled := false // FIXME: Unexpected linking error
)

lazy val noPublishSettings = Seq(
  publish / skip := true,
  mimaPreviousArtifacts := Set(),
  Compile / doc / sources := Seq()
)

lazy val publishSettings = Seq(
  packageOptions += Package.ManifestAttributes("Automatic-Module-Name" ->
    moduleName.value.replace("jsoniter-scala", "com.github.plokhotnyuk.jsoniter_scala").replace('-', '.')),
  mimaCheckDirection := {
    def isPatch: Boolean = {
      val Array(newMajor, newMinor, _) = version.value.split('.')
      val Array(oldMajor, oldMinor, _) = oldVersion.split('.')
      newMajor == oldMajor && newMinor == oldMinor
    }

    if (isPatch) "both"
    else "backward"
  },
  mimaPreviousArtifacts := {
    def isCheckingRequired: Boolean = {
      val Array(newMajor, _, _) = version.value.split('.')
      val Array(oldMajor, _, _) = oldVersion.split('.')
      newMajor == oldMajor
    }

    if (isCheckingRequired) Set(organization.value %%% moduleName.value % oldVersion)
    else Set()
  },
  mimaReportSignatureProblems := true,
  mimaBinaryIssueFilters := Seq(
    ProblemFilters.exclude[IncompatibleMethTypeProblem]("com.github.plokhotnyuk.jsoniter_scala.core.JsonReader.readNumber(scala.math.BigDecimal,java.math.MathContext,Int,Int)java.lang.Number")
  )
)

lazy val `jsoniter-scala` = project.in(file("."))
  .settings(commonSettings)
  .settings(noPublishSettings)
  .aggregate(
    `jsoniter-scala-coreJVM`,
    `jsoniter-scala-coreJS`,
    `jsoniter-scala-coreWASM`,
    `jsoniter-scala-coreNative`,
    `jsoniter-scala-decimal64JVM`,
    `jsoniter-scala-decimal64JS`,
    `jsoniter-scala-decimal64WASM`,
    `jsoniter-scala-decimal64Native`,
    `jsoniter-scala-optJVM`,
    `jsoniter-scala-optJS`,
    `jsoniter-scala-optNative`,
    `jsoniter-scala-circeJVM`,
    `jsoniter-scala-circeJS`,
    `jsoniter-scala-circeWASM`,
    `jsoniter-scala-circeNative`,
    `jsoniter-scala-macrosJVM`,
    `jsoniter-scala-macrosJS`,
    `jsoniter-scala-macrosWASM`,
    `jsoniter-scala-macrosNative`,
    `jsoniter-scala-next-testsJVM`,
    `jsoniter-scala-next-testsJS`,
    `jsoniter-scala-next-testsNative`,
    `jsoniter-scala-benchmarkJVM`,
    `jsoniter-scala-benchmarkJS`
  )

lazy val coreSettings = Seq(
  crossScalaVersions := Seq("3.3.9", "2.13.18", "2.12.21"),
  scalacOptions ++= (CrossVersion.partialVersion(scalaVersion.value) match {
    case Some((2, _)) => Seq()
    case _ => Seq(
      "-source:3.3"
    )
  }),
  libraryDependencies ++= Seq(
    "org.scala-lang.modules" %%% "scala-collection-compat" % "2.14.0" % Test,
    "org.scalatestplus" %%% "scalacheck-1-19" % "3.2.20.0" % Test
  )
)

lazy val `jsoniter-scala-core` = crossProject(JVMPlatform, JSPlatform, NativePlatform)
  .crossType(CrossType.Full)
  .settings(commonSettings)
  .settings(publishSettings)
  .settings(coreSettings)

// Compiles classes that replace ones with the same names on JDK 18+, see `java-18` directories
lazy val Java18 = config("java18").hide

lazy val java18Settings = inConfig(Java18)(Defaults.configSettings ++ Seq(
  unmanagedSourceDirectories := Seq(baseDirectory.value / "src" / "main" / "java-18"),
  unmanagedResourceDirectories := Nil,
  // JDK 17 has no `Math.unsignedMultiplyHigh`, so its declaration is taken from a stub that isn't compatible with `--release`
  javacOptions := Seq("-source", "11", "-target", "11", "-Xlint:-options", "-implicit:none", "--patch-module",
    s"java.base=${(LocalRootProject / baseDirectory).value / "jsoniter-scala-core" / "jvm" / "src" / "main" / "java-18-stubs"}")
)) ++ headerSettings(Java18) ++ Seq(
  packageOptions += Package.ManifestAttributes("Multi-Release" -> "true"),
  Compile / packageBin / mappings ++= {
    val _ = (Java18 / compile).value
    val classDir = (Java18 / classDirectory).value
    (classDir ** "*.class").get.map(f => f -> s"META-INF/versions/18/${IO.relativize(classDir, f).get}")
  },
  Compile / packageSrc / mappings ++= {
    val sourceDir = baseDirectory.value / "src" / "main" / "java-18"
    (sourceDir ** "*.java").get.map(f => f -> s"META-INF/versions/18/${IO.relativize(sourceDir, f).get}")
  },
  exportJars := true // classes for other JDK versions are loaded only from JARs, so use it for tests and benchmarks too
)

lazy val `jsoniter-scala-coreJVM` = `jsoniter-scala-core`.jvm
  .configs(Java18)
  .settings(java18Settings)

lazy val `jsoniter-scala-coreJS` = `jsoniter-scala-core`.js
  .settings(jsSettings)
  .settings(
    libraryDependencies ++= Seq(
      "io.github.cquiroz" %%% "scala-java-time" % "2.7.0"
    )
  )

lazy val `jsoniter-scala-coreWASM` = project.in(file("jsoniter-scala-core/wasm"))
  .enablePlugins(ScalaJSPlugin)
  .settings(commonSettings)
  .settings(publishSettings)
  .settings(coreSettings)
  .settings(wasmSettings)
  .settings(wasmSources("jsoniter-scala-core", hasOwnSources = true))
  .settings(
    name := "jsoniter-scala-core-wasm",
    libraryDependencies ++= Seq(
      "io.github.cquiroz" %%% "scala-java-time" % "2.7.0"
    )
  )

lazy val `jsoniter-scala-coreNative` = `jsoniter-scala-core`.native
  .settings(nativeSettings)
  .settings(
    Test / nativeConfig ~= {
      _.withMode(Mode.releaseFast) // tests are up to 6x faster than with `Mode.debug`, that covers slower compilation
    },
    libraryDependencies ++= Seq(
      "io.github.cquiroz" %%% "scala-java-time" % "2.7.0"
    )
  )

lazy val decimal64Settings = Seq(
  crossScalaVersions := Seq("3.3.9", "2.13.18", "2.12.21"),
  scalacOptions ++= (CrossVersion.partialVersion(scalaVersion.value) match {
    case Some((2, _)) => Seq()
    case _ => Seq(
      "-source:3.3"
    )
  }),
  publish / skip := scalaVersion.value.startsWith("2."),
  PgpKeys.publishSigned / skip := (publish / skip).value,
  mimaPreviousArtifacts := {
    if (scalaVersion.value.startsWith("2.") || oldVersion == "2.45.0") Set() // wasn't published for 2.45.0
    else mimaPreviousArtifacts.value
  },
  libraryDependencies ++= Seq(
    "org.scalatestplus" %%% "scalacheck-1-19" % "3.2.20.0" % Test
  )
)

// Has sources for Scala 3 only, it's an empty and unpublished module for Scala 2 to be a dependency of `jsoniter-scala-macros`
lazy val `jsoniter-scala-decimal64` = crossProject(JVMPlatform, JSPlatform, NativePlatform)
  .crossType(CrossType.Full)
  .dependsOn(`jsoniter-scala-opt`, `jsoniter-scala-core` % Test)
  .settings(commonSettings)
  .settings(publishSettings)
  .settings(decimal64Settings)

lazy val `jsoniter-scala-decimal64JVM` = `jsoniter-scala-decimal64`.jvm
  .configs(Java18)
  .settings(java18Settings)
  .settings(
    Test / fork := true // tests of formatting change the default locale, that should not affect tests of other modules
  )

lazy val `jsoniter-scala-decimal64JS` = `jsoniter-scala-decimal64`.js
  .settings(jsSettings)

lazy val `jsoniter-scala-decimal64WASM` = project.in(file("jsoniter-scala-decimal64/wasm"))
  .enablePlugins(ScalaJSPlugin)
  .dependsOn(`jsoniter-scala-optJS`, `jsoniter-scala-coreWASM` % Test)
  .settings(commonSettings)
  .settings(publishSettings)
  .settings(decimal64Settings)
  .settings(wasmSettings)
  .settings(wasmSources("jsoniter-scala-decimal64", hasOwnSources = true))
  .settings(
    name := "jsoniter-scala-decimal64-wasm"
  )

lazy val `jsoniter-scala-decimal64Native` = `jsoniter-scala-decimal64`.native
  .settings(nativeSettings)
  .settings(
    Test / nativeConfig ~= {
      _.withMode(Mode.releaseFast) // generative tests are up to 7x faster than with `Mode.debug`, that covers slower compilation
    }
  )

// Has sources for Scala 3 only, it's an empty and unpublished module for Scala 2 to be a dependency of `jsoniter-scala-macros`
lazy val `jsoniter-scala-opt` = crossProject(JVMPlatform, JSPlatform, NativePlatform)
  .crossType(CrossType.Full)
  .settings(commonSettings)
  .settings(publishSettings)
  .settings(
    crossScalaVersions := Seq("3.3.9", "2.13.18", "2.12.21"),
    scalacOptions ++= (CrossVersion.partialVersion(scalaVersion.value) match {
      case Some((2, _)) => Seq()
      case _ => Seq(
        "-source:3.3"
      )
    }),
    publish / skip := scalaVersion.value.startsWith("2."),
    PgpKeys.publishSigned / skip := (publish / skip).value,
    mimaPreviousArtifacts := {
      if (scalaVersion.value.startsWith("2.") || oldVersion == "2.45.0") Set() // wasn't published for 2.45.0
      else mimaPreviousArtifacts.value
    }
  )

lazy val `jsoniter-scala-optJVM` = `jsoniter-scala-opt`.jvm

lazy val `jsoniter-scala-optJS` = `jsoniter-scala-opt`.js
  .settings(jsSettings)

lazy val `jsoniter-scala-optNative` = `jsoniter-scala-opt`.native
  .settings(nativeSettings)

lazy val macrosSettings = Seq(
  projectDependencies := { // `jsoniter-scala-decimal64` and `jsoniter-scala-opt` are published for Scala 3 only
    val dependencies = projectDependencies.value
    if (scalaVersion.value.startsWith("2.")) {
      dependencies.filterNot(x => x.name.startsWith("jsoniter-scala-decimal64") || x.name == "jsoniter-scala-opt")
    }
    else dependencies
  },
  crossScalaVersions := Seq("3.3.9", "2.13.18", "2.12.21"),
  scalacOptions ++= (CrossVersion.partialVersion(scalaVersion.value) match {
    case Some((2, _)) => Seq()
    case _ => Seq(
      "-source:3.3",
      "-Ydebug"
    )
  }),
  libraryDependencies ++= (CrossVersion.partialVersion(scalaVersion.value) match {
    case Some((2, _)) => Seq(
      "org.scala-lang" % "scala-reflect" % scalaVersion.value,
      "com.beachape" %%% "enumeratum" % "1.9.9" % Test
    )
    case _ => Seq()
  }) ++ Seq(
    "dev.zio" %%% "zio" % "2.2.0" % Test,
    "io.circe" %%% "circe-generic" % "0.14.17" % Test,
    "io.circe" %%% "circe-parser" % "0.14.17" % Test,
    "com.epam.deltix" % "dfp" % "1.0.10" % Test,
    "org.scala-lang.modules" %%% "scala-collection-compat" % "2.14.0" % Test
  )
)

lazy val `jsoniter-scala-macros` = crossProject(JVMPlatform, JSPlatform, NativePlatform)
  .crossType(CrossType.Full)
  .dependsOn(`jsoniter-scala-core`, `jsoniter-scala-decimal64`, `jsoniter-scala-opt`)
  .settings(commonSettings)
  .settings(publishSettings)
  .settings(macrosSettings)

lazy val `jsoniter-scala-macrosJVM` = `jsoniter-scala-macros`.jvm
  .settings(
    libraryDependencies ++= (CrossVersion.partialVersion(scalaVersion.value) match {
      case Some((2, _)) => Seq(
        "org.scala-lang" % "scala-compiler" % scalaVersion.value % Test
      )
      case _ => Seq(
        "org.scala-lang" %% "scala3-compiler" % scalaVersion.value % Test
      )
    })
  )

lazy val `jsoniter-scala-macrosJS` = `jsoniter-scala-macros`.js
  .settings(jsSettings)

lazy val `jsoniter-scala-macrosWASM` = project.in(file("jsoniter-scala-macros/wasm"))
  .enablePlugins(ScalaJSPlugin)
  .dependsOn(`jsoniter-scala-coreWASM`, `jsoniter-scala-decimal64WASM`, `jsoniter-scala-optJS`)
  .settings(commonSettings)
  .settings(publishSettings)
  .settings(macrosSettings)
  .settings(wasmSettings)
  .settings(wasmSources("jsoniter-scala-macros", hasOwnSources = false))
  .settings(
    name := "jsoniter-scala-macros-wasm",
    Test / unmanagedSourceDirectories -= // has own `TestUtils`
      (LocalRootProject / baseDirectory).value / "jsoniter-scala-macros" / "js" / "src" / "test" / "scala"
  )

lazy val `jsoniter-scala-macrosNative` = `jsoniter-scala-macros`.native
  .settings(nativeSettings)

lazy val `jsoniter-scala-next-tests` = crossProject(JVMPlatform, JSPlatform, NativePlatform)
  .crossType(CrossType.Full)
  .dependsOn(`jsoniter-scala-macros` % "compile->compile;test->test")
  .settings(commonSettings)
  .settings(noPublishSettings)
  .settings(
    crossScalaVersions := Seq("3.10.1"),
    Test / unmanagedSourceDirectories ++= (CrossVersion.partialVersion(scalaVersion.value) match {
      case Some((2, _)) => Seq()
      case _ => Seq( // the same tests are also compiled with explicit nulls
        (LocalRootProject / baseDirectory).value / "jsoniter-scala-opt" / "shared" / "src" / "test" / "scala-3"
      )
    }),
    Test / unmanagedSources ++= (CrossVersion.partialVersion(scalaVersion.value) match {
      case Some((2, _)) => Seq()
      case _ => ((LocalRootProject / baseDirectory).value / "jsoniter-scala-decimal64" / "shared" / "src" / "test" / "scala-3" ** "Decimal64OptSpec.scala").get
    }),
    scalacOptions ++= (CrossVersion.partialVersion(scalaVersion.value) match {
      case Some((2, _)) => Seq()
      case _ => Seq(
        "-Yexplicit-nulls"
      )
    }),
    libraryDependencies ++= Seq(
      "org.scalatestplus" %%% "scalacheck-1-19" % "3.2.20.0" % Test
    )
  )

lazy val `jsoniter-scala-next-testsJVM` = `jsoniter-scala-next-tests`.jvm

lazy val `jsoniter-scala-next-testsJS` = `jsoniter-scala-next-tests`.js
  .settings(jsSettings)

lazy val `jsoniter-scala-next-testsNative` = `jsoniter-scala-next-tests`.native
  .settings(nativeSettings)

lazy val circeSettings = Seq(
  crossScalaVersions := Seq("3.3.9", "2.13.18", "2.12.21"),
  scalacOptions ++= (CrossVersion.partialVersion(scalaVersion.value) match {
    case Some((2, _)) => Seq()
    case _ => Seq(
      "-source:3.3"
    )
  }),
  libraryDependencies ++= Seq(
    "io.circe" %%% "circe-core" % "0.14.17",
    "io.circe" %%% "circe-parser" % "0.14.17" % Test,
    "org.scalatestplus" %%% "scalacheck-1-19" % "3.2.20.0" % Test
  )
)

lazy val `jsoniter-scala-circe` = crossProject(JVMPlatform, JSPlatform, NativePlatform)
  .crossType(CrossType.Full)
  .dependsOn(`jsoniter-scala-core`)
  .settings(commonSettings)
  .settings(publishSettings)
  .settings(circeSettings)

lazy val `jsoniter-scala-circeJVM` = `jsoniter-scala-circe`.jvm

lazy val `jsoniter-scala-circeJS` = `jsoniter-scala-circe`.js
  .settings(jsSettings)

lazy val `jsoniter-scala-circeWASM` = project.in(file("jsoniter-scala-circe/wasm"))
  .enablePlugins(ScalaJSPlugin)
  .dependsOn(`jsoniter-scala-coreWASM`)
  .settings(commonSettings)
  .settings(publishSettings)
  .settings(circeSettings)
  .settings(wasmSettings)
  .settings(wasmSources("jsoniter-scala-circe", hasOwnSources = false))
  .settings(
    name := "jsoniter-scala-circe-wasm"
  )

lazy val `jsoniter-scala-circeNative` = `jsoniter-scala-circe`.native
  .settings(nativeSettings)

lazy val makeSite = taskKey[File]("Runs snippets of the site by mdoc and generates its HTML pages")

// Isn't aggregated by the root project, use `sbt ++3.9.0! jsoniter-scala-docs/makeSite` to build the site
lazy val `jsoniter-scala-docs` = project
  .dependsOn(`jsoniter-scala-macrosJVM`, `jsoniter-scala-circeJVM`)
  .enablePlugins(MdocPlugin)
  .settings(commonSettings)
  .settings(noPublishSettings)
  .settings(
    crossScalaVersions := Seq("3.9.0"),
    scalacOptions --= Seq("-explain", "-Xcheck-macros"), // keep compilation errors in docs the same as users see
    libraryDependencies ++= Seq(
      "io.github.iltotore" %% "iron-jsoniter" % "3.4.1", // for a sample in known issues
      // for the comparison of features, use the same versions as in benchmarks
      "co.fs2" %% "fs2-io" % "3.12.2" % Test,
      "com.disneystreaming.smithy4s" %% "smithy4s-json" % "0.19.14",
      "com.evolutiongaming" %% "play-json-jsoniter" % "0.10.3" intransitive(),
      "com.lihaoyi" %% "upickle" % "4.4.3",
      "com.lihaoyi" %% "upickle-implicits-named-tuples" % "4.4.3",
      "com.rallyhealth" %% "weepickle-v1" % "1.9.1",
      "dev.zio" %% "zio-blocks-schema" % "0.0.56",
      "dev.zio" %% "zio-json" % "1.1.3",
      "dev.zio" %% "zio-schema-derivation" % "1.9.2",
      "dev.zio" %% "zio-schema-json" % "1.9.2",
      "io.bullet" %% "borer-derivation" % "1.19.0",
      "io.circe" %% "circe-fs2" % "0.14.1" % Test,
      "io.circe" %% "circe-generic" % "0.14.17",
      "io.circe" %% "circe-jawn" % "0.14.17",
      "io.github.json4s" %% "json4s-jackson" % "4.1.1",
      "io.github.json4s" %% "json4s-native" % "4.1.1",
      "io.spray" %% "spray-json" % "1.3.6",
      "org.apache.fory" %% "fory-json-scala" % "1.7.8",
      "org.playframework" %% "play-json" % "3.0.6",
      "tools.jackson.module" %% "jackson-module-scala" % "3.3.1"
    ),
    Test / fork := true, // allows to start other JVMs with the same class path
    Test / javaOptions += "-Xss4m", // the default size is 1 MB or 2 MB for different platforms, that isn't enough for some libraries
    mdocIn := baseDirectory.value / "site",
    mdocVariables := Map("VERSION" -> version.value, "RELEASE" -> oldVersion),
    mdocExtraArguments := Seq("--check-link-hygiene"),
    makeSite / target := target.value / "site",
    makeSite := Def.taskDyn {
      val siteDir = (makeSite / target).value
      val apiDirs = Def.task(Seq(
        "core" -> (`jsoniter-scala-coreJVM` / Compile / doc).value,
        "macros" -> (`jsoniter-scala-macrosJVM` / Compile / doc).value,
        "decimal64" -> (`jsoniter-scala-decimal64JVM` / Compile / doc).value,
        "opt" -> (`jsoniter-scala-optJVM` / Compile / doc).value,
        "circe" -> (`jsoniter-scala-circeJVM` / Compile / doc).value
      ))
      Def.sequential(
        mdoc.toTask(""),
        (Compile / runMain).toTask(s" com.github.plokhotnyuk.jsoniter_scala.docs.SiteGenerator ${mdocOut.value} $siteDir ${mdocIn.value} README.md"),
        Def.task {
          IO.delete(siteDir / "api") // to not keep pages of removed classes
          apiDirs.value.foreach { case (name, dir) =>
            val apiDir = siteDir / "api" / name
            IO.copyDirectory(dir, apiDir)
            // Scaladoc calls jQuery to open links, but doesn't include it
            val script = apiDir / "scripts" / "ux.js"
            val code = IO.read(script)
            val call = "$.get(href, function (data) {"
            if (!code.contains(call)) sys.error(s"No `$call` in $script, check if links work without the replacement")
            IO.write(script, code.replace(call, "fetch(href).then(r => r.text()).then(function (data) {"))
            // Scaladoc stores the theme of the system, and then doesn't follow its changes. Store only the selected theme that
            // differs from it, and share it with pages of the site, see `site.js`
            val themeScript = apiDir / "scripts" / "theme.js"
            val themeCode = IO.read(themeScript)
            val newThemeCode = Seq(
              "  toggleDarkTheme(initiallyDark);" ->
                """  function showTheme() {
                  |    const stored = supportsLocalStorage ? localStorage.getItem(settingKey) : null;
                  |    currentlyDark = stored === null ? colorSchemePrefMql.matches : stored === "true";
                  |    document.documentElement.classList.toggle("theme-dark", currentlyDark);
                  |  }
                  |  showTheme();
                  |  window.addEventListener("storage", showTheme);
                  |  window.addEventListener("pageshow", showTheme);""".stripMargin,
              "supportsLocalStorage && localStorage.setItem(settingKey, isDark);" ->
                """if (supportsLocalStorage) {
                  |      if (isDark === colorSchemePrefMql.matches) localStorage.removeItem(settingKey);
                  |      else localStorage.setItem(settingKey, isDark);
                  |    }""".stripMargin,
              "toggleDarkTheme(preferDark);" -> "showTheme();"
            ).foldLeft(themeCode) { case (code, (from, to)) =>
              if (!code.contains(from)) sys.error(s"No `$from` in $themeScript, check if dark mode works")
              code.replace(from, to)
            }
            IO.write(themeScript, newThemeCode)
            // Browsers show a white page until the theme and styles are loaded, so add the theme and its backgrounds to pages
            val themeTag = "<script type=\"text/javascript\" src=\"[^\"]*scripts/theme\\.js\"></script>".r
            val themeStyle = "<style>:root{color-scheme:light;background:#fcfcfc}:root.theme-dark{color-scheme:dark;background:#1c1c1c}" +
              ":root.in-site #theme-toggle{display:none}</style>" // the site has own button
            // Shows the frame on pages of the site, see `.scaladoc` in `style.css`. Access to it is denied for local files
            val showFrame = ";try { if (frameElement) { frameElement.classList.add(\"ready\"); document.documentElement.classList.add(\"in-site\") } } catch (e) {}"
            val inlinedTheme = s"""<meta name="color-scheme" content="light dark">$themeStyle<script>$newThemeCode$showFrame</script>"""
            (apiDir ** "*.html").get.foreach { page =>
              val html = IO.read(page)
              if (themeTag.findAllIn(html).size != 1) sys.error(s"No script of the theme in $page, check if it blinks in dark mode")
              IO.write(page, themeTag.replaceAllIn(html, java.util.regex.Matcher.quoteReplacement(inlinedTheme)))
            }
            // Names and signatures for the search of the site
            val data = IO.read(apiDir / "scripts" / "searchData.js").stripPrefix("pages = ").trim.stripSuffix(";")
            if (!data.startsWith("[{")) sys.error(s"Unexpected format of data for the search in $apiDir")
            IO.append(siteDir / "assets" / "search.js", s"(window.apiIndex ||= {}).$name = $data;\n")
          }
        },
        (Compile / runMain).toTask(s" com.github.plokhotnyuk.jsoniter_scala.docs.SiteChecker $siteDir"),
        Def.task(siteDir)
      )
    }.value
  )

lazy val benchmarkSettings = Seq(
  crossScalaVersions := Seq("3.9.0", "2.13.18"),
  scalacOptions ++= (CrossVersion.partialVersion(scalaVersion.value) match {
    case Some((2, _)) => Seq(
      "-Wopt",
      "-opt:l:inline",
      "-opt-inline-from:**:!java.**"
    )
    case _ => Seq(
      "-opt",
      "-opt-inline:**,!java.**",
      "-source:3.3",
      "-Xmax-inlines:100",
      "-preview"
    )
  }),
  //evictionErrorLevel := Level.Warn,
  libraryDependencies ++= Seq(
    "com.disneystreaming.smithy4s" %%% "smithy4s-json" % "0.19.14",
    "dev.zio" %%% "zio-json" % "1.1.3",
    "dev.zio" %%% "zio-schema-json" % "1.9.2",
    "io.circe" %%% "circe-generic" % "0.14.17",
    "io.circe" %%% "circe-jawn" % "0.14.17",
    "com.lihaoyi" %%% "upickle" % "4.4.3",
    "com.rallyhealth" %% "weepickle-v1" % "1.9.1",
    "io.spray" %% "spray-json" % "1.3.6",
    "io.github.json4s" %% "json4s-ext" % "4.1.1",
    "io.github.json4s" %% "json4s-jackson" % "4.1.1",
    "io.github.json4s" %% "json4s-native" % "4.1.1",
    "tools.jackson.module" %% "jackson-module-scala" % "3.3.1",
    "org.apache.fory" %% "fory-json-scala" % "1.7.8",
    "org.scalatestplus" %%% "scalacheck-1-19" % "3.2.20.0" % Test
  ) ++ (crossProjectPlatform.value match {
    case NativePlatform => Seq( // FIXME: No Scala Native artifacts for latest versions of play-json, play-json-jsoniter and zio-blocks-schema
      "com.evolutiongaming" %% "play-json-jsoniter" % "0.10.3" intransitive(),
      "org.playframework" %%% "play-json" % "3.1.0-M10",
      "dev.zio" %% "zio-blocks-schema" % "0.0.56",
      "io.github.wojciechmazur" %%% "microbench" % "1.0.1"
    )
    case _ => Seq(
      "com.evolutiongaming" %%% "play-json-jsoniter" % "0.10.3" intransitive(),
      "org.playframework" %%% "play-json" % "3.0.6",
      "dev.zio" %%% "zio-blocks-schema" % "0.0.56",
      "org.openjdk.jmh" % "jmh-core" % "1.37",
      "org.openjdk.jmh" % "jmh-generator-asm" % "1.37",
      "org.openjdk.jmh" % "jmh-generator-bytecode" % "1.37",
      "org.openjdk.jmh" % "jmh-generator-reflection" % "1.37"
    )
  }) ++ (CrossVersion.partialVersion(scalaVersion.value) match {
    case Some((2, _)) => Seq(
      "io.bullet" %%% "borer-derivation" % "1.8.0",
      "com.avsystem.commons" %%% "commons-core" % "2.33.0",
      "com.dslplatform" %% "dsl-json-scala" % "2.2.0"
    )
    case _ => Seq(
      "org.scala-lang" %% "scala3-staging" % scalaVersion.value, // required by `OpenRTBReading.json4sNative` and `OpenRTBReading.json4sNative` benchmarks for Scala 3
      "io.bullet" %%% "borer-derivation" % "1.19.0",
      "com.epam.deltix" % "dfp" % "1.0.10"
    ) ++ (crossProjectPlatform.value match { // FIXME: No Scala Native artifact for zio-blocks-maybe
      case NativePlatform => Seq("dev.zio" %% "zio-blocks-maybe" % "0.0.58")
      case _ => Seq("dev.zio" %%% "zio-blocks-maybe" % "0.0.58")
    })
  })
)

lazy val `jsoniter-scala-benchmark` = crossProject(JVMPlatform, JSPlatform, NativePlatform)
  .crossType(CrossType.Full)
  .dependsOn(`jsoniter-scala-macros`, `jsoniter-scala-circe`)
  .settings(commonSettings)
  .settings(noPublishSettings)
  .settings(benchmarkSettings)

lazy val `jsoniter-scala-benchmarkJVM` = `jsoniter-scala-benchmark`.jvm
  .enablePlugins(JmhPlugin)
  .settings(
    assembly / assemblyJarName := "benchmarks.jar",
    assembly / packageOptions += Package.ManifestAttributes("Multi-Release" -> "true"), // is used by DFP, Fory, and Jackson
    assembly / mainClass := Some("org.openjdk.jmh.Main"),
    assembly / fullClasspath := (Jmh / fullClasspath).value,
    ThisBuild / assemblyMergeStrategy := {
      case x if x.endsWith("module-info.class") || x.endsWith("LICENSE") => MergeStrategy.discard
      case x if x.contains("unroll") => MergeStrategy.last
      case PathList("deriving.conf") => MergeStrategy.concat
      case path => MergeStrategy.defaultMergeStrategy(path)
    }
  )

// Clang doesn't support `-march=native` for ARM, while `-mcpu=native` is supported there
lazy val nativeTargetCpuOption = sys.props("os.arch").toLowerCase match {
  case "aarch64" | "arm64" | "arm" => "-mcpu=native"
  case _ => "-march=native"
}

lazy val `jsoniter-scala-benchmarkNative` = `jsoniter-scala-benchmark`.native
  .settings(nativeSettings)
  .settings(
    crossScalaVersions := Seq("3.9.0"), // Scala MicroBench Harness supports Scala 3 only, use `sbt ++3.9.0!` to build
    scalacOptions -= "-Xcheck-macros", // FIXME: ScopeException in the `microbench.suite` macro of Scala MicroBench Harness 1.0.1
    Compile / nativeConfig ~= {
      _.withMode(Mode.releaseFull)
        .withLTO(LTO.thin)
        .withCompileOptions(_ :+ nativeTargetCpuOption)
        .withLinkingOptions(_ :+ nativeTargetCpuOption) // LTO code generation happens at linking, so it needs the target CPU too
    },
    Test / nativeConfig ~= {
      _.withMode(Mode.debug) // Fastest to compile and link for running tests
        .withLTO(LTO.none)
        .withCompileOptions(_.filterNot(_ == nativeTargetCpuOption))
        .withLinkingOptions(_.filterNot(_ == nativeTargetCpuOption))
    },
    Compile / mainClass := Some("com.github.plokhotnyuk.jsoniter_scala.benchmark.Main")
  )

lazy val assemblyJSBenchmarks = sys.props.get("assemblyJSBenchmarks").isDefined

lazy val `jsoniter-scala-benchmarkJS` = `jsoniter-scala-benchmark`.js
  .enablePlugins({
    if (assemblyJSBenchmarks) {
      Seq(
        JSDependenciesPlugin
      )
    } else {
      Seq(
        JSDependenciesPlugin,
        ScalaJSBundlerPlugin
      )
    }
  }*)
  .settings(jsSettings)
  .settings(
    libraryDependencies += "com.github.japgolly.scalajs-benchmark" %%% "benchmark" % "0.10.0",
    scalaJSUseMainModuleInitializer := true,
    Compile / mainClass := Some("com.github.plokhotnyuk.jsoniter_scala.benchmark.Main")
  )
  .settings({
    if (assemblyJSBenchmarks) {
      Seq(
        scalaJSLinkerConfig ~= {
          _.withModuleKind(ModuleKind.NoModule)
        },
        Test / test := {}
      )
    } else {
      Seq(
        Test / requireJsDomEnv := true,
        // FIXME: JSDOMNodeJSEnv of scalajs-bundler 0.21.1 rewrites the same file on each start, so Node.js can load it when
        //  it is empty, and then tests hang. Use own subdirectory for each start, `jsdom` is found in the parent directory
        Test / jsEnv := {
          val jsdomDir = installJsdom.value
          val starts = new java.util.concurrent.atomic.AtomicInteger

          def newEnv(): JSEnv =
            new JSDOMNodeJSEnv(JSDOMNodeJSEnv.Config(jsdomDir / s"start-${starts.incrementAndGet()}"))

          new JSEnv {
            val name: String = "Node.js with JSDOM"

            def start(input: Seq[Input], runConfig: RunConfig): JSRun = newEnv().start(input, runConfig)

            def startWithCom(input: Seq[Input], runConfig: RunConfig, onMessage: String => Unit): JSComRun =
              newEnv().startWithCom(input, runConfig, onMessage)
          }
        },
        installJsdom / version := "26.1.0",
        webpack / version := "5.113.0",
        webpackCliVersion := "4.10.0"
      )
    }
  }*)

// Isn't aggregated by the root project, use `sbt ++3.9.0 jsoniter-scala-benchmarkWASM/fullLinkJS` to build it
lazy val `jsoniter-scala-benchmarkWASM` = project.in(file("jsoniter-scala-benchmark/wasm"))
  .enablePlugins(ScalaJSPlugin)
  .dependsOn(`jsoniter-scala-macrosWASM`, `jsoniter-scala-circeWASM`)
  .settings(commonSettings)
  .settings(noPublishSettings)
  .settings(crossProjectPlatform := JSPlatform)
  .settings(benchmarkSettings)
  .settings(wasmSettings)
  .settings(wasmSources("jsoniter-scala-benchmark", hasOwnSources = false))
  .settings(
    libraryDependencies += "com.github.japgolly.scalajs-benchmark" %%% "benchmark" % "0.10.0",
    scalaJSUseMainModuleInitializer := true,
    Compile / mainClass := Some("com.github.plokhotnyuk.jsoniter_scala.benchmark.Main"),
    Test / test := {}
  )
