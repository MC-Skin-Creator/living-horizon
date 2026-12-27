# Living Horizon — Lista zmian

## Następna wersja

## 0.24.0 — 2026-12-27

### Serwer

#### Dodano
- Dodano graczy offline na pasku nawigacyjnym graczy z modem. Właściciele serwerów mogą to wyłączyć opcją `offlineInLocatorBar` w `config/livinghorizon-server.json`, a tam, gdzie zasada gry dla paska nawigacyjnego jest wyłączona, nikt nie jest wskazywany. (Minecraft 1.21.6 i nowsze.) (#572)

#### Poprawki
- Naprawiono graczy, którzy właśnie zginęli i aż do odrodzenia byli widoczni, jak stoją w miejscu śmierci. (#548)
- Naprawiono odległe lisy, żaby, wilki, krowy, świnie i kurczaki udostępniane przez serwer, które miały zwykły wygląd zamiast wyglądu ze swojego biomu. (#571)

### Klient

#### Dodano
- Dodano opcję *Stopniowe pojawianie*: odległe stworzenia pojawiają się i znikają stopniowo, a nie nagle, gdy wchodzą w zasięg, w którym są wyświetlane, lub go opuszczają. Domyślnie włączona, w sekcji *Ogólne*, dla uproszczonych stworzeń; przez lunetę nadal pojawiają się od razu. (#573)
- Dodano obsługę Minecrafta 26.4.1 na Fabric, NeoForge i Forge. (#555)
- Dodano najbliższych graczy offline na pasku nawigacyjnym jako pusty pierścień, tam gdzie gracze online są pełną kropką, z opcją *Offline na pasku*, aby ich ukryć. Pasek pojawia się teraz nawet bez nikogo innego online. Na serwerze bez moda lub ze starszą wersją widać ich tylko wtedy, gdy pasek jest już widoczny. (Minecraft 1.21.6 i nowsze.) (#572)
- Dodano liczbę FPS w rogu opcji moda, by było widać, ile kosztuje każda z nich. (#558)
- Dodano *Docelowe FPS*, domyślnie wyłączone: wybierz liczbę FPS, a mod rysuje więcej odległych stworzeń, bytów, graczy i ptaków oraz dalej, dopóki gra nadąża, a mniej, gdy działa wolniej. Opcje pokazują to na bieżąco, a twoje wracają, gdy tylko je wyłączysz. (#558)
- Dodano wolną pamięć wideo karty graficznej, zawsze widoczną nad ustawieniami, z tym, ile mniej więcej zajmują uproszczone obrazy przy wybranych ustawieniach, oraz błędem, gdy jest pełna lub gdy te ustawienia mogą zająć więcej, niż zostało. Nie każda karta graficzna podaje, ile jest wolne. (#558)
- Dodano wiadomość powitalną przy pierwszym otwarciu ustawień moda, z linkiem do serwera Discord, aby zadać pytanie, zgłosić problem lub pomóc ulepszyć moda. (#537)

#### Zmiany
- Duże tłumy odległych stworzeń zajmują grze znacznie mniej czasu, niezależnie od tego, czy są poza polem widzenia, ukryte za wzgórzami, czy stoją w miejscu. Przy włączonych *Zgadnięte stworzenia* i dużym *Zasięg render. stworzeń* gra nie przycina już też lekko co sekundę. (#531)
- Zgadnięte stworzenia mają teraz wygląd odpowiadający biomowi, w którym stoją: lisy, żaby, wilki (Minecraft 1.20.6 i nowsze), krowy, świnie i kurczaki (Minecraft 1.21.5 i nowsze). (#571)
- Zgadnięte stworzenia podchodzą teraz do prawdziwych, gdy się zbliżasz, zamiast znikać, gdy pojawiają się prawdziwe. Gdy jest ich więcej niż prawdziwych, nadmiarowe dołączają do pobliskich prawdziwych stworzeń swojego gatunku albo znikają. (#571)
- *Pomijaj zasłonięte* mniej obciąża liczbę klatek, zwłaszcza bez Voxy, Distant Horizons lub innego moda dalekiego terenu. (Z OpenGL.) (#549)
- Ekran *Uproszczone obrazy* ma nowy wygląd: wyszukaj postać, obróć ją myszą, aby zobaczyć ją z każdej strony, i obejrzyj każdy z jej obrazów. Otwiera się też z *Opcje debugowania*. (#558)
- Patrzenie przez lunetę nie przywraca już odległym stworzeniom pełnych modeli 3D: *Odległość uproszczenia* i *Rozmiar uproszczenia* obowiązują tam teraz tak jak wszędzie indziej. (#565)
- Pamięć wideo uproszczonych obrazów zależy teraz od tego, ile ma wolne karta graficzna, a część jest zwalniana, gdy zaczyna jej brakować. Wyłącz *Automatyczna pamięć obrazów*, aby ustawić ją samodzielnie; wartości zmienione wcześniej zostają zachowane. (#558)

#### Poprawki
- Naprawiono odległe łodzie rysowane osobno dla każdego gracza na pokładzie lub obracające się, gdy gracz na pokładzie się rozglądał. (#548)
- Naprawiono stojącą kopię stworzenia, która pojawiała się na chwilę w pobliżu miejsca, gdzie właśnie zginęło. (#548)
- Naprawiono *Zgadnij stworzenia*, które nigdy się nie kończyło na serwerze udostępniającym ziarno, przez co nie zgadywano już stworzeń aż do ponownego dołączenia. (#571)
- Naprawiono odległe stworzenia unoszące się na niebie tam, gdzie teren nie został jeszcze wczytany, w zasięgu renderowania. (#571)
- Naprawiono stworzenia poza ustawieniem *Zasięg render. stworzeń*, które nadal były rysowane jako uproszczone obrazy, dopóki serwer je wysyłał. (#573)
- Naprawiono odległe stworzenia, które pojawiały się jako pełne modele 3D podczas tworzenia ich uproszczonych obrazów, co przy tysiącach stworzeń spowalniało grę, z shaderami i bez nich. Teraz pojawiają się, gdy ich obraz jest gotowy. (#565)
- Naprawiono idące stworzenia na obrazach oktaedrycznych, które widziane z góry wyglądały na rozciągnięte lub ucięte przy każdym kroku, z włączonymi *Animowanymi obrazami*. Ich chód zajmuje nieco więcej pamięci wideo. (#532)
- Naprawiono *Zasięg render. stworzeń* i *Maks. stworzeń*, które w grze jednoosobowej nie pokazywały większej liczby stworzeń przed zamknięciem opcji. (#558)
- Naprawiono oczy endermanów, które na obrazach oktaedrycznych wyglądały na większe i jaśniejsze niż na ich modelach 3D. (Bez shaderów.) (#544)
- Naprawiono ciemną krawędź wokół szlamów i innych przezroczystych części uproszczonych obrazów. (#544)
- Naprawiono uproszczone obrazy odległych osadników, które czasem traciły ubrania ich biomu lub zawodu. (Minecraft 1.21.9 i nowsze.) (#514)
- Naprawiono patrzenie przez lunetę, które powodowało rysowanie tysięcy odległych stworzeń wokół tego, co pokazuje, co spowalniało grę. (#565)
- Więcej poprawek i ulepszeń.

#### Zgodność
- **Paczki shaderów**: Naprawiono odległe stworzenia, które nadal zachowywały model 3D, gdy tysiące z nich były w zasięgu wzroku przy opcji *Uproszczone stworzenia* ustawionej na *Oktaedryczny*. W takich tłumach ich obrazy mogą być teraz nieco mniej ostre i zajmować do 256 MB pamięci wideo. (#565)
- **Distant Horizons**: Dodano obsługę wersji 3.5 i jej znacznie większego zasięgu renderowania: przy włączonej opcji *Tylko nad terenem* odległe stworzenia nie pozostają już ukryte na dalekim lądzie pokazywanym z małą ilością szczegółów. (#563)
- **Distant Horizons**: Naprawiono znikanie odległych stworzeń przed jego terenem, bez shaderów i przy włączonej opcji *Ukrywaj za terenem*. (Minecraft 26.2 i starsze.) (#563)
- **Distant Horizons**: Naprawiono odległe stworzenia, które czasem z opóźnieniem pojawiały się lub zaczynały chodzić. (Distant Horizons od 2.4 do 3.2.) (#563)
- **Distant Horizons**: Naprawiono odległe stworzenia widoczne przez jego wzgórza w jego wersjach od 3.0 do 3.2. (Minecraft 26.1.) (#563)
- **Distant Horizons**: Naprawiono odległe stworzenia bez jego mgły, wyraźne na tle zamglonego terenu. (Minecraft od 1.21.3 do 1.21.11.) (#563)
- **Distant Horizons**: Naprawiono znikanie wszystkich odległych stworzeń, przy włączonej opcji *Tylko nad terenem*, po jego aktualizacji do wersji, której Living Horizon jeszcze nie potrafi odczytać. Tak samo z Voxy, Lodistance, Farfield, Far View i Ecstatic. (#563, #569)
- **Voxy i Distant Horizons**: Dodano zgadnięte stworzenia na serwerach bez moda lub takich, które nie udostępniają ziarna, na podstawie biomów odległego terenu. Pasują do miejsca, ale nie są prawdziwymi stworzeniami z serwera. (#571)
- **Distant Horizons**: Naprawiono brak mew na odległych wybrzeżach. (#571)
- **Forge**: Dodano obsługę także Minecrafta 26.4. (#555)
- **Ixeris**: Naprawiono uproszczone obrazy odległych stworzeń, które wyglądały na całkowicie czerwone. (Minecraft 26.3 i nowsze.) (#514)
- **Paczki shaderów**: Naprawiono oktaedryczne obrazy odległych stworzeń, które wyglądały jaśniej i płaściej niż ich modele 3D, zwłaszcza w dzień, a ich świecące oczy gasły w nocy. (Minecraft 1.21.6 i nowsze.) (#544)
- **Small Ships**: Naprawiono odległe statki z graczami na pokładzie rysowane kilka razy, przesunięte lub zwrócone w złą stronę. (#548)
- **Voxy**: Naprawiono odległe stworzenia, które z jego starszymi wersjami nigdy nie pojawiały się poza zasięgiem renderowania. (Voxy 0.2.6 i starsze.) (#569)
- **Voxy**: Naprawiono zawieszanie się gry na dobre, gdy będąc w świecie, wyłączasz Voxy w jego ustawieniach lub przeładowujesz go poleceniem `/voxy reload`. (#569)

## 0.23.0 — 2026-12-25

### Klient

#### Dodano
- Hmm… czy coś właśnie przeleciało po nocnym niebie? 😉

## 0.22.1 — 2026-12-23

### Klient

#### Zmiany
- Uproszczone obrazy odległych stworzeń są gotowe szybciej, zwłaszcza z Vulkanem. (#554)

#### Poprawki
- Naprawiono awarię, gdy świecące stworzenia, takie jak płomyki, są rysowane w oddali jako uproszczone obrazy, w światach z wieloma różnymi stworzeniami. (#545)
- Więcej poprawek i ulepszeń.

#### Zgodność
- **Paczki shaderów**: Naprawiono odległe stworzenia, które zachowywały model 3D, gdy wiele z nich było w zasięgu wzroku przy opcji *Uproszczone stworzenia* ustawionej na *Oktaedryczny*. (#554)

## 0.22.0 — 2026-12-20

Obsługa Minecrafta 26.4, tryb uproszczenia dla każdego rodzaju postaci oraz lżejsze i ostrzejsze uproszczone obrazy.

### Serwer

#### Zmiany
- Pełna aktualizacja, którą serwer wysyła co pięć sekund, jest teraz rozkładana na te sekundy, po kilku graczy naraz, więc zatłoczone serwery rzadziej przycinają. (#481)

#### Poprawki
- Naprawiono skoki lagu co kilka sekund na serwerach z wieloma stworzeniami i co minutę podczas zapisywania tego, co udostępniają. Serwery uruchamiają się też szybciej: gracze, których świat miał przed modem, są wczytywani tylko za pierwszym razem. (#212)

### Klient

#### Dodano
- Dodano obsługę Minecrafta 26.4, na Fabric i NeoForge, z ustawieniami także w ustawieniach grafiki Sodium. Forge i Quilt nie są jeszcze obsługiwane w tej wersji. (#369)
- Dodano wpływ na wydajność każdego ustawienia z sekcji *Uproszczenie* w jego podpowiedzi, od *Niski* do *Wysoki*, tak jak Sodium robi to dla swoich, aby łatwiej było wybrać, co obniżyć na słabszym komputerze. (#444)

#### Zmiany
- Obrazy oktaedryczne zajmują teraz znacznie mniej pamięci wideo, bez widocznej różnicy, nawet z paczkami zasobów o wielu kolorach, więc w *Pamięć obrazów stworzeń* i *Pamięć obrazów graczy* mieści się ich znacznie więcej. (#464)
- *Uproszczone stworzenia*, *Uproszczone byty* i *Uproszczeni gracze* wybierają teraz każdy z osobna między *Wył.*, *Klasyczny* i *Oktaedryczny*, a *Uproszczone ptaki* między *Wył.* i *Klasyczny*: stworzenia mogą zachować obrazy oktaedryczne, a gracze klasyczne. Osobny przycisk *Tryb oktaedryczny* znika; twoje obecne wybory zostają zachowane. (#444)

#### Poprawki
- Naprawiono uproszczone obrazy, które czasem pokazywały fragmenty innego stworzenia, na przykład płomyka z częściami krowy. (Minecraft od 1.20.1 do 1.21.5.) (#493)
- Naprawiono migotanie odległych stworzeń, gdy wzgórze prawie całkowicie je zasłania. (#529)
- Naprawiono ciągłe znikanie i powracanie odległych stworzeń, nawet gdy stoisz w miejscu, w światach, w których spotkano wiele stworzeń. (#529)
- Naprawiono stworzenia znikające na chwilę blisko *Odległości uproszczenia*, gdy przechodzą z uproszczonego obrazu z powrotem do modelu. (#501)
- Naprawiono odległe stworzenia biegnące na swoje miejsce, gdy zbliżasz się do nich w trybie jednoosobowym: teraz idą tam spokojnie. (#529)
- Naprawiono stworzenia znikające na skraju małego zasięgu renderowania i pojawiające się gdzie indziej, gdy chodzisz tam i z powrotem. (#529)
- Naprawiono obrazy oktaedryczne wyglądające na cieńsze i bardziej rozmyte od swoich modeli, zwłaszcza od przodu: koń czy kurczak widziany od przodu nie kurczy się już do cienkiego paska, a oczy osadnika czy ryj świni są tak samo wyraźne jak na klasycznych obrazach. (#464)
- Naprawiono odległe stworzenia pozostające pełnymi modelami 3D, gdy *Pamięć obrazów stworzeń* była pełna, po zmianie *Mapa normalnych* lub *Siatka oktaedru*, włączeniu lub wyłączeniu paczki shaderów, zmianie trybu uproszczenia albo spotkaniu nowego rodzaju stworzenia. (#464)
- Naprawiono uproszczone obrazy płomyków i otuszków oraz oczy pająków i endermanów, które gasły w nocy, zamiast świecić tak jak same stworzenia, z shaderami i bez nich. (#492)
- Naprawiono uproszczone obrazy odległych stworzeń i graczy, które z Vulkanem nie wracały po zmianie paczki zasobów aż do ponownego uruchomienia gry. (Minecraft 26.2 i nowsze.) (#494)
- Więcej poprawek i ulepszeń.

#### Zgodność
- **Book of Dragons**: Naprawiono odległe smoki prześwitujące przez wzgórza Voxy i Distant Horizons. (Forge 1.20.1 i NeoForge 1.21.1.) (#443)
- **Alex's Mobs**: Naprawiono anakondy, kościane węże, jaskiniowe stonogi i robaki pustki, które w oddali pokazywały tylko głowę lub rozpadały się, a każda część odchodziła w swoją stronę; zachowują całe ciało, we własnych kolorach, i zostają tam, gdzie widziano je ostatnio. (#435)
- **Cobblemon**: Naprawiono odległe Pokémony zmieniające się w losowego innego Pokémona, gdy znikną z oczu; teraz zachowują swój gatunek, formę i błyszczące kolory. (#432)
- **Distant Horizons**: Lżej dla liczby klatek razem z nim: w Minecraft 26.3 ukrywanie stworzeń za jego wzgórzami i chronienie ich przed jego przenikaniem dotyczy już tylko tej części ekranu, w której stoją. (#438)
- **Distant Horizons**: Naprawiono ostrą krawędź, najbardziej widoczną na wodzie, w miejscu, gdzie teren gry styka się z jego terenem: oba znów łagodnie się przenikają. (Minecraft 26.3 i nowsze, bez paczki shaderów.) (#530)
- **Farfield**: Dodano obsługę. Odległe stworzenia pojawiają się na jego dalekim terenie i chodzą po jego gruncie, zamiast znikać poza zasięgiem renderowania, a odległe stworzenia i gracze chowają się za jego wzgórzami jak za każdym innym. (Bez shaderów.) (#451)
- **Paczki shaderów**: Obrazy oktaedryczne obracają się teraz płynnie, gdy je obchodzisz, tak jak bez shaderów, zamiast przeskakiwać z jednego obrazu na drugi, i zachowują cieniowanie swojego modelu, więc *Oświetlenie shaderów* już ich nie zmienia. (#501)
- **Quark**: Naprawiono uproszczone obrazy odległych krów, świń i kurczaków, które wszystkie nosiły wariant tekstury pierwszego przedstawionego; to samo dotyczy każdego innego moda, który nadaje każdemu stworzeniu własną teksturę. (#431)
- **Distant Horizons z Iris**: Naprawiono odległe stworzenia prześwitujące przez jego wzgórza z paczką shaderów. (Minecraft 26.3, z Iris 1.12.) (#484)

## 0.21.1 — 2026-12-18

### Klient

#### Poprawki
- Naprawiono odległe stworzenia za wzgórzami i budowlami, które na chwilę znów były rysowane, gdy szybko obracasz kamerę lub się poruszasz, z włączonym *Pomijaj zasłonięte*, co niepotrzebnie kosztowało klatki. (#520)
- Więcej poprawek i ulepszeń.

#### Zgodność
- **Distant Horizons**: Naprawiono *Pomijaj zasłonięte*, które niepotrzebnie rysowało każde stworzenie za jego wzgórzami; klatki na sekundę, które kosztowały, wracają. (Minecraft 26.3 z OpenGL, bez shaderów.) (#520)
- **Distant Horizons**: Naprawiono wodę na skraju zasięgu renderowania, która migotała na tle jego wody. (Minecraft 26.3, bez Iris.) (#520)

## 0.21.0 — 2026-12-16

### Klient

#### Poprawki
- Naprawiono kopie odległych stworzeń, które na zawsze zastygały w miejscu, odtwarzając swoją animację, nawet tuż obok prawdziwego stworzenia, w świecie zwiedzanym od dłuższego czasu lub na serwerze, który dzieli się wieloma stworzeniami. (#503)
- Naprawiono zgadnięte stworzenia stojące po dwa lub trzy dokładnie w tym samym miejscu albo na samym prawdziwym stworzeniu na terenach zbadanych od tamtej pory, na przykład po wyprawie do innego wymiaru. (#503)
- Naprawiono stworzenie, które inny mod zastąpił lub zatrzymał poza światem, a które zostawało na zawsze widoczne w oddali obok prawdziwego, nawet po *Zapomnij wszystko*. (#503)
- Więcej poprawek i ulepszeń.

## 0.20.1 — 2026-12-15

### Klient

#### Zgodność
- **Hybrid Aquatic i inne mody**: Naprawiono awarię, gdy w oddali pojawia się siedzący lub jadący wierzchem gracz. (Minecraft od 1.20.1 do 1.21.1.) (#465)

## 0.20.0 — 2026-12-06

Uproszczone obrazy przebudowane od podstaw dzięki trybowi oktaedrycznemu, a duże tłumy odległych stworzeń znacznie lżejsze dla liczby klatek.

### Klient

#### Dodano
- Przedstawiamy tryb oktaedryczny! Odległe stworzenia i byty są uwieczniane ze wszystkich stron i z góry, więc ich uproszczone obrazy nie przeskakują już z jednego kąta na drugi i wyglądają dobrze ze wzgórza czy wieży. *Ustawienia oktaedru...* określają, ile obrazów jest robionych; tryb eksperymentalny, domyślnie włączony, zajmuje więcej pamięci wideo. (#388)
- Dodano uproszczone obrazy odległych graczy kucających, pływających, siedzących i leżących, więc daleki gracz zachowuje właściwy kształt zamiast stać się stojącym obrazem (*Postawy graczy*, domyślnie włączone; wyłącz, aby oszczędzać pamięć wideo). (Minecraft 1.21.2 i nowsze.) (#414)
- Dodano endermany na odległych wyspach Kresu z włączonymi *Zgadniętymi stworzeniami*: to przypuszczenie, a nie ich prawdziwe położenie. (#386)
- Dodano przycisk *Filtr* w *Odległe stworzenia i byty*, który wyświetla jedną kategorię stworzeń (wrogie, przyjazne, wodne lub inne), a *Ukryj wszystkie* ukrywa je wtedy jednym kliknięciem, także ryby i kałamarnice z innych modów. (#385)
- Dodano ekran do śledzenia *Zgadnij stworzenia* i *Skanuj pobliskie stworzenia*: płot w świecie pokazuje na bieżąco gotowe chunki, a *Zatrzymaj* przerywa w dowolnej chwili. *Rozpocznij* jest wyszarzony, gdy wszystkie chunki są już zgadnięte, a kolejne zgadywanie pomija wcześniej gotowe chunki. (#389)

#### Zmiany
- Uproszczone obrazy są przygotowywane znacznie szybciej i głównie obok gry, najpierw najbliższe i widoczne, więc przycięcia są krótsze (najszybciej w Minecraft 1.21.11 i nowszych); wiadomość na czacie ostrzega przed pierwszym przygotowaniem, a stworzenia nie są już pokazywane jako pełne modele, gdy czekają. (#388, #414)
- Duże tłumy odległych stworzeń kosztują mniej w każdej klatce, a wybór, które narysować, nie wstrzymuje już gry na kilka milisekund co sekundę. (#406, #415)
- Gracze offline odpoczywający wokół ciebie zajmują grze mniej więcej o połowę mniej czasu. (#415)
- Każde ustawienie domyślne włącza teraz *Tryb oktaedryczny* i upraszcza stworzenia od 24 bloków (Ziemniak) do 64 (Ultra), także te, które gra rysuje sama w twojej pobliżu; własne ustawienia zachowują swoje wartości. (#388)
- Przez lunetę odległe stworzenia i byty zachowują pełny model, dopóki wyglądają na ekranie na duże; uproszczone są już tylko bardzo małe. (#414)
- *Podgląd obrazów* nazywa się teraz *Uproszczone obrazy*: każde stworzenie i byt obraca się na własnej karcie, pokazuje, czy jego obrazy są oktaedryczne, czy klasyczne, a kliknięcie pokazuje wszystkie zrobione dla niego obrazy. (#388)
- Obłok dymu, gdy odległe stworzenie okazuje się nieobecne, jest teraz domyślnie wyłączony; włącz *Dym przy znikaniu* w *Zaawansowanych* ustawieniach stworzeń, aby go przywrócić. (#392)

#### Poprawki
- Naprawiono ptaki unoszące się pół bloku nad płytami i schodami. (#422)
- Naprawiono olbrzymy, konie i inne duże stworzenia, które za *Odległością uproszczenia* wracały do pełnych modeli z bliska lub przy zwiększonym *Minimalnym rozmiarze*. (#388)
- Naprawiono lamy handlarza i inne stworzenia na linie, które znikały poza zasięgiem renderowania. (Minecraft 1.21.5 i nowsze.) (#395)
- Naprawiono stworzenia, które gra rysuje wokół ciebie, czekające na swój uproszczony obraz, gdy się odwracasz. (#414)
- Naprawiono kliknięcie stworzenia ustawionego na *Nieruchome* w *Odległe stworzenia i byty*, które przywracało *Wędrujące* zamiast je ukryć. (Minecraft 1.21.10 i starsze.) (#385)
- Naprawiono karty *Stworzenia* i *Byty* w *Odległe stworzenia i byty*, wyświetlane jako sam tekst zamiast przycisków. (Minecraft 1.20.1.) (#385)
- Więcej poprawek i ulepszeń.

#### Zgodność
- **Distant Horizons**: Naprawiono stworzenia na jego dalekim terenie, ukrywane z *Tylko nad terenem*, jakby stały nad pustką, tam gdzie przechowuje on teren z mniejszą szczegółowością. (#387)
- **Voxy i Distant Horizons**: Naprawiono zgadnięte stworzenia, które długo pozostawały niewidoczne podczas odkrywania nowych terenów, także przez lunetę; tam, gdzie ich teren raz się pokazał, stworzenia pojawiają się teraz od razu, także w kolejnych sesjach. (#387)
- **Forge**: Naprawiono mod, który nic nie robił: ostrzeżenie przy starcie gry, menu z surowymi kluczami, a od Minecraft 1.21.6 żadnych odległych stworzeń ani graczy. (Minecraft 1.20.4 i nowsze.) (#391)
- **Forge i NeoForge**: Naprawiono przycisk *Living Horizon...* nachodzący na *Gotowe* na ekranie *Opcje* po powrocie z jednego z jego menu. (#376)
- **Paczki shaderów**: Tryb oktaedryczny pokazuje najbliższy obraz, oświetlony przez paczkę. (#388)
- **Karty graficzne NVIDIA**: Naprawiono *Pomijaj zasłonięte*, które przechodziło na znacznie wolniejszy sposób ukrywania stworzeń za terenem, co przy setkach odległych stworzeń kosztowało wiele klatek. (Minecraft 26.3.) (#414)

## 0.19.0 — 2026-11-28

Uproszczone obrazy, które dalej chodzą, gracze offline na liście graczy i nowe ustawienie *Ziemniak* dla najsłabszych komputerów.

### Serwer

#### Dodano
- Dodano graczy offline do listy graczy (Tab) u graczy z modem. Właściciele serwerów mogą ograniczyć tę listę do graczy online opcją `offlineInTabList` w `config/livinghorizon-server.json`; gracze ze starszą wersją moda zawsze ich pokazują. (#361)

### Klient

#### Dodano
- Przedstawiamy animowane uproszczone obrazy! Odległe stworzenia, gracze i byty rysowani jako uproszczone obrazy teraz chodzą, jeżdżą wierzchem, a ich wierzchowiec porusza nogami, i wiosłują w łodziach, zamiast sunąć zastygli w jednej pozie. Każdy, kto się rusza, zajmuje trzy razy więcej pamięci wideo na swoje obrazy; *Odległość animowanych obrazów* ustala, jak daleko dalej się ruszają, *Animowane obrazy* to wyłącza, a *Podgląd obrazów...* pokazuje, które są animowane. (#353)
- Dodano graczy, którzy się wylogowali, do listy graczy (Tab), po graczach online, z ich głową i nazwą na szaro, ostatnio wylogowani najpierw. Wyłączysz to opcją *Offline na liście graczy*; nawet gdy grasz sam w świecie, lista otwiera się teraz, jeśli ma graczy offline do pokazania. (#361)
- Dodano ustawienie *Ziemniak*, które ustawia wszystko na minimum dla najsłabszych komputerów: prawie każde odległe stworzenie jest wtedy uproszczonym obrazem, który nadal chodzi, a nie pełnym modelem. (#353)

#### Zmiany
- Rzadko zmieniane ustawienia są teraz za przyciskiem *Zaawansowane…* w każdej sekcji, na ekranie moda i na jego stronie w ustawieniach grafiki Sodium, a *Opcje debugowania* zachowują tylko narzędzia do podglądu działania moda. Żadne ustawienie nie zmienia wartości. (#378)
- Wszystkie wersje Minecrafta i wszystkie loadery są teraz publikowane jako beta, więc pojawiają się na CurseForge i w launcherach, które ukrywają wersje alfa. (#375)
- Dopisek (offline) po nazwie nad graczami offline można teraz ukryć opcją *Dopisek offline*, zostawiając samą nazwę. (#361)
- Odlegli gracze online obracają się teraz łagodnie do kąta, pod którym pokazuje ich uproszczony obraz, tak jak stworzenia, zamiast obracać się nagle, gdy obraz przejmuje rolę, a każda postać obraca się na tych samych kilku blokach, niezależnie od *Odległości uproszczenia*. (Minecraft 1.21.2 i nowsze dla graczy online.) (#353)
- Odległe stworzenie, które widzisz, a które okazuje się nieobecne (zginęło lub odeszło pod twoją nieobecność), znika teraz w obłoku dymu z gry zamiast nagle zgasnąć, zgodnie z ustawieniem *Cząsteczki* w grze; endermany zamiast tego się teleportują. (#377)

#### Poprawki
- Naprawiono olbrzymie stworzenia z innych modów, na przykład bossy, których model jest znacznie większy niż ich hitbox, znikające w oddali, gdy tylko ich środek opuścił ekran albo wzgórze zasłoniło ich stopy: teraz są widoczne, gdy tylko część z nich jest w polu widzenia. (#373)
- Naprawiono stworzenia pojawiające się w oddali, które ukazywały się na chwilę w powietrzu, by potem przeskoczyć na swoje miejsce. (#377)
- Więcej poprawek i ulepszeń.

#### Zgodność
- **GeckoLib**: Stworzenia z modów, które z niego korzystają, takich jak Naturalist, są teraz widoczne w oddali i jako uproszczone obrazy (*Uproszczone stworzenia*), zamiast znikać poza zasięgiem renderowania (Minecraft od 1.21.2 do 1.21.8), i odtwarzają animację chodu, gdy się poruszają, zamiast sunąć w pozie spoczynku (Minecraft od 1.20.1 do 1.21.4). (#372)
- **Fresh Animations**: Naprawiono uproszczone obrazy odległych stworzeń pochylonych, z opuszczoną głową lub w innej pozie z każdego kąta: teraz stoją prosto, tak samo z każdej strony, i zachowują własny wygląd z paczki, razem z rogami, zamiast czasem przybierać wygląd innego stworzenia. (#353)
- **The Graveyard**: Naprawiono odległe wrony, kruki i sroki chodzące po ziemi: teraz latają i machają skrzydłami. (#372)
- **Useless Reptile**: Naprawiono odległe smoki stojące sztywno z rozłożonymi skrzydłami i łapami: teraz odtwarzają swoje animacje. (Minecraft 1.21.11 i nowsze.) (#372)

## 0.18.1 — 2026-11-24

### Klient

#### Zgodność
- **Entity Model Features**: Naprawiono graczy i stworzenia rysowanych przez Living Horizon, którzy z paczką zasobów animującą ich chodzili samymi rękami z nieruchomymi nogami: teraz poruszają się tak, jak przewiduje paczka, a siedzący gracze offline mają zgięte nogi. (Minecraft od 1.20.1 do 1.21.1.)
- **Entity Model Features i Fresh Animations**: Naprawiono odległe aksolotle, kałamarnice i ryby leżące na boku i trzepoczące się jak na lądzie: teraz pływają normalnie.
- **Epic Fight**: Naprawiono graczy offline zastygłych w jednej pozie podczas ruchu: teraz chodzą, siadają, śpią i jeżdżą z jego animacjami. (NeoForge, Minecraft 1.21.1, z Epic Fight 21.)
- **Entity Texture Features i Entity Model Features**: Naprawiono odległe stworzenia, które traciły tekstury paczki albo wszystkie przyjmowały teksturę i pozę jednego innego stworzenia, jak z Fresh Animations. (Minecraft od 1.20.1 do 1.21.8.)
- **Entity Texture Features**: Naprawiono uproszczone obrazy odległych stworzeń (*Uproszczone stworzenia*), które z paczką losowych tekstur stworzeń wszystkie nosiły teksturę pierwszego przedstawionego: teraz każde zachowuje własną.

## 0.18.0 — 2026-11-21

Przebudowane ptaki: upraszczane samodzielnie, znacznie lżejsze dla liczby klatek i osiadające w całym dalekim krajobrazie.

### Klient

#### Dodano
- Dodano *Uproszczone ptaki* w sekcji *Wydajność*, domyślnie włączone, które rysują odległe ptaki 3D jako uproszczone obrazy, jak stworzenia. Działa to samodzielnie (ptaki zostawały pełnymi modelami, gdy odlegli gracze, stworzenia i byty były wyłączone), a siedzące ptaki przełączają się teraz przy rozmiarze, jaki naprawdę zajmują na ekranie, zamiast pozostawać pełnymi modelami dalej, niż wskazuje *Rozmiar uproszczenia*. (#356)

#### Zmiany
- Ptaki kosztują teraz znacznie mniej klatek: latają tylko tam, gdzie możesz je zobaczyć (bez Voxy, Distant Horizons lub innego moda dalekiego terenu żaden nie jest trzymany za zasięgiem renderowania, gdzie i tak ukrywała je mgła), ich uproszczone obrazy są zapisywane między grami, więc wejście do świata nie przycina już przez kilka sekund, a ptaki 3D i ich obrazy wymagają mniej pracy przy rysowaniu, także z shaderami. (#356)

#### Poprawki
- Naprawiono ptaki prześwitujące przez wzgórza dalekiego terenu, gdy odlegli gracze, stworzenia i byty byli wyłączeni. (Z Voxy, Distant Horizons lub Lodistance.) (#356)
- Naprawiono ptaki, które znajdowały wodę, drzewa, pola i wybrzeża tylko wokół ciebie: teraz znajdują je na terenie Voxy i Distant Horizons poza twoim zasięgiem renderowania, więc stada i ptaki morskie osiadają w całym krajobrazie. (#355)
- Naprawiono kopie odległych stworzeń, które pozostawały ukryte przez kilka sekund, gdy wracasz w ich pobliże: kopia spieszy teraz tam, gdzie stoi prawdziwe stworzenie, więc prawdziwe przejmuje jej miejsce wcześniej i bez przeskoku, a kopia stworzenia, którego już nie ma, znika w niecałą sekundę. (#346)
- Naprawiono stworzenia znikające na dobre na serwerach, które wysyłają stworzenia tylko w promieniu kilkudziesięciu bloków: stworzenia, od których się oddalasz, zostają teraz w oddali, nie tylko gdy oddalasz się szybko. (#346)
- Naprawiono małe stworzenia, takie jak kurczaki, koty i wilki, które znikały na kilka bloków, zanim Living Horizon przejął ich wyświetlanie, przy *Odl. renderow. bytów* poniżej 100%. (#346)
- Więcej poprawek i ulepszeń.

#### Zgodność
- **Fresh Animations**: Naprawiono graczy offline, którzy z jego modelem gracza wyglądali jak latające roboty lub zapadali się w ziemię podczas chodzenia; teraz poprawnie siadają na poduszkach i dywanach. (#348)

## 0.17.0 — 2026-11-20

Płynniejsza gra z tysiącami odległych stworzeń, koniec z regularnymi przycięciami i opcja ukrywania stworzeń pod ziemią.

### Serwer

#### Zgodność
- **Minecraft Comes Alive**: Serwer udostępnia teraz wygląd, który każdy gracz w nim wybrał, gdy tylko się wyloguje, więc gracze z modem widzą graczy offline tak, jak pokazuje ich Minecraft Comes Alive, nawet tych, którzy wyszli przed ich dołączeniem. (#341)

### Klient

#### Dodano
- Dodano listę zmian w grze we wszystkich językach, na które przetłumaczono Living Horizon, a nie tylko po angielsku i francusku. Wyświetla się w języku gry, a w każdym innym po angielsku. (#340)
- Dodano listę `hiddenMobs` w `config/livinghorizon.json` ze stworzeniami, które nigdy nie są pokazywane w oddali, według identyfikatora (`"minecraft:pig"`) lub dla całego moda (`"cobblemon:*"`), aby paczki modów mogły udostępniać swoje wybory w jednej krótkiej liście; stworzenia ustawione na *Ukryte* w *Stworzenia i byty...* są do niej dodawane. (#292)
- Dodano *Ukryj pod ziemią*, domyślnie wyłączone, które przestaje rysować odległe stworzenia w jaskiniach, kopalniach i piwnicach, odciążając grę i zostawiając limit *Maks. stworzeń* dla tych na powierzchni. Klawisz, domyślnie nieprzypisany, włącza i wyłącza tę opcję w grze; Nether i End nigdy nie są nią objęte. (#90)

#### Zmiany
- Stworzenia zapamiętane przez Living Horizon i gracze offline są teraz zapisywani w tle, zamiast powodować przycięcia gry raz na minutę lub wtedy, gdy gracze się wylogowują.
- Ukrywanie odległych stworzeń za dalekim terenem obejmuje teraz tylko tę część ekranu, w której się znajdują, co nieco poprawia wydajność, głównie w wysokich rozdzielczościach. (Minecraft 1.21.9 i nowsze, z Voxy i shaderami, z Distant Horizons lub Lodistance.) (#199)
- Otwarcie świata lub dołączenie do serwera, na którym Living Horizon pamięta wiele stworzeń, nie zamraża już gry na chwilę: pojawiają się, gdy tylko zostaną wczytane. (#335)
- Wagonik, który wciąż jedzie, gdy znika ci z oczu, toczy się teraz dalej po torach, tak daleko, jak prowadziłaby go gra, zamiast zatrzymywać się tam, gdzie widziano go ostatnio; dotyczy to wagoników włączonych w *Stworzenia i byty...*. (#120)
- Potwory z innych modów, które wersje sprzed 0.13 domyślnie ukrywały, są teraz pokazywane w oddali jak każde inne stworzenie; jeśli część z nich wyłączono ręcznie, ukryj je ponownie w *Stworzenia i byty...*. (#292)
- Dołączenie do serwera nie zamraża już gry na chwilę, gdy trzeba pokazać wiele odległych stworzeń lub graczy offline: pojawiają się w ciągu pierwszych kilku sekund.
- Teleportacja, zmiana wymiaru lub szybki lot na elytrach nie powodują już przycięć gry, gdy Living Horizon zapamiętuje wiele stworzeń, które zostawiasz za sobą.
- Gdy w polu widzenia są tysiące odległych stworzeń, łącznie ze zgadniętymi, Living Horizon poświęca im teraz w każdej klatce mniej więcej o połowę mniej czasu, a także mniej na wybór, które pokazać, i na utrzymanie ich w ruchu; ma to największe znaczenie przy wysokich wartościach *Maks. stworzeń* lub *Zasięg render. stworzeń*. (#323)

#### Poprawki
- Naprawiono nietoperze, które nie odlatywały, gdy idziesz w ich stronę, oraz latające ptaki i nietoperze zbliżające się na wyciągnięcie ręki, gdzie można było stanąć pośród nich i wymachiwać ręką prosto przez nie. (#41)
- Naprawiono stworzenie, które zginęło poza twoim polem widzenia, a wracało na kilka sekund w oddali. (Tryb jednoosobowy.) (#323)
- Naprawiono odległego smoka Endu, który szybował sztywno z nieruchomymi skrzydłami: teraz macha skrzydłami, leci głową naprzód, wygina szyję i ogon na zakrętach i zatacza szerokie kręgi jak prawdziwy, a zawsze zachowuje pełny model zamiast uproszczonego obrazu. (#337)
- Naprawiono odległe stworzenia znikające na dobre lub na części drogi, gdy do nich wracasz, po tym jak gracz będący gospodarzem świata w LAN zmniejszy swoje *Odl. renderow. bytów*. (#283)
- Naprawiono odległe stworzenia pojawiające się w innym wymiarze niż ten, w którym je widziałeś, na przykład kałamarnice unoszące się w powietrzu Netheru. (#344)
- Naprawiono stworzenia jadące łódką lub wagonikiem, które w oddali znikały lub odchodziły samodzielnie: teraz siedzą w środku, dokądkolwiek jedzie. (#120)
- Naprawiono gracza offline zepchniętego przez ciebie z półki, który zawisał w powietrzu przy krawędzi zamiast spaść. (#338)
- Naprawiono graczy offline w twoim pobliżu, którzy przeskakiwali o kilka bloków do miejsca wylogowania, gdy pojawi się ich skin lub strój: kontynuują z miejsca, w którym stoją, w nowym wyglądzie. (#338)
- Naprawiono innych graczy online, którzy zachowywali pełny model, dopóki gra ich pokazuje: teraz stają się uproszczonymi obrazami za *Odległością uproszczenia* lub poniżej *Rozmiaru uproszczenia*, tak jak stworzenia, z włączoną opcją *Uproszczeni gracze*, co jest ustawieniem domyślnym. (#336)
- Więcej poprawek i ulepszeń.

#### Zgodność
- **Ambient Birds**: Naprawiono jego ptaki wiszące nieruchomo na niebie poza twoim zasięgiem renderowania: teraz latają dalej z rozłożonymi skrzydłami. (#251)
- **Lycanites Mobs**: Naprawiono odległe stworzenia, takie jak Jouste, Krake czy Bobeko, które znikały lub prześwitywały przez wzgórza Voxy lub Distant Horizons: teraz pojawiają się jako uproszczone obrazy i poprawnie chowają się za wzgórzami. (Forge, Minecraft 1.20.1.) (#255)
- **Mac i starsze karty graficzne**: Naprawiono awarię mniej więcej sekundę po dołączeniu do świata; odległe stworzenia nadal chowają się tam za dalekim terenem, a *Pomijaj zasłonięte* wciąż działa. (#334)
- **Minecraft Comes Alive**: Naprawiono graczy offline pokazywanych ze zwykłym skinem zamiast wybranego modelu osadnika lub własnego modelu gracza; w przypadku graczy, którzy wylogowali się przed twoim dołączeniem, mod musi być też na serwerze. (#341)
- **Valkyrien Skies**: Naprawiono siedzenia, pojazdy i jeźdźców na statku, którzy w oddali unosili się w złym miejscu, z dala od swojego statku. (Minecraft 1.20.1.) (#255)

## 0.16.0 — 2026-11-05

Gracze offline ożywają wokół ciebie, a trzy kolejne mody dalekiego terenu są obsługiwane: Lodistance, Far View i Ecstatic.

### Klient

#### Dodano
- Dodano odpychanie graczy offline z drogi przez wchodzenie w nich; oni nigdy cię nie odpychają, bo istnieją tylko w twojej grze.
- Dodano łowienie ryb przez graczy offline: w pobliżu wody mogą zatrzymać się na brzegu i przez chwilę łowić, tylko jeden naraz na tym samym odcinku brzegu.
- Dodano chronienie się graczy offline przed deszczem: niektórzy idą pod dach lub drzewo, do którego mogą dojść, i czekają tam, aż przestanie, a pozostali zajmują się swoimi sprawami jak zwykle.
- Dodano zbieranie się graczy offline przy ogniu: wieczorem stają przed ogniskiem lub piecem, do którego mogą dojść, każdy w swoim miejscu.
- Dodano rozmowy graczy offline: dwóch stojących blisko siebie może do siebie podejść i przez chwilę porozmawiać twarzą w twarz, nigdy więcej niż dwóch naraz i tylko jedna rozmowa w tej samej okolicy.
- Dodano odwzajemnianie spojrzenia przez graczy offline: odwracają się w twoją stronę, gdy patrzysz na nich z bliska, a ten, który stoi przodem do ciebie, kuca, gdy ty kucasz.

#### Zmiany
- Gracze offline śpią teraz w łóżku, do którego mogą dojść, albo pozostają na nogach, zamiast kłaść się w nocy na ziemi.
- Uproszczone obrazy wysokich łódek i pojazdów, takich jak żaglowce z Shippy Ships, są teraz ostrzejsze, a najwyższe, jak galeon, również je dostają, zamiast być zawsze rysowane jako pełny model, który bardziej obciąża wydajność.
- Odległe stworzenia i gracze obracają się teraz stopniowo pod kąt, pod jakim pokaże ich uproszczony obraz, w miarę zbliżania się do odległości, na której ich zastępuje, zamiast obracać się gwałtownie w chwili zamiany, więc przejście z modelu 3D na obraz jest mniej zauważalne.

#### Poprawki
- Naprawiono graczy offline, którzy wracali do miejsca wylogowania lub stali zupełnie nieruchomo, gdy się oddalisz: teraz spacerują dalej tam, gdzie są, a tam, gdzie nie ma miejsca na spacer, robią kilka kroków, odwracają się lub siadają na chwilę.
- Więcej poprawek i ulepszeń.

#### Zgodność
- **Lodistance**: Dodano obsługę. Odległe stworzenia i gracze chowają się za jego dalekim terenem jak za każdym wzgórzem i wtapiają się w jego mgłę, a odległe stworzenia chodzą po jego powierzchni, tak jak z Voxy i Distant Horizons. (Minecraft 26.3, z OpenGL, bez shaderów.)
- **Far View**: Dodano obsługę. Odległe stworzenia są teraz widoczne i chodzą po jego dalekim terenie oraz chowają się za jego wzgórzami, zamiast znikać poza zasięgiem renderowania, a stworzenia, które rysuje jako bryły między 128 blokami a zasięgiem renderowania, nie są już widoczne dwa razy, jedno na drugim. (Forge i NeoForge, Minecraft od 1.20.1 do 1.21.4.)
- **Ecstatic**: Dodano obsługę. Odległe stworzenia pojawiają się teraz na jego terenie i chodzą po jego powierzchni, zamiast znikać poza zasięgiem renderowania, poprawnie chowają się za jego wzgórzami, pozostają widoczne przed nimi i wtapiają się w jego mgłę. (NeoForge, Minecraft 1.21.1, tryb jednoosobowy; mgła bez shaderów.)
- **Paczki shaderów**: Dodano oświetlanie uproszczonych obrazów przez paczki, które odczytują mapy normalnych, takie jak Photon z włączonym *Normal Mapping*: jedna strona w słońcu, a druga w cieniu, jak ich modele 3D, zamiast wyglądać płasko i ciemniej. Te obrazy zajmują dwa razy więcej pamięci wideo; nowe ustawienie *Oświetlenie shaderów* to wyłącza. (Minecraft 1.21.6 i nowsze.)
- **NeoForge**: Wersje dla Minecraft 1.21.4 i 1.21.11 są teraz publikowane jako beta, więc pojawiają się na CurseForge i w launcherach, które ukrywają wersje alfa.
- **Forge**: Naprawiono celowanie w gracza offline, które nic nie pokazywało: teraz pokazuje jego nazwę i to, kiedy był ostatnio widziany. (Forge, Minecraft od 1.20.1 do 1.20.4.)
- **Bobby**: Naprawiono odległe stworzenia znikające tuż poza odległością, do której wysyła je serwer, na terenie zachowanym przez Bobby, oraz odległych graczy zatrzymujących się nagle, gdy wychodzą poza tę odległość.
- **Shippy Ships**: Naprawiono galeon, który znikał, gdy tylko wyszedł poza zasięg renderowania: teraz pozostaje widoczny w oddali tam, gdzie go zostawiono, jak inne statki tego moda.

## 0.15.0 — 2026-10-31

Zgadnięte stworzenia wypełniają ziemie, których nikt jeszcze nie zbadał, a ustawienia zyskują wpisywane wartości, podgląd odległości w świecie i bezpieczniejsze limity.

### Serwer

#### Dodano
- Dodano stworzenia na niezbadanych ziemiach: serwer pokazuje swoim graczom stworzenia, które świat umieściłby w regionach, których nikt jeszcze nie zbadał, domyślnie do 512 bloków wokół każdego z nich. Są szacowane na podstawie ziarna i na miejscu mogą okazać się inne albo może ich nie być; można to wyłączyć lub zmienić zasięg w ustawieniach serwera.
- Dodano udostępnianie ziarna, domyślnie wyłączone: serwer może udostępniać ziarno świata graczom z modem, aby ich gra sama zgadywała stworzenia w dowolnym miejscu, przez lunetę lub przyciskiem *Zgadnij stworzenia*. Znajomość ziarna zdradza wszystko o świecie.

#### Zmiany
- Serwer udostępnia teraz informację, którzy gracze lecą na elytrach, więc są pokazywani w locie szybowym z dużej odległości.

### Klient

#### Dodano
- Przedstawiamy zgadnięte stworzenia! Regiony, których nikt jeszcze nie zbadał, nie są już puste: Living Horizon szacuje na podstawie ziarna, jakie stworzenia umieściłby tam świat, w granicach *Zasięg render. stworzeń*. To tylko przypuszczenie, na miejscu mogą okazać się inne albo może ich nie być. W trybie jednoosobowym i na serwerach z modem; *Zgadnięte stworzenia* je ukrywa.
- Dodano zgadnięte stworzenia w lunecie: pokazuje zgadnięte stworzenia niezbadanych obszarów tam, gdzie celujesz, niezależnie od odległości. Na serwerze serwer musi udostępniać swoje ziarno.
- Dodano przycisk *Zgadnij stworzenia*, który od razu pokazuje zgadnięte stworzenia w promieniu do 1024 chunków wokół ciebie i zachowuje je na kolejne sesje. Na serwerze serwer musi udostępniać swoje ziarno.
- Dodano skróty w ustawieniach moda do Modrinth, CurseForge, Nexus Mods i oficjalnej strony, obok Discorda.
- Dodano wpisywanie wartości: suwaki kończące się na *Bez limitu* (maksymalne liczby i zasięgi renderowania) przyjmują wartość wpisaną z klawiatury, nawet poza ostatnim krokiem, a strona Sodium również ją pokazuje. Kliknij suwak prawym przyciskiem myszy, aby wpisać dokładną wartość; klawisze strzałek przesuwają każdy suwak krok po kroku.
- Dodano podgląd odległości: najechanie na ustawienie odległości lub jego zmiana pokazuje jego granicę bezpośrednio w świecie, za menu.

#### Zmiany
- *Odległość uproszczenia* można teraz wyłączyć: stworzenia, byty, gracze i ptaki stają się wtedy uproszczonymi obrazami dopiero wtedy, gdy wydają się na ekranie wystarczająco małe.
- *Maks. stworzeń* sięga teraz do 4000 przed *Bez limitu*.
- *Bez limitu* znajduje się teraz na prawym końcu suwaków zasięgu renderowania, za 4000 bloków, a nie na lewym, więc suwaki czyta się od najkrótszej do najdłuższej odległości.
- Gra prosi teraz o potwierdzenie przed ustawieniem na *Bez limitu* liczby stworzeń, bytów lub graczy offline albo zasięgu renderowania, co może mocno obniżyć liczbę klatek na sekundę, a nawet spowodować awarię gry. Na stronie Sodium pytanie pojawia się z *Zastosuj*.
- Żadne ustawienie nie jest już domyślnie bez limitu: *Zasięg render. graczy*, *Zasięg animacji* i *Zasięg render. bytów* kończą się na 4000 bloków, profile *Wysoki* i *Ultra* pokazują najwyżej 1500 i 3000 stworzeń, *Ultra* do 2048 bloków, a ustawienia pozostawione na starych wartościach domyślnych przechodzą na nowe.
- Odlegli gracze lecący na elytrach są teraz pokazywani z rozłożonymi skrzydłami, w prawdziwej pozie lotu, zamiast biec wyprostowani w powietrzu.
- Uproszczone obrazy stworzeń nie są już tworzone od nowa, gdy paczka zasobów zostanie wyłączona i ponownie włączona, a wczytywanie zasobów nie zamraża już gry podczas ich wyszukiwania.
- Bardzo duże stworzenia zachowują teraz pełny model 3D, dopóki wydają się na ekranie duże, zamiast zamieniać się w kanciasty uproszczony obraz.

#### Poprawki
- Naprawiono odległe stworzenia, łącznie ze zgadniętymi, ukrywane na dalekim terenie, jakby nic pod nimi nie było: przez pewien czas po otwarciu świata, wśród tysięcy zgadniętych stworzeń lub gdy Voxy albo Distant Horizons odpowiada z opóźnieniem.
- Naprawiono gracza, który wylogował się na środku wody, a tracił łódkę, gdy się oddalisz: zachowuje ją z bliska i z daleka, a także przy następnej grze.
- Naprawiono gracza, który wylogował się w powietrzu, szybując na elytrach lub spadając, a wracał tam, gdy się oddalisz: odpoczywa na ziemi pod sobą, a z Voxy lub Distant Horizons nawet zanim podejdziesz.
- Naprawiono odległe stworzenia dalej niż *Zasięg animacji* lub mniejsze niż *Min. rozmiar animacji*, które ślizgały się tam i z powrotem z nieruchomymi nogami i drżały: stoją w miejscu i ruszają dalej z miejsca, w którym się zatrzymały, gdy znów są wystarczająco blisko.
- Więcej poprawek i ulepszeń.

#### Zgodność
- **Distant Horizons**: Naprawiono odległe stworzenia, które ostro odcinały się od jego zamglonego krajobrazu: teraz dostają tę samą mgłę co jego teren i zanikają razem z nim. (Bez shaderów.)
- **Ice and Fire**: Smoki, amfitery i hipogryfy mają teraz uproszczone obrazy widziane z dołu i z góry, jak fantomy i samoloty, więc wyglądają poprawnie, gdy przelatują nad tobą lub gdy patrzysz na nie z góry. Naprawiono odległe smoki przedstawiane jako zbliżenie na nogi lub skrzydło: teraz mają całe obrazy w prawdziwym rozmiarze, smoki w różnym wieku nie dzielą już jednego, a węże morskie zachowują model 3D zamiast uciętego obrazu.

## 0.14.0 — 2026-10-29

Łódki, pojazdy i manekiny dostają własne ustawienia i uproszczone obrazy, a lista zmian jest teraz w grze.

### Klient

#### Dodano
- Dodano pojazdy z innych modów, takie jak samoloty z Immersive Aircraft: pozostają teraz widoczne poza zasięgiem renderowania tam, gdzie je zostawiono, tak jak łódki. Pojazdy, którymi się jeździ bez sterowania, takie jak wagoniki, są domyślnie wyłączone i można je włączyć w *Stworzenia i byty...*.
- Dodano własne ustawienia łódek, pojazdów i manekinów, oddzielne od stworzeń: czy są widoczne, ile ich jest i jak daleko. Ich zasięg renderowania jest domyślnie bez limitu.
- Dodano osobne upraszczanie stworzeń i bytów: *Uproszczone byty* to teraz dwie opcje, *Uproszczone stworzenia* i *Uproszczone byty*. Łódki, pojazdy i manekiny również mogą teraz stawać się uproszczonymi obrazami w oddali, także widziane z góry lub z dołu; *Uproszczeni gracze* to teraz niezależna opcja, a ekran obrazów nazywa się teraz *Podgląd obrazów...* i ma kartę dla bytów.
- Dodano listę zmian w grze: nowy przycisk w ustawieniach moda, dostępny też na stronie Sodium, pokazuje, co zmieniło się w każdej wersji, bez wychodzenia z gry.

#### Zmiany
- Dołączenie do serwera bez Living Horizon albo ze zbyt starą lub zbyt nową wersją wyświetla teraz wiadomość na czacie, że odlegli gracze nie będą tam widoczni. Nie pojawia się, jeśli *Pokazuj graczy* jest wyłączone.
- Ekran *Stworzenia i byty...* dzieli teraz stworzenia i pozostałe byty na dwie karty; łódki i pojazdy można tam po prostu pokazać lub ukryć.
- Pokazanie lub ukrycie rodzaju w *Stworzenia i byty...* działa teraz od razu w świecie za menu, bez jego zamykania.
- Ustawienia *Odległe stworzenia i byty* są teraz podzielone na trzy części: *Ogólne*, *Stworzenia* i *Byty*.
- Z *Uproszczonymi graczami* odległy gracz w łódce, wagoniku lub samolocie albo na wesołym ghaście jest teraz poprawnie pokazywany z góry i z dołu, zamiast zawsze z profilu.
- Gracz, który wyloguje się w trakcie lotu, zostaje teraz w powietrzu w swoim samolocie, który unosi się w miejscu lub krąży, zależnie od tego, czy stał, czy się poruszał.
- Ekran *Podgląd obrazów* pokazuje teraz, skąd pochodzi każdy obraz (udostępniony, wzięty z wcześniejszej sesji, nowy lub niezapisany), a także kiedy i w którym świecie powstał.
- Koty, wilki i papugi, którym kazano usiąść, siedzą teraz także w oddali, zamiast wstawać i odchodzić.

#### Poprawki
- Naprawiono awarię przy otwieraniu *Stworzenia i byty...* z ekranu tytułowego. (Minecraft 26.x.)
- Naprawiono odległe pojazdy i stworzenia z niektórych modów, takie jak samoloty z Immersive Aircraft, które na chwilę robiły się czarne, gdy się zbliżasz.
- Naprawiono wierzchowca lub pojazd odległego gracza, na przykład samolot z moda, pojawiający się drugi raz obok niego.
- Więcej poprawek i ulepszeń.

## 0.13.0 — 2026-10-28

Każde stworzenie żyje teraz domyślnie na horyzoncie, fantomy i ghasty tam latają, a gra działa płynniej z odległymi stworzeniami.

### Klient

#### Zmiany
- Living Horizon oblicza teraz w tle, gdzie mogą chodzić odległe stworzenia i gracze offline, bez spowalniania gry.
- Odległe fantomy krążą teraz po niebie, a ghasty powoli dryfują, zamiast wisieć nieruchomo w powietrzu.
- Jako uproszczone obrazy fantomy i ghasty są teraz pokazywane także z dołu i z góry, jak ptaki, a nie tylko z boku.
- Gra nie traci już czasu na każde odległe stworzenie w każdej klatce. (Vulkan w Minecraft 26.2 i nowszych, Distant Horizons w Minecraft 26.3.)
- Potwory, nietoperze, ryby i wszystkie inne stworzenia są teraz domyślnie pokazywane w oddali i wędrują jak zwierzęta; endermany pozostają na przykład widoczne w całym Endzie. Ukryte przez ciebie stworzenia pozostają ukryte.

#### Poprawki
- Naprawiono przyciski na dole ekranu *Odległe stworzenia i byty* nachodzące na siebie; *Przywróć domyślne* jest znów po lewej stronie *Gotowe*. (Minecraft 1.20.1.)
- Więcej poprawek i ulepszeń.

#### Zgodność
- **Voxy i Distant Horizons**: Gra mniej czeka na sterownik graficzny w każdej klatce, gdy odległe stworzenia są pokazywane na ich terenie. Zysk jest największy na kartach NVIDIA z włączoną *Optymalizacją wątkową*.
- **Distant Horizons**: Naprawiono zawieszanie się gry na dobre, gdy przechodzisz przez portal lub opuszczasz świat.

## 0.12.1 — 2026-10-27

### Klient

#### Poprawki
- Naprawiono podpowiadanie graczom `/livinghorizon benchmark`: służy wyłącznie do testowania moda.
- Więcej poprawek i ulepszeń.

## 0.12.0 — 2026-10-23

Właściciele serwerów wybierają teraz, co udostępnia Living Horizon, a odległe tłumy kosztują znacznie mniej dzięki nowemu *Rozmiarowi uproszczenia*.

### Serwer

#### Dodano
- Dodano ustawienia serwera: wybierz, co udostępnia Living Horizon (graczy online, graczy offline i stworzenia), do jakiej odległości, w razie potrzeby tylko między członkami drużyny, oraz których graczy lub wymiarów nigdy nie udostępniać. Znajdują się w `config/livinghorizon-server.json` i zaczynają działać w ciągu kilku sekund, bez restartu.

#### Poprawki
- Naprawiono graczy w trybie widza lub pod wpływem niewidzialności, widocznych dla innych w oddali i tam, gdzie się wylogowali.

#### Zgodność
- **Forge**: Naprawiono wyrzucanie graczy z modem z serwera Forge, który też go ma, z komunikatem „mismatched mod channel list”. (Forge 1.20.2 i nowsze.)

### Klient

#### Dodano
- Dodano przycisk Discorda w ustawieniach moda, dostępny też na stronie Sodium, aby jednym kliknięciem dołączyć do Discorda Living Horizon i zadać pytanie lub zgłosić problem.
- Dodano wersję Living Horizon na ekranach ustawień i w panelu debugowania, co przydaje się w zgłoszeniu błędu.
- Dodano *Rozmiar uproszczenia*: odległe stworzenia, gracze i ptaki stają się uproszczonymi obrazami, gdy tylko wydają się na ekranie mniejsze niż ustalony rozmiar (domyślnie 10 pikseli), nawet bliżej niż *Odległość uproszczenia*. To, co ledwo widać, rysuje się znacznie mniejszym kosztem.

#### Zmiany
- *Pomijaj zasłonięte* obciąża grę znacznie mniej, gdy na ekranie jest wiele odległych stworzeń i graczy, a Living Horizon wykonuje mniej pracy w tle.
- Wersje Fabric, Quilt i NeoForge dla Minecraft 1.21 i 1.21.1 są teraz publikowane jako beta, więc pojawiają się na CurseForge i w launcherach, które ukrywają wersje alfa.
- Odległe stworzenia, gracze i ptaki wymagają teraz od gry znacznie mniej pamięci w każdej klatce, co ogranicza przycięcia.
- Ptaki za tobą lub zbyt małe, by je zobaczyć, nie są już rysowane.

#### Poprawki
- Naprawiono odległe stworzenia unoszące się w pustce, rysowane tam, gdzie pod nimi nie było jeszcze widać terenu, czy to gry, Voxy, czy Distant Horizons.
- Więcej poprawek i ulepszeń.

#### Zgodność
- **Forge**: Naprawiono światy jednoosobowe zamykające się zaraz po otwarciu z komunikatem „mismatched mod channel list”. (Forge 1.20.2 i nowsze.)
- **Distant Horizons**: Naprawiono odległe stworzenia, które w trybie jednoosobowym znikały lub przestawały chodzić na jego wzgórzach i górach.

## 0.11.0 — 2026-10-22

Benchmark do mierzenia, ile kosztuje mod, i bezpieczniejsze zapisy na serwerze i u gracza.

### Serwer

#### Zmiany
- Serwer poświęca mniej czasu na wybieranie skinów i wierzchowców do wysłania każdemu graczowi i wysyła długie listy graczy offline w kilku częściach, zamiast w jednej wiadomości zbyt dużej dla gry.
- Na serwerze z tą wersją gracze również jej potrzebują, aby widzieć odległych graczy.

#### Poprawki
- Naprawiono nadpisywanie `livinghorizon-positions.dat`, gdy serwer nie może go odczytać: jest teraz zachowywany jako `livinghorizon-positions.dat.bad`, a konsola to zgłasza.

### Klient

#### Dodano
- Dodano polecenie `/livinghorizon benchmark`: mierzy, ile kosztuje każda część moda w twoim świecie, i tworzy raport do dołączenia do zgłoszenia błędu.
- Dodano `/livinghorizon benchmark world`: tworzy zawsze taki sam świat testowy, wypełniony stworzeniami i graczami offline, aby pomiary można było porównywać między kolejnymi uruchomieniami. Twój własny świat pozostaje nietknięty.
- Dodano *Maks. offline*: ogranicza, ilu graczy offline jest widocznych naraz, najpierw najbliżsi (domyślnie 256). Pozostali pojawiają się ponownie, gdy się zbliżysz.

#### Zmiany
- Gdy mod na serwerze jest zbyt stary lub zbyt nowy w stosunku do twojego, dziennik podaje teraz, który zaktualizować, zamiast twierdzić, że serwer nie ma moda.
- Pokazywanie graczy offline w oddali mniej kosztuje, a ci ukryci za wzgórzami nie są już rysowani.

#### Poprawki
- Naprawiono graczy offline pokazywanych dalej niż *Zasięg render. graczy*.
- Naprawiono odległe manekiny zamieniające się w Alex zamiast zachowywać skin, który noszą z bliska, czy to gracza, czy z paczki zasobów. (Minecraft 1.21.9 i nowsze.)
- Naprawiono peleryny odległych manekinów sterczące w powietrzu zamiast zwisać tak jak z bliska. (Minecraft 1.21.9 i nowsze.)
- Naprawiono czyszczenie pliku `livinghorizon.json` przez błąd przy jego ręcznej edycji: jest teraz zachowywany jako `livinghorizon.json.bad`, a dziennik to zgłasza.
- Naprawiono uszkadzanie plików zapamiętanych stworzeń (tych, które Living Horizon nadal pokazuje w oddali) i graczy offline, gdy gra zamknie się podczas zapisu. Uszkodzony plik jest zachowywany jako `.bad`, zamiast zostać opróżniony.
- Naprawiono przycięcia gry przy dołączaniu do serwera z wieloma graczami offline.
- Naprawiono uszkodzony zapisany uproszczony obraz, który mógł wyczerpać pamięć gry: jest teraz po prostu tworzony od nowa.
- Naprawiono graczy online i offline w wymiarze z moda, takim jak Aether, pokazywanych w innym, takim jak Twilight Forest. Na serwerze sam serwer również potrzebuje tej wersji.
- Więcej poprawek i ulepszeń.

#### Zgodność
- **Photon i Distant Horizons**: Naprawiono wodę, która z włączonym *Ukrywaj za terenem* odsłaniała swoje gołe, zacienione dno, gdy w polu widzenia jest odległe stworzenie lub gracz. (Minecraft 26.3.)
- **Oculus**: Naprawiono odległe stworzenia znikające za terenem Distant Horizons z paczką shaderów, co nasilało się wraz ze wzrostem zasięgu renderowania. (Forge.)
- **Entity Culling**: Naprawiono odległe stworzenia i graczy kręcących bardzo szybko głowami, z samym Entity Culling lub razem z Chloride.
- **Voxy**: Naprawiono odległe stworzenia na jego terenie, które powyżej pewnej odległości bledły do koloru mgły; teraz dostają tę samą mgłę co otaczający je krajobraz. (Bez shaderów.)

## 0.10.0 — 2026-10-20

Przedstawiamy Living Horizon na serwerach: każdy gracz, każde stworzenie i każdy gracz offline udostępniani w dowolnej odległości.

### Serwer

#### Dodano
- Przedstawiamy Living Horizon na serwerach! Umieść plik jar w folderze `mods` serwera (Fabric, Quilt, NeoForge lub Forge, a na Fabric i Quilt także Fabric API). Nie wymaga konfiguracji i zastępuje paczkę danych.
- Dodano udostępnianie graczy na bieżąco: serwer wysyła pozycję każdego gracza pięć razy na sekundę graczom z modem, razem z jego skinem, zbroją, trzymanymi przedmiotami i wierzchowcem.
- Dodano udostępnianie stworzeń: serwer wysyła stworzenia w promieniu 2048 bloków od każdego gracza, nawet te, których ten gracz nigdy nie spotkał (zwierzęta, osadników, golemy, otuszki i łódki), z ich siodłem, uprzężą, zbroją lub skrzynią.
- Dodano udostępnianie graczy offline: serwer zapamiętuje, gdzie każdy gracz się wylogował, jak wyglądał, jego wierzchowca i czas wyjścia, i przekazuje to wszystkim, także graczom, którzy dołączą później.
- Dodano graczy sprzed instalacji: przy pierwszym uruchomieniu serwer odnajduje graczy, których świat już znał, i pokazuje ich jako graczy offline tam, gdzie odeszli, z ich wyposażeniem.
- Dodano zapisywanie razem ze światem: wszystko jest przechowywane w `livinghorizon-positions.dat`, w folderze świata. Stworzenie zostaje zapomniane, gdy jego chunk się wczyta, a jego już tam nie ma.
- Dodano światy w LAN: świat udostępniony w LAN udostępnia wszystko przez grę gospodarza, bez instalowania czegokolwiek więcej.
- Gracze bez moda nadal mogą dołączać; serwer po prostu nic im nie wysyła.
- Aktualizuj moda zarówno na serwerze, jak i w grach graczy: gra, która nie rozumie wiadomości serwera, ignoruje je.
- Prywatność: serwer udostępnia pozycję każdego gracza wszystkim graczom z modem, niezależnie od odległości. Pamiętaj, aby poinformować o tym swoich graczy.
- Paczka danych nie jest już używana: usuń ją z folderu `datapacks` świata. Współrzędne nie przechodzą już przez tablicę wyników, więc nie pojawiają się już w wynikach ani na pasku bocznym.

#### Poprawki
- Naprawiono graczy wciąż obecnych na serwerze lub w świecie w LAN, którzy znikali, gdy się zamyka: teraz zostają tam, gdzie byli, jako gracze offline.

### Klient

#### Dodano
- Dodano każdego gracza w dowolnej odległości: na serwerze z modem widzisz teraz wszystkich innych graczy, gdziekolwiek są, z ich skinem, zbroją, trzymanymi przedmiotami i wierzchowcem.
- Dodano stworzenia, których nigdy nie spotkano: na serwerze z modem odległe stworzenia pojawiają się od razu, nawet te, których nigdy nie widziano z bliska, z ich siodłem, uprzężą, zbroją lub skrzynią.
- Dodano graczy offline widocznych od razu po dołączeniu: widzisz ich tam, gdzie odeszli, z ich wyglądem i wierzchowcem, nawet jeśli wyszli przed twoim przybyciem.
- Dodano graczy offline w trybie jednoosobowym: gracze twojego świata pojawiają się od razu po jego otwarciu, także ci sprzed instalacji moda.
- Odległe stworzenia i gracze offline pojawiają się teraz, gdy tylko dołączysz, a nie kilka sekund później.
- Nadal możesz dołączać do serwerów bez moda: widoczne są tam tylko stworzenia, które już wcześniej napotkano, bez odległych graczy, a dziennik raz o tym wspomina.

#### Zmiany
- Odlegli gracze są teraz umieszczani wyłącznie na podstawie pozycji udostępnianych przez serwer. Szacowanie z paska nawigacyjnego zniknęło, razem z ustawieniem *Czas utraty gracza*.

#### Poprawki
- Naprawiono odległego gracza lecącego na wesołym ghaście, który miał obok siebie drugiego ghasta, oraz tego, który leciał na nim już w chwili twojego dołączenia, a unosił się w powietrzu.
- Naprawiono wesołego ghasta, który pojawiał się znów tam, gdzie go dosiadł po raz pierwszy, i wracał lotem, gdy zsiądzie z niego odległy jeździec: teraz zostaje tam, gdzie go zostawiono.
- Naprawiono odległego gracza, który po zmianie skina zachowywał stary w oddali.
- Naprawiono gracza, który wyloguje się w łódce, siedzącego bokiem zamiast być zwróconym w tę samą stronę co łódka.
- Naprawiono odległego gracza jadącego konno, który zapadał się w konia lub siedział na jego zadzie, jako pełny model lub uproszczony obraz.
- Naprawiono gracza, który wyloguje się na koniu, zostawiającego kopię konia obok tego, na którym siedzi.
- Więcej poprawek i ulepszeń.

#### Zgodność
- **Mod Menu**: Naprawiono wyszarzone przyciski Website i Issues na stronie moda. (Fabric.)

## 0.9.0 — 2026-10-19

### Poprawki
- Naprawiono graczy, którzy wylogowali się podczas pływania, a stali w wodzie: teraz czekają na najbliższym brzegu albo wiosłują w łódce, jeśli brzeg jest dalej niż 10 bloków.
- Naprawiono wodę, która stawała się przezroczysta wokół graczy offline wiosłujących w łódce z paczką shaderów taką jak Photon i znikała w dużym kwadracie wokół odległych łódek.
- Naprawiono graczy offline wiosłujących w oddali, którzy podczas tworzenia ich uproszczonego obrazu wyglądali, jakby stali bez łódki.
- Więcej poprawek i ulepszeń.

## 0.8.0 — 2026-10-18

Gracze offline jeżdżą na swoich wierzchowcach, odlegli gracze dostają własne ustawienie, a Living Horizon mówi teraz w 12 kolejnych językach.

### Dodano
- Dodano *Uproszczonych graczy*, ustawienie pozwalające zachować odległych graczy jako pełne modele 3D, podczas gdy odległe stworzenia nadal stają się uproszczonymi obrazami.
- Dodano 12 języków: niemiecki, hiszpański, włoski, portugalski (Brazylia), polski, turecki, rosyjski, ukraiński, chiński uproszczony i tradycyjny, japoński i koreański.
- Dodano wierzchowce graczy offline: gracz, który wylogował się na koniu, w łódce lub na wesołym ghaście, nadal na nim jeździ w okolicy miejsca, w którym odszedł.
- Dodano kontrolę pamięci wideo: ekran *Uproszczone byty...* pokazuje, ile pamięci wideo zajmują obrazy stworzeń i graczy, a dwa nowe ustawienia określają limit dla każdego z nich.

### Zmiany
- Każde ustawienie ma teraz jaśniejszą nazwę i opis, w stylu opcji samego Minecrafta, a suwaki odległości zajmują całą szerokość ekranu.
- Gracze offline chodzą teraz po małej pętli wokół miejsca, w którym odeszli, a w oddali stają się uproszczonymi obrazami jak gracze online, czy to stojąc, siedząc, leżąc, czy w łóżku.
- W oddali gracz jadący na koniu, w łódce, w wagoniku lub na dowolnym innym wierzchowcu tworzy teraz z nim jeden uproszczony obraz, znacznie lżejszy niż dwa pełne modele.
- Powyżej około stu odległych graczy kolejni też stają się teraz uproszczonymi obrazami, zamiast pozostawać pełnymi modelami.

### Poprawki
- Naprawiono odległe stworzenia prześwitujące przez wzgórza, także te Voxy i Distant Horizons, po zmianie rozmiaru okna gry.
- Więcej poprawek i ulepszeń.

### Zgodność
- **Sodium**: Dodano ustawienia Living Horizon w *Ustawieniach graficznych* Sodium, na własnych stronach. (Sodium 0.8 i nowsze.)
- **Distant Horizons**: Naprawiono odległych graczy, graczy offline i szlamy znikające pod jego terenem. (Minecraft 26.1 i nowsze.)
- **Distant Horizons**: Naprawiono jego teren wcinający się w stworzenia i graczy stojących przed nim. (Minecraft 26.1 i nowsze.)
- **Distant Horizons**: Naprawiono odległe stworzenia migoczące i jego teren falujący przed nimi przy każdym kroku z włączoną animacją chodzenia. (Minecraft 26.1 i nowsze.)

## 0.7.0 — 2026-10-17

Gracze offline ożywają w okolicy miejsca, w którym odeszli, a ptaki stają się małymi modelami 3D.

### Dodano
- Przedstawiamy żywych graczy offline! Spacerują, siadają, przyglądają się skrzyniom i stanowiskom pracy, w nocy chodzą spać i unoszą tarczę, gdy ktoś ich uderzy lub zbliżają się potwory; zawsze pozostają na ziemi, spadają, jeśli zniszczysz blok pod nimi, i wychodzą na powierzchnię, jeśli ich zakopiesz.
- Dodano dopisek *(offline)* po nazwach graczy offline, a spojrzenie na któregoś z bliska pokazuje, kiedy był ostatnio widziany. Ich nazwy albo samych graczy offline można ukryć w ustawieniach.
- Dodano ptaki 3D: małe modele jak stworzenia Minecrafta, które machają skrzydłami, stoją na nogach, gdy przysiądą, i stają się uproszczonymi obrazami w oddali. Ustawienie *Styl ptaków* przywraca dawne ptaki 2D.
- Hmm… Chyba coś mignęło mi na niebie. 😉

### Zmiany
- Odległe szlamy, kostki magmy i króliki poruszają się teraz skokami, zamiast się ślizgać; szlamy spłaszczają się przy lądowaniu, a kury machają skrzydłami, schodząc o blok w dół.
- Kaczki odlatują teraz razem, gdy się zbliżasz, i lądują dalej na wodzie, zamiast odlatywać na dobre.

### Poprawki
- Naprawiono odległe stworzenia oglądane przez lunetę, które zastygały: teraz są liczone w powiększonym rozmiarze dla *Min. rozmiar animacji* i nadal chodzą, gdy wydają się duże.
- Naprawiono odległe stworzenia obracające się w miejscu po otwarciu świata, zamiast od początku chodzić i się paść.
- Naprawiono sikory, rudziki i kaczki miotające się tam i z powrotem, unoszące się w powietrzu, stojące w liściach lub pływające po suchym lądzie. Kaczki pływają teraz po swoim stawie, zamiast pojawiać się tuż obok ciebie tylko po to, by odlecieć, a rudziki i sikory częściej skaczą i rzadziej odlatują.
- Więcej poprawek i ulepszeń.

### Zgodność
- **Forge, NeoForge i Quilt**: Naprawiono niewłaściwą licencję Living Horizon na liście modów.

## 0.6.0 — 2026-10-15

Uproszczone obrazy odległych stworzeń są teraz zachowywane między sesjami, a Living Horizon ma nową ikonę.

### Dodano
- Dodano zapisywanie uproszczonych obrazów odległych stworzeń na dysku, używanych ponownie między sesjami; są tworzone od nowa tylko po zmianie paczek zasobów, modów lub wersji gry.

### Zmiany
- Living Horizon ma nową ikonę w stylu pixel art: Steve na pierwszym planie, otoczony stworzeniami, osadnikami, graczami i ptakami aż po góry.
- W trybie jednoosobowym odległe stworzenia znacznie rzadziej teleportują się lub pędzą w inne miejsce, gdy wracasz: podążają za prawdziwymi stworzeniami, dopóki gra je porusza, i znikają, gdy te zginą.

### Poprawki
- Naprawiono dwa stworzenia o tej samej nazwie, takie jak osadnicy w różnych strojach, które migotały, zamieniając się miejscami na ekranie *Uproszczone byty*.
- Naprawiono cienkie ciemne linie i czarne plamki wzdłuż górnej lub dolnej krawędzi uproszczonych obrazów odległych stworzeń oraz długie stworzenia, takie jak konie i niuchacze, ucinane przy pysku lub ogonie.
- Naprawiono spowalnianie gry z uproszczonymi obrazami: te same stworzenia nie są już rysowane w kółko, a podobne do siebie dzielą jeden obraz.
- Więcej poprawek i ulepszeń.

### Zgodność
- **GeckoLib**: Naprawiono awarię świata kilka sekund po wczytaniu, gdy w oddali pojawiło się stworzenie z moda korzystającego z GeckoLib. Te stworzenia nie są jeszcze pokazywane w oddali. (Minecraft od 1.21.2 do 1.21.8.)

## 0.5.0 — 2026-10-13

Uproszczone obrazy bardzo odległych stworzeń i graczy trafiają do Minecraft od 1.20.1 do 1.21.8.

### Dodano
- Dodano *Uproszczone byty* także w tych wersjach: bardzo odległe stworzenia i gracze mogą być pokazywani jako uproszczone obrazy, co znacznie odciąża komputer. (Minecraft od 1.20.1 do 1.21.8.)

### Poprawki
- Naprawiono awarię przy otwieraniu ekranu *Uproszczone byty*. (Minecraft 1.21.8 i starsze.)
- Naprawiono stworzenia, które były wokół ciebie w chwili dołączenia do świata, a nie pojawiały się na horyzoncie, gdzie widać było tylko te spotkane później.
- Więcej poprawek i ulepszeń.

### Zgodność
- **Forge**: Naprawiono awarię przy uruchamianiu z zainstalowanym modem. (Minecraft od 1.20.1 do 1.20.4.)

## 0.4.2 — 2026-10-12

### Poprawki
- Naprawiono stworzenie, które przemieszcza się poza twój zasięg renderowania, a znikało na chwilę lub odwracało się w inną stronę.
- Więcej poprawek i ulepszeń.

### Zgodność
- **Voxy i Distant Horizons**: Naprawiono ubranie osadnika, trzymany przedmiot czy zewnętrzną warstwę szlamu prześwitujące przez ich wzgórza, gdy reszta stworzenia jest ukryta. (Minecraft 1.21.9 i nowsze, z Distant Horizons albo z Voxy i shaderami.)

## 0.4.1 — 2026-10-11

### Zgodność
- **Paczki shaderów**: Naprawiono odległe stworzenia pokazywane jako uproszczone obrazy, które były zbyt ciemne z paczkami shaderów Iris, takimi jak Photon czy Complementary; teraz są oświetlane przez słońce jak pełne modele.
- **Photon z Voxy**: Naprawiono cień terenu za nimi widoczny na odległych stworzeniach; woda Voxy znów wygląda tak, jak powinna.
- **Voxy i Distant Horizons**: Naprawiono odległe stworzenia prześwitujące przez ich wzgórza. (Minecraft 26.1; Minecraft 26.2 i nowsze z shaderami, także ze starszymi wersjami Iris; Minecraft 26.3 z zainstalowanym Iris.)
- **Voxy**: Naprawiono obsługę Voxy 0.2.18: odległe stworzenia znów stoją na jego terenie i nie prześwitują już przez jego wzgórza.
- **Distant Horizons**: Naprawiono odległe stworzenia ukrywane przez wzgórza, które nie znajdują się przed nimi. (Ze skalowaniem TAAU w Photonie.)

## 0.4.0 — 2026-10-10

Profile jakości, ustawienia animacji i automatyczny pierwszy skan sprawiają, że horyzont łatwiej ustawić i tętni życiem od samego początku.

### Dodano
- Dodano automatyczny pierwszy skan: gdy pierwszy raz wchodzisz do świata w trybie jednoosobowym, Living Horizon od razu szuka stworzeń w promieniu 32 chunków, aby horyzont tętnił życiem od samego początku. Promień skanu ustawia się teraz w chunkach, tak jak zasięg renderowania.
- Dodano dwa suwaki animacji, które zatrzymują animację odległych stworzeń zbyt małych na ekranie lub zbyt dalekich, aby poprawić wydajność.
- Dodano profile jakości: Niski, Normalny, Wysoki i Ultra jednym kliknięciem ustalają, ile odległych stworzeń i ptaków widzisz i jak daleko. Wysoki i Ultra są przeznaczone dla mocnych komputerów.

### Poprawki
- Naprawiono odległe stworzenia, które bez shaderów na chwilę robiły się czarne, głównie w locie.
- Więcej poprawek i ulepszeń.

## 0.3.2 — 2026-10-09

### Zgodność
- **Voxy i Photon**: Naprawiono odległe stworzenia ukrywane przez niewłaściwe wzgórza ze skalowaniem TAAU w Photonie.

## 0.3.1 — 2026-10-08

### Zgodność
- **Voxy i Distant Horizons**: Naprawiono odległe stworzenia prześwitujące przez ich wzgórza zamiast chować się za nimi, tak jak w nowszych wersjach. (Minecraft od 1.20 do 1.21.4.)
- **Distant Horizons**: Dodano obsługę Distant Horizons 2.3 i nowszych, a nie tylko najnowszej wersji.

## 0.3.0 — 2026-10-07

Odległe stworzenia chowają się teraz za wzgórzami także z rendererem Vulkan w grze.

### Dodano
- Dodano obsługę Vulkana: z rendererem Vulkan w grze odległe stworzenia również chowają się za wzgórzami, także za terenem Distant Horizons.

### Zgodność
- **Distant Horizons**: Naprawiono odległe stworzenia zanikające w jego terenie bez shaderów.
- **Distant Horizons**: Naprawiono smugi, które pojawiały się tam, gdzie kończy się zwykły zasięg renderowania.

## 0.2.0 — 2026-10-07

Pierwsze wydanie Living Horizon: stworzenia, gracze i ptaki żyją dalej na horyzoncie, poza twoim zasięgiem renderowania.

### Dodano
- Przedstawiamy odległe stworzenia! Zwierzęta, osadnicy i golemy żyją dalej na horyzoncie, poza twoim zasięgiem renderowania, pasąc się i wędrując.
- Dodano odległych graczy: inni gracze dalej chodzą w oddali, ze swoim skinem, zbroją i wierzchowcem, a gracze, którzy się wylogują, śpią tam, gdzie odeszli.
- Dodano ptaki: stada, gęsi lecące kluczem, mewy nad wybrzeżem i nietoperze nocą ożywiają niebo.
- Dodano ukrywanie odległych stworzeń za wzgórzami: nie są rysowane, dzięki czemu gra działa płynnie.
- Dodano uproszczone obrazy bardzo odległych stworzeń i graczy, znacznie lżejsze do rysowania, gdy jest ich wiele. Domyślnie wyłączone.
- Dodano skan otoczenia: w trybie jednoosobowym odczytuje stworzenia z chunków wokół ciebie, aby od razu pojawiły się na horyzoncie, bez konieczności wcześniejszego spotkania.
- Dodano ekran ustawień: przycisk *Living Horizon...* w menu Ustawienia otwiera ustawienia moda, ze światem wciąż widocznym w tle, a jeden przycisk przywraca wartości domyślne.
- Dodano logo Living Horizon na liście modów i na liście paczek danych.

### Zgodność
- **Distant Horizons**: Dodano obsługę, tak samo jak Voxy.
- **Quilt, NeoForge i Forge**: Dodano obsługę, od Minecraft 1.20 do 26.3.
