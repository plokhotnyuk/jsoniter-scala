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
import scala.language.implicitConversions

/**
  * Methods and conversions that are inherited by [[Opt]] to be found without imports.
  */
// Is in a separate file, and inlined code calls `OptImpl` without using `this`, otherwise the compiler adds unused references to
// singletons to each inlined call. That doubles the bytecode, so HotSpot JVMs could stop compiling of big methods, like codecs
trait OptOps {
  /** Returns the empty value. The type should be defined or inferred, like for `Opt.empty[Int]` or `val x: Opt[Int] = Opt.empty`. */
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

  /** Converts an option without allocations, see [[apply]] for restrictions. Values of primitive types are unboxed. */
  inline def fromOption[A](x: Option[A]): Opt[A] =
    if (x eq None) Opt.empty[A]
    else Opt[A](x.get)

  /** Returns a value when the condition is `true`, see [[apply]] for restrictions. The value is evaluated only in that case. */
  inline def when[A](cond: Boolean)(inline a: A): Opt[A] =
    if (cond) Opt[A](a)
    else Opt.empty[A]

  /** Returns a value when the condition is `false`, see [[apply]] for restrictions. The value is evaluated only in that case. */
  inline def unless[A](cond: Boolean)(inline a: A): Opt[A] =
    if (cond) Opt.empty[A]
    else Opt[A](a)

  /**
    * Converts to a list, as `Option.option2Iterable` does. It allows to use other methods of collections, like `toSeq`, `size`,
    * or `mkString`, and to mix values with collections, like `List(1) ++ Opt(2)` or `List(1).flatMap(x => Opt(x))`. Methods of
    * `Opt` with the same names are used instead of methods of the list.
    *
    * Allocates a list for the defined value, and boxes values of primitive types.
    */
  implicit inline def opt2Iterable[A](x: Opt[A]): Iterable[A] = OptImpl.choose[A, List[A]](x, OptImpl.unsafeGet[A](x) :: Nil, Nil)

  /**
    * Is the same conversion as `opt2Iterable`, that is used when a function is required, like for `List(Opt(1)).flatten`.
    *
    * Allocates a function for each usage, and it allocates a list for each defined value with boxing of values of primitive
    * types.
    */
  inline given opt2IterableFunction[A]: (Opt[A] => Iterable[A]) = OptImpl.toIterable[A]

  extension [A](x: Opt[A]) {
    /** Returns `true` for the defined value, and `false` for the empty one. */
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

    /** Returns `true` for the empty value, and `false` for the defined one. */
    inline def isEmpty: Boolean = OptImpl.choose(x, false, true)

    /** Is the same as `isDefined`. */
    inline def nonEmpty: Boolean = OptImpl.choose(x, true, false)

    /** Returns `1` for the defined value, and `0` for the empty one. */
    inline def knownSize: Int = OptImpl.choose(x, 1, 0)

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

    /**
      * Returns the value or the default one, that can be of a wider type as for `Option`, like `Animal` for `Opt[Dog]`.
      *
      * Doesn't allocate, except boxing of the result when the default value is of a different primitive type, like for
      * `Opt(1).getOrElse(2L)`.
      */
    inline def getOrElse[B >: A](inline default: B): B = OptImpl.choose[A, B](x, OptImpl.unsafeGet[A](x), default)

    /**
      * Returns the value or `null` for the empty one.
      *
      * Doesn't allocate for reference types. Values of primitive types are boxed to the nullable type, like `Int | Null`.
      */
    inline def orNull[A1 >: A](using ev: Null <:< A1): A1 = OptImpl.choose[A, A1](x, OptImpl.unsafeGet[A](x), ev(null))

    /**
      * Returns the defined value or the alternative one, that is evaluated only for the empty value.
      *
      * The alternative can be of a wider type that is supported by `Opt`, then the result is of that type, like `Opt[Animal]`
      * for `Opt[Dog]` and the alternative of `Opt[Animal]`. Unlike for `Option`, the alternative of another type that isn't
      * wider, like `Opt[Cat]`, isn't compiled, because `Opt` isn't covariant.
      */
    inline def orElse[B >: A](inline alternative: Opt[B]): Opt[B] =
      OptImpl.choose[A, Opt[B]](x, OptImpl.widen[A, B](x), alternative)

    /** Returns the result of the function for the defined value, or `ifEmpty` that is evaluated only for the empty one. */
    inline def fold[B](inline ifEmpty: B)(inline f: A => B): B = OptImpl.choose[A, B](x, f(OptImpl.unsafeGet[A](x)), ifEmpty)

    /**
      * Transforms the value. Returns the empty one when the result is `null`.
      *
      * @throws java.lang.IllegalArgumentException for the result of a primitive type, that is reserved for the empty value
      */
    inline def map[B](inline f: A => B): Opt[B] = OptImpl.choose[A, Opt[B]](x, Opt[B](f(OptImpl.unsafeGet[A](x))), Opt.empty[B])

    /** Returns the result of the function for the defined value, or the empty one. */
    inline def flatMap[B](inline f: A => Opt[B]): Opt[B] = OptImpl.choose[A, Opt[B]](x, f(OptImpl.unsafeGet[A](x)), Opt.empty[B])

    /** Returns the defined value when the predicate is `true` for it, or the empty one. */
    inline def filter(inline p: A => Boolean): Opt[A] =
      OptImpl.choose[A, Opt[A]](x, if (p(OptImpl.unsafeGet[A](x))) x else Opt.empty[A], Opt.empty[A])

    /** Is the same as `filter`, is used by `for` comprehensions with guards. */
    inline def withFilter(inline p: A => Boolean): Opt[A] =
      OptImpl.choose[A, Opt[A]](x, if (p(OptImpl.unsafeGet[A](x))) x else Opt.empty[A], Opt.empty[A])

    /** Returns the defined value when the predicate is `false` for it, or the empty one. */
    inline def filterNot(inline p: A => Boolean): Opt[A] =
      OptImpl.choose[A, Opt[A]](x, if (p(OptImpl.unsafeGet[A](x))) Opt.empty[A] else x, Opt.empty[A])

    /**
      * Transforms the value when the partial function is defined for it. Returns the empty one when the result is `null`.
      * Cases of the function literal, like `x.collect { case 1 => "one" }` or `x.collect(_.length match { case 1 => "one" })`,
      * are compiled to the pattern matching without creation of the function and without allocations.
      *
      * A partial function that is passed as a value, like `x.collect(pf)`, is called once with boxing of values and results
      * of primitive types.
      *
      * @throws java.lang.IllegalArgumentException for the result of a primitive type, that is reserved for the empty value
      */
    inline def collect[B](inline pf: PartialFunction[A, B]): Opt[B] =
      OptImpl.choose[A, Opt[B]](x, OptImpl.collect[A, B](OptImpl.unsafeGet[A](x), pf), Opt.empty[B])

    /**
      * Returns `true` when the defined value is equal to the passed one, that is always evaluated. Values are compared as
      * `===` does, so `NaN` isn't contained. As for `Option`, the passed value can be of a wider type, then values are
      * compared by `==`.
      *
      * Doesn't allocate for the passed value of the same type. Values of primitive types are boxed for the passed value of
      * a wider type, like for `Opt(1).contains(1L)`.
      */
    inline def contains[A1 >: A](elem: A1): Boolean = OptImpl.choose[A, Boolean](x, OptImpl.equalTo[A, A1](x, elem), false)

    /** Returns `true` when the predicate is `true` for the defined value, and `false` for the empty one. */
    inline def exists(inline p: A => Boolean): Boolean = OptImpl.choose[A, Boolean](x, p(OptImpl.unsafeGet[A](x)), false)

    /** Returns `true` when the predicate is `true` for the defined value, and `true` for the empty one. */
    inline def forall(inline p: A => Boolean): Boolean = OptImpl.choose[A, Boolean](x, p(OptImpl.unsafeGet[A](x)), true)

    /** Calls the function for the defined value. */
    inline def foreach(inline f: A => Unit): Unit = OptImpl.choose[A, Unit](x, f(OptImpl.unsafeGet[A](x)), ())

    /**
      * Returns a pair of values when both are defined, or the empty value. The passed value is always evaluated. As for
      * `Option`, the first type of the pair can be wider.
      *
      * Allocates a pair when both values are defined, and boxes values of primitive types, because specialized classes of
      * tuples aren't used.
      */
    inline def zip[A1 >: A, B](that: Opt[B]): Opt[(A1, B)] = OptImpl.choose[A, Opt[(A1, B)]](x,
      OptImpl.choose[B, Opt[(A1, B)]](that, Opt[(A1, B)]((OptImpl.unsafeGet[A](x), OptImpl.unsafeGet[B](that))), Opt.empty[(A1, B)]),
      Opt.empty[(A1, B)])

    /**
      * Splits a pair to values, or returns a pair of empty values for the empty one. Elements that are `null` become empty
      * values.
      *
      * Allocates a pair for the result, and boxes its values of primitive types.
      *
      * @throws java.lang.IllegalArgumentException for the element of a primitive type, that is reserved for the empty value
      */
    inline def unzip[A1, A2](using asPair: A <:< (A1, A2)): (Opt[A1], Opt[A2]) = OptImpl.choose[A, (Opt[A1], Opt[A2])](x, {
      val pair = asPair(OptImpl.unsafeGet[A](x))
      (Opt[A1](pair._1), Opt[A2](pair._2))
    }, (Opt.empty[A1], Opt.empty[A2]))

    /**
      * Splits a triple to values, or returns a triple of empty values for the empty one, see [[unzip]] for restrictions.
      *
      * Allocates a triple for the result, and boxes its values of primitive types.
      */
    inline def unzip3[A1, A2, A3](using asTriple: A <:< (A1, A2, A3)): (Opt[A1], Opt[A2], Opt[A3]) =
      OptImpl.choose[A, (Opt[A1], Opt[A2], Opt[A3])](x, {
        val triple = asTriple(OptImpl.unsafeGet[A](x))
        (Opt[A1](triple._1), Opt[A2](triple._2), Opt[A3](triple._3))
      }, (Opt.empty[A1], Opt.empty[A2], Opt.empty[A3]))

    /**
      * Returns an iterator with the defined value, or the empty one.
      *
      * Allocates an iterator for the defined value, and boxes values of primitive types.
      */
    inline def iterator: Iterator[A] = OptImpl.choose[A, Iterator[A]](x, Iterator.single(OptImpl.unsafeGet[A](x)), Iterator.empty)

    /**
      * Returns a list with the defined value, or the empty one.
      *
      * Allocates a list for the defined value, and boxes values of primitive types.
      */
    inline def toList: List[A] = OptImpl.choose[A, List[A]](x, OptImpl.unsafeGet[A](x) :: Nil, Nil)

    /**
      * Returns `Right` with the defined value, or `Left` with the passed one, that is evaluated only for the empty value.
      *
      * Allocates the result, and boxes values of primitive types.
      */
    inline def toRight[X](inline left: X): Either[X, A] =
      OptImpl.choose[A, Either[X, A]](x, new Right(OptImpl.unsafeGet[A](x)), new Left(left))

    /**
      * Returns `Left` with the defined value, or `Right` with the passed one, that is evaluated only for the empty value.
      *
      * Allocates the result, and boxes values of primitive types.
      */
    inline def toLeft[X](inline right: X): Either[A, X] =
      OptImpl.choose[A, Either[A, X]](x, new Left(OptImpl.unsafeGet[A](x)), new Right(right))

    /**
      * Returns `Some` with the defined value, or `None`.
      *
      * Allocates `Some` for the defined value, and boxes values of primitive types.
      */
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
        } else error(OptImpl.unsupportedType)
    }

  /** Compares stored values without boxing, is used by `===`, `=!=`, and `contains`. */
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
        else error(OptImpl.unsupportedType)
    }

  /** Compares the defined value with a value of the same type as `equal` does, or with a value of a wider type by `==`. */
  inline def equalTo[A, A1 >: A](x: Opt[A], y: A1): Boolean = inline erasedValue[A1] match
    case _: A => equal[A](x, Opt.unchecked[A](y.asInstanceOf[A]))
    case _ => unsafeGet[A](x) == y

  /** Converts to the same or a wider type, that has the same stored type when it is supported, is used by `orElse`. */
  inline def widen[A, B >: A](inline x: Opt[A]): Opt[B] = inline erasedValue[B] match
    case _: Int => x.asInstanceOf[Opt[B]]
    case _: Long => x.asInstanceOf[Opt[B]]
    case _: Double => x.asInstanceOf[Opt[B]]
    case _: Float => x.asInstanceOf[Opt[B]]
    case _: Byte => x.asInstanceOf[Opt[B]]
    case _: Short => x.asInstanceOf[Opt[B]]
    case _: Char => x.asInstanceOf[Opt[B]]
    case _: Boolean => x.asInstanceOf[Opt[B]]
    case _: AnyRef => x.asInstanceOf[Opt[B]]
    case _ => summonFrom {
      case _: Opt.LongBits[B] => x.asInstanceOf[Opt[B]]
      case _ =>
        inline if (isOpaqueReference[B]) x.asInstanceOf[Opt[B]]
        else error(OptImpl.unsupportedType)
    }

  /** Returns the stored value without checking that it is defined, `Boolean` is converted from `Byte`. */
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
        else error(OptImpl.unsupportedType)
    }

  /** Is used by inlined code of `opt2IterableFunction`. */
  inline def toIterable[A]: Opt[A] => Iterable[A] = (x: Opt[A]) => choose[A, List[A]](x, unsafeGet[A](x) :: Nil, Nil)

  /** Is returned by itself when a partial function isn't defined for a value, is used by inlined code of `collect`. */
  val noMatch: Any => Any = _ => noMatch

  /**
    * Is used by inlined code of `collect`. Cases of a function literal are compiled to the pattern matching, and a partial
    * function that is passed as a value is called once. The passed value should be a pure expression.
    */
  inline def collect[A, B](inline x: A, inline pf: PartialFunction[A, B]): Opt[B] = ${ OptMacros.collect[A, B]('x, 'pf) }

  private[this] def reservedValue(): Nothing = throw new IllegalArgumentException("value is reserved for Opt.empty")

  /**
    * Returns the passed value or throws `IllegalArgumentException` for `Int.MinValue`, that is reserved for the empty
    * value. Is called by inlined code of `apply`, as other methods with the same name.
    */
  def checked(x: Int): Int =
    if (x == -2147483648) reservedValue()
    x

  /** Returns the passed value or throws `IllegalArgumentException` for `Long.MinValue`. */
  def checked(x: Long): Long =
    if (x == -9223372036854775808L) reservedValue()
    x

  /** Returns the passed value or throws `IllegalArgumentException` for `Double.MinValue`. */
  def checked(x: Double): Double =
    if (x == -1.7976931348623157E308) reservedValue()
    x

  /** Returns the passed value or throws `IllegalArgumentException` for `Float.MinValue`. */
  def checked(x: Float): Float =
    if (x == -3.4028235E38f) reservedValue()
    x

  /** Returns the passed value or throws `IllegalArgumentException` for `Byte.MinValue`. */
  def checked(x: Byte): Byte =
    if (x == -128) reservedValue()
    x

  /** Returns the passed value or throws `IllegalArgumentException` for `Short.MinValue`. */
  def checked(x: Short): Short =
    if (x == -32768) reservedValue()
    x

  /** Returns the passed value or throws `IllegalArgumentException` for `Char.MaxValue`. */
  def checked(x: Char): Char =
    if (x == '\uffff') reservedValue()
    x

  /** Throws `NoSuchElementException`, is called by inlined code of `get`. */
  def noValue(): Nothing = throw new NoSuchElementException("Opt.empty.get")
}
