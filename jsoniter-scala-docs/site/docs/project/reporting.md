# Report an issue

Every report helps. Pick the right place, and add details that let us reproduce the problem.

## Choose the place

| What you have | Where to go |
|---|---|
| A question | [The chat](https://gitter.im/plokhotnyuk/jsoniter-scala). Look at [how-tos](../how-tos/index.md) and [known issues](known-issues.md) before |
| A bug, like wrong JSON or an error of compilation | [A new issue](https://github.com/plokhotnyuk/jsoniter-scala/issues/new) |
| **A vulnerability** | [A private report](https://github.com/plokhotnyuk/jsoniter-scala/security/advisories/new), never a public issue. See [below](#report-a-vulnerability) |
| Slow parsing, serialization, or compilation | [A new issue](https://github.com/plokhotnyuk/jsoniter-scala/issues/new) with [numbers](#report-slow-code) |
| An idea | [A new issue](https://github.com/plokhotnyuk/jsoniter-scala/issues/new) that starts from your problem, not from a solution |
| A mistake in docs | The "Improve this page" link at the bottom of each page, it opens a pull request |

Search [existing issues](https://github.com/plokhotnyuk/jsoniter-scala/issues?q=is%3Aissue) first, including closed ones. If yours is there, add
your case to it.

## Report a bug

The best report is a script that anyone can run. Save it as `bug.sc`, make it as short as possible, and check it by
`scala-cli bug.sc`:

```scala mdoc:directives
//> using scala 3
//> using repository https://central.sonatype.com/repository/maven-snapshots
//> using dep com.github.plokhotnyuk.jsoniter-scala::jsoniter-scala-core::@VERSION@
//> using compileOnly.dep com.github.plokhotnyuk.jsoniter-scala::jsoniter-scala-macros::@VERSION@
```

```scala mdoc:silent
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros._

case class Device(id: Int, model: Option[String])

implicit val deviceCodec: JsonValueCodec[Device] = JsonCodecMaker.make
```

```scala mdoc
println(readFromString[Device]("""{"id":1,"model":null}"""))
```

Add to it:

- What you expected, and what you got, with the whole error message
- Versions of jsoniter-scala and Scala, and of JDK, Scala.js, or Scala Native
- The last version that worked, if it is a regression

Replace private data in JSON and in hex dumps of errors, because issues are public.

For wrong or slow generated code, also add the code that is
[printed by the compiler](../reference/make-methods.md#print-generated-code).

## Report slow code

Attach a [JMH](https://github.com/openjdk/jmh) benchmark with your message and types, its results, and your hardware and JVM.
See [how to run benchmarks](../how-tos/run-benchmarks.md) for reliable numbers.

For slow compilation, add the number of codecs, and try [these tips](../how-tos/compilation-time.md) first.

## Report a vulnerability

Don't open a public issue, a pull request, or a chat message: attackers read them too. Use
[a private report](https://github.com/plokhotnyuk/jsoniter-scala/security/advisories/new) on GitHub, which only maintainers can see:

1. Open the "Security and quality" tab of the repository, and press "Report a vulnerability"
2. Describe the impact, and add the smallest input and code that show it, in the same way as for bugs
3. Discuss the fix there. After the release, the report can be published as an advisory that mentions you

These are vulnerabilities, when they happen with default settings and untrusted input:

- A small message takes a lot of CPU time or memory
- A crash of JVM, or access to data of other messages
- JSON that is accepted, but is parsed to wrong values

These aren't, because they are [documented](../reference/security.md):

- Problems after you increased limits, or turned on [options that need care](../reference/security.md#options-that-need-care)
- Long input without a limit of its length
- Illegal JSON inside of skipped and raw values

Fixes are released for the latest version, so [update regularly](../reference/compatibility.md#get-updates).
