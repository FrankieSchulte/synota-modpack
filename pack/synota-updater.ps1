<#
.SYNOPSIS
  1-Click GitHub Updater for ScrubNub Synota's Modpack (CurseForge Instance).

.DESCRIPTION
  Fetches pack/synota-manifest.json from GitHub, downloads only added/changed mods,
  KubeJS scripts, quests, and gameplay configs, removes retired managed mods, and
  NEVER overwrites your personal client/video/keybind configs or synota-keep.txt entries.

.PARAMETER ResetConfigs
  Force-reset protected personal configs back to the latest pack defaults.

.PARAMETER DryRun
  Show what would be updated/kept/removed without modifying any files.

.PARAMETER BaseUrl
  Override the base URL hosting the pack/ folder (defaults to GitHub main branch).
#>
[CmdletBinding()]
param(
    [switch]$ResetConfigs,
    [switch]$DryRun,
    [switch]$Interactive,
    [string]$BaseUrl = "",
    [string]$InstanceDir = ""
)

$ErrorActionPreference = "Stop"

# Support --reset-configs / --dry-run aliases if passed from .bat
foreach ($a in $args) {
    if ($a -eq "--reset-configs") { $ResetConfigs = $true }
    elseif ($a -eq "--dry-run") { $DryRun = $true }
}

if (-not $InstanceDir) {
    $InstanceDir = $PSScriptRoot
}
if (-not $BaseUrl) {
    if ($env:SYNOTA_BASE_URL) {
        $BaseUrl = $env:SYNOTA_BASE_URL.TrimEnd("/")
    } else {
        $BaseUrl = "https://frankieschulte.github.io/synota-modpack"
    }
}

# Ensure TLS 1.2 for Windows 10 PowerShell 5.1
try {
    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12 -bor [Net.SecurityProtocolType]::Tls13
} catch {
    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
}

$Headers = @{ "User-Agent" = "SynotaCurseForgeUpdater/1.0" }
if ($env:SYNOTA_GITHUB_TOKEN) {
    $Headers["Authorization"] = "Bearer $($env:SYNOTA_GITHUB_TOKEN)"
}

function Normalize-RelPath([string]$p) {
    return ($p -replace "\\", "/").TrimStart("/")
}

function Convert-PatternToRegex([string]$pattern) {
    $norm = Normalize-RelPath $pattern.Trim()
    $escaped = [Regex]::Escape($norm)
    $escaped = $escaped -replace "\\\*\\\*", ".*"
    $escaped = $escaped -replace "\\\*", "[^/]*"
    $escaped = $escaped -replace "\\\?", "[^/]"
    return "^" + $escaped + "$"
}

function Test-IsProtected([string]$relPath, [string[]]$regexList) {
    $norm = Normalize-RelPath $relPath
    foreach ($rx in $regexList) {
        if ($norm -match $rx) {
            return $true
        }
    }
    return $false
}

function Get-LocalHash([string]$filePath, [string]$algo) {
    $algName = "SHA256"
    if ($algo -ieq "sha1") { $algName = "SHA1" }
    elseif ($algo -ieq "md5") { $algName = "MD5" }
    elseif ($algo -ieq "sha512") { $algName = "SHA512" }
    return (Get-FileHash -LiteralPath $filePath -Algorithm $algName).Hash.ToLowerInvariant()
}

function Encode-UrlPath([string]$relPath) {
    $segments = (Normalize-RelPath $relPath).Split("/")
    $encoded = $segments | ForEach-Object { [Uri]::EscapeDataString($_) }
    return ($encoded -join "/")
}

function Download-VerifiedFile([string[]]$urls, [string]$destPath, [string]$expectedHash, [string]$algo, [hashtable]$reqHeaders) {
    $parent = Split-Path -Parent $destPath
    if (-not (Test-Path -LiteralPath $parent)) {
        New-Item -ItemType Directory -Path $parent -Force | Out-Null
    }
    $tmpPath = "$destPath.synota_tmp"
    $lastErr = "No URLs provided"

    foreach ($url in $urls) {
        try {
            if (Test-Path -LiteralPath $tmpPath) { Remove-Item -LiteralPath $tmpPath -Force -ErrorAction SilentlyContinue }
            if ($url -match "^file://") {
                $localSrc = ([Uri]$url).LocalPath
                Copy-Item -LiteralPath $localSrc -Destination $tmpPath -Force
            } else {
                $useHeaders = if ($url -like "*githubusercontent.com*" -or $url -like "*github.com*") { $reqHeaders } else { @{ "User-Agent" = "SynotaCurseForgeUpdater/1.0" } }
                Invoke-WebRequest -Uri $url -OutFile $tmpPath -Headers $useHeaders -UseBasicParsing -TimeoutSec 60
            }
            if ($expectedHash) {
                $actual = Get-LocalHash -filePath $tmpPath -algo $algo
                if ($actual -ne $expectedHash.ToLowerInvariant()) {
                    Remove-Item -LiteralPath $tmpPath -Force -ErrorAction SilentlyContinue
                    $lastErr = "Hash mismatch from $url (expected $($expectedHash.Substring(0,8)), got $($actual.Substring(0,8)))"
                    continue
                }
            }
            Move-Item -LiteralPath $tmpPath -Destination $destPath -Force
            return $true
        } catch {
            if (Test-Path -LiteralPath $tmpPath) { Remove-Item -LiteralPath $tmpPath -Force -ErrorAction SilentlyContinue }
            $lastErr = "$url -> $($_.Exception.Message)"
        }
    }
    throw $lastErr
}

Write-Host "============================================================" -ForegroundColor Cyan
Write-Host "  ScrubNub Synota Modpack - 1-Click GitHub Updater" -ForegroundColor Cyan
Write-Host "============================================================" -ForegroundColor Cyan
Write-Host "Instance: $InstanceDir"
if ($DryRun) { Write-Host "Mode:     DRY RUN (no files will be modified)" -ForegroundColor Yellow }
if ($ResetConfigs) { Write-Host "Mode:     RESET CONFIGS (protected configs will be reset)" -ForegroundColor Yellow }

# Warn if Minecraft looks like it is running
$javaProcs = Get-Process -Name "javaw", "java" -ErrorAction SilentlyContinue
if ($javaProcs) {
    Write-Host ""
    Write-Host "[WARN] Java/Minecraft appears to be running. Please close Minecraft before updating so mod JARs aren't locked." -ForegroundColor Yellow
}

# Fetch remote manifest
$manifestUrl = "$BaseUrl/synota-manifest.json"
Write-Host ""
Write-Host "Fetching latest pack manifest..." -ForegroundColor Gray
try {
    if ($manifestUrl -match "^file://") {
        $manifestRaw = Get-Content -LiteralPath ([Uri]$manifestUrl).LocalPath -Raw -Encoding UTF8
    } else {
        $resp = Invoke-WebRequest -Uri $manifestUrl -Headers $Headers -UseBasicParsing -TimeoutSec 30
        $manifestRaw = $resp.Content
    }
    $manifest = $manifestRaw | ConvertFrom-Json
} catch {
    Write-Host ""
    Write-Host "[ERROR] Could not fetch manifest from $manifestUrl" -ForegroundColor Red
    Write-Host "        $($_.Exception.Message)" -ForegroundColor Red
    Write-Host "        Check your internet connection (or if the GitHub repo is private, set SYNOTA_GITHUB_TOKEN)." -ForegroundColor Yellow
    exit 1
}

$statePath = Join-Path $InstanceDir ".synota-updater-state.json"
$prevVersion = "(first run)"
$prevManaged = New-Object 'System.Collections.Generic.HashSet[string]' ([System.StringComparer]::OrdinalIgnoreCase)

if (Test-Path -LiteralPath $statePath) {
    try {
        $stateObj = Get-Content -LiteralPath $statePath -Raw -Encoding UTF8 | ConvertFrom-Json
        if ($stateObj.version) { $prevVersion = [string]$stateObj.version }
        if ($stateObj.managed_files) {
            foreach ($mf in $stateObj.managed_files) {
                [void]$prevManaged.Add((Normalize-RelPath ([string]$mf)))
            }
        }
    } catch {
        Write-Host "[WARN] Previous updater state file was unreadable; rebuilding state cleanly." -ForegroundColor Yellow
    }
}

Write-Host "Installed version: $prevVersion"
Write-Host "Latest version:    $($manifest.version) (MC $($manifest.minecraft) / Forge $($manifest.forge))" -ForegroundColor Green

# Build protected regex list (manifest defaults + user's synota-keep.txt)
$protectedPatterns = New-Object 'System.Collections.Generic.List[string]'
foreach ($p in $manifest.protected_paths) {
    $protectedPatterns.Add([string]$p)
}
$keepFilePath = Join-Path $InstanceDir "synota-keep.txt"
$userKeepCount = 0
if (Test-Path -LiteralPath $keepFilePath) {
    foreach ($line in Get-Content -LiteralPath $keepFilePath -Encoding UTF8) {
        $trimmed = $line.Trim()
        if (-not $trimmed -or $trimmed.StartsWith("#")) { continue }
        $protectedPatterns.Add($trimmed)
        $userKeepCount++
    }
}
$protectedRegexes = @($protectedPatterns | ForEach-Object { Convert-PatternToRegex $_ })
if ($userKeepCount -gt 0) {
    Write-Host "Loaded $userKeepCount custom keep rule(s) from synota-keep.txt" -ForegroundColor Cyan
}

$currentManaged = New-Object 'System.Collections.Generic.HashSet[string]' ([System.StringComparer]::OrdinalIgnoreCase)
$updatedFiles = 0
$updatedMods = 0
$keptConfigs = 0
$cachedCount = 0
$removedCount = 0
$failures = New-Object 'System.Collections.Generic.List[string]'

# Step 1: Sync pack files (kubejs, configs, defaultconfigs, local custom JARs, updater scripts)
Write-Host ""
Write-Host "=== Step 1/3: Syncing pack files & configs ===" -ForegroundColor Cyan
foreach ($entry in $manifest.files) {
    $rel = Normalize-RelPath ([string]$entry.path)
    [void]$currentManaged.Add($rel)
    $dest = Join-Path $InstanceDir ($rel -replace "/", "\")
    $exists = Test-Path -LiteralPath $dest
    $isProtected = Test-IsProtected -relPath $rel -regexList $protectedRegexes

    if ($exists -and $isProtected -and -not $ResetConfigs) {
        $keptConfigs++
        continue
    }

    if ($exists -and $entry.sha256) {
        $localHash = Get-LocalHash -filePath $dest -algo "sha256"
        if ($localHash -eq ([string]$entry.sha256).ToLowerInvariant()) {
            $cachedCount++
            continue
        }
    }

    $tag = if ($exists) { "[UPDATE]" } else { "[NEW]   " }
    Write-Host "  $tag $rel" -ForegroundColor Green
    if (-not $DryRun) {
        $url = "$BaseUrl/$(Encode-UrlPath $rel)"
        try {
            [void](Download-VerifiedFile -urls @($url) -destPath $dest -expectedHash ([string]$entry.sha256) -algo "sha256" -reqHeaders $Headers)
            $updatedFiles++
        } catch {
            Write-Host "  [FAIL]   $rel : $($_.Exception.Message)" -ForegroundColor Red
            $failures.Add("$rel : $($_.Exception.Message)")
        }
    } else {
        $updatedFiles++
    }
}

# Step 2: Sync CurseForge mods, resourcepacks, and shaderpacks
Write-Host ""
Write-Host "=== Step 2/3: Syncing mods, resourcepacks & shaders ===" -ForegroundColor Cyan
foreach ($dl in $manifest.downloads) {
    $rel = Normalize-RelPath ([string]$dl.target)
    [void]$currentManaged.Add($rel)
    $dest = Join-Path $InstanceDir ($rel -replace "/", "\")
    $exists = Test-Path -LiteralPath $dest
    $isProtected = Test-IsProtected -relPath $rel -regexList $protectedRegexes

    if ($exists -and $isProtected -and -not $ResetConfigs) {
        $keptConfigs++
        continue
    }

    if ($exists -and $dl.hash) {
        $localHash = Get-LocalHash -filePath $dest -algo ([string]$dl.algo)
        if ($localHash -eq ([string]$dl.hash).ToLowerInvariant()) {
            $cachedCount++
            continue
        }
    }

    Write-Host "  [MOD]    $($dl.name) ($rel)" -ForegroundColor Green
    if (-not $DryRun) {
        try {
            [void](Download-VerifiedFile -urls @($dl.urls) -destPath $dest -expectedHash ([string]$dl.hash) -algo ([string]$dl.algo) -reqHeaders $Headers)
            $updatedMods++
        } catch {
            Write-Host "  [FAIL]   $rel : $($_.Exception.Message)" -ForegroundColor Red
            $failures.Add("$rel : $($_.Exception.Message)")
        }
    } else {
        $updatedMods++
    }
}

# Step 3: Remove retired managed files (never touches unmanaged player files!)
Write-Host ""
Write-Host "=== Step 3/3: Cleaning up retired pack files ===" -ForegroundColor Cyan
foreach ($oldRel in $prevManaged) {
    if ($currentManaged.Contains($oldRel)) { continue }
    if (Test-IsProtected -relPath $oldRel -regexList $protectedRegexes) { continue }
    $oldPath = Join-Path $InstanceDir ($oldRel -replace "/", "\")
    if (Test-Path -LiteralPath $oldPath) {
        Write-Host "  [REMOVE] $oldRel" -ForegroundColor Yellow
        if (-not $DryRun) {
            Remove-Item -LiteralPath $oldPath -Force -ErrorAction SilentlyContinue
        }
        $removedCount++
    }
}
if ($removedCount -eq 0) {
    Write-Host "  No retired files to remove." -ForegroundColor Gray
}

# Save state if successful
if (-not $DryRun -and $failures.Count -eq 0) {
    $stateOut = [ordered]@{
        version       = [string]$manifest.version
        updated_at    = (Get-Date).ToString("o")
        managed_files = @($currentManaged | Sort-Object)
    }
    $stateOut | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath $statePath -Encoding UTF8

    # Sync CurseForge profile icon & displayed manifest version in minecraftinstance.json
    $iconPath = Join-Path $InstanceDir "icon.png"
    $cfJsonPath = Join-Path $InstanceDir "minecraftinstance.json"
    if (Test-Path -LiteralPath $cfJsonPath) {
        try {
            $cfRaw = Get-Content -LiteralPath $cfJsonPath -Raw -Encoding UTF8
            $cfObj = $cfRaw | ConvertFrom-Json
            $cfChanged = $false
            if ((Test-Path -LiteralPath $iconPath) -and [string]::IsNullOrWhiteSpace([string]$cfObj.profileImagePath)) {
                $cfObj.profileImagePath = (Resolve-Path -LiteralPath $iconPath).Path
                $cfChanged = $true
            }
            if ($null -ne $cfObj.manifest -and ([string]$cfObj.manifest.version -ne [string]$manifest.version)) {
                $cfObj.manifest.version = [string]$manifest.version
                $cfChanged = $true
            }
            if ($cfChanged) {
                $cfObj | ConvertTo-Json -Depth 32 | Set-Content -LiteralPath $cfJsonPath -Encoding UTF8
            }
        } catch {
            # Non-fatal; CurseForge instance metadata left untouched
        }
    }
}

Write-Host ""
Write-Host "============================================================" -ForegroundColor Cyan
Write-Host "  Summary (v$($manifest.version))" -ForegroundColor Cyan
Write-Host "============================================================" -ForegroundColor Cyan
Write-Host "  Mods/packs downloaded:    $updatedMods"
Write-Host "  Pack files updated:       $updatedFiles"
Write-Host "  Already up to date:       $cachedCount"
Write-Host "  Personal configs kept:    $keptConfigs" -ForegroundColor Green
Write-Host "  Retired files removed:    $removedCount"
if ($failures.Count -gt 0) {
    Write-Host "  Failures:                 $($failures.Count)" -ForegroundColor Red
    exit 1
}

Write-Host ""
Write-Host "All set! You can now launch the modpack from CurseForge." -ForegroundColor Green
exit 0
