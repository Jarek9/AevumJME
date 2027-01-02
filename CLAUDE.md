# CLAUDE.md: kontekst dla kolejnych sesji

Przeczytaj ten plik i `README.md` przed pracą. Stan: **patch 12**.

## Zasady współpracy

- Rozmowa po polsku, krótko i konkretnie. Kod i komentarze w ASCII: w `render/solid`, `audio` i `ui` po angielsku, w starszych klasach po polsku bez znaków diakrytycznych.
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

Klasy w `render/solid`: `Ground` (teren i mapa zużycia), `Crowd` (instancje siatek), `Carpentry` (budowanie siatek), `Village`/`Joinery`/`Workshops` (budynki), `Folk`/`Bodies`/`Gait` (ludzie i zwierzęta), `Woods`/`Nature`/`Fields` (rośliny), `Scenery`/`Shoreline` (trawa, brzegi, pomosty), `Yard` (kury, psy, pranie), `Aftermath` (ślady walki i kratery), `Craft` (praca: drzewa, warsztaty, zapasy), `Works` (place budowy, pola, złoża), `Herds` (zachowanie zwierząt), `Wilds` (drobna dzicz), `Footprints`, `Ripples`, `Haze`, `Smoke`, `Flames`, `Glow`, `Wonders` (moce), `Precipitation`, `Reflections`, `Sunlight`, `Quality`.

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
- `Carpentry.beam(x,y,z, u,v,w)`: wektory w kolejności szerokość, długość, wysokość, z ujemnym wyznacznikiem, inaczej bryła jest wywinięta na lewą stronę.
- Budynek stoi niżej niż najwyższy grunt pod nim: to, co leży przed nim, stawiać osobno na `land.heightAt`.
- W symulacji zwierzę nigdy nie stoi, tylko krąży. `Herds` pokazuje je w miejscu postoju, zwykle do 3 kafli (nocą do 5) od prawdziwej pozycji. Przy wilku lub myśliwym obraz dogania symulację. Do dźwięku i kursora używać `solid.shown(zwierzę)`, nie `a.x`, `a.y`.
- Wilk w symulacji biegnie prosto na ofiarę z prędkością 4,6 kafla/s, więc skradania nie da się pokazać bez zmiany mechaniki.
- `land.heightAt` nad wodą zwraca 0, nigdy mniej: wodę poznaje się po wartości poniżej 0,004.
- Jarek potrafi wgrać patch bez `README.md` i `CLAUDE.md`: porównywać kod, nie sam numer.
- Klasy zapisywane do pliku mają `serialVersionUID = 1L`; nowe pola w nich muszą mieć bezpieczną wartość po wczytaniu starego zapisu.
- Dojrzała osada (55 osób) ma około 300 jedzenia, 65-100 drewna i 50-80 kamienia: do tego dobrane są progi stosów przy spichlerzu.

## Sprawdzanie

Środowisko Claude nie ma karty graficznej: zrzuty powstają w programowym OpenGL (`xvfb-run`), FPS jest nieznany, a dźwięku nie da się odsłuchać, tylko zmierzyć.
Przed oddaniem: kompilacja, zrzuty z pór roku, nocy i przybliżeń, krótka symulacja na żywo, zapis i odczyt w trakcie pożaru, rozpakowanie ZIP-a na czystym klonie i porównanie.

## Otwarte sprawy

- Ocena nowej muzyki i efektów na słuch (patch 08) oraz FPS na prawdziwej karcie, najbardziej na łące przy dużym zbliżeniu.
- Tłumaczenia dodane przez Claude do przejrzenia, zrzuty ekranu na Steam do wymiany.

## Plan następnej iteracji: patch 13, ludzie i codzienność

1. Dzieci: bieganie, zabawa przy ognisku i na śniegu. Starsi na ławach przed domem.
2. Gesty: rozmowy we dwoje, odpoczynek po pracy, grzanie rąk przy ogniu, kaptury w deszczu i szale zimą.
3. Wydarzenia osady: taniec na festynie, orszak przy grobie, powitanie karawany.
4. Dźwięk: śmiech dzieci, śpiew przy ogniu wieczorem, wszystko pojedynczo i z miejsca, w którym to widać.

Najpierw sprawdzić, co z tego już jest w `Folk` i `Figure`. Wszystko tylko w obrazie i dźwięku.
