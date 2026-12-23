package com.qualiapproche.planification.service;

import com.qualiapproche.common.config.PermissionChecker;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;
import org.springframework.stereotype.Component;

/** Ce dont les deux services d'actions se servent de la même façon. */
@Getter
@Accessors(fluent = true)
@Component
@RequiredArgsConstructor
public class OutilsDesActions {

    private final EngagementDesActions engagement;
    private final CircuitDesActions circuit;
    private final PiecesDesActions pieces;
    private final PersonnesDeLaDirection personnes;
    private final ProcessusService processus;
    private final PermissionChecker perm;
    private final Journal journal;
}
