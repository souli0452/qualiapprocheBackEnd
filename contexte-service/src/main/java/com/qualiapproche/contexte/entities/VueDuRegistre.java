package com.qualiapproche.contexte.entities;

import com.qualiapproche.common.base.AuditEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Les filtres du registre qu'une personne garde sous un nom. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "enj_vue")
public class VueDuRegistre extends AuditEntity {

    @Column(name = "utilisateur_id", nullable = false, updatable = false)
    private String utilisateurId;

    @Column(name = "nom", nullable = false, length = 80)
    private String nom;

    /** {@code FiltreEnjeux} en JSON. */
    @Column(name = "filtres", nullable = false, columnDefinition = "text")
    private String filtres;
}
