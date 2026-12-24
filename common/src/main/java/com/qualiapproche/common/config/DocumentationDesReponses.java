package com.qualiapproche.common.config;

import com.qualiapproche.common.response.ApiResponse;
import io.swagger.v3.core.util.Json;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.BooleanSchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.parameters.QueryParameter;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.core.ResolvableType;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.method.HandlerMethod;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Décrit les réponses telles qu'elles partent.
 *
 * <p>{@link GlobalResponseHandler} met chaque réponse dans une enveloppe et pagine chaque liste après
 * coup : la documentation, déduite des contrôleurs, annonçait donc un corps que personne ne reçoit.
 * Les deux classes changent ensemble.</p>
 */
@Component
public class DocumentationDesReponses implements OperationCustomizer, OpenApiCustomizer {

    private static final String JSON = org.springframework.http.MediaType.APPLICATION_JSON_VALUE;
    private static final String BINAIRE = org.springframework.http.MediaType.APPLICATION_OCTET_STREAM_VALUE;
    private static final String QUELCONQUE = org.springframework.http.MediaType.ALL_VALUE;
    private static final String REFERENCES = "#/components/schemas/";
    private static final String ERREUR = "ReponseErreur";
    /** Les tailles de page de {@link GlobalResponseHandler} et de Spring Data, faute de demande. */
    private static final int TAILLE_DES_LISTES = 10;
    private static final int TAILLE_DES_PAGES = 20;

    /** Porté par l'opération le temps de la rédaction, puis retiré. */
    private static final String FORME = "x-forme";

    /** Ce que {@link GlobalResponseHandler} fait d'un corps. */
    private enum Forme { TEL_QUEL, FICHIER, OBJET, LISTE, PAGE }

    @Override
    public Operation customize(Operation operation, HandlerMethod methode) {
        ResolvableType rendu = ResolvableType.forMethodParameter(methode.getReturnType());
        if (HttpEntity.class.isAssignableFrom(rendu.toClass())) {
            rendu = rendu.as(HttpEntity.class).getGeneric(0);
        }
        Forme forme = forme(rendu.toClass());
        parametrerLaPage(operation, methode, forme);
        // Les modèles ne sont pas encore tous connus, et springdoc retire ceux qu'il croit inutiles : la suite attend.
        operation.addExtension(FORME, forme);
        return operation;
    }

    private static Forme forme(Class<?> type) {
        if (type == byte[].class || Resource.class.isAssignableFrom(type)) {
            return Forme.FICHIER;
        }
        if (type == String.class || type == ApiResponse.class) {
            return Forme.TEL_QUEL;
        }
        return Page.class.isAssignableFrom(type) ? Forme.PAGE : List.class.isAssignableFrom(type) ? Forme.LISTE : Forme.OBJET;
    }

    /** Spring Data annonce sa page comme un seul paramètre objet, que personne ne sait envoyer. */
    private static void parametrerLaPage(Operation operation, HandlerMethod methode, Forme forme) {
        List<Parameter> parametres = new ArrayList<>(Objects.requireNonNullElse(operation.getParameters(), List.of()));
        boolean pageable = parametres.removeIf(p -> p.getSchema() != null && (REFERENCES + "Pageable").equals(p.getSchema().get$ref()));
        boolean deja = parametres.stream().anyMatch(p -> "page".equals(p.getName()) || "size".equals(p.getName()));
        if (!pageable && forme != Forme.LISTE || deja) {
            return;
        }
        int taille = !pageable ? TAILLE_DES_LISTES : Arrays.stream(methode.getMethodParameters())
                .map(p -> p.getParameterAnnotation(PageableDefault.class)).filter(Objects::nonNull)
                .map(PageableDefault::size).findFirst().orElse(TAILLE_DES_PAGES);
        parametres.add(new QueryParameter().name("page").required(false).description("Rang de la page ; la première est 0.")
                .schema(new IntegerSchema()._default(0)));
        parametres.add(new QueryParameter().name("size").required(false)
                .description("Éléments par page : " + taille + " si rien n'est demandé. Lire « totalElements » pour savoir s'il en reste.")
                .schema(new IntegerSchema()._default(taille)));
        if (pageable && forme == Forme.PAGE) {
            parametres.add(new QueryParameter().name("sort").required(false).description("Champ, puis sens. Répétable.")
                    .example("createdAt,desc").schema(new ArraySchema().items(new StringSchema())));
        }
        operation.setParameters(parametres);
    }

    @Override
    public void customise(OpenAPI api) {
        if (api.getComponents() == null) {
            api.setComponents(new Components());
        }
        Components modeles = api.getComponents();
        if (api.getPaths() != null) {
            api.getPaths().values().stream().flatMap(chemin -> chemin.readOperations().stream()).forEach(o -> repondre(o, modeles));
        }
        modeles.addSchemas(ERREUR, enveloppe(new ObjectSchema().nullable(true).description("Toujours nul."),
                "Ce qu'il faut corriger, à montrer tel quel.", "L'intitulé est obligatoire.", 400));
        // Les pages de Spring Data ne partent jamais telles quelles : les laisser ferait croire le contraire.
        modeles.getSchemas().values().removeIf(modele -> modele.getProperties() != null && modele.getProperties().containsKey("pageable"));
        for (String nom : List.of("Pageable", "PageableObject", "SortObject")) {
            if (!Json.pretty(api).contains('"' + REFERENCES + nom + '"')) {
                modeles.getSchemas().remove(nom);
            }
        }
    }

    private static void repondre(Operation operation, Components modeles) {
        Object forme = operation.getExtensions() == null ? null : operation.getExtensions().remove(FORME);
        if (!(forme instanceof Forme connue) || operation.getResponses() == null) {
            return;
        }
        operation.getResponses().forEach((code, reponse) -> {
            if (code.startsWith("2") && reponse.getContent() != null && reponse.getContent().size() == 1) {
                reponse.setContent(contenu(reponse.getContent(), connue, modeles));
            }
        });
        if (operation.getResponses().keySet().stream().noneMatch(c -> c.startsWith("4"))) {
            operation.getResponses().addApiResponse("4XX", new io.swagger.v3.oas.models.responses.ApiResponse()
                    .description("Refus. « message » dit quoi corriger, en français ; « data » est nul. 400 : saisie refusée ; 401 : "
                            + "jeton absent ou expiré, le corps peut être vide ; 403 : droit manquant ; 404 : introuvable ; "
                            + "409 : l'état du dossier l'interdit.")
                    .content(new Content().addMediaType(JSON, new MediaType().schema(reference(ERREUR)))));
        }
    }

    private static Content contenu(Content annonce, Forme forme, Components modeles) {
        Map.Entry<String, MediaType> seul = annonce.entrySet().iterator().next();
        Schema<?> schema = seul.getValue().getSchema();
        boolean quelconque = QUELCONQUE.equals(seul.getKey());
        if (forme == Forme.FICHIER) {
            return new Content().addMediaType(quelconque ? BINAIRE : seul.getKey(),
                    seul.getValue().schema(new StringSchema().format("binary")));
        }
        if (schema == null || forme == Forme.TEL_QUEL && "string".equals(schema.getType())) {
            return annonce;
        }
        return new Content().addMediaType(quelconque ? JSON : seul.getKey(),
                seul.getValue().schema(forme == Forme.TEL_QUEL ? schema : enveloppe(schema, forme, modeles)));
    }

    /** L'enveloppe porte un nom quand son contenu en a un : un client engendré d'ici aura des types lisibles. */
    private static Schema<?> enveloppe(Schema<?> contenu, Forme forme, Components modeles) {
        boolean enPage = forme != Forme.OBJET;
        Schema<?> element = enPage ? element(contenu, modeles) : contenu;
        Schema<?> enveloppe = enveloppeDe(enPage ? pageDe(element) : contenu);
        String nom = nom(element);
        if (nom == null) {
            return enveloppe;
        }
        // Une liste et une page du même objet partent sous la même forme : elles partagent leur nom.
        String complet = "Reponse" + (enPage ? "Page" : "") + nom;
        modeles.addSchemas(complet, enveloppe);
        return reference(complet);
    }

    private static Schema<?> element(Schema<?> contenu, Components modeles) {
        Schema<?> liste = contenu;
        if (contenu.get$ref() != null) {
            Schema<?> page = modeles.getSchemas() == null ? null : modeles.getSchemas().get(nom(contenu));
            liste = page == null || page.getProperties() == null ? contenu : page.getProperties().get("content");
        }
        return liste == null || liste.getItems() == null ? contenu : liste.getItems();
    }

    private static String nom(Schema<?> schema) {
        if (schema.get$ref() != null) {
            return schema.get$ref().substring(schema.get$ref().lastIndexOf('/') + 1);
        }
        return schema.getType() == null || "object".equals(schema.getType()) || "array".equals(schema.getType()) ? null
                : StringUtils.capitalize(schema.getType());
    }

    private static Schema<?> pageDe(Schema<?> element) {
        return new ObjectSchema()
                .addProperty("content", new ArraySchema().items(element).description("Les éléments de cette page, et eux seuls."))
                .addProperty("pageNumber", new IntegerSchema().description("Rang de cette page ; la première est 0.").example(0))
                .addProperty("pageSize", new IntegerSchema().example(TAILLE_DES_LISTES))
                .addProperty("totalElements", new IntegerSchema().format("int64").description("Toutes pages confondues.").example(137))
                .addProperty("totalPages", new IntegerSchema().example(14))
                .addProperty("last", new BooleanSchema().description("Cette page est-elle la dernière ?"));
    }

    private static Schema<?> enveloppeDe(Schema<?> contenu) {
        return enveloppe(contenu, "L'issue de l'appel ; pour le diagnostic, pas pour l'écran.", "Opération réussie", 200);
    }

    private static Schema<?> enveloppe(Schema<?> contenu, String sens, String exemple, int code) {
        return new ObjectSchema()
                .addProperty("message", new StringSchema().description(sens).example(exemple))
                .addProperty("data", contenu)
                .addProperty("statusCode", new IntegerSchema().example(code));
    }

    private static Schema<?> reference(String nom) {
        return new Schema<>().$ref(REFERENCES + nom);
    }
}
