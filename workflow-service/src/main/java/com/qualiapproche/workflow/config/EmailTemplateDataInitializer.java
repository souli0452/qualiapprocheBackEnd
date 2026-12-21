package com.qualiapproche.workflow.config;

import com.qualiapproche.workflow.model.EmailTemplate;
import com.qualiapproche.workflow.repository.EmailTemplateRepository;
import com.qualiapproche.workflow.service.ContenusLivres;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StreamUtils;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Configuration
@RequiredArgsConstructor
@Slf4j
public class EmailTemplateDataInitializer implements CommandLineRunner {

    private final EmailTemplateRepository emailTemplateRepository;
    private final ContenusLivres contenusLivres;

    /**
     * Réécrit en base les gabarits livrés, au lieu de se contenter d'ajouter les manquants.
     *
     * <p>Une refonte des gabarits livrés n'atteint pas une installation déjà démarrée : les corps
     * vivent en base dès le premier lancement, et l'insertion seule ne les touche plus. Sans ce
     * drapeau, il faudrait rejouer une quinzaine de {@code PUT} à la main pour porter une nouvelle
     * version en production.</p>
     *
     * <p>Désactivé par défaut, et c'est délibéré : l'activer écrase les gabarits retouchés depuis
     * l'écran d'administration, sans possibilité de les retrouver. Il s'agit d'un geste
     * d'exploitation — on l'active le temps d'un redémarrage, puis on le remet à {@code false}.
     * Laissé actif, il rétablirait la version livrée à <b>chaque</b> démarrage, défaisant en
     * silence le travail de l'administrateur ; d'où la trace en {@code WARN} à chaque réécriture.</p>
     */
    @Value("${workflow.gabarits-courriel.rafraichir-au-demarrage:false}")
    private boolean rafraichirAuDemarrage;

    @Override
    @Transactional
    public void run(String... args) throws Exception {
        // Rapprochement par code, insertion seule.
        //
        // La condition portait sur le nombre total de modèles : dès qu'un seul existait, aucun
        // des modèles livrés ensuite n'atteignait plus la base — une notification restait alors
        // sans gabarit, et partait telle quelle. Un modèle retouché depuis l'écran n'est pas
        // davantage réécrit, sauf demande explicite : le corps de l'e-mail appartient à qui l'a
        // rédigé.
        initializeTemplates();
    }

    /** Le modèle livré sous ce code — objet et description —, ou rien. */
    public static Optional<TemplateDef> definition(String code) {
        return DEFINITIONS.stream().filter(d -> d.code.equals(code)).findFirst();
    }

    /** Le corps HTML livré sous ce code ({@code templates/<code>.html}), ou rien. */
    public static Optional<String> corpsLivre(String code) {
        ClassPathResource resource = new ClassPathResource("templates/" + code + ".html");
        if (!resource.exists()) {
            return Optional.empty();
        }
        try {
            return Optional.of(StreamUtils.copyToString(resource.getInputStream(), StandardCharsets.UTF_8));
        } catch (java.io.IOException e) {
            log.error("Gabarit livré « {} » illisible : {}", code, e.getMessage());
            return Optional.empty();
        }
    }

    // {numeroNc} dans l'objet : la même syntaxe {variable} que le corps, substituée à l'envoi.
    // Une référence absente s'efface avec son séparateur — l'objet reste propre.
    private static final List<TemplateDef> DEFINITIONS = List.of(
            // Un gabarit par étape du circuit des non-conformités, et un par étape du circuit d'une
            // action corrective. Une poignée de modèles génériques servait jusqu'ici l'ensemble du
            // parcours, et disait donc à peu près n'importe quoi : l'agent dont la déclaration
            // revenait pour correction recevait « Nouvelle non-conformité imputée ». Chacun dit
            // maintenant à son destinataire ce qu'on attend précisément de lui, et ce qui vient de
            // se passer.
            new TemplateDef("ncRecue", "Nouvelle non-conformité soumise à votre processus – {numeroNc}",
                    "Étape 1 — soumission par un agent, au pilote du processus concerné"),
            new TemplateDef("ncAApprecier", "Non-conformité en attente de votre appréciation – {numeroNc}",
                    "Étape 2 — validation du pilote, au responsable qualité"),
            new TemplateDef("ncTransmise", "Non-conformité transmise à votre processus pour traitement – {numeroNc}",
                    "Étape 3 — orientation par le responsable qualité, au processus destinataire"),
            new TemplateDef("ncImputee", "Non-conformité qui vous est imputée – plan d'action attendu – {numeroNc}",
                    "Étape 4 — imputation, à la personne chargée du traitement"),
            new TemplateDef("ncPlanAValider", "Plan d'action soumis à votre validation – {numeroNc}",
                    "Étape 5 — soumission du plan d'action, au supérieur hiérarchique"),
            new TemplateDef("ncPlanAContresigner", "Plan d'action en attente de votre approbation – {numeroNc}",
                    "Contre-validation qualité du plan d'action"),
            new TemplateDef("ncAClore", "Actions réalisées et vérifiées – clôture à envisager – {numeroNc}",
                    "Étape 8 — actions soldées, au responsable qualité"),
            new TemplateDef("ncCloturee", "Non-conformité clôturée – {numeroNc}",
                    "Étape 9 — clôture, au pilote du processus soumissionnaire"),
            new TemplateDef("ncRenvoyeeAuDeclarant", "Non-conformité à corriger – {numeroNc}",
                    "Dossier renvoyé à son auteur pour correction"),
            new TemplateDef("actionAMener", "Action à mettre en œuvre – plan d'action validé – {numeroNc}",
                    "Étape 6 — action confiée à son responsable"),
            new TemplateDef("actionAVerifier", "Action mise en œuvre – vérification requise – {numeroNc}",
                    "Étape 7 — réalisation à constater par le pilote"),
            new TemplateDef("actionEfficaciteAMesurer", "Action réalisée – efficacité à mesurer – {numeroNc}",
                    "Efficacité à confronter au critère fixé, par le responsable qualité"),
            new TemplateDef("actionSoldee", "Action reconnue efficace et soldée – {numeroNc}",
                    "Fin de parcours d'une action corrective"),

            // Un gabarit par étape des deux circuits documentaires — le document lui-même, et les
            // demandes de modification ou de suppression qui le visent une fois en vigueur. Ils
            // empruntaient jusqu'ici les modèles génériques des non-conformités : le rédacteur d'une
            // procédure recevait « Nouvelle Non-Conformité imputée », et le responsable qualité à qui
            // un document était transmis pour approbation, « Validation attendue - Non-Conformité ».
            // La référence du document — {reference} — remplace {numeroNc}, qui n'a jamais rien
            // désigné ici.
            new TemplateDef("documentAVerifier", "Document à vérifier – {reference}",
                    "Circuit documentaire, étape 2 — document déposé, au pilote du processus"),
            new TemplateDef("documentAApprouver", "Document à approuver et mettre en vigueur – {reference}",
                    "Circuit documentaire, étape 3 — document vérifié, au responsable qualité"),
            new TemplateDef("documentRenvoyeAuRedacteur", "Document à corriger – {reference}",
                    "Circuit documentaire — document retourné à son rédacteur"),
            new TemplateDef("demandeAInstruire", "Demande sur document à instruire – {reference}",
                    "Demande sur document, étape 2 — au responsable qualité"),
            new TemplateDef("demandeRetenue", "Demande retenue – décision attendue – {reference}",
                    "Demande sur document, étape 3 — suite à donner"),
            new TemplateDef("demandeRenvoyeeAuDemandeur", "Demande à reprendre – {reference}",
                    "Demande sur document — renvoyée à son auteur"),
            new TemplateDef("resultatAValider", "Résultat de mesure à valider – {reference}",
                    "Pilotage des processus — résultat d'indicateur soumis, au pilote du processus"),

            // Un gabarit par étape du circuit par défaut d'un risque (module Risques et opportunités).
            new TemplateDef("risqueAIdentifier", "Risque à compléter et soumettre – {reference}",
                    "Circuit du risque, étape 1 — brouillon, à son déclarant"),
            new TemplateDef("risqueAAnalyser", "Risque à analyser – {reference}",
                    "Circuit du risque, étape 2 — analyse, au responsable du risque"),
            new TemplateDef("risqueAValider", "Risque à valider – {reference}",
                    "Circuit du risque, étape 3 — validation, au responsable qualité"),
            new TemplateDef("risqueAArbitrer", "Risque hors appétence – arbitrage attendu – {reference}",
                    "Circuit du risque, étape 4 — arbitrage, à la direction"),
            new TemplateDef("risqueATraiter", "Risque à traiter – {reference}",
                    "Circuit du risque, étape 5 — traitement, au responsable du risque"),
            new TemplateDef("risqueASuivre", "Risque en suivi – {reference}",
                    "Circuit du risque, étape 6 — suivi, au pilote du processus"),
            new TemplateDef("risqueAReevaluer", "Risque à réévaluer – {reference}",
                    "Circuit du risque, étape 7 — réévaluation, au responsable du risque"),
            new TemplateDef("risqueACloturer", "Risque à clôturer – {reference}",
                    "Circuit du risque, étape 8 — clôture, au gestionnaire des risques"),
            new TemplateDef("risqueRejete", "Risque rejeté – {reference}",
                    "Décision terminale de rejet d'un risque"),
            new TemplateDef("risqueAccepte", "Risque accepté et placé sous surveillance – {reference}",
                    "Décision terminale d'acceptation d'un risque"),
            new TemplateDef("risqueSousSurveillance", "Risque placé sous surveillance – {reference}",
                    "Clôture du circuit avec maintien sous surveillance"),
            new TemplateDef("risqueClos", "Risque clos – {reference}",
                    "Clôture définitive d'un risque"),

            new TemplateDef("opportuniteAIdentifier", "Opportunité à compléter – {reference}",
                    "Circuit de l'opportunité, étape 1 — brouillon"),
            new TemplateDef("opportuniteAEvaluer", "Opportunité à évaluer – {reference}",
                    "Circuit de l'opportunité, étape 2 — évaluation par le porteur"),
            new TemplateDef("opportuniteADecider", "Opportunité à examiner – {reference}",
                    "Circuit de l'opportunité, étape 3 — décision de la direction"),
            new TemplateDef("opportuniteAConcretiser", "Opportunité retenue à concrétiser – {reference}",
                    "Circuit de l'opportunité, étape 4 — concrétisation"),
            new TemplateDef("opportuniteABilan", "Opportunité à clôturer après bilan – {reference}",
                    "Circuit de l'opportunité, étape 5 — bilan et clôture"),
            new TemplateDef("opportuniteRetenue", "Opportunité retenue – {reference}",
                    "Décision RETENIR, avec stratégie de concrétisation"),
            new TemplateDef("opportuniteReportee", "Opportunité reportée – {reference}",
                    "Décision REPORTER, en attente de réexamen"),
            new TemplateDef("opportuniteAbandonnee", "Opportunité abandonnée – {reference}",
                    "Décision ABANDONNER"),
            new TemplateDef("opportuniteACompleter", "Opportunité à compléter – {reference}",
                    "Retour à l'évaluation pour complément"),
            new TemplateDef("opportunitePretePourBilan", "Concrétisation terminée, bilan attendu – {reference}",
                    "Actions de concrétisation soldées"),
            new TemplateDef("opportuniteRealisee", "Opportunité réalisée – {reference}",
                    "Clôture après mesure des bénéfices"),

            new TemplateDef("R1", "Première relance : étape en retard – {reference}",
                    "Relance quotidienne R1 au responsable de l'étape"),
            new TemplateDef("R2", "Deuxième relance : étape en retard – {reference}",
                    "Relance quotidienne R2 au responsable de l'étape"),
            new TemplateDef("R3", "Escalade : étape en retard – {reference}",
                    "Escalade au rôle configuré après R1 et R2"),

            // Modèles antérieurs, conservés : les circuits recomposés à la main et les modules qui
            // n'ont pas d'étape propre s'y réfèrent encore, et un gabarit retiré laisserait une
            // notification partir sans corps.
            new TemplateDef("emailTemplate", "Nouvelle Non-Conformité imputée – {numeroNc}", "Attribution d'une NC à un utilisateur"),
            new TemplateDef("structureToStructure", "Non-Conformité transmise – {numeroNc}", "NC relevée par une structure envers une autre"),
            new TemplateDef("validationNonConformite", "Validation requise - Non-Conformité {numeroNc}", "Validation hiérarchique requise"),
            new TemplateDef("rejectNonConformite", "Non-Conformité {numeroNc} rejetée", "Rejet d'une NC"),
            new TemplateDef("emailPlanAction", "Nouveau plan d'action correctif – {numeroNc}", "Attribution d'un plan d'action correctif"),
            new TemplateDef("validationPlanRequise", "Validation requise - Plans d'actions – {numeroNc}", "Validation des plans d'actions par RQ"),
            new TemplateDef("validationRq", "Validation attendue - Non-Conformité {numeroNc}", "Validation attendue par RQ"),
            new TemplateDef("emailRqPlan", "Mise en œuvre du plan d'action – {numeroNc}", "Info au RQ : plan mis en œuvre"),
            new TemplateDef("validationAfterPlan", "Validation requise - Clôture NC {numeroNc}", "Validation pour clôture après plan"),
            new TemplateDef("succesTraitementNonformite", "Traitement NC {numeroNc} réussi", "Traitement NC terminé avec succès"),
            new TemplateDef("traitementReussi", "Non-conformité {numeroNc} traitée avec succès", "Traitement NC terminé (notification)"),
            new TemplateDef("alertePlanAction", "Alerte : échéance plan d'action", "Alerte sur échéance de plan d'action"),
            new TemplateDef("alerteLastDay", "Alerte : dernier jour échéance", "Alerte dernier jour avant échéance"),
            new TemplateDef("alerteEpuise", "Alerte : délai épuisé", "Alerte délai plan d'action épuisé"),
            new TemplateDef("rejectPlanAction", "Rejet d'un plan d'action – {numeroNc}", "Rejet d'un plan d'action")
    );

    private void initializeTemplates() {
        List<TemplateDef> definitions = DEFINITIONS;

        int crees = 0;
        int rafraichis = 0;
        int repris = 0;
        for (TemplateDef def : definitions) {
            Optional<EmailTemplate> existant = emailTemplateRepository.findByCode(def.code);
            if (existant.isPresent() && !rafraichirAuDemarrage) {
                if (reprendre(existant.get())) {
                    repris++;
                }
                continue;
            }
            try {
                ClassPathResource resource = new ClassPathResource("templates/" + def.code + ".html");
                if (!resource.exists()) {
                    log.warn("Gabarit absent du classpath : templates/{}.html", def.code);
                    continue;
                }
                String body = StreamUtils.copyToString(resource.getInputStream(), StandardCharsets.UTF_8);

                if (existant.isPresent()) {
                    if (rafraichir(existant.get(), def, body)) {
                        rafraichis++;
                    }
                    continue;
                }

                EmailTemplate template = EmailTemplate.builder()
                        .code(def.code)
                        .subject(def.subject)
                        .body(body)
                        .contenu(contenusLivres.pour(def.code).orElse(null))
                        .description(def.description)
                        .build();

                emailTemplateRepository.save(template);
                crees++;
                log.info("Modèle d'e-mail « {} » ajouté.", def.code);
            } catch (Exception e) {
                // Un gabarit illisible ne doit pas empêcher les autres d'être posés : sans cela,
                // un seul fichier fautif priverait de gabarit toutes les étapes suivantes.
                log.error("Modèle d'e-mail « {} » non chargé.", def.code, e);
            }
        }

        journaliser(crees, rafraichis, definitions.size());
        if (repris > 0) {
            log.info("Modèles d'e-mail : {} modèle(s) jamais retouché(s) passent au gabarit maître QualiSira.", repris);
        }
    }

    /**
     * Fait passer au gabarit maître un modèle déjà en base qui n'a jamais été retouché : son corps
     * est encore celui livré, et le produit livre un contenu pour lui.
     *
     * <p>Un modèle retouché depuis l'écran d'administration garde son corps HTML, et part tel que
     * l'administrateur l'a écrit : son travail ne doit pas disparaître à une mise à jour. Il pourra
     * passer au gabarit maître en rétablissant la version livrée.</p>
     *
     * @return vrai si le modèle a été repris
     */
    boolean reprendre(EmailTemplate enBase) {
        if (enBase.getContenu() != null) {
            return false;
        }
        Optional<com.qualiapproche.common.messagerie.courriel.ContenuDeCourriel> contenu =
                contenusLivres.pour(enBase.getCode());
        Optional<String> livre = corpsLivre(enBase.getCode());
        if (contenu.isEmpty() || livre.isEmpty() || enBase.getBody() == null
                || !normaliser(enBase.getBody()).equals(normaliser(livre.get()))) {
            return false;
        }
        enBase.setContenu(contenu.get());
        emailTemplateRepository.save(enBase);
        return true;
    }

    /** Fins de ligne et blancs d'extrémité ne comptent pas : une base restaurée sous Windows n'est pas une retouche. */
    private static String normaliser(String corps) {
        return corps.replace("\r\n", "\n").strip();
    }

    /**
     * Rétablit le gabarit livré par-dessus celui de la base.
     *
     * <p>Écriture évitée quand rien ne diffère : un drapeau resté actif ne doit pas repousser les
     * quinze lignes à chaque démarrage, ni faire croire à une réécriture dans le journal.</p>
     *
     * @return {@code true} si la ligne a effectivement changé
     */
    private boolean rafraichir(EmailTemplate enBase, TemplateDef def, String body) {
        var contenu = contenusLivres.pour(def.code).orElse(null);
        if (Objects.equals(enBase.getBody(), body)
                && Objects.equals(enBase.getSubject(), def.subject)
                && Objects.equals(enBase.getDescription(), def.description)
                && Objects.equals(enBase.getContenu(), contenu)) {
            return false;
        }
        enBase.setSubject(def.subject);
        enBase.setBody(body);
        enBase.setContenu(contenu);
        enBase.setDescription(def.description);
        emailTemplateRepository.save(enBase);
        log.warn("Modèle d'e-mail « {} » rétabli dans sa version livrée : toute retouche faite "
                + "depuis l'écran d'administration est perdue.", def.code);
        return true;
    }

    private void journaliser(int crees, int rafraichis, int livres) {
        if (rafraichis > 0) {
            log.warn("Modèles d'e-mail : {} rétabli(s) dans leur version livrée sur {}. Remettez "
                    + "« workflow.gabarits-courriel.rafraichir-au-demarrage » à false : laissé actif, "
                    + "il défera à chaque démarrage les modèles retouchés depuis l'écran.",
                    rafraichis, livres);
        }
        if (crees > 0) {
            log.info("Modèles d'e-mail : {} ajouté(s) sur {} livré(s).", crees, livres);
        }
        if (crees == 0 && rafraichis == 0) {
            log.info("Modèles d'e-mail : les {} modèles livrés sont déjà présents et à jour.", livres);
        }
    }

    /** Un modèle livré : son code, son objet, sa description. */
    public static final class TemplateDef {
        private final String code;
        private final String subject;
        private final String description;

        public String code() {
            return code;
        }

        public String subject() {
            return subject;
        }

        public String description() {
            return description;
        }

        TemplateDef(String code, String subject, String description) {
            this.code = code;
            this.subject = subject;
            this.description = description;
        }
    }
}
