# K9Ops — Product Vision

**Infrastructure under control. Observe. Protect. Maintain.**

*Version 0.3 — Aligned with Domain Model v0.7*

## 1. What is K9Ops?

K9Ops is an open-source, self-hosted infrastructure operations platform. It provides a unified operational view of the components belonging to each Herd, their relationships, their health and the issues requiring attention.

It connects infrastructure inventory, topology, configurable operational checks, operational assessments, notifications, security information and controlled maintenance operations into a coherent operational platform.

K9Ops helps operators answer fundamental questions:

- What infrastructure and services do I operate?
- How are they connected?
- Which applications depend on which resources?
- What is their current operational health?
- What is outdated, vulnerable or misconfigured?
- What needs attention right now?
- What actions can safely be taken to maintain or improve the infrastructure?

K9Ops is not a monitoring system in the traditional sense. It does not attempt to collect, store or visualise all telemetry. Its purpose is to provide the operational context that connects infrastructure components, the tools that observe them and the people responsible for them.

Its purpose is not only to tell operators what is happening, but also to help them understand what should be done and to carry out the necessary actions safely.

### 1.1 K9Ops complements observability platforms

**K9Ops complements specialised observability platforms; it does not replace them.**

In particular:

- Prometheus and compatible systems remain responsible for metrics collection and time-series storage.
- Grafana remains responsible for dashboard creation and detailed telemetry visualisation.
- OpenSearch and similar systems remain responsible for log storage and analysis.

K9Ops integrates with these systems and correlates their information with its own resource model. It may query them, reference their data and link to their interfaces, but it does not take ownership of their responsibilities.

K9Ops should not become another Prometheus, Grafana or OpenSearch.

Its distinctive value is the operational context that connects all these tools and infrastructure components: which resources exist, how they relate, what matters for each of them and what requires attention.

## 2. The problem

Modern IT infrastructure is heterogeneous.

An application may depend on:
- Bare-metal servers and virtual machines.
- Legacy operating systems and traditional application stacks.
- Containers and container runtimes.
- Kubernetes clusters, nodes and pods.
- Databases, caches and message brokers.
- Microservices and internal APIs.
- External services and third-party providers.
- Network infrastructure, DNS and other critical dependencies.

These components are frequently monitored and administered through separate tools.

Operators must therefore combine information from multiple sources to understand their infrastructure, identify problems and perform maintenance.

A server can be healthy while the application depending on it is unavailable. A Kubernetes cluster can be operational while a critical external dependency is failing. A container can be running while using a vulnerable or outdated image.

Identifying an outdated resource is only part of the problem. Operators must also determine its impact, identify an appropriate update, execute it safely and verify that the infrastructure remains operational.

K9Ops aims to bridge this gap by connecting infrastructure knowledge, configurable operational checks, security analysis and controlled resource management, while leaving detailed telemetry collection and analysis to the specialised systems that already do it well.

## 3. Core concepts

### 3.1 Herds

A Herd is a logical operational scope representing an application, project, product, service or infrastructure environment.

Examples include:
- An application and all the infrastructure it relies on.
- A production environment.
- A development platform.
- A Kubernetes-based application ecosystem.
- K9Ops itself.

A Herd provides an operational scope within which resources, dependencies, health, notifications and maintenance activities can be understood.

A Herd does not necessarily own or control all the resources it depends on. It may rely on shared infrastructure, externally managed services or third-party providers while still needing to monitor their availability and operational health.

A single Herd may span several Environments, such as `testing`, `staging` and `production`, without duplicating its identity or the resources it shares. Environments provide operational context, reachability posture and change-control boundaries; they are not separate Herds.

The Herd is the primary organisational concept of K9Ops.

### 3.2 Resources

A Resource represents an identifiable infrastructure component or service that can be observed or managed by K9Ops.

Examples include:
- Physical and virtual servers.
- Operating systems and installed software.
- Container hosts and containers.
- Kubernetes clusters, namespaces, nodes and pods.
- Databases and storage systems.
- Microservices and APIs.
- Network endpoints and external services.

The resource model must remain extensible to accommodate different technologies and future resource types.

Each real-world resource should have a canonical identity within K9Ops, avoiding duplication when it is shared by several applications or Herds.

Resources may have different management capabilities depending on their nature, accessibility and ownership. Some can be actively maintained by K9Ops; others may only be monitored.

### 3.3 Relationships

Infrastructure is not simply a hierarchy. Resources interact, contain one another, depend on one another and provide services to one another.

K9Ops models these relationships explicitly.

Examples include:
- A cluster contains nodes.
- A node runs pods.
- A pod contains containers.
- A server hosts containers.
- A microservice communicates with another service.
- An application depends on a database.
- A Herd relies on an external DNS provider.

Relationships must distinguish between structural containment, deployment, dependency, communication and other operational associations.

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

- Resource health: is an individual component functioning?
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

K9Ops aims to provide six complementary capabilities.

### 4.1 Infrastructure inventory and topology

Maintain a coherent inventory of infrastructure resources and their relationships.

The model must accommodate heterogeneous infrastructure: physical and virtual servers, applications, containers and container runtimes, databases, network equipment and external services.

Users should be able to describe infrastructure manually, discover resources automatically and progressively enrich the model through integrations.

Resources may be shared across Herds and Environments without duplication, thanks to a canonical identity.

The resulting topology should help operators understand both the physical or logical structure and the dependencies between components, at different levels of abstraction.

An interactive graphical view is a primary interface of K9Ops, not a secondary report. It should let operators navigate from high-level logical components down to implementation details, and identify which components require attention.

### 4.2 Configurable operational checks

Users define which checks are relevant to each resource. K9Ops does not impose a universal monitoring configuration.

A resource may have zero, one or multiple checks. Checks may also target relationships and entire Herds, for example to evaluate a connection between two components or the end-to-end behaviour of an operational scope.

K9Ops provides reusable check templates to reduce effort, without forcing them on every resource.

Checks can use different mechanisms, including HTTP endpoints, scripts, SSH commands, Prometheus queries and external integrations.

K9Ops normalises their results to provide a consistent operational snapshot, independently of the underlying technology. It retains enough result history to understand changes and support troubleshooting, but it does not collect or store all underlying telemetry.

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

Understand the operational state and lifecycle of infrastructure resources.

Identify issues such as:
- Outdated operating-system packages.
- Available software and security updates.
- Vulnerable software dependencies.
- Container image vulnerabilities.
- Exposed or misconfigured services.
- Configuration drift.
- Expiring certificates and credentials.
- Unsupported or end-of-life software.

Where possible, relate findings to the resources and Herds affected.

Help operators prioritise remediation according to security risk, operational importance and dependency impact.

### 4.6 Resource management and maintenance

Resource management is a long-term capability of K9Ops, but state-changing maintenance is
outside the read-only MVP and will be introduced only in a later phase.

The platform should progressively support the lifecycle of infrastructure resources, including:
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

K9Ops must be able to monitor its own deployment. Self-management is a later-phase capability
and is not part of the read-only MVP.

The initial installation should create a dedicated system-managed Herd representing the infrastructure on which K9Ops runs.

Whether deployed on a single server or across several nodes, its own components should be represented using the same resource model as any other infrastructure.

K9Ops should eventually demonstrate its capabilities by operating on itself, subject to the
same safeguards as operations on other managed infrastructure.

However, recovery and external monitoring mechanisms must remain possible when the K9Ops installation itself is unavailable.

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

### Technology and infrastructure agnostic

K9Ops must accommodate heterogeneous environments rather than impose a single infrastructure technology or deployment model.

Legacy servers and traditional application stacks are as important as modern containerised and cloud-native infrastructure.

### Agentless by default

Remote infrastructure management should initially rely on standard protocols and established tools, particularly SSH and Ansible.

Dedicated agents may be introduced when a concrete technical requirement justifies them.

### Security by design

Security, least privilege, access control, secrets management and auditability are fundamental architectural requirements.

### Human-controlled operations

K9Ops assists operators and may automate repetitive tasks, but consequential production operations must remain subject to explicit policies and appropriate human control.

### Extensible architecture

New resource types, check mechanisms, observability integrations, infrastructure providers and secrets-management systems should be incorporable without redesigning the core domain model.

### Integration over duplication

K9Ops integrates with established systems rather than reimplementing them. Metrics, logs, tracing and dashboards remain the responsibility of the platforms designed for them; K9Ops correlates their information with its own resource model.

This applies equally to backup: K9Ops should integrate with existing backup solutions rather than build a proprietary backup engine.

### Configurable, not prescriptive

Users decide which operational conditions matter for their resources, relationships and Herds. K9Ops provides reusable building blocks and sensible defaults, but does not impose a universal monitoring configuration.

## 7. Initial scope — MVP

The first usable version should demonstrate the complete basic workflow of describing and
observing infrastructure. It MUST NOT perform state-changing maintenance on managed
infrastructure.

The MVP should allow an administrator to:

1. Install and configure a K9Ops instance.
2. Authenticate and manage multiple users with distinct permissions.
3. Create and manage Herds.
4. Register infrastructure resources.
5. Define relationships between resources and Herds.
6. Register a remote Debian server using SSH.
7. Collect basic infrastructure health and availability information.
8. Inspect installed software and available operating-system updates.
9. Identify outdated packages and relevant security updates.
10. Visualise the resources and their relationships.
11. Monitor the infrastructure running K9Ops itself.

The initial implementation should favour a small number of well-integrated capabilities over a large collection of incomplete integrations.

The first release is intentionally read-only. Controlled maintenance operations, including
updates, restarts, remediation and rollback, require a later specification and phase.

Advanced vulnerability analysis, sophisticated automatic discovery, complex dependency analysis and autonomous maintenance are subsequent objectives.

## 8. Long-term direction

K9Ops should progressively evolve into an infrastructure operations and intelligence platform.

Potential future capabilities include:

- Automatic infrastructure and topology discovery.
- Dependency-aware incident analysis.
- Security posture assessment and vulnerability correlation.
- Configuration drift detection and remediation.
- Software lifecycle and end-of-life management.
- Maintenance planning and orchestration.
- Impact analysis before infrastructure changes.
- Policy-driven automation.
- Intelligent assistance for infrastructure operations.

The long-term ambition is to help operators understand not only whether their infrastructure is healthy, but also why it is healthy or unhealthy, what is at risk, what should be updated and what consequences an action might have.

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

Instead, K9Ops aims to provide the coherent operational layer connecting these technologies and making their combined state understandable and manageable.

Its distinctive value is not the depth of any single observation, but the operational context that connects all of them.

## 10. The guiding principle

**Know what you operate. Understand how it connects. See what needs attention. Maintain it with confidence.**

K9Ops should give operators a clear, trustworthy and actionable understanding of their infrastructure, from individual resources to entire application ecosystems.