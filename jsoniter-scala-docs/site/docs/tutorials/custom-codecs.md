# Write custom value and key codecs

Handle JSON that can't be derived: bytes as text, unions, your own collections, and compound keys of maps.

Before that, check [options](../reference/codec-options.md) and [annotations](../reference/annotations.md): they are enough
for most cases. Dependencies are the same as in [Getting started](getting-started.md).

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._

val shortErrors = ReaderConfig.withAppendHexDumpToParseException(false)
```

## Replace the representation of a type

By default, an array of bytes is a JSON array of numbers. A Base64 string is shorter:

```scala mdoc:silent
case class Attachment(name: String, content: Array[Byte])

implicit val base64Codec: JsonValueCodec[Array[Byte]] = new JsonValueCodec[Array[Byte]] {
  def decodeValue(in: JsonReader, default: Array[Byte]): Array[Byte] = in.readBase64AsBytes(default)

  def encodeValue(x: Array[Byte], out: JsonWriter): Unit = out.writeBase64Val(x, doPadding = true)

  def nullValue: Array[Byte] = null
}

implicit val attachmentCodec: JsonValueCodec[Attachment] = JsonCodecMaker.make
```

```scala mdoc
println(writeToString(Attachment("hi.txt", "Hello".getBytes)))
```

- `decodeValue` reads one value. `default` is a value to return for JSON `null`
- `encodeValue` writes one value
- `nullValue` is an initial value for variables, and usually is `null`, or `0` for numbers. Return an empty value for
  collections and options, because it's used when their fields are missing

Derived codecs find `base64Codec` in the scope by its type.

## Choose by the next token

A field can be a number or a string. Look at the first byte, return it back, and read the value:

```scala mdoc:silent
type Id = Either[Int, String]

implicit val idCodec: JsonValueCodec[Id] = new JsonValueCodec[Id] {
  def decodeValue(in: JsonReader, default: Id): Id = {
    val isString = in.isNextToken('"')
    in.rollbackToken()
    if (isString) Right(in.readString(null))
    else Left(in.readInt())
  }

  def encodeValue(x: Id, out: JsonWriter): Unit = x match {
    case Left(i) => out.writeVal(i)
    case Right(s) => out.writeVal(s)
  }

  def nullValue: Id = null
}

implicit val idsCodec: JsonValueCodec[List[Id]] = JsonCodecMaker.make
```

```scala mdoc
println(readFromString[List[Id]]("""[1,"two"]"""))
```

In Scala 3 [union types](../how-tos/unions-and-refined-types.md) like `Int | String` work too.

## Validate values

Report your own errors by `decodeError`, it adds the position:

```scala mdoc:silent
case class Percent(value: Int)

implicit val percentCodec: JsonValueCodec[Percent] = new JsonValueCodec[Percent] {
  def decodeValue(in: JsonReader, default: Percent): Percent = {
    val x = in.readInt()
    if (x < 0 || x > 100) in.decodeError("expected percent from 0 to 100")
    Percent(x)
  }

  def encodeValue(x: Percent, out: JsonWriter): Unit = out.writeVal(x.value)

  def nullValue: Percent = null
}
```

```scala mdoc:crash
readFromString[Percent]("146", shortErrors)
```

## Reuse codecs of other types

Some APIs send a single value instead of an array with one element. This codec reads both, for any type of elements that
has a codec:

```scala mdoc:silent
def oneOrMany[A](codec: JsonValueCodec[A], listCodec: JsonValueCodec[List[A]]): JsonValueCodec[List[A]] =
  new JsonValueCodec[List[A]] {
    def decodeValue(in: JsonReader, default: List[A]): List[A] = {
      val isArray = in.isNextToken('[')
      in.rollbackToken()
      if (isArray) listCodec.decodeValue(in, default)
      else codec.decodeValue(in, codec.nullValue) :: Nil
    }

    def encodeValue(x: List[A], out: JsonWriter): Unit = listCodec.encodeValue(x, out)

    def nullValue: List[A] = Nil
  }

case class Message(to: List[String])

implicit val messageCodec: JsonValueCodec[Message] = {
  implicit val stringsCodec: JsonValueCodec[List[String]] =
    oneOrMany(JsonCodecMaker.make, JsonCodecMaker.make[List[String]])
  JsonCodecMaker.make
}
```

```scala mdoc
println(readFromString[Message]("""{"to":"ann"}"""))
println(readFromString[Message]("""{"to":["ann","bob"]}"""))
```

## Write a codec for keys

Keys of JSON objects are strings, so types like tuples need a rule how to write them. `JsonKeyCodec` defines it:

```scala mdoc:silent
type Cell = (Int, Int)

implicit val cellCodec: JsonKeyCodec[Cell] = new JsonKeyCodec[Cell] {
  def decodeKey(in: JsonReader): Cell = in.readKeyAsString() match {
    case s"$x:$y" => (toInt(in, x), toInt(in, y))
    case _ => in.decodeError("expected 'x:y' key")
  }

  def encodeKey(x: Cell, out: JsonWriter): Unit = out.writeKey(s"${x._1}:${x._2}")

  private def toInt(in: JsonReader, s: String): Int = s.toIntOption.getOrElse(in.decodeError("expected 'x:y' key"))
}

implicit val boardCodec: JsonValueCodec[Map[Cell, String]] = JsonCodecMaker.make
```

```scala mdoc
println(writeToString(Map((1, 2) -> "X", (0, 0) -> "O")))
println(readFromString[Map[Cell, String]]("""{"5:7":"X"}"""))
```

```scala mdoc:crash
readFromString[Map[Cell, String]]("""{"5-7":"X"}""", shortErrors)
```

See [the reference](../reference/reader-and-writer.md) for all methods, codecs of JSON objects, and
[rules for safe codecs](../reference/reader-and-writer.md#rules-for-safe-codecs).

## Challenge

- **Warm-up.** Write a codec for `Boolean` that speaks like people: `"yes"` and `"no"`
- **Twist.** Write a codec for `Long` that writes values above 2^53 as strings, and others as numbers, to keep them exact in
  JavaScript. It should read both forms. Then compare it with
  [this one](../how-tos/numbers-as-strings.md#keep-large-numbers-exact-in-javascript)
- **Boss level.** Set up a chess board: keys should look like `"e4"`, and `"z9"` should be an error

<details>
<summary>Show a solution of the boss level</summary>

```scala mdoc:silent
case class Square(file: Char, rank: Int)

implicit val squareCodec: JsonKeyCodec[Square] = new JsonKeyCodec[Square] {
  def decodeKey(in: JsonReader): Square = {
    val s = in.readKeyAsString()
    if (s.length != 2 || s(0) < 'a' || s(0) > 'h' || s(1) < '1' || s(1) > '8') in.decodeError("expected a square from a1 to h8")
    Square(s(0), s(1) - '0')
  }

  def encodeKey(x: Square, out: JsonWriter): Unit = out.writeKey(s"${x.file}${x.rank}")
}

implicit val chessCodec: JsonValueCodec[Map[Square, String]] = JsonCodecMaker.make
```

```scala mdoc
println(writeToString(Map(Square('e', 1) -> "♔", Square('d', 8) -> "♛")))
```

```scala mdoc:crash
readFromString[Map[Square, String]]("""{"z9":"♞"}""", shortErrors)
```

</details>
