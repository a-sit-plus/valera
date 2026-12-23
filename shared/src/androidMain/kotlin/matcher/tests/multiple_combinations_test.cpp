#include "CredentialDatabase.h"
#include "dcql.h"
#include "cppbor.h"
#include <cassert>
#include <iostream>

// The picker combinations of DCQL credential queries with `multiple`, which allow one or several credentials, see
// memberAlternatives() in dcql.cpp

using cppbor::Map;
using cppbor::Array;
static int checks = 0;

static Map sdJwt(const std::string& documentId, const std::string& vct) {
    Map claimsTree("kind", "object", "members", Map(
            "name", Map("kind", "string", "value", documentId, "displayName", "Name", "displayValue", documentId)
    ));
    return Map("title", documentId, "subtitle", "Synthetic", "bitmap", std::vector<uint8_t>{}, "sdjwt", Map(
            "documentId", documentId, "vct", vct, "claimsFormatVersion", 1, "claimsTree", std::move(claimsTree)
    ));
}

// Credentials a and b of urn:test, and c of urn:other
static CredentialDatabase database() {
    auto bytes = Map("protocols", Array("openid4vp"), "credentials", Array(
            sdJwt("a", "urn:test"), sdJwt("b", "urn:test"), sdJwt("c", "urn:other")
    )).encode();
    return CredentialDatabase(bytes.data(), bytes.size());
}

static std::string credentialQuery(const std::string& id, const std::string& vct, bool multiple) {
    return "{\"id\":\"" + id + "\",\"format\":\"dc+sd-jwt\",\"multiple\":" + (multiple ? "true" : "false") +
           ",\"meta\":{\"vct_values\":[\"" + vct + "\"]},\"claims\":[{\"path\":[\"name\"]}]}";
}

// Each combination as the documents each of its picker entries offers
using Entries = std::vector<std::set<std::string>>;

static std::vector<Entries> combinations(const std::string& dcql) {
    cJSON* json = cJSON_Parse(dcql.c_str());
    assert(json);
    auto query = DcqlQuery::parse(json);
    cJSON_Delete(json);
    auto db = database();
    auto response = query.execute(&db, "openid4vp");
    assert(response);
    std::vector<Entries> result;
    for (const auto& combination : response->getCredentialCombinations()) {
        Entries entries;
        for (const auto& element : combination.elements) {
            std::set<std::string> documentIds;
            for (const auto& match : element.matches) {
                documentIds.insert(match.credential->documentId);
            }
            entries.push_back(documentIds);
        }
        result.push_back(entries);
    }
    return result;
}

int main() {
    // One of the matches, or all of them, as the query allows one or several credentials
    assert((combinations("{\"credentials\":[" + credentialQuery("q", "urn:test", true) + "]}") == std::vector<Entries>{
            {{"a", "b"}},
            {{"a"}, {"b"}},
    })); ++checks;

    // Without `multiple`, one of the matches
    assert((combinations("{\"credentials\":[" + credentialQuery("q", "urn:test", false) + "]}") == std::vector<Entries>{
            {{"a", "b"}},
    })); ++checks;

    // A single match is offered once
    assert((combinations("{\"credentials\":[" + credentialQuery("q", "urn:other", true) + "]}") == std::vector<Entries>{
            {{"c"}},
    })); ++checks;

    // An option of a credential set offers both for its query with `multiple`, next to its other queries
    assert((combinations("{\"credentials\":[" + credentialQuery("q", "urn:test", true) + "," +
                         credentialQuery("o", "urn:other", false) + "],\"credential_sets\":[{\"options\":[[\"q\",\"o\"]]}]}") ==
            std::vector<Entries>{
                    {{"a", "b"}, {"c"}},
                    {{"a"}, {"b"}, {"c"}},
            })); ++checks;

    std::cout << "PASS " << checks << " multiple credential combination checks\n";
}
