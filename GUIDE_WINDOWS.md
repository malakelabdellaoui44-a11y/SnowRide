# SnowRide — guide de lancement (Windows)

## Option 1 : double-clic (le plus simple)
1. Installer un **JDK 11 ou plus** (ex. https://adoptium.net, Temurin 17 ou 21). Cocher « Add to PATH ».
2. Dézipper le projet, **garder le dossier `data` à côté de `snowride.jar`**.
3. Double-cliquer sur **`lancer-snowride.bat`** : le menu animé s'ouvre.
   - Si rien ne s'affiche : `lancer-snowride-debug.bat` montre les erreurs dans une console.
   - `lancer-console.bat` lance le **mode console d'origine**.
   - `compiler.bat` recompile et reconstruit `snowride.jar`.

## Option 2 : IntelliJ IDEA
1. *File > Open* → choisir le dossier du projet (la configuration `.idea` est fournie).
2. Si IntelliJ signale « Project SDK is not defined » : *File > Project Structure > Project > SDK* → choisir votre JDK (11+).
3. En haut à droite, choisir la configuration **« SnowRide graphique »** puis ▶ (point d'entrée : `snowride.MainGraphique`).
   Autres configurations : « SnowRide console » (`snowride.Main`), « SnowRide demo console » (`--demo`), « SnowRide tests ».
   Le répertoire de travail est la racine du projet, donc `data/` est trouvé automatiquement.

## Utilisation
| Action | Comment |
|---|---|
| Menu | 4 boutons : Mode skieur, Mode gestionnaire, Visualisation des algorithmes, Démo automatique |
| Caméra | molette = zoom sous le curseur ; glisser = déplacer ; mini-carte cliquable ; « Recentrer » |
| Vue | boutons **Station / Graphe** en haut : bascule vers le graphe orienté pondéré |
| Espace | pause / reprise (skieur ou animation d'algorithme) |
| F11 | plein écran |
| Échap | arrête la démo, quitte le plein écran, ou revient au menu |
| Console | bouton « Console » (même contrôleur : une fermeture faite en console se voit sur la carte) |
| Nouveau domaine | menu > « Charger un domaine… » : toute station valide est automatiquement mise en scène |

## Dépannage
- *Java introuvable* : réinstaller le JDK en cochant l'ajout au PATH, rouvrir la fenêtre.
- *Accents bizarres en console* : utiliser les `.bat` fournis (ils passent la page de code en UTF-8).
- *Animation saccadée* : fermer les autres applications ; l'application dessine en logiciel (Java2D) et ne demande aucun GPU.
