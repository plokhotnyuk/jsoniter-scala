# Use with web frameworks and HTTP clients

Many libraries have a ready integration. For others you need two calls.

## Find an integration

| Library | Integration |
|---|---|
| [Tapir](https://tapir.softwaremill.com/en/latest/endpoint/json.html#jsoniter-scala) | `tapir-jsoniter-scala` module |
| [sttp](https://sttp.softwaremill.com/en/latest/other/json.html) | `jsoniter` module |
| Pekko HTTP | [pekko-http-json](https://github.com/pjfanning/pekko-http-json) |
| Akka HTTP | [akka-http-json](https://github.com/hseeberger/akka-http-json) |
| [Caliban](https://github.com/ghostdogpr/caliban) | Built in |
| [smithy4s](https://github.com/disneystreaming/smithy4s) | `smithy4s-json` module |

[Scaladex](https://index.scala-lang.org/plokhotnyuk/jsoniter-scala) lists other dependents.

## Integrate yourself

Take the body as bytes, and return bytes with the `application/json` type:

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
```

```scala mdoc:silent
case class Request(name: String)

case class Response(greeting: String)

given JsonValueCodec[Request] = JsonCodecMaker.make
given JsonValueCodec[Response] = JsonCodecMaker.make

val config = ReaderConfig.withAppendHexDumpToParseException(false)

def handle(body: Array[Byte]): (Int, Array[Byte]) =
  try {
    val request = readFromArray[Request](body, config)
    (200, writeToArray(Response(s"Hello, ${request.name}!")))
  } catch { case ex: JsonReaderException => (400, ex.getMessage.getBytes("UTF-8")) }
```

```scala mdoc:silent
val (status, response) = handle("""{"name":"Ann"}""".getBytes)
```

```scala mdoc
println(status)
println(new String(response, "UTF-8"))
```

- Don't convert the body to `String`: bytes are parsed faster, and invalid UTF-8 is found
- Limit the length of the body in the server
- Samples for servers are in [TechEmpower benchmarks](https://github.com/TechEmpower/FrameworkBenchmarks/tree/master/frameworks/Scala)

## Solve common problems

- `unexpected end of input, offset: 0x00000000`: the body is empty. Check that the client sends it, and that nothing has
  read it before
- An empty body as `None`: check the length first. The codec for `Option` reads only `null` as `None`
- Unexpected errors only under load, or inside of `scan...` functions:
  [nested calls](../reference/routines.md#nested-calls) of routines
