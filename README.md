# Distributed Lovable

A microservices-based backend platform inspired by Lovable for building, managing, previewing, and AI-generating web
applications. It combines Spring Cloud infrastructure (API Gateway, Config Server, Eureka), domain services for
accounts/billing, collaborative workspaces, and streaming AI code generation, plus a shared library for JWT security,
DTOs, enums, and exception handling.

## Architecture

```mermaid
flowchart LR
    Client["Client / Postman"] --> GW["api-gateway (:8080)"]

    GW -->|"/api/v1/account/**<br/>StripPrefix=2"| ACC["account-service<br/>(:9050 /account)"]
    GW -->|"/api/v1/workspace/**<br/>StripPrefix=2"| WS["workspace-service<br/>(:9020 /workspace)"]
    GW -->|"/api/v1/intelligence/**<br/>StripPrefix=2"| INT["intelligence-service<br/>(:9030 /intelligence)"]

    WS -.->|"OpenFeign"| ACC
    INT -.->|"OpenFeign"| ACC
    INT -.->|"OpenFeign"| WS

    CFG["config-service (:8888)"] -.-> GW
    CFG -.-> ACC
    CFG -.-> WS
    CFG -.-> INT

    EUR["discovery-service (:8761)"] -.-> GW
    EUR -.-> ACC
    EUR -.-> WS
    EUR -.-> INT

    ACC --> PG1["PostgreSQL<br/>lovable-account-db"]
    ACC --> STR["Stripe API / Webhooks"]

    WS --> PG2["PostgreSQL<br/>lovable-workspace-db"]
    WS --> RED["Redis (:6379)"]
    WS --> MIN["MinIO (:9000)"]
    WS --> K8S["Kubernetes (Fabric8)"]

    INT --> PG3["PostgreSQL<br/>lovable-intelligence-db"]
    INT --> LLM["OpenRouter / OpenAI-compatible LLM"]
    INT -.-> KFK["Kafka (:29092)"]
```

## Modules & Services

| Module                          | Port   | Context Path    | Gateway Prefix            | Database                  | Responsibilities                                                                                                  |
|---------------------------------|--------|-----------------|---------------------------|---------------------------|-------------------------------------------------------------------------------------------------------------------|
| `config-service`                | `8888` | `/`             | —                         | —                         | Spring Cloud Config Server backed by Git config repo                                                              |
| `discovery-service`             | `8761` | `/`             | —                         | —                         | Netflix Eureka service registry                                                                                   |
| `api-gateway`                   | `8080` | `/`             | `/api/v1/**`              | —                         | Reactive Spring Cloud Gateway (WebFlux) routing with `StripPrefix=2`                                              |
| `account-service`               | `9050` | `/account`      | `/api/v1/account/**`      | `lovable-account-db`      | Auth (signup/login/JWT/profile), Stripe subscriptions, checkout, portal, webhooks, internal user/plan APIs        |
| `workspace-service`             | `9020` | `/workspace`    | `/api/v1/workspace/**`    | `lovable-workspace-db`    | Projects CRUD, member management (RBAC), MinIO file tree/content, Redis, Kubernetes preview deployments           |
| `intelligence-service`          | `9030` | `/intelligence` | `/api/v1/intelligence/**` | `lovable-intelligence-db` | Streaming AI chat (SSE via Spring AI), code generation tools, file tree context advisor, chat history, usage logs |
| `common-library` (`common-lib`) | —      | —               | —                         | —                         | Shared JWT auth filter/util, security auto-config, global exception handler, common DTOs & enums                  |

## Tech Stack

- **Language & Build**: Java 17, Maven (multi-module aggregator with Maven wrappers in services)
- **Framework**: Spring Boot `4.0.10` (`4.0.3` in `common-lib`), Spring Cloud `2025.1.5` (`2025.1.0` in `common-lib`)
- **AI Integration**: Spring AI `2.0.3` (`spring-ai-starter-model-openai`, configured for OpenRouter with
  `google/gemini-3-flash-preview` and `qwen/qwen3-embedding-8b`)
- **Security**: Spring Security, stateless JWT via JJWT `0.12.6`
- **Data & Messaging**: PostgreSQL (Spring Data JPA / Hibernate), Redis, Apache Kafka
- **Storage & Deployment**: MinIO `8.6.0` (project files), Fabric8 Kubernetes Client `7.3.1` (preview deployments)
- **Payments**: Stripe Java SDK `31.1.0`
- **Utilities**: MapStruct `1.6.x`, Lombok, OpenFeign, Spring Boot Actuator

## Project Structure

```text
distributed.lovable/
├── common-library/                   # Shared DTOs, enums, JWT security & global exception handling
├── config-service/                   # Spring Cloud Config Server (:8888)
├── discovery-service/                # Eureka Discovery Server (:8761)
├── api-gateway/                      # Spring Cloud Gateway WebFlux (:8080)
├── account-service/                  # Auth, users, billing & Stripe webhooks (:9050/account)
├── workspace-service/                # Projects, members, files & K8s deploys (:9020/workspace)
├── intelligence-service/             # AI chat streaming (SSE), history & usage (:9030/intelligence)
├── lovable-config-server-master/     # Reference YAML configs for default & k8s profiles
├── .documents/
│   ├── distributed-lovable.postman_collection.json
│   ├── distributed-lovable-api-mindmap.html
│   └── distributed-lovable-architecture.xlsx
├── logback-spring.xml
└── pom.xml
```

## API Overview

All external requests go through the API Gateway at `http://localhost:8080`. The gateway strips the first two path
segments (`/api/v1`) and forwards to the target service's context path.

### Account Service (`/api/v1/account/**`)

| Method | Path                                        | Auth       | Description                                       |
|--------|---------------------------------------------|------------|---------------------------------------------------|
| `POST` | `/api/v1/account/auth/signup`               | Public     | Register a new user and return JWT + profile      |
| `POST` | `/api/v1/account/auth/login`                | Public     | Authenticate user and return JWT + profile        |
| `GET`  | `/api/v1/account/auth/me`                   | Bearer JWT | Get current authenticated user's profile          |
| `GET`  | `/api/v1/account/billing/me/subscriptions`  | Bearer JWT | Get current user's subscription details           |
| `POST` | `/api/v1/account/billing/payments/checkout` | Bearer JWT | Create a Stripe checkout session for a `planId`   |
| `POST` | `/api/v1/account/billing/payments/portal`   | Bearer JWT | Open the Stripe customer billing portal           |
| `POST` | `/api/v1/account/billing/webhooks/payment`  | Webhook*   | Handle Stripe webhook events (`Stripe-Signature`) |

> \* See [Known Issues & Notes](#known-issues--notes) regarding the webhook permitAll path mismatch.

### Workspace Service (`/api/v1/workspace/**`)

| Method   | Path                                                            | Auth       | Description                                                  |
|----------|-----------------------------------------------------------------|------------|--------------------------------------------------------------|
| `GET`    | `/api/v1/workspace/projects`                                    | Bearer JWT | List projects accessible to the current user                 |
| `GET`    | `/api/v1/workspace/projects/{id}`                               | Bearer JWT | Get project summary by ID                                    |
| `POST`   | `/api/v1/workspace/projects`                                    | Bearer JWT | Create a new project (`201 Created`)                         |
| `PATCH`  | `/api/v1/workspace/projects/{id}`                               | Bearer JWT | Update project name                                          |
| `DELETE` | `/api/v1/workspace/projects/{id}`                               | Bearer JWT | Soft delete a project                                        |
| `POST`   | `/api/v1/workspace/projects/{id}/deploy`                        | Bearer JWT | Deploy project preview to Kubernetes and return `previewUrl` |
| `GET`    | `/api/v1/workspace/projects/{projectId}/members`                | Bearer JWT | List project members                                         |
| `POST`   | `/api/v1/workspace/projects/{projectId}/members`                | Bearer JWT | Invite a member (`OWNER`, `EDITOR`, `VIEWER`)                |
| `PATCH`  | `/api/v1/workspace/projects/{projectId}/members/{memberId}`     | Bearer JWT | Update a member's role                                       |
| `DELETE` | `/api/v1/workspace/projects/{projectId}/members/{memberId}`     | Bearer JWT | Remove a member (`204 No Content`)                           |
| `GET`    | `/api/v1/workspace/projects/{projectId}/files`                  | Bearer JWT | Get project file tree                                        |
| `GET`    | `/api/v1/workspace/projects/{projectId}/files/content?path=...` | Bearer JWT | Get raw file content                                         |

### Intelligence Service (`/api/v1/intelligence/**`)

| Method | Path                                             | Auth       | Description                                           |
|--------|--------------------------------------------------|------------|-------------------------------------------------------|
| `POST` | `/api/v1/intelligence/chat/stream`               | Bearer JWT | Stream AI generation events (`text/event-stream` SSE) |
| `GET`  | `/api/v1/intelligence/chat/projects/{projectId}` | Bearer JWT | Get chat history and events for a project             |

### Internal Service APIs (OpenFeign / Direct)

- **account-service (`:9050/account`)**:
    - `GET /internal/v1/users/{id}`
    - `GET /internal/v1/users/by-email?email=...`
    - `GET /internal/v1/billing/current-plan`
- **workspace-service (`:9020/workspace`)**:
    - `GET /internal/v1/projects/{projectId}/files/tree`
    - `GET /internal/v1/projects/{projectId}/files/content?path=...`
    - `GET /internal/v1/projects/{projectId}/permission/check?permission=...`

### Platform & Health

- **Config Server**: `http://localhost:8888/{service-name}/default`
- **Eureka Apps**: `http://localhost:8761/eureka/apps`
- **Actuator Health**:
    - Gateway: `http://localhost:8080/actuator/health`
    - Account: `http://localhost:9050/account/actuator/health`
    - Workspace: `http://localhost:9020/workspace/actuator/health`
    - Intelligence: `http://localhost:9030/intelligence/actuator/health`

## Prerequisites

- **JDK 17** and **Maven** (or each service's `mvnw` / `mvnw.cmd`)
- **PostgreSQL** listening on `localhost:9010` with three databases:
    - `lovable-account-db`
    - `lovable-workspace-db`
    - `lovable-intelligence-db`
- **Redis** on `localhost:6379` (for `workspace-service`)
- **MinIO** on `localhost:9000` with bucket `projects` (for `workspace-service`)
- **Kafka** on `localhost:29092` (configured in shared `application.yml`)
- **Kubernetes cluster / kubeconfig** (optional, required for `/projects/{id}/deploy`)
- **Stripe test account** (for checkout, portal, and webhook testing)
- **OpenRouter / OpenAI-compatible API key** (for `intelligence-service`)

## Getting Started

### 1. Build `common-library` first

Each domain service depends on `com.distributed.lovable:common-lib:1.0.0`:

```bash
cd common-library
mvn clean install -DskipTests
```

### 2. Start services in order

Open separate terminals (use `./mvnw` on macOS/Linux or `.\mvnw.cmd` on Windows):

1. **Config Service (`:8888`)**
   ```bash
   cd config-service && ./mvnw spring-boot:run
   ```
2. **Discovery Service / Eureka (`:8761`)**
   ```bash
   cd discovery-service && ./mvnw spring-boot:run
   ```
3. **API Gateway (`:8080`)**
   ```bash
   cd api-gateway && ./mvnw spring-boot:run
   ```
4. **Domain Services** (in any order)
   ```bash
   cd account-service && ./mvnw spring-boot:run
   cd workspace-service && ./mvnw spring-boot:run
   cd intelligence-service && ./mvnw spring-boot:run
   ```

> All services import config from `http://localhost:8888` on startup
> (`spring.config.import: configserver:http://localhost:8888`), so make sure `config-service` is up first.

## Configuration Profiles

Configurations live in the external Git config repo (mirrored locally in `lovable-config-server-master/`):

- **`default` profile (local dev)**: Connects to `localhost` PostgreSQL (`9010`), Redis (`6379`), MinIO (`9000`), Kafka
  (`29092`), and Eureka (`8761`).
- **`k8s` profile (Kubernetes)**: Disables Eureka/discovery, uses cluster DNS service URIs, and reads secrets from
  environment variables:
    - `DB_PASSWORD`
    - `JWT_SECRET`
    - `STRIPE_API_KEY`, `STRIPE_WEBHOOK_SECRET`
    - `MINIO_ROOT_USER`, `MINIO_ROOT_PASSWORD`
    - `AI_API_KEY`
    - `FRONTEND_URL`, `PREVIEW_DOMAIN`, `PREVIEW_NAMESPACE`, `PROXY_PORT`

## Testing with Postman

Import [
`.documents/distributed-lovable.postman_collection.json`](.documents/distributed-lovable.postman_collection.json)
(Postman Collection v2.1, 37 requests) to test every endpoint immediately:

1. Run **01. Account Service → Auth → Signup** (or **Login**) — automatically saves `{{token}}` and `{{userId}}`.
2. All protected requests inherit `Bearer {{token}}`.
3. **Create Project** auto-saves `{{projectId}}`, **Invite Member** auto-saves `{{memberId}}`, and **Deploy Project
   Preview** auto-saves `{{previewUrl}}`.

## Security & Roles

- **Stateless JWT**: `common-library` provides `JwtAuthFilter`, `JwtUserPrincipal`, `AuthUtil`, and
  `SharedSecurityAutoConfiguration`.
- **Signup/Login Validation**:
    - `userName`: valid non-blank email (`@Email @NotBlank`)
    - `name` (signup): 4–15 characters
    - `password`: 4–15 characters
- **Project RBAC** (`ProjectRole` → `ProjectPermission`):
    - `OWNER`: `VIEW`, `EDIT`, `DELETE`, `MANAGE_MEMBERS`, `VIEW_MEMBERS`
    - `EDITOR`: `VIEW`, `EDIT`, `DELETE`, `VIEW_MEMBERS`
    - `VIEWER`: `VIEW`, `VIEW_MEMBERS`

## Known Issues & Notes

- **Stripe webhook permitAll mismatch**: `api-gateway.yml` permits `/api/v1/account/webhooks/**` and
  `AccountSecurityConfig` permits `/webhooks/**`, while `BillingController` maps `/billing/webhooks/payment`. Align
  these paths so unauthenticated Stripe webhook deliveries are not rejected.
- **Internal workspace path variable casing**: `InternalWorkspaceController` declares `@PathVariable Long projectID`
  against `{projectId}` in `/files/tree` and `/files/content`.
- **Feign permission endpoint mismatch**: `intelligence-service`'s `WorkspaceClient` calls
  `/internal/v1/projects/{projectId}/permissions/check?permissions=...` (plural), while `InternalWorkspaceController`
  exposes `/internal/v1/projects/{projectId}/permission/check?permission=...` (singular).
- **Hardcoded local credentials**: `config-service/src/main/resources/application.yaml` and
  `lovable-config-server-master/*.yml` currently contain hardcoded tokens/keys for local development. Rotate them and
  move secrets to environment variables before sharing or deploying publicly.
- **Parent vs. child POM versions**: The root aggregator `pom.xml` declares Spring Boot `3.3.12` / Spring Cloud
  `2023.0.5` / Spring AI `1.0.3`, while child modules declare their own parents on Spring Boot `4.0.x` / Spring Cloud
  `2025.1.x` / Spring AI `2.0.3`. Build modules individually with their own POM/wrapper or align the parent POM.
