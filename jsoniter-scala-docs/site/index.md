<div class="hero">
<div>

# Safe and ultra-fast JSON codecs for Scala

One line of code generates a codec for your data in compile time. It parses and serializes JSON directly between bytes
and your types, without reflection or intermediate trees.

<p class="actions"><a class="button" href="docs/tutorials/getting-started.html">Get started</a>
<a href="https://github.com/plokhotnyuk/jsoniter-scala">GitHub</a></p>

```scala
libraryDependencies ++= Seq(
  "com.github.plokhotnyuk.jsoniter-scala" %%
    "jsoniter-scala-core" % "@VERSION@",
  "com.github.plokhotnyuk.jsoniter-scala" %%
    "jsoniter-scala-macros" % "@VERSION@" % "provided"
)
```

For JVM, GraalVM native images, Scala.js, and Scala Native. MIT license.

</div>
<div>

```scala mdoc:reset-object:invisible
import com.github.plokhotnyuk.jsoniter_scala.docs.Speed
```

```scala mdoc
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._

case class Device(id: Int, model: String)
case class User(name: String, devices: Seq[Device])

given JsonValueCodec[User] = JsonCodecMaker.make

val user = readFromString[User](
  """{"name":"John","devices":[{"id":1,"model":"HTC One X"}]}""")

println(writeToString(user.copy(name = "Jane")))
```

</div>
</div>

<div class="feature">
<div>

## Fast on real messages

jsoniter-scala is ahead of all these libraries in parsing and serialization of each of 5 messages: GeoJSON,
GitHub Actions API, Google Maps API, OpenRTB, and Twitter API.

```scala mdoc:passthrough
println(Speed.throughput)
```

Oracle GraalVM 25, Intel Core Ultra 9 285K. The chart shows geometric means of 10 benchmarks, or of those that a library
supports.

</div>
<div>

```scala mdoc:passthrough
println(Speed.comparison)
```

</div>
</div>

<div class="feature">
<div>

## Strict and safe by default

Parsing stops at the first error, and shows its exact place.

Numbers, maps, sets, and buffers have limits of size to protect your server from malicious messages. Here is one with
a number of a million digits.

Broken UTF-8 is rejected instead of being replaced silently.

The last 2 examples use `config` that turns off hex dumps, for shorter errors.

</div>
<div>

```scala mdoc:crash
readFromString[User]("""{"name":"John","devices":[{"id":1,"model":null}]}""")
```

```scala mdoc:invisible
given JsonValueCodec[BigInt] = JsonCodecMaker.make
given JsonValueCodec[String] = JsonCodecMaker.make
val config = ReaderConfig.withAppendHexDumpToParseException(false)
```

```scala mdoc:crash
readFromString[BigInt]("9" * 1000000, config)
```

```scala mdoc:crash
readFromArray[String](Array[Byte]('"', 0xC0.toByte, 0x80.toByte, '"'), config)
```

</div>
</div>

<div class="feature pair">
<div>

## Checked by the compiler

A codec isn't generated for data that it can't handle, so you see the problem before running the code.

```scala mdoc:fail
case class Upload(id: Long, file: java.io.File)

given JsonValueCodec[Upload] =
  JsonCodecMaker.make
```

</div>
<div>

## More than JSON

For Scala 3: `Decimal64` for decimal numbers of up to 16 digits, and `Opt` for optional values. Fields of these types
are stored without boxing, and codecs for them are derived too.

```scala mdoc:silent
import com.github.plokhotnyuk.jsoniter_scala.decimal64._
import com.github.plokhotnyuk.jsoniter_scala.opt._

case class Quote(price: Decimal64, size: Opt[Int] = Opt.empty)

given JsonValueCodec[Quote] = JsonCodecMaker.make

val price = Decimal64.fromString("0.1") + Decimal64.fromString("0.2")
```

```scala mdoc
println(0.1 + 0.2)
println(writeToString(Quote(price)))
```

</div>
</div>

<footer>

Used by [caliban](https://github.com/ghostdogpr/caliban), [iron](https://github.com/Iltotore/iron),
[neotype](https://github.com/kitlangton/neotype), [openapi-generator](https://github.com/OpenAPITools/openapi-generator),
[smithy4s](https://github.com/disneystreaming/smithy4s), [sttp](https://github.com/softwaremill/sttp),
[tapir](https://tapir.softwaremill.com/en/latest/endpoint/json.html#jsoniter-scala), and
[many others](https://index.scala-lang.org/plokhotnyuk/jsoniter-scala).

[Chat](https://gitter.im/plokhotnyuk/jsoniter-scala) · [Sponsor](https://github.com/sponsors/plokhotnyuk) ·
[License](https://github.com/plokhotnyuk/jsoniter-scala/blob/master/LICENSE)

</footer>
