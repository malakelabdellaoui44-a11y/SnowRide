# SnowRide

SnowRide permet de calculer un trajet dans une station de ski et de voir ce qui change quand une piste ou une remontée ferme. La carte et le graphe représentent le même domaine. Chaque arc correspond à une voie, avec un sens de circulation et une durée.

![Trajet du skieur sur la carte de la station](captures/2_skieur_trace.png)

## Lancer le projet

Utiliser un JDK 11 ou plus récent et garder le dossier `data/` à côté de `snowride.jar`.

- **Windows** — Double-cliquer sur `lancer-snowride.bat`. En cas de problème, consulter le [guide Windows](GUIDE_WINDOWS.md).
- **IntelliJ IDEA** — Ouvrir la racine du projet et lancer la configuration « SnowRide graphique » ou la classe `snowride.MainGraphique`.
- **Linux et macOS** — Depuis la racine du projet, exécuter les commandes suivantes.

```sh
chmod +x *.sh
./build.sh
./run-gui.sh
```

## Essayer un trajet

Dans le mode skieur, sélectionner Village puis Aiguille et cliquer sur « Calculer ». Pour suivre le calcul de Dijkstra, reprendre le même trajet dans le mode pédagogique et passer à la vue « Graphe ».

Le mode gestionnaire permet de simuler la fermeture d’une voie et de repérer les points devenus inaccessibles avant de confirmer la modification.

[Scénarios de démonstration](docs/guides/SCENARIO_SOUTENANCE.md) · [Architecture de l’interface](docs/guides/GUIDE_INTERFACE_GRAPHIQUE.md)

## Console et tests

Après compilation avec `./build.sh`, lancer `./run.sh` pour ouvrir le menu console ou `./run.sh --demo` pour suivre la démonstration multi-utilisateurs.

Le script `./tests.sh` exécute les tests et écrit le [rapport](resultats/resultats_tests.md). Les fichiers de `data/invalides/` servent à tester les erreurs de lecture.
