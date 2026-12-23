Hats Mod Source Repo
====================

This is the Fabric version of Hats, for Minecraft 26.2. It needs [Fabric Loader](https://fabricmc.net/use/) and [Fabric API](https://modrinth.com/mod/fabric-api), and nothing else (iChunUtil is no longer required).

The mod works when it's only on the client too, but then nobody else sees the hats and there's nothing to unlock.


## Building the Mod

You need JDK 25. Run `./gradlew build`, the mod ends up in `build/libs/`.


## Configuration

The options are in `config/hats/server.json` and `config/hats/client.json`, which are created when the game first starts. Servers send their config to the players.


## Making a Hat

You will need to use Tabula, on a version of Minecraft that has it. Start with a copy of [HatTemplate.tbl](src/main/resources/HatTemplate.tbl), and build your hat around that.

When you are done, move the save file to `/mods/hats/`. You can restart the game or reload the hats in-game to load it up.

Hats also supports additional metadata (In Tabula: Edit Project -> Edit Metadata):

| Meta Tag                              | Description |
| --------------------------------- | ----------- |
| `hats-rarity`                     |  Forces a rarity onto the Hat. Allows `common`, `uncommon`, `rare`, `epic`, `legendary`.           |
| `hats-pool`                       |  Forces the Hat to use a specific Hat Pool. Use the same pool as other Hats to share a pool when randomly spawning.           |
| `hats-worth`                      |  Forces a Hat to have a specific HAT value.           |
| `hats-contributor-uuid`           |  Legacy code: UUID for past contributors to the Hats mod. If your UUID matches one of the Hats, you get one for free.           |
| `hats-contributor-mini-me`        |  Legacy code: Other than a tag, this is not used.           |
| `hats-accessory`                  |  Defines that this Hat is an accessory of another Hat file. Use file names (without extension).           |
| `hats-accessory-layer`            |  Conflict layers. Two accessories conflict if they have the same layer. Supports multiple layers.           |
| `hats-accessory-parent`           |  Defines that this Hat is an accessory of another accessory of a Hat. Use file nemes (without extension) as well.           |
| `hats-accessory-hide-parent-part` |  Hides a parent's (either the accessory or the base Hat) part. See Pig and SuperPig for example. Supports multiples.           |
| `hats-description`                |  Hat description to put in the Hat Tooltip.           |

Separate the Meta Tag and the value with a `:`. Example: `hats-rarity:uncommon`, or `hats-description:Just a simple Farmer's Hat`.


## Supporting Mod Mobs

Hats looks for the head in the model of every living entity, so most mobs from other mods work without any help. If the hat is in the wrong place, you can correct it in `config/hats/heads.json`. It's read when the game starts, and servers send theirs to the players:

```json
{
  "examplemod:two_headed_pig": {
    "heads": [
      { "part": "left_head", "scale": 1.0 },
      { "part": "neck/right_head", "offset": [ 0, -8, 0 ], "yaw": 90 }
    ]
  },
  "examplemod:statue": { "disabled": true },
  "examplemod:pig_king": { "boss": true }
}
```

| Option     | Description |
| ---------- | ----------- |
| `disabled` | This mob never gets a hat. |
| `boss`     | This mob counts as a boss when handing out hats. |
| `heads`    | Where the hats go. Leave this out to have the head found automatically. |
| `part`     | The model part the hat is on. Use `/` to go into the children of a part. |
| `offset`   | Position of the bottom of the hat from the pivot of the part, in pixels. Up is negative. Not used for babies. |
| `scale`    | Size of the hat. 1 fits a player's head. Not used for babies. |
| `pitch`, `yaw` | Rotates the hat, in degrees. |

Anything you leave out is worked out from the model. The mobs that the mod itself corrects are in [hats_heads.json](src/main/resources/hats_heads.json).
