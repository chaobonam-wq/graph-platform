package vn.graphplatform.auth.integration;

import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import tools.jackson.databind.json.JsonMapper;

/**
 * Máy chủ danh tính giả, đủ cho luồng Authorization Code có PKCE. Người đang ngồi trước trình duyệt là {@link #person}.
 */
public final class IdentityServer {
    static final String CLIENT = "graph-platform";
    static final String SECRET = "bi-mat-thu";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private record Leaving(Map<String, String> asked, Map<String, Object> person) {}

    private final HttpServer server;
    private final RSAKey key;
    private final Map<String, Leaving> codes = new ConcurrentHashMap<>();
    private final Map<String, Map<String, Object>> given = new ConcurrentHashMap<>();
    volatile Map<String, Object> person = Map.of();
    /** Người dùng bấm từ chối. */
    volatile boolean refuses;

    IdentityServer() {
        try {
            key = new RSAKeyGenerator(2048).keyID("k1").generate();
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        server.createContext(
                "/.well-known/openid-configuration",
                exchange -> json(
                        exchange,
                        Map.of(
                                "issuer",
                                issuer(),
                                "authorization_endpoint",
                                issuer() + "/authorize",
                                "token_endpoint",
                                issuer() + "/token",
                                "userinfo_endpoint",
                                issuer() + "/userinfo",
                                "jwks_uri",
                                issuer() + "/keys",
                                "response_types_supported",
                                new String[] {"code"},
                                "subject_types_supported",
                                new String[] {"public"},
                                "id_token_signing_alg_values_supported",
                                new String[] {"RS256"})));
        server.createContext("/keys", exchange -> json(exchange, new JWKSet(key.toPublicJWK()).toJSONObject()));
        server.createContext("/authorize", this::authorize);
        server.createContext("/token", this::token);
        server.createContext(
                "/userinfo",
                exchange -> json(
                        exchange,
                        given.get(exchange.getRequestHeaders()
                                .getFirst("Authorization")
                                .substring("Bearer ".length()))));
        server.start();
    }

    String issuer() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    void stop() {
        server.stop(0);
    }

    static Map<String, Object> person(String subject, String username, String name) {
        return Map.of(
                "sub",
                subject,
                "preferred_username",
                username,
                "name",
                name,
                "email",
                username + "@cong-ty.vn",
                "email_verified",
                true);
    }

    private void authorize(HttpExchange exchange) throws IOException {
        Map<String, String> asked = form(exchange.getRequestURI().getRawQuery());
        String code = UUID.randomUUID().toString();
        codes.put(code, new Leaving(asked, person));
        String answer = refuses ? "error=access_denied" : "code=" + code;
        exchange.getResponseHeaders()
                .add(
                        "Location",
                        asked.get("redirect_uri") + "?" + answer + "&state="
                                + URLEncoder.encode(asked.get("state"), StandardCharsets.UTF_8));
        exchange.sendResponseHeaders(302, -1);
    }

    private void token(HttpExchange exchange) throws IOException {
        Map<String, String> form = form(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
        String login =
                "Basic " + Base64.getEncoder().encodeToString((CLIENT + ":" + SECRET).getBytes(StandardCharsets.UTF_8));
        Leaving leaving = codes.remove(form.getOrDefault("code", ""));
        if (leaving == null
                || !login.equals(exchange.getRequestHeaders().getFirst("Authorization"))
                || !challenge(form.get("code_verifier")).equals(leaving.asked.get("code_challenge"))) {
            exchange.sendResponseHeaders(400, -1);
            return;
        }
        Map<String, Object> claims = new LinkedHashMap<>(leaving.person);
        claims.put("nonce", leaving.asked.get("nonce"));
        String access = UUID.randomUUID().toString();
        given.put(access, leaving.person);
        json(
                exchange,
                Map.of(
                        "access_token",
                        access,
                        "token_type",
                        "Bearer",
                        "expires_in",
                        300,
                        "id_token",
                        jwt(CLIENT, 300, "JWT", claims)));
    }

    /** JWT do máy chủ này ký, cho người có những thông tin đó. */
    String jwt(String audience, int seconds, String type, Map<String, Object> claims) {
        return jwt(key, issuer(), audience, seconds, type, claims);
    }

    static String jwt(
            RSAKey key, String issuer, String audience, int seconds, String type, Map<String, Object> claims) {
        JWTClaimsSet.Builder body = new JWTClaimsSet.Builder()
                .issuer(issuer)
                .audience(audience)
                .issueTime(Date.from(Instant.now().minusSeconds(3600)))
                .expirationTime(Date.from(Instant.now().plusSeconds(seconds)));
        claims.forEach(body::claim);
        try {
            SignedJWT jwt = new SignedJWT(
                    new JWSHeader.Builder(JWSAlgorithm.RS256)
                            .keyID("k1")
                            .type(new JOSEObjectType(type))
                            .build(),
                    body.build());
            jwt.sign(new RSASSASigner(key));
            return jwt.serialize();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String challenge(String verifier) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(String.valueOf(verifier).getBytes(StandardCharsets.US_ASCII));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    static Map<String, String> form(String text) {
        return Arrays.stream(text.split("&"))
                .map(pair -> pair.split("=", 2))
                .collect(Collectors.toMap(pair -> pair[0], pair -> URLDecoder.decode(pair[1], StandardCharsets.UTF_8)));
    }

    private static void json(HttpExchange exchange, Object body) throws IOException {
        byte[] bytes = JSON.writeValueAsBytes(body);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }
}
