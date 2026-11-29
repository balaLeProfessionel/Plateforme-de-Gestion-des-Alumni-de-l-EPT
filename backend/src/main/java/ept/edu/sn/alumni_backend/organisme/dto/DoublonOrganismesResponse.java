package ept.edu.sn.alumni_backend.organisme.dto;

/** Deux organismes au nom semblable, à examiner par l'administration (#215). */
public record DoublonOrganismesResponse(ResumeOrganismeResponse premier, ResumeOrganismeResponse second) {}
