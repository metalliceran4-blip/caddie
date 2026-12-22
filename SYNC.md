# Synchronisation entre téléphones, 100 % GitHub et automatique

Au premier lancement, `publier.bat` :
1. crée un gist secret qui contient la liste ;
2. lance `gist-token.ps1` : un code s'affiche et est copié dans le presse-papiers, la page github.com/login/device s'ouvre, tu fais Ctrl+V puis Autoriser (même geste que la connexion GitHub) ;
3. obtient ainsi un jeton limité au droit "gist" et le teste ;
4. l'enregistre avec l'identifiant du gist dans les secrets du dépôt (CADDIE_TOKEN, CADDIE_GIST) ;
5. la compilation GitHub intègre ces deux valeurs à l'APK.

Aux lancements suivants, rien n'est demandé. Le jeton n'ouvre que tes gists, jamais ton code.
Il apparaît dans GitHub > Settings > Applications sous le nom "GitHub CLI".
