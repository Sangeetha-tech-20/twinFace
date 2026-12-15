# Phase 5 Checkpoint

Status: CORE PROFILE AND CONSENT FEATURES COMPLETED AND VERIFIED

## Completed

- Profile create/read/update is connected to the frontend and backend API.
- Profile fields and visibility are loaded into editable controls and persisted.
- Backend validates adult birth dates and profile field lengths.
- Registration requires date of birth, rejects users under 18, and creates a default-private profile.
- Privacy settings load and persist face-consent state; consent is denied by default.
- Grant and withdrawal events are stored separately, preserving consent history.
- Private photo storage keys are excluded from photo API responses.
- Match recommendations include only profiles explicitly set to `ELIGIBLE`; private and friends-only profiles are omitted.
- Placeholder privacy controls were removed where corresponding backend/storage actions do not exist.

## Verification

- `mvn test`: 19 passed, 0 failures, 0 errors.
- Frontend tests: 4 passed; `npm run lint` and `npm run build` passed.
- Real MySQL smoke test rejected underage registration and verified adult signup with a default-private profile, denied-by-default consent, grant/withdrawal, and photo storage-key privacy.
- Temporary smoke-test records were removed.

## Remaining Work

- Face processing is not connected to the app; consent is persisted, but photos are not uploaded or analyzed.
- Actual image upload, private file storage, and photo/embedding deletion require selecting and integrating a storage service. The current face-photo selection is only a local preview.
- Friends-only recommendations require friend relationships; those profiles are currently excluded.
- Password change and account deletion are not implemented.
