---
name: WhiteSpace Orbital Telemetry
description: Tactile frosted pearl-glass 3D workstation & satellite telemetry UI powered by Rimulib SaoUi and UiApi
colors:
  pearl-plate: "#f5f7fa"
  frost-header: "#eaecf2"
  sky-glass: "#eaf2ff"
  silver-border: "#c5ccd8"
  ink-primary: "#2b303a"
  ink-muted: "#687385"
  orbital-gold: "#f4b63f"
  gold-wash: "#fff6de"
  ready-emerald: "#1e8e4e"
  clash-crimson: "#d93838"
  sky-cyan: "#0ea5e9"
  deck-obsidian: "#0b121d"
  shadow-navy: "#1a2230"
typography:
  display:
    fontFamily: "Rimulib WhiteSpace Title, sans-serif"
    fontSize: "1.15rem"
    fontWeight: 600
    lineHeight: 1.2
    letterSpacing: "0.02em"
  label:
    fontFamily: "Rimulib WhiteSpace Text, sans-serif"
    fontSize: "0.88rem"
    fontWeight: 500
    lineHeight: 1.25
    letterSpacing: "0em"
  mono:
    fontFamily: "Rimulib WhiteSpace Caption / Mono, monospace"
    fontSize: "0.78rem"
    fontWeight: 400
    lineHeight: 1.2
    letterSpacing: "0.01em"
rounded:
  sm: "4px"
  md: "8px"
  pill: "9999px"
spacing:
  xs: "4px"
  sm: "8px"
  md: "16px"
  lg: "20px"
components:
  pill-button:
    backgroundColor: "{colors.frost-header}"
    textColor: "{colors.ink-primary}"
    rounded: "{rounded.pill}"
    padding: "6px 14px"
    height: "34px"
  pill-button-active:
    backgroundColor: "{colors.gold-wash}"
    textColor: "#8a5400"
    rounded: "{rounded.pill}"
    padding: "6px 14px"
    height: "34px"
  skill-card:
    backgroundColor: "{colors.pearl-plate}"
    textColor: "{colors.ink-primary}"
    rounded: "{rounded.sm}"
    padding: "10px 12px"
    height: "60px"
---

# Design System: WhiteSpace Orbital Telemetry

## Overview

**Creative North Star: "The Luminous Bridge"**

Control Your Star bridges *The Shooting Star*'s signature celestial WhiteSpace interface (`SaoUi` shader plates, soft elevation shadows, crisp `UiApi` vector fonts) onto a two-tier 3D workstation and synchronized fullscreen satellite feed. Upper glass wings float in luminous frosted pearl at eye level for frictionless scanning, while the lower physical pedestal remains restrained brushed obsidian and chrome hardware without floating labels.

**Key Characteristics:**
- Native Rimulib `SaoUi.shader` anti-aliased corner rounding (`C4`, `C8`, `PILL`) and tapered horizontal `SaoUi.rule` dividers rendered at 2x Retina FBO density.
- Zero Vanilla Minecraft stone widgets and zero pixelated 2D screen-projected labels on interactive controls.
- Consistent `SaoUi` pill & `UiApi` token language shared verbatim between `OrbitalConsoleStation` and `SatelliteCameraScreen`.

## Colors

Frosted neutral whites and cool silver borders give center-stage contrast to the live terrain viewport and reserve champagne gold and crimson strictly for active state and strike authorization.

### Primary
- **Orbital Gold** (`#f4b63f`): Active card selection rim, mode pill highlight, waypoint marker, and thin hinged cover rails.
- **Gold Wash** (`#fff6de`): Subtle warm surface tint behind selected skills, active mode thumb, and locked quick targets.

### Semantic Status
- **Ready Emerald** (`#1e8e4e`): Remote-linked beacon dot, `SAT CAM` launch action, and armed safety toggle state.
- **Clash Crimson** (`#d93838`): `ARMED` launch switch, Gravitia lock warning, hovered delete disc, and target lock reticle.
- **Sky Cyan** (`#0ea5e9`): Auto-surface Y readout, `POWER` slider track fill, and console origin beacon.

### Neutral
- **Pearl Plate** (`#f5f7fa`): Base glass card and wing surface fill (`0.95` alpha).
- **Frost Header** (`#eaecf2`): Capsule pill background, unselected slider trough, and top bar strip.
- **Silver Border** (`#c5ccd8`): Inner 1px outline band produced by `SaoUi.plate(..., outlined=true)`.
- **Ink Primary** (`#2b303a`): High-contrast primary typography on light pearl/frost surfaces.
- **Ink Muted** (`#687385`): Secondary tabular coordinates, cooldowns, and inactive toggle labels.
- **Deck Obsidian** (`#0b121d`): Recessed viewport aperture, physical control bays, and live `SAT CAM` floating aim chips.

**The Single-Accent Focus Rule.** Orbital Gold (`#f4b63f`) marks only the active weapon card, active view mode, and safety rim so the eye lands immediately on the armed strike configuration.

## Typography

**Display Font:** `Rimulib WhiteSpace Title` (`UiApi.Font.DISPLAY`)
**Body / Control Font:** `Rimulib WhiteSpace Text` (`UiApi.Font.LABEL`)
**Data / Coordinate Font:** `Rimulib WhiteSpace Mono` (`UiApi.Font.MONO`)

**Character:** Thin-stroke sans geometry at Retina FBO resolution keeps uppercase coordinates, skill names, and compact pill controls razor-sharp even when angled `26°` in 3D space.

### Hierarchy
- **Display** (`600`, `1.15rem`, `line-height: 1.2`): Panel headers (`ARSENAL`).
- **Label** (`500`, `0.88rem`, `line-height: 1.25`): Full untruncated skill titles, slider labels, target names, and pill actions.
- **Mono** (`400`, `0.78rem`, tabular): `X / Y / Z` coordinates, cooldown seconds, blast radius `R=140m`, and `SAT CAM` telemetry.

## Layout

Curved three-wing radial cockpit spanning `~2.15m × 0.90m` at eye level (`y = 0.96 .. 1.84`) paired with a compact machined lower deck (`y = 0.895`). Each wing maps clean logical grids (`280×460` wings, `560×460` center) to `2x` Retina FBOs (`560×920`, `1120×920`) while keeping fullscreen `SAT CAM` top telemetry and bottom `SaoUi` pill dock outside central target optics.

## Elevation & Depth

Surfaces communicate hierarchy through layered frosted plates, diffuse Gaussian `SaoUi.shadow` halos (`#1a2230` at `0.09–0.22` alpha), and physical Z-normal card extrusion (`+0.014m` selected, `+0.022m` hover spring on Left Wing).

## Shapes

- **Outer Wing Shells**: `SaoUi.C8` soft rounded corners with a 2px specular accent rail along the top edge.
- **Arsenal & Target Rows**: `SaoUi.C4` medium-radius frosted cards without nested inner borders.
- **Top Bar, Segmented Mode Switch, Slider Troughs, & SAT CAM Dock**: Full `SaoUi.PILL` capsules with `SaoUi.disc` circular thumb jewels and reticles.

## Components

### Pill Action & Mode Toggle
- **Shape:** Full capsule (`9999px` / `SaoUi.PILL`, `34px` height on 3D Hub, `22px` height on `SAT CAM`).
- **Default / Hover:** `#eaecf2` shifting via `SaoUi.mix` toward `#ffffff` or `#fff6de` (`#8a5400` label).

### Arsenal Skill Row Card
- **Shape:** `SaoUi.C4` (`4px` scaled Retina corner, `60px` height) with `4px` left status bar and framed `64×32` TSS art sprite (`72×36` slot).
- **Elevation:** Extrudes physically forward along `LEFT_WING.normal` on hover or selection.

### WhiteSpace Disc Slider
- **Track & Fill:** `6px` `SaoUi.PILL` trough (`#eaecf2`) with semantic fill (`#0ea5e9` Power, `#d93838` Damage, `#9333ea` Speed).
- **Thumb:** `14px` `SaoUi.disc` with soft drop glow, white/gold rim, and colored center core.

### Quick Target Directory Row
- **Composition:** Unified list merging `Console Origin`, saved `SavedWaypoint`s (with hover `×` delete `SaoUi.disc`), and live online `PlayerBlip`s.

## Do's and Don'ts

### Do:
- **Do** render 3D console UI and fullscreen `SAT CAM` controls exclusively through `SaoUi` shader plates/discs and `UiApi` vector fonts.
- **Do** expand long skill names dynamically inside card bounds instead of appending `..` truncation.
- **Do** frame `3D CAM` terrain edge-to-edge (`48×48` patch clamped at zoom `0.95x–2.4x`) inside the viewport aperture.

### Don't:
- **Don't** mix Vanilla Minecraft stone `Button` widgets or 2D screen-projected `mc.font` pixel strings into interactive panels.
- **Don't** place text labels floating over the lower machined launch deck when idle.
- **Don't** pack micro icon buttons (`<`, `>`, `X`) next to fixed target readouts when unified clickable rows serve both browsing and selection.
