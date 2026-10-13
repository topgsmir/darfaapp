<#
Build a customer edition without editing application source:
.\branding\build-brand.ps1 -Name 'نام مشتری' -Logo 'C:\logos\customer.png'
Keep the same name/application ID and signing key for customer updates.
Release APKs are unsigned; keep signing keys outside the repository.
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory=$true)][string]$Name,
    [Parameter(Mandatory=$true)][string]$Logo,
    [string]$ApplicationId,
    [string]$Bot = 'darfanet_bot',
    [string]$Version = '1.3.0',
    [int]$VersionCode = 9,
    [switch]$DebugBuild
)
$ErrorActionPreference = 'Stop'
$projectDirectory = Split-Path $PSScriptRoot -Parent
$logoPath = (Resolve-Path -LiteralPath $Logo).Path
if ([string]::IsNullOrWhiteSpace($Name)) { throw 'Name cannot be empty.' }
$digest = [Security.Cryptography.SHA256]::Create()
try {
    $key = ([BitConverter]::ToString($digest.ComputeHash([Text.Encoding]::UTF8.GetBytes($Name.Trim())))).Replace('-','').ToLowerInvariant().Substring(0,12)
} finally { $digest.Dispose() }
if ([string]::IsNullOrWhiteSpace($ApplicationId)) { $ApplicationId = 'com.darfanet.brand.b' + $key }
$buildTask = if ($DebugBuild) { ':app:assembleFdroidDebug' } else { ':app:assembleFdroidRelease' }
Push-Location -LiteralPath $projectDirectory
try {
    # Windows PowerShell 5 reports Java stderr warnings as errors when redirected.
    # Trust Gradle's exit status, not stderr. Remove this when PS5 is no longer supported.
    $previousErrorPreference = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try {
        & .\gradlew.bat $buildTask "-PbrandName=$Name" "-PbrandLogo=$logoPath" "-PbrandApplicationId=$ApplicationId" "-PbrandFileName=Brand_$key" "-PbrandBot=$Bot" "-PdarfanetVersion=$Version" "-PdarfanetVersionCode=$VersionCode"
    } finally { $ErrorActionPreference = $previousErrorPreference }
    if ($LASTEXITCODE -ne 0) { throw "Gradle build failed: $LASTEXITCODE" }
    Write-Output "Application ID: $ApplicationId.fdroid"
    Write-Output "APKs: $projectDirectory\app\build\outputs\apk\fdroid"
    if (-not $DebugBuild) { Write-Output 'Sign the release APK with the customer signing key before distribution.' }
} finally { Pop-Location }
