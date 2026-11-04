package hk.pawfect.messaging.command;

public interface Command<R> {

    R execute();
}