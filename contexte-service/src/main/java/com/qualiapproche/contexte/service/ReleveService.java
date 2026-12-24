package com.qualiapproche.contexte.service;

import com.qualiapproche.contexte.dto.PreuveDto;
import com.qualiapproche.contexte.dto.ReleveDto;
import com.qualiapproche.contexte.dto.ReleveSaisie;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.Preuve;
import com.qualiapproche.contexte.entities.Releve;
import com.qualiapproche.contexte.enumeration.ActionJournal;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.enumeration.TypeRevue;
import com.qualiapproche.contexte.repository.EnjeuRepository;
import com.qualiapproche.contexte.repository.PreuveRepository;
import com.qualiapproche.contexte.repository.ReleveRepository;
import com.qualiapproche.contexte.utils.Saisie;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Les relevés de surveillance d'un enjeu validé (UC-ENJ-09). */
@Service
@RequiredArgsConstructor
public class ReleveService {

    private static final int CONSTAT_MAX = 2000;
    private static final int SOURCES_MAX = 500;

    private final ReleveRepository depot;
    private final EnjeuRepository enjeux;
    private final PreuveRepository pieces;
    private final Preuves preuves;
    private final AccesAuxEnjeux acces;
    private final RevueService revues;
    private final Journal journal;

    @Transactional(readOnly = true)
    public List<ReleveDto> liste(UUID enjeuId) {
        acces.exiger(enjeuId);
        List<Releve> releves = depot.findAllByEnjeuIdOrderByDateReleveDescCreatedAtDesc(enjeuId);
        Map<UUID, List<PreuveDto>> jointes = releves.isEmpty() ? Map.of()
                : pieces.findAllByRessourceIdIn(releves.stream().map(Releve::getId).toList()).stream()
                        .collect(Collectors.groupingBy(Preuve::getRessourceId, Collectors.mapping(PreuveDto::de, Collectors.toList())));
        return releves.stream().map(r -> ReleveDto.de(r, jointes.getOrDefault(r.getId(), List.of()))).toList();
    }

    /** La fiche prend la tendance et le constat du relevé ; un changement significatif ouvre une revue aussitôt. */
    @Transactional
    public ReleveDto enregistrer(UUID enjeuId, ReleveSaisie saisie) {
        Enjeu enjeu = acces.exiger(enjeuId);
        if (enjeu.isArchive() || !StatutEnjeu.VALIDES.contains(enjeu.getStatut())) {
            throw Saisie.conflit("Un relevé s'ajoute à un enjeu sous surveillance : celui-ci est « "
                    + (enjeu.isArchive() ? "Archivé" : enjeu.getStatut().libelle()) + " ».");
        }
        LocalDate date = saisie.dateReleve() == null ? LocalDate.now() : saisie.dateReleve();
        if (date.isAfter(LocalDate.now())) {
            throw Saisie.refus("La date du relevé ne peut pas être postérieure à aujourd'hui.");
        }
        if (saisie.tendance() == null) {
            throw Saisie.refus("Indiquez la tendance observée.");
        }
        Releve releve = new Releve();
        releve.setDirectionId(enjeu.getDirectionId());
        releve.setEnjeuId(enjeuId);
        releve.setDateReleve(date);
        releve.setConstat(Saisie.obligatoire(saisie.constat(), CONSTAT_MAX, "Le constat"));
        releve.setTendance(saisie.tendance());
        releve.setSources(Saisie.borne(saisie.sources(), SOURCES_MAX, "Les sources"));
        releve.setChangementSignificatif(saisie.changementSignificatif());
        boolean dernier = depot.findAllByEnjeuIdOrderByDateReleveDescCreatedAtDesc(enjeuId).stream()
                .noneMatch(r -> r.getDateReleve().isAfter(date));
        Releve enregistre = depot.save(releve);
        journal.action(EnjeuService.objet(enjeu), ActionJournal.RELEVE, "releve", null, enregistre.getConstat());
        if (dernier) {
            // Un relevé saisi après coup ne remplace pas ce qu'un plus récent a constaté.
            Map<String, Object> avant = enjeu.releve();
            enjeu.setTendance(enregistre.getTendance());
            enjeu.setEvolutionConstatee(enregistre.getConstat());
            Enjeu suivi = enjeux.save(enjeu);
            journal.modifications(EnjeuService.objet(suivi), avant, suivi.releve());
        }
        if (enregistre.isChangementSignificatif()) {
            revues.ouvrirPour(enjeu, TypeRevue.EVENEMENTIELLE, "Changement significatif : " + enregistre.getConstat());
        }
        return ReleveDto.de(enregistre, List.of());
    }

    @Transactional
    public PreuveDto joindre(UUID enjeuId, UUID releveId, MultipartFile fichier) {
        Enjeu enjeu = acces.exiger(enjeuId);
        exigerReleve(enjeuId, releveId);
        return PreuveDto.de(preuves.deposer(fichier, releveId, enjeu.getReference()));
    }

    @Transactional(readOnly = true)
    public Preuve piece(UUID enjeuId, UUID releveId, UUID pieceId) {
        acces.exiger(enjeuId);
        exigerReleve(enjeuId, releveId);
        return preuves.exiger(releveId, pieceId);
    }

    private void exigerReleve(UUID enjeuId, UUID releveId) {
        depot.findById(releveId).filter(r -> enjeuId.equals(r.getEnjeuId()))
                .orElseThrow(() -> Saisie.introuvable("Aucun relevé ne porte cet identifiant : " + releveId));
    }
}
