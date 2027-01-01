# Round amounts and measurements

Round `Decimal64` numbers to digits or steps, and split amounts without losing anything.

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.decimal64._
import java.math.RoundingMode._

def d(s: String): Decimal64 = Decimal64.fromString(s)
```

## Round to digits

```scala mdoc
println(d("2.345").round(2, HALF_EVEN).show)
println(d("2.345").round(2, HALF_UP).show)
```

`HALF_EVEN` doesn't shift totals and averages of many numbers up, so it fits measurements and statistics. Taxes often require
`HALF_UP`, so check your rules.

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

Cash, tablets, and packs have steps that aren't powers of 10:

```scala mdoc
println(d("19.99").roundTo(d("0.05"), HALF_EVEN).show) // cash with coins of 5 cents
println(d("1.4").roundTo(d("0.25"), FLOOR).show)       // tablets that are cut to quarters
println(d("1234").roundTo(d("50"), CEILING).show)      // screws in packs of 50
```

Don't divide, round, and multiply instead of that, because errors come back:

```scala mdoc
println(Math.rint(0.17 / 0.05) * 0.05)
```

## Split an amount without losing a cent or a drop

Count whole steps, then give the rest of them to the first parts:

```scala mdoc:silent
def split(amount: Decimal64, n: Int, step: Decimal64): List[Decimal64] = {
  val steps = amount./(step, UNNECESSARY).toLongExact
  List.tabulate(n)(i => step * Decimal64.fromLong(steps / n + (if (i < steps % n) 1 else 0)))
}
```

```scala mdoc
println(split(d("100"), 3, d("0.01")).map(_.show)) // a bill of $100 for 3 friends
println(split(d("50"), 3, d("0.1")).map(_.show))   // a sample of 50 mL for 3 test tubes
println(split(d("100"), 3, d("0.01")).total.show)
```

The amount should be positive. An exception is thrown when it isn't a multiple of the step.

## Fail instead of rounding

`...Exact` methods and `UNNECESSARY` throw `ArithmeticException` when digits would be lost:

```scala mdoc
try println(d("2.345").round(2, UNNECESSARY).show)
catch { case ex: ArithmeticException => println(ex.getMessage) }
```
