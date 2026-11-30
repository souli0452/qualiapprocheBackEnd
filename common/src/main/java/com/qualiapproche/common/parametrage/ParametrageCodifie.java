package com.qualiapproche.common.parametrage;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.utils.SecurityUtils;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/**
 * Le socle d'une liste de choix codifiée ({@link ParametreBase}) : en plus de
 * {@link ParametrageParDirection}, il tient les règles du code et des valeurs système.
 *
 * <ul>
 *   <li>le code s'écrit en majuscules, chiffres, tirets et soulignés, et ne se partage pas entre
 *       deux valeurs de la même direction ;</li>
 *   <li>une valeur système garde son code et ne se retire pas : le programme la lit par ce code.
 *       Son libellé, sa description et son rang restent modifiables.</li>
 * </ul>
 *
 * <p>Chaque sous-classe ne recopie que ses champs propres, dans {@link #recopierPropre}.</p>
 */
public abstract class ParametrageCodifie<E extends ParametreBase, D extends ParametreBaseDto>
        extends ParametrageParDirection<E, D> {

    private static final String FORME_DU_CODE = "[A-Z0-9][A-Z0-9_-]{0,29}";

    private final ParametreBaseRepository<E> depot;

    protected ParametrageCodifie(ParametreBaseRepository<E> depot, Function<E, D> versDto) {
        super(depot, versDto);
        this.depot = depot;
    }

    /** Recopie de la saisie vers l'entité des champs propres à cette liste. */
    protected abstract void recopierPropre(D saisie, E cible);

    @Override
    protected List<String> champsRecherche() {
        return List.of("libelle", "code");
    }

    @Override
    protected Sort ordre() {
        return Sort.by("ordre", "libelle");
    }

    @Override
    protected final void recopier(D saisie, E cible) {
        if (!cible.isSysteme()) {
            cible.setCode(codeLibre(saisie.getCode(), cible));
        }
        cible.setLibelle(exigerTexte(saisie.getLibelle(), "libellé"));
        cible.setDescription(saisie.getDescription() == null || saisie.getDescription().isBlank()
                ? null : saisie.getDescription().strip());
        cible.setOrdre(saisie.getOrdre());
        if (cible.getId() != null && !cible.isSysteme()) {
            cible.setActif(saisie.isActif());
        }
        recopierPropre(saisie, cible);
    }

    @Override
    protected void avantRetrait(E entree) {
        if (entree.isSysteme()) {
            throw new BusinessException("« " + entree.getLibelle() + " » est une valeur système : les calculs"
                    + " en dépendent, elle ne peut pas être retirée.", HttpStatus.CONFLICT);
        }
    }

    private String codeLibre(String saisi, E cible) {
        String code = exigerTexte(saisi, "code").toUpperCase(Locale.ROOT);
        if (!code.matches(FORME_DU_CODE)) {
            throw new BusinessException("Le code s'écrit en majuscules, chiffres, « - » ou « _ », 30 caractères au plus.",
                    HttpStatus.BAD_REQUEST);
        }
        depot.findByDirectionIdAndCode(SecurityUtils.getCurrentDirectionId(), code)
                .filter(autre -> !autre.getId().equals(cible.getId()))
                .ifPresent(autre -> {
                    throw new BusinessException("Le code " + code + " est déjà porté par « " + autre.getLibelle() + " ».",
                            HttpStatus.CONFLICT);
                });
        return code;
    }
}
