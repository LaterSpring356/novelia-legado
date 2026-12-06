param(
    [string]$Tag,

    [ValidateSet("auto", "dev", "stable")]
    [string]$Channel = "auto",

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

function Resolve-Channel([string]$Requested, [string]$Branch, [bool]$AllowDetached) {
    if ($Requested -eq "auto") {
        if ($Branch -in @("dev", "stable")) { return $Branch }
        throw "mirroring must run from dev or stable; current branch: $Branch"
    }
    if ($Requested -notin @("dev", "stable")) {
        throw "unsupported channel: $Requested"
    }
    if ($Branch -and $Branch -ne $Requested) {
        throw "channel $Requested must run from branch $Requested; current branch: $Branch"
    }
    if (-not $Branch -and -not $AllowDetached) {
        throw "detached HEAD mirroring requires an explicit tag"
    }
    return $Requested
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

function Require-CommitObject([string]$Commit, [string]$Remote, [string]$Branch) {
    & git cat-file -e "$Commit^{commit}" 2>$null
    if ($LASTEXITCODE -eq 0) { return }
    Invoke-Git fetch $Remote "+refs/heads/$Branch`:refs/remotes/$Remote/$Branch" | Out-Null
    & git cat-file -e "$Commit^{commit}" 2>$null
    if ($LASTEXITCODE -ne 0) {
        throw "$Remote/$Branch commit $Commit is not available locally after fetch"
    }
}

function Test-MirrorCommit([string]$Commit, [string]$SourceCommit, [string]$PublicTree) {
    & git cat-file -e "$Commit^{commit}" 2>$null
    if ($LASTEXITCODE -ne 0) { return $false }
    $mirrorTree = Invoke-Git rev-parse "$Commit^{tree}"
    if ($mirrorTree -ne $PublicTree) { return $false }
    $mirrorBody = Invoke-Git show -s --format=%B $Commit
    return $mirrorBody -match "(?m)^Source-Commit: $([regex]::Escape($SourceCommit))\r?$"
}

function New-PublicTree([string]$Commit) {
    $rootPath = Invoke-Git rev-parse --show-toplevel
    $privatePathsFile = Join-Path $rootPath "scripts/private-public-paths.txt"
    if (-not (Test-Path -LiteralPath $privatePathsFile)) {
        throw "private public-path list is missing: $privatePathsFile"
    }
    $privatePaths = @(
        Get-Content -LiteralPath $privatePathsFile |
            ForEach-Object { $_.Trim() } |
            Where-Object { $_ -and -not $_.StartsWith("#") }
    )
    if (-not $privatePaths -or $privatePaths -notcontains "plans") {
        throw "scripts/private-public-paths.txt must include plans"
    }
    $privateDocNames = @(
        "AGENTS.md",
        "CLAUDE.md",
        "GEMINI.md",
        "RELEASE.md",
        "CONTEXT.md",
        "CONTRIBUTING.md",
        "SECURITY.md",
        "SUPPORT.md",
        "CODE_OF_CONDUCT.md",
        ".cursorrules",
        ".windsurfrules",
        "copilot-instructions.md"
    )

    $indexFile = Join-Path ([IO.Path]::GetTempPath()) ("novelia-public-index-" + [guid]::NewGuid().ToString("N"))
    $previousIndex = $env:GIT_INDEX_FILE
    try {
        $env:GIT_INDEX_FILE = $indexFile
        Invoke-Git read-tree $Commit | Out-Null
        & git rm -r --cached --ignore-unmatch --quiet -- @privatePaths 2>$null
        if ($LASTEXITCODE -ne 0) {
            throw "failed to remove private paths from public tree"
        }
        $privateDocLeaks = & git ls-files | Where-Object { $privateDocNames -contains [IO.Path]::GetFileName($_) }
        if ($privateDocLeaks) {
            & git rm --cached --ignore-unmatch --quiet -- @privateDocLeaks 2>$null
            if ($LASTEXITCODE -ne 0) {
                throw "failed to remove protected documents from public tree"
            }
        }
        $tree = Invoke-Git write-tree
        $leaked = & git ls-tree -r --name-only $tree -- @privatePaths
        if ($leaked) {
            throw "public tree still contains private paths: $($leaked -join ', ')"
        }
        $docLeaks = & git ls-tree -r --name-only $tree | Where-Object { $privateDocNames -contains [IO.Path]::GetFileName($_) }
        if ($docLeaks) {
            throw "public tree still contains protected documents: $($docLeaks -join ', ')"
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

function Read-Version {
    $values = @{}
    Get-Content "app/version.properties" | ForEach-Object {
        if ($_ -match '^([^#=]+)=(.+)$') {
            $values[$matches[1].Trim()] = $matches[2].Trim()
        }
    }
    return "$($values['VERSION_MAJOR']).$($values['VERSION_MINOR']).$($values['VERSION_PATCH'])"
}

$root = Invoke-Git rev-parse --show-toplevel
Push-Location $root
try {
    Require-Remote $GiteaRemote
    Require-Remote $GitHubRemote

    $branch = Invoke-Git branch --show-current
    $channel = Resolve-Channel $Channel $branch ([bool]$Tag)

    $dirty = Invoke-Git status --porcelain
    if ($dirty) {
        throw "working tree is not clean:`n$dirty"
    }

    $head = Invoke-Git rev-parse HEAD
    $baseVersion = Read-Version
    $shortSha = Invoke-Git rev-parse --short=12 HEAD

    if ($Tag) {
        if ($channel -eq "dev") {
            $expectedTag = "$baseVersion-dev.$shortSha"
            if ($Tag -ne $expectedTag) {
                throw "dev tag must be $expectedTag for HEAD $head, got $Tag"
            }
        } elseif ($Tag -notmatch '^\d+\.\d+\.\d+(-beta\.[1-9][0-9]*)?$') {
            throw "unsupported stable release tag: $Tag"
        }

        $tagBase = ($Tag -replace '-beta\.[1-9][0-9]*$', '' -replace "-dev\.[0-9a-f]{7,40}$", '')
        if ($baseVersion -ne $tagBase) {
            throw "tag base $tagBase does not match app/version.properties $baseVersion"
        }
        $tagCommit = Invoke-Git rev-parse "$Tag^{commit}"
        if ($tagCommit -ne $head) {
            throw "tag $Tag points to $tagCommit, but $branch HEAD is $head"
        }
        if ($channel -eq "stable" -and $Tag -match '-beta\.([1-9][0-9]*)$') {
            $betaNumber = [int]$matches[1]
            $previousBeta = (Invoke-Git tag --list "$baseVersion-beta.*" --sort=-version:refname | Where-Object { $_ -ne $Tag } | Select-Object -First 1)
            $expectedBeta = 1
            if ($previousBeta -match '-beta\.([1-9][0-9]*)$') { $expectedBeta = [int]$matches[1] + 1 }
            if ($betaNumber -ne $expectedBeta) {
                throw "expected stable beta.$expectedBeta, got beta.$betaNumber"
            }
        }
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

    $giteaBranch = Get-RemoteRefSha $GiteaRemote "refs/heads/$channel"
    if ($giteaBranch -ne $head) {
        throw "$GiteaRemote/$channel must point to $branch HEAD before publishing; run this after the Gitea push"
    }

    $commitCount = Invoke-Git rev-list --count $head
    $publicTree = New-PublicTree $head
    $githubBranch = Get-RemoteRefSha $GitHubRemote "refs/heads/$channel"
    if ($githubBranch) {
        Require-CommitObject $githubBranch $GitHubRemote $channel
    }

    $mirrorCommit = $null
    $githubTagCommit = $null
    if ($Tag) {
        $githubTagCommit = Get-RemoteTagCommit $GitHubRemote $Tag
        if ($githubTagCommit) {
            Require-CommitObject $githubTagCommit $GitHubRemote $channel
            if (-not (Test-MirrorCommit $githubTagCommit $head $publicTree)) {
                throw "existing GitHub tag $Tag does not match source commit $head and public tree $publicTree"
            }
            $mirrorCommit = $githubTagCommit
            Write-Host "Reusing GitHub tag mirror: $mirrorCommit"
        }
    }
    if (-not $mirrorCommit -and $githubBranch -and (Test-MirrorCommit $githubBranch $head $publicTree)) {
        $mirrorCommit = $githubBranch
        Write-Host "Reusing GitHub branch mirror: $mirrorCommit"
    }
    if (-not $mirrorCommit) {
        $tagLine = if ($Tag) { "Release-Tag: $Tag`n" } else { "" }
        $mirrorMessage = "Novelia $channel snapshot`n`nChannel: $channel`n${tagLine}Source-Commit: $head`nSource-Commit-Count: $commitCount`nUpstream-Base: $upstreamCommit`nPublic-Tree: $publicTree"
        $commitArgs = @("commit-tree", $publicTree)
        if ($githubBranch) {
            $commitArgs += @("-p", $githubBranch)
        }
        $commitArgs += @("-m", $mirrorMessage)
        $mirrorCommit = Invoke-Git @commitArgs

        $mirrorTree = Invoke-Git rev-parse "$mirrorCommit^{tree}"
        if ($mirrorTree -ne $publicTree) {
            throw "GitHub mirror tree $mirrorTree does not match public tree $publicTree"
        }
    }

    Write-Host "Channel            : $channel"
    Write-Host "Branch             : $branch"
    Write-Host "Release tag        : $(if ($Tag) { $Tag } else { '<branch mirror only>' })"
    Write-Host "Source commit      : $head"
    Write-Host "Source commit count: $commitCount"
    Write-Host "Public tree        : $publicTree"
    Write-Host "GitHub mirror      : $mirrorCommit"
    Write-Host "GitHub branch      : $channel"
    Write-Host "GitHub parent      : $(if ($githubBranch) { $githubBranch } else { '<root>' })"
    Write-Host "Gitea              : $GiteaRemote"
    Write-Host "GitHub             : $GitHubRemote"
    Write-Host "Mode               : $(if ($Push) { 'push' } else { 'dry-run (add -Push to publish)' })"

    if (-not $Push) {
        Write-Host "Dry run complete. No remote refs changed."
        $global:LASTEXITCODE = 0
        return
    }

    if ($Tag) {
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
    }

    if ($githubBranch -ne $mirrorCommit) {
        Invoke-Git push $GitHubRemote "$mirrorCommit`:refs/heads/$channel" | Write-Host
    }
    if ($Tag) {
        $githubTag = Get-RemoteTagCommit $GitHubRemote $Tag
        if (-not $githubTag) {
            Invoke-Git push $GitHubRemote "$mirrorCommit`:refs/tags/$Tag" | Write-Host
        }
        Invoke-Git update-ref "refs/novelia/github-mirror/tag/$Tag" $mirrorCommit
    } else {
        Invoke-Git update-ref "refs/novelia/github-mirror/branch/$channel" $mirrorCommit
    }

    $giteaHead = Get-RemoteRefSha $GiteaRemote "refs/heads/$channel"
    $githubHead = Get-RemoteRefSha $GitHubRemote "refs/heads/$channel"
    if ($giteaHead -ne $head -or $githubHead -ne $mirrorCommit) {
        throw "remote $channel SHA verification failed: source=$head gitea=$giteaHead github=$githubHead mirror=$mirrorCommit"
    }

    if ($Tag) {
        $giteaTagVerified = Get-RemoteTagCommit $GiteaRemote $Tag
        $githubTagVerified = Get-RemoteTagCommit $GitHubRemote $Tag
        if ($giteaTagVerified -ne $head -or $githubTagVerified -ne $mirrorCommit) {
            throw "remote tag SHA verification failed: gitea=$giteaTagVerified github=$githubTagVerified mirror=$mirrorCommit"
        }
        Write-Host "Published ${Tag}: Gitea source=$head, GitHub mirror=$mirrorCommit"
    } else {
        Write-Host "Published $channel branch: Gitea source=$head, GitHub mirror=$mirrorCommit"
    }
    $global:LASTEXITCODE = 0
}
finally {
    Pop-Location
}