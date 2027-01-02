# All Our Winters

Gra o osadach, które muszą przetrwać kolejne zimy: żywy, proceduralny świat z porami roku, dyplomacją i boskimi mocami.
Java 21, jMonkeyEngine 3.8.1, Lemur 1.16. Grafika, dźwięk i muzyka powstają w kodzie, bez plików z modelami i nagraniami.

- Uruchomienie z kodu: `gradlew run`
- Wydanie na Windows: `build-release.bat`

## Aktualny patch: 13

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
| 10 | `3d99a42` AOW_patch_10 | Praca i rzemiosło: padające drzewa, warsztaty przy pracy, zapasy przy spichlerzu, latarnie karawan |
| 11 | `8d00dcb` AOW_patch_11 | Budowa i pola: stosy na placu budowy, wiecha, oracz, snopy, strach na wróble, kopanie złóż; koniec chóralnych okrzyków i beczenia |
| 12 | `9a461fe` AOW_patch_12 | Zwierzęta i dzicz: stada, które się pasą i kładą, wyjące wilki, lis, wiewiórka, dzięcioł, kaczki, czapla, klucze gęsi |
| 13 | AOW_patch_13 | Ludzie i codzienność: zabawy dzieci, rozmowy, ławy, tańce na festynie, powitania karawan, kaptury, śpiew przy ogniu |

## Patch 13: lista zmian

**Nowe pliki**
- `src/main/java/pl/aevum/render/solid/Manners.java`: co robią ludzie, którzy nie mają zajęcia
- `src/main/java/pl/aevum/render/solid/Children.java`: dzieci i ich zabawy

**Zmienione pliki**
- `README.md`, `CLAUDE.md`
- `src/main/java/pl/aevum/AevumApp.java`: dożynki uruchamiają tańce, nazwa pod kursorem trafia w człowieka na ławie
- `src/main/java/pl/aevum/audio/Foley.java`: śmiech dziecka i śpiew
- `src/main/java/pl/aevum/audio/Sfx.java`: głosy `LAUGH` i `SONG`
- `src/main/java/pl/aevum/render/RenderAppState.java`: festyny, kolejność rysowania
- `src/main/java/pl/aevum/render/solid/Folk.java`: gesty według `Manners`, kaptury, dzieci
- `src/main/java/pl/aevum/render/solid/SolidWorld.java`: podłączenie powyższych
- `src/main/java/pl/aevum/render/solid/Yard.java`: ławy przy domach
- `src/main/java/pl/aevum/render/solid/bake/Figure.java`: kaptur i siedzenie na ławie

## Jak sprawdzić, czy patch wszedł w całości

1. Rozpakuj ZIP w katalogu repo, z nadpisaniem plików.
2. `git status` powinien pokazać dokładnie pliki z listy powyżej.
3. Zrób commit o nazwie ZIP-a, np. `AOW_patch_13`, i wypchnij.
4. Na GitHubie ten plik ma pokazywać numer wgranego patcha.

Jeśli numer się nie zmienił, patch nie został wgrany.
