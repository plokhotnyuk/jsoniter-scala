# Reduce compilation time and size of codecs

Each `make` call generates code for the type and all its nested types. These steps make it smaller.

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
```

## Don't generate codecs twice

- Derive codecs for top-level types only, nested ones are included
- Keep a codec in a `given` constant, and don't call `make` in methods or for each request
- Don't use `inline given` and `implicit def` with `make`: they
  [generate a new codec](../reference/known-issues.md#methods-that-generate-codecs-duplicate-them) for each usage

## Share codecs of large nested types

If several messages have the same large class inside, then define its codec once, and `make` calls it instead of
generating the same code:

```scala mdoc:silent
case class Address(city: String, zip: String)

case class User(name: String, address: Address)

case class Company(title: String, address: Address)

object Codecs {
  given address: JsonValueCodec[Address] = JsonCodecMaker.make
  given user: JsonValueCodec[User] = JsonCodecMaker.make
  given company: JsonValueCodec[Company] = JsonCodecMaker.make
}
```

The order of `given` constants isn't important. In Scala 2 define the nested codec before others, or use
`implicit lazy val`.

## Forbid hidden derivation

With `withDeriveNestedClasses(false)` the compiler requires a codec for each nested class, so nothing is generated
unexpectedly:

```scala mdoc:fail
val strict: JsonValueCodec[User] = JsonCodecMaker.make(CodecMakerConfig.withDeriveNestedClasses(false))
```

## Generate only what you use

If a service only reads or only writes a message, then generate one direction. The other one throws
`NotImplementedError` when it is called:

```scala mdoc:silent
val readOnly: JsonValueCodec[User] = JsonCodecMaker.make(CodecMakerConfig.withDecodingOnly(true))
val writeOnly: JsonValueCodec[User] = JsonCodecMaker.make(CodecMakerConfig.withEncodingOnly(true))
```

`withCheckFieldDuplication(false)` also makes code smaller, but is for trusted input only.

## Put codecs to a separate module

They are compiled again only when message classes change, not with each change of business logic.

## Look at the code

[Print it](../reference/make-methods.md#print-generated-code) to see what is generated, or to start a custom codec from it.
