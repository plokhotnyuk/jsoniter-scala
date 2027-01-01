# Flatten nested objects

JSON of the API is flat, but your classes are nested. There is no option for that, so choose one of two ways.

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
```

```scala mdoc:silent
case class Name(first: String, last: String)

case class Contact(email: String, name: Name)
```

## Use a class for JSON

Define a class with the same fields as JSON, and convert it. The codec is derived, so all options work, and new fields are
easy to add:

```scala mdoc:silent
case class ContactJson(email: String, first: String, last: String) {
  def toContact: Contact = Contact(email, Name(first, last))
}

object ContactJson {
  implicit val contactJsonCodec: JsonValueCodec[ContactJson] = JsonCodecMaker.make

  def from(x: Contact): ContactJson = ContactJson(x.email, x.name.first, x.name.last)
}
```

```scala mdoc
println(writeToString(ContactJson.from(Contact("ann@example.com", Name("Ann", "Lee")))))
println(readFromString[ContactJson]("""{"email":"ann@example.com","first":"Ann","last":"Lee"}""").toContact)
```

For large classes [chimney](https://github.com/scalalandio/chimney) or
[ducktape](https://github.com/arainko/ducktape) can write conversions for you.

## Hide the conversion in a codec

It allows to use `Contact` directly, and in other classes:

```scala mdoc:silent
implicit val contactCodec: JsonValueCodec[Contact] = new JsonValueCodec[Contact] {
  private val codec = ContactJson.contactJsonCodec

  def decodeValue(in: JsonReader, default: Contact): Contact =
    if (in.isNextToken('{')) {
      in.rollbackToken()
      codec.decodeValue(in, null).toContact
    } else in.readNullOrTokenError(default, '{')

  def encodeValue(x: Contact, out: JsonWriter): Unit = codec.encodeValue(ContactJson.from(x), out)

  def nullValue: Contact = null
}

implicit val contactsCodec: JsonValueCodec[List[Contact]] = JsonCodecMaker.make
```

```scala mdoc
println(writeToString(List(Contact("ann@example.com", Name("Ann", "Lee")))))
```

## Unwrap classes with one field

Classes that extend `AnyVal` and opaque types are always written as their values. For other classes with one field turn on
`withInlineOneValueClasses(true)`:

```scala mdoc:silent
case class Email(value: String)

val emailsCodec: JsonValueCodec[List[Email]] = JsonCodecMaker.make(CodecMakerConfig.withInlineOneValueClasses(true))
```

```scala mdoc
println(writeToString(List(Email("ann@example.com")))(using emailsCodec))
```
