
#include <algorithm>

#include "dcql.h"
#include "logger.h"
#include "paths.h"
#include "base64.h"
#include <cmath>
#include <algorithm>
#include <map>
#include <set>

extern "C" {
#include "credentialmanager.h"
}

DcqlQuery DcqlQuery::parse(cJSON* dcqlQuery) {
    auto dcqlCredentialQueries = std::vector<DcqlCredentialQuery>();
    auto dcqlCredentialSetQueries = std::vector<DcqlCredentialSetQuery>();

    cJSON* credentials = cJSON_GetObjectItem(dcqlQuery, "credentials");
    cJSON* credentialSets = cJSON_GetObjectItem(dcqlQuery, "credential_sets");

    cJSON* credential;
    cJSON_ArrayForEach(credential, credentials) {
        std::vector<std::string> vctValues;
        std::vector<DcqlRequestedClaim> requestedClaims;
        std::vector<DcqlClaimSet> claimSets;
        std::string mdocDocType;

        auto id = std::string(cJSON_GetStringValue(cJSON_GetObjectItem(credential, "id")));
        auto format = std::string(cJSON_GetStringValue(cJSON_GetObjectItem(credential, "format")));
        if (format == "mso_mdoc" || format == "mso_mdoc_zk") {
            cJSON* meta = cJSON_GetObjectItem(credential, "meta");
            mdocDocType = std::string(cJSON_GetStringValue(cJSON_GetObjectItem(meta, "doctype_value")));
        } else if (format == "dc+sd-jwt") {
            cJSON* meta = cJSON_GetObjectItem(credential, "meta");
            cJSON* vctValuesObj = cJSON_GetObjectItem(meta, "vct_values");
            cJSON* vctValueObj;
            cJSON_ArrayForEach(vctValueObj, vctValuesObj) {
                vctValues.push_back(std::string(cJSON_GetStringValue(vctValueObj)));
            }
        }

        cJSON* claim;
        cJSON_ArrayForEach(claim, cJSON_GetObjectItem(credential, "claims")) {
            std::string id = "";
            cJSON* idObj = cJSON_GetObjectItem(claim, "id");
            if (idObj != nullptr) {
                id = std::string(cJSON_GetStringValue(idObj));
            }
            std::vector<std::string> path;
            std::vector<DcqlPathSegment> typedPath;
            std::vector<DcqlScalarValue> typedValues;
            cJSON* pathObj = cJSON_GetObjectItem(claim, "path");
            bool valid = cJSON_IsArray(pathObj) && cJSON_GetArraySize(pathObj) > 0;
            cJSON* pathElem;
            cJSON_ArrayForEach(pathElem, pathObj) {
                if (cJSON_IsString(pathElem)) {
                    path.push_back(cJSON_GetStringValue(pathElem));
                    typedPath.push_back({DcqlPathSegment::Kind::Member, path.back(), 0});
                } else if (cJSON_IsNull(pathElem)) {
                    path.push_back("null");
                    typedPath.push_back({DcqlPathSegment::Kind::Wildcard, "", 0});
                } else if (cJSON_IsNumber(pathElem) && std::isfinite(pathElem->valuedouble) &&
                           pathElem->valuedouble >= 0 && pathElem->valuedouble < 9007199254740992.0 &&
                           std::floor(pathElem->valuedouble) == pathElem->valuedouble) {
                    auto index = static_cast<uint64_t>(pathElem->valuedouble);
                    path.push_back(std::to_string(index));
                    typedPath.push_back({DcqlPathSegment::Kind::Index, "", index});
                } else {
                    valid = false;
                }
            }

            std::vector<std::string> values;
            cJSON* valuesObj = cJSON_GetObjectItem(claim, "values");
            if (valuesObj != nullptr) {
                valid = valid && cJSON_IsArray(valuesObj) && cJSON_GetArraySize(valuesObj) > 0;
                cJSON* value;
                cJSON_ArrayForEach(value, valuesObj) {
                    if (cJSON_IsBool(value)) {
                        values.push_back(cJSON_IsTrue(value) ? "true" : "false");
                        typedValues.push_back({"boolean", values.back()});
                    } else if (cJSON_IsNumber(value)) {
                        // cJSON stores doubles, so reject the unsafe integer boundary and beyond.
                        // Never use valueint (which saturates at INT_MAX).
                        if (!std::isfinite(value->valuedouble) ||
                            std::fabs(value->valuedouble) >= 9007199254740992.0) {
                            valid = false;
                            continue;
                        }
                        char* printed = cJSON_PrintUnformatted(value);
                        if (printed == nullptr) { valid = false; continue; }
                        if (std::floor(value->valuedouble) == value->valuedouble) {
                            values.push_back(std::to_string(static_cast<int64_t>(value->valuedouble)));
                        } else {
                            values.emplace_back(printed);
                        }
                        cJSON_free(printed);
                        typedValues.push_back({"number", values.back()});
                    } else if (cJSON_IsString(value)) {
                        values.push_back(cJSON_GetStringValue(value));
                        typedValues.push_back({"string", values.back()});
                    } else {
                        valid = false;
                    }
                }
            }

            auto intentToRetain = cJSON_IsTrue(cJSON_GetObjectItem(claim, "required"));
            auto requestedClaim = DcqlRequestedClaim(id, values, path, intentToRetain);
            requestedClaim.typedPath = std::move(typedPath);
            requestedClaim.typedValues = std::move(typedValues);
            requestedClaim.typedValid = valid;
            requestedClaim.invalidRequest = !valid;
            requestedClaim.hasValueConstraint = valuesObj != nullptr;
            requestedClaims.push_back(requestedClaim);
        }

        cJSON* claimSet;
        cJSON_ArrayForEach(claimSet, cJSON_GetObjectItem(credential, "claim_sets")) {
            std::vector<std::string> claimIdentifiers;
            cJSON* claimIdentifier;
            cJSON_ArrayForEach(claimIdentifier, claimSet) {
                claimIdentifiers.push_back(std::string(cJSON_GetStringValue(claimIdentifier)));
            }
            claimSets.push_back(DcqlClaimSet(claimIdentifiers));
        }

        std::vector<std::vector<uint8_t>> issuerIdentifiers;
        cJSON* trustedAuthorities = cJSON_GetObjectItem(credential, "trusted_authorities");
        if (trustedAuthorities != nullptr && cJSON_IsArray(trustedAuthorities)) {
            cJSON* ta;
            cJSON_ArrayForEach(ta, trustedAuthorities) {
                cJSON* type = cJSON_GetObjectItem(ta, "type");
                if (type != nullptr && cJSON_IsString(type)) {
                    std::string typeStr = cJSON_GetStringValue(type);
                    if (typeStr == "aki") {
                        cJSON* values = cJSON_GetObjectItem(ta, "values");
                        if (values != nullptr && cJSON_IsArray(values)) {
                            cJSON* val;
                            cJSON_ArrayForEach(val, values) {
                                if (cJSON_IsString(val)) {
                                    std::string decoded = base64UrlDecode(cJSON_GetStringValue(val));
                                    issuerIdentifiers.push_back(std::vector<uint8_t>(decoded.begin(), decoded.end()));
                                }
                            }
                        }
                    }
                }
            }
        }

        bool multiple = cJSON_IsTrue(cJSON_GetObjectItem(credential, "multiple"));
        bool keyBindingRequired = true;
        cJSON* rchbItem = cJSON_GetObjectItem(credential, "require_cryptographic_holder_binding");
        if (rchbItem != nullptr && cJSON_IsFalse(rchbItem)) {
            keyBindingRequired = false;
        }
        if (format == "mso_mdoc_zk") {
            keyBindingRequired = true;
        }
        bool hasTransactionData = false;
        for (const auto& rc : requestedClaims) {
            if (!rc.path.empty() && rc.path[0] == "org.iso.transactiondata") {
                hasTransactionData = true;
                break;
            }
        }
        std::vector<std::vector<uint8_t>> readerAuthAkis;
        dcqlCredentialQueries.push_back(DcqlCredentialQuery(
                id,
                format,
                mdocDocType,
                vctValues,
                issuerIdentifiers,
                readerAuthAkis,
                requestedClaims,
                claimSets,
                false,
                multiple,
                keyBindingRequired,
                hasTransactionData
        ));
    }

    cJSON* credentialSet;
    cJSON_ArrayForEach(credentialSet, credentialSets) {
        auto required = !cJSON_IsFalse(cJSON_GetObjectItem(credentialSet, "required"));
        auto options = std::vector<DcqlCredentialSetOption>();

        cJSON* option;
        cJSON_ArrayForEach(option, cJSON_GetObjectItem(credentialSet, "options")) {
            auto credentialIds = std::vector<std::string>();
            cJSON* id;
            cJSON_ArrayForEach(id, option) {
                credentialIds.push_back(cJSON_GetStringValue(id));
            }
            options.push_back(DcqlCredentialSetOption(credentialIds));
        }

        dcqlCredentialSetQueries.push_back(DcqlCredentialSetQuery(required, options));
    }

    return DcqlQuery(
            dcqlCredentialQueries,
            dcqlCredentialSetQueries
    );
}

DcqlRequestedClaim* DcqlCredentialQuery::findRequestedClaim(const std::string& claimId) {
    for (auto& requestedClaim : requestedClaims) {
        if (requestedClaim.id == claimId) {
            return &requestedClaim;
        }
    }
    return nullptr;
}

void DcqlQuery::log() {
#ifdef MATCHER_TEST_BUILD
    LOG("credentials = [");
    for (auto& q: dcqlCredentialQueries) {
        LOG("  {");
        LOG("    id %s", q.id.c_str());
        LOG("    format %s", q.format.c_str());
        LOG("    multiple %d", q.multiple);
        LOG("    mdocDocType %s", q.mdocDocType.c_str());
        LOG("    vctValues %s", joinStrings(q.vctValues).c_str());
        LOG("    claims = [");
        for (auto &c : q.requestedClaims) {
            LOG("      {");
            LOG("        id %s", c.id.c_str());
            LOG("        values %s", joinStrings(c.values).c_str());
            LOG("        path %s", joinStrings(c.path).c_str());
            LOG("        intentToRetain %d", c.intentToRetain);
            LOG("      },");
        }
        LOG("    ],");
        LOG("    claimSets = [");
        for (auto &cs : q.claimSets) {
            LOG("      {");
            LOG("        claimIdentifiers %s", joinStrings(cs.claimIdentifiers).c_str());
            LOG("      },");
        }
        LOG("    ],");
        LOG("  },");
    }
    LOG("]");
    LOG("");
    LOG("credential_sets = [");
    for (auto& csq: dcqlCredentialSetQueries) {
        LOG("  {");
        LOG("    required %d", csq.required);
        LOG("    options = [");
        for (auto &o : csq.options) {
            LOG("      {");
            LOG("        credentialIds %s", joinStrings(o.credentialIds).c_str());
            LOG("      },");
        }
        LOG("    ],");
        LOG("  },");
    }
    LOG("]");
#endif // MATCHER_TEST_BUILD
}

struct QueryResponse {
    ~QueryResponse() {}
    DcqlCredentialQuery* query;
    std::vector<DcqlResponseCredentialSetOptionMemberMatch> matches;
};

bool CredentialSetOptionIsSatisfied(
        const DcqlCredentialSetOption& option,
        const std::map<std::string, QueryResponse>& credentialQueryIdToResponse
) {
    for (const auto& credentialId : option.credentialIds) {
        auto responseIt = credentialQueryIdToResponse.find(credentialId);
        if (responseIt == credentialQueryIdToResponse.end() || responseIt->second.matches.empty()) {
            return false;
        }
    }
    return true;
}

// The ways to offer the matches of a credential query in the picker, which requires a credential for each entry of a
// combination. A query with `multiple` allows one or several credentials (OpenID4VP 1.0, 6.1), so several matches are
// offered in one entry, to present one of them, and then in an entry each, to present all of them. A subset of several
// of them is not offered, as that would take a combination for each subset.
static std::vector<std::vector<DcqlResponseCredentialSetOptionMember>> memberAlternatives(
        const QueryResponse& response
) {
    std::vector<std::vector<DcqlResponseCredentialSetOptionMember>> alternatives;
    alternatives.push_back({DcqlResponseCredentialSetOptionMember(response.matches)});
    if (response.query->multiple && response.matches.size() > 1) {
        std::vector<DcqlResponseCredentialSetOptionMember> members;
        for (const auto& match : response.matches) {
            members.push_back(DcqlResponseCredentialSetOptionMember({match}));
        }
        alternatives.push_back(members);
    }
    return alternatives;
}

// The option for each combination of the member alternatives of its credential queries, see memberAlternatives(),
// starting with the one that offers one credential for each query
static std::vector<DcqlResponseCredentialSetOption> optionAlternatives(
        const DcqlCredentialSetOption& option,
        const std::map<std::string, QueryResponse>& credentialQueryIdToResponse
) {
    std::vector<DcqlResponseCredentialSetOption> alternatives = {DcqlResponseCredentialSetOption()};
    for (const auto& credentialId : option.credentialIds) {
        std::vector<DcqlResponseCredentialSetOption> extended;
        for (const auto& alternative : alternatives) {
            for (const auto& members : memberAlternatives(credentialQueryIdToResponse.at(credentialId))) {
                auto extendedAlternative = alternative;
                extendedAlternative.members.insert(extendedAlternative.members.end(), members.begin(), members.end());
                extended.push_back(extendedAlternative);
            }
        }
        alternatives = extended;
    }
    return alternatives;
}

std::optional<DcqlResponse> DcqlQuery::execute(CredentialDatabase* credentialDatabase, const std::string& protocol) {
    std::vector<DcqlResponseCredentialSet> credentialSets;

    std::map<std::string, QueryResponse> credentialQueryIdToResponse;
    for (auto& query: dcqlCredentialQueries) {
        bool allowKeyless = !query.keyBindingRequired &&
            query.format != "mso_mdoc_zk" &&
            !query.hasTransactionData;
        std::vector<Credential*> credsSatifyingMeta;
        for (auto& cred: credentialDatabase->credentials) {
            if (query.format == "dc+sd-jwt" && !cred.sdJwtClaimsTree.has_value()) {
                continue;
            }
            if (!cred.supportsProtocol(protocol)) {
                continue;
            }
            if (!cred.keyBound && !allowKeyless) {
                continue;
            }
            if (query.format == "mso_mdoc" || query.format == "mso_mdoc_zk") {
                if (cred.mdocDocType != query.mdocDocType) {
                    continue;
                }
                if (!cred.keyBound && query.mdocDocType == "org.iso.18013.5.1.mDL") {
                    continue;
                }
            } else if (query.format == "dc+sd-jwt") {
                bool matchesVct = std::find(query.vctValues.begin(), query.vctValues.end(), cred.vcVct) != query.vctValues.end();
                if (!matchesVct) {
                    for (const auto& otherVct : cred.vcOtherVcts) {
                        if (std::find(query.vctValues.begin(), query.vctValues.end(), otherVct) != query.vctValues.end()) {
                            matchesVct = true;
                            break;
                        }
                    }
                }
                if (!matchesVct) {
                    continue;
                }
            }
            if (credentialDatabase->enforceTrustedAuthorityAndReaderIdentifierMatching &&
                    !cred.readerIdentifiers.empty()) {
                if (query.readerAuthAkis.empty()) {
                    continue;
                }
                bool matchesReader = false;
                for (const auto& requiredAki : cred.readerIdentifiers) {
                    for (const auto& reqAki : query.readerAuthAkis) {
                        if (requiredAki == reqAki) {
                            matchesReader = true;
                            break;
                        }
                    }
                    if (matchesReader) break;
                }
                if (!matchesReader) {
                    continue;
                }
            }
            if (credentialDatabase->enforceTrustedAuthorityAndReaderIdentifierMatching &&
                    !query.issuerIdentifiers.empty()) {
                bool matchesIssuer = false;
                for (const auto& requestedId : query.issuerIdentifiers) {
                    for (const auto& credId : cred.issuerIdentifiers) {
                        if (credId == requestedId) {
                            matchesIssuer = true;
                            break;
                        }
                    }
                    if (matchesIssuer) break;
                }
                if (!matchesIssuer) {
                    continue;
                }
            }
            credsSatifyingMeta.push_back(&cred);
        }

        // A malformed claims path pointer or value makes the request invalid, so no credential matches the query,
        // even if an alternative claim set would not need that claim
        bool invalidSdJwtQuery = query.format == "dc+sd-jwt" &&
                std::any_of(query.requestedClaims.begin(), query.requestedClaims.end(),
                            [](const DcqlRequestedClaim& claim) { return !claim.typedValid; });
        std::vector<DcqlResponseCredentialSetOptionMemberMatch> matches;
        for (auto& cred : credsSatifyingMeta) {
            if (invalidSdJwtQuery) break;
            if (query.claimSets.size() == 0) {
                if (query.lenientClaimMatching) {
                    bool failedRequiredClaim = false;
                    auto matchingClaimValues = std::vector<Claim*>();
                    for (auto& claim : query.requestedClaims) {
                        Claim* matchingCredentialClaim = cred->findMatchingClaim(claim);
                        if (matchingCredentialClaim != nullptr) {
                            if (std::find(matchingClaimValues.begin(), matchingClaimValues.end(), matchingCredentialClaim) == matchingClaimValues.end()) {
                                matchingClaimValues.push_back(matchingCredentialClaim);
                            }
                        } else if (claim.path.size() >= 1 && claim.path[0] == "org.iso.transactiondata") {
                            // Transaction data claims cannot be omitted even under lenient matching
                            failedRequiredClaim = true;
                            break;
                        }
                    }
                    if (!failedRequiredClaim && (!matchingClaimValues.empty() || query.requestedClaims.empty())) {
                        // At least one claim matched, or no claims requested, we have a candidate
                        matches.push_back(DcqlResponseCredentialSetOptionMemberMatch(
                            cred,
                            matchingClaimValues,
                            query.id
                        ));
                    }
                } else {
                    bool didNotMatch = false;
                    auto matchingClaimValues = std::vector<Claim*>();
                    for (auto& claim : query.requestedClaims) {
                        Claim* matchingCredentialClaim = cred->findMatchingClaim(claim);
                        if (matchingCredentialClaim != nullptr) {
                            if (std::find(matchingClaimValues.begin(), matchingClaimValues.end(), matchingCredentialClaim) == matchingClaimValues.end()) {
                                matchingClaimValues.push_back(matchingCredentialClaim);
                            }
                        } else {
                            LOG("Error resolving requested claim with path %s", claim.joinPath().c_str());
                            didNotMatch = true;
                            break;
                        }
                    }
                    if (!didNotMatch) {
                        // All claims matched, we have a candidate
                        matches.push_back(DcqlResponseCredentialSetOptionMemberMatch(
                            cred,
                            matchingClaimValues,
                            query.id
                        ));
                    }
                }
            } else {
                // Go through all the claim sets, one at a time, pick the first to match
                for (auto& claimSet : query.claimSets) {
                    bool didNotMatch = false;
                    auto matchingClaimValues = std::vector<Claim*>();
                    int mdlAgeOverInClaimSet = 0;
                    for (auto& claimId : claimSet.claimIdentifiers) {
                        DcqlRequestedClaim* requestedClaim = query.findRequestedClaim(claimId);
                        if (requestedClaim == nullptr) {
                            didNotMatch = true;
                            break;
                        }
                        if (requestedClaim->iso18013MdlAgeOverSubstitution) {
                            if (mdlAgeOverInClaimSet >= 2) {
                                continue;
                            }
                            mdlAgeOverInClaimSet++;
                        }
                        Claim* matchingCredentialClaim = cred->findMatchingClaim(*requestedClaim);
                        if (matchingCredentialClaim != nullptr) {
                            if (std::find(matchingClaimValues.begin(), matchingClaimValues.end(), matchingCredentialClaim) == matchingClaimValues.end()) {
                                matchingClaimValues.push_back(matchingCredentialClaim);
                            }
                        } else {
                            didNotMatch = true;
                            break;
                        }
                    }
                    if (!didNotMatch) {
                        // All claims matched, we have a candidate
                        matches.push_back(DcqlResponseCredentialSetOptionMemberMatch(
                                cred,
                                matchingClaimValues,
                                query.id
                        ));
                        break;
                    }
                }
            }
        }
        credentialQueryIdToResponse[query.id] = QueryResponse(&query, matches);
    }

    if (dcqlCredentialSetQueries.empty()) {
        // From 6.4.2. Selecting Credentials:
        //
        //   If credential_sets is not provided, the Verifier requests presentations for
        //   all Credentials in credentials to be returned.
        //
        for (const auto& pair: credentialQueryIdToResponse) {
            if (pair.second.matches.empty()) {
                LOG("No matches for credential query with id %s", pair.second.query->id.c_str());
                return std::nullopt;
            }
            std::vector<DcqlResponseCredentialSetOption> options;
            for (const auto& members : memberAlternatives(pair.second)) {
                options.push_back(DcqlResponseCredentialSetOption(members));
            }
            credentialSets.push_back(DcqlResponseCredentialSet(
                    false,
                    options
            ));
        }
        return DcqlResponse(credentialSets);
    }

    // From 6.4.2. Selecting Credentials:
    //
    //   Otherwise, the Verifier requests presentations of Credentials to be returned satisfying
    //
    //     - all of the Credential Set Queries in the credential_sets array where the
    //       required attribute is true or omitted, and
    //     - optionally, any of the other Credential Set Queries.
    //
    for (auto& csq : dcqlCredentialSetQueries) {
        // In this case, simply go through all the matches produced above and pick the
        // credentials from the highest preferred option. If none of them work, bail only
        // if the credential set was required.
        //
        bool satisfiedCsq = false;
        std::vector<DcqlResponseCredentialSetOption> options;
        for (auto& option : csq.options) {
            if (CredentialSetOptionIsSatisfied(option, credentialQueryIdToResponse)) {
                for (const auto& alternative : optionAlternatives(option, credentialQueryIdToResponse)) {
                    options.push_back(alternative);
                }
                satisfiedCsq = true;
            }
        }
        if (!satisfiedCsq && csq.required) {
            LOG("No credentials match required credential_set query");
            return std::nullopt;
        }
        credentialSets.push_back(DcqlResponseCredentialSet(
                !csq.required,
                options
        ));
    }
    return DcqlResponse(credentialSets);
}

DcqlResponseCredentialSet DcqlResponseCredentialSet::consolidateSingleMemberOptions() const {
    std::vector<DcqlResponseCredentialSetOption> nonSingleMemberOptions;
    std::vector<DcqlResponseCredentialSetOptionMemberMatch> singleMemberMatches;
    int numSingleMemberOptions = 0;
    for (const auto& option: options) {
        if (option.members.size() == 1) {
            for (const auto &match: option.members[0].matches) {
                singleMemberMatches.push_back(match);
            }
            numSingleMemberOptions++;
        } else {
            nonSingleMemberOptions.push_back(option);
        }
    }

    if (numSingleMemberOptions <= 1) {
        return *this;
    }
    std::vector<DcqlResponseCredentialSetOption> newOptions;
    std::vector<DcqlResponseCredentialSetOptionMember> members;
    members.push_back((DcqlResponseCredentialSetOptionMember(singleMemberMatches)));
    newOptions.push_back(DcqlResponseCredentialSetOption(members));
    for (const auto& o : nonSingleMemberOptions) {
        newOptions.push_back(o);
    }
    return DcqlResponseCredentialSet(optional,newOptions);
}


std::vector<DcqlResponseCredentialSet> DcqlResponse::consolidateCredentialSets() const {
    std::vector<DcqlResponseCredentialSet> consolidatedSets;
    for (const auto& credentialSet : credentialSets) {
        consolidatedSets.push_back(credentialSet.consolidateSingleMemberOptions());
    }
    return consolidatedSets;
}

// The credential queries this option presents, i.e. the document requests of a document set of an ISO mdoc use case
static std::set<std::string> credentialQueryIdsOf(const DcqlResponseCredentialSetOption& option) {
    std::set<std::string> ids;
    for (const auto& member : option.members) {
        for (const auto& match : member.matches) {
            ids.insert(match.credentialQueryId);
        }
    }
    return ids;
}

static std::set<std::string> credentialQueryIdsOf(const DcqlResponseCredentialSetOptionMember& member) {
    std::set<std::string> ids;
    for (const auto& match : member.matches) {
        ids.insert(match.credentialQueryId);
    }
    return ids;
}

// The credentials a picker entry offers, by the credential queries they match
using PresentedMember = std::vector<std::pair<std::string, Credential*>>;

static PresentedMember presentedMemberOf(const DcqlResponseCredentialSetOptionMember& member) {
    PresentedMember presentedMember;
    for (const auto& match : member.matches) {
        presentedMember.push_back({match.credentialQueryId, match.credential});
    }
    return presentedMember;
}

static size_t numSingleMemberOptions(const DcqlResponseCredentialSet& credentialSet) {
    return std::count_if(credentialSet.options.begin(), credentialSet.options.end(), [](const auto& option) {
        return option.members.size() == 1;
    });
}

// Whether a credential query is an option member of several credential sets, e.g. a document request of several use
// cases of an ISO mdoc device request
bool DcqlResponse::sharesCredentialQueriesBetweenSets() const {
    std::map<std::string, size_t> credentialSetOfCredentialQuery;
    for (size_t setNum = 0; setNum < credentialSets.size(); setNum++) {
        for (const auto& option : credentialSets[setNum].options) {
            for (const auto& id : credentialQueryIdsOf(option)) {
                auto [entry, inserted] = credentialSetOfCredentialQuery.emplace(id, setNum);
                if (!inserted && entry->second != setNum) {
                    return true;
                }
            }
        }
    }
    return false;
}

// Whether presenting presentedCredentialQueryIds, and one of the consolidated single-member options of each set
// choosesConsolidatedOption marks, satisfies at most one document set of each use case and at least one use case, as
// "Exactly one DocumentSet has to be satisfied" of a use case, and the mdoc "has to satisfy at least one UseCase"
// (ISO/IEC DIS 18013-5:2026, 10.2.5). A consolidated option satisfies one document set of its use case only, as it is
// consolidated only if no document request is shared between use cases, see getCredentialCombinations(). Options of
// the same document requests, which offer a document request with `multiple` in one or several entries, see
// memberAlternatives(), are one document set.
bool DcqlResponse::satisfiesUseCaseRules(
        const std::set<std::string>& presentedCredentialQueryIds,
        const std::vector<bool>& choosesConsolidatedOption
) const {
    bool anyUseCaseSatisfied = false;
    for (size_t setNum = 0; setNum < credentialSets.size(); setNum++) {
        std::set<std::set<std::string>> satisfiedDocumentSets;
        for (const auto& option : credentialSets[setNum].options) {
            auto ids = credentialQueryIdsOf(option);
            if (std::includes(presentedCredentialQueryIds.begin(), presentedCredentialQueryIds.end(),
                              ids.begin(), ids.end())) {
                satisfiedDocumentSets.insert(ids);
            }
        }
        size_t numSatisfied = satisfiedDocumentSets.size() + (choosesConsolidatedOption[setNum] ? 1 : 0);
        if (numSatisfied > 1) {
            return false;
        }
        anyUseCaseSatisfied = anyUseCaseSatisfied || numSatisfied == 1;
    }
    return anyUseCaseSatisfied;
}

std::vector<Combination> DcqlResponse::getCredentialCombinations(bool useCaseRules) {
    std::vector<Combination> combinations;

    // The documents chosen for a use case may satisfy a document set of another use case that shares a document
    // request, which the picker can not prevent for an option consolidated from several single-member ones, as it
    // offers their credentials in one entry, so they are not consolidated then
    bool consolidate = !useCaseRules || !sharesCredentialQueriesBetweenSets();

    // First consolidate all single-member options into one...
    std::vector<DcqlResponseCredentialSet> consolidatedCredentialSets =
            consolidate ? consolidateCredentialSets() : credentialSets;
    // ...which consolidateSingleMemberOptions() puts first, if there were several
    std::vector<bool> startsWithConsolidatedOption;
    for (const auto& credentialSet : credentialSets) {
        startsWithConsolidatedOption.push_back(consolidate && numSingleMemberOptions(credentialSet) > 1);
    }

    // ...then explode all combinations
    std::vector<int> maxPaths;
    for (const auto& credentialSet : consolidatedCredentialSets) {
        // If a documentSet is optional, it's an extra combination we tag at the end
        maxPaths.push_back(credentialSet.options.size() + (credentialSet.optional ? 1 : 0));
    }
    std::vector<std::vector<int>> pathCombinations = generateAllPaths(maxPaths);

    int number = 0;
    for (const auto& pathCombination : pathCombinations) {
        std::vector<CombinationElement> elements;
        std::set<std::string> presentedCredentialQueryIds;
        std::vector<bool> choosesConsolidatedOption(consolidatedCredentialSets.size(), false);
        // The picker entries of the credential queries presented so far
        std::map<std::set<std::string>, std::set<PresentedMember>> presentedMembers;
        bool offersCredentialQueriesConsistently = true;
        int credentialSetNum = 0;
        for (const auto& credentialSet : consolidatedCredentialSets) {
            bool omitDocumentSet = (pathCombination[credentialSetNum] == credentialSet.options.size());
            if (!omitDocumentSet) {
                const auto& option = credentialSet.options[pathCombination[credentialSetNum]];
                if (startsWithConsolidatedOption[credentialSetNum] && pathCombination[credentialSetNum] == 0) {
                    choosesConsolidatedOption[credentialSetNum] = true;
                } else {
                    auto ids = credentialQueryIdsOf(option);
                    presentedCredentialQueryIds.insert(ids.begin(), ids.end());
                }

                std::map<std::set<std::string>, std::set<PresentedMember>> optionMembers;
                for (const auto& member : option.members) {
                    optionMembers[credentialQueryIdsOf(member)].insert(presentedMemberOf(member));
                }
                for (const auto& member : option.members) {
                    if (useCaseRules) {
                        auto ids = credentialQueryIdsOf(member);
                        auto presented = presentedMembers.find(ids);
                        if (presented != presentedMembers.end()) {
                            // A document request of the chosen document sets of several use cases is presented once,
                            // in the same entries, not as one of its documents for one use case and all of them for
                            // another, see memberAlternatives()
                            offersCredentialQueriesConsistently = offersCredentialQueriesConsistently &&
                                    presented->second == optionMembers[ids];
                            continue;
                        }
                    }
                    std::vector<CredentialPresentment> cmatches;
                    for (const auto& match : member.matches) {
                        cmatches.push_back(CredentialPresentment(match.credential, match.claims, match.credentialQueryId));
                    }
                    elements.push_back(CombinationElement(cmatches));
                }
                presentedMembers.insert(optionMembers.begin(), optionMembers.end());
            }
            credentialSetNum++;
        }
        if (useCaseRules && (!offersCredentialQueriesConsistently ||
                             !satisfiesUseCaseRules(presentedCredentialQueryIds, choosesConsolidatedOption))) {
            continue;
        }
        combinations.push_back(Combination(number++, elements));
    }
    return combinations;
}
