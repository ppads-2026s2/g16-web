# Etapa 1: compila o projeto com Maven e gera o .jar
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app

# Baixa as dependências primeiro (fica em cache enquanto o pom.xml não mudar)
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
# Testes rodam localmente (mvn test); aqui pulamos para o build caber no plano gratuito
RUN mvn -B -q package -DskipTests

# Etapa 2: imagem final, só com o Java runtime e o .jar
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar

# O plano gratuito do Render tem 512 MB de RAM: limita o heap do Java a 75% disso
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -Djava.awt.headless=true"

# O Render define a variável PORT; o application.yml já lê ${PORT:8080}
EXPOSE 8080
CMD ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
