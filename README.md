# TwinSpace

TwinSpace is an AI-assisted face and character similarity platform.

## Technology

- React 19 and Vite
- Java 25 and Spring Boot 4
- Python 3.13 and FastAPI
- MySQL 8.4
- Maven

## Project Structure

```text
twinFace/
├── frontend/       # React user interface
├── backend/        # Spring Boot REST API
├── ai-service/     # FastAPI face-processing service
├── docs/           # Architecture and database documentation
├── .env.example
└── README.md
```

## Windows Setup

```powershell
java -version
mvn -version
& "$env:LOCALAPPDATA\Programs\Python\Python313\python.exe" --version
node --version
npm --version
mysql --version
```

### Frontend

```powershell
cd frontend
npm install
npm run dev
```

### Backend

Set `JWT_SECRET` to a random value of at least 32 bytes before starting the API.
For a local PowerShell session, generate one without writing it to the repository:

```powershell
$bytes = New-Object byte[] 32
$rng = [Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($bytes)
$env:JWT_SECRET = [Convert]::ToBase64String($bytes)
$rng.Dispose()
```

Keep the value private and stable while tokens need to remain valid. The backend
refuses to start if the secret is missing or too short.

Face matching also requires a private service key and an independent 32-byte
AES key. Generate them in PowerShell; do not put generated values in the
repository:

```powershell
$rng = [Security.Cryptography.RandomNumberGenerator]::Create()
$serviceBytes = New-Object byte[] 32
$encryptionBytes = New-Object byte[] 32
$rng.GetBytes($serviceBytes)
$rng.GetBytes($encryptionBytes)
$env:AI_SERVICE_API_KEY = [Convert]::ToBase64String($serviceBytes)
$env:FACE_EMBEDDING_ENCRYPTION_KEY = [Convert]::ToBase64String($encryptionBytes)
[Environment]::SetEnvironmentVariable("AI_SERVICE_API_KEY", $env:AI_SERVICE_API_KEY, "User")
[Environment]::SetEnvironmentVariable("FACE_EMBEDDING_ENCRYPTION_KEY", $env:FACE_EMBEDDING_ENCRYPTION_KEY, "User")
[Array]::Clear($serviceBytes, 0, $serviceBytes.Length)
[Array]::Clear($encryptionBytes, 0, $encryptionBytes.Length)
$rng.Dispose()
```

Keep the encryption key stable and backed up in a secure secret manager. Losing
or rotating it without re-encrypting the database makes stored embeddings
unreadable. The Spring API and protected FastAPI endpoints fail closed when
their required keys are not configured.

```powershell
cd backend
mvn spring-boot:run
```

### FastAPI

```powershell
cd ai-service
& "$env:LOCALAPPDATA\Programs\Python\Python313\python.exe" -m venv .venv
& ".venv\Scripts\Activate.ps1"
python -m pip install --upgrade pip
pip install -r requirements.txt
uvicorn app.main:app --reload --port 8000
```

## Phase 1 Status

- Workspace initialized
- React/Vite created
- Spring Boot/Maven created
- FastAPI skeleton created
- MySQL 8.4 installed
- Git repository initialized
- GitHub remote intentionally not configured because no repository URL was provided

## MySQL setup

Run the setup script when you know the local MySQL root password:

```powershell
.\scripts\setup_mysql.ps1 -AppPassword "ChangeMeForLocalOnly123!"
```

Set the application environment variables from `.env.example` before starting Spring Boot.

## FastAPI face models

```powershell
cd ai-service
& ".\.venv\Scripts\python.exe" scripts\download_models.py
& ".\.venv\Scripts\python.exe" -m uvicorn app.main:app --reload --host 127.0.0.1 --port 8000
```

Face uploads are sent through the authenticated Spring API. The AI service
processes each image in memory; the original photo is not stored. Only the
embedding is persisted, encrypted with AES-256-GCM in MySQL, and erased when
face consent is withdrawn. Face search includes only active users who both
granted face consent and set their profile visibility to `ELIGIBLE`; blocked
users are excluded. API responses contain similarity scores and display names,
never embeddings or encryption data.
