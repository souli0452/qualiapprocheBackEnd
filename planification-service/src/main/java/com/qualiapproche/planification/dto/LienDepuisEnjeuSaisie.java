package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.enumeration.NatureLienContexte;
import com.qualiapproche.planification.enumeration.TypeElementRO;

import java.util.UUID;

public record LienDepuisEnjeuSaisie(UUID enjeuId, TypeElementRO type, UUID elementId, NatureLienContexte nature, String justification) {
}
