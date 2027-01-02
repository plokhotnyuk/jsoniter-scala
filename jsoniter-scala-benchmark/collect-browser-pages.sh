#!/bin/bash
# Optimizes Wasm and collects built pages with benchmarks for browsers to the provided directory, source maps are left out.
# Needs `wasm-opt` of Binaryen in `PATH`, or its path in the `WASM_OPT` environment variable. Build pages first:
#   sbt -DassemblyJSBenchmarks ++3.9.0 jsoniter-scala-benchmarkJS/fullOptJS
#   sbt ++3.9.0 jsoniter-scala-benchmarkWASM/fullLinkJS
set -euo pipefail
mkdir -p "${1:?pass the output directory}/scala-3"
out="$(cd "$1" && pwd)"
cd "$(dirname "$0")"
js=js/target/scala-3.9.0
wasm=wasm/target/scala-3.9.0/jsoniter-scala-benchmarkwasm-opt
cp "$js/jsoniter-scala-benchmark-jsdeps.min.js" "$js/jsoniter-scala-benchmark-opt.js" "$wasm/__loader.js" "$wasm/main.js" "$out/scala-3/"
"${WASM_OPT:-wasm-opt}" --all-features --disable-custom-descriptors --disable-compact-imports -O3 "$wasm/main.wasm" -o "$out/scala-3/main.wasm"
cp wasm/scala-3-fulllink.html "$out/"
sed 's#src="target/scala-3\.9\.0/#src="scala-3/#' js/scala-3-fullopt.html > "$out/scala-3-fullopt.html"
