package com.bandesoft.sync;

import com.bandesoft.sync.api.GitLabClient;
import com.bandesoft.sync.api.KeycloakClient;
import com.bandesoft.sync.config.AppConfig;
import com.bandesoft.sync.service.SyncService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class Application {

    private static final Logger logger = LoggerFactory.getLogger(Application.class);

    public static void main(String[] args) {
        logger.info("Démarrage de l'application de synchronisation v2 (multi-mapping)...");

        // 1. Initialisation des composants
        AppConfig config = new AppConfig();
        KeycloakClient keycloakClient = new KeycloakClient(config);
        GitLabClient gitLabClient = new GitLabClient(config);

        // Le SyncService est maintenant générique et réutilisable
        SyncService syncService = new SyncService(keycloakClient, gitLabClient);

        // 2. Récupération de TOUS les mappings depuis la configuration
        Map<String, String> mappings = config.getMappings();
        if (mappings.isEmpty()) {
            logger.warn("Aucun mapping valide n'a été trouvé dans le fichier de configuration. L'application va s'arrêter.");
            return;
        }

        logger.info("Mappings qui seront synchronisés : {}", mappings);

        // 3. Planification de la tâche de synchronisation
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        long interval = Long.parseLong(config.getProperty("sync.interval_minutes"));

        // La tâche planifiée (`Runnable`) va maintenant boucler sur tous les mappings
        Runnable syncTask = () -> {
            logger.info("================== DÉBUT DU CYCLE DE SYNCHRONISATION GÉNÉRAL ==================");
            for (Map.Entry<String, String> mapping : mappings.entrySet()) {
                String keycloakRole = mapping.getKey();
                String gitlabGroup = mapping.getValue();
                // On appelle le service de synchronisation pour chaque paire
                syncService.sync(keycloakRole, gitlabGroup);
            }
            logger.info("================== FIN DU CYCLE DE SYNCHRONISATION GÉNÉRAL ==================\n");
        };

        // Lancement de la tâche planifiée
        scheduler.scheduleAtFixedRate(syncTask, 0, interval, TimeUnit.MINUTES);

        logger.info("Application démarrée. La synchronisation complète se produira toutes les {} minutes.", interval);
    }
}