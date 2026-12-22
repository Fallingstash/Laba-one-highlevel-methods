# Образ консольного приложения проверки доступа.
# Собирается из готового target/app.jar (Spring Boot fat jar: все зависимости и миграции Flyway уже внутри),
# поэтому отдельной директории lib/ и classpath не нужно.
FROM eclipse-temurin:21-jre

# UTF-8 в консоли: справка приложения содержит кириллицу
ENV LANG=C.UTF-8

WORKDIR /app
COPY target/app.jar /app/app.jar

# Журнал приложения пишется в файл (в консоль ничего не выводится)
ENV ACCESS_LOG_PATH=/app/logs/access-control.log

# База H2 (./data/access) создаётся самим приложением: H2 создаёт файл, Flyway накатывает миграции.
# Пробный запуск при сборке образа создаёт базу заранее (контейнеры стартуют быстро) и заодно проверяет,
# что приложение работает: сборка падает, если код ответа не 0.
RUN mkdir -p /app/data /app/logs \
 && java -jar /app/app.jar --login alice --password qwerty --action read --resource A.B.C --volume 10 \
 && useradd --system --no-create-home --no-log-init app \
 && chown -R app /app/data /app/logs

USER app

# exec-форма: аргументы после имени образа передаются приложению, а код завершения
# приложения становится кодом завершения контейнера.
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
