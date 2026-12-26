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
  * `Double`, `MaxValue` for `Char`, and `null` for reference types. `Boolean` is stored as `Byte`, and `Decimal64` never has
  * bits that are reserved for the empty value, so all their values are supported.
  *
  * When the reserved value of a primitive type is a valid value, use `T | Null` instead, like `Int | Null`. It boxes values,
  * but allocates less than `Option[T]` because it doesn't wrap them by `Some`.
  *
  * All methods are inlined, so they are compiled only when the type of the value is known. Generic code, like elements
  * of `List[Opt[Int]]`, uses boxed values. The `toString` method returns the reserved value for the empty one, so use
  * `toOption` for printing.
  */
opaque type Opt[A] = OptRepr[A]
