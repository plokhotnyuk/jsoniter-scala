# Catch mixed-up units

Mixing milligrams with millilitres, cents with dollars, or a price per 1000 items with a price per item, is a bug that the
compiler can find. A unit of `Decimal64Of` exists at compile time only.

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.decimal64._
import java.math.RoundingMode._

def d(s: String): Decimal64 = Decimal64.fromString(s)
```

## Declare products

One declaration gives a multiplication and both divisions:

```scala mdoc:silent
object Units {
  given dose: UnitProduct["mg/kg", "kg", "mg"] = UnitProduct.of
  given volume: UnitProduct["mg/mL", "mL", "mg"] = UnitProduct.of
  given cost: UnitProduct["USD/1000 views", "1000 views", "USD"] = UnitProduct.of
  given views: UnitProduct["1000 views", "views/1000 views", "views"] = UnitProduct.of
  given rate: UnitProduct["USD", "EUR/USD", "EUR"] = UnitProduct.of
}

import Units.given
```

## Calculate a dose

A medicine is dosed by weight, and is sold as a liquid. The dose in mg is a product, and its volume in mL is a quotient:

```scala mdoc:silent
val weight = d("12.4").as["kg"]
val dose = d("7.5").as["mg/kg"] * weight
val volume = dose / d("40").as["mg/mL"]
```

```scala mdoc
println(d64"$dose mg, $volume mL")
println(volume.roundTo(d("0.1").as["mL"], HALF_EVEN).show) // the step of the syringe
```

Multiply by the concentration instead of dividing, and it doesn't compile:

```scala mdoc:fail
dose * d("40").as["mg/mL"]
```

## Convert between scales

Bids in advertising are priced per 1000 views, but views are counted one by one. The factor has a unit too, so you can't
multiply where you should divide:

```scala mdoc:silent
val thousand = Decimal64.fromInt(1000).as["views/1000 views"]
val bid = d("2.5").as["USD/1000 views"]
val views = Decimal64.fromInt(120000).as["views"]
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

`cost * eurPerUsd * eurPerUsd` doesn't compile: `cannot multiply numbers with units "EUR" and "EUR/USD", define a given
UnitProduct for them`.

## Keep in mind

- Matching by types of numbers doesn't compile, see [how to select behavior by units](select-by-units.md)
- Several currencies or measures need generic units, see [how to model a domain](model-units.md)
- Units aren't written to JSON. If a message has a field with the currency, check it before you call `as`
- Declare types of results, and keep all products in one object, see
  [known issues](../project/known-issues.md#units-of-decimal64of)
- It isn't a physics library: units aren't simplified. For that see [Soundness](https://github.com/propensive/soundness),
  that inspired units of `Decimal64Of`
