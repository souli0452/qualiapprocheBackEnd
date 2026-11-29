package com.qualiapproche.planification.pilotage.maitrise;

import com.qualiapproche.common.base.AuditEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Le lien entre un écart d'indicateur et la NC qu'il a fait déclarer (UC-17). L'analyse des causes et
 * le plan d'action restent dans le module Non-conformités.
 */
@Getter
@Setter
@Entity
@SuperBuilder
@NoArgsConstructor
@Table(name = "declenchement_nc")
public class DeclenchementNC extends AuditEntity {

    @Column(name = "indicateur_id", nullable = false)
    private UUID indicateurId;

    /** La période en écart au moment de la déclaration : une seule déclaration par période. */
    @Column(name = "periode_mesure_id", nullable = false)
    private UUID periodeMesureId;

    @Column(name = "structure_id", nullable = false)
    private UUID structureId;

    /** L'alerte AL-01 d'où part la déclaration, s'il y en a une. */
    @Column(name = "alerte_pilotage_id")
    private UUID alertePilotageId;

    @Column(name = "non_conformite_id", nullable = false)
    private UUID nonConformiteId;

    @Column(name = "numero_nc", length = 60)
    private String numeroNc;

    @Column(name = "declenche_par_id", nullable = false)
    private String declencheParId;

    @Column(name = "declenche_par_nom")
    private String declencheParNom;

    @Column(name = "date_declenchement", nullable = false)
    private LocalDateTime dateDeclenchement;
}
