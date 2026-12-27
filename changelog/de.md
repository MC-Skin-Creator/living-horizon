# Living Horizon — Änderungsprotokoll

## Nächste Version

## 0.24.0 — 2026-12-27

### Server

#### Hinzugefügt
- Offline-Spieler auf der Ortungsleiste von Spielern mit der Mod hinzugefügt. Serverbetreiber können das mit `offlineInLocatorBar` in `config/livinghorizon-server.json` abschalten, und niemand wird gezeigt, wo die Spielregel für die Ortungsleiste aus ist. (Minecraft 1.21.6 und neuer.) (#572)

#### Behoben
- Fehler behoben, bei dem gerade gestorbene Spieler bis zu ihrem Wiedereinstieg stehend dort angezeigt wurden, wo sie gefallen waren. (#548)
- Fehler behoben, bei dem ferne Füchse, Frösche, Wölfe, Kühe, Schweine und Hühner, die der Server teilt, in ihrem üblichen Aussehen statt dem ihres Bioms erschienen. (#571)

### Client

#### Hinzugefügt
- Neu: *Sanftes Erscheinen*: Ferne Kreaturen erscheinen und verschwinden nach und nach statt auf einen Schlag, wenn sie in ihre Sichtweite kommen oder sie verlassen. Standardmäßig an, unter *Allgemein*, für vereinfachte Kreaturen; durch ein Fernrohr erscheinen sie weiterhin auf einen Schlag. (#573)
- Unterstützung für Minecraft 26.4.1 hinzugefügt, mit Fabric, NeoForge und Forge. (#555)
- Die nächsten Offline-Spieler auf der Ortungsleiste hinzugefügt, als hohler Ring, wo Online-Spieler ein voller Punkt sind, mit *Offline in Ortungsleiste* zum Abschalten. Die Leiste erscheint jetzt auch, wenn sonst niemand online ist. Auf einem Server ohne die Mod oder mit einer älteren Version erscheinen sie nur, wenn die Leiste schon zu sehen ist. (Minecraft 1.21.6 und neuer.) (#572)
- Ihre Bildrate steht jetzt in der Ecke der Mod-Einstellungen, damit Sie sehen, was jede kostet. (#558)
- *Ziel-FPS* hinzugefügt, standardmäßig aus: Wählen Sie eine Bildrate, und die Mod zeichnet mehr ferne Kreaturen, Objekte, Spieler und Vögel, und weiter weg, solange das Spiel mitkommt, und weniger, wenn es langsamer läuft. Die Einstellungen zeigen es live, und Ihre gelten wieder, sobald Sie es ausschalten. (#558)
- Neu: der freie Grafikspeicher Ihrer Grafikkarte, immer sichtbar über den Einstellungen, mit dem ungefähren Bedarf der vereinfachten Bilder bei den gewählten Einstellungen und einer Fehlermeldung, wenn er voll ist oder diese Einstellungen mehr belegen können, als übrig ist. Nicht jede Grafikkarte sagt, wie viel frei ist. (#558)
- Eine Willkommensnachricht beim ersten Öffnen der Einstellungen der Mod hinzugefügt, mit einem Link zum Discord-Server, um eine Frage zu stellen, ein Problem zu melden oder die Mod zu verbessern. (#537)

#### Geändert
- Große Mengen entfernter Kreaturen beanspruchen deutlich weniger Zeit des Spiels, ob sie außerhalb des Sichtfelds, hinter Hügeln verborgen oder stillstehend sind. Mit *Erratene Kreaturen* und einer großen *Kreaturen‐Sichtweite* ruckelt das Spiel außerdem nicht mehr jede Sekunde leicht. (#531)
- Erratene Kreaturen haben jetzt das Aussehen des Bioms, in dem sie stehen: Füchse, Frösche, Wölfe (Minecraft 1.20.6 und neuer), Kühe, Schweine und Hühner (Minecraft 1.21.5 und neuer). (#571)
- Erratene Kreaturen laufen jetzt zu den echten Kreaturen, wenn du näher kommst, statt zu verschwinden, sobald die echten erscheinen. Gibt es mehr von ihnen als echte, schließen sich die überzähligen den echten Kreaturen ihrer Art in der Nähe an oder verschwinden. (#571)
- *Verdeckte auslassen* belastet die Bildrate weniger, vor allem ohne Voxy, Distant Horizons oder eine andere Mod für fernes Gelände. (Mit OpenGL.) (#549)
- Der Bildschirm *Vereinfachte Bilder* sieht neu aus: Suchen Sie eine Figur, drehen Sie sie mit der Maus, um sie von jeder Seite zu sehen, und sehen Sie sich jedes ihrer Bilder an. Er öffnet sich auch über *Debug‐Optionen*. (#558)
- Der Blick durch ein Fernrohr verwandelt ferne Kreaturen nicht mehr zurück in vollständige 3D-Modelle: *Vereinfachungsweite* und *Vereinfachungsgröße* gelten dort nun wie überall sonst. (#565)
- Der Grafikspeicher der vereinfachten Bilder richtet sich jetzt danach, wie viel auf Ihrer Grafikkarte frei ist, und ein Teil wird zurückgegeben, wenn er knapp wird. Schalten Sie *Bilderspeicher automatisch* aus, um ihn selbst festzulegen; bereits geänderte Werte bleiben erhalten. (#558)

#### Behoben
- Fehler behoben, bei dem ferne Boote für jeden Spieler an Bord einmal gezeichnet wurden oder sich drehten, wenn sich ein Spieler darin umsah. (#548)
- Fehler behoben, bei dem kurz eine stehende Kopie einer Kreatur nahe der Stelle erschien, an der sie gerade gestorben war. (#548)
- Fehler behoben, bei dem *Kreaturen erraten* auf einem Server, der seinen Startwert teilt, nie fertig wurde und bis zum erneuten Beitreten keine Kreaturen mehr erraten wurden. (#571)
- Entfernte Kreaturen schwebten innerhalb der Sichtweite am Himmel, wo das Gelände noch nicht geladen ist. Das ist behoben. (#571)
- Fehler behoben, bei dem Kreaturen jenseits der *Kreaturen‐Sichtweite* weiterhin als vereinfachte Bilder gezeichnet wurden, solange der Server sie sendete. (#573)
- Fehler behoben, bei dem ferne Kreaturen als vollständige 3D-Modelle erschienen, während ihre vereinfachten Bilder erstellt wurden, was das Spiel bei Tausenden von ihnen verlangsamte, mit oder ohne Shader. Sie erscheinen nun, sobald ihr Bild fertig ist. (#565)
- Fehler behoben, bei dem laufende Kreaturen in Oktaeder-Bildern von oben gesehen bei jedem Schritt gestreckt oder abgeschnitten wirkten, mit *Animierte Bilder* an. Ihr Gang braucht etwas mehr Videospeicher. (#532)
- Behoben, dass *Kreaturen‐Sichtweite* und *Max. Kreaturen* im Einzelspieler erst nach dem Schließen der Einstellungen mehr Kreaturen zeigten. (#558)
- Fehler behoben, bei dem die Augen von Endermen auf Oktaeder-Bildern größer und heller wirkten als auf ihren 3D-Modellen. (Ohne Shader.) (#544)
- Dunkler Rand um Schleime und andere durchscheinende Teile vereinfachter Bilder behoben. (#544)
- Fehler behoben, bei dem vereinfachte Bilder ferner Dorfbewohner manchmal die Kleidung ihres Bioms oder Berufs verloren. (Minecraft 1.21.9 und neuer.) (#514)
- Fehler behoben, bei dem der Blick durch ein Fernrohr Tausende ferne Kreaturen rund um den gezeigten Ausschnitt zeichnen ließ, was das Spiel verlangsamte. (#565)
- Weitere Fehlerbehebungen und Verbesserungen.

#### Kompatibilität
- **Shaderpakete**: Fehler behoben, bei dem ferne Kreaturen weiterhin ihr 3D-Modell behielten, wenn Tausende zu sehen waren und *Vereinfachte Kreaturen* auf *Oktaeder* stand. Ihre Bilder können in solchen Mengen nun etwas weniger scharf sein und bis zu 256 MB Grafikspeicher belegen. (#565)
- **Distant Horizons**: Neu: Unterstützung für Version 3.5 und ihre viel größere Sichtweite: Mit *Nur über Gelände* bleiben ferne Kreaturen nicht mehr verborgen, wo fernes Land mit wenig Details gezeigt wird. (#563)
- **Distant Horizons**: Ferne Kreaturen verschwinden nicht mehr vor seinem Gelände, ohne Shader und mit aktivierter *Geländeverdeckung*. (Minecraft 26.2 und älter.) (#563)
- **Distant Horizons**: Ferne Kreaturen erscheinen oder laufen nicht mehr manchmal erst verspätet los. (Distant Horizons 2.4 bis 3.2.) (#563)
- **Distant Horizons**: Ferne Kreaturen sind mit seinen Versionen 3.0 bis 3.2 nicht mehr durch seine Hügel zu sehen. (Minecraft 26.1.) (#563)
- **Distant Horizons**: Ferne Kreaturen stehen nicht mehr ohne seinen Nebel scharf vor seinem vernebelten Gelände. (Minecraft 1.21.3 bis 1.21.11.) (#563)
- **Distant Horizons**: Mit *Nur über Gelände* verschwinden nicht mehr alle fernen Kreaturen, wenn es auf eine Version aktualisiert wird, die Living Horizon noch nicht lesen kann. Ebenso mit Voxy, Lodistance, Farfield, Far View und Ecstatic. (#563, #569)
- **Voxy und Distant Horizons**: Neu: erratene Kreaturen auf Servern ohne die Mod oder ohne geteilten Startwert, anhand der Biome des fernen Geländes. Sie passen zum Ort, sind aber nicht die echten Kreaturen des Servers. (#571)
- **Distant Horizons**: Fehler behoben, bei dem Möwen an fernen Küsten fehlten. (#571)
- **Forge**: Unterstützung auch für Minecraft 26.4 hinzugefügt. (#555)
- **Ixeris**: Fehler behoben, bei dem vereinfachte Bilder ferner Kreaturen ganz rot erschienen. (Minecraft 26.3 und neuer.) (#514)
- **Shaderpakete**: Fehler behoben, bei dem Oktaeder-Bilder ferner Kreaturen heller und flacher als ihre 3D-Modelle wirkten, vor allem am Tag, und ihre leuchtenden Augen nachts verblassten. (Minecraft 1.21.6 und neuer.) (#544)
- **Small Ships**: Fehler behoben, bei dem ferne Schiffe mit Spielern an Bord mehrfach, versetzt oder falsch ausgerichtet gezeichnet wurden. (#548)
- **Voxy**: Fehler behoben, bei dem mit seinen älteren Versionen jenseits der Sichtweite nie ferne Kreaturen zu sehen waren. (Voxy 0.2.6 und älter.) (#569)
- **Voxy**: Fehler behoben, bei dem das Spiel dauerhaft einfror, wenn du Voxy in einer Welt in seinen Einstellungen ausschaltest oder mit `/voxy reload` neu lädst. (#569)

## 0.23.0 — 2026-12-25

### Client

#### Hinzugefügt
- Hmm… ist da gerade etwas über den Nachthimmel gezogen? 😉

## 0.22.1 — 2026-12-23

### Client

#### Geändert
- Vereinfachte Bilder ferner Kreaturen sind schneller fertig, vor allem mit Vulkan. (#554)

#### Behoben
- Absturz behoben, der auftrat, wenn leuchtende Kreaturen wie Lohen in der Ferne als vereinfachte Bilder gezeichnet werden, in Welten mit vielen verschiedenen Kreaturen. (#545)
- Weitere Fehlerbehebungen und Verbesserungen.

#### Kompatibilität
- **Shaderpakete**: Fehler behoben, bei dem ferne Kreaturen ihr 3D-Modell behielten, wenn viele zu sehen waren und *Vereinfachte Kreaturen* auf *Oktaeder* stand. (#554)

## 0.22.0 — 2026-12-20

Unterstützung für Minecraft 26.4, ein Vereinfachungsmodus für jede Art von Figur und leichtere, schärfere vereinfachte Bilder.

### Server

#### Geändert
- Das vollständige Update, das der Server alle fünf Sekunden sendet, verteilt sich jetzt über diese Sekunden, wenige Spieler auf einmal, sodass volle Server weniger ruckeln. (#481)

#### Behoben
- Fehler behoben, bei dem Server mit vielen Kreaturen alle paar Sekunden Lag-Spitzen hatten, und jede Minute beim Speichern dessen, was sie teilen. Server starten außerdem schneller: Die Spieler, die eine Welt vor der Mod hatte, werden nur beim ersten Mal gelesen. (#212)

### Client

#### Hinzugefügt
- Unterstützung für Minecraft 26.4 hinzugefügt, mit Fabric und NeoForge, die Einstellungen auch in Sodiums Grafikeinstellungen. Forge und Quilt werden auf dieser Version noch nicht unterstützt. (#369)
- Den Leistungseinfluss jeder Einstellung unter *Vereinfachung* zu ihrem Tooltip hinzugefügt, von *Gering* bis *Hoch*, wie Sodium es für seine eigenen tut, damit sich auf einem schwächeren Rechner leichter entscheiden lässt, was man herunterregelt. (#444)

#### Geändert
- Oktaeder-Bilder brauchen jetzt viel weniger Grafikspeicher, ohne sichtbaren Unterschied, selbst mit Ressourcenpaketen mit vielen Farben, sodass viel mehr in *Speicher für Kreaturenbilder* und *Speicher für Spielerbilder* passen. (#464)
- *Vereinfachte Kreaturen*, *Vereinfachte Objekte* und *Vereinfachte Spieler* wählen jetzt jeweils zwischen *Aus*, *Klassisch* und *Oktaeder*, und *Vereinfachte Vögel* zwischen *Aus* und *Klassisch*: Kreaturen können Oktaeder-Bilder behalten, während Spieler klassische nutzen. Die eigene Schaltfläche *Oktaeder-Modus* entfällt; deine bisherige Wahl bleibt erhalten. (#444)

#### Behoben
- Fehler behoben, bei dem vereinfachte Bilder manchmal Teile einer anderen Kreatur zeigten, etwa eine Lohe mit Teilen einer Kuh. (Minecraft 1.20.1 bis 1.21.5.) (#493)
- Fehler behoben, bei dem entfernte Kreaturen flackerten, wenn ein Hügel sie größtenteils verdeckte. (#529)
- Fehler behoben, bei dem entfernte Kreaturen in Welten, in denen du vielen Kreaturen begegnet bist, ständig verschwanden und wieder auftauchten, selbst im Stillstand. (#529)
- Fehler behoben, bei dem Kreaturen nahe der *Vereinfachungsweite* kurz verschwanden, wenn sie von ihrem vereinfachten Bild zurück zu ihrem Modell wechselten. (#501)
- Fehler behoben, bei dem entfernte Kreaturen im Einzelspieler an ihren Platz rannten, wenn du dich näherst: Sie gehen jetzt dorthin. (#529)
- Fehler behoben, bei dem Kreaturen am Rand einer kurzen Sichtweite verschwanden und an anderer Stelle wieder auftauchten, wenn du hin und her läufst. (#529)
- Fehler behoben, bei dem Oktaeder-Bilder dünner und unschärfer als ihre Modelle wirkten, vor allem von vorn: Ein Pferd oder ein Huhn, von vorn gesehen, schrumpft nicht mehr zu einem schmalen Streifen, und die Augen eines Dorfbewohners oder die Schnauze eines Schweins sind so scharf wie in klassischen Bildern. (#464)
- Fehler behoben, bei dem ferne Kreaturen vollständige 3D-Modelle blieben, sobald *Speicher für Kreaturenbilder* voll war, nachdem du *Normal-Map* oder *Oktaeder-Raster* geändert, ein Shaderpaket ein- oder ausgeschaltet, den Vereinfachungsmodus gewechselt oder eine neue Art von Kreatur getroffen hast. (#464)
- Fehler behoben, bei dem die vereinfachten Bilder von Lohen und Hilfsgeistern sowie die Augen von Spinnen und Endermen in der Nacht verblassten, statt wie die Kreaturen selbst zu leuchten, mit oder ohne Shader. (#492)
- Fehler behoben, bei dem die vereinfachten Bilder ferner Kreaturen und Spieler mit Vulkan nach einem Wechsel des Ressourcenpakets nie zurückkamen, bis du das Spiel neu gestartet hast. (Minecraft 26.2 und neuer.) (#494)
- Weitere Fehlerbehebungen und Verbesserungen.

#### Kompatibilität
- **Book of Dragons**: Fehler behoben, bei dem ferne Drachen durch die Hügel von Voxy und Distant Horizons sichtbar waren. (Forge 1.20.1 und NeoForge 1.21.1.) (#443)
- **Alex's Mobs**: Fehler behoben, bei dem Anakondas, Knochenschlangen, Höhlenhundertfüßer und Leerenwürmer in der Ferne nur ihren Kopf zeigten oder auseinanderfielen, weil jedes Teil für sich davonlief; sie behalten jetzt ihren ganzen Körper in ihren eigenen Farben und bleiben dort, wo sie zuletzt gesehen wurden. (#435)
- **Cobblemon**: Fehler behoben, bei dem sich ferne Pokémon außer Sicht in ein zufälliges anderes Pokémon verwandelten; sie behalten jetzt ihre Art, ihre Form und ihre schillernden Farben. (#432)
- **Distant Horizons**: Schonender für die Bildrate daneben: In Minecraft 26.3 betrifft das Verbergen von Kreaturen hinter seinen Hügeln und das Heraushalten aus seiner Überblendung jetzt nur den Teil des Bildschirms, in dem sie stehen. (#438)
- **Distant Horizons**: Harte Kante behoben, die vor allem auf Wasser dort zu sehen war, wo das Gelände des Spiels auf seines trifft: Beide gehen jetzt wieder weich ineinander über. (Minecraft 26.3 und neuer, ohne Shaderpaket.) (#530)
- **Farfield**: Unterstützung hinzugefügt. Ferne Kreaturen erscheinen auf seinem fernen Gelände und laufen auf seinem Boden, statt jenseits der Sichtweite zu verschwinden, und ferne Kreaturen und Spieler verstecken sich hinter seinen Hügeln wie hinter jedem anderen. (Ohne Shader.) (#451)
- **Shaderpakete**: Oktaeder-Bilder drehen sich jetzt flüssig, wenn du um sie herumgehst, wie ohne Shader, statt von einem Bild zum nächsten zu springen, und behalten die Schattierung ihres Modells, daher ändert *Shader-Beleuchtung* sie nicht mehr. (#501)
- **Quark**: Fehler behoben, bei dem die vereinfachten Bilder ferner Kühe, Schweine und Hühner alle die Variantentextur des ersten abgebildeten trugen; dasselbe gilt für jede andere Mod, die jeder Kreatur eine eigene Textur gibt. (#431)
- **Distant Horizons mit Iris**: Fehler behoben, bei dem ferne Kreaturen mit einem Shaderpaket durch seine Hügel sichtbar waren. (Minecraft 26.3, mit Iris 1.12.) (#484)

## 0.21.1 — 2026-12-18

### Client

#### Behoben
- Fehler behoben, bei dem ferne Kreaturen hinter Hügeln und Gebäuden kurz wieder gezeichnet wurden, wenn du die Kamera schnell drehst oder dich bewegst, mit eingeschaltetem *Verdeckte auslassen*, was unnötig Bildrate kostete. (#520)
- Weitere Fehlerbehebungen und Verbesserungen.

#### Kompatibilität
- **Distant Horizons**: Fehler behoben, bei dem *Verdeckte auslassen* jede Kreatur hinter seinen Hügeln unnötig zeichnete; die Bildrate, die sie kosteten, ist zurück. (Minecraft 26.3 mit OpenGL, ohne Shader.) (#520)
- **Distant Horizons**: Fehler behoben, bei dem Wasser am Rand der Sichtweite gegen sein Wasser flackerte. (Minecraft 26.3, ohne Iris.) (#520)

## 0.21.0 — 2026-12-16

### Client

#### Behoben
- Fehler behoben, bei dem Kopien ferner Kreaturen für immer erstarrt an ihrem Platz stehen blieben und ihre Animation abspielten, selbst direkt neben der echten Kreatur, in einer länger erkundeten Welt oder auf einem Server, der viele Kreaturen teilt. (#503)
- Fehler behoben, bei dem erratene Kreaturen zu zweit oder zu dritt genau an derselben Stelle standen oder direkt auf der echten Kreatur in seither erkundetem Land, etwa nach einem Ausflug in eine andere Dimension. (#503)
- Fehler behoben, bei dem eine Kreatur, die ein anderer Mod ersetzte oder aus der Welt fernhielt, für immer in der Ferne neben der echten angezeigt blieb, selbst nach *Alles vergessen*. (#503)
- Weitere Fehlerbehebungen und Verbesserungen.

## 0.20.1 — 2026-12-15

### Client

#### Kompatibilität
- **Hybrid Aquatic und andere Mods**: Absturz behoben, der auftrat, wenn in der Ferne ein sitzender oder reitender Spieler ins Blickfeld kam. (Minecraft 1.20.1 bis 1.21.1.) (#465)

## 0.20.0 — 2026-12-06

Vereinfachte Bilder von Grund auf neu gestaltet mit dem Oktaeder-Modus, und große Mengen ferner Kreaturen schonen deine Bildrate deutlich mehr.

### Client

#### Hinzugefügt
- Vorhang auf für den Oktaeder-Modus! Ferne Kreaturen und Objekte werden von rundherum und von oben abgebildet, sodass ihre vereinfachten Bilder nicht mehr von einem Winkel zum nächsten springen und auch von einem Hügel oder Turm aus stimmen. *Oktaeder-Einstellungen...* legt fest, wie viele Bilder gemacht werden; experimentell, standardmäßig an, und braucht mehr Grafikspeicher. (#388)
- Vereinfachte Bilder ferner Spieler geduckt, schwimmend, sitzend und liegend hinzugefügt, sodass ein ferner Spieler die richtige Form behält, statt zu einem stehenden Bild zu werden (*Spielerhaltungen*, standardmäßig an; schalte es aus, um Grafikspeicher zu sparen). (Minecraft 1.21.2 und neuer.) (#414)
- Endermen auf den fernen Inseln des Endes hinzugefügt, wenn *Erratene Kreaturen* an ist: eine Vermutung, nicht ihr tatsächlicher Ort. (#386)
- Schaltfläche *Filter* in *Ferne Kreaturen & Objekte* hinzugefügt, die eine Kategorie von Kreaturen auflistet (feindliche, freundliche, Wasser- oder andere); *Alle verbergen* blendet sie dann mit einem Klick aus, auch Fische und Tintenfische anderer Mods. (#385)
- Bildschirm hinzugefügt, um *Kreaturen erraten* und *Nahe Kreaturen scannen* zu verfolgen: Ein Zaun in der Welt zeigt die erledigten Chunks, während es voranschreitet, und *Stoppen* beendet es jederzeit. *Starten* ist ausgegraut, wenn alle Chunks bereits erraten sind, und erneutes Raten überspringt die zuvor erledigten Chunks. (#389)

#### Geändert
- Vereinfachte Bilder werden viel schneller und größtenteils neben dem Spiel vorbereitet, die nächsten und sichtbaren zuerst, für kürzere Ruckler (am schnellsten ab Minecraft 1.21.11); eine Chatnachricht warnt beim allerersten Mal, und Kreaturen erscheinen nicht mehr als vollständige Modelle, während sie warten. (#388, #414)
- Große Mengen ferner Kreaturen kosten pro Bild weniger, und die Auswahl der zu zeichnenden hält das Spiel nicht mehr jede Sekunde für einige Millisekunden an. (#406, #415)
- Offline-Spieler, die um dich herum ruhen, beanspruchen etwa halb so viel Zeit des Spiels. (#415)
- Jede Voreinstellung schaltet jetzt den *Oktaeder-Modus* ein und vereinfacht Kreaturen ab 24 Blöcken (Kartoffel) bis 64 (Ultra), auch die, die das Spiel selbst in deiner Nähe zeichnet; eigene Einstellungen behalten ihre Werte. (#388)
- Durch ein Fernrohr behalten ferne Kreaturen und Objekte ihr vollständiges Modell, solange sie auf dem Bildschirm groß wirken; nur sehr kleine werden noch vereinfacht. (#414)
- *Bildvorschau* heißt jetzt *Vereinfachte Bilder*: Jede Kreatur und jedes Objekt dreht sich auf einer eigenen Karte, zeigt, ob seine Bilder oktaedrisch oder klassisch sind, und ein Klick zeigt alle für es gemachten Bilder. (#388)
- Die Rauchwolke, wenn sich herausstellt, dass eine ferne Kreatur nicht mehr da ist, ist jetzt standardmäßig aus; schalte *Verschwinden im Rauch* in den *Erweitert*-Einstellungen der Kreaturen ein, um sie zurückzubekommen. (#392)

#### Behoben
- Fehler behoben, bei dem Vögel einen halben Block über Stufen und Treppen schwebten. (#422)
- Fehler behoben, bei dem Riesen, Pferde und andere große Kreaturen jenseits der *Vereinfachungsweite* wieder zu vollständigen Modellen wurden, aus der Nähe oder mit erhöhter *Mindestgröße*. (#388)
- Fehler behoben, bei dem Händlerlamas und andere Kreaturen an der Leine jenseits der Sichtweite verschwanden. (Minecraft 1.21.5 und neuer.) (#395)
- Fehler behoben, bei dem die Kreaturen, die das Spiel um dich herum zeichnet, auf ihr vereinfachtes Bild warteten, wenn du dich umdrehst. (#414)
- Fehler behoben, bei dem ein Klick auf eine Kreatur mit *Reglos* in *Ferne Kreaturen & Objekte* sie wieder auf *Wandernd* setzte, statt sie auszublenden. (Minecraft 1.21.10 und älter.) (#385)
- Fehler behoben, bei dem die Reiter *Kreaturen* und *Objekte* von *Ferne Kreaturen & Objekte* als bloßer Text statt als Schaltflächen erschienen. (Minecraft 1.20.1.) (#385)
- Weitere Fehlerbehebungen und Verbesserungen.

#### Kompatibilität
- **Distant Horizons**: Fehler behoben, bei dem Kreaturen auf seinem fernen Gelände mit *Nur über Gelände* versteckt wurden, als stünden sie über der Leere, wo es Land mit geringerem Detail speichert. (#387)
- **Voxy und Distant Horizons**: Fehler behoben, bei dem erratene Kreaturen lange unsichtbar blieben, während du neues Land erkundest, auch durch das Fernrohr; wo ihr Gelände einmal angezeigt wurde, erscheinen Kreaturen jetzt sofort, auch in späteren Sitzungen. (#387)
- **Forge**: Fehler behoben, bei dem die Mod nichts tat: eine Warnung beim Spielstart, Menüs mit rohen Schlüsseln und ab Minecraft 1.21.6 gar keine fernen Kreaturen oder Spieler. (Minecraft 1.20.4 und neuer.) (#391)
- **Forge und NeoForge**: Fehler behoben, bei dem die Schaltfläche *Living Horizon …* im Bildschirm *Optionen* *Fertig* überlappte, nachdem du aus einem seiner Menüs zurückgekehrt bist. (#376)
- **Shaderpakete**: Der Oktaeder-Modus zeigt das nächste Bild, vom Paket beleuchtet. (#388)
- **NVIDIA-Grafikkarten**: Fehler behoben, bei dem *Verdeckte auslassen* auf einen viel langsameren Weg auswich, Kreaturen hinter Gelände zu verbergen, was mit Hunderten ferner Kreaturen viele Bilder pro Sekunde kostete. (Minecraft 26.3.) (#414)

## 0.19.0 — 2026-11-28

Vereinfachte Bilder, die weiterlaufen, Offline-Spieler in der Spielerliste und eine neue Voreinstellung *Kartoffel* für die schwächsten Rechner.

### Server

#### Hinzugefügt
- Offline-Spieler in der Spielerliste (Tab) von Spielern mit der Mod hinzugefügt. Serverbetreiber können die Liste mit `offlineInTabList` in `config/livinghorizon-server.json` auf Online-Spieler beschränken; Spieler mit einer älteren Version der Mod führen sie immer auf. (#361)

### Client

#### Hinzugefügt
- Vorhang auf für animierte vereinfachte Bilder! Ferne Kreaturen, Spieler und Objekte, die als vereinfachte Bilder gezeichnet werden, laufen jetzt, reiten mit sich bewegenden Beinen ihres Reittiers und rudern in ihren Booten, statt erstarrt in einer Haltung dahinzugleiten. Jedes, das sich bewegt, braucht dreimal so viel Grafikspeicher für seine Bilder; *Weite animierter Bilder* legt fest, wie weit sie sich bewegen, *Animierte Bilder* schaltet es aus, und *Bildvorschau …* zeigt, welche animiert sind. (#353)
- Abgemeldete Spieler in der Spielerliste (Tab) hinzugefügt, nach den Online-Spielern, mit ihrem Kopf und ihrem Namen in Grau, die zuletzt gegangenen zuerst. Abschalten lässt es sich mit *Offline in Spielerliste*; auch allein in einer Welt öffnet sich die Liste jetzt, wenn sie Offline-Spieler zu zeigen hat. (#361)
- Voreinstellung *Kartoffel* hinzugefügt, die für die schwächsten Rechner alles auf das Minimum stellt: Fast jede ferne Kreatur ist dann ein vereinfachtes Bild, das weiterhin läuft, statt eines vollständigen Modells. (#353)

#### Geändert
- Selten geänderte Einstellungen liegen jetzt hinter einer Schaltfläche *Erweitert …* in jedem Abschnitt, auf dem Bildschirm der Mod und auf ihrer Seite in Sodiums Grafikeinstellungen, und die *Debug‐Optionen* behalten nur die Werkzeuge, um zu sehen, was die Mod tut. Keine Einstellung ändert ihren Wert. (#378)
- Alle Minecraft-Versionen und Loader werden jetzt als Beta veröffentlicht, sodass sie auf CurseForge und in Launchern erscheinen, die Alpha-Versionen ausblenden. (#375)
- Das (offline) nach dem Namen über Offline-Spielern lässt sich jetzt mit *Offline‐Zusatz* ausblenden, sodass nur ihr Name bleibt. (#361)
- Ferne Spieler, die online sind, drehen sich jetzt wie Kreaturen sanft in den Winkel, in dem ihr vereinfachtes Bild sie zeigt, statt sich auf einen Schlag zu drehen, wenn das Bild übernimmt, und jede Figur braucht dieselben wenigen Blöcke für die Drehung, unabhängig von der *Vereinfachungsweite*. (Minecraft 1.21.2 und neuer für Spieler, die online sind.) (#353)
- Eine ferne Kreatur, die du siehst und die gar nicht mehr da ist (sie ist gestorben oder weitergezogen, während du weg warst), verschwindet jetzt in der Rauchwolke des Spiels, statt einfach auszublenden, gemäß der Einstellung *Partikel* des Spiels; Endermen teleportieren sich stattdessen weg. (#377)

#### Behoben
- Fehler behoben, bei dem riesige Kreaturen anderer Mods, etwa Bosse, deren Modell viel größer als ihre Hitbox ist, in der Ferne verschwanden, sobald ihre Mitte den Bildschirm verließ oder ein Hügel ihre Füße verdeckte: Sie erscheinen jetzt, sobald ein Teil von ihnen zu sehen ist. (#373)
- Fehler behoben, bei dem Kreaturen, die in der Ferne ins Blickfeld kamen, kurz in der Luft erschienen, bevor sie an ihren Platz sprangen. (#377)
- Weitere Fehlerbehebungen und Verbesserungen.

#### Kompatibilität
- **GeckoLib**: Kreaturen aus Mods, die es verwenden, etwa Naturalist, werden jetzt in der Ferne und als vereinfachte Bilder (*Vereinfachte Kreaturen*) angezeigt, statt jenseits der Sichtweite zu verschwinden (Minecraft 1.21.2 bis 1.21.8), und spielen beim Bewegen ihre Laufanimation ab, statt in ihrer Ruhehaltung dahinzugleiten (Minecraft 1.20.1 bis 1.21.4). (#372)
- **Fresh Animations**: Fehler behoben, bei dem vereinfachte Bilder ferner Kreaturen geneigt, mit gesenktem Kopf oder von Winkel zu Winkel in einer anderen Haltung erschienen: Sie stehen jetzt aufrecht, von jeder Seite gleich, und behalten ihr eigenes Aussehen aus dem Paket, Hörner inklusive, statt manchmal das einer anderen Kreatur zu tragen. (#353)
- **The Graveyard**: Fehler behoben, bei dem ferne Krähen, Raben und Elstern am Boden liefen: Sie fliegen jetzt und schlagen mit den Flügeln. (#372)
- **Useless Reptile**: Fehler behoben, bei dem ferne Drachen starr mit ausgebreiteten Flügeln und Gliedern dastanden: Sie spielen jetzt ihre Animationen ab. (Minecraft 1.21.11 und neuer.) (#372)

## 0.18.1 — 2026-11-24

### Client

#### Kompatibilität
- **Entity Model Features**: Fehler behoben, bei dem Spieler und Kreaturen, die Living Horizon zeichnet, mit einem Ressourcenpaket, das sie animiert, nur mit den Armen liefen, während die Beine stillstanden: Sie bewegen sich jetzt, wie das Paket es vorsieht, und sitzende Offline-Spieler behalten ihre Beine angewinkelt. (Minecraft 1.20.1 bis 1.21.1.)
- **Entity Model Features und Fresh Animations**: Fehler behoben, bei dem ferne Axolotl, Tintenfische und Fische auf der Seite lagen und zappelten, als wären sie an Land: Sie schwimmen jetzt normal.
- **Epic Fight**: Fehler behoben, bei dem Offline-Spieler beim Bewegen in einer einzigen Pose erstarrt waren: Sie gehen, sitzen, schlafen und reiten jetzt mit seinen Animationen. (NeoForge, Minecraft 1.21.1, mit Epic Fight 21.)
- **Entity Texture Features und Entity Model Features**: Fehler behoben, bei dem ferne Kreaturen die Texturen des Pakets verloren oder alle die Textur und Haltung einer einzigen anderen Kreatur annahmen, wie mit Fresh Animations. (Minecraft 1.20.1 bis 1.21.8.)
- **Entity Texture Features**: Fehler behoben, bei dem die vereinfachten Bilder ferner Kreaturen (*Vereinfachte Kreaturen*) mit einem Paket zufälliger Kreaturentexturen alle die Textur der ersten abgebildeten trugen: Jede behält jetzt ihre eigene.

## 0.18.0 — 2026-11-21

Vögel neu gestaltet: für sich allein vereinfacht, viel schonender für deine Bildrate und über die ganze ferne Landschaft verteilt.

### Client

#### Hinzugefügt
- *Vereinfachte Vögel* unter *Leistung* hinzugefügt, standardmäßig an, das ferne 3D-Vögel wie Kreaturen als vereinfachte Bilder zeichnet. Es wirkt für sich allein (Vögel blieben volle Modelle, sobald ferne Spieler, Kreaturen und Objekte alle aus waren), und sitzende Vögel wechseln jetzt bei der Größe, die sie wirklich auf dem Bildschirm einnehmen, statt weiter als von *Vereinfachungsgröße* angegeben volle Modelle zu bleiben. (#356)

#### Geändert
- Vögel kosten jetzt deutlich weniger Bildrate: Sie fliegen nur dort, wo du sie sehen kannst (ohne Voxy, Distant Horizons oder einen anderen Mod für fernes Gelände bleibt keiner jenseits der Sichtweite, wo der Nebel sie ohnehin verbarg), ihre vereinfachten Bilder werden zwischen Spielen gespeichert, sodass das Betreten einer Welt nicht mehr mehrere Sekunden ruckelt, und 3D-Vögel und ihre Bilder lassen sich mit weniger Aufwand zeichnen, auch mit Shadern. (#356)

#### Behoben
- Fehler behoben, bei dem Vögel durch die Hügel des fernen Geländes sichtbar waren, wenn ferne Spieler, Kreaturen und Objekte alle ausgeschaltet waren. (Mit Voxy, Distant Horizons oder Lodistance.) (#356)
- Fehler behoben, bei dem Vögel Wasser, Bäume, Felder und Küsten nur in deiner Nähe fanden: Sie finden sie jetzt auf dem Gelände von Voxy und Distant Horizons jenseits deiner Sichtweite, sodass sich Schwärme und Seevögel über die ganze Landschaft verteilen. (#355)
- Fehler behoben, bei dem Kopien ferner Kreaturen mehrere Sekunden verborgen blieben, wenn du in ihre Nähe zurückkehrst: Die Kopie eilt jetzt dorthin, wo die echte Kreatur steht, sodass die echte früher und ohne Sprung übernimmt, und die Kopie einer Kreatur, die nicht mehr da ist, verschwindet in weniger als einer Sekunde. (#346)
- Fehler behoben, bei dem Kreaturen auf Servern, die Kreaturen nur in wenigen Dutzend Blöcken senden, endgültig verschwanden: Die Kreaturen, von denen du dich entfernst, bleiben jetzt in der Ferne, nicht nur, wenn du dich schnell entfernt hast. (#346)
- Fehler behoben, bei dem kleine Kreaturen wie Hühner, Katzen und Wölfe für ein paar Blöcke verschwanden, bevor Living Horizon übernahm, mit einer *Objektweite* unter 100 %. (#346)
- Weitere Fehlerbehebungen und Verbesserungen.

#### Kompatibilität
- **Fresh Animations**: Fehler behoben, bei dem Offline-Spieler mit seinem Spielermodell beim Gehen wie fliegende Roboter wirkten oder in den Boden einsanken; sie sitzen jetzt richtig auf Kissen und Teppichen. (#348)

## 0.17.0 — 2026-11-20

Ein flüssigeres Spiel mit Tausenden ferner Kreaturen, keine regelmäßigen Ruckler mehr und eine Option, unterirdische Kreaturen auszublenden.

### Server

#### Kompatibilität
- **Minecraft Comes Alive**: Der Server teilt jetzt das Aussehen, das jeder Spieler darin gewählt hat, sobald er sich abmeldet, sodass Spieler mit der Mod Offline-Spieler so sehen, wie Minecraft Comes Alive sie darstellt, auch jene, die vor ihrem Beitritt gegangen sind. (#341)

### Client

#### Hinzugefügt
- Änderungsprotokoll im Spiel in allen Sprachen hinzugefügt, in die Living Horizon übersetzt ist, statt nur auf Englisch und Französisch. Es folgt der Sprache des Spiels und erscheint bei jeder anderen auf Englisch. (#340)
- Liste `hiddenMobs` in `config/livinghorizon.json` mit den Kreaturen hinzugefügt, die nie in der Ferne angezeigt werden, nach ID (`"minecraft:pig"`) oder für eine ganze Mod (`"cobblemon:*"`), sodass Modpacks ihre Auswahl in einer kurzen Liste teilen können; Kreaturen, die in *Kreaturen & Objekte …* auf *Versteckt* gesetzt werden, kommen dazu. (#292)
- *Unter Tage ausblenden* hinzugefügt, standardmäßig aus, das ferne Kreaturen in Höhlen, Minen und Kellern nicht mehr zeichnet, was das Spiel entlastet und die Plätze bei *Max. Kreaturen* denen an der Oberfläche überlässt. Eine standardmäßig nicht belegte Taste schaltet es im Spiel ein und aus; der Nether und das Ende sind nie betroffen. (#90)

#### Geändert
- Die Kreaturen, die sich Living Horizon merkt, und die Offline-Spieler werden jetzt im Hintergrund gespeichert, statt das Spiel einmal pro Minute oder beim Abmelden von Spielern ruckeln zu lassen.
- Das Verbergen ferner Kreaturen hinter dem fernen Gelände betrifft jetzt nur den Teil des Bildschirms, in dem sie stehen, für etwas mehr Leistung, vor allem bei hohen Auflösungen. (Minecraft 1.21.9 und neuer, mit Voxy und Shadern, Distant Horizons oder Lodistance.) (#199)
- Das Öffnen einer Welt oder der Beitritt zu einem Server, auf dem sich Living Horizon viele Kreaturen merkt, lässt das Spiel nicht mehr kurz einfrieren: Sie erscheinen, sobald sie gelesen sind. (#335)
- Eine Lore, die noch fährt, wenn sie aus deiner Sicht verschwindet, rollt jetzt auf ihren Schienen weiter, so weit das Spiel sie fahren lassen würde, statt dort anzuhalten, wo du sie zuletzt gesehen hast; das gilt für Loren, die in *Kreaturen & Objekte …* eingeschaltet sind. (#120)
- Monster anderer Mods, die Versionen vor 0.13 standardmäßig ausgeblendet haben, werden jetzt wie alle anderen Kreaturen in der Ferne angezeigt; wenn du selbst welche ausgeschaltet hattest, blende sie in *Kreaturen & Objekte …* erneut aus. (#292)
- Der Beitritt zu einem Server lässt das Spiel nicht mehr kurz einfrieren, wenn viele ferne Kreaturen oder Offline-Spieler angezeigt werden müssen: Sie erscheinen nach und nach in den ersten Sekunden.
- Teleportieren, Dimensionswechsel oder schnelles Fliegen mit Elytren lassen das Spiel nicht mehr ruckeln, während sich Living Horizon die vielen Kreaturen merkt, die du zurücklässt.
- Mit Tausenden ferner Kreaturen in Sicht, erratene eingeschlossen, verbringt Living Horizon jetzt pro Bild etwa halb so viel Zeit mit ihnen und weniger damit, auszuwählen, welche angezeigt werden, und sie in Bewegung zu halten; das macht sich vor allem bei hohen Werten für *Max. Kreaturen* oder *Kreaturen‐Sichtweite* bemerkbar. (#323)

#### Behoben
- Fehler behoben, bei dem Fledermäuse nicht davonflogen, wenn du auf sie zugehst, und fliegende Vögel und Fledermäuse in Reichweite deiner Hand kamen, sodass du mitten zwischen ihnen stehen und durch sie hindurchschlagen konntest. (#41)
- Fehler behoben, bei dem eine Kreatur, die außerhalb deiner Sicht starb, für ein paar Sekunden in der Ferne wieder auftauchte. (Einzelspieler.) (#323)
- Fehler behoben, bei dem der ferne Enderdrache steif mit reglosen Flügeln glitt: Er schlägt jetzt mit den Flügeln, fliegt mit dem Kopf voran, biegt in Kurven Hals und Schwanz und zieht weite Kreise wie der echte, und er behält immer sein vollständiges Modell statt eines vereinfachten Bildes. (#337)
- Fehler behoben, bei dem ferne Kreaturen endgültig oder auf einem Teil des Weges verschwanden, wenn du zu ihnen zurückgehst, nachdem der Spieler, der eine LAN-Welt hostet, seine *Objektweite* verringert hat. (#283)
- Fehler behoben, bei dem ferne Kreaturen in einer anderen Dimension erschienen als der, in der du sie gesehen hast, etwa Tintenfische, die in der Luft des Nethers schwebten. (#344)
- Fehler behoben, bei dem Kreaturen in einem Boot oder einer Lore in der Ferne verschwanden oder allein davonliefen: Sie bleiben jetzt darin sitzen, wohin es auch fährt. (#120)
- Fehler behoben, bei dem ein Offline-Spieler, den du über eine Kante schiebst, am Rand in der Luft stehen blieb, statt zu fallen. (#338)
- Fehler behoben, bei dem Offline-Spieler in deiner Nähe ein paar Blöcke zu ihrem Abmeldeort zurücksprangen, wenn ihr Skin oder ihre Ausrüstung erschien: Sie machen dort weiter, wo sie stehen, in ihrem neuen Aussehen. (#338)
- Fehler behoben, bei dem andere Online-Spieler ihr vollständiges Modell behielten, solange das Spiel sie anzeigt: Sie werden jetzt wie Kreaturen zu vereinfachten Bildern jenseits der *Vereinfachungsweite* oder unter der *Vereinfachungsgröße*, mit eingeschaltetem *Vereinfachte Spieler*, wie standardmäßig. (#336)
- Weitere Fehlerbehebungen und Verbesserungen.

#### Kompatibilität
- **Ambient Birds**: Fehler behoben, bei dem seine Vögel jenseits deiner Sichtweite erstarrt am Himmel hingen: Sie fliegen jetzt mit ausgebreiteten Flügeln weiter. (#251)
- **Lycanites Mobs**: Fehler behoben, bei dem ferne Kreaturen wie der Jouste, der Krake oder der Bobeko verschwanden oder durch die Hügel von Voxy oder Distant Horizons schienen: Sie erscheinen jetzt als vereinfachte Bilder und verstecken sich richtig hinter den Hügeln. (Forge, Minecraft 1.20.1.) (#255)
- **Mac und ältere Grafikkarten**: Absturz behoben, der etwa eine Sekunde nach dem Betreten einer Welt auftrat; ferne Kreaturen verstecken sich dort weiterhin hinter dem fernen Gelände, und *Verdeckte auslassen* funktioniert weiter. (#334)
- **Minecraft Comes Alive**: Fehler behoben, bei dem Offline-Spieler mit ihrem einfachen Skin angezeigt wurden statt mit dem Dorfbewohner- oder eigenen Spielermodell, das sie gewählt haben; für Spieler, die sich vor deinem Beitritt abgemeldet haben, muss die Mod auch auf dem Server sein. (#341)
- **Valkyrien Skies**: Fehler behoben, bei dem Sitze, Fahrzeuge und Reiter auf einem Schiff in der Ferne an der falschen Stelle schwebten, abseits ihres Schiffs. (Minecraft 1.20.1.) (#255)

## 0.16.0 — 2026-11-05

Offline-Spieler erwachen um dich herum zum Leben, und drei weitere Mods für fernes Gelände werden unterstützt: Lodistance, Far View und Ecstatic.

### Client

#### Hinzugefügt
- Beiseiteschieben von Offline-Spielern hinzugefügt, indem du in sie hineinläufst; sie schieben dich nie zurück, da sie nur in deinem Spiel existieren.
- Angelnde Offline-Spieler hinzugefügt: In der Nähe von Wasser können sie am Ufer stehen bleiben und eine Weile angeln, immer nur einer am selben Uferabschnitt.
- Offline-Spieler, die Schutz vor dem Regen suchen, hinzugefügt: Manche stellen sich unter ein Dach oder einen Baum in ihrer Reichweite und warten dort, bis es aufhört, während die anderen weitermachen wie gewohnt.
- Offline-Spieler, die sich am Feuer versammeln, hinzugefügt: Abends stellen sie sich vor ein Lagerfeuer oder einen Ofen in ihrer Reichweite, jeder an einen eigenen Platz.
- Plaudernde Offline-Spieler hinzugefügt: Zwei, die nah beieinander sind, können aufeinander zugehen und sich eine Weile von Angesicht zu Angesicht unterhalten, nie mehr als zwei auf einmal und nur ein Gespräch in derselben Gegend.
- Offline-Spieler, die deinen Blick erwidern, hinzugefügt: Sie drehen sich zu dir um, wenn du sie aus der Nähe ansiehst, und einer, der dich anschaut, schleicht, wenn du schleichst.

#### Geändert
- Offline-Spieler schlafen jetzt nachts in einem Bett in ihrer Reichweite oder bleiben auf den Beinen, statt sich auf den Boden zu legen.
- Die vereinfachten Bilder hoher Boote und Fahrzeuge, etwa der Segelschiffe von Shippy Ships, sind jetzt schärfer, und auch die höchsten, wie die Galeone, bekommen eines, statt immer als vollständiges Modell gezeichnet zu werden, was mehr Leistung kostet.
- Ferne Kreaturen und Spieler drehen sich jetzt nach und nach in den Winkel, in dem ihr vereinfachtes Bild sie zeigt, während sie sich der Entfernung nähern, ab der es sie ersetzt, statt sich beim Wechsel schlagartig zu drehen, sodass der Übergang vom 3D-Modell zum Bild weniger auffällt.

#### Behoben
- Fehler behoben, bei dem Offline-Spieler zu ihrem Abmeldeort zurückliefen oder völlig regungslos stehen blieben, sobald du dich entfernst: Sie spazieren jetzt genau dort weiter, wo sie sind, und wo kein Platz für einen Spaziergang ist, machen sie ein paar Schritte, drehen sich um oder setzen sich eine Weile hin.
- Weitere Fehlerbehebungen und Verbesserungen.

#### Kompatibilität
- **Lodistance**: Unterstützung hinzugefügt. Ferne Kreaturen und Spieler verstecken sich hinter seinem fernen Gelände wie hinter jedem Hügel und verschmelzen mit seinem Nebel, und ferne Kreaturen laufen auf seinem Boden, wie mit Voxy und Distant Horizons. (Minecraft 26.3, mit OpenGL, ohne Shader.)
- **Far View**: Unterstützung hinzugefügt. Ferne Kreaturen erscheinen und laufen jetzt auf seinem fernen Gelände und verstecken sich hinter seinen Hügeln, statt jenseits der Sichtweite ausgeblendet zu werden, und Kreaturen, die es zwischen 128 Blöcken und der Sichtweite als Kästen zeichnet, werden nicht mehr doppelt übereinander angezeigt. (Forge und NeoForge, Minecraft 1.20.1 bis 1.21.4.)
- **Ecstatic**: Unterstützung hinzugefügt. Ferne Kreaturen erscheinen jetzt auf seinem Gelände und laufen auf seinem Boden, statt jenseits der Sichtweite zu verschwinden, verstecken sich korrekt hinter seinen Hügeln, bleiben davor sichtbar und verschmelzen mit seinem Nebel. (NeoForge, Minecraft 1.21.1, Einzelspieler; der Nebel ohne Shader.)
- **Shaderpakete**: Beleuchtung vereinfachter Bilder durch Pakete, die Normal Maps lesen, hinzugefügt, etwa Photon mit eingeschaltetem *Normal Mapping*: eine Seite in der Sonne, die andere im Schatten, wie ihre 3D-Modelle, statt flach und dunkler zu wirken. Diese Bilder belegen doppelt so viel Grafikspeicher; die neue Einstellung *Shader-Beleuchtung* schaltet das ab. (Minecraft 1.21.6 und neuer.)
- **NeoForge**: Die Builds für Minecraft 1.21.4 und 1.21.11 werden jetzt als Beta veröffentlicht, sodass sie auf CurseForge und in Launchern erscheinen, die Alpha-Versionen ausblenden.
- **Forge**: Fehler behoben, bei dem das Zielen auf einen Offline-Spieler nichts anzeigte: Es zeigt jetzt seinen Namen und wann er zuletzt gesehen wurde. (Forge, Minecraft 1.20.1 bis 1.20.4.)
- **Bobby**: Fehler behoben, bei dem ferne Kreaturen knapp jenseits der Entfernung verschwanden, bis zu der der Server sie sendet, über dem Gelände, das Bobby speichert, und ferne Spieler zu früh stehen blieben, wenn sie diese Entfernung verlassen.
- **Shippy Ships**: Fehler behoben, bei dem die Galeone verschwand, sobald sie die Sichtweite verließ: Sie bleibt jetzt in der Ferne sichtbar, wo du sie zurückgelassen hast, wie die anderen Schiffe der Mod.

## 0.15.0 — 2026-10-31

Erratene Kreaturen füllen das Land, das noch niemand erkundet hat, und die Einstellungen bekommen eingegebene Werte, eine Entfernungsvorschau in der Welt und sicherere Grenzen.

### Server

#### Hinzugefügt
- Kreaturen in unerkundetem Land hinzugefügt: Der Server zeigt seinen Spielern die Kreaturen, die die Welt in Gegenden platzieren würde, die noch niemand erkundet hat, standardmäßig bis zu 512 Blöcke um jeden von ihnen. Sie werden anhand des Startwerts erraten und können abweichen oder verschwunden sein, sobald du dort ankommst; schalte es in den Servereinstellungen ab oder ändere seine Reichweite.
- Teilen des Startwerts hinzugefügt, standardmäßig aus: Der Server kann den Startwert der Welt mit Spielern teilen, die die Mod haben, damit ihr Spiel Kreaturen überall selbst erraten kann, durch ein Fernrohr oder mit *Kreaturen erraten*. Wer den Startwert kennt, weiß alles über die Welt.

#### Geändert
- Der Server teilt jetzt mit, welche Spieler mit Elytren fliegen, sodass sie auf große Entfernung im Gleitflug angezeigt werden.

### Client

#### Hinzugefügt
- Vorhang auf für erratene Kreaturen! Gegenden, die noch niemand erkundet hat, sind nicht mehr leer: Living Horizon errät anhand des Startwerts, welche Kreaturen die Welt dort platzieren würde, so weit die *Kreaturen‐Sichtweite* reicht. Nur eine Vermutung: Sie können abweichen oder verschwunden sein, sobald du dort ankommst. Im Einzelspielermodus und auf Servern mit der Mod; *Erratene Kreaturen* blendet sie aus.
- Erratene Kreaturen durch das Fernrohr hinzugefügt: Es zeigt die erratenen Kreaturen unerkundeter Gegenden, wohin du auch zielst, egal wie weit. Auf einem Server muss der Server seinen Startwert teilen.
- Schaltfläche *Kreaturen erraten* hinzugefügt, die auf einen Schlag die erratenen Kreaturen bis zu 1024 Chunks um dich herum zeigt und sie für deine nächsten Sitzungen behält. Auf einem Server muss der Server seinen Startwert teilen.
- Verknüpfungen in den Einstellungen der Mod zu Modrinth, CurseForge, Nexus Mods und der offiziellen Website hinzugefügt, neben Discord.
- Eingegebene Werte hinzugefügt: Schieberegler, die bei *Unbegrenzt* enden (Höchstzahlen und Sichtweiten), nehmen einen über die Tastatur eingegebenen Wert an, sogar über ihre letzte Stufe hinaus, und auch Sodiums Seite zeigt ihn an. Klicke mit der rechten Maustaste auf einen Regler, um einen genauen Wert einzugeben; die Pfeiltasten verschieben jeden Regler Stufe für Stufe.
- Entfernungsvorschau hinzugefügt: Wenn du mit der Maus auf eine Entfernungseinstellung zeigst oder sie änderst, wird ihre Grenze direkt in der Welt hinter dem Menü angezeigt.

#### Geändert
- Die *Vereinfachungsweite* lässt sich jetzt abschalten: Kreaturen, Objekte, Spieler und Vögel werden dann erst zu vereinfachten Bildern, wenn sie auf dem Bildschirm klein genug wirken.
- *Max. Kreaturen* reicht jetzt bis 4000, bevor *Unbegrenzt* folgt.
- *Unbegrenzt* liegt jetzt am rechten Ende der Sichtweitenregler, nach 4000 Blöcken, statt am linken, sodass sie von der kürzesten bis zur längsten Entfernung reichen.
- Das Spiel fragt jetzt nach einer Bestätigung, bevor eine Anzahl von Kreaturen, Objekten oder Offline-Spielern oder eine Sichtweite auf *Unbegrenzt* gesetzt wird, was die Bildrate stark senken oder das Spiel sogar abstürzen lassen kann. Auf Sodiums Seite erscheint die Frage mit *Anwenden*.
- Keine Einstellung ist mehr standardmäßig unbegrenzt: *Spieler‐Sichtweite*, *Animationsweite* und *Objekt‐Sichtweite* enden bei 4000 Blöcken, die Voreinstellungen *Hoch* und *Ultra* zeigen höchstens 1500 bzw. 3000 Kreaturen, *Ultra* bis zu 2048 Blöcke weit, und Einstellungen, die noch auf den alten Standardwerten standen, wechseln auf die neuen.
- Ferne Spieler, die mit Elytren fliegen, werden jetzt mit ausgebreiteten Flügeln in echter Flughaltung gezeigt, statt aufrecht durch die Luft zu rennen.
- Vereinfachte Bilder von Kreaturen werden nicht mehr neu erstellt, wenn ein Ressourcenpaket aus- und wieder eingeschaltet wird, und das Laden der Ressourcen friert das Spiel nicht mehr ein, während sie durchsucht werden.
- Sehr große Kreaturen behalten jetzt ihr vollständiges 3D-Modell, solange sie auf dem Bildschirm noch groß wirken, statt zu einem klobigen vereinfachten Bild zu werden.

#### Behoben
- Fehler behoben, bei dem ferne Kreaturen, erratene eingeschlossen, auf dem fernen Gelände ausgeblendet wurden, als wäre nichts unter ihnen: eine Weile nach dem Öffnen einer Welt, zwischen Tausenden erratener Kreaturen oder wenn Voxy oder Distant Horizons langsam antworten.
- Fehler behoben, bei dem ein Spieler, der sich mitten auf dem Wasser abgemeldet hat, sein Boot verlor, sobald du dich entfernst: Er behält es aus der Nähe wie aus der Ferne und auch beim nächsten Spielen.
- Fehler behoben, bei dem ein Spieler, der sich in der Luft abgemeldet hat, im Gleitflug mit Elytren oder im Fallen, dorthin zurückkehrte, sobald du dich entfernst: Er ruht auf dem Boden darunter, und mit Voxy oder Distant Horizons schon, bevor du in seine Nähe kommst.
- Fehler behoben, bei dem ferne Kreaturen jenseits der *Animationsweite* oder kleiner als die *Min. Animationsgröße* mit reglosen Beinen hin und her glitten und zitterten: Sie bleiben stehen, wo sie sind, und laufen von dort weiter, wo sie angehalten haben, sobald sie wieder nah genug sind.
- Weitere Fehlerbehebungen und Verbesserungen.

#### Kompatibilität
- **Distant Horizons**: Fehler behoben, bei dem sich ferne Kreaturen scharf von seiner nebligen Landschaft abhoben: Sie bekommen jetzt denselben Nebel wie sein Gelände und verblassen mit ihm. (Ohne Shader.)
- **Ice and Fire**: Drachen, Amphitheren und Hippogryphen haben jetzt vereinfachte Bilder von unten und von oben, wie Phantome und Flugzeuge, sodass sie richtig aussehen, wenn sie über dich hinwegfliegen oder du auf sie hinabblickst. Fehler behoben, bei dem ferne Drachen als Nahaufnahme ihrer Beine oder eines Flügels abgebildet wurden: Sie haben jetzt vollständige Bilder in ihrer echten Größe, Drachen unterschiedlichen Alters teilen sich keines mehr, und Seeschlangen behalten ihr 3D-Modell statt eines abgeschnittenen Bildes.

## 0.14.0 — 2026-10-29

Boote, Fahrzeuge und Spielerpuppen bekommen eigene Einstellungen und vereinfachte Bilder, und das Änderungsprotokoll ist jetzt im Spiel.

### Client

#### Hinzugefügt
- Fahrzeuge anderer Mods hinzugefügt, etwa die Flugzeuge von Immersive Aircraft: Sie bleiben jetzt wie Boote jenseits der Sichtweite dort sichtbar, wo sie abgestellt wurden. Fahrzeuge, in denen du mitfährst, ohne sie zu lenken, etwa Loren, sind standardmäßig aus und lassen sich in *Kreaturen & Objekte …* einschalten.
- Eigene Einstellungen für Boote, Fahrzeuge und Spielerpuppen hinzugefügt, getrennt von den Kreaturen: ob sie angezeigt werden, wie viele und wie weit. Ihre Sichtweite ist standardmäßig unbegrenzt.
- Getrennte Vereinfachung für Kreaturen und Objekte hinzugefügt: *Vereinfachte Objekte* ist jetzt in zwei Optionen aufgeteilt, *Vereinfachte Kreaturen* und *Vereinfachte Objekte*. Boote, Fahrzeuge und Spielerpuppen können in der Ferne jetzt ebenfalls zu vereinfachten Bildern werden, auch von oben oder unten gesehen; *Vereinfachte Spieler* ist jetzt unabhängig, und der Bildschirm mit den Bildern heißt jetzt *Bildvorschau …*, mit einem Tab für Objekte.
- Änderungsprotokoll im Spiel hinzugefügt: Eine neue Schaltfläche in den Einstellungen der Mod, auch auf Sodiums Seite, zeigt, was sich in jeder Version geändert hat, ohne das Spiel zu verlassen.

#### Geändert
- Wenn du einem Server ohne Living Horizon beitrittst oder einem mit einer zu alten oder zu neuen Version, teilt dir jetzt eine Chatnachricht mit, dass ferne Spieler dort nicht angezeigt werden. Sie erscheint nicht, wenn *Spieler anzeigen* aus ist.
- Der Bildschirm *Kreaturen & Objekte …* teilt Kreaturen und andere Objekte jetzt auf zwei Tabs auf; Boote und Fahrzeuge werden dort einfach angezeigt oder ausgeblendet.
- Einen Typ in *Kreaturen & Objekte …* anzuzeigen oder auszublenden, wirkt sich jetzt sofort auf die Welt hinter dem Menü aus, ohne es zu schließen.
- Die Einstellungen *Ferne Kreaturen & Objekte* sind jetzt in drei Bereiche gegliedert: *Allgemein*, *Kreaturen* und *Objekte*.
- Mit *Vereinfachte Spieler* wird ein ferner Spieler in einem Boot, einer Lore oder einem Flugzeug oder auf einem Glücklichen Ghast jetzt korrekt von oben und unten gezeigt, statt immer von der Seite.
- Ein Spieler, der sich mitten im Flug abmeldet, bleibt jetzt mit seinem Flugzeug in der Luft, das schwebt oder kreist, je nachdem, ob es stillstand oder sich bewegte.
- Der Bildschirm *Bildvorschau* zeigt jetzt, woher jedes Bild stammt (geteilt, aus einer früheren Sitzung übernommen, neu oder nicht gespeichert), und wann und in welcher Welt es erstellt wurde.
- Katzen, Wölfe und Papageien, denen du befohlen hast zu sitzen, bleiben jetzt auch in der Ferne sitzen, statt aufzustehen und davonzulaufen.

#### Behoben
- Absturz behoben, der beim Öffnen von *Kreaturen & Objekte …* aus dem Hauptmenü auftrat. (Minecraft 26.x.)
- Fehler behoben, bei dem ferne Fahrzeuge und Kreaturen einiger Mods, etwa die Flugzeuge von Immersive Aircraft, kurz schwarz wurden, wenn du dich näherst.
- Fehler behoben, bei dem das Reittier oder Fahrzeug eines fernen Spielers, etwa ein Flugzeug aus einer Mod, ein zweites Mal neben ihm erschien.
- Weitere Fehlerbehebungen und Verbesserungen.

## 0.13.0 — 2026-10-28

Jede Kreatur lebt jetzt standardmäßig am Horizont, Phantome und Ghasts fliegen dort, und das Spiel läuft mit fernen Kreaturen flüssiger.

### Client

#### Geändert
- Living Horizon berechnet jetzt im Hintergrund, wo ferne Kreaturen und Offline-Spieler laufen können, ohne das Spiel zu verlangsamen.
- Ferne Phantome kreisen jetzt am Himmel, und Ghasts treiben langsam dahin, statt reglos in der Luft zu hängen.
- Als vereinfachte Bilder werden Phantome und Ghasts jetzt wie Vögel auch von unten und oben gezeigt, nicht nur von der Seite.
- Das Spiel verschwendet nicht mehr bei jedem Bild Zeit mit jeder fernen Kreatur. (Vulkan mit Minecraft 26.2 und neuer, Distant Horizons mit Minecraft 26.3.)
- Monster, Fledermäuse, Fische und alle anderen Kreaturen werden jetzt standardmäßig in der Ferne angezeigt und streifen wie Tiere umher; Endermen etwa bleiben im ganzen Ende sichtbar. Kreaturen, die du ausgeblendet hattest, bleiben ausgeblendet.

#### Behoben
- Fehler behoben, bei dem sich die Schaltflächen unten in *Ferne Kreaturen & Objekte* überlappten; *Auf Standard zurücksetzen* steht wieder links von *Fertig*. (Minecraft 1.20.1.)
- Weitere Fehlerbehebungen und Verbesserungen.

#### Kompatibilität
- **Voxy und Distant Horizons**: Das Spiel wartet pro Bild weniger auf den Grafiktreiber, wenn ferne Kreaturen auf ihrem Gelände angezeigt werden. Am größten ist der Gewinn auf NVIDIA-Karten mit eingeschalteter *Threaded-Optimierung*.
- **Distant Horizons**: Fehler behoben, bei dem das Spiel dauerhaft einfror, wenn du durch ein Portal gehst oder eine Welt verlässt.

## 0.12.1 — 2026-10-27

### Client

#### Behoben
- Fehler behoben, bei dem `/livinghorizon benchmark` Spielern angeboten wurde: Er dient nur zum Testen der Mod.
- Weitere Fehlerbehebungen und Verbesserungen.

## 0.12.0 — 2026-10-23

Serverbetreiber wählen jetzt, was Living Horizon teilt, und ferne Mengen kosten dank der neuen *Vereinfachungsgröße* viel weniger.

### Server

#### Hinzugefügt
- Servereinstellungen hinzugefügt: Wähle, was Living Horizon teilt (Online-Spieler, Offline-Spieler und Kreaturen), bis zu welcher Entfernung, auf Wunsch nur zwischen Teammitgliedern, und welche Spieler oder Dimensionen nie geteilt werden. Sie stehen in `config/livinghorizon-server.json` und gelten innerhalb von Sekunden, ohne Neustart.

#### Behoben
- Fehler behoben, bei dem Spieler im Zuschauermodus oder unter Unsichtbarkeit für andere in der Ferne sichtbar waren, auch dort, wo sie sich abgemeldet haben.

#### Kompatibilität
- **Forge**: Fehler behoben, bei dem Spieler mit der Mod mit der Meldung „mismatched mod channel list“ von einem Forge-Server geworfen wurden, auf dem sie ebenfalls läuft. (Forge 1.20.2 und neuer.)

### Client

#### Hinzugefügt
- Discord-Schaltfläche in den Einstellungen der Mod hinzugefügt, auch auf Sodiums Seite, um mit einem Klick dem Discord von Living Horizon beizutreten und eine Frage zu stellen oder ein Problem zu melden.
- Die Version von Living Horizon in den Einstellungsbildschirmen und im Debug-Panel hinzugefügt, praktisch für einen Fehlerbericht.
- *Vereinfachungsgröße* hinzugefügt: Ferne Kreaturen, Spieler und Vögel werden zu vereinfachten Bildern, sobald sie auf dem Bildschirm kleiner als eine festgelegte Größe wirken (standardmäßig 10 Pixel), noch vor der *Vereinfachungsweite*. Was kaum zu sehen ist, lässt sich so viel günstiger zeichnen.

#### Geändert
- *Verdeckte auslassen* kostet mit vielen fernen Kreaturen und Spielern auf dem Bildschirm deutlich weniger, und Living Horizon hat im Hintergrund weniger zu tun.
- Die Fabric-, Quilt- und NeoForge-Builds für Minecraft 1.21 und 1.21.1 werden jetzt als Beta veröffentlicht, sodass sie auf CurseForge und in Launchern erscheinen, die Alpha-Versionen ausblenden.
- Ferne Kreaturen, Spieler und Vögel fordern jetzt pro Bild viel weniger Speicher vom Spiel an, was Ruckler verringert.
- Vögel hinter dir oder solche, die zu klein sind, um gesehen zu werden, werden nicht mehr gezeichnet.

#### Behoben
- Fehler behoben, bei dem ferne Kreaturen in der Leere schwebten, gezeichnet, wo unter ihnen noch kein Gelände sichtbar war, weder das des Spiels noch das von Voxy oder Distant Horizons.
- Weitere Fehlerbehebungen und Verbesserungen.

#### Kompatibilität
- **Forge**: Fehler behoben, bei dem sich Einzelspielerwelten gleich beim Öffnen mit der Meldung „mismatched mod channel list“ schlossen. (Forge 1.20.2 und neuer.)
- **Distant Horizons**: Fehler behoben, bei dem ferne Kreaturen im Einzelspielermodus auf seinen Hügeln und Bergen verschwanden oder stehen blieben.

## 0.11.0 — 2026-10-22

Ein Benchmark, der misst, was die Mod kostet, und sichereres Speichern auf Server und Client.

### Server

#### Geändert
- Der Server braucht weniger Zeit, um auszuwählen, welche Skins und Reittiere er an jeden Spieler sendet, und sendet lange Listen von Offline-Spielern in mehreren Teilen statt in einer einzigen Nachricht, die für das Spiel zu groß ist.
- Auf einem Server mit dieser Version brauchen auch die Spieler diese Version, um ferne Spieler zu sehen.

#### Behoben
- Fehler behoben, bei dem `livinghorizon-positions.dat` überschrieben wurde, wenn der Server die Datei nicht lesen kann: Sie wird jetzt als `livinghorizon-positions.dat.bad` aufbewahrt, und die Konsole meldet es.

### Client

#### Hinzugefügt
- Befehl `/livinghorizon benchmark` hinzugefügt: Er misst, was jeder Teil der Mod in deiner Welt kostet, und erstellt einen Bericht, den du einem Fehlerbericht beifügen kannst.
- `/livinghorizon benchmark world` hinzugefügt: Es erstellt eine Testwelt, die immer gleich ist, voller Kreaturen und Offline-Spieler, sodass sich Messungen von einem Durchlauf zum nächsten vergleichen lassen. Deine eigene Welt bleibt unberührt.
- *Max. Offline* hinzugefügt: Es begrenzt, wie viele Offline-Spieler gleichzeitig angezeigt werden, die nächsten zuerst (standardmäßig 256). Die übrigen erscheinen wieder, wenn du näher kommst.

#### Geändert
- Wenn die Mod auf dem Server zu alt oder zu neu für deine ist, steht im Log jetzt, welche aktualisiert werden muss, statt zu behaupten, der Server habe die Mod nicht.
- Offline-Spieler kosten in der Ferne weniger, und solche hinter Hügeln werden nicht mehr gezeichnet.

#### Behoben
- Fehler behoben, bei dem Offline-Spieler jenseits der *Spieler‐Sichtweite* angezeigt wurden.
- Fehler behoben, bei dem ferne Spielerpuppen zu Alex wurden, statt den Skin zu behalten, den sie aus der Nähe tragen, ob von einem Spieler oder aus einem Ressourcenpaket. (Minecraft 1.21.9 und neuer.)
- Fehler behoben, bei dem die Umhänge ferner Spielerpuppen in die Luft abstanden, statt herabzuhängen wie aus der Nähe. (Minecraft 1.21.9 und neuer.)
- Fehler behoben, bei dem ein Versehen beim Bearbeiten von `livinghorizon.json` von Hand die Datei löschte: Sie wird jetzt als `livinghorizon.json.bad` aufbewahrt, und das Log meldet es.
- Fehler behoben, bei dem die Dateien der gemerkten Kreaturen (die Living Horizon weiterhin in der Ferne anzeigt) und der Offline-Spieler beschädigt wurden, wenn das Spiel während des Speicherns geschlossen wurde. Eine beschädigte Datei wird als `.bad` aufbewahrt, statt geleert zu werden.
- Fehler behoben, bei dem das Spiel beim Beitritt zu einem Server mit vielen Offline-Spielern ruckelte.
- Fehler behoben, bei dem ein beschädigtes gespeichertes vereinfachtes Bild dem Spiel den Arbeitsspeicher ausgehen ließ: Es wird jetzt einfach neu erstellt.
- Fehler behoben, bei dem Online- und Offline-Spieler in einer Dimension aus einer Mod, etwa dem Aether, in einer anderen angezeigt wurden, etwa dem Twilight Forest. Auf einem Server braucht auch der Server diese Version.
- Weitere Fehlerbehebungen und Verbesserungen.

#### Kompatibilität
- **Photon und Distant Horizons**: Fehler behoben, bei dem Wasser mit eingeschalteter *Geländeverdeckung* seinen kahlen, schattigen Grund freilegte, wann immer eine ferne Kreatur oder ein ferner Spieler in Sicht war. (Minecraft 26.3.)
- **Oculus**: Fehler behoben, bei dem ferne Kreaturen mit einem Shaderpaket hinter dem Gelände von Distant Horizons verschwanden, schlimmer mit wachsender Sichtweite. (Forge.)
- **Entity Culling**: Fehler behoben, bei dem ferne Kreaturen und Spieler in hohem Tempo den Kopf schüttelten, mit Entity Culling allein oder zusammen mit Chloride.
- **Voxy**: Fehler behoben, bei dem ferne Kreaturen auf seinem Gelände ab einer bestimmten Entfernung in der Nebelfarbe verblassten; sie bekommen jetzt denselben Nebel wie die Landschaft um sie herum. (Ohne Shader.)

## 0.10.0 — 2026-10-20

Vorhang auf für Living Horizon auf Servern: jeder Spieler, jede Kreatur und jeder Offline-Spieler, geteilt in jeder Entfernung.

### Server

#### Hinzugefügt
- Vorhang auf für Living Horizon auf Servern! Lege die JAR-Datei in den Ordner `mods` des Servers (Fabric, Quilt, NeoForge oder Forge, dazu die Fabric API auf Fabric und Quilt). Es ist keine Einrichtung nötig, und sie ersetzt das Datenpaket.
- Spieler-Teilen in Echtzeit hinzugefügt: Der Server sendet die Position jedes Spielers fünfmal pro Sekunde an die Spieler, die die Mod haben, mit Skin, Rüstung, gehaltenen Gegenständen und Reittier.
- Teilen von Kreaturen hinzugefügt: Der Server sendet die Kreaturen im Umkreis von 2048 Blöcken um jeden Spieler, selbst solche, denen dieser Spieler nie begegnet ist (Tiere, Dorfbewohner, Golems, Hilfsgeister und Boote), mit Sattel, Geschirr, Rüstung oder Truhe.
- Teilen von Offline-Spielern hinzugefügt: Der Server merkt sich, wo sich jeder Spieler abgemeldet hat, sein Aussehen, sein Reittier und wann er gegangen ist, und gibt das an alle weiter, auch an Spieler, die später beitreten.
- Die Spieler aus der Zeit vor der Installation hinzugefügt: Beim ersten Start findet der Server die Spieler, die die Welt bereits kannte, und zeigt sie als Offline-Spieler dort, wo sie gegangen sind, mit ihrer Ausrüstung.
- Speichern mit der Welt hinzugefügt: Alles wird in `livinghorizon-positions.dat` im Weltordner aufbewahrt. Eine Kreatur wird vergessen, wenn ihr Chunk geladen wird und sie nicht mehr da ist.
- LAN-Welten hinzugefügt: Eine im LAN geöffnete Welt teilt alles über das Spiel des Hosts, ohne dass sonst etwas installiert werden muss.
- Spieler ohne die Mod können trotzdem beitreten; der Server sendet ihnen einfach nichts.
- Halte die Mod sowohl auf dem Server als auch in den Spielen der Spieler aktuell: Ein Spiel, das die Nachrichten des Servers nicht versteht, ignoriert sie.
- Datenschutz: Der Server teilt die Position jedes Spielers mit allen Spielern, die die Mod haben, in jeder Entfernung. Informiere deine Spieler unbedingt darüber.
- Das Datenpaket wird nicht mehr verwendet: Entferne es aus dem Ordner `datapacks` der Welt. Koordinaten laufen nicht mehr über die Anzeigetafel, daher erscheinen sie nicht mehr in den Punkteständen oder in der Seitenleiste.

#### Behoben
- Fehler behoben, bei dem die Spieler, die noch auf einem Server oder in einer LAN-Welt waren, beim Schließen verschwanden: Sie bleiben jetzt als Offline-Spieler dort, wo sie waren.

### Client

#### Hinzugefügt
- Jeden Spieler in jeder Entfernung hinzugefügt: Auf einem Server mit der Mod siehst du jetzt alle anderen Spieler, wo auch immer sie sind, mit Skin, Rüstung, gehaltenen Gegenständen und Reittier.
- Kreaturen, denen du nie begegnet bist, hinzugefügt: Auf einem Server mit der Mod erscheinen ferne Kreaturen sofort, selbst solche, in deren Nähe du nie warst, mit Sattel, Geschirr, Rüstung oder Truhe.
- Offline-Spieler beim Beitritt hinzugefügt: Du siehst sie dort, wo sie gegangen sind, mit ihrem Aussehen und ihrem Reittier, selbst wenn sie gegangen sind, bevor du kamst.
- Offline-Spieler im Einzelspielermodus hinzugefügt: Die deiner Welt erscheinen, sobald du sie öffnest, auch die aus der Zeit vor der Installation der Mod.
- Ferne Kreaturen und Offline-Spieler erscheinen jetzt, sobald du beitrittst, nicht erst ein paar Sekunden später.
- Du kannst weiterhin Servern ohne die Mod beitreten: Dort werden nur die Kreaturen angezeigt, denen du bereits begegnet bist, ohne ferne Spieler, und das Log weist einmal darauf hin.

#### Geändert
- Ferne Spieler werden jetzt nur noch anhand der Positionen platziert, die der Server teilt. Die Schätzung über die Ortungsleiste entfällt, ebenso die Einstellung *Zeit für verlorene Spieler*.

#### Behoben
- Fehler behoben, bei dem ein ferner Spieler auf einem Glücklichen Ghast einen zweiten Ghast neben sich hatte und einer, der bei deinem Beitritt bereits ritt, mitten in der Luft schwebte.
- Fehler behoben, bei dem ein Glücklicher Ghast dort wieder auftauchte, wo er zuerst geritten wurde, und zurückflog, sobald sein ferner Reiter abstieg: Er bleibt jetzt dort, wo er zurückgelassen wurde.
- Fehler behoben, bei dem ein ferner Spieler, der seinen Skin wechselt, in der Ferne den alten behielt.
- Fehler behoben, bei dem ein Spieler, der sich in einem Boot abmeldet, seitlich saß, statt in dieselbe Richtung wie das Boot zu schauen.
- Fehler behoben, bei dem ein ferner Spieler auf einem Pferd darin versank oder auf seiner Kruppe saß, als vollständiges Modell oder als vereinfachtes Bild.
- Fehler behoben, bei dem ein Spieler, der sich auf einem Pferd abmeldet, eine Kopie des Pferdes neben dem hinterließ, auf dem er sitzt.
- Weitere Fehlerbehebungen und Verbesserungen.

#### Kompatibilität
- **Mod Menu**: Fehler behoben, bei dem die Schaltflächen Website und Issues auf der Seite der Mod ausgegraut waren. (Fabric.)

## 0.9.0 — 2026-10-19

### Behoben
- Fehler behoben, bei dem Spieler, die sich beim Schwimmen abgemeldet haben, im Wasser stehen blieben: Sie warten jetzt am nächsten Ufer oder rudern ein Boot, wenn das Ufer mehr als 10 Blöcke entfernt ist.
- Fehler behoben, bei dem mit einem Shaderpaket wie Photon das Wasser um Offline-Spieler, die ein Boot rudern, durchsichtig wurde und um ferne Boote in einem großen Quadrat verschwand.
- Fehler behoben, bei dem Offline-Spieler, die in der Ferne ein Boot rudern, ohne es dazustehen schienen, während ihr vereinfachtes Bild erstellt wurde.
- Weitere Fehlerbehebungen und Verbesserungen.

## 0.8.0 — 2026-10-18

Offline-Spieler reiten ihre Reittiere, ferne Spieler bekommen eine eigene Einstellung, und Living Horizon spricht jetzt 12 weitere Sprachen.

### Hinzugefügt
- *Vereinfachte Spieler* hinzugefügt, eine Einstellung, um ferne Spieler als vollständige 3D-Modelle zu behalten, während ferne Kreaturen weiterhin zu vereinfachten Bildern werden.
- 12 Sprachen hinzugefügt: Deutsch, Spanisch, Italienisch, brasilianisches Portugiesisch, Polnisch, Türkisch, Russisch, Ukrainisch, vereinfachtes und traditionelles Chinesisch, Japanisch und Koreanisch.
- Reittiere für Offline-Spieler hinzugefügt: Ein Spieler, der sich auf einem Pferd, in einem Boot oder auf einem Glücklichen Ghast abgemeldet hat, reitet damit weiter in der Gegend umher, in der er gegangen ist.
- Kontrolle über den Grafikspeicher hinzugefügt: Der Bildschirm *Vereinfachte Objekte …* zeigt, wie viel Grafikspeicher die Bilder von Kreaturen und Spielern belegen, und zwei neue Einstellungen legen für beide jeweils eine Grenze fest.

### Geändert
- Jede Einstellung hat jetzt einen klareren Namen und eine klarere Beschreibung im Stil der Optionen von Minecraft selbst, und Entfernungsregler nutzen die volle Bildschirmbreite.
- Offline-Spieler laufen jetzt eine kleine Runde um den Ort, an dem sie gegangen sind, und werden in der Ferne wie Online-Spieler zu vereinfachten Bildern, ob sie stehen, sitzen, liegen oder im Bett sind.
- In der Ferne bildet ein Spieler auf einem Pferd, in einem Boot, einer Lore oder auf einem anderen Reittier jetzt mit diesem ein einziges vereinfachtes Bild, viel leichter als zwei vollständige Modelle.
- Ab etwa hundert fernen Spielern werden die zusätzlichen jetzt ebenfalls zu vereinfachten Bildern, statt vollständige Modelle zu bleiben.

### Behoben
- Fehler behoben, bei dem ferne Kreaturen nach dem Ändern der Fenstergröße durch Hügel schienen, auch durch die von Voxy und Distant Horizons.
- Weitere Fehlerbehebungen und Verbesserungen.

### Kompatibilität
- **Sodium**: Die Einstellungen von Living Horizon in den *Grafikeinstellungen* von Sodium hinzugefügt, auf eigenen Seiten. (Sodium 0.8 und neuer.)
- **Distant Horizons**: Fehler behoben, bei dem ferne Spieler, Offline-Spieler und Schleime unter seinem Gelände verschwanden. (Minecraft 26.1 und neuer.)
- **Distant Horizons**: Fehler behoben, bei dem sein Gelände in Kreaturen und Spieler schnitt, die davor stehen. (Minecraft 26.1 und neuer.)
- **Distant Horizons**: Fehler behoben, bei dem ferne Kreaturen flackerten und sein Gelände bei jedem Schritt vor ihnen wackelte, mit eingeschalteter Gehbewegung. (Minecraft 26.1 und neuer.)

## 0.7.0 — 2026-10-17

Offline-Spieler erwachen dort zum Leben, wo sie gegangen sind, und Vögel werden zu kleinen 3D-Modellen.

### Hinzugefügt
- Vorhang auf für lebendige Offline-Spieler! Sie spazieren umher, sitzen, sehen sich Truhen und Arbeitsblöcke an, gehen nachts ins Bett und heben ihren Schild, wenn sie getroffen werden oder Monster nahe kommen; sie bleiben immer auf dem Boden, fallen, wenn du den Block unter ihnen abbaust, und klettern wieder hinauf, wenn du sie eingräbst.
- Zusatz *(offline)* nach den Namen von Offline-Spielern hinzugefügt, und wenn du einen aus der Nähe ansiehst, erfährst du, wann er zuletzt gesehen wurde. Ihre Namen oder die Offline-Spieler selbst lassen sich in den Einstellungen ausblenden.
- 3D-Vögel hinzugefügt: kleine Modelle wie die Kreaturen von Minecraft, die mit den Flügeln schlagen, sitzend auf ihren Beinen stehen und in der Ferne zu vereinfachten Bildern werden. Die Einstellung *Vogelstil* bringt die alten 2D-Vögel zurück.
- Hmm … Ich dachte, ich hätte etwas am Himmel gesehen. 😉

### Geändert
- Ferne Schleime, Magmawürfel und Kaninchen bewegen sich jetzt hüpfend fort, statt zu gleiten; Schleime werden bei der Landung zusammengedrückt, und Hühner schlagen mit den Flügeln, wenn sie einen Block hinabsteigen.
- Enten fliegen jetzt gemeinsam auf, wenn du dich näherst, und landen weiter entfernt auf dem Wasser, statt für immer zu verschwinden.

### Behoben
- Fehler behoben, bei dem durch ein Fernrohr gesehene ferne Kreaturen erstarrten: Sie zählen jetzt mit ihrer vergrößerten Größe für *Min. Animationsgröße* und laufen weiter, wenn sie groß wirken.
- Fehler behoben, bei dem sich ferne Kreaturen beim Öffnen einer Welt auf der Stelle drehten, statt von Anfang an zu laufen und zu grasen.
- Fehler behoben, bei dem Meisen, Rotkehlchen und Enten hin und her flitzten, in der Luft schwebten, im Laub standen oder auf trockenem Land schwammen. Enten schwimmen jetzt auf ihrem Teich umher, statt direkt neben dir aufzutauchen, nur um davonzufliegen, und Rotkehlchen und Meisen hüpfen mehr und fliegen seltener davon.
- Weitere Fehlerbehebungen und Verbesserungen.

### Kompatibilität
- **Forge, NeoForge und Quilt**: Fehler behoben, bei dem für Living Horizon die falsche Lizenz in der Modliste angezeigt wurde.

## 0.6.0 — 2026-10-15

Vereinfachte Bilder ferner Kreaturen bleiben jetzt von einer Sitzung zur nächsten erhalten, und Living Horizon bekommt ein neues Symbol.

### Hinzugefügt
- Speichern der vereinfachten Bilder ferner Kreaturen auf der Festplatte hinzugefügt, von einer Sitzung zur nächsten wiederverwendet; sie werden nur nach einer Änderung der Ressourcenpakete, der Mods oder der Spielversion neu erstellt.

### Geändert
- Living Horizon hat ein neues Pixel-Art-Symbol: Steve im Vordergrund, umgeben von Kreaturen, Dorfbewohnern, Spielern und Vögeln bis hin zu den Bergen.
- Im Einzelspielermodus teleportieren sich ferne Kreaturen viel seltener oder eilen an einen anderen Ort, wenn du zurückkommst: Sie folgen den echten Kreaturen, solange das Spiel diese bewegt, und verschwinden, wenn diese sterben.

### Behoben
- Fehler behoben, bei dem zwei Kreaturen mit demselben Namen, etwa Dorfbewohner in verschiedener Kleidung, im Bildschirm *Vereinfachte Objekte* flackerten, weil sie ihre Plätze tauschten.
- Fehler behoben, bei dem dünne dunkle Linien und schwarze Sprenkel an der Ober- oder Unterkante der vereinfachten Bilder ferner Kreaturen erschienen und lange Kreaturen wie Pferde und Schnüffler an Schnauze oder Schwanz abgeschnitten wurden.
- Fehler behoben, bei dem das Spiel mit vereinfachten Bildern langsamer wurde: Dieselben Kreaturen werden nicht mehr immer wieder neu gezeichnet, und ähnlich aussehende Kreaturen teilen sich ein einziges Bild.
- Weitere Fehlerbehebungen und Verbesserungen.

### Kompatibilität
- **GeckoLib**: Absturz einer Welt wenige Sekunden nach dem Laden behoben, der auftrat, sobald eine Kreatur aus einer GeckoLib-Mod in der Ferne gesehen worden war. Diese Kreaturen werden in der Ferne noch nicht angezeigt. (Minecraft 1.21.2 bis 1.21.8.)

## 0.5.0 — 2026-10-13

Vereinfachte Bilder sehr ferner Kreaturen und Spieler kommen nach Minecraft 1.20.1 bis 1.21.8.

### Hinzugefügt
- *Vereinfachte Objekte* auch für diese Versionen hinzugefügt: Sehr ferne Kreaturen und Spieler können als vereinfachte Bilder angezeigt werden, was deinem Rechner viel Arbeit abnimmt. (Minecraft 1.20.1 bis 1.21.8.)

### Behoben
- Absturz behoben, der beim Öffnen des Bildschirms *Vereinfachte Objekte* auftrat. (Minecraft 1.21.8 und älter.)
- Fehler behoben, bei dem Kreaturen, die bereits um dich herum waren, als du einer Welt beigetreten bist, am Horizont fehlten und nur die erschienen, denen du danach begegnet bist.
- Weitere Fehlerbehebungen und Verbesserungen.

### Kompatibilität
- **Forge**: Absturz behoben, der mit installierter Mod beim Start auftrat. (Minecraft 1.20.1 bis 1.20.4.)

## 0.4.2 — 2026-10-12

### Behoben
- Fehler behoben, bei dem eine Kreatur, die sich über deine Sichtweite hinaus bewegt, kurz verschwand oder sich in eine andere Richtung drehte.
- Weitere Fehlerbehebungen und Verbesserungen.

### Kompatibilität
- **Voxy und Distant Horizons**: Fehler behoben, bei dem die Kleidung eines Dorfbewohners, ein gehaltener Gegenstand oder die äußere Schicht eines Schleims durch ihre Hügel schien, während der Rest der Kreatur verdeckt war. (Minecraft 1.21.9 und neuer, mit Distant Horizons oder mit Voxy und Shadern.)

## 0.4.1 — 2026-10-11

### Kompatibilität
- **Shaderpakete**: Fehler behoben, bei dem als vereinfachte Bilder angezeigte ferne Kreaturen mit Iris-Shaderpaketen wie Photon oder Complementary zu dunkel waren; sie werden jetzt wie vollständige Modelle von der Sonne beleuchtet.
- **Photon mit Voxy**: Fehler behoben, bei dem ferne Kreaturen den Schatten des Geländes hinter ihnen zeigten; das Wasser von Voxy sieht wieder aus, wie es soll.
- **Voxy und Distant Horizons**: Fehler behoben, bei dem ferne Kreaturen durch ihre Hügel schienen. (Minecraft 26.1; Minecraft 26.2 und neuer mit Shadern, auch mit älteren Iris-Versionen; Minecraft 26.3 mit installiertem Iris.)
- **Voxy**: Fehler behoben, bei dem Voxy 0.2.18 nicht unterstützt wurde: Ferne Kreaturen stehen wieder auf seinem Gelände und scheinen nicht mehr durch seine Hügel.
- **Distant Horizons**: Fehler behoben, bei dem ferne Kreaturen von Hügeln verdeckt wurden, die gar nicht vor ihnen liegen. (Mit dem TAAU-Upscaling von Photon.)

## 0.4.0 — 2026-10-10

Qualitätsvoreinstellungen, Animationseinstellungen und ein automatischer erster Scan machen den Horizont leichter einzurichten und von Anfang an lebendig.

### Hinzugefügt
- Automatischen ersten Scan hinzugefügt: Wenn du eine Einzelspielerwelt zum ersten Mal betrittst, sucht Living Horizon sofort nach den Kreaturen im Umkreis von 32 Chunks, damit der Horizont von Anfang an lebt. Der Scanradius wird jetzt wie die Sichtweite in Chunks eingestellt.
- Zwei Animationsregler hinzugefügt, die die Animation ferner Kreaturen beenden, die auf dem Bildschirm zu klein oder zu weit entfernt sind, um die Leistung zu verbessern.
- Qualitätsvoreinstellungen hinzugefügt: Niedrig, Normal, Hoch und Ultra legen mit einem Klick fest, wie viele ferne Kreaturen und Vögel du siehst und wie weit. Hoch und Ultra sind für leistungsstarke Rechner gedacht.

### Behoben
- Fehler behoben, bei dem ferne Kreaturen ohne Shader kurz schwarz wurden, vor allem im Flug.
- Weitere Fehlerbehebungen und Verbesserungen.

## 0.3.2 — 2026-10-09

### Kompatibilität
- **Voxy und Photon**: Fehler behoben, bei dem ferne Kreaturen mit dem TAAU-Upscaling von Photon von den falschen Hügeln verdeckt wurden.

## 0.3.1 — 2026-10-08

### Kompatibilität
- **Voxy und Distant Horizons**: Fehler behoben, bei dem ferne Kreaturen durch ihre Hügel schienen, statt sich wie in neueren Versionen dahinter zu verstecken. (Minecraft 1.20 bis 1.21.4.)
- **Distant Horizons**: Unterstützung für Distant Horizons 2.3 und neuer hinzugefügt, nicht nur für die neueste Version.

## 0.3.0 — 2026-10-07

Ferne Kreaturen verstecken sich jetzt auch mit dem Vulkan-Renderer des Spiels hinter Hügeln.

### Hinzugefügt
- Vulkan-Unterstützung hinzugefügt: Mit dem Vulkan-Renderer des Spiels verstecken sich ferne Kreaturen ebenfalls hinter Hügeln, auch hinter dem Gelände von Distant Horizons.

### Kompatibilität
- **Distant Horizons**: Fehler behoben, bei dem ferne Kreaturen ohne Shader in seinem Gelände verblassten.
- **Distant Horizons**: Fehler behoben, bei dem Schlieren dort auftraten, wo die normale Sichtweite endet.

## 0.2.0 — 2026-10-07

Die erste Version von Living Horizon: Kreaturen, Spieler und Vögel leben jenseits deiner Sichtweite am Horizont weiter.

### Hinzugefügt
- Vorhang auf für ferne Kreaturen! Tiere, Dorfbewohner und Golems bleiben jenseits deiner Sichtweite am Horizont lebendig, grasen und streifen umher.
- Ferne Spieler hinzugefügt: Andere Spieler laufen in der Ferne weiter, mit ihrem Skin, ihrer Rüstung und ihrem Reittier, und Spieler, die sich abmelden, schlafen dort weiter, wo sie gegangen sind.
- Vögel hinzugefügt: Schwärme, Gänse im V-Flug, Möwen über der Küste und nachts Fledermäuse bringen Leben in den Himmel.
- Verbergen ferner Kreaturen hinter Hügeln hinzugefügt: Sie werden nicht gezeichnet, damit das Spiel flüssig läuft.
- Vereinfachte Bilder sehr ferner Kreaturen und Spieler hinzugefügt, viel leichter zu zeichnen, wenn es viele davon gibt. Standardmäßig aus.
- Scan der Umgebung hinzugefügt: Im Einzelspielermodus liest er die Kreaturen der Chunks um dich herum ein, damit sie sofort am Horizont erscheinen, ohne dass du ihnen zuerst begegnen musst.
- Einstellungsbildschirm hinzugefügt: Eine Schaltfläche *Living Horizon …* im Menü Optionen öffnet die Einstellungen der Mod, mit der Welt weiterhin sichtbar im Hintergrund, und eine Schaltfläche stellt die Standardwerte wieder her.
- Logo für Living Horizon in der Modliste und in der Liste der Datenpakete hinzugefügt.

### Kompatibilität
- **Distant Horizons**: Unterstützung hinzugefügt, ebenso für Voxy.
- **Quilt, NeoForge und Forge**: Unterstützung hinzugefügt, von Minecraft 1.20 bis 26.3.
