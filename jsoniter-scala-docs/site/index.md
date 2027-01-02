<div class="hero">
<div>

# Safe and ultra-fast JSON codecs for Scala

One line of code generates a codec for your data at compile time. It parses and serializes JSON directly between bytes
and your types, without reflection or intermediate trees.

<p class="actions"><a class="button" href="docs/tutorials/getting-started.html">Get started</a>
<a href="https://github.com/plokhotnyuk/jsoniter-scala">GitHub</a></p>

```scala mdoc:invisible
import com.github.plokhotnyuk.jsoniter_scala.docs.SbtSyntax._
```

```scala mdoc:silent
resolvers +=
  Resolver.sonatypeCentralSnapshots
libraryDependencies ++= Seq(
  "com.github.plokhotnyuk.jsoniter-scala" %%
    "jsoniter-scala-core" %
    "@VERSION@",
  "com.github.plokhotnyuk.jsoniter-scala" %%
    "jsoniter-scala-macros" %
    "@VERSION@" % "provided"
)
```

It's a [snapshot](docs/reference/modules.md#snapshots) of the next version. The latest release is @RELEASE@.

For JVM, GraalVM native images, Scala.js, and Scala Native. MIT license.

</div>
<div>

```scala mdoc:reset-object:invisible
import com.github.plokhotnyuk.jsoniter_scala.docs.Speed
```

```scala mdoc:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._

case class Device(id: Int, model: String)
case class User(name: String, devices: Seq[Device])

implicit val userCodec: JsonValueCodec[User] = JsonCodecMaker.make

val user = readFromString[User](
  """{"name":"John","devices":[{"id":1,"model":"HTC One X"}]}""")
```

```scala mdoc
println(user)
println(writeToString(user.copy(name = "Jane")))
```

</div>
</div>

<div class="feature">
<div>

## Fast on real messages

jsoniter-scala is the fastest on average for 5 messages: GeoJSON, GitHub Actions API, Google Maps API, OpenRTB, and
Twitter API. It is ahead of all these libraries in parsing of each message. Only fory-json-scala is ahead in serialization
of 2 of them: Google Maps API and Twitter API.

```scala mdoc:passthrough
println(Speed.throughput)
```

Oracle GraalVM 25, Intel Core Ultra 9 285K. The chart shows geometric means of 10 benchmarks, or of those that a library
supports.

[See results of all libraries](benchmarks/index.md) · [Compare features](docs/project/comparison.md) · [Squeeze more performance](docs/how-tos/performance.md)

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

Someone sends a transfer with 2 amounts. Which one should you pay? A parser that silently takes the last one can cost you
a lot. Here parsing stops, and the error shows the exact place.

Numbers, maps, sets, and buffers have limits of size to protect your server from malicious messages. Here is one with
a number of a million digits.

Broken UTF-8 is rejected instead of being replaced silently.

Codecs are checked by the compiler: it reports data types that can't be handled, so you see the problem before running the
code.

The last 2 examples use `config` that turns off hex dumps, for shorter errors.

[Security limits and defaults](docs/reference/security.md) · [Parse untrusted input safely](docs/how-tos/untrusted-input.md)

</div>
<div>

```scala mdoc:silent
case class Transfer(to: String, amount: BigDecimal)

implicit val transferCodec: JsonValueCodec[Transfer] = JsonCodecMaker.make
```

```scala mdoc:crash
readFromString[Transfer]("""{"to":"Bob","amount":10,"amount":9999}""")
```

```scala mdoc:invisible
implicit lazy val bigIntCodec: JsonValueCodec[BigInt] = JsonCodecMaker.make
implicit lazy val stringCodec: JsonValueCodec[String] = JsonCodecMaker.make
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

### Decimal64: exact, safe, and efficient decimals

Use it instead of `BigDecimal` when 16 digits are enough, as for most prices and amounts. Each number is one `Long`, so
calculations don't allocate, and huge numbers can't slow them down. The compiler doesn't let you add dollars to euros.

```scala mdoc:silent
import com.github.plokhotnyuk.jsoniter_scala.decimal64._

type Usd = Decimal64Of["USD"]

case class Order(amount: Usd, fee: Usd)

implicit val orderCodec: JsonValueCodec[Order] = JsonCodecMaker.make

val order = readFromString[Order](
  """{"amount":0.1,"fee":0.2}""")
```

```scala mdoc
println(0.1 + 0.2)
println((order.amount + order.fee).show)
```

[Calculate with Decimal64](docs/tutorials/decimal64.md) · [See how fast it is](benchmarks/decimal64.md)

</div>
<div>

### Opt: familiar, safe, and efficient options

Use it instead of `Option` in classes with many optional fields. JSON is the same, and almost all methods too, but there
are no `Some` objects: `Opt[Int]` is stored as `Int`. An empty value can't be used by mistake, as `null` can.

```scala mdoc:silent
import com.github.plokhotnyuk.jsoniter_scala.opt._

case class Banner(
  width: Opt[Int] = Opt.empty,
  title: Opt[String] = Opt.empty)

implicit val bannerCodec: JsonValueCodec[Banner] = JsonCodecMaker.make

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
[many others](docs/project/about.md#who-uses-it).

[Chat](https://gitter.im/plokhotnyuk/jsoniter-scala) · [Contribute](docs/project/contributing.md) · [Sponsor](https://github.com/sponsors/plokhotnyuk) ·
[License](https://github.com/plokhotnyuk/jsoniter-scala/blob/master/LICENSE)

</footer>
