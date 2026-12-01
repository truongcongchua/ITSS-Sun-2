[CmdletBinding()]
param([switch]$CheckConfig)

$runner = Join-Path $PSScriptRoot 'run-local-db-test.ps1'
if ($CheckConfig) {
    & $runner -CheckMailConfig
} else {
    & $runner -SharedMail
    exit $LASTEXITCODE
}
