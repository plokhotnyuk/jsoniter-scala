# Methods for codec derivation

All of them are macros of `JsonCodecMaker`. They return `JsonValueCodec[A]`, and differ only in
[configuration](codec-options.md).

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
```

## Which one to choose

| Method | JSON |
|---|---|
| `make` | Compact: default and empty values are skipped, ADTs have the `"type"` field |
| `make(config)` | As you configure |
| `makeWithoutDiscriminator` | As `make`, but ADTs are strings for objects and wrapper objects for classes |
| `makeWithRequiredCollectionFields` | Collections are always written and required |
| `makeWithRequiredCollectionFieldsAndNameAsDiscriminatorFieldName` | The same, with the `"name"` discriminator field |
| `makeWithRequiredDefaultFields` | Fields with default values are written and required, except empty collections and `None` |
| `makeWithSkipNestedOptionValues` | `null` and missing fields are different values of `Option[Option[_]]` |
| `makeCirceLike` | As codecs derived by circe |
| `makeCirceLikeSnakeCased` | The same, with names in snake_case |
| `makeOpenapiLike` | For OpenAPI: empty collections and default values are written, `None` is skipped, recursive types are allowed |
| `makeOpenapiLike(name)` | The same, with the given discriminator field in any position |
| `makeOpenapiLike(name, mapper)` | The same, with a mapper for names of ADT classes |
| `makeOpenapiLikeWithoutDiscriminator` | For OpenAPI, without a discriminator field |

## Compare results

```scala mdoc:silent
sealed trait Status

object Status {
  case object Active extends Status
  case class Blocked(untilYear: Int) extends Status
}

case class Account(userId: Int, status: Status, tags: List[String] = Nil, note: Option[String] = None)

val account = Account(1, Status.Blocked(2027))
```

```scala mdoc
println(writeToString(account)(using JsonCodecMaker.make))
println(writeToString(account)(using JsonCodecMaker.makeWithoutDiscriminator))
println(writeToString(account)(using JsonCodecMaker.makeWithRequiredDefaultFields))
println(writeToString(account)(using JsonCodecMaker.makeCirceLike))
println(writeToString(account)(using JsonCodecMaker.makeCirceLikeSnakeCased))
println(writeToString(account)(using JsonCodecMaker.makeOpenapiLike("kind")))
```

## Things to know

- `makeCirceLike` accepts integers as `1.0`, `1e0`, or `"1"`, as circe does, so it parses them slower than `make`. Value
  classes are written as their values, not as objects. Times are [shorter](circe.md#codecs): `12:30` instead of
  `12:30:00`.
- `makeCirceLike` and `makeCirceLikeSnakeCased` accept duplicated fields, and the last value wins. For untrusted input pass
  the same options to `make`, but without `withCheckFieldDuplication(false)`. They are listed in Scaladoc of these methods.
- `makeOpenapiLike` methods allow recursive types, so untrusted input can cause a stack overflow for them. The ones with
  a discriminator name accept it in any position, which can overuse CPU for deeply nested objects.

## The derives keyword

`ConfiguredJsonValueCodec` derives codecs in definitions of Scala 3 types: `case class A(x: Int) derives
ConfiguredJsonValueCodec`. Its configuration is an `inline given CodecMakerConfig` from the scope. It needs the macros
module at runtime, see [the tutorial](../tutorials/derives-keyword.md).

## Print generated code

Add this line before the `make` call, and the compiler prints the code of the codec:

```scala mdoc:compile-only
given CodecMakerConfig.PrintCodec with {}
```
