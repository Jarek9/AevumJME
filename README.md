# All Our Winters

Gra o osadach, które muszą przetrwać kolejne zimy: żywy, proceduralny świat z porami roku, dyplomacją i boskimi mocami.
Java 21, jMonkeyEngine 3.8.1, Lemur 1.16. Grafika, dźwięk i muzyka powstają w kodzie, bez plików z modelami i nagraniami.

- Uruchomienie z kodu: `gradlew run`
- Wydanie na Windows: `build-release.bat`

## Aktualny patch: 09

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
| 09 | AOW_patch_09 | Walka i wielkie zdarzenia: iskry, kurz, strzały, pobojowisko, wypalona ziemia, kratery, burza |

## Patch 09: lista zmian

**Nowe pliki**
- `README.md`, `CLAUDE.md`
- `src/main/java/pl/aevum/render/solid/Aftermath.java`: iskry, kurz, strzały, porzucona broń, kratery

**Zmienione pliki**
- `assets/Shaders/Terrain.frag`: wypalona ziemia i popiół
- `src/main/java/pl/aevum/audio/Soundscape.java`: grzmot opóźniony zależnie od odległości
- `src/main/java/pl/aevum/render/RenderAppState.java`: burza w czasie ulewy
- `src/main/java/pl/aevum/render/solid/Flames.java`: lecące iskry
- `src/main/java/pl/aevum/render/solid/Folk.java`: kierunek ciosu i strzału
- `src/main/java/pl/aevum/render/solid/Ground.java`: mapa spalenizny, która z czasem zarasta
- `src/main/java/pl/aevum/render/solid/Scenery.java`: mniej powalonych pni
- `src/main/java/pl/aevum/render/solid/Smoke.java`: kurz
- `src/main/java/pl/aevum/render/solid/SolidWorld.java`: podłączenie powyższych

## Jak sprawdzić, czy patch wszedł w całości

1. Rozpakuj ZIP w katalogu repo, z nadpisaniem plików.
2. `git status` powinien pokazać dokładnie pliki z listy powyżej.
3. Zrób commit o nazwie ZIP-a, np. `AOW_patch_09`, i wypchnij.
4. Na GitHubie ten plik ma pokazywać numer wgranego patcha.

Jeśli numer się nie zmienił, patch nie został wgrany.
