package com.bandesoft.sync.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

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

    public String getProperty(String key) {
        return properties.getProperty(key);
    }
}