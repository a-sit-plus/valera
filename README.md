<div align="center">

<picture>
  <img alt="Logo" src="assets/gh.png">
</picture>
&nbsp;&nbsp;&nbsp;&nbsp;
<picture>
  <source media="(prefers-color-scheme: dark)" srcset="assets/valera-w.png">
  <source media="(prefers-color-scheme: light)" srcset="assets/valera-b.png">
  <img alt="Valera" src="assets/Valera-b.png">
</picture>


# Valera – VC-K-powered CMP Identity Wallet App for iOS and Android
[![GitHub license](https://img.shields.io/badge/license-Apache%20License%202.0-brightgreen.svg?style=flat)](http://www.apache.org/licenses/LICENSE-2.0)
[![A-SIT Plus Official](https://img.shields.io/badge/A--SIT_Plus-official-005b79?logo=data%3Aimage%2Fsvg%2Bxml%3Bbase64%2CPHN2ZyB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC9zdmciIHZpZXdCb3g9IjAgMCAxNDMuNzYyODYgMTg0LjgxOTk5Ij48ZGVmcz48Y2xpcFBhdGggaWQ9ImEiIGNsaXBQYXRoVW5pdHM9InVzZXJTcGFjZU9uVXNlIj48cGF0aCBkPSJNMCA1OTUuMjhoODQxLjg5VjBIMFoiLz48L2NsaXBQYXRoPjwvZGVmcz48ZyBjbGlwLXBhdGg9InVybCgjYSkiIHRyYW5zZm9ybT0ibWF0cml4KDEuMzMzMzMzMyAwIDAgLTEuMzMzMzMzMyAtNDgyLjI1IDUxNy41MykiPjxwYXRoIGZpbGw9IiMwMDViNzkiIGQ9Ik00MTUuNjcgMjQ5LjUzYy03LjE1LjA4LTEzLjk0IDEtMjAuMTcgMi43NWE1Mi4zMyA1Mi4zMyAwIDAgMC0xNy40OCA4LjQ2IDQwLjQzIDQwLjQzIDAgMCAwLTExLjk2IDE0LjU2Yy0yLjY4IDUuNDEtNC4xNCAxMS44NC00LjM1IDE5LjA5bC0uMDIgNi4xMnYyLjE3YS43MS43MSAwIDAgMCAuNy43M2gxNi41MmMuMzkgMCAuNy0uMzIuNzEtLjdsLjAxLTIuMmMwLTIuNi4wMi01LjgyLjAzLTYuMDcuMi00LjYgMS4yNC04LjY2IDMuMDgtMTIuMDZhMjguNTIgMjguNTIgMCAwIDEgOC4yMy05LjU4IDM1LjI1IDM1LjI1IDAgMCAxIDExLjk2LTUuNTggNTUuMzggNTUuMzggMCAwIDEgMTIuNTgtMS43NmM0LjMyLjEgOC42LjcgMTIuNzQgMS44YTM1LjA3IDM1LjA3IDAgMCAxIDExLjk2IDUuNTcgMjguNTQgMjguNTQgMCAwIDEgOC4yNCA5LjU3YzEuOTYgMy42NCAzIDguMDIgMy4xMiAxMy4wMnYyNC4wOUgzNjIuNGEuNy43IDAgMCAwLS43MS43VjMzNWMwIDguNDMuMDEgOC4wNS4wMSA4LjE0LjIgNy4zIDEuNjcgMTMuNzcgNC4zNiAxOS4yMmE0MC40MyA0MC40MyAwIDAgMCAxMS45NiAxNC41N2M1IDMuNzYgMTAuODcgNi42MSAxNy40OCA4LjQ2YTc3LjUgNzcuNSAwIDAgMCAyMC4wMiAyLjc3YzcuMTUtLjA3IDEzLjk0LTEgMjAuMTctMi43NGE1Mi4zIDUyLjMgMCAwIDAgMTcuNDgtOC40NiA0MC40IDQwLjQgMCAwIDAgMTEuOTUtMTQuNTdjMS42Mi0zLjI2IDMuNzctMTAuMDQgMy43Ny0xNC42OCAwLS4zOC0uMTctLjc0LS41NC0uODJsLTE2Ljg5LS40Yy0uMi0uMDQtLjM0LjM0LS4zNC41NCAwIC4yNy0uMDMuNC0uMDYuNi0uNSAyLjgyLTEuMzggNS40LTIuNjEgNy42OWEyOC41MyAyOC41MyAwIDAgMS04LjI0IDkuNTggMzUuMDEgMzUuMDEgMCAwIDEtMTEuOTYgNS41NyA1NS4yNSA1NS4yNSAwIDAgMS0xMi41NyAxLjc3Yy00LjMyLS4xLTguNjEtLjcxLTEyLjc1LTEuOGEzNS4wNSAzNS4wNSAwIDAgMS0xMS45Ni01LjU3IDI4LjUyIDI4LjUyIDAgMCAxLTguMjMtOS41OGMtMS44Ni0zLjQ0LTIuOS03LjU1LTMuMDktMTIuMmwtLjAxLTcuNDdoODkuMTZhLjcuNyAwIDAgMCAuNy0uNzJ2LTM5LjVjLS4xLTcuNjUtMS41OC0xNC40LTQuMzgtMjAuMDZhNDAuNCA0MC40IDAgMCAwLTExLjk1LTE0LjU2IDUyLjM3IDUyLjM3IDAgMCAwLTE3LjQ4LTguNDcgNzcuNTYgNzcuNTYgMCAwIDAtMjAuMDEtMi43N1oiLz48cGF0aCBmaWxsPSIjY2U0OTJlIiBkPSJNNDE5LjM4IDI4MC42M2gtNy41N2EuNy43IDAgMCAwLS43MS43MXYxNS40MmE4LjE3IDguMTcgMCAwIDAtMy43OCA2LjkgOC4yOCA4LjI4IDAgMCAwIDE2LjU0IDAgOC4yOSA4LjI5IDAgMCAwLTMuNzYtNi45di0xNS40MmEuNy43IDAgMCAwLS43Mi0uNzEiLz48L2c%2BPC9zdmc%2B&logoColor=white&labelColor=white)](https://a-sit-plus.github.io)
[![Powered by VC-K](https://img.shields.io/badge/VC--K-powered-8A2BE2?logo=data%3Aimage%2Fsvg%2Bxml%3Bbase64%2CPHN2ZyB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC9zdmciIHZpZXdCb3g9IjAgMCA4LjAzIDkuNSI+PGcgZmlsbD0iIzhhMmJlMiIgZm9udC1mYW1pbHk9IlZBTE9SQU5UIiBmb250LXNpemU9IjEyLjciIHRleHQtYW5jaG9yPSJtaWRkbGUiPjxwYXRoIGQ9Ik01OS42NCAyMjIuMTNxMC0uOTguMzYtMS44Mi4zNy0uODQuOTgtMS40Ni42Mi0uNjIgMS40Ni0uOTYuODMtLjM2IDEuOC0uMzUgMS4wMy4wMiAxLjkuNDIuODcuNCAxLjUgMS4xMi4wNC4wNS4wMy4xMSAwIC4wNy0uMDUuMWwtMSAuODZxLS4wNi4wMy0uMTIuMDN0LS4xLS4wNnEtLjQyLS40OC0xLS43Ni0uNTYtLjMtMS4yMi0uMjgtLjYuMDEtMS4xMy4yNy0uNTQuMjQtLjkzLjY3LS40LjQyLS42Mi45OC0uMjMuNTYtLjIzIDEuMiAwIC42My4yNCAxLjE4LjI0LjU2LjY1Ljk4LjQuNDIuOTQuNjYuNTMuMjMgMS4xNC4yMy42My0uMDEgMS4yLS4zLjU1LS4yNy45Ni0uNzUuMDQtLjA1LjEtLjA1LjA2LS4wMi4xMS4wM2wxIC44NnEuMDYuMDMuMDYuMS4wMS4wNi0uMDMuMTEtLjY0LjczLTEuNTMgMS4xNC0uOS40MS0xLjk1LjQtLjk1IDAtMS43OS0uMzYtLjgyLS4zNy0xLjQzLS45OS0uNjEtLjYzLS45NS0xLjQ4LS4zNS0uODUtLjM1LTEuODN6IiBzdHlsZT0iLWlua3NjYXBlLWZvbnQtc3BlY2lmaWNhdGlvbjpWQUxPUkFOVDt0ZXh0LWFsaWduOmNlbnRlciIgdHJhbnNmb3JtPSJ0cmFuc2xhdGUoLTU5LjY0IC0yMTcuNDIpIi8+PHBhdGggZD0iTTY2LjIxIDIyMS4zNWgxLjNjLjEgMCAuMTYuMDYuMTYuMTd2MS4zOGMwIC4xMS0uMDUuMTctLjE2LjE3aC0xLjNjLS4xIDAtLjE2LS4wNi0uMTYtLjE3di0xLjM4YzAtLjExLjA1LS4xNy4xNi0uMTd6IiBsZXR0ZXItc3BhY2luZz0iLTMuMTIiIHN0eWxlPSItaW5rc2NhcGUtZm9udC1zcGVjaWZpY2F0aW9uOlZBTE9SQU5UO3RleHQtYWxpZ246Y2VudGVyIiB0cmFuc2Zvcm09InRyYW5zbGF0ZSgtNTkuNjQgLTIxNy40MikiLz48L2c+PC9zdmc+&logoColor=white&labelColor=white)](https://github.com/a-sit-plus/vck)
[![Kotlin](https://img.shields.io/badge/kotlin-multiplatform--mobile-orange.svg?logo=kotlin)](http://kotlinlang.org)
[![Kotlin](https://img.shields.io/badge/kotlin-2.4.21-blue.svg?logo=kotlin)](http://kotlinlang.org)


</div>

Valera is an identity wallet for Android and iOS, built from one [Compose Multiplatform](https://www.jetbrains.com/lp/compose-multiplatform/) codebase on [VC-K](https://github.com/a-sit-plus/vck).
It loads, stores and presents verifiable credentials, such as the PID, the mobile driving licence and the European Health Insurance Card, as SD-JWT VCs, ISO mdocs and [W3C Verifiable Credentials](https://www.w3.org/TR/vc-data-model/).

Valera is the wallet of a demo setup with an [issuer](https://wallet-issuer.a-sit.plus/) and a [relying party](https://wallet-rp.a-sit.plus/): load credentials from the issuer, keep them in Valera, and present them to the relying party.

> [!WARNING]
> Valera is for testing and demonstration only. Do not store real identity data in it.
> See [Limitations](#limitations).

<div align="center">

<img alt="Details of a PID in Valera" src="assets/screenshot.png" width="300">

</div>

Valera follows the technical specifications of eIDAS 2 and the [EU Digital Identity Wallet](https://github.com/eu-digital-identity-wallet) (EUDIW), which are still changing. It interoperates with the EU reference issuer and verifier.

## What's new in 5.9.3

Valera 5.9.3 is built on [VC-K 10](https://github.com/a-sit-plus/vck).

- **ISO mdoc requests**: Valera follows the use cases of ISO/IEC DIS 18013-5:2026 requests. It asks only for the documents a request needs, and lets you choose between alternative document sets and whether to share optional documents. Alternative data elements are shown as such, e.g. "Age over 18 or Birth date". This works over proximity, OpenID4VP and the DC API, on the same pages as for DCQL queries.
- **Relying parties**: The consent pages name the relying party as its registration certificate does, with its host or origin, and show its validation once, on the first page.
- **Disclosure**: SD-JWT VCs disclose exactly the requested claims. W3C VCs are requested by paths from the root of the VC, as OpenID4VP requires, so verifiers other than VC-K's can request them.
- **Holder keys**: Every issued credential is bound to its own key, created in secure hardware. Credentials without holder binding are supported.
- **Android**: The DC API picker offers only what the wallet can present, also with many stored credentials. The app targets Android 17 and is updated through Google Play.

### Earlier 5.9 releases

Valera 5.9.0 to 5.9.2, built on VC-K 9, added checks of issuers, relying parties and credentials:

- **Trust lists**: Valera loads the EU Lists of Trusted Entities (LoTE) to decide which issuers, relying parties and status lists it trusts. The acceptance, development and production stages can be enabled separately in the settings, where all lists can also be refreshed.
- **Relying parties**: Every presentation request is checked against the relying party's access certificate (WRPAC) and registration certificate (WRPRC), over OpenID4VP, the DC API, BLE and NFC. Problems, such as an untrusted, expired, revoked or unlinked certificate, or a request for data the relying party has not registered, are shown as warnings. A request that fails its integrity check, e.g. its signature, is rejected.
- **Issuers**: Before issuance, Valera requests signed issuer metadata and shows whether the issuer is trusted and registered for the offered credentials. Issued credentials are validated (signature, issuer trust, validity period, status, mandatory claims). If a check fails, Valera explains why and asks before storing the credential.
- **Credential details**: The details of a stored credential show its validation report. Revoked credentials can be refreshed, as well as expired ones.
- **Zero-knowledge proofs**: Valera answers requests for ISO mdoc zero-knowledge proofs (DCQL `mso_mdoc_zk`) with the [Longfellow-ZK](https://github.com/google/longfellow-zk) backend.
- **Batch issuance**: Several credentials of one offer can be selected, and are issued with one authorization.
- **EU Launchpad links**: Valera opens `eu-eaa-offer` and `eu-eaap` links on Android and iOS.
- **DC API on Android**: The matcher handles SD-JWT claim paths with array indices, `null` wildcards, whole objects and typed values.
- **Performance**: Parsing, trust evaluation and credential decoding run off the UI thread, and the iOS Identity Document Provider extension uses far less memory.

The full list of changes is in the [changelog](CHANGELOG.md).

## Features

Issuance:

- OpenID4VCI with the authorization code and pre-authorized code flows, also for several credentials of one offer at once
- Issuance over the Digital Credentials API
- Validation of issuers against signed issuer metadata, registration certificates and the Lists of Trusted Entities
- Refresh of expired or revoked credentials
- A new hardware-backed holder key for every credential, protected by biometrics or the device passcode, with key attestation (WUA); credentials without holder binding are supported too

Presentation:

- OpenID4VP with SD-JWT VCs and ISO mdocs
- DCQL queries and ISO device requests, including credential sets, use cases (ISO/IEC DIS 18013-5:2026) and alternative data elements; you choose between alternatives and whether to share optional credentials
- Zero-knowledge proofs for ISO mdoc requests (`mso_mdoc_zk`)
- Proximity presentation over Bluetooth Low Energy and NFC ([ISO/IEC 18013-5](https://www.iso.org/standard/69084.html)), with reader authentication
- Digital Credentials API on Android and iOS, including ISO/IEC 18013-7 Annex C
- Validation of the access (WRPAC) and registration (WRPRC) certificates of relying parties, with every check shown before you consent
- A technical detail view of a credential's claims, validity, status and validation report, for debugging interoperability
- Credential status from token status lists signed by trusted providers

Verification:

- Proximity verifier mode, reading and validating ISO mdocs from another wallet over BLE and NFC

### Supported credentials

| Credential                            | SD-JWT VC | ISO mdoc |
|---------------------------------------|:---------:|:--------:|
| Person Identification Data (PID)      |    yes    |   yes    |
| Mobile Driving Licence (mDL)          |    yes    |   yes    |
| European Health Insurance Card (EHIC) |    yes    |          |
| Age Verification                      |    yes    |   yes    |
| Power of Representation (PoR)         |    yes    |          |
| Certificate of Residence (CoR)        |    yes    |          |
| Tax ID                                |    yes    |          |
| e-Prescription                        |    yes    |          |

Credentials of other schemes can still be loaded and inspected with a fallback scheme. The schemes are described in the [credential collection](https://github.com/a-sit-plus/credential-collection).

## Companion services

Valera is developed together with two reference services:

| Service       | Description                                                                                                                                                                       | Links                                                                                                                              |
|---------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|------------------------------------------------------------------------------------------------------------------------------------|
| Issuer        | Spring Boot OpenID4VCI issuer, also issuing over the DC API. Issues PID, mDL, EHIC, Age Verification, PoR, CoR and Tax ID credentials as JWT VCs, SD-JWT VCs and ISO mdocs.       | [wallet-issuer.a-sit.plus](https://wallet-issuer.a-sit.plus/), [source](https://github.com/a-sit-plus/wallet-issuing-backend)      |
| Relying party | Spring Boot OpenID4VP verifier, requesting and validating presentations over QR codes, deep links and the DC API, with configurable DCQL queries and ISO device requests.          | [wallet-rp.a-sit.plus](https://wallet-rp.a-sit.plus/), [source](https://github.com/a-sit-plus/wallet-relying-party)                |

The relying party lets you define which claims of a credential are requested, and how, which makes it the easiest way to try out presentations.

## Limitations

Valera is a test bed and technology demonstrator, not a wallet for production use:

- Do not load real identity data. Treat everything in the app as test data.
- The demo issuer issues synthetic credentials, with many random or placeholder values. The demo services use ephemeral, self-signed keys that change on restart, and none of them is a trust anchor.
- eIDAS 2 / EUDIW, OpenID4VCI, OpenID4VP, HAIP and the DC API are still evolving, and interoperability may break between drafts. Valera follows the latest drafts, not a certified profile.
- Valera has not been security audited or certified, and makes no guarantees about privacy, key management or data protection.
- Only the credentials and transports listed above are supported.

## Design Principles
Valera is designed with distinctly different goals in mind than the EU reference implementation.
Most prominently, we follow a KMP-first approach. In a nutshell, this means that given the choice between
using two platform-native libraries and glue code to get a job done and investing the blood, sweat and tears it takes to
conceive a proper KMP solution, we go the distance and invest in the KMP solution.

In the end, this (at times) tiresome approach brings a couple of advantages to the table:
* Consistency across platforms
* Shared UI tests
* Common, consistent, and thoroughly tested [VC-K-powered](https://github.com/a-sit-plus/vck) business logic across
  * Issuer
  * Verifier
  * iOS App
  * Android App
* As an immediate consequence: far less margin for mistakes
* Unified cryptographic functionality integrated with platform-native biometric and passcode-based authentication based on
[Signum](https://github.com/a-sit-plus/signum).

This much tighter integration of all moving parts across back-end and front-end makes experimenting
with new features much easier compared to having multiple discrete codebases.
As a consequence, introducing new credentials (and testing issuing, and presenting them) must only be done once.
It is even possible to introduce new cryptographic algorithms or alter any part of certain workflows and propagate such changes
with very little friction across back-end and front-end.
As such, Valera, VC-K and Signum make for an ideal sandbox&nbsp;&mdash; a property actively used in teaching at TU Graz's
[Institute of Information Security](https://www.isec.tugraz.at/).

Valera, the issuing service and the demo service provider are under active development and are updated
in tandem with each other.
Outside contributions are welcome (see [CONTRIBUTING.MD](CONTRIBUTING.md))!

## Development

To set up this project locally see [DEVELOPMENT.md](DEVELOPMENT.md).

---

| ![eu.svg](assets/eu.svg) <br> Co&#8209;Funded&nbsp;by&nbsp;the<br>European&nbsp;Union |   This project has received funding from the European Union’s <a href="https://digital-strategy.ec.europa.eu/en/activities/digital-programme">Digital Europe Programme (DIGITAL)</a>, Project 101102655 — POTENTIAL.   |
|:-------------------------------------------------------------------------------------:|:-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|

---

The Apache License does not apply to the logos, (including the A-SIT logo) and the project/module name(s), as these are the sole property of A-SIT/A-SIT Plus GmbH and may not be used in derivative works without explicit permission! 
