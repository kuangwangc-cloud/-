Get-Process emulator*,qemu*,adb -ErrorAction SilentlyContinue | Stop-Process -Force
Start-Sleep 2
Remove-Item "C:\Users\LEGION\.android\avd\Medium_Phone.avd\*.lock" -Force -ErrorAction SilentlyContinue
Remove-Item "C:\Users\LEGION\.android\avd\Medium_Phone.avd\hardware-qemu.ini.lock" -Recurse -Force -ErrorAction SilentlyContinue
Write-Host "cleaned"
