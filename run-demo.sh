#!/usr/bin/env bash
# Runs the whole app on a local in-memory database: no Supabase, no Docker.
# Needs JDK 25 and Node. Ctrl+C stops both. Settings: backend/demo/application.properties
set -uo pipefail

trap 'echo; echo "Stopping..."; kill 0' INT TERM

(cd backend && ./mvnw -q spring-boot:test-run "-Dspring-boot.run.arguments=--spring.config.additional-location=file:./demo/" 2>&1 | sed -u 's/^/[backend]  /') &
(cd frontend && npm run dev -- --port 5173 --strictPort 2>&1 | sed -u 's/^/[frontend] /') &

wait
