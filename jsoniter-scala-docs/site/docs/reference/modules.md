# Modules, platforms, and versions

Artifacts are published to Maven Central with the `com.github.plokhotnyuk.jsoniter-scala` group id. Packages have the
`com.github.plokhotnyuk.jsoniter_scala` prefix, followed by the last word of the module name, like `...core` or
`...macros`.

## Modules

| Module | Scala | What it provides |
|---|---|---|
| `jsoniter-scala-core` | 2.12, 2.13, 3 | [Parsing and serialization routines](routines.md), and [reader and writer](reader-and-writer.md) for custom codecs |
| `jsoniter-scala-macros` | 2.12, 2.13, 3 | [Derivation of codecs](make-methods.md) at compile time |
| `jsoniter-scala-circe` | 2.12, 2.13, 3 | [Faster parser, printer, and codecs](circe.md) for circe |
| `jsoniter-scala-decimal64` | 3 | [`Decimal64`](decimal64.md): decimal numbers without boxing. Since 2.46.0 |
| `jsoniter-scala-opt` | 3 | [`Opt`](opt.md): optional values without wrapping and boxing. Since 2.46.0 |

## Dependencies

```scala mdoc:reset-object:invisible
import com.github.plokhotnyuk.jsoniter_scala.docs.SbtSyntax._
```

```scala mdoc:silent
resolvers += Resolver.sonatypeCentralSnapshots // only for snapshots
libraryDependencies ++= Seq(
  "com.github.plokhotnyuk.jsoniter-scala" %% "jsoniter-scala-core" % "@VERSION@",
  "com.github.plokhotnyuk.jsoniter-scala" %% "jsoniter-scala-macros" % "@VERSION@" % "compile-internal",
  // Only when you use them:
  "com.github.plokhotnyuk.jsoniter-scala" %% "jsoniter-scala-decimal64" % "@VERSION@",
  "com.github.plokhotnyuk.jsoniter-scala" %% "jsoniter-scala-opt" % "@VERSION@"
)
```

- Use `%%%` instead of `%%` for Scala.js and Scala Native
- Macros aren't needed at runtime, except [the `derives` keyword](make-methods.md#the-derives-keyword). Use the "provided" scope if your build tool doesn't support "compile-internal"
- Use the same version for all modules. Different versions on the classpath cause
  [compilation errors](../project/known-issues.md#configuration-cannot-be-evaluated)

### Wasm

Scala.js can link all modules to Wasm, but these ones have own implementations for it, that are more efficient there:
`jsoniter-scala-core-wasm`, `jsoniter-scala-decimal64-wasm`, `jsoniter-scala-macros-wasm`, and `jsoniter-scala-circe-wasm`.
They have the same API, packages, and names of classes, so use them instead of modules without the `-wasm` suffix, not
together. Exclude the latter if other libraries depend on them:

```scala mdoc:silent
libraryDependencies ++= Seq(
  "com.github.plokhotnyuk.jsoniter-scala" %%% "jsoniter-scala-core-wasm" % "@VERSION@",
  "com.github.plokhotnyuk.jsoniter-scala" %%% "jsoniter-scala-macros-wasm" % "@VERSION@" % "compile-internal"
)
excludeDependencies ++= Seq("core", "macros", "circe", "decimal64").map { x =>
  ExclusionRule("com.github.plokhotnyuk.jsoniter-scala", s"jsoniter-scala-${x}_sjs1_${scalaBinaryVersion.value}")
}
```

With Scala CLI:

```scala mdoc:directives
//> using dep com.github.plokhotnyuk.jsoniter-scala::jsoniter-scala-core-wasm::@VERSION@
//> using compileOnly.dep com.github.plokhotnyuk.jsoniter-scala::jsoniter-scala-macros-wasm::@VERSION@
```

There are no errors if modules for JS are still on the classpath: the first one is silently used. Artifacts of both have the
same `_sjs1` suffix, because Scala.js has no separate one for Wasm.

The `jsoniter-scala-opt` module is the same for JS and Wasm.

## Snapshots

Docs describe the current state of the code, so samples use its version, `@VERSION@`. It's published to the repository of
snapshots after each change of code, when all tests are passed. That takes about an hour, while docs are updated in minutes.

- Use snapshots to try new features and fixes, and [the latest release](https://github.com/plokhotnyuk/jsoniter-scala/releases/latest),
  @RELEASE@, in production: the next snapshot replaces the previous one with the same version
- sbt before 1.11 has no `Resolver.sonatypeCentralSnapshots`, use
  `"central-snapshots" at "https://central.sonatype.com/repository/maven-snapshots"` instead
- Build tools cache snapshots for a day. To get the newest one earlier, call `sbt update` or `scala-cli` with `COURSIER_TTL=0s`
- Snapshots are deleted after 90 days without changes

## Platforms

| Platform | Versions |
|---|---|
| JVM | Java 11 or later |
| GraalVM native image | Supported |
| Scala.js | 1.23.0 or later, to JS or Wasm with a JS host, see [modules for Wasm](#wasm) |
| Scala Native | 0.5.14 or later |
| Scala | 2.12, 2.13, and 3.3 (LTS) or later |

Releases are built with Scala.js 1.23.0 and Scala Native 0.5.14. Use the same or later versions of their plugins. For
example, Scala.js 1.22.0 fails to link with "You may need to upgrade the Scala.js sbt plugin to version 1.23 or later".

The core module has no dependencies on JVM except the Scala library. For Scala.js and Scala Native it brings
`scala-java-time`, a replacement of `java.time`. To use time zones other than `UTC` there, add their database:

```scala mdoc:silent
libraryDependencies += "io.github.cquiroz" %%% "scala-java-time-tzdb" % "2.7.0"
```

## Last releases for older platforms

| Platform | Release |
|---|---|
| JDK 8, and earlier GraalVM versions | [2.13.5.2](https://github.com/plokhotnyuk/jsoniter-scala/releases/tag/v2.13.5.2) |
| Scala 2.11 | [2.13.3.2](https://github.com/plokhotnyuk/jsoniter-scala/releases/tag/v2.13.3.2) |
| Scala Native 0.4 | [2.30.2](https://github.com/plokhotnyuk/jsoniter-scala/releases/tag/v2.30.2) |
