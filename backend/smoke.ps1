$ErrorActionPreference = 'Continue'
$root = 'C:\Users\manoh\Desktop\Temp 3 [Tools]\Temp 3\temp_peoject\ff_pannel\drip-client\backend'
Set-Location -LiteralPath $root

$env:DATABASE_PATH = './data/smoke.sqlite'
$env:ADMIN_USER = 'smokeadmin'
$env:ADMIN_PASS = 'SmokePassw0rd2026'

if (Test-Path -LiteralPath "$root\data\smoke.sqlite") { Remove-Item -LiteralPath "$root\data\smoke.sqlite" -Force }
Remove-Item -LiteralPath "$root\smoke.log", "$root\smoke-server.log" -Force -ErrorAction SilentlyContinue

$env:ADMIN_USERNAME = $env:ADMIN_USER
$env:ADMIN_PASSWORD = $env:ADMIN_PASS
node scripts/adminCreateEnv.mjs 2>&1 | Out-File -LiteralPath "$root\smoke-admin.log" -Encoding utf8

$p = Start-Process -FilePath "$root\run-server.cmd" -PassThru -WindowStyle Hidden `
  -RedirectStandardOutput "$root\smoke-server.log" -RedirectStandardError "$root\smoke-server.err.log"
Start-Sleep -Seconds 6

$ready = $false
for ($i = 0; $i -lt 30; $i++) {
  try {
    $r = Invoke-WebRequest -UseBasicParsing -Uri 'http://localhost:4000/api/v1/health' -TimeoutSec 3
    if ($r.StatusCode -eq 200) { $ready = $true; break }
  } catch { }
  Start-Sleep -Seconds 2
}
"server ready: $ready" | Out-File -LiteralPath "$root\smoke.log" -Encoding utf8

if ($ready) {
  node scripts/smoke.mjs http://localhost:4000 2>&1 | Out-File -LiteralPath "$root\smoke.log" -Append -Encoding utf8
  "SMOKE_EXIT=$LASTEXITCODE" | Out-File -LiteralPath "$root\smoke.log" -Append -Encoding utf8
}

Get-CimInstance Win32_Process -Filter "Name='node.exe'" |
  Where-Object { $_.CommandLine -like '*dist/index.js*' } |
  ForEach-Object { try { Stop-Process -Id $_.ProcessId -Force } catch {} }
"SMOKE_DONE" | Out-File -LiteralPath "$root\smoke.log" -Append -Encoding utf8
