#!/bin/bash
mkdir -p results
# Only the 5 real-world messages of the docs: https://plokhotnyuk.github.io/jsoniter-scala/benchmarks/index.html
BENCHMARKS='benchmark\.json\.(GeoJSON|GitHubActionsAPI|GoogleMapsAPI|OpenRTB|TwitterAPI)(Reading|Writing)\.'
(cd ..; sbt -java-home /usr/lib/jvm/jdk-17 ++3.9.0! clean jsoniter-scala-benchmarkNative/clean jsoniter-scala-benchmarkNative/nativeLink)
native/target/scala-3.9.0/jsoniter-scala-benchmark -rf json -rff results/realworld-json-native.json "$BENCHMARKS" 2>&1 | tee results/realworld-json-native.txt
