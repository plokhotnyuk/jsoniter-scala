# Contribute

Improvements of docs, code, and tests are welcome. Found a problem, but don't want to fix it? [Report it](reporting.md).

## Send a pull request

1. For a new feature or a big change, [open an issue](https://github.com/plokhotnyuk/jsoniter-scala/issues) first, to agree on it before you
   spend time. Start from [good first issues](https://github.com/plokhotnyuk/jsoniter-scala/issues?q=is%3Aissue+is%3Aopen+label%3A%22good+first+issue%22) if you
   look for a task
2. [Fork](https://github.com/plokhotnyuk/jsoniter-scala/fork) the repository, and create a branch from `master`
3. Add a test that fails, then fix it. Change both versions of macros, for Scala 2 and Scala 3, and all platforms when they
   have the same code
4. [Run tests](#run-tests), and [measure](#measure-performance) if you touched hot code
5. Open a pull request that solves one problem. Write "Fixes #123" in its description to close the issue automatically

GitHub Actions run tests for all platforms on JDK 17 and 25.

Did AI write a part of your code? Check it as your own, because you answer questions in the review.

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
- Node.js 24 for Scala.js. Tests of modules for Wasm need 22 or later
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
nvm install 24
```

## Run tests

Test one module for JVM, it's the fastest check:

```sh
sbt jsoniter-scala-coreJVM/test
```

Test it for JS and Wasm. They have own sources in `js` and `wasm` directories of `jsoniter-scala-core` and
`jsoniter-scala-decimal64`, so change both:

```sh
sbt jsoniter-scala-coreJS/test jsoniter-scala-coreWASM/test
```

If `node` in `PATH` is older than 22, set the path to a newer one for Wasm by the `NODE_WASM` environment variable.

Before a pull request, test all modules on all platforms, and check binary compatibility and license headers:

```sh
sbt clean +test +mimaReportBinaryIssues +headerCheckAll
```

See how well tests cover the code:

```sh
sbt ++2.13.18 clean coverage jsoniter-scala-coreJVM/test jsoniter-scala-circeJVM/test jsoniter-scala-macrosJVM/test jsoniter-scala-benchmarkJVM/test coverageReport
```

New versions are also tested with other projects by [the community build](https://github.com/scala/community-build) for
Scala 2, and [the open community build](https://github.com/VirtusLab/community-build3) for Scala 3.

## Improve the site

After merging to `master` the `site` workflow publishes pages, and [benchmarks for browsers](../how-tos/run-benchmarks.md#run-in-browsers)
that are built from the same sources.

Pages are Markdown files in `jsoniter-scala-docs/site`. All code samples are compiled and run by
[mdoc](https://scalameta.org/mdoc/), so the build fails when a sample is wrong. Build the site to
`jsoniter-scala-docs/target/site`:

```sh
sbt ++3.9.0! jsoniter-scala-docs/makeSite
```

Browse it at [localhost:8000](http://localhost:8000) by any HTTP server, because Safari blocks styles of local files:

```sh
python3 -m http.server 8000 --bind 127.0.0.1 -d jsoniter-scala-docs/target/site
```

After each edit build the site again, and refresh the page. The server can keep running.

- Look at pages in light and dark modes, they are switched by the button in the header. If old colors are shown, reload the page without the cache
- Add new pages to `Menu.scala`, and new tutorials and how-tos to the `index.md` of their section too
- Check that all pages fit screens of smartphones. Pass pages to get their screenshots, the script needs Chrome:

```sh
jsoniter-scala-docs/check-layout.sh docs/how-tos/units.html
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

Changes that are merged to `master` are published as [snapshots](../reference/modules.md#snapshots) after all tests are passed.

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
- For Scala Native, add the class to the list in `Main.scala` of its directory, because classes can't be found at runtime
- Mark methods that use libraries of JVM only by `@Platforms(Array(Platform.JVM))`

## Run all benchmarks

Scripts with the `-jvm` suffix run benchmarks on all JVMs, and store results in the `results` directory. They have paths to
JVMs of our Linux machine, so edit them first:

```sh
cd jsoniter-scala-benchmark && ./json-jvm.sh
```

Scripts with the `-native` suffix do the same for Scala Native. They need only the path to JDK 17, which runs the build:

```sh
cd jsoniter-scala-benchmark && ./json-native.sh
```

`decimal64-*.sh`, `opt-*.sh`, and `realworld-json-*.sh` do the same for other groups. Scala Native results have no allocation
rates, because its benchmark harness doesn't support `-prof gc`.

## Release

This part is for maintainers. Check compatibility of binaries, sources, and behavior by
[the policy](../reference/compatibility.md). Then release on a machine with 16 GB of RAM or more:

```sh
sbt -java-home /usr/lib/jvm/jdk-17 -J-Xmx16g clean release
```

Don't push to GitHub until the new version can be downloaded from
[Maven Central](https://repo1.maven.org/maven2/com/github/plokhotnyuk/jsoniter-scala). Otherwise, checks of binary
compatibility fail in CI.

Snapshots are published by the `build` workflow. It needs the
[token](https://central.sonatype.org/publish/generate-portal-token/) in `SONATYPE_USERNAME` and `SONATYPE_PASSWORD` secrets of
the repository, and snapshots that are enabled for the namespace in Maven Central. If they were deleted after 90 days without
changes, run this workflow manually.

At the end, update the text of the tag in [the list of releases](https://github.com/plokhotnyuk/jsoniter-scala/releases).
