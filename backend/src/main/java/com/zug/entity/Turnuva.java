package com.zug.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "turnuvalar")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Turnuva {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "turnuva_id")
    private Integer turnuvaId;

    @Column(name = "turnuva_adi", nullable = false, length = 100)
    private String turnuvaAdi;

    @Column(name = "turnuva_tipi", nullable = false, length = 10)
    private String turnuvaTipi;

    @Column(name = "toplam_tur_sayisi", nullable = false)
    private Integer toplamTurSayisi;

    @Builder.Default
    @Column(name = "durum", nullable = false, length = 15)
    private String durum = "HAZIRLIK";
}
