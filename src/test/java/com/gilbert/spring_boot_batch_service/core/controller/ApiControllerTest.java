package com.gilbert.spring_boot_batch_service.core.controller;

import com.gilbert.spring_boot_batch_service.batch.simple.SimpleChunkJobConfig;
import com.gilbert.spring_boot_batch_service.core.service.SchedulerService;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ApiControllerTest {

    @LocalServerPort
    int port;

    private final TestRestTemplate rest = new TestRestTemplate();

    @Autowired
    JdbcTemplate jdbcTemplate;

    private String base() { return "http://localhost:" + port; }

    private ResponseEntity<String> postJson(String path, String json) {
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.APPLICATION_JSON);
        return rest.exchange(base() + path, HttpMethod.POST, new HttpEntity<>(json, h), String.class);
    }

    @Test
    void jobListAndDetail() {
        ResponseEntity<String> list = rest.getForEntity(base() + "/job/list", String.class);
        Assertions.assertEquals(HttpStatus.OK, list.getStatusCode());
        Assertions.assertTrue(list.getBody().contains("SimpleChunk_Job"));

        ResponseEntity<String> detail = rest.getForEntity(base() + "/job/name/SimpleChunk_Job", String.class);
        Assertions.assertEquals(HttpStatus.OK, detail.getStatusCode());
        Assertions.assertTrue(detail.getBody().contains("SimpleChunk_Job"));

        Assertions.assertEquals(HttpStatus.NOT_FOUND,
                rest.getForEntity(base() + "/job/name/NO_SUCH_JOB", String.class).getStatusCode());
    }

    @Test
    void schedulerLifecycle() {
        String body = "{\"name\":\"ApiTest_Job\",\"description\":\"api test\","
                + "\"cronSchedule\":\"0 0 12 1 1 ? 2099\",\"param\":{}}";
        ResponseEntity<String> created = postJson("/scheduler/registry", body);
        Assertions.assertEquals(HttpStatus.OK, created.getStatusCode(), created.getBody());
        Assertions.assertTrue(created.getBody().contains("ApiTest_Job"));
        Assertions.assertTrue(created.getBody().contains(SchedulerService.JOB_GROUP));

        Assertions.assertEquals(HttpStatus.CONFLICT, postJson("/scheduler/registry", body).getStatusCode());

        String detailPath = "/scheduler/name/ApiTest_Job/group/" + SchedulerService.JOB_GROUP + "/detail";
        Assertions.assertEquals(HttpStatus.OK, rest.getForEntity(base() + detailPath, String.class).getStatusCode());

        Assertions.assertEquals(HttpStatus.OK, postJson(
                "/scheduler/name/ApiTest_Job/group/" + SchedulerService.JOB_GROUP + "/pause", "{}").getStatusCode());
        Assertions.assertEquals(HttpStatus.OK, postJson(
                "/scheduler/name/ApiTest_Job/group/" + SchedulerService.JOB_GROUP + "/resume", "{}").getStatusCode());

        ResponseEntity<String> list = rest.getForEntity(base() + "/scheduler/list", String.class);
        Assertions.assertEquals(HttpStatus.OK, list.getStatusCode());
        Assertions.assertTrue(list.getBody().contains("ApiTest_Job"));

        Assertions.assertEquals(HttpStatus.OK, rest.exchange(
                base() + "/scheduler/name/ApiTest_Job/group/" + SchedulerService.JOB_GROUP,
                HttpMethod.DELETE, null, String.class).getStatusCode());
        Assertions.assertEquals(HttpStatus.NOT_FOUND,
                rest.getForEntity(base() + detailPath, String.class).getStatusCode());
    }

    @Test
    void schedulerRegistryValidation() {
        Assertions.assertEquals(HttpStatus.BAD_REQUEST,
                postJson("/scheduler/registry", "{\"name\":\"X\"}").getStatusCode());
    }

    @Test
    void executeUnknownJobFails() {
        Assertions.assertEquals(HttpStatus.NOT_FOUND,
                postJson("/execution/SYNC", "{\"name\":\"NO_SUCH_JOB\",\"parameter\":{}}").getStatusCode());
    }

    @Test
    void executeSimpleChunkJobSyncAndQueryHistory() {
        seedSimpleChunkSource();
        ResponseEntity<String> run = postJson("/execution/SYNC",
                "{\"name\":\"SimpleChunk_Job\",\"parameter\":{}}");
        Assertions.assertEquals(HttpStatus.OK, run.getStatusCode(), run.getBody());
        Assertions.assertTrue(run.getBody().contains("\"status\":\"COMPLETED\""), run.getBody());

        String json = run.getBody();
        int idStart = json.indexOf("\"id\":") + 5;
        long executionId = Long.parseLong(json.substring(idStart, json.indexOf(",", idStart)));

        Integer written = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + SimpleChunkJobConfig.TEST_TABLE, Integer.class);
        Assertions.assertEquals(50, written);

        ResponseEntity<String> detail = rest.getForEntity(base() + "/execution/id/" + executionId, String.class);
        Assertions.assertEquals(HttpStatus.OK, detail.getStatusCode());
        Assertions.assertTrue(detail.getBody().contains("\"id\":" + executionId));

        Assertions.assertEquals(HttpStatus.OK,
                rest.getForEntity(base() + "/execution/name/SimpleChunk_Job", String.class
                ).getStatusCode());
    }

    private void seedSimpleChunkSource() {
        jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS " + SimpleChunkJobConfig.TEST_TABLE
                + " (id BIGINT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(50), processed INT)");
        jdbcTemplate.execute("DELETE FROM " + SimpleChunkJobConfig.TEST_TABLE);
        jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS " + SimpleChunkJobConfig.SOURCE_TABLE
                + " (id BIGINT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(50), processed INT)");
        jdbcTemplate.execute("DELETE FROM " + SimpleChunkJobConfig.SOURCE_TABLE);
        for (int i = 1; i <= 50; i++) {
            jdbcTemplate.update("INSERT INTO " + SimpleChunkJobConfig.SOURCE_TABLE
                    + " (name, processed) VALUES (?, 0)", "row-" + i);
        }
    }
}
