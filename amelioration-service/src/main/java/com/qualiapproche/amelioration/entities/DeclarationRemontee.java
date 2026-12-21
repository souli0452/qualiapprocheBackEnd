package com.qualiapproche.amelioration.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.common.enumeration.DecisionRemontee;
import com.qualiapproche.common.enumeration.NiveauPressenti;
import com.qualiapproche.common.enumeration.StatutRemontee;
import com.qualiapproche.common.enumeration.TypeRemontee;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@Entity
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "declaration_remontee")
public class DeclarationRemontee extends AuditEntity {
    @Column(name = "non_conformite_id", nullable = false)
    private UUID nonConformiteId;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private TypeRemontee type;

    private String intitule;

    @Column(name = "evenement_redoute_ou_benefice", columnDefinition = "TEXT")
    private String evenementRedouteOuBenefice;

    @Column(columnDefinition = "TEXT")
    private String cause;

    @Column(name = "consequence_ou_gain", columnDefinition = "TEXT")
    private String consequenceOuGain;

    @Enumerated(EnumType.STRING)
    @Column(name = "niveau_pressenti", length = 20)
    private NiveauPressenti niveauPressenti;

    @Column(name = "risque_existant_proche_id")
    private UUID risqueExistantProcheId;

    @Column(name = "risque_existant_proche_reference")
    private String risqueExistantProcheReference;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutRemontee statut;

    @Column(name = "declare_par_id")
    private String declareParId;

    @Column(name = "declare_par_nom")
    private String declareParNom;

    @Column(name = "declaree_le")
    private LocalDateTime declareeLe;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision_retour", length = 20)
    private DecisionRemontee decisionRetour;

    @Column(name = "element_id")
    private UUID elementId;

    @Column(name = "reference_retour")
    private String referenceRetour;

    @Enumerated(EnumType.STRING)
    @Column(name = "type_retenu", length = 20)
    private TypeRemontee typeRetenu;

    @Column(name = "motif_retour", columnDefinition = "TEXT")
    private String motifRetour;

    @Column(name = "traitee_le")
    private LocalDateTime traiteeLe;
}
