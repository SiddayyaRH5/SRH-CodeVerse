package com.srhcodeverse.backend.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

class TiDBDialectTest {

    @Test
    void emitsTidbCompatiblePessimisticWriteClauseWithoutAliasList() {
        String sqlFragment = new TiDBDialect().getForUpdateString("u1_0");

        assertTrue(sqlFragment.toLowerCase().contains("for update"),
                "Pessimistic write locking must remain enabled");
        assertFalse(sqlFragment.toLowerCase().contains(" of "),
                "TiDB does not support the FOR UPDATE OF alias extension");
        assertFalse(sqlFragment.contains("u1_0"),
                "The generated lock clause must not contain Hibernate table aliases");
    }
}
