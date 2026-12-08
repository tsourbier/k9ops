# K9Ops Domain Model

**Version:** 0.8
**Status:** Working draft
**Project:** K9Ops — Infrastructure under control. Observe. Protect. Maintain.

**Changelog (v0.8):** Adds membership criticality vocabulary (§3.5), clarifies the MVP scope
of dependency-aware health (§8.6), records an explicit ephemeral-instance retention carve-out
(§4.2), and introduces the finding-severity vocabulary used by the data model (§11). No
existing principle, entity, relationship or status is removed or redefined.

## 1. Purpose

This document defines the conceptual domain model of K9Ops.

It establishes the vocabulary, entities, relationships and fundamental principles used to represent heterogeneous infrastructure, its operational state and its lifecycle.

The model is deliberately technology-independent. It must accommodate traditional infrastructure, modern cloud-native environments, external services and resources that have not yet been discovered or fully described.

K9Ops complements specialised observability tools rather than replacing them. Its purpose is to provide a coherent operational view of the components belonging to each Herd, their relationships, their status and the issues requiring attention.

K9Ops is not intended to become a replacement for metrics, logging, tracing or dashboard platforms. It integrates with these systems and correlates their information with its own resource model.

This is a conceptual model, not a database schema or implementation specification.

The MVP is read-only with respect to managed infrastructure. State-changing maintenance,
user-defined resource and relationship types, and backup orchestration are later-phase
capabilities. The concepts below describe the longer-term domain unless explicitly marked as
MVP scope.

## 2. Fundamental principles

The K9Ops domain model is built around the following principles:

1. **Graph-based:** infrastructure is represented as a graph of resources and typed relationships, not as a rigid hierarchy.
2. **Technology-independent:** different technologies share a common conceptual foundation without losing their native characteristics.
3. **Extensible:** users can define their own resource types and relationships.
4. **Progressively refinable:** resources can be modelled conceptually before their implementation is known, and refined over time.
5. **Canonical identity:** a resource has one identity in K9Ops, even when referenced by several Herds or discovered through different integrations.
6. **Separation of concerns:** identity, ownership, dependency, observability, management authority and operational state are distinct concepts.
7. **Operationally meaningful:** the model must support monitoring, security assessment, maintenance and controlled operations, not merely inventory.
8. **Human-controlled:** potentially disruptive operations require explicit authorisation and appropriate safeguards.
9. **Observability integration:** K9Ops complements specialised observability systems and must not unnecessarily duplicate their responsibilities or data.
10. **Configurable monitoring:** users determine which operational conditions matter for their resources, Herds and relationships.

## 3. Herds and Environments

### 3.1 Definition

A Herd is a logical operational scope grouping resources and their relationships around a meaningful operational context.

A Herd may represent:

- An application or service.
- A product or project.
- A shared infrastructure.
- An operational system, including K9Ops itself.

A Herd provides a context for understanding dependencies, assessing health, identifying risks, receiving notifications and managing resources.

A Herd is not simply a collection of resources. It provides the operational context in which those resources are understood and monitored.

### 3.2 Environments within a Herd

A single Herd may span multiple operational **Environments** (for example, `testing`, `staging`, and `production`, or temporary preview environments) without duplicating the Herd's identity or shared resources.

Environments have distinct characteristics:

- **Lifecycle and permanence:** Environments may be long-lived (such as `production`) or ephemeral (such as temporary `staging` or validation environments that are provisioned and torn down). Tearing down an ephemeral environment archives its environment-specific bindings without destroying canonical shared resources or historical audit records.
- **Operational context:** Environments distinguish deployment and operational contexts, such as testing, staging and production.
- **Reachability posture:** Environments may differ in whether the K9Ops control plane can actively reach or probe them. For example, a `testing` Environment running on a developer workstation may be unreachable by design (`UNREACHABLE_LOCAL`), whereas `staging` and `production` may be directly reachable (`DIRECT_REACHABLE`) or report observations through a push-based integration.
- **Change-control and promotion boundaries:** Environments act as safety boundaries for configuration updates and maintenance operations. Changes can be validated in lower environments (such as `staging`) before being promoted to `production`.

An Environment describes where a system operates and its reachability posture from the K9Ops control plane. This does not define where a Check executes or which network perspective it evaluates. These remain separate concepts: Environment reachability describes whether K9Ops can actively reach or probe the Environment; a Check Execution location describes where the check runs; and its execution perspective describes the viewpoint from which behaviour is evaluated.

### 3.3 Herds are not ownership boundaries

A Herd does not imply ownership or exclusive control over its resources.

A Herd or Herd Environment may depend on:

- Resources managed by another Herd.
- Shared physical or virtual infrastructure.
- Services operated by another team.
- External providers and third-party APIs.
- Resources that K9Ops can observe but cannot manage.

A resource may therefore be relevant to multiple Herds or multiple Environments within a Herd without being duplicated.

### 3.4 Herd responsibilities

A Herd (and each of its Environments) provides a context for:

- Resource organisation and discovery.
- Dependency analysis.
- Health assessment.
- Configurable operational checks.
- Security and maintenance visibility.
- Notifications and operational follow-up.
- Access to relevant external observability dashboards.
- Operational views and reporting.
- Controlled maintenance operations and cross-environment change promotion.

Herd and Environment health must reflect the operational context, including the impact of dependencies and configured checks, rather than simply aggregating raw component states. In the read-only MVP, health is rolled up from active resource memberships; dependency-aware health is a later-phase capability. Archived and `UNREACHABLE_LOCAL` Environments do not contribute to Herd health. All other active Environments, including testing, staging, production and custom Environments, contribute. An unexpected resource `Unreachable` state remains distinct from `Unknown` but contributes as `Unknown` to Environment and Herd roll-ups. Production is preferred when choosing a primary explanation, but must not hide a more severe health state in another reachable Environment. If no Environment contributes, Herd health is `Unknown`. An unreachable local Environment must not generate a false critical incident merely because live probes cannot reach it.

A Herd may have its own checks to evaluate end-to-end behaviour or conditions that cannot be represented by the health of individual resources. This remains a longer-term capability; the MVP associates Checks with resources only.

A resource does not need to be actively monitored to belong to a Herd or appear in its topology.

### 3.5 Membership relevance and criticality

A resource's relevance to a Herd or Environment is expressed as a **criticality** on the membership, not on the resource itself. The same canonical resource may be `Critical` to one Herd and `Optional` to another without duplication.

- **Critical:** failure or degradation has immediate operational impact on the Herd or Environment.
- **Important:** failure degrades the operational scope but does not make it unusable.
- **Optional:** failure has limited operational impact.

Criticality is the domain vocabulary for "relevance and impact" (§8.6) and drives Environment and Herd health roll-up (§3.4). An `Optional` resource never makes an Environment `Critical`.

## 4. Resources

### 4.1 Definition

A Resource represents an identifiable component, service or logical entity relevant to infrastructure operations.

Examples include:

- Physical servers, switches, routers and storage devices.
- Virtual machines, hypervisors and virtual networks.
- Kubernetes clusters, nodes, namespaces, workloads and pods.
- Docker engines, containers and images.
- Applications, microservices, APIs and system services.
- Databases, caches, message brokers and storage repositories.
- DNS services, SaaS platforms and external APIs.
- Logical or conceptual components that have not yet been implemented.

Resources are first-class entities regardless of whether they are discovered automatically, created manually or provided by an integration.

### 4.2 Resource identity

Every resource has a canonical identity within K9Ops.

A resource may have:

- A unique internal identifier.
- A resource type.
- A human-readable name.
- Descriptive metadata.
- Technology or provider information.
- External identifiers.
- Lifecycle information.
- Associated capabilities.
- Observations and operational assessments.
- Discovery and provenance information.

External identifiers help reconcile resources discovered through different integrations.

Ephemeral resources, such as Kubernetes pods and containers, require identity strategies that distinguish a logical workload from individual runtime instances.

Recreated runtime instances must not automatically be interpreted as entirely new logical services.

Ephemeral runtime instances (for example, Kubernetes pods) may be retained as their own resources for observability. They are subject to an explicit ephemeral-retention policy: absence from discovery does not decommission a logical workload, and stale runtime instances may be physically removed by a controlled retention procedure distinct from ordinary lifecycle transitions. This is the only carve-out from the rule that discovery absence does not delete a resource (§4.6), and it is limited to resource types explicitly declared ephemeral.

### 4.3 Resource categories

Categories provide descriptive classification, not a mandatory inheritance hierarchy.

Initial categories include:

- **Conceptual:** logical components, applications and services.
- **Physical:** servers, network equipment, storage and hardware.
- **Virtual:** virtual machines, hypervisors and virtual networks.
- **Runtime:** containers, Kubernetes resources and processes.
- **Application:** applications, microservices, APIs and system services.
- **Data:** databases, caches, brokers and repositories.
- **External:** third-party services, SaaS platforms and external APIs.

A resource may have additional classifications or technology-specific attributes.

### 4.4 Extensible resource types

User-defined resource types are a later-phase capability. The MVP uses the fixed core resource
types supported by its persistence model.

K9Ops cannot anticipate every resource users may want to monitor.

Resource types must therefore be extensible.

A resource type definition should support:

- A stable type identifier.
- A display name and description.
- A category.
- Optional technology or provider information.
- An attribute schema.
- Default visual representation.
- Permitted relationship types.
- Declared capabilities.
- Optional discovery and management integrations.

In a later phase, users should be able to define custom resource types without having to write
application code.

Executable integrations and specialised operations may require adapters or plugins, but the existence of a custom resource type must not depend on them.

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

Temporary absence from discovery is not evidence of decommissioning. Reconciliation may update
observations and freshness, but must not delete the resource or its relationships or mark it
decommissioned solely because it was not found. Lifecycle changes require an explicit,
authorized action and must be audited. The ephemeral-instance carve-out in §4.2 is the only
exception, is limited to resource types declared ephemeral, and is itself a controlled
retention procedure.

Lifecycle changes are reversible; an authorized user may reactivate an inactive or
decommissioned resource without changing its canonical identity. Ordinary retirement is a soft
lifecycle transition. Physical deletion is reserved for controlled retention or administrative
procedures and must not cascade away historical relationships.

## 5. Relationships

### 5.1 Definition

A Relationship describes a meaningful connection between two resources.

Relationships are first-class domain concepts, not merely visual links.

The infrastructure model is a graph, allowing:

- One-to-many and many-to-many relationships.
- Shared resources.
- Cross-Herd and cross-Environment dependencies.
- Multiple levels of abstraction.
- Cyclic dependencies where they exist in reality.

A resource must not be constrained to a single parent.

### 5.2 Relationship types

Initial relationship types may include:

| Relationship        | Meaning                                                 |
| ------------------- | ------------------------------------------------------- |
| `contains`          | A resource contains another resource                    |
| `hosts`             | A resource hosts another resource                       |
| `runs`              | A resource runs another resource                        |
| `deployed_on`       | A resource is deployed on another                       |
| `depends_on`        | A resource requires another resource                    |
| `communicates_with` | Two resources communicate                               |
| `routes_to`         | Network traffic is routed towards a resource            |
| `exposes`           | A resource exposes a service or endpoint                |
| `backs`             | A resource provides backing infrastructure or storage   |
| `realized_by`       | A conceptual resource is implemented by other resources |

The long-term model supports extensible relationship types. The MVP uses the fixed relationship
types supported by its data model. User-defined types and additional types such as
`deployed_on`, `communicates_with` and `exposes` are later-phase capabilities.

A relationship may include:

- Source and target resources.
- Type and direction.
- Descriptive metadata.
- Validity and lifecycle information.
- Provenance.
- Optional operational context.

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
- A resource may expose metrics through Prometheus without K9Ops having direct access to its underlying telemetry.

K9Ops must distinguish between its own capabilities and capabilities provided by external integrations.

### 7.2 Controlled operations

K9Ops must distinguish between observing a resource and operating on it. The MVP provides
read-only observation; the operations described here are later-phase capabilities.

Operations must respect:

- User permissions and RBAC.
- Resource management authority.
- Environment scope and promotion policies.
- Applicable policies.
- Explicit approval requirements.
- Execution constraints.
- Audit requirements.

Production operations must be human-controlled by default.

Operations should be traceable through their request, authorisation, execution, outcome and verification.

Where technically possible, later-phase operations should support idempotency, recovery and
rollback. Their lifecycle is `Requested -> Approved -> Executing -> Verifying -> Succeeded`;
execution or verification failure enters `Rolling Back` when a validated compensating action is
available, ending in `Rolled Back` if it succeeds or `Failed` otherwise. Without a rollback
plan, a failed operation ends in `Failed`. Rejection and cancellation are terminal before
execution. A `Rolled Back` result means the compensating action succeeded, not that the
requested operation succeeded.

## 8. Observability, Checks and Health

### 8.1 Observations

An Observation represents information collected or received about a resource or relationship at a particular time.

Examples include:

- CPU, memory and disk usage.
- Network traffic.
- Availability and response time.
- Events and state changes.
- Software versions.
- Available security updates.
- Vulnerability findings.
- Certificate expiration.
- Configuration drift.
- Backup execution results.
- External alert information.

Observations must retain their source, timestamp and relevant collection context.

They may originate from local collectors, remote probes, external providers, exporters, APIs or integrations.

Observations are not necessarily raw telemetry records.

K9Ops may retain selected facts, normalised results, event information and references to external data. High-volume metrics, logs and traces remain the responsibility of specialised observability systems.

For example, a CPU measurement may be available through Prometheus without K9Ops storing the underlying time series. K9Ops may nevertheless use a Prometheus query result to assess a resource or generate a notification.

### 8.2 Operational checks

A Check evaluates a specific operational condition using observations, direct tests or information obtained through an integration.

Examples include:

- SSH connectivity.
- Disk space availability.
- SMART disk health.
- Debian security updates.
- HTTP endpoint availability.
- Database connectivity.
- Application response correctness.
- External API authentication and response.
- A Prometheus query evaluating resource consumption.

Checks are configurable by users.

A resource may have zero, one or multiple checks. K9Ops may provide reusable check templates, but must not impose a universal set of checks on every resource.

In the MVP, Checks are associated with resources only. Relationship-, Environment- and
Herd-scoped Checks are later-phase capabilities. The conceptual model retains these broader
associations because they are useful for end-to-end and dependency-level monitoring.

Checks may be associated with:

- **Resources:** to evaluate a particular component.
- **Relationships:** to evaluate a connection or dependency between components.
- **Herds:** to evaluate end-to-end behaviour or conditions affecting the operational scope as a whole.

For example:

- A Rails application resource may have an HTTP check against its `/up` endpoint.
- A database resource may have a connectivity check.
- A relationship between an application and a database may have a check verifying that the application can successfully access the database.
- A Herd may have an end-to-end availability check.

A Check definition describes what should be evaluated. It must be distinguished from an individual execution and its result.

### 8.3 Check execution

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

### 8.4 Check results

A Check Result represents the normalised outcome of an individual Check Execution.

K9Ops should provide a common result structure independently of the underlying execution technology.

A result may include:

- A normalised status.
- A human-readable message.
- Execution timestamp.
- Duration.
- Optional measured values.
- Optional diagnostic details.
- Source and execution context.

Initial result statuses may include:

- **Passed:** the evaluated condition was satisfied.
- **Warning:** the condition was met with a limitation or threshold warning.
- **Failed:** the evaluated condition was not satisfied.
- **Unknown:** the check could not produce a meaningful conclusion.

The exact result vocabulary may be extended when required by specific integrations.

For example, an HTTP check against a Rails `/up` endpoint might produce:

- Status: `Passed`.
- Message: `HTTP 200`.
- Duration: `42 ms`.
- Timestamp: the execution time.

A Prometheus-based check could produce the same normalised result structure even though its underlying measurement is stored externally.

A Check Result is an operational snapshot. It is not intended to replace the underlying time-series metrics or log records.

K9Ops should retain enough result history to understand changes and support troubleshooting, subject to configurable retention.

### 8.5 External probes and monitoring locations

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

### 8.6 Health assessments

Health is an assessment derived from observations, check results, dependencies and applicable policies.

It is not an intrinsic property of a resource's identity.

Initial operational health states:

- **Healthy:** operating as expected.
- **Degraded:** operating with limitations or warnings.
- **Critical:** an important operational failure or unacceptable condition exists.
- **Unreachable:** a resource expected to be reachable cannot be reached.
- **Unknown:** insufficient or unavailable information, including an Environment configured as
  unreachable by design.

Unexpected `Unreachable` resource health is distinct from `Unknown` but contributes as
`Unknown` to Environment and Herd health roll-ups. A resource in an `UNREACHABLE_LOCAL`
Environment is not unexpectedly unreachable; active probes are skipped and its health remains
`Unknown`.

Health assessments must explain their underlying reasons.

A resource with no configured checks is not automatically unhealthy. Its health may remain unknown or be assessed using other available information and applicable policies.

Missing or stale monitoring information must not be silently interpreted as healthy.

The health of a dependency and the health of a consumer are not necessarily identical.

For example, an external API may be operational while an application cannot authenticate against it.

Herd and Environment health must take into account their operational context, relevant resources, dependencies and configured Herd-level checks. They must not be calculated solely by aggregating every component's status without considering relevance and impact. Relevance is expressed as membership criticality (§3.5); dependency-aware assessment is a later-phase capability. In the read-only MVP, roll-up uses active membership criticality and does not traverse dependency edges; the dependency clause above is the longer-term target, consistent with §3.4.

### 8.7 Independent operational dimensions

Operational health, security and maintenance status must not be collapsed into one status.

A resource may be:

- Operationally healthy but exposed to a critical vulnerability.
- Operationally healthy but significantly outdated.
- Degraded due to performance while fully patched.
- Operationally unknown because monitoring is unavailable or the Environment is local-only.

The visual interface must make these dimensions distinguishable.

## 9. Notifications

### 9.1 Definition

A Notification is a human-readable operational message indicating that an event, condition or finding deserves attention.

Notifications provide a unified way for K9Ops users to discover relevant issues across resources and Herds.

They may originate from:

- K9Ops itself.
- A failed or degraded Check.
- Security or maintenance findings.
- Resource discovery or lifecycle changes.
- Failed maintenance operations.
- External monitoring and observability systems.
- External alerts, such as Prometheus Alertmanager notifications.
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

More advanced incident grouping and incident-management workflows may be introduced later. Notifications do not, by themselves, imply a complete incident-management system.

## 10. External Observability Integrations and Dashboards

### 10.1 Integration philosophy

K9Ops complements specialised observability platforms.

It must not attempt to replace established systems responsible for collecting, storing and visualising high-volume telemetry.

K9Ops provides an operational context that connects its canonical resource model with information held by external systems.

Potential integrations include:

- Prometheus-compatible metrics backends.
- Grafana dashboards.
- Prometheus Alertmanager or equivalent alert sources.
- OpenSearch-compatible log backends.
- OpenTelemetry-compatible telemetry pipelines and tracing systems.
- Other monitoring and observability providers.

The domain model must remain independent of any particular observability product.

### 10.2 Telemetry ownership and persistence

Raw metrics, logs and traces should remain in specialised observability backends.

K9Ops should not become the primary storage engine for high-volume telemetry.

Its own operational persistence should focus on information such as:

- Resource inventory and relationships.
- Check definitions and executions.
- Normalised Check Results.
- Operational events and Notifications.
- Security findings.
- Maintenance operations.
- Health Assessments.
- References and metadata needed to correlate external telemetry with resources.

K9Ops may query external telemetry systems when required to evaluate checks, explain resource health or provide contextual information.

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

### 10.4 Dashboard associations

Users should be able to associate external dashboards with relevant Herds and resources.

A Dashboard Association is a reference to a dashboard managed by an external observability platform. It is not itself a dashboard implementation or a duplicate resource.

An association may include:

- A display name.
- An observability provider or platform.
- A dashboard URL or external identifier.
- An associated Herd or resource.
- Optional parameters or contextual variables.
- Descriptive metadata.

A Herd may have multiple associated dashboards, and a resource may have its own specialised dashboards.

The initial implementation may use manually configured URLs.

The model should allow deeper integrations later, including provider-aware dashboard identifiers and contextual links that pass resource or Environment filters.

K9Ops should not require users to create, maintain or configure their dashboards within K9Ops. Dashboard design and telemetry visualisation remain the responsibility of the external platform.

## 11. Security and maintenance state

K9Ops must make security and maintenance information available as distinct operational dimensions.

Examples include:

- Available operating system updates.
- Vulnerability findings.
- Dependency security findings.
- Outdated software versions.
- Expiring certificates.
- Configuration drift.
- Unsupported software.
- Pending maintenance operations.

A resource may have multiple findings with different severity, relevance and remediation status.

Finding severity expresses urgency independently of the resource's operational health:

- **Critical:** requires immediate action; exploitation or outage is likely.
- **High:** requires prompt attention.
- **Medium:** should be scheduled for remediation.
- **Low:** should be addressed when convenient.
- **Info:** informational; no action required.

Finding severity is distinct from notification severity (§9.2) and from operational health (§8.6). A finding records what is wrong with a resource; a notification records that something deserves attention; health records whether a resource is operationally fit.

After the read-only MVP, K9Ops may progressively support the maintenance lifecycle:

1. Discover and inspect.
2. Identify outdated or vulnerable resources.
3. Assess impact and remediation options.
4. Plan maintenance (optionally validating in `staging` before `production`).
5. Obtain required approval.
6. Execute controlled operations.
7. Verify the result.
8. Record the outcome and any recovery action.

The existence of a vulnerability or available update does not automatically authorise an operation.

Notifications may be generated when important security or maintenance conditions are detected.

## 12. Backup domain

Backup is a first-class, long-term domain concept, not an MVP capability or merely a property
of a server or a generic monitoring check.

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

Discovery must support heterogeneous environments, including:

- SSH-based Linux inspection.
- Docker.
- Kubernetes APIs.
- Monitoring systems and exporters.
- Network integrations.
- External service APIs.

Discovery must preserve provenance and support reconciliation with existing canonical resource
identities and persisted resource identifiers.

K9Ops must distinguish between:

- Resource creation.
- Discovery.
- Updates to resource attributes.
- Changes in relationships.
- Temporary disappearance.
- Permanent removal or decommissioning (including ephemeral Environment teardown).

Temporary disappearance must preserve the canonical resource, its memberships and relationships.
Decommissioning is explicit and does not itself erase history; physical deletion is a separate,
controlled retention or administrative action. The ephemeral-instance carve-out (§4.2) is the
only exception, is limited to resource types declared ephemeral, and is itself a controlled
retention procedure.

Ephemeral runtime instances must not cause unnecessary duplication of stable logical resources.

Users must be able to review and resolve uncertain identity matches.

## 14. Graphical representation and saved views

### 14.1 Graph as a primary interface

The infrastructure graph is a central K9Ops interface.

It represents resources and their relationships while allowing users to understand different operational perspectives.

The graph is not restricted to one hierarchy or one technical viewpoint.

It should provide a clear operational snapshot of the components belonging to a Herd and help users identify which components require attention.

### 14.2 Multiple perspectives

The same underlying domain graph may be presented through different views:

- Application architecture.
- Infrastructure topology.
- Physical and network topology.
- Runtime and container topology.
- Dependency topology.
- Environment comparison (e.g., `staging` vs. `production`).
- Operational overview.
- Maintenance and security overview.

A view is a projection of the underlying domain model, not a separate copy of the infrastructure.

### 14.3 Saved graphical views

Users must be able to create and save graphical views.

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

The interface must support filtering, grouping, semantic zoom, expand/collapse and drill-down navigation to prevent complex infrastructures from becoming unreadable.

### 14.5 Visual identity

Resource types should provide meaningful default icons and visual representations.

Users must be able to override visual identity at resource-instance level.

Saved views may also provide view-specific presentation overrides without modifying the canonical resource.

Visual semantics must distinguish:

- Resource type and identity.
- Relationships and dependency direction.
- Operational health.
- Security findings.
- Maintenance status.
- Notifications or other conditions requiring attention.

The visual language should be attractive, approachable and professional, while remaining clear and consistent.

### 14.6 Contextual operational information

Graphical views should make relevant operational information accessible without turning the graph into a replacement for specialised dashboards.

For example, selecting a resource may expose:

- Its current health assessment.
- Its configured checks and latest results.
- Its open notifications.
- Relevant security and maintenance findings.
- Links to associated Grafana dashboards or other external tools.

The graph provides context and navigation; detailed telemetry analysis remains available in the specialised systems.

## 15. Self-observation

K9Ops must be able to monitor its own infrastructure and operational dependencies.

An initial installation should create a system-managed Herd representing the K9Ops deployment.

This Herd may include:

- K9Ops application components.
- Hosting servers and virtual machines.
- Kubernetes clusters and workloads.
- Databases and monitoring systems.
- External connectivity services.
- Backup infrastructure.
- Other operational dependencies.

The system-managed Herd should use the same domain model as user-created Herds.

Self-observation must not become a prerequisite for recovery: K9Ops should not depend exclusively on its own availability to detect or recover from its failure.

## 16. Validation scenarios

The following real-world scenarios are used to validate the model.

### 16.1 K9Ops Herd

K9Ops monitors itself and its supporting infrastructure:

- Tailscale external service and local connectivity components.
- MacPro physical server running Debian 13.
- K9Ops Kubernetes cluster.
- Prometheus, Grafana and other monitoring workloads.
- Backup systems, repositories and executions.

Monitoring must cover physical health, operating system maintenance, Kubernetes health, workload availability, versions, external connectivity and backup reliability.

K9Ops should provide an operational overview of these components while allowing detailed metrics, logs and dashboards to remain in their specialised systems.

### 16.2 OnlineTri Herd

A long-running PHP website hosted on traditional Linux infrastructure across environments (`testing` on developer machine, temporary `staging`, and `production`):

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

Notifications may be generated for failed checks, outdated packages, security findings or external alerts.

The Herd should provide contextual links to its Grafana dashboards where configured.

### 16.3 ProSite Herd

A modern Rails application deployed using Kamal:

- One VPS.
- Docker runtime.
- Web application container.
- PostgreSQL container.
- Redis container.
- Sidekiq container.

Monitoring must cover the VPS, runtime, application, database, cache, background processing, software versions and dependencies.

Users should be able to define checks appropriate to the application, such as HTTP availability, database connectivity and background-processing health.

### 16.4 Ping Herd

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

### 16.5 Cross-Herd resources

The scenarios explicitly require resources to be shared across Herds and Environments.

For example, a physical backup server may be:

- A dependency of OnlineTri (`production`).
- The primary hosting infrastructure of another application.
- Monitored by K9Ops through a single canonical resource.

The domain model must support these relationships without duplication or artificial ownership constraints.

### 16.6 External observability

The scenarios must also validate the separation between K9Ops and specialised observability tools.

For example:

- Prometheus collects server and application metrics.
- Grafana provides dashboards for the OnlineTri Herd.
- Prometheus Alertmanager reports a critical resource alert.
- K9Ops associates the alert with the relevant canonical resource.
- A Notification becomes visible in the relevant Herd.
- An operator follows the associated Grafana dashboard link to investigate.

K9Ops provides the operational context and notification workflow without taking ownership of the underlying metrics or dashboard implementation.

## 17. Guiding principles

The following principles guide future domain and architecture decisions:

1. Model what exists, not just what can currently be monitored.
2. A resource must not need to be discovered before it can be modelled.
3. Do not confuse logical architecture with physical or runtime implementation.
4. Do not duplicate resources to represent different operational contexts or Environments.
5. Do not confuse ownership, dependency, observability and management authority.
6. Do not assume that every resource can be managed.
7. Do not assume that every resource needs a configured Check.
8. Do not confuse Check definitions, executions, results, observations, assessments and Notifications.
9. Do not infer end-to-end service health solely from component health.
10. Do not treat backup success as proof of recoverability.
11. Preserve native technology concepts while providing a common domain model.
12. Keep the underlying domain independent from graphical presentation and integration technologies.
13. Do not rebuild specialised observability systems when integration provides the required capability.
14. Keep operational information accessible and understandable through Herds and their resources.

**Guiding principle:**

_Know what you operate. Understand how it connects. See what needs attention. Maintain it with confidence._