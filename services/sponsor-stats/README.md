# Kestrel sponsor statistics

A tiny Cloudflare Worker that counts how often each sponsor is **shown**, **clicked** and **joined**
in Kestrel Launcher and on Kestrel Menu's in-game start screen. The admin app's
*Sponsor statistics* page reads the counts. It runs on Cloudflare's free plan.

## What is sent and stored

- Launchers send only `{ sponsor id, event (view/click/join), place (home/sets/servers/start) }`.
  No account, player name, install id or computer id.
- The Worker stores **daily totals** per sponsor, event and place. Nothing in them tells players apart.
- To stop one person inflating the numbers, it keeps a one-way daily key (a SHA-256 of address,
  browser, day and a secret salt). Addresses are never stored, the key changes every day, and keys
  older than two days are deleted each night. A player adds at most 1 view, 5 clicks and 3 joins
  per sponsor, place and day.
- Only sponsors published in `content.json` are counted.
- Players can switch counting off in the launcher: *Settings → Launcher → Help sponsors with
  anonymous counts*. The in-game menu follows the same setting.

## Set it up (about 5 minutes)

You need a free Cloudflare account and Node.js. In this folder:

1. Sign in: `npx wrangler login`
2. Make the database: `npx wrangler d1 create kestrel-sponsor-stats`, then copy the
   `database_id` it prints into `wrangler.toml`.
3. Make the tables: `npx wrangler d1 execute kestrel-sponsor-stats --remote --file=schema.sql`
4. Set two secrets (long random text, for example from a password manager):
   - `npx wrangler secret put ADMIN_TOKEN` (you type this into the admin app; at least 16 characters)
   - `npx wrangler secret put SALT`
5. Publish it: `npx wrangler deploy`. It prints the address, like
   `https://kestrel-sponsor-stats.<you>.workers.dev`.
6. In the admin app, open **Sponsor statistics**, paste the address and the admin token, then
   **Publish**. Launchers start counting once they pick up the new content.

The admin app can only reach addresses ending in `.workers.dev`.

## API

- `POST /hit` with `{"sponsor":"forsaken-smp","event":"view","place":"home"}`: 204, or 400/404.
- `GET /stats?days=30` with `Authorization: Bearer <ADMIN_TOKEN>`: daily rows.

## Tests

`node --test test/*.test.js` runs the Worker against SQLite (no Cloudflare account needed).
