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

import java.math.{BigDecimal, RoundingMode}
import org.scalacheck.Gen
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import org.scalatestplus.scalacheck.ScalaCheckPropertyChecks

class Decimal64OfSpec extends AnyWordSpec with Matchers with ScalaCheckPropertyChecks {
  import Decimal64OfSpec.{given, _}

  private val genValue: Gen[Decimal64] = Gen.frequency(
    (10, Gen.zip(Gen.choose(-9999999999999999L, 9999999999999999L), Gen.choose(-4, 20))
      .map { case (m, s) => Decimal64.fromUnscaled(m, s) }),
    (10, Gen.zip(Gen.choose(-9999L, 9999L), Gen.choose(0, 4)).map { case (m, s) => Decimal64.fromUnscaled(m, s) }),
    (1, Gen.oneOf(Decimal64.Zero, Decimal64.NaN, Decimal64.PositiveInfinity, Decimal64.NegativeInfinity)))
  private val genRoundingMode: Gen[RoundingMode] = Gen.oneOf(RoundingMode.values.toSeq.filter(_ != RoundingMode.UNNECESSARY))
  private val genScale: Gen[Int] = Gen.choose(-3, 12)

  "Decimal64Of" should {
    "calculate totals of orders" in {
      val price = Price("19.99")
      val quantity = Quantity("2.5")
      val fee = Amount("0.35")
      val discount = Decimal64.fromString("0.1")
      val amount: Amount = price * quantity
      amount shouldBe Amount("49.975")
      quantity * price shouldBe amount
      price.multiply(quantity, 2, RoundingMode.HALF_EVEN) shouldBe Amount("49.98")
      price.fma(quantity, fee) shouldBe Amount("50.325")
      (amount - amount * discount).round(2, RoundingMode.HALF_UP) shouldBe Amount("44.98")
      val restoredPrice: Price = amount / quantity
      restoredPrice shouldBe price
      val restoredQuantity: Quantity = amount / price
      restoredQuantity shouldBe quantity
      val ratio: Decimal64 = fee / Amount("0.7")
      ratio shouldBe Decimal64.fromString("0.5")
      Amount("100").divide(Quantity("3"), 2, RoundingMode.DOWN) shouldBe Price("33.33")
      Amount("100").divide(Price("3"), 0, RoundingMode.DOWN) shouldBe Quantity("33")
      d64"$quantity x $price = $amount%.2f" shouldBe "2.5 x 19.99 = 49.98"
    }
    "be supported by collections and arrays" in {
      val amounts = List("3.5", "-1", "2.50").map(Amount(_))
      amounts.foldLeft(Amount("0"))(_ + _) shouldBe Amount("5")
      amounts.sorted shouldBe List("-1", "2.5", "3.5").map(Amount(_))
      amounts.max shouldBe Amount("3.5")
      amounts.toSet.contains(Amount("2.5")) shouldBe true
      amounts.toArray.getClass shouldBe classOf[Array[Long]]
    }
    "calculate physical quantities" in {
      import Physics.{given, _}

      val distance = Decimal64.fromString("1.5").as["km"]
      val length = Decimal64.fromInt(250).as["m"]
      val time = Decimal64.fromInt(50).as["s"]
      val force = Decimal64.fromInt(3).as["N"]
      val total: Metres = distance * metresInKilometre + length
      total shouldBe Decimal64.fromInt(1750).as["m"]
      val totalInKilometres: Kilometres = total / metresInKilometre
      totalInKilometres shouldBe Decimal64.fromString("1.75").as["km"]
      val speed: Speed = total / time
      speed shouldBe Decimal64.fromInt(35).as["m/s"]
      val acceleration: Acceleration = speed / time
      acceleration shouldBe Decimal64.fromString("0.7").as["m/s^2"]
      val restoredTotal: Metres = speed * time
      restoredTotal shouldBe total
      val area: Area = length * length
      area shouldBe Decimal64.fromInt(62500).as["m^2"]
      val volume: Volume = area * length
      volume shouldBe Decimal64.fromInt(15625000).as["m^3"]
      val height: Metres = volume / area
      height shouldBe length
      val ratio: Decimal64 = length / total
      ratio shouldBe Decimal64.One / Decimal64.fromInt(7)
      val work: Energy = force * length
      work shouldBe Decimal64.fromInt(750).as["J"]
      assertTypeError("length + distance")
      assertTypeError("length < distance")
      assertTypeError("length + area")
      assertTypeError("speed + acceleration")
      assertTypeError("distance * distance") // the product isn't declared
      assertTypeError("val x: Speed = time / length")
      assertTypeError("val x: Kilometres = distance * metresInKilometre")

      given torque: UnitProduct["N", "m", "N*m"] = UnitProduct.of

      assertTypeError("force * length") // is ambiguous without the expected type
      val moment: Decimal64Of["N*m"] = force * length
      moment shouldBe Decimal64.fromInt(750).as["N*m"]
    }
    "not be mixed by mistake" in {
      val amount = Amount("1")
      val price = Price("1")
      val quantity = Quantity("1")
      val number = Decimal64.One
      (amount == Amount("1") && price == Price("1") && quantity == Quantity("1") && number == Decimal64.One) shouldBe true
      "amount + amount" should compile
      "price * quantity" should compile
      "number * price" should compile
      "val x: Amount = 1" shouldNot typeCheck
      assertTypeError("amount + price")
      assertTypeError("amount - quantity")
      assertTypeError("amount + number")
      assertTypeError("number + amount")
      assertTypeError("amount * amount")
      assertTypeError("amount * price")
      assertTypeError("price * price")
      assertTypeError("quantity * quantity")
      assertTypeError("price / quantity")
      assertTypeError("number / price")
      assertTypeError("amount.as[\"price\"]")
      assertTypeError("price % quantity")
      assertTypeError("price.fma(quantity, price)")
      assertTypeError("price.multiply(price, 2, RoundingMode.UP)")
      assertTypeError("price.divide(quantity, 2, RoundingMode.UP)")
      assertTypeError("price < amount")
      assertTypeError("price.compareTo(amount)")
      assertTypeError("price.min(amount)")
      assertTypeError("price.clamp(price, amount)")
      assertTypeError("price == amount")
      assertTypeError("price == number")
      assertTypeError("val x: Price = number")
      assertTypeError("val x: Decimal64 = price")
      assertTypeError("val x: Amount = price * price")
      assertTypeError("val x: Price = price * quantity")
      assertTypeError("List(amount).sum") // an instance of `Numeric` would allow multiplication of amounts
    }
    "have the same results of operations as Decimal64" in {
      forAll(genValue, Gen.oneOf(genValue, Gen.const(Decimal64.One)), genValue, genRoundingMode, genScale, minSuccessful(1000)) {
        (x, y, z, mode, scale) =>
          val tx = Amount(x)
          val ty = Amount(y)
          val tz = Amount(z)
          Decimal64.toUnderlying(tx) shouldBe Decimal64.toUnderlying(x)
          tx.abs.toDecimal64 shouldBe x.abs
          (-tx).toDecimal64 shouldBe -x
          (tx + ty).toDecimal64 shouldBe x + y
          tx.+(ty, mode).toDecimal64 shouldBe x.+(y, mode)
          (tx - ty).toDecimal64 shouldBe x - y
          tx.-(ty, mode).toDecimal64 shouldBe x.-(y, mode)
          (tx * y).toDecimal64 shouldBe x * y
          tx.*(y, mode).toDecimal64 shouldBe x.*(y, mode)
          (tx / y).toDecimal64 shouldBe x / y
          tx./(y, mode).toDecimal64 shouldBe x./(y, mode)
          tx / ty shouldBe x / y
          tx./(ty, mode) shouldBe x./(y, mode)
          tx.multiply(y, scale, mode).toDecimal64 shouldBe x.multiply(y, scale, mode)
          tx.divide(y, scale, mode).toDecimal64 shouldBe x.divide(y, scale, mode)
          tx.divide(ty, scale, mode) shouldBe x.divide(y, scale, mode)
          (tx % ty).toDecimal64 shouldBe x % y
          tx.fma(y, tz).toDecimal64 shouldBe x.fma(y, z)
          tx.fma(y, tz, mode).toDecimal64 shouldBe x.fma(y, z, mode)
          tx.round(scale, mode).toDecimal64 shouldBe x.round(scale, mode)
          tx.compareTo(ty) shouldBe x.compareTo(y)
          tx < ty shouldBe x < y
          tx <= ty shouldBe x <= y
          tx > ty shouldBe x > y
          tx >= ty shouldBe x >= y
          Decimal64.===(tx)(ty) shouldBe Decimal64.===(x)(y) // `===` and `!==` of ScalaTest are used by operators here
          Decimal64.!==(tx)(ty) shouldBe Decimal64.!==(x)(y)
          tx.min(ty).toDecimal64 shouldBe x.min(y)
          tx.max(ty).toDecimal64 shouldBe x.max(y)
          sameResult(tx.clamp(ty, tz).toDecimal64, x.clamp(y, z))
          tx.isNaN shouldBe x.isNaN
          tx.isZero shouldBe x.isZero
          tx.signum shouldBe x.signum
          tx.isFinite shouldBe x.isFinite
          sameResult(tx.toInt, x.toInt)
          sameResult(tx.toLong, x.toLong)
          sameResult(tx.toIntExact, x.toIntExact)
          sameResult(tx.toLongExact, x.toLongExact)
          tx.toDouble.equals(x.toDouble) shouldBe true
          tx.toFloat.equals(x.toFloat) shouldBe true
          sameResult(tx.toBigDecimal, x.toBigDecimal)
          tx.show shouldBe x.show
          tx.toPlainString shouldBe x.toPlainString
          tx.toScientificString shouldBe x.toScientificString
          sameResult(tx.unscaledValue, x.unscaledValue)
          sameResult(tx.scale, x.scale)
          d64"$tx $tx%.3f" shouldBe d64"$x $x%.3f"
      }
    }
    "have the same results of operations with different types as Decimal64" in {
      forAll(genValue, genValue, genValue, genRoundingMode, genScale, minSuccessful(1000)) { (x, y, z, mode, scale) =>
        val amount = Amount(x)
        val price = Price(x)
        val quantity = Quantity(x)
        (price * Quantity(y)).toDecimal64 shouldBe x * y
        (quantity * Price(y)).toDecimal64 shouldBe x * y
        (x * Price(y)).toDecimal64 shouldBe x * y
        x.*(Price(y), mode).toDecimal64 shouldBe x.*(y, mode)
        x.multiply(Price(y), scale, mode).toDecimal64 shouldBe x.multiply(y, scale, mode)
        x.fma(Price(y), Price(z)).toDecimal64 shouldBe x.fma(y, z)
        x.fma(Price(y), Price(z), mode).toDecimal64 shouldBe x.fma(y, z, mode)
        price.*(Quantity(y), mode).toDecimal64 shouldBe x.*(y, mode)
        quantity.*(Price(y), mode).toDecimal64 shouldBe x.*(y, mode)
        price.multiply(Quantity(y), scale, mode).toDecimal64 shouldBe x.multiply(y, scale, mode)
        quantity.multiply(Price(y), scale, mode).toDecimal64 shouldBe x.multiply(y, scale, mode)
        price.fma(Quantity(y), Amount(z)).toDecimal64 shouldBe x.fma(y, z)
        quantity.fma(Price(y), Amount(z)).toDecimal64 shouldBe x.fma(y, z)
        price.fma(Quantity(y), Amount(z), mode).toDecimal64 shouldBe x.fma(y, z, mode)
        quantity.fma(Price(y), Amount(z), mode).toDecimal64 shouldBe x.fma(y, z, mode)
        (amount / Price(y)).toDecimal64 shouldBe x / y
        (amount / Quantity(y)).toDecimal64 shouldBe x / y
        amount./(Price(y), mode).toDecimal64 shouldBe x./(y, mode)
        amount./(Quantity(y), mode).toDecimal64 shouldBe x./(y, mode)
        amount.divide(Price(y), scale, mode).toDecimal64 shouldBe x.divide(y, scale, mode)
        amount.divide(Quantity(y), scale, mode).toDecimal64 shouldBe x.divide(y, scale, mode)
      }
    }
  }

  // Compares values or types of thrown exceptions
  private def sameResult[A](actual: => A, expected: => A): Unit =
    scala.util.Try(actual).toEither.left.map(_.getClass) shouldBe scala.util.Try(expected).toEither.left.map(_.getClass)
}

/**
  * An example of numbers with units of measurement, that are type-safe and stored without boxing.
  *
  * The single declaration of the product allows `Price * Quantity = Amount`, `Quantity * Price = Amount`,
  * `Amount / Quantity = Price`, and `Amount / Price = Quantity`.
  */
object Decimal64OfSpec {
  type Amount = Decimal64Of["amount"]

  type Price = Decimal64Of["price"]

  type Quantity = Decimal64Of["quantity"]

  given total: UnitProduct["price", "quantity", "amount"] = UnitProduct.of

  object Amount {
    def apply(x: Decimal64): Amount = x.as["amount"]

    def apply(s: String): Amount = Decimal64.fromString(s).as["amount"]
  }

  object Price {
    def apply(x: Decimal64): Price = x.as["price"]

    def apply(s: String): Price = Decimal64.fromString(s).as["price"]
  }

  object Quantity {
    def apply(x: Decimal64): Quantity = x.as["quantity"]

    def apply(s: String): Quantity = Decimal64.fromString(s).as["quantity"]
  }

  // Units are labels only, so relations between them, including conversion factors, should be declared
  object Physics {
    type Metres = Decimal64Of["m"]

    type Kilometres = Decimal64Of["km"]

    type Area = Decimal64Of["m^2"]

    type Volume = Decimal64Of["m^3"]

    type Speed = Decimal64Of["m/s"]

    type Acceleration = Decimal64Of["m/s^2"]

    type Energy = Decimal64Of["J"]

    val metresInKilometre: Decimal64Of["m/km"] = Decimal64.fromInt(1000).as["m/km"]

    given metresInKilometreTimesKilometres: UnitProduct["m/km", "km", "m"] = UnitProduct.of

    given lengthTimesLength: UnitProduct["m", "m", "m^2"] = UnitProduct.of

    given areaTimesLength: UnitProduct["m^2", "m", "m^3"] = UnitProduct.of

    given speedTimesTime: UnitProduct["m/s", "s", "m"] = UnitProduct.of

    given accelerationTimesTime: UnitProduct["m/s^2", "s", "m/s"] = UnitProduct.of

    given forceTimesLength: UnitProduct["N", "m", "J"] = UnitProduct.of
  }
}
