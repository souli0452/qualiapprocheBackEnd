package com.qualiapproche.planification.lien;

import java.util.List;
import java.util.UUID;

public interface IFournisseurPI {

    String source();

    List<PartieExterne> listerParties(UUID directionId);

    List<ExigenceExterne> listerExigences(UUID directionId);

    record PartieExterne(
            String idExterne,
            String libelle,
            ImportanceContexte influence,
            boolean obsolete) {
    }

    record ExigenceExterne(
            String idExterne,
            String partieInteresseeIdExterne,
            String libelle,
            Boolean satisfaite,
            boolean obsolete) {
    }
}
