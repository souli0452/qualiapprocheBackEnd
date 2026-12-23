package com.qualiapproche.referentiel.config;

import com.qualiapproche.common.utils.ClesReglages;
import com.qualiapproche.referentiel.entities.Parametre;
import com.qualiapproche.referentiel.entities.TypeParametre;
import com.qualiapproche.referentiel.repository.ParametreRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Réglages que l'application sait utiliser, semés vides au premier démarrage.
 *
 * <p>Semer les <b>clés</b> et non les valeurs : ce sont les clés que le code cite — le pied de page
 * des courriels demande {@code CONTACT_EMAIL} — et l'administrateur ne peut pas les deviner. Il les
 * trouve donc dans son écran, avec leur intitulé et leur usage, et n'a qu'à les renseigner.</p>
 *
 * <p>Les valeurs restent vides : inventer un téléphone ou une adresse ferait figurer une donnée
 * fausse au bas de courriels envoyés à l'extérieur. Un réglage vide est simplement ignoré par ce qui
 * le lit.</p>
 *
 * <p>Le responsable qualité ne fait pas exception : son nom et son courriel sont semés vides comme le
 * reste. Le super administrateur les saisit au lancement, et l'écran l'y contraint — l'adresse
 * commande la mise en copie des courriels de non-conformité, aussi son absence ne peut pas passer
 * inaperçue.</p>
 *
 * <p>Idempotent : chaque clé absente est créée, celles qui existent ne sont pas touchées — un
 * redémarrage n'écrase jamais ce que l'organisation a saisi.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ParametresLivres {

    private record Livre(String cle, String libelle, String description, TypeParametre type,
                        boolean lisibleSansHabilitation) { }

    /**
     * Les réglages dont le code se sert aujourd'hui.
     *
     * <p>« Lisible sans habilitation » désigne ce qu'un service peut demander <b>hors de toute
     * requête utilisateur</b> : composer le pied d'un courriel ou en calculer la copie se fait après
     * commit, sur un fil de fond, où aucune permission ne circule. Ce qui n'est lu que depuis l'écran
     * d'administration n'a pas à y figurer.</p>
     */
    private static final List<Livre> LIVRES = List.of(
            new Livre(ClesReglages.ORGANISATION_NOM, "Nom de l'organisation",
                    "Affiché au bas des courriels et sur les documents édités.",
                    TypeParametre.TEXTE, true),
            new Livre(ClesReglages.CONTACT_EMAIL, "Courriel de contact",
                    "Adresse à laquelle un destinataire de courriel peut répondre ou demander de l'aide.",
                    TypeParametre.COURRIEL, true),
            new Livre(ClesReglages.CONTACT_TELEPHONE, "Téléphone de contact",
                    "Numéro affiché au bas des courriels.", TypeParametre.TELEPHONE, true),
            new Livre(ClesReglages.ADRESSE_POSTALE, "Adresse postale",
                    "Adresse de l'organisation, affichée au bas des courriels.",
                    TypeParametre.ADRESSE, true),
            new Livre(ClesReglages.SITE_WEB, "Site web",
                    "Adresse du site institutionnel, affichée au bas des courriels.",
                    TypeParametre.URL, true),
            new Livre(ClesReglages.LOGO_URL, "Logo",
                    "Adresse de l'image du logo. Doit être accessible depuis l'extérieur pour "
                            + "s'afficher dans un courriel : une image servie derrière une "
                            + "authentification apparaîtra vide chez le destinataire.",
                    TypeParametre.IMAGE, true),
            new Livre(ClesReglages.RESPONSABLE_QUALITE_NOM, "Nom du responsable qualité",
                    "Nom complet du responsable qualité de l'organisation.",
                    TypeParametre.TEXTE, true),
            new Livre(ClesReglages.RESPONSABLE_QUALITE_EMAIL, "Courriel du responsable qualité",
                    "Mis en copie des courriels d'imputation de non-conformité. Laissé vide, "
                            + "le message part sans copie.",
                    TypeParametre.COURRIEL, true),
            new Livre(ClesReglages.RAPPEL_ECHEANCE_JOURS, "Rappel avant échéance (jours)",
                    "Nombre de jours avant l'échéance d'un plan d'action à partir duquel le "
                            + "responsable est relancé. Vide, deux jours s'appliquent.",
                    TypeParametre.NOMBRE, true),
            // Tâches planifiées. Semées vides comme le reste : une valeur posée d'office l'emporterait
            // sur la configuration du service, et rallumerait des relances qu'elle a coupées.
            new Livre(ClesReglages.RISQUES_DELAIS_HEURE, "Risques : heure des relances de délai",
                    "Relance quotidienne des traitements à échéance. Format HH:mm. Vide, 06:15 s'applique.",
                    TypeParametre.TEXTE, true),
            new Livre(ClesReglages.RISQUES_REVUES_HEURE, "Risques : heure des revues échues",
                    "Réouverture quotidienne des risques à revoir. Format HH:mm. Vide, 06:30 s'applique.",
                    TypeParametre.TEXTE, true),
            new Livre(ClesReglages.RISQUES_MESURES_HEURE, "Risques : heure des rappels de mesure",
                    "Rappel quotidien des mesures d'indicateurs (KRI) dues. Format HH:mm. Vide, 07:00 s'applique.",
                    TypeParametre.TEXTE, true),
            new Livre(ClesReglages.OPPORTUNITES_REEXAMENS_HEURE, "Opportunités : heure des réexamens",
                    "Reprise quotidienne des opportunités à réexaminer. Format HH:mm. Vide, 06:40 s'applique.",
                    TypeParametre.TEXTE, true),
            new Livre(ClesReglages.REMONTEES_HORS_DELAI_HEURE, "Remontées : heure des alertes de retard",
                    "Alerte quotidienne sur les remontées à qualifier. Format HH:mm. Vide, 07:00 s'applique.",
                    TypeParametre.TEXTE, true),
            new Livre(ClesReglages.WORKFLOW_RELANCES_ACTIF, "Relances des étapes : actives",
                    "OUI ou NON. Vide, les relances sont actives.",
                    TypeParametre.TEXTE, true),
            new Livre(ClesReglages.WORKFLOW_RELANCES_HEURE, "Relances des étapes : heure",
                    "Relance quotidienne des étapes en retard. Format HH:mm. Vide, 06:15 s'applique.",
                    TypeParametre.TEXTE, true),
            new Livre(ClesReglages.WORKFLOW_RELANCES_FUSEAU, "Relances des étapes : fuseau horaire",
                    "Fuseau de l'heure des relances d'étape. Vide, Africa/Ouagadougou s'applique.",
                    TypeParametre.TEXTE, true),
            new Livre(ClesReglages.WORKFLOW_RELANCE_R1_JOURS, "Première relance (jours)",
                    "Jours avant l'échéance de l'étape. Vide, 2 s'applique.",
                    TypeParametre.NOMBRE, true),
            new Livre(ClesReglages.WORKFLOW_RELANCE_R2_JOURS, "Deuxième relance (jours)",
                    "Jours après l'échéance de l'étape. Vide, 0 : le jour même.",
                    TypeParametre.NOMBRE, true),
            new Livre(ClesReglages.WORKFLOW_ESCALADE_JOURS, "Escalade (jours)",
                    "Jours après l'échéance de l'étape avant d'alerter le rôle d'escalade. Vide, 0 : le jour même.",
                    TypeParametre.NOMBRE, true)
    );

    private final ParametreRepository repository;

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void semer() {
        int crees = 0;
        for (Livre livre : LIVRES) {
            if (repository.existsByCle(livre.cle())) {
                continue;
            }
            repository.save(Parametre.builder()
                    .cle(livre.cle())
                    .libelle(livre.libelle())
                    .description(livre.description())
                    .type(livre.type())
                    .lisibleSansHabilitation(livre.lisibleSansHabilitation())
                    .build());
            crees++;
        }
        if (crees > 0) {
            log.info("{} réglage(s) d'organisation créé(s), sans valeur : à renseigner depuis l'écran "
                    + "de configuration. Un réglage vide n'apparaît nulle part.", crees);
        }
    }
}
