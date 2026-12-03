# Book Store — Ürün Spesifikasyonu

Bu doküman sistemin **ne yaptığını** tanımlar. **Nasıl** yapıldığı [ARCHITECTURE.md](ARCHITECTURE.md) içindedir.

## 1. Amaç

Book Store, kitap satışı yapan bir web uygulamasıdır. İki hedefi vardır:

1. Çalışan, uçtan uca bir e-ticaret uygulaması olmak (katalog → sepet → sipariş).
2. **Java Patterns and Practices** ders notlarındaki *([java-study-notes](https://github.com/software-lecture-labs/java-study-notes), Bölüm 01–14)* konuların her birini gerçek bir kullanım yerinde uygulamak; ders notlarının sözünü ettiği "Lab projesi"nin yerine geçmek. Konu–kod eşlemesi [CURRICULUM-MAP.md](CURRICULUM-MAP.md) içindedir.

## 2. Aktörler

| Aktör | Tanım |
|---|---|
| **Ziyaretçi** | Giriş yapmamış kullanıcı. Kataloğu gezer, arama yapar, sepet oluşturur. |
| **Müşteri** | Kayıtlı ve giriş yapmış kullanıcı (`CUSTOMER` rolü). Sipariş verir, yorum yazar. |
| **Yönetici** | `ADMIN` rolüne sahip kullanıcı. Kataloğu, siparişleri ve kullanıcıları yönetir. |

## 3. Fonksiyonel gereksinimler

Öncelik: **M** = olmazsa olmaz, **S** = olmalı, **C** = olursa iyi.

### 3.1 Katalog (CAT)

| No | Gereksinim | Öncelik |
|---|---|---|
| CAT-1 | Kitaplar sayfalı liste olarak görüntülenir (varsayılan sayfa boyutu 20). | M |
| CAT-2 | Kitap detay sayfası: başlık, yazar(lar), ISBN, yayınevi, yayın yılı, dil, sayfa sayısı, açıklama, fiyat, stok durumu, kapak görseli, ortalama puan. | M |
| CAT-3 | Bir kitabın birden çok yazarı, bir yazarın birden çok kitabı olabilir. | M |
| CAT-4 | Kategoriler iki seviyeli bir ağaçtır (ör. *Edebiyat → Roman*). Bir kitap tek bir kategoriye bağlıdır. | M |
| CAT-5 | Kategoriye ve yazara göre listeleme yapılır. Üst kategori seçildiğinde alt kategorilerin kitapları da gelir. | M |
| CAT-6 | Stokta olmayan kitap listede görünür ama sepete eklenemez. | M |
| CAT-7 | Pasife alınmış kitap müşteriye görünmez; geçmiş siparişlerde görünmeye devam eder. | S |

### 3.2 Arama ve filtreleme (SRC)

| No | Gereksinim | Öncelik |
|---|---|---|
| SRC-1 | Başlık, yazar adı ve ISBN üzerinde metin araması yapılır (büyük/küçük harf ve Türkçe karakter duyarsız). | M |
| SRC-2 | Sonuçlar kategori, fiyat aralığı, dil ve stok durumuna göre filtrelenir. | M |
| SRC-3 | Sonuçlar fiyata, başlığa, yayın yılına ve ortalama puana göre artan/azalan sıralanır. | M |
| SRC-4 | Arama, filtre ve sıralama birlikte kullanılabilir; sonuç sayfalıdır. | M |
| SRC-5 | Sonuçlar yazara göre de filtrelenir. Yazar listesi (`GET /authors`) ziyaretçiye açıktır ve yalnızca satışta en az bir kitabı olan yazarları ada göre sıralı verir; böylece seçilen yazar hiçbir zaman boş sonuç vermez. Katalog sayfası yazar ve fiyat aralığı (SRC-2) süzgeçlerini arama formunda gösterir ve adres çubuğunda saklar. | S |

### 3.3 Sepet (CRT)

| No | Gereksinim | Öncelik |
|---|---|---|
| CRT-1 | Ziyaretçi ve müşteri sepete kitap ekler, adet değiştirir, satır siler, sepeti boşaltır. | M |
| CRT-2 | Ziyaretçinin sepeti oturumda tutulur; giriş yaptığında kayıtlı sepetiyle birleştirilir (aynı kitabın adetleri toplanır). | M |
| CRT-3 | Müşterinin sepeti kalıcıdır; tekrar giriş yaptığında geri gelir. | M |
| CRT-4 | Bir satırın adedi mevcut stoğu ve satır başına üst sınırı (10) aşamaz. | M |
| CRT-5 | Sepet her görüntülendiğinde güncel fiyat ve stokla yeniden doğrulanır; değişiklik varsa kullanıcı uyarılır. | S |

### 3.4 Sipariş (ORD)

| No | Gereksinim | Öncelik |
|---|---|---|
| ORD-1 | Yalnızca giriş yapmış müşteri sipariş verebilir. | M |
| ORD-2 | Sipariş verilirken teslimat adresi ve ödeme yöntemi seçilir. | M |
| ORD-3 | Ödeme **simülasyondur**: gerçek bir ödeme sağlayıcısı çağrılmaz, kart bilgisi saklanmaz. | M |
| ORD-4 | Sipariş oluşturulurken stok düşülür. Aynı anda gelen siparişler stoğu eksiye düşüremez. | M |
| ORD-5 | Sipariş satırı, sipariş anındaki birim fiyatı ve kitap başlığını kopyalar; sonradan yapılan fiyat değişikliği eski siparişi etkilemez. | M |
| ORD-6 | Sipariş durumları: `CREATED → PAID → SHIPPED → DELIVERED`. `CREATED` ve `PAID` durumundan `CANCELLED` durumuna geçilebilir. Başka geçiş yoktur. | M |
| ORD-7 | İptal edilen siparişin stoğu geri eklenir. | M |
| ORD-8 | Müşteri kendi sipariş geçmişini ve sipariş detayını görür; başkasının siparişini göremez. | M |
| ORD-9 | Sipariş oluştuğunda ve durumu değiştiğinde müşteriye bildirim üretilir (e-posta **gönderilmez**, log'a yazılır). Bildirim, isteği bekletmeden arka planda işlenir. | S |
| ORD-10 | Her siparişin insan tarafından okunabilir benzersiz bir numarası vardır (ör. `BS-2026-000042`). | S |
| ORD-11 | Kargo ücreti kurala göre hesaplanır: sepet tutarı 500 TL ve üzeriyse ücretsiz, altındaysa sabit 49,90 TL. Kural kod değiştirmeden başka bir kuralla değiştirilebilir olmalıdır. | S |
| ORD-12 | Yönetici ödenmiş bir siparişi kargoya verirken kargo firmasını ve takip numarasını girer (takip numarası yalnızca harf, rakam ve tire içerir). Sipariş **yalnızca** kargo firması ve takip numarasıyla kargoya verilir: kural domain'dedir (`Order.ship`), durum ucuna `SHIPPED` göndermek de 422 `order.shipment-required` ile reddedilir. Müşteri bu bilgileri sipariş detayında ve kargo bildiriminde görür. | C |
| ORD-13 | Müşteri siparişi verirken bir indirim kuponu kodu girebilir. Kupon yüzde indirim yapar (%1–%90), kodu 6–20 harf, rakam ya da tireden oluşur, son günü vardır ve yönetici kapatabilir. Son gün **mağazanın saat dilimine** (İstanbul) göre gece yarısında biter; sunucunun saati UTC olsa da değişmez. Geçersiz, süresi dolmuş ya da kapalı kupon reddedilir (`coupon.invalid`). Kod tahminini önlemek için bir müşteri 15 dakikada en çok 10 kod deneyebilir; fazlası 429 `coupon.too-many-attempts` ile reddedilir. İndirim, kargo ve toplam **yalnızca sunucuda** hesaplanır (`POST /orders/quote`); kargo ücreti indirimden önceki ara toplama göre hesaplanır. Siparişte kupon kodu ve indirim tutarı saklanır. | C |

### 3.5 Üyelik ve yetkilendirme (ACC)

| No | Gereksinim | Öncelik |
|---|---|---|
| ACC-1 | Ziyaretçi ad, soyad, e-posta ve parola ile kayıt olur. E-posta benzersizdir. | M |
| ACC-2 | Parola en az 8 karakterdir, harf ve rakam içerir; geri döndürülemez biçimde (BCrypt) saklanır. | M |
| ACC-3 | Giriş e-posta ve parola ile yapılır; çıkış oturumu sonlandırır. | M |
| ACC-4 | Müşteri profilini günceller, parolasını değiştirir. | M |
| ACC-5 | Müşteri birden çok teslimat adresi kaydeder, birini varsayılan yapar. | S |
| ACC-6 | Roller: `CUSTOMER`, `ADMIN`. Yönetim ekranları ve yönetim API'si yalnızca `ADMIN` rolüne açıktır. | M |
| ACC-7 | Pasife alınan kullanıcı giriş yapamaz. | S |
| ACC-8 | Müşterinin seçtiği arayüz dili (TR/EN) ve teması (cihazın ayarı, açık, koyu) hesabında saklanır; aynı hesapla başka bir cihazdan girildiğinde de uygulanır. Giriş yapmamış ziyaretçinin seçimi yalnızca tarayıcıda tutulur. | C |
| ACC-9 | Parolasını unutan müşteri, giriş sayfasındaki **Parolamı unuttum** bağlantısıyla e-posta adresini yazar; 30 dakika geçerli, tek kullanımlık bir sıfırlama bağlantısı üretilir (e-posta **gönderilmez**, ORD-9 gibi log'a yazılır). Bağlantıyla yeni parola ACC-2 kurallarıyla belirlenir; kullanılınca müşterinin diğer bağlantıları da geçersiz olur. Kayıtlı olmayan ya da pasif bir adres için de aynı yanıt, yaklaşık aynı sürede verilir: adres arka planda aranır. Bağlantının yalnızca SHA-256 özeti saklanır; jeton adresin `#` kısmında taşınır (sunucuya ve `Referer` başlığına gitmez) ve sayfa açılınca adres çubuğundan silinir. Bir müşterinin aynı anda en çok 3 geçerli bağlantısı olur; süresi dolanlar her yeni istekte silinir. Aynı bağlantıyla gelen eşzamanlı iki istekten yalnızca biri parolayı değiştirir. Parola değişince (sıfırlama ya da ACC-4) o hesabın daha önce açılmış bütün oturumları kapanır. | C |
| ACC-10 | Müşteri beğendiği kitapları favorilerinde tutar: katalogdan ve kitap sayfasından ekler, "Favorilerim" sayfasında en son eklenen üstte görür ve çıkarır. Yalnızca satıştaki kitap eklenebilir (yoksa 404); satıştan kalkan kitap listede "artık satışta değil" diye kalır. Liste en çok 100 kitap tutar (`favorite.limit-reached`). Ekleme ve çıkarma idempotenttir; aynı anda gelen iki istek sınırı aşamaz ([ADR-0025](adr/ADR-0025.md)). | C |

### 3.6 Yönetim paneli (ADM)

| No | Gereksinim | Öncelik |
|---|---|---|
| ADM-1 | Kitap ekleme, güncelleme, pasife alma. | M |
| ADM-2 | Yazar ve kategori ekleme, güncelleme, silme (bağlı kitabı olan silinemez). | M |
| ADM-3 | Stok adedi ve fiyat güncelleme. | M |
| ADM-4 | Kitap kapak görseli yükleme (JPEG/PNG, en çok 2 MB). | S |
| ADM-5 | Tüm siparişleri listeleme, duruma göre filtreleme, sipariş durumunu ilerletme veya iptal etme. | M |
| ADM-6 | Kullanıcıları listeleme, pasife/aktife alma. | S |
| ADM-7 | Yorumları listeleme ve uygunsuz yorumu kaldırma. | S |
| ADM-8 | Özet ekranı: toplam kitap, stoğu azalan kitaplar, bekleyen siparişler. | C |
| ADM-9 | Stok uyarısı: yönetici "stoğu azalan" eşiğini özet ekranında değiştirir (varsayılan 5, tarayıcıda hatırlanır). Kitaplar listesinde satıştaki kitaplardan stoğu eşiğin altında olanlar **Az kaldı**, stoğu biten **Tükendi** etiketiyle görünür; liste yalnızca stoğu azalanları gösterecek biçimde süzülebilir (`GET /api/v1/admin/books?stockBelow=`). | C |
| ADM-10 | İndirim kuponlarını listeleme, ekleme (kod, yüzde, son gün; kod benzersizdir ve aynı anda iki ekleme yapılsa bile veritabanı yalnızca birini kabul eder) ve açıp kapatma (ORD-13). | C |

### 3.7 Yorum ve puanlama (REV)

| No | Gereksinim | Öncelik |
|---|---|---|
| REV-1 | Müşteri bir kitaba 1–5 arası puan ve isteğe bağlı metin (en çok 2000 karakter) ile yorum yazar. | M |
| REV-2 | Yalnızca kitabı satın almış ve siparişi `DELIVERED` olmuş müşteri yorum yazabilir. | M |
| REV-3 | Bir müşteri bir kitaba tek yorum yazar; yorumunu güncelleyebilir ve silebilir. | M |
| REV-4 | Kitap detayında yorumlar tarihe göre yeniden eskiye, sayfalı listelenir. | M |
| REV-5 | Kitabın ortalama puanı ve yorum sayısı liste ve detayda gösterilir. | M |
| REV-6 | Detay sayfasında puan dağılımı (kaç adet 5 yıldız, 4 yıldız …) gösterilir. | C |

### 3.8 REST API (API)

| No | Gereksinim | Öncelik |
|---|---|---|
| API-1 | Tüm işlemler `/api/v1` altında JSON REST API olarak sunulur. Web arayüzü bu API'nin bir istemcisidir; API'de olmayan bir işlemi yapamaz. | M |
| API-2 | Katalog ve arama uçları herkese açıktır; sepet, sipariş, hesap ve yorum uçları kimlik doğrulama ister; `/api/v1/admin/**` `ADMIN` rolü ister. | M |
| API-3 | Hatalar tek biçimde döner (RFC 9457 *Problem Details*, `application/problem+json`): durum kodu, kararlı hata kodu (`code`), mesaj, alan hataları. Durum kodları: biçim hatası 400, yetkisiz erişim 403, bulunamayan kayıt 404, durum çatışması 409, iş kuralı ihlali 422, beklenmeyen hata 500 (iç ayrıntı içermez). | M |
| API-4 | API, MicroProfile OpenAPI ile `/openapi` adresinde belgelenir. | S |

## 4. Fonksiyonel olmayan gereksinimler

| No | Gereksinim |
|---|---|
| NFR-1 | **Para**: tüm tutarlar `BigDecimal` tabanlı bir değer nesnesidir; para birimi TRY, 2 ondalık, yuvarlama `HALF_UP`. `double`/`float` kullanılmaz. |
| NFR-2 | **Doğrulama**: girdinin biçimi HTTP sınırında (Bean Validation) doğrulanır ve tüm hatalı alanlar tek yanıtta döner; iş kuralları domain'de doğrulanır ve sınırda tekrar yazılmaz. |
| NFR-3 | **Güvenlik**: BCrypt parola, rol tabanlı yetki, tarayıcı oturumunda CSRF koruması, SQL'de yalnızca parametreli sorgu, arayüzde kullanıcı verisinin HTML olarak değil metin olarak yazılması; parola ve bağlantı bilgisi uygulama arşivinde tutulmaz. |
| NFR-4 | **Dil**: arayüz Türkçe ve İngilizce (iki metin sözlüğü); varsayılan Türkçe. Hata mesajları API'nin döndürdüğü `code` değerine göre seçilir. |
| NFR-5 | **Tutarlılık**: sipariş oluşturma (stok düşme + sipariş kaydı + sepet boşaltma) tek bir veritabanı işlemidir. |
| NFR-6 | **Test**: domain ve application paketlerinde birim testi; her repository arayüzü için bellek içi ve veritabanı implementasyonlarının birlikte geçtiği sözleşme testi; HTTP katmanında uçtan uca test. Hedef satır kapsamı: domain + application için %80. |
| NFR-7 | **Kayıt**: `System.Logger` ile kayıt; iş kodu konsola yazmaz; parola ve kişisel veri log'a yazılmaz. |
| NFR-8 | **Taşınabilirlik**: `./mvnw verify` komutu, JDK 21 dışında hiçbir ön kurulum olmadan (PostgreSQL ve Docker dahil) geçer. Docker varsa aynı testler gerçek PostgreSQL 17 üzerinde de çalışır. |
| NFR-9 | **Performans**: katalog listesi ve arama, 10.000 kitaplık veri setinde tek istekte 300 ms altında yanıt verir (yerel makine). |
| NFR-10 | **Mimari kurallar**: modül ve paket bağımlılık yönleri ile domain kuralları ([docs/adr](adr/README.md)) ArchUnit testleriyle her derlemede doğrulanır; ihlal derlemeyi kırar. |

## 5. Kapsam dışı

Bilinçli olarak yapılmayacaklar:

- Gerçek ödeme, gerçek e-posta/SMS gönderimi, kargo entegrasyonu
- Kupon, kampanya, istek listesi, öneri motoru *(2026-12-01 notu: istek listesinin yerine küçük bir favori listesi eklendi, ACC-10 ve [ADR-0025](adr/ADR-0025.md); sipariş, paylaşım ya da bildirim içermez)*
- Satış raporları ve CSV/JSON toplu içe-dışa aktarım
- Ayrı çalışan TCP soket bildirim sunucusu
- Tek sayfa uygulaması (React vb.), mobil uygulama, masaüstü arayüz (Swing/JavaFX)
- Mikroservis mimarisi, mesaj kuyruğu, dağıtık önbellek
- JWT / OAuth2 ile kimlik doğrulama

## 6. Sözlük

| Terim | Kod karşılığı | Anlamı |
|---|---|---|
| Kitap | `Book` | Satılan ürün. ISBN ile benzersizdir. |
| Yazar | `Author` | Kitabı yazan kişi. |
| Kategori | `Category` | Kitapların gruplandığı iki seviyeli ağaç düğümü. |
| Müşteri | `Customer` | Sipariş verebilen kayıtlı kullanıcı. |
| Sepet | `Cart`, `CartItem` | Henüz siparişe dönüşmemiş kitap–adet listesi. |
| Sipariş | `Order`, `OrderLine` | Onaylanmış, fiyatı sabitlenmiş satın alma. |
| Sipariş durumu | `OrderStatus` | Siparişin yaşam döngüsündeki adım. |
| Yorum | `Review` | Müşterinin bir kitaba verdiği puan ve metin. |
| Stok | `Stock` | Bir kitabın satılabilir adedi. |
| Tutar | `Money` | Para birimi ile birlikte parasal değer. |
