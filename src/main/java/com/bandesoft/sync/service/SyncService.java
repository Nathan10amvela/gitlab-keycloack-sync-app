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

    // Le constructeur est maintenant plus simple
    public SyncService(KeycloakClient keycloakClient, GitLabClient gitLabClient) {
        this.keycloakClient = keycloakClient;
        this.gitLabClient = gitLabClient;
    }

    // La méthode principale prend les cibles en paramètre
    public void sync(String keycloakRoleName, String gitlabGroupPath) {
        logger.info("---------------------------------------------");
        logger.info("Début de la synchronisation pour : [Rôle Keycloak: {}] -> [Groupe GitLab: {}]", keycloakRoleName, gitlabGroupPath);
        try {
            Set<String> keycloakUsers = keycloakClient.getUsersInRole(keycloakRoleName);
            logger.info("Utilisateurs attendus depuis Keycloak : {}", keycloakUsers);

            Set<String> gitlabUsers = gitLabClient.getGroupMembers(gitlabGroupPath);
            logger.info("Utilisateurs actuels dans GitLab : {}", gitlabUsers);

            // Calcul des différences
            Set<String> usersToAdd = new HashSet<>(keycloakUsers);
            usersToAdd.removeAll(gitlabUsers);

            Set<String> usersToRemove = new HashSet<>(gitlabUsers);
            usersToRemove.removeAll(keycloakUsers);

            // Exécution des actions
            if (usersToAdd.isEmpty() && usersToRemove.isEmpty()) {
                logger.info("Aucun changement nécessaire pour ce mapping. Les groupes sont synchronisés.");
            } else {
                addUsers(usersToAdd, gitlabGroupPath);
                removeUsers(usersToRemove, gitlabGroupPath);
            }

        } catch (IOException e) {
            logger.error("Erreur critique pendant la synchronisation pour le groupe {}", gitlabGroupPath, e);
        }
        logger.info("Fin de la synchronisation pour : {} -> {}", keycloakRoleName, gitlabGroupPath);
    }

    private void addUsers(Set<String> usernames, String gitlabGroupPath) {
        if (usernames.isEmpty()) return;
        logger.info("Utilisateurs à AJOUTER au groupe '{}': {}", gitlabGroupPath, usernames);
        for (String username : usernames) {
            try {
                Optional<Integer> userIdOpt = gitLabClient.getUserId(username);
                if (userIdOpt.isPresent()) {
                    gitLabClient.addUserToGroup(userIdOpt.get(), gitlabGroupPath);
                } else {
                    logger.warn("Impossible d'ajouter l'utilisateur '{}' : ID non trouvé dans GitLab.", username);
                }
            } catch (IOException e) {
                logger.error("Échec du processus d'ajout pour l'utilisateur '{}' au groupe '{}'", username, gitlabGroupPath, e);
            }
        }
    }

    private void removeUsers(Set<String> usernames, String gitlabGroupPath) {
        if (usernames.isEmpty()) return;
        logger.info("Utilisateurs à RETIRER du groupe '{}': {}", gitlabGroupPath, usernames);
        for (String username : usernames) {
            try {
                Optional<Integer> userIdOpt = gitLabClient.getUserId(username);
                if (userIdOpt.isPresent()) {
                    gitLabClient.removeUserFromGroup(userIdOpt.get(), gitlabGroupPath);
                } else {
                    logger.warn("Impossible de retirer l'utilisateur '{}' : ID non trouvé dans GitLab.", username);
                }
            } catch (IOException e) {
                logger.error("Échec du processus de suppression pour l'utilisateur '{}' du groupe '{}'", username, gitlabGroupPath, e);
            }
        }
    }
}