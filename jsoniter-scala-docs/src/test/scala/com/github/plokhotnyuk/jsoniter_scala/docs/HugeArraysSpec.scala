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

import java.io._
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets.UTF_8
import java.nio.file.Paths
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec

/** Checks rows of the feature comparison about huge arrays. */
class HugeArraysSpec extends AnyWordSpec with Matchers {
  "Libraries" should {
    "read and write arrays that are larger than the memory only as it is shown in the comparison" in {
      val process = new ProcessBuilder(Paths.get(System.getProperty("java.home"), "bin", "java").toString, "-Xmx48m", "-cp",
        System.getProperty("java.class.path"), HugeArrays.getClass.getName.stripSuffix("$")).redirectErrorStream(true).start()
      val output = new String(process.getInputStream.readAllBytes, UTF_8)
      process.waitFor()
      val results = output.linesIterator.filter(_.contains(" => ")).map { line =>
        val Array(name, result) = line.split(" => ", 2)
        (name, result)
      }.toSeq
      withClue(output)(results.map(_._1) shouldBe HugeArrays.names)
      results.filter(_._2 != "OK") shouldBe Seq(
        ("jsoniter-scala reads to List", "OutOfMemoryError"), // checks that the memory is limited
        ("fory-json-scala reads by fromJson", "OutOfMemoryError"),
        ("fory-json-scala writes", "OutOfMemoryError"),
        ("json4s-native reads by pull parser", "OutOfMemoryError"))
    }
  }
}

// Is started in a separate JVM with a small heap
object HugeArrays {
  private val count = 2000000
  private val record = """{"name":"Ann","age":12345}""".getBytes(UTF_8)
  private val size = (record.length + 1L) * count + 1

  private class Input extends InputStream {
    private var pos = 0L

    def read(): Int =
      if (pos >= size) -1
      else {
        pos += 1
        at(pos - 1)
      }

    override def read(buf: Array[Byte], from: Int, len: Int): Int =
      if (pos >= size) -1
      else {
        val n = Math.min(len, size - pos).toInt
        var i = 0
        while (i < n) {
          buf(from + i) = at(pos + i)
          i += 1
        }
        pos += n
        n
      }

    private def at(i: Long): Byte =
      if (i == 0) '['
      else if (i == size - 1) ']'
      else {
        val j = ((i - 1) % (record.length + 1)).toInt
        if (j < record.length) record(j)
        else ','
      }
  }

  private class Output extends OutputStream {
    var total = 0L

    def write(b: Int): Unit = total += 1

    override def write(buf: Array[Byte], from: Int, len: Int): Unit = total += len
  }

  private val ann = User("Ann", 12345)
  private val lazyUsers: Iterable[User] = new Iterable[User] {
    def iterator: Iterator[User] = Iterator.fill(HugeArrays.count)(ann)
  }

  private def reads(name: String)(f: (InputStream, User => Unit) => Unit): (String, () => Boolean) = (name, () => {
    var n = 0
    f(new Input, x => if (x == ann) n += 1)
    n == count
  })

  private def writes(name: String)(f: OutputStream => Unit): (String, () => Boolean) = (name, () => {
    val out = new Output
    f(out)
    out.total == size
  })

  private val jsoniterScala = {
    import com.github.plokhotnyuk.jsoniter_scala.core._
    import com.github.plokhotnyuk.jsoniter_scala.macros._

    given JsonValueCodec[User] = JsonCodecMaker.make
    Seq(
      reads("jsoniter-scala reads to List")((in, f) => readFromStream[List[User]](in)(using JsonCodecMaker.make).foreach(f)),
      reads("jsoniter-scala reads")((in, f) => scanJsonArrayFromStream[User](in) { x =>
        f(x)
        true
      }),
      writes("jsoniter-scala writes")(out => writeToStream(lazyUsers.iterator, out)(using JsonCodecMaker.make[Iterator[User]])))
  }

  private val smithy4sJson = {
    import com.github.plokhotnyuk.jsoniter_scala.core._
    import com.github.plokhotnyuk.jsoniter_scala.macros._
    import smithy4s.schema.Schema.{int, string, struct}

    given JsonCodec[User] = smithy4s.json.Json.deriveJsonCodec(using
      struct(string.required[User]("name", _.name), int.required[User]("age", _.age))(User.apply))
    Seq(
      reads("smithy4s-json reads")((in, f) => scanJsonArrayFromStream[User](in) { x =>
        f(x)
        true
      }),
      writes("smithy4s-json writes")(out => writeToStream(lazyUsers.iterator, out)(using JsonCodecMaker.make[Iterator[User]])))
  }

  private val circeJson = {
    import _root_.fs2.io.readInputStream
    import cats.effect.IO
    import cats.effect.unsafe.implicits.global
    import com.github.plokhotnyuk.jsoniter_scala.circe.JsoniterScalaCodec._
    import com.github.plokhotnyuk.jsoniter_scala.core._
    import com.github.plokhotnyuk.jsoniter_scala.macros._
    import io.circe._
    import io.circe.generic.semiauto._

    given Codec[User] = deriveCodec
    Seq(
      reads("circe reads by circe-fs2") { (in, f) =>
        readInputStream(IO(in), 65536).through(io.circe.fs2.byteArrayParser).through(io.circe.fs2.decoder[IO, User])
          .foreach(x => IO(f(x))).compile.drain.unsafeRunSync()
      },
      reads("circe with jsoniter-scala reads")((in, f) => scanJsonArrayFromStream[Json](in) { x =>
        f(x.as[User].fold(throw _, identity))
        true
      }),
      writes("circe with jsoniter-scala writes") { out =>
        writeToStream(lazyUsers.iterator.map(Encoder[User].apply), out)(using JsonCodecMaker.make[Iterator[Json]])
      })
  }

  private val playJsonJsoniter = {
    import com.evolutiongaming.jsonitertool.PlayJsonJsoniter._
    import com.github.plokhotnyuk.jsoniter_scala.core._
    import com.github.plokhotnyuk.jsoniter_scala.macros._
    import play.api.libs.json._

    given Format[User] = Json.format
    Seq(
      reads("play-json with jsoniter-scala reads")((in, f) => scanJsonArrayFromStream[JsValue](in) { x =>
        f(x.as[User])
        true
      }),
      writes("play-json with jsoniter-scala writes") { out =>
        writeToStream(lazyUsers.iterator.map(x => Json.toJson(x)), out)(using JsonCodecMaker.make[Iterator[JsValue]])
      })
  }

  private val borer = {
    import io.bullet.borer._
    import io.bullet.borer.derivation.MapBasedCodecs._

    given Codec[User] = deriveCodec
    given Encoder[Iterator[User]] = Encoder((w, x) => w.writeIterator(x))
    Seq(
      reads("borer reads") { (in, f) =>
        val reader = Json.reader(in)
        reader.readArrayStart()
        while (!reader.tryReadBreak()) f(reader.read[User]())
      },
      writes("borer writes")(out => Json.encode(lazyUsers.iterator).to(out).result))
  }

  private val foryJson = {
    import org.apache.fory.json.scala.ForyJsonScala

    val json = ForyJsonScala.builder().build()
    Seq(
      reads("fory-json-scala reads by newArrayStreamDecoder") { (in, f) =>
        val decoder = json.newArrayStreamDecoder(classOf[User], 1000) // the limit for bytes of an element
        val buf = new Array[Byte](65536)
        var n = in.read(buf)
        while (n > 0) {
          val chunk = ByteBuffer.wrap(buf, 0, n)
          while (decoder.decodeNext(chunk)) f(decoder.value())
          n = in.read(buf)
        }
        decoder.finish()
      },
      reads("fory-json-scala reads by fromJson")((in, f) => json.fromJson(in, classOf[Array[User]]).foreach(f)),
      writes("fory-json-scala writes")(out => json.writeJsonTo(Array.fill(count)(ann), out)))
  }

  private val jackson = {
    import tools.jackson.databind.json.JsonMapper
    import tools.jackson.module.scala.DefaultScalaModule

    val mapper = JsonMapper.builder().addModule(DefaultScalaModule).build()
    Seq(
      reads("jackson-module-scala reads") { (in, f) =>
        val users = mapper.readerFor(classOf[User]).readValues[User](in)
        while (users.hasNext) f(users.next())
      },
      writes("jackson-module-scala writes")(out => mapper.writeValue(out, lazyUsers.iterator)))
  }

  @scala.annotation.nowarn
  private val json4s = {
    import org.json4s._
    import org.json4s.native.JsonParser

    given Formats = DefaultFormats
    Seq(
      reads("json4s-native reads by pull parser")((in, f) => JsonParser.parse(new InputStreamReader(in), (parser: JsonParser.Parser) => {
        var token = parser.nextToken
        while (token != JsonParser.End) {
          if (token == JsonParser.CloseObj) f(ann)
          token = parser.nextToken
        }
      })),
      writes("json4s writes by JsonWriter.streaming") { out =>
        val writer = new OutputStreamWriter(out)
        val array = JsonWriter.streaming(writer, alwaysEscapeUnicode = false).startArray()
        lazyUsers.foreach(x => array.addJValue(Extraction.decompose(x)))
        array.endArray()
        writer.flush()
      })
  }

  private val uPickle = {
    import upickle.core.{ArrVisitor, SimpleVisitor, Visitor}
    import upickle.default._

    given ReadWriter[User] = macroRW
    Seq(
      reads("uPickle reads by a visitor")((in, f) => ujson.Readable.fromReadable(in).transform(new SimpleVisitor[Any, Unit] {
        def expectedMsg: String = "expected array"

        override def visitArray(length: Int, index: Int): ArrVisitor[Any, Unit] = new ArrVisitor[Any, Unit] {
          def subVisitor: Visitor[?, ?] = reader[User]

          def visitValue(x: Any, index: Int): Unit = f(x.asInstanceOf[User])

          def visitEnd(index: Int): Unit = ()
        }
      })),
      writes("uPickle writes")(out => writeToOutputStream(lazyUsers, out)))
  }

  private val weePickle = {
    import com.rallyhealth.weejson.v1.jackson.{FromJson, ToJson}
    import com.rallyhealth.weepickle.v1.core.{ArrVisitor, SimpleVisitor, Visitor}
    import com.rallyhealth.weepickle.v1.WeePickle._

    given FromTo[User] = macroFromTo
    Seq(
      reads("weePickle reads by a visitor")((in, f) => FromJson(in).transform(new SimpleVisitor[Any, Unit] {
        def expectedMsg: String = "expected array"

        override def visitArray(length: Int): ArrVisitor[Any, Unit] = new ArrVisitor[Any, Unit] {
          def subVisitor: Visitor[?, ?] = to[User]

          def visitValue(x: Any): Unit = f(x.asInstanceOf[User])

          def visitEnd(): Unit = ()
        }
      })),
      writes("weePickle writes")(out => FromScala(lazyUsers).transform(ToJson.outputStream(out))))
  }

  private val zioBlocks = {
    import zio.blocks.schema.Schema
    import zio.blocks.schema.json._

    val codec = Schema.derived[User].derive(JsonCodecDeriver)
    Seq(
      reads("zio-blocks reads by an own codec")((in, f) => new JsonCodec[Unit] {
        def decodeValue(in: JsonReader): Unit = {
          in.nextTokenOrError('[')
          while ({
            f(codec.decodeValue(in))
            in.isNextToken(',')
          }) ()
          if (!in.isCurrentToken(']')) in.arrayEndOrCommaError()
        }

        def encodeValue(x: Unit, out: JsonWriter): Unit = ()
      }.decode(in).fold(throw _, identity)),
      writes("zio-blocks writes by an own codec")(out => new JsonCodec[Iterator[User]] {
        def decodeValue(in: JsonReader): Iterator[User] = Iterator.empty

        def encodeValue(x: Iterator[User], out: JsonWriter): Unit = {
          out.writeArrayStart()
          while (x.hasNext) codec.encodeValue(x.next(), out)
          out.writeArrayEnd()
        }
      }.encode(lazyUsers.iterator, out)))
  }

  private val zioJson = {
    import zio._
    import zio.json._
    import zio.stream._

    given JsonCodec[User] = DeriveJsonCodec.gen
    Seq(
      reads("zio-json reads")((in, f) => run(ZStream.fromInputStream(in).via(ZPipeline.utf8Decode)
        .mapConcatChunk(x => Chunk.fromArray(x.toCharArray))
        .via(JsonDecoder[User].decodeJsonPipeline(JsonStreamDelimiter.Array)).runForeach(x => ZIO.succeed(f(x))))),
      writes("zio-json writes")(out => run(ZStream.fromIterator(lazyUsers.iterator)
        .via(JsonEncoder[User].encodeJsonArrayPipeline).runForeach(x => ZIO.succeed(out.write(x))))))
  }

  private val zioSchemaJson = {
    import zio._
    import zio.schema._
    import zio.schema.codec.JsonCodec
    import zio.stream._

    val codec = JsonCodec.schemaBasedBinaryCodec[User](JsonCodec.Configuration(treatStreamsAsArrays = true))(using DeriveSchema.gen[User])
    Seq(
      reads("zio-schema-json reads") { (in, f) =>
        run(ZStream.fromInputStream(in).via(codec.streamDecoder).runForeach(x => ZIO.succeed(f(x))))
      },
      writes("zio-schema-json writes") { out =>
        run(ZStream.fromIterator(lazyUsers.iterator).via(codec.streamEncoder).runForeach(x => ZIO.succeed(out.write(x))))
      })
  }

  private def run[A](effect: zio.ZIO[Any, Throwable, A]): A = zio.Unsafe.unsafe { implicit unsafe =>
    zio.Runtime.default.unsafe.run(effect).getOrThrow()
  }

  private val checks = jsoniterScala ++ borer ++ circeJson ++ foryJson ++ jackson ++ json4s ++ playJsonJsoniter ++ smithy4sJson ++
    uPickle ++ weePickle ++ zioBlocks ++ zioJson ++ zioSchemaJson

  def names: Seq[String] = checks.map(_._1)

  def main(args: Array[String]): Unit = {
    checks.foreach { case (name, check) =>
      val result =
        try {
          if (check()) "OK"
          else "Wrong result"
        } catch {
          case ex: Throwable => Iterator.iterate(ex)(_.getCause).takeWhile(_ ne null).toSeq.last.getClass.getSimpleName
        }
      println(s"$name => $result")
    }
    System.exit(0) // stops threads of effect systems
  }
}
