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

import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import java.lang.management.ManagementFactory
import java.nio.charset.StandardCharsets.ISO_8859_1

class OptFields(val i: Opt[Int], val l: Opt[Long], val d: Opt[Double], val f: Opt[Float],
                val b: Opt[Byte], val s: Opt[Short], val c: Opt[Char], val z: Opt[Boolean],
                val r: Opt[String], val o: Opt[OptSpec.Score], val u: Opt[OptSpec.Id],
                val a: Opt[IArray[Int]]) {
  def area(k: Int): Opt[Int] = i.map(_ * k).filter(_ > 0)

  def length: Int = r.fold(0)(_.length) + a.fold(0)(_.length)

  def sum(x: Opt[Long]): Long = l.flatMap(y => x.map(_ + y)).orElse(x).getOrElse(0L)

  def isSame(x: OptFields): Boolean = d === x.d && z === x.z && r =!= x.r || c.exists(_ == 'a')

  def toOptions: (Option[Int], Option[String]) = (i.toOption, r.toOption)

  def fromOptions(x: Option[Short], y: Option[String]): Boolean = Opt.fromOption(x).isEmpty || Opt.fromOption(y).isEmpty

  def other(x: Opt[Long]): Boolean = i.nonEmpty && l.contains(1L) && d.forall(_ > 0.0) && r.contains("VVV") &&
    f.filterNot(_ > 0.0f).knownSize == 0 && l.zip(x).isDefined && r.orNull != null && z.toRight(0).isRight && c.toLeft(0).isLeft

  def collected: Opt[String] = i.collect {
    case 1 => "one"
    case x if x > 1 => r.getOrElse("many")
  }

  def unzipped: (Opt[Int], Opt[Long]) = i.zip(l).unzip

  def created(x: Boolean): Opt[Int] = Opt.when(x)(1).orElse(Opt.unless(x)(2))

  def toCollections: Seq[Any] = i.toList ++ l.iterator ++ d.toSeq

  def check(): Int =
    if (i.isDefined) 1
    else 0
}

// Is the example from docs, arguments don't allow the compiler to calculate the result
object OptPixels {
  def pixels(width: Int, height: Int): Opt[Int] = for {
    w <- Opt(width)
    h <- Opt(height)
  } yield w * h

  def pixelsOfOptions(width: Int, height: Int): Option[Int] = for {
    w <- Option(width)
    h <- Option(height)
  } yield w * h
}

class OptJVMSpec extends AnyWordSpec with Matchers {
  // The minimum of few rounds skips allocations of class loading, and JIT compilers have no time to remove other ones
  private def allocated(f: () => Unit): Long = {
    val threads = ManagementFactory.getThreadMXBean.asInstanceOf[com.sun.management.ThreadMXBean]
    val id = Thread.currentThread.getId
    (1 to 10).foldLeft(Long.MaxValue) { (min, _) =>
      val before = threads.getThreadAllocatedBytes(id)
      f()
      Math.min(min, threads.getThreadAllocatedBytes(id) - before)
    }
  }

  "Opt" should {
    "be stored without boxing" in {
      classOf[OptFields].getDeclaredFields.map(x => (x.getName, x.getType.getName)).toSet shouldBe Set(
        ("i", "int"), ("l", "long"), ("d", "double"), ("f", "float"), ("b", "byte"), ("s", "short"),
        ("c", "char"), ("z", "byte"), ("r", "java.lang.String"), ("o", "int"), ("u", "long"),
        ("a", "java.lang.Object")) // is the same for all Scala versions
      classOf[OptFields].getMethod("area", classOf[Int]).getReturnType shouldBe classOf[Int]
      new Array[Opt[Long]](1).getClass shouldBe classOf[Array[Long]]
    }
    "not generate functions" in {
      classOf[OptFields].getDeclaredMethods.filter(_.isSynthetic) shouldBe empty
    }
    "not box values, create functions, or allocate other instances" in {
      classOf[OptNoAllocations].getDeclaredMethods.filter(_.isSynthetic) shouldBe empty
      val in = classOf[OptNoAllocations].getResourceAsStream("OptNoAllocations.class")
      try {
        val constants = new String(in.readAllBytes, ISO_8859_1)
        constants should include("opt/OptImpl$")
        constants should not include "BoxesRunTime"
        constants should not include "LambdaMetafactory"
        constants should not include "scala/Function"
        constants should not include "scala/PartialFunction"
        constants should not include "scala/Tuple"
        constants should not include "scala/Some"
        constants should not include "scala/collection"
        constants should not include "$anon"
        constants should not include "opt/Opt$package$"
        constants should not include "opt/Opt$;"
      } finally in.close()
      classOf[OptNoAllocations].getClassLoader.getResource(classOf[OptNoAllocations].getName.replace('.', '/') + "$$anon$1.class") shouldBe null
    }
    "not allocate in `for` expressions" in {
      OptPixels.pixels(300, 250).get shouldBe 75000
      OptPixels.getClass.getDeclaredMethods.map(_.getName).filter(_.contains("pixels$")) shouldBe empty
      allocated(() => OptPixels.pixels(300, 250)) shouldBe 0L
      allocated(() => OptPixels.pixelsOfOptions(300, 250)) should be > 0L // checks that allocations are found
    }
    "not add unused references to singletons" in { // otherwise the bytecode of big methods can exceed the limit of HotSpot JVMs
      val in = classOf[OptFields].getResourceAsStream("OptFields.class")
      try {
        val constants = new String(in.readAllBytes, ISO_8859_1)
        constants should include("opt/OptImpl$") // is used for checks of reserved values
        constants should not include "opt/Opt$package$"
        constants should not include "opt/Opt$;"
      } finally in.close()
    }
  }
}
