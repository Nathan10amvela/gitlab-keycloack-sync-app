package com.bandesoft.sync;

import com.bandesoft.sync.api.GitLabClient;
import com.bandesoft.sync.api.KeycloakClient;
import com.bandesoft.sync.config.AppConfig;
import com.bandesoft.sync.service.SyncService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class Application {

    private static final Logger logger = LoggerFactory.getLogger(Application.class);

    public static void main(String[] args) {
        logger.info("Démarrage de l'application de synchronisation GitLab-Keycloak...");

        // 1. Initialisation
        AppConfig config = new AppConfig();
        KeycloakClient keycloakClient = new KeycloakClient(config);
        GitLabClient gitLabClient = new GitLabClient(config);

        String gitlabGroup = config.getProperty("target.gitlab_group_path");
        String keycloakRole = config.getProperty("target.keycloak_role_name");

        SyncService syncService = new SyncService(keycloakClient, gitLabClient, gitlabGroup, keycloakRole);

        // 2. Planification
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        long interval = Long.parseLong(config.getProperty("sync.interval_minutes"));

        scheduler.scheduleAtFixedRate(syncService::sync, 0, interval, TimeUnit.MINUTES);

        logger.info("Application démarrée. La synchronisation se produira toutes les {} minutes.", interval);
    }
}