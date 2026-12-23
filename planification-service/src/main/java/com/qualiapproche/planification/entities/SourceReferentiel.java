package com.qualiapproche.planification.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.planification.enumeration.TypeReferentiel;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "source_referentiel_contexte")
public class SourceReferentiel extends AuditEntity {

    @Enumerated(EnumType.STRING)
    @Column(name = "type_referentiel", nullable = false, length = 30)
    private TypeReferentiel typeReferentiel;

    @Column(name = "source", nullable = false)
    private String source;
}
