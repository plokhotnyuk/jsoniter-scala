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

  private val genNonFiniteOrZero: Gen[Decimal64] =
    Gen.oneOf(Decimal64.Zero, Decimal64.NaN, Decimal64.PositiveInfinity, Decimal64.NegativeInfinity)
  // Numbers of any scale for quantities and for multipliers or divisors without units, because they aren't rounded
  private val genNumber: Gen[Decimal64] = Gen.frequency(
    (10, Gen.zip(Gen.choose(-9999999999999999L, 9999999999999999L), Gen.choose(-4, 20))
      .map { case (m, s) => Decimal64.fromUnscaled(m, s) }),
    (10, Gen.zip(Gen.choose(-9999L, 9999L), Gen.choose(0, 4)).map { case (m, s) => Decimal64.fromUnscaled(m, s) }),
    (1, genNonFiniteOrZero),
    (1, Gen.const(Decimal64.One)))
  // Numbers with up to 2 digits after the decimal point for prices and amounts. Their constructors round to cents, so don't change
  // these numbers, and results of operations can be compared with results for the same numbers without units. Numbers have up to
  // 16 digits, so results of operations still need rounding
  private val genMoney: Gen[Decimal64] = Gen.frequency(
    (10, Gen.zip(Gen.choose(-9999999999999999L, 9999999999999999L), Gen.choose(-4, 2))
      .map { case (m, s) => Decimal64.fromUnscaled(m, s) }),
    (10, Gen.zip(Gen.choose(-9999L, 9999L), Gen.choose(0, 2)).map { case (m, s) => Decimal64.fromUnscaled(m, s) }),
    (1, genNonFiniteOrZero))
  private val genRoundingMode: Gen[RoundingMode] = Gen.oneOf(RoundingMode.values.toSeq.filter(_ != RoundingMode.UNNECESSARY))
  private val genScale: Gen[Int] = Gen.choose(-3, 12)

  "Decimal64Of" should {
    "calculate totals of orders" in {
      val price = Price[EUR, Item](19.99)
      val quantity = Quantity[Item](2.5)
      val fee = Amount[EUR](0.35)
      val discount = Decimal64.fromString("0.1")
      val amount: Amount[EUR] = price * quantity
      amount.show shouldBe "49.975" // only constructors round to cents
      quantity * price shouldBe amount
      price.multiply(quantity, 2, RoundingMode.HALF_EVEN) shouldBe Amount[EUR](49.98)
      price.fma(quantity, fee).show shouldBe "50.325"
      (amount - amount * discount).round(2, RoundingMode.HALF_UP) shouldBe Amount[EUR](44.98)
      val restoredPrice: Price[EUR, Item] = amount / quantity
      restoredPrice shouldBe price
      val restoredQuantity: Quantity[Item] = amount / price
      restoredQuantity shouldBe quantity
      val ratio = fee / Amount[EUR](0.7) // the type should be inferred
      (ratio: Decimal64) shouldBe Decimal64.fromString("0.5")
      Amount[EUR](100).divide(Quantity[Item](3), 2, RoundingMode.DOWN) shouldBe Price[EUR, Item](33.33)
      Amount[EUR](100).divide(Price[EUR, Item](3), 0, RoundingMode.DOWN) shouldBe Quantity[Item](33)
      d64"$quantity x $price EUR = $amount%.2f EUR" shouldBe "2.5 x 19.99 EUR = 49.98 EUR"
    }
    "convert currencies" in {
      val price = Price[EUR, Item](19.99)
      val quantity = Quantity[Item](4)
      val eur = price * quantity
      val pln: Amount[PLN] = eur * eurToPln
      pln shouldBe Amount[PLN](399.8)
      val usd: Amount[USD] = eurToUsd * eur
      usd shouldBe Amount[USD](99.95)
      usd * usdToPln shouldBe pln
      pln * plnToUsd shouldBe usd
      pln * plnToEur shouldBe eur
      usd * usdToEur shouldBe eur
      val priceInPln: Price[PLN, Item] = price * eurToPln
      priceInPln shouldBe Price[PLN, Item](99.95)
      priceInPln * quantity shouldBe pln
      val restoredEur: Amount[EUR] = pln / eurToPln
      restoredEur shouldBe eur
      val restoredRate = pln / eur // the type should be inferred
      (restoredRate: Rate[EUR, PLN]) shouldBe eurToPln
      eur.fma(eurToPln, Amount[PLN](0.2)) shouldBe Amount[PLN](400)

      given inverse[A <: Currency, B <: Currency]: UnitProduct[("rate", A, B), ("rate", B, A), NoUnit] = UnitProduct.of

      val one = eurToPln * plnToEur // the type should be inferred, both orders of factors give the same unit
      (one: Decimal64) shouldBe Decimal64.One
      val inverseRate = Decimal64.One / eurToPln // the type should be inferred
      (inverseRate: Rate[PLN, EUR]) shouldBe plnToEur
    }
    "support quantities of different dimensions" in {
      val lamps = Quantity[Item](3)
      val lampPrice = Price[EUR, Item](12.5)
      val cable = Quantity[Metre](12.5)
      val cablePrice = Price[EUR, Metre](0.84)
      val width = Quantity[Metre](2.4)
      val height = Quantity[Metre](3.5)
      val tiles = width * height // the type should be inferred
      (tiles: Quantity[SquareMetre]) shouldBe Quantity[SquareMetre](8.4)
      val tilePrice = Price[EUR, SquareMetre](24.9)
      lampPrice * lamps + cablePrice * cable + tilePrice * tiles shouldBe Amount[EUR](257.16)
      val restoredHeight = tiles / width // the type should be inferred
      (restoredHeight: Quantity[Metre]) shouldBe height
      val restoredTiles: Quantity[SquareMetre] = Amount[EUR](209.16) / tilePrice
      restoredTiles shouldBe tiles
      val restoredCablePrice: Price[EUR, Metre] = Amount[EUR](10.5) / cable
      restoredCablePrice shouldBe cablePrice
      val ratio = cable / width // the type should be inferred
      (ratio: Decimal64) shouldBe Decimal64.fromString("12.5") / Decimal64.fromString("2.4")
      assertTypeError("lamps + cable")
      assertTypeError("cable + tiles")
      assertTypeError("cable < tiles")
      assertTypeError("lampPrice + cablePrice")
      assertTypeError("lampPrice * cable")
      assertTypeError("cablePrice * tiles")
      assertTypeError("tilePrice * width")
      assertTypeError("lamps * lamps")
      assertTypeError("lamps * cable")
      assertTypeError("tiles * width") // the product isn't declared
      assertTypeError("width / tiles")
      assertTypeError("val x: Quantity[Metre] = width * height")
    }
    "not select one of conflicting products silently" in {
      given first: UnitProduct["A", "B", "C"] = UnitProduct.of

      given second: UnitProduct["B", "A", "D"] = UnitProduct.of

      given third: UnitProduct["E", "A", "C"] = UnitProduct.of

      val a = Decimal64.fromInt(2).as["A"]
      val b = Decimal64.fromInt(3).as["B"]
      val c = Decimal64.fromInt(6).as["C"]
      assertTypeError("a * b")
      assertTypeError("b * a")
      assertTypeError("a.multiply(b, 2, RoundingMode.UP)")
      assertTypeError("c / a")
      assertTypeError("c.divide(a, 2, RoundingMode.UP)")
      val x1: Decimal64Of["C"] = a * b // the expected type selects the product
      x1 shouldBe c
      val x2: Decimal64Of["D"] = a * b
      x2.toDecimal64 shouldBe c.toDecimal64
      val x3: Decimal64Of["C"] = b * a
      x3 shouldBe c
      a.fma(b, c) shouldBe c + c // the last argument selects the product
      val x4: Decimal64Of["B"] = c / a
      x4 shouldBe b
      val x5: Decimal64Of["E"] = c / a
      x5.toDecimal64 shouldBe b.toDecimal64
      val x6 = c / b // isn't ambiguous
      (x6: Decimal64Of["A"]) shouldBe a

      given percentage: UnitProduct["C", "percent", "C"] = UnitProduct.of

      val percent = Decimal64.fromString("0.5").as["percent"]
      val x7 = c * percent
      (x7: Decimal64Of["C"]).show shouldBe "3"
      val x8 = c / c // the ratio is preferred over percents
      (x8: Decimal64) shouldBe Decimal64.One
      val x9 = x7 / percent
      (x9: Decimal64Of["C"]) shouldBe c
    }
    "not allow numbers without units as factors of declared products" in {
      given generic[U]: UnitProduct[U, "A", "B"] = UnitProduct.of

      val n = Decimal64.fromInt(2)
      val a = Decimal64.fromInt(3).as["A"]
      val x1 = n * a
      (x1: Decimal64Of["A"]).show shouldBe "6"
      val x2 = a * n
      (x2: Decimal64Of["A"]) shouldBe x1
      assertTypeError("UnitProduct.of[NoUnit, \"A\", \"B\"]")
      assertTypeError("UnitProduct.of[\"A\", NoUnit, \"B\"]")
    }
    "be created from doubles without loss of digits and rounded to cents" in {
      Quantity[Item](9.95).show shouldBe "9.95" // `Decimal64.fromDouble(9.95)` returns 9.949999999999999
      Price[EUR, Item](9.95).show shouldBe "9.95"
      Price[EUR, Item](0.1 + 0.2).show shouldBe "0.3"
      Amount[EUR](8.045).show shouldBe "8.04" // ties are rounded half to even
      Amount[EUR](8.055).show shouldBe "8.06"
      forAll(Gen.choose(-999999999999999L, 999999999999999L), Gen.choose(0, 15), minSuccessful(1000)) { (m, scale) =>
        val x = Decimal64.fromUnscaled(m, scale)
        val rounded = x.round(2, RoundingMode.HALF_EVEN)
        Quantity[Item](x.show.toDouble).toDecimal64 shouldBe x
        Price[EUR, Item](x).toDecimal64 shouldBe rounded
        Price[EUR, Item](x.show.toDouble).toDecimal64 shouldBe rounded
        Amount[EUR](x).toDecimal64 shouldBe rounded
        Amount[EUR](x.show.toDouble).toDecimal64 shouldBe rounded
      }
    }
    "be supported by collections and arrays" in {
      val amounts = List(3.5, -1.0, 2.5).map(Amount[EUR](_))
      amounts.foldLeft(Amount[EUR](0))(_ + _) shouldBe Amount[EUR](5)
      amounts.sorted shouldBe List(-1.0, 2.5, 3.5).map(Amount[EUR](_))
      amounts.max shouldBe Amount[EUR](3.5)
      amounts.toSet.contains(Amount[EUR](2.5)) shouldBe true
      amounts.toArray.getClass shouldBe classOf[Array[Long]]
      val total1 = amounts.total // types of totals should be inferred
      (total1: Amount[EUR]) shouldBe Amount[EUR](5)
      val total2 = amounts.toArray.total
      (total2: Amount[EUR]) shouldBe Amount[EUR](5)
      val total3 = List(Decimal64.One, Decimal64.Ten).total
      (total3: Decimal64) shouldBe Decimal64.fromInt(11)
      amounts.iterator.total shouldBe Amount[EUR](5)
      Map(1 -> Amount[EUR](2.5)).values.total shouldBe Amount[EUR](2.5)
      Option(Amount[EUR](2.5)).total shouldBe Amount[EUR](2.5)
      List.empty[Amount[EUR]].total shouldBe Amount[EUR](0)
      Array.empty[Amount[EUR]].total shouldBe Amount[EUR](0)
      new Array[Amount[EUR]](2).total shouldBe Amount[EUR](0) // is filled by `0L` bits
      forAll(Gen.listOf(genNumber), minSuccessful(1000)) { xs =>
        val expected = xs.sum
        xs.total shouldBe expected
        xs.toArray.total shouldBe expected
        xs.map(_.as["unit"]).total.toDecimal64 shouldBe expected
        xs.map(_.as["unit"]).toArray.total.toDecimal64 shouldBe expected
      }
    }
    "not be mixed by mistake" in {
      val amount = Amount[EUR](1)
      val price = Price[EUR, Item](1)
      val quantity = Quantity[Item](1)
      val amountInPln = Amount[PLN](1)
      val priceInPln = Price[PLN, Item](1)
      val number = Decimal64.One
      (amount == Amount[EUR](1) && price == Price[EUR, Item](1) && quantity == Quantity[Item](1) &&
        number == Decimal64.One) shouldBe true
      "amount + amount" should compile
      "price * quantity" should compile
      "number * price" should compile
      "amount * eurToPln" should compile
      "val x: Amount[EUR] = 1" shouldNot typeCheck
      assertTypeError("amount + price")
      assertTypeError("amount - quantity")
      assertTypeError("amount + number")
      assertTypeError("number + amount")
      assertTypeError("amount + amountInPln")
      assertTypeError("price - priceInPln")
      assertTypeError("amount * amount")
      assertTypeError("amount * price")
      assertTypeError("price * price")
      assertTypeError("quantity * quantity")
      assertTypeError("quantity * eurToPln")
      assertTypeError("amountInPln * eurToPln") // the opposite rate is required
      assertTypeError("amount / eurToPln")
      assertTypeError("amountInPln / price")
      assertTypeError("price / quantity")
      assertTypeError("number / price")
      assertTypeError("amount.as[(\"price\", EUR, Item)]")
      assertTypeError("number.as") // the unit is unknown
      assertTypeError("number.as + number.as")
      assertTypeError("(price: Any) match { case x: Price[EUR, Item] => x }")
      assertTypeError("List[Any](amount, 7L).collect { case x: Amount[EUR] => x }")
      assertTypeError("List[Any](number, 7L).collect { case x: Decimal64 => x }")
      "val x: Price[EUR, Item] = number.as" should compile
      assertTypeError("price % quantity")
      assertTypeError("price % number")
      assertTypeError("price.round(2, RoundingMode.UP) + number")
      assertTypeError("price.fma(quantity, price)")
      assertTypeError("price.fma(quantity, amountInPln)")
      assertTypeError("price.fma(number, amount)")
      assertTypeError("price.multiply(price, 2, RoundingMode.UP)")
      assertTypeError("price.divide(quantity, 2, RoundingMode.UP)")
      assertTypeError("price < amount")
      assertTypeError("price < priceInPln")
      assertTypeError("price.compareTo(amount)")
      assertTypeError("price.min(amount)")
      assertTypeError("price.clamp(price, amount)")
      assertTypeError("price == amount")
      assertTypeError("price == priceInPln")
      assertTypeError("price == number")
      assertTypeError("val x: Price[EUR, Item] = number")
      assertTypeError("val x: Decimal64 = price")
      assertTypeError("val x: Amount[PLN] = price * quantity")
      assertTypeError("val x: Price[EUR, Item] = price * quantity")
      assertTypeError("val x: Rate[EUR, PLN] = amount / amountInPln")
      assertTypeError("val x: Amount[PLN] = List(amount).total")
      assertTypeError("List(amount, price).total")
      assertTypeError("List(amount).sum") // an instance of `Numeric` would allow multiplication of amounts
    }
    "have the same results of operations as Decimal64" in {
      forAll(genMoney, genMoney, genMoney, genNumber, genRoundingMode, genScale, minSuccessful(1000)) {
        (x, y, z, n, mode, scale) =>
          val tx = Amount[EUR](x)
          val ty = Amount[EUR](y)
          val tz = Amount[EUR](z)
          Decimal64.toUnderlying(tx) shouldBe Decimal64.toUnderlying(x)
          tx.abs.toDecimal64 shouldBe x.abs
          (-tx).toDecimal64 shouldBe -x
          (tx + ty).toDecimal64 shouldBe x + y
          tx.+(ty, mode).toDecimal64 shouldBe x.+(y, mode)
          (tx - ty).toDecimal64 shouldBe x - y
          tx.-(ty, mode).toDecimal64 shouldBe x.-(y, mode)
          (tx * n).toDecimal64 shouldBe x * n
          tx.*(n, mode).toDecimal64 shouldBe x.*(n, mode)
          (tx / n).toDecimal64 shouldBe x / n
          tx./(n, mode).toDecimal64 shouldBe x./(n, mode)
          tx / ty shouldBe x / y
          tx./(ty, mode) shouldBe x./(y, mode)
          tx.multiply(n, scale, mode).toDecimal64 shouldBe x.multiply(n, scale, mode)
          tx.divide(n, scale, mode).toDecimal64 shouldBe x.divide(n, scale, mode)
          tx.divide(ty, scale, mode) shouldBe x.divide(y, scale, mode)
          (tx % ty).toDecimal64 shouldBe x % y
          tx.fma(n, tz).toDecimal64 shouldBe x.fma(n, z)
          tx.fma(n, tz, mode).toDecimal64 shouldBe x.fma(n, z, mode)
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
      forAll(genMoney, genNumber, genMoney, genRoundingMode, genScale, minSuccessful(1000)) { (x, y, z, mode, scale) =>
        val price = Price[EUR, Item](x)
        val quantity = Quantity[Item](y)
        val amount = Amount[EUR](z)
        (y * price).toDecimal64 shouldBe y * x
        (price * quantity).toDecimal64 shouldBe x * y
        (quantity * price).toDecimal64 shouldBe y * x
        y.*(price, mode).toDecimal64 shouldBe y.*(x, mode)
        price.*(quantity, mode).toDecimal64 shouldBe x.*(y, mode)
        quantity.*(price, mode).toDecimal64 shouldBe y.*(x, mode)
        y.multiply(price, scale, mode).toDecimal64 shouldBe y.multiply(x, scale, mode)
        price.multiply(quantity, scale, mode).toDecimal64 shouldBe x.multiply(y, scale, mode)
        quantity.multiply(price, scale, mode).toDecimal64 shouldBe y.multiply(x, scale, mode)
        y.fma(price, Price[EUR, Item](z)).toDecimal64 shouldBe y.fma(x, z)
        price.fma(quantity, amount).toDecimal64 shouldBe x.fma(y, z)
        quantity.fma(price, amount).toDecimal64 shouldBe y.fma(x, z)
        y.fma(price, Price[EUR, Item](z), mode).toDecimal64 shouldBe y.fma(x, z, mode)
        price.fma(quantity, amount, mode).toDecimal64 shouldBe x.fma(y, z, mode)
        quantity.fma(price, amount, mode).toDecimal64 shouldBe y.fma(x, z, mode)
        (amount / price).toDecimal64 shouldBe z / x
        (amount / quantity).toDecimal64 shouldBe z / y
        amount./(price, mode).toDecimal64 shouldBe z./(x, mode)
        amount./(quantity, mode).toDecimal64 shouldBe z./(y, mode)
        amount.divide(price, scale, mode).toDecimal64 shouldBe z.divide(x, scale, mode)
        amount.divide(quantity, scale, mode).toDecimal64 shouldBe z.divide(y, scale, mode)
      }
    }
  }

  // Compares values or types of thrown exceptions
  private def sameResult[A](actual: => A, expected: => A): Unit =
    scala.util.Try(actual).toEither.left.map(_.getClass) shouldBe scala.util.Try(expected).toEither.left.map(_.getClass)
}

/**
  * An example of prices, quantities, and amounts in different currencies, that are type-safe and stored without boxing.
  *
  * Each declaration of the product works in all directions and for all currencies, like
  * `Price[EUR, Metre] * Quantity[Metre] = Amount[EUR]`, `Amount[EUR] / Quantity[Metre] = Price[EUR, Metre]`,
  * `Amount[EUR] * Rate[EUR, PLN] = Amount[PLN]`, and `Amount[PLN] / Amount[EUR] = Rate[EUR, PLN]`.
  *
  * Quantities have different dimensions: count of items has no dimension, but is a separate unit to not be mixed with other
  * numbers, length has 1 dimension, and area has 2 of them. Prices are for the unit of quantity.
  *
  * Values should be created by the constructors below instead of `as`, that adds any unit without checks:
  *  - `Price` and `Amount` round to cents half to even, so digits that cannot be paid don't get in from outside
  *  - `Quantity` doesn't round, because goods can be measured with any precision
  *  - all of them accept `Double` values and restore decimal literals of up to 15 digits, like `9.95`
  *
  * Results of operations aren't rounded to cents, use `round`, `multiply`, or `divide` with the required scale for that.
  */
object Decimal64OfSpec {
  type EUR = "EUR"

  type PLN = "PLN"

  type USD = "USD"

  type Currency = EUR | PLN | USD

  type Item = "item"

  type Metre = "m"

  type SquareMetre = "m^2"

  type Measure = Item | Metre | SquareMetre

  type Price[C <: Currency, M <: Measure] = Decimal64Of[("price", C, M)]

  type Quantity[M <: Measure] = Decimal64Of[("quantity", M)]

  type Amount[C <: Currency] = Decimal64Of[("amount", C)]

  type Rate[A <: Currency, B <: Currency] = Decimal64Of[("rate", A, B)] // the price of `A` in `B`

  given total[C <: Currency, M <: Measure]: UnitProduct[("price", C, M), ("quantity", M), ("amount", C)] = UnitProduct.of

  given area: UnitProduct[("quantity", Metre), ("quantity", Metre), ("quantity", SquareMetre)] = UnitProduct.of

  given amountConversion[A <: Currency, B <: Currency]: UnitProduct[("rate", A, B), ("amount", A), ("amount", B)] = UnitProduct.of

  given priceConversion[A <: Currency, B <: Currency, M <: Measure]: UnitProduct[("rate", A, B), ("price", A, M), ("price", B, M)] =
    UnitProduct.of

  object Price {
    def apply[C <: Currency, M <: Measure](x: Decimal64): Price[C, M] = roundToCents(x).as[("price", C, M)]

    def apply[C <: Currency, M <: Measure](x: Double): Price[C, M] = apply[C, M](fromShortestDecimal(x))
  }

  object Quantity {
    def apply[M <: Measure](x: Decimal64): Quantity[M] = x.as[("quantity", M)]

    def apply[M <: Measure](x: Double): Quantity[M] = apply[M](fromShortestDecimal(x))
  }

  object Amount {
    def apply[C <: Currency](x: Decimal64): Amount[C] = roundToCents(x).as[("amount", C)]

    def apply[C <: Currency](x: Double): Amount[C] = apply[C](fromShortestDecimal(x))
  }

  val eurToPln: Rate[EUR, PLN] = Amount[PLN](5) / Amount[EUR](1)
  val eurToUsd: Rate[EUR, USD] = Amount[USD](1.25) / Amount[EUR](1)
  val plnToEur: Rate[PLN, EUR] = Amount[EUR](1) / Amount[PLN](5)
  val plnToUsd: Rate[PLN, USD] = Amount[USD](1) / Amount[PLN](4)
  val usdToEur: Rate[USD, EUR] = Amount[EUR](1) / Amount[USD](1.25)
  val usdToPln: Rate[USD, PLN] = Amount[PLN](4) / Amount[USD](1)

  // All these currencies have 2 digits after the decimal point
  private def roundToCents(x: Decimal64): Decimal64 = x.round(2, RoundingMode.HALF_EVEN)

  // Restores decimal literals of up to 15 digits, while `Decimal64.fromDouble` rounds the exact binary value to 16 digits, so
  // returns 9.949999999999999 for 9.95
  private def fromShortestDecimal(x: Double): Decimal64 = Decimal64.fromString(x.toString)
}
