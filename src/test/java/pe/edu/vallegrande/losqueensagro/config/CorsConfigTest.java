package pe.edu.vallegrande.losqueensagro.config;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

class CorsConfigTest {

    private static final String LOCAL_WEB_ORIGIN = "http://localhost:8082";
    private static final String PUBLIC_IP_ORIGIN = "http://3.215.44.248:30080";

    @Test
    void allowsLocalAndPublicIpOriginsByDefault() {
        WebTestClient webTestClient = buildClient(new String[] {"*"});

        assertPreflightAllowed(webTestClient, LOCAL_WEB_ORIGIN);
        assertPreflightAllowed(webTestClient, PUBLIC_IP_ORIGIN);
    }

    @Test
    void restrictsOriginsWhenConfiguredExplicitly() {
        WebTestClient webTestClient = buildClient(
                new String[] {LOCAL_WEB_ORIGIN, " " + PUBLIC_IP_ORIGIN + " "});

        assertPreflightAllowed(webTestClient, PUBLIC_IP_ORIGIN);

        webTestClient.options()
                .uri("/api/products")
                .header(HttpHeaders.ORIGIN, "http://evil.example.com")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                .exchange()
                .expectStatus().isForbidden();
    }

    private WebTestClient buildClient(String[] allowedOrigins) {
        return WebTestClient.bindToController(new TestApiController())
                .webFilter(new CorsConfig(allowedOrigins).corsWebFilter())
                .configureClient()
                .baseUrl("http://backend.test:8081")
                .build();
    }

    private void assertPreflightAllowed(WebTestClient webTestClient, String origin) {
        webTestClient.options()
                .uri("/api/products")
                .header(HttpHeaders.ORIGIN, origin)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "content-type")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, origin)
                .expectHeader().value(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS,
                        methods -> org.junit.jupiter.api.Assertions.assertTrue(
                                methods.contains("GET")));
    }

    @RestController
    static class TestApiController {

        @GetMapping("/api/products")
        Mono<String> listProducts() {
            return Mono.just("[]");
        }
    }
}
