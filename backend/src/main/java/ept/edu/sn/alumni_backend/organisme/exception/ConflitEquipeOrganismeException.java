package ept.edu.sn.alumni_backend.organisme.exception;

/** Action sur l'équipe d'un organisme incompatible avec son état (dernier administrateur, invitation en double…) : 409. */
public class ConflitEquipeOrganismeException extends RuntimeException {
    public ConflitEquipeOrganismeException(String message) {
        super(message);
    }
}
