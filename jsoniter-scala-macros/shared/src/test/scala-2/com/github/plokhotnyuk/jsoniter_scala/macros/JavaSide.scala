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

package com.github.plokhotnyuk.jsoniter_scala.macros

object JavaSide {
  @named("0") val Buy: JavaSide = new JavaSide("Buy", 0)
  @named("1") val Sell: JavaSide = new JavaSide("Sell", 1)
  val Short: JavaSide = new JavaSide("Short", 2)

  val values: Array[JavaSide] = Array(Buy, Sell, Short)

  def valueOf(name: String): JavaSide =
    if (Buy.name() == name) Buy
    else if (Sell.name() == name) Sell
    else if (Short.name() == name) Short
    else throw new IllegalArgumentException(s"Unrecognized JavaSide name: $name")
}

final class JavaSide private(name: String, ordinal: Int) extends Enum[JavaSide](name, ordinal)
