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

package com.github.plokhotnyuk.jsoniter_scala.benchmark

import com.github.plokhotnyuk.jsoniter_scala.core._
import java.math.{BigDecimal, BigInteger, MathContext, RoundingMode}
import org.scalacheck.Arbitrary.arbitrary
import org.scalacheck.Gen
import org.scalatestplus.scalacheck.ScalaCheckPropertyChecks

class Decimal64Spec extends BenchmarkSpecBase with ScalaCheckPropertyChecks {
  private val maxSignificand = 9999999999999999L
  private val positiveInfinity = 0x7800000000000000L
  private val nan = 0x7C00000000000000L
  private val bitsCodec: JsonValueCodec[Long] = new JsonValueCodec[Long] {
    override def decodeValue(in: JsonReader, default: Long): Long = in.readDecimal64()

    override def encodeValue(x: Long, out: JsonWriter): Unit = out.writeDecimal64Val(x)

    override val nullValue: Long = 0L
  }
  private val genSignificand: Gen[Long] = for {
    zeros <- Gen.choose(0, 15)
    pow10 = BigInteger.TEN.pow(zeros).longValue
    max = maxSignificand / pow10
    x <- Gen.oneOf(Gen.choose(1L, max), Gen.choose(1L, Math.min(max, 99L)), Gen.const(max))
  } yield x * pow10
  private val genScale: Gen[Int] = // including minimal and maximal scales of finite values
    Gen.oneOf(Gen.choose(-369, 398), Gen.choose(-369, -350), Gen.choose(380, 398))
  private val genFiniteBits: Gen[Long] = for {
    sign <- Gen.oneOf(0L, 0x8000000000000000L)
    significand <- Gen.frequency((9, genSignificand), (1, Gen.const(0L)))
    scale <- genScale
  } yield toBits(sign, significand, scale)
  private val genOperandSignificand: Gen[Long] = Gen.frequency(
    (10, genSignificand),
    (10, Gen.choose(1, 16).flatMap(n => Gen.choose(1L, BigInteger.TEN.pow(n).longValue - 1L))), // all numbers of digits
    (3, Gen.choose(0, 53).map(1L << _)), // powers of 2 and 5 are for exact quotients and ties
    (3, Gen.choose(0, 22).map(BigInteger.valueOf(5L).pow(_).longValue)),
    (3, Gen.choose(0, 15).flatMap(n => Gen.choose(-2L, 2L).map(d => Math.max(0L, BigInteger.TEN.pow(n).longValue + d)))),
    (1, Gen.const(0L)))
  private val genNonFiniteBits: Gen[Long] = arbitrary[Long].map(_ | positiveInfinity)
  private val genFinitePair: Gen[(Long, Long)] = for {
    s1 <- Gen.oneOf(0L, 0x8000000000000000L)
    s2 <- Gen.oneOf(0L, 0x8000000000000000L)
    m1 <- genOperandSignificand
    m2 <- Gen.frequency((9, genOperandSignificand), (1, Gen.choose(-2L, 2L).map(d => Math.max(0L, Math.min(m1 + d, maxSignificand)))))
    scale1 <- genScale
    scale2 <- Gen.oneOf(genScale, // including close scales, and near to limits for sums, products, and quotients
      Gen.oneOf(scale1, 398 - scale1, scale1 - 398, -369 - scale1, scale1 + 369)
        .flatMap(s => Gen.choose(s - 36, s + 36)).map(s => Math.max(-369, Math.min(s, 398))))
  } yield (toBits(s1, m1, scale1), toBits(s2, m2, scale2))
  private val genNearTie: Gen[BigInt] = for { // halfway between adjacent 16-digit significands or next to it
    significand <- Gen.choose(1000000000000000L, maxSignificand)
    digits <- Gen.choose(1, 24)
    delta <- Gen.choose(-1, 1)
  } yield (BigInt(significand) * 10 + 5) * BigInt(10).pow(digits - 1) + delta
  private val genBigDecimal: Gen[BigDecimal] = for {
    digits <- Gen.choose(1, 40)
    pow10 = BigInt(10).pow(digits)
    x <- Gen.oneOf(Gen.choose(BigInt(0), pow10), Gen.choose(-6, 6).map(pow10 + _), Gen.choose(-6, 6).map(pow10 / 2 + _),
      genNearTie)
    scale <- Gen.oneOf(Gen.choose(-30, 30), Gen.choose(-400, -330), Gen.choose(370, 450), Gen.choose(-1000, 1000))
    isNeg <- arbitrary[Boolean]
  } yield new BigDecimal((if (isNeg) -x else x).bigInteger, scale)

  "Decimal64" should {
    "convert from and to underlying bits" in {
      forAll(arbitrary[Long], minSuccessful(10000)) { x =>
        Decimal64.toUnderlying(Decimal64.fromUnderlying(x)) shouldBe x
      }
    }
    "store values in arrays of primitives" in {
      forAll(arbitrary[Array[Long]]) { xs =>
        (xs.map(Decimal64.fromUnderlying): Any) match {
          case ys: Array[Long] => ys shouldBe xs
          case _ => fail("expected an array of longs")
        }
      }
    }
    "convert to BigDecimal without loss of the scale" in {
      forAll(genSignificand, genScale, arbitrary[Boolean], minSuccessful(10000)) { (significand, scale, isNeg) =>
        val x = BigDecimal.valueOf(if (isNeg) -significand else significand, scale)
        val bits = toBits(if (isNeg) 0x8000000000000000L else 0L, significand, scale)
        Decimal64.fromUnderlying(bits).toBigDecimal shouldBe x
        Decimal64.toUnderlying(Decimal64.fromBigDecimal(x)) shouldBe bits
        Decimal64.toUnderlying(Decimal64.fromBigDecimalExact(x)) shouldBe bits
      }
    }
    "convert to BigDecimal in the same way as jsoniter-scala does" in {
      forAll(Gen.oneOf(genFiniteBits, arbitrary[Long].filter(isFinite)), minSuccessful(10000)) { x =>
        Decimal64.fromUnderlying(x).toBigDecimal shouldBe new BigDecimal(writeToString(x)(bitsCodec))
      }
    }
    "throw an exception on conversion of non-finite values to BigDecimal" in {
      forAll(genNonFiniteBits, minSuccessful(10000)) { x =>
        intercept[IllegalArgumentException](Decimal64.fromUnderlying(x).toBigDecimal).getStackTrace shouldBe empty
      }
    }
    "convert from BigDecimal in the same way as jsoniter-scala does" in {
      forAll(genBigDecimal, minSuccessful(10000)) { x =>
        Decimal64.toUnderlying(Decimal64.fromBigDecimal(x)) shouldBe readFromString(x.toString)(bitsCodec)
      }
    }
    "convert from BigDecimal exactly or throw an exception" in {
      forAll(genBigDecimal, minSuccessful(10000)) { x =>
        val d = Decimal64.fromBigDecimal(x)
        if (isFinite(Decimal64.toUnderlying(d)) && d.toBigDecimal.compareTo(x) == 0) {
          Decimal64.toUnderlying(Decimal64.fromBigDecimalExact(x)) shouldBe Decimal64.toUnderlying(d)
        } else intercept[ArithmeticException](Decimal64.fromBigDecimalExact(x)).getStackTrace shouldBe empty
      }
    }
    "canonize finite values by removing of trailing zeros" in {
      forAll(Gen.oneOf(genFiniteBits, arbitrary[Long].filter(isFinite)), minSuccessful(10000)) { x =>
        val expected = Decimal64.fromUnderlying(x).toBigDecimal
        val d = Decimal64.fromUnderlying(x).canonize()
        val actual = d.toBigDecimal
        actual.compareTo(expected) shouldBe 0
        if (expected.signum == 0) Decimal64.toUnderlying(d) shouldBe toBits(0L, 0L, 0)
        else actual.scale shouldBe Math.max(expected.stripTrailingZeros.scale, -369)
        Decimal64.toUnderlying(d.canonize()) shouldBe Decimal64.toUnderlying(d)
      }
    }
    "canonize non-finite values by clearing of payloads" in {
      forAll(genNonFiniteBits, minSuccessful(10000)) { x =>
        Decimal64.toUnderlying(Decimal64.fromUnderlying(x).canonize()) shouldBe {
          if ((x & nan) == nan) nan
          else x & 0xF800000000000000L
        }
      }
    }
    "add and subtract with rounding half to even and canonization of results" in {
      forAll(genFinitePair, minSuccessful(100000)) { case (x, y) =>
        val (a, b) = (Decimal64.fromUnderlying(x), Decimal64.fromUnderlying(y))
        check(a + b, a.toBigDecimal.add(b.toBigDecimal))
        check(a - b, a.toBigDecimal.subtract(b.toBigDecimal))
        check(a - a, BigDecimal.ZERO)
      }
    }
    "multiply with rounding half to even and canonization of results" in {
      forAll(genFinitePair, minSuccessful(100000)) { case (x, y) =>
        val (a, b) = (Decimal64.fromUnderlying(x), Decimal64.fromUnderlying(y))
        check(a * b, a.toBigDecimal.multiply(b.toBigDecimal))
      }
    }
    "divide with rounding half to even and canonization of results" in {
      forAll(genFinitePair, minSuccessful(100000)) { case (x, y) =>
        val (a, b) = (Decimal64.fromUnderlying(x), Decimal64.fromUnderlying(y))
        val (n, d) = (a.toBigDecimal, b.toBigDecimal)
        if (d.signum != 0) {
          val q = n.divide(d, new MathContext(60, RoundingMode.DOWN))
          // an additional digit for inexact quotients to avoid wrong detection of ties
          check(a / b, if (q.multiply(d).compareTo(n) == 0) q else q.add(new BigDecimal(BigInteger.valueOf(n.signum * d.signum), q.scale + 1)))
        } else {
          Decimal64.toUnderlying(a / b) shouldBe {
            if (n.signum == 0) nan
            else (x ^ y) & 0x8000000000000000L | positiveInfinity
          }
        }
      }
    }
    "compare numeric values" in {
      def check(x: Long, y: Long, expected: Int): Unit = {
        val (a, b) = (Decimal64.fromUnderlying(x), Decimal64.fromUnderlying(y))
        Integer.signum(a.compareTo(b)) shouldBe expected
        (a < b) shouldBe expected < 0
        (a <= b) shouldBe expected <= 0
        (a > b) shouldBe expected > 0
        (a >= b) shouldBe expected >= 0
        Decimal64.===(a)(b) shouldBe expected == 0 // to not use operators of ScalaTest
        Decimal64.!==(a)(b) shouldBe expected != 0
        (a.canonize() == b.canonize()) shouldBe expected == 0
      }

      forAll(genFinitePair, minSuccessful(100000)) { case (x, y) =>
        val (a, b) = (Decimal64.fromUnderlying(x), Decimal64.fromUnderlying(y))
        val expected = a.toBigDecimal.compareTo(b.toBigDecimal)
        check(x, y, expected)
        check(y, x, -expected)
        check(x, Decimal64.toUnderlying(a.canonize()), 0)
      }
      forAll(Gen.oneOf(genFiniteBits, arbitrary[Long].filter(isFinite)), minSuccessful(10000)) { x =>
        check(x, positiveInfinity, -1)
        check(positiveInfinity, x, 1)
        check(x, 0xF800000000000000L, 1)
        check(0xF800000000000000L, x, -1)
      }
      check(positiveInfinity, positiveInfinity, 0)
      check(positiveInfinity, 0xF800000000000000L, 1)
      check(0xF800000000000000L, positiveInfinity, -1)
      check(0xF800000000000000L, 0xF800000000000000L, 0)
      forAll(genNonFiniteBits.map(_ | nan), Gen.oneOf(genFiniteBits, genNonFiniteBits), minSuccessful(10000)) { (x, y) =>
        Seq((x, y), (y, x)).foreach { case (x, y) =>
          val (a, b) = (Decimal64.fromUnderlying(x), Decimal64.fromUnderlying(y))
          Integer.signum(a.compareTo(b)) shouldBe {
            if ((x & nan) != nan) -1
            else if ((y & nan) != nan) 1
            else 0
          }
          (a < b || a <= b || a > b || a >= b || Decimal64.===(a)(b)) shouldBe false
          Decimal64.!==(a)(b) shouldBe true
        }
      }
    }
    "not be compared by `==` and `!=` when strict equality is turned on" in {
      import scala.language.strictEquality

      val (a, b) = (Decimal64.fromUnderlying(1L), Decimal64.fromUnderlying(2L))
      assertTypeError("a == b")
      assertTypeError("a != b")
      assertCompiles("a < b")
    }
    "support non-finite arguments of arithmetic operations" in {
      val negativeInfinity = 0xF800000000000000L
      val zero = toBits(0L, 0L, 0)
      val one = toBits(0L, 1L, 0)
      val minusOne = toBits(0x8000000000000000L, 1L, 0)

      def check(x: Long, y: Long)(sum: Long, difference: Long, product: Long, quotient: Long): Unit = {
        val (a, b) = (Decimal64.fromUnderlying(x), Decimal64.fromUnderlying(y))
        Decimal64.toUnderlying(a + b) shouldBe sum
        Decimal64.toUnderlying(a - b) shouldBe difference
        Decimal64.toUnderlying(a * b) shouldBe product
        Decimal64.toUnderlying(a / b) shouldBe quotient
      }

      check(positiveInfinity, one)(positiveInfinity, positiveInfinity, positiveInfinity, positiveInfinity)
      check(positiveInfinity, minusOne)(positiveInfinity, positiveInfinity, negativeInfinity, negativeInfinity)
      check(one, positiveInfinity)(positiveInfinity, negativeInfinity, positiveInfinity, zero)
      check(minusOne, positiveInfinity)(positiveInfinity, negativeInfinity, negativeInfinity, zero)
      check(positiveInfinity, zero)(positiveInfinity, positiveInfinity, nan, positiveInfinity)
      check(zero, positiveInfinity)(positiveInfinity, negativeInfinity, nan, zero)
      check(positiveInfinity, positiveInfinity)(positiveInfinity, nan, positiveInfinity, nan)
      check(positiveInfinity, negativeInfinity)(nan, positiveInfinity, negativeInfinity, nan)
      check(positiveInfinity, 0x6C7FFFFFFFFFFFFFL)(positiveInfinity, positiveInfinity, nan, positiveInfinity) // non-canonical zero
      forAll(genNonFiniteBits.filter(x => (x & nan) != nan), Gen.oneOf(genFiniteBits, arbitrary[Long].filter(isFinite)), minSuccessful(10000)) { (x, y) =>
        val infinity = x & negativeInfinity
        val signed = (x ^ y) & 0x8000000000000000L | positiveInfinity
        val product =
          if (Decimal64.fromUnderlying(y).toBigDecimal.signum == 0) nan
          else signed
        check(x, y)(infinity, infinity, product, signed)
        check(y, x)(infinity, infinity ^ 0x8000000000000000L, product, zero)
      }
      forAll(genNonFiniteBits, Gen.oneOf(genFiniteBits, genNonFiniteBits), minSuccessful(1000)) { (x, y) =>
        check(x | nan, y)(nan, nan, nan, nan)
        check(y, x | nan)(nan, nan, nan, nan)
      }
    }
  }

  private def check(actual: Decimal64, expected: BigDecimal): Unit =
    Decimal64.toUnderlying(actual) shouldBe Decimal64.toUnderlying(Decimal64.fromBigDecimal(expected).canonize())

  private def isFinite(bits: Long): Boolean = (bits & positiveInfinity) != positiveInfinity

  private def toBits(sign: Long, significand: Long, scale: Int): Long = {
    val exponent = 398L - scale
    if (significand < (1L << 53)) sign | (exponent << 53) | significand
    else sign | 0x6000000000000000L | (exponent << 51) | (significand - (1L << 53))
  }
}
