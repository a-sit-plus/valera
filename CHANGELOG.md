# Release 5.9.4 (unreleased):


# Release 5.9.3:

Built on VC-K 10, Valera supports the use cases of ISO mdoc requests (ISO/IEC DIS 18013-5:2026), letting you choose between alternative and optional documents. Consent pages name the relying party from its registration certificate, and SD-JWT VCs disclose exactly the requested claims. Every credential gets its own hardware-backed holder key. On Android, the app targets Android 17 and updates through Google Play.

 * Update to VC-K 10.0.0-RC1:
   * Disclose exactly the claims of an SD-JWT VC that a request selects, with their parents and sub-claims, instead of also other elements of an array claim whose issuer added decoy digests to it
   * Accept SD-JWT VCs whose disclosure salts are not base64url, as RFC 9901 only requires a string, and reject disclosures whose salt or claim name is not a string
   * Match W3C VCs (VC-JWT) on paths from the root of the VC, e.g. `["credentialSubject", "given_name"]`, as OpenID4VP 1.0 requires, so that queries of other verifiers match; queries naming claims as VC-K 9 verifiers did, e.g. `["given_name"]`, no longer match
   * Tolerate the five-minute leeway of the validation also for the validity of the certificates of issuers, status lists, and relying parties, as for the artifacts they sign
 * Update to Warden Supreme 1.0.4
 * Presentation of ISO mdoc requests:
   * Follow the use cases of ISO mdoc device requests (ISO/IEC DIS 18013-5:2026): ask only for the documents of the use cases that have to be presented, choosing an alternative document set if the first one can not be satisfied, instead of requiring every requested document and showing that no credential matches when a document of an optional use case is missing
   * Select credentials for ISO mdoc requests, over proximity, OpenID4VP and the DC API, on the same pages as for DCQL queries: choose a document set of each use case and whether to present an optional one, labelled with its purpose (identity, driving privilege, or age verification) or its position, choose several credentials for a document request that allows it, with no credential preselected, show the details of the relying party on the first page if there is no start page, e.g. after the pre-request page of the DC API on iOS, and confirm on a final page, which shows why a choice of document sets is not accepted
   * Show what an ISO mdoc request asks for on the first page grouped by use case, as for the credential sets of DCQL queries: each required or optional, with its purpose, its alternative document sets, and alternative data elements, e.g. “Age over 18 or Birth date”
   * Show the alternative data elements of an ISO mdoc request, e.g. “Age over 18 or Birth date”, and the data elements the verifier intends to retain on the credential selection pages too, as on the first page
 * Relying parties:
   * Name the relying party as its registration certificate (WRPRC) does, with its trade name or else its legal name, marked “not verified” on a line of its own below the name, so that a long name does not cut it off, unless the request has been validated, instead of showing no name for OpenID4VP requests and the package name of the calling app for the DC API
   * Show the host of the relying party, e.g. of its `redirect_uri` client identifier, below its name or in its place, and the client identifier prefix with the whole client identifier below it as technical details; over the DC API, show the whole origin instead of its host, and the package name of the calling app, e.g. a browser, as technical detail instead of as the name of the relying party on up to two lines, without the labels “Name” and “Location”, as the heading “Recipient” already says what they are, in a box like the requested data
   * Show the validation report of the relying party on the first page only, the final page repeats only who receives the data; without a start page, e.g. after the pre-request page of the DC API on iOS, the first selection page shows the relying party as the start page does, with its name, location, trust, and validation
 * Presentation:
   * Head the first page “Data request” and the final page “Review and submit”, instead of “Authenticate at relying party” or “Present data to third-party citizens” on both, which repeated the top bar
   * Show the progress bar of the selection pages on the first page too, with no step done yet, and the same gap above its heading as on the other pages, and completed on the page “Authenticated”
   * Leave the same gaps around the headings of the first and the final page as on the selection pages, instead of twice as much below them and none above the heading of the final page
   * Title “Requested data” and “Available data” on the credential selection pages as the sections of the first page, and write “Requested data” in sentence case everywhere
   * On the final page, highlight inside each credential's card that it is proven with zero knowledge (if possible), instead of a “Plain”/“Try ZK”/“Enforce ZK” badge above the card; a plain mdoc is no longer marked there
   * Offer only the credentials that match a DCQL credential query for it, as for ISO mdoc document requests, instead of also showing every other stored credential as not matching; matching credentials that are expired, revoked, or not yet valid are still shown with their state
   * List a claim once on the credential selection cards, also if several claims queries of a DCQL credential query select it, e.g. the same path twice or a path and a wildcard path, as it is presented once, instead of once per claims query
   * Label the claims of W3C VCs (VC-JWT) that a verifier requests from the root of the VC, e.g. `["credentialSubject", "given_name"]`, as OpenID4VP requires and VC-K 10 verifiers do, and the claims of a stored VC whose type metadata names them that way, instead of showing their raw paths
 * DC API on Android:
   * Present the ISO mdoc documents for exactly the document requests the system picker selected them for, e.g. of an alternative document set or an optional use case, and highlight those on the first page, instead of presenting the first satisfiable document sets of the required use cases
   * Disclose the alternative data elements of an ISO mdoc document request that the system picker showed, the first available choice of each requested data element, instead of the combination VC-K prefers, which could differ, e.g. “Full name” alone instead of “Given name” and “Full name”
   * Offer only the ISO mdoc documents in the system picker that satisfy exactly one document set of each use case presented and at least one use case, as the wallet requires (ISO/IEC DIS 18013-5:2026), instead of also offering selections that the wallet then rejects, and offer a document requested by several chosen use cases once
   * Let the user present one or all of the matching credentials for a DCQL credential query with `multiple` and an ISO mdoc document request with `uniqueDocSetRequired` false in the system picker, instead of requiring all of them
   * Read `uniqueDocSetRequired` and `zkRequest` of an ISO mdoc document request in the system picker also for a device request of version 1.0, i.e. without use cases or `readerAuthAll`, as VC-K requests them, instead of ignoring them there, which offered only one credential for a document request that allows several
   * Update the matcher to Multipaz `f83461b8`: offer each credential separately in the system picker for an ISO mdoc document request with `uniqueDocSetRequired` false and a DCQL credential query with `multiple`, show a request that names no claim, or only device-signed ones, with “Mandatory Attributes”, and match keyless credentials only for requests that allow them
   * Register credentials again when the wallet holds many of them, e.g. several PID and mDL credentials with portraits, which failed because the registration exceeded the size Android allows, so that requests found no credentials; register small thumbnails of the pictures for the system's credential picker, and no longer register images and other values longer than 1024 characters for comparison with values a request asks for, as requests do not ask for them
 * DC API on iOS:
   * Show a snackbar once per app start when credentials can not be registered with the Digital Credentials API because access was denied, whose action opens the details with a link to the settings, instead of showing an error for every credential; credentials are registered as soon as access is allowed again
   * Show an error instead of terminating the Identity Document Provider extension if an exception escapes the presentation of a request, and handle a cancelled request for the status or type metadata of a credential, e.g. cancelled by its HTTP client, as a failure instead of loading forever
   * On iOS 26, start the content of the Identity Document Provider extension right below the system's header, instead of below a large empty gap that Compose Multiplatform 1.12 reserves for the rounded corners of the extension's window
 * Proximity:
   * Show the request of a reader on the same first page as for remote presentations
   * Update to Multipaz 0.102.0, as VC-K 10.0.0-SNAPSHOT does: answer the APDUs of ISO mdoc NFC data retrieval with the new suspending NFC transport, which also cancels the processing of an APDU when the reader leaves the field
 * Issuing:
   * Keep the current browser login active when another issuance or refresh asks for a new login. Leave blocked refreshes pending and let users explicitly replace a pending login with “Start a new login.”
   * Fail before creating a key if the issuer's `key_attestations_required` doesn't accept our keystore (`iso_18045_moderate`), instead of creating and attesting a key the issuer rejects
   * Cancelling the biometric prompt for a credential's key ends the issuance, instead of continuing with a proof that needs no prompt
   * End credential review one hour after its holder key was created; credentials not kept by then are discarded
 * Keys and holder binding:
   * Use a new holder key for every issued credential. Credentials bound to the previous single key keep working; credentials bound to a new key can't be presented after a downgrade
   * Delete a holder key once no credential is bound to it
   * Create holder keys in secure hardware only, with no software fallback, e.g. on Android emulators, which the wallet provider can't verify. The signer check in the capabilities now reflects this
   * Store issued credentials whose issuer requires no holder binding
   * The Android DC API credential picker offers a credential without holder binding only to requests that allow one (`require_cryptographic_holder_binding: false`), instead of offering it and then failing
   * A stored VC-JWT whose `sub` is not a `did:key` counts as not bound to a holder key, so it is only presented to requests that don't require holder binding
 * General:
   * In the credential details and presentation, do not show whether the issuer is trusted in a banner, nor the issuer trust details (the issuer, its trust status, and the fingerprint and validity of its certificate) among the technical details, as the validation report already warns about an untrusted issuer; the credential details show “Evaluating credential…” until the report is available, instead of “Evaluating Trust…”
   * Show Material 3 Expressive's wavy loading indicator on loading screens at 96 dp, as Google Play does while it updates an app, instead of one half as wide as the screen whose circle orbited the middle of the screen and whose track turned with its arc
 * Android:
   * Update check: When installed from Google Play, ask Google Play for an update and install it from the snackbar with Play's update flow, instead of comparing with the latest version announced on `wallet.a-sit.plus`; when installed otherwise, e.g. from the APK, open the Google Play listing in the Play Store app to update, or the `updateUrl` announced in `check.json`, instead of the website, falling back to the website on devices without Google Play
   * Target API 37 (Android 17), and run the device tests on an API 37 emulator with Espresso 3.7.0
   * Distribution: Add Google Play internal testing uploads through Fastlane to the manual publishing workflow, alongside APK artifacts, and document manual promotion to open testing, signing enrollment, CI credentials and Ruby setup for build hosts
 * Build:
   * Update to Kotlin 2.4.21, TestBalloon 1.1.0, and the 20260918 conventions plugin
   * Update to Compose Multiplatform 1.12.2, Material 3 1.12.0-alpha03, Navigation 2.10.0, Lifecycle 2.11.0, Navigation Event 1.1.0, and QRose 1.3.1, and compile Android against API 37, which they require; on iOS, Compose now renders in parallel by default
   * Update to Android Gradle Plugin 9.5.3, AppCompat 1.8.0, Core KTX 1.19.1, CameraX 1.7.0, DataStore 1.3.0, and atomicfu 0.33.0
   * Do not call code deprecated in VC-K 9.0.0

# Release 5.9.2:
 * Update to VC-K 9.0.0
 * Issuing: Show a loading screen after selecting the credentials to load via the browser until the browser opens, instead of returning to “My Data” at once while the authorization is started in the background
 * Status: Accept the signature of a CWT status list or identifier list whose protected header is not in the order Signum encodes it in, e.g. of the EUDI Wallet reference implementation, which failed as invalid, by verifying it again with the header in deterministic order
 * Validation: Show the status of an artifact that is not checked because other checks failed, e.g. of an untrusted WRPRC, as not checked in grey instead of as a failure, and leave it out of the summary; show a check that could not be checked on its own, e.g. without a reachable status list, in amber with the reason instead of in red

# Release 5.9.1:

Valera now checks issuers, relying parties, and credentials against the Lists of Trusted Entities, shows every check, and asks before storing a credential that fails one. Several offered credentials can be selected and issued at once, and all of them are shown afterwards. Readers over BLE, NFC, and the DC API are now verified, and the iOS Identity Document Provider extension uses far less memory, so the system no longer terminates it.

 * Update to VC-K 9.0.0-RC2
 * Issuing:
   * Select the credentials of an offer with a checkbox each instead of a dropdown, showing the scheme and representation of every offered credential, and whether the issuer is not registered for it; none is selected at first, so that the user selects each one to request explicitly, and all selected ones are requested with one authorization
   * Show every credential issued at once on the result screen, with its summary card each, instead of only the first one, also when the store has not yet shown all of them, and replace the large success image with a banner above the cards; issuing from within the wallet says that the user returns to “My Data” instead of to the requesting app or website
   * Request signed issuer metadata and show the validation of the issuer before issuance, i.e. whether its access certificate is trusted, its registration information and registration certificate, and whether it is registered for the offered credential; untrusted issuers are shown as a warning, unsigned metadata as not verified
   * Validate issued credentials with VC-K's `CredentialValidator` before storing them, which checks their integrity as before, and trust in their issuers per credential type from the Lists of Trusted Entities
   * Ask before storing an issued credential that did not pass every check, e.g. one of an untrusted issuer, an expired one, or one whose status could not be checked, show why, and store it only if the user keeps it
   * Check that an issued credential contains every claim the metadata of its type describe as mandatory, and ask before storing one that misses some, naming the claims the issuer left out; the user may still keep it
   * Validate each received credential once as VC-K decodes it from the credential response, so that an ISO mdoc is stored with exactly the bytes the issuer signed, and reject a credential that can not be decoded as failing its parsing
   * Check the status of an issued credential with its status list fetched again, replacing a cached one, instead of a status list cached for up to its time to live, also while a recent error response of its URL would suppress fetching it
   * Use the client-attestation key for DPoP when wallet attestation is enabled
 * Presentation:
   * Validate requests and their relying parties with VC-K's validation reports, and show the outcome as a warning with every check of the request, its access certificate, and its registration certificates, e.g. an untrusted, expired, revoked, or unlinked certificate, or requested data that is not registered; requests failing their integrity, e.g. their signature, are still rejected
   * Show why the WRPAC or WRPRC of a relying party is invalid, e.g. because the WRPRC could not be parsed, is revoked or suspended, its status could not be checked, or it is not linked to a valid WRPAC, and evaluate each of them even if the other one is invalid. A WRPAC or WRPRC missing from the request is shown as not provided instead of invalid
   * Warn about a request signed with a certificate that is no access certificate (WRPAC), i.e. carries no identifier of a relying party, instead of rejecting it
   * Name the failed signature as the reason for rejecting a request instead of the parsing of its access certificate, which is not checked without a valid signature
   * Resolve and display DCQL `mso_mdoc_zk` credential queries on the consent screens like ISO mdoc queries
   * Show a badge on the consent screens stating whether an ISO mdoc is requested as a plain mdoc or as a zero-knowledge proof (with or without plain fallback)
   * Show a loading screen while the selected credentials are sent to the relying party, and ignore repeated confirmations, which could submit a presentation twice
   * Parse and validate incoming requests, including certificate trust checks, off the UI thread for DC API, OpenID4VP, and proximity flows
   * Load the ZK circuits only for requests that ask for a zero-knowledge proof, which took several megabytes of memory for every presentation, e.g. in the iOS Identity Document Provider extension
 * Proximity:
   * Verify the reader authentication of requests over BLE and NFC, reject an invalid one, and show the validation of the reader and its registration certificates like for other relying parties
   * Keep the Bluetooth connection open after sending the response until the reader closes it, for up to five seconds, so that the reader receives the response instead of failing with a closed connection
   * Verifier: Validate received documents with VC-K's `CredentialValidator`, which now also verifies their device signature or device MAC over the session transcript and trusts their issuers per credential type from the Lists of Trusted Entities, and show the validation of each document with every check; untrusted, expired, or revoked documents are shown with a warning, the claims of documents failing their integrity, e.g. their signature or digests, are not shown
   * Verifier: Sign the reader authentication over the session transcript itself instead of its encoding as a byte string, which holders rejected as an invalid signature
   * Verifier: Honor the “Enable L2CAP in engagement” setting for NFC engagement, which used the general L2CAP setting instead
 * DC API:
   * Validate the reader authentication of ISO mdoc requests without registration certificates, reject an invalid one, and show the validation of the reader like for other relying parties; on iOS, show the trust status of the reader on the first screen of the extension as preliminary, and the full validation after continuing, refreshing missing or expired Trust Lists for up to three seconds first
   * Present a credential selected by the system on Android only for the credential query it was selected for, whose claims the system showed, instead of once for every credential query it matches, e.g. twice for a PID requested by two alternative ISO mdoc queries; the matcher reports the query with each entry of the picker
   * Match SD-JWT credentials on Android for DCQL claim paths with array indices or `null` wildcards, e.g. `["nationalities", null]` requested by the EUDI reference verifier, which matched no credential, and update the matcher to Multipaz `f7d8e684`; `values` of a claim with a `null` wildcard match if any selected element matches
   * Match SD-JWT claims on Android against their original object and array structure, including whole objects such as `place_of_birth`, nested wildcards and indices, and exact typed values; distinguish literal claim names containing dots, numbers or `null` from path operations, and rebuild registrations with the updated matcher format; as OpenID4VP 1.0, 7.1.1 specifies, a claim whose path selects an element of the wrong type does not match, while other options of `claim_sets` without it still may
   * Keep ISO mdoc requests as received on Android and iOS, as their reader authentication failed to verify after re-encoding a request whose encoding differs from the one of VC-K, e.g. a `zkRequest` of the age verification verifier, which was rejected
   * Send an error to the caller and end the flow when the error screen of a failed presentation is confirmed, e.g. of a rejected request, on Android and iOS, where the Identity Document Provider extension stayed open; errors while sending a presentation are now reported to the caller as well, instead of only cancelling the request
   * Answer an issuance request as declined once the user acknowledges that loading the offer, issuing, or storing the credentials failed, which left the request without an answer
   * Open the credential selection on iOS only once after continuing, as a late second navigation could replace it while in use, and show a credential whose freshness or issuer trust can not be evaluated as not checked instead of ending the flow; log uncaught exceptions before the process terminates, and requests the system cancels
   * Do not start the periodic checks of the stored credentials and of the Trust Lists, nor load the ZK circuits ahead of time, in the iOS Identity Document Provider extension, to reduce its memory usage; its requests still refresh stale Trust Lists, and load the ZK circuits when a presentation that requests a zero-knowledge proof is finalized
 * Credentials:
   * Show the validation of a stored credential in its details, i.e. its signature, the trust in its issuer, its validity period, and its status, with every check
   * Check the validity period and status of stored credentials with the validation of VC-K, which accepts a status only from status lists signed by a trusted signer, and shows other statuses as not checked
   * Offer to refresh revoked credentials, not only expired ones, as their status is now checked in the background
   * Check the status of ISO mdoc credentials with CWT status lists and identifier lists (ISO/IEC 18013-5, 12.3.6), which were requested and parsed as JWTs only and therefore reported as unknown, cache them like JWT status lists, and report an HTTP error of a status list, e.g. 406, as such instead of failing to parse the error page as a JWT
   * Cache status lists and identifier lists for at most one day, also when their time to live or expiration is later, so that they are requested again daily; a shorter time to live or an earlier expiration still applies
   * Decode the stored credentials again only if they changed, instead of on every change of any stored value, e.g. of the HTTP cache, which held a second copy of every credential, to reduce the memory usage of the iOS Identity Document Provider extension
 * Trust Lists:
   * Add “Refresh trust lists” to the settings, which downloads every List of Trusted Entities
   * Trust registration certificates (WRPRC) of relying parties and issuers issued by the providers of the List of Trusted Entities of WRPRC providers, and their status lists signed by its revocation services
   * Continue a presentation with the cached lists if refreshing them fails in any way, e.g. as a request failed, was cancelled by its client or is in its failure cooldown, which could end the DC API flow on iOS; lists that can not be read establish no trust, a status list that can not be fetched is reported as unknown, and the lists are parsed off the main thread
   * Parse each persisted list once per process, one at a time, and only when it changed, instead of every list for every trust state shown and again on every change of any stored value, which exceeded the memory limit of the iOS Identity Document Provider extension, so that the system terminated it with the lists of several stages enabled
   * Download each list once if “Refresh trust lists” and the background refresh run at the same time, e.g. after enabling a stage, which downloaded every list twice, and report an HTTP error of a list, e.g. 403, as such instead of failing to parse the error page as a list
 * General:
   * Use “Authenticate to continue” consistently for credential issuance, refresh, and presentation prompts on Android and iOS
   * Use VC-K’s public Ktor clients with Valera’s configured HTTP clients for issuing and presentation
   * Log only the headers of HTTP requests and responses in release builds and in the iOS Identity Document Provider extension, as logging their bodies, e.g. of the Trust Lists, took megabytes of memory
   * Write the stack trace of a logged exception to the log file at every log level, not only for errors, and keep the logged message of an error
   * Reduce the images of a successful and a failed presentation to the size they are shown in, which took about 6 MB of memory each

# Release 5.9.0:
 * Issuing and presentation: Accept Launchpad `eu-eaa-offer` and `eu-eaap` links on Android and iOS
 * Issuing: Clear stored and cached wallet attestations when wallet attestation is disabled in settings
 * Build: Downgrade the Gradle wrapper to 9.6.1
 * Build: Upgrade to the 20260828 conventions plugin and AGP 9, migrate the shared module to the new Kotlin Multiplatform Android library plugin API, and move the Android app to AGP built-in Kotlin
 * Build: Drop unused Android dependencies from the shared module and declare the Android app's own entry-point dependencies explicitly
 * Update to VC-K 8.0.0
 * Update to Multipaz 0.101.0
 * Credentials: Move expensive credential-list preparation and trust evaluation off the UI thread
 * DC API: Register unknown credential schemes with fallback metadata and preserve claim comparison values
 * DC API: Update the Android verification matcher from upstream Multipaz
 * DC API: Improve request grouping, fixed selections, loading and error handling, and credential selection layout
 * DC API: Match requests without claim constraints and display their mandatory attributes
 * Local transfer: Replace the malformed Bluetooth graphic with the official Material icon
 * Presentation: Label the final confirmation action Submit
 * Display trust evaluation of the Relying Party
 * Trust Lists: Load the Lists of Trusted Entities of the development stage as well as the acceptance stage, let every stage (acceptance, development, production) be enabled separately in the settings, and drop the cached lists of a stage when it is disabled
 * Trust Lists: Remove disabled-stage cache entries atomically when multiple wallet sessions access the store
 * Presentation: Replace remaining Presentation Exchange flows with DCQL and ISO DeviceRequest, including proximity and ISO DC API requests
 * Presentation: Label and show the value of every attribute an ISO DeviceRequest discloses, on both the selection and the confirmation screen
 * Presentation: Keep every requested DCQL attribute visible even when its value cannot be rendered
 * Presentation: Mark the requested attributes a verifier intends to retain beyond the transaction
 * Add WRPAC and WRPRC validation
 * Presentation: Answer ISO mdoc zero-knowledge proof requests with the Longfellow-ZK backend of `vck-longfellow`
 * DC API: Validate WRPAC and WRPRC of ISO mdoc requests against the DC API session transcript

# Release 5.8.2:
 * Networking: Use explicit CIO and Darwin HTTP engines and make Android debug trust configuration compatible with CIO
 * Prevent TLS probe errors from producing false offline results

# Release 5.8.1:
 * Update to VC-K 7.0.0
 * Rework resolving credential schemes
 * Drop support for PID in VC JWT (which was never officially specified anyway)
 * DCAPI: Update matching implementation, improve iOS state handling
 * Fix opening second provisioning flow after aborting the first one
 * Add `TrustListService` for loading LoTE regularly in the background
 * Display trust evaluation of credentials
 * Cache remote lookups of trust lists and status lists
 * Improve dark theme
 * Improve UI performance

# Release 5.8.0
 * Update to VC-K 6.0.0
 * Credentials: Show credential titles in refresh prompts and allow suppressing a prompt for a single credential
 * Issuing: Update key attestation to VC-K 6.0 / TS3 WUA 1.5 APIs
 * Raise iOS target from 16.0 to 18.6 (iOS 18 is the oldest version to still receive security updates)
 * Please migrate to issuing service at <https://wallet-issuer.a-sit.plus/>
 * Ensure compatibility with relying party at <https://wallet-rp.a-sit.plus/>
 * DC API:
   * Support requests with multiple protocols
   * Use VC-K data classes to (de-)serialize received/emitted data
   * Add support for iOS using ISO/IEC 18013-7 Annex C protocol
   * Add support for issuance via the DC API based on the preliminary spec defined in https://github.com/openid/OpenID4VCI/pull/476
   * Add a configurable OpenID4VP origin-scheme allowlist; debug builds additionally allow `http` by default

# Release 5.7.6
 * Update to VC-K 5.12.0
 * Credentials: Fix displaying age verification credential
 * Credentials: Remove support for ID Austria credential
 * Support URL scheme `av` for age verification
 * DC API: Use VC-K serializers
 * DC API: Support requests with multiple protocols
 * Add: Support refreshing of credentials
 * Add: Support presentation for general DCQL queries
 * Add: Debug version allows for localhost cleartext transmissions, supporting local test environments

# Release 5.7.5
 * Update to VC-K 5.10.1
 * Provide self-signed key attestation on issuing

# Release 5.7.4
 * Presentation:
   * Support URL scheme `haip-vp` from latest HAIP draft
   * Always show requested attributes
   * Update to [VC-K 5.10.0](https://github.com/a-sit-plus/vck/releases/tag/5.10.0), updating OpenID4VP to 1.0
   * Ensure compatibility with relying party at <https://apps.egiz.gv.at/eudi_rp/>
 * Issuing:
   * Support URL scheme `haip-vci` from latest HAIP draft
   * Support direct invocation from browser
   * Update to [VC-K 5.10.0](https://github.com/a-sit-plus/vck/releases/tag/5.10.0), updating OpenID4VCI to 1.0
   * Please migrate to issuing service at <https://wallet.a-sit.at/m7>
 * DC API:
   * Remove preview protocol
   * Update matcher
 * Credentials:
   * Update PIDs to rulebook from October 2025
   * Add [Age Verification](https://github.com/a-sit-plus/age-verification) credential
 * Proximity:
   * Update to [multipaz 0.94.0](https://github.com/openwallet-foundation/multipaz/releases/tag/0.94.0)
   * Add BLE and NFC capability checks for proximity (enabled, selected)
 * General:
   * Move transfer options selection from general settings view to proximity holder and verifier route
   * Add CapabilitiesService, CapabilitiesView to hint wrong settings
   * Add InitializationView
   * Add AuthCheckKit as new dependency
   * Build: Set `disableAppleTargets=true` in `local.properties` to disable iOS targets on non-Mac hosts

# Release 5.7.3
 * Update to VC-K 5.8.0, fixing optional attributes during presentation
 * Credentials: Add FallbackCredentialScheme for unknown schemes
 * Improve display of complex credentials in technical detail view
 * Add SessionService to handle scoped Koin objects
 * Add FallBackKeyMaterial to catch startup exceptions
 * Remove `getMatchingCredentials` (move to VC-K)

# Release 5.7.2
 * Proximity: Use fixed IACA key and certificate for reader authentication
 * Credentials: Show technical metadata (validity, status)

# Release 5.7.1
 * Update to VC-K 5.7.1, fixing JWS certificate encoding

# Release 5.7.0
 * Require biometric auth to use holder key
 * Update to VC-K 5.7.0, adding encryption and key agreement for all targets
 * Add support for OID4VP and ISO 18013-7 Annex C over the Digital Credentials API
 * Show Credential Freshness

# Release 5.6.5
 * Credentials: Safe decoding of images in credentials
 * Credentials: Update EHIC to latest schema (1.1.0)

# Release 5.6.4
 * Add: Koin Dependency Injection
 * Issuing: Fix regression not storing credentials in auth code flow
 * Presentation: Treat all requested attributes as optional by default on consent screen
 * Upgrade to VC-K 5.6.5 (improving interop)

# Release 5.6.3
 * Set iOS target of app to 16.0
 * Presentation: Improve handling queries with nested paths
 * Issuing: Do not use deprecated code from VC-K 5.6.3
 * Upgrade to VC-K 5.6.4 (improving OpenID4VCI interop)

# Release 5.6.2
 * Issuing: Handle errors on parsing credential offers
 * Proximity: Support requesting credentials aside from PID, mDL
 * Upgrade to VC-K 5.6.3 (improving OpenID4VCI interop)

# Release 5.6.1
 * Upgrade to VC-K 5.6.2 (sending `state` parameter even with `direct_post.jwt` to verifiers)
 * mDL: Fix german localization for some claims
 * PID: Support presenting all claims
 * Improve error messages
 * Add: Caching of status list tokens
 * Proximity: Persist transfer settings

# Release 5.6.0
 * Upgrade to VC-K 5.6.0
 * Display credential validity for invalid credentials
 * Update german localizations
 * Display validity of loaded credentials
 * Gracefully handle the case where the token status cannot be evaluated
 * Improve error messages
 * Add proximity presentation and verification of ISO credenitals over Bluetooth
 * Add option to open URL from verifier after successful authentication
 * Add support for EU PID with SD-JWT names from ARF 1.8.0 onwards
 * Add support for more age over claims in EU PID and mDL
 * Update Tax ID credential, to fix `sdJwtType`

# Release 5.5.2
 * Fix presentation of ISO credentials

# Release 5.5.1
 * Fix DCQL Query extraction for SD-JWT
 * Support more credential identifiers for presentation exchange
 * Update to VC-K 5.5.1

# Release 5.5.0
 * Android: Add NFC device engagement/retrieval and Bluetooth device retrieval mechanisms
 * Update to VC-K 5.5.0: Use OID4VCI Draft 15 for loading credentials
 * Please migrate to issuing service at <https://wallet.a-sit.at/m6>
