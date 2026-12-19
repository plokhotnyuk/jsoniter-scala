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

import com.github.plokhotnyuk.jsoniter_scala.macros.JsonCodecMaker._
import scala.annotation.meta.getter

trait EmulatedJavaEnumValues {
  @named("0") val Inherited: EmulatedJavaEnum = new EmulatedJavaEnum("Inherited", 0)
}

object EmulatedJavaEnum extends EmulatedJavaEnumValues {
  @named("1") lazy val Lazy: EmulatedJavaEnum = new EmulatedJavaEnum("Lazy", 1)
  @(named @getter)("2") val Getter: EmulatedJavaEnum = new EmulatedJavaEnum("Getter", 2)
  @named("3") val Plain: EmulatedJavaEnum = new EmulatedJavaEnum("Plain", 3)
  lazy val Unnamed: EmulatedJavaEnum = new EmulatedJavaEnum("Unnamed", 4)
}

final class EmulatedJavaEnum(name: String, ordinal: Int) extends Enum[EmulatedJavaEnum](name, ordinal)

class JsonCodecMakerEmulatedJavaEnumSpec extends VerifyingSpec {
  import EmulatedJavaEnum._

  "JsonCodecMaker.make generate codecs which" should {
    "serialize and deserialize emulated Java enums with different kinds of values that use named annotation" in {
      verifySerDeser(make[List[EmulatedJavaEnum]], List(Inherited, Lazy, Getter, Plain, Unnamed),
        """["0","1","2","3","Unnamed"]""")
      verifySerDeser(make[Map[EmulatedJavaEnum, Int]], Map(Inherited -> 1, Lazy -> 2, Unnamed -> 3),
        """{"0":1,"1":2,"Unnamed":3}""")
    }
  }
}
