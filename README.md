# TaskSentinel

A small Java program that logs into a website, polls a page/API on an
interval, and sends a Telegram notification the moment new content
appears (e.g. a new listing, task, slot, or post) that wasn't there on
the last check.

Built as a generic "watch → diff → notify" template — the two
site-specific pieces (how login works, where the content list lives)
are left as clearly marked TODOs so it can be pointed at any site with
a login-gated, frequently-updated page.

## How it works

1. Logs in once via HTTP request (session cookie handled automatically).
2. On a loop, fetches the current list of items and compares it
   against the last known set.
3. If new items appear, sends a Telegram message.
4. Persists "seen" items to disk so restarts don't cause duplicate
   notifications.
5. Auto-retries login if it detects repeated failures (likely session
   expiry).

## Setup

See [`SETUP.md`](./SETUP.md) for full instructions, including:

- Finding the site's login and content endpoints (via browser DevTools
  or a mobile HTTP-capture app like Packet Capture on Android)
- Setting up a Telegram bot for notifications
- Deploying to a VPS with systemd so it runs continuously

## Configuration

Set these as environment variables (never hardcode credentials or
commit them):

| Variable              | Description                          |
|-----------------------|---------------------------------------|
| `SITE_EMAIL`          | Login email/username                  |
| `SITE_PASSWORD`       | Login password                        |
| `TELEGRAM_BOT_TOKEN`  | Telegram bot token from @BotFather    |
| `TELEGRAM_CHAT_ID`    | Your Telegram chat ID                 |

## Requirements

- Java 11+ (uses built-in `java.net.http.HttpClient`)
- [`org.json`](https://mvnrepository.com/artifact/org.json/json) for
  JSON parsing (single jar, no other dependencies)

## Notes

- **Be a good citizen of whatever site you point this at.** Keep the
  polling interval reasonable (60s+) — hammering a site's API can get
  your account flagged, rate-limited, or banned, and in some cases may
  violate its Terms of Service. This tool automates *checking*, not
  bypassing any access control.
- This is a template, not a finished tool — `login()` and the
  content-fetching method are intentionally left for you to fill in
  per-site.

## License

MIT — do what you like with it, no warranty.
