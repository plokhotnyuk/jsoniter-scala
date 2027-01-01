# Parsing and serialization routines

All routines are in the `com.github.plokhotnyuk.jsoniter_scala.core` package. They take an implicit `JsonValueCodec`, and
an optional [runtime configuration](runtime-configuration.md) as the last argument.

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._

case class Device(id: Int, model: String)

implicit val deviceCodec: JsonValueCodec[Device] = JsonCodecMaker.make
```

## Which one to choose

| Data | Parse | Serialize |
|---|---|---|
| `Array[Byte]` | `readFromArray` | `writeToArray` |
| Part of `Array[Byte]` | `readFromSubArray` | `writeToSubArray` |
| `java.nio.ByteBuffer` | `readFromByteBuffer` | `writeToByteBuffer` |
| `java.io.InputStream`, `java.io.OutputStream` | `readFromStream` | `writeToStream` |
| `String` | `readFromString` | `writeToString` |
| Stream of JSON values | `scanJsonValuesFromStream` | |
| Stream with one JSON array | `scanJsonArrayFromStream` | |

Prefer bytes to strings: they are parsed and serialized without conversion. Bytes should be in UTF-8, which is validated.

```scala mdoc:silent
val bytes = writeToArray(Device(1, "HTC One X"))
```

```scala mdoc
println(readFromArray[Device](bytes))
```

## Streams

- `readFromStream` and `writeToStream` have own buffers, so don't wrap streams by buffered ones, except for writing of
  many small values. They don't close streams
- `writeToStream` writes by parts, so a part of JSON can be already written when it throws an exception

`scan...` routines pass values to a function one by one, without holding all of them in memory. The function returns
`false` to stop:

```scala mdoc:silent
import java.io.ByteArrayInputStream

val values = new ByteArrayInputStream("""{"id":1,"model":"A"} {"id":2,"model":"B"}""".getBytes)
val array = new ByteArrayInputStream("""[{"id":3,"model":"C"},{"id":4,"model":"D"}]""".getBytes)
```

```scala mdoc
scanJsonValuesFromStream[Device](values) { device =>
  println(device)
  true
}
scanJsonArrayFromStream[Device](array) { device =>
  println(device)
  false
}
```

## Byte buffers and parts of arrays

`...ByteBuffer` routines start from the position of the buffer, stop at its limit, and move the position. To read several
values from one buffer, turn off the check for the end of input:

```scala mdoc:silent
import java.nio.ByteBuffer

val buffer = ByteBuffer.wrap("""{"id":1,"model":"A"} {"id":2,"model":"B"}""".getBytes)
val config = ReaderConfig.withCheckForEndOfInput(false)
```

```scala mdoc
println(readFromByteBuffer[Device](buffer, config))
println(readFromByteBuffer[Device](buffer, config))
```

`writeToSubArray` returns the index after the last written byte:

```scala mdoc:silent
val reused = new Array[Byte](1024)
val end = writeToSubArray(Device(1, "HTC One X"), reused, 0, reused.length)
```

```scala mdoc
println(new String(reused, 0, end, "UTF-8"))
```

Leave spare space after the expected end when you write to parts of arrays or heap byte buffers, because space for the
longest representation of each value is reserved before writing. It should have at least 46 bytes, or
`indentionStep * maximum nesting depth + 10` bytes if that is greater.

## Nested calls

Each routine reuses the reader or writer of the current thread, so nested calls fail or give wrong results. Only one of them
can be a usual call, and others should be `...Reentrant` versions, which all routines have:

- In codecs use them for inner calls, because the outer call is usually not yours
- Around code that you don't control use them for the outer call, as here:

```scala mdoc:silent
val stringCodec: JsonValueCodec[String] = JsonCodecMaker.make

val messages = new ByteArrayInputStream(""" "{\"id\":1,\"model\":\"A\"}" "{\"id\":2,\"model\":\"B\"}" """.getBytes)
```

```scala mdoc
scanJsonValuesFromStreamReentrant[String](messages) { message =>
  println(readFromString[Device](message))
  true
}(using stringCodec)
```

They create a new reader or writer for each call, so are slower.

## Exceptions

| Exception | When it is thrown |
|---|---|
| `JsonReaderException` | JSON is illegal, doesn't match the type, or exceeds limits |
| `JsonWriterException` | A value can't be written as JSON: `NaN`, infinity, or a string with a broken surrogate pair |
| `NullPointerException` | An argument or a value to serialize is `null` |
| `ArrayIndexOutOfBoundsException` | The output doesn't fit in the part of the array, or indexes are illegal |
| `java.nio.BufferOverflowException` | The output doesn't fit in the byte buffer |
| `java.nio.ReadOnlyBufferException` | The byte buffer for the output is read-only |
| `java.io.IOException` | The stream fails |

`JsonReaderException` and `JsonWriterException` have no stack traces by default, see
[how to turn them on](runtime-configuration.md).
