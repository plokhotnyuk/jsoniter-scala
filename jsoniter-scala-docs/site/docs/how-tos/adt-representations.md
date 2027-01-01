# Choose a representation of ADTs

JSON of other systems shows the case of an enum or a sealed trait in different ways. Find yours below.

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
```

## Find an option

```scala mdoc:silent
sealed trait Pet

object Pet {
  case class Cat(name: String) extends Pet
  case class Dog(name: String) extends Pet
}

val pet: Pet = Pet.Cat("Tom")
```

| JSON | Codec |
|---|---|
| `{"type":"Cat","name":"Tom"}` | `make` |
| `{"kind":"Cat","name":"Tom"}` | `make(CodecMakerConfig.withDiscriminatorFieldName(Some("kind")))` |
| `{"Cat":{"name":"Tom"}}` | `makeWithoutDiscriminator` |
| `{"name":"Tom","type":"Cat"}`, only for parsing | `make(CodecMakerConfig.withRequireDiscriminatorFirst(false))` |
| `{"name":"Tom"}` | [Custom codec](#work-without-any-discriminator) |

Values of discriminators can be [renamed](rename-names.md#rename-classes-in-the-discriminator).

With `withRequireDiscriminatorFirst(false)` nested objects can be scanned many times, so use it only for trusted input or
flat objects.

## Write the discriminator for a single case

A codec for one case doesn't write the discriminator, because the type is known. Pass the type of the trait, or turn it on:

```scala mdoc:silent
val catCodec: JsonValueCodec[Pet.Cat] = JsonCodecMaker.make(CodecMakerConfig.withAlwaysEmitDiscriminator(true))
```

```scala mdoc
println(writeToString(Pet.Cat("Tom"))(using catCodec))
```

## Get the discriminator from a field

When cases already have its value in a field, hide the field by `@transient`, and name cases by the same value:

```scala mdoc:silent
sealed abstract class Command(@transient val code: String)

object Command {
  @named("p") case class Ping(time: Long) extends Command("p")
  @named("m") case class Move(step: Int) extends Command("m")
}

val commandCodec: JsonValueCodec[Command] =
  JsonCodecMaker.make(CodecMakerConfig.withDiscriminatorFieldName(Some("t")))
```

```scala mdoc
println(writeToString[Command](Command.Ping(1))(using commandCodec))
```

## Accept unknown cases

New types of events shouldn't break old clients. Look at the discriminator first, and parse only known ones:

```scala mdoc:silent
sealed trait Event

object Event {
  case class Created(id: Int) extends Event
  case class Deleted(id: Int) extends Event
  case class Unknown(kind: String) extends Event
}

implicit val eventCodec: JsonValueCodec[Event] = new JsonValueCodec[Event] {
  private val codec: JsonValueCodec[Event] = JsonCodecMaker.make(CodecMakerConfig.withRequireDiscriminatorFirst(false))
  private val known = Set("Created", "Deleted")

  def decodeValue(in: JsonReader, default: Event): Event = {
    in.setMark()
    if (in.isNextToken('{')) {
      if (!in.skipToKey("type")) in.requiredFieldError("type")
      val kind = in.readString(null)
      in.rollbackToMark()
      if (known(kind)) codec.decodeValue(in, default)
      else {
        in.skip()
        Event.Unknown(kind)
      }
    } else {
      in.resetMark()
      in.readNullOrTokenError(default, '{')
    }
  }

  def encodeValue(x: Event, out: JsonWriter): Unit = codec.encodeValue(x, out)

  def nullValue: Event = null
}

implicit val eventsCodec: JsonValueCodec[List[Event]] = JsonCodecMaker.make
```

```scala mdoc
println(readFromString[List[Event]]("""[{"type":"Created","id":1},{"type":"Renamed","id":1,"name":"x"}]"""))
```

`Unknown` keeps only the type, so don't write it back. To forward such events, keep them [as raw bytes](raw-json.md).

## Work without any discriminator

Some APIs return different objects for success and failure. Select the codec by a field that only one of them has:

```scala mdoc:silent
sealed trait Response

object Response {
  case class Order(id: Long, total: BigDecimal) extends Response
  case class Error(status: String, reason: String) extends Response
}

implicit val responseCodec: JsonValueCodec[Response] = new JsonValueCodec[Response] {
  private val orderCodec: JsonValueCodec[Response.Order] = JsonCodecMaker.make
  private val errorCodec: JsonValueCodec[Response.Error] = JsonCodecMaker.make

  def decodeValue(in: JsonReader, default: Response): Response = {
    in.setMark()
    if (in.isNextToken('{')) {
      val isError = in.skipToKey("reason")
      in.rollbackToMark()
      if (isError) errorCodec.decodeValue(in, null)
      else orderCodec.decodeValue(in, null)
    } else {
      in.resetMark()
      in.readNullOrTokenError(default, '{')
    }
  }

  def encodeValue(x: Response, out: JsonWriter): Unit = x match {
    case o: Response.Order => orderCodec.encodeValue(o, out)
    case e: Response.Error => errorCodec.encodeValue(e, out)
  }

  def nullValue: Response = null
}
```

```scala mdoc
println(readFromString[Response]("""{"id":1,"total":9.95}"""))
println(readFromString[Response]("""{"status":"error","reason":"No money"}"""))
println(writeToString[Response](Response.Order(1, 9.95)))
```

The object is read twice, and is held in the buffer until the second reading. In the same way you can select a codec by
different discriminator fields, or by a nested one: call `isNextToken('{')` and `skipToKey` again.
