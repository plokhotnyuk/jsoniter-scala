# Decimal64 benchmarks

[`Decimal64`](../docs/reference/decimal64.md) is 5-6 times faster than `BigDecimal` on average, and 2 times faster than DFP.
`Double` calculates 8-13 times faster, but can't store most of decimal numbers exactly, and it is 4-5 times slower in parsing
and formatting.

```scala mdoc:reset-object:invisible
import com.github.plokhotnyuk.jsoniter_scala.docs.Speed
```

## How to read the tables

Scores are throughput: millions of operations per second, in one thread. Greater is better. Benchmarks have two parameters:

- `digits` is the number of significant digits in operands, from 1 to 16. We use 4 for short numbers, like most prices, and
  16 for the longest ones that `Decimal64` can store. Cells with two scores, like `104 / 110`, are for 4 and 16 digits
- `size` is the number of values in arrays that one call of a benchmark handles. We use 1,000,000, because the CPU remembers
  shorter sequences, and that makes results too good. JMH reports arrays per second, so we multiply its scores by `size`

Compared types:

- **DFP** is [a library for Java](https://github.com/epam/DFP) that stores decimal numbers in `Long` too
- **BigDecimal** is the Scala one. `java.math.BigDecimal`, which it wraps, is 1.1 times faster on average
- A dash means that there is no such benchmark for the type

## Average results

```scala mdoc:passthrough
println(Speed.decimal64Comparison)
```

`Decimal64` is slower where the value is below `1x`. `Double` is so fast in arithmetic because CPUs have instructions for it.
DFP is ahead in `fromInt`, in `fromLong` for 16 digits, and slightly in `x * y` for 4 digits.

## Results for 4 / 16 digits

Millions of operations per second, greater is better.

```scala mdoc:passthrough
println(Speed.decimal64)
```

## Memory

Operations of `Decimal64` don't allocate, except for results that are strings or `BigDecimal`. Each arithmetic operation of
`BigDecimal` allocates from 56 to 639 bytes for numbers with 16 digits.

```scala mdoc:passthrough
println(Speed.decimal64Memory(16))
```

## How it was measured

- On [the same machine and JVM](index.md#how-it-was-measured) as for JSON, these are the first results of `Decimal64` from it.
  Results from other JVMs and platforms will be added later
- Numbers are random, with exponents from -32 to 32. `total` sums numbers with 2 digits after the decimal point, and
  `fromInt` and `toIntExact` use integers of up to 9 digits
- All decimal types round to 16 digits, half to even
- `multiply` and `divide` in the table about rounding round the exact result once, but those of DFP round twice. Its
  `fromDouble` and `fromFloat` can return numbers that aren't rounded correctly
- Operations are compared with the closest code for other types, like `f"$x%.2f"` for `d64"$x%.2f"`. See
  [the code of benchmarks](https://github.com/plokhotnyuk/jsoniter-scala/tree/master/jsoniter-scala-benchmark/shared/src/main/scala-3/com/github/plokhotnyuk/jsoniter_scala/benchmark/decimal64)

To measure on your own machine, see [how to run benchmarks](../docs/how-tos/run-benchmarks.md#select-data).
