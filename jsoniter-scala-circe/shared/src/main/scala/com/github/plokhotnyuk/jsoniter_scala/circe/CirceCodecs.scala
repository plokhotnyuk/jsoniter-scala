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

package com.github.plokhotnyuk.jsoniter_scala.circe

import com.github.plokhotnyuk.jsoniter_scala.core._
import io.circe._
import java.time._

/**
 * Implicit instances of circe's codecs for `Byte`, `Short`, `Int`, `Long`, `Float`, `Double`, `BigInt`, `BigDecimal`, and
 * `java.time.*` types except `ZoneId` and `ZoneOffset`.
 *
 * They are faster replacements of codecs with the same names of types from circe. Import them where codecs are derived:
 * {{{
 * import com.github.plokhotnyuk.jsoniter_scala.circe.CirceCodecs._
 * }}}
 */
object CirceCodecs {
  private[this] val pool = new ThreadLocal[(JsonReader, Array[Byte], JsonWriter)] {
    override def initialValue(): (JsonReader, Array[Byte], JsonWriter) = {
      val buf = new Array[Byte](512) // should be enough for the longest number or zoned date time value
      new Tuple3(new JsonReader(buf, charBuf = new Array[Char](512)), buf, new JsonWriter(buf))
    }
  }
  private[this] val readerConfig = ReaderConfig.withAppendHexDumpToParseException(false)
    .withPreferredBufSize(512).withMaxBufSize(512).withPreferredCharBufSize(512).withMaxCharBufSize(512)
  private[this] val writeConfig = WriterConfig.withPreferredBufSize(512)

  private[this] def stringCodec[A](codec: JsonValueCodec[A], name: String): Codec[A] = new Codec[A] {
    override def apply(x: A): Json = {
      val tlb = pool.get
      val buf = tlb._2
      io.circe.JsoniterScalaCodec.asciiStringToJString(buf, tlb._3.write(codec, x, buf, 0, 512, writeConfig))
    }

    override def apply(c: HCursor): Decoder.Result[A] = {
      val tlb = pool.get
      val buf = tlb._2
      val s = io.circe.JsoniterScalaCodec.stringValue(c)
      var len = 0
      if ((s ne null) && {
        len = s.length
        len <= 512
      } && {
        var bits, i = 0
        while (i < len) {
          val ch = s.charAt(i)
          buf(i) = ch.toByte
          bits |= ch
          i += 1
        }
        bits < 0x80
      }) {
        try return new Right(tlb._1.read(codec, buf, 0, len, readerConfig))
        catch {
          case _: JsonReaderException =>
        }
      }
      error(c)
    }

    private[this] def error(c: HCursor): Decoder.Result[A] = new Left(DecodingFailure(name, c.history))
  }

  /** Reads whole numbers from JSON numbers and strings, including `1.0`, `1e0`, and `"1"`. Writes JSON numbers. */
  implicit val byteC3C: Codec[Byte] = io.circe.JsoniterScalaCodec.byteCodec {
    val codec: JsonValueCodec[Byte] = new JsonValueCodec[Byte] {
      @inline
      override def decodeValue(in: JsonReader, default: Byte): Byte = {
        val x = in.readByte(isToken = false)
        if (in.hasRemaining()) in.decodeError("expected end of input")
        x
      }

      @inline
      override def encodeValue(x: Byte, out: JsonWriter): Unit = out.writeVal(x)

      @inline
      override def nullValue: Byte = 0
    }
    s =>
      pool.get._1.read(codec, s, readerConfig)
  }

  /** Reads whole numbers from JSON numbers and strings, including `1.0`, `1e0`, and `"1"`. Writes JSON numbers. */
  implicit val shortC3C: Codec[Short] = io.circe.JsoniterScalaCodec.shortCodec {
    val codec: JsonValueCodec[Short] = new JsonValueCodec[Short] {
      @inline
      override def decodeValue(in: JsonReader, default: Short): Short = {
        val x = in.readShort(isToken = false)
        if (in.hasRemaining()) in.decodeError("expected end of input")
        x
      }

      @inline
      override def encodeValue(x: Short, out: JsonWriter): Unit = out.writeVal(x)

      @inline
      override def nullValue: Short = 0
    }
    s =>
      pool.get._1.read(codec, s, readerConfig)
  }

  /** Reads whole numbers from JSON numbers and strings, including `1.0`, `1e0`, and `"1"`. Writes JSON numbers. */
  implicit val intC3C: Codec[Int] = io.circe.JsoniterScalaCodec.intCodec {
    val codec: JsonValueCodec[Int] = new JsonValueCodec[Int] {
      @inline
      override def decodeValue(in: JsonReader, default: Int): Int = {
        val x = in.readInt(isToken = false)
        if (in.hasRemaining()) in.decodeError("expected end of input")
        x
      }

      @inline
      override def encodeValue(x: Int, out: JsonWriter): Unit = out.writeVal(x)

      @inline
      override def nullValue: Int = 0
    }
    s =>
      pool.get._1.read(codec, s, readerConfig)
  }

  /** Reads whole numbers from JSON numbers and strings, including `1.0`, `1e0`, and `"1"`. Writes JSON numbers. */
  implicit val longC3C: Codec[Long] = io.circe.JsoniterScalaCodec.longCodec {
    val codec: JsonValueCodec[Long] = new JsonValueCodec[Long] {
      @inline
      override def decodeValue(in: JsonReader, default: Long): Long = {
        val x = in.readLong(isToken = false)
        if (in.hasRemaining()) in.decodeError("expected end of input")
        x
      }

      @inline
      override def encodeValue(x: Long, out: JsonWriter): Unit = out.writeVal(x)

      @inline
      override def nullValue: Long = 0L
    }
    s =>
      pool.get._1.read(codec, s, readerConfig)
  }

  /** Reads JSON numbers, strings, and `null` as `NaN`. Writes JSON numbers, and `null` for non-finite values. */
  implicit val floatC3C: Codec[Float] = io.circe.JsoniterScalaCodec.floatCodec {
    val codec: JsonValueCodec[Float] = new JsonValueCodec[Float] {
      @inline
      override def decodeValue(in: JsonReader, default: Float): Float = {
        val x = in.readFloat(isToken = false)
        if (in.hasRemaining()) in.decodeError("expected end of input")
        x
      }

      @inline
      override def encodeValue(x: Float, out: JsonWriter): Unit = out.writeVal(x)

      @inline
      override def nullValue: Float = 0.0f
    }
    s =>
      pool.get._1.read(codec, s, readerConfig)
  }

  /** Reads JSON numbers, strings, and `null` as `NaN`. Writes JSON numbers, and `null` for non-finite values. */
  implicit val doubleC3C: Codec[Double] = io.circe.JsoniterScalaCodec.doubleCodec {
    val codec: JsonValueCodec[Double] = new JsonValueCodec[Double] {
      @inline
      override def decodeValue(in: JsonReader, default: Double): Double = {
        val x = in.readDouble(isToken = false)
        if (in.hasRemaining()) in.decodeError("expected end of input")
        x
      }

      @inline
      override def encodeValue(x: Double, out: JsonWriter): Unit = out.writeVal(x)

      @inline
      override def nullValue: Double = 0.0
    }
    s =>
      pool.get._1.read(codec, s, readerConfig)
  }

  /** Reads whole numbers from JSON numbers and strings, including `1.0`, `1e0`, and `"1"`. Writes JSON numbers. */
  implicit val bigIntC3C: Codec[BigInt] = io.circe.JsoniterScalaCodec.bigIntCodec {
    val codec: JsonValueCodec[BigInt] = new JsonValueCodec[BigInt] {
      @inline
      override def decodeValue(in: JsonReader, default: BigInt): BigInt = {
        val x = in.readBigInt(isToken = false, default, JsonReader.bigIntDigitsLimit)
        if (in.hasRemaining()) in.decodeError("expected end of input")
        x
      }

      @inline
      override def encodeValue(x: BigInt, out: JsonWriter): Unit = out.writeVal(x)

      @inline
      override def nullValue: BigInt = null
    }
    s =>
      pool.get._1.read(codec, s, readerConfig)
  }

  /** Reads JSON numbers and strings, rounding them to 34 digits. Writes JSON numbers. */
  implicit val bigDecimalC3C: Codec[BigDecimal] = io.circe.JsoniterScalaCodec.bigDecimalCodec {
    val codec: JsonValueCodec[BigDecimal] = new JsonValueCodec[BigDecimal] {
      @inline
      override def decodeValue(in: JsonReader, default: BigDecimal): BigDecimal = {
        val x = in.readBigDecimal(isToken = false, default, JsonReader.bigDecimalMathContext,
          JsonReader.bigDecimalScaleLimit, JsonReader.bigDecimalDigitsLimit)
        if (in.hasRemaining()) in.decodeError("expected end of input")
        x
      }

      @inline
      override def encodeValue(x: BigDecimal, out: JsonWriter): Unit = out.writeVal(x)

      @inline
      override def nullValue: BigDecimal = null
    }
    s =>
      pool.get._1.read(codec, s, readerConfig)
  }

  /** Reads and writes JSON strings, like `"PT1H30M"`. */
  implicit val durationC3C: Codec[Duration] = stringCodec(new JsonValueCodec[Duration] {
    @inline
    override def decodeValue(in: JsonReader, default: Duration): Duration = {
      val x = in.readBytesAsDuration()
      if (in.hasRemaining()) in.decodeError("expected end of input")
      x
    }

    @inline
    override def encodeValue(x: Duration, out: JsonWriter): Unit = out.writeBytes(x)

    @inline
    override def nullValue: Duration = null
  }, "Duration")

  /** Reads and writes JSON strings, like `"2026-12-31T12:30:45Z"`. */
  implicit val instantC3C: Codec[Instant] = stringCodec(new JsonValueCodec[Instant] {
    @inline
    override def decodeValue(in: JsonReader, default: Instant): Instant = {
      val x = in.readBytesAsInstant()
      if (in.hasRemaining()) in.decodeError("expected end of input")
      x
    }

    @inline
    override def encodeValue(x: Instant, out: JsonWriter): Unit = out.writeBytes(x)

    @inline
    override def nullValue: Instant = null
  }, "Instant")

  /** Reads and writes JSON strings, like `"2026-12-31"`. */
  implicit val localDateC3C: Codec[LocalDate] = stringCodec(new JsonValueCodec[LocalDate] {
    @inline
    override def decodeValue(in: JsonReader, default: LocalDate): LocalDate = {
      val x = in.readBytesAsLocalDate()
      if (in.hasRemaining()) in.decodeError("expected end of input")
      x
    }

    @inline
    override def encodeValue(x: LocalDate, out: JsonWriter): Unit = out.writeBytes(x)

    @inline
    override def nullValue: LocalDate = null
  }, "LocalDate")

  /** Reads and writes JSON strings, like `"2026-12-31T12:30:45"`. */
  implicit val localDateTimeC3C: Codec[LocalDateTime] = stringCodec(new JsonValueCodec[LocalDateTime] {
    @inline
    override def decodeValue(in: JsonReader, default: LocalDateTime): LocalDateTime = {
      val x = in.readBytesAsLocalDateTime()
      if (in.hasRemaining()) in.decodeError("expected end of input")
      x
    }

    @inline
    override def encodeValue(x: LocalDateTime, out: JsonWriter): Unit = out.writeBytes(x)

    @inline
    override def nullValue: LocalDateTime = null
  }, "LocalDateTime")

  /** Reads and writes JSON strings, like `"12:30:45"`. */
  implicit val localTimeC3C: Codec[LocalTime] = stringCodec(new JsonValueCodec[LocalTime] {
    @inline
    override def decodeValue(in: JsonReader, default: LocalTime): LocalTime = {
      val x = in.readBytesAsLocalTime()
      if (in.hasRemaining()) in.decodeError("expected end of input")
      x
    }

    @inline
    override def encodeValue(x: LocalTime, out: JsonWriter): Unit = out.writeBytes(x)

    @inline
    override def nullValue: LocalTime = null
  }, "LocalTime")

  /** Reads and writes JSON strings, like `"--12-31"`. */
  implicit val monthDayC3C: Codec[MonthDay] = stringCodec(new JsonValueCodec[MonthDay] {
    @inline
    override def decodeValue(in: JsonReader, default: MonthDay): MonthDay = {
      val x = in.readBytesAsMonthDay()
      if (in.hasRemaining()) in.decodeError("expected end of input")
      x
    }

    @inline
    override def encodeValue(x: MonthDay, out: JsonWriter): Unit = out.writeBytes(x)

    @inline
    override def nullValue: MonthDay = null
  }, "MonthDay")

  /** Reads and writes JSON strings, like `"2026-12-31T12:30:45+02:00"`. */
  implicit val offsetDateTimeC3C: Codec[OffsetDateTime] = stringCodec(new JsonValueCodec[OffsetDateTime] {
    @inline
    override def decodeValue(in: JsonReader, default: OffsetDateTime): OffsetDateTime = {
      val x = in.readBytesAsOffsetDateTime()
      if (in.hasRemaining()) in.decodeError("expected end of input")
      x
    }

    @inline
    override def encodeValue(x: OffsetDateTime, out: JsonWriter): Unit = out.writeBytes(x)

    @inline
    override def nullValue: OffsetDateTime = null
  }, "OffsetDateTime")

  /** Reads and writes JSON strings, like `"12:30:45+02:00"`. */
  implicit val offsetTimeC3C: Codec[OffsetTime] = stringCodec(new JsonValueCodec[OffsetTime] {
    @inline
    override def decodeValue(in: JsonReader, default: OffsetTime): OffsetTime = {
      val x = in.readBytesAsOffsetTime()
      if (in.hasRemaining()) in.decodeError("expected end of input")
      x
    }

    @inline
    override def encodeValue(x: OffsetTime, out: JsonWriter): Unit = out.writeBytes(x)

    @inline
    override def nullValue: OffsetTime = null
  }, "OffsetTime")

  /** Reads and writes JSON strings, like `"P1Y2M3D"`. */
  implicit val periodC3C: Codec[Period] = stringCodec(new JsonValueCodec[Period] {
    @inline
    override def decodeValue(in: JsonReader, default: Period): Period = {
      val x = in.readBytesAsPeriod()
      if (in.hasRemaining()) in.decodeError("expected end of input")
      x
    }

    @inline
    override def encodeValue(x: Period, out: JsonWriter): Unit = out.writeBytes(x)

    @inline
    override def nullValue: Period = null
  }, "Period")

  /** Reads and writes JSON strings, like `"2026-12"`. */
  implicit val yearMonthC3C: Codec[YearMonth] = stringCodec(new JsonValueCodec[YearMonth] {
    @inline
    override def decodeValue(in: JsonReader, default: YearMonth): YearMonth = {
      val x = in.readBytesAsYearMonth()
      if (in.hasRemaining()) in.decodeError("expected end of input")
      x
    }

    @inline
    override def encodeValue(x: YearMonth, out: JsonWriter): Unit = out.writeBytes(x)

    @inline
    override def nullValue: YearMonth = null
  }, "YearMonth")

  /** Reads and writes JSON strings, like `"2026"`. */
  implicit val yearC3C: Codec[Year] = stringCodec(new JsonValueCodec[Year] {
    @inline
    override def decodeValue(in: JsonReader, default: Year): Year = {
      val x = in.readBytesAsYear()
      if (in.hasRemaining()) in.decodeError("expected end of input")
      x
    }

    @inline
    override def encodeValue(x: Year, out: JsonWriter): Unit = out.writeBytes(x)

    @inline
    override def nullValue: Year = null
  }, "Year")

  /** Reads and writes JSON strings, like `"2026-12-31T12:30:45+02:00[Europe/Kyiv]"`. */
  implicit val zonedDateTimeC3C: Codec[ZonedDateTime] = stringCodec(new JsonValueCodec[ZonedDateTime] {
    @inline
    override def decodeValue(in: JsonReader, default: ZonedDateTime): ZonedDateTime = {
      val x = in.readBytesAsZonedDateTime()
      if (in.hasRemaining()) in.decodeError("expected end of input")
      x
    }

    @inline
    override def encodeValue(x: ZonedDateTime, out: JsonWriter): Unit = out.writeBytes(x)

    @inline
    override def nullValue: ZonedDateTime = null
  }, "ZonedDateTime")
}