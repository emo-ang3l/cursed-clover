param([string]$Minecraft)
$ErrorActionPreference='Stop'
Push-Location (Join-Path $PSScriptRoot '..')
try {
    $targets = Get-Content tools/forge-targets.json -Raw | ConvertFrom-Json
    $versions = $targets.PSObject.Properties.Name
    if ($Minecraft) {
        if ($Minecraft -notin $versions) { throw "Unknown Minecraft version $Minecraft" }
        $versions = @($Minecraft)
    }
    New-Item -ItemType Directory -Force ports | Out-Null
    foreach ($v in $versions) {
        node tools/ports.cjs $v
        if ($LASTEXITCODE) { throw "Source preparation failed for $v" }
        & ./gradlew.bat -p "build/ports/$v" --no-daemon build
        if ($LASTEXITCODE) { throw "Build failed for $v" }
        Copy-Item -LiteralPath "build/ports/$v/build/libs/CursedClover-0.8-beta.jar" -Destination "ports/CursedClover-0.8-beta-forge-$v.jar"
    }
} finally {
    Pop-Location
}
