$ErrorActionPreference = 'Stop'
$cid = '178c6fc778ccc68e1d6a'
$h = @{ Accept = 'application/json' }
$r = Invoke-RestMethod -Method Post -Uri 'https://github.com/login/device/code' -Headers $h -Body @{ client_id = $cid; scope = 'gist' }
Set-Clipboard -Value $r.user_code
Write-Host ''
Write-Host "Code a saisir sur GitHub : $($r.user_code)  (deja copie : fais Ctrl+V dans la page qui s'ouvre)"
Start-Process $r.verification_uri
$end = (Get-Date).AddSeconds([int]$r.expires_in)
$iv = [int]$r.interval
while ((Get-Date) -lt $end) {
    Start-Sleep -Seconds $iv
    $t = Invoke-RestMethod -Method Post -Uri 'https://github.com/login/oauth/access_token' -Headers $h -Body @{
        client_id = $cid; device_code = $r.device_code; grant_type = 'urn:ietf:params:oauth:grant-type:device_code' }
    if ($t.access_token) {
        Set-Content -Path $args[0] -Value $t.access_token -NoNewline -Encoding ascii
        exit 0
    }
    if ($t.error -eq 'slow_down') { $iv += 5 }
    elseif ($t.error -ne 'authorization_pending') { throw $t.error }
}
exit 1
