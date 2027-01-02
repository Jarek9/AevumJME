# All Our Winters

Gra o osadach, które muszą przetrwać kolejne zimy: żywy, proceduralny świat z porami roku, dyplomacją i boskimi mocami.
Java 21, jMonkeyEngine 3.8.1, Lemur 1.16. Grafika, dźwięk i muzyka powstają w kodzie, bez plików z modelami i nagraniami.

- Uruchomienie z kodu: `gradlew run`
- Wydanie na Windows: `build-release.bat`

## Aktualny patch: 25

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
| 13 | `9853747` AOW_patch_13 | Ludzie i codzienność: zabawy dzieci, rozmowy, ławy, tańce na festynie, powitania karawan, kaptury, śpiew przy ogniu |
| 14 | `009cf8d` AOW_patch_14 | Szlify: zwierzęta przy tempie x2 i x4, omijanie domów, wyrównana głośność, łagodniejsze wymagania dla słabszych kart |
| 15 | `a190e12` AOW_patch_15 | Interfejs i pierwsze minuty: skala do 4K i małych ekranów, tłumaczenia z ogonkami i akcentami, język na ekranie tytułowym, podpowiedź mocy przy prośbach |
| 16 | `3cdbfaa` AOW_patch_16 | Meteoryt niszczy dopiero przy uderzeniu; nowe plansze końca gry, pełna kronika i osiągnięcia, tabela osad, komunikaty o ważnych zdarzeniach |
| 17 | `60d9b49` AOW_patch_17 | Opisy scenariuszy i warunki odblokowania, szczegóły zapisów, strzałki i podpisy oddziałów na wojnie, bezpieczniejszy zapis |
| 18 | `f525036` AOW_patch_18 | Lista braków do Pomnika, opisy mocy pod kursorem, zrzuty ekranu w stałym folderze, porządek w kodzie i tekstach |
| 19 | `92a1a68` AOW_patch_19 | Pomnik także w czasie wojny, wersja 1.1.0, poprawka ekranu tytułowego po zmianie języka |
| 20 | `905a9f7` AOW_patch_20 | Światło i obraz: złote poranki i wieczory, dłuższe cienie, miękki mrok w zakamarkach, turkusowe płycizny, lepszy kontrast |
| 21 | `ced2aea` AOW_patch_21 | Drzewa i roślinność: korony z bryłą i światłem, wyraźne gatunki, kwietne łąki, gęstsza trawa, zarośla na skraju lasu, żywe zboże |
| 22 | `d6c626f` AOW_patch_22 | Budynki i Pomnik: gładka strzecha ze snopków, drzwi i okiennice w barwie osady, jaśniejsze okna, złoty Pomnik z czterema zniczami i etapami budowy |
| 23 | `5bb6917` AOW_patch_23 | Ludzie i zwierzęta: stroje według zawodu, szarfy i chusty w barwie osady, siwi starcy, światło na krawędziach sylwetek, bogatsza wełna i sierść |
| 24 | `6ab226f` AOW_patch_24 | Niebo, pogoda i moce: smugi niskiego słońca, sina burza z błyskawicami, zawieja, gwiazdy i księżyc na wodzie, mocniejsze efekty mocy |
| 25 | AOW_patch_25 | Ruch i gesty: cieśla z piłą, siew z ręki, słoma, ziemia i trociny spod narzędzi, powitania, pogawędki, taniec przy śpiewie, pochyleni starcy z laską, jagnięta przy matkach |

## Patch 25: lista zmian

**Zmienione pliki** (nowych nie ma)
- `README.md`, `CLAUDE.md`
- `src/main/java/pl/aevum/render/solid/Folk.java`: piła i topór na budowie, siew z ręki, postawa według wieku, ładunku i pogody, laska
- `src/main/java/pl/aevum/render/solid/Craft.java`: słoma, ziemia, ziarno, trociny, spławik na wodzie
- `src/main/java/pl/aevum/render/solid/Manners.java`: powitania, podchodzenie na pogawędkę, taniec i klaskanie przy śpiewie
- `src/main/java/pl/aevum/render/solid/Herds.java`: młode trzymają się matki i biegają wokół niej
- `src/main/java/pl/aevum/render/solid/SolidWorld.java`: połączenie powyższego z pogodą i wodą
- `src/main/java/pl/aevum/render/solid/bake/Figure.java`: ręka przy machaniu nie zasłania twarzy

## Jak sprawdzić, czy patch wszedł w całości

1. Rozpakuj ZIP w katalogu repo, z nadpisaniem plików.
2. `git status` powinien pokazać dokładnie pliki z listy powyżej.
3. Zrób commit o nazwie ZIP-a, np. `AOW_patch_25`, i wypchnij.
4. Na GitHubie ten plik ma pokazywać numer wgranego patcha.

Jeśli numer się nie zmienił, patch nie został wgrany.
