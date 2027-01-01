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

import java.io.InputStream
import java.math.MathContext
import java.nio.ByteBuffer
import java.time._
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import com.github.plokhotnyuk.jsoniter_scala.core.JsonReader._
import java.nio.charset.StandardCharsets.UTF_8
import scala.annotation.{switch, tailrec}
import scala.{specialized => sp}

/**
  * A reader of JSON input for custom codecs. Generated codecs use it too.
  *
  * Routines, like `readFromArray`, create it and pass it to [[JsonValueCodec.decodeValue]] and
  * [[JsonKeyCodec.decodeKey]]. Methods move the read position forward: `readInt()`, `readString(default)`, and others
  * read values, `readKeyAs...()` read keys of JSON objects together with `:`, while `isNextToken` and `rollbackToken()`
  * help to choose what to read next:
  * {{{
  * // reads a number from both 1 and "1"
  * def decodeValue(in: JsonReader, default: Int): Int = {
  *   val isString = in.isNextToken('"')
  *   in.rollbackToken()
  *   if (isString) in.readStringAsInt()
  *   else in.readInt()
  * }
  * }}}
  * Call `decodeError` to report your own errors, it adds the position in the input. Don't keep references to the
  * reader, because it is reused for other inputs.
  *
  * @param buf the internal buffer with JSON input
  * @param head the read position in the internal buffer
  * @param tail the tail position in the internal buffer
  * @param mark the current mark position
  * @param charBuf the internal char buffer for parsed strings and keys
  * @param bbuf the byte buffer with JSON input
  * @param in the input stream with JSON input
  * @param totalRead the total number of bytes read from `bbuf` or `in`
  * @param config the reader configuration
  */
final class JsonReader private[jsoniter_scala](
    private[this] var buf: Array[Byte] = new Array[Byte](32768),
    private[this] var head: Int = 0,
    private[this] var tail: Int = 0,
    private[this] var mark: Int = -1,
    private[this] var charBuf: Array[Char] = new Array[Char](4096),
    private[this] var bbuf: ByteBuffer = null,
    private[this] var in: InputStream = null,
    private[this] var totalRead: Long = 0,
    private[this] var config: ReaderConfig = null) {
  private[this] var magnitude: Array[Byte] = _
  private[this] var zoneIdKey: Key = _
  private[this] var maxPreferredBufSize: Int = 0
  private[this] var maxPreferredCharBufSize: Int = 0

  /**
    * Throws a [[JsonReaderException]] for a missing required field with the given name.
    *
    * @param reqField the name of the missing required field
    * @throws JsonReaderException always
    */
  @noinline
  def requiredFieldError(reqField: String): Nothing = {
    var i = appendString("missing required field \"", 0)
    i = appendString(reqField, i)
    i = appendChar('"', i)
    decodeError(i, head - 1, null)
  }

  /**
    * Throws a [[JsonReaderException]] for a duplicated field whose name is in the internal char buffer.
    *
    * @param len the length of the duplicated field name in the internal char buffer
    * @throws JsonReaderException always
    */
  @noinline
  def duplicatedKeyError(len: Int): Nothing = {
    var i = prependString("duplicated field \"", len)
    i = appendChar('"', i)
    decodeError(i, head - 1, null)
  }

  /**
    * Throws a [[JsonReaderException]] for a duplicated field with the given name.
    *
    * @param key the name of the duplicated field
    * @throws JsonReaderException always
    */
  @noinline
  def duplicatedKeyError(key: String): Nothing = {
    var i = appendString("duplicated field \"", 0)
    i = appendString(key, i)
    i = appendChar('"', i)
    decodeError(i, head - 1, null)
  }

  /**
    * Throws a [[JsonReaderException]] for an unexpected field whose name is in the internal char buffer.
    *
    * @param len the length of the unexpected field name in the internal char buffer
    * @throws JsonReaderException always
    */
  @noinline
  def unexpectedKeyError(len: Int): Nothing = {
    var i = prependString("unexpected field \"", len)
    i = appendChar('"', i)
    decodeError(i, head - 1, null)
  }

  /**
    * Throws a [[JsonReaderException]] for an illegal discriminator field name.
    *
    * @throws JsonReaderException always
    */
  @noinline
  def discriminatorError(): Nothing = decodeError("illegal discriminator")

  /**
    * Throws a [[JsonReaderException]] for an illegal value of the discriminator field with the given name.
    *
    * @param discriminatorFieldName the name of the discriminator field
    * @throws JsonReaderException always
    */
  @noinline
  def discriminatorValueError(discriminatorFieldName: String): Nothing = {
    var i = appendString("illegal value of discriminator field \"", 0)
    i = appendString(discriminatorFieldName, i)
    i = appendChar('"', i)
    decodeError(i, head - 1, null)
  }

  /**
    * Throws a [[JsonReaderException]] for an illegal enum value.
    *
    * @param value the illegal enum value
    * @throws JsonReaderException always
    */
  @noinline
  def enumValueError(value: String): Nothing = {
    var i = appendString("illegal enum value \"", 0)
    i = appendString(value, i)
    i = appendChar('"', i)
    decodeError(i, head - 1, null)
  }

  /**
    * Throws a [[JsonReaderException]] for an illegal enum value in the internal char buffer.
    *
    * @param len the length of the illegal enum value in the internal char buffer
    * @throws JsonReaderException always
    */
  @noinline
  def enumValueError(len: Int): Nothing = {
    var i = prependString("illegal enum value \"", len)
    i = appendChar('"', i)
    decodeError(i, head - 1, null)
  }

  /**
    * Sets a mark at the current read position. Call `resetMark()` or `rollbackToMark()` after it. Pairs of `setMark()`
    * with `resetMark()` or `rollbackToMark()` can't be nested.
    */
  def setMark(): Unit = mark = head

  /**
    * Skips fields of the current JSON object until it finds a key with the given name. Values of the skipped fields
    * aren't validated, see `skip()`.
    *
    * @param key the JSON key to find
    * @return `true` if the key is found, `false` if the JSON object ends
    * @throws JsonReaderException if the JSON key has an illegal encoding or the input ends unexpectedly
    */
  def skipToKey(key: String): Boolean = {
    while (!isCharBufEqualsTo(readKeyAsCharBuf(), key)) {
      skip()
      if (!isNextToken(',', head)) return false
    }
    true
  }

  /**
    * Rolls back the read position to the mark.
    *
    * @throws java.lang.IllegalStateException if `setMark()` wasn't called before
    */
  def rollbackToMark(): Unit = {
    if (mark < 0) missingSetMarkOperation()
    head = mark
    mark = -1
  }

  /**
   * Resets the mark without changing the read position.
   *
   * @throws java.lang.IllegalStateException if `setMark()` wasn't called before
   */
  def resetMark(): Unit = {
    if (mark < 0) missingSetMarkOperation()
    mark = -1
  }

  /**
    * Reads a JSON key into the internal char buffer and returns the length of the key.
    *
    * @return the length of the key in the internal char buffer
    * @throws JsonReaderException if the JSON key has an illegal encoding or the input ends unexpectedly
    */
  def readKeyAsCharBuf(): Int = {
    nextTokenOrError('"', head)
    val pos = head
    val len = parseString(0, Math.min(tail - pos, charBuf.length), charBuf, pos)
    nextTokenOrError(':', head)
    len
  }

  /**
    * Reads a JSON key and checks if its bytes match the expected ASCII key. If not, the key is read into the internal
    * char buffer.
    *
    * @param s the expected key, it should contain only ASCII chars except `"`, a backslash and control chars
    * @return `-1` if bytes of the key match the expected one, otherwise the length of the key in the internal char
    *         buffer, that still can be equal to the expected key when it is escaped or not fully loaded to the buffer
    * @throws JsonReaderException if the JSON key has an illegal encoding or the input ends unexpectedly
    */
  def readKeyAsCharBufOrNonEscapedAsciiMatch(s: String): Int = {
    nextTokenOrError('"', head)
    val pos = head
    val len = s.length
    var l = -1
    // Only already loaded bytes are matched, keys that are not fully loaded yet are parsed to the internal char buffer
    if (pos + len < tail && isExpectedNonEscapedAsciiKey(s, len, pos)) head = pos + len + 1
    else l = parseString(0, Math.min(tail - pos, charBuf.length), charBuf, pos)
    nextTokenOrError(':', head)
    l
  }

  /**
    * Reads a JSON key into the internal char buffer and returns a `String` instance.
    *
    * @return the parsed `String` value
    * @throws JsonReaderException if the JSON key has an illegal encoding or the input ends unexpectedly
    */
  def readKeyAsString(): String = {
    nextTokenOrError('"', head)
    val s = parseString(head)
    nextTokenOrError(':', head)
    s
  }

  /**
    * Reads a JSON key, like `"PT1H30M"`, into a [[java.time.Duration]] instance.
    *
    * @return the parsed [[java.time.Duration]] value
    * @throws JsonReaderException if the JSON key has an illegal format or the input ends unexpectedly
    */
  def readKeyAsDuration(): Duration = {
    nextTokenOrError('"', head)
    val x = parseDuration()
    nextTokenOrError(':', head)
    x
  }

  /**
    * Reads a JSON key, like `"2026-12-31T12:30:45Z"`, into a [[java.time.Instant]] instance.
    *
    * @return the parsed [[java.time.Instant]] value
    * @throws JsonReaderException if the JSON key has an illegal format or the input ends unexpectedly
    */
  def readKeyAsInstant(): Instant = {
    nextTokenOrError('"', head)
    val x = parseInstant()
    nextTokenOrError(':', head)
    x
  }

  /**
    * Reads a JSON key, like `"2026-12-31"`, into a [[java.time.LocalDate]] instance.
    *
    * @return the parsed [[java.time.LocalDate]] value
    * @throws JsonReaderException if the JSON key has an illegal format or the input ends unexpectedly
    */
  def readKeyAsLocalDate(): LocalDate = {
    nextTokenOrError('"', head)
    val x = parseLocalDate()
    nextTokenOrError(':', head)
    x
  }

  /**
    * Reads a JSON key, like `"2026-12-31T12:30:45"`, into a [[java.time.LocalDateTime]] instance.
    *
    * @return the parsed [[java.time.LocalDateTime]] value
    * @throws JsonReaderException if the JSON key has an illegal format or the input ends unexpectedly
    */
  def readKeyAsLocalDateTime(): LocalDateTime = {
    nextTokenOrError('"', head)
    val x = parseLocalDateTime()
    nextTokenOrError(':', head)
    x
  }

  /**
    * Reads a JSON key, like `"12:30:45"`, into a [[java.time.LocalTime]] instance.
    *
    * @return the parsed [[java.time.LocalTime]] value
    * @throws JsonReaderException if the JSON key has an illegal format or the input ends unexpectedly
    */
  def readKeyAsLocalTime(): LocalTime = {
    nextTokenOrError('"', head)
    val x = parseLocalTime()
    nextTokenOrError(':', head)
    x
  }

  /**
    * Reads a JSON key, like `"--12-31"`, into a [[java.time.MonthDay]] instance.
    *
    * @return the parsed [[java.time.MonthDay]] value
    * @throws JsonReaderException if the JSON key has an illegal format or the input ends unexpectedly
    */
  def readKeyAsMonthDay(): MonthDay = {
    nextTokenOrError('"', head)
    val x = parseMonthDay(head)
    nextTokenOrError(':', head)
    x
  }

  /**
    * Reads a JSON key, like `"2026-12-31T12:30:45+02:00"`, into a [[java.time.OffsetDateTime]] instance.
    *
    * @return the parsed [[java.time.OffsetDateTime]] value
    * @throws JsonReaderException if the JSON key has an illegal format or the input ends unexpectedly
    */
  def readKeyAsOffsetDateTime(): OffsetDateTime = {
    nextTokenOrError('"', head)
    val x = parseOffsetDateTime()
    nextTokenOrError(':', head)
    x
  }

  /**
    * Reads a JSON key, like `"12:30:45+02:00"`, into a [[java.time.OffsetTime]] instance.
    *
    * @return the parsed [[java.time.OffsetTime]] value
    * @throws JsonReaderException if the JSON key has an illegal format or the input ends unexpectedly
    */
  def readKeyAsOffsetTime(): OffsetTime = {
    nextTokenOrError('"', head)
    val x = parseOffsetTime()
    nextTokenOrError(':', head)
    x
  }

  /**
    * Reads a JSON key, like `"P1Y2M3D"`, into a [[java.time.Period]] instance.
    *
    * @return the parsed [[java.time.Period]] value
    * @throws JsonReaderException if the JSON key has an illegal format or the input ends unexpectedly
    */
  def readKeyAsPeriod(): Period = {
    nextTokenOrError('"', head)
    val x = parsePeriod()
    nextTokenOrError(':', head)
    x
  }

  /**
    * Reads a JSON key, like `"2026"`, into a [[java.time.Year]] instance.
    *
    * @return the parsed [[java.time.Year]] value
    * @throws JsonReaderException if the JSON key has an illegal format or the input ends unexpectedly
    */
  def readKeyAsYear(): Year = {
    nextTokenOrError('"', head)
    val x = Year.of(parseYearWithByte('"', head))
    nextTokenOrError(':', head)
    x
  }

  /**
    * Reads a JSON key, like `"2026-12"`, into a [[java.time.YearMonth]] instance.
    *
    * @return the parsed [[java.time.YearMonth]] value
    * @throws JsonReaderException if the JSON key has an illegal format or the input ends unexpectedly
    */
  def readKeyAsYearMonth(): YearMonth = {
    nextTokenOrError('"', head)
    val x = parseYearMonth(head)
    nextTokenOrError(':', head)
    x
  }

  /**
    * Reads a JSON key, like `"2026-12-31T12:30:45+02:00[Europe/Kyiv]"`, into a [[java.time.ZonedDateTime]] instance.
    *
    * @return the parsed [[java.time.ZonedDateTime]] value
    * @throws JsonReaderException if the JSON key has an illegal format or the input ends unexpectedly
    */
  def readKeyAsZonedDateTime(): ZonedDateTime = {
    nextTokenOrError('"', head)
    val x = parseZonedDateTime()
    nextTokenOrError(':', head)
    x
  }

  /**
    * Reads a JSON key, like `"Europe/Kyiv"`, into a [[java.time.ZoneId]] instance.
    *
    * @return the parsed [[java.time.ZoneId]] value
    * @throws JsonReaderException if the JSON key has an illegal format or the input ends unexpectedly
    */
  def readKeyAsZoneId(): ZoneId = {
    nextTokenOrError('"', head)
    val x = parseZoneId()
    nextTokenOrError(':', head)
    x
  }

  /**
    * Reads a JSON key, like `"+02:00"`, into a [[java.time.ZoneOffset]] instance.
    *
    * @return the parsed [[java.time.ZoneOffset]] value
    * @throws JsonReaderException if the JSON key has an illegal format or the input ends unexpectedly
    */
  def readKeyAsZoneOffset(): ZoneOffset = {
    nextTokenOrError('"', head)
    val x = parseZoneOffset()
    nextTokenOrError(':', head)
    x
  }

  /**
    * Reads a JSON key into a `Boolean` value.
    *
    * @return the parsed `Boolean` value
    * @throws JsonReaderException if the JSON key has an illegal format or the input ends unexpectedly
    */
  def readKeyAsBoolean(): Boolean = {
    nextTokenOrError('"', head)
    val x = parseBoolean(isToken = false, head)
    nextByteOrError('"', head)
    nextTokenOrError(':', head)
    x
  }

  /**
    * Reads a JSON key into a `Byte` value.
    *
    * @return the parsed `Byte` value
    * @throws JsonReaderException if the JSON key has an illegal format or the input ends unexpectedly
    */
  def readKeyAsByte(): Byte = {
    nextTokenOrError('"', head)
    val x = readByte(isToken = false)
    nextByteOrError('"', head)
    nextTokenOrError(':', head)
    x
  }

  /**
    * Reads a JSON key into a `Char` value.
    *
    * @return the parsed `Char` value
    * @throws JsonReaderException if the JSON key has an illegal format, the value doesn't fit in `Char`, the char is a
    *                             part of a surrogate pair, or the input ends unexpectedly
    */
  def readKeyAsChar(): Char = {
    nextTokenOrError('"', head)
    val x = parseChar(head)
    nextByteOrError('"', head)
    nextTokenOrError(':', head)
    x
  }

  /**
    * Reads a JSON key into a `Short` value.
    *
    * @return the parsed `Short` value
    * @throws JsonReaderException if the JSON key has an illegal format or the input ends unexpectedly
    */
  def readKeyAsShort(): Short = {
    nextTokenOrError('"', head)
    val x = readShort(isToken = false)
    nextByteOrError('"', head)
    nextTokenOrError(':', head)
    x
  }

  /**
    * Reads a JSON key into an `Int` value.
    *
    * @return the parsed `Int` value
    * @throws JsonReaderException if the JSON key has an illegal format or the input ends unexpectedly
    */
  def readKeyAsInt(): Int = {
    nextTokenOrError('"', head)
    val x = readInt(isToken = false)
    nextByteOrError('"', head)
    nextTokenOrError(':', head)
    x
  }

  /**
    * Reads a JSON key into a `Long` value.
    *
    * @return the parsed `Long` value
    * @throws JsonReaderException if the JSON key has an illegal format or the input ends unexpectedly
    */
  def readKeyAsLong(): Long = {
    nextTokenOrError('"', head)
    val x = readLong(isToken = false)
    nextByteOrError('"', head)
    nextTokenOrError(':', head)
    x
  }

  /**
    * Reads a JSON key into a `Float` value.
    *
    * @return the parsed `Float` value
    * @throws JsonReaderException if the JSON key has an illegal format or the input ends unexpectedly
    */
  def readKeyAsFloat(): Float = {
    nextTokenOrError('"', head)
    val x = readFloat(isToken = false)
    nextByteOrError('"', head)
    nextTokenOrError(':', head)
    x
  }

  /**
    * Reads a JSON key into a `Double` value.
    *
    * @return the parsed `Double` value
    * @throws JsonReaderException if the JSON key has an illegal format or the input ends unexpectedly
    */
  def readKeyAsDouble(): Double = {
    nextTokenOrError('"', head)
    val x = readDouble(isToken = false)
    nextByteOrError('"', head)
    nextTokenOrError(':', head)
    x
  }

  /**
    * Reads a JSON key into a `Long` value with bits of IEEE 754-2008 `Decimal64` in the binary
    * integer significand format. Rounds half to even to 16 significant digits, overflows to infinity and underflows to
    * zero. Keeps trailing zeros and the sign of zero.
    *
    * @return the bits of the parsed `Decimal64` value
    * @throws JsonReaderException if the JSON key has an illegal format or the input ends unexpectedly
    */
  def readKeyAsDecimal64(): Long = {
    nextTokenOrError('"', head)
    val x = readDecimal64(isToken = false)
    nextByteOrError('"', head)
    nextTokenOrError(':', head)
    x
  }

  /**
    * Reads a JSON key into a `BigInt` instance with the default digits limit.
    *
    * @return the parsed `BigInt` value
    * @throws JsonReaderException if the JSON key has an illegal format, the number exceeds the default digits limit, or
    *                             the input ends unexpectedly
    */
  def readKeyAsBigInt(): BigInt = readKeyAsBigInt(bigIntDigitsLimit)

  /**
    * Reads a JSON key into a `BigInt` instance with the provided digits limit.
    *
    * @param digitsLimit the exclusive limit of decimal digits
    * @return the parsed `BigInt` value
    * @throws JsonReaderException if the JSON key has an illegal format, the number exceeds the provided digits limit,
    *                             or the input ends unexpectedly
    */
  def readKeyAsBigInt(digitsLimit: Int): BigInt = {
    nextTokenOrError('"', head)
    val x = readBigInt(isToken = false, null, digitsLimit)
    nextByteOrError('"', head)
    nextTokenOrError(':', head)
    x
  }

  /**
    * Reads a JSON key into a `BigDecimal` instance with the default math context, scale limit, and digits limit.
    *
    * @return the parsed `BigDecimal` value
    * @throws JsonReaderException if the JSON key has an illegal format, the number exceeds the default limits, or the
    *                             input ends unexpectedly
    */
  def readKeyAsBigDecimal(): BigDecimal =
    readKeyAsBigDecimal(bigDecimalMathContext, bigDecimalScaleLimit, bigDecimalDigitsLimit)

  /**
    * Reads a JSON key into a Scala `BigDecimal` instance with the provided math context, scale limit, and digits limit.
    *
    * @param mc the math context for precision and rounding
    * @param scaleLimit the exclusive limit of the absolute scale
    * @param digitsLimit the exclusive limit of decimal digits in the mantissa
    * @return the parsed `BigDecimal` value
    * @throws JsonReaderException if the JSON key has an illegal format, the number exceeds the provided limits, or the
    *                             input ends unexpectedly
    */
  def readKeyAsBigDecimal(mc: MathContext, scaleLimit: Int, digitsLimit: Int): BigDecimal = {
    nextTokenOrError('"', head)
    val x = readBigDecimal(isToken = false, null, mc, scaleLimit, digitsLimit)
    nextByteOrError('"', head)
    nextTokenOrError(':', head)
    x
  }

  /**
   * Reads a JSON key into a `java.lang.Number` instance with the default math context, scale limit, and digits limit.
   *
   * @return the parsed `java.lang.Number` value
   * @throws JsonReaderException if the JSON key has an illegal format, the number exceeds the default limits, or the
   *                             input ends unexpectedly
   */
  def readKeyAsNumber(): java.lang.Number =
    readKeyAsNumber(bigDecimalMathContext, bigDecimalScaleLimit, bigDecimalDigitsLimit)

  /**
   * Reads a JSON key into a `java.lang.Number` instance with the provided math context, scale limit, and digits limit.
   *
   * @param mc the math context for precision and rounding
   * @param scaleLimit the exclusive limit of the absolute scale
   * @param digitsLimit the exclusive limit of decimal digits in the mantissa
   * @return the parsed `java.lang.Number` value
   * @throws JsonReaderException if the JSON key has an illegal format, the number exceeds the provided limits, or the
   *                             input ends unexpectedly
   */
  def readKeyAsNumber(mc: MathContext, scaleLimit: Int, digitsLimit: Int): java.lang.Number = {
    nextTokenOrError('"', head)
    val x = readNumber(isToken = false, null, mc, scaleLimit, digitsLimit)
    nextByteOrError('"', head)
    nextTokenOrError(':', head)
    x
  }

  /**
    * Reads a JSON key into a [[java.util.UUID]] instance.
    *
    * @return the parsed [[java.util.UUID]] value
    * @throws JsonReaderException if the JSON key has an illegal format or the input ends unexpectedly
    */
  def readKeyAsUUID(): UUID = {
    nextTokenOrError('"', head)
    val x = parseUUID(head)
    nextTokenOrError(':', head)
    x
  }

  /**
    * Reads a JSON number value into a `Byte` value.
    *
    * @return the parsed `Byte` value
    * @throws JsonReaderException if the number has a leading zero, the JSON value has an illegal format, the value
    *                             doesn't fit in `Byte`, or the input ends unexpectedly
    */
  def readByte(): Byte = readByte(isToken = true)

  /**
    * Reads a JSON string value into a `Char` value.
    *
    * @return the parsed `Char` value
    * @throws JsonReaderException if the JSON value has an illegal encoding, the value doesn't fit in `Char`, the char
    *                             is a part of a surrogate pair, or the input ends unexpectedly
    */
  def readChar(): Char = {
    nextTokenOrError('"', head)
    val x = parseChar(head)
    nextByteOrError('"', head)
    x
  }

  /**
    * Reads a JSON number value into a `Short` value.
    *
    * @return the parsed `Short` value
    * @throws JsonReaderException if the number has a leading zero, the JSON value has an illegal format, the value
    *                             doesn't fit in `Short`, or the input ends unexpectedly
    */
  def readShort(): Short = readShort(isToken = true)

  /**
    * Reads a JSON number value into an `Int` value.
    *
    * @return the parsed `Int` value
    * @throws JsonReaderException if the number has a leading zero, the JSON value has an illegal format, the value
    *                             doesn't fit in `Int`, or the input ends unexpectedly
    */
  def readInt(): Int = readInt(isToken = true)

  /**
    * Reads a JSON number value into a `Long` value.
    *
    * @return the parsed `Long` value
    * @throws JsonReaderException if the number has a leading zero, the JSON value has an illegal format, the value
    *                             doesn't fit in `Long`, or the input ends unexpectedly
    */
  def readLong(): Long = readLong(isToken = true)

  /**
    * Reads a JSON number value into a `Double` value.
    *
    * @return the parsed `Double` value
    * @throws JsonReaderException if the number has a leading zero, the JSON value has an illegal format, or the input
    *                             ends unexpectedly
    */
  def readDouble(): Double = readDouble(isToken = true)

  /**
    * Reads a JSON number value into a `Long` value with bits of IEEE 754-2008 `Decimal64` in the binary
    * integer significand format. Rounds half to even to 16 significant digits, overflows to infinity and underflows to
    * zero. Keeps trailing zeros and the sign of zero.
    *
    * @return the bits of the parsed `Decimal64` value
    * @throws JsonReaderException if the number has a leading zero, the JSON value has an illegal format, or the input
    *                             ends unexpectedly
    */
  def readDecimal64(): Long = readDecimal64(isToken = true)

  /**
    * Reads a JSON number value into a `Float` value.
    *
    * @return the parsed `Float` value
    * @throws JsonReaderException if the number has a leading zero, the JSON value has an illegal format, or the input
    *                             ends unexpectedly
    */
  def readFloat(): Float = readFloat(isToken = true)

  /**
    * Reads a JSON number value into a `BigInt` instance with the default digits limit. Returns `default` for a JSON
    * `null`.
    *
    * @param default the `BigInt` value to return for a JSON `null`
    * @return the parsed `BigInt` value, or `default` for a JSON `null`
    * @throws JsonReaderException if the number has a leading zero, the JSON value has an illegal format, the number
    *                             exceeds the default digits limit, the JSON value and `default` are both `null`, or the
    *                             input ends unexpectedly
    */
  def readBigInt(default: BigInt): BigInt = readBigInt(isToken = true, default, bigIntDigitsLimit)

  /**
    * Reads a JSON number value into a `BigInt` instance with the provided digits limit. Returns `default` for a JSON
    * `null`.
    *
    * @param default the `BigInt` value to return for a JSON `null`
    * @param digitsLimit the exclusive limit of decimal digits
    * @return the parsed `BigInt` value, or `default` for a JSON `null`
    * @throws JsonReaderException if the number has a leading zero, the JSON value has an illegal format, the number
    *                             exceeds the provided digits limit, the JSON value and `default` are both `null`, or
    *                             the input ends unexpectedly
    */
  def readBigInt(default: BigInt, digitsLimit: Int): BigInt = readBigInt(isToken = true, default, digitsLimit)

  /**
    * Reads a JSON number value into a `BigDecimal` instance with the default math context, scale limit, and digits
    * limit. Returns `default` for a JSON `null`.
    *
    * @param default the `BigDecimal` value to return for a JSON `null`
    * @return the parsed `BigDecimal` value, or `default` for a JSON `null`
    * @throws JsonReaderException if the number has a leading zero, the JSON value has an illegal format, the number
    *                             exceeds the default limits, the JSON value and `default` are both `null`, or the input
    *                             ends unexpectedly
    */
  def readBigDecimal(default: BigDecimal): BigDecimal =
    readBigDecimal(isToken = true, default, bigDecimalMathContext, bigDecimalScaleLimit, bigDecimalDigitsLimit)

  /**
    * Reads a JSON number value into a `BigDecimal` instance with the provided math context, scale limit, and digits
    * limit. Returns `default` for a JSON `null`.
    *
    * @param default the `BigDecimal` value to return for a JSON `null`
    * @param mc the math context for precision and rounding
    * @param scaleLimit the exclusive limit of the absolute scale
    * @param digitsLimit the exclusive limit of decimal digits in the mantissa
    * @return the parsed `BigDecimal` value, or `default` for a JSON `null`
    * @throws JsonReaderException if the number has a leading zero, the JSON value has an illegal format, the number
    *                             exceeds the provided limits, the JSON value and `default` are both `null`, or the
    *                             input ends unexpectedly
    */
  def readBigDecimal(default: BigDecimal, mc: MathContext, scaleLimit: Int, digitsLimit: Int): BigDecimal =
    readBigDecimal(isToken = true, default, mc, scaleLimit, digitsLimit)

  /**
    * Reads a JSON number value into a `java.lang.Number` instance with the default math context, scale limit, and
    * digits limit. Returns `default` for a JSON `null`.
    *
    * @param default the `java.lang.Number` value to return for a JSON `null`
    * @return the parsed `java.lang.Number` value, or `default` for a JSON `null`
    * @throws JsonReaderException if the number has a leading zero, the JSON value has an illegal format, the number
    *                             exceeds the default limits, the JSON value and `default` are both `null`, or the input
    *                             ends unexpectedly
    */
  def readNumber(default: java.lang.Number): java.lang.Number =
    readNumber(isToken = true, default, bigDecimalMathContext, bigDecimalScaleLimit, bigDecimalDigitsLimit)

  /**
    * Reads a JSON number value into a `java.lang.Number` instance with the provided math context, scale limit, and
    * digits limit. Returns `default` for a JSON `null`.
    *
    * @param default the `java.lang.Number` value to return for a JSON `null`
    * @param mc the math context for precision and rounding
    * @param scaleLimit the exclusive limit of the absolute scale
    * @param digitsLimit the exclusive limit of decimal digits in the mantissa
    * @return the parsed `java.lang.Number` value, or `default` for a JSON `null`
    * @throws JsonReaderException if the number has a leading zero, the JSON value has an illegal format, the number
    *                             exceeds the provided limits, the JSON value and `default` are both `null`, or the
    *                             input ends unexpectedly
    */
  def readNumber(default: java.lang.Number, mc: MathContext, scaleLimit: Int, digitsLimit: Int): java.lang.Number =
    readNumber(isToken = true, default, mc, scaleLimit, digitsLimit)

  /**
    * Reads a JSON string value into a `String` instance. Returns `default` for a JSON `null`.
    *
    * @param default the `String` value to return for a JSON `null`
    * @return the parsed `String` value, or `default` for a JSON `null`
    * @throws JsonReaderException if the JSON value has an illegal encoding, the JSON value and `default` are both
    *                             `null`, or the input ends unexpectedly
    */
  def readString(default: String): String =
    if (isNextToken('"', head)) parseString(head)
    else readNullOrTokenError(default, '"')

  /**
    * Reads a JSON string value, like `"PT1H30M"`, into a [[java.time.Duration]] instance. Returns `default` for a JSON
    * `null`.
    *
    * @param default the [[java.time.Duration]] value to return for a JSON `null`
    * @return the parsed [[java.time.Duration]] value, or `default` for a JSON `null`
    * @throws JsonReaderException if the JSON value has an illegal format, the JSON value and `default` are both `null`,
    *                             or the input ends unexpectedly
    */
  def readDuration(default: Duration): Duration =
    if (isNextToken('"', head)) parseDuration()
    else readNullOrTokenError(default, '"')

  /**
    * Reads a JSON string value, like `"2026-12-31T12:30:45Z"`, into a [[java.time.Instant]] instance. Returns `default`
    * for a JSON `null`.
    *
    * @param default the [[java.time.Instant]] value to return for a JSON `null`
    * @return the parsed [[java.time.Instant]] value, or `default` for a JSON `null`
    * @throws JsonReaderException if the JSON value has an illegal format, the JSON value and `default` are both `null`,
    *                             or the input ends unexpectedly
    */
  def readInstant(default: Instant): Instant =
    if (isNextToken('"', head)) parseInstant()
    else readNullOrTokenError(default, '"')

  /**
    * Reads a JSON string value, like `"2026-12-31"`, into a [[java.time.LocalDate]] instance. Returns `default` for a
    * JSON `null`.
    *
    * @param default the [[java.time.LocalDate]] value to return for a JSON `null`
    * @return the parsed [[java.time.LocalDate]] value, or `default` for a JSON `null`
    * @throws JsonReaderException if the JSON value has an illegal format, the JSON value and `default` are both `null`,
    *                             or the input ends unexpectedly
    */
  def readLocalDate(default: LocalDate): LocalDate =
    if (isNextToken('"', head)) parseLocalDate()
    else readNullOrTokenError(default, '"')

  /**
    * Reads a JSON string value, like `"2026-12-31T12:30:45"`, into a [[java.time.LocalDateTime]] instance. Returns
    * `default` for a JSON `null`.
    *
    * @param default the [[java.time.LocalDateTime]] value to return for a JSON `null`
    * @return the parsed [[java.time.LocalDateTime]] value, or `default` for a JSON `null`
    * @throws JsonReaderException if the JSON value has an illegal format, the JSON value and `default` are both `null`,
    *                             or the input ends unexpectedly
    */
  def readLocalDateTime(default: LocalDateTime): LocalDateTime =
    if (isNextToken('"', head)) parseLocalDateTime()
    else readNullOrTokenError(default, '"')

  /**
    * Reads a JSON string value, like `"12:30:45"`, into a [[java.time.LocalTime]] instance. Returns `default` for a
    * JSON `null`.
    *
    * @param default the [[java.time.LocalTime]] value to return for a JSON `null`
    * @return the parsed [[java.time.LocalTime]] value, or `default` for a JSON `null`
    * @throws JsonReaderException if the JSON value has an illegal format, the JSON value and `default` are both `null`,
    *                             or the input ends unexpectedly
    */
  def readLocalTime(default: LocalTime): LocalTime =
    if (isNextToken('"', head)) parseLocalTime()
    else readNullOrTokenError(default, '"')

  /**
    * Reads a JSON string value, like `"--12-31"`, into a [[java.time.MonthDay]] instance. Returns `default` for a JSON
    * `null`.
    *
    * @param default the [[java.time.MonthDay]] value to return for a JSON `null`
    * @return the parsed [[java.time.MonthDay]] value, or `default` for a JSON `null`
    * @throws JsonReaderException if the JSON value has an illegal format, the JSON value and `default` are both `null`,
    *                             or the input ends unexpectedly
    */
  def readMonthDay(default: MonthDay): MonthDay =
    if (isNextToken('"', head)) parseMonthDay(head)
    else readNullOrTokenError(default, '"')

  /**
    * Reads a JSON string value, like `"2026-12-31T12:30:45+02:00"`, into a [[java.time.OffsetDateTime]] instance.
    * Returns `default` for a JSON `null`.
    *
    * @param default the [[java.time.OffsetDateTime]] value to return for a JSON `null`
    * @return the parsed [[java.time.OffsetDateTime]] value, or `default` for a JSON `null`
    * @throws JsonReaderException if the JSON value has an illegal format, the JSON value and `default` are both `null`,
    *                             or the input ends unexpectedly
    */
  def readOffsetDateTime(default: OffsetDateTime): OffsetDateTime =
    if (isNextToken('"', head)) parseOffsetDateTime()
    else readNullOrTokenError(default, '"')

  /**
    * Reads a JSON string value, like `"12:30:45+02:00"`, into a [[java.time.OffsetTime]] instance. Returns `default`
    * for a JSON `null`.
    *
    * @param default the [[java.time.OffsetTime]] value to return for a JSON `null`
    * @return the parsed [[java.time.OffsetTime]] value, or `default` for a JSON `null`
    * @throws JsonReaderException if the JSON value has an illegal format, the JSON value and `default` are both `null`,
    *                             or the input ends unexpectedly
    */
  def readOffsetTime(default: OffsetTime): OffsetTime =
    if (isNextToken('"', head)) parseOffsetTime()
    else readNullOrTokenError(default, '"')

  /**
    * Reads a JSON string value, like `"P1Y2M3D"`, into a [[java.time.Period]] instance. Returns `default` for a JSON
    * `null`.
    *
    * @param default the [[java.time.Period]] value to return for a JSON `null`
    * @return the parsed [[java.time.Period]] value, or `default` for a JSON `null`
    * @throws JsonReaderException if the JSON value has an illegal format, the JSON value and `default` are both `null`,
    *                             or the input ends unexpectedly
    */
  def readPeriod(default: Period): Period =
    if (isNextToken('"', head)) parsePeriod()
    else readNullOrTokenError(default, '"')

  /**
    * Reads a JSON string value, like `"2026"`, into a [[java.time.Year]] instance. Returns `default` for a JSON `null`.
    *
    * @param default the [[java.time.Year]] value to return for a JSON `null`
    * @return the parsed [[java.time.Year]] value, or `default` for a JSON `null`
    * @throws JsonReaderException if the JSON value has an illegal format, the JSON value and `default` are both `null`,
    *                             or the input ends unexpectedly
    */
  def readYear(default: Year): Year =
    if (isNextToken('"', head)) Year.of(parseYearWithByte('"', head))
    else readNullOrTokenError(default, '"')

  /**
    * Reads a JSON string value, like `"2026-12"`, into a [[java.time.YearMonth]] instance. Returns `default` for a JSON
    * `null`.
    *
    * @param default the [[java.time.YearMonth]] value to return for a JSON `null`
    * @return the parsed [[java.time.YearMonth]] value, or `default` for a JSON `null`
    * @throws JsonReaderException if the JSON value has an illegal format, the JSON value and `default` are both `null`,
    *                             or the input ends unexpectedly
    */
  def readYearMonth(default: YearMonth): YearMonth =
    if (isNextToken('"', head)) parseYearMonth(head)
    else readNullOrTokenError(default, '"')

  /**
    * Reads a JSON string value, like `"2026-12-31T12:30:45+02:00[Europe/Kyiv]"`, into a [[java.time.ZonedDateTime]]
    * instance. Returns `default` for a JSON `null`.
    *
    * @param default the [[java.time.ZonedDateTime]] value to return for a JSON `null`
    * @return the parsed [[java.time.ZonedDateTime]] value, or `default` for a JSON `null`
    * @throws JsonReaderException if the JSON value has an illegal format, the JSON value and `default` are both `null`,
    *                             or the input ends unexpectedly
    */
  def readZonedDateTime(default: ZonedDateTime): ZonedDateTime =
    if (isNextToken('"', head)) parseZonedDateTime()
    else readNullOrTokenError(default, '"')

  /**
    * Reads a JSON string value, like `"Europe/Kyiv"`, into a [[java.time.ZoneId]] instance. Returns `default` for a
    * JSON `null`.
    *
    * @param default the [[java.time.ZoneId]] value to return for a JSON `null`
    * @return the parsed [[java.time.ZoneId]] value, or `default` for a JSON `null`
    * @throws JsonReaderException if the JSON value has an illegal format, the JSON value and `default` are both `null`,
    *                             or the input ends unexpectedly
    */
  def readZoneId(default: ZoneId): ZoneId =
    if (isNextToken('"', head)) parseZoneId()
    else readNullOrTokenError(default, '"')

  /**
    * Reads a JSON string value, like `"+02:00"`, into a [[java.time.ZoneOffset]] instance. Returns `default` for a JSON
    * `null`.
    *
    * @param default the [[java.time.ZoneOffset]] value to return for a JSON `null`
    * @return the parsed [[java.time.ZoneOffset]] value, or `default` for a JSON `null`
    * @throws JsonReaderException if the JSON value has an illegal format, the JSON value and `default` are both `null`,
    *                             or the input ends unexpectedly
    */
  def readZoneOffset(default: ZoneOffset): ZoneOffset =
    if (isNextToken('"', head)) parseZoneOffset()
    else readNullOrTokenError(default, '"')

  /**
    * Reads a JSON string value into a [[java.util.UUID]] instance. Returns `default` for a JSON `null`.
    *
    * @param default the [[java.util.UUID]] value to return for a JSON `null`
    * @return the parsed [[java.util.UUID]] value, or `default` for a JSON `null`
    * @throws JsonReaderException if the JSON value has an illegal format, the JSON value and `default` are both `null`,
    *                             or the input ends unexpectedly
    */
  def readUUID(default: UUID): UUID =
    if (isNextToken('"', head)) parseUUID(head)
    else readNullOrTokenError(default, '"')

  /**
    * Reads a JSON string value encoded with the base-16 format into an `Array[Byte]` instance. Returns `default` for a
    * JSON `null`.
    *
    * @param default the `Array[Byte]` value to return for a JSON `null`
    * @return the parsed `Array[Byte]` value, or `default` for a JSON `null`
    * @throws JsonReaderException if the JSON value has an illegal format, the JSON value and `default` are both `null`,
    *                             or the input ends unexpectedly
    */
  def readBase16AsBytes(default: Array[Byte]): Array[Byte] =
    if (isNextToken('"', head)) parseBase16()
    else readNullOrTokenError(default, '"')

  /**
    * Reads a JSON string value encoded with the base-64 format into an `Array[Byte]` instance. Returns `default` for a
    * JSON `null`.
    *
    * @param default the `Array[Byte]` value to return for a JSON `null`
    * @return the parsed `Array[Byte]` value, or `default` for a JSON `null`
    * @throws JsonReaderException if the JSON value has an illegal format, the JSON value and `default` are both `null`,
    *                             or the input ends unexpectedly
    */
  def readBase64AsBytes(default: Array[Byte]): Array[Byte] =
    if (isNextToken('"', head)) parseBase64(base64Bytes, isUrl = false)
    else readNullOrTokenError(default, '"')

  /**
    * Reads a JSON string value encoded with the base-64 format for URLs into an `Array[Byte]` instance. Returns
    * `default` for a JSON `null`.
    *
    * @param default the `Array[Byte]` value to return for a JSON `null`
    * @return the parsed `Array[Byte]` value, or `default` for a JSON `null`
    * @throws JsonReaderException if the JSON value has an illegal format, the JSON value and `default` are both `null`,
    *                             or the input ends unexpectedly
    */
  def readBase64UrlAsBytes(default: Array[Byte]): Array[Byte] =
    if (isNextToken('"', head)) parseBase64(base64UrlBytes, isUrl = true)
    else readNullOrTokenError(default, '"')

  /**
    * Reads a JSON boolean value into a `Boolean` value.
    *
    * @return the parsed `Boolean` value
    * @throws JsonReaderException if the JSON value isn't `true` or `false`, or the input ends unexpectedly
    */
  def readBoolean(): Boolean = parseBoolean(isToken = true, head)

  /**
    * Reads a JSON string value into the internal char buffer and returns the length of the string.
    *
    * @return the length of the string in the internal char buffer
    * @throws JsonReaderException if the JSON value has an illegal encoding or the input ends unexpectedly
    */
  def readStringAsCharBuf(): Int = {
    nextTokenOrError('"', head)
    val pos = head
    parseString(0, Math.min(tail - pos, charBuf.length), charBuf, pos)
  }

  /**
    * Reads a JSON string value into a `Byte` value.
    *
    * @return the parsed `Byte` value
    * @throws JsonReaderException if the JSON value has an illegal format, the value doesn't fit in `Byte`, or the input
    *                             ends unexpectedly
    */
  def readStringAsByte(): Byte = {
    nextTokenOrError('"', head)
    val x = readByte(isToken = false)
    nextByteOrError('"', head)
    x
  }

  /**
    * Reads a JSON string value into a `Short` value.
    *
    * @return the parsed `Short` value
    * @throws JsonReaderException if the JSON value has an illegal format, the value doesn't fit in `Short`, or the
    *                             input ends unexpectedly
    */
  def readStringAsShort(): Short = {
    nextTokenOrError('"', head)
    val x = readShort(isToken = false)
    nextByteOrError('"', head)
    x
  }

  /**
    * Reads a JSON string value into an `Int` value.
    *
    * @return the parsed `Int` value
    * @throws JsonReaderException if the JSON value has an illegal format, the value doesn't fit in `Int`, or the input
    *                             ends unexpectedly
    */
  def readStringAsInt(): Int = {
    nextTokenOrError('"', head)
    val x = readInt(isToken = false)
    nextByteOrError('"', head)
    x
  }

  /**
    * Reads a JSON string value into a `Long` value.
    *
    * @return the parsed `Long` value
    * @throws JsonReaderException if the JSON value has an illegal format, the value doesn't fit in `Long`, or the input
    *                             ends unexpectedly
    */
  def readStringAsLong(): Long = {
    nextTokenOrError('"', head)
    val x = readLong(isToken = false)
    nextByteOrError('"', head)
    x
  }

  /**
    * Reads a JSON string value into a `Double` value.
    *
    * @return the parsed `Double` value
    * @throws JsonReaderException if the JSON value has an illegal format or the input ends unexpectedly
    */
  def readStringAsDouble(): Double = {
    nextTokenOrError('"', head)
    val x = readDouble(isToken = false)
    nextByteOrError('"', head)
    x
  }

  /**
    * Reads a JSON string value into a `Long` value with bits of IEEE 754-2008 `Decimal64` in the binary
    * integer significand format. Rounds half to even to 16 significant digits, overflows to infinity and underflows to
    * zero. Keeps trailing zeros and the sign of zero.
    *
    * @return the bits of the parsed `Decimal64` value
    * @throws JsonReaderException if the JSON value has an illegal format or the input ends unexpectedly
    */
  def readStringAsDecimal64(): Long = {
    nextTokenOrError('"', head)
    val x = readDecimal64(isToken = false)
    nextByteOrError('"', head)
    x
  }

  /**
    * Reads a JSON string value into a `Float` value.
    *
    * @return the parsed `Float` value
    * @throws JsonReaderException if the JSON value has an illegal format or the input ends unexpectedly
    */
  def readStringAsFloat(): Float = {
    nextTokenOrError('"', head)
    val x = readFloat(isToken = false)
    nextByteOrError('"', head)
    x
  }

  /**
    * Reads a JSON string value into a `BigInt` instance with the default digits limit. Returns `default` for a JSON
    * `null`.
    *
    * @param default the `BigInt` value to return for a JSON `null`
    * @return the parsed `BigInt` value, or `default` for a JSON `null`
    * @throws JsonReaderException if the JSON value has an illegal format, the number exceeds the default digits limit,
    *                             the JSON value and `default` are both `null`, or the input ends unexpectedly
    */
  def readStringAsBigInt(default: BigInt): BigInt = readStringAsBigInt(default, bigIntDigitsLimit)

  /**
    * Reads a JSON string value into a `BigInt` instance with the provided digits limit. Returns `default` for a JSON
    * `null`.
    *
    * @param default the `BigInt` value to return for a JSON `null`
    * @param digitsLimit the exclusive limit of decimal digits
    * @return the parsed `BigInt` value, or `default` for a JSON `null`
    * @throws JsonReaderException if the JSON value has an illegal format, the number exceeds the provided digits limit,
    *                             the JSON value and `default` are both `null`, or the input ends unexpectedly
    */
  def readStringAsBigInt(default: BigInt, digitsLimit: Int): BigInt =
    if (isNextToken('"', head)) {
      val x = readBigInt(isToken = false, default, digitsLimit)
      nextByteOrError('"', head)
      x
    } else readNullOrTokenError(default, '"')

  /**
    * Reads a JSON string value into a `BigDecimal` instance with the default math context, scale limit, and digits
    * limit. Returns `default` for a JSON `null`.
    *
    * @param default the `BigDecimal` value to return for a JSON `null`
    * @return the parsed `BigDecimal` value, or `default` for a JSON `null`
    * @throws JsonReaderException if the JSON value has an illegal format, the number exceeds the default limits, the
    *                             JSON value and `default` are both `null`, or the input ends unexpectedly
    */
  def readStringAsBigDecimal(default: BigDecimal): BigDecimal =
    readStringAsBigDecimal(default, bigDecimalMathContext, bigDecimalScaleLimit, bigDecimalDigitsLimit)

  /**
    * Reads a JSON string value into a `BigDecimal` instance with the provided math context, scale limit, and digits
    * limit. Returns `default` for a JSON `null`.
    *
    * @param default the `BigDecimal` value to return for a JSON `null`
    * @param mc the math context for precision and rounding
    * @param scaleLimit the exclusive limit of the absolute scale
    * @param digitsLimit the exclusive limit of decimal digits in the mantissa
    * @return the parsed `BigDecimal` value, or `default` for a JSON `null`
    * @throws JsonReaderException if the JSON value has an illegal format, the number exceeds the provided limits, the
    *                             JSON value and `default` are both `null`, or the input ends unexpectedly
    */
  def readStringAsBigDecimal(default: BigDecimal, mc: MathContext, scaleLimit: Int, digitsLimit: Int): BigDecimal =
    if (isNextToken('"', head)) {
      val x = readBigDecimal(isToken = false, default, mc, scaleLimit, digitsLimit)
      nextByteOrError('"', head)
      x
    } else readNullOrTokenError(default, '"')

  /**
    * Reads a JSON string value into a `java.lang.Number` instance with the default math context, scale limit, and
    * digits limit. Returns `default` for a JSON `null`.
    *
    * @param default the `java.lang.Number` value to return for a JSON `null`
    * @return the parsed `java.lang.Number` value, or `default` for a JSON `null`
    * @throws JsonReaderException if the JSON value has an illegal format, the number exceeds the default limits, the
    *                             JSON value and `default` are both `null`, or the input ends unexpectedly
    */
  def readStringAsNumber(default: java.lang.Number): java.lang.Number =
    readStringAsNumber(default, bigDecimalMathContext, bigDecimalScaleLimit, bigDecimalDigitsLimit)

  /**
    * Reads a JSON string value into a `java.lang.Number` instance with the provided math context, scale limit, and
    * digits limit. Returns `default` for a JSON `null`.
    *
    * @param default the `java.lang.Number` value to return for a JSON `null`
    * @param mc the math context for precision and rounding
    * @param scaleLimit the exclusive limit of the absolute scale
    * @param digitsLimit the exclusive limit of decimal digits in the mantissa
    * @return the parsed `java.lang.Number` value, or `default` for a JSON `null`
    * @throws JsonReaderException if the JSON value has an illegal format, the number exceeds the provided limits, the
    *                             JSON value and `default` are both `null`, or the input ends unexpectedly
    */
  def readStringAsNumber(default: java.lang.Number, mc: MathContext, scaleLimit: Int, digitsLimit: Int): java.lang.Number =
    if (isNextToken('"', head)) {
      val x = readNumber(isToken = false, default, mc, scaleLimit, digitsLimit)
      nextByteOrError('"', head)
      x
    } else readNullOrTokenError(default, '"')

  /**
    * Reads a JSON string value into a `Boolean` value.
    *
    * @return the parsed `Boolean` value
    * @throws JsonReaderException if the JSON value has an illegal format or the input ends unexpectedly
    */
  def readStringAsBoolean(): Boolean = {
    nextTokenOrError('"', head)
    val x = parseBoolean(isToken = false, head)
    nextByteOrError('"', head)
    x
  }

  /**
    * Reads a raw JSON value into an `Array[Byte]` instance without parsing and validation. The returned bytes can have
    * an illegal format or encoding, see `skip()`, so check them before passing to other systems if the input
    * is untrusted.
    *
    * @return the raw bytes of the JSON value
    * @throws JsonReaderException if the value starts with an illegal character or the input ends unexpectedly
    */
  def readRawValAsBytes(): Array[Byte] = {
    var from = head
    val oldMark = mark
    val newMark =
      if (oldMark < 0) from
      else oldMark
    mark = newMark
    skip()
    if (mark == 0) from -= newMark
    if (mark > oldMark) mark = oldMark
    val len = head - from
    val x = new Array[Byte](len)
    System.arraycopy(buf, from, x, 0, len)
    x
  }

  /**
   * Reads unquoted bytes, like `PT1H30M`, into a [[java.time.Duration]] instance.
   *
   * @return the parsed [[java.time.Duration]] value
   * @throws JsonReaderException if the bytes have an illegal format or the input ends unexpectedly
   */
  def readBytesAsDuration(): Duration = {
    var b = nextByte(head)
    var s = 0L
    if (b == '-') {
      b = nextByte(head)
      s = ~s
    }
    if (b != 'P') durationOrPeriodStartError(s.toInt)
    b = nextByte(head)
    var state = -1
    if (b == 'T') {
      b = nextByte(head)
      state = 0
    }
    var seconds = 0L
    var nano = 0
    while ({
      var sx = s
      if (b == '-') {
        b = nextByte(head)
        sx = ~sx
      }
      if (b < '0' || b > '9') durationOrPeriodDigitError2(s.toInt, sx.toInt, state)
      var x = ('0' - b).toLong
      var pos = head
      var buf = this.buf
      while ((pos < tail || {
        pos = loadMore(pos)
        buf = this.buf
        pos < tail
      }) && {
        b = buf(pos)
        b >= '0' && b <= '9'
      }) {
        if (x < -922337203685477580L || {
          x = x * 10 + ('0' - b)
          x > 0
        }) durationError(pos)
        pos += 1
      }
      if (b == 'D' && state < 0) {
        if (x < -106751991167300L) durationError(pos) // -106751991167300L == Long.MinValue / 86400
        seconds = (sx - (x ^ sx)) * 86400
        state = 0
      } else if (b == 'H' && state == 0) {
        if (x < -2562047788015215L) durationError(pos) // -2562047788015215L == Long.MinValue / 3600
        seconds = sumSeconds((sx - (x ^ sx)) * 3600, seconds, pos)
        state = 1
      } else if (b == 'M' && (state | 1) == 1) {
        if (x < -153722867280912930L) durationError(pos) // -153722867280912930L == Long.MinValue / 60
        seconds = sumSeconds((sx - (x ^ sx)) * 60, seconds, pos)
        state = 2
      } else if ((b == 'S' || b == '.') && state >= 0) {
        if ((x | sx) == -9223372036854775808L) durationError(pos)
        seconds = sumSeconds(sx - (x ^ sx), seconds, pos)
        state = 3
        if (b == '.') {
          pos += 1
          var nanoDigitWeight = 100000000
          var bs = 0
          if (pos + 9 < tail && {
            bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
            ((bs + 0x767676 | bs) & 0x808080) == 0
          } && {
            nano = ((bs * 2561 & 0xFF00FF) * 6553601 >> 16) * 1000000
            pos += 3
            bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
            nanoDigitWeight = 100000
            ((bs + 0x767676 | bs) & 0x808080) == 0
          } && {
            nano += ((bs * 2561 & 0xFF00FF) * 6553601 >> 16) * 1000
            pos += 3
            bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
            nanoDigitWeight = 100
            ((bs + 0x767676 | bs) & 0x808080) == 0
          }) {
            nano += (bs * 2561 & 0xFF00FF) * 6553601 >> 16
            pos += 3
            b = (bs >> 24).toByte
            nanoDigitWeight = 0
          } else {
            while ({
              if (pos >= tail) {
                pos = loadMoreOrError(pos)
                buf = this.buf
              }
              b = buf(pos)
              (b >= '0' && b <= '9') && nanoDigitWeight != 0
            }) {
              nano += (b - '0') * nanoDigitWeight
              nanoDigitWeight = (nanoDigitWeight * 429496730L >> 32).toInt // divide a small positive int by 10
              pos += 1
            }
          }
          if (b != 'S') nanoError(nanoDigitWeight, 'S', pos)
          nano = ((nano ^ sx) - sx).toInt
          if (nano < 0 && seconds == -9223372036854775808L) durationError(pos) // Duration.ofSeconds overflows here
        }
      } else durationError(state, pos)
      head = pos + 1
      state != 3 && hasRemaining() && { // stop after seconds, so the next bytes are left for the caller
        b = nextByte(head)
        true
      }
    }) {
      if (state == 0) {
        if (b != 'T') tokenError('T')
        b = nextByte(head)
      }
    }
    if (nano == 0) Duration.ofSeconds(seconds)
    else Duration.ofSeconds(seconds, nano.toLong)
  }

  /**
   * Reads unquoted bytes, like `2026-12-31T12:30:45Z`, into a [[java.time.Instant]] instance.
   *
   * @return the parsed [[java.time.Instant]] value
   * @throws JsonReaderException if the bytes have an illegal format or the input ends unexpectedly
   */
  def readBytesAsInstant(): Instant = {
    val year = parseInstantYearWithDash(head)
    val monthDay = parseMonthDayWithT(year, head)
    var epochSecond = epochDay(year, monthDay.toByte.toInt, monthDay >> 24) * 86400 // 86400 == seconds per day
    var pos = head
    var buf = this.buf
    var secondOfDay = 0L
    var b: Byte = 0
    if (pos + 8 < tail && {
      secondOfDay = ByteArrayAccess.getLong(buf, pos) - 0x30303A30303A3030L
      ((secondOfDay + 0x767A00767A00767DL | secondOfDay) & 0x8080FF8080FF8080L) == 0 && { // Based on the fast parsing of numbers by 8-byte words: https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130
        secondOfDay *= 2561 // Based on the fast time string to seconds conversion: https://johnnylee-sde.github.io/Fast-time-string-to-seconds/
        secondOfDay = ((secondOfDay & 0x3F00001F00L) * 1979120931962880L >>> 47) + (secondOfDay >> 56)
        secondOfDay < 86400
      }
    }) {
      b = buf(pos + 8)
      pos += 9
    } else {
      secondOfDay = parseSecondOfDay(pos)
      b = nextByte(head)
      pos = head
      buf = this.buf
    }
    epochSecond += secondOfDay
    var nano = 0
    var nanoDigitWeight = -2
    if (b == '.') {
      nanoDigitWeight = 100000000
      var bs = 0
      if (pos + 9 < tail && {
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        ((bs + 0x767676 | bs) & 0x808080) == 0
      } && {
        nano = ((bs * 2561 & 0xFF00FF) * 6553601 >> 16) * 1000000
        pos += 3
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        nanoDigitWeight = 100000
        ((bs + 0x767676 | bs) & 0x808080) == 0
      } && {
        nano += ((bs * 2561 & 0xFF00FF) * 6553601 >> 16) * 1000
        pos += 3
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        nanoDigitWeight = 100
        ((bs + 0x767676 | bs) & 0x808080) == 0
      }) {
        nano += (bs * 2561 & 0xFF00FF) * 6553601 >> 16
        pos += 4
        b = (bs >> 24).toByte
        nanoDigitWeight = 0
      } else {
        while ({
          if (pos >= tail) {
            pos = loadMoreOrError(pos)
            buf = this.buf
          }
          b = buf(pos)
          pos += 1
          (b >= '0' && b <= '9') && nanoDigitWeight != 0
        }) {
          nano += (b - '0') * nanoDigitWeight
          nanoDigitWeight = (nanoDigitWeight * 429496730L >> 32).toInt // divide a small positive int by 10
        }
      }
    }
    if (b == 'Z') head = pos
    else if (b == '-' || b == '+') {
      var offsetTotal = 0
      if (pos + 4 < tail && {
        val bs = ByteArrayAccess.getInt(buf, pos).toLong | buf(pos + 4).toLong << 32
        offsetTotal = (((bs & 0xF07000F01L) * 2561 & 0x3F00001F00L) * 1979120931962880L >>> 47).toInt // Based on the fast time string to seconds conversion: https://johnnylee-sde.github.io/Fast-time-string-to-seconds/
        (bs + 0x60A00060EL & 0xF0F0FFF0F0L) == 0x30303A3030L && // Based on the fast checking of string for digits by 8-byte words: https://github.com/simdjson/simdjson/blob/7e1893db428936e13457ba0e9a5aac0cdfb7bc15/include/simdjson/generic/numberparsing.h#L344
          (bs & 0xF0F0FFF0F0L) == 0x30303A3030L && offsetTotal <= 64800 // 64800 == 18 * 60 * 60
      } && (pos + 5 >= tail && {
        pos = loadMore(pos)
        pos + 5 >= tail
      })) head = pos + 5
      else offsetTotal = parseOffsetTotal(pos)
      if (b == '-') epochSecond += offsetTotal
      else epochSecond -= offsetTotal
    } else timeError(nanoDigitWeight, pos - 1)
    if (epochSecond < -31557014167219200L || epochSecond > 31556889864403199L) timezoneOffsetError() // out of the range from Instant.MIN to Instant.MAX because of the offset
    if (nano == 0) Instant.ofEpochSecond(epochSecond)
    else Instant.ofEpochSecond(epochSecond, nano.toLong)
  }

  /**
   * Reads unquoted bytes, like `2026-12-31T12:30:45`, into a [[java.time.LocalDateTime]] instance.
   *
   * @return the parsed [[java.time.LocalDateTime]] value
   * @throws JsonReaderException if the bytes have an illegal format or the input ends unexpectedly
   */
  def readBytesAsLocalDateTime(): LocalDateTime = {
    val year = parseYearWithByte('-', head)
    val monthDay = parseMonthDayWithT(year, head)
    var pos = head
    var buf = this.buf
    var hour, minute, second = 0
    var b: Byte = 0
    if (pos + 8 < tail && {
      var dec = ByteArrayAccess.getLong(buf, pos) - 0x30303A30303A3030L
      val m = (dec + 0x767A00767A00767DL | dec) & 0x8080FF8080FF8080L
      dec *= 2561
      hour = (dec >> 8).toByte.toInt
      minute = (dec >> 32).toByte.toInt
      m == 0 && { // Based on the fast parsing of numbers by 8-byte words: https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130
        pos += 8
        second = (dec >> 56).toInt
        hour < 24
      } || m << 16 == 0xE800000000000000L && {
        pos += 5
        hour < 24
      }
    }) b = buf(pos)
    else {
      hour = parseHourWithColon(head)
      minute = parseMinute(head)
      if (hasRemaining() && this.buf(head) == ':') {
        second = parseSecond(head + 1)
        if (hasRemaining()) b = this.buf(head)
      }
      pos = head
      buf = this.buf
    }
    var nano = 0
    if (b == '.') {
      pos += 1
      var nanoDigitWeight = 100000000
      var bs = 0
      if (pos + 9 < tail && {
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        ((bs + 0x767676 | bs) & 0x808080) == 0
      } && {
        nano = ((bs * 2561 & 0xFF00FF) * 6553601 >> 16) * 1000000
        pos += 3
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        nanoDigitWeight = 100000
        ((bs + 0x767676 | bs) & 0x808080) == 0
      } && {
        nano += ((bs * 2561 & 0xFF00FF) * 6553601 >> 16) * 1000
        pos += 3
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        nanoDigitWeight = 100
        ((bs + 0x767676 | bs) & 0x808080) == 0
      }) {
        nano += (bs * 2561 & 0xFF00FF) * 6553601 >> 16
        pos += 3
      } else {
        while ((pos < tail || {
          pos = loadMore(pos)
          buf = this.buf
          pos < tail
        }) && {
          b = buf(pos)
          (b >= '0' && b <= '9') && nanoDigitWeight != 0
        }) {
          nano += (b - '0') * nanoDigitWeight
          nanoDigitWeight = (nanoDigitWeight * 429496730L >> 32).toInt // divide a small positive int by 10
          pos += 1
        }
      }
    }
    head = pos
    LocalDateTime.of(year, monthDay.toByte.toInt, monthDay >> 24, hour, minute, second, nano)
  }

  /**
   * Reads unquoted bytes, like `2026-12-31`, into a [[java.time.LocalDate]] instance.
   *
   * @return the parsed [[java.time.LocalDate]] value
   * @throws JsonReaderException if the bytes have an illegal format or the input ends unexpectedly
   */
  def readBytesAsLocalDate(): LocalDate = {
    val year = parseYearWithByte('-', head)
    var month, day = 0
    val pos = head
    if (pos + 7 < tail && {
      val bs = ByteArrayAccess.getLong(buf, pos)
      (bs + 0x60C00060EL & 0xF0F0FFF0F0L) == 0x30302D3030L && (bs & 0xF0F0FFF0F0L) == 0x30302D3030L && { // Based on the fast checking of string for digits by 8-byte words: https://github.com/simdjson/simdjson/blob/7e1893db428936e13457ba0e9a5aac0cdfb7bc15/include/simdjson/generic/numberparsing.h#L344
        val monthDay = ((bs & 0xF03000F01L) * 2561 >> 8).toInt
        month = monthDay.toByte.toInt
        day = monthDay >> 24
        (month >= 1 && month <= 12) && day != 0 && (day <= 28 || day <= maxDayForYearMonth(year, month))
      }
    }) head = pos + 5
    else {
      month = parseMonthWithByte('-', pos)
      day = parseDay(year, month, head)
    }
    LocalDate.of(year, month, day)
  }

  /**
   * Reads unquoted bytes, like `12:30:45`, into a [[java.time.LocalTime]] instance.
   *
   * @return the parsed [[java.time.LocalTime]] value
   * @throws JsonReaderException if the bytes have an illegal format or the input ends unexpectedly
   */
  def readBytesAsLocalTime(): LocalTime = {
    var pos = head
    var buf = this.buf
    var hour, minute, second = 0
    var b: Byte = 0
    if (pos + 8 < tail && {
      var dec = ByteArrayAccess.getLong(buf, pos) - 0x30303A30303A3030L
      val m = (dec + 0x767A00767A00767DL | dec) & 0x8080FF8080FF8080L
      dec *= 2561
      hour = (dec >> 8).toByte.toInt
      minute = (dec >> 32).toByte.toInt
      m == 0 && { // Based on the fast parsing of numbers by 8-byte words: https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130
        pos += 8
        second = (dec >> 56).toInt
        hour < 24
      } || m << 16 == 0xE800000000000000L && {
        pos += 5
        hour < 24
      }
    }) b = buf(pos)
    else {
      hour = parseHourWithColon(head)
      minute = parseMinute(head)
      if (hasRemaining() && this.buf(head) == ':') {
        second = parseSecond(head + 1)
        if (hasRemaining()) b = this.buf(head)
      }
      pos = head
      buf = this.buf
    }
    var nano = 0
    if (b == '.') {
      pos += 1
      var nanoDigitWeight = 100000000
      var bs = 0
      if (pos + 9 < tail && {
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        ((bs + 0x767676 | bs) & 0x808080) == 0
      } && {
        nano = ((bs * 2561 & 0xFF00FF) * 6553601 >> 16) * 1000000
        pos += 3
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        nanoDigitWeight = 100000
        ((bs + 0x767676 | bs) & 0x808080) == 0
      } && {
        nano += ((bs * 2561 & 0xFF00FF) * 6553601 >> 16) * 1000
        pos += 3
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        nanoDigitWeight = 100
        ((bs + 0x767676 | bs) & 0x808080) == 0
      }) {
        nano += (bs * 2561 & 0xFF00FF) * 6553601 >> 16
        pos += 3
      } else {
        while ((pos < tail || {
          pos = loadMore(pos)
          buf = this.buf
          pos < tail
        }) && {
          b = buf(pos)
          (b >= '0' && b <= '9') && nanoDigitWeight != 0
        }) {
          nano += (b - '0') * nanoDigitWeight
          nanoDigitWeight = (nanoDigitWeight * 429496730L >> 32).toInt // divide a small positive int by 10
          pos += 1
        }
      }
    }
    head = pos
    LocalTime.of(hour, minute, second, nano)
  }

  /**
   * Reads unquoted bytes, like `--12-31`, into a [[java.time.MonthDay]] instance.
   *
   * @return the parsed [[java.time.MonthDay]] value
   * @throws JsonReaderException if the bytes have an illegal format or the input ends unexpectedly
   */
  @tailrec
  def readBytesAsMonthDay(): MonthDay = {
    val pos = head
    if (pos + 6 < tail) {
      val buf = this.buf
      if (buf(pos) != '-') tokenError('-', pos)
      if (buf(pos + 1) != '-') tokenError('-', pos + 1)
      val b3 = buf(pos + 2)
      val b4 = buf(pos + 3)
      val month = b3 * 10 + b4 - 528 // 528 == '0' * 11
      if (b3 < '0' || b3 > '9') digitError(pos + 2)
      if (b4 < '0' || b4 > '9') digitError(pos + 3)
      if (month < 1 || month > 12) monthError(pos + 3)
      if (buf(pos + 4) != '-') tokenError('-', pos + 4)
      val b6 = buf(pos + 5)
      val b7 = buf(pos + 6)
      val day = b6 * 10 + b7 - 528 // 528 == '0' * 11
      if (b6 < '0' || b6 > '9') digitError(pos + 5)
      if (b7 < '0' || b7 > '9') digitError(pos + 6)
      if (day == 0 || (day > 28 && day > maxDayForMonth(month))) dayError(pos + 6)
      head = pos + 7
      MonthDay.of(month, day)
    } else {
      loadMoreOrError(pos)
      readBytesAsMonthDay()
    }
  }

  /**
   * Reads unquoted bytes, like `2026-12-31T12:30:45+02:00`, into a [[java.time.OffsetDateTime]] instance.
   *
   * @return the parsed [[java.time.OffsetDateTime]] value
   * @throws JsonReaderException if the bytes have an illegal format or the input ends unexpectedly
   */
  def readBytesAsOffsetDateTime(): OffsetDateTime = {
    val year = parseYearWithByte('-', head)
    val monthDay = parseMonthDayWithT(year, head)
    var pos = head
    var buf = this.buf
    var hour, minute, second = 0
    var b: Byte = 0
    var nanoDigitWeight = -1
    if (pos + 8 < tail && {
      var dec = ByteArrayAccess.getLong(buf, pos) - 0x30303A30303A3030L
      val m = (dec + 0x767A00767A00767DL | dec) & 0x8080FF8080FF8080L
      dec *= 2561
      hour = (dec >> 8).toByte.toInt
      minute = (dec >> 32).toByte.toInt
      m == 0 && { // Based on the fast parsing of numbers by 8-byte words: https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130
        pos += 8
        second = (dec >> 56).toInt
        nanoDigitWeight = -2
        hour < 24
      } || m << 24 == 0 && m << 16 != 0 && {
        pos += 5
        hour < 24
      }
    }) {
      b = buf(pos)
      pos += 1
    } else {
      hour = parseHourWithColon(head)
      minute = parseMinute(head)
      if (hasRemaining()) {
        b = nextByte(head)
        if (b == ':') {
          nanoDigitWeight = -2
          second = parseSecond(head)
          if (hasRemaining()) b = nextByte(head)
        }
      }
      pos = head
      buf = this.buf
    }
    var nano = 0
    if (nanoDigitWeight == -2 && b == '.') {
      nanoDigitWeight = 100000000
      var bs = 0
      if (pos + 9 < tail && {
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        ((bs + 0x767676 | bs) & 0x808080) == 0
      } && {
        nano = ((bs * 2561 & 0xFF00FF) * 6553601 >> 16) * 1000000
        pos += 3
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        nanoDigitWeight = 100000
        ((bs + 0x767676 | bs) & 0x808080) == 0
      } && {
        nano += ((bs * 2561 & 0xFF00FF) * 6553601 >> 16) * 1000
        pos += 3
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        nanoDigitWeight = 100
        ((bs + 0x767676 | bs) & 0x808080) == 0
      }) {
        nano += (bs * 2561 & 0xFF00FF) * 6553601 >> 16
        pos += 4
        b = (bs >> 24).toByte
        nanoDigitWeight = 0
      } else {
        while ((pos < tail || {
          pos = loadMore(pos)
          buf = this.buf
          pos < tail
        }) && {
          b = buf(pos)
          pos += 1
          (b >= '0' && b <= '9') && nanoDigitWeight != 0
        }) {
          nano += (b - '0') * nanoDigitWeight
          nanoDigitWeight = (nanoDigitWeight * 429496730L >> 32).toInt // divide a small positive int by 10
        }
      }
    }
    val zoneOffset =
      if (b == 'Z') {
        head = pos
        ZoneOffset.UTC
      } else if (b == '-' || b == '+') {
        var offsetTotal = 0
        if (pos + 4 < tail && {
          val bs = ByteArrayAccess.getInt(buf, pos).toLong | buf(pos + 4).toLong << 32
          offsetTotal = (((bs & 0xF07000F01L) * 2561 & 0x3F00001F00L) * 1979120931962880L >>> 47).toInt // Based on the fast time string to seconds conversion: https://johnnylee-sde.github.io/Fast-time-string-to-seconds/
          (bs + 0x60A00060EL & 0xF0F0FFF0F0L) == 0x30303A3030L && // Based on the fast checking of string for digits by 8-byte words: https://github.com/simdjson/simdjson/blob/7e1893db428936e13457ba0e9a5aac0cdfb7bc15/include/simdjson/generic/numberparsing.h#L344
            (bs & 0xF0F0FFF0F0L) == 0x30303A3030L && offsetTotal <= 64800 // 64800 == 18 * 60 * 60
        } && (pos + 5 >= tail && {
          pos = loadMore(pos)
          pos + 5 >= tail
        })) head = pos + 5
        else offsetTotal = parseOffsetTotal(pos)
        toZoneOffset(b, offsetTotal)
      }
      else timeError(nanoDigitWeight, pos - 1)
    OffsetDateTime.of(year, monthDay.toByte.toInt, monthDay >> 24, hour, minute, second, nano, zoneOffset)
  }

  /**
   * Reads unquoted bytes, like `12:30:45+02:00`, into a [[java.time.OffsetTime]] instance.
   *
   * @return the parsed [[java.time.OffsetTime]] value
   * @throws JsonReaderException if the bytes have an illegal format or the input ends unexpectedly
   */
  def readBytesAsOffsetTime(): OffsetTime = {
    var pos = head
    var buf = this.buf
    var hour, minute, second = 0
    var b: Byte = 0
    var nanoDigitWeight = -1
    if (pos + 8 < tail && {
      var dec = ByteArrayAccess.getLong(buf, pos) - 0x30303A30303A3030L
      val m = (dec + 0x767A00767A00767DL | dec) & 0x8080FF8080FF8080L
      dec *= 2561
      hour = (dec >> 8).toByte.toInt
      minute = (dec >> 32).toByte.toInt
      m == 0 && { // Based on the fast parsing of numbers by 8-byte words: https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130
        pos += 8
        second = (dec >> 56).toInt
        nanoDigitWeight = -2
        hour < 24
      } || m << 24 == 0 && m << 16 != 0 && {
        pos += 5
        hour < 24
      }
    }) {
      b = buf(pos)
      pos += 1
    } else {
      hour = parseHourWithColon(head)
      minute = parseMinute(head)
      if (hasRemaining()) {
        b = nextByte(head)
        if (b == ':') {
          nanoDigitWeight = -2
          second = parseSecond(head)
          if (hasRemaining()) b = nextByte(head)
        }
      }
      pos = head
      buf = this.buf
    }
    var nano = 0
    if (nanoDigitWeight == -2 && b == '.') {
      nanoDigitWeight = 100000000
      var bs = 0
      if (pos + 9 < tail && {
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        ((bs + 0x767676 | bs) & 0x808080) == 0
      } && {
        nano = ((bs * 2561 & 0xFF00FF) * 6553601 >> 16) * 1000000
        pos += 3
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        nanoDigitWeight = 100000
        ((bs + 0x767676 | bs) & 0x808080) == 0
      } && {
        nano += ((bs * 2561 & 0xFF00FF) * 6553601 >> 16) * 1000
        pos += 3
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        nanoDigitWeight = 100
        ((bs + 0x767676 | bs) & 0x808080) == 0
      }) {
        nano += (bs * 2561 & 0xFF00FF) * 6553601 >> 16
        pos += 4
        b = (bs >> 24).toByte
        nanoDigitWeight = 0
      } else {
        while ((pos < tail || {
          pos = loadMore(pos)
          buf = this.buf
          pos < tail
        }) && {
          b = buf(pos)
          pos += 1
          (b >= '0' && b <= '9') && nanoDigitWeight != 0
        }) {
          nano += (b - '0') * nanoDigitWeight
          nanoDigitWeight = (nanoDigitWeight * 429496730L >> 32).toInt // divide a small positive int by 10
        }
      }
    }
    val zoneOffset =
      if (b == 'Z') {
        head = pos
        ZoneOffset.UTC
      } else if (b == '-' || b == '+') {
        var offsetTotal = 0
        if (pos + 4 < tail && {
          val bs = ByteArrayAccess.getInt(buf, pos).toLong | buf(pos + 4).toLong << 32
          offsetTotal = (((bs & 0xF07000F01L) * 2561 & 0x3F00001F00L) * 1979120931962880L >>> 47).toInt // Based on the fast time string to seconds conversion: https://johnnylee-sde.github.io/Fast-time-string-to-seconds/
          (bs + 0x60A00060EL & 0xF0F0FFF0F0L) == 0x30303A3030L && // Based on the fast checking of string for digits by 8-byte words: https://github.com/simdjson/simdjson/blob/7e1893db428936e13457ba0e9a5aac0cdfb7bc15/include/simdjson/generic/numberparsing.h#L344
            (bs & 0xF0F0FFF0F0L) == 0x30303A3030L && offsetTotal <= 64800 // 64800 == 18 * 60 * 60
        } && (pos + 5 >= tail && {
          pos = loadMore(pos)
          pos + 5 >= tail
        })) head = pos + 5
        else offsetTotal = parseOffsetTotal(pos)
        toZoneOffset(b, offsetTotal)
      }
      else timeError(nanoDigitWeight, pos - 1)
    OffsetTime.of(hour, minute, second, nano, zoneOffset)
  }

  /**
   * Reads unquoted bytes, like `P1Y2M3D`, into a [[java.time.Period]] instance.
   *
   * @return the parsed [[java.time.Period]] value
   * @throws JsonReaderException if the bytes have an illegal format or the input ends unexpectedly
   */
  def readBytesAsPeriod(): Period = {
    var b = nextByte(head)
    var s = 0
    if (b == '-') {
      b = nextByte(head)
      s = -1
    }
    if (b != 'P') durationOrPeriodStartError(s)
    b = nextByte(head)
    var years, months, days, state = 0
    while ({
      var sx = s
      if (b == '-') {
        b = nextByte(head)
        sx = ~sx
      }
      if (b < '0' || b > '9') durationOrPeriodDigitError2(s, sx, state)
      var x = '0' - b
      var pos = head
      var buf = this.buf
      while ((pos < tail || {
        pos = loadMore(pos)
        buf = this.buf
        pos < tail
      }) && {
        b = buf(pos)
        b >= '0' && b <= '9'
      }) {
        if (x < -214748364 || {
          x = x * 10 + ('0' - b)
          x > 0
        }) periodError(pos)
        pos += 1
      }
      x = sx - (x ^ sx)
      if ((sx | x) == -2147483648) periodError(pos)
      if (b == 'Y' && state <= 0) {
        years = x
        state = 1
      } else if (b == 'M' && state <= 1) {
        months = x
        state = 2
      } else if (b == 'W' && state <= 2) {
        if (x < -306783378 || x > 306783378) periodError(pos)
        days = x * 7
        state = 3
      } else if (b == 'D') {
        val ds = x.toLong + days
        days = ds.toInt
        state = 4
        if (ds != days) periodError(pos)
      } else periodError(state, pos)
      head = pos + 1
      state != 4 && hasRemaining() && { // stop after days, so the next bytes are left for the caller
        b = nextByte(head)
        true
      }
    }) ()
    Period.of(years, months, days)
  }

  /**
   * Reads unquoted bytes, like `2026`, into a [[java.time.Year]] instance.
   *
   * @return the parsed [[java.time.Year]] value
   * @throws JsonReaderException if the bytes have an illegal format or the input ends unexpectedly
   */
  def readBytesAsYear(): Year = Year.of(parseYear(head))

  /**
   * Reads unquoted bytes, like `2026-12`, into a [[java.time.YearMonth]] instance.
   *
   * @return the parsed [[java.time.YearMonth]] value
   * @throws JsonReaderException if the bytes have an illegal format or the input ends unexpectedly
   */
  def readBytesAsYearMonth(): YearMonth = YearMonth.of(parseYearWithByte('-', head), parseMonth(head))

  /**
   * Reads unquoted bytes, like `Europe/Kyiv`, into a [[java.time.ZoneId]] instance.
   *
   * @return the parsed [[java.time.ZoneId]] value
   * @throws JsonReaderException if the bytes have an illegal format or the input ends unexpectedly
   */
  def readBytesAsZoneId(): ZoneId = {
    var pos = head
    var buf = this.buf
    var from = pos
    val oldMark = mark
    val newMark =
      if (oldMark < 0) from
      else oldMark
    mark = newMark
    var hash, bs = 0L
    while (pos + 7 < tail || {
      bs = 0L
      var b: Byte = 0
      while (pos < tail || {
        pos = loadMore(pos)
        buf = this.buf
        pos < tail
      }) {
        b = buf(pos)
        pos += 1
        bs >>>= 8
        bs |= b.toLong << 56
        if (bs.toByte != 0) {
          hash = (hash << 5) - hash + bs
          bs = 0
        }
      }
      if (bs != 0) hash = (hash << 5) - hash + bs
      false
    }) {
      bs = ByteArrayAccess.getLong(buf, pos)
      hash = (hash << 5) - hash + bs
      pos += 8
    }
    if (mark == 0) from -= newMark
    if (mark > oldMark) mark = oldMark
    var k = zoneIdKey
    if (k eq null) {
      k = new Key
      zoneIdKey = k
    }
    k.set(((hash >> 32) ^ hash).toInt, buf, from, pos)
    val zoneId = getZoneId(k, pos + 1)
    head = pos
    zoneId
  }

  /**
   * Reads unquoted bytes, like `+02:00`, into a [[java.time.ZoneOffset]] instance.
   *
   * @return the parsed [[java.time.ZoneOffset]] value
   * @throws JsonReaderException if the bytes have an illegal format or the input ends unexpectedly
   */
  def readBytesAsZoneOffset(): ZoneOffset = {
    val b = nextByte(head)
    if (b == 'Z') ZoneOffset.UTC
    else if (b == '-' || b == '+') {
      var pos = head
      val buf = this.buf
      var offsetTotal = 0
      if (pos + 4 < tail && {
        val bs = ByteArrayAccess.getInt(buf, pos).toLong | buf(pos + 4).toLong << 32
        offsetTotal = (((bs & 0xF07000F01L) * 2561 & 0x3F00001F00L) * 1979120931962880L >>> 47).toInt // Based on the fast time string to seconds conversion: https://johnnylee-sde.github.io/Fast-time-string-to-seconds/
        (bs + 0x60A00060EL & 0xF0F0FFF0F0L) == 0x30303A3030L && // Based on the fast checking of string for digits by 8-byte words: https://github.com/simdjson/simdjson/blob/7e1893db428936e13457ba0e9a5aac0cdfb7bc15/include/simdjson/generic/numberparsing.h#L344
          (bs & 0xF0F0FFF0F0L) == 0x30303A3030L && offsetTotal <= 64800 // 64800 == 18 * 60 * 60
      } && (pos + 5 >= tail && {
        pos = loadMore(pos)
        pos + 5 >= tail
      })) head = pos + 5
      else offsetTotal = parseOffsetTotal(pos)
      toZoneOffset(b, offsetTotal)
    } else decodeError("expected '+' or '-' or 'Z'")
  }

  /**
   * Reads unquoted bytes, like `2026-12-31T12:30:45+02:00[Europe/Kyiv]`, into a [[java.time.ZonedDateTime]] instance.
   *
   * @return the parsed [[java.time.ZonedDateTime]] value
   * @throws JsonReaderException if the bytes have an illegal format or the input ends unexpectedly
   */
  def readBytesAsZonedDateTime(): ZonedDateTime = {
    val year = parseYearWithByte('-', head)
    val monthDay = parseMonthDayWithT(year, head)
    var pos = head
    var buf = this.buf
    var hour, minute, second = 0
    var b: Byte = 0
    var nanoDigitWeight = -1
    if (pos + 8 < tail && {
      var dec = ByteArrayAccess.getLong(buf, pos) - 0x30303A30303A3030L
      val m = (dec + 0x767A00767A00767DL | dec) & 0x8080FF8080FF8080L
      dec *= 2561
      hour = (dec >> 8).toByte.toInt
      minute = (dec >> 32).toByte.toInt
      m == 0 && { // Based on the fast parsing of numbers by 8-byte words: https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130
        pos += 8
        second = (dec >> 56).toInt
        nanoDigitWeight = -2
        hour < 24
      } || m << 24 == 0 && m << 16 != 0 && {
        pos += 5
        hour < 24
      }
    }) {
      b = buf(pos)
      pos += 1
    } else {
      hour = parseHourWithColon(head)
      minute = parseMinute(head)
      if (hasRemaining()) {
        b = nextByte(head)
        if (b == ':') {
          nanoDigitWeight = -2
          second = parseSecond(head)
          if (hasRemaining()) b = nextByte(head)
        }
      }
      pos = head
      buf = this.buf
    }
    var nano = 0
    if (nanoDigitWeight == -2 && b == '.') {
      nanoDigitWeight = 100000000
      var bs = 0
      if (pos + 9 < tail && {
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        ((bs + 0x767676 | bs) & 0x808080) == 0
      } && {
        nano = ((bs * 2561 & 0xFF00FF) * 6553601 >> 16) * 1000000
        pos += 3
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        nanoDigitWeight = 100000
        ((bs + 0x767676 | bs) & 0x808080) == 0
      } && {
        nano += ((bs * 2561 & 0xFF00FF) * 6553601 >> 16) * 1000
        pos += 3
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        nanoDigitWeight = 100
        ((bs + 0x767676 | bs) & 0x808080) == 0
      }) {
        nano += (bs * 2561 & 0xFF00FF) * 6553601 >> 16
        pos += 4
        b = (bs >> 24).toByte
        nanoDigitWeight = 0
      } else {
        while ((pos < tail || {
          pos = loadMore(pos)
          buf = this.buf
          pos < tail
        }) && {
          b = buf(pos)
          pos += 1
          (b >= '0' && b <= '9') && nanoDigitWeight != 0
        }) {
          nano += (b - '0') * nanoDigitWeight
          nanoDigitWeight = (nanoDigitWeight * 429496730L >> 32).toInt // divide a small positive int by 10
        }
      }
    }
    val localDateTime = LocalDateTime.of(year, monthDay.toByte.toInt, monthDay >> 24, hour, minute, second, nano)
    val zoneOffset =
      if (b == 'Z') {
        head = pos
        ZoneOffset.UTC
      } else if (b == '-' || b == '+') {
        val sb = b
        var offsetTotal = 0
        if (pos + 7 < tail && {
          val bs = ByteArrayAccess.getLong(buf, pos)
          offsetTotal = (((bs & 0xF07000F01L) * 2561 & 0x3F00001F00L) * 1979120931962880L >>> 47).toInt // Based on the fast time string to seconds conversion: https://johnnylee-sde.github.io/Fast-time-string-to-seconds/
          b = (bs >> 40).toByte
          (bs + 0x60A00060EL & 0xF0F0FFF0F0L) == 0x30303A3030L && // Based on the fast checking of string for digits by 8-byte words: https://github.com/simdjson/simdjson/blob/7e1893db428936e13457ba0e9a5aac0cdfb7bc15/include/simdjson/generic/numberparsing.h#L344
            (bs & 0xF0F0FFF0F0L) == 0x30303A3030L && b != ':' && offsetTotal <= 64800 // 64800 == 18 * 60 * 60
        }) head = pos + 5
        else offsetTotal = parseOffsetTotal(pos)
        toZoneOffset(sb, offsetTotal)
      } else timeError(nanoDigitWeight, pos - 1)
    if (!hasRemaining() || nextByte(head) != '[' && {
      rollbackToken()
      true
    }) ZonedDateTime.ofLocal(localDateTime, zoneOffset, null)
    else {
      pos = head
      buf = this.buf
      var from = pos
      val oldMark = mark
      val newMark =
        if (oldMark < 0) from
        else oldMark
      mark = newMark
      var hash, bs = 0L
      while ((pos + 7 < tail || {
        bs = 0L
        while ({
          if (pos >= tail) {
            pos = loadMoreOrError(pos)
            buf = this.buf
          }
          b = buf(pos)
          pos += 1
          b != ']'
        }) {
          bs >>>= 8
          bs |= b.toLong << 56
          if (bs.toByte != 0) {
            hash = (hash << 5) - hash + bs
            bs = 0
          }
        }
        if (bs != 0) hash = (hash << 5) - hash + bs
        false
      }) && {
        bs = ByteArrayAccess.getLong(buf, pos)
        val m = ((bs ^ 0x5D5D5D5D5D5D5D5DL) - 0x0101010101010101L) & ~bs & 0x8080808080808080L
        m == 0 || {
          val offset = java.lang.Long.numberOfTrailingZeros(m) >> 3
          pos += offset + 1
          if (offset > 0) {
            bs <<= -offset << 3
            hash = (hash << 5) - hash + bs
          }
          false
        }
      }) {
        hash = (hash << 5) - hash + bs
        pos += 8
      }
      if (mark == 0) from -= newMark
      if (mark > oldMark) mark = oldMark
      var k = zoneIdKey
      if (k eq null) {
        k = new Key
        zoneIdKey = k
      }
      k.set(((hash >> 32) ^ hash).toInt, buf, from, pos - 1)
      val zoneId = getZoneId(k, pos)
      head = pos
      if (Math.abs(year) == 999999999) checkZonedDateTimeRange(localDateTime, zoneOffset, zoneId, pos) // only boundary years can overflow
      ZonedDateTime.ofInstant(localDateTime, zoneOffset, zoneId)
    }
  }

  /**
    * Finishes reading a JSON `null` and returns `default`. Call it after parsing the `n` token.
    *
    * @param default the value to return
    * @param msg the exception message
    * @tparam A the type of the default value
    * @return `default`
    * @throws JsonReaderException if the JSON value isn't `null`, `default` is `null`, or the input ends unexpectedly
    */
  @tailrec
  def readNullOrError[@sp A](default: A, msg: String): A =
    if (default != null) {
      val pos = head
      if (pos != 0) {
        if (pos + 2 < tail) {
          val bs = ByteArrayAccess.getInt(buf, pos - 1)
          if (bs == 0x6C6C756E) {
            head = pos + 3
            default
          } else decodeError(msg, bs, pos)
        } else if (buf(pos - 1) == 'n') {
          head = loadMoreOrError(pos - 1) + 1
          readNullOrError(default, msg)
        } else decodeError(msg, pos - 1)
      } else illegalTokenOperation()
    } else decodeError(msg)

  /**
    * Finishes reading a JSON `null` and returns `default`. Call it after parsing the `n` token.
    *
    * @param default the value to return
    * @param t the expected token to report in the exception message
    * @tparam A the type of the default value
    * @return `default`
    * @throws JsonReaderException if the JSON value isn't `null`, `default` is `null`, or the input ends unexpectedly
    */
  @tailrec
  def readNullOrTokenError[@sp A](default: A, t: Byte): A =
    if (default != null) {
      val pos = head
      if (pos != 0) {
        if (pos + 2 < tail) {
          val bs = ByteArrayAccess.getInt(buf, pos - 1)
          if (bs == 0x6C6C756E) {
            head = pos + 3
            default
          } else tokenOrNullError(t, bs, pos)
        } else if (buf(pos - 1) == 'n') {
          head = loadMoreOrError(pos - 1) + 1
          readNullOrTokenError(default, t)
        } else tokenOrNullError(t)
      } else illegalTokenOperation()
    } else tokenError(t)

  /**
    * Reads and returns the next byte from the input.
    *
    * @return the next byte from the input
    * @throws JsonReaderException if the input ends unexpectedly
    */
  def nextByte(): Byte = nextByte(head)

  /**
    * Skips whitespace, then reads and returns the next byte from the input.
    *
    * @return the next token from the input
    * @throws JsonReaderException if the input ends unexpectedly
    */
  def nextToken(): Byte = nextToken(head)

  /**
    * Skips whitespace, then checks if the next token in the input matches the given one.
    *
    * @param t the token to match
    * @return `true` if the next token matches `t`, `false` otherwise
    * @throws JsonReaderException if the input ends unexpectedly
    */
  def isNextToken(t: Byte): Boolean = isNextToken(t, head)

  /**
    * Checks if the current token in the input matches the given one.
    *
    * @param t the token to match
    * @return `true` if the current token matches `t`, `false` otherwise
    * @throws java.lang.IllegalStateException if no token was parsed yet
    */
  def isCurrentToken(t: Byte): Boolean = {
    val pos = head
    if (pos == 0) illegalTokenOperation()
    buf(pos - 1) == t
  }

  /**
    * Checks if the input has more bytes to read.
    *
    * @return `true` if the input has more bytes, `false` otherwise
    */
  def hasRemaining(): Boolean = head < tail || loadMore(head) < tail

  /**
    * Rolls back the read position by one byte.
    *
    * @throws java.lang.IllegalStateException if no token was parsed yet
    */
  def rollbackToken(): Unit = {
    val pos = head
    if (pos == 0) illegalTokenOperation()
    head = pos - 1
  }

  /**
    * Calculates a hash code for the internal char buffer of the given length.
    *
    * @param len the number of chars to hash
    * @return the hash code for the chars
    */
  def charBufToHashCode(len: Int): Int = {
    val cs = charBuf
    var h, i = 0
    while (i < len) {
      h = (h << 5) + (cs(i) - h)
      i += 1
    }
    h
  }

  /**
    * Checks if the internal char buffer contains the given string.
    *
    * @param len the number of chars to compare
    * @param s the string to match
    * @return `true` if the char buffer contains `s`, `false` otherwise
    */
  def isCharBufEqualsTo(len: Int, s: String): Boolean = {
    if (s.length != len) return false
    val charBuf = this.charBuf
    var i = 0
    while (i < len) {
      if (s.charAt(i) != charBuf(i)) return false
      i += 1
    }
    true
  }

  /**
    * Skips the next JSON value without validation. It only finds the end of the value, so values with an illegal format
    * or encoding can be skipped without errors.
    *
    * @throws JsonReaderException if the value starts with an illegal character or the input ends unexpectedly
    */
  @noinline
  def skip(): Unit = {
    val b = nextToken(head)
    var pos = head
    if (b == '"') pos = skipString(pos)
    else if ((b >= '0' && b <= '9') || b == '-') pos = skipNumber(pos)
    else if (b == 'n' || b == 't') pos = skipFixedBytes(3, pos)
    else if (b == 'f') pos = skipFixedBytes(4, pos)
    else if (b == '[') pos = skipArray(0, pos)
    else if (b == '{') pos = skipObject(0, pos)
    else decodeError("expected value")
    head = pos
  }

  /**
    * Throws a [[JsonReaderException]] with the message `expected ','`.
    *
    * @throws JsonReaderException always
    */
  @noinline
  def commaError(): Nothing = decodeError("expected ','")

  /**
    * Throws a [[JsonReaderException]] with the message `expected '[' or null`.
    *
    * @throws JsonReaderException always
    */
  @noinline
  def arrayStartOrNullError(): Nothing = decodeError("expected '[' or null")

  /**
    * Throws a [[JsonReaderException]] with the message `expected ']'`.
    *
    * @throws JsonReaderException always
    */
  @noinline
  def arrayEndError(): Nothing = decodeError("expected ']'")

  /**
    * Throws a [[JsonReaderException]] with the message `expected ']' or ','`.
    *
    * @throws JsonReaderException always
    */
  @noinline
  def arrayEndOrCommaError(): Nothing = decodeError("expected ']' or ','")

  /**
    * Throws a [[JsonReaderException]] with the message `expected '{' or null`.
    *
    * @throws JsonReaderException always
    */
  @noinline
  def objectStartOrNullError(): Nothing = decodeError("expected '{' or null")

  /**
    * Throws a [[JsonReaderException]] with the message `expected '}' or ','`.
    *
    * @throws JsonReaderException always
    */
  @noinline
  def objectEndOrCommaError(): Nothing = decodeError("expected '}' or ','")

  /**
    * Throws a [[JsonReaderException]] with the given message.
    *
    * @param msg the exception message
    * @throws JsonReaderException always
    */
  @noinline
  def decodeError(msg: String): Nothing = decodeError(msg, head - 1)

  /**
   * Turns off reallocation of internal buffers to preferred sizes after reading.
   *
   * @note Use it only for a new reader that parses once, because its buffers won't be reused.
   *
   * @return this reader
   */
  private[jsoniter_scala] def withoutBufReallocation(): JsonReader = {
    maxPreferredBufSize = Int.MaxValue
    maxPreferredCharBufSize = Int.MaxValue
    this
  }

  /**
    * Reads a JSON value from the given byte array slice into an instance of type `A`.
    *
    * @param codec the JSON value codec
    * @param buf the byte array with JSON input
    * @param from the start index of the slice (inclusive)
    * @param to the end index of the slice (exclusive)
    * @param config the reader configuration
    * @tparam A the type of the value to read
    * @return the decoded value of type `A`
    * @throws JsonReaderException if the JSON value has an illegal format, non-whitespace bytes follow the JSON value
    *                             while `checkForEndOfInput` is turned on, or the input ends unexpectedly
    */
  private[jsoniter_scala] def read[@sp A](codec: JsonValueCodec[A], buf: Array[Byte], from: Int, to: Int, config: ReaderConfig): A = {
    val currBuf = this.buf
    try {
      this.buf = buf
      this.config = config
      val preferredCharBufSize = config.preferredCharBufSize
      if (maxPreferredCharBufSize < preferredCharBufSize) maxPreferredCharBufSize = preferredCharBufSize
      if (charBuf.length > config.maxCharBufSize) reallocateCharBuf(preferredCharBufSize)
      head = from
      tail = to
      totalRead = 0
      mark = -1
      val x = codec.decodeValue(this, codec.nullValue)
      if (head != to && config.checkForEndOfInput) endOfInputOrError()
      x
    } finally {
      this.buf = currBuf
      val charBufSize = Math.min(maxPreferredCharBufSize, config.maxCharBufSize)
      if (charBuf.length > charBufSize) reallocateCharBuf(charBufSize)
    }
  }

  /**
    * Reads a JSON value from the given input stream into an instance of type `A`.
    *
    * @param codec the JSON value codec
    * @param in the input stream with JSON input
    * @param config the reader configuration
    * @tparam A the type of the value to read
    * @return the decoded value of type `A`
    * @throws JsonReaderException if the JSON value has an illegal format, non-whitespace bytes follow the JSON value
    *                             while `checkForEndOfInput` is turned on, or the input ends unexpectedly
    */
  private[jsoniter_scala] def read[@sp A](codec: JsonValueCodec[A], in: InputStream, config: ReaderConfig): A =
    try {
      this.config = config
      this.in = in
      head = 0
      tail = 0
      totalRead = 0
      mark = -1
      val preferredBufSize = config.preferredBufSize
      if (maxPreferredBufSize < preferredBufSize) maxPreferredBufSize = preferredBufSize
      val bufLen = buf.length
      if (bufLen < preferredBufSize || bufLen > config.maxBufSize) reallocateBuf(preferredBufSize)
      val preferredCharBufSize = config.preferredCharBufSize
      if (maxPreferredCharBufSize < preferredCharBufSize) maxPreferredCharBufSize = preferredCharBufSize
      if (charBuf.length > config.maxCharBufSize) reallocateCharBuf(preferredCharBufSize)
      val x = codec.decodeValue(this, codec.nullValue)
      if (config.checkForEndOfInput) endOfInputOrError()
      x
    } finally {
      this.in = null
      val bufSize = Math.min(maxPreferredBufSize, config.maxBufSize)
      if (buf.length > bufSize) reallocateBuf(bufSize)
      val charBufSize = Math.min(maxPreferredCharBufSize, config.maxCharBufSize)
      if (charBuf.length > charBufSize) reallocateCharBuf(charBufSize)
    }

  /**
    * Reads a JSON value from the given byte buffer into an instance of type `A`.
    *
    * @param codec the JSON value codec
    * @param bbuf the byte buffer with JSON input
    * @param config the reader configuration
    * @tparam A the type of the value to read
    * @return the decoded value of type `A`
    * @throws JsonReaderException if the JSON value has an illegal format, non-whitespace bytes follow the JSON value
    *                             while `checkForEndOfInput` is turned on, or the input ends unexpectedly
    */
  private[jsoniter_scala] def read[@sp A](codec: JsonValueCodec[A], bbuf: ByteBuffer, config: ReaderConfig): A =
    if (bbuf.hasArray) {
      val offset = bbuf.arrayOffset
      val to = offset + bbuf.limit()
      val currBuf = this.buf
      try {
        this.buf = bbuf.array
        this.config = config
        val preferredCharBufSize = config.preferredCharBufSize
        if (maxPreferredCharBufSize < preferredCharBufSize) maxPreferredCharBufSize = preferredCharBufSize
        if (charBuf.length > config.maxCharBufSize) reallocateCharBuf(preferredCharBufSize)
        head = offset + bbuf.position()
        tail = to
        totalRead = 0
        mark = -1
        val x = codec.decodeValue(this, codec.nullValue)
        if (head != to && config.checkForEndOfInput) endOfInputOrError()
        x
      } finally {
        this.buf = currBuf
        val charBufSize = Math.min(maxPreferredCharBufSize, config.maxCharBufSize)
        if (charBuf.length > charBufSize) reallocateCharBuf(charBufSize)
        bbuf.position(head - offset)
      }
    } else {
      val position = bbuf.position()
      try {
        this.config = config
        this.bbuf = bbuf
        head = 0
        tail = 0
        totalRead = 0
        mark = -1
        val preferredBufSize = config.preferredBufSize
        if (maxPreferredBufSize < preferredBufSize) maxPreferredBufSize = preferredBufSize
        val bufLen = buf.length
        if (bufLen < preferredBufSize || bufLen > config.maxBufSize) reallocateBuf(preferredBufSize)
        val preferredCharBufSize = config.preferredCharBufSize
        if (maxPreferredCharBufSize < preferredCharBufSize) maxPreferredCharBufSize = preferredCharBufSize
        if (charBuf.length > config.maxCharBufSize) reallocateCharBuf(preferredCharBufSize)
        val x = codec.decodeValue(this, codec.nullValue)
        if (config.checkForEndOfInput) endOfInputOrError()
        x
      } finally {
        this.bbuf = null
        val bufSize = Math.min(maxPreferredBufSize, config.maxBufSize)
        if (buf.length > bufSize) reallocateBuf(bufSize)
        val charBufSize = Math.min(maxPreferredCharBufSize, config.maxCharBufSize)
        if (charBuf.length > charBufSize) reallocateCharBuf(charBufSize)
        bbuf.position(totalRead.toInt - tail + head + position)
      }
    }

  /**
    * Reads a JSON value from the given string into an instance of type `A`.
    *
    * @param codec the JSON value codec
    * @param s the string with JSON input
    * @param config the reader configuration
    * @tparam A the type of the value to read
    * @return the decoded value of type `A`
    * @throws JsonReaderException if the JSON value has an illegal format, non-whitespace bytes follow the JSON value
    *                             while `checkForEndOfInput` is turned on, or the input ends unexpectedly
    */
  private[jsoniter_scala] def read[@sp A](codec: JsonValueCodec[A], s: String, config: ReaderConfig): A = {
    val currBuf = this.buf
    try {
      this.buf = s.getBytes(UTF_8)
      this.config = config
      val preferredCharBufSize = config.preferredCharBufSize
      if (maxPreferredCharBufSize < preferredCharBufSize) maxPreferredCharBufSize = preferredCharBufSize
      if (charBuf.length > config.maxCharBufSize) reallocateCharBuf(preferredCharBufSize)
      head = 0
      val to = buf.length
      tail = to
      totalRead = 0
      mark = -1
      val x = codec.decodeValue(this, codec.nullValue)
      if (head != to && config.checkForEndOfInput) endOfInputOrError()
      x
    } finally {
      this.buf = currBuf
      val charBufSize = Math.min(maxPreferredCharBufSize, config.maxCharBufSize)
      if (charBuf.length > charBufSize) reallocateCharBuf(charBufSize)
    }
  }

  /**
    * Scans JSON values separated by whitespace from the given input stream and applies the given function to each
    * decoded value until it returns `false`.
    *
    * @param codec the JSON value codec
    * @param in the input stream with JSON input
    * @param config the reader configuration
    * @param f the function that receives each decoded value and returns `false` to stop
    * @throws JsonReaderException if a JSON value has an illegal format or the input ends unexpectedly
    */
  private[jsoniter_scala] def scanValueStream[@sp A](codec: JsonValueCodec[A], in: InputStream, config: ReaderConfig)
                                                    (f: A => Boolean): Unit =
    try {
      this.config = config
      this.in = in
      head = 0
      tail = 0
      totalRead = 0
      mark = -1
      val preferredBufSize = config.preferredBufSize
      if (maxPreferredBufSize < preferredBufSize) maxPreferredBufSize = preferredBufSize
      val bufLen = buf.length
      if (bufLen < preferredBufSize || bufLen > config.maxBufSize) reallocateBuf(preferredBufSize)
      val preferredCharBufSize = config.preferredCharBufSize
      if (maxPreferredCharBufSize < preferredCharBufSize) maxPreferredCharBufSize = preferredCharBufSize
      if (charBuf.length > config.maxCharBufSize) reallocateCharBuf(preferredCharBufSize)
      while (f(codec.decodeValue(this, codec.nullValue)) && skipWhitespaces()) ()
    } finally {
      this.in = null
      val bufSize = Math.min(maxPreferredBufSize, config.maxBufSize)
      if (buf.length > bufSize) reallocateBuf(bufSize)
      val charBufSize = Math.min(maxPreferredCharBufSize, config.maxCharBufSize)
      if (charBuf.length > charBufSize) reallocateCharBuf(charBufSize)
    }

  /**
    * Scans a JSON array from the given input stream and applies the given function to each decoded value until it
    * returns `false`.
    *
    * @param codec the JSON value codec
    * @param in the input stream with JSON input
    * @param config the reader configuration
    * @param f the function that receives each decoded value and returns `false` to stop
    * @throws JsonReaderException if the JSON array has an illegal format, non-whitespace bytes follow the JSON array
    *                             while `checkForEndOfInput` is turned on, or the input ends unexpectedly
    */
  private[jsoniter_scala] def scanArray[@sp A](codec: JsonValueCodec[A], in: InputStream, config: ReaderConfig)
                                              (f: A => Boolean): Unit =
    try {
      this.config = config
      this.in = in
      head = 0
      tail = 0
      totalRead = 0
      mark = -1
      val preferredBufSize = config.preferredBufSize
      if (maxPreferredBufSize < preferredBufSize) maxPreferredBufSize = preferredBufSize
      val bufLen = buf.length
      if (bufLen < preferredBufSize || bufLen > config.maxBufSize) reallocateBuf(preferredBufSize)
      val preferredCharBufSize = config.preferredCharBufSize
      if (maxPreferredCharBufSize < preferredCharBufSize) maxPreferredCharBufSize = preferredCharBufSize
      if (charBuf.length > config.maxCharBufSize) reallocateCharBuf(preferredCharBufSize)
      var t: Byte = 0
      if (isNextToken('[', head)) {
        if (!isNextToken(']', head)) {
          head -= 1
          while ({
            if (!f(codec.decodeValue(this, codec.nullValue))) return
            t = nextToken(head)
            t == ','
          }) ()
          if (t != ']') arrayEndOrCommaError()
        }
      } else readNullOrTokenError((), '[')
      if (config.checkForEndOfInput) endOfInputOrError()
    } finally {
      this.in = null
      val bufSize = Math.min(maxPreferredBufSize, config.maxBufSize)
      if (buf.length > bufSize) reallocateBuf(bufSize)
      val charBufSize = Math.min(maxPreferredCharBufSize, config.maxCharBufSize)
      if (charBuf.length > charBufSize) reallocateCharBuf(charBufSize)
    }

  /**
    * Skips whitespace and throws a [[JsonReaderException]] if any other bytes remain in the input.
    *
    * @throws JsonReaderException if non-whitespace bytes remain in the input
    */
  private[jsoniter_scala] def endOfInputOrError(): Unit =
    if (skipWhitespaces()) decodeError("expected end of input", head)

  /**
    * Skips whitespace in the input.
    *
    * @return `true` if non-whitespace bytes remain in the input, `false` otherwise
    */
  private[jsoniter_scala] def skipWhitespaces(): Boolean = {
    var pos = head
    var buf = this.buf
    while ((pos < tail || {
      pos = loadMore(pos)
      buf = this.buf
      pos < tail
    }) && {
      val b = buf(pos)
      b == ' ' || b == '\n' || (b | 0x4) == '\r'
    }) pos += 1
    head = pos
    pos != tail
  }

  @noinline
  private[this] def tokenOrDigitError(t: Byte, pos: Int = head - 1): Nothing = {
    var i = appendString("expected '", 0)
    i = appendChar(t.toChar, i)
    i = appendString("' or digit", i)
    decodeError(i, pos, null)
  }

  @noinline
  private[this] def tokensError(t1: Byte, t2: Byte, pos: Int = head - 1): Nothing = {
    var i = appendString("expected '", 0)
    i = appendChar(t1.toChar, i)
    i = appendString("' or '", i)
    i = appendChar(t2.toChar, i)
    i = appendChar('\'', i)
    decodeError(i, pos, null)
  }

  @noinline
  private[this] def tokenOrNullError(t: Byte, pos: Int = head - 1): Nothing = {
    var i = appendString("expected '", 0)
    i = appendChar(t.toChar, i)
    i = appendString("' or null", i)
    decodeError(i, pos, null)
  }

  @noinline
  private[this] def tokenError(t: Byte, pos: Int = head - 1): Nothing = {
    var i = appendString("expected '", 0)
    i = appendChar(t.toChar, i)
    i = appendChar('\'', i)
    decodeError(i, pos, null)
  }

  @noinline
  private[this] def decodeError(msg: String, pos: Int, cause: Throwable = null): Nothing =
    decodeError(appendString(msg, 0), pos, cause)

  @noinline
  private[this] def decodeError(from: Int, pos: Int, cause: Throwable): Nothing = {
    var i = appendString(", offset: 0x", from)
    val offset =
      if ((bbuf eq null) && (in eq null)) 0
      else totalRead - tail
    i = appendHexOffset(offset + pos, i)
    if (config.appendHexDumpToParseException) {
      i = appendString(", buf:", i)
      i = appendHexDump(pos, offset.toInt, i)
    }
    throw new JsonReaderException(new String(charBuf, 0, i), cause, config.throwReaderExceptionWithStackTrace)
  }

  @inline
  @tailrec
  private[this] def nextByte(pos: Int): Byte =
    if (pos < tail) {
      head = pos + 1
      buf(pos)
    } else nextByte(loadMoreOrError(pos))

  @inline
  @tailrec
  private[this] def nextByteOrError(t: Byte, pos: Int): Unit =
    if (pos < tail) {
      if (buf(pos) != t) tokenError(t, pos)
      head = pos + 1
    } else nextByteOrError(t, loadMoreOrError(pos))

  @tailrec
  private[this] def nextToken(pos: Int): Byte =
    if (pos < tail) {
      val b = buf(pos)
      if (b == ' ' || b == '\n' || (b | 0x4) == '\r') nextToken(pos + 1)
      else {
        head = pos + 1
        b
      }
    } else nextToken(loadMoreOrError(pos))

  @tailrec
  private[this] def nextTokenOrError(t: Byte, pos: Int): Unit =
    if (pos < tail) {
      val b = buf(pos)
      head = pos + 1
      if (b != t && ((b != ' ' && b != '\n' && (b | 0x4) != '\r') || nextToken(pos + 1) != t)) tokenError(t, head - 1)
    } else nextTokenOrError(t, loadMoreOrError(pos))

  @tailrec
  private[this] def isNextToken(t: Byte, pos: Int): Boolean =
    if (pos < tail) {
      val b = buf(pos)
      head = pos + 1
      b == t || ((b == ' ' || b == '\n' || (b | 0x4) == '\r') && nextToken(pos + 1) == t)
    } else isNextToken(t, loadMoreOrError(pos))

  @noinline
  private[this] def isExpectedNonEscapedAsciiKey(s: String, len: Int, pos: Int): Boolean = {
    val buf = this.buf
    if (buf(pos + len) != '"') return false
    if (StringAccess.ENABLED) {
      val bs = StringAccess.value(s)
      if (bs.length == len) return isEqualBytes(bs, len, pos, buf)
    }
    var i = 0
    while (i < len) { // non-ASCII bytes are negative, so they never match
      if (buf(pos + i) != s.charAt(i)) return false
      i += 1
    }
    true
  }

  private[this] def isEqualBytes(bs: Array[Byte], len: Int, pos: Int, buf: Array[Byte]): Boolean =
    if (len > 7) {
      val lim = len - 8
      var i = 0
      while (i < lim) {
        if (ByteArrayAccess.getLong(buf, pos + i) != ByteArrayAccess.getLong(bs, i)) return false
        i += 8
      }
      ByteArrayAccess.getLong(buf, pos + lim) == ByteArrayAccess.getLong(bs, lim) // can overlap with the previous one
    } else if (len > 3) {
      val lim = len - 4
      ByteArrayAccess.getInt(buf, pos) == ByteArrayAccess.getInt(bs, 0) &&
        ByteArrayAccess.getInt(buf, pos + lim) == ByteArrayAccess.getInt(bs, lim)
    } else {
      var i = 0
      while (i < len) {
        if (buf(pos + i) != bs(i)) return false
        i += 1
      }
      true
    }

  @noinline
  private[this] def illegalTokenOperation(): Nothing =
    throw new IllegalStateException("expected preceding call of 'nextToken()' or 'isNextToken()'")

  @noinline
  private[this] def missingSetMarkOperation(): Nothing =
    throw new IllegalStateException("expected preceding call of 'setMark()'")

  @tailrec
  private[this] def parseInstantYearWithDash(pos: Int): Int =
    if (pos + 4 < tail) {
      val buf = this.buf
      var year = ByteArrayAccess.getInt(buf, pos) - 0x30303030
      if (((year + 0x76767676 | year) & 0x80808080) == 0 && buf(pos + 4) == '-') { // Based on the fast parsing of numbers by 8-byte words: https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130
        year = (year * 2561 >> 8 & 0xFF00FF) * 6553601 >> 16
        head = pos + 5
        year
      } else parseNon4DigitYearWithByte('-', 10, year, pos)
    } else parseInstantYearWithDash(loadMoreOrError(pos))

  @tailrec
  private[this] def parseYearWithByte(t: Byte, pos: Int): Int =
    if (pos + 4 < tail) {
      val buf = this.buf
      var year = ByteArrayAccess.getInt(buf, pos) - 0x30303030
      if (((year + 0x76767676 | year) & 0x80808080) == 0 && buf(pos + 4) == t) { // Based on the fast parsing of numbers by 8-byte words: https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130
        year = (year * 2561 >> 8 & 0xFF00FF) * 6553601 >> 16
        head = pos + 5
        year
      } else parseNon4DigitYearWithByte(t, 9, year, pos)
    } else parseYearWithByte(t, loadMoreOrError(pos))

  @tailrec
  private[this] def parseYear(pos: Int): Int =
    if (pos + 3 < tail) {
      val buf = this.buf
      var year = ByteArrayAccess.getInt(buf, pos) - 0x30303030
      if (((year + 0x76767676 | year) & 0x80808080) == 0) { // Based on the fast parsing of numbers by 8-byte words: https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130
        year = (year * 2561 >> 8 & 0xFF00FF) * 6553601 >> 16
        head = pos + 4
        year
      } else parseNon4DigitYear(year, pos)
    } else parseYear(loadMoreOrError(pos))

  @noinline
  private[this] def parseNon4DigitYearWithByte(t: Byte, maxDigits: Int, y: Int, p: Int): Int = {
    val b1 = (y + 0x30).toByte
    if (b1 != '-' && b1 != '+') fourDigitYearWithByteError(t, p, y)
    var pos = p + 1
    var buf = this.buf
    var year = ByteArrayAccess.getInt(buf, pos) - 0x30303030
    val m = (year + 0x76767676 | year) & 0x80808080 // Based on the fast parsing of numbers by 8-byte words: https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130
    if (m != 0) digitError((java.lang.Integer.numberOfTrailingZeros(m) >> 3) + pos)
    year = (year * 2561 >> 8 & 0xFF00FF) * 6553601 >> 16
    pos += 4
    var yearDigits = 4
    var b: Byte = 0
    while ({
      if (pos >= tail) {
        pos = loadMoreOrError(pos)
        buf = this.buf
      }
      b = buf(pos)
      (b >= '0' && b <= '9') && yearDigits < maxDigits
    }) {
      year =
        if (year > 100000000) 2147483647
        else year * 10 + (b - '0')
      yearDigits += 1
      pos += 1
    }
    head = pos + 1
    if (b1 == '-' && year == 0 || yearDigits == 10 && year > 1000000000) yearError(pos - 1)
    if (b != t) yearError(t, maxDigits, pos, b1, yearDigits)
    if (b1 == '-') year = -year
    if (year >= 0 && year < 10000) digitError(pos)
    year
  }

  @noinline
  private[this] def parseNon4DigitYear(y: Int, p: Int): Int = {
    val b1 = (y + 0x30).toByte
    if (b1 != '-' && b1 != '+') fourDigitYearError(p, y)
    var pos = p + 1
    while (pos + 3 >= tail) pos = loadMoreOrError(pos)
    var buf = this.buf
    var year = ByteArrayAccess.getInt(buf, pos) - 0x30303030
    val m = (year + 0x76767676 | year) & 0x80808080 // Based on the fast parsing of numbers by 8-byte words: https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130
    if (m != 0) digitError((java.lang.Integer.numberOfTrailingZeros(m) >> 3) + pos)
    year = (year * 2561 >> 8 & 0xFF00FF) * 6553601 >> 16
    pos += 4
    var yearDigits = 4
    var b: Byte = 0
    while ((pos < tail || {
      pos = loadMore(pos)
      buf = this.buf
      pos < tail
    }) && {
      b = buf(pos)
      b >= '0' && b <= '9' && yearDigits < 9
    }) {
      year =
        if (year > 100000000) 2147483647
        else year * 10 + (b - '0')
      yearDigits += 1
      pos += 1
    }
    head = pos
    if (b1 == '-' && year == 0 || yearDigits == 10 && year > 1000000000) yearError(pos - 1)
    if (b1 == '-') year = -year
    if (year >= 0 && year < 10000) digitError(pos)
    year
  }

  @tailrec
  private[this] def parseMonthWithByte(t: Byte, pos: Int): Int =
    if (pos + 2 < tail) {
      val buf = this.buf
      val b1 = buf(pos)
      val b2 = buf(pos + 1)
      val b3 = buf(pos + 2)
      val month = b1 * 10 + b2 - 528 // 528 == '0' * 11
      head = pos + 3
      if (b1 < '0' || b1 > '9') digitError(pos)
      if (b2 < '0' || b2 > '9') digitError(pos + 1)
      if (month < 1 || month > 12) monthError(pos + 1)
      if (b3 != t) tokenError(t, pos + 2)
      month
    } else parseMonthWithByte(t, loadMoreOrError(pos))

  @tailrec
  private[this] def parseMonth(pos: Int): Int =
    if (pos + 1 < tail) {
      val buf = this.buf
      val b1 = buf(pos)
      val b2 = buf(pos + 1)
      val month = b1 * 10 + b2 - 528 // 528 == '0' * 11
      head = pos + 2
      if (b1 < '0' || b1 > '9') digitError(pos)
      if (b2 < '0' || b2 > '9') digitError(pos + 1)
      if (month < 1 || month > 12) monthError(pos + 1)
      month
    } else parseMonth(loadMoreOrError(pos))

  @tailrec
  private[this] def parseDayWithByte(year: Int, month: Int, t: Byte, pos: Int): Int =
    if (pos + 2 < tail) {
      val buf = this.buf
      val b1 = buf(pos)
      val b2 = buf(pos + 1)
      val b3 = buf(pos + 2)
      val day = b1 * 10 + b2 - 528 // 528 == '0' * 11
      head = pos + 3
      if (b1 < '0' || b1 > '9') digitError(pos)
      if (b2 < '0' || b2 > '9') digitError(pos + 1)
      if (day == 0 || (day > 28 && day > maxDayForYearMonth(year, month))) dayError(pos + 1)
      if (b3 != t) tokenError(t, pos + 2)
      day
    } else parseDayWithByte(year, month, t, loadMoreOrError(pos))

  @tailrec
  private[this] def parseDay(year: Int, month: Int, pos: Int): Int =
    if (pos + 1 < tail) {
      val buf = this.buf
      val b1 = buf(pos)
      val b2 = buf(pos + 1)
      val day = b1 * 10 + b2 - 528 // 528 == '0' * 11
      head = pos + 2
      if (b1 < '0' || b1 > '9') digitError(pos)
      if (b2 < '0' || b2 > '9') digitError(pos + 1)
      if (day == 0 || (day > 28 && day > maxDayForYearMonth(year, month))) dayError(pos + 1)
      day
    } else parseDay(year, month, loadMoreOrError(pos))

  @tailrec
  private[this] def parseHourWithColon(pos: Int): Int =
    if (pos + 2 < tail) {
      val buf = this.buf
      val b1 = buf(pos)
      val b2 = buf(pos + 1)
      val b3 = buf(pos + 2)
      val hour = b1 * 10 + b2 - 528 // 528 == '0' * 11
      head = pos + 3
      if (b1 < '0' || b1 > '9') digitError(pos)
      if (b2 < '0' || b2 > '9') digitError(pos + 1)
      if (hour > 23) hourError(pos + 1)
      if (b3 != ':') tokenError(':', pos + 2)
      hour
    } else parseHourWithColon(loadMoreOrError(pos))

  @tailrec
  private[this] def parseMinuteWithColon(pos: Int): Int =
    if (pos + 2 < tail) {
      val buf = this.buf
      val b1 = buf(pos)
      val b2 = buf(pos + 1)
      val b3 = buf(pos + 2)
      head = pos + 3
      if (b1 < '0' || b1 > '9') digitError(pos)
      if (b2 < '0' || b2 > '9') digitError(pos + 1)
      if (b1 > '5') minuteError(pos + 1)
      if (b3 != ':') tokenError(':', pos + 2)
      b1 * 10 + b2 - 528 // 528 == '0' * 11
    } else parseMinuteWithColon(loadMoreOrError(pos))

  @tailrec
  private[this] def parseMinute(pos: Int): Int =
    if (pos + 1 < tail) {
      val buf = this.buf
      val b1 = buf(pos)
      val b2 = buf(pos + 1)
      head = pos + 2
      if (b1 < '0' || b1 > '9') digitError(pos)
      if (b2 < '0' || b2 > '9') digitError(pos + 1)
      if (b1 > '5') minuteError(pos + 1)
      b1 * 10 + b2 - 528 // 528 == '0' * 11
    } else parseMinute(loadMoreOrError(pos))

  @tailrec
  private[this] def parseSecond(pos: Int): Int =
    if (pos + 1 < tail) {
      val buf = this.buf
      val b1 = buf(pos)
      val b2 = buf(pos + 1)
      head = pos + 2
      if (b1 < '0' || b1 > '9') digitError(pos)
      if (b2 < '0' || b2 > '9') digitError(pos + 1)
      if (b1 > '5') secondError(pos + 1)
      b1 * 10 + b2 - 528 // 528 == '0' * 11
    } else parseSecond(loadMoreOrError(pos))

  @noinline
  @tailrec
  private[this] def parseOffsetHour(pos: Int): Int =
    if (pos + 1 < tail) {
      val buf = this.buf
      val b1 = buf(pos)
      val b2 = buf(pos + 1)
      val offsetHour = b1 * 10 + b2 - 528 // 528 == '0' * 11
      head = pos + 2
      if (b1 < '0' || b1 > '9') digitError(pos)
      if (b2 < '0' || b2 > '9') digitError(pos + 1)
      if (offsetHour > 18) timezoneOffsetHourError(pos + 1)
      offsetHour
    } else parseOffsetHour(loadMoreOrError(pos))

  @noinline
  @tailrec
  private[this] def parseOffsetMinute(pos: Int): Int =
    if (pos + 1 < tail) {
      val buf = this.buf
      val b1 = buf(pos)
      val b2 = buf(pos + 1)
      head = pos + 2
      if (b1 == '0' && b2 == '0') 0
      else {
        if (b1 < '0' || b1 > '9') digitError(pos)
        if (b2 < '0' || b2 > '9') digitError(pos + 1)
        if (b1 > '5') timezoneOffsetMinuteError(pos + 1)
        b1 * 10 + b2 - 528 // 528 == '0' * 11
      }
    } else parseOffsetMinute(loadMoreOrError(pos))

  @tailrec
  private[this] def parseOffsetSecond(pos: Int): Int =
    if (pos + 1 < tail) {
      val buf = this.buf
      val b1 = buf(pos)
      val b2 = buf(pos + 1)
      head = pos + 2
      if (b1 < '0' || b1 > '9') digitError(pos)
      if (b2 < '0' || b2 > '9') digitError(pos + 1)
      if (b1 > '5') timezoneOffsetSecondError(pos + 1)
      b1 * 10 + b2 - 528 // 528 == '0' * 11
    } else parseOffsetSecond(loadMoreOrError(pos))

  @tailrec
  private[this] def parseOffsetSecondWithDoubleQuotes(pos: Int): Int =
    if (pos + 2 < tail) {
      val buf = this.buf
      val b1 = buf(pos)
      val b2 = buf(pos + 1)
      val b3 = buf(pos + 2)
      head = pos + 3
      if (b1 < '0' || b1 > '9') digitError(pos)
      if (b2 < '0' || b2 > '9') digitError(pos + 1)
      if (b1 > '5') timezoneOffsetSecondError(pos + 1)
      if (b3 != '"') tokenError('"', pos + 2)
      b1 * 10 + b2 - 528 // 528 == '0' * 11
    } else parseOffsetSecondWithDoubleQuotes(loadMoreOrError(pos))

  private[this] def parseZoneId(): ZoneId = {
    var pos = head
    var buf = this.buf
    var from = pos
    val oldMark = mark
    val newMark =
      if (oldMark < 0) from
      else oldMark
    mark = newMark
    var hash, bs = 0L
    while ((pos + 7 < tail || {
      bs = 0L
      var b: Byte = 0
      while ({
        if (pos >= tail) {
          pos = loadMoreOrError(pos)
          buf = this.buf
        }
        b = buf(pos)
        pos += 1
        b != '"'
      }) {
        bs >>>= 8
        bs |= b.toLong << 56
        if (bs.toByte != 0) {
          hash = (hash << 5) - hash + bs
          bs = 0
        }
      }
      if (bs != 0) hash = (hash << 5) - hash + bs
      false
    }) && {
      bs = ByteArrayAccess.getLong(buf, pos)
      val m = ((bs ^ 0x2222222222222222L) - 0x0101010101010101L) & ~bs & 0x8080808080808080L
      m == 0 || {
        val offset = java.lang.Long.numberOfTrailingZeros(m) >> 3
        pos += offset + 1
        if (offset > 0) {
          bs <<= -offset << 3
          hash = (hash << 5) - hash + bs
        }
        false
      }
    }) {
      hash = (hash << 5) - hash + bs
      pos += 8
    }
    if (mark == 0) from -= newMark
    if (mark > oldMark) mark = oldMark
    var k = zoneIdKey
    if (k eq null) {
      k = new Key
      zoneIdKey = k
    }
    k.set(((hash >> 32) ^ hash).toInt, buf, from, pos - 1)
    val zoneId = getZoneId(k, pos)
    head = pos
    zoneId
  }

  private[this] def appendChar(ch: Char, i: Int): Int = {
    ensureCharBufCapacity(i + 1)
    charBuf(i) = ch
    i + 1
  }

  private[this] def appendChars(cs: Array[Char], i: Int): Int = {
    val len = cs.length
    val required = i + len
    ensureCharBufCapacity(required)
    System.arraycopy(cs, 0, charBuf, i, len)
    required
  }

  private[this] def appendString(s: String, i: Int): Int = {
    val len = s.length
    val required = i + len
    ensureCharBufCapacity(required)
    s.getChars(0, len, charBuf, i)
    required
  }

  private[this] def prependString(s: String, i: Int): Int = {
    val len = s.length
    val required = i + len
    ensureCharBufCapacity(required)
    var i1 = required - 1
    var i2 = i1 - len
    while (i2 >= 0) {
      charBuf(i1) = charBuf(i2)
      i1 -= 1
      i2 -= 1
    }
    s.getChars(0, len, charBuf, 0)
    required
  }

  @tailrec
  private[this] def parseBoolean(isToken: Boolean, pos: Int): Boolean =
    if (pos + 3 < tail) {
      val bs = ByteArrayAccess.getInt(buf, pos)
      if (bs == 0x65757274) {
        head = pos + 4
        true
      } else if (bs == 0x736C6166) {
        if (nextByte(pos + 4) != 'e') booleanError(pos + 4)
        false
      } else if (isToken && {
        val b1 = bs.toByte
        b1 == ' ' || b1 == '\n' || (b1 | 0x4) == '\r'
      }) parseBoolean(isToken, pos + 1)
      else booleanError(bs, pos)
    } else parseBoolean(isToken, loadMoreOrError(pos))

  @noinline
  private[this] def booleanError(bs: Int, pos: Int): Nothing =
    booleanError((Math.max(java.lang.Integer.numberOfTrailingZeros(bs ^ 0x65757274),
      java.lang.Integer.numberOfTrailingZeros(bs ^ 0x736C6166)) >> 3) + pos)

  @noinline
  private[this] def booleanError(pos: Int): Nothing = decodeError("illegal boolean", pos)

  /**
    * Reads a number like `readByte` without this parameter does. Is used by other modules of jsoniter-scala.
    *
    * @param isToken `true` to skip whitespace before the number and to reject leading zeros
    */
  def readByte(isToken: Boolean): Byte = {
    var b =
      if (isToken) nextToken(head)
      else nextByte(head)
    var s = 0
    if (b == '-') {
      b = nextByte(head)
      s = -1
    }
    if (b < '0' || b > '9') numberError()
    var x = b - '0'
    if (isToken && x == 0) ensureNotLeadingZero()
    else {
      var pos = head
      var buf = this.buf
      while ((pos < tail || {
        pos = loadMore(pos)
        buf = this.buf
        pos < tail
      }) && {
        b = buf(pos)
        b >= '0' && b <= '9'
      }) {
        x = x * 10 + (b - '0')
        if (x > 128) byteOverflowError(pos)
        pos += 1
      }
      head = pos
      x ^= s
      x -= s
      if (x == 128) byteOverflowError(pos - 1)
      if ((b | 0x20) == 'e' || b == '.') numberError(pos)
    }
    x.toByte
  }

  /**
    * Reads a number like `readShort` without this parameter does. Is used by other modules of jsoniter-scala.
    *
    * @param isToken `true` to skip whitespace before the number and to reject leading zeros
    */
  def readShort(isToken: Boolean): Short = {
    var b =
      if (isToken) nextToken(head)
      else nextByte(head)
    var s = 0
    if (b == '-') {
      b = nextByte(head)
      s = -1
    }
    if (b < '0' || b > '9') numberError()
    var x = b - '0'
    if (isToken && x == 0) ensureNotLeadingZero()
    else {
      var pos = head
      var buf = this.buf
      while ((pos < tail || {
        pos = loadMore(pos)
        buf = this.buf
        pos < tail
      }) && {
        b = buf(pos)
        b >= '0' && b <= '9'
      }) {
        x = x * 10 + (b - '0')
        if (x > 32768) shortOverflowError(pos)
        pos += 1
      }
      head = pos
      x ^= s
      x -= s
      if (x == 32768) shortOverflowError(pos - 1)
      if ((b | 0x20) == 'e' || b == '.') numberError(pos)
    }
    x.toShort
  }

  /**
    * Reads a number like `readInt` without this parameter does. Is used by other modules of jsoniter-scala.
    *
    * @param isToken `true` to skip whitespace before the number and to reject leading zeros
    */
  def readInt(isToken: Boolean): Int = {
    var b =
      if (isToken) nextToken(head)
      else nextByte(head)
    var s = -1
    if (b == '-') {
      b = nextByte(head)
      s = 0
    }
    if (b < '0' || b > '9') numberError()
    var x = '0' - b
    if (isToken && x == 0) ensureNotLeadingZero()
    else {
      var pos = head
      var buf = this.buf
      var dec = 0
      while ((x > -214748 && (pos + 3 < tail || {
        pos = loadMore(pos)
        buf = this.buf
        pos + 3 < tail
      }) || {
        while ((pos < tail || {
          pos = loadMore(pos)
          buf = this.buf
          pos < tail
        }) && {
          b = buf(pos)
          b >= '0' && b <= '9'
        }) {
          if (x < -214748364 || {
            x = x * 10 + ('0' - b)
            x > 0
          }) intOverflowError(pos)
          pos += 1
        }
        false
      }) && {
        dec = ByteArrayAccess.getInt(buf, pos) - 0x30303030 // Based on the fast parsing of numbers by 8-byte words: https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130
        ((dec + 0x76767676 | dec) & 0x80808080) == 0 || {
          var d = 0
          while ({
            d = dec & 0xFF
            d <= 9
          }) {
            x *= 10
            x -= d
            dec >>= 8
            pos += 1
          }
          b = (d + 0x30).toByte
          false
        }
      }) {
        dec = (dec * 2561 >> 8 & 0xFF00FF) * 6553601 >> 16
        x *= 10000
        x -= dec
        pos += 4
      }
      head = pos
      x ^= s
      x -= s
      if ((s & x) == -2147483648) intOverflowError(pos - 1)
      if ((b | 0x20) == 'e' || b == '.') numberError(pos)
    }
    x
  }

  /**
    * Reads a number like `readLong` without this parameter does. Is used by other modules of jsoniter-scala.
    *
    * @param isToken `true` to skip whitespace before the number and to reject leading zeros
    */
  def readLong(isToken: Boolean): Long = {
    var b =
      if (isToken) nextToken(head)
      else nextByte(head)
    var s = -1L
    if (b == '-') {
      b = nextByte(head)
      s = 0L
    }
    if (b < '0' || b > '9') numberError()
    var x = ('0' - b).toLong
    if (isToken && x == 0) ensureNotLeadingZero()
    else {
      var pos = head
      var buf = this.buf
      var dec = 0
      while ((x > -922337203685477L && (pos + 3 < tail || {
        pos = loadMore(pos)
        buf = this.buf
        pos + 3 < tail
      }) || {
        while ((pos < tail || {
          pos = loadMore(pos)
          buf = this.buf
          pos < tail
        }) && {
          b = buf(pos)
          b >= '0' && b <= '9'
        }) {
          if (x < -922337203685477580L || {
            x = x * 10 + ('0' - b)
            x > 0
          }) longOverflowError(pos)
          pos += 1
        }
        false
      }) && {
        dec = ByteArrayAccess.getInt(buf, pos) - 0x30303030 // Based on the fast parsing of numbers by 8-byte words: https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130
        ((dec + 0x76767676 | dec) & 0x80808080) == 0 || {
          var d = 0
          while ({
            d = dec & 0xFF
            d <= 9
          }) {
            x *= 10
            x -= d
            dec >>= 8
            pos += 1
          }
          b = (d + 0x30).toByte
          false
        }
      }) {
        dec = (dec * 2561 >> 8 & 0xFF00FF) * 6553601 >> 16
        x *= 10000
        x -= dec
        pos += 4
      }
      head = pos
      x ^= s
      x -= s
      if ((s & x) == -9223372036854775808L) longOverflowError(pos - 1)
      if ((b | 0x20) == 'e' || b == '.') numberError(pos)
    }
    x
  }

  @noinline
  private[this] def ensureNotLeadingZero(): Unit = {
    var pos = head
    if ((pos < tail || {
      pos = loadMore(pos)
      pos < tail
    }) && {
      val b = buf(pos)
      b >= '0' && b <= '9'
    }) leadingZeroError(pos - 1)
  }

  /**
    * Reads a number like `readDouble` without this parameter does. Is used by other modules of jsoniter-scala.
    *
    * @param isToken `true` to skip whitespace before the number and to reject leading zeros
    */
  def readDouble(isToken: Boolean): Double = {
    var b =
      if (isToken) nextToken(head)
      else nextByte(head)
    var isNeg = false
    if (b == '-') {
      b = nextByte(head)
      isNeg = true
    }
    if (b < '0' || b > '9') numberError()
    var pos = head
    var from = pos - 1
    var buf = this.buf
    var m10 = (b - '0').toLong
    var e10 = 0
    var digits = 1
    if (isToken && m10 == 0) {
      if ((pos < tail || { // loads the remaining bytes of the number, keeping them with the mark
        val newFrom = loadNumber(from, pos)
        pos += newFrom - from
        from = newFrom
        buf = this.buf
        pos < tail
      }) && {
        b = buf(pos)
        b >= '0' && b <= '9'
      }) leadingZeroError(pos - 1)
    } else {
      while ((pos < tail || { // loads the remaining bytes of the number, keeping them with the mark
        val newFrom = loadNumber(from, pos)
        pos += newFrom - from
        from = newFrom
        buf = this.buf
        pos < tail
      }) && {
        b = buf(pos)
        b >= '0' && b <= '9'
      }) {
        if (m10 < 922337203685477580L) {
          m10 = m10 * 10 + (b - '0')
          digits += 1
        } else e10 += 1
        pos += 1
      }
    }
    if (b == '.') {
      pos += 1
      e10 += digits
      var dec = 0
      while ((m10 < 922337203685477L && (pos + 3 < tail || { // loads the remaining bytes of the number, keeping them with the mark
        val newFrom = loadNumber(from, pos)
        pos += newFrom - from
        from = newFrom
        buf = this.buf
        pos + 3 < tail
      }) || {
        while ((pos < tail || { // loads the remaining bytes of the number, keeping them with the mark
          val newFrom = loadNumber(from, pos)
          pos += newFrom - from
          from = newFrom
          buf = this.buf
          pos < tail
        }) && {
          b = buf(pos)
          b >= '0' && b <= '9'
        }) {
          if (m10 < 922337203685477580L) {
            m10 = m10 * 10 + (b - '0')
            digits += 1
          }
          pos += 1
        }
        false
      }) && {
        dec = ByteArrayAccess.getInt(buf, pos) - 0x30303030 // Based on the fast parsing of numbers by 8-byte words: https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130
        ((dec + 0x76767676 | dec) & 0x80808080) == 0 || {
          var d = 0
          while ({
            d = dec & 0xFF
            d <= 9
          }) {
            m10 *= 10
            m10 += d
            digits += 1
            dec >>= 8
            pos += 1
          }
          b = (d + 0x30).toByte
          false
        }
      }) {
        dec = (dec * 2561 >> 8 & 0xFF00FF) * 6553601 >> 16
        m10 *= 10000
        m10 += dec
        digits += 4
        pos += 4
      }
      e10 -= digits
      if (buf(pos - 1) == '.') numberError(pos)
    }
    if ((b | 0x20) == 'e') {
      pos += 1
      if (pos + 1 >= tail) { // loads the remaining bytes of the number, keeping them with the mark
        val newFrom = loadNumber(from, pos)
        pos += newFrom - from
        from = newFrom
        buf = this.buf
      }
      if (pos >= tail) endOfInputError()
      b = buf(pos)
      var s = 0
      if (b == '-' || b == '+') {
        s = '+' - b >> 31
        pos += 1
        if (pos >= tail) endOfInputError()
        b = buf(pos)
      }
      if (b < '0' || b > '9') numberError(pos)
      var exp = (b - '0').toLong
      pos += 1
      while ((pos < tail || { // loads the remaining bytes of the number, keeping them with the mark
        val newFrom = loadNumber(from, pos)
        pos += newFrom - from
        from = newFrom
        buf = this.buf
        pos < tail
      }) && {
        b = buf(pos)
        b >= '0' && b <= '9'
      }) {
        if (exp < 10000000000L) exp = exp * 10 + (b - '0') // saturate to a greater value than any number of digits
        pos += 1
      }
      exp ^= s
      exp -= s
      val e = e10 + exp
      e10 = e.toInt
      if (e10 != e) e10 = (e >> 63).toInt ^ 0x7FFFFFFF // saturate on int overflow
    }
    head = pos
    var x: Double =
      if (e10 == 0 && m10 < 922337203685477580L) m10.toDouble
      else if (m10 <= 9007199254740992L && e10 >= -22 && e10 <= 38 - digits) {
        val pow10 = pow10Doubles
        if (e10 < 0) m10 / pow10(22 - e10)
        else if (e10 <= 22) m10 * pow10(e10 + 22)
        else {
          val slop = 16 - digits
          (m10 * pow10(slop + 22)) * pow10(e10 - slop + 22)
        }
      } else toDouble(m10, e10, from, pos)
    if (isNeg) x = -x
    x
  }

  // The same scanning as in `readDouble`, but with tracking of dropped non-zero digits for correct rounding
  private[this] def readDecimal64(isToken: Boolean): Long = {
    var b =
      if (isToken) nextToken(head)
      else nextByte(head)
    var sign = 0L
    if (b == '-') {
      b = nextByte(head)
      sign = 0x8000000000000000L
    }
    if (b < '0' || b > '9') numberError()
    var pos = head
    var from = pos - 1
    var buf = this.buf
    var m10 = (b - '0').toLong
    var e10 = 0
    var digits = 1
    var sticky = 0 // is not zero if any of dropped digits is not zero
    if (isToken && m10 == 0) {
      if ((pos < tail || { // loads the remaining bytes of the number, keeping them with the mark
        val newFrom = loadNumber(from, pos)
        pos += newFrom - from
        from = newFrom
        buf = this.buf
        pos < tail
      }) && {
        b = buf(pos)
        b >= '0' && b <= '9'
      }) leadingZeroError(pos - 1)
    } else {
      while ((pos < tail || { // loads the remaining bytes of the number, keeping them with the mark
        val newFrom = loadNumber(from, pos)
        pos += newFrom - from
        from = newFrom
        buf = this.buf
        pos < tail
      }) && {
        b = buf(pos)
        b >= '0' && b <= '9'
      }) {
        if (m10 < 922337203685477580L) {
          m10 = m10 * 10 + (b - '0')
          digits += 1
        } else {
          e10 += 1
          sticky |= b - '0'
        }
        pos += 1
      }
    }
    if (b == '.') {
      pos += 1
      e10 += digits
      var dec = 0
      while ((m10 < 922337203685477L && (pos + 3 < tail || { // loads the remaining bytes of the number, keeping them with the mark
        val newFrom = loadNumber(from, pos)
        pos += newFrom - from
        from = newFrom
        buf = this.buf
        pos + 3 < tail
      }) || {
        while ((pos < tail || { // loads the remaining bytes of the number, keeping them with the mark
          val newFrom = loadNumber(from, pos)
          pos += newFrom - from
          from = newFrom
          buf = this.buf
          pos < tail
        }) && {
          b = buf(pos)
          b >= '0' && b <= '9'
        }) {
          if (m10 < 922337203685477580L) {
            m10 = m10 * 10 + (b - '0')
            digits += 1
          } else sticky |= b - '0'
          pos += 1
        }
        false
      }) && {
        dec = ByteArrayAccess.getInt(buf, pos) - 0x30303030 // Based on the fast parsing of numbers by 8-byte words: https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130
        ((dec + 0x76767676 | dec) & 0x80808080) == 0 || {
          var d = 0
          while ({
            d = dec & 0xFF
            d <= 9
          }) {
            m10 *= 10
            m10 += d
            digits += 1
            dec >>= 8
            pos += 1
          }
          b = (d + 0x30).toByte
          false
        }
      }) {
        dec = (dec * 2561 >> 8 & 0xFF00FF) * 6553601 >> 16
        m10 *= 10000
        m10 += dec
        digits += 4
        pos += 4
      }
      e10 -= digits
      if (buf(pos - 1) == '.') numberError(pos)
    }
    if ((b | 0x20) == 'e') {
      pos += 1
      if (pos + 1 >= tail) { // loads the remaining bytes of the number, keeping them with the mark
        val newFrom = loadNumber(from, pos)
        pos += newFrom - from
        from = newFrom
        buf = this.buf
      }
      if (pos >= tail) endOfInputError()
      b = buf(pos)
      var s = 0
      if (b == '-' || b == '+') {
        s = '+' - b >> 31
        pos += 1
        if (pos >= tail) endOfInputError()
        b = buf(pos)
      }
      if (b < '0' || b > '9') numberError(pos)
      var exp = (b - '0').toLong
      pos += 1
      while ((pos < tail || { // loads the remaining bytes of the number, keeping them with the mark
        val newFrom = loadNumber(from, pos)
        pos += newFrom - from
        from = newFrom
        buf = this.buf
        pos < tail
      }) && {
        b = buf(pos)
        b >= '0' && b <= '9'
      }) {
        if (exp < 10000000000L) exp = exp * 10 + (b - '0') // saturate to a greater value than any number of digits
        pos += 1
      }
      exp ^= s
      exp -= s
      val e = e10 + exp
      e10 = e.toInt
      if (e10 != e) e10 = (e >> 63).toInt ^ 0x7FFFFFFF // saturate on int overflow
    }
    head = pos
    (if (m10 <= 9999999999999999L && e10 >= -398 && e10 <= 369) {
      val e = (e10 + 398).toLong
      if (m10 < 9007199254740992L) e << 53 | m10
      else e << 51 | m10 & 0x7FFFFFFFFFFFFL | 0x6000000000000000L
    } else roundToDecimal64(m10, e10, sticky)) | sign
  }

  // Rounds half to even once, also for results with exponents that are less than the minimal one
  @noinline
  private[this] def roundToDecimal64(m10: Long, e10: Int, sticky: Int): Long = {
    var m = m10
    var e = Math.min(e10, 1000) + 398 // limited to avoid int overflow
    var n, s = 0 // number of digits to drop and (n * Math.log(10) / Math.log(2)).toInt
    if (m > 9999999999999999L) {
      if (m <= 99999999999999999L) {
        n = 1
        s = 3
      } else if (m <= 999999999999999999L) {
        n = 2
        s = 6
      } else {
        n = 3
        s = 9
      }
      e += n
    }
    if (e < 0) { // drop more digits to get the minimal exponent
      n -= e
      e = 0
      if (n > 19) {
        m = 0L
        n = 19
      }
      s = n * 108853 >> 15
    }
    if (n > 0) {
      // Multiply by the rounded up 10^-n and add 0.5 to get a fixed-point number that has the half-up rounded quotient
      // above the lowest `64 + s` bits. The approximation error is less than 2^63 for any m < 2^63 while remainders are
      // multiples of a value that is not less than 2^63, so the fraction is less than 2^63 only for ties
      val pow10 = pow10Mantissas(343 - n) + 1L
      val hi = ByteArrayAccess.unsignedMultiplyHigh1(pow10, m) + (1L << s - 1)
      val lo = pow10 * m
      m = hi >>> s
      if ((hi << -s | lo >>> 63 | sticky) == 0L) m &= -2L // round ties to even
      if (m == 10000000000000000L) {
        m = 1000000000000000L
        e += 1
      }
    } else if (m == 0L) e = 767 // the exponent is always greater than the maximal one here and below
    else {
      n = e - 767 // number of trailing zeros to add
      if (n < 16 && m < pow10Longs(16 - n)) {
        m *= pow10Longs(n)
        e = 767
      }
    }
    if (e > 767) 0x7800000000000000L // infinity
    else if (m < 9007199254740992L) e.toLong << 53 | m
    else e.toLong << 51 | m & 0x7FFFFFFFFFFFFL | 0x6000000000000000L
  }

  // Based on the 'Moderate Path' algorithm from the awesome library of Alexander Huszagh: https://github.com/Alexhuszagh/rust-lexical
  // Here is his inspiring post: https://www.reddit.com/r/rust/comments/a6j5j1/making_rust_float_parsing_fast_and_correct
  @inline
  private[this] def toDouble(m10: Long, e10: Int, from: Int, pos: Int): Double =
    if (m10 == 0 || e10 < -343) 0.0
    else if (e10 >= 310) Double.PositiveInfinity
    else {
      var shift = java.lang.Long.numberOfLeadingZeros(m10)
      var maxError = 2L // truncation of the power of 10 and truncation of the product give less than 1 unit each
      if (m10 >= 922337203685477580L) maxError += 1L << shift // dropped digits give less than 1 unit before the shift
      var m2 = ByteArrayAccess.unsignedMultiplyHigh3(pow10Mantissas(e10 + 343), m10 << shift) // FIXME: Use Math.unsignedMultiplyHigh after dropping of JDK 17 support
      var e2 = (e10 * 108853 >> 15) - shift + 1 // (e10 * Math.log(10) / Math.log(2)).toInt - shift + 1
      shift = java.lang.Long.numberOfLeadingZeros(m2)
      m2 <<= shift
      e2 -= shift
      val truncatedBitNum = Math.max(-1074 - e2, 11)
      val savedBitNum = 64 - truncatedBitNum
      val halfwayDiff = // the distance up to the halfway point minus 1, `m2` is never greater than the exact value
        if (savedBitNum >= 0) {
          val mask = -1L >>> savedBitNum
          (mask >>> 1) - (m2 & mask)
        } else ~m2 // the halfway point is 2^64 or above here, so it is a lower bound that is always >= 0
      if (java.lang.Long.compareUnsigned(halfwayDiff + 1, maxError << shift) >= 0) java.lang.Double.longBitsToDouble {
        var md = ~(halfwayDiff >> 63) // -1 when rounding down and 0 when rounding up, halfwayDiff cannot be -1 here
        if (savedBitNum > 0) md += m2 >>> truncatedBitNum
        // The implicit bit of normal mantissas increments the exponent, so subnormals, carries after rounding and
        // overflows to infinity are handled without branches. The -1 of rounding down (added back after `min`) prevents
        // the sign bit overflow when the clamped exponent is combined with a carry to the next power of 2
        Math.min(((Math.min(e2 + truncatedBitNum, 972) + 1074).toLong << 52) + md, 0x7FEFFFFFFFFFFFFFL) + 1
      } else toDoubleExact(m10, e10, m2, e2, from, pos)
    }

  // Selects from two adjacent values by exact comparison of the number with the halfway point between them without
  // creation of strings
  @noinline
  private[this] def toDoubleExact(m10: Long, e10: Int, m2: Long, e2: Int, from: Int, pos: Int): Double = {
    val truncatedBitNum = Math.max(-1074 - e2, 11)
    val m =
      if (truncatedBitNum < 64) m2 >>> truncatedBitNum
      else 0L
    val e = e2 + truncatedBitNum
    if (e > 971) Double.PositiveInfinity
    else java.lang.Double.longBitsToDouble(((e + 1074).toLong << 52) + m + roundUpBit(m10, e10, m, e, from, pos))
  }

  // Returns 1 if the number should be rounded up from `m * 2^e` to `(m + 1) * 2^e` or 0 otherwise, rounds half to even.
  // Compares digits of the number with digits of the halfway point: first integer parts and then blocks of 18 digits of
  // fractional parts. The `magnitude` array fits all cases: integer parts are less than 2^1024, and denominators of
  // fractional parts are less than 2^896
  private[this] def roundUpBit(m10: Long, e10: Int, m: Long, e: Int, from: Int, pos: Int): Int = {
    val buf = this.buf
    var p = skipZeros(buf, from, pos)
    if (buf(p) == '.') p = skipZeros(buf, p + 1, pos)
    var dot = -1 // position of the dot if it is between non-zero digits
    var limit = skipDigits(buf, p, pos)
    if (limit < pos && buf(limit) == '.') {
      dot = limit
      limit = skipDigits(buf, dot + 1, pos)
    }
    limit = dropTrailingZeros(buf, limit)
    if (limit - 1 == dot) {
      limit = dropTrailingZeros(buf, dot)
      dot = -1
    }
    var magnitude = this.magnitude
    if (magnitude eq null) {
      magnitude = new Array[Byte](128)
      this.magnitude = magnitude
    }
    // Adoption of a nice trick from Daniel Lemire's blog for counting of digits:
    // https://lemire.me/blog/2021/06/03/computing-the-number-of-digits-of-an-integer-even-faster/
    // `m10` is limited by 2^60 - 1, that has 19 digits too, to not overflow the fixed point at the 59th bit
    val x = Math.min(m10, 0xFFFFFFFFFFFFFFFL)
    var intDigits = // the number is in the range from 10^(intDigits - 1) to 10^intDigits
      (offsets(java.lang.Long.numberOfLeadingZeros(x)) + x >>> 59).toInt + e10
    val halfway = (m << 1) + 1 // the halfway point is `halfway * 2^shift`
    var shift = e - 1
    var fraction = halfway // numerator of the fractional part of the halfway point, it is always odd or 0
    var len, cmp = 0 // number of used bytes of `magnitude` and the result of comparison of the number with the halfway point
    if (intDigits > 0) {
      while (intDigits > 0 && p < limit) {
        val n = Math.min(intDigits, 18)
        val end = digitsEnd(p, dot, limit, n)
        len = multiplyAdd(magnitude, len, pow10Longs(n), toLong(buf, p, dot, end, n))
        p = end
        intDigits -= n
      }
      if (intDigits > 0) { // multiply by 5^intDigits and divide the halfway point by 2^intDigits instead of multiplying by 10^intDigits
        len = multiplyByPow5(magnitude, len, intDigits)
        shift -= intDigits
        intDigits = 0
      }
      var i = len // the halfway point can have one more word
      while (i >= 0 && cmp == 0) {
        val s = shift - (i << 3)
        cmp = java.lang.Long.compareUnsigned({
          if (i < len) ByteArrayAccess.getLong(magnitude, i)
          else 0L
        }, {
          if (s >= 64 || s <= -64) 0L
          else if (s >= 0) halfway << s
          else halfway >>> -s
        })
        i -= 8
      }
      if (shift >= 0) fraction = 0L
      else fraction &= (1L << -shift) - 1
    }
    if (cmp == 0 && fraction != 0) {
      // log2 of the denominator after skipping of leading zeros, it is equal to the number of rest digits
      val fractionBits = intDigits - shift
      val last = fractionBits >> 6 << 3 // offset of the word with the highest bits of the fractional part
      ByteArrayAccess.setLong(magnitude, 0, fraction)
      len = multiplyByPow5(magnitude, 8, -intDigits)
      while (len < last + 16) {
        ByteArrayAccess.setLong(magnitude, len, 0L)
        len += 8
      }
      if ((ByteArrayAccess.getLong(magnitude, last) >>> fractionBits | ByteArrayAccess.getLong(magnitude, last + 8)) != 0) cmp = -1 // the halfway point has fewer leading zeros
      var digits = 0 // number of compared digits, it is equal to the number of the lowest bits that became zeros
      while (cmp == 0 && digits < fractionBits && p < limit) {
        val hi = multiplyAdd(magnitude, digits >> 6 << 3, last + 8, 1000000000000000000L, 0L)
        val lo = ByteArrayAccess.getLong(magnitude, last)
        ByteArrayAccess.setLong(magnitude, last, lo & (1L << fractionBits) - 1)
        val end = digitsEnd(p, dot, limit, 18)
        cmp = java.lang.Long.compare(toLong(buf, p, dot, end, 18), lo >>> fractionBits | hi << 1 << ~fractionBits)
        p = end
        digits += 18
      }
      if (cmp == 0 && digits < fractionBits) cmp = -1 // the halfway point has more digits
    }
    if (cmp == 0 && p < limit) cmp = 1 // the number has more digits
    if (cmp > 0 || cmp == 0 && (m & 1) != 0) 1
    else 0
  }

  // Returns the position of the first byte that is not '0', such a byte should exist before the `limit` position
  private[this] def skipZeros(buf: Array[Byte], from: Int, limit: Int): Int = {
    var pos = from
    var w = 0L
    while (pos + 7 < limit && {
      w = ByteArrayAccess.getLong(buf, pos) ^ 0x3030303030303030L
      w == 0
    }) pos += 8
    if (w != 0) pos += java.lang.Long.numberOfTrailingZeros(w) >> 3
    else while (buf(pos) == '0') pos += 1
    pos
  }

  // Returns the position after the last byte that is not '0', such a byte should exist before the `limit` position
  private[this] def dropTrailingZeros(buf: Array[Byte], limit: Int): Int = {
    var pos = limit
    var w = 0L
    while (pos > 7 && {
      w = ByteArrayAccess.getLong(buf, pos - 8) ^ 0x3030303030303030L
      w == 0
    }) pos -= 8
    if (w != 0) pos -= java.lang.Long.numberOfLeadingZeros(w) >> 3
    else while (buf(pos - 1) == '0') pos -= 1
    pos
  }

  // Returns the position of the first byte that is not a digit or `limit`
  private[this] def skipDigits(buf: Array[Byte], from: Int, limit: Int): Int = {
    var pos = from
    var m = 0L
    while (pos + 7 < limit && {
      val bs = ByteArrayAccess.getLong(buf, pos)
      m = (bs + 0x4646464646464646L | bs - 0x3030303030303030L) & 0x8080808080808080L
      m == 0
    }) pos += 8
    if (m != 0) pos += java.lang.Long.numberOfTrailingZeros(m) >> 3
    else {
      while (pos < limit && {
        val b = buf(pos)
        b >= '0' && b <= '9'
      }) pos += 1
    }
    pos
  }

  // Returns the position after up to `n` digits, skipping the dot at the `dot` position if it is in the range
  @inline
  private[this] def digitsEnd(p: Int, dot: Int, limit: Int, n: Int): Int =
    Math.min({
      if (dot >= p && dot - p < n) n + 1
      else n
    }, limit - p) + p

  // Parses up to `n` digits (up to 18), skipping the dot at the `dot` position if it is in the range, and adds zeros for
  // missing digits
  @inline
  private[this] def toLong(buf: Array[Byte], p: Int, dot: Int, limit: Int, n: Int): Long = {
    val hasDot = dot >= p && dot < limit
    var len = limit - p
    if (hasDot) len -= 1
    if (len < 18) toLong(buf, p, dot, limit) * pow10Longs(n - len)
    else if (hasDot) digits18(buf, p, dot)
    else digits18(buf, p)
  }

  // Multiplies by 5^n, returns the new number of used bytes
  private[this] def multiplyByPow5(magnitude: Array[Byte], l: Int, n: Int): Int = {
    var len = l
    var i = n
    while (i >= 27) {
      len = multiplyAdd(magnitude, len, 7450580596923828125L, 0L) // 5^27
      i -= 27
    }
    while (i > 0) {
      val k = Math.min(i, 18)
      len = multiplyAdd(magnitude, len, pow10Longs(k) >>> k, 0L)
      i -= k
    }
    len
  }

  // Multiplies by `q` and adds `a`, both should be non-negative, returns the new number of used bytes
  @inline
  private[this] def multiplyAdd(magnitude: Array[Byte], len: Int, q: Long, a: Long): Int = {
    val x = multiplyAdd(magnitude, 0, len, q, a)
    if (x == 0) len
    else {
      ByteArrayAccess.setLong(magnitude, len, x)
      len + 8
    }
  }

  // Multiplies by `q` and adds `a`, both should be non-negative, returns the highest word of the result
  private[this] def multiplyAdd(magnitude: Array[Byte], from: Int, to: Int, q: Long, a: Long): Long = {
    var x = a
    var i = from
    while (i < to) {
      val m = ByteArrayAccess.getLong(magnitude, i)
      val mq = m * q
      x += mq
      ByteArrayAccess.setLong(magnitude, i, x)
      x = ByteArrayAccess.unsignedMultiplyHigh2(m, q) + ((~x & mq) >>> 63)
      i += 8
    }
    x
  }

  /**
    * Reads a number like `readFloat` without this parameter does. Is used by other modules of jsoniter-scala.
    *
    * @param isToken `true` to skip whitespace before the number and to reject leading zeros
    */
  def readFloat(isToken: Boolean): Float = {
    var b =
      if (isToken) nextToken(head)
      else nextByte(head)
    var isNeg = false
    if (b == '-') {
      b = nextByte(head)
      isNeg = true
    }
    if (b < '0' || b > '9') numberError()
    var pos = head
    var from = pos - 1
    var buf = this.buf
    var m10 = (b - '0').toLong
    var e10 = 0
    var digits = 1
    if (isToken && m10 == 0) {
      if ((pos < tail || { // loads the remaining bytes of the number, keeping them with the mark
        val newFrom = loadNumber(from, pos)
        pos += newFrom - from
        from = newFrom
        buf = this.buf
        pos < tail
      }) && {
        b = buf(pos)
        b >= '0' && b <= '9'
      }) leadingZeroError(pos - 1)
    } else {
      while ((pos < tail || { // loads the remaining bytes of the number, keeping them with the mark
        val newFrom = loadNumber(from, pos)
        pos += newFrom - from
        from = newFrom
        buf = this.buf
        pos < tail
      }) && {
        b = buf(pos)
        b >= '0' && b <= '9'
      }) {
        if (m10 < 922337203685477580L) {
          m10 = m10 * 10 + (b - '0')
          digits += 1
        } else e10 += 1
        pos += 1
      }
    }
    if (b == '.') {
      pos += 1
      e10 += digits
      while ((pos < tail || { // loads the remaining bytes of the number, keeping them with the mark
        val newFrom = loadNumber(from, pos)
        pos += newFrom - from
        from = newFrom
        buf = this.buf
        pos < tail
      }) && {
        b = buf(pos)
        b >= '0' && b <= '9'
      }) {
        if (m10 < 922337203685477580L) {
          m10 = m10 * 10 + (b - '0')
          digits += 1
        }
        pos += 1
      }
      e10 -= digits
      if (buf(pos - 1) == '.') numberError(pos)
    }
    if ((b | 0x20) == 'e') {
      pos += 1
      if (pos + 1 >= tail) { // loads the remaining bytes of the number, keeping them with the mark
        val newFrom = loadNumber(from, pos)
        pos += newFrom - from
        from = newFrom
        buf = this.buf
      }
      if (pos >= tail) endOfInputError()
      b = buf(pos)
      var s = 0
      if (b == '-' || b == '+') {
        s = '+' - b >> 31
        pos += 1
        if (pos >= tail) endOfInputError()
        b = buf(pos)
      }
      if (b < '0' || b > '9') numberError(pos)
      var exp = (b - '0').toLong
      pos += 1
      while ((pos < tail || { // loads the remaining bytes of the number, keeping them with the mark
        val newFrom = loadNumber(from, pos)
        pos += newFrom - from
        from = newFrom
        buf = this.buf
        pos < tail
      }) && {
        b = buf(pos)
        b >= '0' && b <= '9'
      }) {
        if (exp < 10000000000L) exp = exp * 10 + (b - '0') // saturate to a greater value than any number of digits
        pos += 1
      }
      exp ^= s
      exp -= s
      val e = e10 + exp
      e10 = e.toInt
      if (e10 != e) e10 = (e >> 63).toInt ^ 0x7FFFFFFF // saturate on int overflow
    }
    head = pos
    var x: Float =
      if (e10 == 0 && m10 < 922337203685477580L) m10.toFloat
      else if (m10 < 1000000000L && e10 >= digits - 23 && e10 <= 21 - digits) {
        (m10 * pow10Doubles(e10 + 22)).toFloat
      } else toFloat(m10, e10, from, pos)
    if (isNeg) x = -x
    x
  }

  // Based on the 'Moderate Path' algorithm from the awesome library of Alexander Huszagh: https://github.com/Alexhuszagh/rust-lexical
  // Here is his inspiring post: https://www.reddit.com/r/rust/comments/a6j5j1/making_rust_float_parsing_fast_and_correct
  @inline
  private[this] def toFloat(m10: Long, e10: Int, from: Int, pos: Int): Float =
    if (m10 == 0 || e10 < -64) 0.0f
    else if (e10 >= 39) Float.PositiveInfinity
    else {
      var shift = java.lang.Long.numberOfLeadingZeros(m10)
      var maxError = 2L // truncation of the power of 10 and truncation of the product give less than 1 unit each
      if (m10 >= 922337203685477580L) maxError += 1L << shift // dropped digits give less than 1 unit before the shift
      var m2 = ByteArrayAccess.unsignedMultiplyHigh3(pow10Mantissas(e10 + 343), m10 << shift) // FIXME: Use Math.unsignedMultiplyHigh after dropping of JDK 17 support
      var e2 = (e10 * 108853 >> 15) - shift + 1 // (e10 * Math.log(10) / Math.log(2)).toInt - shift + 1
      shift = java.lang.Long.numberOfLeadingZeros(m2)
      m2 <<= shift
      e2 -= shift
      val truncatedBitNum = Math.max(-149 - e2, 40)
      val savedBitNum = 64 - truncatedBitNum
      val halfwayDiff = // the distance up to the halfway point minus 1, `m2` is never greater than the exact value
        if (savedBitNum >= 0) {
          val mask = -1L >>> savedBitNum
          (mask >>> 1) - (m2 & mask)
        } else ~m2 // the halfway point is 2^64 or above here, so it is a lower bound that is always >= 0
      if (java.lang.Long.compareUnsigned(halfwayDiff + 1, maxError << shift) >= 0) java.lang.Float.intBitsToFloat {
        var mf = ~(halfwayDiff >> 63).toInt // -1 when rounding down and 0 when rounding up, halfwayDiff cannot be -1 here
        if (savedBitNum > 0) mf += (m2 >>> truncatedBitNum).toInt
        // The implicit bit of normal mantissas increments the exponent, so subnormals, carries after rounding and
        // overflows to infinity are handled without branches. The -1 of rounding down (added back after `min`) prevents
        // the sign bit overflow when the clamped exponent is combined with a carry to the next power of 2
        Math.min((Math.min(e2 + truncatedBitNum, 105) + 149 << 23) + mf, 0x7F7FFFFF) + 1
      } else toFloatExact(m10, e10, m2, e2, from, pos)
    }

  // See comments for `toDoubleExact`
  @noinline
  private[this] def toFloatExact(m10: Long, e10: Int, m2: Long, e2: Int, from: Int, pos: Int): Float = {
    val truncatedBitNum = Math.max(-149 - e2, 40)
    val m =
      if (truncatedBitNum < 64) m2 >>> truncatedBitNum
      else 0L
    val e = e2 + truncatedBitNum
    if (e > 104) Float.PositiveInfinity
    else java.lang.Float.intBitsToFloat((e + 149 << 23) + m.toInt + roundUpBit(m10, e10, m, e, from, pos))
  }

  // Loads the remaining bytes of the number if needed, keeping them with the mark
  // starting from the `from` position, returns the `from` position after shifting of the buffer
  @noinline
  private[this] def loadNumber(from: Int, p: Int): Int = {
    val oldMark = mark
    val newMark =
      if (oldMark < 0) from
      else oldMark
    mark = newMark
    var pos = p
    while ({
      val buf = this.buf
      val tail = this.tail
      var m = 0L
      while ({
        m = 0L
        while (pos + 7 < tail && {
          val bs = ByteArrayAccess.getLong(buf, pos)
          m = (bs + 0x4646464646464646L | bs - 0x3030303030303030L) & 0x8080808080808080L
          m == 0
        }) pos += 8
        if (m != 0) pos += java.lang.Long.numberOfTrailingZeros(m) >> 3
        pos < tail && {
          val b = buf(pos)
          (b >= '0' && b <= '9') || b == '.' || (b | 0x20) == 'e' || b == '-' || b == '+'
        }
      }) pos += 1
      pos == tail && {
        pos = loadMore(pos)
        pos < this.tail
      }
    }) ()
    var newFrom = from
    if (mark == 0) newFrom -= newMark
    if (mark > oldMark) mark = oldMark
    newFrom
  }

  /**
    * Reads a number like `readBigInt` without this parameter does. Is used by other modules of jsoniter-scala.
    *
    * @param isToken `true` to skip whitespace before the number and to reject leading zeros
    */
  def readBigInt(isToken: Boolean, default: BigInt, digitsLimit: Int): BigInt = {
    var b =
      if (isToken) nextToken(head)
      else nextByte(head)
    if (isToken && b == 'n') readNullOrNumberError(default, head)
    else {
      var s = 0
      if (b == '-') {
        b = nextByte(head)
        s = -1
      }
      if (b < '0' || b > '9') numberError()
      if (isToken && b == '0') {
        ensureNotLeadingZero()
        BigInt(0)
      } else {
        var pos = head
        var buf = this.buf
        var tail = this.tail
        var from = pos - 1
        var m, bs = 0L
        while (pos + 7 < tail && {
          bs = ByteArrayAccess.getLong(buf, pos) // Based on the fast parsing of numbers by 8-byte words: https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130
          m = (bs + 0x4646464646464646L | bs - 0x3030303030303030L) & 0x8080808080808080L
          m == 0
        }) pos += 8
        if (m == 0) {
          while ({
            while (pos < tail && {
              b = buf(pos)
              b >= '0' && b <= '9'
            }) pos += 1
            pos == tail && { // loads the remaining digits, keeping them with the mark
              val newFrom = loadNumber(from, pos)
              pos += newFrom - from
              from = newFrom
              buf = this.buf
              tail = this.tail
              pos < tail
            }
          }) ()
        } else {
          val offset = java.lang.Long.numberOfTrailingZeros(m) >> 3
          pos += offset
          b = (bs >> (offset << 3)).toByte
        }
        head = pos
        val len = pos - from
        if (len >= digitsLimit) digitsLimitError(from + digitsLimit - 1)
        if ((b | 0x20) == 'e' || b == '.') numberError(pos)
        if (len < 19) {
          var x = (buf(from) - '0').toLong
          from += 1
          while (from + 3 < pos) {
            x *= 10000
            x += ((ByteArrayAccess.getInt(buf, from) - 0x30303030) * 2561 >> 8 & 0xFF00FF) * 6553601 >> 16
            from += 4
          }
          while (from < pos) {
            x = x * 10 + (buf(from) - '0')
            from += 1
          }
          BigInt((x ^ s) - s)
        } else if (len <= 36) toBigInt36(buf, from, pos, s)
        else new BigInt({
          if (len <= 308) toBigInteger308(buf, from, -1, pos, s)
          else {
            // Based on the great idea of Eric Obermühlner to use a tree of smaller BigDecimals for parsing huge numbers
            // with O(n^1.5) complexity instead of O(n^2) when using the constructor for the decimal representation from JDK:
            // https://github.com/eobermuhlner/big-math/commit/7a5419aac8b2adba2aa700ccf00197f97b2ad89f
            val mid = len >> 1
            val midPos = pos - mid
            toBigDecimal(buf, from, midPos, s, -mid).add(toBigDecimal(buf, midPos, pos, s, 0)).unscaledValue
          }
        })
      }
    }
  }

  /**
    * Reads a number like `readBigDecimal` without this parameter does. Is used by other modules of jsoniter-scala.
    *
    * @param isToken `true` to skip whitespace before the number and to reject leading zeros
    */
  def readBigDecimal(isToken: Boolean, default: BigDecimal, mc: MathContext, scaleLimit: Int,
                     digitsLimit: Int): BigDecimal = {
    var b =
      if (isToken) nextToken(head)
      else nextByte(head)
    if (isToken && b == 'n') readNullOrNumberError(default, head)
    else {
      var s = 0
      if (b == '-') {
        b = nextByte(head)
        s = -1
      }
      if (b < '0' || b > '9') numberError()
      var pos = head
      var from = pos - 1
      var buf = this.buf
      var tail = this.tail
      var digits = 1
      if (isToken && b == '0') {
        if (pos == tail) { // loads the remaining bytes of the number, keeping them with the mark
          val newFrom = loadNumber(from, pos)
          pos += newFrom - from
          from = newFrom
          buf = this.buf
          tail = this.tail
        }
        if (pos < tail && {
          b = buf(pos)
          b >= '0' && b <= '9'
        }) leadingZeroError(pos - 1)
      } else {
        var m, bs = 0L
        while (pos + 7 < tail && {
          bs = ByteArrayAccess.getLong(buf, pos) // Based on the fast parsing of numbers by 8-byte words: https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130
          m = (bs + 0x4646464646464646L | bs - 0x3030303030303030L) & 0x8080808080808080L
          m == 0
        }) pos += 8
        if (m == 0) {
          while ({
            while (pos < tail && {
              b = buf(pos)
              b >= '0' && b <= '9'
            }) pos += 1
            pos == tail && { // loads the remaining bytes of the number, keeping them with the mark
              val newFrom = loadNumber(from, pos)
              pos += newFrom - from
              from = newFrom
              buf = this.buf
              tail = this.tail
              pos < tail
            }
          }) ()
        } else {
          val offset = java.lang.Long.numberOfTrailingZeros(m) >> 3
          pos += offset
          b = (bs >> (offset << 3)).toByte
        }
        digits = pos - from
      }
      var fracLen, scale = 0
      if (digits >= digitsLimit) digitsLimitError(pos + digitsLimit - digits - 1)
      if (b == '.') {
        pos += 1
        var m, bs = 0L
        while (pos + 7 < tail && {
          bs = ByteArrayAccess.getLong(buf, pos) // Based on the fast parsing of numbers by 8-byte words: https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130
          m = (bs + 0x4646464646464646L | bs - 0x3030303030303030L) & 0x8080808080808080L
          m == 0
        }) pos += 8
        if (m == 0) {
          while ({
            while (pos < tail && {
              b = buf(pos)
              b >= '0' && b <= '9'
            }) pos += 1
            pos == tail && { // loads the remaining bytes of the number, keeping them with the mark
              val newFrom = loadNumber(from, pos)
              pos += newFrom - from
              from = newFrom
              buf = this.buf
              tail = this.tail
              pos < tail
            }
          }) ()
        } else {
          val offset = java.lang.Long.numberOfTrailingZeros(m) >> 3
          pos += offset
          b = (bs >> (offset << 3)).toByte
        }
        fracLen = pos - from - digits - 1
        digits += fracLen
        if (fracLen == 0) numberError(pos)
        if (digits >= digitsLimit) digitsLimitError(pos + digitsLimit - digits - 1)
      }
      if ((b | 0x20) == 'e') {
        pos += 1
        if (pos + 1 >= tail) { // loads the remaining bytes of the number, keeping them with the mark
          val newFrom = loadNumber(from, pos)
          pos += newFrom - from
          from = newFrom
          buf = this.buf
          tail = this.tail
        }
        if (pos >= tail) endOfInputError()
        b = buf(pos)
        var ss = 0
        if (b == '-' || b == '+') {
          ss = '+' - b >> 31
          pos += 1
          if (pos >= tail) endOfInputError()
          b = buf(pos)
        }
        if (b < '0' || b > '9') numberError(pos)
        scale = '0' - b
        pos += 1
        while ({
          while (pos < tail && {
            b = buf(pos)
            b >= '0' && b <= '9'
          }) {
            if (scale < -214748364 || {
              scale = scale * 10 + ('0' - b)
              scale > 0
            }) numberError(pos)
            pos += 1
          }
          pos == tail && { // loads the remaining bytes of the number, keeping them with the mark
            val newFrom = loadNumber(from, pos)
            pos += newFrom - from
            from = newFrom
            buf = this.buf
            tail = this.tail
            pos < tail
          }
        }) ()
        scale ^= ss
        scale -= ss
        if (scale == -2147483648) numberError(pos - 1)
        if (scale + fracLen < scale) scaleLimitError(pos - 1) // overflow of the scale of the BigDecimal value
      }
      head = pos
      var d =
        if (fracLen != 0) {
          val limit = from + digits + 1
          val fracPos = limit - fracLen
          val fracLimit = fracPos - 1
          if (digits < 19) {
            var x = (buf(from) - '0').toLong
            from += 1
            while (from < fracLimit) {
              x = x * 10 + (buf(from) - '0')
              from += 1
            }
            from += 1
            while (from + 3 < limit) {
              x *= 10000
              x += ((ByteArrayAccess.getInt(buf, from) - 0x30303030) * 2561 >> 8 & 0xFF00FF) * 6553601 >> 16
              from += 4
            }
            while (from < limit) {
              x = x * 10 + (buf(from) - '0')
              from += 1
            }
            java.math.BigDecimal.valueOf((x ^ s) - s, scale + fracLen)
          } else toBigDecimalWithFraction(buf, from, fracPos, limit, s, scale)
        } else toBigDecimal(buf, from, from + digits, s, scale)
      val precision = mc.getPrecision
      if (precision > 0 && precision < digits) {
        val dScale = d.scale
        // Rounding drops `digits - precision` digits, plus one more digit in case of a carry (like 999 -> 1.00E+3), so
        // the scale can decrease down to `dScale - (digits - precision + 1)`. Subtracting of the positive number that is
        // less than 2^31 wraps around to a value that is greater than `dScale` only when the result underflows below
        // `Int.MinValue`, so subtracting one more (`- 2` instead of `- 1`) also rejects the `Int.MinValue` scale for which
        // `Math.abs` returns a negative value. That avoids `Long` arithmetic, which is expensive for Scala.js.
        if (dScale + precision - digits - 2 > dScale) scaleLimitError() // overflow of the scale when rounding with a carry
        d = d.plus(mc)
      }
      if (Math.abs(d.scale) >= scaleLimit) scaleLimitError()
      new BigDecimal(d, mc)
    }
  }

  private[this] def toBigDecimal(buf: Array[Byte], p: Int, limit: Int, s: Int, scale: Int): java.math.BigDecimal = {
    val len = limit - p
    if (len < 19) {
      var pos = p
      var x = (buf(pos) - '0').toLong
      pos += 1
      while (pos + 3 < limit) {
        x *= 10000
        x += ((ByteArrayAccess.getInt(buf, pos) - 0x30303030) * 2561 >> 8 & 0xFF00FF) * 6553601 >> 16
        pos += 4
      }
      while (pos < limit) {
        x = x * 10 + (buf(pos) - '0')
        pos += 1
      }
      java.math.BigDecimal.valueOf((x ^ s) - s, scale)
    } else if (len <= 36) toBigDecimal36(buf, p, -1, limit, s, scale)
    else if (len <= 308) new java.math.BigDecimal(toBigInteger308(buf, p, -1, limit, s), scale)
    else {
      // Based on the great idea of Eric Obermühlner to use a tree of smaller BigDecimals for parsing really big numbers
      // with O(n^1.5) complexity instead of O(n^2) when using the constructor for the decimal representation from JDK:
      // https://github.com/eobermuhlner/big-math/commit/7a5419aac8b2adba2aa700ccf00197f97b2ad89f
      val mid = len >> 1
      val midPos = limit - mid
      if (scale - mid < scale) toBigDecimal(buf, p, midPos, s, scale - mid).add(toBigDecimal(buf, midPos, limit, s, scale))
      else new java.math.BigDecimal(toBigDecimal(buf, p, limit, s, 0).unscaledValue, scale) // to avoid overflow of the scale
    }
  }

  // Parses digits of the integer and fractional parts as one unscaled value, skipping the dot at `fracPos - 1`
  private[this] def toBigDecimalWithFraction(buf: Array[Byte], p: Int, fracPos: Int, limit: Int, s: Int,
                                             scale: Int): java.math.BigDecimal = {
    val len = limit - p - 1
    val fracScale = scale + limit - fracPos
    if (len <= 36) toBigDecimal36(buf, p, fracPos - 1, limit, s, fracScale)
    else if (len <= 308) new java.math.BigDecimal(toBigInteger308(buf, p, fracPos - 1, limit, s), fracScale)
    else toBigDecimal(buf, p, fracPos - 1, s, scale).add(toBigDecimal(buf, fracPos, limit, s, fracScale))
  }

  private[this] def toBigInt36(buf: Array[Byte], p: Int, limit: Int, s: Int): BigInt = {
    val firstBlockLimit = limit - 18
    var pos = p
    var x1 = (buf(pos) - '0').toLong
    pos += 1
    while (pos + 3 < firstBlockLimit) {
      x1 *= 10000
      x1 += ((ByteArrayAccess.getInt(buf, pos) - 0x30303030) * 2561 >> 8 & 0xFF00FF) * 6553601 >> 16
      pos += 4
    }
    while (pos < firstBlockLimit) {
      x1 = x1 * 10 + (buf(pos) - '0')
      pos += 1
    }
    val x2 = ({ // Based on the fast parsing of numbers by 8-byte words: https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130
      val dec = (ByteArrayAccess.getLong(buf, pos) - 0x3030303030303030L) * 2561
      (dec >> 8 & 0xFF000000FFL) * 42949672960001000L + (dec >> 24 & 0xFF000000FFL) * 429496729600010L >> 32
    } + buf(pos + 8)) * 1000000000 + {
      val dec = (ByteArrayAccess.getLong(buf, pos + 9) - 0x3030303030303030L) * 2561
      (dec >> 8 & 0xFF000000FFL) * 42949672960001000L + (dec >> 24 & 0xFF000000FFL) * 429496729600010L >> 32
    } + buf(pos + 17) - 48000000048L
    val q = x1 * 1000000000000000000L
    val l = q + x2
    val h = Math.multiplyHigh(x1, 1000000000000000000L) + ((~l & q) >>> 63)
    if (l >= 0 && h == 0) BigInt((l ^ s) - s)
    else {
      var magnitude = this.magnitude
      if (magnitude eq null) {
        magnitude = new Array[Byte](128)
        this.magnitude = magnitude
      }
      ByteArrayAccess.setLongReversed(magnitude, 0, h)
      ByteArrayAccess.setLongReversed(magnitude, 8, l)
      new BigInt(new java.math.BigInteger(s | 1, magnitude, 0, 16))
    }
  }

  // Parses 19..36 digits, skipping the dot at the `dot` position if it is not -1
  private[this] def toBigDecimal36(buf: Array[Byte], p: Int, dot: Int, limit: Int, s: Int,
                                   scale: Int): java.math.BigDecimal = {
    var pos = limit - 18
    if (dot >= pos) pos -= 1 // the last block of 18 digits contains the dot
    val x1 = toLong(buf, p, dot, pos)
    val x2 =
      if (dot >= pos) digits18(buf, pos, dot)
      else ({ // Based on the fast parsing of numbers by 8-byte words: https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130
        val dec = (ByteArrayAccess.getLong(buf, pos) - 0x3030303030303030L) * 2561
        (dec >> 8 & 0xFF000000FFL) * 42949672960001000L + (dec >> 24 & 0xFF000000FFL) * 429496729600010L >> 32
      } + buf(pos + 8)) * 1000000000 + {
        val dec = (ByteArrayAccess.getLong(buf, pos + 9) - 0x3030303030303030L) * 2561
        (dec >> 8 & 0xFF000000FFL) * 42949672960001000L + (dec >> 24 & 0xFF000000FFL) * 429496729600010L >> 32
      } + buf(pos + 17) - 48000000048L
    val q = x1 * 1000000000000000000L
    val l = q + x2
    val h = Math.multiplyHigh(x1, 1000000000000000000L) + ((~l & q) >>> 63)
    if (l >= 0 && h == 0) java.math.BigDecimal.valueOf((l ^ s) - s, scale)
    else {
      var magnitude = this.magnitude
      if (magnitude eq null) {
        magnitude = new Array[Byte](128)
        this.magnitude = magnitude
      }
      ByteArrayAccess.setLongReversed(magnitude, 0, h)
      ByteArrayAccess.setLongReversed(magnitude, 8, l)
      new java.math.BigDecimal(new java.math.BigInteger(s | 1, magnitude, 0, 16), scale)
    }
  }

  // Parses 18 digits from 19 bytes, skipping the dot at the `dot` position, using 8-byte words that are blended from
  // two overlapping reads to exclude the dot
  private[this] def digits18(buf: Array[Byte], pos: Int, dot: Int): Long = {
    val k = dot - pos
    ({ // Based on the fast parsing of numbers by 8-byte words: https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130
      val n = Math.min(Math.max(k, 0), 8)
      val m = (1L << (n << 3)) - 1 | -(n >> 3)
      val dec = ((ByteArrayAccess.getLong(buf, pos) & m | ByteArrayAccess.getLong(buf, pos + 1) & ~m) - 0x3030303030303030L) * 2561
      (dec >> 8 & 0xFF000000FFL) * 42949672960001000L + (dec >> 24 & 0xFF000000FFL) * 429496729600010L >> 32
    } + buf(pos + 8 + (k - 9 >>> 31))) * 1000000000 + {
      val n = Math.min(Math.max(k - 9, 0), 8)
      val m = (1L << (n << 3)) - 1 | -(n >> 3)
      val dec = ((ByteArrayAccess.getLong(buf, pos + 9) & m | ByteArrayAccess.getLong(buf, pos + 10) & ~m) - 0x3030303030303030L) * 2561
      (dec >> 8 & 0xFF000000FFL) * 42949672960001000L + (dec >> 24 & 0xFF000000FFL) * 429496729600010L >> 32
    } + buf(pos + 18) - 48000000048L
  }

  // Parses 18 digits by 8-byte words
  @inline
  private[this] def digits18(buf: Array[Byte], pos: Int): Long =
    ({ // Based on the fast parsing of numbers by 8-byte words: https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130
      val dec = (ByteArrayAccess.getLong(buf, pos) - 0x3030303030303030L) * 2561
      (dec >> 8 & 0xFF000000FFL) * 42949672960001000L + (dec >> 24 & 0xFF000000FFL) * 429496729600010L >> 32
    } + buf(pos + 8)) * 1000000000 + {
      val dec = (ByteArrayAccess.getLong(buf, pos + 9) - 0x3030303030303030L) * 2561
      (dec >> 8 & 0xFF000000FFL) * 42949672960001000L + (dec >> 24 & 0xFF000000FFL) * 429496729600010L >> 32
    } + buf(pos + 17) - 48000000048L

  // Parses up to 18 digits, skipping the dot at the `dot` position if it is in the range
  private[this] def toLong(buf: Array[Byte], p: Int, dot: Int, limit: Int): Long =
    if (dot >= p && dot < limit) toLong(buf, p, dot) * pow10Longs(limit - dot - 1) + toLong(buf, dot + 1, limit)
    else toLong(buf, p, limit)

  // Parses up to 18 digits
  private[this] def toLong(buf: Array[Byte], p: Int, limit: Int): Long = {
    var x = 0L
    var pos = p
    while (pos + 3 < limit) {
      x = x * 10000 + (((ByteArrayAccess.getInt(buf, pos) - 0x30303030) * 2561 >> 8 & 0xFF00FF) * 6553601 >> 16)
      pos += 4
    }
    while (pos < limit) {
      x = x * 10 + (buf(pos) - '0')
      pos += 1
    }
    x
  }

  // Parses 19..308 digits, skipping the dot at the `dot` position if it is not -1
  private[this] def toBigInteger308(buf: Array[Byte], p: Int, dot: Int, limit: Int, s: Int): java.math.BigInteger = {
    var len = limit - p
    if (dot >= 0) len -= 1
    val last = (len * 222930821L >> 32).toInt << 3 // (len * Math.log(10) / Math.log(1L << 64)).toInt * 8
    var magnitude = this.magnitude
    if (magnitude eq null) {
      magnitude = new Array[Byte](128)
      this.magnitude = magnitude
    } else {
      var i = 0
      while (i < last) {
        ByteArrayAccess.setLong(magnitude, i, 0L)
        i += 8
      }
    }
    var pos = len % 18 + p
    if (dot >= p && dot < pos) pos += 1 // the first block contains the dot
    var x = toLong(buf, p, dot, pos)
    ByteArrayAccess.setLong(magnitude, last, x)
    var first = last
    while (pos < limit) {
      if (dot >= pos && dot < pos + 18) { // the block of 18 digits contains the dot
        x = digits18(buf, pos, dot)
        pos += 19
      } else {
        x = ({ // Based on the fast parsing of numbers by 8-byte words: https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130
          val dec = (ByteArrayAccess.getLong(buf, pos) - 0x3030303030303030L) * 2561
          (dec >> 8 & 0xFF000000FFL) * 42949672960001000L + (dec >> 24 & 0xFF000000FFL) * 429496729600010L >> 32
        } + buf(pos + 8)) * 1000000000 + {
          val dec = (ByteArrayAccess.getLong(buf, pos + 9) - 0x3030303030303030L) * 2561
          (dec >> 8 & 0xFF000000FFL) * 42949672960001000L + (dec >> 24 & 0xFF000000FFL) * 429496729600010L >> 32
        } + buf(pos + 17) - 48000000048L
        pos += 18
      }
      first = Math.max(first - 8, 0)
      var i = last
      val q = 1000000000000000000L
      var m, mq = 0L
      while ({
        m = ByteArrayAccess.getLong(magnitude, i)
        mq = m * q
        x += mq
        ByteArrayAccess.setLong(magnitude, i, x)
        i -= 8
        i >= first
      }) {
        x = ByteArrayAccess.unsignedMultiplyHigh2(m, q) + ((~x & mq) >>> 63) // TODO: when dropping JDK 17 support replace by Math.unsignedMultiplyHigh(m, q) + ((~x & mq) >>> 63)
      }
    }
    var i = 0
    while (i <= last) {
      ByteArrayAccess.setLongReversed(magnitude, i, ByteArrayAccess.getLong(magnitude, i))
      i += 8
    }
    new java.math.BigInteger(s | 1, magnitude, 0, last + 8)
  }

  /**
    * Reads a number like `readNumber` without this parameter does. Is used by other modules of jsoniter-scala.
    *
    * @param isToken `true` to skip whitespace before the number and to reject leading zeros
    */
  def readNumber(isToken: Boolean, default: java.lang.Number, mc: MathContext, scaleLimit: Int,
                     digitsLimit: Int): java.lang.Number = {
    var b =
      if (isToken) nextToken(head)
      else nextByte(head)
    if (isToken && b == 'n') readNullOrNumberError(default, head)
    else {
      var s = 0
      if (b == '-') {
        b = nextByte(head)
        s = -1
      }
      if (b < '0' || b > '9') numberError()
      var pos = head
      var from = pos - 1
      var buf = this.buf
      var tail = this.tail
      var digits = 1
      if (isToken && b == '0') {
        if (pos == tail) { // loads the remaining bytes of the number, keeping them with the mark
          val newFrom = loadNumber(from, pos)
          pos += newFrom - from
          from = newFrom
          buf = this.buf
          tail = this.tail
        }
        if (pos < tail && {
          b = buf(pos)
          b >= '0' && b <= '9'
        }) leadingZeroError(pos - 1)
      } else {
        var m, bs = 0L
        while (pos + 7 < tail && {
          bs = ByteArrayAccess.getLong(buf, pos) // Based on the fast parsing of numbers by 8-byte words: https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130
          m = (bs + 0x4646464646464646L | bs - 0x3030303030303030L) & 0x8080808080808080L
          m == 0
        }) pos += 8
        if (m == 0) {
          while ({
            while (pos < tail && {
              b = buf(pos)
              b >= '0' && b <= '9'
            }) pos += 1
            pos == tail && { // loads the remaining bytes of the number, keeping them with the mark
              val newFrom = loadNumber(from, pos)
              pos += newFrom - from
              from = newFrom
              buf = this.buf
              tail = this.tail
              pos < tail
            }
          }) ()
        } else {
          val offset = java.lang.Long.numberOfTrailingZeros(m) >> 3
          pos += offset
          b = (bs >> (offset << 3)).toByte
        }
        digits = pos - from
      }
      var fracLen, scale = 0
      if (digits >= digitsLimit) digitsLimitError(pos + digitsLimit - digits - 1)
      if (b == '.') {
        pos += 1
        var m, bs = 0L
        while (pos + 7 < tail && {
          bs = ByteArrayAccess.getLong(buf, pos) // Based on the fast parsing of numbers by 8-byte words: https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130
          m = (bs + 0x4646464646464646L | bs - 0x3030303030303030L) & 0x8080808080808080L
          m == 0
        }) pos += 8
        if (m == 0) {
          while ({
            while (pos < tail && {
              b = buf(pos)
              b >= '0' && b <= '9'
            }) pos += 1
            pos == tail && { // loads the remaining bytes of the number, keeping them with the mark
              val newFrom = loadNumber(from, pos)
              pos += newFrom - from
              from = newFrom
              buf = this.buf
              tail = this.tail
              pos < tail
            }
          }) ()
        } else {
          val offset = java.lang.Long.numberOfTrailingZeros(m) >> 3
          pos += offset
          b = (bs >> (offset << 3)).toByte
        }
        fracLen = pos - from - digits - 1
        digits += fracLen
        if (fracLen == 0) numberError(pos)
        if (digits >= digitsLimit) digitsLimitError(pos + digitsLimit - digits - 1)
      }
      if ((b | 0x20) == 'e') {
        pos += 1
        if (pos + 1 >= tail) { // loads the remaining bytes of the number, keeping them with the mark
          val newFrom = loadNumber(from, pos)
          pos += newFrom - from
          from = newFrom
          buf = this.buf
          tail = this.tail
        }
        if (pos >= tail) endOfInputError()
        b = buf(pos)
        var ss = 0
        if (b == '-' || b == '+') {
          ss = '+' - b >> 31
          pos += 1
          if (pos >= tail) endOfInputError()
          b = buf(pos)
        }
        if (b < '0' || b > '9') numberError(pos)
        scale = '0' - b
        pos += 1
        while ({
          while (pos < tail && {
            b = buf(pos)
            b >= '0' && b <= '9'
          }) {
            if (scale < -214748364 || {
              scale = scale * 10 + ('0' - b)
              scale > 0
            }) numberError(pos)
            pos += 1
          }
          pos == tail && { // loads the remaining bytes of the number, keeping them with the mark
            val newFrom = loadNumber(from, pos)
            pos += newFrom - from
            from = newFrom
            buf = this.buf
            tail = this.tail
            pos < tail
          }
        }) ()
        scale ^= ss
        scale -= ss
        if (scale == -2147483648) numberError(pos - 1)
        if (scale + fracLen < scale) scaleLimitError(pos - 1) // overflow of the scale of the BigDecimal value
      }
      head = pos
      if ((fracLen | scale) == 0) {
        val limit = from + digits
        if (digits < 19) {
          var x = (buf(from) - '0').toLong
          from += 1
          while (from + 3 < limit) {
            x *= 10000
            x += ((ByteArrayAccess.getInt(buf, from) - 0x30303030) * 2561 >> 8 & 0xFF00FF) * 6553601 >> 16
            from += 4
          }
          while (from < limit) {
            x = x * 10 + (buf(from) - '0')
            from += 1
          }
          java.lang.Long.valueOf((x ^ s) - s)
        } else if (digits <= 36) {
          val firstBlockLimit = limit - 18
          var pos = from
          var x1 = (buf(pos) - '0').toLong
          pos += 1
          while (pos + 3 < firstBlockLimit) {
            x1 *= 10000
            x1 += ((ByteArrayAccess.getInt(buf, pos) - 0x30303030) * 2561 >> 8 & 0xFF00FF) * 6553601 >> 16
            pos += 4
          }
          while (pos < firstBlockLimit) {
            x1 = x1 * 10 + (buf(pos) - '0')
            pos += 1
          }
          val x2 = ({ // Based on the fast parsing of numbers by 8-byte words: https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130
            val dec = (ByteArrayAccess.getLong(buf, pos) - 0x3030303030303030L) * 2561
            (dec >> 8 & 0xFF000000FFL) * 42949672960001000L + (dec >> 24 & 0xFF000000FFL) * 429496729600010L >> 32
          } + buf(pos + 8)) * 1000000000 + {
            val dec = (ByteArrayAccess.getLong(buf, pos + 9) - 0x3030303030303030L) * 2561
            (dec >> 8 & 0xFF000000FFL) * 42949672960001000L + (dec >> 24 & 0xFF000000FFL) * 429496729600010L >> 32
          } + buf(pos + 17) - 48000000048L
          val q = x1 * 1000000000000000000L
          val l = q + x2
          val h = Math.multiplyHigh(x1, 1000000000000000000L) + ((~l & q) >>> 63)
          if (h == 0 && l + s >= s) (new java.lang.Long((l ^ s) - s): @annotation.nowarn("cat=deprecation"))
          else {
            var magnitude = this.magnitude
            if (magnitude eq null) {
              magnitude = new Array[Byte](128)
              this.magnitude = magnitude
            }
            ByteArrayAccess.setLongReversed(magnitude, 0, h)
            ByteArrayAccess.setLongReversed(magnitude, 8, l)
            new java.math.BigInteger(s | 1, magnitude, 0, 16)
          }
        } else if (digits <= 308) toBigInteger308(buf, from, -1, limit, s)
        else {
          // Based on the great idea of Eric Obermühlner to use a tree of smaller BigDecimals for parsing huge numbers
          // with O(n^1.5) complexity instead of O(n^2) when using the constructor for the decimal representation from JDK:
          // https://github.com/eobermuhlner/big-math/commit/7a5419aac8b2adba2aa700ccf00197f97b2ad89f
          val mid = digits >> 1
          val midPos = limit - mid
          toBigDecimal(buf, from, midPos, s, -mid).add(toBigDecimal(buf, midPos, limit, s, 0)).unscaledValue
        }
      } else {
        val limit = from + digits + 1
        val fracPos = limit - fracLen
        val fracLimit = fracPos - 1
        var d =
          if (digits < 19) {
            var x = (buf(from) - '0').toLong
            from += 1
            while (from < fracLimit) {
              x = x * 10 + (buf(from) - '0')
              from += 1
            }
            from += 1
            while (from + 3 < limit) {
              x *= 10000
              x += ((ByteArrayAccess.getInt(buf, from) - 0x30303030) * 2561 >> 8 & 0xFF00FF) * 6553601 >> 16
              from += 4
            }
            while (from < limit) {
              x = x * 10 + (buf(from) - '0')
              from += 1
            }
            java.math.BigDecimal.valueOf((x ^ s) - s, scale + fracLen)
          } else {
            if (fracLen == 0) toBigDecimal(buf, from, fracLimit, s, scale)
            else toBigDecimalWithFraction(buf, from, fracPos, limit, s, scale)
          }
        val precision = mc.getPrecision
        if (precision > 0 && precision < digits) {
          val dScale = d.scale
          // Rounding drops `digits - precision` digits, plus one more digit in case of a carry (like 999 -> 1.00E+3), so
          // the scale can decrease down to `dScale - (digits - precision + 1)`. Subtracting of the positive number that is
          // less than 2^31 wraps around to a value that is greater than `dScale` only when the result underflows below
          // `Int.MinValue`, so subtracting one more (`- 2` instead of `- 1`) also rejects the `Int.MinValue` scale for which
          // `Math.abs` returns a negative value. That avoids `Long` arithmetic, which is expensive for Scala.js.
          if (dScale + precision - digits - 2 > dScale) scaleLimitError() // overflow of the scale when rounding with a carry
          d = d.plus(mc)
        }
        if (Math.abs(d.scale) >= scaleLimit) scaleLimitError()
        d
      }
    }
  }

  @tailrec
  private[this] def readNullOrNumberError[@sp A](default: A, pos: Int): A =
    if (default != null) {
      if (pos + 2 < tail) {
        val bs = ByteArrayAccess.getInt(buf, pos - 1)
        if (bs == 0x6C6C756E) {
          head = pos + 3
          default
        } else decodeError("expected number or null", bs, pos)
      } else readNullOrNumberError(default, loadMoreOrError(pos - 1) + 1)
    } else numberError(pos - 1)

  @noinline
  private[this] def numberError(pos: Int = head - 1): Nothing = decodeError("illegal number", pos)

  @noinline
  private[this] def digitsLimitError(pos: Int): Nothing = decodeError("value exceeds limit for number of digits", pos)

  @noinline
  private[this] def scaleLimitError(pos: Int = head - 1): Nothing = decodeError("value exceeds limit for scale", pos)

  @noinline
  private[this] def leadingZeroError(pos: Int): Nothing = decodeError("illegal number with leading zero", pos)

  @noinline
  private[this] def byteOverflowError(pos: Int): Nothing = decodeError("value is too large for byte", pos)

  @noinline
  private[this] def shortOverflowError(pos: Int): Nothing = decodeError("value is too large for short", pos)

  @noinline
  private[this] def intOverflowError(pos: Int): Nothing = decodeError("value is too large for int", pos)

  @noinline
  private[this] def longOverflowError(pos: Int): Nothing = decodeError("value is too large for long", pos)

  @noinline
  private[this] def decodeError(msg: String, bs: Int, pos: Int): Nothing =
    decodeError(msg, (java.lang.Integer.numberOfTrailingZeros(bs ^ 0x6C6C756E) >> 3) + pos - 1)

  @noinline
  private[this] def tokenOrNullError(t: Byte, bs: Int, pos: Int): Nothing =
    tokenOrNullError(t, (java.lang.Integer.numberOfTrailingZeros(bs ^ 0x6C6C756E) >> 3) + pos - 1)

  private[this] def parseDuration(): Duration = {
    var b = nextByte(head)
    var s = 0L
    if (b == '-') {
      b = nextByte(head)
      s = ~s
    }
    if (b != 'P') durationOrPeriodStartError(s.toInt)
    b = nextByte(head)
    var state = -1
    if (b == 'T') {
      b = nextByte(head)
      state = 0
    }
    var seconds = 0L
    var nano = 0
    while ({
      var sx = s
      if (b == '-') {
        b = nextByte(head)
        sx = ~sx
      }
      if (b < '0' || b > '9') durationOrPeriodDigitError(s.toInt, sx.toInt, state)
      var x = ('0' - b).toLong
      var pos = head
      var buf = this.buf
      while ((pos < tail || {
        pos = loadMore(pos)
        buf = this.buf
        pos < tail
      }) && {
        b = buf(pos)
        b >= '0' && b <= '9'
      }) {
        if (x < -922337203685477580L || {
          x = x * 10 + ('0' - b)
          x > 0
        }) durationError(pos)
        pos += 1
      }
      if (b == 'D' && state < 0) {
        if (x < -106751991167300L) durationError(pos) // -106751991167300L == Long.MinValue / 86400
        seconds = (sx - (x ^ sx)) * 86400
        state = 0
      } else if (b == 'H' && state == 0) {
        if (x < -2562047788015215L) durationError(pos) // -2562047788015215L == Long.MinValue / 3600
        seconds = sumSeconds((sx - (x ^ sx)) * 3600, seconds, pos)
        state = 1
      } else if (b == 'M' && (state | 1) == 1) {
        if (x < -153722867280912930L) durationError(pos) // -153722867280912930L == Long.MinValue / 60
        seconds = sumSeconds((sx - (x ^ sx)) * 60, seconds, pos)
        state = 2
      } else if ((b == 'S' || b == '.') && state >= 0) {
        if ((x | sx) == -9223372036854775808L) durationError(pos)
        seconds = sumSeconds(sx - (x ^ sx), seconds, pos)
        state = 3
        if (b == '.') {
          pos += 1
          var nanoDigitWeight = 100000000
          var bs = 0
          if (pos + 9 < tail && {
            bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
            ((bs + 0x767676 | bs) & 0x808080) == 0
          } && {
            nano = ((bs * 2561 & 0xFF00FF) * 6553601 >> 16) * 1000000
            pos += 3
            bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
            nanoDigitWeight = 100000
            ((bs + 0x767676 | bs) & 0x808080) == 0
          } && {
            nano += ((bs * 2561 & 0xFF00FF) * 6553601 >> 16) * 1000
            pos += 3
            bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
            nanoDigitWeight = 100
            ((bs + 0x767676 | bs) & 0x808080) == 0
          }) {
            nano += (bs * 2561 & 0xFF00FF) * 6553601 >> 16
            pos += 3
            b = (bs >> 24).toByte
            nanoDigitWeight = 0
          } else {
            while ({
              if (pos >= tail) {
                pos = loadMoreOrError(pos)
                buf = this.buf
              }
              b = buf(pos)
              (b >= '0' && b <= '9') && nanoDigitWeight != 0
            }) {
              nano += (b - '0') * nanoDigitWeight
              nanoDigitWeight = (nanoDigitWeight * 429496730L >> 32).toInt // divide a small positive int by 10
              pos += 1
            }
          }
          if (b != 'S') nanoError(nanoDigitWeight, 'S', pos)
          nano = ((nano ^ sx) - sx).toInt
          if (nano < 0 && seconds == -9223372036854775808L) durationError(pos) // Duration.ofSeconds overflows here
        }
      } else durationError(state, pos)
      b = nextByte(pos + 1)
      b != '"'
    }) {
      if (state == 0) {
        if (b != 'T') tokensError('T', '"')
        b = nextByte(head)
      } else if (state == 3) tokenError('"')
    }
    if (nano == 0) Duration.ofSeconds(seconds)
    else Duration.ofSeconds(seconds, nano.toLong)
  }

  @inline
  private[this] def sumSeconds(s1: Long, s2: Long, pos: Int): Long = {
    val s = s1 + s2
    if (((s1 ^ s) & (s2 ^ s)) < 0) durationError(pos)
    s
  }

  private[this] def parseInstant(): Instant = {
    val year = parseInstantYearWithDash(head)
    val monthDay = parseMonthDayWithT(year, head)
    var epochSecond = epochDay(year, monthDay.toByte.toInt, monthDay >> 24) * 86400 // 86400 == seconds per day
    var pos = head
    var buf = this.buf
    var secondOfDay = 0L
    var b: Byte = 0
    if (pos + 8 < tail && {
      secondOfDay = ByteArrayAccess.getLong(buf, pos) - 0x30303A30303A3030L
      ((secondOfDay + 0x767A00767A00767DL | secondOfDay) & 0x8080FF8080FF8080L) == 0 && { // Based on the fast parsing of numbers by 8-byte words: https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130
        secondOfDay *= 2561 // Based on the fast time string to seconds conversion: https://johnnylee-sde.github.io/Fast-time-string-to-seconds/
        secondOfDay = ((secondOfDay & 0x3F00001F00L) * 1979120931962880L >>> 47) + (secondOfDay >> 56)
        secondOfDay < 86400
      }
    }) {
      b = buf(pos + 8)
      pos += 9
    } else {
      secondOfDay = parseSecondOfDay(pos)
      b = nextByte(head)
      pos = head
      buf = this.buf
    }
    epochSecond += secondOfDay
    var nano = 0
    var nanoDigitWeight = -2
    if (b == '.') {
      nanoDigitWeight = 100000000
      var bs = 0
      if (pos + 9 < tail && {
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        ((bs + 0x767676 | bs) & 0x808080) == 0
      } && {
        nano = ((bs * 2561 & 0xFF00FF) * 6553601 >> 16) * 1000000
        pos += 3
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        nanoDigitWeight = 100000
        ((bs + 0x767676 | bs) & 0x808080) == 0
      } && {
        nano += ((bs * 2561 & 0xFF00FF) * 6553601 >> 16) * 1000
        pos += 3
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        nanoDigitWeight = 100
        ((bs + 0x767676 | bs) & 0x808080) == 0
      }) {
        nano += (bs * 2561 & 0xFF00FF) * 6553601 >> 16
        pos += 4
        b = (bs >> 24).toByte
        nanoDigitWeight = 0
      } else {
        while ({
          if (pos >= tail) {
            pos = loadMoreOrError(pos)
            buf = this.buf
          }
          b = buf(pos)
          pos += 1
          (b >= '0' && b <= '9') && nanoDigitWeight != 0
        }) {
          nano += (b - '0') * nanoDigitWeight
          nanoDigitWeight = (nanoDigitWeight * 429496730L >> 32).toInt // divide a small positive int by 10
        }
      }
    }
    if (b == 'Z') nextByteOrError('"', pos)
    else if (b == '-' || b == '+') {
      var offsetTotal = 0
      if (pos + 7 < tail && {
        val bs = ByteArrayAccess.getLong(buf, pos)
        offsetTotal = (((bs & 0xF07000F01L) * 2561 & 0x3F00001F00L) * 1979120931962880L >>> 47).toInt // Based on the fast time string to seconds conversion: https://johnnylee-sde.github.io/Fast-time-string-to-seconds/
        (bs + 0x60A00060EL & 0xFFF0F0FFF0F0L) == 0x2230303A3030L && // Based on the fast checking of string for digits by 8-byte words: https://github.com/simdjson/simdjson/blob/7e1893db428936e13457ba0e9a5aac0cdfb7bc15/include/simdjson/generic/numberparsing.h#L344
          (bs & 0xFFF0F0FFF0F0L) == 0x2230303A3030L && offsetTotal <= 64800 // 64800 == 18 * 60 * 60
      }) head = pos + 6
      else offsetTotal = parseOffsetTotalWithDoubleQuotes(pos)
      if (b == '-') epochSecond += offsetTotal
      else epochSecond -= offsetTotal
    } else timeError(nanoDigitWeight, pos - 1)
    if (epochSecond < -31557014167219200L || epochSecond > 31556889864403199L) timezoneOffsetError(head - 2) // out of the range from Instant.MIN to Instant.MAX because of the offset
    if (nano == 0) Instant.ofEpochSecond(epochSecond)
    else Instant.ofEpochSecond(epochSecond, nano.toLong)
  }

  @noinline
  private[this] def parseSecondOfDay(pos: Int): Int =
    parseHourWithColon(pos) * 3600 + parseMinuteWithColon(head) * 60 + parseSecond(head)

  private[this] def parseLocalDate(): LocalDate = {
    val year = parseYearWithByte('-', head)
    var month, day = 0
    val pos = head
    if (pos + 7 < tail && {
      val bs = ByteArrayAccess.getLong(buf, pos)
      (bs + 0x60C00060EL & 0xFFF0F0FFF0F0L) == 0x2230302D3030L && (bs & 0xFFF0F0FFF0F0L) == 0x2230302D3030L && { // Based on the fast checking of string for digits by 8-byte words: https://github.com/simdjson/simdjson/blob/7e1893db428936e13457ba0e9a5aac0cdfb7bc15/include/simdjson/generic/numberparsing.h#L344
        val monthDay = ((bs & 0xF03000F01L) * 2561 >> 8).toInt
        month = monthDay.toByte.toInt
        day = monthDay >> 24
        (month >= 1 && month <= 12) && day != 0 && (day <= 28 || day <= maxDayForYearMonth(year, month))
      }
    }) head = pos + 6
    else {
      month = parseMonthWithByte('-', pos)
      day = parseDayWithByte(year, month, '"', head)
    }
    LocalDate.of(year, month, day)
  }

  private[this] def parseLocalDateTime(): LocalDateTime = {
    val year = parseYearWithByte('-', head)
    val monthDay = parseMonthDayWithT(year, head)
    var pos = head
    var buf = this.buf
    var hour, minute, second = 0
    var b: Byte = 0
    if (pos + 8 < tail && {
      var dec = ByteArrayAccess.getLong(buf, pos) - 0x30303A30303A3030L
      val m = (dec + 0x767A00767A00767DL | dec) & 0x8080FF8080FF8080L
      dec *= 2561
      hour = (dec >> 8).toByte.toInt
      minute = (dec >> 32).toByte.toInt
      m == 0 && { // Based on the fast parsing of numbers by 8-byte words: https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130
        pos += 8
        second = (dec >> 56).toInt
        hour < 24
      } || m << 16 == 0xE800000000000000L && {
        pos += 5
        hour < 24
      }
    }) {
      b = buf(pos)
      pos += 1
    } else {
      hour = parseHourWithColon(head)
      minute = parseMinute(head)
      b = nextByte(head)
      if (b == ':') {
        second = parseSecond(head)
        b = nextByte(head)
      } else if (b != '"') tokensError(':', '"')
      pos = head
      buf = this.buf
    }
    var nano = 0
    if (b == '.') {
      var nanoDigitWeight = 100000000
      var bs = 0
      if (pos + 9 < tail && {
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        ((bs + 0x767676 | bs) & 0x808080) == 0
      } && {
        nano = ((bs * 2561 & 0xFF00FF) * 6553601 >> 16) * 1000000
        pos += 3
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        nanoDigitWeight = 100000
        ((bs + 0x767676 | bs) & 0x808080) == 0
      } && {
        nano += ((bs * 2561 & 0xFF00FF) * 6553601 >> 16) * 1000
        pos += 3
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        nanoDigitWeight = 100
        ((bs + 0x767676 | bs) & 0x808080) == 0
      }) {
        nano += (bs * 2561 & 0xFF00FF) * 6553601 >> 16
        pos += 4
        b = (bs >> 24).toByte
        nanoDigitWeight = 0
      } else {
        while ({
          if (pos >= tail) {
            pos = loadMoreOrError(pos)
            buf = this.buf
          }
          b = buf(pos)
          pos += 1
          (b >= '0' && b <= '9') && nanoDigitWeight != 0
        }) {
          nano += (b - '0') * nanoDigitWeight
          nanoDigitWeight = (nanoDigitWeight * 429496730L >> 32).toInt // divide a small positive int by 10
        }
      }
      if (b != '"') nanoError(nanoDigitWeight, '"', pos - 1)
    } else if (b != '"') tokensError('.', '"', pos - 1)
    head = pos
    LocalDateTime.of(year, monthDay.toByte.toInt, monthDay >> 24, hour, minute, second, nano)
  }

  private[this] def parseLocalTime(): LocalTime = {
    var pos = head
    var buf = this.buf
    var hour, minute, second = 0
    var b: Byte = 0
    if (pos + 8 < tail && {
      var dec = ByteArrayAccess.getLong(buf, pos) - 0x30303A30303A3030L
      val m = (dec + 0x767A00767A00767DL | dec) & 0x8080FF8080FF8080L
      dec *= 2561
      hour = (dec >> 8).toByte.toInt
      minute = (dec >> 32).toByte.toInt
      m == 0 && { // Based on the fast parsing of numbers by 8-byte words: https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130
        pos += 8
        second = (dec >> 56).toInt
        hour < 24
      } || m << 16 == 0xE800000000000000L && {
        pos += 5
        hour < 24
      }
    }) {
      b = buf(pos)
      pos += 1
    } else {
      hour = parseHourWithColon(head)
      minute = parseMinute(head)
      b = nextByte(head)
      if (b == ':') {
        second = parseSecond(head)
        b = nextByte(head)
      } else if (b != '"') tokensError(':', '"')
      pos = head
      buf = this.buf
    }
    var nano = 0
    if (b == '.') {
      var nanoDigitWeight = 100000000
      var bs = 0
      if (pos + 9 < tail && {
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        ((bs + 0x767676 | bs) & 0x808080) == 0
      } && {
        nano = ((bs * 2561 & 0xFF00FF) * 6553601 >> 16) * 1000000
        pos += 3
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        nanoDigitWeight = 100000
        ((bs + 0x767676 | bs) & 0x808080) == 0
      } && {
        nano += ((bs * 2561 & 0xFF00FF) * 6553601 >> 16) * 1000
        pos += 3
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        nanoDigitWeight = 100
        ((bs + 0x767676 | bs) & 0x808080) == 0
      }) {
        nano += (bs * 2561 & 0xFF00FF) * 6553601 >> 16
        pos += 4
        b = (bs >> 24).toByte
        nanoDigitWeight = 0
      } else {
        while ({
          if (pos >= tail) {
            pos = loadMoreOrError(pos)
            buf = this.buf
          }
          b = buf(pos)
          pos += 1
          (b >= '0' && b <= '9') && nanoDigitWeight != 0
        }) {
          nano += (b - '0') * nanoDigitWeight
          nanoDigitWeight = (nanoDigitWeight * 429496730L >> 32).toInt // divide a small positive int by 10
        }
      }
      if (b != '"') nanoError(nanoDigitWeight, '"', pos - 1)
    } else if (b != '"') tokensError('.', '"', pos - 1)
    head = pos
    LocalTime.of(hour, minute, second, nano)
  }

  @tailrec
  private[this] def parseMonthDay(pos: Int): MonthDay =
    if (pos + 7 < tail) {
      val bs = ByteArrayAccess.getLong(buf, pos) - 0x2230302D30302D2DL
      val monthDay = (bs * 2561 >> 24).toInt
      val month = monthDay.toByte.toInt
      val day = monthDay >> 24
      head = pos + 8
      if (((bs + 0x767C00767E0000L | bs) & 0xFF8080FF8080FFFFL) != 0) monthDayError(pos) // Based on the fast parsing of numbers by 8-byte words: https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130
      if (month < 1 || month > 12) monthError(pos + 3)
      if (day == 0 || (day > 28 && day > maxDayForMonth(month))) dayError(pos + 6)
      MonthDay.of(month, day)
    } else parseMonthDay(loadMoreOrError(pos))

  private[this] def parseMonthDayWithT(year: Int, pos: Int): Int = {
    var monthDay = 0
    if (pos + 7 < tail && {
      val bs = ByteArrayAccess.getLong(buf, pos)
      (bs + 0x60C00060EL & 0xFFF0F0FFF0F0L) == 0x5430302D3030L && (bs & 0xFFF0F0FFF0F0L) == 0x5430302D3030L && { // Based on the fast checking of string for digits by 8-byte words: https://github.com/simdjson/simdjson/blob/7e1893db428936e13457ba0e9a5aac0cdfb7bc15/include/simdjson/generic/numberparsing.h#L344
        monthDay = ((bs & 0xF03000F01L) * 2561 >> 8).toInt
        val month = monthDay.toByte.toInt
        val day = monthDay >> 24
        (month >= 1 && month <= 12) && day != 0 && (day <= 28 || day <= maxDayForYearMonth(year, month))
      }
    }) {
      head = pos + 6
      monthDay
    } else {
      val month = parseMonthWithByte('-', pos)
      parseDayWithByte(year, month, 'T', head) << 24 | month
    }
  }

  private[this] def parseOffsetDateTime(): OffsetDateTime = {
    val year = parseYearWithByte('-', head)
    val monthDay = parseMonthDayWithT(year, head)
    var pos = head
    var buf = this.buf
    var hour, minute, second = 0
    var b: Byte = 0
    var nanoDigitWeight = -1
    if (pos + 8 < tail && {
      var dec = ByteArrayAccess.getLong(buf, pos) - 0x30303A30303A3030L
      val m = (dec + 0x767A00767A00767DL | dec) & 0x8080FF8080FF8080L
      dec *= 2561
      hour = (dec >> 8).toByte.toInt
      minute = (dec >> 32).toByte.toInt
      m == 0 && { // Based on the fast parsing of numbers by 8-byte words: https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130
        pos += 8
        second = (dec >> 56).toInt
        nanoDigitWeight = -2
        hour < 24
      } || m << 24 == 0 && m << 16 != 0 && {
        pos += 5
        hour < 24
      }
    }) {
      b = buf(pos)
      pos += 1
    } else {
      hour = parseHourWithColon(head)
      minute = parseMinute(head)
      b = nextByte(head)
      if (b == ':') {
        nanoDigitWeight = -2
        second = parseSecond(head)
        b = nextByte(head)
      }
      pos = head
      buf = this.buf
    }
    var nano = 0
    if (nanoDigitWeight == -2 && b == '.') {
      nanoDigitWeight = 100000000
      var bs = 0
      if (pos + 9 < tail && {
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        ((bs + 0x767676 | bs) & 0x808080) == 0
      } && {
        nano = ((bs * 2561 & 0xFF00FF) * 6553601 >> 16) * 1000000
        pos += 3
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        nanoDigitWeight = 100000
        ((bs + 0x767676 | bs) & 0x808080) == 0
      } && {
        nano += ((bs * 2561 & 0xFF00FF) * 6553601 >> 16) * 1000
        pos += 3
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        nanoDigitWeight = 100
        ((bs + 0x767676 | bs) & 0x808080) == 0
      }) {
        nano += (bs * 2561 & 0xFF00FF) * 6553601 >> 16
        pos += 4
        b = (bs >> 24).toByte
        nanoDigitWeight = 0
      } else {
        while ({
          if (pos >= tail) {
            pos = loadMoreOrError(pos)
            buf = this.buf
          }
          b = buf(pos)
          pos += 1
          (b >= '0' && b <= '9') && nanoDigitWeight != 0
        }) {
          nano += (b - '0') * nanoDigitWeight
          nanoDigitWeight = (nanoDigitWeight * 429496730L >> 32).toInt // divide a small positive int by 10
        }
      }
    }
    val zoneOffset =
      if (b == 'Z') {
        nextByteOrError('"', pos)
        ZoneOffset.UTC
      } else if (b == '-' || b == '+') {
        var offsetTotal = 0
        if (pos + 7 < tail && {
          val bs = ByteArrayAccess.getLong(buf, pos)
          offsetTotal = (((bs & 0xF07000F01L) * 2561 & 0x3F00001F00L) * 1979120931962880L >>> 47).toInt // Based on the fast time string to seconds conversion: https://johnnylee-sde.github.io/Fast-time-string-to-seconds/
          (bs + 0x60A00060EL & 0xFFF0F0FFF0F0L) == 0x2230303A3030L && // Based on the fast checking of string for digits by 8-byte words: https://github.com/simdjson/simdjson/blob/7e1893db428936e13457ba0e9a5aac0cdfb7bc15/include/simdjson/generic/numberparsing.h#L344
            (bs & 0xFFF0F0FFF0F0L) == 0x2230303A3030L && offsetTotal <= 64800 // 64800 == 18 * 60 * 60
        }) head = pos + 6
        else offsetTotal = parseOffsetTotalWithDoubleQuotes(pos)
        toZoneOffset(b, offsetTotal)
      } else timeError(nanoDigitWeight, pos - 1)
    OffsetDateTime.of(year, monthDay.toByte.toInt, monthDay >> 24, hour, minute, second, nano, zoneOffset)
  }

  private[this] def parseOffsetTime(): OffsetTime = {
    var pos = head
    var buf = this.buf
    var hour, minute, second = 0
    var b: Byte = 0
    var nanoDigitWeight = -1
    if (pos + 8 < tail && {
      var dec = ByteArrayAccess.getLong(buf, pos) - 0x30303A30303A3030L
      val m = (dec + 0x767A00767A00767DL | dec) & 0x8080FF8080FF8080L
      dec *= 2561
      hour = (dec >> 8).toByte.toInt
      minute = (dec >> 32).toByte.toInt
      m == 0 && { // Based on the fast parsing of numbers by 8-byte words: https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130
        pos += 8
        second = (dec >> 56).toInt
        nanoDigitWeight = -2
        hour < 24
      } || m << 24 == 0 && m << 16 != 0 && {
        pos += 5
        hour < 24
      }
    }) {
      b = buf(pos)
      pos += 1
    } else {
      hour = parseHourWithColon(head)
      minute = parseMinute(head)
      b = nextByte(head)
      if (b == ':') {
        nanoDigitWeight = -2
        second = parseSecond(head)
        b = nextByte(head)
      }
      pos = head
      buf = this.buf
    }
    var nano = 0
    if (nanoDigitWeight == -2 && b == '.') {
      nanoDigitWeight = 100000000
      var bs = 0
      if (pos + 9 < tail && {
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        ((bs + 0x767676 | bs) & 0x808080) == 0
      } && {
        nano = ((bs * 2561 & 0xFF00FF) * 6553601 >> 16) * 1000000
        pos += 3
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        nanoDigitWeight = 100000
        ((bs + 0x767676 | bs) & 0x808080) == 0
      } && {
        nano += ((bs * 2561 & 0xFF00FF) * 6553601 >> 16) * 1000
        pos += 3
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        nanoDigitWeight = 100
        ((bs + 0x767676 | bs) & 0x808080) == 0
      }) {
        nano += (bs * 2561 & 0xFF00FF) * 6553601 >> 16
        pos += 4
        b = (bs >> 24).toByte
        nanoDigitWeight = 0
      } else {
        while ({
          if (pos >= tail) {
            pos = loadMoreOrError(pos)
            buf = this.buf
          }
          b = buf(pos)
          pos += 1
          (b >= '0' && b <= '9') && nanoDigitWeight != 0
        }) {
          nano += (b - '0') * nanoDigitWeight
          nanoDigitWeight = (nanoDigitWeight * 429496730L >> 32).toInt // divide a small positive int by 10
        }
      }
    }
    val zoneOffset =
      if (b == 'Z') {
        nextByteOrError('"', pos)
        ZoneOffset.UTC
      } else if (b == '-' || b == '+') {
        var offsetTotal = 0
        if (pos + 7 < tail && {
          val bs = ByteArrayAccess.getLong(buf, pos)
          offsetTotal = (((bs & 0xF07000F01L) * 2561 & 0x3F00001F00L) * 1979120931962880L >>> 47).toInt // Based on the fast time string to seconds conversion: https://johnnylee-sde.github.io/Fast-time-string-to-seconds/
          (bs + 0x60A00060EL & 0xFFF0F0FFF0F0L) == 0x2230303A3030L && // Based on the fast checking of string for digits by 8-byte words: https://github.com/simdjson/simdjson/blob/7e1893db428936e13457ba0e9a5aac0cdfb7bc15/include/simdjson/generic/numberparsing.h#L344
            (bs & 0xFFF0F0FFF0F0L) == 0x2230303A3030L && offsetTotal <= 64800 // 64800 == 18 * 60 * 60
        }) head = pos + 6
        else offsetTotal = parseOffsetTotalWithDoubleQuotes(pos)
        toZoneOffset(b, offsetTotal)
      } else timeError(nanoDigitWeight, pos - 1)
    OffsetTime.of(hour, minute, second, nano, zoneOffset)
  }

  private[this] def parsePeriod(): Period = {
    var b = nextByte(head)
    var s = 0
    if (b == '-') {
      b = nextByte(head)
      s = -1
    }
    if (b != 'P') durationOrPeriodStartError(s)
    b = nextByte(head)
    var years, months, days, state = 0
    while ({
      var sx = s
      if (b == '-') {
        b = nextByte(head)
        sx = ~sx
      }
      if (b < '0' || b > '9') durationOrPeriodDigitError(s, sx, state)
      var x = '0' - b
      var pos = head
      var buf = this.buf
      while ((pos < tail || {
        pos = loadMore(pos)
        buf = this.buf
        pos < tail
      }) && {
        b = buf(pos)
        b >= '0' && b <= '9'
      }) {
        if (x < -214748364 || {
          x = x * 10 + ('0' - b)
          x > 0
        }) periodError(pos)
        pos += 1
      }
      x = sx - (x ^ sx)
      if ((sx | x) == -2147483648) periodError(pos)
      if (b == 'Y' && state <= 0) {
        years = x
        state = 1
      } else if (b == 'M' && state <= 1) {
        months = x
        state = 2
      } else if (b == 'W' && state <= 2) {
        if (x < -306783378 || x > 306783378) periodError(pos)
        days = x * 7
        state = 3
      } else if (b == 'D') {
        val ds = x.toLong + days
        days = ds.toInt
        state = 4
        if (ds != days) periodError(pos)
      } else periodError(state, pos)
      b = nextByte(pos + 1)
      b != '"'
    }) {
      if (state == 4) tokenError('"')
    }
    Period.of(years, months, days)
  }

  private[this] def parseYearMonth(pos: Int): YearMonth = {
    var year, month = 0
    if (pos + 7 < tail && {
      var yearMonth = ByteArrayAccess.getLong(buf, pos) - 0x2230302D30303030L
      ((yearMonth + 0x767E0076767676L | yearMonth) & 0xFF8080FF80808080L) == 0 && { // Based on the fast parsing of numbers by 8-byte words: https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130
        yearMonth *= 2561
        year = (yearMonth.toInt >> 8 & 0xFF00FF) * 6553601 >> 16
        month = (yearMonth >> 48).toByte.toInt
        month >= 1 && month <= 12
      }
    }) head = pos + 8
    else {
      year = parseYearWithByte('-', pos)
      month = parseMonthWithByte('"', head)
    }
    YearMonth.of(year, month)
  }

  private[this] def parseZonedDateTime(): ZonedDateTime = {
    val year = parseYearWithByte('-', head)
    val monthDay = parseMonthDayWithT(year, head)
    var pos = head
    var buf = this.buf
    var hour, minute, second = 0
    var b: Byte = 0
    var nanoDigitWeight = -1
    if (pos + 8 < tail && {
      var dec = ByteArrayAccess.getLong(buf, pos) - 0x30303A30303A3030L
      val m = (dec + 0x767A00767A00767DL | dec) & 0x8080FF8080FF8080L
      dec *= 2561
      hour = (dec >> 8).toByte.toInt
      minute = (dec >> 32).toByte.toInt
      m == 0 && { // Based on the fast parsing of numbers by 8-byte words: https://github.com/wrandelshofer/FastDoubleParser/blob/0903817a765b25e654f02a5a9d4f1476c98a80c9/src/main/java/ch.randelshofer.fastdoubleparser/ch/randelshofer/fastdoubleparser/FastDoubleSimd.java#L114-L130
        pos += 8
        second = (dec >> 56).toInt
        nanoDigitWeight = -2
        hour < 24
      } || m << 24 == 0 && m << 16 != 0 && {
        pos += 5
        hour < 24
      }
    }) {
      b = buf(pos)
      pos += 1
    } else {
      hour = parseHourWithColon(head)
      minute = parseMinute(head)
      b = nextByte(head)
      if (b == ':') {
        nanoDigitWeight = -2
        second = parseSecond(head)
        b = nextByte(head)
      }
      pos = head
      buf = this.buf
    }
    var nano = 0
    if (nanoDigitWeight == -2 && b == '.') {
      nanoDigitWeight = 100000000
      var bs = 0
      if (pos + 9 < tail && {
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        ((bs + 0x767676 | bs) & 0x808080) == 0
      } && {
        nano = ((bs * 2561 & 0xFF00FF) * 6553601 >> 16) * 1000000
        pos += 3
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        nanoDigitWeight = 100000
        ((bs + 0x767676 | bs) & 0x808080) == 0
      } && {
        nano += ((bs * 2561 & 0xFF00FF) * 6553601 >> 16) * 1000
        pos += 3
        bs = ByteArrayAccess.getInt(buf, pos) - 0x303030
        nanoDigitWeight = 100
        ((bs + 0x767676 | bs) & 0x808080) == 0
      }) {
        nano += (bs * 2561 & 0xFF00FF) * 6553601 >> 16
        pos += 4
        b = (bs >> 24).toByte
        nanoDigitWeight = 0
      } else {
        while ({
          if (pos >= tail) {
            pos = loadMoreOrError(pos)
            buf = this.buf
          }
          b = buf(pos)
          pos += 1
          (b >= '0' && b <= '9') && nanoDigitWeight != 0
        }) {
          nano += (b - '0') * nanoDigitWeight
          nanoDigitWeight = (nanoDigitWeight * 429496730L >> 32).toInt // divide a small positive int by 10
        }
      }
    }
    val localDateTime = LocalDateTime.of(year, monthDay.toByte.toInt, monthDay >> 24, hour, minute, second, nano)
    val zoneOffset =
      if (b == 'Z') {
        b = nextByte(pos)
        ZoneOffset.UTC
      } else if (b == '-' || b == '+') {
        val sb = b
        nanoDigitWeight = -3
        var offsetTotal = 0
        if (pos + 7 < tail && {
          val bs = ByteArrayAccess.getLong(buf, pos)
          offsetTotal = (((bs & 0xF07000F01L) * 2561 & 0x3F00001F00L) * 1979120931962880L >>> 47).toInt // Based on the fast time string to seconds conversion: https://johnnylee-sde.github.io/Fast-time-string-to-seconds/
          b = (bs >> 40).toByte
          (bs + 0x60A00060EL & 0xF0F0FFF0F0L) == 0x30303A3030L && // Based on the fast checking of string for digits by 8-byte words: https://github.com/simdjson/simdjson/blob/7e1893db428936e13457ba0e9a5aac0cdfb7bc15/include/simdjson/generic/numberparsing.h#L344
            (bs & 0xF0F0FFF0F0L) == 0x30303A3030L && b != ':' && offsetTotal <= 64800 // 64800 == 18 * 60 * 60
        }) head = pos + 6
        else {
          offsetTotal = parseOffsetHour(pos) * 3600
          b = nextByte(head)
          if (b == ':') {
            offsetTotal += parseOffsetMinute(head) * 60
            b = nextByte(head)
            if (b == ':') {
              nanoDigitWeight = -4
              offsetTotal += parseOffsetSecond(head)
              b = nextByte(head)
            }
          }
          if (offsetTotal > 64800) timezoneOffsetError(head - 2) // 64800 == 18 * 60 * 60
        }
        toZoneOffset(sb, offsetTotal)
      } else timeError(nanoDigitWeight, pos - 1)
    if (b == '"') ZonedDateTime.ofLocal(localDateTime, zoneOffset, null)
    else if (b == '[') {
      pos = head
      buf = this.buf
      var from = pos
      val oldMark = mark
      val newMark =
        if (oldMark < 0) from
        else oldMark
      mark = newMark
      var hash, bs = 0L
      while ((pos + 7 < tail || {
        bs = 0L
        while ({
          if (pos >= tail) {
            pos = loadMoreOrError(pos)
            buf = this.buf
          }
          b = buf(pos)
          pos += 1
          b != ']'
        }) {
          bs >>>= 8
          bs |= b.toLong << 56
          if (bs.toByte != 0) {
            hash = (hash << 5) - hash + bs
            bs = 0
          }
        }
        if (bs != 0) hash = (hash << 5) - hash + bs
        false
      }) && {
        bs = ByteArrayAccess.getLong(buf, pos)
        val m = ((bs ^ 0x5D5D5D5D5D5D5D5DL) - 0x0101010101010101L) & ~bs & 0x8080808080808080L
        m == 0 || {
          val offset = java.lang.Long.numberOfTrailingZeros(m) >> 3
          pos += offset + 1
          if (offset > 0) {
            bs <<= -offset << 3
            hash = (hash << 5) - hash + bs
          }
          false
        }
      }) {
        hash = (hash << 5) - hash + bs
        pos += 8
      }
      if (mark == 0) from -= newMark
      if (mark > oldMark) mark = oldMark
      var k = zoneIdKey
      if (k eq null) {
        k = new Key
        zoneIdKey = k
      }
      k.set(((hash >> 32) ^ hash).toInt, buf, from, pos - 1)
      val zoneId = getZoneId(k, pos)
      if (pos >= tail) {
        pos = loadMoreOrError(pos)
        buf = this.buf
      }
      if (buf(pos) != '"') tokenError('"', pos)
      head = pos + 1
      if (Math.abs(year) == 999999999) checkZonedDateTimeRange(localDateTime, zoneOffset, zoneId, pos) // only boundary years can overflow
      ZonedDateTime.ofInstant(localDateTime, zoneOffset, zoneId)
    } else zonedDateTimeError(nanoDigitWeight)
  }

  // The reused key is cleared after lookups to avoid retaining of the parsed buffer
  @inline
  private[this] def getZoneId(k: Key, pos: Int): ZoneId = {
    val zoneId = zoneIds.get(k)
    if (zoneId eq null) toZoneId(k, pos)
    else {
      k.clear()
      zoneId
    }
  }

  @noinline
  private[this] def toZoneId(k: Key, pos: Int): ZoneId =
    try {
      val zoneId = ZoneId.of(k.toString)
      val normalizedZoneId = zoneId.normalized
      if (!normalizedZoneId.isInstanceOf[ZoneOffset] ||
        (Math.abs(normalizedZoneId.asInstanceOf[ZoneOffset].getTotalSeconds) * 37283 & 0x1FF8000) == 0) { // cache offsets that are divisible by 900 seconds
        zoneIds.put(k.copy, zoneId)
      }
      return zoneId
    } catch {
      case ex: DateTimeException => timezoneError(ex, pos)
    } finally k.clear()

  // Checks that the instant converted to the local date-time of the zone is in the range of `LocalDateTime` values like
  // `ZonedDateTime.ofInstant` does, to throw a parse exception instead of `DateTimeException` for out of range values
  @noinline
  private[this] def checkZonedDateTimeRange(localDateTime: LocalDateTime, zoneOffset: ZoneOffset, zoneId: ZoneId,
                                            pos: Int): Unit = {
    val epochSecond = localDateTime.toEpochSecond(zoneOffset)
    // Zone rules of far future years repeat with 400-year cycles of the Gregorian calendar, so get the offset for the
    // year 9999 instead of the year 999999999 to avoid `DateTimeException` from `ZoneRules.getOffset` of JDK 8/11
    val shift =
      if (epochSecond > 0) 31556636430480000L // 2499975 cycles of 12622780800 seconds (146097 days)
      else 0L
    val localSecond = epochSecond + zoneId.getRules.getOffset(Instant.ofEpochSecond(epochSecond - shift)).getTotalSeconds
    if (localSecond < -31557014135596800L || localSecond > 31556889832780799L) { // LocalDateTime.MIN and LocalDateTime.MAX
      decodeError("illegal date-time", pos - 1)
    }
  }

  private[this] def parseZoneOffset(): ZoneOffset = {
    val b = nextByte(head)
    val pos = head
    if (b == 'Z') {
      nextByteOrError('"', pos)
      ZoneOffset.UTC
    } else if (b == '-' || b == '+') {
      var offsetTotal = 0
      if (pos + 7 < tail && {
        val bs = ByteArrayAccess.getLong(buf, pos)
        offsetTotal = (((bs & 0xF07000F01L) * 2561 & 0x3F00001F00L) * 1979120931962880L >>> 47).toInt // Based on the fast time string to seconds conversion: https://johnnylee-sde.github.io/Fast-time-string-to-seconds/
        (bs + 0x60A00060EL & 0xFFF0F0FFF0F0L) == 0x2230303A3030L && // Based on the fast checking of string for digits by 8-byte words: https://github.com/simdjson/simdjson/blob/7e1893db428936e13457ba0e9a5aac0cdfb7bc15/include/simdjson/generic/numberparsing.h#L344
          (bs & 0xFFF0F0FFF0F0L) == 0x2230303A3030L && offsetTotal <= 64800 // 64800 == 18 * 60 * 60
      }) head = pos + 6
      else offsetTotal = parseOffsetTotalWithDoubleQuotes(pos)
      toZoneOffset(b, offsetTotal)
    } else decodeError("expected '+' or '-' or 'Z'")
  }

  @noinline
  private[this] def parseOffsetTotalWithDoubleQuotes(pos: Int): Int = {
    var offsetTotal = parseOffsetHour(pos) * 3600
    var b = nextByte(head)
    if (b == ':' && {
      offsetTotal += parseOffsetMinute(head) * 60
      b = nextByte(head)
      b == ':'
    }) offsetTotal += parseOffsetSecondWithDoubleQuotes(head)
    else if (b != '"') tokensError(':', '"')
    if (offsetTotal > 64800) timezoneOffsetError(head - 2) // 64800 == 18 * 60 * 60
    offsetTotal
  }

  @noinline
  private[this] def parseOffsetTotal(pos: Int): Int = {
    var offsetTotal = parseOffsetHour(pos) * 3600
    if (hasRemaining()) {
      var b = nextByte(head)
      if (b != ':') rollbackToken()
      else {
        offsetTotal += parseOffsetMinute(head) * 60
        if (hasRemaining()) {
          b = nextByte(head)
          if (b != ':') rollbackToken()
          else offsetTotal += parseOffsetSecond(head)
        }
      }
    }
    if (offsetTotal > 64800) timezoneOffsetError() // 64800 == 18 * 60 * 60
    offsetTotal
  }

  private[this] def toZoneOffset(sb: Byte, offsetTotal: Int): ZoneOffset = {
    var qp = offsetTotal * 37283
    val s = '+' - sb >> 31
    if ((qp & 0x1FF8000) == 0) { // check if offsetTotal divisible by 900
      qp = ((qp >>> 25) ^ s) - s + 72 // divide offsetTotal by 900
      var zoneOffset = zoneOffsets(qp)
      if (zoneOffset eq null) {
        zoneOffset = ZoneOffset.ofTotalSeconds((offsetTotal ^ s) - s)
        zoneOffsets(qp) = zoneOffset
      }
      zoneOffset
    } else ZoneOffset.ofTotalSeconds((offsetTotal ^ s) - s)
  }

  @inline
  private[this] def epochDay(year: Int, month: Int, day: Int): Long =
    year * 365L + ((year + 3 >> 2) - {
      val cp = year * 1374389535L
      if (year < 0) (cp >> 37) - (cp >> 39) // year / 100 - year / 400
      else (cp + 136064563965L >> 37) - (cp + 548381424465L >> 39) // (year + 99) / 100 - (year + 399) / 400
    }.toInt + (month * 1002277 - 988622 >> 15) + // (month * 367 - 362) / 12
      (if (month <= 2) -719529
      else if (isLeap(year)) -719530
      else -719531) + day) // 719528 == days from 0000-01-01 to 1970-01-01, plus 1..3 days to correct the month formula and the 1-based day

  @noinline
  private[this] def maxDayForYearMonth(year: Int, month: Int): Int =
    if (month != 2) month >> 3 ^ (month | 0x1E)
    else if (isLeap(year)) 29
    else 28

  @noinline
  private[this] def maxDayForMonth(month: Int): Int =
    if (month != 2) month >> 3 ^ (month | 0x1E)
    else 29

  @noinline
  private[this] def isLeap(year: Int): Boolean =
    (year & 0x3) == 0 && (year * -1030792151 - 2061584303 > -1975684958 || (year & 0xF) == 0) // year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)

  @noinline
  private[this] def fourDigitYearWithByteError(t: Byte, pos: Int, y: Int): Nothing = {
    val m = (y + 0x76767676 | y) & 0x80808080
    if (m == 0) tokenError(t, pos + 4)
    else if (m.toByte != 0) decodeError("expected '-' or '+' or digit", pos)
    else digitError((java.lang.Integer.numberOfTrailingZeros(m) >> 3) + pos)
  }

  @noinline
  private[this] def fourDigitYearError(pos: Int, y: Int): Nothing = {
    val m = (y + 0x76767676 | y) & 0x80808080
    if (m.toByte != 0) decodeError("expected '-' or '+' or digit", pos)
    else digitError((java.lang.Integer.numberOfTrailingZeros(m) >> 3) + pos)
  }

  @noinline
  private[this] def digitError(pos: Int): Nothing = decodeError("expected digit", pos)

  @noinline
  private[this] def periodError(pos: Int): Nothing = decodeError("illegal period", pos)

  @noinline
  private[this] def periodError(state: Int, pos: Int): Nothing = decodeError(state match {
    case 0 => "expected 'Y' or 'M' or 'W' or 'D' or digit"
    case 1 => "expected 'M' or 'W' or 'D' or digit"
    case 2 => "expected 'W' or 'D' or digit"
    case _ => "expected 'D' or digit"
  }, pos)

  @noinline
  private[this] def durationOrPeriodStartError(s: Int): Nothing = decodeError {
    if (s < 0) "expected 'P'"
    else "expected 'P' or '-'"
  }

  @noinline
  private[this] def durationOrPeriodDigitError(s: Int, sx: Int, state: Int): Nothing = decodeError {
    if ((s ^ sx) < 0) "expected digit"
    else if (state <= 0) "expected '-' or digit"
    else "expected '\"' or '-' or digit"
  }

  @noinline
  private[this] def durationOrPeriodDigitError2(s: Int, sx: Int, state: Int): Nothing = decodeError {
    if ((s ^ sx) < 0) "expected digit"
    else "expected '-' or digit"
  }

  @noinline
  private[this] def durationError(pos: Int): Nothing = decodeError("illegal duration", pos)

  @noinline
  private[this] def durationError(state: Int, pos: Int): Nothing = decodeError(state match {
    case -1 => "expected 'D' or digit"
    case 0 => "expected 'H' or 'M' or 'S' or '.' or digit"
    case 1 => "expected 'M' or 'S' or '.' or digit"
    case _ => "expected 'S' or '.' or digit"
  }, pos)

  @noinline
  private[this] def yearError(t: Byte, maxDigits: Int, pos: Int, b: Byte, yearDigits: Int): Nothing = {
    if (b != '-' && yearDigits == 4) digitError(pos)
    if (yearDigits == maxDigits) tokenError(t, pos)
    tokenOrDigitError(t, pos)
  }

  @noinline
  private[this] def yearError(pos: Int): Nothing = decodeError("illegal year", pos)

  @noinline
  private[this] def monthDayError(pos: Int): Nothing = {
    val buf = this.buf
    if (buf(pos) != '-') tokenError('-', pos)
    if (buf(pos + 1) != '-') tokenError('-', pos + 1)
    val b3 = buf(pos + 2)
    val b4 = buf(pos + 3)
    if (b3 < '0' || b3 > '9') digitError(pos + 2)
    if (b4 < '0' || b4 > '9') digitError(pos + 3)
    if (buf(pos + 4) != '-') tokenError('-', pos + 4)
    val b6 = buf(pos + 5)
    val b7 = buf(pos + 6)
    if (b6 < '0' || b6 > '9') digitError(pos + 5)
    if (b7 < '0' || b7 > '9') digitError(pos + 6)
    if (buf(pos + 7) != '"') tokenError('"', pos + 7)
    if (b3 > '1') monthError(pos + 3)
    dayError(pos + 6)
  }

  @noinline
  private[this] def monthError(pos: Int): Nothing = decodeError("illegal month", pos)

  @noinline
  private[this] def dayError(pos: Int): Nothing = decodeError("illegal day", pos)

  @noinline
  private[this] def hourError(pos: Int): Nothing = decodeError("illegal hour", pos)

  @noinline
  private[this] def minuteError(pos: Int): Nothing = decodeError("illegal minute", pos)

  @noinline
  private[this] def secondError(pos: Int): Nothing = decodeError("illegal second", pos)

  @noinline
  private[this] def nanoError(nanoDigitWeight: Int, t: Byte, pos: Int): Nothing =
    if (nanoDigitWeight == 0) tokenError(t, pos)
    else tokenOrDigitError(t, pos)

  @noinline
  private[this] def timeError(nanoDigitWeight: Int, pos: Int): Nothing = decodeError({
    if (nanoDigitWeight == -2) "expected '.' or '+' or '-' or 'Z'"
    else if (nanoDigitWeight == -1) "expected ':' or '+' or '-' or 'Z'"
    else if (nanoDigitWeight == 0) "expected '+' or '-' or 'Z'"
    else "expected '+' or '-' or 'Z' or digit"
  }, pos)

  @noinline
  private[this] def timezoneError(ex: DateTimeException, pos: Int): Nothing = decodeError("illegal timezone", pos - 1, ex)

  @noinline
  private[this] def timezoneOffsetError(): Nothing = decodeError("illegal timezone offset")

  @noinline
  private[this] def timezoneOffsetError(pos: Int): Nothing = decodeError("illegal timezone offset", pos)

  @noinline
  private[this] def timezoneOffsetHourError(pos: Int): Nothing = decodeError("illegal timezone offset hour", pos)

  @noinline
  private[this] def timezoneOffsetMinuteError(pos: Int): Nothing = decodeError("illegal timezone offset minute", pos)

  @noinline
  private[this] def timezoneOffsetSecondError(pos: Int): Nothing = decodeError("illegal timezone offset second", pos)

  @noinline
  private[this] def zonedDateTimeError(nanoDigitWeight: Int): Nothing = decodeError {
    if (nanoDigitWeight > -3) "expected '[' or '\"'"
    else "expected ':' or '[' or '\"'"
  }

  @tailrec
  private[this] def parseUUID(pos: Int): UUID =
    if (pos + 36 < tail) {
      val buf = this.buf
      val bs1 = ByteArrayAccess.getLong(buf, pos)
      val bs2 = ByteArrayAccess.getInt(buf, pos + 9) & 0xFFFFFFFFL | ByteArrayAccess.getInt(buf, pos + 14).toLong << 32
      val bs3 = ByteArrayAccess.getInt(buf, pos + 19) & 0xFFFFFFFFL | ByteArrayAccess.getInt(buf, pos + 24).toLong << 32
      val bs4 = ByteArrayAccess.getLong(buf, pos + 28)
      if (((hexDigitErrors(bs1) | hexDigitErrors(bs2) | hexDigitErrors(bs3) | hexDigitErrors(bs4)) & 0x8080808080808080L) != 0 ||
        buf(pos + 8) != '-' || buf(pos + 13) != '-' || buf(pos + 18) != '-' || buf(pos + 23) != '-' || buf(pos + 36) != '"') uuidError(pos)
      head = pos + 37
      new UUID(hexDigits8(bs1) << 32 | hexDigits8(bs2), hexDigits8(bs3) << 32 | hexDigits8(bs4))
    } else parseUUID(loadMoreOrError(pos))

  private[this] def hexDigitErrors(bs: Long): Long = {
    val lcs = bs | 0x2020202020202020L
    (bs + 0x4646464646464646L | bs - 0x3030303030303030L) & // not '0'..'9'
      (0xE0E0E0E0E0E0E0E0L - lcs | lcs + 0x1919191919191919L) | // not 'a'..'f' and not 'A'..'F'
      bs
  }

  private[this] def hexDigits8(bs: Long): Long = {
    val b6 = bs & 0x4040404040404040L // set for 'a'..'f' and 'A'..'F'
    var x = (bs & 0x0F0F0F0F0F0F0F0FL) + (b6 >>> 3) + (b6 >>> 6) // + 9 for letters
    x |= x << 12
    x = (x >>> 8) & 0x00FF00FF00FF00FFL // pack pairs of nibbles into even bytes
    x |= x << 24 // pack pairs of bytes into 16-bit words at bits 16..31 and 48..63
    x & 0xFFFF0000L | x >>> 48
  }

  private[this] def parseString(pos: Int): String = {
    val buf = this.buf
    val tail = this.tail
    var p = pos
    var b = 0x100 // the first '"', '\\', control or non-ASCII byte, or 0x100 if not found
    var bs, m = 0L
    while (m == 0 && p + 7 < tail) {
      bs = ByteArrayAccess.getLong(buf, p)
      m = ((bs - 0x2020202020202020L ^ 0x3C3C3C3C3C3C3C3CL) - 0x101010101010101L |
        (bs ^ 0x5D5D5D5D5D5D5D5DL) + 0x101010101010101L) & 0x8080808080808080L
      p += 8
    }
    if (m != 0) {
      val o = java.lang.Long.numberOfTrailingZeros(m) - 7
      p += (o >> 3) - 8
      b = (bs >> o).toByte
    } else if (p + 3 < tail) {
      val bi = ByteArrayAccess.getInt(buf, p)
      val mi = ((bi - 0x20202020 ^ 0x3C3C3C3C) - 0x1010101 | (bi ^ 0x5D5D5D5D) + 0x1010101) & 0x80808080
      if (mi != 0) {
        val o = java.lang.Integer.numberOfTrailingZeros(mi) - 7
        p += o >> 3
        b = (bi >> o).toByte
      } else p += 4
    }
    while (b == 0x100 && p < tail) {
      val x = buf(p)
      if (x == '"' || (x - 0x20 ^ 0x3C) <= 0) b = x
      else p += 1
    }
    val len = p - pos
    if (b == '"' && len < config.maxCharBufSize) { // a fast path for plain ASCII strings
      head = p + 1
      new String(buf, 0, pos, len)
    } else parseNonAsciiString(pos, p)
  }

  @noinline
  private[this] def parseNonAsciiString(pos: Int, endPos: Int): String = {
    if (StringAccess.NEW_STRING_ENABLED) {
      val s = decodeString(pos, endPos)
      if (s ne null) return s
    }
    val len = endPos - pos
    val charBuf = this.charBuf
    val charLen =
      if (len < charBuf.length) { // copy the scanned prefix and continue from the first special byte
        val buf = this.buf
        var i = 0
        while (i < len) {
          charBuf(i) = buf(pos + i).toChar
          i += 1
        }
        parseString(len, Math.min(charBuf.length, len + tail - endPos), charBuf, endPos)
      } else parseString(0, Math.min(tail - pos, charBuf.length), charBuf, pos)
    new String(this.charBuf, 0, charLen)
  }

  // Decodes a string directly to its internal bytes when all bytes up to the closing quote are loaded.
  //
  // `pos` is the position of the first byte, and `specialPos` is the position of the first byte that is not plain ASCII.
  // Returns `null` for illegal, not fully loaded, or too long strings to handle them by `parseString` with the char buffer
  private[this] def decodeString(pos: Int, specialPos: Int): String = {
    val buf = this.buf
    val tail = this.tail
    if (tail < 8) return null
    val m1 = 0x101010101010101L
    val m2 = 0x8080808080808080L
    var p = specialPos
    var len = p - pos // the number of chars
    var nonLatin1 = 0L // is not 0 when some char is greater than 0xFF
    while ({
      var w = 0L // zero bytes are added after the last loaded byte to stop the loop
      if (p + 7 < tail) w = ByteArrayAccess.getLong(buf, p)
      else if (p < tail) w = ByteArrayAccess.getLong(buf, tail - 8) >>> ((p + 8 - tail) << 3)
      val m = ((w ^ 0x2222222222222222L) - m1 | (w ^ 0x5C5C5C5C5C5C5C5CL) - m1 | w - 0x2020202020202020L) & (w ^ m2) & m2
      w &= ((m & -m) >>> 7) - 1L // clear bytes starting from the first '"', '\\', or control byte
      val w1 = w << 1 & w
      val w2 = w << 2
      val n = java.lang.Long.numberOfTrailingZeros(m) >> 3
      p += n
      len += java.lang.Long.bitCount(w << 3 & w2 & w1 & m2) - // count leading bytes of surrogate pairs twice: 1111xxxx
        java.lang.Long.bitCount((w1 ^ w) & m2) + n // don't count continuation bytes: 10xxxxxx
      nonLatin1 |= (w << 5 | w << 4 | w << 3 | w2) & w1 & m2 // leading bytes that are greater than 0xC3
      m == 0L || p + 1 < tail && buf(p) == '\\' && {
        len += 1
        if (buf(p + 1) != 'u') p += 2
        else {
          if (p + 5 < tail) nonLatin1 |= ByteArrayAccess.getShort(buf, p + 2) ^ 0x3030 // is not 0 when first 2 hex digits are not 00
          p += 6
        }
        true
      }
    }) ()
    if (p >= tail || buf(p) != '"' || config.maxCharBufSize - 2 < len || nonLatin1 != 0L && len > 0x3FFFFFFE) return null
    head = p + 1
    if (nonLatin1 == 0L) decodeLatin1String(pos, specialPos, p, len, buf)
    else decodeUTF16String(pos, p, len, buf)
  }

  private[this] def decodeLatin1String(pos: Int, specialPos: Int, endPos: Int, len: Int, buf: Array[Byte]): String = {
    val m1 = 0x5C5C5C5C5C5C5C5CL
    val m2 = 0x101010101010101L
    val m3 = 0x8080808080808080L
    val bs = new Array[Byte](len)
    var p = specialPos
    var i = p - pos
    System.arraycopy(buf, pos, bs, 0, i)
    while (p < endPos) {
      val b = buf(p)
      if (b < 0) { // 110000bb 10aaaaaa (UTF-8 bytes) -> bbaaaaaa (Latin-1 char)
        val x = ByteArrayAccess.getShort(buf, p)
        if ((x & 0xC0FE) != 0x80C2) return null
        bs(i) = (x >> 8 & 0x3F | x << 6).toByte
        p += 2
      } else if (b != '\\') {
        bs(i) = b
        p += 1
      } else if (buf(p + 1) != 'u') {
        bs(i) = unescape(p + 1, buf).toByte
        p += 2
      } else {
        bs(i) = readEscapedUnicode(p + 2, buf).toByte
        p += 6
      }
      i += 1
      var n = 8
      while (n == 8 && i + 7 < len) { // SWAR copying of 8 bytes until the next escaped or encoded char
        val w = ByteArrayAccess.getLong(buf, p)
        ByteArrayAccess.setLong(bs, i, w) // bytes of special chars will be overwritten
        n = java.lang.Long.numberOfTrailingZeros(((w ^ m1) - m2 | w) & m3) >> 3
        p += n
        i += n
      }
    }
    StringAccess.newString(bs, 0)
  }

  private[this] def decodeUTF16String(pos: Int, endPos: Int, len: Int, buf: Array[Byte]): String = {
    val m1 = 0x5C5C5C5C5C5C5C5CL
    val m2 = 0x101010101010101L
    val m3 = 0x8080808080808080L
    val m4 = 0xFFFF00000000L
    val m5 = 0xFF00FF00FF00FFL
    val bs = new Array[Byte](len << 1)
    var p = pos
    var i = 0
    while (p < endPos) {
      var n = 8
      while (n == 8 && i + 7 < len && p + 7 < endPos) { // SWAR expanding of 8 bytes until the next escaped or encoded char
        val w = ByteArrayAccess.getLong(buf, p)
        val w1 = w << 16 & m4 | (w & 0xFFFFL)
        val w2 = w >>> 16 & m4 | (w >>> 32 & 0xFFFFL)
        val j = i << 1
        ByteArrayAccess.setLong(bs, j, (w1 << 8 | w1) & m5) // bytes of special chars will be overwritten
        ByteArrayAccess.setLong(bs, j + 8, (w2 << 8 | w2) & m5)
        n = java.lang.Long.numberOfTrailingZeros(((w ^ m1) - m2 | w) & m3) >> 3
        p += n
        i += n
      }
      var b: Byte = -1
      while (b < 0 && p < endPos) { // decode chars one by one until the next ASCII char
        b = buf(p)
        var ch: Int = b
        if (b >= 0) {
          if (b != '\\') p += 1
          else {
            b = -1
            if (buf(p + 1) != 'u') {
              ch = unescape(p + 1, buf)
              p += 2
            } else {
              ch = readEscapedUnicode(p + 2, buf)
              p += 6
              if ((ch & 0xF800) == 0xD800) {
                if (ch >= 0xDC00 || p + 6 > endPos || ByteArrayAccess.getShort(buf, p) != 0x755C) return null // the low surrogate should follow
                val ch2 = readEscapedUnicode(p + 2, buf)
                if ((ch2 & 0xFC00) != 0xDC00) return null
                ByteArrayAccess.setShort(bs, i << 1, ch.toShort)
                ch = ch2
                p += 6
                i += 1
              }
            }
          }
        } else if ((b & 0xE0) == 0xC0) { // 110bbbbb 10aaaaaa (UTF-8 bytes) -> 00000bbbbbaaaaaa (UTF-16 char)
          val x = ByteArrayAccess.getShort(buf, p)
          ch = x >> 8 & 0x3F | (x << 6 & 0x7C0)
          if ((x & 0xC000) != 0x8000 || ch < 0x80) return null
          p += 2
        } else if ((b & 0xF0) == 0xE0) { // 1110cccc 10bbbbbb 10aaaaaa (UTF-8 bytes) -> ccccbbbbbbaaaaaa (UTF-16 char)
          if (p + 3 > endPos) return null
          val x = ByteArrayAccess.getInt(buf, p) // the last byte can be a closing quote
          ch = x >> 16 & 0x3F | (x >> 2 & 0xFC0) | (x << 12 & 0xF000)
          if ((x & 0xC0C000) != 0x808000 || ch < 0x800 || (ch & 0xF800) == 0xD800) return null
          p += 3
        } else { // 11110ddd 10ddcccc 10bbbbbb 10aaaaaa (UTF-8 bytes) -> 110110uuuuccccbb 110111bbbbaaaaaa (UTF-16 chars), where uuuu = ddddd - 1
          if (p + 4 > endPos) return null
          val x = ByteArrayAccess.getInt(buf, p)
          val cp = x >>> 24 & 0x3F | (x >> 10 & 0xFC0) | (x << 4 & 0x3F000) | (x << 18 & 0x1C0000)
          if ((x & 0xC0C0C0F8) != 0x808080F0 || cp < 0x10000 || cp > 0x10FFFF) return null
          ByteArrayAccess.setShort(bs, i << 1, ((cp >> 10) + 0xD7C0).toShort) // 0xD7C0 == 0xD800 - (0x10000 >> 10)
          ch = cp & 0x3FF | 0xDC00
          p += 4
          i += 1
        }
        ByteArrayAccess.setShort(bs, i << 1, ch.toShort)
        i += 1
      }
    }
    StringAccess.newString(bs, 1)
  }

  private[this] def unescape(pos: Int, buf: Array[Byte]): Char =
    (buf(pos): @switch) match {
      case '"' => '"'
      case 'n' => '\n'
      case 'r' => '\r'
      case 't' => '\t'
      case 'b' => '\b'
      case 'f' => '\f'
      case '\\' => '\\'
      case '/' => '/'
      case _ => escapeSequenceError(pos)
    }

  @tailrec
  private[this] def parseString(i: Int, minLim: Int, charBuf: Array[Char], pos: Int): Int =
    if (i + 3 < minLim) { // Based on SWAR routine of JSON string parsing: https://github.com/sirthias/borer/blob/fde9d1ce674d151b0fee1dd0c2565020c3f6633a/core/src/main/scala/io/bullet/borer/json/JsonParser.scala#L456
      val bs = ByteArrayAccess.getInt(buf, pos)
      val m = ((bs - 0x20202020 ^ 0x3C3C3C3C) - 0x1010101 | (bs ^ 0x5D5D5D5D) + 0x1010101) & 0x80808080
      charBuf(i) = (bs & 0xFF).toChar
      charBuf(i + 1) = (bs >> 8 & 0xFF).toChar
      charBuf(i + 2) = (bs >> 16 & 0xFF).toChar
      charBuf(i + 3) = (bs >> 24).toChar
      if (m != 0) {
        val offset = java.lang.Integer.numberOfTrailingZeros(m) >> 3
        if ((bs >> (offset << 3)).toByte == '"') {
          head = pos + offset + 1
          i + offset
        } else parseEncodedString(i + offset, charBuf.length - 1, charBuf, pos + offset)
      } else parseString(i + 4, minLim, charBuf, pos + 4)
    } else if (i < minLim) {
      val b = buf(pos)
      charBuf(i) = b.toChar
      if (b == '"') {
        head = pos + 1
        i
      } else if ((b - 0x20 ^ 0x3C) <= 0) parseEncodedString(i, charBuf.length - 1, charBuf, pos)
      else parseString(i + 1, minLim, charBuf, pos + 1)
    } else if (pos >= tail) {
      val newPos = loadMoreOrError(pos)
      parseString(i, Math.min(charBuf.length, i + tail - newPos), charBuf, newPos)
    } else parseString(i, Math.min(growCharBuf(i + 1), i + tail - pos), this.charBuf, pos)

  @noinline
  @tailrec
  private[this] def parseEncodedString(i: Int, lim: Int, charBuf: Array[Char], pos: Int): Int = {
    val remaining = tail - pos
    if (i < lim) {
      if (remaining > 0) {
        val b1 = buf(pos)
        if (b1 >= 0) {
          if (b1 == '"') {
            head = pos + 1
            i
          } else if (b1 != '\\') { // 0aaaaaaa (UTF-8 byte) -> 000000000aaaaaaa (UTF-16 char)
            if (b1 < ' ') unescapedControlCharacterError(pos)
            charBuf(i) = b1.toChar
            parseEncodedString(i + 1, lim, charBuf, pos + 1)
          } else if (remaining > 1) {
            if (buf(pos + 1) != 'u') {
              charBuf(i) = unescape(pos + 1, buf)
              parseEncodedString(i + 1, lim, charBuf, pos + 2)
            } else if (remaining > 5) {
              val ch1 = readEscapedUnicode(pos + 2, buf)
              charBuf(i) = ch1
              if ((ch1 & 0xF800) != 0xD800) parseEncodedString(i + 1, lim, charBuf, pos + 6)
              else if (remaining > 11) {
                if (buf(pos + 6) != '\\') escapeSequenceError(pos + 6)
                if (buf(pos + 7) != 'u') escapeSequenceError(pos + 7)
                val ch2 = readEscapedUnicode(pos + 8, buf)
                charBuf(i + 1) = ch2
                if (ch1 >= 0xDC00 || (ch2 & 0xFC00) != 0xDC00) decodeError("illegal surrogate character pair", pos + 11)
                parseEncodedString(i + 2, lim, charBuf, pos + 12)
              } else parseEncodedString(i, lim, charBuf, loadMoreOrError(pos))
            } else parseEncodedString(i, lim, charBuf, loadMoreOrError(pos))
          } else parseEncodedString(i, lim, charBuf, loadMoreOrError(pos))
        } else if ((b1 & 0xE0) == 0xC0) { // 110bbbbb 10aaaaaa (UTF-8 bytes) -> 00000bbbbbaaaaaa (UTF-16 char)
          if (remaining > 1) {
            val b2 = buf(pos + 1)
            val ch = (b1 << 6 ^ b2 ^ 0xF80).toChar // 0xF80 == 0xC0.toByte << 6 ^ 0x80.toByte
            charBuf(i) = ch
            if (b2 >= -64 || ch < 0x80) malformedBytesError(b1, b2, pos)
            parseEncodedString(i + 1, lim, charBuf, pos + 2)
          } else parseEncodedString(i, lim, charBuf, loadMoreOrError(pos))
        } else if ((b1 & 0xF0) == 0xE0) { // 1110cccc 10bbbbbb 10aaaaaa (UTF-8 bytes) -> ccccbbbbbbaaaaaa (UTF-16 char)
          if (remaining > 2) {
            val b2 = buf(pos + 1)
            val b3 = buf(pos + 2)
            val ch = (b1 << 12 ^ b2 << 6 ^ b3 ^ 0x1F80).toChar // 0x1F80 == (0x80.toByte << 6 ^ 0x80.toByte).toChar
            charBuf(i) = ch
            if (b2 >= -64 || b3 >= -64 || ch < 0x800 ||
              (ch & 0xF800) == 0xD800) malformedBytesError(b1, b2, b3, pos)
            parseEncodedString(i + 1, lim, charBuf, pos + 3)
          } else parseEncodedString(i, lim, charBuf, loadMoreOrError(pos))
        } else if ((b1 & 0xF8) == 0xF0) { // 11110ddd 10ddcccc 10bbbbbb 10aaaaaa (UTF-8 bytes) -> 110110uuuuccccbb 110111bbbbaaaaaa (UTF-16 chars), where uuuu = ddddd - 1
          if (remaining > 3) {
            val b2 = buf(pos + 1)
            val b3 = buf(pos + 2)
            val b4 = buf(pos + 3)
            val cp = b1 << 18 ^ b2 << 12 ^ b3 << 6 ^ b4 ^ 0x381F80 // 0x381F80 == 0xF0.toByte << 18 ^ 0x80.toByte << 12 ^ 0x80.toByte << 6 ^ 0x80.toByte
            val ch1 = ((cp >>> 10) + 0xD7C0).toChar // 0xD7C0 == 0xD800 - (0x10000 >>> 10)
            charBuf(i) = ch1
            charBuf(i + 1) = ((cp & 0x3FF) | 0xDC00).toChar
            if (b2 >= -64 || b3 >= -64 || b4 >= -64 ||
              (ch1 & 0xFC00) != 0xD800) malformedBytesError(b1, b2, b3, b4, pos)
            parseEncodedString(i + 2, lim, charBuf, pos + 4)
          } else parseEncodedString(i, lim, charBuf, loadMoreOrError(pos))
        } else malformedBytesError(b1, pos)
      } else parseEncodedString(i, lim, charBuf, loadMoreOrError(pos))
    } else parseEncodedString(i, growCharBuf(i + 2) - 1, this.charBuf, pos) // 2 == surrogate pair length
  }

  @tailrec
  private[this] def parseChar(pos: Int): Char = {
    val remaining = tail - pos
    if (remaining > 0) {
      val b1 = buf(pos)
      if (b1 >= 0) {
        if (b1 == '"') characterError(pos)
        else if (b1 != '\\') { // 0aaaaaaa (UTF-8 byte) -> 000000000aaaaaaa (UTF-16 char)
          if (b1 < ' ') unescapedControlCharacterError(pos)
          head = pos + 1
          return b1.toChar
        } else if (remaining > 1) {
          val b2 = buf(pos + 1)
          if (b2 != 'u') {
            head = pos + 2
            (b2: @switch) match {
              case 'b' => return '\b'
              case 'f' => return '\f'
              case 'n' => return '\n'
              case 'r' => return '\r'
              case 't' => return '\t'
              case '"' => return '"'
              case '/' => return '/'
              case '\\' => return '\\'
              case _ => escapeSequenceError(pos + 1)
            }
          } else if (remaining > 5) {
            val ch = readEscapedUnicode(pos + 2, buf)
            head = pos + 6
            if ((ch & 0xF800) == 0xD800) surrogateCharacterError(pos + 5)
            return ch
          }
        }
      } else if ((b1 & 0xE0) == 0xC0) { // 110bbbbb 10aaaaaa (UTF-8 bytes) -> 00000bbbbbaaaaaa (UTF-16 char)
        if (remaining > 1) {
          val b2 = buf(pos + 1)
          val ch = (b1 << 6 ^ b2 ^ 0xF80).toChar // 0xF80 == 0xC0.toByte << 6 ^ 0x80.toByte
          head = pos + 2
          if (b2 >= -64 || ch < 0x80) malformedBytesError(b1, b2, pos)
          return ch
        }
      } else if ((b1 & 0xF0) == 0xE0) { // 1110cccc 10bbbbbb 10aaaaaa (UTF-8 bytes) -> ccccbbbbbbaaaaaa (UTF-16 char)
        if (remaining > 2) {
          val b2 = buf(pos + 1)
          val b3 = buf(pos + 2)
          val ch = (b1 << 12 ^ b2 << 6 ^ b3 ^ 0x1F80).toChar // 0x1F80 == (0x80.toByte << 6 ^ 0x80.toByte).toChar
          head = pos + 3
          if (b2 >= -64 || b3 >= -64 || ch < 0x800 ||
            (ch & 0xF800) == 0xD800) malformedBytesError(b1, b2, b3, pos)
          return ch
        }
      } else if ((b1 & 0xF8) == 0xF0) surrogateCharacterError(pos + 3)
      else malformedBytesError(b1, pos)
    }
    parseChar(loadMoreOrError(pos))
  }

  private[this] def readEscapedUnicode(pos: Int, buf: Array[Byte]): Char = {
    val bs = ByteArrayAccess.getInt(buf, pos)
    val lcs = bs | 0x20202020
    if ((((bs + 0x46464646 | bs - 0x30303030) & // not '0'..'9'
      (0xE0E0E0E0 - lcs | lcs + 0x19191919) | // not 'a'..'f' and not 'A'..'F'
      bs) & 0x80808080) != 0) hexDigitError(pos)
    val b6 = bs & 0x40404040 // set for 'a'..'f' and 'A'..'F'
    var x = (bs & 0x0F0F0F0F) + (b6 >>> 3) + (b6 >>> 6) // + 9 for letters
    x |= x << 12 // d0d1 in bits 8..15, d2d3 in bits 24..31
    (x & 0xFF00 | x >>> 24).toChar
  }

  private[this] def parseBase16(): Array[Byte] = {
    var from = head
    var pos = from
    var buf = this.buf
    var m = 0L
    while (pos + 7 < tail && { // SWAR search for the closing quote or other bytes less than the smallest digit ('0')
      m = ByteArrayAccess.getLong(buf, pos) - 0x3030303030303030L & 0x8080808080808080L
      m == 0
    }) pos += 8
    if (m == 0 && pos + 3 < tail) { // SWAR search by 4 bytes for short strings
      m = (ByteArrayAccess.getInt(buf, pos) - 0x30303030 & 0x80808080).toLong
      if (m == 0) pos += 4
    }
    if (m != 0) pos += java.lang.Long.numberOfTrailingZeros(m) >> 3
    else {
      while (pos < tail && buf(pos) >= '0') pos += 1
      if (pos == tail) { // loads the remaining digits, keeping them with the mark
        val oldMark = mark
        val newMark =
          if (oldMark < 0) from
          else oldMark
        mark = newMark
        while ({
          pos = loadMore(pos)
          buf = this.buf
          pos < tail && {
            while (pos + 7 < tail && {
              m = ByteArrayAccess.getLong(buf, pos) - 0x3030303030303030L & 0x8080808080808080L
              m == 0
            }) pos += 8
            if (m != 0) {
              pos += java.lang.Long.numberOfTrailingZeros(m) >> 3
              false
            } else {
              while (pos < tail && buf(pos) >= '0') pos += 1
              pos == tail
            }
          }
        }) ()
        if (mark == 0) from -= newMark
        if (mark > oldMark) mark = oldMark
      }
    }
    val to = pos
    val n = to - from
    if (to >= tail || buf(to) != '"' || (n & 0x1) != 0) base16Error(from) // no closing quote, or an illegal byte
    val bs = new Array[Byte](n >> 1)
    pos = from
    var i = 0
    var err = 0L
    val posLim = from + (n & ~0x7)
    while (pos < posLim) {
      val x = ByteArrayAccess.getLong(buf, pos)
      err |= hexDigitErrors(x)
      ByteArrayAccess.setIntReversed(bs, i, hexDigits8(x).toInt)
      i += 4
      pos += 8
    }
    var bits = 0
    while (pos < to) {
      val x = hexDigit(buf(pos)) << 4 | hexDigit(buf(pos + 1))
      bits |= x
      bs(i) = x.toByte
      i += 1
      pos += 2
    }
    if ((err & 0x8080808080808080L) != 0 || bits < 0) base16Error(from)
    head = to + 1
    bs
  }

  @noinline
  private[this] def base16Error(from: Int): Nothing = {
    val buf = this.buf
    var pos = from
    while (pos + 1 < tail && (hexDigit(buf(pos)) | hexDigit(buf(pos + 1))) >= 0) pos += 2
    if (hexDigit(nextByte(pos)) < 0) decodeError("expected '\"' or hex digit")
    if (hexDigit(nextByte(head)) < 0) decodeError("expected hex digit")
    decodeError("expected '\"'") // unreachable, only invalid strings are passed to this method
  }

  private[this] def hexDigit(b: Byte): Int =
    if (b >= '0' && b <= '9') b - '0'
    else {
      val lc = b | 0x20
      if (lc >= 'a' && lc <= 'f') lc - 87
      else -1
    }

  private[this] def parseBase64(ds: Array[Byte], isUrl: Boolean): Array[Byte] = {
    var from = head
    var pos = from
    var buf = this.buf
    var m = 0L
    while (pos + 7 < tail && { // SWAR search for the closing quote or other bytes less than the smallest digit ('+')
      m = ByteArrayAccess.getLong(buf, pos) - 0x2B2B2B2B2B2B2B2BL & 0x8080808080808080L
      m == 0
    }) pos += 8
    if (m == 0 && pos + 3 < tail) { // SWAR search by 4 bytes for short strings
      m = (ByteArrayAccess.getInt(buf, pos) - 0x2B2B2B2B & 0x80808080).toLong
      if (m == 0) pos += 4
    }
    if (m != 0) pos += java.lang.Long.numberOfTrailingZeros(m) >> 3
    else {
      while (pos < tail && buf(pos) >= '+') pos += 1
      if (pos == tail) { // loads the remaining digits, keeping them with the mark
        val oldMark = mark
        val newMark =
          if (oldMark < 0) from
          else oldMark
        mark = newMark
        while ({
          pos = loadMore(pos)
          buf = this.buf
          pos < tail && {
            while (pos + 7 < tail && {
              m = ByteArrayAccess.getLong(buf, pos) - 0x2B2B2B2B2B2B2B2BL & 0x8080808080808080L
              m == 0
            }) pos += 8
            if (m != 0) {
              pos += java.lang.Long.numberOfTrailingZeros(m) >> 3
              false
            } else {
              while (pos < tail && buf(pos) >= '+') pos += 1
              pos == tail
            }
          }
        }) ()
        if (mark == 0) from -= newMark
        if (mark > oldMark) mark = oldMark
      }
    }
    if (pos >= tail || buf(pos) != '"') base64Error(ds, from) // no closing quote, or an illegal byte
    val to = pos
    var n = to - from // number of base-64 digits without padding characters
    if (n > 0 && buf(to - 1) == '=') {
      if ((n & 0x3) != 0) base64Error(ds, from)
      n -= 1
      if (buf(to - 2) == '=') n -= 1
    }
    val r = n & 0x3
    if (r == 1) base64Error(ds, from)
    val len = (n >> 2) * 3 + (r + 1 >> 1) // r == 0, 2, 3 => 0, 1, 2 trailing bytes
    val bs = new Array[Byte](len)
    var lanes = 0
    if (n >= 1024) { // small inputs are decoded faster by the LUT-based loop below
      lanes = decodeBase64Lanes(buf, from, bs, n >> 3, isUrl)
      if (lanes < 0) base64Error(ds, from)
    }
    var i = lanes * 6
    pos = from + (lanes << 3)
    var bits = 0
    val posLim = from + (n & ~0x3)
    while (pos < posLim) {
      val x =
        ds(buf(pos) & 0xFF) << 18 |
          ds(buf(pos + 1) & 0xFF) << 12 |
          ds(buf(pos + 2) & 0xFF) << 6 |
          ds(buf(pos + 3) & 0xFF)
      bits |= x
      bs(i) = (x >> 16).toByte
      bs(i + 1) = (x >> 8).toByte
      bs(i + 2) = x.toByte
      i += 3
      pos += 4
    }
    if (r != 0) {
      bits = bits >> 31 | ds(buf(pos) & 0xFF) << 6 | ds(buf(pos + 1) & 0xFF) // keep negative for illegal digits
      if (r == 2) bs(i) = (bits >> 4).toByte
      else {
        bits = bits << 6 | ds(buf(pos + 2) & 0xFF)
        bs(i) = (bits >> 10).toByte
        bs(i + 1) = (bits >> 2).toByte
      }
    }
    if (bits < 0) base64Error(ds, from)
    head = to + 1
    bs
  }

  private[this] def decodeBase64Lanes(buf: Array[Byte], from: Int, bs: Array[Byte], maxLanes: Int, isUrl: Boolean): Int = {
    // Multi-pass SWAR conversion of 8 base-64 digits to 6 bytes without LUTs and multiplications. The 1st pass
    // copies a block of 8-byte lanes of digits to the free tail of the result array, it is the only pass that cannot
    // be auto-vectorized. The 2nd, 3rd, and 4th passes are kept small enough to be unrolled and auto-vectorized by C2
    // and GraalVM. In the 2nd pass a 0x80 bit is set in lanes with digits greater than or equal to ('/' or '_'), '0',
    // 'A', and 'a' by adding 0x51 or 0x21, 0x50, 0x3F, and 0x1F accordingly, then masks of 0x7F are built by
    // subtracting of those bits shifted to 0x01 and used to select (by XOR-ing) lane offsets modulo 128 that are
    // added to digits to get sextets. In the 3rd pass sextets are converted back to digits (in the same way as in
    // `JsonWriter.writeBase64Bytes`) and compared with original ones to detect illegal digits. In the 4th pass two
    // 4-sextet groups are packed to 24-bit values and moved to lower 48 bits in the big-endian order. In the 5th pass
    // 48-bit values are copied to 6-byte groups of the result array, it cannot be auto-vectorized too.
    // The `c1`-`c7` lane constants are different for base-64 and base-64 URL digits: offsets for adding to digits
    // greater than or equal to ('/' or '_'), the base offset, deltas of offsets for ('/' or '_'), '0', 'a' digits, and
    // deltas of offsets for 62 and 63 sextets as in `JsonWriter.writeBase64Bytes`
    var c1, c2, c3, c4, c5, c6, c7 = 0L
    if (isUrl) {
      c1 = 0x2121212121212121L
      c2 = 0x1111111111111111L
      c3 = 0x5F5F5F5F5F5F5F5FL
      c4 = 0x1515151515151515L
      c5 = 0x5959595959595959L
      c6 = 0x1313131313131313L
      c7 = 0x4F4F4F4F4F4F4F4FL
    } else {
      c1 = 0x5151515151515151L
      c2 = 0x1313131313131313L
      c3 = 0x0303030303030303L
      c4 = 0x1414141414141414L
      c5 = 0x0606060606060606L
      c6 = 0x1111111111111111L
      c7 = 0x1D1D1D1D1D1D1D1DL
    }
    val m1 = 0x8080808080808080L
    val m2 = 0x3F3F3F3F3F3F3F3FL
    val len = bs.length
    val posLim = from + (maxLanes << 3)
    var pos = from
    var i = 0
    var err = 0L
    var lanes = Math.min(posLim - pos, len) >> 3
    while (lanes > 0) {
      lanes = Math.min(lanes, 512)
      val size = lanes << 3
      System.arraycopy(buf, pos, bs, i, size) // 1st pass: copies 8-byte lanes of base-64 digits
      val lim = i + size
      var j = i
      while (j < lim) { // 2nd pass: converts base-64 digits to sextets in place
        val x = ByteArrayAccess.getLong(bs, j)
        val t1 = x + c1 & m1
        val t2 = x + 0x5050505050505050L & m1
        val t3 = x + 0x3F3F3F3F3F3F3F3FL & m1
        val t4 = x + 0x1F1F1F1F1F1F1F1FL & m1
        ByteArrayAccess.setLong(bs, j, x + (c2 ^ (t1 - (t1 >>> 7) & c3) ^ (t2 - (t2 >>> 7) & c4) ^
          (t3 - (t3 >>> 7) & 0x3B3B3B3B3B3B3B3BL) ^ (t4 - (t4 >>> 7) & c5)) & m2)
        j += 8
      }
      val offset = pos - i
      j = i
      while (j < lim) { // 3rd pass: validates base-64 digits by converting sextets back
        val s = ByteArrayAccess.getLong(bs, j)
        val u1 = s + 0x6666666666666666L & m1
        val u2 = s + 0x4C4C4C4C4C4C4C4CL & m1
        val u3 = s + 0x4242424242424242L & m1
        val u4 = s + 0x4141414141414141L & m1
        err |= ByteArrayAccess.getLong(buf, j + offset) ^ (s + (0x4141414141414141L ^
          (u1 - (u1 >>> 7) & 0x606060606060606L) ^ (u2 - (u2 >>> 7) & 0x3B3B3B3B3B3B3B3BL) ^ (u3 - (u3 >>> 7) & c6) ^
          (u4 - (u4 >>> 7) & c7)) & 0x7F7F7F7F7F7F7F7FL)
        j += 8
      }
      j = i
      while (j < lim) { // 4th pass: packs sextets in place
        val s = ByteArrayAccess.getLong(bs, j)
        val p = (s >>> 8 & 0x3F003F003F003FL) | (s << 6 & 0xFC00FC00FC00FC0L)
        val q = (p >>> 16 & 0xFFF00000FFFL) | (p << 12 & 0xFFF00000FFF000L)
        ByteArrayAccess.setLong(bs, j, (q << 24 & 0xFFFFFF000000L) | (q >>> 32))
        j += 8
      }
      j = i
      while (j < lim) { // 5th pass: copies 6-byte groups in place, without overwriting the next lane
        ByteArrayAccess.setLongReversed(bs, i, ByteArrayAccess.getLong(bs, j) << 16)
        i += 6
        j += 8
      }
      pos += size
      lanes = Math.min(posLim - pos, len - i) >> 3
    }
    if (err != 0) -1
    else pos - from >> 3
  }

  @noinline
  private[this] def base64Error(ds: Array[Byte], from: Int): Nothing = {
    val buf = this.buf
    var pos = from
    while (pos + 3 < tail &&
      (ds(buf(pos) & 0xFF) | ds(buf(pos + 1) & 0xFF) | ds(buf(pos + 2) & 0xFF) | ds(buf(pos + 3) & 0xFF)) >= 0) {
      pos += 4
    }
    if (ds(nextByte(pos) & 0xFF) < 0) decodeError("expected '\"' or base64 digit")
    if (ds(nextByte(head) & 0xFF) < 0) decodeError("expected base64 digit")
    var b = nextByte(head)
    if (b == '=') {
      nextByteOrError('=', head)
      nextByteOrError('"', head)
    } else if (b != '"') {
      if (ds(b & 0xFF) < 0) decodeError("expected '\"' or '=' or base64 digit")
      b = nextByte(head)
      if (b == '=') nextByteOrError('"', head)
      else if (b != '"') tokensError('"', '=')
    }
    decodeError("expected '\"'") // unreachable, only invalid strings are passed to this method
  }

  private[this] def hexDigitError(pos: Int): Nothing = {
    if (hexDigit(buf(pos)) < 0) decodeError("expected hex digit", pos)
    hexDigitError(pos + 1)
  }

  @noinline
  private[this] def uuidError(pos: Int): Nothing = {
    var i = 0
    while (i < 36) {
      val b = buf(pos + i)
      if (i == 8 || i == 13 || i == 18 || i == 23) {
        if (b != '-') tokenError('-', pos + i)
      } else if (hexDigit(b) < 0) decodeError("expected hex digit", pos + i)
      i += 1
    }
    tokenError('"', pos + 36)
  }

  @noinline
  private[this] def characterError(pos: Int): Nothing = decodeError("illegal character", pos)

  @noinline
  private[this] def escapeSequenceError(pos: Int): Nothing = decodeError("illegal escape sequence", pos)

  @noinline
  private[this] def surrogateCharacterError(pos: Int): Nothing = decodeError("illegal surrogate character", pos)

  @noinline
  private[this] def unescapedControlCharacterError(pos: Int): Nothing = decodeError("unescaped control character", pos)

  @noinline
  private[this] def malformedBytesError(b1: Byte, pos: Int): Nothing = {
    var i = appendString("malformed byte(s): 0x", 0)
    i = appendHexByte(b1, i, hexDigits)
    decodeError(i, pos, null)
  }

  @noinline
  private[this] def malformedBytesError(b1: Byte, b2: Byte, pos: Int): Nothing = {
    val ds = hexDigits
    var i = appendString("malformed byte(s): 0x", 0)
    i = appendHexByte(b1, i, ds)
    i = appendString(", 0x", i)
    i = appendHexByte(b2, i, ds)
    decodeError(i, pos + 1, null)
  }

  @noinline
  private[this] def malformedBytesError(b1: Byte, b2: Byte, b3: Byte, pos: Int): Nothing = {
    val ds = hexDigits
    var i = appendString("malformed byte(s): 0x", 0)
    i = appendHexByte(b1, i, ds)
    i = appendString(", 0x", i)
    i = appendHexByte(b2, i, ds)
    i = appendString(", 0x", i)
    i = appendHexByte(b3, i, ds)
    decodeError(i, pos + 2, null)
  }

  @noinline
  private[this] def malformedBytesError(b1: Byte, b2: Byte, b3: Byte, b4: Byte, pos: Int): Nothing = {
    val ds = hexDigits
    var i = appendString("malformed byte(s): 0x", 0)
    i = appendHexByte(b1, i, ds)
    i = appendString(", 0x", i)
    i = appendHexByte(b2, i, ds)
    i = appendString(", 0x", i)
    i = appendHexByte(b3, i, ds)
    i = appendString(", 0x", i)
    i = appendHexByte(b4, i, ds)
    decodeError(i, pos + 3, null)
  }

  @noinline
  private[this] def appendHexDump(pos: Int, offset: Int, from: Int): Int = {
    val hexDumpSizeInBytes = config.hexDumpSize.toLong << 4 // a long value to avoid overflow for big `hexDumpSize` values
    val start = Math.max(pos - hexDumpSizeInBytes & 0xFFFFFFFFFFFFFFF0L, 0L).toInt
    val end = Math.min(pos + hexDumpSizeInBytes + 16 & 0xFFFFFFFFFFFFFFF0L, tail.toLong).toInt
    val alignedAbsFrom = start + offset & 0xFFFFFFF0
    val alignedAbsTo = end + offset + 15 & 0xFFFFFFF0
    val len = alignedAbsTo - alignedAbsFrom
    val bufOffset = alignedAbsFrom - offset
    var i = appendChars(dumpBorder, from)
    i = appendChars(dumpHeader, i)
    i = appendChars(dumpBorder, i)
    val buf = this.buf
    val ds = hexDigits
    var charBuf = this.charBuf
    var lim = charBuf.length
    var j = 0
    while (j < len) {
      val linePos = j & 0xF
      if (linePos == 0) {
        if (i + 82 > lim) { // 82 == dumpBorder.length == length of the dump line
          ensureCharBufCapacity(i + 82)
          charBuf = this.charBuf
          lim = charBuf.length
        }
        charBuf(i) = '\n'
        charBuf(i + 1) = '|'
        charBuf(i + 2) = ' '
        putHexInt(alignedAbsFrom + j, i + 3, charBuf, ds)
        charBuf(i + 11) = ' '
        charBuf(i + 12) = '|'
        charBuf(i + 13) = ' '
        i += 14
      }
      val pos = bufOffset + j
      charBuf(i + 50 - (linePos << 1)) =
        if (pos >= start && pos < end) {
          val b = buf(pos)
          charBuf(i) = ds(b >> 4 & 0xF)
          charBuf(i + 1) = ds(b & 0xF)
          charBuf(i + 2) = ' '
          if (b <= 31 || b >= 127) '.'
          else b.toChar
        } else {
          charBuf(i) = ' '
          charBuf(i + 1) = ' '
          charBuf(i + 2) = ' '
          ' '
        }
      i += 3
      if (linePos == 15) {
        charBuf(i) = '|'
        charBuf(i + 1) = ' '
        charBuf(i + 18) = ' '
        charBuf(i + 19) = '|'
        i += 20
      }
      j += 1
    }
    appendChars(dumpBorder, i)
  }

  @inline
  private[this] def appendHexOffset(d: Long, i: Int): Int = {
    ensureCharBufCapacity(i + 16)
    val ds = hexDigits
    var j = i
    val dl = d.toInt
    if (dl != d) {
      val dh = (d >> 32).toInt
      var shift = 32 - java.lang.Integer.numberOfLeadingZeros(dh) & 0x1C
      while (shift >= 0) {
        charBuf(j) = ds(dh >> shift & 0xF)
        shift -= 4
        j += 1
      }
    }
    putHexInt(dl, j, charBuf, ds)
    j + 8
  }

  private[this] def appendHexByte(b: Byte, i: Int, ds: Array[Char]): Int = {
    ensureCharBufCapacity(i + 2)
    charBuf(i) = ds(b >> 4 & 0xF)
    charBuf(i + 1) = ds(b & 0xF)
    i + 2
  }

  private[this] def putHexInt(d: Int, i: Int, charBuf: Array[Char], ds: Array[Char]): Unit = {
    charBuf(i) = ds(d >>> 28)
    charBuf(i + 1) = ds(d >> 24 & 0xF)
    charBuf(i + 2) = ds(d >> 20 & 0xF)
    charBuf(i + 3) = ds(d >> 16 & 0xF)
    charBuf(i + 4) = ds(d >> 12 & 0xF)
    charBuf(i + 5) = ds(d >> 8 & 0xF)
    charBuf(i + 6) = ds(d >> 4 & 0xF)
    charBuf(i + 7) = ds(d & 0xF)
  }

  @noinline
  private[this] def growCharBuf(required: Int): Int = {
    var charBufLen = charBuf.length
    val maxCharBufSize = config.maxCharBufSize
    if (charBufLen == maxCharBufSize) tooLongStringError()
    charBufLen = (-1 >>> Integer.numberOfLeadingZeros(charBufLen | required)) + 1
    if (Integer.compareUnsigned(charBufLen, maxCharBufSize) > 0) charBufLen = maxCharBufSize
    charBuf = java.util.Arrays.copyOf(charBuf, charBufLen)
    charBufLen
  }

  @inline
  private[this] def ensureCharBufCapacity(required: Int): Unit =
    if (charBuf.length < required) growCharBufForErrorMessage(required)

  @noinline
  private[this] def growCharBufForErrorMessage(required: Int): Unit = // ignores `maxCharBufSize` to build error messages
    charBuf = java.util.Arrays.copyOf(charBuf, (-1 >>> Integer.numberOfLeadingZeros(required)) + 1)

  @tailrec
  private def skipString(p: Int): Int = {
    var pos = p
    val limit = tail - 7
    val buf = this.buf
    while (pos < limit) { // SWAR for long strings: find the first '"' or '\\' in the next 8 bytes
      val bs = ByteArrayAccess.getLong(buf, pos)
      val m = ((bs ^ 0x2222222222222222L) - 0x101010101010101L | (bs ^ 0x5C5C5C5C5C5C5C5CL) - 0x101010101010101L) &
        ~bs & 0x8080808080808080L // non-ASCII bytes are masked out, the lowest set bit is exact
      if (m != 0) {
        val tz = java.lang.Long.numberOfTrailingZeros(m)
        pos += tz >> 3
        if ((bs << -tz) >= 0) return pos + 1 // the 0x40 bit of the found byte is moved to the sign: cleared for '"', set for '\\'
        pos += 2
      } else pos += 8
    }
    while (pos < tail) {
      val b = buf(pos)
      pos += 1
      if (b == '"') return pos
      if (b == '\\') pos += 1
    }
    skipString(pos - tail + loadMoreOrError(tail)) // 1 if the escaped byte is not loaded yet, otherwise 0
  }

  private[this] def skipNumber(p: Int): Int = {
    var pos = p
    var buf = this.buf
    while ((pos < tail || {
      pos = loadMore(pos)
      buf = this.buf
      pos < tail
    }) && {
      val b = buf(pos)
      (b >= '0' && b <= '9') || b == '.' || (b | 0x20) == 'e' || b == '-' || b == '+'
    }) pos += 1
    pos
  }

  @tailrec
  private[this] def skipObject(level: Int, pos: Int): Int =
    if (pos < tail) {
      val b = buf(pos)
      if (b == '"') skipObject(level, skipString(pos + 1))
      else skipObject({
        if (b == '{') level + 1
        else if (b != '}') level
        else if (level != 0) level - 1
        else return pos + 1
      }, pos + 1)
    } else skipObject(level, loadMoreOrError(pos))

  @tailrec
  private[this] def skipArray(level: Int, pos: Int): Int =
    if (pos < tail) {
      val b = buf(pos)
      if (b == '"') skipArray(level, skipString(pos + 1))
      else skipArray({
        if (b == '[') level + 1
        else if (b != ']') level
        else if (level != 0) level - 1
        else return pos + 1
      }, pos + 1)
    } else skipArray(level, loadMoreOrError(pos))

  @tailrec
  private[this] def skipFixedBytes(n: Int, pos: Int): Int = {
    val newPos = pos + n
    if (newPos <= tail) newPos
    else skipFixedBytes(n, loadMoreOrError(pos))
  }

  @noinline
  private[this] def loadMoreOrError(pos: Int): Int = {
    if ((bbuf eq null) && (in eq null)) endOfInputError()
    loadMore(pos, throwOnEndOfInput = true)
  }

  @noinline
  private[this] def loadMore(pos: Int): Int =
    if ((bbuf eq null) && (in eq null)) pos
    else loadMore(pos, throwOnEndOfInput = false)

  @noinline
  private[this] def loadMore(pos: Int, throwOnEndOfInput: Boolean): Int = {
    var newPos = pos
    val offset =
      if (mark < 0) pos
      else mark
    if (offset > 0) {
      newPos -= offset
      val buf = this.buf
      val remaining = tail - offset
      var i = 0
      while (i < remaining) {
        buf(i) = buf(i + offset)
        i += 1
      }
      if (mark > 0) mark = 0
      tail = remaining
      head = newPos
    } else if (buf.length == tail) growBuf()
    var len = buf.length - tail
    if (bbuf ne null) {
      len = Math.min(bbuf.remaining, len)
      bbuf.get(buf, tail, len)
    } else len = Math.max(in.read(buf, tail, len), 0)
    if (throwOnEndOfInput && len == 0) endOfInputError()
    tail += len
    totalRead += len
    newPos
  }

  @noinline
  private[this] def growBuf(): Unit = {
    var bufLen = buf.length
    val maxBufSize = config.maxBufSize
    if (bufLen == maxBufSize) tooLongInputError()
    bufLen <<= 1
    if (Integer.compareUnsigned(bufLen, maxBufSize) > 0) bufLen = maxBufSize
    buf = java.util.Arrays.copyOf(buf, bufLen)
  }

  @noinline
  private[this] def tooLongInputError(): Nothing = decodeError("too long part of input exceeded 'maxBufSize'", tail)

  @noinline
  private[this] def tooLongStringError(): Nothing = decodeError("too long string exceeded 'maxCharBufSize'", tail)

  @noinline
  private[this] def endOfInputError(): Nothing = decodeError("unexpected end of input", tail)

  @noinline
  private[this] def reallocateBuf(length: Int): Unit = buf = new Array[Byte](length)

  @noinline
  private[this] def reallocateCharBuf(length: Int): Unit = charBuf = new Array[Char](length)
}

/** Default limits of parsed numbers, and a function for hash codes of keys, that are used by generated codecs. */
object JsonReader {
  private final val pow10Doubles: Array[Double] =
    Array(1e-22, 1e-21, 1e-20, 1e-19, 1e-18, 1e-17, 1e-16, 1e-15, 1e-14, 1e-13, 1e-12, 1e-11,
      1e-10, 1e-9, 1e-8, 1e-7, 1e-6, 1e-5, 1e-4, 1e-3, 1e-2, 1e-1, 1, 1e+1, 1e+2, 1e+3, 1e+4, 1e+5, 1e+6, 1e+7, 1e+8,
      1e+9, 1e+10, 1e+11, 1e+12, 1e+13, 1e+14, 1e+15, 1e+16, 1e+17, 1e+18, 1e+19, 1e+20, 1e+21, 1e+22)
  private final val pow10Longs: Array[Long] = Array(1L, 10L, 100L, 1000L, 10000L, 100000L, 1000000L, 10000000L,
    100000000L, 1000000000L, 10000000000L, 100000000000L, 1000000000000L, 10000000000000L, 100000000000000L,
    1000000000000000L, 10000000000000000L, 100000000000000000L, 1000000000000000000L)
  /* Use the following code to generate `offsets` in Scala REPL:
    val offsets = (0 to 63).map { nlz =>
      val min = BigInt(1) << 63 - Math.max(nlz, 4)
      val minLen = min.toString.length
      val maxLen = (min * 2 - 1).toString.length
      ((BigInt(maxLen) << 59) - (if (minLen == maxLen) BigInt(0) else BigInt(10).pow(minLen))).toLong
    }
    offsets.grouped(4).map(_.mkString("L, ").concat("L")).mkString("Array(\n", ",\n", ")")
   */
  private final val offsets: Array[Long] = Array(
    -8493989779944505344L, -8493989779944505344L, -8493989779944505344L, -8493989779944505344L,
    -8493989779944505344L, -8070450532247928832L, -8070450532247928832L, -8170450532247928832L,
    -8646911284551352320L, -8646911284551352320L, -8656911284551352320L, -9223372036854775808L,
    -9223372036854775808L, -9223372036854775808L, 9222372036854775808L, 8646911284551352320L,
    8646911284551352320L, 8646811284551352320L, 8070450532247928832L, 8070450532247928832L,
    8070440532247928832L, 7493989779944505344L, 7493989779944505344L, 7493989779944505344L,
    7493988779944505344L, 6917529027641081856L, 6917529027641081856L, 6917528927641081856L,
    6341068275337658368L, 6341068275337658368L, 6341068265337658368L, 5764607523034234880L,
    5764607523034234880L, 5764607523034234880L, 5764607522034234880L, 5188146770730811392L,
    5188146770730811392L, 5188146770630811392L, 4611686018427387904L, 4611686018427387904L,
    4611686018417387904L, 4035225266123964416L, 4035225266123964416L, 4035225266123964416L,
    4035225266122964416L, 3458764513820540928L, 3458764513820540928L, 3458764513820440928L,
    2882303761517117440L, 2882303761517117440L, 2882303761517107440L, 2305843009213693952L,
    2305843009213693952L, 2305843009213693952L, 2305843009213692952L, 1729382256910270464L,
    1729382256910270464L, 1729382256910270364L, 1152921504606846976L, 1152921504606846976L,
    1152921504606846966L, 576460752303423488L, 576460752303423488L, 576460752303423488L)
  /* Use the following code to generate `pow10Mantissas` in Scala REPL:
    val ms = new Array[Long](653)
    var pow10 = BigInt(10)
    var i = 342
    while (i >= 0) {
      ms(i) = ((BigInt(1) << (pow10.bitLength + 63)) / pow10).longValue
      pow10 *= 10
      i -= 1
    }
    pow10 = BigInt(1) << 63
    i = 343
    while (i < 653) {
      ms(i) = (pow10 >> (pow10.bitLength - 64)).longValue
      pow10 *= 10
      i += 1
    }
    ms.grouped(4).map(_.mkString("L, ")).mkString("Array(\n", "L,\n", "L\n)")
  */
  private final val pow10Mantissas: Array[Long] = Array(
    -4671960508600951122L, -1228264617323800998L, -7685194413468457480L, -4994806998408183946L,
    -1631822729582842029L, -7937418233630358124L, -5310086773610559751L, -2025922448585811785L,
    -8183730558007214222L, -5617977179081629873L, -2410785455424649437L, -8424269937281487754L,
    -5918651403174471789L, -2786628235540701832L, -8659171674854020501L, -6212278575140137722L,
    -3153662200497784248L, -8888567902952197011L, -6499023860262858360L, -3512093806901185046L,
    -9112587656954322510L, -6779048552765515233L, -3862124672529506138L, -215969822234494768L,
    -7052510166537641086L, -4203951689744663454L, -643253593753441413L, -7319562523736982739L,
    -4537767136243840520L, -1060522901877412746L, -7580355841314464822L, -4863758783215693124L,
    -1468012460592228501L, -7835036815511224669L, -5182110000961642932L, -1865951482774665761L,
    -8083748704375247957L, -5492999862041672042L, -2254563809124702148L, -8326631408344020699L,
    -5796603242002637969L, -2634068034075909558L, -8563821548938525330L, -6093090917745768758L,
    -3004677628754823043L, -8795452545612846258L, -6382629663588669919L, -3366601061058449494L,
    -9021654690802612790L, -6665382345075878084L, -3720041912917459700L, -38366372719436721L,
    -6941508010590729807L, -4065198994811024355L, -469812725086392539L, -7211161980820077193L,
    -4402266457597708587L, -891147053569747830L, -7474495936122174250L, -4731433901725329908L,
    -1302606358729274481L, -7731658001846878407L, -5052886483881210105L, -1704422086424124727L,
    -7982792831656159810L, -5366805021142811859L, -2096820258001126919L, -8228041688891786181L,
    -5673366092687344822L, -2480021597431793123L, -8467542526035952558L, -5972742139117552794L,
    -2854241655469553088L, -8701430062309552536L, -6265101559459552766L, -3219690930897053053L,
    -8929835859451740015L, -6550608805887287114L, -3576574988931720989L, -9152888395723407474L,
    -6829424476226871438L, -3925094576856201394L, -294682202642863838L, -7101705404292871755L,
    -4265445736938701790L, -720121152745989333L, -7367604748107325189L, -4597819916706768583L,
    -1135588877456072824L, -7627272076051127371L, -4922404076636521310L, -1541319077368263733L,
    -7880853450996246689L, -5239380795317920458L, -1937539975720012668L, -8128491512466089774L,
    -5548928372155224313L, -2324474446766642487L, -8370325556870233411L, -5851220927660403859L,
    -2702340141148116920L, -8606491615858654931L, -6146428501395930760L, -3071349608317525546L,
    -8837122532839535322L, -6434717147622031249L, -3431710416100151157L, -9062348037703676329L,
    -6716249028702207507L, -3783625267450371480L, -117845565885576446L, -6991182506319567135L,
    -4127292114472071014L, -547429124662700864L, -7259672230555269896L, -4462904269766699466L,
    -966944318780986428L, -7521869226879198374L, -4790650515171610063L, -1376627125537124675L,
    -7777920981101784778L, -5110715207949843068L, -1776707991509915931L, -8027971522334779313L,
    -5423278384491086237L, -2167411962186469893L, -8272161504007625539L, -5728515861582144020L,
    -2548958808550292121L, -8510628282985014432L, -6026599335303880135L, -2921563150702462265L,
    -8743505996830120772L, -6317696477610263061L, -3285434578585440922L, -8970925639256982432L,
    -6601971030643840136L, -3640777769877412266L, -9193015133814464522L, -6879582898840692749L,
    -3987792605123478032L, -373054737976959636L, -7150688238876681629L, -4326674280168464132L,
    -796656831783192261L, -7415439547505577019L, -4657613415954583370L, -1210330751515841308L,
    -7673985747338482674L, -4980796165745715438L, -1614309188754756393L, -7926472270612804602L,
    -5296404319838617848L, -2008819381370884406L, -8173041140997884610L, -5604615407819967859L,
    -2394083241347571919L, -8413831053483314306L, -5905602798426754978L, -2770317479606055818L,
    -8648977452394866743L, -6199535797066195524L, -3137733727905356501L, -8878612607581929669L,
    -6486579741050024183L, -3496538657885142324L, -9102865688819295809L, -6766896092596731857L,
    -3846934097318526917L, -196981603220770742L, -7040642529654063570L, -4189117143640191558L,
    -624710411122851544L, -7307973034592864071L, -4523280274813692185L, -1042414325089727327L,
    -7569037980822161435L, -4849611457600313890L, -1450328303573004458L, -7823984217374209643L,
    -5168294253290374149L, -1848681798185579782L, -8072955151507069220L, -5479507920956448621L,
    -2237698882768172872L, -8316090829371189901L, -5783427518286599473L, -2617598379430861437L,
    -8553528014785370254L, -6080224000054324913L, -2988593981640518238L, -8785400266166405755L,
    -6370064314280619289L, -3350894374423386208L, -9011838011655698236L, -6653111496142234891L,
    -3704703351750405709L, -19193171260619233L, -6929524759678968877L, -4050219931171323192L,
    -451088895536766085L, -7199459587351560659L, -4387638465762062920L, -872862063775190746L,
    -7463067817500576073L, -4717148753448332187L, -1284749923383027329L, -7720497729755473937L,
    -5038936143766954517L, -1686984161281305242L, -7971894128441897632L, -5353181642124984136L,
    -2079791034228842266L, -8217398424034108273L, -5660062011615247437L, -2463391496091671392L,
    -8457148712698376476L, -5959749872445582691L, -2838001322129590460L, -8691279853972075893L,
    -6252413799037706963L, -3203831230369745799L, -8919923546622172981L, -6538218414850328322L,
    -3561087000135522498L, -9143208402725783417L, -6817324484979841368L, -3909969587797413806L,
    -275775966319379353L, -7089889006590693952L, -4250675239810979535L, -701658031336336515L,
    -7356065297226292178L, -4583395603105477319L, -1117558485454458744L, -7616003081050118571L,
    -4908317832885260310L, -1523711272679187483L, -7869848573065574033L, -5225624697904579637L,
    -1920344853953336643L, -8117744561361917258L, -5535494683275008668L, -2307682335666372931L,
    -8359830487432564938L, -5838102090863318269L, -2685941595151759932L, -8596242524610931813L,
    -6133617137336276863L, -3055335403242958174L, -8827113654667930715L, -6422206049907525490L,
    -3416071543957018958L, -9052573742614218705L, -6704031159840385477L, -3768352931373093942L,
    -98755145788979524L, -6979250993759194058L, -4112377723771604669L, -528786136287117932L,
    -7248020362820530564L, -4448339435098275301L, -948738275445456222L, -7510490449794491995L,
    -4776427043815727089L, -1358847786342270957L, -7766808894105001205L, -5096825099203863602L,
    -1759345355577441598L, -8017119874876982855L, -5409713825168840664L, -2150456263033662926L,
    -8261564192037121185L, -5715269221619013577L, -2532400508596379068L, -8500279345513818773L,
    -6013663163464885563L, -2905392935903719049L, -8733399612580906262L, -6305063497298744923L,
    -3269643353196043250L, -8961056123388608887L, -6589634135808373205L, -3625356651333078602L,
    -9183376934724255983L, -6867535149977932074L, -3972732919045027189L, -354230130378896082L,
    -7138922859127891907L, -4311967555482476980L, -778273425925708321L, -7403949918844649557L,
    -4643251380128424042L, -1192378206733142148L, -7662765406849295699L, -4966770740134231719L,
    -1596777406740401745L, -7915514906853832947L, -5282707615139903279L, -1991698500497491195L,
    -8162340590452013853L, -5591239719637629412L, -2377363631119648861L, -8403381297090862394L,
    -5892540602936190089L, -2753989735242849707L, -8638772612167862923L, -6186779746782440750L,
    -3121788665050663033L, -8868646943297746252L, -6474122660694794911L, -3480967307441105734L,
    -9093133594791772940L, -6754730975062328271L, -3831727700400522434L, -177973607073265139L,
    -7028762532061872568L, -4174267146649952806L, -606147914885053103L, -7296371474444240046L,
    -4508778324627912153L, -1024286887357502287L, -7557708332239520786L, -4835449396872013078L,
    -1432625727662628443L, -7812920107430224633L, -5154464115860392887L, -1831394126398103205L,
    -8062150356639896359L, -5466001927372482545L, -2220816390788215277L, -8305539271883716405L,
    -5770238071427257602L, -2601111570856684098L, -8543223759426509417L, -6067343680855748868L,
    -2972493582642298180L, -8775337516792518219L, -6357485877563259869L, -3335171328526686933L,
    -9002011107970261189L, -6640827866535438582L, -3689348814741910324L, -9223372036854775808L,
    -6917529027641081856L, -4035225266123964416L, -432345564227567616L, -7187745005283311616L,
    -4372995238176751616L, -854558029293551616L, -7451627795949551616L, -4702848726509551616L,
    -1266874889709551616L, -7709325833709551616L, -5024971273709551616L, -1669528073709551616L,
    -7960984073709551616L, -5339544073709551616L, -2062744073709551616L, -8206744073709551616L,
    -5646744073709551616L, -2446744073709551616L, -8446744073709551616L, -5946744073709551616L,
    -2821744073709551616L, -8681119073709551616L, -6239712823709551616L, -3187955011209551616L,
    -8910000909647051616L, -6525815118631426616L, -3545582879861895366L, -9133518327554766460L,
    -6805211891016070171L, -3894828845342699810L, -256850038250986858L, -7078060301547948643L,
    -4235889358507547899L, -683175679707046970L, -7344513827457986212L, -4568956265895094861L,
    -1099509313941480672L, -7604722348854507276L, -4894216917640746191L, -1506085128623544835L,
    -7858832233030797378L, -5211854272861108819L, -1903131822648998119L, -8106986416796705681L,
    -5522047002568494197L, -2290872734783229842L, -8349324486880600507L, -5824969590173362730L,
    -2669525969289315508L, -8585982758446904049L, -6120792429631242157L, -3039304518611664792L,
    -8817094351773372351L, -6409681921289327535L, -3400416383184271515L, -9042789267131251553L,
    -6691800565486676537L, -3753064688430957767L, -79644842111309304L, -6967307053960650171L,
    -4097447799023424810L, -510123730351893109L, -7236356359111015049L, -4433759430461380907L,
    -930513269649338230L, -7499099821171918250L, -4762188758037509908L, -1341049929119499481L,
    -7755685233340769032L, -5082920523248573386L, -1741964635633328828L, -8006256924911912374L,
    -5396135137712502563L, -2133482903713240300L, -8250955842461857044L, -5702008784649933400L,
    -2515824962385028846L, -8489919629131724885L, -6000713517987268202L, -2889205879056697349L,
    -8723282702051517699L, -6292417359137009220L, -3253835680493873621L, -8951176327949752869L,
    -6577284391509803182L, -3609919470959866074L, -9173728696990998152L, -6855474852811359786L,
    -3957657547586811828L, -335385916056126881L, -7127145225176161157L, -4297245513042813542L,
    -759870872876129024L, -7392448323188662496L, -4628874385558440216L, -1174406963520662366L,
    -7651533379841495835L, -4952730706374481889L, -1579227364540714458L, -7904546130479028392L,
    -5268996644671397586L, -1974559787411859078L, -8151628894773493780L, -5577850100039479321L,
    -2360626606621961247L, -8392920656779807636L, -5879464802547371641L, -2737644984756826647L,
    -8628557143114098510L, -6174010410465235234L, -3105826994654156138L, -8858670899299929442L,
    -6461652605697523899L, -3465379738694516970L, -9083391364325154962L, -6742553186979055799L,
    -3816505465296431844L, -158945813193151901L, -7016870160886801794L, -4159401682681114339L,
    -587566084924005019L, -7284757830718584993L, -4494261269970843337L, -1006140569036166268L,
    -7546366883288685774L, -4821272585683469313L, -1414904713676948737L, -7801844473689174817L,
    -5140619573684080617L, -1814088448677712867L, -8051334308064652398L, -5452481866653427593L,
    -2203916314889396588L, -8294976724446954723L, -5757034887131305500L, -2584607590486743971L,
    -8532908771695296838L, -6054449946191733143L, -2956376414312278525L, -8765264286586255934L,
    -6344894339805432014L, -3319431906329402113L, -8992173969096958177L, -6628531442943809817L,
    -3673978285252374367L, -9213765455923815836L, -6905520801477381891L, -4020214983419339459L,
    -413582710846786420L, -7176018221920323369L, -4358336758973016307L, -836234930288882479L,
    -7440175859071633406L, -4688533805412153853L, -1248981238337804412L, -7698142301602209614L,
    -5010991858575374113L, -1652053804791829737L, -7950062655635975442L, -5325892301117581398L,
    -2045679357969588844L, -8196078626372074883L, -5633412264537705700L, -2430079312244744221L,
    -8436328597794046994L, -5933724728815170839L, -2805469892591575644L, -8670947710510816634L,
    -6226998619711132888L, -3172062256211528206L, -8900067937773286985L, -6513398903789220827L,
    -3530062611309138130L, -9123818159709293187L, -6793086681209228580L, -3879672333084147821L,
    -237904397927796872L, -7066219276345954901L, -4221088077005055722L, -664674077828931749L,
    -7332950326284164199L, -4554501889427817345L, -1081441343357383777L, -7593429867239446717L,
    -4880101315621920492L, -1488440626100012711L, -7847804418953589800L, -5198069505264599346L,
    -1885900863153361279L, -8096217067111932656L, -5508585315462527915L, -2274045625900771990L,
    -8338807543829064350L, -5811823411358942533L, -2653093245771290262L, -8575712306248138270L,
    -6107954364382784934L, -3023256937051093263L, -8807064613298015146L, -6397144748195131028L,
    -3384744916816525881L, -9032994600651410532L, -6679557232386875260L, -3737760522056206171L,
    -60514634142869810L, -6955350673980375487L, -4082502324048081455L, -491441886632713915L,
    -7224680206786528053L, -4419164240055772162L, -912269281642327298L, -7487697328667536418L,
    -4747935642407032618L, -1323233534581402868L, -7744549986754458649L, -5069001465015685407L,
    -1724565812842218855L, -7995382660667468640L, -5382542307406947896L, -2116491865831296966L,
    -8240336443785642460L, -5688734536304665171L, -2499232151953443560L, -8479549122611984081L,
    -5987750384837592197L, -2873001962619602342L, -8713155254278333320L, -6279758049420528746L,
    -3238011543348273028L, -8941286242233752499L, -6564921784364802720L, -3594466212028615495L,
    -9164070410158966541L, -6843401994271320272L, -3942566474411762436L, -316522074587315140L,
    -7115355324258153819L, -4282508136895304370L, -741449152691742558L, -7380934748073420955L,
    -4614482416664388289L, -1156417002403097458L, -7640289654143017767L, -4938676049251384305L,
    -1561659043136842477L, -7893565929601608404L, -5255271393574622601L, -1957403223540890347L,
    -8140906042354138323L, -5564446534515285000L, -2343872149716718346L, -8382449121214030822L,
    -5866375383090150624L, -2721283210435300376L, -8618331034163144591L, -6161227774276542835L,
    -3089848699418290639L, -8848684464777513506L, -6449169562544503978L, -3449775934753242068L,
    -9073638986861858149L, -6730362715149934782L, -3801267375510030573L, -139898200960150313L,
    -7004965403241175802L, -4144520735624081848L, -568964901102714406L, -7273132090830278360L,
    -4479729095110460046L, -987975350460687153L, -7535013621679011327L, -4807081008671376254L,
    -1397165242411832414L, -7790757304148477115L, -5126760611758208489L, -1796764746270372707L,
    -8040506994060064798L, -5438947724147693094L, -2186998636757228463L, -8284403175614349646L,
    -5743817951090549153L, -2568086420435798537L, -8522583040413455942L, -6041542782089432023L,
    -2940242459184402125L, -8755180564631333184L, -6332289687361778576L, -3303676090774835316L,
    -8982326584375353929L, -6616222212041804507L, -3658591746624867729L, -9204148869281624187L,
    -6893500068174642330L, -4005189066790915008L, -394800315061255856L, -7164279224554366766L,
    -4343663012265570553L, -817892746904575288L, -7428711994456441411L, -4674203974643163860L,
    -1231068949876566920L, -7686947121313936181L, -4996997883215032323L, -1634561335591402499L,
    -7939129862385708418L, -5312226309554747619L, -2028596868516046619L, -8185402070463610993L,
    -5620066569652125837L
  )
  /* Use the following code to generate `base64Bytes` in Scala REPL:
    val bs = new Array[Byte](256)
    java.util.Arrays.fill(bs, -1: Byte)
    val ds = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    var i = 0
    while (i < ds.length) {
      bs(ds.charAt(i).toInt) = i.toByte
      i += 1
    }
    bs.grouped(16).map(_.mkString(", ")).mkString("Array(\n", ",\n", "\n)")
   */
  private final val base64Bytes: Array[Byte] = Array(
    -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1,
    -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1,
    -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, 62, -1, -1, -1, 63,
    52, 53, 54, 55, 56, 57, 58, 59, 60, 61, -1, -1, -1, -1, -1, -1,
    -1, 0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14,
    15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25, -1, -1, -1, -1, -1,
    -1, 26, 27, 28, 29, 30, 31, 32, 33, 34, 35, 36, 37, 38, 39, 40,
    41, 42, 43, 44, 45, 46, 47, 48, 49, 50, 51, -1, -1, -1, -1, -1,
    -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1,
    -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1,
    -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1,
    -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1,
    -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1,
    -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1,
    -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1,
    -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1
  )
  /* Use the following code to generate `base64UrlBytes` in Scala REPL:
    val bs = new Array[Byte](256)
    java.util.Arrays.fill(bs, -1: Byte)
    val ds = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
    var i = 0
    while (i < ds.length) {
      bs(ds.charAt(i).toInt) = i.toByte
      i += 1
    }
    bs.grouped(16).map(_.mkString(", ")).mkString("Array(\n", ",\n", "\n)")
   */
  private final val base64UrlBytes: Array[Byte] = Array(
    -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1,
    -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1,
    -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, 62, -1, -1,
    52, 53, 54, 55, 56, 57, 58, 59, 60, 61, -1, -1, -1, -1, -1, -1,
    -1, 0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14,
    15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25, -1, -1, -1, -1, 63,
    -1, 26, 27, 28, 29, 30, 31, 32, 33, 34, 35, 36, 37, 38, 39, 40,
    41, 42, 43, 44, 45, 46, 47, 48, 49, 50, 51, -1, -1, -1, -1, -1,
    -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1,
    -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1,
    -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1,
    -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1,
    -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1,
    -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1,
    -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1,
    -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1
  )
  private final val zoneOffsets: Array[ZoneOffset] = new Array(145)
  private final val zoneIds: ConcurrentHashMap[Key, ZoneId] = new ConcurrentHashMap(256, 0.5f)
  private final val hexDigits: Array[Char] =
    Array('0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'a', 'b', 'c', 'd', 'e', 'f')
  /* Use the following code to generate `dumpBorder` in Scala REPL:
    "\n+----------+-------------------------------------------------+------------------+".toCharArray
      .grouped(16).map(_.map(_.toInt).mkString(", ")).mkString("Array(\n", ",\n", "\n)")
   */
  private final val dumpBorder: Array[Char] = Array(
    10, 43, 45, 45, 45, 45, 45, 45, 45, 45, 45, 45, 43, 45, 45, 45,
    45, 45, 45, 45, 45, 45, 45, 45, 45, 45, 45, 45, 45, 45, 45, 45,
    45, 45, 45, 45, 45, 45, 45, 45, 45, 45, 45, 45, 45, 45, 45, 45,
    45, 45, 45, 45, 45, 45, 45, 45, 45, 45, 45, 45, 45, 45, 43, 45,
    45, 45, 45, 45, 45, 45, 45, 45, 45, 45, 45, 45, 45, 45, 45, 45,
    45, 43
  )
  /* Use the following code to generate `dumpHeader` in Scala REPL:
    "\n|          |  0  1  2  3  4  5  6  7  8  9  a  b  c  d  e  f | 0123456789abcdef |".toCharArray
      .grouped(16).map(_.map(_.toInt).mkString(", ")).mkString("Array(\n", ",\n", "\n)")
   */
  private final val dumpHeader: Array[Char] = Array(
    10, 124, 32, 32, 32, 32, 32, 32, 32, 32, 32, 32, 124, 32, 32, 48,
    32, 32, 49, 32, 32, 50, 32, 32, 51, 32, 32, 52, 32, 32, 53, 32,
    32, 54, 32, 32, 55, 32, 32, 56, 32, 32, 57, 32, 32, 97, 32, 32,
    98, 32, 32, 99, 32, 32, 100, 32, 32, 101, 32, 32, 102, 32, 124, 32,
    48, 49, 50, 51, 52, 53, 54, 55, 56, 57, 97, 98, 99, 100, 101, 102,
    32, 124
  )

  /**
    * The default math context for precision and rounding of parsed `BigDecimal` values.
    */
  final val bigDecimalMathContext: MathContext = MathContext.DECIMAL128

  /**
    * The default exclusive limit of decimal digits in the mantissa of parsed `BigDecimal` values.
    */
  final val bigDecimalDigitsLimit: Int = 308

  /**
    * The default exclusive limit of the absolute scale of parsed `BigDecimal` values.
    */
  final val bigDecimalScaleLimit: Int = 6178

  /**
    * The default exclusive limit of decimal digits in parsed `BigInt` values.
    */
  final val bigIntDigitsLimit: Int = 308

  /**
    * Calculates a hash code for the first `len` chars of the given char array.
    *
    * @param cs the char array to hash
    * @param len the number of chars to hash
    * @return the hash code for the chars
    * @throws java.lang.NullPointerException if `cs` is `null`
    * @throws java.lang.ArrayIndexOutOfBoundsException if `len` exceeds the length of `cs`
    */
  final def toHashCode(cs: Array[Char], len: Int): Int = {
    var h, i = 0
    while (i < len) {
      h = (h << 5) + (cs(i) - h)
      i += 1
    }
    h
  }
}

private class Key {
  private[this] var hash: Int = _
  private[this] var bs: Array[Byte] = _
  private[this] var from: Int = _
  private[this] var to: Int = _

  @inline
  def set(hash: Int, bs: Array[Byte], from: Int, to: Int): Unit = {
    this.hash = hash
    this.bs = bs
    this.from = from
    this.to = to
  }

  @inline
  def clear(): Unit = bs = null

  @inline
  def copy: Key = {
    val len = to - from
    val bs1 = new Array[Byte](len)
    System.arraycopy(bs, from, bs1, 0, len)
    val k = new Key
    k.set(hash, bs1, 0, len)
    k
  }

  @inline
  override def hashCode: Int = hash

  @inline
  override def equals(obj: Any): Boolean = {
    val k = obj.asInstanceOf[Key]
    val off = from
    val koff = k.fromIndex
    val len = to - off
    if (k.toIndex - koff != len) return false
    val bs = this.bs
    val kbs = k.bytes
    var i = 0
    while (i < len && kbs(koff + i) == bs(off + i)) i += 1
    i == len
  }

  @inline
  override def toString: String = new String(bs, 0, from, to - from)

  @inline
  private def bytes: Array[Byte] = bs

  @inline
  private def fromIndex: Int = from

  @inline
  private def toIndex: Int = to
}
