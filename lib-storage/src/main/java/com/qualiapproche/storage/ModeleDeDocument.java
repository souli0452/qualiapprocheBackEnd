package com.qualiapproche.storage;

import java.util.ArrayList;
import java.util.List;

/**
 * Un document à mettre en page — plan d'audit, rapport, fiche —, indépendant de son format.
 *
 * <p>Un seul modèle pour le PDF et le Word : chaque format n'est qu'un rendu de celui-ci. Deux
 * constructions séparées auraient fini par dire deux choses différentes du même dossier.</p>
 *
 * @param titre      « PLAN D'AUDIT », « RAPPORT D'AUDIT »
 * @param reference  la référence du document
 * @param sousTitre  ce dont il traite
 * @param sections   numérotées dans l'ordre
 * @param mentions   le pied de page : version, date d'édition, confidentialité ; nul s'il n'y en a pas
 * @param enTete     l'identité de l'organisme en tête du document ; nul s'il n'y en a pas
 * @param cartouche  le cartouche d'approbation, sous le titre ; nul s'il n'y en a pas
 */
public record ModeleDeDocument(String titre, String reference, String sousTitre, List<Section> sections, String mentions,
                               EnTete enTete, Cartouche cartouche) {

    public ModeleDeDocument(String titre, String reference, String sousTitre, List<Section> sections, String mentions) {
        this(titre, reference, sousTitre, sections, mentions, null, null);
    }

    public ModeleDeDocument(String titre, String reference, String sousTitre, List<Section> sections) {
        this(titre, reference, sousTitre, sections, null, null, null);
    }

    /**
     * L'organisme émetteur, tel que ses réglages le décrivent (recette du 17 oct. 2026, obs. 17).
     * Chaque champ est facultatif : un réglage vide laisse sa ligne absente, un logo injoignable
     * laisse l'en-tête sans image.
     *
     * @param logoDataUri le logo en {@code data:image/…;base64,…}, prêt à incorporer ; nul sans logo
     */
    public record EnTete(String organisation, String adresse, String email, String telephone, String logoDataUri) {

        /** Les coordonnées renseignées, dans l'ordre d'affichage. */
        public List<String> coordonnees() {
            List<String> lignes = new ArrayList<>();
            if (adresse != null && !adresse.isBlank()) {
                lignes.add(adresse.strip());
            }
            List<String> contacts = new ArrayList<>();
            if (telephone != null && !telephone.isBlank()) {
                contacts.add("Tél. " + telephone.strip());
            }
            if (email != null && !email.isBlank()) {
                contacts.add(email.strip());
            }
            if (!contacts.isEmpty()) {
                lignes.add(String.join(" · ", contacts));
            }
            return lignes;
        }

        /** Le type de l'image (« image/png »), ou nul sans logo lisible. */
        public String logoType() {
            if (logoDataUri == null || !logoDataUri.startsWith("data:")) {
                return null;
            }
            int fin = logoDataUri.indexOf(';');
            return fin < 0 ? null : logoDataUri.substring(5, fin);
        }

        /** Les octets du logo, ou nuls sans logo lisible. */
        public byte[] logo() {
            if (logoDataUri == null) {
                return null;
            }
            int virgule = logoDataUri.indexOf(";base64,");
            if (virgule < 0) {
                return null;
            }
            try {
                return java.util.Base64.getDecoder().decode(logoDataUri.substring(virgule + 8));
            } catch (IllegalArgumentException e) {
                return null;
            }
        }

        public boolean estVide() {
            return (organisation == null || organisation.isBlank()) && coordonnees().isEmpty() && logo() == null;
        }
    }

    /**
     * Le cartouche d'approbation : qui a rédigé, vérifié, approuvé, et où en est la version.
     *
     * @param titre « Approbation du rapport », « Validation du plan »
     */
    public record Cartouche(String titre, Tableau tableau) {
    }

    /** Une section : des paragraphes, puis éventuellement un tableau. */
    public record Section(String titre, List<String> paragraphes, Tableau tableau) {

        public static Section texte(String titre, String... paragraphes) {
            List<String> retenus = new ArrayList<>();
            for (String p : paragraphes) {
                if (p != null && !p.isBlank()) {
                    retenus.add(p.strip());
                }
            }
            if (retenus.isEmpty()) {
                retenus.add("—");
            }
            return new Section(titre, retenus, null);
        }

        public static Section tableau(String titre, List<String> entetes, List<List<String>> lignes, String siVide) {
            return tableau(titre, entetes, lignes, siVide, null);
        }

        /**
         * Comme {@link #tableau(String, List, List, String)}, avec la largeur relative de chaque
         * colonne : un tableau large n'écrase plus une date ou un numéro de fiche contre une
         * observation de trois lignes.
         */
        public static Section tableau(String titre, List<String> entetes, List<List<String>> lignes, String siVide,
                                      List<Integer> largeurs) {
            if (lignes.isEmpty()) {
                return new Section(titre, List.of(siVide), null);
            }
            return new Section(titre, List.of(), new Tableau(entetes, lignes, largeurs));
        }
    }

    /**
     * @param largeurs la part de chaque colonne, en poids relatifs ({@code 3, 1, 1}) ; nulle,
     *                 elles se partagent la largeur
     */
    public record Tableau(List<String> entetes, List<List<String>> lignes, List<Integer> largeurs) {

        public Tableau(List<String> entetes, List<List<String>> lignes) {
            this(entetes, lignes, null);
        }

        /** La part de chaque colonne en pourcentage de la largeur, arrondie ; toujours une par colonne. */
        public List<Integer> pourcentages() {
            int n = entetes.size();
            List<Integer> poids = largeurs != null && largeurs.size() == n ? largeurs : java.util.Collections.nCopies(n, 1);
            int total = poids.stream().mapToInt(p -> Math.max(p, 1)).sum();
            return poids.stream().map(p -> Math.max(p, 1) * 100 / total).toList();
        }
    }
}
