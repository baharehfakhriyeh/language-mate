Set-StrictMode -Version 2.0
$ErrorActionPreference = "Stop"
$script:ProjectRoot = Split-Path -Parent $PSScriptRoot
$script:Namespace = "languagemate"
$script:AppDeployment = "languagemate"
$script:PostgresStatefulSet = "postgres"
$script:ImageTag = "languagemate:1.0.0"
$script:RuntimeDirectory = Join-Path $script:ProjectRoot ".languagemate"
$script:PortForwardPidFile = Join-Path $script:RuntimeDirectory "port-forward.pid"
$script:PortForwardLogFile = Join-Path $script:RuntimeDirectory "port-forward.log"
$script:PortForwardErrorFile = Join-Path $script:RuntimeDirectory "port-forward-error.log"

function Write-Info([string]$Message) { Write-Host "[LanguageMate] $Message" -ForegroundColor Cyan }
function Write-Warn([string]$Message) { Write-Warning "[LanguageMate] $Message" }

function Invoke-Checked {
    param([string]$FilePath, [string[]]$Arguments, [switch]$Capture)
    if ($Capture) {
        $output = & $FilePath @Arguments
        if ($LASTEXITCODE -ne 0) { throw "Command failed ($LASTEXITCODE): $FilePath $($Arguments -join ' ')" }
        return ($output -join [Environment]::NewLine)
    }
    & $FilePath @Arguments
    if ($LASTEXITCODE -ne 0) { throw "Command failed ($LASTEXITCODE): $FilePath $($Arguments -join ' ')" }
}
function Get-CommandPath([string]$Name) {
    $command = Get-Command $Name -ErrorAction SilentlyContinue
    if (-not $command) { throw "Required command '$Name' was not found. Install it and ensure it is on PATH." }
    return $command.Source
}
function Initialize-RuntimeDirectory {
    if (-not (Test-Path $script:RuntimeDirectory)) { New-Item -ItemType Directory -Path $script:RuntimeDirectory -Force | Out-Null }
}
function Assert-ClusterAvailable {
    $kubectl = Get-CommandPath "kubectl"
    $context = Invoke-Checked $kubectl @("config", "current-context") -Capture
    Write-Info "Kubernetes context: $context"
    Invoke-Checked $kubectl @("get", "nodes")
    $nodes = Invoke-Checked $kubectl @("get", "nodes", "--no-headers") -Capture
    if ($nodes -notmatch "\sReady\s") { throw "No Kubernetes node is Ready. Start Docker Desktop Kubernetes and retry." }
}
function Ensure-Namespace {
    $kubectl = Get-CommandPath "kubectl"
    Invoke-Checked $kubectl @("apply", "-f", (Join-Path $script:ProjectRoot "deploy/kubernetes/namespace.yaml"))
}
function Ensure-Secrets {
    $kubectl = Get-CommandPath "kubectl"

    $secretDirectory = Join-Path $script:ProjectRoot "deploy/kubernetes/secrets"
    $environmentFile = Join-Path $secretDirectory "application.env"
    $clientSecretFile = Join-Path $secretDirectory "google-drive-client-secret.json"

    if (-not (Test-Path $environmentFile -PathType Leaf)) {
        throw "Missing $environmentFile. Copy application.env.example to application.env and add your credentials."
    }

    if (-not (Test-Path $clientSecretFile -PathType Leaf)) {
        throw "Missing $clientSecretFile. Copy your Google Drive OAuth client-secret JSON into deploy/kubernetes/secrets/."
    }

    Write-Info "Applying Kubernetes Secret (credential values are not displayed)."

    # Create or update the Secret from application.env.
    $secretYaml = & $kubectl create secret generic languagemate-secrets `
        --namespace $script:Namespace `
        "--from-env-file=$environmentFile" `
        --dry-run=client -o yaml

    if ($LASTEXITCODE -ne 0) {
        throw "Failed to generate the Kubernetes Secret manifest from application.env."
    }

    $secretYaml | & $kubectl apply -f -

    if ($LASTEXITCODE -ne 0) {
        throw "Failed to apply the Kubernetes Secret environment variables."
    }

    # Add the Google Drive client-secret JSON to the same Secret.
    $fileBytes = [System.IO.File]::ReadAllBytes($clientSecretFile)
    $encodedFile = [Convert]::ToBase64String($fileBytes)

    $patch = @{
        data = @{
            "google-drive-client-secret.json" = $encodedFile
        }
    } | ConvertTo-Json -Depth 5 -Compress

    $patchFile = Join-Path $env:TEMP "languagemate-secret-patch.json"

    try {
        [System.IO.File]::WriteAllText(
            $patchFile,
            $patch,
            [System.Text.UTF8Encoding]::new($false)
        )

        & $kubectl patch secret languagemate-secrets `
            --namespace $script:Namespace `
            --type=merge `
            --patch-file $patchFile

        if ($LASTEXITCODE -ne 0) {
            throw "Failed to add the Google Drive client-secret JSON to the Kubernetes Secret."
        }
    }
    finally {
        Remove-Item $patchFile -Force -ErrorAction SilentlyContinue
    }
}
function Wait-ForPostgres {
    $kubectl = Get-CommandPath "kubectl"
    Write-Info "Waiting for PostgreSQL..."
    Invoke-Checked $kubectl @("rollout", "status", "statefulset/$script:PostgresStatefulSet", "--namespace", $script:Namespace, "--timeout=5m")
}
function Wait-ForApp {
    $kubectl = Get-CommandPath "kubectl"
    Write-Info "Waiting for LanguageMate..."
    Invoke-Checked $kubectl @("rollout", "status", "deployment/$script:AppDeployment", "--namespace", $script:Namespace, "--timeout=6m")
}
function Wait-ForPodsDeleted([string]$Selector) {
    $kubectl = Get-CommandPath "kubectl"
    $pods = Invoke-Checked $kubectl @("get", "pods", "--namespace", $script:Namespace, "--selector=$Selector", "--output=name") -Capture
    if (-not [string]::IsNullOrWhiteSpace($pods)) {
        Invoke-Checked $kubectl @("wait", "--for=delete", "pod", "--selector=$Selector", "--namespace", $script:Namespace, "--timeout=90s")
    }
}
function Get-AppPodName {
    $kubectl = Get-CommandPath "kubectl"
    $pod = Invoke-Checked $kubectl @("get", "pods", "--namespace", $script:Namespace, "--selector=app=languagemate", "--output=jsonpath={.items[0].metadata.name}") -Capture
    if ([string]::IsNullOrWhiteSpace($pod)) { throw "No LanguageMate Pod was found." }
    return $pod.Trim()
}
function Initialize-DriveTokenVolume {
    $kubectl = Get-CommandPath "kubectl"
    $pod = Get-AppPodName
    $remoteDirectory = "/home/languagemate/.languagemate/credentials/google-drive-tokens"
    $existing = Invoke-Checked $kubectl @("exec", "--namespace", $script:Namespace, $pod, "--", "sh", "-c", "find '$remoteDirectory' -mindepth 1 -maxdepth 1 -print -quit") -Capture
    if (-not [string]::IsNullOrWhiteSpace($existing)) { Write-Info "Google Drive token volume already contains data; leaving it unchanged."; return }
    $hostTokenDirectory = Join-Path $env:USERPROFILE ".languagemate/credentials/google-drive-tokens"
    if (-not (Test-Path $hostTokenDirectory -PathType Container)) { Write-Warn "Token volume is empty and no host token directory was found. OAuth may require authorization before Drive operations work."; return }
    if (@(Get-ChildItem -Force $hostTokenDirectory).Count -eq 0) { Write-Warn "Host Google Drive token directory is empty. Skipping token initialization."; return }
    Write-Info "Initializing the empty Google Drive token volume from the host directory."
    Push-Location $env:USERPROFILE
    try { Invoke-Checked $kubectl @("cp", ".\.languagemate\credentials\google-drive-tokens\.", "$($script:Namespace)/$($pod):$remoteDirectory/") }
    finally { Pop-Location }
    Write-Info "Restarting LanguageMate to load the initialized token volume."
    Invoke-Checked $kubectl @("rollout", "restart", "deployment/$script:AppDeployment", "--namespace", $script:Namespace)
    Wait-ForApp
}
function Test-LocalHealth {
    try {
        $live = Invoke-RestMethod -Uri "http://127.0.0.1:9091/actuator/health/liveness" -TimeoutSec 3
        $ready = Invoke-RestMethod -Uri "http://127.0.0.1:9091/actuator/health/readiness" -TimeoutSec 3
        return @{ Liveness = [string]$live.status; Readiness = [string]$ready.status }
    } catch { return $null }
}
function Stop-PortForward {
    if (-not (Test-Path $script:PortForwardPidFile)) { return }
    $pidText = (Get-Content $script:PortForwardPidFile -Raw).Trim()
    $processId = 0
    if ([int]::TryParse($pidText, [ref]$processId)) {
        $process = Get-CimInstance Win32_Process -Filter "ProcessId = $processId" -ErrorAction SilentlyContinue
        if ($process -and $process.CommandLine -match "kubectl.*port-forward.*service/languagemate") {
            Stop-Process -Id $processId -Force -ErrorAction SilentlyContinue
            Write-Info "Stopped the managed localhost port-forward."
        }
    }
    Remove-Item $script:PortForwardPidFile -Force -ErrorAction SilentlyContinue
}
function Start-PortForward {
    Initialize-RuntimeDirectory
    $health = Test-LocalHealth
    if ($health -and $health.Readiness -eq "UP") { Write-Info "LanguageMate is already reachable at http://127.0.0.1:9091."; return }
    Stop-PortForward
    $listener = Get-NetTCPConnection -LocalAddress 127.0.0.1 -LocalPort 9091 -State Listen -ErrorAction SilentlyContinue
    if ($listener) { throw "Port 9091 is already in use. Stop the process using it before starting LanguageMate." }
    $kubectl = Get-CommandPath "kubectl"
    $process = Start-Process -FilePath $kubectl -ArgumentList @("port-forward", "--address", "127.0.0.1", "service/languagemate", "9091:9091", "--namespace", $script:Namespace) -WindowStyle Hidden -PassThru -RedirectStandardOutput $script:PortForwardLogFile -RedirectStandardError $script:PortForwardErrorFile
    Set-Content -Path $script:PortForwardPidFile -Value $process.Id -Encoding ASCII
    for ($attempt = 0; $attempt -lt 20; $attempt++) {
        Start-Sleep -Milliseconds 500
        if ($process.HasExited) { Remove-Item $script:PortForwardPidFile -Force -ErrorAction SilentlyContinue; throw "kubectl port-forward exited unexpectedly. Check $script:PortForwardLogFile." }
        $health = Test-LocalHealth
        if ($health -and $health.Readiness -eq "UP") { Write-Info "MCP endpoint ready: http://127.0.0.1:9091/mcp"; return }
    }
    throw "Port-forward started but health did not become UP. Check $script:PortForwardLogFile."
}
function Show-Status {
    $kubectl = Get-CommandPath "kubectl"
    Assert-ClusterAvailable
    Invoke-Checked $kubectl @("get", "pods,pvc,services", "--namespace", $script:Namespace)
    Invoke-Checked $kubectl @("get", "deployment", "--namespace", $script:Namespace)
    Invoke-Checked $kubectl @("get", "statefulset", "--namespace", $script:Namespace)
    $health = Test-LocalHealth
    if ($health) {
        Write-Host "Local liveness:  $($health.Liveness)"
        Write-Host "Local readiness: $($health.Readiness)"
        Write-Host "MCP endpoint:    http://127.0.0.1:9091/mcp"
    } else { Write-Warn "Local endpoint is not responding. Run 'start' to start workloads and port-forwarding." }
}
function Build-LanguageMateImage {
    Write-Info "Building the application and running Maven tests..."
    Push-Location $script:ProjectRoot
    try {
        Invoke-Checked (Join-Path $script:ProjectRoot "mvnw.cmd") @("clean", "package")
        $docker = Get-CommandPath "docker"
        Invoke-Checked $docker @("build", "-t", $script:ImageTag, ".")
    } finally { Pop-Location }
}
function Complete-LanguageMateDeployment([switch]$RestartApplication) {
    $kubectl = Get-CommandPath "kubectl"
    Write-Info "Applying Kubernetes resources..."
    Invoke-Checked $kubectl @("apply", "-k", (Join-Path $script:ProjectRoot "deploy/kubernetes"))
    Wait-ForPostgres
    if ($RestartApplication) {
        Invoke-Checked $kubectl @("rollout", "restart", "deployment/$script:AppDeployment", "--namespace", $script:Namespace)
    }
    Wait-ForApp
    Initialize-DriveTokenVolume
    Start-PortForward
    Write-Info "Deployment is ready. Verify an MCP session and tool call from your MCP client."
    Write-Warn "Kubernetes readiness and HTTP health do not replace an MCP client verification."
}
function Deploy-LanguageMate {
    Assert-ClusterAvailable
    Ensure-Namespace
    Ensure-Secrets
    Build-LanguageMateImage
    Complete-LanguageMateDeployment -RestartApplication
}
function Fresh-Deploy-LanguageMate {
    Assert-ClusterAvailable
    Ensure-Namespace
    Ensure-Secrets

    Write-Warn "Fresh deployment permanently deletes the PostgreSQL PVC and all data stored in it."
    Write-Info "The Google Drive token PVC and Kubernetes Secret will be preserved."
    $confirmation = Read-Host "Type DELETE to continue with a fresh PostgreSQL database"
    if ($confirmation -cne "DELETE") {
        Write-Info "Fresh deployment cancelled. No workloads or persistent volumes were deleted."
        return
    }

    # Build before deleting anything, so Maven or Docker build failures preserve the current database.
    Build-LanguageMateImage

    $kubectl = Get-CommandPath "kubectl"
    Stop-PortForward

    Write-Info "Deleting the LanguageMate Deployment so it releases the database connection..."
    Invoke-Checked $kubectl @(
        "delete", "deployment/$script:AppDeployment",
        "--namespace", $script:Namespace,
        "--ignore-not-found=true",
        "--wait=true",
        "--timeout=120s"
    )

    Write-Info "Deleting the PostgreSQL StatefulSet..."
    Invoke-Checked $kubectl @(
        "delete", "statefulset/$script:PostgresStatefulSet",
        "--namespace", $script:Namespace,
        "--ignore-not-found=true",
        "--wait=true",
        "--timeout=120s"
    )

    Write-Info "Deleting the PostgreSQL data claim: postgres-data-postgres-0"
    Invoke-Checked $kubectl @(
        "delete", "pvc/postgres-data-postgres-0",
        "--namespace", $script:Namespace,
        "--ignore-not-found=true",
        "--wait=true",
        "--timeout=120s"
    )

    # Reapply all manifests. The separate Google Drive token PVC is not deleted.
    Complete-LanguageMateDeployment
}
function Start-LanguageMate {
    Assert-ClusterAvailable
    $kubectl = Get-CommandPath "kubectl"
    Invoke-Checked $kubectl @("scale", "statefulset/$script:PostgresStatefulSet", "--replicas=1", "--namespace", $script:Namespace)
    Wait-ForPostgres
    Invoke-Checked $kubectl @("scale", "deployment/$script:AppDeployment", "--replicas=1", "--namespace", $script:Namespace)
    Wait-ForApp
    Start-PortForward
}
function Stop-LanguageMate {
    $kubectl = Get-CommandPath "kubectl"
    Stop-PortForward
    Assert-ClusterAvailable
    Write-Info "Gracefully scaling down workloads. PVCs are retained."
    Invoke-Checked $kubectl @("scale", "deployment/$script:AppDeployment", "--replicas=0", "--namespace", $script:Namespace)
    Wait-ForPodsDeleted "app=languagemate"
    Invoke-Checked $kubectl @("scale", "statefulset/$script:PostgresStatefulSet", "--replicas=0", "--namespace", $script:Namespace)
    Wait-ForPodsDeleted "app=postgres"
    Write-Info "Stopped. PostgreSQL and Google Drive token PVCs were not deleted."
}
