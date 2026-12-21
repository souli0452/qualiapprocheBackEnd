package com.qualiapproche.planification.lien;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IFournisseurEnjeux {

    String source();

    List<EnjeuExterne> listerEnjeux(UUID directionId);

    default Optional<EnjeuExterne> obtenir(UUID directionId, String idExterne) {
        return listerEnjeux(directionId).stream().filter(e -> e.idExterne().equals(idExterne)).findFirst();
    }

    record EnjeuExterne(
            String idExterne,
            String libelle,
            TypeEnjeu type,
            OrientationEnjeu orientation,
            ImportanceContexte importance,
            boolean obsolete) {
    }
}
