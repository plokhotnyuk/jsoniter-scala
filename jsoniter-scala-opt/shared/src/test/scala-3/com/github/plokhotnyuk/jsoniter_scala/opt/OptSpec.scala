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
  sealed trait Animal

  case class Dog(name: String) extends Animal

  case class Cat(name: String) extends Animal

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
    empty.nonEmpty shouldBe false
    empty.knownSize shouldBe 0
    empty.filterNot(_ => unexpected()).isDefined shouldBe false
    empty.forall(_ => unexpected()) shouldBe true
    empty.zip(Opt(1)).isDefined shouldBe false
    empty.toList shouldBe Nil
    empty.iterator.hasNext shouldBe false
    empty.toRight(1) shouldBe Left(1)
    empty.toLeft(1) shouldBe Right(1)
    (empty: Iterable[A]) shouldBe Nil
    empty.size shouldBe 0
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
      opt.nonEmpty shouldBe true
      opt.knownSize shouldBe 1
      opt.filterNot(same).isDefined shouldBe false
      same(opt.filterNot(!same(_)).get) shouldBe true
      opt.forall(same) shouldBe true
      opt.forall(!same(_)) shouldBe false
      opt.contains(x) shouldBe x == x
      empty.contains(x) shouldBe false
      same(opt.zip(Opt(1)).get._1) shouldBe true
      same(Opt(1).zip(opt).get._2) shouldBe true
      opt.zip(Opt.empty[Int]).isDefined shouldBe false
      same(opt.toList.head) shouldBe true
      opt.toList.size shouldBe 1
      same(opt.iterator.next()) shouldBe true
      same(opt.toRight(unexpected(): Int).toOption.get) shouldBe true
      same(opt.toLeft(unexpected(): Int).swap.toOption.get) shouldBe true
      same((opt: Iterable[A]).head) shouldBe true
      opt.size shouldBe 1
      (opt === empty) shouldBe false
      (empty === opt) shouldBe false
      (opt =!= empty) shouldBe true
      xs.foreach { y =>
        (opt === Opt[A](y)) shouldBe x == y
        (opt =!= Opt[A](y)) shouldBe x != y
        opt.contains(y) shouldBe x == y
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
    "have other methods of options" in {
      Opt(1).nonEmpty shouldBe true
      Opt.empty[Int].nonEmpty shouldBe false
      Opt(1).knownSize shouldBe 1
      Opt.empty[Int].knownSize shouldBe 0
      Opt(2).filterNot(_ > 2).get shouldBe 2
      Opt(2).filterNot(_ > 1).isEmpty shouldBe true
      Opt(1).forall(_ == 1) shouldBe true
      Opt(1).forall(_ == 2) shouldBe false
      Opt.empty[Int].forall(_ => unexpected()) shouldBe true
      Opt(1).contains(1) shouldBe true
      Opt(1).contains(2) shouldBe false
      Opt(1).contains(Int.MinValue) shouldBe false
      Opt.empty[Int].contains(Int.MinValue) shouldBe false
      Opt("VVV").contains(new String("VVV")) shouldBe true
      Opt("VVV").contains(noString) shouldBe false
      Opt.empty[String].contains(noString) shouldBe false
      Opt(Double.NaN).contains(Double.NaN) shouldBe false
      Opt(0.0).contains(-0.0) shouldBe true
      Opt(true).contains(true) shouldBe true
      Opt(true).contains(false) shouldBe false
      Opt(id(1L)).contains(id(1L)) shouldBe true
      Opt(abs(1L)).contains(abs(-1L)) shouldBe true
      var n = 0
      Opt.empty[Int].contains { n += 1; 1 } shouldBe false // evaluates the argument always as `Option` does
      Opt.empty[Int].zip { n += 1; Opt(1) }.isEmpty shouldBe true
      n shouldBe 2
      Opt("VVV").orNull shouldBe "VVV"
      Opt.empty[String].orNull == null shouldBe true
      Opt(List(1)).orNull shouldBe List(1)
      (Opt(1).orNull: Int | Null) shouldBe 1 // values of primitive types are boxed as for `Option`
      ((Opt.empty[Int].orNull: Int | Null) == null) shouldBe true
      assertDoesNotCompile("val x: Int = Opt(1).orNull")
      Opt(1).toRight(unexpected(): String) shouldBe Right(1)
      Opt.empty[Int].toRight("VVV") shouldBe Left("VVV")
      Opt(1).toLeft(unexpected(): String) shouldBe Left(1)
      Opt.empty[Int].toLeft("VVV") shouldBe Right("VVV")
      Opt.when(true)(1).get shouldBe 1
      Opt.when(false)(unexpected(): Int).isEmpty shouldBe true
      Opt.unless(false)("VVV").get shouldBe "VVV"
      Opt.unless(true)(unexpected(): String).isEmpty shouldBe true
      Opt.when(true)(noString).isEmpty shouldBe true
      intercept[IllegalArgumentException](Opt.when(true)(Int.MinValue))
    }
    "accept values of wider types as options" in {
      val dog = Opt(Dog("A"))
      val noDog = Opt.empty[Dog]
      val animal: Opt[Animal] = Opt(Cat("B"))
      val x1: Animal = dog.getOrElse(Cat("B"))
      x1 shouldBe Dog("A")
      val x2: Animal = noDog.getOrElse(Cat("B"))
      x2 shouldBe Cat("B")
      val x3: Opt[Animal] = dog.orElse(animal)
      x3.get shouldBe Dog("A")
      val x4: Opt[Animal] = noDog.orElse(animal)
      x4.get shouldBe Cat("B")
      noDog.orElse(Opt(Cat("B"))).get shouldBe Cat("B")
      noDog.orElse(Opt.empty[Animal]).isEmpty shouldBe true
      dog.orElse(Opt.empty).get shouldBe Dog("A")
      noDog.orElse(Opt.empty).isEmpty shouldBe true
      Opt(score(1)).orElse(Opt(2)).get shouldBe 1
      Opt.empty[Score].orElse(Opt(2)).get shouldBe 2
      Opt.empty[Ids].orElse(Opt(IArray(1))).get.length shouldBe 1
      Opt.empty["a"].orElse(Opt("b")).get shouldBe "b"
      Opt.empty["a"].getOrElse("b") shouldBe "b"
      val x5: AnyVal = Opt(1).getOrElse(2L) // values of different primitive types are boxed as for `Option`
      x5 shouldBe 1
      val x6: AnyVal = Opt.empty[Int].getOrElse(2L)
      x6 shouldBe 2L
      val x7: Any = Opt.empty[Int].getOrElse("VVV")
      x7 shouldBe "VVV"
      dog.contains(Dog("A"): Animal) shouldBe true
      dog.contains(Cat("A")) shouldBe false
      Opt(1).contains(1L) shouldBe Option(1).contains(1L)
      Opt(1).contains("VVV") shouldBe false
      Opt(1.0).contains(1) shouldBe Option(1.0).contains(1)
      Opt(Double.NaN).contains(Double.NaN: Any) shouldBe false
      Opt.empty[Int].contains("VVV") shouldBe false
      val x8: Opt[(Animal, Int)] = dog.zip(Opt(1))
      x8.get shouldBe (Dog("A"), 1)
      assertDoesNotCompile("Opt(1).orElse(Opt(2L))") // the wider type should be supported
      assertDoesNotCompile("""Opt(1).orElse(Opt("VVV"))""")
      assertDoesNotCompile("""Opt(Dog("A")).orElse(Opt.empty[Cat])""") // because `Opt` is invariant, use `Opt.empty[Animal]`
      val x9: Long = Opt.empty[Long].getOrElse(0) // literals are converted as for `Option`
      x9 shouldBe 0L
      assertDoesNotCompile("val x: Long = Opt(1).getOrElse(0L)") // is the same for `Option`
    }
    "collect values by partial functions" in {
      Opt(2).collect { case 2 => "two" }.get shouldBe "two"
      Opt(2).collect { case 1 => "one" }.isEmpty shouldBe true
      Opt(2).collect { case x if x > 1 => x * 1.5 }.get shouldBe 3.0
      Opt(2).collect { case x => x + 1L }.get shouldBe 3L
      Opt("VVV").collect { case s"V${x}V" => x }.get shouldBe "V"
      Opt(List(1, 2)).collect { case x :: _ => x }.get shouldBe 1
      Opt(List.empty[Int]).collect { case x :: _ => x }.isEmpty shouldBe true
      Opt(Color.Red).collect {
        case Color.Red => 1
        case Color.Green => 2
      }.get shouldBe 1
      Opt(true).collect { case true => false }.get shouldBe false
      Opt["a" | "b"]("a").collect { case "a" => 1 }.get shouldBe 1
      Opt(id(1L)).collect { case x if x == id(1L) => x }.get shouldBe id(1L)
      Opt(ids(1, 2)).collect { case x if x.length == 2 => x(1) }.get shouldBe 2
      Opt(2.5).collect { case x if x > 2.0 => x.toFloat }.get shouldBe 2.5f
      Opt(1).collect { case 1 => noString }.isEmpty shouldBe true
      Opt.empty[Int].collect { case _ => unexpected(): Int }.isEmpty shouldBe true
      intercept[IllegalArgumentException](Opt(1).collect { case 1 => Int.MinValue })
      val pf: PartialFunction[Int, String] = { case 1 => "one" }
      Opt(1).collect(pf).get shouldBe "one"
      Opt(2).collect(pf).isEmpty shouldBe true
      Opt(1).collect(pf.andThen(_.length)).get shouldBe 3
      Opt(2).collect(pf.orElse { case 2 => "two" }).get shouldBe "two"
      Opt(1).collect(Map(1 -> "one")).get shouldBe "one"
      Opt(2).collect(Map(1 -> "one")).isEmpty shouldBe true
      Opt(1).collect(List("zero", "one")).get shouldBe "one"
      Opt(2).collect(List("zero", "one")).isEmpty shouldBe true
      Opt(1).collect(Map(1 -> 2)).get shouldBe 2
      Opt(1L).collect(Map(1L -> true)).get shouldBe true
      Opt("VVV").collect(Map("VVV" -> 1.5)).get shouldBe 1.5
      Opt(1).collect(Map(1 -> noString)).isEmpty shouldBe true
      intercept[IllegalArgumentException](Opt(1).collect(Map(1 -> Int.MinValue)))
      Opt.empty[Int].collect((unexpected(): PartialFunction[Int, String])).isEmpty shouldBe true
      var n = 0
      def next(): Opt[Int] = {
        n += 1
        Opt(n)
      }
      next().collect {
        case 2 => "two"
        case 1 => "one"
      }.get shouldBe "one"
      n shouldBe 1
    }
    "collect values by functions with pattern matching" in {
      Opt("abc").collect(_.length match { case 3 => "three" }).get shouldBe "three"
      Opt("abc").collect(_.length match { case 2 => "two" }).isEmpty shouldBe true
      Opt("abc").collect(_.length match { case n if n > 2 => n }).get shouldBe 3
      Opt(4).collect(y => y % 2 match { case 0 => "even" }).get shouldBe "even"
      Opt(3).collect(y => y % 2 match { case 0 => "even" }).isEmpty shouldBe true
      Opt(4).collect(y => y match { case _ if y > 0 => y + 1 }).get shouldBe 5
      Opt(-4).collect(y => y match { case _ if y > 0 => y + 1 }).isEmpty shouldBe true
      Opt(4).collect((y: Int) => y match { case 4 => y * 2L }).get shouldBe 8L
      Opt("a").collect(s => s.length match { case 1 => s + s }).get shouldBe "aa"
      Opt("a").collect(s => (s, s.length) match { case (x, 1) if x == s => x.head }).get shouldBe 'a'
      Opt(true).collect(y => !y match { case false => y }).get shouldBe true
      Opt(2.5).collect(y => y.toInt match { case 2 => y * 2 }).get shouldBe 5.0
      Opt(id(1L)).collect(y => y match { case _ if y == id(1L) => y }).get shouldBe id(1L)
      Opt(ids(1, 2)).collect(y => y.length match { case 2 => y(0) }).get shouldBe 1
      Opt(List(1, 2)).collect(_.headOption match { case Some(x) => x }).get shouldBe 1
      Opt(1).collect(_ match { case 1 => noString }).isEmpty shouldBe true
      Opt.empty[String].collect(_.length match { case _ => unexpected(): Int }).isEmpty shouldBe true
      intercept[IllegalArgumentException](Opt("abc").collect(_.length match { case 3 => Int.MinValue }))
      intercept[IllegalStateException](Opt(1).collect(y => (unexpected(): Int) match { case 1 => y }))
      Opt("abc").collect(_.length match { case 3 => "three" }).toOption shouldBe Option("abc").collect(_.length match { case 3 => "three" })
      Opt(3).collect(y => y % 2 match { case 0 => "even" }).toOption shouldBe Option(3).collect(y => y % 2 match { case 0 => "even" })
      var n = 0
      Opt(1).collect(y => { n += 1; y + n } match {
        case 3 => "three"
        case 2 => "two"
      }).get shouldBe "two"
      n shouldBe 1 // evaluates the selector once
    }
    "collect values with the same evaluation as options" in {
      var n = 0
      val f: Int => Option[String] = x => {
        n += 1
        Some(x.toString)
      }
      Opt(1).collect(Function.unlift(f)).get shouldBe "1"
      n shouldBe 1 // calls functions that are passed as values once
      val pf: PartialFunction[Int, Int] = { case x if { n += 1; x > 0 } => x + 1 }
      Opt(1).collect(pf).get shouldBe 2
      n shouldBe 2
      Opt(-1).collect(pf).isEmpty shouldBe true
      n shouldBe 3
      Opt.empty[Int].collect(pf).isEmpty shouldBe true
      n shouldBe 3
      Opt(1).collect {
        case x if { n += 1; x > 1 } => "A"
        case x if { n += 1; x > 0 } => "B"
        case x if { n += 1; x > -1 } => "C"
      }.get shouldBe "B"
      n shouldBe 5 // evaluates guards of function literals once until the first match
      def next(): PartialFunction[Int, Int] = {
        n += 1
        pf
      }
      Opt.empty[Int].collect(next()).isEmpty shouldBe true
      n shouldBe 5 // doesn't evaluate the function for the empty value
      Opt(1).collect(next()).get shouldBe 2
      n shouldBe 7
    }
    "collect values by complex partial functions" in {
      Opt(1).collect { case 1 | 2 => "A" }.get shouldBe "A"
      Opt(3).collect { case x @ (1 | 2) => x }.isEmpty shouldBe true
      Opt(2).collect { case x @ (1 | 2) => x }.get shouldBe 2
      Opt[Animal](Dog("A")).collect { case x: Dog => x.name }.get shouldBe "A"
      Opt[Animal](Cat("B")).collect { case x: Dog => x.name }.isEmpty shouldBe true
      Opt[Animal](Cat("B")).collect {
        case Dog(x) => x
        case Cat(x) => x + x
      }.get shouldBe "BB"
      Opt((1, "VVV")).collect { case (x, y) if x == 1 => y }.get shouldBe "VVV"
      Opt(Option(1)).collect { case Some(x) => x }.get shouldBe 1
      Opt(Option.empty[Int]).collect { case Some(x) => x }.isEmpty shouldBe true
      Opt(1).collect { case x =>
        val k = 2
        def add(y: Int): Int = y + k
        val f = (y: Int) => add(y) * x
        lazy val z = List(1, 2).map(f).sum
        z
      }.get shouldBe 7
      Opt(1).collect { case x => List(1, 2, 3).collect { case y if y > x => y }.sum }.get shouldBe 5
      Opt(1).collect { case x => Opt(2).collect { case y if y > x => x + y }.getOrElse(0) }.get shouldBe 3
      Opt(1).flatMap(x => Opt(2).collect { case y if y > x => x + y }).get shouldBe 3
      List(1, 2, 3).map(x => Opt(x).collect { case y if y != 2 => y * 2 }.getOrElse(0)) shouldBe List(2, 0, 6)
      (for (x <- Opt(1); y <- Opt(2).collect { case z if z > x => z }) yield x + y).get shouldBe 3
      Opt(1).collect { case x if x > 0 => x }.collect { case x if x > 0 => x + 1L }.collect { case 2L => "two" }.get shouldBe "two"
      Opt("VVV").collect { case x if x.nonEmpty => try x.toInt catch { case _: NumberFormatException => -1 } }.get shouldBe -1
      intercept[IllegalStateException](Opt(1).collect { case 1 => unexpected(): Int })
      intercept[IllegalStateException](Opt(1).collect { case x if unexpected() => x })
      val f = () => Opt(1).collect { case x => x + 1 }
      f().get shouldBe 2
      lazy val lz = Opt(1).collect { case x => x + 1 }
      lz.get shouldBe 2
      assertDoesNotCompile("""Opt(1).collect { case "VVV" => 1 }""")
      assertDoesNotCompile("Opt(1).collect { case x => Opt(x + 1) }") // nested values aren't supported
      typeCheckErrors("Opt(1).collect { case x => Opt(x + 1) }.get").map(_.message).foreach(_ should include("Opt supports only"))
      assertDoesNotCompile("def f[A](x: Opt[A]): Opt[A] = x.collect { case y => y }")
    }
    "zip and unzip values" in {
      Opt(1).zip(Opt("VVV")).get shouldBe (1, "VVV")
      Opt(1).zip(Opt.empty[String]).isEmpty shouldBe true
      Opt.empty[Int].zip(Opt("VVV")).isEmpty shouldBe true
      val (x1, x2) = Opt((1, "VVV")).unzip
      x1.get shouldBe 1
      x2.get shouldBe "VVV"
      val (y1, y2) = Opt.empty[(Int, String)].unzip
      y1.isEmpty shouldBe true
      y2.isEmpty shouldBe true
      val (z1, z2, z3) = Opt((1, "VVV", true)).unzip3
      z1.get shouldBe 1
      z2.get shouldBe "VVV"
      z3.get shouldBe true
      val (e1, e2, e3) = Opt.empty[(Int, String, Boolean)].unzip3
      e1.isEmpty shouldBe true
      e2.isEmpty shouldBe true
      e3.isEmpty shouldBe true
      Opt((1, noString)).unzip._2.isEmpty shouldBe true
      Opt(1).zip(Opt(2L)).unzip._2.get shouldBe 2L
      intercept[IllegalArgumentException](Opt((1, Int.MinValue)).unzip)
      assertDoesNotCompile("Opt(1).unzip")
      assertDoesNotCompile("Opt((1, 2)).unzip3")
    }
    "convert to collections" in {
      Opt(1).toList shouldBe List(1)
      Opt.empty[Int].toList shouldBe Nil
      Opt(true).toList shouldBe List(true)
      Opt("VVV").iterator.toList shouldBe List("VVV")
      Opt.empty[String].iterator.hasNext shouldBe false
      val xs: Iterable[Int] = Opt(1)
      xs shouldBe List(1)
      (Opt.empty[String]: Iterable[String]) shouldBe Nil
      Opt(1).toSeq shouldBe Seq(1)
      Opt(1).toVector shouldBe Vector(1)
      Opt("VVV").toSet shouldBe Set("VVV")
      Opt(1).size shouldBe 1
      Opt.empty[Int].size shouldBe 0
      Opt(true).headOption shouldBe Some(true)
      Opt.empty[Boolean].headOption shouldBe None
      Opt(1).mkString("[", ",", "]") shouldBe "[1]"
      Opt(2).sum shouldBe 2
      Opt(2).foldLeft(1)(_ + _) shouldBe 3
      Opt(2).count(_ > 1) shouldBe 1
      Opt(2).find(_ > 2) shouldBe None
      List(1) ++ Opt(2) shouldBe List(1, 2)
      List(1) ++ Opt.empty[Int] shouldBe List(1)
      List(Opt(1), Opt.empty[Int], Opt(3)).flatten shouldBe List(1, 3)
      List(1, 2, 3).flatMap(x => Opt(x).filter(_ != 2)) shouldBe List(1, 3)
      (for (x <- List(1, 2, 3); y <- Opt(x) if y > 1) yield y * 2) shouldBe List(4, 6)
      List(1, 2).zip(Opt("VVV")) shouldBe List((1, "VVV"))
      Opt(List(1, 2)).flatten shouldBe List(1, 2)
      Opt(score(1)).toSeq shouldBe Seq(1)
      Opt(id(1L)).toSeq shouldBe Seq(id(1L))
      Opt(ids(1, 2)).toSeq.head.length shouldBe 2
      Opt(1).map(_ + 1).get shouldBe 2 // methods of `Opt` are used instead of methods of collections
      Opt(1).filter(_ > 1).isEmpty shouldBe true
      Opt(1).exists(_ == 1) shouldBe true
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
      assertDoesNotCompile("def f[A](x: Opt[A]): List[A] = x.toList")
      assertDoesNotCompile("def f[A](x: Opt[A]): Iterable[A] = x")
      assertDoesNotCompile("def f[A](x: Opt[A]): Int = x.size")
      assertDoesNotCompile("def f[A](x: List[Opt[A]]): List[A] = x.flatten")
      assertDoesNotCompile("Opt(1).flatten")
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
