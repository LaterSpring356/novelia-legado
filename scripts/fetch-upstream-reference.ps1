param(
    [Parameter(Mandatory = $true)]
    [string]$Branch,
    [string]$Remote = "upstream",
    [string]$ReferenceRemote = "upstream-reference"
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

function Invoke-Git {
    param([Parameter(ValueFromRemainingArguments = $true)][string[]]$Arguments)
    & git @Arguments
    if ($LASTEXITCODE -ne 0) {
        throw "git $($Arguments -join ' ') failed with exit code $LASTEXITCODE"
    }
}

Invoke-Git check-ref-format --branch $Branch | Out-Null
$destination = "refs/remotes/$ReferenceRemote/$Branch"
Invoke-Git fetch --no-tags $Remote "refs/heads/${Branch}:$destination" | Out-Null
$sha = (Invoke-Git rev-parse $destination | Out-String).Trim()

Write-Host "Fetched upstream reference only:"
Write-Host "  Source     : $Remote/$Branch"
Write-Host "  Local ref  : $ReferenceRemote/$Branch"
Write-Host "  Commit     : $sha"
Write-Warning "Do not merge this ref into main/dev/stable. Port selected commits through a codex/upstream-* branch based on dev."
