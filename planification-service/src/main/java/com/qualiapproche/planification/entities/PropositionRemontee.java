package com.qualiapproche.planification.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.common.enumeration.NiveauPressenti;
import com.qualiapproche.common.enumeration.StatutRemontee;
import com.qualiapproche.common.enumeration.TypeRemontee;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@Entity
@SuperBuilder
@NoArgsConstructor
@Table(name = "proposition_remontee")
public class PropositionRemontee extends AuditEntity {

    @Column(name = "reference", nullable = false, length = 20)
    private String reference;

    @Column(name = "declaration_id", nullable = false, unique = true)
    private UUID declarationId;

    @Column(name = "non_conformite_id", nullable = false)
    private UUID nonConformiteId;

    @Column(name = "numero_nc", nullable = false, length = 100)
    private String numeroNc;

    @Enumerated(EnumType.STRING)
    @Column(name = "type_initial", nullable = false, length = 20)
    private TypeRemontee typeInitial;

    @Enumerated(EnumType.STRING)
    @Column(name = "type_retenu", nullable = false, length = 20)
    private TypeRemontee typeRetenu;

    @Column(name = "intitule", nullable = false)
    private String intitule;

    @Column(name = "evenement_redoute_ou_benefice", columnDefinition = "text")
    private String evenementRedouteOuBenefice;

    @Column(name = "cause", columnDefinition = "text")
    private String cause;

    @Column(name = "consequence_ou_gain", columnDefinition = "text")
    private String consequenceOuGain;

    @Enumerated(EnumType.STRING)
    @Column(name = "niveau_pressenti", length = 20)
    private NiveauPressenti niveauPressenti;

    @Column(name = "risque_existant_proche_id")
    private UUID risqueExistantProcheId;

    @Column(name = "risque_existant_proche_reference")
    private String risqueExistantProcheReference;

    @Column(name = "declare_par_id", nullable = false)
    private String declareParId;

    @Column(name = "declare_par_nom")
    private String declareParNom;

    @Column(name = "declaree_le")
    private Instant declareeLe;

    @Column(name = "recue_le", nullable = false)
    private Instant recueLe;

    @Column(name = "echeance_qualification_le", nullable = false)
    private Instant echeanceQualificationLe;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "statut", nullable = false, length = 20)
    private StatutRemontee statut = StatutRemontee.A_QUALIFIER;

    @Column(name = "qualifieur_id")
    private String qualifieurId;

    @Column(name = "qualifieur_nom")
    private String qualifieurNom;

    @Column(name = "qualifiee_le")
    private Instant qualifieeLe;

    @Column(name = "motif", columnDefinition = "text")
    private String motif;

    @Column(name = "element_id")
    private UUID elementId;

    @Column(name = "element_reference")
    private String elementReference;

    @Column(name = "alerte_hors_delai_le")
    private Instant alerteHorsDelaiLe;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    public boolean estHorsDelai(Instant a) {
        Instant jauge = qualifieeLe == null ? a : qualifieeLe;
        return jauge.isAfter(echeanceQualificationLe);
    }
}
