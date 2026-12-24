package com.qualiapproche.common.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springdoc.core.configuration.SpringDocConfiguration;
import org.springdoc.core.configuration.SpringDocPageableConfiguration;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springdoc.webmvc.core.configuration.SpringDocWebMvcConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.data.web.SpringDataWebAutoConfiguration;
import org.springframework.boot.autoconfigure.http.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.boot.autoconfigure.web.servlet.WebMvcAutoConfiguration;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/** La documentation est comparée à ce que l'API envoie vraiment : l'une ne change pas sans l'autre. */
class DocumentationDesReponsesTest {

    record Fiche(String nom) {
    }

    @RestController
    static class Fiches {

        @GetMapping("/fiches/{id}")
        ResponseEntity<Fiche> une(@PathVariable("id") String id) {
            return ResponseEntity.ok(new Fiche(id));
        }

        @GetMapping("/fiches")
        ResponseEntity<List<Fiche>> liste() {
            return ResponseEntity.ok(List.of(new Fiche("a")));
        }

        @GetMapping("/registre")
        ResponseEntity<Page<Fiche>> registre(@PageableDefault(size = 25) Pageable page) {
            return ResponseEntity.ok(Page.empty(page));
        }

        @GetMapping("/export")
        ResponseEntity<byte[]> export() {
            return ResponseEntity.ok(new byte[0]);
        }
    }

    private interface Essai {
        void mener(MockMvc mvc, JsonNode doc) throws Exception;
    }

    private static void avecLaDocumentation(Essai essai) {
        new WebApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(JacksonAutoConfiguration.class, HttpMessageConvertersAutoConfiguration.class,
                        WebMvcAutoConfiguration.class, SpringDataWebAutoConfiguration.class, SpringDocConfiguration.class,
                        SpringDocPageableConfiguration.class, SpringDocWebMvcConfiguration.class))
                .withUserConfiguration(SpringDocConfigProperties.class, OpenApiConfig.class, DocumentationDesReponses.class,
                        GlobalResponseHandler.class, Fiches.class)
                .run(contexte -> {
                    MockMvc mvc = MockMvcBuilders.webAppContextSetup(contexte).build();
                    essai.mener(mvc, lire(mvc, "/v3/api-docs"));
                });
    }

    private static JsonNode lire(MockMvc mvc, String chemin) throws Exception {
        return new ObjectMapper().readTree(mvc.perform(get(chemin)).andReturn().getResponse().getContentAsByteArray());
    }

    private static JsonNode reponse(JsonNode doc, String chemin, String media) {
        return doc.path("paths").path(chemin).path("get").path("responses").path("200").path("content").path(media).path("schema");
    }

    private static JsonNode suivre(JsonNode doc, JsonNode schema) {
        assertThat(schema.path("$ref").asText()).startsWith("#/components/schemas/");
        return doc.at(schema.path("$ref").asText().substring(1));
    }

    private static List<String> champs(JsonNode noeud) {
        List<String> noms = new java.util.ArrayList<>();
        noeud.fieldNames().forEachRemaining(noms::add);
        return noms;
    }

    @Test
    @DisplayName("L'objet et la liste sont décrits dans l'enveloppe, champ pour champ comme ils partent")
    void enveloppe() {
        avecLaDocumentation((mvc, doc) -> {
            JsonNode une = suivre(doc, reponse(doc, "/fiches/{id}", "application/json")).path("properties");
            assertThat(champs(une)).containsExactlyInAnyOrderElementsOf(champs(lire(mvc, "/fiches/x")));
            assertThat(une.at("/data/$ref").asText()).endsWith("/Fiche");

            JsonNode liste = suivre(doc, reponse(doc, "/fiches", "application/json")).path("properties");
            JsonNode envoyee = lire(mvc, "/fiches");
            assertThat(champs(liste)).containsExactlyInAnyOrderElementsOf(champs(envoyee));
            assertThat(champs(liste.at("/data/properties"))).containsExactlyInAnyOrderElementsOf(champs(envoyee.path("data")));
            assertThat(liste.at("/data/properties/content/items/$ref").asText()).endsWith("/Fiche");
        });
    }

    @Test
    @DisplayName("La pagination se demande par page, size et sort, avec la taille par défaut du point d'entrée")
    void pagination() {
        avecLaDocumentation((mvc, doc) -> {
            JsonNode registre = doc.at("/paths/~1registre/get/parameters");
            assertThat(registre.findValuesAsText("name")).containsExactly("page", "size", "sort");
            assertThat(registre.get(1).at("/schema/default").asInt()).isEqualTo(25);
            JsonNode liste = doc.at("/paths/~1fiches/get/parameters");
            assertThat(liste.findValuesAsText("name")).containsExactly("page", "size");
            assertThat(liste.get(1).at("/schema/default").asInt()).isEqualTo(10);

            JsonNode page = suivre(doc, reponse(doc, "/registre", "application/json"));
            assertThat(page.at("/properties/data/properties/content/items/$ref").asText()).endsWith("/Fiche");
            assertThat(champs(doc.at("/components/schemas"))).contains("Fiche", "ReponsePageFiche", "ReponseErreur")
                    .doesNotContain("Pageable", "PageableObject", "SortObject", "PageFiche");
        });
    }

    @Test
    @DisplayName("Un fichier est annoncé comme un fichier, et un refus avec son message")
    void fichierEtRefus() {
        avecLaDocumentation((mvc, doc) -> {
            assertThat(reponse(doc, "/export", "application/octet-stream").path("format").asText()).isEqualTo("binary");
            assertThat(doc.at("/paths/~1export/get/responses/4XX/content/application~1json/schema/$ref").asText()).endsWith("/ReponseErreur");
        });
    }
}
