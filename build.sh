#!/usr/bin/env bash
# Build maktaba with the plain JDK (no Maven, no Gradle).
#   ./build.sh          compile src/main/java into out/classes
#   ./build.sh test     compile, then compile and run the tests in src/test/java
set -euo pipefail
cd "$(dirname "$0")"
# lib/ is not in git: fetch the jars from Maven Central when absent. Each must match the SHA-256 written here,
# so a changed or damaged jar is never used (a checksum fetched from the same server would not notice a swap).
# On a machine with Maven the same jars come from pom.xml: mvn dependency:copy-dependencies -DoutputDirectory=lib
fetch() { # <group path>/<artifact>/<version>/<file> <sha256>
  local file="${1##*/}"
  if [ ! -f "lib/$file" ]; then
    mkdir -p lib
    curl -fsSL "https://repo1.maven.org/maven2/$1" -o "lib/$file.part"
    echo "$2  lib/$file.part" | sha256sum --check --status \
      || { rm -f "lib/$file.part"; echo "checksum mismatch for $file" >&2; exit 1; }
    mv "lib/$file.part" "lib/$file"
  fi
  echo "$2  lib/$file" | sha256sum --check --status \
    || { echo "lib/$file is not the expected file: delete it and build again" >&2; exit 1; }
}
fetch org/xerial/sqlite-jdbc/3.54.1.0/sqlite-jdbc-3.54.1.0.jar \
  f8dce420a6016278497f4f0560f65602b9db858de141b541cf91a4644ebe4639
fetch org/tomlj/tomlj/2.2.0/tomlj-2.2.0.jar \
  e1fc98734f3b4285b4f87d1f1f473300c83791f2fb406feb86bca67e371896e7
if [ "${1:-}" = test ]; then
  fetch org/junit/platform/junit-platform-console-standalone/6.1.3/junit-platform-console-standalone-6.1.3.jar \
    e62b96ac475dbcde8599ea905d088f65d90778f86e259b856a49fa5c4ea256ec
fi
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
