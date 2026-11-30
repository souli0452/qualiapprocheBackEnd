package com.qualiapproche.planification.pilotage.export;

import com.qualiapproche.planification.pilotage.export.ModeleRapport.Zone;
import com.qualiapproche.planification.pilotage.maitrise.MaitriseDto;
import com.qualiapproche.planification.pilotage.maitrise.OngletDto;
import com.qualiapproche.planification.pilotage.tableaudebord.StatutDto;
import com.qualiapproche.planification.pilotage.tableaudebord.TableauDeBordDto;
import com.qualiapproche.storage.ModeleDeDocument;
import com.qualiapproche.storage.ModeleDeDocument.Section;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Le tableau de bord mis en document (UC-07) : les zones que le contenu choisi retient, avec les
 * données de la période affichée. Le rendu PDF ou Word est celui de lib-storage ; les graphiques de
 * la zone Z6 y deviennent des tableaux de valeurs.
 */
final class DocumentDuTableauDeBord {

    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String VIDE = "—";

    private DocumentDuTableauDeBord() {
    }

    static ModeleDeDocument composer(TableauDeBordDto t, MaitriseDto maitrise, ModeleRapport modele,
                                     ModeleDeDocument.EnTete enTete, LocalDate genereLe) {
        List<Section> sections = new ArrayList<>();
        if (modele.contient(Zone.Z1)) {
            sections.add(Section.texte("Identification et indice de performance",
                    "Processus : " + t.processus().libelleLong() + " (" + t.processus().libelleCourt() + ")"
                            + (t.processus().typeProcessusLibelle() == null ? "" : " — " + t.processus().typeProcessusLibelle()),
                    "Période de suivi : " + t.fenetre().libelle() + " (" + t.exerciceLibelle() + ")",
                    t.indice() == null
                            ? "Indice de performance : non publié — mesure partielle (couverture " + nombre(t.couverturePct())
                            + " %, minimum " + t.couvertureMinimalePct() + " %)."
                            : "Indice de performance : " + nombre(t.indice()) + " / 100 — couverture " + nombre(t.couverturePct()) + " %."));
        }
        if (modele.contient(Zone.Z2)) {
            TableauDeBordDto.Synthese s = t.synthese();
            sections.add(Section.tableau("Synthèse", List.of("Repère", "Valeur"), List.of(
                    List.of("Objectifs atteints", s.nbObjectifsAtteints() + " / " + s.nbObjectifs()),
                    List.of("Indicateurs dans la cible", s.nbIndicateursAtteints() + " / " + s.nbIndicateurs()),
                    List.of("Mesures en retard", String.valueOf(s.nbMesuresEnRetard()))), VIDE));
        }
        if (modele.contient(Zone.Z3)) {
            sections.add(Section.tableau("Alertes de pilotage", List.of("Niveau", "Règle", "Alerte"),
                    lignes(t.alertes(), a -> List.of(texte(a.niveauLibelle()), texte(a.regle()), texte(a.message()))),
                    "Aucune alerte active.", List.of(15, 10, 75)));
        }
        if (modele.contient(Zone.Z4)) {
            sections.add(Section.tableau("Objectifs", List.of("Code", "Objectif", "État", "Score"),
                    lignes(t.objectifs(), o -> List.of(o.code(), o.intitule(),
                            statut(o.statut()) + (o.mesurePartielle() ? " (partiel)" : ""), nombre(o.score()))),
                    "Aucun objectif sur cette période.", List.of(15, 55, 18, 12)));
        }
        if (modele.contient(Zone.Z5)) {
            sections.add(Section.tableau("Indicateurs", List.of("Code", "Indicateur", "Période", "Cible", "Résultat", "Écart",
                            "Taux", "Statut"),
                    lignes(t.indicateurs(), i -> List.of(i.code(), i.intitule(), texte(i.periodeLibelle()),
                            mesure(i.cible(), i.uniteSymbole()), mesure(i.valeur(), i.uniteSymbole()),
                            nombre(i.ecart()), i.tauxAtteinte() == null ? VIDE : nombre(i.tauxAtteinte()) + " %", statut(i.statut()))),
                    "Aucun indicateur attendu sur cette période.", List.of(11, 29, 11, 9, 10, 9, 9, 12)));
        }
        if (modele.contient(Zone.Z6)) {
            sections.add(Section.tableau("Évolution de l'indice", List.of("Mois", "Indice", "Couverture"),
                    lignes(t.courbeIndice(), p -> List.of(p.libelle(), nombre(p.indice()), nombre(p.couverturePct()) + " %")),
                    "Aucune période terminée."));
            List<List<String>> valeurs = new ArrayList<>();
            t.series().forEach(serie -> serie.points().forEach(p ->
                    valeurs.add(List.of(serie.code(), p.fin().format(JOUR), nombre(p.valeur()), texte(p.statut())))));
            sections.add(Section.tableau("Valeurs validées des indicateurs", List.of("Indicateur", "Fin de période", "Valeur", "Statut"),
                    valeurs, "Aucune valeur validée."));
        }
        if (modele.contient(Zone.Z7) && maitrise != null) {
            sections.add(onglet("Plans d'action", maitrise.plansAction(), List.of("NC", "Action", "Responsable", "Échéance", "Statut"),
                    p -> List.of(texte(p.numeroNc()), texte(p.action()), texte(p.responsableNom()), date(p.dateEcheance()), texte(p.statut()))));
            sections.add(onglet("Non-conformités", maitrise.nonConformites(), List.of("Numéro", "Gravité", "Étape", "Déclarée le"),
                    n -> List.of(texte(n.numeroReference()), texte(n.niveauLibelle()), texte(n.etape()), date(n.dateDeclaration()))));
            sections.add(onglet("Audits", maitrise.audits(), List.of("Référence", "Type", "Début prévu", "Statut"),
                    a -> List.of(texte(a.reference()), texte(a.typeLibelle()), date(a.dateDebutPrevue()),
                            texte(a.statut()) + (a.enRetard() ? " (en retard)" : ""))));
            sections.add(onglet("Demandes documentaires", maitrise.documents(), List.of("Document", "Demande", "État", "Demandeur"),
                    d -> List.of(texte(d.documentNumero()), texte(d.type()), texte(d.etat()), texte(d.demandeurNom()))));
        }
        return new ModeleDeDocument("Tableau de bord du processus", t.processus().libelleCourt() + " — " + t.fenetre().libelle(),
                modele.libelle() + " — généré le " + genereLe.format(JOUR), sections,
                "Seuls les résultats validés entrent dans les calculs. Document généré par QUALI-SIRA.", enTete, null);
    }

    private static <T> Section onglet(String titre, OngletDto<T> onglet, List<String> entetes, Function<T, List<String>> ligne) {
        if (onglet == null || !onglet.disponible()) {
            return Section.texte(titre, "Données momentanément indisponibles.");
        }
        return Section.tableau(titre, entetes, lignes(onglet.elements(), ligne), "Aucun élément.");
    }

    private static <T> List<List<String>> lignes(List<T> elements, Function<T, List<String>> ligne) {
        return elements == null ? List.of() : elements.stream().map(ligne).toList();
    }

    private static String statut(StatutDto s) {
        return s == null || s.libelle() == null ? VIDE : s.libelle();
    }

    private static String nombre(BigDecimal valeur) {
        return valeur == null ? VIDE : valeur.stripTrailingZeros().toPlainString();
    }

    private static String mesure(BigDecimal valeur, String symbole) {
        return valeur == null ? VIDE : nombre(valeur) + (symbole == null ? "" : " " + symbole);
    }

    private static String date(LocalDate date) {
        return date == null ? VIDE : date.format(JOUR);
    }

    private static String texte(String valeur) {
        return valeur == null || valeur.isBlank() ? VIDE : valeur;
    }
}
