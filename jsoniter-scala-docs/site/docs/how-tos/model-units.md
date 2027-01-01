# Model a domain with units

Units like `"USD/item"` are enough for a few types. When there are several currencies and measures, declaring each
combination doesn't scale. Use generic units instead: here 4 declarations cover prices, quantities, amounts, and rates for
3 currencies and 3 measures.

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.decimal64._
import java.math.RoundingMode._
import scala.compiletime.{erasedValue, error}
```

## Define generic units

A unit can be any type, so make it a tuple: the first element says what the number means, and others are parameters.

```scala mdoc:silent
type EUR = "EUR"
type PLN = "PLN"
type USD = "USD"
type Currency = EUR | PLN | USD

type Item = "item"
type Metre = "m"
type SquareMetre = "m^2"
type Measure = Item | Metre | SquareMetre

type Price[C <: Currency, M <: Measure] = Decimal64Of[("price", C, M)]
type Quantity[M <: Measure] = Decimal64Of[("quantity", M)]
type Amount[C <: Currency] = Decimal64Of[("amount", C)]
type Rate[A <: Currency, B <: Currency] = Decimal64Of[("rate", A, B)] // the price of `A` in `B`
```

- `"EUR"` in a type position is a literal type: its only value is the string `"EUR"`. It will be used to print units
- Bounds, like `C <: Currency`, reject typos: `Amount["EURO"]` doesn't compile
- No tuples are created at runtime: all these types are `Long`, and arrays of them are `Array[Long]`

## Declare products

Type parameters are inferred from operands, so each declaration works for all currencies and measures:

```scala mdoc:silent
given total[C <: Currency, M <: Measure]: UnitProduct[("price", C, M), ("quantity", M), ("amount", C)] = UnitProduct.of

given area: UnitProduct[("quantity", Metre), ("quantity", Metre), ("quantity", SquareMetre)] = UnitProduct.of

given amountConversion[A <: Currency, B <: Currency]: UnitProduct[("rate", A, B), ("amount", A), ("amount", B)] =
  UnitProduct.of

given priceConversion[A <: Currency, B <: Currency, M <: Measure]
  : UnitProduct[("rate", A, B), ("price", A, M), ("price", B, M)] = UnitProduct.of
```

Read the first one as "a price in `C` for `M`, multiplied by a quantity in `M`, is an amount in `C`". The repeated `M` is what
forbids multiplying a price per metre by a number of items.

| Declaration | What is compiled |
|---|---|
| `total` | `price * quantity`, `quantity * price`, `amount / price`, `amount / quantity` |
| `area` | `width * height`, `area / width` |
| `amountConversion` | `amount * rate`, `rate * amount`, `amount / rate`, `amountInB / amountInA` |
| `priceConversion` | The same for prices |

In your code keep types, products, and constructors in one object, and import them by `import Trading.{given, _}`.

## Create numbers by constructors

`as` adds any unit without checks. Call it only in constructors, where rules of the domain are applied too:

```scala mdoc:silent
def roundToCents(x: Decimal64): Decimal64 = x.round(2, HALF_EVEN)

object Price {
  def apply[C <: Currency, M <: Measure](x: Decimal64): Price[C, M] = roundToCents(x).as[("price", C, M)]
  def apply[C <: Currency, M <: Measure](x: Double): Price[C, M] = apply[C, M](Decimal64.fromDoubleLiteral(x))
}

object Quantity {
  def apply[M <: Measure](x: Decimal64): Quantity[M] = x.as[("quantity", M)]
  def apply[M <: Measure](x: Double): Quantity[M] = apply[M](Decimal64.fromDoubleLiteral(x))
}

object Amount {
  def apply[C <: Currency](x: Decimal64): Amount[C] = roundToCents(x).as[("amount", C)]
  def apply[C <: Currency](x: Double): Amount[C] = apply[C](Decimal64.fromDoubleLiteral(x))
}

object Rate {
  def apply[A <: Currency, B <: Currency](x: Decimal64): Rate[A, B] = x.as[("rate", A, B)]
  def apply[A <: Currency, B <: Currency](x: Double): Rate[A, B] = apply[A, B](Decimal64.fromDoubleLiteral(x))
}
```

- Prices and amounts are rounded to cents, because other digits can't be paid. Quantities and rates keep all digits
- `fromDoubleLiteral` restores literals of up to 15 digits: `Price[EUR, Item](9.95)` is exactly 9.95

## Calculate

```scala mdoc:silent
val price = Price[EUR, Item](19.99)
val quantity = Quantity[Item](2.5)
val amount: Amount[EUR] = price * quantity
val restoredPrice: Price[EUR, Item] = amount / quantity
```

```scala mdoc
println(amount.show)
println(price.multiply(quantity, 2, HALF_EVEN).show)
println(restoredPrice == price)
```

Only constructors round to cents. Results of operations don't, so use `multiply`, `divide`, or `round` with a scale.

Tiles are sold by square metres, and cable by metres. Both give amounts, which can be added:

```scala mdoc:silent
val tiles: Quantity[SquareMetre] = Quantity[Metre](2.4) * Quantity[Metre](3.5)
val goods: Amount[EUR] =
  Price[EUR, SquareMetre](24.9) * tiles + Price[EUR, Metre](0.84) * Quantity[Metre](12.5)
```

```scala mdoc
println(goods.show)
```

A rate knows its direction:

```scala mdoc:silent
val eurToPln = Rate[EUR, PLN](5)
val amountInPln: Amount[PLN] = amount * eurToPln
```

```scala mdoc
println(amountInPln.show)
println((amountInPln / eurToPln).show)
```

```scala mdoc:fail
amountInPln * eurToPln
```

Use `total` for collections and arrays. It keeps the unit, and returns zero for empty ones:

```scala mdoc
println(List(3.5, -1.0, 2.5).map(Amount[EUR](_)).total.show)
```

## Print numbers with labels

`show` prints the number only, because the unit doesn't exist at runtime. But the compiler knows it, and can pass its name to
a type class:

```scala mdoc:silent
trait Label[U] {
  def apply(x: Decimal64Of[U]): String
}

object Label {
  given price[C <: Currency, M <: Measure](using c: ValueOf[C], m: ValueOf[M]): Label[("price", C, M)] with {
    def apply(x: Price[C, M]): String = s"${x.show} ${c.value}/${m.value}"
  }

  given quantity[M <: Measure](using m: ValueOf[M]): Label[("quantity", M)] with {
    def apply(x: Quantity[M]): String = s"${x.show} ${m.value}"
  }

  given amount[C <: Currency](using c: ValueOf[C]): Label[("amount", C)] with {
    def apply(x: Amount[C]): String = s"${x.show} ${c.value}"
  }
}

extension [U](x: Decimal64Of[U])
  def label(using l: Label[U]): String = l(x)
```

```scala mdoc
println(d64"$quantity x ${price.label} = ${amount.label}")
println(tiles.label)
```

How `price.label` works:

1. The type of `price` is `Decimal64Of[("price", "EUR", "item")]`, so `U` is the tuple
2. The compiler looks for `Label[U]` in the companion of `Label`, and finds `Label.price` with `C = "EUR"` and `M = "item"`
3. `ValueOf["EUR"]` is provided by the compiler for each literal type, and its `value` is the string `"EUR"`

Numbers are passed to `apply` without boxing. Rates have no instance, so `eurToPln.label` doesn't compile until you add one.
Modules that add units can add instances too.

## Round by units

When only a constant depends on the unit, match by the shape of the tuple at compile time:

```scala mdoc:silent
inline def scaleOf[U]: Int = inline erasedValue[U] match {
  case _: ("price", c, m) => 2
  case _: ("amount", c) => 2
  case _: ("quantity", m) => 3
  case _ => error("the scale for the unit isn't declared")
}

extension [U](x: Decimal64Of[U])
  inline def rounded: Decimal64Of[U] = x.round(scaleOf[U], HALF_EVEN)
```

```scala mdoc
println((amount / Decimal64.fromInt(7)).rounded.label)
println(Quantity[Metre](2.1234).rounded.label)
```

Lowercase `c` and `m` are type variables that match any currency and measure. `erasedValue[U]` has the type `U`, but no value,
so the call is replaced by 2 or 3. `eurToPln.rounded` doesn't compile, with your message as the error.

## When units are known at runtime only

A currency code from a parsed message, or a list with prices and quantities together, need a value that represents the unit:
a tag or a wrapper. See [all 4 ways to select behavior by units](select-by-units.md), labels and scales above are the first 2
of them.

## Keep in mind

- If 2 products give different results for the same operation, it doesn't compile until the expected type selects one, like
  `val x: Amount[EUR] = price * quantity`. This works in one scope only, see
  [known issues](../project/known-issues.md#conflicting-products-in-different-scopes-arent-reported)
- `NoUnit` can be a result of a product, but not a factor. For example, a rate multiplied by the opposite one:
  `UnitProduct[("rate", A, B), ("rate", B, A), NoUnit]`
- This model is tested by
  [Decimal64OfSpec](https://github.com/plokhotnyuk/jsoniter-scala/blob/master/jsoniter-scala-decimal64/shared/src/test/scala-3/com/github/plokhotnyuk/jsoniter_scala/decimal64/Decimal64OfSpec.scala),
  that also lists mistakes that don't compile. Borrow it as a start for your domain
