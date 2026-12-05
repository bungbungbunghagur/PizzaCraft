$w = New-Object -ComObject WScript.Shell
$w.AppActivate('Minecraft') | Out-Null
Start-Sleep -Milliseconds 400
$w.SendKeys('%{F4}')
