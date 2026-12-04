#Requires -Version 5.1
<#
.SYNOPSIS
  Fix Android/Gradle failures caused by incomplete JRE (missing jlink).

.DESCRIPTION
  Typical error:
    jlink executable ...\redhat.java-...\jre\...\bin\jlink.exe does not exist

  This script will:
  1. Pick a complete JDK 21 (Oracle/OpenJDK first, then Android Studio JBR)
  2. Kill Gradle Daemons still running on Red Hat Java extension JRE
  3. Write org.gradle.java.home into %USERPROFILE%\.gradle\gradle.properties
  4. Clear this repo's configuration-cache
  5. Run gradlew --stop with the correct JAVA_HOME
  6. Optionally run a compile smoke test

.EXAMPLE
  .\scripts\fix-jdk-gradle.ps1

.EXAMPLE
  .\scripts\fix-jdk-gradle.ps1 -VerifyCompile
#>
[CmdletBinding()]
param(
    [string]$JdkHome = "",
    [switch]$VerifyCompile,
    [switch]$SkipGradleStop
)

$ErrorActionPreference = "Stop"
$RepoRoot = Split-Path -Parent $PSScriptRoot
if (-not (Test-Path (Join-Path $RepoRoot "gradlew.bat"))) {
    throw "gradlew.bat not found. Run this script from repo scripts\. Inferred root: $RepoRoot"
}

function Test-CompleteJdk([string]$Path) {
    if ([string]::IsNullOrWhiteSpace($Path)) { return $false }
    $java = Join-Path $Path "bin\java.exe"
    $javac = Join-Path $Path "bin\javac.exe"
    $jlink = Join-Path $Path "bin\jlink.exe"
    return (Test-Path $java) -and (Test-Path $javac) -and (Test-Path $jlink)
}

function Resolve-JdkHome {
    param([string]$Preferred)

    $candidates = New-Object System.Collections.Generic.List[string]
    if ($Preferred) { [void]$candidates.Add($Preferred) }
    if ($env:JAVA_HOME) { [void]$candidates.Add($env:JAVA_HOME) }
    [void]$candidates.Add("C:\Program Files\Java\jdk-21")
    [void]$candidates.Add("C:\Program Files\Eclipse Adoptium\jdk-21")
    [void]$candidates.Add("C:\Program Files\Microsoft\jdk-21")
    [void]$candidates.Add("C:\Program Files\Android\Android Studio\jbr")

    Get-ChildItem "C:\Program Files\Java" -Directory -ErrorAction SilentlyContinue |
        Where-Object { $_.Name -match '^jdk-?21' } |
        ForEach-Object { [void]$candidates.Add($_.FullName) }

    foreach ($c in $candidates) {
        $normalized = $c.TrimEnd('\', '/')
        if (Test-CompleteJdk $normalized) {
            return $normalized
        }
    }
    return $null
}

function Stop-BrokenGradleDaemons {
    $killed = 0
    Get-CimInstance Win32_Process -Filter "Name='java.exe'" -ErrorAction SilentlyContinue |
        Where-Object {
            $_.CommandLine -and
            $_.CommandLine -match 'GradleDaemon' -and
            $_.CommandLine -match 'redhat\.java'
        } |
        ForEach-Object {
            Write-Host "Killing broken Gradle Daemon on redhat.java JRE: PID=$($_.ProcessId)"
            Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue
            $script:killed++
        }
    return $killed
}

function Update-UserGradleJavaHome([string]$Jdk) {
    $gradleDir = Join-Path $env:USERPROFILE ".gradle"
    $propsPath = Join-Path $gradleDir "gradle.properties"
    if (-not (Test-Path $gradleDir)) {
        New-Item -ItemType Directory -Path $gradleDir | Out-Null
    }

    $escaped = $Jdk -replace '\\', '\\'
    $line = "org.gradle.java.home=$escaped"

    $lines = @()
    if (Test-Path $propsPath) {
        $lines = @(Get-Content -Path $propsPath)
        $lines = @($lines | Where-Object { $_ -notmatch '^\s*org\.gradle\.java\.home\s*=' })
    }
    $lines += $line
    Set-Content -Path $propsPath -Value $lines -Encoding UTF8
    Write-Host "Updated: $propsPath"
    Write-Host "  $line"
}

function Clear-ProjectConfigurationCache([string]$Root) {
    $cc = Join-Path $Root ".gradle\configuration-cache"
    if (Test-Path $cc) {
        Remove-Item -Recurse -Force $cc
        Write-Host "Cleared: $cc"
    } else {
        Write-Host "No configuration-cache to clear"
    }
}

function Invoke-NativeQuiet([string]$FilePath, [string[]]$Arguments) {
    $prev = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    try {
        & $FilePath @Arguments 2>&1 | ForEach-Object { Write-Host "  $_" }
        return $LASTEXITCODE
    } finally {
        $ErrorActionPreference = $prev
    }
}

Write-Host "=== fix-jdk-gradle ==="
Write-Host "Repo: $RepoRoot"

$jdk = Resolve-JdkHome -Preferred $JdkHome
if (-not $jdk) {
    throw @"
Complete JDK 21 not found (need java.exe + javac.exe + jlink.exe).
Install JDK 21, or pass -JdkHome, e.g.:
  .\scripts\fix-jdk-gradle.ps1 -JdkHome 'C:\Program Files\Java\jdk-21'
"@
}

Write-Host "Using JDK: $jdk"
[void](Invoke-NativeQuiet (Join-Path $jdk "bin\java.exe") @("-version"))
$jlinkOut = & (Join-Path $jdk "bin\jlink.exe") --version 2>&1
Write-Host "jlink: $jlinkOut"

$env:JAVA_HOME = $jdk
$env:PATH = "$(Join-Path $jdk 'bin');$env:PATH"

$killed = Stop-BrokenGradleDaemons
if ($killed -eq 0) {
    Write-Host "No Gradle Daemon on redhat.java incomplete JRE"
} else {
    Write-Host "Killed $killed broken daemon(s)"
}

Update-UserGradleJavaHome -Jdk $jdk
Clear-ProjectConfigurationCache -Root $RepoRoot

Push-Location $RepoRoot
try {
    if (-not $SkipGradleStop) {
        Write-Host "Running: gradlew --stop"
        $prev = $ErrorActionPreference
        $ErrorActionPreference = "Continue"
        try {
            & .\gradlew.bat --stop
            $code = $LASTEXITCODE
        } finally {
            $ErrorActionPreference = $prev
        }
        if ($code -ne 0) {
            Write-Warning "gradlew --stop exited $code (ok if no daemon)"
        }
    }

    if ($VerifyCompile) {
        Write-Host "Smoke compile: :app:compileAppDebugKotlin"
        $prev = $ErrorActionPreference
        $ErrorActionPreference = "Continue"
        try {
            & .\gradlew.bat :app:compileAppDebugKotlin --no-configuration-cache
            $code = $LASTEXITCODE
        } finally {
            $ErrorActionPreference = $prev
        }
        if ($code -ne 0) {
            throw "Smoke compile failed, exit=$code"
        }
        Write-Host "Smoke compile OK"
    }
} finally {
    Pop-Location
}

Write-Host ""
Write-Host "Done. Point Cursor/VS Code Gradle JVM to this JDK as well:"
Write-Host "  java.import.gradle.java.home = $jdk"
Write-Host "  java.jdt.ls.java.home       = $jdk"
Write-Host "If IDE still fails, reload the window and rebuild."