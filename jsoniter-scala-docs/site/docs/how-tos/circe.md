# Speed up circe

Move from circe step by step. Each step is useful alone.

## Step 1: replace the parser and printer

Codecs of circe stay the same. Add the `jsoniter-scala-circe` module, and replace calls:

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.circe.JsoniterScalaCodec._
import com.github.plokhotnyuk.jsoniter_scala.core._
import io.circe._
import io.circe.generic.semiauto._
import io.circe.syntax._

case class Device(id: Int, model: String)

implicit val deviceCodec: Codec[Device] = deriveCodec

def decode(bytes: Array[Byte]): Either[Throwable, Device] =
  try readFromArray[Json](bytes).as[Device]
  catch { case ex: JsonReaderException => Left(ex) }

def encode(x: Device): Array[Byte] = writeToArray(x.asJson)
```

```scala mdoc
println(new String(encode(Device(1, "HTC One X"))))
println(decode(encode(Device(1, "HTC One X"))))
```

See [all replacements](../reference/circe.md#replace-the-parser-and-printer), and
[differences for some inputs](../reference/circe.md#differences-from-circe). Nothing is replaced automatically: calls of
`io.circe.parser` and `noSpaces` that you leave work as before.

## Step 2: replace codecs of numbers and dates

Import `CirceCodecs._` where codecs are derived, see [the reference](../reference/circe.md#import-faster-codecs).

After 2 steps it is 1.7 times faster on average in
[our real-world benchmarks](../reference/circe.md). The AST is still created for each message.

## Step 3: derive codecs for hot messages

Codecs without the AST are several times faster than the booster. `makeCirceLike` gives the same JSON as derivation of
circe, [with few exceptions](../reference/make-methods.md#things-to-know), and also accepts duplicated fields:

```scala mdoc:silent
import com.github.plokhotnyuk.jsoniter_scala.macros._

sealed trait Event

object Event {
  case class Created(id: Int, note: Option[String]) extends Event
  case object Closed extends Event
}

val eventsCodec: JsonValueCodec[List[Event]] = JsonCodecMaker.makeCirceLike
```

```scala mdoc
println(writeToString(List[Event](Event.Created(1, None), Event.Closed))(using eventsCodec))
```

Compare results with circe in tests for your messages. When clients accept shorter JSON, replace `makeCirceLike` by `make`.

## Keep circe where it is better

It suits JSON that you explore or transform without classes. The same AST can be
[a field of your classes](schemaless-json.md#mix-with-your-classes).
