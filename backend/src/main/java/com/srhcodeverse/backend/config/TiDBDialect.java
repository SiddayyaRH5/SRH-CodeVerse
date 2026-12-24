package com.srhcodeverse.backend.config;

import org.hibernate.dialect.MySQLDialect;

/**
 * Hibernate dialect adapter for TiDB's MySQL-compatible SQL grammar.
 *
 * <p>Hibernate 7's MySQLDialect may emit {@code FOR UPDATE OF <table-alias>}
 * for alias-scoped pessimistic locks. TiDB supports InnoDB-style
 * {@code SELECT ... FOR UPDATE}, but does not accept the {@code OF <alias>}
 * extension. Returning the unqualified lock clause still locks the selected
 * row(s) and preserves the transaction's pessimistic-write semantics.</p>
 */
public class TiDBDialect extends MySQLDialect {

    @Override
    public String getForUpdateString(String aliases) {
        return getForUpdateString();
    }
}
