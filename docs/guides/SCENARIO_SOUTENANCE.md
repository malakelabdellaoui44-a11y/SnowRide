# Démonstration sur le domaine Val Boreal

## Suivre un itinéraire

Dans le mode skieur, sélectionner Village puis Aiguille et cliquer sur « Calculer ». Le skieur suit le trajet affiché sur la carte. Dijkstra minimise la durée totale du trajet. Un parcours en largeur donnerait le chemin avec le moins de voies, qui peut être plus lent.

## Provoquer un incident

Calculer le trajet de Bas Combe à Hameau du Haut-Vallon. Avec « Choisir la voie », fermer une voie que le skieur n’a pas encore empruntée. Le message indique si un détour est possible.

Pour observer un blocage, relancer le trajet de Village à Aiguille et fermer RM2 avant le passage du skieur. Rétablir la voie avant la suite de la démonstration.

## Examiner le calcul pas à pas

Dans le mode pédagogique, sélectionner Dijkstra, reprendre le trajet Village – Aiguille et cliquer sur « Lancer ». Dans la vue « Graphe », avancer étape par étape et suivre les distances provisoires et les prédécesseurs. À la dernière étape, comparer le chemin obtenu avec celui de la carte.

## Simuler la fermeture de RM1

Dans le mode gestionnaire, sélectionner RM1 puis « Simuler la fermeture ». Comparer les composantes fortement connexes avant et après la simulation. Les points devenus inaccessibles apparaissent en rouge. Cliquer sur « Annuler » pour garder le domaine en l’état.

## Vérifier la synchronisation

Ouvrir la console depuis la carte et fermer une voie. La vue graphique affiche la modification car les deux vues partagent le même contrôleur.
