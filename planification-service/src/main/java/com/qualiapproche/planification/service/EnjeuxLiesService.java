package com.qualiapproche.planification.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.planification.dto.Evaluation;
import com.qualiapproche.planification.dto.LienDepuisEnjeuSaisie;
import com.qualiapproche.planification.dto.LienPublie;
import com.qualiapproche.planification.dto.LienSaisie;
import com.qualiapproche.planification.dto.LiensPublies;
import com.qualiapproche.planification.entities.EnjeuRef;
import com.qualiapproche.planification.entities.LienContexte;
import com.qualiapproche.planification.entities.Opportunite;
import com.qualiapproche.planification.entities.ReglagesRisques;
import com.qualiapproche.planification.entities.Risque;
import com.qualiapproche.planification.enumeration.NiveauCriticite;
import com.qualiapproche.planification.enumeration.TypeContexte;
import com.qualiapproche.planification.enumeration.TypeElementRO;
import com.qualiapproche.planification.repository.EnjeuRefRepository;
import com.qualiapproche.planification.repository.LienContexteRepository;
import com.qualiapproche.planification.repository.OpportuniteRepository;
import com.qualiapproche.planification.repository.RisqueRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Les liens entre enjeux et registre des risques, vus du module des enjeux, qui les désigne par ses propres identifiants. */
@Service
@RequiredArgsConstructor
public class EnjeuxLiesService {

    private final LienContexteRepository liens;
    private final EnjeuRefRepository enjeux;
    private final RisqueRepository risques;
    private final OpportuniteRepository opportunites;
    private final ReglagesRisquesService reglages;
    private final LienContexteService contexte;

    @Transactional(readOnly = true)
    public LiensPublies liens(UUID directionId) {
        Map<UUID, UUID> identifiants = new HashMap<>();
        enjeux.findAllByDirectionId(directionId).forEach(e -> AnnonceAuxEnjeux.identifiant(e).ifPresent(id -> identifiants.put(e.getId(), id)));
        List<LienContexte> retenus = liens.findAllByDirectionIdAndEnjeuIdIsNotNullAndObsoleteFalse(directionId).stream()
                .filter(l -> identifiants.containsKey(l.getEnjeuId())).toList();
        if (retenus.isEmpty()) {
            return new LiensPublies(List.of());
        }
        ReglagesRisques seuils = reglages.deLaDirection(directionId);
        Map<UUID, LienPublie> elements = new HashMap<>();
        risques.findAllById(ids(retenus, TypeElementRO.RISQUE)).forEach(r -> elements.put(r.getId(), versDto(r, seuils)));
        opportunites.findAllById(ids(retenus, TypeElementRO.OPPORTUNITE)).forEach(o -> elements.put(o.getId(), versDto(o)));
        return new LiensPublies(retenus.stream().filter(l -> elements.containsKey(l.getElementId()))
                .map(l -> elements.get(l.getElementId()).vers(identifiants.get(l.getEnjeuId()), l.getNature())).toList());
    }

    @Transactional(readOnly = true)
    public LienPublie element(TypeElementRO type, UUID id, UUID directionId) {
        Optional<LienPublie> trouve = type == TypeElementRO.RISQUE
                ? risques.findById(id).filter(r -> directionId.equals(r.getDirectionId())).map(r -> versDto(r, reglages.deLaDirection(directionId)))
                : opportunites.findById(id).filter(o -> directionId.equals(o.getDirectionId())).map(EnjeuxLiesService::versDto);
        return trouve.orElseThrow(() -> new BusinessException("Aucun risque ni opportunité ne porte cet identifiant : " + id,
                HttpStatus.NOT_FOUND));
    }

    @Transactional
    public void lier(LienDepuisEnjeuSaisie saisie) {
        if (saisie.type() == null || saisie.elementId() == null || saisie.enjeuId() == null) {
            throw new BusinessException("L'enjeu et l'élément à lier sont obligatoires.", HttpStatus.BAD_REQUEST);
        }
        element(saisie.type(), saisie.elementId(), DirectionCourante.exiger());
        contexte.lier(new LienSaisie(saisie.type(), saisie.elementId(), TypeContexte.ENJEU, saisie.enjeuId().toString(), saisie.nature(),
                saisie.justification()));
    }

    /** Deux enjeux fusionnent : les liens de l'absorbé passent à l'autre, sans doubler ceux qu'il a déjà. */
    @Transactional
    public void transferer(UUID directionId, UUID de, UUID vers) {
        EnjeuRef absorbe = enjeux.findByDirectionIdAndIdExterne(directionId, de.toString()).orElse(null);
        List<LienContexte> portes = absorbe == null ? List.of()
                : liens.findAllByDirectionIdAndEnjeuIdAndObsoleteFalse(directionId, absorbe.getId());
        if (portes.isEmpty()) {
            return;
        }
        EnjeuRef cible = enjeux.findByDirectionIdAndIdExterne(directionId, vers.toString()).filter(e -> !e.isObsolete())
                .orElseThrow(() -> new BusinessException("L'enjeu qui doit recevoir les liens n'est pas connu du registre des risques.",
                        HttpStatus.CONFLICT));
        Set<UUID> deja = liens.findAllByDirectionIdAndEnjeuIdAndObsoleteFalse(directionId, cible.getId()).stream()
                .map(LienContexte::getElementId).collect(Collectors.toSet());
        for (LienContexte lien : portes) {
            if (deja.contains(lien.getElementId())) {
                lien.setObsolete(true);
                lien.setMotifObsolescence("Enjeux fusionnés : « " + cible.getLibelle() + " » porte déjà ce lien.");
            } else {
                lien.setEnjeuId(cible.getId());
            }
        }
        liens.saveAll(portes);
    }

    private static Set<UUID> ids(List<LienContexte> liens, TypeElementRO type) {
        return liens.stream().filter(l -> l.getElementType() == type).map(LienContexte::getElementId).collect(Collectors.toSet());
    }

    private static LienPublie versDto(Risque r, ReglagesRisques seuils) {
        Evaluation cote = seuils.evaluer(r.coteCourante());
        NiveauCriticite niveau = cote == null ? null : cote.niveau();
        return new LienPublie(null, TypeElementRO.RISQUE, r.getId(), r.getReference(), r.getIntitule(), r.getStatut().libelle(),
                niveau == null ? null : niveau.libelle(), niveau == NiveauCriticite.CRITIQUE, r.getStatut().termine() || r.isArchive(),
                r.getProcessusLibelle(), null);
    }

    private static LienPublie versDto(Opportunite o) {
        return new LienPublie(null, TypeElementRO.OPPORTUNITE, o.getId(), o.getReference(), o.getIntitule(), o.getStatut().libelle(),
                o.getPriorite() == null ? null : o.getPriorite().libelle(), false, o.getStatut().termine(), o.getProcessusLibelle(), null);
    }
}
