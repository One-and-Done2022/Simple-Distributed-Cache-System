FROM ubuntu:20.04

# Set environment variables to avoid interactive prompts
ENV DEBIAN_FRONTEND=noninteractive
ENV TZ=Asia/Shanghai

# Install OpenJDK 11 and Maven
RUN apt-get update && \
    apt-get install -y openjdk-11-jdk maven && \
    apt-get clean && \
    rm -rf /var/lib/apt/lists/*

# Set working directory
WORKDIR /app

# Copy project files
COPY pom.xml /app/
COPY src /app/src/

# Build the application
RUN mvn clean package -DskipTests

# Expose port (will be overridden by docker-compose)
EXPOSE 8080

# Set entrypoint
ENTRYPOINT ["java", "-jar", "/app/target/distributed-cache-1.0.0-jar-with-dependencies.jar"]
