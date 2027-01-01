# About the project

jsoniter-scala makes JSON safe, correct, and fast, without extra work for you.

## Goals

1. **Safety:** reject wrong input early with clear errors, and resist attacks by default
2. **Correctness:** follow the standard, and never lose data silently
3. **Speed:** convert bytes to your types directly, with minimal allocations and copying
4. **Productivity:** derive codecs by one line, and find problems in compile time
5. **Ergonomics:** give the safest defaults, and make them easy to change

How they are reached is in [features and limitations](../reference/features.md).

## Who uses it

| Project | What it does |
|---|---|
| [akka-http-json](https://github.com/hseeberger/akka-http-json), [pekko-http-json](https://github.com/pjfanning/pekko-http-json) | JSON libraries for Akka HTTP and Pekko HTTP |
| [bootzooka](https://github.com/softwaremill/bootzooka) | A template of web applications |
| [caliban](https://github.com/ghostdogpr/caliban) | GraphQL servers and clients |
| [cats-eo](https://github.com/constructive-programming/eo) | Optics for Scala 3 |
| [dijon](https://github.com/jvican/dijon) | Schemaless JSON |
| [geo-scala](https://github.com/gnieh/geo-scala) | GeoJSON |
| [iron](https://github.com/Iltotore/iron), [neotype](https://github.com/kitlangton/neotype) | Refined types and newtypes for Scala 3 |
| [kafka-serde-scala](https://github.com/azhur/kafka-serde-scala) | Serializers for Kafka |
| [kindlings](https://github.com/kubuszok/kindlings) | Macros based on Hearth |
| [linkml-scala](https://github.com/NeverBlink-OSS/linkml-scala) | Data models in LinkML |
| [logging4s](https://github.com/logging4s/logging4s) | Structured logs |
| [oath](https://github.com/scala-jwt/oath) | JWT |
| [openapi-generator](https://github.com/OpenAPITools/openapi-generator) | Clients for OpenAPI with sttp |
| [play-json-jsoniter](https://github.com/evolution-gaming/play-json-tools) | Faster play-json |
| [scalapb-jsoniter](https://github.com/hoangmaihuy/scalapb-jsoniter) | JSON for ScalaPB |
| [scalatest-json](https://github.com/stephennancekivell/scalatest-json) | Matchers for ScalaTest |
| [smithy4s](https://github.com/disneystreaming/smithy4s) | Services defined in Smithy |
| [sttp](https://github.com/softwaremill/sttp), [sttp-oauth2](https://github.com/polyvariant/sttp-oauth2) | HTTP and OAuth2 clients |
| [tapir](https://tapir.softwaremill.com/en/latest/endpoint/json.html#jsoniter-scala) | Typed descriptions of APIs |
| [zio-gcp](https://github.com/AnyMindGroup/zio-gcp) | Clients of Google Cloud |
| [zio-schema-jsoniter](https://github.com/jirihausner/zio-schema-jsoniter) | Codecs for zio-schema |

[Scaladex](https://index.scala-lang.org/plokhotnyuk/jsoniter-scala) lists more.

## Thanks

The library started from macros for [jsoniter for Java](https://github.com/json-iterator/java), and then got its own core.
It stands on ideas of others:

- **Macros:** [Kryo Macros](https://github.com/evolution-gaming/kryo-macros), started by
  [Alexander Nemish](https://github.com/nau), gave the idea to generate codecs.
  [AVSystem Commons](https://github.com/AVSystem/scala-commons/tree/master/macros/src/main/scala/com/avsystem/commons/macros)
  and [magnolia](https://github.com/softwaremill/magnolia) gave more of them
- **Numbers:** [XJB](https://github.com/xjb714/xjb) for writing of `Double` and `Float`,
  [rust-lexical](https://github.com/Alexhuszagh/rust-lexical) for parsing of them,
  [big-math](https://github.com/eobermuhlner/big-math) for `BigInt` and `BigDecimal` with many digits, and
  [James Anhalt's algorithm](https://jk-jeon.github.io/posts/2022/02/jeaiii-algorithm/) for writing of integers
- **Dates and time:** [DSL-JSON](https://github.com/ngs-doo/dsl-json), and
  [Johnny Lee's article](https://johnnylee-sde.github.io/Fast-time-string-to-seconds/)
- **Handling of 8 bytes at once:** [borer](https://github.com/sirthias/borer/blob/fde9d1ce674d151b0fee1dd0c2565020c3f6633a/core/src/main/scala/io/bullet/borer/json/JsonParser.scala#L456),
  [simdjson](https://github.com/simdjson/simdjson/blob/7e1893db428936e13457ba0e9a5aac0cdfb7bc15/include/simdjson/generic/numberparsing.h#L344), and
  [FastDoubleParser](https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130)
- **Units of `Decimal64Of`:** [Soundness](https://github.com/propensive/soundness) by
  [Jon Pretty](https://github.com/propensive), with its
  [currencies](https://github.com/propensive/soundness/blob/aa8df2e8c8bb329f28376cccaf2989af760153c7/lib/plutocrat/src/core/plutocrat.Currency.scala#L62-L73) and
  [units of products](https://github.com/propensive/soundness/blob/aa8df2e8c8bb329f28376cccaf2989af760153c7/lib/symbolism/src/core/symbolism.Multiplicable.scala#L118-L122)

These contributors started big parts of the library:

- **Scala 3 macros:** [Ruslan Shevchenko](https://github.com/rssh)
- **Scala.js:** [Maxime Kjaer](https://github.com/MaximeKjaer)

Big kudos to all [contributors](https://github.com/plokhotnyuk/jsoniter-scala/graphs/contributors) and
[sponsors](https://github.com/sponsors/plokhotnyuk), and to JetBrains for [their tools](https://jb.gg/OpenSource)!
