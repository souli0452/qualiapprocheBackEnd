package com.qualiapproche.planification.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.planification.enumeration.TypeCategorie;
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

import java.util.UUID;

/**
 * Une catégorie de risques et d'opportunités de la direction (UC-05, US-05) : la famille à
 * laquelle un élément appartient, quel que soit son processus. Deux niveaux : la catégorie et ses
 * sous-catégories. Une catégorie utilisée ne se supprime pas : elle se retire, et les fiches qui la
 * portent la gardent.
 */
@Getter
@Setter
@Entity
@SuperBuilder
@NoArgsConstructor
@Table(name = "categorie_ro")
public class Categorie extends AuditEntity {

    @Column(name = "libelle", nullable = false, length = 100)
    private String libelle;

    @Column(name = "description", length = 500)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 15)
    private TypeCategorie type;

    /** La catégorie dont celle-ci est une sous-catégorie ; nulle au premier niveau. */
    @Column(name = "parent_id")
    private UUID parentId;

    @Column(name = "ordre", nullable = false)
    private int ordre;

    @Builder.Default
    @Column(name = "active", nullable = false)
    private boolean active = true;

    @Version
    @Column(name = "version", nullable = false)
    private long version;
}
