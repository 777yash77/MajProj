# PlayGrid Development Setup Guide

## 1. Verified Prerequisites
- **Java:** JDK 21 recommended (JDK `20.0.1` builds automatically via `jdk20-compat` profile with `"-Dmaven.compiler.release=20"`).
- **Maven:** `3.9+`
- **Database:** MySQL `8.4` / `9.x` (verified locally on MySQL `9.7.1`, InnoDB, `utf8mb4_0900_ai_ci`) **or** Docker Compose (`infra/docker-compose.yml`).
- **Node.js & npm:** Node.js `22+` (`web/` runs Next.js `15.5.31`, React `19.2.9`, TypeScript `5.8.3`).
- **Flutter (mobile):** Flutter SDK (`Dart >= 3.3.0 < 4.0.0`, tested with `3.50.4` / `3.14.4`) + Android SDK/NDK for APK builds.

## 2. Clone & Configure Environment
```powershell
git clone https://github.com/777yash77/MajProj.git
cd MajProj
Copy-Item .env.example .env
```
Edit `.env` (gitignored) and optionally create `backend/src/main/resources/application-local.yml` (gitignored) with your local MySQL credentials:
```yaml
spring:
  datasource:
    url: jdbc:mysql://127.0.0.1:3306/playgrid?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true&serverTimezone=UTC
    username: root
    password: <your-local-mysql-password>
```
Never commit `.env` or `application-local.yml`.

## 3. Start MySQL
Option A — Local MySQL service running on port `3306` (`playgrid` & `playgrid_test`).  
Option B — Docker Compose:
```powershell
docker compose -f infra/docker-compose.yml up -d
# Optional S3-compatible MinIO:
docker compose -f infra/docker-compose.yml --profile object-storage up -d
```

## 4. Start Backend (`:8080`)
Flyway automatically applies `V1`–`V20` on startup.
```powershell
.\scripts\dev-start.ps1
# Or manually:
cd backend
mvn -B -o spring-boot:run "-Dspring-boot.run.profiles=dev" "-Dmaven.compiler.release=20"
```
Health check: `http://localhost:8080/actuator/health` (`UP`).  
Swagger UI (dev only): `http://localhost:8080/swagger-ui.html`.

## 5. Start Next.js Web (`:3000`)
```powershell
cd web
npm install
npm run dev
# Or production build:
npm run build; npx next start --port 3000
```

## 6. Run Flutter Android Client
```powershell
cd mobile
flutter pub get
# Android emulator (host alias 10.0.2.2):
flutter run --dart-define=PLAYGRID_API_BASE_URL=http://10.0.2.2:8080/api/v1
# Physical Android phone on same Wi-Fi LAN:
flutter run --dart-define=PLAYGRID_API_BASE_URL=http://<YOUR_PC_LAN_IP>:8080/api/v1
# Profile arm64 APK build:
flutter build apk --profile --target-platform android-arm64
```

## 7. Optional VenueGuard Edge Agent
```powershell
cd monitoring-agent
mvn test "-Dmaven.compiler.release=20"
```
