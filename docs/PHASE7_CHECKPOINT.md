# Phase 7 Checkpoint

Status: VERIFIED

## Completed

- Added the authenticated `POST /api/users/{userId}/face-matches` upload endpoint with owner authorization and persisted-consent enforcement.
- Added multipart upload bounds and accepted JPEG, PNG and WebP content types.
- Added authenticated Spring-to-FastAPI multipart and similarity calls. FastAPI now fails closed when `AI_SERVICE_API_KEY` is missing and validates similarity vectors.
- Added AES-256-GCM encryption for embedding vectors stored in MySQL. Original photos are not persisted, and no response DTO exposes vectors, hashes or storage keys.
- Face candidates require active accounts, `ELIGIBLE` visibility and current face consent; either-direction blocks are excluded.
- Consent withdrawal clears encrypted vectors and hashes. User-row locking and a post-inference consent check prevent storing an embedding after a concurrent withdrawal.
- Added Flyway V3 for encrypted vector storage, an active-vector constraint and an active lookup index.
- Aligned the encrypted-vector entity mapping with MySQL's `LONGVARBINARY` JDBC type while retaining the applied V3 `BLOB` column.
- Replaced the frontend face-match demo cards and local-only consent with persisted consent, authenticated upload, actual scores and safe empty/error states.
- Generated independent local AI service and AES keys and stored them in the Windows User environment; no key values are stored in the repository.
- Configured the JDK HTTP client to use HTTP/1.1 because Uvicorn rejects cleartext HTTP/2 upgrade requests.

## Verification

- `mvn test`: 30 passed, 0 failures, 0 errors.
- FastAPI: 11 passed. Live `/health` and `/similarity` probes passed; blank-image `/validate` and `/embeddings` requests correctly returned HTTP 422.
- Frontend tests: 8 passed; `npm run lint` passed; `npm run build` passed.
- `mvn flyway:info`, `mvn flyway:migrate` and `mvn flyway:validate`: V3 applied and validated on local MySQL 8.0.45.
- Spring Boot started against MySQL after schema validation; `GET /api/health` returned HTTP 200. FastAPI `/health` also returned HTTP 200.
- Backend unit/integration tests verify consent gating, concurrent-withdrawal behavior, encryption/tamper rejection, safe DTOs, and deletion on withdrawal.
- The user-provided `backend/test-images/demo-face.png` passed live YuNet/SFace inference and returned a 128-element SFace 2021dec embedding.
- Live Spring → FastAPI → MySQL integration passed: consent, authentication and cross-user checks returned 400/401/403; two eligible consenting users uploaded successfully; the requester received a safe match DTO.
- MySQL contained two active non-empty encrypted vectors after upload. Withdrawing candidate consent deactivated its embedding and nulled encrypted bytes; a subsequent request no longer returned that candidate.
- Temporary integration accounts and rows were removed successfully.
- The initial 503 was traced to the JDK client's cleartext HTTP/2 upgrade, which Uvicorn rejected as an invalid HTTP request. Pinning the client to HTTP/1.1 resolved the flow.

## Verification Still Required

- The frontend test mocks its API calls; the real browser-to-backend face flow remains unverified.
- Deployment and production-scale operational checks remain out of scope for this phase.
