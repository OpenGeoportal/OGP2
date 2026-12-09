# OpenGeoportal: the Spring Boot jar on a Java 21 runtime.
#
# Build:  docker build -t opengeoportal .
# Run:    the container expects the deployment's directories at the same paths as a host install,
#         so the existing properties and logback config work unchanged:
#           /usr/local/geoportal/config           application-<profile>.properties, logback-spring.xml (read-only)
#           /usr/local/geoportal/logs             log files (logback writes ./logs)
#           /usr/local/geoportal/local_resources  site overrides served before the built-in files (read-only)
#         plus a writable temp directory passed as -Djava.io.tmpdir in JAVA_TOOL_OPTIONS.
#         Arguments are passed to the app, e.g. --spring.profiles.active=prod.

FROM docker.io/library/maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY geoportal/pom.xml .
RUN --mount=type=cache,target=/root/.m2 mvn -B -q dependency:go-offline
COPY geoportal/frontend ./frontend
COPY geoportal/src ./src
# The build also installs Node (cached in .m2) and runs the Vite build in frontend/.
RUN --mount=type=cache,target=/root/.m2 --mount=type=cache,target=/root/.npm mvn -B -q -DskipTests package

FROM docker.io/library/eclipse-temurin:21-jre

# A fixed non-root uid, so a deployment can map it to its own account (podman UserNS=keep-id:uid=10001).
RUN groupadd --gid 10001 ogp && useradd --uid 10001 --gid ogp --no-create-home --shell /usr/sbin/nologin ogp

COPY --from=build /src/target/opengeoportal.jar /opt/opengeoportal/opengeoportal.jar

# Spring Boot reads ./config/application-*.properties from the working directory.
WORKDIR /usr/local/geoportal
USER 10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/opt/opengeoportal/opengeoportal.jar"]
