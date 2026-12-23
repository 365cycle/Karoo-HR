#!/bin/sh
# Runs the app's own connection, zone and drawing code against simulated straps, on a normal computer.
#   sudo apt install libandroid-json-java
set -e
cd "$(dirname "$0")"
FONT=${FONT:-$(ls src/main/assets/fonts/*.?tf | head -1)}
mkdir -p build/test
S=src/main/java/nl/cycle365/hr
CP=$(ls /usr/share/java/*android*json*.jar | head -1)
javac -nowarn -encoding UTF-8 -cp "$CP" -d build/test $(find test/fakes -name '*.java') $S/HrHub.java $S/AntStraps.java $S/KarooLink.java $S/KarooConnection.java $S/PaceSource.java $S/Pace.java $S/Source.java $S/Store.java $S/Runner.java $S/Zones.java $S/HeartRate.java $S/BoardRenderer.java
java -Djava.awt.headless=true -Dfont="$FONT" -cp "build/test:$CP" nl.cycle365.hr.Tests
