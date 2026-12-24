package com.qualiapproche.contexte.dto;

/**
 * Où en est l'organisme : la déclaration en vigueur et celle qui se prépare, l'une ou l'autre pouvant manquer.
 *
 * @param reexamenEchu    la date de réexamen de la déclaration en vigueur est atteinte
 * @param sansEnjeuClimat déclaré pertinent, sans qu'aucun enjeu validé n'y soit lié (RG-ENJ-082)
 */
public record ClimatDto(DeclarationClimatDto active, DeclarationClimatDto enCours, boolean reexamenEchu,
                        boolean sansEnjeuClimat, boolean modifiable, boolean validable) {
}
