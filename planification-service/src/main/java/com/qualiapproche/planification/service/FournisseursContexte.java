package com.qualiapproche.planification.service;

import com.qualiapproche.common.exception.BusinessException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class FournisseursContexte {

    private final List<IFournisseurPI> parties;

    public FournisseursContexte(ObjectProvider<IFournisseurPI> parties) {
        this.parties = parties.orderedStream().toList();
    }

    public IFournisseurPI parties(String source) {
        return parties.stream().filter(f -> f.source().equalsIgnoreCase(source)).findFirst()
                .orElseThrow(() -> sourceInconnue(source));
    }

    private static BusinessException sourceInconnue(String source) {
        return new BusinessException("Aucun adaptateur de contexte ne porte la source : " + source,
                HttpStatus.BAD_REQUEST);
    }
}
