# Servidor de desenvolvimento SÓ para ver as telas sem o back-end.
# Serve a pasta app/ e responde /api/* com os JSON de dev/mock/.
# Uso: powershell -ExecutionPolicy Bypass -File dev\servidor.ps1   (abre em http://localhost:5173)
param([int]$Porta = 5173)

$raiz = Split-Path -Parent $PSScriptRoot
$app = Join-Path $raiz "app"
$mock = Join-Path $PSScriptRoot "mock"
$tipos = @{ ".html" = "text/html; charset=utf-8"; ".css" = "text/css; charset=utf-8"; ".js" = "text/javascript; charset=utf-8"; ".svg" = "image/svg+xml"; ".json" = "application/json; charset=utf-8"; ".png" = "image/png"; ".jpg" = "image/jpeg" }

$ouvinte = New-Object System.Net.HttpListener
$ouvinte.Prefixes.Add("http://localhost:$Porta/")
$ouvinte.Start()
Write-Host "Front em http://localhost:$Porta (dados de exemplo). Ctrl+C para parar."

function Responder($ctx, [int]$status, [byte[]]$corpo, [string]$tipo) {
  $ctx.Response.StatusCode = $status
  if ($tipo) { $ctx.Response.ContentType = $tipo }
  $ctx.Response.Headers.Add("Cache-Control", "no-store")
  if ($corpo) { $ctx.Response.OutputStream.Write($corpo, 0, $corpo.Length) }
  $ctx.Response.Close()
}

while ($ouvinte.IsListening) {
  $ctx = $ouvinte.GetContext()
  $caminho = $ctx.Request.Url.AbsolutePath
  $metodo = $ctx.Request.HttpMethod
  try {
    if ($caminho.StartsWith("/api/")) {
      $nome = $caminho.Substring(5).TrimEnd("/") -replace "/", "-"
      # Qualquer número no caminho também vale como 1 (ex.: sessoes-12-codigos -> sessoes-1-codigos).
      $generico = $nome -replace "-\d+(?=-|$)", "-1"
      if ($metodo -ne "GET") {
        $especifico = Join-Path $mock "$metodo-$nome.json"
        if (-not (Test-Path $especifico)) { $especifico = Join-Path $mock "$metodo-$generico.json" }
        if (Test-Path $especifico) { Responder $ctx 200 ([IO.File]::ReadAllBytes($especifico)) $tipos[".json"] }
        elseif ($metodo -eq "DELETE") { Responder $ctx 204 $null $null }
        else { Responder $ctx 200 ([Text.Encoding]::UTF8.GetBytes('{"mensagem":"Ok (simulado).","status":"CONFIRMADA","id":1,"nome":"Pessoa","papel":"ASSISTENTE"}')) $tipos[".json"] }
      } else {
        $arquivo = Join-Path $mock "$nome.json"
        if (-not (Test-Path $arquivo)) { $arquivo = Join-Path $mock "$generico.json" }
        if (Test-Path $arquivo) { Responder $ctx 200 ([IO.File]::ReadAllBytes($arquivo)) $tipos[".json"] }
        else { Responder $ctx 404 $null $null }
      }
      continue
    }
    if ($caminho -eq "/") { $caminho = "/index.html" }
    $arquivo = Join-Path $app ($caminho.TrimStart("/") -replace "/", "\")
    if ((Test-Path $arquivo -PathType Leaf) -and ([IO.Path]::GetFullPath($arquivo).StartsWith($app))) {
      $ext = [IO.Path]::GetExtension($arquivo).ToLower()
      Responder $ctx 200 ([IO.File]::ReadAllBytes($arquivo)) $tipos[$ext]
    } else { Responder $ctx 404 $null $null }
  } catch { try { Responder $ctx 500 $null $null } catch {} }
}
