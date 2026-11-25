package br.com.eifala.integration.domain;

/**
 * Administrative enablement of a channel. {@code ACTIVE} means the workspace enabled the channel;
 * it does not mean the channel is connected to, or reachable through, an external provider.
 */
public enum ChannelStatus {
    ACTIVE,
    INACTIVE
}
