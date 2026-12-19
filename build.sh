#!/bin/sh
# Compile le projet dans ./out (Java 11+)
rm -rf out && mkdir out && javac -encoding UTF-8 -d out $(find src -name '*.java')
