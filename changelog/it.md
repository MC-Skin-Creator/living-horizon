# Living Horizon — Registro delle modifiche

## Prossima versione

## 0.24.0 — 2026-12-27

### Server

#### Aggiunte
- Aggiunti i giocatori disconnessi alla barra localizzatrice dei giocatori con la mod. I proprietari dei server possono disattivarlo con `offlineInLocatorBar` in `config/livinghorizon-server.json`, e nessuno viene indicato dove la regola di gioco della barra localizzatrice è disattivata. (Minecraft 1.21.6 e successivi.) (#572)

#### Correzioni
- Risolto un problema per cui i giocatori appena morti venivano mostrati in piedi dove erano caduti finché non rinascevano. (#548)
- Risolto un problema per cui le volpi, le rane, i lupi, le mucche, i maiali e le galline lontani condivisi dal server apparivano con l'aspetto abituale invece di quello del loro bioma. (#571)

### Client

#### Aggiunte
- Aggiunta l'opzione *Comparsa graduale*: le creature lontane compaiono e scompaiono a poco a poco, invece che di colpo, quando entrano nella distanza a cui sono mostrate o ne escono. Attiva di default, in *Generale*, per le creature semplificate; attraverso un cannocchiale compaiono comunque di colpo. (#573)
- Aggiunto il supporto per Minecraft 26.4.1, su Fabric, NeoForge e Forge. (#555)
- Aggiunti i giocatori disconnessi più vicini alla barra localizzatrice, con un anello vuoto dove quelli connessi sono un punto pieno, e *Disconnessi sulla barra* per toglierli. La barra appare ora anche senza nessun altro connesso. Su un server senza la mod, o con una versione precedente, compaiono solo quando la barra è già visibile. (Minecraft 1.21.6 e successivi.) (#572)
- Aggiunti i tuoi FPS nell'angolo delle opzioni della mod, per vedere quanto costa ciascuna. (#558)
- Aggiunta l'opzione *FPS obiettivo*, disattivata di default: scegli una frequenza e la mod disegna più creature, entità, giocatori e uccelli lontani, e più distanti, finché il gioco regge, e meno quando è più lento. Le opzioni lo mostrano in diretta, e le tue tornano appena la disattivi. (#558)
- Aggiunta la memoria video rimasta sulla tua scheda grafica, sempre visibile sopra le impostazioni, con quanto occupano all'incirca le immagini semplificate con le impostazioni scelte, e un errore quando è piena o quando queste impostazioni possono occuparne più di quanta ne resta. Non tutte le schede grafiche dicono quanta è libera. (#558)
- Aggiunto un messaggio di benvenuto la prima volta che apri le opzioni della mod, con un link al server Discord, per fare una domanda, segnalare un problema o aiutare a migliorare la mod. (#537)

#### Modifiche
- Le grandi folle di creature lontane occupano molto meno tempo del gioco, che siano fuori dalla vista, nascoste dietro le colline o ferme. Con *Creature indovinate* attivo e una *Visibilità creature* ampia, il gioco inoltre non ha più un piccolo scatto ogni secondo. (#531)
- Le creature indovinate ora hanno l'aspetto del bioma in cui si trovano: volpi, rane, lupi (Minecraft 1.20.6 e successive), mucche, maiali e galline (Minecraft 1.21.5 e successive). (#571)
- Le creature indovinate ora camminano fino alle creature vere quando ti avvicini, invece di sparire quando compaiono quelle vere. Se sono più di quelle vere, quelle in eccesso si uniscono alle creature vere della loro specie lì vicino, o spariscono. (#571)
- *Salta creature nascoste* pesa meno sugli FPS, soprattutto senza Voxy, Distant Horizons o un'altra mod di terreno lontano. (Con OpenGL.) (#549)
- La schermata *Immagini semplificate* ha un nuovo aspetto: cerca una figura, girala con il mouse per vederla da ogni lato e guarda ognuna delle sue immagini. Si apre anche da *Opzioni diagnostiche*. (#558)
- Guardare attraverso un cannocchiale non riporta più le creature lontane al loro modello 3D completo: *Distanza di semplificazione* e *Dimensione di semplificazione* ora valgono lì come altrove. (#565)
- La memoria video delle immagini semplificate segue ora quella libera sulla tua scheda grafica, e una parte viene restituita quando sta per finire. Disattiva *Memoria immagini automatica* per impostarla tu; i valori che avevi già cambiato restano. (#558)

#### Correzioni
- Risolto un problema per cui le barche lontane venivano disegnate una volta per ogni giocatore a bordo, o giravano quando un giocatore a bordo si guardava intorno. (#548)
- Risolto un problema per cui una copia in piedi di una creatura appariva per un attimo vicino a dove era appena morta. (#548)
- Risolto un problema per cui *Indovina creature* non finiva mai su un server che condivide il suo seme, senza più creature indovinate fino al rientro. (#571)
- Corrette le creature lontane che fluttuavano nel cielo dove il terreno non è ancora stato caricato, entro la distanza di rendering. (#571)
- Risolto un problema per cui le creature oltre *Visibilità creature* venivano ancora disegnate come immagini semplificate finché il server le inviava. (#573)
- Risolto un problema per cui le creature lontane apparivano come modelli 3D completi mentre venivano create le loro immagini semplificate, rallentando il gioco quando erano migliaia, con o senza shader. Ora appaiono quando la loro immagine è pronta. (#565)
- Risolto un problema per cui le creature che camminano nelle immagini ottaedriche apparivano allungate o tagliate a ogni passo viste dall'alto, con *Immagini animate* attivo. La loro camminata occupa un po' più di memoria video. (#532)
- Corretto: *Visibilità creature* e *Limite creature* non mostravano più creature finché non si chiudevano le opzioni, in giocatore singolo. (#558)
- Risolto un problema per cui gli occhi degli enderman sembravano più grandi e luminosi nelle immagini ottaedriche che nei loro modelli 3D. (Senza shader.) (#544)
- Risolto un bordo scuro attorno alle gelatine e alle altre parti trasparenti delle immagini semplificate. (#544)
- Risolto un problema per cui le immagini semplificate dei villici lontani perdevano a volte gli abiti del loro bioma o della loro professione. (Minecraft 1.21.9 e successive.) (#514)
- Risolto un problema per cui guardare attraverso un cannocchiale faceva disegnare migliaia di creature lontane attorno a ciò che mostra, rallentando il gioco. (#565)
- Altre correzioni e miglioramenti.

#### Compatibilità
- **Pacchetti di shader**: Risolto un problema per cui le creature lontane mantenevano ancora il loro modello 3D quando ce n'erano migliaia in vista con *Creature semplificate* su *Ottaedrico*. In folle simili le loro immagini possono ora essere un po' meno nitide e occupare fino a 256 MB di memoria video. (#565)
- **Distant Horizons**: Aggiunto il supporto per la versione 3.5 e la sua distanza di visibilità molto più ampia: con *Solo sul terreno* attivo, le creature lontane non restano più nascoste sulle terre lontane che mostra con pochi dettagli. (#563)
- **Distant Horizons**: Risolto un problema per cui le creature lontane sparivano davanti al suo terreno, senza shader e con *Nascondi dietro i rilievi* attivo. (Minecraft 26.2 e precedenti.) (#563)
- **Distant Horizons**: Risolto un problema per cui le creature lontane a volte tardavano ad apparire o a mettersi a camminare. (Distant Horizons da 2.4 a 3.2.) (#563)
- **Distant Horizons**: Risolto un problema per cui le creature lontane si vedevano attraverso le sue colline con le sue versioni da 3.0 a 3.2. (Minecraft 26.1.) (#563)
- **Distant Horizons**: Risolto un problema per cui le creature lontane non avevano la sua nebbia e risultavano nitide sul suo terreno annebbiato. (Minecraft da 1.21.3 a 1.21.11.) (#563)
- **Distant Horizons**: Risolto un problema per cui tutte le creature lontane sparivano, con *Solo sul terreno* attivo, quando passa a una versione che Living Horizon non sa ancora leggere. Lo stesso con Voxy, Lodistance, Farfield, Far View ed Ecstatic. (#563, #569)
- **Voxy e Distant Horizons**: Aggiunte le creature indovinate sui server senza la mod, o che non condividono il loro seme, in base ai biomi del terreno lontano. Sono adatte al luogo, ma non sono le vere creature del server. (#571)
- **Distant Horizons**: Risolto un problema per cui i gabbiani mancavano dalle coste lontane. (#571)
- **Forge**: Aggiunto il supporto anche per Minecraft 26.4. (#555)
- **Ixeris**: Risolto un problema per cui le immagini semplificate delle creature lontane apparivano completamente rosse. (Minecraft 26.3 e successive.) (#514)
- **Pacchetti di shader**: Risolto un problema per cui le immagini ottaedriche delle creature lontane sembravano più chiare e piatte dei loro modelli 3D, soprattutto di giorno, e i loro occhi luminosi si spegnevano di notte. (Minecraft 1.21.6 e successive.) (#544)
- **Small Ships**: Risolto un problema per cui le navi lontane con giocatori a bordo venivano disegnate più volte, fuori posto o girate nel verso sbagliato. (#548)
- **Voxy**: Risolto un problema per cui le creature lontane non apparivano mai oltre la distanza di visibilità con le sue versioni più vecchie. (Voxy 0.2.6 e precedenti.) (#569)
- **Voxy**: Risolto un problema per cui il gioco si bloccava definitivamente quando disattivi Voxy nelle sue impostazioni, o lo ricarichi con `/voxy reload`, mentre sei in un mondo. (#569)

## 0.23.0 — 2026-12-25

### Client

#### Aggiunte
- Mmm… qualcosa ha appena attraversato il cielo notturno? 😉

## 0.22.1 — 2026-12-23

### Client

#### Modifiche
- Le immagini semplificate delle creature lontane sono pronte prima, soprattutto con Vulkan. (#554)

#### Correzioni
- Risolto un crash quando creature luminose, come i blaze, vengono disegnate in lontananza come immagini semplificate, nei mondi con molte creature diverse. (#545)
- Altre correzioni e miglioramenti.

#### Compatibilità
- **Pacchetti di shader**: Risolto un problema per cui le creature lontane mantenevano il loro modello 3D quando ce n'erano molte in vista con *Creature semplificate* su *Ottaedrico*. (#554)

## 0.22.0 — 2026-12-20

Supporto per Minecraft 26.4, un modo di semplificazione per ogni tipo di figura e immagini semplificate più leggere e nitide.

### Server

#### Modifiche
- L'aggiornamento completo che il server invia ogni cinque secondi ora è distribuito nell'arco di quei secondi, pochi giocatori alla volta, così i server affollati scattano meno. (#481)

#### Correzioni
- Risolto un problema per cui i server con molte creature avevano picchi di lag ogni pochi secondi, e ogni minuto mentre salvano ciò che condividono. Inoltre i server si avviano più in fretta: i giocatori che il mondo aveva prima della mod vengono letti solo la prima volta. (#212)

### Client

#### Aggiunte
- Aggiunto il supporto per Minecraft 26.4, su Fabric e NeoForge, con le impostazioni anche nelle impostazioni grafiche di Sodium. Forge e Quilt non sono ancora supportati su questa versione. (#369)
- Aggiunto alla descrizione di ogni impostazione di *Semplificazione* il suo impatto sulle prestazioni, da *Basso* ad *Alto*, come fa Sodium per le proprie, per scegliere più facilmente cosa abbassare su un computer meno potente. (#444)

#### Modifiche
- Le immagini ottaedriche ora occupano molta meno memoria video, senza differenze visibili, anche con pacchetti di risorse dai molti colori, così ne entrano molte di più in *Memoria immagini creature* e *Memoria immagini giocatori*. (#464)
- *Creature semplificate*, *Entità semplificate* e *Giocatori semplificati* ora scelgono ciascuno tra *No*, *Classico* e *Ottaedrico*, e *Uccelli semplificati* tra *No* e *Classico*: le creature possono tenere immagini ottaedriche mentre i giocatori usano quelle classiche. Il pulsante separato *Modo ottaedrico* non c'è più; le tue scelte attuali vengono mantenute. (#444)

#### Correzioni
- Risolto un problema per cui le immagini semplificate mostravano a volte pezzi di un'altra creatura, come un blaze con parti di una mucca. (Minecraft da 1.20.1 a 1.21.5.) (#493)
- Risolto un problema per cui le creature lontane lampeggiavano quando una collina le nascondeva quasi del tutto. (#529)
- Risolto un problema per cui le creature lontane sparivano e riapparivano di continuo, anche stando fermi, nei mondi in cui hai incontrato molte creature. (#529)
- Risolto un problema per cui le creature sparivano per un istante vicino alla *Distanza di semplificazione* passando dalla loro immagine semplificata al loro modello. (#501)
- Risolto un problema per cui le creature lontane correvano al loro posto quando ti avvicinavi in giocatore singolo: ora ci vanno camminando. (#529)
- Risolto un problema per cui le creature sparivano al limite di una distanza di visibilità corta e ricomparivano altrove andando avanti e indietro. (#529)
- Risolto un problema per cui le immagini ottaedriche apparivano più sottili e sfocate dei loro modelli, soprattutto di fronte: un cavallo o una gallina visti di fronte non si riducono più a una sottile striscia, e gli occhi di un villico o il grugno di un maiale sono nitidi come nelle immagini classiche. (#464)
- Risolto un problema per cui le creature lontane restavano modelli 3D completi una volta piena *Memoria immagini creature*, dopo aver cambiato *Mappa normale* o *Griglia ottaedrica*, attivato o disattivato un pacchetto di shader, cambiato modo di semplificazione o incontrato un nuovo tipo di creatura. (#464)
- Risolto un problema per cui le immagini semplificate di blaze e allevianti, e gli occhi di ragni ed enderman, si spegnevano nella notte invece di brillare come le creature stesse, con o senza shader. (#492)
- Risolto un problema per cui le immagini semplificate delle creature e dei giocatori lontani non tornavano più dopo un cambio di pacchetto di risorse con Vulkan, fino al riavvio del gioco. (Minecraft 26.2 e successive.) (#494)
- Altre correzioni e miglioramenti.

#### Compatibilità
- **Book of Dragons**: Risolto un problema per cui i draghi lontani si vedevano attraverso le colline di Voxy e Distant Horizons. (Forge 1.20.1 e NeoForge 1.21.1.) (#443)
- **Alex's Mobs**: Risolto un problema per cui anaconde, serpenti d'ossa, centopiedi delle caverne e vermi del vuoto mostravano solo la testa o si sfaldavano in lontananza, ogni parte che se ne andava per conto suo; ora mantengono tutto il corpo, con i loro colori, e restano dove sono stati visti l'ultima volta. (#435)
- **Cobblemon**: Risolto un problema per cui i Pokémon lontani si trasformavano in un altro Pokémon a caso una volta fuori vista; ora mantengono specie, forma e colori cromatici. (#432)
- **Distant Horizons**: Più leggero per gli FPS insieme a esso: su Minecraft 26.3, nascondere le creature dietro le sue colline e tenerle fuori dalla sua dissolvenza ora riguarda solo la parte dello schermo in cui si trovano. (#438)
- **Distant Horizons**: Risolto uno stacco netto, visibile soprattutto sull'acqua, dove il terreno del gioco incontra il suo: i due tornano a fondersi gradualmente. (Minecraft 26.3 e successive, senza pacchetto di shader.) (#530)
- **Farfield**: Aggiunto il supporto. Le creature lontane compaiono sul suo terreno lontano e camminano sul suo suolo invece di sparire oltre la distanza di visibilità, e le creature e i giocatori lontani si nascondono dietro le sue colline come dietro qualsiasi altra. (Senza shader.) (#451)
- **Pacchetti di shader**: Le immagini ottaedriche ora ruotano in modo fluido quando ci giri intorno, come senza shader, invece di saltare da un'immagine all'altra, e mantengono l'ombreggiatura del loro modello, quindi *Illuminazione shader* non le cambia più. (#501)
- **Quark**: Risolto un problema per cui le immagini semplificate di mucche, maiali e galline lontane avevano tutte la texture variante della prima rappresentata; lo stesso vale per qualsiasi altra mod che dia a ogni creatura una texture propria. (#431)
- **Distant Horizons con Iris**: Risolto un problema per cui le creature lontane si vedevano attraverso le sue colline con un pacchetto di shader. (Minecraft 26.3, con Iris 1.12.) (#484)

## 0.21.1 — 2026-12-18

### Client

#### Correzioni
- Risolto un problema per cui le creature lontane dietro colline e costruzioni venivano ridisegnate per un istante quando giri velocemente la visuale o ti sposti, con *Salta creature nascoste* attivo, cosa che costava fotogrammi per niente. (#520)
- Altre correzioni e miglioramenti.

#### Compatibilità
- **Distant Horizons**: Risolto un problema per cui *Salta creature nascoste* disegnava inutilmente ogni creatura dietro le sue colline; i fotogrammi al secondo che costavano sono tornati. (Minecraft 26.3 con OpenGL, senza shader.) (#520)
- **Distant Horizons**: Risolto un problema per cui l'acqua al limite della distanza di visibilità sfarfallava contro la sua acqua. (Minecraft 26.3, senza Iris.) (#520)

## 0.21.0 — 2026-12-16

### Client

#### Correzioni
- Risolto un problema per cui le copie delle creature lontane restavano bloccate sul posto per sempre, riproducendo la loro animazione, anche proprio accanto alla creatura vera, in un mondo esplorato da tempo o su un server che condivide molte creature. (#503)
- Risolto un problema per cui le creature indovinate stavano in due o tre esattamente nello stesso punto, o proprio sopra la creatura vera nelle terre esplorate nel frattempo, per esempio dopo un viaggio in un'altra dimensione. (#503)
- Risolto un problema per cui una creatura che un'altra mod sostituiva o teneva fuori dal mondo restava disegnata per sempre in lontananza, accanto a quella vera, anche dopo *Dimentica tutto*. (#503)
- Altre correzioni e miglioramenti.

## 0.20.1 — 2026-12-15

### Client

#### Compatibilità
- **Hybrid Aquatic e altre mod**: Risolto un arresto anomalo quando in lontananza compare un giocatore seduto o in sella. (Minecraft da 1.20.1 a 1.21.1.) (#465)

## 0.20.0 — 2026-12-06

Immagini semplificate rifatte da zero con il Modo ottaedrico, e grandi folle di creature lontane molto più leggere per i tuoi FPS.

### Client

#### Aggiunte
- Ecco il Modo ottaedrico! Le creature e le entità lontane sono ritratte da ogni lato e dall'alto, così le loro immagini semplificate non saltano più da un'angolazione all'altra e restano corrette viste da una collina o da una torre. *Impostazioni ottaedriche...* sceglie quante immagini vengono prese; sperimentale, attivo per impostazione predefinita, e usa più memoria video. (#388)
- Aggiunte le immagini semplificate dei giocatori lontani accovacciati, mentre nuotano, seduti e sdraiati, così un giocatore lontano mantiene la forma giusta invece di diventare un'immagine in piedi (*Posture dei giocatori*, attivo per impostazione predefinita; disattivalo per risparmiare memoria video). (Minecraft 1.21.2 e successive.) (#414)
- Aggiunti gli enderman sulle isole lontane dell'End con *Creature indovinate* attivo: un'ipotesi, non la loro posizione reale. (#386)
- Aggiunto un pulsante *Filtro* in *Creature ed entità lontane* che elenca una categoria di creature (ostili, amichevoli, acquatiche o altre), e *Nascondi tutti* le nasconde poi con un clic, compresi pesci e calamari di altre mod. (#385)
- Aggiunta una schermata per seguire *Indovina creature* e *Cerca creature vicine*: un recinto nel mondo mostra i chunk fatti man mano, e *Ferma* lo interrompe in qualsiasi momento. *Avvia* è disattivato quando tutti i chunk sono già indovinati, e una nuova stima salta i chunk fatti prima. (#389)

#### Modifiche
- Le immagini semplificate vengono preparate molto più in fretta e per lo più accanto al gioco, le più vicine e in vista per prime, per scatti più brevi (più veloce da Minecraft 1.21.11 in poi); un messaggio in chat avvisa della primissima volta, e le creature non appaiono più come modelli completi mentre aspettano. (#388, #414)
- Le grandi folle di creature lontane costano meno a ogni fotogramma, e la scelta di quali disegnare non blocca più il gioco per qualche millisecondo ogni secondo. (#406, #415)
- I giocatori disconnessi che riposano intorno a te occupano circa la metà del tempo del gioco. (#415)
- Ogni livello di qualità ora attiva il *Modo ottaedrico* e semplifica le creature da 24 blocchi (Patata) a 64 (Ultra), comprese quelle che il gioco disegna da sé vicino a te; le configurazioni personalizzate mantengono i loro valori. (#388)
- Con un cannocchiale, le creature e le entità lontane mantengono il loro modello completo finché appaiono grandi sullo schermo; solo quelle molto piccole vengono ancora semplificate. (#414)
- *Anteprima immagini* ora si chiama *Immagini semplificate*: ogni creatura ed entità gira su sé stessa nella sua scheda, indica se le sue immagini sono ottaedriche o classiche, e un clic mostra tutte le immagini prese per lei. (#388)
- Lo sbuffo di fumo quando una creatura lontana risulta non esserci più ora è disattivato per impostazione predefinita; attiva *Fumo alla scomparsa* nelle impostazioni *Avanzate* delle creature per riaverlo. (#392)

#### Correzioni
- Risolto un problema per cui gli uccelli fluttuavano mezzo blocco sopra lastre e scale. (#422)
- Risolto un problema per cui giganti, cavalli e altre creature grandi tornavano modelli completi oltre la *Distanza di semplificazione*, da vicino o con una *Dimensione minima* aumentata. (#388)
- Risolto un problema per cui i lama di mercante e le altre creature al guinzaglio sparivano oltre la distanza di visibilità. (Minecraft 1.21.5 e successive.) (#395)
- Risolto un problema per cui le creature che il gioco disegna intorno a te aspettavano la loro immagine semplificata quando ti giri. (#414)
- Risolto un problema per cui cliccare una creatura impostata su *Fermo* in *Creature ed entità lontane* la rimetteva su *Vagante* invece di nasconderla. (Minecraft 1.21.10 e precedenti.) (#385)
- Risolto un problema per cui le schede *Creature* ed *Entità* di *Creature ed entità lontane* apparivano come semplice testo invece che come pulsanti. (Minecraft 1.20.1.) (#385)
- Altre correzioni e miglioramenti.

#### Compatibilità
- **Distant Horizons**: Risolto un problema per cui le creature sul suo terreno lontano venivano nascoste come se fossero sopra il vuoto con *Solo sul terreno*, dove conserva le terre con meno dettaglio. (#387)
- **Voxy e Distant Horizons**: Risolto un problema per cui le creature indovinate restavano a lungo invisibili mentre esplori nuove terre, anche con il cannocchiale; dove il loro terreno è stato mostrato una volta, le creature ora appaiono subito, anche nelle sessioni successive. (#387)
- **Forge**: Risolto un problema per cui la mod non faceva nulla: un avviso all'avvio del gioco, menu con chiavi grezze e, da Minecraft 1.21.6, nessuna creatura o giocatore lontano. (Minecraft 1.20.4 e successive.) (#391)
- **Forge e NeoForge**: Risolto un problema per cui il pulsante *Living Horizon...* si sovrapponeva a *Fatto* nella schermata *Opzioni* quando torni da uno dei suoi menu. (#376)
- **Pacchetti di shader**: Il Modo ottaedrico mostra l'immagine più vicina, illuminata dal pacchetto. (#388)
- **Schede grafiche NVIDIA**: Risolto un problema per cui *Salta creature nascoste* ripiegava su un modo molto più lento per nascondere le creature dietro il terreno, cosa che costava molti fotogrammi con centinaia di creature lontane. (Minecraft 26.3.) (#414)

## 0.19.0 — 2026-11-28

Immagini semplificate che continuano a camminare, giocatori disconnessi nell'elenco giocatori e una nuova preimpostazione *Patata* per i computer più modesti.

### Server

#### Aggiunte
- Aggiunti i giocatori disconnessi all'elenco giocatori (Tab) dei giocatori con la mod. I proprietari dei server possono limitare l'elenco ai giocatori connessi con `offlineInTabList` in `config/livinghorizon-server.json`; i giocatori con una versione precedente della mod li mostrano sempre. (#361)

### Client

#### Aggiunte
- Ecco le immagini semplificate animate! Creature, giocatori ed entità lontani disegnati come immagini semplificate ora camminano, cavalcano con le zampe della cavalcatura in movimento e remano nelle loro barche, invece di scivolare immobili in un'unica posa. Ognuno che si muove occupa il triplo della memoria video per le sue immagini; *Distanza immagini animate* imposta fin dove continuano a muoversi, *Immagini animate* lo disattiva e *Anteprima immagini...* mostra quali sono animati. (#353)
- Aggiunti i giocatori disconnessi all'elenco giocatori (Tab), dopo quelli connessi, con la loro testa e il nome in grigio, gli ultimi ad andarsene per primi. Disattivalo con *Disconnessi nell'elenco*; anche da solo in un mondo, l'elenco ora si apre quando ha giocatori disconnessi da mostrare. (#361)
- Aggiunta la preimpostazione *Patata*, che porta tutto al minimo per i computer più modesti: quasi ogni creatura lontana è allora un'immagine semplificata, che continua a camminare, invece di un modello completo. (#353)

#### Modifiche
- Le impostazioni che si cambiano di rado ora si trovano dietro un pulsante *Avanzate...* in ogni sezione, nella schermata della mod e nella sua pagina delle impostazioni video di Sodium, e le *Opzioni diagnostiche* tengono solo gli strumenti per vedere cosa fa la mod. Nessuna impostazione cambia valore. (#378)
- Tutte le versioni di Minecraft e tutti i loader ora sono pubblicati come beta, così compaiono su CurseForge e nei launcher che nascondono le versioni alpha. (#375)
- Il (non in linea) dopo il nome sopra i giocatori disconnessi ora può essere nascosto con *Segno non in linea*, lasciando solo il loro nome. (#361)
- I giocatori online lontani ora ruotano dolcemente verso l'angolazione in cui li mostra la loro immagine semplificata, come le creature, invece di girarsi di colpo quando subentra l'immagine, e ogni figura impiega gli stessi pochi blocchi per ruotare, qualunque sia la *Distanza di semplificazione*. (Minecraft 1.21.2 e successive per i giocatori online.) (#353)
- Una creatura lontana che vedi e che in realtà non c'è più (è morta o si è allontanata mentre eri via) ora scompare nella nuvola di fumo del gioco invece di sparire di colpo, seguendo l'impostazione *Particelle* del gioco; gli enderman invece si teletrasportano via. (#377)

#### Correzioni
- Risolto un problema per cui le creature giganti di altre mod, come i boss il cui modello è molto più grande della loro hitbox, sparivano in lontananza appena il loro centro usciva dallo schermo o una collina ne nascondeva i piedi: ora compaiono non appena una parte di esse è in vista. (#373)
- Risolto un problema per cui le creature che entravano in vista in lontananza apparivano per un istante a mezz'aria prima di saltare al loro posto. (#377)
- Altre correzioni e miglioramenti.

#### Compatibilità
- **GeckoLib**: Le creature delle mod che lo usano, come Naturalist, ora vengono mostrate in lontananza e come immagini semplificate (*Creature semplificate*) invece di sparire oltre la distanza di visibilità (Minecraft da 1.21.2 a 1.21.8), e riproducono la loro animazione di camminata quando si muovono invece di scivolare nella posa di riposo (Minecraft da 1.20.1 a 1.21.4). (#372)
- **Fresh Animations**: Risolto un problema per cui le immagini semplificate delle creature lontane apparivano inclinate, a testa bassa o in una posa diversa da un'angolazione all'altra: ora stanno dritte, uguali da ogni lato, e mantengono il proprio aspetto dato dal pacchetto, corna comprese, invece di prendere a volte quello di un'altra creatura. (#353)
- **The Graveyard**: Risolto un problema per cui cornacchie, corvi e gazze lontani camminavano a terra: ora volano battendo le ali. (#372)
- **Useless Reptile**: Risolto un problema per cui i draghi lontani restavano rigidi con ali e zampe spalancate: ora riproducono le loro animazioni. (Minecraft 1.21.11 e successive.) (#372)

## 0.18.1 — 2026-11-24

### Client

#### Compatibilità
- **Entity Model Features**: Risolto un problema per cui i giocatori e le creature disegnati da Living Horizon camminavano muovendo solo le braccia, con le gambe ferme, con un pacchetto di risorse che li anima: ora si muovono come previsto dal pacchetto, e i giocatori disconnessi seduti tengono le gambe piegate. (Minecraft da 1.20.1 a 1.21.1.)
- **Entity Model Features e Fresh Animations**: Risolto un problema per cui gli axolotl, i calamari e i pesci lontani restavano sdraiati su un fianco, dimenandosi come fuori dall'acqua: ora nuotano normalmente.
- **Epic Fight**: Risolto un problema per cui i giocatori disconnessi restavano immobili in un'unica posa mentre si spostavano: ora camminano, si siedono, dormono e cavalcano con le sue animazioni. (NeoForge, Minecraft 1.21.1, con Epic Fight 21.)
- **Entity Texture Features ed Entity Model Features**: Risolto un problema per cui le creature lontane perdevano le texture del pacchetto, o assumevano tutte la texture e la posa di un'unica altra creatura, come con Fresh Animations. (Minecraft da 1.20.1 a 1.21.8.)
- **Entity Texture Features**: Risolto un problema per cui le immagini semplificate delle creature lontane (*Creature semplificate*) avevano tutte la texture della prima disegnata con un pacchetto di texture casuali per le creature: ora ognuna mantiene la propria.

## 0.18.0 — 2026-11-21

Uccelli rinnovati: semplificati per conto loro, molto più leggeri per i tuoi FPS e sparsi su tutto il paesaggio lontano.

### Client

#### Aggiunte
- Aggiunto *Uccelli semplificati* in *Prestazioni*, attivo per impostazione predefinita, che disegna gli uccelli in 3D lontani come immagini semplificate, come le creature. Funziona da solo (gli uccelli restavano modelli completi quando giocatori, creature ed entità lontani erano tutti disattivati), e gli uccelli posati ora cambiano alla dimensione che occupano davvero sullo schermo, invece di restare modelli completi più lontano di quanto indichi *Dimensione di semplificazione*. (#356)

#### Modifiche
- Gli uccelli ora costano molti meno FPS: volano solo dove puoi vederli (senza Voxy, Distant Horizons o un'altra mod di terreno lontano, nessuno viene tenuto oltre la distanza di visibilità, dove la nebbia li nascondeva comunque), le loro immagini semplificate vengono salvate tra una partita e l'altra, così entrare in un mondo non scatta più per diversi secondi, e gli uccelli in 3D e le loro immagini richiedono meno lavoro per essere disegnati, anche con gli shader. (#356)

#### Correzioni
- Risolto un problema per cui gli uccelli si vedevano attraverso le colline del terreno lontano quando giocatori, creature ed entità lontani erano tutti disattivati. (Con Voxy, Distant Horizons o Lodistance.) (#356)
- Risolto un problema per cui gli uccelli trovavano acqua, alberi, campi e coste solo intorno a te: ora li trovano sul terreno di Voxy e Distant Horizons oltre la tua distanza di visibilità, così stormi e uccelli marini si distribuiscono su tutto il paesaggio. (#355)
- Risolto un problema per cui le copie delle creature lontane restavano nascoste per diversi secondi quando torni vicino a loro: la copia ora si affretta verso il punto in cui si trova la creatura vera, che così prende il suo posto prima e senza scatti, e la copia di una creatura che non c'è più scompare in meno di un secondo. (#346)
- Risolto un problema per cui le creature sparivano per sempre sui server che inviano le creature solo entro poche decine di blocchi: le creature da cui ti allontani ora restano in lontananza, non solo se ti allontanavi rapidamente. (#346)
- Risolto un problema per cui le creature piccole come galline, gatti e lupi sparivano per qualche blocco prima che Living Horizon prendesse il posto del gioco, con la *Distanza delle entità* sotto il 100%. (#346)
- Altre correzioni e miglioramenti.

#### Compatibilità
- **Fresh Animations**: Risolto un problema per cui i giocatori disconnessi sembravano robot volanti o affondavano nel terreno quando camminavano con il suo modello giocatore; ora si siedono correttamente su cuscini e tappeti. (#348)

## 0.17.0 — 2026-11-20

Un gioco più fluido con migliaia di creature lontane, niente più scatti periodici e un'opzione per nascondere le creature sotterranee.

### Server

#### Compatibilità
- **Minecraft Comes Alive**: Il server ora condivide l'aspetto che ogni giocatore vi ha scelto quando si disconnette, così i giocatori con la mod vedono i giocatori disconnessi come li mostra Minecraft Comes Alive, anche quelli usciti prima del loro arrivo. (#341)

### Client

#### Aggiunte
- Aggiunto il registro delle modifiche nel gioco in tutte le lingue in cui è tradotto Living Horizon, invece che solo in inglese e francese. Segue la lingua del gioco e viene mostrato in inglese per qualsiasi altra. (#340)
- Aggiunto un elenco `hiddenMobs` in `config/livinghorizon.json` delle creature mai mostrate in lontananza, per ID (`"minecraft:pig"`) o per un'intera mod (`"cobblemon:*"`), così i modpack possono condividere le proprie scelte in un breve elenco; le creature impostate su *Nascosto* in *Creature ed entità...* vi vengono aggiunte. (#292)
- Aggiunto *Nascondi sotterranee*, disattivato per impostazione predefinita, che smette di disegnare le creature lontane in grotte, miniere e cantine, alleggerendo il gioco e lasciando il *Limite creature* a quelle in superficie. Un tasto, non assegnato per impostazione predefinita, lo attiva e disattiva durante il gioco; il Nether e l'End non sono mai interessati. (#90)

#### Modifiche
- Le creature che Living Horizon ricorda e i giocatori disconnessi ora vengono salvati in background, invece di provocare uno scatto nel gioco una volta al minuto o quando i giocatori si disconnettono.
- Nascondere le creature lontane dietro il terreno lontano ora riguarda solo la parte dello schermo in cui si trovano, per un po' più di prestazioni, soprattutto ad alte risoluzioni. (Minecraft 1.21.9 e successive, con Voxy e shader, Distant Horizons o Lodistance.) (#199)
- Aprire un mondo o entrare in un server in cui Living Horizon ricorda molte creature non blocca più il gioco per un momento: compaiono non appena vengono lette. (#335)
- Un vagonetto ancora in movimento quando esce dalla tua vista ora prosegue lungo i suoi binari, fin dove il gioco lo farebbe andare avanti, invece di fermarsi dove l'hai visto l'ultima volta; questo vale per i vagonetti attivati in *Creature ed entità...*. (#120)
- I mostri di altre mod che le versioni precedenti alla 0.13 nascondevano per impostazione predefinita ora sono mostrati in lontananza come qualsiasi altra creatura; se ne avevi disattivati alcuni tu stesso, nascondili di nuovo in *Creature ed entità...*. (#292)
- Entrare in un server non blocca più il gioco per un momento quando ci sono molte creature lontane o molti giocatori disconnessi da mostrare: compaiono gradualmente nei primi secondi.
- Teletrasportarsi, cambiare dimensione o volare veloce con le elitre non provoca più scatti nel gioco mentre Living Horizon ricorda le molte creature che ti lasci alle spalle.
- Con migliaia di creature lontane in vista, comprese quelle indovinate, Living Horizon ora dedica loro circa la metà del tempo a ogni fotogramma, e meno per scegliere quali mostrare e farle muovere; si nota soprattutto con valori alti di *Limite creature* o *Visibilità creature*. (#323)

#### Correzioni
- Risolto un problema per cui i pipistrelli non volavano via quando cammini verso di loro, e uccelli e pipistrelli in volo arrivavano alla portata della tua mano, dove potevi metterti in mezzo a loro e attraversarli a colpi. (#41)
- Risolto un problema per cui una creatura morta fuori dalla tua vista ricompariva in lontananza per qualche secondo. (Giocatore singolo.) (#323)
- Risolto un problema per cui l'Enderdrago lontano planava rigido con le ali immobili: ora batte le ali, vola con la testa in avanti, piega il collo e la coda quando vira e si libra in ampi cerchi come quello vero, e mantiene sempre il suo modello completo invece di un'immagine semplificata. (#337)
- Risolto un problema per cui le creature lontane sparivano per sempre, o per parte del tragitto mentre torni verso di loro, dopo che il giocatore che ospita un mondo in LAN abbassa la sua *Distanza delle entità*. (#283)
- Risolto un problema per cui le creature lontane apparivano in una dimensione diversa da quella in cui le hai viste, come calamari che fluttuavano nell'aria del Nether. (#344)
- Risolto un problema per cui le creature a bordo di una barca o di un vagonetto sparivano o se ne andavano per conto loro in lontananza: ora restano sedute all'interno ovunque vada. (#120)
- Risolto un problema per cui un giocatore disconnesso che spingi oltre una sporgenza restava sospeso in aria sul bordo invece di cadere. (#338)
- Risolto un problema per cui i giocatori disconnessi vicini a te tornavano indietro di qualche blocco fino al punto in cui si sono disconnessi quando comparivano la loro skin o il loro equipaggiamento: proseguono da dove si trovano, con il nuovo aspetto. (#338)
- Risolto un problema per cui gli altri giocatori online mantenevano il loro modello completo finché il gioco li mostra: ora diventano immagini semplificate oltre la *Distanza di semplificazione* o sotto la *Dimensione di semplificazione*, come le creature, con *Giocatori semplificati* attivo, come lo è per impostazione predefinita. (#336)
- Altre correzioni e miglioramenti.

#### Compatibilità
- **Ambient Birds**: Risolto un problema per cui i suoi uccelli restavano immobili nel cielo oltre la tua distanza di visibilità: ora continuano a volare, con le ali spiegate. (#251)
- **Lycanites Mobs**: Risolto un problema per cui le creature lontane come il Jouste, il Krake o il Bobeko sparivano o si vedevano attraverso le colline di Voxy o di Distant Horizons: ora compaiono come immagini semplificate e si nascondono correttamente dietro le colline. (Forge, Minecraft 1.20.1.) (#255)
- **Mac e schede grafiche meno recenti**: Risolto un arresto anomalo circa un secondo dopo l'ingresso in un mondo; le creature lontane continuano a nascondersi dietro il terreno lontano su questi sistemi, e *Salta creature nascoste* continua a funzionare. (#334)
- **Minecraft Comes Alive**: Risolto un problema per cui i giocatori disconnessi venivano mostrati con la loro semplice skin invece del modello da villico o da giocatore personalizzato che hanno scelto; per i giocatori disconnessi prima del tuo arrivo, la mod deve essere anche sul server. (#341)
- **Valkyrien Skies**: Risolto un problema per cui sedili, veicoli e passeggeri a bordo di una nave fluttuavano nel punto sbagliato in lontananza, lontano dalla loro nave. (Minecraft 1.20.1.) (#255)

## 0.16.0 — 2026-11-05

I giocatori disconnessi prendono vita intorno a te, e tre nuove mod di terreno lontano sono supportate: Lodistance, Far View ed Ecstatic.

### Client

#### Aggiunte
- Aggiunta la possibilità di spingere via i giocatori disconnessi che ti sbarrano la strada camminandoci contro; non ti spingono mai a loro volta, perché esistono solo nel tuo gioco.
- Aggiunti i giocatori disconnessi che pescano: vicino all'acqua, possono fermarsi sulla riva a pescare per un po', uno solo alla volta lungo uno stesso tratto di riva.
- Aggiunti i giocatori disconnessi che si riparano dalla pioggia: alcuni vanno a mettersi sotto un tetto o un albero che riescono a raggiungere e aspettano lì finché non smette, mentre gli altri continuano come al solito.
- Aggiunti i giocatori disconnessi che si radunano accanto al fuoco: la sera, vanno a mettersi davanti a un fuoco da campo o a una fornace che riescono a raggiungere, ciascuno al proprio posto.
- Aggiunti i giocatori disconnessi che chiacchierano: due vicini possono avvicinarsi l'uno all'altro e chiacchierare per un po', faccia a faccia, mai più di due alla volta e una sola conversazione nella stessa zona.
- Aggiunti i giocatori disconnessi che ricambiano il tuo sguardo: si girano a guardarti quando li osservi da vicino, e uno rivolto verso di te si accovaccia quando ti accovacci.

#### Modifiche
- I giocatori disconnessi ora dormono in un letto che riescono a raggiungere, oppure restano in piedi, invece di sdraiarsi per terra di notte.
- Le immagini semplificate delle barche e dei veicoli alti, come i velieri di Shippy Ships, ora sono più nitide, e anche i più alti, come il galeone, ne hanno una, invece di essere sempre disegnati come modello completo, più pesante per le prestazioni.
- Le creature e i giocatori lontani ora ruotano a poco a poco verso l'angolazione in cui li mostra la loro immagine semplificata man mano che si avvicinano alla distanza in cui questa li sostituisce, invece di girarsi di scatto al momento del passaggio, così il cambio dal modello 3D all'immagine si nota meno.

#### Correzioni
- Risolto un problema per cui i giocatori disconnessi tornavano dove si sono disconnessi o restavano perfettamente immobili quando ti allontani: ora continuano a passeggiare proprio dove si trovano, e dove non c'è spazio per una passeggiata fanno qualche passo, si girano o si siedono per un po'.
- Altre correzioni e miglioramenti.

#### Compatibilità
- **Lodistance**: Aggiunto il supporto. Le creature e i giocatori lontani si nascondono dietro il suo terreno lontano come dietro qualsiasi collina e si fondono nella sua nebbia, e le creature lontane camminano sul suo suolo, come con Voxy e Distant Horizons. (Minecraft 26.3, con OpenGL, senza shader.)
- **Far View**: Aggiunto il supporto. Le creature lontane ora compaiono e camminano sul suo terreno lontano e si nascondono dietro le sue colline, invece di essere nascoste oltre la distanza di visibilità, e le creature che disegna come scatole tra 128 blocchi e la distanza di visibilità non sono più mostrate due volte sovrapposte. (Forge e NeoForge, Minecraft da 1.20.1 a 1.21.4.)
- **Ecstatic**: Aggiunto il supporto. Le creature lontane ora compaiono sul suo terreno e camminano sul suo suolo invece di sparire oltre la distanza di visibilità, si nascondono correttamente dietro le sue colline, restano visibili davanti a esse e si fondono nella sua nebbia. (NeoForge, Minecraft 1.21.1, giocatore singolo; la nebbia senza shader.)
- **Pacchetti di shader**: Aggiunta l'illuminazione delle immagini semplificate da parte dei pacchetti che leggono le normal map, come Photon con *Normal Mapping* attivo: un lato al sole e l'altro in ombra, come i loro modelli 3D, invece di apparire piatte e più scure. Queste immagini occupano il doppio della memoria video; la nuova opzione *Illuminazione shader* la disattiva. (Minecraft 1.21.6 e successive.)
- **NeoForge**: Le versioni per Minecraft 1.21.4 e 1.21.11 ora sono pubblicate come beta, così compaiono su CurseForge e nei launcher che nascondono le versioni alpha.
- **Forge**: Risolto un problema per cui mirare un giocatore disconnesso non mostrava nulla: ora mostra il suo nome e quando è stato visto l'ultima volta. (Forge, Minecraft da 1.20.1 a 1.20.4.)
- **Bobby**: Risolto un problema per cui le creature lontane sparivano appena oltre la distanza fino a cui il server le invia, sul terreno che Bobby conserva, e i giocatori lontani si fermavano di colpo quando uscivano da quella distanza.
- **Shippy Ships**: Risolto un problema per cui il galeone spariva appena usciva dalla distanza di visibilità: ora resta visibile in lontananza dove l'hai lasciato, come le altre navi della mod.

## 0.15.0 — 2026-10-31

Le creature indovinate riempiono le terre che nessuno ha ancora esplorato, e le impostazioni ricevono valori digitati, un'anteprima delle distanze nel mondo e limiti più sicuri.

### Server

#### Aggiunte
- Aggiunte le creature nelle terre inesplorate: il server mostra ai suoi giocatori le creature che il mondo genererebbe nelle regioni che nessuno ha ancora esplorato, fino a 512 blocchi attorno a ciascuno di loro per impostazione predefinita. Sono indovinate dal seme e potrebbero essere diverse, o non esserci più, quando ci arrivi; disattivale o modificane il raggio nelle impostazioni del server.
- Aggiunta la condivisione del seme, disattivata per impostazione predefinita: il server può condividere il seme del mondo con i giocatori che usano la mod, così il loro gioco può indovinare da solo le creature ovunque, con un cannocchiale o con *Indovina creature*. Conoscere il seme rivela tutto del mondo.

#### Modifiche
- Il server ora condivide quali giocatori stanno volando con le elitre, così vengono mostrati in planata anche a grande distanza.

### Client

#### Aggiunte
- Ecco le creature indovinate! Le regioni che nessuno ha ancora esplorato non sono più vuote: Living Horizon indovina dal seme quali creature il mondo vi genererebbe, fin dove arriva *Visibilità creature*. Solo un'ipotesi: potrebbero essere diverse o non esserci più quando ci arrivi. In giocatore singolo e sui server con la mod; *Creature indovinate* le nasconde.
- Aggiunte le creature indovinate con il cannocchiale: mostra le creature indovinate delle zone inesplorate ovunque punti, a qualsiasi distanza. Su un server, il server deve condividere il suo seme.
- Aggiunto il pulsante *Indovina creature*, che mostra subito le creature indovinate fino a 1.024 chunk attorno a te e le conserva per le sessioni successive. Su un server, il server deve condividere il suo seme.
- Aggiunte nelle impostazioni della mod scorciatoie verso Modrinth, CurseForge, Nexus Mods e il sito ufficiale, accanto a Discord.
- Aggiunti i valori digitati: i cursori che terminano con *Illimitato* (numeri massimi e distanze di visibilità) accettano un valore digitato da tastiera, anche oltre il loro ultimo passo, e la pagina di Sodium lo mostra a sua volta. Fai clic destro su un cursore per inserire un valore esatto; i tasti freccia spostano ogni cursore passo dopo passo.
- Aggiunta un'anteprima delle distanze: passare sopra un'opzione di distanza o modificarla mostra il suo limite direttamente nel mondo, dietro il menu.

#### Modifiche
- *Distanza di semplificazione* ora può essere disattivata: creature, entità, giocatori e uccelli diventano allora immagini semplificate solo quando appaiono abbastanza piccoli sullo schermo.
- *Limite creature* ora arriva fino a 4.000 prima di *Illimitato*.
- *Illimitato* ora si trova all'estremità destra dei cursori della distanza di visibilità, dopo 4.000 blocchi, invece che a sinistra, così vanno dalla distanza più corta alla più lunga.
- Il gioco ora chiede una conferma prima di impostare su *Illimitato* un numero di creature, entità o giocatori disconnessi, o una distanza di visibilità, cosa che può abbassare di molto il frame rate o persino far arrestare il gioco. Nella pagina di Sodium, la domanda arriva con *Applica*.
- Nessuna impostazione è più illimitata per impostazione predefinita: *Visibilità giocatori*, *Distanza animazioni* e *Visibilità entità* si fermano a 4.000 blocchi, i preset *Alta* e *Ultra* mostrano al massimo 1.500 e 3.000 creature, *Ultra* fino a 2.048 blocchi, e le impostazioni rimaste sui vecchi valori predefiniti passano ai nuovi.
- I giocatori lontani che volano con le elitre ora sono mostrati con le ali spiegate in una vera posa di volo, invece di correre in piedi nell'aria.
- Le immagini semplificate delle creature non vengono più ricreate quando un pacchetto di risorse viene disattivato e riattivato, e il caricamento delle risorse non blocca più il gioco mentre vengono cercate.
- Le creature molto grandi ora mantengono il loro modello 3D completo finché appaiono ancora grandi sullo schermo, invece di trasformarsi in un'immagine semplificata squadrata.

#### Correzioni
- Risolto un problema per cui le creature lontane, comprese quelle indovinate, venivano nascoste sul terreno lontano come se sotto di loro non ci fosse nulla: per un po' dopo l'apertura di un mondo, tra migliaia di creature indovinate, o quando Voxy o Distant Horizons tardano a rispondere.
- Risolto un problema per cui un giocatore disconnesso in mezzo all'acqua perdeva la sua barca quando ti allontani: la conserva da vicino e da lontano, e anche la prossima volta che giochi.
- Risolto un problema per cui un giocatore disconnesso in aria, planando con le elitre o cadendo, tornava lassù quando ti allontani: riposa sul terreno sotto di lui, e con Voxy o Distant Horizons ancora prima che ti avvicini.
- Risolto un problema per cui le creature lontane oltre la *Distanza animazioni*, o più piccole della *Dim. min. animazione*, scivolavano avanti e indietro con le zampe immobili e tremolavano: restano ferme dove sono, e riprendono a camminare da dove si erano fermate quando sono di nuovo abbastanza vicine.
- Altre correzioni e miglioramenti.

#### Compatibilità
- **Distant Horizons**: Risolto un problema per cui le creature lontane risaltavano nettamente sul suo paesaggio nella nebbia: ora ricevono la stessa nebbia del suo terreno e sfumano con esso. (Senza shader.)
- **Ice and Fire**: Draghi, anfiteri e ippogrifi ora hanno immagini semplificate viste dal basso e dall'alto, come i fantasmi e gli aerei, così appaiono corretti quando volano sopra di te o quando li guardi dall'alto. Risolto un problema per cui i draghi lontani erano ritratti come un primo piano delle zampe o di un'ala: ora hanno immagini intere alla loro vera dimensione, i draghi di età diverse non ne condividono più una, e i serpenti marini mantengono il loro modello 3D invece di un'immagine tagliata.

## 0.14.0 — 2026-10-29

Barche, veicoli e manichini ricevono impostazioni e immagini semplificate proprie, e il registro delle modifiche è ora nel gioco.

### Client

#### Aggiunte
- Aggiunti i veicoli di altre mod, come gli aerei di Immersive Aircraft: ora restano visibili oltre la distanza di visibilità dove sono stati lasciati, come le barche. I veicoli su cui viaggi senza guidarli, come i vagonetti, sono disattivati per impostazione predefinita e possono essere attivati in *Creature ed entità...*.
- Aggiunte impostazioni proprie per barche, veicoli e manichini, separate da quelle delle creature: se vengono mostrati, quanti e fino a che distanza. La loro distanza di visibilità è illimitata per impostazione predefinita.
- Aggiunta una semplificazione separata per creature ed entità: *Entità semplificate* ora è diventata due opzioni, *Creature semplificate* ed *Entità semplificate*. Anche barche, veicoli e manichini ora possono diventare immagini semplificate in lontananza, anche visti dall'alto o dal basso; *Giocatori semplificati* ora è indipendente, e la schermata delle immagini ora si chiama *Anteprima immagini...*, con una scheda per le entità.
- Aggiunto un registro delle modifiche nel gioco: un nuovo pulsante nelle impostazioni della mod, anche nella pagina di Sodium, mostra cosa è cambiato in ogni versione senza uscire dal gioco.

#### Modifiche
- Entrare in un server senza Living Horizon, o con una versione troppo vecchia o troppo recente, ora mostra un messaggio in chat che avvisa che lì i giocatori lontani non saranno mostrati. Non compare se *Mostra giocatori* è disattivato.
- La schermata *Creature ed entità...* ora divide le creature e le altre entità in due schede; lì barche e veicoli sono semplicemente mostrati o nascosti.
- Mostrare o nascondere un tipo in *Creature ed entità...* ora ha effetto immediato nel mondo dietro il menu, senza doverlo chiudere.
- Le impostazioni di *Creature ed entità lontane* ora sono divise in tre parti: *Generali*, *Creature* ed *Entità*.
- Con *Giocatori semplificati*, un giocatore lontano in barca, in vagonetto o in aereo, o in groppa a un ghast allegro, ora viene mostrato correttamente dall'alto e dal basso, invece che sempre di profilo.
- Un giocatore che si disconnette in pieno volo ora resta in aria nel suo aereo, che si libra sul posto o vola in cerchio a seconda che fosse fermo o in movimento.
- La schermata *Anteprima immagini* ora indica da dove proviene ogni immagine (condivisa, riutilizzata da una sessione precedente, nuova o non salvata), e quando e in quale mondo è stata creata.
- Gatti, lupi e pappagalli a cui è stato ordinato di sedersi ora restano seduti in lontananza, invece di alzarsi e andarsene in giro.

#### Correzioni
- Risolto un arresto anomalo all'apertura di *Creature ed entità...* dalla schermata del titolo. (Minecraft 26.x.)
- Risolto un problema per cui i veicoli e le creature lontani di alcune mod, come gli aerei di Immersive Aircraft, diventavano neri per un istante mentre ti avvicini.
- Risolto un problema per cui la cavalcatura o il veicolo di un giocatore lontano, come un aereo di un'altra mod, compariva una seconda volta accanto a lui.
- Altre correzioni e miglioramenti.

## 0.13.0 — 2026-10-28

Ogni creatura ora vive all'orizzonte per impostazione predefinita, fantasmi e ghast volano lassù, e il gioco è più fluido con le creature lontane.

### Client

#### Modifiche
- Living Horizon ora calcola in background dove possono camminare le creature lontane e i giocatori disconnessi, senza rallentare il gioco.
- I fantasmi lontani ora volano in cerchio nel cielo e i ghast fluttuano lentamente, invece di restare sospesi immobili nell'aria.
- Come immagini semplificate, i fantasmi e i ghast ora sono mostrati anche dal basso e dall'alto, come gli uccelli, e non solo di lato.
- Il gioco non spreca più tempo su ogni creatura lontana a ogni fotogramma. (Vulkan su Minecraft 26.2 e successive, Distant Horizons su Minecraft 26.3.)
- Mostri, pipistrelli, pesci e tutte le altre creature ora sono mostrati in lontananza per impostazione predefinita e vagano come gli animali; gli enderman, per esempio, restano visibili in tutto l'End. Le creature che avevi nascosto restano nascoste.

#### Correzioni
- Risolto un problema per cui i pulsanti in fondo a *Creature ed entità lontane* si sovrapponevano; *Ripristina predefiniti* è tornato a sinistra di *Fatto*. (Minecraft 1.20.1.)
- Altre correzioni e miglioramenti.

#### Compatibilità
- **Voxy e Distant Horizons**: A ogni fotogramma il gioco attende meno il driver grafico quando le creature lontane sono mostrate sul loro terreno. Il guadagno è maggiore sulle schede NVIDIA con *Ottimizzazione threaded* attiva.
- **Distant Horizons**: Risolto un problema per cui il gioco si bloccava definitivamente quando attraversi un portale o esci da un mondo.

## 0.12.1 — 2026-10-27

### Client

#### Correzioni
- Risolto un problema per cui `/livinghorizon benchmark` veniva proposto ai giocatori: serve solo per testare la mod.
- Altre correzioni e miglioramenti.

## 0.12.0 — 2026-10-23

I proprietari dei server ora scelgono cosa condivide Living Horizon, e le folle lontane costano molto meno con la nuova *Dimensione di semplificazione*.

### Server

#### Aggiunte
- Aggiunte le impostazioni del server: scegli cosa condivide Living Horizon (giocatori online, giocatori disconnessi e creature), fino a che distanza, solo tra compagni di squadra se lo desideri, e quali giocatori o dimensioni non vengono mai condivisi. Si trovano in `config/livinghorizon-server.json` e si applicano in pochi secondi, senza riavvio.

#### Correzioni
- Risolto un problema per cui i giocatori in modalità spettatore o sotto l'effetto dell'invisibilità erano visibili agli altri in lontananza, e dove si sono disconnessi.

#### Compatibilità
- **Forge**: Risolto un problema per cui i giocatori con la mod venivano espulsi da un server Forge che la usa a sua volta, con il messaggio "mismatched mod channel list". (Forge 1.20.2 e successive.)

### Client

#### Aggiunte
- Aggiunto un pulsante Discord nelle impostazioni della mod, anche nella pagina di Sodium, per unirti al Discord di Living Horizon con un clic e fare una domanda o segnalare un problema.
- Aggiunta la versione di Living Horizon nelle schermate delle impostazioni e nel pannello di debug, utile da indicare in una segnalazione di bug.
- Aggiunta *Dimensione di semplificazione*: le creature, i giocatori e gli uccelli lontani diventano immagini semplificate non appena appaiono sullo schermo più piccoli di una certa dimensione (10 pixel per impostazione predefinita), anche prima della *Distanza di semplificazione*. Ciò che si vede appena diventa molto più leggero da disegnare.

#### Modifiche
- *Salta creature nascoste* costa molto meno con molte creature e molti giocatori lontani sullo schermo, e Living Horizon lavora meno dietro le quinte.
- Le versioni Fabric, Quilt e NeoForge per Minecraft 1.21 e 1.21.1 ora sono pubblicate come beta, così compaiono su CurseForge e nei launcher che nascondono le versioni alpha.
- Le creature, i giocatori e gli uccelli lontani ora chiedono al gioco molta meno memoria a ogni fotogramma, il che riduce gli scatti.
- Gli uccelli alle tue spalle o troppo piccoli per essere visti non vengono più disegnati.

#### Correzioni
- Risolto un problema per cui le creature lontane fluttuavano nel vuoto, disegnate dove sotto di loro non era ancora visibile alcun terreno, che fosse quello del gioco, di Voxy o di Distant Horizons.
- Altre correzioni e miglioramenti.

#### Compatibilità
- **Forge**: Risolto un problema per cui i mondi in giocatore singolo si chiudevano appena aperti con il messaggio "mismatched mod channel list". (Forge 1.20.2 e successive.)
- **Distant Horizons**: Risolto un problema per cui le creature lontane sparivano o smettevano di camminare sulle sue colline e montagne in giocatore singolo.

## 0.11.0 — 2026-10-22

Un benchmark per misurare quanto costa la mod, e salvataggi più sicuri sia sul server sia sul client.

### Server

#### Modifiche
- Il server impiega meno tempo a scegliere quali skin e cavalcature inviare a ciascun giocatore, e invia le lunghe liste di giocatori disconnessi in più parti, invece che in un unico messaggio troppo grande per il gioco.
- Su un server con questa versione, anche i giocatori ne hanno bisogno per vedere i giocatori lontani.

#### Correzioni
- Risolto un problema per cui `livinghorizon-positions.dat` veniva sovrascritto quando il server non riesce a leggerlo: ora viene conservato come `livinghorizon-positions.dat.bad` e la console lo segnala.

### Client

#### Aggiunte
- Aggiunto il comando `/livinghorizon benchmark`: misura quanto costa ogni parte della mod nel tuo mondo e produce un resoconto da allegare a una segnalazione di bug.
- Aggiunto `/livinghorizon benchmark world`: crea un mondo di prova sempre identico, pieno di creature e giocatori disconnessi, così le misurazioni possono essere confrontate da un'esecuzione all'altra. Il tuo mondo resta intatto.
- Aggiunto *Limite disconnessi*: limita quanti giocatori disconnessi vengono mostrati contemporaneamente, a partire dai più vicini (256 per impostazione predefinita). Gli altri ricompaiono man mano che ti avvicini.

#### Modifiche
- Quando la mod sul server è troppo vecchia o troppo recente rispetto alla tua, il registro ora indica quale aggiornare, invece di affermare che il server non ha la mod.
- I giocatori disconnessi costano meno da mostrare in lontananza, e quelli nascosti dietro le colline non vengono più disegnati.

#### Correzioni
- Risolto un problema per cui i giocatori disconnessi venivano mostrati oltre la *Visibilità giocatori*.
- Risolto un problema per cui i manichini lontani si trasformavano in Alex invece di mantenere la skin che indossano da vicino, che sia quella di un giocatore o di un pacchetto di risorse. (Minecraft 1.21.9 e successive.)
- Risolto un problema per cui i mantelli dei manichini lontani restavano dritti in aria invece di ricadere verso il basso come da vicino. (Minecraft 1.21.9 e successive.)
- Risolto un problema per cui un errore commesso modificando a mano `livinghorizon.json` cancellava il file: ora viene conservato come `livinghorizon.json.bad` e il registro lo segnala.
- Risolto un problema per cui i file delle creature ricordate (quelle che Living Horizon continua a mostrare in lontananza) e dei giocatori disconnessi venivano danneggiati se il gioco si chiudeva durante un salvataggio. Un file danneggiato viene conservato come `.bad` invece di essere svuotato.
- Risolto un problema per cui il gioco scattava entrando in un server con molti giocatori disconnessi.
- Risolto un problema per cui un'immagine semplificata salvata e danneggiata faceva esaurire la memoria al gioco: ora viene semplicemente ricreata.
- Risolto un problema per cui i giocatori online e disconnessi in una dimensione aggiunta da una mod, come l'Aether, venivano mostrati in un'altra, come la Twilight Forest. Su un server, anche il server ha bisogno di questa versione.
- Altre correzioni e miglioramenti.

#### Compatibilità
- **Photon e Distant Horizons**: Risolto un problema per cui l'acqua rivelava il suo fondale nudo e in ombra con *Nascondi dietro i rilievi* attivo ogni volta che una creatura o un giocatore lontano era in vista. (Minecraft 26.3.)
- **Oculus**: Risolto un problema per cui le creature lontane sparivano dietro il terreno di Distant Horizons con un pacchetto di shader, peggio con l'aumentare della distanza di visibilità. (Forge.)
- **Entity Culling**: Risolto un problema per cui le creature e i giocatori lontani scuotevano la testa velocissimamente, con Entity Culling da solo o con Chloride.
- **Voxy**: Risolto un problema per cui le creature lontane sul suo terreno sfumavano nel colore della nebbia oltre una certa distanza; ora ricevono la stessa nebbia del paesaggio circostante. (Senza shader.)

## 0.10.0 — 2026-10-20

Ecco Living Horizon sui server: ogni giocatore, ogni creatura e ogni giocatore disconnesso condivisi a qualsiasi distanza.

### Server

#### Aggiunte
- Ecco Living Horizon sui server! Metti il jar nella cartella `mods` del server (Fabric, Quilt, NeoForge o Forge, più la Fabric API su Fabric e Quilt). Non serve alcuna configurazione, e sostituisce il pacchetto di dati.
- Aggiunta la condivisione dei giocatori in tempo reale: il server invia la posizione di ogni giocatore cinque volte al secondo ai giocatori che usano la mod, con la loro skin, l'armatura, gli oggetti in mano e la cavalcatura.
- Aggiunta la condivisione delle creature: il server invia le creature entro 2.048 blocchi da ogni giocatore, anche quelle che quel giocatore non ha mai incontrato (animali, villici, golem, allevianti e barche), con la loro sella, imbracatura, armatura o baule.
- Aggiunta la condivisione dei giocatori disconnessi: il server ricorda dove ogni giocatore si è disconnesso, il suo aspetto, la sua cavalcatura e quando se n'è andato, e lo trasmette a tutti, compresi i giocatori che entrano dopo.
- Aggiunti i giocatori di prima dell'installazione: al primo avvio, il server trova i giocatori che il mondo conosceva già e li mostra come giocatori disconnessi dove se ne sono andati, con il loro equipaggiamento.
- Aggiunto il salvataggio con il mondo: tutto viene conservato in `livinghorizon-positions.dat`, nella cartella del mondo. Una creatura viene dimenticata quando il suo chunk viene caricato e lei non c'è più.
- Aggiunti i mondi in LAN: un mondo aperto in LAN condivide tutto attraverso il gioco di chi lo ospita, senza nient'altro da installare.
- I giocatori senza la mod possono comunque entrare; il server semplicemente non invia loro nulla.
- Tieni la mod aggiornata sia sul server sia nel gioco dei giocatori: un gioco che non riesce a capire i messaggi del server li ignora.
- Privacy: il server condivide la posizione di ogni giocatore con tutti i giocatori che usano la mod, a qualsiasi distanza. Assicurati di informarne i tuoi giocatori.
- Il pacchetto di dati non viene più usato: rimuovilo dalla cartella `datapacks` del mondo. Le coordinate non passano più per il tabellone dei punteggi, quindi non compaiono più nei punteggi né nella barra laterale.

#### Correzioni
- Risolto un problema per cui i giocatori ancora presenti in un server o in un mondo in LAN sparivano alla sua chiusura: ora restano dov'erano come giocatori disconnessi.

### Client

#### Aggiunte
- Aggiunto ogni giocatore a qualsiasi distanza: su un server con la mod, ora vedi tutti gli altri giocatori, ovunque si trovino, con la loro skin, l'armatura, gli oggetti in mano e la cavalcatura.
- Aggiunte le creature mai incontrate: su un server con la mod, le creature lontane compaiono subito, anche quelle a cui non ti sei mai avvicinato, con la loro sella, imbracatura, armatura o baule.
- Aggiunti i giocatori disconnessi appena entri: li vedi dove se ne sono andati, con il loro aspetto e la loro cavalcatura, anche se se ne sono andati prima del tuo arrivo.
- Aggiunti i giocatori disconnessi in giocatore singolo: quelli del tuo mondo compaiono appena lo apri, compresi quelli di prima dell'installazione della mod.
- Le creature lontane e i giocatori disconnessi ora compaiono appena entri, non qualche secondo dopo.
- Puoi comunque entrare nei server senza la mod: lì vengono mostrate solo le creature che hai già incontrato, senza giocatori lontani, e il registro lo segnala una volta.

#### Modifiche
- I giocatori lontani ora vengono posizionati solo in base alle posizioni condivise dal server. La stima tramite la barra localizzatrice non c'è più, così come l'opzione *Tempo giocatore perso*.

#### Correzioni
- Risolto un problema per cui un giocatore lontano in groppa a un ghast allegro aveva un secondo ghast accanto, e chi stava già cavalcando quando sei entrato fluttuava a mezz'aria.
- Risolto un problema per cui un ghast allegro ricompariva dove era stato cavalcato la prima volta e tornava indietro in volo quando il suo cavaliere lontano scendeva: ora resta dove è stato lasciato.
- Risolto un problema per cui un giocatore lontano che cambia skin manteneva quella vecchia in lontananza.
- Risolto un problema per cui un giocatore che si disconnette in barca sedeva di traverso invece di essere rivolto nella stessa direzione della barca.
- Risolto un problema per cui un giocatore lontano a cavallo sprofondava nel cavallo o si sedeva sulla sua groppa, come modello completo o come immagine semplificata.
- Risolto un problema per cui un giocatore che si disconnette a cavallo lasciava una copia del cavallo accanto a quello su cui siede.
- Altre correzioni e miglioramenti.

#### Compatibilità
- **Mod Menu**: Risolto un problema per cui i pulsanti Website e Issues nella pagina della mod erano disattivati. (Fabric.)

## 0.9.0 — 2026-10-19

### Correzioni
- Risolto un problema per cui i giocatori disconnessi mentre nuotavano restavano in piedi nell'acqua: ora aspettano sulla riva più vicina, oppure remano in barca se la riva è a più di 10 blocchi.
- Risolto un problema per cui l'acqua diventava trasparente attorno ai giocatori disconnessi che remano in barca con un pacchetto di shader come Photon, e scompariva in un grande quadrato attorno alle barche lontane.
- Risolto un problema per cui i giocatori disconnessi che remano in barca in lontananza sembravano in piedi senza di essa mentre veniva creata la loro immagine semplificata.
- Altre correzioni e miglioramenti.

## 0.8.0 — 2026-10-18

I giocatori disconnessi cavalcano le loro cavalcature, i giocatori lontani hanno un'opzione tutta loro, e Living Horizon ora parla 12 lingue in più.

### Aggiunte
- Aggiunto *Giocatori semplificati*, un'opzione per mantenere i giocatori lontani come modelli 3D completi mentre le creature lontane diventano comunque immagini semplificate.
- Aggiunte 12 lingue: tedesco, spagnolo, italiano, portoghese brasiliano, polacco, turco, russo, ucraino, cinese semplificato e tradizionale, giapponese e coreano.
- Aggiunte le cavalcature per i giocatori disconnessi: un giocatore che si è disconnesso a cavallo, in barca o in groppa a un ghast allegro continua a cavalcarlo nei dintorni del punto in cui se n'è andato.
- Aggiunto il controllo della memoria video: la schermata *Entità semplificate...* mostra quanta memoria video usano le immagini delle creature e dei giocatori, e due nuove opzioni fissano un limite per ciascuna.

### Modifiche
- Ogni opzione ora ha un nome e una descrizione più chiari, nello stile delle opzioni di Minecraft, e i cursori delle distanze occupano tutta la larghezza dello schermo.
- I giocatori disconnessi ora percorrono un piccolo giro attorno al punto in cui se ne sono andati, e in lontananza diventano immagini semplificate come i giocatori online, che siano in piedi, seduti, sdraiati o a letto.
- In lontananza, un giocatore a cavallo, in barca, in vagonetto o su qualsiasi altra cavalcatura ora forma con essa un'unica immagine semplificata, molto più leggera di due modelli completi.
- Oltre un centinaio di giocatori lontani, quelli in più ora diventano anch'essi immagini semplificate invece di restare modelli completi.

### Correzioni
- Risolto un problema per cui le creature lontane si vedevano attraverso le colline, comprese quelle di Voxy e di Distant Horizons, dopo il ridimensionamento della finestra del gioco.
- Altre correzioni e miglioramenti.

### Compatibilità
- **Sodium**: Aggiunte le impostazioni di Living Horizon alle *Impostazioni grafiche* di Sodium, in pagine proprie. (Sodium 0.8 e successive.)
- **Distant Horizons**: Risolto un problema per cui i giocatori lontani, i giocatori disconnessi e le gelatine sparivano sotto il suo terreno. (Minecraft 26.1 e successive.)
- **Distant Horizons**: Risolto un problema per cui il suo terreno tagliava le creature e i giocatori che si trovano davanti a esso. (Minecraft 26.1 e successive.)
- **Distant Horizons**: Risolto un problema per cui le creature lontane sfarfallavano e il suo terreno ondeggiava davanti a loro a ogni passo con la visuale oscillante attiva. (Minecraft 26.1 e successive.)

## 0.7.0 — 2026-10-17

I giocatori disconnessi prendono vita nei dintorni del punto in cui se ne sono andati, e gli uccelli diventano piccoli modelli 3D.

### Aggiunte
- Ecco i giocatori disconnessi viventi! Passeggiano, si siedono, osservano bauli e banchi da lavoro, vanno a letto la notte e alzano lo scudo quando vengono colpiti o quando si avvicinano dei mostri; restano sempre a terra, cadono se rompi il blocco sotto di loro e risalgono se li seppellisci.
- Aggiunta un'etichetta *(non in linea)* dopo il nome dei giocatori disconnessi, e guardandone uno da vicino scopri quando è stato visto l'ultima volta. I loro nomi, o i giocatori disconnessi stessi, possono essere nascosti nelle impostazioni.
- Aggiunti gli uccelli in 3D: piccoli modelli come le creature di Minecraft che sbattono le ali, stanno in piedi sulle zampe quando sono appollaiati e diventano immagini semplificate in lontananza. L'opzione *Stile uccelli* riporta i vecchi uccelli in 2D.
- Mmm… mi è sembrato di vedere qualcosa nel cielo. 😉

### Modifiche
- Le gelatine, i cubi di magma e i conigli lontani ora si spostano saltellando invece di scivolare; le gelatine si schiacciano quando atterrano, e le galline sbattono le ali quando scendono di un blocco.
- Le anatre ora si alzano in volo insieme quando ti avvicini e atterrano più avanti sull'acqua, invece di andarsene per sempre.

### Correzioni
- Risolto un problema per cui le creature lontane viste attraverso un cannocchiale si bloccavano: ora contano alla loro dimensione ingrandita per *Dim. min. animazione* e continuano a camminare quando appaiono grandi.
- Risolto un problema per cui le creature lontane giravano su sé stesse all'apertura di un mondo, invece di camminare e pascolare fin dall'inizio.
- Risolto un problema per cui cince, pettirossi e anatre schizzavano avanti e indietro, fluttuavano in aria, stavano dentro le foglie o nuotavano sulla terraferma. Le anatre ora nuotano nel loro stagno invece di comparire proprio accanto a te solo per volare via, e pettirossi e cince saltellano di più e volano via di meno.
- Altre correzioni e miglioramenti.

### Compatibilità
- **Forge, NeoForge e Quilt**: Risolto un problema per cui nell'elenco delle mod veniva mostrata la licenza sbagliata per Living Horizon.

## 0.6.0 — 2026-10-15

Le immagini semplificate delle creature lontane ora vengono conservate da una sessione all'altra, e Living Horizon ha una nuova icona.

### Aggiunte
- Aggiunto il salvataggio su disco delle immagini semplificate delle creature lontane, riutilizzate da una sessione all'altra; vengono ricreate solo dopo un cambio di pacchetti di risorse, di mod o di versione del gioco.

### Modifiche
- Living Horizon ha una nuova icona in pixel art: Steve in primo piano, circondato da creature, villici, giocatori e uccelli fino alle montagne.
- In giocatore singolo, le creature lontane si teletrasportano o corrono verso un altro punto molto più di rado quando torni: seguono le creature reali finché il gioco continua a muoverle, e scompaiono quando queste muoiono.

### Correzioni
- Risolto un problema per cui due creature con lo stesso nome, come villici con abiti diversi, sfarfallavano scambiandosi di posto nella schermata *Entità semplificate*.
- Risolto un problema per cui comparivano sottili linee scure e puntini neri lungo il bordo superiore o inferiore delle immagini semplificate delle creature lontane, e le creature lunghe come i cavalli e i fiutatori venivano tagliate all'altezza del muso o della coda.
- Risolto un problema per cui il gioco rallentava con le immagini semplificate: le stesse creature non vengono più ridisegnate continuamente, e le creature che si somigliano condividono un'unica immagine.
- Altre correzioni e miglioramenti.

### Compatibilità
- **GeckoLib**: Risolto un arresto anomalo di un mondo pochi secondi dopo il caricamento quando una creatura di una mod basata su GeckoLib era stata vista in lontananza. Queste creature non vengono ancora mostrate in lontananza. (Minecraft da 1.21.2 a 1.21.8.)

## 0.5.0 — 2026-10-13

Le immagini semplificate delle creature e dei giocatori molto lontani arrivano su Minecraft da 1.20.1 a 1.21.8.

### Aggiunte
- Aggiunto *Entità semplificate* anche su queste versioni: le creature e i giocatori molto lontani possono essere mostrati come immagini semplificate, il che alleggerisce molto il lavoro del computer. (Minecraft da 1.20.1 a 1.21.8.)

### Correzioni
- Risolto un arresto anomalo all'apertura della schermata *Entità semplificate*. (Minecraft 1.21.8 e precedenti.)
- Risolto un problema per cui le creature già attorno a te quando sei entrato in un mondo mancavano all'orizzonte, dove comparivano solo quelle incontrate dopo.
- Altre correzioni e miglioramenti.

### Compatibilità
- **Forge**: Risolto un arresto anomalo all'avvio con la mod installata. (Minecraft da 1.20.1 a 1.20.4.)

## 0.4.2 — 2026-10-12

### Correzioni
- Risolto un problema per cui una creatura che si sposta oltre la tua distanza di visibilità scompariva per un istante o si girava in un'altra direzione.
- Altre correzioni e miglioramenti.

### Compatibilità
- **Voxy e Distant Horizons**: Risolto un problema per cui i vestiti di un villico, un oggetto tenuto in mano o lo strato esterno di una gelatina si vedevano attraverso le loro colline mentre il resto della creatura era nascosto. (Minecraft 1.21.9 e successive, con Distant Horizons, oppure con Voxy e shader.)

## 0.4.1 — 2026-10-11

### Compatibilità
- **Pacchetti di shader**: Risolto un problema per cui le creature lontane mostrate come immagini semplificate erano troppo scure con pacchetti di shader di Iris come Photon o Complementary; ora sono illuminate dal sole come i modelli completi.
- **Photon con Voxy**: Risolto un problema per cui le creature lontane mostravano l'ombra del terreno alle loro spalle; l'acqua di Voxy appare di nuovo come dovrebbe.
- **Voxy e Distant Horizons**: Risolto un problema per cui le creature lontane si vedevano attraverso le loro colline. (Minecraft 26.1; Minecraft 26.2 e successive con shader, comprese le versioni meno recenti di Iris; Minecraft 26.3 con Iris installato.)
- **Voxy**: Risolto un problema per cui Voxy 0.2.18 non era supportato: le creature lontane stanno di nuovo sul suo terreno e non si vedono più attraverso le sue colline.
- **Distant Horizons**: Risolto un problema per cui le creature lontane venivano nascoste da colline che non si trovano davanti a loro. (Con l'upscaling TAAU di Photon.)

## 0.4.0 — 2026-10-10

Preset di qualità, opzioni di animazione e una prima scansione automatica rendono l'orizzonte più facile da configurare e vivo fin dall'inizio.

### Aggiunte
- Aggiunta una prima scansione automatica: la prima volta che entri in un mondo in giocatore singolo, Living Horizon cerca subito le creature entro 32 chunk, così l'orizzonte è vivo fin dall'inizio. Il raggio di scansione ora si imposta in chunk, come la distanza di visibilità.
- Aggiunti due cursori di animazione che smettono di animare le creature lontane troppo piccole sullo schermo o troppo distanti, per migliorare le prestazioni.
- Aggiunti i preset di qualità: Bassa, Normale, Alta e Ultra impostano con un clic quante creature lontane e quanti uccelli vedi, e fino a che distanza. Alta e Ultra sono pensati per computer potenti.

### Correzioni
- Risolto un problema per cui le creature lontane diventavano nere per un istante senza shader, soprattutto in volo.
- Altre correzioni e miglioramenti.

## 0.3.2 — 2026-10-09

### Compatibilità
- **Voxy e Photon**: Risolto un problema per cui le creature lontane venivano nascoste dalle colline sbagliate con l'upscaling TAAU di Photon.

## 0.3.1 — 2026-10-08

### Compatibilità
- **Voxy e Distant Horizons**: Risolto un problema per cui le creature lontane si vedevano attraverso le loro colline invece di nascondersi dietro, come sulle versioni più recenti. (Minecraft da 1.20 a 1.21.4.)
- **Distant Horizons**: Aggiunto il supporto per Distant Horizons 2.3 e successive, non solo per l'ultima versione.

## 0.3.0 — 2026-10-07

Le creature lontane ora si nascondono dietro le colline anche con il renderer Vulkan del gioco.

### Aggiunte
- Aggiunto il supporto per Vulkan: con il renderer Vulkan del gioco, anche le creature lontane si nascondono dietro le colline, compreso il terreno di Distant Horizons.

### Compatibilità
- **Distant Horizons**: Risolto un problema per cui le creature lontane sfumavano nel suo terreno senza shader.
- **Distant Horizons**: Risolto un problema per cui comparivano sbavature dove finisce la normale distanza di visibilità.

## 0.2.0 — 2026-10-07

La prima versione di Living Horizon: creature, giocatori e uccelli continuano a vivere all'orizzonte oltre la tua distanza di visibilità.

### Aggiunte
- Ecco le creature lontane! Animali, villici e golem restano vivi all'orizzonte oltre la tua distanza di visibilità, pascolando e vagando nei dintorni.
- Aggiunti i giocatori lontani: gli altri giocatori continuano a camminare in lontananza, con la loro skin, l'armatura e la cavalcatura, e i giocatori che si disconnettono restano addormentati dove se ne sono andati.
- Aggiunti gli uccelli: stormi, oche che volano a V, gabbiani sulla costa e pipistrelli di notte animano il cielo.
- Aggiunto l'occultamento delle creature lontane dietro le colline: non vengono disegnate, il che mantiene il gioco fluido.
- Aggiunte le immagini semplificate delle creature e dei giocatori molto lontani, molto più leggere da disegnare quando sono numerosi. Disattivate per impostazione predefinita.
- Aggiunta una scansione dei dintorni: in giocatore singolo, legge le creature dei chunk attorno a te, così compaiono subito all'orizzonte, senza doverle prima incontrare.
- Aggiunta una schermata delle impostazioni: un pulsante *Living Horizon...* nel menu Opzioni apre le impostazioni della mod, con il mondo ancora visibile dietro, e un pulsante ripristina i valori predefiniti.
- Aggiunto un logo per Living Horizon nell'elenco delle mod e in quello dei pacchetti di dati.

### Compatibilità
- **Distant Horizons**: Aggiunto il supporto, così come per Voxy.
- **Quilt, NeoForge e Forge**: Aggiunto il supporto, da Minecraft 1.20 a 26.3.
