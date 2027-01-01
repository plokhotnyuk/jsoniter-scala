# Use compile-time configuration

Change names, skipped fields, and strictness of JSON for an API of a partner, without changing your types.

Dependencies are the same as in [Getting started](getting-started.md).

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._

case class Address(streetName: String, zipCode: String)

case class Customer(customerId: Long, address: Address, tags: List[String] = Nil, vip: Boolean = false)

val customer = Customer(1, Address("Main St", "10001"))
```

## Look at the default JSON

```scala mdoc:silent
val defaultCodec: JsonValueCodec[Customer] = JsonCodecMaker.make
```

```scala mdoc
println(writeToString(customer)(using defaultCodec))
```

Names are taken from code, and fields with default values are skipped.

## Rename fields

The partner uses snake_case. Pass `CodecMakerConfig` with a name mapper:

```scala mdoc:silent
val snakeCaseCodec: JsonValueCodec[Customer] =
  JsonCodecMaker.make(CodecMakerConfig.withFieldNameMapper(JsonCodecMaker.enforce_snake_case))
```

```scala mdoc
println(writeToString(customer)(using snakeCaseCodec))
```

It works for nested types too. A mapper can also be your own function: `{ case "zipCode" => "zip" }`.

## Write all fields

The partner requires all fields, even empty ones. Turn off options that skip them:

```scala mdoc:silent
val fullCodec: JsonValueCodec[Customer] = JsonCodecMaker.make(CodecMakerConfig
  .withFieldNameMapper(JsonCodecMaker.enforce_snake_case)
  .withTransientDefault(false)
  .withTransientEmpty(false))
```

```scala mdoc
println(writeToString(customer)(using fullCodec))
```

## Reject unknown fields

By default, unknown fields are skipped. To find typos in requests, make them errors:

```scala mdoc:silent
val strictCodec: JsonValueCodec[Address] =
  JsonCodecMaker.make(CodecMakerConfig.withSkipUnexpectedFields(false))
```

```scala mdoc:crash
readFromString("""{"streetName":"Main St","zipcode":"10001"}""")(using strictCodec)
```

## Share a configuration

Options are evaluated by the compiler, so keep shared ones in an `inline def` of Scala 3:

```scala mdoc:silent
object Partner {
  inline def config: CodecMakerConfig = CodecMakerConfig
    .withFieldNameMapper(JsonCodecMaker.enforce_snake_case)
    .withTransientDefault(false)
    .withTransientEmpty(false)
}

val partnerCodec: JsonValueCodec[Customer] = JsonCodecMaker.make(Partner.config)
```

```scala mdoc
println(writeToString(customer)(using partnerCodec))
```

## Override it for one field

Annotations have priority over the configuration:

```scala mdoc:silent
case class Invoice(@named("ID") @stringified invoiceId: Long, @transient draft: Boolean = false)

implicit val invoiceCodec: JsonValueCodec[Invoice] = JsonCodecMaker.make(Partner.config)
```

```scala mdoc
println(writeToString(Invoice(1, draft = true)))
```

## Override it for one type

An implicit codec from the scope is used instead of deriving a new one. Here `Address` keeps its original names:

```scala mdoc:silent
val mixedCodec: JsonValueCodec[Customer] = {
  implicit val addressCodec: JsonValueCodec[Address] = JsonCodecMaker.make
  JsonCodecMaker.make(Partner.config)
}
```

```scala mdoc
println(writeToString(customer)(using mixedCodec))
```

All options are in [the reference](../reference/codec-options.md), and [ready methods](../reference/make-methods.md)
have configurations for common cases, like for circe or OpenAPI.

## Challenge

- **Warm-up.** Another partner likes `kebab-case`. Find a mapper for it, and serve the customer
- **Twist.** The next one sends `zip` instead of `zipCode`, and all other names are in snake_case. Write one mapper for both
  rules
- **Boss level.** The last partner is a spy, so names are secret: `zipCode` is `edoCpiz`. Teach the codec to read them

<details>
<summary>Show a solution of the boss level</summary>

A mapper is a function that is run by the compiler, so it can call methods of strings:

```scala mdoc:silent
val spyCodec: JsonValueCodec[Customer] =
  JsonCodecMaker.make(CodecMakerConfig.withFieldNameMapper { case s => s.reverse })
```

```scala mdoc
println(writeToString(customer)(using spyCodec))
println(readFromString(writeToString(customer)(using spyCodec))(using spyCodec) == customer)
```

</details>
