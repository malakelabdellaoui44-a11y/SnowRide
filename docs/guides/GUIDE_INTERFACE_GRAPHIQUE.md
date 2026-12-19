# Architecture de l’interface

La classe `snowride.MainGraphique` ouvre l’application Swing. La carte est dessinée avec Java2D. La console démarre avec `snowride.Main`.

## De la carte au graphe

La console et la carte partagent un `ControleurDomaine`. Quand une voie ferme, le contrôleur prévient les vues qui l’observent. Les calculs d’itinéraires restent dans `snowride.algo`.

Le mode pédagogique utilise les étapes enregistrées dans `Trace`. Chaque objet `EtapeAlgo` conserve l’état du calcul à un instant donné. On peut ainsi revenir sur une étape sans relancer l’algorithme. Le test G05 compare le dernier chemin affiché avec celui du calcul d’itinéraire.

## Construction de la station

Les fichiers de domaine décrivent les sommets et les voies. Pour charger une autre station, reprendre le format de `data/domaine_alpin.txt` et choisir « Charger un domaine… » dans le menu.

1. `Disposition` place les sommets en tenant compte des liaisons et de l’altitude. Le nom du domaine sert de graine pour retrouver la même disposition au prochain chargement.
2. `Terrain` interpole les altitudes entre les sommets. `RenduTerrain` prépare les images du relief à plusieurs niveaux de détail.
3. `Projection` convertit les coordonnées de la station en positions à l’écran. La conversion inverse permet de sélectionner un point à la souris.

## Incidents en cours de trajet

La classe `Voyage` gère les déplacements du skieur. Si une piste ferme pendant la descente, le skieur la termine avant de recalculer son trajet. Si une remontée tombe en panne, il revient à sa gare de départ. Le skieur reste bloqué si aucun itinéraire ne permet de rejoindre sa destination.

Dans le mode gestionnaire, `AnalyseFermeture` compare l’accessibilité des points et les composantes fortement connexes avant et après la fermeture simulée.

## Repères dans le code

| Paquetage | Contenu |
|---|---|
| `algo.trace` | Étapes du calcul et données affichées en mode pédagogique |
| `gui.moteur` | Relief, caméra, météo et déplacements |
| `gui.rendu` | Dessin de la station, du graphe et des skieurs |
| `gui.vue` | Fenêtres Swing, panneaux, commandes et sons |
