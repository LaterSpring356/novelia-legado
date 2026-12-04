param(
    [Parameter(Mandatory = $true)]
    [string]$Tag,

    [string]$GiteaRemote = "origin",
    [string]$GitHubRemote = "github",

    [switch]$Push
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

function Invoke-Git {
    param([Parameter(ValueFromRemainingArguments = $true)][string[]]$Arguments)
    $output = & git @Arguments 2>&1
    if ($LASTEXITCODE -ne 0) {
        throw "git $($Arguments -join ' ') failed:`n$($output -join "`n")"
    }
    return ($output | Out-String).Trim()
}

function Require-Remote([string]$name) {
    $url = Invoke-Git remote get-url $name
    if (-not $url) { throw "missing remote: $name" }
}

function Get-RemoteRefSha([string]$Remote, [string]$Ref) {
    $output = & git ls-remote $Remote $Ref 2>&1
    if ($LASTEXITCODE -ne 0) {
        throw "git ls-remote $Remote $Ref failed:`n$($output -join "`n")"
    }
    $line = @($output | Where-Object { $_ -match "\s$([regex]::Escape($Ref))$" } | Select-Object -First 1)
    if ($line.Count -eq 0) { return $null }
    return (($line[0] -split "\s+")[0])
}

function Get-RemoteTagCommit([string]$Remote, [string]$Tag) {
    $peeled = Get-RemoteRefSha $Remote "refs/tags/$Tag^{}"
    if ($peeled) { return $peeled }
    return Get-RemoteRefSha $Remote "refs/tags/$Tag"
}

function Require-CommitObject([string]$Commit, [string]$Remote) {
    & git cat-file -e "$Commit^{commit}" 2>$null
    if ($LASTEXITCODE -eq 0) { return }
    Invoke-Git fetch $Remote "+refs/heads/stable:refs/remotes/$Remote/stable" | Out-Null
    & git cat-file -e "$Commit^{commit}" 2>$null
    if ($LASTEXITCODE -ne 0) {
        throw "GitHub stable commit $Commit is not available locally after fetch"
    }
}

function New-PublicTree([string]$Commit) {
    $indexFile = Join-Path ([IO.Path]::GetTempPath()) ("novelia-public-index-" + [guid]::NewGuid().ToString("N"))
    $previousIndex = $env:GIT_INDEX_FILE
    try {
        $env:GIT_INDEX_FILE = $indexFile
        Invoke-Git read-tree $Commit | Out-Null
        & git rm -r --cached --ignore-unmatch --quiet -- plans 2>$null
        if ($LASTEXITCODE -ne 0) {
            throw "failed to remove private plans from public tree"
        }
        $tree = Invoke-Git write-tree
        $plans = Invoke-Git ls-tree -r --name-only $tree plans
        if ($plans) {
            throw "public tree still contains plans/:`n$plans"
        }
        return $tree
    }
    finally {
        if ($null -eq $previousIndex) {
            Remove-Item Env:GIT_INDEX_FILE -ErrorAction SilentlyContinue
        } else {
            $env:GIT_INDEX_FILE = $previousIndex
        }
        Remove-Item -LiteralPath $indexFile -Force -ErrorAction SilentlyContinue
    }
}


$root = Invoke-Git rev-parse --show-toplevel
Push-Location $root
try {
    Require-Remote $GiteaRemote
    Require-Remote $GitHubRemote

    $branch = Invoke-Git branch --show-current
    if ($branch -ne "stable") {
        throw "release mirroring must run from the stable branch, current branch: $branch"
    }

    $dirty = Invoke-Git status --porcelain
    if ($dirty) {
        throw "working tree is not clean:`n$dirty"
    }

    if ($Tag -notmatch '^\d+\.\d+\.\d+(-beta\.[1-9][0-9]*)?$') {
        throw "unsupported release tag: $Tag"
    }

    $head = Invoke-Git rev-parse HEAD
    $tagCommit = Invoke-Git rev-parse "$Tag^{commit}"
    if ($tagCommit -ne $head) {
        throw "tag $Tag points to $tagCommit, but stable HEAD is $head"
    }

    $version = @{}
    Get-Content "app/version.properties" | ForEach-Object {
        if ($_ -match '^([^#=]+)=(.+)$') {
            $version[$matches[1].Trim()] = $matches[2].Trim()
        }
    }
    $baseVersion = "$($version['VERSION_MAJOR']).$($version['VERSION_MINOR']).$($version['VERSION_PATCH'])"
    $tagBase = ($Tag -replace '-beta\.[1-9][0-9]*$', '')
    if ($baseVersion -ne $tagBase) {
        throw "tag base $tagBase does not match app/version.properties $baseVersion"
    }

    $upstreamCommit = (Get-Content "app/upstream.properties" | Where-Object { $_ -match '^UPSTREAM_BASE_COMMIT=' } | Select-Object -First 1) -replace '^UPSTREAM_BASE_COMMIT=', ''
    if ($upstreamCommit -notmatch '^[0-9a-fA-F]{40}$') {
        throw "UPSTREAM_BASE_COMMIT must be a full 40-character commit"
    }

    $authorName = Invoke-Git config user.name
    $authorEmail = Invoke-Git config user.email
    if (-not $authorName -or -not $authorEmail) {
        throw "git user.name and user.email must be configured for GitHub mirror commits"
    }

    Invoke-Git fetch $GiteaRemote --prune | Out-Null
    Invoke-Git fetch $GitHubRemote --prune | Out-Null

    $giteaStable = Get-RemoteRefSha $GiteaRemote "refs/heads/stable"
    if ($giteaStable -ne $head) {
        throw "$GiteaRemote/stable must point to stable HEAD before publishing; run this after the Gitea stable push"
    }

    $commitCount = Invoke-Git rev-list --count $head
    $publicTree = New-PublicTree $head
    $githubStable = Get-RemoteRefSha $GitHubRemote "refs/heads/stable"
    if ($githubStable) {
        Require-CommitObject $githubStable $GitHubRemote
    }

    $githubTagCommit = Get-RemoteTagCommit $GitHubRemote $Tag
    if ($githubTagCommit) {
        & git cat-file -e "$githubTagCommit^{commit}" 2>$null
        if ($LASTEXITCODE -ne 0) {
            Invoke-Git fetch $GitHubRemote "+refs/tags/$Tag`:refs/remotes/$GitHubRemote/tags/$Tag" | Out-Null
        }
        & git cat-file -e "$githubTagCommit^{commit}" 2>$null
        if ($LASTEXITCODE -ne 0) {
            throw "GitHub tag commit $githubTagCommit is not available locally after fetch"
        }
        $mirrorTree = Invoke-Git rev-parse "$githubTagCommit^{tree}"
        if ($mirrorTree -ne $publicTree) {
            throw "Existing GitHub tag $Tag tree $mirrorTree does not match public tree $publicTree"
        }
        $mirrorBody = Invoke-Git show -s --format=%B $githubTagCommit
        if ($mirrorBody -notmatch "(?m)^Source-Commit: $([regex]::Escape($head))\r?$") {
            throw "Existing GitHub tag $Tag does not reference source commit $head"
        }
        $mirrorCommit = $githubTagCommit
        Write-Host "Reusing GitHub mirror: $mirrorCommit"
    } else {
        $mirrorMessage = "Novelia $Tag`n`nSource-Commit: $head`nSource-Commit-Count: $commitCount`nUpstream-Base: $upstreamCommit`nPublic-Tree: $publicTree"
        $commitArgs = @("commit-tree", $publicTree)
        if ($githubStable) {
            $commitArgs += @("-p", $githubStable)
        }
        $commitArgs += @("-m", $mirrorMessage)
        $mirrorCommit = Invoke-Git @commitArgs

        $mirrorTree = Invoke-Git rev-parse "$mirrorCommit^{tree}"
        if ($mirrorTree -ne $publicTree) {
            throw "GitHub mirror tree $mirrorTree does not match public tree $publicTree"
        }
    }

    Write-Host "Release tag        : $Tag"
    Write-Host "Source commit      : $head"
    Write-Host "Source commit count: $commitCount"
    Write-Host "Public tree        : $publicTree"
    Write-Host "GitHub mirror      : $mirrorCommit"
    Write-Host "GitHub parent      : $(if ($githubStable) { $githubStable } else { '<root>' })"
    Write-Host "Gitea              : $GiteaRemote"
    Write-Host "GitHub             : $GitHubRemote"
    Write-Host "Mode               : $(if ($Push) { 'push' } else { 'dry-run (add -Push to publish)' })"

    if (-not $Push) {
        Write-Host "Dry run complete. No remote refs changed."
        $global:LASTEXITCODE = 0
        return
    }

    $giteaTag = Get-RemoteTagCommit $GiteaRemote $Tag
    if ($giteaTag -and $giteaTag -ne $head) {
        throw "$GiteaRemote tag $Tag points to $giteaTag, expected $head"
    }
    if (-not $giteaTag) {
        Invoke-Git push $GiteaRemote "refs/tags/$Tag`:refs/tags/$Tag" | Write-Host
    }

    $githubTag = Get-RemoteTagCommit $GitHubRemote $Tag
    if ($githubTag -and $githubTag -ne $mirrorCommit) {
        throw "$GitHubRemote tag $Tag already points to $githubTag, expected mirror $mirrorCommit"
    }

    if ($githubStable -ne $mirrorCommit) {
        Invoke-Git push $GitHubRemote "$mirrorCommit`:refs/heads/stable" | Write-Host
    }
    if (-not $githubTag) {
        Invoke-Git push $GitHubRemote "$mirrorCommit`:refs/tags/$Tag" | Write-Host
    }

    Invoke-Git update-ref "refs/novelia/github-mirror/$Tag" $mirrorCommit

    $giteaHead = Get-RemoteRefSha $GiteaRemote "refs/heads/stable"
    $githubHead = Get-RemoteRefSha $GitHubRemote "refs/heads/stable"
    if ($giteaHead -ne $head -or $githubHead -ne $mirrorCommit) {
        throw "remote stable SHA verification failed: source=$head gitea=$giteaHead github=$githubHead mirror=$mirrorCommit"
    }

    $giteaTagVerified = Get-RemoteTagCommit $GiteaRemote $Tag
    $githubTagVerified = Get-RemoteTagCommit $GitHubRemote $Tag
    if ($giteaTagVerified -ne $head -or $githubTagVerified -ne $mirrorCommit) {
        throw "remote tag SHA verification failed: source=$head gitea=$giteaTagVerified github=$githubTagVerified mirror=$mirrorCommit"
    }

    Write-Host "Published ${Tag}: Gitea source=$head, GitHub mirror=$mirrorCommit"
    $global:LASTEXITCODE = 0
}
finally {
    Pop-Location
}
