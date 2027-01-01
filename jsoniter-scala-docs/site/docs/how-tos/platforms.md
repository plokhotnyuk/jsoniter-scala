# Build for Scala.js, Scala Native, and GraalVM native images

Code with codecs is the same for all platforms.

## Set up a cross-platform build

Use `%%%` instead of `%%` in projects of [sbt-crossproject](https://github.com/portable-scala/sbt-crossproject):

```scala mdoc:reset-object:invisible
import com.github.plokhotnyuk.jsoniter_scala.docs.SbtSyntax._
```

```scala mdoc:silent
lazy val messages = crossProject(JVMPlatform, JSPlatform, NativePlatform)
  .settings(
    resolvers += Resolver.sonatypeCentralSnapshots,
    libraryDependencies ++= Seq(
      "com.github.plokhotnyuk.jsoniter-scala" %%% "jsoniter-scala-core" % "@VERSION@",
      "com.github.plokhotnyuk.jsoniter-scala" %%% "jsoniter-scala-macros" % "@VERSION@" % "compile-internal"
    )
  )
```

Versions of plugins are in [the reference](../reference/modules.md#platforms).

## Handle differences

| Topic | Scala.js | Scala Native |
|---|---|---|
| Time zones except `UTC` | Add `scala-java-time-tzdb` | Add `scala-java-time-tzdb` |
| Enums from Java sources | [Define them in Scala](../project/known-issues.md#java-enums-on-scalajs) | [Define them in Scala](../project/known-issues.md#java-enums-on-scalajs) |

```scala mdoc:silent
libraryDependencies += "io.github.cquiroz" %%% "scala-java-time-tzdb" % "2.7.0"
```

It adds data of all time zones. To make it smaller, select only those that you need by
[its plugin](https://cquiroz.github.io/scala-java-time/#time-zones).

## Keep numbers exact in browsers

`Long` and `BigDecimal` are exact in Scala.js, but JavaScript code that reads the same JSON rounds large integers.
[Write them as strings](numbers-as-strings.md#keep-large-numbers-exact-in-javascript) for it. `Decimal64` gives the same
results on all platforms.

## Build native images

Codecs are generated in compile time and don't use reflection, so they need no configuration of GraalVM. Use the
`native-image` tool as for any other program, for example by
[Scala CLI](https://scala-cli.virtuslab.org/docs/commands/package):

```sh
scala-cli --power package --native-image main.sc -o main
```
