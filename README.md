<div align="center">

# Mosaic

### One workspace, built for your business.

A multi-tenant, blueprint-driven CRM that sets itself up in minutes.
Pick a template for your kind of business and start working.

![Java](https://img.shields.io/badge/Java-21-orange?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-4-6DB33F?logo=springboot&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-Flyway-336791?logo=postgresql&logoColor=white)
![Deployed on Railway](https://img.shields.io/badge/Backend-Railway-0B0D0E?logo=railway&logoColor=white)
![Frontend on Netlify](https://img.shields.io/badge/Frontend-Netlify-00C7B7?logo=netlify&logoColor=white)

**Team BITBUSTERS** | Final-year project, VES Polytechnic

</div>

---

## Live demo

| | Link |
|---|---|
| Web app | https://mosaic199.netlify.app |
| API (public templates list) | https://mosaic-production-5fa64030.up.railway.app/api/blueprints |

Payments run in Razorpay **test mode**. No real money is ever charged. Use card `4111 1111 1111 1111` with any future expiry.

---

## The idea in 30 seconds

Small businesses such as salons, gyms, clinics, bakeries and tuition centres keep customers in notebooks, Excel sheets and WhatsApp. Big CRMs like Zoho or Salesforce can fix that, but the owner must first design modules, fields and pipelines.

**Mosaic removes that setup.** The owner picks a *blueprint* for their business type, and the workspace arrives ready: pipeline stages, custom fields, automation rules, job statuses and sample data.

| | Generic CRM | Mosaic |
|---|---|---|
| First day | Configure modules, fields and pipelines | Choose a template and start |
| Built for | Sales teams in any industry | Small local businesses, one template per business type |
| Pricing | Usually per user | Flat Rs 149 per month per workspace after a 14-day free trial |
| Importing old data | Manual field mapping | AI reads a messy Excel or CSV and shows a preview first |

---

## Features

**Workspace and templates**
- 15 ready-made blueprints (JSON files) loaded at startup
- Visitors can preview and personalise a template before registering
- A workspace picks its template once; labels, stages and fields come from it

**Daily CRM**
- Leads with a pipeline, assignment and conversion to customers
- Customers with template-defined custom fields
- Tasks, appointments, renewals, inventory with stock movements, repair jobs with notes and parts, customer payments
- Workflow rules, for example "create a follow-up task when a lead reaches a stage"
- In-app notifications and email alerts, plus a daily summary email

**AI import**
- Upload Excel or CSV, the AI cleans and maps the rows
- Every row is marked OK, WARNING, DUPLICATE or ERROR
- Nothing is saved until the user confirms the preview
- Instructions hidden inside cells are treated as plain data (prompt-injection safe)

**Team and access**
- Roles: Owner, Manager, Salesperson, Staff
- Staff are locked to an allow-list of actions

**Accounts and billing**
- Email sign-up with verification, forgot and reset password
- Google sign-in
- 14-day free trial, Razorpay subscription, expired workspaces are blocked (HTTP 402)

---

## Templates

Salon, gym, clinic, education and tuition, bakery, travel agency, repair shop, real estate, photography, car showroom, and more. Each one defines its own stages, fields, workflows, labels, price and sample data in a single JSON file under `backend/src/main/resources/blueprints/`.

---

## How it works

```mermaid
flowchart LR
  U["Web frontend<br/>Netlify"] -->|"HTTPS + JWT"| API["Spring Boot API<br/>Railway"]
  API --> DB[("PostgreSQL<br/>Flyway migrations")]
  API --> G["Google Sign-In"]
  API --> R["Razorpay"]
  API --> AI["Gemini AI"]
  API --> M["Brevo email"]
```

**Multi-tenancy.** All businesses share one database, and every business table carries a `company_id`. The JWT identifies the user and their company, a tenant context stores it for the request, and every query is filtered by it. One business can never read another's rows.

**Request path.** CORS, then JWT filter (re-checks the user in the database), then staff allow-list, then guards (billing and module checks), then controller, service, repository.

---

## Tech stack

| Area | Technology |
|---|---|
| Language and build | Java 21, Maven, Lombok |
| Framework | Spring Boot 4, Spring Web, Spring Security, Spring Data JPA |
| Database | PostgreSQL, Flyway (24 migrations) |
| Auth | Stateless JWT, BCrypt, Google ID token verification |
| Payments | Razorpay Orders and Checkout (HMAC-SHA256 verification) |
| Email | Brevo transactional API |
| AI | Google Gemini (with a fallback model) |
| Packaging and hosting | Docker, Railway (API and database), Netlify (frontend) |

---

## Security highlights

- Passwords stored as BCrypt hashes only
- Email links use random tokens stored as SHA-256 hashes, single use, with expiry (24 hours for verification, 1 hour for reset)
- Tokens issued before a password change are rejected
- Rate limits on register, forgot password and resend endpoints; login lockout after repeated failures
- Forgot and resend endpoints give the same answer whether or not the email exists
- Google sign-in on an unverified email account replaces the old password (stops account pre-hijacking)
- Payments are verified on the server from the Razorpay signature
- Secrets live only in environment variables, never in the repository

---

## Run it locally

**You need:** Java 21, PostgreSQL, and Git.

```bash
git clone https://github.com/mohdtalhak/mosaic.git
cd mosaic/backend
```

1. Create an empty PostgreSQL database (for example `mosaic`).
2. Create `backend/src/main/resources/application-local.yml`. This file is git-ignored, so keep your real values in it and never commit it:

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/mosaic
    username: CHANGE_ME
    password: CHANGE_ME

mosaic:
  jwt:
    secret: CHANGE_ME_TO_A_LONG_RANDOM_STRING
  admin:
    key: CHANGE_ME
  cors:
    allowed-origins: http://localhost:5173
  frontend:
    url: http://localhost:5173
  auth:
    password-enabled: true
    require-email-verification: false   # true when email sending is configured
  google:
    client-id: CHANGE_ME                # optional, for Google sign-in
  razorpay:
    key-id: CHANGE_ME                   # optional, test mode keys
    key-secret: CHANGE_ME
  ai:
    enabled: false                      # set true and add an API key for AI import
```

3. Start the app with the `local` profile:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=local      # macOS / Linux
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=local"  # Windows PowerShell
```

Flyway creates all tables on the first start, and the 15 templates are loaded automatically. Check it at http://localhost:8080/api/blueprints.

When email sending is switched off, verification and reset links are printed in the console so you can still test them.

---

## API at a glance

| Area | Endpoints |
|---|---|
| Templates | `GET /api/blueprints`, `POST /api/blueprints/{code}/apply` |
| Auth | `POST /api/auth/register`, `/login`, `/google`, `/verify-email`, `/resend-verification`, `/forgot-password`, `/reset-password` |
| Me | `GET /api/me` |
| Billing | `GET /api/billing/status`, `POST /api/billing/orders`, `POST /api/billing/verify` |
| AI import | `POST /api/import/ai-preview`, `/api/import/check`, `/api/import/commit` |

Send the JWT as `Authorization: Bearer <token>`. Error answers are JSON with a readable `error` or `message`.

---

## Project layout

```text
mosaic/
└── backend/
    ├── Dockerfile
    ├── pom.xml
    └── src/main/
        ├── java/com/mosaic/backend/
        │   ├── auth/         login, register, Google, email tokens, filters
        │   ├── blueprint/    templates and personalisation
        │   ├── workspace/    modules and labels
        │   ├── lead/ customer/ task/ job/ ...   CRM modules
        │   ├── workflow/     rules and alerts
        │   └── common/       tenant context, errors
        └── resources/
            ├── blueprints/   the 15 template JSON files
            └── db/migration/ Flyway SQL (V1 to V24)
```

---

## Roadmap

- [x] 15 templates, multi-tenant core, roles and staff lockdown
- [x] Email and Google sign-in, verification, password reset
- [x] Razorpay subscription flow (test mode)
- [x] AI import with preview
- [x] Live deployment on Railway and Netlify
- [ ] Custom domain
- [ ] WhatsApp click-to-chat and reminders
- [ ] Audit log and per-template dashboards
- [ ] Mobile app
- [ ] Live payments with GST invoices

---

## Team BITBUSTERS

| Role | Person |
|---|---|
| Backend, database, deployment | Mohammad Talha Danish Khan ([@mohdtalhak](https://github.com/mohdtalhak)) |
| Frontend | Bhavik |
| Documentation | Yash |

*Add the remaining teammates here.*

Built as a final-year diploma project at VES Polytechnic, Mumbai.
