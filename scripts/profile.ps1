# Records which code the app needs at its start and in use, for app/src/main/baselineProfiles.
# Before: a phone or emulator with the app installed, past its welcome and with steps to show.
# The PC has 16 GB: build first (-Build), then start the emulator and run it again without -Build.
# -Device is its name in "adb devices".
param([switch]$Build, [string]$Device = "emulator-5554")
$ErrorActionPreference = "Stop"
$root = Split-Path $PSScriptRoot
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
$tests = "com.arnavdugad.fit.benchmark"

if ($Build) {
    & "$root\gradlew.bat" -p $root :app:assembleGithubBenchmark :benchmark:assembleGithubBenchmark "-Parnavfit.profile=true"
    exit $LASTEXITCODE
}
& $adb -s $Device install -r -t "$root\app\build\outputs\apk\github\benchmark\app-github-benchmark.apk"
& $adb -s $Device install -r -t "$root\benchmark\build\outputs\apk\github\benchmark\benchmark-github-benchmark.apk"
$log = & $adb -s $Device shell am instrument -w -e class "$tests.ProfileMaker" -e profile yes "$tests/androidx.test.runner.AndroidJUnitRunner"
$log
if (-not ($log -match "^OK \(2 tests\)")) { throw "The recording failed" }

$from = "/sdcard/Android/media/$tests"
$to = "$root\app\src\main\baselineProfiles"
New-Item -ItemType Directory -Force $to | Out-Null
# The start is part of the baseline too: what is not in there is not compiled ahead.
function Save-Rules($pattern, $file) {
    $rules = & $adb -s $Device shell "for f in $from/$pattern; do cat `$f; echo; done" | Where-Object { $_ } | Sort-Object -Unique -CaseSensitive
    if (-not $rules) { throw "Nothing recorded for $file" }
    [IO.File]::WriteAllText("$to\$file", ($rules -join "`n") + "`n")
    "$file  $($rules.Count) rules"
}
Save-Rules "ProfileMaker_*-prof.txt" "baseline-prof.txt"
Save-Rules "ProfileMaker_*-startup-prof.txt" "startup-prof.txt"
