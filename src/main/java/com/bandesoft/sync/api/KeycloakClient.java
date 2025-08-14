package com.bandesoft.sync.api;

import com.bandesoft.sync.config.AppConfig;
import com.bandesoft.sync.model.AccessTokenResponse;
import com.bandesoft.sync.model.KeycloakUser;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import okhttp3.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.Collections;
import java.util.Set;
import java.util.stream.Collectors;

public class KeycloakClient {
    private static final Logger logger = LoggerFactory.getLogger(KeycloakClient.class);
    private final AppConfig config;
    private final OkHttpClient httpClient;
    private final ObjectMapper objectMapper;
    private String accessToken; // Le token est maintenant géré intelligemment

    public KeycloakClient(AppConfig config) {
        this.config = config;
        this.httpClient = new OkHttpClient();
        this.objectMapper = new ObjectMapper();
    }

    // Cette méthode reste privée et inchangée
    private void authenticate() throws IOException {
        String url = String.format("%s/realms/%s/protocol/openid-connect/token",
                config.getProperty("keycloak.url"),
                config.getProperty("keycloak.realm"));

        RequestBody body = new FormBody.Builder()
                .add("client_id", config.getProperty("keycloak.client_id"))
                .add("client_secret", config.getProperty("keycloak.client_secret"))
                .add("grant_type", "client_credentials")
                .build();

        Request request = new Request.Builder().url(url).post(body).build();
        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                logger.error("Échec de l'authentification Keycloak: {}", response.body().string());
                throw new IOException("Unexpected code " + response);
            }
            AccessTokenResponse tokenResponse = objectMapper.readValue(response.body().string(), AccessTokenResponse.class);
            this.accessToken = tokenResponse.getAccessToken();
            logger.info("Authentification Keycloak réussie. Nouveau token obtenu.");
        }
    }

    public Set<String> getUsersInRole(String roleName) throws IOException {
        // S'assurer d'avoir un token au départ
        if (accessToken == null) {
            authenticate();
        }

        // Construire la requête
        String url = String.format("%s/admin/realms/%s/roles/%s/users",
                config.getProperty("keycloak.url"),
                config.getProperty("keycloak.realm"),
                roleName);
        Request request = new Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer " + accessToken)
                .build();

        // Premier appel
        Response firstResponse = httpClient.newCall(request).execute();

        // Gérer une réponse 401 (token expiré)
        if (firstResponse.code() == 401) {
            logger.warn("Token Keycloak probablement expiré (code 401). Tentative de ré-authentification...");
            firstResponse.close(); // Très important: fermer manuellement la réponse échouée

            authenticate(); // Demander un nouveau token

            // Reconstruire la requête avec le nouveau token
            Request secondRequest = new Request.Builder()
                    .url(url)
                    .addHeader("Authorization", "Bearer " + accessToken)
                    .build();

            // Retenter l'appel et traiter la nouvelle réponse dans son propre bloc try-with-resources
            try (Response secondResponse = httpClient.newCall(secondRequest).execute()) {
                if (!secondResponse.isSuccessful()) {
                    logger.error("Impossible de récupérer les utilisateurs du rôle '{}' après ré-authentification: {}", roleName, secondResponse.body().string());
                    return Collections.emptySet();
                }
                // Succès de la deuxième tentative
                Set<KeycloakUser> users = objectMapper.readValue(secondResponse.body().string(), new TypeReference<Set<KeycloakUser>>() {
                });
                return users.stream().map(KeycloakUser::getUsername).collect(Collectors.toSet());
            }

        } else {
            // Le token n'a pas expiré, traiter la première réponse dans son propre bloc try-with-resources
            try (firstResponse) {
                if (!firstResponse.isSuccessful()) {
                    logger.error("Impossible de récupérer les utilisateurs du rôle '{}': {}", roleName, firstResponse.body().string());
                    return Collections.emptySet();
                }
                // Succès de la première tentative
                Set<KeycloakUser> users = objectMapper.readValue(firstResponse.body().string(), new TypeReference<Set<KeycloakUser>>() {
                });
                return users.stream().map(KeycloakUser::getUsername).collect(Collectors.toSet());
            }
        }
    }
}