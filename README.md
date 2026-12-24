# InventOrdyringMod

A client-side Fabric mod for Minecraft 26.3 that orders your inventory and chests. It uses ordinary inventory clicks, so
servers don't need it.

- **Inventory button:** puts your chosen items in fixed slots, then orders the rest. Right-click it for the settings.
- **Chest button:** scroll to pick a sorting method, click to order. Works on chests, barrels, ender chests and shulker boxes.
- Every click is worked out and checked first. If the result wouldn't match exactly, nothing is moved.

Needs [Fabric API](https://modrinth.com/mod/fabric-api). [Mod Menu](https://modrinth.com/mod/modmenu) is optional.

## Build

With Java 25: `./gradlew build` (on Windows, `gradlew build`). The jar ends up in `build/libs`.
`./gradlew runClientGameTest` tests it in the real game.

The mod's id and its files in `config` are still called `inventorderingmod`, its first name, so saved settings carry over.
