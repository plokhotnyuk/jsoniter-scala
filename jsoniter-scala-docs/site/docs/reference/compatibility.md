# Compatibility policy

Versions are numbered as `major.minor.patch` by the
[scheme that is recommended for Scala libraries](https://docs.scala-lang.org/overviews/core/binary-compatibility-for-library-authors.html#recommended-versioning-scheme).

## Binary compatibility

| Change of version | Example | Compatibility |
|---|---|---|
| Patch | 2.46.0 → 2.46.1 | Backward and forward |
| Minor | 2.46.0 → 2.47.0 | Backward: code compiled with the older version works with the newer one |
| Major | 2.x → 3.x | Can be broken |

It is checked with [MiMa](https://github.com/lightbend-labs/mima) against the previous release. Artifacts for Scala 3 are
built by Scala 3.3 (LTS), so they work with all later versions.

Derived codecs are a part of your code, and they call the core module. So in runtime use the same version of the core as
in compile time, or a later one with the same major version.

## Compatibility of JSON

A minor release can change JSON of rare cases, or reject input that was accepted by mistake. Starting from 2.46.0, all such
changes are listed in [release notes](https://github.com/plokhotnyuk/jsoniter-scala/releases), so read them before
updating. Keep tests with examples of JSON for data that you store or share.

## Get updates

[Scala Steward](https://github.com/scala-steward-org/scala-steward) opens pull requests with new versions, and
[sbt-updates](https://github.com/rtimush/sbt-updates) lists them in sbt.

## Several versions in one program

If libraries need incompatible versions, shade one of them to another package.
