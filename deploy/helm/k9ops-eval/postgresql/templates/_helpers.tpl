{{- define "k9ops-eval-postgresql.labels" -}}
app.kubernetes.io/name: k9ops-postgresql
app.kubernetes.io/component: database
app.kubernetes.io/instance: {{ .Release.Name }}
k9ops.io/profile: evaluation
{{- end -}}
