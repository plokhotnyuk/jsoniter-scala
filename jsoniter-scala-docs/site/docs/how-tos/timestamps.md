# Read and write timestamps, durations, and special numbers

`java.time` types are strings in the ISO-8601 format by default. Define codecs for other forms.

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
import java.time.Instant

val time = Instant.parse("2026-12-31T12:30:45.123456Z")
```

## Milliseconds

```scala mdoc:silent
val millisCodec = new JsonValueCodec[Instant] {
  def decodeValue(in: JsonReader, default: Instant): Instant = Instant.ofEpochMilli(in.readLong())

  def encodeValue(x: Instant, out: JsonWriter): Unit = out.writeVal(x.toEpochMilli)

  def nullValue: Instant = null
}
```

```scala mdoc
println(writeToString(time)(using millisCodec))
println(readFromString("1798720245123")(using millisCodec))
```

## Seconds with a fraction

`writeTimestampVal` writes them without rounding and allocations:

```scala mdoc:silent
val secondsCodec = new JsonValueCodec[Instant] {
  def decodeValue(in: JsonReader, default: Instant): Instant = {
    val x = in.readBigDecimal(null)
    if (x.abs > 100000000000L) in.decodeError("illegal timestamp")
    val seconds = x.setScale(0, BigDecimal.RoundingMode.FLOOR)
    Instant.ofEpochSecond(seconds.toLong, ((x - seconds) * 1000000000).toLong)
  }

  def encodeValue(x: Instant, out: JsonWriter): Unit = out.writeTimestampVal(x.getEpochSecond, x.getNano)

  def nullValue: Instant = null
}
```

```scala mdoc
println(writeToString(time)(using secondsCodec))
println(readFromString("1798720245.123456")(using secondsCodec))
println(readFromString("-0.5")(using secondsCodec))
```

Define one of them as implicit before the `make` call, and it is used for all `Instant` fields. To have different forms in
one class, use a wrapper class for one of them.

## Scala durations

`java.time.Duration` is supported, but `scala.concurrent.duration.FiniteDuration` isn't, because it has no standard form in
JSON. Choose yours, for example milliseconds:

```scala mdoc:silent
import scala.concurrent.duration._

case class Job(name: String, timeout: FiniteDuration)

implicit val jobCodec: JsonValueCodec[Job] = {
  implicit val durationCodec: JsonValueCodec[FiniteDuration] = new JsonValueCodec[FiniteDuration] {
    def decodeValue(in: JsonReader, default: FiniteDuration): FiniteDuration = {
      val x = in.readLong()
      if (x < 0 || x > 9223372036854L) in.decodeError("illegal duration")
      x.millis
    }

    def encodeValue(x: FiniteDuration, out: JsonWriter): Unit = out.writeVal(x.toMillis)

    def nullValue: FiniteDuration = null
  }
  JsonCodecMaker.make
}
```

```scala mdoc
println(writeToString(Job("backup", 5.minutes)))
```

## NaN and infinity

JSON has no such numbers, so writing of them is an error. If both sides agree, write strings:

```scala mdoc:silent
val doubleCodec = new JsonValueCodec[Double] {
  def decodeValue(in: JsonReader, default: Double): Double =
    if (in.isNextToken('"')) {
      in.rollbackToken()
      in.readString(null) match {
        case "NaN" => Double.NaN
        case "Infinity" => Double.PositiveInfinity
        case "-Infinity" => Double.NegativeInfinity
        case _ => in.decodeError("illegal number")
      }
    } else {
      in.rollbackToken()
      in.readDouble()
    }

  def encodeValue(x: Double, out: JsonWriter): Unit =
    if (java.lang.Double.isFinite(x)) out.writeVal(x)
    else out.writeVal(x.toString)

  def nullValue: Double = 0.0
}
```

```scala mdoc
println(writeToString(Double.PositiveInfinity)(using doubleCodec))
println(readFromString("\"NaN\"")(using doubleCodec))
```
