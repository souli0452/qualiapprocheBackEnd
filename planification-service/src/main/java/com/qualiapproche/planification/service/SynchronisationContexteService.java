package com.qualiapproche.planification.service;

import com.qualiapproche.common.enumeration.GraviteNotification;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.planification.dto.BasculeSaisie;
import com.qualiapproche.planification.dto.ImportPartiesSaisie;
import com.qualiapproche.planification.dto.OuvertureAlerte;
import com.qualiapproche.planification.dto.SourceReferentielDto;
import com.qualiapproche.planification.entities.EnjeuRef;
import com.qualiapproche.planification.entities.ExigencePIRef;
import com.qualiapproche.planification.entities.LienContexte;
import com.qualiapproche.planification.entities.PartieInteresseeRef;
import com.qualiapproche.planification.entities.SourceReferentiel;
import com.qualiapproche.planification.enumeration.ImportanceContexte;
import com.qualiapproche.planification.enumeration.NatureAlerte;
import com.qualiapproche.planification.enumeration.TypeReferentiel;
import com.qualiapproche.planification.repository.EnjeuRefRepository;
import com.qualiapproche.planification.repository.ExigencePIRefRepository;
import com.qualiapproche.planification.repository.LienContexteRepository;
import com.qualiapproche.planification.repository.PartieInteresseeRefRepository;
import com.qualiapproche.planification.repository.SourceReferentielRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SynchronisationContexteService {

    private final EnjeuRefRepository enjeux;
    private final PartieInteresseeRefRepository parties;
    private final ExigencePIRefRepository exigences;
    private final LienContexteRepository liens;
    private final SourceReferentielRepository sources;
    private final FournisseursContexte fournisseurs;
    private final AdaptateurTransitoire transitoire;
    private final AlerteSurveillanceService alertes;

    @Transactional
    public List<EnjeuRef> importerEnjeux(List<IFournisseurEnjeux.EnjeuExterne> importes) {
        UUID directionId = DirectionCourante.exiger();
        transitoire.importerEnjeux(directionId, importes);
        if (AdaptateurTransitoire.SOURCE.equals(source(directionId, TypeReferentiel.ENJEUX))) {
            return synchroniserEnjeux(directionId, AdaptateurTransitoire.SOURCE);
        }
        return enjeux.findAllByDirectionIdAndObsoleteFalseOrderByLibelle(directionId);
    }

    @Transactional
    public List<PartieInteresseeRef> importerParties(ImportPartiesSaisie saisie) {
        UUID directionId = DirectionCourante.exiger();
        ImportPartiesSaisie contenu = saisie == null ? new ImportPartiesSaisie(List.of(), List.of()) : saisie;
        transitoire.importerParties(directionId, contenu.parties(), contenu.exigences());
        if (AdaptateurTransitoire.SOURCE.equals(source(directionId, TypeReferentiel.PARTIES_INTERESSEES))) {
            synchroniserParties(directionId, AdaptateurTransitoire.SOURCE);
        }
        return parties.findAllByDirectionIdAndObsoleteFalseOrderByLibelle(directionId);
    }

    @Transactional
    public List<EnjeuRef> synchroniserEnjeux() {
        UUID directionId = DirectionCourante.exiger();
        return synchroniserEnjeux(directionId, source(directionId, TypeReferentiel.ENJEUX));
    }

    /** Relit les enjeux d'une direction qui a adopté le module Enjeux ; les autres gardent leur liste importée. */
    @Transactional
    public void surModificationDuModuleEnjeux(UUID directionId) {
        if (ModuleEnjeux.SOURCE.equals(source(directionId, TypeReferentiel.ENJEUX))) {
            synchroniserEnjeux(directionId, ModuleEnjeux.SOURCE);
        }
    }

    @Transactional
    public List<PartieInteresseeRef> synchroniserParties() {
        UUID directionId = DirectionCourante.exiger();
        return synchroniserParties(directionId, source(directionId, TypeReferentiel.PARTIES_INTERESSEES));
    }

    @Transactional
    public SourceReferentielDto basculerEnjeux(BasculeSaisie saisie) {
        UUID directionId = DirectionCourante.exiger();
        String source = sourceDemandee(saisie);
        synchroniserEnjeux(directionId, source);
        enregistrerSource(directionId, TypeReferentiel.ENJEUX, source);
        return new SourceReferentielDto(TypeReferentiel.ENJEUX, source, liens.countByDirectionId(directionId));
    }

    @Transactional
    public SourceReferentielDto basculerParties(BasculeSaisie saisie) {
        UUID directionId = DirectionCourante.exiger();
        String source = sourceDemandee(saisie);
        synchroniserParties(directionId, source);
        enregistrerSource(directionId, TypeReferentiel.PARTIES_INTERESSEES, source);
        return new SourceReferentielDto(TypeReferentiel.PARTIES_INTERESSEES, source, liens.countByDirectionId(directionId));
    }

    @Transactional(readOnly = true)
    public SourceReferentielDto sourceEnjeux() {
        UUID directionId = DirectionCourante.exiger();
        return new SourceReferentielDto(TypeReferentiel.ENJEUX, source(directionId, TypeReferentiel.ENJEUX),
                liens.countByDirectionId(directionId));
    }

    @Transactional(readOnly = true)
    public SourceReferentielDto sourceParties() {
        UUID directionId = DirectionCourante.exiger();
        return new SourceReferentielDto(TypeReferentiel.PARTIES_INTERESSEES,
                source(directionId, TypeReferentiel.PARTIES_INTERESSEES), liens.countByDirectionId(directionId));
    }

    @Transactional(readOnly = true)
    public List<EnjeuRef> enjeuxCaches() {
        return enjeux.findAllByDirectionIdAndObsoleteFalseOrderByLibelle(DirectionCourante.exiger());
    }

    @Transactional(readOnly = true)
    public List<PartieInteresseeRef> partiesCachees() {
        return parties.findAllByDirectionIdAndObsoleteFalseOrderByLibelle(DirectionCourante.exiger());
    }

    @Transactional(readOnly = true)
    public List<ExigencePIRef> exigencesCachees() {
        return exigences.findAllByDirectionIdAndObsoleteFalseOrderByLibelle(DirectionCourante.exiger());
    }

    private List<EnjeuRef> synchroniserEnjeux(UUID directionId, String source) {
        IFournisseurEnjeux fournisseur = fournisseurs.enjeux(source);
        Instant maintenant = Instant.now();
        Map<String, EnjeuRef> existants = enjeux.findAllByDirectionId(directionId).stream()
                .collect(Collectors.toMap(EnjeuRef::getIdExterne, Function.identity()));
        List<IFournisseurEnjeux.EnjeuExterne> externes = fournisseur.listerEnjeux(directionId);
        adopterLesHomonymes(existants, externes, fournisseur.source());
        Set<String> vus = new HashSet<>();
        for (IFournisseurEnjeux.EnjeuExterne externe : externes) {
            verifierIdentifiant(externe == null ? null : externe.idExterne());
            if (!vus.add(externe.idExterne())) {
                throw doublon(externe.idExterne());
            }
            EnjeuRef ref = existants.getOrDefault(externe.idExterne(), new EnjeuRef());
            boolean nouveau = ref.getId() == null;
            ImportanceContexte avant = ref.getImportance();
            ref.setDirectionId(directionId);
            ref.setIdExterne(externe.idExterne().strip());
            ref.setLibelle(obligatoire(externe.libelle(), "Le libellé de l'enjeu"));
            ref.setType(Objects.requireNonNull(externe.type(), "Le type de l'enjeu est obligatoire."));
            ref.setOrientation(externe.orientation());
            ref.setImportance(Objects.requireNonNull(externe.importance(), "L'importance de l'enjeu est obligatoire."));
            ref.setSource(fournisseur.source());
            ref.setSynchroniseLe(maintenant);
            if (externe.obsolete()) {
                supprimerEnjeu(ref, maintenant);
            } else {
                ref.setObsolete(false);
                EnjeuRef synchronise = enjeux.save(ref);
                if (!nouveau && avant != null && avant != externe.importance()) {
                    alerterEnjeu(synchronise, "Importance passée de " + avant + " à " + externe.importance(),
                            NatureAlerte.CONTEXTE_IMPORTANCE_MODIFIEE, maintenant);
                }
            }
        }
        existants.values().stream().filter(e -> !vus.contains(e.getIdExterne()) && !e.isObsolete())
                .forEach(e -> supprimerEnjeu(e, maintenant));
        return enjeux.findAllByDirectionIdAndObsoleteFalseOrderByLibelle(directionId);
    }

    /**
     * Au changement de source, les identifiants changent mais les enjeux restent : une référence de
     * l'ancienne source prend l'identifiant de l'enjeu nouveau qui porte le même intitulé, et garde
     * ainsi ses liens. Le module fait précéder l'intitulé de sa référence, d'où la comparaison de fin.
     */
    private static void adopterLesHomonymes(Map<String, EnjeuRef> existants, List<IFournisseurEnjeux.EnjeuExterne> externes,
                                            String source) {
        for (IFournisseurEnjeux.EnjeuExterne externe : externes) {
            if (externe == null || externe.idExterne() == null || externe.libelle() == null
                    || existants.containsKey(externe.idExterne())) {
                continue;
            }
            String libelle = externe.libelle().strip().toLowerCase();
            List<EnjeuRef> homonymes = existants.values().stream()
                    .filter(ref -> !source.equals(ref.getSource()) && !ref.isObsolete())
                    .filter(ref -> libelle.equals(ref.getLibelle().strip().toLowerCase())
                            || libelle.endsWith(" — " + ref.getLibelle().strip().toLowerCase()))
                    .toList();
            if (homonymes.size() == 1) {
                EnjeuRef ref = homonymes.getFirst();
                existants.remove(ref.getIdExterne());
                ref.setIdExterne(externe.idExterne());
                existants.put(externe.idExterne(), ref);
            }
        }
    }

    private List<PartieInteresseeRef> synchroniserParties(UUID directionId, String source) {
        IFournisseurPI fournisseur = fournisseurs.parties(source);
        Instant maintenant = Instant.now();
        Map<String, PartieInteresseeRef> existantes = parties.findAllByDirectionId(directionId).stream()
                .collect(Collectors.toMap(PartieInteresseeRef::getIdExterne, Function.identity()));
        Set<String> partiesVues = new HashSet<>();
        for (IFournisseurPI.PartieExterne externe : fournisseur.listerParties(directionId)) {
            verifierIdentifiant(externe == null ? null : externe.idExterne());
            if (!partiesVues.add(externe.idExterne())) {
                throw doublon(externe.idExterne());
            }
            PartieInteresseeRef ref = existantes.getOrDefault(externe.idExterne(), new PartieInteresseeRef());
            boolean nouvelle = ref.getId() == null;
            ImportanceContexte avant = ref.getInfluence();
            ref.setDirectionId(directionId);
            ref.setIdExterne(externe.idExterne().strip());
            ref.setLibelle(obligatoire(externe.libelle(), "Le libellé de la partie intéressée"));
            ref.setInfluence(Objects.requireNonNull(externe.influence(), "L'influence est obligatoire."));
            ref.setSource(fournisseur.source());
            ref.setSynchroniseLe(maintenant);
            if (externe.obsolete()) {
                supprimerPartie(ref, maintenant);
            } else {
                ref.setObsolete(false);
                PartieInteresseeRef synchronisee = parties.save(ref);
                if (!nouvelle && avant != null && avant != externe.influence()) {
                    alerterPartie(synchronisee, "Influence passée de " + avant + " à " + externe.influence(),
                            NatureAlerte.CONTEXTE_IMPORTANCE_MODIFIEE, maintenant);
                }
            }
        }
        existantes.values().stream().filter(p -> !partiesVues.contains(p.getIdExterne()) && !p.isObsolete())
                .forEach(p -> supprimerPartie(p, maintenant));
        synchroniserExigences(directionId, fournisseur, maintenant);
        return parties.findAllByDirectionIdAndObsoleteFalseOrderByLibelle(directionId);
    }

    private void synchroniserExigences(UUID directionId, IFournisseurPI fournisseur, Instant maintenant) {
        Map<String, ExigencePIRef> existantes = exigences.findAllByDirectionId(directionId).stream()
                .collect(Collectors.toMap(ExigencePIRef::getIdExterne, Function.identity()));
        Set<String> vues = new HashSet<>();
        for (IFournisseurPI.ExigenceExterne externe : fournisseur.listerExigences(directionId)) {
            verifierIdentifiant(externe == null ? null : externe.idExterne());
            if (!vues.add(externe.idExterne())) {
                throw doublon(externe.idExterne());
            }
            PartieInteresseeRef partie = parties.findByDirectionIdAndIdExterne(
                            directionId, verifierIdentifiant(externe.partieInteresseeIdExterne()))
                    .orElseThrow(() -> new BusinessException("La partie intéressée de l'exigence est introuvable : "
                            + externe.partieInteresseeIdExterne(), HttpStatus.BAD_REQUEST));
            ExigencePIRef ref = existantes.getOrDefault(externe.idExterne(), new ExigencePIRef());
            boolean nouvelle = ref.getId() == null;
            Boolean avant = ref.getSatisfaite();
            ref.setDirectionId(directionId);
            ref.setIdExterne(externe.idExterne().strip());
            ref.setPartieInteresseeId(partie.getId());
            ref.setLibelle(obligatoire(externe.libelle(), "Le libellé de l'exigence"));
            ref.setSatisfaite(externe.satisfaite());
            ref.setSource(fournisseur.source());
            ref.setSynchroniseLe(maintenant);
            if (externe.obsolete()) {
                supprimerExigence(ref, maintenant);
            } else {
                ref.setObsolete(false);
                ExigencePIRef synchronisee = exigences.save(ref);
                if (!nouvelle && Boolean.FALSE.equals(externe.satisfaite()) && !Objects.equals(avant, externe.satisfaite())) {
                    alerterExigence(synchronisee, "Exigence déclarée non satisfaite : " + synchronisee.getLibelle(),
                            NatureAlerte.EXIGENCE_NON_SATISFAITE, maintenant);
                }
            }
        }
        existantes.values().stream().filter(e -> !vues.contains(e.getIdExterne()) && !e.isObsolete())
                .forEach(e -> supprimerExigence(e, maintenant));
    }

    private void supprimerEnjeu(EnjeuRef ref, Instant maintenant) {
        if (ref.getId() == null || ref.isObsolete()) {
            return;
        }
        ref.setObsolete(true);
        enjeux.save(ref);
        List<LienContexte> lies = liens.findAllByDirectionIdAndEnjeuIdAndObsoleteFalse(ref.getDirectionId(), ref.getId());
        rendreObsoletes(lies, ref.getSource());
        alerter(lies, ref.getSource(), "Enjeu supprimé ou introuvable dans son module source : " + ref.getLibelle(),
                NatureAlerte.CONTEXTE_SUPPRIME, maintenant);
    }

    private void supprimerPartie(PartieInteresseeRef ref, Instant maintenant) {
        if (ref.getId() == null || ref.isObsolete()) {
            return;
        }
        ref.setObsolete(true);
        parties.save(ref);
        List<LienContexte> lies = liens.findAllByDirectionIdAndPartieInteresseeIdAndObsoleteFalse(
                ref.getDirectionId(), ref.getId());
        rendreObsoletes(lies, ref.getSource());
        alerter(lies, ref.getSource(), "Partie intéressée supprimée ou introuvable : " + ref.getLibelle(),
                NatureAlerte.CONTEXTE_SUPPRIME, maintenant);
    }

    private void supprimerExigence(ExigencePIRef ref, Instant maintenant) {
        if (ref.getId() == null || ref.isObsolete()) {
            return;
        }
        ref.setObsolete(true);
        exigences.save(ref);
        List<LienContexte> lies = liens.findAllByDirectionIdAndExigencePiIdAndObsoleteFalse(
                ref.getDirectionId(), ref.getId());
        rendreObsoletes(lies, ref.getSource());
        alerter(lies, ref.getSource(), "Exigence supprimée ou introuvable : " + ref.getLibelle(),
                NatureAlerte.CONTEXTE_SUPPRIME, maintenant);
    }

    private void alerterEnjeu(EnjeuRef ref, String detail, NatureAlerte nature, Instant maintenant) {
        alerter(liens.findAllByDirectionIdAndEnjeuIdAndObsoleteFalse(ref.getDirectionId(), ref.getId()),
                ref.getSource(), detail, nature, maintenant);
    }

    private void alerterPartie(PartieInteresseeRef ref, String detail, NatureAlerte nature, Instant maintenant) {
        alerter(liens.findAllByDirectionIdAndPartieInteresseeIdAndObsoleteFalse(ref.getDirectionId(), ref.getId()),
                ref.getSource(), detail, nature, maintenant);
    }

    private void alerterExigence(ExigencePIRef ref, String detail, NatureAlerte nature, Instant maintenant) {
        alerter(liens.findAllByDirectionIdAndExigencePiIdAndObsoleteFalse(ref.getDirectionId(), ref.getId()),
                ref.getSource(), detail, nature, maintenant);
    }

    private void alerter(List<LienContexte> lies, String source, String detail, NatureAlerte nature, Instant maintenant) {
        for (LienContexte lien : lies) {
            alertes.ouvrir(new OuvertureAlerte(lien.getDirectionId(), nature, lien.getElementType(), lien.getElementId(),
                    source, detail, nature + ":" + lien.getId() + ":" + maintenant, GraviteNotification.ATTENTION));
        }
    }

    private void rendreObsoletes(List<LienContexte> lies, String source) {
        for (LienContexte lien : lies) {
            lien.setObsolete(true);
            lien.setMotifObsolescence("Élément supprimé ou introuvable dans la source " + source);
        }
        liens.saveAll(lies);
    }

    private String source(UUID directionId, TypeReferentiel type) {
        return sources.findByDirectionIdAndTypeReferentiel(directionId, type)
                .map(SourceReferentiel::getSource).orElse(AdaptateurTransitoire.SOURCE);
    }

    private void enregistrerSource(UUID directionId, TypeReferentiel type, String source) {
        SourceReferentiel ref = sources.findByDirectionIdAndTypeReferentiel(directionId, type)
                .orElseGet(SourceReferentiel::new);
        ref.setDirectionId(directionId);
        ref.setTypeReferentiel(type);
        ref.setSource(source);
        sources.save(ref);
    }

    private static String sourceDemandee(BasculeSaisie saisie) {
        return obligatoire(saisie == null ? null : saisie.source(), "La source du référentiel");
    }

    private static String verifierIdentifiant(String valeur) {
        return obligatoire(valeur, "L'identifiant externe");
    }

    private static String obligatoire(String valeur, String champ) {
        if (valeur == null || valeur.isBlank()) {
            throw new BusinessException(champ + " est obligatoire.", HttpStatus.BAD_REQUEST);
        }
        return valeur.strip();
    }

    private static BusinessException doublon(String idExterne) {
        return new BusinessException("L'identifiant externe apparaît plusieurs fois dans l'import : " + idExterne,
                HttpStatus.BAD_REQUEST);
    }
}
