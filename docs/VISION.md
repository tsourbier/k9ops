# K9Ops — Product Vision

**Infrastructure under control. Observe. Protect. Maintain.**

_Version 0.4 — Expanded resource model and AI-assisted operations_

## 1. What is K9Ops?

K9Ops is an open-source, self-hosted infrastructure operations platform. It provides a unified operational view of the components belonging to each Herd, their relationships, their health and the issues requiring attention.

It connects infrastructure inventory, topology, configurable operational checks, operational assessments, notifications, security information and controlled maintenance operations into a coherent operational platform.

K9Ops helps operators answer fundamental questions:

- What resources and services are relevant to the systems I operate?
- How are they connected?
- Which applications and services depend on which resources?
- What is their current operational health?
- What is outdated, vulnerable, misconfigured or approaching a critical limit?
- What needs attention right now?
- What actions can safely be taken to maintain or improve the system?

K9Ops is not a monitoring system in the traditional sense. It does not attempt to collect, store or visualise all telemetry. Its purpose is to provide the operational context that connects resources, the tools that observe them and the people responsible for them.

Its scope is deliberately broader than conventional infrastructure monitoring. A resource can be a physical component, a software service, an external API, a security certificate, a service quota or any other entity whose condition or lifecycle can affect the operational reliability of a Herd.

K9Ops should not impose arbitrary limits on what can be represented or monitored. Operators decide what matters to their systems and how those conditions should be observed.

Its purpose is not only to tell operators what is happening, but also to help them understand what should be done and to carry out the necessary actions safely.

### 1.1 K9Ops complements observability platforms

**K9Ops complements specialised observability platforms; it does not replace them.**

In particular:

- Prometheus and compatible systems remain responsible for metrics collection and time-series storage.
- Grafana remains responsible for dashboard creation and detailed telemetry visualisation.
- OpenSearch and similar systems remain responsible for log storage and analysis.

K9Ops integrates with these systems and correlates their information with its own resource model. It may query them, reference their data and link to their interfaces, but it does not take ownership of their responsibilities.

K9Ops should not become another Prometheus, Grafana or OpenSearch.

Its distinctive value is the operational context that connects all these tools and resources: what exists, how it relates, what matters for each component and what requires attention.

## 2. The problem

Modern IT systems are heterogeneous and increasingly depend on resources that extend well beyond the traditional boundaries of infrastructure.

An application may depend on:

- Bare-metal servers and virtual machines.
- Physical components such as disks, network interfaces and storage systems.
- Legacy operating systems and traditional application stacks.
- Containers and container runtimes.
- Kubernetes clusters, nodes and pods.
- Databases, caches and message brokers.
- Microservices and internal APIs.
- Network infrastructure, DNS and external service providers.
- TLS certificates, domains, credentials and software licences.
- Third-party APIs, SaaS services and cloud resources.
- Service quotas, API rate limits and AI provider token budgets.

These components and dependencies are frequently monitored and administered through separate tools, or are not monitored at all.

Operators must therefore combine information from multiple sources to understand their systems, identify problems and perform maintenance.

A server can be healthy while the application depending on it is unavailable. A Kubernetes cluster can be operational while a critical external dependency is failing. A container can be running while using a vulnerable or outdated image.

Likewise, an application can be functioning correctly while its TLS certificate is about to expire, its external API quota is nearly exhausted or its AI provider token budget is running low.

A physical hardware failure, a full disk, an expiring certificate, an exhausted API quota and a failing third-party service can all threaten the same application.

The nature of the failure is different, but the operational need is the same: identify the affected resource, understand its relevance and dependencies, assess the consequences and decide what needs attention.

Identifying an outdated or failing resource is only part of the problem. Operators must also determine its impact, identify an appropriate response, execute it safely where possible and verify that the system remains operational.

K9Ops aims to bridge this gap by connecting infrastructure knowledge, configurable operational checks, security and lifecycle information, and controlled resource management, while leaving detailed telemetry collection and analysis to the specialised systems that already do it well.

## 3. Core concepts

### 3.1 Herds

A Herd is a logical operational scope representing an application, project, product, service or infrastructure environment.

Examples include:

- An application and all the resources it relies on.
- A production environment.
- A development platform.
- A Kubernetes-based application ecosystem.
- K9Ops itself.

A Herd provides an operational scope within which resources, dependencies, health, notifications and maintenance activities can be understood.

A Herd does not necessarily own or control all the resources it depends on. It may rely on shared infrastructure, externally managed services or third-party providers while still needing to monitor their availability and operational health.

A single Herd may span several Environments, such as `testing`, `staging` and `production`, without duplicating its identity or the resources it shares. Environments provide operational context, reachability posture and change-control boundaries; they are not separate Herds.

The Herd is the primary organisational concept of K9Ops.

### 3.2 Resources

A Resource represents any identifiable entity whose condition, availability, configuration, lifecycle or behaviour matters to the operational health of a Herd.

This definition is deliberately broad. K9Ops must not restrict Resources to predefined infrastructure categories or technologies.

Examples include:

- **Physical resources:** servers, processors, disks, power supplies, network interfaces, routers and storage systems.
- **Virtual and runtime resources:** virtual machines, hypervisors, container hosts, containers, Kubernetes clusters, namespaces, nodes and pods.
- **Software resources:** operating systems, installed packages, applications, processes, microservices, APIs, databases and message brokers.
- **Network and connectivity resources:** domains, DNS zones, endpoints, network routes and external connectivity.
- **Security and lifecycle resources:** TLS certificates, credentials, signing keys, software licences and other time-limited or security-sensitive assets.
- **External services:** SaaS subscriptions, third-party APIs, cloud services, provider accounts and externally managed infrastructure.
- **Operational and service-related resources:** API quotas, rate limits, storage allocations, backup policies, AI model endpoints and token budgets.
- **Conceptual resources:** logical services or components that may represent a system before its implementation is fully known.

These examples are illustrative, not exhaustive.

A token budget, for instance, can be a Resource when exhausting it would prevent an application from using an AI service. A certificate can be a Resource because its expiration can interrupt secure communication. A disk can be a Resource because its failure or exhaustion can affect several applications.

The relevant question is not whether something looks like traditional infrastructure, but whether it has an operational identity or condition worth observing, managing or relating to other resources.

The resource model must therefore remain extensible and technology-independent.

Each real-world Resource should have a canonical identity within K9Ops, avoiding duplication when it is shared by several applications or Herds.

Resources may have different capabilities depending on their nature, accessibility and management authority. Some can be actively maintained by K9Ops; others may only be monitored. Some may only expose a limited set of observations or checks.

K9Ops should provide built-in support for common resource types and operational use cases, while allowing less common or entirely specific resources to be represented and monitored through extensible definitions and integrations.

### 3.3 Relationships

Infrastructure and operational systems are not simply hierarchies. Resources interact, contain one another, depend on one another and provide services to one another.

K9Ops models these relationships explicitly.

Examples include:

- A cluster contains nodes.
- A node runs pods.
- A pod contains containers.
- A server hosts containers.
- A microservice communicates with another service.
- An application depends on a database.
- A Herd relies on an external DNS provider.
- An application depends on an external AI provider and its available service quota.

Relationships must distinguish between structural containment, deployment, dependency, communication and other operational associations.

The model must also accommodate logical relationships that do not represent physical or technical containment.

### 3.4 Ownership, dependency and observability

These are independent concepts.

A resource can be owned by one infrastructure team, used by several applications and monitored for the benefit of multiple Herds.

For example, an external DNS provider may be critical to an application without being owned or administered by that application.

K9Ops must distinguish:

- **Ownership:** who is administratively responsible for a resource.
- **Dependency:** which resources or Herds rely on it.
- **Observability:** what should be monitored and for which operational purpose.
- **Management authority:** which users or systems are authorised to perform operations on it.

A resource can therefore be monitored without being managed by K9Ops.

### 3.5 Operational health

K9Ops should provide a coherent view of health at multiple levels:

- Resource health: is an individual component functioning or within its relevant operational limits?
- Dependency health: can a consumer successfully use a dependency?
- Herd health: is the application ecosystem operational?

Health is an assessment, not an intrinsic property of a resource. It is derived from configured checks, available observations, dependencies and operational context.

Herd health should take dependencies and relevance into account rather than simply aggregating the status of its servers. Missing or stale information must not be silently interpreted as healthy.

Operational health must remain distinct from security status and maintenance status. A resource may be operationally healthy while exposed to a critical vulnerability, or degraded while fully patched. K9Ops must present these dimensions separately rather than collapsing them into a single status.

### 3.6 Notifications

A Notification is a human-readable operational message indicating that an event, condition or finding deserves attention.

Notifications may originate from K9Ops itself, from failed or degraded checks, from security and maintenance findings, from resource lifecycle changes, from failed maintenance operations or from external monitoring systems.

Notifications are associated with the most relevant resource, relationship, Herd or Environment whenever that association is known. Users can read, acknowledge and resolve them, with read state tracked per user.

K9Ops provides a unified operational inbox. It does not, by itself, aim to become a complete incident-management platform.

## 4. Product objectives

K9Ops aims to provide eight complementary capabilities.

### 4.1 Infrastructure and operational inventory and topology

Maintain a coherent inventory of operational resources and their relationships.

The model must accommodate heterogeneous resources: physical and virtual infrastructure, applications, containers, databases, network equipment, security assets, external services and other operationally relevant entities.

Users should be able to describe resources manually, discover them automatically and progressively enrich the model through integrations.

Resources may be shared across Herds and Environments without duplication, thanks to a canonical identity.

The resulting topology should help operators understand both the physical or logical structure and the dependencies between components, at different levels of abstraction.

An interactive graphical view is a primary interface of K9Ops, not a secondary report. It should let operators navigate from high-level logical components down to implementation details, and identify which components require attention.

### 4.2 Configurable operational checks

Users define which checks are relevant to each resource. K9Ops does not impose a universal monitoring configuration.

A check evaluates an operational condition, regardless of the nature of the underlying resource or the technology used to observe it.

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

A resource may have zero, one or multiple checks. Checks may also target relationships and entire Herds, for example to evaluate a connection between two components or the end-to-end behaviour of an operational scope.

K9Ops provides reusable check templates and integrations for common use cases to reduce effort, without forcing them on every resource.

Checks can use different mechanisms, including HTTP endpoints, scripts, SSH commands, Prometheus queries and external integrations. New mechanisms should be incorporable without redesigning the core model.

K9Ops should also make it practical to create checks for less common resources, including through AI-assisted generation of check implementations.

K9Ops normalises check results to provide a consistent operational snapshot, independently of the underlying technology. It retains enough result history to understand changes and support troubleshooting, but it does not collect or store all underlying telemetry.

### 4.3 External observability integration

Users can associate Grafana dashboards and other external observability resources with Herds and individual Resources.

K9Ops provides contextual access to those tools: from a resource or a Herd, an operator can reach the relevant dashboard or external system directly.

Deeper integration can evolve over time, but the initial concept should remain lightweight. K9Ops does not require users to create or maintain their dashboards within K9Ops, and dashboard design and telemetry visualisation remain the responsibility of the external platform.

### 4.4 Notifications

K9Ops brings together actionable information from its own checks, maintenance operations, security findings and external monitoring systems.

Notifications are associated with relevant resources and Herds where possible, and are discoverable through a global inbox as well as through Herd and resource views.

Users can read, acknowledge and resolve notifications. Repeated reports of the same condition should progressively be deduplicated and correlated rather than overwhelming operators.

K9Ops provides a unified operational inbox without necessarily becoming a full incident-management platform.

### 4.5 Security and lifecycle intelligence

Understand the operational state, security posture and lifecycle of resources.

Identify issues such as:

- Outdated operating-system packages.
- Available software and security updates.
- Vulnerable software dependencies.
- Container image vulnerabilities.
- Exposed or misconfigured services.
- Configuration drift.
- Expiring certificates, credentials and licences.
- Unsupported or end-of-life software.
- Approaching service quotas and operational limits.

Where possible, relate findings to the resources and Herds affected.

Help operators prioritise remediation according to security risk, operational importance and dependency impact.

### 4.6 Resource management and maintenance

Resource management is a long-term capability of K9Ops, but state-changing maintenance is outside the read-only MVP and will be introduced only in a later phase.

The platform should progressively support the lifecycle of resources, including:

- Inspecting installed software and available updates.
- Updating operating systems, packages and container images.
- Managing configuration and detecting configuration drift.
- Performing controlled maintenance operations.
- Tracking operation execution and results.
- Verifying the health of resources after changes.
- Supporting recovery or rollback where technically possible.

Operations must account for dependencies and potential impact on other resources and Herds.

K9Ops should provide appropriate safeguards through permissions, policies, approvals and audit trails.

Autonomous production changes must not be enabled by default.

### 4.7 Infrastructure self-observation and self-management

K9Ops must be able to monitor its own deployment. Self-management is a later-phase capability and is not part of the read-only MVP.

The initial installation should create a dedicated system-managed Herd representing the infrastructure on which K9Ops runs.

Whether deployed on a single server or across several nodes, its own components should be represented using the same resource model as any other infrastructure.

K9Ops should eventually demonstrate its capabilities by operating on itself, subject to the same safeguards as operations on other managed infrastructure.

However, recovery and external monitoring mechanisms must remain possible when the K9Ops installation itself is unavailable.

### 4.8 AI-assisted operations

K9Ops should progressively integrate AI capabilities to help operators describe, create, understand and manage operational checks and infrastructure.

AI should make the platform's flexibility practical: operators should not need to become developers of every possible integration or check.

Initial capabilities should include reusable, context-aware prompt templates that help generate custom check implementations using external or local AI assistants.

These prompts should provide the relevant context, expected check interface, result format, execution constraints and security requirements. They should help produce implementations that can be reviewed, tested and integrated into K9Ops.

Future capabilities may include:

- Direct AI-assisted generation and configuration of checks.
- Natural-language descriptions of operational conditions.
- Assistance with check configuration, thresholds and result interpretation.
- Explanation of health assessments, notifications and security findings.
- Investigation suggestions and dependency impact analysis.
- Maintenance planning and remediation recommendations.
- Assistance in understanding operational changes and their consequences.

AI-generated code and configurations must remain subject to validation, testing and appropriate security controls. Generated checks must not automatically receive privileged access to infrastructure.

AI must not bypass K9Ops authentication, permissions, management authority, policies or approval requirements.

AI capabilities should remain optional. K9Ops must continue to function without an external AI provider, and users must retain control over what information, if any, is shared with AI systems.

## 5. Target users

K9Ops primarily targets:

- Independent system administrators and infrastructure engineers.
- DevOps and DevSecOps engineers.
- Small and medium-sized technical teams.
- Developers operating their own production environments.
- Organisations managing heterogeneous or evolving infrastructure.

It should remain useful for a single operator managing a few servers while providing an architecture capable of evolving towards larger, multi-user environments.

## 6. Product principles

### Open source first

K9Ops is an open-source project distributed under the Apache License 2.0.

Its core functionality must not depend on proprietary services or mandatory commercial subscriptions.

### Self-hosted

Users retain control over their infrastructure data, monitoring information, credentials and operational decisions.

K9Ops is designed to run within infrastructure controlled by its operators.

### Technology and resource agnostic

K9Ops must accommodate heterogeneous environments rather than impose a single infrastructure technology, resource category or deployment model.

Legacy servers and traditional application stacks are as important as modern containerised and cloud-native infrastructure.

The resource model must remain open to operationally relevant entities beyond conventional IT infrastructure. K9Ops should not require a resource to belong to a predefined category before it can be represented or monitored.

### Agentless by default

Remote infrastructure management should initially rely on standard protocols and established tools, particularly SSH and Ansible.

Dedicated agents may be introduced when a concrete technical requirement justifies them.

### Security by design

Security, least privilege, access control, secrets management and auditability are fundamental architectural requirements.

### Human-controlled operations

K9Ops assists operators and may automate repetitive tasks, but consequential production operations must remain subject to explicit policies and appropriate human control.

### Extensible architecture

New resource types, check mechanisms, observability integrations, infrastructure providers and secrets-management systems should be incorporable without redesigning the core domain model.

The platform should provide ready-made support for common use cases while remaining open to less common and user-specific requirements.

### Integration over duplication

K9Ops integrates with established systems rather than reimplementing them. Metrics, logs, tracing and dashboards remain the responsibility of the platforms designed for them; K9Ops correlates their information with its own resource model.

This applies equally to backup: K9Ops should integrate with existing backup solutions rather than build a proprietary backup engine.

### Configurable, not prescriptive

Users decide which operational conditions matter for their resources, relationships and Herds. K9Ops provides reusable building blocks, integrations and sensible defaults, but does not impose a universal monitoring configuration.

### AI as an assistant, not a dependency

AI should augment the operator's understanding and productivity, not become a mandatory component of the platform.

K9Ops should support local and external AI providers through an extensible integration approach.

Users retain control over which information is shared with AI systems. Infrastructure credentials and other secrets must never be exposed to AI providers as part of ordinary assistance.

AI-generated code, configurations and recommendations must be treated as proposals requiring appropriate validation. AI must never bypass operational permissions, policies or approval requirements.

Core monitoring, health assessment and security controls must remain deterministic, testable and functional without AI.

### Operational simplicity

K9Ops must remain manageable by a technically proficient single operator, even as its capabilities evolve.

New features, integrations and automation must justify their operational complexity with measurable value. Optional integrations must not become mandatory dependencies for the core platform.

## 7. Initial scope — MVP

The first usable version should demonstrate the complete basic workflow of describing and observing heterogeneous resources. It MUST NOT perform state-changing maintenance on managed infrastructure.

The MVP should allow an administrator to:

1. Install and configure a K9Ops instance.
2. Authenticate and manage multiple users with distinct permissions.
3. Create and manage Herds.
4. Register infrastructure and other supported operational resources.
5. Define relationships between resources and Herds.
6. Register a remote Debian server using SSH.
7. Collect basic infrastructure health and availability information.
8. Inspect installed software and available operating-system updates.
9. Identify outdated packages and relevant security updates.
10. Define and execute configurable checks using the initial supported mechanisms.
11. Use reusable prompt templates to help generate custom check implementations with an external or local AI assistant.
12. Visualise the resources and their relationships.
13. Monitor the infrastructure running K9Ops itself.

The initial resource types and check mechanisms should cover common use cases. The underlying model should not prevent the addition of other resource types or check mechanisms in subsequent phases.

AI prompt templates are an initial assistance capability. Direct AI integration, automated code generation and advanced AI-assisted analysis are subsequent objectives.

The initial implementation should favour a small number of well-integrated capabilities over a large collection of incomplete integrations.

The first release is intentionally read-only with respect to managed infrastructure. Controlled maintenance operations, including updates, restarts, remediation and rollback, require a later specification and phase.

Advanced vulnerability analysis, sophisticated automatic discovery, complex dependency analysis and autonomous maintenance are subsequent objectives.

## 8. Long-term direction

K9Ops should progressively evolve into an infrastructure operations and intelligence platform.

Potential future capabilities include:

- Automatic infrastructure and topology discovery.
- Broader resource and integration ecosystems.
- Dependency-aware incident analysis.
- Security posture assessment and vulnerability correlation.
- Configuration drift detection and remediation.
- Software lifecycle and end-of-life management.
- Maintenance planning and orchestration.
- Impact analysis before infrastructure changes.
- Policy-driven automation.
- Direct AI-assisted check generation and configuration.
- AI-assisted operational investigation, explanation and remediation planning.
- Contextual assistance across heterogeneous resources and external systems.

The long-term ambition is to help operators understand not only whether their systems are healthy, but also why they are healthy or unhealthy, what is at risk, what should be updated and what consequences an action might have.

K9Ops should be able to bring together failure points that are very different in nature, from physical hardware degradation to software vulnerabilities, expiring certificates, exhausted service quotas and external provider limitations.

AI should help operators make sense of this complexity, while deterministic checks, explicit policies and human-controlled operations remain the foundation of trust.

## 9. What K9Ops is not

K9Ops is not intended to replace every specialised infrastructure tool.

It is not:

- A general-purpose cloud provider.
- A replacement for Kubernetes.
- A replacement for Prometheus or other metrics and time-series platforms.
- A replacement for Grafana or other dashboard and visualisation platforms.
- A replacement for OpenSearch or other log storage and analysis platforms.
- A configuration-management system competing with Ansible.
- An autonomous system with unrestricted access to production infrastructure.
- A mandatory centralised SaaS platform.
- An AI-dependent platform that stops functioning when an AI provider is unavailable.

Instead, K9Ops aims to provide the coherent operational layer connecting these technologies and making their combined state understandable and manageable.

Its distinctive value is not the depth of any single observation, but the operational context that connects all of them.

## 10. The guiding principle

**Know what you operate. Understand how it connects. See what needs attention. Maintain it with confidence.**

K9Ops should give operators a clear, trustworthy and actionable understanding of their systems, from individual resources to entire application ecosystems.

It should not dictate what can be monitored. It should help operators identify what matters, observe it appropriately and act with confidence.
