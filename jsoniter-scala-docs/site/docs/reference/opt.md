# Opt

`Opt[A]` is an optional value without wrapping and boxing: a field of `Opt[Int]` is stored as `Int`. It has methods of
`Option` with the same names. It is for Scala 3 only, from the `jsoniter-scala-opt` [module](modules.md).

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
import com.github.plokhotnyuk.jsoniter_scala.opt._

case class Banner(id: Opt[String] = Opt.empty, w: Opt[Int] = Opt.empty, h: Opt[Int] = Opt.empty)

implicit val bannerCodec: JsonValueCodec[Banner] = JsonCodecMaker.make

def area(x: Banner): Int = x.w.getOrElse(0) * x.h.getOrElse(0)
```

```scala mdoc
println(area(readFromString[Banner]("""{"w":300,"h":250}""")))
println(writeToString(Banner(id = Opt("top"))))
```

## Reserved values

One value of each type means "empty", so it can't be stored:

| Type | Reserved value |
|---|---|
| `Byte`, `Short`, `Int`, `Long`, `Float`, `Double` | `MinValue` |
| `Char` | `MaxValue` |
| Reference types, `IArray`, and named tuples | `null` |
| `Boolean`, [`Decimal64`](decimal64.md) | None, all values are supported |

`Opt(x)` throws `IllegalArgumentException` for reserved values of primitive types, and returns the empty value for
`null`. Parsing of reserved values fails with an error.

`Opt` works with [`Decimal64`](decimal64.md#optional-numbers) out of the box, also with units and in derived codecs.
`Opt[Decimal64]` is stored as one `Long`, and `Array[Opt[Decimal64]]` is an array of `Long` values, without allocations and
checks of reserved values.

If you need all values, use a union with `Null`, like `Int | Null`. It boxes numbers, but still allocates less than
`Option`.

## Methods

| Methods | Notes |
|---|---|
| `Opt(x)`, `Opt.empty`, `Opt.fromOption`, `Opt.when`, `Opt.unless` | Create values |
| `Opt.unchecked`, `unsafeGet` | Skip checks, for hot code only |
| `isDefined`, `isEmpty`, `nonEmpty`, `contains`, `exists`, `forall` | Check values |
| `get`, `getOrElse`, `orNull`, `orElse`, `fold` | Get values |
| `map`, `flatMap`, `filter`, `filterNot`, `collect`, `foreach`, `zip`, `unzip`, `unzip3` | Transform values |
| `===`, `=!=` | Compare values of the same type |
| `toOption`, `toList`, `toRight`, `toLeft`, `iterator` | Convert values |

All of them are inlined, so functions that you pass aren't allocated. `for` expressions work too:

```scala mdoc:silent
val pixels = for {
  w <- Opt(300)
  h <- Opt(250)
} yield w * h
```

```scala mdoc
println(pixels.fold("unknown")(_.toString))
```

## Differences from Option

- There are no `Some` and `None` for pattern matching: use `fold`, `isDefined`, or `collect`
- `toString` prints the stored value, like `-2147483648` for the empty `Opt[Int]`, and throws `NullPointerException` for empty
  values of reference types: use `x.fold("none")(_.toString)`
- `map` returns the empty value for `null` results, and throws `IllegalArgumentException` for reserved values
- Elements of a new array are `0` or `false`, not empty: use `Array.fill(n)(Opt.empty[Int])`
- Values are boxed in generic code, like `List[Opt[Int]]`
- The conversion to `Iterable`, like in `List(1) ++ Opt(2)`, allocates a list and boxes numbers

## Not supported

- `Unit`, value classes, and nested `Opt`. `Opt` with `Option` in any order has no derived codec
- Tagged types, like `Int & Tag`. Use opaque types with an upper bound instead: `opaque type Id <: Int = Int`
- Arrays of `Opt` with `IArray` or named tuples. Use other collections for them

## JSON

Empty values are written and read as those of `Option`: fields are skipped by default, see
[`transientNone`](codec-options.md#output-of-fields), and `null` is written in other places.
