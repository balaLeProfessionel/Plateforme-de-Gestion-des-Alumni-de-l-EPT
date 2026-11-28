package ept.edu.sn.alumni_backend.enquete.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import ept.edu.sn.alumni_backend.enquete.StatutCampagne;
import ept.edu.sn.alumni_backend.enquete.TypeRelance;
import ept.edu.sn.alumni_backend.enums.Classe;
import ept.edu.sn.alumni_backend.enums.TypeRole;

public record CampagneResponse(
    UUID id,
    String titre,
    String description,
    QuestionnaireLie questionnaire,
    Instant dateOuverture,
    Instant dateCloture,
    boolean anonyme,
    StatutCampagne statut,
    Ciblage ciblage,
    int nombreInvites,
    long nombreSoumises,
    long nombreEnCours,
    List<Envoi> envois,
    long version,
    Instant creeLe,
    Instant modifieLe,
    Instant ouverteLe,
    Instant clotureeLe,
    Instant archiveeLe
) {
    public record QuestionnaireLie(UUID id, String titre, int nombreQuestions) {}

    public record Ciblage(List<TypeRole> roles, List<FiliereCiblee> filieres, List<Integer> promotions, List<Classe> classes) {}

    public record FiliereCiblee(UUID id, String nom) {}

    public record Envoi(TypeRelance type, int nombreDestinataires, Instant envoyeeLe) {}
}
