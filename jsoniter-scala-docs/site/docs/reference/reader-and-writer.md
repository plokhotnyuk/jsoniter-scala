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
| `java.time` value [without quotes](#dates-and-times-without-quotes) | `readBytesAsInstant`, `readBytesAsLocalDate`, ... | `writeBytes` |

Values and keys can be `Boolean`, `Char`, all numeric types, `String`, `java.util.UUID`, and `java.time` types. Some values
have special methods:

| Value | Read | Write |
|---|---|---|
| `null` | `readNullOrError`, `readNullOrTokenError` | `writeNull` |
| Raw bytes of any JSON value | `readRawValAsBytes` | `writeRawVal` |
| Bytes as Base16 | `readBase16AsBytes` | `writeBase16Val` |
| Bytes as Base64 | `readBase64AsBytes`, `readBase64UrlAsBytes` | `writeBase64Val`, `writeBase64UrlVal` |
| Seconds and nanoseconds as a number | `readBigDecimal` | `writeTimestampVal` |
| The same in a string or key | `readStringAsBigDecimal`, `readKeyAsBigDecimal` | `writeTimestampValAsString`, `writeTimestampKey` |
| Bits of [`Decimal64`](decimal64.md) | `readDecimal64` | `writeDecimal64Val` |
| The same in a string or key | `readStringAsDecimal64`, `readKeyAsDecimal64` | `writeDecimal64ValAsString`, `writeDecimal64Key` |
| Any number as `Long`, `BigInteger`, or `BigDecimal` of Java | `readNumber`, `readStringAsNumber`, `readKeyAsNumber` | |
| ASCII string without escaping | | `writeNonEscapedAsciiVal`, `writeNonEscapedAsciiKey` |

- Methods for reference types take a default value, which is returned for JSON `null`
- Methods for `BigInt`, `BigDecimal`, and `Number` have versions with own limits, see [limits](security.md). The defaults are
  `JsonReader.bigIntDigitsLimit`, `JsonReader.bigDecimalMathContext`, `JsonReader.bigDecimalScaleLimit`, and
  `JsonReader.bigDecimalDigitsLimit`
- `readInt(isToken = false)` and the same versions for other numbers read a part of a string: they don't skip whitespace, and
  accept leading zeros
- `writeRawVal` and `writeNonEscapedAsciiVal` don't check their arguments, so pass only valid ones. `readRawValAsBytes`
  [doesn't validate](security.md#skipped-values-arent-validated) JSON too

## Dates and times without quotes

`readBytesAs...` and `writeBytes` are for all `java.time` types. Use them for values inside of longer strings, or to parse and
print plain text, like parameters of URLs:

```scala mdoc:silent
import java.time.LocalDate

val dateCodec = new JsonValueCodec[LocalDate] {
  def decodeValue(in: JsonReader, default: LocalDate): LocalDate = in.readBytesAsLocalDate()

  def encodeValue(x: LocalDate, out: JsonWriter): Unit = out.writeBytes(x)

  def nullValue: LocalDate = null
}

case class Interval(from: LocalDate, to: LocalDate)

val intervalCodec = new JsonValueCodec[Interval] {
  def decodeValue(in: JsonReader, default: Interval): Interval =
    if (in.isNextToken('"')) {
      val from = in.readBytesAsLocalDate()
      if (in.nextByte() != '/') in.decodeError("expected '/'")
      val to = in.readBytesAsLocalDate()
      if (in.nextByte() != '"') in.decodeError("expected '\"'")
      Interval(from, to)
    } else in.readNullOrTokenError(default, '"')

  def encodeValue(x: Interval, out: JsonWriter): Unit = out.writeNonEscapedAsciiVal(s"${x.from}/${x.to}")

  def nullValue: Interval = null
}
```

```scala mdoc
println(writeToString(LocalDate.of(2026, 12, 31))(using dateCodec))
println(readFromString("2026-12-31")(using dateCodec))
println(readFromString("\"2026-12-31/2027-01-31\"")(using intervalCodec))
```

- `readBytesAs...` don't skip whitespace, and don't accept `null`
- `readBytesAsDuration` and `readBytesAsZoneId` need the end of the input after the value
- `writeBytes` adds no quotes, commas, and indentation, so its output alone isn't valid JSON

## Structure

| Method of `JsonReader` | What it does |
|---|---|
| `isNextToken(t)` | Skips whitespace, reads the next byte, and compares it with `t` |
| `nextToken()` | Skips whitespace, then reads and returns the next byte |
| `nextByte()` | Reads and returns the next byte, without skipping of whitespace |
| `hasRemaining()` | Returns `false` at the end of the input |
| `rollbackToken()` | Returns the last byte back |
| `isCurrentToken(t)` | Compares the last read byte with `t` |
| `skip()` | Skips the next JSON value [without validation](security.md#skipped-values-arent-validated) |
| `skipToKey(key)` | Skips fields of the object until the key, returns `false` if it isn't found. The object should have at least one field: `{}` is an error |
| `setMark()`, `rollbackToMark()` | Reads the same input twice. Marks can't be nested |
| `resetMark()` | Forgets the mark. Call it when you don't roll back |

`JsonWriter` has `writeObjectStart`, `writeObjectEnd`, `writeArrayStart`, and `writeArrayEnd`.

This codec reads an object with any order of fields, and skips unknown ones. Duplicated and missing fields are errors, as in
derived codecs:

```scala mdoc:silent
case class Size(w: Int, h: Int)

val sizeCodec = new JsonValueCodec[Size] {
  def decodeValue(in: JsonReader, default: Size): Size =
    if (in.isNextToken('{')) {
      var w, h = 0
      var hasW, hasH = false
      if (!in.isNextToken('}')) {
        in.rollbackToken()
        while ({
          val len = in.readKeyAsCharBuf()
          if (in.isCharBufEqualsTo(len, "w")) {
            if (hasW) in.duplicatedKeyError(len)
            w = in.readInt()
            hasW = true
          } else if (in.isCharBufEqualsTo(len, "h")) {
            if (hasH) in.duplicatedKeyError(len)
            h = in.readInt()
            hasH = true
          } else in.skip()
          in.isNextToken(',')
        }) ()
        if (!in.isCurrentToken('}')) in.objectEndOrCommaError()
      }
      if (!hasW) in.requiredFieldError("w")
      if (!hasH) in.requiredFieldError("h")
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

## Names without allocations

`readKeyAsCharBuf` and `readStringAsCharBuf` read a key or a string to the internal buffer, and return its length. The next
read overwrites the buffer, so use it before that:

| Method | What it does |
|---|---|
| `isCharBufEqualsTo(len, s)` | Compares the buffer with the string |
| `charBufToHashCode(len)` | Returns the same hash code as `hashCode` of that string. Use it in `match` for many names |
| `readKeyAsCharBufOrNonEscapedAsciiMatch(s)` | Returns -1 if the next key is `s`. Otherwise, returns the length of the key in the buffer, which still can be equal to `s` |

The last one avoids copying to the buffer when the order of fields is known. Pass only ASCII names without characters that need
escaping, `JsonWriter.isNonEscapedAscii(ch)` checks them. `JsonReader.toHashCode(chars, len)` returns the same hash code for
your own array of chars.

## Errors

- `in.decodeError("...")` throws `JsonReaderException` with the offset, and a hex dump if it is turned on
- `out.encodeError("...")` throws `JsonWriterException`

These methods of `JsonReader` give the same messages as derived codecs:

| Method | Message |
|---|---|
| `commaError()` | `expected ','` |
| `arrayStartOrNullError()` | `expected '[' or null` |
| `arrayEndError()` | `expected ']'` |
| `arrayEndOrCommaError()` | `expected ']' or ','` |
| `objectStartOrNullError()` | `expected '{' or null` |
| `objectEndOrCommaError()` | `expected '}' or ','` |
| `requiredFieldError("x")` | `missing required field "x"` |
| `duplicatedKeyError("x")` | `duplicated field "x"` |
| `unexpectedKeyError(len)` | `unexpected field "x"` |
| `enumValueError("x")` | `illegal enum value "x"` |
| `discriminatorError()` | `illegal discriminator` |
| `discriminatorValueError("x")` | `illegal value of discriminator field "x"` |

`duplicatedKeyError`, `unexpectedKeyError`, and `enumValueError` accept the length of the name in the
[buffer](#names-without-allocations). Pass it only after `readKeyAsCharBuf` or `readStringAsCharBuf`, because `readKeyAsString`
and `readString` can leave other characters there.

## Rules for safe codecs

- Don't call `readFrom...` and `writeTo...` in codecs, they break the current reader or writer. If you need them, use
  their [`...Reentrant` versions](routines.md#nested-calls)
- Limit the number of inserts to maps and sets, see [limits](security.md)
- Don't store the reader or writer, they are reused by the next call
- Start from the code of a derived codec, which the compiler [can print](make-methods.md#print-generated-code)
