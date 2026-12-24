package com.qualiapproche.contexte.entities;

import com.qualiapproche.contexte.enumeration.CibleClimat;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import java.util.UUID;

/** Un élément cité par la déclaration : l'identifiant et le libellé recopié. */
@Embeddable
public record LienClimat(@Enumerated(EnumType.STRING) @Column(name = "type_cible", nullable = false, length = 15) CibleClimat type,
                         @Column(name = "cible_id", nullable = false) UUID cibleId,
                         @Column(name = "libelle", length = 500) String libelle) {
}
