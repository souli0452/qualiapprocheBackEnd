package com.qualiapproche.contexte.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.contexte.enumeration.TypeApplicable;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** Une catégorie d'enjeux, ou une sous-catégorie quand elle a un parent. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "enj_categorie")
public class Categorie extends AuditEntity {

    @Column(name = "code", nullable = false, length = 20)
    private String code;

    @Column(name = "libelle", nullable = false, length = 100)
    private String libelle;

    @Enumerated(EnumType.STRING)
    @Column(name = "type_applicable", nullable = false, length = 10)
    private TypeApplicable typeApplicable;

    @Column(name = "parent_id")
    private UUID parentId;

    /** Retirée, elle reste sur les fiches qui la portent mais ne se choisit plus. */
    @Column(name = "actif", nullable = false)
    private boolean actif = true;

    @Column(name = "ordre", nullable = false)
    private int ordre;
}
