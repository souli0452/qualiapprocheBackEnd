package com.qualiapproche.contexte.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.contexte.dto.FiltreEnjeux;
import com.qualiapproche.contexte.dto.VueDto;
import com.qualiapproche.contexte.dto.VueSaisie;
import com.qualiapproche.contexte.entities.VueDuRegistre;
import com.qualiapproche.contexte.repository.VueDuRegistreRepository;
import com.qualiapproche.contexte.utils.Saisie;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/** Les vues qu'une personne garde du registre : des filtres sous un nom, qu'elle seule retrouve. */
@Service
@RequiredArgsConstructor
public class VuesDuRegistreService {

    private static final int NOM_MAX = 80;
    private static final int VUES_MAX = 30;

    private final VueDuRegistreRepository depot;
    private final ObjectMapper json;

    @Transactional(readOnly = true)
    public List<VueDto> miennes() {
        return depot.findAllByDirectionIdAndUtilisateurIdOrderByNom(DirectionCourante.exiger(), moi()).stream().map(this::versDto).toList();
    }

    @Transactional
    public VueDto creer(VueSaisie saisie) {
        VueDuRegistre vue = new VueDuRegistre();
        vue.setDirectionId(DirectionCourante.exiger());
        vue.setUtilisateurId(moi());
        return enregistrer(vue, saisie);
    }

    @Transactional
    public VueDto modifier(UUID id, VueSaisie saisie) {
        return enregistrer(exiger(id), saisie);
    }

    @Transactional
    public void supprimer(UUID id) {
        depot.delete(exiger(id));
    }

    private VueDto enregistrer(VueDuRegistre vue, VueSaisie saisie) {
        String nom = Saisie.obligatoire(saisie.nom(), NOM_MAX, "Le nom de la vue");
        if (saisie.filtres() == null) {
            throw Saisie.refus("Une vue garde les filtres du registre : aucun n'a été transmis.");
        }
        List<VueDuRegistre> autres = depot.findAllByDirectionIdAndUtilisateurIdOrderByNom(vue.getDirectionId(), vue.getUtilisateurId())
                .stream().filter(v -> !v.getId().equals(vue.getId())).toList();
        if (autres.stream().anyMatch(v -> v.getNom().equalsIgnoreCase(nom))) {
            throw Saisie.conflit("Vous avez déjà une vue « " + nom + " ».");
        }
        if (autres.size() >= VUES_MAX) {
            throw Saisie.conflit("Vous gardez déjà " + VUES_MAX + " vues : supprimez-en une.");
        }
        vue.setNom(nom);
        try {
            vue.setFiltres(json.writeValueAsString(saisie.filtres()));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Filtres de la vue « " + nom + " » illisibles", e);
        }
        return versDto(depot.save(vue));
    }

    private VueDuRegistre exiger(UUID id) {
        return depot.findByIdAndDirectionIdAndUtilisateurId(id, DirectionCourante.exiger(), moi())
                .orElseThrow(() -> Saisie.introuvable("Aucune de vos vues ne porte cet identifiant : " + id));
    }

    private VueDto versDto(VueDuRegistre v) {
        try {
            return new VueDto(v.getId(), v.getNom(), json.readValue(v.getFiltres(), FiltreEnjeux.class));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Vue " + v.getId() + " illisible", e);
        }
    }

    private static String moi() {
        String moi = SecurityUtils.getCurrentUserId();
        if (moi == null) {
            throw new BusinessException("Une vue appartient à une personne : connectez-vous.", HttpStatus.FORBIDDEN);
        }
        return moi;
    }
}
