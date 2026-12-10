# RandomNicknames 1.1.0

Paper plugin for Minecraft 1.21.11.

## Features
- `/nickall` assigns unique randomized names to all online players who are not safelisted.
- `/unnickall` restores original profile names, tab names, and display names.
- `/safenick <player>` protects an online or previously seen player from nicking.
- `/unsafenick <player>` removes that protection; if nicking is active and the player is online, they are nicked immediately.
- Players joining while nicking is active are automatically nicked unless safelisted.
- Nicknames and the safe list persist across restarts.
- The disguised name is applied to the Paper player profile, so clients render it above the player's head, as well as in the tab list and plugin chat formatting.

## Requirements
- Paper 1.21.11
- Java 21 or newer

No ProtocolLib or other third-party plugin is required; this version uses Paper's `Player#setPlayerProfile` API.

## Build
Run from this project directory:

```bash
mvn clean package
```

The JAR will be in `target/randomnicknames-1.1.0.jar`.

## Install
1. Build the JAR.
2. Put it in the server's `plugins` folder.
3. Restart the server.
4. Use the commands as an operator (or grant `randomnicknames.admin`).

## Notes
The account UUID and login identity do not change. Only the player profile name sent to clients is changed. The profile name is limited to Minecraft's 16-character username format. Some other plugins may independently display real usernames, and plugins that rewrite player profiles may conflict.
