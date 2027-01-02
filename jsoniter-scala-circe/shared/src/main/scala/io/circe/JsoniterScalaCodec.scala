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

package io.circe

import com.github.plokhotnyuk.jsoniter_scala.circe.BigDecimalParser
import com.github.plokhotnyuk.jsoniter_scala.core._
import io.circe.Decoder.Result
import io.circe.Json._

import java.math.RoundingMode
import java.nio.charset.StandardCharsets
import java.util
import java.util.Comparator
import scala.collection.immutable.VectorBuilder
import scala.util.control.NonFatal

/** Parsers and serializers of JSON numbers for [[JsoniterScalaCodec]], and factories of codecs for `CirceCodecs`. */
object JsoniterScalaCodec {
  /**
   * Creates a number parser that detects integers vs floating-point values
   * and chooses an appropriate JSON number representation.
   *
   * @param mc the math context for rounding of decimal values, `java.math.MathContext.UNLIMITED` to parse them exactly
   * @param scaleLimit the exclusive limit of the absolute scale
   * @param digitsLimit the exclusive limit of decimal digits in the mantissa
   * @return a number parser
   */
  def numberParser(
      mc: java.math.MathContext = java.math.MathContext.UNLIMITED,
      scaleLimit: Int = JsonReader.bigDecimalScaleLimit,
      digitsLimit: Int = JsonReader.bigDecimalDigitsLimit): JsonReader => Json = in => new JNumber({
    val isNeg = in.isNextToken('-')
    in.rollbackToken()
    in.readNumber(null, mc, scaleLimit, digitsLimit) match {
      case l: java.lang.Long =>
        val v = l.longValue
        if (v != 0 || !isNeg) new JsonLong(v)
        else JsonNumber.fromDecimalStringUnsafe("-0") // the same representation as circe uses for negative zeros
      case bd: java.math.BigDecimal =>
        if (bd.signum != 0 || !isNeg) new JsonBigDecimal(bd)
        else JsonNumber.fromDecimalStringUnsafe("-" + bd.toString)
      case bi: java.math.BigInteger => new JsonBigDecimal(new java.math.BigDecimal(bi))
    }
  })

  /**
   * Default number parser that detects integers vs floating-point values
   * and chooses an appropriate JSON number representation.
   *
   * Parses numbers exactly, without rounding, but rejects numbers that exceed the default limits of `JsonReader` for
   * the number of digits (`JsonReader.bigDecimalDigitsLimit`) and the scale (`JsonReader.bigDecimalScaleLimit`).
   */
  val defaultNumberParser: JsonReader => Json = numberParser()

  /**
   * Default number serializer that writes JSON numbers as is.
   */
  val defaultNumberSerializer: (JsonWriter, JsonNumber) => Unit = (out: JsonWriter, x: JsonNumber) => x match {
    case l: JsonLong => out.writeVal(l.value)
    case f: JsonFloat => out.writeVal(f.value)
    case d: JsonDouble => out.writeVal(d.value)
    case bd: JsonBigDecimal => out.writeVal(bd.value)
    case _ => out.writeRawVal(x.toString.getBytes(StandardCharsets.UTF_8))
  }

  /**
   * A number serializer for JavaScript clients that writes as JSON strings numbers which can lose precision when parsed
   * by JavaScript to the `Number` type: integers out of the `[-2^52, 2^52)` range and decimals with more than 52 bits in
   * the unscaled value or with the scale out of the `[-256, 256]` range. `Float` and `Double` values are always written
   * as JSON numbers.
   */
  val jsCompatibleNumberSerializer: (JsonWriter, JsonNumber) => Unit = (out: JsonWriter, x: JsonNumber) => x match {
    case l: JsonLong =>
      val v = l.value
      if (v >= -4503599627370496L && v < 4503599627370496L) out.writeVal(v)
      else out.writeValAsString(v)
    case f: JsonFloat => out.writeVal(f.value)
    case d: JsonDouble => out.writeVal(d.value)
    case bd: JsonBigDecimal =>
      val v = bd.value
      val bl = v.unscaledValue.bitLength
      val s = v.scale
      if (bl <= 52 && s >= -256 && s <= 256) out.writeVal(v)
      else out.writeValAsString(v)
    case _ => x.toBigDecimal match {
      case Some(bd) =>
        val u = bd.bigDecimal
        val bl = u.unscaledValue.bitLength
        val s = u.scale
        if (bl <= 52 && s >= -256 && s <= 256) out.writeVal(u)
        else out.writeValAsString(u)
      case _ =>
        out.writeNonEscapedAsciiVal(x.toString)
    }
  }

  private[this] val intMin = java.math.BigDecimal.valueOf(Int.MinValue)

  private[this] val intMax = java.math.BigDecimal.valueOf(Int.MaxValue)

  private[this] val longMin = java.math.BigDecimal.valueOf(Long.MinValue)

  private[this] val longMax = java.math.BigDecimal.valueOf(Long.MaxValue)


  /**
   * Converts an ASCII byte array to a JSON string.
   *
   * @param buf the ASCII byte array
   * @param len the number of bytes to convert
   * @return a JSON string
   */
  @inline
  def asciiStringToJString(buf: Array[Byte], len: Int): Json = new JString(new String(buf, 0, len, StandardCharsets.US_ASCII))

  /**
   * Extracts a `String` value from a JSON cursor.
   *
   * @param c the JSON cursor
   * @return the `String` value, or `null` if the cursor does not point to a string
   */
  @inline
  def stringValue(c: HCursor): String = c.value match {
    case s: JString => s.value
    case _ => null
  }

  /**
    * Creates a codec for `Byte` values, that also decodes them from JSON strings and from whole numbers with a fraction
    * or an exponent, like `1.0` or `1e0`.
    *
    * @param fromString a function that parses values from JSON strings without a fraction and an exponent
    * @return a codec for `Byte` values
    */
  def byteCodec(fromString: String => Byte): Codec[Byte] = new Codec[Byte] {
    final def apply(c: HCursor): Result[Byte] = c.value match {
      case n: JNumber =>
        n.value match {
          case jl: JsonLong =>
            val l = jl.value
            val b = l.toByte
            if (b == l) return new Right(b)
          case jbd: JsonBigDecimal =>
            val bd = intValueExact(jbd.value)
            if (bd ne null) {
              val l = bd.intValue
              val b = l.toByte
              if (b == l) return new Right(b)
            }
          case y =>
            val bd = intValueExact(parseBigDecimal(y.toString))
            if (bd ne null) {
              val l = bd.intValue
              val b = l.toByte
              if (b == l) return new Right(b)
            }
        }
        fail(c)
      case s: JString =>
        val v = s.value
        if (hasFractionOrExponent(v)) {
          val bd = intValueExact(parseBigDecimal(v))
          if (bd ne null) {
            val l = bd.intValue
            val b = l.toByte
            if (b == l) return new Right(b)
          }
          fail(c)
        } else try new Right(fromString(v)) catch {
          case e if NonFatal(e) => fail(c)
        }
      case _ => fail(c)
    }

    @inline
    final def apply(x: Byte): Json = JsonNumber.fromLong(x.toLong)

    private[this] def fail(c: HCursor): Result[Byte] = new Left(DecodingFailure("Byte", c.history))
  }

  /**
    * Creates a codec for `Short` values, that also decodes them from JSON strings and from whole numbers with a
    * fraction or an exponent, like `1.0` or `1e0`.
    *
    * @param fromString a function that parses values from JSON strings without a fraction and an exponent
    * @return a codec for `Short` values
    */
  def shortCodec(fromString: String => Short): Codec[Short] = new Codec[Short] {
    final def apply(c: HCursor): Result[Short] = c.value match {
      case n: JNumber =>
        n.value match {
          case jl: JsonLong =>
            val l = jl.value
            val s = l.toShort
            if (s == l) return new Right(s)
          case jbd: JsonBigDecimal =>
            val bd = intValueExact(jbd.value)
            if (bd ne null) {
              val l = bd.intValue
              val s = l.toShort
              if (s == l) return new Right(s)
            }
          case y =>
            val bd = intValueExact(parseBigDecimal(y.toString))
            if (bd ne null) {
              val l = bd.intValue
              val s = l.toShort
              if (s == l) return new Right(s)
            }
        }
        fail(c)
      case s: JString =>
        val v = s.value
        if (hasFractionOrExponent(v)) {
          val bd = intValueExact(parseBigDecimal(v))
          if (bd ne null) {
            val l = bd.intValue
            val s = l.toShort
            if (s == l) return new Right(s)
          }
          fail(c)
        } else try new Right(fromString(v)) catch {
          case e if NonFatal(e) => fail(c)
        }
      case _ => fail(c)
    }

    @inline
    final def apply(x: Short): Json = JsonNumber.fromLong(x.toLong)

    private[this] def fail(c: HCursor): Result[Short] = new Left(DecodingFailure("Short", c.history))
  }

  /**
    * Creates a codec for `Int` values, that also decodes them from JSON strings and from whole numbers with a fraction
    * or an exponent, like `1.0` or `1e0`.
    *
    * @param fromString a function that parses values from JSON strings without a fraction and an exponent
    * @return a codec for `Int` values
    */
  def intCodec(fromString: String => Int): Codec[Int] = new Codec[Int] {
    final def apply(c: HCursor): Result[Int] = c.value match {
      case n: JNumber =>
        n.value match {
          case jl: JsonLong =>
            val l = jl.value
            val i = l.toInt
            if (i == l) return new Right(i)
          case jbd: JsonBigDecimal =>
            val bd = intValueExact(jbd.value)
            if (bd ne null) return new Right(bd.intValue)
          case y =>
            val bd = intValueExact(parseBigDecimal(y.toString))
            if (bd ne null) return new Right(bd.intValue)
        }
        fail(c)
      case s: JString =>
        val v = s.value
        if (hasFractionOrExponent(v)) {
          val bd = intValueExact(parseBigDecimal(v))
          if (bd ne null) return new Right(bd.intValue)
          fail(c)
        } else try new Right(fromString(v)) catch {
          case e if NonFatal(e) => fail(c)
        }
      case _ => fail(c)
    }

    @inline
    final def apply(x: Int): Json = JsonNumber.fromLong(x.toLong)

    private[this] def fail(c: HCursor): Result[Int] = new Left(DecodingFailure("Int", c.history))
  }

  /**
    * Creates a codec for `Long` values, that also decodes them from JSON strings and from whole numbers with a fraction
    * or an exponent, like `1.0` or `1e0`.
    *
    * @param fromString a function that parses values from JSON strings without a fraction and an exponent
    * @return a codec for `Long` values
    */
  def longCodec(fromString: String => Long): Codec[Long] = new Codec[Long] {
    final def apply(c: HCursor): Result[Long] = c.value match {
      case n: JNumber =>
        n.value match {
          case jl: JsonLong => return new Right(jl.value)
          case jbd: JsonBigDecimal =>
            val bd = longValueExact(jbd.value)
            if (bd ne null) return new Right(bd.longValue)
          case x =>
            val bd = longValueExact(parseBigDecimal(x.toString))
            if (bd ne null) return new Right(bd.longValue)
        }
        fail(c)
      case s: JString =>
        val v = s.value
        if (hasFractionOrExponent(v)) {
          val bd = longValueExact(parseBigDecimal(v))
          if (bd ne null) return new Right(bd.longValue)
          fail(c)
        } else try new Right(fromString(v)) catch {
          case e if NonFatal(e) => fail(c)
        }
      case _ => fail(c)
    }

    @inline
    final def apply(x: Long): Json = JsonNumber.fromLong(x)

    private[this] def fail(c: HCursor): Result[Long] = new Left(DecodingFailure("Long", c.history))
  }

  /**
    * Creates a codec for `Float` values, that also decodes them from JSON strings. Non-finite values are encoded as
    * JSON `null`, that is decoded as `NaN`.
    *
    * @param fromString a function that parses values from JSON strings
    * @return a codec for `Float` values
    */
  def floatCodec(fromString: String => Float): Codec[Float] = new Codec[Float] {
    final def apply(c: HCursor): Result[Float] = c.value match {
      case n: JNumber => new Right(n.value.toFloat)
      case s: JString => try new Right(fromString(s.value)) catch {
        case e if NonFatal(e) => fail(c)
      }
      case _: JNull.type => new Right(Float.NaN)
      case _ => fail(c)
    }

    @inline
    final def apply(x: Float): Json =
      if (java.lang.Float.isFinite(x)) new JNumber(new JsonFloat(x))
      else Null

    private[this] def fail(c: HCursor): Result[Float] = new Left(DecodingFailure("Float", c.history))
  }

  /**
    * Creates a codec for `Double` values, that also decodes them from JSON strings. Non-finite values are encoded as
    * JSON `null`, that is decoded as `NaN`.
    *
    * @param fromString a function that parses values from JSON strings
    * @return a codec for `Double` values
    */
  def doubleCodec(fromString: String => Double): Codec[Double] = new Codec[Double] {
    final def apply(c: HCursor): Result[Double] = c.value match {
      case n: JNumber => new Right(n.value.toDouble)
      case s: JString => try new Right(fromString(s.value)) catch {
        case e if NonFatal(e) => fail(c)
      }
      case _: JNull.type => new Right(Double.NaN)
      case _ => fail(c)
    }

    @inline
    final def apply(x: Double): Json =
      if (java.lang.Double.isFinite(x)) new JNumber(new JsonDouble(x))
      else Null

    private[this] def fail(c: HCursor): Result[Double] = new Left(DecodingFailure("Double", c.history))
  }

  /**
    * Creates a codec for `BigInt` values with the default digits limit (`JsonReader.bigIntDigitsLimit`).
    *
    * @param fromString a function that parses values from JSON strings without a fraction and an exponent
    * @return a codec for `BigInt` values
    */
  def bigIntCodec(fromString: String => BigInt): Codec[BigInt] = bigIntCodec(fromString, JsonReader.bigIntDigitsLimit)

  /**
   * Creates a codec for `BigInt` values.
   *
   * @param fromString a function that parses `BigInt` values from JSON strings without a fraction and an exponent
   * @param digitsLimit the exclusive limit of decimal digits
   * @return a codec for `BigInt` values
   */
  def bigIntCodec(fromString: String => BigInt, digitsLimit: Int): Codec[BigInt] = new Codec[BigInt] {
    final def apply(c: HCursor): Result[BigInt] = try c.value match {
      case n: JNumber => n.value match {
        case jl: JsonLong => new Right(BigInt(jl.value))
        case jbd: JsonBigDecimal => toBigInt(jbd.value, c)
        case x: BiggerDecimalJsonNumber => toBigInt(parseBigDecimal(x.toString, digitsLimit), c)
        case x => toBigInt(x.toBigDecimal.get.bigDecimal, c)
      }
      case s: JString =>
        val v = s.value
        if (hasFractionOrExponent(v)) toBigInt(parseBigDecimal(v, digitsLimit), c)
        else new Right(fromString(v))
      case _ => fail(c)
    } catch {
      case e if NonFatal(e) => fail(c)
    }

    @inline
    final def apply(x: BigInt): Json =
      if (x.isValidLong) JsonNumber.fromLong(x.longValue)
      else new JNumber(new JsonBigDecimal(new java.math.BigDecimal(x.bigInteger)))

    private[this] def toBigInt(bd: java.math.BigDecimal, c: HCursor): Result[BigInt] =
      if (bd eq null) fail(c)
      else {
        val s = bd.scale
        val isZero = bd.signum == 0
        if (isZero || bd.precision - s + Int.MaxValue < Int.MinValue + digitsLimit - 1) { // see `intValueExact`
          val w =
            if (s == 0) bd
            else if (isZero) java.math.BigDecimal.ZERO
            else wholeOrNull(bd)
          if (w ne null) new Right(new BigInt(w.unscaledValue))
          else fail(c)
        } else fail(c)
      }

    private[this] def fail(c: HCursor): Result[BigInt] = new Left(DecodingFailure("BigInt", c.history))
  }

  /**
    * Creates a codec for `BigDecimal` values, that also decodes them from JSON strings. Decoded JSON numbers are
    * rounded and limited by defaults of `JsonReader`.
    *
    * @param fromString a function that parses values from JSON strings
    * @return a codec for `BigDecimal` values
    */
  def bigDecimalCodec(fromString: String => BigDecimal): Codec[BigDecimal] = new Codec[BigDecimal] {
    final def apply(c: HCursor): Result[BigDecimal] = c.value match {
      case n: JNumber => n.value match {
        case jl: JsonLong => new Right(new BigDecimal(new java.math.BigDecimal(jl.value)))
        case jbd: JsonBigDecimal => withScaleLimit(jbd.value, c)
        case x =>
          val bd = BigDecimalParser.parse(x.toString, JsonReader.bigDecimalMathContext, JsonReader.bigDecimalDigitsLimit)
          if (bd ne null) new Right(new BigDecimal(bd, JsonReader.bigDecimalMathContext))
          else fail(c)
      }
      case s: JString => try new Right(fromString(s.value)) catch {
        case e if NonFatal(e) => fail(c)
      }
      case _ => fail(c)
    }

    @inline
    final def apply(x: BigDecimal): Json = new JNumber(new JsonBigDecimal(x.bigDecimal))

    // rounds like `JsonReader.readBigDecimal` does and rejects values with the absolute scale out of its default limit
    private[this] def withScaleLimit(x: java.math.BigDecimal, c: HCursor): Result[BigDecimal] = try {
      val mc = JsonReader.bigDecimalMathContext
      val bd = x.round(mc)
      val s = bd.scale
      if (s >= JsonReader.bigDecimalScaleLimit || s <= -JsonReader.bigDecimalScaleLimit) fail(c)
      else new Right(new BigDecimal(bd, mc))
    } catch {
      case e if NonFatal(e) => fail(c) // the scale can overflow during rounding
    }

    private[this] def fail(c: HCursor): Result[BigDecimal] = new Left(DecodingFailure("BigDecimal", c.history))
  }

  private[this] def intValueExact(x: java.math.BigDecimal): java.math.BigDecimal =
    if (x eq null) null
    else if (x.signum != 0) {
      val s = x.scale
      val p = x.precision
      var bd = x
      // unsigned comparison of `p - s - 1` with 10: rejects values with no integer digits or more than 10 of them
      if (p - s + Int.MaxValue < Int.MinValue + 10 && (s == 0 || {
        bd = wholeOrNull(x)
        bd ne null
      }) && (p - s != 10 || bd.compareTo(intMin) >= 0 && bd.compareTo(intMax) <= 0)) bd
      else null
    } else java.math.BigDecimal.ZERO

  private[this] def longValueExact(x: java.math.BigDecimal): java.math.BigDecimal =
    if (x eq null) null
    else if (x.signum != 0) {
      val s = x.scale
      val p = x.precision
      var bd = x
      // unsigned comparison of `p - s - 1` with 19: rejects values with no integer digits or more than 19 of them
      if (p - s + Int.MaxValue < Int.MinValue + 19 && (s == 0 || {
        bd = wholeOrNull(x)
        bd ne null
      }) && (p - s != 19 || bd.compareTo(longMin) >= 0 && bd.compareTo(longMax) <= 0)) bd
      else null
    } else java.math.BigDecimal.ZERO

  private[this] def hasFractionOrExponent(s: String): Boolean = {
    var i = s.length
    while ({
      i -= 1
      i >= 0 && {
        val ch = s.charAt(i)
        ch != '.' && (ch | 0x20) != 'e'
      }
    }) ()
    i >= 0
  }

  // Returns `null` for malformed input or when limits are exceeded. The default precision is equal to the limit of digits,
  // so values are never rounded
  private[this] def parseBigDecimal(s: String, digitsLimit: Int = JsonReader.bigDecimalDigitsLimit): java.math.BigDecimal =
    BigDecimalParser.parse(s, new java.math.MathContext(digitsLimit), digitsLimit)

  // avoids `ArithmeticException`, which is expensive, especially for Scala Native
  private[this] def wholeOrNull(x: java.math.BigDecimal): java.math.BigDecimal = {
    val bd = x.setScale(0, RoundingMode.DOWN)
    if (bd.compareTo(x) == 0) bd
    else null
  }
}

/**
 * A JSON value codec that parses and serializes JSON values to/from circe's JSON AST.
 *
 * @param maxDepth the max depth of nested JSON arrays and objects for decoding and encoding
 * @param initialSize the initial size hint for maps of JSON object fields
 * @param doSerialize returns `true` for values of JSON object fields to serialize
 * @param numberParser parses JSON numbers
 * @param numberSerializer serializes JSON numbers
 * @param sortKeys turns on sorting of JSON object keys by `String.compareTo`
 */
final class JsoniterScalaCodec(
    maxDepth: Int,
    initialSize: Int,
    doSerialize: Json => Boolean,
    numberParser: JsonReader => Json,
    numberSerializer: (JsonWriter, JsonNumber) => Unit,
    sortKeys: Boolean) extends JsonValueCodec[Json] {

  /**
   * An auxiliary constructor for backward binary compatibility.
   *
   * @param maxDepth the max depth of nested JSON arrays and objects for decoding and encoding
   * @param initialSize the initial size hint for maps of JSON object fields
   * @param doSerialize returns `true` for values of JSON object fields to serialize
   * @param numberParser parses JSON numbers
   */
  def this(maxDepth: Int, initialSize: Int, doSerialize: Json => Boolean, numberParser: JsonReader => Json) =
    this(maxDepth, initialSize, doSerialize, numberParser, JsoniterScalaCodec.defaultNumberSerializer, false)

  /**
   * An auxiliary constructor for backward binary compatibility.
   *
   * @param maxDepth the max depth of nested JSON arrays and objects for decoding and encoding
   * @param initialSize the initial size hint for maps of JSON object fields
   * @param doSerialize returns `true` for values of JSON object fields to serialize
   * @param numberParser parses JSON numbers
   * @param numberSerializer serializes JSON numbers
   */
  def this(
    maxDepth: Int,
    initialSize: Int,
    doSerialize: Json => Boolean,
    numberParser: JsonReader => Json,
    numberSerializer: (JsonWriter, JsonNumber) => Unit
  ) = this(maxDepth, initialSize, doSerialize, numberParser, numberSerializer, false)

  private[this] val trueValue = True
  private[this] val falseValue = False
  private[this] val emptyArrayValue = new JArray(Vector.empty)
  private[this] val emptyObjectValue = new JObject(JsonObject.empty)
  private[this] val keyComparator = new Comparator[(String, Json)] {
    override def compare(o1: (String, Json), o2: (String, Json)): Int = o1._1.compareTo(o2._1)
  }

  override val nullValue: Json = JNull

  @inline
  override def decodeValue(in: JsonReader, default: Json): Json = decode(in, maxDepth)

  @inline
  override def encodeValue(x: Json, out: JsonWriter): Unit = encode(x, out, maxDepth)

  private[this] def decode(in: JsonReader, depth: Int): Json = {
    val b = in.nextToken()
    if (b == '"') {
      in.rollbackToken()
      new JString(in.readString(null))
    } else if (b == 'f' || b == 't') {
      in.rollbackToken()
      if (in.readBoolean()) trueValue
      else falseValue
    } else if (b >= '0' && b <= '9' || b == '-') {
      in.rollbackToken()
      numberParser(in)
    } else if (b == '[') {
      val depthM1 = depth - 1
      if (depthM1 < 0) in.decodeError("depth limit exceeded")
      if (in.isNextToken(']')) emptyArrayValue
      else {
        in.rollbackToken()
        val x = new VectorBuilder[Json]
        while ({
          x += decode(in, depthM1)
          in.isNextToken(',')
        }) ()
        if (in.isCurrentToken(']')) new JArray(x.result())
        else in.arrayEndOrCommaError()
      }
    } else if (b == '{') {
      val depthM1 = depth - 1
      if (depthM1 < 0) in.decodeError("depth limit exceeded")
      if (in.isNextToken('}')) emptyObjectValue
      else {
        in.rollbackToken()
        val x = new util.LinkedHashMap[String, Json](initialSize, 0.75f)
        while ({
          x.put(in.readKeyAsString(), decode(in, depthM1))
          in.isNextToken(',')
        }) ()
        if (in.isCurrentToken('}')) new JObject(JsonObject.fromLinkedHashMap(x))
        else in.objectEndOrCommaError()
      }
    } else in.readNullOrError(nullValue, "expected JSON value")
  }

  private[this] def encode(x: Json, out: JsonWriter, depth: Int): Unit = x match {
    case s: JString => out.writeVal(s.value)
    case b: JBoolean => out.writeVal(b.value)
    case n: JNumber => numberSerializer(out, n.value)
    case a: JArray =>
      val depthM1 = depth - 1
      if (depthM1 < 0) out.encodeError("depth limit exceeded")
      out.writeArrayStart()
      a.value.foreach(v => encode(v, out, depthM1))
      out.writeArrayEnd()
    case o: JObject =>
      val depthM1 = depth - 1
      if (depthM1 < 0) out.encodeError("depth limit exceeded")
      out.writeObjectStart()
      if (sortKeys) {
        val es = new Array[(String, Json)](o.value.size)
        o.value.toIterable.copyToArray(es, 0)
        java.util.Arrays.sort(es, keyComparator)
        var i = 0
        while (i < es.length) {
          val kv = es(i)
          i += 1
          if (doSerialize(kv._2)) {
            out.writeKey(kv._1)
            encode(kv._2, out, depthM1)
          }
        }
      } else {
        val it = o.value.toIterable.iterator
        while (it.hasNext) {
          val kv = it.next()
          if (doSerialize(kv._2)) {
            out.writeKey(kv._1)
            encode(kv._2, out, depthM1)
          }
        }
      }
      out.writeObjectEnd()
    case _ => out.writeNull()
  }
}