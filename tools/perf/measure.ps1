# Kirie smoothness measurement. Runs scripted touches on the emulator and reads frame stats
# from `dumpsys gfxinfo`. Usage:
#   .\measure.ps1 -Package dev.kirie.launcher.bench -Label before -Serial emulator-5554
param(
    [Parameter(Mandatory = $true)][string]$Package,
    [Parameter(Mandatory = $true)][string]$Label,
    [string]$Serial = "emulator-5554",
    [string]$OutDir = "",
    [int]$Rounds = 3,
    # Any of: start, drawer, fling, pages, settings. Default: all.
    [string[]]$Only = @("start", "drawer", "fling", "pages", "settings")
)
$ErrorActionPreference = "Stop"
# "-Only a,b" through powershell -File arrives as one string: split it.
$Only = $Only | ForEach-Object { $_ -split "," } | ForEach-Object { $_.Trim() } | Where-Object { $_ }
# $PSScriptRoot is empty inside param() defaults on Windows PowerShell 5.1.
if (-not $OutDir) { $OutDir = Join-Path $PSScriptRoot "results" }
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null
$activity = "$Package/dev.kirie.launcher.MainActivity"

# adb.exe, not adb: PowerShell names are case-insensitive, so "adb" would call this function.
function Adb([string]$cmd) { & adb.exe -s $Serial shell $cmd }
function Sleep-Ms([int]$ms) { Start-Sleep -Milliseconds $ms }

$size = (Adb "wm size") -join " "
if ($size -match "Override size: (\d+)x(\d+)") { $W = [int]$Matches[1]; $H = [int]$Matches[2] }
elseif ($size -match "(\d+)x(\d+)") { $W = [int]$Matches[1]; $H = [int]$Matches[2] }
$cx = [int]($W / 2)

function Stats([string]$scenario) {
    $raw = (Adb "dumpsys gfxinfo $Package") -join "`n"
    $get = { param($re) if ($raw -match $re) { $Matches[1] } else { "" } }
    [pscustomobject]@{
        label    = $Label
        scenario = $scenario
        frames   = & $get "Total frames rendered: (\d+)"
        janky    = & $get "Janky frames: \d+ \(([\d.]+)%\)"
        p50      = & $get "50th percentile: (\d+)ms"
        p90      = & $get "90th percentile: (\d+)ms"
        p95      = & $get "95th percentile: (\d+)ms"
        p99      = & $get "99th percentile: (\d+)ms"
        slowUi   = & $get "Number Slow UI thread: (\d+)"
        slowDraw = & $get "Number Slow issue draw commands: (\d+)"
    }
}
function Reset { Adb "dumpsys gfxinfo $Package reset" | Out-Null }
function Home {
    Adb "am start -W -n $activity" | Out-Null
    Sleep-Ms 800
    Adb "input keyevent KEYCODE_BACK" | Out-Null
    Sleep-Ms 400
}

$results = @()

if ($Only -contains "start") {
# 1. Cold start (5 runs): time until the first frame.
$times = @()
for ($i = 0; $i -lt 5; $i++) {
    Adb "am force-stop $Package" | Out-Null
    Sleep-Ms 1500
    $out = (Adb "am start-activity -W -n $activity") -join "`n"
    if ($out -match "TotalTime: (\d+)") { $times += [int]$Matches[1] }
    Sleep-Ms 3000
}
$sorted = $times | Sort-Object
$results += [pscustomobject]@{ label = $Label; scenario = "cold start ms (median of 5)"; frames = ($times -join "/"); janky = ""; p50 = $sorted[[int]($sorted.Count / 2)]; p90 = ""; p95 = ""; p99 = ""; slowUi = ""; slowDraw = "" }
Sleep-Ms 4000

}
if ($Only -contains "drawer") {
# 2. Open and close the drawer (swipe up on home, Back).
Home; Reset
for ($r = 0; $r -lt $Rounds * 3; $r++) {
    Adb "input swipe $cx $([int]($H*0.75)) $cx $([int]($H*0.25)) 220" | Out-Null
    Sleep-Ms 900
    Adb "input keyevent KEYCODE_BACK" | Out-Null
    Sleep-Ms 900
}
$results += Stats "drawer open/close"

}
if ($Only -contains "fling") {
# 3. Fling the drawer list up and down.
Home
Adb "input swipe $cx $([int]($H*0.75)) $cx $([int]($H*0.25)) 220" | Out-Null
Sleep-Ms 1200
Reset
for ($r = 0; $r -lt $Rounds * 2; $r++) {
    Adb "input swipe $cx $([int]($H*0.8)) $cx $([int]($H*0.35)) 90" | Out-Null
    Sleep-Ms 900
}
for ($r = 0; $r -lt $Rounds * 2; $r++) {
    Adb "input swipe $cx $([int]($H*0.4)) $cx $([int]($H*0.85)) 90" | Out-Null
    Sleep-Ms 900
}
$results += Stats "drawer fling"
Adb "input keyevent KEYCODE_BACK" | Out-Null
Sleep-Ms 900

}
if ($Only -contains "pages") {
# 4. Swipe between home pages (needs 2+ pages).
Home; Reset
for ($r = 0; $r -lt $Rounds * 3; $r++) {
    Adb "input swipe $([int]($W*0.85)) $([int]($H*0.45)) $([int]($W*0.15)) $([int]($H*0.45)) 180" | Out-Null
    Sleep-Ms 800
    Adb "input swipe $([int]($W*0.15)) $([int]($H*0.45)) $([int]($W*0.85)) $([int]($H*0.45)) 180" | Out-Null
    Sleep-Ms 800
}
$results += Stats "home page swipes"

}
if ($Only -contains "settings") {
# 5. Open settings (through the Kirie Settings shortcut), scroll it, close it.
Home; Reset
for ($r = 0; $r -lt $Rounds; $r++) {
    Adb "am start -n $Package/dev.kirie.launcher.SettingsShortcut" | Out-Null
    Sleep-Ms 1200
    for ($s = 0; $s -lt 3; $s++) {
        Adb "input swipe $cx $([int]($H*0.8)) $cx $([int]($H*0.35)) 120" | Out-Null
        Sleep-Ms 700
    }
    Adb "input keyevent KEYCODE_BACK" | Out-Null
    Sleep-Ms 900
}
$results += Stats "settings open/scroll/close"

}
if ($results.Count -eq 0) { throw "No scenario ran. -Only takes: start, drawer, fling, pages, settings." }
$file = Join-Path $OutDir "$Label.csv"
$results | Export-Csv -NoTypeInformation -Path $file
$results | Format-Table -AutoSize | Out-String -Width 200 | Write-Output
Write-Output "Saved $file"
