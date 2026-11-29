package com.qualiapproche.common.parametrage;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.utils.SecurityUtils;
import org.springframework.http.HttpStatus;

import java.util.UUID;

/** La direction de l'appelant, sans laquelle un paramétrage propre à chaque direction ne se gère pas. */
public final class DirectionCourante {

    private DirectionCourante() {
    }

    /** La direction du jeton, ou un refus 403 qui dit pourquoi. */
    public static UUID exiger() {
        UUID directionId = SecurityUtils.getCurrentDirectionId();
        if (directionId == null) {
            throw new BusinessException("Votre compte n'est rattaché à aucune direction : ce paramétrage"
                    + " ne peut pas être géré depuis ce compte.", HttpStatus.FORBIDDEN);
        }
        return directionId;
    }
}
