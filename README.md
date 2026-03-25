# vendor-contracts — Alfresco Content Services Extension

> **This project was generated entirely by [Claude](https://claude.ai) (Anthropic), an AI assistant.**
> Every file — content model, Java behaviour, web script, Spring context, Docker Compose stack,
> and nginx configuration — was produced through a conversation with Claude Code using the
> [aiup-alfresco](https://github.com/AlfrescoLabs/aiup-alfresco) command set.
> No code was written by hand.

---

## What it does

Manages vendor contracts inside Alfresco Content Services 26.1.
Contracts are stored as `vc:vendorContract` documents with the following metadata:

| Property | Type | Notes |
|----------|------|-------|
| `vc:vendorName` | Text | Mandatory, max 255 chars |
| `vc:expiryDate` | Date | Mandatory |
| `vc:renewalFlag` | Boolean | Default `false` |
| `vc:responsibleDepartment` | Text (LIST) | Mandatory — IT, Finance, Legal, HR, Operations, Procurement, Marketing, Engineering |
| `vc:contractValue` | Double | Optional, min 0 |
| `vc:contractStatus` | Text (LIST) | Auto-derived — ACTIVE / EXPIRED / RENEWED / PENDING |
| `vc:notes` | Multi-lingual text | Optional |

### Business rules (enforced in-transaction)

- **Mandatory field validation** — uploading or updating a contract without vendor name, expiry date, or department rolls back the transaction immediately.
- **Automatic status derivation** — `contractStatus` is set to `EXPIRED`, `RENEWED`, or `ACTIVE` on every save based on `expiryDate` and `renewalFlag`; it cannot be set manually.

### REST API

```
GET /alfresco/s/vc/contracts/expiring?days=30&department=IT
```

Returns a JSON array of contracts expiring within the next N days (default 30), optionally filtered by department.

---

## How it was built

The project was generated step-by-step using the **aiup-alfresco** AI-assisted development process:

| Command | What was generated |
|---------|--------------------|
| `/requirements` | `REQUIREMENTS.md` — architecture decision, user stories, acceptance criteria, content model spec, API spec, behaviour spec, traceability matrix |
| `/scaffold` | `pom.xml`, `module.properties`, `module-context.xml`, `bootstrap-context.xml` |
| `/content-model` | `vendor-contracts-model.xml` — type, 7 properties, 4 constraints |
| `/behaviours` | `VendorContractsModel.java`, `VendorContractBehaviour.java`, `service-context.xml` |
| `/web-scripts` | `ExpiringContractsWebScript.java`, `expiring.get.desc.xml`, `expiring.get.json.ftl`, `webscript-context.xml` |
| `/docker-compose` | `compose.yaml` (ACS 26.1 full stack), `config/nginx.conf` |

---

## Prerequisites

| Tool | Version |
|------|---------|
| Java | 17+ |
| Maven | 3.9+ |
| Docker Desktop | 4.x+ (with Compose v2) |

---

## Build and run

```bash
# 1. Build the extension JAR
mvn package -DskipTests

# 2. Start the full ACS stack
docker compose up -d

# 3. Wait for all services to be healthy (~2-3 minutes on first pull)
docker compose ps
```

Once all 7 services show `(healthy)`:

| URL | Credentials |
|-----|-------------|
| `http://localhost/alfresco` | admin / admin |
| `http://localhost/share` | admin / admin |
| `http://localhost:8161` (ActiveMQ console) | admin / admin |

### Reload after a code change

```bash
mvn package -DskipTests && docker compose restart alfresco
```

---

## Project structure

```
vendor-contracts/
├── pom.xml                                          # Maven build (alfresco-sdk-aggregator 4.15.0)
├── compose.yaml                                     # Docker Compose stack (ACS 26.1)
├── config/
│   └── nginx.conf                                   # Reverse proxy — /alfresco and /share
├── REQUIREMENTS.md                                  # Full requirements and traceability matrix
└── src/main/
    ├── java/org/alfresco/vendorcontracts/
    │   ├── VendorContractsModel.java                # QName constants
    │   ├── behaviour/
    │   │   └── VendorContractBehaviour.java         # BEH-01 validation + BEH-02 status derivation
    │   └── webscript/
    │       └── ExpiringContractsWebScript.java      # GET /vc/contracts/expiring
    └── resources/alfresco/
        ├── extension/templates/webscripts/vc/contracts/
        │   ├── expiring.get.desc.xml                # Web Script descriptor
        │   └── expiring.get.json.ftl                # JSON response template
        └── module/vendor-contracts/
            ├── module.properties                    # Module identity
            ├── module-context.xml                   # Spring entry point (imports sub-contexts)
            ├── model/
            │   └── vendor-contracts-model.xml       # Content model
            └── context/
                ├── bootstrap-context.xml            # Dictionary bootstrap
                ├── service-context.xml              # Behaviour beans
                └── webscript-context.xml            # Web Script beans
```

---

## Docker stack

| Service | Image | Role |
|---------|-------|------|
| `alfresco` | `alfresco/alfresco-content-repository-community:26.1.0` | ACS repository |
| `postgres` | `postgres:17.9` | Repository database |
| `activemq` | `alfresco/alfresco-activemq:6.2.1-jre17-rockylinux8` | Message broker |
| `transform-core-aio` | `alfresco/alfresco-transform-core-aio:5.4.0` | Document transforms |
| `solr6` | `alfresco/alfresco-search-services:2.0.18` | Full-text search |
| `share` | `alfresco/alfresco-share:26.1.0` | Share UI |
| `proxy` | `nginx:stable-alpine` | Reverse proxy |

---

## Generation statement

```
This repository was produced in its entirety by Claude (claude-sonnet-4-6, Anthropic).
The conversation that generated it used the aiup-alfresco command set:
/requirements → /scaffold → /content-model → /behaviours → /web-scripts → /docker-compose

No source file was written, edited, or reviewed by a human developer before publication.
The Docker Compose stack was validated by running it locally; all 7 services reached
healthy status. The image tags in compose.yaml were corrected by the human operator
after generation (26.1 → 26.1.0, 6.2.1 → 6.2.1-jre17-rockylinux8, 5.1.2 → 5.4.0).
```

---

## License

MIT License — see [LICENSE](LICENSE).
