# Jupiter Dimension

Jupiter Dimension 1.2.3 runs on Minecraft Java Edition 1.21.1 with Java 21, Fabric Loader 0.16.14 or newer, and Fabric API 0.116.7+1.21.1 or newer for Minecraft 1.21.1. Install the mod and Fabric API on the client and on any dedicated server you join.

[Download the mod from GitHub Releases](https://github.com/jade-loom/jupiter-dimension/releases/latest).

## Travel to Jupiter

Craft a Jupiter Portal. Place it in the Overworld and right-click it to travel.

| Copper ingot | Redstone dust | Copper ingot |
|---|---|---|
| Redstone dust | Nether quartz | Redstone dust |
| Copper ingot | Redstone dust | Copper ingot |

Right-click Jupiter’s arrival portal to return. You can also use `/jupiter return` from anywhere on Jupiter without operator permissions. If your original landing area is blocked, the portal looks for a safe landing near the Overworld spawn.

## Flying Keys and the O Algo Blade

Flying Keys fill the air in flocks of six or seven. They fly alongside their leader and regroup when they drift apart. Breaking a block or hitting a Flying Key alerts any Flying Keys within 16 blocks of the block or the key you hit. They pursue the player who provoked them and lose track after 30 seconds without spotting that player.

Flying Keys are the sole source of Key Fragments. Each regular key has a 0.5% drop chance, and each flock leader has a 2.5% chance. A successful drop yields one fragment, regardless of Looting.

Surround a diamond sword with four Key Fragments in a cross shape to craft the O Algo Blade. Its successful strikes release gold particles. The lift lasts two seconds and has a five-second cooldown. Use Key Fragments in an anvil to repair the blade.

## Expedition sites

Look for a wide, dark oval with copper spires out in Jupiter's cloud bands. The lit staircase cut into the deck descends into the archive. Two expedition journals explain what happened there, and the vault holds a named survey lens and randomized valuables.

The observatory generates as you explore new chunks on Jupiter. With cheats enabled, run `/locate structure jupiter:black_spot` from Jupiter to look for one nearby.

Vale's Listening Post records how Flying Keys react to the sound of tools. Look for its copper masts and tuning chamber. Nera's Lantern Refuge has a lit rooftop beacon, a journal, and a spare Atlas in the cupboard. Both sites generate in new Jupiter chunks.

## Jupiter Atlas

Craft an Atlas by placing a spyglass in the center of the grid, with an amethyst shard above it, copper ingots on its left and right, and redstone dust below it. The item itself is a miniature 3D Jupiter with a 2048 × 1024 Cassini texture, directional lighting, and atmospheric rim glow. In first person, it spins and hovers above your hand. Right-click while holding it to open the interactive globe.

Drag the globe to turn it. Click its surface to land at the corresponding point on Jupiter, or click the black marker to visit the observatory. You can also use the waypoint buttons for any of the three expedition sites that the Atlas finds within its map. The globe covers the area up to 1,024 blocks from the arrival portal on each horizontal axis. Use `/jupiter return` to return to a safe spot near where you entered Jupiter.

Globe imagery courtesy NASA/JPL/Space Science Institute. [Cassini cylindrical map PIA07782](https://www.jpl.nasa.gov/images/pia07782-cassinis-best-maps-of-jupiter-cylindrical-map/)

## Development

- Build with `gradlew.bat build` on Windows or `./gradlew build` elsewhere. Use Java 21.
- Run the dedicated-server integration checks with `gradlew.bat runVerifyServer` or `./gradlew runVerifyServer`. The report is written to `run-verify/reports/game-tests.xml`.
- Edit `config/jupiter.properties` to change Flying Key health, damage, detection range, provocation range, or the local spawning cap. The default cap is 80. The upgrade raises older default caps of 12 and preserves other values. Changes take effect after restart.
- After editing the expedition sites or their journals, run `node tools/generate_structures.cjs` to rebuild their structure templates.
