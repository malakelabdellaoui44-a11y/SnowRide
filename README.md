# SnowRide - gestion d'un domaine skiable (Java, théorie des graphes)
 
![Itinéraire sur la carte de la station](captures/2_skieur_trace.png)

Sous Linux et macOS, rendre les scripts exécutables avec `chmod +x *.sh` avant le premier lancement.

**Application graphique : `./run-gui.sh` (ou `lancer-snowride.bat` sous Windows, voir `GUIDE_WINDOWS.md`)**

Compilation : `./build.sh` (Java 11+)  |  Menu console : `./run.sh`  |  Démo multi-utilisateurs : `./run.sh --demo`  |  Tests : `./tests.sh`

- `src/snowride/model` : modèle métier (Domaine, Point, Piste, Remontee...)
- `src/snowride/algo` : algorithmes (BFS, connexité, forte connexité, Dijkstra multicritère, parcours de glisse, analyse de fermeture)
- `src/snowride/io` : lecture/écriture des fichiers de domaines
- `src/snowride/controller` : contrôleur MVC, droits par rôle, observateurs
- `src/snowride/view` : vue console et scénario de démonstration
- `src/snowride/tests` : plan de tests exécutable
- `data/` : domaines (alpin, mini, déconnecté) et fichiers invalides pour les tests
- `resultats/` : résultats de tests et sortie de la démo | `docs/` : javadoc
- `src/snowride/MainGraphique.java` : **point d'entrée graphique** | `src/snowride/gui/` : moteur de scène, rendu Java2D, écrans Swing
- `src/snowride/algo/trace/` : traces d'exécution des algorithmes (animations authentiques)
- `captures/` : captures d'écran réelles | `docs/guides/` : architecture de l'interface, scénario de soutenance
- `.idea/` : projet IntelliJ prêt à l'emploi (configuration « SnowRide graphique ») | `snowride.jar` : exécutable
