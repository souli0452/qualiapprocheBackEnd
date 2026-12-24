package com.qualiapproche.contexte.service;

import com.qualiapproche.contexte.dto.ContenuSynthese;
import com.qualiapproche.contexte.dto.ElementLieDto;
import com.qualiapproche.contexte.dto.EnjeuDto;
import com.qualiapproche.contexte.dto.EnjeuResumeDto;
import com.qualiapproche.contexte.dto.EvaluationDto;
import com.qualiapproche.contexte.dto.LiensRisquesDto;
import com.qualiapproche.contexte.dto.PlanTraitementDto;
import com.qualiapproche.contexte.dto.ReleveDto;
import com.qualiapproche.contexte.dto.RepereDto;
import com.qualiapproche.contexte.dto.RevueDto;
import com.qualiapproche.contexte.dto.TableauDirectionDto;
import com.qualiapproche.contexte.dto.TableauPiloteDto;
import com.qualiapproche.contexte.entities.ActionEnjeu;
import com.qualiapproche.contexte.entities.Categorie;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.StructureConcernee;
import com.qualiapproche.contexte.entities.Synthese;
import com.qualiapproche.storage.ModeleDeDocument.EnTete;
import com.qualiapproche.storage.ModeleDeDocument.Section;
import com.qualiapproche.storage.ModeleDeDocument;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

/** Ce que disent les documents du module, indépendamment de leur format. */
final class DocumentsDesEnjeux {

    private static final String AUCUN = "Aucun.";

    private DocumentsDesEnjeux() {
    }

    static ModeleDeDocument registre(List<Enjeu> enjeux, Map<UUID, Categorie> categories, Map<UUID, List<ElementLieDto>> liens,
                                     boolean complet, List<Section> parametres, EnTete enTete) {
        List<Section> sections = new ArrayList<>();
        sections.add(complet ? tousLesChamps(enjeux, categories, liens) : Section.tableau("Registre",
                List.of("Référence", "Intitulé", "Type", "Catégorie", "Processus", "Pertinence", "Priorité", "Statut", "Responsable",
                        "Prochaine revue"),
                enjeux.stream().map(e -> Texte.ligne(e.getReference(), e.getIntitule(), e.getType(), nom(categories, e.getCategorieId()),
                        noms(e.getProcessus()), e.getNiveauPertinence(), e.getPriorite(), statut(e), e.getResponsableNom(),
                        e.getDateProchaineRevue())).toList(),
                AUCUN, List.of(3, 6, 2, 3, 4, 3, 2, 3, 3, 3)));
        sections.addAll(parametres);
        return new ModeleDeDocument("REGISTRE DES ENJEUX", "Registre", "Enjeux internes et externes (ISO 9001 §4.1)", sections,
                MiseEnPage.mentions(), enTete, null);
    }

    private static Section tousLesChamps(List<Enjeu> enjeux, Map<UUID, Categorie> categories, Map<UUID, List<ElementLieDto>> liens) {
        return Section.tableau("Registre",
                List.of("Référence", "Intitulé", "Description", "Type", "Catégorie", "Sous-catégorie", "Influence", "Origine",
                        "Identifié le", "Horizon", "Tendance", "Lié au climat", "Influence potentielle", "Entités", "Processus",
                        "Pertinence", "Score", "Justification", "Priorité", "Responsable", "Surveillance", "Modalités de surveillance",
                        "Fréquence (mois)", "Dernière revue", "Prochaine revue", "Statut", "Archivé", "Risques et opportunités"),
                enjeux.stream().map(e -> Texte.ligne(e.getReference(), e.getIntitule(), e.getDescription(), e.getType(),
                        nom(categories, e.getCategorieId()), nom(categories, e.getSousCategorieId()), e.getSens(), e.getOrigine(),
                        e.getDateIdentification(), e.getHorizon(), e.getTendance(), e.getLieClimat(), e.getInfluence(), noms(e.getEntites()),
                        noms(e.getProcessus()), e.getNiveauPertinence(), e.getScore(), e.getJustification(), e.getPriorite(),
                        e.getResponsableNom(), e.getSurveillantNom(), e.getModalitesSurveillance(), e.getFrequenceMois(),
                        e.getDateDerniereRevue(), e.getDateProchaineRevue(), e.getStatut(), e.isArchive(),
                        liens == null ? "Module Risques indisponible" : liens.getOrDefault(e.getId(), List.of()).stream()
                                .map(ElementLieDto::reference).collect(Collectors.joining(", ")))).toList(), AUCUN);
    }

    /** La dernière feuille d'un export : sans elle, rien ne dit ce que la liste laisse de côté. */
    static Section parametres(Map<String, String> filtres, int lignes, String auteur) {
        List<List<String>> valeurs = new ArrayList<>();
        valeurs.add(Texte.ligne("Date de l'export", LocalDate.now()));
        valeurs.add(Texte.ligne("Auteur", auteur));
        valeurs.add(Texte.ligne("Lignes", lignes));
        filtres.forEach((nom, valeur) -> valeurs.add(Texte.ligne("Filtre : " + nom, valeur)));
        if (filtres.isEmpty()) {
            valeurs.add(Texte.ligne("Filtres", "Aucun"));
        }
        return Section.tableau("Paramètres de l'export", List.of("Paramètre", "Valeur"), valeurs, AUCUN, List.of(1, 3));
    }

    static ModeleDeDocument fiche(EnjeuDto e, List<EvaluationDto> evaluations, PlanTraitementDto plan, List<RevueDto> revues,
                                  List<ReleveDto> releves, LiensRisquesDto liens, EnTete enTete) {
        List<Section> sections = new ArrayList<>();
        sections.add(champs("Identification", "Type", e.type(), "Catégorie", e.categorie() == null ? null : e.categorie().libelle(),
                "Sous-catégorie", e.sousCategorie() == null ? null : e.sousCategorie().libelle(), "Nature de l'influence", e.sens(),
                "Origine", e.origine(), "Identifié le", e.dateIdentification(), "Horizon", e.horizon(), "Tendance", e.tendance(),
                "Lié aux changements climatiques", e.lieClimat(), "Explication du lien climatique", e.lieClimatExplication(),
                "Statut", e.archive() ? "Archivé — " + e.motifArchivage() : e.statutLibelle()));
        sections.add(Section.texte("Description", e.description()));
        sections.add(champs("Portée", "Influence potentielle", e.influence(), "Entités", noms(e.entites()), "Processus", noms(e.processus()),
                "Orientations et résultats attendus", e.reperes().stream().map(RepereDto::libelle).collect(Collectors.joining(", "))));
        sections.add(champs("Pertinence", "Décision", e.niveauPertinence(), "Score", e.score(), "Priorité", e.priorite(),
                "Justification", e.justification()));
        sections.add(champs("Surveillance", "Responsable de l'enjeu", e.responsableNom(), "Responsable de surveillance", e.surveillantNom(),
                "Modalités", e.modalitesSurveillance(), "Fréquence (mois)", e.frequenceMois(), "Dernière revue", e.dateDerniereRevue(),
                "Prochaine revue", e.dateProchaineRevue(), "Évolution constatée", e.evolutionConstatee()));
        if (plan.strategie() != null) {
            sections.add(champs("Plan de traitement", "Stratégie", plan.strategieLibelle(), "Justification", plan.justificationStrategie(),
                    "Objectif", plan.objectif(), "Critère d'efficacité", plan.critereEfficacite(), "Évaluation prévue le",
                    plan.dateEvaluationPrevue(), "Budget estimé", plan.budgetEstime(), "Budget consommé", plan.budgetConsomme()));
            sections.add(Section.tableau("Actions", List.of("N°", "Action", "Responsable", "Échéance", "Statut"),
                    plan.actions().stream().map(a -> Texte.ligne(a.numero(), a.intitule(), a.responsableNom(), a.dateEcheance(),
                            a.statutLibelle())).toList(), "Aucune action.", List.of(2, 5, 3, 2, 2)));
        }
        sections.add(Section.tableau("Risques et opportunités liés", List.of("Référence", "Intitulé", "Relation", "Niveau", "Statut"),
                liens.elements().stream().map(l -> Texte.ligne(l.reference(), l.intitule(), l.natureLibelle(), l.niveau(), l.statut())).toList(),
                liens.disponible() ? AUCUN : liens.message(), List.of(2, 5, 3, 2, 2)));
        sections.add(Section.tableau("Relevés de surveillance", List.of("Date", "Constat", "Tendance", "Par"),
                releves.stream().map(r -> Texte.ligne(r.dateReleve(), r.constat(), r.tendance(), r.auteurNom())).toList(), AUCUN,
                List.of(2, 6, 2, 3)));
        sections.add(Section.tableau("Revues", List.of("Référence", "Ouverte le", "Motif", "Décision", "Close le"),
                revues.stream().map(r -> Texte.ligne(r.reference(), r.dateOuverture(), r.motifOuverture(), r.decisionLibelle(),
                        r.dateCloture())).toList(), "Aucune revue.", List.of(3, 2, 5, 2, 2)));
        sections.add(Section.tableau("Historique des évaluations", List.of("Date", "Décision", "Score", "Priorité", "Justification", "Par"),
                evaluations.stream().map(v -> Texte.ligne(v.date() == null ? null : v.date().toLocalDate(), v.decision(), v.score(),
                        v.priorite(), v.justification(), v.auteurNom())).toList(), "Aucune évaluation.", List.of(2, 2, 1, 2, 5, 2)));
        return new ModeleDeDocument("FICHE D'ENJEU", e.reference(), e.intitule(), sections, MiseEnPage.mentions(), enTete, null);
    }

    static ModeleDeDocument actions(List<ActionEnjeu> actions, Map<UUID, Enjeu> enjeux, Section parametres, EnTete enTete) {
        LocalDate jour = LocalDate.now();
        return new ModeleDeDocument("ACTIONS DES ENJEUX", "Actions", "Plans de traitement (ISO 9001 §6.1, §6.2.2)", List.of(
                Section.tableau("Actions", List.of("N°", "Enjeu", "Action", "Description", "Type", "Processus", "Responsable", "Début",
                                "Échéance", "Réalisée le", "Statut", "En retard", "Avancement (%)", "Budget estimé", "Budget consommé",
                                "Critère d'efficacité", "Constat d'efficacité"),
                        actions.stream().map(a -> Texte.ligne(a.getNumero(), enjeux.get(a.getEnjeuId()).getReference(), a.getIntitule(),
                                a.getDescription(), a.getTypeAction(), a.getProcessusLibelle(), a.getResponsableNom(),
                                a.getDateDebutPrevue(), a.getDateEcheance(), a.getDateRealisation(), a.getStatut().libelle(),
                                a.enRetard(jour), a.getAvancement(), a.getBudgetEstime(), a.getBudgetConsomme(),
                                a.getCritereEfficacite(), a.getConstatEfficacite())).toList(), "Aucune action."),
                parametres), MiseEnPage.mentions(), enTete, null);
    }

    static ModeleDeDocument tableauDirection(TableauDirectionDto t, EnTete enTete) {
        return new ModeleDeDocument("TABLEAU DE BORD DES ENJEUX", "Direction", "Situation au " + Texte.de(LocalDate.now()), List.of(
                champs("Indicateurs", "Enjeux actifs", t.actifs(), "Internes", t.internes(), "Externes", t.externes(),
                        "Pertinents", t.pertinents(), "Part de pertinents", Texte.taux(t.tauxPertinence()),
                        "Prioritaires", t.prioritaires(), "En attente de réévaluation", t.aReevaluer(),
                        "Risques liés", t.risques().disponible() ? t.risques().risques() : LiensAvecLesRisques.INDISPONIBLE,
                        "Opportunités liées", t.risques().disponible() ? t.risques().opportunites() : LiensAvecLesRisques.INDISPONIBLE,
                        "Pertinents sans risque ni opportunité", Texte.taux(t.risques().tauxSansLien()),
                        "Surveillance à jour", Texte.taux(t.surveillance().tauxAJour()),
                        "Relevés des 90 derniers jours", t.surveillance().relevesRecents()),
                champs("Couverture du §4.1", "Déclaration sur le climat en vigueur", t.conformite().climatDeclare(),
                        "Tous les pertinents justifiés", t.conformite().tousJustifies(),
                        "Tous les pertinents surveillés", t.conformite().tousSurveilles(),
                        "Revues en retard de plus de 30 jours", t.conformite().retardsImportants(),
                        "Couverture", t.conformite().score() + " %"),
                champs("Plans de traitement", "Actions", t.actions().total(), "Soldées", t.actions().soldees(),
                        "Taux de réalisation", Texte.taux(t.actions().tauxRealisation()), "En retard", t.actions().enRetard(),
                        "Budget estimé", t.actions().budgetEstime(), "Budget consommé", t.actions().budgetConsomme(),
                        "Évaluations d'efficacité sur 12 mois", t.efficacite().evaluations(),
                        "Plans jugés efficaces", Texte.taux(t.efficacite().taux())),
                Section.tableau("Enjeux pertinents par catégorie", List.of("Catégorie", "Nombre"),
                        t.parCategorie().stream().map(c -> Texte.ligne(c.libelle(), c.nombre())).toList(), AUCUN, List.of(4, 1)),
                Section.tableau("Évolution sur douze mois", List.of("Mois", "Créés", "Devenus pertinents", "Devenus non pertinents", "Archivés"),
                        t.evolution().stream().map(m -> Texte.ligne(m.mois(), m.crees(), m.devenusPertinents(), m.devenusNonPertinents(),
                                m.archives())).toList(), AUCUN)),
                MiseEnPage.mentions(), enTete, null);
    }

    static ModeleDeDocument tableauPilote(TableauPiloteDto t, EnTete enTete) {
        return new ModeleDeDocument("TABLEAU DE BORD DES ENJEUX", "Pilote", "Situation au " + Texte.de(LocalDate.now()), List.of(
                resumes("Enjeux suivis", t.enjeux()), resumes("À mettre à jour", t.aMettreAJour()),
                resumes("Revues à venir ou échues", t.revuesProches()),
                Section.tableau("Risques et opportunités", List.of("Enjeu", "Référence", "Intitulé", "Niveau", "Statut"),
                        t.risquesEtOpportunites().stream().map(l -> Texte.ligne(l.enjeuReference(), l.element().reference(),
                                l.element().intitule(), l.element().niveau(), l.element().statut())).toList(),
                        t.risquesDisponibles() ? AUCUN : LiensAvecLesRisques.INDISPONIBLE, List.of(2, 2, 5, 2, 2)),
                Section.tableau("Actions en cours", List.of("N°", "Enjeu", "Action", "Responsable", "Échéance", "Statut", "En retard"),
                        t.actionsOuvertes().stream().map(a -> Texte.ligne(a.numero(), a.enjeuReference(), a.intitule(), a.responsableNom(),
                                a.dateEcheance(), a.statut(), a.enRetard())).toList(), "Aucune action en cours.", List.of(2, 2, 4, 3, 2, 2, 1))),
                MiseEnPage.mentions(), enTete, null);
    }

    static ModeleDeDocument synthese(Synthese s, ContenuSynthese c, EnTete enTete) {
        List<Section> sections = new ArrayList<>();
        sections.add(Section.texte("Commentaire du responsable qualité", c.commentaire()));
        sections.add(lignes("Nouveaux enjeux", c.nouveaux(), "Validé le"));
        sections.add(Section.tableau("Changements de pertinence ou de priorité", List.of("Référence", "Intitulé", "Objet", "Avant", "Après", "Le"),
                c.changements().stream().map(x -> Texte.ligne(x.reference(), x.intitule(), x.objet(), x.avant(), x.apres(), x.date())).toList(),
                AUCUN, List.of(3, 5, 2, 2, 2, 2)));
        sections.add(Section.tableau("Enjeux archivés", List.of("Référence", "Intitulé", "Motif", "Le"),
                c.archives().stream().map(x -> Texte.ligne(x.reference(), x.intitule(), x.detail(), x.date())).toList(), AUCUN, List.of(3, 5, 5, 2)));
        sections.add(lignes("Revues en retard", c.revuesEnRetard(), "Prévue le"));
        ContenuSynthese.Climat climat = c.climat();
        sections.add(climat == null ? Section.texte("Changements climatiques (§4.1)", "Aucune déclaration en vigueur.")
                : champs("Changements climatiques (§4.1)", "Déclaration", climat.reference(), "Décision", climat.decision(),
                        "Justification", climat.justification(), "Validée le", climat.dateDecision(), "Réexamen le", climat.dateReexamen()));
        sections.add(Section.tableau("Enjeux prioritaires", List.of("Référence", "Intitulé", "Statut", "Responsable", "Risques et opportunités"),
                c.prioritaires().stream().map(p -> Texte.ligne(p.reference(), p.intitule(), p.statut(), p.responsable(),
                        String.join(" ; ", p.elementsLies()))).toList(), AUCUN, List.of(3, 5, 2, 3, 5)));
        ContenuSynthese.Plans plans = c.plans();
        sections.add(champs("Plans de traitement (§9.3.2 c)", "Actions", plans.actions(), "Soldées", plans.soldees(), "En retard", plans.enRetard(),
                "Budget estimé", plans.budgetEstime(), "Budget consommé", plans.budgetConsomme()));
        sections.add(Section.tableau("Efficacité des plans évalués", List.of("Enjeu", "Résultat", "Constat", "Le"),
                plans.evaluations().stream().map(v -> Texte.ligne(v.reference(), v.resultat(), v.constat(), v.date())).toList(),
                "Aucune évaluation sur la période.", List.of(3, 3, 6, 2)));
        // La date et l'auteur sont ceux de la synthèse, non ceux de l'édition : le document ne change pas d'une fois à l'autre.
        return new ModeleDeDocument("SYNTHÈSE DES ENJEUX", s.getReference(),
                "Revue de direction — du " + Texte.de(c.du()) + " au " + Texte.de(c.au()), sections,
                "Figée le " + Texte.de(s.getCreatedAt().toLocalDate())
                        + (s.getCurrentUserfullName() == null ? "" : " par " + s.getCurrentUserfullName()),
                enTete, null);
    }

    private static Section lignes(String titre, List<ContenuSynthese.Ligne> lignes, String date) {
        return Section.tableau(titre, List.of("Référence", "Intitulé", "Type", "Pertinence", "Priorité", date),
                lignes.stream().map(x -> Texte.ligne(x.reference(), x.intitule(), x.type(), x.pertinence(), x.priorite(), x.date())).toList(),
                AUCUN, List.of(3, 6, 2, 3, 2, 2));
    }

    private static Section resumes(String titre, List<EnjeuResumeDto> enjeux) {
        return Section.tableau(titre, List.of("Référence", "Intitulé", "Priorité", "Statut", "Responsable", "Prochaine revue"),
                enjeux.stream().map(e -> Texte.ligne(e.reference(), e.intitule(), e.priorite(), e.statutLibelle(), e.responsableNom(),
                        e.dateProchaineRevue())).toList(), AUCUN, List.of(3, 6, 2, 3, 3, 3));
    }

    /** Un tableau de couples libellé, valeur ; ceux sans valeur ne s'écrivent pas. */
    private static Section champs(String titre, Object... couples) {
        List<List<String>> lignes = new ArrayList<>();
        for (int i = 0; i < couples.length; i += 2) {
            String valeur = Texte.de(couples[i + 1]);
            if (!valeur.isBlank()) {
                lignes.add(List.of(couples[i].toString(), valeur));
            }
        }
        return Section.tableau(titre, List.of("Rubrique", "Valeur"), lignes, "—", List.of(2, 5));
    }

    private static String statut(Enjeu e) {
        return e.isArchive() ? "Archivé" : e.getStatut().libelle();
    }

    private static String nom(Map<UUID, Categorie> categories, UUID id) {
        return id == null || !categories.containsKey(id) ? null : categories.get(id).getLibelle();
    }

    private static String noms(Collection<StructureConcernee> structures) {
        return structures.stream().map(StructureConcernee::libelle).filter(Objects::nonNull).sorted().collect(Collectors.joining(", "));
    }
}
