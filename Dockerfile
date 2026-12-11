# Build the Java server and package all runtime dependencies into one JAR.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml .
COPY src ./src
RUN mvn -B -DskipTests package

# Small runtime image for the Render WebSocket service.
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /workspace/target/chatapp.jar /app/chatapp.jar
ENV PORT=10000
ENV CHAT_DB_PATH=/var/data/chat_app.db
EXPOSE 10000
CMD ["sh", "-c", "java -cp /app/chatapp.jar com.chatapp.server.ChatServer ${PORT:-10000}"]
