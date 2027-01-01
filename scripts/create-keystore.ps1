<#
Creates the key that signs every release of Arnav Fit. Run it once, yourself, in PowerShell:

    powershell -ExecutionPolicy Bypass -File scripts\create-keystore.ps1

It writes the key and its password OUTSIDE this repo, tells Gradle where they are, and stores them
in this repo's GitHub Actions secrets. Nothing secret is printed.

If you lose this key, phones that have the app can never be updated again. Back it up.
#>
param(
    [string]$Folder = (Join-Path $env:USERPROFILE ".arnavfit-signing"),
    [string]$Repo = "Arnav-Dugad/arnav-fit",
    [string]$GradleProperties = (Join-Path $env:USERPROFILE ".gradle\gradle.properties"),
    [switch]$SkipGitHub
)
$ErrorActionPreference = "Stop"

$keystore = Join-Path $Folder "arnav-fit-release.jks"
if (Test-Path $keystore) { throw "A key already exists at $keystore. Keep it: a new key cannot update the app." }
if ((Test-Path $GradleProperties) -and (Select-String -Path $GradleProperties -Pattern "^ARNAVFIT_" -Quiet)) {
    throw "$GradleProperties already has ARNAVFIT_ entries. Check them before making a new key."
}
$keytool = @("$env:ProgramFiles\Android\Android Studio\jbr\bin\keytool.exe", "$env:JAVA_HOME\bin\keytool.exe") |
    Where-Object { Test-Path $_ } | Select-Object -First 1
if (-not $keytool) { throw "keytool was not found. Install Android Studio first." }

$bytes = New-Object byte[] 24
$random = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$random.GetBytes($bytes)
$password = -join ($bytes | ForEach-Object { $_.ToString("x2") })

New-Item -ItemType Directory -Force $Folder | Out-Null
# Passed through the environment, so the password never appears in the process list.
$env:ARNAVFIT_NEW_PASSWORD = $password
try {
    & $keytool -genkeypair -keystore $keystore -storetype PKCS12 -alias arnavfit -keyalg RSA -keysize 4096 `
        -validity 12000 -dname "CN=Arnav Fit" -storepass:env ARNAVFIT_NEW_PASSWORD -keypass:env ARNAVFIT_NEW_PASSWORD
    if ($LASTEXITCODE -ne 0) { throw "keytool failed" }
} finally {
    Remove-Item Env:\ARNAVFIT_NEW_PASSWORD
}

$lines = @(
    ""
    "# Arnav Fit release signing. Back up this file AND $Folder. Never commit either."
    "ARNAVFIT_KEYSTORE=$($keystore -replace '\\', '/')"
    "ARNAVFIT_STORE_PASSWORD=$password"
    "ARNAVFIT_KEY_ALIAS=arnavfit"
    "ARNAVFIT_KEY_PASSWORD=$password"
) -join "`n"
New-Item -ItemType Directory -Force (Split-Path $GradleProperties) | Out-Null
[System.IO.File]::AppendAllText($GradleProperties, "$lines`n")

if (-not $SkipGitHub) {
    $secrets = @{
        KEYSTORE_BASE64 = [Convert]::ToBase64String([System.IO.File]::ReadAllBytes($keystore))
        STORE_PASSWORD  = $password
        KEY_ALIAS       = "arnavfit"
        KEY_PASSWORD    = $password
    }
    foreach ($name in $secrets.Keys) {
        $secrets[$name] | & gh secret set $name --repo $Repo
        if ($LASTEXITCODE -ne 0) { throw "Could not store $name on GitHub. Is 'gh auth status' fine?" }
    }
}

Write-Host ""
Write-Host "Done. Copy this folder somewhere safe, such as a USB stick or password manager:"
Write-Host "  $Folder"
Write-Host "and this file, which holds the password:"
Write-Host "  $GradleProperties"
