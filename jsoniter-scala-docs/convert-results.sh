#!/bin/bash
# Compacts JMH results for the site: ./convert-results.sh json-graalvm-jdk-25.json > src/main/resources/results/json-graalvm-jdk-25.json
jq -r 'def round2: if . == null then null else (. * 100 | round) / 100 end;
  def number: if type == "number" and (isnan | not) then . else null end;
  "[" + (map((.benchmark | split(".")) as $names | {
    benchmark: $names[-2],
    library: $names[-1],
    score: (.primaryMetric.score | round2),
    error: (.primaryMetric.scoreError | number | round2),
    allocated: (.secondaryMetrics["·gc.alloc.rate.norm"].score | number | round2)
  } | tojson) | join(",\n")) + "]"' "$1"
