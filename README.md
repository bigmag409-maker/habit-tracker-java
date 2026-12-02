# Трекер привычек

Сайт для ежедневных отметок о привычках и просмотра прогресса.

Пользователь создаёт привычку, отмечает её выполнение и смотрит прогресс за неделю.

## Docker Compose

Создайте `db-password.txt` с паролем PostgreSQL. Git игнорирует этот файл.

```powershell
docker compose up --build -d
docker compose ps
curl.exe http://localhost:8080/api/habits
docker compose stop
```

Сервис хранит привычки в PostgreSQL. Данные остаются в томе `db_data` при остановке контейнеров.
