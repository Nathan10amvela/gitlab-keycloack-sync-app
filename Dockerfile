# Étape 1: La base de notre image
# On utilise une image officielle OpenJDK 17 qui contient seulement le nécessaire pour exécuter Java (JRE).
# L'étiquette "-slim" signifie qu'elle est optimisée pour être petite.
FROM openjdk:17-jre-slim

# Définir le répertoire de travail à l'intérieur du conteneur.
# Toutes les commandes suivantes seront exécutées depuis ce dossier.
WORKDIR /app

# Copier le fichier JAR que nous avons construit de notre machine locale (depuis le dossier target)
# vers l'intérieur du conteneur. On le renomme en "app.jar" pour plus de simplicité.
COPY target/gitlab-keycloak-sync-1.0-SNAPSHOT.jar app.jar

# IMPORTANT: On ne copie PAS le fichier application.properties !
# Il sera fourni au moment de lancer le conteneur pour ne pas stocker de secrets dans l'image.

# Indiquer à Docker quelle commande lancer lorsque le conteneur démarre.
# Ceci exécute notre application Java.
CMD ["java", "-jar", "app.jar"]