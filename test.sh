#!/bin/sh
set -eu
cd "$(dirname "$0")"
classes=app/build/offline-tests
mkdir -p "$classes"
main=app/src/main/java/ru/cashback/widget
tests=app/src/test/java/ru/cashback/widget
javac -encoding UTF-8 --release 8 -d "$classes" "$main/Offer.java" "$main/Parser.java" "$main/Book.java" "$main/Batch.java" "$main/OfferDates.java" "$main/CategoryDictionary.java" "$main/SearchPosition.java" "$tests/"*.java
java -cp "$classes" ru.cashback.widget.ParserTest
java -cp "$classes" ru.cashback.widget.BookTest
java -cp "$classes" ru.cashback.widget.OrderTest
java -cp "$classes" ru.cashback.widget.OfferDatesTest
java -cp "$classes" ru.cashback.widget.CategoryDictionaryTest
java -cp "$classes" ru.cashback.widget.ImportTest
java -cp "$classes" ru.cashback.widget.OverlapTest
java -cp "$classes" ru.cashback.widget.WidgetSearchTest
