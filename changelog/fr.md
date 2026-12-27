# Living Horizon — Journal des modifications

## Prochaine version

## 0.24.0 — 2026-12-27

### Serveur

#### Ajouts
- Ajout des joueurs déconnectés sur la barre de localisation des joueurs qui ont le mod. Les propriétaires de serveur peuvent le désactiver avec `offlineInLocatorBar` dans `config/livinghorizon-server.json`, et personne n'y est indiqué là où la règle du jeu de la barre de localisation est désactivée. (Minecraft 1.21.6 et suivants.) (#572)

#### Corrections
- Correction des joueurs qui viennent de mourir, affichés debout là où ils sont tombés jusqu'à leur réapparition. (#548)
- Correction des renards, grenouilles, loups, vaches, cochons et poules lointains partagés par le serveur qui apparaissaient avec leur apparence habituelle au lieu de celle de leur biome. (#571)

### Client

#### Ajouts
- Ajout d'*Apparition progressive* : les créatures lointaines apparaissent et disparaissent peu à peu, au lieu d'un seul coup, quand elles entrent dans la distance où elles sont affichées ou en sortent. Activé par défaut, dans *Général*, pour les créatures simplifiées ; à travers une longue-vue, elles apparaissent toujours d'un seul coup. (#573)
- Ajout de la prise en charge de Minecraft 26.4.1, sur Fabric, NeoForge et Forge. (#555)
- Ajout des joueurs déconnectés les plus proches sur la barre de localisation, par un anneau creux là où les joueurs en ligne sont un point plein, avec *Hors ligne sur la barre* pour les masquer. La barre s'affiche maintenant même sans personne d'autre en ligne. Sur un serveur sans le mod, ou avec une version plus ancienne, ils n'apparaissent que lorsque la barre est déjà affichée. (Minecraft 1.21.6 et suivants.) (#572)
- Ajout de vos FPS dans le coin des réglages du mod, pour voir ce que coûte chacun. (#558)
- Ajout de *FPS cible*, désactivé par défaut : choisissez un nombre de FPS, et le mod affiche plus de créatures, d'entités, de joueurs et d'oiseaux lointains, et plus loin, tant que le jeu suit, et moins quand il est plus lent. Les réglages le montrent en direct, et les vôtres reviennent dès que vous le désactivez. (#558)
- Ajout de la mémoire vidéo restante de votre carte graphique, toujours visible au-dessus des options, avec ce que prennent environ les images simplifiées selon les réglages choisis, et une erreur quand elle est pleine ou quand ces réglages peuvent en prendre plus qu'il n'en reste. Certaines cartes graphiques n'indiquent pas combien de mémoire est libre. (#558)
- Ajout d'un message d'accueil la première fois que vous ouvrez les réglages du mod, avec un lien vers le serveur Discord, pour poser une question, signaler un problème ou aider à améliorer le mod. (#537)

#### Changements
- Les grandes foules de créatures lointaines prennent bien moins de temps au jeu, qu'elles soient hors du champ de vision, cachées derrière les collines ou immobiles. Avec *Créatures devinées* activé et une grande *Distance d'affichage des créatures*, le jeu ne saccade plus non plus légèrement chaque seconde. (#531)
- Les créatures devinées ont maintenant l'apparence du biome où elles se trouvent : renards, grenouilles, loups (Minecraft 1.20.6 et plus), vaches, cochons et poules (Minecraft 1.21.5 et plus). (#571)
- Les créatures devinées marchent maintenant jusqu'aux vraies créatures quand vous approchez, au lieu de disparaître quand les vraies apparaissent. Quand elles sont plus nombreuses que les vraies, celles en trop rejoignent les vraies créatures de leur espèce toutes proches, ou disparaissent. (#571)
- *Ignorer cachés* pèse moins sur vos FPS, surtout sans Voxy, Distant Horizons ni autre mod de terrain lointain. (Avec OpenGL.) (#549)
- L'écran *Images simplifiées* change d'apparence : cherchez une figure, tournez-la à la souris pour la voir de tous les côtés et regardez chacune de ses images. Il s'ouvre aussi depuis *Paramètres de débogage*. (#558)
- Regarder dans une longue-vue ne redonne plus aux créatures lointaines leur modèle 3D complet : *Distance de simplification* et *Taille de simplification* s'y appliquent désormais comme partout ailleurs. (#565)
- La mémoire vidéo des images simplifiées suit désormais ce que votre carte graphique a de libre, et une partie est rendue quand elle vient à manquer. Désactivez *Mémoire des images automatique* pour la régler vous-même ; les valeurs que vous aviez déjà changées sont conservées. (#558)

#### Corrections
- Correction des bateaux lointains dessinés une fois par joueur à bord, ou qui tournaient quand un joueur à bord regardait autour de lui. (#548)
- Correction d'une copie debout d'une créature qui apparaissait un instant près de l'endroit où elle venait de mourir. (#548)
- Correction de *Deviner les créatures* qui ne se terminait jamais sur un serveur partageant sa seed, sans plus aucune créature devinée jusqu'à la reconnexion. (#571)
- Correction des créatures lointaines qui flottaient dans le ciel là où le terrain n'est pas encore chargé, dans la distance de rendu. (#571)
- Correction des créatures au-delà de *Distance d'affichage des créatures* encore dessinées en images simplifiées tant que le serveur les envoyait. (#573)
- Correction des créatures lointaines qui apparaissaient en modèle 3D complet pendant la création de leurs images simplifiées, ce qui ralentissait le jeu quand elles étaient des milliers, avec ou sans shaders. Elles apparaissent désormais une fois leur image prête. (#565)
- Correction des créatures qui marchent en images octaédriques et paraissaient étirées ou coupées à chaque pas vues d'en haut, avec *Images animées* activé. Leur marche prend un peu plus de mémoire vidéo. (#532)
- Correction de *Distance d'affichage des créatures* et *Créatures max* qui n'affichaient pas plus de créatures avant la fermeture des réglages, en solo. (#558)
- Correction des yeux des endermen qui paraissaient plus grands et plus lumineux sur les images octaédriques que sur leurs modèles 3D. (Sans shaders.) (#544)
- Correction d'un bord sombre autour des slimes et des autres parties translucides des images simplifiées. (#544)
- Correction des images simplifiées des villageois lointains qui perdaient parfois les habits de leur biome ou de leur métier. (Minecraft 1.21.9 et plus.) (#514)
- Correction de la longue-vue qui faisait dessiner des milliers de créatures lointaines autour de ce qu'elle montre, ce qui ralentissait le jeu. (#565)
- Autres corrections et améliorations.

#### Compatibilité
- **Packs de shaders**: Correction des créatures lointaines qui gardaient encore leur modèle 3D quand des milliers étaient en vue avec *Créatures simplifiées* sur *Octaédrique*. Leurs images peuvent désormais être un peu moins nettes dans de telles foules, et prendre jusqu'à 256 Mo de mémoire vidéo. (#565)
- **Distant Horizons**: Ajout de la prise en charge de la version 3.5 et de sa distance d'affichage bien plus grande : avec *Sur terrain seulement* activé, les créatures lointaines ne restent plus cachées sur les terres lointaines qu'il affiche avec peu de détails. (#563)
- **Distant Horizons**: Correction des créatures lointaines qui disparaissaient devant son relief, sans shaders et avec *Masquer par le relief* activé. (Minecraft 26.2 et antérieures.) (#563)
- **Distant Horizons**: Correction des créatures lointaines parfois lentes à apparaître ou à se mettre à marcher. (Distant Horizons 2.4 à 3.2.) (#563)
- **Distant Horizons**: Correction des créatures lointaines visibles à travers ses collines avec ses versions 3.0 à 3.2. (Minecraft 26.1.) (#563)
- **Distant Horizons**: Correction des créatures lointaines sans son brouillard, nettes sur son relief embrumé. (Minecraft 1.21.3 à 1.21.11.) (#563)
- **Distant Horizons**: Correction de la disparition de toutes les créatures lointaines, avec *Sur terrain seulement* activé, quand il passe à une version que Living Horizon ne sait pas encore lire. De même avec Voxy, Lodistance, Farfield, Far View et Ecstatic. (#563, #569)
- **Voxy et Distant Horizons**: Ajout des créatures devinées sur les serveurs sans le mod, ou qui ne partagent pas leur seed, d'après les biomes du terrain lointain. Elles correspondent à l'endroit, mais ne sont pas les vraies créatures du serveur. (#571)
- **Distant Horizons**: Correction des mouettes absentes des côtes lointaines. (#571)
- **Forge**: Ajout de la prise en charge de Minecraft 26.4 également. (#555)
- **Ixeris**: Correction des images simplifiées des créatures lointaines qui apparaissaient entièrement rouges. (Minecraft 26.3 et plus.) (#514)
- **Packs de shaders**: Correction des images octaédriques des créatures lointaines qui paraissaient plus claires et plus plates que leurs modèles 3D, surtout de jour, et dont les yeux lumineux s'éteignaient la nuit. (Minecraft 1.21.6 et plus.) (#544)
- **Small Ships**: Correction des navires lointains avec des joueurs à bord, dessinés plusieurs fois, décalés ou tournés dans le mauvais sens. (#548)
- **Voxy**: Correction des créatures lointaines qui n'apparaissaient jamais au-delà de la distance d'affichage avec ses anciennes versions. (Voxy 0.2.6 et antérieures.) (#569)
- **Voxy**: Correction du jeu qui se figeait définitivement quand vous désactivez Voxy dans ses paramètres, ou le rechargez avec `/voxy reload`, en étant dans un monde. (#569)

## 0.23.0 — 2026-12-25

### Client

#### Ajouts
- Hmm… quelque chose vient-il de traverser le ciel nocturne ? 😉

## 0.22.1 — 2026-12-23

### Client

#### Changements
- Les images simplifiées des créatures lointaines sont prêtes plus vite, surtout avec Vulkan. (#554)

#### Corrections
- Correction d'un plantage quand des créatures lumineuses, comme les Blazes, sont dessinées en images simplifiées au loin, dans les mondes aux nombreuses créatures différentes. (#545)
- Autres corrections et améliorations.

#### Compatibilité
- **Packs de shaders**: Correction des créatures lointaines qui gardaient leur modèle 3D quand beaucoup étaient en vue avec *Créatures simplifiées* sur *Octaédrique*. (#554)

## 0.22.0 — 2026-12-20

Prise en charge de Minecraft 26.4, un mode de simplification pour chaque type de créature, d'entité et de joueur, et des images simplifiées plus légères et plus nettes.

### Serveur

#### Changements
- La mise à jour complète que le serveur envoie toutes les cinq secondes est maintenant répartie sur ces secondes, quelques joueurs à la fois : les serveurs très fréquentés saccadent moins. (#481)

#### Corrections
- Correction des pics de lag toutes les quelques secondes sur les serveurs avec beaucoup de créatures, et chaque minute pendant la sauvegarde de ce qu'ils partagent. Les serveurs démarrent aussi plus vite : les joueurs que le monde avait avant le mod ne sont lus que la première fois. (#212)

### Client

#### Ajouts
- Ajout de la prise en charge de Minecraft 26.4, sur Fabric et NeoForge, avec les réglages aussi dans les paramètres vidéo de Sodium. Forge et Quilt ne sont pas encore pris en charge sur cette version. (#369)
- Ajout de l'impact sur les performances de chaque réglage de *Simplification* dans son infobulle, de *Faible* à *Élevé*, comme Sodium le fait pour les siens, pour choisir plus facilement quoi baisser sur un ordinateur moins puissant. (#444)

#### Changements
- Les images octaédriques prennent maintenant bien moins de mémoire vidéo, sans changement visible, même avec des packs de ressources aux nombreuses couleurs : bien plus d'entre elles tiennent dans *Mémoire des images de créatures* et *Mémoire des images de joueurs*. (#464)
- *Créatures simplifiées*, *Entités simplifiées* et *Joueurs simplifiés* choisissent maintenant chacun entre *Non*, *Classique* et *Octaédrique*, et *Oiseaux simplifiés* entre *Non* et *Classique* : les créatures peuvent garder des images octaédriques pendant que les joueurs en ont des classiques. Le bouton séparé *Mode octaédrique* disparaît ; vos choix actuels sont conservés. (#444)

#### Corrections
- Correction des images simplifiées qui montraient parfois des morceaux d'une autre créature, comme un Blaze avec des parties de vache. (Minecraft 1.20.1 à 1.21.5.) (#493)
- Correction des créatures lointaines qui clignotaient quand une colline les cachait presque entièrement. (#529)
- Correction des créatures lointaines qui disparaissaient et revenaient sans cesse, même sans bouger, dans les mondes où vous en avez croisé beaucoup. (#529)
- Correction des créatures qui disparaissaient un instant près de la *Distance de simplification* en repassant de leur image simplifiée à leur modèle. (#501)
- Correction des créatures lointaines qui couraient rejoindre leur place à votre approche en solo : elles y vont maintenant en marchant. (#529)
- Correction des créatures qui disparaissaient au bord d'une courte distance d'affichage, puis revenaient ailleurs, lors de vos allers-retours. (#529)
- Correction des images octaédriques qui paraissaient plus minces et plus floues que leurs modèles, surtout de face : un cheval ou un poulet vu de face ne se réduit plus à une fine lamelle, et les yeux d'un villageois ou le groin d'un cochon sont aussi nets que dans les images classiques. (#464)
- Correction des créatures lointaines qui restaient des modèles 3D complets une fois la *Mémoire des images de créatures* pleine, après un changement de *Normal map* ou de *Grille octaédrique*, l'activation ou la désactivation d'un pack de shaders, un changement de mode de simplification ou la rencontre d'un nouveau type de créature. (#464)
- Correction des images simplifiées des Blazes et des Allays, et des yeux des araignées et des Endermen, qui s'éteignaient dans la nuit au lieu de briller comme les créatures elles-mêmes, avec ou sans shaders. (#492)
- Correction des images simplifiées des créatures et joueurs lointains qui ne revenaient plus après un changement de pack de ressources avec Vulkan, jusqu'au redémarrage du jeu. (Minecraft 26.2 et plus.) (#494)
- Autres corrections et améliorations.

#### Compatibilité
- **Book of Dragons**: Correction des dragons lointains visibles à travers les collines de Voxy et de Distant Horizons. (Forge 1.20.1 et NeoForge 1.21.1.) (#443)
- **Alex's Mobs**: Correction des anacondas, serpents d'os, scolopendres des cavernes et vers du Néant qui n'affichaient que leur tête ou se disloquaient au loin, chaque partie partant de son côté ; ils gardent tout leur corps, dans leurs propres couleurs, et restent là où ils ont été vus pour la dernière fois. (#435)
- **Cobblemon**: Correction des Pokémon lointains qui se changeaient en un autre Pokémon au hasard une fois hors de vue ; ils gardent maintenant leur espèce, leur forme et leurs couleurs chromatiques. (#432)
- **Distant Horizons**: Plus léger pour les FPS à ses côtés : sur Minecraft 26.3, cacher les créatures derrière ses collines et les garder hors de son fondu ne touche plus que la partie de l'écran où elles se trouvent. (#438)
- **Distant Horizons**: Correction d'une démarcation nette, surtout visible sur l'eau, là où le terrain du jeu rejoint le sien : les deux se fondent de nouveau en douceur. (Minecraft 26.3 et plus, sans pack de shaders.) (#530)
- **Farfield**: Ajout de sa prise en charge. Les créatures lointaines apparaissent sur son terrain lointain et marchent sur son sol au lieu de disparaître au-delà de la distance d'affichage, et les créatures et joueurs lointains se cachent derrière ses collines comme derrière n'importe quelle autre. (Sans shaders.) (#451)
- **Packs de shaders**: Les images octaédriques tournent maintenant en douceur quand vous en faites le tour, comme sans shaders, au lieu de sauter d'une image à l'autre, et gardent l'ombrage de leur modèle, si bien qu'*Éclairage des shaders* ne les modifie plus. (#501)
- **Quark**: Correction des images simplifiées des vaches, cochons et poules lointains qui portaient toutes la texture variante du premier représenté ; il en va de même pour tout autre mod qui donne à chaque créature sa propre texture. (#431)
- **Distant Horizons avec Iris**: Correction des créatures lointaines visibles à travers ses collines avec un pack de shaders. (Minecraft 26.3, avec Iris 1.12.) (#484)

## 0.21.1 — 2026-12-18

### Client

#### Corrections
- Correction des créatures lointaines cachées derrière les collines et les constructions qui étaient redessinées un instant quand vous tourniez vite la caméra ou vous déplaciez, avec *Ignorer cachés* activé, ce qui coûtait des images par seconde pour rien. (#520)
- Autres corrections et améliorations.

#### Compatibilité
- **Distant Horizons**: Correction d'*Ignorer cachés* qui dessinait inutilement toutes les créatures derrière ses collines ; vous retrouvez les images par seconde qu'elles coûtaient. (Minecraft 26.3 avec OpenGL, sans shaders.) (#520)
- **Distant Horizons**: Correction de l'eau en bordure de la distance d'affichage qui scintillait contre son eau. (Minecraft 26.3, sans Iris.) (#520)

## 0.21.0 — 2026-12-16

### Client

#### Corrections
- Correction des copies de créatures lointaines qui restaient figées sur place pour toujours, en jouant leur animation, même juste à côté de la vraie créature, dans un monde exploré depuis un moment ou sur un serveur qui partage beaucoup de créatures. (#503)
- Correction des créatures devinées qui se tenaient à deux ou trois exactement au même endroit, ou juste sur la vraie créature dans les terres explorées depuis, par exemple après un passage dans une autre dimension. (#503)
- Correction d'une créature qu'un autre mod remplaçait ou retirait du monde et qui restait affichée au loin pour toujours, à côté de la vraie, même après *Tout oublier*. (#503)
- Autres corrections et améliorations.

## 0.20.1 — 2026-12-15

### Client

#### Compatibilité
- **Hybrid Aquatic et d'autres mods**: Correction d'un plantage quand un joueur assis ou sur une monture apparaît au loin. (Minecraft 1.20.1 à 1.21.1.) (#465)

## 0.20.0 — 2026-12-06

Les images simplifiées entièrement repensées avec le mode octaédrique, et les grandes foules de créatures lointaines bien plus légères pour vos FPS.

### Client

#### Ajouts
- Voici le mode octaédrique ! Les créatures et entités lointaines sont prises en photo tout autour et par-dessus : leurs images simplifiées ne sautent plus d'un angle à l'autre et restent justes vues d'une colline ou d'une tour. *Réglages octaédriques...* règle le nombre de photos ; expérimental, activé par défaut, et demande plus de mémoire vidéo. (#388)
- Ajout d'images simplifiées des joueurs lointains accroupis, en train de nager, assis et allongés : un joueur au loin garde la bonne forme au lieu de devenir une image debout (*Postures des joueurs*, activé par défaut ; désactivez-le pour économiser la mémoire vidéo). (Minecraft 1.21.2 et plus.) (#414)
- Ajout d'Endermen sur les îles lointaines de l'End avec *Créatures devinées* activé : une supposition, pas leur position réelle. (#386)
- Ajout d'un bouton *Filtre* dans *Créatures et entités lointaines* qui liste une catégorie de créatures (hostiles, amicales, aquatiques ou autres) ; *Tout masquer* les masque alors en un clic, poissons et calmars des autres mods compris. (#385)
- Ajout d'un écran pour suivre *Deviner les créatures* et *Scanner les créatures* : une clôture dans le monde montre les chunks faits au fur et à mesure, et *Arrêter* l'interrompt à tout moment. *Démarrer* est grisé quand tous les chunks sont déjà devinés, et une nouvelle devinette passe les chunks faits auparavant. (#389)

#### Changements
- Les images simplifiées sont préparées bien plus vite et surtout à côté du jeu, les plus proches et celles en vue en premier, pour des saccades plus courtes (au plus vite sur Minecraft 1.21.11 et plus) ; un message dans le chat prévient de la toute première, et les créatures ne s'affichent plus en modèles complets pendant qu'elles attendent. (#388, #414)
- Les grandes foules de créatures lointaines coûtent moins à chaque image, et choisir lesquelles dessiner ne bloque plus le jeu quelques millisecondes chaque seconde. (#406, #415)
- Les joueurs déconnectés qui se reposent autour de vous prennent environ deux fois moins de temps au jeu. (#415)
- Chaque préréglage active maintenant le *Mode octaédrique* et simplifie les créatures à partir de 24 blocs (Patate) jusqu'à 64 (Ultra), y compris celles que le jeu dessine lui-même près de vous ; les réglages personnalisés gardent leurs propres valeurs. (#388)
- À la longue-vue, les créatures et entités lointaines gardent leur modèle complet tant qu'elles paraissent grandes à l'écran ; seules les toutes petites sont encore simplifiées. (#414)
- *Aperçu des images* devient *Images simplifiées* : chaque créature et entité tourne sur elle-même dans sa propre carte, indique si ses images sont octaédriques ou classiques, et un clic montre toutes les photos prises pour elle. (#388)
- La bouffée de fumée quand une créature lointaine s'avère disparue est maintenant désactivée par défaut ; activez *Fumée de disparition* dans les réglages *Avancés* des créatures pour la retrouver. (#392)

#### Corrections
- Correction des oiseaux qui flottaient un demi-bloc au-dessus des dalles et des escaliers. (#422)
- Correction des géants, chevaux et autres grandes créatures qui redevenaient des modèles complets au-delà de la *Distance de simplification*, de près ou avec une *Taille minimale* augmentée. (#388)
- Correction des lamas de marchand et autres créatures en laisse qui disparaissaient au-delà de la distance d'affichage. (Minecraft 1.21.5 et plus.) (#395)
- Correction des créatures que le jeu dessine autour de vous qui attendaient leur image simplifiée quand vous vous retourniez. (#414)
- Correction d'un clic sur une créature réglée sur *Immobile* dans *Créatures et entités lointaines* qui la remettait sur *En balade* au lieu de la masquer. (Minecraft 1.21.10 et antérieures.) (#385)
- Correction des onglets *Créatures* et *Entités* de *Créatures et entités lointaines* affichés en simple texte au lieu de boutons. (Minecraft 1.20.1.) (#385)
- Autres corrections et améliorations.

#### Compatibilité
- **Distant Horizons**: Correction des créatures sur son terrain lointain cachées comme au-dessus du vide avec *Sur terrain seulement*, là où il conserve les terres avec moins de détails. (#387)
- **Voxy et Distant Horizons**: Correction des créatures devinées qui restaient longtemps invisibles pendant que vous exploriez de nouvelles terres, à la longue-vue aussi ; là où leur terrain a déjà été affiché, les créatures apparaissent maintenant tout de suite, y compris lors des sessions suivantes. (#387)
- **Forge**: Correction du mod qui ne faisait rien : un avertissement au démarrage du jeu, des menus affichant des clés brutes et, à partir de Minecraft 1.21.6, plus aucune créature ni aucun joueur lointain. (Minecraft 1.20.4 et plus.) (#391)
- **Forge et NeoForge**: Correction du bouton *Living Horizon...* qui chevauchait *Terminé* dans l'écran *Options* en revenant de l'un de ses menus. (#376)
- **Packs de shaders**: Le mode octaédrique affiche l'image la plus proche, éclairée par le pack. (#388)
- **Cartes graphiques NVIDIA**: Correction d'*Ignorer cachés* qui passait à une méthode bien plus lente pour cacher les créatures derrière le terrain, ce qui coûtait beaucoup d'images par seconde avec des centaines de créatures lointaines. (Minecraft 26.3.) (#414)

## 0.19.0 — 2026-11-28

Des images simplifiées qui continuent de marcher, les joueurs déconnectés dans la liste des joueurs, et un nouveau préréglage *Patate* pour les ordinateurs les plus modestes.

### Serveur

#### Ajouts
- Ajout des joueurs déconnectés à la liste des joueurs (Tab) des joueurs qui ont le mod. Les propriétaires de serveur peuvent la réserver aux joueurs en ligne avec `offlineInTabList` dans `config/livinghorizon-server.json` ; les joueurs avec une version plus ancienne du mod les affichent toujours. (#361)

### Client

#### Ajouts
- Voici les images simplifiées animées ! Les créatures, joueurs et entités lointains dessinés en images simplifiées marchent maintenant, chevauchent avec les pattes de leur monture en mouvement et rament dans leur bateau, au lieu de glisser figés dans une seule pose. Chacun de ceux qui bougent prend trois fois plus de mémoire vidéo pour ses images ; *Distance des images animées* règle jusqu'où ils bougent, *Images animées* permet de le désactiver, et *Aperçu des images...* montre lesquels sont animés. (#353)
- Ajout des joueurs déconnectés à la liste des joueurs (Tab), après ceux en ligne, avec leur tête et leur pseudo grisé, les derniers partis en premier. Désactivez-le avec *Déconnectés dans Tab* ; même seul dans un monde, la liste s'ouvre maintenant quand elle a des joueurs déconnectés à montrer. (#361)
- Ajout du préréglage *Patate*, qui met tout au plus bas pour les ordinateurs les plus modestes : presque toutes les créatures lointaines sont alors des images simplifiées, qui marchent toujours, plutôt que des modèles complets. (#353)

#### Changements
- Les paramètres qu'on change rarement se trouvent maintenant derrière un bouton *Avancé...* dans chaque section, sur l'écran du mod et sur sa page dans les paramètres vidéo de Sodium, et les *Paramètres de débogage* ne gardent que les outils pour voir ce que fait le mod. Aucun paramètre ne change de valeur. (#378)
- Toutes les versions de Minecraft et tous les chargeurs sont maintenant publiés en bêta, pour apparaître sur CurseForge et dans les launchers qui masquent les versions alpha. (#375)
- Le (hors ligne) après le pseudo au-dessus des joueurs déconnectés peut maintenant être masqué avec *Mention hors ligne*, pour ne laisser que leur pseudo. (#361)
- Les joueurs en ligne au loin pivotent maintenant en douceur vers l'angle sous lequel leur image simplifiée les montre, comme les créatures, au lieu de tourner d'un coup quand l'image prend le relais, et chaque figure prend les mêmes quelques blocs pour pivoter, quelle que soit la *Distance de simplification*. (Minecraft 1.21.2 et plus pour les joueurs en ligne.) (#353)
- Une créature lointaine que vous voyez et qui n'est en fait plus là (morte ou partie pendant votre absence) disparaît maintenant dans le nuage de fumée du jeu au lieu de s'effacer d'un coup, selon le réglage *Particules* du jeu ; les Endermen, eux, se téléportent. (#377)

#### Corrections
- Correction des créatures géantes d'autres mods, comme les boss dont le modèle dépasse largement leur hitbox, qui disparaissaient au loin dès que leur centre sortait de l'écran ou qu'une colline cachait leurs pieds : elles s'affichent maintenant dès qu'une partie d'elles est visible. (#373)
- Correction des créatures qui arrivaient au loin et apparaissaient un instant dans les airs avant de sauter à leur place. (#377)
- Autres corrections et améliorations.

#### Compatibilité
- **GeckoLib**: Les créatures des mods qui l'utilisent, comme Naturalist, sont maintenant affichées au loin et en images simplifiées (*Créatures simplifiées*) au lieu de disparaître au-delà de la distance d'affichage (Minecraft 1.21.2 à 1.21.8), et jouent leur animation de marche en se déplaçant au lieu de glisser dans leur pose de repos (Minecraft 1.20.1 à 1.21.4). (#372)
- **Fresh Animations**: Correction des images simplifiées des créatures lointaines qui penchaient, la tête en bas ou dans une pose différente d'un angle à l'autre : elles se tiennent maintenant droites, pareilles sous tous les angles, et gardent leur propre aspect donné par le pack, cornes comprises, au lieu de prendre parfois celui d'une autre créature. (#353)
- **The Graveyard**: Correction des corneilles, corbeaux et pies lointains qui marchaient au sol : ils volent maintenant en battant des ailes. (#372)
- **Useless Reptile**: Correction des dragons lointains figés, ailes et pattes écartées : ils jouent maintenant leurs animations. (Minecraft 1.21.11 et plus.) (#372)

## 0.18.1 — 2026-11-24

### Client

#### Compatibilité
- **Entity Model Features**: Correction des joueurs et créatures dessinés par Living Horizon qui marchaient avec les bras seulement, les jambes immobiles, avec un pack de ressources qui les anime : ils bougent maintenant comme le pack le prévoit, et les joueurs déconnectés assis gardent les jambes pliées. (Minecraft 1.20.1 à 1.21.1.)
- **Entity Model Features et Fresh Animations**: Correction des axolotls, poulpes et poissons lointains couchés sur le flanc à se débattre, comme hors de l'eau : ils nagent maintenant normalement.
- **Epic Fight**: Correction des joueurs déconnectés figés dans une seule pose pendant qu'ils se déplacent : ils marchent, s'assoient, dorment et chevauchent maintenant avec ses animations. (NeoForge, Minecraft 1.21.1, avec Epic Fight 21.)
- **Entity Texture Features et Entity Model Features**: Correction des créatures lointaines qui perdaient les textures du pack, ou prenaient toutes la texture et la pose d'une même autre créature, comme avec Fresh Animations. (Minecraft 1.20.1 à 1.21.8.)
- **Entity Texture Features**: Correction des images simplifiées des créatures lointaines (*Créatures simplifiées*) qui portaient toutes la texture de la première représentée avec un pack de textures de créatures aléatoires : chacune garde maintenant la sienne.

## 0.18.0 — 2026-11-21

Les oiseaux repensés : simplifiés à part, bien plus légers pour vos FPS, et répartis sur tout le paysage lointain.

### Client

#### Ajouts
- Ajout d'*Oiseaux simplifiés* dans *Performance*, activé par défaut, qui dessine les oiseaux en 3D lointains en images simplifiées, comme les créatures. Il fonctionne seul (les oiseaux gardaient leur modèle complet dès que les joueurs, créatures et entités lointains étaient tous désactivés), et les oiseaux posés changent maintenant à la taille qu'ils occupent vraiment à l'écran, au lieu de garder leur modèle complet plus loin que ne l'indique *Taille de simplification*. (#356)

#### Changements
- Les oiseaux coûtent bien moins d'images par seconde : ils ne volent plus que là où vous pouvez les voir (sans Voxy, Distant Horizons ou un autre mod de terrain lointain, aucun n'est gardé au-delà de la distance d'affichage, où le brouillard les cachait de toute façon), leurs images simplifiées sont enregistrées d'une partie à l'autre, si bien que rejoindre un monde ne saccade plus pendant plusieurs secondes, et les oiseaux en 3D comme leurs images demandent moins de travail à dessiner, avec des shaders aussi. (#356)

#### Corrections
- Correction des oiseaux visibles à travers les collines du terrain lointain quand les joueurs, créatures et entités lointains étaient tous désactivés. (Avec Voxy, Distant Horizons ou Lodistance.) (#356)
- Correction des oiseaux qui ne trouvaient l'eau, les arbres, les champs et les côtes qu'autour de vous : ils les trouvent maintenant sur le terrain de Voxy et de Distant Horizons au-delà de votre distance d'affichage, et les nuées et oiseaux marins se répartissent sur tout le paysage. (#355)
- Correction des copies de créatures lointaines qui restaient cachées plusieurs secondes quand vous reveniez près d'elles : la copie se presse maintenant vers la vraie créature, qui prend le relais plus tôt et sans saut, et la copie d'une créature qui n'est plus là disparaît en moins d'une seconde. (#346)
- Correction des créatures qui disparaissaient pour de bon sur les serveurs qui n'envoient les créatures qu'à quelques dizaines de blocs : celles dont vous vous éloignez restent maintenant au loin, et pas seulement quand vous partiez vite. (#346)
- Correction des petites créatures comme les poulets, les chats et les loups qui disparaissaient sur quelques blocs avant que Living Horizon ne prenne le relais, avec une *Distance des entités* inférieure à 100 %. (#346)
- Autres corrections et améliorations.

#### Compatibilité
- **Fresh Animations**: Correction des joueurs déconnectés qui ressemblaient à des robots volants ou s'enfonçaient dans le sol en marchant avec son modèle de joueur ; ils s'assoient maintenant correctement sur les coussins et les tapis. (#348)

## 0.17.0 — 2026-11-20

Un jeu plus fluide avec des milliers de créatures lointaines, fini les à-coups réguliers, et une option pour masquer les créatures sous terre.

### Serveur

#### Compatibilité
- **Minecraft Comes Alive**: Le serveur partage maintenant l'apparence que chaque joueur y a choisie une fois qu'il se déconnecte : les joueurs qui ont le mod voient les joueurs déconnectés tels que Minecraft Comes Alive les affiche, même ceux partis avant leur arrivée. (#341)

### Client

#### Ajouts
- Ajout du journal des modifications en jeu dans toutes les langues dans lesquelles Living Horizon est traduit, et plus seulement en anglais et en français. Il suit la langue du jeu, et s'affiche en anglais pour les autres. (#340)
- Ajout d'une liste `hiddenMobs` dans `config/livinghorizon.json` des créatures jamais affichées au loin, par identifiant (`"minecraft:pig"`) ou pour tout un mod (`"cobblemon:*"`), pour que les modpacks partagent leurs choix en une courte liste ; les créatures passées en *Masqué* dans *Créatures et entités...* y sont ajoutées. (#292)
- Ajout de *Masquer sous terre*, désactivé par défaut, qui ne dessine plus les créatures lointaines des grottes, des mines et des caves, pour alléger le jeu et laisser les *Créatures max* à celles en surface. Une touche, non attribuée par défaut, l'active ou le désactive en jeu ; le Nether et l'End ne sont jamais concernés. (#90)

#### Changements
- Les créatures que Living Horizon mémorise et les joueurs déconnectés sont maintenant enregistrés en arrière-plan, au lieu de faire saccader le jeu une fois par minute ou quand des joueurs se déconnectent.
- Cacher les créatures lointaines derrière le terrain lointain ne travaille maintenant que sur la partie de l'écran où elles se trouvent, pour un peu plus de performances, surtout en haute résolution. (Minecraft 1.21.9 et plus, avec Voxy et des shaders, Distant Horizons ou Lodistance.) (#199)
- Ouvrir un monde ou rejoindre un serveur où Living Horizon mémorise de nombreuses créatures ne fige plus le jeu un instant : elles apparaissent dès qu'elles sont lues. (#335)
- Un wagonnet encore en mouvement quand il sort de votre vue continue maintenant sur ses rails, aussi loin que le jeu le ferait avancer, au lieu de s'arrêter là où vous l'avez vu en dernier ; cela concerne les wagonnets activés dans *Créatures et entités...*. (#120)
- Les monstres des autres mods que les versions antérieures à 0.13 masquaient par défaut sont maintenant affichés au loin comme toutes les autres créatures ; si vous en aviez désactivé vous-même, masquez-les à nouveau dans *Créatures et entités...*. (#292)
- Rejoindre un serveur ne fige plus le jeu un instant quand de nombreuses créatures lointaines ou de nombreux joueurs déconnectés sont à afficher : ils apparaissent au fil des premières secondes.
- Se téléporter, changer de dimension ou voler vite en élytres ne fait plus saccader le jeu pendant que Living Horizon mémorise les nombreuses créatures que vous laissez derrière vous.
- Avec des milliers de créatures lointaines en vue, créatures devinées comprises, Living Horizon passe maintenant environ deux fois moins de temps sur elles à chaque image, et moins pour choisir celles à afficher et les faire bouger ; cela compte surtout avec des valeurs élevées de *Créatures max* ou de *Distance d'affichage des créatures*. (#323)

#### Corrections
- Correction des chauves-souris qui ne s'éloignaient pas quand vous marchiez vers elles, et des oiseaux et chauves-souris en vol qui passaient à portée de main, où vous pouviez vous tenir au milieu d'eux et les traverser en frappant. (#41)
- Correction d'une créature morte hors de votre vue qui revenait au loin pendant quelques secondes. (Solo.) (#323)
- Correction du dragon de l'Ender lointain qui planait tout raide, les ailes immobiles : il bat maintenant des ailes, vole la tête en avant, courbe son cou et sa queue dans les virages et décrit de larges cercles comme le vrai, et garde toujours son modèle complet plutôt qu'une image simplifiée. (#337)
- Correction des créatures lointaines qui disparaissaient pour de bon, ou sur une partie du chemin quand vous reveniez vers elles, après que le joueur qui héberge un monde en LAN avait baissé sa *Distance des entités*. (#283)
- Correction des créatures lointaines qui apparaissaient dans une autre dimension que celle où vous les aviez vues, comme des calmars flottant dans les airs du Nether. (#344)
- Correction des créatures montées dans un bateau ou un wagonnet qui disparaissaient ou partaient seules de leur côté au loin : elles restent maintenant assises à l'intérieur où qu'il aille. (#120)
- Correction d'un joueur déconnecté que vous poussiez au bord d'un précipice et qui restait en l'air au bord au lieu de tomber. (#338)
- Correction des joueurs déconnectés proches de vous qui sautaient de quelques blocs vers l'endroit où ils s'étaient déconnectés quand leur skin ou leur tenue apparaissait : ils continuent depuis là où ils se trouvent, avec leur nouvelle apparence. (#338)
- Correction des autres joueurs en ligne qui gardaient leur modèle complet tant que le jeu les affichait : ils deviennent maintenant des images simplifiées au-delà de la *Distance de simplification* ou en dessous de la *Taille de simplification*, comme les créatures, avec *Joueurs simplifiés* activé, comme c'est le cas par défaut. (#336)
- Autres corrections et améliorations.

#### Compatibilité
- **Ambient Birds**: Correction de ses oiseaux figés dans le ciel au-delà de votre distance d'affichage : ils continuent maintenant de voler, ailes déployées. (#251)
- **Lycanites Mobs**: Correction des créatures lointaines comme le Jouste, le Krake ou le Bobeko qui disparaissaient ou se voyaient à travers les collines de Voxy ou de Distant Horizons : elles apparaissent maintenant en images simplifiées et se cachent correctement derrière les collines. (Forge, Minecraft 1.20.1.) (#255)
- **Mac et cartes graphiques anciennes**: Correction d'un plantage environ une seconde après avoir rejoint un monde ; les créatures lointaines s'y cachent toujours derrière le terrain lointain, et *Ignorer cachés* continue de fonctionner. (#334)
- **Minecraft Comes Alive**: Correction des joueurs déconnectés affichés avec leur simple skin au lieu du modèle de villageois ou de joueur personnalisé qu'ils ont choisi ; pour les joueurs déconnectés avant votre arrivée, le mod doit aussi être sur le serveur. (#341)
- **Valkyrien Skies**: Correction des sièges, véhicules et passagers d'un vaisseau qui flottaient au mauvais endroit au loin, loin de leur vaisseau. (Minecraft 1.20.1.) (#255)

## 0.16.0 — 2026-11-05

Les joueurs déconnectés prennent vie autour de vous, et trois nouveaux mods de terrain lointain sont pris en charge : Lodistance, Far View et Ecstatic.

### Client

#### Ajouts
- Ajout de la possibilité de pousser les joueurs déconnectés hors de votre chemin en avançant dans eux ; eux ne vous repoussent jamais, puisqu'ils n'existent que dans votre jeu.
- Ajout des joueurs déconnectés qui pêchent : près de l'eau, ils peuvent s'arrêter au bord pour pêcher un moment, un seul à la fois sur un même bout de rive.
- Ajout des joueurs déconnectés qui s'abritent de la pluie : certains vont se mettre sous un toit ou un arbre à leur portée et y attendent la fin de l'averse, tandis que les autres continuent comme si de rien n'était.
- Ajout des joueurs déconnectés qui se réunissent près du feu : le soir, ils vont se tenir devant un feu de camp ou un four à leur portée, chacun à sa place.
- Ajout des joueurs déconnectés qui discutent : deux joueurs proches l'un de l'autre peuvent se rejoindre et discuter un moment, face à face, jamais plus de deux à la fois et une seule conversation dans un même coin.
- Ajout des joueurs déconnectés qui vous regardent : ils se tournent vers vous quand vous les regardez de près, et celui qui vous fait face s'accroupit quand vous le faites.

#### Changements
- Les joueurs déconnectés dorment maintenant dans un lit à leur portée, ou restent debout, au lieu de s'allonger par terre la nuit.
- Les images simplifiées des bateaux et véhicules élevés, comme les voiliers de Shippy Ships, sont maintenant plus nettes, et les plus grands, comme le galion, en ont une aussi, au lieu d'être toujours affichés en modèle complet, plus coûteux en performances.
- Les créatures et les joueurs lointains se tournent maintenant peu à peu vers l'angle sous lequel leur image simplifiée les montre à l'approche de la distance où elle les remplace, au lieu de pivoter d'un coup au moment du passage : la transition du modèle 3D à l'image se remarque moins.

#### Corrections
- Correction des joueurs déconnectés qui revenaient à l'endroit où ils s'étaient déconnectés ou restaient parfaitement immobiles quand vous vous éloigniez : ils continuent maintenant de se promener là où ils sont, et là où ils n'ont pas la place de se promener, ils font quelques pas, se retournent ou s'assoient un moment.
- Autres corrections et améliorations.

#### Compatibilité
- **Lodistance**: Ajout de sa prise en charge. Les créatures et joueurs lointains se cachent derrière son terrain lointain comme derrière n'importe quelle colline et se fondent dans son brouillard, et les créatures lointaines marchent sur son sol, comme avec Voxy et Distant Horizons. (Minecraft 26.3, avec OpenGL, sans shaders.)
- **Far View**: Ajout de sa prise en charge. Les créatures lointaines s'affichent et marchent maintenant sur son terrain lointain et se cachent derrière ses collines, au lieu d'être masquées au-delà de la distance d'affichage, et les créatures qu'il dessine en boîtes entre 128 blocs et la distance d'affichage ne sont plus affichées deux fois l'une sur l'autre. (Forge et NeoForge, Minecraft 1.20.1 à 1.21.4.)
- **Ecstatic**: Ajout de sa prise en charge. Les créatures lointaines apparaissent maintenant sur son terrain et marchent sur son sol au lieu de disparaître au-delà de la distance d'affichage, se cachent correctement derrière ses collines, restent visibles devant elles et se fondent dans son brouillard. (NeoForge, Minecraft 1.21.1, solo ; le brouillard sans shaders.)
- **Packs de shaders**: Ajout de l'éclairage des images simplifiées par les packs qui lisent les normal maps, comme Photon avec *Normal Mapping* activé : un côté au soleil et l'autre à l'ombre, comme leurs modèles 3D, au lieu de paraître plates et plus sombres. Ces images prennent deux fois plus de mémoire vidéo ; le nouveau réglage *Éclairage des shaders* permet de le désactiver. (Minecraft 1.21.6 et plus.)
- **NeoForge**: Les versions pour Minecraft 1.21.4 et 1.21.11 sont maintenant publiées en bêta, pour apparaître sur CurseForge et dans les launchers qui masquent les versions alpha.
- **Forge**: Correction de la visée d'un joueur déconnecté qui n'affichait rien : elle affiche maintenant son nom et quand il a été vu pour la dernière fois. (Forge, Minecraft 1.20.1 à 1.20.4.)
- **Bobby**: Correction des créatures lointaines qui disparaissaient juste au-delà de la distance jusqu'où le serveur les envoie, sur le terrain que Bobby conserve, et des joueurs lointains qui s'arrêtaient net en sortant de cette distance.
- **Shippy Ships**: Correction du galion qui disparaissait dès qu'il sortait de la distance d'affichage : il reste maintenant visible au loin là où vous l'avez laissé, comme les autres navires du mod.

## 0.15.0 — 2026-10-31

Les créatures devinées peuplent les terres que personne n'a encore explorées, et les réglages gagnent la saisie des valeurs, un aperçu des distances dans le monde et des limites plus sûres.

### Serveur

#### Ajouts
- Ajout des créatures dans les terres inexplorées : le serveur montre à ses joueurs les créatures que le monde placerait dans les régions que personne n'a encore explorées, jusqu'à 512 blocs autour de chacun par défaut. Elles sont devinées à partir de la seed et peuvent être différentes, ou absentes, une fois sur place ; désactivez-le ou changez sa portée dans les réglages du serveur.
- Ajout du partage de la seed, désactivé par défaut : le serveur peut partager la seed du monde avec les joueurs qui ont le mod, pour que leur jeu devine lui-même les créatures partout, à la longue-vue ou avec *Deviner les créatures*. Connaître la seed révèle tout du monde.

#### Changements
- Le serveur indique maintenant quels joueurs volent avec des élytres, pour qu'ils soient affichés en train de planer à longue distance.

### Client

#### Ajouts
- Voici les créatures devinées ! Les régions que personne n'a encore explorées ne sont plus vides : Living Horizon devine à partir de la seed les créatures que le monde y placerait, jusqu'à la *Distance d'affichage des créatures*. Ce n'est qu'une supposition : elles peuvent être différentes ou absentes une fois sur place. En solo et sur les serveurs avec le mod ; *Créatures devinées* permet de les masquer.
- Ajout des créatures devinées à la longue-vue : elle affiche les créatures devinées des zones inexplorées là où vous visez, quelle que soit la distance. Sur un serveur, celui-ci doit partager sa seed.
- Ajout du bouton *Deviner les créatures*, qui affiche d'un coup les créatures devinées jusqu'à 1024 chunks autour de vous et les conserve pour vos prochaines sessions. Sur un serveur, celui-ci doit partager sa seed.
- Ajout de raccourcis dans les réglages du mod vers Modrinth, CurseForge, Nexus Mods et le site officiel, en plus de Discord.
- Ajout de la saisie des valeurs : les curseurs qui se terminent par *Illimité* (nombres maximum et distances d'affichage) acceptent une valeur tapée au clavier, même au-delà de leur dernier cran, et la page de Sodium l'affiche aussi. Faites un clic droit sur un curseur pour saisir une valeur précise ; les flèches du clavier déplacent chaque curseur cran par cran.
- Ajout d'un aperçu des distances : survoler ou modifier un réglage de distance affiche sa limite directement dans le monde, derrière le menu.

#### Changements
- La *Distance de simplification* peut maintenant être désactivée : les créatures, entités, joueurs et oiseaux ne deviennent alors des images simplifiées que lorsqu'ils paraissent assez petits à l'écran.
- *Créatures max* va maintenant jusqu'à 4000 avant *Illimité*.
- *Illimité* se trouve maintenant tout à droite des curseurs de distance d'affichage, après 4000 blocs, au lieu de tout à gauche : ils se lisent de la plus courte à la plus longue distance.
- Le jeu demande maintenant confirmation avant de régler sur *Illimité* un nombre de créatures, d'entités ou de joueurs déconnectés, ou une distance d'affichage, ce qui peut faire fortement chuter les FPS, voire planter le jeu. Sur la page de Sodium, la question s'affiche au moment d'*Appliquer*.
- Plus aucun réglage n'est illimité par défaut : *Distance d'affichage des joueurs*, *Distance des animations* et *Distance d'affichage des entités* s'arrêtent à 4000 blocs, les préréglages *Élevé* et *Ultra* affichent au plus 1500 et 3000 créatures, *Ultra* jusqu'à 2048 blocs, et les réglages restés sur les anciennes valeurs par défaut passent aux nouvelles.
- Les joueurs lointains qui volent avec des élytres sont maintenant affichés ailes déployées, dans une vraie posture de vol, au lieu de courir debout dans les airs.
- Les images simplifiées des créatures ne sont plus recréées quand un pack de ressources est désactivé puis réactivé, et le chargement des ressources ne fige plus le jeu pendant leur recherche.
- Les très grandes créatures gardent maintenant leur modèle 3D complet tant qu'elles paraissent grandes à l'écran, au lieu de devenir une image simplifiée pixelisée.

#### Corrections
- Correction des créatures lointaines, devinées comprises, masquées sur le terrain lointain comme s'il n'y avait rien sous elles : un moment après l'ouverture d'un monde, parmi des milliers de créatures devinées, ou quand Voxy ou Distant Horizons tardait à répondre.
- Correction d'un joueur déconnecté au milieu de l'eau qui perdait son bateau quand vous vous éloigniez : il le garde de près comme de loin, et la prochaine fois que vous jouez.
- Correction d'un joueur déconnecté en l'air, en vol plané avec des élytres ou en pleine chute, qui y remontait quand vous vous éloigniez : il se repose sur le sol sous lui, et avec Voxy ou Distant Horizons avant même que vous vous approchiez.
- Correction des créatures lointaines au-delà de la *Distance des animations*, ou plus petites que la *Taille min. animée*, qui glissaient d'avant en arrière, les pattes immobiles, en tremblant : elles restent à leur place et reprennent leur marche là où elles s'étaient arrêtées une fois assez proches.
- Autres corrections et améliorations.

#### Compatibilité
- **Distant Horizons**: Correction des créatures lointaines qui ressortaient nettement sur son paysage dans le brouillard : elles reçoivent maintenant le même brouillard que son terrain et s'estompent avec lui. (Sans shaders.)
- **Ice and Fire**: Les dragons, amphithères et hippogriffes ont maintenant des images simplifiées vues d'en dessous et d'au-dessus, comme les phantoms et les avions, pour rester fidèles quand ils vous survolent ou que vous les regardez d'en haut. Correction des dragons lointains représentés par un gros plan de leurs pattes ou d'une aile : ils ont maintenant des images entières à leur vraie taille, des dragons d'âges différents n'en partagent plus une seule, et les serpents de mer gardent leur modèle 3D au lieu d'une image coupée.

## 0.14.0 — 2026-10-29

Les bateaux, véhicules et mannequins ont leurs propres réglages et images simplifiées, et le journal des modifications est maintenant dans le jeu.

### Client

#### Ajouts
- Ajout des véhicules des autres mods, comme les avions d'Immersive Aircraft : ils restent maintenant visibles au-delà de la distance d'affichage là où ils ont été laissés, comme les bateaux. Ceux qu'on monte sans les diriger, comme les wagonnets, sont désactivés par défaut et peuvent être activés dans *Créatures et entités...*.
- Ajout de réglages propres aux bateaux, véhicules et mannequins, séparés de ceux des créatures : affichage, nombre maximum et distance. Leur distance d'affichage est illimitée par défaut.
- Ajout d'une simplification séparée pour les créatures et les entités : *Entités simplifiées* devient deux options, *Créatures simplifiées* et *Entités simplifiées*. Les bateaux, véhicules et mannequins peuvent maintenant devenir eux aussi des images simplifiées au loin, y compris vus d'au-dessus ou d'en dessous ; *Joueurs simplifiés* devient indépendant, et l'écran des images s'appelle désormais *Aperçu des images...*, avec un onglet pour les entités.
- Ajout d'un journal des modifications en jeu : un nouveau bouton dans les réglages du mod, aussi sur la page de Sodium, montre ce qui a changé dans chaque version sans quitter le jeu.

#### Changements
- Rejoindre un serveur sans Living Horizon, ou avec une version trop ancienne ou trop récente, affiche maintenant un message dans le chat indiquant que les joueurs lointains n'y seront pas affichés. Il n'apparaît pas si *Afficher les joueurs* est désactivé.
- L'écran *Créatures et entités...* sépare maintenant les créatures et les autres entités dans deux onglets ; les bateaux et véhicules s'y affichent ou se masquent simplement.
- Afficher ou masquer un type dans *Créatures et entités...* prend maintenant effet aussitôt dans le monde derrière le menu, sans le fermer.
- Les réglages *Créatures et entités lointaines* sont maintenant répartis en trois parties : *Général*, *Créatures* et *Entités*.
- Avec *Joueurs simplifiés*, un joueur lointain en bateau, en wagonnet, en avion ou sur un ghast joyeux est maintenant correctement représenté vu d'en haut et d'en bas, au lieu de toujours apparaître de profil.
- Un joueur qui se déconnecte en plein vol reste maintenant en l'air dans son avion, qui fait du surplace ou tourne en rond selon qu'il était à l'arrêt ou en mouvement.
- L'écran *Aperçu des images* indique maintenant d'où vient chaque image (partagée, reprise d'une session précédente, nouvelle ou non sauvegardée), ainsi que la date et le monde où elle a été créée.
- Les chats, loups et perroquets à qui vous avez ordonné de s'asseoir restent maintenant assis au loin, au lieu de se lever et de partir se promener.

#### Corrections
- Correction d'un plantage à l'ouverture de *Créatures et entités...* depuis l'écran titre. (Minecraft 26.x.)
- Correction des véhicules et créatures lointains de certains mods, comme les avions d'Immersive Aircraft, qui devenaient noirs un instant à votre approche.
- Correction de la monture ou du véhicule d'un joueur lointain, comme un avion moddé, qui apparaissait une deuxième fois à côté de lui.
- Autres corrections et améliorations.

## 0.13.0 — 2026-10-28

Toutes les créatures vivent maintenant à l'horizon par défaut, les phantoms et les ghasts y volent, et le jeu est plus fluide avec les créatures lointaines.

### Client

#### Changements
- Living Horizon calcule maintenant en arrière-plan où les créatures lointaines et les joueurs déconnectés peuvent marcher, sans ralentir le jeu.
- Les phantoms lointains tournent maintenant en rond dans le ciel et les ghasts dérivent lentement, au lieu de rester figés en l'air.
- En images simplifiées, les phantoms et les ghasts sont maintenant aussi représentés vus d'en dessous et d'au-dessus, comme les oiseaux, et plus seulement de profil.
- Le jeu ne perd plus de temps sur chaque créature lointaine à chaque image. (Vulkan sur Minecraft 26.2 et plus, Distant Horizons sur Minecraft 26.3.)
- Les monstres, chauves-souris, poissons et toutes les autres créatures sont maintenant affichés au loin par défaut et s'y promènent comme les animaux ; les Endermen, par exemple, restent visibles à travers l'End. Les créatures que vous aviez masquées le restent.

#### Corrections
- Correction des boutons en bas de *Créatures et entités lointaines* qui se chevauchaient ; *Réinitialiser* retrouve sa place à gauche de *Terminé*. (Minecraft 1.20.1.)
- Autres corrections et améliorations.

#### Compatibilité
- **Voxy et Distant Horizons**: Le jeu attend moins le pilote graphique à chaque image quand des créatures lointaines sont affichées sur leur terrain. Le gain est surtout visible sur les cartes NVIDIA avec l'*Optimisation threadée* activée.
- **Distant Horizons**: Correction du jeu qui se bloquait définitivement quand vous traversiez un portail ou quittiez un monde.

## 0.12.1 — 2026-10-27

### Client

#### Corrections
- Correction de la commande `/livinghorizon benchmark` qui était proposée aux joueurs : elle sert uniquement à tester le mod.
- Autres corrections et améliorations.

## 0.12.0 — 2026-10-23

Les propriétaires de serveur choisissent maintenant ce que Living Horizon partage, et les foules lointaines coûtent bien moins avec la nouvelle *Taille de simplification*.

### Serveur

#### Ajouts
- Ajout des réglages du serveur : choisissez ce que Living Horizon partage (joueurs connectés, joueurs déconnectés et créatures), jusqu'à quelle distance, uniquement entre coéquipiers si vous le souhaitez, et quels joueurs ou quelles dimensions ne sont jamais partagés. Ils se trouvent dans `config/livinghorizon-server.json` et s'appliquent en quelques secondes, sans redémarrage.

#### Corrections
- Correction des joueurs en mode spectateur ou invisibles qui étaient visibles au loin par les autres, ainsi qu'à l'endroit où ils s'étaient déconnectés.

#### Compatibilité
- **Forge**: Correction des joueurs qui ont le mod éjectés d'un serveur Forge qui l'a aussi, avec le message « mismatched mod channel list ». (Forge 1.20.2 et plus.)

### Client

#### Ajouts
- Ajout d'un bouton Discord dans les réglages du mod, aussi sur la page de Sodium, pour rejoindre le Discord de Living Horizon en un clic et poser une question ou signaler un problème.
- Ajout de la version de Living Horizon dans les écrans de réglages et le panneau de debug, pratique à préciser dans un signalement de bug.
- Ajout de la *Taille de simplification* : les créatures, joueurs et oiseaux lointains deviennent des images simplifiées dès qu'ils paraissent plus petits qu'une certaine taille à l'écran (10 pixels par défaut), même avant la *Distance de simplification*. Ce qui est à peine visible coûte ainsi beaucoup moins cher à dessiner.

#### Changements
- *Ignorer cachés* coûte beaucoup moins cher avec de nombreuses créatures et de nombreux joueurs lointains à l'écran, et Living Horizon effectue moins de travail en coulisses.
- Les versions Fabric, Quilt et NeoForge pour Minecraft 1.21 et 1.21.1 sont maintenant publiées en bêta, pour apparaître sur CurseForge et dans les launchers qui masquent les versions alpha.
- Les créatures, joueurs et oiseaux lointains demandent maintenant beaucoup moins de mémoire au jeu à chaque image, ce qui réduit les saccades.
- Les oiseaux situés derrière vous ou trop petits pour être vus ne sont plus dessinés.

#### Corrections
- Correction des créatures lointaines qui flottaient dans le vide, dessinées là où aucun terrain n'était encore visible sous elles, qu'il s'agisse de celui du jeu, de Voxy ou de Distant Horizons.
- Autres corrections et améliorations.

#### Compatibilité
- **Forge**: Correction des mondes solo qui se fermaient dès leur ouverture avec le message « mismatched mod channel list ». (Forge 1.20.2 et plus.)
- **Distant Horizons**: Correction des créatures lointaines qui disparaissaient ou cessaient de marcher sur ses collines et ses montagnes en solo.

## 0.11.0 — 2026-10-22

Un benchmark pour mesurer ce que coûte le mod, et des sauvegardes plus sûres sur le serveur comme sur le client.

### Serveur

#### Changements
- Le serveur passe moins de temps à choisir les skins et montures à envoyer à chaque joueur, et envoie les longues listes de joueurs déconnectés en plusieurs fois, au lieu d'un seul message trop volumineux pour le jeu.
- Sur un serveur qui utilise cette version, les joueurs doivent aussi l'avoir pour voir les joueurs lointains.

#### Corrections
- Correction de `livinghorizon-positions.dat` écrasé quand le serveur ne parvient pas à le lire : il est maintenant conservé sous le nom `livinghorizon-positions.dat.bad` et la console le signale.

### Client

#### Ajouts
- Ajout de la commande `/livinghorizon benchmark` : elle mesure ce que coûte chaque partie du mod dans votre monde et produit un rapport à joindre à un signalement de bug.
- Ajout de `/livinghorizon benchmark world` : elle crée un monde de test toujours identique, peuplé de créatures et de joueurs déconnectés, pour que les mesures se comparent d'une fois sur l'autre. Votre propre monde n'est pas modifié.
- Ajout de *Déconnectés max* : il limite le nombre de joueurs déconnectés affichés en même temps, les plus proches en premier (256 par défaut). Les autres réapparaissent quand vous vous en approchez.

#### Changements
- Quand le mod du serveur est trop ancien ou trop récent par rapport au vôtre, le journal indique maintenant lequel mettre à jour, au lieu d'affirmer que le serveur n'a pas le mod.
- Les joueurs déconnectés coûtent moins cher à afficher au loin, et ceux cachés derrière les collines ne sont plus dessinés.

#### Corrections
- Correction des joueurs déconnectés affichés au-delà de la *Distance d'affichage des joueurs*.
- Correction des mannequins lointains qui devenaient Alex au lieu de garder le skin qu'ils portent de près, celui d'un joueur ou d'un pack de ressources. (Minecraft 1.21.9 et plus.)
- Correction des capes des mannequins lointains qui se dressaient en l'air au lieu de pendre comme de près. (Minecraft 1.21.9 et plus.)
- Correction d'une erreur en modifiant `livinghorizon.json` à la main qui effaçait le fichier : il est maintenant conservé sous le nom `livinghorizon.json.bad` et le journal le signale.
- Correction des fichiers des créatures mémorisées (celles que Living Horizon continue d'afficher au loin) et des joueurs déconnectés abîmés si le jeu se fermait pendant une sauvegarde. Un fichier abîmé est conservé en `.bad` au lieu d'être vidé.
- Correction des saccades en rejoignant un serveur avec beaucoup de joueurs déconnectés.
- Correction d'une image simplifiée sauvegardée et abîmée qui faisait manquer de mémoire au jeu : elle est maintenant simplement recréée.
- Correction des joueurs, connectés ou déconnectés, d'une dimension moddée comme l'Aether affichés dans une autre, comme la Twilight Forest. Sur un serveur, celui-ci doit aussi utiliser cette version.
- Autres corrections et améliorations.

#### Compatibilité
- **Photon et Distant Horizons**: Correction de l'eau qui laissait voir son fond nu et ombré avec *Masquer par le relief* activé dès qu'une créature ou un joueur lointain était en vue. (Minecraft 26.3.)
- **Oculus**: Correction des créatures lointaines qui disparaissaient derrière le terrain de Distant Horizons avec un pack de shaders, de plus en plus avec la distance d'affichage. (Forge.)
- **Entity Culling**: Correction des créatures et joueurs lointains qui secouaient la tête à toute vitesse, avec Entity Culling seul ou avec Chloride.
- **Voxy**: Correction des créatures lointaines sur son terrain qui pâlissaient jusqu'à la couleur du brouillard au-delà d'une certaine distance ; elles reçoivent maintenant le même brouillard que le paysage autour d'elles. (Sans shaders.)

## 0.10.0 — 2026-10-20

Voici Living Horizon sur les serveurs : chaque joueur, chaque créature et chaque joueur déconnecté partagés à n'importe quelle distance.

### Serveur

#### Ajouts
- Voici Living Horizon sur les serveurs ! Placez le jar dans le dossier `mods` du serveur (Fabric, Quilt, NeoForge ou Forge, avec la Fabric API sur Fabric et Quilt). Aucune configuration n'est nécessaire, et il remplace le data pack.
- Ajout du partage des joueurs en temps réel : le serveur envoie la position de chaque joueur cinq fois par seconde aux joueurs qui ont le mod, avec son skin, son armure, ses objets en main et sa monture.
- Ajout du partage des créatures : le serveur envoie les créatures situées jusqu'à 2048 blocs autour de chaque joueur, même celles qu'il n'a jamais croisées (animaux, villageois, golems, allays et bateaux), avec leur selle, harnais, armure ou coffre.
- Ajout du partage des joueurs déconnectés : le serveur retient où chaque joueur s'est déconnecté, son apparence, sa monture et l'heure de son départ, et les transmet à tous, y compris aux joueurs qui arrivent plus tard.
- Ajout des joueurs d'avant l'installation : au premier démarrage, le serveur retrouve les joueurs que le monde connaissait déjà et les affiche comme joueurs déconnectés là où ils sont partis, avec leur équipement.
- Ajout de la sauvegarde avec le monde : tout est enregistré dans `livinghorizon-positions.dat`, dans le dossier du monde. Une créature est oubliée lorsque son chunk se charge et qu'elle n'y est plus.
- Ajout des mondes en LAN : un monde ouvert en LAN partage tout depuis le jeu de l'hôte, sans rien installer de plus.
- Les joueurs sans le mod peuvent toujours se connecter ; le serveur ne leur envoie simplement rien.
- Gardez le mod à jour sur le serveur comme dans le jeu des joueurs : un jeu qui ne comprend pas les messages du serveur les ignore.
- Confidentialité : le serveur partage la position de chaque joueur avec tous les joueurs qui ont le mod, quelle que soit la distance. Pensez à prévenir vos joueurs.
- Le data pack n'est plus utilisé : retirez-le du dossier `datapacks` du monde. Les coordonnées ne passent plus par le tableau des scores et n'apparaissent donc plus dans les scores ni dans la barre latérale.

#### Corrections
- Correction des joueurs encore présents sur un serveur ou dans un monde en LAN qui disparaissaient à sa fermeture : ils restent maintenant là où ils étaient, en tant que joueurs déconnectés.

### Client

#### Ajouts
- Ajout de tous les joueurs à n'importe quelle distance : sur un serveur avec le mod, vous voyez maintenant tous les autres joueurs, où qu'ils soient, avec leur skin, leur armure, leurs objets en main et leur monture.
- Ajout des créatures jamais croisées : sur un serveur avec le mod, les créatures lointaines apparaissent tout de suite, même celles dont vous ne vous êtes jamais approché, avec leur selle, harnais, armure ou coffre.
- Ajout des joueurs déconnectés dès votre arrivée : vous les voyez là où ils sont partis, avec leur apparence et leur monture, même s'ils sont partis avant votre arrivée.
- Ajout des joueurs déconnectés en solo : ceux de votre monde apparaissent dès son ouverture, y compris ceux d'avant l'installation du mod.
- Les créatures lointaines et les joueurs déconnectés apparaissent maintenant dès que vous rejoignez, et non quelques secondes plus tard.
- Vous pouvez toujours rejoindre les serveurs sans le mod : seules les créatures que vous avez déjà croisées y sont affichées, sans joueurs lointains, et le journal le signale une fois.

#### Changements
- Les joueurs lointains sont maintenant placés uniquement d'après les positions partagées par le serveur. L'estimation par la barre de localisation disparaît, ainsi que le réglage *Délai joueur perdu*.

#### Corrections
- Correction d'un joueur lointain sur un ghast joyeux qui avait un second ghast à côté de lui, et de celui qui le chevauchait déjà à votre arrivée et flottait dans le vide.
- Correction d'un ghast joyeux qui réapparaissait là où il avait été monté pour la première fois et revenait en volant une fois que son cavalier lointain en descendait : il reste maintenant là où il a été laissé.
- Correction d'un joueur lointain qui changeait de skin et gardait l'ancien au loin.
- Correction d'un joueur qui se déconnectait dans un bateau et était assis de travers au lieu de regarder dans le sens du bateau.
- Correction d'un joueur lointain à cheval qui s'enfonçait dans le cheval ou s'asseyait sur sa croupe, en modèle complet comme en image simplifiée.
- Correction d'un joueur qui se déconnectait à cheval et laissait une copie du cheval à côté de celui sur lequel il est assis.
- Autres corrections et améliorations.

#### Compatibilité
- **Mod Menu**: Correction des boutons Website et Issues de la page du mod qui étaient grisés. (Fabric.)

## 0.9.0 — 2026-10-19

### Corrections
- Correction des joueurs déconnectés en train de nager qui restaient debout dans l'eau : ils attendent maintenant sur le rivage le plus proche, ou rament dans un bateau si celui-ci est à plus de 10 blocs.
- Correction de l'eau qui devenait transparente autour des joueurs déconnectés qui rament avec un pack de shaders comme Photon, et disparaissait en un grand carré autour des bateaux lointains.
- Correction des joueurs déconnectés qui rament au loin et apparaissaient debout sans leur bateau pendant que leur image simplifiée était créée.
- Autres corrections et améliorations.

## 0.8.0 — 2026-10-18

Les joueurs déconnectés montent leurs montures, les joueurs lointains ont leur propre réglage, et Living Horizon parle maintenant 12 langues de plus.

### Ajouts
- Ajout de *Joueurs simplifiés*, un réglage pour garder les joueurs lointains en modèles 3D complets tandis que les créatures lointaines deviennent toujours des images simplifiées.
- Ajout de 12 langues : allemand, espagnol, italien, portugais du Brésil, polonais, turc, russe, ukrainien, chinois simplifié et traditionnel, japonais et coréen.
- Ajout des montures pour les joueurs déconnectés : un joueur parti à cheval, en bateau ou sur un ghast joyeux continue de le monter autour de l'endroit où il s'est déconnecté.
- Ajout du contrôle de la mémoire vidéo : l'écran *Entités simplifiées...* indique la mémoire vidéo utilisée par les images des créatures et des joueurs, et deux nouveaux réglages fixent une limite pour chacun.

### Changements
- Chaque réglage a maintenant un nom et une description plus clairs, dans le style des options de Minecraft, et les curseurs de distance occupent toute la largeur de l'écran.
- Les joueurs déconnectés font maintenant une petite ronde autour de l'endroit où ils sont partis et, au loin, deviennent des images simplifiées comme les joueurs connectés, qu'ils soient debout, assis, allongés ou dans un lit.
- Au loin, un joueur sur un cheval, dans un bateau, un wagonnet ou toute autre monture forme maintenant une seule image simplifiée avec elle, bien plus légère que deux modèles complets.
- Au-delà d'une centaine de joueurs lointains, les suivants deviennent eux aussi des images simplifiées au lieu de rester en modèles complets.

### Corrections
- Correction des créatures lointaines qui traversaient les collines, y compris celles de Voxy et de Distant Horizons, après un changement de taille de la fenêtre du jeu.
- Autres corrections et améliorations.

### Compatibilité
- **Sodium**: Ajout des réglages de Living Horizon aux *Paramètres vidéo* de Sodium, sur leurs propres pages. (Sodium 0.8 et plus.)
- **Distant Horizons**: Correction des joueurs lointains, joueurs déconnectés et slimes qui disparaissaient sous son terrain. (Minecraft 26.1 et plus.)
- **Distant Horizons**: Correction de son terrain qui mordait sur les créatures et les joueurs placés devant lui. (Minecraft 26.1 et plus.)
- **Distant Horizons**: Correction des créatures lointaines qui clignotaient et de son terrain qui vacillait devant elles à chaque pas avec le balancement de la vue activé. (Minecraft 26.1 et plus.)

## 0.7.0 — 2026-10-17

Les joueurs déconnectés prennent vie autour de l'endroit où ils sont partis, et les oiseaux deviennent de petits modèles 3D.

### Ajouts
- Voici les joueurs déconnectés vivants ! Ils se promènent, s'assoient, regardent les coffres et les blocs de métier, vont se coucher la nuit et lèvent leur bouclier quand on les frappe ou que des monstres approchent ; ils restent toujours au sol, tombent si vous cassez le bloc sous eux et remontent si vous les enterrez.
- Ajout d'une mention *(hors ligne)* après le pseudo des joueurs déconnectés, et en viser un de près indique quand il a été vu pour la dernière fois. Leurs pseudos, ou les joueurs déconnectés eux-mêmes, peuvent être masqués dans les réglages.
- Ajout des oiseaux en 3D : de petits modèles comme les créatures de Minecraft, qui battent des ailes, se tiennent sur leurs pattes une fois posés et deviennent des images simplifiées au loin. Le réglage *Style des oiseaux* permet de retrouver les anciens oiseaux en 2D.
- Hmm… J'ai cru voir quelque chose dans le ciel. 😉

### Changements
- Les slimes, cubes de magma et lapins lointains se déplacent maintenant par bonds au lieu de glisser ; les slimes s'écrasent en retombant, et les poules battent des ailes en descendant d'un bloc.
- Les canards s'envolent maintenant ensemble à votre approche et se posent plus loin sur l'eau, au lieu de partir pour de bon.

### Corrections
- Correction des créatures lointaines vues à la longue-vue qui se figeaient : elles comptent maintenant à leur taille zoomée pour la *Taille min. animée* et continuent de marcher quand elles paraissent grandes.
- Correction des créatures lointaines qui tournaient sur place à l'ouverture d'un monde, au lieu de marcher et de brouter dès le début.
- Correction des mésanges, rouges-gorges et canards qui faisaient des va-et-vient, flottaient dans les airs, se tenaient dans les feuilles ou nageaient sur la terre ferme. Les canards nagent maintenant sur leur mare au lieu d'apparaître juste à côté de vous pour s'envoler aussitôt, et les rouges-gorges et mésanges sautillent davantage et s'envolent moins.
- Autres corrections et améliorations.

### Compatibilité
- **Forge, NeoForge et Quilt**: Correction de la mauvaise licence affichée pour Living Horizon dans la liste des mods.

## 0.6.0 — 2026-10-15

Les images simplifiées des créatures lointaines sont maintenant conservées d'une session à l'autre, et Living Horizon a une nouvelle icône.

### Ajouts
- Ajout de l'enregistrement sur le disque des images simplifiées des créatures lointaines, réutilisées d'une session à l'autre ; elles ne sont recréées qu'après un changement de packs de ressources, de mods ou de version du jeu.

### Changements
- Living Horizon a une nouvelle icône en pixel art : Steve au premier plan, entouré de créatures, de villageois, de joueurs et d'oiseaux jusqu'aux montagnes.
- En solo, les créatures lointaines se téléportent ou foncent beaucoup moins souvent vers un autre endroit quand vous revenez : elles suivent les vraies créatures tant que le jeu les fait bouger, et disparaissent quand celles-ci meurent.

### Corrections
- Correction de deux créatures du même nom, comme des villageois aux tenues différentes, qui clignotaient en échangeant leur place dans l'écran *Entités simplifiées*.
- Correction des fins traits sombres et points noirs en haut ou en bas des images simplifiées des créatures lointaines, et des créatures longues comme les chevaux et les renifleurs coupées au museau ou à la queue.
- Correction du jeu qui ralentissait avec les images simplifiées : les mêmes créatures ne sont plus redessinées en boucle, et celles qui se ressemblent partagent une seule image.
- Autres corrections et améliorations.

### Compatibilité
- **GeckoLib**: Correction d'un monde qui plantait quelques secondes après son chargement une fois qu'une créature d'un mod GeckoLib avait été vue au loin. Ces créatures ne sont pas encore affichées au loin. (Minecraft 1.21.2 à 1.21.8.)

## 0.5.0 — 2026-10-13

Les images simplifiées des créatures et joueurs très lointains arrivent sur Minecraft 1.20.1 à 1.21.8.

### Ajouts
- Ajout d'*Entités simplifiées* sur ces versions aussi : les créatures et joueurs très lointains peuvent être affichés en images simplifiées, ce qui allège beaucoup le travail de votre ordinateur. (Minecraft 1.20.1 à 1.21.8.)

### Corrections
- Correction d'un plantage à l'ouverture de l'écran *Entités simplifiées*. (Minecraft 1.21.8 et antérieures.)
- Correction des créatures déjà autour de vous quand vous rejoigniez un monde qui manquaient à l'horizon, où seules celles rencontrées ensuite apparaissaient.
- Autres corrections et améliorations.

### Compatibilité
- **Forge**: Correction d'un plantage au démarrage avec le mod installé. (Minecraft 1.20.1 à 1.20.4.)

## 0.4.2 — 2026-10-12

### Corrections
- Correction d'une créature qui sortait de votre distance d'affichage et disparaissait un instant ou se tournait dans une autre direction.
- Autres corrections et améliorations.

### Compatibilité
- **Voxy et Distant Horizons**: Correction des vêtements d'un villageois, d'un objet tenu en main ou de l'enveloppe d'un slime qui traversaient leurs collines alors que le reste de la créature était caché. (Minecraft 1.21.9 et plus, avec Distant Horizons, ou avec Voxy et des shaders.)

## 0.4.1 — 2026-10-11

### Compatibilité
- **Packs de shaders**: Correction des créatures lointaines en images simplifiées trop sombres avec les packs de shaders d'Iris comme Photon ou Complementary ; elles sont maintenant éclairées par le soleil comme les modèles complets.
- **Photon avec Voxy**: Correction des créatures lointaines qui portaient l'ombre du terrain situé derrière elles ; l'eau de Voxy s'affiche de nouveau normalement.
- **Voxy et Distant Horizons**: Correction des créatures lointaines qui traversaient leurs collines. (Minecraft 26.1 ; Minecraft 26.2 et plus avec des shaders, anciennes versions d'Iris comprises ; Minecraft 26.3 avec Iris installé.)
- **Voxy**: Correction de la prise en charge de Voxy 0.2.18 : les créatures lointaines se tiennent de nouveau sur son terrain et ne traversent plus ses collines.
- **Distant Horizons**: Correction des créatures lointaines cachées par des collines qui ne se trouvent pas devant elles. (Avec l'upscaling TAAU de Photon.)

## 0.4.0 — 2026-10-10

Des préréglages de qualité, des réglages d'animation et un premier scan automatique rendent l'horizon plus simple à configurer et vivant dès le départ.

### Ajouts
- Ajout d'un premier scan automatique : la première fois que vous entrez dans un monde solo, Living Horizon recherche aussitôt les créatures dans un rayon de 32 chunks, pour que l'horizon soit vivant dès le départ. Le rayon du scan se règle maintenant en chunks, comme la distance d'affichage.
- Ajout de deux curseurs d'animation qui arrêtent d'animer les créatures lointaines trop petites à l'écran ou trop éloignées, pour gagner en performances.
- Ajout de préréglages de qualité : Bas, Normal, Élevé et Ultra règlent en un clic combien de créatures lointaines et d'oiseaux vous voyez, et jusqu'où. Élevé et Ultra sont destinés aux ordinateurs puissants.

### Corrections
- Correction des créatures lointaines qui devenaient noires un instant sans shaders, surtout en vol.
- Autres corrections et améliorations.

## 0.3.2 — 2026-10-09

### Compatibilité
- **Voxy et Photon**: Correction des créatures lointaines cachées par les mauvaises collines avec l'upscaling TAAU de Photon.

## 0.3.1 — 2026-10-08

### Compatibilité
- **Voxy et Distant Horizons**: Correction des créatures lointaines qui traversaient leurs collines au lieu de se cacher derrière, comme sur les versions récentes. (Minecraft 1.20 à 1.21.4.)
- **Distant Horizons**: Ajout de la prise en charge de Distant Horizons 2.3 et plus, et plus seulement de la dernière version.

## 0.3.0 — 2026-10-07

Les créatures lointaines se cachent maintenant derrière les collines avec le moteur de rendu Vulkan du jeu aussi.

### Ajouts
- Ajout de la prise en charge de Vulkan : avec le moteur de rendu Vulkan du jeu, les créatures lointaines se cachent aussi derrière les collines, y compris le terrain de Distant Horizons.

### Compatibilité
- **Distant Horizons**: Correction des créatures lointaines qui disparaissaient dans son terrain sans shaders.
- **Distant Horizons**: Correction des traînées qui apparaissaient là où s'arrête la distance d'affichage normale.

## 0.2.0 — 2026-10-07

La première version de Living Horizon : les créatures, les joueurs et les oiseaux continuent de vivre à l'horizon au-delà de votre distance d'affichage.

### Ajouts
- Voici les créatures lointaines ! Les animaux, villageois et golems restent vivants à l'horizon au-delà de votre distance d'affichage : ils broutent et se promènent.
- Ajout des joueurs lointains : les autres joueurs continuent de marcher au loin, avec leur skin, leur armure et leur monture, et les joueurs qui se déconnectent restent endormis là où ils sont partis.
- Ajout des oiseaux : des nuées, des oies en V, des goélands sur la côte et des chauves-souris la nuit animent le ciel.
- Ajout du masquage des créatures lointaines derrière les collines : elles ne sont pas dessinées, ce qui garde le jeu fluide.
- Ajout d'images simplifiées des créatures et joueurs très lointains, bien plus légères à dessiner quand ils sont nombreux. Désactivées par défaut.
- Ajout d'un scan des alentours : en solo, il lit les créatures des chunks autour de vous pour les faire apparaître tout de suite à l'horizon, sans avoir à les croiser d'abord.
- Ajout d'un écran de réglages : un bouton *Living Horizon...* dans le menu Options ouvre les réglages du mod, avec le monde toujours visible derrière, et un bouton permet de revenir aux valeurs par défaut.
- Ajout d'un logo pour Living Horizon dans la liste des mods et dans celle des data packs.

### Compatibilité
- **Distant Horizons**: Ajout de sa prise en charge, ainsi que de celle de Voxy.
- **Quilt, NeoForge et Forge**: Ajout de leur prise en charge, de Minecraft 1.20 à 26.3.
