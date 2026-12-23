package com.qualiapproche.planification.service;

import com.qualiapproche.common.dto.NiveauNonConformiteDto;
import com.qualiapproche.common.dto.NonConformiteDto;
import com.qualiapproche.common.dto.StructureDto;
import com.qualiapproche.common.dto.TypeNonConformiteDto;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.planification.client.AmeliorationClient;
import com.qualiapproche.planification.client.ReferentielClient;
import com.qualiapproche.planification.dto.ChoixDto;
import com.qualiapproche.planification.dto.DeclarationNcDto;
import com.qualiapproche.planification.dto.DeclarationNcSaisie;
import com.qualiapproche.planification.dto.PropositionDeNcDto;
import com.qualiapproche.planification.entities.AlertePilotage;
import com.qualiapproche.planification.entities.DeclenchementNC;
import com.qualiapproche.planification.entities.EvaluationIndicateur;
import com.qualiapproche.planification.entities.Indicateur;
import com.qualiapproche.planification.entities.PeriodeMesure;
import com.qualiapproche.planification.entities.UniteMesure;
import com.qualiapproche.planification.enumeration.ActionJournal;
import com.qualiapproche.planification.enumeration.StatutAlerte;
import com.qualiapproche.planification.repository.AlertePilotageRepository;
import com.qualiapproche.planification.repository.DeclenchementNCRepository;
import com.qualiapproche.planification.repository.EvaluationIndicateurRepository;
import com.qualiapproche.planification.repository.PeriodeMesureRepository;
import com.qualiapproche.planification.repository.UniteMesureRepository;
import com.qualiapproche.planification.utils.CodesPilotage;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Déclarer une non-conformité à partir de l'écart d'un indicateur (UC-17).
 *
 * <p>La NC est créée par l'API du module Non-conformités, sous le nom du déclarant — pilote ou
 * copilote du processus —, et soumise d'emblée : elle suit ensuite son propre circuit, où l'analyse
 * des causes et le plan d'action se font. Le pilotage ne garde que le lien
 * ({@link DeclenchementNC}), qui empêche de déclarer deux fois le même écart.</p>
 *
 * <p>Si le module ne répond pas, rien n'est créé : l'écran garde la saisie (exception 4a).</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeclarationNcService {

    static final String ENTITE = "DeclenchementNC";
    private static final int TAILLE_LISTE = 200;
    private static final int DERNIERES_VALEURS = 3;

    private final IndicateurService indicateurs;
    private final EvaluationIndicateurRepository evaluations;
    private final PeriodeMesureRepository periodes;
    private final UniteMesureRepository unites;
    private final ProcessusService processus;
    private final ReferentielClient referentiel;
    private final AmeliorationClient amelioration;
    private final DeclenchementNCRepository declenchements;
    private final AlertePilotageRepository alertes;
    private final Journal journal;

    /** Le formulaire pré-rempli : processus, origine « Revue de processus », gravité proposée, description de l'écart. */
    @Transactional(readOnly = true)
    public PropositionDeNcDto proposition(UUID indicateurId) {
        Indicateur indicateur = declarable(indicateurId);
        EvaluationIndicateur ecart = ecartEnCours(indicateur);
        StructureDto structure = structure(indicateur.getStructureId());
        List<ChoixDto> types = appelerLeModule(() -> amelioration.types(TAILLE_LISTE).content()).stream()
                .map(t -> new ChoixDto(t.getId(), t.getLibelle(), null)).toList();
        List<NiveauNonConformiteDto> niveaux = appelerLeModule(() -> amelioration.niveaux(TAILLE_LISTE).content());
        UUID typePropose = types.stream()
                .filter(t -> t.libelle() != null && t.libelle().toLowerCase(Locale.ROOT).contains("revue de processus"))
                .map(ChoixDto::id).findFirst().orElse(null);
        UUID gravitePropose = niveaux.stream().filter(n -> n.getScore() != null)
                .max(Comparator.comparing(NiveauNonConformiteDto::getScore)).map(NiveauNonConformiteDto::getId).orElse(null);
        return new PropositionDeNcDto(indicateur.getId(), indicateur.getCode(), indicateur.getStructureId(),
                structure.getLibelleLong(), libelle(ecart.getPeriodeMesureId()), decrire(indicateur, structure), types,
                typePropose, niveaux.stream().map(n -> new ChoixDto(n.getId(), n.getLibelle(), n.getCouleur())).toList(),
                gravitePropose, declenchements.findByIndicateurIdAndPeriodeMesureId(indicateur.getId(), ecart.getPeriodeMesureId())
                .map(this::versDto).orElse(null));
    }

    /** Crée la NC dans son module, la soumet, et garde le lien ; l'alerte d'origine est traitée. */
    @Transactional
    public DeclarationNcDto declarer(UUID indicateurId, DeclarationNcSaisie saisie) {
        Indicateur indicateur = declarable(indicateurId);
        EvaluationIndicateur ecart = ecartEnCours(indicateur);
        if (saisie == null || saisie.description() == null || saisie.description().isBlank()) {
            throw new BusinessException("La description est obligatoire.", HttpStatus.BAD_REQUEST);
        }
        if (saisie.typeNonConformiteId() == null || saisie.niveauNonConformiteId() == null) {
            throw new BusinessException("L'origine et la gravité de la NC sont obligatoires.", HttpStatus.BAD_REQUEST);
        }
        declenchements.findByIndicateurIdAndPeriodeMesureId(indicateur.getId(), ecart.getPeriodeMesureId())
                .ifPresent(d -> {
                    throw new BusinessException("Cet écart a déjà fait déclarer la NC " + d.getNumeroNc() + ".", HttpStatus.CONFLICT);
                });

        TypeNonConformiteDto type = appelerLeModule(() -> amelioration.types(TAILLE_LISTE).content()).stream()
                .filter(t -> saisie.typeNonConformiteId().equals(t.getId())).findFirst()
                .orElseThrow(() -> new BusinessException("Cette origine de NC n'existe pas.", HttpStatus.BAD_REQUEST));
        NiveauNonConformiteDto niveau = appelerLeModule(() -> amelioration.niveaux(TAILLE_LISTE).content()).stream()
                .filter(n -> saisie.niveauNonConformiteId().equals(n.getId())).findFirst()
                .orElseThrow(() -> new BusinessException("Cette gravité de NC n'existe pas.", HttpStatus.BAD_REQUEST));
        StructureDto structure = structure(indicateur.getStructureId());
        String periode = libelle(ecart.getPeriodeMesureId());

        NonConformiteDto nc = NonConformiteDto.builder()
                .justification(saisie.description().strip())
                .structureSoumissionId(indicateur.getStructureId().toString())
                .structureSoumissionLibelle(structure.getLibelleLong() != null ? structure.getLibelleLong() : structure.getLibelleCourt())
                .nomProcessus(structure.getLibelleLong())
                .typeProcessusId(structure.getTypeProcessusId())
                .typeProcessusLibelle(structure.getTypeProcessusLibelle())
                .typeNonConformiteId(type.getId())
                .typeNonConformiteLibelle(type.getLibelle())
                .niveauNonConformiteId(niveau.getId())
                .niveauNonConformiteLibelle(niveau.getLibelle())
                .originNonConformiteLibelle("Revue de processus — " + indicateur.getCode() + " · " + periode)
                .build();
        NonConformiteDto creee = appelerLeModule(() -> amelioration.creer(nc, true));

        DeclenchementNC declenchement = DeclenchementNC.builder().indicateurId(indicateur.getId())
                .periodeMesureId(ecart.getPeriodeMesureId()).structureId(indicateur.getStructureId())
                .alertePilotageId(saisie.alerteId()).nonConformiteId(creee.getId()).numeroNc(creee.getNumeroReference())
                .declencheParId(SecurityUtils.getAuteurId()).declencheParNom(SecurityUtils.getAuteurNom())
                .dateDeclenchement(LocalDateTime.now()).build();
        DeclenchementNC enregistre = declenchements.save(declenchement);
        traiterLAlerte(saisie.alerteId(), indicateur);
        journal.action(new Journal.Objet(ENTITE, enregistre.getId(), indicateur.getCode(), indicateur.getStructureId(),
                indicateur.getDirectionId()), ActionJournal.CREATION, "nonConformite", null, creee.getNumeroReference());
        return versDto(enregistre);
    }

    /** L'indicateur, si l'appelant est pilote ou copilote de son processus et qu'il est encore suivi. */
    private Indicateur declarable(UUID indicateurId) {
        Indicateur indicateur = indicateurs.deLaDirection(indicateurId);
        processus.exigerAcces(indicateur.getStructureId());
        if (!processus.estPiloteOuCopilote(indicateur.getStructureId())) {
            throw new BusinessException("La déclaration d'une NC depuis le pilotage revient au pilote et au copilote du processus.",
                    HttpStatus.FORBIDDEN);
        }
        if (!indicateur.isActif()) {
            throw new BusinessException("L'indicateur " + indicateur.getCode() + " n'est plus suivi.", HttpStatus.CONFLICT);
        }
        return indicateur;
    }

    /** La dernière évaluation de l'indicateur, si elle est « non atteinte » : la précondition de UC-17. */
    private EvaluationIndicateur ecartEnCours(Indicateur indicateur) {
        List<EvaluationIndicateur> serie = evaluations.findAllByIndicateurIdOrderByDateDebutAsc(indicateur.getId());
        EvaluationIndicateur derniere = serie.isEmpty() ? null : serie.get(serie.size() - 1);
        if (derniere == null || !CodesPilotage.NON_ATTEINT.equals(derniere.getStatut())) {
            throw new BusinessException("L'indicateur " + indicateur.getCode() + " n'est pas en écart : sa dernière valeur validée"
                    + " n'est pas au-delà du seuil critique.", HttpStatus.CONFLICT);
        }
        return derniere;
    }

    /** La description proposée : l'indicateur, sa cible, son seuil, ses dernières valeurs validées. */
    String decrire(Indicateur i, StructureDto structure) {
        String unite = unites.findById(i.getUniteMesureId()).map(UniteMesure::getSymbole).map(s -> " " + s).orElse("");
        List<EvaluationIndicateur> serie = evaluations.findAllByIndicateurIdOrderByDateDebutAsc(i.getId());
        StringBuilder texte = new StringBuilder()
                .append("Écart persistant sur l'indicateur ").append(i.getCode()).append(" « ").append(i.getIntitule())
                .append(" » du processus ").append(structure.getLibelleLong()).append(".\n")
                .append("Cible : ").append(nombre(i.getCible())).append(unite).append(" ; seuil critique : ")
                .append(nombre(i.getSeuilCritique())).append(unite).append(" (").append(i.getSens().libelle().toLowerCase(Locale.ROOT))
                .append(").\n").append("Dernières valeurs validées :");
        serie.subList(Math.max(0, serie.size() - DERNIERES_VALEURS), serie.size()).reversed().forEach(e ->
                texte.append("\n— ").append(libelle(e.getPeriodeMesureId())).append(" : ").append(nombre(e.getValeur())).append(unite));
        EvaluationIndicateur derniere = serie.isEmpty() ? null : serie.get(serie.size() - 1);
        if (derniere != null && derniere.getPeriodesSousSeuil() > 0) {
            texte.append("\nAu-delà du seuil critique depuis ").append(derniere.getPeriodesSousSeuil())
                    .append(derniere.getPeriodesSousSeuil() > 1 ? " périodes." : " période.");
        }
        return texte.toString();
    }

    private void traiterLAlerte(UUID alerteId, Indicateur indicateur) {
        if (alerteId == null) {
            return;
        }
        AlertePilotage alerte = alertes.findById(alerteId)
                .filter(a -> Objects.equals(a.getDirectionId(), indicateur.getDirectionId())
                        && indicateur.getStructureId().equals(a.getStructureId()))
                .orElseThrow(() -> new BusinessException("Aucune alerte de ce processus ne porte cet identifiant : " + alerteId,
                        HttpStatus.NOT_FOUND));
        if (alerte.getStatut() == StatutAlerte.ACTIVE) {
            alerte.setStatut(StatutAlerte.TRAITEE);
            alerte.setTraiteeParId(SecurityUtils.getAuteurId());
            alerte.setTraiteeParNom(SecurityUtils.getAuteurNom());
            alerte.setDateResolution(LocalDateTime.now());
        }
    }

    private StructureDto structure(UUID structureId) {
        try {
            StructureDto structure = referentiel.structure(structureId);
            if (structure == null) {
                throw new BusinessException("Le processus est introuvable au référentiel.", HttpStatus.NOT_FOUND);
            }
            return structure;
        } catch (FeignException e) {
            throw new BusinessException("Le référentiel des processus est momentanément indisponible.", HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    /** Un appel au module Non-conformités, ses refus traduits ; injoignable, rien n'est créé (exception 4a). */
    private static <T> T appelerLeModule(Supplier<T> appel) {
        try {
            return appel.get();
        } catch (FeignException.Forbidden e) {
            throw new BusinessException("Le module Non-conformités refuse : vous n'avez pas le droit d'y déclarer une NC.",
                    HttpStatus.FORBIDDEN);
        } catch (FeignException e) {
            log.warn("Module Non-conformités injoignable : {}", e.getMessage());
            throw new BusinessException("Le module Non-conformités est momentanément indisponible : rien n'a été créé, votre"
                    + " saisie est conservée.", HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    private String libelle(UUID periodeId) {
        return periodes.findById(periodeId).map(PeriodeMesure::getLibelle).orElse("—");
    }

    private DeclarationNcDto versDto(DeclenchementNC d) {
        return new DeclarationNcDto(d.getNonConformiteId(), d.getNumeroNc(), libelle(d.getPeriodeMesureId()),
                d.getDeclencheParNom(), d.getDateDeclenchement());
    }

    private static String nombre(BigDecimal valeur) {
        return valeur == null ? "—" : valeur.stripTrailingZeros().toPlainString();
    }
}
