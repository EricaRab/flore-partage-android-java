# Construit le serveur puis l'exécute dans une image légère.
FROM eclipse-temurin:21-jdk AS construction
WORKDIR /app
COPY . .
# Render gratuit = 512 Mo : on limite Gradle pour éviter l'échec par manque de mémoire.
RUN chmod +x gradlew \
 && GRADLE_OPTS="-Dorg.gradle.jvmargs=-Xmx512m -Dfile.encoding=UTF-8" \
    ./gradlew bootJar --no-daemon --max-workers=2

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=construction /app/build/libs/flore-partage-serveur.jar app.jar
# Sur un hébergeur, le serveur doit écouter sur toutes les interfaces.
ENV SERVER_ADDRESS=0.0.0.0
# Le tas JVM suit la mémoire du conteneur (512 Mo sur l'offre gratuite).
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=60"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
