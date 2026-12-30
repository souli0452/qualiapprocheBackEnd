package com.qualiapproche.support.repository;

import com.qualiapproche.support.model.DocumentQms;
import com.qualiapproche.support.model.DocumentStructureAccess;
import com.qualiapproche.support.model.DocumentUserAccess;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** La sélection paginée des documents partagés : nominatif, structure, et la priorité du nominatif. */
@DataJpaTest
class PartageDocumentSpecificationTest {

    private static final String BENEFICIAIRE = "user-1";
    private static final String AUTRE = "user-2";
    private static final String STRUCTURE = "structure-1";
    private static final String AUTRE_STRUCTURE = "structure-2";

    @Autowired
    private DocumentQmsRepository documents;

    @Autowired
    private DocumentUserAccessRepository acces;

    @Autowired
    private DocumentStructureAccessRepository partages;

    @Autowired
    private TestEntityManager em;

    private DocumentQms nominatif;
    private DocumentQms collectif;
    private DocumentQms mixte;
    private DocumentQms etranger;

    @BeforeEach
    void preparer() {
        // Partagé nominativement avec le bénéficiaire, seulement.
        nominatif = document("PRO-001");
        acces.save(access(nominatif, BENEFICIAIRE, "WRITE"));

        // Partagé à la structure du bénéficiaire, sans nomination.
        collectif = document("PRO-002");
        partages.save(partage(collectif, STRUCTURE));

        // Partagé des deux voies : le document ne doit compter qu'une fois.
        mixte = document("PRO-003");
        acces.save(access(mixte, BENEFICIAIRE, "WRITE"));
        partages.save(partage(mixte, STRUCTURE));

        // Hors de la vue : autre utilisateur, autre structure.
        etranger = document("PRO-004");
        acces.save(access(etranger, AUTRE, "READ_ONLY"));
        partages.save(partage(etranger, AUTRE_STRUCTURE));

        em.flush();
    }

    @Test
    @DisplayName("Les partages nominatifs et de structure se sélectionnent ensemble, sans double")
    void selectionNominativeEtCollective() {
        Page<DocumentQms> page = documents.findAll(
                PartageDocumentSpecification.partagesAvec(BENEFICIAIRE, STRUCTURE),
                PageRequest.of(0, 20));

        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getContent()).extracting(DocumentQms::getDocumentNumber)
                .containsExactlyInAnyOrder("PRO-001", "PRO-002", "PRO-003");
    }

    @Test
    @DisplayName("Sans structure connue, seuls les partages nominatifs comptent")
    void sansStructureUniquementNominatif() {
        Page<DocumentQms> page = documents.findAll(
                PartageDocumentSpecification.partagesAvec(BENEFICIAIRE, null),
                PageRequest.of(0, 20));

        assertThat(page.getContent()).extracting(DocumentQms::getDocumentNumber)
                .containsExactlyInAnyOrder("PRO-001", "PRO-003");
    }

    @Test
    @DisplayName("Chaque voie se lit indépendamment : nominatif d'une part, structure d'autre part")
    void voiesIndependantes() {
        // user-2 est nommé sur PRO-004 ; la structure visée est bien celle du bénéficiaire :
        // ses partages collectifs comptent pour tout membre, nommé ailleurs ou pas.
        Page<DocumentQms> page = documents.findAll(
                PartageDocumentSpecification.partagesAvec(AUTRE, STRUCTURE),
                PageRequest.of(0, 20));

        assertThat(page.getContent()).extracting(DocumentQms::getDocumentNumber)
                .containsExactlyInAnyOrder("PRO-002", "PRO-003", "PRO-004");

        // Ni nommé ni membre d'une structure partagée : rien n'est sélectionné.
        Page<DocumentQms> vide = documents.findAll(
                PartageDocumentSpecification.partagesAvec("user-3", "structure-3"),
                PageRequest.of(0, 20));
        assertThat(vide.getContent()).isEmpty();
    }

    @Test
    @DisplayName("La pagination découpe en base et le total porte sur le fonds entier")
    void pagination() {
        Page<DocumentQms> premiere = documents.findAll(
                PartageDocumentSpecification.partagesAvec(BENEFICIAIRE, STRUCTURE),
                PageRequest.of(0, 2, Sort.by("documentNumber")));
        Page<DocumentQms> seconde = documents.findAll(
                PartageDocumentSpecification.partagesAvec(BENEFICIAIRE, STRUCTURE),
                PageRequest.of(1, 2, Sort.by("documentNumber")));

        assertThat(premiere.getTotalElements()).isEqualTo(3);
        assertThat(premiere.getContent()).extracting(DocumentQms::getDocumentNumber)
                .containsExactly("PRO-001", "PRO-002");
        assertThat(seconde.getContent()).extracting(DocumentQms::getDocumentNumber)
                .containsExactly("PRO-003");
    }

    @Test
    @DisplayName("Les conditions d'accès de la page se rechargent en un seul lot")
    void conditionsDeLaPageEnLot() {
        List<UUID> ids = List.of(nominatif.getId(), collectif.getId(), mixte.getId());

        // Le partage nominatif l'emporte : il est lu pour qui est nommé, la structure ne se
        // consulte que pour les documents sans nomination.
        assertThat(acces.findByUserIdAndDocumentIdIn(BENEFICIAIRE, ids))
                .extracting(a -> a.getDocument().getId())
                .containsExactlyInAnyOrder(nominatif.getId(), mixte.getId());
        assertThat(partages.findByStructureIdAndDocumentIdIn(STRUCTURE, ids))
                .extracting(a -> a.getDocument().getId())
                .containsExactlyInAnyOrder(collectif.getId(), mixte.getId());
    }

    private DocumentQms document(String numero) {
        return em.persistAndFlush(DocumentQms.builder()
                .documentNumber(numero)
                .titre("Document " + numero)
                .documentType("PRO")
                .serviceId(STRUCTURE)
                .serviceLibelle("Structure émettrice")
                .redacteur("Rédacteur")
                .build());
    }

    private DocumentUserAccess access(DocumentQms doc, String userId, String role) {
        return DocumentUserAccess.builder()
                .document(doc)
                .userId(userId)
                .userFullName("Personne " + userId)
                .userEmail(userId + "@exemple.bf")
                .role(role)
                .build();
    }

    private DocumentStructureAccess partage(DocumentQms doc, String structureId) {
        return DocumentStructureAccess.builder()
                .document(doc)
                .structureId(structureId)
                .structureLibelle("Structure " + structureId)
                .sharedByFullName("La cheffe")
                .build();
    }
}
