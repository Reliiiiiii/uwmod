# Underworld: A Guy's Business (0.1.0, early build)

Minecraft 1.20.1, Fabric, Java 17 target.

## State
- `core/`: simulation in plain Java. Compiled with `--release 17`; 16 checks in `core/test/CoreTests.java` pass.
- `src/`: Fabric layer. **Never compiled or run.** Expect compile errors on first build.

## Build
    ./gradlew build        # needs internet; jar appears in build/libs
Put the jar and Fabric API in `mods`. Create a **Superflat, creative or cheats-on** world, then `/uw start`.
`/uw start` overwrites the area from x=-4,z=-4 to x=164,z=132. Use a fresh world.

## Test the core only
    cd core && javac --release 17 -d /tmp/uw $(find src test -name '*.java') && java -cp /tmp/uw CoreTests

## Commands
status, npcs, profile <id>, report, restock <pizza> <n>, price <pizza> <n>, toggle <pizza>, cook, clean,
upgrade, hire <id>, raise <id>, job, deliver. Right-click a resident to talk.
Pizzas: margherita, pepperoni, mushroom, veggie.

## Not done (against the 26-section spec)
| Area | Missing |
|---|---|
| World | World preset, city sizes, starting scenarios, detailed interiors |
| NPC movement | Walking indoors, doors, seating, stairs. Residents stop outside doors |
| NPC life | Scripted backgrounds, goals, branching dialogue, weather, sickness |
| Visuals | All custom animations, skins, sounds |
| UI | All 15 screens (commands stand in) |
| Business | Shop naming command, special offers, expansion, hiring schedules |
| Police | Visible patrols and investigations; only witness reports and inspections exist |
| Story | More than one contact and three missions |
| Performance | Simulation detail tiers and config file |

## Next steps, in order
1. Run `./gradlew build` and fix the Fabric compile errors.
2. In game: check city placement, resident movement, save and reload.
3. Indoor navigation points (counter, seats, beds).
4. Dashboard and dialogue screens.
