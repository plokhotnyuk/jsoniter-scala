# Read and write numbers as strings

APIs send numbers in strings to keep digits in JavaScript, or just by mistake.

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
```

## Choose by what you need

| Input | Output | How |
|---|---|---|
| `"1"` | `"1"` | `@stringified` for a field |
| `1` or `"1"` | `1` | `withAllowStringifiedNumbers(true)` |
| `1` or `"1"` | `1`, or `"1"` for large ones | [Custom codec](#keep-large-numbers-exact-in-javascript) |

```scala mdoc:silent
case class Coin(@stringified id: Long, price: BigDecimal)

implicit val coinCodec: JsonValueCodec[Coin] = JsonCodecMaker.make
```

```scala mdoc
println(writeToString(Coin(1, 0.5)))
```

## Accept both forms

```scala mdoc:silent
case class Item(id: Int, sizes: List[Double])

val bothCodec: JsonValueCodec[Item] = JsonCodecMaker.make(CodecMakerConfig.withAllowStringifiedNumbers(true))
```

```scala mdoc
println(readFromString("""{"id":"1","sizes":[1.5,"2.5"]}""")(using bothCodec))
```

For integers that are sent as `1.0` or `1e3`, turn on `withAllowDecimalNotationForIntegers`. Both options make parsing
slower.

## Keep large numbers exact in JavaScript

JavaScript rounds integers above 2^53. This codec writes only them as strings, and reads both forms:

```scala mdoc:silent
val longCodec: JsonValueCodec[Long] = new JsonValueCodec[Long] {
  def decodeValue(in: JsonReader, default: Long): Long = {
    val isString = in.isNextToken('"')
    in.rollbackToken()
    if (isString) in.readStringAsLong()
    else in.readLong()
  }

  def encodeValue(x: Long, out: JsonWriter): Unit =
    if (Math.abs(x) <= 9007199254740991L && x != Long.MinValue) out.writeVal(x)
    else out.writeValAsString(x)

  def nullValue: Long = 0
}

val longsCodec: JsonValueCodec[List[Long]] = {
  implicit val implicitLongCodec: JsonValueCodec[Long] = longCodec
  JsonCodecMaker.make
}
```

```scala mdoc
println(writeToString(List(1L, 9007199254740993L))(using longsCodec))
println(readFromString("""["1",2]""")(using longsCodec))
```

## Read a number or a string to a string

A field can be a number in one message, and a string in another. When you only store it, convert the number.
Its text can change: `1e2` becomes `1E+2`. To keep any value as is, use [raw JSON](raw-json.md).

```scala mdoc:silent
case class Tag(value: String)

implicit val tagCodec: JsonValueCodec[Tag] = new JsonValueCodec[Tag] {
  def decodeValue(in: JsonReader, default: Tag): Tag = {
    val isString = in.isNextToken('"')
    in.rollbackToken()
    Tag {
      if (isString) in.readString(null)
      else in.readBigDecimal(null).toString
    }
  }

  def encodeValue(x: Tag, out: JsonWriter): Unit = out.writeVal(x.value)

  def nullValue: Tag = null
}

implicit val tagsCodec: JsonValueCodec[List[Tag]] = JsonCodecMaker.make
```

```scala mdoc
println(readFromString[List[Tag]]("""["a",10.50]"""))
```
