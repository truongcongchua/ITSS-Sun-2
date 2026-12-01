[CmdletBinding()]
param(
    [switch]$Verify,
    [switch]$SharedMail,
    [switch]$CheckMailConfig,
    [ValidateRange(1024,65535)]
    [int]$BackendPort = 8080,
    [ValidateRange(1024,65535)]
    [int]$FrontendPort = 5173
)

$ErrorActionPreference = 'Stop'
$config = Join-Path $PSScriptRoot '.env'
if (Test-Path -LiteralPath $config) {
    foreach ($line in Get-Content -LiteralPath $config) {
        if ($line -match '^HANARE_LOCAL_JAVA_HOME=(.+)$') {
            $env:HANARE_LOCAL_JAVA_HOME = $Matches[1].Trim()
        }
        if (($SharedMail -or $CheckMailConfig) -and $line -match '^(HANARE_SMTP_HOST|HANARE_SMTP_PORT|HANARE_SMTP_USER|HANARE_SMTP_PASSWORD|HANARE_MAIL_FROM)=(.+)$') {
            [Environment]::SetEnvironmentVariable($Matches[1], $Matches[2].Trim(), 'Process')
        }
    }
}
if ($SharedMail -or $CheckMailConfig) {
    foreach ($key in 'HANARE_SMTP_HOST', 'HANARE_SMTP_USER', 'HANARE_SMTP_PASSWORD', 'HANARE_MAIL_FROM') {
        if ([string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($key, 'Process'))) {
            throw "Set $key in the local .env file."
        }
    }
    if ($env:HANARE_SMTP_HOST -in 'localhost', '127.0.0.1', '::1', '[::1]') {
        throw 'Shared mail requires the address of your SMTP provider.'
    }
    if (!$env:HANARE_SMTP_PORT) {
        $env:HANARE_SMTP_PORT = '587'
    }
    $env:HANARE_SMTP_AUTH = 'true'
    $env:HANARE_SMTP_TLS = 'true'
    $env:HANARE_MAIL_SIMULATION = 'false'
}
if ($CheckMailConfig) {
    Write-Output 'Shared SMTP settings present. No email sent.'
    return
}
if ($env:HANARE_LOCAL_JAVA_HOME) {
    if (!(Test-Path -LiteralPath (Join-Path $env:HANARE_LOCAL_JAVA_HOME 'bin\javac.exe'))) {
        throw 'HANARE_LOCAL_JAVA_HOME must point to a JDK installation.'
    }
    $env:JAVA_HOME = $env:HANARE_LOCAL_JAVA_HOME
}
Push-Location (Join-Path $PSScriptRoot 'BE')
try {
    if ($Verify) {
        & .\mvnw.cmd -B '-Dtest=MigrationTest,DemoTest,AcceptanceE2ETest' test
    } else {
        $env:SERVER_ADDRESS = '127.0.0.1'
        $env:SERVER_PORT = $BackendPort.ToString()
        $env:HANARE_WEB_ORIGIN = "http://127.0.0.1:$FrontendPort"
        & .\mvnw.cmd -B '-Dspring-boot.run.main-class=app.hanare.DemoRunner' spring-boot:test-run
    }
    exit $LASTEXITCODE
} finally {
    Pop-Location
}
