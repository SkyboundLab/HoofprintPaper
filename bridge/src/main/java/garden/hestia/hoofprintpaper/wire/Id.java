package garden.hestia.hoofprintpaper.wire;

import java.util.Objects;

/**
 * A namespaced identifier ({@code namespace:path}), the plain-Java
 * replacement for Mojang's {@code net.minecraft.resources.Identifier}.
 *
 * <p>Validation mirrors Mojang's rules: the namespace is
 * {@code [a-z0-9._-]+}, the path is {@code [a-z0-9/._-]+}. Parsing a
 * bare name without a colon defaults to the {@code minecraft} namespace,
 * as Mojang's parser does.
 */
public record Id(String namespace, String path) {
    public static final String DEFAULT_NAMESPACE = "minecraft";

    public Id {
        Objects.requireNonNull(namespace, "namespace");
        Objects.requireNonNull(path, "path");
        if (!isValidNamespace(namespace)) {
            throw new IllegalArgumentException("Invalid namespace '" + namespace + "'");
        }
        if (!isValidPath(path)) {
            throw new IllegalArgumentException("Invalid path '" + path + "'");
        }
    }

    public static Id of(String namespace, String path) {
        return new Id(namespace, path);
    }

    public static Id parse(String raw) {
        Objects.requireNonNull(raw, "id");
        int colon = raw.indexOf(':');
        if (colon < 0) {
            return new Id(DEFAULT_NAMESPACE, raw);
        }
        return new Id(raw.substring(0, colon), raw.substring(colon + 1));
    }

    /** Lenient parse: null on invalid input instead of throwing. */
    public static Id tryParse(String raw) {
        try {
            return parse(raw);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static boolean isValidNamespace(String namespace) {
        if (namespace.isEmpty()) return false;
        for (int i = 0; i < namespace.length(); i++) {
            char c = namespace.charAt(i);
            if (!(c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '.' || c == '_' || c == '-')) return false;
        }
        return true;
    }

    public static boolean isValidPath(String path) {
        if (path.isEmpty()) return false;
        for (int i = 0; i < path.length(); i++) {
            char c = path.charAt(i);
            if (!(c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '.' || c == '_' || c == '-' || c == '/')) return false;
        }
        return true;
    }

    @Override
    public String toString() {
        return namespace + ":" + path;
    }
}
