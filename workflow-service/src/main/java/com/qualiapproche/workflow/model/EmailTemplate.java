package com.qualiapproche.workflow.model;

import com.qualiapproche.common.base.AuditEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.experimental.SuperBuilder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "workflow_email_template")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class EmailTemplate extends AuditEntity {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(name = "code", nullable = false, unique = true, length = 100)
    private String code;

    @Column(name = "subject", nullable = false, length = 255)
    private String subject;

    /** Corps HTML : ne sert que si le modèle n'a pas de {@link #contenu} (mode avancé). */
    @Column(name = "body", columnDefinition = "TEXT")
    private String body;

    /** Contenu mis en page dans le gabarit maître ; prioritaire sur le corps HTML. */
    @Column(name = "contenu", columnDefinition = "TEXT")
    @Convert(converter = ContenuDeCourrielEnJson.class)
    private com.qualiapproche.common.messagerie.courriel.ContenuDeCourriel contenu;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

}
