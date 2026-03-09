#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
CLI_BIN="$ROOT_DIR/cli/build/install/kinspector/bin/kinspector"

PROJECT_DIR="${PWD}"
CONFIG_FILE=""
BASELINE_FILE=""
WRITE_BASELINE_FILE=""
FORMATS="terminal,json,html"
OUTPUT_DIR=""
OPEN_HTML="false"

usage() {
  cat <<EOF
Run KInspector in one command.

Usage:
  ./scripts/run-kinspector.sh [project-dir] [options] [-- extra-cli-args]

Options:
  --project <path>          Project root to inspect. Defaults to the current directory.
  --config <file>           Optional JSON or YAML config file.
  --baseline <file>         Optional baseline report file for diff mode.
  --write-baseline <file>   Write the current JSON report as a baseline file.
  --formats <list>          Report formats. Defaults to terminal,json,html.
  --output-dir <dir>        Report output directory. Defaults to <project>/build/reports/kinspector.
  --open-html               Open the generated HTML report on macOS after the run.
  --help, -h                Show this help message.

Examples:
  ./scripts/run-kinspector.sh
  ./scripts/run-kinspector.sh /path/to/android-project
  ./scripts/run-kinspector.sh --project . --config kinspector.local.yaml
  ./scripts/run-kinspector.sh --project . --baseline kinspector-baseline.json --diff-only --formats terminal,html,markdown

Notes:
  - This wrapper intentionally does not use examples/kinspector.yaml by default.
  - The example config enables ownership gates and is meant for projects that already have owner mappings.
EOF
}

EXTRA_ARGS=()
POSITIONAL_PROJECT_SET="false"

while [[ $# -gt 0 ]]; do
  case "$1" in
    --project)
      PROJECT_DIR="$2"
      POSITIONAL_PROJECT_SET="true"
      shift 2
      ;;
    --config)
      CONFIG_FILE="$2"
      shift 2
      ;;
    --baseline)
      BASELINE_FILE="$2"
      shift 2
      ;;
    --write-baseline)
      WRITE_BASELINE_FILE="$2"
      shift 2
      ;;
    --formats)
      FORMATS="$2"
      shift 2
      ;;
    --output-dir)
      OUTPUT_DIR="$2"
      shift 2
      ;;
    --open-html)
      OPEN_HTML="true"
      shift
      ;;
    --help|-h)
      usage
      exit 0
      ;;
    --)
      shift
      EXTRA_ARGS+=("$@")
      break
      ;;
    -*)
      FLAG="$1"
      EXTRA_ARGS+=("$FLAG")
      shift
      case "$FLAG" in
        --sarif-category|--pr-comment-file|--pr-comment-mode|--pr-comment-max-items|--pr-comment-overflow|--pr-comment-sort|--fail-on-owner-drift-statuses)
          if [[ $# -eq 0 ]]; then
            echo "Missing value for $FLAG" >&2
            exit 1
          fi
          EXTRA_ARGS+=("$1")
          shift
          ;;
      esac
      ;;
    *)
      if [[ "$POSITIONAL_PROJECT_SET" == "false" ]]; then
        PROJECT_DIR="$1"
        POSITIONAL_PROJECT_SET="true"
      else
        EXTRA_ARGS+=("$1")
      fi
      shift
      ;;
  esac
done

PROJECT_DIR="$(cd "$PROJECT_DIR" && pwd)"
OUTPUT_DIR="${OUTPUT_DIR:-$PROJECT_DIR/build/reports/kinspector}"

CLI_ARGS=(
  --project "$PROJECT_DIR"
  --formats "$FORMATS"
  --output-dir "$OUTPUT_DIR"
)

if [[ -n "$CONFIG_FILE" ]]; then
  CLI_ARGS+=(--config "$CONFIG_FILE")
fi

if [[ -n "$BASELINE_FILE" ]]; then
  CLI_ARGS+=(--baseline "$BASELINE_FILE")
fi

if [[ -n "$WRITE_BASELINE_FILE" ]]; then
  CLI_ARGS+=(--write-baseline "$WRITE_BASELINE_FILE")
fi

if [[ ${#EXTRA_ARGS[@]} -gt 0 ]]; then
  CLI_ARGS+=("${EXTRA_ARGS[@]}")
fi

echo "==> Building KInspector CLI"
"$ROOT_DIR/gradlew" :cli:installDist >/dev/null

echo "==> Running KInspector"
echo "    project   : $PROJECT_DIR"
echo "    formats   : $FORMATS"
echo "    output    : $OUTPUT_DIR"
if [[ -n "$CONFIG_FILE" ]]; then
  echo "    config    : $CONFIG_FILE"
fi
if [[ -n "$BASELINE_FILE" ]]; then
  echo "    baseline  : $BASELINE_FILE"
fi

"$CLI_BIN" "${CLI_ARGS[@]}"

HTML_REPORT="$OUTPUT_DIR/kinspector-report.html"
if [[ "$OPEN_HTML" == "true" && -f "$HTML_REPORT" ]]; then
  echo "==> Opening HTML report"
  open "$HTML_REPORT"
fi
