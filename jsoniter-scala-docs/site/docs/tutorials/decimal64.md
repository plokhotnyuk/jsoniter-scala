# Calculate with Decimal64

Calculate an invoice without errors of `Double`, and without allocations of `BigDecimal`. `Decimal64` is for Scala 3 only.

## Add dependencies

Add one more module to those from [Getting started](getting-started.md):

```scala mdoc:directives
//> using dep com.github.plokhotnyuk.jsoniter-scala::jsoniter-scala-decimal64::@VERSION@
```

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.decimal64._
import com.github.plokhotnyuk.jsoniter_scala.macros._
import java.math.RoundingMode
```

```scala mdoc:invisible
java.util.Locale.setDefault(java.util.Locale.US)
```

## See the problem

```scala mdoc
println(0.1 + 0.2)
println((Decimal64.fromString("0.1") + Decimal64.fromString("0.2")).show)
```

It isn't only about money. Here `Double` selects a wrong bucket of a histogram:

```scala mdoc
println((0.3 / 0.1).toInt)
println((Decimal64.fromString("0.3") / Decimal64.fromString("0.1")).toInt)
```

Print by `show`, because `Decimal64` is stored as `Long`, and `toString` prints its bits.

## Parse an invoice

Codecs are derived as for other types:

```scala mdoc:silent
case class Line(name: String, price: Decimal64, quantity: Int)

case class Invoice(lines: Array[Line], taxRate: Decimal64)

implicit val invoiceCodec: JsonValueCodec[Invoice] = JsonCodecMaker.make

val invoice = readFromString[Invoice](
  """{"lines":[{"name":"Mixer","price":299.99,"quantity":1},{"name":"Whisk","price":4.55,"quantity":3}],"taxRate":0.0825}"""
)
```

## Calculate totals

```scala mdoc:silent
def subtotal(x: Invoice): Decimal64 = {
  var sum = Decimal64.Zero
  x.lines.foreach(line => sum += line.price * Decimal64.fromInt(line.quantity))
  sum
}
```

```scala mdoc
println(subtotal(invoice).show)
```

Numbers from other types are converted explicitly, so no digits can be lost silently.

## Round money

The tax has more than 2 digits after the decimal point. `multiply` rounds the exact product once, by the mode that your
rules require:

```scala mdoc:silent
val tax = subtotal(invoice).multiply(invoice.taxRate, 2, RoundingMode.HALF_UP)
val total = subtotal(invoice) + tax
```

```scala mdoc
println((subtotal(invoice) * invoice.taxRate).show)
println(tax.show)
```

Two separate roundings can give a wrong result:

```scala mdoc:silent
val x = Decimal64.fromString("5.3")
val y = Decimal64.fromString("0.2830188679245283") // the exact product is 1.49999999999999999
```

```scala mdoc
println((x * y).round(0, RoundingMode.HALF_UP).show)
println(x.multiply(y, 0, RoundingMode.HALF_UP).show)
```

Cash in some countries has steps of 0.05. Round to them by `roundTo`:

```scala mdoc
println(total.roundTo(Decimal64.fromString("0.05"), RoundingMode.HALF_EVEN).show)
```

## Format for people

The `d64` interpolator works like `f`:

```scala mdoc
println(d64"Total: $$$total%,.2f")
```

It uses the default locale of the program.

## Prevent mistakes by units

Nothing stops you from adding a price to a number of shares. Units of measurement do that in compile time, and cost
nothing in runtime. Declare one product, and the compiler works out types of divisions too:

```scala mdoc:silent
type Price = Decimal64Of["USD/share"]
type Shares = Decimal64Of["share"]

object Units {
  given cash: UnitProduct["USD/share", "share", "USD"] = UnitProduct.of
}

import Units.given

case class Trade(price: Price, shares: Shares)

implicit val tradesCodec: JsonValueCodec[List[Trade]] = JsonCodecMaker.make

def averagePrice(trades: List[Trade]): Price =
  trades.map(t => t.price * t.shares).total / trades.map(_.shares).total

val trades = readFromString[List[Trade]]("""[{"price":10.5,"shares":100},{"price":11,"shares":300}]""")
```

```scala mdoc
println(averagePrice(trades).show)
```

Swap sides of the division, or mix units in a sum, and it isn't compiled:

```scala mdoc:fail
trades.head.price + trades.head.shares
```

## Know the limits

A number has up to 16 digits, others are rounded half to even. If you need more, or trailing zeros should be kept, use
`BigDecimal`. `fromStringExact` throws an exception instead of rounding:

```scala mdoc
println(Decimal64.fromString("1234567890.123456789").show)
```

See [the reference](../reference/decimal64.md) for all operations.

## Challenge

- **Warm-up.** Split a bill of $100 between 3 friends, by cents. Who pays the last one?
- **Twist.** You save $1000 at 5% per year, and the bank rounds the balance to cents every year. When is it doubled?
- **Boss level.** Travel with units: declare a `UnitProduct` for an exchange rate, and convert the total of trades from USD to
  EUR. What does the compiler say when you multiply by the rate twice?

<details>
<summary>Show a solution of the boss level</summary>

```scala mdoc:silent
object Rates {
  given exchange: UnitProduct["USD", "EUR/USD", "EUR"] = UnitProduct.of
}

import Rates.given

val rate: Decimal64Of["EUR/USD"] = Decimal64.fromString("0.9").as["EUR/USD"]
val euros: Decimal64Of["EUR"] = trades.map(t => t.price * t.shares).total * rate
```

```scala mdoc
println(euros.show)
```

```scala mdoc:fail
euros * rate
```

</details>
