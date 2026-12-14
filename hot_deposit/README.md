# Hot Deposit

Fabric client mod for Minecraft 26.4 that empties your inventory into the containers
around you with one keypress.

Press the hot deposit key (N by default) and the mod walks every marked container
within reach, opens it, shift-clicks in every item the container already holds, and
closes it again. The container screens never appear on screen, so the whole run looks
like your inventory draining.

Client-side only. Nothing is installed on the server.

## Features

- Fully client-side: nothing is installed on the server, and it works on any server that
  lets you open a container. No server mod, no plugin, no datapack.
- Deposits into chests and other containers with a single keypress.
- The hotkey is rebindable, like any vanilla keybind.
- Per-container opt-in: a checkbox on the container's screen marks it for deposits.
  Unmarked containers are left alone.
- Works with chests (including double and trapped), barrels, shulker boxes, ender
  chests, storage minecarts and chest boats, and with mules, donkeys and llamas.
- Only moves items the target container already contains, so your tools and food stay
  put and nothing lands in the wrong box.
- Empties the hotbar too, not just the main inventory.
- A double chest counts as one container, so the second half is not visited again.
  An ender chest is only deposited into once per run, however many are in reach.
- Respects your reach: containers are only considered within your block interaction
  range, and blocked chests (something sitting on the lid) are skipped.
- Marks are remembered per world or server, in `config/hot-deposit/`.
- Press the key again mid-run to cancel.
- A hotbar message reports each stack as it moves.

## Behaviour

Each stack is shift-clicked on its own client tick, because the server advances the
container's state id after every accepted click. A container therefore fills at roughly
one stack per 50 ms, and a nearly full container ends the run early for that container
rather than retrying.

## Not yet implemented

- An option to leave the hotbar alone. Deposits currently empty the hotbar along with
  the main inventory; a toggle would let them skip those slots. Slots carry their
  inventory position, and `Inventory.isHotbarSlot(int)` identifies the hotbar, so the
  filter fits in the existing slot loop.
- Silence the container opening and closing while a deposit runs. Each container
  currently plays its open and close sound and animates its lid, which gets loud when
  a deposit covers a wall of chests. The client-side sound and lid animation both come
  from `ChestBlockEntity.triggerEvent(int, int)` reached through
  `Level.blockEvent(BlockPos, Block, int, int)`, so the container being deposited can
  drop that event while hand-opened containers keep behaving normally.

## Requirements

- Minecraft 26.4, Fabric Loader 0.20.1, Fabric API 0.169.4+26.4
- Java 25

## Build and run

```bash
cd hot_deposit
export JAVA_HOME=/path/to/jdk-25   # Loom 1.20 refuses to configure on a Java 21 JVM
./gradlew build          # jar in build/libs/
./gradlew runClient      # dev client; loads ../dev_auth so you can log in and test online
```

## Publishing to Modrinth

The [Minotaur](https://github.com/modrinth/minotaur) plugin uploads the built jar as a new
version on [the Modrinth project](https://modrinth.com/mod/hot_deposit).

1. Bump `modrinth_version` in `gradle.properties`. It follows the existing
   `<minecraft-version>-<release-number>` scheme, for example `26.4-1`.
2. Upload with a personal access token that has the `CREATE_VERSION` scope
   (https://modrinth.com/settings/account):

```bash
export MODRINTH_TOKEN=mrp_...
./gradlew modrinth -Pchangelog="What changed in this release"
```

The token is read from `MODRINTH_TOKEN` only, so it never lives in the repo. A version
number that already exists on the project fails the upload, which makes a repeated run safe.
Preview the upload without sending it by adding `debugMode = true` to the `modrinth` block.
