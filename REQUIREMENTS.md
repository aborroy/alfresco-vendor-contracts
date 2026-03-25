# Requirements: vendor-contracts

## 1. Overview

- **Extension name**: `vendor-contracts`
- **Business purpose**: Manage vendor contracts with mandatory expiry tracking, automatic status derivation, and department ownership so that the contract register is always accurate and actionable.
- **Target ACS version**: 26.1

---

## 2. Project Architecture

Architecture: **Platform JAR only** — synchronous behaviours enforce data integrity within the same ACS transaction; a custom Web Script exposes contract queries.

| Project | Type | SDK | Root path | Purpose |
|---------|------|-----|-----------|---------|
| `vendor-contracts` | Platform JAR | alfresco-sdk-aggregator 4.15.0 | `.` | Content model, synchronous behaviours, Web Script |

---

## 3. User Stories

**US-01** — Upload and tag a contract
As a procurement manager, I want to upload a contract document tagged with vendor name, expiry date, and responsible department, so that contracts are consistently categorised in the repository.

**US-02** — Mandatory field enforcement
As a system, I want to reject any upload or update that omits vendor name, expiry date, or responsible department, so that the contract register remains complete and auditable.

**US-03** — Automatic status derivation
As a system, I want to automatically set `contractStatus` to `EXPIRED`, `RENEWED`, or `ACTIVE` based on `expiryDate` and `renewalFlag` whenever a contract is created or updated, so that status always reflects reality without manual intervention.

**US-04** — Query expiring contracts via REST
As a dashboard developer, I want to call `GET /vc/contracts/expiring?days=30` to retrieve contracts expiring within N days, so that renewal reminders and reports can be automated.

**US-05** — Filter expiring contracts by department
As a department head, I want to filter the expiring contracts list by `department`, so that I only see contracts relevant to my team.

---

## 4. Acceptance Criteria

**US-01**
- Given a `vc:vendorContract` node with `vc:vendorName`, `vc:expiryDate`, and `vc:responsibleDepartment` all provided, when the node is created or updated, then it is persisted without error.

**US-02**
- Given a `vc:vendorContract` node, when `vc:vendorName` is null or blank, then the transaction is rolled back with a validation error message.
- Given a `vc:vendorContract` node, when `vc:expiryDate` is null, then the transaction is rolled back with a validation error message.
- Given a `vc:vendorContract` node, when `vc:responsibleDepartment` is null or blank, then the transaction is rolled back with a validation error message.

**US-03**
- Given `vc:expiryDate` is before today and `vc:renewalFlag` is `false`, when the node is saved, then `vc:contractStatus` is set to `EXPIRED`.
- Given `vc:renewalFlag` is `true`, when the node is saved, then `vc:contractStatus` is set to `RENEWED` (regardless of expiry date).
- Given `vc:expiryDate` is today or later and `vc:renewalFlag` is `false`, when the node is saved, then `vc:contractStatus` is set to `ACTIVE`.

**US-04**
- Given contracts exist in the repository, when `GET /alfresco/s/vc/contracts/expiring?days=30` is called with valid credentials, then all `vc:vendorContract` nodes whose `vc:expiryDate` falls within the next 30 days are returned as a JSON array.
- Given `days` is omitted, when the endpoint is called, then it defaults to 30 days.

**US-05**
- Given `?department=IT` is appended to the URL, when `GET /alfresco/s/vc/contracts/expiring` is called, then only contracts with `vc:responsibleDepartment` equal to `IT` are returned.
- Given `?department=` is omitted, when the endpoint is called, then contracts from all departments are returned.

---

## 5. Content Model Requirements
*(Platform JAR — vendor-contracts)*

**Type**: `vc:vendorContract`
- Parent type: `cm:content`
- Namespace prefix: `vc`
- Namespace URI: `http://www.example.com/model/vendorcontracts/1.0`

### Properties

| Property | Data type | Mandatory | Default | Constraint |
|----------|-----------|-----------|---------|------------|
| `vc:vendorName` | `d:text` | Yes | — | `vendorNameLength` (max 255 chars) |
| `vc:expiryDate` | `d:date` | Yes | — | — |
| `vc:renewalFlag` | `d:boolean` | No | `false` | — |
| `vc:responsibleDepartment` | `d:text` | Yes | — | `departmentOptions` (LIST) |
| `vc:contractValue` | `d:double` | No | — | `contractValueRange` (min 0) |
| `vc:contractStatus` | `d:text` | No | `ACTIVE` | `contractStatusOptions` (LIST) |
| `vc:notes` | `d:mltext` | No | — | — |

### Constraints

| Constraint ID | Type | Values |
|---------------|------|--------|
| `contractStatusOptions` | LIST | `ACTIVE`, `EXPIRED`, `RENEWED`, `PENDING` |
| `departmentOptions` | LIST | `IT`, `Finance`, `Legal`, `HR`, `Operations`, `Procurement`, `Marketing`, `Engineering` |
| `vendorNameLength` | LENGTH | max 255 |
| `contractValueRange` | MINMAX | min 0 |

---

## 6. API Requirements
*(Platform JAR — vendor-contracts)*

**WS-01** — Query expiring contracts

| Attribute | Value |
|-----------|-------|
| Method | `GET` |
| URL pattern | `/alfresco/s/vc/contracts/expiring` |
| Authentication | Any authenticated Alfresco user |
| Query param `days` | Integer; number of days ahead to look; default `30` |
| Query param `department` | String; optional filter on `vc:responsibleDepartment` |
| Response | `200 OK`, `application/json` — JSON array of objects, each containing `nodeRef`, `name`, and all `vc:*` properties |
| Error | `400 Bad Request` if `days` is not a positive integer |

---

## 7. Behaviour Requirements
*(Platform JAR — vendor-contracts)*

**BEH-01** — Mandatory field validation
- Policies: `NodeServicePolicies.OnCreateNodePolicy`, `NodeServicePolicies.OnUpdatePropertiesPolicy`
- Applies to: nodes of type `vc:vendorContract`
- Action: Assert that `vc:vendorName`, `vc:expiryDate`, and `vc:responsibleDepartment` are non-null and non-blank. If any is missing, throw `AlfrescoRuntimeException` to force transaction rollback.
- Must run **before** BEH-02 (register with lower order).

**BEH-02** — Automatic contract status derivation
- Policies: `NodeServicePolicies.OnCreateNodePolicy`, `NodeServicePolicies.OnUpdatePropertiesPolicy`
- Applies to: nodes of type `vc:vendorContract`
- Action: Read `vc:expiryDate` and `vc:renewalFlag`; compute and set `vc:contractStatus` according to the rules in US-03. Uses `NodeService.setProperty` within the same transaction.
- Must run **after** BEH-01 (register with higher order).

---

## 8. Deployment Requirements

Docker Compose services required for local development and integration testing:

| Service | Image | Purpose |
|---------|-------|---------|
| `alfresco` | `alfresco/alfresco-content-repository-community:26.1` | ACS repository (hosts the Platform JAR) |
| `postgres` | `postgres:15.6` | Repository database |
| `solr6` | `alfresco/alfresco-search-services:2.0.x` | Full-text search index |
| `activemq` | `alfresco/alfresco-activemq:6.2.1` | Messaging (required by ACS even for Platform JAR) |
| `share` | `alfresco/alfresco-share:26.1` | Alfresco Share UI |
| `proxy` | `nginx` | Reverse proxy (ports 80/443) |

All services must define `healthcheck` blocks and use `depends_on: condition: service_healthy`.

---

## 9. Traceability Matrix

| Req ID | Project | User Story | Content Model | API | Behaviour | Test |
|--------|---------|------------|---------------|-----|-----------|------|
| REQ-01 | vendor-contracts | US-01 | `vc:vendorContract` type | — | — | |
| REQ-02 | vendor-contracts | US-02 | `vc:vendorName`, `vc:expiryDate`, `vc:responsibleDepartment` (mandatory) | — | BEH-01 | |
| REQ-03 | vendor-contracts | US-03 | `vc:contractStatus`, `vc:expiryDate`, `vc:renewalFlag` | — | BEH-02 | |
| REQ-04 | vendor-contracts | US-04 | `vc:expiryDate` | WS-01 | — | |
| REQ-05 | vendor-contracts | US-05 | `vc:responsibleDepartment` | WS-01 | — | |
