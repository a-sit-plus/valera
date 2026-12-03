#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
output="${MATCHER_HOST_BUILD_DIR:-/tmp/valera-matcher-host-tests}"
mkdir -p "$output"
gcc -std=c11 -O2 -I../matcher_common -c ../matcher_common/cJSON.c -o "$output/cJSON.o"
# Builds tests/$1.cpp as $output/$2, with the further sources it names
build_test() {
    local test="$1" binary="$2"
    shift 2
    g++ '-D__has_feature(x)=0' -std=c++20 -O2 -Wall -Wextra -Wno-unused-parameter -ffunction-sections -fdata-sections \
        -I. -I../matcher_common "tests/$test.cpp" "$@" CredentialDatabase.cpp dcql.cpp \
        cppbor.cpp cppbor_parse.cpp logger.cpp paths.cpp "$output/cJSON.o" \
        -Wl,--gc-sections -o "$output/$binary"
}
build_test typed_claims_test typed-claims-test
build_test use_case_combinations_test use-case-combinations-test
build_test multiple_combinations_test multiple-combinations-test
build_test doc_request_info_version_test doc-request-info-version-test Request.cpp
"$output/typed-claims-test" "$@"
"$output/use-case-combinations-test"
"$output/multiple-combinations-test"
"$output/doc-request-info-version-test"
