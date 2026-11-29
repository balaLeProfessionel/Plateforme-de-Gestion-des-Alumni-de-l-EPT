# API de la pile de démonstration : le JAR de production, construit sans retélécharger les dépendances à chaque fois.
# Les quatre premières instructions sont celles de backend/Dockerfile.dev : Docker réutilise la couche des dépendances
# déjà construite pour la pile de développement, et ne la refait que si pom.xml change.
# Contexte : backend/.
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn dependency:go-offline
COPY src ./src
# Hors ligne d'abord ; en ligne seulement s'il manque un greffon de construction.
RUN mvn -o -q package -DskipTests || mvn -q package -DskipTests

FROM eclipse-temurin:25-jre-alpine
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
