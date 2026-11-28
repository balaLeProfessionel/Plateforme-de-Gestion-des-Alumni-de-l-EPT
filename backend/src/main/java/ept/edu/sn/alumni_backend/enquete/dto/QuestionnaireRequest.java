package ept.edu.sn.alumni_backend.enquete.dto;

import java.util.List;
import java.util.UUID;

import ept.edu.sn.alumni_backend.enquete.TypeQuestion;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Structure complète d'un questionnaire, envoyée d'un bloc par l'éditeur. L'ordre des listes est l'ordre affiché.
 * Les identifiants ne servent qu'à un questionnaire verrouillé, pour retrouver chaque élément dont on corrige le texte.
 */
public record QuestionnaireRequest(
    @NotBlank(message = "Donnez un titre au questionnaire")
    @Size(max = 160, message = "Le titre fait au plus 160 caractères")
    String titre,

    @Size(max = 1000, message = "La description fait au plus 1000 caractères")
    String description,

    /** Version lue par l'éditeur : un écart signale qu'un autre administrateur a modifié le questionnaire. */
    Long version,

    @NotNull
    @Size(max = 20, message = "Un questionnaire compte au plus 20 sections")
    List<@Valid @NotNull SectionRequest> sections
) {
    public record SectionRequest(
        UUID id,

        @NotBlank(message = "Donnez un titre à chaque section")
        @Size(max = 160, message = "Le titre d'une section fait au plus 160 caractères")
        String titre,

        @Size(max = 500, message = "La description d'une section fait au plus 500 caractères")
        String description,

        @NotNull
        @Size(max = 50, message = "Une section compte au plus 50 questions")
        List<@Valid @NotNull QuestionRequest> questions
    ) {}

    public record QuestionRequest(
        UUID id,

        @NotBlank(message = "Chaque question a un libellé")
        @Size(max = 300, message = "Le libellé d'une question fait au plus 300 caractères")
        String libelle,

        @Size(max = 500, message = "Le texte d'aide fait au plus 500 caractères")
        String aide,

        @NotNull(message = "Choisissez le type de chaque question")
        TypeQuestion type,

        boolean obligatoire,

        @NotNull
        @Size(max = 20, message = "Une question propose au plus 20 choix")
        List<@Valid @NotNull OptionRequest> options
    ) {}

    public record OptionRequest(
        UUID id,

        @NotBlank(message = "Chaque choix a un libellé")
        @Size(max = 200, message = "Un choix fait au plus 200 caractères")
        String libelle
    ) {}
}
