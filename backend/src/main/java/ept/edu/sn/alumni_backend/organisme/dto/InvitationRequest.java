package ept.edu.sn.alumni_backend.organisme.dto;

import ept.edu.sn.alumni_backend.organisme.RoleOrganisme;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record InvitationRequest(
    @NotBlank(message = "L'adresse e-mail est obligatoire")
    @Email(message = "Format d'e-mail invalide")
    @Size(max = 255)
    String email,

    @NotNull(message = "Le rôle est obligatoire")
    RoleOrganisme role
) {}
