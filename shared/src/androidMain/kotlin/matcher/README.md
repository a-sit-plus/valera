# Credential Manager matcher

This directory contains a Credman matcher written in C/C++ based on the
[Multipaz matcher](https://github.com/openwallet-foundation/multipaz/tree/main/multipaz-dcapi-credman/src/androidMain/matcher).
The source was last synchronized with upstream commit
[`f83461b82fb243237050afa49f75df7bfce0551c`](https://github.com/openwallet-foundation/multipaz/commit/f83461b82fb243237050afa49f75df7bfce0551c).

To compile it you need the [WASI SDK](https://github.com/WebAssembly/wasi-sdk/releases)
toolchain installed, specifically version 20. It should be installed in `~/wasi-sdk-20.0`;
if it is installed elsewhere, pass its compilers to `make`, e.g.
`make WASM_CLANG=/path/to/wasi-sdk-20.0/bin/clang WASM_CLANGPP=/path/to/wasi-sdk-20.0/bin/clang++`.
To check a toolchain, build the current sources: they rebuild the committed asset byte for byte.

The bundled `Makefile` builds the `build/matcher.wasm` binary, which the app bundles as
`androidApp/src/main/assets/dcapimatcher.wasm`. The following command line builds and copies it:

```shell
$ make clean && make -j && cp build/matcher.wasm ../../../../../androidApp/src/main/assets/dcapimatcher.wasm
```

The [cJSON library](https://github.com/DaveGamble/cJSON) is shared in
`../matcher_common/cJSON.[c, h]` with license in `../matcher_common/cJSON-LICENSE` file.

The [LibCppBor library](https://android.googlesource.com/platform/system/libcppbor/) is
bundled as `cppbor.[cpp, h]` and `cppbor_parse.[cpp, h]`. This is licensed under the Apache
License, Version 2.0.

## Valera patches

Local changes that must survive a source refresh from the parent projects are stored in
the `patches` directory.

To synchronize with a newer upstream version, copy upstream's `CredentialDatabase.*`,
`Request.*`, `dcql.*`, `matcher.cpp`, `main.cpp` and their unchanged helpers (`cppbor*`,
`credentialmanager.h`, `logger.*`, `paths.*`, `base64.h`, `x509_aki.h`) over these files. Keep
this `Makefile` and `README.md`. Do not copy upstream's `cJSON.*`, as the matcher uses the copy in
`../matcher_common`, nor `issuance_main.cpp` and `issuance_matcher.cpp`, as Valera's issuance
matcher lives in `../matcher_issuance_hardcoded`. Remove the trailing blank lines upstream leaves
at the end of `CredentialDatabase.cpp`, which `git diff --check` reports.

Then apply each patch before rebuilding the WebAssembly asset. Each patch builds on the ones
before it, in the order the shell lists them. For example, from the repository root run:

```shell
for patch in shared/src/androidMain/kotlin/matcher/patches/*.patch; do
    git apply --check "$patch"
    git apply "$patch"
done
cd shared/src/androidMain/kotlin/matcher
make clean && make -j
cp build/matcher.wasm ../../../../../androidApp/src/main/assets/dcapimatcher.wasm
```

The `--check` command detects upstream conflicts without changing files. If it fails, port
the small change manually and refresh the patch before committing the updated matcher source
and generated asset together. To refresh the patches, commit the upstream sources and then each
patch in a local commit of its own, and write each patch as the diff of its commit to the one
before. Store blank context lines without their leading space, as the existing patches do, so
that `git diff --check` does not report them; `git apply` accepts them either way.

`report-credential-query-id.patch` appends the identifier of the DCQL credential query to each
entry ID, i.e. `<combination> <protocol> <documentId> <credentialQueryId>`, as the picker shows
the claims of that query. The wallet presents the selected credential for exactly that query.
Upstream reports only the document, which may match several queries, e.g. alternative options of
one credential set, so the wallet could not tell which claims the user agreed to share. An ISO
mdoc device request is matched as a DCQL query whose credential query `cred<i>` is the document
request at position i, and whose credential sets are its use cases, so the wallet presents each
selected document for its document request, which carries the use cases and document sets the
user chose. The identifier is kept on every match, including the separate entries upstream adds
for each credential of a query with `multiple` or a document request with `uniqueDocSetRequired`
false.

Upstream adds a field to an entry that would otherwise show none, i.e. for a credential query
that names no claims or only device-signed ones, as Android's system picker does not show an
entry without a field. Its text is the credential's `noClaimsRequestedText`, or
"No data requested" if the credential database does not set one; Valera sets its localized
"Mandatory Attributes", as such a query discloses only the claims that are always disclosed.

`show-all-protocols.patch` keeps all matching request protocols visible in the picker and adds
the selected protocol to each entry's subtitle. Upstream stops after the first matching protocol.

`disable-trusted-authority-reader-matching.patch` adds the top-level credential-database CBOR
boolean `enforceTrustedAuthorityAndReaderIdentifierMatching`. Matching is disabled when the field
is absent, malformed, or `false`; setting it to `true` enforces both trusted-authority issuer
identifiers and reader identifiers while preserving all other matching criteria.

`typed-sdjwt-claims.patch` replaces the obsolete flattened wildcard matching patch. SD-JWT
entries require `claimsFormatVersion: 1` and a recursive `claimsTree`: object `members` retain
literal names; array `elements` retain positions; scalar `kind` and untruncated `value` retain
JSON types. `displayName` and `displayValue` are display-only metadata. Empty objects, arrays
and JSON null remain real nodes. Missing/unsupported versions and malformed trees cannot match,
even when no claims are requested. There is no flattened-claims fallback.

DCQL evaluation keeps member, index and wildcard segments distinct and processes claims path
pointers as OpenID4VP 1.0, 7.1.1 specifies: if any selected element is not of the container type
the next segment requires, processing ends with an error, as it does when the selection becomes
empty. Absent members/indices drop branches. Such an error means that this claim does not match,
so another option of `claim_sets` that does not need it may still match the credential query. A
malformed path or value constraint makes the request invalid instead, so the credential query
matches no credential, whichever claim sets it offers. Value constraints require an exact
scalar type and value from at least one selected node. Length-prefixed typed cache keys and
immutable `std::map` results preserve separate query results and stable picker claim pointers.

Numeric request parsing uses cJSON's double representation. Indices must be nonnegative integral
numbers below 2^53 after cJSON parsing; negative and nonintegral parsed indices are rejected.
cJSON has already rounded the original numeric token, so a fractional lexical index such as
`0.99999999999999999` can appear integral (`1`) at this stage. Numeric constraints with
absolute value at least 2^53 are rejected rather than silently matching rounded large integers.
Safe integers are rendered from `int64_t`, avoiding both cJSON's 32-bit `valueint` saturation and
its shortened numeric printing. Stored numbers are compared by exact normalized decimal content
(`1.50` equals `1.5`), never by rounded doubles. Noninteger request values still inherit cJSON's
lexical precision limitation: the original numeric token is unavailable after parsing, so their
meaning is cJSON's printed decimal value. Exact arbitrary-precision request-number handling
and original-token index validation would require changing the shared JSON parser contract.
Stored decimal exponents outside the
bounded normalization range (roughly ±10 million) fail closed.

`use-case-combinations.patch` offers the system picker only combinations of an ISO mdoc device
request that satisfy its use cases (ISO/IEC DIS 18013-5:2026, 10.2.5), which the wallet checks
when presenting them. Upstream matches the use cases as DCQL credential sets, each of which only
needs one option satisfied, and offers every combination of one document set per use case. But
"Exactly one DocumentSet has to be satisfied" of a use case: with the use cases `[A]` or `[B]`,
and `[B]`, a document for `A` and one for `B` satisfy both document sets of the first, so the
wallet would reject what the user selected. For ISO requests, the patch therefore drops a
combination whose document requests satisfy several document sets of a use case, or none at all,
and offers a document request that the chosen document sets of several use cases contain once.
Upstream consolidates the single-document sets of a use case into one entry, in which the user
picks a credential of any of them; as the picker can not prevent a choice in one entry that
satisfies a document set of another use case, the patch consolidates them only if no document
request is shared between use cases. DCQL queries are matched as before.

`vary-multiple-credentials.patch` lets the user present one or all of the matching credentials
of a DCQL credential query with `multiple`, or of an ISO mdoc document request with
`uniqueDocSetRequired` false, which the matcher treats the same. Such a query allows one or several
credentials (OpenID4VP 1.0, 6.1), but upstream offers each match in a picker entry of its own, and
the picker requires a credential for every entry, so the user can only present all of them. The
patch offers the matches in one entry, to present one of them, and then in an entry each, to
present all of them, as alternative combinations; a subset of several of them is not offered, as
that would take a combination for each subset. For an ISO request, both are one document set of its
use case, and a document request that several chosen use cases share is offered the same way for
all of them.

`version-independent-doc-request-info.patch` reads `uniqueDocSetRequired` and `zkRequest` of
the `DocRequestInfo` of each document request (ISO/IEC DIS 18013-5:2026, 10.2.4) whatever the
version of the device request. Upstream reads them only for version 1.1, but the version is 1.1
only if `deviceRequestInfo` or `readerAuthAll` is present (ibid., 10.2.2), so a version 1.0
request, as VC-K makes without use cases and `readerAuthAll`, may contain them too, as it
contains the `alternativeDataElements` and `issuerIdentifiers` that upstream reads for every
version. `nonKeyBoundSupported` and `transactionData` are still read only for version 1.1.

## Host regression checks

From the repository root, with installed GCC/G++:

```shell
bash shared/src/androidMain/kotlin/matcher/tests/run.sh
```

This builds under `/tmp/valera-matcher-host-tests` (override `MATCHER_HOST_BUILD_DIR` if needed)
and executes the real `CredentialDatabase` CBOR parser and `DcqlQuery::parse`/`execute` against
synthetic cppbor fixtures. It covers parent claims, nested wildcard/index paths, literal dotted,
numeric, null and empty names, wrong selected types with and without alternative claim sets,
malformed paths next to alternative claim sets, missing paths,
empty containers and JSON null, scalar types, long and empty values, safe-integer boundaries,
malformed trees/paths/values, distinct result caches and stable pointers, mdoc and query IDs.
It also checks which picker combinations the use cases of an ISO mdoc device request yield, see
`use-case-combinations.patch`, and which a DCQL credential query with `multiple` yields, see
`vary-multiple-credentials.patch`, and which `DocRequestInfo` keys a device request of version
1.0 and 1.1 yields, see `version-independent-doc-request-info.patch`.
The host GCC invocation supplies the Clang `__has_feature` fallback used by bundled cppbor;
unused picker integration sections are discarded by the linker. This is not a WASM runtime test.

For a CBOR registry produced by the actual Kotlin exporter and a DCQL JSON object:

```shell
/tmp/valera-matcher-host-tests/typed-claims-test --fixture registry.cbor dcql.json
```

It prints `MATCH` (exit 0) or `NO MATCH` (exit 1), using `openid4vp-v1-unsigned` by default.
An optional final protocol argument overrides that default. Pass the DCQL object itself,
not an OpenID4VP request envelope. Rebuild and exercise the actual WASM asset separately after
source changes; host checks do not replace the bundled-asset requirement.
