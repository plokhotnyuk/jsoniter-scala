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
import java.math.{BigDecimal, BigInteger}
import org.scalacheck.Arbitrary.arbitrary
import org.scalacheck.Gen
import org.scalatestplus.scalacheck.ScalaCheckPropertyChecks

class Decimal64Spec extends BenchmarkSpecBase with ScalaCheckPropertyChecks {
  private val maxSignificand = 9999999999999999L
  private val positiveInfinity = 0x7800000000000000L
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
  private val genNonFiniteBits: Gen[Long] = arbitrary[Long].map(_ | positiveInfinity)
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
        intercept[IllegalArgumentException](Decimal64.fromUnderlying(x).toBigDecimal)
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
        } else intercept[ArithmeticException](Decimal64.fromBigDecimalExact(x))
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
    "not change non-finite values on canonization" in {
      forAll(genNonFiniteBits, minSuccessful(10000)) { x =>
        Decimal64.toUnderlying(Decimal64.fromUnderlying(x).canonize()) shouldBe x
      }
    }
  }

  private def isFinite(bits: Long): Boolean = (bits & positiveInfinity) != positiveInfinity

  private def toBits(sign: Long, significand: Long, scale: Int): Long = {
    val exponent = 398L - scale
    if (significand < (1L << 53)) sign | (exponent << 53) | significand
    else sign | 0x6000000000000000L | (exponent << 51) | (significand - (1L << 53))
  }
}
