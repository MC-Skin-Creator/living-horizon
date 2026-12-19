# Living Horizon — Journal des modifications

## Prochaine version

## 0.21.1 — 2026-12-18

### Client

#### Corrections
- **Créatures cachées de nouveau ignorées avec Distant Horizons** — Avec *Ignorer cachés*, les créatures lointaines situées derrière les collines de Distant Horizons sont de nouveau ignorées, au lieu d'être toutes dessinées inutilement alors que vous ne pouviez pas les voir. Vous retrouvez ainsi les images par seconde qu'elles coûtaient. (Minecraft 26.3 avec OpenGL, sans shaders.)
- **Eau stable avec Distant Horizons** — L'eau en bordure de la distance d'affichage est maintenant identique avec ou sans Living Horizon, au lieu de scintiller contre l'eau de Distant Horizons. (Minecraft 26.3, sans Iris.)
- **Créatures cachées toujours ignorées en mouvement** — Avec *Ignorer cachés*, les créatures lointaines situées derrière les collines et les constructions restent maintenant ignorées lorsque vous tournez vite la caméra ou vous déplacez, au lieu d'être redessinées un instant alors que vous ne pouviez pas les voir. Cela évite des baisses inutiles d'images par seconde.

## 0.21.0 — 2026-12-16

### Client

#### Corrections
- **Plus de créatures au loin figées à côté des vraies** — Une fois que Living Horizon avait mémorisé beaucoup de créatures (un monde exploré depuis un moment, ou un serveur qui en partage beaucoup), certaines copies pouvaient rester figées sur place pour toujours, en jouant leur animation, même juste à côté de la vraie créature. Elles disparaissent maintenant comme prévu.
- **Les créatures devinées ne s'empilent plus au même endroit** — Les créatures devinées des terres inexplorées ne se tiennent plus à deux ou trois exactement au même endroit, ce qui ressemblait à une seule créature affichée plusieurs fois, chacune avec sa propre animation. Elles se tiennent maintenant côte à côte, comme les vraies une fois qu'elles se sont écartées. Elles ne se tiennent plus non plus juste sur la vraie créature dans les terres explorées depuis, par exemple après un passage dans une autre dimension.
- **Plus de créatures au loin affichées en double** — Une créature qu'un autre mod remplaçait ou retirait du monde à son apparition pouvait rester affichée au loin pour toujours, à côté de la vraie, même après *Tout oublier*. Elle disparaît maintenant aussitôt.

## 0.20.1 — 2026-12-15

### Client

#### Corrections
- **Plantage avec les joueurs assis corrigé** — Le jeu ne plante plus lorsqu'un joueur assis ou sur une monture apparaît au loin avec certains autres mods, comme Hybrid Aquatic. (Minecraft 1.20.1 à 1.21.1.)

## 0.20.0 — 2026-12-06

### Client

#### Nouveautés
- **Des Endermen sur les îles lointaines de l'End** — Avec *Créatures devinées* activé, les îles lointaines de l'End ont maintenant des Endermen, au lieu de rester vides. Les Endermen de l'End apparaissent et disparaissent avec les joueurs : Living Horizon en place donc quelques-uns au hasard sur chaque île, une supposition et non leur position réelle.
- **Masquer toutes les créatures aquatiques d'un coup** — Un nouveau bouton *Filtre* dans *Créatures et entités lointaines* ne liste que les créatures d'une catégorie : hostiles, amicales, aquatiques ou autres. *Tout masquer* les masque alors toutes en un clic, poissons et calmars des autres mods compris.
- **Mode octaédrique pour les images simplifiées** — Un nouvel interrupteur *Mode octaédrique*, activé par défaut, prend les créatures et entités lointaines en photo tout autour et par-dessus, puis fond ces images en douceur quand vous tournez autour, éclairées comme leur modèle. Les images simplifiées ne sautent plus d'un angle à l'autre et restent justes vues d'une colline ou d'une tour. *Réglages octaédriques...* règle le nombre de photos et active ou non le mélange, la parallaxe, les normal maps et la découpe en bandes. Avec un pack de shaders, l'image la plus proche est affichée et éclairée par le pack. Ce mode est expérimental et demande plus de mémoire vidéo.
- **Joueurs lointains dans toutes les postures** — Un nouvel interrupteur *Postures des joueurs*, activé par défaut, prépare les images simplifiées des joueurs lointains accroupis, en train de nager, assis et allongés en plus de debout : un joueur au loin qui s'accroupit ou nage garde la bonne forme au lieu de devenir une image debout. Désactivez-le pour économiser la mémoire vidéo. (Minecraft 1.21.2 et plus récent.)

#### Améliorations
- **Préparation des images simplifiées plus douce** — La toute première fois que les images simplifiées des créatures lointaines sont préparées, un message dans le chat prévient que le jeu peut saccader quelques secondes. Leur préparation est aussi étalée sur plus d'images, pour des saccades plus courtes.
- **Moins d'à-coups avec de grandes foules de créatures lointaines** — Le choix des créatures lointaines à dessiner se fait maintenant à côté du jeu, au lieu de le bloquer quelques millisecondes chaque seconde.
- **Plus léger pour les FPS avec des milliers de créatures lointaines** — Chaque créature lointaine coûte moins à préparer à chaque image, et la vérification qui cache les créatures derrière les collines demande moins à la carte graphique : les grandes foules à l'horizon pèsent moins sur vos FPS.
- **Préparation des images simplifiées plus rapide** — Les images simplifiées des créatures et des joueurs sont maintenant préparées plus vite, surtout les classiques : les créatures lointaines s'affichent correctement plus tôt quand vous rejoignez un monde, changez de pack ou croisez de nouvelles créatures, avec des saccades plus courtes. Celles qui sont en vue et les plus proches sont préparées en premier. (Minecraft 1.21.11 et plus récent.)
- **Images simplifiées prêtes plus tôt, avec moins de ralentissements** — Pendant qu'on prépare l'image simplifiée d'une créature, elle n'est plus dessinée en modèle complet en attendant, ce qui faisait ramer le jeu quand beaucoup attendaient. Elle apparaît dès que son image est prête. Les images simplifiées sont aussi préparées d'un coup, le plus vite possible, et s'affichent bien plus tôt ; le jeu peut marquer un court arrêt pendant ce temps.
- **Joueurs déconnectés moins coûteux** — Les joueurs déconnectés qui vivent leur vie autour de vous prennent environ deux fois moins de temps au jeu qu'avant, pour des images par seconde plus stables là où beaucoup d'entre eux se reposent.
- **Préparer les images simplifiées ne ralentit plus le jeu** — L'essentiel de la préparation des images simplifiées se fait maintenant à côté du jeu plutôt que dans ses images, si bien que beaucoup de créatures peuvent avoir leur image en même temps sans que les FPS chutent.
- **Préréglages avec le mode octaédrique** — Chaque préréglage active maintenant le *Mode octaédrique* et simplifie les créatures à partir de 24 blocs (Patate) jusqu'à 64 blocs (Ultra). Au-delà de la *Distance de simplification*, les créatures et entités (bateaux, véhicules) que le jeu dessine lui-même près de vous passent elles aussi en images simplifiées, au lieu de rester des modèles complets. Des réglages sur un préréglage passent à ses nouvelles valeurs ; un réglage personnalisé garde les siennes.
- **Suivez et arrêtez une devinette ou un scan** — *Deviner les créatures* et *Scanner les créatures* ouvrent maintenant leur propre écran au lieu de fermer le menu : une clôture verte dans le monde montre les chunks déjà faits et avance jusqu'à la clôture orange du rayon, et *Arrêter* l'interrompt à tout moment. *Démarrer* est grisé lorsque tous les chunks du rayon sont déjà devinés, et une nouvelle devinette passe les chunks devinés auparavant.
- **Aperçu plus clair des images simplifiées** — *Aperçu des images* devient *Images simplifiées* : chaque créature et entité tourne sur elle-même dans sa propre carte, indique si ses images sont octaédriques ou classiques, et un clic montre toutes les photos prises pour elle, pour repérer celle qui serait fausse.
- **Modèles complets à la longue-vue** — Vues à la longue-vue, les créatures et entités lointaines gardent leur modèle complet tant qu'elles paraissent grandes à l'écran, au lieu de devenir des images simplifiées à cause de leur distance. Seules celles qui restent toutes petites sont encore simplifiées.
- **Fumée de disparition désormais facultative** — Les créatures lointaines qui ne sont plus là cessent maintenant simplement d'être affichées, sans bouffée de fumée. Activez *Fumée de disparition* dans les réglages *Avancés* des créatures pour la retrouver.

#### Corrections
- **Les oiseaux se posent correctement sur les dalles** — Les oiseaux qui se posent sur des dalles et des escaliers se tiennent maintenant sur leur surface, au lieu de flotter un demi-bloc au-dessus comme s'il s'agissait de blocs entiers.
- **Créatures lointaines affichées sur le terrain lointain de Distant Horizons** — Avec *Sur terrain seulement*, les créatures éloignées sur le terrain de Distant Horizons ne sont plus cachées comme si elles se trouvaient au-dessus du vide là où il conserve ces terres avec moins de détails.
- **Living Horizon fonctionne de nouveau sur Forge** — Le jeu ne s'arrête plus sur un avertissement à propos de Living Horizon au démarrage, les menus du mod affichent leurs textes au lieu de clés brutes et, à partir de Minecraft 1.21.6, le mod affiche de nouveau les créatures et joueurs lointains au lieu de ne rien faire. (Forge, Minecraft 1.20.4 et ultérieures.)
- **Les créatures devinées apparaissent aussitôt** — Les créatures devinées s'affichent maintenant dès que vous les regardez, à la longue-vue aussi, au lieu de rester longtemps invisibles pendant que vous explorez de nouvelles terres avec Voxy ou Distant Horizons. Là où Voxy ou Distant Horizons a déjà affiché du terrain, les créatures apparaissent maintenant tout de suite, y compris lors des sessions suivantes.
- **Fréquence d'images plus fluide avec beaucoup de créatures lointaines sur les cartes graphiques récentes** — *Ignorer cachés* ne passe plus à une méthode bien plus lente pour repérer les créatures cachées par le terrain quand le jeu tourne avec une version d'OpenGL plus ancienne que celle de la carte, comme les cartes NVIDIA avec Minecraft 26.3. Avec des centaines de créatures lointaines, cela pouvait coûter beaucoup d'images par seconde.
- **Images simplifiées préparées pour toutes les créatures proches** — Les créatures que le jeu dessine lui-même autour de vous ont maintenant leurs images simplifiées préparées même quand vous regardez ailleurs, au lieu de seulement celles à l'écran : en vous retournant, elles ne sont plus en attente.
- **Les grandes créatures suivent vos réglages de simplification** — Les géants, les chevaux et les autres grandes créatures passent maintenant en image simplifiée au-delà de la *Distance de simplification* comme les autres, au lieu de redevenir des modèles complets de près ou avec une *Taille minimale* augmentée.
- **Les créatures en laisse restent visibles au loin** — Les lamas de marchand et les autres créatures tenues en laisse s'affichent maintenant correctement au loin, au lieu de disparaître au-delà de la distance d'affichage lorsque votre jeu ne sait plus qui tient leur laisse. (Minecraft 1.21.5 et plus.)
- **Les boutons des créatures changent dans le bon ordre** — Dans *Créatures et entités lointaines*, cliquer sur une créature réglée sur *Immobile* la masque désormais, au lieu de la remettre sur *En balade*. (Minecraft 1.21.10 et antérieures.)
- **Onglets de la liste des créatures affichés en entier** — Les onglets *Créatures* et *Entités* de *Créatures et entités lointaines* s'affichent désormais comme des boutons, au lieu de leur seul texte. (Minecraft 1.20.1.)
- **Bouton Living Horizon toujours à sa place** — Le bouton *Living Horizon...* de l'écran *Options* du jeu se place maintenant sous *Données de télémétrie...*, ou au-dessus des menus lorsque l'écran est trop petit, et ne chevauche plus *Terminé* lorsque vous revenez de l'un des menus de cet écran. (Forge et NeoForge.)

## 0.19.0 — 2026-11-28

### Serveur

#### Nouveautés
- **Joueurs déconnectés dans la liste des joueurs, à votre choix** — Les joueurs qui ont le mod voient qui s'est déconnecté dans leur liste des joueurs (Tab). Les propriétaires de serveur peuvent la réserver aux joueurs en ligne avec `offlineInTabList` dans `config/livinghorizon-server.json`. Les joueurs qui ont une version plus ancienne du mod les affichent toujours.

### Client

#### Nouveautés
- **Les images simplifiées restent en mouvement** — Les créatures, joueurs et entités lointains dessinés en images simplifiées continuent maintenant de bouger : ils marchent, chevauchent avec les pattes de leur monture en mouvement et rament dans leur bateau, au lieu de glisser figés dans une seule pose. Cela utilise plus de mémoire vidéo : chacun de ceux qui bougent en prend trois fois plus pour ses images. *Distance des images animées* règle jusqu'où ils bougent, *Images animées* permet de le désactiver, et *Aperçu des images...* montre lesquels sont animés.
- **Joueurs déconnectés dans la liste des joueurs** — Les joueurs déconnectés apparaissent maintenant dans la liste des joueurs (Tab), après ceux en ligne, avec leur tête et leur pseudo grisé, les derniers partis en premier : vous voyez d'un coup d'œil qui joue sur le serveur. Désactivez-le avec *Déconnectés dans Tab*. Même seul dans un monde, la liste s'ouvre maintenant quand elle a des joueurs déconnectés à montrer.
- **Préréglage Patate** — Un nouveau préréglage *Patate* met tout au plus bas pour les ordinateurs les plus modestes. Presque toutes les créatures lointaines sont alors dessinées en images simplifiées, qui marchent toujours, plutôt qu'en modèles complets.

#### Améliorations
- **Écrans de paramètres allégés** — Les paramètres qu'on change rarement se trouvent maintenant derrière un bouton *Avancé...* dans chaque section, sur l'écran du mod et sur sa page dans les paramètres vidéo de Sodium. Les *Paramètres de débogage* ne gardent que les outils pour voir ce que fait le mod. Aucun paramètre ne change de valeur.
- **Toutes les versions plus faciles à trouver** — Toutes les versions de Minecraft et tous les chargeurs sont maintenant publiés en bêta. Ils apparaissent ainsi sur CurseForge et dans les launchers qui masquent les versions alpha.
- **Créatures des mods GeckoLib au loin** — Les créatures des mods qui utilisent GeckoLib, comme Naturalist, sont maintenant affichées au loin et en images simplifiées (*Créatures simplifiées*), au lieu de disparaître au-delà de la distance d'affichage. (Minecraft 1.21.2 à 1.21.8.)
- **Mention hors ligne au choix** — Le (hors ligne) après le pseudo au-dessus des joueurs déconnectés peut maintenant être masqué avec *Mention hors ligne*, pour ne laisser que leur pseudo.
- **Passage plus doux aux images simplifiées** — Les joueurs en ligne au loin pivotent maintenant en douceur vers l'angle sous lequel leur image simplifiée les montre, comme les créatures, au lieu de tourner d'un coup quand l'image prend le relais. Chaque figure prend désormais les mêmes quelques blocs pour pivoter, quelle que soit la *Distance de simplification*. (Minecraft 1.21.2 et plus pour les joueurs en ligne.)
- **Les créatures lointaines disparaissent dans un nuage de fumée** — Quand une créature lointaine que vous voyez n'est en fait plus là (morte ou partie pendant votre absence), elle disparaît maintenant dans le même nuage de fumée qu'une créature qui meurt dans le jeu, au lieu de s'effacer d'un coup. Elle suit le réglage *Particules* du jeu. Les Endermen, eux, se téléportent.

#### Corrections
- **Les créatures simplifiées se tiennent droites avec Fresh Animations** — Avec Fresh Animations, les images simplifiées des créatures lointaines les montrent maintenant bien droites, de la même façon sous tous les angles, au lieu de pencher, la tête en bas ou dans une pose différente d'un angle à l'autre. Une créature garde aussi son propre aspect donné par le pack, cornes comprises, au lieu de prendre parfois celui d'une autre.
- **Les créatures GeckoLib lointaines marchent naturellement** — Les créatures lointaines des mods qui utilisent GeckoLib jouent maintenant leur animation de marche quand elles se déplacent, au lieu de glisser dans leur pose de repos. (Minecraft 1.20.1 à 1.21.4.)
- **Les créatures géantes restent visibles au loin** — Les créatures d'autres mods dont le modèle dépasse largement leur hitbox, comme les boss géants, s'affichent maintenant au loin dès qu'une partie d'elles est visible. Elles ne disparaissent plus dès que leur centre sort de l'écran ou qu'une colline cache leurs pieds.
- **Les oiseaux de The Graveyard volent au loin** — Les corneilles, corbeaux et pies lointains de The Graveyard volent maintenant en battant des ailes, au lieu de marcher au sol.
- **Les créatures lointaines n'apparaissent plus dans le ciel** — Les créatures qui arrivent au loin n'apparaissent plus un instant dans les airs avant de sauter à leur place. Elles apparaissent là où elles se tiennent.
- **Dragons de Useless Reptile animés au loin** — Les dragons lointains de Useless Reptile jouent maintenant leurs animations, au lieu de rester figés, ailes et pattes écartées. (Minecraft 1.21.11 et plus.)

## 0.18.1 — 2026-11-24

### Client

#### Corrections
- **Joueurs et créatures lointains animés par les packs d'Entity Model Features** — Avec Entity Model Features et un pack de ressources qui anime les joueurs ou les créatures, les joueurs et créatures que Living Horizon dessine bougent désormais comme le pack le prévoit, au lieu de marcher avec les bras seulement, les jambes immobiles. Les joueurs déconnectés assis gardent les jambes pliées. (Minecraft 1.20.1 à 1.21.1.)
- **Axolotls et poissons lointains nagent normalement** — Avec Entity Model Features et Fresh Animations, les axolotls, poulpes et poissons lointains nagent maintenant normalement, au lieu d'être couchés sur le flanc à se débattre, comme hors de l'eau.
- **Les joueurs déconnectés bougent avec Epic Fight** — Avec Epic Fight installé, les joueurs déconnectés marchent, s'assoient, dorment et chevauchent désormais avec ses animations, au lieu de rester figés dans une seule pose pendant qu'ils se déplacent. (NeoForge, Minecraft 1.21.1, avec Epic Fight 21.)
- **Les créatures lointaines gardent les textures de leur pack** — Avec Entity Texture Features et Entity Model Features, comme Fresh Animations en a besoin, les créatures lointaines gardent maintenant les textures du pack, au lieu de les perdre ou de toutes prendre la texture et la pose d'une même autre créature. (Minecraft 1.20.1 à 1.21.8.)
- **Chaque créature lointaine garde sa texture aléatoire** — Avec Entity Texture Features et un pack de ressources aux textures de créatures aléatoires, les images simplifiées des créatures lointaines (*Créatures simplifiées*) gardent maintenant chacune leur propre texture, au lieu de toutes porter celle de la première dessinée.

## 0.18.0 — 2026-11-21

### Client

#### Nouveautés
- **Oiseaux simplifiés** — Un nouveau réglage dans *Performance*, activé par défaut, dessine les oiseaux en 3D lointains comme des images simplifiées, comme les créatures. Il fonctionne maintenant seul : les oiseaux gardaient leur modèle complet dès que les joueurs, créatures et entités lointains étaient tous désactivés. Les oiseaux posés changent maintenant à la taille qu'ils occupent vraiment à l'écran, au lieu de garder leur modèle plus loin que ne l'indique *Taille de simplification*.

#### Améliorations
- **Des oiseaux bien moins gourmands en images par seconde** — Les oiseaux ne volent plus que là où vous pouvez les voir : sans Voxy, Distant Horizons ou un autre mod de terrain lointain, aucun n'est gardé au-delà de la distance de rendu, où le brouillard les cachait de toute façon. Leurs images simplifiées sont enregistrées d'une partie à l'autre, si bien que rejoindre un monde ne saccade plus pendant plusieurs secondes, et les oiseaux en 3D comme les images simplifiées demandent moins de travail à dessiner, avec des shaders aussi. Cela peut apporter plus d'images par seconde partout où il y a des oiseaux.

#### Corrections
- **Oiseaux cachés par les collines lointaines** — Les oiseaux disparaissent maintenant derrière les collines du terrain lointain même quand les joueurs, créatures et entités lointains sont tous désactivés, au lieu d'apparaître à travers. (Avec Voxy, Distant Horizons ou Lodistance.)
- **Les oiseaux se rassemblent sur les lacs, forêts et côtes lointains** — Les oiseaux trouvent maintenant l'eau, les arbres, les champs et les côtes sur le terrain de Voxy et de Distant Horizons au-delà de votre distance d'affichage, au lieu de seulement autour de vous. Les nuées et les oiseaux marins se répartissent ainsi naturellement sur tout le paysage.
- **Joueurs déconnectés corrects avec Fresh Animations** — Les joueurs déconnectés ne ressemblent plus à des robots volants et ne s'enfoncent plus dans le sol quand ils marchent avec le modèle de joueur de Fresh Animations, et ils s'assoient maintenant correctement sur les coussins et les tapis.
- **Retour plus fluide des créatures quand vous approchez** — Lorsque vous revenez près d'une créature affichée comme une copie lointaine, la copie se presse maintenant vers la vraie créature, qui prend ainsi le relais plus tôt et sans saut, au lieu de rester cachée plusieurs secondes. La copie d'une créature qui n'est plus là disparaît en moins d'une seconde.
- **Créatures gardées sur les serveurs qui ne les montrent que de près** — Sur les serveurs qui n'envoient les créatures qu'à quelques dizaines de blocs, celles dont vous vous éloignez restent maintenant affichées au loin au lieu de disparaître pour de bon. Jusqu'ici, elles n'étaient gardées que si vous vous éloigniez rapidement.
- **Les petites créatures restent visibles avec une distance des entités réduite** — Avec une *Distance des entités* inférieure à 100 %, les petites créatures comme les poulets, les chats et les loups restent maintenant visibles jusqu'au loin, au lieu de disparaître sur quelques blocs avant que Living Horizon ne prenne le relais.

## 0.17.0 — 2026-11-20

### Serveur

#### Améliorations
- **Apparences Minecraft Comes Alive partagées** — Sur un serveur avec Minecraft Comes Alive, Living Horizon partage maintenant l'apparence que chaque joueur y a choisie une fois qu'il se déconnecte. Les joueurs utilisant le mod voient alors les joueurs déconnectés tels que Minecraft Comes Alive les affiche, même ceux partis avant leur arrivée.

### Client

#### Nouveautés
- **Journal des modifications dans votre langue** — Le journal des modifications du jeu est maintenant disponible dans toutes les langues dans lesquelles Living Horizon est traduit, et plus seulement en anglais et en français. Il suit la langue du jeu, et s'affiche en anglais pour les autres langues.
- **Liste de créatures masquées à partager** — `config/livinghorizon.json` contient maintenant une liste `hiddenMobs` des créatures jamais affichées au loin, par identifiant (`"minecraft:pig"`) ou pour tout un mod (`"cobblemon:*"`). Les modpacks peuvent ainsi partager leurs choix en une courte liste, et les créatures passées en *Masqué* dans *Créatures et entités...* y sont ajoutées.
- **Option pour masquer les créatures sous terre** — Le nouveau réglage *Masquer sous terre*, désactivé par défaut, ne dessine plus les créatures lointaines des grottes, des mines et des caves, que personne ne voit de loin. Cela allège le jeu là où beaucoup de créatures vivent sous terre et laisse les *Créatures max* à celles en surface. Une touche, non attribuée par défaut, l'active ou le désactive en jeu ; le Nether et l'End ne sont jamais concernés.

#### Améliorations
- **Fini les à-coups réguliers** — Living Horizon enregistre désormais en arrière-plan les créatures qu'il mémorise et les joueurs déconnectés, au lieu de faire saccader le jeu une fois par minute ou quand des joueurs se déconnectent.
- **Moins de travail graphique pour les créatures lointaines** — Cacher les créatures lointaines derrière le terrain lointain ne sollicite maintenant que la partie de l'écran où elles se trouvent, au lieu de tout l'écran. Cela peut apporter un peu de performances, surtout en haute résolution. (Minecraft 1.21.9 et plus, avec Voxy et des shaders, Distant Horizons ou Lodistance.)
- **Ouverture des mondes plus rapide** — Ouvrir un monde ou rejoindre un serveur où Living Horizon mémorise de nombreuses créatures ne fige plus le jeu un instant : elles apparaissent dès qu'elles sont lues.
- **Les wagonnets continuent de rouler au loin** — Un wagonnet encore en mouvement quand il sort de votre vue continue maintenant sur ses rails, aussi loin que le jeu le ferait avancer, au lieu de s'arrêter là où vous l'avez vu en dernier. Cela concerne les wagonnets activés dans *Créatures et entités...*.
- **Monstres des autres mods affichés au loin** — Les monstres des autres mods que les versions antérieures à 0.13 masquaient par défaut sont maintenant affichés au loin comme toutes les autres créatures. Si vous en aviez désactivé vous-même, masquez-les à nouveau dans *Créatures et entités...*.
- **Arrivée plus fluide sur les serveurs** — Rejoindre un serveur ne fige plus le jeu un instant quand de nombreuses créatures lointaines ou de nombreux joueurs déconnectés sont à afficher. Ils apparaissent désormais au fil des premières secondes.
- **Téléportations et vols rapides plus fluides** — Le jeu ne saccade plus quand vous vous téléportez, changez de dimension ou volez vite en élytres, pendant que Living Horizon mémorise les nombreuses créatures que vous laissez derrière vous.
- **Plus fluide avec des milliers de créatures lointaines** — Avec des milliers de créatures lointaines en vue, créatures estimées comprises, Living Horizon passe maintenant environ deux fois moins de temps sur elles à chaque image, et moins pour choisir celles à afficher et les faire bouger. La différence se voit surtout avec des valeurs élevées de *Créatures max* ou de *Distance d'affichage des créatures*.

#### Corrections
- **Les oiseaux d'Ambient Birds continuent de voler au loin** — Les oiseaux du mod Ambient Birds continuent maintenant de voler, ailes déployées, une fois au-delà de votre distance d'affichage, au lieu de rester figés dans le ciel.
- **Les oiseaux et les chauves-souris gardent leurs distances** — Les chauves-souris s'éloignent maintenant quand vous marchez vers elles, et aucun oiseau ni aucune chauve-souris en vol ne passe à portée de main. Vous ne pouvez plus vous tenir au milieu d'eux et les traverser en frappant.
- **Les créatures mortes au loin ne reviennent plus** — En solo, une créature qui meurt hors de votre vue ne réapparaît plus au loin pendant quelques secondes.
- **Le dragon de l'Ender prend vie au loin** — Un dragon de l'Ender lointain bat maintenant des ailes, vole la tête en avant et courbe son cou et sa queue dans les virages, au lieu de planer tout raide, les ailes immobiles. Il décrit de larges cercles comme le vrai, et garde toujours son modèle complet plutôt qu'une image simplifiée.
- **Créatures lointaines toujours visibles en LAN** — Les créatures lointaines restent maintenant affichées quand le joueur qui héberge un monde en LAN baisse sa *Distance des entités*, au lieu de disparaître pour de bon ou sur une partie du chemin quand vous revenez vers elles.
- **Créatures de Lycanites Mobs correctement affichées au loin** — Les créatures lointaines de Lycanites Mobs, comme le Jouste, le Krake ou le Bobeko, apparaissent maintenant en images simplifiées au lieu de disparaître, et se cachent correctement derrière les collines de Voxy ou de Distant Horizons au lieu de se voir à travers. (Forge, Minecraft 1.20.1.)
- **Plantage sur Mac corrigé** — Le jeu ne plante plus environ une seconde après que vous avez rejoint un monde sur Mac ou avec une carte graphique ancienne. Les créatures lointaines s'y cachent toujours derrière le terrain lointain, et *Ignorer cachés* continue de fonctionner.
- **Les joueurs déconnectés gardent leur apparence Minecraft Comes Alive** — Avec Minecraft Comes Alive, les joueurs déconnectés sont maintenant affichés avec le modèle de villageois ou de joueur personnalisé qu'ils ont choisi, au lieu de leur simple skin. Pour les joueurs déconnectés avant votre arrivée, le mod doit aussi être installé sur le serveur.
- **Les créatures restent dans leur dimension** — Les créatures lointaines ne s'affichent maintenant que dans la dimension où vous les avez vues, au lieu d'apparaître dans une autre, comme des calmars flottant dans les airs du Nether.
- **Les créatures restent dans leur bateau ou wagonnet** — Les créatures montées dans un bateau ou un wagonnet restent maintenant visibles au loin avec lui, assises à l'intérieur où qu'il aille, au lieu de disparaître ou de partir seules de leur côté.
- **Les joueurs déconnectés tombent dans le vide** — Un joueur déconnecté que vous poussez au bord d'un précipice tombe maintenant, au lieu de rester en l'air au bord.
- **Les joueurs déconnectés restent où ils sont** — Les joueurs déconnectés proches de vous ne sautent plus de quelques blocs vers l'endroit où ils se sont déconnectés quand leur skin ou leur tenue apparaît. Ils continuent depuis là où ils se trouvent, avec leur nouvelle apparence.
- **Les réglages de simplification s'appliquent aux joueurs** — Les autres joueurs en ligne deviennent maintenant des images simplifiées au-delà de la *Distance de simplification* ou une fois plus petits à l'écran que la *Taille de simplification*, comme les créatures, au lieu de garder leur modèle complet tant que le jeu les affiche. Il faut pour cela que *Joueurs simplifiés* soit activé, ce qui est le cas par défaut.
- **Passagers des vaisseaux de Valkyrien Skies au bon endroit** — Les sièges, véhicules et passagers d'un vaisseau de Valkyrien Skies ne flottent plus au mauvais endroit au loin, loin de leur vaisseau. (Minecraft 1.20.1.)

## 0.16.0 — 2026-11-05

### Client

#### Nouveautés
- **Prise en charge du terrain de Lodistance** — Les créatures et joueurs lointains se cachent maintenant derrière le terrain lointain de Lodistance comme derrière n'importe quelle colline et se fondent dans son brouillard, et les créatures lointaines marchent sur son sol, comme avec Voxy et Distant Horizons. (Minecraft 26.3, avec OpenGL, sans shaders.)
- **Prise en charge du terrain de Far View** — Les créatures lointaines s'affichent et marchent maintenant sur le terrain lointain de Far View et se cachent derrière ses collines, au lieu d'être masquées au-delà de la distance d'affichage. (Forge et NeoForge, Minecraft 1.20.1 à 1.21.4.)
- **Prise en charge du terrain d'Ecstatic** — Les créatures lointaines apparaissent maintenant sur le terrain d'Ecstatic et marchent sur son sol, au lieu de disparaître au-delà de la distance d'affichage. Elles se cachent correctement derrière ses collines, restent visibles devant elles et se fondent dans son brouillard. (NeoForge, Minecraft 1.21.1, solo ; le brouillard sans shaders.)
- **Créatures simplifiées éclairées par les shaders** — Avec un pack de shaders qui lit les normal maps, comme Photon avec *Normal Mapping* activé, les images simplifiées des créatures lointaines sont maintenant éclairées par le pack comme leurs modèles 3D, un côté au soleil et l'autre à l'ombre, au lieu de paraître plates et plus sombres. Ces images prennent deux fois plus de mémoire vidéo ; le nouveau réglage *Éclairage des shaders* permet de le désactiver. (Minecraft 1.21.6 et plus.)
- **Pousser les joueurs déconnectés** — Vous pouvez maintenant écarter un joueur déconnecté de votre chemin en avançant dans lui. Lui ne vous repousse jamais, puisqu'il n'existe que dans votre jeu.
- **Les joueurs déconnectés vont pêcher** — Les joueurs déconnectés près de l'eau peuvent maintenant s'arrêter au bord pour pêcher un moment. Un seul pêche à la fois sur un même bout de rive.
- **Les joueurs déconnectés s'abritent de la pluie** — Quand il pleut, certains joueurs déconnectés vont maintenant se mettre sous un toit ou un arbre à leur portée, et y attendent la fin de l'averse. Les autres continuent comme si de rien n'était.
- **Les joueurs déconnectés se réunissent près du feu** — Le soir, les joueurs déconnectés vont maintenant se tenir devant un feu de camp ou un four à leur portée, chacun à sa place.
- **Les joueurs déconnectés discutent entre eux** — Deux joueurs déconnectés proches l'un de l'autre peuvent maintenant se rejoindre et discuter un moment, face à face. Jamais plus de deux à la fois, et une seule conversation dans un même coin.
- **Les joueurs déconnectés vous regardent** — Les joueurs déconnectés se tournent maintenant vers vous quand vous les regardez de près. Si l'un d'eux vous fait face et que vous vous accroupissez, il s'accroupit aussi.

#### Améliorations
- **Des nuits plus naturelles pour les joueurs déconnectés** — Les joueurs déconnectés dorment maintenant dans un lit à leur portée, ou restent debout, au lieu de s'allonger par terre.
- **Navires lointains plus nets** — Les images simplifiées des bateaux et véhicules élevés, comme les voiliers de Shippy Ships, sont maintenant plus nettes. Les plus grands, comme le galion, en ont maintenant une aussi, au lieu d'être toujours affichés en modèle complet, plus coûteux en performances.
- **Passage plus doux aux images simplifiées** — Les créatures et les joueurs lointains se tournent maintenant peu à peu vers l'angle sous lequel leur image simplifiée les montre, à l'approche de la distance où elle les remplace, au lieu de pivoter d'un coup au moment du passage. La transition du modèle 3D à l'image se remarque ainsi moins.
- **Versions NeoForge 1.21.4 et 1.21.11 plus faciles à trouver** — Les versions NeoForge pour Minecraft 1.21.4 et 1.21.11 sont maintenant publiées en bêta. Elles apparaissent ainsi sur CurseForge et dans les launchers qui masquent les versions alpha.

#### Corrections
- **Créatures affichées une seule fois avec Far View** — Les créatures que Far View dessine en boîtes entre 128 blocs et la distance d'affichage ne sont maintenant affichées qu'une fois, au lieu de deux fois l'une sur l'autre. (Forge et NeoForge, Minecraft 1.20.1 à 1.21.4.)
- **Nom des joueurs déconnectés affiché sur Forge** — Viser un joueur déconnecté affiche maintenant son nom et quand il a été vu pour la dernière fois, au lieu de ne rien afficher. (Forge, Minecraft 1.20.1 à 1.20.4.)
- **Meilleure intégration avec Bobby** — Les créatures lointaines restent maintenant visibles juste au-delà de la distance jusqu'où le serveur les envoie, sur le terrain que Bobby conserve, au lieu de disparaître. Les joueurs lointains ne s'arrêtent plus net non plus en sortant de cette distance.
- **Galion de Shippy Ships visible au loin** — Le galion de Shippy Ships reste maintenant visible au loin, là où vous l'avez laissé, comme les autres navires du mod, au lieu de disparaître dès qu'il sort de la distance d'affichage.
- **Les joueurs déconnectés restent animés au loin** — Quand vous vous éloignez, les joueurs déconnectés continuent maintenant de se promener là où ils sont, au lieu de revenir à l'endroit où ils se sont déconnectés ou de rester parfaitement immobiles. Là où ils n'ont pas la place de se promener, ils font quelques pas, se retournent ou s'assoient un moment.

## 0.15.0 — 2026-10-31

### Serveur

#### Nouveautés
- **Créatures dans les terres inexplorées** — Living Horizon montre maintenant aux joueurs d'un serveur les créatures que le monde placerait dans les régions que personne n'a encore explorées, jusqu'à 512 blocs autour de chacun par défaut. Leur position est estimée à partir de la seed : elles peuvent être différentes ou absentes une fois sur place. Cette fonctionnalité peut être désactivée ou sa portée modifiée dans les réglages du serveur.
- **Partage de la seed** — Les serveurs peuvent maintenant autoriser Living Horizon à partager la seed du monde avec les joueurs qui ont le mod, pour que leur jeu estime lui-même les créatures partout, à la longue-vue ou avec *Deviner les créatures*. Cette option est désactivée par défaut, car connaître la seed permet de tout savoir du monde.

#### Améliorations
- **Vol en élytres visible au loin** — Le serveur indique maintenant quels joueurs volent avec des élytres, afin qu'ils soient correctement affichés en train de planer à longue distance.

### Client

#### Nouveautés
- **Accès rapide aux pages de Living Horizon** — Les réglages du mod proposent maintenant des raccourcis vers Modrinth, CurseForge, Nexus Mods et le site officiel, en plus de Discord.
- **Créatures dans les zones inexplorées** — Les régions que personne n'a encore explorées ne sont plus vides : Living Horizon estime à partir de la seed les créatures que le monde y placerait, jusqu'à la *Distance d'affichage des créatures*. Comme elles sont seulement estimées, elles peuvent être différentes ou absentes une fois sur place. Disponible en solo et sur les serveurs équipés du mod ; le réglage *Créatures devinées* permet de les masquer.
- **Créatures estimées à la longue-vue** — Regarder dans une longue-vue affiche maintenant les créatures estimées des zones inexplorées là où vous visez, quelle que soit la distance. Sur un serveur, celui-ci doit partager sa seed.
- **Estimation des créatures alentour** — Le nouveau bouton *Deviner les créatures* affiche d'un coup les créatures estimées jusqu'à 1024 chunks autour de vous, et les conserve pour vos prochaines sessions. Sur un serveur, celui-ci doit partager sa seed.
- **Saisie des valeurs au clavier** — Les curseurs des réglages du mod qui se terminent par *Illimité* (nombres maximum et distances d'affichage) acceptent maintenant une valeur tapée au clavier, même au-delà de leur dernier cran, et la page de Sodium l'affiche aussi. Faites un clic droit sur un curseur pour saisir une valeur précise ; les flèches du clavier ajustent aussi chaque curseur cran par cran.
- **Aperçu des distances dans le monde** — Lorsque vous survolez ou modifiez un réglage de distance, sa limite s'affiche maintenant directement dans le monde, derrière le menu. Vous voyez ainsi d'un coup d'œil jusqu'où porte la valeur choisie.

#### Améliorations
- **Distance de simplification facultative** — La *Distance de simplification* peut maintenant être désactivée. Les créatures, entités, joueurs et oiseaux ne deviennent alors des images simplifiées que lorsqu'ils paraissent assez petits à l'écran.
- **Jusqu'à 4000 créatures lointaines** — Le réglage *Créatures max* va maintenant jusqu'à 4000 avant *Illimité*.
- **Illimité en bout de curseur** — *Illimitée* se trouve maintenant tout à droite des curseurs de distance d'affichage, après 4000 blocs, au lieu de tout à gauche. Les curseurs se lisent ainsi de la plus courte à la plus longue distance.
- **Confirmation avant Illimité** — Le jeu demande maintenant confirmation avant de régler sur *Illimité* un nombre de créatures, d'entités ou de joueurs déconnectés, ou une distance d'affichage. Ces valeurs peuvent faire fortement chuter les FPS, voire faire planter le jeu. Sur la page de Sodium, la question s'affiche au moment d'*Appliquer*.
- **Limites par défaut plus raisonnables** — Plus aucun réglage n'est illimité par défaut, pour éviter les grosses chutes de performances : *Distance d'affichage des joueurs*, *Distance des animations* et *Distance d'affichage des entités* s'arrêtent à 4000 blocs. Les préréglages *Élevé* et *Ultra* affichent au plus 1500 et 3000 créatures, *Ultra* jusqu'à 2048 blocs, et les réglages restés sur les anciennes valeurs par défaut passent aux nouvelles.
- **Vol en élytres plus naturel** — Les joueurs lointains qui volent avec des élytres sont maintenant affichés ailes déployées, dans une vraie posture de vol, au lieu de courir debout dans les airs.
- **Changement de pack de ressources plus fluide** — Les images simplifiées des créatures ne sont plus recréées inutilement quand un pack de ressources est désactivé puis réactivé. Le chargement des ressources ne fige plus non plus le jeu pendant leur recherche.
- **Créatures volantes d'Ice and Fire vues sous tous les angles** — Les dragons, amphithères et hippogriffes d'Ice and Fire ont maintenant des images simplifiées vues d'en dessous et d'au-dessus, comme les phantoms et les avions, au lieu d'être vus seulement de côté. Ils restent ainsi fidèles quand ils vous survolent ou que vous les regardez d'en haut.
- **Créatures géantes plus nettes au loin** — Les très grandes créatures gardent maintenant leur modèle 3D complet tant qu'elles paraissent grandes à l'écran, au lieu de devenir une image simplifiée pixelisée.

#### Corrections
- **Créatures lointaines visibles sur le terrain lointain** — Les créatures lointaines, estimées comprises, restent maintenant visibles sur le terrain lointain, au lieu d'être masquées comme s'il n'y avait rien sous elles : un moment après l'ouverture d'un monde, parmi des milliers de créatures estimées, ou quand Voxy ou Distant Horizons tarde à répondre.
- **Brouillard de Distant Horizons appliqué aux créatures** — Les créatures lointaines reçoivent maintenant le même brouillard que le terrain de Distant Horizons et s'estompent avec lui, au lieu de ressortir nettement sur le paysage. (Sans shaders.)
- **Créatures d'Ice and Fire correctement simplifiées** — Les dragons lointains d'Ice and Fire ont maintenant des images simplifiées entières à leur vraie taille, au lieu d'un gros plan de leurs pattes ou d'une aile. Des dragons d'âges différents ne partagent plus la même image, et les serpents de mer gardent leur modèle 3D au lieu d'une image coupée.
- **Les joueurs déconnectés gardent leur bateau** — Un joueur déconnecté au milieu de l'eau ne perd plus le bateau où il se repose quand vous vous éloignez : il le garde de près comme de loin, et la prochaine fois que vous jouez.
- **Les joueurs déconnectés ne flottent plus dans les airs** — Un joueur déconnecté en l'air, en vol plané avec des élytres ou en pleine chute, n'y remonte plus quand vous vous éloignez : il se repose sur le sol sous lui. Avec Voxy ou Distant Horizons, il est au sol avant même que vous vous approchiez.
- **Créatures lointaines au repos naturel** — Les créatures lointaines au-delà de la *Distance des animations*, ou plus petites que la *Taille min. animée*, restent maintenant à leur place, au lieu de glisser d'avant en arrière les pattes immobiles en tremblant. Elles reprennent leur marche là où elles s'étaient arrêtées une fois suffisamment proches.

## 0.14.0 — 2026-10-29

### Client

#### Nouveautés
- **Véhicules des autres mods visibles au loin** — Les véhicules ajoutés par d'autres mods, comme les avions d'Immersive Aircraft, restent maintenant visibles au-delà de la distance d'affichage, là où ils ont été laissés, comme les bateaux. Ceux qu'on monte sans les diriger, comme les wagonnets, sont désactivés par défaut et peuvent être activés dans *Créatures et entités...*.
- **Réglages dédiés aux entités** — Les bateaux, véhicules et mannequins ont maintenant leurs propres réglages, séparés de ceux des créatures : affichage, nombre maximum et distance d'affichage. Leur distance est illimitée par défaut.
- **Simplification séparée pour les créatures et les entités** — *Entités simplifiées* devient deux options : *Créatures simplifiées* et *Entités simplifiées*. Les bateaux, véhicules et mannequins peuvent ainsi devenir eux aussi des images simplifiées au loin, y compris vus d'au-dessus et d'en dessous. *Joueurs simplifiés* devient indépendant, et l'écran des images s'appelle désormais *Aperçu des images...*, avec un onglet pour les entités.
- **Journal des modifications en jeu** — Un nouveau bouton dans les réglages du mod affiche les nouveautés de chaque version, sans quitter le jeu. Il est aussi disponible sur la page de Sodium.

#### Améliorations
- **Message sur les serveurs incompatibles** — En rejoignant un serveur sans Living Horizon, ou avec une version trop ancienne ou trop récente, un message dans le tchat vous prévient maintenant que les joueurs lointains n'y seront pas affichés. Ce message n'apparaît pas si *Afficher les joueurs* est désactivé.
- **Créatures et entités en deux onglets** — L'écran *Créatures et entités...* sépare maintenant les créatures et les autres entités dans deux onglets, pour s'y retrouver plus facilement. Les bateaux et véhicules s'y affichent ou se masquent simplement.
- **Choix des créatures appliqués immédiatement** — Afficher ou masquer un type dans *Créatures et entités...* se voit maintenant aussitôt dans le monde derrière le menu, sans avoir à le fermer.
- **Réglages des créatures mieux organisés** — Les réglages *Créatures et entités lointaines* sont maintenant répartis en trois parties : *Général*, *Créatures* et *Entités*.
- **Joueurs montés plus fidèles au loin** — Avec *Joueurs simplifiés*, un joueur lointain en bateau, en wagonnet, en avion ou sur un ghast joyeux est maintenant correctement représenté vu d'en haut et d'en bas, au lieu d'apparaître toujours de profil.
- **Avions qui restent en vol** — Un joueur qui se déconnecte en plein vol reste maintenant en l'air dans son avion, qui fait du surplace ou tourne en rond selon qu'il était à l'arrêt ou en mouvement.
- **Origine des images visible** — L'écran *Aperçu des images* indique maintenant d'où vient chaque image (partagée, reprise d'une session précédente, nouvelle ou non sauvegardée), ainsi que la date et le monde où elle a été créée.
- **Animaux assis qui restent assis** — Les chats, loups et perroquets à qui vous avez ordonné de s'asseoir restent maintenant assis au loin, au lieu de se lever et de partir se promener.

#### Corrections
- **Plantage de Créatures et entités corrigé** — Ouvrir *Créatures et entités...* depuis l'écran titre ne fait plus planter le jeu. (Minecraft 26.x.)
- **Véhicules moddés qui gardent leurs couleurs** — Les véhicules et créatures lointains de certains mods, comme les avions d'Immersive Aircraft, gardent maintenant leurs couleurs quand vous vous en approchez, au lieu de devenir noirs un instant.
- **Montures affichées une seule fois** — La monture ou le véhicule d'un joueur lointain, comme un avion moddé, n'apparaît plus en double à côté de lui.

## 0.13.0 — 2026-10-28

### Client

#### Améliorations
- **Jeu plus fluide avec les créatures lointaines** — Living Horizon calcule maintenant en arrière-plan où les créatures lointaines et les joueurs déconnectés peuvent marcher, sans ralentir le jeu.
- **Rendu plus fluide avec Voxy et Distant Horizons** — Le jeu attend moins le pilote graphique à chaque image quand des créatures lointaines sont affichées sur le terrain de Voxy ou de Distant Horizons. Le gain est surtout visible sur les cartes NVIDIA avec l'*Optimisation threadée* activée.
- **Phantoms et ghasts qui volent au loin** — Les phantoms lointains tournent maintenant en rond dans le ciel et les ghasts dérivent lentement, au lieu de rester figés en l'air.
- **Phantoms et ghasts vus d'en dessous** — En images simplifiées, les phantoms et les ghasts sont maintenant aussi représentés vus d'en dessous et d'au-dessus, comme les oiseaux, et plus seulement de profil.
- **Plus fluide avec beaucoup de créatures lointaines** — Le jeu ne perd plus de temps sur chaque créature lointaine à chaque image. (Vulkan sur Minecraft 26.2 et plus, Distant Horizons sur Minecraft 26.3.)
- **Toutes les créatures visibles au loin** — Les monstres, chauves-souris, poissons et toutes les autres créatures sont maintenant affichés au loin par défaut et s'y promènent comme les animaux. Les endermen restent ainsi visibles à travers l'End. Les animaux que vous aviez masqués le restent.

#### Corrections
- **Boutons des réglages remis en ordre** — Les boutons en bas de *Créatures et entités lointaines* ne se chevauchent plus, et *Réinitialiser* retrouve sa place à gauche de *Terminé*. (Minecraft 1.20.1.)
- **Blocage en changeant de dimension corrigé** — Le jeu ne se bloque plus définitivement lorsque vous traversez un portail ou quittez un monde. (Avec Distant Horizons.)

## 0.12.1 — 2026-10-27

### Client

#### Corrections
- **Commande de benchmark réservée aux tests** — `/livinghorizon benchmark` n'est plus proposée aux joueurs : elle sert uniquement à tester le mod.

## 0.12.0 — 2026-10-23

### Serveur

#### Nouveautés
- **Réglages du serveur** — Les propriétaires de serveur peuvent maintenant choisir ce que Living Horizon partage : joueurs connectés, joueurs déconnectés et créatures, jusqu'à quelle distance, uniquement entre coéquipiers si vous le souhaitez, et quels joueurs ou quelles dimensions ne sont jamais partagés. Les réglages se trouvent dans `config/livinghorizon-server.json` et s'appliquent en quelques secondes, sans redémarrage.

#### Corrections
- **Connexion aux serveurs Forge corrigée** — Les joueurs qui ont le mod ne sont plus éjectés d'un serveur Forge qui l'a aussi, avec le message « mismatched mod channel list ». (Forge 1.20.2 et plus.)
- **Spectateurs et joueurs invisibles bien cachés** — Les joueurs en mode spectateur ou invisibles ne sont plus visibles au loin par les autres joueurs, ni à l'endroit où ils se sont déconnectés.

### Client

#### Nouveautés
- **Bouton Discord** — Les réglages du mod permettent maintenant de rejoindre le Discord de Living Horizon en un clic, pour poser une question ou signaler un problème. Le bouton est aussi disponible sur la page de Sodium.
- **Version du mod affichée** — Les écrans de réglages et le panneau de debug indiquent maintenant la version de Living Horizon, pratique à préciser dans un signalement de bug.
- **Taille de simplification** — Un nouveau réglage transforme les créatures, joueurs et oiseaux lointains en images simplifiées dès qu'ils paraissent plus petits qu'une certaine taille à l'écran (10 pixels par défaut), même avant la *Distance de simplification*. Ce qui est à peine visible coûte ainsi beaucoup moins cher à afficher.

#### Améliorations
- **Plus fluide avec des centaines de créatures lointaines** — *Ignorer cachés* coûte beaucoup moins cher quand de nombreuses créatures et de nombreux joueurs lointains sont à l'écran, et Living Horizon effectue moins de travail en coulisses.
- **Versions pour Minecraft 1.21.1 plus faciles à trouver** — Les versions Fabric, Quilt et NeoForge pour Minecraft 1.21 et 1.21.1 sont maintenant publiées en bêta. Elles apparaissent ainsi sur CurseForge et dans les launchers qui masquent les versions alpha.
- **Moins de saccades avec beaucoup de monde au loin** — Les créatures, joueurs et oiseaux lointains demandent beaucoup moins de mémoire au jeu à chaque image, ce qui réduit les saccades.
- **Plus fluide avec beaucoup d'oiseaux** — Les oiseaux situés derrière vous ou trop petits pour être vus ne sont plus dessinés.

#### Corrections
- **Créatures toujours posées sur le terrain** — Les créatures lointaines ne sont plus affichées là où aucun terrain n'est encore visible sous elles, qu'il s'agisse de celui du jeu, de Voxy ou de Distant Horizons. Elles ne flottent donc plus dans le vide.
- **Mondes solo qui s'ouvrent de nouveau sur Forge** — Un monde solo ne se ferme plus dès son ouverture avec le message « mismatched mod channel list ». (Forge 1.20.2 et plus.)
- **Créatures stables sur le terrain de Distant Horizons** — En solo, les créatures lointaines ne disparaissent plus et continuent de marcher sur les collines et les montagnes de Distant Horizons.

## 0.11.0 — 2026-10-22

### Serveur

#### Améliorations
- **Plus léger sur les gros serveurs** — Le serveur passe moins de temps à choisir les skins et montures à envoyer à chaque joueur. Les longues listes de joueurs déconnectés sont maintenant envoyées en plusieurs fois, au lieu d'un seul message trop volumineux pour le jeu.
- **Mise à jour requise pour les joueurs** — Sur un serveur qui utilise cette version, les joueurs doivent aussi l'installer pour voir les joueurs lointains.

#### Corrections
- **Fichier des joueurs déconnectés protégé** — Si le serveur ne parvient pas à lire `livinghorizon-positions.dat`, le fichier n'est plus écrasé : il est conservé sous le nom `livinghorizon-positions.dat.bad` et la console le signale.

### Client

#### Nouveautés
- **Benchmark** — La commande `/livinghorizon benchmark` mesure ce que coûte chaque partie du mod dans votre monde et produit un rapport à joindre à un signalement de bug.
- **Monde de benchmark** — `/livinghorizon benchmark world` crée un monde de test toujours identique, peuplé de créatures et de joueurs déconnectés, pour que les mesures puissent être comparées d'une fois sur l'autre. Votre propre monde n'est pas modifié.
- **Déconnectés max** — Un nouveau réglage limite le nombre de joueurs déconnectés affichés en même temps, en commençant par les plus proches (256 par défaut). Les autres réapparaissent quand vous vous en approchez.

#### Améliorations
- **Message plus clair quand les versions diffèrent** — Quand le mod du serveur est trop ancien ou trop récent par rapport au vôtre, le journal indique maintenant lequel mettre à jour, au lieu d'affirmer que le serveur n'a pas le mod.
- **Plus fluide avec beaucoup de joueurs déconnectés** — Les joueurs déconnectés coûtent moins cher à afficher au loin, et ceux cachés derrière les collines ne sont plus dessinés.

#### Corrections
- **Distance d'affichage des joueurs respectée** — Les joueurs déconnectés ne sont plus affichés au-delà de la *Distance d'affichage des joueurs*.
- **Mannequins lointains avec leur vrai skin** — Les mannequins lointains gardent maintenant le skin qu'ils portent de près, qu'il vienne d'un joueur ou d'un pack de ressources, au lieu d'apparaître en Alex. (Minecraft 1.21.9 et plus.)
- **Eau préservée sous Photon avec Distant Horizons** — Avec *Masquer par le relief* activé, l'eau reste maintenant normale quand une créature ou un joueur lointain est en vue, au lieu de laisser voir son fond nu et ombré. (Minecraft 26.3.)
- **Capes des mannequins qui pendent normalement** — Les capes des mannequins lointains pendent maintenant comme de près, au lieu de se dresser en l'air. (Minecraft 1.21.9 et plus.)
- **Fichier de réglages protégé** — Une erreur en modifiant `livinghorizon.json` à la main n'efface plus le fichier : il est conservé sous le nom `livinghorizon.json.bad` et le journal le signale.
- **Sauvegardes protégées** — Si le jeu se ferme pendant une sauvegarde, les fichiers des créatures mémorisées (celles que Living Horizon continue d'afficher au loin) et des joueurs déconnectés ne sont plus abîmés. Un fichier abîmé est conservé en `.bad` au lieu d'être vidé.
- **Connexion plus fluide aux gros serveurs** — Rejoindre un serveur avec beaucoup de joueurs déconnectés ne fait plus saccader le jeu.
- **Images abîmées recréées automatiquement** — Une image simplifiée sauvegardée et abîmée ne peut plus faire manquer de mémoire au jeu : elle est simplement recréée.
- **Créatures visibles devant le terrain de Distant Horizons avec Oculus** — Avec Oculus et un pack de shaders, les créatures lointaines ne disparaissent plus derrière le terrain de Distant Horizons, un problème qui s'aggravait avec la distance d'affichage. (Forge.)
- **Mouvements de tête naturels avec Entity Culling** — Les créatures et joueurs lointains ne secouent plus la tête à toute vitesse avec Entity Culling, seul ou avec Chloride.
- **Joueurs dans la bonne dimension moddée** — Les joueurs, connectés ou déconnectés, d'une dimension moddée comme l'Aether ne sont plus affichés dans une autre, comme la Twilight Forest. Sur un serveur, celui-ci doit aussi utiliser cette version.
- **Brouillard de Voxy appliqué aux créatures** — Les créatures lointaines sur le terrain de Voxy reçoivent maintenant le même brouillard que le paysage autour d'elles, au lieu de pâlir jusqu'à la couleur du brouillard au-delà d'une certaine distance. (Sans shaders.)

## 0.10.0 — 2026-10-20

### Serveur

#### Nouveautés
- **Living Horizon sur les serveurs** — Le mod s'installe maintenant aussi sur le serveur : placez le jar dans son dossier `mods` (Fabric, Quilt, NeoForge ou Forge, avec la Fabric API sur Fabric et Quilt). Aucune configuration n'est nécessaire, et il remplace le data pack.
- **Joueurs partagés en temps réel** — Le serveur envoie la position de chaque joueur cinq fois par seconde aux joueurs qui ont le mod, avec son skin, son armure, ses objets en main et sa monture.
- **Créatures partagées** — Le serveur envoie les créatures situées jusqu'à 2048 blocs autour de chaque joueur, même celles qu'il n'a jamais croisées : animaux, villageois, golems, allays et bateaux, avec leur selle, harnais, armure ou coffre.
- **Joueurs déconnectés partagés** — Le serveur retient où chaque joueur s'est déconnecté, son apparence, sa monture et l'heure de son départ, et les transmet à tous, y compris aux joueurs qui arrivent plus tard.
- **Joueurs d'avant l'installation** — Au premier démarrage, le serveur retrouve les joueurs que le monde connaissait déjà et les affiche comme joueurs déconnectés, là où ils sont partis, avec leur équipement.
- **Sauvegarde dans le monde** — Tout est enregistré dans `livinghorizon-positions.dat`, dans le dossier du monde. Une créature est oubliée lorsque son chunk se charge et qu'elle n'y est plus.
- **Mondes en LAN** — Un monde ouvert en LAN partage tout depuis le jeu de l'hôte, sans rien installer de plus.
- **Joueurs sans le mod bienvenus** — Les joueurs qui n'ont pas le mod peuvent toujours se connecter ; le serveur ne leur envoie simplement rien.
- **Même version des deux côtés** — Gardez le mod à jour sur le serveur comme chez les joueurs : un jeu qui ne comprend pas les messages du serveur les ignore.
- **Confidentialité : positions partagées** — Le serveur partage la position de chaque joueur avec tous les joueurs qui ont le mod, quelle que soit la distance. Pensez à prévenir vos joueurs.
- **Fin du data pack** — Le data pack n'est plus utilisé : retirez-le du dossier `datapacks` du monde. Les coordonnées ne passent plus par le tableau des scores et n'apparaissent donc plus dans les scores ni dans la barre latérale.

#### Corrections
- **Joueurs conservés à la fermeture d'un monde** — Quand un serveur ou un monde en LAN se ferme, les joueurs encore présents restent maintenant là où ils étaient, en tant que joueurs déconnectés, au lieu de disparaître.

### Client

#### Nouveautés
- **Tous les joueurs, à n'importe quelle distance** — Sur un serveur équipé du mod, vous voyez maintenant tous les autres joueurs, où qu'ils soient, avec leur skin, leur armure, leurs objets en main et leur monture.
- **Créatures jamais croisées** — Sur un serveur équipé du mod, les créatures lointaines apparaissent immédiatement, même celles dont vous ne vous êtes jamais approché, avec leur selle, harnais, armure ou coffre.
- **Joueurs déconnectés visibles dès votre arrivée** — Vous voyez les joueurs déconnectés là où ils sont partis, avec leur apparence et leur monture, même s'ils sont partis avant votre arrivée.
- **Joueurs déconnectés en solo** — En solo, les joueurs déconnectés de votre monde apparaissent dès son ouverture, y compris ceux d'avant l'installation du mod.
- **Horizon vivant dès la connexion** — Les créatures lointaines et les joueurs déconnectés apparaissent dès que vous rejoignez, et non quelques secondes plus tard.
- **Serveurs sans le mod** — Vous pouvez toujours les rejoindre. Seules les créatures que vous avez déjà croisées y sont affichées, sans joueurs lointains, et le journal le signale une fois.

#### Améliorations
- **Position des joueurs lointains plus fiable** — Les joueurs lointains sont maintenant placés uniquement d'après les positions partagées par le serveur. L'estimation par la barre de localisation disparaît, ainsi que le réglage *Délai joueur perdu*.

#### Corrections
- **Ghast joyeux affiché correctement** — Un joueur lointain sur un ghast joyeux n'a plus de second ghast à côté de lui, et celui qui le chevauchait déjà à votre arrivée ne flotte plus dans le vide.
- **Ghast joyeux qui reste où il a été laissé** — Quand un joueur lointain descend de son ghast joyeux, celui-ci reste maintenant là où il a été laissé, au lieu de réapparaître à son point de départ pour revenir en volant.
- **Nouveau skin visible au loin** — Un joueur lointain qui change de skin apparaît maintenant avec le nouveau, au lieu de garder l'ancien au loin.
- **Joueurs bien assis dans les bateaux** — Un joueur qui se déconnecte dans un bateau regarde maintenant dans le sens du bateau, au lieu d'être assis de travers.
- **Cavaliers bien en selle** — Un joueur lointain à cheval est maintenant assis correctement, en modèle complet comme en image simplifiée, au lieu de s'enfoncer dans le cheval ou de s'asseoir sur sa croupe.
- **Un seul cheval après la déconnexion** — Un joueur qui se déconnecte à cheval ne laisse plus une copie du cheval à côté de celui sur lequel il reste.
- **Boutons Website et Issues actifs** — Les boutons Website et Issues de la page du mod dans Mod Menu ne sont plus grisés. (Fabric.)

## 0.9.0 — 2026-10-19

### Corrections
- **Joueurs déconnectés sortis de l'eau** — Les joueurs qui se sont déconnectés en nageant ne restent plus debout dans l'eau : ils attendent sur le rivage le plus proche, ou rament dans un bateau si celui-ci est à plus de 10 blocs.
- **Eau intacte autour des bateaux** — L'eau ne devient plus transparente autour des joueurs déconnectés qui rament avec un pack de shaders comme Photon, et ne disparaît plus en un grand carré autour des bateaux lointains.
- **Rameurs toujours dans leur bateau** — Au loin, les joueurs déconnectés qui rament gardent maintenant leur bateau pendant que leur image simplifiée est créée, au lieu d'apparaître debout sans lui.

## 0.8.0 — 2026-10-18

### Nouveautés
- **Joueurs simplifiés** — Un nouveau réglage permet de garder les joueurs lointains en modèles 3D complets, tandis que les créatures lointaines continuent de devenir des images simplifiées.
- **12 nouvelles langues** — Living Horizon est maintenant disponible en allemand, espagnol, italien, portugais du Brésil, polonais, turc, russe, ukrainien, chinois simplifié et traditionnel, japonais et coréen.
- **Réglages dans Sodium** — Les réglages de Living Horizon sont maintenant accessibles depuis les *Paramètres vidéo* de Sodium, sur leurs propres pages. (Sodium 0.8 et plus.)
- **Joueurs déconnectés avec leur monture** — Un joueur parti à cheval, en bateau ou sur un ghast joyeux continue de le monter autour de l'endroit où il s'est déconnecté.
- **Contrôle de la mémoire vidéo** — L'écran *Entités simplifiées...* indique la mémoire vidéo utilisée par les images des créatures et des joueurs, et deux nouveaux réglages fixent une limite pour chacun.

### Améliorations
- **Réglages plus clairs** — Chaque réglage a maintenant un nom et une description plus clairs, dans le style des options de Minecraft, et les curseurs de distance occupent toute la largeur de l'écran.
- **Joueurs déconnectés plus vivants** — Les joueurs déconnectés font maintenant une petite ronde autour de l'endroit où ils sont partis. Au loin, ils deviennent des images simplifiées comme les joueurs connectés, qu'ils soient debout, assis, allongés ou dans un lit.
- **Cavaliers plus légers à afficher** — Au loin, un joueur sur un cheval, dans un bateau, un wagonnet ou toute autre monture forme maintenant une seule image simplifiée avec elle, bien plus légère que deux modèles complets.
- **Grandes foules de joueurs plus fluides** — Au-delà d'une centaine de joueurs lointains, les suivants deviennent eux aussi des images simplifiées au lieu de rester en modèles complets.

### Corrections
- **Créatures bien cachées après un redimensionnement** — Les créatures lointaines ne traversent plus les collines, y compris celles de Voxy et de Distant Horizons, après un changement de taille de la fenêtre du jeu.
- **Joueurs et slimes visibles avec Distant Horizons** — Les joueurs lointains, les joueurs déconnectés et les slimes ne disparaissent plus sous le terrain de Distant Horizons. (Minecraft 26.1 et plus.)
- **Créatures entières devant le terrain de Distant Horizons** — Le terrain de Distant Horizons ne mord plus sur les créatures et les joueurs placés devant lui. (Minecraft 26.1 et plus.)
- **Créatures stables avec le balancement de la vue** — Avec le balancement de la vue activé, les créatures lointaines ne clignotent plus et le terrain de Distant Horizons ne vacille plus devant elles à chaque pas. (Minecraft 26.1 et plus.)

## 0.7.0 — 2026-10-17

### Nouveautés
- **Les joueurs déconnectés prennent vie** — Les joueurs déconnectés vivent maintenant autour de l'endroit où ils sont partis : ils se promènent, s'assoient, regardent les coffres et les blocs de métier, vont se coucher la nuit et lèvent leur bouclier quand on les frappe ou que des monstres approchent. Ils restent toujours au sol : ils tombent si vous cassez le bloc sous eux, et remontent si vous les enterrez.
- **Mention « hors ligne »** — Les joueurs déconnectés affichent *(hors ligne)* après leur pseudo, et en viser un de près indique quand il a été vu pour la dernière fois. Leurs pseudos, ou les joueurs déconnectés eux-mêmes, peuvent être masqués dans les réglages.
- **Oiseaux en 3D** — Les oiseaux sont maintenant de petits modèles 3D, comme les créatures de Minecraft : ils battent des ailes, se posent sur leurs pattes et deviennent des images simplifiées au loin. Le réglage *Style des oiseaux* permet de retrouver les anciens oiseaux en 2D.
- **Hmm…** — J'ai cru voir quelque chose dans le ciel. 😉

### Améliorations
- **Créatures qui sautent** — Les slimes, cubes de magma et lapins lointains se déplacent maintenant par bonds au lieu de glisser. Les slimes s'écrasent en retombant, et les poules battent des ailes en descendant d'un bloc.
- **Canards plus naturels** — Les canards s'envolent maintenant ensemble à votre approche et se posent plus loin sur l'eau, au lieu de partir pour de bon.

### Corrections
- **Créatures animées à la longue-vue** — Les créatures lointaines vues à la longue-vue sont maintenant prises en compte à leur taille zoomée et continuent de marcher quand elles paraissent grandes, au lieu de se figer. (Réglage *Taille min. animée*.)
- **Créatures animées dès l'ouverture d'un monde** — Les créatures lointaines marchent et broutent maintenant dès le début, au lieu de tourner sur place.
- **Oiseaux posés plus naturels** — Les mésanges, rouges-gorges et canards ne font plus de va-et-vient, ne flottent plus dans le vide, ne se posent plus dans les feuilles et ne nagent plus sur la terre ferme. Les canards n'apparaissent plus juste à côté de vous pour s'envoler aussitôt et nagent maintenant sur leur mare, et les rouges-gorges et mésanges sautillent davantage et s'envolent moins.
- **Bonne licence dans la liste des mods** — Living Horizon affiche maintenant la bonne licence dans la liste des mods. (Forge, NeoForge et Quilt.)

## 0.6.0 — 2026-10-15

### Nouveautés
- **Images des créatures conservées** — Les images simplifiées des créatures lointaines sont maintenant enregistrées sur le disque et réutilisées d'une session à l'autre. Elles ne sont recréées qu'après un changement de packs de ressources, de mods ou de version du jeu.

### Améliorations
- **Nouvelle icône** — Living Horizon a une nouvelle icône en pixel art : Steve au premier plan, entouré de créatures, de villageois, de joueurs et d'oiseaux jusqu'aux montagnes.
- **Créatures lointaines plus cohérentes à votre retour** — En solo, les créatures lointaines se téléportent ou foncent beaucoup moins souvent vers un autre endroit quand vous revenez : elles suivent les vraies créatures tant que le jeu les fait bouger, et disparaissent quand celles-ci meurent.

### Corrections
- **Écran Entités simplifiées sans clignotement** — Deux créatures du même nom, comme des villageois aux tenues différentes, n'échangent plus leur place en clignotant.
- **Images des créatures plus propres** — Les créatures lointaines en images simplifiées n'ont plus de fins traits sombres ni de points noirs en haut ou en bas. Les créatures longues comme les chevaux et les renifleurs ne sont plus coupées au museau ou à la queue.
- **Plantage avec les créatures GeckoLib corrigé** — Un monde ne plante plus quelques secondes après son chargement quand une créature d'un mod utilisant GeckoLib a été vue au loin. Ces créatures ne sont pas encore affichées au loin. (Minecraft 1.21.2 à 1.21.8.)
- **Entités simplifiées plus rapides** — Le jeu ne ralentit plus avec les images simplifiées : les mêmes créatures ne sont plus redessinées en boucle, et celles qui se ressemblent partagent une seule image.

## 0.5.0 — 2026-10-13

### Nouveautés
- **Entités simplifiées sur Minecraft 1.20.1 à 1.21.8** — Les créatures et joueurs très lointains peuvent maintenant être affichés en images simplifiées sur ces versions aussi, ce qui allège beaucoup le travail de votre ordinateur.

### Corrections
- **Plantage au démarrage corrigé** — Le jeu ne plante plus au démarrage avec le mod installé. (Forge, Minecraft 1.20.1 à 1.20.4.)
- **Plantage de l'écran Entités simplifiées corrigé** — Ouvrir l'écran *Entités simplifiées* ne fait plus planter le jeu. (Minecraft 1.21.8 et antérieures.)
- **Créatures présentes dès votre arrivée** — Les créatures déjà autour de vous quand vous rejoignez un monde apparaissent maintenant elles aussi à l'horizon, et plus seulement celles rencontrées ensuite.

## 0.4.2 — 2026-10-12

### Corrections
- **Créatures stables en s'éloignant** — Une créature qui sort de votre distance d'affichage ne disparaît plus un instant et ne se tourne plus dans une autre direction.
- **Créatures entièrement cachées par les collines** — Les vêtements d'un villageois, un objet tenu en main ou l'enveloppe d'un slime ne traversent plus les collines de Voxy ou de Distant Horizons quand le reste de la créature est caché. (Minecraft 1.21.9 et plus, avec Distant Horizons, ou avec Voxy et des shaders.)

## 0.4.1 — 2026-10-11

### Corrections
- **Créatures bien éclairées avec les shaders** — Les créatures lointaines en images simplifiées sont maintenant éclairées par le soleil comme les modèles complets, au lieu d'être trop sombres avec les packs de shaders d'Iris comme Photon ou Complementary.
- **Ombres du terrain corrigées** — Les créatures lointaines ne portent plus l'ombre du terrain situé derrière elles, et l'eau de Voxy s'affiche normalement. (Photon avec Voxy.)
- **Créatures bien cachées par les collines** — Les créatures lointaines ne traversent plus les collines de Voxy ou de Distant Horizons. (Minecraft 26.1 ; Minecraft 26.2 et plus avec des shaders, anciennes versions d'Iris comprises ; Minecraft 26.3 avec Iris installé.)
- **Compatibilité avec Voxy 0.2.18** — Le mod fonctionne de nouveau avec Voxy 0.2.18 : les créatures lointaines se tiennent sur son terrain et ne traversent plus ses collines.
- **Créatures cachées par les bonnes collines avec Distant Horizons** — Les créatures lointaines ne sont plus cachées par des collines qui ne se trouvent pas devant elles. (Distant Horizons avec l'upscaling TAAU de Photon.)

## 0.4.0 — 2026-10-10

### Nouveautés
- **Premier scan automatique** — La première fois que vous entrez dans un monde solo, Living Horizon recherche aussitôt les créatures dans un rayon de 32 chunks, pour que l'horizon soit vivant dès le départ. Le rayon du scan se règle maintenant en chunks, comme la distance d'affichage.
- **Réglages d'animation** — Deux nouveaux curseurs arrêtent l'animation des créatures lointaines trop petites à l'écran ou trop éloignées, pour gagner en performances.
- **Préréglages de qualité** — Bas, Normal, Élevé et Ultra règlent en un clic combien de créatures lointaines et d'oiseaux vous voyez, et jusqu'où. Élevé et Ultra sont destinés aux ordinateurs puissants.

### Corrections
- **Créatures qui gardent leurs couleurs** — Sans shaders, les créatures lointaines ne deviennent plus noires par moments, notamment en vol.

## 0.3.2 — 2026-10-09

### Corrections
- **Créatures cachées par les bonnes collines avec Photon** — Avec Voxy et l'upscaling TAAU de Photon, les créatures lointaines sont de nouveau cachées par les bonnes collines.

## 0.3.1 — 2026-10-08

### Corrections
- **Collines prises en compte sur les anciennes versions** — Les créatures lointaines se cachent maintenant derrière les collines de Voxy et de Distant Horizons, comme sur les versions récentes, au lieu de les traverser. (Minecraft 1.20 à 1.21.4.)
- **Anciennes versions de Distant Horizons prises en charge** — Le mod fonctionne maintenant avec Distant Horizons 2.3 et plus, et plus seulement avec la dernière version.

## 0.3.0 — 2026-10-07

### Nouveautés
- **Compatibilité Vulkan** — Avec le moteur de rendu Vulkan du jeu, les créatures lointaines se cachent aussi derrière les collines, y compris celles de Distant Horizons.

### Corrections
- **Créatures visibles devant le terrain de Distant Horizons** — Sans shaders, les créatures lointaines ne disparaissent plus dans le terrain de Distant Horizons.
- **Plus de traînées en bordure de la distance d'affichage** — Les traînées qui apparaissaient là où s'arrête la distance d'affichage normale ont disparu. (Distant Horizons.)

## 0.2.0 — 2026-10-07

### Nouveautés
- **Créatures lointaines** — Les animaux, villageois et golems restent vivants à l'horizon, au-delà de votre distance d'affichage : ils broutent et se promènent.
- **Joueurs lointains** — Les autres joueurs continuent de marcher au loin, avec leur skin, leur armure et leur monture. Les joueurs qui se déconnectent restent endormis là où ils sont partis.
- **Oiseaux** — Des nuées d'oiseaux, des oies en V, des goélands sur la côte et des chauves-souris la nuit animent le ciel.
- **Compatibilité Distant Horizons** — Living Horizon fonctionne avec Distant Horizons comme avec Voxy.
- **Créatures cachées derrière les collines** — Les créatures lointaines situées derrière une colline ne sont pas dessinées, pour garder le jeu fluide.
- **Images simplifiées au loin** — Très loin, les créatures et les joueurs peuvent être affichés en images simplifiées, bien plus légères à afficher quand ils sont nombreux. Cette option est désactivée par défaut.
- **Scan des alentours** — En solo, un scan lit les créatures des chunks autour de vous pour les faire apparaître tout de suite à l'horizon, sans avoir à les croiser d'abord.
- **Écran de réglages** — Un bouton *Living Horizon...* dans le menu Options ouvre les réglages du mod, avec le monde toujours visible derrière, et un bouton permet de revenir aux valeurs par défaut.
- **Quilt, NeoForge et Forge** — Living Horizon fonctionne aussi sur Quilt, NeoForge et Forge, de Minecraft 1.20 à 26.3.
- **Logo du mod** — Living Horizon a maintenant un logo dans la liste des mods et dans celle des data packs.
