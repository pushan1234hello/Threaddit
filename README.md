# Multithreaded ChatApp — Desktop Client + Render WebSocket Server

A Java Swing desktop chat application for multiple laptops. The existing Swing screens and SQLite/JDBC data model are retained. The networking layer now uses WebSockets so desktop clients can connect securely to a public Render Web Service.

## Architecture

```text
Windows Laptop 1                         Windows Laptop 2
+-----------------------+                +-----------------------+
| Swing ChatApp         |                | Swing ChatApp         |
| Java HttpClient       |                | Java HttpClient       |
| WebSocket (wss://)    |                | WebSocket (wss://)    |
+-----------+-----------+                +-----------+-----------+
            |                                            |
            +-------------------+------------------------+
                                |
                     Render Web Service
                     +----------------------+
                     | Core Java             |
                     | Java-WebSocket       |
                     | ClientHandler threads |
                     | JDBC                  |
                     +----------+-----------+
                                |
                       Render Persistent Disk
                     +----------------------+
                     | /var/data/chat_app.db|
                     | SQLite                |
                     +----------------------+
```

- **Desktop UI:** Java Swing (existing screens retained).
- **Client transport:** Java's built-in `java.net.http.WebSocket` client.
- **Server transport:** Java-WebSocket library, listening on Render's `PORT` and accepting WebSocket upgrades at `/ws`.
- **Database:** SQLite + JDBC, accessed only by the server.
- **Message format:** JSON representation of the existing `Message` model.
- **Server runtime:** Java 21 in Docker; no Spring Boot.

> The old raw TCP `ServerSocket` / Java Object Stream protocol has been replaced. Render's public Web Service endpoint accepts HTTP/WebSocket traffic, not arbitrary public TCP socket traffic.

## Features retained

- User registration and login.
- Public group chat.
- Private messaging to online users.
- Online-user list and join/leave notifications.
- Recent public message history.
- SQLite persistence.
- Existing Swing client interface and server monitoring GUI (for local development).

## Requirements

### For development

- JDK 21 (includes `java`, `javac`, and `jpackage`).
- Apache Maven 3.9+.
- Internet access on the first Maven build so dependencies can be downloaded.

### For creating a Windows EXE installer

- Build on Windows with JDK 21.
- WiX Toolset 3.x (for example 3.11) installed and its `bin` directory on `PATH` (`candle.exe` and `light.exe` must be available).

## Build the desktop application

From the project folder in Windows Command Prompt:

```bat
build.bat
```

This creates the executable fat JAR:

```text
target\chatapp.jar
```

Run the desktop client:

```bat
run_client.bat
```

## Build the Windows EXE installer

On a Windows machine with JDK 21 and WiX Toolset 3.x installed:

```bat
build_windows_exe.bat
```

The installer is written to `dist\`. It bundles a Java runtime, so end users should not need to install Java separately.

The installer launches the Swing client. In the login and registration forms, users enter the hosted WebSocket URL in **Server Host / URL**. Example:

```text
wss://YOUR-RENDER-SERVICE.onrender.com/ws
```

The port field can remain `5000`; when a full `ws://` or `wss://` URL is supplied, the client uses the URL and ignores the separate port field. For local testing, use host `localhost` and port `5000`.

You can also prefill the host field by setting `CHAT_SERVER_URL` in the user's environment before launching the app. The app falls back to `localhost` when no hosted URL is configured.

## Run locally (server + multiple clients)

1. Build with `build.bat`.
2. Start the server on laptop 1:

   ```bat
   run_server.bat
   ```

3. Start `run_client.bat` on the same laptop and log in using `localhost` / `5000`.
4. On another laptop on the same LAN, allow the server's Java process through the host firewall and enter laptop 1's LAN IP address with port `5000`.
5. For a true multi-network test, deploy the server to Render and connect clients using its `wss://...onrender.com/ws` URL.

`ServerGUI` remains available for local monitoring and testing. The Render process uses the headless `ChatServer` entry point instead of opening a desktop window.

## Deploy the server to Render

The repository includes a `Dockerfile` and `render.yaml` Blueprint. The Blueprint is configured as a paid Starter Web Service with a 1 GB persistent disk, because SQLite data must survive restarts and redeploys.

1. Push this project folder to a GitHub repository.
2. In Render, choose **New → Blueprint** and connect that repository (or create a Docker Web Service using the included `Dockerfile`).
3. Confirm the service is a **paid Web Service** and that the persistent disk is mounted at:

   ```text
   /var/data
   ```

4. Confirm the environment variable is:

   ```text
   CHAT_DB_PATH=/var/data/chat_app.db
   ```

5. Render supplies `PORT`; the server binds to `0.0.0.0:$PORT` (default 10000 in the container).
6. Wait for the deploy to become Live. The public client endpoint is:

   ```text
   wss://YOUR-RENDER-SERVICE.onrender.com/ws
   ```

7. Install the EXE on each laptop. Enter that WebSocket URL in the login/register screen. Each laptop uses its own desktop app, while accounts and messages are stored centrally in the server's SQLite database.

### Important Render / SQLite notes

- Render's default filesystem is ephemeral. Do not deploy this SQLite setup without attaching a persistent disk at `/var/data`.
- Persistent disks are a paid feature. The included `render.yaml` uses the paid `starter` plan.
- A disk-backed service is single-instance and cannot be horizontally scaled. This setup is suitable for a small college/demo chat deployment, not a large production chat platform.
- Disk-backed redeploys can cause a short interruption. Clients may need to log in again after a server restart.
- Back up the SQLite database regularly. Persistent storage is not a substitute for application-level backups.

## Configuration

| Variable | Purpose | Default |
|---|---|---|
| `PORT` | Server listen port | `5000` locally; Render supplies its port |
| `CHAT_DB_PATH` | SQLite database file path | `chat_app.db` |
| `CHAT_SERVER_URL` | Optional default URL shown in desktop login forms | `localhost` |
| `CHAT_SERVER_HOST` | Optional fallback host | `localhost` |
| `CHAT_SERVER_PORT` | Optional fallback port | `5000` |

## Project layout

```text
src/com/chatapp/
  client/       Swing UI and WebSocket client
  db/           SQLite/JDBC persistence (server-side)
  model/        Message data model
  server/       WebSocket server, client handlers, local server GUI
  SimulationTest.java
pom.xml
Dockerfile
render.yaml
build.bat
build_windows_exe.bat
```

## Notes and limitations

- Only the server should access the SQLite database. Desktop clients send requests to the server; they do not open the server's database file directly.
- The current account password hash is the existing SHA-256 implementation from the original project. For a public production service, migrate to a salted password-hashing algorithm such as PBKDF2, bcrypt, or Argon2 before real-world use.
- WebSocket connections can be interrupted by network changes or service restarts. Users can reconnect by signing in again; automatic reconnect is not yet implemented.
- The Windows EXE installer must be generated on Windows. A Linux/macOS build cannot produce a native Windows installer.
