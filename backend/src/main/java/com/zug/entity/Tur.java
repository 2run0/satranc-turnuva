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

import java.time.LocalDateTime;

@Entity
@Table(
        name = "turlar",
        uniqueConstraints = @UniqueConstraint(
                name = "turlar_turnuva_id_tur_no_key",
                columnNames = {"turnuva_id", "tur_no"}
        )
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Tur {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "tur_id")
    private Integer turId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "turnuva_id", nullable = false)
    private Turnuva turnuva;

    @Column(name = "tur_no", nullable = false)
    private Integer turNo;

    @Column(name = "baslangic_tar")
    private LocalDateTime baslangicTar;

    @Builder.Default
    @Column(name = "durum", nullable = false, length = 15)
    private String durum = "BEKLEMEDE";
}
