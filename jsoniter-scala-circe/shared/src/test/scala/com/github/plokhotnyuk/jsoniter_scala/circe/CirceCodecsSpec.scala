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

package com.github.plokhotnyuk.jsoniter_scala.circe

import io.circe.{Decoder, DecodingFailure, Encoder, Json, JsonNumber}
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import java.time._
import com.github.plokhotnyuk.jsoniter_scala.circe.CirceCodecs._
import com.github.plokhotnyuk.jsoniter_scala.core.JsonReader
import org.scalacheck.Arbitrary.arbitrary
import org.scalacheck.Gen
import org.scalatestplus.scalacheck.ScalaCheckPropertyChecks

class CirceCodecsSpec extends AnyWordSpec with Matchers with ScalaCheckPropertyChecks {
  "CirceCodecsSpec codecs" should {
    "decode and encode Byte" in {
      Decoder[Byte].decodeJson(Json.fromFloatOrNull(123.0f)) shouldBe Right(123.toByte)
      Decoder[Byte].decodeJson(Json.fromDoubleOrNull(123.0)) shouldBe Right(123.toByte)
      Decoder[Byte].decodeJson(Json.fromBigInt(123)) shouldBe Right(123.toByte)
      Decoder[Byte].decodeJson(Json.fromBigDecimal(123.0)) shouldBe Right(123.toByte)
      Decoder[Byte].decodeJson(Json.fromBigDecimal(127)) shouldBe Right(127.toByte)
      Decoder[Byte].decodeJson(Json.fromBigDecimal(-128)) shouldBe Right(-128.toByte)
      Decoder[Byte].decodeJson(Json.fromBigDecimal(BigDecimal("0000000000000000000"))) shouldBe Right(0.toByte)
      Decoder[Byte].decodeJson(Json.fromBigDecimal(BigDecimal("0.00000000127E+11"))) shouldBe Right(127.toByte)
      Decoder[Byte].decodeJson(Json.fromBigDecimal(BigDecimal("-0.00000000128E+11"))) shouldBe Right(-128.toByte)
      Decoder[Byte].decodeJson(Json.fromBigDecimal(BigDecimal("12700000000E-8"))) shouldBe Right(127.toByte)
      Decoder[Byte].decodeJson(Json.fromBigDecimal(BigDecimal("-12800000000E-8"))) shouldBe Right(-128.toByte)
      Decoder[Byte].decodeJson(Json.fromBigDecimal(0.123)) shouldBe Left(DecodingFailure("Byte", Nil))
      Decoder[Byte].decodeJson(Json.fromBigDecimal(BigDecimal("3.14"))) shouldBe Left(DecodingFailure("Byte", Nil))
      Decoder[Byte].decodeJson(Json.fromBigDecimal(BigDecimal("21474.83647E+5"))) shouldBe Left(DecodingFailure("Byte", Nil))
      Decoder[Byte].decodeJson(Json.fromBigDecimal(BigDecimal("21474.83648E+5"))) shouldBe Left(DecodingFailure("Byte", Nil))
      Decoder[Byte].decodeJson(Json.fromBigDecimal(BigDecimal("-21474.83648E+5"))) shouldBe Left(DecodingFailure("Byte", Nil))
      Decoder[Byte].decodeJson(Json.fromBigDecimal(BigDecimal("-21474.83649E+5"))) shouldBe Left(DecodingFailure("Byte", Nil))
      Decoder[Byte].decodeJson(Json.fromLong(128)) shouldBe Left(DecodingFailure("Byte", Nil))
      Decoder[Byte].decodeJson(Json.fromLong(-129)) shouldBe Left(DecodingFailure("Byte", Nil))
      Decoder[Byte].decodeJson(Json.fromDoubleOrNull(128.0)) shouldBe Left(DecodingFailure("Byte", Nil))
      Decoder[Byte].decodeJson(Json.fromDoubleOrNull(-129.0)) shouldBe Left(DecodingFailure("Byte", Nil))
      Decoder[Byte].decodeJson(Json.fromDoubleOrNull(1.5)) shouldBe Left(DecodingFailure("Byte", Nil))
      Decoder[Byte].decodeJson(Json.fromString("00123")) shouldBe Right(123.toByte)
      Decoder[Byte].decodeJson(Json.fromString("127")) shouldBe Right(127.toByte)
      Decoder[Byte].decodeJson(Json.fromString("-128")) shouldBe Right(-128.toByte)
      Decoder[Byte].decodeJson(Json.fromString("128")) shouldBe Left(DecodingFailure("Byte", Nil))
      Decoder[Byte].decodeJson(Json.fromString("-129")) shouldBe Left(DecodingFailure("Byte", Nil))
      Decoder[Byte].decodeJson(Json.fromString("1e1")) shouldBe Right(10.toByte)
      Decoder[Byte].decodeJson(Json.fromString("12.0")) shouldBe Right(12.toByte)
      Decoder[Byte].decodeJson(Json.fromString("1.27E2")) shouldBe Right(127.toByte)
      Decoder[Byte].decodeJson(Json.fromString("-1.28e+2")) shouldBe Right(-128.toByte)
      Decoder[Byte].decodeJson(Json.fromString("1e3")) shouldBe Left(DecodingFailure("Byte", Nil))
      Decoder[Byte].decodeJson(Json.fromString("1.5")) shouldBe Left(DecodingFailure("Byte", Nil))
      Decoder[Byte].decodeJson(Json.fromString("1.x")) shouldBe Left(DecodingFailure("Byte", Nil))
      Decoder[Byte].decodeJson(Json.fromString("1e")) shouldBe Left(DecodingFailure("Byte", Nil))
      Decoder[Byte].decodeJson(Json.fromString("1e1000000000")) shouldBe Left(DecodingFailure("Byte", Nil))
      Decoder[Byte].decodeJson(Json.fromString("1e" + "0" * 1000 + "1")) shouldBe Right(10.toByte)
      Decoder[Byte].decodeJson(Json.fromString("1e" + "1" * 1000000)) shouldBe Left(DecodingFailure("Byte", Nil))
      Decoder[Byte].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe("1e" + "1" * 1000000))) shouldBe Left(DecodingFailure("Byte", Nil))
      Decoder[Byte].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe("1" * 1000000))) shouldBe Left(DecodingFailure("Byte", Nil))
      Decoder[Byte].decodeJson(Json.fromString(" 1.0")) shouldBe Left(DecodingFailure("Byte", Nil))
      Decoder[Byte].decodeJson(Json.fromString("1." + "0" * 306)) shouldBe Right(1.toByte)
      Decoder[Byte].decodeJson(Json.fromString("1." + "0" * 307)) shouldBe Left(DecodingFailure("Byte", Nil))
      Decoder[Byte].decodeJson(Json.fromString(" 1")) shouldBe Left(DecodingFailure("Byte", Nil))
      Decoder[Byte].decodeJson(Json.fromString("1 ")) shouldBe Left(DecodingFailure("Byte", Nil))
      Decoder[Byte].decodeJson(Json.fromBigDecimal(BigDecimal("1e-1000000000"))) shouldBe Left(DecodingFailure("Byte", Nil))
      Decoder[Byte].decodeJson(Json.fromBigDecimal(BigDecimal("1e+1000000000"))) shouldBe Left(DecodingFailure("Byte", Nil))
      // Values with huge exponents above are rejected quickly by the JDK with "BigInteger would overflow supported range",
      // but rescaling of values with smaller exponents is expensive: before the fix it took ~0.75 s for each of the
      // following values, and ~22 s with ~40 MB allocated for `1e+100000000` and `1e-100000000`
      Decoder[Byte].decodeJson(Json.fromBigDecimal(BigDecimal("1e+10000000"))) shouldBe Left(DecodingFailure("Byte", Nil))
      Decoder[Byte].decodeJson(Json.fromBigDecimal(BigDecimal("1e-10000000"))) shouldBe Left(DecodingFailure("Byte", Nil))
      Decoder[Byte].decodeJson(Json.fromBigDecimal(BigDecimal(new java.math.BigDecimal(java.math.BigInteger.ONE, Int.MinValue)))) shouldBe Left(DecodingFailure("Byte", Nil))
      Decoder[Byte].decodeJson(Json.fromBigDecimal(BigDecimal(new java.math.BigDecimal(java.math.BigInteger.ONE, Int.MaxValue)))) shouldBe Left(DecodingFailure("Byte", Nil))
      Decoder[Byte].decodeJson(Json.fromBigDecimal(BigDecimal(new java.math.BigDecimal(java.math.BigInteger.TEN.pow(1000), 1000)))).map(_.toInt) shouldBe Right(1)
      Decoder[Byte].decodeJson(Json.fromBoolean(true)) shouldBe Left(DecodingFailure("Byte", Nil))
      Decoder[Byte].decodeJson(Json.Null) shouldBe Left(DecodingFailure("Byte", Nil))
      Seq("1.0" -> 1, "12.0" -> 12, "-0.5e1" -> -5, "0.5E+1" -> 5, "00.50e01" -> 5, "100e-2" -> 1, "-0.0" -> 0, "0e5" -> 0, "0e6177" -> 0, "0E-6177" -> 0).foreach {
        case (s, x) =>
          Decoder[Byte].decodeJson(Json.fromString(s)) shouldBe Right(x.toByte)
          Decoder[Byte].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe(s))) shouldBe Right(x.toByte)
      }
      Seq("1.9", "1." + "0" * 40 + "1", ".5e1", "-.5e1", "0e6178", "0E-6178", "0e7000", "0e99999999999", "-1.5", "15e-1", "100e-3", "1e-99999999999", "1e999999999", "1e2147483648", "0.1e2147483648", "1e99999999999", ".", "-.", "e1", "-e1", ".e1", "1.", "1.e1", "1e+", "1e1.0", "1.0.0", "+1.0", "--1.0", "1.0e1x", "1.0 ", "\uFF11.0", "\u0131.0").foreach { s =>
        Decoder[Byte].decodeJson(Json.fromString(s)) shouldBe Left(DecodingFailure("Byte", Nil))
        Decoder[Byte].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe(s))) shouldBe Left(DecodingFailure("Byte", Nil))
      }
      forAll(genDecimalString, minSuccessful(10000)) { s =>
        Decoder[Byte].decodeJson(Json.fromString(s)).toOption shouldBe Decoder.decodeByte.decodeJson(Json.fromString(s)).toOption
        JsonNumber.fromString(s).foreach { n =>
          Decoder[Byte].decodeJson(Json.fromJsonNumber(n)).toOption shouldBe Decoder.decodeByte.decodeJson(Json.fromJsonNumber(n)).toOption
        }
      }
      forAll(arbitrary[Byte], minSuccessful(10000)) { x =>
        Decoder[Byte].decodeJson(Json.fromString(x.toString)) shouldBe Right(x)
      }
      forAll(arbitrary[Byte], minSuccessful(10000)) { x =>
        Decoder[Byte].decodeJson(Json.fromInt(x)) shouldBe Right(x)
      }
      forAll(arbitrary[Byte], minSuccessful(10000)) { x =>
        Encoder[Byte].apply(x) shouldBe Json.fromInt(x)
      }
    }
    "decode and encode Short" in {
      Decoder[Short].decodeJson(Json.fromFloatOrNull(12345.0f)) shouldBe Right(12345.toShort)
      Decoder[Short].decodeJson(Json.fromDoubleOrNull(12345.0)) shouldBe Right(12345.toShort)
      Decoder[Short].decodeJson(Json.fromBigInt(12345)) shouldBe Right(12345.toShort)
      Decoder[Short].decodeJson(Json.fromBigDecimal(12345.0)) shouldBe Right(12345.toShort)
      Decoder[Short].decodeJson(Json.fromBigDecimal(32767)) shouldBe Right(32767.toShort)
      Decoder[Short].decodeJson(Json.fromBigDecimal(-32768)) shouldBe Right(-32768.toShort)
      Decoder[Short].decodeJson(Json.fromBigDecimal(BigDecimal("0000000000000000000"))) shouldBe Right(0.toShort)
      Decoder[Short].decodeJson(Json.fromBigDecimal(BigDecimal("0.32767E+5"))) shouldBe Right(32767)
      Decoder[Short].decodeJson(Json.fromBigDecimal(BigDecimal("-0.32768E+5"))) shouldBe Right(-32768)
      Decoder[Short].decodeJson(Json.fromBigDecimal(BigDecimal("3276700000E-5"))) shouldBe Right(32767)
      Decoder[Short].decodeJson(Json.fromBigDecimal(BigDecimal("-3276800000E-5"))) shouldBe Right(-32768)
      Decoder[Short].decodeJson(Json.fromBigDecimal(0.12345)) shouldBe Left(DecodingFailure("Short", Nil))
      Decoder[Short].decodeJson(Json.fromBigDecimal(BigDecimal("3.14"))) shouldBe Left(DecodingFailure("Short", Nil))
      Decoder[Short].decodeJson(Json.fromBigDecimal(BigDecimal("21474.83647E+5"))) shouldBe Left(DecodingFailure("Short", Nil))
      Decoder[Short].decodeJson(Json.fromBigDecimal(BigDecimal("21474.83648E+5"))) shouldBe Left(DecodingFailure("Short", Nil))
      Decoder[Short].decodeJson(Json.fromBigDecimal(BigDecimal("-21474.83648E+5"))) shouldBe Left(DecodingFailure("Short", Nil))
      Decoder[Short].decodeJson(Json.fromBigDecimal(BigDecimal("-21474.83649E+5"))) shouldBe Left(DecodingFailure("Short", Nil))
      Decoder[Short].decodeJson(Json.fromLong(32768)) shouldBe Left(DecodingFailure("Short", Nil))
      Decoder[Short].decodeJson(Json.fromLong(-32769)) shouldBe Left(DecodingFailure("Short", Nil))
      Decoder[Short].decodeJson(Json.fromDoubleOrNull(32768.0)) shouldBe Left(DecodingFailure("Short", Nil))
      Decoder[Short].decodeJson(Json.fromDoubleOrNull(-32769.0)) shouldBe Left(DecodingFailure("Short", Nil))
      Decoder[Short].decodeJson(Json.fromDoubleOrNull(1.5)) shouldBe Left(DecodingFailure("Short", Nil))
      Decoder[Short].decodeJson(Json.fromString("0012345")) shouldBe Right(12345.toShort)
      Decoder[Short].decodeJson(Json.fromString("32767")) shouldBe Right(32767.toShort)
      Decoder[Short].decodeJson(Json.fromString("-32768")) shouldBe Right(-32768.toShort)
      Decoder[Short].decodeJson(Json.fromString("32768")) shouldBe Left(DecodingFailure("Short", Nil))
      Decoder[Short].decodeJson(Json.fromString("-32769")) shouldBe Left(DecodingFailure("Short", Nil))
      Decoder[Short].decodeJson(Json.fromString("1e4")) shouldBe Right(10000.toShort)
      Decoder[Short].decodeJson(Json.fromString("3.2767e4")) shouldBe Right(32767.toShort)
      Decoder[Short].decodeJson(Json.fromString("1e5")) shouldBe Left(DecodingFailure("Short", Nil))
      Decoder[Short].decodeJson(Json.fromString("1.5")) shouldBe Left(DecodingFailure("Short", Nil))
      Decoder[Short].decodeJson(Json.fromString("1." + "0" * 306)) shouldBe Right(1.toShort)
      Decoder[Short].decodeJson(Json.fromString("1." + "0" * 307)) shouldBe Left(DecodingFailure("Short", Nil))
      Decoder[Short].decodeJson(Json.fromString("1.x")) shouldBe Left(DecodingFailure("Short", Nil))
      Decoder[Short].decodeJson(Json.fromString("1e")) shouldBe Left(DecodingFailure("Short", Nil))
      Decoder[Short].decodeJson(Json.fromString("1e-1000000000")) shouldBe Left(DecodingFailure("Short", Nil))
      Decoder[Short].decodeJson(Json.fromString("1e" + "0" * 1000 + "1")) shouldBe Right(10.toShort)
      Decoder[Short].decodeJson(Json.fromString("1e" + "1" * 1000000)) shouldBe Left(DecodingFailure("Short", Nil))
      Decoder[Short].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe("1e" + "1" * 1000000))) shouldBe Left(DecodingFailure("Short", Nil))
      Decoder[Short].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe("1" * 1000000))) shouldBe Left(DecodingFailure("Short", Nil))
      Decoder[Short].decodeJson(Json.fromString(" 1")) shouldBe Left(DecodingFailure("Short", Nil))
      Decoder[Short].decodeJson(Json.fromString("1 ")) shouldBe Left(DecodingFailure("Short", Nil))
      Decoder[Short].decodeJson(Json.fromBigDecimal(BigDecimal("1e-1000000000"))) shouldBe Left(DecodingFailure("Short", Nil))
      Decoder[Short].decodeJson(Json.fromBigDecimal(BigDecimal("1e+1000000000"))) shouldBe Left(DecodingFailure("Short", Nil))
      // Values with huge exponents above are rejected quickly by the JDK with "BigInteger would overflow supported range",
      // but rescaling of values with smaller exponents is expensive: before the fix it took ~0.75 s for each of the
      // following values, and ~22 s with ~40 MB allocated for `1e+100000000` and `1e-100000000`
      Decoder[Short].decodeJson(Json.fromBigDecimal(BigDecimal("1e+10000000"))) shouldBe Left(DecodingFailure("Short", Nil))
      Decoder[Short].decodeJson(Json.fromBigDecimal(BigDecimal("1e-10000000"))) shouldBe Left(DecodingFailure("Short", Nil))
      Decoder[Short].decodeJson(Json.fromBigDecimal(BigDecimal(new java.math.BigDecimal(java.math.BigInteger.ONE, Int.MinValue)))) shouldBe Left(DecodingFailure("Short", Nil))
      Decoder[Short].decodeJson(Json.fromBigDecimal(BigDecimal(new java.math.BigDecimal(java.math.BigInteger.ONE, Int.MaxValue)))) shouldBe Left(DecodingFailure("Short", Nil))
      Decoder[Short].decodeJson(Json.fromBigDecimal(BigDecimal(new java.math.BigDecimal(java.math.BigInteger.TEN.pow(1000), 1000)))).map(_.toInt) shouldBe Right(1)
      Decoder[Short].decodeJson(Json.fromBoolean(true)) shouldBe Left(DecodingFailure("Short", Nil))
      Decoder[Short].decodeJson(Json.Null) shouldBe Left(DecodingFailure("Short", Nil))
      Seq("1.0" -> 1, "12.0" -> 12, "-0.5e1" -> -5, "0.5E+1" -> 5, "00.50e01" -> 5, "100e-2" -> 1, "-0.0" -> 0, "0e5" -> 0, "0e6177" -> 0, "0E-6177" -> 0).foreach {
        case (s, x) =>
          Decoder[Short].decodeJson(Json.fromString(s)) shouldBe Right(x.toShort)
          Decoder[Short].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe(s))) shouldBe Right(x.toShort)
      }
      Seq("1.9", "1." + "0" * 40 + "1", ".5e1", "-.5e1", "0e6178", "0E-6178", "0e7000", "0e99999999999", "-1.5", "15e-1", "100e-3", "1e-99999999999", "1e999999999", "1e2147483648", "0.1e2147483648", "1e99999999999", ".", "-.", "e1", "-e1", ".e1", "1.", "1.e1", "1e+", "1e1.0", "1.0.0", "+1.0", "--1.0", "1.0e1x", "1.0 ", "\uFF11.0", "\u0131.0").foreach { s =>
        Decoder[Short].decodeJson(Json.fromString(s)) shouldBe Left(DecodingFailure("Short", Nil))
        Decoder[Short].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe(s))) shouldBe Left(DecodingFailure("Short", Nil))
      }
      forAll(genDecimalString, minSuccessful(10000)) { s =>
        Decoder[Short].decodeJson(Json.fromString(s)).toOption shouldBe Decoder.decodeShort.decodeJson(Json.fromString(s)).toOption
        JsonNumber.fromString(s).foreach { n =>
          Decoder[Short].decodeJson(Json.fromJsonNumber(n)).toOption shouldBe Decoder.decodeShort.decodeJson(Json.fromJsonNumber(n)).toOption
        }
      }
      forAll(arbitrary[Short], minSuccessful(10000)) { x =>
        Decoder[Short].decodeJson(Json.fromString(x.toString)) shouldBe Right(x)
      }
      forAll(arbitrary[Short], minSuccessful(10000)) { x =>
        Decoder[Short].decodeJson(Json.fromInt(x)) shouldBe Right(x)
      }
      forAll(arbitrary[Short], minSuccessful(10000)) { x =>
        Encoder[Short].apply(x) shouldBe Json.fromInt(x)
      }
    }
    "decode and encode Int" in {
      Decoder[Int].decodeJson(Json.fromBigDecimal(1234567890)) shouldBe Right(1234567890)
      Decoder[Int].decodeJson(Json.fromFloatOrNull(12345678.0f)) shouldBe Right(12345678)
      Decoder[Int].decodeJson(Json.fromDoubleOrNull(1234567890.0)) shouldBe Right(1234567890)
      Decoder[Int].decodeJson(Json.fromBigInt(1234567890)) shouldBe Right(1234567890)
      Decoder[Int].decodeJson(Json.fromBigDecimal(2147483647)) shouldBe Right(2147483647)
      Decoder[Int].decodeJson(Json.fromBigDecimal(-2147483648)) shouldBe Right(-2147483648)
      Decoder[Int].decodeJson(Json.fromBigDecimal(BigDecimal("21474.83647E+5"))) shouldBe Right(2147483647)
      Decoder[Int].decodeJson(Json.fromBigDecimal(BigDecimal("-21474.83648E+5"))) shouldBe Right(-2147483648)
      Decoder[Int].decodeJson(Json.fromBigDecimal(BigDecimal("214748364700000E-5"))) shouldBe Right(2147483647)
      Decoder[Int].decodeJson(Json.fromBigDecimal(BigDecimal("-214748364800000E-5"))) shouldBe Right(-2147483648)
      Decoder[Int].decodeJson(Json.fromBigDecimal(BigDecimal("0000000000000000000"))) shouldBe Right(0)
      Decoder[Int].decodeJson(Json.fromBigDecimal(0.123456789)) shouldBe Left(DecodingFailure("Int", Nil))
      Decoder[Int].decodeJson(Json.fromBigDecimal(BigDecimal("3.14"))) shouldBe Left(DecodingFailure("Int", Nil))
      Decoder[Int].decodeJson(Json.fromBigDecimal(BigDecimal("214748.36470E+5"))) shouldBe Left(DecodingFailure("Int", Nil))
      Decoder[Int].decodeJson(Json.fromBigDecimal(BigDecimal("21474.83648E+5"))) shouldBe Left(DecodingFailure("Int", Nil))
      Decoder[Int].decodeJson(Json.fromBigDecimal(BigDecimal("-21474.83649E+5"))) shouldBe Left(DecodingFailure("Int", Nil))
      Decoder[Int].decodeJson(Json.fromLong(2147483648L)) shouldBe Left(DecodingFailure("Int", Nil))
      Decoder[Int].decodeJson(Json.fromLong(-2147483649L)) shouldBe Left(DecodingFailure("Int", Nil))
      Decoder[Int].decodeJson(Json.fromDoubleOrNull(2147483648.0)) shouldBe Left(DecodingFailure("Int", Nil))
      Decoder[Int].decodeJson(Json.fromDoubleOrNull(-2147483649.0)) shouldBe Left(DecodingFailure("Int", Nil))
      Decoder[Int].decodeJson(Json.fromDoubleOrNull(1.5)) shouldBe Left(DecodingFailure("Int", Nil))
      Decoder[Int].decodeJson(Json.fromString("001234567890")) shouldBe Right(1234567890)
      Decoder[Int].decodeJson(Json.fromString("2147483647")) shouldBe Right(2147483647)
      Decoder[Int].decodeJson(Json.fromString("-2147483648")) shouldBe Right(-2147483648)
      Decoder[Int].decodeJson(Json.fromString("2147483648")) shouldBe Left(DecodingFailure("Int", Nil))
      Decoder[Int].decodeJson(Json.fromString("-2147483649")) shouldBe Left(DecodingFailure("Int", Nil))
      Decoder[Int].decodeJson(Json.fromString("1e9")) shouldBe Right(1000000000)
      Decoder[Int].decodeJson(Json.fromString("1E9")) shouldBe Right(1000000000)
      Decoder[Int].decodeJson(Json.fromString("1." + "0" * 306)) shouldBe Right(1)
      Decoder[Int].decodeJson(Json.fromString("1." + "0" * 306 + "E0")) shouldBe Right(1)
      Decoder[Int].decodeJson(Json.fromString("1." + "0" * 307)) shouldBe Left(DecodingFailure("Int", Nil))
      Decoder[Int].decodeJson(Json.fromString("2.147483647E9")) shouldBe Right(2147483647)
      Decoder[Int].decodeJson(Json.fromString("1e10")) shouldBe Left(DecodingFailure("Int", Nil))
      Decoder[Int].decodeJson(Json.fromString("1.5")) shouldBe Left(DecodingFailure("Int", Nil))
      Decoder[Int].decodeJson(Json.fromString("1.x")) shouldBe Left(DecodingFailure("Int", Nil))
      Decoder[Int].decodeJson(Json.fromString("1e")) shouldBe Left(DecodingFailure("Int", Nil))
      Decoder[Int].decodeJson(Json.fromString("1e1000000000")) shouldBe Left(DecodingFailure("Int", Nil))
      Decoder[Int].decodeJson(Json.fromString("1e" + "0" * 1000 + "1")) shouldBe Right(10)
      Decoder[Int].decodeJson(Json.fromString("1e" + "1" * 1000000)) shouldBe Left(DecodingFailure("Int", Nil))
      Decoder[Int].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe("1e" + "1" * 1000000))) shouldBe Left(DecodingFailure("Int", Nil))
      Decoder[Int].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe("1" * 1000000))) shouldBe Left(DecodingFailure("Int", Nil))
      Decoder[Int].decodeJson(Json.fromString("1." + "0" * 200000)) shouldBe Left(DecodingFailure("Int", Nil))
      Decoder[Int].decodeJson(Json.fromString(" 1")) shouldBe Left(DecodingFailure("Int", Nil))
      Decoder[Int].decodeJson(Json.fromString("1 ")) shouldBe Left(DecodingFailure("Int", Nil))
      Decoder[Int].decodeJson(Json.fromBigDecimal(BigDecimal("1e-1000000000"))) shouldBe Left(DecodingFailure("Int", Nil))
      Decoder[Int].decodeJson(Json.fromBigDecimal(BigDecimal("1e+1000000000"))) shouldBe Left(DecodingFailure("Int", Nil))
      // Values with huge exponents above are rejected quickly by the JDK with "BigInteger would overflow supported range",
      // but rescaling of values with smaller exponents is expensive: before the fix it took ~0.75 s for each of the
      // following values, and ~22 s with ~40 MB allocated for `1e+100000000` and `1e-100000000`
      Decoder[Int].decodeJson(Json.fromBigDecimal(BigDecimal("1e+10000000"))) shouldBe Left(DecodingFailure("Int", Nil))
      Decoder[Int].decodeJson(Json.fromBigDecimal(BigDecimal("1e-10000000"))) shouldBe Left(DecodingFailure("Int", Nil))
      Decoder[Int].decodeJson(Json.fromBigDecimal(BigDecimal(new java.math.BigDecimal(java.math.BigInteger.ONE, Int.MinValue)))) shouldBe Left(DecodingFailure("Int", Nil))
      Decoder[Int].decodeJson(Json.fromBigDecimal(BigDecimal(new java.math.BigDecimal(java.math.BigInteger.ONE, Int.MaxValue)))) shouldBe Left(DecodingFailure("Int", Nil))
      Decoder[Int].decodeJson(Json.fromBigDecimal(BigDecimal(new java.math.BigDecimal(java.math.BigInteger.TEN.pow(1000), 1000)))).map(_.toInt) shouldBe Right(1)
      Decoder[Int].decodeJson(Json.fromBoolean(true)) shouldBe Left(DecodingFailure("Int", Nil))
      Decoder[Int].decodeJson(Json.Null) shouldBe Left(DecodingFailure("Int", Nil))
      Seq("1.0" -> 1, "12.0" -> 12, "-0.5e1" -> -5, "0.5E+1" -> 5, "00.50e01" -> 5, "100e-2" -> 1, "-0.0" -> 0, "0e5" -> 0, "0e6177" -> 0, "0E-6177" -> 0).foreach {
        case (s, x) =>
          Decoder[Int].decodeJson(Json.fromString(s)) shouldBe Right(x)
          Decoder[Int].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe(s))) shouldBe Right(x)
      }
      Seq("1.9", "1." + "0" * 40 + "1", ".5e1", "-.5e1", "0e6178", "0E-6178", "0e7000", "0e99999999999", "-1.5", "15e-1", "100e-3", "1e-99999999999", "1e999999999", "1e2147483648", "0.1e2147483648", "1e99999999999", ".", "-.", "e1", "-e1", ".e1", "1.", "1.e1", "1e+", "1e1.0", "1.0.0", "+1.0", "--1.0", "1.0e1x", "1.0 ", "\uFF11.0", "\u0131.0").foreach { s =>
        Decoder[Int].decodeJson(Json.fromString(s)) shouldBe Left(DecodingFailure("Int", Nil))
        Decoder[Int].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe(s))) shouldBe Left(DecodingFailure("Int", Nil))
      }
      forAll(genDecimalString, minSuccessful(10000)) { s =>
        Decoder[Int].decodeJson(Json.fromString(s)).toOption shouldBe Decoder.decodeInt.decodeJson(Json.fromString(s)).toOption
        JsonNumber.fromString(s).foreach { n =>
          Decoder[Int].decodeJson(Json.fromJsonNumber(n)).toOption shouldBe Decoder.decodeInt.decodeJson(Json.fromJsonNumber(n)).toOption
        }
      }
      forAll(arbitrary[Int], minSuccessful(10000)) { x =>
        Decoder[Int].decodeJson(Json.fromString(x.toString)) shouldBe Right(x)
      }
      forAll(arbitrary[Int], minSuccessful(10000)) { x =>
        Decoder[Int].decodeJson(Json.fromInt(x)) shouldBe Right(x)
      }
      forAll(arbitrary[Int], minSuccessful(10000)) { x =>
        Encoder[Int].apply(x) shouldBe Json.fromInt(x)
      }
    }
    "decode and encode Long" in {
      Decoder[Long].decodeJson(Json.fromBigDecimal(BigDecimal("1234567890123456789"))) shouldBe Right(1234567890123456789L)
      Decoder[Long].decodeJson(Json.fromFloatOrNull(12345678.0f)) shouldBe Right(12345678L)
      Decoder[Long].decodeJson(Json.fromDoubleOrNull(1234567890123456.0)) shouldBe Right(1234567890123456L)
      Decoder[Long].decodeJson(Json.fromBigInt(1234567890123456789L)) shouldBe Right(1234567890123456789L)
      Decoder[Long].decodeJson(Json.fromBigDecimal(BigDecimal("92233720368547.75807E+5"))) shouldBe Right(9223372036854775807L)
      Decoder[Long].decodeJson(Json.fromBigDecimal(BigDecimal("-92233720368547.75808E+5"))) shouldBe Right(-9223372036854775808L)
      Decoder[Long].decodeJson(Json.fromBigDecimal(BigDecimal("922337203685477580700000E-5"))) shouldBe Right(9223372036854775807L)
      Decoder[Long].decodeJson(Json.fromBigDecimal(BigDecimal("-922337203685477580800000E-5"))) shouldBe Right(-9223372036854775808L)
      Decoder[Long].decodeJson(Json.fromBigDecimal(BigDecimal("0000000000000000000"))) shouldBe Right(0)
      Decoder[Long].decodeJson(Json.fromBigDecimal(0.1234567890123456)) shouldBe Left(DecodingFailure("Long", Nil))
      Decoder[Long].decodeJson(Json.fromBigDecimal(BigDecimal("3.14"))) shouldBe Left(DecodingFailure("Long", Nil))
      Decoder[Long].decodeJson(Json.fromBigDecimal(BigDecimal("92233720368547.75808E+5"))) shouldBe Left(DecodingFailure("Long", Nil))
      Decoder[Long].decodeJson(Json.fromBigDecimal(BigDecimal("-92233720368547.75809E+5"))) shouldBe Left(DecodingFailure("Long", Nil))
      Decoder[Long].decodeJson(Json.fromBigDecimal(BigDecimal("12345678901234567890"))) shouldBe Left(DecodingFailure("Long", Nil))
      Decoder[Long].decodeJson(Json.fromBigDecimal(BigDecimal("1234567890123456789.0"))) shouldBe Right(1234567890123456789L)
      Decoder[Long].decodeJson(Json.fromDoubleOrNull(1e19)) shouldBe Left(DecodingFailure("Long", Nil))
      Decoder[Long].decodeJson(Json.fromDoubleOrNull(-1e19)) shouldBe Left(DecodingFailure("Long", Nil))
      Decoder[Long].decodeJson(Json.fromDoubleOrNull(1.5)) shouldBe Left(DecodingFailure("Long", Nil))
      Decoder[Long].decodeJson(Json.fromString("001234567890123456789")) shouldBe Right(1234567890123456789L)
      Decoder[Long].decodeJson(Json.fromString("9223372036854775807")) shouldBe Right(9223372036854775807L)
      Decoder[Long].decodeJson(Json.fromString("-9223372036854775808")) shouldBe Right(-9223372036854775808L)
      Decoder[Long].decodeJson(Json.fromString("9223372036854775808")) shouldBe Left(DecodingFailure("Long", Nil))
      Decoder[Long].decodeJson(Json.fromString("-9223372036854775809")) shouldBe Left(DecodingFailure("Long", Nil))
      Decoder[Long].decodeJson(Json.fromString("1e18")) shouldBe Right(1000000000000000000L)
      Decoder[Long].decodeJson(Json.fromString("-9.223372036854775808E18")) shouldBe Right(-9223372036854775808L)
      Decoder[Long].decodeJson(Json.fromString("1e19")) shouldBe Left(DecodingFailure("Long", Nil))
      Decoder[Long].decodeJson(Json.fromString("1.5")) shouldBe Left(DecodingFailure("Long", Nil))
      Decoder[Long].decodeJson(Json.fromString("1." + "0" * 306)) shouldBe Right(1L)
      Decoder[Long].decodeJson(Json.fromString("1." + "0" * 307)) shouldBe Left(DecodingFailure("Long", Nil))
      Decoder[Long].decodeJson(Json.fromString("1.x")) shouldBe Left(DecodingFailure("Long", Nil))
      Decoder[Long].decodeJson(Json.fromString("1e")) shouldBe Left(DecodingFailure("Long", Nil))
      Decoder[Long].decodeJson(Json.fromString("1e1000000000")) shouldBe Left(DecodingFailure("Long", Nil))
      Decoder[Long].decodeJson(Json.fromString("1e" + "0" * 1000 + "1")) shouldBe Right(10L)
      Decoder[Long].decodeJson(Json.fromString("1e" + "1" * 1000000)) shouldBe Left(DecodingFailure("Long", Nil))
      Decoder[Long].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe("1e" + "1" * 1000000))) shouldBe Left(DecodingFailure("Long", Nil))
      Decoder[Long].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe("1" * 1000000))) shouldBe Left(DecodingFailure("Long", Nil))
      Decoder[Long].decodeJson(Json.fromString(" 1")) shouldBe Left(DecodingFailure("Long", Nil))
      Decoder[Long].decodeJson(Json.fromString("1 ")) shouldBe Left(DecodingFailure("Long", Nil))
      Decoder[Long].decodeJson(Json.fromBigDecimal(BigDecimal("1e-1000000000"))) shouldBe Left(DecodingFailure("Long", Nil))
      Decoder[Long].decodeJson(Json.fromBigDecimal(BigDecimal("1e+1000000000"))) shouldBe Left(DecodingFailure("Long", Nil))
      // Values with huge exponents above are rejected quickly by the JDK with "BigInteger would overflow supported range",
      // but rescaling of values with smaller exponents is expensive: before the fix it took ~0.75 s for each of the
      // following values, and ~22 s with ~40 MB allocated for `1e+100000000` and `1e-100000000`
      Decoder[Long].decodeJson(Json.fromBigDecimal(BigDecimal("1e+10000000"))) shouldBe Left(DecodingFailure("Long", Nil))
      Decoder[Long].decodeJson(Json.fromBigDecimal(BigDecimal("1e-10000000"))) shouldBe Left(DecodingFailure("Long", Nil))
      Decoder[Long].decodeJson(Json.fromBigDecimal(BigDecimal(new java.math.BigDecimal(java.math.BigInteger.ONE, Int.MinValue)))) shouldBe Left(DecodingFailure("Long", Nil))
      Decoder[Long].decodeJson(Json.fromBigDecimal(BigDecimal(new java.math.BigDecimal(java.math.BigInteger.ONE, Int.MaxValue)))) shouldBe Left(DecodingFailure("Long", Nil))
      Decoder[Long].decodeJson(Json.fromBigDecimal(BigDecimal(new java.math.BigDecimal(java.math.BigInteger.TEN.pow(1000), 1000)))).map(_.toInt) shouldBe Right(1)
      Decoder[Long].decodeJson(Json.fromBoolean(true)) shouldBe Left(DecodingFailure("Long", Nil))
      Decoder[Long].decodeJson(Json.Null) shouldBe Left(DecodingFailure("Long", Nil))
      Seq("1.0" -> 1, "12.0" -> 12, "-0.5e1" -> -5, "0.5E+1" -> 5, "00.50e01" -> 5, "100e-2" -> 1, "-0.0" -> 0, "0e5" -> 0, "0e6177" -> 0, "0E-6177" -> 0).foreach {
        case (s, x) =>
          Decoder[Long].decodeJson(Json.fromString(s)) shouldBe Right(x.toLong)
          Decoder[Long].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe(s))) shouldBe Right(x.toLong)
      }
      Seq("1.9", "1." + "0" * 40 + "1", ".5e1", "-.5e1", "0e6178", "0E-6178", "0e7000", "0e99999999999", "-1.5", "15e-1", "100e-3", "1e-99999999999", "1e999999999", "1e2147483648", "0.1e2147483648", "1e99999999999", ".", "-.", "e1", "-e1", ".e1", "1.", "1.e1", "1e+", "1e1.0", "1.0.0", "+1.0", "--1.0", "1.0e1x", "1.0 ", "\uFF11.0", "\u0131.0").foreach { s =>
        Decoder[Long].decodeJson(Json.fromString(s)) shouldBe Left(DecodingFailure("Long", Nil))
        Decoder[Long].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe(s))) shouldBe Left(DecodingFailure("Long", Nil))
      }
      forAll(genDecimalString, minSuccessful(10000)) { s =>
        Decoder[Long].decodeJson(Json.fromString(s)).toOption shouldBe Decoder.decodeLong.decodeJson(Json.fromString(s)).toOption
        JsonNumber.fromString(s).foreach { n =>
          Decoder[Long].decodeJson(Json.fromJsonNumber(n)).toOption shouldBe Decoder.decodeLong.decodeJson(Json.fromJsonNumber(n)).toOption
        }
      }
      forAll(arbitrary[Long], minSuccessful(10000)) { x =>
        Decoder[Long].decodeJson(Json.fromString(x.toString)) shouldBe Right(x)
      }
      forAll(arbitrary[Long], minSuccessful(10000)) { x =>
        Decoder[Long].decodeJson(Json.fromLong(x)) shouldBe Right(x)
      }
      forAll(arbitrary[Long], minSuccessful(10000)) { x =>
        Encoder[Long].apply(x) shouldBe Json.fromLong(x)
      }
    }
    "decode and encode Float" in {
      Decoder[Float].decodeJson(Json.fromLong(12345678L)) shouldBe Right(12345678.0f)
      Decoder[Float].decodeJson(Json.fromDoubleOrNull(12345678.0)) shouldBe Right(12345678.0f)
      Decoder[Float].decodeJson(Json.fromBigInt(12345678)) shouldBe Right(12345678.0f)
      Decoder[Float].decodeJson(Json.fromBigDecimal(BigDecimal("12345678.0"))) shouldBe Right(12345678.0f)
      Decoder[Float].decodeJson(Json.fromString("0012345678.0")) shouldBe Right(12345678.0f)
      Decoder[Float].decodeJson(Json.fromString(" 1.0")) shouldBe Left(DecodingFailure("Float", Nil))
      Decoder[Float].decodeJson(Json.fromString("1.0 ")) shouldBe Left(DecodingFailure("Float", Nil))
      Decoder[Float].decodeJson(Json.fromBoolean(true)) shouldBe Left(DecodingFailure("Float", Nil))
      Decoder[Float].decodeJson(Json.Null).map(_.isNaN) shouldBe Right(true)
      forAll(arbitrary[Float], minSuccessful(10000)) { x =>
        Decoder[Float].decodeJson(Json.fromString(x.toString)).getOrElse(null) shouldBe x
      }
      forAll(arbitrary[Float], minSuccessful(10000)) { x =>
        Json.fromFloat(x).foreach(Decoder[Float].decodeJson(_).getOrElse(null) shouldBe x)
      }
      Encoder[Float].apply(Float.NaN) shouldBe Json.Null
      Encoder[Float].apply(Float.PositiveInfinity) shouldBe Json.Null
      Encoder[Float].apply(Float.NegativeInfinity) shouldBe Json.Null
      forAll(arbitrary[Float], minSuccessful(10000)) { x =>
        Encoder[Float].apply(x) shouldBe Json.fromFloat(x).getOrElse(Json.Null)
      }
    }
    "decode and encode Double" in {
      Decoder[Double].decodeJson(Json.fromLong(1234567890123456L)) shouldBe Right(1234567890123456.0)
      Decoder[Double].decodeJson(Json.fromFloatOrNull(12345678.0f)) shouldBe Right(12345678.0)
      Decoder[Double].decodeJson(Json.fromBigInt(1234567890123456L)) shouldBe Right(1234567890123456.0)
      Decoder[Double].decodeJson(Json.fromBigDecimal(BigDecimal("1234567890123456"))) shouldBe Right(1234567890123456.0)
      Decoder[Double].decodeJson(Json.fromString("001234567890123456.0")) shouldBe Right(1234567890123456.0)
      Decoder[Double].decodeJson(Json.fromString(" 1.0")) shouldBe Left(DecodingFailure("Double", Nil))
      Decoder[Double].decodeJson(Json.fromString("1.0 ")) shouldBe Left(DecodingFailure("Double", Nil))
      Decoder[Double].decodeJson(Json.fromBoolean(true)) shouldBe Left(DecodingFailure("Double", Nil))
      Decoder[Double].decodeJson(Json.Null).map(_.isNaN) shouldBe Right(true)
      forAll(arbitrary[Double], minSuccessful(10000)) { x =>
        Decoder[Double].decodeJson(Json.fromString(x.toString)).getOrElse(null) shouldBe x
      }
      forAll(arbitrary[Double], minSuccessful(10000)) { x =>
        Json.fromDouble(x).foreach(Decoder[Double].decodeJson(_).getOrElse(null) shouldBe x)
      }
      Encoder[Double].apply(Double.NaN) shouldBe Json.Null
      Encoder[Double].apply(Double.PositiveInfinity) shouldBe Json.Null
      Encoder[Double].apply(Double.NegativeInfinity) shouldBe Json.Null
      forAll(arbitrary[Double], minSuccessful(10000)) { x =>
        Encoder[Double].apply(x) shouldBe Json.fromDouble(x).getOrElse(Json.Null)
      }
    }
    "decode and encode BigInt" in {
      Seq("1234567890123456789012345678901234567890.0", "123456789012345678901234567890123456789.0e1").foreach { s =>
        val x = BigInt("1234567890123456789012345678901234567890")
        Decoder[BigInt].decodeJson(Json.fromString(s)) shouldBe Right(x)
        Decoder[BigInt].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe(s))) shouldBe Right(x)
      }
      Decoder[BigInt].decodeJson(Json.fromLong(1234567890123456789L)).getOrElse(null) shouldBe BigInt(1234567890123456789L)
      Decoder[BigInt].decodeJson(Json.fromFloatOrNull(12345678.0f)).getOrElse(null) shouldBe BigInt(12345678)
      Decoder[BigInt].decodeJson(Json.fromDoubleOrNull(1234567890123456.0)).getOrElse(null) shouldBe BigInt(1234567890123456L)
      Decoder[BigInt].decodeJson(Json.fromBigDecimal(BigDecimal("12345678901234567890"))).getOrElse(null) shouldBe BigInt("12345678901234567890")
      Decoder[BigInt].decodeJson(Json.fromBigDecimal(BigDecimal("0e+1000000000"))).getOrElse(null) shouldBe BigInt(0)
      Decoder[BigInt].decodeJson(Json.fromBigDecimal(BigDecimal("1e+306"))).getOrElse(null) shouldBe BigInt(10).pow(306)
      Decoder[BigInt].decodeJson(Json.fromBigDecimal(BigDecimal("1e+307"))) shouldBe Left(DecodingFailure("BigInt", Nil))
      Decoder[BigInt].decodeJson(Json.fromBigDecimal(BigDecimal(BigInt(10).pow(306)))).getOrElse(null) shouldBe BigInt(10).pow(306)
      Decoder[BigInt].decodeJson(Json.fromBigDecimal(BigDecimal(BigInt(10).pow(307)))) shouldBe Left(DecodingFailure("BigInt", Nil))
      Decoder[BigInt].decodeJson(Json.fromBigDecimal(BigDecimal(BigInt(10).pow(5000)))) shouldBe Left(DecodingFailure("BigInt", Nil))
      Decoder[BigInt].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe("1e306"))).getOrElse(null) shouldBe BigInt(10).pow(306)
      Decoder[BigInt].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe("1e307"))) shouldBe Left(DecodingFailure("BigInt", Nil))
      Decoder[BigInt].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe("1." + "0" * 306))).getOrElse(null) shouldBe BigInt(1)
      Decoder[BigInt].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe("1." + "0" * 307))) shouldBe Left(DecodingFailure("BigInt", Nil))
      Decoder[BigInt].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe("1" * 200000))) shouldBe Left(DecodingFailure("BigInt", Nil))
      Decoder[BigInt].decodeJson(Json.fromBigInt(BigInt(10).pow(306))).getOrElse(null) shouldBe BigInt(10).pow(306)
      Decoder[BigInt].decodeJson(Json.fromBigInt(BigInt(10).pow(307))) shouldBe Left(DecodingFailure("BigInt", Nil))
      Decoder[BigInt].decodeJson(Json.fromDoubleOrNull(1e306)).getOrElse(null) shouldBe BigInt(10).pow(306)
      Decoder[BigInt].decodeJson(Json.fromDoubleOrNull(1e307)) shouldBe Left(DecodingFailure("BigInt", Nil))
      Decoder[BigInt].decodeJson(Json.fromBigDecimal(BigDecimal("1." + "0" * 306 + "e+306"))).getOrElse(null) shouldBe BigInt(10).pow(306)
      Decoder[BigInt].decodeJson(Json.fromBigDecimal(BigDecimal("12300e-2"))).getOrElse(null) shouldBe BigInt(123)
      Decoder[BigInt].decodeJson(Json.fromBigDecimal(BigDecimal("1.5"))) shouldBe Left(DecodingFailure("BigInt", Nil))
      Decoder[BigInt].decodeJson(Json.fromString("001")).getOrElse(null) shouldBe BigInt(1)
      Decoder[BigInt].decodeJson(Json.fromString("12345678901234567890")).getOrElse(null) shouldBe BigInt("12345678901234567890")
      Decoder[BigInt].decodeJson(Json.fromString("1e2")).getOrElse(null) shouldBe BigInt(100)
      Decoder[BigInt].decodeJson(Json.fromString("12300e-2")).getOrElse(null) shouldBe BigInt(123)
      Decoder[BigInt].decodeJson(Json.fromString("1e306")).getOrElse(null) shouldBe BigInt(10).pow(306)
      Decoder[BigInt].decodeJson(Json.fromString("1e307")) shouldBe Left(DecodingFailure("BigInt", Nil))
      Decoder[BigInt].decodeJson(Json.fromString("1.5")) shouldBe Left(DecodingFailure("BigInt", Nil))
      Decoder[BigInt].decodeJson(Json.fromString("1.x")) shouldBe Left(DecodingFailure("BigInt", Nil))
      Decoder[BigInt].decodeJson(Json.fromString("1e")) shouldBe Left(DecodingFailure("BigInt", Nil))
      Decoder[BigInt].decodeJson(Json.fromString("1e1000000000")) shouldBe Left(DecodingFailure("BigInt", Nil))
      Decoder[BigInt].decodeJson(Json.fromString("1e" + "0" * 1000 + "1")).getOrElse(null) shouldBe BigInt(10)
      Decoder[BigInt].decodeJson(Json.fromString("1e" + "1" * 1000000)) shouldBe Left(DecodingFailure("BigInt", Nil))
      Decoder[BigInt].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe("1e" + "0" * 1000 + "1"))).getOrElse(null) shouldBe BigInt(10)
      Decoder[BigInt].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe("1e" + "1" * 1000000))) shouldBe Left(DecodingFailure("BigInt", Nil))
      Decoder[BigInt].decodeJson(Json.fromString("1." + "0" * 200000)) shouldBe Left(DecodingFailure("BigInt", Nil))
      Decoder[BigInt].decodeJson(Json.fromString("9" * 307)).getOrElse(null) shouldBe BigInt("9" * 307)
      Decoder[BigInt].decodeJson(Json.fromString("9" * 308)) shouldBe Left(DecodingFailure("BigInt", Nil))
      Decoder[BigInt].decodeJson(Json.fromString(" 1")) shouldBe Left(DecodingFailure("BigInt", Nil))
      Decoder[BigInt].decodeJson(Json.fromString("1 ")) shouldBe Left(DecodingFailure("BigInt", Nil))
      Decoder[BigInt].decodeJson(Json.fromBigDecimal(BigDecimal("1e-1000000000"))) shouldBe Left(DecodingFailure("BigInt", Nil))
      Decoder[BigInt].decodeJson(Json.fromBigDecimal(BigDecimal("1e+1000000000"))) shouldBe Left(DecodingFailure("BigInt", Nil))
      // Values with huge exponents above are rejected quickly by the JDK with "BigInteger would overflow supported range",
      // but rescaling of values with smaller exponents is expensive: before the fix it took ~0.75 s for each of the
      // following values, and ~22 s with ~40 MB allocated for `1e+100000000` and `1e-100000000`
      Decoder[BigInt].decodeJson(Json.fromBigDecimal(BigDecimal("1e+10000000"))) shouldBe Left(DecodingFailure("BigInt", Nil))
      Decoder[BigInt].decodeJson(Json.fromBigDecimal(BigDecimal("1e-10000000"))) shouldBe Left(DecodingFailure("BigInt", Nil))
      Decoder[BigInt].decodeJson(Json.fromBigDecimal(BigDecimal(new java.math.BigDecimal(java.math.BigInteger.ONE, Int.MinValue)))) shouldBe Left(DecodingFailure("BigInt", Nil))
      Decoder[BigInt].decodeJson(Json.fromBigDecimal(BigDecimal(new java.math.BigDecimal(java.math.BigInteger.ONE, Int.MaxValue)))) shouldBe Left(DecodingFailure("BigInt", Nil))
      Decoder[BigInt].decodeJson(Json.fromBigDecimal(BigDecimal(new java.math.BigDecimal(java.math.BigInteger.TEN.pow(1000), 1000)))).map(_.toInt) shouldBe Right(1)
      Decoder[BigInt].decodeJson(Json.fromBoolean(true)) shouldBe Left(DecodingFailure("BigInt", Nil))
      Decoder[BigInt].decodeJson(Json.Null) shouldBe Left(DecodingFailure("BigInt", Nil))
      Seq("1.0" -> 1, "12.0" -> 12, "-0.5e1" -> -5, "0.5E+1" -> 5, "00.50e01" -> 5, "100e-2" -> 1, "-0.0" -> 0, "0e5" -> 0, "0e6177" -> 0, "0E-6177" -> 0).foreach {
        case (s, x) =>
          Decoder[BigInt].decodeJson(Json.fromString(s)) shouldBe Right(BigInt(x))
          Decoder[BigInt].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe(s))) shouldBe Right(BigInt(x))
      }
      Seq("1.9", "1." + "0" * 40 + "1", ".5e1", "-.5e1", "0e6178", "0E-6178", "0e7000", "0e99999999999", "-1.5", "15e-1", "100e-3", "1e-99999999999", "1e999999999", "1e2147483648", "0.1e2147483648", "1e99999999999", ".", "-.", "e1", "-e1", ".e1", "1.", "1.e1", "1e+", "1e1.0", "1.0.0", "+1.0", "--1.0", "1.0e1x", "1.0 ", "\uFF11.0", "\u0131.0").foreach { s =>
        Decoder[BigInt].decodeJson(Json.fromString(s)) shouldBe Left(DecodingFailure("BigInt", Nil))
        Decoder[BigInt].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe(s))) shouldBe Left(DecodingFailure("BigInt", Nil))
      }
      forAll(genDecimalString, minSuccessful(10000)) { s =>
        Decoder[BigInt].decodeJson(Json.fromString(s)).toOption shouldBe Decoder.decodeBigInt.decodeJson(Json.fromString(s)).toOption
        JsonNumber.fromString(s).foreach { n =>
          Decoder[BigInt].decodeJson(Json.fromJsonNumber(n)).toOption shouldBe Decoder.decodeBigInt.decodeJson(Json.fromJsonNumber(n)).toOption
        }
      }
      forAll(arbitrary[BigInt], minSuccessful(10000)) { x =>
        Decoder[BigInt].decodeJson(Json.fromString(x.toString)).getOrElse(null) shouldBe x
      }
      forAll(arbitrary[BigInt], minSuccessful(10000)) { x =>
        Decoder[BigInt].decodeJson(Json.fromBigInt(x)).getOrElse(null) shouldBe x
      }
      forAll(arbitrary[BigInt], minSuccessful(10000)) { x =>
        Encoder[BigInt].apply(x) shouldBe Json.fromBigInt(x)
      }
    }
    "decode BigInt with a custom limit for the number of digits" in {
      val decoder = io.circe.JsoniterScalaCodec.bigIntCodec(BigInt(_), 5)
      decoder.decodeJson(Json.fromBigDecimal(BigDecimal("1e+3"))) shouldBe Right(BigInt(1000))
      decoder.decodeJson(Json.fromBigDecimal(BigDecimal("99990e-1"))) shouldBe Right(BigInt(9999))
      decoder.decodeJson(Json.fromBigDecimal(BigDecimal("1e+4"))) shouldBe Left(DecodingFailure("BigInt", Nil))
      decoder.decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe("1e3"))) shouldBe Right(BigInt(1000))
      decoder.decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe("1e4"))) shouldBe Left(DecodingFailure("BigInt", Nil))
      decoder.decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe("1.000"))) shouldBe Right(BigInt(1))
      decoder.decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe("1.0000"))) shouldBe Left(DecodingFailure("BigInt", Nil))
      decoder.decodeJson(Json.fromBigInt(BigInt(9999))) shouldBe Right(BigInt(9999))
      decoder.decodeJson(Json.fromBigInt(BigInt(10000))) shouldBe Left(DecodingFailure("BigInt", Nil))
      decoder.decodeJson(Json.fromDoubleOrNull(1234.0)) shouldBe Right(BigInt(1234))
      decoder.decodeJson(Json.fromDoubleOrNull(1e4)) shouldBe Left(DecodingFailure("BigInt", Nil))
      decoder.decodeJson(Json.fromFloatOrNull(1234.0f)) shouldBe Right(BigInt(1234))
      decoder.decodeJson(Json.fromFloatOrNull(1e4f)) shouldBe Left(DecodingFailure("BigInt", Nil))
      decoder.decodeJson(Json.fromString("1e3")) shouldBe Right(BigInt(1000))
      decoder.decodeJson(Json.fromString("1e4")) shouldBe Left(DecodingFailure("BigInt", Nil))
      decoder.decodeJson(Json.fromString("1.000")) shouldBe Right(BigInt(1))
      decoder.decodeJson(Json.fromString("1.0000")) shouldBe Left(DecodingFailure("BigInt", Nil))
    }
    "decode and encode BigDecimal" in {
      Decoder[BigDecimal].decodeJson(Json.fromLong(1234567890123456789L)).getOrElse(null) shouldBe BigDecimal(1234567890123456789L)
      Decoder[BigDecimal].decodeJson(Json.fromFloatOrNull(12345678.0f)).getOrElse(null) shouldBe BigDecimal(12345678)
      Decoder[BigDecimal].decodeJson(Json.fromDoubleOrNull(1234567890123456.0)).getOrElse(null) shouldBe BigDecimal(1234567890123456L)
      Decoder[BigDecimal].decodeJson(Json.fromBigInt(BigInt("12345678901234567890"))).getOrElse(null) shouldBe BigDecimal("12345678901234567890")
      Decoder[BigDecimal].decodeJson(Json.fromBigDecimal(BigDecimal("1234567890123456789012345678901234567890"))).getOrElse(null) shouldBe
        BigDecimal("1234567890123456789012345678901235E+6")
      Decoder[BigDecimal].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe("1234567890123456789012345678901234567890"))).getOrElse(null) shouldBe
        BigDecimal("1234567890123456789012345678901235E+6")
      Decoder[BigDecimal].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe("1.23e2"))).getOrElse(null) shouldBe BigDecimal("123")
      Decoder[BigDecimal].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe("1e10000000000"))) shouldBe Left(DecodingFailure("BigDecimal", Nil))
      Decoder[BigDecimal].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe("1e" + "0" * 1000 + "1"))).getOrElse(null) shouldBe BigDecimal(10)
      Decoder[BigDecimal].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe("1e-" + "1" * 1000000))) shouldBe Left(DecodingFailure("BigDecimal", Nil))
      Decoder[BigDecimal].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe("1" * 307))).getOrElse(null) shouldBe
        BigDecimal("1" * 307).apply(JsonReader.bigDecimalMathContext)
      Decoder[BigDecimal].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe("1" * 308))) shouldBe Left(DecodingFailure("BigDecimal", Nil))
      Decoder[BigDecimal].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe("1." + "1" * 200000))) shouldBe Left(DecodingFailure("BigDecimal", Nil))
      Decoder[BigDecimal].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe("1e-6177"))).getOrElse(null) shouldBe BigDecimal("1e-6177")
      Decoder[BigDecimal].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe("1e-6178"))) shouldBe Left(DecodingFailure("BigDecimal", Nil))
      Decoder[BigDecimal].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe("1e+6177"))).getOrElse(null) shouldBe BigDecimal("1e+6177")
      Decoder[BigDecimal].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe("1e+6178"))) shouldBe Left(DecodingFailure("BigDecimal", Nil))
      Seq("0.0" -> "0.0", "-0.0" -> "0.0", "0e-400" -> "0E-400", "0e+6177" -> "0E+6177").foreach { case (s, x) => // the scale of zeros is kept
        Decoder[BigDecimal].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe(s))).map(_.toString) shouldBe Right(x)
      }
      Seq("0e6178", "0E-6178", "0e7000", ".5", "-.5").foreach { s =>
        Decoder[BigDecimal].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe(s))) shouldBe Left(DecodingFailure("BigDecimal", Nil))
      }
      Decoder[BigDecimal].decodeJson(Json.fromBigDecimal(BigDecimal("1e-6177"))).getOrElse(null) shouldBe BigDecimal("1e-6177")
      Decoder[BigDecimal].decodeJson(Json.fromBigDecimal(BigDecimal("1e-6178"))) shouldBe Left(DecodingFailure("BigDecimal", Nil))
      Decoder[BigDecimal].decodeJson(Json.fromBigDecimal(BigDecimal("1e+6177"))).getOrElse(null) shouldBe BigDecimal("1e+6177")
      Decoder[BigDecimal].decodeJson(Json.fromBigDecimal(BigDecimal("1e+6178"))) shouldBe Left(DecodingFailure("BigDecimal", Nil))
      Decoder[BigDecimal].decodeJson(Json.fromBigDecimal(BigDecimal("1" * 40 + "e-6180"))).getOrElse(null) shouldBe
        BigDecimal("1" * 34 + "e-6174").apply(JsonReader.bigDecimalMathContext) // the scale is checked after rounding
      Decoder[BigDecimal].decodeJson(Json.fromBigDecimal(BigDecimal(new java.math.BigDecimal(java.math.BigInteger.ONE, Int.MinValue)))) shouldBe Left(DecodingFailure("BigDecimal", Nil))
      Decoder[BigDecimal].decodeJson(Json.fromBigDecimal(BigDecimal(new java.math.BigDecimal(java.math.BigInteger.ONE, Int.MaxValue)))) shouldBe Left(DecodingFailure("BigDecimal", Nil))
      Decoder[BigDecimal].decodeJson(Json.fromBigDecimal(BigDecimal(new java.math.BigDecimal(new java.math.BigInteger("1" * 40), Int.MinValue + 1)))) shouldBe Left(DecodingFailure("BigDecimal", Nil))
      Decoder[BigDecimal].decodeJson(Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe("1" * 40 + "e2147483647"))) shouldBe Left(DecodingFailure("BigDecimal", Nil))
      Seq(Json.fromLong(1L), Json.fromBigDecimal(BigDecimal("1.0", java.math.MathContext.UNLIMITED)), Json.fromJsonNumber(JsonNumber.fromDecimalStringUnsafe("1.0")),
        Json.fromDoubleOrNull(1.0), Json.fromString("1.0")).foreach { json =>
        Decoder[BigDecimal].decodeJson(json).map(_.mc) shouldBe Right(JsonReader.bigDecimalMathContext)
      }
      Decoder[BigDecimal].decodeJson(Json.fromString("001.0")).getOrElse(null) shouldBe BigDecimal(1.0)
      Decoder[BigDecimal].decodeJson(Json.fromString("12345678901234567890")).getOrElse(null) shouldBe BigDecimal("12345678901234567890")
      Decoder[BigDecimal].decodeJson(Json.fromString("1e-6177")).getOrElse(null) shouldBe BigDecimal("1e-6177")
      Decoder[BigDecimal].decodeJson(Json.fromString("1e-6178")) shouldBe Left(DecodingFailure("BigDecimal", Nil))
      Decoder[BigDecimal].decodeJson(Json.fromString("1" * 307)).getOrElse(null) shouldBe BigDecimal("1" * 307).apply(JsonReader.bigDecimalMathContext)
      Decoder[BigDecimal].decodeJson(Json.fromString("1" * 308)) shouldBe Left(DecodingFailure("BigDecimal", Nil))
      Decoder[BigDecimal].decodeJson(Json.fromString(" 1.0")) shouldBe Left(DecodingFailure("BigDecimal", Nil))
      Decoder[BigDecimal].decodeJson(Json.fromString("1.0 ")) shouldBe Left(DecodingFailure("BigDecimal", Nil))
      Decoder[BigDecimal].decodeJson(Json.fromBoolean(true)) shouldBe Left(DecodingFailure("BigDecimal", Nil))
      Decoder[BigDecimal].decodeJson(Json.Null) shouldBe Left(DecodingFailure("BigDecimal", Nil))
      forAll(arbitrary[BigDecimal], minSuccessful(10000)) { x =>
        val y = x.apply(JsonReader.bigDecimalMathContext)
        Decoder[BigDecimal].decodeJson(Json.fromString(x.toString)).getOrElse(null) shouldBe y
      }
      forAll(arbitrary[BigDecimal], minSuccessful(10000)) { x =>
        val y = x.apply(JsonReader.bigDecimalMathContext)
        Decoder[BigDecimal].decodeJson(Json.fromBigDecimal(x)).getOrElse(null) shouldBe y
      }
      forAll(arbitrary[BigDecimal], minSuccessful(10000)) { x =>
        Encoder[BigDecimal].apply(x) shouldBe Json.fromBigDecimal(x)
      }
    }
    "decode and encode Duration" in {
      verifyDecoding[Duration]("Duration", Duration.ofMillis(System.currentTimeMillis()))
      verifyEncoding[Duration](Duration.ofMillis(System.currentTimeMillis()))
    }
    "decode and encode Instant" in {
      verifyDecoding[Instant]("Instant", Instant.now())
      verifyEncoding[Instant](Instant.now())
    }
    "decode and encode LocalDate" in {
      verifyDecoding[LocalDate]("LocalDate", LocalDate.now())
      verifyEncoding[LocalDate](LocalDate.now())
    }
    "decode and encode LocalDateTime" in {
      verifyDecoding[LocalDateTime]("LocalDateTime", LocalDateTime.now())
      verifyEncoding[LocalDateTime](LocalDateTime.now())
    }
    "decode and encode LocalTime" in {
      verifyDecoding[LocalTime]("LocalTime", LocalTime.now())
      verifyEncoding[LocalTime](LocalTime.now())
    }
    "decode and encode MonthDay" in {
      verifyDecoding[MonthDay]("MonthDay", MonthDay.now())
      verifyEncoding[MonthDay](MonthDay.now())
    }
    "decode and encode OffsetDateTime" in {
      verifyDecoding[OffsetDateTime]("OffsetDateTime", OffsetDateTime.now())
      verifyEncoding[OffsetDateTime](OffsetDateTime.now())
    }
    "decode and encode OffsetTime" in {
      verifyDecoding[OffsetTime]("OffsetTime", OffsetTime.now())
      verifyEncoding[OffsetTime](OffsetTime.now())
    }
    "decode and encode Period" in {
      verifyDecoding[Period]("Period", Period.ofYears(Year.now().getValue))
      verifyDecoding[Period]("Period", Period.of(1, 2, 3))
      verifyEncoding[Period](Period.ofYears(Year.now().getValue))
    }
    "decode and encode YearMonth" in {
      verifyDecoding[YearMonth]("YearMonth", YearMonth.now())
      verifyEncoding[YearMonth](YearMonth.now())
    }
    "decode and encode Year" in {
      verifyDecoding[Year]("Year", Year.now())
      verifyEncoding[Year](Year.now())
    }
    "decode and encode ZonedDateTime" in {
      verifyDecoding[ZonedDateTime]("ZonedDateTime", ZonedDateTime.now())
      Decoder[ZonedDateTime].decodeJson(Json.fromString("+999999999-12-31T23:59:59Z[Asia/Tokyo]")) shouldBe
        Left(DecodingFailure("ZonedDateTime", Nil))
      verifyEncoding[ZonedDateTime](ZonedDateTime.now())
    }
  }

  // numeric strings with a fraction or an exponent, including malformed ones
  val genDecimalString: Gen[String] = for {
    sign <- Gen.oneOf("", "", "-", "+")
    integral <- Gen.oneOf(Gen.numStr.map("0" + _.take(20)), Gen.oneOf("0", "00", "1", "127", "128", "32768", "2147483648", "9223372036854775807", "9223372036854775808"))
    zeros <- Gen.choose(0, 5).map("0" * _)
    fraction <- Gen.oneOf(Gen.const(""), Gen.const("."), Gen.numStr.map("." + _.take(20)), Gen.choose(1, 20).map("." + "0" * _))
    exponent <- Gen.oneOf(Gen.oneOf("", "e", "E-", "e1.0"), Gen.choose(-25, 25).map("e" + _), Gen.choose(0, 25).map("E+0" + _))
    s = sign + integral + zeros + fraction + exponent
    if s.exists(ch => ch == '.' || ch == 'e' || ch == 'E')
  } yield s

  def verifyDecoding[A: Decoder](name: String, x: A): Unit = {
    Decoder[A].decodeJson(Json.fromString(x.toString)).getOrElse(null) shouldBe x
    Decoder[A].decodeJson(Json.fromString(" " + x.toString)).left.getOrElse(null) shouldBe DecodingFailure(name, Nil)
    Decoder[A].decodeJson(Json.fromString(x.toString + " ")).left.getOrElse(null) shouldBe DecodingFailure(name, Nil)
    Decoder[A].decodeJson(Json.Null).left.getOrElse(null) shouldBe DecodingFailure(name, Nil)
    Decoder[A].decodeJson(Json.fromString("X")).left.getOrElse(null) shouldBe DecodingFailure(name, Nil)
    Decoder[A].decodeJson(Json.fromString("X" * 200)).left.getOrElse(null) shouldBe DecodingFailure(name, Nil)
    Decoder[A].decodeJson(Json.fromString("X" * 513)).left.getOrElse(null) shouldBe DecodingFailure(name, Nil)
    Decoder[A].decodeJson(Json.fromString("Ї")).left.getOrElse(null) shouldBe DecodingFailure(name, Nil)
  }

  def verifyEncoding[A: Encoder](x: A): Unit = Encoder[A].apply(x) shouldBe Json.fromString(x.toString)
}