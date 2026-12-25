<img src="docs/logo.png" width="96" alt="A tidy chest">

# InventOrdyringMod

One click puts your inventory and chests in order, the way you like them.

It only runs on your own computer. Servers don't need it, and it moves items with the same clicks you would make by hand.

## Download

Get the file that matches your game and put it in your `mods` folder.

| Minecraft | Fabric | Forge |
|---|---|---|
| 26.3 | [Fabric 1.7.2](downloads/26.3/inventordyringmod-fabric-26.3-1.7.2.jar) | [Forge 1.7.2](downloads/26.3/inventordyringmod-forge-26.3-1.7.2.jar) |
| 26.4 | [Fabric 1.7.2](downloads/26.4/inventordyringmod-fabric-26.4-1.7.2.jar) | [Forge 1.7.2](downloads/26.4/inventordyringmod-forge-26.4-1.7.2.jar) |
| 26.4.1 | [Fabric 1.7.2](downloads/26.4.1/inventordyringmod-fabric-26.4.1-1.7.2.jar) | [Forge 1.7.2](downloads/26.4.1/inventordyringmod-forge-26.4.1-1.7.2.jar) |

Each link opens a page with a download button at the top right.

- **Fabric** also needs [Fabric API](https://modrinth.com/mod/fabric-api). [Mod Menu](https://modrinth.com/mod/modmenu) is optional.
- **Forge** needs nothing else.

## Your inventory

A small button in your inventory puts your chosen items in their slots, then sorts the rest around them.

- **Right-click the button** to choose what goes in each slot. Type to search for an item.
- **Tools and food pick the best you have.** A slot set to `pickaxe` takes your best pickaxe, and `pickaxe with fortune` prefers one with Fortune.
- **Copy this row from my inventory** fills in the settings from what you're carrying now.
- Leave a slot blank and it's sorted with everything else.

![The settings for the hotbar](docs/settings.png)

## Chests

Chests, barrels, ender chests and shulker boxes get a button too. **Scroll** over it to change the sorting method and **click** to sort.

In the settings, under **Chests**, choose which containers get the button and up to four methods for the menu, in the order you want them.

![The settings for chests](docs/chests.png)

### Sorting methods

"Groups" are gear, combat, food, utility, blocks, materials and everything else.

**Everyday**

| Method | What it does | Good for |
|---|---|---|
| Packed together | Sorts by group, with no gaps | Fitting in as much as possible |
| Each group on its own row | Starts every group on a new row | Mixed chests |
| Each type on its own row | Starts every kind of block or material on a new row, such as oak, then spruce | A chest of planks, logs or leaves |
| Each material on its own row | Keeps everything made of one material together, such as gold blocks, ingots and nuggets | Ores and minerals |
| Each item in its own column | Runs each item from top to bottom | Seeing at a glance what's running low |

**By look**

| Method | What it does | Good for |
|---|---|---|
| By color | Follows the rainbow from red to pink, then brown, white, gray and black | Wool, concrete, glass and dyes |
| Each color on its own row | The same, with a new row for each color | Big chests of colored blocks |
| Each color in its own column | The same, with a column for each color | A palette to build from |
| Light to dark | Goes from the brightest item to the darkest, whatever the color | Gradients |
| Tallest first | Full blocks before slabs, slabs before carpets. Items you can't place go last | Building blocks |

**By name or number**

| Method | What it does | Good for |
|---|---|---|
| Creative menu order | Follows the order of the creative menu | Finding things where you expect them |
| A to Z | Sorts by name | Looking something up |
| Most first | Starts with what you have the most of | Bulk storage |
| Fewest first | Starts with what you have the least of | Seeing what to restock |
| Rarest first | Starts with the rarest items, by the color of their name | Treasure |

When there aren't enough rows or columns for everything, the closest or smallest ones share. Nothing is ever left out.

| Each material on its own row | Each color in its own column |
|---|---|
| ![Quartz, coal, gold and emerald, each on a row](docs/materials.png) | ![Red, yellow, green and blue items, each in a column](docs/color-columns.png) |

## Your items are safe

Before anything moves, the mod works out every click and checks that the result would hold exactly the same items. If it wouldn't, it moves nothing and tells you.

## Build it yourself

The code here is the Fabric version for Minecraft 26.3. With Java 25, run `./gradlew build` (on Windows, `gradlew build`). The jar ends up in `build/libs`. `./gradlew runClientGameTest` tests it in the real game.

The mod's id and its files in `config` are still called `inventorderingmod`, its first name, so saved settings carry over.

## Credits

Designed and tested by [bjaydubya](https://github.com/bjaydubya). The code, logo and this page were made with Claude, an AI.
