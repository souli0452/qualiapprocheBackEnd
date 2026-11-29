package com.qualiapproche.common.parametrage;

import com.qualiapproche.common.base.AuditEntity;
import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/**
 * Une valeur de liste de choix, propre à une direction : un code, un libellé, un rang.
 *
 * <p>Le {@code code} est ce que lit le programme ; le {@code libelle}, ce que lit l'utilisateur.
 * Une valeur {@code systeme} est livrée avec le module et des calculs en dépendent : son code ne
 * change pas et elle ne se retire pas, mais son libellé reste à la main de l'organisation.</p>
 *
 * <p>Les colonnes attendues dans la table : {@code code}, {@code libelle}, {@code description},
 * {@code ordre}, {@code actif}, {@code systeme}, plus celles d'{@link AuditEntity}.</p>
 */
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@MappedSuperclass
public abstract class ParametreBase extends AuditEntity implements Retirable {

    @Column(name = "code", nullable = false, length = 30)
    private String code;

    @Column(name = "libelle", nullable = false, length = 150)
    private String libelle;

    @Column(name = "description", columnDefinition = "text")
    private String description;

    @Column(name = "ordre", nullable = false)
    private int ordre;

    @Builder.Default
    @Column(name = "actif", nullable = false)
    private boolean actif = true;

    @Column(name = "systeme", nullable = false)
    private boolean systeme;
}
