package com.qualiapproche.workflow.service;

import com.qualiapproche.common.messagerie.courriel.ContenuDeCourriel;
import com.qualiapproche.common.messagerie.courriel.EmailTemplatePayload;
import com.qualiapproche.workflow.config.EmailTemplateDataInitializer;
import com.qualiapproche.workflow.messagerie.MiseEnPageDesCourriels;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Les contenus livrés : lisibles, rattachés à un modèle livré, et rendus sans trou ni variable restante. */
class ContenusLivresTest {

    static final String[] CODES = {"ncRecue", "ncAApprecier", "ncTransmise", "ncImputee", "ncPlanAValider",
            "ncPlanAContresigner", "ncAClore", "ncCloturee", "ncRenvoyeeAuDeclarant", "actionAMener",
            "actionAVerifier", "actionEfficaciteAMesurer", "actionSoldee", "documentAVerifier", "documentAApprouver",
            "documentRenvoyeAuRedacteur", "demandeAInstruire", "demandeRetenue", "demandeRenvoyeeAuDemandeur",
            "resultatAValider", "risqueAIdentifier", "risqueAAnalyser", "risqueAValider", "risqueAArbitrer",
            "risqueATraiter", "risqueASuivre", "risqueAReevaluer", "risqueACloturer"};

    private final ContenusLivres contenus = new ContenusLivres();

    @Test
    @DisplayName("Chaque fichier livré correspond à un modèle livré, et inversement pour les étapes décrites")
    void fichiersEtModeles() throws Exception {
        var fichiers = Arrays.stream(new PathMatchingResourcePatternResolver().getResources("classpath:modeles-courriel/*.json"))
                .map(r -> r.getFilename().replace(".json", "")).sorted().toList();

        assertThat(fichiers).containsExactlyInAnyOrder(CODES);
        assertThat(fichiers).allSatisfy(code -> assertThat(EmailTemplateDataInitializer.definition(code)).isPresent());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ncRecue", "ncAApprecier", "ncTransmise", "ncImputee", "ncPlanAValider",
            "ncPlanAContresigner", "ncAClore", "ncCloturee", "ncRenvoyeeAuDeclarant", "actionAMener",
            "actionAVerifier", "actionEfficaciteAMesurer", "actionSoldee", "documentAVerifier", "documentAApprouver",
            "documentRenvoyeAuRedacteur", "demandeAInstruire", "demandeRetenue", "demandeRenvoyeeAuDemandeur",
            "resultatAValider", "risqueAIdentifier", "risqueAAnalyser", "risqueAValider", "risqueAArbitrer",
            "risqueATraiter", "risqueASuivre", "risqueAReevaluer", "risqueACloturer"})
    @DisplayName("Chaque contenu livré se remplit et se met en page, avec ou sans variables")
    void chaqueContenuSeRend(String code) {
        ContenuDeCourriel c = contenus.pour(code).orElseThrow();
        Map<String, String> v = new HashMap<>(EmailTemplateService.EXEMPLE);

        for (Map<String, String> variables : java.util.List.of(v, Map.<String, String>of())) {
            EmailTemplatePayload p = RemplissageDuContenu.remplir(c, variables);
            assertThat(p.title()).isNotBlank();
            assertThat(p.paragraphs()).isNotEmpty().allSatisfy(t -> assertThat(t).doesNotContain("{", "[", "  "));
            MiseEnPageDesCourriels.Rendu r = new MiseEnPageDesCourriels().rendre(p);
            assertThat(r.texte()).doesNotContain("{numeroNc}", "{reference}", "{auteur}", "{observation}");
        }
    }

    @Test
    @DisplayName("Un code sans fichier, ou un code qui ressemble à un chemin, ne donne rien")
    void codeInconnu() {
        assertThat(contenus.pour("validationRq")).isEmpty();
        assertThat(contenus.pour("../application")).isEmpty();
        assertThat(contenus.pour(null)).isEmpty();
    }
}
