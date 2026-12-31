# Use the derives keyword

Keep a codec together with the definition of a Scala 3 type, so it is found without imports.

## Add dependencies

Unlike in other tutorials, the macros module is needed in runtime too, so don't use "provided" and similar scopes:

```scala mdoc:directives
//> using scala 3
//> using dep com.github.plokhotnyuk.jsoniter-scala::jsoniter-scala-core::@VERSION@
//> using dep com.github.plokhotnyuk.jsoniter-scala::jsoniter-scala-macros::@VERSION@
```

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
```

## Derive

```scala mdoc:silent
case class Song(title: String, seconds: Int)

case class Playlist(name: String, songs: List[Song]) derives ConfiguredJsonValueCodec
```

```scala mdoc
println(writeToString(Playlist("Morning", List(Song("Intro", 63)))))
```

`Song` is nested, so it doesn't need the keyword. Use it only for types that you parse and serialize directly, because each
usage generates a separate codec.

## Configure

Define `inline given CodecMakerConfig` before types that should use it:

```scala mdoc:silent
object Api {
  inline given CodecMakerConfig = CodecMakerConfig
    .withFieldNameMapper(JsonCodecMaker.enforce_snake_case)
    .withDiscriminatorFieldName(Some("kind"))

  enum Shape derives ConfiguredJsonValueCodec:
    case Circle(outerRadius: Double)
    case Square(@named("side") sideLength: Double)
}
```

```scala mdoc
println(writeToString[Api.Shape](Api.Shape.Circle(1.5)))
println(writeToString[Api.Shape](Api.Shape.Square(2)))
```

The type is passed explicitly, because the codec is for `Shape`, not for `Shape.Circle`. Annotations have priority over
the configuration.

## Replace a nested codec

Implicit codecs from the scope are used for nested types, as in `make` calls:

```scala mdoc:silent
object Store {
  opaque type Cents = Long

  object Cents {
    def apply(x: Long): Cents = x

    given JsonValueCodec[Cents] = new JsonValueCodec[Cents] {
      def decodeValue(in: JsonReader, default: Cents): Cents = (in.readBigDecimal(null) * 100).toLongExact
      def encodeValue(x: Cents, out: JsonWriter): Unit = out.writeVal(BigDecimal(x, 2))
      def nullValue: Cents = 0L
    }
  }
}

case class Product(name: String, price: Store.Cents) derives ConfiguredJsonValueCodec
```

```scala mdoc
println(writeToString(Product("Whisk", Store.Cents(450))))
println(readFromString[Product]("""{"name":"Whisk","price":4.5}"""))
```

Define such classes outside of the object with the opaque type. Inside it, `Cents` is just `Long` for the compiler, so the
codec of `Cents` isn't used.

## Decide if you need it

| | `derives` | `given ... = JsonCodecMaker.make` |
|---|---|---|
| Place | Definition of the type | Anywhere |
| Types of other libraries | No | Yes |
| Several codecs of one type | No | Yes |
| Macros module in runtime | Required | Not needed |
| Additional cost | One wrapper object per codec | None |

## Challenge

Move `inline given CodecMakerConfig` below `enum Shape`, and check if JSON changes.
