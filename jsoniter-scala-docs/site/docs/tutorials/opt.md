# Store optional values with Opt

Replace `Option` in messages with many optional fields, to not allocate wrappers. `Opt` is for Scala 3 only.

## Add dependencies

Add these modules to those from [Getting started](getting-started.md). [`Decimal64`](decimal64.md) is only for the price
in this example:

```scala
//> using dep com.github.plokhotnyuk.jsoniter-scala::jsoniter-scala-opt::@VERSION@
//> using dep com.github.plokhotnyuk.jsoniter-scala::jsoniter-scala-decimal64::@VERSION@
```

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.decimal64._
import com.github.plokhotnyuk.jsoniter_scala.macros._
import com.github.plokhotnyuk.jsoniter_scala.opt._
```

## Replace Option

```scala mdoc:silent
type Cpm = Decimal64Of["USD/1000 impressions"]

case class Bid(
  id: String,
  price: Opt[Cpm] = Opt.empty,
  width: Opt[Int] = Opt.empty,
  height: Opt[Int] = Opt.empty,
  secure: Opt[Boolean] = Opt.empty,
  dealId: Opt[String] = Opt.empty
)

given JsonValueCodec[Bid] = JsonCodecMaker.make

val bid = readFromString[Bid]("""{"id":"a1","price":1.25,"width":300,"height":250}""")
```

```scala mdoc
println(writeToString(bid.copy(dealId = Opt("d7"))))
```

JSON is the same as with `Option`. Here `price` is stored as `long`, and `width` as `int`, so there are no `Some` and
boxed numbers. The price is optional, exact, and has a unit.

## Use values

Methods have the same names as those of `Option`:

```scala mdoc:silent
val floor: Cpm = Decimal64.fromString("1.2").as["USD/1000 impressions"]

def area(x: Bid): Opt[Int] = for {
  w <- x.width
  h <- x.height
} yield w * h
```

```scala mdoc
println(area(bid).getOrElse(0))
println(bid.dealId.fold("no deal")(id => s"deal $id"))
println(bid.price.exists(_ >= floor))
```

They are inlined, so functions aren't allocated.

## Replace pattern matching

There are no `Some` and `None`. Use `fold` instead:

| With `Option` | With `Opt` |
|---|---|
| `x match { case Some(v) => f(v); case None => y }` | `x.fold(y)(v => f(v))` |
| `x == Some(1)` | `x === Opt(1)`, or `x.contains(1)` |
| `println(x)` | `println(x.fold("none")(_.toString))` |

## Know reserved values

`Opt[Int]` keeps "empty" as `Int.MinValue`, so this number can't be stored:

```scala mdoc:crash
Opt(Int.MinValue)
```

The same is for minimal values of other numbers, while `Boolean` and `Decimal64` have no reserved values.
If all numbers are valid for you, use a union with `Null`, that boxes numbers, but doesn't wrap them:

```scala mdoc:silent
case class Range(min: Int | Null = null, max: Int | Null = null)

given JsonValueCodec[Range] = JsonCodecMaker.make
```

```scala mdoc
println(writeToString(Range(min = Int.MinValue)))
```

## Decide where to use it

- Use `Opt` in fields of classes, local variables, arguments, and results of methods
- In generic code, like `List[Opt[Int]]`, numbers are boxed as in `List[Int]`
- Keep `Option` in public APIs if their users have Scala 2

See [the reference](../reference/opt.md) for all methods and unsupported types.

## Challenge

Create `new Array[Opt[Int]](3)`, and check its elements by `isEmpty`. How to create an array of empty values?
