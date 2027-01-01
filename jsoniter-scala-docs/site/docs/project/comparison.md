# Feature comparison

Choose a library, and compare it with jsoniter-scala side by side.

```scala mdoc:reset-object:invisible
import com.github.plokhotnyuk.jsoniter_scala.docs.Comparison
```

```scala mdoc:passthrough
println(Comparison.tables)
```

## How it was compared

We don't retell what docs promise. Each time when this page is built, all libraries get the same messages, and the table
shows what they did:

- **Error** means that the library refused the message. For wrong messages and attacks it is the safe answer
- **Skipped safely** means that the library ignored the unknown field without overflow of the stack
- **Accepted** means that the message was parsed. For wrong messages and attacks it is a risk
- A value, like `User(Ann,2)`, is what your code would get
- **Not found** in tables with configuration means that we found no such option in the API of the library, but you can often write
  a custom codec instead
- **Fixed limit** means that the library refused a huge value, and we found no option to change the limit
- **Needs extra code** means that there is no codec by default, so you write or configure it

Configuration is grouped as in jsoniter-scala: options of [codecs](../reference/codec-options.md) that are set in compile time, and
[options of routines](../reference/runtime-configuration.md) that can be changed for each call. Other libraries can set them in
other places, see "Where codecs are configured". The build checks that all these options exist in the compared versions.

"Basics" are taken from docs of libraries and Maven repositories on January 1, 2027. Options were tried by calling the
libraries, because names of some of them promise more than they do.

Libraries have default settings, and codecs are made in the simplest way from their docs. A lot of them can be
configured to be stricter, or to write other JSON.

Versions are the same as in [benchmarks](../../benchmarks/index.md): [the code](https://github.com/plokhotnyuk/jsoniter-scala/blob/master/jsoniter-scala-docs/src/main/scala/com/github/plokhotnyuk/jsoniter_scala/docs/ComparedLibraries.scala)
runs with Scala 3 on JVM. Libraries that read only strings get bytes decoded by `new String(bytes, UTF_8)`, that accepts broken
UTF-8.

Is something wrong or unfair? [Tell us](reporting.md), and we will fix it.

## When to choose another library

- You edit JSON without knowing its structure: take circe or play-json, and [make them faster](../how-tos/circe.md) with
  jsoniter-scala
- You need the same codecs for binary formats: look at borer, zio-blocks, or Jackson
- Types are known only at runtime: Jackson finds them by reflection
- Your API is described by Smithy: smithy4s generates all the code, and uses jsoniter-scala for JSON
- You show users which field is wrong: several libraries report a path to it, while jsoniter-scala reports a position. See
  [how to report errors](../how-tos/errors-for-clients.md)
