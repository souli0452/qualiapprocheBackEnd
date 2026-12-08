package com.qualiapproche.common.messagerie.courriel;

import java.util.List;

/**
 * Le contenu des courriels de compte — activation, réinitialisation, mot de passe temporaire —, à
 * mettre en page dans le gabarit maître QualiSira.
 *
 * <p>Tous portent un secret, mot de passe ou lien à jeton : ils se déposent par
 * {@code Courriels#envoyerGabaritConfidentiel}, qui les efface de la boîte d'envoi dès leur
 * publication. Le texte reprend celui des gabarits {@code verificationEmailTemplate},
 * {@code reinitializePasswordEmailTemplate} et {@code resetPasswordEmailTemplate}.</p>
 *
 * <p>Le secret ne figure jamais dans l'aperçu de la boîte de réception (préheader) : il s'afficherait
 * dans une notification, écran verrouillé.</p>
 */
public final class CourrielsDeCompte {

    static final String MODULE = "Compte";

    private CourrielsDeCompte() {
    }

    /** Activation d'un compte créé : mot de passe temporaire et lien de confirmation de l'adresse. */
    public static EmailTemplatePayload activation(String prenom, String nom, String motDePasseTemporaire, String lien) {
        return EmailTemplatePayload.builder()
                .tone(EmailTone.NEUTRAL)
                .module(MODULE)
                .kicker("Création de compte")
                .title("Activez votre compte QualiSira")
                .preheader("Confirmez votre adresse électronique pour activer votre accès QualiSira.")
                .recipientName(nomComplet(prenom, nom))
                .paragraphs(List.of("Votre compte a été créé sur la plateforme QualiSira. Une dernière étape reste à "
                        + "accomplir : confirmer votre adresse électronique pour activer l'accès."))
                .highlight(present(motDePasseTemporaire) ? EmailHighlight.secret("Mot de passe temporaire",
                        motDePasseTemporaire, "À usage unique : modifiez-le dès votre première connexion.") : null)
                .cta(present(lien) ? new EmailCta("Activer mon compte", lien) : null)
                .fallbackUrl(present(lien) ? lien : null)
                .build();
    }

    /** Lien de réinitialisation, envoyé à la demande de l'utilisateur. */
    public static EmailTemplatePayload reinitialisation(String lien) {
        return EmailTemplatePayload.builder()
                .tone(EmailTone.NEUTRAL)
                .module(MODULE)
                .kicker("Sécurité du compte")
                .title("Réinitialisation de votre mot de passe")
                .preheader("Définissez un nouveau mot de passe pour votre compte QualiSira.")
                .paragraphs(List.of("Une demande de réinitialisation du mot de passe de votre compte QualiSira a été "
                        + "enregistrée. Définissez un nouveau mot de passe à l'aide du bouton ci-dessous."))
                .highlight(EmailHighlight.callout("Vous n'êtes pas à l'origine de cette demande ?",
                        "Ignorez ce message : votre mot de passe actuel reste inchangé.",
                        "Si ces demandes se répètent, signalez-le à votre administrateur."))
                .cta(present(lien) ? new EmailCta("Définir un nouveau mot de passe", lien) : null)
                .fallbackUrl(present(lien) ? lien : null)
                .build();
    }

    /** Mot de passe temporaire généré après une réinitialisation. */
    public static EmailTemplatePayload nouveauMotDePasse(String motDePasseTemporaire, String lienDeConnexion) {
        return EmailTemplatePayload.builder()
                .tone(EmailTone.NEUTRAL)
                .module(MODULE)
                .kicker("Sécurité du compte")
                .title("Votre mot de passe a été réinitialisé")
                .preheader("Un mot de passe temporaire a été généré pour votre compte.")
                .paragraphs(List.of("Conformément à votre demande, le mot de passe de votre compte a été réinitialisé. "
                        + "Connectez-vous avec le mot de passe temporaire ci-dessous."))
                .highlight(present(motDePasseTemporaire) ? EmailHighlight.secret("Mot de passe temporaire",
                        motDePasseTemporaire, "À usage unique : modifiez-le dès votre prochaine connexion pour "
                                + "préserver la confidentialité de votre compte.") : null)
                .cta(present(lienDeConnexion) ? new EmailCta("Se connecter", lienDeConnexion) : null)
                .fallbackUrl(present(lienDeConnexion) ? lienDeConnexion : null)
                .build();
    }

    private static String nomComplet(String prenom, String nom) {
        String complet = ((present(prenom) ? prenom.strip() : "") + " " + (present(nom) ? nom.strip() : "")).strip();
        return complet.isEmpty() ? null : complet;
    }

    private static boolean present(String valeur) {
        return valeur != null && !valeur.isBlank();
    }
}
