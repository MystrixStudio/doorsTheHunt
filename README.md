# Doors The Hunt

Animated multiblock door system for **Fabric 1.21.1 / Java 21**.

## Core architecture

- One `door_master` BlockEntity per door.
- `7×7×1` invisible ghost-block volume (`local_x`, `local_y`, `facing`) with no extra BlockEntities.
- Ghost collision delegates to the master state.
- Server-authoritative `CLOSED → OPENING → OPEN → CLOSING` state machine.
- Collision releases at 60% of opening and re-enables at 40% of closing.
- Door IDs and groups persist in the server world via `PersistentState` (`doors_the_hunt.dat`).
- Commands load the door's chunk when an ID is operated remotely.
- GeckoLib renders and animates the supplied `puertilla` model on the client.
- Client mod is mandatory; the server disconnects clients that do not advertise the preview payload channel.
- Operator placement mode shows the 7×7 volume, center/master point, blocked cells and facing direction before placement.

## Main commands (OP level 2)

```text
/puerta create <id>                    # enter visual placement mode; right click confirms
/puerta cancel
/puerta createat <id> <x y z> [facing]
/puerta forcecreateat <id> <x y z> [facing]
/puerta open <id>
/puerta close <id>
/puerta toggle <id>
/puerta delete <id>
/puerta lock <id>
/puerta unlock <id>
/puerta info <id>
/puerta list
/puerta tp <id>
/puerta preview <id>
/puerta preview off
/puerta group create <group>
/puerta group delete <group>
/puerta group add <group> <id>
/puerta group remove <group> <id>
/puerta group open <group>
/puerta group close <group>
/puerta group info <group>
/puerta group list
```

`/door` is an alias of `/puerta`.

### Placement anchor

The master is the **bottom-center block**. A 7-wide door occupies local X `-3..+3` and local Y `0..6`.

## Dependencies

- Fabric Loader `>= 0.19.5`
- Fabric API `0.116.15+1.21.1`
- GeckoLib `4.7.7`

The project uses split main/client source sets so dedicated-server code never loads client rendering classes.
