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
import scala.annotation.{implicitNotFound, targetName}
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
  *
  * **How the compiler computes units of products:** no macros are used, only the search of implicit values. For
  * `price * quantity`:
  *  1. Units of operands are known: `A = "price"`, `B = "quantity"`. The unit `C` of the result is unknown, or is taken from the
  *     expected type, or from the last argument of `fma`.
  *  1. The operator requires evidence of `CanMultiply["price", "quantity", C]`, and its companion has 2 ways to get it: from
  *     `UnitProduct["price", "quantity", C]` or from the swapped `UnitProduct["quantity", "price", C]`.
  *  1. The compiler searches for both. The only found declaration sets `C = "amount"`, so the result is `Decimal64Of["amount"]`. If
  *     both are found with different units, or none of them, then the operation isn't compiled.
  *  1. The operator is inlined to a call of the same operation for [[Decimal64]], and the evidence is dropped.
  *
  * Division works in the same way: `amount / price` requires `CanDivide["amount", "price", B]`, that is found by units of the
  * product and any of its factors. Generic declarations, like
  * `given [C, M]: UnitProduct[("price", C, M), ("quantity", M), ("amount", C)]`, work for all currencies and measures, because the
  * compiler infers `C` and `M` from units of operands.
  *
  * Only declared products are found, units aren't simplified: `m / s * s` isn't `m` without declarations for both operations.
  *
  * **Cost:** nothing in runtime, there are no evidences in the bytecode. Each multiplication or division that changes the unit
  * takes 0.3-0.4 ms of compilation time by the warmed up compiler, while multiplication without units takes 0.1-0.15 ms. So 1000 of
  * them add about 0.2-0.3 seconds. The number of declarations has almost no effect: up to 0.1 ms more for 100 products than for
  * one. Was measured by Scala 3.3.9 and 3.10.1 with JDK 25 on Apple M5 Pro.
  */
// Based on the idea of units of products that are selected by the compiler from the Soundness library of Jon Pretty:
// https://github.com/propensive/soundness/blob/aa8df2e8c8bb329f28376cccaf2989af760153c7/lib/symbolism/src/core/symbolism.Multiplicable.scala#L118-L122
// https://github.com/propensive/soundness/blob/aa8df2e8c8bb329f28376cccaf2989af760153c7/lib/quantitative/src/core/quantitative.protointernal.scala#L364-L391
final class UnitProduct[A, B, C] private ()

/** Creates declarations of products for units of measurement. */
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
  * Evidence that `A * B = C` for units of measurement. Is derived from [[UnitProduct]] by the compiler, see details there.
  */
@implicitNotFound("cannot multiply numbers with units ${A} and ${B}, define a given UnitProduct for them")
final class CanMultiply[A, B, C] private[decimal64] ()

/** Ways to find the unit of a product, that are used by the compiler. */
// Both orders have the same priority to not select one of conflicting products silently. `swapped` is disabled when `direct` gives
// the same unit, like for squares. Multiplication by numbers without units is supported by `byNumber` only
object CanMultiply extends CanMultiplyLowPriority {
  /** Finds the unit by the declared `A * B = C`. */
  given direct[A, B, C](using UnitProduct[A, B, C], NotGiven[A =:= NoUnit]): CanMultiply[A, B, C] = of

  /** Finds the unit by the declared `B * A = C`. */
  given swapped[A, B, C](using UnitProduct[B, A, C], NotGiven[UnitProduct[A, B, C]], NotGiven[A =:= NoUnit]): CanMultiply[A, B, C] = of
}

private[decimal64] trait CanMultiplyLowPriority {
  private val instance = new CanMultiply[Any, Any, Any]

  protected def of[A, B, C]: CanMultiply[A, B, C] = instance.asInstanceOf[CanMultiply[A, B, C]]

  /** Keeps the unit when a number without a unit is multiplied by a number with it. */
  given byNumber[U]: CanMultiply[NoUnit, U, U] = of
}

/**
  * Evidence that `C / A = B` for units of measurement. Is derived from [[UnitProduct]] by the compiler, see details there.
  */
@implicitNotFound("cannot divide numbers with units ${C} and ${A}, define a given UnitProduct for them")
final class CanDivide[C, A, B] private[decimal64] ()

/** Ways to find the unit of a quotient, that are used by the compiler. */
// Both divisors have the same priority to not select one of conflicting products silently. `bySecond` is disabled when `byFirst`
// gives the same unit, like for squares. Division of numbers with the same unit is supported by `ratio` only
object CanDivide extends CanDivideLowPriority {
  /** Finds the unit of `C / A` by the declared `A * B = C`. */
  given byFirst[A, B, C](using UnitProduct[A, B, C], NotGiven[A =:= C]): CanDivide[C, A, B] = of

  /** Finds the unit of `C / B` by the declared `A * B = C`. */
  given bySecond[A, B, C](using UnitProduct[A, B, C], NotGiven[UnitProduct[B, A, C]], NotGiven[B =:= C]): CanDivide[C, B, A] = of
}

private[decimal64] trait CanDivideLowPriority {
  private val instance = new CanDivide[Any, Any, Any]

  protected def of[C, A, B]: CanDivide[C, A, B] = instance.asInstanceOf[CanDivide[C, A, B]]

  /** Drops units when both numbers have the same one. */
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
      * Doesn't box numbers, so prefer arrays over collections in hot code, but don't convert collections by `toArray` only to
      * call it, because that allocates more than `total` for collections does.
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

  extension [U](xs: IArray[Decimal64Of[U]]) {
    /**
      * Returns the sum with the same unit, or zero for empty arrays. Rounds half to even after each addition.
      *
      * Doesn't box numbers, as for `Array`.
      *
      * @return the sum of all numbers
      */
    @targetName("totalOfIArray") // the erased signature is the same as for `Array`
    def total: Decimal64Of[U] = xs.asInstanceOf[Array[Decimal64Of[U]]].total
  }
}
