$filebeatHome = $env:FILEBEAT_HOME
if ([string]::IsNullOrWhiteSpace($filebeatHome)) {
    $filebeatHome = 'D:\software\Filebeat\filebeat-9.3.1-windows-x86_64'
}

$executable = Join-Path $filebeatHome 'filebeat.exe'
$configPath = Join-Path $PSScriptRoot 'filebeat.yml'

if (-not (Test-Path -LiteralPath $executable)) {
    throw "未找到 Filebeat。请安装与 Elasticsearch 同主版本的 Filebeat，或设置 FILEBEAT_HOME。预期路径：$executable"
}

if ([string]::IsNullOrWhiteSpace($env:ELASTICSEARCH_PASSWORD)) {
    throw '请先设置 ELASTICSEARCH_PASSWORD 环境变量，密码不会写入配置文件。'
}

Start-Process -FilePath $executable `
    -ArgumentList @('-e', '-c', $configPath, '--path.data', (Join-Path $PSScriptRoot 'filebeat-data')) `
    -WorkingDirectory $filebeatHome `
    -WindowStyle Hidden

Write-Host 'Filebeat 正在后台采集 trace.json.log。'
