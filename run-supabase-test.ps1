[CmdletBinding()]
param(
    [switch]$Seed,
    [ValidatePattern('^hanare_test_[a-z0-9_]{1,48}$')]
    [string]$Schema = 'hanare_test_mvp'
)

$ErrorActionPreference = 'Stop'
$config = Join-Path $PSScriptRoot '.env'
if (Test-Path -LiteralPath $config) {
    foreach ($line in Get-Content -LiteralPath $config) {
        if ($line -match '^(HANARE_[A-Z_]+)=(.*)$') {
            [Environment]::SetEnvironmentVariable($Matches[1], $Matches[2], 'Process')
        }
    }
}
foreach ($key in 'HANARE_DB_URL','HANARE_DB_USER','HANARE_DB_PASSWORD','HANARE_JWT_SECRET') {
    if (![Environment]::GetEnvironmentVariable($key)) { throw "Thiếu $key trong môi trường hoặc .env" }
}
if ($env:HANARE_JWT_SECRET.Length -lt 32) { throw 'HANARE_JWT_SECRET cần ít nhất 32 byte.' }
$jdbc = [Uri]($env:HANARE_DB_URL -replace '^jdbc:', '')
$query = [System.Web.HttpUtility]::ParseQueryString($jdbc.Query)
$query.Set('currentSchema', $Schema)
$query.Set('sslmode','require')
$db = [UriBuilder]::new($jdbc)
$db.Query = $query.ToString()
$env:HANARE_DB_URL = 'jdbc:' + $db.Uri.AbsoluteUri
$env:SPRING_FLYWAY_DEFAULT_SCHEMA = $Schema
$env:SPRING_FLYWAY_SCHEMAS = $Schema
$env:SERVER_ADDRESS = '127.0.0.1'
$env:SPRING_PROFILES_ACTIVE = if ($Seed) { 'demo' } else { 'default' }
Push-Location (Join-Path $PSScriptRoot 'BE')
try {
    & .\mvnw.cmd spring-boot:run
    exit $LASTEXITCODE
} finally {
    Pop-Location
}
