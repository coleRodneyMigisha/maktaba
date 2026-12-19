#!/usr/bin/env bash
# Build maktaba with the plain JDK (no Maven, no Gradle).
#   ./build.sh          compile src/main/java into out/classes
#   ./build.sh test     compile, then compile and run the tests in src/test/java
set -euo pipefail
cd "$(dirname "$0")"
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
