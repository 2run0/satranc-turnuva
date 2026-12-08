-- ============================================================================
-- ZUG - Satranc Turnuva Yonetim Sistemi
-- Ornek Baslangic Verileri (02_seed.sql)
--
-- Notlar (01_schema.sql CHECK kisitlarina birebir uyum):
--   1. kullanicilar.rol  -> Sadece 'BAS_HAKEM' veya 'OYUNCU' (admin + hakem
--      hesaplari bu kisit geregi 'BAS_HAKEM' rolunde tanimlanmistir).
--   2. turnuvalar.durum  -> Sadece 'HAZIRLIK', 'DEVAM' veya 'BITTI'.
--   3. masalar.durum     -> Sadece 'MUSAIT', 'DOLU' veya 'BAKIMDA'.
--   4. turnuva_katilimcilari -> trg_kontrol_katilimci_rolu geregi yalnizca
--      'OYUNCU' rolundeki kullanicilar eklenir.
-- ============================================================================

BEGIN;

-- 1. Salon Bolgeleri (A ve B Bolgeleri)
INSERT INTO public.salon_bolgeleri (bolge_adi, aciklama)
VALUES
    ('A Bölgesi', 'Ana salon ust siralar (liderlik masalari)'),
    ('B Bölgesi', 'Yan salon orta ve alt siralar')
ON CONFLICT (bolge_adi) DO NOTHING;

-- 2. Masalar (A ve B Bolgeleri icin 10'ar adet MUSAIT masa)
INSERT INTO public.masalar (bolge_id, masa_no, durum)
SELECT sb.bolge_id, gs.masa_no, 'MUSAIT'
FROM public.salon_bolgeleri sb
CROSS JOIN generate_series(1, 10) AS gs(masa_no)
WHERE sb.bolge_adi IN ('A Bölgesi', 'B Bölgesi')
ON CONFLICT (bolge_id, masa_no) DO NOTHING;

-- 3. Kullanicilar: 1 Yonetici (admin) + 1 Bas Hakem (hakem) + 16 Oyuncu
-- Not: sifre_hash alanlari gelistirme/ornek amacli yer tutucudur.
INSERT INTO public.kullanicilar (kullanici_adi, sifre_hash, ad_soyad, rol, elo_puani)
VALUES
    -- Yonetici / Turnuva Direktoru (01_schema.sql kisiti geregi BAS_HAKEM)
    ('admin',      '$2a$10$zugSeedPlaceholderHashAdmin00000000000000000000000000', 'Ahmet Yılmaz (Yönetici)', 'BAS_HAKEM', 1800),
    -- Bas Hakem
    ('hakem',      '$2a$10$zugSeedPlaceholderHashHakem00000000000000000000000000', 'Selin Demir (Baş Hakem)', 'BAS_HAKEM', 1750),

    -- 16 Oyuncu (ELO puani yuksekten dusuge)
    ('kerem_k',    '$2a$10$zugSeedPlaceholderHashPlayer0100000000000000000000000', 'Kerem Kaya',              'OYUNCU', 2140),
    ('zeynep_a',   '$2a$10$zugSeedPlaceholderHashPlayer02000000000000000000000', 'Zeynep Arslan',           'OYUNCU', 2085),
    ('mert_c',     '$2a$10$zugSeedPlaceholderHashPlayer03000000000000000000000', 'Mert Çelik',              'OYUNCU', 2020),
    ('elif_s',     '$2a$10$zugSeedPlaceholderHashPlayer04000000000000000000000', 'Elif Şahin',              'OYUNCU', 1975),
    ('can_o',      '$2a$10$zugSeedPlaceholderHashPlayer05000000000000000000000', 'Can Öztürk',              'OYUNCU', 1930),
    ('defne_y',    '$2a$10$zugSeedPlaceholderHashPlayer06000000000000000000000', 'Defne Yıldız',            'OYUNCU', 1880),
    ('emre_a',     '$2a$10$zugSeedPlaceholderHashPlayer07000000000000000000000', 'Emre Aydın',              'OYUNCU', 1840),
    ('irem_k',     '$2a$10$zugSeedPlaceholderHashPlayer08000000000000000000000', 'İrem Koç',                'OYUNCU', 1795),
    ('burak_d',    '$2a$10$zugSeedPlaceholderHashPlayer09000000000000000000000', 'Burak Doğan',             'OYUNCU', 1740),
    ('melis_e',    '$2a$10$zugSeedPlaceholderHashPlayer10000000000000000000000', 'Melis Erdoğan',           'OYUNCU', 1690),
    ('kaan_u',     '$2a$10$zugSeedPlaceholderHashPlayer11000000000000000000000', 'Kaan Uzun',               'OYUNCU', 1645),
    ('ayse_t',     '$2a$10$zugSeedPlaceholderHashPlayer12000000000000000000000', 'Ayşe Taş',                'OYUNCU', 1590),
    ('yusuf_b',    '$2a$10$zugSeedPlaceholderHashPlayer13000000000000000000000', 'Yusuf Bulut',             'OYUNCU', 1540),
    ('ece_g',      '$2a$10$zugSeedPlaceholderHashPlayer14000000000000000000000', 'Ece Güneş',               'OYUNCU', 1485),
    ('onur_p',     '$2a$10$zugSeedPlaceholderHashPlayer15000000000000000000000', 'Onur Polat',              'OYUNCU', 1420),
    ('deniz_k',    '$2a$10$zugSeedPlaceholderHashPlayer16000000000000000000000', 'Deniz Kurt',              'OYUNCU', 1360)
ON CONFLICT (kullanici_adi) DO NOTHING;

-- 4. Ornek Isvicre Turnuvasi
INSERT INTO public.turnuvalar (turnuva_adi, turnuva_tipi, toplam_tur_sayisi, durum)
SELECT 'ZUG Bahar Açık 2026', 'ISVICRE', 5, 'HAZIRLIK'
WHERE NOT EXISTS (
    SELECT 1 FROM public.turnuvalar WHERE turnuva_adi = 'ZUG Bahar Açık 2026'
);

-- 5. 16 Oyuncunun Ornek Turnuvaya Kaydi
INSERT INTO public.turnuva_katilimcilari (turnuva_id, kullanici_id, aktif, baslangic_elo)
SELECT t.turnuva_id, k.kullanici_id, TRUE, k.elo_puani
FROM public.turnuvalar t
JOIN public.kullanicilar k ON k.rol = 'OYUNCU'
WHERE t.turnuva_adi = 'ZUG Bahar Açık 2026'
  AND k.kullanici_adi IN (
      'kerem_k', 'zeynep_a', 'mert_c', 'elif_s',
      'can_o', 'defne_y', 'emre_a', 'irem_k',
      'burak_d', 'melis_e', 'kaan_u', 'ayse_t',
      'yusuf_b', 'ece_g', 'onur_p', 'deniz_k'
  )
ON CONFLICT (turnuva_id, kullanici_id) DO NOTHING;

COMMIT;
