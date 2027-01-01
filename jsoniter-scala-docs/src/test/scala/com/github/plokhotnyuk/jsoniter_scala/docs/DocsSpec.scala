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

package com.github.plokhotnyuk.jsoniter_scala.docs

import com.github.plokhotnyuk.jsoniter_scala.core._
import java.lang.management.ManagementFactory
import org.scalatest.exceptions.TestFailedException
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec

/** Helpers for checking what docs of the site tell. */
trait DocsSpec extends AnyWordSpec with Matchers {
  private val threads = ManagementFactory.getThreadMXBean.asInstanceOf[com.sun.management.ThreadMXBean]

  protected val shortErrors: ReaderConfig = ReaderConfig.withAppendHexDumpToParseException(false)

  protected def isParsed[A](json: String)(using JsonValueCodec[A]): Boolean =
    try {
      readFromString[A](json)
      true
    } catch {
      case _: JsonReaderException => false
    }

  protected def parseError(f: => Any): String =
    intercept[JsonReaderException](f).getMessage.takeWhile(_ != '\n').replaceFirst(", offset: .*", "")

  // Gets the message of the compiler from `assertCompiles`
  protected def compilationError(f: => Any): String = intercept[TestFailedException](f).getMessage

  // The minimum of many rounds skips allocations of class loading and of the first calls. Results aren't used to not box them
  protected def allocated(f: => Unit): Long = (1 to 100).foldLeft(Long.MaxValue) { (min, _) =>
    val before = threads.getCurrentThreadAllocatedBytes
    f
    Math.min(min, threads.getCurrentThreadAllocatedBytes - before)
  }

  protected def allocatedInNewThread(f: => Any): Long = {
    f // skips allocations of class loading
    var bytes = 0L
    val thread = new Thread(() => {
      val before = threads.getCurrentThreadAllocatedBytes
      f
      bytes = threads.getCurrentThreadAllocatedBytes - before
    })
    thread.start()
    thread.join()
    bytes
  }
}
