# Living Horizon — Registro de alterações

## Próxima versão

## 0.24.0 — 2026-12-27

### Servidor

#### Adições
- Adicionados os jogadores offline à Barra Localizadora dos jogadores com o mod. Os donos de servidores podem desativar isso com `offlineInLocatorBar` em `config/livinghorizon-server.json`, e ninguém é apontado onde a regra de jogo da Barra Localizadora está desativada. (Minecraft 1.21.6 e posteriores.) (#572)

#### Correções
- Corrigido o problema em que jogadores que acabaram de morrer apareciam em pé onde caíram até renascerem. (#548)
- Corrigido o problema em que raposas, sapos, lobos, vacas, porcos e galinhas distantes compartilhados pelo servidor apareciam com a aparência comum em vez da aparência do seu bioma. (#571)

### Cliente

#### Adições
- Adicionada a opção *Aparição gradual*: as criaturas distantes aparecem e somem aos poucos, em vez de uma só vez, quando entram na distância em que são mostradas ou saem dela. Ativada por padrão, em *Geral*, para as criaturas simplificadas; pela luneta, elas ainda aparecem de uma só vez. (#573)
- Adicionado o suporte ao Minecraft 26.4.1, no Fabric, no NeoForge e no Forge. (#555)
- Adicionados os jogadores offline mais próximos à Barra Localizadora, com um anel vazado onde os online são um ponto cheio, e *Offline na barra* para tirá-los. A barra agora aparece mesmo sem mais ninguém online. Em um servidor sem o mod, ou com uma versão mais antiga, eles só aparecem quando a barra já está visível. (Minecraft 1.21.6 e posteriores.) (#572)
- Adicionado o seu FPS no canto dos ajustes do mod, para ver quanto custa cada um. (#558)
- Adicionado *FPS desejado*, desativado por padrão: escolha um FPS, e o mod desenha mais criaturas, entidades, jogadores e aves distantes, e mais longe, enquanto o jogo aguentar, e menos quando ficar mais lento. Os ajustes mostram isso ao vivo, e os seus voltam assim que você o desativa. (#558)
- Adicionada a memória de vídeo que resta na sua placa de vídeo, sempre visível acima das configurações, com o que as imagens simplificadas ocupam mais ou menos com as configurações escolhidas, e um erro quando ela está cheia ou quando estas configurações podem ocupar mais do que resta. Nem toda placa de vídeo informa quanto está livre. (#558)
- Adicionada uma mensagem de boas-vindas na primeira vez que você abre os ajustes do mod, com um link para o servidor do Discord, para tirar uma dúvida, relatar um problema ou ajudar a melhorar o mod. (#537)

#### Mudanças
- Grandes multidões de criaturas distantes ocupam bem menos tempo do jogo, estejam elas fora da visão, escondidas atrás das colinas ou paradas. Com *Criaturas adivinhadas* ativado e uma *Distância das criaturas* grande, o jogo também não dá mais uma pequena travada a cada segundo. (#531)
- As criaturas adivinhadas agora têm a aparência do bioma em que estão: raposas, sapos, lobos (Minecraft 1.20.6 e posteriores), vacas, porcos e galinhas (Minecraft 1.21.5 e posteriores). (#571)
- As criaturas adivinhadas agora andam até as criaturas verdadeiras quando você se aproxima, em vez de sumir quando as verdadeiras aparecem. Quando há mais delas do que criaturas verdadeiras, as que sobram se juntam às criaturas verdadeiras da mesma espécie que estão por perto, ou somem. (#571)
- *Pular criaturas ocultas* pesa menos nos FPS, principalmente sem Voxy, Distant Horizons ou outro mod de terreno distante. (Com OpenGL.) (#549)
- A tela *Imagens simplificadas* tem uma nova aparência: procure uma figura, gire-a com o mouse para vê-la de qualquer lado e veja cada uma das suas imagens. Ela também abre em *Opções de depuração*. (#558)
- Olhar por uma luneta não faz mais as criaturas distantes voltarem ao modelo 3D completo: *Distância de simplificação* e *Tamanho de simplificação* agora valem ali como em qualquer outro caso. (#565)
- A memória de vídeo das imagens simplificadas agora acompanha o que sua placa de vídeo tem livre, e uma parte é devolvida quando começa a faltar. Desative *Memória de imagens automática* para ajustá-la você mesmo; os valores que você já tinha mudado são mantidos. (#558)

#### Correções
- Corrigido o problema em que barcos distantes eram desenhados uma vez para cada jogador a bordo, ou giravam quando um jogador a bordo olhava ao redor. (#548)
- Corrigido o problema em que uma cópia em pé de uma criatura aparecia por um instante perto de onde ela tinha acabado de morrer. (#548)
- Corrigido *Adivinhar criaturas* que nunca terminava em um servidor que compartilha a semente, sem mais criaturas adivinhadas até entrar de novo. (#571)
- Corrigidas as criaturas distantes que flutuavam no céu onde o terreno ainda não foi carregado, dentro da distância de renderização. (#571)
- Corrigido o problema em que criaturas além de *Distância das criaturas* ainda eram desenhadas como imagens simplificadas enquanto o servidor as enviava. (#573)
- Corrigido o problema em que criaturas distantes apareciam como modelos 3D completos enquanto suas imagens simplificadas eram criadas, o que deixava o jogo lento com milhares delas, com ou sem shaders. Agora elas aparecem quando a imagem está pronta. (#565)
- Corrigido o problema em que criaturas andando em imagens octaédricas pareciam esticadas ou cortadas a cada passo vistas de cima, com *Imagens animadas* ligado. O andar delas ocupa um pouco mais de memória de vídeo. (#532)
- Corrigido: *Distância das criaturas* e *Máx. de criaturas* não mostravam mais criaturas até fechar os ajustes, em um jogador. (#558)
- Corrigido o problema em que os olhos dos endermen pareciam maiores e mais brilhantes nas imagens octaédricas do que em seus modelos 3D. (Sem shaders.) (#544)
- Corrigida uma borda escura ao redor de slimes e de outras partes translúcidas das imagens simplificadas. (#544)
- Corrigido o problema em que as imagens simplificadas de aldeões distantes às vezes perdiam as roupas do seu bioma ou da sua profissão. (Minecraft 1.21.9 e posteriores.) (#514)
- Corrigido o problema em que olhar por uma luneta fazia desenhar milhares de criaturas distantes ao redor do que ela mostra, o que deixava o jogo lento. (#565)
- Mais correções e melhorias.

#### Compatibilidade
- **Pacotes de shaders**: Corrigido o problema em que criaturas distantes ainda mantinham o modelo 3D quando havia milhares à vista com *Criaturas simplificadas* em *Octaédrico*. As imagens delas agora podem ficar um pouco menos nítidas nessas multidões e ocupar até 256 MB de memória de vídeo. (#565)
- **Distant Horizons**: Adicionado suporte à versão 3.5 e à sua distância de renderização muito maior: com *Só sobre terreno* ativado, as criaturas distantes não ficam mais escondidas nas terras distantes que ele mostra com poucos detalhes. (#563)
- **Distant Horizons**: Corrigido o problema em que as criaturas distantes sumiam na frente do terreno dele, sem shaders e com *Ocultar atrás do relevo* ativado. (Minecraft 26.2 e anteriores.) (#563)
- **Distant Horizons**: Corrigido o problema em que as criaturas distantes às vezes demoravam a aparecer ou a começar a andar. (Distant Horizons 2.4 a 3.2.) (#563)
- **Distant Horizons**: Corrigido o problema em que as criaturas distantes apareciam através das colinas dele com as versões 3.0 a 3.2. (Minecraft 26.1.) (#563)
- **Distant Horizons**: Corrigido o problema em que as criaturas distantes ficavam sem a névoa dele, nítidas sobre o terreno enevoado. (Minecraft 1.21.3 a 1.21.11.) (#563)
- **Distant Horizons**: Corrigido o problema em que todas as criaturas distantes sumiam, com *Só sobre terreno* ativado, quando ele é atualizado para uma versão que o Living Horizon ainda não consegue ler. O mesmo com Voxy, Lodistance, Farfield, Far View e Ecstatic. (#563, #569)
- **Voxy e Distant Horizons**: Adicionadas criaturas adivinhadas em servidores sem o mod, ou que não compartilham a semente, de acordo com os biomas do terreno distante. Elas combinam com o lugar, mas não são as criaturas reais do servidor. (#571)
- **Distant Horizons**: Corrigidas as gaivotas ausentes dos litorais distantes. (#571)
- **Forge**: Adicionado também o suporte ao Minecraft 26.4. (#555)
- **Ixeris**: Corrigido o problema em que as imagens simplificadas de criaturas distantes apareciam totalmente vermelhas. (Minecraft 26.3 e posteriores.) (#514)
- **Pacotes de shaders**: Corrigido o problema em que as imagens octaédricas de criaturas distantes pareciam mais claras e planas que seus modelos 3D, principalmente de dia, e seus olhos brilhantes se apagavam à noite. (Minecraft 1.21.6 e posteriores.) (#544)
- **Small Ships**: Corrigido o problema em que navios distantes com jogadores a bordo eram desenhados várias vezes, fora do lugar ou virados para o lado errado. (#548)
- **Voxy**: Corrigido o problema em que as criaturas distantes nunca apareciam além da distância de renderização com as versões mais antigas dele. (Voxy 0.2.6 e anteriores.) (#569)
- **Voxy**: Corrigido o problema em que o jogo congelava para sempre quando você desativa o Voxy nas configurações dele, ou o recarrega com `/voxy reload`, dentro de um mundo. (#569)

## 0.23.0 — 2026-12-25

### Cliente

#### Adições
- Hmm… alguma coisa acabou de cruzar o céu noturno? 😉

## 0.22.1 — 2026-12-23

### Cliente

#### Mudanças
- As imagens simplificadas de criaturas distantes ficam prontas mais cedo, principalmente com Vulkan. (#554)

#### Correções
- Corrigido um travamento quando criaturas que brilham, como blazes, são desenhadas ao longe como imagens simplificadas, em mundos com muitas criaturas diferentes. (#545)
- Mais correções e melhorias.

#### Compatibilidade
- **Pacotes de shaders**: Corrigido o problema em que criaturas distantes mantinham o modelo 3D quando havia muitas à vista com *Criaturas simplificadas* em *Octaédrico*. (#554)

## 0.22.0 — 2026-12-20

Suporte ao Minecraft 26.4, um modo de simplificação para cada tipo de figura, e imagens simplificadas mais leves e mais nítidas.

### Servidor

#### Mudanças
- A atualização completa que o servidor envia a cada cinco segundos agora é distribuída ao longo desses segundos, alguns jogadores por vez, então servidores cheios travam menos. (#481)

#### Correções
- Corrigidos os picos de lag a cada poucos segundos em servidores com muitas criaturas, e a cada minuto ao salvar o que eles compartilham. Os servidores também iniciam mais rápido: os jogadores que o mundo tinha antes do mod são lidos só na primeira vez. (#212)

### Cliente

#### Adições
- Adicionado o suporte ao Minecraft 26.4, no Fabric e no NeoForge, com os ajustes também nas configurações de vídeo do Sodium. Forge e Quilt ainda não são suportados nesta versão. (#369)
- Adicionado o impacto no desempenho de cada ajuste de *Simplificação* à sua dica, de *Baixo* a *Alto*, como o Sodium faz com os seus, para facilitar a escolha do que reduzir num computador menos potente. (#444)

#### Mudanças
- As imagens octaédricas agora ocupam muito menos memória de vídeo, sem nenhuma mudança visível, mesmo com pacotes de recursos de muitas cores, então muitas mais cabem em *Memória de imagens de criaturas* e *Memória de imagens de jogadores*. (#464)
- *Criaturas simplificadas*, *Entidades simplificadas* e *Jogadores simplificados* agora escolhem cada um entre *Não*, *Clássico* e *Octaédrico*, e *Aves simplificadas* entre *Não* e *Clássico*: as criaturas podem manter imagens octaédricas enquanto os jogadores usam as clássicas. O botão separado *Modo octaédrico* deixa de existir; suas escolhas atuais são mantidas. (#444)

#### Correções
- Corrigido o problema em que as imagens simplificadas às vezes mostravam pedaços de outra criatura, como um blaze com partes de uma vaca. (Minecraft 1.20.1 a 1.21.5.) (#493)
- Corrigido o problema em que criaturas distantes piscavam quando uma colina as escondia quase por inteiro. (#529)
- Corrigido o problema em que criaturas distantes sumiam e voltavam sem parar, mesmo com você parado, em mundos onde você encontrou muitas criaturas. (#529)
- Corrigido o problema em que criaturas sumiam por um instante perto da *Distância de simplificação* ao passarem da imagem simplificada de volta para o modelo. (#501)
- Corrigido o problema em que criaturas distantes corriam para o lugar delas quando você se aproximava em um jogador: agora elas vão andando. (#529)
- Corrigido o problema em que criaturas sumiam na borda de uma distância de renderização curta e voltavam em outro lugar quando você ia e vinha. (#529)
- Corrigido o problema em que as imagens octaédricas pareciam mais finas e borradas que os modelos, principalmente de frente: um cavalo ou uma galinha vistos de frente não se reduzem mais a uma tira fina, e os olhos de um aldeão ou o focinho de um porco ficam tão nítidos quanto nas imagens clássicas. (#464)
- Corrigido o problema em que criaturas distantes ficavam como modelos 3D completos depois que a *Memória de imagens de criaturas* enchia, após mudar *Mapa de normais* ou *Grade octaédrica*, ativar ou desativar um pacote de shaders, trocar o modo de simplificação ou encontrar um novo tipo de criatura. (#464)
- Corrigido o problema em que as imagens simplificadas de blazes e serenos, e os olhos das aranhas e dos endermen, se apagavam na noite em vez de brilharem como as próprias criaturas, com ou sem shaders. (#492)
- Corrigido o problema em que as imagens simplificadas das criaturas e dos jogadores distantes nunca voltavam após a troca do pacote de recursos com o Vulkan, até você reiniciar o jogo. (Minecraft 26.2 e posteriores.) (#494)
- Mais correções e melhorias.

#### Compatibilidade
- **Book of Dragons**: Corrigido o problema em que dragões distantes apareciam através das colinas do Voxy e do Distant Horizons. (Forge 1.20.1 e NeoForge 1.21.1.) (#443)
- **Alex's Mobs**: Corrigido o problema em que anacondas, serpentes de ossos, centopeias das cavernas e vermes do vazio mostravam só a cabeça ou se desfaziam ao longe, com cada parte saindo andando sozinha; elas mantêm o corpo inteiro, com as próprias cores, e ficam onde foram vistas pela última vez. (#435)
- **Cobblemon**: Corrigido o problema em que Pokémon distantes viravam outro Pokémon aleatório ao sair de vista; agora mantêm a espécie, a forma e as cores brilhantes. (#432)
- **Distant Horizons**: Mais leve para os FPS junto com ele: no Minecraft 26.3, esconder as criaturas atrás das colinas dele e mantê-las fora do esmaecimento dele agora só afeta a parte da tela onde elas estão. (#438)
- **Distant Horizons**: Corrigida uma borda brusca, mais visível na água, onde o terreno do jogo encontra o dele: os dois voltam a se misturar suavemente. (Minecraft 26.3 e posteriores, sem pacote de shaders.) (#530)
- **Farfield**: Adicionado o suporte. As criaturas distantes aparecem sobre o terreno distante dele e andam sobre o seu solo em vez de sumirem além da distância de renderização, e as criaturas e os jogadores distantes se escondem atrás das suas colinas como atrás de qualquer outra. (Sem shaders.) (#451)
- **Pacotes de shaders**: As imagens octaédricas agora giram suavemente quando você anda ao redor delas, como sem shaders, em vez de pular de uma imagem para outra, e mantêm o sombreamento do modelo, então *Iluminação de shaders* não as muda mais. (#501)
- **Quark**: Corrigido o problema em que as imagens simplificadas de vacas, porcos e galinhas distantes usavam todas a textura variada da primeira retratada; o mesmo vale para qualquer outro mod que dê a cada criatura uma textura própria. (#431)
- **Distant Horizons com Iris**: Corrigido o problema em que criaturas distantes apareciam através das colinas dele com um pacote de shaders. (Minecraft 26.3, com o Iris 1.12.) (#484)

## 0.21.1 — 2026-12-18

### Cliente

#### Correções
- Corrigido o problema em que as criaturas distantes atrás de colinas e construções voltavam a ser desenhadas por um instante quando você gira a câmera rápido ou se move, com *Pular criaturas ocultas* ativado, o que custava quadros à toa. (#520)
- Mais correções e melhorias.

#### Compatibilidade
- **Distant Horizons**: Corrigido o problema em que *Pular criaturas ocultas* desenhava à toa todas as criaturas atrás das colinas dele; os FPS que elas custavam estão de volta. (Minecraft 26.3 com OpenGL, sem shaders.) (#520)
- **Distant Horizons**: Corrigido o problema em que a água perto da borda da distância de renderização piscava contra a água dele. (Minecraft 26.3, sem o Iris.) (#520)

## 0.21.0 — 2026-12-16

### Cliente

#### Correções
- Corrigido o problema em que cópias de criaturas distantes ficavam congeladas no lugar para sempre, fazendo sua animação, mesmo bem ao lado da criatura verdadeira, num mundo explorado há um tempo ou num servidor que compartilha muitas criaturas. (#503)
- Corrigido o problema em que criaturas adivinhadas ficavam em duas ou três exatamente no mesmo lugar, ou bem em cima da criatura verdadeira em terras exploradas desde então, por exemplo depois de uma viagem a outra dimensão. (#503)
- Corrigido o problema em que uma criatura que outro mod substituía ou deixava fora do mundo ficava desenhada para sempre ao longe, ao lado da verdadeira, mesmo depois de *Esquecer tudo*. (#503)
- Mais correções e melhorias.

## 0.20.1 — 2026-12-15

### Cliente

#### Compatibilidade
- **Hybrid Aquatic e outros mods**: Corrigido o travamento quando um jogador sentado ou montado ao longe entra no campo de visão. (Minecraft 1.20.1 a 1.21.1.) (#465)

## 0.20.0 — 2026-12-06

Imagens simplificadas refeitas do zero com o Modo octaédrico, e grandes multidões de criaturas distantes muito mais leves para os seus FPS.

### Cliente

#### Adições
- Apresentamos o Modo octaédrico! Criaturas e entidades distantes são retratadas de todos os lados e de cima, então as imagens simplificadas delas não pulam mais de um ângulo para outro e ficam certas vistas de um morro ou de uma torre. *Ajustes octaédricos...* define quantas imagens são tiradas; experimental, ativado por padrão, e usa mais memória de vídeo. (#388)
- Adicionadas imagens simplificadas dos jogadores distantes agachados, nadando, sentados e deitados, para que um jogador distante mantenha a forma certa em vez de virar uma imagem em pé (*Posturas dos jogadores*, ativado por padrão; desative para economizar memória de vídeo). (Minecraft 1.21.2 e posteriores.) (#414)
- Adicionados endermen nas ilhas distantes do End com *Criaturas adivinhadas* ativado: uma suposição, não a posição real deles. (#386)
- Adicionado um botão *Filtro* em *Criaturas e entidades distantes* que lista uma categoria de criaturas (hostis, amigáveis, aquáticas ou outras), e *Ocultar todas* então esconde todas com um clique, incluindo peixes e lulas de outros mods. (#385)
- Adicionada uma tela para acompanhar *Adivinhar criaturas* e *Buscar criaturas*: uma cerca no mundo mostra os chunks feitos conforme avança, e *Parar* interrompe a qualquer momento. *Iniciar* fica cinza quando todos os chunks já foram adivinhados, e um novo palpite pula os chunks feitos antes. (#389)

#### Mudanças
- As imagens simplificadas são preparadas muito mais rápido e, em grande parte, ao lado do jogo, as mais próximas e à vista primeiro, para travadas mais curtas (mais rápido no Minecraft 1.21.11 e posteriores); uma mensagem no chat avisa da primeira vez, e as criaturas não aparecem mais como modelos completos enquanto esperam. (#388, #414)
- Grandes multidões de criaturas distantes custam menos a cada quadro, e escolher quais desenhar não trava mais o jogo por alguns milissegundos a cada segundo. (#406, #415)
- Os jogadores offline que descansam ao seu redor ocupam cerca da metade do tempo do jogo. (#415)
- Cada predefinição agora ativa o *Modo octaédrico* e simplifica as criaturas a partir de 24 blocos (Batata) até 64 (Ultra), incluindo as que o próprio jogo desenha perto de você; ajustes personalizados mantêm os seus próprios valores. (#388)
- Pela luneta, criaturas e entidades distantes mantêm o modelo completo enquanto parecerem grandes na tela; só as muito pequenas ainda são simplificadas. (#414)
- *Prévia das imagens* agora se chama *Imagens simplificadas*: cada criatura e entidade gira no próprio cartão, indica se suas imagens são octaédricas ou clássicas, e um clique mostra todas as imagens feitas para ela. (#388)
- A nuvem de fumaça quando uma criatura distante não está mais lá agora vem desativada por padrão; ative *Fumaça ao sumir* nas configurações *Avançadas* das criaturas para tê-la de volta. (#392)

#### Correções
- Corrigido o problema em que pássaros flutuavam meio bloco acima de lajes e escadas. (#422)
- Corrigido o problema em que gigantes, cavalos e outras criaturas grandes voltavam a modelos completos além da *Distância de simplificação*, de perto ou com um *Tamanho mínimo* aumentado. (#388)
- Corrigido o problema em que lhamas de mercador e outras criaturas presas por um laço sumiam além da distância de renderização. (Minecraft 1.21.5 e posteriores.) (#395)
- Corrigido o problema em que as criaturas que o jogo desenha ao seu redor ficavam esperando a imagem simplificada quando você se vira. (#414)
- Corrigido o problema em que clicar numa criatura em *Parada* em *Criaturas e entidades distantes* a colocava de volta em *Passeando* em vez de ocultá-la. (Minecraft 1.21.10 e anteriores.) (#385)
- Corrigido o problema em que as abas *Criaturas* e *Entidades* de *Criaturas e entidades distantes* apareciam como texto simples em vez de botões. (Minecraft 1.20.1.) (#385)
- Mais correções e melhorias.

#### Compatibilidade
- **Distant Horizons**: Corrigido o problema em que criaturas no terreno distante dele ficavam ocultas como se estivessem sobre o vazio com *Só sobre terreno*, onde ele guarda as terras com menos detalhe. (#387)
- **Voxy e Distant Horizons**: Corrigido o problema em que criaturas adivinhadas ficavam muito tempo invisíveis enquanto você explora novas terras, também pela luneta; onde o terreno deles já apareceu uma vez, as criaturas agora surgem na hora, inclusive nas sessões seguintes. (#387)
- **Forge**: Corrigido o problema em que o mod não fazia nada: um aviso ao iniciar o jogo, menus mostrando chaves brutas e, a partir do Minecraft 1.21.6, nenhuma criatura ou jogador distante. (Minecraft 1.20.4 e posteriores.) (#391)
- **Forge e NeoForge**: Corrigido o problema em que o botão *Living Horizon...* se sobrepunha a *Concluído* na tela de *Opções* ao voltar de um dos menus dela. (#376)
- **Pacotes de shaders**: O Modo octaédrico mostra a imagem mais próxima, iluminada pelo pacote. (#388)
- **Placas de vídeo NVIDIA**: Corrigido o problema em que *Pular criaturas ocultas* passava para um jeito bem mais lento de esconder as criaturas atrás do terreno, o que custava muitos quadros com centenas de criaturas distantes. (Minecraft 26.3.) (#414)

## 0.19.0 — 2026-11-28

Imagens simplificadas que continuam andando, jogadores offline na lista de jogadores e uma nova predefinição *Batata* para os computadores mais fracos.

### Servidor

#### Adições
- Adicionados os jogadores offline à lista de jogadores (Tab) dos jogadores com o mod. Os donos de servidores podem limitar essa lista aos jogadores online com `offlineInTabList` em `config/livinghorizon-server.json`; jogadores com uma versão mais antiga do mod sempre os mostram. (#361)

### Cliente

#### Adições
- Apresentamos as imagens simplificadas animadas! Criaturas, jogadores e entidades distantes desenhados como imagens simplificadas agora andam, cavalgam com as patas da montaria em movimento e remam em seus botes, em vez de deslizarem congelados numa única pose. Cada um que se move ocupa o triplo de memória de vídeo para suas imagens; *Distância das imagens animadas* define até onde eles continuam se movendo, *Imagens animadas* desativa isso e *Prévia das imagens...* mostra quais estão animados. (#353)
- Adicionados os jogadores que saíram à lista de jogadores (Tab), depois dos online, com a cabeça e o nome em cinza, os últimos a sair primeiro. Desative com *Offline na lista*; mesmo sozinho em um mundo, a lista agora abre quando tem jogadores offline para mostrar. (#361)
- Adicionada a predefinição *Batata*, que coloca tudo no mínimo para os computadores mais fracos: quase todas as criaturas distantes passam a ser imagens simplificadas, que continuam andando, em vez de modelos completos. (#353)

#### Mudanças
- As configurações que raramente mudam agora ficam atrás de um botão *Avançado...* em cada seção, na tela do mod e na página dele nas configurações de vídeo do Sodium, e as *Opções de depuração* ficam só com as ferramentas para ver o que o mod faz. Nenhuma configuração muda de valor. (#378)
- Todas as versões do Minecraft e todos os loaders agora são publicados como beta, então aparecem no CurseForge e nos launchers que ocultam versões alfa. (#375)
- O (offline) após o nome acima dos jogadores offline agora pode ser ocultado com *Marca offline*, deixando só o nome deles. (#361)
- Os jogadores online distantes agora giram suavemente para o ângulo em que a imagem simplificada os mostra, como as criaturas, em vez de girar de uma vez quando a imagem assume, e cada figura leva os mesmos poucos blocos para girar, seja qual for a *Distância de simplificação*. (Minecraft 1.21.2 e posteriores para os jogadores online.) (#353)
- Uma criatura distante que você vê e que não está mais lá (morreu ou foi embora enquanto você estava longe) agora some na nuvem de fumaça do jogo em vez de sumir de repente, seguindo a configuração *Partículas* do jogo; os endermen, por sua vez, se teletransportam. (#377)

#### Correções
- Corrigido o problema em que criaturas gigantes de outros mods, como chefes cujo modelo é muito maior que a hitbox, sumiam ao longe assim que o centro delas saía da tela ou uma colina escondia os pés delas: agora aparecem sempre que uma parte delas está à vista. (#373)
- Corrigido o problema em que criaturas que surgem ao longe apareciam por um instante no ar antes de pular para o seu lugar. (#377)
- Mais correções e melhorias.

#### Compatibilidade
- **GeckoLib**: As criaturas de mods que o usam, como o Naturalist, agora aparecem à distância e como imagens simplificadas (*Criaturas simplificadas*) em vez de sumirem além da distância de renderização (Minecraft 1.21.2 a 1.21.8), e tocam sua animação de andar ao se mover em vez de deslizarem na pose de repouso (Minecraft 1.20.1 a 1.21.4). (#372)
- **Fresh Animations**: Corrigido o problema em que as imagens simplificadas das criaturas distantes ficavam inclinadas, de cabeça baixa ou numa pose diferente de um ângulo para outro: agora ficam retas, iguais de todos os lados, e mantêm a própria aparência dada pelo pacote, chifres incluídos, em vez de às vezes usarem a de outra criatura. (#353)
- **The Graveyard**: Corrigido o problema em que corvos, gralhas e pegas distantes andavam pelo chão: agora voam e batem as asas. (#372)
- **Useless Reptile**: Corrigido o problema em que os dragões distantes ficavam rígidos com as asas e as patas abertas: agora tocam suas animações. (Minecraft 1.21.11 e posteriores.) (#372)

## 0.18.1 — 2026-11-24

### Cliente

#### Compatibilidade
- **Entity Model Features**: Corrigido o problema em que jogadores e criaturas desenhados pelo Living Horizon andavam só com os braços e com as pernas paradas com um pacote de recursos que os anima: agora se movem como o pacote define, e jogadores offline sentados mantêm as pernas dobradas. (Minecraft 1.20.1 a 1.21.1.)
- **Entity Model Features e Fresh Animations**: Corrigido o problema em que axolotes, lulas e peixes distantes ficavam deitados de lado, se debatendo como se estivessem fora d'água: agora nadam normalmente.
- **Epic Fight**: Corrigido o problema em que jogadores offline ficavam congelados numa única pose enquanto se movem: agora andam, sentam, dormem e cavalgam com as animações dele. (NeoForge, Minecraft 1.21.1, com Epic Fight 21.)
- **Entity Texture Features e Entity Model Features**: Corrigido o problema em que criaturas distantes perdiam as texturas do pacote, ou todas assumiam a textura e a pose de uma mesma outra criatura, como com o Fresh Animations. (Minecraft 1.20.1 a 1.21.8.)
- **Entity Texture Features**: Corrigido o problema em que as imagens simplificadas das criaturas distantes (*Criaturas simplificadas*) usavam todas a textura da primeira retratada com um pacote de texturas aleatórias de criaturas: cada uma agora mantém a própria.

## 0.18.0 — 2026-11-21

Aves renovadas: simplificadas por conta própria, muito mais leves para os seus FPS e espalhadas por toda a paisagem distante.

### Cliente

#### Adições
- Adicionado *Aves simplificadas* em *Desempenho*, ativado por padrão, que desenha as aves em 3D distantes como imagens simplificadas, como as criaturas. Ele funciona sozinho (as aves mantinham o modelo completo sempre que jogadores, criaturas e entidades distantes estavam todos desativados), e as aves pousadas agora trocam no tamanho que realmente ocupam na tela, em vez de continuarem modelos completos mais longe do que *Tamanho de simplificação* indica. (#356)

#### Mudanças
- As aves agora custam muito menos FPS: só voam onde você pode vê-las (sem o Voxy, o Distant Horizons ou outro mod de terreno distante, nenhuma é mantida além da distância de renderização, onde a névoa as escondia de qualquer forma), as imagens simplificadas delas são salvas entre partidas para que entrar num mundo não trave mais por vários segundos, e as aves em 3D e suas imagens dão menos trabalho para desenhar, com shaders também. (#356)

#### Correções
- Corrigido o problema em que aves apareciam através das colinas do terreno distante quando jogadores, criaturas e entidades distantes estavam todos desativados. (Com o Voxy, o Distant Horizons ou o Lodistance.) (#356)
- Corrigido o problema em que as aves só encontravam água, árvores, campos e litorais ao seu redor: agora os encontram no terreno do Voxy e do Distant Horizons além da sua distância de renderização, então bandos e aves marinhas se espalham por toda a paisagem. (#355)
- Corrigido o problema em que cópias de criaturas distantes ficavam escondidas por vários segundos quando você volta para perto delas: a cópia agora se apressa até onde está a criatura real, que assume mais cedo e sem saltos, e a cópia de uma criatura que não está mais lá some em menos de um segundo. (#346)
- Corrigido o problema em que criaturas sumiam de vez em servidores que só enviam as criaturas a poucas dezenas de blocos: as criaturas de que você se afasta agora continuam ao longe, e não só quando você se afastava rapidamente. (#346)
- Corrigido o problema em que criaturas pequenas como galinhas, gatos e lobos sumiam por alguns blocos antes de o Living Horizon assumir, com a *Distância das entidades* abaixo de 100%. (#346)
- Mais correções e melhorias.

#### Compatibilidade
- **Fresh Animations**: Corrigido o problema em que jogadores offline pareciam robôs voadores ou afundavam no chão ao andar com o modelo de jogador dele; agora se sentam direito em almofadas e tapetes. (#348)

## 0.17.0 — 2026-11-20

Um jogo mais fluido com milhares de criaturas distantes, fim dos engasgos regulares e uma opção para ocultar as criaturas subterrâneas.

### Servidor

#### Compatibilidade
- **Minecraft Comes Alive**: O servidor agora compartilha o visual que cada jogador escolheu nele assim que ele sai, então os jogadores com o mod veem os jogadores offline como o Minecraft Comes Alive os mostra, mesmo os que saíram antes de eles entrarem. (#341)

### Cliente

#### Adições
- Adicionado o registro de alterações no jogo em todos os idiomas para os quais o Living Horizon é traduzido, em vez de apenas inglês e francês. Ele segue o idioma do jogo e aparece em inglês para qualquer outro. (#340)
- Adicionada uma lista `hiddenMobs` em `config/livinghorizon.json` das criaturas que nunca são exibidas ao longe, por ID (`"minecraft:pig"`) ou para um mod inteiro (`"cobblemon:*"`), para que os modpacks possam compartilhar suas escolhas numa lista curta; as criaturas marcadas como *Oculta* em *Criaturas e entidades...* são adicionadas a ela. (#292)
- Adicionado *Ocultar subterrâneas*, desativado por padrão, que deixa de desenhar as criaturas distantes em cavernas, minas e porões, deixando o jogo mais leve e reservando o *Máx. de criaturas* para as que estão na superfície. Uma tecla, sem atribuição por padrão, liga e desliga o ajuste no jogo; o Nether e o End nunca são afetados. (#90)

#### Mudanças
- As criaturas de que o Living Horizon se lembra e os jogadores offline agora são salvos em segundo plano, em vez de fazer o jogo engasgar uma vez por minuto ou quando jogadores saem.
- Esconder as criaturas distantes atrás do terreno distante agora só trabalha na parte da tela onde elas estão, para um pouco mais de desempenho, principalmente em resoluções altas. (Minecraft 1.21.9 e posteriores, com o Voxy e shaders, o Distant Horizons ou o Lodistance.) (#199)
- Abrir um mundo ou entrar num servidor em que o Living Horizon se lembra de muitas criaturas não congela mais o jogo por um instante: elas aparecem assim que são lidas. (#335)
- Um carrinho de mina ainda em movimento quando sai da sua vista agora segue pelos trilhos, até onde o jogo o manteria andando, em vez de parar onde você o viu pela última vez; isso vale para os carrinhos de mina ativados em *Criaturas e entidades...*. (#120)
- Os monstros de outros mods que as versões anteriores à 0.13 ocultavam por padrão agora são exibidos ao longe como todas as outras criaturas; se você mesmo tinha desativado alguns, oculte-os de novo em *Criaturas e entidades...*. (#292)
- Entrar num servidor não congela mais o jogo por um instante quando há muitas criaturas distantes ou jogadores offline para exibir: eles aparecem ao longo dos primeiros segundos.
- Teletransportar-se, mudar de dimensão ou voar rápido com élitros não faz mais o jogo engasgar enquanto o Living Horizon guarda as muitas criaturas que você deixa para trás.
- Com milhares de criaturas distantes à vista, incluindo as adivinhadas, o Living Horizon agora gasta cerca de metade do tempo com elas a cada quadro, e menos para escolher quais exibir e mantê-las em movimento; isso faz mais diferença com valores altos de *Máx. de criaturas* ou de *Distância das criaturas*. (#323)

#### Correções
- Corrigido o problema em que os morcegos não se afastavam quando você anda na direção deles, e aves e morcegos em voo chegavam ao alcance da sua mão, onde você podia ficar no meio deles e atravessá-los com golpes. (#41)
- Corrigido o problema em que uma criatura que morreu fora da sua vista voltava a aparecer ao longe por alguns segundos. (Modo um jogador.) (#323)
- Corrigido o problema em que o dragão de Ender distante planava rígido com as asas paradas: agora bate as asas, voa de cabeça para a frente, curva o pescoço e a cauda nas curvas e voa em grandes círculos como o de verdade, e sempre mantém o seu modelo completo em vez de uma imagem simplificada. (#337)
- Corrigido o problema em que criaturas distantes sumiam de vez, ou por parte do caminho quando você volta até elas, depois que o jogador que hospeda um mundo em LAN diminui a sua *Distância das entidades*. (#283)
- Corrigido o problema em que criaturas distantes apareciam numa dimensão diferente daquela em que você as viu, como lulas flutuando no ar do Nether. (#344)
- Corrigido o problema em que criaturas dentro de um bote ou de um carrinho de mina sumiam ou saíam andando sozinhas ao longe: agora continuam sentadas dentro aonde quer que ele vá. (#120)
- Corrigido o problema em que um jogador offline que você empurra de uma beirada ficava parado no ar na borda em vez de cair. (#338)
- Corrigido o problema em que jogadores offline perto de você pulavam alguns blocos de volta para onde saíram quando a skin ou a roupa deles aparece: eles continuam de onde estão, com o novo visual. (#338)
- Corrigido o problema em que os outros jogadores online mantinham o modelo completo enquanto o jogo os exibe: agora viram imagens simplificadas além da *Distância de simplificação* ou abaixo do *Tamanho de simplificação*, como as criaturas, com *Jogadores simplificados* ativado, como vem por padrão. (#336)
- Mais correções e melhorias.

#### Compatibilidade
- **Ambient Birds**: Corrigido o problema em que as aves dele ficavam congeladas no céu além da sua distância de renderização: agora continuam voando, de asas abertas. (#251)
- **Lycanites Mobs**: Corrigido o problema em que criaturas distantes como o Jouste, o Krake ou o Bobeko sumiam ou apareciam através das colinas do Voxy ou do Distant Horizons: agora aparecem como imagens simplificadas e se escondem corretamente atrás das colinas. (Forge, Minecraft 1.20.1.) (#255)
- **Mac e placas de vídeo mais antigas**: Corrigido o travamento cerca de um segundo depois de entrar num mundo; as criaturas distantes continuam se escondendo atrás do terreno distante nesses casos, e *Pular criaturas ocultas* continua funcionando. (#334)
- **Minecraft Comes Alive**: Corrigido o problema em que jogadores offline apareciam com a skin comum em vez do modelo de aldeão ou de jogador personalizado que escolheram; para jogadores que saíram antes de você entrar, o mod também precisa estar no servidor. (#341)
- **Valkyrien Skies**: Corrigido o problema em que assentos, veículos e passageiros de uma nave flutuavam no lugar errado ao longe, longe da sua nave. (Minecraft 1.20.1.) (#255)

## 0.16.0 — 2026-11-05

Os jogadores offline ganham vida ao seu redor, e mais três mods de terreno distante são suportados: Lodistance, Far View e Ecstatic.

### Cliente

#### Adições
- Adicionada a possibilidade de tirar os jogadores offline do seu caminho andando contra eles; eles nunca empurram você de volta, já que só existem no seu jogo.
- Adicionados jogadores offline que pescam: perto da água, eles podem parar à beira da água para pescar um pouco, só um de cada vez no mesmo trecho de margem.
- Adicionados jogadores offline que se protegem da chuva: alguns vão se abrigar sob um telhado ou uma árvore ao seu alcance e esperam ali até a chuva passar, enquanto os outros seguem normalmente.
- Adicionados jogadores offline que se reúnem perto do fogo: ao anoitecer, eles ficam diante de uma fogueira ou de uma fornalha ao seu alcance, cada um no seu próprio lugar.
- Adicionados jogadores offline que conversam: dois próximos um do outro podem se aproximar e conversar um pouco, frente a frente, nunca mais de dois ao mesmo tempo e só uma conversa na mesma área.
- Adicionados jogadores offline que olham de volta para você: eles se viram para olhar para você quando você olha para eles de perto, e um que está de frente para você agacha quando você agacha.

#### Mudanças
- Os jogadores offline agora dormem numa cama ao seu alcance, ou ficam de pé, em vez de se deitarem no chão à noite.
- As imagens simplificadas dos botes e veículos altos, como os veleiros do Shippy Ships, agora são mais nítidas, e os maiores, como o galeão, também ganham uma, em vez de serem sempre desenhados como modelo completo, que pesa mais no desempenho.
- As criaturas e os jogadores distantes agora giram aos poucos até o ângulo em que a imagem simplificada os mostra conforme se aproximam da distância em que ela os substitui, em vez de virarem de uma vez na troca, então a passagem do modelo 3D para a imagem fica menos perceptível.

#### Correções
- Corrigido o problema em que os jogadores offline voltavam ao lugar onde saíram ou ficavam totalmente parados quando você se afasta: agora continuam passeando bem onde estão, e onde não há espaço para passear, dão alguns passos, se viram ou se sentam um pouco.
- Mais correções e melhorias.

#### Compatibilidade
- **Lodistance**: Adicionado o suporte. As criaturas e os jogadores distantes se escondem atrás do terreno distante dele como atrás de qualquer colina e se misturam à sua neblina, e as criaturas distantes andam sobre o seu solo, como com o Voxy e o Distant Horizons. (Minecraft 26.3, com OpenGL, sem shaders.)
- **Far View**: Adicionado o suporte. As criaturas distantes agora aparecem e andam sobre o terreno distante dele e se escondem atrás das suas colinas, em vez de ficarem ocultas além da distância de renderização, e as criaturas que ele desenha como caixas entre 128 blocos e a distância de renderização não aparecem mais duas vezes, uma sobre a outra. (Forge e NeoForge, Minecraft 1.20.1 a 1.21.4.)
- **Ecstatic**: Adicionado o suporte. As criaturas distantes agora aparecem sobre o terreno dele e andam sobre o seu solo em vez de sumirem além da distância de renderização, se escondem corretamente atrás das suas colinas, continuam visíveis à frente delas e se misturam à sua neblina. (NeoForge, Minecraft 1.21.1, modo um jogador; a neblina, sem shaders.)
- **Pacotes de shaders**: Adicionada a iluminação das imagens simplificadas pelos pacotes que leem mapas normais, como o Photon com *Normal Mapping* ativado: um lado ao sol e o outro à sombra, como os seus modelos 3D, em vez de parecerem chapadas e mais escuras. Essas imagens ocupam o dobro de memória de vídeo; o novo ajuste *Iluminação de shaders* desativa isso. (Minecraft 1.21.6 e posteriores.)
- **NeoForge**: As versões para Minecraft 1.21.4 e 1.21.11 agora são publicadas como beta, então aparecem no CurseForge e nos launchers que escondem as versões alfa.
- **Forge**: Corrigido o problema em que mirar num jogador offline não mostrava nada: agora mostra o nome dele e quando ele foi visto pela última vez. (Forge, Minecraft 1.20.1 a 1.20.4.)
- **Bobby**: Corrigido o problema em que criaturas distantes sumiam logo além da distância até onde o servidor as envia, sobre o terreno que o Bobby guarda, e jogadores distantes paravam de repente ao saírem dessa distância.
- **Shippy Ships**: Corrigido o problema em que o galeão sumia assim que saía da distância de renderização: agora continua visível ao longe, onde você o deixou, como os outros navios do mod.

## 0.15.0 — 2026-10-31

As criaturas adivinhadas preenchem as terras que ninguém explorou ainda, e os ajustes ganham valores digitados, uma prévia das distâncias no mundo e limites mais seguros.

### Servidor

#### Adições
- Adicionadas criaturas em terras inexploradas: o servidor mostra aos seus jogadores as criaturas que o mundo colocaria nas regiões que ninguém explorou ainda, até 512 blocos ao redor de cada um, por padrão. Elas são adivinhadas a partir da semente e podem ser diferentes, ou nem estar lá, quando você chegar; desative ou mude o alcance nos ajustes do servidor.
- Adicionado o compartilhamento da semente, desativado por padrão: o servidor pode compartilhar a semente do mundo com os jogadores que têm o mod, para que o próprio jogo deles adivinhe as criaturas em qualquer lugar, pela luneta ou com *Adivinhar criaturas*. Conhecer a semente revela tudo sobre o mundo.

#### Mudanças
- O servidor agora informa quais jogadores estão voando com élitros, para que sejam exibidos planando a longa distância.

### Cliente

#### Adições
- Apresentamos as criaturas adivinhadas! As regiões que ninguém explorou ainda não ficam mais vazias: o Living Horizon adivinha a partir da semente quais criaturas o mundo colocaria ali, até onde a *Distância das criaturas* alcança. É só uma suposição: elas podem ser diferentes, ou nem estar lá, quando você chegar. No modo um jogador e nos servidores com o mod; *Criaturas adivinhadas* as oculta.
- Adicionadas criaturas adivinhadas pela luneta: ela mostra as criaturas adivinhadas das áreas inexploradas onde quer que você mire, por mais longe que seja. Num servidor, ele precisa compartilhar a sua semente.
- Adicionado o botão *Adivinhar criaturas*, que mostra de uma vez as criaturas adivinhadas até 1.024 chunks ao seu redor e as guarda para as suas próximas sessões. Num servidor, ele precisa compartilhar a sua semente.
- Adicionados atalhos nos ajustes do mod para o Modrinth, o CurseForge, o Nexus Mods e o site oficial, além do Discord.
- Adicionados os valores digitados: os controles deslizantes que terminam em *Ilimitado* (quantidades máximas e distâncias de renderização) aceitam um valor digitado no teclado, mesmo além do último passo, e a página do Sodium também o mostra. Clique com o botão direito num controle deslizante para inserir um valor exato; as setas do teclado movem cada controle passo a passo.
- Adicionada uma prévia das distâncias: passar o cursor sobre um ajuste de distância ou alterá-lo mostra o limite dele diretamente no mundo, atrás do menu.

#### Mudanças
- A *Distância de simplificação* agora pode ser desativada: as criaturas, entidades, jogadores e aves só viram imagens simplificadas quando parecem pequenos o suficiente na tela.
- *Máx. de criaturas* agora vai até 4.000 antes de *Ilimitado*.
- *Ilimitado* agora fica na ponta direita dos controles deslizantes de distância de renderização, depois de 4.000 blocos, em vez da esquerda, então eles vão da distância mais curta à mais longa.
- O jogo agora pede confirmação antes de definir como *Ilimitado* uma quantidade de criaturas, entidades ou jogadores offline, ou uma distância de renderização, o que pode derrubar bastante o FPS ou até fazer o jogo travar. Na página do Sodium, a pergunta aparece com *Aplicar*.
- Nenhum ajuste é mais ilimitado por padrão: *Distância dos jogadores*, *Distância das animações* e *Distância das entidades* param em 4.000 blocos, as predefinições *Alta* e *Ultra* mostram no máximo 1.500 e 3.000 criaturas, a *Ultra* até 2.048 blocos, e os ajustes que estavam nos antigos valores padrão passam para os novos.
- Os jogadores distantes que voam com élitros agora aparecem com as asas abertas, numa pose de voo de verdade, em vez de correrem em pé no ar.
- As imagens simplificadas das criaturas não são mais refeitas quando um pacote de recursos é desativado e ativado de novo, e o carregamento dos recursos não congela mais o jogo enquanto eles são procurados.
- As criaturas muito grandes agora mantêm o seu modelo 3D completo enquanto ainda parecem grandes na tela, em vez de virarem uma imagem simplificada pixelada.

#### Correções
- Corrigido o problema em que criaturas distantes, incluindo as adivinhadas, ficavam ocultas no terreno distante como se não houvesse nada embaixo delas: por um tempo depois de abrir um mundo, entre milhares de criaturas adivinhadas, ou quando o Voxy ou o Distant Horizons demora a responder.
- Corrigido o problema em que um jogador que saiu no meio da água perdia o bote quando você se afasta: ele o mantém de perto e de longe, e da próxima vez que você jogar.
- Corrigido o problema em que um jogador que saiu em pleno ar, planando com élitros ou caindo, voltava para lá quando você se afasta: ele descansa no chão abaixo dele, e com o Voxy ou o Distant Horizons antes mesmo de você se aproximar.
- Corrigido o problema em que criaturas distantes além da *Distância das animações*, ou menores que o *Tam. mín. animado*, deslizavam para a frente e para trás com as patas imóveis, tremendo: elas ficam paradas onde estão, e voltam a andar de onde pararam quando ficam perto o bastante de novo.
- Mais correções e melhorias.

#### Compatibilidade
- **Distant Horizons**: Corrigido o problema em que criaturas distantes se destacavam nitidamente na paisagem com neblina dele: agora recebem a mesma neblina que o terreno dele e desaparecem aos poucos com ele. (Sem shaders.)
- **Ice and Fire**: Os dragões, anfiteras e hipogrifos agora têm imagens simplificadas vistas de baixo e de cima, como os espectros e os aviões, então ficam certos quando voam sobre você ou quando você os olha do alto. Corrigido o problema em que dragões distantes apareciam como um close das patas ou de uma asa: agora têm imagens inteiras, no seu tamanho real, dragões de idades diferentes não dividem mais a mesma, e as serpentes marinhas mantêm o seu modelo 3D em vez de uma imagem cortada.

## 0.14.0 — 2026-10-29

Botes, veículos e manequins ganham ajustes e imagens simplificadas próprios, e o registro de alterações agora está no jogo.

### Cliente

#### Adições
- Adicionados os veículos de outros mods, como os aviões do Immersive Aircraft: eles agora continuam visíveis além da distância de renderização, onde foram deixados, assim como os botes. Os veículos que você monta sem conduzir, como os carrinhos de mina, vêm desativados por padrão e podem ser ativados em *Criaturas e entidades...*.
- Adicionados ajustes próprios para botes, veículos e manequins, separados dos das criaturas: se são exibidos, quantos e até que distância. A distância de renderização deles é ilimitada por padrão.
- Adicionada a simplificação separada para criaturas e entidades: *Entidades simplificadas* agora são duas opções, *Criaturas simplificadas* e *Entidades simplificadas*. Botes, veículos e manequins agora também podem virar imagens simplificadas ao longe, inclusive vistos de cima ou de baixo; *Jogadores simplificados* agora é independente, e a tela das imagens agora se chama *Prévia das imagens...*, com uma aba para as entidades.
- Adicionado um registro de alterações no jogo: um novo botão nos ajustes do mod, também na página do Sodium, mostra o que mudou em cada versão sem sair do jogo.

#### Mudanças
- Entrar num servidor sem o Living Horizon, ou com uma versão antiga ou nova demais, agora mostra uma mensagem no chat avisando que os jogadores distantes não serão exibidos ali. Ela não aparece se *Mostrar jogadores* estiver desativado.
- A tela *Criaturas e entidades...* agora separa as criaturas e as outras entidades em duas abas; os botes e veículos ali são simplesmente exibidos ou ocultos.
- Exibir ou ocultar um tipo em *Criaturas e entidades...* agora tem efeito imediato no mundo atrás do menu, sem fechá-lo.
- Os ajustes de *Criaturas e entidades distantes* agora são divididos em três partes: *Gerais*, *Criaturas* e *Entidades*.
- Com *Jogadores simplificados*, um jogador distante num bote, num carrinho de mina ou num avião, ou montado num ghast feliz, agora aparece corretamente visto de cima e de baixo, em vez de sempre de lado.
- Um jogador que sai do jogo em pleno voo agora continua no ar no seu avião, que paira ou dá voltas, conforme estivesse parado ou em movimento.
- A tela *Prévia das imagens* agora mostra de onde vem cada imagem (compartilhada, reaproveitada de uma sessão anterior, nova ou não salva), e quando e em que mundo ela foi criada.
- Gatos, lobos e papagaios mandados sentar agora continuam sentados ao longe, em vez de se levantarem e saírem andando.

#### Correções
- Corrigido o travamento ao abrir *Criaturas e entidades...* a partir do menu principal. (Minecraft 26.x.)
- Corrigido o problema em que veículos e criaturas distantes de alguns mods, como os aviões do Immersive Aircraft, ficavam pretos por um instante quando você se aproxima.
- Corrigido o problema em que a montaria ou o veículo de um jogador distante, como um avião de mod, aparecia uma segunda vez ao lado dele.
- Mais correções e melhorias.

## 0.13.0 — 2026-10-28

Todas as criaturas agora vivem no horizonte por padrão, espectros e ghasts voam por lá, e o jogo roda mais fluido com criaturas distantes.

### Cliente

#### Mudanças
- O Living Horizon agora calcula em segundo plano por onde as criaturas distantes e os jogadores offline podem andar, sem deixar o jogo lento.
- Os espectros distantes agora dão voltas no céu e os ghasts flutuam devagar, em vez de ficarem imóveis no ar.
- Como imagens simplificadas, os espectros e os ghasts agora também aparecem vistos de baixo e de cima, como as aves, e não só de lado.
- O jogo não perde mais tempo com cada criatura distante a cada quadro. (Vulkan no Minecraft 26.2 e posteriores, Distant Horizons no Minecraft 26.3.)
- Monstros, morcegos, peixes e todas as outras criaturas agora são exibidos ao longe por padrão e passeiam como os animais; os endermen, por exemplo, continuam visíveis por todo o End. As criaturas que você tinha ocultado continuam ocultas.

#### Correções
- Corrigido o problema em que os botões na parte de baixo de *Criaturas e entidades distantes* se sobrepunham; *Restaurar padrões* voltou a ficar à esquerda de *Concluído*. (Minecraft 1.20.1.)
- Mais correções e melhorias.

#### Compatibilidade
- **Voxy e Distant Horizons**: O jogo espera menos pelo driver de vídeo a cada quadro quando há criaturas distantes exibidas no terreno deles. O ganho é maior nas placas NVIDIA com a *Otimização em threads* ativada.
- **Distant Horizons**: Corrigido o problema em que o jogo congelava de vez quando você atravessa um portal ou sai de um mundo.

## 0.12.1 — 2026-10-27

### Cliente

#### Correções
- Corrigido o problema em que `/livinghorizon benchmark` era oferecido aos jogadores: ele serve apenas para testar o mod.
- Mais correções e melhorias.

## 0.12.0 — 2026-10-23

Os donos de servidor agora escolhem o que o Living Horizon compartilha, e as multidões distantes custam muito menos com o novo *Tamanho de simplificação*.

### Servidor

#### Adições
- Adicionados os ajustes do servidor: escolha o que o Living Horizon compartilha (jogadores online, jogadores offline e criaturas), até que distância, só entre colegas de equipe se quiser, e quais jogadores ou dimensões nunca são compartilhados. Eles ficam em `config/livinghorizon-server.json` e se aplicam em poucos segundos, sem reiniciar.

#### Correções
- Corrigido o problema em que jogadores no modo espectador ou sob efeito de invisibilidade ficavam visíveis para os outros ao longe, e no lugar onde saíram.

#### Compatibilidade
- **Forge**: Corrigido o problema em que jogadores com o mod eram expulsos de um servidor Forge que também o tem, com a mensagem "mismatched mod channel list". (Forge 1.20.2 e posteriores.)

### Cliente

#### Adições
- Adicionado um botão do Discord nos ajustes do mod, também na página do Sodium, para entrar no Discord do Living Horizon com um clique e tirar uma dúvida ou relatar um problema.
- Adicionada a versão do Living Horizon nas telas de ajustes e no painel de depuração, prática para incluir num relatório de bug.
- Adicionado *Tamanho de simplificação*: criaturas, jogadores e aves distantes viram imagens simplificadas assim que parecem menores que um certo tamanho na tela (10 pixels por padrão), mesmo antes da *Distância de simplificação*. O que mal se vê passa a custar muito menos para desenhar.

#### Mudanças
- *Pular criaturas ocultas* custa muito menos com muitas criaturas e jogadores distantes na tela, e o Living Horizon faz menos trabalho nos bastidores.
- As versões Fabric, Quilt e NeoForge para Minecraft 1.21 e 1.21.1 agora são publicadas como beta, então aparecem no CurseForge e nos launchers que escondem as versões alfa.
- Criaturas, jogadores e aves distantes agora pedem muito menos memória ao jogo a cada quadro, o que reduz os engasgos.
- As aves atrás de você ou pequenas demais para serem vistas não são mais desenhadas.

#### Correções
- Corrigido o problema em que criaturas distantes flutuavam no vazio, desenhadas onde ainda não havia terreno visível embaixo delas, seja o do jogo, o do Voxy ou o do Distant Horizons.
- Mais correções e melhorias.

#### Compatibilidade
- **Forge**: Corrigido o problema em que mundos de um jogador fechavam assim que abriam, com a mensagem "mismatched mod channel list". (Forge 1.20.2 e posteriores.)
- **Distant Horizons**: Corrigido o problema em que criaturas distantes sumiam ou paravam de andar nas colinas e montanhas dele no modo um jogador.

## 0.11.0 — 2026-10-22

Um benchmark para medir quanto o mod custa, e dados salvos mais seguros tanto no servidor quanto no cliente.

### Servidor

#### Mudanças
- O servidor gasta menos tempo escolhendo quais skins e montarias enviar a cada jogador, e envia as listas longas de jogadores offline em várias partes, em vez de uma única mensagem grande demais para o jogo.
- Num servidor com esta versão, os jogadores também precisam dela para ver os jogadores distantes.

#### Correções
- Corrigido o problema em que `livinghorizon-positions.dat` era sobrescrito quando o servidor não consegue lê-lo: agora ele é guardado como `livinghorizon-positions.dat.bad` e o console avisa.

### Cliente

#### Adições
- Adicionado o comando `/livinghorizon benchmark`: ele mede quanto custa cada parte do mod no seu mundo e gera um relatório para anexar a um relatório de bug.
- Adicionado `/livinghorizon benchmark world`: ele cria um mundo de teste sempre igual, cheio de criaturas e jogadores offline, para que as medições possam ser comparadas de uma vez para outra. O seu próprio mundo não é alterado.
- Adicionado *Máx. offline*: limita quantos jogadores offline são exibidos ao mesmo tempo, os mais próximos primeiro (256 por padrão). Os outros reaparecem conforme você se aproxima.

#### Mudanças
- Quando o mod do servidor é antigo ou novo demais para o seu, o registro agora diz qual dos dois atualizar, em vez de afirmar que o servidor não tem o mod.
- Os jogadores offline custam menos para exibir ao longe, e os que estão escondidos atrás de colinas não são mais desenhados.

#### Correções
- Corrigido o problema em que jogadores offline eram exibidos além da *Distância dos jogadores*.
- Corrigido o problema em que manequins distantes viravam a Alex em vez de manter a skin que usam de perto, seja de um jogador ou de um pacote de recursos. (Minecraft 1.21.9 e posteriores.)
- Corrigido o problema em que as capas dos manequins distantes ficavam levantadas no ar em vez de caírem como de perto. (Minecraft 1.21.9 e posteriores.)
- Corrigido o problema em que um erro ao editar `livinghorizon.json` à mão apagava o arquivo: agora ele é guardado como `livinghorizon.json.bad` e o registro avisa.
- Corrigido o problema em que os arquivos das criaturas lembradas (aquelas que o Living Horizon continua exibindo ao longe) e dos jogadores offline eram danificados se o jogo fechasse durante um salvamento. Um arquivo danificado é guardado como `.bad` em vez de ser esvaziado.
- Corrigido o problema em que o jogo engasgava ao entrar num servidor com muitos jogadores offline.
- Corrigido o problema em que uma imagem simplificada salva e danificada fazia o jogo ficar sem memória: agora ela é simplesmente refeita.
- Corrigido o problema em que jogadores online e offline de uma dimensão de mod, como o Aether, eram exibidos em outra, como a Twilight Forest. Num servidor, ele também precisa desta versão.
- Mais correções e melhorias.

#### Compatibilidade
- **Photon e Distant Horizons**: Corrigido o problema em que a água deixava à mostra o fundo nu e sombreado com *Ocultar atrás do relevo* ativado sempre que uma criatura ou um jogador distante está à vista. (Minecraft 26.3.)
- **Oculus**: Corrigido o problema em que criaturas distantes sumiam atrás do terreno do Distant Horizons com um pacote de shaders, cada vez mais conforme a distância de renderização aumentava. (Forge.)
- **Entity Culling**: Corrigido o problema em que criaturas e jogadores distantes balançavam a cabeça muito rápido, com o Entity Culling sozinho ou com o Chloride.
- **Voxy**: Corrigido o problema em que criaturas distantes no terreno dele se apagavam na cor da neblina além de certa distância; agora recebem a mesma neblina que a paisagem ao redor. (Sem shaders.)

## 0.10.0 — 2026-10-20

Apresentamos o Living Horizon nos servidores: cada jogador, cada criatura e cada jogador offline compartilhados a qualquer distância.

### Servidor

#### Adições
- Apresentamos o Living Horizon nos servidores! Coloque o jar na pasta `mods` do servidor (Fabric, Quilt, NeoForge ou Forge, com a Fabric API no Fabric e no Quilt). Não é preciso configurar nada, e ele substitui o pacote de dados.
- Adicionado o compartilhamento de jogadores em tempo real: o servidor envia a posição de cada jogador cinco vezes por segundo aos jogadores que têm o mod, com a skin, a armadura, os itens na mão e a montaria.
- Adicionado o compartilhamento de criaturas: o servidor envia as criaturas a até 2.048 blocos de cada jogador, mesmo as que esse jogador nunca encontrou (animais, aldeões, golens, serenos e botes), com sela, arreio, armadura ou baú.
- Adicionado o compartilhamento de jogadores offline: o servidor lembra onde cada jogador saiu, a aparência, a montaria e quando saiu, e repassa isso a todos, inclusive aos jogadores que entrarem depois.
- Adicionados os jogadores de antes da instalação: na primeira inicialização, o servidor encontra os jogadores que o mundo já conhecia e os mostra como jogadores offline onde saíram, com o seu equipamento.
- Adicionado o salvamento com o mundo: tudo é salvo em `livinghorizon-positions.dat`, na pasta do mundo. Uma criatura é esquecida quando o seu chunk carrega e ela não está mais lá.
- Adicionados os mundos em LAN: um mundo aberto em LAN compartilha tudo pelo jogo do anfitrião, sem precisar instalar mais nada.
- Os jogadores sem o mod ainda podem entrar; o servidor simplesmente não envia nada a eles.
- Mantenha o mod atualizado tanto no servidor quanto no jogo dos jogadores: um jogo que não entende as mensagens do servidor as ignora.
- Privacidade: o servidor compartilha a posição de cada jogador com todos os jogadores que têm o mod, a qualquer distância. Não deixe de avisar os seus jogadores.
- O pacote de dados não é mais usado: remova-o da pasta `datapacks` do mundo. As coordenadas não passam mais pelo placar, então não aparecem mais nas pontuações nem na barra lateral.

#### Correções
- Corrigido o problema em que os jogadores que ainda estavam num servidor ou num mundo em LAN sumiam quando ele fecha: agora ficam onde estavam, como jogadores offline.

### Cliente

#### Adições
- Adicionados todos os jogadores a qualquer distância: num servidor com o mod, agora você vê todos os outros jogadores, onde quer que estejam, com a skin, a armadura, os itens na mão e a montaria.
- Adicionadas as criaturas que você nunca encontrou: num servidor com o mod, as criaturas distantes aparecem na hora, mesmo aquelas de que você nunca chegou perto, com sela, arreio, armadura ou baú.
- Adicionados os jogadores offline ao entrar: você os vê onde saíram, com a aparência e a montaria deles, mesmo que tenham saído antes de você chegar.
- Adicionados os jogadores offline no modo um jogador: os do seu mundo aparecem assim que você o abre, inclusive os de antes da instalação do mod.
- As criaturas distantes e os jogadores offline agora aparecem assim que você entra, e não alguns segundos depois.
- Você ainda pode entrar em servidores sem o mod: só as criaturas que você já encontrou são exibidas ali, sem jogadores distantes, e o registro avisa uma vez.

#### Mudanças
- Os jogadores distantes agora são posicionados apenas pelas posições que o servidor compartilha. A estimativa pela barra localizadora deixou de existir, assim como o ajuste *Tempo de jogador perdido*.

#### Correções
- Corrigido o problema em que um jogador distante montado num ghast feliz tinha um segundo ghast ao lado, e quem já estava montado quando você entrou flutuava no ar.
- Corrigido o problema em que um ghast feliz reaparecia onde foi montado pela primeira vez e voltava voando quando o seu cavaleiro distante desce: agora ele fica onde foi deixado.
- Corrigido o problema em que um jogador distante que troca de skin mantinha a antiga ao longe.
- Corrigido o problema em que um jogador que sai do jogo num bote ficava sentado de lado em vez de virado para o mesmo lado que o bote.
- Corrigido o problema em que um jogador distante montado num cavalo afundava nele ou se sentava na garupa, como modelo completo ou como imagem simplificada.
- Corrigido o problema em que um jogador que sai do jogo montado num cavalo deixava uma cópia do cavalo ao lado daquele em que está sentado.
- Mais correções e melhorias.

#### Compatibilidade
- **Mod Menu**: Corrigido o problema em que os botões Website e Issues na página do mod ficavam acinzentados. (Fabric.)

## 0.9.0 — 2026-10-19

### Correções
- Corrigido o problema em que jogadores que saíram enquanto nadavam ficavam de pé dentro da água: agora eles esperam na margem mais próxima, ou remam num bote se a margem estiver a mais de 10 blocos.
- Corrigido o problema em que a água ficava transparente ao redor dos jogadores offline que remam num bote com um pacote de shaders como o Photon, e desaparecia num grande quadrado ao redor dos botes distantes.
- Corrigido o problema em que jogadores offline que remam num bote ao longe apareciam de pé sem ele enquanto a sua imagem simplificada é criada.
- Mais correções e melhorias.

## 0.8.0 — 2026-10-18

Os jogadores offline cavalgam as suas montarias, os jogadores distantes ganham um ajuste próprio e o Living Horizon agora fala mais 12 idiomas.

### Adições
- Adicionado *Jogadores simplificados*, um ajuste para manter os jogadores distantes como modelos 3D completos enquanto as criaturas distantes continuam virando imagens simplificadas.
- Adicionados 12 idiomas: alemão, espanhol, italiano, português do Brasil, polonês, turco, russo, ucraniano, chinês simplificado e tradicional, japonês e coreano.
- Adicionadas montarias para os jogadores offline: um jogador que saiu montado num cavalo, num bote ou num ghast feliz continua montado perto de onde saiu.
- Adicionado o controle da memória de vídeo: a tela *Entidades simplificadas...* mostra quanta memória de vídeo as imagens das criaturas e dos jogadores usam, e dois novos ajustes definem um limite para cada uma.

### Mudanças
- Cada ajuste agora tem um nome e uma descrição mais claros, no estilo das opções do próprio Minecraft, e os controles deslizantes de distância ocupam toda a largura da tela.
- Os jogadores offline agora dão uma pequena volta ao redor de onde saíram, e ao longe viram imagens simplificadas como os jogadores online, seja em pé, sentados, deitados ou na cama.
- Ao longe, um jogador montado num cavalo, num bote, num carrinho de mina ou em qualquer outra montaria agora forma uma única imagem simplificada com ela, muito mais leve que dois modelos completos.
- Acima de uns cem jogadores distantes, os excedentes agora também viram imagens simplificadas, em vez de continuarem como modelos completos.

### Correções
- Corrigido o problema em que criaturas distantes apareciam através das colinas, incluindo as do Voxy e do Distant Horizons, depois que a janela do jogo é redimensionada.
- Mais correções e melhorias.

### Compatibilidade
- **Sodium**: Adicionados os ajustes do Living Horizon aos *Ajustes gráficos* do Sodium, em páginas próprias. (Sodium 0.8 e posteriores.)
- **Distant Horizons**: Corrigido o problema em que jogadores distantes, jogadores offline e slimes sumiam sob o terreno dele. (Minecraft 26.1 e posteriores.)
- **Distant Horizons**: Corrigido o problema em que o terreno dele cortava as criaturas e os jogadores que estão na frente dele. (Minecraft 26.1 e posteriores.)
- **Distant Horizons**: Corrigido o problema em que criaturas distantes piscavam e o terreno dele oscilava na frente delas a cada passo com o balanço da visão ativado. (Minecraft 26.1 e posteriores.)

## 0.7.0 — 2026-10-17

Os jogadores offline ganham vida ao redor de onde saíram, e as aves viram pequenos modelos 3D.

### Adições
- Apresentamos os jogadores offline cheios de vida! Eles passeiam, se sentam, olham baús e estações de trabalho, vão para a cama à noite e levantam o escudo quando são atingidos ou quando monstros se aproximam; eles sempre ficam no chão, caem se você quebrar o bloco embaixo deles e sobem de volta se você os enterrar.
- Adicionada uma marca *(offline)* depois do nome dos jogadores offline, e olhar para um deles de perto mostra quando ele foi visto pela última vez. Os nomes deles, ou os próprios jogadores offline, podem ser ocultados nos ajustes.
- Adicionadas aves em 3D: pequenos modelos como as criaturas do Minecraft que batem as asas, ficam de pé nas patas quando pousadas e viram imagens simplificadas ao longe. O ajuste *Estilo das aves* traz de volta as antigas aves em 2D.
- Hmm… Acho que vi alguma coisa no céu. 😉

### Mudanças
- Os slimes, cubos de magma e coelhos distantes agora se movem aos pulos em vez de deslizarem; os slimes se achatam ao cair, e as galinhas batem as asas ao descer um bloco.
- Os patos agora levantam voo juntos quando você se aproxima e pousam mais adiante na água, em vez de irem embora de vez.

### Correções
- Corrigido o problema em que criaturas distantes vistas pela luneta congelavam: agora contam pelo seu tamanho ampliado para o *Tam. mín. animado* e continuam andando quando parecem grandes.
- Corrigido o problema em que criaturas distantes giravam no lugar quando um mundo abre, em vez de andarem e pastarem desde o início.
- Corrigido o problema em que chapins, piscos e patos iam para a frente e para trás, flutuavam no ar, ficavam dentro das folhas ou nadavam em terra firme. Os patos agora nadam pela sua lagoa em vez de aparecerem bem ao seu lado só para sair voando, e os piscos e chapins saltitam mais e voam menos.
- Mais correções e melhorias.

### Compatibilidade
- **Forge, NeoForge e Quilt**: Corrigido o problema em que a licença errada do Living Horizon aparecia na lista de mods.

## 0.6.0 — 2026-10-15

As imagens simplificadas das criaturas distantes agora são mantidas de uma sessão para outra, e o Living Horizon ganha um novo ícone.

### Adições
- Adicionado o salvamento no disco das imagens simplificadas das criaturas distantes, reaproveitadas de uma sessão para outra; elas só são refeitas depois de uma mudança de pacotes de recursos, de mods ou de versão do jogo.

### Mudanças
- O Living Horizon tem um novo ícone em pixel art: Steve em primeiro plano, cercado de criaturas, aldeões, jogadores e aves até as montanhas.
- No modo um jogador, as criaturas distantes se teletransportam ou correm para outro lugar com muito menos frequência quando você volta: elas acompanham as criaturas reais enquanto o jogo continua a movê-las, e somem quando estas morrem.

### Correções
- Corrigido o problema em que duas criaturas com o mesmo nome, como aldeões com roupas diferentes, piscavam trocando de lugar na tela *Entidades simplificadas*.
- Corrigido o problema das linhas escuras finas e dos pontinhos pretos na borda de cima ou de baixo das imagens simplificadas das criaturas distantes, e das criaturas compridas como os cavalos e os farejadores cortadas no focinho ou na cauda.
- Corrigido o problema em que o jogo ficava lento com as imagens simplificadas: as mesmas criaturas não são mais redesenhadas sem parar, e as criaturas parecidas dividem uma única imagem.
- Mais correções e melhorias.

### Compatibilidade
- **GeckoLib**: Corrigido o travamento de um mundo alguns segundos depois de carregar quando uma criatura de um mod com o GeckoLib tinha sido vista ao longe. Essas criaturas ainda não são exibidas ao longe. (Minecraft 1.21.2 a 1.21.8.)

## 0.5.0 — 2026-10-13

As imagens simplificadas das criaturas e dos jogadores muito distantes chegam ao Minecraft 1.20.1 a 1.21.8.

### Adições
- Adicionado *Entidades simplificadas* também nessas versões: as criaturas e os jogadores muito distantes podem ser exibidos como imagens simplificadas, o que alivia bastante o trabalho do seu computador. (Minecraft 1.20.1 a 1.21.8.)

### Correções
- Corrigido o travamento ao abrir a tela *Entidades simplificadas*. (Minecraft 1.21.8 e anteriores.)
- Corrigido o problema em que as criaturas que já estavam ao seu redor quando você entrou num mundo faltavam no horizonte, onde só apareciam as que você encontrava depois.
- Mais correções e melhorias.

### Compatibilidade
- **Forge**: Corrigido o travamento ao iniciar com o mod instalado. (Minecraft 1.20.1 a 1.20.4.)

## 0.4.2 — 2026-10-12

### Correções
- Corrigido o problema em que uma criatura que vai além da sua distância de renderização sumia por um instante ou se virava para outro lado.
- Mais correções e melhorias.

### Compatibilidade
- **Voxy e Distant Horizons**: Corrigido o problema em que as roupas de um aldeão, um item na mão ou a camada externa de um slime apareciam através das colinas deles enquanto o resto da criatura está escondido. (Minecraft 1.21.9 e posteriores, com o Distant Horizons, ou com o Voxy e shaders.)

## 0.4.1 — 2026-10-11

### Compatibilidade
- **Pacotes de shaders**: Corrigido o problema em que criaturas distantes exibidas como imagens simplificadas ficavam escuras demais com pacotes de shaders do Iris, como o Photon ou o Complementary; agora são iluminadas pelo sol como os modelos completos.
- **Photon com Voxy**: Corrigido o problema em que criaturas distantes mostravam a sombra do terreno atrás delas; a água do Voxy volta a ficar como deveria.
- **Voxy e Distant Horizons**: Corrigido o problema em que criaturas distantes apareciam através das colinas deles. (Minecraft 26.1; Minecraft 26.2 e posteriores com shaders, incluindo versões antigas do Iris; Minecraft 26.3 com o Iris instalado.)
- **Voxy**: Corrigido o suporte ao Voxy 0.2.18: as criaturas distantes voltam a ficar sobre o seu terreno e não aparecem mais através das suas colinas.
- **Distant Horizons**: Corrigido o problema em que criaturas distantes eram escondidas por colinas que não estão na frente delas. (Com o upscaling TAAU do Photon.)

## 0.4.0 — 2026-10-10

Predefinições de qualidade, ajustes de animação e uma primeira busca automática deixam o horizonte mais fácil de configurar e vivo desde o início.

### Adições
- Adicionada uma primeira busca automática: na primeira vez que você entra num mundo no modo um jogador, o Living Horizon procura na hora as criaturas num raio de 32 chunks, para que o horizonte fique vivo desde o início. O raio da busca agora é definido em chunks, como a distância de renderização.
- Adicionados dois controles deslizantes de animação que param de animar as criaturas distantes pequenas demais na tela ou longe demais, para melhorar o desempenho.
- Adicionadas predefinições de qualidade: Baixa, Normal, Alta e Ultra definem com um clique quantas criaturas distantes e aves você vê, e até que distância. Alta e Ultra são pensadas para computadores potentes.

### Correções
- Corrigido o problema em que criaturas distantes ficavam pretas por um instante sem shaders, principalmente enquanto voavam.
- Mais correções e melhorias.

## 0.3.2 — 2026-10-09

### Compatibilidade
- **Voxy e Photon**: Corrigido o problema em que criaturas distantes eram escondidas pelas colinas erradas com o upscaling TAAU do Photon.

## 0.3.1 — 2026-10-08

### Compatibilidade
- **Voxy e Distant Horizons**: Corrigido o problema em que criaturas distantes apareciam através das colinas deles em vez de se esconderem atrás delas, como nas versões mais recentes. (Minecraft 1.20 a 1.21.4.)
- **Distant Horizons**: Adicionado o suporte ao Distant Horizons 2.3 e posteriores, e não só à versão mais recente.

## 0.3.0 — 2026-10-07

As criaturas distantes agora se escondem atrás das colinas também com o renderizador Vulkan do jogo.

### Adições
- Adicionado o suporte ao Vulkan: com o renderizador Vulkan do jogo, as criaturas distantes também se escondem atrás das colinas, incluindo o terreno do Distant Horizons.

### Compatibilidade
- **Distant Horizons**: Corrigido o problema em que criaturas distantes se apagavam no terreno dele sem shaders.
- **Distant Horizons**: Corrigido o problema dos borrões que apareciam onde termina a distância de renderização normal.

## 0.2.0 — 2026-10-07

A primeira versão do Living Horizon: criaturas, jogadores e aves continuam vivendo no horizonte além da sua distância de renderização.

### Adições
- Apresentamos as criaturas distantes! Animais, aldeões e golens continuam vivos no horizonte além da sua distância de renderização, pastando e passeando.
- Adicionados os jogadores distantes: os outros jogadores continuam andando ao longe, com a skin, a armadura e a montaria, e os jogadores que saem do jogo ficam dormindo onde saíram.
- Adicionadas as aves: bandos, gansos voando em V, gaivotas sobre o litoral e morcegos à noite dão vida ao céu.
- Adicionada a ocultação das criaturas distantes atrás das colinas: elas não são desenhadas, o que mantém o jogo fluido.
- Adicionadas imagens simplificadas das criaturas e dos jogadores muito distantes, muito mais leves de desenhar quando são muitos. Desativadas por padrão.
- Adicionada uma busca nos arredores: no modo um jogador, ela lê as criaturas dos chunks ao seu redor para que apareçam no horizonte na hora, sem precisar encontrá-las antes.
- Adicionada uma tela de ajustes: um botão *Living Horizon...* no menu Opções abre os ajustes do mod com o mundo ainda visível atrás, e um botão restaura os padrões.
- Adicionado um logo do Living Horizon na lista de mods e na lista de pacotes de dados.

### Compatibilidade
- **Distant Horizons**: Adicionado o suporte, além do Voxy.
- **Quilt, NeoForge e Forge**: Adicionado o suporte, do Minecraft 1.20 ao 26.3.
