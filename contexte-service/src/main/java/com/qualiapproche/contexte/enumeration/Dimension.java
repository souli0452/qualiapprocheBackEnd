package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

/**
 * Les cases des deux grilles. Chacune propose un type et une influence à l'enjeu qu'on en tire
 * (RG-ENJ-032), et pour PESTEL la catégorie livrée du même nom.
 */
public enum Dimension implements Libelle {
    FORCE(MethodeAnalyse.SWOT, "S", "Forces", TypeEnjeu.INTERNE, SensInfluence.FAVORABLE, null),
    FAIBLESSE(MethodeAnalyse.SWOT, "W", "Faiblesses", TypeEnjeu.INTERNE, SensInfluence.DEFAVORABLE, null),
    OPPORTUNITE(MethodeAnalyse.SWOT, "O", "Opportunités stratégiques", TypeEnjeu.EXTERNE, SensInfluence.FAVORABLE, null),
    MENACE(MethodeAnalyse.SWOT, "T", "Menaces", TypeEnjeu.EXTERNE, SensInfluence.DEFAVORABLE, null),
    POLITIQUE(MethodeAnalyse.PESTEL, "P", "Politique", TypeEnjeu.EXTERNE, null, "POL"),
    ECONOMIQUE(MethodeAnalyse.PESTEL, "E", "Économique", TypeEnjeu.EXTERNE, null, "ECO"),
    SOCIOCULTUREL(MethodeAnalyse.PESTEL, "S", "Socioculturel", TypeEnjeu.EXTERNE, null, "SOC"),
    TECHNOLOGIQUE(MethodeAnalyse.PESTEL, "T", "Technologique", TypeEnjeu.EXTERNE, null, "TEC"),
    /** Deux dimensions commencent par E : celle-ci s'abrège en deux lettres. */
    ENVIRONNEMENTAL(MethodeAnalyse.PESTEL, "EN", "Environnemental", TypeEnjeu.EXTERNE, null, "ENV"),
    LEGAL(MethodeAnalyse.PESTEL, "L", "Légal", TypeEnjeu.EXTERNE, null, "LEG");

    private final MethodeAnalyse methode;
    private final String code;
    private final String libelle;
    private final TypeEnjeu type;
    private final SensInfluence sens;
    private final String categorie;

    Dimension(MethodeAnalyse methode, String code, String libelle, TypeEnjeu type, SensInfluence sens, String categorie) {
        this.methode = methode;
        this.code = code;
        this.libelle = libelle;
        this.type = type;
        this.sens = sens;
        this.categorie = categorie;
    }

    @Override
    public String libelle() {
        return libelle;
    }

    public MethodeAnalyse methode() {
        return methode;
    }

    public String code() {
        return code;
    }

    public TypeEnjeu type() {
        return type;
    }

    public SensInfluence sens() {
        return sens;
    }

    /** Le code de la catégorie livrée qui lui correspond, ou {@code null}. */
    public String categorie() {
        return categorie;
    }
}
