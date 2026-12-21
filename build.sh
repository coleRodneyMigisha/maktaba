#!/usr/bin/env bash
# Build maktaba with the plain JDK (no Maven, no Gradle).
#   ./build.sh          compile src/main/java into out/classes
#   ./build.sh test     compile, then compile and run the tests in src/test/java
set -euo pipefail
cd "$(dirname "$0")"
# lib/ is not in git: fetch the jars from Maven Central (checked against their published SHA-1) when absent.
# On a machine with Maven the same jars come from pom.xml: mvn dependency:copy-dependencies -DoutputDirectory=lib
fetch() { # <group path>/<artifact>/<version>/<file> 
  local file="${1##*/}"
  [ -f "lib/$file" ] && return 0
  mkdir -p lib
  curl -fsSL "https://repo1.maven.org/maven2/$1" -o "lib/$file.part"
  [ "$(sha1sum "lib/$file.part" | cut -d' ' -f1)" = "$(curl -fsSL "https://repo1.maven.org/maven2/$1.sha1" | cut -c1-40)" ] \
    || { rm -f "lib/$file.part"; echo "checksum mismatch for $file" >&2; exit 1; }
  mv "lib/$file.part" "lib/$file"
}
fetch org/xerial/sqlite-jdbc/3.54.1.0/sqlite-jdbc-3.54.1.0.jar
fetch org/tomlj/tomlj/2.2.0/tomlj-2.2.0.jar
[ "${1:-}" = test ] && fetch org/junit/platform/junit-platform-console-standalone/6.1.3/junit-platform-console-standalone-6.1.3.jar
CP="lib/*"
rm -rf out/classes && mkdir -p out/classes
# -Xlint:all shows every warning; -Werror turns them into errors, so none can pile up unnoticed.
javac -Xlint:all -Werror --release 25 -d out/classes -cp "$CP" $(find src/main/java -name '*.java')
case "${1:-}" in
  test)
    rm -rf out/test && mkdir -p out/test
    javac -Xlint:all -Werror --release 25 -d out/test -cp "out/classes:$CP" $(find src/test/java -name '*.java')
    # --enable-native-access: the SQLite driver loads its C library; Java 25 asks you to allow that.
    java --enable-native-access=ALL-UNNAMED -jar lib/junit-platform-console-standalone-*.jar execute \
      --class-path "out/classes:out/test:$(ls lib/*.jar | grep -v junit | tr '\n' ':')" \
      --scan-class-path out/test --disable-banner --details=summary --details-theme=ascii "${@:2}"
    ;;
  "") ;;
  *) echo "usage: ./build.sh [test]"; exit 2 ;;
esac
