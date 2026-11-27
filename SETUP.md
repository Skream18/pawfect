# Setup

The fast path to running the whole app (frontend + real backend) with one command. For running either side on
its own, or more detail, see [README.md](README.md#run-it-on-your-computer).

## Install

| Tool | Why |
| --- | --- |
| [Docker Desktop](https://www.docker.com/products/docker-desktop/) | Runs the backend in a container, pinned to the exact JDK it needs — no local Java version mismatches. **Must be running**, not just installed. |
| [Node.js](https://nodejs.org) 20.19+ or 22.12+ | Runs the frontend dev server. |
| Git Bash (ships with [Git for Windows](https://git-scm.com/downloads/win)) | Runs `run.sh`. On macOS/Linux, your normal terminal works. |

You do **not** need a local JDK or Maven — Docker handles that.

## Configure

1. Get the Supabase database connection details (host, port, database, username, password) from whoever set up the project's Supabase project — don't create a second one.
2. Copy the example file and fill it in:

   ```bash
   cp backend/.env.example backend/.env
   ```

   Edit `backend/.env` with the real values. This file is gitignored — never commit it.

## Run

From the repository root, in Git Bash:

```bash
./run.sh
```

This starts both services in parallel — `[backend]` and `[frontend]` prefix each line so you can tell them apart. First run takes a few minutes (Docker builds the backend image and downloads Maven dependencies inside the container). The frontend is at **http://localhost:5173**, the backend API at **http://localhost:8080**.

Press **Ctrl+C** to stop both. This also tears down the backend container (`docker compose down`), so nothing is left running in the background.

## Deploying

To put the app online (Vercel + Render + Supabase) see [docs/DEPLOY.md](docs/DEPLOY.md).

## Troubleshooting

- **"Missing backend/.env"** — you skipped the Configure step above.
- **Docker errors on startup** — make sure Docker Desktop is actually running (not just installed), then try again.
- **Port already in use** — something else is on 5173 or 8080; stop it, or stop a previous run that didn't exit cleanly (`docker compose -f backend/docker-compose.yml down`).
