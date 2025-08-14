package com.bandesoft.sync.api;

import com.bandesoft.sync.config.AppConfig;
import com.bandesoft.sync.model.GitLabUser;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import okhttp3.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public class GitLabClient {

    private static final Logger logger = LoggerFactory.getLogger(GitLabClient.class);
    private final AppConfig config;
    private final OkHttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final String gitlabApiUrl;

    public GitLabClient(AppConfig config) {
        this.config = config;
        this.httpClient = new OkHttpClient();
        this.objectMapper = new ObjectMapper();
        this.gitlabApiUrl = config.getProperty("gitlab.url") + "/api/v4";
    }

    public Set<String> getGroupMembers(String groupPath) throws IOException {
        String url = String.format("%s/groups/%s/members/all", gitlabApiUrl, groupPath);
        Request request = new Request.Builder()
                .url(url)
                .addHeader("PRIVATE-TOKEN", config.getProperty("gitlab.private_token"))
                .build();

        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                logger.error("Impossible de récupérer les membres du groupe GitLab '{}': {}", groupPath, response.body().string());
                return Collections.emptySet();
            }
            Set<GitLabUser> members = objectMapper.readValue(response.body().string(), new TypeReference<Set<GitLabUser>>() {});
            return members.stream().map(GitLabUser::getUsername).collect(Collectors.toSet());
        }
    }

    public Optional<Integer> getUserId(String username) throws IOException {
        String url = String.format("%s/users?username=%s", gitlabApiUrl, username);
        Request request = new Request.Builder()
                .url(url)
                .addHeader("PRIVATE-TOKEN", config.getProperty("gitlab.private_token"))
                .build();

        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                logger.error("Impossible de trouver l'utilisateur GitLab '{}': {}", username, response.body().string());
                return Optional.empty();
            }
            List<GitLabUser> users = objectMapper.readValue(response.body().string(), new TypeReference<List<GitLabUser>>() {});
            return users.stream().findFirst().map(GitLabUser::getId);
        }
    }

    public void addUserToGroup(int userId, String groupPath) throws IOException {
        String url = String.format("%s/groups/%s/members", gitlabApiUrl, groupPath);
        RequestBody body = new FormBody.Builder()
                .add("user_id", String.valueOf(userId))
                .add("access_level", "30") // 30 = Developer. 40 = Maintainer.
                .build();

        Request request = new Request.Builder()
                .url(url)
                .addHeader("PRIVATE-TOKEN", config.getProperty("gitlab.private_token"))
                .post(body)
                .build();

        try (Response response = httpClient.newCall(request).execute()) {
            if (response.isSuccessful() || response.code() == 409) { // 409 = Conflict, member already exists
                logger.info("Utilisateur ID {} ajouté avec succès au groupe {} (ou déjà présent).", userId, groupPath);
            } else {
                logger.error("Échec de l'ajout de l'utilisateur ID {} au groupe {}: {}", userId, groupPath, response.body().string());
            }
        }
    }

    public void removeUserFromGroup(int userId, String groupPath) throws IOException {
        String url = String.format("%s/groups/%s/members/%d", gitlabApiUrl, groupPath, userId);
        Request request = new Request.Builder()
                .url(url)
                .addHeader("PRIVATE-TOKEN", config.getProperty("gitlab.private_token"))
                .delete()
                .build();

        try (Response response = httpClient.newCall(request).execute()) {
            if (response.isSuccessful()) {
                logger.info("Utilisateur ID {} retiré avec succès du groupe {}.", userId, groupPath);
            } else {
                logger.error("Échec de la suppression de l'utilisateur ID {} du groupe {}: {}", userId, groupPath, response.body().string());
            }
        }
    }
}