package com.qualiapproche.contexte.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.contexte.dto.EnjeuDto;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.StructureConcernee;
import com.qualiapproche.contexte.enumeration.ActionJournal;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.repository.ActionEnjeuRepository;
import com.qualiapproche.contexte.repository.EnjeuRepository;
import com.qualiapproche.contexte.repository.FacteurRepository;
import com.qualiapproche.contexte.utils.Saisie;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Réunit deux enjeux qui disent la même chose (RG-ENJ-061). */
@Service
@RequiredArgsConstructor
public class FusionService {

    private final EnjeuRepository depot;
    private final EnjeuService registre;
    private final FacteurRepository facteurs;
    private final ActionEnjeuRepository actions;
    private final AccesAuxEnjeux acces;
    private final CircuitDesEnjeux circuit;
    private final LiensAvecLesRisques liens;
    private final ActionsContributivesService contributives;
    private final Journal journal;

    /**
     * L'enjeu absorbé est archivé et garde son histoire ; ses facteurs d'analyse, processus, entités,
     * rattachements et liens vers les risques passent à celui qui demeure.
     */
    @Transactional
    public EnjeuDto fusionner(UUID absorbeId, UUID cibleId) {
        if (!acces.gere()) {
            throw new BusinessException("Fusionner deux enjeux demande la gestion des enjeux.", HttpStatus.FORBIDDEN);
        }
        if (cibleId == null || cibleId.equals(absorbeId)) {
            throw Saisie.refus("Choisissez l'autre enjeu, celui qui demeure.");
        }
        Enjeu absorbe = acces.exiger(absorbeId);
        Enjeu cible = acces.exiger(cibleId);
        if (absorbe.isArchive() || !StatutEnjeu.VALIDES.contains(absorbe.getStatut())) {
            throw Saisie.conflit("Seul un enjeu validé et non archivé se fusionne dans un autre.");
        }
        if (cible.isArchive() || cible.getStatut() == StatutEnjeu.REJETE) {
            throw Saisie.conflit("L'enjeu " + cible.getReference() + " est archivé ou rejeté : il ne peut pas en recevoir un autre.");
        }
        if (absorbe.isConfidentiel() && !cible.isConfidentiel()) {
            throw Saisie.conflit("Un enjeu confidentiel ne se fusionne pas dans un enjeu qui ne l'est pas : ses liens le trahiraient.");
        }
        if (actions.existsByEnjeuIdAndStatutIn(absorbeId, EnjeuService.ACTIONS_EN_COURS)) {
            throw Saisie.conflit("L'enjeu " + absorbe.getReference() + " a des actions en cours : soldez-les ou annulez-les d'abord.");
        }
        Map<String, Object> avant = cible.releve();
        reunir(cible.getProcessus(), absorbe.getProcessus());
        reunir(cible.getEntites(), absorbe.getEntites());
        cible.getReperes().addAll(absorbe.getReperes());
        facteurs.findAllByEnjeuId(absorbeId).forEach(f -> f.setEnjeuId(cibleId));
        contributives.transferer(absorbeId, cibleId);
        absorbe.setArchive(true);
        absorbe.setMotifArchivage("Fusionné dans " + cible.getReference());
        depot.save(absorbe);
        Enjeu reunie = depot.saveAndFlush(cible);
        journal.modifications(EnjeuService.objet(reunie), avant, reunie.releve());
        journal.action(EnjeuService.objet(absorbe), ActionJournal.FUSION, "archive", null, absorbe.getMotifArchivage());
        journal.action(EnjeuService.objet(reunie), ActionJournal.FUSION, null, null, "Reçoit " + absorbe.getReference());
        if (!reunie.getStatut().termine()) {
            registre.informerLeCircuit(reunie);
        }
        // En dernier, et avant l'annonce : le module Risques rend obsolètes les liens d'un enjeu archivé.
        liens.transferer(absorbe, reunie);
        circuit.annoncerLaModification(absorbe);
        return registre.versDto(reunie);
    }

    private static void reunir(Set<StructureConcernee> gardees, Set<StructureConcernee> recues) {
        Set<UUID> deja = gardees.stream().map(StructureConcernee::structureId).collect(Collectors.toSet());
        recues.stream().filter(s -> !deja.contains(s.structureId())).forEach(gardees::add);
    }
}
