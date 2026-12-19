# Scénario de démonstration pour la soutenance (~6 min)

**Avant** : lancer l'application, domaine « Val Boreal ». Option « Démo automatique » (~85 s) pour une vue d'ensemble, puis refaire à la main :

1. **Menu → Mode skieur (1 min).** Cliquer Village puis Aiguille. « Calculer ». Dire : *Dijkstra pondéré par la durée ; la file de priorité est un tas binaire, O((n+m) log n)*. Le tracé s'allume, le skieur le suit, remontées comprises.
2. **Incident en direct (1 min).** Choisir Bas Combe → Hameau du Haut-Vallon, calculer, puis « Choisir la voie » et cliquer une voie encore devant le skieur. Montrer la notification (conséquences calculées par le moteur) et le nouvel itinéraire. Puis fermer RM2 sous un skieur Village → Aiguille : **aucune alternative → « bloqué »** (lien avec la forte connexité).
3. **Mode pédagogique (2 min).** Algorithme Dijkstra, Village → Aiguille, « Lancer ». Basculer **Graphe** : montrer le sommet courant, les étiquettes (distances provisoires), les relaxations, les prédécesseurs, le pseudo-code surligné, puis le chemin final. Pause / pas à pas / retour arrière. Enchaîner sur **Forte connexité** (couleurs = composantes) puis **Impact d'une fermeture**.
4. **Mode gestionnaire (1 min).** Sélectionner RM1 → « Simuler la fermeture » : sommets inaccessibles en rouge sur la carte et le graphe, composantes 1 → 2, trajets types recalculés. « Annuler » (rien n'est modifié) ou « Confirmer ».
5. **Console (30 s).** Bouton « Console » : le mode d'origine tourne sur le même contrôleur ; fermer une voie ici se voit sur la carte.

## Questions probables du jury
- *Les animations sont-elles truquées ?* Non : elles rejouent une `Trace` produite par l'algorithme Java réel ; le test G05 vérifie que le chemin de la dernière étape est identique à l'itinéraire du moteur.
- *Pourquoi Dijkstra et non BFS ?* Arcs pondérés par la durée (coûts ≥ 0) ; BFS ne minimise que le nombre d'arcs.
- *Complexité ?* Dijkstra O((n+m) log n) ; BFS O(n+m) ; CFC par Desc∩Asc O(k(n+m)) ; parcours de glisse exponentiel au pire, borné par un élagage.
- *Un nouveau fichier fonctionne-t-il ?* Oui, positions et relief sont calculés automatiquement (test G04).
- *Où est le MVC ?* Modèle/algos inchangés, contrôleur partagé, deux vues (console, graphique) reliées par un observateur.
