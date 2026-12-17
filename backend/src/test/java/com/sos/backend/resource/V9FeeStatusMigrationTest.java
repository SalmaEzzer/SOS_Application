package com.sos.backend.resource;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class V9FeeStatusMigrationTest {

    @Test
    @DisplayName("V9 migration script must exist and contain correct fee_status definition and partial index")
    void v9MigrationScriptContainsRequiredSql() throws Exception {
        InputStream stream = getClass().getResourceAsStream("/db/migration/V9__add_resource_fee_status.sql");
        assertNotNull(stream, "V9__add_resource_fee_status.sql must exist in db/migration classpath");

        String sql = new String(stream.readAllBytes(), StandardCharsets.UTF_8);

        assertTrue(sql.contains("ADD COLUMN fee_status VARCHAR(20) NOT NULL DEFAULT 'UNKNOWN'"),
                "V9 SQL must add fee_status column with DEFAULT 'UNKNOWN'");
        assertTrue(sql.contains("ck_resources_fee_status CHECK (fee_status IN ('FREE', 'PAID', 'PARTIALLY_FREE', 'UNKNOWN'))"),
                "V9 SQL must define ck_resources_fee_status check constraint with contract values");
        assertTrue(sql.contains("CREATE INDEX ix_resources_fee_status ON sos.resources (fee_status) WHERE publication_status = 'PUBLISHED'"),
                "V9 SQL must define partial index ix_resources_fee_status for published resources");
    }
}
