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

import org.scalatest.{Outcome, TestSuite, TestSuiteMixin}
import scala.scalajs.js

trait Decimal64LocaleChecks extends TestSuiteMixin { this: TestSuite =>
  // Each `Throwable` is a JavaScript error that captures stack frames on creation even with `NoStackTrace`, that is slow in tests
  // with all rounding modes. A single frame is enough to detect exceptions that aren't stackless
  abstract override protected def withFixture(test: NoArgTest): Outcome = {
    val error = js.Dynamic.global.Error
    val default = error.stackTraceLimit
    error.stackTraceLimit = 1
    try super.withFixture(test)
    finally error.stackTraceLimit = default
  }

  def checkLocales(): Unit = () // the root locale is always used on this platform
}
