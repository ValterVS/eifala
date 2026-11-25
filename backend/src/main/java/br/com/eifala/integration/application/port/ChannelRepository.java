package br.com.eifala.integration.application.port;

import br.com.eifala.integration.domain.Channel;
import br.com.eifala.shared.application.PageQuery;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistence contract for channels. Every read is scoped by workspace; there is no lookup by id
 * alone and no global listing. Workspace scoping is data integrity, not authorization.
 */
public interface ChannelRepository {

    /**
     * Stores a new channel. Never overwrites: an existing id raises
     * {@link org.springframework.dao.DataIntegrityViolationException}.
     */
    void create(Channel channel);

    Optional<Channel> findByWorkspaceIdAndId(UUID workspaceId, UUID id);

    /** Channels of a workspace ordered by creation time, then id. */
    List<Channel> findByWorkspaceId(UUID workspaceId, PageQuery page);

    /**
     * Stores the current name, status and updatedAt. Type, workspace and creation time are never
     * changed. The row is located by the channel's own workspaceId and id.
     *
     * @throws br.com.eifala.shared.application.AggregateNotFoundException if no such channel
     *         exists in that workspace
     */
    void update(Channel channel);
}
