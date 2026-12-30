# TitanQuarry player guide

[Overview](../README.md) · [Crafting recipes](RECIPES.md) · [Quarry tiers](#quarry-tiers) · [Modules](#modules) · [Repairs](#repairs) · [Troubleshooting](#troubleshooting)

## Installation

Use **Minecraft Java Edition 1.20.1** with **Forge 47.4.32**. Close the game, remove any older TitanQuarry JAR from the profile's `mods` folder, then put `TitanQuarry-1.20.1-0.16.0-beta.2.jar` there. In multiplayer, install the same build on the server and every client.

The mod follows Minecraft's language setting. English, Russian, Spanish and Armenian are available. Other languages fall back to English.

## Your first shaft

> **Try an open site away from buildings.** The frame starts clearing its path as soon as you place the core, before you press **Start**. It can remove player-placed stone, dirt and terracotta. Retracting the frame stops clearing, but blocks already removed stay gone.

1. Craft a [Mini Titan](RECIPES.md#mini-titan). Bring two pieces of coal and a chest. One piece of coal cuts 20 blocks, so two cover the first 5 × 5 layer.
2. Face the planned shaft. Place the core on top of a block at the middle of the near edge. The drill will dig down beyond the core, leaving the block under the controls intact.
3. Right-click the core with an empty hand. Select **Outline** or press **Esc** to see the first layer for 45 seconds. Turquoise marks the boundary and gold marks the first block. The outline covers the cut only. Leave room outside it for the winches.
4. Place the chest against the core for automatic output. Open the panel again, put coal in the gold slot and press **Start**.
5. Stand clear of the traveling beam and the open shaft. Shift-click the output to collect as much as you can carry.

On your first visit, the mechanic offers **First Shift**. Skip it with **Esc** or replay it under **L → General → Play Tutorial**. Right-click the **Titan Field Guide** in the air to open it. If you lose the book, **L → Field Guide** opens the same pages. In **Recipes**, click an ingredient to highlight every matching square and see the total needed.

## Placement and clearance

| To dig | Place the core | What the drill does |
| --- | --- | --- |
| [Down](media/quarry.png) | On the ground, facing the site | Cuts a square shaft in front of you |
| [Into a wall](media/tunnel.png) | On a side face at the bottom center of the opening | Starts one block above the core and travels into the wall for up to 128 blocks |
| Up | On the underside of a block | Drills toward the upper build limit |

A **9 × 9** cut needs **13 × 13** blocks of space for the frame. Allow up to four blocks of clearance out from the mounting surface. The winches spread sideways, then a [toothed roller](../demo/0.15.0-rc.3/deploy-sweep.png) clears the path toward the far edge. Cleared material goes into storage. An empty site takes about eight seconds to deploy.

On a slope, each [support leg](../demo/0.13.1/legs.png) searches up to 24 blocks for solid footing. A leg stays folded if it finds none. The frame and moving parts have collision, but the gaps between them are open.

## Quarry tiers

| Core | Side lengths in blocks | Ticks per block | Blocks per coal | Output slots | Durability | Module slots |
| --- | --- | ---: | ---: | ---: | ---: | ---: |
| Mini Titan | 5 | 20 | 20 | 9 | 2,048 | 3 |
| Titan Quarry | 5, 9, 15 | 14 | 32 | 27 | 8,192 | 4 |
| Super Titan | 5, 9, 15, 21 | 8 | 50 | 54 | 32,768 | 5 |
| Colossus | 5, 9, 15, 21, 33 | 4 | 80 | 108 | 131,072 | 6 |
| Creative Titan | Any integer from 5 to 128 | 2 | Fuel-free | 216 | Unlimited | 7 |

These are base values for continuous drilling. At 20 ticks per second, a Colossus cuts five blocks per second. You can craft a Titan Quarry directly. A Super Titan requires a Titan Quarry, and a Colossus requires a Super Titan.

Choose **Size** before the first cut. Changing it redeploys the frame. On a Creative Titan, type a side length and press **Apply** or **Enter**. An even width extends one extra block to the left of the centerline. Check the outline before starting.

## Fuel and output

The [control panel](../demo/0.14.1/en_us-panel.png) shows fuel as the number of blocks left to mine. The blue bar tracks deployment, then progress through the current layer. Use the arrows above the output slots to turn pages.

- **Fuel.** Put furnace fuel in the gold slot. Right-click the core with a lava bucket to fill its 64-bucket tank. Survival players get the empty bucket back. Once the current fuel burns out, the quarry uses the tank before the next item in the slot.
- **Output.** A chest or barrel touching the core receives drops automatically. Hoppers can supply fuel or extract drops. The standard bit works like a diamond pickaxe. The quarry collects no experience.
- **Pause** stops the drill and pump. **Retract** folds the frame and preserves the contents and drilling position. Press **Start** to resume. Breaking the core drops its contents and resets drilling progress. Stored buckets of lava survive the move, but any partially burned fuel is lost.

## Modules

Press **Pause** and Shift-click a module in your inventory to install it. Shift-click its slot to remove it. Each module adds a visible part to the machine. You can fit one of each type, with a single drill bit and a single storage multiplier.

| [Craftable module](RECIPES.md#drilling-modules) | Effect |
| --- | --- |
| Turbine | Increases average drilling speed by 30%. |
| Fuel Saver | Uses 25% less fuel per block. |
| Reinforced Steel | Reduces wear by 40%. |
| Magnetic Separator | Merges compatible stacks and sorts ores and valuables first. |
| [Diamond Drill Bit](../demo/0.12.0/fortune.png) | Applies Fortune III. |
| [Precision Drill Bit](../demo/0.12.0/silk.png) | Applies Silk Touch. |
| Drainage Pump | Removes water and lava, storing lava sources as fuel. |
| [Side Drill](RECIPES.md#side-drill) | Bores a square tunnel from a downward shaft while the main drill keeps descending. |
| [Storage Module ×2, ×3 or ×5](RECIPES.md#storage-modules) | Multiplies the stack limit in each output slot. |

With a base stack size of 64, a ×5 module holds 320 items per slot. Click to take one normal stack, or Shift-click to take as much as fits. Empty any excess before removing the module.

### Side Drill

[Interactive recipe](https://aleksandreev2.github.io/TitanQuarry/?item=side_drill#recipes) · [Watch the drill at work](https://aleksandreev2.github.io/TitanQuarry/media/side-drill.mp4)

Pause a downward quarry, install the module and click **Off** above the quarry name. The button cycles through **Left**, **Forward**, **Right**, **Back** and **Off** as seen from the controls looking across the shaft. Press **Start**. Changing the direction starts a new tunnel.

The side drill needs two layers of rock above the entire opening and four blocks of clearance below it for the main carriage. A 5 × 5 quarry cuts a 5 × 5 tunnel up to 128 blocks long. The drill checks the roof before each slice and stops if the cover becomes too thin. It also stops at liquids, containers and protected blocks. Both drills share storage, fuel and wear.

### Water and lava

Install a [Drainage Pump](RECIPES.md#drainage-pump) and press **Start**. It drains up to eight fluid blocks per tick inside the excavation, prioritizes new spills and revisits earlier layers. A deep shaft can take time to clear. Seal any leaks from sources beyond the boundary.

Each lava source adds one bucket of fuel while the tank has room. An exposed source on the working layer can power the drill without coal. A full tank still allows drainage. Water and flowing lava provide no fuel.

[Water before pumping](../demo/0.15.0-rc.2/flood-water.png) · [After pumping](../demo/0.15.0-rc.2/flood-water-drained.png) · [Lava before pumping](../demo/0.15.0-rc.2/flood-lava.png) · [After pumping](../demo/0.15.0-rc.2/flood-lava-drained.png)

## Tablet

1. Hold a [Titan Tablet](RECIPES.md#titan-tablet) and right-click each core to link up to **16 quarries**.
2. Right-click in the air and select a quarry. You can start, pause, retract or deploy it. Fuel, storage, durability and progress update once a second.
3. Keep the tablet in your inventory to receive breakdown alerts with the name, dimension and coordinates.

Links and names travel with the tablet. Anyone holding it can control those quarries. **Unlink** removes an entry and leaves the machine in its current state. Remote control works across dimensions while the core is loaded. Visit the core to refuel, collect items, install modules or repair it.

## Repairs

With durability enabled, the standard quarry loses one point per block mined. At zero it stops and saves its position. Flashing red lights signal a breakdown.

**Repair it yourself.** Right-click the core with a [Mechanic's Hammer](RECIPES.md#mechanics-hammer) in your main hand. Each hit restores up to 25% of maximum durability. One hammer lasts 64 repairs in Survival. Press **Start** to resume.

**Train a mechanic.** Hold the hammer in your main hand and right-click an adult villager who is awake and free to talk. In Survival the villager keeps the hammer. They retain their profession and trades. Right-click with an empty hand to [talk to the mechanic](media/mechanic.png) and ask about the nearest loaded quarry within 24 blocks.

1. Put emeralds in the green **Repair** slot below the fuel slot. Emeralds in output storage stay there.
2. Give the mechanic a two-block-high path and solid footing beside the core at the same level. Keep them within 24 blocks.
3. When a deployed quarry breaks down, a free mechanic walks over. Four hammer strikes restore **25% durability for one emerald**. Payment happens on the last strike. A previously running quarry resumes automatically.

Remove all payment or retract the frame to cancel a repair.

While the mechanic is hammering, right-click them with a [mug of beer](RECIPES.md#beer). There's a **50% chance** they'll waive the fee and finish the remaining work twice as fast. Leave the emerald in place until the repair ends. Each mechanic accepts one mug per Minecraft day across all players, with one attempt per repair.

### Beer effects

Hold right-click in the air to drink. Your count resets at dawn and persists across logins. Gifts to the mechanic do not count.

| Mugs since dawn | Effect on the player |
| --- | --- |
| First | Saturation and Haste I for two minutes, followed by 15 seconds of Nausea. |
| Second | The buffs end. Vomiting costs up to six hunger points. Nausea lasts 30 seconds and Weakness II lasts 45 seconds. |
| Third or later | The same penalties, plus a six-second blackout. You can still take damage while unconscious. |

## Lights and sound

The four frame lamps switch on during deployment. Work lights reach light level 15 and appear after the first layer, then every three blocks. A moving light follows the carriage. Lights need empty air and stay on during pauses. Retracting or removing the core clears them. No shaders are required.

Use **L → General → Mod volume** to change your own sound level or click the speaker to mute it. Minecraft's **Blocks** volume also affects machinery. If **L** shares its binding with Advancements, use **Shift + L** for Advancements.

## World settings

The single-player owner and server operators with permission level 2 or higher can open **L → World Settings**.

- **Durability** is on by default. Disabling it suspends wear and preserves existing damage.
- **Get Titan** gives you a Creative Titan if you have a free inventory slot. This requires cheats in single-player or operator level 2 on a server. There is no crafting recipe.
- **Stacks** changes the base limit from 64 to any integer up to 214,748,364 for everyone in every dimension of this world. Only items that normally stack to 64 change. Tools and ender pearls keep their limits.

**Before uninstalling**, reset the world limit to 64, split oversized stacks and back up the world. Lowering the limit leaves existing stacks intact. Third-party containers may enforce their own limits.

## Troubleshooting

| Panel or tablet message | What to do |
| --- | --- |
| Frame blocked | Check the coordinates on the control panel. Move any containers in the way. The frame mines ore as it unfolds and waits if storage fills up. Bedrock and protected blocks stop it. |
| Drill blocked | Clear the obstruction. The drill waits without using fuel or durability, then resumes unless you paused or retracted it. |
| Finding rock | The head is crossing a gap. It skips air and, without a pump, liquids. If you move a target, the head adjusts its path. A new material gets a fresh cut. |
| Storage full | Empty the output or add a chest against the core. Even the Creative Titan needs storage. |
| Offline or Chunk unloaded | Move closer. The core must be ticking and the target chunk loaded. Neither the quarry nor the tablet forces chunks to load. Link a replaced core again. |
| Repair needed | Use a hammer or check the mechanic's route and payment. A sleeping or trading villager cannot answer a call. |
| Bedrock or Limit reached | Pick a new site. Bedrock stops all tiers, and horizontal tunnels end after 128 layers. |

If a server denied a block break and permissions have since changed, press **Pause → Start** to retry drilling, or **Retract → Deploy** to retry clearance. Quarries have no built-in owner lock. Check server protection rules before building near other players.
