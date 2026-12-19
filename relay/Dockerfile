# HandyMod-Relay als Container:
#   docker build -t handymod-relay .
#   docker run -d --name handymod-relay -p 25580:25580 -v handymod-relay:/daten --restart unless-stopped handymod-relay
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY handymod-relay-*.jar /app/handymod-relay.jar
VOLUME /daten
EXPOSE 25580
CMD ["java", "-Xmx256m", "-jar", "/app/handymod-relay.jar", "--port", "25580", "--daten", "/daten"]
