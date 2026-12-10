# K9Ops Domain Model

**Status:** Unreleased draft — nothing published, no version assigned or cited.  
**Project:** K9Ops — Operations under control. Observe. Protect. Maintain.

*This document owns vocabulary and conceptual structure; scope is bound by [VISION.md](VISION.md).*

## 1. Purpose

This document defines the conceptual domain model of K9Ops.

It establishes the vocabulary, entities, relationships and fundamental principles used to represent heterogeneous operational systems, their resources, their dependencies, their operational state and their lifecycle.

The model is deliberately technology-independent and open-ended. It must accommodate traditional infrastructure, modern cloud-native environments, external services, abstract operational entities and resources that have not yet been discovered or fully described.

K9Ops is designed to observe and help manage the operational health of a Herd across all relevant failure points. These may include physical hardware failures, software defects, exhausted storage, unavailable services, expiring certificates, exhausted API quotas, depleted AI token budgets or other conditions that threaten operational continuity.

**K9Ops must not impose an arbitrary boundary on what constitutes a Resource or what can be checked.** If an entity has operational relevance to a Herd, it should be possible to represent it, relate it to other resources and monitor its relevant conditions.

K9Ops must nevertheless provide ready-made support for common resource types, checks and integrations. Extensibility should not mean that users must build everything themselves.

K9Ops complements specialised observability tools rather than replacing them. Its purpose is to provide a coherent operational view of the components belonging to each Herd, their relationships, their status and the issues requiring attention.

K9Ops is not intended to become a replacement for metrics, logging, tracing or dashboard platforms. In the MVP, operators link these systems to K9Ops context without querying or correlating their telemetry.

This is a conceptual model, not a database schema or implementation specification.

The MVP is read-only with respect to managed infrastructure. State-changing maintenance, user-defined resource and relationship type definitions, advanced discovery and backup orchestration are later-phase capabilities. The concepts below describe the longer-term domain unless explicitly marked as MVP scope.

AI assistance is optional and stays outside K9Ops's trust boundary: the operator uses their own assistant, and K9Ops does not call an AI provider, hold its credentials or send it operational data for assistance. It must not become a dependency of the deterministic monitoring and health-assessment engine.

## 2. Fundamental principles

The K9Ops domain model is built around the following principles:

1. **Graph-based:** operational systems are represented through Resources, typed Relationships and Herd memberships, not as a rigid hierarchy.
2. **Technology-independent:** different technologies and operational domains share a common conceptual foundation without losing their native characteristics.
3. **Open-ended resources:** any identifiable entity with operational relevance to a Herd can be represented, regardless of whether it is physical, virtual, software-based, external, abstract or service-related.
4. **Extensible:** users can progressively define their own resource types, relationships and check mechanisms.
5. **Progressively refinable:** resources can be modelled conceptually before their implementation is known, and refined over time.
6. **Canonical identity:** a resource has one identity in K9Ops, even when referenced by several Herds or discovered through different integrations.
7. **Separation of concerns:** identity, ownership, dependency, observability, management authority and operational state are distinct concepts.
8. **Operationally meaningful:** the model must support monitoring, security assessment, lifecycle awareness, maintenance and controlled operations, not merely inventory.
9. **Human-controlled:** potentially disruptive operations require explicit authorisation and appropriate safeguards.
10. **Observability integration:** K9Ops complements specialised observability systems and must not unnecessarily duplicate their responsibilities or data.
11. **Configurable monitoring:** users determine which operational conditions matter for their resources, Herds and relationships.
12. **Common support without artificial limits:** K9Ops provides ready-made resource types, checks and integrations for common use cases without restricting what users may represent or monitor.
13. **AI-assisted, not AI-dependent:** AI can assist with creating and understanding operational checks, but core monitoring and health assessment remain deterministic and functional without AI.

## 3. Herds and Environments

### 3.1 Definition

A Herd is a logical operational scope grouping Resources, their Relationships and, optionally, other Herds around a meaningful operational context.

A Herd may represent:

- An application or service.
- A product or project.
- A shared infrastructure.
- An operational system, including K9Ops itself.
- Any other system whose operational condition needs to be understood as a whole.

A Herd provides a context for understanding dependencies, assessing health, identifying risks, receiving notifications and managing resources.

A Herd is not simply a collection of resources. It provides the operational context in which those resources are understood and monitored.

A Herd may be a member of another Herd without losing its own identity or becoming owned by the containing Herd. It remains a Herd rather than a duplicate Resource. An operator selects either the member Herd's overall health or the health of one of its Environments for that membership. Herd memberships may form cycles, including mutual dependencies.

A Herd should help operators understand all the relevant conditions that could affect its operation, regardless of the nature or location of the underlying resources.

### 3.2 Environments within a Herd

A single Herd may span multiple operational **Environments** (for example, `testing`, `staging`, and `production`, or temporary preview environments) without duplicating the Herd's identity or shared resources.

Environments have distinct characteristics:

- **Lifecycle and permanence:** Environments may be long-lived (such as `production`) or ephemeral (such as temporary `staging` or validation environments that are provisioned and torn down). Tearing down an ephemeral Environment archives its environment-specific bindings without destroying canonical shared resources or historical audit records.
- **Operational context:** Environments distinguish deployment and operational contexts, such as testing, staging and production.
- **Reachability posture:** Environments may differ in whether the K9Ops control plane can actively reach or probe them. Every Environment has exactly one posture:

  - **Directly reachable (`DIRECT_REACHABLE`):** K9Ops can reach the Environment and evaluate active checks against it.
  - **Unreachable by design (`UNREACHABLE_LOCAL`):** the Environment exists somewhere K9Ops cannot reach, for example a developer workstation. Active probes are skipped rather than treated as failures, and the absence of telemetry is never an incident.
  - **Push-reported (`PUSH_REPORTED`):** the Environment reports its own observations asynchronously instead of answering inbound probes.

  A `staging` or `production` Environment is typically `DIRECT_REACHABLE` or `PUSH_REPORTED`, while a `testing` Environment on a workstation is typically `UNREACHABLE_LOCAL`.
- **Change-control and promotion boundaries:** Environments act as safety boundaries for configuration updates and maintenance operations. Changes can be validated in lower Environments (such as `staging`) before being promoted to `production`.

An Environment describes where a system operates and its reachability posture from the K9Ops control plane. This does not define where a Check executes or which network perspective it evaluates.

These remain separate concepts:

- Environment reachability describes whether K9Ops can actively reach or probe the Environment.
- A Check Execution location describes where the check runs.
- Its execution perspective describes the viewpoint from which behaviour is evaluated.

**Push-reported cadence.** A `PUSH_REPORTED` Environment produces no telemetry unless its reporting side is working. Silence is therefore ambiguous: it may mean "nothing to report" or "the reporter is dead".

Every `PUSH_REPORTED` Environment must therefore have an expected reporting cadence, declared at the most specific scope that knows it:

- The reporting cadence of a single resource, when it differs from its Environment.
- The cadence of the Environment.
- The cadence of the Herd.
- A global default.

The most specific declaration wins; when several Environments apply to a resource, the shortest applicable cadence is used, because it is the strictest test for staleness.

Where no cadence can be resolved, freshness cannot be judged and the resource's health is `Unknown`. A report that exceeds twice the expected cadence is stale and is likewise `Unknown`. Neither case may be read as `Healthy`: absence of evidence is not evidence of health.

### 3.3 Herds are not ownership boundaries

A Herd does not imply ownership or exclusive control over its resources.

A Herd or Herd Environment may depend on:

- Resources managed by another Herd.
- Shared physical or virtual infrastructure.
- Services operated by another team.
- External providers and third-party APIs.
- Resources K9Ops can observe but cannot manage.
- External operational limits or quotas that affect the availability of its services.

A resource may therefore be relevant to multiple Herds or multiple Environments within a Herd without being duplicated.

For example, one Herd may include an application on a bare-metal server, a cloud-managed
database and a third-party API, with declared Relationships describing their dependencies.
Membership does not grant management authority over any of them. This is a conceptual example:
the MVP does not promise automatic cloud discovery, provider-specific integrations or native
support for every cloud resource identity.

### 3.4 Herd responsibilities

A Herd (and each of its Environments) provides a context for:

- Resource organisation and discovery.
- Dependency analysis.
- Health assessment.
- Configurable operational checks.
- Security and maintenance visibility.
- Monitoring of relevant limits, quotas and service conditions.
- Notifications and operational follow-up.
- Access to relevant external observability dashboards and telemetry pages.
- Operational views and reporting.
- Controlled maintenance operations and cross-environment change promotion.

Herd and Environment health must reflect the operational context, including the impact of dependencies and configured checks, rather than simply aggregating raw component states.

In the read-only MVP, health is rolled up from active Resource and Herd memberships. A member Herd contributes its selected overall or Environment health according to the containing membership's criticality. Cycles must be evaluated deterministically without unbounded recursion; a cycle without independent Resource evidence is `Unknown`. Explanations must identify contributing memberships and terminate even in a cycle. Resource dependency Relationship traversal and broader impact analysis remain later-phase capabilities (`OUT-04`); the roll-up rules are in `DATA-MODEL.md` §6.3.

Archived and `UNREACHABLE_LOCAL` Environments do not contribute to Herd health. All other active Environments, including testing, staging, production and custom Environments, contribute.

An unexpected resource `Unreachable` state remains distinct from `Unknown` but contributes as `Unknown` to Environment and Herd roll-ups: both express missing information rather than confirmed health. Criticality (§3.5) determines the effect of that uncertainty, and uncertainty on a `Critical` membership must never roll up as `Healthy`.

Production is preferred when choosing a primary explanation, but must not hide a more severe health state in another reachable Environment.

If no Environment contributes, Herd health is `Unknown`.

An unreachable local Environment must not generate a false critical incident merely because live probes cannot reach it.

A Herd may have its own checks to evaluate end-to-end behaviour or conditions that cannot be represented by the health of individual resources. This remains a longer-term capability; the MVP associates Checks with resources only.

A resource does not need to be actively monitored to belong to a Herd or appear in its topology.

### 3.5 Criticality and role within a Herd

Membership of a Resource or another Herd in a Herd is not a neutral fact. The same member can matter a great deal in one Environment and hardly at all in another, and it can participate in a Herd in different ways. Each membership therefore carries two descriptive assessments.

**Criticality** expresses how much the operational condition of a Resource or member Herd matters to the containing Herd, within the scope of that membership:

- **Critical:** failure or degradation of this member directly threatens the Herd's operation.
- **Important:** failure or degradation degrades the Herd's operation without making it unusable.
- **Optional:** the member is not essential to the Herd's operation.

Criticality is an operator assessment about operational relevance, not an intrinsic property of a member and not a health state. The same Resource or Herd may be `Critical` in `production` and `Optional` in `testing`; the assessment belongs to the membership, not to the member.

Criticality does not change a member's own health. It determines how that health contributes to Environment and Herd assessments, and how prominently the condition is explained to the operator. An `Optional` member that is degraded or critical can still make an Environment `Degraded`; it cannot make it `Critical` (`DATA-MODEL.md` §6.3).

An unclassified member must not be silently discounted. Where no assessment has been made, a membership is treated as `Critical` until an operator states otherwise.

**Role within the Herd** describes the nature of the member's participation, independently of its criticality:

- **Primary:** the member is part of the Herd's own delivered capability.
- **Dependency:** the member is relied upon by the Herd but delivered elsewhere.
- **Shared infrastructure:** the member serves this Herd and others without belonging to any single one.

Role and criticality are orthogonal: a shared database can be a `Shared infrastructure` membership that is nonetheless `Critical` to the Herd that depends on it. Role does not imply ownership, and neither role nor criticality grants management authority (§6).

## 4. Resources

### 4.1 Definition

A Resource represents any identifiable entity whose condition, availability, configuration, behaviour or lifecycle has operational relevance to a Herd.

The definition is deliberately broader than conventional infrastructure.

A Resource may be:

- A physical object.
- A virtual or logical infrastructure component.
- A software component or service.
- An external system or provider.
- A security or lifecycle-related entity.
- A measurable service allocation or operational limit.
- A conceptual component whose implementation is not yet known.
- Another identifiable entity that an operator needs to observe or manage.

Examples include:

The groupings below are for readability only. They are not the resource category taxonomy of §4.3 and do not constrain which category a resource carries.

**Physical and infrastructure resources**
- Servers, processors, memory modules, disks and power supplies.
- Network interfaces, routers, switches and storage systems.
- Virtual machines, hypervisors and virtual networks.

**Software and runtime resources**
- Operating systems and installed packages.
- Docker engines, containers and images.
- Kubernetes clusters, nodes, namespaces, workloads and pods.
- Applications, microservices, APIs and system services.
- Databases, caches, message brokers and storage repositories.

**Network and connectivity resources**
- Domains and DNS zones.
- Network routes and endpoints.
- External connectivity services.
- Load balancers and reverse proxies.

**Security and lifecycle resources**
- TLS certificates.
- Credentials and signing keys.
- Software licences.
- Certificates and other time-limited security or trust assets.
- Supported software versions and lifecycle commitments where they have an independent operational identity.

**External and service resources**
- SaaS platforms and subscriptions.
- Third-party APIs.
- Cloud services and provider accounts.
- External authentication services.
- AI model endpoints and providers.

**Operational and business-related resources**
- API quotas and rate limits.
- Token budgets and consumption allocations.
- Storage or service capacity allocations.
- Backup policies and service-level commitments.
- Data pipelines and other operational processes.

**Conceptual resources**
- Logical services or components that may represent a system before its implementation is fully known.

These examples are illustrative, not exhaustive.

A physical disk may be a Resource because its failure can affect an application. A TLS certificate may be a Resource because its expiration can interrupt secure communication. An API quota may be a Resource because exhausting it can make a service unavailable. An AI token budget may be a Resource because reaching its limit can prevent an application from using an AI provider.

The model must not require a Resource to belong to a predefined technical category before it can be represented.

The relevant question is whether the entity has an operational identity, condition or lifecycle that matters to a Herd.

### 4.2 Resource identity

Every Resource has a canonical identity within K9Ops.

A resource may have:

- A unique internal identifier.
- A resource type.
- A human-readable name.
- Descriptive metadata.
- Technology, domain or provider information.
- External identifiers.
- Lifecycle information.
- Associated capabilities.
- Observations and operational assessments.
- Discovery and provenance information.

External identifiers help reconcile resources discovered through different integrations.

Ephemeral resources, such as Kubernetes pods and containers, require identity strategies that distinguish a logical workload from individual runtime instances.

Recreated runtime instances must not automatically be interpreted as entirely new logical services.

Resources representing external or abstract entities must also have stable identities. For example, an API quota belonging to a provider account should not become a different resource each time its remaining capacity changes.

The same principle applies to time-limited assets. A **certificate slot** is a stable certificate *use* — "the certificate served for `api.example.com`" or "the certificate this service presents to its database" — and is the Resource. The issued certificate occupying it is an observation of that Resource, not a distinct Resource of its own. Renewal replaces the issued certificate and must not create a new Resource; expiry, issuer and fingerprint are attributes of the current issuance, and a renewal that changes nothing but validity dates is a change of observed state rather than a change of identity. Identity is therefore anchored to the slot, never to the certificate or its public key.

The same distinction recurs wherever an asset is periodically reissued: a rotated credential, a renewed licence, a re-registered agent. In each case the stable use is the Resource and the current issuance is what K9Ops observes.

### 4.3 Resource categories

Categories provide descriptive classification, not a mandatory inheritance hierarchy.

Initial categories may include:

- **Conceptual:** logical components, applications and services.
- **Physical:** servers, network equipment, storage and hardware.
- **Virtual:** virtual machines, hypervisors and virtual networks.
- **Runtime:** containers, Kubernetes resources and processes.
- **Application:** applications, microservices, APIs and system services.
- **Data:** databases, caches, brokers and repositories.
- **External:** third-party services, SaaS platforms and external APIs.
- **Security and lifecycle:** certificates, licences and other security or lifecycle assets.
- **Operational:** quotas, budgets, limits and service allocations.

These categories are descriptive and may evolve. They must not impose restrictions on the kinds of Resources that can be represented.

The read-only MVP persists a coarser subset of this list: `Conceptual`, `Physical`, `Virtual`, `Runtime`, `Application`, `Data`, `External` and `Security` (certificates). `Operational` resources are represented through their resource type and attributes until the persisted category set is extended; they must not be forced into an unrelated category to satisfy a storage constraint.

Where a coarse category would misrepresent a resource, the more specific nature is carried as an attribute rather than by adding a category. Kubernetes clusters and nodes are categorised `Virtual` in the MVP, with the underlying machine nature recorded as an attribute; namespaces, workloads and pods are `Runtime`.

A resource may have additional classifications or technology-specific attributes.

### 4.4 Extensible resource types

User-defined resource types are a later-phase capability. The MVP uses the fixed core resource types supported by its persistence model.

K9Ops cannot anticipate every resource users may want to monitor.

Resource types must therefore be extensible.

A resource type definition should support:

- A stable type identifier.
- A display name and description.
- An optional category.
- Optional technology, domain or provider information.
- An attribute schema.
- Default visual representation.
- Permitted relationship types.
- Declared capabilities.
- Optional discovery and management integrations.
- Optional check templates or recommended checks.

In a later phase, users should be able to define custom resource types without having to write application code.

Executable integrations and specialised operations may require adapters or plugins, but the existence of a custom resource type must not depend on them.

The core Resource model must remain sufficiently generic to accommodate resource types that were not anticipated when the platform was implemented.

A custom resource type should describe the entity and its characteristics; it should not need to contain executable monitoring logic.

### 4.5 Conceptual resources and progressive refinement

A resource may be created before its implementation is known.

For example, a user may initially define a conceptual resource named `Customer Portal`.

As knowledge increases, the user may describe its implementation through more detailed resources:

- Web application.
- Application server.
- Database.
- External authentication service.

The conceptual resource may remain as a meaningful logical entity, or the user may choose to replace it with a more implementation-oriented representation.

Both behaviours must be supported.

The original conceptual resource must not be automatically discarded merely because implementation details become available.

The model must distinguish relationships describing actual infrastructure from relationships describing conceptual modelling and refinement.

Examples:

- `hosts`: a server hosts a container.
- `depends_on`: an application depends on a database.
- `realized_by`: a conceptual service is implemented by concrete resources.

The exact relationship vocabulary remains extensible.

### 4.6 Resource lifecycle

A resource has a lifecycle state that is independent of its health and discovery presence:

- **Active:** in service and included in ordinary inventory and observation.
- **Inactive:** intentionally not currently in service, but retained and excluded from active operations.
- **Decommissioned:** explicitly retired, retained for historical reference, and excluded from active operations.

Temporary absence from discovery is not evidence of decommissioning.

Reconciliation may update observations and freshness, but must not delete the resource or its relationships or mark it decommissioned solely because it was not found.

Lifecycle changes require an explicit, authorised action and must be audited.

Lifecycle changes are reversible; an authorised user may reactivate an inactive or decommissioned resource without changing its canonical identity.

Ordinary retirement is a soft lifecycle transition. Physical deletion is reserved for controlled retention or administrative procedures and must not cascade away historical relationships.

## 5. Relationships

### 5.1 Definition

A Relationship describes a meaningful connection between two resources.

Relationships are first-class domain concepts, not merely visual links.

Resource Relationships and Herd memberships together form an operational graph, allowing:

- One-to-many and many-to-many relationships.
- Shared resources.
- Cross-Herd and cross-Environment dependencies.
- Multiple levels of abstraction.
- Cyclic dependencies where they exist in reality.
- Relationships between different resource categories and operational domains.

A resource must not be constrained to a single parent.

### 5.2 Relationship types

Initial relationship types may include:

| Relationship | Meaning |
|---|---|
| `contains` | A resource contains another resource |
| `hosts` | A resource hosts another resource |
| `runs` | A resource runs another resource |
| `deployed_on` | A resource is deployed on another |
| `depends_on` | A resource requires another resource |
| `communicates_with` | Two resources communicate |
| `routes_to` | Network traffic is routed towards a resource |
| `exposes` | A resource exposes a service or endpoint |
| `backs` | A resource provides backing infrastructure or storage |
| `realized_by` | A conceptual resource is implemented by other resources |

The long-term model supports extensible relationship types. The MVP uses the fixed relationship types supported by its data model. User-defined types and additional types such as `deployed_on`, `communicates_with` and `exposes` are later-phase capabilities.

A relationship may include:

- Source and target resources.
- Type and direction.
- Descriptive metadata.
- Validity and lifecycle information.
- Provenance.
- Optional operational context.

Relationships may describe technical dependencies as well as operational dependencies.

For example, an application may depend on an external API quota even though the quota is not part of the application's infrastructure or owned by its operator.

### 5.3 Relationship provenance

Relationships may be:

- Declared manually by a user.
- Discovered through an integration.
- Inferred from observations or configuration.

Their provenance must be retained so users can understand where a relationship came from and how reliable it is.

## 6. Ownership, responsibility and management authority

These concepts must remain separate.

### Ownership

Identifies the person, team or organisation administratively responsible for a resource.

### Dependency

Describes how one resource, Environment or Herd relies on another.

### Observability

Describes what K9Ops should monitor, from which perspective and for what operational purpose.

Observability includes the configuration of checks and the association of external observability information with resources and Herds.

### Management authority

Describes which users, systems or integrations are authorised to perform operations on a resource.

A resource may be owned by another organisation, required by several Herds, monitored by K9Ops and not manageable by K9Ops.

Ownership does not automatically grant management authority.

Dependency does not imply ownership.

Observability does not imply the ability to modify a resource.

## 7. Capabilities and management operations

### 7.1 Capabilities

Resources expose capabilities according to their type, instance, integration and available permissions.

Possible capabilities include:

- Discovery and inventory.
- Availability and health monitoring.
- Metrics and logs access.
- Configuration inspection.
- Software and version inventory.
- Update inspection.
- Security assessment.
- Quota and consumption inspection.
- Configuration management.
- Restart and lifecycle operations.
- Backup and restore operations.
- Check execution.

Capabilities must be determined at resource-instance level.

A resource type does not imply that every instance supports every operation.

For example:

- A Debian server may support package inspection and controlled updates.
- An external API may support availability and latency checks but no management operations.
- A third-party DNS service may be observable without being manageable through K9Ops.
- An AI provider account may expose usage and quota information without allowing K9Ops to modify its billing or account settings.
- A resource may expose metrics through Prometheus without K9Ops having direct access to its underlying telemetry.

K9Ops must distinguish between its own capabilities and capabilities provided by external integrations.

A resource may be observable through several independent mechanisms, each with different capabilities and permissions.

### 7.2 Controlled operations

K9Ops must distinguish between observing a resource and operating on it.

The MVP provides read-only observation; the operations described here are later-phase capabilities.

Operations must respect:

- User permissions and RBAC (§7.3).
- Resource management authority.
- Environment scope and promotion policies.
- Applicable policies.
- Explicit approval requirements.
- Execution constraints.
- Audit requirements.

Production operations must be human-controlled by default.

Operations should be traceable through their request, authorisation, execution, outcome and verification.

Where technically possible, later-phase operations should support idempotency, recovery and rollback.

Their lifecycle is:

`Requested -> Approved -> Executing -> Verifying -> Succeeded`

Execution or verification failure enters `Rolling Back` when a validated compensating action is available, ending in `Rolled Back` if it succeeds or `Failed` otherwise.

Without a rollback plan, a failed operation ends in `Failed`.

Rejection and cancellation are terminal before execution.

A `Rolled Back` result means the compensating action succeeded, not that the requested operation succeeded.

### 7.3 Authority and separation of duties

Every action on the platform is taken by an authenticated user holding one of three roles:

- **`ADMIN`** — full control, including policy settings and role assignment.
- **`OPERATOR`** — creates and edits resources, requests operations and may approve them.
- **`VIEWER`** — read-only access to everything, authority over nothing.

Observing is always permitted to every role; acting is not. A state-changing operation is authorised only when the requesting user's role permits it, the user has management authority over the target, and the applicable approval requirements are met. Read-only observation is therefore the default posture of the whole system rather than a restriction imposed on some users.

Anyone who wants confidence that no single account can both request and approve a production operation relies on separation of duties: requester and approver must be different users. **`single_operator_mode`** deliberately relaxes that rule for deployments run by one person. It defaults to off and remains opt-in. When it is enabled, or when it is toggled, or when it is exercised to self-approve, the fact is recorded as an audit event on the operation itself, so that a bypassed separation is always visible rather than inferred. Privileged roles additionally require multi-factor authentication unless explicitly configured otherwise.

## 8. Observability, Checks and Health

### 8.1 Observations

An Observation represents information collected or received about a resource or relationship at a particular time.

Observations describe what is known about an entity or its behaviour. They are distinct from the entities themselves.

Examples include:

- CPU, memory and disk usage.
- Network traffic.
- Availability and response time.
- Events and state changes.
- Software versions.
- Available security updates.
- Vulnerability findings.
- Certificate expiration dates and remaining validity.
- Configuration drift.
- Backup execution results.
- API consumption and remaining quota.
- AI token consumption and remaining budget.
- External alert information.
- Service-limit changes.

An Observation may contain a value, a status, a timestamp, a source and relevant collection context.

Observations must retain their source, timestamp and relevant collection context.

They may originate from local collectors, remote probes, external providers, exporters, APIs or integrations.

Observations are not necessarily raw telemetry records.

K9Ops may retain selected facts, normalised results, event information and references to external data. High-volume metrics, logs and traces remain the responsibility of specialised observability systems.

For example, a CPU measurement may be available through Prometheus without K9Ops storing the underlying time series. Whether K9Ops should ever query an external telemetry backend remains open; in the MVP it stores references only (§10.2).

Similarly, K9Ops may retrieve the remaining token quota from an AI provider without becoming the system that records every individual token transaction.

A measurement or value does not automatically need to be modelled as a Resource. It is an Observation unless it has an independent operational identity, lifecycle or management context.

### 8.2 Operational checks

A Check evaluates a specific operational condition using observations, direct tests or information obtained through an integration.

A Check is defined by the condition it evaluates, not by a particular technology, resource category or execution mechanism.

Examples include:

- SSH connectivity.
- Disk space availability.
- SMART disk health.
- Debian security updates.
- HTTP endpoint availability.
- Database connectivity.
- Application response correctness.
- External API authentication and response.
- A Prometheus query evaluating resource consumption, if backend querying is introduced after the MVP.
- Certificate expiration within a defined period.
- Domain or software licence expiration.
- Remaining API quota below a defined threshold.
- AI token budget approaching exhaustion.
- Backup execution or recovery verification.
- A service exceeding its configured rate limit.

These examples are illustrative, not exhaustive.

Checks must be able to evaluate different kinds of conditions, including:

- Boolean conditions, such as service availability.
- Numeric values, such as disk usage or remaining quota.
- Time-based conditions, such as certificate expiration.
- Categorical states, such as software lifecycle status.
- Composite conditions, such as an application requiring both API availability and sufficient remaining quota.
- Functional conditions, such as an application successfully authenticating against an external service.

A Check may evaluate a value against a threshold, a range, an expected state, a time window or a more complex condition.

The model must not assume that every Check returns a simple Boolean result or a conventional infrastructure metric.

Checks are configurable by users.

A Check is configured, not programmed. Each check kind is provided by a registered adapter behind
a versioned contract that validates its configuration and describes its result; an operator
selects a kind and supplies configuration, and never supplies code or a command line for K9Ops to
execute. A kind is not bound to one resource type: any Resource may carry any kind whose contract
applies to it (`DATA-MODEL.md` §3.12, Constitution Principle IV).

A resource may have zero, one or multiple checks. K9Ops may provide reusable check templates, but must not impose a universal set of checks on every resource.

In the MVP, Checks are associated with resources only. Relationship-, Environment- and Herd-scoped Checks are later-phase capabilities.

The conceptual model retains these broader associations because they are useful for end-to-end and dependency-level monitoring.

Checks may be associated with:

- **Resources:** to evaluate a particular entity.
- **Relationships:** to evaluate a connection or dependency between entities.
- **Herds:** to evaluate end-to-end behaviour or conditions affecting the operational scope as a whole.

For example:

- A Rails application resource may have an HTTP check against its `/up` endpoint.
- A database resource may have a connectivity check.
- A certificate resource may have a check for expiration within 30 days.
- An AI provider account may have a check for remaining token budget.
- A relationship between an application and a database may have a check verifying that the application can successfully access the database.
- A Herd may have an end-to-end availability check.

A Check definition describes what should be evaluated. It must be distinguished from an individual execution and its result.

### 8.3 Check templates and reusable definitions

K9Ops should provide reusable Check templates for common operational requirements.

A Check template may describe:

- The intended operational condition.
- Compatible resource types or capabilities.
- The check mechanism or integration.
- Required configuration parameters.
- Default thresholds or evaluation rules.
- Expected result structure.
- Relevant security and execution constraints.

Templates should help users configure checks without requiring them to understand every underlying implementation detail.

A template is not itself an execution or a result.

Users may adapt templates to their own operational requirements. A template must not impose an inappropriate threshold or assumption on every resource instance.

K9Ops should provide ready-made templates and examples for common use cases, while allowing custom Checks for less common or entirely specific requirements.

### 8.4 Check execution

A Check Execution represents an individual attempt to perform a configured check.

An execution may include:

- The Check being executed.
- Its target resource, relationship or Herd.
- Execution timestamp.
- Monitoring location or execution perspective.
- Execution method or integration.
- Duration.
- Execution outcome.
- Relevant diagnostic information.

Checks may be executed periodically, on demand, or in response to an event or other trigger.

The execution location must be retained because reachability and observed behaviour can differ depending on where a check originates.

For example, an HTTP endpoint may be reachable from the K9Ops control plane but inaccessible from an external user network.

### 8.5 Check results

A Check Result represents the normalised outcome of an individual Check Execution.

K9Ops should provide a common result structure independently of the underlying execution technology.

A result may include:

- A normalised status.
- A human-readable message.
- Execution timestamp.
- Duration.
- Optional measured values.
- Optional units.
- Optional diagnostic details.
- Source and execution context.

Initial result statuses may include:

- **Passed:** the evaluated condition was satisfied.
- **Warning:** the condition was met with a limitation or threshold warning.
- **Failed:** the evaluated condition was not satisfied.
- **Unknown:** the check could not produce a meaningful conclusion.

The exact result vocabulary may be extended when required by specific integrations.

Results may include numeric or categorical measurements in addition to their normalised status.

For example, a certificate check might produce:

- Status: `Warning`.
- Message: `Certificate expires in 18 days`.
- Value: `18`.
- Unit: `days`.

An AI provider quota check might produce:

- Status: `Warning`.
- Message: `Only 8% of the monthly token budget remains`.
- Value: `8`.
- Unit: `%`.

An HTTP check against a Rails `/up` endpoint might produce:

- Status: `Passed`.
- Message: `HTTP 200`.
- Duration: `42 ms`.

A Prometheus-based check could produce the same normalised result structure even though its underlying measurement is stored externally.

A Check Result is an operational snapshot. It is not intended to replace the underlying time-series metrics or log records.

K9Ops should retain enough result history to understand changes and support troubleshooting, subject to configurable retention.

### 8.6 External probes and monitoring locations

K9Ops must support monitoring from different locations and execution perspectives.

This is necessary because a resource may report healthy locally while remaining inaccessible to its actual users.

Monitoring locations may include:

- The K9Ops control plane.
- A local collector or execution worker.
- A remote probe.
- An external monitoring endpoint.

External probes may evaluate:

- Public HTTP and HTTPS endpoints.
- DNS resolution.
- Network connectivity.
- External API availability.
- End-to-end service behaviour.

The monitoring location and execution context must be retained with the Check Execution and its result.

Monitoring locations are distinct from Environments. A production Environment can be monitored from multiple locations, and a testing Environment may be monitored from a developer workstation.

The initial implementation may use a small number of execution locations without requiring a distributed probe infrastructure.

### 8.7 Health assessments

Health is an assessment, not an intrinsic property of a resource's identity. For a Resource it is derived from observations, check results and applicable policies; for an Environment or Herd it is derived from Resource and Herd memberships (§3.5). In the read-only MVP no Resource Relationship is traversed by a health assessment; member Herd health propagates through membership (§3.4).

Initial operational health states:

- **Healthy:** operating as expected.
- **Degraded:** operating with limitations or warnings.
- **Critical:** an important operational failure or unacceptable condition exists.
- **Unreachable:** a resource expected to be reachable cannot be reached.
- **Unknown:** insufficient or unavailable information, including an Environment configured as unreachable by design.

Unexpected `Unreachable` resource health is distinct from `Unknown` but contributes as `Unknown` to Environment and Herd health roll-ups. Criticality (§3.5) determines the effect of that uncertainty: a `Critical` membership that is `Unreachable` or `Unknown` degrades its Environment, except that an ungrounded membership cycle remains `Unknown` (§3.4). Uncertainty never rolls up as `Healthy`.

A resource in an `UNREACHABLE_LOCAL` Environment is not unexpectedly unreachable; active probes are skipped and its health remains `Unknown`.

Health assessments must explain their underlying reasons.

**Reachability is reported beside aggregate health.** Resource health may be `Unreachable`, because for a single resource the failure to answer is itself the observed condition. Environment and Herd health have no `Unreachable` state: an aggregate cannot be "unreachable", only more or less well understood. An unreachable member contributes uncertainty, whose effect depends on its membership criticality; in particular, a `Critical` membership makes its Environment `Degraded` rather than `Unknown` when no more severe condition applies, except in an ungrounded membership cycle (§3.4, `DATA-MODEL.md` §6.3). The operator can still see the member's reachability separately.

A resource with no configured checks is not automatically unhealthy. Its health may remain unknown or be assessed using other available information and applicable policies.

Missing or stale monitoring information must not be silently interpreted as healthy.

The health of a dependency and the health of a consumer are not necessarily identical.

For example, an external API may be operational while an application cannot authenticate against it.

A provider may also be available while the application cannot use it because its quota has been exhausted. These are different operational conditions and should be represented separately. That distinction is also why no assessment derives one from the other: a dependency's condition is reported beside its consumers rather than folded into them, and the evidence that a specific consumer can use it comes from an observation of that consumer — a Check — not from the dependency's state.

Herd and Environment health must take into account their operational context, relevant resources, dependencies and configured Herd-level checks. They must not be calculated solely by aggregating every component's status without considering relevance and impact. In the read-only MVP, that relevance is expressed by the criticality carried by each Resource or Herd membership (§3.5); role describes the nature of the participation and does not affect the assessment.

### 8.8 Independent operational dimensions

Operational health, security and maintenance status must not be collapsed into one status.

A resource may be:

- Operationally healthy but exposed to a critical vulnerability.
- Operationally healthy but significantly outdated.
- Degraded due to performance while fully patched.
- Operationally unknown because monitoring is unavailable or the Environment is local-only.
- Operationally healthy but approaching an important quota or budget limit.

The visual interface must make these dimensions distinguishable.

## 9. Notifications

### 9.1 Definition

A Notification is a human-readable operational message indicating that an event, condition or finding deserves attention.

Notifications provide a unified way for K9Ops users to discover relevant issues across resources and Herds.

The read-only MVP persists and delivers no Notifications. This section defines the concept so that later work does not invent a conflicting one, and `DATA-MODEL.md` §9 reserves its shape. Until it is implemented, the same conditions are carried by Check results, health assessments and Findings; the deferral removes a channel, not a fact.

They may originate from:

- K9Ops itself.
- A failed or degraded Check.
- Security or maintenance findings.
- Resource discovery or lifecycle changes.
- Failed maintenance operations.
- External monitoring and observability systems.
- External alerts, such as Prometheus Alertmanager notifications.
- External service or provider integrations.
- Other integrated services.

A notification is distinct from an Observation, Check Result or Health Assessment.

A Check Result records the outcome of an evaluation. A Notification communicates that an event or condition deserves attention.

Not every observation or check result must generate a notification.

### 9.2 Notification content

A Notification may include:

- A unique identifier.
- A title.
- A human-readable message.
- A timestamp indicating when the event occurred or was received.
- Severity.
- Source or originating integration.
- Associated resource, if applicable.
- Associated relationship, if applicable.
- Associated Herd or Environment, if applicable.
- An optional reference to the originating event or finding.
- An optional link to further information or investigation.

Initial notification severity levels may include:

- **Information:** relevant information without an immediate concern.
- **Warning:** a condition requiring attention or investigation.
- **Critical:** an important condition requiring prompt attention.

Notification severity is independent of resource health. A notification does not automatically change the health assessment of its associated resource.

### 9.3 Notification lifecycle

Notifications must distinguish between operational status and individual user awareness.

The shared operational lifecycle may include:

- **Open:** the condition has been reported and has not been acknowledged or resolved.
- **Acknowledged:** an operator has taken responsibility for investigating or handling the condition.
- **Resolved:** the underlying condition is considered resolved.

Read status is tracked separately for each user.

Reading a notification does not acknowledge it, and acknowledging a notification does not resolve the underlying condition.

The system must allow multiple users to have independent read states for the same notification.

### 9.4 Notification association and visibility

Notifications should be associated with the most relevant resource, relationship, Herd or Environment whenever that association is known.

Users should be able to discover notifications through:

- A global notification inbox.
- A Herd's operational view.
- A resource's detail view.
- Relevant relationship or Environment views.

Notifications without a known resource association must still be representable, for example when an external integration reports a system-wide incident.

### 9.5 Deduplication and correlation

Repeated reports of the same underlying condition should not unnecessarily overwhelm users.

K9Ops should progressively support notification deduplication and correlation.

For example, repeated Prometheus alerts concerning the same resource and condition may be grouped or updated rather than generating an unlimited number of independent notifications.

More advanced grouping and correlation belong to the same deferred capability. Notifications do not, by themselves, imply a complete incident-management system.

Notification is a product capability and is deferred; incident management is outside the domain. Escalation policies, on-call rotations, paging, delivery guarantees and SLA tracking are not modelled here and are not intended to be (`VISION.md` §9).

## 10. External Observability Integrations and Dashboards

### 10.1 Integration philosophy

K9Ops complements specialised observability platforms.

It must not attempt to replace established systems responsible for collecting, storing and visualising high-volume telemetry.

K9Ops provides an operational context that connects its canonical resource model with information held in external systems.

Potential integrations include:

- Prometheus-compatible metrics backends.
- Grafana dashboards.
- Prometheus Alertmanager or equivalent alert sources.
- OpenSearch-compatible log backends.
- OpenTelemetry-compatible telemetry pipelines and tracing systems.
- External monitoring and probing services.
- Other monitoring and observability providers.

The domain model must remain independent of any particular observability product.

### 10.2 Telemetry ownership and persistence

Raw metrics, logs and traces should remain in specialised observability backends.

K9Ops should not become the primary storage engine for high-volume telemetry.

Its own operational persistence should focus on information such as:

- Resource inventory and relationships.
- Check definitions and executions.
- Normalised Check Results.
- Selected Observations and operational events.
- Notifications.
- Security findings.
- Maintenance operations.
- Health Assessments.
- References and metadata needed to correlate external telemetry with resources.

Whether K9Ops should ever query external telemetry systems to evaluate checks, explain resource health or provide contextual information remains open.

The read-only MVP does not. It retains references and metadata only: it holds no backend credential and issues no backend query, so an unreachable backend cannot change an assessment (`VISION.md` §4.3). A later phase that needs to query must first define which Check kind or view issues the query, which credentials it may use, and how the execution stays read-only. A Check that evaluates a backend query (§8.2) is a Check like any other, governed by its own registered contract and owning its own credential and query shape; an Observability Source never does. The distinction is what keeps the reference a reference.

It should retain references and relevant metadata rather than unnecessarily copying complete telemetry datasets.

### 10.3 External alerts

External monitoring systems may send alerts or events to K9Ops.

K9Ops should be able to:

- Receive and interpret external alert information.
- Associate it with canonical resources and Herds where possible.
- Normalise its severity and message for presentation.
- Create or update Notifications.
- Preserve the originating source and reference.

An external alert may generate a Notification directly without requiring a corresponding K9Ops Check.

No alert ingestion path exists in the read-only MVP: the only destination for an external alert is a Notification, and Notifications are not persisted until their phase is opened (§9.1). In the MVP the equivalent signal is a Check whose result expresses the same condition. Ingesting alerts without a Notification would not be a useful intermediate state, because the alert would have nowhere to surface.

### 10.4 Dashboard associations

Users should be able to associate external dashboards and telemetry pages with relevant Herds and resources.

A Dashboard Association is a reference to a dashboard or telemetry page managed by an external observability platform. It is not itself a dashboard implementation or a duplicate resource.

An association may include:

- A display name.
- An observability provider or platform.
- A dashboard URL or external identifier.
- An associated Herd or resource.
- Optional parameters or contextual variables.
- Descriptive metadata.

A Herd may have multiple associated dashboards, and a resource may have its own specialised dashboards.

The initial implementation may use manually configured URLs. In the read-only MVP, an association is an operator-maintained link with a display name, provider and reference; it carries no live query or polling behaviour. Structured telemetry source references remain Resource-scoped.

The model should allow deeper integrations later, including provider-aware dashboard identifiers and contextual links that pass resource or Environment filters.

K9Ops should not require users to create, maintain or configure their dashboards within K9Ops. Dashboard design and telemetry visualisation remain the responsibility of the external platform.

## 11. Security and maintenance state

K9Ops must make security and maintenance information available as distinct operational dimensions.

In the MVP, operators define Check conditions and thresholds, and external conclusions may be supplied by an operator or registered integration. K9Ops does not scan Resources for security problems, match components against an advisory database or perform its own vulnerability analysis. An operator-supplied SBOM is retained as a snapshot with provenance and component inventory; Findings established from it cite that evidence (`VISION.md` §4 and `M-18`).

Examples include:

- Available operating system updates.
- Vulnerability findings.
- Dependency security findings.
- Outdated software versions.
- Expiring certificates.
- Expiring domains and licences.
- Configuration drift.
- Unsupported software.
- Approaching resource or service limits.
- Pending maintenance operations.

A resource may have multiple findings with different severity, relevance and remediation status.

Findings may originate from Checks, integrations, discovery or security intelligence sources.

A finding must remain attributable to the evidence that established it. When the evidence is a Check result or an SBOM snapshot, the finding cites that evidence, so a conclusion can always be read against the observation — or the software composition — it was derived from. Evidence ageing does not retract a finding, but it does qualify its currency: a finding established from a superseded or stale snapshot must be visible as such rather than presented as current.

A finding must be associated with a specific Resource. Its lifecycle and remediation status must remain distinct from the health of that resource.

A condition that affects several Resources is represented as one finding per affected Resource, correlated by a shared fingerprint so that they can be recognised, counted and remediated as a single issue. A finding is never left without a Resource: if the affected Resource cannot be identified, the finding is not recorded as a resource finding.

For example, a certificate nearing expiration may be a warning even while all current connections are functioning correctly.

An exhausted API quota may become a critical operational finding even though the external provider itself remains healthy.

### 11.1 Finding severity

Findings carry a severity describing how urgently the condition should be addressed:

| Severity | Meaning |
| --- | --- |
| `CRITICAL` | Operational continuity or security is already compromised or is about to fail; immediate action is required. |
| `HIGH` | A significant exposure or a failure likely within the near term; action is expected soon. |
| `MEDIUM` | A real but non-urgent weakness or an approaching limit; action should be planned. |
| `LOW` | A minor improvement or hardening opportunity with no immediate operational effect. |
| `INFO` | Context only; nothing to remediate. |

Severity is an attribute of the finding and is independent of the health state of the Resource it concerns. A Resource may be `Healthy` while carrying a `HIGH` finding, and a `CRITICAL` finding does not by itself change resource health — it describes urgency, not observed state. Severity also does not grant authorisation: a `CRITICAL` finding still requires an approved, controlled operation to be remediated (§11, §10).

Severity is not criticality (§3.5). Criticality describes how much a Resource matters to its Environment; severity describes how urgently a finding about that Resource should be addressed. A trivial resource can carry a `LOW` finding; a `Critical` resource can be `Healthy` with no findings at all.

After the read-only MVP, K9Ops may progressively support the maintenance lifecycle:

1. Discover and inspect.
2. Identify outdated, vulnerable or constrained resources.
3. Assess impact and remediation options.
4. Plan maintenance (optionally validating in `staging` before `production`).
5. Obtain required approval.
6. Execute controlled operations.
7. Verify the result.
8. Record the outcome and any recovery action.

The existence of a vulnerability, available update or operational finding does not automatically authorise an operation.

Notifications may be generated when important security, maintenance or capacity conditions are detected.

## 12. Backup domain

Backup is a first-class, long-term domain concept, not merely a property of a server or a generic monitoring check. A dedicated backup domain is not an MVP capability.

In the MVP, an operator may represent a backup as a Resource and define Checks for the backup
conditions and thresholds that matter to them, provided a suitable registered Check kind is
available. Such Checks do not require a dedicated backup domain and establish only what their
evidence supports; recoverability requires evidence of a successful restore verification.

K9Ops should initially integrate with existing backup solutions rather than implement its own backup engine.

The domain model should distinguish:

- **Backup system:** the software or service performing backups.
- **Backup policy:** what must be backed up, when and under which retention rules.
- **Backup source:** the resource or data being protected.
- **Backup destination:** the storage location or repository.
- **Backup job:** a defined backup operation.
- **Backup execution:** an individual run and its result.
- **Restore operation:** an attempt to recover protected data.
- **Restore verification:** evidence that recovery is possible and successful.

Backup health must not be inferred solely from the health of the source server or destination.

A successful backup execution does not necessarily prove that the resulting data is recoverable.

K9Ops should progressively support:

- Monitoring backup execution and failures.
- Monitoring repository availability and capacity.
- Retention-policy compliance.
- Backup integrity verification.
- Restore testing and verification.
- Orchestration of backup policies and operations through integrations (later phase).

Backup policies and executions must be associated with the resources and data they protect.

## 13. Discovery and resource lifecycle

Resources may be created manually, discovered automatically or introduced through integrations.

In the MVP, operators describe Resources and Relationships directly or import a reviewed inventory document; automatic discovery of the system or topology is not required (`OUT-05`). Read-only inspection of a registered Resource remains in scope. Automatic discovery may complement inventory in a later phase and must not itself grant Herd membership or management authority.

If introduced, discovery should accommodate heterogeneous environments, including:

- SSH-based Linux inspection.
- Docker.
- Kubernetes APIs.
- Monitoring systems and exporters.
- Network integrations.
- External service APIs.
- Security and lifecycle information providers.
- Other domain-specific integrations.

Discovery must preserve provenance and support reconciliation with existing canonical resource identities and persisted resource identifiers.

Discovery, if introduced, must not be restricted to physical or software infrastructure. Integrations may discover or update external services, quotas, certificates, provider accounts and other operationally relevant entities.

K9Ops must distinguish between:

- Resource creation.
- Discovery.
- Updates to resource attributes.
- Changes in relationships.
- Changes in operational observations.
- Temporary disappearance.
- Permanent removal or decommissioning (including ephemeral Environment teardown).

Temporary disappearance must preserve the canonical resource, its memberships and relationships.

Decommissioning is explicit and does not itself erase history; physical deletion is a separate, controlled retention or administrative action.

### 13.1 Durable and ephemeral resources

The prohibition on deleting a resource because it was not observed applies to **durable** resources: anything whose absence is genuinely informational, from a physical host to a certificate slot to an API quota.

**Ephemeral** resources are different in kind. A Kubernetes pod, a container instance or a short-lived job exists for minutes or hours and is replaced rather than repaired. Requiring an operator to decommission each one would make the inventory grow without bound and would bury the durable resources it describes. Ephemeral resources are therefore deleted automatically once they have not been observed for a bounded retention window, so that a vanished instance is treated as removed rather than as an unresolved uncertainty.

This carve-out is scoped by resource type, not decided per discovery run. A type is ephemeral only when its instances are by nature short-lived and replaceable; every other type is durable and keeps the default protection against deletion by absence. Because the retention window is an operational policy rather than a domain rule, its duration is set by the deployment and recorded in the data model.

Ephemeral runtime instances must not cause unnecessary duplication of stable logical resources.

Users must be able to review and resolve uncertain identity matches.

## 14. Graphical representation and saved views

### 14.1 Graph as a primary interface

The operational graph is a central K9Ops interface.

It represents Resources, their Relationships and Herd memberships while allowing users to understand different operational perspectives. Herd membership cycles must remain navigable without unbounded traversal.

The graph is not restricted to one hierarchy, one technical viewpoint or one category of infrastructure.

It should provide a clear operational snapshot of the components belonging to a Herd and help users identify which components require attention.

### 14.2 Multiple perspectives

The same underlying domain graph may be presented through different views:

- Application architecture.
- Infrastructure topology.
- Physical and network topology.
- Runtime and container topology.
- Dependency topology.
- External-service and provider dependencies.
- Environment comparison (e.g., `staging` vs. `production`).
- Operational overview.
- Maintenance and security overview.
- Resource consumption and service-limit overview.

A view is a projection of the underlying domain model, not a separate copy of the infrastructure.

### 14.3 Saved graphical views

Saved graphical views are a later-phase capability; the interactive topology itself is an MVP capability.

Users should be able to create and save graphical views.

A saved view may contain:

- Selected resources and relationships.
- Filters and visibility rules (including Environment filters).
- Grouping and layout.
- Abstraction level.
- Expanded or collapsed components.
- Presentation and visual overrides.

Views reference canonical resources rather than duplicating them.

Presentation choices must not alter the underlying resource identity or infrastructure relationships.

### 14.4 Progressive disclosure and abstraction

Users must be able to navigate from high-level logical components to implementation details.

For example:

`Customer Portal → Web Application → Container → Host`

The level of detail should be selectable according to the task and context.

The interface should support filtering, grouping, semantic zoom, expand/collapse and drill-down to prevent complex infrastructures from becoming unreadable. Their exact MVP scope is for a feature specification.

### 14.5 Visual identity

Resource types should provide meaningful default icons and visual representations.

Resource-instance visual overrides are a later-phase capability.

Saved views may also provide view-specific presentation overrides without modifying the canonical resource.

Visual semantics must distinguish:

- Resource type and identity.
- Relationships and dependency direction.
- Operational health.
- Security findings.
- Maintenance status.
- Resource limits and consumption warnings.
- Notifications or other conditions requiring attention.

The visual language should be attractive, approachable and professional, while remaining clear and consistent.

### 14.6 Contextual operational information

Graphical views should make relevant operational information accessible without turning the graph into a replacement for specialised dashboards.

For example, selecting a resource may expose:

- Its current health assessment.
- Its configured checks and latest results.
- Relevant observations and recent changes.
- Its open notifications.
- Relevant security and maintenance findings.
- Resource limits, quotas or consumption information.
- Links to associated Grafana dashboards or other external tools.

The graph provides context and navigation; detailed telemetry analysis remains available in the specialised systems.

## 15. AI-assisted operations

### 15.1 Purpose and positioning

AI is an optional capability intended to augment the operator's understanding and productivity.

It should help users create, configure, interpret and investigate operational checks and information.

AI must not become a mandatory component of the K9Ops architecture or a prerequisite for observing resources, executing checks, assessing health or generating notifications.

Core monitoring and health assessment must remain deterministic, testable and functional without an AI provider.

The MVP provides reusable prompt templates for an operator's own local or external assistant to draft a JSON inventory of Herds, Resources and Relationships (`M-19`). K9Ops validates the untrusted document and presents it for review before import, rejecting invalid or unknown references. The format is also usable without AI and import must not grant credentials or management authority beyond the importing user's authority.

### 15.2 AI-assisted Check creation

K9Ops should make it easier to create checks for resources and conditions that are not covered by built-in templates.

Prompt templates for generating Check implementations that K9Ops executes are deferred beyond the MVP (`OUT-09`). In a later phase, such templates may help an operator use their own assistant to propose an implementation for review and integration.

These prompts may include:

- The resource type and relevant attributes.
- The operational condition the user wants to evaluate.
- The expected check interface and result format.
- Supported execution mechanisms.
- Execution environment and constraints.
- Security and permission requirements.
- Examples of existing checks or templates.
- Testing and validation expectations.

A user should be able to copy a prompt into an external or local AI assistant and request a check implementation.

For example, an operator might request a check that retrieves remaining token budget from a specific AI provider API and returns a normalised K9Ops Check Result.

The prompt should guide the AI assistant towards an implementation compatible with the K9Ops check framework rather than generating an arbitrary script with an unrelated output format.

Prompt templates are reusable assistance material, not executable checks themselves.

### 15.3 AI-generated artifacts

AI may generate or assist with:

- Check implementations.
- Check configuration.
- Resource-type definitions.
- Integration adapters.
- Test cases.
- Documentation.
- Diagnostic explanations.

Generated code and configurations must be treated as proposals.

They must be reviewed, tested and validated before being activated or trusted.

AI-generated checks must not automatically receive privileged access to infrastructure.

Their execution must follow the same permission, isolation, credential and audit requirements as any other check.

### 15.4 AI-assisted operational understanding

An operator may use their own AI assistant to interpret information available through K9Ops. Later-phase assistance must retain the boundary in §15.6 rather than connecting K9Ops directly to an AI provider.

Possible capabilities include:

- Explaining why a Herd is degraded.
- Summarising relevant notifications and findings.
- Identifying resources that may contribute to an operational problem.
- Explaining dependency impact.
- Highlighting approaching expirations or exhausted quotas.
- Explaining unusual consumption patterns.
- Suggesting investigations or additional checks.
- Comparing possible remediation approaches.

AI-generated explanations and recommendations must be distinguishable from verified observations and deterministic assessments.

AI must not invent observations or silently modify operational health, security or maintenance status.

### 15.5 AI-assisted maintenance planning

In later phases, AI may help operators:

- Understand the consequences of an update.
- Identify dependencies that may be affected.
- Compare remediation strategies.
- Prepare maintenance plans.
- Explain failed operations.
- Suggest verification or recovery steps.

AI assistance does not constitute approval or authorisation.

All consequential operations remain subject to K9Ops permissions, management authority, applicable policies and explicit approval requirements.

### 15.6 AI providers and data protection

The operator may choose a local or external AI assistant. K9Ops does not call an AI provider, hold its credentials or send it operational data for assistance.

Users must retain control over which provider is used and which information is shared.

Infrastructure credentials, private keys, access tokens and other secrets must never be exposed to AI providers.

The operator decides what information to share; context supplied to an AI provider should be limited to the information required for the requested task.

AI capabilities must remain optional, and failure or unavailability of an AI provider must not affect core monitoring and operational functions.

## 16. Self-observation

K9Ops must be able to monitor its own infrastructure and operational dependencies.

An initial installation should create a system-managed Herd representing the K9Ops deployment.

This Herd may include:

- K9Ops application components.
- Hosting servers and virtual machines.
- Kubernetes clusters and workloads.
- Databases and monitoring systems.
- External connectivity services.
- AI providers and other external dependencies, where relevant.
- Backup infrastructure.
- Other operational dependencies.

The system-managed Herd should use the same domain model as user-created Herds.

Self-observation must not become a prerequisite for recovery: K9Ops should not depend exclusively on its own availability to detect or recover from its failure.

## 17. Validation scenarios

The following real-world scenarios validate the long-term model; they are not a commitment that every example or integration is available in the MVP.

### 17.1 K9Ops Herd

K9Ops monitors itself and its supporting infrastructure:

- Tailscale external service and local connectivity components.
- MacPro physical server running Debian 13.
- K9Ops Kubernetes cluster.
- Prometheus, Grafana and other monitoring workloads.
- Backup systems, repositories and executions.
- Relevant external service dependencies.

Monitoring must cover physical health, operating system maintenance, Kubernetes health, workload availability, versions, external connectivity and backup reliability.

K9Ops should provide an operational overview of these components while allowing detailed metrics, logs and dashboards to remain in their specialised systems.

### 17.2 OnlineTri Herd

A long-running PHP website hosted on traditional Linux infrastructure across Environments (`testing` on developer machine, temporary `staging`, and `production`):

- Physical Debian 13 server (`production`).
- Nginx reverse proxy.
- Apache application server.
- Fail2Ban.
- MySQL service and databases.
- Remote backup server, which also hosts another application's primary infrastructure.

Monitoring must cover server health, operating system updates, service availability, database health, HTTP accessibility, security and backup reliability.

Users should be able to define checks such as:

- HTTP availability of the website.
- Application health endpoint.
- Database connectivity.
- Disk space and SMART health.
- Availability of relevant services.
- Certificate validity and expiration.
- Domain expiration where relevant.

Notifications may be generated for failed checks, outdated packages, security findings or external alerts.

The Herd should provide contextual links to its Grafana dashboards where configured.

### 17.3 ProSite Herd

A modern Rails application deployed using Kamal:

- One VPS.
- Docker runtime.
- Web application container.
- PostgreSQL container.
- Redis container.
- Sidekiq container.

Monitoring must cover the VPS, runtime, application, database, cache, background processing, software versions and dependencies.

Users should be able to define checks appropriate to the application, such as HTTP availability, database connectivity and background-processing health.

### 17.4 Ping Herd

A modern Rails application deployed using Kamal:

- One VPS.
- Docker runtime.
- Web application container.
- PostgreSQL container.
- Redis container.
- Cloudflare Turnstile external service.
- DeepSeek external API.
- Mammouth AI external API.

Monitoring must cover the application and its runtime, infrastructure health, external API availability, latency, errors and integration failures.

Checks may evaluate the application's own health endpoint, the availability of external providers and the application's ability to use those providers successfully.

Where provider usage limits or budgets are exposed, they should be representable as Resources or Observations and monitored through appropriate Checks.

### 17.5 Cross-Herd resources

The scenarios explicitly require resources to be shared across Herds and Environments.

For example, a physical backup server may be:

- A dependency of OnlineTri (`production`).
- The primary hosting infrastructure of another application.
- Monitored by K9Ops through a single canonical resource.

The domain model must support these relationships without duplication or artificial ownership constraints.

A Herd can also be a member of another Herd. If two Herds contain each other, their health assessment must terminate, propagate independently observed member health according to criticality, and remain `Unknown` when the cycle has no independent Resource evidence (§3.4).

### 17.6 External observability

The scenarios must also validate the separation between K9Ops and specialised observability tools.

In the MVP, an operator can associate a Grafana dashboard or telemetry page with the OnlineTri Herd and follow that link to investigate, without K9Ops querying the backend.

A later-phase example could include:

- Prometheus collects server and application metrics.
- Grafana provides dashboards for the OnlineTri Herd.
- Prometheus Alertmanager reports a critical resource alert.
- K9Ops associates the alert with the relevant canonical resource.
- A Notification becomes visible in the relevant Herd.
- An operator follows the associated Grafana dashboard link to investigate.

K9Ops provides the operational context and notification workflow without taking ownership of the underlying metrics or dashboard implementation.

### 17.7 Non-traditional operational resources

The model must also support operational conditions that are not conventional infrastructure monitoring.

For example, a Herd using an external AI provider may include:

- An AI provider account or service.
- A model endpoint.
- A monthly token budget or usage allocation.
- An API rate limit.

The operator may configure checks to:

- Verify that the provider API is available.
- Verify that the application can authenticate and obtain a response.
- Monitor remaining monthly token budget.
- Detect consumption approaching a defined threshold.
- Detect rate-limit conditions or changes in provider availability.

The provider's availability and the application's remaining budget are distinct operational conditions. The provider may be healthy while the application cannot use it because its quota has been exhausted.

Likewise, an expiring certificate may be represented as a Resource with a time-based Check, independently of the server hosting the application that uses it.

These scenarios validate that K9Ops is not limited to physical infrastructure, software processes or conventional monitoring metrics.

### 17.8 AI-assisted Check creation

After the MVP, the model may support an operator who wants to monitor a resource or condition for which K9Ops has no built-in Check template (`OUT-09`).

For example:

- The operator registers an external provider account or API quota as a Resource.
- The operator describes the condition to monitor.
- K9Ops provides a contextual prompt template.
- An AI assistant generates a proposed check implementation.
- The operator reviews and tests the implementation.
- The Check is configured and executed using the normal K9Ops check framework.
- Results are normalised and displayed like any other Check Result.

AI is used to assist with creating the check, not to determine its result at runtime.

## 18. Guiding principles

The following principles guide future domain and architecture decisions:

1. Model what exists and what matters operationally, not just what can currently be monitored.
2. A Resource must not need to be discovered before it can be modelled.
3. A Resource must not be restricted to conventional infrastructure or a predefined technical category.
4. Distinguish identifiable Resources from the Observations and measurements describing them.
5. Do not confuse logical architecture with physical or runtime implementation.
6. Do not duplicate resources to represent different operational contexts or Environments.
7. Do not confuse ownership, dependency, observability and management authority.
8. Do not assume that every resource can be managed.
9. Do not assume that every resource needs a configured Check.
10. Do not constrain Checks to a particular technology, measurement type or execution mechanism.
11. Do not confuse Check definitions, templates, executions, results, observations, assessments and Notifications.
12. Do not infer end-to-end service health solely from component health.
13. Do not treat backup success as proof of recoverability.
14. Preserve native technology concepts while providing a common domain model.
15. Keep the underlying domain independent from graphical presentation and integration technologies.
16. Do not rebuild specialised observability systems when integration provides the required capability.
17. Keep operational information accessible and understandable through Herds and their resources.
18. AI-generated code and recommendations are proposals, not trusted operational facts or authorisations.
19. Core monitoring, health assessment and security controls must remain deterministic and functional without AI.
20. Keep the platform manageable by a technically proficient single operator as its capabilities evolve.

Above all of these sits the guiding principle of the project:

_Know what you operate. Understand how it connects. See what needs attention. Maintain it with confidence._
