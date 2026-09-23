# Doors The Hunt

Dynamic animated multiblock doors for **Fabric 1.21.1 / Java 21**.

The project is owned by **MystrixStudio**. BetterDoors was used only as an architectural reference for the master + ghost multiblock idea; no BetterDoors source code or assets are included.

## Core architecture

Each door is one logical object identified by a unique ID and stored server-side.

- **1 master BlockEntity** per door.
- A dynamic volume of lightweight invisible **ghost blocks**.
- Door dimensions are stored per instance: `width × height × depth`.
- Default size remains `7×7×1` for compatibility.
- Supported limits:
  - width: 1–128
  - height: 1–128
  - depth: 1–8
  - total volume: up to 32,768 blocks
- Server-authoritative state machine:
  `CLOSED → OPENING → OPEN → CLOSING`.
- Collision releases at 60% of opening and re-enables at 40% of closing.
- Door metadata persists through `PersistentState`.
- GeckoLib renders/animates the model only on the client.
- Server and client are separate deployable JARs.

A `62×52×1` door reserves 3,224 blocks:

```text
1 master + 3,223 ghost blocks
```

Ghost blocks have no BlockEntity.

## Dynamic size

Create the default 7×7×1 door:

```text
/puerta create hangar_01
```

Create the large door used for the Hunt hangar:

```text
/puerta create portal_nave_01 size 62 52 1
```

The command enters visual placement mode. Point at the desired bottom anchor and right-click to confirm.

Direct placement is also supported:

```text
/puerta createat portal_nave_01 <x> <y> <z> size 62 52 1 north
```

`forcecreateat` has the same dynamic-size syntax and skips occupied-space validation.

## Anchor and geometric center

The master is a **bottom-center anchor**.

For odd widths there is one exact center block.

For even widths such as 62, no single Minecraft block is the true center. Doors The Hunt therefore uses the lower/left center block as the master anchor and separately calculates the real geometric center.

For width 62:

```text
local X = -30 ... 0 ... +31
                     ↑
                  master

geometric center = master + 0.5 block laterally
```

The client preview marks both the master and the true geometric center.

## Visual placement helper

The preview is fully dynamic and shows:

- master/anchor position;
- real geometric center;
- full perimeter for the selected dimensions;
- occupied cells;
- facing direction;
- ID;
- `width × height × depth`;
- placement validity.

For a `62×52×1` door the preview represents that complete volume rather than the old fixed 7×7 area.

Particle counts are capped so giant previews do not flood the client.

## Dynamic GeckoLib scale

The supplied `puertilla` source model is approximately:

```text
112 × 109 × 16 model pixels
≈ 7 × 6.8125 × 1 Minecraft blocks
```

The renderer scales that same animated model to the logical door dimensions:

```text
scaleX = width  / 7
scaleY = height / 6.8125
scaleZ = depth  / 1
```

For `62×52×1`:

```text
scaleX ≈ 8.857
scaleY ≈ 7.633
scaleZ = 1
```

The renderer is allowed outside the master block's normal render bounding box and uses an increased render distance, preventing a giant door from disappearing simply because the master itself is outside the camera frustum.

Animations remain:

```text
idle
open
close
open_idle
```

## Texture / render pipeline

The GeckoLib model declares a logical UV atlas of **512×512** and resolves:

```text
doorsthehunt:textures/block/puertilla.png
doorsthehunt:textures/block/puertilla_glowing.png
```

Phase 2 no longer trusts static PNG files committed under the shared root resources. The previous texture asset was found to be corrupt, which could make the giant door render as a nearly black rectangle.

The client build now reconstructs both PNGs from validated Base64 source fragments:

```text
client/src/textureBase64/puertilla/
client/src/textureBase64/puertilla_glowing/
```

`prepareDoorTextures` validates before packaging:

- decoded byte count;
- PNG signature;
- IHDR;
- exact 512×512 dimensions;
- SHA-256.

Only those generated, verified PNGs are packaged into the client JAR.

### Dark-hangar rendering

The base atlas is rendered with Minecraft's maximum packed light so the navy/metal surface remains visible even in an intentionally dark hangar.

The emissive cyan details are then rendered as a separate GeckoLib `AutoGlowingGeoLayer`.

Veil lighting is supplementary and isolated behind an error boundary. If Veil fails, the base texture and GeckoLib emissive layer continue rendering.

The renderer also keeps:

- dynamic X/Y/Z scale;
- even-width center compensation;
- rendering outside the master block's normal bounding box;
- a 512-block block-entity render distance.

### Runtime diagnostics

At client startup `DoorTextureDiagnostics` verifies both active resource-manager textures.

Expected log lines:

```text
Door base texture validated: doorsthehunt:textures/block/puertilla.png (512x512)
Door glow texture validated: doorsthehunt:textures/block/puertilla_glowing.png (512x512)
```

If a resource pack or packaging problem replaces/removes either asset, the client log reports the exact missing/invalid texture instead of leaving only a black-door symptom.

## Ghost behavior

Dynamic ghosts deliberately do **not** store their huge logical X/Y coordinates in BlockState properties.

Instead:

- the server stores dimensions and anchor in the door registry;
- a clicked ghost is resolved to its door from the registered dynamic volume;
- ghost collision is represented by a lightweight `colliding` boolean;
- when the animation crosses its collision threshold, all ghosts for that door update together;
- no ghost has its own BlockEntity.

The old compact `local_x/local_y` properties remain only in the state schema for compatibility with previously created blocks; dynamic doors no longer depend on those values to find the master.

## Manual right-click control

Right-clicking the master or **any ghost in the complete dynamic volume** routes to the same registered door.

Manual control is allowed for:

- OP level 2+, or
- creative players.

Behavior:

```text
CLOSED / CLOSING → OPEN
OPEN / OPENING   → CLOSE
```

`/puerta lock <id>` disables manual right-click operation. OP commands remain authoritative and can intentionally open/close a locked door.

## Persistence

The server persists:

```text
id
dimension
master/anchor position
facing
width
height
depth
state
locked
groups
```

Legacy records without dimensions load as `7×7×1`.

## Validation and repair

```text
/puerta validate <id>
/puerta repair <id>
```

Validation checks the dynamic volume, master, dimensions, facing and stable collision state.

Repair reconstructs missing/misaligned door parts but refuses to overwrite unrelated solid blocks.

## Commands

All administrative commands require OP permission level 2.

```text
/puerta create <id>
/puerta create <id> size <width> <height>
/puerta create <id> size <width> <height> <depth>
/puerta cancel

/puerta createat <id> <x y z>
/puerta createat <id> <x y z> <facing>
/puerta createat <id> <x y z> size <width> <height>
/puerta createat <id> <x y z> size <width> <height> <depth> [facing]

/puerta forcecreateat <id> <x y z> ...
/puerta open <id>
/puerta close <id>
/puerta toggle <id>
/puerta delete <id>
/puerta lock <id>
/puerta unlock <id>
/puerta info <id>
/puerta list
/puerta tp <id>
/puerta center <id>
/puerta preview <id>
/puerta preview off
/puerta validate <id>
/puerta repair <id>

/puerta group create <group>
/puerta group delete <group>
/puerta group add <group> <id>
/puerta group remove <group> <id>
/puerta group open <group>
/puerta group close <group>
/puerta group info <group>
/puerta group list
```

`/door` is an alias for `/puerta`.

IDs use Minecraft identifier syntax, including:

```text
hangar_01
bunker/door_01
thehunt:hangar_01
```

## Server / client split

Build everything:

```powershell
.\gradlew.bat clean build
```

Outputs:

```text
server/build/libs/doorsTheHunt-server-1.0.0.jar
client/build/libs/doorsTheHunt-client-1.0.0.jar

build/dist/
├── doorsTheHunt-server-1.0.0.jar
└── doorsTheHunt-client-1.0.0.jar
```

Dedicated server installs only the server JAR. Players install only the client JAR. Do not install both Doors The Hunt artifacts in the same environment.

### Server artifact

Contains:

- dynamic multiblock creation/removal;
- master + ghost blocks;
- door registry and persistence;
- dimensions;
- collisions;
- state machine;
- commands;
- right-click authorization;
- groups;
- networking.

### Client artifact

Contains the shared protocol/gameplay classes plus:

- GeckoLib renderer;
- dynamic scaling;
- `puertilla` texture/model/animations;
- dynamic placement preview;
- geometric-center helper;
- facing indicator.

The server JAR does not package client rendering assets.

## Dependencies

- Minecraft `1.21.1`
- Java `21`
- Fabric Loader `>= 0.19.5`
- Fabric API `0.116.15+1.21.1`
- GeckoLib `>= 4.7.7`


## Veil lighting

The client requires Veil 4.5.x and adds two complementary lighting layers:

### Emissive model glow

GeckoLib's `AutoGlowingGeoLayer` uses:

```text
assets/doorsthehunt/textures/block/puertilla_glowing.png
```

The bright cyan parts of the door atlas render fullbright, so the neon remains visibly illuminated in dark rooms.

### Dynamic environment lighting

`DoorVeilLights` owns Veil `PointLightData` handles for each rendered door.

- up to 12 point lights per door, not one light per ghost block;
- lights are distributed around the side, top and bottom edges;
- radius scales with the logical door size and is capped at 18 blocks;
- color is primarily cyan/electric blue with two subtle violet-blue accents;
- brightness reacts to CLOSED / OPENING / OPEN / CLOSING;
- occlusion is enabled;
- handles are freed when the door unloads, changes dimension, disconnects or is no longer rendered;
- the mod frees only its own handles and never clears Veil's global light renderer.

For a `62×52×1` hangar door this gives the large model visible neon plus real colored light spill on the surrounding build without creating thousands of dynamic lights.

### Client dependency

```text
Veil >= 4.5.0 and < 4.6.0
```

Veil is client-only for Doors The Hunt. The dedicated-server artifact has no Veil dependency.


## Door audio

Doors The Hunt registers two positional server-authoritative sounds:

```text
doorsthehunt:door_open
doorsthehunt:door_close
```

Assets:

```text
assets/doorsthehunt/sounds/door/door_open.ogg
assets/doorsthehunt/sounds/door/door_close.ogg
```

Both `SoundEvent` instances use a fixed **64-block audible range**.

The sound origin is the geometric middle of the dynamic door, rather than the bottom master block. This is especially important for large doors such as `62×52×1`.

Transition mapping:

```text
CLOSED  -> OPENING = door_open
OPEN    -> CLOSING = door_close
```

OP audio diagnostics:

```text
/puerta soundtest <id> open
/puerta soundtest <id> close
```

These commands play the exact registered door sound without changing the door state, making it possible to test resource loading, positional audio and the 64-block radius independently from GeckoLib animation.


## Phase 3 — Veil dynamic lighting

The door now combines the Phase 2 GeckoLib emissive texture with real Veil environment lighting.

### Allocation strategy

Doors never allocate one light per ghost block.

Light count scales with the logical size:

```text
longest side <= 10 blocks  -> 4 Veil point lights
longest side <= 24 blocks  -> 8 Veil point lights
larger doors               -> 12 Veil point lights
```

A `62×52×1` Hunt hangar door therefore uses exactly **12** point lights.

The client also caps the system at **24 simultaneously active illuminated doors**.

### Performance

`DoorBlockRenderer` may render many frames per second, but Veil light data is updated only **once per Minecraft game tick per door**.

Lights are removed when:

- the master BlockEntity disappears/unloads;
- the player changes dimension;
- the door is no longer rendered for 40 ticks;
- the player moves farther than 192 blocks from the door center;
- the client disconnects.

Only `LightRenderHandle` instances owned by Doors The Hunt are freed. The global Veil light renderer is never cleared.

### Placement

The light layout follows the dynamic door dimensions.

For a giant door, lights are distributed across:

- left side: bottom / middle / top;
- right side: bottom / middle / top;
- top rail: three points;
- bottom rail: three points.

This gives even wall/floor illumination without thousands of lights.

### Radius

The radius scales with the longest logical dimension:

```text
radius = clamp(longestSide / 4.25, 6, 18)
```

A `62×52` door therefore reaches the **18-block radius cap per Veil light**.

### Color

Primary light:

```text
electric cyan / blue
R ~ 0.035
G ~ 0.76+
B = 1.0
```

Selected perimeter lights receive a subtle blue-violet accent to match the Hunt environment without making the entire door magenta.

### State animation

Brightness changes with door state:

```text
CLOSED   -> stable low-energy glow
OPENING  -> strongest pulsing energy
OPEN     -> stable bright glow with subtle pulse
CLOSING  -> medium pulsing energy
```

The pulse is calculated from world time and changes only light data; it does not create/delete handles every frame.

### Diagnostics

Expected client log at startup:

```text
Doors The Hunt Veil lighting registered: max 12 lights/door, max 24 active doors.
```

When the first door is actually rendered close enough:

```text
Veil dynamic door lighting active. First door='...', lights=..., radius=6.0..18.0 blocks.
```

If Veil fails internally, the renderer catches the failure and continues displaying the Phase 2 base texture and GeckoLib glow.
