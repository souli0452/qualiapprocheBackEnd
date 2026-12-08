package com.qualiapproche.workflow.service;

import com.qualiapproche.common.dto.ApercuDeCourrielDto;
import com.qualiapproche.common.dto.EmailTemplateDto;
import com.qualiapproche.common.messagerie.courriel.ContenuDeCourriel;
import com.qualiapproche.common.messagerie.courriel.EmailHighlight;
import com.qualiapproche.workflow.config.EmailTemplateDataInitializer;
import com.qualiapproche.workflow.messagerie.MiseEnPageDesCourriels;
import com.qualiapproche.workflow.model.EmailTemplate;
import com.qualiapproche.workflow.repository.EmailTemplateRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StreamUtils;

import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Les modèles de courriel des circuits, tels que l'écran d'administration les lit, les rédige, les
 * prévisualise et les rétablit.
 *
 * <p>Un modèle porte soit un <b>contenu</b> — titre, paragraphes, encadré, bouton —, mis en page
 * dans le gabarit maître QualiSira, soit un <b>corps HTML</b> (mode avancé). Le contenu est
 * prioritaire ; l'un des deux est requis.</p>
 */
@Service
@RequiredArgsConstructor
public class EmailTemplateService {

    static final int PARAGRAPHES_MAX = 10;
    static final int LIGNES_MAX = 15;
    static final int TEXTE_MAX = 2000;

    /** Valeurs d'exemple de l'aperçu : celles qu'un courriel d'étape réel fournit. */
    static final Map<String, String> EXEMPLE = Map.of(
            "fullName", "Awa Traoré",
            "numeroNc", "NFQT-GSI-2026-00003",
            "reference", "NFQT-GSI-2026-00003",
            "auteur", "Issa Kaboré",
            "observation", "Les pièces justificatives sont incomplètes.",
            "etape", "Vérification",
            "link", "https://qualisira.exemple/dossier");

    private final EmailTemplateRepository emailTemplateRepository;
    private final EmailTemplateMapper emailTemplateMapper;
    private final ContenusLivres contenusLivres;
    private final MiseEnPageDesCourriels miseEnPage;
    private final RenduDesCourriels rendu;

    @Transactional(readOnly = true)
    public List<EmailTemplateDto> getAllTemplates() {
        return emailTemplateMapper.toDtoList(emailTemplateRepository.findAll());
    }

    @Transactional(readOnly = true)
    public EmailTemplateDto getTemplateById(UUID id) {
        return emailTemplateMapper.toDto(trouver(id));
    }

    @Transactional
    public EmailTemplateDto createTemplate(EmailTemplateDto dto) {
        valider(dto);
        if (emailTemplateRepository.findByCode(dto.getCode()).isPresent()) {
            throw new IllegalArgumentException("Un modèle porte déjà le code « " + dto.getCode() + " ».");
        }
        EmailTemplate template = emailTemplateMapper.toEntity(dto);
        template.setId(null);
        return emailTemplateMapper.toDto(emailTemplateRepository.save(template));
    }

    @Transactional
    public EmailTemplateDto updateTemplate(UUID id, EmailTemplateDto dto) {
        valider(dto);
        EmailTemplate existing = trouver(id);
        if (!existing.getCode().equals(dto.getCode()) && emailTemplateRepository.findByCode(dto.getCode()).isPresent()) {
            throw new IllegalArgumentException("Un modèle porte déjà le code « " + dto.getCode() + " ».");
        }
        existing.setCode(dto.getCode());
        existing.setSubject(dto.getSubject());
        existing.setBody(dto.getBody());
        existing.setContenu(dto.getContenu());
        existing.setDescription(dto.getDescription());
        return emailTemplateMapper.toDto(emailTemplateRepository.save(existing));
    }

    @Transactional
    public void deleteTemplate(UUID id) {
        if (!emailTemplateRepository.existsById(id)) {
            throw new IllegalArgumentException("Modèle de courriel introuvable : " + id);
        }
        emailTemplateRepository.deleteById(id);
    }

    /**
     * Rétablit le modèle dans sa version livrée : objet, description, contenu et corps d'origine.
     * Remplace l'ancien drapeau de démarrage, qui rétablissait tous les modèles d'un coup.
     */
    @Transactional
    public EmailTemplateDto retablir(UUID id) {
        EmailTemplate existing = trouver(id);
        EmailTemplateDataInitializer.TemplateDef livre = EmailTemplateDataInitializer.definition(existing.getCode())
                .orElseThrow(() -> new IllegalArgumentException("Le modèle « " + existing.getCode()
                        + " » n'a pas de version livrée à rétablir : il a été créé depuis l'écran."));
        existing.setSubject(livre.subject());
        existing.setDescription(livre.description());
        existing.setBody(EmailTemplateDataInitializer.corpsLivre(existing.getCode()).orElse(existing.getBody()));
        existing.setContenu(contenusLivres.pour(existing.getCode()).orElse(null));
        return emailTemplateMapper.toDto(emailTemplateRepository.save(existing));
    }

    /**
     * Rend un modèle, enregistré ou non, avec des valeurs d'exemple : ce que l'écran montre pendant
     * la rédaction. Le logo est intégré à l'image, un navigateur ne sachant pas lire {@code cid:}.
     */
    public ApercuDeCourrielDto apercu(EmailTemplateDto dto) {
        String sujet = RenduDesCourriels.sujet(dto.getSubject() == null ? "" : dto.getSubject(), EXEMPLE);
        if (dto.getContenu() != null) {
            valider(dto.getContenu());
            MiseEnPageDesCourriels.Rendu r = miseEnPage.rendre(RemplissageDuContenu.remplir(dto.getContenu(), EXEMPLE));
            return new ApercuDeCourrielDto(sujet, avecLogoIntegre(r.html()), r.texte());
        }
        if (dto.getBody() == null || dto.getBody().isBlank()) {
            throw new IllegalArgumentException("Rien à prévisualiser : renseignez un contenu ou un corps HTML.");
        }
        return new ApercuDeCourrielDto(sujet, rendu.corps(dto.getBody(), EXEMPLE), null);
    }

    private String avecLogoIntegre(String html) {
        try {
            byte[] octets = StreamUtils.copyToByteArray(miseEnPage.logo().getInputStream());
            return html.replace("cid:" + MiseEnPageDesCourriels.CID_LOGO,
                    "data:image/png;base64," + Base64.getEncoder().encodeToString(octets));
        } catch (Exception e) {
            return html;
        }
    }

    private EmailTemplate trouver(UUID id) {
        return emailTemplateRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Modèle de courriel introuvable : " + id));
    }

    /** Un modèle doit dire quelque chose : un code, un objet, et un contenu ou un corps HTML. */
    static void valider(EmailTemplateDto dto) {
        if (dto == null || blanc(dto.getCode())) {
            throw new IllegalArgumentException("Le code du modèle est obligatoire.");
        }
        if (blanc(dto.getSubject())) {
            throw new IllegalArgumentException("L'objet du courriel est obligatoire.");
        }
        if (dto.getContenu() != null) {
            valider(dto.getContenu());
        } else if (blanc(dto.getBody())) {
            throw new IllegalArgumentException("Renseignez le contenu du courriel, ou un corps HTML en mode avancé.");
        }
    }

    static void valider(ContenuDeCourriel c) {
        if (blanc(c.titre())) {
            throw new IllegalArgumentException("Le titre du courriel est obligatoire.");
        }
        if (c.paragraphes().size() > PARAGRAPHES_MAX) {
            throw new IllegalArgumentException("Un courriel compte au plus " + PARAGRAPHES_MAX + " paragraphes.");
        }
        if (c.lignes().size() > LIGNES_MAX) {
            throw new IllegalArgumentException("Le récapitulatif compte au plus " + LIGNES_MAX + " lignes.");
        }
        if (c.encadre() != null && c.encadre().type() == EmailHighlight.Type.SECRET) {
            throw new IllegalArgumentException("Un modèle d'étape ne porte pas de secret : choisissez un encadré "
                    + "CALLOUT ou REFERENCE.");
        }
        Stream.concat(Stream.of(c.module(), c.kicker(), c.titre(), c.actionProposee(), c.libelleBouton(), c.motif()),
                        Stream.concat(c.paragraphes().stream(), c.lignes().stream()
                                .flatMap(l -> Stream.of(l.libelle(), l.valeur()))))
                .filter(t -> t != null && t.length() > TEXTE_MAX)
                .findFirst()
                .ifPresent(t -> {
                    throw new IllegalArgumentException("Un texte du courriel dépasse " + TEXTE_MAX + " caractères.");
                });
        if (c.encadre() != null) {
            Stream.of(c.encadre().libelle(), c.encadre().valeur(), c.encadre().precision())
                    .filter(t -> t != null && t.length() > TEXTE_MAX).findFirst()
                    .ifPresent(t -> {
                        throw new IllegalArgumentException("Un texte du courriel dépasse " + TEXTE_MAX + " caractères.");
                    });
        }
    }

    private static boolean blanc(String valeur) {
        return valeur == null || valeur.isBlank();
    }
}
