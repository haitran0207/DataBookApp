#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/../.." && pwd)"
cd "$ROOT_DIR"

FAIL=0
WARN=0

echo "=== DataBookApp Static Rule Check ==="

# 1. No hardcoded internal IP / localhost URLs or real credentials in app/src/main
HARDCODED_SECRET=$(grep -rnE "http://(localhost|127\.0\.0\.1|10\.0\.2\.2|192\.168\.)|HaiTT@123" app/src/main 2>/dev/null || true)
if [ -n "$HARDCODED_SECRET" ]; then
    echo "[FAIL][MOB-Rule #1] Hardcoded internal URL or credential in app/src/main:"
    echo "$HARDCODED_SECRET"
    FAIL=$((FAIL + 1))
else
    echo "[PASS][MOB-Rule #1] No hardcoded internal URLs or credentials in app/src/main."
fi

# 2. Forbid GlobalScope in production Kotlin sources
GLOBAL_SCOPE=$(grep -rnE "\bGlobalScope\b" app/src/main/java 2>/dev/null || true)
if [ -n "$GLOBAL_SCOPE" ]; then
    echo "[FAIL][MOB-Rule #2] GlobalScope detected in app/src/main/java (use structured CoroutineScope / viewModelScope):"
    echo "$GLOBAL_SCOPE"
    FAIL=$((FAIL + 1))
else
    echo "[PASS][MOB-Rule #2] No GlobalScope usage detected."
fi

# 3. Stateless UI rule: ui/ should not call hiltViewModel() directly
UI_VM=$(grep -rnE "hiltViewModel\(" app/src/main/java/ua/acclorite/book_story/ui 2>/dev/null || true)
if [ -n "$UI_VM" ]; then
    echo "[WARN][MOB-Rule #3] hiltViewModel() detected in ui/ layer (keep ui/ stateless):"
    echo "$UI_VM"
    WARN=$((WARN + 1))
else
    echo "[PASS][MOB-Rule #3] ui/ layer does not inject hiltViewModel() directly."
fi

# 4. Logging rule: prefer core.log helpers outside core/log/
RAW_LOG=$(grep -rnE "\bprintln\(|\bLog\.(d|i|w|e|v)\(" app/src/main/java 2>/dev/null | grep -v "/core/log/" || true)
if [ -n "$RAW_LOG" ]; then
    echo "[WARN][MOB-Rule #4] Raw println/android.util.Log detected outside core/log:"
    echo "$RAW_LOG" | head -n 10
    WARN=$((WARN + 1))
else
    echo "[PASS][MOB-Rule #4] Logging uses core.log helpers."
fi

# 5. @SpecDoc traceability check on production *Screen.kt (excluding navigator/Screen.kt) & DataEngineerApiClient.kt
MISSING_DOC=0
TARGET_FILES=$(find app/src/main/java/ua/acclorite/book_story/presentation -type f -name "*Screen.kt" ! -path "*/navigator/*" | sort)
if [ -f "app/src/main/java/ua/acclorite/book_story/data/remote/DataEngineerApiClient.kt" ]; then
    TARGET_FILES="$TARGET_FILES
app/src/main/java/ua/acclorite/book_story/data/remote/DataEngineerApiClient.kt"
fi
for f in $TARGET_FILES; do
    if ! grep -q "@SpecDoc" "$f"; then
        MISSING_DOC=$((MISSING_DOC + 1))
    fi
done
if [ "$MISSING_DOC" -eq 0 ]; then
    echo "[PASS][MOB-Rule #5] All production Screens and DataEngineerApiClient declare @SpecDoc."
else
    echo "[WARN][MOB-Rule #5] $MISSING_DOC Screen/Client file(s) missing @SpecDoc KDoc (add gradually on touched files)."
    WARN=$((WARN + 1))
fi

# 6. Room BookDatabase version vs exported schema JSON
DB_FILE="app/src/main/java/ua/acclorite/book_story/data/local/room/BookDatabase.kt"
SCHEMA_DIR="app/schemas/ua.acclorite.book_story.data.local.room.BookDatabase"
if [ -f "$DB_FILE" ]; then
    DB_VER=$(grep -oE "version\s*=\s*[0-9]+" "$DB_FILE" | head -n 1 | grep -oE "[0-9]+" || true)
    if [ -n "$DB_VER" ] && [ -f "$SCHEMA_DIR/${DB_VER}.json" ]; then
        echo "[PASS][MOB-Rule #6] Room BookDatabase v${DB_VER} has exported schema JSON."
    elif [ -n "$DB_VER" ]; then
        echo "[FAIL][MOB-Rule #6] Missing exported Room schema JSON: $SCHEMA_DIR/${DB_VER}.json"
        FAIL=$((FAIL + 1))
    fi
fi

# 7. Unit tests presence under app/src/test
if [ -d "app/src/test" ]; then
    UNIT_TEST_COUNT=$(find app/src/test -type f -name "*Test.kt" 2>/dev/null | wc -l | tr -d ' ')
else
    UNIT_TEST_COUNT=0
fi
if [ "$UNIT_TEST_COUNT" -eq 0 ]; then
    echo "[WARN][MOB-Rule #7] No *Test.kt files under app/src/test/ yet (add unit tests for new features)."
    WARN=$((WARN + 1))
else
    echo "[PASS][MOB-Rule #7] Found $UNIT_TEST_COUNT unit test file(s) under app/src/test/."
fi

echo "=== Summary: FAIL=$FAIL, WARN=$WARN ==="
if [ "$FAIL" -gt 0 ]; then
    exit 1
fi
exit 0
