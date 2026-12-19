#!/bin/sh
# Lance l'application graphique (compile si besoin). Usage : ./run-gui.sh [dossier-de-donnees]
[ -d out ] || ./build.sh
java -Dfile.encoding=UTF-8 -Xmx1g -cp out snowride.MainGraphique "$@"
