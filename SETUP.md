# TaskSentinel — Setup Guide (Android, no PC)

This gets a Java program running on your VPS that checks RemoteTaskPesa
every 90 seconds and pings your Telegram the moment a new task shows up.
Everything below assumes you're doing this entirely from an Android
phone — no laptop/desktop needed.

---

## 0. Two apps you'll need

- **Packet Capture** (Play Store) — lets you see the network requests
  your browser makes, standing in for "DevTools Network tab." No root
  needed; it works via a local VPN on the phone.
- **Termux** (Play Store, or F-Droid for the newer version) — a
  terminal app that lets you `ssh` into your VPS, `scp` files, compile,
  and run `systemctl`, all from your phone.

Install both now.

## 1. Find the login request (fills in `login()`)

1. Open **Packet Capture** → tap start → allow the VPN profile it
   requests (this only lets the app see your own traffic locally, it
   doesn't send data anywhere external).
2. Open Chrome, go to `yoursite.com/sign-in`, log in normally.
3. Switch back to Packet Capture → stop the capture → browse the list
   of requests for one to `yoursite.com` around when you tapped
   "Sign in" — likely named `login`, `auth`, or `sign-in`.
4. Tap it to view details and note:
   - **URL** (e.g. `https://yoursite.com/api/auth/login`)
   - **Method** (should be `POST`)
   - **Body** — field names sent (e.g. `email`, `password`)
5. Fill those into `login()` in `TaskSentinel.java`. You can edit the file
   directly on the VPS later via `nano TaskSentinel.java` in Termux (Step 5).

## 2. Find the tasks endpoint (fills in `getCurrentTasks()`)

1. Start a new Packet Capture session, browse to your dashboard/tasks
   page after logging in, then stop the capture.
2. Find the request returning the task list — a `GET` request with a
   JSON response, named something like `tasks`, `available`, or
   `dashboard`.
3. Note the **URL** and the JSON field names in the response.
4. Fill those into `getCurrentTasks()` in `TaskSentinel.java`.

*(If Packet Capture struggles to decrypt some HTTPS requests, HTTP
Toolkit's Android app is a more reliable alternative — same idea,
guided setup on first launch.)*

## 3. Create a Telegram bot

1. In Telegram, message **@BotFather** → `/newbot` → follow prompts →
   you get a **bot token** (e.g. `123456789:AAExxxxxxxxxxxxxxxxxxxxxxx`).
2. Start a chat with your new bot.
3. Get your **chat ID**: message the bot anything, then visit
   `https://api.telegram.org/bot<YOUR_TOKEN>/getUpdates` in a browser —
   your chat ID is under `message.chat.id`.
4. You'll set these as environment variables in Step 6.

## 4. Connect to your VPS from Termux

Open Termux and install an SSH client (it's built in via `openssh`):

```bash
pkg update && pkg install openssh -y
ssh youruser@your-vps-ip
```

(Enter your VPS password, or set up key-based login if your VPS
provider gave you a key file — either works.)

## 5. Get Java and the JSON library on your VPS

Once connected via SSH (you're now typing commands *on the VPS*, not
on your phone directly):

```bash
sudo apt update
sudo apt install -y default-jdk   # installs javac + java (JDK 17+ on modern Ubuntu)
java -version                     # confirm it's installed

mkdir -p ~/tasksentinel/lib
cd ~/tasksentinel/lib
curl -L -o json-20240303.jar https://repo1.maven.org/maven2/org/json/json/20240303/json-20240303.jar
```

## 6. Get the code onto the VPS and compile

Easiest path from a phone: skip transferring files from your computer
(you don't have one) and instead create `TaskSentinel.java` directly on the
VPS using `nano`:

```bash
cd ~/tasksentinel
nano TaskSentinel.java
```

Paste in the full contents of `TaskSentinel.java` (long-press → paste, or if
Termux's clipboard paste is finicky, share the file to Termux via
Android's share sheet, or use `termux-clipboard-set`/`get`). Save with
`Ctrl+O`, Enter, then `Ctrl+X` to exit. Then fill in the two TODO
methods with what you found in Steps 1–2:

```bash
nano TaskSentinel.java   # fill in login() and getCurrentTasks()
```

Compile:

```bash
javac -cp lib/json-20240303.jar TaskSentinel.java
```

This produces `TaskSentinel.class`. Test it manually first:

```bash
SITE_EMAIL="you@example.com" \
SITE_PASSWORD="yourpassword" \
TELEGRAM_BOT_TOKEN="123456:your-bot-token" \
TELEGRAM_CHAT_ID="your-chat-id" \
java -cp .:lib/json-20240303.jar TaskSentinel
```

(You should see `[*] Logging in...` then `[*] Logged in. Starting watch
loop.` — Ctrl+C to stop once you've confirmed it works.)

## 7. Run it forever with systemd

```bash
sudo tee /etc/systemd/system/tasksentinel.service << 'EOF'
[Unit]
Description=RemoteTaskPesa Watcher
After=network.target

[Service]
Type=simple
WorkingDirectory=/home/youruser/tasksentinel
Environment="SITE_EMAIL=you@example.com"
Environment="SITE_PASSWORD=yourpassword"
Environment="TELEGRAM_BOT_TOKEN=123456:your-bot-token"
Environment="TELEGRAM_CHAT_ID=your-chat-id"
ExecStart=/usr/bin/java -cp /home/youruser/tasksentinel:/home/youruser/tasksentinel/lib/json-20240303.jar TaskSentinel
Restart=always
RestartSec=15

[Install]
WantedBy=multi-user.target
EOF

sudo systemctl daemon-reload
sudo systemctl enable --now tasksentinel
sudo systemctl status tasksentinel   # check it's running
journalctl -u tasksentinel -f        # live logs
```

That's it — keeps running across reboots, restarts automatically if it
crashes.

## Notes

- **Interval**: 90 seconds is a reasonable default. Hammering the site
  faster risks looking like abuse and could get your account flagged.
- **Session expiry**: the program auto-retries login after 3
  consecutive failed checks (likely a sign your session expired).
- **Security**: putting your password directly in the systemd unit
  file is convenient but readable by root. For tighter security, use
  `systemd-creds` or a separate `EnvironmentFile=` with `chmod 600`
  instead — happy to set that up if you want.
