package ept.edu.sn.alumni_backend.statistiques.service;

import java.text.Normalizer;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Ramène un pays au code ISO 3166-1 alpha-2 : le pays de résidence est déjà un code (SN), celui d'un organisme est
 * souvent un nom saisi (« Sénégal », « France »). Les noms français et anglais sont reconnus, accents et casse ignorés.
 */
public final class CodesPays {
    static final String SENEGAL = "SN";

    private static final Set<String> AFRIQUE = Set.of(
        "DZ", "AO", "BJ", "BW", "BF", "BI", "CV", "CM", "CF", "TD", "KM", "CG", "CD", "CI", "DJ", "EG", "GQ", "ER", "SZ",
        "ET", "GA", "GM", "GH", "GN", "GW", "KE", "LS", "LR", "LY", "MG", "MW", "ML", "MR", "MU", "MA", "MZ", "NA", "NE",
        "NG", "RW", "ST", "SN", "SC", "SL", "SO", "ZA", "SS", "SD", "TZ", "TG", "TN", "UG", "ZM", "ZW", "EH");

    private static final Map<String, String> PAR_NOM = new HashMap<>();

    static {
        for (String code : Locale.getISOCountries()) {
            Locale pays = Locale.of("", code);
            PAR_NOM.put(cle(pays.getDisplayCountry(Locale.FRENCH)), code);
            PAR_NOM.put(cle(pays.getDisplayCountry(Locale.ENGLISH)), code);
        }
        PAR_NOM.put(cle("Côte d'Ivoire"), "CI");
        PAR_NOM.put(cle("USA"), "US");
        PAR_NOM.put(cle("Etats-Unis"), "US");
        PAR_NOM.put(cle("Royaume Uni"), "GB");
        PAR_NOM.put(cle("RDC"), "CD");
    }

    private CodesPays() {
    }

    /** Code ISO, ou null si le pays est vide ou inconnu. */
    public static String normaliser(String pays) {
        if (pays == null || pays.isBlank()) {
            return null;
        }
        String brut = pays.trim();
        if (brut.length() == 2) {
            String code = brut.toUpperCase(Locale.ROOT);
            return Set.of(Locale.getISOCountries()).contains(code) ? code : null;
        }
        return PAR_NOM.get(cle(brut));
    }

    static boolean africain(String code) {
        return AFRIQUE.contains(code);
    }

    private static String cle(String texte) {
        return Normalizer.normalize(texte, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
            .toLowerCase(Locale.ROOT).replaceAll("[^a-z]+", "");
    }
}
