/*
 * Copyright (c) 2017-2026 Andriy Plokhotnyuk, and respective contributors
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy of
 * this software and associated documentation files (the "Software"), to deal in
 * the Software without restriction, including without limitation the rights to
 * use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of
 * the Software, and to permit persons to whom the Software is furnished to do so,
 * subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS
 * FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR
 * COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER
 * IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN
 * CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */

package com.github.plokhotnyuk.jsoniter_scala.opt

/** `Boolean` is stored as `Byte` because it has no value to reserve, other types are stored as is. */
type OptRepr[A] = A match
  case Boolean => Byte
  case _ => A

/**
  * An optional value, that is stored without wrapping and boxing.
  *
  * One value of each type is reserved for the empty value: `MinValue` for `Byte`, `Short`, `Int`, `Long`, `Float`, and
  * `Double`, `MaxValue` for `Char`, and `null` for reference types, `IArray`, and named tuples. `Boolean` is stored as `Byte`, and
  * `Decimal64` never has bits that are reserved for the empty value, so all their values are supported.
  *
  * When the reserved value of a primitive type is a valid value, use `T | Null` instead, like `Int | Null`. It boxes values,
  * but allocates less than `Option[T]` because it doesn't wrap them by `Some`.
  *
  * All methods are inlined, so they are compiled only when the type of the value is known. Generic code, like elements
  * of `List[Opt[Int]]`, uses boxed values. Functions and alternatives are evaluated only when they are needed.
  *
  * Methods don't box values, don't create functions for passed function literals, and don't allocate other instances,
  * except methods that return tuples or instances of other types, like `zip`, `unzip`, `toOption`, `toList`, or `toRight`,
  * and methods that are called with values of wider types, like `Opt(1).getOrElse(2L)`. All exceptions are documented for
  * corresponding methods.
  *
  * Methods have the same names as methods of `Option`, and `Opt.when` with `Opt.unless` are provided too, with the following
  * differences:
  *  - `flatten` is missing, because nested `Opt` isn't supported
  *  - `map`, `collect`, `zip`, `unzip`, `unzip3`, `Opt.when`, and `Opt.unless` return the empty value for `null` results, and
  *    throw `IllegalArgumentException` for results of primitive types, that are reserved for the empty value
  *  - `orElse` accepts only alternatives of the same type or of a wider one that is supported, like `Opt[Animal]` for
  *    `Opt[Dog]`, but not `Opt[Cat]`, because `Opt` isn't covariant
  *  - `contains` compares as `===` does for values of the same type, so `NaN` isn't contained
  *  - there are no `Some` and `None` for pattern matching, so use `fold` or `isDefined`
  *
  * As `Option`, it is converted implicitly to `Iterable` to use other methods of collections, like `toSeq`, `size`, or
  * `mkString`, and to mix values with collections, like `List(1) ++ Opt(2)` or `List(Opt(1)).flatten`. The conversion boxes
  * values of primitive types and allocates a list, so prefer methods of `Opt`, that are used when names are the same. With
  * the conversion `flatten` is compiled for `Opt` of collections, like `Opt(List(1))`, and returns a collection.
  *
  * Opaque types should have the stored type as an upper bound, like `Int` for opaque types of `Int`. Without it methods are
  * compiled only in the scope of their definition, and values can be boxed.
  *
  * Not supported types:
  *  - `Unit`, value classes, and nested `Opt`
  *  - arrays of `Opt` with `IArray` or named tuples, use other collections instead, like `List[Opt[IArray[Int]]]`
  *  - tagged types, like `Int & Tag`, because signatures with them are compiled differently by Scala 3.3 and newer versions, that
  *    leads to `NoSuchMethodError`, use opaque types with upper bounds instead
  *  - mixing of code compiled by Scala 3.3.3 and newer versions, when it has methods with `Opt` of an opaque type with the `IArray`
  *    upper bound in their signatures in the scope of that type, because of the same error, use Scala 3.3.4 or newer for all code
  *
  * Stored values aren't hidden in runtime:
  *  - `toString` prints them, like `-2147483648` for the empty `Opt[Int]` or `1` for `Opt(true)`, and throws
  *    `NullPointerException` for empty values of reference types, so use `x.fold("none")(_.toString)` for printing, or
  *    `x.fold("none")(_.show)` for `Decimal64`, because its `toString` prints bits, also after `toOption`
  *  - matching by type, like `case x: Int`, selects empty values of primitive types too, while `case x: Boolean` never selects
  *    values of `Opt[Boolean]`, so use `fold` or `isDefined`
  *  - elements of new arrays and uninitialized variables of primitive types are `0` or `false` instead of the empty value, so
  *    use `Array.fill(n)(Opt.empty[Int])`
  *  - missing values of Java collections are `0` or `false` too, so use `map.getOrDefault(key, Opt.empty[Int])` instead of
  *    `map.get(key)`
  */
opaque type Opt[A] = OptRepr[A]

/** Constructors, conversions, and other methods of [[Opt]]. */
object Opt extends OptOps {
  /**
    * Allows using of an opaque type of `Long` in `Opt`. Define a transparent inline given instance of it in the companion of the
    * type, only when bits of its values are never equal to `Long.MinValue`, that is reserved for the empty value.
    * It isn't checked.
    *
    * The type should have the `Long | Unit` upper bound, otherwise its values can be boxed:
    *
    * ```scala
    * opaque type Id <: Long | Unit = Long
    *
    * object Id {
    *   transparent inline given Opt.LongBits[Id] = IdBits
    * }
    *
    * object IdBits extends Opt.LongBits[Id] {
    *   def equal(x: Long, y: Long): Boolean = x == y
    * }
    * ```
    *
    * Types with the `Long` upper bound don't need the instance, and their values are checked.
    *
    * In the scope of its definition the type is the same as `Long`, so there `===` compares bits without calling `equal`, and
    * `Opt(x)` throws an exception for `Long.MinValue`. Call `equal` of the instance in that scope when it doesn't compare bits only.
    */
  trait LongBits[-A] {
    /** Compares bits of values, that can be `Long.MinValue` for empty ones. It should be equal to itself only. */
    def equal(x: Long, y: Long): Boolean
  }
}
