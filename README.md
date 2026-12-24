# AutoFarmer

A Paper and Spigot plugin that adds the Auto Harvester, a block that harvests and replants the crops around it.

Requires Minecraft 26.4.1 and Java 25 or newer.

## Install

1. Download `autofarmer-<version>.jar` from the Releases page.
2. Put it in your server's `plugins` folder and restart the server.

## Use

Craft the harvester, or run `/autofarmer give [player]`:

| | | |
|---|---|---|
| Gold Block | Diamond | Gold Block |
| Diamond | Lodestone | Diamond |
| Gold Block | Diamond | Gold Block |

Place it among your crops. By default it harvests everything within 4 blocks once a minute.

- **Output:** put chests or barrels against its sides. Without one, items drop on the ground.
- **Seeds:** each crop is replanted with a seed from its own harvest. If it dropped none, the seed comes from a chest or barrel on top of the harvester, and the crop is left standing if that has none. With nothing on top, that replant is free.
- **Status:** right-click it without holding a block.

Supported crops: wheat, carrots, potatoes, beetroots, nether wart, cocoa, sweet berries, sugar cane, bamboo, cactus, kelp, pumpkins and melons.

## Configure

Edit `plugins/AutoFarmer/autofarmer.yml`, then run `/autofarmer reload`. You can change the interval, radius, player limit, crops and messages.

| Permission | Default | Allows |
|---|---|---|
| `autofarmer.use` | everyone | Placing and breaking harvesters |
| `autofarmer.admin` | operators | The `/autofarmer` commands |
| `autofarmer.limit.bypass` | operators | Ignoring the player limit |

## Custom texture

The harvester looks like a normal lodestone unless you turn on its texture:

1. Set `resource-pack` in `server.properties` to a direct link to `autofarmer-resourcepack-<version>.zip` from the Releases page.
2. Set `custom-texture: true` in `autofarmer.yml`.
3. Restart the server.

Players who decline the pack see the purple and black missing texture.

## Build

Run `gradle build` with JDK 25. The jar and the resource pack are written to `build/libs`.
