# Pass raw JSON through

Store or forward a part of JSON without parsing it, for example a payload of a webhook.

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
```

## Keep bytes of a field

```scala mdoc:silent
final class RawJson(val bytes: Array[Byte]) {
  override def toString: String = new String(bytes, "UTF-8")
}

implicit val rawCodec: JsonValueCodec[RawJson] = new JsonValueCodec[RawJson] {
  def decodeValue(in: JsonReader, default: RawJson): RawJson = new RawJson(in.readRawValAsBytes())

  def encodeValue(x: RawJson, out: JsonWriter): Unit = out.writeRawVal(x.bytes)

  def nullValue: RawJson = null
}

case class Webhook(id: Int, payload: RawJson)

implicit val webhookCodec: JsonValueCodec[Webhook] = JsonCodecMaker.make
```

```scala mdoc
println(readFromString[Webhook]("""{"id":1,"payload":{"a":[1, 2]}}"""))
println(writeToString(Webhook(2, new RawJson("[true]".getBytes))))
```

Raw bytes are copied as is, and [aren't validated](../reference/security.md#skipped-values-arent-validated). If the input
is untrusted, then [validate them](validate-json.md) before sending to others. For the `null` value, `payload` has 4 bytes
of `null`.

To embed values that another library serializes, call it in a custom codec: `out.writeRawVal(toJson(x).getBytes("UTF-8"))`.

## Keep unknown fields

Parse fields that you know, and hold others to not lose them:

```scala mdoc:silent
case class Claims(sub: String, other: Map[String, RawJson])

implicit val claimsCodec: JsonValueCodec[Claims] = new JsonValueCodec[Claims] {
  def decodeValue(in: JsonReader, default: Claims): Claims =
    if (in.isNextToken('{')) {
      var sub: String = null
      var other = Map.empty[String, RawJson]
      if (!in.isNextToken('}')) {
        in.rollbackToken()
        while ({
          val key = in.readKeyAsString()
          if (key == "sub") {
            if (sub ne null) in.duplicatedKeyError(key)
            sub = in.readString(null)
          } else {
            if (other.contains(key)) in.duplicatedKeyError(key)
            other = other.updated(key, rawCodec.decodeValue(in, null))
            if (other.size > 100) in.decodeError("too many fields")
          }
          in.isNextToken(',')
        }) ()
        if (!in.isCurrentToken('}')) in.objectEndOrCommaError()
      }
      if (sub eq null) in.requiredFieldError("sub")
      Claims(sub, other)
    } else in.readNullOrTokenError(default, '{')

  def encodeValue(x: Claims, out: JsonWriter): Unit = {
    out.writeObjectStart()
    out.writeKey("sub")
    out.writeVal(x.sub)
    x.other.foreach { case (key, value) =>
      out.writeKey(key)
      rawCodec.encodeValue(value, out)
    }
    out.writeObjectEnd()
  }

  def nullValue: Claims = null
}
```

```scala mdoc
println(readFromString[Claims]("""{"sub":"ann","exp":1798675200,"roles":["admin"]}"""))
```

Duplicated fields are errors, because other parsers can take another value of them. The number of fields is limited to protect
from collisions of hash codes.

## Read JSON from a string

Some systems put a whole JSON into a string value. Parse it by a `...Reentrant` call, because usual ones would break the
current reader:

```scala mdoc:silent
case class Order(id: Int)

def inString[A](codec: JsonValueCodec[A]): JsonValueCodec[A] = new JsonValueCodec[A] {
  def decodeValue(in: JsonReader, default: A): A = readFromStringReentrant(in.readString(null))(using codec)

  def encodeValue(x: A, out: JsonWriter): Unit = out.writeVal(writeToStringReentrant(x)(using codec))

  def nullValue: A = codec.nullValue
}

case class Envelope(topic: String, body: Order)

implicit val envelopeCodec: JsonValueCodec[Envelope] = {
  implicit val orderCodec: JsonValueCodec[Order] = inString(JsonCodecMaker.make[Order])
  JsonCodecMaker.make
}
```

```scala mdoc
println(writeToString(Envelope("orders", Order(1))))
println(readFromString[Envelope]("""{"topic":"orders","body":"{\"id\":1}"}"""))
```
