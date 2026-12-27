# Living Horizon — Registro de cambios

## Próxima versión

## 0.24.0 — 2026-12-27

### Servidor

#### Añadido
- Añadidos los jugadores desconectados a la barra localizadora de los jugadores con el mod. Los dueños de servidores pueden desactivarlo con `offlineInLocatorBar` en `config/livinghorizon-server.json`, y no se señala a nadie donde la regla del juego de la barra localizadora está desactivada. (Minecraft 1.21.6 y posteriores.) (#572)

#### Correcciones
- Corregido que los jugadores que acaban de morir se mostraran de pie donde cayeron hasta que reaparecían. (#548)
- Corregido que los zorros, ranas, lobos, vacas, cerdos y gallinas lejanos que comparte el servidor aparecieran con su aspecto habitual en lugar del de su bioma. (#571)

### Cliente

#### Añadido
- Añadida la opción *Aparición gradual*: las criaturas lejanas aparecen y desaparecen poco a poco, en vez de golpe, cuando entran en la distancia a la que se muestran o salen de ella. Activada por defecto, en *General*, para las criaturas simplificadas; a través de un catalejo siguen apareciendo de golpe. (#573)
- Añadida la compatibilidad con Minecraft 26.4.1, en Fabric, NeoForge y Forge. (#555)
- Añadidos los jugadores desconectados más cercanos a la barra localizadora, con un anillo hueco donde los conectados son un punto lleno, y *Desconectados en barra* para quitarlos. La barra se muestra ahora aunque no haya nadie más conectado. En un servidor sin el mod, o con una versión más antigua, solo aparecen cuando la barra ya se muestra. (Minecraft 1.21.6 y posteriores.) (#572)
- Se añaden tus FPS en la esquina de las opciones del mod, para ver lo que cuesta cada una. (#558)
- Se añade *FPS objetivo*, desactivado por defecto: elige una cantidad de FPS y el mod dibuja más criaturas, entidades, jugadores y aves lejanas, y más lejos, mientras el juego aguante, y menos cuando vaya más lento. Las opciones lo muestran en directo, y las tuyas vuelven en cuanto lo desactivas. (#558)
- Añadida la memoria de vídeo que le queda a tu tarjeta gráfica, siempre visible sobre los ajustes, con lo que ocupan más o menos las imágenes simplificadas con los ajustes elegidos, y un error cuando está llena o cuando estos ajustes pueden ocupar más de la que queda. No todas las tarjetas gráficas dicen cuánta hay libre. (#558)
- Añadido un mensaje de bienvenida la primera vez que abres las opciones del mod, con un enlace al servidor de Discord, para hacer una pregunta, informar de un problema o ayudar a mejorar el mod. (#537)

#### Cambios
- Las grandes multitudes de criaturas lejanas ocupan mucho menos tiempo del juego, estén fuera de la vista, ocultas tras las colinas o quietas. Con *Criaturas adivinadas* activado y un *Renderizado de criaturas* grande, el juego tampoco da ya un pequeño tirón cada segundo. (#531)
- Las criaturas adivinadas ahora tienen el aspecto del bioma en el que están: zorros, ranas, lobos (Minecraft 1.20.6 y posteriores), vacas, cerdos y gallinas (Minecraft 1.21.5 y posteriores). (#571)
- Las criaturas adivinadas ahora caminan hasta las criaturas reales cuando te acercas, en lugar de desaparecer cuando aparecen las reales. Si hay más que criaturas reales, las que sobran se unen a las criaturas reales de su especie que estén cerca, o desaparecen. (#571)
- *Omitir criaturas ocultas* pesa menos en los FPS, sobre todo sin Voxy, Distant Horizons ni otro mod de terreno lejano. (Con OpenGL.) (#549)
- La pantalla *Imágenes simplificadas* tiene un nuevo aspecto: busca una figura, gírala con el ratón para verla desde cualquier lado y mira cada una de sus imágenes. También se abre desde *Opciones de depuración*. (#558)
- Mirar por un catalejo ya no devuelve a las criaturas lejanas su modelo 3D completo: *Distancia de simplificación* y *Tamaño de simplificación* se aplican ahí como en cualquier otro caso. (#565)
- La memoria de vídeo de las imágenes simplificadas sigue ahora la que tu tarjeta gráfica tiene libre, y una parte se devuelve cuando empieza a faltar. Desactiva *Memoria de imágenes automática* para ajustarla tú; los valores que ya habías cambiado se conservan. (#558)

#### Correcciones
- Corregido que las barcas lejanas se dibujaran una vez por cada jugador a bordo, o giraran cuando un jugador a bordo miraba a su alrededor. (#548)
- Corregido que apareciera por un momento una copia de pie de una criatura cerca de donde acababa de morir. (#548)
- Corregido que *Adivinar criaturas* no terminara nunca en un servidor que comparte su semilla, sin que se adivinaran más criaturas hasta volver a entrar. (#571)
- Se han corregido las criaturas lejanas que flotaban en el cielo donde el terreno aún no se ha cargado, dentro de la distancia de renderizado. (#571)
- Corregido que las criaturas más allá de *Renderizado de criaturas* siguieran dibujándose como imágenes simplificadas mientras el servidor las enviaba. (#573)
- Corregido que las criaturas lejanas aparecieran como modelos 3D completos mientras se creaban sus imágenes simplificadas, lo que ralentizaba el juego cuando había miles, con o sin shaders. Ahora aparecen cuando su imagen está lista. (#565)
- Corregido que las criaturas que caminan en imágenes octaédricas se vieran estiradas o cortadas a cada paso vistas desde arriba, con *Imágenes animadas* activado. Su caminar ocupa algo más de memoria de vídeo. (#532)
- Corregido que *Renderizado de criaturas* y *Máx. de criaturas* no mostraran más criaturas hasta cerrar las opciones, en un jugador. (#558)
- Corregido que los ojos de los enderman se vieran más grandes y brillantes en las imágenes octaédricas que en sus modelos 3D. (Sin shaders.) (#544)
- Corregido un borde oscuro alrededor de los slimes y otras partes translúcidas de las imágenes simplificadas. (#544)
- Corregido que las imágenes simplificadas de los aldeanos lejanos perdieran a veces la ropa de su bioma o de su profesión. (Minecraft 1.21.9 y posteriores.) (#514)
- Corregido que mirar por un catalejo dibujara miles de criaturas lejanas alrededor de lo que muestra, lo que ralentizaba el juego. (#565)
- Más correcciones y mejoras.

#### Compatibilidad
- **Paquetes de shaders**: Corregido que las criaturas lejanas siguieran conservando su modelo 3D cuando había miles a la vista con *Criaturas simplificadas* en *Octaédrico*. Sus imágenes ahora pueden ser algo menos nítidas en esas multitudes y ocupar hasta 256 MB de memoria de vídeo. (#565)
- **Distant Horizons**: Añadida la compatibilidad con la versión 3.5 y su distancia de renderizado mucho mayor: con *Solo sobre terreno* activado, las criaturas lejanas ya no quedan ocultas en las tierras lejanas que muestra con poco detalle. (#563)
- **Distant Horizons**: Corregido que las criaturas lejanas desaparecieran delante de su terreno, sin shaders y con *Ocultar tras el relieve* activado. (Minecraft 26.2 y anteriores.) (#563)
- **Distant Horizons**: Corregido que las criaturas lejanas tardaran a veces en aparecer o en empezar a caminar. (Distant Horizons 2.4 a 3.2.) (#563)
- **Distant Horizons**: Corregido que las criaturas lejanas se vieran a través de sus colinas con sus versiones 3.0 a 3.2. (Minecraft 26.1.) (#563)
- **Distant Horizons**: Corregido que las criaturas lejanas no tuvieran su niebla y se vieran nítidas sobre su terreno con niebla. (Minecraft 1.21.3 a 1.21.11.) (#563)
- **Distant Horizons**: Corregido que todas las criaturas lejanas desaparecieran, con *Solo sobre terreno* activado, al actualizarse a una versión que Living Horizon aún no sabe leer. Igual con Voxy, Lodistance, Farfield, Far View y Ecstatic. (#563, #569)
- **Voxy y Distant Horizons**: Se añadieron criaturas adivinadas en los servidores sin el mod, o que no comparten su semilla, según los biomas del terreno lejano. Son propias del lugar, pero no son las criaturas reales del servidor. (#571)
- **Distant Horizons**: Corregido que faltaran las gaviotas en las costas lejanas. (#571)
- **Forge**: Añadida también la compatibilidad con Minecraft 26.4. (#555)
- **Ixeris**: Corregido que las imágenes simplificadas de las criaturas lejanas aparecieran completamente rojas. (Minecraft 26.3 y posteriores.) (#514)
- **Paquetes de shaders**: Corregido que las imágenes octaédricas de las criaturas lejanas se vieran más claras y planas que sus modelos 3D, sobre todo de día, y que sus ojos brillantes se apagaran de noche. (Minecraft 1.21.6 y posteriores.) (#544)
- **Small Ships**: Corregido que los barcos lejanos con jugadores a bordo se dibujaran varias veces, desplazados o mirando hacia donde no debían. (#548)
- **Voxy**: Corregido que las criaturas lejanas no aparecieran nunca más allá de la distancia de renderizado con sus versiones antiguas. (Voxy 0.2.6 y anteriores.) (#569)
- **Voxy**: Corregido que el juego se congelara para siempre al desactivar Voxy en sus ajustes, o al recargarlo con `/voxy reload`, dentro de un mundo. (#569)

## 0.23.0 — 2026-12-25

### Cliente

#### Añadido
- Mmm… ¿acaba de cruzar algo el cielo nocturno? 😉

## 0.22.1 — 2026-12-23

### Cliente

#### Cambios
- Las imágenes simplificadas de las criaturas lejanas están listas antes, sobre todo con Vulkan. (#554)

#### Correcciones
- Corregido un cierre inesperado cuando criaturas que brillan, como los blazes, se dibujan a lo lejos como imágenes simplificadas, en mundos con muchas criaturas distintas. (#545)
- Más correcciones y mejoras.

#### Compatibilidad
- **Paquetes de shaders**: Corregido que las criaturas lejanas conservaran su modelo 3D cuando había muchas a la vista con *Criaturas simplificadas* en *Octaédrico*. (#554)

## 0.22.0 — 2026-12-20

Compatibilidad con Minecraft 26.4, un modo de simplificación para cada tipo de figura, e imágenes simplificadas más ligeras y nítidas.

### Servidor

#### Cambios
- La actualización completa que el servidor envía cada cinco segundos se reparte ahora a lo largo de esos segundos, unos pocos jugadores a la vez, así que los servidores concurridos dan menos tirones. (#481)

#### Correcciones
- Corregidos los picos de lag cada pocos segundos en los servidores con muchas criaturas, y cada minuto al guardar lo que comparten. Los servidores también arrancan más rápido: los jugadores que el mundo tenía antes del mod solo se leen la primera vez. (#212)

### Cliente

#### Añadido
- Añadida la compatibilidad con Minecraft 26.4, en Fabric y NeoForge, con los ajustes también en los ajustes de vídeo de Sodium. Forge y Quilt todavía no son compatibles con esta versión. (#369)
- Añadido el impacto en el rendimiento de cada ajuste de *Simplificación* a su descripción, de *Bajo* a *Alto*, como hace Sodium con los suyos, para que sea más fácil elegir qué bajar en un ordenador menos potente. (#444)

#### Cambios
- Las imágenes octaédricas ocupan ahora mucha menos memoria de vídeo, sin ningún cambio visible, incluso con paquetes de recursos de muchos colores, así que caben muchas más en *Memoria de imágenes de criaturas* y *Memoria de imágenes de jugadores*. (#464)
- *Criaturas simplificadas*, *Entidades simplificadas* y *Jugadores simplificados* eligen ahora cada uno entre *NO*, *Clásico* y *Octaédrico*, y *Aves simplificadas* entre *NO* y *Clásico*: las criaturas pueden conservar imágenes octaédricas mientras los jugadores usan las clásicas. El botón aparte *Modo octaédrico* desaparece; tus elecciones actuales se conservan. (#444)

#### Correcciones
- Corregido que las imágenes simplificadas mostraran a veces trozos de otra criatura, como un blaze con partes de una vaca. (Minecraft 1.20.1 a 1.21.5.) (#493)
- Corregido que las criaturas lejanas parpadearan cuando una colina las ocultaba casi por completo. (#529)
- Corregido que las criaturas lejanas desaparecieran y volvieran una y otra vez, incluso sin moverte, en mundos donde has encontrado muchas criaturas. (#529)
- Corregido que las criaturas desaparecieran un instante cerca de la *Distancia de simplificación* al pasar de su imagen simplificada a su modelo. (#501)
- Corregido que las criaturas lejanas corrieran a su sitio al acercarte en un jugador: ahora van andando. (#529)
- Corregido que las criaturas desaparecieran en el borde de una distancia de renderizado corta y volvieran en otro lugar al ir y venir. (#529)
- Corregido que las imágenes octaédricas se vieran más delgadas y borrosas que sus modelos, sobre todo de frente: un caballo o una gallina vistos de frente ya no se reducen a una fina franja, y los ojos de un aldeano o el hocico de un cerdo se ven tan nítidos como en las imágenes clásicas. (#464)
- Corregido que las criaturas lejanas se quedaran como modelos 3D completos una vez llena la *Memoria de imágenes de criaturas*, tras cambiar *Mapa de normales* o *Cuadrícula octaédrica*, activar o desactivar un paquete de shaders, cambiar el modo de simplificación o encontrarte con un nuevo tipo de criatura. (#464)
- Corregido que las imágenes simplificadas de los blazes y allays, y los ojos de las arañas y los endermans, se apagaran en la noche en lugar de brillar como las propias criaturas, con o sin shaders. (#492)
- Corregido que las imágenes simplificadas de las criaturas y los jugadores lejanos no volvieran nunca tras cambiar de paquete de recursos con Vulkan, hasta reiniciar el juego. (Minecraft 26.2 y posteriores.) (#494)
- Más correcciones y mejoras.

#### Compatibilidad
- **Book of Dragons**: Corregido que los dragones lejanos se vieran a través de las colinas de Voxy y Distant Horizons. (Forge 1.20.1 y NeoForge 1.21.1.) (#443)
- **Alex's Mobs**: Corregido que las anacondas, serpientes de hueso, ciempiés de las cuevas y gusanos del vacío mostraran solo la cabeza o se desarmaran a lo lejos, con cada parte alejándose por su cuenta; conservan todo su cuerpo, con sus propios colores, y se quedan donde se vieron por última vez. (#435)
- **Cobblemon**: Corregido que los Pokémon lejanos se convirtieran en otro Pokémon al azar al perderse de vista; ahora conservan su especie, su forma y sus colores variocolor. (#432)
- **Distant Horizons**: Más ligero para los FPS junto a él: en Minecraft 26.3, ocultar las criaturas tras sus colinas y mantenerlas fuera de su fundido solo afecta ya a la parte de la pantalla donde están. (#438)
- **Distant Horizons**: Corregido un borde brusco, visible sobre todo en el agua, donde el terreno del juego se une con el suyo: ambos vuelven a fundirse con suavidad. (Minecraft 26.3 y posteriores, sin paquete de shaders.) (#530)
- **Farfield**: Añadida la compatibilidad. Las criaturas lejanas aparecen sobre su terreno lejano y caminan sobre su suelo en lugar de desaparecer más allá de la distancia de renderizado, y las criaturas y los jugadores lejanos se ocultan tras sus colinas como tras cualquier otra. (Sin shaders.) (#451)
- **Paquetes de shaders**: Las imágenes octaédricas ahora giran con suavidad cuando caminas a su alrededor, igual que sin shaders, en lugar de saltar de una imagen a otra, y conservan el sombreado de su modelo, así que *Iluminación de shaders* ya no las cambia. (#501)
- **Quark**: Corregido que las imágenes simplificadas de las vacas, cerdos y gallinas lejanos llevaran todas la textura variada de la primera representada; lo mismo vale para cualquier otro mod que dé a cada criatura una textura propia. (#431)
- **Distant Horizons con Iris**: Corregido que las criaturas lejanas se vieran a través de sus colinas con un paquete de shaders. (Minecraft 26.3, con Iris 1.12.) (#484)

## 0.21.1 — 2026-12-18

### Cliente

#### Correcciones
- Corregido que las criaturas lejanas detrás de colinas y construcciones volvieran a dibujarse un instante al girar rápido la cámara o al moverte, con *Omitir criaturas ocultas* activado, lo que costaba fotogramas para nada. (#520)
- Más correcciones y mejoras.

#### Compatibilidad
- **Distant Horizons**: Corregido que *Omitir criaturas ocultas* dibujara para nada todas las criaturas detrás de sus colinas; recuperas los FPS que costaban. (Minecraft 26.3 con OpenGL, sin shaders.) (#520)
- **Distant Horizons**: Corregido que el agua cerca del borde de la distancia de renderizado parpadeara contra su agua. (Minecraft 26.3, sin Iris.) (#520)

## 0.21.0 — 2026-12-16

### Cliente

#### Correcciones
- Corregido que las copias de criaturas lejanas se quedaran congeladas en su sitio para siempre, reproduciendo su animación, incluso justo al lado de la criatura real, en un mundo explorado desde hace tiempo o en un servidor que comparte muchas criaturas. (#503)
- Corregido que las criaturas adivinadas aparecieran de dos en dos o de tres en tres exactamente en el mismo sitio, o justo encima de la criatura real en tierras exploradas desde entonces, por ejemplo tras un viaje a otra dimensión. (#503)
- Corregido que una criatura que otro mod reemplazaba o dejaba fuera del mundo se quedara dibujada para siempre a lo lejos, junto a la real, incluso después de *Olvidar todo*. (#503)
- Más correcciones y mejoras.

## 0.20.1 — 2026-12-15

### Cliente

#### Compatibilidad
- **Hybrid Aquatic y otros mods**: Corregido un cierre inesperado cuando aparece a lo lejos un jugador sentado o montado. (Minecraft 1.20.1 a 1.21.1.) (#465)

## 0.20.0 — 2026-12-06

Imágenes simplificadas rehechas desde cero con el Modo octaédrico, y grandes multitudes de criaturas lejanas mucho más ligeras para tus FPS.

### Cliente

#### Añadido
- ¡Presentamos el Modo octaédrico! Las criaturas y entidades lejanas se retratan desde todo alrededor y desde arriba, así que sus imágenes simplificadas ya no saltan de un ángulo a otro y se ven bien desde una colina o una torre. *Ajustes octaédricos...* fija cuántas imágenes se toman; experimental, activado por defecto, y usa más memoria de vídeo. (#388)
- Añadidas imágenes simplificadas de los jugadores lejanos agachados, nadando, sentados y tumbados, para que un jugador lejano conserve la forma correcta en lugar de volverse una imagen de pie (*Posturas de jugadores*, activado por defecto; desactívalo para ahorrar memoria de vídeo). (Minecraft 1.21.2 y posteriores.) (#414)
- Añadidos endermans en las islas lejanas del End con *Criaturas adivinadas* activado: una suposición, no su posición real. (#386)
- Añadido un botón *Filtro* en *Criaturas y entidades lejanas* que muestra una categoría de criaturas (hostiles, amistosas, acuáticas u otras), y *Ocultar todo* las oculta entonces con un clic, incluidos los peces y calamares de otros mods. (#385)
- Añadida una pantalla para seguir *Adivinar criaturas* y *Escanear criaturas*: una valla en el mundo muestra los chunks hechos a medida que avanza, y *Detener* lo interrumpe en cualquier momento. *Iniciar* aparece en gris cuando todos los chunks ya están adivinados, y una nueva adivinanza se salta los chunks hechos antes. (#389)

#### Cambios
- Las imágenes simplificadas se preparan mucho más rápido y en su mayor parte junto al juego, las más cercanas y a la vista primero, para tirones más cortos (lo más rápido en Minecraft 1.21.11 y posteriores); un mensaje en el chat avisa de la primera vez, y las criaturas ya no se muestran como modelos completos mientras esperan. (#388, #414)
- Las grandes multitudes de criaturas lejanas cuestan menos en cada fotograma, y elegir cuáles se dibujan ya no detiene el juego unos milisegundos cada segundo. (#406, #415)
- Los jugadores desconectados que descansan a tu alrededor ocupan aproximadamente la mitad del tiempo del juego. (#415)
- Cada plantilla ahora activa el *Modo octaédrico* y simplifica las criaturas desde 24 bloques (Patata) hasta 64 (Ultra), incluidas las que el propio juego dibuja cerca de ti; unos ajustes personalizados conservan sus propios valores. (#388)
- Con un catalejo, las criaturas y entidades lejanas conservan su modelo completo mientras se vean grandes en pantalla; solo las muy pequeñas siguen simplificándose. (#414)
- *Vista previa de imágenes* ahora se llama *Imágenes simplificadas*: cada criatura y entidad gira en su propia tarjeta, indica si sus imágenes son octaédricas o clásicas, y un clic muestra todas las imágenes tomadas para ella. (#388)
- La nube de humo cuando una criatura lejana resulta que ya no está ahora está desactivada por defecto; activa *Humo al desaparecer* en los ajustes *Avanzados* de las criaturas para recuperarla. (#392)

#### Correcciones
- Corregido que los pájaros flotaran medio bloque por encima de losas y escaleras. (#422)
- Corregido que los gigantes, los caballos y otras criaturas grandes volvieran a modelos completos más allá de la *Distancia de simplificación*, de cerca o con un *Tamaño mínimo* aumentado. (#388)
- Corregido que las llamas ambulantes y otras criaturas atadas con una rienda desaparecieran más allá de la distancia de renderizado. (Minecraft 1.21.5 y posteriores.) (#395)
- Corregido que las criaturas que el juego dibuja a tu alrededor estuvieran esperando su imagen simplificada al darte la vuelta. (#414)
- Corregido que pulsar una criatura en *Quieto* en *Criaturas y entidades lejanas* la volviera a poner en *Errante* en lugar de ocultarla. (Minecraft 1.21.10 y anteriores.) (#385)
- Corregido que las pestañas *Criaturas* y *Entidades* de *Criaturas y entidades lejanas* se mostraran como texto en lugar de botones. (Minecraft 1.20.1.) (#385)
- Más correcciones y mejoras.

#### Compatibilidad
- **Distant Horizons**: Corregido que las criaturas sobre su terreno lejano se ocultaran como si estuvieran sobre el vacío con *Solo sobre terreno*, donde guarda las tierras con menos detalle. (#387)
- **Voxy y Distant Horizons**: Corregido que las criaturas adivinadas quedaran mucho tiempo invisibles mientras exploras tierras nuevas, también con el catalejo; donde su terreno ya se mostró una vez, las criaturas aparecen ahora al instante, también en sesiones posteriores. (#387)
- **Forge**: Corregido que el mod no hiciera nada: una advertencia al iniciar el juego, menús con claves sin traducir y, desde Minecraft 1.21.6, ninguna criatura ni jugador lejano. (Minecraft 1.20.4 y posteriores.) (#391)
- **Forge y NeoForge**: Corregido que el botón *Living Horizon...* se superpusiera a *Hecho* en la pantalla de *Opciones* al volver de uno de sus menús. (#376)
- **Paquetes de shaders**: El Modo octaédrico muestra la imagen más cercana, iluminada por el paquete. (#388)
- **Tarjetas gráficas NVIDIA**: Corregido que *Omitir criaturas ocultas* pasara a un método mucho más lento para ocultar las criaturas tras el terreno, lo que costaba muchos fotogramas con cientos de criaturas lejanas. (Minecraft 26.3.) (#414)

## 0.19.0 — 2026-11-28

Imágenes simplificadas que siguen caminando, jugadores desconectados en la lista de jugadores y una nueva plantilla *Patata* para los ordenadores más modestos.

### Servidor

#### Añadido
- Añadidos los jugadores desconectados a la lista de jugadores (Tab) de los jugadores con el mod. Los dueños de servidores pueden limitar esa lista a los conectados con `offlineInTabList` en `config/livinghorizon-server.json`; los jugadores con una versión anterior del mod siempre los muestran. (#361)

### Cliente

#### Añadido
- ¡Presentamos las imágenes simplificadas animadas! Las criaturas, jugadores y entidades lejanos dibujados como imágenes simplificadas ahora caminan, cabalgan con las patas de su montura en movimiento y reman en sus barcas, en lugar de deslizarse congelados en una sola postura. Cada uno que se mueve ocupa el triple de memoria de vídeo para sus imágenes; *Distancia de imágenes animadas* ajusta hasta dónde siguen moviéndose, *Imágenes animadas* lo desactiva y *Vista previa de imágenes...* muestra cuáles están animados. (#353)
- Añadidos los jugadores que se desconectaron a la lista de jugadores (Tab), tras los conectados, con su cabeza y su nombre en gris, los últimos en irse primero. Desactívalo con *Desconectados en la lista*; incluso solo en un mundo, la lista ahora se abre cuando tiene jugadores desconectados que mostrar. (#361)
- Añadida la plantilla *Patata*, que pone todo al mínimo para los ordenadores más modestos: casi todas las criaturas lejanas son entonces imágenes simplificadas, que siguen caminando, en lugar de modelos completos. (#353)

#### Cambios
- Los ajustes que se cambian poco están ahora tras un botón *Avanzado...* en cada sección, en la pantalla del mod y en su página de los ajustes de vídeo de Sodium, y las *Opciones de depuración* solo conservan las herramientas para ver lo que hace el mod. Ningún ajuste cambia de valor. (#378)
- Todas las versiones de Minecraft y todos los cargadores se publican ahora como beta, así que aparecen en CurseForge y en los launchers que ocultan las versiones alfa. (#375)
- El (sin conexión) tras el nombre encima de los jugadores desconectados ahora puede ocultarse con *Marca sin conexión*, dejando solo su nombre. (#361)
- Los jugadores conectados a lo lejos ahora giran con suavidad hacia el ángulo en que los muestra su imagen simplificada, como las criaturas, en lugar de girar de golpe cuando la imagen toma el relevo, y cada figura tarda los mismos pocos bloques en girar, sea cual sea la *Distancia de simplificación*. (Minecraft 1.21.2 y posteriores para los jugadores conectados.) (#353)
- Una criatura lejana que ves y que resulta que ya no está (murió o se marchó mientras no estabas) ahora desaparece en la nube de humo del juego en lugar de esfumarse de golpe, siguiendo el ajuste *Partículas* del juego; los endermans, en cambio, se teletransportan. (#377)

#### Correcciones
- Corregido que las criaturas gigantes de otros mods, como los jefes cuyo modelo es mucho más grande que su hitbox, desaparecieran a lo lejos en cuanto su centro salía de la pantalla o una colina ocultaba sus pies: ahora se muestran en cuanto una parte de ellas está a la vista. (#373)
- Corregido que las criaturas que aparecen a lo lejos se vieran un instante en el aire antes de saltar a su sitio. (#377)
- Más correcciones y mejoras.

#### Compatibilidad
- **GeckoLib**: Las criaturas de los mods que lo usan, como Naturalist, ahora se muestran a lo lejos y como imágenes simplificadas (*Criaturas simplificadas*) en lugar de desaparecer más allá de la distancia de renderizado (Minecraft 1.21.2 a 1.21.8), y reproducen su animación de caminar al moverse en lugar de deslizarse en su pose de reposo (Minecraft 1.20.1 a 1.21.4). (#372)
- **Fresh Animations**: Corregido que las imágenes simplificadas de las criaturas lejanas aparecieran inclinadas, con la cabeza baja o en una postura distinta de un ángulo a otro: ahora están rectas, iguales desde todos los lados, y conservan su propio aspecto del paquete, cuernos incluidos, en lugar de llevar a veces el de otra criatura. (#353)
- **The Graveyard**: Corregido que las cornejas, cuervos y urracas lejanos caminaran por el suelo: ahora vuelan y baten las alas. (#372)
- **Useless Reptile**: Corregido que los dragones lejanos se quedaran rígidos con las alas y las patas extendidas: ahora reproducen sus animaciones. (Minecraft 1.21.11 y posteriores.) (#372)

## 0.18.1 — 2026-11-24

### Cliente

#### Compatibilidad
- **Entity Model Features**: Corregido que los jugadores y criaturas que dibuja Living Horizon caminaran solo con los brazos y las piernas quietas con un paquete de recursos que los anima: ahora se mueven como indica el paquete, y los jugadores desconectados sentados mantienen las piernas dobladas. (Minecraft 1.20.1 a 1.21.1.)
- **Entity Model Features y Fresh Animations**: Corregido que los ajolotes, calamares y peces lejanos se quedaran tumbados de lado, agitándose como fuera del agua: ahora nadan con normalidad.
- **Epic Fight**: Corregido que los jugadores desconectados se quedaran congelados en una sola pose mientras se mueven: ahora caminan, se sientan, duermen y montan con sus animaciones. (NeoForge, Minecraft 1.21.1, con Epic Fight 21.)
- **Entity Texture Features y Entity Model Features**: Corregido que las criaturas lejanas perdieran las texturas del paquete, o tomaran todas la textura y la pose de una misma criatura, como con Fresh Animations. (Minecraft 1.20.1 a 1.21.8.)
- **Entity Texture Features**: Corregido que las imágenes simplificadas de las criaturas lejanas (*Criaturas simplificadas*) llevaran todas la textura de la primera dibujada con un paquete de texturas aleatorias para criaturas: cada una conserva ahora la suya.

## 0.18.0 — 2026-11-21

Aves renovadas: simplificadas por sí solas, mucho más ligeras para tus FPS y repartidas por todo el paisaje lejano.

### Cliente

#### Añadido
- Añadido *Aves simplificadas* en *Rendimiento*, activado por defecto, que dibuja las aves en 3D lejanas como imágenes simplificadas, como las criaturas. Funciona por sí solo (las aves conservaban su modelo completo cuando los jugadores, las criaturas y las entidades lejanas estaban todos desactivados), y las aves posadas cambian ahora al tamaño que ocupan de verdad en pantalla, en lugar de seguir como modelos completos más lejos de lo que indica *Tamaño de simplificación*. (#356)

#### Cambios
- Las aves consumen ahora muchos menos FPS: solo vuelan donde puedes verlas (sin Voxy, Distant Horizons u otro mod de terreno lejano, no se mantiene ninguna más allá de la distancia de renderizado, donde la niebla las ocultaba de todos modos), sus imágenes simplificadas se guardan entre partidas para que entrar en un mundo ya no dé tirones durante varios segundos, y las aves en 3D y sus imágenes cuestan menos de dibujar, también con shaders. (#356)

#### Correcciones
- Corregido que las aves se vieran a través de las colinas del terreno lejano cuando los jugadores, las criaturas y las entidades lejanas estaban todos desactivados. (Con Voxy, Distant Horizons o Lodistance.) (#356)
- Corregido que las aves solo encontraran agua, árboles, campos y costas a tu alrededor: ahora los encuentran en el terreno de Voxy y Distant Horizons más allá de tu distancia de renderizado, así que las bandadas y las aves marinas se reparten por todo el paisaje. (#355)
- Corregido que las copias de las criaturas lejanas quedaran ocultas varios segundos al volver cerca de ellas: la copia ahora se apresura hacia donde está la criatura real, que toma el relevo antes y sin saltos, y la copia de una criatura que ya no está desaparece en menos de un segundo. (#346)
- Corregido que las criaturas desaparecieran para siempre en los servidores que solo envían las criaturas a unas pocas decenas de bloques: las criaturas de las que te alejas ahora siguen a lo lejos, no solo si te alejabas rápidamente. (#346)
- Corregido que las criaturas pequeñas como gallinas, gatos y lobos desaparecieran durante unos bloques antes de que Living Horizon tomara el relevo, con la *Distancia de entidades* por debajo del 100 %. (#346)
- Más correcciones y mejoras.

#### Compatibilidad
- **Fresh Animations**: Corregido que los jugadores desconectados parecieran robots voladores o se hundieran en el suelo al caminar con su modelo de jugador; ahora se sientan bien en cojines y alfombras. (#348)

## 0.17.0 — 2026-11-20

Un juego más fluido con miles de criaturas lejanas, se acabaron los tirones periódicos, y una opción para ocultar las criaturas subterráneas.

### Servidor

#### Compatibilidad
- **Minecraft Comes Alive**: El servidor ahora comparte el aspecto que cada jugador eligió en él una vez que se desconecta, así que los jugadores con el mod ven a los jugadores desconectados tal como Minecraft Comes Alive los muestra, incluso a los que se fueron antes de que llegaran. (#341)

### Cliente

#### Añadido
- Añadido el registro de cambios del juego en todos los idiomas a los que se ha traducido Living Horizon, en lugar de solo en inglés y francés. Sigue el idioma del juego y se muestra en inglés para cualquier otro. (#340)
- Añadida una lista `hiddenMobs` en `config/livinghorizon.json` con las criaturas que nunca se muestran a lo lejos, por identificador (`"minecraft:pig"`) o para todo un mod (`"cobblemon:*"`), para que los modpacks puedan compartir sus elecciones en una lista breve; las criaturas marcadas como *Oculto* en *Criaturas y entidades...* se añaden a ella. (#292)
- Añadido *Ocultar subterráneas*, desactivado por defecto, que deja de dibujar las criaturas lejanas de cuevas, minas y sótanos, lo que aligera el juego y deja el *Máx. de criaturas* para las de la superficie. Una tecla, sin asignar por defecto, lo activa y desactiva en el juego; el Nether y el End nunca se ven afectados. (#90)

#### Cambios
- Las criaturas que Living Horizon recuerda y los jugadores desconectados ahora se guardan en segundo plano, en lugar de provocar un tirón en el juego una vez por minuto o cuando los jugadores se desconectan.
- Ocultar las criaturas lejanas tras el terreno lejano ahora solo afecta a la parte de la pantalla donde se encuentran, para algo más de rendimiento, sobre todo en altas resoluciones. (Minecraft 1.21.9 y posteriores, con Voxy y shaders, Distant Horizons o Lodistance.) (#199)
- Abrir un mundo o entrar en un servidor donde Living Horizon recuerda muchas criaturas ya no congela el juego un momento: aparecen en cuanto se leen. (#335)
- Una vagoneta que sigue en movimiento cuando sale de tu vista ahora continúa por sus raíles, hasta donde el juego la seguiría moviendo, en lugar de detenerse donde la viste por última vez; esto se aplica a las vagonetas activadas en *Criaturas y entidades...*. (#120)
- Los monstruos de otros mods que las versiones anteriores a la 0.13 ocultaban por defecto ahora se muestran a lo lejos como cualquier otra criatura; si habías desactivado alguno tú mismo, vuelve a ocultarlo en *Criaturas y entidades...*. (#292)
- Entrar en un servidor ya no congela el juego un momento cuando hay que mostrar muchas criaturas lejanas o jugadores desconectados: van apareciendo durante los primeros segundos.
- Teletransportarte, cambiar de dimensión o volar rápido con élitros ya no provoca tirones mientras Living Horizon recuerda las muchas criaturas que dejas atrás.
- Con miles de criaturas lejanas a la vista, incluidas las adivinadas, Living Horizon ahora les dedica aproximadamente la mitad de tiempo en cada fotograma, y menos para elegir cuáles mostrar y mantenerlas en movimiento; se nota sobre todo con valores altos de *Máx. de criaturas* o *Renderizado de criaturas*. (#323)

#### Correcciones
- Corregido que los murciélagos no se alejaran cuando caminas hacia ellos, y que las aves y los murciélagos en vuelo se acercaran al alcance de tu mano, donde podías quedarte en medio de ellos y atravesarlos a golpes. (#41)
- Corregido que una criatura que murió fuera de tu vista volviera a aparecer a lo lejos durante unos segundos. (Un jugador.) (#323)
- Corregido que el Enderdragón lejano planeara rígido con las alas quietas: ahora bate las alas, vuela con la cabeza por delante, curva el cuello y la cola al girar y surca el cielo en amplios círculos como el de verdad, y siempre conserva su modelo completo en lugar de una imagen simplificada. (#337)
- Corregido que las criaturas lejanas desaparecieran para siempre, o durante parte del camino al volver hacia ellas, después de que el jugador que aloja un mundo en LAN bajara su *Distancia de entidades*. (#283)
- Corregido que las criaturas lejanas aparecieran en otra dimensión distinta de aquella en la que las viste, como calamares flotando en el aire del Nether. (#344)
- Corregido que las criaturas que van en una barca o una vagoneta desaparecieran o se marcharan por su cuenta a lo lejos: ahora siguen sentadas dentro vaya donde vaya. (#120)
- Corregido que un jugador desconectado al que empujas por un saliente se quedara en el aire junto al borde en lugar de caer. (#338)
- Corregido que los jugadores desconectados cercanos retrocedieran unos bloques hasta donde se desconectaron cuando aparece su skin o su atuendo: siguen desde donde están, con su nuevo aspecto. (#338)
- Corregido que los demás jugadores conectados conservaran su modelo completo mientras el juego los muestre: ahora se convierten en imágenes simplificadas más allá de la *Distancia de simplificación* o por debajo del *Tamaño de simplificación*, como las criaturas, con *Jugadores simplificados* activado, como lo está por defecto. (#336)
- Más correcciones y mejoras.

#### Compatibilidad
- **Ambient Birds**: Corregido que sus aves se quedaran congeladas en el cielo más allá de tu distancia de renderizado: ahora siguen volando, con las alas desplegadas. (#251)
- **Lycanites Mobs**: Corregido que las criaturas lejanas como el Jouste, el Krake o el Bobeko desaparecieran o se vieran a través de las colinas de Voxy o de Distant Horizons: ahora aparecen como imágenes simplificadas y se ocultan correctamente tras las colinas. (Forge, Minecraft 1.20.1.) (#255)
- **Mac y tarjetas gráficas antiguas**: Corregido un cierre inesperado alrededor de un segundo después de entrar en un mundo; las criaturas lejanas siguen ocultándose tras el terreno lejano allí, y *Omitir criaturas ocultas* sigue funcionando. (#334)
- **Minecraft Comes Alive**: Corregido que los jugadores desconectados se mostraran con su skin normal en lugar del modelo de aldeano o de jugador personalizado que eligieron; para los jugadores que se desconectaron antes de que llegaras, el mod también debe estar en el servidor. (#341)
- **Valkyrien Skies**: Corregido que los asientos, vehículos y pasajeros de una nave flotaran en el lugar equivocado a lo lejos, apartados de su nave. (Minecraft 1.20.1.) (#255)

## 0.16.0 — 2026-11-05

Los jugadores desconectados cobran vida a tu alrededor, y tres mods de terreno lejano más son compatibles: Lodistance, Far View y Ecstatic.

### Cliente

#### Añadido
- Añadida la posibilidad de apartar a los jugadores desconectados de tu camino caminando contra ellos; ellos nunca te empujan, ya que solo existen en tu juego.
- Añadidos jugadores desconectados que pescan: cerca del agua, pueden detenerse en la orilla para pescar un rato, solo uno a la vez en un mismo tramo de costa.
- Añadidos jugadores desconectados que se resguardan de la lluvia: algunos van a ponerse bajo un techo o un árbol a su alcance y esperan allí hasta que escampa, mientras los demás siguen como de costumbre.
- Añadidos jugadores desconectados que se reúnen junto al fuego: al anochecer, se colocan delante de una hoguera o un horno a su alcance, cada uno en su propio sitio.
- Añadidos jugadores desconectados que charlan: dos cercanos pueden acercarse el uno al otro y charlar un rato, cara a cara, nunca más de dos a la vez y solo una conversación en una misma zona.
- Añadidos jugadores desconectados que te devuelven la mirada: se giran para mirarte cuando los miras de cerca, y uno que te está mirando se agacha cuando tú lo haces.

#### Cambios
- Los jugadores desconectados ahora duermen en una cama a su alcance, o se quedan de pie, en lugar de tumbarse en el suelo por la noche.
- Las imágenes simplificadas de las barcas y vehículos altos, como los veleros de Shippy Ships, ahora son más nítidas, y los más altos, como el galeón, también tienen una, en lugar de dibujarse siempre como modelo completo, que exige más al rendimiento.
- Las criaturas y los jugadores lejanos ahora giran poco a poco hacia el ángulo en el que los muestra su imagen simplificada a medida que se acercan a la distancia en la que esta los sustituye, en lugar de girar de golpe en el cambio, así que el paso del modelo 3D a la imagen se nota menos.

#### Correcciones
- Corregido que los jugadores desconectados volvieran al lugar donde se desconectaron o se quedaran completamente quietos cuando te alejas: ahora siguen paseando justo donde están, y donde no hay sitio para pasear, dan unos pasos, se dan la vuelta o se sientan un rato.
- Más correcciones y mejoras.

#### Compatibilidad
- **Lodistance**: Añadida la compatibilidad. Las criaturas y los jugadores lejanos se ocultan tras su terreno lejano como tras cualquier colina y se funden con su niebla, y las criaturas lejanas caminan sobre su suelo, igual que con Voxy y Distant Horizons. (Minecraft 26.3, con OpenGL, sin shaders.)
- **Far View**: Añadida la compatibilidad. Las criaturas lejanas ahora se muestran y caminan sobre su terreno lejano y se ocultan tras sus colinas, en lugar de quedar ocultas más allá de la distancia de renderizado, y las criaturas que dibuja como cajas entre 128 bloques y la distancia de renderizado ya no se muestran dos veces superpuestas. (Forge y NeoForge, Minecraft 1.20.1 a 1.21.4.)
- **Ecstatic**: Añadida la compatibilidad. Las criaturas lejanas ahora aparecen sobre su terreno y caminan sobre su suelo en lugar de desaparecer más allá de la distancia de renderizado, se ocultan correctamente tras sus colinas, siguen visibles delante de ellas y se funden con su niebla. (NeoForge, Minecraft 1.21.1, un jugador; la niebla, sin shaders.)
- **Paquetes de shaders**: Añadida la iluminación de las imágenes simplificadas por los paquetes que leen mapas de normales, como Photon con *Normal Mapping* activado: un lado al sol y el otro a la sombra, como sus modelos 3D, en lugar de verse planas y más oscuras. Estas imágenes ocupan el doble de memoria de vídeo; la nueva opción *Iluminación de shaders* lo desactiva. (Minecraft 1.21.6 y posteriores.)
- **NeoForge**: Las versiones para Minecraft 1.21.4 y 1.21.11 ahora se publican como beta, así que aparecen en CurseForge y en los launchers que ocultan las versiones alfa.
- **Forge**: Corregido que apuntar a un jugador desconectado no mostrara nada: ahora muestra su nombre y cuándo se le vio por última vez. (Forge, Minecraft 1.20.1 a 1.20.4.)
- **Bobby**: Corregido que las criaturas lejanas desaparecieran justo más allá de la distancia hasta la que el servidor las envía, sobre el terreno que conserva Bobby, y que los jugadores lejanos se detuvieran en seco al salir de esa distancia.
- **Shippy Ships**: Corregido que el galeón desapareciera en cuanto sale de la distancia de renderizado: ahora sigue visible a lo lejos donde lo dejaste, como los demás barcos del mod.

## 0.15.0 — 2026-10-31

Las criaturas adivinadas llenan las tierras que nadie ha explorado todavía, y los ajustes ganan valores escritos con el teclado, una vista previa de las distancias en el mundo y límites más seguros.

### Servidor

#### Añadido
- Añadidas criaturas en tierras inexploradas: el servidor muestra a sus jugadores las criaturas que el mundo colocaría en las regiones que nadie ha explorado todavía, hasta 512 bloques alrededor de cada uno por defecto. Se adivinan a partir de la semilla y pueden ser distintas, o no estar, una vez allí; desactívalo o cambia su alcance en los ajustes del servidor.
- Añadida la opción de compartir la semilla, desactivada por defecto: el servidor puede compartir la semilla del mundo con los jugadores que tienen el mod, para que su juego adivine por sí mismo las criaturas en cualquier lugar, con un catalejo o con *Adivinar criaturas*. Conocer la semilla revela todo sobre el mundo.

#### Cambios
- El servidor ahora comparte qué jugadores vuelan con élitros, para que se muestren planeando a gran distancia.

### Cliente

#### Añadido
- ¡Presentamos las criaturas adivinadas! Las regiones que nadie ha explorado todavía ya no están vacías: Living Horizon adivina a partir de la semilla qué criaturas colocaría allí el mundo, hasta donde alcance *Renderizado de criaturas*. Solo es una suposición: pueden ser distintas o no estar cuando llegues. En los mundos de un jugador y en los servidores con el mod; *Criaturas adivinadas* las oculta.
- Añadidas criaturas adivinadas con el catalejo: muestra las criaturas adivinadas de las zonas inexploradas allí donde apuntes, a cualquier distancia. En un servidor, este debe compartir su semilla.
- Añadido el botón *Adivinar criaturas*, que muestra de una vez las criaturas adivinadas hasta 1024 chunks a tu alrededor y las conserva para tus próximas sesiones. En un servidor, este debe compartir su semilla.
- Añadidos accesos directos en los ajustes del mod a Modrinth, CurseForge, Nexus Mods y el sitio web oficial, junto a Discord.
- Añadidos los valores escritos: los deslizadores que terminan en *Sin límite* (cantidades máximas y distancias de renderizado) aceptan un valor escrito con el teclado, incluso más allá de su último paso, y la página de Sodium también lo muestra. Haz clic derecho en un deslizador para introducir un valor exacto; las flechas del teclado mueven cada deslizador paso a paso.
- Añadida una vista previa de las distancias: pasar el cursor por encima de una opción de distancia o cambiarla muestra su límite directamente en el mundo, detrás del menú.

#### Cambios
- La *Distancia de simplificación* ahora se puede desactivar: las criaturas, entidades, jugadores y aves solo se convierten entonces en imágenes simplificadas cuando parecen lo bastante pequeños en pantalla.
- *Máx. de criaturas* ahora llega hasta 4000 antes de *Sin límite*.
- *Sin límite* ahora está en el extremo derecho de los deslizadores de distancia de renderizado, después de 4000 bloques, en lugar del izquierdo, así que van de la distancia más corta a la más larga.
- El juego ahora pide confirmación antes de poner en *Sin límite* un número de criaturas, entidades o jugadores desconectados, o una distancia de renderizado, lo que puede reducir mucho los FPS o incluso provocar un cierre inesperado. En la página de Sodium, la pregunta aparece con *Aplicar*.
- Ninguna opción es ya ilimitada por defecto: *Renderizado de jugadores*, *Distancia de animación* y *Renderizado de entidades* se detienen en 4000 bloques, las plantillas *Alto* y *Ultra* muestran como máximo 1500 y 3000 criaturas, *Ultra* hasta 2048 bloques, y las opciones que seguían con los antiguos valores por defecto pasan a los nuevos.
- Los jugadores lejanos que vuelan con élitros ahora se muestran con las alas desplegadas en una auténtica postura de vuelo, en lugar de correr erguidos en el aire.
- Las imágenes simplificadas de las criaturas ya no se regeneran al desactivar y volver a activar un paquete de recursos, y la carga de recursos ya no congela el juego mientras se buscan.
- Las criaturas muy grandes ahora conservan su modelo 3D completo mientras sigan pareciendo grandes en pantalla, en lugar de convertirse en una imagen simplificada pixelada.

#### Correcciones
- Corregido que las criaturas lejanas, incluidas las adivinadas, se ocultaran sobre el terreno lejano como si no hubiera nada debajo: durante un rato tras abrir un mundo, entre miles de criaturas adivinadas o cuando Voxy o Distant Horizons tardan en responder.
- Corregido que un jugador que se desconectó en mitad del agua perdiera su barca cuando te alejas: la conserva de cerca y de lejos, y también la próxima vez que juegues.
- Corregido que un jugador que se desconectó en el aire, planeando con élitros o cayendo, volviera allí arriba cuando te alejas: descansa en el suelo que tiene debajo, y con Voxy o Distant Horizons incluso antes de que te acerques.
- Corregido que las criaturas lejanas más allá de la *Distancia de animación*, o más pequeñas que el *Tamaño mín. animado*, se deslizaran de un lado a otro con las patas quietas, temblando: se quedan donde están, y siguen caminando desde donde se detuvieron cuando vuelven a estar lo bastante cerca.
- Más correcciones y mejoras.

#### Compatibilidad
- **Distant Horizons**: Corregido que las criaturas lejanas destacaran con nitidez sobre su paisaje con niebla: ahora reciben la misma niebla que su terreno y se difuminan con él. (Sin shaders.)
- **Ice and Fire**: Los dragones, anfiteres e hipogrifos ahora tienen imágenes simplificadas vistas desde abajo y desde arriba, como los fantasmas y los aviones, así que se ven bien cuando vuelan sobre ti o cuando los miras desde arriba. Corregido que los dragones lejanos se mostraran como un primer plano de sus patas o de un ala: ahora tienen imágenes completas a su tamaño real, los dragones de distintas edades ya no comparten una misma, y las serpientes marinas conservan su modelo 3D en lugar de una imagen recortada.

## 0.14.0 — 2026-10-29

Las barcas, los vehículos y los maniquíes tienen sus propios ajustes e imágenes simplificadas, y el registro de cambios ya está en el juego.

### Cliente

#### Añadido
- Añadidos los vehículos de otros mods, como los aviones de Immersive Aircraft: ahora siguen visibles más allá de la distancia de renderizado donde se dejaron, igual que las barcas. Los vehículos en los que vas sin conducir, como las vagonetas, están desactivados por defecto y se pueden activar en *Criaturas y entidades...*.
- Añadidos ajustes propios para las barcas, los vehículos y los maniquíes, separados de los de las criaturas: si se muestran, cuántos y hasta dónde. Su distancia de renderizado es ilimitada por defecto.
- Añadida la simplificación separada para criaturas y entidades: *Entidades simplificadas* pasa a ser dos opciones, *Criaturas simplificadas* y *Entidades simplificadas*. Las barcas, los vehículos y los maniquíes ahora también pueden convertirse en imágenes simplificadas a lo lejos, también vistos desde arriba o desde abajo; *Jugadores simplificados* ahora es independiente, y la pantalla de imágenes se llama ahora *Vista previa de imágenes...*, con una pestaña para las entidades.
- Añadido un registro de cambios en el juego: un nuevo botón en los ajustes del mod, también en la página de Sodium, muestra qué ha cambiado en cada versión sin salir del juego.

#### Cambios
- Entrar en un servidor sin Living Horizon, o con una versión demasiado antigua o demasiado reciente, ahora muestra un mensaje en el chat que avisa de que allí no se mostrarán los jugadores lejanos. No aparece si *Mostrar jugadores* está desactivado.
- La pantalla *Criaturas y entidades...* ahora separa las criaturas y las demás entidades en dos pestañas; allí, las barcas y los vehículos simplemente se muestran u ocultan.
- Mostrar u ocultar un tipo en *Criaturas y entidades...* ahora se aplica al momento en el mundo que hay detrás del menú, sin cerrarlo.
- Los ajustes de *Criaturas y entidades lejanas* ahora se dividen en tres partes: *General*, *Criaturas* y *Entidades*.
- Con *Jugadores simplificados*, un jugador lejano en una barca, una vagoneta o un avión, o sobre un ghast feliz, ahora se muestra correctamente desde arriba y desde abajo, en lugar de siempre de perfil.
- Un jugador que se desconecta en pleno vuelo ahora se queda en el aire en su avión, que se mantiene suspendido o da vueltas según estuviera quieto o en movimiento.
- La pantalla *Vista previa de imágenes* ahora indica de dónde viene cada imagen (compartida, reutilizada de una sesión anterior, nueva o sin guardar), y cuándo y en qué mundo se creó.
- Los gatos, lobos y loros a los que has ordenado sentarse ahora siguen sentados a lo lejos, en lugar de levantarse y marcharse a pasear.

#### Correcciones
- Corregido un cierre inesperado al abrir *Criaturas y entidades...* desde el menú principal. (Minecraft 26.x.)
- Corregido que los vehículos y criaturas lejanos de algunos mods, como los aviones de Immersive Aircraft, se volvieran negros por un momento al acercarte.
- Corregido que la montura o el vehículo de un jugador lejano, como un avión de otro mod, apareciera por segunda vez a su lado.
- Más correcciones y mejoras.

## 0.13.0 — 2026-10-28

Todas las criaturas viven ahora en el horizonte por defecto, los fantasmas y los ghasts vuelan allí, y el juego va más fluido con criaturas lejanas.

### Cliente

#### Cambios
- Living Horizon ahora calcula en segundo plano por dónde pueden caminar las criaturas lejanas y los jugadores desconectados, sin ralentizar el juego.
- Los fantasmas lejanos ahora dan vueltas en el cielo y los ghasts flotan lentamente a la deriva, en lugar de quedarse inmóviles en el aire.
- Como imágenes simplificadas, los fantasmas y los ghasts ahora también se muestran desde abajo y desde arriba, como las aves, y no solo de lado.
- El juego ya no pierde tiempo con cada criatura lejana en cada fotograma. (Vulkan en Minecraft 26.2 y posteriores, Distant Horizons en Minecraft 26.3.)
- Los monstruos, murciélagos, peces y todas las demás criaturas ahora se muestran a lo lejos por defecto y deambulan como los animales; los endermans, por ejemplo, siguen visibles a lo largo del End. Las criaturas que habías ocultado siguen ocultas.

#### Correcciones
- Corregido que los botones de la parte inferior de *Criaturas y entidades lejanas* se superpusieran; *Restablecer por defecto* vuelve a estar a la izquierda de *Hecho*. (Minecraft 1.20.1.)
- Más correcciones y mejoras.

#### Compatibilidad
- **Voxy y Distant Horizons**: El juego espera menos al controlador gráfico en cada fotograma cuando se muestran criaturas lejanas sobre su terreno. La mejora es mayor en tarjetas NVIDIA con la *Optimización de subprocesos* activada.
- **Distant Horizons**: Corregido que el juego se quedara bloqueado para siempre al cruzar un portal o salir de un mundo.

## 0.12.1 — 2026-10-27

### Cliente

#### Correcciones
- Corregido que `/livinghorizon benchmark` se ofreciera a los jugadores: solo sirve para probar el mod.
- Más correcciones y mejoras.

## 0.12.0 — 2026-10-23

Los dueños de servidores eligen ahora qué comparte Living Horizon, y las multitudes lejanas cuestan mucho menos con el nuevo *Tamaño de simplificación*.

### Servidor

#### Añadido
- Añadidos los ajustes del servidor: elige qué comparte Living Horizon (jugadores conectados, jugadores desconectados y criaturas), hasta qué distancia, solo entre compañeros de equipo si lo deseas, y qué jugadores o dimensiones no se comparten nunca. Están en `config/livinghorizon-server.json` y se aplican en pocos segundos, sin reiniciar.

#### Correcciones
- Corregido que los jugadores en modo espectador o con invisibilidad fueran visibles para los demás a lo lejos, y donde se desconectaron.

#### Compatibilidad
- **Forge**: Corregido que los jugadores con el mod fueran expulsados de un servidor Forge que también lo tiene, con el mensaje «mismatched mod channel list». (Forge 1.20.2 y posteriores.)

### Cliente

#### Añadido
- Añadido un botón de Discord en los ajustes del mod, también en la página de Sodium, para unirte al Discord de Living Horizon con un clic y hacer una pregunta o informar de un problema.
- Añadida la versión de Living Horizon en las pantallas de ajustes y el panel de depuración, útil para incluirla al informar de un error.
- Añadido *Tamaño de simplificación*: las criaturas, jugadores y aves lejanos se convierten en imágenes simplificadas en cuanto parecen más pequeños que un tamaño determinado en pantalla (10 píxeles por defecto), incluso antes de la *Distancia de simplificación*. Lo que apenas se ve resulta mucho menos costoso de dibujar.

#### Cambios
- *Omitir criaturas ocultas* consume mucho menos con muchas criaturas y jugadores lejanos en pantalla, y Living Horizon hace menos trabajo entre bastidores.
- Las versiones de Fabric, Quilt y NeoForge para Minecraft 1.21 y 1.21.1 ahora se publican como beta, así que aparecen en CurseForge y en los launchers que ocultan las versiones alfa.
- Las criaturas, jugadores y aves lejanos ahora piden mucha menos memoria al juego en cada fotograma, lo que reduce los tirones.
- Las aves que están detrás de ti o que son demasiado pequeñas para verse ya no se dibujan.

#### Correcciones
- Corregido que las criaturas lejanas flotaran en el vacío, dibujadas donde todavía no había terreno visible bajo ellas, ya fuera el del juego, el de Voxy o el de Distant Horizons.
- Más correcciones y mejoras.

#### Compatibilidad
- **Forge**: Corregido que los mundos de un jugador se cerraran nada más abrirse con el mensaje «mismatched mod channel list». (Forge 1.20.2 y posteriores.)
- **Distant Horizons**: Corregido que las criaturas lejanas desaparecieran o dejaran de caminar en sus colinas y montañas en los mundos de un jugador.

## 0.11.0 — 2026-10-22

Un benchmark para medir lo que cuesta el mod, y guardados más seguros tanto en el servidor como en el cliente.

### Servidor

#### Cambios
- El servidor dedica menos tiempo a elegir qué skins y monturas enviar a cada jugador, y envía las listas largas de jugadores desconectados en varias partes, en lugar de en un único mensaje demasiado grande para el juego.
- En un servidor con esta versión, los jugadores también la necesitan para ver a los jugadores lejanos.

#### Correcciones
- Corregido que `livinghorizon-positions.dat` se sobrescribiera cuando el servidor no puede leerlo: ahora se conserva como `livinghorizon-positions.dat.bad` y la consola lo indica.

### Cliente

#### Añadido
- Añadido el comando `/livinghorizon benchmark`: mide lo que cuesta cada parte del mod en tu mundo y genera un informe para adjuntarlo al informar de un error.
- Añadido `/livinghorizon benchmark world`: crea un mundo de prueba siempre idéntico, lleno de criaturas y jugadores desconectados, para que las mediciones se puedan comparar de una vez a otra. Tu propio mundo no se modifica.
- Añadido *Máx. desconectados*: limita cuántos jugadores desconectados se muestran a la vez, empezando por los más cercanos (256 por defecto). Los demás vuelven a aparecer a medida que te acercas.

#### Cambios
- Cuando el mod del servidor es demasiado antiguo o demasiado reciente para el tuyo, el registro ahora indica cuál hay que actualizar, en lugar de afirmar que el servidor no tiene el mod.
- Mostrar jugadores desconectados a lo lejos cuesta menos, y los que quedan ocultos tras las colinas ya no se dibujan.

#### Correcciones
- Corregido que los jugadores desconectados se mostraran más allá del *Renderizado de jugadores*.
- Corregido que los maniquíes lejanos se convirtieran en Alex en lugar de conservar la skin que llevan de cerca, la de un jugador o la de un paquete de recursos. (Minecraft 1.21.9 y posteriores.)
- Corregido que las capas de los maniquíes lejanos se quedaran levantadas en el aire en lugar de colgar como de cerca. (Minecraft 1.21.9 y posteriores.)
- Corregido que un error al editar `livinghorizon.json` a mano borrara el archivo: ahora se conserva como `livinghorizon.json.bad` y el registro lo indica.
- Corregido que los archivos de las criaturas recordadas (las que Living Horizon sigue mostrando a lo lejos) y de los jugadores desconectados se dañaran si el juego se cierra durante un guardado. Un archivo dañado se conserva como `.bad` en lugar de vaciarse.
- Corregido que el juego diera tirones al entrar en un servidor con muchos jugadores desconectados.
- Corregido que una imagen simplificada guardada que esté dañada dejara al juego sin memoria: ahora simplemente se vuelve a generar.
- Corregido que los jugadores conectados y desconectados de una dimensión de un mod, como el Aether, se mostraran en otra, como el Twilight Forest. En un servidor, este también necesita esta versión.
- Más correcciones y mejoras.

#### Compatibilidad
- **Photon y Distant Horizons**: Corregido que el agua dejara al descubierto su fondo desnudo y sombreado con *Ocultar tras el relieve* activado cuando hay una criatura o un jugador lejano a la vista. (Minecraft 26.3.)
- **Oculus**: Corregido que las criaturas lejanas desaparecieran tras el terreno de Distant Horizons con un paquete de shaders, cada vez más al aumentar la distancia de renderizado. (Forge.)
- **Entity Culling**: Corregido que las criaturas y los jugadores lejanos sacudieran la cabeza a toda velocidad, con Entity Culling solo o junto con Chloride.
- **Voxy**: Corregido que las criaturas lejanas sobre su terreno se desvanecieran en el color de la niebla a partir de cierta distancia; ahora reciben la misma niebla que el paisaje que las rodea. (Sin shaders.)

## 0.10.0 — 2026-10-20

Presentamos Living Horizon en servidores: cada jugador, cada criatura y cada jugador desconectado, compartidos a cualquier distancia.

### Servidor

#### Añadido
- ¡Presentamos Living Horizon en servidores! Pon el jar en la carpeta `mods` del servidor (Fabric, Quilt, NeoForge o Forge, más la Fabric API en Fabric y Quilt). No hace falta configurar nada, y sustituye al paquete de datos.
- Añadidos los jugadores compartidos en tiempo real: el servidor envía la posición de cada jugador cinco veces por segundo a los jugadores que tienen el mod, con su skin, su armadura, los objetos que llevan en la mano y su montura.
- Añadidas las criaturas compartidas: el servidor envía las criaturas que hay a menos de 2048 bloques de cada jugador, incluso las que ese jugador nunca ha visto (animales, aldeanos, gólems, allays y barcas), con su montura, arnés, armadura o cofre.
- Añadidos los jugadores desconectados compartidos: el servidor recuerda dónde se desconectó cada jugador, su aspecto, su montura y cuándo se fue, y lo transmite a todos, incluidos los jugadores que entran más tarde.
- Añadidos los jugadores de antes de la instalación: en el primer arranque, el servidor encuentra a los jugadores que el mundo ya conocía y los muestra como jugadores desconectados donde se fueron, con su equipo.
- Añadido el guardado con el mundo: todo se guarda en `livinghorizon-positions.dat`, en la carpeta del mundo. Una criatura se olvida cuando su chunk se carga y ya no está allí.
- Añadidos los mundos en LAN: un mundo abierto en LAN lo comparte todo a través del juego del anfitrión, sin instalar nada más.
- Los jugadores sin el mod pueden seguir entrando; el servidor simplemente no les envía nada.
- Mantén el mod actualizado tanto en el servidor como en los juegos de los jugadores: un juego que no entiende los mensajes del servidor los ignora.
- Privacidad: el servidor comparte la posición de cada jugador con todos los jugadores que tienen el mod, a cualquier distancia. Asegúrate de avisar a tus jugadores.
- El paquete de datos ya no se usa: quítalo de la carpeta `datapacks` del mundo. Las coordenadas ya no pasan por la tabla de puntuación, así que ya no aparecen en las puntuaciones ni en la barra lateral.

#### Correcciones
- Corregido que los jugadores que siguen en un servidor o en un mundo en LAN desaparecieran cuando se cierra: ahora se quedan donde estaban como jugadores desconectados.

### Cliente

#### Añadido
- Añadidos todos los jugadores a cualquier distancia: en un servidor con el mod, ahora ves a todos los demás jugadores, estén donde estén, con su skin, su armadura, los objetos que llevan en la mano y su montura.
- Añadidas las criaturas que nunca has visto: en un servidor con el mod, las criaturas lejanas aparecen enseguida, incluso aquellas a las que nunca te has acercado, con su montura, arnés, armadura o cofre.
- Añadidos los jugadores desconectados al entrar: los ves donde se fueron, con su aspecto y su montura, aunque se fueran antes de que llegaras.
- Añadidos los jugadores desconectados en los mundos de un jugador: los de tu mundo aparecen en cuanto lo abres, incluidos los de antes de instalar el mod.
- Las criaturas lejanas y los jugadores desconectados aparecen ahora en cuanto entras, no unos segundos después.
- Puedes seguir entrando en servidores sin el mod: allí solo se muestran las criaturas que ya has visto, sin jugadores lejanos, y el registro lo menciona una vez.

#### Cambios
- Los jugadores lejanos ahora se colocan solo a partir de las posiciones que comparte el servidor. Desaparece la estimación mediante la barra localizadora, junto con la opción *Tiempo de jugador perdido*.

#### Correcciones
- Corregido que un jugador lejano montado en un ghast feliz tuviera un segundo ghast a su lado, y que uno que ya iba montado cuando entraste flotara en el aire.
- Corregido que un ghast feliz reapareciera donde se montó por primera vez y volviera volando cuando su jinete lejano se baja: ahora se queda donde se dejó.
- Corregido que un jugador lejano que cambia de skin conservara la antigua a lo lejos.
- Corregido que un jugador que se desconecta en una barca se sentara de lado en lugar de mirar en la misma dirección que la barca.
- Corregido que un jugador lejano montado a caballo se hundiera en él o se sentara en su grupa, como modelo completo o como imagen simplificada.
- Corregido que un jugador que se desconecta montado a caballo dejara una copia del caballo junto al que monta.
- Más correcciones y mejoras.

#### Compatibilidad
- **Mod Menu**: Corregido que los botones Website e Issues de la página del mod aparecieran en gris. (Fabric.)

## 0.9.0 — 2026-10-19

### Correcciones
- Corregido que los jugadores que se desconectaron mientras nadaban se quedaran de pie en el agua: ahora esperan en la orilla más cercana, o reman en una barca si la orilla está a más de 10 bloques.
- Corregido que el agua se volviera transparente alrededor de los jugadores desconectados que reman en una barca con un paquete de shaders como Photon, y que desapareciera en un gran cuadrado alrededor de las barcas lejanas.
- Corregido que los jugadores desconectados que reman en una barca a lo lejos aparecieran de pie sin ella mientras se crea su imagen simplificada.
- Más correcciones y mejoras.

## 0.8.0 — 2026-10-18

Los jugadores desconectados montan en sus monturas, los jugadores lejanos tienen su propio ajuste y Living Horizon habla ahora 12 idiomas más.

### Añadido
- Añadido *Jugadores simplificados*, una opción para mantener a los jugadores lejanos como modelos 3D completos mientras las criaturas lejanas siguen convirtiéndose en imágenes simplificadas.
- Añadidos 12 idiomas: alemán, español, italiano, portugués de Brasil, polaco, turco, ruso, ucraniano, chino simplificado y tradicional, japonés y coreano.
- Añadidas monturas para los jugadores desconectados: un jugador que se desconectó a caballo, en una barca o sobre un ghast feliz sigue montándolo por los alrededores del lugar donde se fue.
- Añadido el control de la memoria de vídeo: la pantalla *Entidades simplificadas...* muestra cuánta memoria de vídeo usan las imágenes de las criaturas y de los jugadores, y dos nuevas opciones fijan un límite para cada una.

### Cambios
- Cada opción tiene ahora un nombre y una descripción más claros, al estilo de las opciones de Minecraft, y los deslizadores de distancia ocupan todo el ancho de la pantalla.
- Los jugadores desconectados ahora dan un pequeño paseo en círculo alrededor del lugar donde se fueron, y a lo lejos se convierten en imágenes simplificadas como los jugadores conectados, ya estén de pie, sentados, tumbados o en la cama.
- A lo lejos, un jugador montado en un caballo, una barca, una vagoneta o cualquier otra montura forma ahora una sola imagen simplificada con ella, mucho más ligera que dos modelos completos.
- A partir de unos cien jugadores lejanos, los que sobran ahora también se convierten en imágenes simplificadas en lugar de seguir como modelos completos.

### Correcciones
- Corregido que las criaturas lejanas se vieran a través de las colinas, incluidas las de Voxy y Distant Horizons, después de cambiar el tamaño de la ventana del juego.
- Más correcciones y mejoras.

### Compatibilidad
- **Sodium**: Añadidos los ajustes de Living Horizon a la pantalla *Gráficos* de Sodium, en sus propias páginas. (Sodium 0.8 y posteriores.)
- **Distant Horizons**: Corregido que los jugadores lejanos, los jugadores desconectados y los slimes desaparecieran bajo su terreno. (Minecraft 26.1 y posteriores.)
- **Distant Horizons**: Corregido que su terreno cortara a las criaturas y los jugadores que están delante de él. (Minecraft 26.1 y posteriores.)
- **Distant Horizons**: Corregido que las criaturas lejanas parpadearan y su terreno oscilara delante de ellas a cada paso con el balanceo de la vista activado. (Minecraft 26.1 y posteriores.)

## 0.7.0 — 2026-10-17

Los jugadores desconectados cobran vida alrededor del lugar donde se fueron, y las aves se convierten en pequeños modelos 3D.

### Añadido
- ¡Presentamos los jugadores desconectados con vida! Pasean, se sientan, miran cofres y estaciones de trabajo, se van a la cama por la noche y levantan el escudo cuando reciben un golpe o cuando se acercan monstruos; siempre se quedan en el suelo, caen si rompes el bloque que tienen debajo y vuelven a subir si los entierras.
- Añadida una etiqueta *(sin conexión)* tras el nombre de los jugadores desconectados, y al mirar a uno de cerca se indica cuándo se le vio por última vez. Sus nombres, o los propios jugadores desconectados, se pueden ocultar en los ajustes.
- Añadidas aves en 3D: pequeños modelos como las criaturas de Minecraft que baten las alas, se apoyan en sus patas cuando están posadas y se convierten en imágenes simplificadas a lo lejos. La opción *Estilo de aves* recupera las antiguas aves en 2D.
- Hmm… Me ha parecido ver algo en el cielo. 😉

### Cambios
- Los slimes, cubos de magma y conejos lejanos ahora se mueven a saltos en lugar de deslizarse; los slimes se aplastan al aterrizar, y las gallinas baten las alas al bajar un bloque.
- Los patos ahora alzan el vuelo juntos cuando te acercas y se posan más adelante en el agua, en lugar de marcharse para siempre.

### Correcciones
- Corregido que las criaturas lejanas vistas a través de un catalejo se quedaran congeladas: ahora cuentan con su tamaño ampliado para el *Tamaño mín. animado* y siguen caminando cuando parecen grandes.
- Corregido que las criaturas lejanas giraran sobre sí mismas al abrir un mundo, en lugar de caminar y pastar desde el principio.
- Corregido que los herrerillos, petirrojos y patos fueran y vinieran sin parar, flotaran en el aire, se quedaran dentro de las hojas o nadaran en tierra firme. Los patos ahora nadan por su estanque en lugar de aparecer justo a tu lado solo para echar a volar, y los petirrojos y herrerillos dan más saltitos y echan a volar menos.
- Más correcciones y mejoras.

### Compatibilidad
- **Forge, NeoForge y Quilt**: Corregido que se mostrara una licencia equivocada para Living Horizon en la lista de mods.

## 0.6.0 — 2026-10-15

Las imágenes simplificadas de las criaturas lejanas se conservan ahora de una sesión a otra, y Living Horizon estrena icono.

### Añadido
- Añadido el guardado en el disco de las imágenes simplificadas de las criaturas lejanas, reutilizadas de una sesión a otra; solo se regeneran tras un cambio de paquetes de recursos, de mods o de versión del juego.

### Cambios
- Living Horizon tiene un nuevo icono en pixel art: Steve en primer plano, rodeado de criaturas, aldeanos, jugadores y aves hasta las montañas.
- En los mundos de un jugador, las criaturas lejanas se teletransportan o corren hacia otro lugar con mucha menos frecuencia cuando vuelves: siguen a las criaturas reales mientras el juego las siga moviendo, y desaparecen cuando estas mueren.

### Correcciones
- Corregido que dos criaturas con el mismo nombre, como aldeanos con distintos atuendos, parpadearan intercambiándose el sitio en la pantalla *Entidades simplificadas*.
- Corregidas las finas líneas oscuras y los puntos negros en el borde superior o inferior de las imágenes simplificadas de las criaturas lejanas, y las criaturas alargadas como los caballos y los sniffers cortadas por el hocico o la cola.
- Corregido que el juego se ralentizara con las imágenes simplificadas: las mismas criaturas ya no se vuelven a dibujar una y otra vez, y las que se parecen comparten una sola imagen.
- Más correcciones y mejoras.

### Compatibilidad
- **GeckoLib**: Corregido un cierre inesperado de un mundo unos segundos después de cargarse cuando se había visto a lo lejos una criatura de un mod con GeckoLib. Estas criaturas todavía no se muestran a lo lejos. (Minecraft 1.21.2 a 1.21.8.)

## 0.5.0 — 2026-10-13

Las imágenes simplificadas de las criaturas y los jugadores muy lejanos llegan a Minecraft 1.20.1 a 1.21.8.

### Añadido
- Añadido *Entidades simplificadas* también en estas versiones: las criaturas y los jugadores muy lejanos se pueden mostrar como imágenes simplificadas, lo que le ahorra mucho trabajo a tu ordenador. (Minecraft 1.20.1 a 1.21.8.)

### Correcciones
- Corregido un cierre inesperado al abrir la pantalla *Entidades simplificadas*. (Minecraft 1.21.8 y anteriores.)
- Corregido que faltaran en el horizonte las criaturas que ya estaban a tu alrededor al entrar en un mundo, donde solo aparecían las que encontrabas después.
- Más correcciones y mejoras.

### Compatibilidad
- **Forge**: Corregido un cierre inesperado al iniciar con el mod instalado. (Minecraft 1.20.1 a 1.20.4.)

## 0.4.2 — 2026-10-12

### Correcciones
- Corregido que una criatura que se aleja más allá de tu distancia de renderizado desapareciera un momento o se girara hacia otro lado.
- Más correcciones y mejoras.

### Compatibilidad
- **Voxy y Distant Horizons**: Corregido que la ropa de un aldeano, un objeto en la mano o la capa exterior de un slime se vieran a través de sus colinas mientras el resto de la criatura está oculto. (Minecraft 1.21.9 y posteriores, con Distant Horizons, o con Voxy y shaders.)

## 0.4.1 — 2026-10-11

### Compatibilidad
- **Paquetes de shaders**: Corregido que las criaturas lejanas mostradas como imágenes simplificadas se vieran demasiado oscuras con paquetes de shaders de Iris como Photon o Complementary; ahora reciben la luz del sol como los modelos completos.
- **Photon con Voxy**: Corregido que las criaturas lejanas mostraran la sombra del terreno que tienen detrás; el agua de Voxy vuelve a verse como debe.
- **Voxy y Distant Horizons**: Corregido que las criaturas lejanas se vieran a través de sus colinas. (Minecraft 26.1; Minecraft 26.2 y posteriores con shaders, incluidas versiones antiguas de Iris; Minecraft 26.3 con Iris instalado.)
- **Voxy**: Corregida la compatibilidad con Voxy 0.2.18: las criaturas lejanas vuelven a apoyarse en su terreno y ya no se ven a través de sus colinas.
- **Distant Horizons**: Corregido que las criaturas lejanas quedaran ocultas por colinas que no están delante de ellas. (Con el reescalado TAAU de Photon.)

## 0.4.0 — 2026-10-10

Plantillas de calidad, ajustes de animación y un primer escaneo automático hacen el horizonte más fácil de configurar y vivo desde el principio.

### Añadido
- Añadido un primer escaneo automático: la primera vez que entras en un mundo de un jugador, Living Horizon busca enseguida las criaturas en un radio de 32 chunks, para que el horizonte esté vivo desde el principio. El radio de escaneo ahora se ajusta en chunks, como la distancia de renderizado.
- Añadidos dos deslizadores de animación que dejan de animar las criaturas lejanas demasiado pequeñas en pantalla o demasiado alejadas, para mejorar el rendimiento.
- Añadidas plantillas de calidad: Bajo, Normal, Alto y Ultra ajustan con un clic cuántas criaturas lejanas y aves ves, y hasta dónde. Alto y Ultra están pensadas para ordenadores potentes.

### Correcciones
- Corregido que las criaturas lejanas se volvieran negras por un momento sin shaders, sobre todo mientras vuelan.
- Más correcciones y mejoras.

## 0.3.2 — 2026-10-09

### Compatibilidad
- **Voxy y Photon**: Corregido que las criaturas lejanas quedaran ocultas por las colinas equivocadas con el reescalado TAAU de Photon.

## 0.3.1 — 2026-10-08

### Compatibilidad
- **Voxy y Distant Horizons**: Corregido que las criaturas lejanas se vieran a través de sus colinas en lugar de ocultarse tras ellas, como en las versiones recientes. (Minecraft 1.20 a 1.21.4.)
- **Distant Horizons**: Añadida la compatibilidad con Distant Horizons 2.3 y posteriores, no solo con la última versión.

## 0.3.0 — 2026-10-07

Las criaturas lejanas se ocultan ahora tras las colinas también con el renderizador Vulkan del juego.

### Añadido
- Añadida la compatibilidad con Vulkan: con el renderizador Vulkan del juego, las criaturas lejanas también se ocultan tras las colinas, incluido el terreno de Distant Horizons.

### Compatibilidad
- **Distant Horizons**: Corregido que las criaturas lejanas se desvanecieran dentro de su terreno sin shaders.
- **Distant Horizons**: Corregidas las manchas que aparecían donde termina la distancia de renderizado normal.

## 0.2.0 — 2026-10-07

La primera versión de Living Horizon: las criaturas, los jugadores y las aves siguen viviendo en el horizonte más allá de tu distancia de renderizado.

### Añadido
- ¡Presentamos las criaturas lejanas! Los animales, aldeanos y gólems siguen vivos en el horizonte más allá de tu distancia de renderizado, pastando y deambulando.
- Añadidos los jugadores lejanos: los demás jugadores siguen caminando a lo lejos, con su skin, su armadura y su montura, y los jugadores que se desconectan se quedan dormidos donde se fueron.
- Añadidas las aves: bandadas, gansos volando en V, gaviotas sobre la costa y murciélagos por la noche dan vida al cielo.
- Añadida la ocultación de las criaturas lejanas tras las colinas: no se dibujan, lo que mantiene el juego fluido.
- Añadidas imágenes simplificadas de las criaturas y los jugadores muy lejanos, mucho más ligeras de dibujar cuando hay muchos. Desactivadas por defecto.
- Añadido un escaneo de los alrededores: en los mundos de un jugador, lee las criaturas de los chunks que te rodean para que aparezcan enseguida en el horizonte, sin tener que encontrarlas antes.
- Añadida una pantalla de ajustes: un botón *Living Horizon...* en el menú Opciones abre los ajustes del mod con el mundo aún visible detrás, y un botón restablece los valores por defecto.
- Añadido un logo de Living Horizon en la lista de mods y en la de paquetes de datos.

### Compatibilidad
- **Distant Horizons**: Añadida la compatibilidad, además de con Voxy.
- **Quilt, NeoForge y Forge**: Añadida la compatibilidad, de Minecraft 1.20 a 26.3.
