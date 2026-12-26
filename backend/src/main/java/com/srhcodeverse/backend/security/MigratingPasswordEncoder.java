package com.srhcodeverse.backend.security;

import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Argon2id-first password encoder with transparent migration from legacy BCrypt hashes.
 *
 * <p>Supports:
 * <ul>
 *   <li>{@code {argon2id}...} (default for all new hashes and upgrades)</li>
 *   <li>{@code {argon2}...} (legacy Spring Security Argon2 prefix)</li>
 *   <li>{@code {bcrypt}...} (prefixed BCrypt hashes)</li>
 *   <li>Unprefixed {@code $2a$}, {@code $2b$}, {@code $2y$} BCrypt hashes</li>
 * </ul>
 */
public class MigratingPasswordEncoder implements PasswordEncoder {

    public static final String ARGON2ID_PREFIX = "{argon2id}";
    public static final String ARGON2_PREFIX = "{argon2}";
    public static final String BCRYPT_PREFIX = "{bcrypt}";

    // OWASP-aligned baseline tuned for low-memory containers (19 MiB, 2 iterations, 1 lane).
    private final Argon2PasswordEncoder argon2;
    private final BCryptPasswordEncoder bcrypt;

    public MigratingPasswordEncoder() {
        this(new Argon2PasswordEncoder(16, 32, 1, 19456, 2), new BCryptPasswordEncoder());
    }

    public MigratingPasswordEncoder(Argon2PasswordEncoder argon2, BCryptPasswordEncoder bcrypt) {
        this.argon2 = argon2;
        this.bcrypt = bcrypt;
    }

    @Override
    public String encode(CharSequence rawPassword) {
        if (rawPassword == null) {
            throw new IllegalArgumentException("rawPassword cannot be null");
        }
        return ARGON2ID_PREFIX + argon2.encode(rawPassword);
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        if (rawPassword == null || encodedPassword == null || encodedPassword.isBlank()) {
            return false;
        }
        if (encodedPassword.startsWith(ARGON2ID_PREFIX)) {
            return argon2.matches(rawPassword, encodedPassword.substring(ARGON2ID_PREFIX.length()));
        }
        if (encodedPassword.startsWith(ARGON2_PREFIX)) {
            return argon2.matches(rawPassword, encodedPassword.substring(ARGON2_PREFIX.length()));
        }
        if (encodedPassword.startsWith(BCRYPT_PREFIX)) {
            return bcrypt.matches(rawPassword, encodedPassword.substring(BCRYPT_PREFIX.length()));
        }
        if (isLegacyBcryptHash(encodedPassword)) {
            return bcrypt.matches(rawPassword, encodedPassword);
        }
        return false;
    }

    @Override
    public boolean upgradeEncoding(String encodedPassword) {
        if (encodedPassword == null || encodedPassword.isBlank()) {
            return false;
        }
        return !encodedPassword.startsWith(ARGON2ID_PREFIX);
    }

    static boolean isLegacyBcryptHash(String hash) {
        return hash.startsWith("$2a$") || hash.startsWith("$2b$") || hash.startsWith("$2y$");
    }
}
