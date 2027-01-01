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

Numbers from other types are always converted explicitly, because more than 16 digits are rounded. `...Exact` versions, like
`fromLongExact`, throw an exception instead.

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

On JVM it uses the default locale of the program, and on other platforms always `.` and `,`.

## Prevent mistakes by units

Nothing stops you from adding a price to a number of shares. Units of measurement do that at compile time, and cost
nothing at runtime. Declare one product, and the compiler works out types of divisions too:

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

Swap sides of the division, or mix units in a sum, and it doesn't compile:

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

- **Warm-up.** Pancakes for 4 people need 0.35 litres of milk. How much do you need for 6, if your cup has marks for each 0.05
  litres, and it's better to have more than less?
- **Twist.** You save $1000 at 5% per year, and the bank rounds the balance to cents every year. When is it doubled?
- **Boss level.** Travel with units: an electric car needs 0.16 kWh/km, and is charged by 11 kW. Declare products of units, and
  calculate how many hours it takes to charge it for 275 km. What does the compiler say when you multiply the power by the
  distance?

<details>
<summary>Show a solution of the boss level</summary>

```scala mdoc:silent
object CarUnits {
  given trip: UnitProduct["kWh/km", "km", "kWh"] = UnitProduct.of
  given charging: UnitProduct["kW", "h", "kWh"] = UnitProduct.of
}

import CarUnits.given

val distance: Decimal64Of["km"] = Decimal64.fromInt(275).as["km"]
val power: Decimal64Of["kW"] = Decimal64.fromInt(11).as["kW"]
val energy: Decimal64Of["kWh"] = Decimal64.fromString("0.16").as["kWh/km"] * distance
val time: Decimal64Of["h"] = energy / power
```

```scala mdoc
println(time.show)
```

```scala mdoc:fail
power * distance
```

</details>
