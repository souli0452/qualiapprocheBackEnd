package com.qualiapproche.evaluation.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.evaluation.enumeration.StatutRapportGlobal;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.springframework.http.HttpStatus;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Le rapport d'un ou de plusieurs audits, porté par un seul circuit de validation (rapport
 * d'observations, points 11 et 12).
 *
 * <p>Chaque audit y garde ses constats, ses recommandations et ses conclusions ; le rapport ajoute
 * la synthèse commune. Vérifier et approuver se décide au moteur, circuit RAPPORT_AUDIT : la règle
 * est connue avant le premier audit, et non plus composée à la fin.</p>
 */
@Getter
@Setter
@Entity
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "rapport_global")
public class RapportGlobal extends AuditEntity {

    @Version
    @Column(name = "verrou_version", nullable = false)
    private long verrouVersion;

    @Column(name = "reference", nullable = false, length = 60)
    private String reference;

    @Column(name = "intitule", nullable = false)
    private String intitule;

    /** La synthèse commune à tous les audits couverts. */
    @Column(name = "synthese", columnDefinition = "TEXT")
    private String synthese;

    @Column(name = "recommandations", columnDefinition = "TEXT")
    private String recommandations;

    @Column(name = "conclusions", columnDefinition = "TEXT")
    private String conclusions;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "statut", nullable = false, length = 20)
    private StatutRapportGlobal statut = StatutRapportGlobal.ELABORATION;

    /** L'étape du circuit où il attend, telle que le moteur la nomme. */
    @Column(name = "etape")
    private String etape;

    @Column(name = "motif_renvoi", columnDefinition = "TEXT")
    private String motifRenvoi;

    @Column(name = "soumis_le")
    private LocalDateTime soumisLe;

    @Column(name = "diffuse_le")
    private LocalDateTime diffuseLe;

    @Builder.Default
    @ElementCollection
    @OrderColumn(name = "ordre")
    @CollectionTable(name = "visa_rapport_global", joinColumns = @JoinColumn(name = "rapport_id"))
    private List<VisaDuRapport> visas = new ArrayList<>();

    public void exigerModifiable() {
        if (!statut.estModifiable()) {
            throw new BusinessException("Le rapport " + reference + (statut == StatutRapportGlobal.DIFFUSE
                    ? " est diffusé : il ne se modifie plus."
                    : " est en validation : il ne se modifie pas d'ici là."), HttpStatus.CONFLICT);
        }
    }

    /** Part en validation. Un nouveau tour efface les visas du précédent, donnés sur un autre contenu. */
    public void soumettre(String premiereEtape, String auteurId, String auteurNom) {
        exigerModifiable();
        statut = StatutRapportGlobal.EN_VALIDATION;
        etape = premiereEtape;
        motifRenvoi = null;
        soumisLe = LocalDateTime.now();
        visas.clear();
        viser("Élaboration", true, auteurId, auteurNom, null);
    }

    /** L'étape courante est franchie, ou le rapport renvoyé : la décision s'ajoute aux visas. */
    public void viser(String surEtape, boolean favorable, String auteurId, String auteurNom, String commentaire) {
        visas.add(VisaDuRapport.builder().etape(surEtape == null ? "Validation" : surEtape).favorable(favorable)
                .auteurId(auteurId).auteurNom(auteurNom).commentaire(commentaire).viseLe(LocalDateTime.now()).build());
    }

    public void diffuser() {
        statut = StatutRapportGlobal.DIFFUSE;
        etape = null;
        diffuseLe = LocalDateTime.now();
    }

    public void renvoyer(String motif) {
        statut = StatutRapportGlobal.A_REPRENDRE;
        etape = null;
        motifRenvoi = motif;
    }
}
