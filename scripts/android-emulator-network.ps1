# SPDX-License-Identifier: GPL-3.0-only
[CmdletBinding()]
param(
    [string]$AvdName = "Medium_Tablet",
    [string]$ProxyUrl = "http://127.0.0.1:7891",
    [string]$Serial = "emulator-5554",
    [string]$SdkRoot = $(if ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT } elseif ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { "$env:LOCALAPPDATA\Android\Sdk" }),
    [string]$ProbeUrl = "https://www.gstatic.com/generate_204",
    [string]$NoveliaProbeUrl = "https://n.novelia.cc/api/v1/banner/?type=0",
    [switch]$Restart,
    [switch]$ColdBoot,
    [switch]$VerifyOnly
)

$ErrorActionPreference = "Stop"
Set-StrictMode -Version Latest

$adb = Join-Path $SdkRoot "platform-tools\adb.exe"
$emulator = Join-Path $SdkRoot "emulator\emulator.exe"
if (-not (Test-Path -LiteralPath $adb)) { throw "adb not found: $adb" }
if (-not (Test-Path -LiteralPath $emulator)) { throw "emulator not found: $emulator" }

function Test-EmulatorOnline {
    $devices = & $adb devices
    $pattern = "^$([regex]::Escape($Serial))\s+device$"
    return [bool]($devices | Where-Object { $_ -match $pattern })
}

function Wait-EmulatorBoot {
    & $adb -s $Serial wait-for-device
    for ($i = 0; $i -lt 90; $i++) {
        $boot = (& $adb -s $Serial shell getprop sys.boot_completed).Trim()
        if ($boot -eq "1") { return }
        Start-Sleep -Seconds 2
    }
    throw "Emulator $Serial did not finish booting."
}

function Test-TcpPort([string]$HostName, [int]$Port) {
    $client = [System.Net.Sockets.TcpClient]::new()
    try {
        $result = $client.BeginConnect($HostName, $Port, $null, $null)
        return $result.AsyncWaitHandle.WaitOne(2000) -and $client.Connected
    } catch {
        return $false
    } finally {
        $client.Dispose()
    }
}

function Set-AndroidSetting([string]$Key, [string]$Value) {
    & $adb -s $Serial shell settings put global $Key $Value | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "Failed to set Android global setting: $Key" }
}
$proxyUri = [Uri]$ProxyUrl
if ($proxyUri.Scheme -ne "http" -or [string]::IsNullOrWhiteSpace($proxyUri.Host)) {
    throw "ProxyUrl must be an http URL, got: $ProxyUrl"
}
if (-not (Test-TcpPort $proxyUri.Host $proxyUri.Port)) {
    throw "Host proxy is unavailable at $ProxyUrl. Start the local proxy client first."
}

if (-not $VerifyOnly) {
    $emulatorProcess = Get-CimInstance Win32_Process |
        Where-Object { $_.Name -eq "emulator.exe" -and $_.CommandLine -like "*-avd $AvdName*" } |
        Select-Object -First 1

    if ($Restart -and (Test-EmulatorOnline)) {
        & $adb -s $Serial emu kill
        Start-Sleep -Seconds 5
        $emulatorProcess = $null
    }

    if (-not $emulatorProcess) {
        $launchArgs = @(
            "-netdelay", "none",
            "-netspeed", "full",
            "-avd", $AvdName,
            "-http-proxy", $ProxyUrl,
            "-qt-hide-window",
            "-grpc-use-token",
            "-idle-grpc-timeout", "300"
        )
        if ($ColdBoot) { $launchArgs += "-no-snapshot-load" }
        Start-Process -FilePath $emulator -ArgumentList $launchArgs -WindowStyle Hidden | Out-Null
    } elseif ($emulatorProcess.CommandLine -notlike "*-http-proxy $ProxyUrl*") {
        throw "AVD $AvdName is running without -http-proxy $ProxyUrl. Re-run with -Restart."
    }

    Wait-EmulatorBoot

    # Hidden/headless emulator windows still follow Android display timeout.
    # Keep the display awake while the virtual device is charging.
    Set-AndroidSetting "stay_on_while_plugged_in" "7"
    & $adb -s $Serial shell settings put system screen_off_timeout 2147483647 | Out-Null
    & $adb -s $Serial shell svc power stayon true | Out-Null
    & $adb -s $Serial shell input keyevent KEYCODE_WAKEUP | Out-Null
    & $adb -s $Serial shell wm dismiss-keyguard | Out-Null

    # The emulator NAT proxy is the single proxy layer. A guest global proxy
    # would be proxied again and can make AndroidWifi fail validation.
    Set-AndroidSetting "http_proxy" ":0"
    foreach ($key in @(
        "global_http_proxy_host",
        "global_http_proxy_port",
        "global_http_proxy_exclusion_list",
        "global_proxy_pac_url"
    )) {
        & $adb -s $Serial shell settings delete global $key | Out-Null
    }

    # Emulator networking is a private NAT. Keep Wi-Fi auto-join stable instead
    # of permanently blacklisting it when captive-portal probes are unavailable.
    Set-AndroidSetting "captive_portal_mode" "0"
    Set-AndroidSetting "captive_portal_detection_enabled" "0"
    Set-AndroidSetting "network_avoid_bad_wifi" "2"
    Set-AndroidSetting "wifi_watchdog_on" "1"
    Set-AndroidSetting "private_dns_mode" "off"
    & $adb -s $Serial shell svc wifi enable | Out-Null
    & $adb -s $Serial shell cmd wifi connect-network AndroidWifi open -r none | Out-Null
} elseif (-not (Test-EmulatorOnline)) {
    throw "Emulator $Serial is not online."
}

$connected = $false
for ($i = 0; $i -lt 30; $i++) {
    $wifi = & $adb -s $Serial shell cmd wifi status
    if ($wifi -match "Wifi is connected") {
        $connected = $true
        break
    }
    Start-Sleep -Seconds 1
}
if (-not $connected) { throw "AndroidWifi did not connect." }

$verified = $false
for ($i = 0; $i -lt 30; $i++) {
    & $adb -s $Serial shell curl -fsS --max-time 15 -o /dev/null $ProbeUrl | Out-Null
    if ($LASTEXITCODE -eq 0) {
        $verified = $true
        break
    }
    Start-Sleep -Seconds 1
}
if (-not $verified) { throw "Emulator proxy probe failed for $ProbeUrl." }

$noveliaVerified = $false
for ($i = 0; $i -lt 30; $i++) {
    $remoteProbe = "curl -sS -o /dev/null -w '%{http_code}' --max-time 15 '$NoveliaProbeUrl'"
    $status = (& $adb -s $Serial shell $remoteProbe).Trim()
    if ($LASTEXITCODE -eq 0 -and $status -eq "200") {
        $noveliaVerified = $true
        break
    }
    Start-Sleep -Seconds 1
}
if (-not $noveliaVerified) { throw "Novelia API probe failed for $NoveliaProbeUrl." }

$awake = $false
for ($i = 0; $i -lt 15; $i++) {
    $power = & $adb -s $Serial shell dumpsys power
    if ($power -match "mWakefulness=Awake") {
        $awake = $true
        break
    }
    Start-Sleep -Seconds 1
}
if (-not $awake) { throw "Emulator display is not awake." }

Write-Host "Emulator network ready" -ForegroundColor Green
Write-Host "  AVD:       $AvdName"
Write-Host "  Serial:    $Serial"
Write-Host "  NAT proxy: $ProxyUrl"
Write-Host "  Wi-Fi:     AndroidWifi"
Write-Host "  Probe:     $ProbeUrl"
Write-Host "  Novelia:   HTTP 200 $NoveliaProbeUrl"
Write-Host "  Display:   Awake"
