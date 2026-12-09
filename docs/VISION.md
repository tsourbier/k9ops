# K9Ops — Product Vision

**Operations under control. Observe. Protect. Maintain.**

_Know what you operate. Understand how it connects. See what needs attention. Act with confidence._

**Version 1.2** — consolidated from 0.4 and 0.5; explanatory depth split into [CONCEPTS.md](CONCEPTS.md).

## Document authority

This document binds scope; it is not the normative reference for behaviour.

- [constitution.md](../.specify/memory/constitution.md) prevails over every other project document.
- [DOMAIN-MODEL.md](DOMAIN-MODEL.md) owns vocabulary and conceptual structure.
- [DATA-MODEL.md](DATA-MODEL.md) owns tables, identifiers, enums and persistence rules.
- `specs/` owns the behaviour of an individual feature.
- [CONCEPTS.md](CONCEPTS.md) holds the definitions behind §3 and the full statement of each objective in §4. It explains; it does not extend scope.

Concepts are named in the domain model's terms and defer to it. `MUST`/`MUST NOT` appear only in scope boundaries and non-goals; directional statements use `SHOULD`/`MAY`. Identifiers such as `M-01`, `OUT-01` and `SC-01` exist to be cited by specifications, plans and tasks; their wording is stable and must not be renumbered.

## 1. What is K9Ops?

K9Ops is an open-source, self-hosted **infrastructure operations and intelligence platform**: a unified operational view of the components needed to run an application, product or service — a **Herd** in K9Ops terminology — their relationships, their current condition and what requires attention.

It does not replace specialised monitoring, security or infrastructure management tools; it connects their information through a shared model of resources, relationships, dependencies and operational responsibilities, leaving metrics, dashboards and logs with the platforms built for them (§9).

Its value is that context. A server can be healthy while the application depending on it is unavailable; a cluster can be operational while a critical dependency is failing; a container can be running while using a vulnerable image. A resource may be a physical component, a software service, an external API, a certificate or a service quota; K9Ops imposes no arbitrary limit on what can be represented or assessed.

It answers: what do I operate; how is it connected; what depends on what; what is outdated, vulnerable, misconfigured or near a limit; what needs attention now; what is the impact; and what can be done safely.

## 2. The problem

Modern systems depend on resources far beyond traditional infrastructure boundaries: servers and virtual machines, containers and clusters, databases and brokers, network and DNS, certificates and licences, third-party APIs and SaaS services, quotas, rate limits and AI token budgets.

These are administered through separate tools, or not monitored at all, so operators must combine information from many sources. Their failure modes differ in nature — hardware degradation, a full disk, an expiring certificate, an exhausted quota, a failing third party — and can threaten the same application, which may be working correctly while one of them already is not. Finding the failing resource is only part of the problem: operators must determine the impact, choose a response, execute it safely and verify the outcome.

## 3. Core concepts

Seven concepts shape the product: **Herd**, **Resource**, **Relationship**, **ownership / dependency / observability / management authority**, **Observation / Check / Check execution / Check result**, **health assessment**, and **Finding / Notification**.

Definitions are in [CONCEPTS.md](CONCEPTS.md) Part II and, normatively, in [DOMAIN-MODEL.md](DOMAIN-MODEL.md) from §3. Three points hold throughout: observing a Resource never implies authority to change it; a Check result (`Passed`, `Warning`, `Failed`, `Unknown`) is not a health state (`Healthy`, `Degraded`, `Critical`, `Unreachable`, `Unknown`), and missing or stale information is never silently healthy; and criticality is per Herd membership, not Finding severity.

## 4. Product objectives

Eight complementary capabilities, each stated in full in [CONCEPTS.md](CONCEPTS.md) Part III. Their binding commitments:

| Objective | Binding commitment |
|---|---|
| 4.1 Inventory and topology | Extensible inventory of Resources and Relationships, manual and discovery-populated. Discovery complements inventory and never grants Herd membership or management authority by itself. An interactive topology is a primary interface, not a secondary report. |
| 4.2 Operational checks | Independently defined, reusable, and Resource-scoped in the first release. Definition, execution and result stay distinct (`DATA-MODEL.md` §3.12); definition versioning must be specified in the data model before a feature relies on it. Custom mechanisms are bounded by explicit execution constraints and never receive privileged access implicitly. |
| 4.3 External observability | Reference-only in the MVP: nothing is queried, proxied, embedded or polled, and an unreachable dashboard never affects health. |
| 4.4 Notifications | A global inbox plus Herd and Resource views with per-user read state. Absent from the read-only MVP (`OUT-01`); until then conditions surface through health, Findings and Check results. |
| 4.5 Security and lifecycle intelligence | Integrates established inspection and scanning tools rather than reimplementing them. The MVP gate below is normative. |
| 4.6 Management and maintenance | Outside the read-only MVP; a later phase. Then: dependency- and criticality-aware, protected by permissions, policies, approvals and audit, with no autonomous production changes by default. |
| 4.7 Self-observation | K9Ops monitors its own deployment as a system-managed Herd modelled with the same Resource model; external monitoring and recovery must remain possible when the installation itself is unavailable. |
| 4.8 AI-assisted operations | The AI stays outside the trust boundary: K9Ops calls no AI provider, holds no credentials for one and sends it no operational data. Imported documents are untrusted input. Generating Check implementations that K9Ops executes is deferred (`OUT-09`). |

### The MVP gate: consume, do not inspect

**In the read-only MVP, K9Ops does not inspect Resources itself for security or lifecycle purposes.**

It uses the output of tools that already exist. The Software Bill of Materials is the primary mechanism: an operator associates an SBOM with a Resource, and K9Ops evaluates the components it declares against vulnerability information and produces Findings. Because an SBOM is a standard, tool-independent description of software components, any scanner or build pipeline can produce one.

K9Ops records the SBOM's provenance and the time it was produced, so Findings are read against a known snapshot and a stale SBOM is visible as such rather than silently treated as current.

K9Ops may perform lightweight, read-only remote queries to establish basic Resource identity, availability, configuration and operational state. Those are inventory and health observations, not security analysis. Findings carry a severity and relate to the affected Resource (`DOMAIN-MODEL.md` §11.1).

## 5. Target users

Independent and small-team system administrators, infrastructure, DevOps and DevSecOps engineers, and developers who operate their own production environments.

K9Ops must stay useful to a single operator managing a few servers while its architecture evolves towards multi-user environments, and running it must not require a dedicated operations team. Roles and permissions are in `DOMAIN-MODEL.md` §7.3.

## 6. Product principles

These rules hold across every capability.

- **Open source first.** Apache License 2.0; core function needs no proprietary service or paid subscription.
- **Self-hosted.** Runs in infrastructure its operators control.
- **Technology and resource agnostic.** No imposed technology, resource category or deployment model (§3).
- **Agentless by default.** SSH and Ansible first; agents only when a concrete requirement justifies them.
- **Security by design.** Least privilege, secrets management and auditability are architectural; secrets never reach plain configuration, logs or audit records (Constitution II, IV, V prevail).
- **Human-controlled operations.** Read-only by default; state changes need explicit authorisation, allowlisted targets and commands, and an immutable audit record (Constitution III, §4).
- **Extensible architecture.** New Resource types, Check mechanisms and integrations must not require redesigning the domain model.
- **Integration over duplication.** Metrics, logs, tracing, dashboards, backup and scanning stay with the platforms built for them (§9).
- **Configurable, not prescriptive.** Users decide what matters; K9Ops supplies building blocks, integrations and defaults.
- **AI as an assistant, not a dependency.** Monitoring, assessment and security controls stay deterministic and functional without an AI provider; credentials are never exposed to AI providers; AI output never bypasses permissions, policies or approvals (§4).
- **Operational simplicity.** One proficient operator must remain able to run it; new complexity must justify itself.
- **Transparent assessment.** Operators can see why an assessment was made, with coverage and information quality alongside it.
- **Distributed and resilient operation.** No assumption of central reachability; partial connectivity is tolerated, so one unavailable component does not prevent observing unrelated infrastructure.

## 7. Initial scope — MVP

The first usable version should demonstrate the complete basic workflow of describing and observing heterogeneous Resources. It **MUST NOT** perform state-changing maintenance on managed infrastructure (§7.5).

The MVP should favour a small number of well-integrated capabilities over a large collection of incomplete integrations.

The identifiers below (`M-01`, `OUT-01`, `SC-01`) are the stable handles that specifications should cite.

### 7.1 Foundation — M-01 to M-06

The MVP should allow an administrator to:

- **M-01** — Install and configure a K9Ops instance.
- **M-02** — Authenticate and manage multiple users with distinct permissions.
- **M-03** — Create and manage Herds.
- **M-04** — Register infrastructure and other supported operational Resources.
- **M-05** — Define Relationships between Resources and Herds.
- **M-06** — Maintain canonical Resource identities and avoid duplication.

### 7.2 Operational observation — M-07 to M-12

The MVP should allow an administrator to:

- **M-07** — Register a remote Debian server using SSH.
- **M-08** — Collect basic infrastructure health and availability information.
- **M-09** — Inspect installed software and available operating-system updates.
- **M-10** — Define and execute configurable Checks using the initial supported mechanisms.
- **M-11** — Inspect Check executions, normalised results and relevant history.
- **M-12** — Produce basic Resource and Herd health assessments.

The initial integration should demonstrate the complete observation-to-assessment workflow, rather than simply collect isolated server information.

### 7.3 Operational context — M-13 to M-16

The MVP should allow an administrator to:

- **M-13** — Visualise Resources and their Relationships through an interactive topology.
- **M-14** — Navigate between Herds, Resources and their dependencies.
- **M-15** — Associate external observability dashboards with Herds and Resources, using manually configured links.
- **M-16** — Identify Resources requiring attention and understand their operational context.

### 7.4 Initial intelligence and extensibility — M-17 to M-20

The MVP should progressively support:

- **M-17** — Recording security and lifecycle Findings associated with Resources.
- **M-18** — Associating SBOMs with Resources and performing initial vulnerability evaluation.
- **M-19** — Using reusable prompt templates to draft an inventory of Herds, Resources and Relationships with an external or local AI assistant, and importing the resulting document after validation and review.
- **M-20** — Monitoring the infrastructure running K9Ops itself.

M-19 is included because the operator's assistant does the generating; K9Ops only validates and imports a document, so no code executes on managed hosts. Check-generation templates are deferred (`OUT-09`).

### 7.5 Explicit MVP boundaries

The initial release is intentionally read-only with respect to managed infrastructure. K9Ops may perform read-only queries and execute authorised observation Checks, but it **MUST NOT** modify the configuration or state of managed infrastructure.

The MVP does not require:

- **OUT-01** — A full notification and incident-management system.
- **OUT-02** — Automated maintenance or remediation.
- **OUT-03** — Autonomous production operations.
- **OUT-04** — Advanced dependency impact analysis.
- **OUT-05** — Comprehensive automatic discovery.
- **OUT-06** — Direct AI provider integration.
- **OUT-07** — Advanced vulnerability prioritisation.
- **OUT-08** — Complex distributed deployment orchestration.
- **OUT-09** — AI-assisted generation of Check implementations that K9Ops executes on managed hosts.

The model must not prevent adding Resource types or Check mechanisms in later phases; deliberate maintenance operations require a later specification and phase.

### 7.6 MVP success criteria

- **SC-01** — An operator can represent an application and its heterogeneous infrastructure within a Herd.
- **SC-02** — A Resource can be shared by multiple Herds without duplicating its identity.
- **SC-03** — Relationships provide meaningful operational context.
- **SC-04** — A remote Resource can be observed through a supported integration.
- **SC-05** — Configurable Checks produce consistent and interpretable results.
- **SC-06** — Missing, stale and failed observations are distinguishable from healthy conditions.
- **SC-07** — Resource and Herd assessments reflect available operational context.
- **SC-08** — An operator can navigate from a Herd to the Resources and dependencies that affect it.
- **SC-09** — The platform remains usable without any AI provider or specialised external observability platform.

## 8. Long-term direction

K9Ops should evolve into an infrastructure operations and intelligence platform: understanding not only whether systems are healthy, but why, what is at risk, what should be updated and what an action might cost — bringing together failure points as different as hardware degradation, vulnerabilities, expiring certificates, exhausted quotas and provider limitations. AI should help operators make sense of that complexity while deterministic Checks, explicit policies and human-controlled operations remain the foundation of trust.

Most of what this implies is argued in §4. Stated nowhere else: broader Resource and integration ecosystems, dependency-aware incident analysis, and contextual assistance across heterogeneous Resources and external systems.

1. **Know:** represent Resources, Relationships and operational responsibilities.
2. **Observe:** collect information and evaluate operational conditions.
3. **Understand:** assess health, identify Findings and determine dependency impact.
4. **Act:** notify operators, plan maintenance and perform controlled operations.
5. **Improve:** use operational knowledge and optional AI assistance to improve decisions.

Each stage builds on the previous: advanced automation depends on a trustworthy inventory, meaningful observations and reliable assessments.

## 9. What K9Ops is not

K9Ops is not intended to replace every specialised infrastructure tool.

It is not:

- A general-purpose cloud provider.
- A replacement for Kubernetes.
- A replacement for Prometheus or other metrics and time-series platforms.
- A replacement for Grafana or other dashboard and visualisation platforms.
- A replacement for OpenSearch or other log storage and analysis platforms.
- A configuration-management system competing with Ansible.
- A vulnerability scanning engine replacing specialised security tools.
- A proprietary backup engine.
- An autonomous system with unrestricted access to production infrastructure.
- A mandatory centralised SaaS platform.
- An AI-dependent platform that stops functioning when an AI provider is unavailable.

Instead, K9Ops provides the coherent operational context that connects these technologies and makes their combined state understandable — value that lies not in the depth of any single observation but in the connections between all of them.

## 10. The guiding principle

Every capability described above is a stage on the ladder in §8; anything that does not serve that progression is out of scope.

**Know what you operate. Understand how it connects. See what needs attention. Act with confidence.**
