package com.qualiapproche.contexte.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.util.UUID;

/** Un processus ou une entité rattachés à un enjeu : l'identifiant et le libellé recopié (RG-ENJ-071). */
@Embeddable
public record StructureConcernee(@Column(name = "structure_id", nullable = false) UUID structureId,
                                 @Column(name = "code") String code,
                                 @Column(name = "libelle") String libelle) {
}
