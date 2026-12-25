# Killer Sudoku

Single-player Killer Sudoku web game. The Spring Boot server owns the puzzle, validates every move and runs the
timers; a React client talks to it over WebSocket.

- **Backend:** Java 17, Spring Boot 3.2
- **Frontend:** React 18, TypeScript, Vite, Tailwind CSS

## Game modes

| Mode | Difficulty | Rules |
|---|---|---|
| `CLASSIC` | EASY / MEDIUM / HARD | 3 lives, no modifiers |
| `BOT_CHALLENGE` | EASY | Bot (-15 HP per timeout) + shared HP, wrong number -10 HP |
| `BOT_CHALLENGE` | MEDIUM | Bot (-25 HP per timeout) + shared HP, wrong number -15 HP |
| `BOT_CHALLENGE` | HARD | Bot (-30 HP per timeout), wrong number -20 HP, plus a Cage Reshape every 5 minutes |

- A wrong number turns the cell red, costs a life (Classic) or HP (Bot Challenge) and adds 5 s to your time.
- The bot sits on an empty cell with a countdown; solve its cell before it runs out or lose HP.
- `HARD` starts with no given numbers. In Bot Challenge Hard the cages regroup every 5 minutes.
- **Daily Seed:** everyone gets the same puzzle that day; wins are replay-validated before reaching the leaderboard.

## Accounts

Sign up / log in to track progress. One unfinished game is autosaved and can be continued from the dashboard.

All levels are currently open. Level locking (Medium after 3 Easy games, Hard after 5 Medium games) is temporarily
off; to restore it, set both `LOCK_ENABLED` in `LevelProgression.java` and `LEVEL_LOCK_ENABLED` in
`frontend/src/utils/progression.ts` to `true`.

## Run it

**Docker** (recommended):

```bash
docker compose up --build
```

Open http://localhost:3000. Change ports with `FRONTEND_PORT` / `BACKEND_PORT`. Stop with `docker compose down`.

**Local development** (JDK 17+, Maven 3.6.3+, Node 18+):

```bash
cd backend && mvn spring-boot:run              # terminal 1, :8080
cd frontend && npm install && npm run dev      # terminal 2, :5173
```

Open http://localhost:5173.

Tip: `RESHAPE_INTERVAL_MS=30000 docker compose up --build` makes cage reshapes happen every 30 s for testing.

## Tests

```bash
cd backend  && mvn test
cd frontend && npm test
cd frontend && npm run build
```
