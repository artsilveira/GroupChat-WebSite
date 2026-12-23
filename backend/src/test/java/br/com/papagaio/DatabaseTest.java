package br.com.papagaio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

class DatabaseTest extends IntegrationTest {
    @Test
    void migrationCreatesTheGroup() {
        assertThat(jdbc.sql("select name from groups").query(String.class).single()).isEqualTo("Papagaio");
    }

    @Test
    void usernameIsUniqueIgnoringCase() {
        insertMember("ana", "hash");

        assertThatThrownBy(() -> insertMember("ANA", "hash")).isInstanceOf(DuplicateKeyException.class);
    }
}
