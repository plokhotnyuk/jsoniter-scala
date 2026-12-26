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

package com.github.plokhotnyuk.jsoniter_scala.decimal64

import com.github.plokhotnyuk.jsoniter_scala.opt.Opt
import scala.annotation.implicitNotFound
import scala.util.NotGiven

/**
  * The unit of numbers that have no unit of measurement.
  */
sealed trait NoUnit

/**
  * Declares that `A * B = C` for units of measurement. Allows `A * B`, `B * A`, `C / A`, and `C / B` for [[Decimal64Of]]:
  * {{{
  * given total: UnitProduct["price", "quantity", "amount"] = UnitProduct.of
  * }}}
  *
  * Declare each product once, without the swapped one, and without [[NoUnit]] as a factor. If declarations from the same scope
  * give different units for the same operation, it isn't compiled as ambiguous, until the expected type selects one of them.
  *
  * Keep all products in a single object, because conflicts between scopes aren't reported: declarations and imports of an inner
  * scope silently hide ones of outer scopes, and any of them hide ones from companions.
  *
  * Give names to instances, because generated names of anonymous ones are the same for all string literals. Import them by
  * `import x.given`, or define them in companions of types that are used as units, where they are found without imports.
  */
final class UnitProduct[A, B, C] private ()

object UnitProduct {
  private val instance = new UnitProduct[Any, Any, Any]

  /**
    * Returns an instance for any units, that is shared to avoid allocations.
    */
  def of[A, B, C](using
      @implicitNotFound("NoUnit cannot be a factor, numbers without units keep the unit of another factor") a: NotGiven[A =:= NoUnit],
      @implicitNotFound("NoUnit cannot be a factor, numbers without units keep the unit of another factor") b: NotGiven[B =:= NoUnit]
  ): UnitProduct[A, B, C] = instance.asInstanceOf[UnitProduct[A, B, C]]
}

/**
  * Evidence that `A * B = C` for units of measurement. Is derived from [[UnitProduct]].
  */
@implicitNotFound("cannot multiply numbers with units ${A} and ${B}, define a given UnitProduct for them")
final class CanMultiply[A, B, C] private[decimal64] ()

// Both orders have the same priority to not select one of conflicting products silently. `swapped` is disabled when `direct` gives
// the same unit, like for squares. Multiplication by numbers without units is supported by `byNumber` only
object CanMultiply extends CanMultiplyLowPriority {
  given direct[A, B, C](using UnitProduct[A, B, C], NotGiven[A =:= NoUnit]): CanMultiply[A, B, C] = of

  given swapped[A, B, C](using UnitProduct[B, A, C], NotGiven[UnitProduct[A, B, C]], NotGiven[A =:= NoUnit]): CanMultiply[A, B, C] = of
}

private[decimal64] trait CanMultiplyLowPriority {
  private val instance = new CanMultiply[Any, Any, Any]

  protected def of[A, B, C]: CanMultiply[A, B, C] = instance.asInstanceOf[CanMultiply[A, B, C]]

  given byNumber[U]: CanMultiply[NoUnit, U, U] = of
}

/**
  * Evidence that `C / A = B` for units of measurement. Is derived from [[UnitProduct]].
  */
@implicitNotFound("cannot divide numbers with units ${C} and ${A}, define a given UnitProduct for them")
final class CanDivide[C, A, B] private[decimal64] ()

// Both divisors have the same priority to not select one of conflicting products silently. `bySecond` is disabled when `byFirst`
// gives the same unit, like for squares. Division of numbers with the same unit is supported by `ratio` only
object CanDivide extends CanDivideLowPriority {
  given byFirst[A, B, C](using UnitProduct[A, B, C], NotGiven[A =:= C]): CanDivide[C, A, B] = of

  given bySecond[A, B, C](using UnitProduct[A, B, C], NotGiven[UnitProduct[B, A, C]], NotGiven[B =:= C]): CanDivide[C, B, A] = of
}

private[decimal64] trait CanDivideLowPriority {
  private val instance = new CanDivide[Any, Any, Any]

  protected def of[C, A, B]: CanDivide[C, A, B] = instance.asInstanceOf[CanDivide[C, A, B]]

  given ratio[U]: CanDivide[U, U, NoUnit] = of
}

/**
  * Is used by inlined code of `Opt` for numbers with any unit.
  */
object Decimal64LongBits extends Opt.LongBits[Any] {
  def equal(x: Long, y: Long): Boolean = Decimal64.===(x.asInstanceOf[Decimal64])(y.asInstanceOf[Decimal64])
}

// Members have the lower priority than members of `Decimal64`, so `decimal64Fractional` is preferred for numbers without units
private[decimal64] trait Decimal64Units {
  /**
    * Allows storing of numbers in `Opt` without boxing, because their bits are never equal to `Long.MinValue`.
    */
  transparent inline given decimal64LongBits[U]: Opt.LongBits[Decimal64Of[U]] = Decimal64LongBits

  /**
    * Allows using of methods of collections, like `xs.sorted` or `xs.max`, for numbers with units.
    */
  implicit def decimal64Ordering[U]: Ordering[Decimal64Of[U]] =
    Decimal64.decimal64Fractional.asInstanceOf[Ordering[Decimal64Of[U]]]

  extension [U](xs: IterableOnce[Decimal64Of[U]]) {
    /**
      * Returns the sum with the same unit, or zero for empty collections. Rounds half to even after each addition.
      *
      * Use it instead of `xs.sum`, that isn't compiled for numbers with units, because `Numeric` would allow products of them.
      *
      * @return the sum of all numbers
      */
    def total: Decimal64Of[U] = {
      val it = xs.iterator
      var sum = Decimal64.Zero.as[U]
      while (it.hasNext) sum = sum + it.next()
      sum
    }
  }

  extension [U](xs: Array[Decimal64Of[U]]) {
    /**
      * Returns the sum with the same unit, or zero for empty arrays. Rounds half to even after each addition.
      *
      * Doesn't box numbers, so is preferred over `total` for collections and `xs.sum` in hot code.
      *
      * @return the sum of all numbers
      */
    def total: Decimal64Of[U] = {
      val len = xs.length
      var sum = Decimal64.Zero.as[U]
      var i = 0
      while (i < len) {
        sum = sum + xs(i)
        i += 1
      }
      sum
    }
  }
}
