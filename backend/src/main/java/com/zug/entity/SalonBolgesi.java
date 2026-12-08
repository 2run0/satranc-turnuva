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
@Table(name = "salon_bolgeleri")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SalonBolgesi {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "bolge_id")
    private Integer bolgeId;

    @Column(name = "bolge_adi", nullable = false, unique = true, length = 50)
    private String bolgeAdi;

    @Column(name = "aciklama", length = 200)
    private String aciklama;
}
