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
- **StackOverflowError** means that the library didn't refuse the message, but ran out of the stack. Handlers with
  `NonFatal` don't catch it, so one message can stop a thread or the whole application
- **Skipped safely** means that the library ignored the unknown field without overflow of the stack
- **Accepted** means that the message was parsed. For wrong messages and attacks it is a risk
- A value, like `User(Ann,2)`, is what your code would get
- **Not found** in tables with configuration means that we found no such option in the API of the library, but you can often write
  a custom codec instead
- **Fixed limit** means that the library refused a huge value, and we found no option to change the limit
- **Needs extra code** means that there is no codec by default, so you write or configure it
- **Used by default** and **Always** mean that no option is needed. **Yes by default** and **No by default** show what happens
  without the option

Configuration is grouped as in jsoniter-scala: options of [codecs](../reference/codec-options.md) that are set at compile time, and
[options of routines](../reference/runtime-configuration.md) that can be changed for each call. Other libraries can set them in
other places, see "Where codecs are configured". The build checks that all these options exist in the compared versions, and
[tests](https://github.com/plokhotnyuk/jsoniter-scala/blob/master/jsoniter-scala-docs/src/test/scala/com/github/plokhotnyuk/jsoniter_scala/docs/ComparedOptionsSpec.scala)
turn on options to check that they change results. Options for sizes of buffers are checked only for existence.

Reading and writing of huge arrays is checked by
[other tests](https://github.com/plokhotnyuk/jsoniter-scala/blob/master/jsoniter-scala-docs/src/test/scala/com/github/plokhotnyuk/jsoniter_scala/docs/HugeArraysSpec.scala):
54 MB of JSON with 2 million objects should be processed by JVM with 48 MB of memory. They read from a synchronous
`java.io.InputStream` and write to a `java.io.OutputStream`. circe-fs2, zio-json, and zio-schema-json get fs2 or ZIO
streams that are made from them.

Synchronous streams block the thread while they wait for data. Asynchronous ones, like fs2, ZIO, or Pekko streams, don't.
So they are compared in separate rows.

Other facts in "Basics" are taken from docs of libraries and Maven repositories on January 1, 2027.

Libraries have default settings, and codecs are made in the simplest way from their docs. A lot of them can be
configured to be stricter, or to write other JSON.

Versions are the same as in [benchmarks](../../benchmarks/index.md): [the code](https://github.com/plokhotnyuk/jsoniter-scala/blob/master/jsoniter-scala-docs/src/main/scala/com/github/plokhotnyuk/jsoniter_scala/docs/ComparedLibraries.scala)
runs with Scala 3 on JVM. Libraries that read only strings get bytes decoded by `new String(bytes, UTF_8)`, which accepts broken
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
