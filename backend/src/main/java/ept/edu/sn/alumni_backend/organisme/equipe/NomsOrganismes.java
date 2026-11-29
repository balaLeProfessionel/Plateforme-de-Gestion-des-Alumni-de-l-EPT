package ept.edu.sn.alumni_backend.organisme.equipe;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Forme comparable d'un nom d'organisme : sans accents, ponctuation ni forme juridique (« Sonatel S.A. » et
 * « SONATEL » donnent « sonatel »). Sert à éviter les doublons à l'inscription et à les repérer ensuite.
 */
public final class NomsOrganismes {
    private static final Set<String> MOTS_IGNORES = Set.of(
        "sa", "s a", "sarl", "suarl", "sas", "sasu", "gie", "ltd", "inc", "sae", "group", "groupe", "the", "le", "la", "les", "l");

    private NomsOrganismes() {}

    public static String cle(String nom) {
        if (nom == null) return "";
        String simple = Normalizer.normalize(nom, Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "")
            .toLowerCase(Locale.ROOT)
            .replaceAll("\\b([a-z])\\.(?=[a-z]\\.)", "$1") // S.A. → SA
            .replaceAll("[^a-z0-9]+", " ")
            .trim();
        return Arrays.stream(simple.split(" "))
            .filter(mot -> !mot.isBlank() && !MOTS_IGNORES.contains(mot))
            .collect(Collectors.joining(" "));
    }

    /** Deux noms désignent probablement le même organisme : même clé, ou l'une contient l'autre mot pour mot. */
    public static boolean semblables(String premier, String second) {
        String a = cle(premier);
        String b = cle(second);
        if (a.isEmpty() || b.isEmpty()) return false;
        if (a.equals(b)) return true;
        String court = a.length() <= b.length() ? a : b;
        String long_ = a.length() <= b.length() ? b : a;
        return court.length() >= 4 && (" " + long_ + " ").contains(" " + court + " ");
    }
}
