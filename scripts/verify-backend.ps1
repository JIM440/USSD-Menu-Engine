param([string]$JavaHome=$env:JAVA_HOME)
$ErrorActionPreference='Stop'
if (!$JavaHome) { throw 'Set JAVA_HOME to JDK 21 or newer.' }
if (!$env:USSD_DB_PASSWORD) { throw 'Set USSD_DB_PASSWORD before verification.' }
$env:JAVA_HOME=$JavaHome
if($env:OS -eq 'Windows_NT') {
    $javaTemp=Join-Path $env:USERPROFILE '.codex/java-tmp'
    New-Item -ItemType Directory -Path $javaTemp -Force | Out-Null
    $env:JAVA_TOOL_OPTIONS=($env:JAVA_TOOL_OPTIONS+' -Djdk.net.unixdomain.tmpdir="'+$javaTemp+'"').Trim()
}
$projectRoot=Split-Path -Parent $PSScriptRoot
Push-Location (Join-Path $projectRoot 'backend')
try {
    # The integration suite refuses to clear any database not ending in _test.
    & ./mvnw.cmd test
    if($LASTEXITCODE -ne 0) { throw 'Backend verification failed.' }
} finally { Pop-Location }
