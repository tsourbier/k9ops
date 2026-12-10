# K9Ops Reference Deployment — Self-Observation

**Version:** 0.1 (draft)
**Status:** Working draft
**Audience:** Public
**Purpose:** A concrete, worked instantiation of the K9Ops self-observation Herd (`k9ops-self`)
against `DOMAIN-MODEL.md` v0.8 and `data-model.md` v1.6.0, including external connectivity
(Tailscale) and persistent storage (volumes). Serves three purposes at once:

1. A public example of *how K9Ops observes itself*.
2. A validation that the domain and data models cover a realistic self-hosted deployment.
3. A gap log — what the current models do not (yet) cover, with workarounds and recommendations.

**Earlier draft (v0.2):** Added Tailscale operator + control plane as a modeled external connectivity
path (operator access to K9Ops), adds persistent storage as a first-class `VOLUME` concept
(proposed resource type), introduces health-check scenarios for volume capacity and Tailscale
outage, updates the graph and data-model row sets, and adds gaps G12–G14 covering external
connectivity and storage observability.

**This is a point-in-time validation, not a living specification.** Every statement below is
judged against `DOMAIN-MODEL.md` v0.8 and `data-model.md` v1.6.0, and the gap log is only
meaningful as a record of what those versions could not express. It is not maintained in step
with the models and MUST NOT be read as current scope: `VISION.md` and `DATA-MODEL.md` govern.
References below to scenario revisions v0.1 and v0.2 describe pre-baseline drafts, not the
current document version.
Two consequences are worth stating so the drift is not mistaken for a contradiction: its
"check type" vocabulary predates the open `check_kind` registry (`DATA-MODEL.md` §3.12), and
several gaps it records are now closed in the models — for example `CERTIFICATE` is an MVP
resource type and SBOM snapshots are MVP evidence. The unresolved ones it names, notably a
query-based check kind and a storage/volume type, remain genuine: they are listed in
`DATA-MODEL.md` §16 as later-phase contracts.

**Guiding principle (from `DOMAIN-MODEL.md` §17):**
_Know what you operate. Understand how it connects. See what needs attention. Maintain it with confidence._

---

## Part 1 — What we run

The reference deployment is a single-node Kubernetes cluster hosting K9Ops itself, its
observability stack, and the external connectivity path that lets operators reach it. It is the
canonical K9Ops Herd described in `DOMAIN-MODEL.md` §17.1, extended with the two additional
concerns of the current revision.

### 1.1 Physical and platform

| Layer | Detail | Notes |
|---|---|---|
| **Host** | One dedicated server (VPS or bare metal) | OS: Debian 13. SSH access from the K9Ops control plane. |
| **Kubernetes** | Single-node cluster (`k9ops-prod`) | Runtime: containerd. Distribution: k3s, kubeadm, or equivalent — assumed k3s for this example. |
| **Namespaces** | `k9ops`, `kube-system`, `monitoring` | K9Ops workloads live in `k9ops`; Prometheus/Grafana in `monitoring`; cluster-critical workloads in `kube-system`. |
| **Persistent storage** | `local-path` StorageClass (k3s default) | Pods that need persistence mount a PVC; the PV is provisioned on the node's local disk. |

### 1.2 K9Ops workloads

| Workload | Kind | Purpose | Availability |
|---|---|---|---|
| `k9ops-web` | Deployment | K9Ops API + web UI | Always required |
| `k9ops-worker` | Deployment | Background runners: scheduler, check executor, findings reconciliation | Always required; may be scaled to 0 during quiet periods |

### 1.3 Observability workloads

| Workload | Kind | Purpose | Persistence | Availability |
|---|---|---|---|---|
| `prometheus` | StatefulSet | Metrics backend; scrapes the cluster and K9Ops workloads | PVC `prometheus-data` (TSDB) | Important; K9Ops can operate without live metric queries but degrades |
| `grafana` | Deployment | Dashboard UI; reads from Prometheus | ConfigMap only (no PVC in this scenario) | Optional for K9Ops operation; human-facing |
| `postgresql` | StatefulSet | K9Ops relational store | PVC `postgresql-data` (PGDATA) | Required; K9Ops state lives here |
| `opensearch` | StatefulSet | Log backend | PVC `opensearch-data` (index store) | Important; K9Ops can operate without live log queries but degrades |

### 1.4 Connectivity workloads

| Workload | Kind | Purpose | Availability |
|---|---|---|---|
| `tailscale-operator` | Deployment + RBAC | Manages a tailscaled proxy for the K9Ops ingress; exposes `k9ops-web` on the Tailscale mesh | Important; without it, operators cannot reach K9Ops externally, but in-cluster operation continues |

### 1.5 Cluster services (not pods)

- `kube-apiserver`, `controller-manager`, `scheduler`, `etcd` — static pods or k3s-internal.
- `kubelet` — systemd unit on the node (or in a container for k3s).
- `containerd` — systemd unit on the node.
- Ingress or LoadBalancer Service exposing `k9ops-web` on the cluster network.
- PersistentVolumeClaims backing `prometheus`, `postgresql`, and `opensearch`.

### 1.6 External dependencies

| Dependency | Role | Reachability requirement |
|---|---|---|
| **Tailscale control plane** | Coordination server for the Tailscale mesh; authenticates nodes and distributes routes | `tailscale-operator` must reach it outbound over HTTPS |
| **Tailscale mesh (user side)** | The private network operators join from their workstations | Operators must be joined to the tailnet to reach K9Ops |
| **Public DNS** | Name that resolves to the Tailscale 100.x address (split-DNS MagicDNS or a public A record) | Operators' workstations must resolve it |
| **OS package mirror** | Debian apt sources | `k9ops-worker` and `SSH_HOST_HEALTH` reach the mirror outbound |

Tailscale gives the cluster a private IPv4 (100.x.y.z) reachable only over the tailnet. The
public internet never sees the K9Ops API or UI. This is materially different from the previous
version of this document, which assumed the cluster was directly internet-facing.

---

## Part 2 — How K9Ops models it

All resources below are members of a single system-managed Herd, `k9ops-self`
(`herds.is_system_managed = TRUE`), with one Environment: `production`
(`kind = PRODUCTION`, `reachability_mode = DIRECT_REACHABLE`, `lifecycle_state = ACTIVE`).

Note on `reachability_mode`: `DIRECT_REACHABLE` refers to **the K9Ops control plane's ability to
reach the Environment**, not external users' ability to reach K9Ops. Tailscale outages affect
operator access, not the control plane's in-cluster access — and therefore do not flip
`reachability_mode`. This is the distinction codified in `DOMAIN-MODEL.md` §3.2 and §8.5.

### 2.1 Resource inventory

| # | Type | Name | Category | Criticality | Notes |
|---|---|---|---|---|---|
| 1 | `HOST` | `k9ops-node-01` | PHYSICAL | CRITICAL | The server. SSH reachable. |
| 2 | `K8S_CLUSTER` | `k9ops-prod` | VIRTUAL | CRITICAL | The cluster as a whole. |
| 3 | `K8S_NODE` | `k9ops-node-01` | VIRTUAL | CRITICAL | The Kubernetes node (single-node setup — same machine as #1). |
| 4 | `K8S_NAMESPACE` | `k9ops` | RUNTIME | IMPORTANT | K9Ops namespace. |
| 5 | `K8S_NAMESPACE` | `monitoring` | RUNTIME | IMPORTANT | Observability namespace. |
| 6 | `K8S_WORKLOAD` | `k9ops-web` | RUNTIME | CRITICAL | K9Ops API + UI. |
| 7 | `K8S_WORKLOAD` | `k9ops-worker` | RUNTIME | CRITICAL | Background runners. |
| 8 | `K8S_WORKLOAD` | `prometheus` | RUNTIME | IMPORTANT | Metrics backend. |
| 9 | `K8S_WORKLOAD` | `grafana` | RUNTIME | IMPORTANT | Dashboard UI. |
| 10 | `K8S_WORKLOAD` | `postgresql` | RUNTIME | CRITICAL | Database runtime. |
| 11 | `K8S_WORKLOAD` | `opensearch` | RUNTIME | IMPORTANT | Log backend. |
| 12 | `K8S_WORKLOAD` | `tailscale-operator` | RUNTIME | IMPORTANT | Mesh connectivity for operators. |
| 13 | `DATABASE` | `k9ops-db` | DATA | CRITICAL | Logical relational store, realized by `postgresql` + volume. |
| 14 | `VOLUME` | `postgresql-data` | DATA | CRITICAL | PVC backing the database. 50 GiB requested. |
| 15 | `VOLUME` | `opensearch-data` | DATA | IMPORTANT | PVC backing the log index. 100 GiB requested. |
| 16 | `VOLUME` | `prometheus-data` | DATA | IMPORTANT | PVC backing the TSDB. 50 GiB requested. |
| 17 | `EXTERNAL_ENDPOINT` | `tailscale-control` | EXTERNAL | IMPORTANT | Tailscale coordination server (`controlplane.tailscale.com`). |
| 18… | `K8S_POD` | *(ephemeral)* | RUNTIME | *(inherited)* | Live pod instances of the workloads above. Not Herd members (§2.6). |

**Canonical keys** (per `data-model.md` §5, plus proposed `VOLUME` format in §4, G13):

- `#1 HOST` → `host:machine-id:{sha256(/etc/machine-id)}`
- `#2 K8S_CLUSTER` → `k8s:cluster:{cluster_uid}`
- `#3 K8S_NODE` → `k8s:node:k8s:cluster:{cluster_uid}:{node_uid}`
- `#4/#5 K8S_NAMESPACE` → `k8s:ns:k8s:cluster:{cluster_uid}:{namespace}`
- `#6–#12 K8S_WORKLOAD` → `k8s:workload:k8s:cluster:{cluster_uid}:{namespace}:{kind}:{name}`
- `#13 DATABASE` → `db:host:machine-id:{sha256}:postgresql:k9ops`
- `#14–#16 VOLUME` *(proposed)* → `volume:{host_canonical_key}:{namespace}:{pvc_name}` — e.g. `volume:host:machine-id:{sha256}:k9ops:postgresql-data`
- `#17 EXTERNAL_ENDPOINT` → `ext:https://controlplane.tailscale.com:443/`
- `#18… K8S_POD` → `k8s:pod:k8s:cluster:{cluster_uid}:{namespace}:{pod_uid}`

### 2.2 Relationships

```mermaid
flowchart TD
    HOST[HOST<br/>k9ops-node-01]
    CLUSTER[K8S_CLUSTER<br/>k9ops-prod]
    NODE[K8S_NODE<br/>k9ops-node-01]
    NS_K9[K8S_NAMESPACE<br/>k9ops]
    NS_MON[K8S_NAMESPACE<br/>monitoring]
    WEB[K8S_WORKLOAD<br/>k9ops-web]
    WORKER[K8S_WORKLOAD<br/>k9ops-worker]
    PROM[K8S_WORKLOAD<br/>prometheus]
    GRAF[K8S_WORKLOAD<br/>grafana]
    PG[K8S_WORKLOAD<br/>postgresql]
    OS[K8S_WORKLOAD<br/>opensearch]
    TS_OP[K8S_WORKLOAD<br/>tailscale-operator]
    DB[DATABASE<br/>k9ops-db]
    VOL_PG[VOLUME<br/>postgresql-data]
    VOL_OS[VOLUME<br/>opensearch-data]
    VOL_PROM[VOLUME<br/>prometheus-data]
    TS_CTL[EXTERNAL_ENDPOINT<br/>tailscale-control]

    HOST -- HOSTS --> NODE
    CLUSTER -- CONTAINS --> NODE
    CLUSTER -- CONTAINS --> NS_K9
    CLUSTER -- CONTAINS --> NS_MON
    NS_K9 -- CONTAINS --> WEB
    NS_K9 -- CONTAINS --> WORKER
    NS_K9 -- CONTAINS --> PG
    NS_K9 -- CONTAINS --> OS
    NS_K9 -- CONTAINS --> TS_OP
    NS_MON -- CONTAINS --> PROM
    NS_MON -- CONTAINS --> GRAF
    NODE -- RUNS --> WEB
    NODE -- RUNS --> WORKER
    NODE -- RUNS --> PROM
    NODE -- RUNS --> GRAF
    NODE -- RUNS --> PG
    NODE -- RUNS --> OS
    NODE -- RUNS --> TS_OP
    WEB -- DEPENDS_ON --> DB
    WORKER -- DEPENDS_ON --> DB
    WEB -- DEPENDS_ON --> PROM
    WEB -- DEPENDS_ON --> OS
    WORKER -- DEPENDS_ON --> PROM
    GRAF -- DEPENDS_ON --> PROM
    DB -- REALIZED_BY --> PG
    PG -- DEPENDS_ON --> VOL_PG
    OS -- DEPENDS_ON --> VOL_OS
    PROM -- DEPENDS_ON --> VOL_PROM
    VOL_PG -- BACKS --> DB
    VOL_OS -- BACKS --> OS
    VOL_PROM -- BACKS --> PROM
    TS_OP -- DEPENDS_ON --> TS_CTL
    WEB -- DEPENDS_ON --> TS_OP
```

All relationships use MVP types (`HOSTS`, `CONTAINS`, `RUNS`, `DEPENDS_ON`, `BACKS`, `REALIZED_BY`).
Notably `BACKS` (domain §5.2: "provides backing infrastructure or storage") expresses the volume-
to-workload storage relationship cleanly, and `DEPENDS_ON` expresses the workload-to-volume
runtime dependency. The composition of the two captures both layers of the storage story without
needing a new relationship type.

The `WEB -- DEPENDS_ON --> TS_OP` edge expresses that external operator access routes through
the tailscale operator. This is a subtle case: `k9ops-web` is HEALTHY without Tailscale, but
*operators cannot reach it*. The criticality of `tailscale-operator` (IMPORTANT) signals the
correct operational judgment — loss of external access degrades but doesn't kill K9Ops.

### 2.3 Checks

Checks marked **H** are health checks (drive `resources.health_status` per `data-model.md` §6.2
rule 1). **I** = informational (drives findings or observability metadata only).

| Resource | Check type | Config | Interval | Kind | Notes |
|---|---|---|---|---|---|
| HOST `k9ops-node-01` | `SSH_HOST_HEALTH` | — | 60s | H | SSH reachability, load, disk, memory |
| HOST `k9ops-node-01` | `APT_SECURITY_UPDATES` | — | 6h | I | Produces `OS_SECURITY_UPDATE` / `OS_UPDATE` findings |
| HOST `k9ops-node-01` | `SYSTEMD_UNIT_STATUS` | `unitName: "k3s.service"` | 60s | H | |
| HOST `k9ops-node-01` | `SYSTEMD_UNIT_STATUS` | `unitName: "containerd.service"` | 60s | H | |
| K8S_CLUSTER `k9ops-prod` | `HTTP_ENDPOINT` | `url: "https://localhost:6443/readyz"` | 60s | H | Requires API server TLS config in `config_json` |
| K8S_NODE `k9ops-node-01` | `HTTP_ENDPOINT` | `url: "http://localhost:10248/healthz"` | 60s | H | Kubelet liveness |
| K8S_WORKLOAD `k9ops-web` | `HTTP_ENDPOINT` | `url: "http://k9ops-web.k9ops.svc:8080/health"` | 60s | H | |
| K8S_WORKLOAD `k9ops-worker` | *(none standard)* | — | — | — | **G3** — no worker-health check type |
| K8S_WORKLOAD `prometheus` | `HTTP_ENDPOINT` | `url: "http://prometheus.monitoring.svc:9090/-/healthy"` | 60s | H | |
| K8S_WORKLOAD `grafana` | `HTTP_ENDPOINT` | `url: "http://grafana.monitoring.svc:3000/api/health"` | 60s | H | |
| K8S_WORKLOAD `postgresql` | *(none — see DATABASE)* | — | — | — | Workload health derives from the DATABASE check |
| K8S_WORKLOAD `opensearch` | `HTTP_ENDPOINT` | `url: "http://opensearch.k9ops.svc:9200/_cluster/health"` | 60s | H | |
| K8S_WORKLOAD `tailscale-operator` | `HTTP_ENDPOINT` | `url: "http://tailscale-operator.k9ops.svc:9002/healthz"` | 60s | H | Operator exposes `/healthz` on port 9002 |
| DATABASE `k9ops-db` | `DB_CONNECTIVITY` | `engine: "postgresql"`, `host: "postgresql.k9ops.svc"`, `port: 5432`, `database: "k9ops"`, `secretRef: "..."` | 60s | H | Runs from `CONTROL_PLANE` |
| VOLUME `postgresql-data` | *(none standard)* | — | — | — | **G13** — no volume-capacity check type; see workaround |
| VOLUME `opensearch-data` | *(none standard)* | — | — | — | **G13** |
| VOLUME `prometheus-data` | *(none standard)* | — | — | — | **G13** |
| EXTERNAL_ENDPOINT `tailscale-control` | `HTTP_ENDPOINT` | `url: "https://controlplane.tailscale.com/health"` | 300s | H | Public Tailscale coordination server health |
| K8S_POD *(all)* | *(none)* | — | — | — | Pod health covered by the parent workload's HTTP check |

**Workarounds for the gaps in this table:**

- `k9ops-worker` health → **G3** (needs `PROMQL_QUERY`)
- Volume capacity → **G13** (needs `PROMQL_QUERY` on `kubelet_volume_stats_*`)

The workaround for both is the same: add a `PROMQL_QUERY` check type. This remains the single
highest-leverage addition to the MVP check vocabulary. See §4, G3 and G13.

### 2.4 Observability sources

`observability_sources` rows. New since v0.1: volumes (metric source), tailscale operator
(metric source):

| Resource | Signal | Backend | `backend_ref` | `resource_selector_json` |
|---|---|---|---|---|
| HOST `k9ops-node-01` | METRICS | prometheus | `http://prometheus.monitoring.svc:9090` | `{"job": "node-exporter", "instance": "k9ops-node-01:9100"}` |
| K8S_NODE `k9ops-node-01` | METRICS | prometheus | same | `{"job": "kubelet", "node": "k9ops-node-01"}` |
| K8S_WORKLOAD `k9ops-web` | METRICS | prometheus | same | `{"job": "k9ops-web"}` |
| K8S_WORKLOAD `k9ops-web` | LOGS | opensearch | `http://opensearch.k9ops.svc:9200` | `{"index": "logs-k9ops-web-*"}` |
| K8S_WORKLOAD `k9ops-worker` | METRICS | prometheus | same | `{"job": "k9ops-worker"}` |
| K8S_WORKLOAD `k9ops-worker` | LOGS | opensearch | same | `{"index": "logs-k9ops-worker-*"}` |
| K8S_WORKLOAD `prometheus` | METRICS | prometheus | same | `{"job": "prometheus"}` *(self-scrape)* |
| K8S_WORKLOAD `grafana` | LOGS | opensearch | same | `{"index": "logs-grafana-*"}` |
| K8S_WORKLOAD `postgresql` | METRICS | prometheus | same | `{"job": "postgres-exporter", "instance": "postgresql.k9ops.svc:9187"}` |
| K8S_WORKLOAD `postgresql` | LOGS | opensearch | same | `{"index": "logs-postgresql-*"}` |
| K8S_WORKLOAD `opensearch` | METRICS | prometheus | same | `{"job": "opensearch-exporter"}` |
| K8S_WORKLOAD `tailscale-operator` | METRICS | prometheus | same | `{"job": "tailscale-operator"}` |
| DATABASE `k9ops-db` | METRICS | prometheus | same | `{"job": "postgres-exporter", "instance": "postgresql.k9ops.svc:9187"}` |
| VOLUME `postgresql-data` | METRICS | prometheus | same | `{"__name__": "kubelet_volume_stats_*", "persistentvolumeclaim": "postgresql-data"}` |
| VOLUME `opensearch-data` | METRICS | prometheus | same | `{"__name__": "kubelet_volume_stats_*", "persistentvolumeclaim": "opensearch-data"}` |
| VOLUME `prometheus-data` | METRICS | prometheus | same | `{"__name__": "kubelet_volume_stats_*", "persistentvolumeclaim": "prometheus-data"}` |

The volume metric sources are populated (so dashboards and PromQL queries can see capacity
trends), but without a `PROMQL_QUERY` check they do not drive `health_status`. This is the
"observable but not evaluated" state — a deliberate and honest MVP limitation.

### 2.5 Expected health picture (steady state)

| Layer | Status | Reason |
|---|---|---|
| HOST `k9ops-node-01` | `HEALTHY` | All checks pass |
| K8S_CLUSTER `k9ops-prod` | `HEALTHY` | `/readyz` passes |
| K8S_NODE `k9ops-node-01` | `HEALTHY` | kubelet healthy |
| `k9ops-web` | `HEALTHY` | `/health` passes |
| `k9ops-worker` | `UNKNOWN` | **G3** — no check |
| `prometheus` | `HEALTHY` | |
| `grafana` | `HEALTHY` | |
| `postgresql` | `HEALTHY` | Derived from `k9ops-db` check |
| `opensearch` | `HEALTHY` | |
| `tailscale-operator` | `HEALTHY` | `/healthz` passes |
| `k9ops-db` | `HEALTHY` | DB_CONNECTIVITY passes |
| `postgresql-data` | `UNKNOWN` | **G13** — no volume check |
| `opensearch-data` | `UNKNOWN` | **G13** |
| `prometheus-data` | `UNKNOWN` | **G13** |
| `tailscale-control` | `HEALTHY` | External endpoint healthy |
| Environment `production` | `DEGRADED` | CRITICAL resources with UNKNOWN: `k9ops-worker`, `postgresql-data`. IMPORTANT resources with UNKNOWN: `opensearch-data`, `prometheus-data`. |
| Herd `k9ops-self` | `DEGRADED` | Same reason |

The steady state is `DEGRADED`. This is *informative* — it flags the operator's attention on
the two genuinely important unknowns (worker health and database volume) rather than pretending
everything is fine. It also quantifies the cost of the current check-type gaps: four resources
sit at UNKNOWN because the MVP lacks `PROMQL_QUERY`.

### 2.6 Health roll-up walkthroughs

Six scenarios exercise the roll-up rules. Pod churn is bounded by
`ephemeral_resource_retention_days`, and pods are excluded from Herd membership (roll-up ignores
them).

**Scenario A — `k9ops-web` pod crashes (unchanged).**

1. `HTTP_ENDPOINT` on `k9ops-web` → `FAIL` → `k9ops-web` `health_status = CRITICAL`.
2. Environment `production` → `CRITICAL`. Herd `k9ops-self` → `CRITICAL`.
3. Old pod ages out via ephemeral policy; new pod gets a new UID. No duplicate workload.

**Scenario B — PostgreSQL data volume fills up (new).**

1. No check catches this directly (G13). But `DB_CONNECTIVITY` starts failing when PG refuses
   writes → `k9ops-db` `health_status = CRITICAL`.
2. Environment `production` → `CRITICAL`. Herd → `CRITICAL`.
3. Operator investigates. The volume metric source (§2.4) shows `available_bytes ≈ 0` on
   `postgresql-data` in Grafana or via a PromQL query. Root cause identified.
4. **With G13 fixed (PromQL check on `postgresql-data`),** the volume itself would go `CRITICAL`
   first — the operator sees the storage failure before the database error surfaces. Much
   better.

**Scenario C — Node disk fills up (unchanged).**

1. `SSH_HOST_HEALTH` on `k9ops-node-01` returns `WARN` or `FAIL`.
2. `DEGRADED` or `CRITICAL` propagates. `maintenance_status` on HOST is untouched.

**Scenario D — Prometheus is down (unchanged).**

1. `prometheus` → `CRITICAL`.
2. Environment → `DEGRADED` (IMPORTANT, not CRITICAL). Herd → `DEGRADED`.

**Scenario E — Tailscale control plane is down (new).**

1. `tailscale-control` external check → `FAIL`. `tailscale-control` → `CRITICAL`.
2. `tailscale-operator` → also `CRITICAL` (it depends on the control plane).
3. Environment `production` → `DEGRADED` (both are IMPORTANT). Herd → `DEGRADED`.
4. Operator access is impaired — the K9Ops UI is unreachable from workstations. But in-cluster
   operation continues; checks still run; findings still generate.
5. `k9ops-web` `health_status` stays `HEALTHY` — its `/health` endpoint works in-cluster.
6. This is exactly the distinction the domain model draws between environment reachability and
   external user access. The Environment `reachability_mode` was `DIRECT_REACHABLE` before,
   during, and after the outage — because the *control plane* was never affected.

**Scenario F — Tailscale operator is down but control plane is healthy (new).**

1. `tailscale-operator` `/healthz` → `FAIL` → `tailscale-operator` → `CRITICAL`.
2. Environment → `DEGRADED` (IMPORTANT). Herd → `DEGRADED`.
3. Operators cannot reach K9Ops externally. But `k9ops-web` and all its dependencies are still
   healthy in-cluster. K9Ops continues operating; it just cannot be observed from outside.
4. **Self-observation circularity matters here (G7):** if the operator also relies on K9Ops's
   own alerts to know K9Ops is unreachable, they won't find out. External heartbeat / uptime
   monitor is essential.

### 2.7 What the graph looks like

The K9Ops Herd view would show:

- **Top-level:** HOST, K8S_CLUSTER, K8S_NODE, nine workloads, one DATABASE, three VOLUMEs, one
  EXTERNAL_ENDPOINT (16 top-level shapes).
- **Expanded namespaces:** two K8S_NAMESPACE nodes containing their workloads.
- **Drilled-in workloads:** pods as ephemeral children.
- **Storage view:** three VOLUME nodes, each with `BACKS` edges to its consumer workload and
  `DEPENDS_ON` from the workload.
- **Connectivity view:** `tailscale-operator` → `tailscale-control` external endpoint, plus
  `k9ops-web` → `tailscale-operator` (operator access path).
- **Health badges:** green, amber, and grey (`UNKNOWN`) markers per the table in §2.5.

A glance shows about six green nodes, four amber (worker + volumes), one grey (`tailscale-
control` if it's flapping). Drill into `postgresql-data` and see its metrics in Prometheus.
Drill into `tailscale-operator` and see the logs in OpenSearch.

---

## Part 3 — What the model covers well

These are places where the domain model and the data model handle the reference deployment
without friction:

| Capability | Domain | Data model | Notes |
|---|---|---|---|
| Multi-layer abstraction | §4.5, §5.1 | §3.7, §3.11, §5 | HOST → CLUSTER → NODE → WORKLOAD → POD chain works. New in v0.2: VOLUME sits at the DATA layer alongside DATABASE. |
| Storage dependency modeling via `BACKS` | §5.2 | §3.11 | `VOLUME -- BACKS --> WORKLOAD` captures the storage relationship without a new type. |
| External services via `EXTERNAL_ENDPOINT` | §4.3, §10.1 | §3.7, §5 | Tailscale's control plane fits cleanly as `EXTERNAL_ENDPOINT`. No new type needed. |
| Mixed-technology composition (K8s + external) | §4.4, §5.1 | §3.11 | `tailscale-operator` (K8s) + `tailscale-control` (external) compose naturally via `DEPENDS_ON`. |
| Shared observability backend for many resources | §10.1–10.2 | §3.9 | Now includes volume metric selectors. `observability_sources` scales to any number of consumers. |
| Independent health / security / maintenance dimensions | §8.7 | §3.7, §6.2 | A `VULNERABLE` HOST (OS updates pending) can still be operationally `HEALTHY`. |
| Criticality-driven roll-up | §3.5 | §3.10, §6.3 | Tailscale at `IMPORTANT` → DEGRADED on outage, not CRITICAL. Correct operational distinction. |
| Pod ephemerality with retention | §4.2, §13 | §5 | Pod restarts don't duplicate workloads. |
| System-managed self Herd | §15 | §3.5 | `k9ops-self` isn't special-cased. |
| Discovery + manual enrichment | §13 | §3.8, §5 | Both work together; discovery finds what it can, manual entry fills gaps. |
| Secrets never in the DB | §7.1 | §1 | `secret_ref` on all config paths. |
| Findings with bounded growth | §11 | §3.13 | Multi-finding plus retention. |
| Environmental reachability ≠ external access | §3.2, §8.5 | §3.6 `reachability_mode` | Tailscale outages don't flip the environment's reachability posture. |

All of this passes the "does it satisfy my own needs" test.

---

## Part 4 — Where the model needs work

Gaps surfaced by attempting to model this reference deployment faithfully. None are blockers for
MVP; each should be resolved in Phase 2 or documented as an accepted limitation.

### G1 — HOST vs K8S_NODE duplication in single-node setups

*(unchanged from v0.1)* — Minor. Link with `HOSTS`; use consistent naming. Document as
intentional.

### G2 — `K8S_CLUSTER` health check depends on the observed endpoint

*(unchanged from v0.1)* — Self-observation circularity. Document in operator UI; external probe
in Phase 2.

### G3 — No worker-health check type

*(unchanged from v0.1)* — `k9ops-worker` `health_status = UNKNOWN`. Same fix as G13 below
(`PROMQL_QUERY`).

### G4 — `observability_sources` not structurally linked to backend resource

*(unchanged from v0.1)* — Add nullable `backend_resource_id UUID FK -> resources(id)` to
`observability_sources`. Small schema addition; unlocks the "backend down → which consumers are
affected?" query.

### G5 — *(now folded into G13)*

Volume capacity was flagged here in v0.1; formalised below as G13 with a proposed resource
type.

### G6 — No Ingress / LoadBalancer / Service resource type

*(unchanged from v0.1, but sharpened by v0.2)* — External reachability depends on ingress + LB +
the Service resource, none of which are first-class. In v0.2, the `k9ops-web -- DEPENDS_ON -->
tailscale-operator` edge documents the operator-access path at the workload level, but the
underlying Ingress + Service objects are not modeled. Phase 2: consider `K8S_INGRESS` and
`K8S_SERVICE` types, or model ingress as an attribute of `k9ops-web`.

### G7 — Self-observation circularity

*(unchanged from v0.1)* — Fundamental. Documented; external heartbeat needed. **Sharpened in
v0.2:** the Tailscale scenario (E/F) makes this concrete — if K9Ops's own public health is down,
the operator won't know via K9Ops. The K9Ops Herd description should point at an external
monitor.

### G8 — Grafana dashboard associations deferred

*(unchanged from v0.1)* — Phase 2, as planned.

### G9 — Static pods (`kube-apiserver`, `etcd`, etc.) have no clean home

*(unchanged from v0.1)* — Phase 2 decision: exclude from discovery, or add `K8S_STATIC_POD`
sub-kind.

### G10 — `DOCKER_ENGINE` doesn't cover containerd

*(unchanged from v0.1)* — Rename to `CONTAINER_RUNTIME`, add `runtime_kind` attribute.

### G11 — No generic query check type

*(unchanged from v0.1)* — Same fix as G3/G13 (`PROMQL_QUERY`).

### G12 — External services and their local proxies need a modelling pattern (new)

**What it looks like:** Tailscale is a *composite*: an external coordination server
(`tailscale-control`) and a local proxy (`tailscale-operator`). Together they provide operator
connectivity. Neither alone does. Currently modeled as two independent resources linked by
`DEPENDS_ON`. This works, but readers may wonder "where is *Tailscale* the thing?"

**What the model does:** Allows composition via `DEPENDS_ON` between the two, plus a conceptual
resource (`CONCEPTUAL` type) with `REALIZED_BY` edges if the operator wants to express the
composite explicitly.

**Practical impact:** Low. The two-resource pattern is honest — it models what exists (a control
plane and a local operator), not an abstraction. But for dashboard / Herd-summary purposes,
having a single "Tailscale" node the user can drill into is nicer.

**Recommendation:** Provide an optional `CONCEPTUAL` "tailscale" resource with `REALIZED_BY`
edges to `tailscale-control` and `tailscale-operator`. This demonstrates §4.5 of the domain
model (progressive refinement) and gives operators a single clickable node for the "Tailscale
integration" concept without overriding the concrete resources.

### G13 — Persistent volumes need a first-class resource type (new; formalises G5)

**What it looks like:** PVCs back `postgresql`, `opensearch`, and `prometheus`. None of the
current MVP types model storage. The `DATABASE` type models the *logical database*, not the
*volume* that holds its data. Modeling `postgresql-data` as a DATABASE would be wrong
semantically — a volume isn't a database; it's storage that backs one.

**What the model does:** Nothing today. Volume rows would have to be shoehorned into an existing
type or excluded.

**Practical impact:** Storage capacity, I/O performance, and disk-full events are invisible to
K9Ops. If `postgresql-data` fills up, the failure is detected only indirectly (via
`DB_CONNECTIVITY` failing) — too late for graceful intervention.

**Proposal:** Add a `VOLUME` resource type (`DATA` category) with the following:

| Aspect | Value |
|---|---|
| `type` | `VOLUME` |
| `category` | `DATA` |
| `canonical_key` | `volume:{host_canonical_key}:{namespace}:{pvc_name}` (for K8s PVCs) or `volume:{storage_backend}:{owner_key}:{identifier}` (generic) |
| `attributes_json` | `storageBackend` (`pvc` / `pv` / `hostPath` / `nfs` / `block`), `capacityBytes`, `storageClass`, `pvName`, `accessModes` |
| Health check | Requires `PROMQL_QUERY` on `kubelet_volume_stats_*` (still G3-dependent) |
| Relationships | `postgresql` — `DEPENDS_ON` → `postgresql-data`; `postgresql-data` — `BACKS` → `k9ops-db` |
| Findings | `VOLUME` is not a natural finding subject in the near-term; findings on storage capacity would fall under `CONFIG_DRIFT` (Phase 2) |

Until `VOLUME` exists, the workaround is:
1. Add `observability_sources` rows for the volumes (done in §2.4) so metrics are queryable.
2. Add a `PROMQL_QUERY` check once available (G3) to evaluate capacity.
3. Meanwhile, the operator relies on Grafana dashboards to see volume trends.

**Recommendation:** Add `VOLUME` to the Phase 2 `ResourceType` enum along with the `PROMQL_QUERY`
check type. These two additions together close G13 and much of G5.

### G14 — External service liveness checks need remote execution (new)

**What it looks like:** `tailscale-control`'s `HTTP_ENDPOINT` check runs from `CONTROL_PLANE`
(in-cluster). If the cluster's outbound connectivity to the Tailscale control plane is broken,
the check correctly reports FAIL. But that failure might be a *local* network problem, not a
Tailscale outage. The operator can't tell from a single check whether "Tailscale is down" or
"our outbound route is broken."

**What the model does:** The `execution_location` field distinguishes `CONTROL_PLANE` from
`EXTERNAL_ENDPOINT`, but the execution infrastructure for `EXTERNAL_ENDPOINT` is Phase 2. In
MVP, all checks run from `CONTROL_PLANE`.

**Practical impact:** Ambiguous root causes. The operator learns from experience which failures
are local vs. remote, but the model doesn't help disambiguate.

**Workaround:** Add *two* `HTTP_ENDPOINT` checks on `tailscale-control`: one from
`CONTROL_PLANE` and (Phase 2) one from `EXTERNAL_ENDPOINT`. If both fail, Tailscale is likely
down. If only the control-plane check fails, the local route is broken.

**Recommendation:** Phase 2 support for `execution_location = EXTERNAL_ENDPOINT`, at which
point this becomes a standard pattern rather than a gap.

---

## Part 5 — Assessment

### 5.1 Does the model cover this deployment?

Yes, substantially. Of the fourteen gaps:

- **Three** are check-type gaps that reduce fidelity (**G3, G11, G13**), and **G13** in turn
  exposes the missing `VOLUME` type. All three collapse into two additions: `PROMQL_QUERY` check
  type and `VOLUME` resource type.
- **Three** are model-naming or schema-nicety gaps (**G1, G9, G10**). None break correctness.
- **Three** are deferred features already tracked (**G4, G8**, plus **G7** as documented
  limitation).
- **Two** are new structural observations added by v0.2 (**G12** composition pattern, **G14**
  remote execution).
- **Three** are fundamental limitations requiring operational guidance (**G2, G7**, and partly
  **G14**) — no schema change fixes self-observation circularity.

The core operational picture works today with the MVP model + these two Phase-2 additions. The
`k9ops-self` Herd, populated according to this document, will:

- Show per-resource health with correct criticality-weighted roll-up.
- Correctly distinguish operator-access impairment (Tailscale down → DEGRADED) from operational
  failure (web pod down → CRITICAL).
- Surface storage capacity as an unknown rather than a false green — the system is honest about
  what it cannot yet measure.
- Preserve pod churn without proliferating resources.
- Model external + in-cluster composite services (Tailscale) via composition, not special-casing.

This is exactly the operational picture described in `VISION.md` §1.

### 5.2 What to prioritise

Ranked by impact:

1. **`PROMQL_QUERY` check type** (Phase 2). Unlocks **G3, G11, G13**, plus dozens of other
   metric-driven signals. Single highest-leverage addition.
2. **`VOLUME` resource type** (Phase 2). Closes **G13** structurally. Pairs naturally with
   `PROMQL_QUERY`.
3. **`backend_resource_id` FK on `observability_sources`** (**G4**). Small schema change, real
   operational payoff.
4. **Document self-observation circularity** in the K9Ops Herd UI (**G7**). Pure UX.
5. **`CONCEPTUAL` "tailscale" node pattern** (**G12**). Documents a composition idiom; no schema
   change.
6. **`DOCKER_ENGINE → CONTAINER_RUNTIME` rename** (**G10**). Small, forward-looking.
7. **Static-pod handling decision** (**G9**). Phase 2.
8. **`dashboard_associations` Phase 2** (**G8**). Already on roadmap; keep prioritised.

Nothing in this list invalidates `data-model.md` v1.6.0. Each item either adds a check type,
adds a resource type, adds a nullable column, or improves naming. The schema is not structurally
wrong — it is structurally complete for what it currently promises, and the gaps are visible
*because* the model is honest about what it does and does not cover.

---

## Appendix A — Full resource table (as K9Ops would display it)

**Header:** Herd health `DEGRADED` — "3 volumes UNKNOWN, k9ops-worker UNKNOWN. See findings."

| Name | Type | Health | Security | Maintenance | Findings |
|---|---|---|---|---|---|
| k9ops-node-01 | HOST | HEALTHY | CLEAN | UP_TO_DATE | 0 |
| k9ops-prod | K8S_CLUSTER | HEALTHY | UNKNOWN | UNKNOWN | — |
| k9ops-node-01 | K8S_NODE | HEALTHY | UNKNOWN | UNKNOWN | — |
| k9ops-web | K8S_WORKLOAD | HEALTHY | UNKNOWN | UNKNOWN | — |
| k9ops-worker | K8S_WORKLOAD | UNKNOWN | UNKNOWN | UNKNOWN | — |
| prometheus | K8S_WORKLOAD | HEALTHY | UNKNOWN | UNKNOWN | — |
| grafana | K8S_WORKLOAD | HEALTHY | UNKNOWN | UNKNOWN | — |
| postgresql | K8S_WORKLOAD | HEALTHY | UNKNOWN | UNKNOWN | — |
| opensearch | K8S_WORKLOAD | HEALTHY | UNKNOWN | UNKNOWN | — |
| tailscale-operator | K8S_WORKLOAD | HEALTHY | UNKNOWN | UNKNOWN | — |
| k9ops-db | DATABASE | HEALTHY | CLEAN | UP_TO_DATE | 0 |
| postgresql-data | VOLUME | UNKNOWN | UNKNOWN | UNKNOWN | — |
| opensearch-data | VOLUME | UNKNOWN | UNKNOWN | UNKNOWN | — |
| prometheus-data | VOLUME | UNKNOWN | UNKNOWN | UNKNOWN | — |
| tailscale-control | EXTERNAL_ENDPOINT | HEALTHY | UNKNOWN | UNKNOWN | — |

**Findings panel:** (empty in steady state; populated on next `APT_SECURITY_UPDATES` if OS is
missing updates).

**Notifications panel (Phase 2):** (empty).

**Actions panel:** "No maintenance operations permitted — all resources are `OBSERVE_ONLY`."

**External links panel:** "Grafana: k9ops-self overview →" (Phase 2; in MVP, this is a link in
the Herd description).

---

## Appendix B — Data model row set (illustrative)

### `herds`

| slug | name | is_system_managed | health_status |
|---|---|---|---|
| `k9ops-self` | K9Ops (self) | TRUE | DEGRADED |

### `herd_environments`

| slug | kind | ephemeral | reachability_mode | lifecycle_state | health_status |
|---|---|---|---|---|---|
| `production` | PRODUCTION | FALSE | DIRECT_REACHABLE | ACTIVE | DEGRADED |

### `herd_resources` (Herd members; pods excluded)

| resource | criticality | role_in_herd |
|---|---|---|
| HOST k9ops-node-01 | CRITICAL | SHARED_INFRA |
| K8S_CLUSTER k9ops-prod | CRITICAL | SHARED_INFRA |
| K8S_NODE k9ops-node-01 | CRITICAL | SHARED_INFRA |
| K8S_NAMESPACE k9ops | IMPORTANT | PRIMARY |
| K8S_NAMESPACE monitoring | IMPORTANT | PRIMARY |
| K8S_WORKLOAD k9ops-web | CRITICAL | PRIMARY |
| K8S_WORKLOAD k9ops-worker | CRITICAL | PRIMARY |
| K8S_WORKLOAD prometheus | IMPORTANT | DEPENDENCY |
| K8S_WORKLOAD grafana | IMPORTANT | DEPENDENCY |
| K8S_WORKLOAD postgresql | CRITICAL | PRIMARY |
| K8S_WORKLOAD opensearch | IMPORTANT | DEPENDENCY |
| K8S_WORKLOAD tailscale-operator | IMPORTANT | DEPENDENCY |
| DATABASE k9ops-db | CRITICAL | PRIMARY |
| VOLUME postgresql-data | CRITICAL | DEPENDENCY |
| VOLUME opensearch-data | IMPORTANT | DEPENDENCY |
| VOLUME prometheus-data | IMPORTANT | DEPENDENCY |
| EXTERNAL_ENDPOINT tailscale-control | IMPORTANT | DEPENDENCY |

### `resource_relationships`

Per §2.2 diagram. Key new edges vs v0.1:

| source | type | target |
|---|---|---|
| `postgresql` | DEPENDS_ON | `postgresql-data` |
| `postgresql-data` | BACKS | `k9ops-db` |
| `opensearch` | DEPENDS_ON | `opensearch-data` |
| `opensearch-data` | BACKS | `opensearch` |
| `prometheus` | DEPENDS_ON | `prometheus-data` |
| `prometheus-data` | BACKS | `prometheus` |
| `tailscale-operator` | DEPENDS_ON | `tailscale-control` |
| `k9ops-web` | DEPENDS_ON | `tailscale-operator` |

### `checks` (from §2.3)

Fourteen check definitions, all `enabled = TRUE`, per §2.3.

### `observability_sources` (from §2.4)

Sixteen rows, all `enabled = TRUE`.

### `resource_findings`

Zero rows in steady state. Populated on the next successful `APT_SECURITY_UPDATES` check on
`k9ops-node-01`.

---

## Appendix C — Open questions for the K9Ops maintainers

1. **Ship with reference checks?** Should `k9ops-self` ship with a pre-configured check set
   (§2.3) or leave discovery to the operator? **Recommendation:** ship safe defaults
   (host health, cluster readyz, k9ops web health, tailscale operator health) as
   *suggested* checks the operator enables.

2. **Auto-create `k9ops-self` on installation?** Per `DOMAIN-MODEL.md` §15. **Recommendation:**
   yes — Herd exists from installation; resources appear as discovery finds them; UI shows
   "discovering..." until first discovery completes.

3. **`VOLUME` type name?** Alternatives: `STORAGE`, `PVC`, `VOLUME`. **Recommendation:**
   `VOLUME` — technology-independent, matches domain model §2.1's agnosticism principle.

4. **Tailscale conceptual node?** Should the reference Herd include an optional `CONCEPTUAL`
   `tailscale` node with `REALIZED_BY` edges to the two concrete resources? **Recommendation:**
   yes, as an optional enrichment — demonstrates progressive refinement (§4.5) and provides
   a clickable node for the "Tailscale integration" concept. Not required for correctness.

5. **External endpoint health execution location in MVP?** All checks currently run from
   `CONTROL_PLANE`. **Recommendation:** document explicitly in the UI that "external endpoint
   checks run from the control plane; local route problems are indistinguishable from remote
   outages until Phase 2 adds EXTERNAL_ENDPOINT execution."

6. **Volume retention and disposal?** When a PVC is deleted, its `VOLUME` resource should become
   `DECOMMISSIONED` (retained for audit) — the same soft-lifecycle pattern as other resources.
   **Recommendation:** confirm this in the `VOLUME` type definition.

_End of document._