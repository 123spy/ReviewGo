$elasticsearchHome = 'D:\software\Elasticsearch\elasticsearch-9.3.1'
$executable = Join-Path $elasticsearchHome 'bin\elasticsearch.bat'

if (-not (Test-Path -LiteralPath $executable)) {
    throw "未找到 Elasticsearch：$executable"
}

Start-Process -FilePath $executable -WorkingDirectory $elasticsearchHome -WindowStyle Hidden
Write-Host 'Elasticsearch 正在后台启动，默认地址：https://localhost:9200'
