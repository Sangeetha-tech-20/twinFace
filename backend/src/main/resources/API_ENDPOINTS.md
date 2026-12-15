# TwinSpace Backend Phase 3 API

Base URL: `http://localhost:8080/api`

Interactive API documentation:

- OpenAPI JSON: `GET /api/docs`
- Swagger UI: `/api/docs/ui`

## Health

- `GET /api/health`

## Users

- `POST /api/users`
- `GET /api/users`
- `GET /api/users/{id}`

## Profile, Photos and Consent

- `PUT /api/users/{userId}/profile`
- `GET /api/users/{userId}/profile`
- `POST /api/users/{userId}/photos`
- `DELETE /api/users/{userId}/photos/{photoId}`
- `PUT /api/users/{userId}/face-consent`
- `DELETE /api/users/{userId}/face-consent`
- `GET /api/users/{userId}/face-consent`

## Personality

- `GET /api/personality/questions`
- `POST /api/personality/questions`
- `GET /api/users/{userId}/personality/answers`
- `PUT /api/users/{userId}/personality/answers`

## Matches

- `POST /api/users/{userId}/matches`
- `GET /api/users/{userId}/matches`
- `POST /api/users/{userId}/saved-matches?matchId={matchId}`
- `GET /api/users/{userId}/saved-matches`
- `DELETE /api/users/{userId}/saved-matches/{savedMatchId}`

## Safety and Audit

- `POST /api/users/{userId}/blocks`
- `GET /api/users/{userId}/blocks`
- `POST /api/users/{userId}/reports`
- `GET /api/users/{userId}/audit-logs`

## Privacy Rules

- API responses do not include password hashes.
- API responses do not include private photo storage keys or biometric embeddings.
- All biometric and face-processing data must remain private.
- Authentication is intentionally not implemented in this phase.
