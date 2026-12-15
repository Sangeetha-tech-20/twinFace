# Phase 4 Checkpoint

Status: COMPLETED AND VERIFIED

## Completed

- Registration and login issue signed JWT access tokens.
- Passwords are stored with BCrypt hashing.
- JWT secret is required through `JWT_SECRET`; startup rejects missing or undersized secrets.
- Invalid credentials return the same unauthorized response.
- Stateless security protects API routes and validates active users on each request.
- User-scoped endpoints enforce owner access; administrative user/question operations require the ADMIN role.
- User audit-log retrieval is restricted to that user's actor records.
- CORS allows the configured frontend origin.
- React registration/login use the API, store the returned access token, and protect authenticated routes.

## Verification

- `mvn test`: 14 tests passed, 0 failures, 0 errors.
- Authentication API tests cover registration, login, invalid credentials, malformed tokens, unauthenticated access, owner access, cross-user denial, and admin access.
- Real MySQL runtime smoke test passed for registration/login, owner access, cross-user denial (403), and unauthenticated access (401).
- Frontend `npm run build`, `npm test`, and `npm run lint` passed.

## Limitation

Browser logout removes the locally stored token. There is no server-side token revocation; an issued token remains valid until its configured expiry.
