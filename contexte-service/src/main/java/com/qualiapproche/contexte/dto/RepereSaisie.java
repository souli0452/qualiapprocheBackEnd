package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.NatureRepere;

public record RepereSaisie(NatureRepere nature, String code, String libelle, String horizon, Boolean actif, Integer ordre) {
}
