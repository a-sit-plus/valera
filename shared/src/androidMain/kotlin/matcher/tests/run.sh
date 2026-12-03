#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
output="${MATCHER_HOST_BUILD_DIR:-/tmp/valera-matcher-host-tests}"
mkdir -p "$output"
gcc -std=c11 -O2 -I../matcher_common -c ../matcher_common/cJSON.c -o "$output/cJSON.o"
# Builds tests/$1.cpp as $output/$2
build_test() {
    g++ '-D__has_feature(x)=0' -std=c++20 -O2 -Wall -Wextra -Wno-unused-parameter -ffunction-sections -fdata-sections \
        -I. -I../matcher_common "tests/$1.cpp" CredentialDatabase.cpp dcql.cpp \
        cppbor.cpp cppbor_parse.cpp logger.cpp paths.cpp "$output/cJSON.o" \
        -Wl,--gc-sections -o "$output/$2"
}
build_test typed_claims_test typed-claims-test
build_test use_case_combinations_test use-case-combinations-test
"$output/typed-claims-test" "$@"
"$output/use-case-combinations-test"
