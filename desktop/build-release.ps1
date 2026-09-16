$Root = "C:\Projects\workflow-engine"

Set-Location "$Root\frontend"
npm run build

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

Set-Location $Root

mvn clean package

$BackendDirectory = "$Root\desktop\resources\backend"

New-Item `
    -ItemType Directory `
    -Path $BackendDirectory `
    -Force | Out-Null

Copy-Item `
    "$Root\target\workflow-engine.jar" `
    "$BackendDirectory\workflow-engine.jar" `
    -Force

Write-Host "Building native Windows job addon"

Set-Location "$Root\desktop\native-job"

npx node-gyp rebuild `
    --target=44.3.0 `
    --arch=x64 `
    --dist-url=https://electronjs.org/headers

Write-Host "Building Electron installer"

Set-Location "$Root\desktop"

npm run make