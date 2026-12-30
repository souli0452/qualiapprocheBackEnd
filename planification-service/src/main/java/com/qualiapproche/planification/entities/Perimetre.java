package com.qualiapproche.planification.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.planification.enumeration.StatutPerimetre;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/**
 * Le périmètre d'une analyse de risques (ISO 31000 §6.3.2) : ce qu'elle couvre, à quel niveau,
 * pour quelle période et sous la responsabilité de qui. Les risques s'y rattachent au lieu de
 * porter un périmètre en texte libre.
 */
@Getter
@Setter
@Entity
@SuperBuilder
@NoArgsConstructor
@Table(name = "perimetre_analyse")
public class Perimetre extends AuditEntity {

    @Column(name = "libelle", nullable = false)
    private String libelle;

    /** Attribuée par le système à la création, elle ne change jamais (PA-03). */
    @Column(name = "reference", nullable = false, length = 20)
    private String reference;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "statut", nullable = false, length = 20)
    private StatutPerimetre statut = StatutPerimetre.EN_PREPARATION;

    /** Le niveau du périmètre : une sous-catégorie de risques (catégorie de second niveau). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "niveau_id")
    private Categorie niveau;

    /** Le responsable du périmètre : un utilisateur du processus, identifiant Keycloak. */
    @Column(name = "responsable_id")
    private String responsableId;

    @Column(name = "responsable_nom")
    private String responsableNom;

    @Column(name = "inclusions", columnDefinition = "text")
    private String inclusions;

    @Column(name = "exclusions", columnDefinition = "text")
    private String exclusions;

    @Column(name = "periode", length = 100)
    private String periode;

    @Version
    private long version;
}
