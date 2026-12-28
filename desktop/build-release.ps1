#Requires -Version 7.4

param([switch]$SkipTests)

$ErrorActionPreference = "Stop"
$PSNativeCommandUseErrorActionPreference = $true

$Root = Split-Path -Parent $PSScriptRoot
$Resources = "$Root\desktop\resources"

New-Item `
    -ItemType Directory `
    -Path $Resources `
    -Force | Out-Null

# Populate Java

Write-Host "Populating Java runtime"

$JavaDirectory = "$Resources\java"

if (!$env:JAVA_HOME -or
        !(Test-Path "$env:JAVA_HOME\bin\java.exe")) {
    throw "JAVA_HOME must point to a valid Java installation"
}

if (Test-Path $JavaDirectory) {
    Remove-Item $JavaDirectory -Recurse -Force
}

New-Item -ItemType Directory `
    -Path $JavaDirectory -Force | Out-Null

Copy-Item "$env:JAVA_HOME\*" `
    $JavaDirectory -Recurse -Force

& "$Resources\java\bin\java.exe" -version

# Populate PostgreSQL

Write-Host "Populating PostgreSQL runtime"

$PostgresUrl = "https://get.enterprisedb.com/postgresql/postgresql-17.12-4-windows-x64-binaries.zip"
$PostgresSha256 = "a8cc32b7b87f849fe02f53a07a08f5f3fea1941bd607d347f1454e0502806a08"

$PostgresDirectory = "$Resources\postgres"
$TempDirectory = Join-Path $env:TEMP ([guid]::NewGuid().ToString())
$PostgresZip = "$TempDirectory\postgres.zip"
$ExtractDirectory = "$TempDirectory\extracted"

New-Item -ItemType Directory `
    -Path $TempDirectory | Out-Null

try {
    Invoke-WebRequest `
        -Uri $PostgresUrl `
        -OutFile $PostgresZip

    $ActualHash = (
    Get-FileHash $PostgresZip -Algorithm SHA256
    ).Hash

    if ($ActualHash -ne $PostgresSha256) {
        throw "PostgreSQL checksum mismatch"
    }

    Expand-Archive `
        -Path $PostgresZip `
        -DestinationPath $ExtractDirectory

    $PostgresSource = "$ExtractDirectory\pgsql"

    if (!(Test-Path "$PostgresSource\bin\pg_ctl.exe") -or
            !(Test-Path "$PostgresSource\bin\initdb.exe")) {
        throw "Invalid PostgreSQL binary archive"
    }

    if (Test-Path $PostgresDirectory) {
        Remove-Item $PostgresDirectory -Recurse -Force
    }

    Move-Item $PostgresSource $PostgresDirectory
}
finally {
    Remove-Item $TempDirectory -Recurse -Force
}

& "$Resources\postgres\bin\postgres.exe" --version

# Build frontend

Write-Host "Building frontend"
Set-Location "$Root\frontend"
npm ci
npm run build

# Copy frontend into Spring Boot resources

$StaticDirectory = "$Root\src\main\resources\static"

if (Test-Path $StaticDirectory) {
    Remove-Item `
        $StaticDirectory `
        -Recurse `
        -Force
}

New-Item `
    -ItemType Directory `
    -Path $StaticDirectory `
    -Force | Out-Null

Copy-Item `
    "$Root\frontend\dist\*" `
    $StaticDirectory `
    -Recurse `
    -Force

# Build backend and run tests

Write-Host "Building Spring Boot backend"

Set-Location $Root

# This script can be run from places other than the github actions tag push workflow
$AppVersion = "1.0.0-SNAPSHOT"

if ($env:GITHUB_REF_NAME -and $env:GITHUB_REF_TYPE -eq "tag") {
    $AppVersion = $env:GITHUB_REF_NAME.Substring(1)
}

if ($SkipTests) {
    mvn -B clean package -DskipTests "-Drevision=$AppVersion"
}
else {
    mvn -B clean package "-Drevision=$AppVersion"
}

# Copy backend into Electron resources

$BackendDirectory = "$Root\desktop\resources\backend"

New-Item `
    -ItemType Directory `
    -Path $BackendDirectory `
    -Force | Out-Null

Copy-Item `
    "$Root\target\workflow-engine.jar" `
    "$BackendDirectory\workflow-engine.jar" `
    -Force

# Install Electron dependencies

Set-Location "$Root\desktop"

npm ci

# Build native Windows addon

Write-Host "Building native Windows job addon"

$ElectronVersion = node -p "require('electron/package.json').version"

Set-Location "$Root\desktop\native-job"

node "$Root\desktop\node_modules\node-gyp\bin\node-gyp.js" rebuild `
    --target=$ElectronVersion `
    --arch=x64 `
    --dist-url=https://electronjs.org/headers

# Verify required packaged resources
$RequiredFiles = @(
    "$Root\desktop\resources\java\bin\java.exe",
    "$Root\desktop\resources\postgres\bin\pg_ctl.exe",
    "$Root\desktop\resources\postgres\bin\initdb.exe",
    "$Root\desktop\resources\backend\workflow-engine.jar",
    "$Root\desktop\native-job\build\Release\job.node"
)

foreach ($File in $RequiredFiles) {
    if (!(Test-Path $File)) {
        throw "Missing required release file: $File"
    }
}

# Build installer

Write-Host "Building Electron installer"

Set-Location "$Root\desktop"

npm run make