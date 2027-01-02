#!/bin/bash
mkdir -p results
(cd ..; sbt -java-home /usr/lib/jvm/jdk-17 ++3.9.0! clean jsoniter-scala-benchmarkNative/clean jsoniter-scala-benchmarkNative/nativeLink)
native/target/scala-3.9.0/jsoniter-scala-benchmark -p size=1000000 -p digits=4,16 -rf json -rff results/decimal64-native.json 'benchmark.decimal64.*' 2>&1 | tee results/decimal64-native.txt
