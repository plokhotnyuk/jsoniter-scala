# Runtime configuration

`ReaderConfig` and `WriterConfig` are optional arguments of parsing and serialization routines. Unlike
[codec options](codec-options.md), they can be changed for each call. Each option has a `with...` method, which throws
`IllegalArgumentException` for values out of range.

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
```

## ReaderConfig

| Option | Default | Effect |
|---|---|---|
| `appendHexDumpToParseException` | `true` | Adds a hex dump of the input to errors |
| `hexDumpSize` | 2 | Lines of 16 bytes to show before and after the line with an error, at least 1 |
| `throwReaderExceptionWithStackTrace` | `false` | Adds stack traces to errors for debugging |
| `checkForEndOfInput` | `true` | Rejects anything except whitespace after the value |
| `preferredBufSize` | 32768 | Initial size in bytes of the buffer for streams and direct byte buffers, at least 12 |
| `maxBufSize` | 33554432 | Maximum size of that buffer, up to 2147483645 |
| `preferredCharBufSize` | 4096 | Initial size in chars of the buffer for strings, at least 0 |
| `maxCharBufSize` | 4194304 | Maximum size of that buffer, up to 2147483645. Parsed strings should be at least 2 chars shorter |

```scala mdoc:silent
implicit val intsCodec: JsonValueCodec[List[Int]] = JsonCodecMaker.make

val shortErrors = ReaderConfig.withAppendHexDumpToParseException(false)
```

```scala mdoc:crash
readFromString[List[Int]]("[1,2,x]", shortErrors)
```

## WriterConfig

| Option | Default | Effect |
|---|---|---|
| `indentionStep` | 0 | Spaces per level of indentation, 0 for compact output |
| `escapeUnicode` | `false` | Escapes all non-ASCII characters |
| `throwWriterExceptionWithStackTrace` | `false` | Adds stack traces to errors for debugging |
| `preferredBufSize` | 32768 | Size in bytes of the output buffer that is kept between calls, and of parts that are written to streams, at least 1. Isn't used for passed arrays and heap byte buffers |

```scala mdoc
println(writeToString(List(1, 2), WriterConfig.withIndentionStep(2)))
```

## When to change them

- **Errors are frequent**, like under attack: turn off hex dumps, and keep stack traces off
- **Written messages are larger than 32 KB**: increase `preferredBufSize` of `WriterConfig` to avoid copying of growing
  buffers in `writeToArray` and `writeToString`
- **Input isn't trusted**: decrease `maxBufSize` and `maxCharBufSize` to values that your messages need. If they are
  below the preferred sizes, then decrease those first
