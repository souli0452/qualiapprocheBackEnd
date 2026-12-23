package com.qualiapproche.workflow.model;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.Map;

/** La dernière description qu'un module a donnée de son dossier ; voir {@code DescriptionDuDossier}. */
@Entity
@Table(name = "workflow_description_dossier")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class DescriptionDeDossier {

    @Id
    @Column(name = "resource_id")
    private String resourceId;

    @Convert(converter = ValeursEnJson.class)
    @Column(name = "valeurs", nullable = false, columnDefinition = "TEXT")
    private Map<String, String> valeurs;

    @Column(name = "decrite_le")
    private Instant decriteLe;
}
