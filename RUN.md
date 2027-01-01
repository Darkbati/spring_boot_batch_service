# 실행 방법

## 프로파일 / DB

| 프로파일 | DB | 비고 |
|---|---|---|
| `local` (기본) | H2 (메모리, MySQL 모드) | Quartz 메모리 스토어, 외부 DB 불필요 |
| `dev` / `stg` / `prd` / `live` | MySQL | Quartz JDBC 스토어. `DB_HOST`/`DB_PORT`/`DB_NAME`/`DB_USERNAME`/`DB_PASSWORD` 환경변수로 지정 (기본: `host.docker.internal:3306/spring_batch`, `batch_user`/`batch123`) |

잡 소유 테이블(`*_BATCH_TEST_DATA`, `BATCH_STEP_BY_STEP_SOURCE`, `PARTITION_*`)은
`src/main/resources/db/schema.sql` + `data.sql`로 모든 프로파일에서 자동 생성/시드됩니다.
`BATCH_*` / `QRTZ_*` 테이블은 Batch/Quartz 스키마 초기화로 생성됩니다.

## Docker (WSL)

```bash
docker build -t spring-batch-local:latest .
docker rm -f spring-batch-local
docker run -d --name spring-batch-local -p 8080:8080 \
  -e SPRING_PROFILES_ACTIVE=local spring-batch-local:latest

# MySQL 프로파일 예시 (WSL 호스트 MySQL 사용)
docker run -d --name sbbs-dev -p 8081:8080 \
  -e SPRING_PROFILES_ACTIVE=dev -e DB_HOST=host.docker.internal \
  --add-host host.docker.internal:host-gateway spring-batch-local:latest
```

`docker-compose.yml`의 `app` 서비스도 local(H2) 기본값으로 동일합니다.
MySQL 컨테이너를 함께 띄우고 싶으면 `docker compose --profile mysql up -d mysql` 후
`SPRING_PROFILES_ACTIVE=dev DB_HOST=mysql` 으로 실행하세요.

## API 스모크 테스트

```bash
bash api-smoke-test.sh   # BASE=http://localhost:8080 기본
```

잡 5종: `Single_Job`, `SimpleChunk_Job`, `StepByStep_Job`, `Parralel_Job`, `PartitionJob`
(실행: `POST /execution/sync|async`, 본문 `{"name":"<잡이름>","parameter":{}}`)

## 테스트

```bash
gradle test   # H2(local) 기반, 잡 5종 + 컨텍스트 테스트
```
