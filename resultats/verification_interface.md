# Vérifications réellement exécutées (interface graphique)

- Compilation : `./build.sh` sans erreur ni avertissement ; aussi vérifiée avec `javac --release 11`.
- Plan de tests : `./tests.sh` → **106 tests réussis sur 106** (77 tests d'origine + traces T01–T06 + moteur M10–M22 + interface G01–G10). Détail : `resultats_tests.md`.
- Application lancée dans une vraie fenêtre Swing (serveur d'affichage virtuel Xvfb 1600×1000) : menu, 3 modes, incident, console intégrée, vue station/graphe, aucun exception levée.
- Démo automatique exécutée en entier : ~85 s, retour propre au menu, domaine remis dans son état d'origine.
- `snowride.jar` lancé depuis un autre dossier (données retrouvées à côté du JAR) : fenêtre ouverte, aucune erreur.
- Performance mesurée : préparation d'une station ≈ 1,3 s (une fois, en arrière-plan) ; image station 1600×900 ≈ 22 ms en rendu 100 % logiciel.
- Captures d'écran produites par ces exécutions : dossier `captures/`.
- Non vérifié ici : affichage sur Windows (lanceurs `.bat` non exécutés), sons (pas de carte son dans l'environnement de test), accélération matérielle.
