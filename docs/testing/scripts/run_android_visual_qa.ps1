# HisWord Autonomous Android Visual + Functional + Multi-Window QA Runner
param(
    [string]$OutDir = "C:\Users\maxmm\OneDrive\المستندات\Copilot\hisword\docs\screenshots\android",
    [string]$Package = "com.adventdigital.hisword"
)

$ErrorActionPreference = "Continue"
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { "$env:LOCALAPPDATA\Android\Sdk" }
$adb = "$sdk\platform-tools\adb.exe"

if (-not (Test-Path $adb)) {
    Write-Error "adb.exe not found at $adb"
    exit 1
}

New-Item -ItemType Directory -Path $OutDir -Force | Out-Null

function Capture-Screen([string]$Name, [int]$WaitSec = 2) {
    Start-Sleep -Seconds $WaitSec
    $remote = "/sdcard/hisword_$Name"
    $local = Join-Path $OutDir $Name
    & $adb shell screencap -p $remote 2>$null | Out-Null
    & $adb pull $remote $local 2>$null | Out-Null
    if (Test-Path $local) {
        $len = (Get-Item $local).Length
        Write-Output "[SHOT] $Name ($len bytes)"
    } else {
        Write-Output "[WARN] Failed to pull $Name"
    }
}

function Tap-ByTextOrFallback([string]$Pattern, [int]$FallbackX, [int]$FallbackY) {
    $xmlPath = "$env:TEMP\hisword_ui.xml"
    Remove-Item $xmlPath -Force -ErrorAction SilentlyContinue
    & $adb shell rm -f /sdcard/hisword_ui.xml 2>$null | Out-Null
    & $adb shell uiautomator dump /sdcard/hisword_ui.xml 2>$null | Out-Null
    & $adb pull /sdcard/hisword_ui.xml $xmlPath 2>$null | Out-Null
    if (Test-Path $xmlPath) {
        try {
            [xml]$doc = Get-Content $xmlPath
            $nodes = $doc.SelectNodes("//node")
            foreach ($n in $nodes) {
                $txt = "$($n.text) $($n.'content-desc')"
                if ($txt -match $Pattern -and $n.bounds -match '\[(\d+),(\d+)\]\[(\d+),(\d+)\]') {
                    $cx = [int](([int]$Matches[1] + [int]$Matches[3]) / 2)
                    $cy = [int](([int]$Matches[2] + [int]$Matches[4]) / 2)
                    Write-Output "[TAP-UI] '$Pattern' -> ($cx, $cy)"
                    & $adb shell input tap $cx $cy
                    return
                }
            }
        } catch {}
    }
    Write-Output "[TAP-FB] '$Pattern' -> ($FallbackX, $FallbackY)"
    & $adb shell input tap $FallbackX $FallbackY
}

Write-Output "=== HisWord Autonomous Android QA ==="
& $adb wait-for-device
& $adb shell input keyevent 224 | Out-Null
& $adb shell wm dismiss-keyguard 2>$null | Out-Null
& $adb logcat -c
& $adb shell wm size reset
& $adb shell wm density reset
& $adb shell settings put system accelerometer_rotation 0
& $adb shell settings put system user_rotation 0

# 1. Fresh cold launch -> Splash -> Home
& $adb shell am force-stop $Package
Start-Sleep -Seconds 1
& $adb shell monkey -p $Package -c android.intent.category.LAUNCHER 1 2>$null | Out-Null
Capture-Screen "01_android_home.png" 13

# 2. Bible Reader (John 3 KJV via deep link)
& $adb shell am start -a android.intent.action.VIEW -d "sword://KJV/John.3.16" 2>$null | Out-Null
Capture-Screen "02_android_reader_john3.png" 5

# 3. Overflow menu (More options) -> Commentary Panel
Tap-ByTextOrFallback "More options|\u22EE" 1010 150
Capture-Screen "03_android_reader_menu.png" 2
Tap-ByTextOrFallback "Commentary" 760 798
Capture-Screen "04_android_reader_commentary.png" 3
# Dismiss Commentary sheet using its Close icon (stay on Reader!)
Tap-ByTextOrFallback "Close commentary|^Close$" 985 1350
Start-Sleep -Seconds 1

# 3b. Live End-to-End Android TextToSpeech (TTS) Player Test
Write-Output "=== Android Live TextToSpeech (TTS) E2E Test ==="
Tap-ByTextOrFallback "Listen aloud|TTS|Headphones" 756 150
Start-Sleep -Seconds 3
Tap-ByTextOrFallback "^Play$|Resume" 460 2110
Capture-Screen "15_android_tts_player_playing.png" 4
Tap-ByTextOrFallback "Next Verse" 680 2110
Start-Sleep -Seconds 2
Tap-ByTextOrFallback "^Pause$" 460 2110
Start-Sleep -Seconds 1
Tap-ByTextOrFallback "^Stop$" 860 2110
Start-Sleep -Seconds 1
$ttsLogs = & $adb logcat -d | Select-String -Pattern "TextToSpeech|BibleTtsPlayer" | Select-Object -Last 8
Write-Output "TTS Logcat Diagnostics:"
$ttsLogs | ForEach-Object { Write-Output "  $_" }
Tap-ByTextOrFallback "^Back$" 72 150
Start-Sleep -Seconds 2

# 4. Deep link bible://Ps.23.1
& $adb shell am start -a android.intent.action.VIEW -d "bible://Ps.23.1" 2>$null | Out-Null
Capture-Screen "05_android_deeplink_ps23.png" 3

# 5. Return to Home and test Bottom Navigation Tabs (Search, Bookmarks, Settings)
& $adb shell input tap 70 165
Start-Sleep -Seconds 2
Tap-ByTextOrFallback "^Search$" 756 2230
Capture-Screen "06_android_search.png" 2

Tap-ByTextOrFallback "^Bookmarks$" 540 2230
Capture-Screen "07_android_bookmarks.png" 2

Tap-ByTextOrFallback "^Settings$" 972 2230
Capture-Screen "08_android_settings.png" 2

# 6. Home -> Scroll down -> Study Hub / Split Reader
Tap-ByTextOrFallback "^Home$" 108 2230
Start-Sleep -Seconds 2
& $adb shell input swipe 540 1900 540 400 500
Start-Sleep -Seconds 1
Tap-ByTextOrFallback "Study Hub|Xiphos|Study Pad" 780 1400
Capture-Screen "09_android_study_hub.png" 3

# 7. ContentProvider query (AB.13)
Write-Output "=== ContentProvider Query ==="
& $adb shell content query --uri "content://$Package.provider/bible/versions"

# 8. Edge Case: 100% Offline Airplane Mode SWORD Deep Link
Write-Output "=== Offline Airplane Mode Test ==="
& $adb shell cmd connectivity airplane-mode enable
Start-Sleep -Seconds 1
& $adb shell am start -a android.intent.action.VIEW -d "sword://KJV/Rom.8.28" 2>$null | Out-Null
Capture-Screen "10_android_edge_offline_rom8.png" 5
& $adb shell cmd connectivity airplane-mode disable
Start-Sleep -Seconds 1

# 9. Multi-Window, Landscape, Tablet, Foldable & Density Matrix
Write-Output "=== Multi-Window & Form-Factor Matrix ==="

# Phone Landscape
& $adb shell settings put system user_rotation 1
Capture-Screen "11_android_phone_landscape.png" 3
& $adb shell settings put system user_rotation 0
Start-Sleep -Seconds 1

# Tablet Landscape (1280 x 800 dp)
& $adb shell wm size 2560x1600
& $adb shell wm density 320
Capture-Screen "12_android_tablet_landscape.png" 3

# Unfolded Foldable (841 x 701 dp)
& $adb shell wm size 2208x1840
& $adb shell wm density 420
Capture-Screen "13_android_foldable_unfolded.png" 3

# Density-only scaling check
& $adb shell wm size reset
& $adb shell wm density 280
Capture-Screen "14_android_density_scaled.png" 3

# Restore native display
& $adb shell wm size reset
& $adb shell wm density reset
Start-Sleep -Seconds 2

# 10. Crash check (AndroidRuntime:E must be empty!)
Write-Output "=== Crash Check (AndroidRuntime:E) ==="
$crashes = & $adb logcat -d -s AndroidRuntime:E | Select-String "FATAL EXCEPTION|Process: $Package"
if ($crashes) {
    Write-Output "[FAIL] CRASHES DETECTED:"
    $crashes | ForEach-Object { Write-Output $_ }
    exit 1
} else {
    Write-Output "[PASS] ZERO AndroidRuntime crashes across all 15 screens (including Live TTS) and form factors!"
}
