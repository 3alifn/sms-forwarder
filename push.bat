@echo off
cd /d "%~dp0"
git add .
git commit -m "Update app"
git push origin dev
echo.
echo Push to dev complete!
echo GitHub e giye dev -> main merge kore nin.
pause
