# Virtual CA — Foundation Setup

Production-oriented, multilingual, AI-powered Virtual CA and Business Management Platform for small businesses, retail stores, startups, and large enterprises.

---

## 1. Technology Stack

- **Frontend:** React 19 + TypeScript + Vite, react-router-dom, react-i18next (Marathi default, Hindi, English).
- **Backend:** Java 21 release on Spring Boot 3.2.5, Spring Security, Spring Data JPA, Flyway, Maven Wrapper.
- **Database:** PostgreSQL with Flyway schema migrations.
- **API Documentation:** OpenAPI / Swagger UI (`/swagger-ui.html`).
- **Testing:**
  - Backend: JUnit 5, Spring Boot Test, MockMvc, Mockito, Bean Validation.
  - Frontend: Vitest, React Testing Library, jsdom.

---

## 2. Project Structure

```
virtual-ca/
├── backend/
│   ├── .mvn/wrapper/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/virtualca/
│   │   │   │   ├── config/ (SecurityConfig, OpenApiConfig)
│   │   │   │   ├── controller/ (OrganizationController)
│   │   │   │   ├── dto/ (OrganizationCreateRequest, OrganizationUpdateRequest, OrganizationResponse)
│   │   │   │   ├── model/ (Organization JPA Entity)
│   │   │   │   ├── repository/ (OrganizationRepository)
│   │   │   │   ├── service/ (OrganizationService)
│   │   │   │   └── VirtualCaApplication.java
│   │   │   └── resources/
│   │   │       ├── application.yml
│   │   │       └── db/migration/V1__init.sql
│   │   └── test/
│   │       └── java/com/virtualca/
│   │           ├── controller/OrganizationControllerTest.java
│   │           └── service/OrganizationServiceTest.java
│   ├── mvnw
│   ├── mvnw.cmd
│   └── pom.xml
├── frontend/
│   ├── src/
│   │   ├── components/ (OrganizationForm, Sidebar)
│   │   ├── hooks/ (useApi)
│   │   ├── routes/ (OrganizationSettings)
│   │   ├── App.tsx
│   │   ├── i18n.ts
│   │   ├── main.tsx
│   │   ├── styles.css
│   │   └── setupTests.ts
│   ├── package.json
│   ├── tsconfig.json
│   └── vite.config.ts
├── docker-compose.yml
├── .env.example
├── .gitignore
└── README.md
```

---

## 3. Environment & Prerequisites

1. **Java:** Ensure `JAVA_HOME` points to your JDK 21+ installation (e.g. Eclipse Adoptium Temurin 21 or 25).
2. **Node.js & npm:** Node 20+ and npm.
3. **Docker:** Docker Desktop for PostgreSQL container.

---

## 4. Local Execution & Verification Commands

### Step A: Start PostgreSQL
```powershell
docker-compose up -d postgres
```
Check health:
```powershell
docker-compose ps
```

### Step B: Backend Build & Run
From the `backend/` directory:

1. **Run Backend Tests:**
```powershell
.\mvnw.cmd clean test -o
```

2. **Start Backend Server:**
```powershell
.\mvnw.cmd spring-boot:run
```
Backend runs on `http://localhost:8080`.
OpenAPI Swagger UI is available at `http://localhost:8080/swagger-ui.html`.

### Step C: Frontend Build & Run
From the `frontend/` directory:

1. **Run Frontend Tests:**
```powershell
npm run test
```

2. **Build for Production:**
```powershell
npm run build
```

3. **Start Development Server:**
```powershell
npm run dev
```
Frontend runs on `http://localhost:5173`.

---

## 5. Security & Organization Isolation

- **Endpoint Protection:** All organization read and update endpoints enforce `@PreAuthorize("hasAuthority('ORG_' + #orgId) and #id.toString().equals(#orgId.toString())")`.
- **Organization Isolation:** Requests attempting to access an organization ID differing from the authenticated user's organization authority are rejected with `403 Forbidden`.
- **Authentication:** Unauthenticated requests are rejected with `401 Unauthorized`.
- **Note on Auth Milestone:** The current milestone uses a structured token filter (`SecurityConfig.PlaceholderAuthFilter`) that extracts `Authorization: Bearer <token>` and `X-Org-Id: <UUID>` to populate Spring Security authorities. In the upcoming milestone, this will be paired with the full JWT authentication service.

---

## 6. Verifying Data in PostgreSQL

Once PostgreSQL is running and you save an organization via the frontend or API, inspect the persisted record:

```powershell
docker exec -it virtualca-postgres psql -U postgres -d virtualca -c "SELECT id, business_name, business_category, country, interface_language, currency, created_at, updated_at FROM organization;"
```
