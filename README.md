# jsoniter-scala

[![Actions Build](https://github.com/plokhotnyuk/jsoniter-scala/workflows/build/badge.svg)](https://github.com/plokhotnyuk/jsoniter-scala/actions)
[![Scala Steward](https://img.shields.io/badge/Scala_Steward-helping-brightgreen.svg?style=flat&logo=data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAA4AAAAQCAMAAAARSr4IAAAAVFBMVEUAAACHjojlOy5NWlrKzcYRKjGFjIbp293YycuLa3pYY2LSqql4f3pCUFTgSjNodYRmcXUsPD/NTTbjRS+2jomhgnzNc223cGvZS0HaSD0XLjbaSjElhIr+AAAAAXRSTlMAQObYZgAAAHlJREFUCNdNyosOwyAIhWHAQS1Vt7a77/3fcxxdmv0xwmckutAR1nkm4ggbyEcg/wWmlGLDAA3oL50xi6fk5ffZ3E2E3QfZDCcCN2YtbEWZt+Drc6u6rlqv7Uk0LdKqqr5rk2UCRXOk0vmQKGfc94nOJyQjouF9H/wCc9gECEYfONoAAAAASUVORK5CYII=)](https://scala-steward.org)
[![Gitter Chat](https://badges.gitter.im/Join%20Chat.svg)](https://gitter.im/plokhotnyuk/jsoniter-scala?utm_source=badge&utm_medium=badge&utm_campaign=pr-badge&utm_content=badge)
[![Maven Central](https://img.shields.io/badge/maven--central-2.46.0-blue.svg)](https://repo1.maven.org/maven2/com/github/plokhotnyuk/jsoniter-scala/)

**Safe and ultra-fast JSON codecs for Scala.** One line of code generates a codec for your data in compile time:

```scala
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._

case class Device(id: Int, model: String)
case class User(name: String, devices: Seq[Device])

implicit val userCodec: JsonValueCodec[User] = JsonCodecMaker.make

val user = readFromString[User](
  """{"name":"John","devices":[{"id":1,"model":"HTC One X"}]}""")
```

That's all. Nested types are covered too, without annotations, reflection, or intermediate trees.

**[Get started in a few minutes](https://plokhotnyuk.github.io/jsoniter-scala/docs/tutorials/getting-started.html)**

## Why jsoniter-scala

- **Fast.** On average it is ahead of 16 other ways to handle JSON in Scala in
  [parsing and serialization of 5 real-world messages](https://plokhotnyuk.github.io/jsoniter-scala/benchmarks/index.html)
- **Safe.** Default limits [protect your server from malicious messages](https://plokhotnyuk.github.io/jsoniter-scala/docs/reference/security.html),
  and errors show the exact place of the problem
- **Flexible.** [Runtime](https://plokhotnyuk.github.io/jsoniter-scala/docs/reference/runtime-configuration.html) and
  [compile-time](https://plokhotnyuk.github.io/jsoniter-scala/docs/reference/codec-options.html) configuration, and
  [custom codecs](https://plokhotnyuk.github.io/jsoniter-scala/docs/tutorials/custom-codecs.html), match JSON of almost any API
- **Everywhere.** JVM, GraalVM native images, Scala.js, and Scala Native, for Scala 2.12, 2.13, and 3
- **More than JSON.** Exact, safe, and efficient
  [`Decimal64`](https://plokhotnyuk.github.io/jsoniter-scala/docs/tutorials/decimal64.html) instead of `BigDecimal`, and
  [`Opt`](https://plokhotnyuk.github.io/jsoniter-scala/docs/tutorials/opt.html) instead of
  `Option`, for Scala 3 (since 2.46.0)

## Add it to your build

```sbt
libraryDependencies ++= Seq(
  "com.github.plokhotnyuk.jsoniter-scala" %% "jsoniter-scala-core" % "2.46.0",
  "com.github.plokhotnyuk.jsoniter-scala" %% "jsoniter-scala-macros" % "2.46.0" % "provided"
)
```

Use `%%%` instead of `%%` for Scala.js and Scala Native.

## Find what you need

- **[Tutorials](https://plokhotnyuk.github.io/jsoniter-scala/docs/tutorials/index.html)** teach step by step
- **[How-tos](https://plokhotnyuk.github.io/jsoniter-scala/docs/how-tos/index.html)** solve real problems: rename fields, read huge files, speed up circe
- **[Reference](https://plokhotnyuk.github.io/jsoniter-scala/docs/reference/features.html)** describes all features, options, and limits
- **Benchmarks** compare [libraries for JSON](https://plokhotnyuk.github.io/jsoniter-scala/benchmarks/index.html) and
  [types of decimal numbers](https://plokhotnyuk.github.io/jsoniter-scala/benchmarks/decimal64.html), and show
  [how to measure your own messages](https://plokhotnyuk.github.io/jsoniter-scala/docs/how-tos/run-benchmarks.html).
  You can also [run Scala.js benchmarks in your browser](https://plokhotnyuk.github.io/jsoniter-scala/benchmarks/index.html#run-in-your-browser)

## Known issues

[The list with workarounds](https://plokhotnyuk.github.io/jsoniter-scala/docs/project/known-issues.html) is short and worth reading before you start.

## Join us

Ask in [the chat](https://gitter.im/plokhotnyuk/jsoniter-scala), open
[an issue](https://plokhotnyuk.github.io/jsoniter-scala/docs/project/reporting.html), or
[send a pull request](https://plokhotnyuk.github.io/jsoniter-scala/docs/project/contributing.html). Fixes of docs are welcome too.

Big thanks to all [contributors](https://github.com/plokhotnyuk/jsoniter-scala/graphs/contributors), [sponsors](https://github.com/sponsors/plokhotnyuk), JetBrains for
[their tools](https://jb.gg/OpenSource), and [projects that inspired us](https://plokhotnyuk.github.io/jsoniter-scala/docs/project/about.html#thanks)!
