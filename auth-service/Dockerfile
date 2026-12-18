FROM eclipse-temurin:25-jdk AS builder
WORKDIR /app

RUN apt-get update && \
    apt-get install -y wget ca-certificates && \
    rm -rf /var/lib/apt/lists/* && \
    wget -qO- "https://maven-central.storage-download.googleapis.com/maven2/org/apache/maven/apache-maven/3.9.16/apache-maven-3.9.16-bin.tar.gz" | \
    tar xz -C /opt && \
    ln -sf /opt/apache-maven-3.9.16/bin/mvn /usr/local/bin/mvn

COPY pom.xml .
COPY .mvn ./.mvn
RUN mvn dependency:go-offline -B

COPY src ./src
RUN mvn package -DskipTests -B

FROM eclipse-temurin:25-jre
RUN apt-get update && \
    apt-get install -y --no-install-recommends wget ca-certificates && \
    rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=builder /app/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
