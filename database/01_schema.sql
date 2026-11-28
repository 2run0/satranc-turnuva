--
-- PostgreSQL database dump
--

\restrict tRAn47Nx3f5cKieZosgNSN2kulRmiDDuEtOSqiZilaX9weAlQUiA1Pya3PD4ytc

-- Dumped from database version 17.11
-- Dumped by pg_dump version 17.11

-- Started on 2026-11-28 22:45:11

SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET transaction_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

--
-- TOC entry 231 (class 1255 OID 32903)
-- Name: fn_kontrol_katilimci_rolu(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.fn_kontrol_katilimci_rolu() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
DECLARE
    v_rol VARCHAR(10);
BEGIN
    SELECT rol INTO v_rol FROM kullanicilar WHERE kullanici_id = NEW.kullanici_id;
    IF v_rol IS DISTINCT FROM 'OYUNCU' THEN
        RAISE EXCEPTION 'Sadece OYUNCU rolündeki kullanıcılar turnuvaya katılımcı olarak eklenebilir!';
    END IF;
    RETURN NEW;
END;
$$;


--
-- TOC entry 232 (class 1255 OID 32905)
-- Name: fn_kontrol_mac_kurallari(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.fn_kontrol_mac_kurallari() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
DECLARE
    v_turnuva_id    INT;
    v_tur_no        INT;
    v_turnuva_tipi  VARCHAR(10);
    v_hedef_turnuva INT;
    v_hedef_tur_no  INT;
    v_masa_durum    VARCHAR(10);
BEGIN
    -- Paralel oyuncu atamalarını seri hale getirmek için ilgili tur satırını kilitle
    SELECT t.turnuva_id, t.tur_no, tr.turnuva_tipi
    INTO v_turnuva_id, v_tur_no, v_turnuva_tipi
    FROM turlar t
    JOIN turnuvalar tr ON tr.turnuva_id = t.turnuva_id
    WHERE t.tur_id = NEW.tur_id
    FOR UPDATE OF t;

    -- 1. Masa uygunluk kontrolü
    IF NEW.masa_id IS NOT NULL AND (TG_OP = 'INSERT' OR NEW.masa_id IS DISTINCT FROM OLD.masa_id) THEN
        SELECT durum INTO v_masa_durum FROM masalar WHERE masa_id = NEW.masa_id FOR UPDATE;
        IF v_masa_durum IS DISTINCT FROM 'MUSAIT' THEN
            RAISE EXCEPTION 'Seçilen masa müsait değil (Mevcut durum: %)!', v_masa_durum;
        END IF;
    END IF;

    -- 2. Bracket (sonraki_mac_id) bütünlük kontrolü
    IF NEW.sonraki_mac_id IS NOT NULL THEN
        IF v_turnuva_tipi IS DISTINCT FROM 'ELEME' THEN
            RAISE EXCEPTION 'sonraki_mac_id yalnızca ELEME tipindeki turnuvalarda kullanılabilir!';
        END IF;

        SELECT t.turnuva_id, t.tur_no INTO v_hedef_turnuva, v_hedef_tur_no
        FROM maclar m JOIN turlar t ON t.tur_id = m.tur_id
        WHERE m.mac_id = NEW.sonraki_mac_id;

        IF NOT FOUND THEN
            RAISE EXCEPTION 'Belirtilen sonraki_mac_id (%) bulunamadı!', NEW.sonraki_mac_id;
        END IF;

        IF v_hedef_turnuva IS DISTINCT FROM v_turnuva_id OR v_hedef_tur_no <= v_tur_no THEN
            RAISE EXCEPTION 'sonraki_mac_id aynı turnuvada ve daha ileri bir turda olmalıdır!';
        END IF;
    END IF;

    -- 3. Beyaz oyuncu kontrolü
    IF NEW.beyaz_oyuncu_id IS NOT NULL THEN
        IF NOT EXISTS (
            SELECT 1 FROM turnuva_katilimcilari 
            WHERE turnuva_id = v_turnuva_id AND kullanici_id = NEW.beyaz_oyuncu_id
        ) THEN
            RAISE EXCEPTION 'Beyaz oyuncu bu turnuvaya kayıtlı değil!';
        END IF;

        IF EXISTS (
            SELECT 1 FROM maclar
            WHERE tur_id = NEW.tur_id
              AND mac_id <> COALESCE(NEW.mac_id, -1)
              AND (beyaz_oyuncu_id = NEW.beyaz_oyuncu_id OR siyah_oyuncu_id = NEW.beyaz_oyuncu_id)
        ) THEN
            RAISE EXCEPTION 'Beyaz oyuncu aynı turda birden fazla maça atanamaz!';
        END IF;
    END IF;

    -- 4. Siyah oyuncu kontrolü
    IF NEW.siyah_oyuncu_id IS NOT NULL THEN
        IF NOT EXISTS (
            SELECT 1 FROM turnuva_katilimcilari 
            WHERE turnuva_id = v_turnuva_id AND kullanici_id = NEW.siyah_oyuncu_id
        ) THEN
            RAISE EXCEPTION 'Siyah oyuncu bu turnuvaya kayıtlı değil!';
        END IF;

        IF EXISTS (
            SELECT 1 FROM maclar
            WHERE tur_id = NEW.tur_id
              AND mac_id <> COALESCE(NEW.mac_id, -1)
              AND (beyaz_oyuncu_id = NEW.siyah_oyuncu_id OR siyah_oyuncu_id = NEW.siyah_oyuncu_id)
        ) THEN
            RAISE EXCEPTION 'Siyah oyuncu aynı turda birden fazla maça atanamaz!';
        END IF;
    END IF;

    RETURN NEW;
END;
$$;


--
-- TOC entry 244 (class 1255 OID 32907)
-- Name: fn_mac_sonrasi_otomasyon(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.fn_mac_sonrasi_otomasyon() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
DECLARE
    v_yeni_kazanan  INT := NULL;
    v_eski_kazanan  INT := NULL;
    v_hedef_durum   VARCHAR(12);
    v_hedef_slot    INT;
BEGIN
    -- ========================================================
    -- A) Masa Durumu Senkronizasyonu
    -- ========================================================
    IF TG_OP = 'INSERT' THEN
        IF NEW.masa_id IS NOT NULL AND NEW.onay_durumu <> 'ONAYLANDI' THEN
            UPDATE masalar SET durum = 'DOLU' WHERE masa_id = NEW.masa_id AND durum = 'MUSAIT';
        END IF;

    ELSIF TG_OP = 'UPDATE' THEN
        IF OLD.masa_id IS NOT NULL AND (OLD.masa_id IS DISTINCT FROM NEW.masa_id OR NEW.onay_durumu = 'ONAYLANDI') THEN
            IF NOT EXISTS (
                SELECT 1 FROM maclar WHERE masa_id = OLD.masa_id AND onay_durumu <> 'ONAYLANDI'
            ) THEN
                UPDATE masalar SET durum = 'MUSAIT' WHERE masa_id = OLD.masa_id AND durum <> 'BAKIMDA';
            END IF;
        END IF;

        IF NEW.masa_id IS NOT NULL AND NEW.onay_durumu <> 'ONAYLANDI' THEN
            UPDATE masalar SET durum = 'DOLU' WHERE masa_id = NEW.masa_id AND durum = 'MUSAIT';
        END IF;

    ELSIF TG_OP = 'DELETE' THEN
        IF OLD.masa_id IS NOT NULL THEN
            IF NOT EXISTS (
                SELECT 1 FROM maclar WHERE masa_id = OLD.masa_id AND onay_durumu <> 'ONAYLANDI'
            ) THEN
                UPDATE masalar SET durum = 'MUSAIT' WHERE masa_id = OLD.masa_id AND durum <> 'BAKIMDA';
            END IF;
        END IF;

        -- DELETE durumunda üst tura aktarılan eski kazananı geri al
        IF OLD.sonraki_mac_id IS NOT NULL AND OLD.onay_durumu = 'ONAYLANDI' THEN
            IF OLD.sonuc = '1-0' THEN
                v_eski_kazanan := OLD.beyaz_oyuncu_id;
            ELSIF OLD.sonuc = '0-1' THEN
                v_eski_kazanan := OLD.siyah_oyuncu_id;
            END IF;

            IF v_eski_kazanan IS NOT NULL THEN
                IF OLD.sonraki_mac_rengi = 'BEYAZ' THEN
                    UPDATE maclar SET beyaz_oyuncu_id = NULL
                    WHERE mac_id = OLD.sonraki_mac_id
                      AND onay_durumu <> 'ONAYLANDI'
                      AND beyaz_oyuncu_id = v_eski_kazanan;
                ELSIF OLD.sonraki_mac_rengi = 'SIYAH' THEN
                    UPDATE maclar SET siyah_oyuncu_id = NULL
                    WHERE mac_id = OLD.sonraki_mac_id
                      AND onay_durumu <> 'ONAYLANDI'
                      AND siyah_oyuncu_id = v_eski_kazanan;
                END IF;
            END IF;
        END IF;

        RETURN OLD;
    END IF;

    -- ========================================================
    -- B) Eleme Sisteminde Güvenli Kazanan Aktarımı ve Geri Alma
    -- ========================================================
    IF NEW.sonraki_mac_id IS NOT NULL AND (
        TG_OP = 'INSERT'
        OR OLD.onay_durumu IS DISTINCT FROM NEW.onay_durumu
        OR OLD.sonuc IS DISTINCT FROM NEW.sonuc
    ) THEN
        -- Eski kazananı belirle (UPDATE ise)
        IF TG_OP = 'UPDATE' AND OLD.onay_durumu = 'ONAYLANDI' THEN
            IF OLD.sonuc = '1-0' THEN v_eski_kazanan := OLD.beyaz_oyuncu_id;
            ELSIF OLD.sonuc = '0-1' THEN v_eski_kazanan := OLD.siyah_oyuncu_id;
            END IF;
        END IF;

        -- Yeni kazananı belirle
        IF NEW.onay_durumu = 'ONAYLANDI' THEN
            IF NEW.sonuc = '1-0' THEN v_yeni_kazanan := NEW.beyaz_oyuncu_id;
            ELSIF NEW.sonuc = '0-1' THEN v_yeni_kazanan := NEW.siyah_oyuncu_id;
            END IF;
        END IF;

        -- Hedef maçı kilitle ve mevcut slotu kontrol et
        SELECT onay_durumu,
               CASE WHEN NEW.sonraki_mac_rengi = 'BEYAZ' THEN beyaz_oyuncu_id ELSE siyah_oyuncu_id END
        INTO v_hedef_durum, v_hedef_slot
        FROM maclar WHERE mac_id = NEW.sonraki_mac_id FOR UPDATE;

        IF v_hedef_durum = 'ONAYLANDI' THEN
            RAISE EXCEPTION 'Üst turdaki maç (%) zaten onaylandığı için oyuncu değiştirilemez!', NEW.sonraki_mac_id;
        END IF;

        IF v_hedef_slot IS NOT NULL AND v_hedef_slot IS DISTINCT FROM v_eski_kazanan AND v_hedef_slot IS DISTINCT FROM v_yeni_kazanan THEN
            RAISE EXCEPTION 'Üst turdaki maçın (%) % slotu başka bir oyuncu ile dolu!', NEW.sonraki_mac_id, NEW.sonraki_mac_rengi;
        END IF;

        IF NEW.sonraki_mac_rengi = 'BEYAZ' THEN
            UPDATE maclar SET beyaz_oyuncu_id = v_yeni_kazanan WHERE mac_id = NEW.sonraki_mac_id;
        ELSIF NEW.sonraki_mac_rengi = 'SIYAH' THEN
            UPDATE maclar SET siyah_oyuncu_id = v_yeni_kazanan WHERE mac_id = NEW.sonraki_mac_id;
        END IF;
    END IF;

    RETURN NEW;
END;
$$;


--
-- TOC entry 247 (class 1255 OID 32911)
-- Name: fn_salon_tur_raporu(integer); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.fn_salon_tur_raporu(p_tur_id integer) RETURNS TABLE(bolge_adi character varying, toplam_masa bigint, atanan_mac bigint, onaylanan_mac bigint, bekleyen_mac bigint, itiraz_mac bigint)
    LANGUAGE plpgsql
    AS $$
BEGIN
    RETURN QUERY
    SELECT 
        sb.bolge_adi,
        COUNT(DISTINCT ms.masa_id) AS toplam_masa,
        COUNT(mc.mac_id) AS atanan_mac,
        COUNT(mc.mac_id) FILTER (WHERE mc.onay_durumu = 'ONAYLANDI') AS onaylanan_mac,
        COUNT(mc.mac_id) FILTER (WHERE mc.onay_durumu = 'BEKLEMEDE') AS bekleyen_mac,
        COUNT(mc.mac_id) FILTER (WHERE mc.onay_durumu = 'ITIRAZ') AS itiraz_mac
    FROM salon_bolgeleri sb
    LEFT JOIN masalar ms ON ms.bolge_id = sb.bolge_id
    LEFT JOIN maclar mc ON mc.masa_id = ms.masa_id AND mc.tur_id = p_tur_id
    GROUP BY sb.bolge_id, sb.bolge_adi
    ORDER BY sb.bolge_adi;
END;
$$;


--
-- TOC entry 245 (class 1255 OID 32909)
-- Name: sp_mac_onayla(integer, integer, character varying); Type: PROCEDURE; Schema: public; Owner: -
--

CREATE PROCEDURE public.sp_mac_onayla(IN p_mac_id integer, IN p_hakem_id integer, IN p_yeni_sonuc character varying)
    LANGUAGE plpgsql
    AS $$
DECLARE
    v_rol          VARCHAR(10);
    v_mevcut_durum VARCHAR(12);
BEGIN
    SELECT rol INTO v_rol FROM kullanicilar WHERE kullanici_id = p_hakem_id;

    IF v_rol IS DISTINCT FROM 'BAS_HAKEM' THEN
        RAISE EXCEPTION 'Yetkisiz işlem: Sadece BAS_HAKEM rolündeki kullanıcı maç onaylayabilir.';
    END IF;

    IF p_yeni_sonuc IS NULL OR p_yeni_sonuc NOT IN ('1-0', '0-1', '1/2-1/2') THEN
        RAISE EXCEPTION 'Geçersiz sonuç kodu! Sadece 1-0, 0-1 veya 1/2-1/2 onaylanabilir.';
    END IF;

    SELECT onay_durumu INTO v_mevcut_durum FROM maclar WHERE mac_id = p_mac_id FOR UPDATE;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Belirtilen mac_id (%) bulunamadı.', p_mac_id;
    END IF;

    IF v_mevcut_durum = 'ONAYLANDI' THEN
        RAISE EXCEPTION 'Bu maç zaten onaylanmış. Sonucu değiştirmek için önce ITIRAZ durumuna alınmalıdır.';
    END IF;

    UPDATE maclar
    SET sonuc = p_yeni_sonuc,
        onay_durumu = 'ONAYLANDI',
        onaylayan_id = p_hakem_id
    WHERE mac_id = p_mac_id;
END;
$$;


--
-- TOC entry 246 (class 1255 OID 32910)
-- Name: sp_masa_ata(integer, integer); Type: PROCEDURE; Schema: public; Owner: -
--

CREATE PROCEDURE public.sp_masa_ata(IN p_mac_id integer, IN p_masa_id integer)
    LANGUAGE plpgsql
    AS $$
DECLARE
    v_masa_durum VARCHAR(10);
BEGIN
    SELECT durum INTO v_masa_durum FROM masalar WHERE masa_id = p_masa_id FOR UPDATE;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Belirtilen masa_id (%) bulunamadı.', p_masa_id;
    END IF;

    IF v_masa_durum IS DISTINCT FROM 'MUSAIT' THEN
        RAISE EXCEPTION 'Seçilen masa şu an müsait değil (Durum: %).', v_masa_durum;
    END IF;

    UPDATE maclar SET masa_id = p_masa_id WHERE mac_id = p_mac_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Belirtilen mac_id (%) bulunamadı.', p_mac_id;
    END IF;
END;
$$;


SET default_tablespace = '';

SET default_table_access_method = heap;

--
-- TOC entry 218 (class 1259 OID 32770)
-- Name: kullanicilar; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.kullanicilar (
    kullanici_id integer NOT NULL,
    kullanici_adi character varying(30) NOT NULL,
    sifre_hash character varying(255) NOT NULL,
    ad_soyad character varying(80) NOT NULL,
    rol character varying(10) NOT NULL,
    elo_puani integer DEFAULT 1200 NOT NULL,
    CONSTRAINT kullanicilar_elo_puani_check CHECK ((elo_puani >= 0)),
    CONSTRAINT kullanicilar_rol_check CHECK (((rol)::text = ANY ((ARRAY['BAS_HAKEM'::character varying, 'OYUNCU'::character varying])::text[])))
);


--
-- TOC entry 217 (class 1259 OID 32769)
-- Name: kullanicilar_kullanici_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.kullanicilar_kullanici_id_seq
    AS integer
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- TOC entry 4998 (class 0 OID 0)
-- Dependencies: 217
-- Name: kullanicilar_kullanici_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.kullanicilar_kullanici_id_seq OWNED BY public.kullanicilar.kullanici_id;


--
-- TOC entry 229 (class 1259 OID 32852)
-- Name: maclar; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.maclar (
    mac_id integer NOT NULL,
    tur_id integer NOT NULL,
    masa_id integer,
    beyaz_oyuncu_id integer,
    siyah_oyuncu_id integer,
    sonuc character varying(10),
    onay_durumu character varying(12) DEFAULT 'BEKLEMEDE'::character varying NOT NULL,
    onaylayan_id integer,
    sonraki_mac_id integer,
    sonraki_mac_rengi character varying(6),
    CONSTRAINT chk_bracket_cift_yonlu CHECK ((((sonraki_mac_id IS NULL) AND (sonraki_mac_rengi IS NULL)) OR ((sonraki_mac_id IS NOT NULL) AND (sonraki_mac_rengi IS NOT NULL)))),
    CONSTRAINT chk_farkli_oyuncular CHECK (((beyaz_oyuncu_id IS DISTINCT FROM siyah_oyuncu_id) OR ((beyaz_oyuncu_id IS NULL) AND (siyah_oyuncu_id IS NULL)))),
    CONSTRAINT chk_kendine_yonlendirme CHECK (((sonraki_mac_id IS NULL) OR (sonraki_mac_id <> mac_id))),
    CONSTRAINT chk_onay_sonuc_uyumu CHECK ((((onay_durumu)::text <> 'ONAYLANDI'::text) OR (sonuc IS NOT NULL))),
    CONSTRAINT maclar_onay_durumu_check CHECK (((onay_durumu)::text = ANY ((ARRAY['BEKLEMEDE'::character varying, 'ITIRAZ'::character varying, 'ONAYLANDI'::character varying])::text[]))),
    CONSTRAINT maclar_sonraki_mac_rengi_check CHECK (((sonraki_mac_rengi)::text = ANY ((ARRAY['BEYAZ'::character varying, 'SIYAH'::character varying])::text[]))),
    CONSTRAINT maclar_sonuc_check CHECK (((sonuc)::text = ANY ((ARRAY['1-0'::character varying, '0-1'::character varying, '1/2-1/2'::character varying])::text[])))
);


--
-- TOC entry 228 (class 1259 OID 32851)
-- Name: maclar_mac_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.maclar_mac_id_seq
    AS integer
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- TOC entry 4999 (class 0 OID 0)
-- Dependencies: 228
-- Name: maclar_mac_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.maclar_mac_id_seq OWNED BY public.maclar.mac_id;


--
-- TOC entry 224 (class 1259 OID 32802)
-- Name: masalar; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.masalar (
    masa_id integer NOT NULL,
    bolge_id integer NOT NULL,
    masa_no integer NOT NULL,
    durum character varying(10) DEFAULT 'MUSAIT'::character varying NOT NULL,
    CONSTRAINT masalar_durum_check CHECK (((durum)::text = ANY ((ARRAY['MUSAIT'::character varying, 'DOLU'::character varying, 'BAKIMDA'::character varying])::text[]))),
    CONSTRAINT masalar_masa_no_check CHECK ((masa_no > 0))
);


--
-- TOC entry 223 (class 1259 OID 32801)
-- Name: masalar_masa_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.masalar_masa_id_seq
    AS integer
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- TOC entry 5000 (class 0 OID 0)
-- Dependencies: 223
-- Name: masalar_masa_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.masalar_masa_id_seq OWNED BY public.masalar.masa_id;


--
-- TOC entry 222 (class 1259 OID 32793)
-- Name: salon_bolgeleri; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.salon_bolgeleri (
    bolge_id integer NOT NULL,
    bolge_adi character varying(50) NOT NULL,
    aciklama character varying(200)
);


--
-- TOC entry 221 (class 1259 OID 32792)
-- Name: salon_bolgeleri_bolge_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.salon_bolgeleri_bolge_id_seq
    AS integer
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- TOC entry 5001 (class 0 OID 0)
-- Dependencies: 221
-- Name: salon_bolgeleri_bolge_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.salon_bolgeleri_bolge_id_seq OWNED BY public.salon_bolgeleri.bolge_id;


--
-- TOC entry 226 (class 1259 OID 32819)
-- Name: turlar; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.turlar (
    tur_id integer NOT NULL,
    turnuva_id integer NOT NULL,
    tur_no integer NOT NULL,
    baslangic_tar timestamp without time zone DEFAULT CURRENT_TIMESTAMP,
    durum character varying(15) DEFAULT 'BEKLEMEDE'::character varying NOT NULL,
    CONSTRAINT turlar_durum_check CHECK (((durum)::text = ANY ((ARRAY['BEKLEMEDE'::character varying, 'OYNANIYOR'::character varying, 'TAMAMLANDI'::character varying])::text[]))),
    CONSTRAINT turlar_tur_no_check CHECK ((tur_no > 0))
);


--
-- TOC entry 225 (class 1259 OID 32818)
-- Name: turlar_tur_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.turlar_tur_id_seq
    AS integer
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- TOC entry 5002 (class 0 OID 0)
-- Dependencies: 225
-- Name: turlar_tur_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.turlar_tur_id_seq OWNED BY public.turlar.tur_id;


--
-- TOC entry 227 (class 1259 OID 32836)
-- Name: turnuva_katilimcilari; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.turnuva_katilimcilari (
    turnuva_id integer NOT NULL,
    kullanici_id integer NOT NULL,
    aktif boolean DEFAULT true NOT NULL,
    baslangic_elo integer
);


--
-- TOC entry 220 (class 1259 OID 32782)
-- Name: turnuvalar; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.turnuvalar (
    turnuva_id integer NOT NULL,
    turnuva_adi character varying(100) NOT NULL,
    turnuva_tipi character varying(10) NOT NULL,
    toplam_tur_sayisi integer NOT NULL,
    durum character varying(15) DEFAULT 'HAZIRLIK'::character varying NOT NULL,
    CONSTRAINT turnuvalar_durum_check CHECK (((durum)::text = ANY ((ARRAY['HAZIRLIK'::character varying, 'DEVAM'::character varying, 'BITTI'::character varying])::text[]))),
    CONSTRAINT turnuvalar_toplam_tur_sayisi_check CHECK ((toplam_tur_sayisi > 0)),
    CONSTRAINT turnuvalar_turnuva_tipi_check CHECK (((turnuva_tipi)::text = ANY ((ARRAY['ISVICRE'::character varying, 'DONER'::character varying, 'ELEME'::character varying])::text[])))
);


--
-- TOC entry 219 (class 1259 OID 32781)
-- Name: turnuvalar_turnuva_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.turnuvalar_turnuva_id_seq
    AS integer
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- TOC entry 5003 (class 0 OID 0)
-- Dependencies: 219
-- Name: turnuvalar_turnuva_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.turnuvalar_turnuva_id_seq OWNED BY public.turnuvalar.turnuva_id;


--
-- TOC entry 230 (class 1259 OID 32898)
-- Name: vw_turnuva_puan_durumu; Type: VIEW; Schema: public; Owner: -
--

CREATE VIEW public.vw_turnuva_puan_durumu AS
 SELECT tk.turnuva_id,
    k.kullanici_id,
    k.ad_soyad,
    k.elo_puani,
    count(m.mac_id) AS oynanan_mac,
    COALESCE(sum(
        CASE
            WHEN ((m.beyaz_oyuncu_id = k.kullanici_id) AND ((m.sonuc)::text = '1-0'::text)) THEN 1.0
            WHEN ((m.siyah_oyuncu_id = k.kullanici_id) AND ((m.sonuc)::text = '0-1'::text)) THEN 1.0
            WHEN ((m.sonuc)::text = '1/2-1/2'::text) THEN 0.5
            ELSE 0.0
        END), 0.0) AS toplam_puan
   FROM (((public.turnuva_katilimcilari tk
     JOIN public.kullanicilar k ON ((k.kullanici_id = tk.kullanici_id)))
     LEFT JOIN public.turlar t ON ((t.turnuva_id = tk.turnuva_id)))
     LEFT JOIN public.maclar m ON (((m.tur_id = t.tur_id) AND ((m.onay_durumu)::text = 'ONAYLANDI'::text) AND (m.sonuc IS NOT NULL) AND ((m.beyaz_oyuncu_id = k.kullanici_id) OR (m.siyah_oyuncu_id = k.kullanici_id)))))
  GROUP BY tk.turnuva_id, k.kullanici_id, k.ad_soyad, k.elo_puani;


--
-- TOC entry 4781 (class 2604 OID 32773)
-- Name: kullanicilar kullanici_id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.kullanicilar ALTER COLUMN kullanici_id SET DEFAULT nextval('public.kullanicilar_kullanici_id_seq'::regclass);


--
-- TOC entry 4792 (class 2604 OID 32855)
-- Name: maclar mac_id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.maclar ALTER COLUMN mac_id SET DEFAULT nextval('public.maclar_mac_id_seq'::regclass);


--
-- TOC entry 4786 (class 2604 OID 32805)
-- Name: masalar masa_id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.masalar ALTER COLUMN masa_id SET DEFAULT nextval('public.masalar_masa_id_seq'::regclass);


--
-- TOC entry 4785 (class 2604 OID 32796)
-- Name: salon_bolgeleri bolge_id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.salon_bolgeleri ALTER COLUMN bolge_id SET DEFAULT nextval('public.salon_bolgeleri_bolge_id_seq'::regclass);


--
-- TOC entry 4788 (class 2604 OID 32822)
-- Name: turlar tur_id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.turlar ALTER COLUMN tur_id SET DEFAULT nextval('public.turlar_tur_id_seq'::regclass);


--
-- TOC entry 4783 (class 2604 OID 32785)
-- Name: turnuvalar turnuva_id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.turnuvalar ALTER COLUMN turnuva_id SET DEFAULT nextval('public.turnuvalar_turnuva_id_seq'::regclass);


--
-- TOC entry 4811 (class 2606 OID 32780)
-- Name: kullanicilar kullanicilar_kullanici_adi_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.kullanicilar
    ADD CONSTRAINT kullanicilar_kullanici_adi_key UNIQUE (kullanici_adi);


--
-- TOC entry 4813 (class 2606 OID 32778)
-- Name: kullanicilar kullanicilar_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.kullanicilar
    ADD CONSTRAINT kullanicilar_pkey PRIMARY KEY (kullanici_id);


--
-- TOC entry 4831 (class 2606 OID 32865)
-- Name: maclar maclar_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.maclar
    ADD CONSTRAINT maclar_pkey PRIMARY KEY (mac_id);


--
-- TOC entry 4821 (class 2606 OID 32812)
-- Name: masalar masalar_bolge_id_masa_no_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.masalar
    ADD CONSTRAINT masalar_bolge_id_masa_no_key UNIQUE (bolge_id, masa_no);


--
-- TOC entry 4823 (class 2606 OID 32810)
-- Name: masalar masalar_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.masalar
    ADD CONSTRAINT masalar_pkey PRIMARY KEY (masa_id);


--
-- TOC entry 4817 (class 2606 OID 32800)
-- Name: salon_bolgeleri salon_bolgeleri_bolge_adi_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.salon_bolgeleri
    ADD CONSTRAINT salon_bolgeleri_bolge_adi_key UNIQUE (bolge_adi);


--
-- TOC entry 4819 (class 2606 OID 32798)
-- Name: salon_bolgeleri salon_bolgeleri_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.salon_bolgeleri
    ADD CONSTRAINT salon_bolgeleri_pkey PRIMARY KEY (bolge_id);


--
-- TOC entry 4825 (class 2606 OID 32828)
-- Name: turlar turlar_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.turlar
    ADD CONSTRAINT turlar_pkey PRIMARY KEY (tur_id);


--
-- TOC entry 4827 (class 2606 OID 32830)
-- Name: turlar turlar_turnuva_id_tur_no_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.turlar
    ADD CONSTRAINT turlar_turnuva_id_tur_no_key UNIQUE (turnuva_id, tur_no);


--
-- TOC entry 4829 (class 2606 OID 32840)
-- Name: turnuva_katilimcilari turnuva_katilimcilari_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.turnuva_katilimcilari
    ADD CONSTRAINT turnuva_katilimcilari_pkey PRIMARY KEY (turnuva_id, kullanici_id);


--
-- TOC entry 4815 (class 2606 OID 32791)
-- Name: turnuvalar turnuvalar_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.turnuvalar
    ADD CONSTRAINT turnuvalar_pkey PRIMARY KEY (turnuva_id);


--
-- TOC entry 4833 (class 2606 OID 32867)
-- Name: maclar uq_tur_masa; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.maclar
    ADD CONSTRAINT uq_tur_masa UNIQUE (tur_id, masa_id);


--
-- TOC entry 4844 (class 2620 OID 32904)
-- Name: turnuva_katilimcilari trg_kontrol_katilimci_rolu; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_kontrol_katilimci_rolu BEFORE INSERT OR UPDATE ON public.turnuva_katilimcilari FOR EACH ROW EXECUTE FUNCTION public.fn_kontrol_katilimci_rolu();


--
-- TOC entry 4845 (class 2620 OID 32906)
-- Name: maclar trg_kontrol_mac_kurallari; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_kontrol_mac_kurallari BEFORE INSERT OR UPDATE ON public.maclar FOR EACH ROW EXECUTE FUNCTION public.fn_kontrol_mac_kurallari();


--
-- TOC entry 4846 (class 2620 OID 32908)
-- Name: maclar trg_mac_sonrasi_otomasyon; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_mac_sonrasi_otomasyon AFTER INSERT OR DELETE OR UPDATE ON public.maclar FOR EACH ROW EXECUTE FUNCTION public.fn_mac_sonrasi_otomasyon();


--
-- TOC entry 4838 (class 2606 OID 32878)
-- Name: maclar maclar_beyaz_oyuncu_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.maclar
    ADD CONSTRAINT maclar_beyaz_oyuncu_id_fkey FOREIGN KEY (beyaz_oyuncu_id) REFERENCES public.kullanicilar(kullanici_id) ON DELETE RESTRICT;


--
-- TOC entry 4839 (class 2606 OID 32873)
-- Name: maclar maclar_masa_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.maclar
    ADD CONSTRAINT maclar_masa_id_fkey FOREIGN KEY (masa_id) REFERENCES public.masalar(masa_id) ON DELETE RESTRICT;


--
-- TOC entry 4840 (class 2606 OID 32888)
-- Name: maclar maclar_onaylayan_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.maclar
    ADD CONSTRAINT maclar_onaylayan_id_fkey FOREIGN KEY (onaylayan_id) REFERENCES public.kullanicilar(kullanici_id);


--
-- TOC entry 4841 (class 2606 OID 32883)
-- Name: maclar maclar_siyah_oyuncu_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.maclar
    ADD CONSTRAINT maclar_siyah_oyuncu_id_fkey FOREIGN KEY (siyah_oyuncu_id) REFERENCES public.kullanicilar(kullanici_id) ON DELETE RESTRICT;


--
-- TOC entry 4842 (class 2606 OID 32893)
-- Name: maclar maclar_sonraki_mac_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.maclar
    ADD CONSTRAINT maclar_sonraki_mac_id_fkey FOREIGN KEY (sonraki_mac_id) REFERENCES public.maclar(mac_id) ON DELETE SET NULL;


--
-- TOC entry 4843 (class 2606 OID 32868)
-- Name: maclar maclar_tur_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.maclar
    ADD CONSTRAINT maclar_tur_id_fkey FOREIGN KEY (tur_id) REFERENCES public.turlar(tur_id) ON DELETE CASCADE;


--
-- TOC entry 4834 (class 2606 OID 32813)
-- Name: masalar masalar_bolge_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.masalar
    ADD CONSTRAINT masalar_bolge_id_fkey FOREIGN KEY (bolge_id) REFERENCES public.salon_bolgeleri(bolge_id) ON DELETE RESTRICT;


--
-- TOC entry 4835 (class 2606 OID 32831)
-- Name: turlar turlar_turnuva_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.turlar
    ADD CONSTRAINT turlar_turnuva_id_fkey FOREIGN KEY (turnuva_id) REFERENCES public.turnuvalar(turnuva_id) ON DELETE CASCADE;


--
-- TOC entry 4836 (class 2606 OID 32846)
-- Name: turnuva_katilimcilari turnuva_katilimcilari_kullanici_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.turnuva_katilimcilari
    ADD CONSTRAINT turnuva_katilimcilari_kullanici_id_fkey FOREIGN KEY (kullanici_id) REFERENCES public.kullanicilar(kullanici_id) ON DELETE CASCADE;


--
-- TOC entry 4837 (class 2606 OID 32841)
-- Name: turnuva_katilimcilari turnuva_katilimcilari_turnuva_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.turnuva_katilimcilari
    ADD CONSTRAINT turnuva_katilimcilari_turnuva_id_fkey FOREIGN KEY (turnuva_id) REFERENCES public.turnuvalar(turnuva_id) ON DELETE CASCADE;


-- Completed on 2026-11-28 22:45:11

--
-- PostgreSQL database dump complete
--

\unrestrict tRAn47Nx3f5cKieZosgNSN2kulRmiDDuEtOSqiZilaX9weAlQUiA1Pya3PD4ytc

