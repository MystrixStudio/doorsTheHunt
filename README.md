# Doors The Hunt

Animated multiblock door system for **Fabric 1.21.1 / Java 21**.

The project is owned by **MystrixStudio** and uses an original implementation. BetterDoors was only used as an architectural reference for the multiblock/ghost-block pattern; no BetterDoors source code or assets are included.

## Core architecture

- One `door_master` BlockEntity per door.
- `7×7×1` invisible ghost-block volume: **1 master + 48 lightweight ghost blocks**.
- Every ghost stores `local_x`, `local_y` and `facing`, allowing it to resolve the master without another BlockEntity.
- Ghost collision delegates to the master state.
- Server-authoritative `CLOSED → OPENING → OPEN → CLOSING` state machine.
- Collision releases at 60% of opening and re-enables at 40% of closing.
- Door IDs, groups, lock state, dimension, master position and facing persist in the server world through `PersistentState` (`doors_the_hunt.dat`).
- Commands can load the master chunk when a door is operated remotely.
- GeckoLib renders and animates the supplied `puertilla` model on the client.
- Client mod is mandatory. The dedicated server verifies that the client advertises the Doors The Hunt networking channel.
- Operator placement mode shows the `7×7×1` volume, center/master point, blocked cells and facing direction before placement.
- Right-click interaction on either the master or any ghost routes back to the master and toggles the door for creative players or OP level 2+.
- Dedicated-server code and client rendering code are separated through Loom split environment source sets.

## Master / ghost layout

The master is the **bottom-center block**:

```text
local X: -3 -2 -1  0 +1 +2 +3
local Y:  0 .. 6

███████
███████
███████
███████
███████
███████
███★███
   ↑
MASTER / CENTER
```

For a north/south-facing door:

```text
X = masterX - 3 .. masterX + 3
Y = masterY     .. masterY + 6
Z = masterZ
```

For an east/west-facing door:

```text
X = masterX
Y = masterY     .. masterY + 6
Z = masterZ - 3 .. masterZ + 3
```

## Visual placement helper

Run:

```text
/puerta create hangar_01
```

Then point at the desired placement block.

The client preview displays:

- purple particles on the exact **CENTER / MASTER**;
- a vertical purple center guide;
- the exterior perimeter of the `7×7×1` ghost volume;
- red blocker markers for occupied cells;
- a forward electric-particle arrow showing the door facing;
- an action-bar status showing ID, master coordinates, facing and whether placement is valid.

Right-click confirms placement. `/puerta cancel` exits placement mode.

## Manual right-click control

Once a door exists, right-clicking **any part of the 7×7 multiblock** works:

```text
right click master/ghost
        ↓
resolve master
        ↓
server permission check
        ↓
creative OR OP level 2+
        ↓
toggle door
```

Behavior:

- `CLOSED` / `CLOSING` → open.
- `OPEN` / `OPENING` → close.
- Non-creative, non-OP players cannot manually toggle the door.
- `/puerta lock <id>` disables manual right-click control.
- OP commands remain authoritative, so a locked door can still be intentionally opened/closed with `/puerta open` and `/puerta close`.
- The client only consumes/predicts the interaction; the actual state change happens on the server.

## IDs

Door and group IDs use Minecraft identifier syntax.

Valid examples:

```text
hangar_01
bunker/door_01
thehunt:hangar_01
```

Using `IdentifierArgumentType` means namespaced IDs containing `:` work directly in commands.

## Main commands

All commands require **OP permission level 2**.

```text
/puerta create <id>                    # visual placement mode; right click confirms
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

/puerta center <id>                    # highlight exact master/center
/puerta preview <id>
/puerta preview off

/puerta validate <id>                  # verify master + all 48 ghost blocks
/puerta repair <id>                    # safely reconstruct missing/misaligned door parts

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

## Server / client responsibilities

### Server

The server is authoritative for:

- unique door IDs;
- door registry and groups;
- persistent door state;
- master location and dimension;
- facing;
- collision state;
- opening/closing transitions;
- right-click permission checks;
- lock enforcement;
- command permissions;
- multiblock creation/deletion;
- validation and repair.

### Client

The client is responsible for:

- GeckoLib model rendering;
- `puertilla` texture;
- `idle`, `open`, `close` and `open_idle` animations;
- placement preview;
- center/master visual guide;
- facing indicator;
- interaction prediction only.

The client cannot authoritatively change a door state.

## Ghost-block behavior

Ghost blocks are intentionally cheap:

- no BlockEntity per ghost;
- invisible normal render type;
- no drops;
- resolve the master from `local_x/local_y/facing`;
- use the master BlockEntity for collision state;
- route right-click interaction to the master;
- breaking any part as an OP removes the registered door as one multiblock.

If a structure is damaged by external world editing, use:

```text
/puerta validate <id>
/puerta repair <id>
```

Repair refuses to overwrite unrelated solid blocks.

## Persistence

Door metadata is saved server-side in the world through `DoorRegistryState`.

Persisted fields include:

```text
id
dimension
master position
facing
state
locked
groups
```

The master BlockEntity also saves its operational state and transition start tick.

## Model

The included `puertilla` model is approximately:

```text
112 px × 109 px × 16 px
≈ 7 blocks × 6.81 blocks × 1 block
```

The multiblock reserves `7×7×1`.

Animations:

```text
idle
open
close
open_idle
```

## Dependencies

- Minecraft `1.21.1`
- Java `21`
- Fabric Loader `>= 0.19.5`
- Fabric API `0.116.15+1.21.1`
- GeckoLib `4.7.7`


## Separate server/client distributions

The project builds **two different deployable JARs**:

```text
server/build/libs/doorsTheHunt-server-1.0.0.jar
client/build/libs/doorsTheHunt-client-1.0.0.jar
```

A convenience task also copies both remapped artifacts to:

```text
build/dist/
├── doorsTheHunt-server-1.0.0.jar
└── doorsTheHunt-client-1.0.0.jar
```

Build everything with:

```powershell
.\gradlew clean build
```

Or independently:

```powershell
.\gradlew :server:build
.\gradlew :client:build
```

### Installation

Dedicated server:

```text
mods/
├── doorsTheHunt-server-1.0.0.jar
├── fabric-api-...
└── geckolib-...
```

Player client:

```text
mods/
├── doorsTheHunt-client-1.0.0.jar
├── fabric-api-...
└── geckolib-...
```

Do **not** install both Doors The Hunt JARs in the same environment. They are environment-specific builds of the same mod ID and protocol.

The server build contains:

- block and BlockEntity registration;
- 7×7×1 master/ghost multiblock logic;
- door registry and PersistentState;
- OP commands;
- right-click authorization;
- collision/state machine;
- networking payload definitions and server synchronization.

The client build contains the same shared gameplay/protocol classes required to understand the server plus:

- GeckoLib renderer;
- `puertilla` model/texture/animations;
- visual placement preview;
- center/master helper;
- client payload receiver.

The dedicated-server JAR does not package the client renderer or visual assets.

## Minecraft 1.21.1 ghost coordinate encoding

Minecraft 1.21.1 does not allow an `IntProperty` whose minimum is negative.

Therefore ghost X coordinates are represented as:

```text
logical local_x   stored BlockState local_x
      -3                    0
      -2                    1
      -1                    2
       0                    3
      +1                    4
      +2                    5
      +3                    6
```

The door geometry and master calculation still use logical coordinates `-3..+3`; only the serialized block-state value is encoded as `0..6`.
