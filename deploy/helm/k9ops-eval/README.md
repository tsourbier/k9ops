# K9Ops evaluation bundle (not production)

`k9ops-eval` is a separate umbrella chart for a first Kubernetes look. It
deploys the production `k9ops` chart together with:

- a throwaway PostgreSQL 16 StatefulSet with an 8 GiB volume and a random
  credential Secret (`k9ops-db`);
- OpenBao in **dev mode** (`k9ops-openbao`), which is unsealed, in-memory and
  loses all data on restart;
- a self-signed TLS sidecar so `Secure` cookies and HSTS work without
  cert-manager.

The production chart and `k9ops install` never create these resources.

## Install

```bash
TOKEN=$(openssl rand -hex 24)
helm dependency build deploy/helm/k9ops-eval
helm upgrade --install k9ops-eval deploy/helm/k9ops-eval \
  --namespace k9ops-eval --create-namespace \
  --set k9opsEval.openbaoToken="$TOKEN" \
  --set openbao.server.dev.devRootToken="$TOKEN"
```

The two token values must match; the chart fails closed otherwise. Store the
token if you need to run recovery commands later.

```bash
kubectl -n k9ops-eval get pods
kubectl -n k9ops-eval port-forward svc/k9ops-eval 8443:80
```

Open `https://localhost:8443`, accept the self-signed certificate, then run the
installer inside the application pod:

```bash
POD=$(kubectl -n k9ops-eval get pod -l app.kubernetes.io/name=k9ops \
  -o jsonpath='{.items[0].metadata.name}')
kubectl -n k9ops-eval exec -it "$POD" -- java -jar /app/k9ops.jar cli install
```

## Limitations

- No backup, HA, tuning or upgrade path for PostgreSQL.
- OpenBao dev data is lost on restart; MFA enrolments must be repeated.
- TLS is self-signed and the certificate lives only in the pod.
- Resource names are fixed (`k9ops-db`, `k9ops-openbao`, `k9ops-postgresql`,
  `k9ops-eval-nginx`); use one release per namespace.
- The OpenBao chart creates an `auth-delegator` ClusterRoleBinding for its
  service account. Review it before using the chart in a shared cluster.
- Do not expose this release through a public Ingress.

## Cleanup

```bash
helm uninstall k9ops-eval -n k9ops-eval
kubectl -n k9ops-eval delete pvc -l app.kubernetes.io/instance=k9ops-eval
kubectl delete namespace k9ops-eval
```
