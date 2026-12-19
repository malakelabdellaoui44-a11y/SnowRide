#!/bin/sh
# Compile et reconstruit snowride.jar (exécutable). Usage : ./package.sh
./build.sh && jar --create --file snowride.jar --main-class snowride.MainGraphique -C out . && echo "snowride.jar construit"
