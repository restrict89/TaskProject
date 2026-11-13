package org.example.exception;

public class InvalidTaskStateException extends IllegalStateException {

    public InvalidTaskStateException(String message) {
        super(message);
    }
}
