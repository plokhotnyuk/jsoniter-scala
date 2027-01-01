# Define codecs for unions, opaque, and refined types

Accept only allowed values when JSON is parsed, and keep their precise types in your code.

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
```

```scala mdoc:silent
val shortErrors = ReaderConfig.withAppendHexDumpToParseException(false)
```

## Unions of literals

They are derived, and other values are errors:

```scala mdoc:silent
type Side = "buy" | "sell"

implicit val sidesCodec: JsonValueCodec[List[Side]] = JsonCodecMaker.make
```

```scala mdoc:crash
readFromString[List[Side]]("""["buy","hold"]""", shortErrors)
```

## Unions of different types

- `Int | String`: choose by [the next token](../tutorials/custom-codecs.md#choose-by-the-next-token)
- `Either[Int, String]`: the same, because a derived codec writes it as an ADT with `Left` and `Right` cases
- Unions of classes: choose [by a field](adt-representations.md#work-without-any-discriminator), or replace the union by an
  enum
- Types with the same first character, like numbers: try the first one, and return back if it fails

```scala mdoc:silent
type Number = Long | BigDecimal

implicit val numberCodec: JsonValueCodec[Number] = new JsonValueCodec[Number] {
  def decodeValue(in: JsonReader, default: Number): Number = {
    in.setMark()
    try {
      val x = in.readLong()
      in.resetMark()
      x
    } catch {
      case _: JsonReaderException =>
        in.rollbackToMark()
        in.readBigDecimal(null)
    }
  }

  def encodeValue(x: Number, out: JsonWriter): Unit = x match {
    case l: Long => out.writeVal(l)
    case d: BigDecimal => out.writeVal(d)
  }

  def nullValue: Number = 0L
}

implicit val numbersCodec: JsonValueCodec[List[Number]] = JsonCodecMaker.make
```

```scala mdoc
println(readFromString[List[Number]]("[1,1.5]"))
```

An exception is slower than parsing of a number, so try the most frequent type first.

## Convert from another type

For types of other libraries, and for types with checks, convert values of a derived codec. Report illegal values by
`decodeError`, to add the position:

```scala mdoc:silent
def convert[A, B](codec: JsonValueCodec[A])(from: A => Either[String, B])(to: B => A): JsonValueCodec[B] =
  new JsonValueCodec[B] {
    def decodeValue(in: JsonReader, default: B): B =
      from(codec.decodeValue(in, codec.nullValue)).fold(in.decodeError, identity)

    def encodeValue(x: B, out: JsonWriter): Unit = codec.encodeValue(to(x), out)

    def nullValue: B = null.asInstanceOf[B]
  }

implicit val uriCodec: JsonValueCodec[java.net.URI] = convert(JsonCodecMaker.make[String]) { s =>
  try Right(java.net.URI.create(s))
  catch { case _: IllegalArgumentException => Left("illegal URI") }
}(_.toString)
```

```scala mdoc
println(readFromString[java.net.URI]("\"https://example.com/a?b=1\""))
```

```scala mdoc:crash
readFromString[java.net.URI]("\"a b\"", shortErrors)
```

In the same way write a class as an array, by converting it from a tuple:

```scala mdoc:silent
case class Point(x: Double, y: Double)

implicit val pointCodec: JsonValueCodec[Point] =
  convert(JsonCodecMaker.make[(Double, Double)])(t => Right(Point(t._1, t._2)))(p => (p.x, p.y))
```

```scala mdoc
println(writeToString(Point(49.84, 24.03)))
```

[A codec without the tuple](../reference/reader-and-writer.md#codec-for-values) is longer, but creates fewer objects.

JSON `null` is an error for these codecs. Use `Option` for fields that can be `null`.

## Opaque types with checks

Derived codecs read opaque types without your checks. Define a codec in the companion, so it is always found:

```scala mdoc:silent
object Types {
  opaque type Port = Int

  object Port {
    def from(x: Int): Either[String, Port] = if (x > 0 && x < 65536) Right(x) else Left("illegal port")

    implicit val portCodec: JsonValueCodec[Port] = new JsonValueCodec[Port] {
      def decodeValue(in: JsonReader, default: Port): Port = from(in.readInt()).fold(in.decodeError, identity)

      def encodeValue(x: Port, out: JsonWriter): Unit = out.writeVal(x)

      def nullValue: Port = 0
    }
  }
}

case class Server(host: String, port: Types.Port)

implicit val serverCodec: JsonValueCodec[Server] = JsonCodecMaker.make
```

```scala mdoc:crash
readFromString[Server]("""{"host":"localhost","port":70000}""", shortErrors)
```

Derive codecs of classes with such fields [outside of that object](../project/known-issues.md#codecs-of-opaque-types-arent-used-in-their-scope).

## Libraries of refined types

- [iron](https://github.com/Iltotore/iron) has the `iron-jsoniter` module. Import its codecs, because without them
  [checks are skipped](../project/known-issues.md#constraints-of-opaque-types-arent-checked)
- [neotype](https://github.com/kitlangton/neotype) has the `neotype-jsoniter` module
