# shellcheck shell=bash disable=SC2034
# Общие настройки скриптов (подключается через source из корня проекта)

# Собранный fat jar (spring-boot-maven-plugin, <finalName>app</finalName> в pom.xml)
APP_JAR="target/app.jar"

# Путь к файлу базы H2 (без расширения). Той же переменной пользуется и приложение.
DB_PATH="${ACCESS_DB_PATH:-./data/access}"
# H2 принимает только пути вида ./x, ../x, /x, ~/x, C:/x
case "$DB_PATH" in
    /*|./*|../*|~*|[A-Za-z]:*) ;;
    *) DB_PATH="./$DB_PATH" ;;
esac

# Maven Wrapper: работает и без установленного Maven (sh: не зависит от бита «исполняемый» у файла)
MVN="sh ./mvnw"

# build_jar: собрать $APP_JAR, если его ещё нет
build_jar() {
    [ -f "$APP_JAR" ] || $MVN -B -ntp -q -DskipTests package
}

# h2_run_script <jdbc-url> <sql-файл>
# Драйвер H2 лежит внутри fat jar (BOOT-INF/lib), поэтому обычный `java -cp app.jar` его не увидит.
# PropertiesLauncher из Spring Boot открывает вложенные jar и запускает любой main-класс (loader.main).
h2_run_script() {
    java -cp "$APP_JAR" -Dloader.main=org.h2.tools.RunScript \
        org.springframework.boot.loader.launch.PropertiesLauncher \
        -url "$1" -user sa -password "" -script "$2"
}
