# Round prices and amounts

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.decimal64._
import java.math.RoundingMode._

def d(s: String): Decimal64 = Decimal64.fromString(s)
```

## Round to cents

```scala mdoc
println(d("2.345").round(2, HALF_EVEN).show)
println(d("2.345").round(2, HALF_UP).show)
```

`HALF_EVEN` doesn't shift totals of many numbers up. Taxes often require `HALF_UP`, so check your rules.

## Round a product or quotient once

`multiply` and `divide` with a scale round the exact result. With `*` and `round` it is rounded twice, first to 16 digits,
and can be wrong:

```scala mdoc:silent
val x = d("5.3")
val y = d("0.2830188679245283") // the exact product is 1.49999999999999999
```

```scala mdoc
println((x * y).round(0, HALF_UP).show)
println(x.multiply(y, 0, HALF_UP).show)
println(d("100").divide(d("3"), 2, HALF_EVEN).show)
```

`x.fma(y, z)` calculates `x * y + z` with one rounding.

## Round to steps

Cash, prices on exchanges, and packs have steps that aren't powers of 10:

```scala mdoc
println(d("19.99").roundTo(d("0.05"), HALF_EVEN).show)
println(d("19.99").roundTo(d("0.25"), FLOOR).show)
println(d("1234").roundTo(d("50"), CEILING).show)
```

Don't divide, round, and multiply instead of that, because errors come back:

```scala mdoc
println(Math.rint(0.17 / 0.05) * 0.05)
```

## Split an amount without losing cents

Round parts down, then give the rest to the first ones:

```scala mdoc:silent
def split(amount: Decimal64, n: Int): List[Decimal64] = {
  val cent = d("0.01")
  val part = amount.divide(Decimal64.fromInt(n), 2, DOWN)
  val rest = ((amount - part * Decimal64.fromInt(n)) / cent).toIntExact
  List.tabulate(n)(i => if (i < rest) part + cent else part)
}
```

```scala mdoc
println(split(d("100"), 3).map(_.show))
println(split(d("100"), 3).total.show)
```

The amount should be positive and have no more than 2 digits after the decimal point.

## Fail instead of rounding

`...Exact` methods and `UNNECESSARY` throw `ArithmeticException` when digits would be lost:

```scala mdoc
try println(d("2.345").round(2, UNNECESSARY).show)
catch { case ex: ArithmeticException => println(ex.getMessage) }
```
