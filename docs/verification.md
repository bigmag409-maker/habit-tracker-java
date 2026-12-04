# Проверка запуска и API

Ниже фрагменты вывода команд из проверок проекта в Docker Engine с Compose на Windows через WSL.

[Снимки окон во время проверки проекта](screenshots/README.md).

## Запуск одного контейнера и учебного Compose

Для команд `docker build`, `docker run`, `docker ps`, `docker logs` и `docker compose up --build` использован код веток `lab/docker` и `lab/compose`. В первом контейнере список привычек пуст, во втором POST и GET работают с PostgreSQL.

```text
Docker Engine 29.9.3
IMAGE                      ID             DISK USAGE   CONTENT SIZE   EXTRA
habit-api:lecture2-check   8d12adc6e44f        457MB          116MB
[]
CONTAINER ID   IMAGE                      COMMAND               CREATED        STATUS        PORTS                       NAMES
375fd364bd7c   habit-api:lecture2-check   "java -jar app.jar"   1 second ago   Up 1 second   127.0.0.1:18082->8080/tcp   habit-api-lecture2-check
HABITS API listening on 8080
GET /api/habits
NAME                            IMAGE                         COMMAND                  SERVICE   CREATED         STATUS                   PORTS
habit-lecture4-check-db-1       postgres:16                   "docker-entrypoint.s…"   db        6 seconds ago   Up 5 seconds (healthy)   5432/tcp
habit-lecture4-check-server-1   habit-lecture4-check-server   "java -jar app.jar"      server    6 seconds ago   Up Less than a second    127.0.0.1:18086->8080/tcp
{"service":"habits","status":"ok"}
{"id":"83416b4d-7ea5-4176-ba7e-026cc804503f","title":"Читать 20 минут"}
[{"id":"83416b4d-7ea5-4176-ba7e-026cc804503f","title":"Читать 20 минут"}]
```

## Итоговая сборка

После `docker compose up --build -d --wait` успешно собрались четыре Java-образа. PostgreSQL использует образ `postgres:16`.

```text
Image habit-tracker-profiles Built
Image habit-tracker-activity Built
Image habit-tracker-habits Built
Image habit-tracker-gateway Built
```

## Запросы curl и сохранение данных

Скрипт `docs/check-api.ps1 -Recreate` показал HTTP-ответы, события Activity и статус контейнеров до и после пересоздания. Повторный PUT дал одну отметку, DELETE её снял, а следующая отметка сохранилась после пересоздания.

```text
NAME                       IMAGE                    COMMAND                  SERVICE    CREATED          STATUS                        PORTS
habit-tracker-activity-1   habit-tracker-activity   "java -jar app.jar"      activity   24 seconds ago   Up 22 seconds (healthy)       8083/tcp
habit-tracker-db-1         postgres:16              "docker-entrypoint.s…"   db         2 days ago       Up About a minute (healthy)   5432/tcp
habit-tracker-gateway-1    habit-tracker-gateway    "java -jar app.jar"      gateway    23 seconds ago   Up 11 seconds (healthy)       127.0.0.1:8080->8080/tcp
habit-tracker-habits-1     habit-tracker-habits     "java -jar app.jar"      habits     24 seconds ago   Up 16 seconds (healthy)       8082/tcp
habit-tracker-profiles-1   habit-tracker-profiles   "java -jar app.jar"      profiles   24 seconds ago   Up 22 seconds (healthy)       8081/tcp
GET /health -> HTTP 200
{"status":"ok","service":"gateway"}
POST /api/profiles -> HTTP 201
{"id":"697b7ee6-23a6-408a-bd8b-b8a41021c511","name":"Проверка API"}
GET /api/profiles/697b7ee6-23a6-408a-bd8b-b8a41021c511 -> HTTP 200
{"id":"697b7ee6-23a6-408a-bd8b-b8a41021c511","name":"Проверка API"}
POST /api/habits -> HTTP 201
{"id":"71ade57d-af83-4342-b7c3-a924a7a7bb7b","title":"Читать 20 минут","color":"green","completedDates":[]}
PUT /api/habits/71ade57d-af83-4342-b7c3-a924a7a7bb7b/check-ins/2026-12-04 -> HTTP 200
{"completed":true,"habitId":"71ade57d-af83-4342-b7c3-a924a7a7bb7b","date":"2026-12-04"}
PUT /api/habits/71ade57d-af83-4342-b7c3-a924a7a7bb7b/check-ins/2026-12-04 -> HTTP 200
{"completed":true,"habitId":"71ade57d-af83-4342-b7c3-a924a7a7bb7b","date":"2026-12-04"}
GET /api/habits?week=2026-11-30 -> HTTP 200
[{"id":"71ade57d-af83-4342-b7c3-a924a7a7bb7b","title":"Читать 20 минут","color":"green","completedDates":["2026-12-04"]}]
DELETE /api/habits/71ade57d-af83-4342-b7c3-a924a7a7bb7b/check-ins/2026-12-04 -> HTTP 200
{"completed":false,"habitId":"71ade57d-af83-4342-b7c3-a924a7a7bb7b","date":"2026-12-04"}
GET /api/habits?week=2026-11-30 -> HTTP 200
[{"id":"71ade57d-af83-4342-b7c3-a924a7a7bb7b","title":"Читать 20 минут","color":"green","completedDates":[]}]
PUT /api/habits/71ade57d-af83-4342-b7c3-a924a7a7bb7b/check-ins/2026-12-04 -> HTTP 200
{"completed":true,"habitId":"71ade57d-af83-4342-b7c3-a924a7a7bb7b","date":"2026-12-04"}
activity-1  | event action=created habit=71ade57d-af83-4342-b7c3-a924a7a7bb7b
activity-1  | activity POST /api/events 202
activity-1  | event action=checked habit=71ade57d-af83-4342-b7c3-a924a7a7bb7b date=2026-12-04
activity-1  | activity POST /api/events 202
activity-1  | event action=unchecked habit=71ade57d-af83-4342-b7c3-a924a7a7bb7b date=2026-12-04
activity-1  | activity POST /api/events 202
activity-1  | event action=checked habit=71ade57d-af83-4342-b7c3-a924a7a7bb7b date=2026-12-04
activity-1  | activity POST /api/events 202
docker compose down (keep named volume)
docker compose up -d --wait
NAME                       IMAGE                    COMMAND                  SERVICE    CREATED          STATUS                    PORTS
habit-tracker-activity-1   habit-tracker-activity   "java -jar app.jar"      activity   21 seconds ago   Up 21 seconds (healthy)   8083/tcp
habit-tracker-db-1         postgres:16              "docker-entrypoint.s…"   db         21 seconds ago   Up 21 seconds (healthy)   5432/tcp
habit-tracker-gateway-1    habit-tracker-gateway    "java -jar app.jar"      gateway    21 seconds ago   Up 5 seconds (healthy)    127.0.0.1:8080->8080/tcp
habit-tracker-habits-1     habit-tracker-habits     "java -jar app.jar"      habits     21 seconds ago   Up 10 seconds (healthy)   8082/tcp
habit-tracker-profiles-1   habit-tracker-profiles   "java -jar app.jar"      profiles   21 seconds ago   Up 15 seconds (healthy)   8081/tcp
GET /api/habits?week=2026-11-30 -> HTTP 200
[{"id":"71ade57d-af83-4342-b7c3-a924a7a7bb7b","title":"Читать 20 минут","color":"green","completedDates":["2026-12-04"]}]
OK: habit and completed date persisted
```

## Веб-интерфейс

В Microsoft Edge проверены создание профиля и привычек, добавление и снятие отметок, переключение недели, повторная загрузка страницы и отображение при ширине 390 px.

[Скриншот сайта с демонстрационными данными](site.png).
