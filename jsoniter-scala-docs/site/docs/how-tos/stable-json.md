# Keep JSON stable

Renaming of a field or a changed option can break clients without errors of the compiler. Tests find that early.

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
```

## Separate classes for JSON from the model

Classes of messages should look like JSON, and change only with the API. Convert them to your domain model by hand, or by
[chimney](https://github.com/scalalandio/chimney) or [ducktape](https://github.com/arainko/ducktape). Then codecs are
derived without tricks, and refactoring of the model is safe.

## Test both directions

```scala mdoc:silent
case class Order(id: Int, items: List[String] = Nil, note: Option[String] = None)

implicit val orderCodec: JsonValueCodec[Order] = JsonCodecMaker.make

def check(x: Order, json: String): Unit = {
  assert(writeToString(x) == json)
  assert(readFromString[Order](json) == x)
}
```

```scala mdoc:silent
check(Order(1, List("Mixer"), Some("gift")), """{"id":1,"items":["Mixer"],"note":"gift"}""")
check(Order(1), """{"id":1}""")
```

Write JSON in tests as text, because a round trip alone doesn't notice renamed fields. Cover:

- All fields filled, and all optional ones empty
- Each case of ADTs
- Old messages without new fields

## Change classes without breaking clients

| Change | Old JSON is parsed |
|---|---|
| Add a field with a default value, an option, or a collection | Yes |
| Add a required field | No |
| Remove a field | Yes, unless unknown fields are errors |
| Rename a field | Only with `@named` for the old name |
| Add a case of an ADT | Yes, but [old clients can't read it](adt-representations.md#accept-unknown-cases) |

For new releases of the library see [the compatibility policy](../reference/compatibility.md).
