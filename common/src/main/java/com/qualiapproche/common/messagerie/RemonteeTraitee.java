package com.qualiapproche.common.messagerie;

import com.qualiapproche.common.enumeration.DecisionRemontee;
import com.qualiapproche.common.enumeration.TypeRemontee;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RemonteeTraitee {
    private UUID declarationId;
    private UUID nonConformiteId;
    private DecisionRemontee decision;
    private UUID elementId;
    private String reference;
    private TypeRemontee typeRetenu;
    private String motif;
    private Instant traiteeLe;
}
