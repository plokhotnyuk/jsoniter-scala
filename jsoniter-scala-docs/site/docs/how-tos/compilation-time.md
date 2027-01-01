# Reduce compilation time and size of codecs

Each `make` call generates code for the type and all its nested types. These steps make it smaller.

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
```

## Don't generate codecs twice

- Derive codecs for top-level types only, nested ones are included
- Keep a codec in an `implicit val`, and don't call `make` in methods or for each request. A `given` constant is a
  `lazy val` under the hood, which can cause [deadlocks](performance.md#define-only-top-level-codecs) in complex code
- Don't use `inline given` and `implicit def` with `make`: they
  [generate a new codec](../project/known-issues.md#methods-that-generate-codecs-duplicate-them) for each usage

## Share codecs of large nested types

If several messages have the same large class inside, then define its codec once, and `make` calls it instead of
generating the same code:

```scala mdoc:silent
case class Address(city: String, zip: String)

case class User(name: String, address: Address)

case class Company(title: String, address: Address)

object Codecs {
  implicit val address: JsonValueCodec[Address] = JsonCodecMaker.make
  implicit val user: JsonValueCodec[User] = JsonCodecMaker.make
  implicit val company: JsonValueCodec[Company] = JsonCodecMaker.make
}
```

Define the nested codec before others. Don't do that for small classes, because code that is generated inside of one codec
is faster.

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

Don't use `withCheckFieldDuplication(false)` for that. It makes codecs of numbers slightly smaller, but codecs of wide classes
with strings and options become larger.

## Put codecs to a separate module

They are compiled again only when message classes change, not with each change of business logic.

## Look at the code

[Print it](../reference/make-methods.md#print-generated-code) to see what is generated, or to start a custom codec from it.
