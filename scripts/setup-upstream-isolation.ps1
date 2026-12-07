param(
    [string]$Remote = "upstream"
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

$root = (Invoke-Git rev-parse --show-toplevel | Out-String).Trim()
Push-Location $root
try {
    Invoke-Git config --replace-all "remote.$Remote.fetch" "+refs/heads/main:refs/remotes/$Remote/main" | Out-Null
    Invoke-Git config "remote.$Remote.tagOpt" "--no-tags" | Out-Null

    # main must never pull directly from upstream. Upstream sync is an explicit,
    # reviewed operation; dev/stable may only receive selected changes through codex branches.
    & git branch --unset-upstream main 2>$null
    if ($LASTEXITCODE -ne 0) {
        Write-Host "main has no upstream tracking configuration to remove."
    }

    Invoke-Git fetch --prune --no-tags $Remote | Out-Null

    $allowed = "refs/remotes/$Remote/main"
    $refs = Invoke-Git for-each-ref --format="%(refname)" "refs/remotes/$Remote"
    foreach ($ref in $refs) {
        if ($ref -and $ref -ne $allowed -and $ref -notlike "refs/remotes/$Remote/HEAD") {
            & git update-ref -d "$ref"
            if ($LASTEXITCODE -ne 0) {
                throw "failed to delete stale upstream ref: $ref"
            }
        }
    }

    Write-Host "Upstream isolation configured."
    Write-Host "  Auto-fetched ref : $Remote/main"
    Write-Host "  Parallel refs    : fetch explicitly into upstream-reference/*"
    Write-Host "  main tracking    : disabled"
} finally {
    Pop-Location
}
