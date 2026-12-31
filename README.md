# spring_boot_batch_service

Spring Boot 4.2.1 + Spring Batch 6.1.1 + Quartz 예제 서비스.
잡 실행은 REST(`/execution`)와 Quartz 스케줄러로 가능하며, 잡은 `@ServiceBatchJob` AOP로 `JobRegistry`에 자동 등록됩니다.

## 배치 잡

| 잡 | 모델 | 설명 |
|---|---|---|
| `SimpleChunk_Job` | 청크 10 + 검증 Tasklet | `JdbcPagingItemReader` → `ItemProcessor` → `JdbcBatchItemWriter` |
| `Single_Job` | 청크 10 | 동일 패턴의 단일 스텝 |
| `Parallel_Job` | `Flow.split` 병렬 | 3개 Flow (flow1은 step1→step4 순차) |
| `PartitionJob` | Partitioner gridSize 3 | `id` 구간 분할, Worker 청크 5 |
| `StepByStep_Job` | Tasklet 순차 | extract → transform → load |

청크 스텝은 `faultTolerant` (retry 3회 / skip 10건, `DataAccessException` 대상)를 적용합니다.

## 실행

```bash
export DB_PASSWORD=<password>   # 필수, DB_HOST/DB_PORT/DB_NAME/DB_USERNAME 으로 접속 정보 변경 가능
./gradlew bootRun --args='--spring.profiles.active=local'
```

## 테스트

외부 DB 없이 H2 인메모리(MySQL 모드)로 실행됩니다.

```bash
./gradlew test
```

## Docker

```bash
docker build -t spring-batch-runtime .
docker run -e DB_PASSWORD=<password> -p 8080:8080 spring-batch-runtime
```

## Kubernetes

```bash
kubectl create secret generic spring-batch-secret --from-literal=DB_PASSWORD=<password>
kubectl apply -f k8s/spring-batch.yaml
```
