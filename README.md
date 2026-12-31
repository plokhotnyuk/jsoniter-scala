# jsoniter-scala

[![Actions Build](https://github.com/plokhotnyuk/jsoniter-scala/workflows/build/badge.svg)](https://github.com/plokhotnyuk/jsoniter-scala/actions)
[![Scala Steward](https://img.shields.io/badge/Scala_Steward-helping-brightgreen.svg?style=flat&logo=data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAA4AAAAQCAMAAAARSr4IAAAAVFBMVEUAAACHjojlOy5NWlrKzcYRKjGFjIbp293YycuLa3pYY2LSqql4f3pCUFTgSjNodYRmcXUsPD/NTTbjRS+2jomhgnzNc223cGvZS0HaSD0XLjbaSjElhIr+AAAAAXRSTlMAQObYZgAAAHlJREFUCNdNyosOwyAIhWHAQS1Vt7a77/3fcxxdmv0xwmckutAR1nkm4ggbyEcg/wWmlGLDAA3oL50xi6fk5ffZ3E2E3QfZDCcCN2YtbEWZt+Drc6u6rlqv7Uk0LdKqqr5rk2UCRXOk0vmQKGfc94nOJyQjouF9H/wCc9gECEYfONoAAAAASUVORK5CYII=)](https://scala-steward.org)
[![Gitter Chat](https://badges.gitter.im/Join%20Chat.svg)](https://gitter.im/plokhotnyuk/jsoniter-scala?utm_source=badge&utm_medium=badge&utm_campaign=pr-badge&utm_content=badge)
[![Maven Central](https://img.shields.io/badge/maven--central-2.45.0-blue.svg)](https://repo1.maven.org/maven2/com/github/plokhotnyuk/jsoniter-scala/)

Scala macros for compile-time generation of safe and ultra-fast JSON codecs.

[**Latest results of benchmarks on JVMs**](https://plokhotnyuk.github.io/jsoniter-scala/) that compare parsing and
serialization performance of jsoniter-scala with: [borer](https://github.com/sirthias/borer), 
[circe](https://github.com/circe/circe), 
[circe with jsoniter-scala booster](https://github.com/plokhotnyuk/jsoniter-scala/tree/master/jsoniter-scala-circe),
[fory-json-scala](https://fory.apache.org/docs/next/json/scala),
[jackson-module-scala](https://github.com/FasterXML/jackson-module-scala),
[json4s-jackson](https://github.com/json4s/json4s/tree/master/jackson),
[json4s-native](https://github.com/json4s/json4s/tree/master/native),
[play-json](https://github.com/playframework/play-json),
[play-json with jsoniter-scala booster](https://github.com/evolution-gaming/play-json-tools/tree/master/play-json-jsoniter),
[smithy4s-json](https://github.com/disneystreaming/smithy4s/tree/series/0.19/modules/json),
[spray-json](https://github.com/spray/spray-json), [uPickle](https://github.com/lihaoyi/upickle),
[weePickle](https://github.com/rallyhealth/weePickle), [zio-blocks](https://github.com/zio/zio-blocks), 
[zio-json](https://github.com/zio/zio-json), [zio-schema-json](https://github.com/zio/zio-schema/tree/main/zio-schema-json)
libraries compiled by Scala 3.9.0 with `-opt -opt-inline:**,!java.**` options for optimization and inlining
using different JDK and GraalVM versions on Intel® Core™ Ultra 9 285K CPU @ 3.7GHz (max 5.7GHz, 200S Boost), 
RAM 64Gb DDR5-6400, Ubuntu Server 25.04 (Linux 7.0), and latest versions of JDK 17/21/25/29ea,
GraalVM Community JDK 17/21/25, and GraalVM JDK 17/21/25[*](https://docs.google.com/spreadsheets/d/1IxIvLoLlLb0bxUaRgSsaaRuXV0RUQ3I04vFqhDc2Bt8/edit?usp=sharing).

[**Latest results of benchmarks on browsers**](https://plokhotnyuk.github.io/jsoniter-scala/index-scalajs-arm.html) that
compare performance of jsoniter-scala with: [circe](https://github.com/circe/circe), 
[circe with jsoniter-scala booster](https://github.com/plokhotnyuk/jsoniter-scala/tree/master/jsoniter-scala-circe),
[play-json](https://github.com/playframework/play-json),
[play-json with jsoniter-scala booster](https://github.com/evolution-gaming/play-json-tools/tree/master/play-json-jsoniter),
[smithy4s-json](https://github.com/disneystreaming/smithy4s/tree/series/0.19/modules/json),
[uPickle](https://github.com/lihaoyi/upickle), [zio-blocks](https://github.com/zio/zio-blocks), 
[zio-json](https://github.com/zio/zio-json), and [zio-schema-json](https://github.com/zio/zio-schema/tree/main/zio-schema-json)
libraries compiled by Scala 3.9.0 with `-opt -opt-inline:**,!java.**` options for optimization and inlining
using Scala.js 1.23.0 to ES 2021 with Closure compiler v20240317 optimizations applied on 
Apple M5 Pro CPU @ 3.0GHz (max 4.6GHz, 18-cores), RAM 64Gb LPDDR5X-9600, macOS (Golden Gate 27.2) 
and latest versions of web browsers.

[**Latest results of benchmarks for Scala Native**](https://jmh.morethan.io/?source=https://raw.githubusercontent.com/plokhotnyuk/jsoniter-scala/refs/heads/gh-pages/scala-native.json)
that compare performance of jsoniter-scala with: [borer](https://github.com/sirthias/borer), 
[circe](https://github.com/circe/circe), 
[circe with jsoniter-scala booster](https://github.com/plokhotnyuk/jsoniter-scala/tree/master/jsoniter-scala-circe),
[play-json](https://github.com/playframework/play-json),
[smithy4s-json](https://github.com/disneystreaming/smithy4s/tree/series/0.19/modules/json),
[uPickle](https://github.com/lihaoyi/upickle), [zio-json](https://github.com/zio/zio-json), and
[zio-schema-json](https://github.com/zio/zio-schema/tree/main/zio-schema-json)
libraries compiled by Scala 3.9.0 with `-opt -opt-inline:**,!java.**` options for optimization and inlining
using Scala Native 0.5.13 with LLVM 21 and `-march=native` option on Intel® Core™ Ultra 9 285K CPU @ 3.7GHz (max 5.7GHz, 200S Boost), 
RAM 64Gb DDR5-6400, Ubuntu Server 25.04 (Linux 7.0).

## Contents

- [Acknowledgments](#acknowledgments)
- [Goals](#goals)
- [Features and limitations](#features-and-limitations)
- [**How to use**](#how-to-use)
- [Known issues](#known-issues)
- [How to develop](#how-to-develop)

## Acknowledgments

This library started from macros that reused the reader and writer of
[jsoniter (json-iterator) for Java](https://github.com/json-iterator/java), and then evolved its own core for parsing
and serialization.

The idea to generate codecs by Scala macros and its main details came from
[Kryo Macros](https://github.com/evolution-gaming/kryo-macros) (originally developed by [Alexander Nemish](https://github.com/nau)), adapted for JSON.

Other Scala macros features came from [AVSystem Commons](https://github.com/AVSystem/scala-commons/tree/master/macros/src/main/scala/com/avsystem/commons/macros)
and [magnolia](https://github.com/softwaremill/magnolia).

Ideas for the most efficient parsing and serialization of `java.time.*` values came from the `java.time.OffsetDateTime`
implementation of [DSL-JSON](https://github.com/ngs-doo/dsl-json).

Projects and a blog post behind the safety and performance of parsing and serialization of numbers:
- [XJB](https://github.com/xjb714/xjb) - the most efficient and concise serialization of doubles and floats, based on
  the Schubfach algorithm and other state-of-the-art algorithms
- [rust-lexical](https://github.com/Alexhuszagh/rust-lexical) - the most efficient precise parsing of floats and doubles
- [big-math](https://github.com/eobermuhlner/big-math) - parsing of `BigInt` and `BigDecimal` values with `O(n^1.5)`
  complexity instead of `O(n^2)` of Java's implementations, where `n` is the number of digits
- [James Anhalt's algorithm](https://jk-jeon.github.io/posts/2022/02/jeaiii-algorithm/) - the ingenious printing of
  integers as decimal strings

Projects and a blog post behind SWAR tricks for the JVM:
- [borer](https://github.com/sirthias/borer/blob/fde9d1ce674d151b0fee1dd0c2565020c3f6633a/core/src/main/scala/io/bullet/borer/json/JsonParser.scala#L456) - fast parsing of JSON strings by 8-byte words
- [simdjson](https://github.com/simdjson/simdjson/blob/7e1893db428936e13457ba0e9a5aac0cdfb7bc15/include/simdjson/generic/numberparsing.h#L344) - fast checking of strings for digits by 8-byte words
- [FastDoubleParser](https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130) - fast parsing of numbers by 8-byte words
- [Johnny Lee's article](https://johnnylee-sde.github.io/Fast-time-string-to-seconds/) - fast conversion of time strings
  to seconds

Ideas for type-safe units of measurement of `Decimal64Of` came from [Soundness](https://github.com/propensive/soundness)
by [Jon Pretty](https://github.com/propensive): [string literals as currencies](https://github.com/propensive/soundness/blob/aa8df2e8c8bb329f28376cccaf2989af760153c7/lib/plutocrat/src/core/plutocrat.Currency.scala#L62-L73)
and [units of products selected by the compiler](https://github.com/propensive/soundness/blob/aa8df2e8c8bb329f28376cccaf2989af760153c7/lib/symbolism/src/core/symbolism.Multiplicable.scala#L118-L122).

Big kudos to all contributors:

[![GitHub contributors](https://contrib.rocks/image?repo=plokhotnyuk/jsoniter-scala)](https://github.com/plokhotnyuk/jsoniter-scala/graphs/contributors)

A huge thank you to my [GitHub Sponsors](https://github.com/sponsors/plokhotnyuk) for their support, 
and to JetBrains for providing [excellent tooling](https://jb.gg/OpenSource) that powers this open-source work!

## Goals

1. **Safety**: validate parsed values fail-fast with clear error reports, limit suboptimal data structures with safe
   defaults against DoS attacks, and instantiate only a _fixed_ set of classes during parsing against RCE attacks
2. **Correctness**: support the latest JSON format (RFC-8259), never replace illegally encoded characters of strings
   with placeholders, round too long JSON numbers half-even to their binary representation, and serialize floats and
   doubles to the _shortest_ text without losing precision
3. **Speed**: parse and serialize JSON directly between UTF-8 bytes and your data structures, crazily fast: without
   runtime reflection, runtime code generation, intermediate ASTs, or hash maps, and with minimal allocations and copying
4. **Productivity**: derive codecs for complex types recursively with a one-line macro at _compile-time_ to minimize
   runtime issues, print generated sources to inspect their safety and correctness or to start custom codecs from them,
   and prohibit serialization of `null` values and parsing to them in generated codecs
5. **Ergonomics**: provide the safest defaults for common usage, easily changed by compile-time and runtime
   configurations, annotations, and implicits, pretty print JSON on demand, and show hex dumps in error messages to
   speed up viewing of the error context

## Features and limitations

Features:
- Parses JSON from `String`, `Array[Byte]`, `java.nio.ByteBuffer`, and `java.io.InputStream`/`java.io.FileInputStream`
- Serializes JSON to `String`, `Array[Byte]`, `java.nio.ByteBuffer`, and `java.io.OutputStream`/`java.io.FileOutputStream`
- Parses from and serializes to a part of `Array[Byte]` or `java.nio.ByteBuffer`, set by a position and a limit
- Parses streams of JSON values and JSON arrays from `java.io.InputStream`/`java.io.FileInputStream` without holding
  all input and parsed values in memory
- Parses escaped characters in JSON keys and string values
- Derives codecs for primitives, boxed primitives, Java enums, Scala enumerations, Scala 3 enums, tuples, `String`,
  `BigInt`, `BigDecimal`, `Option`, `Either`, `java.util.UUID`, `java.time.*` (ISO-8601 representation only), Scala
  collections, iterators, arrays (including immutable arrays in Scala 3), module classes, literal types
  (including Scala 3 unions of literals of the same type), value classes, case classes with fields of these types, and
  Scala 3 unions of any of these types, except `Option`, with `Null`, like `String | Null`
- Derives codecs for non-case Scala classes that have getters for all arguments of the primary constructor
- Supports primary constructors with multiple parameter lists and default values, including default values in
  non-first parameter lists that depend on preceding parameters (evaluated for missing fields after parsing all fields
  of a JSON object)
- Supports map keys of primitives, boxed primitives, enums, `String`, `BigInt`, `BigDecimal`, `java.util.UUID`,
  `java.time.*`, literal types (including Scala 3 unions of literals of the same type), and value classes of
  them
- Provides `Decimal64` for Scala 3 in the separate `jsoniter-scala-decimal64` module: an opaque type for IEEE 754-2008
  decimal numbers of up to 16 digits, stored without boxing, with fast arithmetic and comparison operations, and `Decimal64Of`
  for the same numbers with units of measurement checked in compile time, like `Decimal64Of["price"]`. Codecs for both,
  including map keys, are derived automatically
- Provides `Opt` for Scala 3 in the separate `jsoniter-scala-opt` module: an opaque type for optional values, that are
  stored without wrapping and boxing, with inlined `Option`-like methods. Codecs for it are derived automatically
- Supports first-order and higher-kinded types, and type aliases of all types above
- Supports 2 representations of ADTs with a sealed trait or a Scala class as a base type and non-abstract classes or
  objects as leaf classes: a discriminator field with a string value, or string values for objects and wrapper JSON
  objects for classes, with the discriminator value as the key
- Uses implicit value codecs and key codecs from the scope, so custom codecs can add types or change their JSON
  representation
- Uses implicit `Ordering[K]` instances from the scope of the `make` call for sorted maps and sets
- Reads and writes byte arrays as Base16 and Base64 strings (RFC 4648) in custom codecs
- Reads and writes arbitrary bytes or raw values in custom codecs
- Treats fields with default values of the constructor as optional and other fields as required, with no annotations
- Skips serialization of fields with default values, or with empty options, collections, or arrays, for sparse output
- Skips parsing and serialization of fields that are annotated with `@transient` or not defined in the constructor
- Overrides names of constructor fields, ADT leaf classes, Scala 3 enum cases, and values of Java enums emulated in
  Scala 2 with the `@named` annotation
- Reads and writes numbers as strings for fields annotated with `@stringified`
- Preserves the order of instance fields when serializing with generated codecs, and parses objects with keys in
  that order faster
- Reports the hex offset of the error in parse exceptions for `Array[Byte]`, `java.nio.ByteBuffer`, and
  `java.io.InputStream`/`java.io.FileInputStream` input, with an optional hex dump of the input around the error
- Specializes key and value codecs for primitives, so they don't box or unbox values
- Parses from `java.io.InputStream` and serializes to `java.io.OutputStream` without extra buffering
- Uses only black box macros, so codec derivation never changes your types
- Orders generated code to preserve checksums and maximize hit rates of remote build caches
- Prints generated codecs with an implicit `CodecMakerConfig.PrintCodec` in the scope of codec derivation
- Provides predefined derivation calls for common configurations: `makeWithoutDiscriminator`,
  `makeWithRequiredCollectionFields`, `makeWithRequiredCollectionFieldsAndNameAsDiscriminatorFieldName`,
  `makeWithRequiredDefaultFields`, `makeWithSkipNestedOptionValues`, `makeCirceLike`, `makeCirceLikeSnakeCased`,
  `makeOpenapiLike`, and `makeOpenapiLikeWithoutDiscriminator`
- Suppresses all WartRemover warnings of generated codecs for Scala 2.12 and 2.13
- Implements `java.io.Serializable` in codecs and runtime configurations for distributed computing
- Supports simple opaque types like `opaque type Foo = Int` and `opaque type Bar <: String = String`
- Supports tuples with arities greater than 22 in Scala 3, backed by `scala.runtime.TupleXXL`
- Supports named tuples from Scala 3.7 while staying on Scala 3.3 (LTS)
- Supports shading to another package to lock a particular release
- Integrates with circe for faster parsing and serialization of circe AST, and for faster circe codecs
- Supports Scala 2.12, 2.13, and 3.3, JVMs of Java 11+, GraalVM native images, and Scala.js 1.0+ and Scala Native 0.5.14+
  for all supported Scala versions
- Has no runtime dependencies except `scala-library` (all platforms) and `scala-java-time` (a replacement of
  `java.time._` for Scala.js and Scala Native)
- Keeps patch versions backward and forward compatible, and minor versions backward compatible

Limitations:
- Requires UTF-8 for byte input and output; `String` input and output works for other encodings but is much slower
- Doesn't parse escaped characters of strings mapped to numbers, booleans, `java.util.UUID`, `java.time.*` types, and
  byte arrays (Base16 and Base64)
- Doesn't support cyclic graphs of class instances in generated codecs
- Rejects duplicated keys of class instances (except maps) with a parse exception
- Rejects `null` values with `NullPointerException` when serializing
- Rejects `null` values when parsing, except for optional or collection types (parsed as `None` or empty collections)
  and for fields with non-null default values
- Requires correct `equals` implementations for values used directly or in default values of constructor parameters
  (mostly non-case classes and types with custom codecs)
- Requires a time zone database for time zones other than `UTC` on Scala.js and Scala Native, see the
  [scala-java-time documentation](https://cquiroz.github.io/scala-java-time/#time-zones)

Compile-time options of `CodecMakerConfig`:
- Reads and writes numbers as strings (`isStringified`)
- Reads numbers from both JSON numbers and JSON strings, while writing them as before (`allowStringifiedNumbers`)
- Reads integers from JSON numbers with fractions or exponents, like `1.0` or `1e0`, when they are whole numbers
  (`allowDecimalNotationForIntegers`)
- Reads and writes maps as JSON arrays (`mapAsArray`)
- Skips unexpected fields, or rejects them with a parse exception (`skipUnexpectedFields`)
- Turns off skipping serialization of fields with default values (`transientDefault`), empty collections
  (`transientEmpty`), or empty options (`transientNone`)
- Skips serialization of fields with `null` values for Scala 3 union types with `Null` (`transientNull`, Scala 3 only)
- Requires collection fields (`requireCollectionFields`) or fields with default values (`requireDefaultFields`) in JSON
  input
- Uses default values of option and collection fields for missing fields only, instead of also for `null` values and
  empty collections (`useDefaultForNullOrEmpty`)
- Rejects `null` values of collections with a parse exception instead of parsing them as empty collections
  (`allowNullForCollections`)
- Maps names of fields (`fieldNameMapper`), ADT leaf classes (`adtLeafClassNameMapper`), and Java enum values
  (`javaEnumValueNameMapper`) to JSON, with predefined mappers to snake_case, kebab-case, camelCase, or PascalCase
- Sets an optional name of the discriminator field for ADTs (`discriminatorFieldName`)
- Serializes the discriminator field in codecs of ADT leaf classes too (`alwaysEmitDiscriminator`)
- Allows the discriminator field after other fields, which is a parse exception by default (`requireDiscriminatorFirst`)
- Encodes Scala objects of ADTs like circe does (`circeLikeObjectEncoding`)
- Parses and serializes Scala enumerations by ids (`useScalaEnumValueId`)
- Distinguishes `null` and missing fields as `Some(None)` and `None` values of `Option[Option[_]]`
  (`skipNestedOptionValues`)
- Parses both `null` and missing fields as `None` values of `Option[Option[_]]` when nested options are turned on
  (`distinguishNullAndMissingNestedOptions`)
- Limits precision, scale, and digits of parsed `BigDecimal` values (`bigDecimalPrecision`, `bigDecimalScaleLimit`,
  `bigDecimalDigitsLimit`: 34, 6178, and 308 by default)
- Limits digits of parsed `BigInt` values (`bigIntDigitsLimit`: 308 by default)
- Limits values of parsed bit sets (`bitSetValueLimit`: 1024 by default)
- Limits inserts when parsing maps or sets (`mapMaxInsertNumber`, `setMaxInsertNumber`: 1024 by default)
- Allows recursive data structures, which are a compilation error by default (`allowRecursiveTypes`)
- Turns off derivation of codecs for nested classes, objects, ADTs, and enums, requiring implicit codecs like circe's
  semi-automatic derivation, and custom key codecs for map keys of value classes (including inlined one-value classes)
  and enums, or value codecs when `mapAsArray` is turned on, while options, tuples, Scala 3 named tuples and opaque types
  (but not their underlying types), recursive references to the derived type, and cases of derived ADTs are still
  derived (`deriveNestedClasses`). Unlike circe, value classes are serialized as their values, implicit codecs of ADT
  leaf classes are ignored when the discriminator field is used, and `allowRecursiveTypes` doesn't check recursion
  across implicit codecs, so derive mutually recursive types in one codec to keep that check for untrusted input
- Turns off checking of field duplication for smaller and faster codecs (`checkFieldDuplication`)
- Turns off generation of decoding or encoding for faster derivation and smaller class/JS/binary size (`encodingOnly`,
  `decodingOnly`)
- Inlines codecs of non-value classes that have a one-argument primary constructor (`inlineOneValueClasses`)
- Supports the `scala.transient` annotation (`scalaTransientSupport`)

Runtime options of `ReaderConfig` and `WriterConfig`:
- Escapes non-ASCII chars for ASCII-only output (`escapeUnicode`)
- Indents output with the given number of spaces per level, or writes compact output by default (`indentionStep`)
- Turns on stack traces of exceptions for debugging, which are off by default for performance
  (`throwReaderExceptionWithStackTrace`, `throwWriterExceptionWithStackTrace`)
- Turns off hex dumps in parse exceptions for performance (`appendHexDumpToParseException`), or sets their size in
  16-byte lines before and after the error line (`hexDumpSize`: 2 by default)
- Turns off the check for non-whitespace bytes after the parsed value (`checkForEndOfInput`)
- Sets max and preferred sizes of input buffers for parsing from `java.io.InputStream` or `java.nio.DirectByteBuffer`
  (`maxBufSize`, `preferredBufSize`: 32 MiB and 32 KiB by default)
- Sets max and preferred sizes of char buffers for parsing strings, including Base16 and Base64 encoded ones
  (`maxCharBufSize`, `preferredCharBufSize`: 4M and 4K chars by default)
- Sets the preferred size of output buffers for all outputs except byte arrays and heap byte buffers passed as
  arguments (`preferredBufSize`: 32 KiB by default)

Last releases for older platforms:
- [**v2.13.5.2**](https://github.com/plokhotnyuk/jsoniter-scala/releases/tag/v2.13.5.2): support of JDK 8, and
  native images of earlier GraalVM versions
- [**v2.13.3.2**](https://github.com/plokhotnyuk/jsoniter-scala/releases/tag/v2.13.3.2): support of Scala 2.11
- [**v2.30.2**](https://github.com/plokhotnyuk/jsoniter-scala/releases/tag/v2.30.2): support of Scala Native 0.4

For upcoming features and fixes see [Commits](https://github.com/plokhotnyuk/jsoniter-scala/commits/master)
and [Issues page](https://github.com/plokhotnyuk/jsoniter-scala/issues).

## How to use

Let's assume that you have the following data structures:
```scala
case class Device(id: Int, model: String)

case class User(name: String, devices: Seq[Device])
```

Add the core library with a "compile" scope and the macros library with "compile-internal" or "provided" scopes to your 
list of sbt dependencies:
```sbt
libraryDependencies ++= Seq(
  // Use the %%% operator instead of %% for Scala.js and Scala Native 
  "com.github.plokhotnyuk.jsoniter-scala" %% "jsoniter-scala-core" % "2.45.0",
  // Use the "provided" scope instead when the "compile-internal" scope is not supported  
  "com.github.plokhotnyuk.jsoniter-scala" %% "jsoniter-scala-macros" % "2.45.0" % "compile-internal"
)
```
To use `Decimal64` with Scala 3, also add its module with a "compile" scope (available since 2.46.0):
```sbt
libraryDependencies += "com.github.plokhotnyuk.jsoniter-scala" %% "jsoniter-scala-decimal64" % "2.45.0"
```
To use `Opt` with Scala 3, also add its module with a "compile" scope (available since 2.46.0):
```sbt
libraryDependencies += "com.github.plokhotnyuk.jsoniter-scala" %% "jsoniter-scala-opt" % "2.45.0"
```
```scala
import com.github.plokhotnyuk.jsoniter_scala.opt._

case class Banner(id: Opt[String] = Opt.empty, w: Opt[Int] = Opt.empty, h: Opt[Int] = Opt.empty) // has `String`, `int`, and `int` fields

def area(x: Banner): Int = x.w.getOrElse(0) * x.h.getOrElse(0)
```
`Opt` reserves one value of each type for `Opt.empty`: `MinValue` for `Byte`, `Short`, `Int`, `Long`, `Float`, and
`Double`, `MaxValue` for `Char`, and `null` for reference types, `IArray`, and named tuples. `Opt(x)` throws
`IllegalArgumentException` for reserved values of primitive types, and parsing of them fails with a decoding error.
`Boolean` is stored as `Byte`, and `Decimal64` is stored as `long` and never uses the reserved bits, so they have no
restrictions. Values are boxed in generic code, like in `List[Opt[Int]]`. Use `x.fold("none")(_.toString)` for printing
(with `_.show` for `Decimal64`), because `toString` prints stored values, and `Array.fill(n)(Opt.empty[Int])` for
arrays, because elements of new ones are `0` or `false`. `Unit`, value classes, nested `Opt`, arrays of `Opt`
with `IArray` or named tuples, and tagged types like `Int & Tag` aren't supported, see ScalaDoc of `Opt` for workarounds.

`Opt` has methods of `Option` with the same names, except `flatten`, and `Opt.when` with `Opt.unless`, so in most cases
it can replace `Option` without changes of code that uses them. Instead of pattern matching by `Some` and `None` use
`fold` or `isDefined`, and instead of `==` use `===`. As `Option`, it is converted implicitly to `Iterable` to use
other methods of collections, like `toSeq` or `size`, and to mix values with collections, like `List(1) ++ Opt(2)` or
`List(Opt(1)).flatten`, but values of primitive types are boxed by the conversion. `x.collect { case 1 => "one" }` is
compiled to the pattern matching without creation of the partial function.

When the reserved value of a primitive type is a valid value for you, use a union with `Null` instead:
```scala
case class Reading(min: Int | Null = null, max: Int | Null = null) // all `Int` values are supported, including `Int.MinValue`

def minOrZero(x: Reading): Int = x.min match
  case v: Int => v
  case _ => 0
```
`T | Null` allocates less than `Option[T]`: a primitive value is boxed, but not wrapped by `Some`, and `null` allocates
nothing. It doesn't need the `jsoniter-scala-opt` module, and codecs for it are derived too, see [known issues](#known-issues)
for restrictions. For reference types `Opt[T]` and `T | Null` are both stored as is, without additional allocations.

At the start of a Scala CLI script, use the "dep" scope for the core library and the "compileOnly.dep" scope for the
macros library:
```scala
//> using dep "com.github.plokhotnyuk.jsoniter-scala::jsoniter-scala-core::2.45.0"
//> using compileOnly.dep "com.github.plokhotnyuk.jsoniter-scala::jsoniter-scala-macros::2.45.0"
```

Derive a codec for the top-level type to parse or serialize:
```scala
import com.github.plokhotnyuk.jsoniter_scala.macros._
import com.github.plokhotnyuk.jsoniter_scala.core._

given userCodec: JsonValueCodec[User] = JsonCodecMaker.make
```

That's it! You have derived a `com.github.plokhotnyuk.jsoniter_scala.core.JsonValueCodec` for the whole nested data
structure. Nested classes like `Device` need their own codecs only to parse or serialize them separately from `User`,
or with a different derivation configuration.

Now use it for parsing and serialization from/to `String`:
```scala
val user = readFromString[User]("""{"name":"John","devices":[{"id":1,"model":"HTC One X"}]}""")
val json = writeToString(User("John", Seq(Device(2, "iPhone X"))))
```

For the network or disks, parse and serialize bytes, which is much more efficient:
- byte arrays using `readFromArray`/`writeToArray`
- byte sub-arrays using `readFromSubArray`/`writeToSubArray`
- `java.nio.ByteBuffer` instances using `readFromByteBuffer`/`writeToByteBuffer`
- `java.io.InputStream`/`java.io.OutputStream` instances using `readFromStream`/`writeToStream`

Parsing from bytes also validates UTF-8 encoding and throws a parse exception for malformed bytes.

To print the generated code of codecs, add the following line to the scope of codec derivation before the `make` call:

```scala
given CodecMakerConfig.PrintCodec with {}
```

For more use cases, see the tests:
- [JsonCodecMakerSpec](https://github.com/plokhotnyuk/jsoniter-scala/blob/master/jsoniter-scala-macros/shared/src/test/scala/com/github/plokhotnyuk/jsoniter_scala/macros/JsonCodecMakerSpec.scala)
- [PackageSpec](https://github.com/plokhotnyuk/jsoniter-scala/blob/master/jsoniter-scala-core/shared/src/test/scala/com/github/plokhotnyuk/jsoniter_scala/core/PackageSpec.scala)
- [JsonReaderSpec](https://github.com/plokhotnyuk/jsoniter-scala/blob/master/jsoniter-scala-core/shared/src/test/scala/com/github/plokhotnyuk/jsoniter_scala/core/JsonReaderSpec.scala)
- [JsonWriterSpec](https://github.com/plokhotnyuk/jsoniter-scala/blob/master/jsoniter-scala-core/shared/src/test/scala/com/github/plokhotnyuk/jsoniter_scala/core/JsonWriterSpec.scala)

Specs of Scala 3 only features are in [this directory](https://github.com/plokhotnyuk/jsoniter-scala/tree/master/jsoniter-scala-macros/shared/src/test/scala-3/com/github/plokhotnyuk/jsoniter_scala/macros).

```text
NOTE: Until official docs will be published, please, use all these tests as tutorials and how-tos to help in your 
journey to become happy users. Also, they are recommended to skim through for checking of your expectation before
selection of this library among others.
```

Online services that generate initial versions of your data structures from JSON samples:
- [json2caseclass](https://json2caseclass.cleverapps.io/)
- [json-to-scala-case-class](https://transform.now.sh/json-to-scala-case-class/)
- [json2classes](https://chadselph.github.io/json2classes/)
- [quicktype](https://app.quicktype.io/)

Samples of integration with web frameworks and HTTP servers:
- [akka-http](https://github.com/hseeberger/akka-http-json/blob/master/akka-http-jsoniter-scala/src/test/scala/de/heikoseeberger/akkahttpjsoniterscala/ExampleApp.scala)
- [blaze](https://github.com/TechEmpower/FrameworkBenchmarks/blob/b3a39dcd95b207cd2509d7bbf873a0dfb91097f5/frameworks/Scala/blaze/src/main/scala/Main.scala)
- [colossus](https://github.com/TechEmpower/FrameworkBenchmarks/blob/b3a39dcd95b207cd2509d7bbf873a0dfb91097f5/frameworks/Scala/colossus/src/main/scala/example/Main.scala)
- [http4s](https://github.com/TechEmpower/FrameworkBenchmarks/blob/d1f960b2d4d6ea7b5c30a3ef2a8b47670f346f1c/frameworks/Scala/http4s/src/main/scala/WebServer.scala)
- [pekko-http](https://github.com/pjfanning/pekko-http-json/blob/d8ca725bb5621e46c6df0c739ef83eb9f96bb3f1/pekko-http-jsoniter-scala/src/test/scala/com/github/pjfanning/pekkohttpjsoniterscala/ExampleApp.scala)
- [Play (with Netty native transport)](https://github.com/plokhotnyuk/play/tree/master/src/main/scala/microservice)
- [youi](https://github.com/TechEmpower/FrameworkBenchmarks/blob/master/frameworks/Scala/youi/src/main/scala/example/Main.scala)
- [zio-http](https://github.com/TechEmpower/FrameworkBenchmarks/blob/master/frameworks/Scala/zio-http/src/main/scala/Main.scala)

Usages of jsoniter-scala in OSS libraries:
- [akka-http-json](https://github.com/hseeberger/akka-http-json) - integrates some of the best JSON libs in Scala with Akka HTTP 
- [bootzooka](https://github.com/softwaremill/bootzooka) - a project to quickly start developing a Scala-based microservice or web app,
  without the need to write login, user registration etc.
- [caliban](https://github.com/ghostdogpr/caliban) - a purely functional library for building GraphQL servers and 
  clients in Scala
- [cats-eo](https://github.com/constructive-programming/eo) - existential optics library for Scala3 based on cats
- [dijon](https://github.com/jvican/dijon) - support of schema-less JSON using safe and efficient AST representation
- [geo-scala](https://github.com/gnieh/geo-scala) - a core AST and utilities for GeoJSON (RFC 7946) and more
- [iron](https://github.com/Iltotore/iron) - a lightweight library for refined types in Scala 3
- [kafka-serde-scala](https://github.com/azhur/kafka-serde-scala) - implicitly converts typeclass encoders to kafka Serializer, Deserializer, Serde
- [kindlings](https://github.com/kubuszok/kindlings) - hearth fire starter - incubator/dogfooding for Hearth-based macro libraries
- [linkml-scala](https://github.com/NeverBlink-OSS/linkml-scala) - a fast, portable (JS/JVM/native), and robust implementation of LinkML for cross-language data modeling
- [logging4s](https://github.com/logging4s/logging4s) - structured logging for Scala 3
- [neotype](https://github.com/kitlangton/neotype) - a friendly newtype library for Scala 3
- [openapi-generator](https://github.com/OpenAPITools/openapi-generator) - a generator for Scala3 + sttp4 + jsoniter-scala
- [oath](https://github.com/scala-jwt/oath) - yet another scala-jwt library which has the aim to enhance user experience
- [pekko-http-json](https://github.com/pjfanning/pekko-http-json) - integrates some of the best JSON libs in Scala with Pekko HTTP 
- [play-json-jsoniter](https://github.com/evolution-gaming/play-json-tools) - provides the fastest way to convert an 
  instance of `play.api.libs.json.JsValue` to byte array (or byte buffer, or output stream) and read it back
- [scalapb-jsoniter](https://github.com/hoangmaihuy/scalapb-jsoniter) - JSON/Protobuf convertors for ScalaPB use jsoniter-scala  
- [scalatest-json](https://github.com/stephennancekivell/scalatest-json) - Scalatest matchers with appropriate equality 
  and descriptive error messages
- [smithy4s-json](https://github.com/disneystreaming/smithy4s) - JSON protocol of [Smithy](https://awslabs.github.io/smithy/)
  tooling for Scala
- [sttp](https://github.com/softwaremill/sttp) - the Scala HTTP client you always wanted! 
- [sttp-oauth2](https://github.com/polyvariant/sttp-oauth2) - OAuth2 client library implemented in Scala using sttp 
- [tapir](https://tapir.softwaremill.com/en/latest/endpoint/json.html#jsoniter-scala) - typed API descRiptions
- [zio-gcp](https://github.com/AnyMindGroup/zio-gcp) - collection of generated Google Cloud clients for ZIO with authentication
- [zio-schema-jsoniter](https://github.com/jirihausner/zio-schema-jsoniter) - jsoniter-scala codecs for zio-schema

For usages in other OSS projects, see the `Dependents` section of the [project's Scala Index page](https://index.scala-lang.org/plokhotnyuk/jsoniter-scala)

To keep up with the latest releases, use the [sbt-updates plugin](https://github.com/rtimush/sbt-updates) or the
[Scala Steward service](https://github.com/scala-steward).

## Known issues

1. Parsing doesn't limit the total length of JSON input.

Workaround: check the length of untrusted input before `readFromStream` or other `read...` calls. Parse JSON arrays or
whitespace-separated JSON values with `scanJsonArrayFromStream` or `scanJsonValuesFromStream` instead of
`readFromStream`. If the length of an input stream is unknown, wrap it to throw an exception when the limit is exceeded.
Don't just end the stream, because it can silently truncate numbers.

2. Compilation of a `make` call fails when its configuration depends on code from the same compilation module, because
the configuration is evaluated at compile time:
```
[error] Cannot evaluate a parameter of the 'make' macro call for type 'full.name.of.YourType'. It should not depend on
        code from the same compilation module where the 'make' macro is called. Use a separated submodule of the project
        to compile all such dependencies before their usage for generation of codecs.
```
Scala 3 fails with `Can't evaluate compile-time expression` for name mappers and `Expected a known value` for other
options.

Workaround: compile such dependencies in a separate submodule. In Scala 3, use `inline val` for values of other options
(a separate submodule doesn't help for them) and `inline def` for configurations, that works in the same module too:
```scala
object Configs {
  inline val transientDefault = false

  inline def snakeCase: CodecMakerConfig =
    CodecMakerConfig.withFieldNameMapper(JsonCodecMaker.enforce_snake_case).withTransientDefault(transientDefault)
}

given JsonValueCodec[Device] = JsonCodecMaker.make(Configs.snakeCase)
```
The Scala 2 compiler can fail with the same error even when the configuration has no clear dependencies on other code.
Simpler workarounds for those cases:
- use `make` or `make...` macro calls without parameters 
- isolate the `make` macro call in a separate object, like in [this PR](https://github.com/plokhotnyuk/play/pull/5/files)
- make jsoniter-scala imports local, like [here](https://github.com/plokhotnyuk/play/blob/master/src/main/scala/microservice/HelloWorld.scala#L6-L7)
and [here](https://github.com/plokhotnyuk/play/blob/master/src/main/scala/microservice/HelloWorldController.scala#L12)
- use `sbt clean compile stage` or `sbt clean test stage` instead of just `sbt clean stage`, like in
[this repo](https://github.com/hochgi/HTTP-stream-exercise/tree/jsoniter-2nd-round)
- use `mill clean` if mill's native BSP support is used in IntelliJ IDEA
- keep only one version of jsoniter-scala on the classpath: different versions (e.g. from transitive dependencies) cause
  this error. Find them with `dependencyTree`/[`dependencyGraph`](https://www.scala-sbt.org/sbt-dependency-graph) and
  remove them with [exclusionRules](https://www.scala-sbt.org/1.x/docs/Library-Management.html#Exclude+Transitive+Dependencies)

3. In Scala 3, compilation of `make` calls fails for name mappers with extractors in patterns (like `case s"x$y"`),
mutable variables, loops, or local methods, because the macro interprets their expressions.

Workaround: move them to a method of an object in a separate submodule, and call it:
```scala
JsonCodecMaker.make[Device](CodecMakerConfig.withFieldNameMapper { case s => NameMappers.toUpperSnakeCase(s) })
```

4. Nested parsing or serialization routines fail with
   [unexpected errors](https://github.com/plokhotnyuk/jsoniter-scala/issues/923) or silently give wrong results, because
   they reuse the same `JsonReader` or `JsonWriter` instance of the current thread:
```scala
scanJsonValuesFromStream[String](in) { s =>
  println(readFromString[Device](s))
  true
}
```

Workaround: use `...Reentrant` routines for all but the innermost call. They create a new `JsonReader` or `JsonWriter`
instance on each call:
```scala
scanJsonValuesFromStreamReentrant[String](in) { s =>
  println(readFromString[Device](s))
  true
}
```

5. Scala.js doesn't support Java enums compiled from Java sources, so linking fails with errors like:
```
[error] Referring to non-existent class com.github.plokhotnyuk.jsoniter_scala.macros.Level
[error]   called from private com.github.plokhotnyuk.jsoniter_scala.macros.JsonCodecMakerSpec.$anonfun$new$24()void
[error]   called from private com.github.plokhotnyuk.jsoniter_scala.macros.JsonCodecMakerSpec.$anonfun$new$1()void
[error]   called from constructor com.github.plokhotnyuk.jsoniter_scala.macros.JsonCodecMakerSpec.<init>()void
[error]   called from static constructor com.github.plokhotnyuk.jsoniter_scala.macros.JsonCodecMakerSpec.<clinit>()void
[error]   called from core module analyzer
```

Workaround for Scala 2: emulate Java enums, the same for all platforms:
```scala
object Level {
  val HIGH: Level = new Level("HIGH", 0)
  val LOW: Level = new Level("LOW", 1)
  
  val values: Array[Level] = Array(HIGH, LOW)

  def valueOf(name: String): Level =
    if (HIGH.name() == name) HIGH
    else if (LOW.name() == name) LOW
    else throw new IllegalArgumentException(s"Unrecognized Level name: $name")
}

final class Level private (name: String, ordinal: Int) extends Enum[Level](name, ordinal)
```
If the enum is used by Java code or `java.util.EnumMap`, keep its Java source for JVM only, and the emulation for Scala.js
and Scala Native.

Workaround for Scala 3, the same for all platforms:
```scala
enum Level extends Enum[Level] {
  case HIGH
  case LOW
}
```

6. The Scala 3 compiler generates the same name for anonymous `given` codecs of a generic type with different type
parameters:
```scala
case class DeResult[T](isSucceed: Boolean, data: T, message: String)

case class RootPathFiles(files: List[String])

given JsonValueCodec[DeResult[Option[String]]] = JsonCodecMaker.make
given JsonValueCodec[DeResult[RootPathFiles]] = JsonCodecMaker.make
```
So compilation fails with an error like this:
```
[error] 7 |  given JsonValueCodec[DeResult[RootPathFiles]] = JsonCodecMaker.make
[error]   |        ^
[error]   |        Conflicting definitions:
[error]   |        final lazy given val given_JsonValueCodec_DeResult: JsonValueCodec[DeResult[Option[String]]] and
[error]   |        final lazy given val given_JsonValueCodec_DeResult: JsonValueCodec[DeResult[RootPathFiles]]
```
Workaround: name the codec instances:
```scala
given codecOfDeResult1: JsonValueCodec[DeResult[Option[String]]] = JsonCodecMaker.make
given codecOfDeResult2: JsonValueCodec[DeResult[RootPathFiles]] = JsonCodecMaker.make
```
or gather private type aliases with `given` definitions in a trait:
```scala
trait DeResultCodecs:

  private type DeResult1 = DeResult[Option[String]]
  private type DeResult2 = DeResult[RootPathFiles]

  given JsonValueCodec[DeResult1] = JsonCodecMaker.make
  given JsonValueCodec[DeResult2] = JsonCodecMaker.make

end DeResultCodecs

object DeResultCodecs extends DeResultCodecs

import DeResultCodecs.given
```

7. `JsonCodecMaker.make` calls fail to derive codecs for Scala 3 union types (except unions of literals of the
same type, like `"A" | "B"`, unions of a supported type with `Null`, like `String | Null`, and unions where other types are
redundant, like `List[Int] | Seq[Int]`), including opaque types of them.

Without the `-Yexplicit-nulls` compiler option, the compiler infers `String` instead of `String | Null` as a type of the
root value, so please pass it explicitly, like here: `given JsonValueCodec[String | Null] = JsonCodecMaker.make[String | Null]`.

Types with different empty values, like `Option[T] | Null`, `Option[T | Null]`, `Opt[T] | Null`, `Opt[Option[T]]`, and
`Option[Opt[T]]`, are also not supported, because all these values are serialized to the same JSON `null`. Use `Option[T]`,
`T | Null`, or `Opt[T]` instead, or define a custom codec for the whole type, like `Opt[Option[T]]`, because a codec for
`Option[T]` isn't enough. Only encoding-only codecs support them without that.

JSON `null` is parsed to `null` of `T | Null`, and `null` is serialized to JSON `null` without calling a custom codec of `T`.
Missing fields are set to `null`, not to `nullValue` of that codec. If the codec handles JSON `null` or `null` values itself,
like codecs for JSON ASTs do, then define it for the union too:
```scala
given JsonValueCodec[Json | Null] = jsonCodec.asInstanceOf[JsonValueCodec[Json | Null]]
```

For types that are wrapped by opaque types or value classes, custom codecs should serialize their empty values to other JSON than
`null` to be distinguished in unions with `Null`.

Without the `-Yexplicit-nulls` compiler option, or with `unsafeNulls`, the compiler doesn't distinguish implicit codecs for `T`
and `T | Null`. The macro does that by their declared types, and reports a compile-time error when a suitable codec cannot be
selected:
- parameterless codecs for `T` and `T | Null` that are defined in the same scope are ambiguous
- a codec for `T | Null` isn't used for `T`, a codec for `List[T | Null]` isn't used for `List[T]`, and a generic codec, like
`given [A](using JsonValueCodec[A]): JsonValueCodec[List[A]]`, isn't used when a codec for `T | Null` was passed to it, or summoned
by its inline code, instead of a codec for `T`, or vice versa

A codec for `List[T]` isn't used for `List[T | Null]` too, but a new codec is derived with a compile-time warning. Define implicit
codecs for both types when they should have the same JSON representation.

Implicit values that are summoned by inline codecs are checked only when their types depend on type parameters of the codec. Codecs
for `A | Null` should be passed to them by `using` parameters, because `summonInline[JsonValueCodec[A | Null]]` isn't distinguished
from `summonInline[JsonValueCodec[A]]`.

A codec for `T` is preferred for `T | Null` over codecs for any type, like `given [A]: JsonValueCodec[A]`, unless the
`-Yexplicit-nulls` compiler option is turned on.

Codecs for any type get `null` values of `T | Null` too. If they don't expect `null`, then use an upper bound to skip them for such
values, like here: `given [A <: AnyRef: ClassTag]: JsonValueCodec[A]`. Bounds don't skip nested `null` values without the
`-Yexplicit-nulls` compiler option, so `given [A <: AnyRef]: JsonValueCodec[List[A]]` is used for `List[T | Null]`.

With Scala versions before 3.7 a codec for `T` can also hide a codec for `T | Null`, or vice versa. It is reported when the hidden
codec is defined in an enclosing class or object, or when it has parameters or is ambiguous in the implicit scope of `T`, like
companion objects of `T` and its parents. Hidden codecs that are local, imported, or top-level cannot be detected.

Prefer to define only the codec for `T` as implicit, it is also used for values of `T | Null`:
```scala
given fooCodec: JsonValueCodec[Foo] = ??? // a custom codec
val nullableFooCodec: JsonValueCodec[Foo | Null] = JsonCodecMaker.make[Foo | Null] // uses `fooCodec`
```
Use `JsonCodecMaker.make[Foo]` in definitions of custom codecs for `Foo`. In classes of these codecs `make[Foo | Null]` ignores
implicit codecs for `Foo` that are defined outside of the class. When a custom codec for `Foo` calls a codec for `Foo | Null`
that is made in another object, they call each other endlessly.

To use generic codecs for types with nullable type arguments, like `List[Foo | Null]`, define the codec for `Foo | Null` as implicit
instead of the codec for `Foo`, or declare the generic codec for `List[A | Null]` and handle `null` values in it.
If codecs for both `T` and `T | Null` are required, then use the `-Yexplicit-nulls` compiler option.

Workaround: define custom codecs for other union types with `implicit val` before the `JsonCodecMaker.make` call, like [here](https://github.com/plokhotnyuk/jsoniter-scala/blob/7da4af1c45e11f3877708ab6d394dad9f92a3766/jsoniter-scala-macros/shared/src/test/scala-3/com/github/plokhotnyuk/jsoniter_scala/macros/JsonCodeMakerNewTypeSpec.scala#L16-L45)
and [here](https://github.com/plokhotnyuk/jsoniter-scala/blob/7da4af1c45e11f3877708ab6d394dad9f92a3766/jsoniter-scala-macros/shared/src/test/scala-3/com/github/plokhotnyuk/jsoniter_scala/macros/JsonCodeMakerNewTypeSpec.scala#L47-L137).

8. The default name mapper strips simple names of ADT leaf classes or objects up to the last dot, if they contain dots.

Workaround: use the `@named` annotation, like here:
```scala
sealed abstract class Version(val value: String)

object Version {
  @named("8.10") case object `8.10` extends Version("8.10")

  @named("8.09") case object `8.09` extends Version("8.9")
}
```

9. Parsing of JSON strings (including keys of maps) to numbers, booleans, `java.util.UUID`, `java.time.*` values, or byte
arrays (Base16 and Base64) fails for escaped ASCII characters.

Workaround: use custom codecs that parse those values as strings and then convert them, like here:
```scala
implicit val customCodecOfOffsetDateTime: JsonValueCodec[OffsetDateTime] = new JsonValueCodec[OffsetDateTime] {
  private val defaultCodec: JsonValueCodec[OffsetDateTime] = JsonCodecMaker.make[OffsetDateTime]

  def nullValue: OffsetDateTime = null

  def decodeValue(in: JsonReader, default: OffsetDateTime): OffsetDateTime = {
    in.setMark()
    try {
      val x = in.readOffsetDateTime(default) // fast path for values without escaped characters
      in.resetMark()
      x
    } catch {
      case _: JsonReaderException =>
        in.rollbackToMark()
        val s = in.readString(null)
        try readFromStringReentrant("\"" + s + "\"")(defaultCodec) catch {
          case NonFatal(_) => in.decodeError("illegal offset date time")
        }
    }
  }

  def encodeValue(x: OffsetDateTime, out: JsonWriter): Unit = out.writeVal(x)
}
```

10. `implicit def` and `inline given` methods that generate custom codecs duplicate codec instances. The Scala 3
compiler warns with `New anonymous class definition will be duplicated at each inline site` for some `inline given` cases,
and silently duplicates codec instances in other cases.

Workaround: convert methods of codec generation to `def` and derive custom codecs explicitly, like here:
```scala
object Tags {
  opaque type Tagged[+V, +T] = Any

  type @@[+V, +T] = V & Tagged[V, T]

  def tag[T]: [V] => V => V @@ T = [V] => (v: V) => v
}

object Graph {
  import Tags.{@@, tag}

  def tagJsonValueCodec[V, T](codec: JsonValueCodec[V]): JsonValueCodec[V @@ T] = new JsonValueCodec[V @@ T]:
    //println("+1")
    override def decodeValue(in: JsonReader, default: V @@ T): V @@ T = tag[T](codec.decodeValue(in, default: V))
    override def encodeValue(x: V @@ T, out: JsonWriter): Unit = codec.encodeValue(x, out)
    override def nullValue: V @@ T = tag[T](codec.nullValue)

  trait NodeIdTag

  type NodeId = Int @@ NodeIdTag

  case class Node(id: NodeId, name: String)
  case class Edge(node1: NodeId, node2: NodeId)

  given JsonValueCodec[Graph.NodeId] = Graph.tagJsonValueCodec(JsonCodecMaker.make)
  given JsonValueCodec[Graph.Node] = JsonCodecMaker.make
  given JsonValueCodec[Graph.Edge] = JsonCodecMaker.make
}
```

11. Conflicting `UnitProduct` declarations for `Decimal64Of` aren't reported when they are in different scopes: the
innermost one is selected silently:
```scala
type Price = Decimal64Of["price"]
type Quantity = Decimal64Of["quantity"]

object Units { given net: UnitProduct["price", "quantity", "net"] = UnitProduct.of }
object Other { given gross: UnitProduct["price", "quantity", "gross"] = UnitProduct.of }

import Units.given

def total(price: Price, quantity: Quantity) = {
  import Other.given
  price * quantity // returns Decimal64Of["gross"]
}
```

Workaround: keep all products in a single object, where conflicts are reported as ambiguous, and declare types of results,
because the expected type selects the right product:
```scala
def total(price: Price, quantity: Quantity): Decimal64Of["net"] = {
  import Other.given
  price * quantity
}
```

12. The Scala 3.9+ compiler [crashes](https://github.com/scala/scala3/issues/27930) with errors like
`J (of class java.lang.Character)` when `Decimal64Of` is passed as an argument for `F[_]`:
```scala
class Repo[F[_]]

object Repos { val repo = new Repo[Decimal64Of] }
```

Workaround: use `Decimal64.Of` instead of the alias:
```scala
object Repos { val repo = new Repo[Decimal64.Of] }
```

13. Units of `Decimal64Of` don't exist in runtime. Matching by its types isn't compiled, except `inline x match`, that
silently selects `case _`, so use `inline erasedValue[U] match` instead. Generic code with `ClassTag`, `isInstanceOf`, and
`asInstanceOf` accept numbers with any unit, and even `Long` values:
```scala
def pick[T: ClassTag](xs: List[Any]): List[T] = xs.collect { case x: T => x }

pick[Price](List(quantity, 7L)) // returns both values as prices
```

Workarounds (see [`Decimal64OfSpec`](https://github.com/plokhotnyuk/jsoniter-scala/blob/master/jsoniter-scala-decimal64/shared/src/test/scala-3/com/github/plokhotnyuk/jsoniter_scala/decimal64/Decimal64OfSpec.scala)
for the full code of tested examples with prices, quantities, and amounts in different currencies):
- When the unit is known in compile time, select behavior by a type class. Name its instances, because anonymous ones for
string literals get the same name and aren't compiled together:
```scala
trait Label[U] { def apply(x: Decimal64Of[U]): String }

object Label {
  given price: Label["price"] with { def apply(x: Price): String = "$" + x.show }
  given quantity: Label["quantity"] with { def apply(x: Quantity): String = x.show + " pcs" }
}

extension [U](x: Decimal64Of[U]) def label(using l: Label[U]): String = l(x)
```
- When the unit is known in runtime only, but is the same for many numbers, keep one tag for all of them. Matching by the
tag restores the unit:
```scala
enum Tag[U] {
  case OfPrice extends Tag["price"]
  case OfQuantity extends Tag["quantity"]
}

final class Column[U](val tag: Tag[U], val values: Array[Decimal64Of[U]]) {
  def total: String = tag match {
    case Tag.OfPrice => "$" + values.total.show // `values` is `Array[Price]` here
    case Tag.OfQuantity => values.total.show + " pcs"
  }
}
```
- When numbers with different units are mixed in one collection, wrap them by classes, that allocates an object per number:
```scala
enum Value {
  case OfPrice(value: Price)
  case OfQuantity(value: Quantity)
}

def prices(xs: List[Value]): List[Price] = xs.collect { case Value.OfPrice(x) => x }
```

14. `xs.sum` and `xs.product` aren't compiled for collections and arrays of `Decimal64Of` numbers with units, because they
need `Numeric`, that would also allow multiplication of amounts by amounts:
```scala
import com.github.plokhotnyuk.jsoniter_scala.decimal64._

type Amount = Decimal64Of["amount"]

val amounts: List[Amount] = List("19.99", "0.01").map(x => Decimal64.fromString(x).as["amount"])

amounts.sum // No given instance of type Numeric[...] was found for parameter num of method sum
```

Workaround: use the `total` extension method of `Decimal64`, that is available without additional imports. It adds numbers
one by one, and returns the sum with the same unit, or zero for empty collections and arrays:
```scala
val sum: Amount = amounts.total // the same as amounts.foldLeft(Decimal64.Zero.as["amount"])(_ + _), but doesn't box sums
```
Store numbers in `Array[Amount]` from the beginning to avoid boxing of them too. Don't call `amounts.toArray.total`, because
the conversion allocates more than `amounts.total` does. For numbers without units `total` is also more efficient than `sum`.

15. In Scala 3, codecs for opaque types with constraints in type parameters, like `Int :| Positive` of
[iron](https://github.com/Iltotore/iron), are derived without validation when an implicit codec for them isn't found. No
warning is reported.

Workaround: for values, add the `iron-jsoniter` dependency and import its codecs. It has no codecs for keys of maps, so define
them, like here:
```scala
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
import io.github.iltotore.iron.*
import io.github.iltotore.iron.constraint.all.*
import io.github.iltotore.iron.jsoniter.given // codecs with validation for values

given JsonKeyCodec[Int :| Positive] = new JsonKeyCodec[Int :| Positive] {
  def decodeKey(in: JsonReader): Int :| Positive = in.readKeyAsInt().refineEither[Positive].fold(in.decodeError, identity)
  def encodeKey(x: Int :| Positive, out: JsonWriter): Unit = out.writeKey(x)
}

given JsonValueCodec[Map[Int :| Positive, Int :| Positive]] = JsonCodecMaker.make
```

16. Wasm modules without a JS host (`ModuleKind.WasmModule` of Scala.js) aren't linked with Scala 3, and fail with
`Uses JS interop with a Wasm-without-JS module kind`.

Workaround: use Scala 2.13, or Wasm with a JS host (`ModuleKind.ESModule`).

## How to develop

Feel free to ask questions in [chat](https://gitter.im/plokhotnyuk/jsoniter-scala), open issues, 
or contribute by creating pull requests (improvements to docs, code, and tests are highly appreciated).

The `gh-pages` branch has about 10Gb of historical benchmark results, so clone with the `--single-branch` option to
fetch sources only.

If developing on a fork, make sure to download the git tags (required by the sbt build):
```sh
git remote add upstream git@github.com:plokhotnyuk/jsoniter-scala.git
git fetch --tags upstream
```

Building of Scala.js modules requires Node.js 20.x. Building of Scala Native modules requires Clang 15+, but 17+ is
recommended because Scala Native warns about bugs of earlier versions (CI uses 18.x).

For Ubuntu 24.04+:
```sh
sudo apt install clang libstdc++-12-dev libgc-dev
clang --version
curl https://raw.githubusercontent.com/creationix/nvm/master/install.sh | bash
source ~/.bashrc
nvm install 20
node -v
```

For macOS (`xcode-select --install` provides Clang as a part of Xcode Command Line Tools):
```sh
xcode-select --install
clang --version
touch ~/.zshrc
curl https://raw.githubusercontent.com/creationix/nvm/master/install.sh | bash
source ~/.zshrc
nvm install 20
node -v
```

### Get report of available dependency updates

```sh
sbt ";dependencyUpdates; reload plugins; dependencyUpdates; reload return"
```

### Run tests, check coverage and binary compatibility

```sh
sbt -java-home /usr/lib/jvm/jdk-17 ++2.13.18 clean coverage jsoniter-scala-coreJVM/test jsoniter-scala-circeJVM/test jsoniter-scala-macrosJVM/test jsoniter-scala-benchmarkJVM/test coverageReport
sbt -java-home /usr/lib/jvm/jdk-17 clean +test +mimaReportBinaryIssues
```

BEWARE: jsoniter-scala is included in [Scala Community Build](https://github.com/scala/community-builds)
 for Scala 2 and [Scala Open Community Build](https://scala3.westeurope.cloudapp.azure.com/job/runBuild/) for Scala 3.

### Run JVM benchmarks

Before running benchmarks, check that your CPU is in the `performance` mode, not `powersave`. On Linux, print the
current mode and set the `performance` mode with:
```sh
cat /sys/devices/system/cpu/cpu*/cpufreq/scaling_governor
for i in $(ls /sys/devices/system/cpu/cpu*/cpufreq/scaling_governor); do echo performance | sudo tee $i; done
```
Then view your CPU frequency with:
```sh
cat /proc/cpuinfo | grep -i mhz
```

Stop unneeded applications and services. Print running services with:
```sh
sudo service --status-all | grep '\[ + \]'
sudo systemctl list-units --state running
```

Then clear the cache memory. On Linux, without a reboot:
```sh
sudo su
free -m -h && sync && echo 3 > /proc/sys/vm/drop_caches && free -m -h
```

Benchmarks use the sbt plugin for JMH. For their features and options, see
[Sbt-JMH docs](https://github.com/ktoso/sbt-jmh) and [JMH tool docs](https://openjdk.java.net/projects/code-tools/jmh/)

Learn how to write benchmarks in [JMH samples](https://hg.openjdk.java.net/code-tools/jmh/file/tip/jmh-samples/src/main/java/org/openjdk/jmh/samples/)
 and JMH articles posted in [Aleksey Shipilёv’s](https://shipilev.net/) and [Nitsan Wakart’s](https://psy-lob-saw.blogspot.com/p/jmh-related-posts.html)
 blogs.

Print available options with:
```sh
sbt jsoniter-scala-benchmarkJVM/clean 'jsoniter-scala-benchmarkJVM/Jmh/run -h'
```

Benchmark results can be stored in different formats: *.csv, *.json, etc. List supported formats with:
```sh
sbt jsoniter-scala-benchmarkJVM/clean 'jsoniter-scala-benchmarkJVM/Jmh/run -lrf'
```

JMH runs benchmarks with different profilers. List supported profilers with (it can ask for the user password):
```sh
sbt jsoniter-scala-benchmarkJVM/clean 'jsoniter-scala-benchmarkJVM/Jmh/run -lprof'
```

Print help for profiler options with (replace `<profiler_name>` with a profiler from the command above):
```sh
sbt jsoniter-scala-benchmarkJVM/clean 'jsoniter-scala-benchmarkJVM/Jmh/run -prof <profiler_name>:help'
```

Set constant values of benchmark parameters with the `-p` option:
```sh
sbt jsoniter-scala-benchmarkJVM/clean 'jsoniter-scala-benchmarkJVM/Jmh/run -p size=1,10,100,1000 ArrayOf.*'
```

JSON benchmarks are in the `benchmark.json` package. Benchmarks for operations of `Decimal64` are in the
`benchmark.decimal64` package (for Scala 3 only), with one class per operation and one method per numeric type. Run them for
different numbers of digits in operands:
```sh
sbt ++3.9.0! jsoniter-scala-benchmarkJVM/clean 'jsoniter-scala-benchmarkJVM/Jmh/run -p size=65536 -p digits=4,8,16 benchmark.decimal64.(Add|Multiply)'
```

For stable results of `Decimal64` benchmarks, use 3 forks and more than 10000 different values. The default warmup of 7 iterations
by 1 second covers all platforms, add the `-wi 3` option to shrink it for latest JVMs or Scala Native:
```sh
sbt ++3.9.0! jsoniter-scala-benchmarkJVM/assembly
java -jar jsoniter-scala-benchmark/jvm/target/scala-3.9.0/benchmarks.jar -f 3 -p size=65536 -p digits=4,8,16 -rf json -rff decimal64.json 'benchmark.decimal64.*'
```

Scores are numbers of handled arrays per second, print them in millions of operations per second:
```sh
jq -r '.[] | .params as $p | [(.benchmark | split(".")[-2:] | join(".")), $p.digits, (.primaryMetric.score * ($p.size | tonumber) / 1e6 | round)] | @tsv' decimal64.json
```

Benchmarks that compare `Opt` with `scala.Option` and `Maybe` of
[ZIO Blocks](https://github.com/zio/zio-blocks) are in the `benchmark.opt` package (for Scala 3 only), with one class per operation
and type of values. Run them with more than 10000 different values and the GC profiler to see allocations. By default, 25% of
values are empty, use the `emptyPercent` parameter to change that, like `-p emptyPercent=0,25,50,100`:
```sh
java -jar jsoniter-scala-benchmark/jvm/target/scala-3.9.0/benchmarks.jar -f 3 -p size=65536 -prof gc -rf json -rff opt.json 'benchmark.opt.*'
```

To see throughput with the allocation rate of generated codecs, run benchmarks with the GC profiler:
```sh
sbt jsoniter-scala-benchmarkJVM/clean 'jsoniter-scala-benchmarkJVM/Jmh/run -prof gc .*Reading.*'
```

Plot results stored in JSON with [JMH Visualizer](https://jmh.morethan.io/): drag and drop your file to the drop zone,
or pass an HTTP link to your file in the `source` parameter of the URL, like
[here](https://jmh.morethan.io/?source=https://plokhotnyuk.github.io/jsoniter-scala/oraclejdk11.json).

On Linux, see CPU event statistics normalized per operation with the perf profiler:
```sh
sbt jsoniter-scala-benchmarkJVM/clean 'jsoniter-scala-benchmarkJVM/Jmh/run -prof perfnorm TwitterAPIReading.jsoniterScala'
```

Run it with a list of events, e.g. to check CPU stalls with 16 threads: 
```sh
sbt jsoniter-scala-benchmarkJVM/clean 'jsoniter-scala-benchmarkJVM/Jmh/run -t 16 -prof "perfnorm:event=cycles,instructions,uops_executed.core,uops_executed.stall_cycles,cache-references,cache-misses,cycle_activity.stalls_total,cycle_activity.stalls_mem_any,cycle_activity.stalls_l3_miss,cycle_activity.stalls_l2_miss,cycle_activity.stalls_l1d_miss" .*'
```

List available events of the perf profiler with:
```sh
perf list
```

To record benchmarks with the JFR profiler, use a command like this:
```sh
sbt jsoniter-scala-benchmarkJVM/clean 'jsoniter-scala-benchmarkJVM/Jmh/run -prof "jfr:dir=target/jfr-reports" -wi 10 -i 60 TwitterAPIReading.jsoniterScala'
```
Recordings are in the `jsoniter-scala-benchmark/jvm/target/jfr-reports` directory.

To record benchmarks with [Async profiler](https://github.com/jvm-profiling-tools/async-profiler), extract its binaries
to the `/opt/async-profiler` directory and set these runtime variables to capture kernel frames:
```sh
sudo sysctl kernel.perf_event_paranoid=1
sudo sysctl kernel.kptr_restrict=0
```

Then use a command like this:
```sh
sbt -java-home /usr/lib/jvm/jdk-21 jsoniter-scala-benchmarkJVM/clean 'jsoniter-scala-benchmarkJVM/Jmh/run -prof "async:dir=target/async-reports;interval=1000000;output=flamegraph;libPath=/opt/async-profiler/lib/libasyncProfiler.so" -jvmArgsAppend "-XX:+UnlockDiagnosticVMOptions -XX:+DebugNonSafepoints" --p size=128 -wi 5 -i 10 jsoniterScala'
```
Direct and reverse flame graphs are in the `jsoniter-scala-benchmark/jvm/target/async-reports` directory.

BEWARE: `-XX:+DebugNonSafepoints` can corrupt reports due to [a bug that is fixed only for JDK 21](https://bugs.openjdk.org/browse/JDK-8201516).  

To list available events, start your app or benchmark, and run `jps` to print PIDs and names of running Java
processes. While your process is running, launch Async Profiler with the `list` option and its PID:
```sh
$ ~/Projects/com/github/jvm-profiling-tools/async-profiler/profiler.sh list 6924
Basic events:
  cpu
  alloc
  lock
  wall
  itimer
Perf events:
  page-faults
  context-switches
  cycles
  instructions
  cache-references
  cache-misses
  branches
  branch-misses
  bus-cycles
  L1-dcache-load-misses
  LLC-load-misses
  dTLB-load-misses
  mem:breakpoint
  trace:tracepoint
```

Profile and print assembly code of the hottest methods with the following command. It requires
[the `hsdis` library for the PrintAssembly feature](https://builds.shipilev.net/hsdis/):
```sh
sbt jsoniter-scala-benchmarkJVM/clean 'jsoniter-scala-benchmarkJVM/Jmh/run -prof perfasm -wi 10 -i 10 -p size=128 BigIntReading.jsoniterScala'
```

For more extras, options, and flame graphs, see [Sbt-JMH docs](https://github.com/ktoso/sbt-jmh).

Other benchmarks that compare jsoniter-scala with:
- [kostya/benchmarks](https://github.com/kostya/benchmarks/tree/master#json) - JSON parsers for different programming
  languages and compilers
- [simdjson-java#31](https://github.com/simdjson/simdjson-java/pull/31) - the most performant Java parsers: simdjson-java,
  fastjson, jackson, etc.
- [borer#30](https://github.com/sirthias/borer/pull/30) - JSON parsers for Scala on samples from real APIs, mapped to
  simple types like strings and primitives only, with results for GraalVM EE Java 8 only
- [scala-serialization#8](https://github.com/dkomanov/scala-serialization/pull/8) - the best binary parsers and
  serializers for Scala
- [serialization-benchmark](https://github.com/saint1991/serialization-benchmark) - binary and text serializers for
  Scala
- [json-bench](https://github.com/tkrs/json-bench) - JSON serializers for Scala on synthetic samples
- [scala-json-parsers-performance](https://github.com/yanns/scala-json-parsers-performance) - JSON parsers for Scala,
  parsing from and serializing to strings
- [mison#1](https://github.com/guillaumebort/mison/pull/1) - a state-of-the-art filter that by "building
  structural indices converts control flow into data flow, thereby largely eliminating inherently unpredictable branches
  in the program and exploiting the parallelism available in modern processors"

Scripts in the `jsoniter-scala-benchmark` directory run benchmarks on all JVMs, separately for each group: `json.sh`,
`decimal64.sh`, and `opt.sh`. They store results in the `results` subdirectory with the name of the group as a prefix, like
`json-jdk-25.json`:
```sh
cd jsoniter-scala-benchmark && ./opt.sh
```

### Run Scala.js benchmarks

Build the `jsoniter-scala-benchmarkJS` module with JS only packaging, using JDK 17+:
```sh
sbt -DassemblyJSBenchmarks -java-home /usr/lib/jvm/jdk-17 ++3.9.0 jsoniter-scala-benchmarkJS/fullOptJS
```

Then deploy it to GitHub pages, open it in a browser, and select the batch mode that stores results in a `.zip` file.

Merge unpacked results from browsers with: `jq -s '[.[][]]' firefox/*.json >firefox.json`

Use similar steps for WASM + JS (dependencies) packaging:
```sh
sbt -DassemblyWASMBenchmarks -java-home /usr/lib/jvm/jdk-17 ++3.9.0 jsoniter-scala-benchmarkJS/fullLinkJS
```

Then use [WASM optimizer](https://github.com/WebAssembly/binaryen):
```
brew upgrade binaryen
wasm-opt --all-features --disable-custom-descriptors --disable-compact-imports -O3 main.wasm -o main-o3.wasm
```

Then deploy it to GitHub pages, open it in a browser, and select the batch mode that stores results in a `.zip` file.

Merge unpacked results from browsers with: `jq -s '[.[][]]' firefox/*.json >firefox-wasm.json`

Released versions of Scala.js benchmarks: 
- [JS only](https://plokhotnyuk.github.io/jsoniter-scala/scala-3-fullopt.html)
- [WASM + JS (dependencies)](https://plokhotnyuk.github.io/jsoniter-scala/scala-3-fulllink.html)  

### Run Scala Native benchmarks

Scala Native benchmarks are run by [Scala MicroBench Harness](https://github.com/wojciechmazur/scala-microbench-harness),
which reuses the JMH annotations of shared benchmark sources and supports Scala 3 only.

Test that benchmarks return expected results when compiled with the same optimizations:
```sh
sbt ++3.9.0! jsoniter-scala-benchmarkNative/test
```

Build the `jsoniter-scala-benchmarkNative` module with `release-full` mode and thin LTO optimizations:
```sh
sbt ++3.9.0! jsoniter-scala-benchmarkNative/nativeLink
```

Compact object headers are used by default for 64-bit targets. To compare with 16-byte headers of multithreaded builds,
copy the built binary to another place, then rebuild it with compact object headers turned off (shut down a running sbt
server before, because the option is read by its JVM):
```sh
sbt -Dscalanative.internal.compactObjectHeaders=false ++3.9.0! jsoniter-scala-benchmarkNative/nativeLink
```

List available benchmarks with platforms where they can be run:
```sh
jsoniter-scala-benchmark/native/target/scala-3.9.0/jsoniter-scala-benchmark -l
```

Run benchmarks with the same options as for JMH and store results in a JMH compatible JSON file:
```sh
jsoniter-scala-benchmark/native/target/scala-3.9.0/jsoniter-scala-benchmark -f 1 -t 1 -p size=128 -rf json -rff scala-native.json 'TwitterAPIReading|ArrayOfLongsReading'
jsoniter-scala-benchmark/native/target/scala-3.9.0/jsoniter-scala-benchmark -f 1 -t 1 -p size=128 -rf json -rff scala-native-decimal64.json 'benchmark.decimal64.*'
```

Plot results with [JMH Visualizer](https://jmh.morethan.io/) or merge them with JVM results using
`jq -s '[.[][]]' jvm.json scala-native.json >all.json`.

Benchmark methods annotated with `@Platforms(Array(Platform.JVM))` or `@Platforms(Array(Platform.JVM, Platform.JS))`
use libraries that aren't available for Scala Native, so they are skipped. A new benchmark class should be added to the
list of suites in `jsoniter-scala-benchmark/native/src/main/scala-3/com/github/plokhotnyuk/jsoniter_scala/benchmark/Main.scala`
because Scala Native cannot discover classes at runtime, and its spec should be added to
`jsoniter-scala-benchmark/native/src/test/scala-3` without calls of benchmark methods that are unavailable for Scala
Native. Specs of `Decimal64` and `Opt` benchmarks are shared by all platforms in `jsoniter-scala-benchmark/shared/src/test/scala-3`. JMH profilers (`-prof`) and JVM options (`-jvm`, `-jvmArgs`) are not supported.

### Run compilation time benchmarks

Use the [circe-argonaut-compile-times](https://github.com/stephennancekivell/circe-argonaut-compile-times) project to 
compare compilation time of jsoniter-scala for deeply nested product types with other JSON parsers like argonaut, 
play-json, and circe in 3 modes: auto, semi-auto, and derivation.

For Scala 3 use the [scala3-compile-tests](https://github.com/pme123/scala3-compile-tests) project to compare
compilation time of jsoniter-scala for Scala 3 enumerations (sum types) with circe in semi-auto mode.

Also see [an amazing talk from Mateusz Kubuszok](https://www.youtube.com/watch?v=scWvlO_fb78), co-author of
[Chimney](https://github.com/scalalandio/chimney), about approaches to type class derivation, and how a trick from
jsoniter-scala greatly speeds up sane auto-derivation, which you can reuse for your type classes too. 

### Publish locally

Use publishing of SNAPSHOT versions to your local artifact repositories for testing with other libraries or applications. 

Publish to the local Ivy repo:
```sh
sbt clean +publishLocal
```

Publish to the local Maven repo:
```sh
sbt clean +publishM2
```

### Release

For version numbering use [Recommended Versioning Scheme](https://docs.scala-lang.org/overviews/core/binary-compatibility-for-library-authors.html#recommended-versioning-scheme)
that is used in the Scala ecosystem.

Double-check binary and source compatibility, including behavior, and release using the following command on the
environment with 16+GB of RAM:
```sh
sbt -java-home /usr/lib/jvm/jdk-17 -J-Xmx16g clean release
```

Do not push changes to GitHub until promoted artifacts for the new version are not available for downloading on
[Maven Central Repository](https://repo1.maven.org/maven2/com/github/plokhotnyuk/jsoniter-scala)
to avoid binary compatibility check failures in triggered Travis CI builds.

The last step is updating of the tag info in a [release list](https://github.com/plokhotnyuk/jsoniter-scala/releases).
