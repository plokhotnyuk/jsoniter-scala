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

package com.github.plokhotnyuk.jsoniter_scala.core

import java.lang.ref.WeakReference
import java.nio.charset.StandardCharsets.UTF_8
import java.util.concurrent.CountDownLatch
import org.scalatest.wordspec.AnyWordSpec

class FailedReadingRetentionSpec extends AnyWordSpec {
  private[this] val intCodec: JsonValueCodec[Int] = new JsonValueCodec[Int] {
    def decodeValue(in: JsonReader, default: Int): Int = in.readInt()

    def encodeValue(x: Int, out: JsonWriter): Unit = out.writeVal(x)

    def nullValue: Int = 0
  }

  // Reads the input in a separated thread that keeps its pooled reader alive until the input is checked, and returns
  // a weak reference to the input
  private[this] def readInThread(read: Array[Byte] => Any, checked: CountDownLatch): WeakReference[Array[Byte]] = {
    @volatile var ref: WeakReference[Array[Byte]] = null
    val read1 = new CountDownLatch(1)
    val t = new Thread(new Runnable {
      def run(): Unit = {
        ref = readAndForget(read)
        scrubStack(256)
        read1.countDown()
        checked.await()
      }
    })
    t.setDaemon(true)
    t.start()
    read1.await()
    ref
  }

  private[this] def readAndForget(read: Array[Byte] => Any): WeakReference[Array[Byte]] = {
    val buf = "[1]".getBytes(UTF_8) // an illegal input for parsing of `Int` values
    try read(buf)
    catch {
      case _: JsonReaderException => ()
    }
    new WeakReference(buf)
  }

  // Overwrites stale pointers to the input in the released part of the stack, because stack frames of following calls
  // can have uninitialized slots that are conservatively scanned by GC
  private[this] def scrubStack(depth: Int): Long = {
    val xs = Array.fill(4)(0L) // only to have a stack frame with some locals
    var x1, x2, x3, x4, x5, x6, x7, x8 = 0L
    if (depth > 0) x1 = scrubStack(depth - 1)
    x1 + x2 + x3 + x4 + x5 + x6 + x7 + x8 + xs.length
  }

  @volatile private[this] var garbage: Array[Byte] = null // a sink to not eliminate allocations of the garbage

  // Created in a separated method to not keep the referent in stack frames that are conservatively scanned by GC
  private[this] def newSentinel(): WeakReference[Object] = new WeakReference(new Object)

  private[this] def isCollected(ref: WeakReference[Array[Byte]]): Boolean = {
    val sentinel = newSentinel()
    val deadline = System.nanoTime + 10000000000L // 10 seconds
    while ((ref.get ne null) && System.nanoTime < deadline) {
      System.gc()
      var i = 0
      while (i < 64) {
        garbage = new Array[Byte](65536)
        i += 1
      }
      Thread.sleep(1)
    }
    if ((ref.get ne null) && (sentinel.get ne null)) cancel("garbage collections are not happening")
    ref.get eq null
  }

  "The pooled JsonReader" should {
    "not retain the provided input after failed reading" in {
      val checked = new CountDownLatch(1)
      try {
        val refs = Seq(
          "readFromArray" -> readInThread(buf => readFromArray(buf)(intCodec), checked),
          "readFromSubArray" -> readInThread(buf => readFromSubArray(buf, 0, buf.length)(intCodec), checked))
        val retained = refs.collect { case (name, ref) if !isCollected(ref) => name }
        assert(retained.isEmpty, retained.mkString("the provided input is retained after failed reading by: ", ", ", ""))
      } finally checked.countDown()
    }
  }
}
