# All Our Winters

Gra o osadach, które muszą przetrwać kolejne zimy: żywy, proceduralny świat z porami roku, dyplomacją i boskimi mocami.
Java 21, jMonkeyEngine 3.8.1, Lemur 1.16. Grafika, dźwięk i muzyka powstają w kodzie, bez plików z modelami i nagraniami.

- Uruchomienie z kodu: `gradlew run`
- Wydanie na Windows: `build-release.bat`

## Aktualny patch: 10

| Patch | Commit | Co wniósł |
|---|---|---|
| 01 | `0f15f75` AOW_grafika | Świat z brył 3D zamiast sprite'ów: teren, woda, budynki, drzewa, ludzie, zwierzęta, cienie |
| 02 | `180c60c` AOW_grafika_dzwiek | Nowy silnik dźwięku i dalsza grafika |
| 03 | `d601a9d` AOW_interfejs_efekty | Interfejs, ekran tytułowy, efekty mocy, poprawka zapisu podczas pożaru |
| 04 | `7435511` AOW_przyroda_brzegi | Trawa, paprocie, trzciny, pomosty z łodziami, ścieżki w śniegu |
| 05 | `46da121` AOW_slady_dzwiek | Ślady stóp, osobna głośność muzyki, menu dźwięku na ekranie tytułowym |
| 06 | `9deb6eb` AOW_woda_mgla | Piana i kręgi na wodzie, poranna mgła, przytłumienie dźwięku w śnieżycy |
| 07 | `9052f48` (razem z 08) | Życie osady: światło z okien, kury, psy, pranie, oddech na mrozie |
| 08 | `9052f48` AOW_muzyka_pory_roku | Nowa muzyka, przegląd efektów dźwiękowych, świt i zmierzch, liście, sople, odwilż |
| 09 | `4d5c288` AOW_patch_09 | Walka i wielkie zdarzenia: iskry, kurz, strzały, pobojowisko, wypalona ziemia, kratery, burza |
| 10 | AOW_patch_10 | Praca i rzemiosło: padające drzewa, warsztaty przy pracy, zapasy przy spichlerzu, latarnie karawan |

## Patch 10: lista zmian

**Nowe pliki**
- `src/main/java/pl/aevum/render/solid/Craft.java`: padające drzewa, wióry, warsztaty, zapasy przy spichlerzu

**Zmienione pliki**
- `README.md`, `CLAUDE.md`
- `src/main/java/pl/aevum/audio/Foley.java`: odgłos krosna
- `src/main/java/pl/aevum/audio/Sfx.java`: nowy głos `LOOM`
- `src/main/java/pl/aevum/render/Hearing.java`: gwar targu zależny od liczby ludzi
- `src/main/java/pl/aevum/render/RenderAppState.java`: stan magazynu dla spichlerza (tylko odczyt)
- `src/main/java/pl/aevum/render/solid/Folk.java`: ślady kopyt zwierząt jucznych
- `src/main/java/pl/aevum/render/solid/SolidWorld.java`: podłączenie powyższych, latarnie
- `src/main/java/pl/aevum/render/solid/Workshops.java`: worki przy spichlerzu zależne od zapasu

## Jak sprawdzić, czy patch wszedł w całości

1. Rozpakuj ZIP w katalogu repo, z nadpisaniem plików.
2. `git status` powinien pokazać dokładnie pliki z listy powyżej.
3. Zrób commit o nazwie ZIP-a, np. `AOW_patch_10`, i wypchnij.
4. Na GitHubie ten plik ma pokazywać numer wgranego patcha.

Jeśli numer się nie zmienił, patch nie został wgrany.
