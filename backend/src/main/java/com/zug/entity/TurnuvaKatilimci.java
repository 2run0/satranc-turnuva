package com.zug.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "turnuva_katilimcilari")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TurnuvaKatilimci {

    @EmbeddedId
    private TurnuvaKatilimciId id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("turnuvaId")
    @JoinColumn(name = "turnuva_id", nullable = false)
    private Turnuva turnuva;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("kullaniciId")
    @JoinColumn(name = "kullanici_id", nullable = false)
    private Kullanici kullanici;

    @Builder.Default
    @Column(name = "aktif", nullable = false)
    private Boolean aktif = true;

    @Column(name = "baslangic_elo")
    private Integer baslangicElo;
}
