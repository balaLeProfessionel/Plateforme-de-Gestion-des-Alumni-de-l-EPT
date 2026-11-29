package ept.edu.sn.alumni_backend.organisme.dto;

import ept.edu.sn.alumni_backend.organisme.RoleOrganisme;
import jakarta.validation.constraints.NotNull;

public record RoleOrganismeRequest(@NotNull(message = "Le rôle est obligatoire") RoleOrganisme role) {}
