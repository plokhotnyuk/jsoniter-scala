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
import com.github.plokhotnyuk.jsoniter_scala.decimal64.Decimal64
import com.github.plokhotnyuk.jsoniter_scala.macros.JsonCodecMaker._
import com.github.plokhotnyuk.jsoniter_scala.opt.Opt
import java.nio.charset.StandardCharsets.ISO_8859_1

case class PrimitiveIArrayDefaults(
  z: IArray[Boolean] = IArray(true), b: IArray[Byte] = IArray(1), s: IArray[Short] = IArray(1), i: IArray[Int] = IArray(1),
  l: IArray[Long] = IArray(1L), f: IArray[Float] = IArray(1.5f), d: IArray[Double] = IArray(1.5), c: IArray[Char] = IArray('V'))

class JsonCodecMakerIArrayJVMSpec extends VerifyingSpec {
  private def checkNoBoxing(codecs: JsonValueCodec[?]*): Unit = codecs.foreach { codec =>
    val in = codec.getClass.getResourceAsStream(s"/${codec.getClass.getName.replace('.', '/')}.class")
    try assert(!new String(in.readAllBytes, ISO_8859_1).contains("BoxesRunTime"), s"${codec.getClass.getName} boxes values")
    finally in.close()
  }

  "JsonCodecMaker.make generate codecs which" should {
    "serialize immutable arrays of primitives without boxing" in {
      checkNoBoxing(make[IArray[Boolean]], make[IArray[Byte]], make[IArray[Short]], make[IArray[Int]], make[IArray[Long]],
        make[IArray[Float]], make[IArray[Double]], make[IArray[Char]])
    }
    "serialize immutable arrays of types that are stored as primitives without boxing" in {
      checkNoBoxing(make[IArray[Decimal64]], make[IArray[Opt[Int]]],
        make[IArray[1 | 2]](CodecMakerConfig.withEncodingOnly(true))) // errors of decoding box illegal values
    }
    "compare immutable arrays of primitives with default values without boxing" in {
      checkNoBoxing(make[PrimitiveIArrayDefaults])
    }
  }
}
