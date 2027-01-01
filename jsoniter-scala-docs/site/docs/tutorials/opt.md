# Store optional values with Opt

Replace `Option` in messages with many optional fields, to not allocate wrappers. `Opt` is for Scala 3 only.

## Add dependencies

Add one more module to those from [Getting started](getting-started.md):

```scala mdoc:directives
//> using dep com.github.plokhotnyuk.jsoniter-scala::jsoniter-scala-opt::@VERSION@
```

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
import com.github.plokhotnyuk.jsoniter_scala.opt._
```

## Replace Option

Our shop sends parcels. Only `id` is always known, and other fields are optional:

```scala mdoc:silent
case class Parcel(
  id: String,
  width: Opt[Int] = Opt.empty,
  height: Opt[Int] = Opt.empty,
  fragile: Opt[Boolean] = Opt.empty,
  note: Opt[String] = Opt.empty
)

implicit val parcelCodec: JsonValueCodec[Parcel] = JsonCodecMaker.make

val parcel = readFromString[Parcel]("""{"id":"a1","width":30,"height":25}""")
```

```scala mdoc
println(writeToString(parcel.copy(note = Opt("Ring twice"))))
```

JSON is the same as with `Option`. But here `width` is stored as `Int`, so there are no `Some` and boxed numbers.

## Use values

Methods have the same names as those of `Option`:

```scala mdoc:silent
def area(x: Parcel): Opt[Int] = for {
  w <- x.width
  h <- x.height
} yield w * h
```

```scala mdoc
println(area(parcel).getOrElse(0))
println(parcel.note.fold("no note")(text => s"note: $text"))
println(parcel.height.exists(_ >= 20))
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

The same is for minimal values of other numbers, while `Boolean` has no reserved values.
If all numbers are valid for you, use a union with `Null`, which boxes numbers, but doesn't wrap them:

```scala mdoc:silent
case class Range(min: Int | Null = null, max: Int | Null = null)

implicit val rangeCodec: JsonValueCodec[Range] = JsonCodecMaker.make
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

- **Warm-up.** Add `depth: Opt[Int]` to the parcel, and calculate its volume. What is the volume when only the width is known?
- **Twist.** Create `new Array[Opt[Int]](3)`, and check its elements by `isEmpty`. Surprised? Find how to create an array of
  empty values
- **Boss level.** The parcel is updated on its way: merge an update into it, so that new values win, and missing ones stay

<details>
<summary>Show a solution of the boss level</summary>

```scala mdoc:silent
def merge(old: Parcel, update: Parcel): Parcel = Parcel(
  id = old.id,
  width = update.width.orElse(old.width),
  height = update.height.orElse(old.height),
  fragile = update.fragile.orElse(old.fragile),
  note = update.note.orElse(old.note)
)

val update = readFromString[Parcel]("""{"id":"a1","height":27,"fragile":true}""")
```

```scala mdoc
println(writeToString(merge(parcel, update)))
```

For the twist: new arrays are filled by zeros, and `0` is a defined value. Use `Array.fill(3)(Opt.empty[Int])`:

```scala mdoc
println(new Array[Opt[Int]](3).map(_.isEmpty).toList)
println(Array.fill(3)(Opt.empty[Int]).map(_.isEmpty).toList)
```

</details>
