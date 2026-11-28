package org.example.ac1devops.progression.api;

public class EmailAlreadyUsedException extends RuntimeException {

    public EmailAlreadyUsedException(String email, Throwable cause) {
        super("E-mail ja cadastrado: " + email, cause);
    }
}
