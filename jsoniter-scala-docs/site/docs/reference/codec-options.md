# Codec options

Pass `CodecMakerConfig` to the `make` call to change what the macro generates. Each option has a `with...` method, like
`withMapAsArray(true)` for `mapAsArray`.

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
```

```scala mdoc:silent
case class Order(
  orderId: Long,
  items: List[String] = Nil,
  comment: Option[String] = None
)

implicit val orderCodec: JsonValueCodec[Order] = JsonCodecMaker.make(CodecMakerConfig
  .withFieldNameMapper(JsonCodecMaker.enforce_snake_case)
  .withTransientDefault(false)
  .withTransientNone(false))
```

```scala mdoc
println(writeToString(Order(1)))
```

The configuration is evaluated by the compiler, so it can't use values from the same module, except `inline` ones.

## Names

| Option | Default | Effect |
|---|---|---|
| `fieldNameMapper` | as is | Maps names of fields to JSON keys |
| `javaEnumValueNameMapper` | as is | Maps names of Java enum values to JSON strings |
| `adtLeafClassNameMapper` | `simpleClassName` | Maps full names of ADT classes and objects to discriminator values |

Use predefined mappers or your own partial functions:

```scala mdoc:passthrough
println(com.github.plokhotnyuk.jsoniter_scala.docs.Types.mappers("itemName", "item2Name", "URLPath"))
```

The [`@named`](annotations.md) annotation overrides mappers for a single name.

## ADTs

| Option | Default | Effect |
|---|---|---|
| `discriminatorFieldName` | `Some("type")` | Name of the field with the class name. `None` writes strings for objects, and wrapper JSON objects for classes |
| `requireDiscriminatorFirst` | `true` | The discriminator must be the first field. When `false`, nested objects with it at the end can overuse CPU |
| `alwaysEmitDiscriminator` | `false` | Codecs of ADT leaf classes write the discriminator too. Needs a discriminator name |
| `circeLikeObjectEncoding` | `false` | Objects are written like `{"Active":{}}`. Needs `discriminatorFieldName` to be `None` |

## Output of fields

A field is skipped when any of these options matches its value. For example, `Nil` of a field with the `Nil` default value
is written only when both `transientDefault` and `transientEmpty` are `false`.

| Option | Default | Effect |
|---|---|---|
| `transientDefault` | `true` | Skips fields with default values |
| `transientEmpty` | `true` | Skips empty collections and arrays |
| `transientNone` | `true` | Skips `None` and `Opt.empty` |
| `transientNull` | `false` | Skips `null` of `T \| Null`. For Scala 3 only |
| `scalaTransientSupport` | `false` | Skips fields with the `scala.transient` annotation |

## Parsing of fields

| Option | Default | Effect |
|---|---|---|
| `skipUnexpectedFields` | `true` | Skips unknown fields. When `false`, they are errors |
| `checkFieldDuplication` | `true` | Rejects duplicated fields. When `false`, the last value of a field wins, but the first value of a discriminator |
| `requireCollectionFields` | `false` | Missing collections are errors. Needs `transientEmpty` to be `false` |
| `requireDefaultFields` | `false` | Missing fields with default values are errors, except collections and options. Needs `transientDefault` to be `false` |
| `useDefaultForNullOrEmpty` | `true` | `null` options, and `null` or empty collections, are parsed to default values of their fields. When `false`, only missing fields are |
| `allowNullForCollections` | `true` | `null` is parsed to an empty collection. When `false`, it is an error |
| `skipNestedOptionValues` | `false` | Makes `null` and missing fields different for `Option[Option[_]]`. When `false`, nested options are written as ADTs, like `{"type":"Some","value":1}` |
| `distinguishNullAndMissingNestedOptions` | `true` | When `false`, both are parsed to `None` with `skipNestedOptionValues` turned on |

## Numbers and booleans

| Option | Default | Effect |
|---|---|---|
| `isStringified` | `false` | Reads and writes numbers and booleans as strings, when the root type is a collection, option, or value class of them. For fields use [`@stringified`](annotations.md) |
| `allowStringifiedNumbers` | `false` | Reads numbers from strings too, and writes them as before |
| `allowDecimalNotationForIntegers` | `false` | Reads integers from whole numbers like `1.0` or `1e0` |

## Maps

| Option | Default | Effect |
|---|---|---|
| `mapAsArray` | `false` | Reads and writes maps as arrays of pairs, like `[[1,"a"]]`, so keys can be of any type |
| `useScalaEnumValueId` | `false` | Reads and writes `scala.Enumeration` values by ids |

## Limits for untrusted input

Increase them with care, because long numbers and collisions of hash codes overuse CPU.

| Option | Default | Effect |
|---|---|---|
| `bigDecimalPrecision` | 34 | Digits of `BigDecimal` that are kept after rounding |
| `bigDecimalScaleLimit` | 6178 | Exclusive limit for the absolute scale of `BigDecimal` |
| `bigDecimalDigitsLimit` | 308 | Exclusive limit for digits of `BigDecimal` before rounding |
| `bigIntDigitsLimit` | 308 | Exclusive limit for digits of `BigInt` |
| `bitSetValueLimit` | 1024 | Exclusive limit for values in bit sets |
| `mapMaxInsertNumber` | 1024 | Maximum number of inserts to maps |
| `setMaxInsertNumber` | 1024 | Maximum number of inserts to sets, except bit sets |
| `allowRecursiveTypes` | `false` | Allows recursive types. Deeply nested input can cause a stack overflow for them |

There is no limit for the total length of JSON, so check it before parsing.

## Generated code

| Option | Default | Effect |
|---|---|---|
| `decodingOnly` | `false` | Generates only parsing. Can't be used together with `encodingOnly` |
| `encodingOnly` | `false` | Generates only serialization |
| `inlineOneValueClasses` | `false` | Handles classes with one constructor argument as value classes |
| `deriveNestedClasses` | `true` | Derives codecs for nested classes, ADTs, and enums. When `false`, they need implicit codecs, as with semi-automatic derivation of circe |
