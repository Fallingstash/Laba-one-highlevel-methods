# Образ консольного приложения проверки доступа.
# Собирается из готового app.jar (fat jar: Kotlin, kotlinx-cli и драйвер H2 уже внутри),
# поэтому отдельной директории lib/ и classpath не нужно.
FROM eclipse-temurin:21-jre

# UTF-8 в консоли: справка приложения содержит кириллицу
ENV LANG=C.UTF-8

WORKDIR /app
COPY app.jar /app/app.jar
COPY scripts/init.sql scripts/fill.sql /tmp/sql/

# База H2 создаётся при сборке образа теми же скриптами, что и scripts/init-db.sh.
# Утилита RunScript и драйвер берутся из самого app.jar. Приложение ищет базу в ./data/access (WORKDIR /app).
RUN mkdir -p /app/data \
 && java -cp /app/app.jar org.h2.tools.RunScript -url jdbc:h2:file:/app/data/access -user sa -password "" -script /tmp/sql/init.sql \
 && java -cp /app/app.jar org.h2.tools.RunScript -url jdbc:h2:file:/app/data/access -user sa -password "" -script /tmp/sql/fill.sql \
 && rm -rf /tmp/sql \
 && useradd --system --no-create-home --no-log-init app \
 && chown -R app /app/data

USER app

# exec-форма: аргументы после имени образа передаются приложению, а код завершения
# приложения становится кодом завершения контейнера.
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
