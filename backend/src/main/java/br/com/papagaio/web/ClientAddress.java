package br.com.papagaio.web;

import jakarta.servlet.http.HttpServletRequest;
import java.net.InetAddress;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** O endereço de rede de quem fez o pedido. */
public final class ClientAddress {
    /**
     * Quem preenche é a Cloudflare, que recusa o pedido se o próprio cliente enviar este cabeçalho. X-Forwarded-For e
     * getRemoteAddr() não servem: os dois trazem o que o cliente quiser escrever.
     */
    private static final String HEADER = "CF-Connecting-IP";
    private static final String UNKNOWN = "desconhecido";

    private static final Logger log = LoggerFactory.getLogger(ClientAddress.class);

    private ClientAddress() {}

    /** Sem um endereço confiável, todos recebem o mesmo valor, em vez de um que o cliente possa escolher. */
    public static String of(HttpServletRequest request) {
        String address = request.getHeader(HEADER);
        if (address != null) {
            try {
                return InetAddress.ofLiteral(address).getHostAddress();
            } catch (IllegalArgumentException invalid) {
                // Segue como se não tivesse vindo.
            }
        }
        log.warn("Pedido sem um {} válido. Os erros de senha de quem chega assim contam juntos.", HEADER);
        return UNKNOWN;
    }
}
