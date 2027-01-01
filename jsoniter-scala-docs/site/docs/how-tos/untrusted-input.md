# Parse untrusted input safely

A checklist for JSON from the Internet. Details of each threat are in [the reference](../reference/security.md).

## Limit the length

It is the only limit that you should add yourself. Set it in your HTTP server, or check it before parsing. For streams of
unknown length use [a wrapper](../reference/security.md#limit-the-length-of-input).

## Keep defaults

Codecs from `make` have limits for numbers, maps, sets, and nesting. Review code that turns them off:

- `withAllowRecursiveTypes(true)`
- `withRequireDiscriminatorFirst(false)`
- `withCheckFieldDuplication(false)`
- `with...Limit` and `with...MaxInsertNumber` with large values
- `makeCirceLike` and `makeOpenapiLike` methods

## Set lower limits

Use what you know about messages:

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
```

```scala mdoc:silent
case class Vote(user: String, choices: Set[Int])

implicit val voteCodec: JsonValueCodec[Vote] = JsonCodecMaker.make(CodecMakerConfig
  .withSetMaxInsertNumber(10)
  .withSkipUnexpectedFields(false))

val config = ReaderConfig
  .withPreferredCharBufSize(256)
  .withMaxCharBufSize(256)
  .withAppendHexDumpToParseException(false)
```

```scala mdoc:crash
readFromString[Vote](s"""{"user":"${"x" * 1000}","choices":[1]}""", config)
```

```scala mdoc:crash
readFromString[Vote](s"""{"user":"x","choices":[${(1 to 100).mkString(",")}]}""", config)
```

Set the preferred size before the maximum one, because the maximum can't be less.

## Limit own codecs

Limits of the configuration don't work in custom codecs. Count inserts to maps and sets there, and check ranges of
numbers.

## Hide details

Don't send hex dumps to clients or logs, see [how to report errors](errors-for-clients.md).

## Allow more for trusted sources

Data from your own database can have maps with more than 1024 keys. Define a separate codec for it, instead of a higher
limit for all:

```scala mdoc:silent
val trustedCodec: JsonValueCodec[Map[String, Int]] =
  JsonCodecMaker.make(CodecMakerConfig.withMapMaxInsertNumber(1000000))
```
