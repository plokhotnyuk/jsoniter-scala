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

## Build a small program

[Scala CLI](https://scala-cli.virtuslab.org/docs/commands/package) builds one script for all platforms. Put these snippets to
`main.sc`:

```scala mdoc:directives
//> using scala 3
//> using repository https://central.sonatype.com/repository/maven-snapshots
//> using dep com.github.plokhotnyuk.jsoniter-scala::jsoniter-scala-core::@VERSION@
//> using compileOnly.dep com.github.plokhotnyuk.jsoniter-scala::jsoniter-scala-macros::@VERSION@
```

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._

case class Device(id: Int, model: String)

case class User(name: String, devices: Seq[Device])

implicit val userCodec: JsonValueCodec[User] = JsonCodecMaker.make
```

```scala mdoc
println(readFromString[User]("""{"name":"John","devices":[{"id":1,"model":"HTC One X"}]}"""))
println(writeToString(User("John", Seq(Device(2, "iPhone X")))))
```

Scala CLI 1.20.0 or later is needed, because older ones can't link Scala.js 1.23. See also
[how fast these programs start](run-benchmarks.md#measure-start-up-time).

### JVM

```sh
scala-cli --power package --assembly main.sc -f -o main.jar
java -jar main.jar
```

### Scala.js

```sh
scala-cli --power package --js --js-version 1.23.0 --js-mode release main.sc -f -o main.js
node main.js
```

To build Wasm, and run it by Node.js 24:

```sh
scala-cli --power package --js --js-version 1.23.0 --js-mode release --js-emit-wasm --js-module-kind es --js-module-split-style fewestmodules main.sc -f -o main-wasm
node main-wasm/main.js
```

For Node.js 22 add the `--experimental-wasm-exnref` option. Faster code for Wasm is in [separate modules](../reference/modules.md#wasm).

### GraalVM native image

Codecs are generated at compile time and don't use reflection, so they need no configuration of GraalVM:

```sh
scala-cli --power package --native-image --graalvm-jvm-id graalvm-oracle:25 main.sc -f -o main-graalvm -- --no-fallback -O3 -R:MaxHeapSize=16m --initialize-at-build-time
./main-graalvm
```

On Ubuntu install `gcc` and `zlib1g-dev` before that. `--initialize-at-build-time` makes the start faster, but values of
all objects are calculated during the build. So don't use it when they depend on the environment.

### Scala Native

```sh
scala-cli --power package --native --native-version 0.5.14 --native-mode release-full --native-gc none --native-lto thin --native-multithreading=false main.sc -f -o main-native
./main-native
```

It needs `clang`. `--native-gc none` never frees memory, so use it only for programs that stop soon or don't allocate. Remove
it and `--native-multithreading=false` for servers.

## Build a command-line tool

This tool validates JSON from the standard input. It doesn't keep parsed values, so gigabytes are checked with a heap of
several megabytes. Put these snippets to `validate.sc`:

```scala mdoc:directives
//> using scala 3
//> using repository https://central.sonatype.com/repository/maven-snapshots
//> using dep com.github.plokhotnyuk.jsoniter-scala::jsoniter-scala-core::@VERSION@
```

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._

val validator: JsonValueCodec[Unit] = new JsonValueCodec[Unit] {
  def decodeValue(in: JsonReader, default: Unit): Unit = validate(in, 1024) // the maximum depth

  def encodeValue(x: Unit, out: JsonWriter): Unit = ()

  def nullValue: Unit = ()

  private def validate(in: JsonReader, depth: Int): Unit = {
    val b = in.nextToken()
    if (b == '"') {
      in.rollbackToken()
      in.readStringAsCharBuf()
      ()
    } else if (b == 'f' || b == 't') {
      in.rollbackToken()
      in.readBoolean()
      ()
    } else if (b >= '0' && b <= '9' || b == '-') {
      in.rollbackToken()
      in.readFloat()
      ()
    } else if (b == '[') {
      if (depth == 0) in.decodeError("depth limit exceeded")
      if (!in.isNextToken(']')) {
        in.rollbackToken()
        while ({
          validate(in, depth - 1)
          in.isNextToken(',')
        }) ()
        if (!in.isCurrentToken(']')) in.arrayEndOrCommaError()
      }
    } else if (b == '{') {
      if (depth == 0) in.decodeError("depth limit exceeded")
      if (!in.isNextToken('}')) {
        in.rollbackToken()
        while ({
          in.readKeyAsCharBuf()
          validate(in, depth - 1)
          in.isNextToken(',')
        }) ()
        if (!in.isCurrentToken('}')) in.objectEndOrCommaError()
      }
    } else in.readNullOrError((), "expected JSON value")
  }
}
```

```scala mdoc:compile-only
try readFromStream(System.in)(using validator)
catch {
  case ex: JsonReaderException =>
    System.err.println(ex.getMessage)
    sys.exit(1)
}
```

Duplicated keys are accepted, and strings that are longer than [the limit](../reference/runtime-configuration.md) are errors.

Scala.js has no `System.in`, so build it for other platforms. The heap isn't cleaned by any of them, because there is almost
nothing to clean:

```sh
scala-cli --power package --assembly validate.sc -f -o validate.jar
scala-cli --power package --native-image --graalvm-jvm-id graalvm-oracle:25 validate.sc -f -o validate-graalvm -- --no-fallback --gc=epsilon -O3 -R:MaxHeapSize=16m --initialize-at-build-time
scala-cli --power package --native --native-version 0.5.14 --native-mode release-full --native-gc none --native-lto thin --native-multithreading=false validate.sc -f -o validate-native
```

Run them:

```sh
java -XX:+UnlockExperimentalVMOptions -XX:+UseEpsilonGC -Xms8m -Xmx8m -XX:+AlwaysPreTouch -jar validate.jar < data.json
./validate-graalvm < data.json
printf '{"x:123}' | ./validate-native
```

The last one prints `unexpected end of input` with its position, and exits with code 1. See also
[how fast they are](run-benchmarks.md#measure-a-command-line-tool).
