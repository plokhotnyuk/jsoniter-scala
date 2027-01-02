#!/bin/bash
mkdir -p results
(cd ..; sbt -java-home /usr/lib/jvm/jdk-17 ++3.9.0! clean jsoniter-scala-benchmarkNative/clean jsoniter-scala-benchmarkNative/nativeLink)
native/target/scala-3.9.0/jsoniter-scala-benchmark -p size=512 -rf json -rff results/json-native.json 'benchmark.json.*' 2>&1 | tee results/json-native.txt
