# Features and limitations

A map of what the library can do, with links to details. See also [comparison with other libraries](../project/comparison.md).

## Safety

- [Limits](security.md) for numbers, maps, sets, and buffers protect from DoS attacks by default
- Only classes that were known at compile time are created, so JSON can't run other code
- Parsing stops at the first error, and shows its offset with [a dump of bytes around it](runtime-configuration.md)
- Duplicated fields are errors, and unknown fields [can be errors too](codec-options.md#parsing-of-fields)
- Codecs never write or return `null` by surprise: it is accepted only for optional values, collections, and
  [fields with default values](../how-tos/default-and-null-values.md#decide-what-null-means)

## Correctness

- JSON is parsed and written by the latest standard, RFC 8259
- Illegal characters in strings are errors, and are never replaced silently
- `Float` and `Double` are written by the shortest text that keeps the exact value
- Numbers that are too long for `Float` and `Double` are rounded half-even

## Speed

- JSON is converted directly between UTF-8 bytes and your types, without trees, reflection, or hash maps of fields
- Primitive values aren't boxed
- Objects are parsed faster when their keys have the same order as fields of the class. Codecs write them in that order
- [`Decimal64`](decimal64.md) and [`Opt`](opt.md) store decimal numbers and optional values without allocations
- [The booster](circe.md) makes circe faster

## Productivity

- One line derives a codec for [a type with all nested ones](supported-types.md), including generic and recursive types
- Your types don't change: macros only add codecs, and annotations are optional
- [Custom codecs](../tutorials/custom-codecs.md) are used automatically when they are in scope
- [Ready configurations](make-methods.md) match circe, OpenAPI, and other common styles
- [Generated code can be printed](make-methods.md#print-generated-code), to check it or to start your own codec from it
- The same sources give the same generated code, so remote build caches work well
- Generated code has no warnings of WartRemover in Scala 2

## Input and output

- [Routines](routines.md) for strings, byte arrays and their parts, byte buffers, and streams
- [Streams of values and huge arrays](../tutorials/streams.md) are parsed without holding them in memory
- [Raw JSON](../how-tos/raw-json.md), [Base16, and Base64](../how-tos/binary-data.md) in custom codecs
- Compact or [indented](runtime-configuration.md) output, and an option to escape all non-ASCII characters

## Platforms

- [JVM, GraalVM native images, Scala.js, and Scala Native](modules.md#platforms), with Scala 2.12, 2.13, and 3
- No dependencies at runtime, except the Scala library, and `scala-java-time` for Scala.js and Scala Native
- Codecs and configurations are `java.io.Serializable`, so they can be sent to other machines by distributed computing
  libraries
- [Compatibility](compatibility.md) is checked for each release

## Limitations

- Bytes should be in UTF-8. For other encodings use `String`, which is much slower
- Unions of different types and [some other types](supported-types.md#not-supported) need custom codecs
- Graphs of instances with cycles can't be written
- `null` in a field that isn't optional throws `NullPointerException` when it is written
- Values are compared with default ones by `equals`, so classes without it should define it to be skipped properly
- [Known issues](../project/known-issues.md) have workarounds
