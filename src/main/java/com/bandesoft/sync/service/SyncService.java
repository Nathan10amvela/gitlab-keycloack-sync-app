package com.bandesoft.sync.service;

import com.bandesoft.sync.api.GitLabClient;
import com.bandesoft.sync.api.KeycloakClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

public class SyncService {
    private static final Logger logger = LoggerFactory.getLogger(SyncService.class);
    private final KeycloakClient keycloakClient;
    private final GitLabClient gitLabClient;
    private final String gitlabGroupPath;
    private final String keycloakRoleName;

    public SyncService(KeycloakClient keycloakClient, GitLabClient gitLabClient, String gitlabGroupPath, String keycloakRoleName) {
        this.keycloakClient = keycloakClient;
        this.gitLabClient = gitLabClient;
        this.gitlabGroupPath = gitlabGroupPath;
        this.keycloakRoleName = keycloakRoleName;
    }

    public void sync() {
        logger.info("=============================================");
        logger.info("Démarrage du cycle de synchronisation pour le groupe '{}'", gitlabGroupPath);
        try {
            Set<String> keycloakUsers = keycloakClient.getUsersInRole(keycloakRoleName);
            logger.info("Utilisateurs attendus depuis Keycloak (rôle '{}'): {}", keycloakRoleName, keycloakUsers);

            Set<String> gitlabUsers = gitLabClient.getGroupMembers(gitlabGroupPath);
            logger.info("Utilisateurs actuels dans GitLab (groupe '{}'): {}", gitlabGroupPath, gitlabUsers);

            // Calcul des différences
            Set<String> usersToAdd = new HashSet<>(keycloakUsers);
            usersToAdd.removeAll(gitlabUsers);

            Set<String> usersToRemove = new HashSet<>(gitlabUsers);
            usersToRemove.removeAll(keycloakUsers);

            // Exécution des actions
            if (usersToAdd.isEmpty() && usersToRemove.isEmpty()) {
                logger.info("Aucun changement nécessaire. Les groupes sont synchronisés.");
            } else {
                addUsers(usersToAdd);
                removeUsers(usersToRemove);
            }

        } catch (IOException e) {
            logger.error("Erreur critique pendant la synchronisation", e);
        }
        logger.info("Fin du cycle de synchronisation.");
        logger.info("=============================================\n");
    }

    private void addUsers(Set<String> usernames) {
        if (usernames.isEmpty()) return;
        logger.info("Utilisateurs à AJOUTER: {}", usernames);
        for (String username : usernames) {
            try {
                Optional<Integer> userIdOpt = gitLabClient.getUserId(username);
                if (userIdOpt.isPresent()) {
                    gitLabClient.addUserToGroup(userIdOpt.get(), gitlabGroupPath);
                } else {
                    logger.warn("Impossible d'ajouter l'utilisateur '{}' : ID non trouvé dans GitLab.", username);
                }
            } catch (IOException e) {
                logger.error("Échec du processus d'ajout pour l'utilisateur '{}'", username, e);
            }
        }
    }

    private void removeUsers(Set<String> usernames) {
        if (usernames.isEmpty()) return;
        logger.info("Utilisateurs à RETIRER: {}", usernames);
        for (String username : usernames) {
            try {
                Optional<Integer> userIdOpt = gitLabClient.getUserId(username);
                if (userIdOpt.isPresent()) {
                    gitLabClient.removeUserFromGroup(userIdOpt.get(), gitlabGroupPath);
                } else {
                    logger.warn("Impossible de retirer l'utilisateur '{}' : ID non trouvé dans GitLab.", username);
                }
            } catch (IOException e) {
                logger.error("Échec du processus de suppression pour l'utilisateur '{}'", username, e);
            }
        }
    }
}