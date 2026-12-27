# Windows JDK 17 may lose non-ANSI characters in the working directory.
# Use a fresh staging directory so old preview classes cannot enter the release.
$ErrorActionPreference = 'Stop'
$stage = Join-Path ([System.IO.Path]::GetTempPath()) ('titan-build-' + [Guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $stage | Out-Null
foreach ($name in 'gradle','gradlew.bat','gradle.properties','build.gradle','settings.gradle','src','LICENSE','THIRD_PARTY_NOTICES.md') {
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot $name) -Destination $stage -Recurse
}
Push-Location -LiteralPath $stage
try {
    & .\gradlew.bat clean build --console plain
    if ($LASTEXITCODE -ne 0) { throw "Gradle failed in $stage" }
    $product = Join-Path $PSScriptRoot 'build/libs'
    New-Item -ItemType Directory -Path $product -Force | Out-Null
    $artifacts = @(Get-ChildItem -LiteralPath 'build/libs' -Filter 'TitanQuarry-*.jar' -File |
        Where-Object { $_.Name -notmatch 'unobfuscated' })
    if ($artifacts.Count -ne 1) { throw "Check the artifacts in $stage/build/libs" }
    Copy-Item -LiteralPath $artifacts[0].FullName -Destination $product -Force -PassThru
} finally {
    Pop-Location
}
