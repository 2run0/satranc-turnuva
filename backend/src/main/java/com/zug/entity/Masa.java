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
        name = "masalar",
        uniqueConstraints = @UniqueConstraint(
                name = "masalar_bolge_id_masa_no_key",
                columnNames = {"bolge_id", "masa_no"}
        )
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Masa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "masa_id")
    private Integer masaId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bolge_id", nullable = false)
    private SalonBolgesi bolge;

    @Column(name = "masa_no", nullable = false)
    private Integer masaNo;

    @Builder.Default
    @Column(name = "durum", nullable = false, length = 10)
    private String durum = "MUSAIT";
}
