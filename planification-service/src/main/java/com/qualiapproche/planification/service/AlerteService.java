package com.qualiapproche.planification.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.planification.dto.AlerteDto;
import com.qualiapproche.planification.entities.AlertePilotage;
import com.qualiapproche.planification.entities.DeclenchementNC;
import com.qualiapproche.planification.entities.NiveauAlerte;
import com.qualiapproche.planification.entities.ReglagesPilotage;
import com.qualiapproche.planification.entities.TypeAlerte;
import com.qualiapproche.planification.enumeration.ObjetCible;
import com.qualiapproche.planification.enumeration.StatutAlerte;
import com.qualiapproche.planification.repository.AlertePilotageRepository;
import com.qualiapproche.planification.repository.DeclenchementNCRepository;
import com.qualiapproche.planification.repository.NiveauAlerteRepository;
import com.qualiapproche.planification.repository.ReglagesPilotageRepository;
import com.qualiapproche.planification.repository.TypeAlerteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Les alertes d'un processus (UC-16) : les lire, de la plus grave à la moins grave, et les traiter.
 *
 * <p>Le tableau de bord en montre au plus le nombre des réglages (6 par défaut) ; la fenêtre des
 * notifications, toutes. Traiter une alerte dit « vue, prise en charge » : elle cesse d'être
 * active, et se lève d'elle-même quand sa condition disparaît.</p>
 */
@Service
@RequiredArgsConstructor
public class AlerteService {

    private final AlertePilotageRepository depot;
    private final TypeAlerteRepository regles;
    private final NiveauAlerteRepository niveaux;
    private final ReglagesPilotageRepository reglages;
    private final ProcessusService processus;
    private final DeclenchementNCRepository declenchements;

    /** Les alertes en vie du processus ; seulement les actives, au plus le nombre des réglages, sauf {@code toutes}. */
    @Transactional(readOnly = true)
    public List<AlerteDto> duProcessus(UUID processusId, boolean toutes) {
        processus.exigerAcces(processusId);
        UUID directionId = DirectionCourante.exiger();
        List<AlertePilotage> enVie = depot.findAllByDirectionIdAndStructureIdAndStatutIn(directionId, processusId,
                toutes ? MoteurDAlertes.EN_VIE : List.of(StatutAlerte.ACTIVE));
        Map<UUID, DeclenchementNC> ncParIndicateur = declenchements.findAllByIndicateurIdInOrderByDateDeclenchementDesc(
                        enVie.stream().filter(a -> a.getObjetType() == ObjetCible.INDICATEUR).map(AlertePilotage::getObjetId).toList())
                .stream().collect(Collectors.toMap(DeclenchementNC::getIndicateurId, Function.identity(), (plusRecente, autre) -> plusRecente));
        List<AlerteDto> alertes = enVie.stream()
                .map(a -> versDto(directionId, ncParIndicateur).apply(a))
                .sorted(Comparator.comparingInt(AlerteDto::niveauRang)
                        .thenComparing(AlerteDto::dateDetection, Comparator.reverseOrder()))
                .toList();
        if (toutes) {
            return alertes;
        }
        int max = reglages.findByDirectionId(directionId).map(ReglagesPilotage::getNbAlertesMax)
                .orElse(ReglagesPilotage.ALERTES_PAR_DEFAUT);
        return alertes.stream().limit(max).toList();
    }

    /** L'alerte est vue et prise en charge par l'appelant. */
    @Transactional
    public AlerteDto traiter(UUID id) {
        UUID directionId = DirectionCourante.exiger();
        AlertePilotage alerte = depot.findById(id)
                .filter(a -> directionId.equals(a.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Aucune alerte ne porte cet identifiant : " + id, HttpStatus.NOT_FOUND));
        processus.exigerAcces(alerte.getStructureId());
        if (alerte.getStatut() != StatutAlerte.ACTIVE) {
            throw new BusinessException("Cette alerte n'est plus active.", HttpStatus.CONFLICT);
        }
        alerte.setStatut(StatutAlerte.TRAITEE);
        alerte.setTraiteeParId(SecurityUtils.getAuteurId());
        alerte.setTraiteeParNom(SecurityUtils.getAuteurNom());
        alerte.setDateResolution(LocalDateTime.now());
        return versDto(directionId, Map.of()).apply(depot.save(alerte));
    }

    private Function<AlertePilotage, AlerteDto> versDto(UUID directionId, Map<UUID, DeclenchementNC> ncParIndicateur) {
        Map<UUID, TypeAlerte> parRegle = regles.findAllByDirectionId(directionId, Sort.unsorted()).stream()
                .collect(Collectors.toMap(TypeAlerte::getId, Function.identity()));
        Map<UUID, NiveauAlerte> parNiveau = niveaux.findAllByDirectionId(directionId, Sort.unsorted()).stream()
                .collect(Collectors.toMap(NiveauAlerte::getId, Function.identity()));
        return a -> {
            TypeAlerte regle = parRegle.get(a.getTypeAlerteId());
            NiveauAlerte niveau = parNiveau.get(a.getNiveauAlerteId());
            return new AlerteDto(a.getId(), a.getTypeCode(), regle == null ? null : regle.getLibelle(),
                    niveau == null ? null : niveau.getCode(), niveau == null ? null : niveau.getLibelle(),
                    niveau == null ? null : niveau.getCouleur(), niveau == null ? Integer.MAX_VALUE : niveau.getRang(),
                    a.getObjetType(), a.getObjetId(), a.getMessage(), regle == null ? null : regle.getActionRecommandee(),
                    a.getDateDetection(), a.getStatut(), a.getTraiteeParNom(),
                    ncParIndicateur.containsKey(a.getObjetId()) ? ncParIndicateur.get(a.getObjetId()).getNonConformiteId() : null,
                    ncParIndicateur.containsKey(a.getObjetId()) ? ncParIndicateur.get(a.getObjetId()).getNumeroNc() : null);
        };
    }
}
