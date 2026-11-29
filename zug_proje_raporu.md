# ZUG — Satranç Turnuva Yönetim Sistemi Proje Raporu

| Proje Bilgisi | Detay |
| :--- | :--- |
| **Proje Adı** | ZUG — Satranç Turnuva Yönetim Sistemi |
| **Proje Türü** | Web Tabanlı Turnuva, Eşleştirme ve Salon Yönetim Platformu |
| **Hedef Kullanıcılar** | Üniversite Satranç Toplulukları, Yerel Kulüpler, Hakemler ve Oyuncular |
| **Planlanan Teknoloji Yığını** | HTML / Tailwind CSS (React entegrasyonuna uygun), Java 21 & Spring Boot, PostgreSQL |
| **Mevcut Aşama** | Marka kimliği ve 5 ekranlık statik arayüz prototipi tamamlandı |
| **Rapor Tarihi** | Kasım 2026 |

---

## 1. Problem Tanımı ve Projenin Amacı

Üniversite topluluklarında ve kulüp düzeyinde düzenlenen yüz yüze satranç turnuvalarında eşleştirme ve puanlama işlemleri genellikle yerel masaüstü yazılımlarıyla yürütülmekte, maç sonuçları kağıt fişlerle toplanmakta ve güncel masa listeleri salon duvarlarına asılan çıktılarla paylaşılmaktadır. Bu süreç üç temel operasyonel soruna yol açar:

* **Canlı Takip Eksikliği:** Oyuncular bir sonraki turda hangi bölgede, hangi masada ve hangi renkle oynayacaklarını anlık olarak göremez; puan tablosu ancak tur bitiminde statik listeler halinde paylaşılır.
* **Hakem ve Masa Darboğazı:** Onay bekleyen sonuçların merkezi bir ekranda toplanmaması, hatalı skor girişlerine ve turlar arası bekleme sürelerinin uzamasına neden olur.
* **Salon ve Kapasite Kopukluğu:** Eşleştirme yazılımları fiziksel salon bölgelerini (ör. A Bölgesi, B Bölgesi) ve anlık masa doluluklarını yönetmediği için masa dağıtımı manuel yapılır.

**ZUG**, İsviçre (Swiss) ve Tekli Eleme (Knockout) formatlarını destekleyen, fiziksel salon ve masa kapasitesini eşleştirme motoruyla doğrudan bütünleştiren; Oyuncu, Hakem ve Yönetici rollerine özel ekranlar sunan web tabanlı bir turnuva yönetim sistemi olarak tasarlanmıştır.

---

## 2. Sistem Kapsamı ve Kullanıcı Rolleri

Sistem üç temel rol etrafında yetkilendirilir:

| Rol | Erişebildiği Ekranlar | Temel Yetkiler |
| :--- | :--- | :--- |
| **Oyuncu / İzleyici** | `index.html`, `puan-tablosu.html`, `eleme-agaci.html` | Turnuva seçme, kendi sıradaki maçını (bölge, masa, renk, rakip) görme, canlı eşleştirmelerde arama yapma, güncel puan tablosunu ve eleme ağacını takip etme. |
| **Hakem** | Oyuncu ekranları + `hakem.html` | Maçları duruma (`Onay Bekleyen`, `Oynanıyor`, `Onaylanan`) ve salon bölgesine göre filtreleme, skor seçme (`1 - 0`, `1/2 - 1/2`, `0 - 1`), sonucu onaylama ve gerektiğinde onaylı skoru düzenleme. |
| **Yönetici (Admin)** | Tüm ekranlar + `admin.html` | Turnuva oluşturma ve yaşam döngüsünü yönetme (`Taslak`, `Oynanıyor`, `Tamamlandı`), sonraki turu başlatma, salon bölgesi ve masa ekleme, oyuncu kaydı/çekilme ve rol atama işlemleri. |

---

## 3. Sistem Gereksinimleri

### 3.1. Fonksiyonel Gereksinimler

* **FR-1 (Kimlik Doğrulama ve Yetkilendirme):** Kullanıcılar e-posta ve parola ile giriş yapabilmeli; API uç noktaları `PLAYER`, `REFEREE` ve `ADMIN` rollerine göre korunmalıdır.
* **FR-2 (Turnuva Yönetimi):** Yönetici; ad, format (`SWISS` veya `KNOCKOUT`), toplam tur sayısı ve başlangıç durumu belirterek yeni turnuva oluşturabilmeli ve aktif turnuvayı değiştirebilmelidir.
* **FR-3 (Katılımcı Yönetimi):** Yönetici turnuvaya oyuncu ekleyebilmeli, başlangıç ELO değerlerini tanımlayabilmeli ve turnuvadan ayrılan oyuncuları `WITHDRAWN` olarak işaretleyebilmelidir.
* **FR-4 (Salon Bölgesi ve Masa Yönetimi):** Yönetici salon bölgeleri (ör. A Bölgesi, B Bölgesi) ve bu bölgelere bağlı numaralı masalar oluşturabilmeli, anlık dolu/müsait durumlarını izleyebilmelidir.
* **FR-5 (Otomatik Eşleştirme ve Tur Kontrolü):** Önceki turun tüm maçları onaylandığında yönetici tek işlemle sonraki turu başlatabilmeli; sistem kurala uygun eşleştirmeleri üretip öncelik sırasına göre masalara atamalıdır.
* **FR-6 (Hakem Skor Onayı):** Hakemler maç skorunu seçip onaylayabilmeli; onay işlemi tamamlandığında ilgili masa otomatik olarak serbest bırakılmalı ve puan tablosu/eleme ağacı güncellenmelidir.
* **FR-7 (Canlı İzleme ve Filtreleme):** Tüm kullanıcılar turnuva seçicisiyle farklı turnuvalar arasında geçiş yapabilmeli, oyuncu adına veya masa koduna (ör. `A-4`) göre anlık arama yapabilmelidir.

### 3.2. Fonksiyonel Olmayan Gereksinimler

* **NFR-1 (Veri Tutarlılığı):** Bir turda bir oyuncu en fazla bir maçta yer alabilir; aynı iki oyuncu bir İsviçre turnuvasında ikinci kez eşleştirilemez. Tur başlatma ve skor onay işlemleri veritabanı transaction bütünlüğü içinde yürütülmelidir.
* **NFR-2 (Performans):** 128 oyuncuya kadar olan bir turnuvada İsviçre eşleştirme ve Buchholz sıralama hesabı 1 saniyenin altında tamamlanmalıdır.
* **NFR-3 (Güvenlik):** Parolalar tek yönlü hash (BCrypt) ile saklanmalı, tüm yazma işlemleri rol doğrulamasından geçmelidir.
* **NFR-4 (Kullanılabilirlik ve Erişilebilirlik):** Koyu tema üzerinde yüksek kontrast oranı, klavye odak halkaları (`focus-visible`), `tabular-nums` hizalamalı sayısal sütunlar ve mobil/masaüstü uyumlu yerleşim korunmalıdır.
* **NFR-5 (Bakım Kolaylığı):** Eşleştirme, puanlama, masa dağıtımı ve eleme ağacı motorları bağımsız servis sınıfları olarak ayrılmalı ve birim testleriyle doğrulanmalıdır.

---

## 4. Tasarım Sistemi ve Mevcut Arayüz Durumu

Projenin görsel kimliği düşük göz yorgunluğu, yüksek bilgi yoğunluğu ve klasik satranç ağırlığı ilkeleriyle oluşturulmuştur.

### 4.1. Marka ve Tasarım Token'ları

| Kategori | Değer / Standart | Kullanım Alanı |
| :--- | :--- | :--- |
| **Logo Seti** | `zug-logo.svg` (yatay, Cormorant Unicase), `zug-icon.svg` (kare Z amblemi) | Navbar, README ve tarayıcı sekmesi (favicon) |
| **Yüzey Renkleri** | Canvas `#161512`, Header `#1B1A17`, Kart `#21201D`, Şerit `#262420`, Satır Vurgusu `#292722` | Katman hiyerarşisi ve kart ayrımı |
| **Çizgi Renkleri** | Hairline `#2E2D29`, Şerit Çizgisi `#38352F` | Tablo ayraçları ve kart kenarlıkları |
| **Vurgu ve Durum Renkleri** | Altın `#C8A252`, Zeytin `#7FA650`, Kehribar `#D49B42` | Aktif sekme/oyuncu satırı, `Oynanıyor`, `Onay Bekliyor` |
| **Tipografi** | `Red Hat Display` (Başlık), `Commissioner` (Metin/Etiket), `Source Code Pro` (Masa/ELO/Skor) | Okunabilirlik ve sayısal hizalama |

### 4.2. Arayüz İlerleme Durumu

* **Tamamlanan Ekranlar (`prototype/`):**
  * `index.html`: Sıradaki maç şeridi, turnuva seçici dropdown, canlı eşleştirme tablosu ve anlık arama.
  * `puan-tablosu.html`: Sıra, oyuncu/ELO, oynanan maç, G/B/M, Buchholz ve toplam puan tablosu.
  * `eleme-agaci.html`: 8 oyunculu Çeyrek Final, Yarı Final, Final ve Şampiyon kartları.
  * `hakem.html`: Durum sekmeleri, bölge filtresi, arama, 3'lü skor seçim grubu ve onay akışı.
  * `admin.html`: Sol yan menü, 4 özet KPI kartı, 5 turluk ilerleyiş çubuğu, turnuva listesi ve A/B Bölgesi masa doluluk ızgarası.
* **Eklenecek Arayüz Bileşenleri:**
  * Giriş/Kayıt sayfası (`login.html`).
  * Yönetici paneli için `+ Yeni Turnuva` modalı, `+ Bölge / Masa Ekle` modalı ve `Oyuncular & Roller` yönetim görünümü.
  * API yükleme durumları (loading state) ve işlem bildirimleri (toast).

---

## 5. Sistem Mimarisi ve Veri Modeli

### 5.1. Katmanlı Mimari

* **Sunum Katmanı (Frontend):** Mevcut Tailwind CSS tasarım token'larıyla uyumlu çok sayfalı yapı (veya React bileşenlerine dönüştürülmüş istemci) ve merkezi HTTP istemcisi (`api.js`).
* **Uygulama Katmanı (Backend — Java 21 & Spring Boot):**
  * `controller`: REST uç noktaları ve DTO doğrulaması.
  * `service`: Turnuva yönetimi, `SwissPairingService`, `KnockoutBracketService`, `BoardAllocationService`, `StandingsService`, `EloService`.
  * `security`: JWT tabanlı kimlik doğrulama ve rol denetimi.
  * `repository`: Spring Data JPA veri erişim katmanı.
* **Veri Katmanı (PostgreSQL):** İlişkisel şema, benzersizlik kısıtları (unique constraints) ve başlangıç test verileri (`seed.sql`).

### 5.2. Temel Veritabanı Varlıkları

| Tablo | Temel Alanlar | İlişkiler ve Kısıtlar |
| :--- | :--- | :--- |
| `users` | `id`, `full_name`, `email`, `password_hash`, `elo_rating`, `role` | `email` UNIQUE; `role` $\in \{\text{PLAYER}, \text{REFEREE}, \text{ADMIN}\}$ |
| `tournaments` | `id`, `name`, `format`, `total_rounds`, `current_round`, `status`, `created_at` | `format` $\in \{\text{SWISS}, \text{KNOCKOUT}\}$; `status` $\in \{\text{DRAFT}, \text{LIVE}, \text{COMPLETED}\}$ |
| `tournament_players` | `id`, `tournament_id`, `user_id`, `seed_elo`, `score`, `has_received_bye`, `status` | `(tournament_id, user_id)` UNIQUE; `status` $\in \{\text{ACTIVE}, \text{WITHDRAWN}\}$ |
| `hall_zones` | `id`, `name`, `code`, `sort_order` | `code` UNIQUE (ör. `A`, `B`) |
| `boards` | `id`, `zone_id`, `board_number`, `status` | `(zone_id, board_number)` UNIQUE; `status` $\in \{\text{AVAILABLE}, \text{OCCUPIED}\}$ |
| `rounds` | `id`, `tournament_id`, `round_number`, `status`, `started_at`, `completed_at` | `(tournament_id, round_number)` UNIQUE |
| `matches` | `id`, `round_id`, `board_id`, `match_order`, `white_player_id`, `black_player_id`, `result`, `status`, `approved_by`, `is_bye` | `result` $\in \{\text{WHITE\_WIN}, \text{DRAW}, \text{BLACK\_WIN}, \text{BYE}\}$; `status` $\in \{\text{LIVE}, \text{PENDING}, \text{CONFIRMED}\}$ |

---

## 6. Hesaplama ve Eşleştirme Algoritmaları

### 6.1. Puanlama ve Eşitlik Bozma (Tie-Break)

Her oyuncunun toplam turnuva puanı $P_i$, onaylı (`CONFIRMED`) maç sonuçlarının toplamıdır:

* Galibiyet: $1.0$ puan
* Beraberlik: $0.5$ puan
* Mağlubiyet: $0.0$ puan
* Bay (Bye): $1.0$ puan *(turnuva ayarına göre $0.5$ seçilebilir; varsayılan $1.0$)*

Aynı puandaki oyuncuları sıralamak için FIDE uyumlu eşitlik bozma ölçütleri hesaplanır:

1. **Buchholz ($BH_i$):** Oyuncunun turnuva boyunca karşılaştığı tüm rakiplerin ($O_i$) güncel puanları toplamıdır:
   $$BH_i = \sum_{j \in O_i} P_j$$
   *Bay / Oynanmamış Tur Kuralı:* Oyuncunun bay geçtiği tur için sanal rakip değeri olarak oyuncunun kendi güncel puanı $P_i$ (veya FIDE standardında tur öncesi puanı ile kalan turların $0.5$ katı toplamı) eklenir.

2. **Buchholz Cut-1 ($BH^{\text{cut1}}_i$):** En düşük puanlı tek rakibin yarattığı sapmayı gidermek için en küçük rakip puanı çıkarılır:
   $$BH^{\text{cut1}}_i = BH_i - \min_{j \in O_i} P_j$$

3. **Sonneborn-Berger ($SB_i$):** Oyuncunun yendiği rakiplerin ($W_i$) tam puanı ile berabere kaldığı rakiplerin ($D_i$) yarım puanlarının toplamıdır:
   $$SB_i = \sum_{j \in W_i} P_j + \frac{1}{2} \sum_{k \in D_i} P_k$$

**Sıralama Karşılaştırma Zinciri (Büyükten Küçüğe):**
1. Toplam Puan ($P_i$)
2. Buchholz ($BH_i$)
3. Buchholz Cut-1 ($BH^{\text{cut1}}_i$)
4. Galibiyet Sayısı ($W_i$)
5. Başlangıç ELO Puanı

---

### 6.2. İsviçre (Swiss) Sistemi Eşleştirme Algoritması

$N$ oyunculu bir turnuvada önerilen tur sayısı $T = \lceil \log_2 N \rceil$ (örneğin 32 oyuncu için 5 tur) olarak hesaplanır.

#### Tur 1 (Başlangıç Turu)
1. `ACTIVE` durumundaki oyuncular başlangıç ELO değerine göre azalan sırayla dizilir: $p_1, p_2, \dots, p_n$.
2. $n$ tek sayı ise son sıradaki $p_n$ oyuncusuna bay atanır ve eşleştirme havuzundan çıkarılır.
3. Kalan $2k$ oyuncu üst yarı $S_1 = [p_1 \dots p_k]$ ve alt yarı $S_2 = [p_{k+1} \dots p_{2k}]$ olarak bölünür.
4. Her $i \in \{1 \dots k\}$ için $S_1[i]$ ile $S_2[i]$ eşleştirilir. Tek indekslerde $S_1[i]$ Beyaz, çift indekslerde $S_1[i]$ Siyah oynar.

#### Sonraki Turlar ($t \ge 2$)
1. **Ön Koşul Kontrolü:** $(t - 1)$. turdaki tüm maçların `CONFIRMED` olduğu doğrulanır.
2. **Bay Ataması:** Aktif oyuncu sayısı tekse, daha önce bay almamış (`has_received_bye = false`) oyuncular arasından en düşük puana (eşitlikte en düşük ELO'ya) sahip oyuncuya bay verilir ve havuzdan çıkarılır.
3. **Puan Grupları:** Kalan oyuncular güncel sıralama zincirine göre dizilip aynı puandaki oyuncular puan gruplarına ($G_1, G_2, \dots, G_m$) ayrılır.
4. **Eşleştirme Kısıtları:**
   * *Sert Kısıt 1 (Tekrar Maç Yasağı):* Daha önce aynı turnuvada karşılaşmış iki oyuncu tekrar eşleştirilemez.
   * *Sert Kısıt 2 (Üçlü Renk Yasağı):* Bir oyuncu üst üste 3 kez aynı renkle oynayamaz (son iki tur `W, W` ise zorunlu renk `B`).
   * *Esnek Kısıt (Renk Dengesi):* Her oyuncunun renk dengesi $C_i = (\text{Beyaz Sayısı}) - (\text{Siyah Sayısı})$ izlenir ve $|C_i| \le 1$ hedeflenir.
5. **Grup İçi Eşleştirme, Kaydırma ve Geri İzleme (Floating & Backtracking):**
   * En yüksek puan grubundan başlanır. Gruptaki kişi sayısı tekse veya grup içinde geçerli eşleşme kurulamıyorsa en alt sıradaki oyuncu bir alt puan grubuna kaydırılır (*downfloater*).
   * Grup ikiye bölünerek $S_1[i]$ ile $S_2[i]$ eşleştirilir; tekrar maç çakışmasında $S_2$ içinde geri izleme (backtracking) uygulanır.
   * Son grupta kilitlenme olursa bir üst grubun son eşleşmesi çözülerek iki grup birlikte yeniden eşleştirilir.
6. **Renk Ataması ($A$ vs $B$):**
   * Zorunlu renk ihtiyacı olan oyuncuya ters renk verilir.
   * Zorunluluk yoksa $C_A < C_B$ ise $A$ Beyaz, $C_B < C_A$ ise $B$ Beyaz alır.
   * $C_A = C_B$ ise bir önceki turda Siyah oynayan oyuncu (hâlâ eşitse sıralamada üstte olan oyuncu) Beyaz alır.

---

### 6.3. Tekli Eleme (Knockout) Ağacı ve Seribaşı (Seeding) Algoritması

1. **Ağaç Kapasitesi ve Bay Hesabı:**
   * Toplam tur sayısı: $R = \lceil \log_2 N \rceil$
   * Ağaç boyutu: $M = 2^R$
   * İlk tur bay sayısı: $B = M - N$ (en yüksek seribaşı $B$ oyuncu doğrudan 2. tura geçer).
2. **Standart Seribaşı Dizilimi:**
   * İlk tur eşleşmeleri her kademede seribaşı toplamı $2^k + 1$ olacak şekilde kurulur.
   * 8 oyunculu brakette: Üst yarıda `ÇF-1` (1–8) ve `ÇF-2` (4–5) $\rightarrow$ `YF-1`; alt yarıda `ÇF-3` (2–7) ve `ÇF-4` (3–6) $\rightarrow$ `YF-2`; galipler `FİNAL` maçında karşılaşır.
3. **Otomatik İlerletme Kuralı:**
   * Her eleme maçı $(\text{roundNo}, \text{matchOrder})$ koordinatıyla tanımlanır ($\text{matchOrder} \ge 1$).
   * Maç onaylandığında kazanan oyuncu $(\text{roundNo} + 1, \lceil \text{matchOrder} / 2 \rceil)$ maçına yazılır: $\text{matchOrder}$ tek ise **Üst (Beyaz)** yuvaya, çift ise **Alt (Siyah)** yuvaya yerleşir.
4. **Beraberlik Kısıtı:** Eleme formatında `DRAW` sonucu kabul edilmez; kesin sonuç (`1 - 0` veya `0 - 1`) zorunludur.

---

### 6.4. Salon Bölgesi ve Masa Atama Algoritması

1. **Kapasite Doğrulaması:** Aktif bölgelerdeki kullanılabilir masa sayısı $M_{\text{aktif}}$ hesaplanır. Yeni turda oynanacak maç sayısı $K > M_{\text{aktif}}$ ise tur başlatma işlemi reddedilir ve eksik masa sayısı raporlanır.
2. **Maç Önceliklendirmesi:** Üretilen eşleşmeler şu öncelik sırasıyla dizilir:
   * İki oyuncunun puan toplamı ($P_{\text{beyaz}} + P_{\text{siyah}}$) — azalan,
   * Maçtaki en yüksek oyuncu puanı — azalan,
   * İki oyuncunun ortalama ELO değeri — azalan.
3. **Sıralı Dağıtım:** Bölgeler `sort_order` (`A`, `B`, ...) ve masalar `board_number` (`1..10`) sırasına göre düzleştirilir. Öncelik listesinde $k$. sıradaki maç $k$. masaya atanır; böylece liderlik maçı her zaman `A-1` masasında yer alır.
4. **Durum Senkronizasyonu:** Atanan masalar `OCCUPIED` olur; hakem maçı `CONFIRMED` olarak onayladığında ilgili masa tekrar `AVAILABLE` durumuna döner.

---

### 6.5. ELO Güncelleme Hesabı (Turnuva Sonu Modülü)

Turnuva `COMPLETED` durumuna geçtiğinde onaylı ve oynanmış maçlar üzerinden standart FIDE ELO formülü uygulanır:

1. **Beklenen Skor ($E_A$):**
   $$E_A = \frac{1}{1 + 10^{(R_B - R_A)/400}}$$
2. **Yeni ELO ($R'_A$):** $S_{A,t} \in \{1, 0.5, 0\}$ olmak üzere turnuvadaki tüm oynanan maçlar için:
   $$R'_A = \text{round}\!\left(R_A + K \cdot \sum_{t} (S_{A,t} - E_{A,t})\right)$$

* **Gelişim Katsayısı ($K$):** Yeni oyuncular için $K = 40$, standart oyuncular ($R < 2400$) için $K = 20$ alınır. Bay geçilen veya hükmen sonuçlanan maçlar ELO hesabına dahil edilmez.

---

## 7. API Sözleşmesi Taslağı

| Metod & Uç Nokta | Yetki | Açıklama |
| :--- | :--- | :--- |
| `POST /api/auth/login` | Herkes | Kullanıcı doğrulama, JWT ve rol bilgisi dönme |
| `POST /api/auth/register` | Herkes | Yeni oyuncu kaydı |
| `GET /api/tournaments` | Herkes | Turnuva listesi ve durum özetleri |
| `POST /api/tournaments` | `ADMIN` | Yeni turnuva oluşturma |
| `POST /api/tournaments/{id}/players` | `ADMIN` | Turnuvaya oyuncu ekleme / çekilme güncelleme |
| `POST /api/tournaments/{id}/rounds/next` | `ADMIN` | Önceki turu doğrulayıp yeni turu ve masaları üretme |
| `GET /api/tournaments/{id}/rounds/{no}/matches` | Herkes | İlgili turun eşleştirme ve hakem kartı listesi |
| `GET /api/tournaments/{id}/standings` | Herkes | Puan ve Buchholz sıralı puan tablosu |
| `GET /api/tournaments/{id}/bracket` | Herkes | Eleme ağacı düğüm ve kazanan bilgisi |
| `PATCH /api/matches/{matchId}/result` | `REFEREE`, `ADMIN` | Maç sonucu girme, onaylama veya düzenleme |
| `GET / POST /api/zones` | `ADMIN` | Salon bölgeleri, masa ekleme ve doluluk bilgisi |

---

## 8. Ekip İş Bölümü ve Uygulama Takvimi

İki kişilik ekip için çakışmayı en aza indiren paralel iş paylaşımı aşağıdadır. Görev blokları ekip kararına göre birebir takas edilebilir.

### 8.1. Sorumluluk Dağılımı

#### Geliştirici A — Backend, Veritabanı ve Algoritma Motoru

| Görev Paketi | Kapsam | Teslim Kriteri |
| :--- | :--- | :--- |
| **A1. Veritabanı ve JPA** | PostgreSQL şeması (`schema.sql`), JPA Entity/Repository sınıfları, `seed.sql` | 32 oyunculu, 2 bölgeli örnek turnuva verisiyle çalışan DB |
| **A2. Güvenlik ve Auth** | Spring Security + JWT, `PLAYER` / `REFEREE` / `ADMIN` rol koruması | Yetkisiz erişimlerde `401/403`, girişte geçerli JWT |
| **A3. Turnuva & Salon API** | Turnuva, oyuncu, salon bölgesi ve masa CRUD servisleri | Admin KPI ve masa ızgarası verilerinin canlı dönmesi |
| **A4. Eşleştirme Motoru** | İsviçre (Tur 1, $t \ge 2$, bay, renk dengesi, backtracking) ve Masa Atama servisi | Kural ihlali olmadan yeni tur üreten `rounds/next` endpoint'i |
| **A5. Puanlama & Eleme** | Buchholz / Cut-1 / SB hesaplama, hakem skor onay akışı, Eleme ağacı ilerletme ve ELO hesabı | Onay sonrası anlık güncellenen puan tablosu ve braket |
| **A6. Birim Testleri** | Tekrar maç yasağı, tek sayıda oyuncu, üçlü renk yasağı, Buchholz ve eleme ilerletme JUnit testleri | Tüm çekirdek algoritma testlerinin başarılı geçmesi |

#### Geliştirici B — Frontend, Eksik Ekranlar, Entegrasyon ve Dokümantasyon

| Görev Paketi | Kapsam | Teslim Kriteri |
| :--- | :--- | :--- |
| **B1. API Sözleşmesi** | Geliştirici A ile birlikte `docs/api-contract.md` JSON şemalarını sabitleme | Mock JSON ile bağımsız ön yüz geliştirme imkanı |
| **B2. Eksik Ekranlar** | `login.html`, Admin `+ Yeni Turnuva` ve `+ Bölge/Masa Ekle` modalları, `Oyuncular & Roller` görünümü | ZUG tasarım token'larıyla tam uyumlu tüm formlar |
| **B3. İstemci Altyapısı** | Merkezi `api.js` (JWT saklama, hata yakalama, loading state, toast bildirimleri) | Tüm ekranlarda tek merkezden yönetilen API çağrıları |
| **B4. Oyuncu Ekranları** | `index.html`, `puan-tablosu.html`, `eleme-agaci.html` ekranlarını canlı API'ye bağlama | Turnuva seçimi ve arama filtrelerinin gerçek veriyle çalışması |
| **B5. Hakem & Admin Ekranları** | `hakem.html` durum filtreleme/skor onay ve `admin.html` tur başlatma/masa ızgarası bağlantısı | Hakem onayının anında puan tablosuna ve masa doluluğuna yansıması |
| **B6. UX, Test ve Sunum** | Rol bazlı menü gizleme, mobil uyumluluk, Postman/Swagger testi ve `README.md` | Kuruluma ve sunuma hazır final depo |

### 8.2. Dört Fazlı Uygulama Takvimi

| Faz | Geliştirici A | Geliştirici B | Hedef Çıktı |
| :--- | :--- | :--- | :--- |
| **Faz 1: Altyapı** | `A1`, `A2` (DB, Spring Boot, Auth) | `B1`, `B2` (API sözleşmesi, Login ve Admin modalları) | Backend ayakta, eksik ekranlar tamam |
| **Faz 2: Dikey Dilim** | `A3`, Tur 1 eşleştirme, temel skor onay & puan tablosu | `B3`, `B4` (`index`, `puan-tablosu`), `B5` (`hakem`) | İlk uçtan uca çalışan akış: Tur başlat $\rightarrow$ Skor onayla $\rightarrow$ Puan tablosu |
| **Faz 3: Tam Motor** | `A4`, `A5` (Tam İsviçre, Buchholz, Masa Atama, Eleme, ELO) | `B4` (`eleme-agaci`), `B5` (`admin` canlı entegrasyon) | 5 ekranın tamamı gerçek veritabanıyla canlı |
| **Faz 4: Doğrulama** | `A6` (JUnit testleri ve uç durum düzeltmeleri) | `B6` (Responsive kontrol, Swagger/Postman, `README.md`) | Teslime hazır kararlı sürüm |

### 8.3. Git ve İş Birliği Kuralları

* `main` dalı her zaman çalışır durumda tutulur; doğrudan commit atılmaz.
* Özellikler `feat/db-schema`, `feat/swiss-engine`, `feat/ui-modals`, `feat/api-integration` gibi ayrı dallarda geliştirilir ve diğer ekip üyesinin incelemesiyle (Pull Request) birleştirilir.
* JSON alan adlarında veya endpoint yollarında yapılacak her değişiklik önce `docs/api-contract.md` dosyasında güncellenir.

---

## 9. Riskler, Uç Durumlar ve Doğrulama Planı

| Risk / Uç Durum | Olası Etki | Alınacak Önlem |
| :--- | :--- | :--- |
| **İsviçre Son Grupta Eşleşme Kilitlenmesi** | Tekrar maç yasağı yüzünden son iki oyuncunun eşleşememesi | Backtracking ile bir üst puan grubunun son eşleşmesini bozup iki grubu birlikte çözme. |
| **Turnuva Ortasında Oyuncu Çekilmesi** | Tur başında tek sayıda oyuncu kalması veya oynanmamış maç | Oyuncu `WITHDRAWN` yapıldığında sonraki turlara dahil edilmez; aktif turdaki rakibi hükmen galip sayılır. |
| **Yetersiz Masa Kapasitesi** | Eşleştirme sayısının salondaki masa sayısını aşması | `BoardAllocationService` tur açılmadan kapasiteyi kontrol eder ve açıklayıcı hata döner. |
| **Eş Zamanlı Hakem Skor Onayı** | İki hakemin aynı maça aynı anda farklı skor girmesi | `matches` tablosunda iyimser kilitleme (`@Version`) ve onay sonrası düzenleme kaydı tutma. |
| **Eleme Maçında Beraberlik Girişi** | Bir üst tura kimin çıkacağının belirsiz kalması | Backend `KNOCKOUT` formatında `DRAW` skorunu reddeder; arayüzde beraberlik butonu devre dışı bırakılır. |

Test süreci üç katmanda yürütülür: çekirdek algoritmalar için **JUnit 5 birim testleri**, API uç noktaları ve rol yetkileri için **Postman / Swagger entegrasyon testleri**, tüm ekranlar ve tarayıcı boyutları için **uçtan uca manuel senaryo testi** (turnuva oluşturma $\rightarrow$ 5 tur İsviçre $\rightarrow$ ilk 8 Tekli Eleme $\rightarrow$ şampiyon ilanı).