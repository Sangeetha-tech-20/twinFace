# TwinSpace Phase 1 Architecture

## Logical Components

```text
React/Vite
    |
    | HTTP/JSON
    v
Spring Boot Backend
    |                |
    | JPA            | Private service request
    v                v
MySQL            FastAPI AI Service
```

## Service Responsibilities

- React: UI, routing, forms, API integration, accessibility.
- Spring Boot: authentication, authorization, profile management, matching orchestration, persistence.
- FastAPI: image validation, face detection, embedding generation, similarity calculation.
- MySQL: application data and audit records.

## Phase 1 Folder Structure

```text
twinFace/
├── frontend/
├── backend/
├── ai-service/
│   ├── app/
│   └── tests/
├── docs/
├── .env.example
├── .gitignore
├── README.md
└── PROJECT_STATUS.md
```

Face photos and embeddings must remain outside source control and should use private storage.
