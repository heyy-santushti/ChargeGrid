#!/bin/bash
# Compile and run ChargeGrid (Linux / Mac)
cd "$(dirname "$0")"
mkdir -p out lib
javac -d out src/chargegrid/*.java && java -cp "out:lib/*" chargegrid.ChargeGridApp
