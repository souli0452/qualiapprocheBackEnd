package com.qualiapproche.common.plan;

import com.qualiapproche.common.base.AuditEntity;
import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Ce que toute action planifiée a en commun, quel que soit le dossier qui la motive : qui en répond,
 * pour quand, et à quoi l'on reconnaîtra qu'elle a porté.
 *
 * <p>Chaque module en dérive son entité et garde sa propre table, dans sa propre base : aucune action
 * ne dépend d'un autre service. Ce qui est propre à un dossier reste dans la classe du module. Un
 * champ ajouté ici exige une migration dans chaque service qui en hérite.</p>
 */
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@MappedSuperclass
public abstract class AbstractPlanAction extends AuditEntity {

    @Column(name = "numero", length = 20)
    private String numero;

    @Column(name = "responsable_id")
    private UUID responsableId;

    @Column(name = "responsable_nom")
    private String responsableNom;

    @Column(name = "date_echeance")
    private LocalDate dateEcheance;

    /** Le jour où son responsable l'a déclarée réalisée ; {@code null} s'il faut la reprendre. */
    @Column(name = "date_realisation")
    private LocalDate dateRealisation;

    @Column(name = "critere_efficacite", columnDefinition = "text")
    private String critereEfficacite;

    /** Ce qui a été observé, confronté au critère. */
    @Column(name = "constat_efficacite", columnDefinition = "text")
    private String constatEfficacite;

    /** Le circuit ouvert pour cette action ; {@code null} tant qu'elle n'est qu'une proposition. */
    @Column(name = "workflow_id")
    private UUID workflowId;

    @Version
    @Column(name = "verrou_version", nullable = false)
    private long verrouVersion;

    /** L'échéance est passée et la réalisation n'est pas déclarée. */
    public boolean enRetard(LocalDate jour) {
        return dateEcheance != null && dateRealisation == null && dateEcheance.isBefore(jour);
    }

    public boolean engagee() {
        return workflowId != null;
    }

    public boolean estConfieeA(String utilisateurId) {
        return responsableId != null && utilisateurId != null && responsableId.toString().equalsIgnoreCase(utilisateurId);
    }
}
