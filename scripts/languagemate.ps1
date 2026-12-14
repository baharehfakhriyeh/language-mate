param(
    [Parameter(Position = 0)]
    [ValidateSet("deploy", "fresh-deploy", "start", "stop", "status", "logs")]
    [string]$Command = "status",
    [switch]$Follow
)
. (Join-Path $PSScriptRoot "common.ps1")
try {
    switch ($Command) {
        "deploy" { Deploy-LanguageMate }
        "fresh-deploy" { Fresh-Deploy-LanguageMate }
        "start" { Start-LanguageMate }
        "stop" { Stop-LanguageMate }
        "status" { Show-Status }
        "logs" {
            $kubectl = Get-CommandPath "kubectl"

            $tailCommand = "tail -n 100 /home/languagemate/.languagemate/logs/language-mate.log"
            if ($Follow) {
                $tailCommand += " -f"
            }

            Invoke-Checked $kubectl @(
                "exec",
                "deployment/languagemate",
                "--namespace", $script:Namespace,
                "--container=languagemate",
                "--",
                "sh", "-c", $tailCommand
            )
        }

    }
} catch {
    Write-Error $_
    exit 1
}
