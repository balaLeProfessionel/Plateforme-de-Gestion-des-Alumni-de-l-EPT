package ept.edu.sn.alumni_backend.organisme;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

/**
 * Référentiel fermé des secteurs d'un organisme, pour les statistiques d'insertion (ALU-46). Le texte libre saisi par
 * l'organisme (secteurActivite) est conservé ; ce secteur en est déduit par mots-clés, dans l'ordre des constantes :
 * le premier secteur dont un mot-clé apparaît l'emporte.
 */
public enum SecteurActivite {
    BTP("BTP et construction", "btp", "batiment", "travaux publics", "construction", "genie civil", "infrastructure", "bureau d etudes", "materiaux"),
    ENERGIE("Énergie", "energie", "electricite", "petrole", "gaz", "solaire", "renouvelable"),
    EAU_ENVIRONNEMENT("Eau et environnement", "eau", "assainissement", "environnement", "dechet"),
    MINES("Mines et industrie extractive", "mine", "minier", "extractive", "phosphate"),
    AERONAUTIQUE("Aéronautique et spatial", "aeronautique", "aerospatial", "aviation", "spatial", "aeroport"),
    TELECOMS("Télécommunications", "telecom", "operateur", "reseau mobile"),
    NUMERIQUE("Numérique et logiciel", "informatique", "logiciel", "numerique", "donnees", "intelligence artificielle", "cloud",
        "hebergement", "digital", "developpement web", "cybersecurite"),
    BANQUE_FINANCE("Banque, finance et assurance", "banque", "bancaire", "finance", "assurance", "paiement", "fintech", "microfinance"),
    INDUSTRIE("Industrie et production", "industrie", "industriel", "manufactur", "production", "usine", "maintenance", "mecanique", "cimenterie"),
    AGRO("Agriculture et agroalimentaire", "agri", "agro", "alimentaire", "elevage", "peche"),
    TRANSPORT_LOGISTIQUE("Transport et logistique", "transport", "logistique", "port", "ferroviaire", "maritime"),
    CONSEIL("Conseil et ingénierie", "conseil", "consulting", "ingenierie", "audit", "organisation"),
    ENSEIGNEMENT_RECHERCHE("Enseignement et recherche", "enseignement", "universite", "ecole", "recherche", "formation"),
    ADMINISTRATION("Administration publique", "administration", "ministere", "publique", "collectivite", "etat", "agence nationale"),
    SANTE("Santé", "sante", "hopital", "pharma", "medical"),
    AUTRE("Autre secteur");

    private final String libelle;
    private final List<String> motsCles;

    SecteurActivite(String libelle, String... motsCles) {
        this.libelle = libelle;
        this.motsCles = List.of(motsCles);
    }

    public String libelle() {
        return libelle;
    }

    /** Secteur déduit d'un texte libre ; null si le texte est vide, AUTRE s'il ne correspond à aucun secteur. */
    public static SecteurActivite depuis(String texte) {
        if (texte == null || texte.isBlank()) {
            return null;
        }
        String normalise = " " + normaliser(texte) + " ";
        for (SecteurActivite secteur : values()) {
            for (String motCle : secteur.motsCles) {
                if (normalise.contains(" " + motCle)) {
                    return secteur;
                }
            }
        }
        return AUTRE;
    }

    /** Minuscules sans accents ; ponctuation et apostrophes remplacées par des espaces. */
    static String normaliser(String texte) {
        String sansAccents = Normalizer.normalize(texte, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return sansAccents.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").trim();
    }
}
