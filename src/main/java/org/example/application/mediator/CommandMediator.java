package org.example.application.mediator;

public interface CommandMediator {

    <R> R send(Command<R> command);
}