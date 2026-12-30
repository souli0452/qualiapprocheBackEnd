package com.qualiapproche.planification.service;

import com.qualiapproche.common.enumeration.StatutRemontee;
import com.qualiapproche.common.enumeration.TypeRemontee;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.planification.dto.ElementRemontee;
import com.qualiapproche.planification.dto.IntegrationOpportuniteSaisie;
import com.qualiapproche.planification.dto.IntegrationRisqueSaisie;
import com.qualiapproche.planification.dto.OpportuniteRemonteeSaisie;
import com.qualiapproche.planification.dto.PropositionRemonteeDto;
import com.qualiapproche.planification.dto.PropositionRemonteeResumeDto;
import com.qualiapproche.planification.dto.RattachementSaisie;
import com.qualiapproche.planification.dto.RejetSaisie;
import com.qualiapproche.planification.dto.RequalificationSaisie;
import com.qualiapproche.planification.dto.RisqueDto;
import com.qualiapproche.planification.entities.PropositionRemontee;
import com.qualiapproche.planification.entities.RattachementRemontee;
import com.qualiapproche.planification.enumeration.StatutRisque;
import com.qualiapproche.planification.repository.PropositionRemonteeRepository;
import com.qualiapproche.planification.repository.PropositionRemonteeSpecification;
import com.qualiapproche.planification.repository.RattachementRemonteeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class QualificationRemonteeService {

    private final PropositionRemonteeRepository depot;
    private final RattachementRemonteeRepository rattachements;
    private final RisquePourRemontee risques;
    private final ObjectProvider<SoumissionRisqueRemontee> soumissionsRisques;
    private final ObjectProvider<OpportuniteRemontee> opportunites;
    private final RetourRemontee retours;
    private final NotificationRemontee notifications;
    private final ReglagesRemontees reglages;
    private final ParametresRemonteeService parametresRemontee;

    /** Les remontées paginées en base, filtrées par statut et délai ; réception descendante par défaut. */
    @Transactional(readOnly = true)
    public Page<PropositionRemonteeResumeDto> lister(StatutRemontee statut, Boolean horsDelai, Pageable pageable) {
        UUID directionId = DirectionCourante.exiger();
        Instant jauge = reglages.maintenant();
        Page<PropositionRemontee> page = depot.findAll(
                PropositionRemonteeSpecification.de(directionId, statut, horsDelai, jauge),
                Filtres.ordonnee(pageable, Sort.by(Sort.Direction.DESC, "recueLe"), CHAMPS_TRIABLES));
        return page.map(p -> PropositionRemonteeResumeDto.de(p, jauge));
    }

    /** Les champs sur lesquels le tri se laisse demander ; les autres se replient sur la réception descendante. */
    private static final Set<String> CHAMPS_TRIABLES = Set.of("reference", "intitule", "statut", "recueLe",
            "declareeLe", "echeanceQualificationLe", "numeroNc", "niveauPressenti");

    @Transactional(readOnly = true)
    public PropositionRemonteeDto lire(UUID id) {
        return detail(deLaDirection(id));
    }

    @Transactional
    public PropositionRemonteeDto integrerRisque(UUID id, IntegrationRisqueSaisie saisie) {
        PropositionRemontee proposition = aQualifier(id, TypeRemontee.RISQUE);
        if (saisie == null) {
            throw refus("La saisie de l'assistant risque est obligatoire.");
        }
        integrerLeRisque(proposition, saisie.fiche(), saisie.soumettre());
        if (!saisie.soumettre()) {
            return detail(depot.save(proposition));
        }
        return decider(proposition, StatutRemontee.INTEGRE, null);
    }

    @Transactional
    public PropositionRemonteeDto integrerOpportunite(UUID id, IntegrationOpportuniteSaisie saisie) {
        PropositionRemontee proposition = aQualifier(id, TypeRemontee.OPPORTUNITE);
        if (saisie == null) {
            throw refus("La saisie de l'assistant opportunité est obligatoire.");
        }
        integrerLOpportunite(proposition, saisie.fiche(), saisie.soumettre());
        if (!saisie.soumettre()) {
            return detail(depot.save(proposition));
        }
        return decider(proposition, StatutRemontee.INTEGRE, null);
    }

    @Transactional
    public PropositionRemonteeDto rattacher(UUID id, RattachementSaisie saisie) {
        PropositionRemontee proposition = aQualifier(id, TypeRemontee.RISQUE);
        if (saisie == null || saisie.risqueId() == null) {
            throw refus("Le risque auquel rattacher la NC est obligatoire.");
        }
        RisqueDto risque = risques.rattacher(saisie.risqueId(), saisie.motif());
        String cause = texte(saisie.cause()) == null ? proposition.getCause() : texte(saisie.cause());
        RattachementRemontee lien = RattachementRemontee.builder()
                .propositionId(proposition.getId())
                .risqueId(risque.id())
                .nonConformiteId(proposition.getNonConformiteId())
                .numeroNc(proposition.getNumeroNc())
                .cause(cause)
                .rattacheLe(reglages.maintenant())
                .build();
        lien.setDirectionId(proposition.getDirectionId());
        rattachements.save(lien);
        proposition.setElementId(risque.id());
        proposition.setElementReference(risque.reference());
        PropositionRemonteeDto resultat = decider(proposition, StatutRemontee.RATTACHE, saisie.motif());
        notifications.ncRattachee(proposition, risque.id(), risque.responsableId());
        return resultat;
    }

    @Transactional
    public PropositionRemonteeDto requalifier(UUID id, RequalificationSaisie saisie) {
        PropositionRemontee proposition = aQualifier(id, null);
        String motif = motifObligatoire(saisie == null ? null : saisie.motif(), "requalification");
        TypeRemontee cible = saisie.typeRetenu();
        if (cible == null || cible == proposition.getTypeRetenu()) {
            throw refus("La requalification doit choisir l'autre type de remontée.");
        }
        proposition.setTypeRetenu(cible);
        if (cible == TypeRemontee.RISQUE) {
            integrerLeRisque(proposition, saisie.risque(), true);
        } else {
            integrerLOpportunite(proposition, saisie.opportunite(), true);
        }
        return decider(proposition, StatutRemontee.REQUALIFIEE, motif);
    }

    @Transactional
    public PropositionRemonteeDto rejeter(UUID id, RejetSaisie saisie) {
        PropositionRemontee proposition = aQualifier(id, null);
        String motif = motifObligatoire(saisie == null ? null : saisie.motif(), "rejet");
        proposition.setElementId(null);
        proposition.setElementReference(null);
        return decider(proposition, StatutRemontee.REJETE, motif);
    }

    private void integrerLeRisque(PropositionRemontee proposition,
                                  com.qualiapproche.planification.dto.RisqueSaisie saisie, boolean soumettre) {
        RisqueDto brouillon = risques.preparer(proposition, saisie, proposition.getElementId());
        proposition.setElementId(brouillon.id());
        proposition.setElementReference(brouillon.reference());
        if (!soumettre) {
            return;
        }
        SoumissionRisqueRemontee soumission = soumissionsRisques.getIfAvailable();
        if (soumission == null) {
            throw new BusinessException("La soumission directe à l'Analyse attend le raccordement de "
                    + "SoumissionRisqueRemontee à RisqueService/CircuitDesRisques.", HttpStatus.NOT_IMPLEMENTED);
        }
        RisqueDto soumis = soumission.soumettreDepuisRemontee(brouillon.id(), proposition.getId());
        if (soumis == null || !Objects.equals(soumis.id(), brouillon.id()) || soumis.statut() == null
                || !StatutRisque.EN_ANALYSE.name().equals(soumis.statut().code())) {
            throw new IllegalStateException("La soumission de la remontée n'a pas ouvert le risque à l'Analyse.");
        }
        proposition.setElementReference(soumis.reference());
    }

    private void integrerLOpportunite(PropositionRemontee proposition, OpportuniteRemonteeSaisie saisie,
                                      boolean soumettre) {
        OpportuniteRemontee port = opportunites.getIfAvailable();
        if (port == null) {
            throw new BusinessException("L'intégration d'une opportunité attend le raccordement d'OpportuniteRemontee "
                    + "à OpportuniteService.", HttpStatus.SERVICE_UNAVAILABLE);
        }
        ElementRemontee element = port.integrer(proposition, saisie, proposition.getElementId(), soumettre);
        if (element == null || element.id() == null) {
            throw new IllegalStateException("L'adaptateur d'opportunité n'a pas renvoyé l'élément intégré.");
        }
        proposition.setElementId(element.id());
        proposition.setElementReference(element.reference());
    }

    private PropositionRemonteeDto decider(PropositionRemontee proposition, StatutRemontee statut, String motif) {
        proposition.setStatut(statut);
        proposition.setMotif(texte(motif));
        proposition.setQualifieurId(SecurityUtils.getCurrentUserId());
        proposition.setQualifieurNom(SecurityUtils.getCurrentUserFullName());
        proposition.setQualifieeLe(reglages.maintenant());
        PropositionRemontee enregistree = depot.save(proposition);
        if (parametresRemontee.lire(proposition.getDirectionId()).isRenvoyerDecisionNc()) {
            retours.publier(enregistree);
        }
        return detail(enregistree);
    }

    private PropositionRemontee aQualifier(UUID id, TypeRemontee type) {
        PropositionRemontee proposition = deLaDirection(id);
        if (proposition.getStatut() != StatutRemontee.A_QUALIFIER) {
            throw new BusinessException("La remontée " + proposition.getReference() + " est déjà qualifiée ("
                    + proposition.getStatut() + ").", HttpStatus.CONFLICT);
        }
        if (type != null && proposition.getTypeRetenu() != type) {
            throw refus("Cette décision ne correspond pas au type retenu " + proposition.getTypeRetenu() + ".");
        }
        return proposition;
    }

    private PropositionRemontee deLaDirection(UUID id) {
        return depot.findByIdAndDirectionId(id, DirectionCourante.exiger())
                .orElseThrow(() -> new BusinessException("Aucune remontée ne porte cet identifiant : " + id,
                        HttpStatus.NOT_FOUND));
    }

    private PropositionRemonteeDto detail(PropositionRemontee proposition) {
        return PropositionRemonteeDto.de(proposition, reglages.maintenant(),
                rattachements.findAllByPropositionIdOrderByRattacheLeAsc(proposition.getId()));
    }

    private static String motifObligatoire(String motif, String action) {
        String retenu = texte(motif);
        if (retenu == null) {
            throw refus("Le motif de " + action + " est obligatoire.");
        }
        return retenu;
    }

    private static String texte(String valeur) {
        return valeur == null || valeur.isBlank() ? null : valeur.strip();
    }

    private static BusinessException refus(String message) {
        return new BusinessException(message, HttpStatus.BAD_REQUEST);
    }
}
