package br.com.eifala.identity.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextImpl;

class RestrictedSessionDeserializerTest {

    private final RestrictedSessionDeserializer deserializer =
            new RestrictedSessionDeserializer(getClass().getClassLoader());

    @Test
    void readsTheAttributesTheApplicationStores() throws IOException {
        UUID userId = UUID.randomUUID();
        SecurityContextImpl context = new SecurityContextImpl(
                UsernamePasswordAuthenticationToken.authenticated(new SessionUser(userId), null, List.of()));

        Object restored = deserializer.deserialize(serialize(context));

        assertThat(restored).isInstanceOfSatisfying(SecurityContextImpl.class, read ->
                assertThat(read.getAuthentication().getPrincipal()).isEqualTo(new SessionUser(userId)));
        assertThat(deserializer.deserialize(serialize(1234L))).isEqualTo(1234L);
        assertThat(deserializer.deserialize(serialize(userId.toString()))).isEqualTo(userId.toString());
    }

    @Test
    void rejectsClassesOutsideTheAllowList() {
        HashMap<String, String> unexpected = new HashMap<>();
        unexpected.put("a", "b");

        assertThatThrownBy(() -> deserializer.deserialize(serialize(unexpected))).isInstanceOf(IOException.class);
        assertThatThrownBy(() -> deserializer.deserialize(serialize(new Arbitrary("x"))))
                .isInstanceOf(IOException.class);
    }

    private static ByteArrayInputStream serialize(Object value) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(value);
        }
        return new ByteArrayInputStream(bytes.toByteArray());
    }

    record Arbitrary(String value) implements Serializable {
    }
}
