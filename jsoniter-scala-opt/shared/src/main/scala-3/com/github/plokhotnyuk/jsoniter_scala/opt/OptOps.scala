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

import scala.compiletime.{erasedValue, error, summonFrom}

/**
  * Methods that are inherited by [[Opt]] to be found without imports.
  */
// Is in a separate file, and inlined code calls `OptImpl` without using `this`, otherwise the compiler adds unused references to
// singletons to each inlined call. That doubles the bytecode, so HotSpot JVMs could stop compiling of big methods, like codecs
trait OptOps {
  /** Returns the empty value. */
  inline def empty[A]: Opt[A] = inline erasedValue[A] match
    case _: Nothing => error("Cannot infer a type of the value for Opt.empty, please define it like Opt.empty[Int]")
    case _: Int => (-2147483648).asInstanceOf[Opt[A]]
    case _: Long => (-9223372036854775808L).asInstanceOf[Opt[A]]
    case _: Double => (-1.7976931348623157E308).asInstanceOf[Opt[A]]
    case _: Float => (-3.4028235E38f).asInstanceOf[Opt[A]]
    case _: Byte => (-128: Byte).asInstanceOf[Opt[A]]
    case _: Short => (-32768: Short).asInstanceOf[Opt[A]]
    case _: Char => '\uffff'.asInstanceOf[Opt[A]]
    case _: Boolean => (-128: Byte).asInstanceOf[Opt[A]]
    case _: AnyRef => null.asInstanceOf[Opt[A]]
    case _ => summonFrom {
      case _: Opt.LongBits[A] => (-9223372036854775808L).asInstanceOf[Opt[A]]
      case _ =>
        inline if (OptImpl.isOpaqueReference[A]) null.asInstanceOf[Opt[A]]
        else error(OptImpl.unsupportedType)
    }

  /**
    * Returns a value, or the empty one for `null`.
    *
    * With the `-Yexplicit-nulls` compiler option, use `Opt(x.asInstanceOf[String])` for values of nullable types, like `String | Null`.
    *
    * @throws java.lang.IllegalArgumentException for the value of a primitive type, that is reserved for the empty value
    */
  inline def apply[A](x: A): Opt[A] = inline erasedValue[A] match
    case _: Int => OptImpl.checked(x.asInstanceOf[Int]).asInstanceOf[Opt[A]]
    case _: Long => OptImpl.checked(x.asInstanceOf[Long]).asInstanceOf[Opt[A]]
    case _: Double => OptImpl.checked(x.asInstanceOf[Double]).asInstanceOf[Opt[A]]
    case _: Float => OptImpl.checked(x.asInstanceOf[Float]).asInstanceOf[Opt[A]]
    case _: Byte => OptImpl.checked(x.asInstanceOf[Byte]).asInstanceOf[Opt[A]]
    case _: Short => OptImpl.checked(x.asInstanceOf[Short]).asInstanceOf[Opt[A]]
    case _: Char => OptImpl.checked(x.asInstanceOf[Char]).asInstanceOf[Opt[A]]
    case _: Boolean =>
      (if (x.asInstanceOf[Boolean]) (1: Byte)
      else (0: Byte)).asInstanceOf[Opt[A]]
    case _: AnyRef => x.asInstanceOf[Opt[A]]
    case _ => summonFrom { // cases of `unchecked` are repeated, because its call isn't compiled for literal types
      case _: Opt.LongBits[A] => x.asInstanceOf[Opt[A]]
      case _ =>
        inline if (OptImpl.isOpaqueReference[A]) x.asInstanceOf[Opt[A]]
        else error(OptImpl.unsupportedType)
    }

  /** Returns a value without checking that it isn't reserved, so the reserved value becomes the empty one. */
  inline def unchecked[A](x: A): Opt[A] = inline erasedValue[A] match
    case _: Int => x.asInstanceOf[Opt[A]]
    case _: Long => x.asInstanceOf[Opt[A]]
    case _: Double => x.asInstanceOf[Opt[A]]
    case _: Float => x.asInstanceOf[Opt[A]]
    case _: Byte => x.asInstanceOf[Opt[A]]
    case _: Short => x.asInstanceOf[Opt[A]]
    case _: Char => x.asInstanceOf[Opt[A]]
    case _: Boolean =>
      (if (x.asInstanceOf[Boolean]) (1: Byte)
      else (0: Byte)).asInstanceOf[Opt[A]]
    case _: AnyRef => x.asInstanceOf[Opt[A]]
    case _ => summonFrom {
      case _: Opt.LongBits[A] => x.asInstanceOf[Opt[A]]
      case _ =>
        inline if (OptImpl.isOpaqueReference[A]) x.asInstanceOf[Opt[A]]
        else error(OptImpl.unsupportedType)
    }

  /** Converts an option, see [[apply]] for restrictions. */
  inline def fromOption[A](x: Option[A]): Opt[A] =
    if (x eq None) Opt.empty[A]
    else Opt[A](x.get)

  extension [A](x: Opt[A]) {
    inline def isDefined: Boolean = inline erasedValue[A] match
      case _: Int => x.asInstanceOf[Int] != -2147483648
      case _: Long => x.asInstanceOf[Long] != -9223372036854775808L
      case _: Double => x.asInstanceOf[Double] != -1.7976931348623157E308
      case _: Float => x.asInstanceOf[Float] != -3.4028235E38f
      case _: Byte => x.asInstanceOf[Byte] != -128
      case _: Short => x.asInstanceOf[Short] != -32768
      case _: Char => x.asInstanceOf[Char] != '\uffff'
      case _: Boolean => x.asInstanceOf[Byte] != -128
      case _: AnyRef => x.asInstanceOf[AnyRef] ne null
      case _ => summonFrom {
        case _: Opt.LongBits[A] => x.asInstanceOf[Long] != -9223372036854775808L
        case _ =>
          inline if (OptImpl.isOpaqueReference[A]) x.asInstanceOf[AnyRef] ne null
          else error(OptImpl.unsupportedType)
      }

    inline def isEmpty: Boolean = OptImpl.choose(x, false, true)

    /**
      * Compares without boxing. Empty values are equal, while `NaN` isn't equal to itself. Operators with the same name that are
      * imported or inherited from other libraries, like ScalaTest, are used instead of this one.
      */
    inline def ===(y: Opt[A]): Boolean = OptImpl.equal[A](x, y)

    /** The opposite of `===`. */
    inline def =!=(y: Opt[A]): Boolean = !OptImpl.equal[A](x, y)

    /** Returns the value without checking that it is defined, the result for the empty one is unspecified. */
    inline def unsafeGet: A = OptImpl.unsafeGet[A](x)

    /** Returns the value or throws `NoSuchElementException` for the empty one. */
    inline def get: A = OptImpl.choose[A, A](x, OptImpl.unsafeGet[A](x), OptImpl.noValue())

    inline def getOrElse(inline default: A): A = OptImpl.choose[A, A](x, OptImpl.unsafeGet[A](x), default)

    inline def orElse(inline alternative: Opt[A]): Opt[A] = OptImpl.choose[A, Opt[A]](x, x, alternative)

    inline def fold[B](inline ifEmpty: B)(inline f: A => B): B = OptImpl.choose[A, B](x, f(OptImpl.unsafeGet[A](x)), ifEmpty)

    /**
      * Transforms the value. Returns the empty one when the result is `null`.
      *
      * @throws java.lang.IllegalArgumentException for the result of a primitive type, that is reserved for the empty value
      */
    inline def map[B](inline f: A => B): Opt[B] = OptImpl.choose[A, Opt[B]](x, Opt[B](f(OptImpl.unsafeGet[A](x))), Opt.empty[B])

    inline def flatMap[B](inline f: A => Opt[B]): Opt[B] = OptImpl.choose[A, Opt[B]](x, f(OptImpl.unsafeGet[A](x)), Opt.empty[B])

    inline def filter(inline p: A => Boolean): Opt[A] =
      OptImpl.choose[A, Opt[A]](x, if (p(OptImpl.unsafeGet[A](x))) x else Opt.empty[A], Opt.empty[A])

    /** Is the same as `filter`, is used by `for` comprehensions with guards. */
    inline def withFilter(inline p: A => Boolean): Opt[A] =
      OptImpl.choose[A, Opt[A]](x, if (p(OptImpl.unsafeGet[A](x))) x else Opt.empty[A], Opt.empty[A])

    inline def exists(inline p: A => Boolean): Boolean = OptImpl.choose[A, Boolean](x, p(OptImpl.unsafeGet[A](x)), false)

    inline def foreach(inline f: A => Unit): Unit = OptImpl.choose[A, Unit](x, f(OptImpl.unsafeGet[A](x)), ())

    inline def toOption: Option[A] = OptImpl.choose[A, Option[A]](x, new Some(OptImpl.unsafeGet[A](x)), None)
  }
}

/** Is used by inlined code of [[Opt]]. */
object OptImpl {
  private[opt] inline val unsupportedType = "Opt supports only reference types, IArray, named tuples, Decimal64, primitive types except Unit, and " +
    "opaque types that have any of them as an upper bound, like: opaque type Id <: Int = Int. The type should be known in compile time"

  /** Is `true` for `IArray`, named tuples, and opaque types that have any of them as an upper bound. */
  transparent inline def isOpaqueReference[A]: Boolean = ${ OptMacros.isOpaqueReference[A] }

  /** Evaluates only one of the passed expressions, is used by other methods to avoid redundant checks in inlined code. */
  inline def choose[A, B](x: Opt[A], inline defined: B, inline empty: B): B = inline erasedValue[A] match
    case _: Int =>
      if (x.asInstanceOf[Int] != -2147483648) defined
      else empty
    case _: Long =>
      if (x.asInstanceOf[Long] != -9223372036854775808L) defined
      else empty
    case _: Double =>
      if (x.asInstanceOf[Double] != -1.7976931348623157E308) defined
      else empty
    case _: Float =>
      if (x.asInstanceOf[Float] != -3.4028235E38f) defined
      else empty
    case _: Byte =>
      if (x.asInstanceOf[Byte] != -128) defined
      else empty
    case _: Short =>
      if (x.asInstanceOf[Short] != -32768) defined
      else empty
    case _: Char =>
      if (x.asInstanceOf[Char] != '\uffff') defined
      else empty
    case _: Boolean =>
      if (x.asInstanceOf[Byte] != -128) defined
      else empty
    case _: AnyRef =>
      if (x.asInstanceOf[AnyRef] ne null) defined
      else empty
    case _ => summonFrom {
      case _: Opt.LongBits[A] =>
        if (x.asInstanceOf[Long] != -9223372036854775808L) defined
        else empty
      case _ =>
        inline if (isOpaqueReference[A]) {
          if (x.asInstanceOf[AnyRef] ne null) defined
          else empty
        } else error(unsupportedType)
    }

  inline def equal[A](x: Opt[A], y: Opt[A]): Boolean = inline erasedValue[A] match
    case _: Int => x.asInstanceOf[Int] == y.asInstanceOf[Int]
    case _: Long => x.asInstanceOf[Long] == y.asInstanceOf[Long]
    case _: Double => x.asInstanceOf[Double] == y.asInstanceOf[Double]
    case _: Float => x.asInstanceOf[Float] == y.asInstanceOf[Float]
    case _: Byte => x.asInstanceOf[Byte] == y.asInstanceOf[Byte]
    case _: Short => x.asInstanceOf[Short] == y.asInstanceOf[Short]
    case _: Char => x.asInstanceOf[Char] == y.asInstanceOf[Char]
    case _: Boolean => x.asInstanceOf[Byte] == y.asInstanceOf[Byte]
    case _: String => x.asInstanceOf[String] == y.asInstanceOf[String] // literal types are always equal to themselves
    case _: AnyRef => x.asInstanceOf[A] == y.asInstanceOf[A]
    case _ => summonFrom {
      case bits: Opt.LongBits[A] => bits.equal(x.asInstanceOf[Long], y.asInstanceOf[Long])
      case _ =>
        inline if (isOpaqueReference[A]) x.asInstanceOf[A] == y.asInstanceOf[A]
        else error(unsupportedType)
    }

  inline def unsafeGet[A](x: Opt[A]): A = inline erasedValue[A] match
    case _: Int => x.asInstanceOf[A]
    case _: Long => x.asInstanceOf[A]
    case _: Double => x.asInstanceOf[A]
    case _: Float => x.asInstanceOf[A]
    case _: Byte => x.asInstanceOf[A]
    case _: Short => x.asInstanceOf[A]
    case _: Char => x.asInstanceOf[A]
    case _: Boolean => (x.asInstanceOf[Byte] == 1).asInstanceOf[A]
    case _: AnyRef => x.asInstanceOf[A]
    case _ => summonFrom {
      case _: Opt.LongBits[A] => x.asInstanceOf[A]
      case _ =>
        inline if (isOpaqueReference[A]) x.asInstanceOf[A]
        else error(unsupportedType)
    }

  private[this] def reservedValue(): Nothing = throw new IllegalArgumentException("value is reserved for Opt.empty")

  /** Is called by inlined code of `apply`, as other methods with the same name. */
  def checked(x: Int): Int =
    if (x == -2147483648) reservedValue()
    x

  def checked(x: Long): Long =
    if (x == -9223372036854775808L) reservedValue()
    x

  def checked(x: Double): Double =
    if (x == -1.7976931348623157E308) reservedValue()
    x

  def checked(x: Float): Float =
    if (x == -3.4028235E38f) reservedValue()
    x

  def checked(x: Byte): Byte =
    if (x == -128) reservedValue()
    x

  def checked(x: Short): Short =
    if (x == -32768) reservedValue()
    x

  def checked(x: Char): Char =
    if (x == '\uffff') reservedValue()
    x

  /** Is called by inlined code of `get`. */
  def noValue(): Nothing = throw new NoSuchElementException("Opt.empty.get")
}
