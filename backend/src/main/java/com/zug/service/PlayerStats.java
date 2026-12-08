package com.zug.service;

import com.zug.entity.Kullanici;

import java.util.List;
import java.util.Set;

public record PlayerStats(
        Kullanici kullanici,
        int baslangicElo,
        boolean aktif,
        int oynananMac,
        int galibiyet,
        int beraberlik,
        int maglubiyet,
        int baySayisi,
        int beyazSayisi,
        int siyahSayisi,
        double puan,
        double buchholz,
        List<Character> colorHistory,
        Set<Integer> playedOpponents
) {
    public Integer kullaniciId() {
        return kullanici.getKullaniciId();
    }

    public boolean hasReceivedBye() {
        return baySayisi > 0;
    }

    public boolean hasPlayedAgainst(PlayerStats other) {
        return playedOpponents.contains(other.kullaniciId());
    }

    public int colorBalance() {
        return beyazSayisi - siyahSayisi;
    }

    public Character forcedColor() {
        int size = colorHistory.size();
        if (size >= 2) {
            char last = colorHistory.get(size - 1);
            char prev = colorHistory.get(size - 2);
            if (last == 'W' && prev == 'W') {
                return 'B';
            }
            if (last == 'B' && prev == 'B') {
                return 'W';
            }
        }
        return null;
    }

    public Character lastColor() {
        return colorHistory.isEmpty() ? null : colorHistory.get(colorHistory.size() - 1);
    }
}
