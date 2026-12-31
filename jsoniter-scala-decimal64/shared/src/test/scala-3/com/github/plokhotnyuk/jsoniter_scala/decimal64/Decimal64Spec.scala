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
import scala.compiletime.testing.typeCheckErrors

class Decimal64Spec extends AnyWordSpec with Matchers with ScalaCheckPropertyChecks with Decimal64LocaleChecks {
  private val maxSignificand = 9999999999999999L
  private val positiveInfinity = 0x7800000000000000L
  private val nan = 0x7C00000000000000L
  private val roundingModes: Array[RoundingMode] = RoundingMode.values
  private val powersOf10 = new Array[BigInteger](1024) // is filled on demand
  private val bigDecimalCodec: JsonValueCodec[scala.math.BigDecimal] = new JsonValueCodec[scala.math.BigDecimal] {
    override def decodeValue(in: JsonReader, default: scala.math.BigDecimal): scala.math.BigDecimal = in.readBigDecimal(default)

    override def encodeValue(x: scala.math.BigDecimal, out: JsonWriter): Unit = out.writeVal(x)

    override def nullValue: scala.math.BigDecimal = null
  }
  private val bitsCodec: JsonValueCodec[Long] = new JsonValueCodec[Long] {
    override def decodeValue(in: JsonReader, default: Long): Long = in.readDecimal64()

    override def encodeValue(x: Long, out: JsonWriter): Unit = out.writeDecimal64Val(x)

    override val nullValue: Long = 0L
  }
  private val genSignificand: Gen[Long] = for {
    zeros <- Gen.choose(0, 15)
    pow10 = powerOf10(zeros).longValue
    max = maxSignificand / pow10
    x <- Gen.oneOf(Gen.choose(1L, max), Gen.choose(1L, Math.min(max, 99L)), Gen.const(max))
  } yield x * pow10
  private val genNonCanonicalSignificand: Gen[Long] = // is treated as zero
    Gen.oneOf(Gen.const(maxSignificand + 1L), Gen.const((1L << 53) + (1L << 51) - 1L), Gen.choose(maxSignificand + 1L, (1L << 53) + (1L << 51) - 1L))
  private val genScale: Gen[Int] = // including minimal and maximal scales of finite values
    Gen.oneOf(Gen.choose(-369, 398), Gen.choose(-369, -350), Gen.choose(380, 398))
  // Nested generators are created only once because their creation for each value is slow with Scala.js and Scala Native
  private val genSign: Gen[Long] = Gen.oneOf(0L, 0x8000000000000000L)
  private val genIsDefault: Gen[Boolean] = Gen.choose(1, 30).map(_ == 30) // new arrays are filled by `0L` bits
  private val genFiniteSignificand: Gen[Long] = Gen.frequency((18, genSignificand), (1, Gen.const(0L)), (1, genNonCanonicalSignificand))
  private val genFiniteBits: Gen[Long] = for {
    sign <- genSign
    significand <- genFiniteSignificand
    scale <- genScale
    isDefault <- genIsDefault
  } yield toBitsOrDefault(isDefault, sign, significand, scale)
  private val genOperandSignificand: Gen[Long] = Gen.frequency(
    (10, genSignificand),
    (10, Gen.choose(1, 16).flatMap(n => Gen.choose(1L, powerOf10(n).longValue - 1L))), // all numbers of digits
    (3, Gen.choose(0, 53).map(1L << _)), // powers of 2 and 5 are for exact quotients and ties
    (3, Gen.choose(0, 22).map(BigInteger.valueOf(5L).pow(_).longValue)),
    (3, Gen.choose(0, 15).flatMap(n => Gen.choose(-2L, 2L).map(d => Math.max(0L, powerOf10(n).longValue + d)))),
    (1, Gen.const(0L)))
  private val genNonFiniteBits: Gen[Long] = arbitrary[Long].map(_ | positiveInfinity)
  private val genFirstSignificand: Gen[Long] = Gen.frequency((19, genOperandSignificand), (1, genNonCanonicalSignificand))
  private val genSecondSignificand: Gen[Long => Long] = Gen.frequency(
    (17, genOperandSignificand.map(m => (_: Long) => m)),
    (1, genNonCanonicalSignificand.map(m => (_: Long) => m)),
    (2, Gen.choose(-2L, 2L).map(d => (m1: Long) => Math.max(0L, Math.min(m1 + d, maxSignificand)))))
  private val genSecondScale: Gen[Int => Int] = // including close scales, and near to limits for sums, products, and quotients
    Gen.oneOf(genScale.map(s => (_: Int) => s), Gen.zip(Gen.choose(0, 4), Gen.choose(-36, 36)).map { case (kind, delta) =>
      (scale1: Int) =>
        val s = kind match {
          case 0 => scale1
          case 1 => 398 - scale1
          case 2 => scale1 - 398
          case 3 => -369 - scale1
          case _ => scale1 + 369
        }
        Math.max(-369, Math.min(s + delta, 398))
    })
  private val genFinitePair: Gen[(Long, Long)] = for {
    s1 <- genSign
    s2 <- genSign
    m1 <- genFirstSignificand
    toM2 <- genSecondSignificand
    scale1 <- genScale
    toScale2 <- genSecondScale
    isDefault1 <- genIsDefault
    isDefault2 <- genIsDefault
  } yield (toBitsOrDefault(isDefault1, s1, m1, scale1), toBitsOrDefault(isDefault2, s2, toM2(m1), toScale2(scale1)))
  private val genDouble: Gen[Double] = Gen.oneOf(
    Gen.zip(Gen.choose(0L, 0xFFFFFFFFFFFFFL), Gen.choose(890L, 1156L)).map { case (m, e) => java.lang.Double.longBitsToDouble(e << 52 | m) },
    Gen.zip(genOperandSignificand, Gen.choose(-40, 40)).map { case (m, e) => s"${m}e$e".toDouble },
    Gen.zip(Gen.choose(1L, 1L << 53), Gen.choose(0, 80)).map { case (m, n) => m.toDouble / Math.pow(2.0, n) }, // exact ties too
    Gen.zip(Gen.choose(1L, 1L << 20), Gen.choose(0, 60)).map { case (m, n) => m.toDouble / Math.pow(2.0, n) })
  private val genLong: Gen[Long] = for { // including limits, values near to powers of 10 and 2, and near to ties
    x <- Gen.oneOf(arbitrary[Long], Gen.oneOf(Long.MinValue, Long.MaxValue, Int.MinValue.toLong, Int.MaxValue.toLong, 1L << 53),
      Gen.choose(0, 18).map(powerOf10(_).longValue),
      Gen.zip(Gen.choose(100000000000000L, 922337203685476L), Gen.choose(0, 3)).map { case (m, n) => (m * 10 + 5) * powerOf10(n).longValue })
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
        val bits =
          if (isFinite(x)) toCanonizedBits(toExactBigDecimal(x))
          else if ((x & nan) == nan) nan
          else x & 0xF800000000000000L
        Decimal64.toUnderlying(d) shouldBe bits
        Decimal64.toUnderlying(d.abs) shouldBe (bits & 0x7FFFFFFFFFFFFFFFL)
        Decimal64.toUnderlying(-d) shouldBe {
          if (bits == toBits(0L, 0L, 0) || bits == nan) bits
          else bits ^ 0x8000000000000000L
        }
        Decimal64.toUnderlying(-raw(x)) shouldBe Decimal64.toUnderlying(-d)
        d.isNaN shouldBe (x & nan) == nan
      }
    }
    "store values in arrays of primitives" in {
      forAll(arbitrary[Array[Long]]) { xs =>
        (xs.map(Decimal64.fromUnderlying): Any) match {
          case ys: Array[Long] => ys shouldBe xs.map(x => Decimal64.toUnderlying(canonize(raw(x))))
          case _ => fail("expected an array of longs")
        }
      }
    }
    "convert to BigDecimal and strings without trailing zeros" in {
      forAll(genSignificand, genScale, arbitrary[Boolean], minSuccessful(10000)) { (significand, scale, isNeg) =>
        val x = BigDecimal.valueOf(if (isNeg) -significand else significand, scale)
        val bits = toBits(if (isNeg) 0x8000000000000000L else 0L, significand, scale)
        val d = raw(bits)
        val canonized = toCanonizedBits(x)
        val y = toExactBigDecimal(canonized)
        y.compareTo(x) shouldBe 0
        d.toBigDecimal shouldBe y
        d.unscaledValue shouldBe y.unscaledValue.longValue
        d.scale shouldBe y.scale
        Decimal64.toUnderlying(Decimal64.fromUnscaled(x.unscaledValue.longValue, scale)) shouldBe canonized
        Decimal64.toUnderlying(Decimal64.fromUnscaledExact(x.unscaledValue.longValue, scale)) shouldBe canonized
        Decimal64.toUnderlying(Decimal64.fromBigDecimal(x)) shouldBe canonized
        Decimal64.toUnderlying(Decimal64.fromBigDecimalExact(x)) shouldBe canonized
        val digits = y.unscaledValue.abs.toString
        val e = digits.length + ~y.scale
        d.toPlainString shouldBe y.toPlainString
        d.toScientificString shouldBe { // the same as for JSON
          if (e >= -3 && e < 7) y.toPlainString
          else s"${if (isNeg) "-" else ""}${digits.head}${if (digits.length > 1) "." + digits.tail else ""}E${if (e < 0) "-" else "+"}${Math.abs(e)}"
        }
        d.show shouldBe d.toScientificString
        Seq(d.toPlainString, d.toScientificString, d.show).foreach { s =>
          Decimal64.toUnderlying(Decimal64.fromString(s)) shouldBe canonized
          Decimal64.toUnderlying(Decimal64.fromStringExact(s)) shouldBe canonized
        }
      }
    }
    "convert to BigDecimal in the same way as jsoniter-scala does" in {
      forAll(Gen.oneOf(genFiniteBits, arbitrary[Long].filter(isFinite)), minSuccessful(10000)) { x =>
        val d = raw(x)
        var expected = toExactBigDecimal(Decimal64.toUnderlying(d))
        if (Decimal64.toUnderlying(d) == 0L) expected = BigDecimal.ZERO // is printed without the minimal exponent
        expected.compareTo(toExactBigDecimal(x)) shouldBe 0
        new BigDecimal(writeToString(x)(bitsCodec)).compareTo(expected) shouldBe 0
        d.toBigDecimal shouldBe expected
        d.unscaledValue shouldBe expected.unscaledValue.longValue
        d.scale shouldBe expected.scale
        d.isFinite shouldBe true
        d.isNaN shouldBe false
        d.toPlainString shouldBe expected.toPlainString
        new BigDecimal(d.toScientificString).compareTo(expected) shouldBe 0
        val canonized = canonize(d)
        canonized.toScientificString shouldBe writeToString(Decimal64.toUnderlying(canonized))(bitsCodec)
        d.isZero shouldBe expected.signum == 0
        d.signum shouldBe expected.signum
      }
    }
    "throw an exception on conversion of non-finite values to BigDecimal" in {
      forAll(genNonFiniteBits, minSuccessful(10000)) { x =>
        val d = raw(x)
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
        Decimal64.toUnderlying(Decimal64.fromString(s)) shouldBe Decimal64.toUnderlying(canonize(d))
        Decimal64.toUnderlying(Decimal64.fromStringExact(s)) shouldBe Decimal64.toUnderlying(canonize(d))
        d.signum shouldBe {
          if ((x & nan) == nan) 0
          else if (x < 0L) -1
          else 1
        }
      }
    }
    "convert from BigDecimal in the same way as jsoniter-scala does" in {
      forAll(genBigDecimal, minSuccessful(10000)) { x =>
        val bits = Decimal64.toUnderlying(Decimal64.fromUnderlying(readFromString[Long](x.toString)(using bitsCodec)))
        if (x.signum != 0) bits shouldBe toCanonizedBits(x)
        Decimal64.toUnderlying(Decimal64.fromBigDecimal(x)) shouldBe bits
        val expected = roundInAllModes(x, maxScale(x)) // is used as a reference in other tests, so is compared with `BigDecimal` here
        roundingModes.foreach { mode =>
          var bits = toCanonizedBits(x, if (mode == RoundingMode.UNNECESSARY) RoundingMode.DOWN else mode)
          if (mode == RoundingMode.UNNECESSARY && !(isFinite(bits) && toExactBigDecimal(bits).compareTo(x) == 0)) bits = nan
          checkBits(expected(mode.ordinal), bits)
        }
        checkAllModes(x)(Decimal64.fromBigDecimal(x, _))
        checkAllModes(x)(Decimal64.fromString(x.toString, _))
        checkAllModes(x)(Decimal64.fromString(x.toPlainString, _))
        Seq(x.toString, x.toEngineeringString, x.toPlainString, s"000${x.abs.toPlainString}", s"${x.unscaledValue}.E${-x.scale}", s"${x.unscaledValue}e${-x.scale}").foreach { s =>
          Decimal64.toUnderlying(Decimal64.fromString(s)) shouldBe toCanonizedBits(new BigDecimal(s))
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
        intercept[NumberFormatException](Decimal64.fromString(s, RoundingMode.FLOOR)).getStackTrace shouldBe empty
      }
      // a multiple of a power of 2, but not of the same power of 10
      intercept[ArithmeticException](Decimal64.fromBigDecimalExact(new BigDecimal(BigInteger.ONE.shiftLeft(200)))).getStackTrace shouldBe empty
      Seq(("+1", toBits(0L, 1L, 0)), ("-0.00", toBits(0x8000000000000000L, 0L, 2)), ("-0." + "0" * 30, toBits(0x8000000000000000L, 0L, 30)), (".5", toBits(0L, 5L, 1)), ("5.", toBits(0L, 5L, 0)),
        ("9007199254740991", toBits(0L, 9007199254740991L, 0)), ("-9007199254740.993", toBits(0x8000000000000000L, 9007199254740993L, 3)),
        ("9999999999999999", toBits(0L, 9999999999999999L, 0)), ("123456789.", toBits(0L, 123456789L, 0)), ("000000000000000000001.0", toBits(0L, 10L, 1)),
        ("+Infinity", positiveInfinity), ("1e99999999999999999999", positiveInfinity), ("-1e-99999999999999999999", toBits(0x8000000000000000L, 0L, 398)),
        ("0e99999999999999999999", toBits(0L, 0L, -369)), ("0." + "0" * 500 + "1e501", toBits(0L, 1L, 0)), ("1" + "0" * 500 + "e-500", toBits(0L, 1000000000000000L, 15)))
        .foreach { case (s, bits) => Decimal64.toUnderlying(Decimal64.fromString(s)) shouldBe Decimal64.toUnderlying(canonize(raw(bits))) }
    }
    "convert from Int exactly" in {
      forAll(Gen.oneOf(arbitrary[Int], Gen.oneOf(0, Int.MinValue, Int.MaxValue)), minSuccessful(10000)) { x =>
        val d = Decimal64.fromInt(x)
        Decimal64.toUnderlying(d) shouldBe toCanonizedBits(BigDecimal.valueOf(x))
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
      forAll(Gen.zip(Gen.oneOf(genLong, genOperandSignificand, genOperandSignificand.map(-_)),
        Gen.oneOf(genScale, Gen.choose(-400, -360), Gen.choose(390, 430), Gen.oneOf(Int.MinValue, Int.MinValue + 398, Int.MaxValue), arbitrary[Int])), minSuccessful(100000)) { case (x, scale) =>
        val expected = BigDecimal.valueOf(x, scale)
        val d = Decimal64.fromUnscaled(x, scale)
        Decimal64.toUnderlying(d) shouldBe Decimal64.toUnderlying(Decimal64.fromBigDecimal(expected))
        if (isFinite(Decimal64.toUnderlying(d)) && d.toBigDecimal.compareTo(expected) == 0) {
          Decimal64.toUnderlying(Decimal64.fromUnscaledExact(x, scale)) shouldBe Decimal64.toUnderlying(d)
        } else intercept[ArithmeticException](Decimal64.fromUnscaledExact(x, scale)).getStackTrace shouldBe empty
      }
      forAll(Gen.zip(Gen.oneOf(genLong, genOperandSignificand, genOperandSignificand.map(-_)),
        Gen.oneOf(Gen.const(0), genScale, Gen.choose(-400, -360), Gen.choose(390, 430))), minSuccessful(100000)) { case (x, scale) =>
        val exact = BigDecimal.valueOf(x, scale)
        RoundingMode.values.foreach { mode =>
          if (mode != RoundingMode.UNNECESSARY) {
            var expected = exact // `BigDecimal.round` isn't used because it can lose a digit with Scala.js and Scala Native
            if (expected.precision > 16) expected = exact.setScale(scale + 16 - exact.precision, mode)
            if (expected.precision > 16) expected = expected.setScale(expected.scale - 1) // rounded up to 10^16
            if (expected.scale > 398) expected = exact.setScale(398, mode)
            val bits = toCanonizedBits(expected)
            Decimal64.toUnderlying(Decimal64.fromUnscaled(x, scale, mode)) shouldBe bits
            if (scale == 0) Decimal64.toUnderlying(Decimal64.fromLong(x, mode)) shouldBe bits
          }
        }
      }
      Decimal64.toUnderlying(Decimal64.fromUnscaled(Long.MinValue, Int.MaxValue, RoundingMode.UP)) shouldBe toBits(0x8000000000000000L, 1L, 398)
      Decimal64.toUnderlying(Decimal64.fromUnscaled(Long.MinValue, Int.MaxValue, RoundingMode.CEILING)) shouldBe toBits(0L, 0L, 0)
      Decimal64.toUnderlying(Decimal64.fromUnscaled(Long.MinValue, 417, RoundingMode.DOWN)) shouldBe toBits(0L, 0L, 0)
    }
    "convert to Int and Long in the same way as Double does" in {
      def check(x: Long): Unit = {
        val d = raw(x)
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
      forAll(Gen.zip(genOperandSignificand, Gen.choose(-20, 24), arbitrary[Boolean]), minSuccessful(100000)) { case (significand, scale, isNeg) =>
        check(toBits(if (isNeg) 0x8000000000000000L else 0L, significand, scale))
      }
      forAll(genLong, minSuccessful(10000))(x => check(Decimal64.toUnderlying(Decimal64.fromLong(x)))) // including overflows by rounding
      forAll(genNonFiniteBits, minSuccessful(10000)) { x =>
        val d = raw(x)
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
    "convert from Double with rounding half to even by default and canonization of results" in {
      def exact(x: Double): BigDecimal = { // `new BigDecimal(x)` is wrong for `x < -2^63` on Scala.js before 1.23.0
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
        val expected = exact(x)
        check(Decimal64.fromDouble(x), expected)
        check(Decimal64.fromDouble(-x), expected.negate)
        checkAllModes(expected)(Decimal64.fromDouble(x, _))
        checkAllModes(expected.negate)(Decimal64.fromDouble(-x, _))
      }

      forAll(Gen.oneOf(genDouble, arbitrary[Long].map(x => java.lang.Double.longBitsToDouble(x)).filter(x => Math.abs(x) <= Double.MaxValue)),
        minSuccessful(100000))(checkDouble)
      (-330 to 308).foreach { n => // near to powers of 10
        val bits = java.lang.Double.doubleToRawLongBits(s"1e$n".toDouble)
        (Math.max(bits - 3L, 0L) to bits + 3L).foreach(x => checkDouble(java.lang.Double.longBitsToDouble(x)))
      }
      for (k <- 18 to 24; r <- -50L to 50L) { // products by 10^k differ from integers by `r / 2^n` only
        val n = (217706 * (k - 15) >>> 16) + 52 - k
        val pow2 = BigInteger.ONE.shiftLeft(n)
        val m = BigInteger.valueOf(5L).pow(k).modInverse(pow2).multiply(BigInteger.valueOf(r)).mod(pow2).longValue
        if (n <= 52 || m >>> 52 == 1L) checkDouble((1L << 52 | m).toDouble / Math.pow(2.0, n + k))
      }
      Seq(0.0, 0.1, 0.3, 0.5, 1.0, 1e16, 9007199254740991.0, 9007199254740992.0, 9007199254740994.0, 9.007199254740992e+30, Double.MinPositiveValue, Double.MaxValue).foreach(checkDouble)
      Decimal64.fromDouble(0.1).toBigDecimal shouldBe new BigDecimal("0.1")
      Decimal64.fromDouble(9.95).toBigDecimal shouldBe new BigDecimal("9.949999999999999")
      Decimal64.fromDoubleLiteral(9.95).toBigDecimal shouldBe new BigDecimal("9.95")
      Decimal64.fromFloat(0.1f).toBigDecimal shouldBe new BigDecimal("0.1000000014901161")
      Decimal64.fromFloat(0.1f, RoundingMode.UP).toBigDecimal shouldBe new BigDecimal("0.1000000014901162")
      forAll(Gen.choose(Int.MinValue, Int.MaxValue).map(java.lang.Float.intBitsToFloat).filter(_.isFinite), minSuccessful(10000)) { x =>
        check(Decimal64.fromFloat(x), new BigDecimal(x.toDouble))
        checkAllModes(new BigDecimal(x.toDouble))(Decimal64.fromFloat(x, _))
        Decimal64.fromFloat(x).toFloat shouldBe x
      }
      def isNear(x: Double, expected: BigDecimal): Boolean = expected.toString.toDouble == x

      def checkDoubleLiteral(x: Double): Unit = {
        val y = exact(x)
        val rounded = y.setScale(y.scale - y.precision + 15, RoundingMode.HALF_EVEN) // see comments in `toCanonizedBits`
        val expected = if (isNear(x, rounded)) rounded else y
        check(Decimal64.fromDoubleLiteral(x), expected)
        check(Decimal64.fromDoubleLiteral(-x), expected.negate)
      }

      def checkFloatLiteral(x: Float): Unit = {
        val expected = (1 to 9).iterator.map(n => exact(x.toDouble).round(new MathContext(n, RoundingMode.HALF_EVEN)))
          .find(y => Decimal64.fromBigDecimal(y).toFloat == x).get
        check(Decimal64.fromFloatLiteral(x), expected)
        check(Decimal64.fromFloatLiteral(-x), expected.negate)
      }

      forAll(Gen.zip(Gen.choose(1L, 999999999999999L), Gen.choose(0, 15), Gen.choose(-307, 293)), minSuccessful(100000)) { case (m, n, e) =>
        val significand = m / BigInteger.TEN.pow(Math.min(n, 14)).longValue + 1L // has up to 15 digits
        Seq(e, e % 16).foreach { e =>
          val expected = new BigDecimal(BigInteger.valueOf(Math.min(significand, 999999999999999L)), -e)
          check(Decimal64.fromDoubleLiteral(expected.toString.toDouble), expected)
        }
      }
      forAll(Gen.oneOf(genDouble, arbitrary[Long].map(x => java.lang.Double.longBitsToDouble(x)))
        .filter(x => Math.abs(x) >= 2.2250738585072014E-308 && Math.abs(x) <= Double.MaxValue), minSuccessful(100000)) { x =>
        checkDoubleLiteral(x)
      }
      (-307 to 308).foreach { n => // near to powers of 10
        val bits = java.lang.Double.doubleToRawLongBits(s"1e$n".toDouble)
        (bits - 3L to bits + 3L).foreach(x => checkDoubleLiteral(java.lang.Double.longBitsToDouble(x)))
      }
      (-1022 to 1023).foreach(n => checkDoubleLiteral(java.lang.Double.longBitsToDouble(n + 1023L << 52))) // powers of 2
      Seq(0.0, Double.MaxValue, 1E15, 999999999999999.0, 9007199254740993.0, 99999999999999808.0, 1E22, 1E23).foreach(checkDoubleLiteral)
      forAll(Gen.oneOf(Gen.choose(1, 0x007FFFFF), Gen.choose(0x00800000, 0x7F7FFFFF))
        .map(java.lang.Float.intBitsToFloat), minSuccessful(100000))(checkFloatLiteral)
      forAll(Gen.choose(1, 999999), Gen.choose(-37, 32), minSuccessful(10000)) { (m, e) =>
        val expected = new BigDecimal(BigInteger.valueOf(m), -e)
        check(Decimal64.fromFloatLiteral(Decimal64.fromBigDecimal(expected).toFloat), expected)
      }
      (-126 to 127).foreach(n => checkFloatLiteral(java.lang.Float.intBitsToFloat(n + 127 << 23))) // powers of 2
      Seq(0.0f, 0.1f, 1234.567f, 1048576.25f, 1.6777216E7f, Float.MaxValue).foreach(checkFloatLiteral)
      Decimal64.fromFloatLiteral(1048576.25f).toBigDecimal shouldBe new BigDecimal("1048576.2") // the tie is rounded half to even
      Decimal64.fromFloatLiteral(Float.MinPositiveValue).toBigDecimal shouldBe new BigDecimal("1E-45")
      Decimal64.fromDoubleLiteral(Double.MinPositiveValue).toDouble shouldBe Double.MinPositiveValue
      Seq(Decimal64.fromDoubleLiteral(Double.NaN), Decimal64.fromFloatLiteral(Float.NaN))
        .foreach(Decimal64.toUnderlying(_) shouldBe nan)
      Seq(Decimal64.fromDoubleLiteral(Double.PositiveInfinity), Decimal64.fromFloatLiteral(Float.PositiveInfinity))
        .foreach(Decimal64.toUnderlying(_) shouldBe positiveInfinity)
      Seq(Decimal64.fromDoubleLiteral(Double.NegativeInfinity), Decimal64.fromFloatLiteral(Float.NegativeInfinity))
        .foreach(Decimal64.toUnderlying(_) shouldBe 0xF800000000000000L)
      Decimal64.fromDouble(0.1, RoundingMode.UP).toBigDecimal shouldBe new BigDecimal("0.1000000000000001")
      RoundingMode.values.foreach { mode =>
        Decimal64.toUnderlying(Decimal64.fromDouble(Double.NaN, mode)) shouldBe nan
        Decimal64.toUnderlying(Decimal64.fromDouble(Double.PositiveInfinity, mode)) shouldBe positiveInfinity
        Decimal64.toUnderlying(Decimal64.fromDouble(Double.NegativeInfinity, mode)) shouldBe 0xF800000000000000L
        Decimal64.toUnderlying(Decimal64.fromString("-Infinity", mode)) shouldBe 0xF800000000000000L
        Decimal64.toUnderlying(Decimal64.fromString("NaN", mode)) shouldBe nan
      }
      Decimal64.toUnderlying(Decimal64.fromDouble(Double.NaN)) shouldBe nan
      Decimal64.toUnderlying(Decimal64.fromDouble(Double.PositiveInfinity)) shouldBe positiveInfinity
      Decimal64.toUnderlying(Decimal64.fromDouble(Double.NegativeInfinity)) shouldBe 0xF800000000000000L
    }
    "convert to Double with rounding half to even" in {
      def bits(x: Double): Long = java.lang.Double.doubleToRawLongBits(x)

      def checkFloat(x: Decimal64): Unit = { // sums of floats and ties are exact in doubles
        val m = x.abs.toBigDecimal
        val d = x.abs.toDouble
        var f = d.toFloat // the nearest or adjacent to it
        Seq(Math.nextDown(f), Math.nextUp(f)).foreach { f1 =>
          if (f1 >= 0.0f) {
            val isOdd = (java.lang.Float.floatToRawIntBits(f) & 1) != 0
            val tie = // the greatest finite value is followed by 2^128 for rounding
              if (f.isInfinite || f1.isInfinite) 3.4028235677973366e38
              else (f.toDouble + f1.toDouble) * 0.5
            val c = m.compareTo(new BigDecimal(tie))
            if ((if (f1 > f) c > 0 else c < 0) || c == 0 && isOdd) f = f1
          }
        }
        if (x < Decimal64.Zero) f = -f
        java.lang.Float.floatToRawIntBits(x.toFloat) shouldBe java.lang.Float.floatToRawIntBits(f)
        java.lang.Float.floatToRawIntBits(Decimal64.decimal64Fractional.toFloat(x)) shouldBe java.lang.Float.floatToRawIntBits(f)
      }

      def checkBits(x: Long): Unit = {
        val m = raw(x & 0x7FFFFFFFFFFFFFFFL).toBigDecimal
        val expected = java.lang.Double.parseDouble(s"${m.unscaledValue}e${-m.scale}")
        bits(raw(x).toDouble) shouldBe bits(if (x < 0L && m.signum != 0) -expected else expected)
        bits(Decimal64.decimal64Fractional.toDouble(raw(x))) shouldBe bits(raw(x).toDouble)
        checkFloat(raw(x))
      }

      forAll(Gen.oneOf(genFiniteBits, arbitrary[Long].filter(isFinite)), minSuccessful(10000))(checkBits)
      forAll(Gen.zip(genOperandSignificand, Gen.choose(-70, 70), arbitrary[Boolean]), minSuccessful(100000)) { case (significand, scale, isNeg) =>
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
      // Conversion through `Double` gives other values because of double rounding
      Seq(("1.066301697095677E+21", 1.0663017322800491e21), ("4.401419451127708E-9", 4.401419229083103e-9),
        ("3.287604224819907E+21", 3.287604365557395e21), ("8.192212739038893E-18", 8.192212325448587e-18)).foreach { case (s, expected) =>
        Decimal64.fromString(s).toFloat shouldBe expected.toFloat
        Decimal64.fromString(s).toDouble.toFloat should not be expected.toFloat
      }
      forAll(Gen.zip(Gen.choose(0, 0x7F7FFFFF), Gen.choose(-1L, 1L)), minSuccessful(100000)) { case (i, delta) => // near to halfway between floats
        val f = java.lang.Float.intBitsToFloat(i)
        val upper = if (i == 0x7F7FFFFF) 3.402823669209385e38 else Math.nextUp(f).toDouble
        val x = new BigDecimal((f.toDouble + upper) * 0.5).round(new MathContext(16))
        checkFloat(Decimal64.fromBigDecimal(x.add(BigDecimal.valueOf(delta, x.scale))))
        checkFloat(Decimal64.fromBigDecimal(x).unary_-)
      }
      forAll(genDouble, minSuccessful(10000)) { x => // numbers that have up to 15 digits are restored
        val y = new BigDecimal(x).round(new MathContext(15)).toString.toDouble
        Decimal64.fromDouble(y).toDouble shouldBe y
      }
      forAll(genNonFiniteBits, minSuccessful(1000)) { x =>
        val actual = raw(x).toDouble
        if ((x & nan) == nan) actual.isNaN shouldBe true
        else actual shouldBe (if (x < 0L) Double.NegativeInfinity else Double.PositiveInfinity)
      }
    }
    "canonize finite values by removing of trailing zeros" in {
      forAll(Gen.oneOf(genFiniteBits, arbitrary[Long].filter(isFinite)), minSuccessful(10000)) { x =>
        val expected = toExactBigDecimal(x)
        val d = Decimal64.fromUnderlying(x)
        val actual = d.toBigDecimal
        actual.compareTo(expected) shouldBe 0
        if (expected.signum == 0) Decimal64.toUnderlying(d) shouldBe toBits(0L, 0L, 0)
        else actual.scale shouldBe Math.max(expected.stripTrailingZeros.scale, -369)
        Decimal64.toUnderlying(canonize(d)) shouldBe Decimal64.toUnderlying(d)
      }
      Seq((Decimal64.MinusOne, -1), (Decimal64.Zero, 0), (Decimal64.One, 1), (Decimal64.Ten, 10), (Decimal64.Hundred, 100)).foreach { case (d, x) =>
        Decimal64.toUnderlying(d) shouldBe Decimal64.toUnderlying(Decimal64.fromInt(x))
      }
    }
    "canonize non-finite values by clearing of payloads" in {
      forAll(genNonFiniteBits, minSuccessful(10000)) { x =>
        Decimal64.toUnderlying(canonize(raw(x))) shouldBe {
          if ((x & nan) == nan) nan
          else x & 0xF800000000000000L
        }
      }
      Seq((Decimal64.PositiveInfinity, Double.PositiveInfinity), (Decimal64.NegativeInfinity, Double.NegativeInfinity), (Decimal64.NaN, Double.NaN)).foreach { case (d, x) =>
        Decimal64.toUnderlying(d) shouldBe Decimal64.toUnderlying(Decimal64.fromDouble(x))
      }
    }
    "add and subtract with rounding half to even by default and canonization of results" in {
      forAll(genFinitePair, minSuccessful(100000)) { case (x, y) =>
        val (a, b) = (raw(x), raw(y))
        val sum = a.toBigDecimal.add(b.toBigDecimal)
        val difference = a.toBigDecimal.subtract(b.toBigDecimal)
        check(a + b, sum)
        check(a - b, difference)
        checkAllModes(sum)(a.+(b, _))
        checkAllModes(difference)(a.-(b, _))
        check(a - a, BigDecimal.ZERO)
        Decimal64.toUnderlying(a.abs) shouldBe toCanonizedBits(a.toBigDecimal.abs)
        (-a).toBigDecimal.compareTo(a.toBigDecimal.negate) shouldBe 0
      }
    }
    "multiply with rounding half to even by default and canonization of results" in {
      forAll(genFinitePair, minSuccessful(100000)) { case (x, y) =>
        val (a, b) = (raw(x), raw(y))
        val product = a.toBigDecimal.multiply(b.toBigDecimal)
        check(a * b, product)
        checkAllModes(product)(a.*(b, _))
      }
      forAll(Gen.zip(Gen.oneOf(Gen.choose(1L, 20L), genOperandSignificand.filter(_ > 0L)), Gen.choose(15, 31), Gen.choose(-3L, 3L)), minSuccessful(100000)) { case (m1, n, d) =>
        val m2 = BigInteger.TEN.pow(n).divide(BigInteger.valueOf(m1)).add(BigInteger.valueOf(d)) // products are near to powers of 10
        if (m2.signum > 0 && m2.compareTo(BigInteger.valueOf(maxSignificand)) <= 0) {
          val (a, b) = (raw(toBits(0L, m1, 0)), raw(toBits(0L, m2.longValue, 0)))
          val product = a.toBigDecimal.multiply(b.toBigDecimal)
          check(a * b, product)
          check(b * a, product)
          checkAllModes(product)(a.*(b, _))
        }
      }
      for (m <- Seq(1L, 9L, 10L, 99L, 1000000000000000L, maxSignificand); scale <- -40 to 5) { // near to the overflow limit
        val (a, b) = (raw(toBits(0L, m, -369)), raw(toBits(0L, 1L, scale)))
        check(a * b, a.toBigDecimal.multiply(b.toBigDecimal))
        checkAllModes(a.toBigDecimal.multiply(b.toBigDecimal))(a.*(b, _))
      }

      def checkScaled(x: Long, y: Long, scale: Int): Unit = {
        val (a, b) = (raw(x), raw(y))
        val expected = a.toBigDecimal.multiply(b.toBigDecimal)
        checkScaledInAllModes(scale, expected.precision - expected.scale, expected)(a.multiply(b, scale, _))
      }

      forAll(Gen.zip(genFinitePair, Gen.oneOf(Gen.choose(-4, 20), Gen.choose(-60, 60), Gen.choose(-420, 420), Gen.oneOf(Int.MinValue, Int.MaxValue))), minSuccessful(100000)) { case ((x, y), scale) =>
        checkScaled(x, y, scale)
      }
      forAll(Gen.zip(genOperandSignificand, genOperandSignificand, Gen.choose(0, 8), Gen.choose(0, 8), Gen.choose(-1, 8)), minSuccessful(100000)) { case (m1, m2, scale1, scale2, scale) =>
        checkScaled(toBits(0x8000000000000000L, m1, scale1), toBits(0L, m2, scale2), scale)
      }
      checkScaled(toBits(0L, 32768L, 7), toBits(0L, 152587890625L, 8), -1) // the exact product is 5
      checkScaled(toBits(0L, 32768L, 12), toBits(0L, 152587890625L, 6), 2) // the exact product is 0.005
      checkScaled(toBits(0L, 9999999999999990L, 0), toBits(0L, 1000000000000001L, 16), 0) // the product is rounded up to a power of 10
      Seq(-360, -369, -370).foreach { scale => // near to the overflow limit, the last one is out of it
        checkScaled(toBits(0L, 1234567890123457L, scale + 15), toBits(0L, 1000000000000001L, 0), scale)
      }
      val (a, b) = (Decimal64.fromString("1.004999999999898"), Decimal64.fromString("1.000000000000101")) // gives 1.00499999999999950...
      ((a * b).round(2, RoundingMode.HALF_UP) == Decimal64.fromString("1.01")) shouldBe true // is rounded twice
      (a.multiply(b, 2, RoundingMode.HALF_UP) == Decimal64.One) shouldBe true
    }
    "divide with rounding half to even by default and canonization of results" in {
      def toQuotient(n: BigDecimal, d: BigDecimal): BigDecimal = {
        val q = n.divide(d, new MathContext(60, RoundingMode.DOWN))
        // an additional digit for inexact quotients to avoid wrong detection of ties
        if (q.multiply(d).compareTo(n) == 0) q
        else q.add(new BigDecimal(BigInteger.valueOf(n.signum * d.signum), q.scale + 1))
      }

      def checkQuotient(x: Long, y: Long): Unit = {
        val (a, b) = (raw(x), raw(y))
        val (n, d) = (a.toBigDecimal, b.toBigDecimal)
        if (d.signum != 0) {
          val expected = toQuotient(n, d)
          check(a / b, expected)
          checkAllModes(expected)(a./(b, _))
        } else {
          Decimal64.toUnderlying(a / b) shouldBe {
            if (n.signum == 0) nan
            else (Decimal64.toUnderlying(a) ^ Decimal64.toUnderlying(b)) & 0x8000000000000000L | positiveInfinity
          }
        }
      }

      checkQuotient(toBits(0x8000000000000000L, 9702122499527967L, 398), toBits(0L, 9999999999999193L, 14))
      forAll(genFinitePair, minSuccessful(100000)) { case (x, y) => checkQuotient(x, y) }
      forAll(Gen.zip(Gen.oneOf(Gen.choose(1000000000000000L, maxSignificand), Gen.choose(maxSignificand - 1000L, maxSignificand)), Gen.choose(-5L, 4L), Gen.oneOf(0, 398),
        Gen.choose(0, 20)), minSuccessful(100000)) { case (m, n, scale1, scale2) =>
        var m2 = m | 1L
        if (m2 % 5L == 0L) m2 -= 2L
        // The quotient `m1 * 10^16 / m2` differs from a tie `t / 2` by `d / (2 * m2)` only
        val d = BigInteger.valueOf((n << 1) + 1L)
        val k = BigInteger.valueOf(20000000000000000L)
        val t = d.negate.multiply(BigInteger.valueOf(m2).modInverse(k)).mod(k)
        val m1 = t.multiply(BigInteger.valueOf(m2)).add(d).divide(k).longValue
        checkQuotient(toBits(0L, m1, scale1), toBits(0L, m2, scale2))
      }

      def checkScaled(x: Long, y: Long, scale: Int): Unit = {
        val (a, b) = (raw(x).toBigDecimal, raw(y).toBigDecimal)
        if (a.signum != 0 && b.signum != 0) {
          val (digits1, digits2) = (a.precision - a.scale, b.precision - b.scale)
          var digits = digits1 - digits2
          if (a.abs.movePointLeft(digits1).compareTo(b.abs.movePointLeft(digits2)) >= 0) digits += 1
          checkScaledInAllModes(scale, digits, toQuotient(a, b))(raw(x).divide(raw(y), scale, _))
        }
      }

      forAll(Gen.zip(genFinitePair, Gen.oneOf(Gen.choose(-4, 20), Gen.choose(-60, 60), Gen.choose(-420, 420), Gen.oneOf(Int.MinValue, Int.MaxValue))), minSuccessful(100000)) { case ((x, y), scale) =>
        checkScaled(x, y, scale)
      }
      forAll(Gen.zip(genOperandSignificand, genOperandSignificand, Gen.choose(0, 8), Gen.choose(0, 8), Gen.choose(-1, 8)), minSuccessful(100000)) { case (m1, m2, scale1, scale2, scale) =>
        checkScaled(toBits(0x8000000000000000L, m1, scale1), toBits(0L, m2, scale2), scale)
      }
      forAll(Gen.choose(1000000000000000L, maxSignificand), Gen.choose(1L, 10L), Gen.choose(14, 17), minSuccessful(10000)) { (m, d, scale) =>
        checkScaled(toBits(0L, m - d, 0), toBits(0L, m, 0), scale) // quotients are slightly less than 1
      }
      checkScaled(toBits(0L, 1999999999999999L, 0), toBits(0L, 2L, 0), 0) // the exact quotient is 999999999999999.5
      checkScaled(toBits(0L, 4000000000000001L, 0), toBits(0L, 4L, 0), 1) // is a tie for 17 digits: 1000000000000000.25
      checkScaled(toBits(0L, 3000000000000002L, 0), toBits(0L, 3L, 0), 1) // is slightly greater than a power of 10
      Seq(-360, -369).foreach(scale => checkScaled(toBits(0L, 1L, scale), toBits(0L, 3L, 16), scale)) // near to the overflow limit
      (Decimal64.One.divide(Decimal64.fromInt(3), 2, RoundingMode.HALF_UP) == Decimal64.fromString("0.33")) shouldBe true
      (Decimal64.fromInt(2).divide(Decimal64.fromInt(-3), 0, RoundingMode.UP) == Decimal64.MinusOne) shouldBe true
    }
    "return square roots with rounding half to even by default and canonization of results" in {
      def checkSqrt(m: Long, scale: Int): Unit = {
        val x = raw(toBits(0L, m, scale))
        val shift = 60 + (scale & 1)
        val n = BigInteger.valueOf(m).multiply(powerOf10(shift))
        var root = BigInteger.ONE.shiftLeft((n.bitLength + 1) / 2) // Newton's method that starts from a greater value
        var next = root.add(n.divide(root)).shiftRight(1)
        while (next.compareTo(root) < 0) {
          root = next
          next = root.add(n.divide(root)).shiftRight(1)
        }
        val exact = new BigDecimal(root, (scale + shift) / 2)
        // an additional digit for inexact roots to avoid wrong detection of ties
        val expected =
          if (root.multiply(root).compareTo(n) == 0) exact
          else exact.add(new BigDecimal(BigInteger.ONE, exact.scale + 1))
        check(x.sqrt, expected)
        checkAllModes(expected)(mode => x.sqrt(mode))
      }

      (Decimal64.fromInt(2).sqrt == Decimal64.fromString("1.414213562373095")) shouldBe true
      (Decimal64.fromString("0.0625").sqrt == Decimal64.fromString("0.25")) shouldBe true
      (Decimal64.fromInt(2).sqrt(RoundingMode.UP) == Decimal64.fromString("1.414213562373096")) shouldBe true
      Seq( // scaled significands differ from squares, or from squares of ties decreased by 0.25, only by numbers up to 20
        3411387181853939L, 9999999999999991L, 1000000000000009L, 3027884625829758L, 6712230997512032L, 8651307043426046L,
        5536090219393377L, 5580530896366683L, 9119412038475269L, 8412371993400171L, 6204990139439912L, 1458802635315803L,
        4000000000000014L, 1398821177426726L, 9999999999999996L, 1162266259198841L, 2640624999999987L, 9999999999999997L,
        7656250000000007L, 2250000000000009L, 3866604603315059L, 9999999999999998L, 9999999999999995L, 7459364760413115L
      ).foreach { m =>
        checkSqrt(m, 0)
        checkSqrt(m, 1)
      }
      forAll(genOperandSignificand.filter(_ > 0L), genScale, minSuccessful(100000))((m, scale) => checkSqrt(m, scale))
      forAll(Gen.choose(1L, 99999999L), genScale, minSuccessful(10000))((r, scale) => checkSqrt(r * r, scale))
      forAll(Gen.zip(Gen.choose(1000000000000000L, maxSignificand), Gen.oneOf(15, 16), Gen.choose(0L, 1L), Gen.choose(0L, 1L)), minSuccessful(20000)) { case (r, digits, tie, delta) =>
        val root = BigInteger.valueOf(r)
        val m = root.multiply(root.add(BigInteger.valueOf(tie))).divide(powerOf10(digits)).longValue + delta // near to squares and ties
        if (m <= maxSignificand) checkSqrt(m, digits & 1)
      }
      forAll(Gen.choose(1L, maxSignificand), genScale, Gen.oneOf(RoundingMode.values.toSeq)) { (m, scale, mode) =>
        val x = raw(toBits(0x8000000000000000L, m, scale))
        Decimal64.toUnderlying(x.sqrt) shouldBe nan
        Decimal64.toUnderlying(x.sqrt(mode)) shouldBe nan
      }
      Seq(0L, toBits(0L, 0L, 0)).foreach { zero =>
        Decimal64.toUnderlying(raw(zero).sqrt) shouldBe toBits(0L, 0L, 0)
        RoundingMode.values.foreach(mode => Decimal64.toUnderlying(raw(zero).sqrt(mode)) shouldBe toBits(0L, 0L, 0))
      }
      intercept[NullPointerException](Decimal64.One.sqrt(null))
    }
    "return exact and canonized remainders" in {
      def checkRemainder(x: Long, y: Long): Unit = {
        val (a, b) = (raw(x), raw(y))
        val d = b.toBigDecimal
        if (d.signum != 0) check(a % b, a.toBigDecimal.remainder(d))
        else Decimal64.toUnderlying(a % b) shouldBe nan
      }

      forAll(genFinitePair, minSuccessful(100000)) { case (x, y) => checkRemainder(x, y) }
      forAll(Gen.zip(genOperandSignificand, genOperandSignificand, Gen.choose(-20, 100), arbitrary[Boolean]), minSuccessful(100000)) { case (m1, m2, de, isNeg) =>
        checkRemainder(toBits(if (isNeg) 0x8000000000000000L else 0L, m1, 0), toBits(0L, m2, de))
      }
      forAll(Gen.choose(1L, maxSignificand), Gen.choose(1L, 1000L), Gen.choose(-1L, 1L), minSuccessful(10000)) { (m2, q, delta) => // near to multiples
        val m1 = m2 / q * q + delta
        if (m1 >= 0L && m1 <= maxSignificand && m2 / q > 0L) checkRemainder(toBits(0L, m1, 0), toBits(0L, m2 / q, 0))
      }
    }
    "multiply and add with single rounding half to even by default and canonization of results" in {
      def checkFma(x: Long, y: Long, z: Long): Unit = {
        val (a, b, c) = (raw(x), raw(y), raw(z))
        val expected = a.toBigDecimal.multiply(b.toBigDecimal).add(c.toBigDecimal)
        check(a.fma(b, c), expected)
        checkAllModes(expected)(a.fma(b, c, _))
      }

      Seq(0L, 0x8000000000000000L).foreach { sign => // the remainder of 17 digits is greater than a half of the last digit by 1
        checkFma(toBits(sign, maxSignificand, 398), toBits(0L, maxSignificand, 10), toBits(sign, 7513147589667000L, 395))
        (2499999999999800L to maxSignificand / 4).foreach { m => // ties that are broken by the greatest value less than 1
          checkFma(toBits(0L, m, 0), toBits(0L, 49L, 0), toBits(sign, maxSignificand, 16))
        }
      }
      forAll(Gen.zip(genFinitePair, genFiniteBits), minSuccessful(100000)) { case ((x, y), z) => checkFma(x, y, z) }
      forAll(Gen.zip(genOperandSignificand, genOperandSignificand, genOperandSignificand, Gen.choose(-40, 60), arbitrary[Boolean]), minSuccessful(300000)) { case (m1, m2, m3, scale, isNeg) =>
        checkFma(toBits(0L, m1, 0), toBits(0L, m2, 0), toBits(if (isNeg) 0x8000000000000000L else 0L, m3, scale - 20))
      }
      forAll(Gen.zip(genOperandSignificand, genOperandSignificand, Gen.choose(1, 16), Gen.choose(-2L, 2L),
        Gen.oneOf(0, 0, 380, -180, 199)), minSuccessful(300000)) { case (m1, m2, digits, delta, scale) =>
        val p = BigDecimal.valueOf(m1).multiply(BigDecimal.valueOf(m2)) // near to the negated product, including ties and underflow
        val r = p.round(new MathContext(digits, RoundingMode.HALF_EVEN))
        val m3 = r.unscaledValue.longValue + delta
        val scale3 = r.scale + scale
        if (m3 >= 0L && m3 <= maxSignificand && scale3 >= -369 && scale3 <= 398) {
          checkFma(toBits(0L, m1, scale), toBits(0L, m2, 0), toBits(0x8000000000000000L, m3, scale3))
          checkFma(toBits(0L, m1, scale), toBits(0L, m2, 0), toBits(0L, m3, scale3))
        }
      }
      forAll(Gen.zip(genFinitePair, genOperandSignificand, Gen.choose(0, 60), Gen.choose(0, 18)), minSuccessful(300000)) { case ((x, y), m3, scale, delta) =>
        val (m1, m2) = (raw(x).unscaledValue, raw(y).unscaledValue) // sums are near to the underflow limit
        checkFma(toBits(x & 0x8000000000000000L, Math.abs(m1), 398), toBits(0L, Math.abs(m2), scale), toBits(y & 0x8000000000000000L, m3, 398 - delta))
      }
      forAll(Gen.zip(Gen.choose(1000000000000000L, maxSignificand), Gen.choose(0, 40), Gen.choose(0, 15), Gen.choose(-1L, 1L),
        Gen.oneOf(0L, 0x8000000000000000L)), minSuccessful(100000)) { case (m, n, k, tail, sign) =>
        val pow10 = powerOf10(k).longValue // ties of products that are broken by tiny values
        checkFma(toBits(0L, m | 1L, 0), toBits(0L, 5L * pow10 / 10L * 2L + 5L, 0), toBits(sign, Math.abs(tail), n))
        checkFma(toBits(0L, 5L, 1), toBits(0L, 1L, n), toBits(sign, m, 0)) // and ties of sums
        checkFma(toBits(0L, 5000000000000001L + tail, 16), toBits(0L, 1000000000000000L, 15), toBits(sign, m, 0))
      }
    }
    "round to the provided scale using all rounding modes" in {
      def checkRound(x: Long, scale: Int): Unit = {
        val d = raw(x)
        checkRoundedInAllModes(d.toBigDecimal, scale)(d.round(scale, _))
      }

      forAll(Gen.oneOf(genFiniteBits, arbitrary[Long].filter(isFinite)), Gen.choose(-420, 420), minSuccessful(10000))(checkRound)
      forAll(Gen.zip(genOperandSignificand, Gen.choose(-20, 3), arbitrary[Boolean]), minSuccessful(100000)) { case (significand, scale, isNeg) =>
        checkRound(toBits(if (isNeg) 0x8000000000000000L else 0L, significand, 0), scale)
      }
      forAll(Gen.zip(Gen.choose(0L, 99999L), Gen.choose(1, 15), Gen.choose(-1L, 1L), arbitrary[Boolean]), minSuccessful(100000)) { case (q, digits, delta, isNeg) =>
        val significand = BigInt(q * 10L + 5L) * BigInt(10).pow(digits - 1) + delta // ties or next to them
        if (significand.signum >= 0 && significand <= maxSignificand) {
          checkRound(toBits(if (isNeg) 0x8000000000000000L else 0L, significand.toLong, 2), 2 - digits)
        }
      }
      forAll(genFiniteBits, minSuccessful(1000)) { x =>
        val d = raw(x)
        Decimal64.toUnderlying(d.round(Int.MaxValue, RoundingMode.UNNECESSARY)) shouldBe Decimal64.toUnderlying(canonize(d))
        Decimal64.toUnderlying(d.round(Int.MinValue, RoundingMode.HALF_UP)) shouldBe Decimal64.toUnderlying(Decimal64.Zero)
      }
      Decimal64.toUnderlying(Decimal64.MinusOne.round(Int.MinValue, RoundingMode.UP)) shouldBe 0xF800000000000000L

      def checkRoundTo(x: Long, tick: Long): Unit = {
        val (a, b) = (raw(x), raw(tick))
        if (b.isZero) RoundingMode.values.foreach(mode => a.roundTo(b, mode).isNaN shouldBe true)
        else {
          val (exact, exactTick) = (a.toBigDecimal, b.toBigDecimal.abs)
          RoundingMode.values.foreach { mode =>
            if (mode == RoundingMode.UNNECESSARY && exact.remainder(exactTick).signum != 0) {
              intercept[ArithmeticException](a.roundTo(b, mode)).getStackTrace shouldBe empty
            } else {
              val expected = exact.divide(exactTick, 0, mode).multiply(exactTick)
              Decimal64.toUnderlying(a.roundTo(b, mode)) shouldBe toCanonizedBits(expected, mode)
            }
          }
        }
      }

      forAll(genFinitePair, minSuccessful(5000)) { case (x, y) => checkRoundTo(x, y) }
      forAll(Gen.zip(genOperandSignificand, genOperandSignificand, Gen.choose(-22, 22), arbitrary[Boolean]), minSuccessful(20000)) { case (m, tick, scale, isNeg) =>
        checkRoundTo(toBits(if (isNeg) 0x8000000000000000L else 0L, m, scale), toBits(0L, tick, 0))
      }
      forAll(Gen.zip(Gen.choose(1L, maxSignificand), Gen.choose(1L, 2000L), Gen.choose(-1L, 1L), Gen.choose(0, 3), arbitrary[Boolean]), minSuccessful(20000)) { case (m, q, delta, zeros, isNeg) =>
        val tick = m / q // the value is a multiple, a tie, or next to them
        val significand = tick * q / 2L + delta
        if (tick > 0L && significand >= 0L) {
          checkRoundTo(toBits(if (isNeg) 0x8000000000000000L else 0L, significand, 0), toBits(0L, tick, 0))
          checkRoundTo(toBits(0L, significand, 0), toBits(0x8000000000000000L, tick / 1000L + 1L, -zeros))
        }
      }
      forAll(Gen.choose(1L, maxSignificand), Gen.choose(0, 52), Gen.choose(0, 760), Gen.oneOf(0L, 0x8000000000000000L), minSuccessful(5000)) { (m, n, de, sign) =>
        checkRoundTo(toBits(sign, m | 1L, 398 - de), toBits(0L, 1L << n, 398)) // ties of great quotients
        checkRoundTo(toBits(sign, m, 398 - de), toBits(0L, 5L << (n % 50), 398))
      }
      Seq("0.05", "0.25", "0.03125", "7").foreach { tick =>
        forAll(Gen.choose(-maxSignificand, maxSignificand), Gen.choose(-3, 16), minSuccessful(2000)) { (m, scale) =>
          checkRoundTo(toBits(m & 0x8000000000000000L, Math.abs(m), scale), Decimal64.toUnderlying(Decimal64.fromString(tick)))
        }
      }
      forAll(genNonFiniteBits, genFiniteBits, Gen.oneOf(RoundingMode.values.toSeq), minSuccessful(2000)) { (x, y, mode) =>
        val (a, b) = (raw(x), raw(y))
        val expected = if (b.isZero) Decimal64.NaN else canonize(a)
        Decimal64.toUnderlying(a.roundTo(b, mode)) shouldBe Decimal64.toUnderlying(expected)
        b.roundTo(a, mode).isNaN shouldBe true
        a.roundTo(a, mode).isNaN shouldBe true
      }
      intercept[NullPointerException](Decimal64.fromString("1.9").roundTo(Decimal64.One, null))
      intercept[NullPointerException](Decimal64.fromString("1.9").round(0, null))
      intercept[NullPointerException](Decimal64.fromString("9999999999999999").round(-1, null))
      intercept[NullPointerException](Decimal64.fromString("1.9").round(-400, null))
      intercept[NullPointerException](Decimal64.fromUnscaled(1999L, 400, null))
      intercept[NullPointerException](Decimal64.fromLong(999999999999999999L, null))
      Seq[() => Any](() => Decimal64.fromLong(5L, null), () => Decimal64.fromUnscaled(5L, 1, null), () => Decimal64.One.round(2, null),
        () => Decimal64.PositiveInfinity.round(2, null), () => Decimal64.NaN.roundTo(Decimal64.One, null),
        () => Decimal64.One.sqrt(null)).foreach(f => intercept[NullPointerException](f())) // is checked when rounding isn't required too
      intercept[NullPointerException](Decimal64.fromString("1", null))
      intercept[NullPointerException](Decimal64.fromBigDecimal(BigDecimal.ONE, null))
      intercept[NullPointerException](Decimal64.fromDouble(1.0, null))
      intercept[NullPointerException](Decimal64.One.multiply(Decimal64.Ten, 2, null))
      intercept[NullPointerException](Decimal64.One.divide(Decimal64.Ten, 2, null))
      intercept[NullPointerException](Decimal64.One.+(Decimal64.One, null))
      intercept[NullPointerException](Decimal64.One.-(Decimal64.One, null))
      intercept[NullPointerException](Decimal64.One.*(Decimal64.One, null))
      intercept[NullPointerException](Decimal64.One./(Decimal64.One, null))
      intercept[NullPointerException](Decimal64.One.fma(Decimal64.One, Decimal64.One, null))
      forAll(genNonFiniteBits, minSuccessful(1000)) { x =>
        val d = raw(x)
        Decimal64.toUnderlying(d.round(0, RoundingMode.UNNECESSARY)) shouldBe Decimal64.toUnderlying(canonize(d))
      }
    }
    "compare numeric values" in {
      def check(x: Long, y: Long, expected: Int): Unit = {
        val (a, b) = (raw(x), raw(y))
        Integer.signum(a.compareTo(b)) shouldBe expected
        Integer.signum(summon[Ordering[Decimal64]].compare(a, b)) shouldBe expected
        (a < b) shouldBe expected < 0
        (a <= b) shouldBe expected <= 0
        (a > b) shouldBe expected > 0
        (a >= b) shouldBe expected >= 0
        Decimal64.===(canonize(a))(canonize(b)) shouldBe expected == 0 // to not use operators of ScalaTest
        Decimal64.=!=(canonize(a))(canonize(b)) shouldBe expected != 0
        (canonize(a) == canonize(b)) shouldBe expected == 0
        val (least, greatest) =
          if (expected < 0) (canonize(a), canonize(b))
          else (canonize(b), canonize(a))
        Decimal64.toUnderlying(a.min(b)) shouldBe Decimal64.toUnderlying(least)
        Decimal64.toUnderlying(a.max(b)) shouldBe Decimal64.toUnderlying(greatest)
        Decimal64.toUnderlying(a.clamp(b, b)) shouldBe Decimal64.toUnderlying(canonize(b))
        Decimal64.toUnderlying(a.clamp(Decimal64.NegativeInfinity, b)) shouldBe Decimal64.toUnderlying(least)
        Decimal64.toUnderlying(a.clamp(b, Decimal64.PositiveInfinity)) shouldBe Decimal64.toUnderlying(greatest)
        if (expected > 0) intercept[IllegalArgumentException](b.clamp(a, b)).getStackTrace shouldBe empty
        else Decimal64.toUnderlying(b.clamp(a, b)) shouldBe Decimal64.toUnderlying(canonize(b))
      }

      forAll(genFinitePair, minSuccessful(100000)) { case (x, y) =>
        val (a, b) = (raw(x), raw(y))
        val expected = a.toBigDecimal.compareTo(b.toBigDecimal)
        check(x, y, expected)
        check(y, x, -expected)
        check(x, Decimal64.toUnderlying(canonize(a)), 0)
        val default = new Array[Decimal64](1)(0) // new arrays are filled by `0L` bits
        val isZero = a.toBigDecimal.signum == 0
        Decimal64.===(canonize(a))(default) shouldBe isZero
        Decimal64.===(default)(canonize(a)) shouldBe isZero
        Decimal64.=!=(default)(canonize(a)) shouldBe !isZero
      }
      Decimal64.===(raw(0L))(raw(0L)) shouldBe true
      Decimal64.===(raw(0L))(Decimal64.Zero) shouldBe true
      Decimal64.===(Decimal64.Zero)(raw(0L)) shouldBe true
      Decimal64.=!=(raw(0L))(Decimal64.Zero) shouldBe false
      Seq(Decimal64.NaN, Decimal64.PositiveInfinity, Decimal64.NegativeInfinity, Decimal64.One).foreach { x =>
        Decimal64.===(raw(0L))(x) shouldBe false
        Decimal64.===(x)(raw(0L)) shouldBe false
      }
      val genNearBits = Gen.zip(Gen.oneOf(0L, 0x8000000000000000L), Gen.frequency((19, genOperandSignificand), (1, genNonCanonicalSignificand)), Gen.choose(-10, 10))
        .map { case (sign, significand, scale) => toBits(sign, significand, scale) }
      forAll(Gen.oneOf(Gen.listOfN(3, genFiniteBits), Gen.listOfN(3, genNearBits)), minSuccessful(100000)) { xs =>
        val sorted = xs.map(raw).sortWith((a, b) => a.toBigDecimal.compareTo(b.toBigDecimal) < 0)
        val least = sorted(0)
        val middle = sorted(1)
        val greatest = sorted(2)
        val expected = Decimal64.toUnderlying(canonize(middle))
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
        .map(raw).sorted.map(Decimal64.toUnderlying) shouldBe
        Seq(0xF800000000000000L, toBits(0x8000000000000000L, 5L, 1), toBits(0L, 9L, 0), toBits(0L, 1L, -1), positiveInfinity, nan)
      check(positiveInfinity, positiveInfinity, 0)
      check(positiveInfinity, 0xF800000000000000L, 1)
      check(0xF800000000000000L, positiveInfinity, -1)
      check(0xF800000000000000L, 0xF800000000000000L, 0)
      Decimal64.toUnderlying(Decimal64.NaN.clamp(Decimal64.Ten, Decimal64.One)) shouldBe nan // NaN has priority over the illegal range
      forAll(genNonFiniteBits.map(_ | nan), Gen.oneOf(genFiniteBits, genNonFiniteBits), minSuccessful(10000)) { (x, y) =>
        Seq((x, y), (y, x)).foreach { case (x, y) =>
          val (a, b) = (raw(x), raw(y))
          Integer.signum(a.compareTo(b)) shouldBe {
            if ((x & nan) != nan) -1
            else if ((y & nan) != nan) 1
            else 0
          }
          (a < b || a <= b || a > b || a >= b || Decimal64.===(canonize(a))(canonize(b))) shouldBe false
          Decimal64.=!=(canonize(a))(canonize(b)) shouldBe true
          Seq(a.min(b), a.max(b), a.clamp(b, b), b.clamp(a, b), b.clamp(b, a)).foreach(z => Decimal64.toUnderlying(z) shouldBe nan)
        }
      }
    }
    "be compared by `==` and `!=` with other values of this type only, also when strict equality is turned on" in {
      val a = Decimal64.One
      assertTypeError("a == 1L")
      assertTypeError("1L == a")
      assertTypeError("a != 1")
      assertTypeError("""a == "1" """)
      locally {
        import scala.language.strictEquality

        assertCompiles("a == Decimal64.Ten")
        assertCompiles("a != Decimal64.Ten")
        assertTypeError("a == 1L")
      }
    }
    "have the same bits and hash codes for numerically equal values, also in collections and case classes" in {
      case class Price(value: Decimal64)

      forAll(genOperandSignificand, Gen.choose(-30, 30), Gen.choose(0, 5), minSuccessful(10000)) { (significand, scale, zeros) =>
        val x = BigDecimal.valueOf(significand, scale)
        val a = Decimal64.fromBigDecimal(x)
        val b = Decimal64.fromString(x.setScale(scale + zeros).toString)
        (a == b) shouldBe Decimal64.===(a)(b)
        (a != b) shouldBe Decimal64.=!=(a)(b)
        a.hashCode shouldBe b.hashCode
        a.## shouldBe b.##
        (Price(a) == Price(b) && Price(a).hashCode == Price(b).hashCode && Set(a).contains(b) && Map(a -> 1).contains(b) && Option(a) == Option(b)) shouldBe true
        (-(-a) == a && (a - a) == Decimal64.Zero && -(a - a) == Decimal64.Zero && -(a - a).abs == Decimal64.Zero) shouldBe true
      }
      (Decimal64.NaN == -Decimal64.NaN) shouldBe true
      (Decimal64.fromString("-0.00") == Decimal64.Zero) shouldBe true
      (-Decimal64.PositiveInfinity == Decimal64.NegativeInfinity) shouldBe true
      (Decimal64.fromString("1.20").round(1, RoundingMode.UNNECESSARY) == Decimal64.fromString("1.2")) shouldBe true
      locally {
        def average[T](xs: Seq[T])(implicit f: Fractional[T]): T = f.div(xs.sum, f.fromInt(xs.size))

        val f = summon[Numeric[Decimal64]]
        val xs = List("0.1", "-0.2", "0.4").map(Decimal64.fromString)
        (xs.sum == Decimal64.fromString("0.3")) shouldBe true
        (xs.product == Decimal64.fromString("-0.008")) shouldBe true
        (average(xs) == Decimal64.fromString("0.1")) shouldBe true
        (List.empty[Decimal64].sum == Decimal64.Zero) shouldBe true
        (xs.sorted == List("-0.2", "0.1", "0.4").map(Decimal64.fromString)) shouldBe true
        (xs.max == xs(2) && xs.min == xs(1)) shouldBe true
        (f.minus(xs(0), xs(1)) == xs(0) - xs(1) && f.negate(xs(0)) == -xs(0) && f.abs(xs(1)) == -xs(1)) shouldBe true
        (xs.map(f.sign) == List(Decimal64.One, Decimal64.MinusOne, Decimal64.One)) shouldBe true
        (f.sign(Decimal64.Zero) == Decimal64.Zero && f.sign(Decimal64.NaN) == Decimal64.NaN) shouldBe true
        f.signum(Decimal64.NaN) shouldBe 0
        f.signum(Decimal64.fromInt(-2)) shouldBe -1
        (f.parseString("1.50") == Some(Decimal64.fromString("1.5")) && f.parseString("1.5x") == None) shouldBe true
        f.toInt(Decimal64.fromString("-7.9")) shouldBe -7
        f.toLong(Decimal64.fromString("12345678901.9")) shouldBe 12345678901L
        Seq(Decimal64.PositiveInfinity, Decimal64.NegativeInfinity, Decimal64.NaN).foreach { x =>
          java.lang.Float.floatToIntBits(x.toFloat) shouldBe java.lang.Float.floatToIntBits(x.toDouble.toFloat)
          java.lang.Float.floatToIntBits(f.toFloat(x)) shouldBe java.lang.Float.floatToIntBits(x.toFloat)
        }
      }
    }
    "be printed by the `d64` interpolator" in {
      val x = Decimal64.fromString("-1234.565")
      val hundred = Decimal64.Hundred
      val inf = Decimal64.PositiveInfinity
      d64"x: $x, $hundred; ${1 + 1} and ${"s"}%3s|" shouldBe "x: -1234.565, 100; 2 and   s|"
      d64"$x%s|$x%12s|$x%-12s|" shouldBe "-1234.565|   -1234.565|-1234.565   |"
      d64"$x%.2f" shouldBe String.format("%.2f", new BigDecimal("-1234.565"))
      d64"$x%,012.1f|$x%(.1f|$hundred%+.3e" shouldBe String.format("%,012.1f|%(.1f|%+.3e", new BigDecimal("-1234.565"), new BigDecimal("-1234.565"), new BigDecimal("100"))
      d64"$inf%.2f ${Decimal64.NaN}%5.1f $inf $x%% \t" shouldBe "Infinity   NaN Infinity -1234.565% \t"
      d64"${1.5}%.2f" shouldBe f"${1.5}%.2f"
      d64"${7}" shouldBe "7"
      d64"no arguments" shouldBe "no arguments"
      d64"" shouldBe ""
      d64"$x" shouldBe "-1234.565"
      d64"\u20ac$x%.1f%n%%${null}${'c'}${true}${2L}$hundred%S" shouldBe "\u20ac-1234.6" + System.lineSeparator() + "%nullctrue2100"
      d64"$x%.6s|$x%-8.3S|${Decimal64.fromString("1E-30")}%S" shouldBe "-1234.|-12     |1E-30"
      d64"${0.1}%.1f${7}%03d${"%"}" shouldBe f"${0.1}%.1f${7}%03d" + "%"
      d64"$x%.291f" shouldBe "-1234.565" + "0" * 288
      d64"$x%291s" shouldBe " " * 282 + "-1234.565"
      Seq("9999999999999999", "-9999999999999999", "0.1234567890123456", "1E-291").map(Decimal64.fromString).foreach { x =>
        readFromString(d64"$x%.291f")(using bigDecimalCodec).bigDecimal.compareTo(x.toBigDecimal) shouldBe 0 // has up to 307 digits
      }
      val flagsAndWidths = Seq("", "+", " ", "(", ",", "#", ",(", ",+", "12", "-12", "012", "25", "-25", "025", "+025", "(025", "(-25", " ,(025", "#,025")

      def check(bits: Long, flagsAndWidth: String, precision: Int, conversion: Char): Unit = {
        val spec = "%" + flagsAndWidth + "." + precision + conversion
        val width = flagsAndWidth.dropWhile(ch => "-#+ 0,(".indexOf(ch) >= 0)
        var flags = flagsAndWidth.dropRight(width.length).map(ch => 1 << "-#+ 0,(".indexOf(ch)).sum
        if (conversion < 'a') flags |= 128
        val y = raw(bits)
        val arg: AnyRef =
          if (!y.isFinite) java.lang.Double.valueOf(y.toDouble)
          else if (y.signum == 0) BigDecimal.ZERO
          else if (conversion.toLower == 'g') { // JDKs before 17 select the notation before rounding
            val x = y.toBigDecimal // see comments in `toCanonizedBits`
            x.setScale(x.scale - Math.max(x.precision - Math.max(precision, 1), 0), RoundingMode.HALF_UP)
          } else y.toBigDecimal
        val expected = String.format(spec, arg)
        val w = ("0" + width).toInt
        // JDKs print one digit of the exponent instead of two ones for integers that have 10 digits
        val i = expected.toLowerCase.indexOf("e+9") + 3
        val isMalformed = i > 2 && (i == expected.length || !expected.charAt(i).isDigit)
        if (!isMalformed) withClue(s"$spec for ${y.toScientificString}: ") {
          if (conversion.toLower == 'e') Decimal64Formatter.formatScientific(y, flags, w, precision, spec) shouldBe expected
          else Decimal64Formatter.format(y, conversion.toLower, flags, w, precision, spec) shouldBe expected
          if (conversion == 'f' && flags == 0 && w == 0) Decimal64Formatter.formatFixed(y, precision, spec) shouldBe expected
        }
      }

      def checkAll(bits: Long, flagsAndWidth: String, precision: Int): Unit = {
        check(bits, flagsAndWidth, precision, 'f')
        if (flagsAndWidth.indexOf(',') < 0) {
          check(bits, flagsAndWidth, precision, 'e')
          check(bits, flagsAndWidth, precision, 'E')
        }
        if (flagsAndWidth.indexOf('#') < 0) {
          check(bits, flagsAndWidth, precision, 'g')
          check(bits, flagsAndWidth, precision, 'G')
        }
      }

      for {
        m <- Seq(0L, 1L, 4L, 5L, 9L, 10L, 95L, 99L, 100L, 999L, 12345678L, 99999999L, 100000000L, 9999999999999999L, 1234567890123456L, 5000000000000000L, 4999999999999999L)
        e <- Seq(-398, -40) ++ (-20 to 5) ++ Seq(40, 369)
        p <- Seq(0, 1, 2, 7, 15, 16, 17, 30)
        f <- Seq("", ",")
      } checkAll(toBits(0x8000000000000000L, m, -e), f, p)
      forAll(genFiniteBits, Gen.oneOf(flagsAndWidths), Gen.choose(0, 40), minSuccessful(10000))(checkAll)
      forAll(Gen.zip(Gen.choose(-9999999999999999L, 9999999999999999L), Gen.choose(0, 15), Gen.choose(-3, 25), Gen.oneOf(flagsAndWidths),
        Gen.choose(0, 20)), minSuccessful(20000)) { case (m, n, scale, f, p) =>
        checkAll(Decimal64.toUnderlying(Decimal64.fromUnscaled(m / BigInteger.TEN.pow(n).longValue, scale)), f, p)
      }
      Seq(positiveInfinity, 0xF800000000000000L, nan).foreach(bits => flagsAndWidths.foreach(f => checkAll(bits, f, 2)))
      d64"${Decimal64.fromString("1234567890")}%.3e" shouldBe "1.235e+09"
      Decimal64.fromString("10000000").show shouldBe "1E+7"
      Decimal64.fromString("9999999").show shouldBe "9999999"
      Decimal64.fromString("0.001").show shouldBe "0.001"
      Decimal64.fromString("0.0001").show shouldBe "1E-4"
      Decimal64.fromString("0E+300").show shouldBe "0"
      assertTypeError("""d64"$x%d"""")
      assertTypeError("""d64"$x%.f"""")
      assertTypeError("""d64"$x%#s"""")
      assertTypeError("""d64"$x%-f"""")
      assertTypeError("""d64"$x%,e"""")
      assertTypeError("""d64"$x%1$$f"""")
      assertTypeError("""d64"$x%"""")
      assertTypeError("""d64"$x 5%"""")
      assertTypeError("""d64"%f$x"""")
      assertTypeError("""d64"${List(x)}"""")
      assertTypeError("""d64"${Option(x)}%s"""")
      val opt: com.github.plokhotnyuk.jsoniter_scala.opt.Opt[Decimal64] = com.github.plokhotnyuk.jsoniter_scala.opt.Opt.empty
      val optWithUnit: com.github.plokhotnyuk.jsoniter_scala.opt.Opt[Decimal64Of["m"]] = com.github.plokhotnyuk.jsoniter_scala.opt.Opt.empty
      assertTypeError("""d64"$opt"""")
      assertTypeError("""d64"$opt%.2f"""")
      assertTypeError("""d64"$optWithUnit"""")
      typeCheckErrors("""d64"$opt"""").head.message should include("bits of Decimal64 can be printed for")
      intercept[IllegalArgumentException](Decimal64Formatter.formatFixed(x, -400, "%.2f"))
      intercept[IllegalArgumentException](Decimal64Formatter.formatFixed(x, 292, "%.292f"))
      intercept[IllegalArgumentException](Decimal64Formatter.formatScientific(x, 0, -1, 2, "%.2e"))
      intercept[IllegalArgumentException](Decimal64Formatter.formatScientific(x, 0, 0, 292, "%.292e"))
      intercept[IllegalArgumentException](Decimal64Formatter.format(x, 'f', 0, -500, 2, "%.2f"))
      intercept[IllegalArgumentException](Decimal64Formatter.format(x, 'g', 0, 292, 2, "%292.2g"))
      Decimal64Formatter.format(x, 'f', 0, 291, 291, "%291.291f").length should be >= 291
      typeCheckErrors("""d64"$x%.292f"""").map(_.message).mkString should include("width and precision should be less than 292: '%.292f'")
      typeCheckErrors("""d64"$x%292s"""").map(_.message).mkString should include("width and precision should be less than 292: '%292s'")
      typeCheckErrors("""d64"$x%99999999999999999999.2e"""").head.message should include("width and precision should be less than 292")
      typeCheckErrors("""StringContext("a ", " b").d64()""").head.message should include("too few arguments for interpolated string")
      typeCheckErrors("""StringContext("a").d64(x)""").head.message should include("too many arguments for interpolated string")
      typeCheckErrors("""StringContext().d64()""").head.message should include("too many arguments for interpolated string")
      typeCheckErrors("""d64"${summon[Ordering[Decimal64]]}"""").head.message should include("bits of Decimal64 can be printed for")
      typeCheckErrors("""d64"${1L}%tY"""") shouldBe empty
      typeCheckErrors("""d64"$x%tY"""").head.message should include("unsupported conversion for Decimal64: '%tY', use one of: s, f, e, g")
      typeCheckErrors("""d64"\q"""").head.message should include("invalid escape")
      typeCheckErrors("""val sc = StringContext("a"); sc.d64()""").head.message should include("only string literals are supported")
      typeCheckErrors("""val xs = List(1); StringContext("a ", "").d64(xs*)""").head.message should include("only a list of arguments is supported")
      val wildcards: List[? <: Decimal64] = List(x)
      val nested: Map[String, List[? <: Decimal64]] = Map("a" -> wildcards)
      val collection = new Decimal64Spec.Prices
      val opaque = Decimal64Spec.Price(x)
      assertTypeError("""d64"$wildcards"""")
      assertTypeError("""d64"$nested"""")
      assertTypeError("""d64"$collection"""")
      assertTypeError("""d64"${List(opaque)}"""")
      val quantity = Decimal64Spec.Quantity(x)
      val amount: Decimal64Spec.Amount = opaque
      val money = Decimal64Spec.Money[String](x)
      val length = x.as["m"]

      def bounded[T <: Decimal64](t: T): String = d64"$t ${t}%.2f"

      def boundedByOpaque[T <: Decimal64Spec.Price](t: T): String = {
        assertTypeError("""d64"${Option(t)}"""")
        d64"$t ${t}%.2f"
      }

      def member(m: Decimal64Spec.Module): String = {
        assertTypeError("""d64"${List(m.price)}"""")
        d64"${m.price} ${m.price}%.2f"
      }

      def tagged[T](t: Decimal64Spec.Price & T): String = d64"$t ${t}%.2f"

      def nestedInOtherTypes(a: Serializable & List[Decimal64], b: String | List[Decimal64], c: List[Decimal64] { def size: Int },
                             d: List[Decimal64] @unchecked): Unit =
        Seq(typeCheckErrors("""d64"$a""""), typeCheckErrors("""d64"$b""""), typeCheckErrors("""d64"$c""""), typeCheckErrors("""d64"$d""""))
          .foreach(_.head.message should include("bits of Decimal64 can be printed for"))

      nestedInOtherTypes(Nil, "", Nil, Nil)

      def unrelated[T <: Comparable[T], F[_]](t: T, ts: F[Int]): String = d64"$t $ts"

      assertTypeError("""d64"${Option(money)}"""")
      assertTypeError("""d64"${List(length)}"""")
      assertTypeError("""d64"${Decimal64Spec.PriceList(opaque)}"""")
      Seq(d64"$opaque ${opaque}%.2f", d64"$quantity ${quantity}%.2f", d64"$amount ${amount}%.2f", d64"$money ${money}%.2f",
        d64"${Decimal64Spec.Total(opaque)} ${Decimal64Spec.Total(opaque)}%.2f", bounded(quantity), boundedByOpaque(opaque),
        tagged[Any](opaque),
        d64"$length ${length}%.2f",
        member(new Decimal64Spec.Module {
          type P = Decimal64Spec.Price
          val price: P = opaque
        })).foreach { s =>
        s shouldBe d64"$x ${x}%.2f"
      }
      d64"${Decimal64.fromString("49.975").as["EUR"]}%.2f EUR" shouldBe "49.98 EUR"
      unrelated("a", List(1)) shouldBe "a List(1)"
      d64"${Nil} ${List("a")} ${Map(1 -> "b")} ${Decimal64Spec.Id(1L)}" shouldBe "List() List(a) Map(1 -> b) 1"
      val default = new Array[Decimal64](1)(0) // new arrays are filled by `0L` bits
      d64"$default ${default}%s ${default}%.2f" shouldBe "0 0 0.00"
      default.toPlainString shouldBe "0"
      default.toBigDecimal shouldBe BigDecimal.ZERO
      default.scale shouldBe 0
    }
    checkLocales()
    "support non-finite arguments of arithmetic operations" in {
      val negativeInfinity = 0xF800000000000000L
      val zero = toBits(0L, 0L, 0)
      val one = toBits(0L, 1L, 0)
      val minusOne = toBits(0x8000000000000000L, 1L, 0)

      def check(x: Long, y: Long)(sum: Long, difference: Long, product: Long, quotient: Long): Unit = {
        val (a, b) = (raw(x), raw(y))
        Decimal64.toUnderlying(a + b) shouldBe sum
        Decimal64.toUnderlying(a - b) shouldBe difference
        Decimal64.toUnderlying(a * b) shouldBe product
        Decimal64.toUnderlying(a / b) shouldBe quotient
        RoundingMode.values.foreach { mode =>
          Decimal64.toUnderlying(a.+(b, mode)) shouldBe sum
          Decimal64.toUnderlying(a.-(b, mode)) shouldBe difference
          Decimal64.toUnderlying(a.*(b, mode)) shouldBe product
          Decimal64.toUnderlying(a./(b, mode)) shouldBe quotient
        }
      }

      check(positiveInfinity, one)(positiveInfinity, positiveInfinity, positiveInfinity, positiveInfinity)
      check(positiveInfinity, minusOne)(positiveInfinity, positiveInfinity, negativeInfinity, negativeInfinity)
      check(one, positiveInfinity)(positiveInfinity, negativeInfinity, positiveInfinity, zero)
      check(minusOne, positiveInfinity)(positiveInfinity, negativeInfinity, negativeInfinity, zero)
      check(positiveInfinity, zero)(positiveInfinity, positiveInfinity, nan, positiveInfinity)
      check(zero, positiveInfinity)(positiveInfinity, negativeInfinity, nan, zero)
      check(positiveInfinity, positiveInfinity)(positiveInfinity, nan, positiveInfinity, nan)
      check(positiveInfinity, negativeInfinity)(nan, positiveInfinity, negativeInfinity, nan)
      check(positiveInfinity, 0L)(positiveInfinity, positiveInfinity, nan, positiveInfinity)
      def remainder(x: Long, y: Long): Long = Decimal64.toUnderlying(raw(x) % raw(y))

      def fma(x: Long, y: Long, z: Long): Long = {
        val r = Decimal64.toUnderlying(raw(x).fma(raw(y), raw(z)))
        RoundingMode.values.foreach { mode =>
          Decimal64.toUnderlying(raw(x).fma(raw(y), raw(z), mode)) shouldBe r
        }
        r
      }

      remainder(positiveInfinity, positiveInfinity) shouldBe nan
      remainder(zero, zero) shouldBe nan
      forAll(genNonFiniteBits) { x =>
        val expected =
          if (Decimal64.toUnderlying(raw(x)) == positiveInfinity) positiveInfinity
          else nan
        Seq(positiveInfinity -> positiveInfinity, negativeInfinity -> nan, nan -> nan, x -> expected).foreach { case (y, z) =>
          Decimal64.toUnderlying(raw(y).sqrt) shouldBe z
          RoundingMode.values.foreach(mode => Decimal64.toUnderlying(raw(y).sqrt(mode)) shouldBe z)
        }
      }
      fma(positiveInfinity, one, negativeInfinity) shouldBe nan
      fma(positiveInfinity, minusOne, negativeInfinity) shouldBe negativeInfinity
      fma(positiveInfinity, zero, one) shouldBe nan
      fma(one, one, negativeInfinity) shouldBe negativeInfinity
      forAll(genNonFiniteBits.filter(x => (x & nan) != nan), Gen.oneOf(genFiniteBits, arbitrary[Long].filter(isFinite)), minSuccessful(10000)) { (x, y) =>
        remainder(x, y) shouldBe nan
        remainder(y, x) shouldBe Decimal64.toUnderlying(canonize(raw(y)))
        fma(y, y, x) shouldBe (x & negativeInfinity)
        fma(x, y, one) shouldBe Decimal64.toUnderlying(raw(x) * raw(y))
        val infinity = x & negativeInfinity
        val signed = (x ^ Decimal64.toUnderlying(raw(y))) & 0x8000000000000000L | positiveInfinity
        val product =
          if (raw(y).toBigDecimal.signum == 0) nan
          else signed
        check(x, y)(infinity, infinity, product, signed)
        check(y, x)(infinity, infinity ^ 0x8000000000000000L, product, zero)
      }
      forAll(genNonFiniteBits, Gen.oneOf(genFiniteBits, genNonFiniteBits), minSuccessful(1000)) { (x, y) =>
        check(x | nan, y)(nan, nan, nan, nan)
        check(y, x | nan)(nan, nan, nan, nan)
        Seq(remainder(x | nan, y), remainder(y, x | nan), fma(x | nan, y, y), fma(y, x | nan, y), fma(y, y, x | nan)).foreach(_ shouldBe nan)
      }

      forAll(Gen.oneOf(genFiniteBits, genNonFiniteBits), Gen.oneOf(Gen.const(0L), genNonFiniteBits), Gen.choose(-20, 20), Gen.oneOf(RoundingMode.values.toSeq)) { (x, y, scale, mode) =>
        Seq((raw(x), raw(y)), (raw(y), raw(x))).foreach { case (a, b) =>
          (a.multiply(b, scale, mode) == a * b) shouldBe true
          (a.divide(b, scale, mode) == a / b) shouldBe true
        }
      }
    }
  }

  // Rounds by `BigDecimal.setScale`, so results of `checkAllModes` for the same values are verified by it too
  private def check(actual: Decimal64, expected: BigDecimal): Unit =
    checkBits(Decimal64.toUnderlying(actual), toCanonizedBits(expected))

  // Avoids overhead of matchers when values are equal
  private def checkBits(actual: Long, expected: Long): Unit = if (actual != expected) actual shouldBe expected

  private def checkArithmeticException(f: => Any): Unit = {
    val stackTrace =
      try {
        f
        null
      } catch {
        case ex: ArithmeticException => ex.getStackTrace
      }
    if ((stackTrace eq null) || stackTrace.length != 0) fail("expected a stackless ArithmeticException")
  }

  private def checkAllModes(expected: BigDecimal)(f: RoundingMode => Decimal64): Unit =
    checkRoundedInAllModes(expected, maxScale(expected))(f)

  // Requires the number of digits before the decimal point (or a negated number of zeros after it) of the exact result
  private def checkScaledInAllModes(scale: Int, digits: Int, exact: BigDecimal)(f: RoundingMode => Decimal64): Unit =
    checkRoundedInAllModes(exact, Math.max(Math.min(Math.min(scale, 398), 16 - digits), -999))(f)

  private def checkRoundedInAllModes(x: BigDecimal, scale: Int)(f: RoundingMode => Decimal64): Unit = {
    val expected = roundInAllModes(x, scale)
    roundingModes.foreach { mode =>
      val bits = expected(mode.ordinal)
      if (bits == nan) checkArithmeticException(f(mode))
      else checkBits(Decimal64.toUnderlying(f(mode)), bits)
    }
  }

  // Returns canonized bits for each rounding mode, or NaN if an exception is expected. Divides only once instead of rounding for
  // each mode, that is much faster with Scala.js and Scala Native. The result should have up to 16 digits after rounding down
  private def roundInAllModes(x: BigDecimal, scale: Int): Array[Long] = {
    val digits = x.scale - scale
    val sign = x.signum & 0x8000000000000000L
    var newScale = scale
    var rest = 0 // 0 for exact values, or 1, 2, and 3 when the rest is less than, equal to, or greater than a half
    val m =
      if (digits <= 0) {
        newScale = x.scale
        x.unscaledValue.abs.longValue
      } else if (digits > x.precision) { // is less than 0.1
        rest = Math.abs(x.signum)
        0L
      } else {
        val pow10 = powerOf10(digits)
        val qr = x.unscaledValue.abs.divideAndRemainder(pow10)
        if (qr(1).signum != 0) rest = Integer.signum(qr(1).shiftLeft(1).compareTo(pow10)) + 2
        qr(0).longValue
      }
    val down = toCanonizedBits(sign, m, newScale)
    var up = down
    if (rest != 0) up = toCanonizedBits(sign, m + 1L, newScale)
    val expected = new Array[Long](roundingModes.length)
    roundingModes.foreach { mode =>
      val isUp = mode match {
        case RoundingMode.UP => true
        case RoundingMode.CEILING => sign == 0L
        case RoundingMode.FLOOR => sign != 0L
        case RoundingMode.HALF_UP => rest >= 2
        case RoundingMode.HALF_DOWN => rest == 3
        case RoundingMode.HALF_EVEN => rest == 3 || rest == 2 && (m & 1L) != 0L
        case _ => false
      }
      var bits = down
      if (isUp) bits = up
      else if (mode == RoundingMode.UNNECESSARY && (rest != 0 || !isFinite(down))) bits = nan
      expected(mode.ordinal) = bits
    }
    expected
  }

  private def powerOf10(n: Int): BigInteger = {
    var pow10 = if (n < powersOf10.length) powersOf10(n) else BigInteger.TEN.pow(n)
    if (pow10 eq null) {
      pow10 = BigInteger.TEN.pow(n)
      powersOf10(n) = pow10
    }
    pow10
  }

  private def maxScale(x: BigDecimal): Int = Math.min(x.scale - Math.max(x.precision - 16, 0), 398)

  // Rounds and canonizes without using of the tested code
  private def toCanonizedBits(x: BigDecimal, roundingMode: RoundingMode = RoundingMode.HALF_EVEN): Long = {
    var r = x // `BigDecimal.round` isn't used because it can lose a digit with Scala.js and Scala Native
    val scale = maxScale(x)
    if (x.scale > scale) r = x.setScale(scale, roundingMode)
    toCanonizedBits(r.signum & 0x8000000000000000L, r.unscaledValue.abs.longValue, r.scale)
  }

  // Requires a significand up to 10^16
  private def toCanonizedBits(sign: Long, significand: Long, exactScale: Int): Long =
    if (significand == 0L) toBits(0L, 0L, 0)
    else {
      var m = significand
      var scale = exactScale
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

  // Keeps `0L` bits that fill new arrays, others are canonized as in results of constructors and operations
  private def raw(bits: Long): Decimal64 =
    if (bits == 0L) new Array[Decimal64](1)(0)
    else Decimal64.fromUnderlying(bits)

  // Replaces `0L` bits only, others are canonized already
  private def canonize(x: Decimal64): Decimal64 = Decimal64.fromUnderlying(Decimal64.toUnderlying(x))

  // Decodes any finite bits, including non-canonical ones, without using of the tested code
  private def toExactBigDecimal(bits: Long): BigDecimal = {
    val isLarge = (bits & 0x6000000000000000L) == 0x6000000000000000L
    val m =
      if (isLarge) bits & 0x7FFFFFFFFFFFFL | 0x20000000000000L
      else bits & 0x1FFFFFFFFFFFFFL
    val scale = 398 - (bits >>> (if (isLarge) 51 else 53)).toInt.&(0x3FF)
    BigDecimal.valueOf(if (m > maxSignificand) 0L else if (bits < 0L) -m else m, scale)
  }

  private def isFinite(bits: Long): Boolean = (bits & positiveInfinity) != positiveInfinity

  private def toBitsOrDefault(isDefault: Boolean, sign: Long, significand: Long, scale: Int): Long = {
    var bits = 0L
    if (!isDefault) bits = toBits(sign, significand, scale)
    bits
  }

  private def toBits(sign: Long, significand: Long, scale: Int): Long = {
    val exponent = 398L - scale
    if (significand < (1L << 53)) sign | (exponent << 53) | significand
    else sign | 0x6000000000000000L | (exponent << 51) | (significand - (1L << 53))
  }
}

object Decimal64Spec {
  opaque type Price = Decimal64

  type Amount = Price // is an alias of the opaque type

  opaque type Total = Price // hides another opaque type

  opaque type Quantity <: Decimal64 = Decimal64

  opaque type Money[Currency] = Decimal64

  opaque type PriceList = List[Price]

  opaque type Id = Long

  trait Module {
    type P <: Price
    val price: P
  }

  class Prices extends scala.collection.mutable.ArrayBuffer[Decimal64]

  object Price {
    def apply(x: Decimal64): Price = x
  }

  object Total {
    def apply(x: Price): Total = x
  }

  object Quantity {
    def apply(x: Decimal64): Quantity = x
  }

  object Money {
    def apply[Currency](x: Decimal64): Money[Currency] = x
  }

  object PriceList {
    def apply(xs: Price*): PriceList = xs.toList
  }

  object Id {
    def apply(x: Long): Id = x
  }
}
