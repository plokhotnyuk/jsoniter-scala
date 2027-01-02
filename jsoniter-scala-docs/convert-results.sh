#!/bin/bash
# Compacts JMH results for the site:
#   ./convert-results.sh ../jsoniter-scala-benchmark/results/realworld-json-graalvm-jdk-25.json > src/main/resources/results/json-graalvm-jdk-25.json
#   ./convert-results.sh ../jsoniter-scala-benchmark/results/decimal64-graalvm-jdk-25.json > src/main/resources/results/decimal64-graalvm-jdk-25.json
# The name of the metric with allocations can have the `·` prefix. Scores of `Decimal64` are arrays per second, so the size of arrays is kept
jq -r 'def round2: if . == null then null else (. * 100 | round) / 100 end;
  def number: if type == "number" and (isnan | not) then . else null end;
  def integer($name): if .params[$name] == null then {} else {($name): (.params[$name] | tonumber)} end;
  "[" + (map((.benchmark | split(".")) as $names | {
    benchmark: $names[-2],
    library: $names[-1]
  } + (if $names[-3] == "decimal64" then integer("digits") + integer("size") else {} end) + {
    score: (.primaryMetric.score | round2),
    error: (.primaryMetric.scoreError | number | round2),
    allocated: (.secondaryMetrics | with_entries(.key |= ltrimstr("·")) | .["gc.alloc.rate.norm"].score | number | round2)
  } | tojson) | join(",\n")) + "]"' "$1"
