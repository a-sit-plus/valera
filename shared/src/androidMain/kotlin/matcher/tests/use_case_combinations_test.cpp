#include "CredentialDatabase.h"
#include "dcql.h"
#include <cassert>
#include <iostream>

// The picker combinations of the use cases of an ISO mdoc device request, see
// DcqlResponse::getCredentialCombinations(): the document requests are the credential queries `cred<i>`, the use cases
// the credential sets, and their document sets the options.

static int checks = 0;

// Credentials are only compared by their address here
static char credentialStorage[8];
static Credential* credential(size_t index) { return reinterpret_cast<Credential*>(&credentialStorage[index]); }

static std::string docRequest(size_t index) { return "cred" + std::to_string(index); }

// A document set of one matching credential per document request, credential i for document request i
static DcqlResponseCredentialSetOption documentSet(const std::vector<size_t>& docRequests) {
    std::vector<DcqlResponseCredentialSetOptionMember> members;
    for (auto index : docRequests) {
        members.push_back(DcqlResponseCredentialSetOptionMember{{
                DcqlResponseCredentialSetOptionMemberMatch{credential(index), {}, docRequest(index)}
        }});
    }
    return DcqlResponseCredentialSetOption{members};
}

static DcqlResponseCredentialSet useCase(bool mandatory, const std::vector<std::vector<size_t>>& documentSets) {
    std::vector<DcqlResponseCredentialSetOption> options;
    for (const auto& set : documentSets) {
        options.push_back(documentSet(set));
    }
    return DcqlResponseCredentialSet{!mandatory, options};
}

// Each combination as the document requests each of its picker entries offers credentials for
using Entries = std::vector<std::set<std::string>>;

static std::vector<Entries> combinations(std::vector<DcqlResponseCredentialSet> useCases, bool useCaseRules = true) {
    DcqlResponse response{useCases};
    std::vector<Entries> result;
    for (const auto& combination : response.getCredentialCombinations(useCaseRules)) {
        Entries entries;
        for (const auto& element : combination.elements) {
            std::set<std::string> ids;
            for (const auto& match : element.matches) {
                ids.insert(match.credentialQueryId);
            }
            entries.push_back(ids);
        }
        result.push_back(entries);
    }
    return result;
}

int main() {
    // [cred0] or [cred1], and [cred1]: cred0 for the first and cred1 for the second use case satisfies both document
    // sets of the first, so only cred1 for both is offered, once
    assert((combinations({useCase(true, {{0}, {1}}), useCase(true, {{1}})}) == std::vector<Entries>{
            {{"cred1"}}
    })); ++checks;

    // Without a document request shared between use cases, single-member document sets are still offered in one entry
    assert((combinations({useCase(true, {{0}, {1}}), useCase(true, {{2}})}) == std::vector<Entries>{
            {{"cred0", "cred1"}, {"cred2"}}
    })); ++checks;

    // A document set that contains another one of its use case satisfies both
    assert((combinations({useCase(true, {{0}, {0, 2}})}) == std::vector<Entries>{
            {{"cred0"}}
    })); ++checks;

    // At least one use case has to be satisfied, so leaving out every optional one is not offered
    assert((combinations({useCase(false, {{0}})}) == std::vector<Entries>{
            {{"cred0"}}
    })); ++checks;

    // An optional use case that shares a document request with a mandatory one presents it once
    assert((combinations({useCase(true, {{0}}), useCase(false, {{0, 1}})}) == std::vector<Entries>{
            {{"cred0"}, {"cred1"}},
            {{"cred0"}},
    })); ++checks;

    // A DCQL query has no such rule: a credential set needs one option satisfied only (OpenID4VP 1.0, 6.4.2)
    assert((combinations({useCase(true, {{0}, {1}}), useCase(true, {{1}})}, false) == std::vector<Entries>{
            {{"cred0", "cred1"}, {"cred1"}}
    })); ++checks;

    std::cout << "PASS " << checks << " ISO use case combination checks\n";
}
