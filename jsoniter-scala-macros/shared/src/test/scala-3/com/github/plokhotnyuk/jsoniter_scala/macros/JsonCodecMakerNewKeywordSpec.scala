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
import com.github.plokhotnyuk.jsoniter_scala.macros.JsonCodecMaker._
import org.scalatest.exceptions.TestFailedException

object Tags:
  opaque type Tagged[+V, +T] = Any

  type @@[+V, +T] = V & Tagged[V, T]

  def tag[T]: [V] => V => V @@ T = [V] => (v: V) => v

  inline given[F[_], V, T](using c: F[V]): F[V @@ T] = c.asInstanceOf[F[V @@ T]]

object InlinedConfig:
  inline val transientDefault = false

  inline def config: CodecMakerConfig =
    CodecMakerConfig.withFieldNameMapper(JsonCodecMaker.enforce_snake_case).withTransientDefault(transientDefault)

class JsonCodecMakerNewKeywordSpec extends VerifyingSpec {
  "JsonCodecMaker.make generate codecs which" should {
    "don't generate codecs for generic classes using anonymous given constants" in {
      assert(intercept[TestFailedException](assertCompiles {
        """case class DeResult[A](isSucceed: Boolean, data: A, message: String)
          |
          |case class RootPathFiles(files: List[String])
          |
          |given JsonValueCodec[DeResult[Option[String]]] = JsonCodecMaker.make
          |given JsonValueCodec[DeResult[RootPathFiles]] = JsonCodecMaker.make""".stripMargin
      }).getMessage.contains {
        "given_JsonValueCodec_DeResult is already defined as given instance given_JsonValueCodec_DeResult"
      })
    }
    "serialize and deserialize generic classes using named given constants" in {
      case class DeResult[A](isSucceed: Boolean, data: A, message: String)

      case class RootPathFiles(files: List[String])

      given codecOfDeResult1: JsonValueCodec[DeResult[Option[String]]] = make
      given codecOfDeResult2: JsonValueCodec[DeResult[RootPathFiles]] = make
      verifySerDeser(summon[JsonValueCodec[DeResult[RootPathFiles]]],
        DeResult[RootPathFiles](true, RootPathFiles(List("VVV")), "WWW"),
        """{"isSucceed":true,"data":{"files":["VVV"]},"message":"WWW"}""")
      verifySerDeser(summon[JsonValueCodec[DeResult[Option[String]]]],
        DeResult[Option[String]](false, Option("VVV"), "WWW"),
        """{"isSucceed":false,"data":"VVV","message":"WWW"}""")
    }
    "serialize and deserialize generic classes using anonymous given constants for type aliases" in {
      case class DeResult[A](isSucceed: Boolean, data: A, message: String)

      case class RootPathFiles(files: List[String])

      trait DeResultCodecs:
        private type DeResult1 = DeResult[Option[String]]
        private type DeResult2 = DeResult[RootPathFiles]

        given JsonValueCodec[DeResult1] = make
        given JsonValueCodec[DeResult2] = make

      object DeResultCodecs extends DeResultCodecs

      import DeResultCodecs.given

      verifySerDeser(summon[JsonValueCodec[DeResult[RootPathFiles]]],
        DeResult[RootPathFiles](true, RootPathFiles(List("VVV")), "WWW"),
        """{"isSucceed":true,"data":{"files":["VVV"]},"message":"WWW"}""")
      verifySerDeser(summon[JsonValueCodec[DeResult[Option[String]]]],
        DeResult[Option[String]](false, Option("VVV"), "WWW"),
        """{"isSucceed":false,"data":"VVV","message":"WWW"}""")
      assertDoesNotCompile {
        """object A {
          |  given JsonValueCodec[DeResult[Option[String]]] = make
          |  given JsonValueCodec[DeResult[RootPathFiles]] = make
          |}""".stripMargin
      }
    }
    "serialize and deserialize tagged types using a method to generate custom codecs" in {
      import Tags.{@@, tag}

      implicit val intCodec: JsonValueCodec[Int] = make
      implicit val stringCodec: JsonValueCodec[String] = make

      trait NodeIdTag

      type NodeId = Int @@ NodeIdTag

      trait NodeNameTag

      type NodeName = String @@ NodeNameTag

      case class Node(id: NodeId, name: NodeName)

      case class Edge(n1: NodeId, n2: NodeId)

      verifySerDeser(make[Node], Node(tag[NodeIdTag](1), tag[NodeNameTag]("VVV")), """{"id":1,"name":"VVV"}""")
      verifySerDeser(make[Edge], Edge(tag[NodeIdTag](1), tag[NodeIdTag](2)), """{"n1":1,"n2":2}""")
      locally {
        var instances = 0

        def tagJsonValueCodec[V, T](codec: JsonValueCodec[V]): JsonValueCodec[V @@ T] = new JsonValueCodec[V @@ T]:
          instances += 1

          override def decodeValue(in: JsonReader, default: V @@ T): V @@ T = tag[T](codec.decodeValue(in, default: V))

          override def encodeValue(x: V @@ T, out: JsonWriter): Unit = codec.encodeValue(x, out)

          override def nullValue: V @@ T = tag[T](codec.nullValue)

        given JsonValueCodec[NodeId] = tagJsonValueCodec(make)

        verifySerDeser(make[Node], Node(tag[NodeIdTag](1), tag[NodeNameTag]("VVV")), """{"id":1,"name":"VVV"}""")
        verifySerDeser(make[Edge], Edge(tag[NodeIdTag](1), tag[NodeIdTag](2)), """{"n1":1,"n2":2}""")
        instances shouldBe 1
      }
    }
    "serialize and deserialize generic classes using a given function" in {
      case class GenDoc[A, B, C](a: A, opt: Option[B], list: List[C])

      object GenDoc:
        given [A : JsonValueCodec, B : JsonValueCodec, C : JsonValueCodec]: JsonValueCodec[GenDoc[A, B, C]] = make

      given aCodec: JsonValueCodec[Boolean] = make
      given bCodec: JsonValueCodec[String] = make
      given cCodec: JsonValueCodec[Int] = make
      verifySerDeser(summon[JsonValueCodec[GenDoc[Boolean, String, Int]]],
        GenDoc(true, Some("VVV"), List(1, 2, 3)), """{"a":true,"opt":"VVV","list":[1,2,3]}""")
    }
    "don't generate codecs for generic classes and a `given` function with a missing codec" in {
      assert(intercept[TestFailedException](assertCompiles {
        """case class GenDoc[A, B, C](a: A, opt: Option[B], list: List[C])
          |
          |object GenDoc:
          |  given [A, B : JsonValueCodec, C : JsonValueCodec]: JsonValueCodec[GenDoc[A, B, C]] = JsonCodecMaker.make
          |""".stripMargin
      }).getMessage.contains {
        "No implicit 'com.github.plokhotnyuk.jsoniter_scala.core.JsonValueCodec[_ >: scala.Nothing <: scala.Any]' defined for 'A'."
      })
    }
    "don't generate codecs for classes with ambiguous given codecs of nested classes" in {
      assert(intercept[TestFailedException](assertCompiles {
        """case class Inner(i: Int)
          |
          |given codec1: JsonValueCodec[Inner] = JsonCodecMaker.make
          |given codec2: JsonValueCodec[Inner] = JsonCodecMaker.make
          |
          |case class Outer(inner: Inner)
          |
          |JsonCodecMaker.make[Outer]""".stripMargin
      }).getMessage.contains {
        "Cannot use an implicit 'com.github.plokhotnyuk.jsoniter_scala.core.JsonValueCodec[_ >: scala.Nothing <: scala.Any]' " +
          "for 'Inner': both given instance codec2 and given instance codec1 match type"
      })
      assert(intercept[TestFailedException](assertCompiles {
        """given codec1: JsonKeyCodec[UserId] = null
          |given codec2: JsonKeyCodec[UserId] = null
          |
          |case class Outer(m: Map[UserId, Int])
          |
          |JsonCodecMaker.make[Outer]""".stripMargin
      }).getMessage.contains {
        "Cannot use an implicit 'com.github.plokhotnyuk.jsoniter_scala.core.JsonKeyCodec[_ >: scala.Nothing <: scala.Any]' " +
          "for 'com.github.plokhotnyuk.jsoniter_scala.macros.UserId': both given instance codec2 and given instance codec1 match type"
      })
      assert(intercept[TestFailedException](assertCompiles {
        """case class Inner(i: Int)
          |
          |given codec1: JsonValueCodec[Inner] = JsonCodecMaker.make
          |given codec2: JsonValueCodec[Inner] = JsonCodecMaker.make
          |
          |case class Outer(inner: Inner)
          |
          |JsonCodecMaker.make[Outer](CodecMakerConfig.withDeriveNestedClasses(false))""".stripMargin
      }).getMessage.contains {
        "Cannot use an implicit 'com.github.plokhotnyuk.jsoniter_scala.core.JsonValueCodec[_ >: scala.Nothing <: scala.Any]' " +
          "for 'Inner': both given instance codec2 and given instance codec1 match type " +
          "com.github.plokhotnyuk.jsoniter_scala.core.JsonValueCodec[Inner]."
      })
      assert(intercept[TestFailedException](assertCompiles {
        """given codec1: JsonKeyCodec[UserId] = null
          |given codec2: JsonKeyCodec[UserId] = null
          |
          |case class Outer(m: Map[UserId, Int])
          |
          |JsonCodecMaker.make[Outer](CodecMakerConfig.withDeriveNestedClasses(false))""".stripMargin
      }).getMessage.contains {
        "Cannot use an implicit 'com.github.plokhotnyuk.jsoniter_scala.core.JsonKeyCodec[_ >: scala.Nothing <: scala.Any]' " +
          "for 'com.github.plokhotnyuk.jsoniter_scala.macros.UserId': both given instance codec2 and given instance codec1 " +
          "match type"
      })
    }
    "serialize and deserialize case classes with default values nested in classes and defined with `derives` keyword" in {
      class Outer:
        case class Inner(a: Int = 1) derives ConfiguredJsonValueCodec

      val outer = new Outer
      verifySerDeser(summon[JsonValueCodec[outer.Inner]], outer.Inner(), """{}""")
      verifySerDeser(summon[JsonValueCodec[outer.Inner]], outer.Inner(2), """{"a":2}""")
    }
    "serialize and deserialize classes defined with `derives` keyword and different compile-time configurations" in {
      {
        enum TestEnum derives ConfiguredJsonValueCodec:
          case Value1
          case Value2(string: String)

        verifySerDeser(summon[JsonValueCodec[TestEnum]], TestEnum.Value2("VVV"), """{"type":"Value2","string":"VVV"}""")
      }
      {
        inline given CodecMakerConfig = CodecMakerConfig.withDiscriminatorFieldName(Some("name"))

        enum TestEnum derives ConfiguredJsonValueCodec:
          case Value1
          case Value2(string: String)

        verifySerDeser(summon[JsonValueCodec[TestEnum]], TestEnum.Value2("VVV"), """{"name":"Value2","string":"VVV"}""")
      }
      {
        inline given CodecMakerConfig = CodecMakerConfig.withDiscriminatorFieldName(Some("hint")).withFieldNameMapper {
          case "string" => "str"
        }

        enum TestEnum derives ConfiguredJsonValueCodec:
          case Value1
          case Value2(string: String)

        verifySerDeser(summon[JsonValueCodec[TestEnum]], TestEnum.Value2("VVV"), """{"hint":"Value2","str":"VVV"}""")
      }
      {
        inline given CodecMakerConfig = CodecMakerConfig.withDiscriminatorFieldName(None)

        sealed trait TestEnum derives ConfiguredJsonValueCodec

        case object Value1 extends TestEnum derives ConfiguredJsonValueCodec

        case class Value2(string: String) extends TestEnum derives ConfiguredJsonValueCodec

        verifyDeserByCheck(summon[JsonValueCodec[Value1.type]], """{}""", x => assert(x eq Value1)) // yes! in macros you can instantiate a new value of case object class
        verifySerDeser(make[List[TestEnum]], List(Value1, Value2("VVV")), """["Value1",{"Value2":{"string":"VVV"}}]""")
      }
      {
        inline given CodecMakerConfig = CodecMakerConfig.withDeriveNestedClasses(false)

        case class Inner(i: Int) derives ConfiguredJsonValueCodec

        enum TestEnum derives ConfiguredJsonValueCodec:
          case Value1
          case Value2(inner: Inner, inners: List[Inner])

        verifySerDeser(summon[JsonValueCodec[TestEnum]], TestEnum.Value2(Inner(1), List(Inner(2))),
          """{"type":"Value2","inner":{"i":1},"inners":[{"i":2}]}""")
      }
    }
    "serialize and deserialize using inlined configuration that is defined in the same compilation module" in {
      case class DefaultField(intField: Int = 1)

      verifySerDeser(make[DefaultField](InlinedConfig.config), DefaultField(), """{"int_field":1}""")
      verifySerDeser(make[DefaultField](CodecMakerConfig.withTransientDefault(InlinedConfig.transientDefault)), DefaultField(),
        """{"intField":1}""")
    }
    "don't generate codecs when a parameter of the 'make' call depends on not yet compiled code" in {
      assert(intercept[TestFailedException](assertCompiles {
        """object A {
          |  def f(s: String): String = s.toUpperCase
          |}
          |
          |case class B(i: Int)
          |
          |JsonCodecMaker.make[B](CodecMakerConfig.withFieldNameMapper { case s => A.f(s) })""".stripMargin
      }).getMessage.contains {
        """It should not depend on code from the same compilation module where the 'make' macro is called.
          |Use a separated submodule of the project to compile all such dependencies before their usage for
          |generation of codecs.""".stripMargin.replace('\n', ' ')
      })
    }
    "don't generate codecs when a parameter of the 'make' call depends on not inlined values" in {
      assert(intercept[TestFailedException](assertCompiles {
        """object A {
          |  val transientDefault: Boolean = false
          |}
          |
          |case class B(i: Int)
          |
          |JsonCodecMaker.make[B](CodecMakerConfig.withTransientDefault(A.transientDefault))""".stripMargin
      }).getMessage.contains("Expected a known value"))
    }
    "don't generate codecs when a parameter of the 'make' call has unsupported expressions" in {
      assert(intercept[TestFailedException](assertCompiles {
        """case class B(i: Int)
          |
          |JsonCodecMaker.make[B](CodecMakerConfig.withFieldNameMapper { case s"x$s" => s })""".stripMargin
      }).getMessage.contains {
        "Please consider moving it to a method of an object that is compiled in a separated submodule of the project."
      })
      assert(intercept[TestFailedException](assertCompiles {
        """case class B(i: Int)
          |
          |JsonCodecMaker.make[B](CodecMakerConfig.withFieldNameMapper { case s => s.substring(2) })""".stripMargin
      }).getMessage.contains("Call of 'java.lang.String.substring' failed: java.lang.StringIndexOutOfBoundsException"))
      assert(intercept[TestFailedException](assertCompiles {
        """case class B(i: Int)
          |
          |JsonCodecMaker.make[B](CodecMakerConfig.withFieldNameMapper { case s => (s.length match { case 2 => "x" }) + s })""".stripMargin
      }).getMessage.contains("None of cases matches 1"))
    }
    "serialize and deserialize an generic ADT defined with bounded leaf classes using a custom codec" in {
      sealed trait TypeBase[T]

      object TypeBase:
        given TypeBase[Int] = new TypeBase[Int] {}
        given TypeBase[String] = new TypeBase[String] {}

      sealed trait Base[T: TypeBase]:
        val t: T

      case class A[T: TypeBase](a: T) extends Base[T]:
        override val t: T = a

      case class B[T: TypeBase](b: T) extends Base[T]:
        override val t: T = b

      given JsonValueCodec[Base[?]] = new JsonValueCodec[Base[?]]:
        override val nullValue: Base[?] = null

        override def decodeValue(in: JsonReader, default: Base[?]): Base[?] =
          if (in.isNextToken('{')) {
            var x: Base[?] = null
            var p0 = 0x3
            if (!in.isNextToken('}')) {
              in.rollbackToken()
              var l = -1
              while (l < 0 || in.isNextToken(',')) {
                l = in.readKeyAsCharBuf()
                if (in.isCharBufEqualsTo(l, "a")) {
                  if ((p0 & 0x1) != 0) p0 ^= 0x1
                  else in.duplicatedKeyError(l)
                  if (in.isNextToken('"')) {
                    in.rollbackToken()
                    x = new A(in.readString(null))
                  } else {
                    in.rollbackToken()
                    x = new A(in.readInt())
                  }
                } else if (in.isCharBufEqualsTo(l, "b")) {
                  if ((p0 & 0x2) != 0) p0 ^= 0x2
                  else in.duplicatedKeyError(l)
                  if (in.isNextToken('"')) {
                    in.rollbackToken()
                    x = new B(in.readString(null))
                  } else {
                    in.rollbackToken()
                    x = new B(in.readInt())
                  }
                } else in.skip()
              }
              if (!in.isCurrentToken('}')) in.objectEndOrCommaError()
            }
            if (p0 == 0x3) in.decodeError("""missing required fields: "a" or "b"""")
            else if (p0 == 0) in.decodeError("""illegal object with "a" and "b" fields""")
            x
          } else in.readNullOrTokenError(default, '{')

        override def encodeValue(x: Base[?], out: JsonWriter): Unit =
          out.writeObjectStart()
          val t =
            x match {
              case a: A[?] =>
                out.writeNonEscapedAsciiKey("a")
                a.a
              case b: B[?] =>
                out.writeNonEscapedAsciiKey("b")
                b.b
            }
          t match {
            case s: String => out.writeVal(s)
            case i: Int => out.writeVal(i)
            case _ => out.encodeError("unexpected value type")
          }
          out.writeObjectEnd()

      case class Group(lst: List[Base[?]])

      object Group:
        given JsonValueCodec[Group] = make(CodecMakerConfig.withInlineOneValueClasses(true))

      val group = Group(List(A("Hi"), B("Bye"), A(3), B(4)))
      verifySerDeser(summon[JsonValueCodec[Group]], group, """[{"a":"Hi"},{"b":"Bye"},{"a":3},{"b":4}]""")
    }
  }
}
