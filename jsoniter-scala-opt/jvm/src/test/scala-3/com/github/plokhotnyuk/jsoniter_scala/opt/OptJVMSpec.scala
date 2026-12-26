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

package com.github.plokhotnyuk.jsoniter_scala.opt

import com.github.plokhotnyuk.jsoniter_scala.decimal64.{Decimal64, Decimal64Of}
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec

class OptFields(val i: Opt[Int], val l: Opt[Long], val d: Opt[Double], val f: Opt[Float],
                val b: Opt[Byte], val s: Opt[Short], val c: Opt[Char], val z: Opt[Boolean],
                val r: Opt[String], val m: Opt[Decimal64], val u: Opt[Decimal64Of["price"]]) {
  def area(k: Int): Opt[Int] = i.map(_ * k).filter(_ > 0)

  def sum(x: Decimal64): Opt[Decimal64] = m.map(_ + x).filter(_ > x)

  def length: Int = r.fold(0)(_.length)

  def check(): Int =
    if (i.isDefined) 1
    else 0
}

class OptJVMSpec extends AnyWordSpec with Matchers {
  "Opt" should {
    "be stored without boxing" in {
      classOf[OptFields].getDeclaredFields.map(x => (x.getName, x.getType.getName)).toSet shouldBe Set(
        ("i", "int"), ("l", "long"), ("d", "double"), ("f", "float"), ("b", "byte"), ("s", "short"),
        ("c", "char"), ("z", "byte"), ("r", "java.lang.String"), ("m", "long"), ("u", "long"))
      classOf[OptFields].getMethod("area", classOf[Int]).getReturnType shouldBe classOf[Int]
      classOf[OptFields].getMethod("sum", classOf[Long]).getReturnType shouldBe classOf[Long]
      new Array[Opt[Decimal64]](1).getClass shouldBe classOf[Array[Long]]
    }
    "not generate functions" in {
      classOf[OptFields].getDeclaredMethods.filter(_.isSynthetic) shouldBe empty
    }
  }
}
