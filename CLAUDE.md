# CLAUDE.md: kontekst dla kolejnych sesji

Przeczytaj ten plik i `README.md` przed pracą. Stan: **patch 28**.

## Zasady współpracy

- Rozmowa po polsku, krótko i konkretnie. Kod i komentarze w ASCII: w `render/solid`, `audio` i `ui` po angielsku, w starszych klasach po polsku bez znaków diakrytycznych.
- **Od patcha 20 najważniejsza jest grafika** (życzenie Jarka z 2.01.2027): jakość obrazu i atrakcyjność wyglądu.
- **Nie zmieniać mechanik gry.** Pakiety `sim`, `npc` i `world` ruszać tylko przy zgłoszonym błędzie. Grafika i dźwięk odczytują stan symulacji i niczego w nim nie zmieniają.
- Claude ma tylko odczyt repo: nie commituje i nie wypycha. Oddaje ZIP w układzie katalogów repo, Jarek rozpakowuje i wypycha.
- Numerowane są **tylko patche**: `AOW_patch_NN.zip`, commit o tej samej nazwie. `README.md` i `CLAUDE.md` nie mają numerów w nazwach.
- Każdy patch zawiera zaktualizowane `README.md` (numer, tabela, lista plików) i `CLAUDE.md` (stan, plan).
- Na początku iteracji: `git fetch`, sprawdzić ostatni commit i numer w `README.md`. Jeśli poprzedni patch nie trafił na gita, kolejny ma zawierać także jego zmiany.
- Na końcu odpowiedzi napisać, co będzie w następnej iteracji.
- Gra jest wydana na Steam: żadnych ryzykownych zmian w zapisie gry i konfiguracji.

## Budowa

| Miejsce | Co robi |
|---|---|
| `AevumApp`, `TitleScreen` | Start, wejście, panele, ekran tytułowy |
| `sim`, `npc`, `world` | Symulacja, mieszkańcy, mapa 384x384 |
| `render/RenderAppState` | Most między symulacją a obrazem: pora dnia, pogoda, zdarzenia, nakładki |
| `render/solid/SolidWorld` | Fasada świata brył: `begin(sky)` ... `end()` w każdej klatce |
| `render/Hearing` | Co słychać z miejsca, na które się patrzy |
| `audio` | `Soundscape` (fasada), `Music` + `Ensemble` (kompozycja i instrumenty), `Foley` + `Sfx` (efekty), `Ambience` (tła), `Score` + `Soundtrack` (co gra i kiedy) |
| `ui` | `Skin`, `Type`, `Relief`, `TitleBanner` |
| `assets/Shaders`, `assets/MatDefs` | Shadery |

Klasy w `render/solid`: `Ground` (teren i mapa zużycia), `Crowd` (instancje siatek), `Carpentry` (budowanie siatek), `Village`/`Joinery`/`Workshops` (budynki), `Folk`/`Bodies`/`Gait` (ludzie i zwierzęta), `Woods`/`Nature`/`Fields` (rośliny), `Scenery`/`Shoreline` (trawa, brzegi, pomosty), `Yard` (kury, psy, pranie), `Aftermath` (ślady walki i kratery), `Craft` (praca: drzewa, warsztaty, zapasy), `Works` (place budowy, pola, złoża), `Herds` (zachowanie zwierząt), `Wilds` (drobna dzicz), `Manners` (gesty ludzi bez zajęcia), `Children` (dzieci), `Footprints`, `Ripples`, `Haze`, `Smoke`, `Flames`, `Glow`, `Wonders` (moce), `Precipitation`, `Reflections`, `Sunlight`, `Quality`.

## Ustalenia techniczne

- Kafel = 1 jednostka, poziom wody = wysokość 0. Patrzy się z (-x, +y, -z): w prawo na ekranie to mniej x i więcej z; przód budynku jest po stronie -z.
- `sky.view` to połowa wysokości kadru w kaflach, `sky.year` 0 wiosna .. 4, `sky.lived` = 0 na pauzie, `sky.seconds` płynie zawsze. Rok trwa 240 s.
- `Hash.of` zwraca 0.01..0.99: progi poza tym zakresem nigdy nie zadziałają.
- WearMap: r ścieżka, g bruk, b zaspa, a spalenizna (`Ground.scorch`, zarasta w 170 s).
- Shadery liczą w świetle liniowym, a na końcu stosują `encode()`. Okno nie ma korekcji gamma.
- Przycisk Lemura gubi czcionkę: używać `Type.button` albo `Type.set`.
- Muzyka: metrum 3/4, e-moll i G-dur (te same nuty), 32 takty przy 72 uderzeniach. Wszystkie warstwy krajobrazu mają tę samą długość i tempo, bo grają równolegle.
- Muzyka nie może przypominać Crown and Blade (drugi projekt Jarka, źródło części kodu grafiki).
- Nowe dekoracje trzymać poza zapisem gry i czyścić przy zmianie świata (`lay`).
- Wydanie działa z `-Xmx2G`.
- W symulacji ścięcie drzewa, kopanie, kucie, mielenie, pieczenie i szycie trwają jedną klatkę. `Craft` rozciąga je w czasie tylko w obrazie i dźwięku.
- Kilka osad potrafi w tej samej chwili zgłosić to samo zdarzenie (awans epoki, festyn). `Soundscape.stinger` gra je raz na 2,5 s, a `Sfx.apart` pilnuje odstępu między takimi samymi odgłosami. Nowy długi lub wielogłosowy dźwięk trzeba tam dopisać.
- Skargę "owce beczą chórem" z patcha 11 wywoływał najpewniej `CHEER`: 26 dźwięcznych głosów na "e", zagrany pięć razy w 7 ms. Okrzyk tłumu ma być szumem bez wyraźnej wysokości.
- `Carpentry.beam(x,y,z, a,b,t)`: połowa szerokości, długości i grubości. Materiał Timber rysuje obie strony ścian, więc kolejność wektorów nie ma znaczenia.
- Budynek stoi niżej niż najwyższy grunt pod nim: to, co leży przed nim, stawiać osobno na `land.heightAt`.
- W symulacji zwierzę nigdy nie stoi, tylko krąży. `Herds` pokazuje je w miejscu postoju, zwykle do 3 kafli (nocą do 5) od prawdziwej pozycji. Przy wilku lub myśliwym obraz dogania symulację. Do dźwięku i kursora używać `solid.shown(zwierzę)`, nie `a.x`, `a.y`.
- Wilk w symulacji biegnie prosto na ofiarę z prędkością 4,6 kafla/s, więc skradania nie da się pokazać bez zmiany mechaniki.
- `land.heightAt` nad wodą zwraca 0, nigdy mniej: wodę poznaje się po wartości poniżej 0,004.
- W dojrzałej osadzie symulacja nie ma dzieci. Te z `Children` są ozdobą jak kury z `Yard`: nie liczą się do populacji i nikt ich nie karmi.
- `Manners` zmienia pozę tylko tym, którzy stoją i mają zadanie NONE, WANDER, SOCIALIZE, RELAX albo WARM. Na ławę odchodzą do 3,4 kafla: do kursora używać `solid.shown(npc)`.
- `Figure` ma gotowe animacje, których gra jeszcze nie używa (GLIDE, LEAN, PIPING, HONE, MEND, SAW). Nowe pozycje w `Anim` i `Item` dopisywać na końcu. `Item` może mieć najwyżej 16 wartości.
- Śnieg leży tylko na tym, co trafia do `still` i `swaying`. Tłum `alive` (ludzie, zwierzęta, wnętrze `Yard`) śniegu nie ma.
- `sky.lived` to sekundy obrazu, a `sky.rate` tempo symulacji (x1, x2, x4). To, co ma nadążać za symulacją, mnoży czas przez `rate`. Przy x4 bez tego zwierzęta skakały o 11 kafli.
- Głośność efektów: `Sfx.gain` mnoży wartość z `made` przez poprawkę z pomiaru. Dźwięki słyszane cały dzień mają być cichsze niż wieści.
- Jarek ma Radeona 16 GB i stałe 60 klatek (gra ma limit 60). Dla słabszych kart `AevumApp.keepUp` obniża jakość o stopień po 20 s poniżej 27 klatek, o ile gracz sam jej nie wybrał.
- Zrzuty testowe od patcha 20 są na jakości HIGH z `-Dshadows.size=2048`, więc widać cienie. Po zmianach światła sprawdzić też LOW.
- Jarek potrafi wgrać patch bez `README.md` i `CLAUDE.md`: porównywać kod, nie sam numer.
- Klasy zapisywane do pliku mają `serialVersionUID = 1L`; nowe pola w nich muszą mieć bezpieczną wartość po wczytaniu starego zapisu.
- Dojrzała osada (55 osób) ma około 300 jedzenia, 65-100 drewna i 50-80 kamienia: do tego dobrane są progi stosów przy spichlerzu.
- Interfejs liczy się w jednostkach ekranu 1080p, a `guiNode` jest skalowany przez `Scale.now()` (automat: 0,65 do 1 na małych ekranach, potem co 0,25). Szerokość i wysokość brać z `uiW()` i `uiH()`, kursor dzielić przez skalę. Wyjątek: `pickGround` chce surowych pikseli.
- Zmiana języka lub skali przechodzi przez `setLanguage`, które buduje panele od nowa. Nowy panel dopisać tam.
- Tłumaczenia to pliki ASCII z `\uXXXX`. Apostrof zawsze `\u2019`, bo zwykły znika w tekstach z `{0}`. Znaki spoza Latin Extended-A dopisać do `Type.MARKS`.
- `insp.struct` dzieli się po spacjach na 14 nazw; spację w nazwie zapisać jako `_`.
- Numery `{n}` w tłumaczeniu muszą być te same co w `messages.properties`. W pięciu językach były przesunięte.
- Panel osady i pomoc stoją przy lewej krawędzi, więc jedno zamyka drugie. Sekcja trybu Boga odsuwa się w prawo od panelu osady.
- Meteoryt: `RenderAppState.meteorAt(x, z, r, skutek)` leci 1,25 s i dopiero przy uderzeniu wykonuje skutek w symulacji. Moc, której obraz trwa przed skutkiem, robić tak samo.
- `Simulation.terrainDirty` nikt nie czyta: po zmianie biomów spoza pędzla ustawić `terrainDirty` w `AevumApp`.
- `setBiome` ustawia też wysokość, więc krater i pędzle dawały pionowe ściany. `computeHeights` osuwa zbocza do 0,95 na kafel. Przyroda ma najwyżej 0,85.
- `pollEventsForToasts` musi być przed `pollEventsForSound`, które odhacza zdarzenia. Odwrotna kolejność sprawiała, że komunikaty o osiągnięciach i badaniach nigdy się nie pokazały.
- Symulacja pamięta 30 zdarzeń. Dłuższa kronika (400) to `AevumApp.annals`, zapisywana w karteczce obok zapisu. Zdarzenia częste i drobne są w `minor` i nie wchodzą do HUD.
- Po "Graj dalej" `playOn` wyłącza sprawdzanie zwycięstwa. `bannerShown` zatrzymuje też autozapis, więc nie nadaje się do tego.
- Próba 330 lat gry bez obrazu: krok symulacji 0,2-0,4 ms, najgorszy 6 ms, pamięć stała, 160-400 ludzi.
- Zapis: `AevumApp.saveTo` pisze do `.new` i przenosi na miejsce. `SaveNote` (`save_1.dat.info`) to dodatek: bez niego albo przy innym rozmiarze pliku gra wczytuje się normalnie, tylko bez szczegółów.
- Zdarzenie na tekst zamieniać przez `told(sim, e)`: plaga od gracza nie ma osady i dawała "?".
- Cel oddziału liczy `RenderAppState.foeOf` tą samą zasadą co `updateWarband`. Zmiana jednego wymaga zmiany drugiego. Strzałki chowa klawisz K razem z liniami dyplomacji.
- Warunki Pomnika w HUD (`MONUMENT_*` w `AevumApp`) są przepisane z `Tribe.generateJobs` i `Npc`: 14 kamieni, 4 złota, wiedza 50%. Warunek pokoju usunięty w patchu 19 za zgodą Jarka.
- Próby botem po tej zmianie (40 dni, 20 światów): bez gracza 0 wygranych, z kamieniem, złotem i błogosławieństwem 7, z dodatkowym niszczeniem wrogów 5. Wyścig do Pomnika z pomocą: 7 na 13.
- Wydajność (400 ludzi, 14 osad, 305 budynków, procesor Claude): przygotowanie klatki 3-7 ms, krok symulacji poniżej 1 ms. Przebudowa terenu po pędzlu 160-200 ms.
- Numer wersji jest tylko w `build-release.bat` (`VER`). Gra czyta go z `jpackage.app-version`.
- Scenariusze na przetrwanie kończyły się w próbach zwycięstwem bez udziału gracza (3 światy na scenariusz).
- Zrzuty ekranu (PrtScr) trafiają do `dataDir()`, numerowane zegarem.
- Światło: `SolidWorld.tones` liczy barwę słońca (`SunTone`) i nieba (`SkyTone`) z pory dnia i roku. Shadery mnożą nimi osobno część w słońcu i w cieniu, a `Tint`/`Color` nadal mnoży wszystko.
- `Hollows`: widok z góry (technika Cast, bez terenu) i 14 próbek na piksel. Wyłączone na LOW i przy oddaleniu powyżej 75.
- Końcowy obraz ustawia `grade` w `Clouds.glsllib`, wspólny dla terenu i brył. Odejmowanie czerni (0,018) jest potrzebne, bez niego noce szarzeją.
- Śnieg bierze z barwy słońca mniej niż reszta gruntu, inaczej robi się beżowy.
- Korony: `Woods.crown` liczy normalną liścia z całej korony, nie z samego liścia. Duże różnice jasności między liśćmi robią z drzewa konfetti, więc trzymać je małe.
- Odcień rośliny idzie przez `livery` w `Crowd.add(..., tall, r, g, b)` i działa tylko w materiale `SWAY` na liście, igły i masę korony (rodzaje 9, 10, 15).
- `Scenery.tile`: ostatnia liczba to próg gęstości. Powyżej 1 roślina pojawia się dopiero z bliska (`keep` do 2,3). Koszt `grow` 0,3-1,4 ms.
- Kwiaty i krzewy z `Scenery` to ozdoba. Zbierane przez ludzi są `Flora`; krzewy ozdobne to leszczyna i żarnowiec, a owocowe głóg i róża, żeby się nie myliły.
- Pochylenie wzdłuż stoku: oś obrotu `(-sz, 0, sx)`. Odwrotny znak zanurza zagon w ziemi.
- Budynki: `livery.rgb` to barwa osady, a `livery.a` wiek domu (0,2-1; 0 znaczy brak). Zużycie -1 (`Carpentry.paint`) oznacza farbę, słoma ze zużyciem 0,3 to dach i starzeje się.
- `Carpentry.gild` robi z brył metal (rodzaj 43, połysk w `grain.w`).
- Pomnik: `Market.monument(c, x, z, stage)` ma cztery etapy i ruinę, powiększony 1,28 raza w `Village.build`. Ten sam mnożnik jest przy ogniu w `SolidWorld.building`.
- Dokładne bryły domów powstają po dwie na klatkę, więc zrzuty budynków robić z `-Dsettle` co najmniej 6.
- Ludzie: `Folk.dress` dobiera strój z `Npc.role`, a `item` to tylko to, co ktoś trzyma. W kluczu bryły strój siedzi powyżej `Bodies.DRESS` (256), z bitami `OLD` i `SMITH`.
- Kto nie kuje (`FORGE_ARM`), trzyma przy młotku klin, a nie rozżarzone żelazo.
- Barwa osady na ubraniu: `Mat.clan`, w bryle zużycie -0,3 (`Clay.mesh` obcina wartości do -1..1), w shaderze odcień z `glow` powyżej 2.
- Materiał postaci to `Crowd.living` (define `ALIVE`): światło na krawędzi i ciemniejsze stopy.
- Dorosły ma co najmniej 45-60 jednostek wieku, a życie trwa 6000-7200. Siwieje po 66% życia.
- Smugi słońca: `SolidWorld.beams`, widoczne przy niskim słońcu, bez deszczu i do oddalenia 46. Siatka co 9 kafli, każda smuga pulsuje we własnym tempie.
- `farBolt` to błyskawica w tle burzy, tylko obraz przy górnej krawędzi kadru. Niczego nie pali i nie osmala, w odróżnieniu od `bolt`.
- Kręgi mocy na ziemi rysuje `RenderAppState.waves`; nowe moce mogą z tego korzystać.
- `gloom` (ściemnienie przy tornadzie) i `auroraGlow` (zielony poblask śniegu) działają w `applyDaylight`.
- Gwiazdy na wodzie znikają w deszczu i pod lodem, warunek `late` w `Terrain.frag`.

Patch 25, ruch i gesty:
- `Folk.worked` niesie to, co leci spod narzędzia (STRAW, EARTH, SEED, DUST, CAST); rysuje to `Craft.work`. Uderzenia, które słychać, idą osobno przez `Folk.heard`.
- Zadania `BUILD_*`: zajęcie (młot, topór, piła) zmienia się co ok. 11 s i zależy od ziarna osoby.
- Postawa: `Gone.bend` to pochylenie w radianach, nakładane w `Folk.stand` przez `bow`. Pogoda wchodzi przez `Folk.foul`.
- `Manners`: `Act.bench` o długości 4 to miejsce obok rozmówcy (ostatnia liczba to czas), o długości 3 to ławka. `hailed` pilnuje, żeby nie machali wszyscy naraz.
- `Herds`: `Seat.mother` to najbliższy dorosły tego gatunku do 7 kafli; pozycje w symulacji się nie zmieniają.

Patch 26, wiatr w shaderze:
- W siatkach `Carpentry` czwarta współrzędna tekstury (`w`) ma dwa znaczenia: do 9 to wysokość nad ziemią (zabrudzenie), od 15 w górę to `BENDS` + wysokość, czyli ugięcie na wietrze w `Timber.vert`. Nigdy nie przepuszczać przypadkowej wartości powyżej 9: w tłumie `swaying` taka część lata po ekranie.
- `Fields.strip` i `Fields.blade` zawsze dają części gnące się. Gdy coś z nich ma stać sztywno, po nich `c.stiff(since)`.
- `Scenery.stump`: niskie rzeczy z drewna potrzebują `water` = -9, inaczej są całe czarne od zabrudzenia przy ziemi.

Patch 27, zima z bliska i deszcz:
- Klawisz 0 (tempo testowe): x5, potem po 1 do x40. Jarek chce go dokładnie takiego, nie zmieniać.
- Śnieg na ogrodzeniu to osobna siatka (`STAKES + kind + 10`, `SolidWorld.lying`), używana przy `sky.snow > 0.45`.
- `Carpentry.filled(since)` kieruje wąskie krawędzie gontu ku niebu, żeby kładł się na nich śnieg.
- Rodzaj `LOG` (kora) stojący pionowo jest o połowę ciemniejszy. Na słupki i żerdzie używać `PILE` z `water` = -9.
- Barwa deszczu: `wMul` w `RenderAppState.applyDaylight`.

### Mechaniki (przegląd po patchu 27, prace w patchach 28-30)

Zostają: pory roku, pogoda, opał, mróz, zbiory, szkodniki, potrzeby, zawody, terminowanie, groby, kolonie, migracje, uchodźcy, pomoc sojuszników, ucieczka i poddanie, modlitwy, święte miejsca, wilki, wszystkie moce i scenariusze.
Usunięte w 28: piasek jako surowiec, Rok obfitości, zdublowane fala mrozu i pożar w rendererze, szlaki i rajdy bez skutku, druga aura Pomnika, system `Diplomacy`. Wartości enumów, klasa `Diplomacy` i pola stanu zostają ze względu na stare zapisy.

- `Npc.decide`, sekcja 3a: praca z ważnym celem (`stillWorthIt`) trwa do 110 s, a potrzeby przerywają ją później niż zwykle. RAID i MUSTER celowo poza listą, do patcha 30.
- `Tribe.saving`: osada z młynem, piekarnią, warsztatem, targiem i biblioteką odkłada na Pomnik. Koszty są w `Npc.MONUMENT_*` i z nich korzysta też HUD.
- `Simulation.chopTree` sadzi drzewo. Bez tego las w promieniu 70 pól znikał do zera, a osady stały bez drewna. Blisko domów nie sadzi, bo zabierał miejsce polom.

Pomiar bez gracza, 6 światów po 40 dni (ziarna 1-6, piaskownica), patch 27 → 28: budynków na osadę 20. dnia 3,1 → 6,8; kamień w spichlerzu 0,9 → 11,7; udane wyprawy po surowiec (4 światy, 20 dni) 0,2% → 33%; wygrane bez gracza 1/6 → 3/6; ludzie bez zajęcia 23% → 13% czasu. Morale i wiedza nadal prawie wszędzie 100%. Światy są chaotyczne: pojedyncze ziarno niczego nie dowodzi.

## Sprawdzanie

Środowisko Claude nie ma karty graficznej: zrzuty powstają w programowym OpenGL (`xvfb-run`), FPS jest nieznany, a dźwięku nie da się odsłuchać, tylko zmierzyć.
Przed oddaniem: kompilacja, zrzuty z pór roku, nocy i przybliżeń, krótka symulacja na żywo, zapis i odczyt w trakcie pożaru, rozpakowanie ZIP-a na czystym klonie i porównanie.

## Otwarte sprawy

- Po zmianie Pomnika sprawdzić, czy gra nie jest za łatwa: ocena Jarka.
- Ocena nowej muzyki i efektów na słuch (od patcha 08). Nie wiadomo, jak gra chodzi na słabych i zintegrowanych kartach.
- Tłumaczenia poprawione w patchu 15 bez udziału rodzimych użytkowników języka. Zrzuty na Steam: propozycje powstały przy patchu 26, do oceny Jarka.

## Plan następnej iteracji: patch 29, łaska i wędrowcy

1. Łaska jako koszt mocy: w scenariuszach moce kosztują wiarę, w piaskownicy są darmowe.
2. Wędrowcy (kupiec, mędrzec, karawana, rozbójnicy) przeniesieni z `RenderAppState` do symulacji: tempo gry ich dotyczy i są w zapisie. Kupiec i karawana nie wysłuchują modlitw za gracza (dziś wołają `godBless`).
3. Scenariusze przetrwania wymagają, by dożyła określona liczba ludzi.

Patch 30: morale i wiedza (wolniejszy wzrost, prawdziwe spadki), technologie wolniej i zależnie od osady, wojny rzadsze, ale z bitwami, kronika bez powtórzeń. Po każdym patchu ten sam pomiar.
Potem `AOW_steam_update.txt`: tekst mówi, że zasady się nie zmieniły, a od patcha 28 to nieprawda.

Wynik `build-release.bat` na Windows oraz uwagi Jarka do dźwięku i błędów mają pierwszeństwo.
