package com.qualiapproche.contexte.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.contexte.enumeration.MethodeAnalyse;
import com.qualiapproche.contexte.enumeration.StatutAnalyse;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

/** Une analyse de contexte, SWOT ou PESTEL. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "enj_analyse")
public class Analyse extends AuditEntity {

    @Column(name = "reference", nullable = false, length = 20)
    private String reference;

    @Enumerated(EnumType.STRING)
    @Column(name = "methode", nullable = false, length = 10)
    private MethodeAnalyse methode;

    @Column(name = "titre", nullable = false, length = 200)
    private String titre;

    @Column(name = "perimetre", columnDefinition = "text")
    private String perimetre;

    @Column(name = "date_analyse", nullable = false)
    private LocalDate dateAnalyse;

    @Column(name = "participants", columnDefinition = "text")
    private String participants;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", nullable = false, length = 10)
    private StatutAnalyse statut;

    @Version
    @Column(name = "version", nullable = false)
    private long version;
}
