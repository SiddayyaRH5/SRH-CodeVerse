package com.srhcodeverse.backend.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;

class MigratingPasswordEncoderTest {

    private final MigratingPasswordEncoder encoder = new MigratingPasswordEncoder();
    private final BCryptPasswordEncoder legacyBcrypt = new BCryptPasswordEncoder();

    @Test
    void encodesNewPasswordsWithArgon2idPrefix() {
        String hash = encoder.encode("StrongPass!123");
        assertTrue(hash.startsWith(MigratingPasswordEncoder.ARGON2ID_PREFIX));
        assertTrue(encoder.matches("StrongPass!123", hash));
        assertFalse(encoder.matches("WrongPass!123", hash));
        assertFalse(encoder.upgradeEncoding(hash));
    }

    @Test
    void verifiesUnprefixedLegacyBcryptHashAndFlagsUpgrade() {
        String legacy = legacyBcrypt.encode("LegacyPass!99");
        assertTrue(encoder.matches("LegacyPass!99", legacy));
        assertFalse(encoder.matches("WrongPass", legacy));
        assertTrue(encoder.upgradeEncoding(legacy));
    }

    @Test
    void verifiesPrefixedBcryptHashAndFlagsUpgrade() {
        String prefixed = MigratingPasswordEncoder.BCRYPT_PREFIX + legacyBcrypt.encode("Prefixed!42");
        assertTrue(encoder.matches("Prefixed!42", prefixed));
        assertFalse(encoder.matches("nope", prefixed));
        assertTrue(encoder.upgradeEncoding(prefixed));
    }

    @Test
    void rejectsNullOrUnknownFormatsSafely() {
        assertFalse(encoder.matches(null, encoder.encode("abc")));
        assertFalse(encoder.matches("abc", null));
        assertFalse(encoder.matches("abc", ""));
        assertFalse(encoder.matches("abc", "plaintext-abc"));
    }
}
