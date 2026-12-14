# Local Docker Desktop Kubernetes deployment

This guide deploys the single-replica LanguageMate application and PostgreSQL with pgvector to Docker Desktop Kubernetes. PostgreSQL remains internal to the cluster. The MCP endpoint is exposed to the host only with loopback-bound port forwarding.

## PowerShell deployment manager

The repository includes a PowerShell command script for the common local lifecycle operations. Run these commands from the project root:

```powershell
# First deployment or deployment after changing application code (preserves existing data)
.\scripts\languagemate.ps1 deploy

# Destructive: create a fresh PostgreSQL database (preserves Google Drive tokens)
.\scripts\languagemate.ps1 fresh-deploy

# Start existing workloads and the localhost MCP endpoint without rebuilding
.\scripts\languagemate.ps1 start

# Inspect workloads, persistent claims, and local health
.\scripts\languagemate.ps1 status

# Show the latest application logs, or follow them
.\scripts\languagemate.ps1 logs
.\scripts\languagemate.ps1 logs -Follow

# Stop the app and database while retaining their persistent claims
.\scripts\languagemate.ps1 stop
```

Before the first `deploy`, prepare the two ignored local secret files described below. The deploy command runs `mvnw.cmd clean package` (including the Maven test suite), builds the pinned local image, applies the Kubernetes resources, waits for PostgreSQL and LanguageMate, and initializes the Google Drive token PVC only when it is empty. It then starts a hidden, loopback-only port-forward process. Its PID and output logs are stored under the git-ignored `.languagemate/` directory.

The `fresh-deploy` command asks for the exact confirmation `DELETE`, builds and tests the application image before deleting anything, deletes the app Deployment and PostgreSQL StatefulSet, deletes only the PostgreSQL data claim (`postgres-data-postgres-0`), then reapplies the manifests and waits for the new database and app. It preserves the Google Drive token PVC and does not delete the Kubernetes Secret. The Secret is refreshed from the local `application.env` and Google Drive client-secret files before confirmation. It is destructive and must not be used for ordinary application updates. If the build fails, the existing database has not yet been deleted.

The `start` command does not rebuild the image. It starts PostgreSQL first, waits for its rollout, then starts the app and localhost port-forward. The `stop` command stops the managed port-forward, waits for the app Pod to terminate before scaling PostgreSQL down, and does not delete either PVC. If port 9091 is already used by another process, startup reports the conflict instead of terminating that unrelated process.

The script reports Kubernetes readiness and HTTP health separately from MCP protocol verification. After `deploy` or `start`, confirm that your MCP client can connect to `http://127.0.0.1:9091/mcp`, list tools, and make a harmless tool call.

## Prerequisites

- Docker Desktop with its Kubernetes cluster enabled and selected as the current `kubectl` context.
- `docker` and `kubectl` available in PowerShell. `kubectl` must include Kustomize support (`kubectl kustomize`).
- Java 25 and the Maven Wrapper for building the application.
- The Docker image is built automatically by the PowerShell `deploy` command. For the manual workflow below, build it from the project root first.
- The existing Google Drive OAuth client-secret file and token directory on the host.
- Gemini and Groq API keys, plus a local PostgreSQL password.

Confirm the cluster is available:

```powershell
kubectl config current-context
kubectl get nodes
```

## Create local Kubernetes Secrets

The files under `deploy/kubernetes/secrets/` are ignored by Git except for the safe example file. Copy and edit the environment example, then copy the Google Drive OAuth client-secret file into that directory:

```powershell
Copy-Item deploy/kubernetes/secrets/application.env.example deploy/kubernetes/secrets/application.env
Copy-Item "$env:USERPROFILE\.languagemate\credentials\google-drive-client-secret.json" deploy/kubernetes/secrets/google-drive-client-secret.json
notepad deploy/kubernetes/secrets/application.env
```

Set a unique local PostgreSQL username/password and your Gemini and Groq keys in `application.env`. Do not paste credential values into source files or commit either local secret file.

Kubernetes Secret values are base64-encoded in the Kubernetes API representation. Base64 is encoding, not encryption; Kubernetes Secrets are not automatically encrypted at rest unless encryption at rest is configured for the cluster. Treat the local cluster and these secret files as sensitive.

Create the namespace and Secret. The command generates the Secret manifest in memory and applies it without writing generated secret values to the repository:

```powershell
kubectl apply -f deploy/kubernetes/namespace.yaml
kubectl create secret generic languagemate-secrets `
  --namespace languagemate `
  --from-env-file=deploy/kubernetes/secrets/application.env `
  --dry-run=client -o yaml | kubectl apply -f -
```
```powershell 
$fileBytes = [System.IO.File]::ReadAllBytes(
    "deploy/kubernetes/secrets/google-drive-client-secret.json"
)

$encodedFile = [Convert]::ToBase64String($fileBytes)

$patch = @{
    data = @{
        "google-drive-client-secret.json" = $encodedFile
    }
} | ConvertTo-Json -Depth 5 -Compress

$patchFile = Join-Path $env:TEMP "languagemate-secret-patch.json"

[System.IO.File]::WriteAllText(
    $patchFile,
    $patch,
    [System.Text.UTF8Encoding]::new($false)
)

try {
    kubectl patch secret languagemate-secrets `
        --namespace languagemate `
        --type=merge `
        --patch-file $patchFile
}
finally {
    Remove-Item $patchFile -Force -ErrorAction SilentlyContinue
}
```
```powershell
kubectl describe secret languagemate-secrets --namespace languagemate
```

The Secret contains `POSTGRES_USER`, `POSTGRES_PASSWORD`, `GEMINI_API_KEY`, `GROQ_API_KEY`, and the mounted `google-drive-client-secret.json` file. When any value changes, recreate/apply the Secret and restart the affected workload.

## Build and deploy

Build the image from the project root. Docker Desktop Kubernetes uses the local image with `IfNotPresent`:

```powershell
docker build -t languagemate:1.0.0 .
```

Render the Kustomize resources, then apply them:

```powershell
kubectl kustomize deploy/kubernetes
kubectl apply -k deploy/kubernetes
kubectl rollout status statefulset/postgres --namespace languagemate --timeout=5m
kubectl rollout status deployment/languagemate --namespace languagemate --timeout=6m
kubectl get pods,pvc,services --namespace languagemate
```

The app Pod has an init container that waits for PostgreSQL to accept connections. Flyway then runs through the application's normal startup. PostgreSQL uses `pgvector/pgvector:0.8.7-pg18`, a pinned PostgreSQL 18 image tag that includes pgvector. PostgreSQL 18 stores its cluster under `/var/lib/postgresql/18/docker`; the persistent volume is mounted at `/var/lib/postgresql`.

Kustomize creates persistent claims for the PostgreSQL data directory and Google Drive tokens. Ordinary Deployment updates do not delete either claim. The StatefulSet also retains its database claim if the StatefulSet is deleted or scaled down.

## Initialize the persistent Google Drive token volume

The client-secret file is mounted read-only at the existing application path. The token directory is a separate persistent volume at `/home/languagemate/.languagemate/credentials/google-drive-tokens/`. An init container prepares that volume with owner UID/GID `10001` and mode `0700` before the app starts. This is required because Google's `FileDataStoreFactory` sets owner-only POSIX permissions on its token directory; `fsGroup` alone does not make that chmod succeed. The application itself runs as UID/GID `10001`.

Copy the existing host token files into the claim once. This does not copy them into the image or source repository:

```powershell
$appPod = kubectl get pod --namespace languagemate --selector app=languagemate --output "jsonpath={.items[0].metadata.name}"
Push-Location $env:USERPROFILE
kubectl cp ".\.languagemate\credentials\google-drive-tokens\." "languagemate/${appPod}:/home/languagemate/.languagemate/credentials/google-drive-tokens/"
Pop-Location
kubectl rollout restart deployment/languagemate --namespace languagemate
kubectl rollout status deployment/languagemate --namespace languagemate --timeout=6m
```

The copy command transfers the token files into the mounted PVC; the container user owns the copied files. Protect the host token directory and do not include token contents in logs or issue reports. Subsequent OAuth token updates are written directly to the PVC.

## Verify probes and MCP access

For the manual workflow, start a loopback-only port forward in a PowerShell window and leave it running. When using the deployment manager above, it starts and manages this process in the background:

```powershell
kubectl port-forward --address 127.0.0.1 service/languagemate 9091:9091 --namespace languagemate
```

In another window, check the health groups. Health responses show status only, not component details:

```powershell
Invoke-RestMethod http://127.0.0.1:9091/actuator/health/liveness
Invoke-RestMethod http://127.0.0.1:9091/actuator/health/readiness
```

Readiness includes Spring's readiness state and PostgreSQL health. Liveness excludes database health so a temporary database outage does not trigger application restarts. The HTTP probes run on port `9091`; a startup probe allows up to five minutes for application startup and database migrations. The MCP Host/Origin filter bypasses only the three health paths; its existing local checks remain in place for MCP requests.

Configure an MCP client to connect to `http://127.0.0.1:9091/mcp` while the port-forward is active. Verify it can establish a Streamable HTTP session, list tools, and make a harmless call such as `get_settings`. Do not bind the port-forward to `0.0.0.0`.

Only `/actuator/health` is exposed by Spring Boot. Detailed health information is disabled, and no separate management port is configured.

## Verify persistence after Pod replacement

For a concrete PostgreSQL volume check, create a temporary marker table and row in the local deployment:

```powershell
@'
CREATE TABLE IF NOT EXISTS phase16_persistence_check (marker integer PRIMARY KEY);
INSERT INTO phase16_persistence_check VALUES (16) ON CONFLICT DO NOTHING;
SELECT * FROM phase16_persistence_check;
'@ | kubectl exec -i --namespace languagemate postgres-0 -- sh -c 'psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB"'
```

Delete the PostgreSQL Pod and wait for its StatefulSet replacement, then verify the marker remains:

```powershell
kubectl delete pod postgres-0 --namespace languagemate
kubectl rollout status statefulset/postgres --namespace languagemate --timeout=5m
kubectl exec --namespace languagemate postgres-0 -- sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -c "SELECT * FROM phase16_persistence_check;"'
"DROP TABLE IF EXISTS phase16_persistence_check;" | kubectl exec -i --namespace languagemate postgres-0 -- sh -c 'psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB"'
```

To check token-volume persistence, list the token filenames, replace the LanguageMate Pod, and list the filenames again:

```powershell
$appPod = kubectl get pod --namespace languagemate --selector app=languagemate --output "jsonpath={.items[0].metadata.name}"
kubectl exec --namespace languagemate $appPod -- sh -c 'ls -la /home/languagemate/.languagemate/credentials/google-drive-tokens'
kubectl delete pod $appPod --namespace languagemate
kubectl rollout status deployment/languagemate --namespace languagemate --timeout=6m
$appPod = kubectl get pod --namespace languagemate --selector app=languagemate --output "jsonpath={.items[0].metadata.name}"
kubectl exec --namespace languagemate $appPod -- sh -c 'ls -la /home/languagemate/.languagemate/credentials/google-drive-tokens'
```

Then verify MCP connectivity again. The Deployment uses a recreate strategy so two application replicas do not overlap while mounting the single-writer token claim.

## Update the local deployment

After rebuilding the local image, restart the Deployment to use the new image with the same tag. This preserves PostgreSQL data and Google Drive tokens. For a deliberately empty PostgreSQL database, use `fresh-deploy` instead:

```powershell
docker build -t languagemate:1.0.0 .
kubectl rollout restart deployment/languagemate --namespace languagemate
kubectl rollout status deployment/languagemate --namespace languagemate --timeout=6m
```

Kustomize configuration can be reapplied with `kubectl apply -k deploy/kubernetes`. Do not delete PVCs as part of ordinary updates; deleting claims can delete local database or OAuth token data.

## Verification boundary

Applying manifests, successful Pod readiness, MCP client connectivity, and persistence checks are separate deployment verifications. The repository configuration alone does not establish that Docker Desktop Kubernetes has successfully deployed or verified these behaviors; record the actual local command results after running the steps above.
