package ept.edu.sn.alumni_backend.organisme.exception;

/** Invitation inconnue, expirée, déjà utilisée, annulée ou destinée à une autre adresse : 404. */
public class InvitationIntrouvableException extends RuntimeException {
    public InvitationIntrouvableException() {
        super("Cette invitation n'est plus valable. Demandez une nouvelle invitation à votre organisme.");
    }
}
