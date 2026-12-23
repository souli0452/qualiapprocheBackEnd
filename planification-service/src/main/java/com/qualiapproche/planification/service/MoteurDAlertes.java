package com.qualiapproche.planification.service;

import com.qualiapproche.planification.dto.Candidat;
import com.qualiapproche.planification.entities.AlertePilotage;
import com.qualiapproche.planification.entities.NiveauAlerte;
import com.qualiapproche.planification.entities.TypeAlerte;
import com.qualiapproche.planification.enumeration.StatutAlerte;
import com.qualiapproche.planification.repository.AlertePilotageRepository;
import com.qualiapproche.planification.repository.NiveauAlerteRepository;
import com.qualiapproche.planification.repository.TypeAlerteRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Le moteur d'alertes (UC-24) : après chaque calcul et chaque matin, il relève les conditions
 * d'alerte d'un processus auprès de ses sources, puis met les alertes en accord avec elles.
 *
 * <ul>
 *   <li>une condition nouvelle crée une alerte ACTIVE, notifiée selon son niveau ;</li>
 *   <li>une condition qui demeure garde son alerte — ACTIVE ou TRAITEE —, message et niveau mis à
 *       jour, sans nouvelle notification : une seule alerte en vie par règle et par objet ;</li>
 *   <li>une alerte dont la condition a disparu est levée (LEVEE_AUTO).</li>
 * </ul>
 *
 * <p>La direction est passée en paramètre : la ronde du matin et les rappels du courtier n'ont
 * pas de jeton.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MoteurDAlertes {

    static final Set<StatutAlerte> EN_VIE = EnumSet.of(StatutAlerte.ACTIVE, StatutAlerte.TRAITEE);

    private final List<SourceDAlertes> sources;
    private final AlertePilotageRepository depot;
    private final TypeAlerteRepository regles;
    private final NiveauAlerteRepository niveaux;
    private final NotificationDesAlertes notification;

    private record Cle(UUID typeAlerteId, UUID objetId) {
    }

    @Transactional
    public void detecter(UUID structureId, UUID directionId) {
        Map<String, TypeAlerte> reglesActives = regles.findAllByDirectionIdAndActifTrue(directionId, Sort.unsorted()).stream()
                .collect(Collectors.toMap(TypeAlerte::getCode, Function.identity(), (a, b) -> a));
        List<NiveauAlerte> tousLesNiveaux = niveaux.findAllByDirectionId(directionId, Sort.unsorted());
        Map<UUID, NiveauAlerte> niveauParId = tousLesNiveaux.stream().collect(Collectors.toMap(NiveauAlerte::getId, Function.identity()));
        Map<String, NiveauAlerte> niveauParCode = tousLesNiveaux.stream()
                .collect(Collectors.toMap(NiveauAlerte::getCode, Function.identity(), (a, b) -> a));

        SourceDAlertes.Contexte contexte = new SourceDAlertes.Contexte(structureId, directionId, reglesActives, LocalDate.now());
        Map<Cle, AlertePilotage> enVie = new HashMap<>();
        for (AlertePilotage a : depot.findAllByDirectionIdAndStructureIdAndStatutIn(directionId, structureId, EN_VIE)) {
            enVie.put(new Cle(a.getTypeAlerteId(), a.getObjetId()), a);
        }

        LocalDateTime maintenant = LocalDateTime.now();
        Set<Cle> relevees = new HashSet<>();
        Set<String> enPanne = new HashSet<>();
        int nouvelles = 0;
        for (Candidat candidat : candidats(contexte, enPanne)) {
            TypeAlerte regle = reglesActives.get(candidat.typeCode());
            if (regle == null) {
                continue;
            }
            NiveauAlerte niveau = candidat.niveauCode() != null && niveauParCode.containsKey(candidat.niveauCode())
                    ? niveauParCode.get(candidat.niveauCode()) : niveauParId.get(regle.getNiveauAlerteId());
            if (niveau == null) {
                continue;
            }
            Cle cle = new Cle(regle.getId(), candidat.objetId());
            if (!relevees.add(cle)) {
                continue;
            }
            AlertePilotage existante = enVie.get(cle);
            if (existante != null) {
                existante.setMessage(tronquer(candidat.message()));
                existante.setNiveauAlerteId(niveau.getId());
                continue;
            }
            AlertePilotage alerte = AlertePilotage.builder().typeAlerteId(regle.getId()).typeCode(regle.getCode())
                    .niveauAlerteId(niveau.getId()).structureId(structureId).objetType(candidat.objetType())
                    .objetId(candidat.objetId()).message(tronquer(candidat.message())).dateDetection(maintenant)
                    .statut(StatutAlerte.ACTIVE).notifiee(false).build();
            alerte.setDirectionId(directionId);
            AlertePilotage creee = depot.save(alerte);
            creee.setNotifiee(notification.notifier(creee, regle, niveau));
            nouvelles++;
        }

        int levees = 0;
        for (Map.Entry<Cle, AlertePilotage> e : enVie.entrySet()) {
            if (!relevees.contains(e.getKey()) && !enPanne.contains(e.getValue().getTypeCode())) {
                e.getValue().setStatut(StatutAlerte.LEVEE_AUTO);
                e.getValue().setDateResolution(maintenant);
                levees++;
            }
        }
        if (nouvelles > 0 || levees > 0) {
            log.info("Alertes du processus {} : {} nouvelle(s), {} levée(s).", structureId, nouvelles, levees);
        }
    }

    /** Reprend les alertes actives que l'annuaire n'avait pas permis de notifier. */
    @Transactional
    public void notifierLesRetardataires() {
        for (AlertePilotage alerte : depot.findAllByStatutAndNotifieeFalse(StatutAlerte.ACTIVE)) {
            TypeAlerte regle = regles.findById(alerte.getTypeAlerteId()).orElse(null);
            NiveauAlerte niveau = niveaux.findById(alerte.getNiveauAlerteId()).orElse(null);
            if (regle != null && niveau != null) {
                alerte.setNotifiee(notification.notifier(alerte, regle, niveau));
            }
        }
    }

    /**
     * Les conditions relevées par toutes les sources. Une source en panne — un module voisin
     * injoignable — ne relève rien : ses règles sont notées, pour que leurs alertes ne soient pas
     * levées à tort faute d'avoir été vues.
     */
    private List<Candidat> candidats(SourceDAlertes.Contexte contexte, Set<String> enPanne) {
        List<Candidat> candidats = new ArrayList<>();
        for (SourceDAlertes source : sources) {
            try {
                candidats.addAll(source.candidats(contexte));
            } catch (RuntimeException e) {
                enPanne.addAll(source.regles());
                log.warn("Source d'alertes {} indisponible pour le processus {} : {}",
                        source.getClass().getSimpleName(), contexte.structureId(), e.getMessage());
            }
        }
        return candidats;
    }

    private static String tronquer(String message) {
        return message.length() <= 500 ? message : message.substring(0, 497) + "…";
    }
}
