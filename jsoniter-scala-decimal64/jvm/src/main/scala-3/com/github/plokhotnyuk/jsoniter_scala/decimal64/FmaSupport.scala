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

private[decimal64] object FmaSupport {
  // Is a constant for JIT compilers. A call of `Math.fma` takes less than 0.1 us when it's replaced by an instruction, including
  // calls from the interpreter, otherwise it's emulated using `BigDecimal`, that takes more than 10 us for these arguments, because
  // their exact result has about 1000 digits. The minimum time of several calls is used to ignore pauses. Results of conversions
  // don't depend on this check.
  // Is initialized lazily by the first conversion that needs it. The initializer depends on JDK classes only, that never refer back,
  // so it cannot cause deadlocks
  val isAvailable: Boolean = {
    var x = 1.1e300
    var time = Long.MaxValue
    var i = 0
    while (i < 5) {
      val start = System.nanoTime
      x = Math.fma(x, 1.1, 1.1e-300)
      time = Math.min(System.nanoTime - start, time)
      i += 1
    }
    time < 2000L && x > 0.0 // uses the result to keep calls
  }
}
