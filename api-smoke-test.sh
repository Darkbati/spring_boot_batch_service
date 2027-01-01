#!/usr/bin/env bash
# Smoke test against a running instance (default http://localhost:8080).
set -u
BASE="${BASE:-http://localhost:8080}"
for j in Single_Job SimpleChunk_Job StepByStep_Job Parralel_Job PartitionJob; do
  echo "== SYNC $j"
  curl -s -m 60 -w ' HTTP:%{http_code}\n' -X POST "$BASE/execution/sync" \
    -H 'Content-Type: application/json' -d "{\"name\":\"$j\",\"parameter\":{}}" | head -c 400; echo
done
echo '== RERUN Single_Job (run.id uniqueness)'
curl -s -m 60 -w ' HTTP:%{http_code}\n' -X POST "$BASE/execution/sync" \
  -H 'Content-Type: application/json' -d '{"name":"Single_Job","parameter":{}}' | head -c 200; echo
echo '== ASYNC PartitionJob'
curl -s -m 10 -w ' HTTP:%{http_code}\n' -X POST "$BASE/execution/async" \
  -H 'Content-Type: application/json' -d '{"name":"PartitionJob","parameter":{}}'; sleep 3
echo '== JOB Single_Job (never-run guard now returns metadata)'
curl -s -m 10 -w ' HTTP:%{http_code}\n' "$BASE/job/name/Single_Job"; echo
echo '== SCHEDULER registry'
curl -s -m 10 -w ' HTTP:%{http_code}\n' -X POST "$BASE/scheduler/registry" \
  -H 'Content-Type: application/json' \
  -d '{"name":"Single_Job","description":"smoke","cronSchedule":"0 0 12 * * ? *","param":{}}'; echo
echo '== SCHEDULER duplicate (expect 409)'
curl -s -m 10 -w ' HTTP:%{http_code}\n' -X POST "$BASE/scheduler/registry" \
  -H 'Content-Type: application/json' \
  -d '{"name":"Single_Job","description":"smoke","cronSchedule":"0 0 12 * * ? *","param":{}}'; echo
echo '== SCHEDULER list'
curl -s -m 10 "$BASE/scheduler/list"; echo
echo '== SCHEDULER pause/resume'
curl -s -m 10 -w ' HTTP:%{http_code}\n' -X POST "$BASE/scheduler/name/Single_Job/group/JOB_GROUP/pause" | head -c 200; echo
curl -s -m 10 -w ' HTTP:%{http_code}\n' -X POST "$BASE/scheduler/name/Single_Job/group/JOB_GROUP/resume" | head -c 200; echo
echo '== SCHEDULER remove'
curl -s -m 10 -w ' HTTP:%{http_code}\n' -X DELETE "$BASE/scheduler/name/Single_Job/group/JOB_GROUP"; echo
echo '== SCHEDULER remove again (expect 404)'
curl -s -m 10 -w ' HTTP:%{http_code}\n' -X DELETE "$BASE/scheduler/name/Single_Job/group/JOB_GROUP"; echo
