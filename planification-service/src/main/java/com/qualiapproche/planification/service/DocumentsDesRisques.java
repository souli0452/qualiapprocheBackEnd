package com.qualiapproche.planification.service;

import com.qualiapproche.planification.dto.CartographieDto.CaseDto;
import com.qualiapproche.planification.dto.CartographieDto.ProcessusDto;
import com.qualiapproche.planification.dto.CartographieDto;
import com.qualiapproche.planification.dto.CoteDuRisque;
import com.qualiapproche.planification.dto.Evaluation;
import com.qualiapproche.planification.dto.FiltreRisques;
import com.qualiapproche.planification.dto.Libelle;
import com.qualiapproche.planification.dto.TableauDeBordRisquesDto;
import com.qualiapproche.planification.entities.MoyenMaitrise;
import com.qualiapproche.planification.entities.Opportunite;
import com.qualiapproche.planification.entities.ReglagesRisques;
import com.qualiapproche.planification.entities.Risque;
import com.qualiapproche.planification.enumeration.EfficaciteMoyen;
import com.qualiapproche.planification.enumeration.NiveauCriticite;
import com.qualiapproche.planification.enumeration.OptionTraitement;
import com.qualiapproche.planification.enumeration.StatutOpportunite;
import com.qualiapproche.planification.enumeration.StatutRisque;
import com.qualiapproche.planification.enumeration.TypeCotation;
import com.qualiapproche.planification.enumeration.TypeRapport;
import com.qualiapproche.storage.ModeleDeDocument.Section;
import com.qualiapproche.storage.ModeleDeDocument;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Les documents des rapports du module, indépendants de leur format : l'aperçu et le fichier
 * sortent du même modèle, et contiennent donc les mêmes lignes (UC-19, critère d'acceptation).
 */
final class DocumentsDesRisques {

    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String VIDE = "—";

    /** Ce qu'il faut pour composer un rapport : données déjà filtrées, paramétrage, contexte d'édition. */
    record Contenu(TypeRapport rapport, FiltreRisques filtre, ReglagesRisques seuils, List<Risque> risques,
                   Map<UUID, List<MoyenMaitrise>> moyens, List<Opportunite> opportunites,
                   TableauDeBordRisquesDto synthese, LocalDate du, LocalDate au, LocalDate edition,
                   String auteur, ModeleDeDocument.EnTete enTete, String filtres) {
    }

    private DocumentsDesRisques() {
    }

    static ModeleDeDocument composer(Contenu c) {
        List<Section> sections = new ArrayList<>();
        sections.add(Section.texte("Paramètres de l'édition",
                "Organisation : " + (c.enTete() == null ? VIDE : c.enTete().organisation()),
                "Édité le " + c.edition().format(JOUR) + " par " + (c.auteur() == null ? VIDE : c.auteur()),
                "Filtres : " + (c.filtres() == null || c.filtres().isEmpty() ? "aucun" : c.filtres()),
                c.rapport() == TypeRapport.REVUE_DIRECTION
                        ? "Période : du " + c.du().format(JOUR) + " au " + c.au().format(JOUR) : null));
        switch (c.rapport()) {
            case REGISTRE_RISQUES -> sections.add(registre(c));
            case REGISTRE_OPPORTUNITES -> sections.add(opportunites("Opportunités", c.opportunites()));
            case CARTOGRAPHIE -> sections.addAll(cartographie(c.synthese().cartographie()));
            case PLAN_TRAITEMENT -> sections.addAll(planDeTraitement(c));
            case EVALUATION -> sections.addAll(evaluation(c));
            case PAR_PROCESSUS -> sections.add(parProcessus(c));
            case REVUE_DIRECTION -> sections.addAll(revueDeDirection(c));
            default -> throw new IllegalStateException("Rapport sans composition : " + c.rapport());
        }
        String reference = c.rapport().name().replace('_', '-') + "-" + c.edition();
        return new ModeleDeDocument(c.rapport().libelle().toUpperCase(), reference,
                c.enTete() == null ? null : c.enTete().organisation(), sections,
                "Édité le " + c.edition().format(JOUR) + " — QualiSira, module Risques et opportunités", c.enTete(), null);
    }

    private static Section registre(Contenu c) {
        List<List<String>> lignes = c.risques().stream().map(r -> List.of(
                r.getReference(), r.getIntitule(), texte(r.getProcessusLibelle()), texte(r.getCategorie()),
                libelle(r.getStatut()), texte(r.getResponsableNom()),
                criticite(c.seuils(), r.cote(TypeCotation.BRUTE)), criticite(c.seuils(), r.cote(TypeCotation.ACTUELLE)),
                criticite(c.seuils(), r.cote(TypeCotation.CIBLE)), appetence(c.seuils(), r.coteCourante()),
                libelle(r.getOptionTraitement()), date(r.getDateEcheanceTraitement()), date(r.getDateProchaineRevue()),
                r.getPlansSoldes() + "/" + r.getPlansTotal())).toList();
        return Section.tableau("Registre (" + lignes.size() + " risque" + (lignes.size() > 1 ? "s" : "") + ")",
                List.of("Référence", "Intitulé", "Processus", "Catégorie", "Statut", "Responsable", "Brute", "Actuelle",
                        "Cible", "Appétence", "Option", "Échéance", "Prochaine revue", "Actions soldées"),
                lignes, "Aucun risque ne correspond aux filtres : le registre exporté est vide.",
                List.of(2, 5, 3, 2, 2, 3, 2, 2, 2, 2, 2, 2, 2, 2));
    }

    private static Section opportunites(String titre, List<Opportunite> opportunites) {
        List<List<String>> lignes = opportunites.stream().map(o -> List.of(
                o.getReference(), o.getIntitule(), texte(o.getProcessusLibelle()), texte(o.getCategorie()),
                libelle(o.getStatut()),
                o.getScore() == null ? VIDE : o.getScore().toString(), libelle(o.getPriorite()), libelle(o.getStrategie()),
                texte(o.getResponsableNom()), date(o.getDateReexamen()), benefice(o),
                o.getPlansSoldes() + "/" + o.getPlansTotal())).toList();
        return Section.tableau(titre + " (" + lignes.size() + ")",
                List.of("Référence", "Intitulé", "Processus", "Catégorie", "Statut", "Score", "Priorité", "Stratégie",
                        "Responsable", "Réexamen", "Bénéfice (base → actuel / cible)", "Actions soldées"),
                lignes, "Aucune opportunité ne correspond aux filtres.", List.of(2, 5, 3, 2, 2, 1, 2, 2, 3, 2, 3, 2));
    }

    static List<Section> cartographie(CartographieDto carte) {
        List<Section> sections = new ArrayList<>();
        List<String> entetes = new ArrayList<>();
        entetes.add("Gravité \\ Probabilité");
        carte.probabilites().forEach(p -> entetes.add(p.rang() + " — " + p.libelle()));
        List<List<String>> lignes = new ArrayList<>();
        for (int g = carte.echelleGravite(); g >= 1; g--) {
            int gravite = g;
            List<String> ligne = new ArrayList<>();
            ligne.add(g + " — " + carte.gravites().get(g - 1).libelle());
            for (int p = 1; p <= carte.echelleProbabilite(); p++) {
                int probabilite = p;
                CaseDto cas = carte.cases().stream()
                        .filter(k -> k.probabilite() == probabilite && k.gravite() == gravite).findFirst().orElseThrow();
                ligne.add(cas.nombre() + " · " + cas.niveau().libelle());
            }
            lignes.add(ligne);
        }
        sections.add(new Section("Matrice — cotation " + carte.vue().libelle().toLowerCase() + " (" + carte.total()
                + " risque" + (carte.total() > 1 ? "s" : "") + " placé" + (carte.total() > 1 ? "s" : "")
                + (carte.nonCotes() > 0 ? ", " + carte.nonCotes() + " non coté" + (carte.nonCotes() > 1 ? "s" : "") : "")
                + ")", List.of(), new ModeleDeDocument.Tableau(entetes, lignes)));
        List<List<String>> parCase = carte.cases().stream().filter(k -> k.nombre() > 0)
                .map(k -> List.of("P" + k.probabilite() + " × G" + k.gravite(), k.niveau().libelle(),
                        String.join(", ", k.risques().stream().map(r -> r.reference() + " " + r.intitule()).toList())))
                .toList();
        sections.add(Section.tableau("Risques de chaque case", List.of("Case", "Niveau", "Risques"), parCase,
                "Aucun risque placé.", List.of(1, 1, 6)));
        sections.add(processus(carte.parProcessus()));
        return sections;
    }

    private static Section processus(List<ProcessusDto> parProcessus) {
        List<List<String>> lignes = parProcessus.stream().map(p -> List.of(texte(p.processusLibelle()),
                String.valueOf(p.parNiveau().get(NiveauCriticite.FAIBLE.name())),
                String.valueOf(p.parNiveau().get(NiveauCriticite.MODERE.name())),
                String.valueOf(p.parNiveau().get(NiveauCriticite.ELEVE.name())),
                String.valueOf(p.parNiveau().get(NiveauCriticite.CRITIQUE.name())), String.valueOf(p.total()))).toList();
        return Section.tableau("Répartition par processus", List.of("Processus", "Faible", "Modéré", "Élevé", "Critique", "Total"),
                lignes, "Aucun risque coté.", List.of(5, 1, 1, 1, 1, 1));
    }

    private static List<Section> planDeTraitement(Contenu c) {
        List<Risque> aTraiter = c.risques().stream().filter(r -> !r.getStatut().termine()
                && r.getOptionTraitement() != null && r.getOptionTraitement() != OptionTraitement.ACCEPTER).toList();
        List<List<String>> lignes = aTraiter.stream().map(r -> List.of(r.getReference(), r.getIntitule(),
                texte(r.getProcessusLibelle()), texte(r.getResponsableNom()), libelle(r.getStatut()),
                criticite(c.seuils(), r.coteCourante()), libelle(r.getOptionTraitement()),
                criticite(c.seuils(), r.cote(TypeCotation.CIBLE)), date(r.getDateEcheanceTraitement()),
                RisqueService.traitementEnRetard(r) ? "En retard" : VIDE, r.getPlansSoldes() + "/" + r.getPlansTotal()))
                .toList();
        List<List<String>> sansAction = c.risques().stream().filter(r -> !r.getStatut().termine()
                        && r.getOptionTraitement() != OptionTraitement.ACCEPTER && r.getPlansTotal() == 0
                        && r.getStatut() != StatutRisque.SOUS_SURVEILLANCE && eleveOuCritique(c.seuils(), r.coteCourante()))
                .map(r -> List.of(r.getReference(), r.getIntitule(), texte(r.getProcessusLibelle()),
                        criticite(c.seuils(), r.coteCourante()), libelle(r.getStatut())))
                .toList();
        List<List<String>> acceptes = c.risques().stream().filter(r -> !r.getStatut().termine()
                        && r.getOptionTraitement() == OptionTraitement.ACCEPTER)
                .map(r -> List.of(r.getReference(), r.getIntitule(), criticite(c.seuils(), r.coteCourante()),
                        texte(r.getJustificationTraitement()))).toList();
        return List.of(
                Section.tableau("Traitements engagés (" + lignes.size() + ")",
                        List.of("Référence", "Intitulé", "Processus", "Responsable", "Statut", "Criticité", "Option",
                                "Cible", "Échéance", "Retard", "Actions soldées"),
                        lignes, "Aucun risque à traiter.", List.of(2, 5, 3, 3, 2, 2, 2, 2, 2, 1, 2)),
                Section.tableau("Risques Élevés ou Critiques sans action", List.of("Référence", "Intitulé", "Processus",
                        "Criticité", "Statut"), sansAction, "Aucun : chaque risque Élevé ou Critique à traiter a une action.",
                        List.of(2, 5, 3, 2, 2)),
                Section.tableau("Risques acceptés", List.of("Référence", "Intitulé", "Criticité", "Justification"), acceptes,
                        "Aucun risque accepté.", List.of(2, 4, 2, 5)));
    }

    private static List<Section> evaluation(Contenu c) {
        List<List<String>> cotations = c.risques().stream().map(r -> {
            List<MoyenMaitrise> moyens = c.moyens().getOrDefault(r.getId(), List.of());
            long efficaces = moyens.stream().filter(m -> m.getEfficacite() == EfficaciteMoyen.EFFICACE).count();
            return List.of(r.getReference(), r.getIntitule(), axes(r.cote(TypeCotation.BRUTE)),
                    criticite(c.seuils(), r.cote(TypeCotation.BRUTE)), axes(r.cote(TypeCotation.ACTUELLE)),
                    criticite(c.seuils(), r.cote(TypeCotation.ACTUELLE)), axes(r.cote(TypeCotation.CIBLE)),
                    criticite(c.seuils(), r.cote(TypeCotation.CIBLE)), moyens.size() + " dont " + efficaces + " efficace"
                            + (efficaces > 1 ? "s" : ""));
        }).toList();
        List<List<String>> moyens = new ArrayList<>();
        for (Risque r : c.risques()) {
            for (MoyenMaitrise m : c.moyens().getOrDefault(r.getId(), List.of())) {
                moyens.add(List.of(r.getReference(), m.getIntitule(), libelle(m.getType()), libelle(m.getEfficacite()),
                        texte(m.getDocumentReference())));
            }
        }
        return List.of(
                Section.tableau("Cotations (" + cotations.size() + " risques) — règle : "
                                + c.seuils().getRegleCalcul().libelle().toLowerCase(),
                        List.of("Référence", "Intitulé", "Brute P×G", "Brute", "Actuelle P×G", "Actuelle", "Cible P×G",
                                "Cible", "Moyens de maîtrise"),
                        cotations, "Aucun risque ne correspond aux filtres.", List.of(2, 5, 2, 2, 2, 2, 2, 2, 2)),
                Section.tableau("Moyens de maîtrise existants", List.of("Risque", "Moyen", "Type", "Efficacité", "Document"),
                        moyens, "Aucun moyen de maîtrise recensé.", List.of(2, 5, 3, 2, 2)));
    }

    private static Section parProcessus(Contenu c) {
        Map<UUID, List<Risque>> parProcessus = new java.util.LinkedHashMap<>();
        c.risques().stream().filter(r -> !r.getStatut().termine())
                .forEach(r -> parProcessus.computeIfAbsent(r.getProcessusId(), k -> new ArrayList<>()).add(r));
        List<List<String>> lignes = new ArrayList<>();
        parProcessus.forEach((id, risques) -> {
            int[] parNiveau = new int[NiveauCriticite.values().length];
            int hors = 0;
            int nonCotes = 0;
            for (Risque r : risques) {
                Evaluation e = c.seuils().evaluer(r.coteCourante());
                if (e == null) {
                    nonCotes++;
                    continue;
                }
                parNiveau[e.niveau().ordinal()]++;
                hors += e.horsAppetence() ? 1 : 0;
            }
            lignes.add(List.of(texte(risques.get(0).getProcessusLibelle()), String.valueOf(parNiveau[0]),
                    String.valueOf(parNiveau[1]), String.valueOf(parNiveau[2]), String.valueOf(parNiveau[3]),
                    String.valueOf(nonCotes), String.valueOf(hors),
                    String.valueOf(risques.stream().filter(RisqueService::traitementEnRetard).count()),
                    String.valueOf(risques.size())));
        });
        return Section.tableau("Risques en cours par processus", List.of("Processus", "Faible", "Modéré", "Élevé", "Critique",
                "Non cotés", "Hors appétence", "Traitements en retard", "Total"), lignes, "Aucun risque en cours.",
                List.of(5, 1, 1, 1, 1, 1, 2, 2, 1));
    }

    private static List<Section> revueDeDirection(Contenu c) {
        TableauDeBordRisquesDto s = c.synthese();
        List<Section> sections = new ArrayList<>();
        sections.add(Section.texte("1. Synthèse chiffrée",
                s.risquesEnCours() + " risques en cours, dont " + s.parNiveau().get("CRITIQUE") + " critiques et "
                        + s.parNiveau().get("ELEVE") + " élevés ; " + s.horsAppetence() + " hors appétence.",
                s.traitementsEnRetard() + " traitement(s) en retard, " + s.revuesEchues() + " revue(s) échue(s), "
                        + s.elevesSansAction() + " risque(s) élevé(s) ou critique(s) sans action.",
                "Actions : " + s.actionsSoldees() + " soldée(s) sur " + s.actionsTotal()
                        + (s.tauxRealisation() == null ? "" : " (" + s.tauxRealisation() + " %)") + ".",
                s.remonteesAQualifier() + " remontée(s) de non-conformité à qualifier, " + s.alertesOuvertes()
                        + " alerte(s) de surveillance ouverte(s)."));

        List<List<String>> aArbitrer = c.risques().stream().filter(r -> !r.getStatut().termine())
                .filter(r -> {
                    Evaluation e = c.seuils().evaluer(r.coteCourante());
                    return e != null && e.horsAppetence();
                })
                .map(r -> List.of(r.getReference(), r.getIntitule(), texte(r.getProcessusLibelle()),
                        criticite(c.seuils(), r.coteCourante()), libelle(r.getStatut()), libelle(r.getOptionTraitement())))
                .toList();
        sections.add(Section.tableau("2. Risques à arbitrer : hors appétence", List.of("Référence", "Intitulé", "Processus",
                "Criticité", "Statut", "Option"), aArbitrer, "Aucun risque hors appétence.", List.of(2, 5, 3, 2, 2, 2)));

        long nouveaux = c.risques().stream().filter(r -> r.getCreatedAt() != null
                && dans(r.getCreatedAt().toLocalDate(), c.du(), c.au())).count();
        long clos = c.risques().stream().filter(r -> r.getStatut() == StatutRisque.CLOS && r.getUpdateAt() != null
                && dans(r.getUpdateAt().toLocalDate(), c.du(), c.au())).count();
        List<List<String>> evolution = new ArrayList<>();
        for (NiveauCriticite n : NiveauCriticite.values()) {
            long brute = c.risques().stream().filter(r -> !r.getStatut().termine())
                    .filter(r -> niveau(c.seuils(), r.cote(TypeCotation.BRUTE)) == n).count();
            long courante = c.risques().stream().filter(r -> !r.getStatut().termine())
                    .filter(r -> niveau(c.seuils(), r.coteCourante()) == n).count();
            evolution.add(List.of(n.libelle(), String.valueOf(brute), String.valueOf(courante),
                    String.valueOf(courante - brute)));
        }
        sections.add(Section.texte("3. Évolution sur la période",
                nouveaux + " risque(s) identifié(s) et " + clos + " risque(s) clos entre le " + c.du().format(JOUR)
                        + " et le " + c.au().format(JOUR) + ".",
                "Le tableau suivant compare, pour les risques en cours, le niveau inhérent (brut) au niveau courant : "
                        + "l'écart mesure l'effet des moyens de maîtrise et du traitement."));
        sections.add(new Section("Niveau inhérent et niveau courant", List.of(),
                new ModeleDeDocument.Tableau(List.of("Niveau", "Brut", "Courant", "Écart"), evolution)));

        sections.add(Section.texte("4. Efficacité des actions",
                "Taux de réalisation : " + (s.tauxRealisation() == null ? "aucune action engagée" : s.tauxRealisation() + " %")
                        + " (" + s.actionsSoldees() + "/" + s.actionsTotal() + ").",
                "Cible atteinte pour " + s.ciblesAtteintes() + " risque(s) sur " + s.avecCible() + " ayant une cible.",
                s.traitementsEnRetard() + " traitement(s) dépasse(nt) son échéance."));

        List<Opportunite> exploitees = c.opportunites().stream()
                .filter(o -> o.getStatut() == StatutOpportunite.REALISEE || o.getStatut() == StatutOpportunite.EN_CONCRETISATION)
                .toList();
        sections.add(opportunites("5. Opportunités exploitées ou en concrétisation", exploitees));
        return sections;
    }

    private static boolean dans(LocalDate jour, LocalDate du, LocalDate au) {
        return !jour.isBefore(du) && !jour.isAfter(au);
    }

    private static NiveauCriticite niveau(ReglagesRisques seuils, CoteDuRisque cote) {
        Evaluation e = seuils.evaluer(cote);
        return e == null ? null : e.niveau();
    }

    private static boolean eleveOuCritique(ReglagesRisques seuils, CoteDuRisque cote) {
        NiveauCriticite n = niveau(seuils, cote);
        return n != null && n.ordinal() >= NiveauCriticite.ELEVE.ordinal();
    }

    private static String criticite(ReglagesRisques seuils, CoteDuRisque cote) {
        Evaluation e = seuils.evaluer(cote);
        return e == null ? VIDE : e.score() + " · " + e.niveau().libelle();
    }

    private static String appetence(ReglagesRisques seuils, CoteDuRisque cote) {
        Evaluation e = seuils.evaluer(cote);
        return e == null ? VIDE : e.horsAppetence() ? "Hors appétence" : "Dans l'appétence";
    }

    private static String axes(CoteDuRisque cote) {
        if (cote == null || cote.probabilite() == null || cote.gravite() == null) {
            return VIDE;
        }
        return "P" + cote.probabilite() + " × G" + cote.gravite() + (cote.maitrise() == null ? "" : " · M" + cote.maitrise());
    }

    private static String benefice(Opportunite o) {
        if (o.getValeurBase() == null && o.getValeurActuelle() == null && o.getValeurCible() == null) {
            return VIDE;
        }
        String unite = o.getUnite() == null ? "" : " " + o.getUnite();
        return nombre(o.getValeurBase()) + " → " + nombre(o.getValeurActuelle()) + " / " + nombre(o.getValeurCible()) + unite;
    }

    private static String nombre(BigDecimal valeur) {
        return valeur == null ? VIDE : valeur.stripTrailingZeros().toPlainString();
    }

    private static String libelle(Libelle valeur) {
        return valeur == null ? VIDE : valeur.libelle();
    }

    private static String date(LocalDate jour) {
        return jour == null ? VIDE : jour.format(JOUR);
    }

    private static String texte(String valeur) {
        return valeur == null || valeur.isBlank() ? VIDE : valeur;
    }

    static String nomDuFichier(TypeRapport rapport, LocalDate jour, String extension) {
        String brut = rapport.libelle() + "_" + jour;
        String sansAccents = java.text.Normalizer.normalize(brut, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return Objects.requireNonNull(sansAccents).replaceAll("[^A-Za-z0-9_-]+", "-").replaceAll("-{2,}", "-")
                + "." + extension;
    }
}
