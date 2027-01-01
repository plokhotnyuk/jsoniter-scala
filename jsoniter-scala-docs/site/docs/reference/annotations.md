# Annotations

Three annotations change the JSON of a single field, class, or enum value. They are in the
`com.github.plokhotnyuk.jsoniter_scala.macros` package.

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
```

| Annotation | Effect |
|---|---|
| `@named("...")` | Sets the JSON name of a field, an ADT leaf class or object, or an enum value |
| `@stringified` | Reads and writes numbers and booleans of the field as strings |
| `@transient` | Skips the field in both directions. It must have a default value |

```scala mdoc:silent
sealed trait Event

object Event {
  @named("user.login") case class Login(
    @named("user_id") @stringified id: Long,
    @transient session: String = ""
  ) extends Event
}

implicit val eventCodec: JsonValueCodec[Event] = JsonCodecMaker.make
```

```scala mdoc
println(writeToString[Event](Event.Login(9007199254740993L, "secret")))
println(readFromString[Event]("""{"type":"user.login","user_id":"1"}"""))
```

- `@named` has priority over [name mappers](codec-options.md#names)
- Import `macros._` or `macros.transient`, because `scala.transient` is available by default and does nothing, unless
  the [`scalaTransientSupport`](codec-options.md#output-of-fields) option is on
- `@stringified` keeps `Long` values above 2^53 safe for JavaScript, which rounds such numbers silently
