# Contribute

Improvements of docs, code, and tests are welcome. Ask questions in [the chat](https://gitter.im/plokhotnyuk/jsoniter-scala),
[open an issue](https://github.com/plokhotnyuk/jsoniter-scala/issues), or send a pull request.

## Get sources

The `gh-pages` branch has about 10 GB of benchmark results, so clone only the main one:

```sh
git clone --single-branch https://github.com/plokhotnyuk/jsoniter-scala.git
```

The build needs tags. If you work in a fork, get them from the original repository:

```sh
git remote add upstream https://github.com/plokhotnyuk/jsoniter-scala.git
git fetch --tags upstream
```

## Install tools

- JDK 17 or later, and [sbt](https://www.scala-sbt.org/)
- Node.js 20 for Scala.js
- Clang 15 or later for Scala Native. Use 17 or later, because Scala Native warns about bugs of earlier ones

On Ubuntu 24.04 or later:

```sh
sudo apt install clang libstdc++-12-dev libgc-dev
```

On macOS:

```sh
xcode-select --install
```

On both, get Node.js by [nvm](https://github.com/nvm-sh/nvm):

```sh
nvm install 20
```

## Run tests

Test one module for JVM, it's the fastest check:

```sh
sbt jsoniter-scala-coreJVM/test
```

Before a pull request, test all modules on all platforms, and check binary compatibility:

```sh
sbt clean +test +mimaReportBinaryIssues
```

See how well tests cover the code:

```sh
sbt ++2.13.18 clean coverage jsoniter-scala-coreJVM/test jsoniter-scala-circeJVM/test jsoniter-scala-macrosJVM/test jsoniter-scala-benchmarkJVM/test coverageReport
```

New versions are also tested with other projects by [the community build](https://github.com/scala/community-builds) for
Scala 2, and [the open community build](https://github.com/VirtusLab/community-build3) for Scala 3.

## Improve the site

Pages are Markdown files in `jsoniter-scala-docs/site`. All code samples are compiled and run by
[mdoc](https://scalameta.org/mdoc/), so the build fails when a sample is wrong. Build the site to
`jsoniter-scala-docs/target/site`:

```sh
sbt ++3.9.0! jsoniter-scala-docs/makeSite
```

## Try your changes in other projects

Publish a snapshot version to your local Ivy repository:

```sh
sbt clean +publishLocal
```

Or to the Maven one:

```sh
sbt clean +publishM2
```

## Update dependencies

List available updates of libraries and plugins:

```sh
sbt ";dependencyUpdates; reload plugins; dependencyUpdates; reload return"
```

## Measure performance

Start from [how to run benchmarks](../how-tos/run-benchmarks.md). Compare speed before and after your change.

## Add a benchmark

- Put its class to `jsoniter-scala-benchmark/shared/src/main`, near similar ones
- Add a spec that checks results of each method. Specs of `Decimal64` and `Opt` are shared by all platforms in
  `jsoniter-scala-benchmark/shared/src/test/scala-3`, and others are in the directory of each platform
- For Scala Native, add the class to the list in `Main.scala` of its directory, because classes can't be found in runtime
- Mark methods that use libraries of JVM only by `@Platforms(Array(Platform.JVM))`

## Run all benchmarks

Scripts run benchmarks on all JVMs, and store results in the `results` directory. They have paths to JVMs of our Linux
machine, so edit them first:

```sh
cd jsoniter-scala-benchmark && ./json.sh
```

`decimal64.sh` and `opt.sh` do the same for other groups.

## Release

This part is for maintainers. Check compatibility of binaries, sources, and behavior by
[the policy](../reference/compatibility.md). Then release on a machine with 16 GB of RAM or more:

```sh
sbt -java-home /usr/lib/jvm/jdk-17 -J-Xmx16g clean release
```

Don't push to GitHub until the new version can be downloaded from
[Maven Central](https://repo1.maven.org/maven2/com/github/plokhotnyuk/jsoniter-scala). Otherwise, checks of binary
compatibility fail in CI.

At the end, update the text of the tag in [the list of releases](https://github.com/plokhotnyuk/jsoniter-scala/releases).
