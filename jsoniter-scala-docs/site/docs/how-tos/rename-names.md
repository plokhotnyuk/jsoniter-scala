# Rename fields, classes, and enum values

Keep names in Scala idiomatic when JSON uses other ones.

```scala mdoc:reset-object:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._
```

## Rename all fields

```scala mdoc:silent
case class Device(deviceId: Int, osVersion: String)

val snakeCaseCodec: JsonValueCodec[Device] =
  JsonCodecMaker.make(CodecMakerConfig.withFieldNameMapper(JsonCodecMaker.enforce_snake_case))
```

```scala mdoc
println(writeToString(Device(1, "17"))(using snakeCaseCodec))
```

There are also `enforceCamelCase`, `EnforcePascalCase`, and `enforce-kebab-case` mappers, see
[results for different names](../reference/codec-options.md#names).

## Rename some fields

Use the `@named` annotation. If you can't change the class, then map names in the configuration:

```scala mdoc:silent
val customCodec: JsonValueCodec[Device] = JsonCodecMaker.make(CodecMakerConfig.withFieldNameMapper {
  case "deviceId" => "id"
  case x => JsonCodecMaker.enforce_snake_case(x)
})
```

```scala mdoc
println(writeToString(Device(1, "17"))(using customCodec))
```

The mapper is applied to fields of nested classes too. To avoid that for one of them, define its own implicit codec.

## Rename classes in the discriminator

The mapper gets full names, so shorten them by `simpleClassName` first:

```scala mdoc:silent
sealed trait Event

object Event {
  case class UserCreated(id: Int) extends Event
  @named("removed") case class UserDeleted(id: Int) extends Event
}

val eventCodec: JsonValueCodec[Event] = JsonCodecMaker.make(CodecMakerConfig
  .withAdtLeafClassNameMapper(x => JsonCodecMaker.enforce_snake_case(JsonCodecMaker.simpleClassName(x))))
```

```scala mdoc
println(writeToString[Event](Event.UserCreated(1))(using eventCodec))
println(writeToString[Event](Event.UserDeleted(1))(using eventCodec))
```

## Rename values of enums

Java enums, and Scala 3 enums that extend `java.lang.Enum`, are strings in JSON, and have their own mapper:

```scala mdoc:silent
enum Level extends java.lang.Enum[Level]:
  case High, Low

val levelsCodec: JsonValueCodec[List[Level]] =
  JsonCodecMaker.make(CodecMakerConfig.withJavaEnumValueNameMapper(JsonCodecMaker.enforce_snake_case))
```

```scala mdoc
println(writeToString(List(Level.High, Level.Low))(using levelsCodec))
```

`@named` works for cases of such enums too. Names are case-sensitive when parsed.

For enums of [Enumeratum](https://github.com/lloydmeta/enumeratum) use `makeWithoutDiscriminator` with `@named`. To take names
from `entryName`, [convert them from strings](unions-and-refined-types.md#convert-from-another-type) by `withNameOption`.

## Use the same rules everywhere

Put the configuration in an `inline def`, as in [the tutorial](../tutorials/compile-time-configuration.md#share-a-configuration).
There are no global settings.
