package com.qualiapproche.planification.service;

import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.common.messagerie.RisqueLieModifie;
import com.qualiapproche.planification.entities.EnjeuRef;
import com.qualiapproche.planification.entities.LienContexte;
import com.qualiapproche.planification.entities.Opportunite;
import com.qualiapproche.planification.entities.Risque;
import com.qualiapproche.planification.enumeration.TypeElementRO;
import com.qualiapproche.planification.messagerie.MessageSortant;
import com.qualiapproche.planification.repository.EnjeuRefRepository;
import com.qualiapproche.planification.repository.LienContexteRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Dit au module des enjeux ce qui arrive aux risques et opportunités qu'il a fait naître. */
@Slf4j
@Component
@RequiredArgsConstructor
public class AnnonceAuxEnjeux {

    private final LienContexteRepository liens;
    private final EnjeuRefRepository enjeux;
    private final BoiteDEnvoi<MessageSortant> boiteDEnvoi;

    public void risque(Risque risque, RisqueLieModifie.Evenement evenement) {
        annoncer(TypeElementRO.RISQUE, risque.getId(), risque.getDirectionId(), risque.getReference(), risque.getIntitule(), evenement);
    }

    public void opportunite(Opportunite opportunite, RisqueLieModifie.Evenement evenement) {
        annoncer(TypeElementRO.OPPORTUNITE, opportunite.getId(), opportunite.getDirectionId(), opportunite.getReference(),
                opportunite.getIntitule(), evenement);
    }

    /** L'élément vient d'être lié à cet enjeu : lui seul est concerné. */
    void lien(UUID directionId, EnjeuRef enjeu, String reference, String intitule) {
        identifiant(enjeu).ifPresent(id -> deposer(directionId, List.of(id), reference, intitule, RisqueLieModifie.Evenement.LIE));
    }

    private void annoncer(TypeElementRO type, UUID id, UUID directionId, String reference, String intitule,
                          RisqueLieModifie.Evenement evenement) {
        List<UUID> refs = liens.findAllByDirectionIdAndElementTypeAndElementIdAndObsoleteFalse(directionId, type, id).stream()
                .map(LienContexte::getEnjeuId).filter(Objects::nonNull).toList();
        List<UUID> concernes = refs.isEmpty() ? List.of()
                : enjeux.findAllById(refs).stream().map(AnnonceAuxEnjeux::identifiant).flatMap(Optional::stream).toList();
        if (!concernes.isEmpty()) {
            deposer(directionId, concernes, reference, intitule, evenement);
        }
    }

    private void deposer(UUID directionId, List<UUID> enjeuIds, String reference, String intitule, RisqueLieModifie.Evenement evenement) {
        boiteDEnvoi.deposer(AdressesMessagerie.RISQUES_LIES, AdressesMessagerie.TYPE_RISQUE_LIE_MODIFIE,
                RisqueLieModifie.builder().directionId(directionId).enjeuIds(enjeuIds).reference(reference).intitule(intitule)
                        .evenement(evenement).build());
    }

    /** L'identifiant au module des enjeux ; une référence illisible est ignorée. */
    static Optional<UUID> identifiant(EnjeuRef enjeu) {
        try {
            return Optional.of(UUID.fromString(enjeu.getIdExterne()));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
