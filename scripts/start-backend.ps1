param([string]$JavaHome=$env:JAVA_HOME)
$ErrorActionPreference='Stop'
if(!$JavaHome) { throw 'Set JAVA_HOME to JDK 21 or newer, or pass -JavaHome.' }
if(!$env:USSD_DB_PASSWORD) { throw 'Set USSD_DB_PASSWORD to the existing PostgreSQL password.' }
$env:JAVA_HOME=$JavaHome
if($env:OS -eq 'Windows_NT') {
    $javaTemp=Join-Path $env:USERPROFILE '.codex/java-tmp'
    New-Item -ItemType Directory -Path $javaTemp -Force | Out-Null
    $env:JAVA_TOOL_OPTIONS=($env:JAVA_TOOL_OPTIONS+' -Djdk.net.unixdomain.tmpdir="'+$javaTemp+'"').Trim()
}
$projectRoot=Split-Path -Parent $PSScriptRoot
Push-Location (Join-Path $projectRoot 'backend')
try {
    & ./mvnw.cmd spring-boot:run
    if($LASTEXITCODE -ne 0) { throw 'Backend startup exited with an error.' }
} finally { Pop-Location }
