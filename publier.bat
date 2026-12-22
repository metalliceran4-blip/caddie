@echo off
setlocal enabledelayedexpansion
chcp 65001 >nul
cd /d "%~dp0"
title Caddie - publication automatique
set "LOG=%~dp0journal.log"
set "PATH=%PATH%;%ProgramFiles%\Git\cmd;%ProgramFiles%\GitHub CLI"
call :log "===== Demarrage ====="

where git >nul 2>nul || (call :log "Installation de Git" & winget install --id Git.Git -e --silent --accept-package-agreements --accept-source-agreements >> "%LOG%" 2>&1)
where gh >nul 2>nul || (call :log "Installation de GitHub CLI" & winget install --id GitHub.cli -e --silent --accept-package-agreements --accept-source-agreements >> "%LOG%" 2>&1)
where git >nul 2>nul || call :fail "Git introuvable. Installe-le depuis https://git-scm.com puis relance."
where gh >nul 2>nul || call :fail "GitHub CLI introuvable. Installe-le depuis https://cli.github.com puis relance."
call :log "Git et GitHub CLI disponibles"

gh auth status >nul 2>nul || (call :log "Connexion a GitHub dans le navigateur" & gh auth login --hostname github.com --git-protocol https --web --scopes "repo,workflow,read:org")
gh auth status 2>&1 | findstr /c:"workflow" >nul || (call :log "Ajout de l'autorisation workflow" & gh auth refresh -h github.com -s workflow)
gh auth setup-git >> "%LOG%" 2>&1
for /f %%u in ('gh api user --jq .login') do set LOGIN=%%u
if "!LOGIN!"=="" call :fail "Connexion GitHub impossible."
call :log "Compte GitHub : !LOGIN!"
git config --global user.name >nul 2>nul || git config --global user.name "!LOGIN!"
git config --global user.email >nul 2>nul || git config --global user.email "!LOGIN!@users.noreply.github.com"

for /f "tokens=1,2 delims=. " %%a in (version.txt) do (
  set MAJ=%%a
  set MIN=%%b
)
if /i "%~1"=="minor" set /a MIN+=1
if /i "%~1"=="major" (
  set /a MAJ+=1
  set MIN=0
)
>version.txt echo !MAJ!.!MIN!
if exist ".git\rebase-merge" git rebase --abort >> "%LOG%" 2>&1
if exist ".git\rebase-apply" git rebase --abort >> "%LOG%" 2>&1
call :log "Version de base : !MAJ!.!MIN!"

gh repo view !LOGIN!/caddie >nul 2>nul || gh repo create caddie --public >> "%LOG%" 2>&1
call :gistsetup

if not exist ".git" (
  git init >> "%LOG%" 2>&1
  git branch -M main >> "%LOG%" 2>&1
)
git add -A >> "%LOG%" 2>&1
for /f "delims=" %%d in ('powershell -nologo -command "Get-Date -Format 'dd/MM/yyyy HH:mm'"') do set DATUM=%%d
(echo Caddie !MAJ!.!MIN! - mise a jour du !DATUM! & echo. & git diff --cached --name-status) > "%TEMP%\caddie_msg.txt"
git diff --cached --quiet
set NOCHANGE=!errorlevel!
if "!NOCHANGE!"=="1" (
  git commit -q -F "%TEMP%\caddie_msg.txt" >> "%LOG%" 2>&1
  call :log "Commit cree"
) else (
  call :log "Aucun changement de fichier"
)
type "%TEMP%\caddie_msg.txt" >> "%LOG%"
del "%TEMP%\caddie_msg.txt" >nul 2>nul

git remote get-url origin >nul 2>nul
if errorlevel 1 (
  call :log "Creation du depot caddie"
  gh repo create caddie --public --source . --remote origin --push >> "%LOG%" 2>&1
  if errorlevel 1 (
    call :log "Depot existant : connexion au depot"
    git remote add origin https://github.com/!LOGIN!/caddie.git
    git pull --no-rebase --allow-unrelated-histories -X ours --no-edit origin main >> "%LOG%" 2>&1
    git push -u origin main >> "%LOG%" 2>&1
  )
) else (
  git pull --no-rebase --allow-unrelated-histories -X ours --no-edit origin main >> "%LOG%" 2>&1
  git push -u origin main >> "%LOG%" 2>&1
)
if errorlevel 1 call :fail "Echec de l'envoi vers GitHub. Voir journal.log."
call :log "Envoi vers GitHub termine"

if "!NOCHANGE!"=="0" gh workflow run build.yml >> "%LOG%" 2>&1
call :log "Attente du demarrage de la compilation"
timeout /t 15 /nobreak >nul
set RUNID=
for /f %%i in ('gh run list --limit 1 --json databaseId --jq ".[0].databaseId"') do set RUNID=%%i
if "!RUNID!"=="" call :fail "Aucune compilation trouvee. Verifie l'onglet Actions du depot."
call :log "Compilation GitHub numero !RUNID! en cours"
gh run watch !RUNID! --exit-status >> "%LOG%" 2>&1
if errorlevel 1 (
  gh run view !RUNID! --log-failed >> "%LOG%" 2>&1
  call :fail "La compilation a echoue. Details dans journal.log."
)
call :log "Compilation reussie"

if not exist apk mkdir apk
gh release download --pattern "*.apk" --dir apk --clobber >> "%LOG%" 2>&1
for /f %%t in ('gh release view --json tagName --jq .tagName') do set TAG=%%t
set "APKURL="
for /f "delims=" %%u in ('gh release view --json assets --jq ".assets[0].url"') do set "APKURL=%%u"
if "!APKURL!"=="" set "APKURL=https://github.com/!LOGIN!/caddie/releases/latest"
call :log "Lien de telechargement : !APKURL!"
set "QRURL=!APKURL!"
set "QRFILE=caddie-qr-!TAG!.png"
powershell -nologo -command "Invoke-WebRequest -UseBasicParsing -Uri ('https://api.qrserver.com/v1/create-qr-code/?size=500x500&margin=12&data=' + [uri]::EscapeDataString($env:QRURL)) -OutFile $env:QRFILE" >> "%LOG%" 2>&1
if exist "!QRFILE!" (
  call :log "QR code enregistre a la racine : !QRFILE!"
  start "" "!QRFILE!"
) else (
  call :log "QR code non genere, voir journal.log"
)
call :log "RESULTAT : Caddie !TAG! en ligne, APK dans le dossier apk"
call :log "===== Fin ====="
pause
exit /b 0

:gistsetup
gh secret list -R !LOGIN!/caddie 2>nul | findstr "CADDIE_TOKEN" >nul && exit /b 0
call :log "Configuration de la synchronisation GitHub, une seule fois"
>"%TEMP%\caddie.json" echo {"items":{}}
set "GISTURL="
for /f "delims=" %%u in ('gh gist create "%TEMP%\caddie.json" --desc "Caddie - liste de courses"') do set "GISTURL=%%u"
if "!GISTURL!"=="" (
  call :log "Creation du gist impossible. Synchronisation ignoree."
  exit /b 0
)
for /f %%i in ('powershell -nologo -command "('!GISTURL!' -split '/')[-1]"') do set GISTID=%%i
set "TOKFILE=%TEMP%\caddie_tok.txt"
del "!TOKFILE!" >nul 2>nul
powershell -nologo -ExecutionPolicy Bypass -File "%~dp0gist-token.ps1" "!TOKFILE!"
set "TOK="
if exist "!TOKFILE!" set /p TOK=<"!TOKFILE!"
del "!TOKFILE!" >nul 2>nul
if "!TOK!"=="" (
  call :log "Autorisation GitHub non terminee. Synchronisation ignoree."
  exit /b 0
)
for /f %%c in ('curl -s -o nul -w "%%{http_code}" -H "Authorization: Bearer !TOK!" https://api.github.com/gists/!GISTID!') do set HTTP=%%c
if not "!HTTP!"=="200" (
  call :log "Jeton refuse par GitHub, code !HTTP!. Synchronisation ignoree."
  exit /b 0
)
gh secret set CADDIE_TOKEN --body "!TOK!" -R !LOGIN!/caddie >> "%LOG%" 2>&1
gh secret set CADDIE_GIST --body "!GISTID!" -R !LOGIN!/caddie >> "%LOG%" 2>&1
call :log "Synchronisation configuree : jeton et gist enregistres dans les secrets GitHub"
exit /b 0

:log
echo %~1
echo [%date% %time%] %~1>>"%LOG%"
exit /b 0

:fail
call :log "ERREUR : %~1"
pause
exit 1
