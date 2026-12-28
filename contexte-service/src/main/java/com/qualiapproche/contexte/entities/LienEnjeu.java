package com.qualiapproche.contexte.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.contexte.enumeration.NatureLienEnjeu;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.util.UUID;

/** Le lien d'une partie intéressée vers un enjeu ; le libellé est celui du jour où le lien a été posé. */
@Entity
@Table(name = "pip_lien_enjeu",
        uniqueConstraints = @UniqueConstraint(columnNames = {"direction_id", "partie_interessee_id", "enjeu_id"}),
        indexes = {
                @Index(name = "idx_lien_enjeu_pi", columnList = "direction_id,partie_interessee_id"),
                @Index(name = "idx_lien_enjeu_enjeu", columnList = "direction_id,enjeu_id")
        })
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class LienEnjeu extends AuditEntity {

    @Column(name = "partie_interessee_id", nullable = false)
    private UUID partieInteresseeId;

    @Column(name = "enjeu_id", nullable = false)
    private UUID enjeuId;

    @Column(name = "enjeu_libelle", length = 200)
    private String enjeuLibelle;

    @Column(name = "enjeu_categorie", length = 100)
    private String enjeuCategorie;

    @Enumerated(EnumType.STRING)
    @Column(name = "nature", length = 50, nullable = false)
    private NatureLienEnjeu nature;

    @Column(name = "impact", columnDefinition = "TEXT")
    private String impact;

    @Column(name = "actif", nullable = false)
    private boolean actif = true;
}
