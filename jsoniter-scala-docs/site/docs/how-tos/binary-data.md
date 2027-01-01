# Use Base16 and Base64 for bytes

By default, an array of bytes is written as an array of numbers. For random bytes Base64 is 2.7 times shorter, and Base16
is 1.8 times shorter.

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
```

```scala mdoc:silent
case class Bytes(value: Array[Byte])

def bytesCodec(read: (JsonReader, Array[Byte]) => Array[Byte], write: (JsonWriter, Array[Byte]) => Unit) =
  new JsonValueCodec[Bytes] {
    def decodeValue(in: JsonReader, default: Bytes): Bytes = Bytes(read(in, null))

    def encodeValue(x: Bytes, out: JsonWriter): Unit = write(out, x.value)

    def nullValue: Bytes = null
  }

val base64 = bytesCodec(_.readBase64AsBytes(_), _.writeBase64Val(_, doPadding = true))
val base64Url = bytesCodec(_.readBase64UrlAsBytes(_), _.writeBase64UrlVal(_, doPadding = false))
val base16 = bytesCodec(_.readBase16AsBytes(_), _.writeBase16Val(_, lowerCase = true))

val bytes = Bytes(Array(1, -1, -2, 62))
```

```scala mdoc
println(writeToString(bytes.value)(using JsonCodecMaker.make))
println(writeToString(bytes)(using base64))
println(writeToString(bytes)(using base64Url))
println(writeToString(bytes)(using base16))
```

| Encoding | Use it for |
|---|---|
| Base64 | Files, images, and other large data |
| Base64 URL | Tokens and identifiers that are also used in URLs |
| Base16 | Hashes and short binary values that people read |

For all arrays of bytes in your classes, define an implicit codec for `Array[Byte]`, as in
[the tutorial](../tutorials/custom-codecs.md#replace-the-representation-of-a-type). To convert only some fields, wrap them
by a class like `Bytes`.

Illegal digits are errors:

```scala mdoc:crash
readFromString("\"0g\"", ReaderConfig.withAppendHexDumpToParseException(false))(using base16)
```

Escaped characters, like `\/` in Base64, [aren't supported](../project/known-issues.md#escaped-characters-arent-parsed-for-some-types).

Long arrays of `Float` and other numbers can be written as Base64 too, see [an example](performance.md#make-messages-shorter).
