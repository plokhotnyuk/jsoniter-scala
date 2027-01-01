# How-tos

Each how-to solves one problem. Find yours below.

New to jsoniter-scala? Start with [tutorials](../tutorials/index.md). For keys of maps that have own types, see
[the tutorial about custom codecs](../tutorials/custom-codecs.md#write-a-codec-for-keys).

## Shape JSON

<div class="list">

- [Rename fields, classes, and enum values](rename-names.md)\
  Use other names in JSON than in Scala.
- [Choose a representation of ADTs](adt-representations.md)\
  Match the way that other systems show cases of enums and sealed traits.
- [Control default, empty, and null values](default-and-null-values.md)\
  Choose which fields are written, and what `null` means.
- [Distinguish missing and null fields](missing-and-null-fields.md)\
  Support partial updates, where "keep" and "clear" are different.
- [Read and write numbers as strings](numbers-as-strings.md)\
  Work with APIs that put numbers in quotes.
- [Flatten nested objects](flat-objects.md)\
  Keep classes nested when JSON is flat.
- [Pass raw JSON through](raw-json.md)\
  Store or forward a part of JSON without parsing it.
- [Parse schemaless JSON](schemaless-json.md)\
  Read and change JSON when fields aren't known in advance.
- [Validate JSON](validate-json.md)\
  Check JSON when you have no classes for it.

</div>

## Handle special data

<div class="list">

- [Use Base16 and Base64 for bytes](binary-data.md)\
  Write bytes as short text instead of arrays of numbers.
- [Define codecs for unions, opaque, and refined types](unions-and-refined-types.md)\
  Parse to precise types of Scala 3, with your own checks.
- [Read and write timestamps, durations, and special numbers](timestamps.md)\
  Use milliseconds, seconds, durations, `NaN`, and infinity.

</div>

## Calculate with decimals

<div class="list">

- [Replace Double where decimals matter](replace-double.md)\
  Avoid surprises in thresholds, ranges, totals, and keys.
- [Round amounts and measurements](round-decimals.md)\
  Round to digits or steps, and split amounts without losing the rest.
- [Catch mixed-up units](units.md)\
  Let the compiler find mixed doses, currencies, and scales.
- [Model a domain with units](model-units.md)\
  Define generic prices, quantities, and rates, and print them with labels.
- [Select behavior by units](select-by-units.md)\
  Replace matching by types of numbers, which doesn't compile, by one of 4 solutions.

</div>

## Keep it safe and maintainable

<div class="list">

- [Parse untrusted input safely](untrusted-input.md)\
  Go through a checklist for JSON from the Internet.
- [Report errors to API clients](errors-for-clients.md)\
  Return a clear reason without private data.
- [Process huge files and streams](huge-files.md)\
  Read compressed files, skip broken lines, and use several threads.
- [Reduce compilation time and size of codecs](compilation-time.md)\
  Generate less code.
- [Keep JSON stable](stable-json.md)\
  Change classes without breaking clients.

</div>

## Integrate

<div class="list">

- [Use with web frameworks and HTTP clients](web-frameworks.md)\
  Find a ready integration, or write your own.
- [Speed up circe](circe.md)\
  Move from circe step by step.
- [Build for Scala.js, Scala Native, and GraalVM native images](platforms.md)\
  Run the same code on other platforms, and build fast command-line tools.

</div>

## Measure and improve

<div class="list">

- [Run benchmarks](run-benchmarks.md)\
  Get numbers on your hardware, and find reasons by profilers.
- [Squeeze more performance](performance.md)\
  Make messages shorter, and select faster types, buffers, and options.

</div>
