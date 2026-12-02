@echo off
cd /d "%~dp0"
git add .
git commit -m "Update app"
git push origin main
echo.
echo Push complete!
pause
