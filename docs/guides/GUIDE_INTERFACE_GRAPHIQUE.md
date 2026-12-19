# Interface graphique SnowRide — architecture et technologies

Technologies : **Java 11+, Swing, Java2D**, aucune bibliothèque externe, aucune image ni son fourni : tout le décor
(relief, sapins, chalets, flocons) et les sons sont **générés par le programme** (ressources 100 % originales).
Le moteur métier (`model`, `algo`, `io`, `controller`) et le mode console sont inchangés dans leur comportement.

## MVC
- **Modèle** : `snowride.model`, `snowride.algo` (inchangés).
- **Contrôleur** : `ControleurDomaine` (partagé console + graphique), avec 5 méthodes `tracer…` qui exécutent les vrais algorithmes en mode « trace ».
- **Vues** : `snowride.view` (console) et `snowride.gui.*` (graphique). Observateur : une fermeture de voie notifie toutes les vues.

## Paquetages ajoutés
| Paquetage | Rôle | Classes principales |
|---|---|---|
| `algo.trace` | Enregistre l'exécution réelle d'un algorithme | `Trace` (enregistreur), `EtapeAlgo` (instantané immuable) |
| `gui.moteur` | Logique de la scène, **sans Swing** | `Disposition` (positions des sommets), `Terrain` (relief), `CourbeVoie`, `Monde`, `Camera`, `Environnement` (heure, météo), `Voyage` (skieur et incidents), `SkieursAmbiants` |
| `gui.rendu` | Dessin Java2D | `RenduTerrain`, `RenduStation` (vue isométrique), `RenduGraphe` (vue graphe), `RenduCiel`, `Particules`, `Sprites`, `Palette`, `EtatVue` |
| `gui.vue` | Écrans Swing | `FenetrePrincipale`, `ScenePanel`, `EcranMenu`, `BarreHaute`, `PanneauSkieur`, `PanneauGestionnaire`, `PanneauPedago`, `FenetreConsole`, `ScenarioAuto`, composants (`Bouton`, `Selecteur`, `Curseur`, `Interrupteur`, `Verre`) |

Points d'entrée : `snowride.MainGraphique` (graphique) et `snowride.Main` (console, inchangé).

## Concepts clés
- **Trace d'exécution authentique.** Chaque algorithme a une surcharge instrumentée (`Dijkstra.executer(…, Trace)`, `Exploration`, `Connexite`, `AnalyseFermeture`, `ParcoursGlisse`) qui appelle `trace.etape(titre, explication, ligne)` aux moments clés. L'écran ne fait que **rejouer** ces instantanés : sommet courant, ensembles traités/découverts, étiquettes (distances), prédécesseurs, file, chemin. Les versions d'origine (sans trace) sont conservées et testées équivalentes (tests T01–T06, G05).
- **Disposition automatique** (`Disposition`) : algorithme de forces (Fruchterman-Reingold) + force d'altitude + distance minimale, déterministe (graine = nom du domaine). Fonctionne pour n'importe quel fichier de domaine ; aucune coordonnée n'est dans les fichiers.
- **Relief** (`Terrain`) : altitudes des sommets interpolées (pondération inverse des distances) + bruit fractal ; les gares et pistes sont « creusées » dans le terrain. `RenduTerrain` pré-calcule une image (ombres portées par lancer de rayon, ombrage, forêts, chalets) mise en cache en 3 niveaux de détail.
- **Projection isométrique** (`Projection`) : (u, v, z) → écran, avec inverse pour le clic et le survol.
- **Skieur** (`Voyage`) : machine à états. Piste fermée sous le skieur → il finit la descente puis recalcule ; remontée en panne → évacuation à la gare de départ ; aucune alternative → « bloqué ».
- **Impact d'une fermeture** : `AnalyseFermeture` (Desc/Asc + composantes fortement connexes avant/après) ; l'interface y ajoute le recalcul réel de tous les plus courts chemins entre points avec/sans la voie (état restauré ensuite).
- **Fluidité** : timer 14 ms, ciel et voile mis en cache, pyramide de niveaux de zoom ; mesuré à ~22 ms par image 1600×900 en rendu purement logiciel.

## Ajouter un domaine
Déposer un fichier au même format que `data/domaine_alpin.txt` dans `data/` (ou « Charger un domaine… »). Positions, relief, décor et rendu sont calculés tout seuls (test G04).

## Correspondance avec la demande
Menu animé (logo, boutons à survol, réglages, quitter, accès console) · mode skieur (clic départ/arrivée, niveau, types de remontées, objectifs, itinéraire lumineux progressif, skieur animé, pause/vitesse/recommencer, parcours de glisse) · mode gestionnaire (tableau de bord, simulation avant confirmation, zones inaccessibles/sans retour, connexité, enregistrement) · mode pédagogique (vue station ↔ graphe, 5 algorithmes pas à pas, pseudo-code surligné, file, table des sommets, complexité, avant/arrière/vitesse) · incidents en direct · extras : jour/nuit, météo, mini-carte, sons coupables, plein écran, infobulles, démo automatique.
