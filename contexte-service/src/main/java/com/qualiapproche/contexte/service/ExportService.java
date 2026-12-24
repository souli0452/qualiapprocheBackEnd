package com.qualiapproche.contexte.service;

import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.common.plan.StatutAction;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.contexte.dto.EnjeuDto;
import com.qualiapproche.contexte.dto.FichierExporte;
import com.qualiapproche.contexte.dto.FiltreEnjeux;
import com.qualiapproche.contexte.entities.ActionEnjeu;
import com.qualiapproche.contexte.entities.Categorie;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.enumeration.ActionJournal;
import com.qualiapproche.contexte.enumeration.FormatExport;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.enumeration.TypeEnjeu;
import com.qualiapproche.contexte.repository.ActionEnjeuRepository;
import com.qualiapproche.contexte.utils.Saisie;
import com.qualiapproche.storage.ModeleDeDocument;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Les documents tirés du registre. Chaque export s'inscrit au journal : on sait qui a emporté quoi (§14.8). */
@Service
@RequiredArgsConstructor
public class ExportService {

    public static final int LIGNES_MAX = 5000;

    private final EnjeuService enjeux;
    private final EvaluationService evaluations;
    private final PlanTraitementService plans;
    private final RevueService revues;
    private final ReleveService releves;
    private final LiensAvecLesRisques liens;
    private final TableauDeBordService tableaux;
    private final ActionEnjeuRepository actions;
    private final MiseEnPage miseEnPage;
    private final Journal journal;

    @Transactional
    public FichierExporte registre(FiltreEnjeux filtre, FormatExport format) {
        exigerTableurOuPdf(format);
        UUID directionId = DirectionCourante.exiger();
        List<Enjeu> retenus = enjeux.selection(filtre);
        exigerDeTenir(retenus.size());
        Map<UUID, Categorie> categories = enjeux.categoriesDe(directionId);
        boolean complet = format == FormatExport.XLSX;
        ModeleDeDocument document = DocumentsDesEnjeux.registre(retenus, categories,
                complet ? liens.parEnjeu(directionId).orElse(null) : Map.of(), complet,
                List.of(DocumentsDesEnjeux.parametres(enClair(filtre, categories), retenus.size(), SecurityUtils.getAuteurNom())),
                miseEnPage.enTete(directionId));
        consigner(directionId, "Registre", format + ", " + retenus.size() + " enjeux");
        return miseEnPage.rendre(document, format, "registre-enjeux-" + LocalDate.now(), true);
    }

    /** La fiche entière et son histoire, pour un auditeur. */
    @Transactional
    public FichierExporte fiche(UUID enjeuId) {
        EnjeuDto enjeu = enjeux.lire(enjeuId);
        UUID directionId = DirectionCourante.exiger();
        ModeleDeDocument document = DocumentsDesEnjeux.fiche(enjeu, evaluations.historique(enjeuId), plans.lire(enjeuId),
                revues.historique(enjeuId), releves.liste(enjeuId), liens.liste(enjeuId), miseEnPage.enTete(directionId));
        journal.action(new Journal.Objet(EnjeuService.ENTITE, enjeuId, enjeu.reference(), directionId), ActionJournal.EXPORT,
                null, null, "Fiche PDF");
        return miseEnPage.rendre(document, FormatExport.PDF, enjeu.reference(), false);
    }

    @Transactional
    public FichierExporte actions() {
        UUID directionId = DirectionCourante.exiger();
        Map<UUID, Enjeu> visibles = new HashMap<>();
        for (boolean archives : new boolean[]{false, true}) {
            enjeux.selection(FiltreEnjeux.portant(null, null, null, archives)).forEach(e -> visibles.put(e.getId(), e));
        }
        List<ActionEnjeu> retenues = actions.findAllByDirectionIdAndStatutNotIn(directionId, Set.of(StatutAction.BROUILLON)).stream()
                .filter(a -> visibles.containsKey(a.getEnjeuId())).sorted(Comparator.comparing(ActionEnjeu::getNumero)).toList();
        exigerDeTenir(retenues.size());
        consigner(directionId, "Actions", FormatExport.XLSX + ", " + retenues.size() + " actions");
        return miseEnPage.rendre(DocumentsDesEnjeux.actions(retenues, visibles,
                DocumentsDesEnjeux.parametres(Map.of(), retenues.size(), SecurityUtils.getAuteurNom()), null),
                FormatExport.XLSX, "actions-enjeux-" + LocalDate.now(), true);
    }

    @Transactional
    public FichierExporte tableauDirection(TypeEnjeu type, UUID categorieId, UUID processusId, FormatExport format) {
        exigerTableurOuPdf(format);
        UUID directionId = DirectionCourante.exiger();
        ModeleDeDocument document = DocumentsDesEnjeux.tableauDirection(tableaux.direction(type, categorieId, processusId),
                miseEnPage.enTete(directionId));
        consigner(directionId, "Tableau de bord", "Direction, " + format);
        return miseEnPage.rendre(document, format, "tableau-de-bord-enjeux-" + LocalDate.now(), false);
    }

    @Transactional
    public FichierExporte tableauPilote(UUID processusId, int horizon, FormatExport format) {
        exigerTableurOuPdf(format);
        UUID directionId = DirectionCourante.exiger();
        ModeleDeDocument document = DocumentsDesEnjeux.tableauPilote(tableaux.pilote(processusId, horizon), miseEnPage.enTete(directionId));
        consigner(directionId, "Tableau de bord", "Pilote, " + format);
        return miseEnPage.rendre(document, format, "tableau-de-bord-pilote-" + LocalDate.now(), true);
    }

    private void consigner(UUID directionId, String objet, String detail) {
        journal.action(new Journal.Objet(objet, directionId, null, directionId), ActionJournal.EXPORT, null, null, detail);
    }

    private static void exigerTableurOuPdf(FormatExport format) {
        if (format == FormatExport.WORD) {
            throw Saisie.refus("Cet export se fait en Excel ou en PDF.");
        }
    }

    private static void exigerDeTenir(int lignes) {
        if (lignes > LIGNES_MAX) {
            throw Saisie.refus("L'export compterait " + lignes + " lignes : affinez les filtres pour ne pas dépasser " + LIGNES_MAX + ".");
        }
    }

    private static Map<String, String> enClair(FiltreEnjeux f, Map<UUID, Categorie> categories) {
        Map<String, String> filtres = new LinkedHashMap<>();
        filtres.put("texte", f.texte());
        filtres.put("statuts", f.statuts() == null ? null : f.statuts().stream().map(StatutEnjeu::libelle).collect(Collectors.joining(", ")));
        filtres.put("type", Texte.de(f.type()));
        filtres.put("catégorie", f.categorieId() == null || !categories.containsKey(f.categorieId()) ? null
                : categories.get(f.categorieId()).getLibelle());
        filtres.put("influence", Texte.de(f.sens()));
        filtres.put("priorité", Texte.de(f.priorite()));
        filtres.put("processus", Texte.de(f.processusId()));
        filtres.put("responsable", f.responsableId());
        filtres.put("lié au climat", Texte.de(f.lieClimat()));
        filtres.put("revue en retard", Boolean.TRUE.equals(f.revueEnRetard()) ? "Oui" : null);
        filtres.put("archivés", f.archives() ? "Oui" : null);
        filtres.values().removeIf(v -> v == null || v.isBlank());
        return filtres;
    }
}
