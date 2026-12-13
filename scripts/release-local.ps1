param(
    [Parameter(Mandatory = $true)]
    [string]$Tag,

    [ValidateSet("auto", "dev", "stable")]
    [string]$Channel = "auto",

    [string]$GitHubRepository = "LaterSpring356/novelia-legado",
    [string]$KeystorePath = $env:NOVELIA_KEYSTORE_PATH,
    [string]$KeystorePassword = $env:NOVELIA_KEYSTORE_PASSWORD,
    [string]$KeyAlias = $env:NOVELIA_KEY_ALIAS,
    [string]$KeyPassword = $env:NOVELIA_KEY_PASSWORD,
    [string]$NotesPath = "",
    [switch]$InstallDevice,
    [string]$DeviceSerial = "",
    [ValidateSet("arm64-v8a", "armeabi-v7a", "universal")]
    [string]$InstallAbi = "arm64-v8a",
    [switch]$Publish
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

function Read-PropertiesFile {
    param([string]$Path)
    $map = @{}
    if (-not $Path -or -not (Test-Path -LiteralPath $Path)) { return $map }
    foreach ($rawLine in Get-Content -LiteralPath $Path) {
        $line = $rawLine.Trim()
        if (-not $line -or $line.StartsWith("#") -or $line.StartsWith("!")) { continue }
        if ($line -match '^([^=:]+?)\s*[=:]\s*(.*)$') {
            $k = $Matches[1].Trim()
            $v = $Matches[2].Trim() -replace '\\\\', '\' -replace '\\:', ':'
            $map[$k] = $v
        }
    }
    return $map
}

function Test-Java21Exe {
    param([string]$JavaExe)
    if (-not $JavaExe -or -not (Test-Path -LiteralPath $JavaExe)) { return $false }
    $ver = (& $JavaExe -version 2>&1 | Select-String 'version "' | Select-Object -First 1)
    return ($null -ne $ver -and $ver.Line -match '"21\.')
}

function Invoke-Git {
    param([Parameter(ValueFromRemainingArguments = $true)][string[]]$Arguments)
    & git @Arguments
    if ($LASTEXITCODE -ne 0) {
        throw "git $($Arguments -join ' ') failed with exit code $LASTEXITCODE"
    }
}

$userGradleProps = Read-PropertiesFile (Join-Path $env:USERPROFILE ".gradle\gradle.properties")
if (-not $KeystorePath -and $userGradleProps.ContainsKey("RELEASE_STORE_FILE")) {
    $KeystorePath = $userGradleProps["RELEASE_STORE_FILE"]
}
if (-not $KeystorePassword -and $userGradleProps.ContainsKey("RELEASE_STORE_PASSWORD")) {
    $KeystorePassword = $userGradleProps["RELEASE_STORE_PASSWORD"]
}
if (-not $KeyAlias -and $userGradleProps.ContainsKey("RELEASE_KEY_ALIAS")) {
    $KeyAlias = $userGradleProps["RELEASE_KEY_ALIAS"]
}
if (-not $KeyPassword -and $userGradleProps.ContainsKey("RELEASE_KEY_PASSWORD")) {
    $KeyPassword = $userGradleProps["RELEASE_KEY_PASSWORD"]
}

if (-not $KeyAlias) { $KeyAlias = "legado" }
if (-not $KeyPassword) { $KeyPassword = $KeystorePassword }

if (-not $KeystorePath -or -not (Test-Path -LiteralPath $KeystorePath)) {
    throw "Set NOVELIA_KEYSTORE_PATH, configure RELEASE_STORE_FILE in ~/.gradle/gradle.properties, or pass -KeystorePath"
}
if (-not $KeystorePassword) {
    throw "Set NOVELIA_KEYSTORE_PASSWORD, configure RELEASE_STORE_PASSWORD in ~/.gradle/gradle.properties, or pass -KeystorePassword"
}
if (-not (Get-Command python -ErrorAction SilentlyContinue)) { throw "python is required" }

$currentJavaCmd = Get-Command java -ErrorAction SilentlyContinue
if (-not ($currentJavaCmd -and (Test-Java21Exe $currentJavaCmd.Source))) {
    $javaHomeCandidates = @(
        $env:JAVA_HOME,
        $(if ($userGradleProps.ContainsKey("org.gradle.java.home")) { $userGradleProps["org.gradle.java.home"] } else { $null }),
        "C:\Program Files\Java\jdk-21"
    ) | Where-Object { $_ } | Select-Object -Unique
    $resolvedJavaHome = $null
    foreach ($candidate in $javaHomeCandidates) {
        $candidateExe = Join-Path $candidate "bin\java.exe"
        if (Test-Java21Exe $candidateExe) {
            $resolvedJavaHome = $candidate
            break
        }
    }
    if (-not $resolvedJavaHome) {
        throw "JDK 21 is required; configure JAVA_HOME or org.gradle.java.home in ~/.gradle/gradle.properties"
    }
    $env:JAVA_HOME = $resolvedJavaHome
    $env:PATH = "$(Join-Path $resolvedJavaHome 'bin');$env:PATH"
    Write-Host "Using JDK 21  : $resolvedJavaHome"
}

if (-not $env:ANDROID_HOME) {
    $detectedSdk = Join-Path $env:LOCALAPPDATA "Android\Sdk"
    if (Test-Path -LiteralPath $detectedSdk) { $env:ANDROID_HOME = $detectedSdk }
}
if (-not $env:ANDROID_HOME) { throw "Android SDK not found; set ANDROID_HOME" }
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME

$javaVersion = (& java -version 2>&1 | Select-String 'version "' | Select-Object -First 1).Line
if ($javaVersion -notmatch '"21\.') { throw "JDK 21 is required: $javaVersion" }

$branch = (& git branch --show-current | Out-String).Trim()
if ($Channel -eq "auto") {
    if ($branch -notin @("dev", "stable")) {
        throw "release-local must run from dev or stable; current branch: $branch"
    }
    $releaseChannel = $branch
} else {
    if ($branch -and $branch -ne $Channel) {
        throw "channel $Channel must run from branch $Channel; current branch: $branch"
    }
    $releaseChannel = $Channel
}

$versionLines = Get-Content app/version.properties
function Read-Property([string]$name, [string[]]$lines) {
    $line = $lines | Where-Object { $_ -match "^$([regex]::Escape($name))=" } | Select-Object -First 1
    if (-not $line) { return "" }
    return ($line -split '=', 2)[1].Trim()
}
$baseVersion = "$(Read-Property VERSION_MAJOR $versionLines).$(Read-Property VERSION_MINOR $versionLines).$(Read-Property VERSION_PATCH $versionLines)"

if ($releaseChannel -eq "dev") {
    $shortSha = (& git rev-parse --short=12 HEAD | Out-String).Trim()
    $expectedTag = "$baseVersion-dev.$shortSha"
    if ($Tag -ne $expectedTag) {
        throw "Dev release tag must be $expectedTag for HEAD, got $Tag"
    }
    $releaseSlot = 0
} else {
    if ($Tag -notmatch '^([0-9]+)\.([0-9]+)\.([0-9]+)(-beta\.([1-9][0-9]*))?$') {
        throw "Unsupported stable release tag: $Tag"
    }
    $tagMajor = $Matches[1]
    $tagMinor = $Matches[2]
    $tagPatch = $Matches[3]
    $betaNumber = $Matches[5]
    $releaseSlot = if ($betaNumber) { [int]$betaNumber } else { 999 }
    if ("$tagMajor.$tagMinor.$tagPatch" -ne $baseVersion) {
        throw "Tag $Tag does not match version.properties $baseVersion"
    }
    if ($betaNumber) {
        $previousBeta = (& git tag --list "$baseVersion-beta.*" --sort=-version:refname | Where-Object { $_ -ne $Tag } | Select-Object -First 1)
        $expectedBeta = 1
        if ($previousBeta -match '-beta\.([1-9][0-9]*)$') { $expectedBeta = [int]$Matches[1] + 1 }
        if ([int]$betaNumber -ne $expectedBeta) { throw "Expected beta.$expectedBeta, got beta.$betaNumber" }
    }
}

$dirty = (Invoke-Git status --porcelain --untracked-files=normal | Out-String).Trim()
if ($dirty) { throw "working tree is not clean:`n$dirty" }

Invoke-Git fetch origin --tags --prune | Out-Null
$head = (Invoke-Git rev-parse HEAD | Out-String).Trim()
$tagCommit = (Invoke-Git rev-parse "$Tag^{commit}" | Out-String).Trim()
if ($head -ne $tagCommit) { throw "$Tag points to $tagCommit, expected HEAD $head" }
$remoteBranch = if ($releaseChannel -eq "dev") { "origin/dev" } else { "origin/stable" }
& git merge-base --is-ancestor HEAD $remoteBranch | Out-Null
if ($LASTEXITCODE -ne 0) { throw "$Tag must be contained in $remoteBranch" }

$commitCount = [int]((Invoke-Git rev-list --count HEAD | Out-String).Trim())
$versionCode = 100000 + $commitCount * 1000 + $releaseSlot
$upstreamLines = Get-Content app/upstream.properties
$upstreamBase = Read-Property UPSTREAM_BASE_COMMIT $upstreamLines
$previousTag = (Invoke-Git describe --tags --abbrev=0 --exclude=$Tag HEAD | Out-String).Trim()
if ($upstreamBase -notmatch '^[0-9a-fA-F]{40}$') { throw "Invalid UPSTREAM_BASE_COMMIT: $upstreamBase" }

Write-Host "Local Gitea-workflow release"
Write-Host "Channel      : $releaseChannel"
Write-Host "Tag          : $Tag"
Write-Host "Source commit: $head"
Write-Host "Commit count : $commitCount"
Write-Host "Version code : $versionCode"
Write-Host "Previous tag : $previousTag"
Write-Host "Upstream base: $upstreamBase"
Write-Host "Preparing pinned UI fork artifacts..."
& python scripts/prepare-ui-forks.py
if ($LASTEXITCODE -ne 0) { throw "prepare-ui-forks.py failed" }

$env:COMMIT_NUMBER = "$commitCount"
$env:APP_VERSION_CODE = "$versionCode"
$env:APP_VERSION_NAME = $Tag
$env:NOVELIA_SOURCE_URL = "https://github.com/$GitHubRepository"
$env:ORG_GRADLE_PROJECT_RELEASE_STORE_FILE = ($KeystorePath -replace '\\', '/')
$env:ORG_GRADLE_PROJECT_RELEASE_STORE_PASSWORD = $KeystorePassword
$env:ORG_GRADLE_PROJECT_RELEASE_KEY_ALIAS = $KeyAlias
$env:ORG_GRADLE_PROJECT_RELEASE_KEY_PASSWORD = $KeyPassword

$adultFile = Join-Path $PWD "app/src/main/assets/18PlusList.txt"
$adultBackup = [IO.File]::ReadAllBytes($adultFile)
try {
    [IO.File]::WriteAllBytes($adultFile, [byte[]]::new(0))
    $gradleArgs = @(
        ':app:assembleAppRelease',
        '--no-configuration-cache',
        '--max-workers=4',
        '-Pandroid.r8.maxWorkers=2',
        '-x', 'lintVitalAnalyzeAppRelease',
        '-x', 'lintVitalAppRelease'
    )
    & .\gradlew.bat @gradleArgs
    if ($LASTEXITCODE -ne 0) { throw "Gradle release build failed" }
}
finally {
    [IO.File]::WriteAllBytes($adultFile, $adultBackup)
}

$apkRoot = Join-Path $PWD "app/build/outputs/apk/app/release"
$artifactDir = Join-Path $PWD "release-artifacts"
if (Test-Path $artifactDir) { Remove-Item -LiteralPath $artifactDir -Recurse -Force }
New-Item -ItemType Directory -Path $artifactDir | Out-Null

foreach ($abi in @("universal", "arm64-v8a", "armeabi-v7a")) {
    $apk = Get-ChildItem $apkRoot -File -Filter "*.apk" | Where-Object { $_.Name -like "*$abi*" } | Select-Object -First 1
    if (-not $apk) { throw "Missing APK for $abi" }
    Copy-Item -LiteralPath $apk.FullName -Destination (Join-Path $artifactDir "novelia-$Tag-$abi.apk")
}

$buildTools = Get-ChildItem (Join-Path $env:ANDROID_HOME "build-tools") -Directory | Sort-Object Name -Descending
$apksigner = $buildTools | ForEach-Object { Join-Path $_.FullName "apksigner.bat" } | Where-Object { Test-Path $_ } | Select-Object -First 1
if (-not $apksigner) { throw "apksigner not found under $env:ANDROID_HOME" }
$expectedCert = "93A28468B0F69E8D14C8A99AB45841CEF902BBBA3761BBFEE02E67CBA801563E"
foreach ($apk in Get-ChildItem $artifactDir -File -Filter "*.apk") {
    $certs = (& $apksigner verify --print-certs $apk.FullName | Out-String)
    $normalizedCerts = ($certs -replace "[:\s]", "").ToUpperInvariant()
    if ($normalizedCerts -notmatch $expectedCert) {
        throw "Unexpected signing certificate in $($apk.Name):`n$certs"
    }
}

Write-Host "Building corresponding-source archive..."
& python scripts/build-source-bundle.py --tag $Tag --commit $head --output (Join-Path $artifactDir "novelia-$Tag-source.zip") --force
if ($LASTEXITCODE -ne 0) { throw "build-source-bundle.py failed" }

$checksumPath = Join-Path $artifactDir "novelia-$Tag-SHA256SUMS.txt"
$checksumLines = foreach ($file in Get-ChildItem $artifactDir -File | Sort-Object Name) {
    $hash = (Get-FileHash -LiteralPath $file.FullName -Algorithm SHA256).Hash.ToLowerInvariant()
    "$hash  $($file.Name)"
}
Set-Content -LiteralPath $checksumPath -Value $checksumLines -Encoding ascii

Write-Host "Artifacts:"
Get-ChildItem $artifactDir -File | Select-Object Name, @{n = "MiB"; e = { [math]::Round($_.Length / 1MB, 1) } } | Format-Table -AutoSize

if ($InstallDevice) {
    $adb = Join-Path $env:ANDROID_HOME "platform-tools\adb.exe"
    if (-not (Test-Path -LiteralPath $adb)) { throw "adb not found at $adb" }
    $targetSerial = $DeviceSerial.Trim()
    if (-not $targetSerial) {
        $onlineDevices = @(& $adb devices | Where-Object { $_ -match '^(\S+)\s+device$' } | ForEach-Object { $Matches[1] })
        if ($onlineDevices.Count -eq 0) {
            throw "No online ADB device detected. Connect a device or omit -InstallDevice."
        }
        if ($onlineDevices.Count -gt 1) {
            throw "Multiple ADB devices detected ($($onlineDevices -join ', ')); pass -DeviceSerial <serial>."
        }
        $targetSerial = $onlineDevices[0]
    }
    $installApkPath = Join-Path $artifactDir "novelia-$Tag-$InstallAbi.apk"
    if (-not (Test-Path -LiteralPath $installApkPath)) {
        throw "Install APK not found: $installApkPath"
    }
    Write-Host "Installing $installApkPath to device $targetSerial..."
    & $adb -s $targetSerial install -r -d $installApkPath
    if ($LASTEXITCODE -ne 0) {
        throw "adb install failed (exit $LASTEXITCODE). If signature differs from an existing install, back up data and uninstall io.novelia.app first."
    }
    Write-Host "Installed $InstallAbi APK to $targetSerial successfully."
}

$summaryRevision = if ($previousTag) { "$previousTag..$Tag" } else { $Tag }
$summaryRaw = Invoke-Git log $summaryRevision --no-merges --pretty=format:%s
$summaryLines = @($summaryRaw -split "`r?`n" | Where-Object { $_ } | Select-Object -Unique)

Write-Host ""
Write-Host "===== CHANGE SUMMARY SINCE PREVIOUS RELEASE ====="
if ($summaryLines.Count -gt 0) {
    $summaryLines | ForEach-Object { Write-Host "* $_" }
} else {
    Write-Host "* No non-merge commit subjects found."
}
Write-Host "================================================="
Write-Host ""
Write-Host "Release title and body are intentionally not generated by the agent."
if (-not $Publish) {
    Write-Host "Provide the user-authored release body later with -NotesPath <file> -Publish."
    Write-Host "No GitHub Release has been created or modified."
    exit 0
}

if (-not $NotesPath -or -not (Test-Path -LiteralPath $NotesPath)) {
    throw "Publishing requires a user-authored release body: pass -NotesPath <file>"
}
$resolvedNotesPath = (Resolve-Path -LiteralPath $NotesPath).Path
$token = $env:GH_RELEASE_TOKEN
if (-not $token) {
    $credInput = "protocol=https`nhost=github.com`n`n"
    $cred = $credInput | git credential fill 2>$null
    $line = $cred | Select-String '^password=' | Select-Object -First 1
    if ($line) { $token = $line.Line.Substring(9) }
}
if (-not $token) { throw "GitHub token not found; set GH_RELEASE_TOKEN" }
$env:GH_RELEASE_TOKEN = $token

Write-Host "Publishing reviewed $releaseChannel source mirror to GitHub..."
& .\scripts\publish-github.ps1 -Tag $Tag -Channel $releaseChannel -Push
if ($LASTEXITCODE -ne 0) { throw "GitHub source mirror failed" }

$assetFiles = Get-ChildItem $artifactDir -File | Where-Object { $_.FullName -ne $resolvedNotesPath -and $_.Name -notlike "*-mapping.txt" } | Sort-Object Name
$uploadArgs = @(
    "scripts/publish-github-release.py",
    "--repository", $GitHubRepository,
    "--tag", $Tag,
    "--source-commit", $head,
    "--previous-tag", $previousTag,
    "--upstream-base", $upstreamBase,
    "--channel", $releaseChannel,
    "--body-file", $resolvedNotesPath
)
foreach ($file in $assetFiles) {
    $uploadArgs += @("--asset", $file.FullName)
}

Write-Host "Publishing reviewed release to GitHub..."
& python @uploadArgs
if ($LASTEXITCODE -ne 0) { throw "GitHub release upload failed" }

Write-Host "Release upload completed. Cleaning release-artifacts only..."
$workspaceRoot = [System.IO.Path]::GetFullPath($PWD.Path)
$artifactRoot = [System.IO.Path]::GetFullPath($artifactDir)
$workspacePrefix = $workspaceRoot.TrimEnd([System.IO.Path]::DirectorySeparatorChar) + [System.IO.Path]::DirectorySeparatorChar
if (-not $artifactRoot.StartsWith($workspacePrefix, [System.StringComparison]::OrdinalIgnoreCase)) {
    throw "Refusing to clean release artifacts outside workspace: $artifactRoot"
}
if (Test-Path -LiteralPath $artifactRoot) {
    Remove-Item -LiteralPath $artifactRoot -Recurse -Force
    Write-Host "Removed release artifacts: $artifactRoot"
}
Write-Host "Build outputs and Gradle/Kotlin/R8 caches were preserved."
