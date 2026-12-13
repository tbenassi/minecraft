# Dev Auth

Fabric client mod that signs a development client into a real Microsoft/Minecraft
account, so mods can be tested on multiplayer servers from `./gradlew runClient`
instead of only in singleplayer.

Client-only (`"environment": "client"`). Do not install it on a server.

## How it works

On client init the mod tries to reuse a saved Minecraft access token. Without one,
it runs the full Microsoft login chain:

```
browser + loopback HTTP server on :25585   -> OAuth2 authorization code
POST login.microsoftonline.com/consumers/oauth2/v2.0/token          -> MS access token
POST user.auth.xboxlive.com/user/authenticate                       -> Xbox Live token
POST xsts.auth.xboxlive.com/xsts/authorize                           -> XSTS token + user hash
POST api.minecraftservices.com/authentication/login_with_xbox       -> Minecraft token (saved)
GET  api.minecraftservices.com/minecraft/profile                    -> profile
```

The resulting session is applied by swapping private fields of `Minecraft`
through accessor mixins: `user`, `profileFuture`, `userApiService`,
`playerSocialManager`, `profileKeyPairManager`, `reportingContext`, plus the
splash manager's `user`. That swap happens in `SessionUtils.setSession`, and it
is the point of the mod: the client then reports the real account name and UUID
to the server.

## Requirements

- Minecraft 26.4, Fabric Loader 0.20.1, Fabric API 0.169.4+26.4
- Cloth Config 26.4.173 (bundled via jar-in-jar)
- Java 25, for the Gradle JVM as well as the client
- A Microsoft account that owns Minecraft
- TCP port 25585 free on all interfaces, for the OAuth callback

## Build and run

```bash
cd dev_auth
export JAVA_HOME=/path/to/jdk-25   # Loom 1.20 refuses to configure on a Java 21 JVM
./gradlew build          # jar in build/libs/
./gradlew runClient      # dev client with the mod loaded
```

## Configuration

`config/devauth.json` in the run directory:

```json
{
  "minecraftAccessToken": "..."
}
```

The token is written automatically after a successful login. Delete the file or
empty the field to force a fresh browser login.

There is no development-environment guard: the mod runs wherever it is installed,
so ship it to a dev client only.

## Caveats

- The saved token is a live bearer token in plaintext, and it is also printed to
  `latest.log` at INFO level on load. Do not share logs or the config file.
- No refresh-token flow: once the Minecraft token expires (roughly a day) the
  next launch repeats the whole browser login.
- The login runs during client init, so the game window is frozen until the
  browser step completes. If you close the browser without finishing, the client
  stays frozen.
- The OAuth callback port is hardcoded to 25585 in two places, so only one
  instance can log in at a time.
- The mixins target private `MinecraftClient` fields, so a Minecraft update can
  break login until the accessors are updated.
- The greeting toast has no lang file, so it renders the raw key
  `gui.devauth.toast.greeting`, and `assets/devauth/icon.png` does not exist.
