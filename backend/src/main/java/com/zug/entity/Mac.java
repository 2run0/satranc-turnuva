package com.zug.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "maclar",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_tur_masa",
                columnNames = {"tur_id", "masa_id"}
        )
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Mac {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "mac_id")
    private Integer macId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tur_id", nullable = false)
    private Tur tur;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "masa_id")
    private Masa masa;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "beyaz_oyuncu_id")
    private Kullanici beyazOyuncu;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "siyah_oyuncu_id")
    private Kullanici siyahOyuncu;

    @Column(name = "sonuc", length = 10)
    private String sonuc;

    @Builder.Default
    @Column(name = "onay_durumu", nullable = false, length = 12)
    private String onayDurumu = "BEKLEMEDE";

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "onaylayan_id")
    private Kullanici onaylayan;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sonraki_mac_id")
    private Mac sonrakiMac;

    @Column(name = "sonraki_mac_rengi", length = 6)
    private String sonrakiMacRengi;
}
