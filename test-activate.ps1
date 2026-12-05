$w = New-Object -ComObject WScript.Shell
$ok = $w.AppActivate('Minecraft')
Write-Output "activated=$ok"
Get-Process java -ErrorAction SilentlyContinue | Where-Object { $_.MainWindowTitle -ne '' } | Select-Object Id,MainWindowTitle | Format-List
