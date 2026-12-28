package com.qualiapproche.storage;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Base64;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * Une répartition dessinée en anneau, comme à l'écran, avec sa légende.
 *
 * <p>L'image ne porte aucun texte : les conteneurs n'ont pas de police garantie, et une légende
 * écrite dans l'image ne se chercherait ni ne se copierait. Le PDF et le Word l'écrivent à côté.</p>
 */
public record Graphique(List<Part> parts) {

    private static final int COTE = 480;
    private static final int EPAISSEUR = 70;
    /** Le blanc entre deux parts, en degrés. */
    private static final double ECART = 2;
    private static final List<String> SECOURS = List.of("#1F4E79", "#2E9E5B", "#E08A1E", "#C0392B", "#7D3C98", "#5D6D7E");

    /** @param couleur « #RRGGBB » ; absente ou illisible, une couleur de secours la remplace */
    public record Part(String libelle, long nombre, String couleur) {
    }

    /** Une ligne de légende, prête à écrire. */
    public record Legende(String couleur, String texte) {
    }

    public Graphique {
        parts = parts.stream().filter(p -> p.nombre() > 0).toList();
    }

    public boolean estVide() {
        return parts.isEmpty();
    }

    public long total() {
        return parts.stream().mapToLong(Part::nombre).sum();
    }

    public List<Legende> legendes() {
        return java.util.stream.IntStream.range(0, parts.size()).mapToObj(i -> new Legende(couleur(i),
                parts.get(i).libelle() + " : " + parts.get(i).nombre()
                        + " (" + Math.round(100.0 * parts.get(i).nombre() / total()) + " %)")).toList();
    }

    private String couleur(int i) {
        String c = parts.get(i).couleur();
        return c != null && c.strip().matches("#[0-9A-Fa-f]{6}") ? c.strip().toUpperCase() : SECOURS.get(i % SECOURS.size());
    }

    /** L'anneau en PNG, à partir de midi et dans le sens des aiguilles d'une montre. */
    public byte[] png() {
        BufferedImage image = new BufferedImage(COTE, COTE, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, COTE, COTE);
            Area trou = new Area(new Ellipse2D.Double(EPAISSEUR, EPAISSEUR, COTE - 2.0 * EPAISSEUR, COTE - 2.0 * EPAISSEUR));
            double depart = 90;
            for (int i = 0; i < parts.size(); i++) {
                double angle = 360.0 * parts.get(i).nombre() / total();
                double blanc = parts.size() == 1 ? 0 : Math.min(ECART, angle / 2);
                Area part = new Area(new Arc2D.Double(0, 0, COTE, COTE, depart, -(angle - blanc), Arc2D.PIE));
                part.subtract(trou);
                g.setColor(Color.decode(couleur(i)));
                g.fill(part);
                depart -= angle;
            }
        } finally {
            g.dispose();
        }
        try (ByteArrayOutputStream octets = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", octets);
            return octets.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public String dataUri() {
        return "data:image/png;base64," + Base64.getEncoder().encodeToString(png());
    }
}
