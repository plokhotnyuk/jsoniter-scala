# JsonReader and JsonWriter

Custom codecs read tokens from `JsonReader` and write them to `JsonWriter`. Write a codec by hand only when
[options](codec-options.md) and [annotations](annotations.md) can't give the JSON that you need.

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
```

## Codec for values

`JsonValueCodec` has 3 methods. This one stores a point as a JSON array:

```scala mdoc:silent
case class Point(x: Double, y: Double)

implicit val pointCodec: JsonValueCodec[Point] = new JsonValueCodec[Point] {
  def decodeValue(in: JsonReader, default: Point): Point =
    if (in.isNextToken('[')) {
      val x = in.readDouble()
      if (!in.isNextToken(',')) in.commaError()
      val y = in.readDouble()
      if (!in.isNextToken(']')) in.arrayEndError()
      Point(x, y)
    } else in.readNullOrTokenError(default, '[')

  def encodeValue(p: Point, out: JsonWriter): Unit = {
    out.writeArrayStart()
    out.writeVal(p.x)
    out.writeVal(p.y)
    out.writeArrayEnd()
  }

  def nullValue: Point = null
}
```

Derived codecs use implicit custom ones:

```scala mdoc:silent
case class Shape(name: String, points: List[Point])

implicit val shapeCodec: JsonValueCodec[Shape] = JsonCodecMaker.make
```

```scala mdoc
println(writeToString(Shape("line", List(Point(0, 0), Point(1.5, 2)))))
println(readFromString[Shape]("""{"name":"dot","points":[[1,2]]}"""))
```

- `decodeValue` should read exactly one JSON value. `default` is returned for JSON `null`, and it is an error if
  `default` is `null`
- `encodeValue` should write exactly one JSON value. Commas and colons are written automatically
- `nullValue` is the initial value of variables for fields of this type

## Codec for keys of maps

```scala mdoc:silent
case class UserId(value: Long)

implicit val userIdKeyCodec: JsonKeyCodec[UserId] = new JsonKeyCodec[UserId] {
  def decodeKey(in: JsonReader): UserId = UserId(in.readKeyAsLong())

  def encodeKey(id: UserId, out: JsonWriter): Unit = out.writeKey(id.value)
}

implicit val usersByIdCodec: JsonValueCodec[Map[UserId, String]] = JsonCodecMaker.make
```

```scala mdoc
println(writeToString(Map(UserId(1) -> "John")))
```

`JsonCodec` combines both traits. Prefer separate codecs for JDK 22 and for versions before 21.0.8, including JDK 11 and 17,
where it can slow down programs with many threads because of [an issue](https://bugs.openjdk.org/browse/JDK-8180450), that
is fixed in later versions.

## Values

Names of methods are made from the JSON form and the type:

| JSON | Read | Write |
|---|---|---|
| Value | `readInt`, `readString`, ... | `writeVal` |
| Number or boolean in a string | `readStringAsInt`, ... | `writeValAsString` |
| Key of an object | `readKeyAsInt`, `readKeyAsString`, ... | `writeKey` |

They support `Boolean`, all numeric types, `String`, `java.util.UUID`, and `java.time` types. Some values have special
methods:

| Value | Read | Write |
|---|---|---|
| `null` | `readNullOrError`, `readNullOrTokenError` | `writeNull` |
| Raw bytes of any JSON value | `readRawValAsBytes` | `writeRawVal` |
| Bytes as Base16 | `readBase16AsBytes` | `writeBase16Val` |
| Bytes as Base64 | `readBase64AsBytes`, `readBase64UrlAsBytes` | `writeBase64Val`, `writeBase64UrlVal` |
| Seconds and nanoseconds as a number | `readBigDecimal` | `writeTimestampVal` |
| Bits of [`Decimal64`](decimal64.md) | `readDecimal64` | `writeDecimal64Val` |
| ASCII string without escaping | | `writeNonEscapedAsciiVal`, `writeNonEscapedAsciiKey` |

- Methods for reference types take a default value, that is returned for JSON `null`
- Methods for `BigInt` and `BigDecimal` have versions with own limits, see [limits](security.md)
- `writeRawVal` and `writeNonEscapedAsciiVal` don't check their arguments, so pass only valid ones. `readRawValAsBytes`
  [doesn't validate](security.md#skipped-values-arent-validated) JSON too

## Structure

| Method of `JsonReader` | What it does |
|---|---|
| `isNextToken(t)` | Skips whitespace, reads the next byte, and compares it with `t` |
| `nextToken()` | Skips whitespace, then reads and returns the next byte |
| `rollbackToken()` | Returns the last byte back |
| `isCurrentToken(t)` | Compares the last read byte with `t` |
| `skip()` | Skips the next JSON value [without validation](security.md#skipped-values-arent-validated) |
| `skipToKey(key)` | Skips fields of the object until the key, returns `false` if it isn't found |
| `setMark()`, `rollbackToMark()` | Reads the same input twice. Marks can't be nested |
| `resetMark()` | Forgets the mark. Call it when you don't roll back |

`JsonWriter` has `writeObjectStart`, `writeObjectEnd`, `writeArrayStart`, and `writeArrayEnd`.

This codec reads an object with any order of fields, and skips unknown ones:

```scala mdoc:silent
case class Size(w: Int, h: Int)

val sizeCodec = new JsonValueCodec[Size] {
  def decodeValue(in: JsonReader, default: Size): Size =
    if (in.isNextToken('{')) {
      var w, h = 0
      if (!in.isNextToken('}')) {
        in.rollbackToken()
        while ({
          val len = in.readKeyAsCharBuf()
          if (in.isCharBufEqualsTo(len, "w")) w = in.readInt()
          else if (in.isCharBufEqualsTo(len, "h")) h = in.readInt()
          else in.skip()
          in.isNextToken(',')
        }) ()
        if (!in.isCurrentToken('}')) in.objectEndOrCommaError()
      }
      Size(w, h)
    } else in.readNullOrTokenError(default, '{')

  def encodeValue(x: Size, out: JsonWriter): Unit = {
    out.writeObjectStart()
    out.writeNonEscapedAsciiKey("w")
    out.writeVal(x.w)
    out.writeNonEscapedAsciiKey("h")
    out.writeVal(x.h)
    out.writeObjectEnd()
  }

  def nullValue: Size = null
}
```

```scala mdoc
println(readFromString("""{"h":2,"unit":"px","w":1}""")(using sizeCodec))
println(writeToString(Size(1, 2))(using sizeCodec))
```

## Errors

- `in.decodeError("...")` throws `JsonReaderException` with the offset, and a hex dump if it is turned on
- `out.encodeError("...")` throws `JsonWriterException`
- Methods like `commaError()` or `requiredFieldError("name")` give the same messages as derived codecs

## Rules for safe codecs

- Don't call `readFrom...` and `writeTo...` in codecs, they break the current reader or writer. If you need them, use
  their [`...Reentrant` versions](routines.md#nested-calls)
- Limit the number of inserts to maps and sets, see [limits](security.md)
- Don't store the reader or writer, they are reused by the next call
- Start from the code of a derived codec, that the compiler [can print](make-methods.md#print-generated-code)
