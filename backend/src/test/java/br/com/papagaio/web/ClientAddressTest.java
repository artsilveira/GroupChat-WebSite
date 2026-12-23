package br.com.papagaio.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;

class ClientAddressTest {
    private final MockHttpServletRequest request = new MockHttpServletRequest();

    @Test
    void comesFromCloudflare() {
        request.setRemoteAddr("192.0.2.1");
        request.addHeader("X-Forwarded-For", "192.0.2.2");
        request.addHeader("CF-Connecting-IP", "203.0.113.1");

        assertThat(ClientAddress.of(request)).isEqualTo("203.0.113.1");
    }

    @Test
    void isUnknownWithoutTheHeader() {
        request.setRemoteAddr("192.0.2.1");
        request.addHeader("X-Forwarded-For", "192.0.2.2");

        assertThat(ClientAddress.of(request)).isEqualTo("desconhecido");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "inválido", "localhost", "203.0.113.1, 203.0.113.2", "203.0.113.1:80", "203.0.113.999"})
    void isUnknownWhenInvalid(String address) {
        request.addHeader("CF-Connecting-IP", address);

        assertThat(ClientAddress.of(request)).isEqualTo("desconhecido");
    }
}
