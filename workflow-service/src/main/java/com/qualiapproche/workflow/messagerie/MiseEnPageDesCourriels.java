package com.qualiapproche.workflow.messagerie;

import com.qualiapproche.common.messagerie.courriel.EmailCta;
import com.qualiapproche.common.messagerie.courriel.EmailHighlight;
import com.qualiapproche.common.messagerie.courriel.EmailMetaItem;
import com.qualiapproche.common.messagerie.courriel.EmailTemplatePayload;
import com.qualiapproche.common.utils.ClesReglages;
import com.qualiapproche.workflow.service.ReglagesOrganisation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Met en page un {@link EmailTemplatePayload} dans le gabarit maître QualiSira : version HTML,
 * version texte brut, et logo joint en ligne.
 *
 * <p>Le moteur est propre à cette classe, et non l'un des {@code TemplateEngine} de l'application :
 * il en existe déjà plusieurs (gabarits du classpath, gabarits en base), et dépendre de l'un d'eux
 * lierait le rendu de tous les courriels à un réglage pensé pour autre chose.</p>
 *
 * <p>Un rendu qui échoue ne bloque pas l'envoi : un message sobre, construit sans le moteur et
 * entièrement échappé, part à sa place. Un responsable prévenu sans fioritures vaut mieux qu'un
 * courriel relivré trois jours puis mis au rebut.</p>
 *
 * <p>Le pied de page reprend la signature de l'organisation (nom, adresse, contact) tirée de ses
 * réglages, comme le faisait {@code PiedDeCourriel} pour les gabarits d'étape. Réglages vides ou
 * injoignables : le courriel part sans elle.</p>
 */
@Slf4j
@Component
public class MiseEnPageDesCourriels {

    /** Identifiant de la pièce jointe en ligne ; le gabarit l'appelle par {@code cid:logo-qualisira}. */
    public static final String CID_LOGO = "logo-qualisira";
    static final String GABARIT = "email-master-qualisira";
    static final String CHEMIN_LOGO = "mail/logo-qualisira.png";

    /** Un courriel mis en page : ses deux versions, et s'il faut lui joindre le logo. */
    public record Rendu(String html, String texte, boolean avecLogo) {
    }

    /** La signature de l'organisation, en pied de page ; vide si rien n'est renseigné. */
    public record Signature(String organisation, String adresse, String contact) {
        static final Signature AUCUNE = new Signature(null, null, null);

        boolean estVide() {
            return organisation == null && adresse == null && contact == null;
        }
    }

    private final TemplateEngine moteur;
    private final Resource logo;
    private final ReglagesOrganisation reglages;

    /** Sans réglages de l'organisation : pas de signature. */
    public MiseEnPageDesCourriels() {
        this(null);
    }

    @Autowired
    public MiseEnPageDesCourriels(ReglagesOrganisation reglages) {
        this.reglages = reglages;
        ClassLoaderTemplateResolver resolveur = new ClassLoaderTemplateResolver();
        resolveur.setPrefix("templates/mail/");
        resolveur.setSuffix(".html");
        resolveur.setTemplateMode(TemplateMode.HTML);
        resolveur.setCharacterEncoding(StandardCharsets.UTF_8.name());
        SpringTemplateEngine springMoteur = new SpringTemplateEngine();
        springMoteur.setTemplateResolver(resolveur);
        this.moteur = springMoteur;
        this.logo = new ClassPathResource(CHEMIN_LOGO);
    }

    /** Le logo à joindre en ligne, sous {@link #CID_LOGO}. */
    public Resource logo() {
        return logo;
    }

    public Rendu rendre(EmailTemplatePayload contenu) {
        EmailTemplatePayload sur = assaini(contenu);
        boolean avecLogo = logo.exists();
        Signature signature = signature();
        String texte = texte(sur, signature);
        try {
            return new Rendu(moteur.process(GABARIT, contexte(sur, avecLogo, signature)), texte, avecLogo);
        } catch (Exception e) {
            log.error("Gabarit maître illisible pour « {} », un message sobre part à sa place : {}",
                    sur.title(), e.getMessage());
            return new Rendu(corpsDeSecours(sur), texte, false);
        }
    }

    /** La signature tirée des réglages ; jamais d'exception : elle n'est qu'un complément. */
    Signature signature() {
        if (reglages == null) {
            return Signature.AUCUNE;
        }
        try {
            Map<String, String> v = reglages.valeurs();
            List<String> contact = new ArrayList<>();
            for (String cle : List.of(ClesReglages.CONTACT_TELEPHONE, ClesReglages.CONTACT_EMAIL, ClesReglages.SITE_WEB)) {
                if (present(v.get(cle))) {
                    contact.add(v.get(cle).strip());
                }
            }
            return new Signature(vide(v.get(ClesReglages.ORGANISATION_NOM)), vide(v.get(ClesReglages.ADRESSE_POSTALE)),
                    contact.isEmpty() ? null : String.join("  ·  ", contact));
        } catch (Exception e) {
            log.warn("Signature de l'organisation indisponible, le courriel part sans elle : {}", e.getMessage());
            return Signature.AUCUNE;
        }
    }

    private static String vide(String valeur) {
        return present(valeur) ? valeur.strip() : null;
    }

    private static Context contexte(EmailTemplatePayload c, boolean avecLogo, Signature signature) {
        Context contexte = new Context(Locale.FRENCH);
        contexte.setVariable("signature", signature.estVide() ? null : signature);
        contexte.setVariable("palette", c.tone());
        contexte.setVariable("hasLogo", avecLogo);
        contexte.setVariable("module", c.module());
        contexte.setVariable("kicker", c.kicker());
        contexte.setVariable("code", c.code());
        contexte.setVariable("title", c.title());
        contexte.setVariable("preheader", c.preheader());
        contexte.setVariable("recipientName", c.recipientName());
        contexte.setVariable("paragraphs", c.paragraphs());
        contexte.setVariable("highlight", c.highlight());
        contexte.setVariable("metadata", c.metadata());
        contexte.setVariable("recommendedAction", c.recommendedAction());
        contexte.setVariable("cta", c.cta());
        contexte.setVariable("fallbackUrl", c.fallbackUrl());
        contexte.setVariable("reason", c.reason());
        return contexte;
    }

    /**
     * Retire les liens qui ne sont pas en {@code http(s)}. Thymeleaf échappe un {@code href}, mais
     * ne refuse pas un {@code javascript:} : le contenu vient d'un autre service, et ses liens
     * peuvent embarquer une saisie.
     */
    static EmailTemplatePayload assaini(EmailTemplatePayload c) {
        EmailCta cta = c.cta() != null && estUnLienWeb(c.cta().url()) ? c.cta() : null;
        String secours = estUnLienWeb(c.fallbackUrl()) ? c.fallbackUrl() : null;
        if (cta == c.cta() && java.util.Objects.equals(secours, c.fallbackUrl())) {
            return c;
        }
        return new EmailTemplatePayload(c.tone(), c.module(), c.kicker(), c.code(), c.title(), c.preheader(),
                c.recipientName(), c.paragraphs(), c.highlight(), c.metadata(), c.recommendedAction(), cta, secours,
                c.reason());
    }

    static boolean estUnLienWeb(String url) {
        if (url == null) {
            return false;
        }
        String u = url.trim().toLowerCase(Locale.ROOT);
        return u.startsWith("https://") || u.startsWith("http://");
    }

    /**
     * La version texte brut : mêmes informations, même ordre. Les filtres anti-spam pénalisent un
     * courriel sans elle, et certains lecteurs n'affichent qu'elle.
     */
    static String texte(EmailTemplatePayload c) {
        return texte(c, Signature.AUCUNE);
    }

    static String texte(EmailTemplatePayload c, Signature signature) {
        StringBuilder t = new StringBuilder();
        String entete = joindre(" · ", c.kicker(), c.code());
        if (!entete.isEmpty()) {
            t.append(entete.toUpperCase(Locale.FRENCH)).append("\n");
        }
        ligne(t, c.title());
        t.append("\n");
        if (present(c.recipientName())) {
            t.append("Bonjour ").append(c.recipientName()).append(",\n\n");
        }
        for (String p : c.paragraphs()) {
            t.append(p).append("\n\n");
        }
        EmailHighlight h = c.highlight();
        if (h != null) {
            if (present(h.label())) {
                t.append(h.label()).append(" : ");
            }
            ligne(t, h.value());
            ligne(t, h.hint());
            t.append("\n");
        }
        for (EmailMetaItem m : c.metadata()) {
            t.append(m.label()).append(" : ").append(m.value() == null ? "" : m.value()).append("\n");
        }
        if (present(c.recommendedAction())) {
            t.append("Action proposée : ").append(c.recommendedAction()).append("\n");
        }
        if (!c.metadata().isEmpty() || present(c.recommendedAction())) {
            t.append("\n");
        }
        if (c.cta() != null) {
            t.append(present(c.cta().label()) ? c.cta().label() : "Ouvrir dans QualiSira").append(" : ")
                    .append(c.cta().url()).append("\n\n");
        } else if (present(c.fallbackUrl())) {
            t.append(c.fallbackUrl()).append("\n\n");
        }
        t.append("--\n");
        ligne(t, c.reason());
        ligne(t, signature.organisation());
        ligne(t, signature.adresse());
        ligne(t, signature.contact());
        t.append("Message automatique émis par la plateforme QualiSira. Merci de ne pas répondre à cette adresse.\n");
        return t.toString();
    }

    /** Le message sobre, sans moteur : chaque valeur est échappée ici, puisque rien d'autre ne le fait. */
    static String corpsDeSecours(EmailTemplatePayload c) {
        StringBuilder h = new StringBuilder("<!DOCTYPE html><html lang=\"fr\"><head><meta charset=\"UTF-8\"></head>"
                + "<body style=\"font-family:Arial,sans-serif;color:#334155;\">");
        if (present(c.title())) {
            h.append("<h1 style=\"font-size:18px;color:#0f172a;\">").append(e(c.title())).append("</h1>");
        }
        if (present(c.recipientName())) {
            h.append("<p>Bonjour ").append(e(c.recipientName())).append(",</p>");
        }
        for (String p : c.paragraphs()) {
            h.append("<p>").append(e(p)).append("</p>");
        }
        EmailHighlight hl = c.highlight();
        if (hl != null && present(hl.value())) {
            h.append("<p><strong>").append(present(hl.label()) ? e(hl.label()) + " : " : "")
                    .append(e(hl.value())).append("</strong></p>");
        }
        for (EmailMetaItem m : c.metadata()) {
            h.append("<p>").append(e(m.label())).append(" : ").append(e(m.value())).append("</p>");
        }
        if (c.cta() != null) {
            h.append("<p><a href=\"").append(e(c.cta().url())).append("\">")
                    .append(e(present(c.cta().label()) ? c.cta().label() : "Ouvrir dans QualiSira")).append("</a></p>");
        }
        h.append("<p style=\"font-size:12px;color:#64748b;\">Message automatique émis par la plateforme QualiSira."
                + " Merci de ne pas répondre à cette adresse.</p></body></html>");
        return h.toString();
    }

    private static String e(String valeur) {
        return valeur == null ? "" : HtmlUtils.htmlEscape(valeur);
    }

    private static boolean present(String valeur) {
        return valeur != null && !valeur.isBlank();
    }

    private static void ligne(StringBuilder t, String valeur) {
        if (present(valeur)) {
            t.append(valeur).append("\n");
        }
    }

    private static String joindre(String separateur, String... morceaux) {
        StringBuilder s = new StringBuilder();
        for (String m : morceaux) {
            if (present(m)) {
                if (!s.isEmpty()) {
                    s.append(separateur);
                }
                s.append(m);
            }
        }
        return s.toString();
    }
}
