param(
    [Parameter(Position = 0)]
    [ValidateSet("deploy", "start", "stop", "status", "logs")]
    [string]$Command = "status",
    [switch]$Follow
)
. (Join-Path $PSScriptRoot "common.ps1")
try {
    switch ($Command) {
        "deploy" { Deploy-LanguageMate }
        "start" { Start-LanguageMate }
        "stop" { Stop-LanguageMate }
        "status" { Show-Status }
        "logs" {
            $kubectl = Get-CommandPath "kubectl"
            $arguments = @("logs", "deployment/languagemate", "--namespace", $script:Namespace, "--all-containers=true", "--tail=200")
            if ($Follow) { $arguments += "-f" }
            Invoke-Checked $kubectl $arguments
        }
    }
} catch {
    Write-Error $_
    exit 1
}
