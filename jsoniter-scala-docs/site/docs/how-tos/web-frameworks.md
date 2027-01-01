# Use with web frameworks and HTTP clients

Many libraries have a ready integration. For others you need two calls.

## Find an integration

| Library | Integration |
|---|---|
| [Tapir](https://tapir.softwaremill.com/en/latest/endpoint/json.html#jsoniter-scala) | `tapir-jsoniter-scala` module |
| [sttp](https://sttp.softwaremill.com/en/latest/other/json.html) | `jsoniter` module |
| Pekko HTTP | [pekko-http-json](https://github.com/pjfanning/pekko-http-json) |
| Akka HTTP | [akka-http-json](https://github.com/hseeberger/akka-http-json), is no longer maintained |
| [Caliban](https://github.com/ghostdogpr/caliban) | Built in |
| [smithy4s](https://github.com/disneystreaming/smithy4s) | `smithy4s-json` module |

[Scaladex](https://index.scala-lang.org/plokhotnyuk/jsoniter-scala) lists other dependents.

## Integrate yourself

Take the body as bytes, and return bytes with the `application/json` type. Here errors are plain text, so return them with the
`text/plain` type:

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
```

```scala mdoc:silent
case class Request(name: String)

case class Response(greeting: String)

implicit val requestCodec: JsonValueCodec[Request] = JsonCodecMaker.make
implicit val responseCodec: JsonValueCodec[Response] = JsonCodecMaker.make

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

Complete samples:

- [Pekko HTTP](https://github.com/pjfanning/pekko-http-json/blob/d8ca725bb5621e46c6df0c739ef83eb9f96bb3f1/pekko-http-jsoniter-scala/src/test/scala/com/github/pjfanning/pekkohttpjsoniterscala/ExampleApp.scala)
  and [Akka HTTP](https://github.com/hseeberger/akka-http-json/blob/master/akka-http-jsoniter-scala/src/test/scala/de/heikoseeberger/akkahttpjsoniterscala/ExampleApp.scala)
- [http4s](https://github.com/TechEmpower/FrameworkBenchmarks/blob/d1f960b2d4d6ea7b5c30a3ef2a8b47670f346f1c/frameworks/Scala/http4s/src/main/scala/WebServer.scala)
- [Play](https://github.com/plokhotnyuk/play/tree/master/src/main/scala/microservice), with the native transport of Netty
- [zio-http](https://github.com/TechEmpower/FrameworkBenchmarks/blob/master/frameworks/Scala/zio-http/src/main/scala/Main.scala)
- [blaze](https://github.com/TechEmpower/FrameworkBenchmarks/blob/b3a39dcd95b207cd2509d7bbf873a0dfb91097f5/frameworks/Scala/blaze/src/main/scala/Main.scala),
  [colossus](https://github.com/TechEmpower/FrameworkBenchmarks/blob/b3a39dcd95b207cd2509d7bbf873a0dfb91097f5/frameworks/Scala/colossus/src/main/scala/example/Main.scala),
  and [youi](https://github.com/TechEmpower/FrameworkBenchmarks/blob/master/frameworks/Scala/youi/src/main/scala/example/Main.scala)

## Solve common problems

- `unexpected end of input, offset: 0x00000000`: the body is empty. Check that the client sends it, and that nothing has
  read it before
- An empty body as `None`: check the length first. The codec for `Option` reads only `null` as `None`
- Unexpected errors only under load, or inside of `scan...` functions:
  [nested calls](../reference/routines.md#nested-calls) of routines
