package com.qualiapproche.planification.pilotage.objectif;

import com.qualiapproche.common.base.AuditEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Un objectif d'un processus pour un exercice, mesuré par ses indicateurs. */
@Getter
@Setter
@Entity
@SuperBuilder
@NoArgsConstructor
@Table(name = "objectif")
public class Objectif extends AuditEntity {

    /** OBJ-&lt;sigle du processus&gt;-nn, attribué à la création. */
    @Column(name = "code", nullable = false, length = 30)
    private String code;

    @Column(name = "intitule", nullable = false)
    private String intitule;

    @Column(name = "description", columnDefinition = "text")
    private String description;

    /** Le processus porteur : une structure du référentiel. */
    @Column(name = "structure_id", nullable = false)
    private UUID structureId;

    @Column(name = "exercice_id", nullable = false)
    private UUID exerciceId;

    @Column(name = "type_objectif_id", nullable = false)
    private UUID typeObjectifId;

    /** L'objectif qu'il décline, s'il en décline un (stratégique → opérationnel). */
    @Column(name = "objectif_parent_id")
    private UUID objectifParentId;

    /** Utilisateur Keycloak. */
    @Column(name = "responsable_id", nullable = false)
    private String responsableId;

    @Column(name = "date_debut", nullable = false)
    private LocalDate dateDebut;

    @Column(name = "date_fin", nullable = false)
    private LocalDate dateFin;

    @Builder.Default
    @Column(name = "actif", nullable = false)
    private boolean actif = true;

    /** Deux modifications simultanées de l'objectif ne s'écrasent pas l'une l'autre : la seconde est refusée. */
    @Version
    @Column(name = "version", nullable = false)
    private long version;

    /** Ce que le journal compare d'une version à l'autre. */
    public Map<String, Object> releve() {
        Map<String, Object> releve = new LinkedHashMap<>();
        releve.put("intitule", intitule);
        releve.put("description", description);
        releve.put("typeObjectifId", typeObjectifId);
        releve.put("objectifParentId", objectifParentId);
        releve.put("responsableId", responsableId);
        releve.put("dateDebut", dateDebut);
        releve.put("dateFin", dateFin);
        return releve;
    }
}
