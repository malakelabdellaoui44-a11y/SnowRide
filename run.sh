#!/bin/sh
# Usage : ./run.sh [--demo | fichier1.txt fichier2.txt ...]
java -Dfile.encoding=UTF-8 -cp out snowride.Main "$@"
