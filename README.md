<div align="center">

# <img src="docs/media/titan-logo.svg" width="54" height="54" align="absmiddle" alt=""> TitanQuarry

[![The mechanic raises his tankard beside the TitanQuarry drill at sunset](docs/media/mechanic-banner.png)](docs/media/mechanic-banner.svg)

**English** · [Русский](docs/ru.md) · [Español](docs/es.md) · [Հայերեն](docs/hy.md)

**Minecraft Java 1.20.1** &nbsp; / &nbsp; **Forge 47.4.32** &nbsp; / &nbsp; **0.15.0-rc.4**

Place one block. Watch the winches spread the rails, the roller clear the ground and the drill take its first cut.

[**Download the mod**](https://github.com/aleksandreev2/TitanQuarry/releases/download/v0.15.0-rc.4/TitanQuarry-1.20.1-0.15.0-rc.4.jar) &nbsp; · &nbsp; [Watch the demo](https://aleksandreev2.github.io/TitanQuarry/) &nbsp; · &nbsp; [All 17 recipes](docs/RECIPES.md) &nbsp; · &nbsp; [Player guide](docs/GUIDE.md)

<!-- Distribution links: replace each pending label with the project page once published. -->
<sub>Modrinth · CurseForge — not listed yet</sub>

[![TitanQuarry deploying on a stone terrace in Minecraft, clearing rock as the roller advances, then lowering the drill](docs/media/deploy.gif)](https://aleksandreev2.github.io/TitanQuarry/)

[Play the 12-second capture](https://aleksandreev2.github.io/TitanQuarry/media/deployment.mp4) · [Download MP4 from GitHub](https://raw.githubusercontent.com/aleksandreev2/TitanQuarry/main/docs/media/deployment.mp4) · [Still frame](demo/0.15.0-rc.3/deploy-open.png) · [Release notes](https://github.com/aleksandreev2/TitanQuarry/releases/tag/v0.15.0-rc.4)

</div>

## Your first quarry

Install [Forge for 1.20.1](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.20.1.html) and put the [TitanQuarry JAR](https://github.com/aleksandreev2/TitanQuarry/releases/download/v0.15.0-rc.4/TitanQuarry-1.20.1-0.15.0-rc.4.jar) in your profile’s `mods` folder. Remove older copies. Use the same build on the server and every client. This is a **release candidate**. Back up your world first.

| Mini Titan &nbsp; · &nbsp; 5 × 5 | What to bring |
| --- | --- |
| [<img src="docs/recipes/mini_quarry.png" width="395" alt="Iron ingot, piston, iron ingot. Copper ingot, iron pickaxe, copper ingot. Redstone dust, furnace, redstone dust.">](https://aleksandreev2.github.io/TitanQuarry/#recipes) | **Craft** with two iron ingots, two copper ingots, two redstone dust, a piston, an iron pickaxe and a furnace.<br><br>**Pack** two pieces of coal for the first layer and a chest to catch the drops. |

> [!IMPORTANT]
> Choose a clear site away from buildings. The frame clears terrain **as it unfolds**, before you press Start. It can remove player-placed stone, dirt and terracotta. **Retract** stops the roller.

1. **Place the core.** Face the shaft and place it on the ground at the near edge. For a tunnel, place it on the wall at the bottom center of the opening.
2. **Check the outline.** Right-click the core and select **Outline**. Turquoise marks the first layer. Gold marks the first block.
3. **Start drilling.** Put coal or a lava bucket in the gold slot. Place a chest against the core and press **Start**.

Press **L** for the mechanic’s tutorial, field guide, recipes and settings. The mod follows your Minecraft language.

## In the field

| [Down a shaft](demo/0.15.0-rc.3/deploy-open.png) | [Into a wall](demo/0.13.1/tunnel.png) |
| --- | --- |
| <img src="demo/0.15.0-rc.3/deploy-open.png" width="420" alt="A deployed gantry, winches and drill in a quarry"> | <img src="demo/0.13.1/tunnel.png" width="420" alt="A vertical gantry drilling a tunnel into a cliff"> |

The drill skips air and checks its target while moving. When it encounters a container, the panel shows where it stopped. Move the obstruction and the drill resumes. Bedrock ends the run.

| Quarry | Largest cut | Ticks per block | Blocks per coal | Storage slots | Module slots |
| :--- | ---: | ---: | ---: | ---: | ---: |
| [Mini Titan](docs/RECIPES.md#mini-titan) | 5 × 5 | 20 | 20 | 9 | 3 |
| [Titan Quarry](docs/RECIPES.md#titan-quarry) | 15 × 15 | 14 | 32 | 27 | 4 |
| [Super Titan](docs/RECIPES.md#super-titan) | 21 × 21 | 8 | 50 | 54 | 5 |
| [Colossus](docs/RECIPES.md#colossus) | 33 × 33 | 4 | 80 | 108 | 6 |
| Creative Titan | 128 × 128 | 2 | No fuel | 216 | 7 |

The Creative Titan requires cheats or operator permission. All four survival machines accept upgrades.

### Keep the drill running

| [Drainage pump](docs/RECIPES.md#drainage-pump) | [Titan Tablet](docs/RECIPES.md#titan-tablet) | [Mechanic’s Hammer](docs/RECIPES.md#mechanics-hammer) |
| --- | --- | --- |
| ![Pump crafting grid](docs/recipes/pump.png) | ![Tablet crafting grid](docs/recipes/tablet.png) | ![Hammer crafting grid](docs/recipes/hammer.png) |
| Drain flooded cuts and turn lava sources into fuel. | Link up to 16 quarries and receive breakdown alerts. | Train an adult villager and leave emeralds in the repair slot. |

[Browse the interactive workbench](https://aleksandreev2.github.io/TitanQuarry/#recipes) · [See every module](docs/GUIDE.md#modules) · [Troubleshooting](docs/GUIDE.md#troubleshooting)

## Development

[Build and test](docs/BUILDING.md) · [Report an issue](https://github.com/aleksandreev2/TitanQuarry/issues/new) · [Source](src/main/java/dev/titan)

## License

[The TitanQuarry Non-Commercial License](LICENSE) allows private play, free servers and unmodified releases in free non-commercial modpacks with credit, the project link and license. Selling the mod, charging for access or distributing paid bundles is prohibited. See [third-party notices](THIRD_PARTY_NOTICES.md).

**Unofficial Minecraft mod. Neither approved by nor affiliated with Mojang or Microsoft.**
