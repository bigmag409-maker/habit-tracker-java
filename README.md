# Ритм — трекер привычек

Добавьте привычку, отмечайте её выполнение по дням и смотрите прогресс за неделю. Данные профилей, привычек и отметок хранятся в PostgreSQL.

## Запуск

Из корня репозитория в PowerShell. Нужен запущенный Docker Desktop или Docker Engine с Compose.

```powershell
if (!(Test-Path db-password.txt)) {
    [IO.File]::WriteAllText((Join-Path $PWD 'db-password.txt'), [guid]::NewGuid().ToString('N'))
}
docker compose up --build -d --wait
docker compose ps
```

Сайт откроется по адресу [http://localhost:8080](http://localhost:8080/). Если порт занят, задайте другой, например `$env:WEB_PORT = '8090'`, и используйте его в адресе сайта. Внешний доступ к приложению ограничен loopback. Пароль базы берётся из файла `db-password.txt` через Compose secret и исключён из Git. На Linux этот файл должен быть доступен для чтения процессам контейнеров.

Первый запуск создаёт БД `app` и таблицы. В браузере нажмите **Новая привычка**, введите имя и название, затем отметьте выполнение в таблице. Повторный клик снимает отметку. Даты показаны по московскому времени. Браузер запоминает идентификатор учебного профиля. У профиля нет пароля.

```powershell
docker compose logs -f habits activity
docker compose stop
```

Команда `docker compose down` удаляет контейнеры, но оставляет данные в томе `db_data`. При переходе с этапа Compose на итоговый старые записи из таблицы `habits` переходят к профилю `00000000-0000-0000-0000-000000000004`, если используется тот же том.

На компьютере, где проект проверялся в WSL, команды Docker можно выполнять из корня проекта через `wsl -d HabitTrackerDocker -- docker compose ps` и аналогично для других команд.

## Архитектура

| Сервис | Назначение | Порт в сети Compose |
| --- | --- | --- |
| `gateway` | Отдаёт сайт и направляет HTTP-запросы к профилям и привычкам | 8080 |
| `profiles` | Создаёт и читает профили | 8081 |
| `habits` | Добавляет привычки, возвращает выбранную неделю, сохраняет и снимает отметки | 8082 |
| `activity` | Принимает события о действиях и пишет их в журнал | 8083 |
| `db` | PostgreSQL 16 с томом `db_data` | 5432 |

Gateway, Profiles, Habits и Activity — отдельные контейнеры Java 21 с собственными Dockerfile. Profiles и Habits подключаются к общей базе по JDBC. Перед созданием привычки Habits проверяет профиль по HTTP. После сохранения привычки или изменения отметки Habits отправляет событие в Activity. Если Activity временно недоступен, отметка остаётся в базе.

Стек проекта — Java 21, Maven, Java HTTP Server, Gson, PostgreSQL, JDBC, HTML, CSS, JavaScript, Docker Compose, Git и GitHub. Проект можно открыть из VS Code командой `code .`.

Схемы C4 **Context**, **Container** и **Component** представлены в [редактируемом файле diagrams.net](docs/architecture.drawio) и [экспорте PNG](docs/architecture.png).

## Проверка

[Маршруты и команды curl](api.md). Сценарий проверки создаёт профиль и привычку, дважды отправляет одну отметку, проверяет ответ, пересоздаёт контейнеры с тем же томом и читает отметку повторно.

```powershell
./docs/check-api.ps1 -Recreate
```

Для установки Docker в WSL используйте `./docs/check-api.ps1 -Recreate -WslDistro HabitTrackerDocker`. Скрипт использует локальный адрес сайта и выводит ответы API и строки журнала Activity.

[Вывод Docker Compose и curl](docs/verification.md) и [скриншот сайта](docs/site.png).

## Этапы

| Тег | Практика |
| --- | --- |
| `lecture-1` | Git и GitHub, README, три рабочие ветки, план API, разрешение конфликта |
| `lecture-2-docker` | Первый Java API, двухэтапная сборка и запуск одного контейнера |
| `lecture-4-compose` | Docker Compose, PostgreSQL, сеть, секрет и том |
| `lecture-5-c4` | Проектирование итоговой системы на трёх уровнях C4 |
| `v1.0.0` | Веб-интерфейс, Gateway, три микросервиса и проверка итоговой системы |

Граф веток можно посмотреть в GitHub Network или командой `git log --oneline --graph --all`.

Ветки `lab/docker` и `lab/compose` содержат проверенные варианты ранних этапов. В их Dockerfile Maven скачивает зависимости во время сборки, используя кэш BuildKit. Этот вариант помог повторить практику после тайм-аута отдельной загрузки зависимостей.
