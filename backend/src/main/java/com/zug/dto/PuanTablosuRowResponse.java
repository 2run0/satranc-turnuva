package com.zug.dto;

public record PuanTablosuRowResponse(
        int sira,
        Integer kullaniciId,
        String kullaniciAdi,
        String adSoyad,
        Integer baslangicElo,
        Integer guncelElo,
        boolean aktif,
        int oynananMac,
        int galibiyet,
        int beraberlik,
        int maglubiyet,
        int baySayisi,
        int beyazSayisi,
        int siyahSayisi,
        double puan,
        double buchholz
) {
}
