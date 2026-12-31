#!/usr/bin/env bash
# Graphical startup regression against the pinned ImageJ, with an isolated profile per scenario.
set -euo pipefail
cd -- "$(dirname -- "${BASH_SOURCE[0]}")"
if (( $# < 1 || $# > 2 )); then
    echo "Uso: $0 JAR_CANDIDATO [JAR_C13.1_ORIGINAL]" >&2
    exit 2
fi
candidate=$(realpath -- "$1")
baseline=
if (( $# == 2 )); then baseline=$(realpath -- "$2"); fi
ij=$(realpath -- build-inputs/deps/ij.jar)
test_root=$(mktemp -d)
trap 'rm -rf -- "$test_root"' EXIT
mkdir -p "$test_root/classes"
javac --release 8 -Xlint:-options -encoding UTF-8 -cp "$ij" -d "$test_root/classes" tests/v088test/StartupLifecycleCheck.java

launch() {
    local state="$test_root/$1" jar="$2" mode="$3"
    mkdir -p "$state/plugins" "$state/macros" "$state/home"
    cp "$jar" "$state/plugins/$(basename -- "$jar")"
    (
        cd -- "$state"
        HOME="$state/home" timeout 40 java -Xmx512m -Djava.awt.headless=false \
            "-Duser.home=$state/home" "-Dplugins.dir=$state" -cp "$test_root/classes:$ij" \
            spermtracej.v088test.StartupLifecycleCheck "$mode"
    )
}

launch clean "$candidate" candidate-open
for ending in open closed; do
    if [[ -n "$baseline" ]]; then
        launch "history-$ending" "$baseline" "baseline-$ending"
        launch "history-$ending" "$baseline" baseline-restored
    fi
    launch "history-$ending" "$candidate" "candidate-$ending"
    launch "history-$ending" "$candidate" "candidate-$ending"
done
mkdir -p "$test_root/autorun/macros"
cat > "$test_root/autorun/macros/StartupMacros.ijm" <<'MACRO'
macro "AutoRun" {
    setForegroundColor(13,17,19);
    run("SpermTraceJ");
}
MACRO
launch autorun "$candidate" guard-autorun
