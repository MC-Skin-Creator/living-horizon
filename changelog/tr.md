# Living Horizon — Değişiklik günlüğü

## Sonraki sürüm

## 0.24.0 — 2026-12-27

### Sunucu

#### Eklenenler
- Modu olan oyuncuların Konum Çubuğuna çevrim dışı oyuncular eklendi. Sunucu sahipleri bunu `config/livinghorizon-server.json` içindeki `offlineInLocatorBar` ile kapatabilir; Konum Çubuğunun oyun kuralı kapalıysa kimse gösterilmez. (Minecraft 1.21.6 ve sonrası.) (#572)

#### Düzeltmeler
- Az önce ölen oyuncuların yeniden doğana kadar öldükleri yerde ayakta gösterilmesi düzeltildi. (#548)
- Sunucunun paylaştığı uzaktaki tilkilerin, kurbağaların, kurtların, ineklerin, domuzların ve tavukların biyomlarındaki görünüm yerine olağan görünümleriyle belirmesi düzeltildi. (#571)

### İstemci

#### Eklenenler
- *Kademeli Belirme* eklendi: uzaktaki canlılar, gösterildikleri mesafeye girerken veya çıkarken bir anda değil, yavaş yavaş belirip kaybolur. *Genel* bölümündedir ve basitleştirilen canlılar için varsayılan olarak açıktır; dürbünle bakarken yine bir anda belirirler. (#573)
- Fabric, NeoForge ve Forge için Minecraft 26.4.1 desteği eklendi. (#555)
- En yakın çevrim dışı oyuncular Konum Çubuğuna eklendi: çevrim içi oyuncuların dolu nokta olduğu yerde içi boş bir halka; kapatmak için *Çubukta Çevrim Dışı*. Çubuk artık başka kimse çevrim içi değilken de görünür. Modun olmadığı veya eski bir sürümünün olduğu bir sunucuda yalnızca çubuk zaten görünürken belirirler. (Minecraft 1.21.6 ve sonrası.) (#572)
- Her ayarın neye mal olduğunu görebilmeniz için modun ayarlarının köşesine FPS değeriniz eklendi. (#558)
- Varsayılan olarak kapalı olan *Hedef FPS* eklendi: bir FPS seçin; oyun yetiştiği sürece mod daha fazla uzak canlı, varlık, oyuncu ve kuşu daha uzağa kadar, oyun yavaşladığında ise daha azını çizer. Ayarlar bunu canlı gösterir, kapattığınız anda sizin ayarlarınız geri gelir. (#558)
- Ekran kartınızda kalan video belleği eklendi: her zaman ayarların üstünde görünür ve basit resimlerin seçtiğiniz ayarlarla yaklaşık ne kadar kullandığını söyler; bellek dolduğunda ya da bu ayarlar kalandan fazlasını kullanabilecekse bir hata gösterilir. Her ekran kartı ne kadar boş yer olduğunu söylemez. (#558)
- Modun ayarlarını ilk kez açtığınızda bir hoş geldiniz mesajı eklendi; bir soru sormak, bir sorunu bildirmek veya modu geliştirmeye yardım etmek için Discord sunucusuna bir bağlantı içerir. (#537)

#### Değişiklikler
- Uzaktaki büyük canlı kalabalıkları, ister görüş dışında, ister tepelerin arkasında gizli, ister hareketsiz olsun, oyunun çok daha az zamanını alıyor. *Tahmini Canlılar* açıkken ve *Canlı Görüş Mesafesi* büyükken oyun artık her saniye hafifçe takılmıyor. (#531)
- Tahmini canlılar artık bulundukları biyomdaki görünümlerini taşıyor: tilkiler, kurbağalar, kurtlar (Minecraft 1.20.6 ve sonrası), inekler, domuzlar ve tavuklar (Minecraft 1.21.5 ve sonrası). (#571)
- Tahmini canlılar artık siz yaklaştıkça, gerçekleri belirdiğinde kaybolmak yerine gerçek canlılara doğru yürüyor. Gerçek canlılardan daha fazlaysalar, fazla olanlar yakındaki kendi türlerinden gerçek canlılara katılıyor ya da kayboluyor. (#571)
- *Gizli Canlıları Atla* kare hızına daha az yük bindiriyor, özellikle Voxy, Distant Horizons veya başka bir uzak arazi modu yokken. (OpenGL ile.) (#549)
- *Basit Resimler* ekranı yenilendi: bir figür arayın, her yönden görmek için fareyle döndürün ve resimlerinin her birine bakın. *Hata Ayıklama Seçenekleri* üzerinden de açılır. (#558)
- Dürbünle bakmak artık uzaktaki canlıları tam 3B modellerine döndürmüyor: *Basitleştirme Mesafesi* ve *Basitleştirme Boyutu* artık orada da her yerdeki gibi geçerli. (#565)
- Basit resimlerin video belleği artık ekran kartınızdaki boş belleğe göre belirleniyor ve bellek azaldığında bir kısmı geri veriliyor. Kendiniz ayarlamak için *Otomatik Resim Belleği* ayarını kapatın; daha önce değiştirdiğiniz değerler korunur. (#558)

#### Düzeltmeler
- Uzaktaki teknelerin içindeki her oyuncu için bir kez çizilmesi veya içindeki bir oyuncu etrafına baktığında dönmesi düzeltildi. (#548)
- Bir canlının az önce öldüğü yerin yakınında kısa bir süre ayakta duran bir kopyasının belirmesi düzeltildi. (#548)
- *Canlıları Tahmin Et*, tohumunu paylaşan bir sunucuda hiç bitmiyor ve yeniden katılana kadar başka canlı tahmin edilmiyordu; bu düzeltildi. (#571)
- Görüş mesafesi içinde, arazinin henüz yüklenmediği yerlerde uzaktaki canlıların gökyüzünde süzülmesi düzeltildi. (#571)
- *Canlı Görüş Mesafesi* ötesindeki canlıların, sunucu onları gönderdiği sürece basit resimler olarak çizilmeye devam etmesi düzeltildi. (#573)
- Uzaktaki canlıların basit resimleri hazırlanırken tam 3B model olarak görünmesi ve binlercesi varken oyunu yavaşlatması düzeltildi; gölgelendiricilerle ya da onlar olmadan. Artık resimleri hazır olunca görünüyorlar. (#565)
- *Hareketli Resimler* açıkken oktahedral resimlerde yürüyen canlıların yukarıdan bakıldığında her adımda uzamış ya da kesilmiş görünmesi düzeltildi. Yürüyüşleri biraz daha fazla video belleği kullanır. (#532)
- Tek oyunculuda *Canlı Görüş Mesafesi* ve *En Fazla Canlı* ayarlarının, ayarlar kapatılana kadar daha fazla canlı göstermemesi düzeltildi. (#558)
- Enderman gözlerinin oktahedral resimlerde 3D modellerinden daha büyük ve parlak görünmesi düzeltildi. (Gölgelendiriciler olmadan.) (#544)
- Balçıkların ve basit resimlerin diğer yarı saydam kısımlarının çevresindeki koyu kenar düzeltildi. (#544)
- Uzaktaki köylülerin basit resimlerinin bazen biyomlarının ya da mesleklerinin kıyafetlerini kaybetmesi düzeltildi. (Minecraft 1.21.9 ve sonrası.) (#514)
- Dürbünle bakarken gösterdiği alanın çevresindeki binlerce uzak canlının da çizilmesi ve oyunu yavaşlatması düzeltildi. (#565)
- Daha fazla hata düzeltmesi ve iyileştirme.

#### Uyumluluk
- **Gölgelendirici paketleri**: *Basit Canlılar* *Oktahedral* iken görüş alanında binlerce canlı olduğunda uzaktaki canlıların 3B modellerini hâlâ koruması düzeltildi. Böyle kalabalıklarda resimleri artık biraz daha az keskin olabilir ve 256 MB'a kadar görüntü belleği kullanabilir. (#565)
- **Distant Horizons**: 3.5 sürümü ve çok daha büyük görüş mesafesi için destek eklendi: *Yalnızca Arazi Üstünde* açıkken, uzaktaki canlılar düşük ayrıntıyla gösterilen uzak arazilerde artık gizli kalmıyor. (#563)
- **Distant Horizons**: Gölgelendirici yokken ve *Uzak Arazide Gizle* açıkken uzaktaki canlıların onun arazisinin önünde kaybolması düzeltildi. (Minecraft 26.2 ve öncesi.) (#563)
- **Distant Horizons**: Uzaktaki canlıların bazen geç belirmesi veya geç yürümeye başlaması düzeltildi. (Distant Horizons 2.4 ile 3.2 arası.) (#563)
- **Distant Horizons**: 3.0 ile 3.2 arasındaki sürümlerinde uzaktaki canlıların onun tepelerinin arkasından görünmesi düzeltildi. (Minecraft 26.1.) (#563)
- **Distant Horizons**: Uzaktaki canlıların onun sisini almayıp sisli arazisinin önünde net görünmesi düzeltildi. (Minecraft 1.21.3 ile 1.21.11 arası.) (#563)
- **Distant Horizons**: *Yalnızca Arazi Üstünde* açıkken, Living Horizon'un henüz okuyamadığı bir sürüme güncellendiğinde uzaktaki tüm canlıların kaybolması düzeltildi. Voxy, Lodistance, Farfield, Far View ve Ecstatic ile de aynı. (#563, #569)
- **Voxy ve Distant Horizons**: Modu olmayan ya da tohumunu paylaşmayan sunuculara, uzaktaki arazinin biyomlarına göre tahmini canlılar eklendi. Bulundukları yere uygundurlar, ama sunucudaki gerçek canlılar değildirler. (#571)
- **Distant Horizons**: Uzak kıyılarda martıların görünmemesi düzeltildi. (#571)
- **Forge**: Minecraft 26.4 desteği de eklendi. (#555)
- **Ixeris**: Uzaktaki canlıların basit resimlerinin tamamen kırmızı görünmesi düzeltildi. (Minecraft 26.3 ve sonrası.) (#514)
- **Gölgelendirici paketleri**: Uzaktaki canlıların oktahedral resimlerinin, özellikle gündüz, 3D modellerinden daha açık ve düz görünmesi ve parlayan gözlerinin gece sönmesi düzeltildi. (Minecraft 1.21.6 ve sonrası.) (#544)
- **Small Ships**: İçinde oyuncular olan uzaktaki gemilerin birkaç kez, yanlış yerde veya yanlış yöne dönük çizilmesi düzeltildi. (#548)
- **Voxy**: Eski sürümlerinde uzaktaki canlıların görüş mesafesinin ötesinde hiç görünmemesi düzeltildi. (Voxy 0.2.6 ve öncesi.) (#569)
- **Voxy**: Bir dünyadayken Voxy'yi ayarlarından kapattığınızda veya `/voxy reload` ile yeniden yüklediğinizde oyunun kalıcı olarak donması düzeltildi. (#569)

## 0.23.0 — 2026-12-25

### İstemci

#### Eklenenler
- Hmm… az önce gece göğünden bir şey mi geçti? 😉

## 0.22.1 — 2026-12-23

### İstemci

#### Değişiklikler
- Uzaktaki canlıların basit resimleri, özellikle Vulkan ile daha çabuk hazır oluyor. (#554)

#### Düzeltmeler
- Çok sayıda farklı canlının bulunduğu dünyalarda, blaze gibi parlayan canlılar uzakta basit resimler olarak çizildiğinde oluşan çökme düzeltildi. (#545)
- Daha fazla hata düzeltmesi ve iyileştirme.

#### Uyumluluk
- **Gölgelendirici paketleri**: *Basit Canlılar* *Oktahedral* iken görüş alanında çok sayıda canlı olduğunda uzaktaki canlıların 3B modellerini koruması düzeltildi. (#554)

## 0.22.0 — 2026-12-20

Minecraft 26.4 desteği, her figür türü için bir basitleştirme modu ve daha hafif, daha net basit resimler.

### Sunucu

#### Değişiklikler
- Sunucunun beş saniyede bir gönderdiği tam güncelleme artık bu saniyelere, her seferinde birkaç oyuncu olmak üzere yayılıyor; böylece kalabalık sunucular daha az takılıyor. (#481)

#### Düzeltmeler
- Çok sayıda canlısı olan sunucularda birkaç saniyede bir ve paylaştıklarını kaydederken dakikada bir yaşanan gecikme sıçramaları düzeltildi. Sunucular ayrıca daha hızlı başlıyor: dünyanın moddan önceki oyuncuları yalnızca ilk seferde okunuyor. (#212)

### İstemci

#### Eklenenler
- Fabric ve NeoForge'da, ayarları Sodium'un görüntü ayarlarında da yer alan Minecraft 26.4 desteği eklendi. Forge ve Quilt bu sürümde henüz desteklenmiyor. (#369)
- Daha zayıf bir bilgisayarda neyi düşüreceğinizi seçmeyi kolaylaştırmak için, Sodium'un kendi ayarlarında yaptığı gibi, her *Basitleştirme* ayarının ipucuna *Düşük* ile *Yüksek* arasında performans etkisi eklendi. (#444)

#### Değişiklikler
- Oktahedral resimler artık görünürde hiçbir değişiklik olmadan, çok renkli kaynak paketleriyle bile çok daha az video belleği kullanıyor; böylece *Canlı Resimleri Belleği* ve *Oyuncu Resimleri Belleği* çok daha fazlasını alıyor. (#464)
- *Basit Canlılar*, *Basit Varlıklar* ve *Basit Oyuncular* artık her biri *KAPALI*, *Klasik* ve *Oktahedral* arasında, *Basit Kuşlar* ise *KAPALI* ve *Klasik* arasında seçim yapıyor: canlılar oktahedral resimleri korurken oyuncular klasik olanları kullanabilir. Ayrı *Oktahedral Mod* düğmesi kaldırıldı; mevcut seçimleriniz korunur. (#444)

#### Düzeltmeler
- Basit resimlerin bazen başka bir canlının parçalarını, örneğin inek parçaları olan bir blaze'i göstermesi düzeltildi. (Minecraft 1.20.1 ile 1.21.5 arası.) (#493)
- Bir tepe büyük bölümünü gizlediğinde uzaktaki canlıların yanıp sönmesi düzeltildi. (#529)
- Çok sayıda canlıyla karşılaştığın dünyalarda, sen hareketsiz dururken bile uzaktaki canlıların sürekli kaybolup geri gelmesi düzeltildi. (#529)
- Canlıların *Basitleştirme Mesafesi* yakınında basit resimlerinden yeniden modellerine dönerken bir an kaybolması düzeltildi. (#501)
- Tek oyunculuda yaklaştığınızda uzaktaki canlıların yerlerine koşması düzeltildi: artık oraya yürüyorlar. (#529)
- İleri geri yürürken canlıların kısa bir görüş mesafesinin sınırında kaybolup başka bir yerde yeniden belirmesi düzeltildi. (#529)
- Oktahedral resimlerin, özellikle önden, modellerinden daha ince ve bulanık görünmesi düzeltildi: önden görülen bir at ya da tavuk artık ince bir şeride dönüşmüyor ve bir köylünün gözleri ya da bir domuzun burnu klasik resimlerdeki kadar net. (#464)
- *Canlı Resimleri Belleği* dolduğunda, *Normal Haritası* veya *Oktahedral Izgara* değiştirildikten, bir gölgelendirici paketi açılıp kapatıldıktan, basitleştirme modu değiştirildikten ya da yeni bir canlı türüyle karşılaşıldıktan sonra uzaktaki canlıların tam 3B model olarak kalması düzeltildi. (#464)
- Blaze'lerin ve huzurverenlerin basit resimlerinin ve örümceklerin ve Enderman'lerin gözlerinin, gölgelendiricilerle ya da onlar olmadan, canlıların kendileri gibi parlamak yerine gecede sönmesi düzeltildi. (#492)
- Vulkan ile kaynak paketi değiştikten sonra uzaktaki canlıların ve oyuncuların basit resimlerinin oyun yeniden başlatılana kadar hiç geri gelmemesi düzeltildi. (Minecraft 26.2 ve sonrası.) (#494)
- Daha fazla hata düzeltmesi ve iyileştirme.

#### Uyumluluk
- **Book of Dragons**: Uzaktaki ejderhaların Voxy'nin ve Distant Horizons'ın tepelerinin içinden görünmesi düzeltildi. (Forge 1.20.1 ve NeoForge 1.21.1.) (#443)
- **Alex's Mobs**: Anakondaların, kemik yılanlarının, mağara kırkayaklarının ve boşluk solucanlarının uzakta yalnızca başlarını göstermesi ya da her parçası kendi yoluna giderek dağılması düzeltildi; bütün gövdelerini kendi renkleriyle koruyor ve en son görüldükleri yerde kalıyorlar. (#435)
- **Cobblemon**: Uzaktaki Pokémonların gözden kaybolunca rastgele başka bir Pokémona dönüşmesi düzeltildi; artık türlerini, formlarını ve parlak renklerini koruyorlar. (#432)
- **Distant Horizons**: Onunla birlikte kare hızı için daha hafif: Minecraft 26.3'te canlıları onun tepelerinin arkasında gizlemek ve onun geçiş efektinin dışında tutmak artık yalnızca ekranın canlıların durduğu kısmını etkiliyor. (#438)
- **Distant Horizons**: Oyunun arazisinin onun arazisiyle birleştiği yerde, en çok suda görünen keskin kenar düzeltildi: ikisi artık yeniden yumuşakça birbirine karışıyor. (Minecraft 26.3 ve sonrası, gölgelendirici paketi olmadan.) (#530)
- **Farfield**: Desteği eklendi. Uzaktaki canlılar görüş mesafesinin ötesinde kaybolmak yerine onun uzak arazisinde beliriyor ve zemininde yürüyor; uzaktaki canlılar ve oyuncular da onun tepelerinin arkasında, diğer tüm tepelerde olduğu gibi gizleniyor. (Gölgelendiriciler olmadan.) (#451)
- **Gölgelendirici paketleri**: Oktahedral resimler artık etraflarında dolaştıkça, gölgelendiriciler olmadan olduğu gibi, bir resimden diğerine atlamak yerine akıcı biçimde dönüyor ve modellerinin gölgelendirmesini koruyor; böylece *Gölgelendirici Işığı* artık onları değiştirmiyor. (#501)
- **Quark**: Uzaktaki ineklerin, domuzların ve tavukların basit resimlerinin hepsinin ilk resmedilenin doku çeşidini taşıması düzeltildi; aynısı her canlıya kendine ait bir doku veren diğer tüm modlar için de geçerli. (#431)
- **Iris ile Distant Horizons**: Bir gölgelendirici paketiyle uzaktaki canlıların onun tepelerinin içinden görünmesi düzeltildi. (Minecraft 26.3, Iris 1.12 ile.) (#484)

## 0.21.1 — 2026-12-18

### İstemci

#### Düzeltmeler
- *Gizli Canlıları Atla* açıkken kamerayı hızlı çevirdiğinizde ya da hareket ettiğinizde tepelerin ve yapıların arkasındaki uzak canlıların bir anlığına yeniden çizilmesi ve boşuna kare harcatması düzeltildi. (#520)
- Daha fazla hata düzeltmesi ve iyileştirme.

#### Uyumluluk
- **Distant Horizons**: *Gizli Canlıları Atla*'nın onun tepelerinin arkasındaki her canlıyı boşuna çizmesi düzeltildi; harcadıkları kare hızı geri geldi. (OpenGL ile Minecraft 26.3, gölgelendiriciler olmadan.) (#520)
- **Distant Horizons**: Görüş mesafesinin kenarındaki suyun onun suyuna karşı titremesi düzeltildi. (Minecraft 26.3, Iris olmadan.) (#520)

## 0.21.0 — 2026-12-16

### İstemci

#### Düzeltmeler
- Bir süredir keşfedilen bir dünyada ya da çok sayıda canlı paylaşan bir sunucuda, uzak canlıların kopyalarının gerçek canlının hemen yanında bile animasyonlarını oynatarak sonsuza dek yerlerinde donup kalması düzeltildi. (#503)
- Tahmini canlıların ikişer üçer tam olarak aynı yerde durması ya da o zamandan beri keşfedilmiş topraklarda, örneğin başka bir boyuta yapılan bir yolculuktan sonra, gerçek canlının tam üstünde durması düzeltildi. (#503)
- Başka bir modun değiştirdiği ya da dünyaya almadığı bir canlının, *Tümünü Unut* sonrasında bile, uzakta gerçeğinin yanında sonsuza dek çizili kalması düzeltildi. (#503)
- Daha fazla hata düzeltmesi ve iyileştirme.

## 0.20.1 — 2026-12-15

### İstemci

#### Uyumluluk
- **Hybrid Aquatic ve diğer modlar**: Uzakta oturan ya da bir bineğe binmiş bir oyuncu göründüğünde oluşan çökme düzeltildi. (Minecraft 1.20.1 ile 1.21.1 arası.) (#465)

## 0.20.0 — 2026-12-06

Oktahedral Mod ile baştan yenilenen basit resimler ve kare hızınızı çok daha az yoran büyük uzak canlı kalabalıkları.

### İstemci

#### Eklenenler
- Karşınızda Oktahedral Mod! Uzaktaki canlılar ve varlıklar her yönden ve yukarıdan resmedilir; böylece basit resimleri artık bir açıdan diğerine atlamaz ve bir tepeden ya da kuleden bakınca da doğru görünür. *Oktahedral Ayarlar...* kaç resim alınacağını belirler; deneyseldir, varsayılan olarak açıktır ve daha fazla video belleği kullanır. (#388)
- Çömelen, yüzen, oturan ve yatan uzak oyuncuların basit resimleri eklendi; böylece uzaktaki bir oyuncu ayakta duran bir resme dönüşmek yerine doğru şeklini korur (*Oyuncu Duruşları*, varsayılan olarak açık; video belleğinden tasarruf etmek için kapatın). (Minecraft 1.21.2 ve sonrası.) (#414)
- *Tahmini Canlılar* açıkken End'in uzak adalarına Enderman'ler eklendi: gerçek konumları değil, bir tahmin. (#386)
- *Uzaktaki Canlılar ve Varlıklar* içine bir kategorideki canlıları (düşman, dost, su ya da diğer) listeleyen bir *Filtre* düğmesi eklendi; *Tümünü gizle* ardından diğer modların balıkları ve mürekkep balıkları dahil hepsini tek tıkla gizler. (#385)
- *Canlıları Tahmin Et* ve *Yakın Canlıları Tara* işlemlerini izlemek için bir ekran eklendi: dünyadaki bir çit tamamlanan yığınları ilerledikçe gösterir ve *Durdur* işlemi istediğiniz an bitirir. Tüm yığınlar zaten tahmin edildiyse *Başlat* gri olur ve yeni bir tahmin önceden tamamlanan yığınları atlar. (#389)

#### Değişiklikler
- Basit resimler çok daha hızlı ve çoğunlukla oyunun yanında, önce en yakın ve görüş alanındakiler hazırlanıyor; böylece takılmalar kısalıyor (en hızlısı Minecraft 1.21.11 ve sonrasında). Sohbetteki bir mesaj ilk hazırlık konusunda uyarır ve canlılar beklerken artık tam model olarak gösterilmez. (#388, #414)
- Büyük uzak canlı kalabalıkları her karede daha az yük getiriyor ve hangilerinin çizileceğini seçmek artık oyunu her saniye birkaç milisaniye durdurmuyor. (#406, #415)
- Etrafınızda dinlenen çevrim dışı oyuncular oyunun zamanının yaklaşık yarısı kadarını alıyor. (#415)
- Her hazır ayar artık *Oktahedral Mod*'u açıyor ve canlıları, oyunun yakınınızda kendisinin çizdikleri dahil, 24 bloktan (Patates) 64 bloğa (Ultra) kadar basitleştiriyor; özel ayarlar kendi değerlerini korur. (#388)
- Dürbünle bakıldığında uzaktaki canlılar ve varlıklar ekranda büyük göründükleri sürece tam modellerini korur; yalnızca çok küçük olanlar hâlâ basitleştirilir. (#414)
- *Resim Önizleme*'nin adı artık *Basit Resimler*: her canlı ve varlık kendi kartında döner, resimlerinin oktahedral mi klasik mi olduğunu gösterir ve bir tıklama onun için alınan tüm resimleri gösterir. (#388)
- Uzaktaki bir canlının orada olmadığı anlaşıldığında çıkan duman bulutu artık varsayılan olarak kapalı; geri getirmek için canlıların *Gelişmiş* ayarlarında *Kaybolurken Duman*'ı açın. (#392)

#### Düzeltmeler
- Kuşların basamakların ve merdivenlerin yarım blok üstünde havada durması düzeltildi. (#422)
- Devlerin, atların ve diğer büyük canlıların *Basitleştirme Mesafesi*'nin ötesinde, yakındayken ya da *En Az Boyut* artırıldığında yeniden tam modele dönmesi düzeltildi. (#388)
- Tüccar lamalarının ve kayışla bağlı diğer canlıların görüş mesafesinin ötesinde kaybolması düzeltildi. (Minecraft 1.21.5 ve sonrası.) (#395)
- Arkanızı döndüğünüzde oyunun etrafınızda çizdiği canlıların basit resimlerini beklemesi düzeltildi. (#414)
- *Uzaktaki Canlılar ve Varlıklar* içinde *Durağan* ayarlı bir canlıya tıklamanın onu gizlemek yerine yeniden *Dolaşan* yapması düzeltildi. (Minecraft 1.21.10 ve öncesi.) (#385)
- *Uzaktaki Canlılar ve Varlıklar* içindeki *Canlılar* ve *Varlıklar* sekmelerinin düğme yerine yalnızca metin olarak görünmesi düzeltildi. (Minecraft 1.20.1.) (#385)
- Daha fazla hata düzeltmesi ve iyileştirme.

#### Uyumluluk
- **Distant Horizons**: Onun uzak arazisindeki canlıların, toprakları daha az ayrıntıyla sakladığı yerlerde, *Yalnızca Arazi Üstünde* ile boşluğun üzerindeymiş gibi gizlenmesi düzeltildi. (#387)
- **Voxy ve Distant Horizons**: Yeni topraklar keşfederken tahmini canlıların, dürbünle de, uzun süre görünmez kalması düzeltildi; arazilerinin bir kez gösterildiği yerlerde canlılar artık sonraki oturumlarda da hemen beliriyor. (#387)
- **Forge**: Modun hiçbir şey yapmaması düzeltildi: oyun açılırken bir uyarı, ham anahtarlar gösteren menüler ve Minecraft 1.21.6'dan itibaren hiç uzak canlı ya da oyuncu olmaması. (Minecraft 1.20.4 ve sonrası.) (#391)
- **Forge ve NeoForge**: *Ayarlar* ekranındaki *Living Horizon...* düğmesinin, menülerinden birinden döndükten sonra *Bitti* ile üst üste binmesi düzeltildi. (#376)
- **Gölgelendirici paketleri**: Oktahedral Mod, paket tarafından aydınlatılan en yakın resmi gösterir. (#388)
- **NVIDIA ekran kartları**: *Gizli Canlıları Atla*'nın canlıları arazinin arkasında gizlemek için çok daha yavaş bir yönteme geçmesi ve yüzlerce uzak canlıyla çok fazla kareye mal olması düzeltildi. (Minecraft 26.3.) (#414)

## 0.19.0 — 2026-11-28

Yürümeye devam eden basit resimler, oyuncu listesinde çevrim dışı oyuncular ve en zayıf bilgisayarlar için yeni *Patates* hazır ayarı.

### Sunucu

#### Eklenenler
- Modu olan oyuncuların oyuncu listesine (Tab) çevrim dışı oyuncular eklendi. Sunucu sahipleri bu listeyi `config/livinghorizon-server.json` içindeki `offlineInTabList` ile çevrim içi olanlara ayırabilir; modun eski bir sürümünü kullanan oyuncular onları her zaman listeler. (#361)

### İstemci

#### Eklenenler
- Karşınızda hareketli basit resimler! Basit resim olarak çizilen uzaktaki canlılar, oyuncular ve varlıklar artık tek bir duruşta donmuş halde kaymak yerine yürüyor, bineklerinin bacakları hareket ederken biniyor ve teknelerinde kürek çekiyor. Hareket eden her biri resimleri için üç kat video belleği kullanır; *Hareketli Resim Mesafesi* ne kadar uzağa kadar hareket edeceklerini belirler, *Hareketli Resimler* bunu kapatır ve *Resim Önizleme...* hangilerinin hareketli olduğunu gösterir. (#353)
- Oyundan çıkan oyuncular oyuncu listesine (Tab) eklendi: çevrim içi olanlardan sonra, kafaları ve gri adlarıyla, en son çıkan en başta. *Listede Çevrim Dışı* ile kapatın; bir dünyada tek başınayken bile, gösterecek çevrim dışı oyuncu varsa liste artık açılır. (#361)
- En zayıf bilgisayarlar için her şeyi en düşüğe ayarlayan *Patates* hazır ayarı eklendi: uzaktaki canlıların neredeyse hepsi o zaman tam model yerine hâlâ yürüyen bir basit resimdir. (#353)

#### Değişiklikler
- Oyuncuların nadiren değiştirdiği ayarlar artık her bölümdeki *Gelişmiş...* düğmesinin arkasında, hem modun ekranında hem de Sodium'un görüntü ayarlarındaki sayfasında; *Hata Ayıklama Seçenekleri* yalnızca modun ne yaptığını görme araçlarını tutuyor. Hiçbir ayarın değeri değişmiyor. (#378)
- Tüm Minecraft sürümleri ve yükleyiciler artık beta olarak yayımlanıyor; böylece CurseForge'da ve alfa sürümleri gizleyen başlatıcılarda görünüyorlar. (#375)
- Çevrim dışı oyuncuların üstündeki adın ardındaki (çevrim dışı) artık *Çevrim Dışı İşareti* ile gizlenebilir; yalnızca adları kalır. (#361)
- Uzaktaki çevrim içi oyuncular artık resim devreye girerken bir anda dönmek yerine, canlılar gibi, basit resimlerinin onları gösterdiği açıya yumuşakça dönüyor ve her figür, *Basitleştirme Mesafesi* ne olursa olsun, dönmek için aynı birkaç bloğu kullanıyor. (Çevrim içi oyuncular için Minecraft 1.21.2 ve sonrası.) (#353)
- Gördüğünüz uzak bir canlı aslında artık orada değilse (siz yokken öldüyse ya da uzaklaştıysa), artık bir anda silinmek yerine oyunun *Parçacıklar* ayarına uyarak oyunun duman bulutuyla kayboluyor; Enderman'ler ise ışınlanarak gidiyor. (#377)

#### Düzeltmeler
- Modeli hitbox'ından çok daha büyük olan boss'lar gibi diğer modların dev canlılarının, ortaları ekrandan çıkar çıkmaz ya da bir tepe ayaklarını gizler gizlemez uzakta kaybolması düzeltildi: artık bir kısmı görüş alanındayken görünüyorlar. (#373)
- Uzakta görüş alanına giren canlıların bir anlığına havada belirip sonra yerlerine sıçraması düzeltildi. (#377)
- Daha fazla hata düzeltmesi ve iyileştirme.

#### Uyumluluk
- **GeckoLib**: Naturalist gibi onu kullanan modların canlıları artık görüş mesafesinin ötesinde kaybolmak yerine uzakta ve basit resimler olarak (*Basit Canlılar*) gösteriliyor (Minecraft 1.21.2 ile 1.21.8 arası) ve hareket ederken durma pozlarında kaymak yerine yürüme animasyonlarını oynatıyor (Minecraft 1.20.1 ile 1.21.4 arası). (#372)
- **Fresh Animations**: Uzaktaki canlıların basit resimlerinin eğik, başı aşağıda ya da her açıdan farklı bir duruşta olması düzeltildi: artık her yönden aynı şekilde dimdik duruyorlar ve bazen başka bir canlınınkini almak yerine paketten gelen kendi görünümlerini, boynuzları dahil, koruyorlar. (#353)
- **The Graveyard**: Uzaktaki kargaların, kuzgunların ve saksağanların yerde yürümesi düzeltildi: artık uçuyor ve kanat çırpıyorlar. (#372)
- **Useless Reptile**: Uzaktaki ejderhaların kanatları ve bacakları açık hâlde kaskatı durması düzeltildi: artık animasyonlarını oynatıyorlar. (Minecraft 1.21.11 ve sonrası.) (#372)

## 0.18.1 — 2026-11-24

### İstemci

#### Uyumluluk
- **Entity Model Features**: Onları canlandıran bir kaynak paketiyle, Living Horizon'ın çizdiği oyuncuların ve canlıların yalnızca kollarıyla, bacakları hareketsiz yürümesi düzeltildi: artık paketin öngördüğü gibi hareket ediyorlar ve oturan çevrim dışı oyuncuların bacakları bükülü kalıyor. (Minecraft 1.20.1 ile 1.21.1 arası.)
- **Entity Model Features ve Fresh Animations**: Uzaktaki aksolotlların, mürekkep balıklarının ve balıkların sudan çıkmış gibi yan yatıp çırpınması düzeltildi: artık normal yüzüyorlar.
- **Epic Fight**: Çevrim dışı oyuncuların hareket ederken tek bir pozda donup kalması düzeltildi: artık onun animasyonlarıyla yürüyor, oturuyor, uyuyor ve biniyorlar. (NeoForge, Minecraft 1.21.1, Epic Fight 21 ile.)
- **Entity Texture Features ve Entity Model Features**: Fresh Animations'ta olduğu gibi uzaktaki canlıların paketin dokularını kaybetmesi ya da hepsinin başka tek bir canlının dokusunu ve duruşunu alması düzeltildi. (Minecraft 1.20.1 ile 1.21.8 arası.)
- **Entity Texture Features**: Rastgele canlı dokuları içeren bir paketle, uzaktaki canlıların basit resimlerinin (*Basit Canlılar*) hepsinin ilk resmedilenin dokusunu taşıması düzeltildi: artık her biri kendi dokusunu koruyor.

## 0.18.0 — 2026-11-21

Yenilenen kuşlar: kendi başlarına basitleştiriliyor, kare hızınızı çok daha az yoruyor ve tüm uzak manzaraya yerleşiyor.

### İstemci

#### Eklenenler
- *Performans* bölümüne, varsayılan olarak açık ve uzaktaki 3B kuşları canlılar gibi basit resimler olarak çizen *Basit Kuşlar* eklendi. Kendi başına çalışır (uzaktaki oyuncular, canlılar ve varlıklar kapalıyken kuşlar tam model kalıyordu) ve konmuş kuşlar artık *Basitleştirme Boyutu*'nun söylediğinden daha uzakta tam model kalmak yerine ekranda gerçekten kapladıkları boyutta değişiyor. (#356)

#### Değişiklikler
- Kuşlar artık çok daha az kareye mal oluyor: yalnızca onları görebileceğiniz yerlerde uçuyorlar (Voxy, Distant Horizons ya da başka bir uzak arazi modu olmadan, sisin zaten gizlediği görüş mesafesinin ötesinde hiçbiri tutulmuyor), basit resimleri oyunlar arasında kaydediliyor, böylece bir dünyaya girmek artık birkaç saniye takılmıyor ve 3B kuşları ve resimlerini çizmek, gölgelendiricilerle de, daha az iş gerektiriyor. (#356)

#### Düzeltmeler
- Uzaktaki oyuncular, canlılar ve varlıklar kapalıyken kuşların uzak arazinin tepelerinin içinden görünmesi düzeltildi. (Voxy, Distant Horizons ya da Lodistance ile.) (#356)
- Kuşların suyu, ağaçları, tarlaları ve kıyıları yalnızca çevrenizde bulması düzeltildi: artık onları görüş mesafenizin ötesinde Voxy ve Distant Horizons arazisinde de buluyorlar, böylece sürüler ve deniz kuşları tüm manzaraya yerleşiyor. (#355)
- Uzak canlıların kopyalarının, yanlarına döndüğünüzde birkaç saniye gizli kalması düzeltildi: kopya artık gerçek canlının durduğu yere acele ediyor, böylece gerçek canlı daha erken ve sıçramadan devralıyor; artık orada olmayan bir canlının kopyası bir saniyeden kısa sürede kayboluyor. (#346)
- Canlıları yalnızca birkaç düzine blok içinde gönderen sunucularda canlıların tamamen kaybolması düzeltildi: uzaklaştığınız canlılar artık yalnızca hızla uzaklaştığınızda değil, her zaman uzakta kalıyor. (#346)
- *Varlık Mesafesi* %100'ün altındayken tavuk, kedi ve kurt gibi küçük canlıların, Living Horizon devralmadan önce birkaç blok boyunca kaybolması düzeltildi. (#346)
- Daha fazla hata düzeltmesi ve iyileştirme.

#### Uyumluluk
- **Fresh Animations**: Onun oyuncu modeliyle çevrim dışı oyuncuların yürürken uçan robotlara benzemesi ya da yere gömülmesi düzeltildi; artık minderlere ve halılara doğru şekilde oturuyorlar. (#348)

## 0.17.0 — 2026-11-20

Binlerce uzak canlıyla daha akıcı bir oyun, düzenli takılmalara son ve yeraltındaki canlıları gizleme seçeneği.

### Sunucu

#### Uyumluluk
- **Minecraft Comes Alive**: Sunucu artık her oyuncunun orada seçtiği görünümü, oyuncu çevrim dışı olur olmaz paylaşıyor; böylece modu kullanan oyuncular çevrim dışı oyuncuları, kendileri katılmadan önce ayrılanlar dahil, Minecraft Comes Alive'ın çizdiği gibi görüyor. (#341)

### İstemci

#### Eklenenler
- Oyun içi değişiklik günlüğü yalnızca İngilizce ve Fransızca yerine Living Horizon'ın çevrildiği tüm dillerde eklendi. Oyunun dilini izler, diğer dillerde İngilizce gösterir. (#340)
- `config/livinghorizon.json` dosyasına, uzakta asla gösterilmeyen canlıların kimliğe göre (`"minecraft:pig"`) ya da bir modun tamamı için (`"cobblemon:*"`) yazıldığı bir `hiddenMobs` listesi eklendi; böylece mod paketleri seçimlerini kısa tek bir listeyle paylaşabilir. *Canlılar ve Varlıklar...* içinde *Gizli* yapılan canlılar da bu listeye eklenir. (#292)
- Varsayılan olarak kapalı, mağaralardaki, madenlerdeki ve mahzenlerdeki uzak canlıların çizilmesini durduran *Yeraltındakileri Gizle* eklendi; oyunu hafifletir ve *En Fazla Canlı* sınırını yüzeydekilere bırakır. Varsayılan olarak atanmamış bir tuş onu oyun içinde açıp kapatır; Nether ve End bundan asla etkilenmez. (#90)

#### Değişiklikler
- Living Horizon'ın hatırladığı canlılar ve çevrim dışı oyuncular artık arka planda kaydediliyor; oyun dakikada bir ya da oyuncular çevrim dışı olurken takılmıyor.
- Uzaktaki canlıları uzak arazinin arkasında gizlemek artık yalnızca ekranın onların bulunduğu kısmında çalışıyor; bu, özellikle yüksek çözünürlüklerde biraz daha fazla performans sağlıyor. (Minecraft 1.21.9 ve sonrası; Voxy ve gölgelendiricilerle, Distant Horizons ile ya da Lodistance ile.) (#199)
- Living Horizon'ın çok sayıda canlı hatırladığı bir dünyayı açmak ya da böyle bir sunucuya katılmak artık oyunu bir anlığına dondurmuyor: canlılar okunur okunmaz beliriyor. (#335)
- Görüş alanınızdan çıkarken hâlâ hareket eden bir vagon artık onu en son gördüğünüz yerde durmak yerine, oyunun onu ilerletmeye devam edeceği kadar rayları üzerinde yoluna devam ediyor; bu, *Canlılar ve Varlıklar...* içinde açılan vagonlar için geçerlidir. (#120)
- 0.13'ten önceki sürümlerin varsayılan olarak gizlediği diğer modların canavarları artık diğer tüm canlılar gibi uzakta gösteriliyor; bazılarını kendiniz kapatmışsanız *Canlılar ve Varlıklar...* içinden yeniden gizleyin. (#292)
- Çok sayıda uzak canlı ya da çevrim dışı oyuncu gösterilecekken bir sunucuya katılmak artık oyunu bir anlığına dondurmuyor: ilk birkaç saniye içinde beliriyorlar.
- Işınlanmak, boyut değiştirmek ya da elitrayla hızlı uçmak, Living Horizon geride bıraktığınız çok sayıda canlıyı hatırlarken artık oyunu takıltmıyor.
- Görüş alanında tahmini canlılar dahil binlerce uzak canlı varken Living Horizon artık her karede onlara yaklaşık yarısı kadar zaman harcıyor, hangilerinin gösterileceğini seçmek ve onları hareket ettirmek için de daha az; fark en çok yüksek bir *En Fazla Canlı* ya da *Canlı Görüş Mesafesi* ile hissedilir. (#323)

#### Düzeltmeler
- Siz onlara doğru yürürken yarasaların uzaklaşmaması ve uçan kuşların ve yarasaların elinizin erişebileceği mesafeye girip aralarında durup kolunuzu içlerinden geçirebilmeniz düzeltildi. (#41)
- Görüşünüzün dışında ölen bir canlının birkaç saniyeliğine uzakta geri gelmesi düzeltildi. (Tek oyunculu.) (#323)
- Uzaktaki Ender Ejderhası'nın kanatları kıpırdamadan kaskatı süzülmesi düzeltildi: artık kanat çırpıyor, başı önde uçuyor, dönerken boynunu ve kuyruğunu büküyor ve gerçeği gibi geniş daireler çizerek süzülüyor; ayrıca basit resim yerine her zaman tam modelini koruyor. (#337)
- Yerel ağ dünyasını açan oyuncu *Varlık Mesafesi*'ni düşürdükten sonra uzaktaki canlıların tamamen ya da onlara geri yürürken yolun bir kısmında kaybolması düzeltildi. (#283)
- Uzaktaki canlıların, Nether'in havasında süzülen mürekkep balıkları gibi, onları gördüğünüzden başka bir boyutta belirmesi düzeltildi. (#344)
- Bir tekneye ya da vagona binmiş canlıların uzakta kaybolması ya da kendi başlarına yürüyüp gitmesi düzeltildi: artık araç nereye giderse gitsin içinde oturuyorlar. (#120)
- Bir kenardan ittiğiniz çevrim dışı bir oyuncunun düşmek yerine kenarda havada asılı kalması düzeltildi. (#338)
- Yakınınızdaki çevrim dışı oyuncuların, görünümleri ya da kıyafetleri belirdiğinde çevrim dışı oldukları yere birkaç blok geri sıçraması düzeltildi: yeni görünümleriyle bulundukları yerden devam ediyorlar. (#338)
- Çevrim içi diğer oyuncuların, oyun onları gösterdiği sürece tam modellerini koruması düzeltildi: artık *Basit Oyuncular* açıkken, varsayılan olarak olduğu gibi, canlılar gibi *Basitleştirme Mesafesi*'nin ötesinde ya da *Basitleştirme Boyutu*'nun altında basit resimlere dönüşüyorlar. (#336)
- Daha fazla hata düzeltmesi ve iyileştirme.

#### Uyumluluk
- **Ambient Birds**: Kuşlarının görüş mesafenizin ötesinde gökyüzünde donup kalması düzeltildi: artık kanatları açık uçmaya devam ediyorlar. (#251)
- **Lycanites Mobs**: Jouste, Krake ya da Bobeko gibi uzak canlıların kaybolması ya da Voxy'nin veya Distant Horizons'ın tepelerinin içinden görünmesi düzeltildi: artık basit resimler olarak beliriyor ve tepelerin arkasında doğru şekilde gizleniyorlar. (Forge, Minecraft 1.20.1.) (#255)
- **Mac ve eski ekran kartları**: Bir dünyaya katıldıktan yaklaşık bir saniye sonra oluşan çökme düzeltildi; uzaktaki canlılar orada da uzak arazinin arkasında gizlenmeye devam ediyor ve *Gizli Canlıları Atla* çalışmayı sürdürüyor. (#334)
- **Minecraft Comes Alive**: Çevrim dışı oyuncuların seçtikleri köylü ya da özel oyuncu modeli yerine sade görünümleriyle gösterilmesi düzeltildi; siz katılmadan önce çevrim dışı olan oyuncular için modun sunucuda da olması gerekir. (#341)
- **Valkyrien Skies**: Bir gemideki koltukların, araçların ve binicilerin uzakta, gemilerinden uzak yanlış bir yerde süzülmesi düzeltildi. (Minecraft 1.20.1.) (#255)

## 0.16.0 — 2026-11-05

Çevrim dışı oyuncular etrafınızda hayat buluyor ve üç uzak arazi modu daha destekleniyor: Lodistance, Far View ve Ecstatic.

### İstemci

#### Eklenenler
- Çevrim dışı oyuncuları üzerlerine yürüyerek yolunuzdan itme eklendi; yalnızca sizin oyununuzda var oldukları için sizi asla geri itmezler.
- Çevrim dışı oyuncuların balık tutması eklendi: suya yakınken su kenarında durup bir süre balık tutabilirler; aynı kıyı boyunca aynı anda yalnızca biri.
- Çevrim dışı oyuncuların yağmurdan korunması eklendi: bazıları ulaşabilecekleri bir çatının ya da ağacın altına yürür ve yağmur dinene kadar orada bekler, diğerleri her zamanki gibi devam eder.
- Çevrim dışı oyuncuların ateşin başında toplanması eklendi: akşamları ulaşabilecekleri bir kamp ateşinin ya da ocağın önünde, her biri kendi yerinde dururlar.
- Çevrim dışı oyuncuların sohbet etmesi eklendi: birbirine yakın iki oyuncu birbirine doğru yürüyüp bir süre yüz yüze sohbet edebilir; aynı anda asla ikiden fazla olmaz ve aynı bölgede yalnızca bir sohbet olur.
- Çevrim dışı oyuncuların size bakması eklendi: onlara yakından baktığınızda dönüp size bakarlar ve size dönük olan biri siz eğildiğinizde o da eğilir.

#### Değişiklikler
- Çevrim dışı oyuncular artık geceleri yere uzanmak yerine ulaşabilecekleri bir yatakta uyuyor ya da ayakta kalıyor.
- Shippy Ships'in yelkenli gemileri gibi uzun teknelerin ve araçların basit resimleri artık daha net ve kalyon gibi en uzunları da, performansa daha ağır gelen tam model olarak hep çizilmek yerine, kendi resimlerine kavuşuyor.
- Uzaktaki canlılar ve oyuncular, basit resimlerinin yerlerini aldığı mesafeye yaklaştıkça, geçiş anında birden dönmek yerine resmin onları gösterdiği açıya artık yavaş yavaş dönüyor; böylece 3B modelden resme geçiş daha az fark ediliyor.

#### Düzeltmeler
- Siz uzaklaştığınızda çevrim dışı oyuncuların çevrim dışı oldukları yere geri yürümesi ya da kıpırdamadan durması düzeltildi: artık bulundukları yerde gezinmeye devam ediyorlar; gezinmeye yer olmayan yerlerde birkaç adım atıyor, geri dönüyor ya da bir süre oturuyorlar.
- Daha fazla hata düzeltmesi ve iyileştirme.

#### Uyumluluk
- **Lodistance**: Desteği eklendi. Uzaktaki canlılar ve oyuncular onun uzak arazisinin arkasında herhangi bir tepenin arkasındaymış gibi gizlenir ve sisine karışır; uzaktaki canlılar da Voxy ve Distant Horizons'ta olduğu gibi onun zemininde yürür. (Minecraft 26.3, OpenGL ile, gölgelendiriciler olmadan.)
- **Far View**: Desteği eklendi. Uzaktaki canlılar artık görüş mesafesinin ötesinde gizlenmek yerine onun uzak arazisinde görünür, üzerinde yürür ve tepelerinin arkasında gizlenir; 128 blok ile görüş mesafesi arasında kutu olarak çizdiği canlılar da artık üst üste iki kez gösterilmiyor. (Forge ve NeoForge, Minecraft 1.20.1 ile 1.21.4 arası.)
- **Ecstatic**: Desteği eklendi. Uzaktaki canlılar artık görüş mesafesinin ötesinde kaybolmak yerine onun arazisinde belirir, zemininde yürür, tepelerinin arkasında doğru şekilde gizlenir, önlerinde görünür kalır ve sisine karışır. (NeoForge, Minecraft 1.21.1, tek oyunculu; sis için gölgelendiriciler olmadan.)
- **Gölgelendirici paketleri**: Photon'da *Normal Mapping* açıkken olduğu gibi normal haritalarını okuyan paketlerin basit resimleri aydınlatması eklendi: düz ve daha karanlık görünmek yerine 3B modelleri gibi bir yüzü güneşte, öbürü gölgede. Bu resimler iki kat video belleği kullanır; yeni *Gölgelendirici Işığı* ayarı bunu kapatır. (Minecraft 1.21.6 ve sonrası.)
- **NeoForge**: Minecraft 1.21.4 ve 1.21.11 sürümleri artık beta olarak yayımlanıyor; böylece CurseForge'da ve alfa sürümleri gizleyen başlatıcılarda görünüyorlar.
- **Forge**: Çevrim dışı bir oyuncuya nişan almanın hiçbir şey göstermemesi düzeltildi: artık adını ve en son ne zaman görüldüğünü gösteriyor. (Forge, Minecraft 1.20.1 ile 1.20.4 arası.)
- **Bobby**: Uzaktaki canlıların, Bobby'nin sakladığı arazinin üzerinde, sunucunun onları gönderdiği mesafenin hemen ötesinde kaybolması ve uzaktaki oyuncuların bu mesafenin dışına yürürken yarı yolda durması düzeltildi.
- **Shippy Ships**: Kalyonun görüş mesafesinden çıkar çıkmaz kaybolması düzeltildi: artık modun diğer gemileri gibi uzakta bıraktığınız yerde görünür kalıyor.

## 0.15.0 — 2026-10-31

Tahmini canlılar henüz kimsenin keşfetmediği toprakları dolduruyor; ayarlar ise elle girilen değerlere, dünyada bir mesafe önizlemesine ve daha güvenli sınırlara kavuşuyor.

### Sunucu

#### Eklenenler
- Keşfedilmemiş topraklarda canlılar eklendi: sunucu, oyuncularına dünyanın henüz kimsenin keşfetmediği bölgelere yerleştireceği canlıları, varsayılan olarak her birinin çevresinde 512 bloğa kadar gösterir. Tohumdan tahmin edilirler ve oraya vardığınızda farklı olabilir ya da hiç olmayabilirler; sunucu ayarlarından kapatın ya da menzilini değiştirin.
- Varsayılan olarak kapalı tohum paylaşımı eklendi: sunucu, dünya tohumunu modu kullanan oyuncularla paylaşabilir; böylece onların oyunu, dürbünle ya da *Canlıları Tahmin Et* ile, canlıları her yerde kendi başına tahmin edebilir. Tohumu bilmek dünyayla ilgili her şeyi ortaya çıkarır.

#### Değişiklikler
- Sunucu artık hangi oyuncuların elitrayla uçtuğunu paylaşıyor; böylece uzak mesafede süzülürken gösteriliyorlar.

### İstemci

#### Eklenenler
- Karşınızda tahmini canlılar! Henüz kimsenin keşfetmediği bölgeler artık boş değil: Living Horizon, dünyanın oraya hangi canlıları yerleştireceğini *Canlı Görüş Mesafesi*'nin ulaştığı yere kadar tohumdan tahmin eder. Yalnızca bir tahmin; oraya vardığınızda farklı olabilir ya da hiç olmayabilirler. Tek oyunculuda ve modlu sunucularda; *Tahmini Canlılar* onları gizler.
- Dürbünle tahmini canlılar eklendi: dürbün, keşfedilmemiş bölgelerin tahmini canlılarını nişan aldığınız her yerde, ne kadar uzak olursa olsun gösterir. Bir sunucuda, sunucunun tohumunu paylaşması gerekir.
- Çevrenizdeki 1.024 yığına kadar tahmini canlıları bir anda gösteren ve sonraki oturumlarınız için saklayan *Canlıları Tahmin Et* düğmesi eklendi. Bir sunucuda, sunucunun tohumunu paylaşması gerekir.
- Modun ayarlarına, Discord'un yanında Modrinth, CurseForge, Nexus Mods ve resmî web sitesine kısayollar eklendi.
- Elle girilen değerler eklendi: *Sınırsız* ile biten kaydırıcılar (en fazla sayılar ve görüş mesafeleri) son adımlarının ötesinde bile klavyeyle yazılan bir değeri kabul ediyor ve Sodium'un sayfası da bunu gösteriyor. Tam bir değer girmek için kaydırıcıya sağ tıklayın; ok tuşları her kaydırıcıyı adım adım hareket ettirir.
- Mesafe önizlemesi eklendi: bir mesafe ayarının üzerine gelmek ya da onu değiştirmek, sınırını doğrudan dünyada, menünün arkasında gösterir.

#### Değişiklikler
- *Basitleştirme Mesafesi* artık kapatılabilir: canlılar, varlıklar, oyuncular ve kuşlar bu durumda yalnızca ekranda yeterince küçük göründüklerinde basit resimlere dönüşür.
- *En Fazla Canlı* artık *Sınırsız*'dan önce 4.000'e kadar çıkıyor.
- *Sınırsız* artık görüş mesafesi kaydırıcılarının solunda değil, 4.000 bloktan sonra sağ ucunda; böylece kaydırıcılar en kısa mesafeden en uzuna doğru okunuyor.
- Oyun artık canlı, varlık ya da çevrim dışı oyuncu sayısını veya bir görüş mesafesini, kare hızını ciddi şekilde düşürebilecek hatta oyunu çökertebilecek olan *Sınırsız*'a ayarlamadan önce onay istiyor. Sodium'un sayfasında soru *Uygula* ile birlikte gelir.
- Artık hiçbir ayar varsayılan olarak sınırsız değil: *Oyuncu Görüş Mesafesi*, *Animasyon Mesafesi* ve *Varlık Görüş Mesafesi* 4.000 blokta durur, *Yüksek* ve *Ultra* hazır ayarları en fazla 1.500 ve 3.000 canlı gösterir, *Ultra* 2.048 bloğa kadar; eski varsayılanlarda kalan ayarlar yenilerine geçer.
- Elitrayla uçan uzaktaki oyuncular artık havada dimdik koşmak yerine kanatları açık, gerçek bir uçuş duruşunda gösteriliyor.
- Bir kaynak paketi kapatılıp yeniden açıldığında canlıların basit resimleri artık yeniden oluşturulmuyor ve kaynakların yüklenmesi artık bunlar aranırken oyunu dondurmuyor.
- Çok büyük canlılar artık ekranda hâlâ büyük göründükleri sürece köşeli bir basit resme dönüşmek yerine tam 3B modellerini koruyor.

#### Düzeltmeler
- Tahmini olanlar dahil uzaktaki canlıların, bir dünya açıldıktan sonraki bir süre boyunca, binlerce tahmini canlının arasında ya da Voxy veya Distant Horizons geç yanıt verdiğinde, uzak arazide altlarında hiçbir şey yokmuş gibi gizlenmesi düzeltildi.
- Suyun ortasında çevrim dışı olan bir oyuncunun, siz uzaklaştığınızda teknesini kaybetmesi düzeltildi: tekneyi yakında da uzakta da, bir sonraki oyununuzda da korur.
- Havadayken, elitrayla süzülürken ya da düşerken çevrim dışı olan bir oyuncunun, siz uzaklaştığınızda oraya geri çıkması düzeltildi: altındaki zeminde dinlenir, Voxy veya Distant Horizons ile siz yaklaşmadan önce bile.
- *Animasyon Mesafesi*'nin ötesindeki ya da *Animasyon Eşiği*'nden küçük uzak canlıların bacakları kıpırdamadan ileri geri kayıp titremesi düzeltildi: bulundukları yerde duruyor ve yeniden yeterince yakın olduklarında durdukları yerden yürümeye devam ediyorlar.
- Daha fazla hata düzeltmesi ve iyileştirme.

#### Uyumluluk
- **Distant Horizons**: Uzaktaki canlıların onun sisli manzarasının önünde keskin biçimde göze batması düzeltildi: artık arazisiyle aynı sisi alıyor ve onunla birlikte soluyorlar. (Gölgelendiriciler olmadan.)
- **Ice and Fire**: Ejderhalar, amfiterler ve hipogrifler artık kâbuslar ve uçaklar gibi alttan ve üstten görülen basit resimlere sahip; böylece tepenizden uçarken ya da yukarıdan bakıldığında doğru görünüyorlar. Uzaktaki ejderhaların bacaklarının ya da bir kanadının yakın çekimi olarak resmedilmesi düzeltildi: artık gerçek boyutlarında bütün resimleri var, farklı yaşlardaki ejderhalar artık tek bir resmi paylaşmıyor ve deniz yılanları kesik bir resim yerine 3B modellerini koruyor.

## 0.14.0 — 2026-10-29

Tekneler, araçlar ve mankenler kendi ayarlarına ve basit resimlerine kavuşuyor; değişiklik günlüğü de artık oyunun içinde.

### İstemci

#### Eklenenler
- Immersive Aircraft'ın uçakları gibi diğer modların araçları eklendi: artık tıpkı tekneler gibi görüş mesafesinin ötesinde bırakıldıkları yerde görünür kalıyorlar. Vagonlar gibi yönlendirmeden bindiğiniz araçlar varsayılan olarak kapalıdır ve *Canlılar ve Varlıklar...* içinden açılabilir.
- Canlılardan ayrı olarak tekneler, araçlar ve mankenler için kendi ayarları eklendi: gösterilip gösterilmeyecekleri, kaç tane ve ne kadar uzağa kadar. Görüş mesafeleri varsayılan olarak sınırsızdır.
- Canlılar ve varlıklar için ayrı basitleştirme eklendi: *Basit Varlıklar* artık iki seçenek, *Basit Canlılar* ve *Basit Varlıklar*. Tekneler, araçlar ve mankenler de artık uzakta, yukarıdan ya da aşağıdan görüldüklerinde dahil, basit resimlere dönüşebiliyor; *Basit Oyuncular* artık bağımsız ve resimler ekranının adı artık *Resim Önizleme...*, varlıklar için bir sekmesiyle.
- Oyun içi değişiklik günlüğü eklendi: modun ayarlarındaki, Sodium'un sayfasında da bulunan yeni bir düğme, oyundan çıkmadan her sürümde nelerin değiştiğini gösterir.

#### Değişiklikler
- Living Horizon olmayan ya da sürümü çok eski veya çok yeni olan bir sunucuya katılmak artık uzaktaki oyuncuların orada gösterilmeyeceğini söyleyen bir sohbet mesajı gösteriyor. *Oyuncuları Göster* kapalıysa görünmez.
- *Canlılar ve Varlıklar...* ekranı artık canlıları ve diğer varlıkları iki sekmeye ayırıyor; oradaki tekneler ve araçlar yalnızca gösterilir ya da gizlenir.
- *Canlılar ve Varlıklar...* içinde bir türü göstermek ya da gizlemek artık menüyü kapatmadan, arkadaki dünyada hemen etkili oluyor.
- *Uzaktaki Canlılar ve Varlıklar* ayarları artık üç bölüme ayrılıyor: *Genel*, *Canlılar* ve *Varlıklar*.
- *Basit Oyuncular* ile bir teknede, vagonda ya da uçakta veya bir mutlu ghastın üzerindeki uzak bir oyuncu artık her zaman yandan görünmek yerine yukarıdan ve aşağıdan doğru şekilde gösteriliyor.
- Uçuşun ortasında çevrim dışı olan bir oyuncu artık uçağıyla havada kalıyor; uçak duruyor mu yoksa hareket halinde mi olduğuna göre havada asılı durur ya da daireler çizer.
- *Resim Önizleme* ekranı artık her resmin nereden geldiğini (paylaşılan, önceki bir oturumdan yeniden kullanılan, yeni ya da kaydedilmemiş), ne zaman ve hangi dünyada oluşturulduğunu gösteriyor.
- Oturması söylenen kediler, kurtlar ve papağanlar artık kalkıp uzaklaşmak yerine uzakta oturmaya devam ediyor.

#### Düzeltmeler
- *Canlılar ve Varlıklar...* ekranını ana menüden açarken oluşan çökme düzeltildi. (Minecraft 26.x.)
- Immersive Aircraft'ın uçakları gibi bazı modların uzaktaki araçlarının ve canlılarının, siz yaklaşırken bir anlığına kararması düzeltildi.
- Uzaktaki bir oyuncunun modlu bir uçak gibi bineğinin ya da aracının yanında ikinci kez belirmesi düzeltildi.
- Daha fazla hata düzeltmesi ve iyileştirme.

## 0.13.0 — 2026-10-28

Artık her canlı varsayılan olarak ufukta yaşıyor, kâbuslar ve ghastlar orada uçuyor ve oyun uzak canlılarla daha akıcı çalışıyor.

### İstemci

#### Değişiklikler
- Living Horizon artık uzaktaki canlıların ve çevrim dışı oyuncuların nerede yürüyebileceğini oyunu yavaşlatmadan arka planda hesaplıyor.
- Uzaktaki kâbuslar artık havada hareketsiz asılı kalmak yerine gökyüzünde daireler çiziyor, ghastlar da yavaşça süzülüyor.
- Basit resim olarak kâbuslar ve ghastlar artık yalnızca yandan değil, kuşlar gibi alttan ve üstten de gösteriliyor.
- Oyun artık her karede her uzak canlı için boşa zaman harcamıyor. (Minecraft 26.2 ve sonrasında Vulkan, Minecraft 26.3'te Distant Horizons.)
- Canavarlar, yarasalar, balıklar ve diğer tüm canlılar artık varsayılan olarak uzakta gösteriliyor ve hayvanlar gibi dolaşıyor; örneğin Enderman'ler End boyunca görünür kalır. Gizlediğiniz canlılar gizli kalır.

#### Düzeltmeler
- *Uzaktaki Canlılar ve Varlıklar* ekranının altındaki düğmelerin üst üste binmesi düzeltildi; *Varsayılana Sıfırla* yeniden *Bitti*'nin solunda. (Minecraft 1.20.1.)
- Daha fazla hata düzeltmesi ve iyileştirme.

#### Uyumluluk
- **Voxy ve Distant Horizons**: Uzaktaki canlılar onların arazisinde gösterildiğinde oyun her karede grafik sürücüsünü daha az bekliyor. Kazanç en çok *Threaded optimization* açık NVIDIA kartlarında görülür.
- **Distant Horizons**: Bir geçitten geçtiğinizde ya da bir dünyadan ayrıldığınızda oyunun tamamen donması düzeltildi.

## 0.12.1 — 2026-10-27

### İstemci

#### Düzeltmeler
- `/livinghorizon benchmark` komutunun oyunculara sunulması düzeltildi: yalnızca modu test etmek içindir.
- Daha fazla hata düzeltmesi ve iyileştirme.

## 0.12.0 — 2026-10-23

Sunucu sahipleri artık Living Horizon'ın neyi paylaşacağını seçiyor ve uzak kalabalıklar yeni *Basitleştirme Boyutu* ile çok daha az yük getiriyor.

### Sunucu

#### Eklenenler
- Sunucu ayarları eklendi: Living Horizon'ın neyi paylaşacağını (çevrim içi oyuncular, çevrim dışı oyuncular ve canlılar), hangi mesafeye kadar, isterseniz yalnızca takım arkadaşları arasında ve hangi oyuncuların ya da boyutların asla paylaşılmayacağını seçin. Ayarlar `config/livinghorizon-server.json` dosyasında bulunur ve yeniden başlatmadan birkaç saniye içinde uygulanır.

#### Düzeltmeler
- Seyirci modundaki ya da görünmezlik etkisindeki oyuncuların diğerlerine uzakta ve çevrim dışı oldukları yerde görünmesi düzeltildi.

#### Uyumluluk
- **Forge**: Modu kullanan oyuncuların, modun da yüklü olduğu bir Forge sunucusundan "mismatched mod channel list" mesajıyla atılması düzeltildi. (Forge 1.20.2 ve sonrası.)

### İstemci

#### Eklenenler
- Modun ayarlarına, Sodium'un sayfasında da bulunan ve tek tıkla Living Horizon'ın Discord'una katılıp soru sormanızı ya da bir sorunu bildirmenizi sağlayan bir Discord düğmesi eklendi.
- Ayar ekranlarına ve hata ayıklama paneline, bir hata raporuna eklemek için kullanışlı olan Living Horizon sürümü eklendi.
- *Basitleştirme Boyutu* eklendi: uzaktaki canlılar, oyuncular ve kuşlar, *Basitleştirme Mesafesi*'nden önce bile, ekranda belirli bir boyuttan (varsayılan olarak 10 piksel) küçük görünür görünmez basit resimlere dönüşür. Zar zor görünen her şeyin çizimi çok daha hafifler.

#### Değişiklikler
- *Gizli Canlıları Atla*, ekranda çok sayıda uzak canlı ve oyuncu varken çok daha az yük getiriyor ve Living Horizon arka planda daha az iş yapıyor.
- Minecraft 1.21 ve 1.21.1 için Fabric, Quilt ve NeoForge sürümleri artık beta olarak yayımlanıyor; böylece CurseForge'da ve alfa sürümleri gizleyen başlatıcılarda görünüyorlar.
- Uzaktaki canlılar, oyuncular ve kuşlar artık her karede oyundan çok daha az bellek istiyor; bu da takılmaları azaltıyor.
- Arkanızdaki ya da görülemeyecek kadar küçük kuşlar artık çizilmiyor.

#### Düzeltmeler
- Uzaktaki canlıların, altlarında henüz arazi görünmeyen yerlerde, ister oyunun ister Voxy'nin ister Distant Horizons'ın arazisi olsun, boşlukta süzülerek çizilmesi düzeltildi.
- Daha fazla hata düzeltmesi ve iyileştirme.

#### Uyumluluk
- **Forge**: Tek oyunculu dünyaların açılır açılmaz "mismatched mod channel list" mesajıyla kapanması düzeltildi. (Forge 1.20.2 ve sonrası.)
- **Distant Horizons**: Tek oyunculuda uzaktaki canlıların onun tepelerinde ve dağlarında kaybolması ya da yürümeyi bırakması düzeltildi.

## 0.11.0 — 2026-10-22

Modun ne kadar yük getirdiğini ölçen bir kıyaslama ve hem sunucuda hem istemcide daha güvenli kayıtlar.

### Sunucu

#### Değişiklikler
- Sunucu, her oyuncuya hangi görünümlerin ve bineklerin gönderileceğini seçmek için daha az zaman harcıyor ve uzun çevrim dışı oyuncu listelerini oyun için fazla büyük tek bir mesaj yerine birkaç parça halinde gönderiyor.
- Bu sürümü çalıştıran bir sunucuda, uzaktaki oyuncuları görmek için oyuncuların da bu sürüme ihtiyacı var.

#### Düzeltmeler
- Sunucu okuyamadığında `livinghorizon-positions.dat` dosyasının üzerine yazılması düzeltildi: artık `livinghorizon-positions.dat.bad` olarak saklanıyor ve konsol bunu bildiriyor.

### İstemci

#### Eklenenler
- `/livinghorizon benchmark` komutu eklendi: modun her bölümünün dünyanızda ne kadar yük getirdiğini ölçer ve bir hata raporuna eklenecek bir rapor oluşturur.
- `/livinghorizon benchmark world` eklendi: canlılar ve çevrim dışı oyuncularla dolu, her zaman aynı olan bir test dünyası oluşturur; böylece ölçümler bir çalıştırmadan diğerine karşılaştırılabilir. Kendi dünyanıza dokunulmaz.
- *En Fazla Çevrim Dışı* eklendi: aynı anda kaç çevrim dışı oyuncunun gösterileceğini en yakından başlayarak sınırlar (varsayılan olarak 256). Diğerleri siz yaklaştıkça yeniden belirir.

#### Değişiklikler
- Sunucudaki mod sizinkine göre çok eski veya çok yeniyse günlük artık sunucuda mod olmadığını iddia etmek yerine hangisinin güncellenmesi gerektiğini söylüyor.
- Çevrim dışı oyuncuları uzakta göstermek daha az yük getiriyor ve tepelerin arkasında kalanlar artık çizilmiyor.

#### Düzeltmeler
- Çevrim dışı oyuncuların *Oyuncu Görüş Mesafesi*'nin ötesinde gösterilmesi düzeltildi.
- Uzaktaki mankenlerin, ister bir oyuncunun ister bir kaynak paketinin olsun, yakından taşıdıkları görünümü korumak yerine Alex'e dönüşmesi düzeltildi. (Minecraft 1.21.9 ve sonrası.)
- Uzaktaki mankenlerin pelerinlerinin yakındaki gibi aşağı sarkmak yerine havaya dikilmesi düzeltildi. (Minecraft 1.21.9 ve sonrası.)
- `livinghorizon.json` dosyasını elle düzenlerken yapılan bir hatanın dosyayı silmesi düzeltildi: artık `livinghorizon.json.bad` olarak saklanıyor ve günlük bunu bildiriyor.
- Oyun kayıt sırasında kapanırsa hatırlanan canlıların (Living Horizon'ın uzakta göstermeye devam ettiği canlılar) ve çevrim dışı oyuncuların dosyalarının bozulması düzeltildi. Bozuk bir dosya boşaltılmak yerine `.bad` olarak saklanır.
- Çok sayıda çevrim dışı oyuncusu olan bir sunucuya katılırken oyunun takılması düzeltildi.
- Kaydedilmiş bozuk bir basit resmin oyunun belleğini tüketmesi düzeltildi: artık yalnızca yeniden oluşturuluyor.
- Aether gibi modlu bir boyuttaki çevrim içi ve çevrim dışı oyuncuların Twilight Forest gibi başka bir boyutta gösterilmesi düzeltildi. Bir sunucuda, sunucunun da bu sürüme ihtiyacı var.
- Daha fazla hata düzeltmesi ve iyileştirme.

#### Uyumluluk
- **Photon ve Distant Horizons**: *Uzak Arazide Gizle* açıkken, uzaktaki bir canlı ya da oyuncu görüş alanındayken suyun çıplak, gölgeli tabanını ortaya çıkarması düzeltildi. (Minecraft 26.3.)
- **Oculus**: Bir gölgelendirici paketiyle uzaktaki canlıların Distant Horizons arazisinin arkasında kaybolması ve bunun görüş mesafesi arttıkça kötüleşmesi düzeltildi. (Forge.)
- **Entity Culling**: Entity Culling tek başına ya da Chloride ile birlikteyken uzaktaki canlıların ve oyuncuların başlarını çok hızlı sallaması düzeltildi.
- **Voxy**: Onun arazisindeki uzak canlıların belli bir mesafeden sonra sis rengine bürünmesi düzeltildi; artık çevrelerindeki manzarayla aynı sisi alıyorlar. (Gölgelendiriciler olmadan.)

## 0.10.0 — 2026-10-20

Karşınızda sunucularda Living Horizon: her oyuncu, her canlı ve her çevrim dışı oyuncu her mesafede paylaşılıyor.

### Sunucu

#### Eklenenler
- Karşınızda sunucularda Living Horizon! Jar dosyasını sunucunun `mods` klasörüne koyun (Fabric, Quilt, NeoForge veya Forge; Fabric ve Quilt'te Fabric API ile birlikte). Hiçbir kurulum gerekmez ve veri paketinin yerini alır.
- Gerçek zamanlı oyuncu paylaşımı eklendi: sunucu, her oyuncunun konumunu görünümü, zırhı, elindeki eşyalar ve bineğiyle birlikte saniyede beş kez modu kullanan oyunculara gönderir.
- Canlı paylaşımı eklendi: sunucu, her oyuncunun 2.048 blok çevresindeki canlıları, o oyuncunun hiç karşılaşmadıkları da dahil (hayvanlar, köylüler, golemler, huzurverenler ve tekneler), eyerleri, koşum takımları, zırhları ya da sandıklarıyla gönderir.
- Çevrim dışı oyuncu paylaşımı eklendi: sunucu her oyuncunun nerede çevrim dışı olduğunu, dış görünüşünü, bineğini ve ne zaman ayrıldığını hatırlar ve bunu sonradan katılanlar dahil herkese iletir.
- Kurulumdan önceki oyuncular eklendi: ilk başlatmada sunucu, dünyanın zaten tanıdığı oyuncuları bulur ve onları teçhizatlarıyla birlikte ayrıldıkları yerde çevrim dışı oyuncular olarak gösterir.
- Dünyayla birlikte kayıt eklendi: her şey dünya klasöründeki `livinghorizon-positions.dat` dosyasında tutulur. Bir canlı, yığını yüklendiğinde artık orada değilse unutulur.
- Yerel ağ dünyaları eklendi: yerel ağa açılan bir dünya, başka hiçbir şey kurmaya gerek kalmadan her şeyi ev sahibinin oyunu üzerinden paylaşır.
- Modu olmayan oyuncular yine de katılabilir; sunucu onlara hiçbir şey göndermez.
- Modu hem sunucuda hem de oyuncuların oyunlarında güncel tutun: sunucunun mesajlarını anlayamayan bir oyun onları yok sayar.
- Gizlilik: sunucu, her oyuncunun konumunu modu kullanan tüm oyuncularla, mesafe fark etmeksizin paylaşır. Oyuncularınızı bu konuda bilgilendirmeyi unutmayın.
- Veri paketi artık kullanılmıyor: onu dünyanın `datapacks` klasöründen kaldırın. Koordinatlar artık skor tablosundan geçmediği için skorlarda ya da kenar panelinde görünmüyor.

#### Düzeltmeler
- Bir sunucu ya da yerel ağ dünyası kapandığında hâlâ içinde olan oyuncuların kaybolması düzeltildi: artık bulundukları yerde çevrim dışı oyuncular olarak kalıyorlar.

### İstemci

#### Eklenenler
- Her mesafede her oyuncu eklendi: modlu bir sunucuda artık diğer tüm oyuncuları, nerede olurlarsa olsunlar, görünümleri, zırhları, ellerindeki eşyalar ve binekleriyle görürsünüz.
- Hiç karşılaşmadığınız canlılar eklendi: modlu bir sunucuda uzaktaki canlılar, yakınından hiç geçmediğiniz canlılar dahil, eyerleri, koşum takımları, zırhları ya da sandıklarıyla hemen belirir.
- Katıldığınız anda çevrim dışı oyuncular eklendi: siz gelmeden önce ayrılmış olsalar bile onları dış görünüşleri ve binekleriyle ayrıldıkları yerde görürsünüz.
- Tek oyunculuda çevrim dışı oyuncular eklendi: dünyanızın çevrim dışı oyuncuları, mod yüklenmeden öncekiler dahil, dünyayı açar açmaz belirir.
- Uzaktaki canlılar ve çevrim dışı oyuncular artık birkaç saniye sonra değil, katılır katılmaz beliriyor.
- Modu olmayan sunuculara yine de katılabilirsiniz: orada yalnızca daha önce karşılaştığınız canlılar gösterilir, uzaktaki oyuncular gösterilmez ve günlük bunu bir kez belirtir.

#### Değişiklikler
- Uzaktaki oyuncular artık yalnızca sunucunun paylaştığı konumlara göre yerleştiriliyor. Konum çubuğuna dayalı tahmin, *Kayıp Oyuncu Süresi* ayarıyla birlikte kaldırıldı.

#### Düzeltmeler
- Mutlu ghasta binen uzaktaki bir oyuncunun yanında ikinci bir ghast olması ve siz katıldığınızda zaten binmekte olan birinin havada asılı kalması düzeltildi.
- Uzaktaki binicisi indiğinde mutlu ghastın ilk binildiği yerde yeniden belirip geri uçması düzeltildi: artık bırakıldığı yerde kalıyor.
- Görünümünü değiştiren uzaktaki bir oyuncunun uzakta eskisini koruması düzeltildi.
- Teknedeyken çevrim dışı olan bir oyuncunun tekneyle aynı yöne bakmak yerine yan oturması düzeltildi.
- Ata binen uzaktaki bir oyuncunun, tam model ya da basit resim olarak, atın içine gömülmesi ya da sağrısına oturması düzeltildi.
- At üzerinde çevrim dışı olan bir oyuncunun, oturduğu atın yanında atın bir kopyasını bırakması düzeltildi.
- Daha fazla hata düzeltmesi ve iyileştirme.

#### Uyumluluk
- **Mod Menu**: Modun sayfasındaki Website ve Issues düğmelerinin gri görünmesi düzeltildi. (Fabric.)

## 0.9.0 — 2026-10-19

### Düzeltmeler
- Yüzerken çevrim dışı olan oyuncuların suyun içinde ayakta bırakılması düzeltildi: artık en yakın kıyıda bekliyor ya da kıyı 10 bloktan uzaktaysa bir teknede kürek çekiyorlar.
- Photon gibi bir gölgelendirici paketiyle, kürek çeken çevrim dışı oyuncuların çevresinde suyun saydamlaşması ve uzaktaki teknelerin çevresinde geniş bir kare halinde kaybolması düzeltildi.
- Uzakta kürek çeken çevrim dışı oyuncuların, basit resimleri hazırlanırken teknesiz duruyormuş gibi görünmesi düzeltildi.
- Daha fazla hata düzeltmesi ve iyileştirme.

## 0.8.0 — 2026-10-18

Çevrim dışı oyuncular bineklerine biniyor, uzaktaki oyuncular kendi ayarlarına kavuşuyor ve Living Horizon artık 12 dil daha konuşuyor.

### Eklenenler
- Uzaktaki canlılar basit resimlere dönüşmeye devam ederken uzaktaki oyuncuları tam 3B model olarak tutan *Basit Oyuncular* ayarı eklendi.
- 12 dil eklendi: Almanca, İspanyolca, İtalyanca, Brezilya Portekizcesi, Lehçe, Türkçe, Rusça, Ukraynaca, Basitleştirilmiş ve Geleneksel Çince, Japonca ve Korece.
- Çevrim dışı oyuncular için binekler eklendi: at üzerinde, teknede ya da mutlu ghastın üzerinde çevrim dışı olan bir oyuncu, ayrıldığı yerin çevresinde ona binmeye devam eder.
- Video belleği denetimi eklendi: *Basit Varlıklar...* ekranı, canlı ve oyuncu resimlerinin ne kadar video belleği kullandığını gösterir ve iki yeni ayar her biri için bir sınır belirler.

### Değişiklikler
- Her ayarın artık Minecraft'ın kendi seçenekleri tarzında daha anlaşılır bir adı ve açıklaması var; mesafe kaydırıcıları da ekranın tüm genişliğini kullanıyor.
- Çevrim dışı oyuncular artık ayrıldıkları yerin çevresinde küçük bir tur atıyor ve uzakta, ister ayakta ister oturuyor, uzanıyor ya da yatakta olsunlar, çevrim içi oyuncular gibi basit resimlere dönüşüyor.
- Uzakta, ata, tekneye, vagona ya da başka bir bineğe binen bir oyuncu artık bineğiyle birlikte, iki tam modelden çok daha hafif tek bir basit resim oluşturuyor.
- Yaklaşık yüz uzak oyuncunun ötesinde, fazladan olanlar artık tam model olarak kalmak yerine onlar da basit resimlere dönüşüyor.

### Düzeltmeler
- Oyun penceresi yeniden boyutlandırıldıktan sonra uzaktaki canlıların, Voxy'ninkiler ve Distant Horizons'ınkiler dahil, tepelerin içinden görünmesi düzeltildi.
- Daha fazla hata düzeltmesi ve iyileştirme.

### Uyumluluk
- **Sodium**: Living Horizon'ın ayarları, kendi sayfalarında Sodium'un *Görüntü Ayarları*'na eklendi. (Sodium 0.8 ve sonrası.)
- **Distant Horizons**: Uzaktaki oyuncuların, çevrim dışı oyuncuların ve balçıkların onun arazisinin altında kaybolması düzeltildi. (Minecraft 26.1 ve sonrası.)
- **Distant Horizons**: Onun arazisinin önünde duran canlıları ve oyuncuları kesmesi düzeltildi. (Minecraft 26.1 ve sonrası.)
- **Distant Horizons**: Görüntü sarsılması açıkken uzaktaki canlıların titremesi ve onun arazisinin her adımda önlerinde dalgalanması düzeltildi. (Minecraft 26.1 ve sonrası.)

## 0.7.0 — 2026-10-17

Çevrim dışı oyuncular ayrıldıkları yerin çevresinde hayat buluyor ve kuşlar küçük 3B modellere dönüşüyor.

### Eklenenler
- Karşınızda yaşayan çevrim dışı oyuncular! Geziniyor, oturuyor, sandıklara ve çalışma masalarına bakıyor, geceleri yatağa gidiyor ve vurulduklarında ya da canavarlar yaklaştığında kalkanlarını kaldırıyorlar; her zaman yerde kalırlar, altlarındaki bloğu kırarsanız düşerler, onları gömerseniz yeniden yukarı tırmanırlar.
- Çevrim dışı oyuncuların adlarının ardına *(çevrim dışı)* etiketi eklendi ve birine yakından bakınca en son ne zaman görüldüğünü öğrenirsiniz. Adları ya da çevrim dışı oyuncuların kendileri ayarlardan gizlenebilir.
- 3B kuşlar eklendi: Minecraft'ın canlıları gibi kanat çırpan, tünediklerinde bacaklarının üzerinde duran ve uzakta basit resimlere dönüşen küçük modeller. *Kuş Stili* ayarı eski 2B kuşları geri getirir.
- Hmm… Gökyüzünde bir şey gördüm sanki. 😉

### Değişiklikler
- Uzaktaki balçıklar, magma küpleri ve tavşanlar artık kaymak yerine zıplayarak ilerliyor; balçıklar yere indiklerinde yassılıyor, tavuklar da bir blok aşağı inerken kanat çırpıyor.
- Ördekler artık siz yaklaştığınızda temelli gitmek yerine birlikte havalanıyor ve suyun daha ilerisine konuyor.

### Düzeltmeler
- Dürbünle görülen uzak canlıların donup kalması düzeltildi: artık *Animasyon Eşiği* için yakınlaştırılmış boyutlarına göre sayılıyor ve büyük göründüklerinde yürümeye devam ediyorlar.
- Bir dünya açılırken uzaktaki canlıların baştan yürüyüp otlamak yerine olduğu yerde dönmesi düzeltildi.
- Baştankaraların, kızılgerdanların ve ördeklerin ileri geri fırlaması, havada asılı kalması, yaprakların içinde durması ya da kuru toprakta yüzmesi düzeltildi. Ördekler artık hemen yanınızda belirip uçup gitmek yerine göletlerinin çevresinde yüzüyor; kızılgerdanlar ve baştankaralar daha çok sekiyor, daha az uçup gidiyor.
- Daha fazla hata düzeltmesi ve iyileştirme.

### Uyumluluk
- **Forge, NeoForge ve Quilt**: Mod listesinde Living Horizon için yanlış lisansın gösterilmesi düzeltildi.

## 0.6.0 — 2026-10-15

Uzaktaki canlıların basit resimleri artık bir oturumdan diğerine saklanıyor ve Living Horizon yeni bir simgeye kavuşuyor.

### Eklenenler
- Uzaktaki canlıların basit resimlerinin diske kaydedilmesi ve bir oturumdan diğerine yeniden kullanılması eklendi; yalnızca kaynak paketleri, modlar ya da oyun sürümü değiştiğinde yeniden oluşturuluyorlar.

### Değişiklikler
- Living Horizon'ın yeni bir piksel sanatı simgesi var: önde Steve, çevresinde dağlara kadar uzanan canlılar, köylüler, oyuncular ve kuşlar.
- Tek oyunculuda uzaktaki canlılar, geri döndüğünüzde artık çok daha seyrek ışınlanıyor ya da başka bir yere koşuyor: oyun gerçek canlıları hareket ettirdiği sürece onları takip ediyor ve onlar öldüğünde kayboluyorlar.

### Düzeltmeler
- Farklı kıyafetlerdeki köylüler gibi aynı ada sahip iki canlının *Basit Varlıklar* ekranında yer değiştirerek titremesi düzeltildi.
- Uzaktaki canlıların basit resimlerinin üst ya da alt kenarındaki ince koyu çizgiler ve siyah benekler ile atlar ve koklarcalar gibi uzun canlıların burunlarından ya da kuyruklarından kesilmesi düzeltildi.
- Oyunun basit resimlerle yavaşlaması düzeltildi: aynı canlılar artık tekrar tekrar çizilmiyor ve birbirine benzeyen canlılar tek bir resmi paylaşıyor.
- Daha fazla hata düzeltmesi ve iyileştirme.

### Uyumluluk
- **GeckoLib**: Bir GeckoLib modundan bir canlı uzakta görüldükten sonra dünyanın yüklendikten birkaç saniye sonra çökmesi düzeltildi. Bu canlılar henüz uzakta gösterilmiyor. (Minecraft 1.21.2 ile 1.21.8 arası.)

## 0.5.0 — 2026-10-13

Çok uzaktaki canlıların ve oyuncuların basit resimleri Minecraft 1.20.1 ile 1.21.8 arasına geliyor.

### Eklenenler
- Bu sürümlere de *Basit Varlıklar* eklendi: çok uzaktaki canlılar ve oyuncular basit resimler olarak gösterilebiliyor; bu da bilgisayarınızın yükünü büyük ölçüde hafifletiyor. (Minecraft 1.20.1 ile 1.21.8 arası.)

### Düzeltmeler
- *Basit Varlıklar* ekranını açarken oluşan çökme düzeltildi. (Minecraft 1.21.8 ve öncesi.)
- Bir dünyaya katıldığınızda zaten çevrenizde olan canlıların ufukta görünmemesi, yalnızca sonradan karşılaştıklarınızın belirmesi düzeltildi.
- Daha fazla hata düzeltmesi ve iyileştirme.

### Uyumluluk
- **Forge**: Mod yüklüyken başlangıçta oluşan çökme düzeltildi. (Minecraft 1.20.1 ile 1.20.4 arası.)

## 0.4.2 — 2026-10-12

### Düzeltmeler
- Görüş mesafenizin ötesine geçen bir canlının bir anlığına kaybolması ya da başka bir yöne dönmesi düzeltildi.
- Daha fazla hata düzeltmesi ve iyileştirme.

### Uyumluluk
- **Voxy ve Distant Horizons**: Canlının geri kalanı gizliyken bir köylünün kıyafetlerinin, elinde tuttuğu bir eşyanın ya da bir balçığın dış katmanının onların tepelerinin içinden görünmesi düzeltildi. (Minecraft 1.21.9 ve sonrası, Distant Horizons ile ya da Voxy ve gölgelendiricilerle.)

## 0.4.1 — 2026-10-11

### Uyumluluk
- **Gölgelendirici paketleri**: Photon veya Complementary gibi Iris gölgelendirici paketleriyle basit resim olarak gösterilen uzak canlıların fazla karanlık olması düzeltildi; artık tam modeller gibi güneşle aydınlatılıyorlar.
- **Voxy ile Photon**: Uzaktaki canlılarda arkalarındaki arazinin gölgesinin görünmesi düzeltildi; Voxy'nin suyu yeniden olması gerektiği gibi görünüyor.
- **Voxy ve Distant Horizons**: Uzaktaki canlıların onların tepelerinin içinden görünmesi düzeltildi. (Minecraft 26.1; Minecraft 26.2 ve sonrasında gölgelendiricilerle, eski Iris sürümleri dahil; Iris yüklüyken Minecraft 26.3.)
- **Voxy**: Voxy 0.2.18 desteği düzeltildi: uzaktaki canlılar yeniden onun arazisinde duruyor ve artık tepelerinin içinden görünmüyor.
- **Distant Horizons**: Uzaktaki canlıların önlerinde olmayan tepeler tarafından gizlenmesi düzeltildi. (Photon'un TAAU ölçeklendirmesiyle.)

## 0.4.0 — 2026-10-10

Kalite hazır ayarları, animasyon ayarları ve otomatik bir ilk tarama, ufku kurmayı kolaylaştırıyor ve onu baştan hayat dolu kılıyor.

### Eklenenler
- Otomatik ilk tarama eklendi: tek oyunculu bir dünyaya ilk girdiğinizde Living Horizon 32 yığın içindeki canlıları hemen arar; böylece ufuk baştan itibaren hayat dolu olur. Tarama yarıçapı artık görüş mesafesi gibi yığın cinsinden ayarlanıyor.
- Performansı artırmak için ekranda çok küçük kalan ya da çok uzakta olan uzak canlıların animasyonunu durduran iki animasyon kaydırıcısı eklendi.
- Kalite hazır ayarları eklendi: Düşük, Normal, Yüksek ve Ultra, kaç uzak canlı ve kuş göreceğinizi ve ne kadar uzağa kadar göreceğinizi tek tıkla belirler. Yüksek ve Ultra güçlü bilgisayarlar içindir.

### Düzeltmeler
- Gölgelendiriciler olmadan uzaktaki canlıların, çoğunlukla uçarken, bir anlığına kararması düzeltildi.
- Daha fazla hata düzeltmesi ve iyileştirme.

## 0.3.2 — 2026-10-09

### Uyumluluk
- **Voxy ve Photon**: Photon'un TAAU ölçeklendirmesiyle uzaktaki canlıların yanlış tepeler tarafından gizlenmesi düzeltildi.

## 0.3.1 — 2026-10-08

### Uyumluluk
- **Voxy ve Distant Horizons**: Uzaktaki canlıların, yeni sürümlerde olduğu gibi tepelerin arkasında gizlenmek yerine içlerinden görünmesi düzeltildi. (Minecraft 1.20 ile 1.21.4 arası.)
- **Distant Horizons**: Yalnızca en son sürüm değil, Distant Horizons 2.3 ve sonrası için destek eklendi.

## 0.3.0 — 2026-10-07

Uzaktaki canlılar artık oyunun Vulkan oluşturucusuyla da tepelerin arkasında gizleniyor.

### Eklenenler
- Vulkan desteği eklendi: oyunun Vulkan oluşturucusuyla da uzaktaki canlılar, Distant Horizons arazisi dahil, tepelerin arkasında gizleniyor.

### Uyumluluk
- **Distant Horizons**: Gölgelendiriciler olmadan uzaktaki canlıların onun arazisinin içinde solup kaybolması düzeltildi.
- **Distant Horizons**: Normal görüş mesafesinin bittiği yerde beliren lekeler düzeltildi.

## 0.2.0 — 2026-10-07

Living Horizon'ın ilk sürümü: canlılar, oyuncular ve kuşlar görüş mesafenizin ötesinde, ufukta yaşamaya devam ediyor.

### Eklenenler
- Karşınızda uzaktaki canlılar! Hayvanlar, köylüler ve golemler görüş mesafenizin ötesinde, ufukta otlayarak ve dolaşarak yaşamaya devam eder.
- Uzaktaki oyuncular eklendi: diğer oyuncular görünümleri, zırhları ve binekleriyle uzakta yürümeye devam eder ve çevrim dışı olan oyuncular ayrıldıkları yerde uyur halde kalır.
- Kuşlar eklendi: sürüler, V şeklinde uçan kazlar, kıyıların üzerindeki martılar ve geceleri yarasalar gökyüzüne hayat verir.
- Uzaktaki canlıları tepelerin arkasında gizleme eklendi: çizilmezler, bu da oyunun akıcı çalışmasını sağlar.
- Çok uzaktaki canlıların ve oyuncuların, sayıları fazla olduğunda çizilmesi çok daha hafif olan basit resimleri eklendi. Varsayılan olarak kapalıdır.
- Çevre taraması eklendi: tek oyunculuda çevrenizdeki yığınlardaki canlıları okur; böylece önce onlarla karşılaşmanız gerekmeden hemen ufukta belirirler.
- Ayarlar ekranı eklendi: Ayarlar menüsündeki *Living Horizon...* düğmesi, dünya arkada görünür kalırken modun ayarlarını açar ve bir düğme varsayılanları geri yükler.
- Mod listesine ve veri paketi listesine Living Horizon logosu eklendi.

### Uyumluluk
- **Distant Horizons**: Voxy'nin yanı sıra desteği eklendi.
- **Quilt, NeoForge ve Forge**: Minecraft 1.20'den 26.3'e kadar desteği eklendi.
