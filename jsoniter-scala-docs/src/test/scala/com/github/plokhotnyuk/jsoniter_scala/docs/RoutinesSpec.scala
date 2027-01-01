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

package com.github.plokhotnyuk.jsoniter_scala.docs

import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
import java.io.{ByteArrayInputStream, ByteArrayOutputStream, IOException, InputStream, OutputStream}
import java.nio.{BufferOverflowException, ByteBuffer, ReadOnlyBufferException}
import java.time._
import java.util.UUID

object RoutinesSpec {
  case class Device(id: Int, model: String)

  case class Values(
    long: Long = Long.MinValue,
    double: Double = -1.2345678901234567E-308,
    float: Float = -1.1754944E-38f,
    bigInt: BigInt = BigInt("-" + "9" * 100),
    bigDecimal: BigDecimal = BigDecimal("-1.234567890123456789012345678901234E-6000"),
    uuid: UUID = new UUID(-1, -1),
    duration: Duration = Duration.ofSeconds(Long.MinValue, 1),
    instant: Instant = Instant.MIN.plusNanos(1),
    localDateTime: LocalDateTime = LocalDateTime.MAX,
    offsetDateTime: OffsetDateTime = OffsetDateTime.of(LocalDateTime.MAX, ZoneOffset.ofHoursMinutesSeconds(-11, -11, -11)),
    offsetTime: OffsetTime = OffsetTime.of(LocalTime.MAX, ZoneOffset.ofHoursMinutesSeconds(-11, -11, -11)),
    period: Period = Period.of(Int.MinValue, Int.MinValue, Int.MinValue),
    zonedDateTime: ZonedDateTime = ZonedDateTime.of(LocalDateTime.MAX, ZoneId.of("America/Argentina/ComodRivadavia")),
    string: String = "\u0001€😀" * 50,
    boolean: Boolean = false
  )

  case class Tree(next: Option[Tree])
}

/** Checks claims of `reference/routines.md`. */
class RoutinesSpec extends DocsSpec {
  import RoutinesSpec._

  private given devices: JsonValueCodec[Device] = JsonCodecMaker.make
  private given strings: JsonValueCodec[String] = JsonCodecMaker.make
  private given doubles: JsonValueCodec[Double] = JsonCodecMaker.make
  private given lists: JsonValueCodec[List[String]] = JsonCodecMaker.make
  private val device = Device(1, "A")
  private val json = """{"id":1,"model":"A"}"""

  "Docs of routines" should {
    "tell the truth about streams" in {
      var isClosed = false
      val in = new ByteArrayInputStream(json.getBytes) {
        override def close(): Unit = isClosed = true
      }
      val out = new ByteArrayOutputStream {
        override def close(): Unit = isClosed = true
      }
      readFromStream[Device](in) shouldBe device
      writeToStream(device, out)
      isClosed shouldBe false
      out.reset()
      intercept[JsonWriterException](writeToStream(List("x" * 1000000, "\ud800"), out))
      out.size should be > 500000 // a part of JSON is already written
      var count = 0
      scanJsonValuesFromStream[Device](new ByteArrayInputStream((json + "\n" + json + "broken").getBytes)) { _ =>
        count += 1
        count < 2
      }
      count shouldBe 2
    }
    "tell the truth about byte buffers and parts of arrays" in {
      for (buf <- Seq(ByteBuffer.allocate(100), ByteBuffer.allocateDirect(100))) {
        buf.position(10)
        writeToByteBuffer(device, buf)
        buf.position shouldBe 10 + json.length
        buf.limit(buf.position).position(10)
        readFromByteBuffer[Device](buf) shouldBe device
        buf.position shouldBe 10 + json.length
        buf.limit(buf.position - 1).position(10)
        parseError(readFromByteBuffer[Device](buf)) shouldBe "unexpected end of input"
      }
      val buf = new Array[Byte](100)
      val end = writeToSubArray(device, buf, 10, 100)
      end shouldBe 10 + json.length
      readFromSubArray[Device](buf, 10, end) shouldBe device
    }
    "tell the truth about spare space" in {
      def spare[A](x: A, config: WriterConfig = WriterConfig)(using JsonValueCodec[A]): Int = {
        val length = writeToArray(x, config).length
        (0 to 1000).find { n =>
          try writeToSubArray(x, new Array[Byte](length + n), 0, length + n, config) == length
          catch {
            case _: ArrayIndexOutOfBoundsException => false
          }
        }.get
      }

      given JsonValueCodec[Values] = JsonCodecMaker.make(CodecMakerConfig.withTransientDefault(false))
      given longs: JsonValueCodec[Long] = JsonCodecMaker.make
      given floats: JsonValueCodec[Float] = JsonCodecMaker.make
      given bigInts: JsonValueCodec[BigInt] = JsonCodecMaker.make
      given bigDecimals: JsonValueCodec[BigDecimal] = JsonCodecMaker.make
      given durations: JsonValueCodec[Duration] = JsonCodecMaker.make
      given instants: JsonValueCodec[Instant] = JsonCodecMaker.make
      given periods: JsonValueCodec[Period] = JsonCodecMaker.make
      given dateTimes: JsonValueCodec[OffsetDateTime] = JsonCodecMaker.make
      given zonedDateTimes: JsonValueCodec[ZonedDateTime] = JsonCodecMaker.make
      given trees: JsonValueCodec[Tree] = JsonCodecMaker.make(CodecMakerConfig.withAllowRecursiveTypes(true))
      val spares = Seq(
        spare(Values()), spare(""), spare("é" * 100), spare("\u0001" * 100), spare(1L), spare(0.0), spare(1.5E300), spare(1.5f), spare(BigInt(1)),
        spare(BigDecimal("1.5")), spare(Duration.ZERO), spare(Instant.EPOCH), spare(Period.ZERO),
        spare(OffsetDateTime.parse("2026-12-31T12:30Z")), spare(ZonedDateTime.parse("2026-12-31T12:30Z[UTC]"))
      )
      spares.max should (be > 30 and be <= 46)
      for (step <- Seq(1, 8, 100, 400); depth <- Seq(1, 2, 20)) {
        val tree = (1 until depth).foldLeft(Tree(None))((x, _) => Tree(Some(x)))
        spare(tree, WriterConfig.withIndentionStep(step)) should be <= Math.max(46, step * depth + 10)
      }
    }
    "tell the truth about nested calls" in {
      val messages = (1 to 3).map(i => s"\"{\\\"id\\\":$i,\\\"model\\\":\\\"A\\\"}\"").mkString(" ").getBytes

      def parse(scan: (InputStream, String => Boolean) => Unit): Option[List[Int]] =
        try {
          val ids = List.newBuilder[Int]
          scan(new ByteArrayInputStream(messages), { x => ids += readFromString[Device](x).id; true })
          Some(ids.result())
        } catch {
          case _: Exception => None
        }

      parse((in, f) => scanJsonValuesFromStream[String](in)(f)) should not be Some(List(1, 2, 3))
      parse((in, f) => scanJsonValuesFromStreamReentrant[String](in)(f)) shouldBe Some(List(1, 2, 3))
      val names = Class.forName("com.github.plokhotnyuk.jsoniter_scala.core.package$").getMethods.map(_.getName)
        .filter(_.matches("(readFrom|writeTo|scanJson)\\w+")).filterNot(_.contains("$")).toSet
      names.size shouldBe 24
      for (name <- names if !name.endsWith("Reentrant")) names should contain(name + "Reentrant")
    }
    "tell the truth about exceptions" in {
      intercept[JsonReaderException](readFromString[Device]("{"))
      for (x <- Seq(Double.NaN, Double.PositiveInfinity)) intercept[JsonWriterException](writeToString(x))
      intercept[JsonWriterException](writeToString("\ud800"))
      intercept[NullPointerException](readFromString[Device](null: String))
      intercept[NullPointerException](writeToArray(null: Device))
      intercept[ArrayIndexOutOfBoundsException](writeToSubArray(device, new Array[Byte](10), 0, 10))
      intercept[ArrayIndexOutOfBoundsException](writeToSubArray(device, new Array[Byte](10), 0, 11))
      intercept[ArrayIndexOutOfBoundsException](readFromSubArray[Device](new Array[Byte](10), 5, 4))
      intercept[BufferOverflowException](writeToByteBuffer(device, ByteBuffer.allocate(10)))
      intercept[BufferOverflowException](writeToByteBuffer(device, ByteBuffer.allocateDirect(10)))
      intercept[ReadOnlyBufferException](writeToByteBuffer(device, ByteBuffer.allocate(100).asReadOnlyBuffer))
      intercept[ReadOnlyBufferException](writeToByteBuffer(device, ByteBuffer.allocateDirect(100).asReadOnlyBuffer))
      intercept[IOException](readFromStream[Device](new InputStream {
        def read(): Int = throw new IOException
      }))
      intercept[IOException](writeToStream(device, new OutputStream {
        def write(b: Int): Unit = throw new IOException
      }))
    }
  }
}
