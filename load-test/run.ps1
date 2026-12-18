# k6 실행 도우미 (Windows PowerShell). 긴 docker 명령을 감싼다. 실제로 실행하는 명령은 화면에 먼저 출력한다.
#
# 사용: 저장소 루트의 lt.cmd로 실행한다(PowerShell은 .\lt, cmd는 lt). README 참고
#   lt seed-members       시드 회원 생성 (회원가입 API)
#   lt seed-stores        시드 매장 생성 (load-test/infra의 MySQL에 SQL 실행)
#   lt smoke              분석 1건이 COMPLETED까지 가는지 확인
#   lt reset-analyses     시드 매장의 분석을 모두 지운다 (측정을 다시 실행하기 전)
#   lt callback-race      즉시 콜백 (Mock AI instant)
#   lt ai-hang            AI 서버 무응답 (Mock AI hang)
#   lt analysis-latency   분석 요청 응답 시간 (Mock AI normal / sync)
#   lt callback-duplicate 같은 콜백 동시 중복 (Mock AI duplicate)
#   lt callback-late      분석 시간 초과 뒤 늦은 4차 콜백 (Mock AI late)
#   lt check-callbacks    시드 매장 분석의 저장 건수를 기대값과 비교한다
#   lt callback-overhead  콜백 처리 전후 성능 비교 (Mock AI normal / duplicate)
#   lt signature-attacks  서명 없는·위조·변조·재전송 요청이 거부되는지 확인 (.env에 INTERNAL_API_SECRET 필요)
#   lt real-sample        실제 AI 서버로 분석을 차례로 실행한다 (OpenAI 비용이 든다)
#   lt stage-durations    시드 매장 분석의 상태 이력으로 단계별 소요 시간을 계산한다
#   lt analysis-polling   폴링 전략별 상태 조회 요청 수와 완료 감지 지연 비교 (Mock AI normal, 실측 지연)
#   lt detect-delay       완료 감지 지연을 Prometheus에서 조회한다 (-Range 40m: 거슬러 올라갈 구간, 기본 1h. -At: 구간 끝 유닉스 시각, 기본 지금)
#   lt polling-stats      상태 조회 API 요청 수·초당 요청 수·p50·p95와 커넥션 풀을 Prometheus에서 조회한다 (-Range, -At은 detect-delay와 같다)
#   lt smoke -Vars ANALYSIS_TIMEOUT_MS=60000     환경 변수 추가 (여러 개는 쉼표로 구분한다)
#
# 자동으로 하는 것: testid 태그(<이름>-<월일>-<시분>), Prometheus가 켜져 있으면 결과 전송, 요약 JSON 저장(results/raw/)
# lt.cmd 없이 직접: .\load-test\run.ps1 smoke (실행 정책 때문에 막히면 powershell -ExecutionPolicy Bypass -File .\load-test\run.ps1 smoke)
param(
    # 짧은 이름(위 목록)이나 k6 스크립트 경로(load-test 기준)를 받는다
    [Parameter(Mandatory = $true, Position = 0)][string]$Script,
    # Grafana k6 대시보드의 testid로 사용한다. 주지 않으면 <이름>-<월일>-<시분>으로 지정한다
    [string]$Tag,
    # 스크립트에 넘길 환경 변수를 KEY=VALUE로 받는다. 여러 개는 쉼표로 구분한다: VUS=20,DURATION=10m
    [string[]]$Vars = @(),
    # Prometheus로 결과를 보내지 않는다 (기본: Prometheus가 켜져 있으면 보낸다)
    [switch]$NoPrometheus,
    # 요약 JSON(results/raw/)을 남기지 않는다
    [switch]$NoSummary,
    [string]$K6Image = 'grafana/k6:1.3.0',
    # detect-delay·polling-stats에서 거슬러 올라가 조회할 구간이다. Prometheus 구간 표기(30m, 1h, 615s 등)를 사용한다
    [string]$Range = '1h',
    # detect-delay·polling-stats에서 구간의 끝 시각(유닉스 초)이다. 주지 않으면 지금을 사용한다. analysis-polling이 끝날 때 출력하는 값을 넣는다
    [string]$At,
    # 그 밖의 k6 옵션은 그대로 전달한다. 예: --vus 2
    [Parameter(ValueFromRemainingArguments = $true)][string[]]$K6Args
)

$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot

# 짧은 이름마다 스크립트 경로와 미리 넣을 환경 변수를 정의한다
$presets = @{
    'smoke'            = @{ Path = 'scenarios/smoke.js'; Vars = @() }
    'seed-members'     = @{ Path = 'seed/seed-members.js'; Vars = @() }
    'callback-race'    = @{ Path = 'scenarios/callback-race.js'; Vars = @() }
    'ai-hang'          = @{ Path = 'scenarios/ai-hang.js'; Vars = @() }
    'analysis-latency' = @{ Path = 'scenarios/analysis-latency.js'; Vars = @() }
    'callback-duplicate' = @{ Path = 'scenarios/callback-duplicate.js'; Vars = @() }
    'callback-late'    = @{ Path = 'scenarios/callback-late.js'; Vars = @() }
    'callback-overhead' = @{ Path = 'scenarios/callback-overhead.js'; Vars = @() }
    'signature-attacks' = @{ Path = 'scenarios/signature-attacks.js'; Vars = @() }
    'real-sample'      = @{ Path = 'scenarios/real-sample.js'; Vars = @() }
    'analysis-polling' = @{ Path = 'scenarios/analysis-polling.js'; Vars = @() }
}
# 이 이름들은 k6 대신 infra MySQL 컨테이너에서 SQL을 실행한다
$sqlCommands = @{
    'seed-stores'    = 'seed/seed-stores.sql'
    'reset-analyses' = 'seed/reset-analyses.sql'
    'check-callbacks' = 'seed/check-callbacks.sql'
    'stage-durations' = 'sql/stage-durations.sql'
}

function Read-EnvFile([string]$file) {
    $values = @{}
    if (Test-Path $file) {
        foreach ($line in Get-Content -Encoding UTF8 $file) {
            if ($line -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$') {
                $values[$Matches[1]] = $Matches[2].Trim()
            }
        }
    }
    return $values
}

function Test-Url([string]$url) {
    try {
        Invoke-WebRequest -Uri $url -UseBasicParsing -TimeoutSec 2 | Out-Null
        return $true
    } catch {
        return $false
    }
}

# detect-delay, polling-stats: 백엔드 서버가 기록한 지표를 infra Prometheus에서 조회한다
function Invoke-PrometheusQueries([System.Collections.Specialized.OrderedDictionary]$queries, [string]$title) {
    if ($Range -notmatch '^\d+[smhd]$') {
        throw "-Range는 30m, 1h처럼 숫자와 단위(s, m, h, d)로 지정한다: $Range"
    }
    if ($At -and $At -notmatch '^\d+$') {
        throw "-At은 유닉스 초(정수)로 지정한다: $At"
    }
    $infraEnv = Read-EnvFile (Join-Path $root 'infra/.env')
    $port = if ($infraEnv['PROMETHEUS_PORT']) { $infraEnv['PROMETHEUS_PORT'] } else { '9090' }
    $endText = if ($At) { [DateTimeOffset]::FromUnixTimeSeconds([long]$At).ToLocalTime().ToString('yyyy-MM-dd HH:mm:ss') } else { '지금' }
    Write-Host "> Prometheus(localhost:$port) $title, $endText 기준 최근 $Range" -ForegroundColor DarkGray
    $timeParam = if ($At) { "&time=$At" } else { '' }
    $values = foreach ($name in $queries.Keys) {
        $url = "http://localhost:$port/api/v1/query?query=$([uri]::EscapeDataString($queries[$name]))$timeParam"
        $result = (Invoke-RestMethod -Uri $url -TimeoutSec 5).data.result
        if (-not $result) { 'NaN'; continue }
        $value = [double]$result[0].value[1]
        # 초당 요청 수만 소수 둘째 자리까지 출력하고 나머지는 정수로 반올림한다
        if ($name -like '*_rps') { [math]::Round($value, 2) } else { [math]::Round($value) }
    }
    $queries.Keys -join "`t"
    $values -join "`t"
}

if ($Script -eq 'detect-delay') {
    $metric = 'analysis_completion_detect_delay_seconds'
    # 건수·평균은 구간 끝과 시작의 누적값 차이로 계산한다. increase()는 구간 양 끝으로 늘려 추정하므로 건수가 실제보다 조금 크게 나온다.
    # p50·p95는 히스토그램 구간 안에서 보간한 값이다
    $count = "(sum(${metric}_count) - (sum(${metric}_count offset $Range) or vector(0)))"
    $sum = "(sum(${metric}_sum) - (sum(${metric}_sum offset $Range) or vector(0)))"
    $queries = [ordered]@{
        count  = $count
        avg_ms = "1000 * $sum / $count"
        p50_ms = "1000 * histogram_quantile(0.5, sum by (le) (increase(${metric}_bucket[$Range])))"
        p95_ms = "1000 * histogram_quantile(0.95, sum by (le) (increase(${metric}_bucket[$Range])))"
        max_ms = "1000 * max(max_over_time(${metric}_max[$Range]))"
    }
    Invoke-PrometheusQueries $queries $metric
    exit 0
}

if ($Script -eq 'polling-stats') {
    $uri = 'uri="/api/analysis/{requestId}/status"'
    $unitSeconds = @{ s = 1; m = 60; h = 3600; d = 86400 }
    $rangeSeconds = [int]$Range.Substring(0, $Range.Length - 1) * $unitSeconds[$Range.Substring($Range.Length - 1)]
    # p50·p95는 백엔드 서버를 percentiles-histogram을 켜고 실행해야 나온다. 끄면 NaN이다
    # 요청 수는 detect-delay와 같이 누적값 차이로 계산한다
    $count = "(sum(http_server_requests_seconds_count{$uri}) - (sum(http_server_requests_seconds_count{$uri} offset $Range) or vector(0)))"
    $non2xx = "((sum(http_server_requests_seconds_count{$uri,outcome!=`"SUCCESS`"}) or vector(0)) - (sum(http_server_requests_seconds_count{$uri,outcome!=`"SUCCESS`"} offset $Range) or vector(0)))"
    $queries = [ordered]@{
        status_count       = $count
        status_rps         = "$count / $rangeSeconds"
        status_non2xx      = $non2xx
        status_p50_ms      = "1000 * histogram_quantile(0.5, sum by (le) (increase(http_server_requests_seconds_bucket{$uri}[$Range])))"
        status_p95_ms      = "1000 * histogram_quantile(0.95, sum by (le) (increase(http_server_requests_seconds_bucket{$uri}[$Range])))"
        hikari_active_max  = "max(max_over_time(hikaricp_connections_active[$Range]))"
        hikari_pending_max = "max(max_over_time(hikaricp_connections_pending[$Range]))"
    }
    Invoke-PrometheusQueries $queries 'status API, HikariCP'
    exit 0
}

$envFile = Join-Path $root '.env'
if (-not (Test-Path $envFile)) {
    throw 'load-test/.env가 없다. .env.example을 복사해 SEED_PASSWORD를 채운다'
}
$k6Env = Read-EnvFile $envFile

# PowerShell 5.1은 Stop 상태에서 외부 명령의 stderr를 오류로 바꿔 멈추므로, 확인하는 동안만 Continue로 지정한다
$ErrorActionPreference = 'Continue'
docker version --format '{{.Server.Version}}' 2>$null | Out-Null
$dockerReady = $LASTEXITCODE -eq 0
$ErrorActionPreference = 'Stop'
if (-not $dockerReady) {
    throw 'Docker에 연결할 수 없다. Docker Desktop을 실행한 뒤 다시 시도한다'
}

# seed-stores, reset-analyses: k6가 아니라 infra MySQL 컨테이너에서 SQL을 실행한다
if ($sqlCommands.ContainsKey($Script)) {
    $sqlFile = $sqlCommands[$Script]
    $infraDir = Join-Path $root 'infra'
    $infraEnv = Read-EnvFile (Join-Path $infraDir '.env')
    if (-not $infraEnv['MYSQL_ROOT_PASSWORD'] -or -not $infraEnv['MYSQL_DATABASE']) {
        throw 'load-test/infra/.env에 MYSQL_ROOT_PASSWORD, MYSQL_DATABASE가 필요하다 (.env.example 참고)'
    }
    $prefix = if ($k6Env['ACCOUNT_PREFIX']) { $k6Env['ACCOUNT_PREFIX'] } else { 'loadtest' }
    if ($prefix -notmatch '^[a-z0-9]{1,16}$') {
        throw "ACCOUNT_PREFIX는 영문 소문자·숫자 16자 이하여야 한다: $prefix"
    }
    $sql = "SET @prefix = '$prefix';`n" + (Get-Content -Raw -Encoding UTF8 (Join-Path $root $sqlFile))
    $composeFile = Join-Path $infraDir 'docker-compose.yml'
    Write-Host "> docker compose -f $composeFile exec -T mysql mysql -uroot -p*** $($infraEnv['MYSQL_DATABASE']) < $sqlFile (prefix=$prefix)" -ForegroundColor DarkGray
    $OutputEncoding = New-Object System.Text.UTF8Encoding $false
    $ErrorActionPreference = 'Continue'
    $sql | docker compose -f $composeFile exec -T -e "MYSQL_PWD=$($infraEnv['MYSQL_ROOT_PASSWORD'])" mysql mysql -uroot --default-character-set=utf8mb4 $infraEnv['MYSQL_DATABASE']
    exit $LASTEXITCODE
}

if ($presets.ContainsKey($Script)) {
    $path = $presets[$Script].Path
    $presetVars = $presets[$Script].Vars
} else {
    $path = $Script -replace '\\', '/'
    $presetVars = @()
}
if (-not (Test-Path (Join-Path $root $path))) {
    throw "스크립트가 없다: $path (짧은 이름: $((@($presets.Keys) + @($sqlCommands.Keys) | Sort-Object) -join ', '))"
}
$isSeed = $path -like 'seed/*'

if (-not $Tag) {
    $baseName = if ($presets.ContainsKey($Script)) { $Script } else { [IO.Path]::GetFileNameWithoutExtension($path) }
    $Tag = "$baseName-$(Get-Date -Format 'MMdd-HHmm')"
}

$dockerArgs = @('run', '--rm', '-i', '--env-file', $envFile, '-v', "${root}:/load-test", '-w', '/load-test', $K6Image, 'run')
if (-not $NoPrometheus -and -not $isSeed) {
    # .env의 원격 쓰기 주소(컨테이너 기준)를 호스트 기준으로 바꿔 Prometheus가 실행 중인지 확인한다
    $rwUrl = $k6Env['K6_PROMETHEUS_RW_SERVER_URL']
    $readyUrl = if ($rwUrl) { ($rwUrl -replace 'host\.docker\.internal', 'localhost') -replace '/api/v1/write$', '/-/ready' } else { $null }
    if ($readyUrl -and (Test-Url $readyUrl)) {
        $dockerArgs += @('-o', 'experimental-prometheus-rw')
    } else {
        Write-Host "Prometheus($readyUrl)가 꺼져 있어 결과를 보내지 않는다 (load-test/infra에서 docker compose up -d)" -ForegroundColor Yellow
    }
}
$dockerArgs += @('--tag', "testid=$Tag")
if (-not $NoSummary -and -not $isSeed) {
    # results/는 커밋하지 않아 새로 받은 저장소에는 없다. 폴더가 없으면 --summary-export가 실패하므로 새로 만든다
    New-Item -ItemType Directory -Force -Path (Join-Path $root 'results/raw') | Out-Null
    $summary = "results/raw/$(Get-Date -Format 'yyyy-MM-dd-HHmmss')-$Tag.json"
    $dockerArgs += @('--summary-export', $summary)
}
# 사용자가 준 값이 프리셋 값보다 뒤에 오므로 같은 이름이면 사용자 값이 사용된다
$allVars = @($presetVars) + (($Vars -join ',') -split ',')
foreach ($pair in $allVars) {
    if (-not $pair) { continue }
    if ($pair -notmatch '^[A-Za-z_][A-Za-z0-9_]*=') {
        throw "-Vars는 KEY=VALUE 형식이다: $pair"
    }
    $dockerArgs += @('-e', $pair)
}
if ($K6Args) {
    $dockerArgs += $K6Args
}
$dockerArgs += $path

Write-Host "> docker $($dockerArgs -join ' ')" -ForegroundColor DarkGray

# k6는 경고·진행 상황을 stderr로 출력한다. PowerShell 5.1이 이를 오류로 바꿔 멈추지 않게 한다
$ErrorActionPreference = 'Continue'
& docker @dockerArgs
$code = $LASTEXITCODE

Write-Host "testid: $Tag (Grafana k6 대시보드의 testid에서 고른다)" -ForegroundColor DarkGray
if (-not $NoSummary -and -not $isSeed -and (Test-Path (Join-Path $root $summary))) {
    Write-Host "요약: load-test/$summary" -ForegroundColor DarkGray
}
# k6 종료 코드: 0 = 통과, 99 = 기준(threshold) 초과, 그 밖 = 실행 오류
if ($code -eq 99) {
    Write-Host '기준(threshold)을 넘었다' -ForegroundColor Yellow
}
exit $code
