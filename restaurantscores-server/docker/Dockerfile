FROM eclipse-temurin:17.0.21.1_2-jre-noble@sha256:f6a19c1962bad247c71c7a265ea3bd4798a09791fd09b5b43ef91cca6c70902e
ARG JAR_FILE=restaurantscores-server/build/libs/restaurantscores-server-0.0.1-SNAPSHOT.jar
WORKDIR /app
COPY ${JAR_FILE} /app/app.jar
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java \"-Dserver.port=${PORT:-8080}\" -jar /app/app.jar"]
