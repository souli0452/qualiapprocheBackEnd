package com.qualiapproche.evaluation.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.evaluation.enumeration.StatutProgramme;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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

/**
 * Le programme annuel d'audit d'une direction : les audits d'une année, approuvés ensemble.
 *
 * <p>Un audit se validait seul, sans que personne n'approuve le programme (rapport d'observations,
 * point 2). Qui approuve n'est pas dit ici : c'est le circuit PROGRAMME_AUDIT du moteur.</p>
 */
@Getter
@Setter
@Entity
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "programme_audit")
public class ProgrammeAudit extends AuditEntity {

    @Version
    @Column(name = "verrou_version", nullable = false)
    private long verrouVersion;

    @Column(name = "reference", nullable = false, length = 60)
    private String reference;

    @Column(name = "annee", nullable = false)
    private int annee;

    @Column(name = "intitule", nullable = false)
    private String intitule;

    @Column(name = "objectifs", columnDefinition = "TEXT")
    private String objectifs;

    /** Avance à chaque modification approuvée : la version 1 est la première approuvée. */
    @Builder.Default
    @Column(name = "version", nullable = false)
    private int version = 1;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "statut", nullable = false, length = 20)
    private StatutProgramme statut = StatutProgramme.BROUILLON;

    /** Ce que l'approbateur a écrit en décidant : à un renvoi, les audits à revoir. */
    @Column(name = "observation", columnDefinition = "TEXT")
    private String observation;

    @Column(name = "soumis_le")
    private LocalDateTime soumisLe;

    @Column(name = "approuve_le")
    private LocalDateTime approuveLe;

    @Column(name = "approuve_par")
    private String approuvePar;

    public void exigerModifiable() {
        if (!statut.estModifiable()) {
            throw new BusinessException("Le programme " + reference + (statut == StatutProgramme.APPROUVE
                    ? " est approuvé : il se change par une demande de modification."
                    : " attend son approbation : il ne se modifie pas d'ici là."), HttpStatus.CONFLICT);
        }
    }

    public void soumettre() {
        exigerModifiable();
        statut = StatutProgramme.EN_APPROBATION;
        observation = null;
        soumisLe = LocalDateTime.now();
    }

    public void approuver(String par, String commentaire) {
        statut = StatutProgramme.APPROUVE;
        observation = commentaire;
        approuvePar = par;
        approuveLe = LocalDateTime.now();
    }

    public void renvoyer(String commentaire) {
        statut = StatutProgramme.A_REPRENDRE;
        observation = commentaire;
    }
}
