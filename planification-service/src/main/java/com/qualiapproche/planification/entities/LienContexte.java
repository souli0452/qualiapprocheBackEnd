package com.qualiapproche.planification.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.planification.enumeration.NatureLienContexte;
import com.qualiapproche.planification.enumeration.TypeElementRO;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "lien_contexte")
public class LienContexte extends AuditEntity {

    @Column(name = "enjeu_id")
    private UUID enjeuId;

    @Column(name = "partie_interessee_id")
    private UUID partieInteresseeId;

    @Column(name = "exigence_pi_id")
    private UUID exigencePiId;

    @Enumerated(EnumType.STRING)
    @Column(name = "element_type", nullable = false, length = 20)
    private TypeElementRO elementType;

    @Column(name = "element_id", nullable = false)
    private UUID elementId;

    @Enumerated(EnumType.STRING)
    @Column(name = "nature", nullable = false, length = 30)
    private NatureLienContexte nature;

    @Column(name = "justification", nullable = false, columnDefinition = "text")
    private String justification;

    @Column(name = "obsolete", nullable = false)
    private boolean obsolete;

    @Column(name = "motif_obsolescence", columnDefinition = "text")
    private String motifObsolescence;

    @PrePersist
    @PreUpdate
    public void valider() {
        int references = (enjeuId == null ? 0 : 1) + (partieInteresseeId == null ? 0 : 1)
                + (exigencePiId == null ? 0 : 1);
        if (references != 1) {
            throw new IllegalStateException("Un lien de contexte référence exactement un élément de contexte.");
        }
        if (elementType == null || elementId == null || nature == null) {
            throw new IllegalStateException("L'élément Risques et la nature du lien sont obligatoires.");
        }
    }
}
