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
import scala.compiletime.testing.typeCheckErrors

case class Address(city: Opt[String] = Opt.empty, zip: Opt[Int] = Opt.empty)

case class Person(name: String, address: Opt[Address] = Opt.empty)

object OptSpec {
  enum Color {
    case Red, Green
  }

  opaque type Score <: Int = Int

  def score(x: Int): Score = x

  opaque type Id <: Long | Unit = Long

  object Id {
    transparent inline given Opt.LongBits[Id] = IdBits
  }

  object IdBits extends Opt.LongBits[Id] {
    def equal(x: Long, y: Long): Boolean = x == y
  }

  def id(x: Long): Id = x

  opaque type Abs <: Long | Unit = Long

  object Abs {
    transparent inline given Opt.LongBits[Abs] = AbsBits
  }

  object AbsBits extends Opt.LongBits[Abs] {
    def equal(x: Long, y: Long): Boolean = Math.abs(x) == Math.abs(y)
  }

  def abs(x: Long): Abs = x

  def equalAbs(x: Opt[Abs], y: Opt[Abs]): Boolean = AbsBits.equal(x.asInstanceOf[Long], y.asInstanceOf[Long])

  opaque type Ids <: IArray[Int] = IArray[Int]

  def ids(xs: Int*): Ids = IArray(xs*)

  opaque type Unbounded = Int

  def unbounded(x: Int): Unbounded = x
}

class OptSpec extends AnyWordSpec with Matchers {
  import OptSpec._

  // Turns off the implicit conversion of ScalaTest to test `===` of `Opt`
  override def convertToEqualizer[T](left: T): Equalizer[T] = new Equalizer(left)

  private def unexpected(): Nothing = throw new IllegalStateException("should not be evaluated")

  private val noString: String = null.asInstanceOf[String]

  private val rnd = new java.util.Random(42)

  // Checks that all methods work in the same way as for `Option`
  private inline def verifyAsOption[A](xs: Seq[A]): Unit = {
    val empty = Opt.empty[A]
    empty.isDefined shouldBe false
    empty.isEmpty shouldBe true
    empty.toOption shouldBe None
    Opt.fromOption[A](None).isDefined shouldBe false
    (empty === Opt.empty[A]) shouldBe true
    (empty =!= Opt.empty[A]) shouldBe false
    empty.fold(1)(_ => unexpected()) shouldBe 1
    empty.exists(_ => unexpected()) shouldBe false
    empty.filter(_ => unexpected()).isDefined shouldBe false
    empty.map(_ => unexpected(): Int).isDefined shouldBe false
    empty.flatMap(_ => unexpected(): Opt[Int]).isDefined shouldBe false
    empty.foreach(_ => unexpected())
    intercept[NoSuchElementException](empty.get)
    xs.foreach { x =>
      def same(y: A): Boolean = x.equals(y) // unlike `==` is `true` for `NaN` and `false` for zeros with different signs

      val opt = Opt[A](x)
      opt.isDefined shouldBe true
      opt.isEmpty shouldBe false
      same(opt.get) shouldBe true
      same(opt.unsafeGet) shouldBe true
      same(Opt.unchecked[A](x).get) shouldBe true
      same(Opt.fromOption[A](Some(x)).get) shouldBe true
      same(opt.toOption.get) shouldBe true
      same(opt.getOrElse(unexpected())) shouldBe true
      same(empty.getOrElse(x)) shouldBe true
      same(opt.orElse(unexpected()).get) shouldBe true
      same(empty.orElse(opt).get) shouldBe true
      opt.fold(unexpected(): Boolean)(same) shouldBe true
      opt.exists(same) shouldBe true
      opt.exists(!same(_)) shouldBe false
      same(opt.filter(same).get) shouldBe true
      opt.filter(!same(_)).isDefined shouldBe false
      same(Opt(1).map[A](_ => x).get) shouldBe true
      opt.map(same).get shouldBe true
      opt.flatMap(y => Opt(same(y))).get shouldBe true
      var n = 0
      opt.foreach(y => if (same(y)) n += 1)
      n shouldBe 1
      (opt === empty) shouldBe false
      (empty === opt) shouldBe false
      (opt =!= empty) shouldBe true
      xs.foreach { y =>
        (opt === Opt[A](y)) shouldBe x == y
        (opt =!= Opt[A](y)) shouldBe x != y
      }
    }
  }

  private def zip(x: Person): Int = x.address.flatMap(_.zip).getOrElse(0)

  "Opt" should {
    "store all values of primitives except reserved ones" in {
      for (x <- Seq(Int.MinValue + 1, -1, 0, 1, Int.MaxValue)) Opt(x).toOption shouldBe Some(x)
      for (x <- Seq(Long.MinValue + 1, -1L, 0L, 1L, Long.MaxValue)) Opt(x).toOption shouldBe Some(x)
      for (x <- Seq(Double.NegativeInfinity, -0.0, 0.0, Double.MinPositiveValue, Double.MaxValue)) Opt(x).toOption shouldBe Some(x)
      for (x <- Seq(Float.NegativeInfinity, -0.0f, 0.0f, Float.MinPositiveValue, Float.MaxValue)) Opt(x).toOption shouldBe Some(x)
      for (x <- Byte.MinValue + 1 to Byte.MaxValue) Opt(x.toByte).toOption shouldBe Some(x.toByte)
      for (x <- Short.MinValue + 1 to Short.MaxValue) if (Opt(x.toShort).get != x) fail()
      for (x <- 0 until Char.MaxValue) if (Opt(x.toChar).get != x) fail()
      Opt(true).toOption shouldBe Some(true)
      Opt(false).toOption shouldBe Some(false)
      verifyAsOption[Int](Seq[Int](0, 1, -1, Int.MaxValue, Int.MinValue + 1) ++ Seq.fill(30)(rnd.nextInt()).filter(_ != Int.MinValue))
      verifyAsOption[Long](Seq[Long](0L, 1L, -1L, Long.MaxValue, Long.MinValue + 1) ++ Seq.fill(30)(rnd.nextLong()).filter(_ != Long.MinValue))
      verifyAsOption[Double](Seq[Double](0.0, -0.0, 1.0, Double.NaN, Double.PositiveInfinity, Double.NegativeInfinity, Double.MaxValue) ++ Seq.fill(30)(java.lang.Double.longBitsToDouble(rnd.nextLong())).filter(_ != Double.MinValue))
      verifyAsOption[Float](Seq[Float](0.0f, -0.0f, 1.0f, Float.NaN, Float.PositiveInfinity, Float.NegativeInfinity, Float.MaxValue) ++ Seq.fill(30)(java.lang.Float.intBitsToFloat(rnd.nextInt())).filter(_ != Float.MinValue))
      verifyAsOption[Byte](Seq[Byte](0, 1, -1, Byte.MaxValue, -127) ++ Seq.fill(30)(rnd.nextInt().toByte).filter(_ != Byte.MinValue))
      verifyAsOption[Short](Seq[Short](0, 1, -1, Short.MaxValue, -32767) ++ Seq.fill(30)(rnd.nextInt().toShort).filter(_ != Short.MinValue))
      verifyAsOption[Char](Seq[Char]('\u0000', 'a', '\ud800', '\ufffe') ++ Seq.fill(30)(rnd.nextInt().toChar).filter(_ != Char.MaxValue))
      verifyAsOption[Boolean](Seq(true, false))
      assert(Opt(Double.NaN).get.isNaN)
      assert(Opt(Float.NaN).get.isNaN)
    }
    "not allow to store reserved values" in {
      intercept[IllegalArgumentException](Opt(Int.MinValue)).getMessage shouldBe "value is reserved for Opt.empty"
      intercept[IllegalArgumentException](Opt(Long.MinValue))
      intercept[IllegalArgumentException](Opt(Double.MinValue))
      intercept[IllegalArgumentException](Opt(Float.MinValue))
      intercept[IllegalArgumentException](Opt(Byte.MinValue))
      intercept[IllegalArgumentException](Opt(Short.MinValue))
      intercept[IllegalArgumentException](Opt(Char.MaxValue))
      intercept[IllegalArgumentException](Opt(1).map(_ + Int.MaxValue))
    }
    "store values of reference types" in {
      Opt("VVV").toOption shouldBe Some("VVV")
      Opt(noString).toOption shouldBe None
      Opt(List(1)).get shouldBe List(1)
      verifyAsOption[String](Seq("", "VVV", new String("VVV")) ++ Seq.fill(10)(rnd.nextInt(5).toString))
      verifyAsOption[List[Int]](Seq(Nil, List(1), List(1), List(1, 2)))
      verifyAsOption[java.lang.Integer](Seq[java.lang.Integer](Int.MinValue, 0, 1000, 1000))
      verifyAsOption["a" | "b"](Seq["a" | "b"]("a", "b"))
      verifyAsOption["a"](Seq["a"]("a"))
      verifyAsOption[1 | 2](Seq[1 | 2](1, 2))
      verifyAsOption[Color](Color.values.toSeq)
      verifyAsOption[Color.Red.type](Seq[Color.Red.type](Color.Red))
      val ints = IArray(1, 2)
      verifyAsOption[IArray[Int]](Seq(IArray[Int](), ints, ints, IArray(1, 2))) // are compared by references as other arrays
      verifyAsOption[IArray[String]](Seq(IArray("VVV"), IArray("VVV")))
      verifyAsOption[IArray[IArray[Int]]](Seq(IArray(ints), IArray(ints)))
      verifyAsOption[Array[Int]](Seq(Array(1, 2), Array(1, 2)))
      Opt(IArray(1, 2)).map(_.length).get shouldBe 2
      Opt(1).map(x => IArray(x)).get(0) shouldBe 1
      Opt(null.asInstanceOf[IArray[Int]]).isEmpty shouldBe true
      val nullable: String | Null = noString
      Opt(nullable.asInstanceOf[String]).isEmpty shouldBe true
    }
    "store values of opaque types with upper bounds" in {
      verifyAsOption[Score](Seq(score(0), score(1), score(Int.MaxValue)))
      verifyAsOption[Id](Seq(id(0L), id(1L), id(-1L), id(Long.MaxValue)))
      verifyAsOption[Ids](Seq(ids(), ids(1, 2)))
      Opt(score(1)).get shouldBe 1
      Opt.empty[Score].isEmpty shouldBe true
      intercept[IllegalArgumentException](Opt(score(Int.MinValue)))
      Opt(id(1L)).get shouldBe id(1L)
      Opt.empty[Id].isEmpty shouldBe true
      (Opt(id(1L)) === Opt(id(1L))) shouldBe true
      (Opt(id(1L)) =!= Opt.empty[Id]) shouldBe true
      (Opt(abs(1L)) === Opt(abs(-1L))) shouldBe true
      equalAbs(Opt(abs(1L)), Opt(abs(-1L))) shouldBe true // `===` compares bits in the scope of the opaque type
      equalAbs(Opt(abs(1L)), Opt.empty[Abs]) shouldBe false
      typeCheckErrors("Opt(unbounded(1))").map(_.message).mkString should include("upper bound")
    }
    "have the empty value for all supported types" in {
      Opt.empty[Int].isEmpty shouldBe true
      Opt.empty[Long].isEmpty shouldBe true
      Opt.empty[Double].isEmpty shouldBe true
      Opt.empty[Float].isEmpty shouldBe true
      Opt.empty[Byte].isEmpty shouldBe true
      Opt.empty[Short].isEmpty shouldBe true
      Opt.empty[Char].isEmpty shouldBe true
      Opt.empty[Boolean].isEmpty shouldBe true
      Opt.empty[Boolean].getOrElse(true) shouldBe true
      Opt.empty[String].isEmpty shouldBe true
      new Array[Opt[Int]](1)(0).toOption shouldBe Some(0) // new arrays aren't filled by the empty value
      Array.fill(1)(Opt.empty[Int]).head.isEmpty shouldBe true
      val map = new java.util.HashMap[String, Opt[Int]]
      map.getOrDefault("VVV", Opt.empty[Int]).isEmpty shouldBe true
      map.put("VVV", Opt(1))
      map.getOrDefault("VVV", Opt.empty[Int]).get shouldBe 1
      intercept[NoSuchElementException](Opt.empty[Int].get)
      intercept[NoSuchElementException](Opt.empty[String].get)
    }
    "transform values" in {
      Opt(2).map(_ * 1.5).get shouldBe 3.0
      Opt("VVV").map(_.length).get shouldBe 3
      Opt(1).map(_ => noString).isEmpty shouldBe true
      Opt.empty[Int].map(_ => unexpected(): Int).isEmpty shouldBe true
      Opt(2).flatMap(x => Opt(x + 1L)).get shouldBe 3L
      Opt.empty[Int].flatMap(_ => unexpected(): Opt[Int]).isEmpty shouldBe true
      Opt(2).filter(_ > 1).get shouldBe 2
      Opt(2).filter(_ > 2).isEmpty shouldBe true
      Opt.empty[Int].filter(_ => unexpected()).isEmpty shouldBe true
      (for (x <- Opt(2) if x > 1) yield x + 1).get shouldBe 3
      (for (x <- Opt(2) if x > 2) yield x + 1).isEmpty shouldBe true
    }
    "return values or alternatives" in {
      Opt(1).getOrElse(unexpected()) shouldBe 1
      Opt.empty[Int].getOrElse(2) shouldBe 2
      Opt(1).orElse(unexpected()).get shouldBe 1
      Opt.empty[Int].orElse(Opt(2)).get shouldBe 2
      Opt(1).fold(unexpected(): Int)(_ + 1) shouldBe 2
      Opt.empty[Int].fold(0)(_ => unexpected()) shouldBe 0
      Opt(1).fold("none")(_.toString) shouldBe "1"
      Opt(true).fold("none")(_.toString) shouldBe "true"
      Opt.empty[String].fold("none")(_.toString) shouldBe "none"
      Opt(1).exists(_ == 1) shouldBe true
      Opt.empty[Int].exists(_ => unexpected()) shouldBe false
      var sum = 0
      Opt(1).foreach(sum += _)
      Opt.empty[Int].foreach(_ => unexpected())
      sum shouldBe 1
    }
    "convert options" in {
      Opt.fromOption(Some(1)).get shouldBe 1
      Opt.fromOption(None: Option[Int]).isEmpty shouldBe true
      Opt.fromOption(Some("VVV"): Option[String]).get shouldBe "VVV"
    }
    "compare values" in {
      (Opt(1) === Opt(1)) shouldBe true
      (Opt(1) =!= Opt.empty[Int]) shouldBe true
      (Opt.empty[Double] === Opt.empty[Double]) shouldBe true
      (Opt.empty[Double] === Opt(1.0)) shouldBe false
      (Opt(false) === Opt.empty[Boolean]) shouldBe false
      (Opt(new String("VVV")) === Opt("VVV")) shouldBe true
      (Opt.empty[String] === Opt.empty[String]) shouldBe true
      (Opt["VVV"]("VVV") =!= Opt["VVV"]("VVV")) shouldBe false
      (Opt["VVV"]("VVV") =!= Opt.empty["VVV"]) shouldBe true
      (Opt(Double.NaN) === Opt(Double.NaN)) shouldBe false
      (Opt(1) === Opt(1) && Opt(true) =!= Opt(false) || Opt(1) =!= Opt(1)) shouldBe true // doesn't need more parentheses
      Person("A", Opt(Address(Opt("B"), Opt(1)))) shouldBe Person("A", Opt(Address(Opt("B"), Opt(1))))
      Person("A") should not be Person("A", Opt(Address()))
    }
    "be used in fields of case classes" in {
      zip(Person("A", Opt(Address(zip = Opt(1))))) shouldBe 1
      zip(Person("A", Opt(Address()))) shouldBe 0
      zip(Person("A")) shouldBe 0
      assertCompiles(
        """object Directives { def get(x: Int): Int = x }
          |import Directives._
          |import com.github.plokhotnyuk.jsoniter_scala.opt._
          |get(1)""".stripMargin)
    }
    "evaluate the receiver once" in {
      var n = 0
      def next(): Opt[Int] = {
        n += 1
        Opt(n)
      }
      next().map(_ + 1).filter(_ > 0).getOrElse(0) shouldBe 2
      n shouldBe 1
    }
    "not compile unsafe or unsupported usage" in {
      assertDoesNotCompile("val x: Opt[Int] = null")
      assertDoesNotCompile("val x: Opt[String] = null")
      assertDoesNotCompile("val x: Opt[Int] = 5")
      assertDoesNotCompile("Opt.empty[Unit]")
      assertDoesNotCompile("Opt.empty[Long | Unit]")
      assertDoesNotCompile("Opt(1) + 1")
      assertDoesNotCompile("""Opt("VVV").length""")
      assertDoesNotCompile("def f[A](x: Opt[A], y: A): A = x.getOrElse(y)")
      assertDoesNotCompile("def f[A](x: A): Opt[A] = Opt(x)")
      assertDoesNotCompile("Opt(Opt(1))")
      assertDoesNotCompile("def f[A](x: A): Opt[A] = Opt.unchecked(x)")
      assertDoesNotCompile("def f[A](x: Opt[A]): A = x.unsafeGet")
      assertDoesNotCompile("val x = Opt.empty")
      assertDoesNotCompile("Opt[Int | Null](1)")
      assertDoesNotCompile("Opt[Int | String](1)")
      assertDoesNotCompile("Opt[AnyVal](true)")
      assertDoesNotCompile("Opt[Any](1)")
      assertDoesNotCompile("Opt[IArray[Int] | Int](1)")
      assertDoesNotCompile("def f[A](x: IArray[A] | A): Opt[IArray[A] | A] = Opt(x)")
    }
  }
}
