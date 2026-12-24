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

package com.github.plokhotnyuk.jsoniter_scala.benchmark.decimal64

import com.github.plokhotnyuk.jsoniter_scala.benchmark.BenchmarkSpecBase
import java.math.BigInteger

class BigIntegersSpec extends BenchmarkSpecBase {
  private def check(x: String, expected: String): Unit = {
    BigIntegers.round(new BigInteger(x)) shouldBe new BigInteger(expected)
    BigInts.round(BigInt(x)) shouldBe BigInt(expected)
  }

  "BigIntegers and BigInts" should {
    "round to 16 digits using the half-even mode" in {
      for (sign <- Seq("", "-")) {
        check("0", "0")
        check(sign + "9999999999999999", sign + "9999999999999999")
        check(sign + "10000000000000005", sign + "10000000000000000")
        check(sign + "10000000000000015", sign + "10000000000000020")
        check(sign + "100000000000000050", sign + "100000000000000000")
        check(sign + "100000000000000051", sign + "100000000000000100")
        check(sign + "99999999999999995", sign + "100000000000000000")
      }
      (17 to 190).foreach { n => // all possible numbers of digits
        check("1" + "0" * (n - 1), "1" + "0" * (n - 1))
        check("9" * n, "1" + "0" * n)
      }
    }
    "round inexact quotients that are close to middles" in {
      for ((x, y) <- Seq((1L, 3L), (-2L, 3L), (1L, 8L), (1000000000000000500L, 1000000000000000001L), (-1000000000000000500L, 999999999999999999L))) {
        val expected = new java.math.BigDecimal(x).divide(new java.math.BigDecimal(y), java.math.MathContext.DECIMAL64)
          .setScale(BigIntegers.quotientScale).unscaledValue
        BigIntegers.divide(BigInteger.valueOf(x), BigInteger.valueOf(y)) shouldBe expected
        BigInts.divide(BigInt(x), BigInt(y)) shouldBe BigInt(expected)
      }
    }
    "throw errors for inexact conversions" in {
      val half = BigIntegers.one.shiftRight(1)
      val big = BigIntegers.one.shiftLeft(63)
      intercept[ArithmeticException](BigIntegers.toIntExact(half))
      intercept[ArithmeticException](BigIntegers.toLongExact(half))
      intercept[ArithmeticException](BigIntegers.toIntExact(big))
      intercept[ArithmeticException](BigIntegers.toLongExact(big))
      intercept[ArithmeticException](BigInts.toIntExact(BigInt(half)))
      intercept[ArithmeticException](BigInts.toLongExact(BigInt(half)))
      intercept[ArithmeticException](BigInts.toIntExact(BigInt(big)))
      intercept[ArithmeticException](BigInts.toLongExact(BigInt(big)))
    }
  }
}
