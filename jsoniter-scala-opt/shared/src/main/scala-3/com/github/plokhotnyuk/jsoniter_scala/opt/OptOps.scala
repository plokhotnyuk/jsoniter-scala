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

import com.github.plokhotnyuk.jsoniter_scala.decimal64.Decimal64
import scala.compiletime.{erasedValue, error, summonFrom}

object Opt {
  /** Evidence that the type is `Decimal64` with any unit, because inline matching by `Decimal64.Of[?]` crashes compilers. */
  final class IsDecimal64[A]

  object IsDecimal64 {
    inline given [U]: IsDecimal64[Decimal64.Of[U]] = new IsDecimal64[Decimal64.Of[U]]
  }

  /** Returns the empty value. */
  inline def empty[A]: Opt[A] = inline erasedValue[A] match
    case _: Nothing => error("Cannot infer a type of the value for Opt.empty, please define it like Opt.empty[Int]")
    case _: Int => -2147483648.asInstanceOf[Opt[A]]
    case _: Long => -9223372036854775808L.asInstanceOf[Opt[A]]
    case _: Double => -1.7976931348623157E308.asInstanceOf[Opt[A]]
    case _: Float => -3.4028235E38f.asInstanceOf[Opt[A]]
    case _: Byte => (-128: Byte).asInstanceOf[Opt[A]]
    case _: Short => (-32768: Short).asInstanceOf[Opt[A]]
    case _: Char => '\uffff'.asInstanceOf[Opt[A]]
    case _: Boolean => (-128: Byte).asInstanceOf[Opt[A]]
    case _: AnyRef => null.asInstanceOf[Opt[A]]
    case _ => summonFrom { case _: Opt.IsDecimal64[A] => -9223372036854775808L.asInstanceOf[Opt[A]] }

  /**
    * Returns a value, or the empty one for `null`.
    *
    * @throws java.lang.IllegalArgumentException for the value of a primitive type, that is reserved for the empty value
    */
  inline def apply[A](x: A): Opt[A] = inline x match
    case y: Int => checked(y).asInstanceOf[Opt[A]]
    case y: Long => checked(y).asInstanceOf[Opt[A]]
    case y: Double => checked(y).asInstanceOf[Opt[A]]
    case y: Float => checked(y).asInstanceOf[Opt[A]]
    case y: Byte => checked(y).asInstanceOf[Opt[A]]
    case y: Short => checked(y).asInstanceOf[Opt[A]]
    case y: Char => checked(y).asInstanceOf[Opt[A]]
    case y: Boolean => unchecked(y)
    case y: AnyRef => y.asInstanceOf[Opt[A]]
    case y => summonFrom { case _: Opt.IsDecimal64[A] => y.asInstanceOf[Opt[A]] }

  /** Returns a value without checking that it isn't reserved for the empty one. */
  inline def unchecked[A](x: A): Opt[A] = inline x match
    case y: Int => y.asInstanceOf[Opt[A]]
    case y: Long => y.asInstanceOf[Opt[A]]
    case y: Double => y.asInstanceOf[Opt[A]]
    case y: Float => y.asInstanceOf[Opt[A]]
    case y: Byte => y.asInstanceOf[Opt[A]]
    case y: Short => y.asInstanceOf[Opt[A]]
    case y: Char => y.asInstanceOf[Opt[A]]
    case y: Boolean =>
      (if (y) (1: Byte)
      else (0: Byte)).asInstanceOf[Opt[A]]
    case y: AnyRef => y.asInstanceOf[Opt[A]]
    case y => summonFrom { case _: Opt.IsDecimal64[A] => y.asInstanceOf[Opt[A]] }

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
      case _: Opt.IsDecimal64[A] =>
        if (x.asInstanceOf[Long] != -9223372036854775808L) defined
        else empty
    }

  /** Converts an option, see [[apply]] for restrictions. */
  inline def fromOption[A](x: Option[A]): Opt[A] =
    if (x eq None) empty[A]
    else apply[A](x.get)

  private[this] def reservedValue(): Nothing = throw new IllegalArgumentException("value is reserved for Opt.empty")

  // Are called by inlined code of `apply`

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

  /** Is called by inlined code of `===` for bits of `Decimal64` values, that can be `0L` for zeros from new arrays. */
  def equal(x: Long, y: Long): Boolean =
    if (x == -9223372036854775808L || y == -9223372036854775808L) x == y
    else x.asInstanceOf[Decimal64] === y.asInstanceOf[Decimal64]

  /** Is called by inlined code of `get`. */
  def noValue(): Nothing = throw new NoSuchElementException("Opt.empty.get")
}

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
    case _ => summonFrom { case _: Opt.IsDecimal64[A] => x.asInstanceOf[Long] != -9223372036854775808L }

  inline def isEmpty: Boolean = Opt.choose(x, false, true)

  /** Compares without boxing. */
  inline def ===(y: Opt[A]): Boolean = inline erasedValue[A] match
    case _: Int => x.asInstanceOf[Int] == y.asInstanceOf[Int]
    case _: Long => x.asInstanceOf[Long] == y.asInstanceOf[Long]
    case _: Double => x.asInstanceOf[Double] == y.asInstanceOf[Double]
    case _: Float => x.asInstanceOf[Float] == y.asInstanceOf[Float]
    case _: Byte => x.asInstanceOf[Byte] == y.asInstanceOf[Byte]
    case _: Short => x.asInstanceOf[Short] == y.asInstanceOf[Short]
    case _: Char => x.asInstanceOf[Char] == y.asInstanceOf[Char]
    case _: Boolean => x.asInstanceOf[Byte] == y.asInstanceOf[Byte]
    case _: AnyRef => x.asInstanceOf[A] == y.asInstanceOf[A]
    case _ => summonFrom { case _: Opt.IsDecimal64[A] => Opt.equal(x.asInstanceOf[Long], y.asInstanceOf[Long]) }

  inline def !==(y: Opt[A]): Boolean = !(x === y)

  /** Returns the value without checking that it is defined, the result for the empty one is unspecified. */
  inline def unsafeGet: A = inline erasedValue[A] match
    case _: Int => x.asInstanceOf[A]
    case _: Long => x.asInstanceOf[A]
    case _: Double => x.asInstanceOf[A]
    case _: Float => x.asInstanceOf[A]
    case _: Byte => x.asInstanceOf[A]
    case _: Short => x.asInstanceOf[A]
    case _: Char => x.asInstanceOf[A]
    case _: Boolean => (x.asInstanceOf[Byte] == 1).asInstanceOf[A]
    case _: AnyRef => x.asInstanceOf[A]
    case _ => summonFrom { case _: Opt.IsDecimal64[A] => x.asInstanceOf[A] }

  /** Returns the value or throws `NoSuchElementException` for the empty one. */
  inline def get: A = Opt.choose[A, A](x, x.unsafeGet, Opt.noValue())

  inline def getOrElse(inline default: A): A = Opt.choose[A, A](x, x.unsafeGet, default)

  inline def orElse(inline alternative: Opt[A]): Opt[A] = Opt.choose[A, Opt[A]](x, x, alternative)

  inline def fold[B](inline ifEmpty: B)(inline f: A => B): B = Opt.choose[A, B](x, f(x.unsafeGet), ifEmpty)

  inline def map[B](inline f: A => B): Opt[B] = Opt.choose[A, Opt[B]](x, Opt[B](f(x.unsafeGet)), Opt.empty[B])

  inline def flatMap[B](inline f: A => Opt[B]): Opt[B] = Opt.choose[A, Opt[B]](x, f(x.unsafeGet), Opt.empty[B])

  inline def filter(inline p: A => Boolean): Opt[A] =
    Opt.choose[A, Opt[A]](x, if (p(x.unsafeGet)) x else Opt.empty[A], Opt.empty[A])

  inline def exists(inline p: A => Boolean): Boolean = Opt.choose[A, Boolean](x, p(x.unsafeGet), false)

  inline def foreach(inline f: A => Unit): Unit = Opt.choose[A, Unit](x, f(x.unsafeGet), ())

  inline def toOption: Option[A] = Opt.choose[A, Option[A]](x, new Some(x.unsafeGet), None)
}
