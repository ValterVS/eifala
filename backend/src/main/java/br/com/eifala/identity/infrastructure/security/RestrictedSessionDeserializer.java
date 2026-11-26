package br.com.eifala.identity.infrastructure.security;

import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import org.springframework.core.ConfigurableObjectInputStream;
import org.springframework.core.serializer.Deserializer;

/**
 * Java deserialization of session attributes read from {@code spring_session_attributes}, restricted to
 * the few classes the application actually stores (security context, {@link SessionUser}, strings and
 * numbers). Anything else is rejected, as are oversized or deeply nested graphs, so a tampered row
 * cannot instantiate arbitrary classes.
 */
final class RestrictedSessionDeserializer implements Deserializer<Object> {

    static final String ALLOWED_CLASSES = String.join(";",
            "maxdepth=20", "maxrefs=200", "maxbytes=16384", "maxarray=64",
            "java.lang.String", "java.lang.Number", "java.lang.Long", "java.lang.Integer", "java.lang.Enum",
            "java.util.UUID", "java.util.Collections$EmptyList", "java.util.Collections$UnmodifiableRandomAccessList",
            "java.util.Collections$UnmodifiableList", "java.util.Collections$UnmodifiableCollection",
            "java.util.ArrayList", "java.util.ImmutableCollections$ListN", "java.util.ImmutableCollections$List12",
            "java.util.CollSer",
            "org.springframework.security.core.context.SecurityContextImpl",
            "org.springframework.security.authentication.AbstractAuthenticationToken",
            "org.springframework.security.authentication.UsernamePasswordAuthenticationToken",
            SessionUser.class.getName(),
            "!*");

    private static final ObjectInputFilter FILTER = ObjectInputFilter.Config.createFilter(ALLOWED_CLASSES);

    private final ClassLoader classLoader;

    RestrictedSessionDeserializer(ClassLoader classLoader) {
        this.classLoader = classLoader;
    }

    @Override
    public Object deserialize(InputStream inputStream) throws IOException {
        try (ObjectInputStream in = new ConfigurableObjectInputStream(inputStream, classLoader)) {
            in.setObjectInputFilter(FILTER);
            return in.readObject();
        } catch (ClassNotFoundException e) {
            throw new IOException("Failed to deserialize session attribute", e);
        }
    }
}
