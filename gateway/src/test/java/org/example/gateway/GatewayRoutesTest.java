package org.example.gateway;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Cada destino e um servidor HTTP real que devolve o proprio nome, o metodo e o caminho recebido. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GatewayRoutesTest {

    private static final List<HttpServer> SERVERS = new ArrayList<>();
    private static final HttpClient CLIENT = HttpClient.newHttpClient();

    @Value("${local.server.port}")
    private int port;

    @DynamicPropertySource
    static void destinations(DynamicPropertyRegistry registry) {
        String core = startServer("core");
        String ml = startServer("ml");
        String ia = startServer("ia");
        registry.add("CORE_URL", () -> core);
        registry.add("ML_SERVICE_URL", () -> ml);
        registry.add("IA_SERVICE_URL", () -> ia);
    }

    @AfterAll
    static void stopServers() {
        SERVERS.forEach(server -> server.stop(0));
    }

    @ParameterizedTest
    @CsvSource({
            "GET,  /api/students,             core GET /students",
            "POST, /api/students/1/xp,        core POST /students/1/xp",
            "GET,  /api/ranking?page=0&size=5, core GET /ranking?page=0&size=5",
            "GET,  /ml/health,                ml GET /health",
            "POST, /ia/recomendacoes,         ia POST /recomendacoes"
    })
    void encaminhaParaODestinoSemOPrefixo(String method, String path, String expected) throws Exception {
        HttpResponse<String> response = call(method, path);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo(expected);
    }

    @Test
    void caminhoSemRotaDevolve404() throws Exception {
        assertThat(call("GET", "/students").statusCode()).isEqualTo(404);
    }

    @Test
    void healthRespondeNoProprioGateway() throws Exception {
        HttpResponse<String> response = call("GET", "/actuator/health");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("UP");
    }

    private HttpResponse<String> call(String method, String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .method(method, HttpRequest.BodyPublishers.noBody())
                .build();
        return CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static String startServer(String name) {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            server.createContext("/", exchange -> {
                byte[] body = (name + " " + exchange.getRequestMethod() + " " + exchange.getRequestURI())
                        .getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.start();
            SERVERS.add(server);
            return "http://127.0.0.1:" + server.getAddress().getPort();
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }
}
