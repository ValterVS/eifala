package br.com.eifala.messaging.domain;

/**
 * Direction of a message relative to the workspace. {@code OUTBOUND} means produced by the system
 * (AI or agent); it says nothing about whether the message was sent or delivered.
 */
public enum MessageDirection {
    INBOUND,
    OUTBOUND
}
