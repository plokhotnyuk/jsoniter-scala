<div class="hero">
<div>

# Safe and ultra-fast JSON codecs for Scala

One line of code generates a codec for your data in compile time. It parses and serializes JSON directly between bytes
and your types, without reflection or intermediate trees.

<p class="actions"><a class="button" href="docs/tutorials/getting-started.html">Get started</a>
<a href="https://github.com/plokhotnyuk/jsoniter-scala">GitHub</a></p>

```scala mdoc:invisible
import com.github.plokhotnyuk.jsoniter_scala.docs.SbtSyntax._
```

```scala mdoc:silent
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

[See results of all libraries](benchmarks/index.md) · [Squeeze more performance](docs/how-tos/performance.md)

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

Codecs are checked by the compiler: it reports data types that can't be handled, so you see the problem before running the
code.

The last 2 examples use `config` that turns off hex dumps, for shorter errors.

[Security limits and defaults](docs/reference/security.md) · [Parse untrusted input safely](docs/how-tos/untrusted-input.md)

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
<div class="wide">

## More than JSON

Two types for Scala 3 that store values without boxing. Codecs for them are derived too, and they work on all platforms.

</div>
<div>

### Decimal64: exact decimals

A number of up to 16 digits, stored as `Long`. Calculations don't have errors of `Double`, and don't allocate as
`BigDecimal`. Units of measurement are checked in compile time.

```scala mdoc:silent
import com.github.plokhotnyuk.jsoniter_scala.decimal64._

type Usd = Decimal64Of["USD"]

case class Order(price: Usd, fee: Usd)

given JsonValueCodec[Order] = JsonCodecMaker.make

val order = readFromString[Order](
  """{"price":0.1,"fee":0.2}""")
```

```scala mdoc
println(0.1 + 0.2)
println((order.price + order.fee).show)
```

[Calculate with Decimal64](docs/tutorials/decimal64.md)

</div>
<div>

### Opt: options without wrappers

It has methods of `Option`, but no `Some` objects: a field of `Opt[Int]` is stored as `int`, and
`Opt[Decimal64]` as `long`. JSON is the same as for `Option`.

```scala mdoc:silent
import com.github.plokhotnyuk.jsoniter_scala.opt._

case class Banner(
  width: Opt[Int] = Opt.empty,
  title: Opt[String] = Opt.empty)

given JsonValueCodec[Banner] = JsonCodecMaker.make

val banner = readFromString[Banner](
  """{"width":300}""")
```

```scala mdoc
println(banner.width.map(_ * 2).getOrElse(0))
println(writeToString(banner.copy(title = Opt("Sale"))))
```

[Store optional values with Opt](docs/tutorials/opt.md)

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
