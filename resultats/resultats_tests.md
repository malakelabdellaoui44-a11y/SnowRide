| N° | Objectif | Résultat attendu | Résultat obtenu | Verdict |
|---|---|---|---|---|
| C01 | Charger le domaine alpin : nombre de points | 12 | 12 | OK |
| C02 | Charger le domaine alpin : nombre de voies | 25 | 25 | OK |
| C03 | Face Nord (PS13) chargée à l'état FERME | FERME | FERME | OK |
| C04 | Charger le mini domaine : points/voies | 5/6 | 5/6 | OK |
| C05 | Charger le domaine déconnecté : points/voies | 6/5 | 6/5 | OK |
| C06 | Services d'un point lus correctement (village) | [SANITAIRES, RESTAURANT, SECOURS] | [SANITAIRES, RESTAURANT, SECOURS] | OK |
| C07 | Point sans service ('-') : aucun service | [] | [] | OK |
| E01 | Voie vers un point inconnu, numéro de ligne indiqué | Exception contenant « Ligne 3 : » | DonneesInvalidesException : Ligne 3 : Point inconnu (ou déclaré après la voie) : 'zz' | OK |
| E02 | Message explicite : point inconnu | Exception contenant « Point inconnu » | DonneesInvalidesException : Ligne 3 : Point inconnu (ou déclaré après la voie) : 'zz' | OK |
| E03 | Piste montante refusée | Exception contenant « plus basse » | DonneesInvalidesException : Ligne 4 : Piste P1 : l'arrivée doit être plus basse que le départ | OK |
| E04 | Identifiant de point en double refusé | Exception contenant « en double » | DonneesInvalidesException : Ligne 3 : Identifiant de point en double : a | OK |
| E05 | Ligne avec champs manquants refusée | Exception contenant « champs attendus » | DonneesInvalidesException : Ligne 2 : POINT : 5 champs attendus, 4 trouvés | OK |
| E06 | Altitude non numérique refusée | Exception contenant « Valeur entière » | DonneesInvalidesException : Ligne 2 : Valeur entière attendue pour altitude : 'haut' | OK |
| E07 | Niveau de piste inconnu refusé | Exception contenant « Niveau de piste inconnu » | DonneesInvalidesException : Ligne 4 : Niveau de piste inconnu : 'ROSE' | OK |
| E08 | Remontée descendante refusée | Exception contenant « plus haute » | DonneesInvalidesException : Ligne 4 : Remontée R1 : l'arrivée doit être plus haute que le départ | OK |
| E09 | Fichier sans ligne DOMAINE refusé | Exception contenant « DOMAINE doit précéder » | DonneesInvalidesException : Ligne 1 : La ligne DOMAINE doit précéder les autres lignes | OK |
| E10 | Durée nulle refusée | Exception contenant « durée » | DonneesInvalidesException : Ligne 4 : Voie P1 : durée non strictement positive | OK |
| E11 | Fichier inexistant : erreur d'entrée/sortie | Exception contenant « inexistant.txt » | NoSuchFileException : data/inexistant.txt | OK |
| M01 | Voie dont départ = arrivée refusée | Exception contenant « identiques » | DonneesInvalidesException : Voie p : départ et arrivée identiques | OK |
| M02 | Identifiant de voie en double refusé | Exception contenant « Identifiant de voie en double » | DonneesInvalidesException : Identifiant de voie en double : p | OK |
| M03 | Voies parallèles (même départ/arrivée) autorisées : multigraphe | 2 | 2 | OK |
| M04 | Durée totale d'une remontée = montée + attente (RM3) | 660 | 660 | OK |
| M05 | Persistance : état modifié puis sauvegardé/rechargé (PS1 FERME, PS2 OUVERT, 25 voies) | FERME/OUVERT\|25 | FERME/OUVERT\|25 | OK |
| X01 | Descendants du village (BFS) : tout le domaine | 12 | 12 | OK |
| X02 | Ascendants/descendants de l'aiguille (graphe transposé) | 12/12 | 12/12 | OK |
| X03 | Degrés sortant/entrant du col dans le graphe filtré (RM3,RM4,PS4,PS5 / RM2,RM9,PS6,PS12) | 4/4 | 4/4 | OK |
| X04 | La voie fermée PS13 n'est pas dans le graphe (24 arcs) | 24 | 24 | OK |
| X05 | BFS : chemin de moins d'arcs a->d dans le mini domaine (1 arc) | P1 | P1 | OK |
| K01 | Domaine alpin : faiblement connexe | true | true | OK |
| K02 | Domaine alpin : fortement connexe | true | true | OK |
| K03 | Domaine alpin : 1 composante fortement connexe | 1 | 1 | OK |
| K04 | Domaine déconnecté : non faiblement connexe | false | false | OK |
| K05 | Domaine déconnecté : tailles des 3 composantes connexes | [1, 2, 3] | [1, 2, 3] | OK |
| K06 | Domaine déconnecté (téléski fermé) : 5 composantes fortement connexes | 5 | 5 | OK |
| K07 | Domaine déconnecté, téléski rouvert : 3 composantes fortement connexes | 3 | 3 | OK |
| K08 | Mini domaine : fortement connexe (le retour E->A ferme le circuit) | true | true | OK |
| D01 | Village -> Aiguille : coût minimal (480+120+420+90+360+300 = 1770 s) | 1770.0 | 1770.0 | OK |
| D02 | Village -> Aiguille : chemin attendu | RM1>RM2>RM3 | RM1>RM2>RM3 | OK |
| D03 | Aiguille -> Village : chemin le plus rapide (300+330+520 = 1150 s) | PS6>PS5>PS1 | PS6>PS5>PS1 | OK |
| D04 | Aiguille -> Village, niveau max ROUGE : coût 1670 s (PS7,8,9,10,11,3) | 1670.0 | 1670.0 | OK |
| D05 | Aiguille -> Village, niveau max BLEUE : aucune solution | aucun | aucun | OK |
| D06 | Voies parallèles col->granges : la noire (PS5) est la plus rapide | PS5 | PS5 | OK |
| D07 | Voies parallèles, niveau max BLEUE : la bleue (PS4) | PS4 | PS4 | OK |
| D08 | Exclure les télécabines : granges inaccessible depuis le village | aucun | aucun | OK |
| D09 | Départ = arrivée : chemin vide de coût 0 | 0.0/0 | 0.0/0 | OK |
| D10 | Pénalité de 1000 par remontée : 1770 + 3 x 1000 = 4770 | 4770.0 | 4770.0 | OK |
| D11 | BFS != Dijkstra : a->d par la durée choisit les 3 pistes (300 s) | P2>P3>P4/300.0 | P2>P3>P4/300.0 | OK |
| D12 | Multicritère : a->d en minimisant la distance, la piste directe (800 m) | P1/8.0 | P1/8.0 | OK |
| D13 | Poids négatif refusé | IllegalArgumentException | IllegalArgumentException | OK |
| D14 | Résultat complet : distance vers un sommet inaccessible = +infini | Infinity | Infinity | OK |
| F01 | Fermer RM2 depuis le village : 7 points inaccessibles | [aiguille, col, crete, hameau, lac, plateau, refuge] | [aiguille, col, crete, hameau, lac, plateau, refuge] | OK |
| F02 | Fermer RM2 : composantes fortement connexes 1 -> 3 | 1->3 | 1->3 | OK |
| F03 | Fermer RM2 depuis le col : 7 points accessibles mais sans retour | [combe, granges, hameau, prairie, prairie_haut, refuge, village] | [combe, granges, hameau, prairie, prairie_haut, refuge, village] | OK |
| F04 | Fermer PS1 (redondante) : aucune conséquence | true | true | OK |
| F05 | Fermer RM1 depuis le village : 9 points inaccessibles | 9 | 9 | OK |
| F06 | L'analyse ne modifie pas l'état réel du domaine | OUVERT | OUVERT | OK |
| F07 | Après fermeture réelle de RM2 : village -> aiguille impossible | aucun | aucun | OK |
| F08 | Réouverture de RM2 : l'itinéraire redevient possible | RM1>RM2>RM3 | RM1>RM2>RM3 | OK |
| F09 | Ouverture de la Face Nord : crete -> lac passe par PS13 puis PS8 | PS13>PS8 | PS13>PS8 | OK |
| G01 | 3 descentes min. avec retour au village, niveau max BLEUE : coût optimal 1520 s | 1520.0/true | 1520.0/true | OK |
| G02 | Ce parcours revient au village et compte au moins 3 descentes | village/true | village/true | OK |
| G03 | 2 descentes min. sans retour imposé : 520 s (tapis, téléski, 2 pistes vertes) | 520.0 | 520.0 | OK |
| G04 | Aucune descente possible depuis l'aiguille en niveau VERTE : aucun parcours (recherche exhaustive) | null/true | null/true | OK |
| G05 | Limite de nœuds atteinte : résultat signalé non exhaustif | false | false | OK |
| G06 | Nombre de descentes < 1 refusé | IllegalArgumentException | IllegalArgumentException | OK |
| U01 | 24 voies ouvertes au départ, 23 après fermeture de RM2 par un gestionnaire | 24/23 | 24/23 | OK |
| U02 | Un usager ne peut pas fermer une voie | Exception contenant « réservée aux gestionnaires » | AccesRefuseException : Action réservée aux gestionnaires : Borne 1 (usager) | OK |
| U03 | Voie inconnue signalée | Exception contenant « Voie inconnue » | DonneesInvalidesException : Voie inconnue : XX | OK |
| U04 | L'observateur est prévenu une seule fois d'un vrai changement (pas si l'état est inchangé) | 1 | 1 | OK |
| U05 | Temps réel : l'itinéraire d'une borne tient compte de la fermeture faite par le gestionnaire | RM1>RM2>RM3 puis aucun | RM1>RM2>RM3 puis aucun | OK |
| U06 | Point de départ inconnu signalé | Exception contenant « Point inconnu » | DonneesInvalidesException : Point inconnu : nulle_part | OK |
| U07 | Rapport de connexité refusé à un usager | Exception contenant « réservée aux gestionnaires » | AccesRefuseException : Action réservée aux gestionnaires : Borne 1 (usager) | OK |
| U08 | Plusieurs domaines : sélection et rapport du domaine déconnecté (non faiblement connexe) | false | false | OK |
| U09 | Enregistrer puis recharger : la fermeture de PS1 est conservée | FERME | FERME | OK |
| T01 | Trace Dijkstra : le coût final lu dans la trace = coût de Dijkstra non instrumenté | true | true | OK |
| T02 | Trace Dijkstra : chaque distance affichée d'un sommet définitif est la vraie distance | true | true | OK |
| T03 | Trace BFS : Desc(village) identique avec et sans trace | true | true | OK |
| T04 | Trace CFC : même nombre de composantes avec et sans trace (domaine déconnecté) | true | true | OK |
| T05 | Trace fermeture : mêmes inaccessibles que l'analyse non instrumentée (RM2) | true | true | OK |
| T06 | Trace parcours : même coût optimal (1520 s) avec trace, trace plafonnée | 1520.0 | 1520.0 | OK |
| M10 | Disposition : tous les points ont une position dans [0,1]² (3 domaines) | true | true | OK |
| M11 | Disposition : aucun chevauchement (distance minimale respectée) et résultat déterministe | true | true | OK |
| M12 | Disposition : fonctionne sur un domaine aléatoire de 60 points | true | true | OK |
| M13 | Projection : l'inverse retrouve (u, v) à partir de l'écran | true | true | OK |
| M14 | Monde : chaque piste descend (hauteur de départ ≥ arrivée) et touche ses deux points | true | true | OK |
| M15 | Monde : le relief creusé est à ±12 de la hauteur de la gare près de chaque point | true | true | OK |
| M16 | Caméra : le zoom ancré garde le point sous le curseur et la consigne est rejointe | true | true | OK |
| M17 | Environnement : nuit à 2 h, jour à midi, cycle automatique qui avance | true | true | OK |
| M18 | Voyage : le skieur parcourt tout l'itinéraire et s'arrête à l'arrivée (village -> aiguille) | TERMINE\|3 | TERMINE\|3 | OK |
| M19 | Voyage : la durée simulée totale = coût de l'itinéraire (1770 s) | 1770.0 | 1770.0 | OK |
| M20 | Incident : RM2 en panne pendant la montée -> évacuation puis blocage (aucun autre chemin) | true\|true\|BLOQUE | true\|true\|BLOQUE | OK |
| M21 | Incident : fermeture d'une voie hors trajet -> trajet inchangé | false | false | OK |
| M22 | Incident : piste fermée sous le skieur -> il finit la descente, puis nouveau trajet (mini a -> e) | true\|P2\|EN_COURS\|false | true\|P2\|EN_COURS\|false | OK |
| G01 | Rendu hors écran : la vue station est dessinée (non uniforme) sur les 3 domaines | true | true | OK |
| G02 | Rendu hors écran : la vue graphe mathématique est dessinée (non uniforme) | true | true | OK |
| G03 | Rendu : une étape d'algorithme modifie réellement l'image du graphe | true | true | OK |
| G04 | Nouveau fichier de domaine : disposition, relief et rendu générés automatiquement | true | true | OK |
| G05 | Mode pédagogique : la dernière étape de Dijkstra contient exactement l'itinéraire du moteur | true | true | OK |
| G06 | Mode skieur : calcul d'un itinéraire -> voyage créé, itinéraire affiché, aucun résultat inventé | true | true | OK |
| G07 | Incident en direct : fermer RM2 sous le skieur -> voie fermée, skieur bloqué (aucune alternative) | FERME\|BLOQUE | FERME\|BLOQUE | OK |
| G08 | Incident en direct : une alternative existe -> reroutage effectué, skieur toujours en route (mini a -> e) | true | true | OK |
| G09 | Mode gestionnaire : la simulation ne ferme pas la voie ; la confirmation la ferme ; l'impact est celui du moteur | OUVERT\|FERME\|true | OUVERT\|FERME\|true | OK |
| G10 | Démo automatique : le trajet choisi est calculé (pas codé en dur) et la démo se termine proprement | true | true | OK |
| V01 | Dijkstra = Floyd-Warshall sur 200 domaines aléatoires de 14 points (graines fixes) | 0 écart | 0 écart | OK |
| V02 | Composantes fortement connexes = classes d'équivalence de l'accessibilité (Floyd) sur 200 domaines | 0 écart | 0 écart | OK |
| P01 | Passage à l'échelle : 10000 points, 29502 voies (Dijkstra + forte connexité) en moins de 5 s | chemin trouvé, durée < 5000 ms | chemin de 199 voies, coût 7351.0, fortement connexe = true, durée = 14 ms | OK |

106 tests réussis sur 106
