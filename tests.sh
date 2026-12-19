#!/bin/sh
# Lance le plan de tests et ecrit resultats/resultats_tests.md
java -Dfile.encoding=UTF-8 -cp out snowride.tests.TestsSnowRide
