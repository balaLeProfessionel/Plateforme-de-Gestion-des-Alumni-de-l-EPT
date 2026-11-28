package ept.edu.sn.alumni_backend.enquete.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import ept.edu.sn.alumni_backend.enquete.StatutCampagne;
import ept.edu.sn.alumni_backend.enquete.TypeQuestion;

/** Synthèse des réponses soumises d'une campagne (#55). Les textes libres ne portent jamais l'identité de leur auteur. */
public record ResultatsCampagneResponse(
    UUID campagneId,
    String titre,
    StatutCampagne statut,
    boolean anonyme,
    int nombreInvites,
    long nombreSoumises,
    List<SectionResultat> sections
) {
    public record SectionResultat(String titre, List<QuestionResultat> questions) {}

    public record QuestionResultat(
        UUID id,
        String libelle,
        TypeQuestion type,
        boolean obligatoire,
        long nombreReponses,
        /** Choix : une ligne par option ; échelle : une ligne par note de 1 à 5. */
        List<Repartition> repartition,
        BigDecimal moyenne,
        BigDecimal minimum,
        BigDecimal maximum,
        LocalDate datePlusAncienne,
        LocalDate datePlusRecente,
        /** Textes libres, au plus {@code LIMITE_TEXTES}, du plus récent au plus ancien. */
        List<String> textes,
        boolean textesTronques
    ) {}

    public record Repartition(String libelle, long nombre) {}
}
