# Distinguish missing and null fields

In requests for a partial update, a missing field means "keep", and `null` means "clear".

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
```

## Use nested options

It needs no custom codecs:

```scala mdoc:silent
case class UserPatch(name: Option[String] = None, phone: Option[Option[String]] = None)

implicit val userPatchCodec: JsonValueCodec[UserPatch] = JsonCodecMaker.makeWithSkipNestedOptionValues
```

```scala mdoc
println(readFromString[UserPatch]("""{"name":"Ann"}""").phone)
println(readFromString[UserPatch]("""{"phone":null}""").phone)
println(readFromString[UserPatch]("""{"phone":"123"}""").phone)
println(writeToString(UserPatch(phone = Some(None))))
```

Then apply the patch:

```scala mdoc:silent
case class User(name: String, phone: Option[String])

def update(user: User, patch: UserPatch): User =
  User(patch.name.getOrElse(user.name), patch.phone.getOrElse(user.phone))
```

```scala mdoc
println(update(User("Ann", Some("123")), readFromString[UserPatch]("""{"phone":null}""")))
```

It works for maps too, where `null` removes an entry:

```scala mdoc:silent
val limitsCodec: JsonValueCodec[Map[String, Option[Int]]] = JsonCodecMaker.make

def updateAll(limits: Map[String, Int], patch: Map[String, Option[Int]]): Map[String, Int] =
  patch.foldLeft(limits) { case (acc, (key, value)) => value.fold(acc - key)(acc.updated(key, _)) }
```

```scala mdoc
println(updateAll(Map("day" -> 10, "week" -> 50), readFromString("""{"day":null,"week":60}""")(using limitsCodec)))
```

## Use your own type

Clear names are easier to read than `Some(None)`:

```scala mdoc:silent
sealed trait Change[+A]

object Change {
  case object Keep extends Change[Nothing]
  case object Clear extends Change[Nothing]
  case class Update[A](value: A) extends Change[A]
}

def changeCodec[A](codec: JsonValueCodec[A]): JsonValueCodec[Change[A]] = new JsonValueCodec[Change[A]] {
  def decodeValue(in: JsonReader, default: Change[A]): Change[A] =
    if (in.isNextToken('n')) in.readNullOrError(Change.Clear, "expected value or null")
    else {
      in.rollbackToken()
      Change.Update(codec.decodeValue(in, codec.nullValue))
    }

  def encodeValue(x: Change[A], out: JsonWriter): Unit = x match {
    case Change.Update(value) => codec.encodeValue(value, out)
    case Change.Clear => out.writeNull()
    case Change.Keep => out.encodeError("Keep can be only a default value of a field")
  }

  def nullValue: Change[A] = Change.Keep
}

case class ProductPatch(price: Change[BigDecimal] = Change.Keep, note: Change[String] = Change.Keep)

implicit val productPatchCodec: JsonValueCodec[ProductPatch] = {
  implicit val priceCodec: JsonValueCodec[Change[BigDecimal]] = changeCodec(JsonCodecMaker.make[BigDecimal])
  implicit val noteCodec: JsonValueCodec[Change[String]] = changeCodec(JsonCodecMaker.make[String])
  JsonCodecMaker.make
}
```

```scala mdoc
println(readFromString[ProductPatch]("""{"note":null}"""))
println(writeToString(ProductPatch(price = Change.Update(9.95))))
```

`Change.Keep` isn't written, because it is the default value of fields. So keep `transientDefault` turned on.
