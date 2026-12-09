# K9Ops — Concepts and Rationale

_Companion to [VISION.md](VISION.md) — the reasoning and definitions behind the vision, not a second source of scope._

**Version 1.0** — split out of `VISION.md` during the 1.2 revision.

## How to use this document

[VISION.md](VISION.md) states what K9Ops is for and what it deliberately is not. Its `M-01`–`M-20`, `OUT-01`–`OUT-09` and `SC-01`–`SC-09` identifiers and its `MUST NOT` boundaries are binding on specifications. This file holds the material behind those statements: what each concept means, why the product is shaped as it is, and what each objective commits to in detail. [VISION.md](VISION.md) §3 names the seven core concepts and §4 lists each objective's binding commitment in one row; Parts II and III here give the full definitions and statements.

Read it when implementing a capability, when a term's meaning is unclear, or when a specification must justify a design choice.

**Authority.** [constitution.md](../.specify/memory/constitution.md) prevails over both files. [DOMAIN-MODEL.md](DOMAIN-MODEL.md) owns normative vocabulary; where this file paraphrases a domain concept, the domain model wins. Nothing here may be read as weakening a `MUST` or `MUST NOT` in [VISION.md](VISION.md), and the §4.5 MVP gate is stated there rather than here.

## Part I — Operational context

### 1.1 K9Ops as an operational context layer

**K9Ops complements specialised infrastructure and observability platforms; it does not replace them.**

Prometheus and compatible systems remain responsible for metrics collection and time-series storage, Grafana for dashboard creation and detailed telemetry visualisation, and OpenSearch and similar systems for log storage and analysis.

K9Ops integrates with these systems and correlates their information with its own resource model. It may query them, reference their data and link to their interfaces, but it does not take ownership of their specialised responsibilities.

Its distinctive value is the operational context connecting otherwise separate information sources.

A server can be healthy while the application depending on it is unavailable. A Kubernetes cluster can be operational while a critical external dependency is failing. A container can be running while using a vulnerable or outdated image.

K9Ops provides the context needed to understand these situations, identify affected operational scopes and determine what deserves attention.

The full list of systems K9Ops does not replace is in [VISION.md](VISION.md) §9.

### 2. The problem

Modern IT systems are heterogeneous and increasingly depend on resources that extend well beyond the traditional boundaries of infrastructure.

An application may depend on bare-metal servers and virtual machines, containers and Kubernetes clusters, databases and message brokers, network infrastructure and DNS, TLS certificates and software licences, third-party APIs and SaaS services, and service quotas, API rate limits and AI provider token budgets.

These components and dependencies are frequently monitored and administered through separate tools, or are not monitored at all, so operators must combine information from multiple sources to understand their systems, identify problems and perform maintenance.

The failure modes are very different in nature: a physical hardware failure, a full disk, an expiring certificate, an exhausted API quota and a failing third-party service can all threaten the same application, which may be functioning correctly while one of them is already failing.

Identifying an outdated or failing resource is only part of the problem. Operators must also determine its impact, identify an appropriate response, execute it safely where possible and verify the outcome.

K9Ops aims to bridge this gap by connecting infrastructure knowledge, configurable operational checks, security and lifecycle information, and controlled resource management, while leaving specialised telemetry collection and analysis to the systems that already do it well.

## Part II — Core concepts

The concepts in this part are defined here because they shape the product. Their normative definitions — identity rules, relationship types, capability vocabulary, state machines and result vocabularies — are in [DOMAIN-MODEL.md](DOMAIN-MODEL.md) from §3 onwards.

### 3.1 Herds

**Herd** is the term K9Ops uses for the primary unit of operational scope: a logical grouping representing an application, project, product, service or infrastructure environment.

It is a deliberate metaphor. A herd is a group of animals kept and cared for together, and K9Ops treats the resources an operator is responsible for the same way — as a group whose collective condition matters, not as isolated assets. The name carries the same idea: "K9" is a phonetic shorthand for *canine*, and a working dog watches over a herd. It also echoes the Kubernetes naming convention (`k8s`), though K9Ops is not Kubernetes-specific and treats such environments as one kind of resource among many.

Typical Herds are an application and all the resources it relies on, a production environment, a development platform or a Kubernetes-based application ecosystem.

A Herd provides the context within which resources, dependencies, health, security findings and maintenance activities can be understood. It does not necessarily own or control all the resources it depends on: it may rely on shared infrastructure, externally managed services or third-party providers while still needing to assess their availability and operational health.

A single Herd may span several Environments, such as `testing`, `staging` and `production`, without duplicating its identity or the resources it shares. Environments provide operational context — deployment scope, reachability posture and change-control boundaries — and are not separate Herds.

A Resource may participate in multiple Herds. Its identity remains canonical, while each Herd maintains its own operational relationships and dependency context: a shared database can be a single Resource on which several Herds depend, with a common condition but a different operational impact in each. Resource membership must not be confused with ownership.

### 3.2 Resources

A Resource represents any identifiable entity whose condition, availability, configuration, lifecycle or behaviour matters to the operational health of a Herd.

This definition is deliberately broad, and K9Ops must not restrict Resources to predefined infrastructure categories or technologies. Illustrative examples include:

- **Physical and virtual:** servers, processors, disks, power supplies, network interfaces, routers, storage systems, virtual machines, hypervisors, container hosts, containers, Kubernetes clusters, namespaces, nodes and pods.
- **Software:** operating systems, installed packages, applications, processes, microservices, APIs, databases and message brokers.
- **Network and connectivity:** domains, DNS zones, endpoints, network routes and external connectivity.
- **Security and lifecycle:** TLS certificates, credentials, signing keys, software licences and other time-limited or security-sensitive assets.
- **External services:** SaaS subscriptions, third-party APIs, cloud services, provider accounts and externally managed infrastructure.
- **Operational and service-related:** API quotas, rate limits, storage allocations, backup policies, AI model endpoints and token budgets.
- **Conceptual:** logical services or components that may represent a system before its implementation is fully known.

These examples are illustrative, not exhaustive. A token budget is a Resource when exhausting it would prevent an application from using an AI service, and a certificate is a Resource because its expiration can interrupt secure communication. The relevant question is not whether something looks like traditional infrastructure, but whether it has an operational identity or condition worth observing, assessing, relating to other resources or managing. The Resource model must therefore remain extensible and technology-independent.

Each real-world Resource should have a canonical identity within K9Ops, avoiding duplication when it is shared by several applications or Herds.

Resources may have different capabilities depending on their nature, accessibility and management authority. A Resource is not required to support every K9Ops capability, capabilities are assessed per resource instance rather than per resource type, and the authoritative capability vocabulary is `DOMAIN-MODEL.md` §7.1. A TLS certificate may be observable and checkable but not manageable in the same sense as a server.

Resources may be described manually, discovered automatically and progressively enriched through integrations. K9Ops should provide ready-made support for common resource types while allowing less common or entirely specific resources to be represented and assessed through extensible definitions and integrations.

### 3.3 Relationships

Infrastructure and operational systems are not simply hierarchies. Resources interact, contain one another, depend on one another and provide services to one another, and K9Ops models these relationships explicitly: a cluster contains nodes, a node runs pods, a server hosts containers, a microservice communicates with another service, an application depends on a database, a Herd relies on an external DNS provider.

Relationships must distinguish between structural containment, deployment, dependency, communication and other operational associations. They may carry attributes describing their nature, direction, Environment, criticality or other relevant operational properties, and they may be logical rather than physical or technical.

A relationship is an independent piece of operational context, not merely a visual connection between two resources. The same Resource may participate in different relationships across multiple Herds, because the impact of a resource condition depends not only on the resource itself but also on how other resources rely on it.

### 3.4 Ownership, dependency, observability and management authority

These are independent concepts. A resource can be owned by one infrastructure team, used by several applications and monitored for the benefit of multiple Herds; an external DNS provider may be critical to an application without being owned or administered by that application.

K9Ops must distinguish:

- **Ownership:** who is administratively responsible for a resource.
- **Dependency:** which resources or Herds rely on it.
- **Observability:** what information can be collected and for which operational purpose.
- **Management authority:** which users or systems are authorised to perform operations on it.

A resource can therefore be monitored without being managed by K9Ops, and the ability to observe a resource never implies the authority to change it. These distinctions must remain explicit throughout the domain model and operational workflows.

### 3.5 Operational observations and checks

An Observation is information collected about a Resource or one of its operational characteristics, originating from remote queries, external monitoring platforms, integrations, discovery mechanisms or other sources — CPU utilisation, available disk space, installed software versions, certificate expiration dates, available service quota, database replication state. An Observation is not necessarily an assessment: it represents information that can be used to evaluate a condition.

A Check defines an evaluation of an operational condition: what should be evaluated, how the evaluation is performed and how its result is interpreted.

A Check execution is an individual attempt to evaluate a Check, and the three must remain distinct — a Check defines the evaluation, an execution records an attempt to perform it, and a result describes the outcome of that attempt.

A Check execution produces a result with one of four normalised statuses: `Passed`, `Warning`, `Failed` or `Unknown` (`DOMAIN-MODEL.md` §8.5). These are result statuses, not health states. `Healthy`, `Degraded`, `Critical`, `Unreachable` and `Unknown` are assessment states (`DOMAIN-MODEL.md` §8.7).

An execution failure does not necessarily mean that the Resource itself is unhealthy: an SSH connection failure may prevent K9Ops from evaluating a server without establishing that the server is unavailable. Check results must therefore distinguish between the condition being evaluated and the ability to evaluate it.

Checks can be associated with Resources and, in subsequent phases, Relationships, Environments and Herds.

### 3.6 Operational health assessment

K9Ops should provide a coherent view of operational health at three levels:

- **Resource health:** is an individual component functioning or within its relevant operational limits?
- **Dependency health:** can a consumer successfully use a dependency?
- **Herd health:** is the application ecosystem operational?

Health is an assessment, not an intrinsic property of a Resource. It is derived from configured checks, available observations, dependency relationships and operational context, and a Check result is one input to that assessment rather than the assessment itself.

Herd health should take dependencies and operational relevance into account rather than simply aggregating the status of its servers: a critical database dependency and an unimportant development server should not have equal influence on the overall assessment.

K9Ops should support criticality per Herd membership, so that the same Resource can matter a great deal in one Herd and hardly at all in another. Criticality determines how a Resource's condition contributes to Environment and Herd assessments; it does not change the Resource's own health, and it is not the same thing as the severity of a Finding (`DOMAIN-MODEL.md` §3.5, §11.1).

The assessment must also account for the quality and coverage of available information. Missing information must not be silently interpreted as healthy; stale information must be distinguishable from current information; a failed Check execution must not automatically imply a failed Resource; incomplete assessment coverage must remain visible; and a dependency failure may affect a Herd even when its own Resources appear healthy.

Operational health must remain distinct from security and maintenance status. A Resource may be operationally healthy while exposed to a critical vulnerability, or degraded while fully patched, and K9Ops must present these dimensions separately rather than collapsing them into a single status.

### 3.7 Findings and notifications

A Finding represents an identified condition or issue that deserves attention, originating from Check results, security analysis, lifecycle information, external systems or other operational assessments — a disk approaching exhaustion, an outdated software component, a known vulnerability, an expiring certificate, an exhausted service quota, a misconfigured service.

Findings should be associated with the most relevant Resource, Relationship, Herd or Environment whenever that association is known.

A Finding is distinct from a Notification, which is a human-readable operational communication informing someone about an event, condition or Finding. A Finding can exist without generating a Notification, and several Notifications may relate to the same underlying Finding; repeated reports of the same condition should progressively be deduplicated and correlated rather than overwhelming operators.

Incident management may eventually build upon Findings and Notifications, but K9Ops does not initially aim to become a full incident-management platform.

## Part III — Product objectives

K9Ops aims to provide eight complementary capabilities. Each objective below states the full commitment; [VISION.md](VISION.md) §4 states the short form that specifications are held to.

K9Ops aims to provide eight complementary capabilities.

### 4.1 Infrastructure and operational inventory and topology

Maintain a coherent inventory of operational resources and their relationships.

The model must accommodate heterogeneous resources: physical and virtual infrastructure, applications, containers, databases, network equipment, security assets, external services and other operationally relevant entities.

Users should be able to describe resources manually, discover them automatically and progressively enrich the model through integrations.

Discovery should complement, not replace, inventory management. Automatically discovered resources must not necessarily become part of a Herd or receive management authority without an explicit decision.

The resulting topology should help operators understand both the physical or logical structure and the dependencies between components, at different levels of abstraction.

An interactive graphical view is a primary interface of K9Ops, not a secondary report.

It should let operators navigate from high-level logical components down to implementation details, identify dependencies and understand which components require attention.

The topology should also help operators identify the potential impact of a resource condition or operational change.

### 4.2 Configurable operational checks

Users define which checks are relevant to each resource.

A Check evaluates an operational condition, regardless of the nature of the underlying resource or the technology used to observe it.

Checks should be able to evaluate conditions such as:

- Hardware health and resource capacity.
- Software availability, versions and security updates.
- Application and API availability, latency and functional behaviour.
- Certificate, domain and licence expiration.
- Service quotas, rate limits and remaining consumption budgets.
- Database health, replication and storage capacity.
- Backup status and recovery verification.
- External service availability and contractual or operational limits.

These examples are not an exhaustive catalogue. Operators must be able to define checks for resources and conditions that K9Ops does not explicitly anticipate.

A Resource may have zero, one or multiple Checks.

Checks should be independently defined and reusable. A Check definition, a Check execution and a Check result remain distinct concepts, and the persisted representation of each is fixed by `DATA-MODEL.md` §3.12. Check definition versioning is not part of the current domain or data model; if it is wanted, it must be specified there before it appears in a feature.

Checks should also eventually be able to target Relationships, Environments and entire Herds, for example to evaluate a connection between two components or the end-to-end behaviour of an operational scope.

In the initial release, Checks are Resource-scoped only.

K9Ops provides reusable Check templates and integrations for common use cases to reduce effort, without forcing them on every Resource. `DOMAIN-MODEL.md` §8.3 defines what a template is; `DATA-MODEL.md` does not persist templates as a separate entity, so a specification that needs user-managed templates must establish that in the data model first.

Checks can use different mechanisms, including HTTP endpoints, scripts, SSH commands, Prometheus queries and external integrations.

Check execution must be bounded by explicit execution constraints and permissions. Custom implementations must not implicitly receive privileged access to infrastructure.

K9Ops should also make it practical to create checks for less common resources. In the read-only MVP this is supported through prompt templates for use with an operator's own AI assistant (§4.8). AI-assisted generation of Check implementations that K9Ops then executes is a later-phase capability, because executing generated code on managed hosts requires the target and command allowlisting, execution contract and audit controls described in the constitution.

K9Ops normalises Check results to provide a consistent operational snapshot, independently of the underlying technology.

It retains enough result history to understand changes and support troubleshooting, but it does not collect or store all underlying telemetry.

### 4.3 External observability integration

Users can associate Grafana dashboards and other external observability resources with Herds and individual Resources.

K9Ops provides contextual access to those tools: from a Resource or a Herd, an operator can reach the relevant dashboard or external system directly.

Deeper integration can evolve over time, but the initial concept should remain lightweight.

K9Ops does not require users to create or maintain their dashboards within K9Ops, and dashboard design and telemetry visualisation remain the responsibility of the external platform.

In the read-only MVP this is reference-only delivery: an operator records the links, and K9Ops presents them in context.

It does not query, proxy, embed or poll the external system, and an unreachable dashboard never affects a Resource's health.

### 4.4 Notifications

K9Ops brings together actionable information from its own Checks, maintenance operations, security Findings and external monitoring systems.

Notifications are discoverable through a global inbox as well as through Herd and Resource views, and users can read, acknowledge and resolve them, with read state tracked per user.

Notifications are not part of the read-only MVP. The inbox, delivery channels, acknowledgement, deduplication and correlation are a later-phase capability; until they exist, important conditions are surfaced through Resource and Herd health, Findings and Check results.

### 4.5 Security and lifecycle intelligence

Understand the operational state, security posture and lifecycle of Resources.

Identify issues such as:

- Outdated packages and components declared in a Resource's SBOM.
- Known vulnerabilities affecting those components.
- Exposed or misconfigured services.
- Configuration drift.
- Expiring certificates, credentials and licences.
- Unsupported or end-of-life software.
- Approaching service quotas and operational limits.

Where possible, relate Findings to the Resources and Herds affected.

Help operators prioritise remediation according to security risk, operational importance and dependency impact.

Rather than reimplement specialised inspection, scanning or analysis engines when mature tools already exist, K9Ops integrates with established tools and protocols to collect their results, normalise the information and associate it with the relevant Resources and Herds.

The read-only MVP gate for this objective is a binding boundary, stated in [VISION.md](VISION.md) §4.5 and not repeated here. The rest of the objective applies beyond the MVP.

#### Beyond the MVP

SBOMs are the entry point, not the ceiling.

Later phases should provide a common framework for associating other evidence with Resources: vulnerability scanners, configuration analysis tools, network inspection, certificate checks, package managers and external security platforms.

Broader security evidence ingestion, prioritisation by dependency impact and remediation workflows are later-phase capabilities.

### 4.6 Resource management and maintenance

Resource management is a long-term capability of K9Ops, but state-changing maintenance is outside the read-only MVP and will be introduced only in a later phase.

The platform should progressively support the lifecycle of Resources, including:

- Updating operating systems, packages and container images.
- Managing configuration and detecting configuration drift.
- Performing controlled maintenance operations.
- Tracking operation execution and results.
- Verifying the health of Resources after changes.
- Supporting recovery or rollback where technically possible.

Operations must account for dependencies, Resource criticality and potential impact on other Resources and Herds.

K9Ops should provide appropriate safeguards through permissions, policies, approvals and audit trails. The ability to observe a Resource must never implicitly grant the authority to modify it, and autonomous production changes must not be enabled by default.

Operation lifecycle, approval and audit requirements are defined in the constitution and `DOMAIN-MODEL.md`, not here.

### 4.7 Infrastructure self-observation and self-management

K9Ops must be able to monitor its own deployment.

Self-management is a later-phase capability and is not part of the read-only MVP.

The initial installation should create a dedicated system-managed Herd representing the infrastructure on which K9Ops runs.

Whether deployed on a single server or across several nodes, its own components should be represented using the same Resource model as any other infrastructure.

K9Ops should eventually demonstrate its capabilities by operating on itself, subject to the same safeguards as operations on other managed infrastructure.

However, recovery and external monitoring mechanisms must remain possible when the K9Ops installation itself is unavailable.

### 4.8 AI-assisted operations

K9Ops should progressively integrate AI capabilities to help operators describe, create, understand and manage operational Checks and infrastructure, so that operators do not need to become developers of every possible integration or Check.

The first capability is a class of reusable, context-aware prompt templates that help operators build their inventory. An operator describes their systems to their own AI assistant, and the assistant produces a structured inventory document — Herds, Resources, Relationships and their attributes — in a documented K9Ops format that can be imported directly (`M-19`).

This is a natural fit for the problem K9Ops addresses: operators usually know their systems well but have never written them down in a machine-readable form, and an AI assistant is good at turning a conversation into a structured draft. It also keeps the AI outside the trust boundary, because K9Ops does not need to call an AI provider, hold credentials for one or send operational data to it; the operator chooses which assistant to use and what to share.

Inventory import must remain a deterministic, validated operation. Imported documents are treated as untrusted input: they are validated against the Resource model, rejected on unknown or invalid references, and presented for review before anything is persisted. Import must never create Resources with elevated privileges, credentials or management authority that the importing user does not already hold. The same import format should be usable without AI, so that inventories can be written by hand, generated by scripts or exported and re-imported.

A second class of prompt templates is deliberately deferred beyond the MVP: reusable, context-aware prompts that help generate custom Check implementations, carrying the expected Check interface, result format, execution constraints and security requirements so that the resulting implementation can be reviewed, tested and integrated into K9Ops. It is deferred because executing generated code on managed hosts requires the target and command allowlisting, execution contract and audit controls that the constitution mandates. `OUT-09` records the exclusion and [VISION.md](VISION.md) §7.4 states why it must not be specified as an MVP item.

Future capabilities may include:

- AI-assisted inventory drafting and enrichment from existing documentation, configuration files or discovery output.
- Natural-language descriptions of operational conditions, and assistance with Check configuration, thresholds and result interpretation.
- Explanation of health assessments, Notifications and security Findings.
- Investigation suggestions, dependency impact analysis and maintenance planning.
- Assistance in understanding operational changes, remediation recommendations and their consequences.

AI-generated code and configurations must remain subject to validation, testing and appropriate security controls, and generated Checks must not automatically receive privileged access to infrastructure. AI must not bypass K9Ops authentication, permissions, management authority, policies or approval requirements. AI capabilities should remain optional: K9Ops must continue to function without an external AI provider, and users must retain control over what information, if any, is shared with AI systems. See [VISION.md](VISION.md) §6, *AI as an assistant, not a dependency*.
