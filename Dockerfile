FROM eclipse-temurin:25-jre

RUN mkdir -p /home/languagemate/.languagemate/logs \
        /home/languagemate/.languagemate/credentials/google-drive-tokens \
    && chown -R 10001:10001 /home/languagemate

WORKDIR /app

COPY --chown=10001:10001 target/*.jar /app/language-mate.jar

USER 10001:10001

ENV HOME=/home/languagemate

EXPOSE 9091

# A container must listen on its network interface. Override this value at runtime
# if the container is used in another networking environment.
ENV SERVER_ADDRESS=0.0.0.0

ENTRYPOINT ["java", "-Duser.home=/home/languagemate", "-jar", "/app/language-mate.jar"]
