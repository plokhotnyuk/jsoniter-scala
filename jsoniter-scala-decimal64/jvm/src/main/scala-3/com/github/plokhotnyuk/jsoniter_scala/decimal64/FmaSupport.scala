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

import com.sun.management.HotSpotDiagnosticMXBean
import java.lang.management.ManagementFactory

private[decimal64] object FmaSupport {
  // Is a constant for JIT compilers. HotSpot JVMs turn off the option when the CPU doesn't support FMA instructions. If the option
  // or the `jdk.management` module aren't available, then FMA is used only for ARM64, where the instructions are mandatory.
  // Is initialized lazily by the first conversion that needs it. The initializer depends on JDK classes only, that never refer back,
  // so it cannot cause deadlocks
  val isAvailable: Boolean =
    try ManagementFactory.getPlatformMXBean(classOf[HotSpotDiagnosticMXBean]).getVMOption("UseFMA").getValue == "true"
    catch {
      case _: Exception | _: LinkageError => System.getProperty("os.arch") == "aarch64"
    }
}
