param(
    [string]$BaseUrl = 'http://localhost:8080',
    [string]$WslDistro,
    [switch]$Recreate
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot

function Invoke-Compose {
    if ($WslDistro) {
        $env:WSL_UTF8 = '1'
        & wsl.exe -d $WslDistro -- docker compose @args
    } else {
        & docker compose @args
    }
    if ($LASTEXITCODE -ne 0) { throw "Compose failed: $args" }
}

function Invoke-Api {
    param([string]$Method, [string]$Path, [int]$Expected, [string]$Profile, [hashtable]$Body)

    $curl = Get-Command curl.exe -ErrorAction SilentlyContinue
    if (!$curl) { $curl = Get-Command curl }
    $options = @('--silent', '--show-error', '--max-time', '20', '--write-out', '\n%{http_code}', '--request', $Method, "$($BaseUrl.TrimEnd('/'))$Path")
    if ($Profile) { $options += @('--header', "X-Profile-Id: $Profile") }
    $inputFile = $null
    try {
        if ($Body) {
            $inputFile = [IO.Path]::GetTempFileName()
            [IO.File]::WriteAllText($inputFile, ($Body | ConvertTo-Json -Compress))
            $options += @('--header', 'Content-Type: application/json', '--data-binary', "@$inputFile")
        }
        $parts = @(& $curl.Source @options)
        if ($LASTEXITCODE -ne 0 -or $parts.Count -lt 2) { throw "curl failed for $Method $Path" }
        $status = [int]$parts[-1]
        $json = $parts[0..($parts.Count - 2)] -join "`n"
        Write-Host "$Method $Path -> HTTP $status"
        Write-Host $json
        if ($status -ne $Expected) { throw "Expected HTTP $Expected, received $status" }
        $json | ConvertFrom-Json
    } finally {
        if ($inputFile) { [IO.File]::Delete($inputFile) }
    }
}

Push-Location $root
try {
    Invoke-Compose ps
    $null = Invoke-Api GET '/health' 200
    $profile = Invoke-Api POST '/api/profiles' 201 -Body @{name = 'Проверка API'}
    $null = Invoke-Api GET "/api/profiles/$($profile.id)" 200
    $habit = Invoke-Api POST '/api/habits' 201 -Profile $profile.id -Body @{title = 'Читать 20 минут'; color = 'green'}
    $moscow = if ([Environment]::OSVersion.Platform -eq 'Win32NT') { 'Russian Standard Time' } else { 'Europe/Moscow' }
    $today = [TimeZoneInfo]::ConvertTimeBySystemTimeZoneId([DateTimeOffset]::UtcNow, $moscow).ToString('yyyy-MM-dd')
    $date = [datetime]::ParseExact($today, 'yyyy-MM-dd', [Globalization.CultureInfo]::InvariantCulture)
    $week = $date.AddDays(-(([int]$date.DayOfWeek + 6) % 7)).ToString('yyyy-MM-dd')
    $checkIn = "/api/habits/$($habit.id)/check-ins/$today"
    $null = Invoke-Api PUT $checkIn 200 -Profile $profile.id
    $null = Invoke-Api PUT $checkIn 200 -Profile $profile.id
    $list = "/api/habits?week=$week"
    $items = @(Invoke-Api GET $list 200 -Profile $profile.id)
    if ($items.Count -ne 1 -or $items[0].completedDates.Count -ne 1 -or $items[0].completedDates[0] -ne $today) {
        throw 'Expected exactly one completed date'
    }

    $null = Invoke-Api DELETE $checkIn 200 -Profile $profile.id
    $items = @(Invoke-Api GET $list 200 -Profile $profile.id)
    if ($items[0].completedDates.Count -ne 0) { throw 'The date should be unchecked' }
    $null = Invoke-Api PUT $checkIn 200 -Profile $profile.id
    Invoke-Compose logs --tail 18 activity
    if ($Recreate) {
        Write-Host 'docker compose down (keep named volume)'
        Invoke-Compose down
        Write-Host 'docker compose up -d --wait'
        Invoke-Compose up -d --wait
        Invoke-Compose ps
        $items = @(Invoke-Api GET $list 200 -Profile $profile.id)
        if ($items[0].id -ne $habit.id -or $items[0].completedDates.Count -ne 1 -or $items[0].completedDates[0] -ne $today) {
            throw 'The habit or the completed date disappeared after container recreation'
        }
        Write-Host 'OK: habit and completed date persisted'
    }
} finally {
    Pop-Location
}
