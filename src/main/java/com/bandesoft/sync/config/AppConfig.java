package com.bandesoft.sync.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.Properties;
import java.util.stream.Collectors;

public class AppConfig {

    private static final Logger logger = LoggerFactory.getLogger(AppConfig.class);
    private final Properties properties = new Properties();

    public AppConfig() {
        try (InputStream input = getClass().getClassLoader().getResourceAsStream("application.properties")) {
            if (input == null) {
                logger.error("Désolé, impossible de trouver le fichier application.properties");
                throw new RuntimeException("application.properties not found in classpath");
            }
            properties.load(input);
            logger.info("Configuration chargée avec succès.");
        } catch (IOException ex) {
            logger.error("Erreur lors du chargement de la configuration", ex);
            throw new RuntimeException(ex);
        }
    }

    /**
     * Parse la propriété 'sync.mappings' et la retourne sous forme de Map.
     * La clé de la Map est le rôle Keycloak, la valeur est le groupe GitLab.
     * @return Une Map des mappings à synchroniser.
     */
    public Map<String, String> getMappings() {
        String mappingsProperty = getProperty("sync.mappings");
        if (mappingsProperty == null || mappingsProperty.trim().isEmpty()) {
            logger.warn("Aucun mapping défini dans la propriété 'sync.mappings'. Aucune synchronisation ne sera effectuée.");
            return Collections.emptyMap();
        }

        try {
            // Sépare les paires par la virgule, puis chaque paire par les deux-points.
            return Arrays.stream(mappingsProperty.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .map(pair -> pair.split(":"))
                    .filter(parts -> parts.length == 2)
                    .collect(Collectors.toMap(
                            parts -> parts[0].trim(), // Clé = rôle Keycloak
                            parts -> parts[1].trim()  // Valeur = groupe GitLab
                    ));
        } catch (Exception e) {
            logger.error("Erreur lors du parsing de la propriété 'sync.mappings'. Vérifiez le format. Il doit être 'role1:group1,role2:group2'.", e);
            return Collections.emptyMap();
        }
    }

    public String getProperty(String key) {
        return properties.getProperty(key);
    }
}