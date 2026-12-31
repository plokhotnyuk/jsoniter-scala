# Catch mixed-up units

Mixing cents with dollars, or a price per 1000 items with a price per item, is a bug that the compiler can find. A unit
of `Decimal64Of` exists in compile time only.

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.decimal64._
import java.math.RoundingMode._

def d(s: String): Decimal64 = Decimal64.fromString(s)
```

## Declare products

One declaration gives a multiplication and both divisions:

```scala mdoc:silent
object Units {
  given cost: UnitProduct["USD/1000 views", "1000 views", "USD"] = UnitProduct.of
  given views: UnitProduct["1000 views", "views/1000 views", "view"] = UnitProduct.of
  given rate: UnitProduct["USD", "EUR/USD", "EUR"] = UnitProduct.of
}

import Units.given

val thousand = Decimal64.fromInt(1000).as["views/1000 views"]
```

## Convert between scales

Bids in advertising are priced per 1000 views, but views are counted one by one. The factor has a unit too, so you can't
multiply where you should divide:

```scala mdoc:silent
val bid = d("2.5").as["USD/1000 views"]
val views = Decimal64.fromInt(120000).as["view"]
val cost = bid * (views / thousand)
```

```scala mdoc
println(cost.show)
```

```scala mdoc:fail
bid + cost
```

## Convert currencies

```scala mdoc:silent
val eurPerUsd = d("0.92").as["EUR/USD"]
```

```scala mdoc
println(cost.multiply(eurPerUsd, 2, HALF_EVEN).show)
```

`cost * eurPerUsd * eurPerUsd` isn't compiled: `cannot multiply numbers with units "EUR" and "EUR/USD", define a given
UnitProduct for them`.

## Select behavior by units

Yen have no cents. Keep such rules in a type class:

```scala mdoc:silent
trait Currency[U] {
  def digits: Int
}

object Currency {
  given usd: Currency["USD"] with { def digits = 2 }
  given jpy: Currency["JPY"] with { def digits = 0 }
}

extension [U](x: Decimal64Of[U])
  def rounded(using c: Currency[U]): Decimal64Of[U] = x.round(c.digits, HALF_EVEN)
  def toMinorUnits(using c: Currency[U]): Long = x.toDecimal64.*(Decimal64.fromUnscaled(1, -c.digits)).toLongExact
```

```scala mdoc
println(d("5").as["USD"].toMinorUnits)
println(d("500").as["JPY"].toMinorUnits)
println(d("1.005").as["USD"].rounded.show)
```

## Keep in mind

- Units aren't written to JSON. If a message has a field with the currency, check it before you call `as`
- Declare types of results, and keep all products in one object, see
  [known issues](../reference/known-issues.md#units-of-decimal64of)
- It isn't a physics library: units aren't simplified. For that see [Soundness](https://github.com/propensive/soundness),
  that inspired units of `Decimal64Of`
