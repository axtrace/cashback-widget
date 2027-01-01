#!/bin/sh
set -eu
cd "$(dirname "$0")"
classes=app/build/offline-tests
mkdir -p "$classes"
main=app/src/main/java/ru/cashback/widget
tests=app/src/test/java/ru/cashback/widget
javac -encoding UTF-8 --release 8 -d "$classes" "$main/Offer.java" "$main/Parser.java" "$main/OcrMerge.java" "$main/Book.java" "$main/Batch.java" "$main/OfferDates.java" "$main/CategoryDictionary.java" "$main/LetterKeys.java" "$tests/"*.java
java -cp "$classes" ru.cashback.widget.ParserTest
java -cp "$classes" ru.cashback.widget.BookTest
java -cp "$classes" ru.cashback.widget.OrderTest
java -cp "$classes" ru.cashback.widget.OfferDatesTest
java -cp "$classes" ru.cashback.widget.CategoryDictionaryTest
java -cp "$classes" ru.cashback.widget.ImportTest
java -cp "$classes" ru.cashback.widget.OverlapTest
java -cp "$classes" ru.cashback.widget.WidgetSearchTest
java -cp "$classes" ru.cashback.widget.OcrMatchTest
java -cp "$classes" ru.cashback.widget.OcrMergeTest

# Дополнительно проверяем уже установленное приложение и тестовый APK на одном эмуляторе.
if [ "$#" -gt 0 ]; then
    if [ "$#" -ne 2 ] || [ "$1" != "--android" ]; then
        echo 'Использование: ./test.sh [--android emulator-5554]' >&2
        exit 2
    fi
    case "$2" in emulator-*) ;; *) echo 'Укажите эмулятор Android' >&2; exit 2 ;; esac
    serial=$2
    device_shell() { adb -s "$serial" shell "$@"; }
    [ "$(device_shell getprop ro.kernel.qemu)" = 1 ] || exit 2
    run_probe() {
        output=$(device_shell am instrument -w "$@" ru.cashback.widget.test/ru.cashback.widget.LocalProbe)
        printf '%s\n' "$output"
        printf '%s\n' "$output" | grep -q '^INSTRUMENTATION_CODE: -1$' || exit 1
    }
    run_probe
    printf '%s\n' "$output" | grep -q '^INSTRUMENTATION_RESULT: layouts=15/15' || exit 1
    printf '%s\n' "$output" | grep -q '^INSTRUMENTATION_RESULT: rateButton=' || exit 1
    run_probe -e mode updates
fi
