package com.qualiapproche.support.service;

import com.qualiapproche.common.messagerie.Courriels;
import com.qualiapproche.common.messagerie.courriel.EmailCta;
import com.qualiapproche.common.messagerie.courriel.EmailHighlight;
import com.qualiapproche.common.messagerie.courriel.EmailMetaItem;
import com.qualiapproche.common.messagerie.courriel.EmailTemplatePayload;
import com.qualiapproche.common.messagerie.courriel.EmailTone;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Courriels du support-service, mis en page dans le gabarit maître QualiSira : le service décrit le
 * contenu, le dépose dans sa boîte d'envoi ({@link Courriels}), et workflow-service le rend et le
 * remet au serveur de messagerie.
 *
 * <p>Déposé dans la transaction de l'appelant, le courriel n'existe que si elle est validée, et il
 * est rejoué jusqu'à sa remise.</p>
 */
@Slf4j
@Service
public class MailService {

    static final String MODULE = "GED";

    private final Courriels courriels;
    private final String lienDocument;

    /**
     * @param lienDocument adresse d'un document dans le frontal, {@code {id}} y est substitué. Le
     *                     lien était figé sur la racine de la production, y compris en recette :
     *                     il vient désormais de {@code FRONTEND_URL}. Vide, le courriel part sans
     *                     bouton plutôt qu'avec un lien mort.
     */
    public MailService(Courriels courriels,
                       @Value("${qualisira.documents.lien-document:}") String lienDocument) {
        this.courriels = courriels;
        this.lienDocument = lienDocument == null ? "" : lienDocument.strip();
    }

    /** Prévient une personne qu'un document lui est partagé, et avec quels droits. */
    public void partageDeDocument(String destinataire, UUID documentId, String nomComplet, String numero, String titre,
                                  String type, String service, String partagePar, String role) {
        courriels.envoyerGabarit(destinataire, null, "Document partagé avec vous : " + numero,
                contenuDuPartage(lien(documentId), nomComplet, numero, titre, type, service, partagePar, role),
                "document-qmsDocumentShare");
    }

    String lien(UUID documentId) {
        if (lienDocument.isEmpty() || documentId == null || !lienDocument.startsWith("http")) {
            return null;
        }
        return lienDocument.replace("{id}", documentId.toString());
    }

    static EmailTemplatePayload contenuDuPartage(String lien, String nomComplet, String numero, String titre,
                                                 String type, String service, String partagePar, String role) {
        boolean ecriture = "WRITE".equalsIgnoreCase(role);
        List<EmailMetaItem> lignes = new ArrayList<>();
        ajouter(lignes, "Intitulé", titre);
        ajouter(lignes, "Type", type);
        ajouter(lignes, "Service", service);
        ajouter(lignes, "Partagé par", partagePar);
        lignes.add(new EmailMetaItem("Vos droits", ecriture ? "Lecture et écriture" : "Lecture seule"));
        return EmailTemplatePayload.builder()
                .tone(EmailTone.INFO)
                .module(MODULE)
                .kicker("Document partagé")
                .code(present(numero) ? numero : null)
                .title("Un document qualité a été partagé avec vous")
                .preheader("Un document du système qualité a été partagé avec vous.")
                .recipientName(present(nomComplet) ? nomComplet : null)
                .paragraphs(List.of("Un document du système de management de la qualité a été partagé avec vous."))
                .highlight(present(numero) ? EmailHighlight.reference("Référence", numero, null) : null)
                .metadata(lignes)
                .recommendedAction(ecriture ? "Vous pouvez consulter, modifier et télécharger ce document."
                        : "Vous pouvez consulter et télécharger ce document, sans le modifier.")
                .cta(lien == null ? null : new EmailCta("Ouvrir le document", lien))
                .reason("Vous recevez ce message car un accès à ce document vous a été accordé.")
                .build();
    }

    private static void ajouter(List<EmailMetaItem> lignes, String libelle, String valeur) {
        if (present(valeur)) {
            lignes.add(new EmailMetaItem(libelle, valeur.strip()));
        }
    }

    private static boolean present(String valeur) {
        return valeur != null && !valeur.isBlank();
    }
}
