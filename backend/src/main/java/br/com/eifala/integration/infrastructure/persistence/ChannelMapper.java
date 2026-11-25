package br.com.eifala.integration.infrastructure.persistence;

import static br.com.eifala.shared.infrastructure.persistence.PersistenceInstants.toStoredPrecision;

import br.com.eifala.integration.domain.Channel;

/** Explicit conversion between the channel domain model and its persistence representation. */
final class ChannelMapper {

    private ChannelMapper() {
    }

    static ChannelJpaEntity toEntity(Channel channel) {
        return new ChannelJpaEntity(channel.id(), channel.workspaceId(), channel.name(), channel.type(),
                channel.status(), toStoredPrecision(channel.createdAt()), toStoredPrecision(channel.updatedAt()));
    }

    /** Reconstitutes through {@link Channel#restore}, so stored data is validated by the domain. */
    static Channel toDomain(ChannelJpaEntity entity) {
        return Channel.restore(entity.getId(), entity.getWorkspaceId(), entity.getName(), entity.getType(),
                entity.getStatus(), entity.getCreatedAt(), entity.getUpdatedAt());
    }

    static void copyMutableState(Channel channel, ChannelJpaEntity entity) {
        entity.updateState(channel.name(), channel.status(), toStoredPrecision(channel.updatedAt()));
    }
}
