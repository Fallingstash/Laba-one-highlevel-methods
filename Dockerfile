# Образ консольного приложения проверки доступа.
# Собирается из готового target/app.jar (Spring Boot fat jar: все зависимости уже внутри),
# поэтому отдельной директории lib/ и classpath не нужно.
FROM eclipse-temurin:21-jre

# UTF-8 в консоли: справка приложения содержит кириллицу
ENV LANG=C.UTF-8

WORKDIR /app
COPY target/app.jar /app/app.jar
COPY scripts/init.sql scripts/fill.sql /tmp/sql/

# Журнал приложения пишется в файл (в консоль ничего не выводится)
ENV ACCESS_LOG_PATH=/app/logs/access-control.log

# База H2 создаётся при сборке образа теми же скриптами, что и scripts/init-db.sh.
# Драйвер H2 лежит внутри fat jar (BOOT-INF/lib), поэтому утилита RunScript запускается через PropertiesLauncher.
# Приложение ищет базу в ./data/access (WORKDIR /app).
RUN mkdir -p /app/data /app/logs \
 && for script in init.sql fill.sql; do \
      java -cp /app/app.jar -Dloader.main=org.h2.tools.RunScript \
        org.springframework.boot.loader.launch.PropertiesLauncher \
        -url jdbc:h2:file:/app/data/access -user sa -password "" -script "/tmp/sql/$script" || exit 1; \
    done \
 && rm -rf /tmp/sql \
 && useradd --system --no-create-home --no-log-init app \
 && chown -R app /app/data /app/logs

USER app

# exec-форма: аргументы после имени образа передаются приложению, а код завершения
# приложения становится кодом завершения контейнера.
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
