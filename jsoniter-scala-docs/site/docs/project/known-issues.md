# Known issues

Limitations that can surprise you, with workarounds.

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
```

## Parsing

### Total length of JSON isn't limited

Check the length before parsing, or wrap the stream to throw an exception, see [an example](../reference/security.md#limit-the-length-of-input).

### Nested calls of routines fail

Routines reuse the reader or writer of the current thread, so nested calls
[fail with unexpected errors](https://github.com/plokhotnyuk/jsoniter-scala/issues/923) or silently give wrong results.
Use [`...Reentrant` versions](../reference/routines.md#nested-calls) for all but the innermost call.

### Codecs that refer to each other can overflow the stack

The compiler rejects recursive types until you [allow them](../reference/codec-options.md#limits-for-untrusted-input). But it doesn't see
recursion between types that have own implicit codecs:

```scala mdoc:silent
case class Folder(files: List[File])

case class File(name: String, folder: Option[Folder])

object UnsafeCodecs {
  implicit val folderCodec: JsonValueCodec[Folder] = JsonCodecMaker.make

  implicit val fileCodec: JsonValueCodec[File] = JsonCodecMaker.make
}
```

Here `folderCodec` calls `fileCodec`, and `fileCodec` calls `folderCodec`. A message of 100 KB with 3000 nested folders ends with
`StackOverflowError` on JVM with default settings.

Keep one codec for such types, and the compiler will find the recursion:

```scala mdoc:fail
val codec = JsonCodecMaker.make[Folder]
```

For untrusted input, change types to have a fixed depth, or write a custom codec that counts levels. If you allow recursion,
then [limit the length of input](../reference/security.md#limit-the-length-of-input) to a few kilobytes.

### Escaped characters aren't parsed for some types

Escaped ASCII characters aren't supported in strings that are parsed to numbers, booleans, `java.util.UUID`, `java.time`
types, or byte arrays (Base16 and Base64). If you get such JSON, then use custom codecs that parse a string first:

```scala mdoc:silent
import java.time.{DateTimeException, LocalDate}

val dateCodec = new JsonValueCodec[LocalDate] {
  def decodeValue(in: JsonReader, default: LocalDate): LocalDate = {
    val s = in.readString(null)
    try LocalDate.parse(s)
    catch { case _: DateTimeException => in.decodeError("illegal local date") }
  }

  def encodeValue(x: LocalDate, out: JsonWriter): Unit = out.writeVal(x)

  def nullValue: LocalDate = null
}
```

```scala mdoc
println(readFromString("\"2026\\u002d12-31\"")(using dateCodec))
```

It is slower than the derived codec. To keep the speed for usual values, call `in.setMark()` and `in.readLocalDate(default)`
first, and parse a string only after an error and `in.rollbackToMark()`.

## Derivation of codecs

### Configuration cannot be evaluated

Options are evaluated by the compiler, so compilation fails when they use code of the same module:

- Scala 3: `Can't evaluate compile-time expression` for name mappers, and `Expected a known value` for other options
- Scala 2: `Cannot evaluate a parameter of the 'make' macro call`

In Scala 3 use `inline val` for values, and `inline def` for shared configurations:

```scala mdoc:silent
object Configs {
  inline val transientDefault = false

  inline def snakeCase: CodecMakerConfig =
    CodecMakerConfig.withFieldNameMapper(JsonCodecMaker.enforce_snake_case).withTransientDefault(transientDefault)
}

case class Item(itemId: Int = 1)

implicit val itemCodec: JsonValueCodec[Item] = JsonCodecMaker.make(Configs.snakeCase)
```

```scala mdoc
println(writeToString(Item()))
```

Move own name mappers to a separate submodule. In Scala 3 it is also required for mappers with string patterns (like
`case s"x$y"`), mutable variables, loops, or local methods.

If it fails without clear dependencies on other code:

- Keep one version of jsoniter-scala on the classpath. Find others by the `dependencyTree` command of sbt, and exclude them
- In Scala 2, use `make...` calls without parameters, move the call to a separate object, or make imports of
  jsoniter-scala local
- Clean and compile the project again: `sbt clean compile stage` instead of `sbt clean stage`, or `mill clean`

### Names with dots are cut

The default name mapper removes everything before the last dot from names of ADT classes and objects. Use `@named`:

```scala mdoc:silent
sealed abstract class Version(val value: String)

object Version {
  @named("8.10") case object `8.10` extends Version("8.10")

  @named("8.09") case object `8.09` extends Version("8.09")
}

implicit val versionCodec: JsonValueCodec[Version] = JsonCodecMaker.makeWithoutDiscriminator
```

```scala mdoc
println(writeToString[Version](Version.`8.10`))
```

### Methods that generate codecs duplicate them

`implicit def` and `inline given` methods create a new codec for each usage, sometimes without a warning. Use `def`, and
define each codec explicitly: `implicit val nodeIdCodec: JsonValueCodec[NodeId] = taggedCodec(...)`.

### Java enums on Scala.js

Scala.js can't link enums compiled from Java sources, it fails with `Referring to non-existent class`. In Scala 3 define
them for all platforms as:

```scala mdoc:silent
enum Level extends java.lang.Enum[Level] {
  case HIGH, LOW
}
```

In Scala 2 emulate them, like in
[our tests](https://github.com/plokhotnyuk/jsoniter-scala/blob/master/jsoniter-scala-macros/js/src/test/scala-2/com/github/plokhotnyuk/jsoniter_scala/macros/Level.scala).

If Java code or `java.util.EnumMap` uses the enum, then keep its Java source for JVM only.

### Wasm without a JS host

Modules with `ModuleKind.WasmModule` of Scala.js aren't linked for Scala 3: `Uses JS interop with a Wasm-without-JS
module kind`. Use Scala 2.13, or Wasm with a JS host (`ModuleKind.ESModule`).

## Scala 3 types

### Anonymous codecs of generic types conflict

The compiler gives the same name to anonymous `given` codecs of one generic type: `Conflicting definitions`. Name them:

```scala mdoc:silent
case class Result[T](data: T)

implicit val textResultCodec: JsonValueCodec[Result[String]] = JsonCodecMaker.make
implicit val numberResultCodec: JsonValueCodec[Result[Int]] = JsonCodecMaker.make
```

### Union types

Only these unions are derived: literals of one type (`"A" | "B"`), a type with `Null` (`String | Null`), and unions
where other types are redundant (`List[Int] | Seq[Int]`). Define
[custom codecs](../how-tos/unions-and-refined-types.md) for others.

### Unions with Null

- Pass the type to `make`, because the compiler infers `LocalDate` instead of `LocalDate | Null` without the
  `-Yexplicit-nulls` option:

```scala mdoc:silent
implicit val localDateCodec: JsonValueCodec[LocalDate | Null] = JsonCodecMaker.make[LocalDate | Null]
```

- Types with several empty values, like `Option[T] | Null`, `Option[T | Null]`, or `Opt[Option[T]]`, aren't derived,
  because all of them are the same `null` in JSON. Only encoding-only codecs support them. Use only one of `Option[T]`, `T | Null`, or `Opt[T]`
- `null` is read and written without calling a custom codec of `T`, and missing fields are `null`. If that codec handles
  `null` itself, like codecs of JSON ASTs, define it for the union too:
  `implicit val nullableJsonCodec: JsonValueCodec[Json | Null] = jsonCodec.asInstanceOf[JsonValueCodec[Json | Null]]`
- Custom codecs for opaque types and value classes should write their empty values not as `null`, to be distinguished in
  unions with `Null`

**Custom codecs for `T` and `T | Null`.** Define only the codec for `T` as implicit, because it is used for `T | Null`
too. If you need both, turn on `-Yexplicit-nulls`. Without it, or with `unsafeNulls`, the compiler doesn't distinguish
them, so the macro does that by declared types, with these limits:

- Codecs for `T` and `T | Null` in the same scope are ambiguous, that is a compile-time error
- A codec for `T | Null` isn't used for `T`, and a codec for `List[T | Null]` isn't used for `List[T]`. If there is no
  codec for the type without `Null`, then its derivation fails
- A codec for `List[T]` isn't used for `List[T | Null]`: a new one is derived with a warning. Define codecs for both
- A generic codec, like `given [A](using JsonValueCodec[A]): JsonValueCodec[List[A]]`, isn't used for `List[T]` when it
  got a codec for `T | Null`, or vice versa. For `List[T | Null]` define only the codec for `T | Null` as implicit, or
  declare the generic codec for `List[A | Null]`
- Inline codecs should get codecs for `A | Null` by `using` parameters, because `summonInline[JsonValueCodec[A | Null]]`
  isn't distinguished from `summonInline[JsonValueCodec[A]]`
- Codecs for any type, like `given [A]: JsonValueCodec[A]`, get `null` values too. Add an upper bound to avoid that:
  `given [A <: AnyRef: ClassTag]: JsonValueCodec[A]`. It doesn't help for nested values, like in `List[T | Null]`
- Before Scala 3.7 a codec for `T` can hide a codec for `T | Null`, or vice versa. That isn't detected for local,
  imported, and top-level codecs
- In a class of a custom codec for `T` use `make[T]`, not `make[T | Null]`. A codec for `T | Null` that is made in another
  object calls the custom one, so both can call each other endlessly

### Codecs of opaque types aren't used in their scope

Inside the object that defines `opaque type Cents = Long`, it is the same type as `Long`. A codec derived there uses the
representation of `Long`, and ignores the implicit codec for `Cents` without a warning. Derive codecs outside of that object.

### Constraints of opaque types aren't checked

Codecs for types like `Int :| Positive` of [iron](https://github.com/Iltotore/iron) are derived without validation, and
without a warning, when an implicit codec isn't found. Add the `iron-jsoniter` dependency, and import its codecs:

```scala mdoc:silent
import io.github.iltotore.iron._
import io.github.iltotore.iron.constraint.numeric.Positive
import io.github.iltotore.iron.jsoniter.given
```

It has no codecs for keys of maps, so define them:

```scala mdoc:silent
implicit val positiveKeyCodec: JsonKeyCodec[Int :| Positive] = new JsonKeyCodec[Int :| Positive] {
  def decodeKey(in: JsonReader): Int :| Positive = in.readKeyAsInt().refineEither[Positive].fold(in.decodeError, identity)

  def encodeKey(x: Int :| Positive, out: JsonWriter): Unit = out.writeKey(x)
}
```

## Units of Decimal64Of

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.decimal64._

type Price = Decimal64Of["USD/item"]
type Quantity = Decimal64Of["item"]
```

### Conflicting products in different scopes aren't reported

The innermost `UnitProduct` is selected silently. Keep all of them in one object, where conflicts are errors, and
declare types of results.

### Units can't be matched in runtime

`case x: Price` isn't compiled, and `inline x match` silently selects `case _`, so use `inline erasedValue[U] match`. Generic code with `ClassTag` or
`isInstanceOf` accepts numbers with any unit, and even `Long` values. Instead of that:

- Select behavior by a type class when the unit is known in compile time. Name its instances:

```scala mdoc:silent
trait Label[U] { def apply(x: Decimal64Of[U]): String }

object Label {
  given price: Label["USD/item"] with { def apply(x: Price): String = "$" + x.show + " per item" }
  given quantity: Label["item"] with { def apply(x: Quantity): String = x.show + " pcs" }
}

extension [U](x: Decimal64Of[U]) def label(using l: Label[U]): String = l(x)
```

```scala mdoc
println(Decimal64.fromInt(5).as["item"].label)
```

- Keep one tag for many numbers with the same unit, or wrap each number by a class when units are mixed, see
  [tested examples](https://github.com/plokhotnyuk/jsoniter-scala/blob/master/jsoniter-scala-decimal64/shared/src/test/scala-3/com/github/plokhotnyuk/jsoniter_scala/decimal64/Decimal64OfSpec.scala)

### sum and product aren't compiled

They need `Numeric`, that would allow multiplication of amounts by amounts. Use `total`, that returns the same unit, and
doesn't box sums:

```scala mdoc:silent
val amounts = List("19.99", "0.01").map(x => Decimal64.fromString(x).as["USD"])
```

```scala mdoc
println(amounts.total.show)
```

Don't call `amounts.toArray.total`, because the conversion allocates more. Store numbers in arrays from the beginning.

### The compiler crashes for the alias as a type argument

Scala 3.9 and later [crashes](https://github.com/scala/scala3/issues/27930) when `Decimal64Of` is passed as `F[_]`. Pass
`Decimal64.Of` instead: `new Repo[Decimal64.Of]`.
