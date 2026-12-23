package com.qualiapproche.planification.service;

import com.qualiapproche.common.exception.BusinessException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class FournisseursContexte {

    private final List<IFournisseurEnjeux> enjeux;
    private final List<IFournisseurPI> parties;

    public FournisseursContexte(ObjectProvider<IFournisseurEnjeux> enjeux, ObjectProvider<IFournisseurPI> parties) {
        this.enjeux = enjeux.orderedStream().toList();
        this.parties = parties.orderedStream().toList();
    }

    public IFournisseurEnjeux enjeux(String source) {
        return enjeux.stream().filter(f -> f.source().equalsIgnoreCase(source)).findFirst()
                .orElseThrow(() -> sourceInconnue(source));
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
