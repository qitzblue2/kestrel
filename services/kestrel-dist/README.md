# Kestrel downloads Worker

A small Cloudflare Worker that serves what players' launchers download from the
`qitzblue2/KestrelLauncher` repository, so that repository can be private. It runs on
Cloudflare's free plan at `https://kestrel-dist.bluebloks2.workers.dev`.

| Address | What it serves |
| --- | --- |
| `/`, `/store` | The Kestrel website (the files in `site/`) |
| `/content.json` | The published content, with picture links pointing at `/files/…` |
| `/files/images/<name>` | Pictures uploaded by the admin app (nothing else in the repository) |
| `/latest.json` | The launcher update file, with the installer link pointing at `/download/…` |
| `/download/<tag>/<file>` | A release file (redirects to a short-lived GitHub download link) |
| `/download/latest` | The newest launcher installer, for new players |

`content.json` and `latest.json` are kept for 60 seconds and pictures for an hour. If GitHub is
down, the last good copy (up to a week old) is served instead.

## Set it up

You need a free Cloudflare account and Node.js. In this folder:

1. Sign in: `npx wrangler login`
2. Publish it: `npx wrangler deploy`
3. Give it read access to the repository, so it keeps working when `KestrelLauncher` is private.
   Make a GitHub fine-grained token for `qitzblue2/KestrelLauncher` only, with
   **Contents: Read** and nothing else, then run `npx wrangler secret put GITHUB_TOKEN` and paste it.

Without the token it reads the public GitHub addresses, which only works while the repository is
public. The token expires on the date you choose on GitHub; make a new one and run step 3 again
before then, or launchers stop getting content and updates.

## The website

`site/` is the website: `index.html` (home), `store.html` (the store, still "coming soon"),
`privacy.html`, `style.css`, `main.js` and the pictures in `img/`.

### Reviews

The home page shows a "What players say" section, filled from `site/reviews.json`. It ships as an
empty list `[]`, so the section stays hidden until you add real reviews. Add only genuine reviews
from people who actually use Kestrel, with their permission. Each entry looks like
`reviews.example.json`:

```json
[
  { "name": "Their name", "role": "optional label", "rating": 5, "text": "What they said." }
]
```

After editing `reviews.json`, publish the site with `npx wrangler deploy`.

Its download buttons go to `/download/latest` and it reads the version number from `/latest.json`,
so it always shows the newest release without any changes. After you edit it, publish it with
`npx wrangler deploy`.

## Test

`npm test`
