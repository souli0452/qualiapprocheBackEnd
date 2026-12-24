package com.qualiapproche.contexte.service;

import com.qualiapproche.contexte.dto.ComparaisonDto;
import com.qualiapproche.contexte.dto.EcartDto;
import com.qualiapproche.contexte.dto.PertinenceValidee;
import com.qualiapproche.contexte.dto.VersionDto;
import com.qualiapproche.contexte.entities.Categorie;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.LigneDeJournal;
import com.qualiapproche.contexte.entities.Repere;
import com.qualiapproche.contexte.enumeration.Horizon;
import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.OrigineEnjeu;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.SensInfluence;
import com.qualiapproche.contexte.enumeration.Tendance;
import com.qualiapproche.contexte.enumeration.TypeEnjeu;
import com.qualiapproche.contexte.repository.CategorieRepository;
import com.qualiapproche.contexte.repository.JournalRepository;
import com.qualiapproche.contexte.repository.RepereRepository;
import com.qualiapproche.contexte.repository.RevueRepository;
import com.qualiapproche.contexte.utils.Saisie;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Les versions d'une fiche, reconstituées du journal (US-ENJ-17) : partant de la fiche actuelle, chaque
 * modification défaite rend l'état d'avant. Rien n'est stocké en double, et le journal suffit à la preuve.
 */
@Service
@RequiredArgsConstructor
public class VersionsService {

    /** Les lignes d'un même enregistrement se suivent à quelques millisecondes. */
    private static final Duration UN_MEME_GESTE = Duration.ofSeconds(1);

    private static final Map<String, String> LIBELLES = libelles();

    private final AccesAuxEnjeux acces;
    private final JournalRepository journal;
    private final CategorieRepository categories;
    private final RepereRepository reperes;
    private final RevueRepository revues;

    /** Un état de la fiche et le geste qui l'a produit. */
    private record Version(VersionDto dto, Map<String, String> etat) {
    }

    @Transactional(readOnly = true)
    public List<VersionDto> liste(UUID enjeuId) {
        return versions(acces.exiger(enjeuId)).stream().map(Version::dto).toList();
    }

    @Transactional(readOnly = true)
    public ComparaisonDto comparer(UUID enjeuId, int de, int vers) {
        Enjeu enjeu = acces.exiger(enjeuId);
        List<Version> versions = versions(enjeu);
        Version premiere = exiger(versions, de);
        Version seconde = exiger(versions, vers);
        List<EcartDto> ecarts = new ArrayList<>();
        seconde.etat().forEach((champ, apres) -> {
            String avant = premiere.etat().get(champ);
            if (!Objects.equals(avant, apres)) {
                ecarts.add(new EcartDto(champ, LIBELLES.getOrDefault(champ, champ), lisible(enjeu, champ, avant), lisible(enjeu, champ, apres)));
            }
        });
        return new ComparaisonDto(premiere.dto(), seconde.dto(), ecarts);
    }

    /** De la première à l'actuelle. */
    private List<Version> versions(Enjeu enjeu) {
        Map<String, String> etat = new LinkedHashMap<>();
        enjeu.releve().forEach((champ, valeur) -> etat.put(champ, valeur == null ? null : valeur.toString()));
        PertinenceValidee.de(enjeu, revues.findByEnjeuIdAndDateClotureIsNull(enjeu.getId()).orElse(null)).releve()
                .forEach((champ, valeur) -> etat.put(champ, valeur == null ? null : valeur.toString()));
        List<LigneDeJournal> lignes = journal.findAllByDirectionIdAndEntiteIdOrderByCreatedAtDesc(enjeu.getDirectionId(), enjeu.getId())
                .stream().filter(l -> l.getChamp() != null && etat.containsKey(l.getChamp())).toList();
        Deque<Version> versions = new ArrayDeque<>();
        int i = 0;
        List<List<LigneDeJournal>> gestes = new ArrayList<>();
        while (i < lignes.size()) {
            List<LigneDeJournal> geste = new ArrayList<>();
            LigneDeJournal premiere = lignes.get(i);
            while (i < lignes.size() && memeGeste(premiere, lignes.get(i))) {
                geste.add(lignes.get(i++));
            }
            gestes.add(geste);
        }
        int numero = gestes.size() + 1;
        for (List<LigneDeJournal> geste : gestes) {
            versions.addFirst(new Version(new VersionDto(numero--, geste.getFirst().getCreatedAt(), geste.getFirst().getCurrentUserfullName(),
                    geste.stream().map(l -> LIBELLES.getOrDefault(l.getChamp(), l.getChamp())).distinct().sorted().toList()),
                    new LinkedHashMap<>(etat)));
            geste.forEach(l -> etat.put(l.getChamp(), l.getAncienneValeur()));
        }
        versions.addFirst(new Version(new VersionDto(1, enjeu.getCreatedAt(), enjeu.getCurrentUserfullName(), List.of()), etat));
        return List.copyOf(versions);
    }

    private static boolean memeGeste(LigneDeJournal a, LigneDeJournal b) {
        return Objects.equals(a.getCreatedById(), b.getCreatedById())
                && Duration.between(b.getCreatedAt(), a.getCreatedAt()).compareTo(UN_MEME_GESTE) < 0;
    }

    private static Version exiger(List<Version> versions, int numero) {
        if (numero < 1 || numero > versions.size()) {
            throw Saisie.introuvable("Cet enjeu a " + versions.size() + " version(s) : la version " + numero + " n'existe pas.");
        }
        return versions.get(numero - 1);
    }

    /** Une catégorie ou un repère se lit par son nom, une valeur de liste par son libellé. */
    private String lisible(Enjeu enjeu, String champ, String valeur) {
        if (valeur == null || valeur.isBlank() || "[]".equals(valeur)) {
            return null;
        }
        return switch (champ) {
            case "categorie", "sousCategorie" -> categories.findById(UUID.fromString(valeur)).map(Categorie::getLibelle).orElse(valeur);
            case "reperes" -> {
                Set<UUID> ids = Arrays.stream(valeur.replaceAll("[\\[\\] ]", "").split(",")).map(UUID::fromString).collect(Collectors.toSet());
                yield reperes.findAllByDirectionIdAndIdIn(enjeu.getDirectionId(), ids).stream().map(Repere::getLibelle).sorted()
                        .collect(Collectors.joining(", "));
            }
            case "type" -> TypeEnjeu.valueOf(valeur).libelle();
            case "sens" -> SensInfluence.valueOf(valeur).libelle();
            case "origine" -> OrigineEnjeu.valueOf(valeur).libelle();
            case "horizon" -> Horizon.valueOf(valeur).libelle();
            case "tendance" -> Tendance.valueOf(valeur).libelle();
            case "pertinence" -> NiveauPertinence.valueOf(valeur).libelle();
            case "priorite" -> Priorite.valueOf(valeur).libelle();
            case "lieClimat", "confidentiel" -> Boolean.parseBoolean(valeur) ? "Oui" : "Non";
            default -> valeur;
        };
    }

    private static Map<String, String> libelles() {
        Map<String, String> l = new HashMap<>();
        l.put("intitule", "Intitulé");
        l.put("description", "Description");
        l.put("type", "Type");
        l.put("categorie", "Catégorie");
        l.put("sousCategorie", "Sous-catégorie");
        l.put("sens", "Nature de l'influence");
        l.put("origine", "Origine");
        l.put("originePrecision", "Précision de l'origine");
        l.put("dateIdentification", "Date d'identification");
        l.put("horizon", "Horizon");
        l.put("tendance", "Tendance");
        l.put("lieClimat", "Lien avec les changements climatiques");
        l.put("lieClimatExplication", "Explication du lien climatique");
        l.put("confidentiel", "Confidentiel");
        l.put("influence", "Influence");
        l.put("responsable", "Responsable");
        l.put("surveillant", "Responsable de surveillance");
        l.put("modalitesSurveillance", "Modalités de surveillance");
        l.put("frequenceMois", "Fréquence de revue (mois)");
        l.put("evolutionConstatee", "Évolution constatée");
        l.put("entites", "Entités");
        l.put("processus", "Processus");
        l.put("reperes", "Orientations et résultats attendus");
        l.put("pertinence", "Pertinence validée");
        l.put("priorite", "Priorité validée");
        return Map.copyOf(l);
    }
}
