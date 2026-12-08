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
@Table(name = "kullanicilar")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Kullanici {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "kullanici_id")
    private Integer kullaniciId;

    @Column(name = "kullanici_adi", nullable = false, unique = true, length = 30)
    private String kullaniciAdi;

    @Column(name = "sifre_hash", nullable = false, length = 255)
    private String sifreHash;

    @Column(name = "ad_soyad", nullable = false, length = 80)
    private String adSoyad;

    @Column(name = "rol", nullable = false, length = 10)
    private String rol;

    @Builder.Default
    @Column(name = "elo_puani", nullable = false)
    private Integer eloPuani = 1200;
}
