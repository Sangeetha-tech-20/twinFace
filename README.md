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
& ".\.venv\Scripts\python.exe" -m uvicorn app.main:app --reload --port 8000
```
