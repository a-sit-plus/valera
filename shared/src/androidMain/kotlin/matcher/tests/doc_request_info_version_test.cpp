#include "Request.h"
#include "cppbor.h"
#include <cassert>
#include <iostream>

// The DocRequestInfo keys of an ISO mdoc device request that MdocRequest::parseMdocApi() reads for each document
// request regardless of the version, see version-independent-doc-request-info.patch

using cppbor::Array;
using cppbor::Bstr;
using cppbor::Map;
using cppbor::SemanticTag;
static int checks = 0;

static std::string base64Url(const std::vector<uint8_t>& bytes) {
    static const char alphabet[] = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_";
    std::string result;
    size_t i = 0;
    for (; i + 2 < bytes.size(); i += 3) {
        uint32_t n = (bytes[i] << 16) | (bytes[i + 1] << 8) | bytes[i + 2];
        result += {alphabet[n >> 18], alphabet[(n >> 12) & 63], alphabet[(n >> 6) & 63], alphabet[n & 63]};
    }
    if (bytes.size() - i == 1) {
        uint32_t n = bytes[i] << 16;
        result += {alphabet[n >> 18], alphabet[(n >> 12) & 63]};
    } else if (bytes.size() - i == 2) {
        uint32_t n = (bytes[i] << 16) | (bytes[i + 1] << 8);
        result += {alphabet[n >> 18], alphabet[(n >> 12) & 63], alphabet[(n >> 6) & 63]};
    }
    return result;
}

// The query parseMdocApi() makes of a device request of `version` with a single mDL document request with requestInfo
static DcqlCredentialQuery parse(const std::string& version, Map requestInfo) {
    auto itemsRequest = Map(
            "docType", "org.iso.18013.5.1.mDL",
            "nameSpaces", Map("org.iso.18013.5.1", Map("family_name", false)),
            "requestInfo", std::move(requestInfo)
    ).encode();
    auto deviceRequest = Map(
            "version", version,
            "docRequests", Array(Map("itemsRequest", SemanticTag(24, Bstr(itemsRequest))))
    ).encode();
    std::string data = "{\"deviceRequest\":\"" + base64Url(deviceRequest) + "\"}";
    cJSON* json = cJSON_Parse(data.c_str());
    assert(json);
    auto request = MdocRequest::parseMdocApi("org-iso-mdoc", json);
    cJSON_Delete(json);
    assert(request);
    assert(request->dcqlQuery.dcqlCredentialQueries.size() == 1);
    return request->dcqlQuery.dcqlCredentialQueries[0];
}

int main() {
    for (const std::string version : {"1.0", "1.1"}) {
        // uniqueDocSetRequired false allows several documents, as VC-K requests them in a version 1.0 request without
        // deviceRequestInfo or readerAuthAll
        assert(parse(version, Map("uniqueDocSetRequired", false)).multiple); ++checks;
        assert(!parse(version, Map("uniqueDocSetRequired", true)).multiple); ++checks;
        assert(!parse(version, Map("docFormat", "mso_mdoc")).multiple); ++checks;

        // A zkRequest with zkRequired asks for a zero-knowledge proof
        assert(parse(version, Map("zkRequest", Map("systemSpecs", Array(), "zkRequired", true))).format ==
               "mso_mdoc_zk"); ++checks;
        assert(parse(version, Map("zkRequest", Map("systemSpecs", Array(), "zkRequired", false))).format ==
               "mso_mdoc"); ++checks;
        assert(parse(version, Map("uniqueDocSetRequired", true)).format == "mso_mdoc"); ++checks;
    }

    std::cout << "PASS " << checks << " document request info version checks\n";
}
