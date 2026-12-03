@echo off
powershell.exe -NoProfile -ExecutionPolicy Bypass -Command ^
  "$ws = '%~dp0'.TrimEnd('\');" ^
  "$desk = [Environment]::GetFolderPath('Desktop');" ^
  "$wsh = New-Object -ComObject WScript.Shell;" ^
  "$lnk = $wsh.CreateShortcut((Join-Path $desk 'One Piece Gear 5 Wallpaper.lnk'));" ^
  "$lnk.TargetPath = \"$PSHOME\powershell.exe\";" ^
  "$lnk.Arguments = \"-NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -STA -File `\"$ws\Start-Wallpaper.ps1`\"\";" ^
  "$lnk.WorkingDirectory = $ws;" ^
  "$lnk.IconLocation = \"$ws\OnePieceWallpaper.ico,0\";" ^
  "$lnk.WindowStyle = 7;" ^
  "$lnk.Description = 'Launch One Piece Gear 5 Live Wallpaper';" ^
  "$lnk.Save();" ^
  "Write-Host 'Desktop shortcut created: One Piece Gear 5 Wallpaper.lnk'"
pause
