# Replace Double where decimals matter

Most numbers that people and devices write are decimal, and `Double` only approximates them. `Decimal64` keeps up to 16
digits exactly.

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.decimal64._
import java.math.RoundingMode._

def d(s: String): Decimal64 = Decimal64.fromString(s)
```

## Choose a type

| Your numbers | Type |
|---|---|
| Money, rates, measurements, thresholds: up to 16 digits | `Decimal64` |
| More digits, or trailing zeros matter | `BigDecimal` |
| Trigonometry, logarithms, heavy number crunching | `Double` |

## Compare with thresholds

Doses of 0.1 and 0.2 mg are within the limit of 0.3 mg, but `Double` raises a false alarm:

```scala mdoc
println(0.1 + 0.2 <= 0.3)
println(d("0.1") + d("0.2") <= d("0.3"))
```

## Step through a range

Ten steps of a 3D printer by 0.1 mm should give a layer of 1 mm:

```scala mdoc
println((1 to 10).foldLeft(0.0)((sum, _) => sum + 0.1))
println((1 to 10).foldLeft(Decimal64.Zero)((sum, _) => sum + d("0.1")).show)
```

## Get the same total in any order

`Double` totals depend on the order, so readings of the same meters that are summed by different shards or threads give different
results. `Decimal64` totals are exact while they
fit in 16 digits:

```scala mdoc:silent
val xs = List("0.1", "0.2", "0.3")
```

```scala mdoc
println(xs.map(_.toDouble).sum == xs.reverse.map(_.toDouble).sum)
println(xs.map(d).total == xs.reverse.map(d).total)
```

## Use as keys

Equal numbers have the same bits, so they work in sets, as keys of maps, and for hashes of JSON. Round coordinates to get
a cell of a grid:

```scala mdoc:silent
def cell(lat: String, lon: String): (Decimal64, Decimal64) = (d(lat).round(2, HALF_EVEN), d(lon).round(2, HALF_EVEN))
```

```scala mdoc
println(Set(d("1.5"), d("1.50"), d("15e-1")).size)
println(cell("50.0614", "19.9372") == cell("50.0601", "19.9401"))
```

## Subtract timestamps

Seconds since 1970 with microseconds take exactly 16 digits:

```scala mdoc
println(1798720245.123456 - 1798720245.1)
println((d("1798720245.123456") - d("1798720245.1")).show)
```

## Get numbers from an API with Double

`fromDoubleLiteral` restores the decimal number, while `fromDouble` converts the exact binary value:

```scala mdoc
println(Decimal64.fromDoubleLiteral(0.1 + 0.2).show)
println(Decimal64.fromDouble(9.95).show)
```

If numbers come from JSON, then parse them to `Decimal64` directly, without `Double` between.
