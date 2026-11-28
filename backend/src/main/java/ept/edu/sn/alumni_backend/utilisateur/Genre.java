package ept.edu.sn.alumni_backend.utilisateur;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Genre d'un membre, facultatif et privé : il n'est montré qu'à son titulaire et ne sert qu'aux statistiques
 * agrégées (parité). Jamais déduit du prénom.
 */
public enum Genre {
    FEMME,
    HOMME;

    /** Valeur d'un fichier d'import : F, Femme, H, M, Homme… ; vide = non renseigné. */
    public static Genre lire(String texte) {
        if (texte == null || texte.isBlank()) {
            return null;
        }
        String valeur = Normalizer.normalize(texte.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", "").toUpperCase(Locale.ROOT);
        return switch (valeur) {
            case "F", "FEMME", "FEMININ" -> FEMME;
            case "H", "M", "HOMME", "MASCULIN" -> HOMME;
            default -> throw new IllegalArgumentException("Genre « " + texte.trim() + " » inconnu : indiquez F ou H.");
        };
    }
}
