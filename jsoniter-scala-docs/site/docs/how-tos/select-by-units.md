# Select behavior by units

Different units often need different limits, precision, or names. But `Decimal64` numbers are `Long` values at runtime, and
their units exist at compile time only, so matching by types doesn't compile. Here are 4 solutions for that, shown on blood
glucose, which is measured in mg/dL in some countries, and in mmol/L in others.

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.decimal64._
import com.github.plokhotnyuk.jsoniter_scala.macros._
import java.math.RoundingMode._
import scala.compiletime.{erasedValue, error}

type Mg = Decimal64Of["mg/dL"]
type Mmol = Decimal64Of["mmol/L"]
type Weight = Decimal64Of["kg"]

def d(s: String): Decimal64 = Decimal64.fromString(s)
```

```scala mdoc:fail
def describe(x: Any): String = x match {
  case _: Mg => "milligrams"
  case _ => "something else"
}
```

## Choose a solution

| When is the unit known? | Solution |
|---|---|
| At compile time, and new units can be added anywhere | [Type class](#use-a-type-class) |
| At compile time, and only a constant depends on it | [Inline match](#use-an-inline-match) |
| In runtime, the same for many numbers | [Tag](#keep-a-tag-next-to-numbers) |
| In runtime, different for each number | [Wrapper](#wrap-each-number) |

Only the wrapper allocates an object for each number.

## Use a type class

Declare an instance for each unit. Limits have units too, so they can't be mixed up:

```scala mdoc:silent
trait Target[U] {
  def low: Decimal64Of[U]
  def high: Decimal64Of[U]
}

object Target {
  given mg: Target["mg/dL"] with {
    def low = d("70").as["mg/dL"]
    def high = d("180").as["mg/dL"]
  }
  given mmol: Target["mmol/L"] with {
    def low = d("3.9").as["mmol/L"]
    def high = d("10").as["mmol/L"]
  }
}

extension [U](x: Decimal64Of[U])
  def inTarget(using t: Target[U]): Boolean = x >= t.low && x <= t.high
```

```scala mdoc
println(d("95").as["mg/dL"].inTarget)
println(d("95").as["mmol/L"].inTarget)
```

A missing instance is found by the compiler:

```scala mdoc:fail
d("70").as["kg"].inTarget
```

Name the instances: generated names of anonymous ones are the same for all string literals.

## Use an inline match

The match is replaced by a constant at compile time. Match by `erasedValue[U]`, because `inline x match` by types of numbers
silently selects `case _`:

```scala mdoc:silent
inline def digitsOf[U]: Int = inline erasedValue[U] match {
  case _: "mg/dL" => 0
  case _: "mmol/L" => 1
  case _: "kg" => 1
  case _ => error("no precision for this unit")
}

extension [U](x: Decimal64Of[U])
  inline def rounded: Decimal64Of[U] = x.round(digitsOf[U], HALF_EVEN)
```

```scala mdoc
println(d("95.4").as["mg/dL"].rounded.show)
println(d("5.27").as["mmol/L"].rounded.show)
```

All units are listed in one place. Generic methods that call `rounded` should be `inline` too, because the unit must be known
in the place of the call.

## Keep a tag next to numbers

A glucose meter sends the unit once for all its readings. Keep it as a value, and matching by it tells the compiler what
`U` is. It also warns when some unit is missed:

```scala mdoc:silent
enum GlucoseUnit[U] {
  case MgPerDl extends GlucoseUnit["mg/dL"]
  case MmolPerL extends GlucoseUnit["mmol/L"]
}

object Units {
  given glucose: UnitProduct["mmol/L", "mg/dL per mmol/L", "mg/dL"] = UnitProduct.of
}

import Units.given

val mgPerMmol = d("18.0156").as["mg/dL per mmol/L"]

final class Readings[U](val unit: GlucoseUnit[U], val values: Array[Decimal64Of[U]]) {
  def average: Decimal64Of[U] = values.total / Decimal64.fromInt(values.length)

  def averageInMmol: Mmol = unit match {
    case GlucoseUnit.MgPerDl => average / mgPerMmol // `average` is `Mg` here
    case GlucoseUnit.MmolPerL => average            // and `Mmol` here
  }
}

object Readings {
  // The only place that selects the unit at runtime
  def apply(unit: String, values: Array[Decimal64]): Readings[?] = unit match {
    case "mg/dL" => new Readings(GlucoseUnit.MgPerDl, values.map(_.as["mg/dL"]))
    case "mmol/L" => new Readings(GlucoseUnit.MmolPerL, values.map(_.as["mmol/L"]))
    case _ => throw new IllegalArgumentException("unknown unit")
  }
}
```

```scala mdoc
println(Readings("mg/dL", Array(d("95"), d("110"))).averageInMmol.rounded.show)
println(Readings("mmol/L", Array(d("5.2"), d("6.1"))).averageInMmol.rounded.show)
```

One tag is enough for the whole array, which is still `Array[Long]` at runtime.

## Wrap each number

A health diary mixes measurements in one list. Wrap each of them by a case of an enum. It's the simplest solution, and JSON
shows what each number means:

```scala mdoc:silent
enum Measurement {
  case Glucose(value: Mmol)
  case BodyWeight(value: Weight)
}

implicit val diaryCodec: JsonValueCodec[List[Measurement]] = JsonCodecMaker.make

val diary = readFromString[List[Measurement]](
  """[{"type":"Glucose","value":5.2},{"type":"BodyWeight","value":70.5},{"type":"Glucose","value":6.1}]"""
)
```

```scala mdoc
println(diary.collect { case Measurement.Glucose(x) => x }.total.show)
```

## Keep in mind

- `as` adds any unit without checks, so call it only where the unit is known, like in `Readings.apply`
- `isInstanceOf` and generic code with `ClassTag` accept numbers with any unit, and even `Long` values
- Solutions can be combined: `averageInMmol.rounded` above uses the tag, and then the inline match
- Units can be generic, like prices in any currency. See how to [print and round them](model-units.md#print-numbers-with-labels)
  by the first 2 solutions
- All 4 solutions are tested by
  [Decimal64OfSpec](https://github.com/plokhotnyuk/jsoniter-scala/blob/master/jsoniter-scala-decimal64/shared/src/test/scala-3/com/github/plokhotnyuk/jsoniter_scala/decimal64/Decimal64OfSpec.scala):
  `Label` is a type class, `scaleOf` is an inline match, `CurrencyTag` is a tag, and `Value` is a wrapper
