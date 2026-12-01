# Wing-Lytra: Feathery Elytra

Turn your elytra into a pair of **real feathered wings**. Every feather is individually modeled with real thickness, the wings breathe, bounce, flap and fold, and they still fly exactly like an elytra.

> Fabric · Minecraft **26.3** · client-side
>
> **[⬇ Download the latest version](../../releases/latest)**

---

## Features

### Wings that replace your elytra
- Shows up **only while an elytra is worn**, and hides the vanilla elytra and your cape's elytra underneath.
- Flies exactly like a normal elytra: same gliding, same rockets, same durability.
- Uses its own textures, so **capes, resource packs and Vanilla Tweaks elytra models can't override it**.
- The elytra item gets its own wing icon in your inventory.

### Animated, not static
Spring physics drive every joint, so the wings overshoot, settle and react instead of snapping between poses.

| When you're... | The wings... |
|---|---|
| Standing still | Breathe slowly, now and then shake out their feathers, and rarely do a big stretch |
| Walking / sprinting | Bounce with your steps, then pull in and back when sprinting |
| Sneaking / swimming | Tuck in tight |
| Jumping / falling | Half-open and flutter for balance |
| Gliding | Spread wide, sweep back in a dive, and flutter at speed |
| Climbing, boosting, flying slowly | Beat hard, with the tips trailing behind each stroke |
| Landing | Flare out to brake, then fold up |

### Made of real feathers
- Primaries, secondaries, coverts and shoulder feathers, layered and overlapping like roof tiles.
- Each feather is a **solid 3D mesh**, not a flat card. They have real edges and never look paper-thin.
- Folded wings show only a few feathers; the rest fan in as the wings open.
- Follows your body with **Fresh Animations** and its **FA+Player** add-on (via EMF), so the wings lean, bob and crouch with you.

### Colours
- **15 presets:** Silver, Charcoal, Galaxy, Amethyst, Celestial Gold, Frost, Ember, Rose, Emerald, Midnight, Crimson, Phoenix, Ocean, **Rainbow (animated)** and **Custom**.
- **Match Frost Themes:** with [Frost Themes](https://github.com/Starzoomin/Frost-Themes) installed, the wings take the colours of whichever theme is on (navy and ice blue for Frost, red and orange for Fire, ...) and change when you switch themes.
- Each feather fades from a dark quill to its main colour to a light tip.
- **Custom colours:** pick the quill, body and tip colours on a **colour wheel** with a brightness bar, or type an exact hex code. Changes show on the wings right away.
- **Shimmer:** a soft band of light that travels out along the wings.

### Shape and motion
- **Wing size:** 75 to 150%
- **Feather thickness:** 50 to 200%
- **Idle pose:** Folded, Relaxed or Proud
- **Feathers when folded:** Light, Normal or Full
- **Idle liveliness** and **flap strength:** from still to very lively

### Skin with wings
Wear a **different skin while your wings are out**. Your normal skin comes back when you take the elytra off.
- Drop any 64×64 skin PNG into the skins folder (there's an **Open skins folder** button).
- Edit or replace the file and it reloads within a second, with no restart needed.
- Choose the arm style: same as your skin, wide or slim.

### Presets
- **My presets:** save your whole look (colours, skin, shape and motion) under a name, and load or delete it with one click.
- **Reset to default** needs a second click, so you can't wipe your look by accident.

---

## Requirements

| | |
|---|---|
| Minecraft | 26.3 |
| Fabric Loader | 0.20.1 or newer |
| [Fabric API](https://modrinth.com/mod/fabric-api) | required |
| [Mod Menu](https://modrinth.com/mod/modmenu) | optional, for the settings screen |
| Java | 25 |

## Installation

1. Install Fabric Loader for Minecraft 26.3.
2. Download `Wing-Lytra-1.0.11.jar` from the [Releases page](../../releases/latest) (under **Assets**).
3. Put it and Fabric API in your `mods` folder.
4. Start the game and put on an elytra.

## Who gets the wings?

Wing-Lytra is a **personal** mod: the wings are drawn only on the owner's character, and only on the owner's own screen.

- The **first account that launches the game** with the mod becomes the owner automatically.
- To give the wings to a different account, open `config/wing-lytra.json` and empty the `owners` list (or put that account's UUID in it).
- Other players see a normal elytra. The mod is purely visual; it doesn't need to be on the server.

## Settings

Open **Mods → Wing-Lytra → settings icon** (needs Mod Menu). Every change saves and applies instantly.

All settings live in `config/wing-lytra.json`; skins go in `config/wing-lytra/skins/`.

## Compatibility

- **Fresh Animations + FA+Player:** built and tested to work together. The wings attach to the animated body, so they move with FA+Player's idle, walking and crouching animations instead of floating in place. Needs Entity Model Features (EMF), which Fresh Animations requires anyway.
- **Capes, cape mods, elytra resource packs, Vanilla Tweaks:** the wings take priority while they're showing.
- **Shaders (Iris):** the wings are drawn as a normal entity model, but this hasn't been tested with every shader pack.

## Building from source

The build compiles against the Minecraft 26.3 jar from your launcher (`%APPDATA%/.minecraft/versions/26.3`), so start 26.3 once from the official launcher first.

```
gradlew build
```

Mod Menu is a compile-only dependency; point the `modmenu` line in `build.gradle` at your copy of `modmenu-21.0.1.jar`.

The jar ends up in `build/libs/`.

## Credits

Idea, design and testing by Starzoom.

## License

MIT: do whatever you like with it, just keep the license notice. See [LICENSE](LICENSE).
