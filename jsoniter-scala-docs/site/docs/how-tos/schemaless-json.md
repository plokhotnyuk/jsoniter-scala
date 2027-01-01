# Parse schemaless JSON

When fields aren't known in advance, parse JSON to the AST of [circe](https://circe.github.io/circe/) by jsoniter-scala. Add
the `jsoniter-scala-circe` [module](../reference/modules.md).

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.circe.JsoniterScalaCodec._
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
import io.circe.Json

val json = readFromString[Json]("""{"user":{"name":"Ann","age":30},"tags":["a","b"]}""")
```

## Read values

```scala mdoc
println(json.hcursor.downField("user").get[Int]("age"))
println(json.hcursor.downField("tags").downN(0).as[String])
println(json.asObject.map(_.keys.toList))
```

## Change values

```scala mdoc:silent
val changed = json.hcursor.downField("user").downField("name").withFocus(_ => Json.fromString("Bob")).top
```

```scala mdoc
println(changed.map(x => writeToString(x)))
```

## Mix with your classes

Usually only a part of JSON is unknown. Use `Json` for it, and case classes for the rest, which is faster and checked by the
compiler:

```scala mdoc:silent
case class Event(id: Long, data: Json, labels: Map[String, Json] = Map.empty)

implicit val eventCodec: JsonValueCodec[Event] = JsonCodecMaker.make
```

```scala mdoc
println(readFromString[Event]("""{"id":1,"data":[1,null],"labels":{"x":true}}""").data.noSpaces)
```

- Numbers are exact: `1.10` keeps its zero, and long numbers aren't rounded
- Too long numbers and too deep nesting are errors, see [limits](../reference/circe.md#differences-from-circe)
- If you don't look into the unknown part, [keep it raw](raw-json.md)
