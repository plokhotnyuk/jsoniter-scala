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
import scala.compiletime.{erasedValue, error}

/**
  * Tests of [[Decimal64Of]] that are also examples to borrow, until the documentation module is created.
  *
  * The modeled domain is trading of goods in different currencies: goods are sold by items, metres, or square metres, prices are
  * for one of these units, amounts are products of prices and quantities, discounts are parts of amounts, and rates convert prices
  * and amounts between currencies.
  *
  * Challenges that are solved by the module:
  *  - adding or comparing numbers with different units, like EUR and PLN, or prices and amounts: isn't compiled
  *  - multiplication and division that change units: one `UnitProduct` declares the product for both orders of factors and both
  *    divisions, undeclared products aren't compiled, conflicting ones in the same scope need the expected type to select one
  *  - the cost of type safety: units exist in compile time only, so numbers are `Long` values, and arrays of them are `Array[Long]`
  *  - binary fractions: decimal ones are stored exactly, up to 16 digits
  *  - sums of collections and arrays: `total` keeps the unit, and returns zero for empty ones
  *  - matching by types of numbers, that cannot work without units in runtime: isn't compiled, except `inline x match`
  *
  * Challenges that are solved by additional code in the companion object:
  *  - `as` adds any unit without checks: constructors of `Price`, `Quantity`, `Amount`, `Discount`, and `Rate` are used instead
  *  - digits that cannot be paid: constructors of `Price` and `Amount` round to cents, `rounded` does it for results of operations
  *  - `Double` literals, like `9.95`, that `Decimal64.fromDouble` converts to 9.949999999999999: constructors
  *    use `Decimal64.fromDoubleLiteral` to restore them
  *  - behavior that depends on the unit: `Label` and `scaleOf` select it in compile time
  *  - units that are known in runtime only: `CurrencyTag` keeps the currency for the whole array, `Value` wraps each number
  */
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
      d64"$quantity x ${price.label} = ${amount.label}" shouldBe "2.5 x 19.99 EUR/item = 49.975 EUR" // units are from types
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
      Amount[EUR](1000000) * Rate[EUR, PLN](4.2537) shouldBe Amount[PLN](4253700) // rates aren't rounded to cents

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
      given total: UnitProduct[("price", EUR, Item), ("quantity", Item), ("amount", EUR)] = UnitProduct.of

      // The wrong currency of the product
      given totalInPln: UnitProduct[("quantity", Item), ("price", EUR, Item), ("amount", PLN)] = UnitProduct.of

      // The wrong measure of the quantity
      given totalOfMetres: UnitProduct[("quantity", Metre), ("price", EUR, Item), ("amount", EUR)] = UnitProduct.of

      val price = Price[EUR, Item](2)
      val quantity = Quantity[Item](3)
      val amount = Amount[EUR](6)
      assertTypeError("price * quantity")
      assertTypeError("quantity * price")
      assertTypeError("price.multiply(quantity, 2, RoundingMode.UP)")
      assertTypeError("amount / price")
      assertTypeError("amount.divide(price, 2, RoundingMode.UP)")
      val amount1: Amount[EUR] = price * quantity // the expected type selects the product
      amount1 shouldBe amount
      val amountInPln: Amount[PLN] = price * quantity
      amountInPln shouldBe Amount[PLN](6)
      val amount2: Amount[EUR] = quantity * price
      amount2 shouldBe amount
      price.fma(quantity, amount) shouldBe amount + amount // the last argument selects the product
      val restoredQuantity: Quantity[Item] = amount / price
      restoredQuantity shouldBe quantity
      val quantityInMetres: Quantity[Metre] = amount / price
      quantityInMetres shouldBe Quantity[Metre](3)
      val restoredPrice = amount / quantity // isn't ambiguous
      (restoredPrice: Price[EUR, Item]) shouldBe price

      given discountOfAmount[C <: Currency]: UnitProduct[("amount", C), "discount", ("amount", C)] = UnitProduct.of

      val discount = Discount(0.5)
      val discountAmount = amount * discount
      (discountAmount: Amount[EUR]) shouldBe Amount[EUR](3)
      val ratio = amount / amount // the ratio is preferred over discounts
      (ratio: Decimal64) shouldBe Decimal64.One
      val restoredAmount = discountAmount / discount
      (restoredAmount: Amount[EUR]) shouldBe amount
    }
    "not allow numbers without units as factors of declared products" in {
      given totalOfAny[U]: UnitProduct[U, ("price", EUR, Item), ("amount", EUR)] = UnitProduct.of

      val number = Decimal64.fromInt(2)
      val price = Price[EUR, Item](3)
      val price1 = number * price
      (price1: Price[EUR, Item]) shouldBe Price[EUR, Item](6)
      val price2 = price * number
      (price2: Price[EUR, Item]) shouldBe price1
      assertTypeError("UnitProduct.of[NoUnit, (\"price\", EUR, Item), (\"amount\", EUR)]")
      assertTypeError("UnitProduct.of[(\"price\", EUR, Item), NoUnit, (\"amount\", EUR)]")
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
        Rate[EUR, PLN](x).toDecimal64 shouldBe x
        Rate[EUR, PLN](x.show.toDouble).toDecimal64 shouldBe x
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
      val total4 = IArray.from(amounts).total
      (total4: Amount[EUR]) shouldBe Amount[EUR](5)
      IArray(Decimal64.One, Decimal64.Ten).total shouldBe Decimal64.fromInt(11)
      IArray.empty[Amount[EUR]].total shouldBe Amount[EUR](0)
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
        xs.map(Quantity[Item](_)).total.toDecimal64 shouldBe expected
        xs.map(Quantity[Item](_)).toArray.total.toDecimal64 shouldBe expected
      }
      // Sums that exceed 16 digits, get other scales, and are short again
      val genShort = Gen.zip(Gen.choose(-9999L, 9999L), Gen.choose(-4, 6)).map { case (m, s) => Decimal64.fromUnscaled(m, s) }
      forAll(Gen.listOf(genShort), genNumber, Gen.listOf(genShort), minSuccessful(1000)) { (xs, y, zs) =>
        val ys = xs ++ (y :: zs)
        val expected = ys.sum
        ys.total shouldBe expected
        ys.toArray.total shouldBe expected
        xs.total shouldBe xs.sum
        xs.toArray.total shouldBe xs.sum
      }
      val max = Decimal64.fromString("9.999999999999999E+384")
      val min = Decimal64.fromString("1E-398")
      val limit = Decimal64.fromUnscaled(9007199254740991L, 0) // the greatest odd significand below 2^53
      val big = Decimal64.fromString("7.2E+16") // 128 such numbers are less than 2^63, but their sum with `first` isn't
      val first = List(Decimal64.fromLong(8000000000000001L), Decimal64.Zero, Decimal64.Zero, Decimal64.Zero)
      List(
        first ++ List.fill(128)(big), first.map(-_) ++ List.fill(128)(-big), first ++ List.fill(64)(List(big, -big)).flatten,
        List(limit, limit), List(limit, Decimal64.fromLong(992800745259009L)), List(limit, Decimal64.fromLong(992800745259010L), Decimal64.One),
        List(max, max), List(min, min),
        List(max, min), List(Decimal64.One, -Decimal64.One, min),
        List(Decimal64.NaN), List(Decimal64.One, Decimal64.PositiveInfinity, Decimal64.NegativeInfinity, Decimal64.One),
        List(Decimal64.fromString("12.34"), min, Decimal64.One, Decimal64.fromString("1E-18"), Decimal64.fromString("0.01")),
        List(Decimal64.One, Decimal64.fromString("1E+17"), Decimal64.fromString("-1E+17"), Decimal64.One),
        List(Decimal64.fromString("1E+30"), -Decimal64.One, Decimal64.fromString("-1E+30"), Decimal64.One, min),
        List(Decimal64.One, Decimal64.fromString("-1E-16"), Decimal64.fromString("-5E-17"), Decimal64.fromString("-4E-17")),
        List(max, Decimal64.fromString("-1E+368"), Decimal64.One), List(Decimal64.fromString("1E+380"), Decimal64.fromString("1E+369")),
        List(Decimal64.NegativeInfinity, Decimal64.One), List(Decimal64.fromUnscaled(1, -16), Decimal64.One, -Decimal64.One)
      ).foreach { xs =>
        xs.total shouldBe xs.sum
        xs.toArray.total shouldBe xs.sum
      }
    }
    "select behavior by units instead of matching by types of numbers" in {
      val price = Price[EUR, Item](19.99)
      val quantity = Quantity[Metre](2.1234)
      val amount = Amount[PLN](1.5)
      price.label shouldBe "19.99 EUR/item"
      quantity.label shouldBe "2.1234 m"
      amount.label shouldBe "1.5 PLN"
      assertTypeError("eurToPln.label") // the instance for rates isn't declared
      (quantity * Decimal64.One).rounded shouldBe Quantity[Metre](2.123)
      (amount / Decimal64.fromInt(7)).rounded shouldBe Amount[PLN](0.21)
      assertTypeError("eurToPln.rounded") // the scale for rates isn't declared
      val payments = Payments("PLN", Array("10", "2.5").map(Decimal64.fromString(_)))
      payments.amounts.getClass shouldBe classOf[Array[Long]]
      payments.totalInEur shouldBe Amount[EUR](2.5)
      Payments("EUR", Array(Decimal64.Ten)).totalInEur shouldBe Amount[EUR](10)
      Payments("USD", Array(Decimal64.Ten)).totalInEur shouldBe Amount[EUR](8)
      intercept[IllegalArgumentException](Payments("XXX", Array(Decimal64.Ten)))
      val values = List(Value.OfPrice(price), Value.OfQuantity(quantity))
      values.collect { case Value.OfPrice(x) => x } shouldBe List(price)

      inline def isPrice[U](inline x: Decimal64Of[U]): Boolean = inline x match {
        case _: Price[EUR, Item] => true
        case _ => false
      }

      isPrice(price) shouldBe false // is compiled, but skips the case for the type of numbers silently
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
      assertTypeError("val x = number.as; x")
      assertTypeError("val x = number.as + number.as; x")
      assertTypeError("def x = number.as; x")
      assertTypeError("val f = (x: Decimal64) => x.as; f")
      assertTypeError("(price: Any) match { case x: Price[EUR, Item] => x }")
      assertTypeError("List[Any](amount, 7L).collect { case x: Amount[EUR] => x }")
      assertTypeError("List[Any](number, 7L).collect { case x: Decimal64 => x }")
      "val x: Price[EUR, Item] = number.as" should compile
      assertTypeError("price % quantity")
      assertTypeError("price % number")
      assertTypeError("price.round(2, RoundingMode.UP) + number")
      assertTypeError("price.roundTo(quantity, RoundingMode.UP)")
      assertTypeError("price.roundTo(number, RoundingMode.UP)")
      assertTypeError("price.sqrt")
      assertTypeError("price.sqrt(RoundingMode.UP)")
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
          sameResult(tx.roundTo(ty, mode).toDecimal64, x.roundTo(y, mode))
          tx.compareTo(ty) shouldBe x.compareTo(y)
          tx < ty shouldBe x < y
          tx <= ty shouldBe x <= y
          tx > ty shouldBe x > y
          tx >= ty shouldBe x >= y
          Decimal64.===(tx)(ty) shouldBe Decimal64.===(x)(y) // `===` of ScalaTest is used by the operator here
          Decimal64.=!=(tx)(ty) shouldBe Decimal64.=!=(x)(y)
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
          d64"$tx" shouldBe d64"$x" // formats that depend on the locale are tested in `Decimal64Spec`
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
  *  - `Quantity`, `Discount`, and `Rate` don't round, because goods can be measured with any precision, and others have more digits
  *    than cents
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

  type Discount = Decimal64Of["discount"] // the part of the amount to subtract, like 0.1 for 10%

  given total[C <: Currency, M <: Measure]: UnitProduct[("price", C, M), ("quantity", M), ("amount", C)] = UnitProduct.of

  given area: UnitProduct[("quantity", Metre), ("quantity", Metre), ("quantity", SquareMetre)] = UnitProduct.of

  given amountConversion[A <: Currency, B <: Currency]: UnitProduct[("rate", A, B), ("amount", A), ("amount", B)] = UnitProduct.of

  given priceConversion[A <: Currency, B <: Currency, M <: Measure]: UnitProduct[("rate", A, B), ("price", A, M), ("price", B, M)] =
    UnitProduct.of

  object Price {
    def apply[C <: Currency, M <: Measure](x: Decimal64): Price[C, M] = roundToCents(x).as[("price", C, M)]

    def apply[C <: Currency, M <: Measure](x: Double): Price[C, M] = apply[C, M](Decimal64.fromDoubleLiteral(x))
  }

  object Quantity {
    def apply[M <: Measure](x: Decimal64): Quantity[M] = x.as[("quantity", M)]

    def apply[M <: Measure](x: Double): Quantity[M] = apply[M](Decimal64.fromDoubleLiteral(x))
  }

  object Amount {
    def apply[C <: Currency](x: Decimal64): Amount[C] = roundToCents(x).as[("amount", C)]

    def apply[C <: Currency](x: Double): Amount[C] = apply[C](Decimal64.fromDoubleLiteral(x))
  }

  object Discount {
    def apply(x: Decimal64): Discount = x.as["discount"]

    def apply(x: Double): Discount = apply(Decimal64.fromDoubleLiteral(x))
  }

  object Rate {
    def apply[A <: Currency, B <: Currency](x: Decimal64): Rate[A, B] = x.as[("rate", A, B)]

    def apply[A <: Currency, B <: Currency](x: Double): Rate[A, B] = apply[A, B](Decimal64.fromDoubleLiteral(x))
  }

  val eurToPln: Rate[EUR, PLN] = Rate[EUR, PLN](5)
  val eurToUsd: Rate[EUR, USD] = Rate[EUR, USD](1.25)
  val plnToEur: Rate[PLN, EUR] = Rate[PLN, EUR](0.2)
  val plnToUsd: Rate[PLN, USD] = Rate[PLN, USD](0.25)
  val usdToEur: Rate[USD, EUR] = Rate[USD, EUR](0.8)
  val usdToPln: Rate[USD, PLN] = Rate[USD, PLN](4)

  // How to select behavior by units
  //
  // Numbers are `Long` values in runtime, so `case x: Price[EUR, Item]` isn't compiled. Match by units instead, they are known
  // in compile time. If they aren't, keep a value that represents the unit next to numbers:
  //  1. `Label`: a type class, when behavior depends on the unit and new units can be added anywhere
  //  2. `scaleOf`: an inline match, when only a constant depends on the unit and all units are known in one place
  //  3. `CurrencyTag`: a tag, when the unit is known in runtime only, but is the same for many numbers
  //  4. `Value`: a wrapper, when numbers with different units are mixed in one collection, allocates an object per number

  // 1. Instances for new units can be declared anywhere, a missing one is reported in compile time. Numbers are passed without
  // boxing. Name the instances: anonymous ones for units that are string literals get the same name and aren't compiled together
  trait Label[U] {
    def apply(x: Decimal64Of[U]): String
  }

  object Label {
    given price[C <: Currency, M <: Measure](using c: ValueOf[C], m: ValueOf[M]): Label[("price", C, M)] with {
      def apply(x: Price[C, M]): String = s"${x.show} ${c.value}/${m.value}"
    }

    given quantity[M <: Measure](using m: ValueOf[M]): Label[("quantity", M)] with {
      def apply(x: Quantity[M]): String = s"${x.show} ${m.value}"
    }

    given amount[C <: Currency](using c: ValueOf[C]): Label[("amount", C)] with {
      def apply(x: Amount[C]): String = s"${x.show} ${c.value}"
    }
  }

  // 2. Is replaced by the constant in compile time. The unit should be known in the place of the call, so generic callers should
  // be `inline` too. Match by `erasedValue[U]`, because `inline x match` by types of numbers silently selects `case _`
  inline def scaleOf[U]: Int = inline erasedValue[U] match {
    case _: ("price", c, m) => 2
    case _: ("amount", c) => 2
    case _: ("quantity", m) => 3
    case _ => error("the scale for the unit isn't declared")
  }

  extension [U](x: Decimal64Of[U]) {
    def label(using l: Label[U]): String = l(x)

    inline def rounded: Decimal64Of[U] = x.round(scaleOf[U], RoundingMode.HALF_EVEN)
  }

  // 3. Matching by the tag tells the compiler which currency `C` is, and warns if some of them are missed. One tag is enough for
  // the whole array, that is still `Array[Long]` in runtime
  enum CurrencyTag[C <: Currency] {
    case Euro extends CurrencyTag[EUR]
    case Zloty extends CurrencyTag[PLN]
    case Dollar extends CurrencyTag[USD]
  }

  final class Payments[C <: Currency](val currency: CurrencyTag[C], val amounts: Array[Amount[C]]) {
    def totalInEur: Amount[EUR] = currency match {
      case CurrencyTag.Euro => amounts.total // is `Amount[EUR]` here
      case CurrencyTag.Zloty => amounts.total * plnToEur // is `Amount[PLN]` here, `usdToEur` isn't compiled
      case CurrencyTag.Dollar => amounts.total * usdToEur
    }
  }

  object Payments {
    // The only place where the unit is selected in runtime, for example, by the currency code from a parsed message
    def apply(code: String, xs: Array[Decimal64]): Payments[? <: Currency] = code match {
      case "EUR" => new Payments(CurrencyTag.Euro, xs.map(Amount[EUR](_)))
      case "PLN" => new Payments(CurrencyTag.Zloty, xs.map(Amount[PLN](_)))
      case "USD" => new Payments(CurrencyTag.Dollar, xs.map(Amount[USD](_)))
      case _ => throw new IllegalArgumentException("unknown currency")
    }
  }

  // 4. Is the simplest one
  enum Value {
    case OfPrice(value: Price[EUR, Item])
    case OfQuantity(value: Quantity[Metre])
  }

  // All these currencies have 2 digits after the decimal point
  private def roundToCents(x: Decimal64): Decimal64 = x.round(2, RoundingMode.HALF_EVEN)
}
