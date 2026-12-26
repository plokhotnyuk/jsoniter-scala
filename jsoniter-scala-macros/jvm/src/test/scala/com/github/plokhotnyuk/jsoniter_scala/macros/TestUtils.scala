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

import com.github.plokhotnyuk.jsoniter_scala.core._
import java.io.{BufferedInputStream, DataInputStream, PrintWriter, StringWriter}
import org.scalatest.Assertions

object TestUtils extends Assertions {
  def assertStackOverflow(f: => Unit): String = new StringWriter {
    intercept[StackOverflowError](f).printStackTrace(new PrintWriter(this))
  }.toString

  // Returns `None` when parsing in another thread is blocked
  def readInOtherThread[A](codec: JsonValueCodec[A], json: String): Option[A] =
    runInOtherThread(readFromString[A](json)(codec))

  // Returns `None` when parsing and serialization in another thread are blocked
  def readAndWriteInOtherThread[A](codec: JsonValueCodec[A], json: String): Option[String] =
    runInOtherThread(writeToString[A](readFromString[A](json)(codec))(codec))

  private[this] def runInOtherThread[A](f: => A): Option[A] = {
    val result = new java.util.concurrent.atomic.AtomicReference[Option[A]](None)
    val thread = new Thread(new Runnable {
      def run(): Unit = result.set(Some(f))
    })
    thread.setDaemon(true)
    thread.start()
    thread.join(2000)
    result.get
  }

  // Returns a name and a bytecode size of the biggest method of the class, see the class file format:
  // https://docs.oracle.com/javase/specs/jvms/se25/html/jvms-4.html
  def maxMethodSize(cls: Class[_]): (String, Int) = {
    val in = new DataInputStream(new BufferedInputStream(cls.getResourceAsStream(s"/${cls.getName.replace('.', '/')}.class")))
    try {
      in.skipBytes(8) // magic, minor and major versions
      val names = new Array[String](in.readUnsignedShort())
      var i = 1
      while (i < names.length) {
        in.readUnsignedByte() match {
          case 1 => names(i) = in.readUTF()
          case 5 | 6 =>
            in.skipBytes(8)
            i += 1 // `Long` and `Double` constants use two entries
          case 7 | 8 | 16 | 19 | 20 => in.skipBytes(2)
          case 15 => in.skipBytes(3)
          case _ => in.skipBytes(4)
        }
        i += 1
      }
      in.skipBytes(6) // access flags, this and super classes
      in.skipBytes(in.readUnsignedShort() << 1) // interfaces

      def readMembers(): (String, Int) = (1 to in.readUnsignedShort()).foldLeft(("", 0)) { (max, _) =>
        in.skipBytes(2) // access flags
        val name = names(in.readUnsignedShort())
        in.skipBytes(2) // descriptor
        (1 to in.readUnsignedShort()).foldLeft(max) { (max, _) =>
          val attributeName = names(in.readUnsignedShort())
          val attribute = new Array[Byte](in.readInt())
          in.readFully(attribute)
          val size =
            if (attributeName == "Code") java.nio.ByteBuffer.wrap(attribute).getInt(4) // after max stack and max locals
            else 0
          if (size > max._2) (name, size)
          else max
        }
      }

      readMembers() // fields
      readMembers()
    } finally in.close()
  }
}
