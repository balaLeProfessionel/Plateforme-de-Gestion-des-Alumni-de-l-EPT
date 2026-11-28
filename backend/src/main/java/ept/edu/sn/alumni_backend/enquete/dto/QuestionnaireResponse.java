package ept.edu.sn.alumni_backend.enquete.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import ept.edu.sn.alumni_backend.enquete.TypeQuestion;

public record QuestionnaireResponse(
    UUID id,
    String titre,
    String description,
    boolean modele,
    boolean verrouille,
    long version,
    Instant creeLe,
    Instant modifieLe,
    List<SectionResponse> sections
) {
    public record SectionResponse(UUID id, String titre, String description, List<QuestionResponse> questions) {}

    public record QuestionResponse(UUID id, String libelle, String aide, TypeQuestion type, boolean obligatoire,
                                   List<OptionResponse> options) {}

    public record OptionResponse(UUID id, String libelle) {}
}
