#!/usr/bin/env bash
# Starts the frontend and backend together, for Git Bash on Windows (or any bash).
# Ctrl+C stops both and tears down the backend container; see SETUP.md for prerequisites.
set -uo pipefail

cleanup() {
    echo
    echo "Stopping..."
    kill "${FRONTEND_PID:-}" 2>/dev/null
    (cd backend && docker compose down) >/dev/null 2>&1
}
trap cleanup EXIT INT TERM

if [ ! -f backend/.env ]; then
    echo "Missing backend/.env - copy backend/.env.example and fill in your Supabase connection details first."
    exit 1
fi

(cd backend && docker compose up --build 2>&1 | sed -u 's/^/[backend]  /') &

(cd frontend && npm run dev 2>&1 | sed -u 's/^/[frontend] /') &
FRONTEND_PID=$!

wait
