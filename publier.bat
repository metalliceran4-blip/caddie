@echo off
setlocal enabledelayedexpansion
chcp 65001 >nul
cd /d "%~dp0"
title Caddie - publication automatique
set "PATH=%PATH%;%ProgramFiles%\Git\cmd;%ProgramFiles%\GitHub CLI"

where git >nul 2>nul
if errorlevel 1 (
  echo Installation de Git...
  winget install --id Git.Git -e --silent --accept-package-agreements --accept-source-agreements
)
where gh >nul 2>nul
if errorlevel 1 (
  echo Installation de GitHub CLI...
  winget install --id GitHub.cli -e --silent --accept-package-agreements --accept-source-agreements
)
where git >nul 2>nul || goto :noinstall
where gh >nul 2>nul || goto :noinstall

gh auth status >nul 2>nul
if errorlevel 1 (
  echo Connexion a GitHub : suis les instructions dans le navigateur.
  gh auth login --hostname github.com --git-protocol https --web
)
gh auth setup-git

git config --global user.name >nul 2>nul
if errorlevel 1 (
  for /f %%u in ('gh api user --jq .login') do (
    git config --global user.name "%%u"
    git config --global user.email "%%u@users.noreply.github.com"
  )
)

for /f "tokens=1,2 delims=. " %%a in (version.txt) do (
  set MAJ=%%a
  set MIN=%%b
)
echo.
echo Version actuelle : !MAJ!.!MIN!.x
echo   1 = meme version, seul le numero de build change
echo   2 = passer a la version mineure suivante
echo   3 = passer a la version majeure suivante
set "CH=1"
set /p CH=Ton choix [1] : 
if "!CH!"=="2" set /a MIN+=1
if "!CH!"=="3" (
  set /a MAJ+=1
  set MIN=0
)
>version.txt echo !MAJ!.!MIN!

set "MSG="
set /p MSG=Nouveautes de cette version, affichees dans l'appli : 
if "!MSG!"=="" set "MSG=Mise a jour"

if not exist ".git" (
  git init
  git branch -M main
)
git add -A
git commit -m "!MSG!"

git remote get-url origin >nul 2>nul
if errorlevel 1 (
  set "NAME=caddie"
  set /p NAME=Nom du depot GitHub a creer [caddie] : 
  gh repo create !NAME! --public --source . --remote origin --push
) else (
  git pull --rebase origin main >nul 2>nul
  git push -u origin main
)
if errorlevel 1 (
  echo Echec de l'envoi vers GitHub.
  pause
  exit /b 1
)

echo.
echo Envoi termine. Compilation en cours sur GitHub...
timeout /t 10 /nobreak >nul
for /f %%i in ('gh run list --limit 1 --json databaseId --jq ".[0].databaseId"') do set RUNID=%%i
gh run watch !RUNID! --exit-status
if errorlevel 1 (
  echo La compilation a echoue. Details : gh run view !RUNID! --log-failed
  pause
  exit /b 1
)

if not exist apk mkdir apk
gh release download --pattern "*.apk" --dir apk --clobber
for /f %%t in ('gh release view --json tagName --jq .tagName') do set TAG=%%t
echo.
echo Caddie !TAG! est en ligne. APK copie dans le dossier apk.
echo Les telephones qui ont Caddie proposeront la mise a jour au prochain lancement.
pause
exit /b 0

:noinstall
echo Installation impossible automatiquement. Ferme cette fenetre et relance publier.bat.
echo Sinon installe Git et GitHub CLI a la main : https://git-scm.com et https://cli.github.com
pause
exit /b 1
