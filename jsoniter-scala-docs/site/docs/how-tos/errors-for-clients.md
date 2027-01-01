# Report errors to API clients

Return a clear response with the 400 status, without private data and names of your classes.

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
```

```scala mdoc:silent
case class Address(city: String, house: Int)

case class User(name: String, address: Address)

implicit val userCodec: JsonValueCodec[User] = JsonCodecMaker.make

val config = ReaderConfig.withAppendHexDumpToParseException(false)
```

## Return the reason and offset

```scala mdoc:silent
def parse(body: Array[Byte]): Either[String, User] =
  try Right(readFromArray[User](body, config))
  catch { case ex: JsonReaderException => Left(ex.getMessage) }
```

```scala mdoc
println(parse("""{"name":"Ann","address":{"city":"Lviv","house":"x"}}""".getBytes))
println(parse("""{"name":"Ann"}""".getBytes))
println(parse(Array.emptyByteArray))
```

Messages can have names of JSON fields and illegal values of enums, but not names of types or classes. Other values from the
input are only in the hex dump, which is turned off here. `unexpected end of input` with the zero offset means an empty body.

Catch only `JsonReaderException`. Others, like `IOException`, aren't faults of the client.

## Tell the line and column

The offset is the position of a byte from 0, in hexadecimal. Editors show lines, so convert it for people who write JSON by
hand:

```scala mdoc:silent
def position(body: Array[Byte], message: String): Option[(Int, Int)] =
  "offset: 0x([0-9a-f]+)".r.findFirstMatchIn(message).map { m =>
    val before = new String(body, 0, Math.min(Integer.parseInt(m.group(1), 16), body.length), "UTF-8")
    (before.count(_ == '\n') + 1, before.length - before.lastIndexOf('\n'))
  }

val body = "{\n  \"name\": \"Ann\",\n  \"address\": 1\n}".getBytes
```

```scala mdoc
println(parse(body).left.toOption.flatMap(position(body, _)))
```

## Show all errors with paths

jsoniter-scala stops at the first error, and has no path to the field, because collecting it would slow down parsing of
valid messages. When clients need that, parse the same body again by circe, only after an error:

```scala mdoc:silent
import com.github.plokhotnyuk.jsoniter_scala.circe.JsoniterScalaCodec._
import io.circe._
import io.circe.generic.semiauto._

implicit val addressDecoder: Decoder[Address] = deriveDecoder
implicit val userDecoder: Decoder[User] = deriveDecoder

def illegalFields(body: Array[Byte]): List[String] =
  try {
    val json = readFromArray[Json](body, config)
    Decoder[User].decodeAccumulating(json.hcursor)
      .fold(_.toList.map(_.pathToRootString.getOrElse("")), _ => Nil)
  } catch { case _: JsonReaderException => Nil }
```

```scala mdoc
println(illegalFields("""{"name":1,"address":{"city":"Lviv","house":"x"}}""".getBytes))
```

Return only paths, because messages of circe can have names of your types. If the list is empty, then return the first
error. Such parsing is slower, so limit the rate of illegal requests.

## Find a problem in development

Keep the hex dump, and increase it by `withHexDumpSize`. To see which code called the parser, turn on
`withThrowReaderExceptionWithStackTrace(true)`.
