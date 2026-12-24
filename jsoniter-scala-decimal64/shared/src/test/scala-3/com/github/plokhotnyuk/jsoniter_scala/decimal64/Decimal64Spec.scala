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

import com.github.plokhotnyuk.jsoniter_scala.core._
import java.math.{BigDecimal, BigInteger, MathContext, RoundingMode}
import org.scalacheck.Arbitrary.arbitrary
import org.scalacheck.Gen
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import org.scalatestplus.scalacheck.ScalaCheckPropertyChecks

class Decimal64Spec extends AnyWordSpec with Matchers with ScalaCheckPropertyChecks {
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
  private val genNonCanonicalSignificand: Gen[Long] = // is treated as zero
    Gen.oneOf(Gen.const(maxSignificand + 1L), Gen.const((1L << 53) + (1L << 51) - 1L), Gen.choose(maxSignificand + 1L, (1L << 53) + (1L << 51) - 1L))
  private val genScale: Gen[Int] = // including minimal and maximal scales of finite values
    Gen.oneOf(Gen.choose(-369, 398), Gen.choose(-369, -350), Gen.choose(380, 398))
  private val genFiniteBits: Gen[Long] = for {
    sign <- Gen.oneOf(0L, 0x8000000000000000L)
    significand <- Gen.frequency((18, genSignificand), (1, Gen.const(0L)), (1, genNonCanonicalSignificand))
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
    m1 <- Gen.frequency((19, genOperandSignificand), (1, genNonCanonicalSignificand))
    m2 <- Gen.frequency((17, genOperandSignificand), (1, genNonCanonicalSignificand), (2, Gen.choose(-2L, 2L).map(d => Math.max(0L, Math.min(m1 + d, maxSignificand)))))
    scale1 <- genScale
    scale2 <- Gen.oneOf(genScale, // including close scales, and near to limits for sums, products, and quotients
      Gen.oneOf(scale1, 398 - scale1, scale1 - 398, -369 - scale1, scale1 + 369)
        .flatMap(s => Gen.choose(s - 36, s + 36)).map(s => Math.max(-369, Math.min(s, 398))))
  } yield (toBits(s1, m1, scale1), toBits(s2, m2, scale2))
  private val genDouble: Gen[Double] = Gen.oneOf(
    Gen.zip(Gen.choose(0L, 0xFFFFFFFFFFFFFL), Gen.choose(890L, 1156L)).map { case (m, e) => java.lang.Double.longBitsToDouble(e << 52 | m) },
    Gen.zip(genOperandSignificand, Gen.choose(-40, 40)).map { case (m, e) => s"${m}e$e".toDouble },
    Gen.zip(Gen.choose(1L, 1L << 53), Gen.choose(0, 80)).map { case (m, n) => m.toDouble / Math.pow(2.0, n) }, // exact ties too
    Gen.zip(Gen.choose(1L, 1L << 20), Gen.choose(0, 60)).map { case (m, n) => m.toDouble / Math.pow(2.0, n) })
  private val genLong: Gen[Long] = for { // including limits, values near to powers of 10 and 2, and near to ties
    x <- Gen.oneOf(arbitrary[Long], Gen.oneOf(Long.MinValue, Long.MaxValue, Int.MinValue.toLong, Int.MaxValue.toLong, 1L << 53),
      Gen.choose(0, 18).map(BigInteger.TEN.pow(_).longValue),
      Gen.zip(Gen.choose(100000000000000L, 922337203685476L), Gen.choose(0, 3)).map { case (m, n) => (m * 10 + 5) * BigInteger.TEN.pow(n).longValue })
    delta <- Gen.choose(-2L, 2L)
    isNeg <- arbitrary[Boolean]
  } yield if (isNeg) -x - delta else x + delta
  private val genNearTie: Gen[BigInt] = for { // halfway between adjacent 16-digit significands or next to it
    significand <- Gen.choose(1000000000000000L, maxSignificand)
    digits <- Gen.frequency((3, Gen.choose(1, 24)), (1, Gen.choose(25, 1100)))
    delta <- Gen.choose(-1, 1)
  } yield (BigInt(significand) * 10 + 5) * BigInt(10).pow(digits - 1) + delta
  private val genBigDecimal: Gen[BigDecimal] = for {
    digits <- Gen.frequency((19, Gen.choose(1, 40)), (1, Gen.choose(41, 1100)))
    pow10 = BigInt(10).pow(digits)
    x <- Gen.oneOf(Gen.choose(BigInt(0), pow10), Gen.choose(-6, 6).map(pow10 + _), Gen.choose(-6, 6).map(pow10 / 2 + _),
      genNearTie)
    precision = x.toString.length
    scale <- Gen.oneOf(Gen.choose(-30, 30), Gen.choose(precision - 400, precision + 400), Gen.choose(-400, -330), Gen.choose(370, 450), Gen.choose(-1000, 1000))
    isNeg <- arbitrary[Boolean]
  } yield new BigDecimal((if (isNeg) -x else x).bigInteger, scale)

  "Decimal64" should {
    "convert from and to underlying bits" in {
      forAll(arbitrary[Long], minSuccessful(10000)) { x =>
        val d = Decimal64.fromUnderlying(x)
        Decimal64.toUnderlying(d) shouldBe x
        Decimal64.toUnderlying(d.abs) shouldBe (x & 0x7FFFFFFFFFFFFFFFL)
        Decimal64.toUnderlying(-d) shouldBe (x ^ 0x8000000000000000L)
        d.isNaN shouldBe (x & nan) == nan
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
        val d = Decimal64.fromUnderlying(bits)
        d.toBigDecimal shouldBe x
        d.unscaledValue shouldBe x.unscaledValue.longValue
        d.scale shouldBe scale
        Decimal64.toUnderlying(Decimal64.fromUnscaled(d.unscaledValue, scale)) shouldBe bits
        Decimal64.toUnderlying(Decimal64.fromUnscaledExact(d.unscaledValue, scale)) shouldBe bits
        Decimal64.toUnderlying(Decimal64.fromBigDecimal(x)) shouldBe bits
        Decimal64.toUnderlying(Decimal64.fromBigDecimalExact(x)) shouldBe bits
        val digits = significand.toString
        val e = digits.length - 1 - scale
        d.toPlainString shouldBe x.toPlainString
        d.toScientificString shouldBe
          s"${if (isNeg) "-" else ""}${digits.head}${if (digits.length > 1) "." + digits.tail else ""}E${if (e < 0) "-" else "+"}${Math.abs(e)}"
        Seq(d.toPlainString, d.toScientificString).foreach { s =>
          if (scale >= 0 || s.contains('E')) Decimal64.toUnderlying(Decimal64.fromStringExact(s)) shouldBe bits
          else Decimal64.toUnderlying(Decimal64.fromStringExact(s).canonize) shouldBe Decimal64.toUnderlying(d.canonize)
        }
      }
    }
    "convert to BigDecimal in the same way as jsoniter-scala does" in {
      forAll(Gen.oneOf(genFiniteBits, arbitrary[Long].filter(isFinite)), minSuccessful(10000)) { x =>
        val d = Decimal64.fromUnderlying(x)
        val expected = new BigDecimal(writeToString(x)(bitsCodec))
        d.toBigDecimal shouldBe expected
        d.unscaledValue shouldBe expected.unscaledValue.longValue
        d.scale shouldBe expected.scale
        d.isFinite shouldBe true
        d.isNaN shouldBe false
        d.toPlainString shouldBe expected.toPlainString
        new BigDecimal(d.toScientificString) shouldBe expected
        d.isZero shouldBe expected.signum == 0
        d.signum shouldBe expected.signum
      }
    }
    "throw an exception on conversion of non-finite values to BigDecimal" in {
      forAll(genNonFiniteBits, minSuccessful(10000)) { x =>
        val d = Decimal64.fromUnderlying(x)
        intercept[IllegalArgumentException](d.toBigDecimal).getStackTrace shouldBe empty
        intercept[IllegalArgumentException](d.unscaledValue).getStackTrace shouldBe empty
        intercept[IllegalArgumentException](d.scale).getStackTrace shouldBe empty
        d.isFinite shouldBe false
        d.isNaN shouldBe (x & nan) == nan
        d.isZero shouldBe false
        val s =
          if ((x & nan) == nan) "NaN"
          else if (x < 0L) "-Infinity"
          else "Infinity"
        d.toPlainString shouldBe s
        d.toScientificString shouldBe s
        Decimal64.toUnderlying(Decimal64.fromString(s)) shouldBe Decimal64.toUnderlying(d.canonize)
        Decimal64.toUnderlying(Decimal64.fromStringExact(s)) shouldBe Decimal64.toUnderlying(d.canonize)
        d.signum shouldBe {
          if ((x & nan) == nan) 0
          else if (x < 0L) -1
          else 1
        }
      }
    }
    "convert from BigDecimal in the same way as jsoniter-scala does" in {
      forAll(genBigDecimal, minSuccessful(10000)) { x =>
        val bits = readFromString[Long](x.toString)(using bitsCodec)
        Decimal64.toUnderlying(Decimal64.fromBigDecimal(x)) shouldBe bits
        Seq(x.toString, x.toEngineeringString, x.toPlainString, s"000${x.abs.toPlainString}", s"${x.unscaledValue}.E${-x.scale}", s"${x.unscaledValue}e${-x.scale}").foreach { s =>
          val expected = Decimal64.fromBigDecimal(new BigDecimal(s))
          var actual = Decimal64.fromString(s)
          if (x.signum == 0) actual = actual.abs
          Decimal64.toUnderlying(actual) shouldBe Decimal64.toUnderlying(expected)
        }
      }
    }
    "convert from BigDecimal exactly or throw an exception" in {
      forAll(genBigDecimal, minSuccessful(10000)) { x =>
        val d = Decimal64.fromBigDecimal(x)
        if (isFinite(Decimal64.toUnderlying(d)) && d.toBigDecimal.compareTo(x) == 0) {
          Decimal64.toUnderlying(Decimal64.fromBigDecimalExact(x)) shouldBe Decimal64.toUnderlying(d)
          Decimal64.toUnderlying(Decimal64.fromStringExact(x.toString)) shouldBe Decimal64.toUnderlying(d)
        } else {
          intercept[ArithmeticException](Decimal64.fromBigDecimalExact(x)).getStackTrace shouldBe empty
          intercept[ArithmeticException](Decimal64.fromStringExact(x.toString)).getStackTrace shouldBe empty
        }
      }
      Seq("", "+", "-", ".", "-.", "e1", ".e1", "1e", "1e+", "1e-", "1e1.", "1e1e1", "1.2.3", "--1", "+-1", " 1", "1 ", "1_0", "0x1", "1f", "1/", "1:",
        "nan", "-NaN", "+NaN", "NaN ", "infinity", "Inf", "--Infinity", "Infinity1", "1Infinity", "\u0661",
        "1234567890123456789x", "123456789012345678.1.2", "1234567890123456789.1.2", "12345678901234567890e", "12345678901234567890e+", "123456789012345678/",
        "123456789012345678:", "1234567890123456789/", "1234567890123456789:", "1234567890123456789 ", "1234567890123456789e1x").foreach { s =>
        intercept[NumberFormatException](Decimal64.fromString(s)).getStackTrace shouldBe empty
        intercept[NumberFormatException](Decimal64.fromStringExact(s)).getStackTrace shouldBe empty
      }
      Seq(("+1", toBits(0L, 1L, 0)), ("-0.00", toBits(0x8000000000000000L, 0L, 2)), ("-0." + "0" * 30, toBits(0x8000000000000000L, 0L, 30)), (".5", toBits(0L, 5L, 1)), ("5.", toBits(0L, 5L, 0)),
        ("9007199254740991", toBits(0L, 9007199254740991L, 0)), ("-9007199254740.993", toBits(0x8000000000000000L, 9007199254740993L, 3)),
        ("9999999999999999", toBits(0L, 9999999999999999L, 0)), ("123456789.", toBits(0L, 123456789L, 0)), ("000000000000000000001.0", toBits(0L, 10L, 1)),
        ("+Infinity", positiveInfinity), ("1e99999999999999999999", positiveInfinity), ("-1e-99999999999999999999", toBits(0x8000000000000000L, 0L, 398)),
        ("0e99999999999999999999", toBits(0L, 0L, -369)), ("0." + "0" * 500 + "1e501", toBits(0L, 1L, 0)), ("1" + "0" * 500 + "e-500", toBits(0L, 1000000000000000L, 15)))
        .foreach { case (s, bits) => Decimal64.toUnderlying(Decimal64.fromString(s)) shouldBe bits }
    }
    "convert from Int exactly" in {
      forAll(Gen.oneOf(arbitrary[Int], Gen.oneOf(0, Int.MinValue, Int.MaxValue)), minSuccessful(10000)) { x =>
        val d = Decimal64.fromInt(x)
        Decimal64.toUnderlying(d) shouldBe Decimal64.toUnderlying(Decimal64.fromBigDecimalExact(BigDecimal.valueOf(x)))
        d.toInt shouldBe x
      }
    }
    "convert from Long and an optional scale using all rounding modes, or exactly, or throw an exception" in {
      forAll(genLong, minSuccessful(100000)) { x =>
        val expected = BigDecimal.valueOf(x)
        val d = Decimal64.fromLong(x)
        Decimal64.toUnderlying(d) shouldBe Decimal64.toUnderlying(Decimal64.fromBigDecimal(expected))
        if (d.toBigDecimal.compareTo(expected) == 0) {
          Decimal64.toUnderlying(Decimal64.fromLongExact(x)) shouldBe Decimal64.toUnderlying(d)
          d.toLong shouldBe x
        } else intercept[ArithmeticException](Decimal64.fromLongExact(x)).getStackTrace shouldBe empty
      }
      forAll(Gen.oneOf(genLong, genOperandSignificand, genOperandSignificand.map(-_)),
        Gen.oneOf(genScale, Gen.choose(-400, -360), Gen.choose(390, 430), Gen.oneOf(Int.MinValue, Int.MinValue + 398, Int.MaxValue), arbitrary[Int]),
        minSuccessful(100000)) { (x, scale) =>
        val expected = BigDecimal.valueOf(x, scale)
        val d = Decimal64.fromUnscaled(x, scale)
        Decimal64.toUnderlying(d) shouldBe Decimal64.toUnderlying(Decimal64.fromBigDecimal(expected))
        if (isFinite(Decimal64.toUnderlying(d)) && d.toBigDecimal.compareTo(expected) == 0) {
          Decimal64.toUnderlying(Decimal64.fromUnscaledExact(x, scale)) shouldBe Decimal64.toUnderlying(d)
        } else intercept[ArithmeticException](Decimal64.fromUnscaledExact(x, scale)).getStackTrace shouldBe empty
      }
      forAll(Gen.oneOf(genLong, genOperandSignificand, genOperandSignificand.map(-_)),
        Gen.oneOf(Gen.const(0), genScale, Gen.choose(-400, -360), Gen.choose(390, 430)), minSuccessful(100000)) { (x, scale) =>
        val exact = BigDecimal.valueOf(x, scale)
        RoundingMode.values.foreach { mode =>
          if (mode != RoundingMode.UNNECESSARY) {
            var expected = exact // `BigDecimal.round` isn't used because it can lose a digit with Scala.js and Scala Native
            if (expected.precision > 16) expected = exact.setScale(scale + 16 - exact.precision, mode)
            if (expected.precision > 16) expected = expected.setScale(expected.scale - 1) // rounded up to 10^16
            if (expected.scale > 398) expected = exact.setScale(398, mode)
            var bits = Decimal64.toUnderlying(Decimal64.fromBigDecimalExact(BigDecimal.ZERO.setScale(398)))
            if (expected.signum != 0 || x == 0L) bits = Decimal64.toUnderlying(Decimal64.fromBigDecimal(expected))
            else if (x < 0L) bits |= 0x8000000000000000L // underflow keeps the sign
            Decimal64.toUnderlying(Decimal64.fromUnscaled(x, scale, mode)) shouldBe bits
            if (scale == 0) Decimal64.toUnderlying(Decimal64.fromLong(x, mode)) shouldBe bits
          }
        }
      }
      Decimal64.toUnderlying(Decimal64.fromUnscaled(Long.MinValue, Int.MaxValue, RoundingMode.UP)) shouldBe toBits(0x8000000000000000L, 1L, 398)
      Decimal64.toUnderlying(Decimal64.fromUnscaled(Long.MinValue, Int.MaxValue, RoundingMode.CEILING)) shouldBe toBits(0x8000000000000000L, 0L, 398)
      Decimal64.toUnderlying(Decimal64.fromUnscaled(Long.MinValue, 417, RoundingMode.DOWN)) shouldBe toBits(0x8000000000000000L, 0L, 398)
    }
    "convert to Int and Long in the same way as Double does" in {
      def check(x: Long): Unit = {
        val d = Decimal64.fromUnderlying(x)
        val expected = BigInt(d.toBigDecimal.toBigInteger)
        d.toInt shouldBe expected.max(Int.MinValue).min(Int.MaxValue).toInt
        d.toLong shouldBe expected.max(Long.MinValue).min(Long.MaxValue).toLong
        val isInteger = d.toBigDecimal.compareTo(new BigDecimal(expected.bigInteger)) == 0
        if (isInteger && expected.isValidInt) d.toIntExact shouldBe expected.toInt
        else intercept[ArithmeticException](d.toIntExact).getStackTrace shouldBe empty
        if (isInteger && expected.isValidLong) d.toLongExact shouldBe expected.toLong
        else intercept[ArithmeticException](d.toLongExact).getStackTrace shouldBe empty
      }

      forAll(Gen.oneOf(genFiniteBits, arbitrary[Long].filter(isFinite)), minSuccessful(10000))(check)
      forAll(genOperandSignificand, Gen.choose(-20, 24), arbitrary[Boolean], minSuccessful(100000)) { (significand, scale, isNeg) =>
        check(toBits(if (isNeg) 0x8000000000000000L else 0L, significand, scale))
      }
      forAll(genLong, minSuccessful(10000))(x => check(Decimal64.toUnderlying(Decimal64.fromLong(x)))) // including overflows by rounding
      forAll(genNonFiniteBits, minSuccessful(10000)) { x =>
        val d = Decimal64.fromUnderlying(x)
        val expected =
          if ((x & nan) == nan) Double.NaN
          else if (x < 0L) Double.NegativeInfinity
          else Double.PositiveInfinity
        d.toInt shouldBe expected.toInt
        d.toLong shouldBe expected.toLong
        intercept[ArithmeticException](d.toIntExact).getStackTrace shouldBe empty
        intercept[ArithmeticException](d.toLongExact).getStackTrace shouldBe empty
      }
      for { // integers with fractional zeros, including limits, and with the least fractions
        x <- Seq(0L, 1L, -1L, Int.MaxValue.toLong, Int.MinValue.toLong, Int.MaxValue + 1L, Int.MinValue - 1L, (1L << 53) - 1L, 1L << 53, maxSignificand)
        scale <- 0 to 16
      } {
        val m = BigInteger.valueOf(x).multiply(BigInteger.TEN.pow(scale))
        if (m.abs.compareTo(BigInteger.valueOf(maxSignificand)) <= 0) {
          check(Decimal64.toUnderlying(Decimal64.fromUnscaledExact(m.longValue, scale)))
          if (m.abs.longValue < maxSignificand) check(Decimal64.toUnderlying(Decimal64.fromUnscaledExact(m.longValue + 1L, scale)))
        }
      }
      check(toBits(0L, 9223372036854775L, -3))
      check(toBits(0x8000000000000000L, 9223372036854776L, -3))
    }
    "convert from Double with rounding half to even and canonization of results" in {
      def exact(x: Double): BigDecimal = { // doesn't depend on `new BigDecimal(x)` that is used by the implementation
        val bits = java.lang.Double.doubleToRawLongBits(x)
        val e = (bits >>> 52).toInt & 0x7FF
        val m = BigInteger.valueOf((if (e == 0) 0L else 1L << 52) | bits & 0xFFFFFFFFFFFFFL)
        val s = Math.max(e, 1) - 1075
        val r =
          if (s >= 0) new BigDecimal(m.shiftLeft(s))
          else new BigDecimal(m.multiply(BigInteger.valueOf(5L).pow(-s)), -s)
        if (bits < 0L) r.negate else r
      }

      def checkDouble(x: Double): Unit = {
        check(Decimal64.fromDouble(x), exact(x))
        check(Decimal64.fromDouble(-x), exact(-x))
      }

      forAll(Gen.oneOf(genDouble, arbitrary[Long].map(x => java.lang.Double.longBitsToDouble(x)).filter(x => Math.abs(x) <= Double.MaxValue)),
        minSuccessful(100000))(checkDouble)
      (-330 to 308).foreach { n => // near to powers of 10
        val bits = java.lang.Double.doubleToRawLongBits(s"1e$n".toDouble)
        (Math.max(bits - 3L, 0L) to bits + 3L).foreach(x => checkDouble(java.lang.Double.longBitsToDouble(x)))
      }
      Seq(0.0, 0.1, 0.3, 0.5, 1.0, 1e16, 9007199254740991.0, 9007199254740992.0, 9007199254740994.0, 9.007199254740992e+30, Double.MinPositiveValue, Double.MaxValue).foreach(checkDouble)
      Decimal64.fromDouble(0.1).toBigDecimal shouldBe new BigDecimal("0.1")
      Decimal64.toUnderlying(Decimal64.fromDouble(Double.NaN)) shouldBe nan
      Decimal64.toUnderlying(Decimal64.fromDouble(Double.PositiveInfinity)) shouldBe positiveInfinity
      Decimal64.toUnderlying(Decimal64.fromDouble(Double.NegativeInfinity)) shouldBe 0xF800000000000000L
    }
    "convert to Double with rounding half to even" in {
      def bits(x: Double): Long = java.lang.Double.doubleToRawLongBits(x)

      def checkBits(x: Long): Unit = {
        val m = Decimal64.fromUnderlying(x & 0x7FFFFFFFFFFFFFFFL).toBigDecimal
        val expected = java.lang.Double.parseDouble(s"${m.unscaledValue}e${-m.scale}")
        bits(Decimal64.fromUnderlying(x).toDouble) shouldBe bits(if (x < 0L) -expected else expected)
      }

      forAll(Gen.oneOf(genFiniteBits, arbitrary[Long].filter(isFinite)), minSuccessful(10000))(checkBits)
      forAll(genOperandSignificand, Gen.choose(-70, 70), arbitrary[Boolean], minSuccessful(100000)) { (significand, scale, isNeg) =>
        checkBits(toBits(if (isNeg) 0x8000000000000000L else 0L, significand, scale))
      }
      forAll(Gen.choose(1L << 53, maxSignificand), Gen.choose(-30, 30), minSuccessful(10000)) { (significand, scale) =>
        checkBits(toBits(0L, significand, scale))
      }
      // The most close values to halfway between adjacent doubles, but not equal to it: the difference is less than 2^-46 of the last place
      Seq((5917471504240083L, 63), (3372948296445563L, 54), (2466117547186101L, 52), (7130235683793221L, 50), (475603213226859L, 41),
        (9225816442749653L, 40), (5497935665131539L, 33), (2492395165176021L, 24), (7190320996344367L, -26), (2651576518443653L, -44),
        (4285935458457607L, -45), (6407277910970479L, -50), (7793560217139653L, -51), (4423291694721855L, -55), (884658338944371L, -56),
        (2160611446231911L, -58)).foreach { case (significand, scale) =>
        checkBits(toBits(0L, significand, scale))
        checkBits(toBits(0x8000000000000000L, significand, scale))
      }
      forAll(genDouble, minSuccessful(10000)) { x => // numbers that have up to 15 digits are restored
        val y = new BigDecimal(x).round(new MathContext(15)).toString.toDouble
        Decimal64.fromDouble(y).toDouble shouldBe y
      }
      forAll(genNonFiniteBits, minSuccessful(1000)) { x =>
        val actual = Decimal64.fromUnderlying(x).toDouble
        if ((x & nan) == nan) actual.isNaN shouldBe true
        else actual shouldBe (if (x < 0L) Double.NegativeInfinity else Double.PositiveInfinity)
      }
    }
    "canonize finite values by removing of trailing zeros" in {
      forAll(Gen.oneOf(genFiniteBits, arbitrary[Long].filter(isFinite)), minSuccessful(10000)) { x =>
        val expected = Decimal64.fromUnderlying(x).toBigDecimal
        val d = Decimal64.fromUnderlying(x).canonize
        val actual = d.toBigDecimal
        actual.compareTo(expected) shouldBe 0
        if (expected.signum == 0) Decimal64.toUnderlying(d) shouldBe toBits(0L, 0L, 0)
        else actual.scale shouldBe Math.max(expected.stripTrailingZeros.scale, -369)
        Decimal64.toUnderlying(d.canonize) shouldBe Decimal64.toUnderlying(d)
      }
      Seq((Decimal64.MinusOne, -1), (Decimal64.Zero, 0), (Decimal64.One, 1), (Decimal64.Ten, 10), (Decimal64.Hundred, 100)).foreach { case (d, x) =>
        Decimal64.toUnderlying(d) shouldBe Decimal64.toUnderlying(Decimal64.fromInt(x).canonize)
      }
    }
    "canonize non-finite values by clearing of payloads" in {
      forAll(genNonFiniteBits, minSuccessful(10000)) { x =>
        Decimal64.toUnderlying(Decimal64.fromUnderlying(x).canonize) shouldBe {
          if ((x & nan) == nan) nan
          else x & 0xF800000000000000L
        }
      }
      Seq((Decimal64.PositiveInfinity, Double.PositiveInfinity), (Decimal64.NegativeInfinity, Double.NegativeInfinity), (Decimal64.NaN, Double.NaN)).foreach { case (d, x) =>
        Decimal64.toUnderlying(d) shouldBe Decimal64.toUnderlying(Decimal64.fromDouble(x).canonize)
      }
    }
    "add and subtract with rounding half to even and canonization of results" in {
      forAll(genFinitePair, minSuccessful(100000)) { case (x, y) =>
        val (a, b) = (Decimal64.fromUnderlying(x), Decimal64.fromUnderlying(y))
        check(a + b, a.toBigDecimal.add(b.toBigDecimal))
        check(a - b, a.toBigDecimal.subtract(b.toBigDecimal))
        check(a - a, BigDecimal.ZERO)
        a.abs.toBigDecimal shouldBe a.toBigDecimal.abs
        (-a).toBigDecimal shouldBe a.toBigDecimal.negate
      }
    }
    "multiply with rounding half to even and canonization of results" in {
      forAll(genFinitePair, minSuccessful(100000)) { case (x, y) =>
        val (a, b) = (Decimal64.fromUnderlying(x), Decimal64.fromUnderlying(y))
        check(a * b, a.toBigDecimal.multiply(b.toBigDecimal))
      }
      forAll(Gen.oneOf(Gen.choose(1L, 20L), genOperandSignificand.filter(_ > 0L)), Gen.choose(15, 31), Gen.choose(-3L, 3L), minSuccessful(100000)) { (m1, n, d) =>
        val m2 = BigInteger.TEN.pow(n).divide(BigInteger.valueOf(m1)).add(BigInteger.valueOf(d)) // products are near to powers of 10
        if (m2.signum > 0 && m2.compareTo(BigInteger.valueOf(maxSignificand)) <= 0) {
          val (a, b) = (Decimal64.fromUnderlying(toBits(0L, m1, 0)), Decimal64.fromUnderlying(toBits(0L, m2.longValue, 0)))
          check(a * b, a.toBigDecimal.multiply(b.toBigDecimal))
          check(b * a, a.toBigDecimal.multiply(b.toBigDecimal))
        }
      }
      for (m <- Seq(1L, 9L, 10L, 99L, 1000000000000000L, maxSignificand); scale <- -40 to 5) { // near to the overflow limit
        val (a, b) = (Decimal64.fromUnderlying(toBits(0L, m, -369)), Decimal64.fromUnderlying(toBits(0L, 1L, scale)))
        check(a * b, a.toBigDecimal.multiply(b.toBigDecimal))
      }
    }
    "divide with rounding half to even and canonization of results" in {
      def checkQuotient(x: Long, y: Long): Unit = {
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

      checkQuotient(toBits(0x8000000000000000L, 9702122499527967L, 398), toBits(0L, 9999999999999193L, 14))
      forAll(genFinitePair, minSuccessful(100000)) { case (x, y) => checkQuotient(x, y) }
      forAll(Gen.choose(1000000000000000L, maxSignificand), Gen.oneOf(Gen.choose(1000000000000000L, maxSignificand), Gen.choose(maxSignificand - 1000L, maxSignificand)),
        Gen.choose(-1L, 1L), Gen.oneOf(0, 398), Gen.choose(0, 20), minSuccessful(100000)) { (q, m2, delta, scale1, scale2) =>
        val p = BigInteger.valueOf(q).multiply(BigInteger.TEN).add(BigInteger.valueOf(5L)).multiply(BigInteger.valueOf(m2)) // quotients are near to ties
        val m1 = p.divide(BigInteger.TEN.pow(p.toString.length - 16)).longValue + delta
        if (m1 <= maxSignificand) checkQuotient(toBits(0L, m1, scale1), toBits(0L, m2, scale2))
      }
    }
    "return exact and canonized remainders" in {
      def checkRemainder(x: Long, y: Long): Unit = {
        val (a, b) = (Decimal64.fromUnderlying(x), Decimal64.fromUnderlying(y))
        val d = b.toBigDecimal
        if (d.signum != 0) check(a % b, a.toBigDecimal.remainder(d))
        else Decimal64.toUnderlying(a % b) shouldBe nan
      }

      forAll(genFinitePair, minSuccessful(100000)) { case (x, y) => checkRemainder(x, y) }
      forAll(genOperandSignificand, genOperandSignificand, Gen.choose(-20, 100), arbitrary[Boolean], minSuccessful(100000)) { (m1, m2, de, isNeg) =>
        checkRemainder(toBits(if (isNeg) 0x8000000000000000L else 0L, m1, 0), toBits(0L, m2, de))
      }
      forAll(Gen.choose(1L, maxSignificand), Gen.choose(1L, 1000L), Gen.choose(-1L, 1L), minSuccessful(10000)) { (m2, q, delta) => // near to multiples
        val m1 = m2 / q * q + delta
        if (m1 >= 0L && m1 <= maxSignificand && m2 / q > 0L) checkRemainder(toBits(0L, m1, 0), toBits(0L, m2 / q, 0))
      }
    }
    "multiply and add with single rounding half to even and canonization of results" in {
      def checkFma(x: Long, y: Long, z: Long): Unit = {
        val (a, b, c) = (Decimal64.fromUnderlying(x), Decimal64.fromUnderlying(y), Decimal64.fromUnderlying(z))
        check(a.fma(b, c), a.toBigDecimal.multiply(b.toBigDecimal).add(c.toBigDecimal))
      }

      Seq(0L, 0x8000000000000000L).foreach { sign => // the remainder of 17 digits is greater than a half of the last digit by 1
        checkFma(toBits(sign, maxSignificand, 398), toBits(0L, maxSignificand, 10), toBits(sign, 7513147589667000L, 395))
      }
      forAll(genFinitePair, genFiniteBits, minSuccessful(100000)) { case ((x, y), z) => checkFma(x, y, z) }
      forAll(genOperandSignificand, genOperandSignificand, genOperandSignificand, Gen.choose(-40, 60), arbitrary[Boolean], minSuccessful(300000)) { (m1, m2, m3, scale, isNeg) =>
        checkFma(toBits(0L, m1, 0), toBits(0L, m2, 0), toBits(if (isNeg) 0x8000000000000000L else 0L, m3, scale - 20))
      }
      forAll(genOperandSignificand, genOperandSignificand, Gen.choose(1, 16), Gen.choose(-2L, 2L), Gen.oneOf(0, 0, 380, -180, 199), minSuccessful(300000)) { (m1, m2, digits, delta, scale) =>
        val p = BigDecimal.valueOf(m1).multiply(BigDecimal.valueOf(m2)) // near to the negated product, including ties and underflow
        val r = p.round(new MathContext(digits, RoundingMode.HALF_EVEN))
        val m3 = r.unscaledValue.longValue + delta
        val scale3 = r.scale + scale
        if (m3 >= 0L && m3 <= maxSignificand && scale3 >= -369 && scale3 <= 398) {
          checkFma(toBits(0L, m1, scale), toBits(0L, m2, 0), toBits(0x8000000000000000L, m3, scale3))
          checkFma(toBits(0L, m1, scale), toBits(0L, m2, 0), toBits(0L, m3, scale3))
        }
      }
      forAll(genFinitePair, genOperandSignificand, Gen.choose(0, 60), Gen.choose(0, 18), minSuccessful(300000)) { case ((x, y), m3, scale, delta) =>
        val (m1, m2) = (Decimal64.fromUnderlying(x).unscaledValue, Decimal64.fromUnderlying(y).unscaledValue) // sums are near to the underflow limit
        checkFma(toBits(x & 0x8000000000000000L, Math.abs(m1), 398), toBits(0L, Math.abs(m2), scale), toBits(y & 0x8000000000000000L, m3, 398 - delta))
      }
      forAll(Gen.choose(1000000000000000L, maxSignificand), Gen.choose(0, 40), Gen.choose(0, 15), Gen.choose(-1L, 1L), Gen.oneOf(0L, 0x8000000000000000L), minSuccessful(100000)) { (m, n, k, tail, sign) =>
        val pow10 = BigInteger.TEN.pow(k).longValue // ties of products that are broken by tiny values
        checkFma(toBits(0L, m | 1L, 0), toBits(0L, 5L * pow10 / 10L * 2L + 5L, 0), toBits(sign, Math.abs(tail), n))
        checkFma(toBits(0L, 5L, 1), toBits(0L, 1L, n), toBits(sign, m, 0)) // and ties of sums
        checkFma(toBits(0L, 5000000000000001L + tail, 16), toBits(0L, 1000000000000000L, 15), toBits(sign, m, 0))
      }
    }
    "round to the provided scale using all rounding modes" in {
      def checkRound(x: Long, scale: Int): Unit = {
        val d = Decimal64.fromUnderlying(x)
        val expected = d.toBigDecimal
        RoundingMode.values.foreach { mode =>
          if (mode == RoundingMode.UNNECESSARY && expected.setScale(scale, RoundingMode.DOWN).compareTo(expected) != 0) {
            intercept[ArithmeticException](d.round(scale, mode)).getStackTrace shouldBe empty
          } else check(d.round(scale, mode), expected.setScale(scale, mode))
        }
      }

      forAll(Gen.oneOf(genFiniteBits, arbitrary[Long].filter(isFinite)), Gen.choose(-420, 420), minSuccessful(10000))(checkRound)
      forAll(genOperandSignificand, Gen.choose(-20, 3), arbitrary[Boolean], minSuccessful(100000)) { (significand, scale, isNeg) =>
        checkRound(toBits(if (isNeg) 0x8000000000000000L else 0L, significand, 0), scale)
      }
      forAll(Gen.choose(0L, 99999L), Gen.choose(1, 15), Gen.choose(-1L, 1L), arbitrary[Boolean], minSuccessful(100000)) { (q, digits, delta, isNeg) =>
        val significand = BigInt(q * 10L + 5L) * BigInt(10).pow(digits - 1) + delta // ties or next to them
        if (significand.signum >= 0 && significand <= maxSignificand) {
          checkRound(toBits(if (isNeg) 0x8000000000000000L else 0L, significand.toLong, 2), 2 - digits)
        }
      }
      forAll(genFiniteBits, minSuccessful(1000)) { x =>
        val d = Decimal64.fromUnderlying(x)
        Decimal64.toUnderlying(d.round(Int.MaxValue, RoundingMode.UNNECESSARY)) shouldBe Decimal64.toUnderlying(d.canonize)
        Decimal64.toUnderlying(d.round(Int.MinValue, RoundingMode.HALF_UP)) shouldBe Decimal64.toUnderlying(Decimal64.Zero)
      }
      Decimal64.toUnderlying(Decimal64.MinusOne.round(Int.MinValue, RoundingMode.UP)) shouldBe 0xF800000000000000L
      intercept[NullPointerException](Decimal64.fromString("1.9").round(0, null))
      intercept[NullPointerException](Decimal64.fromString("9999999999999999").round(-1, null))
      intercept[NullPointerException](Decimal64.fromString("1.9").round(-400, null))
      intercept[NullPointerException](Decimal64.fromUnscaled(1999L, 400, null))
      intercept[NullPointerException](Decimal64.fromLong(999999999999999999L, null))
      forAll(genNonFiniteBits, minSuccessful(1000)) { x =>
        val d = Decimal64.fromUnderlying(x)
        Decimal64.toUnderlying(d.round(0, RoundingMode.UNNECESSARY)) shouldBe Decimal64.toUnderlying(d.canonize)
      }
    }
    "compare numeric values" in {
      def check(x: Long, y: Long, expected: Int): Unit = {
        val (a, b) = (Decimal64.fromUnderlying(x), Decimal64.fromUnderlying(y))
        Integer.signum(a.compareTo(b)) shouldBe expected
        Integer.signum(summon[Ordering[Decimal64]].compare(a, b)) shouldBe expected
        (a < b) shouldBe expected < 0
        (a <= b) shouldBe expected <= 0
        (a > b) shouldBe expected > 0
        (a >= b) shouldBe expected >= 0
        Decimal64.===(a)(b) shouldBe expected == 0 // to not use operators of ScalaTest
        Decimal64.!==(a)(b) shouldBe expected != 0
        (a.canonize == b.canonize) shouldBe expected == 0
        val (least, greatest) =
          if (expected < 0) (a.canonize, b.canonize)
          else (b.canonize, a.canonize)
        Decimal64.toUnderlying(a.min(b)) shouldBe Decimal64.toUnderlying(least)
        Decimal64.toUnderlying(a.max(b)) shouldBe Decimal64.toUnderlying(greatest)
        Decimal64.toUnderlying(a.clamp(b, b)) shouldBe Decimal64.toUnderlying(b.canonize)
        Decimal64.toUnderlying(a.clamp(Decimal64.NegativeInfinity, b)) shouldBe Decimal64.toUnderlying(least)
        Decimal64.toUnderlying(a.clamp(b, Decimal64.PositiveInfinity)) shouldBe Decimal64.toUnderlying(greatest)
        if (expected > 0) intercept[IllegalArgumentException](b.clamp(a, b)).getStackTrace shouldBe empty
        else Decimal64.toUnderlying(b.clamp(a, b)) shouldBe Decimal64.toUnderlying(b.canonize)
      }

      forAll(genFinitePair, minSuccessful(100000)) { case (x, y) =>
        val (a, b) = (Decimal64.fromUnderlying(x), Decimal64.fromUnderlying(y))
        val expected = a.toBigDecimal.compareTo(b.toBigDecimal)
        check(x, y, expected)
        check(y, x, -expected)
        check(x, Decimal64.toUnderlying(a.canonize), 0)
      }
      val genNearBits = Gen.zip(Gen.oneOf(0L, 0x8000000000000000L), Gen.frequency((19, genOperandSignificand), (1, genNonCanonicalSignificand)), Gen.choose(-10, 10))
        .map { case (sign, significand, scale) => toBits(sign, significand, scale) }
      forAll(Gen.oneOf(Gen.listOfN(3, genFiniteBits), Gen.listOfN(3, genNearBits)), minSuccessful(100000)) { xs =>
        val sorted = xs.map(Decimal64.fromUnderlying).sortWith((a, b) => a.toBigDecimal.compareTo(b.toBigDecimal) < 0)
        val least = sorted(0)
        val middle = sorted(1)
        val greatest = sorted(2)
        val expected = Decimal64.toUnderlying(middle.canonize)
        Decimal64.toUnderlying(middle.clamp(least, greatest)) shouldBe expected
        Decimal64.toUnderlying(least.clamp(middle, greatest)) shouldBe expected
        Decimal64.toUnderlying(greatest.clamp(least, middle)) shouldBe expected
        if (least.toBigDecimal.compareTo(greatest.toBigDecimal) != 0) {
          intercept[IllegalArgumentException](middle.clamp(greatest, least)).getStackTrace shouldBe empty
        }
      }
      forAll(Gen.oneOf(genFiniteBits, arbitrary[Long].filter(isFinite)), minSuccessful(10000)) { x =>
        check(x, positiveInfinity, -1)
        check(positiveInfinity, x, 1)
        check(x, 0xF800000000000000L, 1)
        check(0xF800000000000000L, x, -1)
      }
      Seq(nan, positiveInfinity, toBits(0L, 1L, -1), toBits(0L, 9L, 0), toBits(0x8000000000000000L, 5L, 1), 0xF800000000000000L)
        .map(Decimal64.fromUnderlying).sorted.map(Decimal64.toUnderlying) shouldBe
        Seq(0xF800000000000000L, toBits(0x8000000000000000L, 5L, 1), toBits(0L, 9L, 0), toBits(0L, 1L, -1), positiveInfinity, nan)
      check(positiveInfinity, positiveInfinity, 0)
      check(positiveInfinity, 0xF800000000000000L, 1)
      check(0xF800000000000000L, positiveInfinity, -1)
      check(0xF800000000000000L, 0xF800000000000000L, 0)
      Decimal64.toUnderlying(Decimal64.NaN.clamp(Decimal64.Ten, Decimal64.One)) shouldBe nan // NaN has priority over the illegal range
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
          Seq(a.min(b), a.max(b), a.clamp(b, b), b.clamp(a, b), b.clamp(b, a)).foreach(z => Decimal64.toUnderlying(z) shouldBe nan)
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
      def remainder(x: Long, y: Long): Long = Decimal64.toUnderlying(Decimal64.fromUnderlying(x) % Decimal64.fromUnderlying(y))

      def fma(x: Long, y: Long, z: Long): Long =
        Decimal64.toUnderlying(Decimal64.fromUnderlying(x).fma(Decimal64.fromUnderlying(y), Decimal64.fromUnderlying(z)))

      remainder(positiveInfinity, positiveInfinity) shouldBe nan
      remainder(zero, zero) shouldBe nan
      fma(positiveInfinity, one, negativeInfinity) shouldBe nan
      fma(positiveInfinity, minusOne, negativeInfinity) shouldBe negativeInfinity
      fma(positiveInfinity, zero, one) shouldBe nan
      fma(one, one, negativeInfinity) shouldBe negativeInfinity
      forAll(genNonFiniteBits.filter(x => (x & nan) != nan), Gen.oneOf(genFiniteBits, arbitrary[Long].filter(isFinite)), minSuccessful(10000)) { (x, y) =>
        remainder(x, y) shouldBe nan
        remainder(y, x) shouldBe Decimal64.toUnderlying(Decimal64.fromUnderlying(y).canonize)
        fma(y, y, x) shouldBe (x & negativeInfinity)
        fma(x, y, one) shouldBe Decimal64.toUnderlying(Decimal64.fromUnderlying(x) * Decimal64.fromUnderlying(y))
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
        Seq(remainder(x | nan, y), remainder(y, x | nan), fma(x | nan, y, y), fma(y, x | nan, y), fma(y, y, x | nan)).foreach(_ shouldBe nan)
      }
    }
  }

  private def check(actual: Decimal64, expected: BigDecimal): Unit =
    Decimal64.toUnderlying(actual) shouldBe toCanonizedBits(expected)

  // Rounds half to even and canonizes without using of the tested code
  private def toCanonizedBits(x: BigDecimal): Long = {
    var r = x // `BigDecimal.round` isn't used because it can lose a digit with Scala.js and Scala Native
    val maxScale = Math.min(x.scale - Math.max(x.precision - 16, 0), 398)
    if (x.scale > maxScale) r = x.setScale(maxScale, RoundingMode.HALF_EVEN)
    if (r.signum == 0) toBits(0L, 0L, 0)
    else {
      val sign = r.signum & 0x8000000000000000L
      var m = r.unscaledValue.abs.longValue // up to 10^16
      var scale = r.scale
      while (scale > -369 && m % 10L == 0L) {
        m /= 10L
        scale -= 1
      }
      while (scale < -369 && m <= maxSignificand) {
        m *= 10L
        scale += 1
      }
      if (m <= maxSignificand) toBits(sign, m, scale)
      else sign | positiveInfinity
    }
  }

  private def isFinite(bits: Long): Boolean = (bits & positiveInfinity) != positiveInfinity

  private def toBits(sign: Long, significand: Long, scale: Int): Long = {
    val exponent = 398L - scale
    if (significand < (1L << 53)) sign | (exponent << 53) | significand
    else sign | 0x6000000000000000L | (exponent << 51) | (significand - (1L << 53))
  }
}
